package com.senne.imttech.redstone;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.imt.ImtData;
import com.senne.imttech.imt.ImtServer;
import com.senne.imttech.imt.ImtAdvancements;
import com.senne.imttech.logic.DatacenterGlasses;
import com.senne.imttech.network.ImtMessagePayload;
import com.senne.imttech.network.ModNetwork;
import com.senne.imttech.network.RelayActionPayload;
import com.senne.imttech.network.RelayEditPayload;
import com.senne.imttech.registry.ModAttachments;
import com.senne.imttech.shield.ImtSwitchable;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.BlockPos;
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
 * Je zet een I.M.T-relais (RelayBlock) naast wat je wil aansturen: een deur, een lamp,
 * een zuiger, een trechter... Je geeft het een naam ("voordeur") en eventueel een groep ("huis"), en
 * groepen kunnen in groepen zitten ("huis" in "base", zie ImtRelays).
 * Daarna kan I.M.T het aanzetten, uitzetten, omschakelen of een korte puls geven -
 * één relais, of een hele groep tegelijk.
 *
 * Het werkt overal in dezelfde wereld: staat dat stukje wereld niet ingeladen (je bent ver weg),
 * dan laadt I.M.T het even in om te schakelen.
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

    // ================================================================ Aanmelden en instellen

    /** Net neergezet: het relais komt in de lijst van de speler, met een standaardnaam. */
    public static void register(ServerPlayer player, BlockPos pos) {
        register(player, pos, "imt.imttech.relay.default_name");
    }

    /** Zelfde, maar met een eigen standaardnaam (zoals "Turret 3" voor een torentje). */
    public static void register(ServerPlayer player, BlockPos pos, String defaultNameKey) {
        ImtRelays data = player.getData(ModAttachments.RELAYS);
        if (data.indexAt(player.level().dimension(), pos) >= 0) {
            return; // stond er al in
        }
        // Een relais van iemand anders kun je niet in je lijst zetten (13 oktober).
        String other = otherOwner(player, player.serverLevel(), pos);
        if (other != null) {
            tell(player, Component.translatable("imt.imttech.msg.relay_not_yours", other), ImtMessagePayload.Level.WARNING);
            return;
        }
        if (data.relays().size() >= Math.round(ImtConfig.Relays.MAX_RELAYS)) {
            tell(player, Component.translatable("imt.imttech.msg.relays_full", Math.round(ImtConfig.Relays.MAX_RELAYS)),
                    ImtMessagePayload.Level.WARNING);
            return;
        }
        String name = Component.translatable(defaultNameKey, data.relays().size() + 1).getString();
        Relay relay = new Relay(name, "", player.level().dimension(), pos);
        player.setData(ModAttachments.RELAYS, data.with(relay));
        ImtAdvancements.award(player, ImtAdvancements.RELAY);
        tell(player, Component.translatable("imt.imttech.msg.relay_added", name), ImtMessagePayload.Level.INFO);
    }

    // ================================================================ Van wie is het? (13 oktober)

    /**
     * Mag deze speler het relais op deze plek gebruiken? Jouw wens: "zorg dat de relay die je zelf plaatst,
     * jij de enige bent die die kan bewerken".
     *
     * @return null als het mag (het relais is van jou, of het is geen relais maar bv. een koepel), anders de
     *         naam van de eigenaar. Een relais zonder eigenaar (van vóór 13 oktober) wordt hier van jou:
     *         wie het als eerste gebruikt, of het al in zijn lijst had.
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
        return relay.owner().equals(player.getUUID()) ? null : relay.ownerName();
    }

    /** Van wie is het relais op deze plek? Null als het geen relais is, of nog van niemand. */
    public static @Nullable java.util.UUID relayOwner(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof RelayBlockEntity relay ? relay.owner() : null;
    }

    /**
     * Alleen de relais die van deze speler zijn. Staat er een relais van iemand anders in zijn lijst (dat
     * kon vóór 13 oktober), dan gaat het eruit en zegt I.M.T van wie het is.
     */
    private static List<Relay> keepOwn(ServerPlayer player, List<Relay> relays) {
        MinecraftServer server = player.getServer();
        List<Relay> own = new ArrayList<>();
        for (Relay relay : relays) {
            ServerLevel level = server == null ? null : server.getLevel(relay.dimension());
            String other = level == null || relay.channel() >= 0 ? null : otherOwner(player, level, relay.pos());
            if (other == null) {
                own.add(relay);
                continue;
            }
            ImtRelays data = player.getData(ModAttachments.RELAYS);
            int index = data.indexAt(relay.dimension(), relay.pos());
            if (index >= 0) {
                player.setData(ModAttachments.RELAYS, data.without(index));
            }
            tell(player, Component.translatable("imt.imttech.msg.relay_not_yours", other), ImtMessagePayload.Level.WARNING);
        }
        return own;
    }

    /**
     * Meldt één schakelaar van een blok aan (een kant van een stroomkast), met een eigen naam en
     * groep. Stond hij er al, dan gebeurt er niets.
     */
    public static void registerChannel(ServerPlayer player, BlockPos pos, int channel, String name, String group) {
        ImtRelays data = player.getData(ModAttachments.RELAYS);
        if (data.indexAt(player.level().dimension(), pos, channel) >= 0) {
            return;
        }
        if (data.relays().size() >= Math.round(ImtConfig.Relays.MAX_RELAYS)) {
            ImtServer.send(player, Component.translatable("imt.imttech.msg.relays_full", Math.round(ImtConfig.Relays.MAX_RELAYS)),
                    ImtMessagePayload.Level.WARNING);
            return;
        }
        player.setData(ModAttachments.RELAYS, data.with(new Relay(name, group, player.level().dimension(), pos, channel)));
    }

    /** Een groep voor de volgende stroomkast van deze speler: "Cabinet 1", "Cabinet 2"... */
    public static String nextCabinetGroup(ServerPlayer player) {
        ImtRelays data = player.getData(ModAttachments.RELAYS);
        String base = Component.translatable("screen.imttech.cabinet.group").getString();
        int number = 1;
        while (data.hasGroup(base + " " + number)) {
            number++;
        }
        return base + " " + number;
    }

    /**
     * Ruimt relais op die er niet meer staan, of die van iemand anders zijn.
     *
     * forget() hieronder vangt het slopen zelf op, maar niet alles: wie op dat moment uitgelogd
     * was, houdt zijn relais, en kastjes die al weg waren voordat dit bestond staan er ook nog
     * in. Daarom kijken we af en toe na of het kastje er echt nog staat. Alleen in stukken
     * wereld die geladen zijn: wat we niet kunnen zien, laten we met rust.
     *
     * Sinds 13 oktober ook: een relais van iemand anders gaat eruit (dat kon je vroeger aanmelden), en
     * een relais zonder eigenaar (van vóór 13 oktober) wordt van jou, omdat jij het in je lijst had.
     */
    public static void pruneGhosts(ServerPlayer player) {
        ImtRelays data = player.getData(ModAttachments.RELAYS);
        ServerLevel level = player.serverLevel();
        for (int i = data.relays().size() - 1; i >= 0; i--) {
            Relay relay = data.relays().get(i);
            if (relay.dimension() == level.dimension()
                    && level.hasChunkAt(relay.pos())
                    && (!isSwitchable(level.getBlockState(relay.pos()))
                            || relay.channel() < 0 && otherOwner(player, level, relay.pos()) != null)) {
                data = data.without(i);
            }
        }
        if (data != player.getData(ModAttachments.RELAYS)) {
            player.setData(ModAttachments.RELAYS, data);
        }
    }

    /**
     * Staat hier iets dat I.M.T kan schakelen? Een relais, maar ook een laserzender of
     * een schildkoepel: die meld je op dezelfde manier aan.
     */
    public static boolean isSwitchable(BlockState state) {
        return state.getBlock() instanceof RelayBlock || state.getBlock() instanceof ImtSwitchable;
    }

    /**
     * Het blok is weg (gesloopt, opgeblazen, weggeduwd). Dan hoort het ook uit de lijst van
     * iedereen die het had aangemeld: anders blijft zijn naamplaatje in de lucht hangen.
     */
    public static void forget(ServerLevel level, BlockPos pos) {
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            ImtRelays data = player.getData(ModAttachments.RELAYS);
            int index = data.indexAt(level.dimension(), pos);
            if (index >= 0) {
                player.setData(ModAttachments.RELAYS, data.without(index));
            }
        }
    }

    /**
     * Het blok op {@code from} is weg, maar hoort bij een groter geheel dat er nog staat (een laserpoort van meer zenders,
     * hoofdstuk 39): de regels van iedereen die {@code from} in zijn lijst had, wijzen voortaan naar {@code to} (met
     * dezelfde naam en groep).
     */
    public static void move(ServerLevel level, BlockPos from, BlockPos to) {
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            ImtRelays data = player.getData(ModAttachments.RELAYS);
            int index = data.indexAt(level.dimension(), from);
            if (index < 0) {
                continue;
            }
            Relay old = data.get(index);
            Relay moved = new Relay(old.name(), old.group(), old.dimension(), to.immutable(), old.channel());
            // Stond {@code to} er zelf ook al in (twee poorten die samengingen), dan is één regel genoeg.
            player.setData(ModAttachments.RELAYS, data.indexAt(level.dimension(), to) >= 0
                    ? data.without(index) : data.replace(index, moved));
        }
    }

    /**
     * Rechtsklikken op een relais: het scherm openen waarin je naam en groep instelt. Daar heb je je bril
     * niet voor nodig (13 oktober): je staat er toch naast. Alleen de eigenaar: een ander hoort van wie
     * het is.
     */
    public static void openEditor(ServerPlayer player, BlockPos pos) {
        String other = otherOwner(player, player.serverLevel(), pos);
        if (other != null) {
            tell(player, Component.translatable("imt.imttech.msg.relay_not_yours", other), ImtMessagePayload.Level.WARNING);
            return;
        }
        ImtRelays data = player.getData(ModAttachments.RELAYS);
        int index = data.indexAt(player.level().dimension(), pos);
        if (index < 0) {
            // Van jou, maar (nog) niet in je lijst (je haalde het eruit, of het is van vóór 13 oktober).
            register(player, pos);
            index = player.getData(ModAttachments.RELAYS).indexAt(player.level().dimension(), pos);
        }
        if (index >= 0) {
            ServerLevel level = player.serverLevel();
            int network = !needsNetwork(level, pos) ? RelayEditPayload.NO_NEED
                    : offline(level, pos) ? RelayEditPayload.OFFLINE : RelayEditPayload.ONLINE;
            ModNetwork.sendTo(player, new RelayEditPayload(index, network));
        }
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
     * Een bericht van het scherm (of van een spraakcommando) uitvoeren.
     *
     * Wat alleen je eigen lijst verandert (naam, groep, groepen, weghalen), mag zonder bril: je stond bij
     * het relais toen je het scherm opende (13 oktober: "relays renamen zonder bril"), of je zit aan de
     * Security OS-desktop (14 oktober: "groepen configureer je in de desktop"). Op afstand schakelen kan alleen
     * met je bril op; zonder bril alleen het relais waar je naast staat.
     */
    public static void handleAction(ServerPlayer player, RelayActionPayload payload) {
        ItemStack glasses = ImtServer.authorizedGlasses(player);
        ImtRelays data = player.getData(ModAttachments.RELAYS);
        switch (payload.op()) {
            case RENAME -> rename(player, data, payload);
            case REMOVE -> {
                Relay relay = data.get(payload.index());
                if (relay != null) {
                    player.setData(ModAttachments.RELAYS, data.without(payload.index()));
                    tell(player, Component.translatable("imt.imttech.msg.relay_removed", relay.name()),
                            ImtMessagePayload.Level.SETTING);
                }
            }
            case SWITCH -> {
                // Hoofdstuk 106: van op afstand schakelen gaat via je datacenter. Zonder datacenter (of als het niet
                // draait) schakel je alleen wat vlak bij je staat, zoals zonder bril.
                // Hoofdstuk 112: de eigen knop van een relais zonder netwerk (je staat ernaast) werkt altijd, ook met je
                // bril op: dat is niet "van op afstand". (Gevonden door de nalezing.)
                if (glasses != null && DatacenterGlasses.linked(player) && !ownButton(player, data, payload)) {
                    switchRelays(player, glasses, data, payload);
                } else {
                    switchNearby(player, data, payload);
                }
            }
            case INVERT -> invert(player, glasses, data.get(payload.index()));
            case GROUP_CREATE -> createGroup(player, data, payload.name(), payload.text());
            case GROUP_PARENT -> setParent(player, data, payload.name(), payload.text());
            case GROUP_RENAME -> renameGroup(player, data, payload.name(), payload.text());
            case GROUP_DELETE -> deleteGroup(player, data, payload.name());
        }
    }

    private static void rename(ServerPlayer player, ImtRelays data, RelayActionPayload payload) {
        Relay relay = data.get(payload.index());
        if (relay == null || keepOwn(player, List.of(relay)).isEmpty()) {
            return;
        }
        String name = clean(payload.name(), Math.round(ImtConfig.Relays.MAX_NAME), relay.name());
        // De groep kies je uit je groepen; een nieuwe (die er net nog niet was) mag, als je er nog plek voor hebt.
        String group = clean(payload.text(), Math.round(ImtConfig.Relays.MAX_NAME), "");
        if (!group.isEmpty() && !data.hasGroup(group) && groupsFull(player, data)) {
            group = relay.group();
        }
        group = data.spelling(group);
        player.setData(ModAttachments.RELAYS, data.replace(payload.index(), relay.withName(name).withGroup(group)));
        tell(player, group.isEmpty()
                        ? Component.translatable("imt.imttech.msg.relay_named_ungrouped", name)
                        : Component.translatable("imt.imttech.msg.relay_named", name, group),
                ImtMessagePayload.Level.SETTING);
    }

    // ================================================================ Omkeren (13 oktober)

    /**
     * De knop "invert": het relais geeft voortaan redstone als het UIT staat, en niets als het aan staat.
     * Alleen de eigenaar, en alleen als hij erbij staat of zijn bril op heeft.
     */
    private static void invert(ServerPlayer player, @Nullable ItemStack glasses, @Nullable Relay relay) {
        MinecraftServer server = player.getServer();
        ServerLevel level = relay == null || server == null ? null : server.getLevel(relay.dimension());
        if (level == null || relay.channel() >= 0 || withoutDrillBase(player, keepOwn(player, List.of(relay))).isEmpty()) {
            return;
        }
        if (glasses == null && !nearby(player, relay)) {
            tell(player, Component.translatable("imt.imttech.msg.relay_too_far"), ImtMessagePayload.Level.WARNING);
            return;
        }
        if (!level.hasChunkAt(relay.pos())) {
            level.getChunk(relay.pos());
        }
        BlockState state = level.getBlockState(relay.pos());
        if (!(state.getBlock() instanceof RelayBlock)) {
            return; // een koepel of torentje geeft geen redstone: daar valt niets om te keren
        }
        boolean inverted = !state.getValue(RelayBlock.INVERTED);
        level.setBlock(relay.pos(), state.setValue(RelayBlock.INVERTED, inverted), Block.UPDATE_ALL);
        level.playSound(null, relay.pos(), SoundEvents.COMPARATOR_CLICK, SoundSource.BLOCKS, 0.5f, inverted ? 0.55f : 0.5f);
        tell(player, Component.translatable(inverted ? "imt.imttech.msg.relay_inverted" : "imt.imttech.msg.relay_not_inverted",
                relay.name()), ImtMessagePayload.Level.SETTING);
    }

    // ================================================================ Groepen in groepen (14 oktober)

    /** Heeft deze speler al zoveel groepen als mag? Dan zegt I.M.T het. */
    private static boolean groupsFull(ServerPlayer player, ImtRelays data) {
        int max = Math.round(ImtConfig.Relays.MAX_GROUPS);
        if (data.groups().size() < max) {
            return false;
        }
        tell(player, Component.translatable("imt.imttech.msg.groups_full", max), ImtMessagePayload.Level.WARNING);
        return true;
    }

    /** Een nieuwe, lege groep (zoals "base"), in {@code parent} ("" = bovenaan). */
    private static void createGroup(ServerPlayer player, ImtRelays data, String typed, String parent) {
        String group = clean(typed, Math.round(ImtConfig.Relays.MAX_NAME), "");
        if (group.isEmpty()) {
            return;
        }
        if (data.hasGroup(group)) {
            tell(player, Component.translatable("imt.imttech.msg.group_exists", data.spelling(group)), ImtMessagePayload.Level.WARNING);
            return;
        }
        if (groupsFull(player, data)) {
            return;
        }
        player.setData(ModAttachments.RELAYS, data.withGroup(group, parent));
        tell(player, data.hasGroup(parent)
                        ? Component.translatable("imt.imttech.msg.group_created_in", group, data.spelling(parent))
                        : Component.translatable("imt.imttech.msg.group_created", group),
                ImtMessagePayload.Level.SETTING);
    }

    /**
     * "{@code group} zit voortaan in {@code parent}" ("" = bovenaan). Een groep zit maar in één groep, dus hij
     * verhuist. Een rondje ("base" in "temp" terwijl "temp" al in "base" zit) weigeren we.
     */
    private static void setParent(ServerPlayer player, ImtRelays data, String group, String parent) {
        if (!data.hasGroup(group) || !parent.isEmpty() && !data.hasGroup(parent) || data.parentOf(group).equalsIgnoreCase(parent)) {
            return;
        }
        if (data.wouldLoop(group, parent)) {
            tell(player, Component.translatable("imt.imttech.msg.group_loop", data.spelling(group), data.spelling(parent)),
                    ImtMessagePayload.Level.WARNING);
            return;
        }
        player.setData(ModAttachments.RELAYS, data.withParent(group, parent));
        tell(player, parent.isEmpty()
                        ? Component.translatable("imt.imttech.msg.group_moved_top", data.spelling(group))
                        : Component.translatable("imt.imttech.msg.group_moved", data.spelling(group), data.spelling(parent)),
                ImtMessagePayload.Level.SETTING);
    }

    /** Een groep een andere naam geven. De relais en groepen erin gaan mee. */
    private static void renameGroup(ServerPlayer player, ImtRelays data, String group, String typed) {
        String fresh = clean(typed, Math.round(ImtConfig.Relays.MAX_NAME), "");
        if (!data.hasGroup(group) || fresh.isEmpty() || fresh.equals(data.spelling(group))) {
            return;
        }
        if (data.hasGroup(fresh) && !fresh.equalsIgnoreCase(group)) {
            tell(player, Component.translatable("imt.imttech.msg.group_exists", data.spelling(fresh)), ImtMessagePayload.Level.WARNING);
            return;
        }
        String old = data.spelling(group);
        player.setData(ModAttachments.RELAYS, data.renameGroup(group, fresh));
        tell(player, Component.translatable("imt.imttech.msg.group_renamed", old, fresh), ImtMessagePayload.Level.SETTING);
    }

    /** Gooit een groep weg. Wat erin zat, schuift een laag omhoog; de relais zelf blijven. */
    private static void deleteGroup(ServerPlayer player, ImtRelays data, String group) {
        if (!data.hasGroup(group)) {
            return;
        }
        String parent = data.parentOf(group);
        player.setData(ModAttachments.RELAYS, data.withoutGroup(group));
        tell(player, parent.isEmpty()
                        ? Component.translatable("imt.imttech.msg.group_deleted", data.spelling(group))
                        : Component.translatable("imt.imttech.msg.group_deleted_into", data.spelling(group), data.spelling(parent)),
                ImtMessagePayload.Level.SETTING);
    }

    /**
     * Schakelt één relais (als index >= 0) of alles wat bij de naam/groep past. Alleen je eigen relais.
     * Elke schakeling kost een beetje energie.
     */
    private static void switchRelays(ServerPlayer player, ItemStack glasses, ImtRelays data, RelayActionPayload payload) {
        List<Relay> found = payload.index() >= 0
                ? (data.get(payload.index()) == null ? List.<Relay>of() : List.of(data.get(payload.index())))
                : payload.index() == RelayActionPayload.GROUP_ONLY ? data.inGroup(payload.name()) : data.find(payload.name());
        List<Relay> targets = withNetwork(player, withoutDrillBase(player, keepOwn(player, found)));
        if (targets.isEmpty() && !found.isEmpty()) {
            return; // alleen relais van een ander, zonder netwerk, of van je basis tijdens een oefening: dat zeiden we al
        }
        if (targets.isEmpty()) {
            ImtServer.send(player, Component.translatable("imt.imttech.msg.relay_unknown", payload.name()),
                    ImtMessagePayload.Level.WARNING);
            return;
        }
        // Hoofdstuk 106: een opdracht van op afstand gaat via je datacenter. Is het bezig, dan gebeurt er niets.
        if (!DatacenterGlasses.ready(player, DatacenterGlasses.Kind.ORDER)) {
            return;
        }
        if (!ImtData.tryUseEnergy(glasses, ImtConfig.Relays.COST * targets.size())) {
            ImtServer.send(player, Component.translatable("imt.imttech.msg.not_enough_energy",
                    com.senne.imttech.config.Numbers.amount(player, ImtConfig.Relays.COST * targets.size())), ImtMessagePayload.Level.WARNING);
            return;
        }
        DatacenterGlasses.started(player, DatacenterGlasses.Kind.ORDER);
        MinecraftServer server = player.getServer();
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
            ImtServer.send(player, Component.translatable("imt.imttech.msg.relay_switched", what,
                    Component.translatable("imt.imttech.relay.op." + payload.relayOp().name().toLowerCase(java.util.Locale.ROOT))),
                    ImtMessagePayload.Level.INFO);
        }
        if (missing > 0) {
            ImtServer.send(player, Component.translatable("imt.imttech.msg.relay_missing", missing),
                    ImtMessagePayload.Level.WARNING);
        }
    }

    /**
     * Is dit de eigen knop van één relais dat geen netwerk heeft, terwijl je ernaast staat? Dan schakelt het zoals zonder
     * bril (zie {@link #switchNearby}): een relais zonder netwerk bereik je niet van op afstand, maar wel met je hand.
     */
    private static boolean ownButton(ServerPlayer player, ImtRelays data, RelayActionPayload payload) {
        Relay relay = data.get(payload.index());
        MinecraftServer server = player.getServer();
        ServerLevel level = relay == null || server == null ? null : server.getLevel(relay.dimension());
        return level != null && relay.channel() < 0 && nearby(player, relay) && offline(level, relay.pos());
    }

    /**
     * Zonder bril: alleen het ene relais waar je naast staat (de knop "test" in zijn scherm), en gratis.
     * Alleen je eigen relais.
     */
    private static void switchNearby(ServerPlayer player, ImtRelays data, RelayActionPayload payload) {
        Relay relay = data.get(payload.index());
        MinecraftServer server = player.getServer();
        if (relay == null || server == null) {
            return;
        }
        if (!nearby(player, relay)) {
            // Hoofdstuk 106: met je bril op maar zonder datacenter: zeg dat (in plaats van alleen "te ver").
            if (ImtData.isOperational(player) && !DatacenterGlasses.requireLink(player)) {
                return;
            }
            tell(player, Component.translatable("imt.imttech.msg.relay_too_far"), ImtMessagePayload.Level.WARNING);
            return;
        }
        if (!withoutDrillBase(player, keepOwn(player, List.of(relay))).isEmpty()) {
            apply(server, relay, payload.relayOp(), true); // je staat ernaast: dat werkt ook zonder netwerk (hoofdstuk 112)
        }
    }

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
        return apply(server, relay, op, false);
    }

    /** Zoals hierboven; {@code local} = je staat ernaast (de knop Pulse in zijn scherm): dat werkt ook zonder netwerk. */
    private static boolean apply(MinecraftServer server, Relay relay, Op op, boolean local) {
        ServerLevel level = server == null ? null : server.getLevel(relay.dimension());
        if (level == null) {
            return false;
        }
        return switchAt(level, relay.pos(), relay.channel(), op, Math.round(ImtConfig.Relays.PULSE_TICKS), local);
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

    /** Is het apparaat echt van stand veranderd? Dan krijgt de server van die plek het te horen. */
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

    /** Staat de speler bij dit relais (zelfde wereld, binnen REACH blokken)? */
    private static boolean nearby(ServerPlayer player, Relay relay) {
        return player.level().dimension() == relay.dimension()
                && player.distanceToSqr(relay.pos().getCenter()) <= REACH * REACH;
    }

    /**
     * Iets zeggen tegen de speler. Met je bril op zegt I.M.T het (in je HUD); zonder bril zie je
     * het even boven je hotbar, anders merk je niet dat het gelukt is.
     *
     * Hoofdstuk 139 (jouw wens: "al de dingen die je aanpast op de core zoals 'relay saved in group' dat moet je niet
     * zeggen"): de bevestiging van wat je zelf instelt (een relais hernoemen, weghalen of omkeren; een groep maken,
     * verplaatsen, hernoemen of weggooien) is van de soort SETTING: wel in je HUD, niet voorgelezen. Wat niet lukt (een
     * waarschuwing) en wat je bril zelf doet (schakelen, een nieuw relais aanmelden) leest ze nog voor.
     */
    private static void tell(ServerPlayer player, Component message, ImtMessagePayload.Level level) {
        lastTold = level;
        if (ImtServer.authorizedGlasses(player) != null) {
            ImtServer.send(player, message, level);
        } else {
            player.displayClientMessage(message, true);
        }
    }

    /** Voor de tests: de soort van het laatste bericht van {@link #tell} (null = nog geen). */
    private static ImtMessagePayload.@Nullable Level lastTold;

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
