package com.senne.imttech.network;

import com.senne.imttech.ImtTech;
import com.senne.imttech.redstone.ImtRedstone;
import com.senne.imttech.security.net.DeviceKey;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * Bericht van speler naar server: "doe iets met een apparaat van mijn netwerk".
 *
 * Sinds hoofdstuk 158 wijst een bericht een apparaat aan met zijn plek ({@link DeviceKey}) en van welke kern het komt
 * ({@code via}, "" = van het netwerk zelf), niet meer met een nummer in een lijst: de lijst van je netwerk verandert ook als
 * iemand anders iets hernoemt of een andere kern iets forwardt, en dan schakelde een oud nummer het verkeerde apparaat
 * (gevonden door de nalezing). Op naam of groep (je stem, het brein, de knoppen bij een groep) kan nog altijd.
 *
 * @param op      wat er moet gebeuren
 * @param relayOp bij SWITCH: aan, uit, omschakelen of een korte puls
 * @param mode    welk apparaat: {@link #KEY} (dit ene), {@link #NAME} (zoek op naam of groep), {@link #GROUP} (precies deze groep)
 * @param key     het apparaat (bij KEY, en bij de LOCAL_-dingen: het relais waar je naast staat)
 * @param via     bij KEY: van welke kern het komt ("" = van het netwerk zelf)
 * @param name    de naam of groep (bij NAME en GROUP), of de nieuwe naam (bij RENAME en LOCAL_RENAME)
 */
public record RelayActionPayload(Op op, ImtRedstone.Op relayOp, int mode, DeviceKey key, String via, String name)
        implements CustomPacketPayload {
    public static final Type<RelayActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "relay_action"));

    /** Dit ene apparaat (key + via). */
    public static final int KEY = 0;
    /** Zoek op naam of groep (zoals je het zegt: precies, dan een groep, dan een deel van een naam). */
    public static final int NAME = 1;
    /** Precies deze groep (met alles wat erin zit). */
    public static final int GROUP = 2;

    public enum Op {
        /** Aan/uit/omschakelen/puls, met je bril (van op afstand, via je netwerk). */
        SWITCH,
        /** Een andere naam in je netwerk (vanuit je lijst, met je bril); bij een geforward apparaat een bijnaam. */
        RENAME,
        /** De knop Pulse in het scherm van een relais waar je naast staat (ook zonder bril, ook zonder netwerk). */
        LOCAL_PULSE,
        /** Het relais waar je naast staat omkeren: redstone als het UIT staat (of weer gewoon). */
        LOCAL_INVERT,
        /** Het relais waar je naast staat een andere naam geven (in het netwerkboek van zijn kern). */
        LOCAL_RENAME
    }

    private static final DeviceKey NONE = new DeviceKey(Level.OVERWORLD, BlockPos.ZERO, -1);

    /** Eén apparaat van je netwerk schakelen. */
    public static RelayActionPayload switchOne(DeviceKey key, String via, ImtRedstone.Op relayOp) {
        return new RelayActionPayload(Op.SWITCH, relayOp, KEY, key, via, "");
    }

    /** Schakelen op naam of groep (bv. vanuit een spraakcommando). */
    public static RelayActionPayload switchNamed(String nameOrGroup, ImtRedstone.Op relayOp) {
        return new RelayActionPayload(Op.SWITCH, relayOp, NAME, NONE, "", nameOrGroup);
    }

    /** Alles in deze groep schakelen (ook als er een apparaat is dat zo heet). Voor de knoppen bij een groep. */
    public static RelayActionPayload switchGroup(String group, ImtRedstone.Op relayOp) {
        return new RelayActionPayload(Op.SWITCH, relayOp, GROUP, NONE, "", group);
    }

    /** Een andere naam voor een apparaat van je netwerk (of een bijnaam voor een geforward apparaat). */
    public static RelayActionPayload rename(DeviceKey key, String via, String name) {
        return new RelayActionPayload(Op.RENAME, ImtRedstone.Op.TOGGLE, KEY, key, via, name);
    }

    /** Iets met het relais waar je naast staat (puls, omkeren, hernoemen). */
    public static RelayActionPayload local(Op op, ResourceKey<Level> dimension, BlockPos pos, String name) {
        return new RelayActionPayload(op, ImtRedstone.Op.PULSE, KEY, new DeviceKey(dimension, pos, -1), "", name);
    }

    private static final StreamCodec<ByteBuf, DeviceKey> KEY_CODEC = StreamCodec.composite(
            ResourceKey.streamCodec(Registries.DIMENSION), DeviceKey::dimension,
            BlockPos.STREAM_CODEC, DeviceKey::pos,
            ByteBufCodecs.VAR_INT.map(i -> i - 1, i -> i + 1), DeviceKey::channel,
            DeviceKey::new);

    public static final StreamCodec<ByteBuf, RelayActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.map(i -> Op.values()[Math.floorMod(i, Op.values().length)], Op::ordinal),
            RelayActionPayload::op,
            ByteBufCodecs.VAR_INT.map(i -> ImtRedstone.Op.values()[Math.floorMod(i, ImtRedstone.Op.values().length)],
                    ImtRedstone.Op::ordinal), RelayActionPayload::relayOp,
            ByteBufCodecs.VAR_INT, RelayActionPayload::mode,
            KEY_CODEC, RelayActionPayload::key,
            ByteBufCodecs.stringUtf8(64), RelayActionPayload::via,
            ByteBufCodecs.stringUtf8(64), RelayActionPayload::name,
            RelayActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
