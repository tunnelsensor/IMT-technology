package com.senne.imttech.bouwwereld;

import com.senne.imttech.dla.DlaClassicBunkerStructure;
import com.senne.imttech.structures.BunkerLayout;
import com.senne.imttech.structures.RoomPlacer;
import com.senne.imttech.structures.TowerLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * {@code /bw test}: een heel gebouw in elkaar zetten uit de kamers zoals ze nu op hun kavel staan (niet uit de
 * bestanden), op een testplek ten noorden van de straten. Daar is het echt: de kabels van de kamers sluiten op elkaar
 * aan, de kern zet zijn robots en drones neer, de soldaten lopen hun route. Wat je op de testplek verandert, wordt niet
 * opgeslagen.
 *
 * <p>De toren en de bunker stapelen zoals het echte spel (TowerLayout.baseOf, BunkerLayout.offsetOf); een ander gebouw
 * uit één stuk (het End Lab, het satellietwrak) komt gewoon neer. Gebouwen met eigen regels volgen in stap 6.
 */
public final class TestGebouw {
    private TestGebouw() {}

    /** Hoever ten noorden van de straten de testplek ligt. */
    private static final int TEST_Z = -170;

    /** Wat er gebeurde, voor het bericht in de chat. */
    public record Result(String message, @Nullable BlockPos standAt) {}

    public static Result build(ServerLevel level, String building, List<String> wanted) {
        Kavels kavels = Kavels.get(level);
        clear(level);
        int ground = kavels.groundY();
        BlockPos spot = new BlockPos(0, ground, TEST_Z);
        com.senne.imttech.structures.BuildingRules spineRules = com.senne.imttech.structures.BuildingRules.get(building);
        if (spineRules != null && spineRules.stack.equals("spine")) {
            return buildSpine(level, kavels, building, spineRules, wanted, spot);
        }
        List<String> layout;
        try {
            layout = layout(kavels, building, wanted);
        } catch (IllegalArgumentException e) {
            return new Result(e.getMessage(), null);
        }
        BoundingBox box;
        BlockPos standAt;
        if (building.equals("dla_tower")) {
            List<String> rooms = layout.stream().map(room -> room.substring("dla_tower/".length())).toList();
            // Hoofdstuk 165a stap 6: de hoogte van elke verdieping uit haar kavel (zoals hij nu is).
            java.util.function.Function<String, Vec3i> sizeOf = room -> kavels.get("dla_tower/" + room).size();
            box = null;
            for (int i = 0; i < layout.size(); i++) {
                box = include(box, placePiece(level, kavels, layout.get(i), spot.above(TowerLayout.baseOf(rooms, i, sizeOf)), Rotation.NONE));
            }
            standAt = spot.offset(-4, 0, -4);
            kavels.setTestBox(box);
            return new Result("Test tower: " + String.join(", ", rooms), standAt);
        }
        if (building.equals("bunker")) {
            List<String> rooms = layout.stream().map(room -> room.substring("bunker/".length())).toList();
            BlockPos origin = DlaClassicBunkerStructure.originFor(spot.below(), Rotation.NONE);
            box = mountain(level, kavels, layout, origin, ground);
            for (int i = 0; i < layout.size(); i++) {
                BlockPos shift = StructureTemplate.transform(new BlockPos(0, 0, BunkerLayout.offsetOf(rooms, i)), Mirror.NONE,
                        Rotation.NONE, BlockPos.ZERO);
                box = include(box, placePiece(level, kavels, layout.get(i), origin.offset(shift), Rotation.NONE));
            }
            kavels.setTestBox(box);
            return new Result("Test bunker: " + String.join(", ", rooms), spot.offset(0, 0, -6));
        }
        // Een ander gebouw: de kamers naast elkaar (eigen regels per gebouw komen in stap 6).
        box = null;
        int x = 0;
        for (String room : layout) {
            BoundingBox placed = placePiece(level, kavels, room, spot.offset(x, 0, 0), Rotation.NONE);
            box = include(box, placed);
            x += placed.getXSpan() + 2;
        }
        kavels.setTestBox(box);
        return new Result("Test " + building + ": " + String.join(", ", layout), spot.offset(-4, 0, -6));
    }

    /**
     * Hoofdstuk 165b: een gebouw met een ruggengraat (de nieuwe bunker) uit zijn regels (building.json) en de kamers zoals ze
     * nu op hun kavel staan. De bouwwereld is plat (de grond ligt vlak boven de bodem), dus de bunker zweeft: de diepste kamer
     * net boven het gras, het luik bovenaan op een eilandje gras. Hij loopt naar het noorden, weg van de straten. Met
     * {@code /bw test dla_bunker mountain} de variant met de deur in de rotswand.
     */
    private static Result buildSpine(ServerLevel level, Kavels kavels, String building,
                                     com.senne.imttech.structures.BuildingRules rules, List<String> wanted, BlockPos spot) {
        String variant = wanted.isEmpty() ? rules.entrances.keySet().stream().findFirst().orElse("") : wanted.getFirst();
        if (!rules.entrances.containsKey(variant)) {
            return new Result("Unknown variant '" + variant + "'. Choose: " + String.join(", ", rules.entrances.keySet()), null);
        }
        java.util.function.Function<String, Vec3i> sizeOf = room -> {
            Kavels.Kavel kavel = kavels.get(building + "/" + room);
            return kavel == null ? null : kavel.size();
        };
        List<com.senne.imttech.structures.SpinePlan.Placed> plan;
        try {
            // De connectorblokken van elke kamer zoals ze nu op haar kavel staan.
            java.util.Map<String, List<com.senne.imttech.structures.Connectors.Connector>> connectors = new java.util.HashMap<>();
            plan = com.senne.imttech.structures.SpinePlan.plan(rules, variant, new Random(), sizeOf, room -> connectors.computeIfAbsent(room, r -> {
                Kavels.Kavel kavel = kavels.get(building + "/" + r);
                if (kavel == null) {
                    return List.of();
                }
                CompoundTag tag = KamerBestand.capture(level, kavel.origin(), kavel.size(), KamerBestand.read(building + "/" + r));
                return com.senne.imttech.structures.Connectors.of(KamerBestand.template(level, tag));
            }));
        } catch (com.senne.imttech.structures.SpinePlan.PlanException e) {
            return new Result(e.getMessage(), null);
        }
        Rotation turn = Rotation.CLOCKWISE_180;
        List<com.senne.imttech.structures.SpinePlan.Placed> turned = plan.stream().map(p -> p.inWorld(BlockPos.ZERO, turn)).toList();
        BoundingBox bounds = com.senne.imttech.structures.SpinePlan.bounds(turned, sizeOf);
        // De diepste kamer twee blokken boven het gras; de ingang (plan-punt 0,0,0) op de testplek.
        BlockPos shift = new BlockPos(spot.getX(), spot.getY() + 2 - bounds.minY(), spot.getZ());
        // Eerst ruim leegmaken (een vorige opbouw kon anders liggen: andere kamers, een andere variant).
        BoundingBox room = bounds.moved(shift.getX(), shift.getY(), shift.getZ()).inflatedBy(16);
        KamerBestand.clear(level, new BoundingBox(room.minX(), Math.max(room.minY(), spot.getY()), room.minZ(), room.maxX(),
                room.maxY(), room.maxZ()));
        BoundingBox box = null;
        List<String> rooms = new ArrayList<>();
        LAST_ROOMS.clear();
        for (com.senne.imttech.structures.SpinePlan.Placed placed : turned) {
            BoundingBox one = placePiece(level, kavels, building + "/" + placed.room(), placed.pos().offset(shift), placed.rotation(),
                    placed.keepBoxes(turned, sizeOf).stream().map(b -> b.moved(shift.getX(), shift.getY(), shift.getZ())).toList());
            box = include(box, one);
            rooms.add(placed.room());
            LAST_ROOMS.add(java.util.Map.entry(placed.room(), one));
        }
        // Een eilandje gras rond de ingang, om op te staan (het luik ligt anders in de lucht).
        com.senne.imttech.structures.SpinePlan.Placed first = turned.getFirst();
        BoundingBox entrance = first.box(sizeOf.apply(first.room())).moved(shift.getX(), shift.getY(), shift.getZ());
        // Ondergronds ligt de grondlaag van het luik twee lagen onder zijn bovenkant (zie DlaBunkerStructure.surfaceLayer).
        int islandY = variant.equals("underground") ? entrance.maxY() - 2 : shift.getY() - 1;
        BoundingBox island = new BoundingBox(entrance.minX() - 6, islandY, entrance.minZ() - 6, entrance.maxX() + 6, islandY,
                entrance.maxZ() + 6);
        for (BlockPos pos : BlockPos.betweenClosed(island.minX(), islandY, island.minZ(), island.maxX(), islandY, island.maxZ())) {
            // Ook in het vak van het luik: in een echte wereld ligt daar de natuurlijke grond (het bestand laat die plekken leeg).
            if (level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        box = include(box, island);
        kavels.setTestBox(box);
        BlockPos standAt = new BlockPos((entrance.minX() + entrance.maxX()) / 2, islandY + 1, entrance.maxZ() + 4);
        return new Result("Test " + building + " (" + variant + "): " + String.join(", ", rooms), standAt);
    }

    /** De kamers van de laatste testopbouw met een ruggengraat (voor {@code /bw goto}), in de volgorde van het plan. */
    private static final List<java.util.Map.Entry<String, BoundingBox>> LAST_ROOMS = new ArrayList<>();

    /**
     * {@code /bw goto <room> [n]}: naar binnen in een kamer van de laatste testopbouw (de n-de als hij er meer is, zoals de
     * gang), op de vloer in het midden, kijkend naar het noorden (dieper de bunker in). Null als die kamer er niet is.
     */
    public static @Nullable BlockPos inside(ServerLevel level, String room, int index) {
        int seen = 0;
        for (java.util.Map.Entry<String, BoundingBox> entry : LAST_ROOMS) {
            if (!entry.getKey().equals(room) || seen++ != index) {
                continue;
            }
            BoundingBox box = entry.getValue();
            int x = (box.minX() + box.maxX()) / 2;
            int z = (box.minZ() + box.maxZ()) / 2;
            for (int y = box.minY() + 1; y < box.maxY(); y++) {
                BlockPos pos = new BlockPos(x, y, z);
                if (level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
                        && level.getBlockState(pos.below()).blocksMotion()) {
                    return pos;
                }
            }
            return new BlockPos(x, box.minY() + 1, z);
        }
        return null;
    }

    /** Welke kamers, in welke volgorde: wat je vroeg (met de vaste kamers erbij), of een willekeurige indeling. */
    private static List<String> layout(Kavels kavels, String building, List<String> wanted) {
        List<String> result = new ArrayList<>();
        Random random = new Random();
        if (building.equals("dla_tower")) {
            List<String> rooms = wanted.isEmpty() ? TowerLayout.random(random) : withEnds(TowerLayout.LOBBY, wanted, TowerLayout.TOP);
            rooms.forEach(room -> result.add("dla_tower/" + room));
        } else if (building.equals("bunker")) {
            List<String> rooms = wanted.isEmpty() ? BunkerLayout.random(random) : withEnds(BunkerLayout.ENTRANCE, wanted, BunkerLayout.VAULT);
            rooms.forEach(room -> result.add("bunker/" + room));
        } else {
            for (Kavels.Kavel kavel : kavels.all()) {
                if (kavel.building().equals(building) && (wanted.isEmpty() || wanted.contains(roomOf(kavel.name())))) {
                    result.add(kavel.name());
                }
            }
        }
        if (result.isEmpty()) {
            throw new IllegalArgumentException("No rooms for building '" + building + "'.");
        }
        for (String room : result) {
            if (kavels.get(room) == null) {
                throw new IllegalArgumentException("Unknown room: " + room + " (see /bw list)");
            }
        }
        return result;
    }

    private static List<String> withEnds(String first, List<String> middle, String last) {
        List<String> rooms = new ArrayList<>();
        rooms.add(first);
        for (String room : middle) {
            if (!room.equals(first) && !room.equals(last)) {
                rooms.add(room);
            }
        }
        rooms.add(last);
        return rooms;
    }

    static String roomOf(String name) {
        return name.contains("/") ? name.substring(name.indexOf('/') + 1) : name;
    }

    /** Eén kamer van zijn kavel halen (zoals hij nu is) en op de testplek zetten, met soldaten en kabels. */
    private static BoundingBox placePiece(ServerLevel level, Kavels kavels, String room, BlockPos at, Rotation rotation) {
        return placePiece(level, kavels, room, at, rotation, List.of());
    }

    private static BoundingBox placePiece(ServerLevel level, Kavels kavels, String room, BlockPos at, Rotation rotation,
                                          List<BoundingBox> keep) {
        Kavels.Kavel kavel = kavels.get(room);
        CompoundTag tag = KamerBestand.capture(level, kavel.origin(), kavel.size(), KamerBestand.read(room));
        StructureTemplate template = KamerBestand.template(level, tag);
        RoomPlacer.placeTemplate(level, template, at, rotation, keep);
        // Gedraaid ligt een kamer niet meer "naar plus" vanaf zijn hoek (hoofdstuk 165b: de bunker is 180 graden gedraaid).
        return template.getBoundingBox(new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings()
                .setRotation(rotation).setMirror(Mirror.NONE), at);
    }

    /** Een berg van steen rond de bunker (de bouwwereld is plat); de kamers graven hun gangen er zelf in uit. */
    private static BoundingBox mountain(ServerLevel level, Kavels kavels, List<String> layout, BlockPos origin, int ground) {
        int width = 0;
        int height = 0;
        int depth = 0;
        for (String room : layout) {
            Vec3i size = kavels.get(room).size();
            width = Math.max(width, size.getX());
            height = Math.max(height, size.getY());
            depth += size.getZ();
        }
        BoundingBox box = new BoundingBox(origin.getX() - 6, ground - 1, origin.getZ(), origin.getX() + width + 5,
                Math.max(ground, origin.getY() + height + 5), origin.getZ() + depth + 5);
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        return box;
    }

    private static BoundingBox include(@Nullable BoundingBox box, BoundingBox more) {
        return box == null ? more : BoundingBox.encapsulatingBoxes(List.of(box, more)).orElse(box);
    }

    /** De vorige test weghalen: blokken, kabels, en alle wezens in de buurt (drones vliegen ver). Het gras terug. */
    public static boolean clear(ServerLevel level) {
        Kavels kavels = Kavels.get(level);
        BoundingBox box = kavels.testBox();
        if (box == null) {
            return false;
        }
        KamerBestand.clear(level, box);
        for (Entity entity : level.getEntities((Entity) null, AABB.of(box).inflate(48), entity -> !(entity instanceof Player))) {
            entity.discard();
        }
        int ground = kavels.groundY();
        int bottom = Math.max(box.minY(), level.getMinBuildHeight() + 1);
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int y = bottom; y < ground; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, (y == ground - 1 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
        kavels.setTestBox(null);
        return true;
    }
}
