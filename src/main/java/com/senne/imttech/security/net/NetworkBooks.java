package com.senne.imttech.security.net;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.redstone.ImtRelays;
import com.senne.imttech.redstone.Relay;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/**
 * Hoofdstuk 158: de netwerkboeken van alle kernen (zie NetworkBook), op het vaste nummer van hun kern.
 *
 * Dit is "SavedData": Minecraft bewaart het in de wereld (data/imttech_network_books.dat van de overworld), voor alle
 * dimensies samen. Zo kan je bril de namen van je apparaten opzoeken, ook als het stuk wereld van je kern niet geladen is
 * (je bent in het End en je kern staat in de overworld).
 *
 * Wat het verder bijhoudt:
 * <ul>
 *   <li>{@link #owners}: welk boek welk apparaat heeft. Elk apparaat staat in hooguit één boek.</li>
 *   <li>{@link #forwardOwners}: welk boek welk apparaat forwardt, ook een keycardlezer, codepaneel, knop of hendel (die staan
 *       zelf niet in een boek). Zo vindt een gebeurtenis bij een apparaat zijn forward, zonder dat er een kern geladen moet
 *       zijn.</li>
 *   <li>{@link #pending}: apparaten die iemand neerzette toen ze nog bij geen kern hoorden (geen kabel, of nog geen kern in
 *       de buurt). Elke kern in die dimensie probeert ze om de vijf seconden opnieuw (zie Networks.reconcile).</li>
 * </ul>
 * Alle veranderingen gaan via de methodes hier, zodat dat klopt en Minecraft weet dat er iets te bewaren is.
 */
public final class NetworkBooks extends SavedData {
    private static final String NAME = "imttech_network_books";

    private final Map<UUID, NetworkBook> books = new HashMap<>();
    /** Welk boek welk apparaat heeft (alleen eigen apparaten, geen forwards). Opnieuw opgebouwd bij het laden. */
    private final Map<DeviceKey, UUID> owners = new HashMap<>();
    /** Welk boek welk apparaat forwardt (ook ingangen, die zelf in geen boek staan). Opnieuw opgebouwd bij het laden. */
    private final Map<DeviceKey, UUID> forwardOwners = new HashMap<>();
    /** Neergezet zonder kern: per dimensie, om later opnieuw te proberen. */
    private final Map<ResourceKey<Level>, Set<DeviceKey>> pending = new HashMap<>();
    /** Wie een wachtend apparaat neerzette (als we dat weten): alleen als die het mag, komt het straks in een netwerk. */
    private final Map<DeviceKey, UUID> pendingBy = new HashMap<>();
    /** Telt op bij elke verandering aan een forward, ergens (wie bijhoudt wat er bij een kern binnenkomt, ververst dan). */
    private int forwardRevision;
    /** Per IP: welke apparaten (van welk boek) erheen geforward worden. Opnieuw opgebouwd als forwardRevision verandert. */
    private @Nullable Map<String, List<Incoming>> incomingByIp;
    private int incomingRevision = -1;

    /** Hooguit zoveel apparaten wachten per dimensie op een kern (oudste eerst eruit). */
    private static final int MAX_PENDING = 512;

    /** Eén apparaat dat een kern naar een IP forwardt. */
    public record Incoming(UUID source, DeviceKey key, NetworkBook.Forward forward) {}

    public static NetworkBooks get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(NetworkBooks::new, NetworkBooks::load), NAME);
    }

    // ================================================================ Lezen

    /** Het boek van de kern met dit vaste nummer, of null (nog niets in). */
    public @Nullable NetworkBook book(@Nullable UUID system) {
        return system == null ? null : books.get(system);
    }

    /** Het boek van deze kern; bestaat het nog niet, dan een nieuw (leeg) boek. */
    public NetworkBook bookOf(UUID system) {
        return books.computeIfAbsent(system, id -> new NetworkBook());
    }

    /** In welk boek dit apparaat staat (het vaste nummer van zijn kern), of null. */
    public @Nullable UUID ownerOf(DeviceKey key) {
        return owners.get(key);
    }

    /** In welk boek een apparaat op deze plek staat (welk kanaal ook), of null. */
    public @Nullable UUID ownerAt(ResourceKey<Level> dimension, BlockPos pos) {
        UUID whole = owners.get(new DeviceKey(dimension, pos, -1));
        if (whole != null) {
            return whole;
        }
        for (int side = 0; side < 6; side++) {
            UUID channel = owners.get(new DeviceKey(dimension, pos, side));
            if (channel != null) {
                return channel;
            }
        }
        return null;
    }

    /** Welk boek dit apparaat forwardt (ook een ingang), of null. */
    public @Nullable UUID forwarderOf(DeviceKey key) {
        return forwardOwners.get(key);
    }

    /** De forward van dit apparaat (ook een ingang), of null. */
    public NetworkBook.@Nullable Forward forwardOf(DeviceKey key) {
        UUID source = forwardOwners.get(key);
        NetworkBook book = source == null ? null : books.get(source);
        return book == null ? null : book.forward(key);
    }

    public int forwardRevision() {
        return forwardRevision;
    }

    /** Alle forwards (van alle boeken) naar dit IP. Of ze nog gelden, zegt Networks.forwardState. */
    public List<Incoming> incoming(String ip) {
        if (incomingByIp == null || incomingRevision != forwardRevision) {
            Map<String, List<Incoming>> fresh = new HashMap<>();
            books.forEach((system, book) -> book.forwards().forEach((key, forward) ->
                    fresh.computeIfAbsent(forward.ip(), k -> new ArrayList<>()).add(new Incoming(system, key, forward))));
            incomingByIp = fresh;
            incomingRevision = forwardRevision;
        }
        return incomingByIp.getOrDefault(ip, List.of());
    }

    /** Alle boeken (voor de app Forward en de tests). */
    public Map<UUID, NetworkBook> all() {
        return java.util.Collections.unmodifiableMap(books);
    }

    /** Zoveel apparaten mag één netwerkboek hebben ([relays] maxNetworkDevices). */
    public static int maxDevices() {
        return Math.max(1, Math.round(ImtConfig.Relays.MAX_NETWORK_DEVICES));
    }

    /** De apparaten in deze dimensie die nog op een kern wachten (een kopie). */
    public List<DeviceKey> pendingIn(ResourceKey<Level> dimension) {
        Set<DeviceKey> keys = pending.get(dimension);
        return keys == null ? List.of() : List.copyOf(keys);
    }

    // ================================================================ Apparaten

    /**
     * Zet een apparaat in het boek van deze kern. Stond het in een ander boek, dan verhuist het (met zijn naam, zonder zijn
     * groep, die groep bestaat in het andere netwerk misschien niet, en zonder zijn forward: die stelde iemand in op het
     * andere netwerk). Geeft false als het boek vol is (dan verandert er niets).
     *
     * @param auto heeft het nog zijn standaardnaam?
     */
    public boolean add(UUID system, Relay relay, boolean auto) {
        DeviceKey key = DeviceKey.of(relay);
        UUID before = owners.get(key);
        if (system.equals(before)) {
            return true; // stond er al in
        }
        NetworkBook book = bookOf(system);
        if (book.devices().relays().size() >= maxDevices()) {
            return false;
        }
        if (before != null) {
            remove(key);
        }
        unpend(key);
        String group = relay.hasGroup() && book.devices().hasGroup(relay.group()) ? book.devices().spelling(relay.group()) : "";
        book.setDevices(book.devices().with(new Relay(relay.name(), group, relay.dimension(), relay.pos(), relay.channel())));
        book.setAutoNamed(key, auto);
        owners.put(key, system);
        setDirty();
        return true;
    }

    /** Haalt dit apparaat (precies deze plek en dit kanaal) uit zijn boek, met zijn forward en de bijnamen elders. */
    public void remove(DeviceKey key) {
        unpend(key);
        dropForward(key);
        UUID system = owners.remove(key);
        NetworkBook book = system == null ? null : books.get(system);
        if (book != null) {
            int index = book.indexOf(key);
            if (index >= 0) {
                book.setDevices(book.devices().without(index));
            }
            book.forgetKey(key);
        }
        setDirty();
    }

    /** Het blok op deze plek is weg: alles wat erop stond (elk kanaal) gaat uit zijn boek, met zijn forward. */
    public void removeAt(ResourceKey<Level> dimension, BlockPos pos) {
        remove(new DeviceKey(dimension, pos, -1));
        for (int side = 0; side < 6; side++) {
            DeviceKey key = new DeviceKey(dimension, pos, side);
            if (owners.containsKey(key) || forwardOwners.containsKey(key)) {
                remove(key);
            }
        }
    }

    /**
     * Het blok op {@code from} is weg, maar hoort bij een groter geheel dat er nog staat (een laserpoort van meer zenders): de
     * regel wijst voortaan naar {@code to}, met dezelfde naam, groep en forward (ook de groep en bijnaam die een andere kern
     * het gaf). Stond {@code to} er zelf al in (twee poorten die samengingen), dan is één regel genoeg.
     */
    public void move(ResourceKey<Level> dimension, BlockPos from, BlockPos to) {
        DeviceKey old = new DeviceKey(dimension, from, -1);
        DeviceKey fresh = new DeviceKey(dimension, to, -1);
        UUID system = owners.get(old);
        NetworkBook book = system == null ? null : books.get(system);
        if (book == null) {
            unpend(old);
            return;
        }
        if (owners.containsKey(fresh)) {
            remove(old);
            return;
        }
        int index = book.indexOf(old);
        if (index < 0) {
            owners.remove(old);
            setDirty();
            return;
        }
        Relay relay = book.devices().get(index);
        book.setDevices(book.devices().replace(index,
                new Relay(relay.name(), relay.group(), dimension, to.immutable(), relay.channel())));
        boolean auto = book.isAutoNamed(old);
        boolean borrowed = book.isBorrowed(old);
        NetworkBook.Forward forward = book.forward(old);
        book.forgetKey(old);
        book.setAutoNamed(fresh, auto);
        book.setBorrowed(fresh, borrowed);
        owners.remove(old);
        owners.put(fresh, system);
        if (forward != null) {
            book.putForward(fresh, forward);
            forwardOwners.remove(old);
            forwardOwners.put(fresh, system);
            forwardRevision++;
        }
        for (NetworkBook other : books.values()) {
            other.rekeyForeign(old, fresh);
        }
        setDirty();
    }

    /** Een andere naam voor een apparaat van dit boek. Het heeft daarna geen standaardnaam meer (en is niet geleend). */
    public boolean rename(UUID system, DeviceKey key, String name) {
        NetworkBook book = books.get(system);
        int index = book == null ? -1 : book.indexOf(key);
        if (index < 0 || name.isBlank()) {
            return false;
        }
        book.setDevices(book.devices().replace(index, book.devices().get(index).withName(name)));
        book.setAutoNamed(key, false);
        if (book.forward(key) != null) {
            forwardRevision++; // de naam die de andere kern ziet, verandert mee
        }
        setDirty();
        return true;
    }

    /** Dit apparaat kreeg zijn naam uit de oude lijst van iemand anders dan de eigenaar (zie NetworkMigration). */
    public void setBorrowed(UUID system, DeviceKey key, boolean borrowed) {
        NetworkBook book = books.get(system);
        if (book != null) {
            book.setBorrowed(key, borrowed);
            setDirty();
        }
    }

    /** Een apparaat van dit boek in een andere groep ("" = geen). De groep moet bestaan (of leeg zijn). */
    public boolean setGroup(UUID system, DeviceKey key, String group) {
        NetworkBook book = books.get(system);
        int index = book == null ? -1 : book.indexOf(key);
        if (index < 0 || !group.isEmpty() && !book.devices().hasGroup(group)) {
            return false;
        }
        String spelled = group.isEmpty() ? "" : book.devices().spelling(group);
        book.setDevices(book.devices().replace(index, book.devices().get(index).withGroup(spelled)));
        setDirty();
        return true;
    }

    /** Een apparaat dat een andere kern hierheen forwardt, in een groep van dit netwerk ("" = geen). */
    public boolean setForeignGroup(UUID system, DeviceKey key, String group) {
        NetworkBook book = bookOf(system);
        if (!group.isEmpty() && !book.devices().hasGroup(group)) {
            return false;
        }
        book.setForeignGroup(key, group.isEmpty() ? "" : book.devices().spelling(group));
        setDirty();
        return true;
    }

    /** Een bijnaam in dit netwerk voor een apparaat dat een andere kern hierheen forwardt ("" = weer zijn eigen naam). */
    public void setForeignName(UUID system, DeviceKey key, String name) {
        bookOf(system).setForeignName(key, name.strip());
        setDirty();
    }

    /** Verander de groepenboom van dit boek (een nieuwe groep, ergens anders in, een andere naam, weg). */
    public void setTree(UUID system, ImtRelays fresh) {
        NetworkBook book = bookOf(system);
        book.setDevices(fresh);
        setDirty();
    }

    /** Een groep heet voortaan anders, of is weg: ook de geforwarde apparaten in die groep gaan mee. */
    public void renameForeignGroup(UUID system, String group, String replacement) {
        NetworkBook book = books.get(system);
        if (book != null) {
            book.renameForeignGroup(group, replacement);
            setDirty();
        }
    }

    // ================================================================ Wachten op een kern

    /** Dit apparaat werd neergezet toen het nog bij geen kern hoorde: later opnieuw proberen. */
    public void pend(DeviceKey key) {
        pend(key, null);
    }

    /** Hetzelfde, en wie het neerzette (zie {@link #pendingPlacer}). */
    public void pend(DeviceKey key, @Nullable UUID placer) {
        Set<DeviceKey> keys = pending.computeIfAbsent(key.dimension(), dim -> new LinkedHashSet<>());
        if (keys.add(key)) {
            while (keys.size() > MAX_PENDING) {
                DeviceKey oldest = keys.iterator().next();
                keys.remove(oldest);
                pendingBy.remove(oldest);
            }
            setDirty();
        }
        if (placer != null && !placer.equals(pendingBy.put(key, placer))) {
            setDirty();
        }
    }

    /** Wie dit wachtende apparaat neerzette, of null als we dat niet weten. */
    public @Nullable UUID pendingPlacer(DeviceKey key) {
        return pendingBy.get(key);
    }

    /** Het wacht niet meer (het staat in een boek, of is weg). */
    public void unpend(DeviceKey key) {
        Set<DeviceKey> keys = pending.get(key.dimension());
        pendingBy.remove(key);
        if (keys != null && keys.remove(key)) {
            setDirty();
        }
    }

    // ================================================================ Forwards (de app Forward)

    /** Dit apparaat (van dit boek, of een ingang van deze kern) wordt geforward (of niet meer, met null). */
    public void setForward(UUID system, DeviceKey key, NetworkBook.@Nullable Forward forward) {
        if (forward == null) {
            dropForward(key);
            setDirty();
            return;
        }
        UUID before = forwardOwners.get(key);
        if (before != null && !before.equals(system)) {
            dropForward(key); // een ingang die van netwerk veranderde: de oude forward gaat weg
        }
        bookOf(system).putForward(key, forward);
        forwardOwners.put(key, system);
        forwardRevision++;
        setDirty();
    }

    /** De forward van dit apparaat is weg; de groep en bijnaam die een andere kern het gaf ook. */
    private void dropForward(DeviceKey key) {
        UUID source = forwardOwners.remove(key);
        NetworkBook book = source == null ? null : books.get(source);
        if (book != null && book.forward(key) != null) {
            book.putForward(key, null);
            forwardRevision++;
        }
        for (NetworkBook other : books.values()) {
            other.clearForeign(key);
        }
    }

    /** Het boek van een kern die niet meer bestaat: weg (met al zijn forwards). */
    public void forgetBook(UUID system) {
        NetworkBook book = books.remove(system);
        if (book == null) {
            return;
        }
        owners.values().removeIf(system::equals);
        forwardOwners.values().removeIf(system::equals);
        if (!book.forwards().isEmpty()) {
            forwardRevision++;
        }
        setDirty();
    }

    /**
     * Bij het starten van de server: de boeken van kernen die nergens meer zijn (niet in de wereld, en niet ingepakt als item)
     * weg. Zo'n kern werd bv. met een commando weggehaald.
     */
    public void forgetOrphans(MinecraftServer server) {
        CoreNetworkData network = CoreNetworkData.get(server);
        Set<UUID> packed = com.senne.imttech.security.PackedCores.get(server).systems();
        for (UUID system : List.copyOf(books.keySet())) {
            if (network.findSystem(system) == null && !packed.contains(system)) {
                forgetBook(system);
            }
        }
    }

    // ================================================================ Opslaan

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag all = new CompoundTag();
        books.forEach((system, book) -> all.put(system.toString(), book.save()));
        tag.put("Books", all);
        ListTag waiting = new ListTag();
        pending.values().forEach(keys -> keys.forEach(key -> {
            CompoundTag one = key.save();
            UUID by = pendingBy.get(key);
            if (by != null) {
                one.putUUID("By", by);
            }
            waiting.add(one);
        }));
        tag.put("Pending", waiting);
        return tag;
    }

    private static NetworkBooks load(CompoundTag tag, HolderLookup.Provider registries) {
        NetworkBooks data = new NetworkBooks();
        CompoundTag all = tag.getCompound("Books");
        for (String id : all.getAllKeys()) {
            UUID system;
            try {
                system = UUID.fromString(id);
            } catch (IllegalArgumentException e) {
                continue;
            }
            if (all.getTagType(id) != Tag.TAG_COMPOUND) {
                continue;
            }
            NetworkBook book = NetworkBook.load(all.getCompound(id));
            data.books.put(system, book);
            for (Relay relay : book.devices().relays()) {
                // Stond een apparaat (door een fout) in twee boeken, dan wint het eerste; het tweede ruimt de kern later op.
                data.owners.putIfAbsent(DeviceKey.of(relay), system);
            }
            for (DeviceKey key : book.forwards().keySet()) {
                data.forwardOwners.putIfAbsent(key, system);
            }
        }
        for (Tag element : tag.getList("Pending", Tag.TAG_COMPOUND)) {
            DeviceKey key = DeviceKey.load((CompoundTag) element);
            if (key != null) {
                data.pending.computeIfAbsent(key.dimension(), dim -> new LinkedHashSet<>()).add(key);
                if (((CompoundTag) element).hasUUID("By")) {
                    data.pendingBy.put(key, ((CompoundTag) element).getUUID("By"));
                }
            }
        }
        return data;
    }
}
