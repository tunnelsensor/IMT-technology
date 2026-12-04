package com.senne.imttech.bypass;

import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.logic.CodePanelBlock;
import com.senne.imttech.logic.InputDeviceBlockEntity;
import com.senne.imttech.logic.KeycardReaderBlock;
import com.senne.imttech.logic.LogicEvents;
import com.senne.imttech.logic.LogicServer;
import com.senne.imttech.logic.PanelCodes;
import com.senne.imttech.network.BypassPayload;
import com.senne.imttech.network.ModNetwork;
import com.senne.imttech.registry.ModDamageTypes;
import com.senne.imttech.registry.ModSounds;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.SecurityCores;
import com.senne.imttech.shield.LaserEmitterBlock;
import com.senne.imttech.shield.LaserEmitterBlockEntity;
import com.senne.imttech.shield.LaserEmitters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Hacken met de Bypass Kit (hoofdstuk 12): de server-kant. Hier staat wie wat aan het hacken is, en
 * hier wordt nagekeken of het echt gelukt is. Het scherm (de minigame) draait in jouw spel; de server
 * vertrouwt dat niet zomaar:
 * <ul>
 *   <li><b>Een keycardlezer</b>: de server kiest een getal ({@code seed}) en stuurt het naar je spel.
 *       Uit dat getal maken jouw spel en de server precies hetzelfde stroomcircuit (CircuitPuzzle). Je
 *       kiest een groep van dat netwerk (25 oktober; dan begint de klok, ook op de server), en als het
 *       signaal bij ACCEPT komt, stuurt je spel hoe alle stukjes staan. De server rekent zelf na of dat
 *       klopt en of je op tijd was; pas dan leest de lezer een nagemaakte kaart van die groep.</li>
 *   <li><b>Een codepaneel</b>: de server zoekt de code in je diagrammen (PanelCodes) en stuurt alleen
 *       de vingerafdrukken: welke cijfers erin zitten en hoe vaak, en hoe lang de code is. Elke volgorde
 *       die je probeert, gaat naar de server; die zegt hoeveel cijfers op de goede plek staan. De code
 *       zelf krijg je pas als je hem geraden hebt; dan typt de kit hem ook echt in.</li>
 *   <li><b>Een laserzender</b> (hoofdstuk 33): de server kiest een getal, en jouw spel en de server maken daaruit
 *       dezelfde kluwen van draden (WireTangle; meer zenders in de poort = meer draden en meer tijd). De klok loopt
 *       meteen. Je spel stuurt alleen welke draad je doorknipt; de server kijkt na of dat de draad naar de LENS is.
 *       Goed: de hele poort valt uit tot iemand de draden herstelt (stil, zonder alarm). Fout: een schok, de poort
 *       gaat 5 minuten op slot (voor iedereen), en het alarm gaat af. Ook een zender zonder kern mag je hacken.</li>
 * </ul>
 * Mislukt het (ALARM, de tijd is om, of geen pogingen meer), dan gaat het alarm af en laat dat apparaat jou een minuut
 * niet meer proberen.
 *
 * <b>Weggaan is ook mislukken</b> (hoofdstuk 139, jouw melding: "bij het hacken begint de tijd opnieuw als je het scherm
 * sluit en weer opent"). Eerst stopte Esc of weglopen de hack zonder alarm; je sloot dus het scherm als de tijd bijna om
 * was (of je pogingen bijna op waren) en begon opnieuw met een volle klok. Nu geldt: zodra een hack <b>telt</b> (zie
 * {@link #counts}), is het scherm sluiten, weglopen, doodgaan, uitloggen of aan een ander apparaat beginnen hetzelfde
 * als mislukken: het alarm gaat af en je mag een minuut niet meer proberen (een laserpoort gaat op slot). Alleen bij een
 * lezer mag je nog vrij weg zolang je geen groep gekozen hebt: dan loopt de klok nog niet en heb je niets gezien.
 */
public final class Bypass {
    private Bypass() {}

    /** Wat er gehackt wordt. */
    public enum Kind { READER, PANEL, LASER, SIGNAL }

    /** Hoofdstuk 173/174: wat het timingspel kraakt. */
    public enum Target { CONSOLE, COMPUTER, PHONE }

    /** Hoofdstuk 173: zoveel rondes moet je het signaal na elkaar vangen. */
    public static final int SIGNAL_ROUNDS = 3;
    /** Zo smal (ticks) is het venster waarin je moet drukken: te vroeg of te laat = mislukt. */
    public static final int SIGNAL_WINDOW = 2;
    /** Zo lang mag het signaal opvangen hooguit duren (ticks), daarna is het mislukt. */
    private static final int SIGNAL_TICKS = 600;

    /** Zoveel ticks speling op de klok (een bericht onderweg doet er even over). */
    private static final int CLOCK_SLACK = 40;
    /** Zo lang mag je over het kiezen van een groep doen, dan gaat het scherm dicht (zonder alarm). */
    private static final int CHOOSE_TIMEOUT = 2400;
    /** Zo lang mag een codepaneel-hack hooguit duren (5 minuten), dan gaat het scherm dicht (zonder alarm). */
    private static final int PANEL_TIMEOUT = 6000;

    /** Eén hack die bezig is. */
    static final class Session {
        final Kind kind;
        final ResourceKey<Level> dimension;
        final BlockPos pos;
        final long seed;
        final long openedAt;
        /** De groep van de kaart die de hacker namaakt (lezer, 25 oktober); "" = een kaart zonder groep. */
        String group = "";
        /** Wanneer de klok begon te lopen (game-tijd), of -1. */
        long startedAt = -1;
        /** De code die de kit moet kraken (paneel), en hoeveel pogingen je nog hebt. */
        String code = "";
        int triesLeft;
        /** Een laserzender: hoeveel draden de kluwen heeft, en hoeveel ticks je krijgt. */
        int wires;
        int ticks;
        /**
         * Een codepaneel in de wereld (hoofdstuk 170): de cijfers die de hacker nu op de toetsen intikt (de server houdt ze
         * bij, zodat iedereen in de buurt de toetsen ziet oplichten), of hij al begon met stoffen (pas dan telt de hack), en
         * wanneer zijn laatste veeg telde (hooguit één per tick).
         */
        String typed = "";
        boolean started;
        long lastDust = -1;
        /**
         * Een keycardlezer in de wereld (hoofdstuk 171): het raster, hoe elk stukje nu gedraaid is (de server houdt het bij,
         * zodat iedereen in de buurt het live op het blok ziet), wat voor circuit (1 = een hack, 2 = een hack met een
         * Receiver, 3 = een reparatie), en sinds wanneer het signaal een ALARM raakt (-1 = niet).
         */
        @Nullable CircuitPuzzle puzzle;
        int[] rotations = new int[0];
        int mode = 1;
        /**
         * Hoofdstuk 173, het signaal van een Auth Console: per ronde hoe lang één golf duurt en waar het venster begint (in
         * ticks), welke ronde nu loopt, en wanneer die ronde begon (game-tijd).
         */
        int[] periods = new int[0];
        int[] windows = new int[0];
        int round;
        long roundAt;
        /** Hoofdstuk 174: wat het timingspel kraakt (een Auth Console, een computer of een gsm), en welke gsm. */
        Target target = Target.CONSOLE;
        @Nullable UUID phone;
        long alarmSince = -1;

        boolean repair() {
            return mode == 3;
        }

        Session(Kind kind, ResourceKey<Level> dimension, BlockPos pos, long seed, long openedAt) {
            this.kind = kind;
            this.dimension = dimension;
            this.pos = pos;
            this.seed = seed;
            this.openedAt = openedAt;
        }
    }

    /**
     * Telt deze hack al? Een paneel en een laserzender meteen (je ziet de afdrukken of de draden zodra het scherm open is,
     * en de klok van de laser loopt dan al); een lezer pas als je een groep gekozen hebt (dan begint zijn klok).
     */
    private static boolean counts(Session session) {
        return switch (session.kind) {
            case READER -> !session.repair() && session.startedAt >= 0;
            // Hoofdstuk 170: een paneel pas als je begon met stoffen (daarvoor heb je nog niets gezien).
            case PANEL -> session.started;
            case LASER, SIGNAL -> true;
        };
    }

    /**
     * De speler gaat weg uit zijn hack (scherm dicht, weggelopen, dood, uitgelogd, of hij begint een andere). Telde de
     * hack al, dan is hij mislukt: alarm, en zijn scherm (als dat nog open is) toont waarom. Anders stopt hij gewoon.
     *
     * @param tell zijn spel kan nog berichten krijgen (niet bij uitloggen)
     */
    private static void leave(ServerPlayer player, boolean tell) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null) {
            return;
        }
        if (!counts(session)) {
            stop(player, tell);
            return;
        }
        if (tell) {
            fail(player, session, "left");
            player.displayClientMessage(Component.translatable("bypass.imttech.msg.left").withStyle(ChatFormatting.RED), true);
        } else {
            SESSIONS.remove(player.getUUID());
            endCircuit(player, session);
            punish(player, session);
        }
    }

    /** Per speler zijn hack van dit moment. */
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    /** Na een mislukte hack: speler -> (apparaat -> tot wanneer hij daar niet mag). */
    private static final Map<UUID, Map<GlobalPos, Long>> LOCKOUTS = new HashMap<>();

    // ================================================================ Beginnen

    /**
     * Rechtsklik met de kit op een lezer of paneel. Hangt hij niet aan een draaiende server, of laat hij
     * jou nog even niet proberen, dan gebeurt er niets (en kost het niets). Anders kost het één gebruik
     * van de kit en opent het scherm.
     */
    public static void start(ServerPlayer player, BlockPos pos, InteractionHand hand) {
        ServerLevel level = player.serverLevel();
        if (level.getBlockEntity(pos) instanceof LaserEmitterBlockEntity) {
            startLaser(player, pos, hand);
            return;
        }
        if (!(level.getBlockEntity(pos) instanceof InputDeviceBlockEntity device)) {
            return;
        }
        if (level.getBlockState(pos).getBlock() instanceof com.senne.imttech.logic.AuthConsoleBlock) {
            startSignal(player, pos, hand, device);
            return;
        }
        Kind kind = level.getBlockState(pos).getBlock() instanceof KeycardReaderBlock ? Kind.READER
                : level.getBlockState(pos).getBlock() instanceof CodePanelBlock ? Kind.PANEL : null;
        if (kind == null) {
            return;
        }
        if (player.distanceToSqr(pos.getCenter()) > ImtConfig.Bypass.REACH * ImtConfig.Bypass.REACH) {
            return;
        }
        // Hoofdstuk 171: een lezer die al gekraakt is. Wie hem mag instellen, repareert hem met de kit; een ander kan er
        // niets meer aan kraken (de knop zit er al), en dat kost niets.
        if (kind == Kind.READER && device.tampered()) {
            if (com.senne.imttech.security.BaseTrust.wouldAllow(player, device)) {
                startRepair(player, pos, hand, device);
            } else {
                player.displayClientMessage(Component.translatable("bypass.imttech.msg.already_open")
                        .withStyle(ChatFormatting.GRAY), true);
            }
            return;
        }
        long wait = lockedFor(player, pos);
        if (wait > 0) {
            player.displayClientMessage(Component.translatable("bypass.imttech.msg.locked", device.name(),
                    (wait + 19) / 20).withStyle(ChatFormatting.RED), true);
            return;
        }
        SecurityCoreBlockEntity core = SecurityCores.deviceCore(level, pos);
        if (core == null || !LogicServer.stats(level, core).online()) {
            player.displayClientMessage(Component.translatable("bypass.imttech.msg.no_server")
                    .withStyle(ChatFormatting.GRAY), true);
            return;
        }
        // Zonder stroom (hoofdstuk 38) is er niets om voor de gek te houden: het apparaat is dood (het kost niets).
        if (com.senne.imttech.lan.DevicePower.dead(level, pos, player)) {
            return;
        }
        // Een paneel: welke code opent het? Staat er geen in je diagrammen, dan valt er niets te kraken.
        List<String> codes = kind == Kind.PANEL ? PanelCodes.forPanel(core, device.name()) : List.of();
        if (kind == Kind.PANEL && codes.isEmpty()) {
            player.displayClientMessage(Component.translatable("bypass.imttech.msg.no_code")
                    .withStyle(ChatFormatting.GRAY), true);
            return;
        }
        // Eén gebruik van de kit, ook als je straks stopt (in creative niet: dat regelt hurtAndBreak zelf).
        ItemStack kit = player.getItemInHand(hand);
        kit.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        leave(player, true); // was hij nog ergens anders bezig, dan is dat mislukt
        Session session = new Session(kind, level.dimension(), pos.immutable(), level.random.nextLong(),
                level.getGameTime());
        SESSIONS.put(player.getUUID(), session);
        CompoundTag args = new CompoundTag();
        args.putString("name", device.name());
        if (kind == Kind.READER) {
            // Het geluid van een lezer die je openschroeft.
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.4f, 1.6f);
            // Hoofdstuk 171: heb je een Reader Receiver bij je, dan krijgt het circuit een aansluitpunt RECEIVER.
            boolean receiver = ReaderTamper.carriesReceiver(player);
            session.mode = receiver ? 2 : 1;
            session.puzzle = CircuitPuzzle.generate(session.seed, receiver);
            session.rotations = session.puzzle.start();
            device.setCircuit(session.mode, session.seed, session.rotations);
            args.putBoolean("receiver", receiver);
            args.putLong("seed", session.seed);
            // De groepen van dit netwerk (25 oktober): daaruit kiest de hacker welke kaart hij namaakt. Als een boom:
            // per groep zijn naam en hoe diep hij zit ("night shift" in "security" in "staff" = 2).
            args.put("groups", groupTree(core.logic()));
            ModNetwork.sendTo(player, new BypassPayload(pos, "reader", args));
        } else {
            // De eerste code uit je diagrammen. Naar jouw spel gaan alleen de afdrukken en de lengte.
            session.code = codes.getFirst();
            session.triesLeft = session.code.length() + Math.round(ImtConfig.Bypass.ORDER_EXTRA_TRIES);
            level.playSound(null, pos, SoundEvents.BRUSH_GENERIC, SoundSource.BLOCKS, 0.4f, 1.2f);
            // Hoofdstuk 170: de afdrukken zie je pas als je de toetsen stoft (op het paneel in de wereld, voor iedereen in
            // de buurt); vooraf krijgt je spel alleen hoe lang de code is en hoeveel pogingen je hebt.
            args.putInt("length", session.code.length());
            args.putInt("tries", session.triesLeft);
            ModNetwork.sendTo(player, new BypassPayload(pos, "panel", args));
        }
    }

    /**
     * Rechtsklik met de kit op een laserzender (hoofdstuk 33). Elke zender mag, ook een zonder kern of je eigen (om je
     * beveiliging te testen). Zijn de draden van de poort al doorgeknipt, of zit hij op slot na een verkeerde knip, dan
     * gebeurt er niets (en kost het niets). Anders kost het één gebruik van de kit, begint de klok, en opent je spel de
     * kluwen.
     */
    private static void startLaser(ServerPlayer player, BlockPos pos, InteractionHand hand) {
        ServerLevel level = player.serverLevel();
        if (player.distanceToSqr(pos.getCenter()) > ImtConfig.Bypass.REACH * ImtConfig.Bypass.REACH) {
            return;
        }
        List<BlockPos> gate = LaserEmitterBlock.group(level, pos);
        if (LaserEmitterBlock.isCut(level, gate)) {
            player.displayClientMessage(Component.translatable("bypass.imttech.msg.laser_cut")
                    .withStyle(ChatFormatting.GRAY), true);
            return;
        }
        long locked = LaserEmitters.lockedFor(level, gate);
        if (locked > 0) {
            long seconds = (locked + 19) / 20;
            player.displayClientMessage(Component.translatable("bypass.imttech.msg.laser_locked",
                    (seconds / 60) + ":" + String.format(java.util.Locale.ROOT, "%02d", seconds % 60))
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        ItemStack kit = player.getItemInHand(hand);
        kit.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        leave(player, true); // was hij nog ergens anders bezig, dan is dat mislukt
        long now = level.getGameTime();
        Session session = new Session(Kind.LASER, level.dimension(), pos.immutable(), level.random.nextLong(), now);
        session.wires = WireTangle.wiresFor(gate.size());
        session.ticks = WireTangle.ticksFor(session.wires);
        session.startedAt = now;
        SESSIONS.put(player.getUUID(), session);
        // Het geluid van een zender die je openschroeft.
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.4f, 1.8f);
        CompoundTag args = new CompoundTag();
        args.putString("name", gate.size() == 1 ? "Laser emitter" : "Laser gate");
        args.putLong("seed", session.seed);
        args.putInt("wires", session.wires);
        args.putInt("ticks", session.ticks);
        args.putInt("lock", Math.round(ImtConfig.Bypass.LASER_LOCK_SECONDS));
        ModNetwork.sendTo(player, new BypassPayload(pos, "laser", args));
    }

    // ================================================================ Het signaal van een Auth Console (hoofdstuk 173)

    /**
     * Hoofdstuk 173 (jouw wens: "het signaal opvangen, moeilijker, met een minigame waar timing belangrijk is: te vroeg of te
     * laat en je faalt, de faalkans moet hoog liggen"). Je vroeg toegang bij deze console en wacht op het antwoord; met de kit
     * vang je het antwoordsignaal op en zet je het om naar "geaccepteerd". Drie rondes: een puls loopt steeds weer over een
     * balk, en je moet drukken als hij in het smalle groene venster staat. De server kiest de golven en het venster, en
     * rekent zelf na wanneer je drukte (met je ping eraf): je spel kan niet valsspelen. Mis je één keer, dan is het antwoord
     * "geweigerd" (in de bunker van Biebia: lockdown als het alarm op scherp staat).
     */
    private static void startSignal(ServerPlayer player, BlockPos pos, InteractionHand hand, InputDeviceBlockEntity device) {
        ServerLevel level = player.serverLevel();
        if (player.distanceToSqr(pos.getCenter()) > ImtConfig.Bypass.REACH * ImtConfig.Bypass.REACH) {
            return;
        }
        long wait = lockedFor(player, pos);
        if (wait > 0) {
            player.displayClientMessage(Component.translatable("bypass.imttech.msg.locked", device.name(),
                    (wait + 19) / 20).withStyle(ChatFormatting.RED), true);
            return;
        }
        if (!com.senne.imttech.logic.AuthRequests.hasPending(level, pos, player.getUUID())) {
            player.displayClientMessage(Component.literal("Ask for access at this console first, then catch the answer signal.")
                    .withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (com.senne.imttech.lan.DevicePower.dead(level, pos, player)) {
            return;
        }
        startTiming(player, pos, hand, device.name(), Target.CONSOLE, null);
    }

    /**
     * Hoofdstuk 174 (jouw wens: "zorg ook dat een desktop en gsm te kraken zijn met de bypasskit"): de kit op een computer.
     * Hetzelfde timingspel; gelukt = je mag een tijd op die computer (zoals na de laptophack van hoofdstuk 172).
     */
    public static void startComputer(ServerPlayer player, BlockPos pos, InteractionHand hand) {
        ServerLevel level = player.serverLevel();
        if (!(level.getBlockEntity(pos) instanceof com.senne.imttech.computer.ComputerBlockEntity computer)
                || player.distanceToSqr(pos.getCenter()) > ImtConfig.Bypass.REACH * ImtConfig.Bypass.REACH) {
            return;
        }
        long wait = lockedFor(player, pos);
        if (wait > 0) {
            player.displayClientMessage(Component.translatable("bypass.imttech.msg.locked", computer.name(),
                    (wait + 19) / 20).withStyle(ChatFormatting.RED), true);
            return;
        }
        SecurityCoreBlockEntity core = computer.core(level);
        if (core == null || !core.isOnline()) {
            player.displayClientMessage(Component.translatable("bypass.imttech.msg.no_server").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        startTiming(player, pos, hand, computer.name(), Target.COMPUTER, null);
    }

    /**
     * Hoofdstuk 174: de kit gebruiken (in de lucht) met een gestolen gsm in je andere hand. Hetzelfde timingspel; gelukt = de
     * gsm gaat open zonder PIN, mislukt = de gsm zit even op slot (zoals na te veel foute PINs).
     */
    public static boolean startPhone(ServerPlayer player, InteractionHand kitHand) {
        ItemStack other = player.getItemInHand(kitHand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        com.senne.imttech.security.PhoneLink link = com.senne.imttech.security.PhoneItem.link(other);
        if (link == null) {
            return false;
        }
        String problem = com.senne.imttech.security.os.Phones.crackProblem(player, link);
        if (problem != null) {
            player.displayClientMessage(Component.literal(problem).withStyle(ChatFormatting.GRAY), true);
            return true;
        }
        startTiming(player, player.blockPosition(), kitHand, "Phone of " + link.host(), Target.PHONE, link.id());
        return true;
    }

    /** Het timingspel beginnen (een gebruik van de kit): de server kiest de golven en het venster. */
    private static void startTiming(ServerPlayer player, BlockPos pos, InteractionHand hand, String name, Target target,
                                    @Nullable UUID phone) {
        ServerLevel level = player.serverLevel();
        ItemStack kit = player.getItemInHand(hand);
        kit.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        leave(player, true);
        long now = level.getGameTime();
        Session session = new Session(Kind.SIGNAL, level.dimension(), pos.immutable(), level.random.nextLong(), now);
        session.target = target;
        session.phone = phone;
        java.util.Random random = new java.util.Random(session.seed);
        session.periods = new int[SIGNAL_ROUNDS];
        session.windows = new int[SIGNAL_ROUNDS];
        for (int i = 0; i < SIGNAL_ROUNDS; i++) {
            // Elke ronde sneller: een golf van 26 tot 18 ticks, met een venster van 2 ticks ergens in het midden.
            session.periods[i] = 26 - i * 3 - random.nextInt(3);
            session.windows[i] = 4 + random.nextInt(session.periods[i] - 8);
        }
        session.startedAt = now;
        session.roundAt = now;
        SESSIONS.put(player.getUUID(), session);
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.4f, 1.9f);
        CompoundTag args = new CompoundTag();
        args.putString("name", name);
        args.putIntArray("periods", session.periods);
        args.putIntArray("windows", session.windows);
        args.putInt("width", SIGNAL_WINDOW);
        ModNetwork.sendTo(player, new BypassPayload(pos, "signal", args));
    }

    /** Je drukte in ronde {@code round}: stond de puls (volgens de server) in het venster? */
    private static void press(ServerPlayer player, Session session, int round) {
        if (round != session.round || session.round >= SIGNAL_ROUNDS) {
            return;
        }
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        // Het bericht deed er even over (heen en terug): dat trekken we eraf.
        int ping = Math.round(player.connection.latency() / 50.0f);
        long elapsed = now - session.roundAt - ping;
        int period = session.periods[round];
        int phase = (int) Math.floorMod(elapsed, period);
        int start = session.windows[round];
        // Eén tick speling aan elke kant (een tick is het kleinste wat de server kan meten).
        boolean inside = phase >= start - 1 && phase <= start + SIGNAL_WINDOW;
        if (!inside) {
            fail(player, session, "signal");
            return;
        }
        session.round++;
        if (session.round >= SIGNAL_ROUNDS) {
            SESSIONS.remove(player.getUUID());
            reply(player, session, "ok");
            switch (session.target) {
                case CONSOLE -> com.senne.imttech.logic.AuthRequests.spoof(level, session.pos, player.getUUID(), true);
                case COMPUTER -> {
                    if (level.getBlockEntity(session.pos) instanceof com.senne.imttech.computer.ComputerBlockEntity computer) {
                        computer.grantHack(player.getUUID(), now + com.senne.imttech.security.TowerHack.COMPUTER_ACCESS_TICKS);
                        player.displayClientMessage(Component.literal("Cracked: you can use " + computer.name()
                                + " for 10 minutes (right-click its monitor).").withStyle(ChatFormatting.GREEN), true);
                    }
                }
                case PHONE -> {
                    if (session.phone != null) {
                        com.senne.imttech.security.os.Phones.openCracked(player, session.phone);
                    }
                }
            }
            level.playSound(null, session.pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.5f, 1.8f);
            return;
        }
        session.roundAt = now;
        CompoundTag args = new CompoundTag();
        args.putInt("round", session.round);
        ModNetwork.sendTo(player, new BypassPayload(session.pos, "round", args));
    }

    // ================================================================ Wat het scherm stuurt

    /** Een bericht van het scherm van een speler. */
    public static void handle(ServerPlayer player, BypassPayload payload) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null || !session.pos.equals(payload.pos()) || session.dimension != player.level().dimension()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        switch (payload.op()) {
            case "group" -> {
                if (session.kind == Kind.READER && session.startedAt < 0) {
                    // Een groep die bestaat; heeft het netwerk geen groepen, dan een kaart zonder groep.
                    SecurityCoreBlockEntity core = SecurityCores.deviceCore(level, session.pos);
                    String chosen = core == null ? null : core.logic().spelling(payload.args().getString("group"));
                    if (chosen == null && core != null && !core.logic().groups().isEmpty()) {
                        return;
                    }
                    session.group = chosen == null ? "" : chosen;
                    session.startedAt = now;
                }
            }
            case "solve" -> {
                if (session.kind != Kind.READER || session.startedAt < 0) {
                    return;
                }
                if (now - session.startedAt > CircuitPuzzle.circuitTicks() + CLOCK_SLACK) {
                    fail(player, session, "time");
                    return;
                }
                CircuitPuzzle puzzle = session.puzzle != null ? session.puzzle : CircuitPuzzle.generate(session.seed);
                int[] rotations = puzzle.readRotations(payload.args().getByteArray("rot"));
                if (rotations == null || !puzzle.signal(rotations).solved()) {
                    // Jouw spel dacht dat het klopte, de server niet: gewoon verder puzzelen.
                    reply(player, session, "retry");
                    return;
                }
                session.rotations = rotations;
                if (session.repair()) {
                    repaired(player, session);
                } else {
                    cracked(player, session);
                }
            }
            case "rot" -> {
                if (session.kind == Kind.READER && session.puzzle != null && (session.repair() || session.startedAt >= 0)) {
                    rotate(player, session, payload.args().getInt("cell"), payload.args().getInt("dir"));
                }
            }
            case "guess" -> {
                if (session.kind == Kind.PANEL) {
                    session.started = true;
                    guess(player, session, payload.args().getString("code"));
                }
            }
            case "dust" -> {
                if (session.kind == Kind.PANEL) {
                    dust(player, session, payload.args().getInt("key"));
                }
            }
            case "key" -> {
                if (session.kind == Kind.PANEL) {
                    key(player, session, payload.args().getInt("key"));
                }
            }
            case "cut" -> {
                if (session.kind == Kind.LASER) {
                    cut(player, session, payload.args().getInt("wire"));
                }
            }
            case "press" -> {
                if (session.kind == Kind.SIGNAL) {
                    press(player, session, payload.args().getInt("round"));
                }
            }
            case "fail" -> {
                if (session.kind == Kind.READER && session.startedAt >= 0) {
                    String why = payload.args().getString("why");
                    fail(player, session, why.equals("alarm") ? "alarm" : "time");
                } else if (session.kind == Kind.LASER) {
                    // Bij een laserzender kan je spel alleen "de tijd is om" zeggen; knippen gaat via "cut".
                    fail(player, session, "time");
                }
            }
            // Het scherm ging dicht (Esc, of een ander scherm kwam ervoor): hoofdstuk 139, dat is weggaan.
            case "cancel" -> leave(player, true);
            default -> { }
        }
    }

    /**
     * Een volgorde voor een codepaneel. Klopt hij niet (verkeerde lengte, of een cijfer zonder
     * afdrukken), dan telt hij niet. Anders: hoeveel cijfers staan goed? Alles goed = gekraakt: de kit
     * typt de code in en je ziet hem. Geen pogingen meer = het paneel slaat alarm.
     */
    private static void guess(ServerPlayer player, Session session, String guess) {
        int[] prints = PanelOrders.prints(session.code);
        boolean valid = guess.length() == session.code.length() && CodePanelBlock.isValidCode(guess)
                && guess.chars().allMatch(c -> prints[c - '0'] > 0);
        if (!valid) {
            return;
        }
        int right = PanelOrders.rightPlaces(guess, session.code);
        if (right == session.code.length()) {
            SESSIONS.remove(player.getUUID());
            CompoundTag args = new CompoundTag();
            args.putString("result", "cracked");
            args.putString("code", session.code);
            ModNetwork.sendTo(player, new BypassPayload(session.pos, "result", args));
            LogicEvents.crackedCode(player.serverLevel(), session.pos, player, session.code);
            // Hoofdstuk 170: iedereen in de buurt ziet de kit de code intikken (de toetsen lichten na elkaar op).
            TYPING.add(new Typing(session.dimension, session.pos, session.code, player.serverLevel().getGameTime() + 4));
            return;
        }
        session.triesLeft--;
        if (session.triesLeft <= 0) {
            fail(player, session, "tries");
            return;
        }
        CompoundTag args = new CompoundTag();
        args.putString("code", guess);
        args.putInt("right", right);
        args.putInt("tries", session.triesLeft);
        ModNetwork.sendTo(player, new BypassPayload(session.pos, "guess", args));
    }

    // ================================================================ Het codepaneel in de wereld (hoofdstuk 170)

    /** Zoveel stof per veeg (hooguit één per tick): ongeveer een derde seconde per toets, zoals het oude scherm. */
    public static final float DUST_PER_TICK = 0.16f;
    /** Zoveel ticks tussen twee toetsen als de kit een gekraakte code intikt. */
    private static final int TYPING_STEP = 4;

    /** Een kit die een gekraakte code intikt: de toetsen lichten na elkaar op, voor iedereen in de buurt. */
    private record Typing(ResourceKey<Level> dimension, BlockPos pos, String code, long startAt) {}

    private static final List<Typing> TYPING = new ArrayList<>();

    /**
     * Een veeg van de Bypass Kit over een toets van het paneel in de wereld (jouw keuze: "op het paneel in de wereld").
     * Hooguit één veeg per tick telt. Is de toets helemaal gestoft, dan komen zijn afdrukken tevoorschijn, voor iedereen in
     * de buurt: een cijfer uit de code gewone afdrukken (zit het er twee keer of vaker in: dikke), C en OK altijd (die druk
     * je bij elke code in), een ander cijfer niets.
     */
    private static void dust(ServerPlayer player, Session session, int key) {
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        if (key < 0 || key >= CodePanelBlock.KEY_COUNT || now <= session.lastDust
                || !(level.getBlockEntity(session.pos) instanceof InputDeviceBlockEntity device)) {
            return;
        }
        session.lastDust = now;
        session.started = true;
        if (device.addDust(key, DUST_PER_TICK, printsOn(session.code, key), now)) {
            device.syncDust();
        }
        if (now % 6 == 0) {
            level.playSound(null, session.pos, SoundEvents.BRUSH_GENERIC, SoundSource.BLOCKS, 0.25f, 1.4f);
        }
    }

    /**
     * De afdrukken op deze toets voor deze code: hoe vaak dat cijfer erin zit (0 = geen afdrukken; hoe vaker, hoe dikker), en
     * C en OK altijd 2 (die druk je bij elke code in).
     */
    public static int printsOn(String code, int key) {
        if (key == CodePanelBlock.KEY_CLEAR || key == CodePanelBlock.KEY_OK) {
            return 2;
        }
        int digit = CodePanelBlock.keyText(key).charAt(0) - '0';
        return PanelOrders.prints(code)[digit];
    }

    /** Zijn alle cijfertoetsen van dit paneel helemaal gestoft? Pas dan kun je volgordes proberen. */
    public static boolean allDigitsDusted(InputDeviceBlockEntity device, long now) {
        for (int key = 0; key < CodePanelBlock.KEY_COUNT; key++) {
            if (key != CodePanelBlock.KEY_CLEAR && key != CodePanelBlock.KEY_OK && !device.dusted(key, now)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Een toets op het paneel in de wereld, als alle cijfers gestoft zijn: een cijfer met afdrukken komt bij de volgorde, C
     * wist hem, OK laat de kit hem proberen (zie {@link #guess}). Iedereen in de buurt ziet de toets oplichten en hoeveel
     * cijfers er staan, net als bij een gewone code (CodePanelBlock.press); de cijfers zelf blijven op de server.
     */
    private static void key(ServerPlayer player, Session session, int key) {
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        if (key < 0 || key >= CodePanelBlock.KEY_COUNT
                || !(level.getBlockEntity(session.pos) instanceof InputDeviceBlockEntity device)
                || !(level.getBlockState(session.pos).getBlock() instanceof CodePanelBlock block)
                || !allDigitsDusted(device, now)) {
            return;
        }
        session.started = true;
        float pitch = 1.5f;
        String attempt = null;
        if (key == CodePanelBlock.KEY_CLEAR) {
            session.typed = "";
            pitch = 0.9f;
        } else if (key == CodePanelBlock.KEY_OK) {
            pitch = 1.9f;
            if (session.typed.length() == session.code.length()) {
                attempt = session.typed;
            }
            session.typed = "";
        } else if (printsOn(session.code, key) > 0 && session.typed.length() < session.code.length()) {
            session.typed += CodePanelBlock.keyText(key);
        } else {
            pitch = 0.7f; // een cijfer zonder afdrukken, of de rij is vol: telt niet
        }
        level.playSound(null, session.pos, ModSounds.IMT_SELECT.get(), SoundSource.BLOCKS, 0.35f, pitch);
        level.blockEvent(session.pos, block, CodePanelBlock.EVENT_KEY, key | Math.min(15, session.typed.length()) << 4);
        if (attempt != null) {
            guess(player, session, attempt);
        }
    }

    /** Elke tick: de kits die een gekraakte code intikken, een toets verder (zie {@link #TYPING}). */
    public static void onServerTick(ServerTickEvent.Post event) {
        if (TYPING.isEmpty()) {
            return;
        }
        TYPING.removeIf(typing -> {
            ServerLevel level = event.getServer().getLevel(typing.dimension());
            if (level == null || !(level.getBlockState(typing.pos()).getBlock() instanceof CodePanelBlock block)) {
                return true;
            }
            long step = level.getGameTime() - typing.startAt();
            if (step < 0 || step % TYPING_STEP != 0) {
                return false;
            }
            int index = (int) (step / TYPING_STEP);
            if (index < typing.code().length()) {
                int key = CodePanelBlock.keyOf(typing.code().charAt(index));
                level.blockEvent(typing.pos(), block, CodePanelBlock.EVENT_KEY, Math.max(0, key) | (index + 1) << 4);
                level.playSound(null, typing.pos(), ModSounds.IMT_SELECT.get(), SoundSource.BLOCKS, 0.35f, 1.5f);
                return false;
            }
            level.blockEvent(typing.pos(), block, CodePanelBlock.EVENT_KEY, CodePanelBlock.KEY_OK);
            level.playSound(null, typing.pos(), ModSounds.IMT_SELECT.get(), SoundSource.BLOCKS, 0.35f, 1.9f);
            return true;
        });
    }

    /**
     * Een draad van een laserzender doorgeknipt (hoofdstuk 33). Je kunt maar één keer knippen. Was je te laat, dan
     * telt het als mislukt (zonder schok: de klok was al om). De draad naar de LENS: de hele poort valt uit, stil.
     * Een andere draad: een schok, en mislukt (de poort op slot en het alarm).
     */
    private static void cut(ServerPlayer player, Session session, int wire) {
        if (wire < 0 || wire >= session.wires) {
            return; // geen draad van deze kluwen: telt niet
        }
        ServerLevel level = player.serverLevel();
        if (level.getGameTime() - session.startedAt > session.ticks + CLOCK_SLACK) {
            fail(player, session, "time");
            return;
        }
        if (wire == WireTangle.generate(session.seed, session.wires).lensStart()) {
            SESSIONS.remove(player.getUUID());
            reply(player, session, "ok");
            LaserEmitters.cutWires(level, session.pos);
            return;
        }
        shock(player, session.pos);
        fail(player, session, "wrong");
    }

    /** De verkeerde draad: een schok voor de hacker (schade, vonken en een knetter van de laser). */
    private static void shock(ServerPlayer player, BlockPos emitter) {
        ServerLevel level = player.serverLevel();
        float damage = ImtConfig.Bypass.LASER_SHOCK_DAMAGE;
        if (damage > 0) {
            com.senne.imttech.training.Shots.hit(level, player, ModDamageTypes.laserWall(level), damage, "Laser emitter");
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, emitter.getX() + 0.5, emitter.getY() + 0.5, emitter.getZ() + 0.5,
                30, 0.5, 0.5, 0.5, 0.25);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1.0, player.getZ(),
                12, 0.3, 0.5, 0.3, 0.1);
        level.playSound(null, emitter, ModSounds.RAYSHIELD_HIT.get(), SoundSource.BLOCKS, 1.0f, 1.4f);
    }

    /**
     * Mislukt: alarm (zoals {@code alarm()} in een diagram), rood lampje, en een minuut niet meer proberen. Bij een
     * laserzender gaat de hele poort op slot (voor iedereen, 5 minuten), en is er alleen alarm als hij bij een kern hoort.
     */
    private static void fail(ServerPlayer player, Session session, String why) {
        SESSIONS.remove(player.getUUID());
        endCircuit(player, session);
        reply(player, session, why);
        punish(player, session);
    }

    // ================================================================ Een keycardlezer in de wereld (hoofdstuk 171)

    /**
     * De eigenaar (of wie de lezer mag instellen) klikte met de kit op zijn gekraakte lezer: het circuit van de reparatie
     * (CircuitPuzzle.repair), zonder klok en zonder alarm. Kost een gebruik van de kit.
     */
    private static void startRepair(ServerPlayer player, BlockPos pos, InteractionHand hand, InputDeviceBlockEntity device) {
        ServerLevel level = player.serverLevel();
        ItemStack kit = player.getItemInHand(hand);
        kit.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        leave(player, true);
        long now = level.getGameTime();
        Session session = new Session(Kind.READER, level.dimension(), pos.immutable(), level.random.nextLong(), now);
        session.mode = 3;
        session.startedAt = now;
        session.puzzle = CircuitPuzzle.repair(session.seed);
        session.rotations = session.puzzle.start();
        SESSIONS.put(player.getUUID(), session);
        device.setCircuit(3, session.seed, session.rotations);
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.4f, 1.3f);
        CompoundTag args = new CompoundTag();
        args.putString("name", device.name());
        args.putLong("seed", session.seed);
        args.putBoolean("repair", true);
        ModNetwork.sendTo(player, new BypassPayload(pos, "reader", args));
    }

    /**
     * Een stukje van het circuit een kwart gedraaid (1 = rechtsom, -1 = linksom). Iedereen in de buurt ziet het op het blok.
     * Klaar: gekraakt of gerepareerd. Raakt het signaal een ALARM, dan begint de seconde om dat weg te draaien (zie
     * onPlayerTick).
     */
    private static void rotate(ServerPlayer player, Session session, int cell, int direction) {
        if (session.puzzle == null || cell < 0 || cell >= session.rotations.length || direction == 0) {
            return;
        }
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        if (!session.repair() && now - session.startedAt > CircuitPuzzle.circuitTicks() + CLOCK_SLACK) {
            fail(player, session, "time");
            return;
        }
        session.rotations[cell] = Math.floorMod(session.rotations[cell] + Integer.signum(direction), 4);
        if (level.getBlockEntity(session.pos) instanceof InputDeviceBlockEntity device) {
            device.setCircuit(session.mode, session.seed, session.rotations);
        }
        CircuitPuzzle.Signal signal = session.puzzle.signal(session.rotations);
        if (signal.solved()) {
            if (session.repair()) {
                repaired(player, session);
            } else {
                cracked(player, session);
            }
            return;
        }
        if (!session.repair()) {
            session.alarmSince = signal.alarms().isEmpty() ? -1 : session.alarmSince < 0 ? now : session.alarmSince;
        }
    }

    /**
     * Gekraakt: de lezer blijft gekraakt, met een verborgen knop in een hoek (die kiest het circuit), en de Receiver erin als
     * die ook aangesloten was. De hacker hoort waar de knop zit, en de lezer leest meteen een kaart.
     */
    private static void cracked(ServerPlayer player, Session session) {
        SESSIONS.remove(player.getUUID());
        endCircuit(player, session);
        ServerLevel level = player.serverLevel();
        boolean receiver = session.puzzle != null && session.mode == 2
                && session.puzzle.signal(session.rotations).receiverReached();
        int corner = cornerOf(session.seed);
        ReaderTamper.cracked(level, session.pos, player, session.group, corner, receiver);
        CompoundTag args = new CompoundTag();
        args.putString("result", "ok");
        args.putInt("corner", corner);
        args.putBoolean("receiver", receiver);
        ModNetwork.sendTo(player, new BypassPayload(session.pos, "result", args));
        player.displayClientMessage(Component.translatable("bypass.imttech.msg.trigger_button",
                ReaderTamper.cornerName(corner)).withStyle(ChatFormatting.GREEN), false);
        LogicEvents.forgedKeycard(level, session.pos, player, session.group);
    }

    /** In welke hoek de verborgen knop komt: het circuit kiest het (hetzelfde getal, dezelfde hoek). */
    public static int cornerOf(long seed) {
        return (int) Math.floorMod(seed >>> 11, 4L);
    }

    /** Gerepareerd: de lezer is weer heel, de Receiver valt eruit, en de knop en de Remote doen niets meer. */
    private static void repaired(ServerPlayer player, Session session) {
        SESSIONS.remove(player.getUUID());
        endCircuit(player, session);
        ReaderTamper.repaired(player.serverLevel(), session.pos);
        reply(player, session, "repaired");
        player.displayClientMessage(Component.translatable("bypass.imttech.msg.repaired").withStyle(ChatFormatting.GREEN), true);
    }

    /** De hack of de reparatie van een lezer is voorbij: het deksel gaat weer dicht (voor iedereen in de buurt). */
    private static void endCircuit(ServerPlayer player, Session session) {
        if (session.kind != Kind.READER) {
            return;
        }
        ServerLevel level = player.server.getLevel(session.dimension);
        if (level != null && level.getBlockEntity(session.pos) instanceof InputDeviceBlockEntity device) {
            device.clearCircuit();
        }
    }

    /** Wat er na een mislukte hack gebeurt: het alarm, en de wachttijd (of de poort op slot). */
    private static void punish(ServerPlayer player, Session session) {
        ServerLevel level = player.serverLevel();
        if (session.kind == Kind.LASER) {
            LaserEmitters.lock(level, session.pos, level.getGameTime() + Math.round(ImtConfig.Bypass.LASER_LOCK_SECONDS * 20));
            LogicEvents.tamperedLaser(level, session.pos, player);
            return;
        }
        if (session.kind == Kind.SIGNAL) {
            switch (session.target) {
                // Hoofdstuk 173: het opgevangen antwoord wordt "geweigerd" (het diagram ziet request.accepted = false).
                case CONSOLE -> com.senne.imttech.logic.AuthRequests.spoof(level, session.pos, player.getUUID(), false);
                // Hoofdstuk 174: een gsm zit op slot, zoals na te veel foute PINs (de eigenaar hoort het).
                case PHONE -> {
                    if (session.phone != null) {
                        com.senne.imttech.security.os.Phones.crackFailed(player, session.phone);
                    }
                    return;
                }
                case COMPUTER -> { }
            }
        }
        LOCKOUTS.computeIfAbsent(player.getUUID(), id -> new HashMap<>())
                .put(GlobalPos.of(session.dimension, session.pos), level.getGameTime() + Math.round(ImtConfig.Bypass.LOCKOUT_SECONDS * 20));
        LogicEvents.tampered(level, session.pos, player);
    }

    private static void reply(ServerPlayer player, Session session, String result) {
        CompoundTag args = new CompoundTag();
        args.putString("result", result);
        ModNetwork.sendTo(player, new BypassPayload(session.pos, "result", args));
    }

    // ================================================================ Bijhouden

    /** Elke vijf ticks: weggelopen, dood, het apparaat weg, of te lang? Dan stopt de hack. */
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 5 != 0) {
            return;
        }
        Session session = SESSIONS.get(player.getUUID());
        if (session == null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        boolean phone = session.kind == Kind.SIGNAL && session.target == Target.PHONE;
        boolean deviceThere = session.kind == Kind.LASER ? level.getBlockEntity(session.pos) instanceof LaserEmitterBlockEntity
                : session.kind == Kind.SIGNAL && session.target == Target.COMPUTER
                ? level.getBlockEntity(session.pos) instanceof com.senne.imttech.computer.ComputerBlockEntity
                : phone ? session.phone != null && com.senne.imttech.security.os.Phones.hasPhone(player, session.phone)
                : level.getBlockEntity(session.pos) instanceof InputDeviceBlockEntity;
        // Een gsm draag je bij je: dan telt niet hoe ver je van de plek loopt waar je begon.
        boolean gone = !player.isAlive() || session.dimension != level.dimension()
                || !phone && player.distanceToSqr(session.pos.getCenter()) > ImtConfig.Bypass.REACH * ImtConfig.Bypass.REACH;
        boolean tooLong = session.kind == Kind.PANEL || session.repair() ? now - session.openedAt > PANEL_TIMEOUT
                : session.startedAt < 0 && now - session.openedAt > CHOOSE_TIMEOUT;
        if (!deviceThere) {
            // Het apparaat is weg (iemand brak het): daar kan de hacker niets aan doen, en er valt niets te alarmeren.
            stop(player, true);
        } else if (gone) {
            // Hoofdstuk 139: weggelopen of dood terwijl de hack telde = mislukt. Zijn scherm gaat daarna dicht.
            boolean counted = counts(session);
            leave(player, true);
            if (counted) {
                ModNetwork.sendTo(player, BypassPayload.of(session.pos, "close"));
            }
        } else if (tooLong) {
            // Te lang gewacht. Een paneel telt al (je hebt de afdrukken gezien): dat is mislukt. Een lezer waar je nog geen
            // groep koos: het scherm gaat gewoon dicht.
            if (session.kind == Kind.PANEL && session.started) {
                fail(player, session, "time");
            } else {
                stop(player, true);
            }
        } else if (session.kind == Kind.READER && !session.repair() && session.alarmSince >= 0 && session.puzzle != null
                && now - session.alarmSince >= Math.round(ImtConfig.Bypass.ALARM_GRACE_TICKS)) {
            // Hoofdstuk 171: de server ziet zelf of het signaal een ALARM raakt; een seconde om het weg te draaien.
            if (session.puzzle.signal(session.rotations).alarms().isEmpty()) {
                session.alarmSince = -1;
            } else {
                fail(player, session, "alarm");
            }
        } else if (session.startedAt >= 0 && session.kind != Kind.PANEL && !session.repair()
                && now - session.startedAt > clockTicks(session) + CLOCK_SLACK * 2) {
            // Je spel zei niets meer (te laat): dan is de tijd gewoon om.
            fail(player, session, "time");
        }
    }

    /** Hoe lang de klok van deze hack loopt (ticks): het stroomcircuit, of de kluwen van een laserzender. */
    private static int clockTicks(Session session) {
        return session.kind == Kind.LASER ? session.ticks : session.kind == Kind.SIGNAL ? SIGNAL_TICKS : CircuitPuzzle.circuitTicks();
    }

    /**
     * De groepen van een netwerk als een boom, van boven naar beneden: eerst een groep, dan wat erin zit (met elk
     * zijn naam "n" en hoe diep hij zit "d"). Zo ziet de hacker ze zoals de eigenaar in zijn app Keycards.
     */
    static ListTag groupTree(com.senne.imttech.logic.LogicStore store) {
        ListTag rows = new ListTag();
        addGroups(store, "", 0, rows);
        return rows;
    }

    private static void addGroups(com.senne.imttech.logic.LogicStore store, String parent, int depth, ListTag rows) {
        for (String group : store.childrenOf(parent)) {
            CompoundTag row = new CompoundTag();
            row.putString("n", group);
            row.putInt("d", depth);
            rows.add(row);
            addGroups(store, group, depth + 1, rows);
        }
    }

    /**
     * Stopt de hack van deze speler, zonder alarm. {@code tell}: zijn scherm moet ook dicht. Alleen voor wat de hacker
     * niet zelf deed (het apparaat is weg) en voor een lezer waar de klok nog niet liep; al het andere gaat via
     * {@link #leave}.
     */
    public static void stop(ServerPlayer player, boolean tell) {
        Session session = SESSIONS.remove(player.getUUID());
        if (session != null) {
            endCircuit(player, session);
        }
        if (session != null && tell) {
            ModNetwork.sendTo(player, BypassPayload.of(session.pos, "close"));
        }
    }

    /** Hoe lang (ticks) deze speler dit apparaat nog niet mag hacken (0 = mag). */
    public static long lockedFor(ServerPlayer player, BlockPos pos) {
        Map<GlobalPos, Long> mine = LOCKOUTS.get(player.getUUID());
        if (mine == null) {
            return 0;
        }
        long now = player.serverLevel().getGameTime();
        mine.values().removeIf(until -> until <= now);
        Long until = mine.get(GlobalPos.of(player.level().dimension(), pos));
        return until == null ? 0 : until - now;
    }

    /** Het getal achter het raster van de hack van deze speler (voor de tests), of null. */
    public static @Nullable Long seedOf(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        return session == null ? null : session.seed;
    }

    /** Hoeveel draden de kluwen heeft van de laserzender die deze speler hackt (voor de tests), of -1. */
    public static int wiresOf(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        return session == null || session.kind != Kind.LASER ? -1 : session.wires;
    }

    /**
     * Voor de tests en de rondleidingen: de eerste {@code keys} toetsen van het paneel dat deze speler kraakt, in een keer
     * helemaal gestoft (met hun afdrukken), zoals na een paar seconden vegen. Geeft false als hij geen paneel kraakt.
     */
    public static boolean tourDust(ServerPlayer player, int keys) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null || session.kind != Kind.PANEL
                || !(player.serverLevel().getBlockEntity(session.pos) instanceof InputDeviceBlockEntity device)) {
            return false;
        }
        long now = player.serverLevel().getGameTime();
        for (int key = 0; key < Math.min(keys, CodePanelBlock.KEY_COUNT); key++) {
            device.addDust(key, 1.0f, printsOn(session.code, key), now);
        }
        session.started = true;
        device.syncDust();
        return true;
    }

    /** Hoeveel pogingen deze speler nog heeft bij het paneel dat hij kraakt (voor de tests), of -1. */
    public static int triesLeftOf(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        return session == null || session.kind != Kind.PANEL ? -1 : session.triesLeft;
    }

    /** Is deze speler aan het hacken? */
    public static boolean isHacking(ServerPlayer player) {
        return SESSIONS.containsKey(player.getUUID());
    }

    /** Loopt de klok van de lezer die deze speler hackt al (heeft hij een groep gekozen)? Voor de tests. */
    public static boolean clockRuns(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        return session != null && session.kind == Kind.READER && session.startedAt >= 0;
    }

    /** Uitloggen midden in een hack die telt, is ook weggaan (hoofdstuk 139): anders was Alt+F4 de uitweg. */
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            leave(player, false);
        }
        SESSIONS.remove(event.getEntity().getUUID());
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        clear();
    }

    /** Alles vergeten (bij het stoppen van de server, en in de tests). */
    public static void clear() {
        SESSIONS.clear();
        LOCKOUTS.clear();
        TYPING.clear();
    }
}
