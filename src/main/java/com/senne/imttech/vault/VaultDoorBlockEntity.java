package com.senne.imttech.vault;

import com.senne.imttech.registry.ModBlockEntities;
import com.senne.imttech.security.BaseTrust;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Wat een deurmotor onthoudt (hoofdstuk 167): van wie hij is. Alleen die en vertrouwde spelers veranderen zijn maat. */
public class VaultDoorBlockEntity extends BlockEntity implements BaseTrust.Placed {
    private @Nullable UUID owner;
    private String ownerName = "";
    /** De schuifbeweging (hoofdstuk 179): wanneer ze begon (spel-tijd), hoe lang ze duurt, en of de deur dichtgaat. */
    private long slideStart = -1000;
    private int slideTicks;
    private boolean closing;

    /** Alleen op de client: {gat, rijen, deze rij van onderaf}, af en toe opnieuw uitgerekend door de renderer. */
    public int[] drawnShape;
    public long drawnShapeAt;

    public VaultDoorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.VAULT_DOOR.get(), pos, state);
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

    /** De server laat de deur schuiven: dicht (de bladen komen naar het midden) of open (ze gaan terug naar de zijkanten). */
    public void startSlide(boolean closing, int ticks) {
        this.closing = closing;
        this.slideTicks = Math.max(1, ticks);
        this.slideStart = level == null ? 0 : level.getGameTime();
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    /** Hoe ver de bladen zijn: 0 = helemaal terug in de zijkanten, 1 = in het midden (dicht). */
    public float closedness(float partialTick) {
        if (level == null || slideTicks <= 0) {
            return getBlockState().getValue(VaultDoorBlock.OPEN) ? 0f : 1f;
        }
        float t = Math.max(0f, Math.min(1f, (level.getGameTime() - slideStart + partialTick) / slideTicks));
        return closing ? t : 1f - t;
    }

    /** Is de schuifbeweging nog bezig (spel-tijd)? */
    public boolean sliding() {
        return level != null && level.getGameTime() < slideStart + slideTicks;
    }

    /** Hoeveel ticks de schuifbeweging nog duurt (0 als ze klaar is). */
    public int slideTicksLeft() {
        return level == null ? 0 : (int) Math.max(0, slideStart + slideTicks - level.getGameTime());
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        tag.putString("OwnerName", ownerName);
        tag.putLong("SlideStart", slideStart);
        tag.putInt("SlideTicks", slideTicks);
        tag.putBoolean("Closing", closing);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        ownerName = tag.getString("OwnerName");
        slideStart = tag.contains("SlideStart") ? tag.getLong("SlideStart") : -1000;
        slideTicks = tag.getInt("SlideTicks");
        closing = tag.getBoolean("Closing");
    }
}
