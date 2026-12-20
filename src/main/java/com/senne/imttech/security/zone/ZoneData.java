package com.senne.imttech.security.zone;

import com.senne.imttech.logic.Datacenters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/**
 * Alle zones van de wereld (hoofdstuk 10 van het plan, 8 oktober: "binnen deze zone kunnen enkel
 * players met toestemming plaatsen/breken").
 *
 * Een zone hoort bij een beveiligingskern: de kubussen die de eigenaar tekende, van wie de kern is,
 * wie hij vertrouwt, en of de kern genoeg stroom heeft. Waarom staat dat hier, en niet alleen in de
 * kern? Iemand kan aan de rand van je zone staan terwijl de chunk van de kern niet geladen is; ook
 * dan moet de zone werken. Daarom vertelt de kern het hier, en geldt voor een kern die niet geladen
 * is wat hij het laatst zei (net als bij {@link Datacenters}).
 *
 * Dit is "SavedData": Minecraft bewaart het in de wereld (data/imttech_zones.dat van de
 * overworld), voor alle dimensies samen.
 */
public final class ZoneData extends SavedData {
    private static final String NAME = "imttech_zones";

    /** De zone van één kern. */
    public static final class Zone {
        private final GlobalPos core;
        private @Nullable UUID owner;
        private String ownerName = "";
        private final Set<UUID> trusted = new LinkedHashSet<>();
        /** Had de kern de laatste keer genoeg stroom voor zichzelf en de zone? */
        private boolean powered = true;
        /** Hoofdstuk 149: heeft minstens een samengevoegde partner van deze kern wel stroom? (Afgeleid, niet bewaard.) */
        private boolean partnerPowered;
        private List<ZoneBox> boxes = List.of();
        /** Hoofdstuk 149: de kernen die in deze kern zijn opgegaan (zelfde dimensie). Hun bereik telt bij het onze. */
        private List<BlockPos> partners = List.of();
        /** Hoofdstuk 149: de kern waar deze kern in is opgegaan, of null. Zijn zone is dan leeg: alles staat bij die kern. */
        private @Nullable BlockPos host;
        /** De kleinste doos om alle kubussen heen (om snel "hier zeker niet" te zeggen), of null zonder kubussen. */
        private @Nullable ZoneBox bounds;
        /** Hoeveel blokken de zone telt (kubussen die over elkaar liggen tellen één keer). */
        private long volume;

        private Zone(GlobalPos core) {
            this.core = core;
        }

        public GlobalPos core() {
            return core;
        }

        public @Nullable UUID owner() {
            return owner;
        }

        public String ownerName() {
            return ownerName;
        }

        public boolean powered() {
            return powered;
        }

        /** De kubussen, in de volgorde waarin ze erbij kwamen (de app nummert ze zo: 1, 2, 3...). */
        public List<ZoneBox> boxes() {
            return boxes;
        }

        public boolean hasBoxes() {
            return !boxes.isEmpty();
        }

        /** Hoofdstuk 149: de kernen die in deze kern zijn opgegaan. */
        public List<BlockPos> partners() {
            return partners;
        }

        /** Hoofdstuk 149: de kern waar deze kern in is opgegaan, of null. */
        public @Nullable BlockPos host() {
            return host;
        }

        /**
         * Hoofdstuk 149: waar de zone hooguit mag komen: het bereik van de kern zelf, en bij samengevoegde kernen de kleinste
         * kubus om het bereik van alle kernen heen.
         */
        public ZoneBox reach() {
            ZoneBox reach = com.senne.imttech.security.SecurityCores.zoneRangeOf(core.pos());
            for (BlockPos partner : partners) {
                ZoneBox other = com.senne.imttech.security.SecurityCores.zoneRangeOf(partner);
                reach = ZoneBox.of(
                        new BlockPos(Math.min(reach.min().getX(), other.min().getX()), Math.min(reach.min().getY(), other.min().getY()),
                                Math.min(reach.min().getZ(), other.min().getZ())),
                        new BlockPos(Math.max(reach.max().getX(), other.max().getX()), Math.max(reach.max().getY(), other.max().getY()),
                                Math.max(reach.max().getZ(), other.max().getZ())));
            }
            return reach;
        }

        public long volume() {
            return volume;
        }

        /** De kleinste doos om alle kubussen heen (niet afgeknipt op ZONE_RANGE), of null zonder kubussen. */
        public @Nullable ZoneBox bounds() {
            return bounds;
        }

        /**
         * Beschermt de zone nu? Dat kan alleen als de kern van iemand is (een speler, of een naam zoals de DLA van een bunker),
         * er kubussen zijn, en de kern genoeg stroom heeft.
         */
        public boolean active() {
            // Een samengevoegde zone blijft staan zolang minstens een kern van de groep stroom heeft en er is.
            // Een bunker van DLA heeft een naam als eigenaar maar geen speler (die bestaat niet): zijn zone beschermt toch, tegen
            // iedereen (niemand is er bouwer), tot een speler de kern overneemt.
            return (owner != null || !ownerName.isEmpty()) && (powered || partnerPowered) && hasBoxes();
        }

        /**
         * Het stuk van deze kubus dat nu mag beschermen: binnen ZONE_RANGE van de kern (null als er niets overblijft). Maak
         * je ZONE_RANGE in de config kleiner, dan beschermt de zone meteen alleen nog tot daar; de getekende kubussen
         * blijven bewaard, dus maak je hem weer groter, dan is alles terug.
         */
        private @Nullable ZoneBox inReach(ZoneBox box) {
            return box.overlap(reach());
        }

        /** De kubussen zoals ze nu beschermen: afgeknipt op het bereik van de kern (zie {@link #inReach}). */
        public List<ZoneBox> boxesInReach() {
            List<ZoneBox> fitted = new ArrayList<>();
            for (ZoneBox box : boxes) {
                ZoneBox part = inReach(box);
                if (part != null) {
                    fitted.add(part);
                }
            }
            return fitted;
        }

        /**
         * Hoort dit blok bij de zone? De kern zelf hoort er altijd bij (zodra er een kubus is): anders
         * hakte je gewoon de kern weg, en was de zone weg.
         */
        public boolean contains(BlockPos pos) {
            if (bounds == null) {
                return false;
            }
            if (pos.equals(core.pos())) {
                return true;
            }
            if (!bounds.contains(pos) || !com.senne.imttech.security.SecurityCores.withinZoneRange(core.pos(), pos)) {
                return false;
            }
            for (ZoneBox box : boxes) {
                if (box.contains(pos)) {
                    return true;
                }
            }
            return false;
        }

        /** Raakt een van de kubussen (of de kern) dit stuk ruimte? */
        public boolean intersects(net.minecraft.world.phys.AABB area) {
            if (bounds == null) {
                return false;
            }
            if (area.contains(core.pos().getCenter())) {
                return true;
            }
            for (ZoneBox box : boxesInReach()) {
                if (area.intersects(box.min().getX(), box.min().getY(), box.min().getZ(),
                        box.max().getX() + 1, box.max().getY() + 1, box.max().getZ() + 1)) {
                    return true;
                }
            }
            return false;
        }

        /** Ligt een van de kubussen (deels) in {@code box}? */
        public boolean touches(ZoneBox box) {
            if (bounds == null || bounds.overlap(box) == null) {
                return false;
            }
            for (ZoneBox own : boxesInReach()) {
                if (own.overlap(box) != null) {
                    return true;
                }
            }
            return false;
        }

        /**
         * Mag deze speler hier bouwen? Dezelfde vrienden als bij de torentjes (zie
         * SecurityCores.isFriend): de eigenaar en wie hij vertrouwt (de app Access). Zijn scoreboard-team alleen als
         * {@code [rules] teamsAreFriends} aan staat (hoofdstuk 110, zie security/TeamFriends).
         */
        public boolean isBuilder(ServerLevel level, Player player) {
            if (isBuilder(level, player.getUUID(), player.getScoreboardName())) {
                return true;
            }
            // Hoofdstuk 164: wie de eigenaar of een vertrouwde speler nu overneemt (een Soul Link), bouwt hier zoals hij.
            com.senne.imttech.crystal.SoulLink.Link link = com.senne.imttech.crystal.SoulLink.of(player);
            return link != null && isBuilder(level, link.target(), link.targetName());
        }

        /** Hetzelfde, op nummer en naam (ook voor wie nu offline is, zoals wie een Remote Frag plakte). */
        public boolean isBuilder(ServerLevel level, @Nullable UUID id, String name) {
            if (isOwnerOrTrusted(id)) {
                return true;
            }
            return id != null && owner != null && !com.senne.imttech.training.Training.isDrillTrainee(core, id)
                    && com.senne.imttech.security.TeamFriends.allied(level, ownerName, name);
        }

        /**
         * Mag deze speler de rand van de zone zien (en dus ook de kabels erin door de muur, zie CableSight)? Alleen de
         * eigenaar en wie hij in Access zette, nooit een team (hoofdstuk 110). Jouw wens, 14 november: "zorg dat je,
         * zoals de kabels, enkel je eigen zoneborders kunt zien".
         */
        public boolean seesBorder(Player player) {
            return isOwnerOrTrusted(player.getUUID());
        }

        /** De eigenaar of een vertrouwde speler uit Access (niet de trainee van een oefening, hoofdstuk 27). */
        private boolean isOwnerOrTrusted(@Nullable UUID id) {
            // De trainee van een oefening bouwt en sloopt hier zoals een indringer, ook als het zijn zone is.
            if (owner == null || id == null || com.senne.imttech.training.Training.isDrillTrainee(core, id)) {
                return false;
            }
            return owner.equals(id) || trusted.contains(id);
        }

        /** Alleen de kubussen veranderen (en wat we daaruit uitrekenen). */
        private void setBoxes(List<ZoneBox> newBoxes) {
            boxes = List.copyOf(newBoxes);
            volume = unionVolume(boxes);
            if (boxes.isEmpty()) {
                bounds = null;
                return;
            }
            BlockPos low = boxes.getFirst().min();
            BlockPos high = boxes.getFirst().max();
            for (ZoneBox box : boxes) {
                low = new BlockPos(Math.min(low.getX(), box.min().getX()), Math.min(low.getY(), box.min().getY()),
                        Math.min(low.getZ(), box.min().getZ()));
                high = new BlockPos(Math.max(high.getX(), box.max().getX()), Math.max(high.getY(), box.max().getY()),
                        Math.max(high.getZ(), box.max().getZ()));
            }
            bounds = ZoneBox.of(low, high);
        }
    }

    private final Map<GlobalPos, Zone> zones = new LinkedHashMap<>();
    /**
     * Wat er met de zones van een eigenaar gebeurde terwijl hij offline was (hoofdstuk 10, stap 7):
     * hoeveel klappen en hoeveel blokken. Bij het inloggen vertelt I.M.T het, dan is het weg.
     */
    private final Map<UUID, int[]> awayReports = new HashMap<>();
    /** Per dimensie de zones met kubussen (opnieuw opgebouwd na elke verandering). Niet bewaard. */
    private @Nullable Map<ResourceKey<Level>, List<Zone>> byLevel;
    /** Telt elke verandering; de client krijgt de zones opnieuw als dit getal veranderde. Niet bewaard. */
    private int changes;

    public static ZoneData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(ZoneData::new, ZoneData::load), NAME);
    }

    public static ZoneData get(ServerLevel level) {
        return get(level.getServer());
    }

    // ================================================================ Opzoeken

    /** De zone van deze kern, of null als hij er (nog) geen heeft. */
    public @Nullable Zone zone(GlobalPos core) {
        return zones.get(core);
    }

    /** De zone waar dit blok bij hoort (actief of niet), of null. Zones liggen nooit over elkaar heen. */
    public @Nullable Zone at(ResourceKey<Level> dimension, BlockPos pos) {
        for (Zone zone : in(dimension)) {
            if (zone.contains(pos)) {
                return zone;
            }
        }
        return null;
    }

    /** Alle zones met kubussen in deze dimensie. */
    public List<Zone> in(ResourceKey<Level> dimension) {
        if (byLevel == null) {
            byLevel = new HashMap<>();
            for (Zone zone : zones.values()) {
                if (zone.hasBoxes()) {
                    byLevel.computeIfAbsent(zone.core().dimension(), key -> new ArrayList<>()).add(zone);
                }
            }
        }
        return byLevel.getOrDefault(dimension, List.of());
    }

    /**
     * Alle kernen met een eigenaar in deze dimensie, ook zonder kubussen (zo vindt de Zone Marker je
     * kern, ook als zijn stuk wereld niet geladen is).
     */
    public List<Zone> owned(ResourceKey<Level> dimension) {
        List<Zone> owned = new ArrayList<>();
        for (Zone zone : zones.values()) {
            if (zone.owner != null && zone.core.dimension().equals(dimension)) {
                owned.add(zone);
            }
        }
        return owned;
    }

    /** Telt elke verandering aan een zone (zie {@link #changes}). */
    public int changes() {
        return changes;
    }

    // ================================================================ Veranderen

    private Zone zoneFor(GlobalPos core) {
        return zones.computeIfAbsent(core, Zone::new);
    }

    private void changed() {
        byLevel = null;
        changes++;
        setDirty();
    }

    /** De kern vertelt van wie hij is en wie er mag bouwen. Alleen als er iets veranderde, wordt het bewaard. */
    public void report(GlobalPos core, @Nullable UUID owner, String ownerName, Collection<UUID> trusted) {
        Zone zone = zones.get(core);
        if (zone == null) {
            if (owner == null) {
                return; // een kern van niemand zonder zone: niets te onthouden
            }
            zone = zoneFor(core);
        }
        if (Objects.equals(zone.owner, owner) && zone.ownerName.equals(ownerName) && zone.trusted.equals(Set.copyOf(trusted))) {
            return;
        }
        zone.owner = owner;
        zone.ownerName = ownerName;
        zone.trusted.clear();
        zone.trusted.addAll(trusted);
        changed();
    }

    /** Heeft de kern genoeg stroom voor de zone? */
    public void setPowered(GlobalPos core, boolean powered) {
        Zone zone = zoneFor(core);
        if (zone.powered != powered) {
            zone.powered = powered;
            refreshGroup(zone.host != null ? zone.host : zone.core.pos(), core.dimension());
            changed();
        }
    }

    /** Hoofdstuk 149: werkt bij of een host nog een partner met stroom heeft. */
    private void refreshGroup(BlockPos hostPos, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim) {
        Zone host = zones.get(GlobalPos.of(dim, hostPos));
        if (host == null) {
            return;
        }
        boolean any = false;
        for (BlockPos partner : host.partners) {
            Zone other = zones.get(GlobalPos.of(dim, partner));
            if (other != null && other.powered) {
                any = true;
            }
        }
        host.partnerPowered = any;
    }

    /** Nieuwe kubussen voor de zone van deze kern (de kern heeft ze al passend gemaakt). */
    public void setBoxes(GlobalPos core, List<ZoneBox> boxes) {
        Zone zone = zoneFor(core);
        if (!zone.boxes.equals(boxes)) {
            zone.setBoxes(boxes);
            changed();
        }
    }

    /** Hoofdstuk 149: {@code partner} gaat op in {@code host}: het bereik van de host wordt groter, de partner wijst naar de host. */
    public void merge(GlobalPos host, GlobalPos partner) {
        Zone hostZone = zoneFor(host);
        List<BlockPos> list = new ArrayList<>(hostZone.partners);
        if (!list.contains(partner.pos())) {
            list.add(partner.pos());
        }
        hostZone.partners = List.copyOf(list);
        zoneFor(partner).host = host.pos();
        refreshGroup(host.pos(), host.dimension());
        changed();
    }

    /** Hoofdstuk 149: de partner is weer los van zijn host (afgebroken, of de host is weg). */
    public void unmerge(GlobalPos partner) {
        Zone own = zones.get(partner);
        if (own == null || own.host == null) {
            return;
        }
        Zone hostZone = zones.get(GlobalPos.of(partner.dimension(), own.host));
        if (hostZone != null) {
            List<BlockPos> list = new ArrayList<>(hostZone.partners);
            list.remove(partner.pos());
            hostZone.partners = List.copyOf(list);
        }
        own.host = null;
        if (hostZone != null) {
            refreshGroup(hostZone.core.pos(), partner.dimension());
        }
        changed();
    }

    /** De kern is weg (afgebroken): zijn zone ook. */
    public void forget(GlobalPos core) {
        // Hoofdstuk 149: een samengevoegde kern die wegvalt laat de rest los (een host zijn partners, een partner zijn host).
        Zone gone = zones.get(core);
        if (gone != null && gone.host == null && !gone.partners.isEmpty()) {
            // De host valt weg maar er zijn nog kernen in de groep: de zone gaat naar de eerste partner die er nog is,
            // en verdwijnt pas als de laatste kern van de groep weg is.
            Zone heir = null;
            for (BlockPos partner : gone.partners) {
                heir = zones.get(GlobalPos.of(core.dimension(), partner));
                if (heir != null) {
                    break;
                }
            }
            if (heir != null) {
                heir.owner = gone.owner;
                heir.ownerName = gone.ownerName;
                heir.trusted.clear();
                heir.trusted.addAll(gone.trusted);
                heir.setBoxes(gone.boxes);
                List<BlockPos> rest = new ArrayList<>(gone.partners);
                rest.remove(heir.core.pos());
                heir.partners = List.copyOf(rest);
                heir.host = null;
                for (BlockPos other : rest) {
                    Zone o = zones.get(GlobalPos.of(core.dimension(), other));
                    if (o != null) {
                        o.host = heir.core.pos();
                    }
                }
                gone.partners = List.of();
                refreshGroup(heir.core.pos(), core.dimension());
            }
        }
        gone = zones.get(core);
        if (gone != null) {
            for (BlockPos partner : List.copyOf(gone.partners)) {
                Zone other = zones.get(GlobalPos.of(core.dimension(), partner));
                if (other != null) {
                    other.host = null;
                }
            }
            unmerge(core);
        }
        if (zones.remove(core) != null) {
            changed();
        }
    }

    // ================================================================ Terwijl je weg was

    /** Een klap op een zone van deze eigenaar, terwijl hij offline is. */
    public void addAwayReport(UUID owner, int blocks) {
        int[] report = awayReports.computeIfAbsent(owner, key -> new int[2]);
        report[0]++;
        report[1] += blocks;
        setDirty();
    }

    /** Het verslag van deze eigenaar ({klappen, blokken}), en meteen weg; null als er niets was. */
    public int @Nullable [] takeAwayReport(UUID owner) {
        int[] report = awayReports.remove(owner);
        if (report != null) {
            setDirty();
        }
        return report;
    }

    // ================================================================ Rekenen

    /**
     * Hoeveel blokken liggen er in deze kubussen samen? Kubussen mogen over elkaar liggen; wat dubbel ligt, telt één keer.
     * We knippen de ruimte langs alle x-randen van de kubussen in plakken; elke plak langs de y-randen van de kubussen die
     * erin liggen in stroken; en in elke strook voegen we de stukjes langs z van die kubussen samen en tellen hoe lang ze
     * samen zijn. Hoofdstuk 117 (gemeld door superheromod-97): tot dan probeerden we elk stukje van een raster tot 95 x 95
     * x 95 tegen elke kubus, en dat kostte met 48 kubussen tot 145 ms bij elke klik in de app Zone; zo is het een paar ms.
     */
    static long unionVolume(List<ZoneBox> boxes) {
        if (boxes.isEmpty()) {
            return 0;
        }
        if (boxes.size() == 1) {
            return boxes.getFirst().volume();
        }
        int[] xs = edges(boxes, Direction.Axis.X);
        List<ZoneBox> slab = new ArrayList<>();
        List<ZoneBox> strip = new ArrayList<>();
        long total = 0;
        for (int i = 0; i + 1 < xs.length; i++) {
            slab.clear();
            for (ZoneBox box : boxes) {
                if (box.min().getX() <= xs[i] && box.max().getX() + 1 >= xs[i + 1]) {
                    slab.add(box);
                }
            }
            if (slab.isEmpty()) {
                continue;
            }
            int[] ys = edges(slab, Direction.Axis.Y);
            long area = 0;
            for (int j = 0; j + 1 < ys.length; j++) {
                strip.clear();
                for (ZoneBox box : slab) {
                    if (box.min().getY() <= ys[j] && box.max().getY() + 1 >= ys[j + 1]) {
                        strip.add(box);
                    }
                }
                if (strip.isEmpty()) {
                    continue;
                }
                // De stukjes langs z van deze strook, op volgorde, samengevoegd.
                strip.sort(java.util.Comparator.comparingInt(box -> box.min().getZ()));
                long length = 0;
                int from = strip.getFirst().min().getZ();
                int to = strip.getFirst().max().getZ() + 1;
                for (ZoneBox box : strip) {
                    int start = box.min().getZ();
                    int end = box.max().getZ() + 1;
                    if (start > to) {
                        length += to - from;
                        from = start;
                        to = end;
                    } else {
                        to = Math.max(to, end);
                    }
                }
                length += to - from;
                area += length * (ys[j + 1] - ys[j]);
            }
            total += area * (xs[i + 1] - xs[i]);
        }
        return total;
    }

    /** Alle randen van deze kubussen langs één as (het begin, en één voorbij het eind), op volgorde en elk één keer. */
    private static int[] edges(List<ZoneBox> boxes, Direction.Axis axis) {
        TreeSet<Integer> edges = new TreeSet<>();
        for (ZoneBox box : boxes) {
            edges.add(box.min().get(axis));
            edges.add(box.max().get(axis) + 1);
        }
        int[] sorted = new int[edges.size()];
        int i = 0;
        for (int edge : edges) {
            sorted[i++] = edge;
        }
        return sorted;
    }

    // ================================================================ Opslaan

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Zone zone : zones.values()) {
            CompoundTag item = new CompoundTag();
            item.putString("Core", Datacenters.key(zone.core));
            if (zone.owner != null) {
                item.putUUID("Owner", zone.owner);
            }
            item.putString("OwnerName", zone.ownerName);
            ListTag trustedList = new ListTag();
            for (UUID id : zone.trusted) {
                trustedList.add(NbtUtils.createUUID(id));
            }
            item.put("Trusted", trustedList);
            item.putBoolean("Powered", zone.powered);
            ListTag boxList = new ListTag();
            for (ZoneBox box : zone.boxes) {
                boxList.add(box.save());
            }
            item.put("Boxes", boxList);
            if (zone.host != null) {
                item.putLong("Host", zone.host.asLong());
            }
            if (!zone.partners.isEmpty()) {
                net.minecraft.nbt.LongArrayTag partnerList = new net.minecraft.nbt.LongArrayTag(
                        zone.partners.stream().mapToLong(BlockPos::asLong).toArray());
                item.put("Partners", partnerList);
            }
            list.add(item);
        }
        tag.put("Zones", list);
        ListTag reports = new ListTag();
        for (Map.Entry<UUID, int[]> entry : awayReports.entrySet()) {
            CompoundTag item = new CompoundTag();
            item.putUUID("Owner", entry.getKey());
            item.putInt("Blasts", entry.getValue()[0]);
            item.putInt("Blocks", entry.getValue()[1]);
            reports.add(item);
        }
        tag.put("AwayReports", reports);
        return tag;
    }

    public static ZoneData load(CompoundTag tag, HolderLookup.Provider registries) {
        ZoneData data = new ZoneData();
        for (Tag element : tag.getList("Zones", Tag.TAG_COMPOUND)) {
            CompoundTag item = (CompoundTag) element;
            GlobalPos core = Datacenters.fromKey(item.getString("Core"));
            if (core == null) {
                continue;
            }
            Zone zone = data.zoneFor(core);
            zone.owner = item.hasUUID("Owner") ? item.getUUID("Owner") : null;
            zone.ownerName = item.getString("OwnerName");
            for (Tag id : item.getList("Trusted", Tag.TAG_INT_ARRAY)) {
                zone.trusted.add(NbtUtils.loadUUID(id));
            }
            zone.powered = !item.contains("Powered") || item.getBoolean("Powered");
            List<ZoneBox> boxes = new ArrayList<>();
            for (Tag box : item.getList("Boxes", Tag.TAG_INT_ARRAY)) {
                ZoneBox loaded = ZoneBox.load(((IntArrayTag) box).getAsIntArray());
                if (loaded != null) {
                    boxes.add(loaded);
                }
            }
            zone.setBoxes(boxes);
            zone.host = item.contains("Host") ? BlockPos.of(item.getLong("Host")) : null;
            List<BlockPos> partnerList = new ArrayList<>();
            for (long packed : item.getLongArray("Partners")) {
                partnerList.add(BlockPos.of(packed));
            }
            zone.partners = List.copyOf(partnerList);
        }
        for (Zone zone : List.copyOf(data.zones.values())) {
            if (zone.host == null && !zone.partners.isEmpty()) {
                data.refreshGroup(zone.core.pos(), zone.core.dimension());
            }
        }
        for (Tag element : tag.getList("AwayReports", Tag.TAG_COMPOUND)) {
            CompoundTag item = (CompoundTag) element;
            if (item.hasUUID("Owner")) {
                data.awayReports.put(item.getUUID("Owner"), new int[] {item.getInt("Blasts"), item.getInt("Blocks")});
            }
        }
        return data;
    }

    /** Voor de tests: wat er in een opgeslagen versie van deze zones staat. */
    public static List<ZoneBox> boxesAfterReload(ZoneData data, GlobalPos core, HolderLookup.Provider registries) {
        ZoneData reloaded = load(data.save(new CompoundTag(), registries), registries);
        Zone zone = reloaded.zone(core);
        return zone == null ? Collections.emptyList() : zone.boxes();
    }
}
