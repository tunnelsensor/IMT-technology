package com.senne.imttech.lan;

import com.senne.imttech.energy.PowerGrid;
import com.senne.imttech.registry.ModBlockEntities;
import com.senne.imttech.security.BaseTrust;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Hoofdstuk 158: de binnenkant van een Interdimensional Transmitter (zie TransmitterBlock): wie hem neerzette, en om de twee
 * seconden: betaalt hij zijn stroom? Dat staat dan in het blok (ONLINE), en Transmitters weet zo welke kernen een verbinding
 * met de andere dimensies hebben.
 */
public class TransmitterBlockEntity extends BlockEntity implements BaseTrust.Placed {
    private @Nullable UUID owner;
    private String ownerName = "";

    public TransmitterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.INTERDIMENSIONAL_TRANSMITTER.get(), pos, state);
    }

    @Override
    public @Nullable UUID owner() {
        return owner;
    }

    @Override
    public String ownerName() {
        return ownerName;
    }

    @Override
    public void setOwner(ServerPlayer player) {
        owner = player.getUUID();
        ownerName = player.getGameProfile().getName();
        setChanged();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) {
            Transmitters.loaded(server, worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level instanceof ServerLevel server) {
            Transmitters.unloaded(server, worldPosition);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level instanceof ServerLevel server) {
            Transmitters.unloaded(server, worldPosition);
        }
    }

    public void serverTick(ServerLevel level, BlockPos pos) {
        if ((level.getGameTime() + pos.hashCode()) % 40 == 0) {
            updateOnline(level);
        }
    }

    /**
     * Betaalt zijn stroom (van een stroomkabel, generator of PoE-kabel ernaast) en zet in het blok of dat lukte. Anders dan een
     * switch heeft hij altijd stroom nodig, ook met {@code [network] required = false}: zonder stroom geen verbinding met de
     * andere dimensies.
     */
    public void updateOnline(ServerLevel level) {
        BlockState state = getBlockState();
        if (!(state.getBlock() instanceof TransmitterBlock)) {
            return;
        }
        // Meteen bij de geladen transmitters (NeoForge roept onLoad pas de tick na het neerzetten aan).
        if (!isRemoved() && level.getBlockEntity(worldPosition) == this) {
            Transmitters.loaded(level, worldPosition);
        }
        float upkeep = TransmitterBlock.upkeep();
        boolean online = upkeep <= 0 || PowerGrid.pay(level, worldPosition, upkeep);
        if (online != state.getValue(TransmitterBlock.ONLINE)) {
            level.setBlock(worldPosition, state.setValue(TransmitterBlock.ONLINE, online),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        Transmitters.remember(level, worldPosition, online);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        tag.putString("OwnerName", ownerName);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        ownerName = tag.getString("OwnerName");
    }
}
