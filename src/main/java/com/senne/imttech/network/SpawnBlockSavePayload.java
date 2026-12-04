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
 * Bericht van speler naar server (hoofdstuk 165a, stap 5): "bewaar dit in het spawnblok". De server kijkt alles opnieuw na
 * (zie SpawnBlocks.save): wie het mag, de route, de modules en de code.
 *
 * @param pos  het blok
 * @param data Kind, Label, Squad, ProgName, Code, Modules, Dock, CardGroups, CardColour, Route
 */
public record SpawnBlockSavePayload(BlockPos pos, CompoundTag data) implements CustomPacketPayload {
    public static final Type<SpawnBlockSavePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "spawn_block_save"));

    public static final StreamCodec<ByteBuf, SpawnBlockSavePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SpawnBlockSavePayload::pos,
            ByteBufCodecs.COMPOUND_TAG, SpawnBlockSavePayload::data,
            SpawnBlockSavePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
