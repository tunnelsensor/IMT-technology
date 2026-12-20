package com.senne.imttech.structures;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.Nullable;

/**
 * Voor een kamer die in een andere kamer steekt (connectorblok met een negatieve offset): binnen de kubus van die andere kamers
 * overschrijft de lucht van deze kamer niets, alleen haar echte blokken. Zo kan een trap door een gang heen steken zonder dat
 * de gang een gat in zijn vloer krijgt. Buiten die kubussen graaft de lucht gewoon, zoals altijd.
 *
 * <p>Wordt alleen als verwerker aan de plaatsinstellingen gehangen (nooit opgeslagen), dus het type is het lege "nop".
 */
public final class KeepAir extends StructureProcessor {
    private final List<BoundingBox> boxes;

    public KeepAir(List<BoundingBox> boxes) {
        this.boxes = List.copyOf(boxes);
    }

    @Override
    public StructureTemplate.@Nullable StructureBlockInfo processBlock(LevelReader level, BlockPos offset, BlockPos pos,
                                                                       StructureTemplate.StructureBlockInfo raw,
                                                                       StructureTemplate.StructureBlockInfo relative,
                                                                       StructurePlaceSettings settings) {
        if (relative.state().isAir() || relative.state().is(Blocks.STRUCTURE_VOID)) {
            for (BoundingBox box : boxes) {
                if (box.isInside(relative.pos())) {
                    return null;
                }
            }
        }
        return relative;
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return StructureProcessorType.NOP;
    }
}
