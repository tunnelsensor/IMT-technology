package com.senne.imttech.bot;

import com.senne.imttech.logic.program.LogicProgram;
import com.senne.imttech.logic.program.ProgramKind;
import com.senne.imttech.robot.GuardRobotEntity;
import com.senne.imttech.robot.RobotState;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.SecurityCores;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/**
 * Alle guard robots en security drones (hoofdstuk 25) van de wereld, ook die in een stuk wereld staan dat
 * nu niet geladen is: hun naam, eigenaar, waar ze het laatst waren, hun dock, hoe het met ze gaat en in het
 * gebied van welke beveiligingskern ze staan. De app Robots op de desktop leest hieruit, en hier wacht een
 * nieuw programma (hoofdstuk 23) voor een robot die niet geladen is, tot hij terug is en verbinding heeft.
 *
 * Een robot meldt zich zelf: als hij in de wereld komt, om de seconde, en als hij kapot gaat of opgepakt wordt
 * (dan gaat hij eruit). Elke robot krijgt een naam die bij zijn eigenaar nog niet bestaat: "Guard 1",
 * "Guard 2"... (een drone: "Drone 1"). In je code noem je hem bij die naam, daarom mag een eigenaar een naam
 * maar één keer hebben, voor robots en drones samen.
 *
 * Robots die er niet meer zijn (18 oktober, jouw wens: "zorg dat je robots die niet meer bestaan verdwijnen"):
 * staat een robot in een stuk wereld dat geladen is en draait, maar is hij er niet, dan gaat hij vanzelf uit de
 * lijst (zie {@link #sweep}). Een robot in een stuk wereld dat niet geladen is, kun je zelf weghalen met Delete in
 * de app Robots (zie Robots.desktop).
 *
 * Dit is "SavedData": Minecraft bewaart het in de wereld (data/imttech_bots.dat van de overworld).
 */
public final class BotNetwork extends SavedData {
    private static final String NAME = "imttech_bots";
    /** Zo lang mag een naam zijn. */
    public static final int MAX_NAME = 24;

    /**
     * Wat we van één robot weten.
     *
     * @param core    de beveiligingskern in wiens gebied hij stond (of null)
     * @param parts   de onderdelen van een robot (RobotParts.pack; een drone: 0)
     * @param program de naam van het programma dat hij draait ("" = geen)
     * @param seen    wanneer hij zich het laatst meldde (speltijd in ticks)
     * @param kind    een robot (ROBOT) of een drone (DRONE): welke programma's hij draait
     * @param squad   zijn squad (hoofdstuk 26, "" = geen)
     */
    public record Entry(UUID id, String name, @Nullable UUID owner, String ownerName, GlobalPos pos,
                        @Nullable BlockPos home, @Nullable GlobalPos core, int parts, RobotState state,
                        float battery, String program, long seen, ProgramKind kind, String squad) {
        /** Is het een drone? */
        public boolean drone() {
            return kind == ProgramKind.DRONE;
        }
    }

    private final Map<UUID, Entry> robots = new LinkedHashMap<>();
    /**
     * Programma's die wachten op een robot die niet geladen is (zoals LogicProgram.save ze schrijft; leeg = "geen
     * programma meer"). Hij krijgt het als hij terug is en verbinding heeft.
     */
    private final Map<UUID, CompoundTag> pending = new LinkedHashMap<>();
    /** Een opdracht van de server die wacht op een robot die niet geladen is (alleen de laatste telt). */
    private final Map<UUID, CompoundTag> pendingOrders = new LinkedHashMap<>();
    /** Aan of uit (activate/deactivate) voor een robot die niet geladen is. */
    private final Map<UUID, Boolean> pendingSwitch = new LinkedHashMap<>();

    public static BotNetwork get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(BotNetwork::new, BotNetwork::load), NAME);
    }

    public static BotNetwork get(ServerLevel level) {
        return get(level.getServer());
    }

    // ================================================================ Bijhouden

    /** Een robot meldt zich: zet hem erin of werk hem bij (en geef hem zijn wachtende programma, als hij verbinding heeft). */
    public void update(Bot bot) {
        // Wie al weg is (opgepakt of kapot), komt er niet meer in. Vroeger zette de knop Pick up hem hierdoor meteen
        // terug in de lijst: een "spookrobot" die zijn naam bezet hield (18 oktober).
        if (!(bot.level() instanceof ServerLevel level) || !bot.isAlive()) {
            return;
        }
        // Nieuw in de lijst (of terug na Delete), met een naam die een andere robot van zijn eigenaar al heeft? Dan krijgt
        // hij een vrije naam: in je code noem je een robot bij zijn naam, dus die mag maar één keer bestaan. (Robots van
        // niemand, zoals die van Biebia, krijgen hun naam al van TowerDrones.)
        if (bot.owner() != null && !robots.containsKey(bot.getUUID()) && bot.hasCustomName()
                && nameTaken(bot.owner(), bot.getName().getString(), bot.getUUID())) {
            bot.entity().setCustomName(net.minecraft.network.chat.Component.literal(freeName(bot.owner(), bot.programKind())));
        }
        CompoundTag waiting = pending.get(bot.getUUID());
        boolean connected = (waiting != null || pendingSwitch.containsKey(bot.getUUID()) || pendingOrders.containsKey(bot.getUUID()))
                && BotLink.connected(bot);
        if (waiting != null && connected) {
            bot.setProgram(waiting.isEmpty() ? null : LogicProgram.load(waiting));
            pending.remove(bot.getUUID());
            setDirty();
        }
        // Wat de server hem opdroeg terwijl hij weg was: eerst aan of uit, dan de opdracht.
        Boolean on = pendingSwitch.get(bot.getUUID());
        if (on != null && connected) {
            bot.setActive(on);
            pendingSwitch.remove(bot.getUUID());
            setDirty();
        }
        CompoundTag order = pendingOrders.get(bot.getUUID());
        if (order != null && connected) {
            bot.brain().order(order.getString("Order"), order.contains("Place") ? BlockPos.of(order.getLong("Place")) : null);
            pendingOrders.remove(bot.getUUID());
            setDirty();
        }
        SecurityCoreBlockEntity core = SecurityCores.coreAt(level, bot.blockPosition());
        Entry entry = new Entry(bot.getUUID(), bot.hasCustomName() ? bot.getName().getString() : "",
                bot.owner(), bot.ownerName(), GlobalPos.of(level.dimension(), bot.blockPosition()), bot.home(),
                core == null ? null : GlobalPos.of(level.dimension(), core.getBlockPos()), bot instanceof GuardRobotEntity robot ? robot.parts().pack() : 0,
                bot.state(), bot.batteryFraction(), bot.program() == null ? "" : bot.program().name(), level.getGameTime(),
                bot.programKind(), bot.squad());
        Entry old = robots.put(bot.getUUID(), entry);
        // Een squad (hoofdstuk 26): is hij nu helemaal neer? (En de oude squad, als hij van squad wisselde.)
        checkSquad(level, entry.core(), entry.squad());
        if (old != null && !old.squad().equalsIgnoreCase(entry.squad())) {
            checkSquad(level, old.core(), old.squad());
        }
        // Alleen "veranderd" als er echt iets anders is (de tijd alleen telt niet), zodat we niet elke seconde opslaan.
        if (old == null || !same(old, entry)) {
            setDirty();
        }
    }

    private static boolean same(Entry a, Entry b) {
        return a.name().equals(b.name()) && Objects.equals(a.owner(), b.owner()) && a.pos().equals(b.pos())
                && Objects.equals(a.home(), b.home()) && Objects.equals(a.core(), b.core()) && a.parts() == b.parts()
                && a.state() == b.state() && Math.abs(a.battery() - b.battery()) < 0.01f && a.program().equals(b.program())
                && a.kind() == b.kind() && a.squad().equals(b.squad());
    }

    /** Een robot is weg (kapot of opgepakt). */
    public void remove(UUID id) {
        remove(id, null);
    }

    /** Hetzelfde; met een wereld erbij kan zijn squad nu helemaal neer zijn (squad_down, hoofdstuk 26). */
    public void remove(UUID id, @Nullable ServerLevel level) {
        Entry gone = robots.remove(id);
        if (gone != null | pending.remove(id) != null | pendingOrders.remove(id) != null
                | pendingSwitch.remove(id) != null) {
            setDirty();
        }
        if (gone != null && level != null) {
            checkSquad(level, gone.core(), gone.squad());
        }
    }

    // ================================================================ Robots die er niet meer zijn (18 oktober)

    /** Zo lang (ticks) moet een robot stil zijn voor we kijken of hij er nog is: hij meldt zich om de seconde. */
    private static final int SILENT_TICKS = 60;
    /** Om de zoveel ticks kijken we dat na (zie onServerTick). */
    private static final int SWEEP_TICKS = 40;

    /** Na elke servertik: om de twee seconden de robots nakijken die zich niet meer melden. */
    public static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % SWEEP_TICKS == 0) {
            get(server).sweep(server);
        }
    }

    /**
     * Haalt de robots uit de lijst die er niet meer zijn, en geeft ze terug. Een robot meldt zich om de seconde. Deed
     * hij dat al 3 seconden niet, terwijl het stuk wereld waar hij het laatst stond (en alles eromheen) geladen is en
     * draait, dan zou hij daar nu moeten staan: is hij er niet, dan bestaat hij niet meer (een robot van voor deze
     * fix die je had opgepakt, of een die bij een crash verloren ging). Het logboek van zijn kern zegt het. Een robot
     * in een stuk wereld dat niet geladen is, laten we staan ("far away"): misschien is hij er nog.
     */
    public List<Entry> sweep(MinecraftServer server) {
        List<Entry> gone = new ArrayList<>();
        long now = server.overworld().getGameTime();
        for (Entry entry : List.copyOf(robots.values())) {
            if (now - entry.seen() < SILENT_TICKS) {
                continue;
            }
            ServerLevel level = server.getLevel(entry.pos().dimension());
            if (level == null || !watched(level, entry.pos().pos())
                    || level.getEntity(entry.id()) instanceof Bot bot && bot.isAlive()) {
                continue;
            }
            remove(entry.id(), level);
            gone.add(entry);
            log(server, entry, entry.name() + " no longer exists, so it was taken off the list");
        }
        return gone;
    }

    /**
     * Zou een robot op deze plek nu gevonden worden? Dat is zo als dit stuk wereld (chunk) draait en zijn wezens
     * geladen zijn (wezens laden apart, iets na de blokken). Liep of vloog hij sinds zijn laatste melding nog een paar
     * blokken verder, de chunk ernaast in, dan vinden we hem daar ook: een chunk naast een draaiende chunk is altijd
     * geladen (Minecraft laadt rond elke draaiende chunk een rand).
     */
    private static boolean watched(ServerLevel level, BlockPos pos) {
        return level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(pos)) && level.isPositionEntityTicking(pos);
    }

    /** Een regel in het logboek van de kern in wiens gebied deze robot stond (als die kern geladen is). */
    private static void log(MinecraftServer server, Entry entry, String text) {
        if (entry.core() == null) {
            return;
        }
        ServerLevel level = server.getLevel(entry.core().dimension());
        if (level != null && level.isLoaded(entry.core().pos())
                && level.getBlockEntity(entry.core().pos()) instanceof SecurityCoreBlockEntity core) {
            core.logEvent(com.senne.imttech.security.os.EventLog.Type.DEVICE, text, entry.name(), java.util.List.of());
        }
    }

    // ================================================================ Squads (hoofdstuk 26)

    /** Per kern en squad: stond er sinds de vorige keer iemand aan? (Alleen in het geheugen.) */
    private final Map<String, Boolean> squadUp = new java.util.HashMap<>();

    /** De robots en drones van deze squad bij deze kern (hoofdletters tellen niet). */
    public List<Entry> squad(GlobalPos core, String squad) {
        List<Entry> list = new ArrayList<>();
        for (Entry entry : robots.values()) {
            if (core.equals(entry.core()) && !squad.isEmpty() && entry.squad().equalsIgnoreCase(squad)) {
                list.add(entry);
            }
        }
        return list;
    }

    /**
     * Is deze squad nu helemaal neer? Dat is: er stond er sinds de vorige keer een aan, en nu ligt elk lid neer (de
     * Ion Blaster), heeft het geen stroom meer, of is het kapot. Dan horen je diagrammen
     * {@code when squad_down("Wave 1"):}. (Uitgezet telt niet als neer.)
     */
    private void checkSquad(ServerLevel level, @Nullable GlobalPos core, String squad) {
        if (core == null || squad.isEmpty()) {
            return;
        }
        List<Entry> members = squad(core, squad);
        String key = core + "#" + squad.toLowerCase(Locale.ROOT);
        boolean active = members.stream().anyMatch(entry -> entry.state() == RobotState.ACTIVE);
        boolean standing = members.stream().anyMatch(entry -> entry.state() == RobotState.ACTIVE || entry.state() == RobotState.STANDBY);
        if (active) {
            squadUp.put(key, true);
        } else if (!standing && Boolean.TRUE.equals(squadUp.get(key))) {
            squadUp.put(key, false);
            ServerLevel coreLevel = level.getServer().getLevel(core.dimension());
            if (coreLevel != null && coreLevel.isLoaded(core.pos())
                    && coreLevel.getBlockEntity(core.pos()) instanceof SecurityCoreBlockEntity coreEntity) {
                com.senne.imttech.logic.LogicRunner.squadDown(coreLevel, coreEntity, squad);
            }
        }
    }

    // ================================================================ Wachtende programma's (hoofdstuk 23)

    /** Dit programma (of null = geen programma meer) wacht op deze robot tot hij terug is en verbinding heeft. */
    public void setPending(UUID id, @Nullable LogicProgram program) {
        pending.put(id, program == null ? new CompoundTag() : program.save());
        setDirty();
    }

    /** Wat er op deze robot wacht (leeg = "geen programma meer"), of null als er niets wacht. */
    public @Nullable CompoundTag pending(UUID id) {
        return pending.get(id);
    }

    /** Deze opdracht (en eventueel een plek) wacht op deze robot; een vorige wachtende opdracht vervalt. */
    public void setPendingOrder(UUID id, String order, @Nullable BlockPos place) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Order", order);
        if (place != null) {
            tag.putLong("Place", place.asLong());
        }
        pendingOrders.put(id, tag);
        setDirty();
    }

    /** De opdracht die op deze robot wacht, of null. */
    public @Nullable String pendingOrder(UUID id) {
        CompoundTag tag = pendingOrders.get(id);
        return tag == null ? null : tag.getString("Order");
    }

    /** Aan (true) of uit (false) wacht op deze robot. */
    public void setPendingSwitch(UUID id, boolean on) {
        pendingSwitch.put(id, on);
        setDirty();
    }

    /** Wacht er aan (true) of uit (false) op deze robot, of null. */
    public @Nullable Boolean pendingSwitch(UUID id) {
        return pendingSwitch.get(id);
    }

    public @Nullable Entry get(UUID id) {
        return robots.get(id);
    }

    /** Alle robots, in de volgorde waarin ze erbij kwamen. */
    public List<Entry> all() {
        return List.copyOf(robots.values());
    }

    /** De robots van deze eigenaar. */
    public List<Entry> ownedBy(@Nullable UUID owner) {
        List<Entry> list = new ArrayList<>();
        for (Entry entry : robots.values()) {
            if (Objects.equals(entry.owner(), owner)) {
                list.add(entry);
            }
        }
        return list;
    }

    /** De robots in het gebied van deze kern (zoals ze zich het laatst meldden). */
    public List<Entry> atCore(GlobalPos core) {
        List<Entry> list = new ArrayList<>();
        for (Entry entry : robots.values()) {
            if (core.equals(entry.core())) {
                list.add(entry);
            }
        }
        return list;
    }

    // ================================================================ Namen

    /** Heeft een andere robot van deze eigenaar al deze naam (hoofdletters tellen niet)? */
    public boolean nameTaken(@Nullable UUID owner, String name, @Nullable UUID except) {
        for (Entry entry : robots.values()) {
            if (Objects.equals(entry.owner(), owner) && !entry.id().equals(except)
                    && entry.name().toLowerCase(Locale.ROOT).equals(name.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    /** De eerste vrije naam voor een nieuwe robot van deze eigenaar: "Guard 1", "Guard 2"... */
    public String freeName(@Nullable UUID owner) {
        return freeName(owner, ProgramKind.ROBOT);
    }

    /** Hetzelfde, voor een robot ("Guard 1") of een drone ("Drone 1"). */
    public String freeName(@Nullable UUID owner, ProgramKind kind) {
        String prefix = kind == ProgramKind.DRONE ? "Drone " : "Guard ";
        for (int i = 1; ; i++) {
            String name = prefix + i;
            if (!nameTaken(owner, name, null)) {
                return name;
            }
        }
    }

    /** Een naam die je zelf typt: zonder spaties eromheen, niet leeg, niet te lang. Null = niet goed. */
    public static @Nullable String cleanName(String typed) {
        String name = typed.strip();
        if (name.isEmpty() || name.length() > MAX_NAME || name.chars().anyMatch(c -> c < ' ' || c == '"')) {
            return null;
        }
        return name;
    }

    // ================================================================ Opslaan

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Entry entry : robots.values()) {
            CompoundTag item = new CompoundTag();
            item.putUUID("Id", entry.id());
            item.putString("Name", entry.name());
            if (entry.owner() != null) {
                item.putUUID("Owner", entry.owner());
            }
            item.putString("OwnerName", entry.ownerName());
            putPos(item, "Pos", entry.pos());
            if (entry.home() != null) {
                item.putLong("Home", entry.home().asLong());
            }
            if (entry.core() != null) {
                putPos(item, "Core", entry.core());
            }
            item.putInt("Parts", entry.parts());
            item.putString("Kind", entry.kind().name());
            if (!entry.squad().isEmpty()) {
                item.putString("Squad", entry.squad());
            }
            item.putString("State", entry.state().name());
            item.putFloat("Battery", entry.battery());
            item.putString("Program", entry.program());
            item.putLong("Seen", entry.seen());
            list.add(item);
        }
        tag.put("Robots", list);
        ListTag waiting = new ListTag();
        for (Map.Entry<UUID, CompoundTag> entry : pending.entrySet()) {
            CompoundTag item = new CompoundTag();
            item.putUUID("Id", entry.getKey());
            item.put("Program", entry.getValue());
            waiting.add(item);
        }
        tag.put("Pending", waiting);
        ListTag orders = new ListTag();
        for (Map.Entry<UUID, CompoundTag> entry : pendingOrders.entrySet()) {
            CompoundTag item = entry.getValue().copy();
            item.putUUID("Id", entry.getKey());
            orders.add(item);
        }
        tag.put("PendingOrders", orders);
        ListTag switches = new ListTag();
        for (Map.Entry<UUID, Boolean> entry : pendingSwitch.entrySet()) {
            CompoundTag item = new CompoundTag();
            item.putUUID("Id", entry.getKey());
            item.putBoolean("On", entry.getValue());
            switches.add(item);
        }
        tag.put("PendingSwitch", switches);
        return tag;
    }

    /** Leest wat {@link #save} schreef (public voor de tests). */
    public static BotNetwork load(CompoundTag tag, HolderLookup.Provider registries) {
        BotNetwork data = new BotNetwork();
        for (Tag element : tag.getList("Robots", Tag.TAG_COMPOUND)) {
            CompoundTag item = (CompoundTag) element;
            RobotState state;
            try {
                state = RobotState.valueOf(item.getString("State"));
            } catch (IllegalArgumentException e) {
                state = RobotState.STANDBY;
            }
            UUID id = item.getUUID("Id");
            data.robots.put(id, new Entry(id, item.getString("Name"), item.hasUUID("Owner") ? item.getUUID("Owner") : null,
                    item.getString("OwnerName"), getPos(item, "Pos"),
                    item.contains("Home") ? BlockPos.of(item.getLong("Home")) : null,
                    item.contains("Core") ? getPos(item, "Core") : null, item.getInt("Parts"), state,
                    item.getFloat("Battery"), item.getString("Program"), item.getLong("Seen"),
                    item.contains("Kind") ? ProgramKind.byName(item.getString("Kind")) : ProgramKind.ROBOT, item.getString("Squad")));
        }
        for (Tag element : tag.getList("Pending", Tag.TAG_COMPOUND)) {
            CompoundTag item = (CompoundTag) element;
            if (item.hasUUID("Id")) {
                data.pending.put(item.getUUID("Id"), item.getCompound("Program"));
            }
        }
        for (Tag element : tag.getList("PendingOrders", Tag.TAG_COMPOUND)) {
            CompoundTag item = ((CompoundTag) element).copy();
            if (item.hasUUID("Id")) {
                UUID id = item.getUUID("Id");
                item.remove("Id");
                data.pendingOrders.put(id, item);
            }
        }
        for (Tag element : tag.getList("PendingSwitch", Tag.TAG_COMPOUND)) {
            CompoundTag item = (CompoundTag) element;
            if (item.hasUUID("Id")) {
                data.pendingSwitch.put(item.getUUID("Id"), item.getBoolean("On"));
            }
        }
        return data;
    }

    private static void putPos(CompoundTag tag, String key, GlobalPos pos) {
        tag.putString(key + "Dim", pos.dimension().location().toString());
        tag.putLong(key, pos.pos().asLong());
    }

    private static GlobalPos getPos(CompoundTag tag, String key) {
        ResourceLocation dim = ResourceLocation.tryParse(tag.getString(key + "Dim"));
        ResourceKey<Level> level = dim == null ? Level.OVERWORLD : ResourceKey.create(Registries.DIMENSION, dim);
        return GlobalPos.of(level, BlockPos.of(tag.getLong(key)));
    }
}
