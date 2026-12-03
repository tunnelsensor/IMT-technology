package com.senne.imttech.bouwwereld;

import com.senne.imttech.raven.BiebiaBunkerStructure;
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
        List<String> layout;
        try {
            layout = layout(kavels, building, wanted);
        } catch (IllegalArgumentException e) {
            return new Result(e.getMessage(), null);
        }
        BoundingBox box;
        BlockPos standAt;
        if (building.equals("tower")) {
            List<String> rooms = layout.stream().map(room -> room.substring("tower/".length())).toList();
            box = null;
            for (int i = 0; i < layout.size(); i++) {
                box = include(box, placePiece(level, kavels, layout.get(i), spot.above(TowerLayout.baseOf(i)), Rotation.NONE));
            }
            standAt = spot.offset(-4, 0, -4);
            kavels.setTestBox(box);
            return new Result("Test tower: " + String.join(", ", rooms), standAt);
        }
        if (building.equals("bunker")) {
            List<String> rooms = layout.stream().map(room -> room.substring("bunker/".length())).toList();
            BlockPos origin = BiebiaBunkerStructure.originFor(spot.below(), Rotation.NONE);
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

    /** Welke kamers, in welke volgorde: wat je vroeg (met de vaste kamers erbij), of een willekeurige indeling. */
    private static List<String> layout(Kavels kavels, String building, List<String> wanted) {
        List<String> result = new ArrayList<>();
        Random random = new Random();
        if (building.equals("tower")) {
            List<String> rooms = wanted.isEmpty() ? TowerLayout.random(random) : withEnds(TowerLayout.LOBBY, wanted, TowerLayout.TOP);
            rooms.forEach(room -> result.add("tower/" + room));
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
        Kavels.Kavel kavel = kavels.get(room);
        CompoundTag tag = KamerBestand.capture(level, kavel.origin(), kavel.size(), KamerBestand.read(room));
        StructureTemplate template = KamerBestand.template(level, tag);
        RoomPlacer.placeTemplate(level, template, at, rotation);
        Vec3i size = template.getSize(rotation);
        return BoundingBox.fromCorners(at, at.offset(size).offset(-1, -1, -1));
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
