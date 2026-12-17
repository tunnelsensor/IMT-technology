package com.senne.imttech.network;

import com.senne.imttech.ImtTech;
import com.senne.imttech.logic.program.LogicProgram;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Bericht van server naar speler (hoofdstuk 141, jouw wens: "je kunt ook lokaal zonder server een programma maken op een
 * rc car"): de code die op de auto zelf staat, om te lezen en te schrijven. De knop Code op zijn scherm vraagt dit.
 *
 * @param entityId welke auto
 * @param owner    de naam van zijn eigenaar (voor de knop terug naar zijn scherm)
 * @param remote   true = via de RC Controller
 * @param open     true = de knop Code vroeg erom (open het scherm); false = het antwoord op Save (alleen bijwerken)
 * @param code     zijn code ("" bij een programma op slot: die krijgt niemand te zien)
 * @param locked   true = zijn programma is op slot (van een SD-kaart): niet te lezen en niet te veranderen
 * @param program  de naam van het RC program van de server waar de code een kopie van is, of "" bij eigen code
 * @param result   wat Save zei ("Saved on Digger", of de fout met zijn regel), of leeg
 * @param error    true = bewaren mislukte
 */
public record RcCarCodePayload(int entityId, String owner, boolean remote, boolean open, String code, boolean locked, String program,
                               String result, boolean error) implements CustomPacketPayload {
    public static final Type<RcCarCodePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "rc_car_code"));

    public static final StreamCodec<ByteBuf, RcCarCodePayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                ByteBufCodecs.VAR_INT.encode(buf, p.entityId());
                ByteBufCodecs.STRING_UTF8.encode(buf, p.owner());
                buf.writeBoolean(p.remote());
                buf.writeBoolean(p.open());
                ByteBufCodecs.stringUtf8(LogicProgram.MAX_SOURCE * 2).encode(buf, p.code());
                buf.writeBoolean(p.locked());
                ByteBufCodecs.STRING_UTF8.encode(buf, p.program());
                ByteBufCodecs.stringUtf8(600).encode(buf, p.result());
                buf.writeBoolean(p.error());
            },
            buf -> new RcCarCodePayload(ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf), buf.readBoolean(),
                    buf.readBoolean(), ByteBufCodecs.stringUtf8(LogicProgram.MAX_SOURCE * 2).decode(buf), buf.readBoolean(),
                    ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.stringUtf8(600).decode(buf), buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
