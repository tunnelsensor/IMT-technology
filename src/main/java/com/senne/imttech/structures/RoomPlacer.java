package com.senne.imttech.structures;

import com.senne.imttech.raven.BiebiaBunkerPiece;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Een toren of een bunker uit kamers neerzetten in een wereld die er al is (hoofdstuk 51): voor de showcase, de
 * screenshots en de tests. Bij het bouwen van de wereld gaat het via de structuren zelf (BiebiaTowerStructure en
 * BiebiaBunkerStructure); dit doet hetzelfde stapelen, maar dan meteen.
 */
public final class RoomPlacer {
    private RoomPlacer() {}

    /** Zet een willekeurige toren neer met zijn plein op {@code foot}; geeft de indeling terug (onder naar boven). */
    public static List<String> placeTower(ServerLevel level, BlockPos foot, Rotation rotation, Random random) {
        List<String> layout = TowerLayout.random(random);
        java.util.function.Function<String, net.minecraft.core.Vec3i> sizeOf =
                room -> level.getStructureManager().getOrCreate(TowerPiece.template(room)).getSize();
        for (int i = 0; i < layout.size(); i++) {
            place(level, TowerPiece.template(layout.get(i)), foot.above(TowerLayout.baseOf(layout, i, sizeOf)), rotation);
        }
        return layout;
    }

    /**
     * Hoofdstuk 165b: een nieuwe bunker van Biebia's neerzetten met zijn ingang (plan-punt (0, 0, 0): het midden van de
     * noordkant van de eerste kamer, op de loophoogte) op {@code entrance}, gedraaid met {@code turn}. Het gesteente eromheen
     * zet de oproeper zelf neer (voor de tests: een blok steen). Geeft de geplaatste kamers terug.
     */
    public static List<SpinePlan.Placed> placeRavenBunker(ServerLevel level, BlockPos entrance, Rotation turn, String variant,
                                                         Random random) {
        BuildingRules rules = BuildingRules.get(RavenBunkerPiece.BUILDING);
        if (rules == null) {
            return List.of();
        }
        java.util.function.Function<String, net.minecraft.core.Vec3i> sizeOf =
                room -> level.getStructureManager().getOrCreate(RavenBunkerPiece.template(room)).getSize();
        java.util.function.Function<String, List<Connectors.Connector>> connectorsOf =
                room -> Connectors.of(level.getStructureManager().getOrCreate(RavenBunkerPiece.template(room)));
        List<SpinePlan.Placed> placed = RavenBunkerStructure.placedAt(SpinePlan.plan(rules, variant, random, sizeOf, connectorsOf),
                entrance, turn);
        for (SpinePlan.Placed piece : placed) {
            placeTemplate(level, level.getStructureManager().getOrCreate(RavenBunkerPiece.template(piece.room())), piece.pos(),
                    piece.rotation(), piece.keepBoxes(placed, sizeOf));
        }
        return placed;
    }

    /** Zet een willekeurige bunker neer met zijn ingang op {@code entrance}, de berg in naar {@code rotation}. */
    public static List<String> placeBunker(ServerLevel level, BlockPos entrance, Rotation rotation, Random random) {
        List<String> layout = BunkerLayout.random(random);
        BlockPos origin = com.senne.imttech.raven.BiebiaBunkerStructure.originFor(entrance, rotation);
        for (int i = 0; i < layout.size(); i++) {
            BlockPos shift = StructureTemplate.transform(new BlockPos(0, 0, BunkerLayout.offsetOf(layout, i)), Mirror.NONE, rotation,
                    BlockPos.ZERO);
            place(level, BiebiaBunkerPiece.template(layout.get(i)), origin.offset(shift), rotation);
        }
        return layout;
    }

    /** Hoofdstuk 164: het End Lab, met de hoek van het bestand op {@code at} (de voorkant naar het noorden zonder draaiing). */
    public static void placeEndLab(ServerLevel level, BlockPos at, Rotation rotation) {
        place(level, EndLabPiece.TEMPLATE, at, rotation);
    }

    /** Eén kamer van de toren neerzetten (voor de screenshots van hoofdstuk 54: de generatorkamer alleen). */
    public static void placeRoom(ServerLevel level, String room, BlockPos at, Rotation rotation) {
        place(level, TowerPiece.template(room), at, rotation);
    }

    /** Eén stuk neerzetten, en de soldaten uit zijn markeringen erbij (zoals BiebiaBunkerPiece dat bij het bouwen doet). */
    private static void place(ServerLevel level, ResourceLocation template, BlockPos at, Rotation rotation) {
        placeTemplate(level, level.getStructureManager().getOrCreate(template), at, rotation);
    }

    /**
     * Hetzelfde voor een stuk dat niet uit de mod komt maar net uit de wereld gehaald is (hoofdstuk 165a: {@code /bw test}
     * in de bouwwereld zet een gebouw in elkaar uit de kamers zoals ze nu op hun kavel staan).
     */
    public static void placeTemplate(ServerLevel level, StructureTemplate structure, BlockPos at, Rotation rotation) {
        placeTemplate(level, structure, at, rotation, List.of());
    }

    /** Met {@code keep}: de kubussen van kamers waar dit stuk in steekt (connectorblok): daarin overschrijft haar lucht niets. */
    public static void placeTemplate(ServerLevel level, StructureTemplate structure, BlockPos at, Rotation rotation,
                                     List<net.minecraft.world.level.levelgen.structure.BoundingBox> keep) {
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation).setMirror(Mirror.NONE);
        if (!keep.isEmpty()) {
            settings.addProcessor(new KeepAir(keep));
        }
        structure.placeInWorld(level, at, at, settings, level.random, Block.UPDATE_CLIENTS);
        for (StructureTemplate.StructureBlockInfo info : structure.filterBlocks(at, settings, Blocks.STRUCTURE_BLOCK, true)) {
            CompoundTag nbt = info.nbt();
            if (nbt == null) {
                continue;
            }
            String metadata = nbt.getString("metadata");
            if (com.senne.imttech.raven.RavenRoutes.isSoldier(metadata)) {
                level.setBlock(info.pos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                BiebiaBunkerPiece.spawnSoldier(level, info.pos(), level.random,
                        com.senne.imttech.raven.RavenRoutes.route(metadata, info.pos(), rotation));
            } else if (com.senne.imttech.raven.RavenRoutes.isGuard(metadata)) {
                level.setBlock(info.pos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                TowerGuards.spawnGuard(level, info.pos(), level.random,
                        com.senne.imttech.raven.RavenRoutes.route(metadata, info.pos(), rotation));
            } else if (com.senne.imttech.raven.RavenRoutes.isEntry(metadata)) {
                level.setBlock(info.pos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                com.senne.imttech.raven.RavenSites.placeEntry(level, info.pos());
            }
        }
    }
}
