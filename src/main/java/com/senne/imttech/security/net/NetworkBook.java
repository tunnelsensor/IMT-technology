package com.senne.imttech.security.net;

import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import com.senne.imttech.redstone.ImtRelays;
import com.senne.imttech.redstone.Relay;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Hoofdstuk 158: het netwerkboek van één kern (jouw wens van 21 november: "vanaf nu moet alles bij 1 netwerk horen"; en
 * jouw antwoord: de namen en groepen staan op de kern, niet meer bij de speler).
 *
 * Wat erin staat:
 * <ul>
 *   <li>{@link #devices()}: de apparaten van dit netwerk met hun naam en groep, en welke groep in welke groep zit (dezelfde
 *       vorm als vroeger de lijst van een speler, zie ImtRelays): relais, lichtschakelaars, koepels, laserpoorten,
 *       laserbruggen, torentjes, camera's, speakers en de kanten van een stroomkast. Keycardlezers, codepanelen, knoppen en
 *       hendels onthouden hun naam zelf (in hun blok).</li>
 *   <li>{@link #autoNamed}: de apparaten die nog hun standaardnaam hebben ("Relay 3"). Een speler die van vóór hoofdstuk 158
 *       een eigen naam had, krijgt die hier dan nog terug (zie NetworkMigration).</li>
 *   <li>{@link #forwards}: welke apparaten van dit netwerk naar een andere kern geforward worden (de app Forward).</li>
 *   <li>{@link #foreignGroups}: in welke groep van dit netwerk een apparaat zit dat een ANDERE kern hierheen forwardt.</li>
 * </ul>
 *
 * Het boek hangt aan het vaste nummer van de kern (niet aan zijn plek of IP) en staat in NetworkBooks, zodat het ook werkt
 * als het stuk wereld van de kern niet geladen is. Verander het alleen via NetworkBooks: die houdt bij welk apparaat in welk
 * boek staat, en zegt het tegen Minecraft dat er iets te bewaren is.
 */
public final class NetworkBook {
    private ImtRelays devices = ImtRelays.EMPTY;
    private final Set<DeviceKey> autoNamed = new HashSet<>();
    /**
     * De apparaten die hun naam kregen uit de oude lijst van een speler die NIET de eigenaar van de kern was (zie
     * NetworkMigration): de oude naam van de eigenaar gaat daar nog voor (zijn diagrammen gebruiken die).
     */
    private final Set<DeviceKey> borrowed = new HashSet<>();
    private final Map<DeviceKey, Forward> forwards = new LinkedHashMap<>();
    private final Map<DeviceKey, String> foreignGroups = new LinkedHashMap<>();
    /**
     * De eigen naam die dit netwerk gaf aan een apparaat dat een andere kern hierheen forwardt (een "bijnaam"): heet het daar
     * net zo als een van jouw apparaten, dan geef je het hier een andere naam (in de app Groups). Zonder bijnaam heet het zoals
     * op zijn eigen kern.
     */
    private final Map<DeviceKey, String> foreignNames = new LinkedHashMap<>();
    /** Telt op bij elke verandering (wie een kopie heeft, zoals de bril of de diagrammen, weet zo of hij moet verversen). */
    private int revision;

    /**
     * Een forward (de app Forward): dit apparaat mag gebruikt worden door de kern met dit IP.
     *
     * Hoofdstuk 163 (jouw melding: "je ip forward moet een ander password zijn omdat als je een ip forward instelt heb je
     * meteen ip en pasword van de core en kun je zo makkelijk inbreken"; jouw antwoord: "je kiest voor elke forward een eigen
     * wachtwoord"): een forward heeft een EIGEN wachtwoord ({@code key}), gekozen door wie hem instelt. Het wachtwoord van
     * geen van beide kernen komt eraan te pas. De forward werkt pas als iemand op de andere kern dat wachtwoord typt (Forward
     * > Incoming > Accept...): dan onthoudt hij in {@code stamp} met welk wachtwoord van die kern hij aangenomen is.
     *
     * Hij blijft werken zolang het IP klopt en die kern dat wachtwoord houdt (jouw antwoord bij hoofdstuk 158: "Het blijft
     * werken zolang het IP en wachtwoord juist blijven, dus als je iets hackt is het slim om IP en wachtwoord te veranderen").
     * Krijgt die kern een nieuw wachtwoord of een nieuwe eigenaar (een overname wist het wachtwoord), dan wacht de forward
     * weer: het wachtwoord van de forward moet daar opnieuw getypt worden. Wachtwoorden zelf bewaren we nooit: van het eigen
     * wachtwoord alleen de vingerafdruk (SystemPassword), van dat van de kern alleen de "stempel" (SystemPassword.stamp).
     *
     * @param ip    het IP van de kern die het apparaat krijgt
     * @param host  de naam van die kern (om te laten zien)
     * @param stamp de stempel van het wachtwoord van die kern toen hij de forward aannam; leeg = nog niet aangenomen
     * @param by    wie de forward instelde
     * @param since wanneer (speltijd)
     * @param label hoe het apparaat heette toen (voor een keycardlezer, paneel, knop of hendel: die staan in geen boek, en
     *              hun stuk wereld is misschien niet geladen als de andere kern hun naam wil weten)
     * @param key   het eigen wachtwoord van deze forward (zijn vingerafdruk); null = een forward van vóór hoofdstuk 163, die
     *              met het wachtwoord van de andere kern ingesteld werd (hij werkt door tot die kern een nieuw wachtwoord
     *              krijgt; daarna moet hij opnieuw ingesteld worden)
     */
    public record Forward(String ip, String host, String stamp, String by, long since, String label, @Nullable UUID target,
                          com.senne.imttech.security.os.@Nullable SystemPassword key) {
        /** Dezelfde forward, nu aangenomen door de kern die dit wachtwoord (deze stempel) heeft. */
        public Forward acceptedWith(String coreStamp) {
            return new Forward(ip, host, coreStamp, by, since, label, target, key);
        }

        /**
         * Wacht deze forward op deze kern: is hij voor deze kern ingesteld, heeft hij een eigen wachtwoord, en is hij hier
         * (met het wachtwoord dat de kern nu heeft) nog niet aangenomen?
         */
        public boolean waitsFor(com.senne.imttech.security.SecurityCoreBlockEntity core) {
            return key != null && target != null && target.equals(core.systemId()) && !meantFor(core);
        }

        CompoundTag save(DeviceKey key) {
            CompoundTag tag = key.save();
            tag.putString("Ip", ip);
            tag.putString("Host", host);
            tag.putString("Stamp", stamp);
            tag.putString("By", by);
            tag.putLong("Since", since);
            tag.putString("Label", label);
            if (target != null) {
                tag.putUUID("Target", target);
            }
            if (this.key != null) {
                tag.put("Key", this.key.save());
            }
            return tag;
        }

        static @Nullable Forward load(CompoundTag tag) {
            String ip = tag.getString("Ip");
            return ip.isEmpty() ? null
                    : new Forward(ip, tag.getString("Host"), tag.getString("Stamp"), tag.getString("By"), tag.getLong("Since"),
                    tag.getString("Label"), tag.hasUUID("Target") ? tag.getUUID("Target") : null,
                    tag.contains("Key") ? com.senne.imttech.security.os.SystemPassword.load(tag.getCompound("Key")) : null);
        }

        /**
         * Is deze forward bedoeld voor deze kern? Hij onthoudt het vaste nummer van de kern waarvoor hij ingesteld werd: een
         * andere kern die later hetzelfde IP kreeg (de vorige werd weggehakt of kreeg een ander IP), ziet hem niet en kan hem
         * niet weigeren (gevonden door de nalezing). Een forward zonder nummer (van vóór die fix) herkent hem aan zijn
         * wachtwoord. En hij moet hier aangenomen zijn (hoofdstuk 163): een forward die nog op zijn wachtwoord wacht, ziet
         * de kern niet (alleen dat er een wacht, zie {@link #waitsFor}).
         */
        public boolean meantFor(com.senne.imttech.security.SecurityCoreBlockEntity core) {
            // En met het wachtwoord van nu: een forward van vóór een nieuw wachtwoord (of een overname met de laptop, die het
            // wachtwoord wist) werkt niet meer, en dan ziet de kern hem ook niet (nalezing: anders zag wie je kern hackte waar
            // de apparaten staan die anderen naar je kern forwardden).
            boolean current = !core.passwordStamp().isEmpty() && stamp.equals(core.passwordStamp());
            return current && (target == null || target.equals(core.systemId()));
        }
    }

    // ================================================================ Lezen

    /** De apparaten van dit netwerk met hun namen en groepen (zonder wat andere kernen hierheen forwarden). */
    public ImtRelays devices() {
        return devices;
    }

    public int revision() {
        return revision;
    }

    /** Heeft dit apparaat nog zijn standaardnaam? */
    public boolean isAutoNamed(DeviceKey key) {
        return autoNamed.contains(key);
    }

    /** Kreeg dit apparaat zijn naam uit de oude lijst van iemand anders dan de eigenaar (zie {@link #borrowed})? */
    public boolean isBorrowed(DeviceKey key) {
        return borrowed.contains(key);
    }

    /** De regel van dit apparaat (precies deze plek en dit kanaal), of null. */
    public @Nullable Relay entry(DeviceKey key) {
        int index = indexOf(key);
        return index < 0 ? null : devices.relays().get(index);
    }

    /** Waar dit apparaat (precies deze plek en dit kanaal) in de lijst staat, of -1. */
    public int indexOf(DeviceKey key) {
        List<Relay> relays = devices.relays();
        for (int i = 0; i < relays.size(); i++) {
            if (key.matches(relays.get(i))) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Waar een apparaat van meer blokken (een laserpoort of -brug: {@code members}) in de lijst staat, of -1. Het staat er
     * één keer in, met het blok waarmee het erin kwam.
     */
    public int indexOfAny(ResourceKey<Level> dimension, Collection<BlockPos> members) {
        List<Relay> relays = devices.relays();
        for (int i = 0; i < relays.size(); i++) {
            Relay relay = relays.get(i);
            if (relay.dimension() == dimension && relay.channel() < 0 && members.contains(relay.pos())) {
                return i;
            }
        }
        return -1;
    }

    /** De forwards van dit netwerk: apparaat -> naar welke kern. */
    public Map<DeviceKey, Forward> forwards() {
        return java.util.Collections.unmodifiableMap(forwards);
    }

    public @Nullable Forward forward(DeviceKey key) {
        return forwards.get(key);
    }

    /** In welke groep van dit netwerk een apparaat zit dat een andere kern hierheen forwardt ("" = geen). */
    public String foreignGroup(DeviceKey key) {
        return foreignGroups.getOrDefault(key, "");
    }

    /** De bijnaam die dit netwerk gaf aan een apparaat dat een andere kern hierheen forwardt ("" = geen bijnaam). */
    public String foreignName(DeviceKey key) {
        return foreignNames.getOrDefault(key, "");
    }

    // ================================================================ Veranderen (alleen via NetworkBooks)

    void changed() {
        revision++;
    }

    void setDevices(ImtRelays fresh) {
        devices = fresh;
        changed();
    }

    void setAutoNamed(DeviceKey key, boolean auto) {
        boolean any = auto ? autoNamed.add(key) : autoNamed.remove(key);
        any |= borrowed.remove(key); // een nieuwe naam (of weer een standaardnaam) is niet meer geleend
        if (any) {
            changed();
        }
    }

    void setBorrowed(DeviceKey key, boolean value) {
        if (value ? borrowed.add(key) : borrowed.remove(key)) {
            changed();
        }
    }

    /** Een apparaat dat een andere kern forwardt, heeft hier geen groep en bijnaam meer (de forward is weg of verhuisd). */
    void clearForeign(DeviceKey key) {
        boolean any = foreignGroups.remove(key) != null;
        any |= foreignNames.remove(key) != null;
        if (any) {
            changed();
        }
    }

    /** Hetzelfde apparaat met een andere sleutel (een laserpoort waarvan de zender van zijn regel weg is). */
    void rekeyForeign(DeviceKey from, DeviceKey to) {
        String group = foreignGroups.remove(from);
        String name = foreignNames.remove(from);
        if (group != null) {
            foreignGroups.put(to, group);
        }
        if (name != null) {
            foreignNames.put(to, name);
        }
        if (group != null || name != null) {
            changed();
        }
    }

    void setForeignName(DeviceKey key, String name) {
        String before = name.isEmpty() ? foreignNames.remove(key) : foreignNames.put(key, name);
        if (!name.equals(before == null ? "" : before)) {
            changed();
        }
    }

    void putForward(DeviceKey key, @Nullable Forward forward) {
        if (forward == null ? forwards.remove(key) != null : !forward.equals(forwards.put(key, forward))) {
            changed();
        }
    }

    void setForeignGroup(DeviceKey key, String group) {
        String before = group.isEmpty() ? foreignGroups.remove(key) : foreignGroups.put(key, group);
        if (!group.equals(before == null ? "" : before)) {
            changed();
        }
    }

    /** Een groep heet voortaan anders, of is weg (dan gaat wat erin zat naar {@code parent}): ook de geforwarde apparaten. */
    void renameForeignGroup(String group, String replacement) {
        boolean any = false;
        for (Map.Entry<DeviceKey, String> entry : new ArrayList<>(foreignGroups.entrySet())) {
            if (entry.getValue().equalsIgnoreCase(group)) {
                if (replacement.isEmpty()) {
                    foreignGroups.remove(entry.getKey());
                } else {
                    foreignGroups.put(entry.getKey(), replacement);
                }
                any = true;
            }
        }
        if (any) {
            changed();
        }
    }

    /** Vergeet alles over dit apparaat (zijn regel staat er al niet meer in). */
    void forgetKey(DeviceKey key) {
        boolean any = autoNamed.remove(key);
        any |= borrowed.remove(key);
        any |= forwards.remove(key) != null;
        if (any) {
            changed();
        }
    }

    // ================================================================ Opslaan

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ImtRelays.CODEC.codec().encodeStart(NbtOps.INSTANCE, devices).result().ifPresent(nbt -> tag.put("Devices", nbt));
        ListTag auto = new ListTag();
        for (DeviceKey key : autoNamed) {
            auto.add(key.save());
        }
        tag.put("Auto", auto);
        ListTag lent = new ListTag();
        for (DeviceKey key : borrowed) {
            lent.add(key.save());
        }
        tag.put("Borrowed", lent);
        ListTag sent = new ListTag();
        forwards.forEach((key, forward) -> sent.add(forward.save(key)));
        tag.put("Forwards", sent);
        ListTag foreign = new ListTag();
        foreignGroups.forEach((key, group) -> {
            CompoundTag item = key.save();
            item.putString("G", group);
            foreign.add(item);
        });
        tag.put("ForeignGroups", foreign);
        ListTag aliases = new ListTag();
        foreignNames.forEach((key, name) -> {
            CompoundTag item = key.save();
            item.putString("N", name);
            aliases.add(item);
        });
        tag.put("ForeignNames", aliases);
        return tag;
    }

    static NetworkBook load(CompoundTag tag) {
        NetworkBook book = new NetworkBook();
        if (tag.contains("Devices")) {
            Codec<ImtRelays> codec = ImtRelays.CODEC.codec();
            book.devices = codec.parse(new Dynamic<>(NbtOps.INSTANCE, tag.get("Devices"))).result().orElse(ImtRelays.EMPTY);
        }
        for (Tag element : tag.getList("Auto", Tag.TAG_COMPOUND)) {
            DeviceKey key = DeviceKey.load((CompoundTag) element);
            if (key != null) {
                book.autoNamed.add(key);
            }
        }
        for (Tag element : tag.getList("Borrowed", Tag.TAG_COMPOUND)) {
            DeviceKey key = DeviceKey.load((CompoundTag) element);
            if (key != null) {
                book.borrowed.add(key);
            }
        }
        for (Tag element : tag.getList("Forwards", Tag.TAG_COMPOUND)) {
            CompoundTag item = (CompoundTag) element;
            DeviceKey key = DeviceKey.load(item);
            Forward forward = Forward.load(item);
            if (key != null && forward != null) {
                book.forwards.put(key, forward);
            }
        }
        for (Tag element : tag.getList("ForeignGroups", Tag.TAG_COMPOUND)) {
            CompoundTag item = (CompoundTag) element;
            DeviceKey key = DeviceKey.load(item);
            if (key != null && !item.getString("G").isEmpty()) {
                book.foreignGroups.put(key, item.getString("G"));
            }
        }
        for (Tag element : tag.getList("ForeignNames", Tag.TAG_COMPOUND)) {
            CompoundTag item = (CompoundTag) element;
            DeviceKey key = DeviceKey.load(item);
            if (key != null && !item.getString("N").isEmpty()) {
                book.foreignNames.put(key, item.getString("N"));
            }
        }
        return book;
    }
}
