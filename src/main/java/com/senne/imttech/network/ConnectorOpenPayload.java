package com.senne.imttech.network;

import com.senne.imttech.ImtTech;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server naar speler: open het scherm: het connectorblok en zijn lijst ("kamer dx dy dz" per regel, zie Connectors). */
public record ConnectorOpenPayload(BlockPos pos, String text, List<String> rooms) implements CustomPacketPayload {
    public static final Type<ConnectorOpenPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "connector_open"));

    public static final StreamCodec<ByteBuf, ConnectorOpenPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ConnectorOpenPayload::pos,
            ByteBufCodecs.stringUtf8(4000), ConnectorOpenPayload::text,
            ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(64)), ConnectorOpenPayload::rooms,
            ConnectorOpenPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
