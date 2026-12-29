package com.senne.imttech.logic;

import com.senne.imttech.redstone.ImtRedstone;
import com.senne.imttech.redstone.ImtRelays;
import com.senne.imttech.redstone.Relay;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.SecurityDevices;
import com.senne.imttech.security.net.DeviceKey;
import com.senne.imttech.security.net.NetworkBook;
import com.senne.imttech.security.net.NetworkBooks;
import com.senne.imttech.security.net.Networks;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * De apparaten die een diagram bij naam kan noemen.
 *
 * <b>Uitgangen</b> (wat een diagram schakelt: {@code on("Vault door")}): sinds hoofdstuk 158 de apparaten van het netwerk van
 * de kern, met de namen en groepen uit zijn netwerkboek (NetworkBook; jouw antwoord van 21 november: de namen staan op de
 * kern). Ook de groepen: {@code on("base")} zet alles in "base" aan, ook wat in groepen eronder zit ("security room"). Daarbij
 * de apparaten die andere kernen hierheen forwarden (de app Forward), onder de naam die ze hier hebben; maar een eigen
 * apparaat of groep met dezelfde naam gaat voor (gevonden door de nalezing: anders schakelde je eigen {@code on("Relay 1")}
 * ook het "Relay 1" van een andere kern). Tot de oude lijst van de eigenaar verhuisd is, vinden je diagrammen de apparaten
 * ook nog onder hun oude naam (het oude telefoonboek, zie LogicStore.legacyDevices). Niemand hoeft online te zijn.
 *
 * <b>Ingangen</b> (wat een diagram start: {@code when keycard("Lab door"):}): de keycardlezers, codepanelen, netwerkknoppen,
 * -hendels en Auth Consoles van de kern, met de naam die in het blok zelf staat; en die van andere kernen die ze hierheen
 * forwarden.
 *
 * Hoofdstuk 86: hoeveel van die apparaten je diagrammen echt gebruiken ({@link #used}) bepaalt hoeveel CPU's de server
 * nodig heeft: 10 per CPU, daarboven per apparaat 10% trager (zie LogicStats.slower).
 */
public final class LogicDevices {
    private LogicDevices() {}

    /**
     * Bouwt het telefoonboek van deze kern opnieuw op (om de vijf seconden, zie LogicRunner, en na iets wat de namen
     * verandert): de eigen apparaten en groepen uit het netwerkboek, de apparaten die andere kernen hierheen forwarden met een
     * forward die werkt, en de oude namen (alleen voor apparaten die in het netwerkboek nog geen eigen naam van de eigenaar
     * hebben, en die zeker nog bij deze kern horen).
     */
    public static void refresh(ServerLevel level, SecurityCoreBlockEntity core) {
        UUID system = core.systemId();
        if (system == null) {
            return;
        }
        MinecraftServer server = level.getServer();
        NetworkBooks books = NetworkBooks.get(server);
        NetworkBook book = books.book(system);
        Map<String, List<LogicStore.Target>> fresh = new LinkedHashMap<>();
        if (book != null) {
            ImtRelays own = book.devices();
            for (Relay relay : own.relays()) {
                if (relay.dimension() == level.dimension()) {
                    add(fresh, relay.name(), new LogicStore.Target(relay.pos().immutable(), relay.channel()));
                }
            }
            for (String group : own.groups()) {
                for (Relay relay : own.inGroup(group)) {
                    if (relay.dimension() == level.dimension()) {
                        add(fresh, group, new LogicStore.Target(relay.pos().immutable(), relay.channel()));
                    }
                }
            }
        }
        Set<String> ownNames = new HashSet<>();
        fresh.keySet().forEach(name -> ownNames.add(name.toLowerCase(Locale.ROOT)));
        // Wat andere kernen hierheen forwarden (alleen apparaten om te schakelen; ingangen staan in inputs).
        for (NetworkBooks.Incoming incoming : books.incoming(core.ip())) {
            if (incoming.source().equals(system) || Networks.forwardState(server, incoming.source(), incoming.key(),
                    incoming.forward()) != Networks.ForwardState.LIVE) {
                continue;
            }
            NetworkBook from = books.book(incoming.source());
            Relay entry = from == null ? null : from.entry(incoming.key());
            if (entry == null) {
                continue;
            }
            LogicStore.Target target = new LogicStore.Target(entry.dimension(), entry.pos().immutable(), entry.channel());
            String alias = book == null ? "" : book.foreignName(incoming.key());
            String name = alias.isEmpty() ? entry.name() : alias;
            if (!ownNames.contains(name.toLowerCase(Locale.ROOT))) {
                add(fresh, name, target);
            }
            String group = book == null ? "" : book.foreignGroup(incoming.key());
            if (!group.isEmpty()) {
                for (String step : book.devices().pathOf(group)) {
                    add(fresh, step, target);
                }
            }
        }
        // De oude namen, per apparaat: alleen waar het netwerkboek nog geen eigen naam van de eigenaar heeft.
        for (String name : core.logic().legacyDeviceNames()) {
            for (LogicStore.Target target : core.logic().legacyDevices(name)) {
                DeviceKey key = new DeviceKey(level.dimension(), target.pos(), target.channel());
                boolean named = book != null && book.indexOf(key) >= 0 && !book.isAutoNamed(key) && !book.isBorrowed(key);
                if (!named && Networks.membership(level, target.pos(), system) != Networks.Membership.NO) {
                    add(fresh, name, target);
                }
            }
        }
        // De bouwwereld (/bw core): ook wat in de andere kamers van het gebouw staat.
        for (var other : com.senne.imttech.bouwwereld.GebouwKern.devices(level, core)) {
            if (other.trigger() == null) {
                for (String name : new String[] {other.name(), other.group()}) {
                    if (!name.isBlank()) {
                        add(fresh, name, new LogicStore.Target(other.pos(), -1));
                    }
                }
            }
        }
        core.logic().setDevices(fresh); // niet bewaard: het wordt elke keer opnieuw opgebouwd
    }

    /** Voor wie het zo nog aanroept (van vóór hoofdstuk 158, toen het telefoonboek uit de lijst van de eigenaar kwam). */
    public static void refresh(ServerLevel level, SecurityCoreBlockEntity core, @Nullable ServerPlayer ignored) {
        refresh(level, core);
    }

    /** Ververst het telefoonboek (sinds hoofdstuk 158 ook als de eigenaar niet online is: de namen staan op de kern). */
    public static void refreshIfOwnerOnline(ServerLevel level, SecurityCoreBlockEntity core) {
        refresh(level, core);
    }

    /**
     * Zet een apparaat onder deze naam in het telefoonboek. Hoofdletters maken niet uit: heet een relais "Base" en heb je ook
     * een groep "base", dan komen ze samen onder één naam (anders zou de ene de andere wegdrukken).
     */
    private static void add(Map<String, List<LogicStore.Target>> book, String name, LogicStore.Target target) {
        String key = book.keySet().stream().filter(own -> own.equalsIgnoreCase(name)).findFirst().orElse(name);
        List<LogicStore.Target> list = book.computeIfAbsent(key, k -> new ArrayList<>());
        if (!list.contains(target)) {
            list.add(target);
        }
    }

    /** De wereld van dit apparaat: die van de kern, of (geforward) zijn eigen. Null als die wereld er niet is. */
    private static @Nullable ServerLevel levelOf(ServerLevel coreLevel, LogicStore.Target target) {
        return target.dimension() == null ? coreLevel : coreLevel.getServer().getLevel(target.dimension());
    }

    /**
     * Mag deze kern dit apparaat nu (nog) schakelen? Een eigen apparaat: als het zeker niet meer bij deze kern hoort niet. Een
     * geforward apparaat: alleen als zijn forward naar deze kern nu werkt (het wachtwoord, het IP en de transmitters worden
     * opnieuw nagekeken, niet alleen om de vijf seconden).
     */
    private static boolean reachable(ServerLevel coreLevel, SecurityCoreBlockEntity core, LogicStore.Target target) {
        UUID system = core.systemId();
        ServerLevel level = levelOf(coreLevel, target);
        if (system == null || level == null) {
            return false;
        }
        if (!target.forwarded()) {
            return Networks.membership(level, target.pos(), system) != Networks.Membership.NO;
        }
        GlobalPos to = Networks.forwardTarget(coreLevel.getServer(),
                new DeviceKey(target.dimension(), target.pos(), target.channel()));
        return to != null && to.equals(GlobalPos.of(coreLevel.dimension(), core.getBlockPos()));
    }

    /**
     * Hoofdstuk 158: mag het netwerk met dit vaste nummer dit apparaat nu schakelen, ook als zijn kern niet geladen is? Een
     * apparaat van zijn eigen boek (of uit het oude telefoonboek, in de dimensie van de kern): als het zeker niet meer bij die
     * kern hoort niet. Een ander apparaat: alleen als het met een forward die werkt naar die kern geforward wordt. Voor de
     * relay emitter, die buiten het stuk wereld van zijn kern kan staan.
     */
    public static boolean mayReach(MinecraftServer server, @Nullable UUID network, DeviceKey key) {
        if (network == null) {
            return false;
        }
        GlobalPos core = com.senne.imttech.security.net.CoreNetworkData.get(server).findSystem(network);
        if (core == null) {
            return false;
        }
        UUID owner = NetworkBooks.get(server).ownerOf(key);
        if (owner == null || owner.equals(network)) {
            ServerLevel level = server.getLevel(key.dimension());
            return level != null && (owner != null || key.dimension().equals(core.dimension()))
                    && Networks.membership(level, key.pos(), network) != Networks.Membership.NO;
        }
        return core.equals(Networks.forwardTarget(server, key));
    }

    /**
     * Schakelt alle apparaten met deze naam. Geeft terug hoeveel het er waren (0 = geen apparaat met die naam, of ze staan er
     * niet meer, of ze horen niet meer bij dit netwerk).
     */
    public static int switchByName(ServerLevel level, SecurityCoreBlockEntity core, String name, ImtRedstone.Op op, int pulseTicks) {
        int done = 0;
        for (LogicStore.Target target : core.logic().devices(name)) {
            ServerLevel there = levelOf(level, target);
            if (there != null && reachable(level, core, target)
                    && ImtRedstone.switchAt(there, target.pos(), target.channel(), op, pulseTicks)) {
                done++;
            }
        }
        return done;
    }

    /**
     * Staat (minstens één van) het apparaat met deze naam aan? Sinds hoofdstuk 38 ook een netwerkhendel van dit netwerk
     * met die naam: {@code is_on("Night mode")} zegt of hij nu omhoog staat.
     */
    public static boolean isOn(ServerLevel level, SecurityCoreBlockEntity core, String name) {
        for (LogicStore.Target target : core.logic().devices(name)) {
            ServerLevel there = levelOf(level, target);
            if (there != null && there.isLoaded(target.pos())
                    && Boolean.TRUE.equals(ImtRedstone.isOnAt(there, target.pos(), target.channel()))) {
                return true;
            }
        }
        for (Input input : inputs(level, core)) {
            ServerLevel there = input.dimension() == null ? level : level.getServer().getLevel(input.dimension());
            if (there != null && input.trigger() == com.senne.imttech.logic.program.Op.LEVER && input.name().equalsIgnoreCase(name)
                    && there.isLoaded(input.pos()) && NetworkLeverBlock.isOn(there.getBlockState(input.pos()))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Een keycardlezer, codepaneel, netwerkknop, netwerkhendel of Auth Console van deze kern, met zijn naam, de trigger die hij
     * start (keycard, codepanel, button, lever, request) en waar hij hangt. Hoofdstuk 158: {@code dimension} is null voor een
     * eigen ingang, en gezet voor een ingang die een andere kern hierheen forwardt.
     */
    public record Input(String name, com.senne.imttech.logic.program.Op trigger, BlockPos pos,
                        @Nullable ResourceKey<Level> dimension) {
        public Input(String name, com.senne.imttech.logic.program.Op trigger, BlockPos pos) {
            this(name, trigger, pos, null);
        }
    }

    /** Alle keycardlezers, codepanelen, netwerkknoppen, -hendels en Auth Consoles van deze kern, en die hierheen geforward. */
    public static List<Input> inputs(ServerLevel level, SecurityCoreBlockEntity core) {
        List<Input> inputs = new ArrayList<>();
        for (BlockPos pos : SecurityDevices.scan(level, core).inputs()) {
            if (level.getBlockEntity(pos) instanceof InputDeviceBlockEntity device
                    && level.getBlockState(pos).getBlock() instanceof InputDeviceBlock block) {
                inputs.add(new Input(device.name(), block.trigger(), pos));
            }
        }
        inputs.addAll(forwardedInputs(level, core));
        for (var other : com.senne.imttech.bouwwereld.GebouwKern.devices(level, core)) {
            if (other.trigger() != null) {
                inputs.add(new Input(other.name(), other.trigger(), other.pos()));
            }
        }
        return inputs;
    }

    /**
     * Hoofdstuk 158: de ingangen die andere kernen hierheen forwarden, met een forward die werkt. Hun naam lezen we uit het
     * blok als dat geladen is, en anders hoe het heette toen de forward ingesteld werd.
     */
    public static List<Input> forwardedInputs(ServerLevel level, SecurityCoreBlockEntity core) {
        UUID system = core.systemId();
        if (system == null) {
            return List.of();
        }
        MinecraftServer server = level.getServer();
        NetworkBooks books = NetworkBooks.get(server);
        List<Input> inputs = new ArrayList<>();
        for (NetworkBooks.Incoming incoming : books.incoming(core.ip())) {
            DeviceKey key = incoming.key();
            NetworkBook from = books.book(incoming.source());
            if (incoming.source().equals(system) || from == null || from.entry(key) != null
                    || Networks.forwardState(server, incoming.source(), key, incoming.forward()) != Networks.ForwardState.LIVE) {
                continue;
            }
            ServerLevel there = server.getLevel(key.dimension());
            if (there == null || !there.isLoaded(key.pos())) {
                continue; // zonder geladen blok weten we de soort niet; een gebeurtenis kan daar dan ook niet gebeuren
            }
            if (there.getBlockEntity(key.pos()) instanceof InputDeviceBlockEntity device
                    && there.getBlockState(key.pos()).getBlock() instanceof InputDeviceBlock block) {
                String alias = books.book(system) == null ? "" : books.book(system).foreignName(key);
                inputs.add(new Input(alias.isEmpty() ? device.name() : alias, block.trigger(), key.pos(), key.dimension()));
            }
        }
        return inputs;
    }

    /**
     * Hoofdstuk 86 (jouw wens: "met 1 CPU 10 devices zoals keycard readers tegelijk"): zoveel apparaten gebruiken de
     * diagrammen die nu draaien (aan, en op de SSD's die er zijn: {@code capacity} blokjes). Een apparaat telt als een
     * blokje het bij naam noemt: {@code when keycard("Lab door"):} (elke lezer, elk paneel, elke knop of hendel met die
     * naam), of {@code on("Vault door")}, {@code pulse(...)}, {@code when turned_on(...)} (elk relais, elke laserpoort,
     * koepel, torentje of schakelaar met die naam; een groep telt dus voor alles wat erin zit). Elk apparaat telt één keer,
     * hoe vaak je het ook noemt. Een naam die pas tijdens het draaien uitgerekend wordt ({@code pulse(door)} met een
     * parameter) en apparaten die geen enkel diagram noemt, tellen niet. Geforwarde apparaten tellen mee.
     */
    public static int used(ServerLevel level, SecurityCoreBlockEntity core, int capacity) {
        Set<String> inputNames = new HashSet<>();
        Set<String> outputNames = new HashSet<>();
        for (com.senne.imttech.logic.program.LogicProgram program : LogicRunner.runnable(core, capacity)) {
            for (com.senne.imttech.logic.program.LogicGraph.Node node : program.graph().nodes()) {
                if (node.op.textArg() != com.senne.imttech.logic.program.Op.Arg.DEVICE || node.text.isBlank()) {
                    continue;
                }
                String name = node.text.trim().toLowerCase(Locale.ROOT);
                boolean output = !node.op.isTrigger() || node.op == com.senne.imttech.logic.program.Op.TURNED_ON
                        || node.op == com.senne.imttech.logic.program.Op.TURNED_OFF;
                (output ? outputNames : inputNames).add(name);
            }
        }
        // Ingangen: elk blok (lezer, paneel, knop, hendel, Auth Console) met zo'n naam, op zijn plek.
        Set<DeviceKey> inputs = new HashSet<>();
        if (!inputNames.isEmpty()) {
            for (Input input : inputs(level, core)) {
                if (inputNames.contains(input.name().trim().toLowerCase(Locale.ROOT))) {
                    inputs.add(new DeviceKey(input.dimension() == null ? level.dimension() : input.dimension(), input.pos(), -1));
                }
            }
        }
        // Uitgangen: wat het telefoonboek onder die naam heeft (een plek en een kanaal per apparaat).
        Set<LogicStore.Target> outputs = new HashSet<>();
        for (String name : outputNames) {
            outputs.addAll(core.logic().devices(name));
        }
        return inputs.size() + outputs.size();
    }
}
