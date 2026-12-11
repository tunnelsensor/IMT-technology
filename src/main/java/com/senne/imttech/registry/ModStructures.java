package com.senne.imttech.registry;

import com.senne.imttech.ImtTech;
import com.senne.imttech.raven.BiebiaBunkerPiece;
import com.senne.imttech.raven.BiebiaBunkerStructure;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Structuren met een eigen stukje Java.
 *
 * Het satellietwrak heeft dat niet nodig: dat staat gewoon op de grond, en dat regelen de JSON-bestanden in
 * data/imttech/worldgen. De Biebia's Industries-bunker moet IN een berg, met de ingang in een rotswand; zo'n plek
 * zoeken kan alleen met code (BiebiaBunkerStructure). Sinds hoofdstuk 51 (4 november) is ook de Biebia's Industries
 * Tower code (BiebiaTowerStructure): hij wordt uit kamers gestapeld, in een willekeurige volgorde.
 */
public final class ModStructures {
    private ModStructures() {}

    public static final DeferredRegister<StructureType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, ImtTech.MODID);
    public static final DeferredRegister<StructurePieceType> PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, ImtTech.MODID);

    public static final DeferredRegister<net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType<?>> PLACEMENTS =
            DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, ImtTech.MODID);

    /** De plaatsing "imttech:config_spread" in worldgen/structure_set: hoe vaak komt uit de config (ImtConfig.Worldgen). */
    public static final DeferredHolder<net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType<?>,
            net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType<com.senne.imttech.structures.ConfigSpreadPlacement>> CONFIG_SPREAD =
            PLACEMENTS.register("config_spread", () -> () -> com.senne.imttech.structures.ConfigSpreadPlacement.CODEC);

    /** Het soort structuur: "imttech:biebia_bunker" in worldgen/structure/biebia_bunker.json. */
    public static final DeferredHolder<StructureType<?>, StructureType<BiebiaBunkerStructure>> BIEBIA_BUNKER =
            TYPES.register("biebia_bunker", () -> () -> BiebiaBunkerStructure.CODEC);

    /** Het soort structuur: "imttech:biebia_tower" in worldgen/structure/biebia_tower.json (hoofdstuk 51). */
    public static final DeferredHolder<StructureType<?>, StructureType<com.senne.imttech.structures.BiebiaTowerStructure>> BIEBIA_TOWER =
            TYPES.register("biebia_tower", () -> () -> com.senne.imttech.structures.BiebiaTowerStructure.CODEC);

    /** Een stuk van de toren (een kamer, de lobby of de top), zodat de wereld het kan opslaan. */
    public static final DeferredHolder<StructurePieceType, StructurePieceType> TOWER_PIECE =
            PIECES.register("tower_piece", () -> (StructurePieceType.StructureTemplateType) com.senne.imttech.structures.TowerPiece::new);

    /** Hoofdstuk 164: het End Lab van Biebia's op de buitenste eilanden van de End ("imttech:end_lab"). */
    public static final DeferredHolder<StructureType<?>, StructureType<com.senne.imttech.structures.EndLabStructure>> END_LAB =
            TYPES.register("end_lab", () -> () -> com.senne.imttech.structures.EndLabStructure.CODEC);

    /** Het End Lab als stuk (één bestand), zodat de wereld het kan opslaan. */
    public static final DeferredHolder<StructurePieceType, StructurePieceType> END_LAB_PIECE =
            PIECES.register("end_lab", () -> (StructurePieceType.StructureTemplateType) com.senne.imttech.structures.EndLabPiece::new);

    /** Een stuk van de bunker (vroeger het hele .nbt-bestand, nu een zaal), zodat de wereld het kan opslaan. */
    public static final DeferredHolder<StructurePieceType, StructurePieceType> BIEBIA_BUNKER_PIECE =
            PIECES.register("biebia_bunker", () -> (StructurePieceType.StructureTemplateType) BiebiaBunkerPiece::new);

    /**
     * Hoofdstuk 165b: de nieuwe bunker van Biebia's ("imttech:raven_bunker"), uit kamers met regels in
     * structure/raven_bunker/building.json. De oude bunker hierboven blijft bestaan voor werelden waar hij al half staat.
     */
    public static final DeferredHolder<StructureType<?>, StructureType<com.senne.imttech.structures.RavenBunkerStructure>> RAVEN_BUNKER =
            TYPES.register("raven_bunker", () -> () -> com.senne.imttech.structures.RavenBunkerStructure.CODEC);

    /** Een kamer van de nieuwe bunker, zodat de wereld haar kan opslaan. */
    public static final DeferredHolder<StructurePieceType, StructurePieceType> RAVEN_BUNKER_PIECE =
            PIECES.register("raven_bunker", () -> (StructurePieceType) com.senne.imttech.structures.RavenBunkerPiece::new);
}
