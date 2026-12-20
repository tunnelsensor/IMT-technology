package com.senne.imttech.bouwwereld;

import com.senne.imttech.registry.ModBlockEntities;
import com.senne.imttech.structures.Connectors;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Wat een connectorblok onthoudt: de lijst "kamer dx dy dz" (zie {@link Connectors}). */
public class ConnectorBlockEntity extends BlockEntity {
    private List<Connectors.Link> links = new ArrayList<>();

    public ConnectorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CONNECTOR_BLOCK.get(), pos, state);
    }

    /** Buiten een kavel van de bouwwereld is het blok klaar met zijn werk (het plan las het al uit het bestand): weg ermee. */
    public static void serverTick(Level level, BlockPos pos, BlockState state, ConnectorBlockEntity block) {
        if (level.getGameTime() % 10 == 0 && !Bouwwereld.isRoomPlot(level, pos)) {
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public List<Connectors.Link> links() {
        return List.copyOf(links);
    }

    void setLinks(List<Connectors.Link> links) {
        this.links = new ArrayList<>(links);
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!links.isEmpty()) {
            tag.put("Links", Connectors.write(links));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        links = new ArrayList<>(Connectors.read(tag));
    }
}
