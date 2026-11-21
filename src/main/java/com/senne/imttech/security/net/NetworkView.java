package com.senne.imttech.security.net;

import com.senne.imttech.redstone.ImtRelays;
import com.senne.imttech.redstone.Relay;
import io.netty.buffer.ByteBuf;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Hoofdstuk 158: wat je bril van zijn netwerk ziet (jouw wens van 21 november: "ben je niet verbonden met dat netwerk dan heb
 * je die dingen niet"). De server stuurt dit naar je spel (een "attachment" op de speler, zie ModAttachments.NETWORK_VIEW),
 * en zet het om de seconde opnieuw als er iets veranderde. Het wordt niet bewaard: het netwerkboek op de kern is het echte.
 *
 * @param state wat er is (zie de constanten hieronder): geen bril, niet verbonden, verbonden, ...
 * @param host  de naam van de kern waarmee de bril verbonden is ("" als met geen enkele)
 * @param ip    het IP waarmee hij verbonden is
 * @param list  de apparaten van dat netwerk met hun naam en groep, en daarachter wat andere kernen hierheen forwarden (die
 *              hebben een {@link Relay#via()})
 */
public record NetworkView(int state, String host, String ip, ImtRelays list) {
    /** Geen (eigen) bril op. */
    public static final int NO_GLASSES = 0;
    /** De bril is met geen enkele kern verbonden (G-menu, Systems, Datacenter). */
    public static final int NOT_CONNECTED = 1;
    /** Verbonden: dit is het netwerk van de bril. */
    public static final int CONNECTED = 2;
    /** Op het IP van de bril antwoordt geen kern meer (weg, van niemand, of hij kreeg een ander IP). */
    public static final int NO_SYSTEM = 3;
    /** De kern heeft een ander wachtwoord dan toen de bril verbond: opnieuw verbinden. */
    public static final int PASSWORD_CHANGED = 4;
    /** De kern staat in een andere dimensie en heeft geen Interdimensional Transmitter met stroom. */
    public static final int NO_TRANSMITTER = 5;

    public static final NetworkView EMPTY = new NetworkView(NO_GLASSES, "", "", ImtRelays.EMPTY);

    /** Zoveel apparaten gaan er hooguit naar je spel (eigen en geforwarde samen). */
    public static final int MAX_ENTRIES = 1280;

    /** Is de bril verbonden met een netwerk dat hij kan bereiken? */
    public boolean connected() {
        return state == CONNECTED;
    }

    private static final StreamCodec<ByteBuf, ImtRelays> LIST_CODEC = StreamCodec.composite(
            Relay.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ENTRIES)), ImtRelays::relays,
            ByteBufCodecs.<ByteBuf, String, String, Map<String, String>>map(LinkedHashMap::new,
                    ByteBufCodecs.STRING_UTF8, ByteBufCodecs.STRING_UTF8, 1024),
            ImtRelays::groupParents,
            ImtRelays::new);

    public static final StreamCodec<ByteBuf, NetworkView> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, NetworkView::state,
            ByteBufCodecs.STRING_UTF8, NetworkView::host,
            ByteBufCodecs.STRING_UTF8, NetworkView::ip,
            LIST_CODEC, NetworkView::list,
            NetworkView::new);
}
