package com.senne.imttech.redstone;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.imt.ImtData;
import com.senne.imttech.imt.ImtServer;
import com.senne.imttech.logic.DatacenterGlasses;
import com.senne.imttech.network.ImtMessagePayload;
import com.senne.imttech.network.ModNetwork;
import com.senne.imttech.network.RelayActionPayload;
import com.senne.imttech.network.RelayEditPayload;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.net.DeviceKey;
import com.senne.imttech.security.net.NetworkBook;
import com.senne.imttech.security.net.NetworkBooks;
import com.senne.imttech.security.net.NetworkView;
import com.senne.imttech.security.net.Networks;
import com.senne.imttech.shield.ImtSwitchable;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * I.M.T stuurt je redstone aan.
 *
 * Je zet een I.M.T-relais (RelayBlock) naast wat je wil aansturen: een deur, een lamp, een zuiger, een trechter... Het komt
 * in het netwerk van zijn kern (sinds hoofdstuk 158: de namen en groepen staan op de kern, zie security/net/Networks), met een
 * naam ("voordeur") en eventueel een groep ("huis"); groepen kunnen in groepen zitten ("huis" in "base", zie ImtRelays).
 * Daarna kan I.M.T het aanzetten, uitzetten, omschakelen of een korte puls geven - één apparaat, of een hele groep tegelijk -
 * als je bril met dat netwerk verbonden is.
 *
 * Staat dat stukje wereld niet ingeladen (je bent ver weg), dan laadt I.M.T het even in om te schakelen.
 */
public final class ImtRedstone {
    private ImtRedstone() {}

    /** Wat je met een relais kunt doen. */
    public enum Op {
        ON, OFF, TOGGLE, PULSE
    }

    /** Een puls die straks weer uit moet. */
    private static final class Pulse {
        final ResourceKey<Level> dimension;
        final BlockPos pos;
        /** Welk kanaal (een kant van een stroomkast), of -1 = het hele blok. */
        final int channel;
        int ticksLeft;

        Pulse(ResourceKey<Level> dimension, BlockPos pos, int channel, int ticksLeft) {
            this.dimension = dimension;
            this.pos = pos;
            this.channel = channel;
            this.ticksLeft = ticksLeft;
        }
    }

    private static final List<Pulse> PULSES = new ArrayList<>();

    // ================================================================ Neerzetten en weghalen

    /** Net neergezet: het relais komt in het netwerk van zijn kern (of wacht daarop), met een standaardnaam. */
    public static void register(ServerPlayer player, BlockPos pos) {
        Networks.placed(player, player.serverLevel(), pos, Networks.members(player.serverLevel(), pos));
    }

    /** Zelfde, voor een ander apparaat (een torentje, een lichtschakelaar...). De naam kiest het netwerk zelf ("Turret 3"). */
    public static void register(ServerPlayer player, BlockPos pos, String defaultNameKey) {
        register(player, pos);
    }

    /**
     * Het blok is weg (gesloopt, opgeblazen, weggeduwd): uit het netwerkboek van zijn kern (sinds hoofdstuk 158; daarvoor uit
     * de lijst van elke speler die online was).
     */
    public static void forget(ServerLevel level, BlockPos pos) {
        Networks.forget(level, pos);
    }

    // ================================================================ Van wie is het? (13 oktober)

    /**
     * Mag deze speler het relais op deze plek instellen (het scherm met naam, omkeren, de testknop)? Jouw wens: "zorg dat de
     * relay die je zelf plaatst, jij de enige bent die die kan bewerken".
     *
     * @return null als het mag (het relais is van jou, of het is geen relais maar bv. een koepel), anders de naam van de
     *         eigenaar. Een relais zonder eigenaar (van vóór 13 oktober) wordt hier van jou.
     */
    public static @Nullable String otherOwner(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) {
            level.getChunk(pos);
        }
        if (!(level.getBlockEntity(pos) instanceof RelayBlockEntity relay)) {
            return null;
        }
        if (relay.owner() == null) {
            relay.setOwner(player);
            return null;
        }
        return com.senne.imttech.crystal.SoulLink.is(player, relay.owner()) ? null : relay.ownerName();
    }

    /** Van wie is het relais op deze plek? Null als het geen relais is, of nog van niemand. */
    public static @Nullable UUID relayOwner(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof RelayBlockEntity relay ? relay.owner() : null;
    }

    /**
     * Staat hier iets dat I.M.T kan schakelen? Een relais, maar ook een laserzender of
     * een schildkoepel: die meld je op dezelfde manier aan.
     */
    public static boolean isSwitchable(BlockState state) {
        return state.getBlock() instanceof RelayBlock || state.getBlock() instanceof ImtSwitchable;
    }

    /**
     * Rechtsklikken op een relais: het scherm openen waarin je zijn naam ziet en verandert, het omkeert en het test. Daar heb
     * je je bril niet voor nodig (13 oktober): je staat er toch naast. Alleen de eigenaar: een ander hoort van wie het is.
     * Sinds hoofdstuk 158 vertelt de server erbij hoe het in zijn netwerk heet, en of jij die naam mag veranderen.
     */
    public static void openEditor(ServerPlayer player, BlockPos pos) {
        String other = otherOwner(player, player.serverLevel(), pos);
        if (other != null) {
            tell(player, Component.translatable("imt.imttech.msg.relay_not_yours", other), ImtMessagePayload.Level.WARNING);
            return;
        }
        ServerLevel level = player.serverLevel();
        List<BlockPos> members = Networks.members(level, pos);
        if (Networks.entryOf(level, members) == null) {
            Networks.register(level, pos, members, null); // van jou, maar nog in geen boek (bv. net aangesloten)
        }
        Relay relay = Networks.entryOf(level, members);
        SecurityCoreBlockEntity core = Networks.coreOf(level, pos);
        String group = "";
        if (relay != null && relay.hasGroup()) {
            NetworkBook book = NetworkBooks.get(level.getServer()).book(NetworkBooks.get(level.getServer()).ownerOf(DeviceKey.of(relay)));
            group = book == null ? relay.group() : String.join(" › ", book.devices().pathOf(relay.group()));
        }
        int network = !needsNetwork(level, pos) ? RelayEditPayload.NO_NEED
                : offline(level, pos) ? RelayEditPayload.OFFLINE : RelayEditPayload.ONLINE;
        boolean mayRename = relay != null && core != null && Networks.mayName(player, core);
        String shown = relay == null ? "" : relay.name();
        if (com.senne.imttech.bouwwereld.Bouwwereld.mayNameDevices(player, pos)) {
            // De bouwwereld: de naam staat in het blok zelf (ook op een kavel zonder kern) en gaat mee in het kamerbestand.
            mayRename = true;
            String[] carried = Networks.carried(level, members);
            if (relay == null && carried != null) {
                shown = carried[0];
            }
        }
        ModNetwork.sendTo(player, new RelayEditPayload(pos.immutable(), shown, group,
                core == null ? "" : core.hostname(), network, mayRename));
    }

    // ================================================================ Aan het netwerk (hoofdstuk 112)

    /**
     * Heeft het relais op deze plek een netwerk nodig om van op afstand te schakelen? Jouw wens: "relay's moeten hier ook
     * aanhangen ... als je geen router gebruikt dan heeft een relay wel een netwerkkabel nodig". Dat geldt voor elk relais
     * dat een speler neerzette sinds hoofdstuk 112; relais van daarvoor alleen als de config het zegt
     * ({@code [network] oldRelaysNeedNetwork}). Met {@code [network] required = false} (en in de automatische tests) heeft
     * geen enkel apparaat een netwerk nodig, dus een relais ook niet. Voor al het andere (een koepel, een torentje, een
     * stroomkast) is dit altijd false: die hebben hun eigen regels.
     */
    public static boolean needsNetwork(Level level, BlockPos pos) {
        if (!com.senne.imttech.lan.LanGrid.required() || !level.isLoaded(pos)
                || !(level.getBlockEntity(pos) instanceof RelayBlockEntity relay)) {
            return false;
        }
        return relay.networked() || ImtConfig.Network.OLD_RELAYS_NEED_NETWORK;
    }

    /**
     * Is dit een relais dat een netwerk nodig heeft en er geen heeft? Dan luistert het niet naar je bril, je diagrammen of
     * een relay emitter. "Een netwerk" is een weg naar een Security Core: langs netwerkkabels, of draadloos via een Router
     * met stroom (zie LanGrid). Het relais onthoudt het antwoord (zie RelayBlockEntity.linked) voor als we het een
     * volgende keer niet kunnen nakijken.
     */
    public static boolean offline(Level level, BlockPos pos) {
        if (!needsNetwork(level, pos) || !(level.getBlockEntity(pos) instanceof RelayBlockEntity relay)) {
            return false;
        }
        boolean linked = com.senne.imttech.lan.LanGrid.reachesCore(level, pos);
        // Zeker weten we het als er een kern gevonden is, of als de zoektocht nergens langs een stuk wereld kwam dat niet
        // geladen is. Anders (je schakelt van ver, en alleen het stukje van het relais zelf is geladen) telt wat het
        // relais zelf nog weet van de laatste keer dat het zeker was.
        if (linked || com.senne.imttech.lan.LanGrid.searchComplete(level, pos)) {
            relay.rememberLinked(linked);
            return !linked;
        }
        return !relay.linked();
    }

    // ================================================================ Wat de speler vraagt

    /**
     * Een bericht van een scherm (of van een spraakcommando) uitvoeren.
     *
     * Hoofdstuk 158: van op afstand schakelen en hernoemen gaat alleen met je bril op, en alleen voor het netwerk waarmee je
     * bril verbonden is (jouw wens: "een relay van een van jou cores maar niet de core waarmee je bril verbonden is kun je
     * niet aan"). Wat je doet met het relais waar je naast staat (de knoppen in zijn eigen scherm), kan zonder bril. Groepen
     * maak en verander je op de desktop van de kern (de app Groups).
     */
    public static void handleAction(ServerPlayer player, RelayActionPayload payload) {
        switch (payload.op()) {
            case SWITCH -> switchFromGlasses(player, payload);
            case RENAME -> renameFromGlasses(player, payload);
            case LOCAL_PULSE -> localPulse(player, payload.key());
            case LOCAL_INVERT -> localInvert(player, payload.key());
            case LOCAL_RENAME -> localRename(player, payload.key(), payload.name());
        }
    }

    /**
     * Het netwerk van de bril van deze speler, als hij er een heeft dat hij kan bereiken. Zo niet, dan zegt I.M.T waarom (niet
     * verbonden, een ander wachtwoord, geen transmitter...) en geeft dit null.
     */
    private static Networks.@Nullable GlassesNet network(ServerPlayer player) {
        Networks.GlassesNet net = Networks.glassesNetwork(player);
        if (net.connected()) {
            return net;
        }
        Component why = switch (net.state()) {
            case NetworkView.NOT_CONNECTED -> Component.translatable("imt.imttech.msg.network_not_connected");
            case NetworkView.PASSWORD_CHANGED -> Component.translatable("imt.imttech.msg.datacenter_password_changed", net.host());
            case NetworkView.NO_TRANSMITTER -> Component.translatable("imt.imttech.msg.network_no_transmitter", net.host());
            case NetworkView.NO_SYSTEM -> Component.translatable("imt.imttech.msg.network_no_system", net.ip());
            default -> null;
        };
        if (why != null) {
            tell(player, why, ImtMessagePayload.Level.WARNING);
        }
        return null;
    }

    /**
     * Hoofdstuk 162: heeft de kern van het netwerk van je bril geen stroom, dan staat dat netwerk uit: niets schakelen en niets
     * hernoemen (I.M.T zegt waarom). In survival hield het datacenter dat al tegen; dit geldt ook in creative en zonder
     * datacenter-eis. Een kern waarvan het stuk wereld niet geladen is, laden we hiervoor niet (dan gaat het zoals altijd).
     */
    private static boolean coreWithoutPower(ServerPlayer player, Networks.GlassesNet net) {
        GlobalPos at = net.core();
        ServerLevel level = at == null ? null : player.server.getLevel(at.dimension());
        if (level == null || !level.isLoaded(at.pos())
                || !(level.getBlockEntity(at.pos()) instanceof SecurityCoreBlockEntity core) || core.isOnline()) {
            return false;
        }
        tell(player, Component.translatable("imt.imttech.msg.network_no_power", net.host()), ImtMessagePayload.Level.WARNING);
        return true;
    }

    /**
     * Schakelen met je bril (het G-menu, je stem, het brein): één apparaat, een groep, of alles wat bij een naam past, van het
     * netwerk van je bril (zijn eigen apparaten, en wat andere kernen ernaartoe forwarden). Kost een beetje energie per
     * apparaat, en gaat via het datacenter (hoofdstuk 106).
     */
    private static void switchFromGlasses(ServerPlayer player, RelayActionPayload payload) {
        ItemStack glasses = ImtServer.authorizedGlasses(player);
        if (glasses == null) {
            player.displayClientMessage(Component.translatable("imt.imttech.msg.network_needs_glasses"), true);
            return;
        }
        Networks.GlassesNet net = network(player);
        if (net == null || coreWithoutPower(player, net) || !DatacenterGlasses.requireLink(player)) {
            return;
        }
        MinecraftServer server = player.server;
        ImtRelays list = Networks.effective(server, net.system(), net.ip());
        List<Relay> found = new ArrayList<>();
        switch (payload.mode()) {
            case RelayActionPayload.KEY -> list.relays().stream()
                    .filter(relay -> payload.key().matches(relay) && relay.via().equals(payload.via())).findFirst()
                    .ifPresent(found::add);
            case RelayActionPayload.GROUP -> found.addAll(list.inGroup(payload.name()));
            default -> found.addAll(list.find(payload.name()));
        }
        if (found.isEmpty()) {
            tell(player, Component.translatable("imt.imttech.msg.relay_unknown", payload.name()), ImtMessagePayload.Level.WARNING);
            return;
        }
        List<Relay> targets = withNetwork(player, withoutDrillBase(player, onNetwork(player, net, found)));
        if (targets.isEmpty()) {
            return; // waarom niet, zeiden we al (niet meer op dit netwerk, geen netwerk, je basis tijdens een oefening)
        }
        // Hoofdstuk 106: een opdracht van op afstand gaat via je datacenter. Is het bezig, dan gebeurt er niets.
        if (!DatacenterGlasses.ready(player, DatacenterGlasses.Kind.ORDER)) {
            return;
        }
        if (!ImtData.tryUseEnergy(glasses, ImtConfig.Relays.COST * targets.size())) {
            tell(player, Component.translatable("imt.imttech.msg.not_enough_energy",
                    com.senne.imttech.config.Numbers.amount(player, ImtConfig.Relays.COST * targets.size())),
                    ImtMessagePayload.Level.WARNING);
            return;
        }
        DatacenterGlasses.started(player, DatacenterGlasses.Kind.ORDER);
        int done = 0;
        int missing = 0;
        for (Relay relay : targets) {
            if (apply(server, relay, payload.relayOp())) {
                done++;
            } else {
                missing++;
            }
        }
        if (done > 0) {
            Component what = targets.size() == 1
                    ? Component.literal(targets.getFirst().name())
                    : Component.translatable("imt.imttech.relay.count", done);
            tell(player, Component.translatable("imt.imttech.msg.relay_switched", what,
                    Component.translatable("imt.imttech.relay.op." + payload.relayOp().name().toLowerCase(java.util.Locale.ROOT))),
                    ImtMessagePayload.Level.INFO);
        }
        if (missing > 0) {
            tell(player, Component.translatable("imt.imttech.msg.relay_missing", missing), ImtMessagePayload.Level.WARNING);
        }
    }

    /**
     * Hoofdstuk 158: alleen wat nu echt op het netwerk van je bril zit. Een eigen apparaat dat zeker bij een andere kern hoort
     * (een andere kabel), of een geforward apparaat waarvan de forward niet meer werkt (een ander wachtwoord, een ander IP, geen
     * transmitter), valt weg; I.M.T zegt dat.
     */
    private static List<Relay> onNetwork(ServerPlayer player, Networks.GlassesNet net, List<Relay> relays) {
        MinecraftServer server = player.server;
        List<Relay> reachable = new ArrayList<>();
        String lost = null;
        for (Relay relay : relays) {
            ServerLevel level = server.getLevel(relay.dimension());
            boolean ok;
            if (level == null) {
                ok = false;
            } else if (relay.forwarded()) {
                GlobalPos to = Networks.forwardTarget(server, DeviceKey.of(relay));
                ok = to != null && to.equals(net.core());
            } else {
                ok = Networks.membership(level, relay.pos(), net.system()) != Networks.Membership.NO;
            }
            if (ok) {
                reachable.add(relay);
            } else if (lost == null) {
                lost = relay.name();
            }
        }
        if (lost != null) {
            tell(player, Component.translatable("imt.imttech.msg.relay_left_network", lost, net.host()),
                    ImtMessagePayload.Level.WARNING);
        }
        return reachable;
    }

    /**
     * Een andere naam vanuit je lijst (het scherm Edit in het G-menu), met je bril. Een apparaat van je netwerk heet daarna
     * voor iedereen op dat netwerk zo (en in je diagrammen); een geforward apparaat krijgt hier een bijnaam (op zijn eigen kern
     * heet het nog zoals daar). Een lege naam haalt een bijnaam weer weg.
     */
    private static void renameFromGlasses(ServerPlayer player, RelayActionPayload payload) {
        if (ImtServer.authorizedGlasses(player) == null) {
            return;
        }
        Networks.GlassesNet net = network(player);
        if (net == null || coreWithoutPower(player, net)) {
            return;
        }
        NetworkBooks books = NetworkBooks.get(player.server);
        DeviceKey key = payload.key();
        String clean = clean(payload.name(), DeviceNames.MAX_NAME, "");
        if (!payload.via().isEmpty()) {
            if (Networks.inView(player, key, payload.via()) == null) {
                return;
            }
            books.setForeignName(net.system(), key, clean);
            tell(player, clean.isEmpty() ? Component.translatable("imt.imttech.msg.alias_removed")
                    : Component.translatable("imt.imttech.msg.alias_set", clean), ImtMessagePayload.Level.SETTING);
            Networks.tickPlayer(player);
            return;
        }
        NetworkBook book = books.book(net.system());
        if (clean.isEmpty() || book == null || book.entry(key) == null || !books.rename(net.system(), key, clean)) {
            return;
        }
        ServerLevel level = player.server.getLevel(key.dimension());
        if (level != null) {
            Networks.syncBlockName(level, key.pos(), clean);
        }
        tell(player, Component.translatable("imt.imttech.msg.relay_renamed", clean), ImtMessagePayload.Level.SETTING);
        Networks.tickPlayer(player);
    }

    // ================================================================ Het relais waar je naast staat

    /** Het relais waar deze speler naast staat en dat van hem is; anders null (en de speler hoort waarom). */
    private static @Nullable BlockPos ownRelayNearby(ServerPlayer player, DeviceKey key) {
        ServerLevel level = player.serverLevel();
        if (key.dimension() != level.dimension() || player.distanceToSqr(key.pos().getCenter()) > REACH * REACH) {
            tell(player, Component.translatable("imt.imttech.msg.relay_too_far"), ImtMessagePayload.Level.WARNING);
            return null;
        }
        if (!(level.getBlockState(key.pos()).getBlock() instanceof RelayBlock)) {
            return null;
        }
        String other = otherOwner(player, level, key.pos());
        if (other != null) {
            tell(player, Component.translatable("imt.imttech.msg.relay_not_yours", other), ImtMessagePayload.Level.WARNING);
            return null;
        }
        if (com.senne.imttech.training.Training.isDrillTraineeAt(level, key.pos(), player.getUUID())) {
            tell(player, Component.literal("Your base does not obey you during the drill"), ImtMessagePayload.Level.WARNING);
            return null;
        }
        return key.pos();
    }

    /** De knop Pulse in het scherm van het relais: even testen, gratis, ook zonder bril en zonder netwerk. */
    private static void localPulse(ServerPlayer player, DeviceKey key) {
        BlockPos pos = ownRelayNearby(player, key);
        if (pos != null) {
            switchAt(player.serverLevel(), pos, -1, Op.PULSE, Math.round(ImtConfig.Relays.PULSE_TICKS), true);
        }
    }

    /**
     * De knop "invert": het relais geeft voortaan redstone als het UIT staat, en niets als het aan staat. Alleen de eigenaar,
     * en sinds hoofdstuk 158 alleen als hij erbij staat (gevonden door de nalezing: met je bril op kon het eerst van overal,
     * zonder datacenter of energie).
     */
    private static void localInvert(ServerPlayer player, DeviceKey key) {
        BlockPos pos = ownRelayNearby(player, key);
        if (pos == null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        BlockState state = level.getBlockState(pos);
        boolean inverted = !state.getValue(RelayBlock.INVERTED);
        level.setBlock(pos, state.setValue(RelayBlock.INVERTED, inverted), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.COMPARATOR_CLICK, SoundSource.BLOCKS, 0.5f, inverted ? 0.55f : 0.5f);
        String name = Networks.nameOf(level, List.of(pos));
        tell(player, Component.translatable(inverted ? "imt.imttech.msg.relay_inverted" : "imt.imttech.msg.relay_not_inverted",
                name.isEmpty() ? Component.translatable("block.imttech.relay").getString() : name), ImtMessagePayload.Level.SETTING);
    }

    /**
     * Het relais waar je naast staat een andere naam geven, in het netwerkboek van zijn kern. Alleen als het bij een kern hoort,
     * en als jij namen in dat netwerk mag schrijven (de eigenaar van de kern, wie hij vertrouwt, of wie zijn bril ermee
     * verbond): anders kon een vreemde met een relais aan jouw kabel een naam in jouw boek zetten.
     */
    private static void localRename(ServerPlayer player, DeviceKey key, String name) {
        BlockPos pos = ownRelayNearby(player, key);
        if (pos == null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        SecurityCoreBlockEntity core = Networks.coreOf(level, pos);
        if (com.senne.imttech.bouwwereld.Bouwwereld.mayNameDevices(player, pos)) {
            String built = clean(name, DeviceNames.MAX_NAME, "");
            if (!built.isEmpty()) {
                List<BlockPos> members = Networks.members(level, pos);
                Networks.carry(level, members, built, null);
                if (core != null) {
                    Networks.rename(level, members, pos, built);
                }
                tell(player, Component.translatable("imt.imttech.msg.relay_renamed", built), ImtMessagePayload.Level.SETTING);
            }
            return;
        }
        if (core == null) {
            tell(player, Component.translatable("imt.imttech.msg.device_no_network",
                    Component.translatable("block.imttech.relay")), ImtMessagePayload.Level.WARNING);
            return;
        }
        if (!Networks.mayName(player, core)) {
            tell(player, Component.translatable("imt.imttech.msg.network_not_yours", core.hostname()),
                    ImtMessagePayload.Level.WARNING);
            return;
        }
        String clean = clean(name, DeviceNames.MAX_NAME, "");
        if (!clean.isEmpty() && Networks.rename(level, Networks.members(level, pos), pos, clean)) {
            tell(player, Component.translatable("imt.imttech.msg.relay_renamed", clean), ImtMessagePayload.Level.SETTING);
        }
    }

    // ================================================================ Wie mag niet, en wat heeft geen netwerk

    /**
     * Tijdens een oefening (hoofdstuk 27) luistert je basis niet naar jou: relais (en laserzenders, koepels, torentjes en
     * stroomkasten) in het gebied van die kern schakel je niet, ook niet op afstand met je bril. Geeft de relais die wel
     * mogen; zat er een bij die niet mocht, dan zegt I.M.T dat.
     */
    private static List<Relay> withoutDrillBase(ServerPlayer player, List<Relay> relays) {
        MinecraftServer server = player.getServer();
        List<Relay> allowed = new ArrayList<>();
        boolean blocked = false;
        for (Relay relay : relays) {
            ServerLevel level = server == null ? null : server.getLevel(relay.dimension());
            if (level != null && com.senne.imttech.training.Training.isDrillTraineeAt(level, relay.pos(), player.getUUID())) {
                blocked = true;
            } else {
                allowed.add(relay);
            }
        }
        if (blocked) {
            tell(player, Component.literal("Your base does not obey you during the drill"), ImtMessagePayload.Level.WARNING);
        }
        return allowed;
    }

    /**
     * Hoofdstuk 112: de relais die een netwerk hebben (of er geen nodig hebben). Zat er een bij zonder netwerk, dan zegt
     * I.M.T dat: "... has no network".
     */
    private static List<Relay> withNetwork(ServerPlayer player, List<Relay> relays) {
        MinecraftServer server = player.getServer();
        List<Relay> reachable = new ArrayList<>();
        String cut = null;
        int cutCount = 0;
        for (Relay relay : relays) {
            ServerLevel level = server == null ? null : server.getLevel(relay.dimension());
            if (level != null && relay.channel() < 0) {
                if (!level.hasChunkAt(relay.pos())) {
                    level.getChunk(relay.pos());
                }
                if (offline(level, relay.pos())) {
                    cut = cut == null ? relay.name() : cut;
                    cutCount++;
                    continue;
                }
            }
            reachable.add(relay);
        }
        if (cut != null) {
            tell(player, cutCount == 1 ? Component.translatable("imt.imttech.msg.relay_no_network", cut)
                    : Component.translatable("imt.imttech.msg.relays_no_network", cutCount), ImtMessagePayload.Level.WARNING);
        }
        return reachable;
    }

    /** Zet één relais echt om in de wereld. Geeft false als het blok er niet meer staat. */
    private static boolean apply(MinecraftServer server, Relay relay, Op op) {
        ServerLevel level = server == null ? null : server.getLevel(relay.dimension());
        if (level == null) {
            return false;
        }
        return switchAt(level, relay.pos(), relay.channel(), op, Math.round(ImtConfig.Relays.PULSE_TICKS), false);
    }

    /**
     * Zet het apparaat op deze plek om: een relais, een laserzender, koepel of torentje (ImtSwitchable),
     * of één schakelaar van een stroomkast ({@code channel} = de kant). Bij PULSE gaat het na
     * {@code pulseTicks} vanzelf weer uit. Gebruikt door je bril en door de diagrammen van de server
     * (die kiezen zelf hoe lang een puls duurt). Geeft false als er niets (meer) staat.
     *
     * Ging het apparaat echt aan of uit, dan hoort de server dat (voor "when turned_on(...)").
     *
     * Hoofdstuk 112: dit is schakelen van op afstand. Een relais dat een netwerk nodig heeft en er geen heeft, hoort het
     * niet: dan gebeurt er niets, en geeft dit false (zie {@link #offline}).
     */
    public static boolean switchAt(ServerLevel level, BlockPos pos, int channel, Op op, int pulseTicks) {
        return switchAt(level, pos, channel, op, pulseTicks, false);
    }

    /** Zoals hierboven; met {@code local} (je staat ernaast en drukt op zijn eigen knop) telt het netwerk niet. */
    private static boolean switchAt(ServerLevel level, BlockPos pos, int channel, Op op, int pulseTicks, boolean local) {
        // Ver weg? Dan laadt I.M.T dat stukje wereld even in.
        if (!level.hasChunkAt(pos)) {
            level.getChunk(pos);
        }
        Boolean before = isOnAt(level, pos, channel);
        if (before == null) {
            return false; // weggehaald of opgeblazen
        }
        if (!local && channel < 0 && offline(level, pos)) {
            return false; // een relais zonder netwerk (hoofdstuk 112)
        }
        // Een relay piston hoort alleen bij je netwerk als hij een weg naar een kern heeft: een netwerkkabel of een Access Point.
        if (!local && channel < 0 && level.getBlockState(pos).getBlock() instanceof RelayPistonBlock
                && com.senne.imttech.lan.LanGrid.required() && !com.senne.imttech.lan.LanGrid.reachesCore(level, pos)) {
            return false;
        }
        boolean wanted = switch (op) {
            case ON, PULSE -> true;
            case OFF -> false;
            case TOGGLE -> !before;
        };
        BlockState state = level.getBlockState(pos);
        if (channel >= 0 && state.getBlock() instanceof com.senne.imttech.energy.PowerCabinetBlock) {
            // Eén schakelaar van een stroomkast (één kant).
            com.senne.imttech.energy.PowerCabinets.setSwitch(level, pos, net.minecraft.core.Direction.from3DDataValue(channel), wanted);
        } else if (state.getBlock() instanceof ImtSwitchable switchable) {
            // Een laserzender of schildkoepel doet er zelf nog iets bij (zie ImtSwitchable).
            if (before != wanted) {
                switchable.setSwitched(level, pos, state, wanted);
            }
        } else if (before != wanted) {
            level.setBlock(pos, state.setValue(RelayBlock.POWERED, wanted), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4f, wanted ? 0.7f : 0.55f);
        }
        if (op == Op.PULSE) {
            PULSES.add(new Pulse(level.dimension(), pos.immutable(), channel, Math.max(1, pulseTicks)));
        }
        changed(level, pos, channel, before);
        return true;
    }

    /**
     * Staat het apparaat op deze plek aan? Null als er niets staat dat I.M.T kan schakelen (of
     * een stroomkast zonder dit kanaal).
     */
    public static @Nullable Boolean isOnAt(ServerLevel level, BlockPos pos, int channel) {
        BlockState state = level.getBlockState(pos);
        if (channel >= 0) {
            return state.getBlock() instanceof com.senne.imttech.energy.PowerCabinetBlock
                    ? com.senne.imttech.energy.PowerCabinetBlock.isOn(state, net.minecraft.core.Direction.from3DDataValue(channel)) : null;
        }
        if (state.getBlock() instanceof ImtSwitchable switchable) {
            return switchable.isSwitchedOn(state);
        }
        if (state.getBlock() instanceof RelayBlock) {
            return state.getValue(RelayBlock.POWERED);
        }
        return null;
    }

    /** Is het apparaat echt van stand veranderd? Dan krijgt de server van die plek het te horen (en die waar het naartoe geforward wordt). */
    private static void changed(ServerLevel level, BlockPos pos, int channel, boolean before) {
        Boolean after = isOnAt(level, pos, channel);
        if (after != null && after != before) {
            com.senne.imttech.logic.LogicRunner.switched(level, pos, channel, after);
        }
    }

    // ================================================================ Pulsen aftellen

    public static void onServerTick(ServerTickEvent.Post event) {
        if (PULSES.isEmpty()) {
            return;
        }
        Iterator<Pulse> it = PULSES.iterator();
        while (it.hasNext()) {
            Pulse pulse = it.next();
            if (--pulse.ticksLeft > 0) {
                continue;
            }
            it.remove();
            ServerLevel level = event.getServer().getLevel(pulse.dimension);
            if (level == null) {
                continue;
            }
            if (!level.hasChunkAt(pulse.pos)) {
                level.getChunk(pulse.pos);
            }
            BlockState state = level.getBlockState(pulse.pos);
            Boolean before = isOnAt(level, pulse.pos, pulse.channel);
            if (pulse.channel >= 0 && state.getBlock() instanceof com.senne.imttech.energy.PowerCabinetBlock) {
                com.senne.imttech.energy.PowerCabinets.setSwitch(level, pulse.pos,
                        net.minecraft.core.Direction.from3DDataValue(pulse.channel), false);
            } else if (state.getBlock() instanceof ImtSwitchable switchable && switchable.isSwitchedOn(state)) {
                switchable.setSwitched(level, pulse.pos, state, false);
            } else if (state.getBlock() instanceof RelayBlock && state.getValue(RelayBlock.POWERED)) {
                level.setBlock(pulse.pos, state.setValue(RelayBlock.POWERED, false), Block.UPDATE_ALL);
                level.playSound(null, pulse.pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4f, 0.55f);
            }
            if (before != null) {
                changed(level, pulse.pos, pulse.channel, before);
            }
        }
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        PULSES.clear();
    }

    // ================================================================ Hulpjes

    /** Zo dichtbij moet je zonder bril bij een relais staan (blokken), net als bij een lamp of stroomkast. */
    private static final double REACH = 6.0;

    /**
     * Iets zeggen tegen de speler. Met je bril op zegt I.M.T het (in je HUD); zonder bril zie je
     * het even boven je hotbar, anders merk je niet dat het gelukt is.
     *
     * Hoofdstuk 139 (jouw wens: "al de dingen die je aanpast op de core zoals 'relay saved in group' dat moet je niet
     * zeggen"): de bevestiging van wat je zelf instelt (een relais hernoemen of omkeren) is van de soort SETTING: wel in je
     * HUD, niet voorgelezen. Wat niet lukt (een waarschuwing) en wat je bril zelf doet (schakelen, een nieuw apparaat op het
     * netwerk) leest ze nog voor.
     */
    private static void tell(ServerPlayer player, Component message, ImtMessagePayload.Level level) {
        lastTold = level;
        lastToldText = message.getString();
        ItemStack glasses = ImtData.getWornGlasses(player);
        if (!glasses.isEmpty() && ImtData.isAuthorized(glasses, player)) {
            ImtServer.send(player, message, level);
        } else {
            player.displayClientMessage(message, true);
        }
    }

    /** Voor de tests: de soort van het laatste bericht van {@link #tell} (null = nog geen). */
    private static ImtMessagePayload.@Nullable Level lastTold;

    /** Voor de tests: de tekst van het laatste bericht van {@link #tell} ("" = nog geen). */
    private static String lastToldText = "";

    /** Voor de tests (in een foutmelding): wat het relaisbeheer het laatst tegen een speler zei. */
    public static String lastToldText() {
        return lastToldText;
    }

    /** Voor de tests: de soort van het laatste bericht dat het relaisbeheer aan een speler gaf (null = nog geen). */
    public static ImtMessagePayload.@Nullable Level lastTold() {
        return lastTold;
    }

    /** Maakt een naam netjes: geen opmaakcodes of rare tekens, niet te lang, nooit leeg. */
    public static String clean(String text, int maxLength, String fallback) {
        String clean = text.replaceAll("§.?", "").replaceAll("\\p{Cntrl}", "").trim();
        if (clean.length() > maxLength) {
            clean = clean.substring(0, maxLength).trim();
        }
        return clean.isEmpty() ? fallback : clean;
    }
}
