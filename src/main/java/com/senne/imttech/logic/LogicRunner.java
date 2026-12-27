package com.senne.imttech.logic;

import com.senne.imttech.bot.BotLink;
import com.senne.imttech.imt.ImtServer;
import com.senne.imttech.logic.program.Expr;
import com.senne.imttech.logic.program.ExprCache;
import com.senne.imttech.logic.program.Interpreter;
import com.senne.imttech.logic.program.LogicGraph;
import com.senne.imttech.logic.program.LogicProgram;
import com.senne.imttech.logic.program.Op;
import com.senne.imttech.logic.program.ProgramKind;
import com.senne.imttech.network.ImtMessagePayload;
import com.senne.imttech.redstone.ImtRedstone;
import com.senne.imttech.registry.ModSounds;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.SecurityCores;
import com.senne.imttech.security.os.EventLog;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

/**
 * Het brein van de server (jouw wens, 7 oktober): hier draaien de diagrammen.
 *
 * Als er iets gebeurt (een kaart tegen een lezer, een code op een paneel, een relais dat aan gaat,
 * een timer), kijkt de server in al zijn diagrammen welke "when" daarop past. Elk passend when-blok
 * wordt een "run": een vingertje dat de blokjes afloopt.
 * <ul>
 *   <li>Een run begint pas na de <b>reactietijd</b> van de server: meteen zolang je diagrammen niet meer apparaten
 *       gebruiken dan je CPU's aankunnen (10 per CPU), en per apparaat te veel 10% trager (hoofdstuk 86).</li>
 *   <li>Er kunnen er maar zoveel tegelijk bezig zijn als je <b>RAM</b> toelaat (een run die
 *       {@code wait(5)} doet, telt mee zolang hij wacht). De rest wacht in een rij.</li>
 *   <li>Alleen diagrammen die op je <b>SSD's</b> passen draaien (de bovenste in de lijst eerst).</li>
 * </ul>
 * Een run loopt de blokjes af: een actie doen, bij een if kiezen tussen yes en no (en daarna verder
 * bij "after"), bij een eigen blok (CALL) eerst de stappen van die def en dan verder, bij wait even
 * pauzeren. Alles wat hij doet komt in het logboek.
 *
 * Wat er bezig is, onthouden we niet als de wereld wordt opgeslagen: na het laden begint alles opnieuw.
 */
public final class LogicRunner {
    private LogicRunner() {}

    /**
     * Zoveel runs mogen er minstens in de rij staan (daarna valt de oudste af). Sinds hoofdstuk 64 mag de rij zo lang zijn
     * als het RAM diagrammen kan houden (LogicServer.Stats.maxRuns): een trage server laat runs tot 6 seconden in de rij
     * wachten op zijn reactietijd, en dat is geen geheugen dat op is.
     */
    private static final int MAX_QUEUE = 32;
    /** Zoveel triggers per seconde neemt één server hooguit aan (tegen eindeloze kettingreacties). */
    private static final int MAX_TRIGGERS_PER_SECOND = 40;
    /**
     * Zoveel blokjes loopt een run hooguit af in één tick (zie Interpreter). Wat dan nog over is, doet
     * hij de volgende tick: zo kan een lang of druk diagram de server nooit laten vastlopen.
     */
    private static final int STEPS_PER_TICK = 64;
    /** Zo lang (ticks) jaagt de beveiliging op wie een alarm() veroorzaakte. */
    private static final int ALARM_HUNT = 600;
    /** Om de zoveel ticks neemt de kern de namen van de apparaten over van de eigenaar. */
    public static final int REFRESH_DEVICES = 100;

    /**
     * Wat er gebeurde toen een run startte: welke trigger, welk apparaat (de lezer of het paneel),
     * welke speler, en de kaart of code. Bij een kaart weet de server niet wie het was (hoofdstuk 115), en bij een code
     * ook niet (hoofdstuk 139): dan is {@code playerName} leeg en zijn {@code trusted} en {@code owner} false. Alleen
     * {@code player} (de UUID) is er dan, zodat de beveiliging na een alarm op hem kan jagen. Na een knop, hendel of
     * verzoek zeggen {@code trusted} en {@code owner} alleen nog of een alarm op hem moet jagen: een diagram ziet ze
     * nooit meer (zie Expr.Variable.retired).
     */
    public record Context(Op trigger, String source, @Nullable BlockPos sourcePos, @Nullable UUID player, String playerName,
                          boolean trusted, boolean owner, @Nullable KeycardData card, boolean cardValid, String code,
                          com.senne.imttech.training.Training.@Nullable Info training, List<String> cardGroups,
                          boolean leverOn, boolean authValid, boolean authOld, String authCode, boolean requestAccepted,
                          EventLog.@Nullable Entry logEntry,
                          @Nullable net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> sourceDim) {
        /**
         * {@code cardGroups} (25 oktober): de groepen waar de kaart zelf in zit, zoals de kern ze kent toen hij gelezen
         * werd (een nagemaakte kaart: de groep die de hacker koos). Leeg voor een ongeldige kaart. {@code leverOn}
         * (hoofdstuk 38): na een netwerkhendel, of hij nu aan staat ({@code lever.on}). {@code logEntry} (hoofdstuk 138):
         * na {@code when logged:} de nieuwe regel van het logboek (die {@code flag(...)} markeert). {@code sourceDim}
         * (hoofdstuk 158): de wereld van {@code sourcePos} als die niet die van de kern is (een lezer of knop die een andere
         * kern hierheen forwardt); null = de wereld van de kern.
         */
        public Context {
            cardGroups = List.copyOf(cardGroups);
        }

        /** Met een regel van het logboek, in de wereld van de kern (zie sourceDim). */
        public Context(Op trigger, String source, @Nullable BlockPos sourcePos, @Nullable UUID player, String playerName,
                       boolean trusted, boolean owner, @Nullable KeycardData card, boolean cardValid, String code,
                       com.senne.imttech.training.Training.@Nullable Info training, List<String> cardGroups,
                       boolean leverOn, boolean authValid, boolean authOld, String authCode, boolean requestAccepted,
                       EventLog.@Nullable Entry logEntry) {
            this(trigger, source, sourcePos, player, playerName, trusted, owner, card, cardValid, code, training, cardGroups,
                    leverOn, authValid, authOld, authCode, requestAccepted, logEntry, null);
        }

        /** Hoofdstuk 158: hetzelfde, maar het apparaat staat in deze andere wereld (een geforwarde lezer, knop, ...). */
        public Context withSourceDim(@Nullable net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension) {
            return new Context(trigger, source, sourcePos, player, playerName, trusted, owner, card, cardValid, code, training,
                    cardGroups, leverOn, authValid, authOld, authCode, requestAccepted, logEntry, dimension);
        }

        /** Zonder regel van het logboek (alles behalve when logged:). */
        public Context(Op trigger, String source, @Nullable BlockPos sourcePos, @Nullable UUID player, String playerName,
                       boolean trusted, boolean owner, @Nullable KeycardData card, boolean cardValid, String code,
                       com.senne.imttech.training.Training.@Nullable Info training, List<String> cardGroups,
                       boolean leverOn, boolean authValid, boolean authOld, String authCode, boolean requestAccepted) {
            this(trigger, source, sourcePos, player, playerName, trusted, owner, card, cardValid, code, training, cardGroups,
                    leverOn, authValid, authOld, authCode, requestAccepted, null);
        }

        /** Zonder autorisatiecode en zonder verzoek (hoofdstuk 49). */
        public Context(Op trigger, String source, @Nullable BlockPos sourcePos, @Nullable UUID player, String playerName,
                       boolean trusted, boolean owner, @Nullable KeycardData card, boolean cardValid, String code,
                       com.senne.imttech.training.Training.@Nullable Info training, List<String> cardGroups, boolean leverOn) {
            this(trigger, source, sourcePos, player, playerName, trusted, owner, card, cardValid, code, training, cardGroups,
                    leverOn, false, false, "", false);
        }

        /** Hetzelfde, met wat het codepaneel van de autorisatiecode vond (hoofdstuk 49: auth.valid, auth.old, auth.code). */
        public Context withAuth(boolean valid, boolean old, String current) {
            return new Context(trigger, source, sourcePos, player, playerName, trusted, owner, card, cardValid, code, training,
                    cardGroups, leverOn, valid, old, current, requestAccepted, logEntry, sourceDim);
        }

        /** Hetzelfde, met het antwoord op een toegangsverzoek (hoofdstuk 49: request.accepted). */
        public Context withRequest(boolean accepted) {
            return new Context(trigger, source, sourcePos, player, playerName, trusted, owner, card, cardValid, code, training,
                    cardGroups, leverOn, authValid, authOld, authCode, accepted, logEntry, sourceDim);
        }

        /** Zonder hendel. */
        public Context(Op trigger, String source, @Nullable BlockPos sourcePos, @Nullable UUID player, String playerName,
                       boolean trusted, boolean owner, @Nullable KeycardData card, boolean cardValid, String code,
                       com.senne.imttech.training.Training.@Nullable Info training, List<String> cardGroups) {
            this(trigger, source, sourcePos, player, playerName, trusted, owner, card, cardValid, code, training, cardGroups,
                    false);
        }

        /** Zonder kaartgroepen. */
        public Context(Op trigger, String source, @Nullable BlockPos sourcePos, @Nullable UUID player, String playerName,
                       boolean trusted, boolean owner, @Nullable KeycardData card, boolean cardValid, String code,
                       com.senne.imttech.training.Training.@Nullable Info training) {
            this(trigger, source, sourcePos, player, playerName, trusted, owner, card, cardValid, code, training, List.of());
        }

        /** Zonder training (alles behalve de trainingstriggers van hoofdstuk 26). */
        public Context(Op trigger, String source, @Nullable BlockPos sourcePos, @Nullable UUID player, String playerName,
                       boolean trusted, boolean owner, @Nullable KeycardData card, boolean cardValid, String code) {
            this(trigger, source, sourcePos, player, playerName, trusted, owner, card, cardValid, code, null);
        }

        /**
         * Hoofdstuk 140: het apparaat waar dit mee begon, voor het logboek (de app Logs sorteert en zoekt erop): de lezer, het
         * paneel, de knop, de hendel, de console, het relais dat schakelde, of de robot die een bericht of een alarm stuurde.
         * "" als de trigger geen apparaat is: een timer, een training, een squad, en when logged: (daar is {@code source} de
         * tekst van een andere regel van het logboek).
         */
        public String device() {
            return switch (trigger) {
                case KEYCARD, CODEPANEL, BUTTON, LEVER, REQUEST, TURNED_ON, TURNED_OFF, MESSAGE, ALARM -> source;
                default -> "";
            };
        }

        /** Een trigger zonder speler (een relais, een timer). */
        public static Context plain(Op trigger, String source) {
            return new Context(trigger, source, null, null, "", false, false, null, false, "");
        }

        /**
         * Een bericht van een robot ({@code send("intruder")}, hoofdstuk 23): de bron is de naam van de robot en
         * waar hij stond. Dat zijn {@code sender.name} en {@code sender.x/y/z} in {@code when message(...)}.
         */
        static Context fromRobot(String robot, BlockPos where) {
            return new Context(Op.MESSAGE, robot, where.immutable(), null, "", false, false, null, false, "");
        }
    }

    /** Eén run: een vingertje (de tolk, zie Interpreter) dat de blokjes van één when-blok afloopt. */
    private static final class Run {
        /** Het diagram van deze run (na het herladen van de kern het nieuwe, zelfde diagram: zie dropStale). */
        LogicProgram program;
        final Context context;
        final long startAt;
        final Interpreter machine;

        /**
         * {@code graph} is het diagram samengevoegd met de global scripts (hoofdstuk 43, zie {@link #merged}), zodat de
         * tolk hun defs vindt; {@code shared} zijn de gedeelde namen van de kern.
         */
        Run(LogicProgram program, LogicGraph graph, int first, Context context, long startAt, Map<String, Object> globals,
            Map<String, Object> shared) {
            this.program = program;
            this.context = context;
            this.startAt = startAt;
            this.machine = new Interpreter(graph, first, globals, shared);
        }
    }

    /** Een diagram samengevoegd met de global scripts van toen (hoofdstuk 43), bij deze versie van de diagrammen. */
    private record Merged(LogicProgram program, int revision, LogicGraph graph) {}

    /**
     * Het diagram met de defs en gedeelde namen van de global scripts erbij (hoofdstuk 43). Samenvoegen kost wat werk,
     * dus we onthouden het per programma tot een diagram verandert (de revisie van de kern).
     */
    private static LogicGraph merged(SecurityCoreBlockEntity core, Runtime runtime, LogicProgram program) {
        Merged merged = runtime.merged.get(program.name());
        int revision = core.logic().revision();
        if (merged == null || merged.program() != program || merged.revision() != revision) {
            // Malware (hoofdstuk 133) werd geschreven zonder de global scripts van deze kern: die voegen we er niet bij.
            List<LogicGraph> globals = program.kind() == ProgramKind.MALWARE ? List.of() : core.logic().globalGraphs();
            merged = new Merged(program, revision, globals.isEmpty() ? program.graph() : program.graph().withLibrary(globals));
            runtime.merged.put(program.name(), merged);
        }
        return merged.graph();
    }

    /** Een nieuwe run van dit programma, vanaf blokje {@code first}, met zijn namen van links en de gedeelde namen. */
    private static Run newRun(SecurityCoreBlockEntity core, Runtime runtime, LogicProgram program, int first, Context context,
                              long startAt) {
        return new Run(program, merged(core, runtime, program), first, context, startAt, globals(core, runtime, program),
                shared(core, program));
    }

    /** De namen van links van één programma ({@code count = 0}), bij deze versie van dat programma. */
    private record Globals(LogicProgram program, Map<String, Object> values) {}

    /** Wat een blokje op de server écht doet (de tolk vraagt het hier): relais, lampjes, I.M.T, het logboek. */
    private record ServerHost(ServerLevel level, SecurityCoreBlockEntity core, Runtime runtime, Run run)
            implements Interpreter.Host {
        @Override
        public boolean test(Interpreter machine, LogicGraph.Node node) {
            return check(level, core, runtime, run, node);
        }

        @Override
        public void act(Interpreter machine, LogicGraph.Node node) {
            LogicRunner.act(level, core, runtime, run, node);
        }

        @Override
        public Expr.Facts facts(Interpreter machine) {
            return LogicRunner.facts(level, core, run);
        }

        @Override
        public void report(String message) {
            // Hoofdstuk 130: van een programma op slot (van een SD-kaart) noemt het logboek geen stukjes code.
            LogicRunner.report(level, core, runtime, EventLog.Type.LOGIC, "\"" + name(core, run) + "\": "
                    + (run.program.locked() ? LOCKED_PROBLEM : message));
        }
    }

    /**
     * De naam van het programma van deze run, zoals het logboek en de app Monitor hem noemen. Malware (hoofdstuk 133) heet
     * naar het programma waarin hij zit, met zijn procesnummer: "Mine car (#4711)".
     */
    private static String name(SecurityCoreBlockEntity core, Run run) {
        Infection infection = run.program.kind() == ProgramKind.MALWARE ? core.logic().infectionOf(run.program) : null;
        return infection != null ? infection.process() : run.program.name();
    }

    /** Hoofdstuk 130: wat het logboek zegt als een programma op slot iets niet kan (zonder de code te noemen). */
    private static final String LOCKED_PROBLEM = "something in this locked program does not work here (ask who made it)";

    /** Wat er op één server bezig is. */
    private static final class Runtime {
        /** Hoofdstuk 136: de lijst met diagrammen van de kern die deze runs kennen (na het herladen een nieuwe). */
        @org.jetbrains.annotations.Nullable LogicStore store;
        final List<Run> running = new ArrayList<>();
        final ArrayDeque<Run> queue = new ArrayDeque<>();
        /** Per timer ("diagramnaam#blokje") wanneer hij weer afgaat. */
        final Map<String, Long> timers = new HashMap<>();
        int timerRevision = -1;
        long windowStart;
        int windowCount;
        int malwareCount;
        /** Meldingen die al in het logboek staan (niet elke seconde dezelfde fout), en wanneer we dat vergeten. */
        final Set<String> reported = new HashSet<>();
        long reportedReset;
        boolean wasOnline = true;
        /** Hoeveel werk (blokjes en triggers) de server deed sinds de laatste meting (zie Datacenter). */
        int steps;
        /** Per programma (naam) zijn namen van links; na opnieuw bewaren beginnen ze opnieuw. */
        final Map<String, Globals> globals = new HashMap<>();
        /** Per programma (naam) het diagram samengevoegd met de global scripts (hoofdstuk 43). */
        final Map<String, Merged> merged = new HashMap<>();
        /** Hoofdstuk 138: de eigen grens van when logged: (los van de andere triggers). */
        final List<Long> wrongPasswords = new ArrayList<>();
        long loggedWindowStart;
        int loggedWindowCount;
        /** Hoofdstuk 151: per apparaat ("soort x y z") of het online was bij de laatste meting, voor when device_offline:. */
        final Map<String, Boolean> deviceOnline = new HashMap<>();
        long deviceCheck;
    }

    /**
     * De gedeelde namen die dit programma ziet. Malware (hoofdstuk 133) is van een ander: die leest en verandert de namen
     * van de global scripts van deze kern niet (er kan een code in staan).
     */
    private static Map<String, Object> shared(SecurityCoreBlockEntity core, LogicProgram program) {
        return program.kind() == ProgramKind.MALWARE ? new HashMap<>() : core.logic().sharedValues();
    }

    /**
     * De namen van links van dit programma. Bij de eerste run (of na opnieuw bewaren: dan is het een
     * ander LogicProgram) rekenen we ze uit; daarna houden ze hun waarde tussen de runs.
     */
    private static Map<String, Object> globals(SecurityCoreBlockEntity core, Runtime runtime, LogicProgram program) {
        Globals globals = runtime.globals.get(program.name());
        if (globals == null || globals.program() != program) {
            // Met de gedeelde namen van de global scripts (hoofdstuk 135, nalezing): door = f"{building} lab door" bovenaan.
            Map<String, Object> shared = shared(core, program);
            Expr.Facts top = new Expr.Facts() {
                @Override
                public Object value(String variable) {
                    return NO_FACTS.value(variable);
                }

                @Override
                public boolean isOn(String device) {
                    return false;
                }

                @Override
                public @Nullable Object variable(String name) {
                    return shared.get(name);
                }
            };
            globals = new Globals(program, Interpreter.initGlobals(program.graph(), top));
            runtime.globals.put(program.name(), globals);
        }
        return globals.values();
    }

    /** Bovenaan een programma is er nog niets gebeurd: geen kaart, geen speler, alles uit. */
    private static final Expr.Facts NO_FACTS = new Expr.Facts() {
        @Override
        public Object value(String variable) {
            return false;
        }

        @Override
        public boolean isOn(String device) {
            return false;
        }
    };

    private static final Map<GlobalPos, Runtime> RUNTIMES = new HashMap<>();

    private static Runtime runtime(ServerLevel level, SecurityCoreBlockEntity core) {
        return RUNTIMES.computeIfAbsent(GlobalPos.of(level.dimension(), core.getBlockPos()), key -> new Runtime());
    }

    // ================================================================ Iets gebeurt

    /**
     * Er gebeurde iets dat een diagram kan starten. Geeft terug hoeveel when-blokken erop pasten (0 =
     * geen enkel diagram doet hier iets mee). Draait de server niet, dan gebeurt er niets.
     */
    public static int fire(ServerLevel level, SecurityCoreBlockEntity core, Op trigger, String name, Context context) {
        LogicServer.Stats stats = LogicServer.stats(level, core);
        if (!stats.online()) {
            return 0;
        }
        Runtime runtime = runtime(level, core);
        long now = level.getGameTime();
        int matched = 0;
        for (LogicProgram program : runnable(core, stats)) {
            for (LogicGraph.Node node : program.graph().nodes()) {
                if (node.op == trigger && node.text.equalsIgnoreCase(name)) {
                    if (!allowTrigger(level, core, runtime, now, program)) {
                        return matched;
                    }
                    enqueue(level, core, runtime, newRun(core, runtime, program, node.next, context, now + stats.reactionTicks()));
                    matched++;
                }
            }
        }
        return matched;
    }

    /**
     * Een training (hoofdstuk 26) begon, de trainee werd geraakt, of hij is voorbij: start {@code when
     * training_started("Bootcamp"):} (of training_hit, training_ended), met {@code trainee}, {@code lives}, {@code hits}
     * en {@code passed}.
     */
    public static int training(ServerLevel level, SecurityCoreBlockEntity core, Op trigger,
                               com.senne.imttech.training.Training.Info info, UUID trainee) {
        return fire(level, core, trigger, info.name(), new Context(trigger, info.name(), null, trainee, info.trainee(),
                false, false, null, false, "", info));
    }

    /**
     * Staat er in een diagram dat nu draait een {@code when <trigger>(<name>):}? (Hoofdstuk 154: heeft deze kern een
     * {@code when button("endgoal"):}, dan is dat het doel van de training.)
     */
    public static boolean listensTo(ServerLevel level, SecurityCoreBlockEntity core, Op trigger, String name) {
        LogicServer.Stats stats = LogicServer.stats(level, core);
        if (!stats.online()) {
            return false;
        }
        for (LogicProgram program : runnable(core, stats)) {
            for (LogicGraph.Node node : program.graph().nodes()) {
                if (node.op == trigger && node.text.equalsIgnoreCase(name)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Er kwam een regel in het logboek van de kern (hoofdstuk 138): start {@code when logged:}, met {@code log.text} en
     * {@code log.kind}. Regels van de soort LOGIC (wat diagrammen en robots zelf zeggen of loggen, en meldingen van de
     * server) en ALARM niet: zo kan een diagram zichzelf nooit eindeloos starten. Het heeft zijn eigen grens per seconde
     * ([logic] loggedPerSecond), los van de andere triggers: een drukke minuut in je logboek houdt je deuren niet tegen.
     */
    public static void logged(ServerLevel level, SecurityCoreBlockEntity core, EventLog.Entry entry, Op event) {
        if (!listensToLog(core)) {
            return;
        }
        LogicServer.Stats stats = LogicServer.stats(level, core);
        if (!stats.online()) {
            return;
        }
        Runtime runtime = runtime(level, core);
        long now = level.getGameTime();
        int limit = Math.max(1, Math.round(com.senne.imttech.config.ImtConfig.Logic.LOGGED_PER_SECOND));
        // Vooraf tellen: ook als de grens hieronder een regel overslaat, telt een fout wachtwoord mee.
        boolean many = event == Op.WRONG_PASSWORD && tooMany(runtime, now);
        // too_many_passwords gaat hooguit eens per paar pogingen af, dus die houdt de grens niet tegen.
        boolean counted = event == Op.TOO_MANY_PASSWORDS;
        boolean full = false;
        for (LogicProgram program : runnable(core, stats)) {
            for (LogicGraph.Node node : program.graph().nodes()) {
                if (node.op != Op.LOGGED && node.op != event
                        && !(node.op == Op.TOO_MANY_PASSWORDS && event == Op.WRONG_PASSWORD)) {
                    continue;
                }
                // De grens telt regels, niet when-blokken (de nalezing): een regel die erdoor mag, zien alle when logged:.
                if (!counted) {
                    counted = true;
                    if (now - runtime.loggedWindowStart >= 20 || now < runtime.loggedWindowStart) {
                        runtime.loggedWindowStart = now;
                        runtime.loggedWindowCount = 0;
                    }
                    if (++runtime.loggedWindowCount > limit) {
                        report(level, core, runtime, EventLog.Type.LOGIC, "Too many new log lines at once: when logged: skipped some");
                        full = true;
                    }
                }
                if (full || node.op == Op.TOO_MANY_PASSWORDS && event == Op.WRONG_PASSWORD) {
                    continue; // die gaat hieronder, als het er genoeg zijn
                }
                Context context = new Context(node.op, entry.text(), null, null, "", false, false, null, false,
                        entry.type().name().toLowerCase(java.util.Locale.ROOT), null, List.of(), false, false, false, "", false, entry);
                enqueue(level, core, runtime, newRun(core, runtime, program, node.next, context, now + stats.reactionTicks()));
            }
        }
        if (many) {
            logged(level, core, entry, Op.TOO_MANY_PASSWORDS);
        }
    }

    /** Zoveelste foute wachtwoord binnen de tijd? Dan opnieuw beginnen met tellen. */
    private static boolean tooMany(Runtime runtime, long now) {
        long window = Math.round(com.senne.imttech.config.ImtConfig.Logic.PASSWORD_WINDOW_SECONDS * 20);
        runtime.wrongPasswords.removeIf(time -> now - time > window || time > now);
        runtime.wrongPasswords.add(now);
        if (runtime.wrongPasswords.size() < Math.round(com.senne.imttech.config.ImtConfig.Logic.TOO_MANY_PASSWORDS)) {
            return false;
        }
        runtime.wrongPasswords.clear();
        return true;
    }

    /** Bij welke gebeurtenis hoort dit soort regel? null = geen (wat een diagram of robot zelf meldt, en training). */
    public static @Nullable Op eventOf(EventLog.Type type) {
        return switch (type) {
            case ENTRY -> Op.ENTRY_EVENT;
            case LOGIN -> Op.CONNECTED;
            case LOGIN_FAIL -> Op.WRONG_PASSWORD;
            case TRAP -> Op.TRAP_OPENED;
            case NET, HACK, SHOT -> Op.WEIRD_CONNECTION;
            case SYSTEM, OWNER -> Op.SYSTEM_CHANGED;
            case DEVICE -> Op.CHANGED;
            case ZONE -> Op.ZONE_CHANGED;
            case HEAT, ALARM -> Op.EMERGENCY;
            case LOGIC, TRAINING -> null;
        };
    }

    /**
     * Hoofdstuk 146: een camera met een face chip ziet een speler. Start {@code when seen:} met {@code seen.name},
     * {@code seen.trusted} en {@code seen.camera}. De camera meldt dezelfde speler hooguit om de paar seconden (zie
     * CameraBlockEntity); het diagram beslist zelf met if/else wie erdoor mag.
     */
    public static void seen(ServerLevel level, SecurityCoreBlockEntity core, String cameraName, String playerName,
                            boolean trusted) {
        trigger(level, core, Op.SEEN, cameraName, playerName, trusted);
    }

    /** Hoofdstuk 146: een camera met een AI chip herkent een speler: start {@code when recognized:}. */
    public static void recognized(ServerLevel level, SecurityCoreBlockEntity core, String cameraName, String playerName,
                                  boolean trusted) {
        trigger(level, core, Op.RECOGNIZED, cameraName, playerName, trusted);
    }

    private static void trigger(ServerLevel level, SecurityCoreBlockEntity core, Op op, String cameraName, String playerName,
                                boolean trusted) {
        LogicServer.Stats stats = LogicServer.stats(level, core);
        if (!stats.online()) {
            return;
        }
        Runtime runtime = runtime(level, core);
        long now = level.getGameTime();
        Context context = new Context(op, cameraName, null, null, playerName, trusted, false, null, false, "", null,
                List.of(), false, false, false, "", false, null, null);
        for (LogicProgram program : runnable(core, stats)) {
            if (program.kind() != com.senne.imttech.logic.program.ProgramKind.SERVER) {
                continue;
            }
            for (LogicGraph.Node node : program.graph().nodes()) {
                if (node.op == op) {
                    enqueue(level, core, runtime, newRun(core, runtime, program, node.next, context, now + stats.reactionTicks()));
                }
            }
        }
    }

    /** Heeft een diagram van deze kern een when seen:? (Anders hoeft een camera niet eens te kijken.) */
    public static boolean listensToSeen(SecurityCoreBlockEntity core, Op op) {
        for (LogicProgram program : core.logic().programs()) {
            if (program.enabled() && program.kind() == com.senne.imttech.logic.program.ProgramKind.SERVER) {
                for (LogicGraph.Node node : program.graph().nodes()) {
                    if (node.op == op) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Hoofdstuk 151: elke seconde kijken welke apparaten hun stroom of netwerk kwijt zijn geraakt, en dan elk
     * when device_offline: starten ({@code device.name}, {@code device.status}). Alleen een apparaat dat eerst online was en
     * nu niet (en niet door jou uitgezet is) telt, en alleen als een diagram ernaar luistert.
     */
    private static void deviceWatch(ServerLevel level, SecurityCoreBlockEntity core, Runtime runtime,
                                    LogicServer.Stats stats, long now) {
        if (now < runtime.deviceCheck) {
            return;
        }
        runtime.deviceCheck = now + 20;
        List<LogicGraph.Node> listeners = new ArrayList<>();
        List<LogicProgram> owners = new ArrayList<>();
        for (LogicProgram program : runnable(core, stats)) {
            for (LogicGraph.Node node : program.graph().nodes()) {
                if (node.op == Op.DEVICE_OFFLINE) {
                    listeners.add(node);
                    owners.add(program);
                }
            }
        }
        if (listeners.isEmpty()) {
            runtime.deviceOnline.clear();
            return;
        }
        Set<String> seen = new HashSet<>();
        for (net.minecraft.nbt.Tag tag : com.senne.imttech.security.SecurityDevices.snapshot(level, core)) {
            if (!(tag instanceof net.minecraft.nbt.CompoundTag device) || !device.contains("st")) {
                continue;
            }
            String key = device.getString("k") + " " + device.getInt("x") + " " + device.getInt("y") + " " + device.getInt("z");
            String status = device.getString("st");
            boolean online = !status.contains("no power") && !status.contains("network") && !status.contains("offline");
            seen.add(key);
            Boolean before = runtime.deviceOnline.put(key, online);
            if (before == null || !before || online) {
                continue;
            }
            BlockPos at = new BlockPos(device.getInt("x"), device.getInt("y"), device.getInt("z"));
            Context context = new Context(Op.DEVICE_OFFLINE, device.getString("name"), at, null, "", false, false, null, false,
                    status, null, List.of(), false, false, false, "", false, null);
            for (int i = 0; i < listeners.size(); i++) {
                enqueue(level, core, runtime, newRun(core, runtime, owners.get(i), listeners.get(i).next, context,
                        now + stats.reactionTicks()));
            }
        }
        runtime.deviceOnline.keySet().retainAll(seen);
    }

    /** Heeft een diagram van deze kern een when logged:? (Anders hoeven we niet eens naar de server te kijken.) */
    private static boolean listensToLog(SecurityCoreBlockEntity core) {
        for (LogicProgram program : core.logic().programs()) {
            if (program.enabled() && program.kind() == com.senne.imttech.logic.program.ProgramKind.SERVER) {
                for (LogicGraph.Node node : program.graph().nodes()) {
                    if (node.op.isLogEvent()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Wanneer een kern het laatst waarschuwde voor een gemarkeerde regel (hoofdstuk 138: niet bij elke regel een melding). */
    private static final Map<GlobalPos, Long> LAST_FLAG_ALERT = new HashMap<>();

    /**
     * {@code flag("...")} in een {@code when logged:} (hoofdstuk 138): die regel wordt rood in Logs (met de reden), en I.M.T
     * waarschuwt de eigenaar in Messages en op zijn bril, hooguit om de [logic] flagAlertSeconds seconden. Een markering
     * schrijft zelf geen regel in het logboek.
     */
    private static void flag(ServerLevel level, SecurityCoreBlockEntity core, EventLog.@Nullable Entry entry, String reason) {
        if (entry == null) {
            return;
        }
        // Hoofdstuk 151: zonder automatische logs staat de regel nog nergens; markeren bewaart hem.
        if (!core.log().contains(entry)) {
            core.log().append(entry);
        }
        if (!core.log().flag(entry, reason)) {
            return;
        }
        core.setChanged();
        GlobalPos here = GlobalPos.of(level.dimension(), core.getBlockPos());
        long now = level.getGameTime();
        Long last = LAST_FLAG_ALERT.get(here);
        if (last != null && now >= last && now - last < Math.round(com.senne.imttech.config.ImtConfig.Logic.FLAG_ALERT_SECONDS * 20)) {
            return;
        }
        LAST_FLAG_ALERT.put(here, now);
        String text = "Flagged on " + core.hostname() + ": " + (reason.isBlank() ? "suspicious" : reason) + " (" + entry.text() + ")";
        core.addMessage(text, true);
        ServerPlayer owner = owner(level, core);
        if (owner != null) {
            // Stil (showcase-notitie 27 december): een gemarkeerde regel wordt niet voorgelezen.
            ImtServer.send(owner, Component.literal(text), ImtMessagePayload.Level.SETTING);
        }
    }

    /**
     * Start de when-blokken met deze trigger van één programma (hoofdstuk 133: {@code when installed:} van malware die net
     * begint). Draait de server niet, dan gebeurt er niets.
     */
    public static int fireProgram(ServerLevel level, SecurityCoreBlockEntity core, LogicProgram program, Op trigger) {
        LogicServer.Stats stats = LogicServer.stats(level, core);
        if (!stats.online()) {
            return 0;
        }
        Runtime runtime = runtime(level, core);
        long now = level.getGameTime();
        int matched = 0;
        for (LogicGraph.Node node : program.graph().nodes()) {
            if (node.op == trigger) {
                if (!allowTrigger(level, core, runtime, now, program)) {
                    return matched;
                }
                enqueue(level, core, runtime, newRun(core, runtime, program, node.next, Context.plain(trigger, ""),
                        now + stats.reactionTicks()));
                matched++;
            }
        }
        return matched;
    }

    /** Elke robot en drone van deze squad ligt neer (hoofdstuk 26): start {@code when squad_down("Wave 1"):}. */
    public static int squadDown(ServerLevel level, SecurityCoreBlockEntity core, String squad) {
        return fire(level, core, Op.SQUAD_DOWN, squad, Context.plain(Op.SQUAD_DOWN, squad));
    }

    /**
     * Een relais (of laser, koepel, torentje) ging aan of uit: start "when turned_on/turned_off" op de server van de kern
     * die het bestuurt (een torentje via zijn netwerkkabel, een relais via zijn gebied: zie SecurityCores.controllerOf).
     */
    public static void switched(ServerLevel level, BlockPos pos, int channel, boolean on) {
        Op trigger = on ? Op.TURNED_ON : Op.TURNED_OFF;
        SecurityCoreBlockEntity core = SecurityCores.controllerOf(level, pos);
        if (core != null && !core.logic().programs().isEmpty()) {
            for (String name : core.logic().namesAt(pos, channel)) {
                fire(level, core, trigger, name, Context.plain(trigger, name));
            }
        }
        // Hoofdstuk 158: ook op de kern waar dit apparaat naartoe geforward wordt, met de namen die het daar heeft en in de
        // wereld van die kern. Wat de kern van het apparaat zelf doet (geen diagrammen, niet geladen) maakt niet uit
        // (gevonden door de nalezing: een kern die alleen forwardt, heeft vaak zelf geen diagrammen).
        com.senne.imttech.security.net.DeviceKey key = forwardKey(level, pos, channel);
        GlobalPos to = key == null ? null : com.senne.imttech.security.net.Networks.forwardTarget(level.getServer(), key);
        ServerLevel there = to == null ? null : level.getServer().getLevel(to.dimension());
        if (there != null && there.isLoaded(to.pos()) && there.getBlockEntity(to.pos()) instanceof SecurityCoreBlockEntity receiver
                && receiver != core && !receiver.logic().programs().isEmpty()) {
            for (String name : receiver.logic().namesAt(key.dimension(), key.pos(), key.channel())) {
                fire(there, receiver, trigger, name, Context.plain(trigger, name));
            }
        }
    }

    /**
     * Hoofdstuk 158: onder welke sleutel dit apparaat geforward wordt, of null (niet geforward). Meestal zijn eigen plek; bij
     * een laserpoort of -brug van meer zenders de zender waarmee hij in zijn netwerkboek staat.
     */
    private static com.senne.imttech.security.net.@Nullable DeviceKey forwardKey(ServerLevel level, BlockPos pos, int channel) {
        com.senne.imttech.security.net.DeviceKey key = new com.senne.imttech.security.net.DeviceKey(level.dimension(), pos, channel);
        com.senne.imttech.security.net.NetworkBooks books = com.senne.imttech.security.net.NetworkBooks.get(level.getServer());
        if (books.forwarderOf(key) != null) {
            return key;
        }
        if (channel < 0) {
            com.senne.imttech.redstone.Relay entry = com.senne.imttech.security.net.Networks.entryOf(level,
                    com.senne.imttech.security.net.Networks.members(level, pos));
            if (entry != null && books.forwarderOf(com.senne.imttech.security.net.DeviceKey.of(entry)) != null) {
                return com.senne.imttech.security.net.DeviceKey.of(entry);
            }
        }
        return null;
    }

    /**
     * Mag malware nu nog een trigger (hoofdstuk 133)? Hij heeft een eigen telling: zo eet hij nooit de triggers van je
     * lezers en knoppen op.
     */
    private static boolean allowTrigger(ServerLevel level, SecurityCoreBlockEntity core, Runtime runtime, long now,
                                        LogicProgram program) {
        if (program.kind() != ProgramKind.MALWARE) {
            return allowTrigger(level, core, runtime, now);
        }
        if (now - runtime.windowStart >= 20 || now < runtime.windowStart) {
            runtime.windowStart = now;
            runtime.windowCount = 0;
            runtime.malwareCount = 0;
        }
        return ++runtime.malwareCount <= MAX_TRIGGERS_PER_SECOND;
    }

    /** Is er nog een run van dit programma (in de rij of bezig)? */
    static boolean busy(ServerLevel level, SecurityCoreBlockEntity core, LogicProgram program) {
        Runtime runtime = RUNTIMES.get(GlobalPos.of(level.dimension(), core.getBlockPos()));
        return runtime != null && (runtime.queue.stream().anyMatch(run -> run.program == program)
                || runtime.running.stream().anyMatch(run -> run.program == program));
    }

    /** Niet te veel triggers per seconde (anders zou een diagram dat zichzelf aanzet de server platleggen). */
    private static boolean allowTrigger(ServerLevel level, SecurityCoreBlockEntity core, Runtime runtime, long now) {
        if (now - runtime.windowStart >= 20 || now < runtime.windowStart) {
            runtime.windowStart = now;
            runtime.windowCount = 0;
            runtime.malwareCount = 0;
        }
        if (++runtime.windowCount > MAX_TRIGGERS_PER_SECOND) {
            report(level, core, runtime, EventLog.Type.LOGIC, "Too many triggers at once: the server skipped some");
            return false;
        }
        return true;
    }

    private static void enqueue(ServerLevel level, SecurityCoreBlockEntity core, Runtime runtime, Run run) {
        runtime.steps++; // een trigger aannemen is ook werk
        runtime.queue.addLast(run);
        if (runtime.queue.size() > Math.max(MAX_QUEUE, LogicServer.stats(level, core).maxRuns())) {
            Run dropped = runtime.queue.removeFirst();
            // Wachtte hij nog op de reactietijd, dan is de server te traag (te weinig CPU's); anders is het RAM vol.
            boolean slow = dropped.startAt > level.getGameTime();
            report(level, core, runtime, EventLog.Type.LOGIC, slow
                    ? "Too slow: \"" + dropped.program.name() + "\" waited too long for the server and was skipped. Add CPUs."
                    : "Out of memory: \"" + dropped.program.name() + "\" had to wait too long and was skipped. Add RAM.");
        }
    }

    /**
     * De diagrammen die nu mogen draaien: aan, en (van boven naar beneden) zolang ze op de SSD's
     * passen. Een robotprogramma (hoofdstuk 23) telt mee voor de SSD's, maar draait op de robot, niet hier.
     */
    private static List<LogicProgram> runnable(SecurityCoreBlockEntity core, LogicServer.Stats stats) {
        return runnable(core, stats.capacity());
    }

    /** Hetzelfde, met zoveel blokjes plaats op de SSD's (voor LogicDevices.used, terwijl de server nog geteld wordt). */
    static List<LogicProgram> runnable(SecurityCoreBlockEntity core, int capacity) {
        List<LogicProgram> fits = new ArrayList<>();
        int used = 0;
        for (LogicProgram program : core.logic().programs()) {
            used += program.graph().size();
            if (used > capacity) {
                break;
            }
            if (program.enabled() && program.kind() == com.senne.imttech.logic.program.ProgramKind.SERVER) {
                fits.add(program);
            }
        }
        // Hoofdstuk 133: malware draait ook hier, als hij begonnen is en het programma waarin hij zit aan staat. Hij neemt
        // plaats in op de SSD's (achter de echte programma's): past hij niet meer, dan draait hij niet.
        for (Infection infection : core.logic().infections()) {
            LogicProgram carrier = core.logic().program(infection.carrier);
            used += infection.program.graph().size();
            if (used > capacity) {
                break;
            }
            if (infection.started && carrier != null && carrier.enabled()) {
                fits.add(infection.program);
            }
        }
        return fits;
    }

    // ================================================================ Elke tick

    /** Elke tick, vanuit de kern: timers, de rij, en de runs een stapje verder. */
    public static void tick(ServerLevel level, SecurityCoreBlockEntity core) {
        long now = level.getGameTime();
        Malware.restore(level, core); // hoofdstuk 133: wat malware even uitzette, weer aan (altijd, ook zonder server)
        if ((now + core.getBlockPos().hashCode()) % REFRESH_DEVICES == 0) {
            // Hoofdstuk 158: eerst de namen van DLA's poort in het netwerkboek, dan het telefoonboek daaruit.
            com.senne.imttech.structures.TowerGuards.refreshDlaDevices(level, core); // een kern van niemand (hoofdstuk 54)
            LogicDevices.refresh(level, core);
        }
        boolean hasPrograms = !core.logic().programs().isEmpty();
        Runtime runtime = RUNTIMES.get(GlobalPos.of(level.dimension(), core.getBlockPos()));
        if (!hasPrograms && runtime == null) {
            return;
        }
        if (runtime == null) {
            runtime = runtime(level, core);
        }
        if (now >= runtime.reportedReset) {
            runtime.reported.clear();
            runtime.reportedReset = now + 1200;
        }
        LogicServer.Stats stats = LogicServer.stats(level, core);
        if (!stats.online()) {
            if (runtime.wasOnline && (!runtime.running.isEmpty() || !runtime.queue.isEmpty())) {
                core.logEvent(EventLog.Type.LOGIC, "Server offline: " + (runtime.running.size() + runtime.queue.size())
                        + " running diagrams stopped (" + stats.problem() + ")");
            }
            runtime.running.clear();
            runtime.queue.clear();
            Malware.drop(level, core); // hoofdstuk 133
            runtime.wasOnline = false;
            return;
        }
        runtime.wasOnline = true;
        Malware.tick(level, core); // hoofdstuk 133: wat malware straks doet, en malware die begint
        dropStale(core, runtime);
        timers(level, core, runtime, stats, now);
        deviceWatch(level, core, runtime, stats, now);
        // Uit de rij: zoveel als het RAM toelaat, als hun reactietijd voorbij is.
        while (!runtime.queue.isEmpty() && runtime.running.size() < stats.maxRuns() && runtime.queue.peekFirst().startAt <= now) {
            Run run = runtime.queue.removeFirst();
            run.machine.wakeAt(now);
            runtime.running.add(run);
        }
        Iterator<Run> it = runtime.running.iterator();
        while (it.hasNext()) {
            Run run = it.next();
            // Hoofdstuk 133: malware waarvan het programma weg is of uit staat, stopt meteen (ook midden in een lus).
            if (run.program.kind() == ProgramKind.MALWARE && !Malware.awake(core, run.program)) {
                it.remove();
                continue;
            }
            if (run.machine.wakeAt() <= now && step(level, core, runtime, run, now)) {
                it.remove();
                if (run.program.kind() == ProgramKind.MALWARE && run.context.trigger() == Op.INSTALLED) {
                    Malware.installFinished(core, run.program); // hoofdstuk 133
                }
            }
        }
    }

    /**
     * Hoofdstuk 136: runs van een serverdiagram dat je uitzette, weggooide of opnieuw bewaarde, stoppen meteen, ook een
     * lus met wait die nog bezig was. Eerst maakte een uitgezet diagram nog af waar het mee bezig was, zodat een
     * {@code while true:}-lus met {@code playsound(...)} nooit meer stopte. Een diagram is een vaste waarde (LogicProgram):
     * bij elke verandering (aan, uit, bewaren) komt er een nieuw in de lijst van de kern, dus "is het nog hetzelfde?" is
     * genoeg. Runs van een Training End-blok (die hun programma niet uit die lijst halen) laten we met rust.
     */
    private static void dropStale(SecurityCoreBlockEntity core, Runtime runtime) {
        LogicStore store = core.logic();
        if (runtime.store != store) {
            // De kern kwam terug van de schijf (een stuk wereld dat opnieuw laadde): dezelfde diagrammen, nieuwe objecten.
            // Dan wijzen de runs naar de nieuwe, als de code dezelfde is; anders stoppen ze hieronder. (Gevonden door de
            // nalezing: eerst stopte elke wachtende run bij het herladen.)
            runtime.store = store;
            runtime.queue.forEach(run -> rebind(store, run));
            runtime.running.forEach(run -> rebind(store, run));
        }
        if (runtime.queue.isEmpty() && runtime.running.isEmpty()) {
            return;
        }
        runtime.queue.removeIf(run -> stale(core, run));
        runtime.running.removeIf(run -> stale(core, run));
    }

    private static void rebind(LogicStore store, Run run) {
        if (run.program.kind() != com.senne.imttech.logic.program.ProgramKind.SERVER) {
            return;
        }
        LogicProgram now = store.program(run.program.name());
        if (now != null && now.kind() == run.program.kind() && now.source().equals(run.program.source())
                && now.graph().size() == run.program.graph().size()) {
            run.program = now; // dezelfde code: hij loopt gewoon verder (tenzij het diagram uit staat)
        }
    }

    private static boolean stale(SecurityCoreBlockEntity core, Run run) {
        if (run.program.kind() != com.senne.imttech.logic.program.ProgramKind.SERVER) {
            return false;
        }
        LogicProgram current = core.logic().program(run.program.name());
        return current != run.program || !current.enabled();
    }

    /** De timers ("when every(10):") die nu afgaan. */
    private static void timers(ServerLevel level, SecurityCoreBlockEntity core, Runtime runtime, LogicServer.Stats stats, long now) {
        if (runtime.timerRevision != core.logic().revision()) {
            runtime.timers.clear();
            runtime.timerRevision = core.logic().revision();
        }
        for (LogicProgram program : runnable(core, stats)) {
            for (LogicGraph.Node node : program.graph().nodes()) {
                if (node.op != Op.EVERY) {
                    continue;
                }
                String key = program.name() + "#" + node.id;
                long interval = Math.max(20, Math.round(node.number * 20));
                Long next = runtime.timers.get(key);
                if (next == null) {
                    runtime.timers.put(key, now + interval);
                } else if (now >= next) {
                    runtime.timers.put(key, now + interval);
                    if (allowTrigger(level, core, runtime, now, program)) {
                        enqueue(level, core, runtime, newRun(core, runtime, program, node.next, Context.plain(Op.EVERY, ""),
                                now + stats.reactionTicks()));
                    }
                }
            }
        }
    }

    /**
     * Loopt de blokjes van een run af tot hij moet wachten of klaar is. Geeft true als hij klaar is.
     */
    private static boolean step(ServerLevel level, SecurityCoreBlockEntity core, Runtime runtime, Run run, long now) {
        boolean done = run.machine.step(new ServerHost(level, core, runtime, run), now, STEPS_PER_TICK);
        runtime.steps += run.machine.takeSteps(); // voor de CPU-meter van het datacenter
        return done;
    }

    // ================================================================ Een if

    private static boolean check(ServerLevel level, SecurityCoreBlockEntity core, Runtime runtime, Run run, LogicGraph.Node node) {
        Expr condition = ExprCache.get(node.text, run.context.trigger());
        if (condition == null) {
            report(level, core, runtime, EventLog.Type.LOGIC, "\"" + name(core, run) + "\": "
                    + (run.program.locked() ? LOCKED_PROBLEM : "the check \"" + node.text + "\" is not valid, so it counts as no"));
            return false;
        }
        return ExprCache.test(condition, facts(level, core, run));
    }

    /**
     * De gegevens voor een voorwaarde of een waarde: wat er gebeurde (de kaart, de code, de speler), of
     * het nacht is, de apparaten, en de namen (variabelen) van deze run.
     */
    private static Expr.Facts facts(ServerLevel level, SecurityCoreBlockEntity core, Run run) {
        Context context = run.context;
        return new Expr.Facts() {
            @Override
            public Object value(String variable) {
                // Hoofdstuk 115: een lezer weet niet wie het was. Hoofdstuk 139: een codepaneel ook niet, en of het de
                // eigenaar of een vertrouwde speler was (player.trusted, player.owner) weet een diagram nooit meer.
                if (variable.startsWith("player.") && (!variable.equals("player.name")
                        || context.trigger() == Op.KEYCARD || context.trigger() == Op.CODEPANEL)) {
                    return noPlayer(level, core, run, variable);
                }
                return switch (variable) {
                    case "card.number" -> (double) (context.card() == null ? 0 : context.card().number());
                    case "card.valid" -> context.cardValid();
                    case "card.name" -> context.card() == null ? "" : context.card().label();
                    case "code" -> context.code();
                    case "lever.on" -> context.leverOn();
                    // De autorisatiecode (hoofdstuk 49): na een codepaneel wat het paneel vond; de code zelf altijd.
                    case "auth.valid" -> context.authValid();
                    case "auth.old" -> context.authOld();
                    case "auth.code" -> core.authCode();
                    case "request.accepted" -> context.requestAccepted();
                    case "player.name" -> context.playerName();
                    // Na when seen: (hoofdstuk 146): de speler die de camera zag.
                    case "seen.name" -> context.trigger() == Op.SEEN ? context.playerName() : "";
                    case "seen.trusted" -> context.trigger() == Op.SEEN && context.trusted();
                    case "seen.camera" -> context.trigger() == Op.SEEN ? context.source() : "";
                    case "recognized.name" -> context.trigger() == Op.RECOGNIZED ? context.playerName() : "";
                    case "recognized.trusted" -> context.trigger() == Op.RECOGNIZED && context.trusted();
                    case "recognized.camera" -> context.trigger() == Op.RECOGNIZED ? context.source() : "";
                    case "is_night" -> level.isNight();
                    case "is_day" -> !level.isNight();
                    // Na when message(...) (hoofdstuk 23): de robot die het stuurde.
                    case "sender.name" -> context.trigger() == Op.MESSAGE ? context.source() : "";
                    case "sender.x" -> context.sourcePos() == null ? 0.0 : (double) context.sourcePos().getX();
                    case "sender.y" -> context.sourcePos() == null ? 0.0 : (double) context.sourcePos().getY();
                    case "sender.z" -> context.sourcePos() == null ? 0.0 : (double) context.sourcePos().getZ();
                    // Na een trainingstrigger (hoofdstuk 26). Daarbuiten: een oud programma kan een eigen naam "lives"
                    // of "hits" hebben (van voor deze woorden bestonden); dan geldt die.
                    case "trainee" -> context.training() != null ? context.training().trainee() : own(run, variable, "");
                    case "lives" -> context.training() != null ? (Object) (double) context.training().lives() : own(run, variable, 0.0);
                    case "hits" -> context.training() != null ? (Object) (double) context.training().hits() : own(run, variable, 0.0);
                    case "passed" -> context.training() != null ? (Object) context.training().passed() : own(run, variable, false);
                    // Na when logged: (hoofdstuk 138): de nieuwe regel en zijn soort ("login_fail", "trap", ...).
                    case "log.text" -> context.trigger().isLogEvent() ? context.source() : "";
                    case "log.kind" -> context.trigger().isLogEvent() ? context.code() : "";
                    // Na when device_offline: (hoofdstuk 151).
                    case "device.name" -> context.trigger() == Op.DEVICE_OFFLINE ? context.source() : "";
                    case "device.status" -> context.trigger() == Op.DEVICE_OFFLINE ? context.code() : "";
                    // Na when network_intrusion (hoofdstuk 148).
                    case "intrusion.result" -> context.trigger() == Op.NETWORK_INTRUSION ? context.code() : "";
                    case "intrusion.mac" -> context.trigger() == Op.NETWORK_INTRUSION ? context.source() : "";
                    case "intrusion.x" -> context.trigger() == Op.NETWORK_INTRUSION && context.sourcePos() != null ? (double) context.sourcePos().getX() : 0.0;
                    case "intrusion.y" -> context.trigger() == Op.NETWORK_INTRUSION && context.sourcePos() != null ? (double) context.sourcePos().getY() : 0.0;
                    case "intrusion.z" -> context.trigger() == Op.NETWORK_INTRUSION && context.sourcePos() != null ? (double) context.sourcePos().getZ() : 0.0;
                    // Hoofdstuk 133: de keylogger van malware, en de nieuwe regel na when logged:.
                    case "typed_password" -> context.trigger() == Op.PASSWORD_TYPED ? context.code() : "";
                    default -> variable.startsWith("victim.") ? Malware.victim(level, core, variable) : false;
                };
            }

            @Override
            public boolean isOn(String device) {
                return LogicDevices.isOn(level, core, device);
            }

            @Override
            public @Nullable Object variable(String name) {
                return run.machine.variable(name);
            }

            /** {@code active("Wave 1")} (hoofdstuk 26): hoeveel robots en drones van die squad nu aan staan. */
            @Override
            public Object active(String name) {
                return (double) BotLink.active(level, core, name);
            }

            /**
             * {@code card.in_group("security")} (25 oktober): een geldige kaart die zelf in die groep zit, of in een groep
             * die (ergens) in die groep zit. Hoofdletters maken niet uit.
             */
            @Override
            public boolean inGroup(String group) {
                return context.cardValid() && core.logic().isInsideAny(context.cardGroups(), group);
            }
        };
    }

    /**
     * player.name in een run die bij een keycardlezer of een codepaneel begon (hoofdstuk 115 en 139): de lezer weet niet
     * wie de kaart vasthoudt en het paneel niet wie de code intikte, dus er is geen naam (""). En player.trusted of
     * player.owner, na welke trigger ook (hoofdstuk 139): die bestaan niet meer, dus niemand is vertrouwd of eigenaar
     * (false). Een nieuw diagram kun je zo niet eens bewaren (de controle zegt het al); een diagram van vóór deze update
     * draait nog, en dan zegt het logboek (hooguit één keer per minuut) waarom zijn check nu nee zegt, met dezelfde
     * woorden als de controle.
     */
    private static Object noPlayer(ServerLevel level, SecurityCoreBlockEntity core, Run run, String variable) {
        Expr.Variable known = Expr.Variable.byName(variable);
        String why = known == null ? "does not exist" : known.notAllowedAfter(run.context.trigger());
        report(level, core, runtime(level, core), EventLog.Type.LOGIC, "\"" + run.program.name() + "\": " + variable + " " + why);
        return variable.equals("player.name") ? "" : false;
    }

    /** De eigen naam {@code name} van dit programma (een variabele), of {@code fallback} als het die niet heeft. */
    private static Object own(Run run, String name, Object fallback) {
        Object value = run.machine.variable(name);
        return value != null ? value : fallback;
    }

    // ================================================================ Een actie

    private static void act(ServerLevel level, SecurityCoreBlockEntity core, Runtime runtime, Run run, LogicGraph.Node node) {
        Context context = run.context;
        if (run.program.kind() == ProgramKind.MALWARE) {
            malware(level, core, runtime, run, node);
            return;
        }
        switch (node.op) {
            case ON, OFF, TOGGLE, PULSE -> {
                ImtRedstone.Op op = switch (node.op) {
                    case ON -> ImtRedstone.Op.ON;
                    case OFF -> ImtRedstone.Op.OFF;
                    case TOGGLE -> ImtRedstone.Op.TOGGLE;
                    default -> ImtRedstone.Op.PULSE;
                };
                // Berekende seconden (pulse("Lamp", delay)) houden we tussen 0,05 en 60 s.
                double seconds = node.op == Op.PULSE && !node.expr.isEmpty()
                        ? Math.max(Op.PULSE.minNumber(), Math.min(Op.PULSE.maxNumber(), number(level, core, run, node.expr)))
                        : node.number;
                int pulseTicks = (int) Math.max(1, Math.round(seconds * 20));
                String device = deviceName(level, core, run, node);
                if (LogicDevices.switchByName(level, core, device, op, pulseTicks) == 0) {
                    // Hoofdstuk 136: een speaker schakel je niet meer aan of uit; hij speelt wat playsound of playtext zegt.
                    report(level, core, runtime, EventLog.Type.LOGIC, "\"" + run.program.name() + "\": "
                            + (com.senne.imttech.alarm.AlarmSpeakers.hasSpeaker(level, core, device)
                            ? "\"" + device + "\" is a speaker: it can't be switched on or off. Use playsound(\"sound\", \""
                            + device + "\") or playtext(\"text\", \"" + device + "\")"
                            : "there is no device called \"" + device + "\" in this network"));
                }
            }
            case ACCEPT, DENY -> {
                // Hoofdstuk 158: een lezer die een andere kern hierheen forwardt, staat misschien in een andere wereld.
                ServerLevel at = context.sourceDim() == null ? level : level.getServer().getLevel(context.sourceDim());
                if (context.sourcePos() != null && at != null) {
                    boolean ok = node.op == Op.ACCEPT;
                    InputDeviceBlock.flash(at, context.sourcePos(), ok ? InputLight.OK : InputLight.DENIED);
                    // Het antwoord loopt als een vakje van de kern terug naar de lezer (hoofdstuk 38).
                    com.senne.imttech.lan.CableTraffic.signal(at, context.sourcePos(), false);
                    at.playSound(null, context.sourcePos(), ok ? ModSounds.IMT_CONFIRM.get() : ModSounds.IMT_DENIED.get(),
                            SoundSource.BLOCKS, 0.7f, 1.0f);
                }
            }
            case SAY -> {
                String message = message(level, core, run, node);
                core.logEvent(EventLog.Type.LOGIC, message, context.device(), context.cardGroups());
                core.addMessage(message, false);
                ServerPlayer owner = owner(level, core);
                if (owner != null) {
                    ImtServer.send(owner, Component.literal(message), ImtMessagePayload.Level.INFO);
                }
            }
            // Hoofdstuk 140: je eigen regel hoort bij het apparaat waar dit when mee begon (en bij de groepen van de kaart).
            case LOG -> core.writeLog(message(level, core, run, node), context.device(), context.cardGroups());
            case ALARM -> alarm(level, core, context, message(level, core, run, node));
            // Hoofdstuk 138: in when logged: deze regel markeren (rood in Logs, en I.M.T waarschuwt).
            case FLAG -> flag(level, core, context.logEntry(), message(level, core, run, node));
            case ORDER -> order(level, core, runtime, run, node);
            case PLAYSOUND, PLAYTEXT -> speaker(level, core, runtime, run, node);
            case PORT -> port(level, core, runtime, run, node);
            // Hoofdstuk 154: de training van deze kern beeindigen (geslaagd) of een regel in zijn rapport zetten.
            case ENDGAME -> com.senne.imttech.training.Training.endGame(level, core);
            case RAPORTLOG -> com.senne.imttech.training.Training.reportLog(core, message(level, core, run, node));
            case ACTIVATE, DEACTIVATE -> {
                String robot = deviceName(level, core, run, node);
                BotLink.Result result = BotLink.switchOn(level, core, robot, node.op == Op.ACTIVATE);
                robotProblem(level, core, runtime, run, robot, result);
            }
            default -> { }
        }
    }

    /**
     * Een blokje van malware (hoofdstuk 133). Wat hij doet, gebeurt pas na een wachttijd (zie Malware.act): zolang wacht zijn
     * programma. Malware zonder kern-plek (zou niet mogen) doet niets.
     */
    private static void malware(ServerLevel level, SecurityCoreBlockEntity core, Runtime runtime, Run run, LogicGraph.Node node) {
        Infection infection = core.logic().infectionOf(run.program);
        if (infection == null || !Malware.handles(node.op)) {
            return;
        }
        String text = switch (node.op) {
            case SEND, STEAL_FILE, WIPE -> message(level, core, run, node);
            case DISABLE, ON, OFF, TOGGLE, PULSE -> deviceName(level, core, run, node);
            default -> "";
        };
        double number = switch (node.op) {
            case DISABLE -> node.expr.isEmpty() ? node.number : number(level, core, run, node.expr);
            case PULSE -> node.expr.isEmpty() ? node.number : number(level, core, run, node.expr);
            default -> 0;
        };
        if (node.op == Op.DISABLE && !com.senne.imttech.logic.program.Checks.DISABLE_KINDS.contains(text)) {
            report(level, core, runtime, EventLog.Type.LOGIC, "\"" + name(core, run) + "\": " + LOCKED_PROBLEM);
            return;
        }
        long delay = Malware.act(level, core, infection, node, text, number);
        run.machine.wakeAt(level.getGameTime() + delay);
    }

    /**
     * De naam van het apparaat of de robot van dit blokje: gewone tekst, of (hoofdstuk 43) wat de code in
     * {@code textExpr} nu oplevert ({@code pulse(door, 3)} met {@code door} een parameter).
     */
    private static String deviceName(ServerLevel level, SecurityCoreBlockEntity core, Run run, LogicGraph.Node node) {
        if (node.textExpr.isEmpty()) {
            return node.text;
        }
        Expr expr = ExprCache.value(node.textExpr);
        return expr == null ? node.textExpr : Expr.text(ExprCache.eval(expr, facts(level, core, run)));
    }

    /**
     * {@code order("Guard 1", "attack")} of met een plek erbij: de robot begint zijn {@code when ordered("attack"):}
     * (hoofdstuk 23). Een robot die niet geladen is, krijgt hem als hij terug is.
     */
    private static void order(ServerLevel level, SecurityCoreBlockEntity core, Runtime runtime, Run run, LogicGraph.Node node) {
        List<Expr> exprs = ExprCache.values(node.expr);
        if (exprs == null || exprs.size() < 2) {
            report(level, core, runtime, EventLog.Type.LOGIC, "\"" + run.program.name() + "\": "
                    + (run.program.locked() ? LOCKED_PROBLEM : "the order " + node.expr + " is not valid"));
            return;
        }
        Expr.Facts facts = facts(level, core, run);
        List<Object> values = new ArrayList<>();
        for (Expr expr : exprs) {
            values.add(ExprCache.eval(expr, facts));
        }
        String robot = Expr.text(values.get(0));
        BlockPos place = values.size() >= 5 ? BlockPos.containing(toNumber(values.get(2)), toNumber(values.get(3)), toNumber(values.get(4)))
                : null;
        robotProblem(level, core, runtime, run, robot, BotLink.order(level, core, robot, Expr.text(values.get(1)), place));
    }

    /**
     * Hoofdstuk 136: {@code playsound("siren", "Speaker 1")} of {@code playtext("Alarm armed", "all")}. Beide waarden
     * mogen berekend zijn ({@code f"Speaker {i}"}); zonder speaker: alle speakers. Het script wacht niet. Lukt het niet,
     * dan een regel in het logboek (niet elke seconde dezelfde, zie report).
     */
    private static void speaker(ServerLevel level, SecurityCoreBlockEntity core, Runtime runtime, Run run, LogicGraph.Node node) {
        List<Expr> exprs = ExprCache.values(node.expr);
        if (exprs == null || exprs.isEmpty()) {
            report(level, core, runtime, EventLog.Type.LOGIC, "\"" + run.program.name() + "\": "
                    + (run.program.locked() ? LOCKED_PROBLEM : node.op.code() + "(" + node.expr + ") is not valid"));
            return;
        }
        Expr.Facts facts = facts(level, core, run);
        String what = Expr.text(ExprCache.eval(exprs.get(0), facts));
        String target = exprs.size() > 1 ? Expr.text(ExprCache.eval(exprs.get(1), facts)) : com.senne.imttech.alarm.AlarmSpeakers.ALL;
        com.senne.imttech.alarm.AlarmSpeakers.Result result = node.op == Op.PLAYSOUND
                ? com.senne.imttech.alarm.AlarmSpeakers.playSound(level, core, what, target)
                : com.senne.imttech.alarm.AlarmSpeakers.playText(level, core, what, target);
        String problem = switch (result) {
            case NO_SPEAKER -> target.isBlank() || target.strip().equalsIgnoreCase(com.senne.imttech.alarm.AlarmSpeakers.ALL)
                    ? "there is no speaker on this network" : "there is no speaker called \"" + target + "\" on this network";
            case NO_SOUND -> "there is no sound called \"" + what + "\" in " + com.senne.imttech.security.os.VirtualFs.SOUNDS
                    + " (upload one in Files, or use \"default\")";
            case OFFLINE -> "the speaker has no power or no network cable";
            default -> null;
        };
        if (problem != null) {
            report(level, core, runtime, EventLog.Type.LOGIC, "\"" + run.program.name() + "\": " + problem);
        }
    }

    /**
     * Hoofdstuk 148: {@code port("Switch 1", 3, false)}, jouw lockdown: één poort van een Network Switch aan of uit. De waarden
     * mogen berekend zijn. Lukt het niet (geen switch met die naam, een poort buiten 1 tot en met 6), dan een regel in het
     * logboek.
     */
    private static void port(ServerLevel level, SecurityCoreBlockEntity core, Runtime runtime, Run run, LogicGraph.Node node) {
        List<Expr> exprs = ExprCache.values(node.expr);
        if (exprs == null || exprs.size() != 3) {
            report(level, core, runtime, EventLog.Type.LOGIC, "\"" + run.program.name() + "\": "
                    + (run.program.locked() ? LOCKED_PROBLEM : "port(" + node.expr + ") is not valid"));
            return;
        }
        Expr.Facts facts = facts(level, core, run);
        String name = Expr.text(ExprCache.eval(exprs.get(0), facts));
        int number = (int) Math.round(toNumber(ExprCache.eval(exprs.get(1), facts)));
        Object on = ExprCache.eval(exprs.get(2), facts);
        String problem = com.senne.imttech.security.SecurityDevices.switchPortByName(level, core, name, number, Boolean.TRUE.equals(on));
        if (problem != null) {
            report(level, core, runtime, EventLog.Type.LOGIC, "\"" + run.program.name() + "\": " + problem);
        }
    }

    /** Hoofdstuk 148: een lockdown werd gestart door een inbraak op de kabel (zie CableTaps). Geeft terug hoeveel when-blokken erop pasten. */
    public static int networkIntrusion(ServerLevel level, SecurityCoreBlockEntity core, String mac, String result, BlockPos cable) {
        return fire(level, core, Op.NETWORK_INTRUSION, "", new Context(Op.NETWORK_INTRUSION, mac, cable.immutable(), null, "",
                false, false, null, false, result));
    }

    private static double toNumber(Object value) {
        return value instanceof Double number ? number : 0;
    }

    /** Lukte het niet om een robot aan te sturen? Dan een regel in het logboek. */
    private static void robotProblem(ServerLevel level, SecurityCoreBlockEntity core, Runtime runtime, Run run, String robot,
                                     BotLink.Result result) {
        String problem = switch (result) {
            case UNKNOWN -> "there is no robot, drone or squad called \"" + robot + "\" in this network's area";
            case NOT_CONNECTED -> robot + " has no connection with this server (it belongs to someone else)";
            default -> null;
        };
        if (problem != null) {
            report(level, core, runtime, EventLog.Type.LOGIC, "\"" + run.program.name() + "\": " + problem);
        }
    }

    /** Zo lang mag een berekend bericht (say, log, alarm) hooguit zijn. */
    private static final int MAX_MESSAGE = 200;

    /**
     * Het bericht van say, log of alarm: de tekst, of (hoofdstuk 20) wat de berekening nu oplevert
     * ({@code say("Count: " + count)}).
     */
    private static String message(ServerLevel level, SecurityCoreBlockEntity core, Run run, LogicGraph.Node node) {
        if (node.expr.isEmpty()) {
            return node.text;
        }
        Expr expr = ExprCache.value(node.expr);
        String text = expr == null ? node.expr : Expr.text(ExprCache.eval(expr, facts(level, core, run)));
        return text.length() > MAX_MESSAGE ? text.substring(0, MAX_MESSAGE) : text;
    }

    /** Een berekend getal (de seconden van pulse); 0 als het geen getal is. */
    private static double number(ServerLevel level, SecurityCoreBlockEntity core, Run run, String text) {
        Expr expr = ExprCache.value(text);
        return expr != null && ExprCache.eval(expr, facts(level, core, run)) instanceof Double value ? value : 0;
    }

    /**
     * Alarm: een rode regel in het logboek, I.M.T waarschuwt de eigenaar (waar hij ook is), een
     * bel bij de kern, en de beveiliging jaagt een tijdje op de speler die het veroorzaakte (als dat
     * geen vriend is), ook als "attack players" uit staat.
     *
     * Na een kaart (hoofdstuk 115) weet de server niet wie het was: dan komt er geen naam achter het alarm, en is die speler
     * voor de server niet vertrouwd. De beveiliging jaagt dan op wie er stond, maar een vriend van de kern is nooit een
     * indringer (SecurityCores.isIntruder kijkt dat eerst na): op jou en je vertrouwde spelers schiet ze dus toch niet.
     */
    static void alarm(ServerLevel level, SecurityCoreBlockEntity core, Context context, String text) {
        String who = context.player() != null && !context.playerName().isEmpty() ? " (" + context.playerName() + ")" : "";
        // Geen gebeurtenis: anders kon when emergency: met alarm() zichzelf eindeloos starten.
        core.logEvent(EventLog.Type.ALARM, text + who, context.device(), context.cardGroups(), null);
        core.addMessage(text + who, true);
        level.playSound(null, core.getBlockPos(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2.0f, 0.6f);
        ServerPlayer owner = owner(level, core);
        if (owner != null) {
            ImtServer.send(owner, Component.translatable("logic.imttech.alarm", core.hostname(), text + who),
                    ImtMessagePayload.Level.ALERT);
        }
        if (context.player() != null && !context.trusted()) {
            core.hunt(context.player(), level.getGameTime() + ALARM_HUNT);
        }
    }

    private static @Nullable ServerPlayer owner(ServerLevel level, SecurityCoreBlockEntity core) {
        return core.ownerId() == null || level.getServer() == null ? null : level.getServer().getPlayerList().getPlayer(core.ownerId());
    }

    /** Een melding in het logboek, maar dezelfde hooguit één keer per minuut. */
    private static void report(ServerLevel level, SecurityCoreBlockEntity core, Runtime runtime, EventLog.Type type, String text) {
        if (runtime.reported.add(text)) {
            core.logEvent(type, text);
            core.addMessage(text, false); // niet in het logboek, maar je moet een fout in je code wel zien
        }
    }

    // ================================================================ Een robot via zijn verbinding (hoofdstuk 23)

    /**
     * Een robot zegt iets via zijn verbinding: {@code say} (I.M.T vertelt het de eigenaar), {@code log} of
     * {@code alarm}. In het logboek staat zijn naam ervoor: "Guard 1: Intruder!".
     */
    public static void robotMessage(ServerLevel level, SecurityCoreBlockEntity core, String robot, Op op, String text) {
        String line = robot + ": " + (text.length() > MAX_MESSAGE ? text.substring(0, MAX_MESSAGE) : text);
        switch (op) {
            case SAY -> {
                core.logEvent(EventLog.Type.LOGIC, line, robot, java.util.List.of());
                core.addMessage(line, false);
                ServerPlayer owner = owner(level, core);
                if (owner != null) {
                    ImtServer.send(owner, Component.literal(line), ImtMessagePayload.Level.INFO);
                }
            }
            case LOG -> core.writeLog(line, robot, java.util.List.of());
            case ALARM -> alarm(level, core, Context.plain(Op.ALARM, robot), line);
            default -> { }
        }
    }

    /**
     * Een robot schakelt een apparaat van zijn basis (on, off, toggle of pulse), zoals een diagram dat doet.
     * Geeft false als er geen apparaat met die naam is.
     */
    public static boolean robotSwitch(ServerLevel level, SecurityCoreBlockEntity core, Op op, String device, double seconds) {
        ImtRedstone.Op redstone = switch (op) {
            case ON -> ImtRedstone.Op.ON;
            case OFF -> ImtRedstone.Op.OFF;
            case TOGGLE -> ImtRedstone.Op.TOGGLE;
            default -> ImtRedstone.Op.PULSE;
        };
        double clamped = Math.max(Op.PULSE.minNumber(), Math.min(Op.PULSE.maxNumber(), seconds));
        return LogicDevices.switchByName(level, core, device, redstone, (int) Math.max(1, Math.round(clamped * 20))) > 0;
    }

    /**
     * Een robot stuurt de server een bericht ({@code send("intruder")}): elke {@code when message("intruder"):}
     * begint, met {@code sender.name} en {@code sender.x/y/z}. Geeft terug hoeveel when-blokken erop pasten.
     */
    public static int robotSend(ServerLevel level, SecurityCoreBlockEntity core, String robot, BlockPos where, String message) {
        return fire(level, core, Op.MESSAGE, message, Context.fromRobot(robot, where));
    }

    // ================================================================ Voor de desktop en de tests

    /** Hoeveel runs er nu bezig zijn, hoeveel er in de rij staan, en hoeveel daarvan al mogen maar op RAM wachten. */
    public static int[] load(ServerLevel level, SecurityCoreBlockEntity core) {
        Runtime runtime = RUNTIMES.get(GlobalPos.of(level.dimension(), core.getBlockPos()));
        if (runtime == null) {
            return new int[] {0, 0, 0};
        }
        // Hoofdstuk 64: in de rij staan runs die nog op de reactietijd van de server wachten, en runs die al mogen maar
        // geen plaats in het RAM vinden. Alleen die laatste wachten echt op RAM.
        long now = level.getGameTime();
        int ready = 0;
        for (Run run : runtime.queue) {
            if (run.startAt <= now) {
                ready++;
            }
        }
        return new int[] {runtime.running.size(), runtime.queue.size(), ready};
    }

    /**
     * Hoeveel werk (blokjes en triggers) deze server deed sinds de vorige keer dat je het vroeg, en
     * begint weer bij 0. Zo meet het datacenter hoe hard de CPU's werken.
     */
    public static int takeSteps(ServerLevel level, SecurityCoreBlockEntity core) {
        Runtime runtime = RUNTIMES.get(GlobalPos.of(level.dimension(), core.getBlockPos()));
        if (runtime == null) {
            return 0;
        }
        int steps = runtime.steps;
        runtime.steps = 0;
        return steps;
    }

    /** De namen van de diagrammen die nu bezig zijn (een diagram dat twee keer bezig is, staat er twee keer in). */
    public static List<String> runningNames(ServerLevel level, SecurityCoreBlockEntity core) {
        Runtime runtime = RUNTIMES.get(GlobalPos.of(level.dimension(), core.getBlockPos()));
        List<String> names = new ArrayList<>();
        if (runtime != null) {
            for (Run run : runtime.running) {
                names.add(name(core, run)); // malware: "Mine car (#4711)" (hoofdstuk 133: een spoor in Monitor)
            }
        }
        return names;
    }

    /** Voor de tests (Malware.hurry): malware die op zijn actie wacht, gaat nu verder. */
    public static void wakeMalware(ServerLevel level, SecurityCoreBlockEntity core) {
        Runtime runtime = RUNTIMES.get(GlobalPos.of(level.dimension(), core.getBlockPos()));
        if (runtime == null) {
            return;
        }
        long now = level.getGameTime();
        for (Run run : runtime.running) {
            if (run.program.kind() == ProgramKind.MALWARE && run.machine.wakeAt() > now) {
                run.machine.wakeAt(now);
            }
        }
    }

    /** Stopt alles wat op deze server bezig is (bij een overname, of als de kern weg is). */
    public static void stop(ServerLevel level, BlockPos core) {
        RUNTIMES.remove(GlobalPos.of(level.dimension(), core));
        LAST_FLAG_ALERT.remove(GlobalPos.of(level.dimension(), core));
    }

    public static void clear() {
        RUNTIMES.clear();
        LAST_FLAG_ALERT.clear();
        ExprCache.clear();
    }
}
