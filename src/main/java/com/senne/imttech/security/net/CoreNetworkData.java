package com.senne.imttech.security.net;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/**
 * Het "netwerk" van de wereld: welk IP-adres bij welke beveiligingskern hoort.
 *
 * Elke kern krijgt een eigen adres (10.x.y.z). Dat onthouden we hier, en niet alleen op de kern
 * zelf: met SSH log je in vanaf de andere kant van de wereld, en dan is de chunk met de kern
 * misschien niet geladen. Hier vinden we hem toch terug.
 *
 * Hoofdstuk 158 (jouw wensen van 21 november): het IP kan nu veranderen (Settings op de desktop), en elke kern heeft
 * daarnaast een vast, verborgen nummer (zijn "systeem", zie SecurityCoreBlockEntity.systemId) dat nooit verandert. Ook dat
 * staat hier, met de plek van zijn kern. En of een kern een Interdimensional Transmitter met stroom op zijn netwerk heeft
 * (dat zet de kern zelf, om de twee seconden): een kern in een andere dimensie kan dat hier nakijken zonder dat het stuk
 * wereld van die kern geladen moet worden.
 *
 * Hoofdstuk 163 (jouw antwoord van 1 december: "elke pc krijgt zijn eigen IP, dat past goed bij het hoofdstuk over public en
 * private ip"): ook elke Computer heeft een eigen IP (192.168.x.y, zodat je ziet dat het een apparaat is en geen kern; zie
 * hoofdstuk 147). Met de laptop log je daarop in met de code van die pc. Een IP is van één ding: een kern kan het IP van een
 * pc niet nemen, en omgekeerd ({@link #taken}).
 *
 * Dit is "SavedData": Minecraft bewaart het in de wereld (data/imttech_network.dat van de
 * overworld), en het geldt voor alle dimensies samen.
 */
public final class CoreNetworkData extends SavedData {
    private static final String NAME = "imttech_network";

    private final Map<String, GlobalPos> byIp = new HashMap<>();
    private final Map<GlobalPos, String> byPos = new HashMap<>();
    /** Hoofdstuk 158: per vast nummer de plek van zijn kern, en omgekeerd. */
    private final Map<UUID, GlobalPos> bySystem = new HashMap<>();
    private final Map<GlobalPos, UUID> systemOf = new HashMap<>();
    /**
     * Hoofdstuk 158: de kernen met een Interdimensional Transmitter met stroom op hun netwerk, met de speltijd waarop de kern
     * dat het laatst zag (de speltijd is in alle dimensies dezelfde). Een kern kijkt om de twee seconden; zag hij het al
     * {@link #TRANSMITTER_FRESH} ticks niet meer, dan telt het niet (zijn transmitter gebruikt dan ook geen stroom).
     */
    private final Map<GlobalPos, Long> transmitters = new HashMap<>();
    /** Zo lang (ticks) telt een transmitter nadat zijn kern hem zag: iets meer dan twee keer de twee seconden. */
    public static final long TRANSMITTER_FRESH = 100;
    /**
     * Hoofdstuk 158: waar de transmitters staan die de laatste keer stroom hadden (zie Transmitters): die houden hun stuk
     * wereld en dat van hun kern draaiend, ook na een herstart.
     */
    private final java.util.Set<GlobalPos> transmitterBlocks = new java.util.HashSet<>();
    /**
     * Per transmitter met stroom: waar zijn kern stond toen hij hem laatst vond (in dezelfde dimensie). Na een herstart is het
     * net tussen die twee nog niet geladen, en dan vindt de transmitter zijn kern niet langs de kabel (gevonden door de
     * nalezing): met deze plek houdt hij ook dat stuk wereld draaiend.
     */
    private final Map<GlobalPos, BlockPos> transmitterCores = new HashMap<>();
    /** Hoofdstuk 163: per IP de plek van zijn Computer, en omgekeerd. */
    private final Map<String, GlobalPos> computerByIp = new HashMap<>();
    private final Map<GlobalPos, String> computerIpAt = new HashMap<>();

    /** Het netwerk van deze server (altijd via de overworld, zodat er maar één is). */
    public static CoreNetworkData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(CoreNetworkData::new, CoreNetworkData::load), NAME);
    }

    public static CoreNetworkData get(ServerLevel level) {
        return get(level.getServer());
    }

    /**
     * Het IP van de kern op deze plek. Heeft hij er nog geen, dan krijgt hij er een dat nog niemand
     * heeft: bij voorkeur {@code preferred} (het IP dat de kern zelf al onthield), anders een nieuw
     * dat van de plek afhangt, zodat het er "echt" uitziet.
     */
    public String allocate(GlobalPos pos, @Nullable String preferred) {
        String existing = byPos.get(pos);
        if (existing != null) {
            return existing;
        }
        String ip = preferred;
        int hash = pos.pos().hashCode() * 31 + pos.dimension().location().hashCode();
        while (ip == null || ip.isEmpty() || taken(ip)) {
            ip = "10." + ((hash >>> 16) & 0xFF) + "." + ((hash >>> 8) & 0xFF) + "." + (1 + Math.floorMod(hash, 254));
            hash = hash * 1103515245 + 12345; // bezet? Dan een ander getal proberen.
        }
        byIp.put(ip, pos);
        byPos.put(pos, ip);
        setDirty();
        return ip;
    }

    /** De kern met dit IP, of null. */
    public @Nullable GlobalPos find(String ip) {
        return byIp.get(ip);
    }

    /** Hoofdstuk 158: het IP van de kern op deze plek, of null (geen kern, of nog geen systeem). */
    public @Nullable String ipOf(GlobalPos pos) {
        return byPos.get(pos);
    }

    /** Heeft een kern (of, sinds hoofdstuk 163, een Computer) dit IP al? */
    public boolean taken(String ip) {
        return byIp.containsKey(ip) || computerByIp.containsKey(ip);
    }

    /**
     * Hoofdstuk 158: de kern op deze plek krijgt een ander IP (dat nagekeken en vrij is, zie IpAddresses). Het oude IP is
     * meteen vrij: wie dat nog kent (een bril, een telefoon, een forward), vindt deze kern er niet meer.
     */
    public void reassign(GlobalPos pos, String newIp) {
        String old = byPos.remove(pos);
        if (old != null) {
            byIp.remove(old);
        }
        byIp.put(newIp, pos);
        byPos.put(pos, newIp);
        setDirty();
    }

    /**
     * Hoofdstuk 149: de kern op deze plek is in een andere opgegaan (zie CoreMerges): zijn IP is vrij, maar zijn vaste nummer
     * blijft (zijn keycards, apparaten en backups horen er nog bij).
     */
    public void dropIp(GlobalPos pos) {
        String ip = byPos.remove(pos);
        if (ip != null) {
            byIp.remove(ip);
            setDirty();
        }
    }

    /** Hoofdstuk 158: een willekeurig IP (10.x.y.z) dat nog niemand heeft, voor de knop Random in Settings. */
    public String randomFree(RandomSource random) {
        String ip;
        do {
            ip = "10." + random.nextInt(256) + "." + random.nextInt(256) + "." + (1 + random.nextInt(254));
        } while (taken(ip));
        return ip;
    }

    /** De kern is weg (afgebroken): zijn IP is weer vrij, en zijn vaste nummer hoort nergens meer bij. */
    public void release(GlobalPos pos) {
        String ip = byPos.remove(pos);
        if (ip != null) {
            byIp.remove(ip);
        }
        UUID system = systemOf.remove(pos);
        if (system != null) {
            bySystem.remove(system);
        }
        transmitters.remove(pos);
        setDirty();
    }

    public Map<String, GlobalPos> all() {
        return Map.copyOf(byIp);
    }

    /** Hoofdstuk 158: de plekken van alle kernen met een IP (alle dimensies), zonder kopie. Niet veranderen tijdens het lopen. */
    public java.util.Collection<GlobalPos> cores() {
        return java.util.Collections.unmodifiableCollection(byPos.keySet());
    }

    // ================================================================ Hoofdstuk 163: het IP van een Computer

    /**
     * Het IP van de Computer op deze plek. Heeft hij er nog geen, dan krijgt hij er een dat nog niemand heeft (geen kern en
     * geen andere pc): bij voorkeur {@code preferred} (wat de computer zelf al onthield), anders 192.168.x.y, van de plek
     * afgeleid zodat het er "echt" uitziet.
     */
    public String allocateComputer(GlobalPos pos, @Nullable String preferred) {
        String existing = computerIpAt.get(pos);
        if (existing != null) {
            return existing;
        }
        String ip = preferred;
        int hash = pos.pos().hashCode() * 31 + pos.dimension().location().hashCode() + 7;
        while (ip == null || ip.isEmpty() || taken(ip)) {
            ip = "192.168." + ((hash >>> 8) & 0xFF) + "." + (1 + Math.floorMod(hash, 254));
            hash = hash * 1103515245 + 12345; // bezet? Dan een ander getal proberen.
        }
        computerByIp.put(ip, pos);
        computerIpAt.put(pos, ip);
        setDirty();
        return ip;
    }

    /** De Computer met dit IP, of null. */
    public @Nullable GlobalPos findComputer(String ip) {
        return computerByIp.get(ip);
    }

    /** Het IP van de Computer op deze plek, of null (nog geen). */
    public @Nullable String computerIpOf(GlobalPos pos) {
        return computerIpAt.get(pos);
    }

    /** De Computer op deze plek is weg (afgebroken): zijn IP is weer vrij. */
    public void releaseComputer(GlobalPos pos) {
        String ip = computerIpAt.remove(pos);
        if (ip != null) {
            computerByIp.remove(ip);
            setDirty();
        }
    }

    // ================================================================ Hoofdstuk 158: het vaste nummer

    /**
     * De kern op deze plek heeft dit vaste nummer. Geeft false als een kern op een ANDERE plek het al heeft: dat gebeurt
     * alleen met een kopie van een kern in creative (middelklik met Ctrl), en dan krijgt de kopie een eigen nummer (zie
     * SecurityCoreBlockEntity.ensureSystem). Een weggehakte kern meldt zich eerst af ({@link #release}), dus waar je hem
     * weer neerzet, krijgt hij zijn nummer terug.
     */
    public boolean claimSystem(UUID system, GlobalPos pos) {
        GlobalPos other = bySystem.get(system);
        if (other != null && !other.equals(pos)) {
            return false;
        }
        UUID before = systemOf.get(pos);
        if (system.equals(before) && pos.equals(other)) {
            return true; // stond er al zo
        }
        if (before != null) {
            bySystem.remove(before);
        }
        systemOf.put(pos, system);
        bySystem.put(system, pos);
        setDirty();
        return true;
    }

    /** Voor de tests (een kern "van vóór hoofdstuk 158" maken): de kern op deze plek heeft geen vast nummer meer. */
    public void forgetSystem(GlobalPos pos) {
        UUID system = systemOf.remove(pos);
        if (system != null) {
            bySystem.remove(system);
            setDirty();
        }
    }

    /** Waar de kern met dit vaste nummer staat, of null (weg, of weggehakt en nog niet terug neergezet). */
    public @Nullable GlobalPos findSystem(UUID system) {
        return bySystem.get(system);
    }

    /** Het vaste nummer van de kern op deze plek, of null. */
    public @Nullable UUID systemAt(GlobalPos pos) {
        return systemOf.get(pos);
    }

    // ================================================================ Hoofdstuk 158: de Interdimensional Transmitter

    /**
     * De kern op deze plek heeft (geen) transmitter met stroom op zijn netwerk. Om de twee seconden, door de kern zelf, met de
     * speltijd van nu.
     */
    public void setTransmitter(GlobalPos pos, boolean has, long now) {
        Long before = has ? transmitters.put(pos, now) : transmitters.remove(pos);
        if (has != (before != null)) {
            setDirty();
        }
    }

    /**
     * Heeft de kern op deze plek een Interdimensional Transmitter met stroom? Alleen als de kern dat de laatste
     * {@link #TRANSMITTER_FRESH} ticks nog zag: een kern die niet meer geladen is, kijkt niet na (een transmitter met stroom
     * houdt zijn kern daarom geladen, zie Transmitters).
     */
    public boolean hasTransmitter(GlobalPos pos, long now) {
        Long seen = transmitters.get(pos);
        return seen != null && now - seen <= TRANSMITTER_FRESH && now >= seen;
    }

    /** Hetzelfde, met de speltijd van deze server. */
    public boolean hasTransmitter(MinecraftServer server, GlobalPos pos) {
        return hasTransmitter(pos, server.overworld().getGameTime());
    }

    /** Een transmitter op deze plek heeft (of niet meer) stroom (zie Transmitters). */
    public void rememberTransmitterBlock(GlobalPos pos, boolean online) {
        rememberTransmitterBlock(pos, online, null);
    }

    /** Hetzelfde, met de plek van zijn kern (als hij die nu vond). */
    public void rememberTransmitterBlock(GlobalPos pos, boolean online, @Nullable BlockPos core) {
        boolean changed = online ? transmitterBlocks.add(pos) : transmitterBlocks.remove(pos);
        if (!online) {
            changed |= transmitterCores.remove(pos) != null;
        } else if (core != null && !core.equals(transmitterCores.get(pos))) {
            transmitterCores.put(pos, core.immutable());
            changed = true;
        }
        if (changed) {
            setDirty();
        }
    }

    /** De plek van de kern van deze transmitter vergeten (daar staat geen kern meer, of de kabel vindt hem niet meer). */
    public void forgetTransmitterCore(GlobalPos pos) {
        if (transmitterCores.remove(pos) != null) {
            setDirty();
        }
    }

    /** Waar de kern van deze transmitter stond toen hij hem laatst vond, of null. */
    public @Nullable BlockPos transmitterCore(GlobalPos pos) {
        return transmitterCores.get(pos);
    }

    /** De transmitters die de laatste keer stroom hadden (niet veranderen tijdens het lopen: maak een kopie). */
    public java.util.Set<GlobalPos> transmitterBlocks() {
        return java.util.Collections.unmodifiableSet(transmitterBlocks);
    }

    // ================================================================ Opslaan

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Map.Entry<String, GlobalPos> entry : byIp.entrySet()) {
            CompoundTag node = new CompoundTag();
            node.putString("Ip", entry.getKey());
            putPos(node, entry.getValue());
            list.add(node);
        }
        tag.put("Nodes", list);
        ListTag systems = new ListTag();
        for (Map.Entry<UUID, GlobalPos> entry : bySystem.entrySet()) {
            CompoundTag node = new CompoundTag();
            node.putUUID("Id", entry.getKey());
            putPos(node, entry.getValue());
            systems.add(node);
        }
        tag.put("Systems", systems);
        ListTag senders = new ListTag();
        transmitters.forEach((pos, seen) -> {
            CompoundTag node = new CompoundTag();
            putPos(node, pos);
            node.putLong("Seen", seen);
            senders.add(node);
        });
        tag.put("Transmitters", senders);
        ListTag blocks = new ListTag();
        for (GlobalPos pos : transmitterBlocks) {
            CompoundTag node = new CompoundTag();
            putPos(node, pos);
            BlockPos core = transmitterCores.get(pos);
            if (core != null) {
                node.putLong("Core", core.asLong());
            }
            blocks.add(node);
        }
        tag.put("TransmitterBlocks", blocks);
        ListTag computers = new ListTag();
        for (Map.Entry<String, GlobalPos> entry : computerByIp.entrySet()) {
            CompoundTag node = new CompoundTag();
            node.putString("Ip", entry.getKey());
            putPos(node, entry.getValue());
            computers.add(node);
        }
        tag.put("Computers", computers);
        return tag;
    }

    private static void putPos(CompoundTag node, GlobalPos pos) {
        node.putString("Dim", pos.dimension().location().toString());
        node.putLong("Pos", pos.pos().asLong());
    }

    private static @Nullable GlobalPos readPos(CompoundTag node) {
        ResourceLocation dim = ResourceLocation.tryParse(node.getString("Dim"));
        return dim == null ? null : GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dim), BlockPos.of(node.getLong("Pos")));
    }

    private static CoreNetworkData load(CompoundTag tag, HolderLookup.Provider registries) {
        CoreNetworkData data = new CoreNetworkData();
        for (Tag element : tag.getList("Nodes", Tag.TAG_COMPOUND)) {
            CompoundTag node = (CompoundTag) element;
            GlobalPos pos = readPos(node);
            if (pos == null) {
                continue;
            }
            data.byIp.put(node.getString("Ip"), pos);
            data.byPos.put(pos, node.getString("Ip"));
        }
        for (Tag element : tag.getList("Systems", Tag.TAG_COMPOUND)) {
            CompoundTag node = (CompoundTag) element;
            GlobalPos pos = readPos(node);
            if (pos != null && node.hasUUID("Id")) {
                data.bySystem.put(node.getUUID("Id"), pos);
                data.systemOf.put(pos, node.getUUID("Id"));
            }
        }
        for (Tag element : tag.getList("Transmitters", Tag.TAG_COMPOUND)) {
            GlobalPos pos = readPos((CompoundTag) element);
            if (pos != null) {
                data.transmitters.put(pos, ((CompoundTag) element).getLong("Seen"));
            }
        }
        for (Tag element : tag.getList("TransmitterBlocks", Tag.TAG_COMPOUND)) {
            CompoundTag node = (CompoundTag) element;
            GlobalPos pos = readPos(node);
            if (pos != null) {
                data.transmitterBlocks.add(pos);
                if (node.contains("Core")) {
                    data.transmitterCores.put(pos, BlockPos.of(node.getLong("Core")));
                }
            }
        }
        for (Tag element : tag.getList("Computers", Tag.TAG_COMPOUND)) {
            CompoundTag node = (CompoundTag) element;
            GlobalPos pos = readPos(node);
            if (pos != null && !node.getString("Ip").isEmpty()) {
                data.computerByIp.put(node.getString("Ip"), pos);
                data.computerIpAt.put(pos, node.getString("Ip"));
            }
        }
        return data;
    }
}
