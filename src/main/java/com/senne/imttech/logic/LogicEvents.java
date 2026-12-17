package com.senne.imttech.logic;

import com.senne.imttech.logic.program.Op;
import com.senne.imttech.registry.ModSounds;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.SecurityCores;
import com.senne.imttech.security.os.EventLog;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

/**
 * Hier komt binnen wat er in de wereld gebeurt en een diagram kan starten: een kaart tegen een
 * keycardlezer, een code op een codepaneel, (hoofdstuk 38) een netwerkknop of -hendel. We kijken bij
 * welke beveiligingskern het hoort, of zijn server draait, en geven het dan door.
 */
public final class LogicEvents {
    private LogicEvents() {}

    /** Zo lang (ticks) moet een speler wachten voor hij dezelfde lezer of hetzelfde paneel weer gebruikt. */
    private static final int COOLDOWN = 10;
    private static final Map<UUID, Long> LAST_USE = new HashMap<>();

    /**
     * Iemand houdt een kaart tegen een keycardlezer. {@code card} is null bij een lege kaart. Ook
     * ongeldige kaarten (van een ander netwerk, geblokkeerd) gaan naar de server: het diagram beslist
     * wat ermee gebeurt.
     */
    public static void keycard(ServerLevel level, BlockPos reader, ServerPlayer player, @Nullable KeycardData card) {
        if (!(level.getBlockEntity(reader) instanceof InputDeviceBlockEntity device) || tooSoon(level, player)
                || com.senne.imttech.weapons.Emp.deadDevice(level, reader, player)
                || com.senne.imttech.lan.DevicePower.dead(level, reader, player)) {
            return;
        }
        com.senne.imttech.scanner.Skim.capture(level, reader, card);
        List<Listener> listeners = listenersFor(level, reader, player);
        if (listeners.isEmpty()) {
            return;
        }
        readEffects(level, reader);
        for (Listener listener : listeners) {
            SecurityCoreBlockEntity core = listener.core();
            // Tijdens een oefening (hoofdstuk 27) werken de kaarten die de trainee bij het begin al had niet: een indringer
            // heeft ze ook niet. Een kaart die hij onderweg vond of stal, wel.
            boolean fromBefore = card != null && com.senne.imttech.training.Training.isCardFromBefore(listener.level(),
                    core.getBlockPos(), player.getUUID(), card.number());
            // Hoofdstuk 158: elke kern kijkt met zijn eigen kaarten (een geforwarde lezer: de kaarten van de kern die hem kreeg).
            boolean valid = core.logic().isValid(core, card) && !fromBefore;
            // De groepen staan in de kern (25 oktober). Een ongeldige kaart zit nergens in.
            LogicStore.Card listed = valid ? core.logic().card(card.number()) : null;
            read(listener, reader, device, player, card, valid, listed == null ? List.of() : listed.groups());
        }
    }

    /**
     * Een gehackte keycardlezer (hoofdstuk 12): de Bypass Kit laat hem een nagemaakte kaart lezen. Die is
     * geldig, zit in de groep die de hacker koos (25 oktober; "" = in geen groep), heeft een verzonnen
     * nummer dat niet op jouw lijst staat en geen naam. Verder gaat alles zoals bij een echte kaart: het
     * logboek, het lampje en je diagram. (In het logboek zie je zo een nummer dat je in de app Keycards
     * niet terugvindt.)
     */
    public static void forgedKeycard(ServerLevel level, BlockPos reader, ServerPlayer player, String group) {
        if (!(level.getBlockEntity(reader) instanceof InputDeviceBlockEntity device)
                || com.senne.imttech.weapons.Emp.deadDevice(level, reader, player)
                || com.senne.imttech.lan.DevicePower.dead(level, reader, player)) {
            return;
        }
        List<Listener> listeners = listenersFor(level, reader, player);
        if (listeners.isEmpty()) {
            return;
        }
        readEffects(level, reader);
        for (Listener listener : listeners) {
            SecurityCoreBlockEntity core = listener.core();
            KeycardData card = KeycardData.forCore(core, fakeNumber(listener.level(), core), 1, "");
            String own = core.logic().spelling(group);
            read(listener, reader, device, player, card, true, own == null ? List.of() : List.of(own));
        }
    }

    /**
     * De lezer heeft een kaart gelezen: oranje lampje, een regel in het logboek ("Someone used card #1001 (security, lab)
     * at Lab door"), en de server aan het werk. {@code groups} zijn de groepen waar de kaart zelf in zit.
     *
     * Wie de kaart vasthoudt, weet de lezer niet (hoofdstuk 115). Jouw wens: "bij een keycard reader mag er niet gelogt
     * worden wie die card gebruikt, ook mag je niet kunnen checken op een speler". Dus geen naam in het logboek, en in je
     * diagram geen player.name, player.trusted of player.owner: zo werkt een gestolen kaart echt. Alleen wie er stond (zijn
     * UUID) gaat mee, zodat de beveiliging op hem kan jagen als je diagram alarm() zegt (zie LogicRunner.alarm); die UUID
     * komt nergens in het logboek, in een bericht of in je diagram.
     */
    private static void read(Listener listener, BlockPos reader, InputDeviceBlockEntity device, ServerPlayer player,
                             @Nullable KeycardData card, boolean valid, List<String> groups) {
        SecurityCoreBlockEntity core = listener.core();
        String name = listener.name(device);
        String what = card == null ? "a blank card"
                : "card #" + card.number() + " (" + (!valid ? "not valid here" : groups.isEmpty() ? "no group" : String.join(", ", groups)) + ")";
        // Hoofdstuk 140: de lezer en de groepen van de kaart gaan mee (sorteren en zoeken in Logs); nooit wie het was.
        core.logEvent(EventLog.Type.ENTRY, "Someone used " + what + " at " + name, name, groups);
        // Geen naam (""), niet vertrouwd en geen eigenaar (false): de server weet het niet.
        LogicRunner.fire(listener.level(), core, Op.KEYCARD, name, new LogicRunner.Context(Op.KEYCARD, name,
                reader.immutable(), player.getUUID(), "", false, false, card, valid, "", null, groups)
                .withSourceDim(listener.sourceDim()));
    }

    /**
     * Hoofdstuk 144: een vinger- of oogscanner heeft iemand gescand. {@code asName} is wie de scanner denkt dat het is (bij
     * een nagemaakte vingerafdruk of oog is dat iemand anders dan wie er staat). Staat die naam in de lijst van de scanner,
     * dan is het een geldige "kaart" (je diagram zegt gewoon {@code when keycard("naam")} en {@code card.valid}); anders is
     * het een ongeldige. In het logboek staat wel wie de scanner dacht te zien.
     */
    public static boolean scan(ServerLevel level, BlockPos reader, ServerPlayer player, String asName, boolean matched, String what) {
        if (!(level.getBlockEntity(reader) instanceof InputDeviceBlockEntity device) || tooSoon(level, player)
                || com.senne.imttech.weapons.Emp.deadDevice(level, reader, player)
                || com.senne.imttech.lan.DevicePower.dead(level, reader, player)) {
            return false;
        }
        List<Listener> listeners = listenersFor(level, reader, player);
        if (listeners.isEmpty()) {
            return false;
        }
        readEffects(level, reader);
        for (Listener listener : listeners) {
            SecurityCoreBlockEntity core = listener.core();
            String name = listener.name(device);
            KeycardData card = matched ? KeycardData.forCore(core, fakeNumber(listener.level(), core), 1, asName) : null;
            core.logEvent(EventLog.Type.ENTRY, asName + " " + what + " at " + name + (matched ? ": accepted" : ": refused"), name,
                    List.of());
            LogicRunner.fire(listener.level(), core, Op.KEYCARD, name, new LogicRunner.Context(Op.KEYCARD, name,
                    reader.immutable(), player.getUUID(), "", false, false, card, matched, "", null, List.of())
                    .withSourceDim(listener.sourceDim()));
        }
        return true;
    }

    /** De lezer zelf: oranje lampje, het witte vakje naar de kern en een piepje. Eén keer, hoeveel kernen er ook luisteren. */
    private static void readEffects(ServerLevel level, BlockPos reader) {
        InputDeviceBlock.flash(level, reader, InputLight.BUSY);
        com.senne.imttech.lan.CableTraffic.signal(level, reader, true); // het witte vakje naar de kern
        level.playSound(null, reader, ModSounds.IMT_BLIP.get(), SoundSource.BLOCKS, 0.5f, 1.4f);
    }

    /** Een kaartnummer dat niet op de lijst van dit netwerk staat (#2000 tot #9999). */
    private static int fakeNumber(ServerLevel level, SecurityCoreBlockEntity core) {
        for (int attempt = 0; attempt < 100; attempt++) {
            int number = 2000 + level.random.nextInt(8000);
            if (core.logic().cards().stream().noneMatch(card -> card.number() == number)) {
                return number;
            }
        }
        return 9999;
    }

    /**
     * Een mislukte hack (hoofdstuk 12): het lampje wordt rood en het alarm gaat af, net alsof je diagram
     * {@code alarm("Someone is tampering with Lab door")} zei: een rode regel in het logboek (met de
     * naam van de hacker erachter), I.M.T waarschuwt de eigenaar, en de beveiliging jaagt op hem.
     */
    public static void tampered(ServerLevel level, BlockPos device, ServerPlayer player) {
        String name = level.getBlockEntity(device) instanceof InputDeviceBlockEntity input ? input.name() : "a reader";
        InputDeviceBlock.flash(level, device, InputLight.DENIED);
        level.playSound(null, device, ModSounds.IMT_DENIED.get(), SoundSource.BLOCKS, 0.8f, 0.8f);
        SecurityCoreBlockEntity core = SecurityCores.deviceCore(level, device);
        // Hoofdstuk 162: een kern zonder stroom hoort niets: het lampje wordt rood, maar geen alarm, geen bel, geen jacht.
        if (core == null || !core.isOnline()) {
            return;
        }
        Op trigger = level.getBlockState(device).getBlock() instanceof InputDeviceBlock input ? input.trigger() : Op.KEYCARD;
        LogicRunner.alarm(level, core, new LogicRunner.Context(trigger, name, device.immutable(), player.getUUID(),
                player.getGameProfile().getName(), SecurityCores.isFriend(level, core, player),
                isOwner(level, core, player), null, false, ""), "Someone is tampering with " + name);
    }

    /**
     * Een mislukte hack van een laserzender (hoofdstuk 33: de verkeerde draad, of te laat). Hoort hij bij een
     * beveiligingskern, dan gaat het alarm af zoals bij een lezer: "Someone is tampering with a laser gate at 12 64 -30"
     * (met de naam van de hacker erachter), I.M.T waarschuwt de eigenaar en de beveiliging jaagt op hem. Hoort hij nergens
     * bij, dan is er niemand om te waarschuwen: alleen het geluid.
     */
    public static void tamperedLaser(ServerLevel level, BlockPos emitter, ServerPlayer player) {
        level.playSound(null, emitter, ModSounds.IMT_DENIED.get(), SoundSource.BLOCKS, 0.8f, 0.8f);
        SecurityCoreBlockEntity core = SecurityCores.deviceCore(level, emitter);
        if (core == null || !core.isOnline()) {
            return; // hoofdstuk 162: een kern zonder stroom hoort niets
        }
        String name = "a laser gate at " + emitter.getX() + " " + emitter.getY() + " " + emitter.getZ();
        LogicRunner.alarm(level, core, new LogicRunner.Context(Op.TURNED_OFF, "Laser gate", emitter.immutable(), player.getUUID(),
                player.getGameProfile().getName(), SecurityCores.isFriend(level, core, player),
                isOwner(level, core, player), null, false, ""), "Someone is tampering with " + name);
    }

    /**
     * Iemand typte een code op een codepaneel. We controleren dat het echt een code is (alleen
     * cijfers), dat hij er dichtbij staat, en geven hem door. In het logboek komt NIET welke code:
     * wie je logboek leest (een hacker) moet de code niet zomaar kunnen zien.
     */
    public static void codePanel(ServerLevel level, BlockPos panel, ServerPlayer player, String code) {
        if (!(level.getBlockEntity(panel) instanceof InputDeviceBlockEntity device)
                || !(level.getBlockState(panel).getBlock() instanceof CodePanelBlock)
                || !CodePanelBlock.isValidCode(code)
                || player.distanceToSqr(panel.getCenter()) > CodePanelBlock.REACH * CodePanelBlock.REACH
                || tooSoon(level, player)
                || com.senne.imttech.weapons.Emp.deadDevice(level, panel, player)
                || com.senne.imttech.lan.DevicePower.dead(level, panel, player)) {
            return;
        }
        enterAll(level, panel, device, player, code);
    }

    /**
     * Een gekraakte code (hoofdstuk 12): de Bypass Kit typt hem in op het paneel. Verder precies alsof
     * de speler hem zelf intypte: dezelfde regel in het logboek ("Someone entered a code at ..."), en je
     * diagram beslist.
     */
    public static void crackedCode(ServerLevel level, BlockPos panel, ServerPlayer player, String code) {
        if (!(level.getBlockEntity(panel) instanceof InputDeviceBlockEntity device)
                || !(level.getBlockState(panel).getBlock() instanceof CodePanelBlock)
                || !CodePanelBlock.isValidCode(code)
                || com.senne.imttech.weapons.Emp.deadDevice(level, panel, player)
                || com.senne.imttech.lan.DevicePower.dead(level, panel, player)) {
            return;
        }
        enterAll(level, panel, device, player, code);
    }

    /** Een code naar elke kern die op dit paneel luistert (hoofdstuk 158: ook die waar het naartoe geforward wordt). */
    private static void enterAll(ServerLevel level, BlockPos panel, InputDeviceBlockEntity device, ServerPlayer player, String code) {
        List<Listener> listeners = listenersFor(level, panel, player);
        if (listeners.isEmpty()) {
            return;
        }
        InputDeviceBlock.flash(level, panel, InputLight.BUSY);
        com.senne.imttech.lan.CableTraffic.signal(level, panel, true);
        level.playSound(null, panel, ModSounds.IMT_BLIP.get(), SoundSource.BLOCKS, 0.5f, 1.4f);
        for (Listener listener : listeners) {
            enter(listener, panel, device, player, code);
        }
    }

    /**
     * Iemand drukte op een netwerkknop (hoofdstuk 38): een regel in het logboek ("Senne pressed Doorbell") en de server
     * aan het werk ({@code when button("Doorbell"):}). Zonder stroom, netwerkkabel of draaiende server hoort de speler
     * waarom er niets gebeurt. (Geen wachttijd zoals bij een lezer: de knop blijft zelf even ingedrukt.)
     */
    public static void button(ServerLevel level, BlockPos button, ServerPlayer player) {
        if (!(level.getBlockEntity(button) instanceof InputDeviceBlockEntity device)
                || com.senne.imttech.weapons.Emp.deadDevice(level, button, player)
                || com.senne.imttech.lan.DevicePower.dead(level, button, player)) {
            return;
        }
        List<Listener> listeners = listenersFor(level, button, player);
        if (listeners.isEmpty()) {
            return;
        }
        com.senne.imttech.lan.CableTraffic.signal(level, button, true);
        for (Listener listener : listeners) {
            SecurityCoreBlockEntity core = listener.core();
            String name = listener.name(device);
            core.logEvent(EventLog.Type.ENTRY, player.getGameProfile().getName() + " pressed " + name, name, java.util.List.of());
            LogicRunner.fire(listener.level(), core, Op.BUTTON, name, new LogicRunner.Context(Op.BUTTON, name,
                    button.immutable(), player.getUUID(), player.getGameProfile().getName(),
                    SecurityCores.isFriend(listener.level(), core, player), isOwner(listener.level(), core, player), null, false, "")
                    .withSourceDim(listener.sourceDim()));
        }
    }

    /**
     * Iemand zette een netwerkhendel om (hoofdstuk 38): een regel in het logboek ("Senne switched Night mode on") en de
     * server aan het werk ({@code when lever("Night mode"):}, met {@code lever.on}). Elke keer omzetten telt (geen
     * wachttijd), anders wist de server niet meer hoe de hendel staat.
     */
    public static void lever(ServerLevel level, BlockPos lever, ServerPlayer player, boolean on) {
        if (!(level.getBlockEntity(lever) instanceof InputDeviceBlockEntity device)
                || com.senne.imttech.weapons.Emp.deadDevice(level, lever, player)
                || com.senne.imttech.lan.DevicePower.dead(level, lever, player)) {
            return;
        }
        List<Listener> listeners = listenersFor(level, lever, player);
        if (listeners.isEmpty()) {
            return;
        }
        com.senne.imttech.lan.CableTraffic.signal(level, lever, true);
        for (Listener listener : listeners) {
            SecurityCoreBlockEntity core = listener.core();
            String name = listener.name(device);
            core.logEvent(EventLog.Type.ENTRY, player.getGameProfile().getName() + " switched " + name + (on ? " on" : " off"),
                    name, java.util.List.of());
            LogicRunner.fire(listener.level(), core, Op.LEVER, name, new LogicRunner.Context(Op.LEVER, name,
                    lever.immutable(), player.getUUID(), player.getGameProfile().getName(),
                    SecurityCores.isFriend(listener.level(), core, player), isOwner(listener.level(), core, player), null, false,
                    "", null, List.of(), on).withSourceDim(listener.sourceDim()));
        }
    }

    /**
     * Er is een code ingetypt: oranje lampje, een regel in het logboek (zonder de code), en de server aan het werk.
     *
     * Wie de code intikte, weet het paneel niet (hoofdstuk 139, jouw wens: "als je een code ingeeft mag je niet kunnen cheken wie die ingeeft
     * want dit haald het hele nut van een code weg als je gewoon weet wie het deed"). Net als bij een kaart (zie {@link #read}):
     * geen naam in het logboek ("Someone entered a code at Front door"), en in je diagram geen player.name. Zo werkt een
     * afgekeken of gekraakte code net zo goed als die van de eigenaar. Alleen wie er stond (zijn UUID) gaat mee, zodat de
     * beveiliging op hem kan jagen als je diagram alarm() zegt; een vriend van de kern is nooit een indringer.
     */
    private static void enter(Listener listener, BlockPos panel, InputDeviceBlockEntity device, ServerPlayer player, String code) {
        SecurityCoreBlockEntity core = listener.core();
        ServerLevel level = listener.level();
        String name = listener.name(device);
        core.logEvent(EventLog.Type.ENTRY, "Someone entered a code at " + name, name, java.util.List.of());
        // De autorisatiecode (hoofdstuk 49): de vorige code komt altijd in het logboek, ook als hij nog mag.
        SecurityCoreBlockEntity.AuthCheck auth = core.checkAuthCode(code);
        if (auth.old()) {
            core.logEvent(EventLog.Type.ENTRY, "Someone used the previous authorization code at " + name
                    + (auth.valid() ? " (still allowed)" : " (not allowed anymore)"), name, java.util.List.of());
        }
        // Geen naam (""), niet vertrouwd en geen eigenaar (false): de server weet het niet.
        LogicRunner.fire(level, core, Op.CODEPANEL, name, new LogicRunner.Context(Op.CODEPANEL, name,
                panel.immutable(), player.getUUID(), "", false, false, null, false, code)
                .withAuth(auth.valid(), auth.old(), core.authCode()).withSourceDim(listener.sourceDim()));
    }

    /**
     * Hoofdstuk 158: een kern die op een ingang luistert: zijn wereld, de kern, en (voor een kern waar de ingang naartoe
     * geforward wordt) de wereld van de ingang en de bijnaam die hij daar heeft.
     */
    record Listener(ServerLevel level, SecurityCoreBlockEntity core,
                    net.minecraft.resources.@Nullable ResourceKey<net.minecraft.world.level.Level> sourceDim, String alias) {
        /** De naam waaronder de diagrammen van deze kern de ingang kennen. */
        String name(InputDeviceBlockEntity device) {
            return alias.isEmpty() ? device.name() : alias;
        }
    }

    /**
     * Hoofdstuk 158: de kernen die op deze ingang luisteren: zijn eigen kern (als zijn server draait), en de kern waar hij
     * naartoe geforward wordt (als die forward werkt, die kern geladen is en zijn server draait), wat de eigen kern ook doet
     * (gevonden door de nalezing: een kern die alleen forwardt, heeft vaak zelf geen racks). Luistert er geen enkele, dan wordt
     * het lampje rood en hoort de speler waarom, zoals vroeger (zie {@link #serverFor}).
     */
    static List<Listener> listenersFor(ServerLevel level, BlockPos device, ServerPlayer player) {
        List<Listener> listeners = new java.util.ArrayList<>();
        SecurityCoreBlockEntity own = SecurityCores.deviceCore(level, device);
        if (own != null && LogicServer.stats(level, own).online()) {
            listeners.add(new Listener(level, own, null, ""));
        }
        net.minecraft.server.MinecraftServer server = level.getServer();
        com.senne.imttech.security.net.DeviceKey key = new com.senne.imttech.security.net.DeviceKey(level.dimension(), device, -1);
        net.minecraft.core.GlobalPos to = com.senne.imttech.security.net.Networks.forwardTarget(server, key);
        ServerLevel there = to == null ? null : server.getLevel(to.dimension());
        if (there != null && there.isLoaded(to.pos()) && there.getBlockEntity(to.pos()) instanceof SecurityCoreBlockEntity receiver
                && receiver != own && LogicServer.stats(there, receiver).online()) {
            var book = com.senne.imttech.security.net.NetworkBooks.get(server).book(receiver.systemId());
            listeners.add(new Listener(there, receiver, there == level ? null : level.dimension(),
                    book == null ? "" : book.foreignName(key)));
        }
        if (listeners.isEmpty()) {
            serverFor(level, device, player); // zegt waarom er niets gebeurt (rood lampje)
        }
        return listeners;
    }

    /**
     * De beveiligingskern waar deze lezer of dit paneel bij hoort (via zijn netwerkkabel, hoofdstuk 38), als zijn server
     * draait. Zo niet, dan wordt het lampje rood, hoort de speler waarom, en geven we null.
     */
    static @Nullable SecurityCoreBlockEntity serverFor(ServerLevel level, BlockPos device, ServerPlayer player) {
        SecurityCoreBlockEntity core = SecurityCores.deviceCore(level, device);
        String problem = core == null ? (com.senne.imttech.lan.LanGrid.required() ? "logic.imttech.input.no_cable"
                : "logic.imttech.input.no_network")
                : !LogicServer.stats(level, core).online() ? "logic.imttech.input.no_response" : null;
        if (problem == null) {
            return core;
        }
        InputDeviceBlock.flash(level, device, InputLight.DENIED);
        level.playSound(null, device, ModSounds.IMT_DENIED.get(), SoundSource.BLOCKS, 0.6f, 1.0f);
        player.displayClientMessage(Component.translatable(problem).withStyle(ChatFormatting.RED), true);
        return null;
    }

    /** Heeft deze speler net nog iets gebruikt? (Zo kun je een lezer niet honderd keer per seconde laten lezen.) */
    private static boolean tooSoon(ServerLevel level, ServerPlayer player) {
        long now = level.getGameTime();
        Long last = LAST_USE.get(player.getUUID());
        if (last != null && now - last < COOLDOWN && now >= last) {
            return true;
        }
        LAST_USE.put(player.getUUID(), now);
        return false;
    }

    public static void clear() {
        LAST_USE.clear();
    }

    /**
     * Is deze speler de eigenaar van de kern? Niet als hij de trainee is van een oefening bij die kern (hoofdstuk 27):
     * dan is hij voor zijn eigen basis een indringer. (Een diagram ziet dit sinds hoofdstuk 139 niet meer: player.owner
     * bestaat niet meer.)
     */
    static boolean isOwner(ServerLevel level, SecurityCoreBlockEntity core, ServerPlayer player) {
        return player.getUUID().equals(core.ownerId())
                && !com.senne.imttech.training.Training.isDrillTrainee(level, core.getBlockPos(), player.getUUID());
    }
}
