package com.senne.imttech.network;

import com.senne.imttech.ImtTech;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Bericht van server naar speler: "open het scherm van dit relais" (je klikte erop, en het is van jou).
 *
 * Sinds hoofdstuk 158 staat de naam van een relais in het netwerkboek van zijn kern, niet in jouw lijst: de server stuurt
 * daarom mee hoe het heet, in welke groep het zit en bij welk netwerk het hoort.
 *
 * @param pos       waar het relais staat
 * @param name      hoe het heet in zijn netwerk ("" als het nog in geen netwerk zit)
 * @param group     zijn groep, met de groepen erboven ("base › restricted"), of "" (geen groep)
 * @param host      de naam van zijn kern, of "" als het bij geen kern hoort
 * @param network   hoofdstuk 112: {@link #NO_NEED} (het heeft geen netwerkkabel nodig), {@link #ONLINE} (het hangt aan een
 *                  netwerk) of {@link #OFFLINE} (het heeft er een nodig en heeft er geen)
 * @param mayRename mag jij zijn naam in dat netwerk veranderen (zie Networks.mayName)?
 */
public record RelayEditPayload(BlockPos pos, String name, String group, String host, int network, boolean mayRename)
        implements CustomPacketPayload {
    /** Het scherm weet het niet (geopend vanuit je lijst, niet bij het relais zelf): dan toont het niets. */
    public static final int UNKNOWN = 0;
    public static final int NO_NEED = 1;
    public static final int ONLINE = 2;
    public static final int OFFLINE = 3;

    public static final Type<RelayEditPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "relay_edit"));

    public static final StreamCodec<ByteBuf, RelayEditPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, RelayEditPayload::pos,
            ByteBufCodecs.stringUtf8(64), RelayEditPayload::name,
            ByteBufCodecs.stringUtf8(512), RelayEditPayload::group,
            ByteBufCodecs.stringUtf8(64), RelayEditPayload::host,
            ByteBufCodecs.VAR_INT, RelayEditPayload::network,
            ByteBufCodecs.BOOL, RelayEditPayload::mayRename,
            RelayEditPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
