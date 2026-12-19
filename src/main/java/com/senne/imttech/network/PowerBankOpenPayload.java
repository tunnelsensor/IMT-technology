package com.senne.imttech.network;

import com.senne.imttech.ImtTech;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Bericht van server naar speler (hoofdstuk 177): open het scherm om je powerbank in je bril te steken (de plek in je inventaris). */
public record PowerBankOpenPayload(int slot) implements CustomPacketPayload {
    public static final Type<PowerBankOpenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "power_bank_open"));

    public static final StreamCodec<ByteBuf, PowerBankOpenPayload> STREAM_CODEC = ByteBufCodecs.VAR_INT
            .map(PowerBankOpenPayload::new, PowerBankOpenPayload::slot);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
