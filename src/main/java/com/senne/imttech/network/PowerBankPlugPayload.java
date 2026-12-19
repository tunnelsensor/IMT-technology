package com.senne.imttech.network;

import com.senne.imttech.ImtTech;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Bericht van speler naar server (hoofdstuk 177): de draad van de powerbank in deze plek van je inventaris is ingestoken of eruit gehaald. */
public record PowerBankPlugPayload(int slot, boolean plugged) implements CustomPacketPayload {
    public static final Type<PowerBankPlugPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "power_bank_plug"));

    public static final StreamCodec<ByteBuf, PowerBankPlugPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PowerBankPlugPayload::slot,
            ByteBufCodecs.BOOL, PowerBankPlugPayload::plugged,
            PowerBankPlugPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
