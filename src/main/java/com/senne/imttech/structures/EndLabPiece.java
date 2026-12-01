package com.senne.imttech.structures;

import com.senne.imttech.ImtTech;
import com.senne.imttech.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * Het End Lab van Biebia's (hoofdstuk 164) als één stuk: data/imttech/structure/end_lab.nbt (zie tools/generate_end_lab.py),
 * gedraaid zoals EndLabStructure het koos. De soldaten en de bewaker met de staff-kaart staan erin als markeringen, net als
 * in de toren (zie TowerPiece).
 */
public class EndLabPiece extends TemplateStructurePiece {
    public static final ResourceLocation TEMPLATE = ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "end_lab");

    public EndLabPiece(StructureTemplateManager manager, BlockPos origin, Rotation rotation) {
        super(ModStructures.END_LAB_PIECE.get(), 0, manager, TEMPLATE, TEMPLATE.toString(), settings(rotation), origin);
    }

    /** Terug inladen uit een opgeslagen wereld. */
    public EndLabPiece(StructureTemplateManager manager, CompoundTag tag) {
        super(ModStructures.END_LAB_PIECE.get(), tag, manager, id -> settings(Rotation.valueOf(tag.getString("Rot"))));
    }

    static StructurePlaceSettings settings(Rotation rotation) {
        return new StructurePlaceSettings().setRotation(rotation).setMirror(Mirror.NONE);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Rot", placeSettings.getRotation().name());
    }

    @Override
    protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        java.util.List<BlockPos> route = com.senne.imttech.raven.RavenRoutes.route(name, pos, placeSettings.getRotation());
        if (com.senne.imttech.raven.RavenRoutes.isSoldier(name)) {
            com.senne.imttech.raven.BiebiaBunkerPiece.spawnSoldier(level, pos, random, route);
        } else if (com.senne.imttech.raven.RavenRoutes.isGuard(name)) {
            TowerGuards.spawnGuard(level, pos, random, route);
        }
    }
}
