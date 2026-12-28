package com.senne.imttech.network;

import com.senne.imttech.ImtTech;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server naar speler: open het scherm van een connectorblok met zijn huidige correctie. */
public record ConnectorOpenPayload(BlockPos pos, BlockPos offset) implements CustomPacketPayload {
    public static final Type<ConnectorOpenPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "connector_open"));

    public static final StreamCodec<ByteBuf, ConnectorOpenPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ConnectorOpenPayload::pos,
            BlockPos.STREAM_CODEC, ConnectorOpenPayload::offset,
            ConnectorOpenPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
