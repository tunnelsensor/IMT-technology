package com.senne.imttech.structures;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Hoe een gebouw met een "ruggengraat" in elkaar past (hoofdstuk 165b: de nieuwe bunker van DLA's), uit de regels in
 * building.json en de maten van de kamerbestanden.
 *
 * <p><b>De afspraken voor een kamer</b> (zodat je ze in de bouwwereld kunt maken zonder Java):
 * <ul>
 *   <li>Een kamer van de ruggengraat heeft een oneven breedte; je komt binnen aan de noordkant (z = 0), in het midden van de
 *   breedte, op hoogte {@code in} (de eerste rij lucht boven de vloer; standaard 1), en je gaat weg aan de zuidkant, op hoogte
 *   {@code out}. De volgende kamer begint precies achter de laatste rij (geen gedeelde muur).</li>
 *   <li>Een zijkamer heeft haar deur in het midden van haar noordmuur (z = 1), op hoogte 1. Die muur valt samen met de zijmuur
 *   van de gang (die wordt overschreven, met de deur erin): één blok dik, zoals een gewone deur (jouw wens van 5 december).
 *   Rij z = 0 ligt in de gang zelf, tegen die muur: daar staat alleen wat aan de gangkant van de muur hangt (de lezer
 *   "... OUT"); de rest van die rij is structure void, zodat de gang daar gang blijft. Is de plek leeg, dan blijft de muur
 *   van de gang dicht.</li>
 *   <li>Kabels: de PoE-lijn loopt in elke kamer in het midden van het plafond, 4 boven de vloer waar je binnenkomt en weggaat
 *   (in + 4, out + 4), en bij elke zijplek dwars door het plafond tot in de zijmuren. Een zijkamer sluit aan in het midden
 *   van haar muur, ook 4 boven haar vloer (x = midden, y = 5, z = 1). Zo sluiten de kabels van alle kamers vanzelf op elkaar
 *   aan.</li>
 * </ul>
 *
 * <p>Het plan staat in een eigen "plan-ruimte": de ingang van de eerste kamer op (0, 0, 0), de ruggengraat naar het zuiden
 * (+z). De structuur (DlaBunkerStructure) draait en verschuift dat plan naar zijn plek in de wereld.
 */
public final class SpinePlan {
    private SpinePlan() {}

    /** Eén kamer van het plan: waar haar hoek in de plan-ruimte ligt, hoe ze gedraaid is, en of ze een zijkamer is. */
    public record Placed(String room, BlockPos pos, Rotation rotation, String terrain, boolean side, List<Integer> keep) {
        /** Een gewone kamer (steekt in niets). */
        public Placed(String room, BlockPos pos, Rotation rotation, String terrain, boolean side) {
            this(room, pos, rotation, terrain, side, List.of());
        }

        /** Dezelfde kamer in de wereld: het plan gedraaid met {@code rotation} en verschoven naar {@code origin}. */
        public Placed inWorld(BlockPos origin, Rotation turn) {
            return new Placed(room, origin.offset(StructureTemplate.transform(pos, Mirror.NONE, turn, BlockPos.ZERO)),
                    turn.getRotated(rotation), terrain, side, keep);
        }

        /** Dezelfde kamer ergens anders heen geschoven. */
        public Placed moved(BlockPos shift) {
            return new Placed(room, pos.offset(shift), rotation, terrain, side, keep);
        }

        /**
         * De kubussen van de kamers waar deze in steekt (connectorblok met negatieve offset): daarbinnen overschrijft haar
         * lucht niets (zie KeepAir). {@code all} is de lijst waar deze kamer in zit.
         */
        public List<BoundingBox> keepBoxes(List<Placed> all, Function<String, Vec3i> sizeOf) {
            List<BoundingBox> boxes = new ArrayList<>();
            for (int index : keep) {
                if (index >= 0 && index < all.size()) {
                    Placed other = all.get(index);
                    boxes.add(other.box(sizeOf.apply(other.room())));
                }
            }
            return boxes;
        }

        /** De kubus die deze kamer in beslag neemt (met de maat uit haar bestand). */
        public BoundingBox box(Vec3i size) {
            StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation).setMirror(Mirror.NONE);
            BoundingBox local = new BoundingBox(0, 0, 0, size.getX() - 1, size.getY() - 1, size.getZ() - 1);
            BlockPos a = pos.offset(StructureTemplate.transform(new BlockPos(local.minX(), local.minY(), local.minZ()), Mirror.NONE,
                    settings.getRotation(), BlockPos.ZERO));
            BlockPos b = pos.offset(StructureTemplate.transform(new BlockPos(local.maxX(), local.maxY(), local.maxZ()), Mirror.NONE,
                    settings.getRotation(), BlockPos.ZERO));
            return BoundingBox.fromCorners(a, b);
        }
    }

    /** Wat er mis is met de regels (een kamer zonder bestand, een even breedte), voor {@code /bw test}. */
    public static final class PlanException extends RuntimeException {
        public PlanException(String message) {
            super(message);
        }
    }

    /**
     * Het plan voor deze variant ("underground", "mountain"): eerst de kamers van de ruggengraat in hun volgorde, daarna de
     * zijkamers (die hun deur in de muur van de gang zetten, dus na de gang neergezet moeten worden). {@code sizeOf} geeft de
     * maat van een kamer (uit het bestand, of in de bouwwereld uit het kavel).
     */
    public static List<Placed> plan(BuildingRules rules, String variant, Random random, Function<String, Vec3i> sizeOf) {
        return plan(rules, variant, random, sizeOf, room -> List.of());
    }

    /** Een kamer die aan een connectorblok hangt, nog te plaatsen: waar haar ingang komt, en hoe diep in de ketting we zijn. */
    private record Pending(String room, BlockPos entry, int in, String terrain, int depth) {}

    private static final int MAX_ATTACHED = 48;

    /**
     * Hetzelfde, maar met de connectorblokken (alleen van de eerste kamer van een rij gelijke kamers, en niet van kamers die zelf
     * door een connector zijn neergezet) van de kamers ({@code connectorsOf}: wat er in het bestand van die kamer staat).
     * Een regel "next" van een connector is een offset op de standaardregel (in/out): de volgende kamer van de ruggengraat
     * komt op de gewone plek, verschoven met die offset (voor als de aansluiting niet precies klopt); elke
     * andere regel zet een kamer erbij, op de offset van het blok. Die kamers komen achter de ruggengraat en vóór de zijkamers
     * in de lijst, als "side" (ze tellen niet als ingang of kern).
     */
    public static List<Placed> plan(BuildingRules rules, String variant, Random random, Function<String, Vec3i> sizeOf,
                                    Function<String, List<Connectors.Connector>> connectorsOf) {
        List<BuildingRules.Part> parts = new ArrayList<>(rules.entrances.getOrDefault(variant, List.of()));
        parts.addAll(rules.spine);
        List<Placed> axis = new ArrayList<>();
        List<Placed> sides = new ArrayList<>();
        List<Pending> pending = new ArrayList<>();
        BlockPos joint = BlockPos.ZERO;
        for (BuildingRules.Part part : parts) {
            int count = part.min() + random.nextInt(part.max() - part.min() + 1);
            Vec3i size = sizeOf.apply(part.room());
            if (size == null) {
                throw new PlanException("No file for room '" + part.room() + "'.");
            }
            if (size.getX() % 2 == 0) {
                throw new PlanException("Room '" + part.room() + "' must have an odd width (now " + size.getX() + ").");
            }
            int c = (size.getX() - 1) / 2;
            List<BlockPos[]> slots = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                BlockPos origin = joint.offset(-c, -part.in(), 0);
                axis.add(new Placed(part.room(), origin, Rotation.NONE, part.terrain(), false));
                // De vloer van een zijkamer ligt even hoog als de vloer van de gang op de plek waar je binnenkomt.
                int floor = origin.getY() + part.in() - 1;
                for (int slot : part.slots()) {
                    slots.add(new BlockPos[] {new BlockPos(origin.getX(), floor, origin.getZ() + slot),
                            new BlockPos(origin.getX() + size.getX() - 1, floor, origin.getZ() + slot)});
                }
                joint = origin.offset(c, part.out(), size.getZ());
                // Alleen de eerste van een rij gelijke kamers (de trap staat 4-5 keer achter elkaar) gebruikt zijn connector;
                // anders stapelt hij zich elke keer opnieuw.
                for (Connectors.Connector connector : i == 0 ? connectorsOf.apply(part.room()) : List.<Connectors.Connector>of()) {
                    for (Connectors.Link link : connector.links()) {
                        BlockPos entry = origin.offset(connector.at()).offset(link.offset());
                        if (link.isNext()) {
                            // Alleen een correctie: de standaardregel (in/out) blijft, de offset schuift de volgende kamer op.
                            joint = joint.offset(link.offset());
                        } else {
                            pending.add(new Pending(link.room(), entry, link.in(), part.terrain(), 1));
                        }
                    }
                }
            }
            sides.addAll(fillSides(part, slots, random, sizeOf));
        }
        List<Placed> all = new ArrayList<>(axis);
        // De kamers aan connectorblokken, breed na breed (zonder ketting: die kamers hebben geen eigen connector).
        for (int i = 0; i < pending.size() && i < MAX_ATTACHED; i++) {
            Pending next = pending.get(i);
            Vec3i size = sizeOf.apply(next.room());
            if (size == null) {
                throw new PlanException("A connector asks for room '" + next.room() + "', but there is no file for it.");
            }
            if (size.getX() % 2 == 0) {
                throw new PlanException("Room '" + next.room() + "' must have an odd width (now " + size.getX() + ").");
            }
            BlockPos origin = next.entry().offset(-(size.getX() - 1) / 2, -next.in(), 0);
            List<Integer> keep = new ArrayList<>();
            for (int k = 0; k < all.size(); k++) {
                keep.add(k);
            }
            all.add(new Placed(next.room(), origin, Rotation.NONE, next.terrain(), true, keep));
            // Een kamer die door een connector is neergezet, gebruikt haar eigen connector niet meer (geen ketting).
        }
        all.addAll(sides);
        return all;
    }

    /**
     * De zijplekken van dit stuk vullen: eerst elke verplichte zijkamer één keer, dan de rest uit de pool (elke soort hooguit
     * één keer), op willekeurige plekken; wat overblijft, blijft een dichte muur.
     */
    private static List<Placed> fillSides(BuildingRules.Part part, List<BlockPos[]> slots, Random random,
                                          Function<String, Vec3i> sizeOf) {
        if (slots.isEmpty() || (part.sideRequired().isEmpty() && part.sidePool().isEmpty())) {
            return List.of();
        }
        // Elke plek: [kamer-index][0 = west, 1 = oost].
        List<int[]> places = new ArrayList<>();
        for (int i = 0; i < slots.size(); i++) {
            places.add(new int[] {i, 0});
            places.add(new int[] {i, 1});
        }
        Collections.shuffle(places, random);
        List<String> rooms = new ArrayList<>(part.sideRequired());
        List<String> pool = new ArrayList<>(part.sidePool());
        Collections.shuffle(pool, random);
        rooms.addAll(pool);
        List<Placed> placed = new ArrayList<>();
        for (int i = 0; i < Math.min(rooms.size(), places.size()); i++) {
            String room = rooms.get(i);
            Vec3i size = sizeOf.apply(room);
            if (size == null) {
                throw new PlanException("No file for side room '" + room + "'.");
            }
            int c = (size.getX() - 1) / 2;
            int[] place = places.get(i);
            BlockPos door = slots.get(place[0])[place[1]];
            // Rij z = 1 van de zijkamer is de muur van de gang (de deur), rij z = 0 ligt één blok de gang in.
            if (place[1] == 1) {
                // Oost: de noordkant van de zijkamer kijkt naar het westen (naar de gang).
                placed.add(new Placed(room, door.offset(-1, 0, c), Rotation.COUNTERCLOCKWISE_90, part.terrain(), true));
            } else {
                // West: de noordkant van de zijkamer kijkt naar het oosten.
                placed.add(new Placed(room, door.offset(1, 0, -c), Rotation.CLOCKWISE_90, part.terrain(), true));
            }
        }
        return placed;
    }

    /** De kubus om het hele plan heen. */
    public static BoundingBox bounds(List<Placed> plan, Function<String, Vec3i> sizeOf) {
        BoundingBox box = null;
        for (Placed placed : plan) {
            BoundingBox one = placed.box(sizeOf.apply(placed.room()));
            box = box == null ? one : BoundingBox.encapsulatingBoxes(List.of(box, one)).orElse(box);
        }
        return box == null ? new BoundingBox(0, 0, 0, 0, 0, 0) : box;
    }
}
