package com.senne.imttech.network;

import com.senne.imttech.ImtTech;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Bericht van server naar speler (hoofdstuk 165a, stap 5): "open het scherm van dit spawnblok". De server keek al na of je
 * het mag (cheats, creative).
 *
 * @param pos  het blok
 * @param data wat erin staat (zie SpawnBlockEntity), plus de kant waar het naar kijkt en Biebia's standaardprogramma's
 */
public record SpawnBlockOpenPayload(BlockPos pos, CompoundTag data) implements CustomPacketPayload {
    public static final Type<SpawnBlockOpenPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "spawn_block_open"));

    public static final StreamCodec<ByteBuf, SpawnBlockOpenPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SpawnBlockOpenPayload::pos,
            ByteBufCodecs.COMPOUND_TAG, SpawnBlockOpenPayload::data,
            SpawnBlockOpenPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
