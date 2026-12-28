package com.senne.imttech.structures;

import com.senne.imttech.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Het connectorblok (/bw connector): een correctie (x, y, z) op de standaardregel van een gebouw. De volgende kamer komt
 * gewoon op de plek van in/out uit building.json, en daarna zoveel blokken verder: x = -1 is dus één blok terug in x. 0 0 0 =
 * de gewone regel. Komt een kamer een paar keer achter elkaar (de trap), dan geldt de correctie alleen van trap naar trap,
 * niet naar wat erna komt. De offset draait mee met het gebouw.
 */
public final class Connectors {
    private Connectors() {}

    public static final int MAX_OFFSET = 256;

    public static boolean allowed(BlockPos offset) {
        return Math.abs(offset.getX()) <= MAX_OFFSET && Math.abs(offset.getY()) <= MAX_OFFSET && Math.abs(offset.getZ()) <= MAX_OFFSET;
    }

    public static void write(CompoundTag tag, BlockPos offset) {
        if (!offset.equals(BlockPos.ZERO)) {
            tag.putInt("OffsetX", offset.getX());
            tag.putInt("OffsetY", offset.getY());
            tag.putInt("OffsetZ", offset.getZ());
        }
    }

    /** De oude lijst "Links" (kamer + afstand) telt niet meer mee: die getallen betekenden iets anders. */
    public static BlockPos read(CompoundTag tag) {
        return new BlockPos(tag.getInt("OffsetX"), tag.getInt("OffsetY"), tag.getInt("OffsetZ"));
    }

    /** De correctie van een kamer: die van haar connectorblokken samen (normaal is dat er één). */
    public static BlockPos of(StructureTemplate template) {
        BlockPos total = BlockPos.ZERO;
        for (StructureTemplate.StructureBlockInfo info : template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(),
                ModBlocks.CONNECTOR_BLOCK.get(), false)) {
            if (info.nbt() != null) {
                total = total.offset(read(info.nbt()));
            }
        }
        return total;
    }
}
