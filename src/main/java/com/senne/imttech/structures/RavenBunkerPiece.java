package com.senne.imttech.structures;

import com.senne.imttech.ImtTech;
import com.senne.imttech.registry.ModStructures;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.neoforge.common.world.PieceBeardifierModifier;

/**
 * Eén kamer van de nieuwe bunker van Biebia's (hoofdstuk 165b), uit {@code data/imttech/structure/raven_bunker/}.
 *
 * <p>Elke kamer zegt zelf hoe het gesteente eromheen moet (NeoForge laat een stuk dat per stuk kiezen): diep onder de grond
 * "encapsulate" (rondom dicht, zodat er geen grot in de gang uitkomt), bij de ingang "none" (anders groeide er een heuvel
 * boven het luik). Water in het gesteente stroomt niet in de blokken van de kamer (IGNORE_WATERLOGGING).
 *
 * <p>Soldaten, bewakers, robots en de plek waar versterking binnenkomt staan als spawnblok in de kamer (hoofdstuk 165a stap 5);
 * die zetten bij hun eerste tick zelf neer wat erbij hoort. Oude markeringen (structure blocks met raven_soldier enz.) werken
 * ook nog, zoals in de oude bunker.
 */
public class RavenBunkerPiece extends TemplateStructurePiece implements PieceBeardifierModifier {
    /** Het gebouw: zijn kamers staan in structure/raven_bunker/, zijn regels in structure/raven_bunker/building.json. */
    public static final String BUILDING = "raven_bunker";

    private final TerrainAdjustment terrain;
    /** De kubussen van de kamers waar deze in steekt (connectorblok): daarin overschrijft haar lucht niets (zie KeepAir). */
    private final List<BoundingBox> keep;

    public RavenBunkerPiece(StructureTemplateManager manager, String room, BlockPos origin, Rotation rotation, TerrainAdjustment terrain) {
        this(manager, room, origin, rotation, terrain, List.of());
    }

    public RavenBunkerPiece(StructureTemplateManager manager, String room, BlockPos origin, Rotation rotation, TerrainAdjustment terrain,
                            List<BoundingBox> keep) {
        super(ModStructures.RAVEN_BUNKER_PIECE.get(), 0, manager, template(room), template(room).toString(), settings(rotation, keep), origin);
        this.terrain = terrain;
        this.keep = List.copyOf(keep);
    }

    /** Terug inladen uit een opgeslagen wereld. */
    public RavenBunkerPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(ModStructures.RAVEN_BUNKER_PIECE.get(), tag, context.structureTemplateManager(),
                id -> settings(Rotation.valueOf(tag.getString("Rot")), readKeep(tag)));
        TerrainAdjustment read = TerrainAdjustment.NONE;
        for (TerrainAdjustment value : TerrainAdjustment.values()) {
            if (value.getSerializedName().equals(tag.getString("Terrain"))) {
                read = value;
            }
        }
        this.terrain = read;
        this.keep = readKeep(tag);
    }

    private static List<BoundingBox> readKeep(CompoundTag tag) {
        List<BoundingBox> boxes = new ArrayList<>();
        for (Tag element : tag.getList("Keep", Tag.TAG_INT_ARRAY)) {
            int[] v = ((IntArrayTag) element).getAsIntArray();
            if (v.length == 6) {
                boxes.add(new BoundingBox(v[0], v[1], v[2], v[3], v[4], v[5]));
            }
        }
        return boxes;
    }

    /** Welke kamer dit stuk is ("hatch", "corridor", ...): het laatste deel van de naam van zijn bestand. */
    public String room() {
        return templateName.substring(templateName.lastIndexOf('/') + 1);
    }

    /** Het bestand van een kamer: imttech:raven_bunker/&lt;kamer&gt;. */
    public static ResourceLocation template(String room) {
        return ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, BUILDING + "/" + room);
    }

    public static StructurePlaceSettings settings(Rotation rotation) {
        return settings(rotation, List.of());
    }

    public static StructurePlaceSettings settings(Rotation rotation, List<BoundingBox> keep) {
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation).setMirror(Mirror.NONE)
                .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
        if (!keep.isEmpty()) {
            settings.addProcessor(new KeepAir(keep));
        }
        return settings;
    }

    /** "none", "encapsulate", "bury", ... uit building.json. */
    public static TerrainAdjustment terrain(String name) {
        for (TerrainAdjustment value : TerrainAdjustment.values()) {
            if (value.getSerializedName().equals(name)) {
                return value;
            }
        }
        return TerrainAdjustment.ENCAPSULATE;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Rot", placeSettings.getRotation().name());
        tag.putString("Terrain", terrain.getSerializedName());
        if (!keep.isEmpty()) {
            ListTag list = new ListTag();
            for (BoundingBox box : keep) {
                list.add(new IntArrayTag(new int[] {box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()}));
            }
            tag.put("Keep", list);
        }
    }

    @Override
    protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        if (com.senne.imttech.raven.RavenRoutes.isSoldier(name)) {
            com.senne.imttech.raven.BiebiaBunkerPiece.spawnSoldier(level, pos, random,
                    com.senne.imttech.raven.RavenRoutes.route(name, pos, placeSettings.getRotation()));
        } else if (com.senne.imttech.raven.RavenRoutes.isEntry(name)) {
            com.senne.imttech.raven.RavenSites.placeEntry(level, pos);
        }
    }

    // ================================================================ het gesteente eromheen (NeoForge)

    @Override
    public BoundingBox getBeardifierBox() {
        return boundingBox;
    }

    @Override
    public TerrainAdjustment getTerrainAdjustment() {
        return terrain;
    }

    @Override
    public int getGroundLevelDelta() {
        return 0;
    }
}
