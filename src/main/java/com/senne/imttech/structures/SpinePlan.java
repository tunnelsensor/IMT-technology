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
 *   <li>Een zijkamer heeft haar deur in het midden van haar noordmuur (z = 1 tot 3), op hoogte 1. De eerste rij van die muur
 *   valt samen met de zijmuur van de gang (die wordt overschreven, met de deur erin). Rij z = 0 ligt in de gang zelf en
 *   blijft structure void, zodat de gang daar gang blijft. Is de plek leeg, dan blijft de muur van de gang dicht.</li>
 *   <li>Elke deur (jouw screenshot van 20 december): de muur is 3 dik, de doorgang 3 breed en 3 hoog, de laserzenders zitten
 *   opzij in de middelste laag, en de lezers hangen in de deuropening: die aan de buitenkant in de eerste laag, die aan de
 *   binnenkant in de derde, op hoogte 2. De doorgang moet als lucht (geen structure void) in het bestand staan.</li>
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
         * De kubussen van de kamers waar deze in steekt (verschoven met een connectorblok): daarbinnen overschrijft haar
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
        return plan(rules, variant, random, sizeOf, room -> BlockPos.ZERO);
    }

    /**
     * Hetzelfde, maar met de correctie van de connectorblokken ({@code offsetOf}: wat er in het bestand van een kamer staat,
     * zie {@link Connectors}). Staat een kamer een paar keer achter elkaar, dan geldt de correctie alleen tussen die kamers
     * onderling; bij een kamer die er maar één keer kan staan, voor de kamer die erna komt. Vanaf de eerste verschuiving
     * wist de lucht van een latere kamer niets van de eerdere kamers (zie KeepAir), voor als ze nu in elkaar steken.
     */
    public static List<Placed> plan(BuildingRules rules, String variant, Random random, Function<String, Vec3i> sizeOf,
                                    Function<String, BlockPos> offsetOf) {
        List<BuildingRules.Part> parts = new ArrayList<>(rules.entrances.getOrDefault(variant, List.of()));
        parts.addAll(rules.spine);
        List<Placed> axis = new ArrayList<>();
        List<Placed> sides = new ArrayList<>();
        BlockPos joint = BlockPos.ZERO;
        boolean shifted = false;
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
                List<Integer> keep = new ArrayList<>();
                for (int k = 0; shifted && k < axis.size(); k++) {
                    keep.add(k);
                }
                axis.add(new Placed(part.room(), origin, Rotation.NONE, part.terrain(), false, keep));
                // De vloer van een zijkamer ligt even hoog als de vloer van de gang op de plek waar je binnenkomt.
                int floor = origin.getY() + part.in() - 1;
                for (int slot : part.slots()) {
                    slots.add(new BlockPos[] {new BlockPos(origin.getX(), floor, origin.getZ() + slot),
                            new BlockPos(origin.getX() + size.getX() - 1, floor, origin.getZ() + slot)});
                }
                joint = origin.offset(c, part.out(), size.getZ());
                if (part.max() == 1 || i < count - 1) {
                    BlockPos offset = offsetOf.apply(part.room());
                    joint = joint.offset(offset);
                    shifted |= !offset.equals(BlockPos.ZERO);
                }
            }
            sides.addAll(fillSides(part, slots, random, sizeOf));
        }
        List<Placed> all = new ArrayList<>(axis);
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
