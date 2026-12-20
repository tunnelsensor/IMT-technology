package com.senne.imttech.network;

import com.senne.imttech.ImtTech;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Speler naar server: bewaar de lijst: het connectorblok en zijn lijst ("kamer dx dy dz" per regel, zie Connectors). */
public record ConnectorSavePayload(BlockPos pos, String text) implements CustomPacketPayload {
    public static final Type<ConnectorSavePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "connector_save"));

    public static final StreamCodec<ByteBuf, ConnectorSavePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ConnectorSavePayload::pos,
            ByteBufCodecs.stringUtf8(4000), ConnectorSavePayload::text,
            ConnectorSavePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
