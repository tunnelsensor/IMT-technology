package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.bypass.Bypass;
import com.senne.imttech.bypass.CircuitPuzzle;
import com.senne.imttech.bypass.PanelOrders;
import com.senne.imttech.bypass.WireTangle;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.logic.InputDeviceBlock;
import com.senne.imttech.logic.InputDeviceBlockEntity;
import com.senne.imttech.logic.InputLight;
import com.senne.imttech.logic.KeycardData;
import com.senne.imttech.logic.KeycardItem;
import com.senne.imttech.logic.LogicEvents;
import com.senne.imttech.logic.PanelCodes;
import com.senne.imttech.logic.program.GraphConverter;
import com.senne.imttech.logic.program.LogicProgram;
import com.senne.imttech.logic.program.ScriptParser;
import com.senne.imttech.network.BypassPayload;
import com.senne.imttech.network.LaserActionPayload;
import com.senne.imttech.network.OsActionPayload;
import com.senne.imttech.network.PocketPayload;
import com.senne.imttech.pickpocket.Pickpocket;
import com.senne.imttech.redstone.Relay;
import com.senne.imttech.redstone.RelayBlock;
import com.senne.imttech.registry.ModAttachments;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.os.EventLog;
import com.senne.imttech.security.os.SecurityOs;
import com.senne.imttech.shield.LaserEmitterBlock;
import com.senne.imttech.shield.LaserEmitterBlockEntity;
import com.senne.imttech.shield.LaserEmitterItem;
import com.senne.imttech.shield.LaserEmitters;
import com.senne.imttech.station.ChargerBlockEntity;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor inbreken (hoofdstuk 12 van het plan): de Bypass Kit, het stroomcircuit van een
 * keycardlezer, de vingerafdrukken en de volgorde van een codepaneel, en zakkenrollen. Sinds
 * hoofdstuk 33 ook de draden van een laserzender doorknippen.
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class BypassGameTests {
    private BypassGameTests() {}

    private static final String ARENA = "empty";

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    // ================================================================ Het stroomcircuit zelf

    /**
     * Honderden rasters: altijd op te lossen, nooit al klaar of al op ALARM aan het begin, even groot als
     * in de config (sinds 25 oktober altijd zoals het oude niveau 5), en hetzelfde getal geeft precies
     * hetzelfde raster (dat moet: de server maakt het raster zelf na om je oplossing te controleren).
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "bypass_circuit")
    public static void bypass_circuits_always_solvable(GameTestHelper helper) {
        {
            int dangerous = 0;
            for (long seed = 0; seed < 1000; seed++) {
                CircuitPuzzle puzzle = CircuitPuzzle.generate(seed * 7919L - 12345L);
                String which = "Getal " + seed + ": ";
                check(puzzle.columns() == Math.round(ImtConfig.Bypass.CIRCUIT_COLUMNS) && puzzle.rows() == Math.round(ImtConfig.Bypass.CIRCUIT_ROWS),
                        which + "het raster is " + puzzle.columns() + " x " + puzzle.rows());
                check(puzzle.alarms().size() == Math.round(ImtConfig.Bypass.CIRCUIT_ALARMS),
                        which + puzzle.alarms().size() + " ALARM-punten in plaats van " + Math.round(ImtConfig.Bypass.CIRCUIT_ALARMS));
                CircuitPuzzle.Signal begin = puzzle.signal(puzzle.start());
                check(!begin.accepted() && begin.alarms().isEmpty(), which + "het begint al opgelost of op ALARM");
                CircuitPuzzle.Signal solved = puzzle.signal(puzzle.solution());
                check(solved.solved(), which + "de oplossing komt niet bij ACCEPT, of raakt ALARM");
                CircuitPuzzle again = CircuitPuzzle.generate(seed * 7919L - 12345L);
                check(Arrays.equals(again.start(), puzzle.start()) && again.cardRow() == puzzle.cardRow()
                        && again.acceptRow() == puzzle.acceptRow() && again.alarms().equals(puzzle.alarms()),
                        which + "hetzelfde getal gaf een ander raster");
                for (int cell = 0; cell < puzzle.cells(); cell++) {
                    check(again.shape(cell) == puzzle.shape(cell), which + "hetzelfde getal gaf andere stukjes");
                }
                if (alarmOneTurnAway(puzzle)) {
                    dangerous++;
                }
            }
            // ALARM moet echt gevaarlijk zijn: meestal raak je hem met één verkeerde draai van een stukje
            // op het pad (zo staat het in het plan: "draai het stukje binnen 1 seconde weg").
            check(dangerous >= 1000 * 6 / 10, "Maar in " + dangerous
                    + " van de 1000 rasters raak je ALARM met één verkeerde draai op het pad");
        }
        // Wat een speler terugstuurt moet precies passen: één getal 0-3 per vakje.
        CircuitPuzzle puzzle = CircuitPuzzle.generate(42);
        check(puzzle.readRotations(new byte[puzzle.cells() - 1]) == null, "Een te korte stand werd aangenomen");
        byte[] weird = new byte[puzzle.cells()];
        weird[0] = 7;
        check(puzzle.readRotations(weird) == null, "Een stand met een 7 erin werd aangenomen");
        helper.succeed();
    }

    /** Raakt het signaal een ALARM als je, met de rest opgelost, één stukje van het pad anders draait? */
    private static boolean alarmOneTurnAway(CircuitPuzzle puzzle) {
        int[] rotations = puzzle.solution();
        for (int cell : puzzle.pathOrder()) {
            int good = rotations[cell];
            for (int turns = 0; turns < 4; turns++) {
                rotations[cell] = turns;
                if (!puzzle.signal(rotations).alarms().isEmpty()) {
                    return true;
                }
            }
            rotations[cell] = good;
        }
        return false;
    }

    // ================================================================ Een lezer hacken

    /**
     * Een kern met eigenaar en server, een kluisdeur, een lezer "Lab door", een codepaneel "Front door" (en
     * een paneel "Side door" dat in geen diagram staat), en een hacker met een kit.
     */
    private record Setup(ServerPlayer owner, ServerPlayer hacker, SecurityCoreBlockEntity core, BlockPos coreAbs,
                         BlockPos reader, BlockPos readerAbs, BlockPos vault, BlockPos panel, BlockPos panelAbs,
                         BlockPos sidePanelAbs) {}

    private static Setup setup(GameTestHelper helper, boolean server) {
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(2, 3, 6), "bypass-owner");
        BlockPos corePos = new BlockPos(2, 3, 2);
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, corePos, owner);
        BlockPos rack = new BlockPos(12, 3, 12);
        if (server) {
            ImtTechGameTests.placeServer(helper, rack, core);
        }
        BlockPos vault = new BlockPos(9, 3, 4);
        helper.setBlock(vault, ModBlocks.RELAY.get());
        BlockPos vaultAbs = helper.absolutePos(vault);
        // Hoofdstuk 158: de naam staat in het netwerk van de kern.
        ForwardGameTests.nameInNetwork(helper.getLevel(), core, vaultAbs, "Vault door");
        BlockPos reader = new BlockPos(8, 3, 8);
        helper.setBlock(reader, ModBlocks.KEYCARD_READER.get());
        ((InputDeviceBlockEntity) helper.getBlockEntity(reader)).setName("Lab door");
        BlockPos panel = new BlockPos(7, 3, 8);
        helper.setBlock(panel, ModBlocks.CODE_PANEL.get());
        ((InputDeviceBlockEntity) helper.getBlockEntity(panel)).setName("Front door");
        BlockPos sidePanel = new BlockPos(6, 3, 8);
        helper.setBlock(sidePanel, ModBlocks.CODE_PANEL.get());
        ((InputDeviceBlockEntity) helper.getBlockEntity(sidePanel)).setName("Side door");
        ServerPlayer hacker = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(8, 3, 6), "bypass-hacker");
        hacker.getAbilities().instabuild = false; // anders slijt de kit niet (zoals in creative)
        hacker.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BYPASS_KIT.get()));
        Bypass.clear();
        LogicEvents.clear();
        return new Setup(owner, hacker, core, helper.absolutePos(corePos), reader, helper.absolutePos(reader), vaultAbs,
                panel, helper.absolutePos(panel), helper.absolutePos(sidePanel));
    }

    /**
     * Start de server en zet het diagram van het lab erop: een kaart van de groep "staff" ("lab" zit daarin, "guest"
     * niet), of de code 4711 op het voorpaneel, zet de kluis even open.
     */
    private static void startLab(GameTestHelper helper, Setup setup) {
        ImtTechGameTests.startServer(helper, new BlockPos(12, 3, 12), setup.core());
        SecurityOs.open(setup.owner(), setup.coreAbs());
        var store = setup.core().logic();
        check(store.addGroup("staff", "") && store.addGroup("lab", "staff") && store.addGroup("guest", ""), "De groepen maken lukte niet");
        String code = """
                when keycard("Lab door"):
                    if card.in_group("staff"):
                        accept()
                        pulse("Vault door", 2)
                    else:
                        deny()

                when codepanel("Front door"):
                    if code == "4711":
                        accept()
                        pulse("Vault door", 2)
                    else:
                        deny()
                """;
        CompoundTag args = new CompoundTag();
        args.putString("old", "");
        args.putString("name", "Lab");
        args.put("graph", GraphConverter.toGraph(ScriptParser.parse(code), null).save());
        args.putString("source", code);
        SecurityOs.handleAction(setup.owner(), new OsActionPayload(setup.coreAbs(), "logic_save", args));
        check(setup.core().logic().program("Lab") != null, "Het diagram werd niet bewaard");
    }

    /** Het scherm van de hacker stuurt iets naar de server. */
    private static void send(Setup setup, String op, CompoundTag args) {
        Bypass.handle(setup.hacker(), new BypassPayload(setup.readerAbs(), op, args));
    }

    /** Het scherm van de hacker probeert een volgorde op het voorpaneel. */
    private static void guess(Setup setup, String code) {
        CompoundTag args = new CompoundTag();
        args.putString("code", code);
        Bypass.handle(setup.hacker(), new BypassPayload(setup.panelAbs(), "guess", args));
    }

    private static void chooseGroup(Setup setup, String group) {
        CompoundTag args = new CompoundTag();
        args.putString("group", group);
        send(setup, "group", args);
    }

    private static void sendRotations(Setup setup, int[] rotations) {
        byte[] bytes = new byte[rotations.length];
        for (int i = 0; i < rotations.length; i++) {
            bytes[i] = (byte) rotations[i];
        }
        CompoundTag args = new CompoundTag();
        args.putByteArray("rot", bytes);
        send(setup, "solve", args);
    }

    /** Het raster dat de server voor deze hack maakte (hetzelfde als op het scherm van de hacker). */
    private static CircuitPuzzle puzzleOf(Setup setup) {
        Long seed = Bypass.seedOf(setup.hacker());
        check(seed != null, "De hacker is niet aan het hacken");
        return CircuitPuzzle.generate(seed);
    }

    private static String lastEntry(SecurityCoreBlockEntity core) {
        var entries = core.log().entries();
        return entries.isEmpty() ? "" : entries.getLast().text();
    }

    /**
     * Een lezer hacken met de kit: een groep die niet bestaat, kan hij niet kiezen. Een raster dat niet klopt telt niet
     * (je mag verder puzzelen); een goed opgelost raster met de groep "lab" laat de lezer een geldige kaart van "lab"
     * lezen, met een verzonnen nummer dat niet op de lijst staat, en de kluisdeur gaat open ("lab" zit in "staff"). Een
     * nagemaakte kaart van "guest" geeft rood: het diagram beslist. Elke hack kost één gebruik van de kit.
     *
     * Hoofdstuk 139: het scherm sluiten terwijl de klok loopt (je koos al een groep) is mislukken: alarm, en een minuut
     * niet meer proberen. Zo begin je niet opnieuw met een volle klok.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "bypass_reader")
    public static void bypass_reader_fake_card(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Setup setup = setup(helper, true);
        helper.runAfterDelay(2, () -> {
            startLab(helper, setup);
            Bypass.start(setup.hacker(), setup.readerAbs(), InteractionHand.MAIN_HAND);
            check(Bypass.isHacking(setup.hacker()), "De hack begon niet");
            check(setup.hacker().getMainHandItem().getDamageValue() == 1, "De kit werd niet gebruikt");
            chooseGroup(setup, "kitchen");
            check(Bypass.isHacking(setup.hacker()) && !Bypass.clockRuns(setup.hacker()), "Een groep die niet bestaat, werd gekozen");
            chooseGroup(setup, "Lab");
            check(Bypass.clockRuns(setup.hacker()), "De groep lab werd niet gekozen");
            CircuitPuzzle puzzle = puzzleOf(setup);
            sendRotations(setup, puzzle.start());
            check(Bypass.isHacking(setup.hacker()), "Een raster dat niet klopt, stopte de hack");
            check(!lastEntry(setup.core()).contains("used card"), "Een raster dat niet klopt, liet de lezer een kaart lezen");
            sendRotations(setup, puzzle.solution());
            check(!Bypass.isHacking(setup.hacker()), "Na een goed raster liep de hack nog");
        });
        helper.runAfterDelay(22, () -> {
            helper.assertBlockProperty(setup.reader(), InputDeviceBlock.LIGHT, InputLight.OK);
            check(level.getBlockState(setup.vault()).getValue(RelayBlock.POWERED), "De kluisdeur ging niet open: "
                    + lastEntry(setup.core()));
            String read = setup.core().log().entries().stream().map(EventLog.Entry::text)
                    .filter(text -> text.contains("used card")).findFirst().orElse("");
            Matcher matcher = Pattern.compile("card #(\\d+) \\(lab\\)").matcher(read);
            check(matcher.find(), "In het logboek staat geen kaart van de groep lab: " + read);
            int number = Integer.parseInt(matcher.group(1));
            check(number >= 2000 && setup.core().logic().cards().stream().noneMatch(card -> card.number() == number),
                    "De nagemaakte kaart heeft een nummer van de lijst: " + number);
        });
        // Nog een keer, nu met een kaart van "guest": die zit niet in "staff". Sinds hoofdstuk 171 blijft een gekraakte lezer
        // gekraakt; voor een nieuwe hack moet hij eerst weer heel zijn.
        helper.runAfterDelay(80, () -> {
            check(!level.getBlockState(setup.vault()).getValue(RelayBlock.POWERED), "De kluisdeur ging niet meer dicht");
            InputDeviceBlockEntity cracked = (InputDeviceBlockEntity) helper.getBlockEntity(setup.reader());
            check(cracked.tampered(), "Na het kraken is de lezer niet gekraakt gebleven");
            cracked.clearTamper();
            Bypass.start(setup.hacker(), setup.readerAbs(), InteractionHand.MAIN_HAND);
            chooseGroup(setup, "guest");
            sendRotations(setup, puzzleOf(setup).solution());
        });
        helper.runAfterDelay(100, () -> {
            helper.assertBlockProperty(setup.reader(), InputDeviceBlock.LIGHT, InputLight.DENIED);
            check(!level.getBlockState(setup.vault()).getValue(RelayBlock.POWERED), "Een kaart van guest opende de kluis");
            check(setup.hacker().getMainHandItem().getDamageValue() == 2, "Twee hacks kostten niet twee gebruiken");
            // Hoofdstuk 139: een derde hack, een groep kiezen (de klok loopt), en dan het scherm sluiten.
            ((InputDeviceBlockEntity) helper.getBlockEntity(setup.reader())).clearTamper();
            long alarms = setup.core().log().entries().stream().filter(entry -> entry.type() == EventLog.Type.ALARM).count();
            Bypass.start(setup.hacker(), setup.readerAbs(), InteractionHand.MAIN_HAND);
            chooseGroup(setup, "guest");
            check(Bypass.clockRuns(setup.hacker()), "De klok van de derde hack loopt niet");
            send(setup, "cancel", new CompoundTag());
            check(!Bypass.isHacking(setup.hacker()), "Na het sluiten van het scherm liep de hack nog");
            check(setup.core().log().entries().stream().filter(entry -> entry.type() == EventLog.Type.ALARM).count() == alarms + 1,
                    "Het scherm sluiten terwijl de klok liep gaf geen alarm: " + lastEntry(setup.core()));
            check(Bypass.lockedFor(setup.hacker(), setup.readerAbs()) > 20 * (ImtConfig.Bypass.LOCKOUT_SECONDS - 2),
                    "Na het sluiten van het scherm mag de hacker meteen weer proberen (met een volle klok)");
            Bypass.start(setup.hacker(), setup.readerAbs(), InteractionHand.MAIN_HAND);
            check(!Bypass.isHacking(setup.hacker()) && setup.hacker().getMainHandItem().getDamageValue() == 3,
                    "Tijdens de wachttijd begon er toch een hack (of hij kostte een gebruik)");
            helper.succeed();
        });
    }

    /**
     * Mislukt (ALARM, of de tijd is om): rood lampje, een alarm in het logboek, de beveiliging jaagt op
     * de hacker, en die lezer laat hem een minuut niet meer proberen (dat kost hem dan ook niets).
     *
     * Hoofdstuk 139: het scherm sluiten vóór je een groep koos (de klok loopt nog niet) mag nog zonder alarm. Een
     * codepaneel telt meteen: daar is het scherm sluiten altijd mislukken (anders kreeg je telkens nieuwe pogingen).
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "bypass_alarm")
    public static void bypass_reader_alarm_and_lockout(GameTestHelper helper) {
        Setup setup = setup(helper, true);
        helper.runAfterDelay(2, () -> {
            startLab(helper, setup);
            // Eerst: de lezer openen en meteen weer sluiten, zonder een groep te kiezen. Dat mag zonder gevolg.
            Bypass.start(setup.hacker(), setup.readerAbs(), InteractionHand.MAIN_HAND);
            check(Bypass.isHacking(setup.hacker()) && !Bypass.clockRuns(setup.hacker()), "De hack begon niet (of de klok liep al)");
            send(setup, "cancel", new CompoundTag());
            check(!Bypass.isHacking(setup.hacker()), "Na het sluiten van het scherm liep de hack nog");
            check(setup.core().log().entries().stream().noneMatch(entry -> entry.type() == EventLog.Type.ALARM),
                    "Sluiten voor je een groep koos gaf een alarm: " + lastEntry(setup.core()));
            check(Bypass.lockedFor(setup.hacker(), setup.readerAbs()) <= 0, "Sluiten voor je een groep koos gaf een wachttijd");
            setup.hacker().getMainHandItem().setDamageValue(0);

            Bypass.start(setup.hacker(), setup.readerAbs(), InteractionHand.MAIN_HAND);
            chooseGroup(setup, "guest");
            CompoundTag args = new CompoundTag();
            args.putString("why", "alarm");
            send(setup, "fail", args);
            check(!Bypass.isHacking(setup.hacker()), "Na het alarm liep de hack nog");
            helper.assertBlockProperty(setup.reader(), InputDeviceBlock.LIGHT, InputLight.DENIED);
            boolean alarm = setup.core().log().entries().stream().anyMatch(entry -> entry.type() == EventLog.Type.ALARM
                    && entry.text().contains("Someone is tampering with Lab door") && entry.text().contains("bypass-hacker"));
            check(alarm, "Geen alarm in het logboek: " + lastEntry(setup.core()));
            check(setup.core().isHunted(setup.hacker().getUUID()), "De beveiliging jaagt niet op de hacker");
            check(Bypass.lockedFor(setup.hacker(), setup.readerAbs()) > 20 * (ImtConfig.Bypass.LOCKOUT_SECONDS - 2),
                    "De lezer laat de hacker meteen weer proberen");
            Bypass.start(setup.hacker(), setup.readerAbs(), InteractionHand.MAIN_HAND);
            check(!Bypass.isHacking(setup.hacker()), "Tijdens de wachttijd begon er toch een hack");
            check(setup.hacker().getMainHandItem().getDamageValue() == 1, "Een geweigerde hack kostte toch een gebruik");

            // Het codepaneel "Front door" (een ander apparaat, dus geen wachttijd): openen, stoffen, en het scherm sluiten.
            // Sinds hoofdstuk 170 telt een paneel pas als je begon met stoffen (dan heb je afdrukken gezien).
            long alarms = setup.core().log().entries().stream().filter(entry -> entry.type() == EventLog.Type.ALARM).count();
            Bypass.start(setup.hacker(), setup.panelAbs(), InteractionHand.MAIN_HAND);
            check(Bypass.isHacking(setup.hacker()), "De hack van het paneel begon niet");
            check(Bypass.tourDust(setup.hacker(), 3), "Stoffen voor de test lukte niet");
            Bypass.handle(setup.hacker(), BypassPayload.of(setup.panelAbs(), "cancel"));
            check(!Bypass.isHacking(setup.hacker()), "Na het sluiten van het scherm liep de hack van het paneel nog");
            boolean panelAlarm = setup.core().log().entries().stream().anyMatch(entry -> entry.type() == EventLog.Type.ALARM
                    && entry.text().contains("Someone is tampering with Front door"));
            check(panelAlarm && setup.core().log().entries().stream().filter(entry -> entry.type() == EventLog.Type.ALARM).count()
                    == alarms + 1, "Het scherm van het paneel sluiten gaf geen alarm: " + lastEntry(setup.core()));
            check(Bypass.lockedFor(setup.hacker(), setup.panelAbs()) > 20 * (ImtConfig.Bypass.LOCKOUT_SECONDS - 2),
                    "Na het sluiten mag de hacker het paneel meteen weer proberen (met nieuwe pogingen)");
            helper.succeed();
        });
    }

    /**
     * Zonder draaiende server (geen racks) valt er niets te bedotten: geen hack, en de kit blijft heel.
     * Van te ver weg (meer dan 6 blokken) ook niet.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "bypass_no_server")
    public static void bypass_needs_running_server(GameTestHelper helper) {
        Setup setup = setup(helper, false);
        helper.runAfterDelay(2, () -> {
            Bypass.start(setup.hacker(), setup.readerAbs(), InteractionHand.MAIN_HAND);
            check(!Bypass.isHacking(setup.hacker()), "Een lezer zonder server liet zich hacken");
            check(setup.hacker().getMainHandItem().getDamageValue() == 0, "Een lezer zonder server kostte een gebruik");
            setup.hacker().teleportTo(setup.readerAbs().getX() + 0.5, setup.readerAbs().getY(), setup.readerAbs().getZ() - 7.5);
            Bypass.start(setup.hacker(), setup.readerAbs(), InteractionHand.MAIN_HAND);
            check(!Bypass.isHacking(setup.hacker()), "Een hack begon van te ver weg");
            helper.succeed();
        });
    }


    // ================================================================ Draden knippen in een laserzender (hoofdstuk 33)

    /**
     * Honderden kluwens per aantal draden (4 tot 8): elke draad komt op een eigen plek uit, precies één draad gaat naar
     * de LENS, en die loopt niet rechtdoor en kruist minstens een paar andere (je moet hem echt volgen). Hetzelfde
     * getal geeft dezelfde kluwen (de server maakt hem zelf na). Meer zenders in de poort = meer draden en meer tijd.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "bypass_wires")
    public static void bypass_laser_tangles_are_fair(GameTestHelper helper) {
        for (int wires = 4; wires <= 8; wires++) {
            for (long seed = 0; seed < 400; seed++) {
                WireTangle tangle = WireTangle.generate(seed * 104729L + 99, wires);
                String which = wires + " draden, getal " + seed + ": ";
                check(tangle.wires() == wires && tangle.columns() == wires * 2 + 2, which + "de kluwen is " + tangle.wires()
                        + " draden en " + tangle.columns() + " kolommen");
                boolean[] taken = new boolean[wires];
                int toLens = 0;
                for (int wire = 0; wire < wires; wire++) {
                    int end = tangle.endRow(wire);
                    check(end >= 0 && end < wires && !taken[end], which + "twee draden komen op rij " + end + " uit");
                    taken[end] = true;
                    if (tangle.label(end).equals(WireTangle.LENS)) {
                        toLens++;
                    }
                }
                check(toLens == 1, which + toLens + " draden naar de LENS");
                check(tangle.label(tangle.lensRow()).equals(WireTangle.LENS) && tangle.endRow(tangle.lensStart()) == tangle.lensRow(),
                        which + "het antwoord klopt niet met de LENS");
                check(tangle.lensStart() != tangle.lensRow(), which + "de draad naar de LENS loopt rechtdoor");
                check(tangle.crossingsOf(tangle.lensStart()) >= WireTangle.MIN_LENS_CROSSINGS,
                        which + "de draad naar de LENS kruist maar " + tangle.crossingsOf(tangle.lensStart()) + " keer");
                WireTangle again = WireTangle.generate(seed * 104729L + 99, wires);
                for (int wire = 0; wire < wires; wire++) {
                    for (int column = 0; column <= tangle.columns(); column++) {
                        check(again.rowAt(wire, column) == tangle.rowAt(wire, column), which + "hetzelfde getal gaf een andere kluwen");
                    }
                    check(again.label(wire).equals(tangle.label(wire)), which + "hetzelfde getal gaf andere namen");
                }
            }
        }
        // Het rekenwerk met vaste getallen (4 tot 8 draden, 40 tot 60 seconden), wat er ook in je config staat.
        float[] config = {ImtConfig.Bypass.LASER_WIRES_MIN, ImtConfig.Bypass.LASER_WIRES_MAX,
                ImtConfig.Bypass.LASER_SECONDS_MIN, ImtConfig.Bypass.LASER_SECONDS_MAX};
        try {
            ImtConfig.Bypass.LASER_WIRES_MIN = 4;
            ImtConfig.Bypass.LASER_WIRES_MAX = 8;
            ImtConfig.Bypass.LASER_SECONDS_MIN = 40;
            ImtConfig.Bypass.LASER_SECONDS_MAX = 60;
            check(WireTangle.wiresFor(1) == 4 && WireTangle.wiresFor(3) == 6 && WireTangle.wiresFor(5) == 8 && WireTangle.wiresFor(40) == 8,
                    "Zoveel draden per poort: " + WireTangle.wiresFor(1) + ", " + WireTangle.wiresFor(3) + ", " + WireTangle.wiresFor(5));
            check(Math.abs(WireTangle.secondsFor(4) - 40) < 0.01f && Math.abs(WireTangle.secondsFor(6) - 50) < 0.01f
                    && Math.abs(WireTangle.secondsFor(8) - 60) < 0.01f, "De tijd per aantal draden: " + WireTangle.secondsFor(4)
                    + ", " + WireTangle.secondsFor(6) + ", " + WireTangle.secondsFor(8));
            // Een minimum boven het maximum (of boven 8) geeft gewoon het maximum: nooit meer draden dan er namen zijn.
            ImtConfig.Bypass.LASER_WIRES_MIN = 10;
            check(WireTangle.wiresFor(1) == 8 && WireTangle.wiresFor(1) <= WireTangle.MAX_WIRES, "Met een minimum van 10: "
                    + WireTangle.wiresFor(1) + " draden");
        } finally {
            ImtConfig.Bypass.LASER_WIRES_MIN = config[0];
            ImtConfig.Bypass.LASER_WIRES_MAX = config[1];
            ImtConfig.Bypass.LASER_SECONDS_MIN = config[2];
            ImtConfig.Bypass.LASER_SECONDS_MAX = config[3];
        }
        helper.succeed();
    }

    /**
     * Een laserpoort van twee zenders (oostwaarts, op stroom, aan), van {@code owner}. Geeft de onderste zender
     * (relatief).
     */
    private static BlockPos laserGate(GameTestHelper helper, ServerPlayer owner, BlockPos bottom) {
        for (BlockPos pos : List.of(bottom, bottom.above())) {
            helper.setBlock(pos, ModBlocks.LASER_EMITTER.get().defaultBlockState().setValue(LaserEmitterBlock.FACING, Direction.EAST));
            ModBlocks.LASER_EMITTER.get().setPlacedBy(helper.getLevel(), helper.absolutePos(pos), helper.getBlockState(pos), owner,
                    ItemStack.EMPTY);
        }
        helper.setBlock(bottom.west(), ModBlocks.HEAT_GENERATOR.get());
        ((ChargerBlockEntity) helper.getBlockEntity(bottom.west())).fill(20_000);
        return bottom;
    }

    /** Hoeveel blokken laserwand er oostelijk van deze zender staan (tot 4 ver). */
    private static int wall(GameTestHelper helper, BlockPos emitter) {
        int count = 0;
        for (int i = 1; i <= 4; i++) {
            if (helper.getBlockState(emitter.east(i)).is(ModBlocks.LASER_WALL.get())) {
                count++;
            }
        }
        return count;
    }

    /** Het scherm van de hacker knipt draad {@code wire} van de zender op {@code emitterAbs} door. */
    private static void cutWire(ServerPlayer hacker, BlockPos emitterAbs, int wire) {
        CompoundTag args = new CompoundTag();
        args.putInt("wire", wire);
        Bypass.handle(hacker, new BypassPayload(emitterAbs, "cut", args));
    }

    /** De kluwen die de server voor de hack van deze speler maakte (dezelfde als op zijn scherm). */
    private static WireTangle tangleOf(ServerPlayer hacker) {
        Long seed = Bypass.seedOf(hacker);
        check(seed != null && Bypass.wiresOf(hacker) > 0, "De hacker is geen laserzender aan het hacken");
        return WireTangle.generate(seed, Bypass.wiresOf(hacker));
    }

    private static boolean cut(GameTestHelper helper, BlockPos emitter) {
        return ((LaserEmitterBlockEntity) helper.getBlockEntity(emitter)).isCut();
    }

    /**
     * De goede draad: de hele poort valt uit en blijft uit (ook met redstone erop, ook na opslaan en laden, en ook een
     * zender die je er later tegenaan zet). Stil: geen alarm. Nog een keer hacken kost niets ("al doorgeknipt"). Herstellen
     * mag een vreemde niet; de eigenaar zonder chip ook niet; met chips kost het er één en komt de wand terug. In creative
     * is het gratis.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "bypass_laser")
    public static void bypass_laser_cut_and_repair(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(1, 2, 7), "laser-cut-owner");
        owner.getAbilities().instabuild = false;
        ServerPlayer stranger = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(5, 2, 7), "laser-cut-stranger");
        ServerPlayer hacker = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 2, 6), "laser-cut-hacker");
        hacker.getAbilities().instabuild = false; // anders slijt de kit niet (zoals in creative)
        hacker.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BYPASS_KIT.get()));
        Bypass.clear();
        BlockPos bottom = laserGate(helper, owner, new BlockPos(2, 2, 4));
        BlockPos top = bottom.above();
        BlockPos abs = helper.absolutePos(bottom);
        helper.startSequence()
                .thenWaitUntil(() -> check(wall(helper, bottom) == 4 && wall(helper, top) == 4, "De poort ging niet aan"))
                .thenExecute(() -> {
                    Bypass.start(hacker, abs, InteractionHand.MAIN_HAND);
                    check(Bypass.isHacking(hacker), "De hack begon niet");
                    check(Bypass.wiresOf(hacker) == WireTangle.wiresFor(2), "Een poort van twee zenders heeft " + Bypass.wiresOf(hacker) + " draden");
                    check(hacker.getMainHandItem().getDamageValue() == 1, "De kit werd niet gebruikt");
                    WireTangle tangle = tangleOf(hacker);
                    cutWire(hacker, abs, tangle.wires()); // een draad die er niet is: telt niet
                    check(Bypass.isHacking(hacker), "Een draad die niet bestaat, stopte de hack");
                    cutWire(hacker, abs, tangle.lensStart());
                    check(!Bypass.isHacking(hacker), "Na het knippen liep de hack nog");
                    check(cut(helper, bottom) && cut(helper, top), "De draden van de poort zijn niet doorgeknipt");
                })
                .thenWaitUntil(() -> check(wall(helper, bottom) == 0 && wall(helper, top) == 0, "De wand verdween niet"))
                .thenIdle(30)
                .thenExecute(() -> {
                    check(wall(helper, bottom) == 0 && !helper.getBlockState(bottom).getValue(LaserEmitterBlock.POWERED),
                            "Met redstone erop ging de doorgeknipte poort weer aan");
                    // Opslaan en laden: nog steeds doorgeknipt.
                    var registries = level.registryAccess();
                    var emitter = (LaserEmitterBlockEntity) helper.getBlockEntity(bottom);
                    var copy = new LaserEmitterBlockEntity(emitter.getBlockPos(), emitter.getBlockState());
                    copy.loadWithComponents(emitter.saveWithFullMetadata(registries), registries);
                    check(copy.isCut() && owner.getUUID().equals(copy.owner()), "Na opslaan en laden waren de draden heel (of de eigenaar weg)");
                    // Nog een keer hacken: al doorgeknipt, dus geen hack en de kit blijft zoals hij was.
                    Bypass.start(hacker, abs, InteractionHand.MAIN_HAND);
                    check(!Bypass.isHacking(hacker) && hacker.getMainHandItem().getDamageValue() == 1,
                            "Een doorgeknipte poort liet zich nog eens hacken");
                    // Een zender erbij: die hoort bij de poort en blijft dus ook uit.
                    helper.setBlock(top.above(), ModBlocks.LASER_EMITTER.get().defaultBlockState().setValue(LaserEmitterBlock.FACING, Direction.EAST));
                })
                .thenIdle(25)
                .thenExecute(() -> {
                    check(wall(helper, top.above()) == 0, "Een zender tegen de doorgeknipte poort ging aan");
                    // Een vreemde mag niet herstellen; de eigenaar zonder chip ook niet.
                    LaserEmitters.handleAction(stranger, new LaserActionPayload(abs, LaserActionPayload.Op.REPAIR, 0));
                    check(cut(helper, bottom), "Een vreemde herstelde de draden");
                    LaserEmitters.handleAction(owner, new LaserActionPayload(abs, LaserActionPayload.Op.REPAIR, 0));
                    check(cut(helper, bottom), "De eigenaar herstelde de draden zonder chip");
                    owner.getInventory().add(new ItemStack(ModItems.COMPUTER_CHIP.get(), 3));
                    LaserEmitters.handleAction(owner, new LaserActionPayload(abs, LaserActionPayload.Op.REPAIR, 0));
                    check(!cut(helper, bottom) && !cut(helper, top), "De eigenaar met chips kon de draden niet herstellen");
                    int left = owner.getInventory().countItem(ModItems.COMPUTER_CHIP.get());
                    check(left == 3 - LaserEmitters.repairChips(), "Herstellen kostte " + (3 - left) + " chips");
                })
                .thenWaitUntil(() -> check(wall(helper, bottom) == 4 && wall(helper, top) == 4, "Na het herstellen kwam de wand niet terug"))
                .thenExecute(() -> {
                    // In creative is herstellen gratis.
                    LaserEmitters.cutWires(level, abs);
                    check(cut(helper, bottom), "Doorknippen lukte niet");
                    owner.getInventory().clearContent();
                    owner.getAbilities().instabuild = true;
                    LaserEmitters.handleAction(owner, new LaserActionPayload(abs, LaserActionPayload.Op.REPAIR, 0));
                    check(!cut(helper, bottom), "In creative kon de eigenaar de draden niet gratis herstellen");
                })
                .thenSucceed();
    }

    /**
     * Kapot blijft kapot (jouw wens: "onthouden dat die laser kapot is"): een doorgeknipte zender die je weghakt, valt
     * eruit als een item dat dat onthoudt (en niet stapelt met een hele). Zet je hem tegen een werkende poort, dan is hij
     * nog kapot en gaat die hele poort uit. Pas Repair wires maakt de poort weer heel, en dan valt hij er gewoon uit.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "bypass_laser_mined")
    public static void bypass_laser_stays_cut_when_mined(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Tussen de twee poorten in: dichtbij genoeg om allebei in te stellen (6 blokken).
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(1, 2, 3), "laser-mined-owner");
        owner.getAbilities().instabuild = false;
        Bypass.clear();
        BlockPos broken = laserGate(helper, owner, new BlockPos(2, 2, 4));
        BlockPos working = laserGate(helper, owner, new BlockPos(2, 2, 1));
        BlockPos placed = working.above(2);
        helper.startSequence()
                .thenWaitUntil(() -> check(wall(helper, broken) == 4 && wall(helper, working) == 4, "De poorten gingen niet aan"))
                .thenExecute(() -> {
                    LaserEmitters.cutWires(level, helper.absolutePos(broken));
                    check(cut(helper, broken) && cut(helper, broken.above()), "Doorknippen lukte niet");
                    // Weghakken: de bovenste zender valt eruit, en onthoudt dat hij kapot is.
                    BlockPos topAbs = helper.absolutePos(broken.above());
                    List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(level.getBlockState(topAbs), level, topAbs,
                            level.getBlockEntity(topAbs));
                    check(drops.size() == 1 && LaserEmitterItem.isCut(drops.get(0)), "Een doorgeknipte zender viel eruit als een hele: " + drops);
                    check(!ItemStack.isSameItemSameComponents(drops.get(0), new ItemStack(ModItems.LASER_EMITTER.get())),
                            "Een kapotte zender stapelt met een hele");
                    helper.setBlock(broken.above(), Blocks.AIR);
                    // Terugzetten, bovenop de werkende poort (oostwaarts, zoals de rest): nog steeds kapot.
                    look(owner, 90);
                    owner.setItemInHand(InteractionHand.MAIN_HAND, drops.get(0));
                    BlockPos against = helper.absolutePos(working.above());
                    owner.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(owner, InteractionHand.MAIN_HAND,
                            new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(against).relative(Direction.UP, 0.5), Direction.UP,
                                    against, false)));
                    check(helper.getBlockState(placed).is(ModBlocks.LASER_EMITTER.get()), "De kapotte zender neerzetten lukte niet");
                    check(cut(helper, placed), "De teruggezette zender was weer heel");
                    check(!cut(helper, working), "De werkende poort zelf werd doorgeknipt");
                })
                .thenWaitUntil(() -> check(wall(helper, working) == 0 && wall(helper, working.above()) == 0,
                        "Met een kapotte zender erbij bleef de poort aan"))
                .thenExecute(() -> {
                    owner.getInventory().add(new ItemStack(ModItems.COMPUTER_CHIP.get()));
                    LaserEmitters.handleAction(owner, new LaserActionPayload(helper.absolutePos(working), LaserActionPayload.Op.REPAIR, 0));
                    check(!cut(helper, placed) && owner.getInventory().countItem(ModItems.COMPUTER_CHIP.get()) == 0,
                            "Herstellen maakte de teruggezette zender niet heel (of kostte geen chip)");
                })
                .thenWaitUntil(() -> check(wall(helper, working) == 4 && wall(helper, placed) == 4, "Na het herstellen kwam de wand niet terug"))
                .thenExecute(() -> {
                    BlockPos placedAbs = helper.absolutePos(placed);
                    List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(level.getBlockState(placedAbs), level, placedAbs,
                            level.getBlockEntity(placedAbs));
                    check(drops.size() == 1 && !LaserEmitterItem.isCut(drops.get(0)), "Een herstelde zender viel eruit als een kapotte");
                })
                .thenSucceed();
    }

    /**
     * De verkeerde draad: een schok voor de hacker, de poort gaat 5 minuten op slot (ook voor een andere hacker, en dat
     * kost hem niets), en het alarm gaat af (met zijn naam erbij). Is de tijd om, dan gaat de poort ook op slot met
     * alarm, maar zonder schok. Weglopen is hetzelfde als te laat zijn (hoofdstuk 139; eerst stopte dat de hack zonder
     * iets, en begon je daarna opnieuw met een volle klok).
     */
    @GameTest(template = ARENA, timeoutTicks = 160, batch = "bypass_laser_alarm")
    public static void bypass_laser_wrong_wire_shocks_and_locks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(1, 2, 8), "laser-alarm-owner");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, new BlockPos(9, 3, 9), owner);
        ServerPlayer hacker = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 2, 6), "laser-alarm-hacker");
        ServerPlayer second = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(4, 2, 6), "laser-alarm-second");
        for (ServerPlayer player : List.of(hacker, second)) {
            player.getAbilities().instabuild = false;
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BYPASS_KIT.get()));
        }
        Bypass.clear();
        BlockPos first = laserGate(helper, owner, new BlockPos(2, 2, 4));
        BlockPos other = laserGate(helper, owner, new BlockPos(2, 2, 1));
        BlockPos third = laserGate(helper, owner, new BlockPos(2, 2, 7));
        BlockPos firstAbs = helper.absolutePos(first);
        BlockPos otherAbs = helper.absolutePos(other);
        BlockPos thirdAbs = helper.absolutePos(third);
        // Even wachten: een nieuwe speler kan de eerste drie seconden geen schade krijgen.
        helper.runAfterDelay(70, () -> {
            float health = hacker.getHealth();
            Bypass.start(hacker, firstAbs, InteractionHand.MAIN_HAND);
            WireTangle tangle = tangleOf(hacker);
            cutWire(hacker, firstAbs, (tangle.lensStart() + 1) % tangle.wires());
            check(!Bypass.isHacking(hacker), "Na de verkeerde draad liep de hack nog");
            check(ImtConfig.Bypass.LASER_SHOCK_DAMAGE <= 0 || hacker.getHealth() < health, "De verkeerde draad gaf geen schok");
            check(!cut(helper, first), "De verkeerde draad knipte de poort toch door");
            long locked = LaserEmitters.lockedFor(level, LaserEmitterBlock.group(level, firstAbs));
            check(locked > 20 * (ImtConfig.Bypass.LASER_LOCK_SECONDS - 2), "De poort zit niet op slot: " + locked + " ticks");
            boolean alarm = core.log().entries().stream().anyMatch(entry -> entry.type() == EventLog.Type.ALARM
                    && entry.text().contains("Someone is tampering with a laser gate") && entry.text().contains("laser-alarm-hacker"));
            check(alarm, "Geen alarm in het logboek: " + lastEntry(core));
            check(core.isHunted(hacker.getUUID()), "De beveiliging jaagt niet op de hacker");
            // Een andere hacker: de poort zit op slot, en dat kost hem niets.
            Bypass.start(second, firstAbs, InteractionHand.MAIN_HAND);
            check(!Bypass.isHacking(second) && second.getMainHandItem().getDamageValue() == 0,
                    "Een poort op slot liet zich toch hacken (of kostte een gebruik)");

            // De andere poort: weglopen is mislukken (hoofdstuk 139): op slot en alarm, maar geen schok.
            long alarms = core.log().entries().stream().filter(entry -> entry.type() == EventLog.Type.ALARM).count();
            float secondHealth = second.getHealth();
            Bypass.start(second, otherAbs, InteractionHand.MAIN_HAND);
            check(Bypass.isHacking(second), "De hack van de tweede poort begon niet");
            second.teleportTo(otherAbs.getX() + 0.5, otherAbs.getY(), otherAbs.getZ() + 9.5);
            second.tickCount = 5;
            Bypass.onPlayerTick(new PlayerTickEvent.Post(second));
            check(!Bypass.isHacking(second), "Weglopen stopte de hack niet");
            check(LaserEmitters.lockedFor(level, LaserEmitterBlock.group(level, otherAbs)) > 0, "Weglopen zette de poort niet op slot");
            check(core.log().entries().stream().filter(entry -> entry.type() == EventLog.Type.ALARM).count() == alarms + 1,
                    "Weglopen gaf geen alarm");
            check(second.getHealth() >= secondHealth, "Weglopen gaf een schok");

            // De derde poort, en nu is de tijd om: op slot en alarm, maar geen schok.
            second.teleportTo(thirdAbs.getX() + 0.5, thirdAbs.getY(), thirdAbs.getZ() - 1.5);
            Bypass.start(second, thirdAbs, InteractionHand.MAIN_HAND);
            check(Bypass.isHacking(second), "De hack van de derde poort begon niet");
            Bypass.handle(second, BypassPayload.of(thirdAbs, "fail"));
            check(!Bypass.isHacking(second), "Na 'de tijd is om' liep de hack nog");
            check(LaserEmitters.lockedFor(level, LaserEmitterBlock.group(level, thirdAbs)) > 0, "Te laat zette de poort niet op slot");
            check(core.log().entries().stream().filter(entry -> entry.type() == EventLog.Type.ALARM).count() == alarms + 2,
                    "Te laat gaf geen alarm");
            check(second.getHealth() >= secondHealth, "Te laat gaf toch een schok");
            helper.succeed();
        });
    }

    // ================================================================ Een codepaneel kraken

    /**
     * De code van een paneel staat in je diagram. De kit vindt elke code == "..." onder when codepanel(...)
     * van dat paneel (ook andersom geschreven, en in een def die daar gebruikt wordt), niet die van een
     * ander paneel en niet die van een diagram dat uit staat. Het rekenwerk: de afdrukken van "4711",
     * hoeveel er op de goede plek staan, en hoeveel volgordes er nog kunnen.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "bypass_codes")
    public static void bypass_panel_codes_from_diagram(GameTestHelper helper) {
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(2, 3, 6), "bypass-codes");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, new BlockPos(2, 3, 2), owner);
        String code = """
                def open_back():
                    if code == "4711":
                        accept()

                when codepanel("Front door"):
                    if code == "1234":
                        accept()
                    elif is_night and "9999" == code:
                        accept()

                when codepanel("Back door"):
                    open_back()

                when keycard("Lab door"):
                    if card.valid:
                        accept()
                """;
        core.logic().put(null, new LogicProgram("Doors", true, GraphConverter.toGraph(ScriptParser.parse(code), null), code));
        String off = """
                when codepanel("Front door"):
                    if code == "5555":
                        accept()
                """;
        core.logic().put(null, new LogicProgram("Old", false, GraphConverter.toGraph(ScriptParser.parse(off), null), off));
        check(PanelCodes.forPanel(core, "Front door").equals(List.of("1234", "9999")),
                "Codes van het voorpaneel: " + PanelCodes.forPanel(core, "Front door"));
        check(PanelCodes.forPanel(core, "back door").equals(List.of("4711")),
                "Code uit de def van het achterpaneel: " + PanelCodes.forPanel(core, "back door"));
        check(PanelCodes.forPanel(core, "Lab door").isEmpty(), "Een lezer heeft geen code");
        // Het rekenwerk achter de afdrukken en de volgorde.
        check(Arrays.equals(PanelOrders.prints("4711"), new int[] {0, 2, 0, 0, 1, 0, 0, 1, 0, 0}),
                "De afdrukken van 4711: " + Arrays.toString(PanelOrders.prints("4711")));
        check(PanelOrders.rightPlaces("1147", "4711") == 0 && PanelOrders.rightPlaces("4117", "4711") == 2,
                "Op de goede plek klopt niet");
        int[] prints = PanelOrders.prints("4711");
        check(PanelOrders.count(prints, 4, List.of()) == 12, "4711 heeft 12 volgordes (4! / 2!)");
        List<PanelOrders.Try> tries = List.of(new PanelOrders.Try("4117", 2), new PanelOrders.Try("1147", 0));
        long left = PanelOrders.count(prints, 4, tries);
        String first = PanelOrders.firstPossible(prints, 4, tries);
        check(left >= 1 && left < 12 && first != null && PanelOrders.rightPlaces("4117", first) == 2
                && PanelOrders.rightPlaces("1147", first) == 0, "Na twee pogingen: " + left + " over, eerste " + first);
        helper.succeed();
    }

    /**
     * Een paneel kraken: je krijgt de lengte + 2 pogingen. Een volgorde met een cijfer zonder afdrukken
     * telt niet. Elke andere poging kost er één, en zet niets in het logboek. De goede volgorde: de kit
     * typt de code in, het diagram zegt accept() en de kluis gaat open.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "bypass_panel")
    public static void bypass_panel_fingerprints_and_order(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Setup setup = setup(helper, true);
        helper.runAfterDelay(2, () -> {
            startLab(helper, setup);
            Bypass.start(setup.hacker(), setup.panelAbs(), InteractionHand.MAIN_HAND);
            check(Bypass.isHacking(setup.hacker()), "De hack van het paneel begon niet");
            check(Bypass.triesLeftOf(setup.hacker()) == 4 + Math.round(ImtConfig.Bypass.ORDER_EXTRA_TRIES),
                    "Pogingen aan het begin: " + Bypass.triesLeftOf(setup.hacker()));
            int start = Bypass.triesLeftOf(setup.hacker());
            guess(setup, "4712");
            guess(setup, "471");
            check(Bypass.triesLeftOf(setup.hacker()) == start, "Een volgorde die niet kan, kostte een poging");
            guess(setup, "1147");
            guess(setup, "4117");
            check(Bypass.triesLeftOf(setup.hacker()) == start - 2, "Twee pogingen kostten niet twee pogingen");
            check(!lastEntry(setup.core()).contains("entered a code"), "Een poging kwam in het logboek");
            guess(setup, "4711");
            check(!Bypass.isHacking(setup.hacker()), "Na de goede code liep de hack nog");
        });
        helper.runAfterDelay(22, () -> {
            helper.assertBlockProperty(setup.panel(), InputDeviceBlock.LIGHT, InputLight.OK);
            check(level.getBlockState(setup.vault()).getValue(RelayBlock.POWERED), "De kluis ging niet open: "
                    + lastEntry(setup.core()));
            check(setup.core().log().entries().stream().anyMatch(entry -> entry.text().equals("Someone entered a code at Front door")),
                    "De gekraakte code staat niet als ingetypte code (zonder naam, hoofdstuk 139) in het logboek");
            helper.succeed();
        });
    }

    /**
     * Te veel pogingen: het paneel slaat alarm en laat je een minuut niet meer proberen. Een paneel waarvan
     * geen diagram de code controleert, valt niet te kraken (en kost niets).
     */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "bypass_panel_alarm")
    public static void bypass_panel_out_of_tries(GameTestHelper helper) {
        Setup setup = setup(helper, true);
        helper.runAfterDelay(2, () -> {
            startLab(helper, setup);
            Bypass.start(setup.hacker(), setup.sidePanelAbs(), InteractionHand.MAIN_HAND);
            check(!Bypass.isHacking(setup.hacker()), "Een paneel zonder code liet zich kraken");
            check(setup.hacker().getMainHandItem().getDamageValue() == 0, "Een paneel zonder code kostte een gebruik");
            Bypass.start(setup.hacker(), setup.panelAbs(), InteractionHand.MAIN_HAND);
            int tries = Bypass.triesLeftOf(setup.hacker());
            for (int i = 0; i < tries; i++) {
                guess(setup, "1147");
            }
            check(!Bypass.isHacking(setup.hacker()), "Na alle pogingen liep de hack nog");
            helper.assertBlockProperty(setup.panel(), InputDeviceBlock.LIGHT, InputLight.DENIED);
            boolean alarm = setup.core().log().entries().stream().anyMatch(entry -> entry.type() == EventLog.Type.ALARM
                    && entry.text().contains("Someone is tampering with Front door"));
            check(alarm, "Geen alarm na te veel pogingen: " + lastEntry(setup.core()));
            check(Bypass.lockedFor(setup.hacker(), setup.panelAbs()) > 0, "Het paneel laat de hacker meteen weer proberen");
            helper.succeed();
        });
    }


    /** Het scherm van de hacker stuurt een veeg of een toets van het paneel in de wereld (hoofdstuk 170). */
    private static void panelOp(Setup setup, String op, int key) {
        CompoundTag args = new CompoundTag();
        args.putInt("key", key);
        Bypass.handle(setup.hacker(), new BypassPayload(setup.panelAbs(), op, args));
    }

    /** Tikt deze cijfers op de toetsen van het paneel, en dan OK. */
    private static void panelKeys(Setup setup, String digits) {
        for (char digit : digits.toCharArray()) {
            panelOp(setup, "key", com.senne.imttech.logic.CodePanelBlock.keyOf(digit));
        }
        panelOp(setup, "key", com.senne.imttech.logic.CodePanelBlock.KEY_OK);
    }

    private static boolean tampering(SecurityCoreBlockEntity core) {
        return core.log().entries().stream().anyMatch(entry -> entry.type() == EventLog.Type.ALARM
                && entry.text().contains("Someone is tampering with Front door"));
    }

    /**
     * Hoofdstuk 170: het codepaneel kraken op het paneel zelf. Esc voor je stofte, kost geen alarm. Toetsen tellen pas als
     * alle cijfers gestoft zijn, en de server telt hooguit één veeg per tick. Het stof en de afdrukken staan in het blok, dus
     * ook de spelers in de buurt krijgen ze (de update van het blok): op de 1 dikke afdrukken (twee keer in 4711), op de 4 en
     * de 7 gewone, op de 2 niets, op C en OK altijd. Een cijfer zonder afdrukken telt niet mee. Een verkeerde volgorde kost
     * een poging, de goede kraakt de code (de kluis gaat open), en het stof blijft liggen tot het na vijf minuten weg is.
     * Esc nadat je begon met stoffen, is wel het alarm.
     */
    @GameTest(template = ARENA, timeoutTicks = 120, batch = "bypass_panel")
    public static void bypass_panel_dust_in_the_world(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Setup setup = setup(helper, true);
        int[] start = new int[1];
        helper.runAfterDelay(2, () -> {
            startLab(helper, setup);
            Bypass.start(setup.hacker(), setup.panelAbs(), InteractionHand.MAIN_HAND);
            check(Bypass.isHacking(setup.hacker()), "De hack van het paneel begon niet");
            Bypass.handle(setup.hacker(), BypassPayload.of(setup.panelAbs(), "cancel"));
            check(!Bypass.isHacking(setup.hacker()), "Esc stopte de hack niet");
            check(!tampering(setup.core()) && Bypass.lockedFor(setup.hacker(), setup.panelAbs()) == 0,
                    "Esc voor je stofte, gaf het alarm of een slot");
        });
        helper.runAfterDelay(4, () -> {
            Bypass.start(setup.hacker(), setup.panelAbs(), InteractionHand.MAIN_HAND);
            start[0] = Bypass.triesLeftOf(setup.hacker());
            panelKeys(setup, "4711");
            check(Bypass.isHacking(setup.hacker()) && Bypass.triesLeftOf(setup.hacker()) == start[0],
                    "Toetsen telden al voor het stoffen");
            panelOp(setup, "dust", 0);
            panelOp(setup, "dust", 0);
            InputDeviceBlockEntity device = (InputDeviceBlockEntity) helper.getBlockEntity(setup.panel());
            float one = device.dust(0, level.getGameTime());
            check(one > 0.1f && one < 0.2f, "Twee vegen in een tick telden niet als een: stof " + one);
            check(device.getUpdateTag(level.registryAccess()).contains("Dust"), "Het stof gaat niet mee naar de spelers in de buurt");
        });
        helper.runAfterDelay(5, () -> {
            check(Bypass.tourDust(setup.hacker(), 12), "Stoffen voor de test lukte niet");
            InputDeviceBlockEntity device = (InputDeviceBlockEntity) helper.getBlockEntity(setup.panel());
            long now = level.getGameTime();
            check(Bypass.allDigitsDusted(device, now), "Na het stoffen waren niet alle cijfers gestoft");
            int[] expected = {2, 0, 0, 1, 0, 0, 1, 0, 0, 2, 0, 2};
            for (int key = 0; key < expected.length; key++) {
                check(device.prints(key, now) == expected[key], "Afdrukken op toets " + key + ": " + device.prints(key, now)
                        + " in plaats van " + expected[key]);
            }
            check(device.getUpdateTag(level.registryAccess()).getByteArray("Prints").length == 12,
                    "De afdrukken gaan niet mee naar de spelers in de buurt");
            panelKeys(setup, "1147");
            check(Bypass.triesLeftOf(setup.hacker()) == start[0] - 1, "Een verkeerde volgorde kostte geen poging: "
                    + Bypass.triesLeftOf(setup.hacker()));
            // De 2 heeft geen afdrukken: telt niet. Telde hij wel, dan stond er 2471 en was het fout.
            panelOp(setup, "key", com.senne.imttech.logic.CodePanelBlock.keyOf('2'));
            panelKeys(setup, "4711");
            check(!Bypass.isHacking(setup.hacker()), "De goede volgorde op de toetsen kraakte de code niet");
            check(device.dust(0, level.getGameTime()) >= 1.0f, "Na het kraken was het stof meteen weg");
            check(device.dust(0, level.getGameTime() + InputDeviceBlockEntity.DUST_TICKS + 1) == 0.0f,
                    "Het stof gaat na vijf minuten niet weg");
        });
        helper.runAfterDelay(30, () -> {
            check(level.getBlockState(setup.vault()).getValue(RelayBlock.POWERED), "De kluis ging niet open: "
                    + lastEntry(setup.core()));
            Bypass.start(setup.hacker(), setup.panelAbs(), InteractionHand.MAIN_HAND);
            panelOp(setup, "dust", 4);
            Bypass.handle(setup.hacker(), BypassPayload.of(setup.panelAbs(), "cancel"));
            check(tampering(setup.core()) && Bypass.lockedFor(setup.hacker(), setup.panelAbs()) > 0,
                    "Esc nadat je begon te stoffen, gaf geen alarm of slot");
            helper.succeed();
        });
    }

    // ================================================================ De keycardlezer in de wereld (hoofdstuk 171)

    /** Een bericht van het scherm van deze speler over de lezer van de opstelling. */
    private static void sendAs(ServerPlayer player, Setup setup, String op, CompoundTag args) {
        Bypass.handle(player, new BypassPayload(setup.readerAbs(), op, args));
    }

    /** Draait de stukjes met rot-berichten (zoals het scherm) tot ze staan als de oplossing van dit raster. */
    private static void rotateToSolution(ServerPlayer player, Setup setup, CircuitPuzzle puzzle, int[] from) {
        int[] goal = puzzle.solution();
        int[] now = from.clone();
        for (int cell = 0; cell < puzzle.cells(); cell++) {
            for (int turns = 0; turns < 4 && puzzle.connections(cell, now) != puzzle.connections(cell, goal); turns++) {
                CompoundTag args = new CompoundTag();
                args.putInt("cell", cell);
                args.putInt("dir", 1);
                sendAs(player, setup, "rot", args);
                now[cell] = Math.floorMod(now[cell] + 1, 4);
            }
        }
    }

    private static boolean vaultOpen(GameTestHelper helper, Setup setup) {
        return helper.getLevel().getBlockState(setup.vault()).getValue(RelayBlock.POWERED);
    }

    /**
     * Het circuit met een RECEIVER (wie een Reader Receiver bij zich heeft) is altijd op te lossen, met het signaal ook bij
     * RECEIVER, en RECEIVER is nooit een ALARM-punt. Het circuit van een reparatie heeft geen ALARM maar een TRIGGER, en is
     * op te lossen zonder die te raken. Geen van beide is aan het begin al opgelost.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "bypass_circuit")
    public static void bypass_reader_receiver_and_repair_circuits(GameTestHelper helper) {
        int withReceiver = 0;
        for (long seed = 0; seed < 300; seed++) {
            CircuitPuzzle puzzle = CircuitPuzzle.generate(seed, true);
            if (puzzle.receiver() != null) {
                withReceiver++;
                CircuitPuzzle.Signal solved = puzzle.signal(puzzle.solution());
                check(solved.solved() && solved.receiverReached(), "Raster " + seed + " met RECEIVER is niet op te lossen");
                check(!puzzle.alarms().contains(puzzle.receiver()), "RECEIVER op een ALARM-punt in raster " + seed);
                check(!puzzle.signal(puzzle.start()).solved(), "Raster " + seed + " met RECEIVER was al opgelost");
            }
            CircuitPuzzle repair = CircuitPuzzle.repair(seed);
            CircuitPuzzle.Signal fixed = repair.signal(repair.solution());
            check(repair.alarms().isEmpty() && repair.trigger() != null, "Reparatie " + seed + ": ALARM, of geen TRIGGER");
            check(fixed.solved() && !fixed.triggerReached(), "Reparatie " + seed + " is niet op te lossen");
            check(!repair.signal(repair.start()).solved(), "Reparatie " + seed + " was al opgelost");
        }
        check(withReceiver >= 240, "Maar " + withReceiver + " van de 300 rasters kregen een RECEIVER");
        helper.succeed();
    }

    /**
     * Hoofdstuk 171: een lezer kraken in de wereld. Het circuit ligt open op het blok, en elke draai staat erop (de spelers in
     * de buurt krijgen het). Gekraakt: het deksel gaat dicht, maar de lezer blijft gekraakt, met een verborgen knop in een
     * hoek. Een andere speler die de goede hoek vindt (sneak + rechtsklik), laat de lezer een kaart van de groep lezen; een
     * andere hoek doet niets. Devices zegt "tampered". Een andere hacker kan hem niet nog eens kraken (en dat kost niets).
     * Weggehakt blijft hij gekraakt (het item). De eigenaar repareert hem met een kit, zonder klok: daarna doet de knop niets.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "bypass_reader")
    public static void bypass_reader_cracked_in_the_world(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Setup setup = setup(helper, true);
        ServerPlayer finder = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(8, 3, 5), "bypass-finder");
        int[] corner = new int[1];
        helper.runAfterDelay(2, () -> {
            startLab(helper, setup);
            Bypass.start(setup.hacker(), setup.readerAbs(), InteractionHand.MAIN_HAND);
            InputDeviceBlockEntity reader = (InputDeviceBlockEntity) helper.getBlockEntity(setup.reader());
            check(reader.circuitMode() == 1, "Het circuit ligt niet open op de lezer");
            chooseGroup(setup, "lab");
            CircuitPuzzle puzzle = puzzleOf(setup);
            CompoundTag one = new CompoundTag();
            one.putInt("cell", 0);
            one.putInt("dir", 1);
            send(setup, "rot", one);
            int[] from = puzzle.start();
            from[0] = Math.floorMod(from[0] + 1, 4);
            check(reader.circuitRotations()[0] == from[0], "De draai staat niet op het blok");
            check(reader.getUpdateTag(level.registryAccess()).contains("CircuitRot"),
                    "De draaiingen gaan niet naar de spelers in de buurt");
            rotateToSolution(setup.hacker(), setup, puzzle, from);
            check(!Bypass.isHacking(setup.hacker()), "Na het goede circuit liep de hack nog");
            check(reader.tampered() && reader.circuitMode() == 0, "De lezer is niet gekraakt, of het deksel staat nog open");
            check(reader.getUpdateTag(level.registryAccess()).getBoolean("Tampered"),
                    "De spelers in de buurt horen niet dat de lezer gekraakt is");
            corner[0] = reader.tamperButton();
        });
        helper.runAfterDelay(80, () -> {
            check(!vaultOpen(helper, setup), "De kluisdeur ging niet weer dicht");
            BlockState state = level.getBlockState(setup.readerAbs());
            finder.setShiftKeyDown(true);
            state.useWithoutItem(level, finder, com.senne.imttech.bypass.ReaderTamper.cornerHit(state, setup.readerAbs(),
                    (corner[0] + 1) % 4));
        });
        helper.runAfterDelay(84, () -> {
            check(!vaultOpen(helper, setup), "Een verkeerde hoek opende de lezer");
            BlockState state = level.getBlockState(setup.readerAbs());
            state.useWithoutItem(level, finder, com.senne.imttech.bypass.ReaderTamper.cornerHit(state, setup.readerAbs(), corner[0]));
        });
        helper.runAfterDelay(88, () -> {
            check(vaultOpen(helper, setup), "De verborgen knop opende de lezer niet: " + lastEntry(setup.core()));
            int damage = setup.hacker().getMainHandItem().getDamageValue();
            Bypass.start(setup.hacker(), setup.readerAbs(), InteractionHand.MAIN_HAND);
            check(!Bypass.isHacking(setup.hacker()) && setup.hacker().getMainHandItem().getDamageValue() == damage,
                    "Een gekraakte lezer liet zich nog eens kraken (of het kostte een gebruik)");
            BlockState state = level.getBlockState(setup.readerAbs());
            boolean keeps = net.minecraft.world.level.block.Block.getDrops(state, level, setup.readerAbs(), helper.getBlockEntity(setup.reader()))
                    .stream().anyMatch(drop -> drop.has(com.senne.imttech.registry.ModDataComponents.READER_TAMPER.get()));
            check(keeps, "Een weggehakte gekraakte lezer vergeet dat hij gekraakt is");
        });
        helper.runAfterDelay(140, () -> {
            check(!vaultOpen(helper, setup), "De kluisdeur ging niet weer dicht");
            setup.owner().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BYPASS_KIT.get()));
            Vec3 near = helper.absoluteVec(new Vec3(8.5, 3, 6.5));
            setup.owner().teleportTo(near.x, near.y, near.z); // binnen het bereik van de kit
            Bypass.start(setup.owner(), setup.readerAbs(), InteractionHand.MAIN_HAND);
            InputDeviceBlockEntity reader = (InputDeviceBlockEntity) helper.getBlockEntity(setup.reader());
            check(Bypass.isHacking(setup.owner()) && reader.circuitMode() == 3, "De reparatie begon niet");
            Long seed = Bypass.seedOf(setup.owner());
            check(seed != null, "Geen getal voor de reparatie");
            CircuitPuzzle repair = CircuitPuzzle.repair(seed);
            rotateToSolution(setup.owner(), setup, repair, repair.start());
            check(!Bypass.isHacking(setup.owner()) && !reader.tampered(), "Na de reparatie is de lezer nog gekraakt");
            BlockState state = level.getBlockState(setup.readerAbs());
            state.useWithoutItem(level, finder, com.senne.imttech.bypass.ReaderTamper.cornerHit(state, setup.readerAbs(), corner[0]));
        });
        helper.runAfterDelay(146, () -> {
            check(!vaultOpen(helper, setup), "Na de reparatie opende de knop de lezer nog");
            helper.succeed();
        });
    }

    /**
     * Hoofdstuk 171: met een Reader Receiver bij je krijgt het circuit een RECEIVER. Aangesloten: de Receiver gaat uit je
     * inventaris de lezer in. Een Reader Remote koppel je door ermee op de lezer te klikken; daarna opent hij de lezer van
     * ver weg (binnen bereik, niet daarbuiten). Repareert de eigenaar de lezer, dan valt de Receiver eruit en doet de Remote
     * niets meer.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "bypass_reader")
    public static void bypass_reader_remote_and_receiver(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Setup setup = setup(helper, true);
        ItemStack remote = new ItemStack(ModItems.READER_REMOTE.get());
        helper.runAfterDelay(2, () -> {
            startLab(helper, setup);
            setup.hacker().getInventory().add(new ItemStack(ModItems.READER_RECEIVER.get()));
            CircuitPuzzle puzzle = null;
            for (int attempt = 0; attempt < 6 && puzzle == null; attempt++) {
                Bypass.start(setup.hacker(), setup.readerAbs(), InteractionHand.MAIN_HAND);
                Long seed = Bypass.seedOf(setup.hacker());
                check(seed != null, "De hack begon niet");
                CircuitPuzzle candidate = CircuitPuzzle.generate(seed, true);
                if (candidate.receiver() != null) {
                    puzzle = candidate;
                } else {
                    send(setup, "cancel", new CompoundTag()); // nog geen groep: zonder alarm
                }
            }
            check(puzzle != null, "Zes keer geen RECEIVER in het circuit");
            InputDeviceBlockEntity reader = (InputDeviceBlockEntity) helper.getBlockEntity(setup.reader());
            check(reader.circuitMode() == 2, "Het circuit met een Receiver ligt niet open");
            chooseGroup(setup, "lab");
            rotateToSolution(setup.hacker(), setup, puzzle, puzzle.start());
            check(reader.tampered() && reader.hasReceiver(), "De Receiver zit niet in de gekraakte lezer");
            check(!setup.hacker().getInventory().contains(new ItemStack(ModItems.READER_RECEIVER.get())),
                    "De Receiver is niet uit de inventaris van de hacker");
            com.senne.imttech.bypass.ReaderTamper.link(setup.hacker(), remote, setup.readerAbs());
            check(reader.tamperRemote() != null, "De Remote is niet gekoppeld");
        });
        helper.runAfterDelay(80, () -> {
            check(!vaultOpen(helper, setup), "De kluisdeur ging niet weer dicht");
            check(com.senne.imttech.bypass.ReaderTamper.use(setup.hacker(), remote) == 1, "De Remote opende de lezer niet");
        });
        helper.runAfterDelay(84, () -> {
            check(vaultOpen(helper, setup), "Na de Remote ging de kluisdeur niet open: " + lastEntry(setup.core()));
            Vec3 at = setup.hacker().position();
            setup.hacker().teleportTo(at.x + ImtConfig.Weapons.TRIGGER_RANGE + 20, at.y, at.z);
            check(com.senne.imttech.bypass.ReaderTamper.use(setup.hacker(), remote) == 0, "De Remote werkte buiten bereik");
            setup.hacker().teleportTo(at.x, at.y, at.z);
        });
        helper.runAfterDelay(140, () -> {
            setup.owner().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BYPASS_KIT.get()));
            Vec3 near = helper.absoluteVec(new Vec3(8.5, 3, 6.5));
            setup.owner().teleportTo(near.x, near.y, near.z); // binnen het bereik van de kit
            Bypass.start(setup.owner(), setup.readerAbs(), InteractionHand.MAIN_HAND);
            Long seed = Bypass.seedOf(setup.owner());
            check(seed != null, "De reparatie begon niet");
            CircuitPuzzle repair = CircuitPuzzle.repair(seed);
            rotateToSolution(setup.owner(), setup, repair, repair.start());
            InputDeviceBlockEntity reader = (InputDeviceBlockEntity) helper.getBlockEntity(setup.reader());
            check(!reader.tampered(), "De lezer is na de reparatie nog gekraakt");
            boolean dropped = !level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(setup.readerAbs()).inflate(2),
                    item -> item.getItem().is(ModItems.READER_RECEIVER.get())).isEmpty();
            check(dropped, "De Receiver viel er bij de reparatie niet uit");
            check(com.senne.imttech.bypass.ReaderTamper.use(setup.hacker(), remote) == 0, "De Remote werkte na de reparatie nog");
            helper.succeed();
        });
    }

    // ================================================================ Zakkenrollen

    /** Een slachtoffer met keycards in zijn zakken (en één in zijn hand), en een dief. */
    private record Pockets(ServerPlayer victim, ServerPlayer thief) {}

    /**
     * Het slachtoffer staat op (5, 3, 5) en kijkt naar het noorden; in zijn hand een keycard, in zijn
     * rugzak twee beschreven kaarten en een stapel van drie lege. De dief staat achter hem (zuidelijk).
     */
    private static Pockets pockets(GameTestHelper helper, String thiefName) {
        ServerPlayer victim = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(5, 3, 5), "pocket-victim");
        victim.getAbilities().instabuild = false;
        victim.getInventory().clearContent();
        victim.getInventory().selected = 0;
        victim.getInventory().setItem(0, card(1001, 2, "Hand card"));
        victim.getInventory().setItem(10, card(1002, 3, "Lab access"));
        victim.getInventory().setItem(11, card(1003, 5, "Vault"));
        victim.getInventory().setItem(12, new ItemStack(ModItems.KEYCARD.get(), 3));
        look(victim, 180); // naar het noorden
        ServerPlayer thief = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(5, 3, 5), thiefName);
        thief.getAbilities().instabuild = false;
        thief.getInventory().clearContent();
        Vec3 behind = helper.absoluteVec(new Vec3(5.5, 3, 7.0));
        thief.teleportTo(behind.x, behind.y, behind.z);
        look(thief, 180);
        Pickpocket.clear();
        return new Pockets(victim, thief);
    }

    private static ItemStack card(int number, int colour, String label) {
        ItemStack stack = new ItemStack(ModItems.KEYCARD.get());
        KeycardItem.write(stack, new KeycardData("10.0.0.9", "pocket-net", number, colour, label));
        return stack;
    }

    /** Laat een speler deze kant op kijken (0 = zuid, 180 = noord), ook met zijn hoofd. */
    private static void look(ServerPlayer player, float yaw) {
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.yHeadRotO = yaw;
        player.yRotO = yaw;
        player.setXRot(0);
    }

    /** Hoeveel keycards iemand bij zich heeft. */
    private static int keycards(ServerPlayer player) {
        int count = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.getItem() instanceof KeycardItem) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /**
     * Van voren lukt het niet ("hij zou je zien"). Van achteren opent de zak: drie kaarten (de kaart in
     * zijn hand zit niet in een zak). Trek je er één uit, dan heb jij hem en is hij hem kwijt (uit een
     * stapel één). Daarna moet je even wachten voor je het bij hem weer mag proberen.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "pickpocket")
    public static void pickpocket_from_behind(GameTestHelper helper) {
        Pockets p = pockets(helper, "pocket-thief");
        helper.runAfterDelay(2, () -> {
            Vec3 front = helper.absoluteVec(new Vec3(5.5, 3, 4.0));
            p.thief().teleportTo(front.x, front.y, front.z);
            check(!Pickpocket.tryStart(p.thief(), p.victim()), "Van voren kon de dief toch in de zak");
            Vec3 behind = helper.absoluteVec(new Vec3(5.5, 3, 7.0));
            p.thief().teleportTo(behind.x, behind.y, behind.z);
            check(Pickpocket.tryStart(p.thief(), p.victim()), "Van achteren ging de zak niet open");
            check(Pickpocket.cardsInPocket(p.thief()) == 3, "Kaarten in de zak: " + Pickpocket.cardsInPocket(p.thief()));
            int before = keycards(p.victim());
            CompoundTag args = new CompoundTag();
            args.putInt("index", 0);
            Pickpocket.handle(p.thief(), new PocketPayload(p.victim().getId(), "take", args));
            check(keycards(p.thief()) == 1, "De dief heeft geen kaart: " + keycards(p.thief()));
            check(keycards(p.victim()) == before - 1, "Het slachtoffer is niets kwijt");
            check(p.victim().getInventory().getItem(0).getItem() instanceof KeycardItem, "De kaart uit zijn hand is weg");
            check(!Pickpocket.isStealing(p.thief()), "Na het pikken stond de zak nog open");
            check(!Pickpocket.tryStart(p.thief(), p.victim()) && Pickpocket.waitFor(p.thief(), p.victim()) > 0,
                    "Meteen nog een keer mocht");
            check(!p.thief().hasEffect(MobEffects.GLOWING), "Een gelukte poging liet de dief oplichten");
            helper.succeed();
        });
    }

    /**
     * Hoofdstuk 100 (jouw keuze): de keycard aan iemands nek komt ook in de zak. Het slachtoffer heeft alleen nog de kaart in
     * zijn hand (die telt niet) en een kaart aan zijn nek: de zak heeft één kaart, en die pakken = zijn nek is leeg.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "pickpocket_neck")
    public static void pickpocket_takes_the_neck_card(GameTestHelper helper) {
        Pockets p = pockets(helper, "neck-thief");
        for (int slot : new int[]{10, 11, 12}) {
            p.victim().getInventory().setItem(slot, ItemStack.EMPTY);
        }
        com.senne.imttech.guns.Gear.setNeck(p.victim(), card(1004, 1, "Neck card"));
        helper.runAfterDelay(2, () -> {
            check(Pickpocket.tryStart(p.thief(), p.victim()), "Van achteren ging de zak niet open");
            check(Pickpocket.cardsInPocket(p.thief()) == 1, "Kaarten in de zak: " + Pickpocket.cardsInPocket(p.thief()));
            CompoundTag args = new CompoundTag();
            args.putInt("index", 0);
            Pickpocket.handle(p.thief(), new PocketPayload(p.victim().getId(), "take", args));
            check(keycards(p.thief()) == 1 && p.thief().getInventory().countItem(ModItems.KEYCARD.get()) == 1,
                    "De dief heeft de nekkaart niet");
            check(com.senne.imttech.guns.Gear.neck(p.victim()).isEmpty(), "De kaart hangt nog aan de nek van het slachtoffer");
            helper.succeed();
        });
    }

    /**
     * Draait het slachtoffer zich om en ziet hij de dief, dan is die betrapt: de zak gaat dicht en de
     * dief licht op. Dat gebeurt ook als de meter op het scherm vol is ("caught").
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "pickpocket_caught")
    public static void pickpocket_caught_when_seen(GameTestHelper helper) {
        Pockets p = pockets(helper, "pocket-thief");
        ServerPlayer second = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(5, 3, 5), "pocket-thief-2");
        Vec3 behind = helper.absoluteVec(new Vec3(6.2, 3, 6.6));
        second.teleportTo(behind.x, behind.y, behind.z);
        helper.runAfterDelay(2, () -> {
            check(Pickpocket.tryStart(p.thief(), p.victim()), "De zak ging niet open");
            look(p.victim(), 0); // hij draait zich om, naar het zuiden
        });
        helper.runAfterDelay(5, () -> {
            check(!Pickpocket.isStealing(p.thief()), "Hij draaide zich om, maar de zak stond nog open");
            check(p.thief().hasEffect(MobEffects.GLOWING), "De betrapte dief licht niet op");
            look(p.victim(), 180);
            check(Pickpocket.tryStart(second, p.victim()), "De tweede dief kon niet in de zak");
            Pickpocket.handle(second, PocketPayload.of(p.victim().getId(), "caught"));
            check(!Pickpocket.isStealing(second) && second.hasEffect(MobEffects.GLOWING),
                    "Een volle meter betrapte de tweede dief niet");
            check(keycards(second) == 0, "De betrapte dief kreeg toch een kaart");
            helper.succeed();
        });
    }

    /**
     * Loopt het slachtoffer weg, dan houdt het op (zonder betrapt te zijn). Spelers in creative hebben
     * niets in hun zakken te pikken.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "pickpocket_away")
    public static void pickpocket_victim_walks_away(GameTestHelper helper) {
        Pockets p = pockets(helper, "pocket-thief");
        helper.runAfterDelay(2, () -> {
            check(Pickpocket.tryStart(p.thief(), p.victim()), "De zak ging niet open");
            Vec3 far = helper.absoluteVec(new Vec3(5.5, 3, 1.0));
            p.victim().teleportTo(far.x, far.y, far.z);
        });
        helper.runAfterDelay(5, () -> {
            check(!Pickpocket.isStealing(p.thief()), "Hij liep weg, maar de zak stond nog open");
            check(!p.thief().hasEffect(MobEffects.GLOWING), "Weglopen telde als betrapt");
            ServerPlayer creative = helper.makeMockServerPlayerInLevel();
            Vec3 at = helper.absoluteVec(new Vec3(5.5, 3, 5.5));
            creative.teleportTo(at.x, at.y, at.z);
            look(creative, 180);
            check(!creative.isCreative() || !Pickpocket.tryStart(p.thief(), creative), "Een speler in creative werd gezakkenrold");
            helper.succeed();
        });
    }
}
