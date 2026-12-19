package com.senne.imttech.security.net;

import com.senne.imttech.alarm.AlarmSpeakerBlock;
import com.senne.imttech.alarm.AlarmSpeakerBlockEntity;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.energy.PowerCabinetBlock;
import com.senne.imttech.imt.ImtData;
import com.senne.imttech.imt.ImtServer;
import com.senne.imttech.imt.ImtUplink;
import com.senne.imttech.lan.LanGrid;
import com.senne.imttech.lan.NetworkConnectable;
import com.senne.imttech.light.LightSwitchBlock;
import com.senne.imttech.logic.Datacenters;
import com.senne.imttech.network.ImtMessagePayload;
import com.senne.imttech.redstone.ImtRedstone;
import com.senne.imttech.redstone.ImtRelays;
import com.senne.imttech.redstone.Relay;
import com.senne.imttech.redstone.RelayBlock;
import com.senne.imttech.registry.ModAttachments;
import com.senne.imttech.security.CameraBlock;
import com.senne.imttech.security.CameraBlockEntity;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.SecurityCores;
import com.senne.imttech.shield.ImtSwitchable;
import com.senne.imttech.shield.LaserBridgeBlock;
import com.senne.imttech.shield.LaserEmitterBlock;
import com.senne.imttech.turret.TurretBlock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Hoofdstuk 158: elk apparaat hoort bij één netwerk (jouw wens van 21 november: "vanaf nu moet alles bij 1 netwerk horen, ben
 * je niet verbonden met dat netwerk dan heb je die dingen niet").
 *
 * <h2>Welk netwerk?</h2>
 * Het netwerk van een apparaat is de kern waar het bij hoort ({@link #membership}): een apparaat met een netwerkkabel (of via
 * een Router) hoort bij de kern aan het andere eind van die kabel; een oud relais, een lichtschakelaar, een koepel en een
 * stroomkast horen bij de kern in wiens gebied ze staan (zie SecurityCores.controllerOf). De namen en groepen van de
 * apparaten staan in het netwerkboek van die kern (NetworkBook), niet meer bij de speler (jouw antwoord: "Op de kern").
 *
 * <h2>Je bril</h2>
 * Je bril hoort bij het netwerk van de kern waarmee hij verbonden is (G-menu, Systems, Datacenter: IP en wachtwoord). Alleen
 * de apparaten van dat netwerk (en wat andere kernen ernaartoe forwarden, de app Forward) zie en schakel je met je bril: een
 * relais van je andere kern niet. Wie het wachtwoord van een kern kent en zijn bril ermee verbindt, ziet en schakelt alles van
 * dat netwerk, ook een vriend. Staat je kern in een andere dimensie dan jij, dan moet hij een Interdimensional Transmitter
 * met stroom hebben (jouw antwoord: "Ook de bril heeft hem nodig").
 *
 * <h2>Het boek bijhouden</h2>
 * Zet je een apparaat neer, dan komt het in het boek van zijn kern ({@link #placed}); hoort het nog bij geen kern, dan wacht
 * het (NetworkBooks.pend) en komt het erin zodra het aangesloten is: elke kern kijkt om de vijf seconden welke apparaten
 * er op zijn kabels hangen of op hem wachten ({@link #reconcile}). Hangt een apparaat voortaan aan een andere kern, dan verhuist
 * het (met zijn naam).
 *
 * Dat "voortaan aan een andere kern" moet ZEKER zijn (gevonden door de nalezing van het ontwerp): een stuk wereld dat nog niet
 * geladen is, een switch-poort die even dicht staat of een EMP op een kabel betekent niet dat het apparaat van netwerk
 * veranderde. Daarom zegt {@link #membership} ja, nee of "weet ik niet", en verandert er alleen iets bij een zeker nee.
 */
public final class Networks {
    private Networks() {}

    // ================================================================ Welke apparaten

    /** Een apparaat dat met een naam in een netwerkboek staat: een relais, iets wat I.M.T schakelt, of een speaker. */
    public static boolean isBookDevice(BlockState state) {
        Block block = state.getBlock();
        return block instanceof RelayBlock || block instanceof ImtSwitchable || block instanceof AlarmSpeakerBlock;
    }

    /**
     * Hangt dit apparaat aan een netwerkkabel (en hoort het dus bij de kern aan het andere eind)? Een relais alleen als het
     * een netwerk nodig heeft (een nieuw relais); een lichtschakelaar, koepel of stroomkast nooit (die horen bij een gebied).
     * Met {@code [network] required = false} hangt niets aan een kabel: dan hoort alles bij een gebied.
     */
    public static boolean cabled(Level level, BlockPos pos, BlockState state) {
        if (!LanGrid.required()) {
            return false;
        }
        if (state.getBlock() instanceof RelayBlock) {
            return ImtRedstone.needsNetwork(level, pos);
        }
        return state.getBlock() instanceof NetworkConnectable;
    }

    /** De standaardnaam voor dit soort apparaat: "Relay %s", "Gate %s", "Turret %s", ... */
    public static String defaultNameKey(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof LaserEmitterBlock) {
            return "imt.imttech.laser_gate.default_name";
        }
        if (block instanceof LaserBridgeBlock) {
            return "imt.imttech.laser_bridge.default_name";
        }
        if (block instanceof com.senne.imttech.vault.VaultDoorBlock) {
            return "imt.imttech.vault_door.default_name";
        }
        if (block instanceof TurretBlock) {
            return "imt.imttech.turret.default_name";
        }
        if (block instanceof CameraBlock) {
            return CameraBlock.DEFAULT_NAME;
        }
        if (block instanceof AlarmSpeakerBlock) {
            return AlarmSpeakerBlock.DEFAULT_NAME;
        }
        if (block instanceof LightSwitchBlock) {
            return "imt.imttech.light_switch.default_name";
        }
        if (block instanceof com.senne.imttech.redstone.RelayPistonBlock) {
            return "imt.imttech.relay_piston.default_name";
        }
        return "imt.imttech.relay.default_name";
    }

    /** De blokken van één apparaat: een laserpoort of -brug is een groep zenders die elkaar raken; de rest is één blok. */
    public static List<BlockPos> members(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof LaserEmitterBlock) {
            return LaserEmitterBlock.group(level, pos);
        }
        if (state.getBlock() instanceof LaserBridgeBlock) {
            return LaserBridgeBlock.group(level, pos);
        }
        if (state.getBlock() instanceof com.senne.imttech.vault.VaultDoorBlock) {
            return com.senne.imttech.vault.VaultDoorBlock.group(level, pos);
        }
        return List.of(pos.immutable());
    }

    // ================================================================ Bij welke kern

    /** Hoort het apparaat bij deze kern? Ja, nee, of: dat weten we nu niet zeker. */
    public enum Membership { YES, NO, UNKNOWN }

    /** Is het stuk wereld van deze plek helemaal geladen (niet nog aan het laden)? */
    public static boolean ready(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    /**
     * Hoort het apparaat op deze plek bij de kern met dit vaste nummer?
     * <ul>
     *   <li>YES: de kern die het nu bestuurt (aan het eind van zijn kabel, of in wiens gebied het staat) is deze.</li>
     *   <li>NO: alleen als dat zeker is: een ANDERE kern bestuurt het, en de zoektocht langs de kabels zag alles (geen stuk
     *       wereld dat niet geladen was), of (voor een apparaat zonder kabel) elke kern die die plek zou kunnen bereiken is
     *       geladen. Of: het blok is weg (in een stuk wereld dat geladen is).</li>
     *   <li>UNKNOWN: al de rest (het stuk wereld van het apparaat of van een kern is niet geladen, de weg naar een kern is even
     *       onderbroken, ...). Dan blijft alles zoals het was.</li>
     * </ul>
     */
    public static Membership membership(ServerLevel level, BlockPos pos, UUID system) {
        if (!ready(level, pos)) {
            return Membership.UNKNOWN;
        }
        BlockState state = level.getBlockState(pos);
        if (!isBookDevice(state) && !(state.getBlock() instanceof NetworkConnectable)) {
            return Membership.NO; // het blok is weg
        }
        boolean viaCable = cabled(level, pos, state);
        SecurityCoreBlockEntity controller = viaCable ? LanGrid.coreOf(level, pos) : SecurityCores.coreAt(level, pos);
        if (controller != null && system.equals(controller.systemId())) {
            return Membership.YES;
        }
        // De kern van dat netwerk staat nergens meer (weggehakt, of weggehaald met een commando) en een andere kern bestuurt
        // het nu: dan hoort het zeker niet meer bij die kern. Zonder andere kern weten we het niet (hij komt misschien terug).
        if (controller != null && controller.systemId() != null
                && CoreNetworkData.get(level.getServer()).findSystem(system) == null) {
            return Membership.NO;
        }
        boolean sure = viaCable ? LanGrid.searchComplete(level, pos) : allCoresNearLoaded(level, pos);
        if (controller != null && controller.systemId() != null && sure) {
            return Membership.NO;
        }
        return Membership.UNKNOWN;
    }

    /**
     * Zijn alle kernen in deze dimensie geladen die deze plek zouden kunnen bereiken (met hun zone of zonder)? Dan is het
     * antwoord van SecurityCores.coreAt zeker (die kent alleen geladen kernen).
     */
    private static boolean allCoresNearLoaded(ServerLevel level, BlockPos pos) {
        int reach = Math.round(Math.max(ImtConfig.Security.REACH_WITHOUT_ZONE, ImtConfig.Security.ZONE_RANGE));
        List<BlockPos> loaded = SecurityCores.loadedCores(level);
        for (GlobalPos core : CoreNetworkData.get(level.getServer()).cores()) {
            if (core.dimension() != level.dimension()) {
                continue;
            }
            BlockPos at = core.pos();
            if (Math.abs(at.getX() - pos.getX()) <= reach && Math.abs(at.getY() - pos.getY()) <= reach
                    && Math.abs(at.getZ() - pos.getZ()) <= reach && !loaded.contains(at)) {
                if (level.isLoaded(at) && !(level.getBlockEntity(at) instanceof SecurityCoreBlockEntity)) {
                    continue; // staat nog in het netwerk van de wereld, maar is er niet meer (bv. met /setblock): telt niet
                }
                return false;
            }
        }
        return true;
    }

    /** De kern (geladen, met een systeem) die het apparaat op deze plek nu bestuurt, of null. */
    public static @Nullable SecurityCoreBlockEntity coreOf(ServerLevel level, BlockPos pos) {
        SecurityCoreBlockEntity core = SecurityCores.controllerOf(level, pos);
        return core != null && core.systemId() != null ? core : null;
    }

    /** De regel van dit apparaat (van welk blok ervan ook) in het boek waar het in staat, of null. */
    public static @Nullable Relay entryOf(ServerLevel level, List<BlockPos> members) {
        NetworkBooks books = NetworkBooks.get(level.getServer());
        for (BlockPos member : members) {
            DeviceKey key = new DeviceKey(level.dimension(), member, -1);
            NetworkBook book = books.book(books.ownerOf(key));
            Relay relay = book == null ? null : book.entry(key);
            if (relay != null) {
                return relay;
            }
        }
        return null;
    }

    /** De naam van dit apparaat in zijn netwerk, of "" (nog in geen netwerk). */
    public static String nameOf(ServerLevel level, List<BlockPos> members) {
        Relay relay = entryOf(level, members);
        return relay == null ? "" : relay.name();
    }

    // ================================================================ In het boek zetten

    /**
     * Zet dit apparaat in het boek van de kern die het nu bestuurt, als het er nog niet in staat. Staat het in het boek van een
     * andere kern, dan verhuist het alleen als het zeker niet meer bij die kern hoort ({@link #membership} NO), met zijn naam.
     * Camera's en speakers houden hun eigen naam (die ze ook in hun blok dragen).
     *
     * @param name de naam die het krijgt (bv. uit een aambeeld), of null = een naam uit het oude telefoonboek van de kern, of
     *             anders een standaardnaam ("Relay 3")
     * @return het vaste nummer van die kern, of null (geen kern, of het boek is vol, of het hoort misschien nog bij een andere)
     */
    public static @Nullable UUID register(ServerLevel level, BlockPos pos, List<BlockPos> members, @Nullable String name) {
        SecurityCoreBlockEntity core = coreOf(level, pos);
        if (core == null || !wholeDevice(level, pos, members)) {
            return null;
        }
        UUID system = core.systemId();
        NetworkBooks books = NetworkBooks.get(level.getServer());
        for (BlockPos member : members) {
            DeviceKey key = new DeviceKey(level.dimension(), member, -1);
            UUID owner = books.ownerOf(key);
            if (owner == null) {
                continue;
            }
            if (owner.equals(system)) {
                return system;
            }
            if (membership(level, member, owner) != Membership.NO) {
                return null; // hoort misschien nog bij die andere kern: laten staan
            }
            if (!placerAllowed(level, member, core)) {
                return null; // van iemand die niets in dit netwerk mag zetten (zie placerAllowed)
            }
            // Zeker in het boek van een andere kern: het hangt voortaan hier. Het neemt zijn naam mee.
            NetworkBook other = books.book(owner);
            Relay entry = other == null ? null : other.entry(key);
            if (entry != null) {
                return moveTo(level, books, system, core, entry, other.isAutoNamed(key)) ? system : null;
            }
        }
        NetworkBook book = books.bookOf(system);
        // Hoofdstuk 165a stap 3: een apparaat uit een kamerbestand draagt de naam (en groep) die het in de bouwwereld kreeg.
        String[] carried = carried(level, members);
        String chosen = name == null || name.isBlank()
                ? (carried != null && !carried[0].isBlank() ? carried[0] : blockName(level, pos)) : name;
        // De naam die een camera of speaker zelf draagt (uit een aambeeld), alleen als die in dit netwerk nog niet bestaat, als
        // apparaat of als groep (gevonden door de nalezing: een vreemde met een camera "turrets" aan jouw kabel verborg anders
        // je groep "turrets" voor je stem). Anders krijgt hij een standaardnaam, en zijn blok ook.
        if ((name == null || name.isBlank()) && !chosen.isBlank() && book.devices().hasGroup(chosen)) {
            chosen = "";
        }
        boolean auto = false;
        if (chosen.isBlank()) {
            chosen = seededName(core, pos, book);
        }
        if (chosen.isBlank()) {
            chosen = defaultName(level.getBlockState(pos), book, core);
            auto = true;
        }
        if (!books.add(system, new Relay(chosen, "", level.dimension(), pos.immutable(), -1), auto)) {
            return null;
        }
        if (carried != null) {
            if (!carried[1].isBlank()) {
                NetworkBook fresh = books.bookOf(system);
                if (!fresh.devices().hasGroup(carried[1])) {
                    books.setTree(system, fresh.devices().withGroup(carried[1], ""));
                }
                books.setGroup(system, new DeviceKey(level.dimension(), pos.immutable(), -1), carried[1]);
            }
            // Eén keer: wie het gebouw daarna overneemt en het apparaat hernoemt, houdt zijn eigen naam.
            dropCarried(level, members);
        }
        syncBlockName(level, pos, chosen);
        return system;
    }

    // ================================================================ Namen uit een kamerbestand (hoofdstuk 165a, stap 3)

    /** Waar een apparaat uit een kamerbestand zijn naam en groep draagt (NeoForge bewaart dit stukje bij elk blok, ook in een structuur). */
    public static final String CARRIED_NAME = "imttech_net_name";
    public static final String CARRIED_GROUP = "imttech_net_group";

    /** De naam en groep ({naam, groep}) die een blok van dit apparaat draagt, of null. */
    public static @Nullable String[] carried(Level level, List<BlockPos> members) {
        for (BlockPos member : members) {
            if (level.getBlockEntity(member) instanceof net.minecraft.world.level.block.entity.BlockEntity entity
                    && (entity.getPersistentData().contains(CARRIED_NAME, net.minecraft.nbt.Tag.TAG_STRING)
                    || entity.getPersistentData().contains(CARRIED_GROUP, net.minecraft.nbt.Tag.TAG_STRING))) {
                net.minecraft.nbt.CompoundTag data = entity.getPersistentData();
                String name = data.getString(CARRIED_NAME);
                String group = data.getString(CARRIED_GROUP);
                // Ook een groep zonder eigen naam (dan krijgt het apparaat een standaardnaam, maar wel zijn groep).
                if (!name.isBlank() || !group.isBlank()) {
                    return new String[] {name, group};
                }
            }
        }
        return null;
    }

    /**
     * De bouwwereld: geef dit apparaat een naam (en een groep; null = de groep laten zoals hij is, "" = geen groep) in zijn eigen
     * blokken, zodat ze meegaan in het kamerbestand. Op een kavel zonder kern is dat de enige plek waar ze kunnen staan.
     */
    public static void carry(Level level, List<BlockPos> members, @Nullable String name, @Nullable String group) {
        for (BlockPos member : members) {
            if (level.getBlockEntity(member) instanceof net.minecraft.world.level.block.entity.BlockEntity entity) {
                net.minecraft.nbt.CompoundTag data = entity.getPersistentData();
                if (name != null) {
                    data.putString(CARRIED_NAME, name);
                }
                if (group != null) {
                    data.putString(CARRIED_GROUP, group);
                }
                entity.setChanged();
            }
        }
    }

    private static void dropCarried(ServerLevel level, List<BlockPos> members) {
        for (BlockPos member : members) {
            if (level.getBlockEntity(member) instanceof net.minecraft.world.level.block.entity.BlockEntity entity
                    && (entity.getPersistentData().contains(CARRIED_NAME) || entity.getPersistentData().contains(CARRIED_GROUP))) {
                entity.getPersistentData().remove(CARRIED_NAME);
                entity.getPersistentData().remove(CARRIED_GROUP);
                entity.setChanged();
            }
        }
    }

    /**
     * De naam en groep die dit apparaat in een netwerkboek heeft ({naam, groep}), maar alleen als iemand hem die naam gaf (geen
     * standaardnaam zoals "Gate 3"); anders null. Voor het opslaan in de bouwwereld.
     */
    public static @Nullable String[] bookName(ServerLevel level, List<BlockPos> members) {
        NetworkBooks books = NetworkBooks.get(level.getServer());
        for (BlockPos member : members) {
            DeviceKey key = new DeviceKey(level.dimension(), member, -1);
            NetworkBook book = books.book(books.ownerOf(key));
            Relay relay = book == null ? null : book.entry(key);
            if (relay != null) {
                return book.isAutoNamed(key) ? null : new String[] {relay.name(), relay.group()};
            }
        }
        return null;
    }

    /**
     * Net neergezet door een speler: in het boek van zijn kern, en de speler hoort waar het nu bij hoort. Hoort het nog bij
     * geen kern, dan wacht het (en hoort de speler dat).
     */
    public static void placed(ServerPlayer player, ServerLevel level, BlockPos pos, List<BlockPos> members) {
        // Een blok dat net neergezet is, is nieuw. Een regel die nog op precies deze plek stond, hoort bij een blok dat er niet
        // meer is (weggehaald zonder dat iets het merkte, bv. met een commando): die erft het nieuwe blok niet.
        NetworkBooks books = NetworkBooks.get(level.getServer());
        if (books.ownerAt(level.dimension(), pos) != null) {
            books.removeAt(level.dimension(), pos);
        }
        if (entryOf(level, members) != null) {
            return; // een zender erbij aan een poort die er al in stond
        }
        BlockState state = level.getBlockState(pos);
        // Alleen wie namen in dat netwerk mag schrijven, zet er iets in (gevonden door de nalezing: anders vulde een vreemde het
        // boek van een kern zonder zone, 256 plaatsen, met goedkope apparaten in zijn gebied). Het apparaat hoort dan bij
        // geen netwerk.
        SecurityCoreBlockEntity controller = coreOf(level, pos);
        if (controller != null && !mayName(player, controller)) {
            tell(player, Component.translatable("imt.imttech.msg.device_not_your_network", state.getBlock().getName(),
                    controller.hostname()), ImtMessagePayload.Level.WARNING);
            return;
        }
        UUID system = register(level, pos, members, null);
        if (system == null) {
            SecurityCoreBlockEntity core = coreOf(level, pos);
            Component what = state.getBlock().getName();
            if (core == null || !wholeDevice(level, pos, members)) {
                NetworkBooks.get(level.getServer()).pend(new DeviceKey(level.dimension(), pos, -1), player.getUUID());
            }
            if (core != null && !wholeDevice(level, pos, members)) {
                tell(player, Component.translatable("imt.imttech.msg.device_waits", what, core.hostname()),
                        ImtMessagePayload.Level.WARNING);
                return;
            }
            tell(player, core != null
                    ? Component.translatable("imt.imttech.msg.network_full", core.hostname(), NetworkBooks.maxDevices())
                    : Component.translatable(cabled(level, pos, state) || LanGrid.required() && state.getBlock() instanceof RelayBlock
                            ? "imt.imttech.msg.device_no_network" : "imt.imttech.msg.device_no_core", what),
                    ImtMessagePayload.Level.WARNING);
            return;
        }
        SecurityCoreBlockEntity core = coreOf(level, pos);
        tell(player, Component.translatable("imt.imttech.msg.device_on_network", nameOf(level, members),
                core == null ? "?" : core.hostname()), ImtMessagePayload.Level.INFO);
        com.senne.imttech.imt.ImtAdvancements.award(player, com.senne.imttech.imt.ImtAdvancements.RELAY);
    }

    /**
     * De zes kanten van een stroomkast in het boek van zijn kern (de knop LINK in het scherm van de kast), elk met een eigen
     * naam ("Cabinet 1 north") in de groep "Cabinet 1". Geeft false als de kast geen kern heeft of het boek vol is.
     */
    public static boolean registerChannels(ServerLevel level, BlockPos pos, List<String> names, String group) {
        SecurityCoreBlockEntity core = coreOf(level, pos);
        if (core == null) {
            return false;
        }
        NetworkBooks books = NetworkBooks.get(level.getServer());
        UUID system = core.systemId();
        NetworkBook book = books.bookOf(system);
        // Eerst kijken welke kanten er nog niet in staan: zijn ze er allemaal al, dan verandert er niets (gevonden door de
        // nalezing: elke klik op LINK maakte anders een nieuwe lege groep "Cabinet 2", "Cabinet 3"...). Past er niets meer in
        // het boek, dan ook geen groep.
        List<Integer> free = new ArrayList<>();
        for (int side = 0; side < names.size() && side < 6; side++) {
            if (books.ownerOf(new DeviceKey(level.dimension(), pos, side)) == null) {
                free.add(side);
            }
        }
        if (free.isEmpty()) {
            return true;
        }
        if (book.devices().relays().size() + free.size() > NetworkBooks.maxDevices()) {
            return false;
        }
        if (!group.isEmpty() && !book.devices().hasGroup(group)
                && book.devices().groups().size() < Math.round(ImtConfig.Relays.MAX_GROUPS)) {
            books.setTree(system, book.devices().withGroup(group, ""));
        }
        String own = books.bookOf(system).devices().hasGroup(group) ? group : "";
        boolean all = true;
        for (int side : free) {
            all &= books.add(system, new Relay(names.get(side), own, level.dimension(), pos.immutable(), side), false);
        }
        return all;
    }

    /** De groep waarin de kanten van deze stroomkast in een netwerk staan ("" als ze er nog niet in staan). */
    public static String cabinetGroup(ServerLevel level, BlockPos pos) {
        NetworkBooks books = NetworkBooks.get(level.getServer());
        for (int side = 0; side < 6; side++) {
            DeviceKey key = new DeviceKey(level.dimension(), pos, side);
            NetworkBook book = books.book(books.ownerOf(key));
            Relay entry = book == null ? null : book.entry(key);
            if (entry != null) {
                return entry.hasGroup() ? entry.group() : entry.name();
            }
        }
        return "";
    }

    /** Een groep voor de volgende stroomkast in dit netwerk: "Cabinet 1", "Cabinet 2"... */
    public static String nextCabinetGroup(ServerLevel level, BlockPos pos) {
        SecurityCoreBlockEntity core = coreOf(level, pos);
        NetworkBook book = core == null ? null : NetworkBooks.get(level.getServer()).book(core.systemId());
        String base = Component.translatable("screen.imttech.cabinet.group").getString();
        int number = 1;
        while (book != null && book.devices().hasGroup(base + " " + number)) {
            number++;
        }
        return base + " " + number;
    }

    /**
     * De volgende vrije standaardnaam van deze soort in dit boek: "Relay 1", "Relay 2", ... Nooit een naam die al in het boek
     * staat, of in het oude telefoonboek van de kern (gevonden door de nalezing: "Turret 2" van vroeger kan een ander torentje
     * zijn dan het nieuwe "Turret 2", en dan schakelde een diagram het verkeerde).
     */
    static String defaultName(BlockState state, NetworkBook book, @Nullable SecurityCoreBlockEntity core) {
        String key = defaultNameKey(state);
        for (int number = 1; ; number++) {
            String name = Component.translatable(key, number).getString();
            boolean used = book.devices().relays().stream().anyMatch(relay -> relay.name().equalsIgnoreCase(name))
                    || book.devices().hasGroup(name)
                    || core != null && !core.logic().legacyDevices(name).isEmpty();
            if (!used) {
                return name;
            }
        }
    }

    /**
     * Een naam uit het oude telefoonboek van de kern (van vóór hoofdstuk 158, met de namen die zijn eigenaar gaf), als die
     * zeker bij dit apparaat hoort: precies één oude naam wijst alleen naar dit apparaat. Een groep met maar één apparaat erin
     * geeft twee zulke namen: dan weten we het niet, en wacht het op de oude lijst van de eigenaar (NetworkMigration).
     */
    private static String seededName(SecurityCoreBlockEntity core, BlockPos pos, NetworkBook book) {
        String found = "";
        for (String name : core.logic().legacyDeviceNames()) {
            var targets = core.logic().legacyDevices(name);
            if (targets.size() == 1 && targets.getFirst().pos().equals(pos) && targets.getFirst().channel() < 0) {
                if (!found.isEmpty()) {
                    return "";
                }
                found = name;
            }
        }
        String seeded = found;
        if (seeded.isEmpty() || book.devices().relays().stream().anyMatch(relay -> relay.name().equalsIgnoreCase(seeded))) {
            return "";
        }
        return seeded;
    }

    /**
     * Zagen we het hele apparaat? Een laserpoort of -brug kan over de rand van een stuk wereld lopen: is een stuk wereld naast
     * een van zijn zenders niet helemaal geladen, dan kennen we misschien niet al zijn zenders, ook niet de zender waaronder hij
     * al in een boek staat. Dan doen we nog niets met hem (gevonden door de nalezing: één poort kreeg anders twee regels).
     */
    static boolean wholeDevice(ServerLevel level, BlockPos pos, List<BlockPos> members) {
        Block block = level.getBlockState(pos).getBlock();
        if (!(block instanceof LaserEmitterBlock) && !(block instanceof LaserBridgeBlock)) {
            return true;
        }
        for (BlockPos member : members) {
            for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.values()) {
                if (!ready(level, member.relative(direction))) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Mag wie dit apparaat neerzette, het in het netwerk van deze kern hebben? Een apparaat zonder eigenaar (uit een gebouw, of
     * van vroeger) wel, en een apparaat dat niet onthoudt wie het neerzette ook. Anders: de eigenaar van de kern en wie hij
     * vertrouwt, en (als hij online is) wie zijn bril met dit netwerk verbond of in zijn team zit (zie mayName). Gevonden door
     * de nalezing: anders kwam het apparaat van een vreemde dat aan jouw kabel hing, alsnog in jouw netwerk.
     */
    static boolean placerAllowed(ServerLevel level, BlockPos pos, SecurityCoreBlockEntity core) {
        UUID placer = null;
        var entity = level.getBlockEntity(pos);
        if (entity instanceof com.senne.imttech.security.BaseTrust.Placed placed) {
            placer = placed.owner();
        } else if (entity instanceof com.senne.imttech.turret.TurretBlockEntity turret) {
            placer = turret.ownerId();
        } else if (entity instanceof com.senne.imttech.shield.DomeGeneratorBlockEntity dome) {
            placer = dome.ownerId();
        } else if (level.getBlockState(pos).getBlock() instanceof RelayBlock) {
            placer = ImtRedstone.relayOwner(level, pos);
        }
        return placer == null || allowed(level, placer, core);
    }

    /** Mag deze speler (ook als hij offline is) apparaten in het netwerk van deze kern hebben? Zie placerAllowed. */
    static boolean allowed(ServerLevel level, UUID player, SecurityCoreBlockEntity core) {
        if (player.equals(core.ownerId()) || core.isTrusted(player)) {
            return true;
        }
        ServerPlayer online = level.getServer().getPlayerList().getPlayer(player);
        return online != null && mayName(online, core);
    }

    /**
     * Verhuist een regel naar het boek van een andere kern (het apparaat hangt daar voortaan aan). Met zijn naam en groep; had
     * het alleen een standaardnaam ("Relay 1"), dan krijgt het daar een vrije standaardnaam (gevonden door de nalezing: anders
     * stonden er twee "Relay 1" in dat netwerk, en schakelde een diagram van die kern ook het verhuisde relais).
     */
    static boolean moveTo(ServerLevel level, NetworkBooks books, UUID target, @Nullable SecurityCoreBlockEntity targetCore,
                          Relay entry, boolean auto) {
        Relay moved = entry;
        ServerLevel there = level.getServer().getLevel(entry.dimension());
        // Een standaardnaam krijgt een vrije standaardnaam; een naam die in het nieuwe netwerk een groep is, ook (anders verborg
        // hij die groep voor je stem; nalezing).
        boolean fresh = auto || books.bookOf(target).devices().hasGroup(entry.name());
        if (fresh && entry.channel() < 0 && there != null && there.isLoaded(entry.pos())) {
            moved = entry.withName(defaultName(there.getBlockState(entry.pos()), books.bookOf(target), targetCore));
            auto = true;
        }
        if (!books.add(target, moved, auto)) {
            return false;
        }
        if (moved != entry && there != null) {
            syncBlockName(there, entry.pos(), moved.name());
        }
        return true;
    }

    /** De naam die een camera of speaker zelf draagt ("" voor de rest, of als hij er nog geen heeft). */
    private static String blockName(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof CameraBlockEntity camera) {
            return camera.name();
        }
        if (level.getBlockEntity(pos) instanceof AlarmSpeakerBlockEntity speaker) {
            return speaker.name();
        }
        return "";
    }

    /** Camera's en speakers dragen hun naam ook zelf (in hun blok, voor de desktop en playsound): gelijk houden met het boek. */
    public static void syncBlockName(ServerLevel level, BlockPos pos, String name) {
        if (!level.isLoaded(pos)) {
            return;
        }
        if (level.getBlockEntity(pos) instanceof CameraBlockEntity camera && !camera.name().equals(name)) {
            camera.setName(name);
        } else if (level.getBlockEntity(pos) instanceof AlarmSpeakerBlockEntity speaker && !speaker.name().equals(name)) {
            speaker.setName(name);
        }
    }

    // ================================================================ Hernoemen en weghalen

    /**
     * Mag deze speler namen schrijven in het netwerk van deze kern? De eigenaar, wie hij vertrouwt (en zijn team), en wie
     * zijn bril met dit netwerk verbond (het wachtwoord kent). Gevonden door de nalezing: anders kon een vreemde met een relais
     * aan jouw kabel een naam in jouw boek zetten waar jouw diagrammen op reageren.
     */
    public static boolean mayName(ServerPlayer player, SecurityCoreBlockEntity core) {
        if (com.senne.imttech.crystal.SoulLink.is(player, core.ownerId()) || SecurityCores.isFriend(player.serverLevel(), core, player)) {
            return true;
        }
        GlassesNet net = glassesNetwork(player);
        return net.connected() && net.system() != null && net.system().equals(core.systemId());
    }

    /**
     * Geeft dit apparaat een andere naam in zijn netwerk (en, bij een camera of speaker, ook in zijn blok). Staat het nog in
     * geen boek, dan komt het erin met die naam (als het een kern heeft). Geeft false als dat niet lukt.
     */
    public static boolean rename(ServerLevel level, List<BlockPos> members, BlockPos pos, String name) {
        String clean = ImtRedstone.clean(name, com.senne.imttech.redstone.DeviceNames.MAX_NAME, "");
        if (clean.isEmpty()) {
            return false;
        }
        Relay relay = entryOf(level, members);
        if (relay == null) {
            if (register(level, pos, members, clean) == null) {
                return false;
            }
            syncBlockName(level, pos, clean);
            return true;
        }
        NetworkBooks books = NetworkBooks.get(level.getServer());
        DeviceKey key = DeviceKey.of(relay);
        UUID owner = books.ownerOf(key);
        // De naam gaat alleen in het boek van de kern die het apparaat nu bestuurt: wie hernoemt, mocht dat volgens die kern
        // (gevonden door de nalezing: anders schreef je een naam in het boek van een andere kern, waar het nog in stond). Staat
        // het nog in het boek van een andere kern, dan verhuist het eerst, maar alleen als het daar zeker niet meer bij hoort.
        SecurityCoreBlockEntity controller = coreOf(level, pos);
        if (owner == null || controller == null) {
            return false;
        }
        if (!owner.equals(controller.systemId())) {
            if (!controller.systemId().equals(register(level, pos, members, null))) {
                return false;
            }
            relay = entryOf(level, members);
            key = relay == null ? key : DeviceKey.of(relay);
            owner = books.ownerOf(key);
            if (relay == null || !controller.systemId().equals(owner)) {
                return false;
            }
        }
        if (!books.rename(owner, key, clean)) {
            return false;
        }
        syncBlockName(level, relay.pos(), clean);
        return true;
    }

    /** Het blok op deze plek is weg (gesloopt, opgeblazen): uit zijn boek, met al zijn kanalen en zijn forward. */
    public static void forget(ServerLevel level, BlockPos pos) {
        NetworkBooks.get(level.getServer()).removeAt(level.dimension(), pos);
    }

    /**
     * Het blok op {@code pos} is weg, maar hoort bij een groter geheel (een laserpoort van meer zenders): zijn regel schuift
     * naar een blok van dezelfde soort ernaast; was het het laatste, dan verdwijnt de regel.
     */
    public static void removedPart(ServerLevel level, BlockPos pos, Block block) {
        for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.values()) {
            BlockPos next = pos.relative(direction);
            if (level.getBlockState(next).is(block)) {
                NetworkBooks.get(level.getServer()).move(level.dimension(), pos, next);
                return;
            }
        }
        forget(level, pos);
    }

    // ================================================================ Het boek van een kern bijhouden

    /**
     * Om de vijf seconden, voor elke geladen kern (zie SecurityCoreBlockEntity):
     * <ol>
     *   <li>de apparaten die op zijn kabels hangen en nog in geen boek staan (of zeker niet meer bij hun oude kern horen),
     *       komen in zijn boek;</li>
     *   <li>apparaten in deze dimensie die op een kern wachten (neergezet zonder kern), komen erin als ze nu bij hem
     *       horen;</li>
     *   <li>apparaten in zijn boek die er niet meer staan, gaan eruit; die zeker bij een andere kern horen, verhuizen daarheen
     *       (met hun naam).</li>
     * </ol>
     * Alleen in stukken wereld die helemaal geladen zijn: wat we niet kunnen zien, laten we met rust.
     */
    public static void reconcile(ServerLevel level, SecurityCoreBlockEntity core) {
        UUID system = core.systemId();
        if (system == null || !core.hasSystem()) {
            return;
        }
        NetworkBooks books = NetworkBooks.get(level.getServer());
        if (LanGrid.required()) {
            Set<BlockPos> seen = new HashSet<>();
            for (BlockPos pos : LanGrid.devicesOf(level, core.getBlockPos())) {
                if (seen.contains(pos) || !ready(level, pos)) {
                    continue;
                }
                BlockState state = level.getBlockState(pos);
                if (!isBookDevice(state) || !cabled(level, pos, state)) {
                    continue;
                }
                List<BlockPos> members = members(level, pos);
                seen.addAll(members);
                if (!wholeDevice(level, pos, members)) {
                    continue; // een poort over de rand van een stuk wereld dat niet geladen is: later, als we hem helemaal zien
                }
                if (!placerAllowed(level, pos, core)) {
                    continue; // van iemand die niets in dit netwerk mag zetten, al hangt het aan zijn kabel
                }
                boolean here = false;
                for (BlockPos member : members) {
                    here |= system.equals(books.ownerOf(new DeviceKey(level.dimension(), member, -1)));
                }
                if (!here && membership(level, pos, system) == Membership.YES) {
                    register(level, pos, members, null);
                }
            }
        }
        for (DeviceKey key : books.pendingIn(level.dimension())) {
            if (!ready(level, key.pos())) {
                continue;
            }
            BlockState state = level.getBlockState(key.pos());
            List<BlockPos> waiting = isBookDevice(state) ? members(level, key.pos()) : List.of();
            // Weg, of al in een boek: ook als een andere zender van dezelfde poort erin staat (gevonden door de nalezing: de
            // andere zenders van een poort die je bouwde voor er een kabel was, wachtten anders voor altijd).
            if (!isBookDevice(state) || books.ownerAt(key.dimension(), key.pos()) != null || entryOf(level, waiting) != null) {
                books.unpend(key);
                continue;
            }
            UUID by = books.pendingPlacer(key);
            if (membership(level, key.pos(), system) == Membership.YES && placerAllowed(level, key.pos(), core)
                    && (by == null || allowed(level, by, core))) {
                register(level, key.pos(), waiting, null);
            }
        }
        NetworkBook book = books.book(system);
        if (book == null) {
            return;
        }
        for (Relay relay : List.copyOf(book.devices().relays())) {
            DeviceKey key = DeviceKey.of(relay);
            if (relay.dimension() != level.dimension()) {
                books.remove(key); // een kern hoort nooit bij een apparaat in een andere dimensie (een kern die verhuisde)
                continue;
            }
            if (!ready(level, relay.pos())) {
                continue;
            }
            BlockState state = level.getBlockState(relay.pos());
            boolean channelGone = relay.channel() >= 0 && !(state.getBlock() instanceof PowerCabinetBlock);
            if (!isBookDevice(state) || channelGone) {
                books.remove(key);
                continue;
            }
            if (membership(level, relay.pos(), system) == Membership.NO) {
                SecurityCoreBlockEntity controller = coreOf(level, relay.pos());
                if (controller != null && controller.systemId() != null) {
                    if (placerAllowed(level, relay.pos(), controller)) {
                        moveTo(level, books, controller.systemId(), controller, relay, book.isAutoNamed(key));
                    } else {
                        books.remove(key); // het hoort zeker niet meer hier, en de nieuwe kern neemt het niet (placerAllowed)
                    }
                }
            }
        }
    }

    // ================================================================ Wat we van een kern weten

    /**
     * Wat we van een kern weten zonder zijn stuk wereld te laden: als hij geladen is uit de kern zelf, anders uit wat zijn
     * datacenter laatst meldde (Datacenters). Null als er op die plek geen kern met een systeem is.
     */
    public record CoreInfo(GlobalPos pos, UUID system, String ip, String host, @Nullable UUID owner, String stamp) {}

    public static @Nullable CoreInfo info(MinecraftServer server, @Nullable GlobalPos pos) {
        if (pos == null) {
            return null;
        }
        CoreNetworkData network = CoreNetworkData.get(server);
        UUID system = network.systemAt(pos);
        String ip = network.ipOf(pos);
        if (system == null || ip == null) {
            return null;
        }
        ServerLevel level = server.getLevel(pos.dimension());
        if (level != null && level.isLoaded(pos.pos()) && level.getBlockEntity(pos.pos()) instanceof SecurityCoreBlockEntity core) {
            return new CoreInfo(pos, system, ip, core.hostname(), core.ownerId(), core.passwordStamp());
        }
        Datacenters.Summary summary = Datacenters.get(server).summary(pos);
        return summary == null ? new CoreInfo(pos, system, ip, "", null, "")
                : new CoreInfo(pos, system, ip, summary.host(), summary.owner(), summary.passwordStamp());
    }

    /** De naam van de kern met dit vaste nummer ("?" als we hem niet kennen). */
    public static String hostOf(MinecraftServer server, UUID system) {
        CoreInfo info = info(server, CoreNetworkData.get(server).findSystem(system));
        return info == null || info.host().isEmpty() ? "?" : info.host();
    }

    // ================================================================ Forwards: gelden ze nog?

    /** Hoe het met een forward staat (voor de app Forward en om te weten of hij werkt). */
    public enum ForwardState {
        /** Hij werkt. */
        LIVE,
        /** De kern van het apparaat staat er niet meer (weggehakt). */
        NO_SOURCE,
        /** Het apparaat hoort niet meer bij die kern (een andere kabel, weg). */
        LEFT_NETWORK,
        /** Op dat IP antwoordt geen kern (meer): een ander IP? */
        NO_SYSTEM,
        /** Een forward naar zichzelf. */
        SELF,
        /**
         * De kern op dat IP nam de forward (nog) niet aan. Hoofdstuk 163: daar moet het wachtwoord van de forward getypt
         * worden (Forward > Incoming > Accept...); dat is zo bij een nieuwe forward, en opnieuw als die kern een ander
         * wachtwoord of een andere eigenaar kreeg. Een forward van vóór hoofdstuk 163 moet dan opnieuw ingesteld worden.
         */
        PASSWORD,
        /** Een andere dimensie, en een van beide kernen heeft geen Interdimensional Transmitter met stroom. */
        NO_TRANSMITTER,
        /** Hoofdstuk 162: de kern van het apparaat heeft geen stroom: hij staat uit en forwardt niets. */
        NO_POWER
    }

    /**
     * Werkt de forward van dit apparaat (van de kern met nummer {@code source}) nu? En zo niet, waarom niet. Kijkt alles na:
     * bestaat de kern van het apparaat nog, hoort het apparaat er nog bij (alleen een zeker nee telt), nam de kern op het IP
     * de forward aan en heeft hij nog het wachtwoord van toen, en (tussen dimensies) hebben beide kernen een transmitter met
     * stroom.
     */
    public static ForwardState forwardState(MinecraftServer server, UUID source, DeviceKey key, NetworkBook.Forward forward) {
        CoreNetworkData network = CoreNetworkData.get(server);
        GlobalPos from = network.findSystem(source);
        if (from == null) {
            return ForwardState.NO_SOURCE;
        }
        // Hoofdstuk 162 (jouw melding: "zonder stroom mag de seccore niet opengaan of iets kunnen doen"): een kern zonder stroom
        // staat uit, ook voor de kernen waar hij apparaten naartoe forwardt: daar schakel je ze niet, hoor je zijn lezers niet
        // en zie je zijn camera's niet. Een stuk wereld dat niet geladen is, laden we hiervoor niet (dan blijft het zoals het was).
        ServerLevel origin = server.getLevel(from.dimension());
        if (origin != null && origin.isLoaded(from.pos())
                && origin.getBlockEntity(from.pos()) instanceof SecurityCoreBlockEntity sourceCore && !sourceCore.isOnline()) {
            return ForwardState.NO_POWER;
        }
        NetworkBooks books = NetworkBooks.get(server);
        UUID owner = books.ownerOf(key);
        if (owner != null && !owner.equals(source)) {
            return ForwardState.LEFT_NETWORK;
        }
        ServerLevel level = server.getLevel(key.dimension());
        if (level == null || membership(level, key.pos(), source) == Membership.NO) {
            return ForwardState.LEFT_NETWORK;
        }
        GlobalPos to = network.find(forward.ip());
        if (to == null) {
            return ForwardState.NO_SYSTEM;
        }
        if (to.equals(from)) {
            return ForwardState.SELF;
        }
        CoreInfo target = info(server, to);
        if (target != null && forward.target() != null && !forward.target().equals(target.system())) {
            return ForwardState.NO_SYSTEM; // een andere kern heeft nu dat IP (de vorige werd weggehakt of kreeg een ander IP)
        }
        if (target == null || target.owner() == null || forward.stamp().isEmpty() || !forward.stamp().equals(target.stamp())) {
            return ForwardState.PASSWORD;
        }
        if (!from.dimension().equals(to.dimension())
                && !(network.hasTransmitter(server, from) && network.hasTransmitter(server, to))) {
            return ForwardState.NO_TRANSMITTER;
        }
        return ForwardState.LIVE;
    }

    /** De kern (waar hij staat) waar dit apparaat nu naartoe geforward wordt met een forward die werkt, of null. */
    public static @Nullable GlobalPos forwardTarget(MinecraftServer server, DeviceKey key) {
        NetworkBooks books = NetworkBooks.get(server);
        UUID source = books.forwarderOf(key);
        NetworkBook.Forward forward = books.forwardOf(key);
        if (source == null || forward == null || forwardState(server, source, key, forward) != ForwardState.LIVE) {
            return null;
        }
        return CoreNetworkData.get(server).find(forward.ip());
    }

    // ================================================================ De volledige lijst van een netwerk

    /**
     * De apparaten van het netwerk van deze kern: zijn eigen (uit zijn boek), en daarachter de apparaten die andere kernen
     * hierheen forwarden met een forward die werkt (met de bijnaam die ze hier kregen of anders de naam die ze daar hebben,
     * de groep die ze hier kregen, en de naam van hun kern in {@link Relay#via()}). Ingangen (keycardlezers, panelen, knoppen,
     * hendels) staan hier niet in: die zijn niet om te schakelen (zie LogicDevices).
     */
    public static ImtRelays effective(MinecraftServer server, UUID system, String ip) {
        NetworkBooks books = NetworkBooks.get(server);
        NetworkBook book = books.book(system);
        ImtRelays own = book == null ? ImtRelays.EMPTY : book.devices();
        List<Relay> list = new ArrayList<>(own.relays());
        for (NetworkBooks.Incoming incoming : books.incoming(ip)) {
            if (incoming.source().equals(system)
                    || forwardState(server, incoming.source(), incoming.key(), incoming.forward()) != ForwardState.LIVE) {
                continue;
            }
            NetworkBook from = books.book(incoming.source());
            Relay entry = from == null ? null : from.entry(incoming.key());
            if (entry == null) {
                continue; // een ingang (lezer, paneel, knop, hendel): geen apparaat om te schakelen
            }
            String alias = book == null ? "" : book.foreignName(incoming.key());
            String group = book == null ? "" : book.foreignGroup(incoming.key());
            list.add(new Relay(alias.isEmpty() ? entry.name() : alias, group, entry.dimension(), entry.pos(), entry.channel(),
                    hostOf(server, incoming.source())));
        }
        return new ImtRelays(list, own.groupParents());
    }

    // ================================================================ Het netwerk van je bril

    /** Het netwerk van de bril van een speler: hoe het ervoor staat, en (als hij verbonden is) welke kern. */
    public record GlassesNet(int state, @Nullable GlobalPos core, @Nullable UUID system, String host, String ip) {
        public boolean connected() {
            return state == NetworkView.CONNECTED && core != null && system != null;
        }
    }

    /**
     * Met welk netwerk is de bril van deze speler verbonden (G-menu, Systems, Datacenter)? Zonder verbinding is er geen
     * netwerk, ook in creative en als de config zegt dat de bril geen datacenter nodig heeft. Met een ander wachtwoord op de
     * kern (of een ander IP) ook niet. Staat de kern in een andere dimensie, dan moet hij een Interdimensional Transmitter met
     * stroom hebben. Laadt nooit een stuk wereld.
     */
    public static GlassesNet glassesNetwork(ServerPlayer player) {
        ItemStack glasses = ImtData.getWornGlasses(player);
        if (glasses.isEmpty() || !ImtData.isAuthorized(glasses, player)) {
            return new GlassesNet(NetworkView.NO_GLASSES, null, null, "", "");
        }
        ImtUplink uplink = ImtData.getUplink(glasses);
        if (uplink == null) {
            return new GlassesNet(NetworkView.NOT_CONNECTED, null, null, "", "");
        }
        MinecraftServer server = player.server;
        CoreNetworkData network = CoreNetworkData.get(server);
        GlobalPos pos = network.find(uplink.ip());
        CoreInfo info = info(server, pos);
        if (info == null || info.owner() == null) {
            return new GlassesNet(NetworkView.NO_SYSTEM, null, null, uplink.host(), uplink.ip());
        }
        String host = info.host().isEmpty() ? uplink.host() : info.host();
        if (uplink.stamp().isEmpty() || !uplink.stamp().equals(info.stamp())) {
            return new GlassesNet(NetworkView.PASSWORD_CHANGED, null, null, host, uplink.ip());
        }
        if (!pos.dimension().equals(player.level().dimension()) && !network.hasTransmitter(server, pos)) {
            return new GlassesNet(NetworkView.NO_TRANSMITTER, null, null, host, uplink.ip());
        }
        return new GlassesNet(NetworkView.CONNECTED, pos, info.system(), host, uplink.ip());
    }

    /** Wat de bril van deze speler nu van zijn netwerk moet zien. */
    public static NetworkView viewFor(ServerPlayer player) {
        GlassesNet net = glassesNetwork(player);
        if (!net.connected()) {
            return new NetworkView(net.state(), net.host(), net.ip(), ImtRelays.EMPTY);
        }
        ImtRelays list = effective(player.server, net.system(), net.ip());
        if (list.relays().size() > NetworkView.MAX_ENTRIES) {
            list = new ImtRelays(list.relays().subList(0, NetworkView.MAX_ENTRIES), list.groupParents());
        }
        return new NetworkView(net.state(), net.host(), net.ip(), list);
    }

    /**
     * Om de seconde, voor elke speler (zie ImtServer): wat zijn bril van zijn netwerk ziet, opnieuw. Alleen als er iets
     * veranderde gaat het naar zijn spel. (We vergelijken met wat de speler zelf al heeft: na doodgaan of na het End is dat
     * leeg, en dan krijgt hij het meteen opnieuw.)
     */
    public static void tickPlayer(ServerPlayer player) {
        NetworkView fresh = viewFor(player);
        if (!fresh.equals(player.getData(ModAttachments.NETWORK_VIEW))) {
            player.setData(ModAttachments.NETWORK_VIEW, fresh);
        }
    }

    /** De regel in wat de bril van deze speler ziet die bij dit apparaat hoort (via = van welke kern, "" = eigen), of null. */
    public static @Nullable Relay inView(ServerPlayer player, DeviceKey key, String via) {
        for (Relay relay : player.getData(ModAttachments.NETWORK_VIEW).list().relays()) {
            if (key.matches(relay) && relay.via().equals(via)) {
                return relay;
            }
        }
        return null;
    }

    // ================================================================ Hulpjes

    /** Iets zeggen tegen de speler: met bril via I.M.T, zonder bril even boven de hotbar. */
    static void tell(ServerPlayer player, Component message, ImtMessagePayload.Level level) {
        ItemStack glasses = ImtData.getWornGlasses(player);
        if (!glasses.isEmpty() && ImtData.isAuthorized(glasses, player)) {
            ImtServer.send(player, message, level);
        } else {
            player.displayClientMessage(message, true);
        }
    }

    /** Kleine letters zonder spaties aan de rand: zo vergelijken we namen. */
    static String key(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }
}
