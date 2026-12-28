package com.senne.imttech.bouwwereld;

import com.senne.imttech.registry.ModBlockEntities;
import com.senne.imttech.structures.Connectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Wat een connectorblok onthoudt: de correctie x, y, z (zie {@link Connectors}). */
public class ConnectorBlockEntity extends BlockEntity {
    private BlockPos offset = BlockPos.ZERO;

    public ConnectorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CONNECTOR_BLOCK.get(), pos, state);
    }

    /** Buiten een kavel van de bouwwereld is het blok klaar met zijn werk (het plan las het al uit het bestand): weg ermee. */
    public static void serverTick(Level level, BlockPos pos, BlockState state, ConnectorBlockEntity block) {
        if (level.getGameTime() % 10 == 0 && !Bouwwereld.isRoomPlot(level, pos)) {
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public BlockPos offset() {
        return offset;
    }

    void setOffset(BlockPos offset) {
        this.offset = offset;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        Connectors.write(tag, offset);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        offset = Connectors.read(tag);
    }
}
