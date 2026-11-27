package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.car.RcCars;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.logic.LogicStore;
import com.senne.imttech.logic.program.GraphConverter;
import com.senne.imttech.logic.program.Library;
import com.senne.imttech.logic.program.LogicGraph;
import com.senne.imttech.logic.program.LogicProgram;
import com.senne.imttech.logic.program.Op;
import com.senne.imttech.logic.program.ProgramKind;
import com.senne.imttech.logic.program.ScriptParser;
import com.senne.imttech.network.OsActionPayload;
import com.senne.imttech.network.OsSnapshotPayload;
import com.senne.imttech.network.RcCarProgramsPayload;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.os.EventLog;
import com.senne.imttech.security.os.SecurityOs;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor de kleine dingen van hoofdstuk 140 (jouw lijst van 19 november) die geen eigen testbestand hebben. Wat bij
 * een bestaand onderwerp hoort, staat daar (de taal in LogicGameTests, het logboek in LogWatchGameTests, ...).
 *
 * Elke test gebruikt een naam van een bestaande groep ("batch"): een nieuwe naam zet alle groepen in een andere
 * volgorde, en dan vallen tests om die er niets mee te maken hebben (zie de uitleg bij de wiebeltests).
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class Small140GameTests {
    private Small140GameTests() {}

    private static final String ARENA = "empty";

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    // ================================================================ De Laser Turret kun je maken

    /**
     * Jouw wens: "je moet laser turrets kunnen maken". Het recept is dat van de Rocket Turret, met glowstone (de lens van de
     * laser) in plaats van de dispenser; het Raven Circuit blijft erin (jouw keuze van 25 september: een torentje maak je
     * met een onderdeel uit de bunker).
     *
     * Een Laser Turret die je weghakt, geeft zichzelf terug. Vroeger gaf hij wat ijzer en soms een chip: toen kon je hem
     * nog niet maken, en stond hij alleen in de toren en de bunker.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "security")
    public static void laser_turret_can_be_made_and_comes_back(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        ItemStack chip = new ItemStack(ModItems.COMPUTER_CHIP.get());
        CraftingInput grid = CraftingInput.of(3, 3, List.of(
                iron, new ItemStack(Items.GLOWSTONE), iron,
                chip, new ItemStack(ModItems.RAVEN_CIRCUIT.get()), chip,
                iron, new ItemStack(Items.OBSERVER), iron));
        ItemStack made = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level)
                .map(recipe -> recipe.value().assemble(grid, level.registryAccess()))
                .orElse(ItemStack.EMPTY);
        check(made.is(ModItems.SECURITY_TURRET.get()) && made.getCount() == 1,
                "De crafting table maakt geen Laser Turret van ijzer, glowstone, chips, een Raven Circuit en een observer: " + made);
        check(level.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "security_turret")).isPresent(),
                "Het recept security_turret bestaat niet");

        // Zonder het Raven Circuit (een redstoneblok in het midden) lukt het niet: het torentje blijft achter de bunker.
        CraftingInput withoutCircuit = CraftingInput.of(3, 3, List.of(
                iron, new ItemStack(Items.GLOWSTONE), iron,
                chip, new ItemStack(Items.REDSTONE_BLOCK), chip,
                iron, new ItemStack(Items.OBSERVER), iron));
        check(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, withoutCircuit, level).isEmpty(),
                "Een Laser Turret lukt ook zonder Raven Circuit");

        // Weghakken geeft het torentje zelf terug (één stuk), geen schroot.
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, ModBlocks.SECURITY_TURRET.get());
        BlockPos abs = helper.absolutePos(pos);
        List<ItemStack> drops = Block.getDrops(level.getBlockState(abs), level, abs, level.getBlockEntity(abs));
        check(drops.size() == 1 && drops.getFirst().is(ModItems.SECURITY_TURRET.get()) && drops.getFirst().getCount() == 1,
                "Een weggehakte Laser Turret geeft niet zichzelf terug maar " + drops);
        helper.succeed();
    }

    // ================================================================ Het logboek: echte tijd, apparaat en groepen

    /**
     * Jouw wens: "logs verander aantal sec geleden naar datum + tijd ... er moet ook filter zijn voor sorteer op datum,
     * plaats... ook moet je kunnen zoeken op 1 specifiek device", en: "ik wil de echte datum en tijd van de server
     * bijvoorbeeld 19/11/26 - 22:18".
     *
     * Een regel van het logboek onthoudt de echte tijd (de klok van de server), zijn apparaat en de groepen van de keycard.
     * De app Logs krijgt ze van de server, toont de tijd in de tijdzone van je eigen pc, en sorteert en zoekt erop. Een
     * markering (when logged: met flag) houdt alles vast, bewaren en laden ook, en een logboek van voor dit hoofdstuk
     * laadt nog precies zoals het was.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "security_os")
    public static void log_lines_keep_their_time_device_and_groups(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // De klok, met jouw eigen voorbeeld: 19 november 2026 om 21:18 UTC is 22:18 in België (wintertijd).
        long moment = ZonedDateTime.of(2026, 11, 19, 21, 18, 30, 0, ZoneOffset.UTC).toInstant().toEpochMilli();
        String belgium = EventLog.clock(moment, ZoneId.of("Europe/Brussels"));
        check(belgium.equals("19/11/26 - 22:18"), "De tijd in België is \"" + belgium + "\" in plaats van 19/11/26 - 22:18");
        check(EventLog.clock(moment, ZoneOffset.UTC).equals("19/11/26 - 21:18"), "De tijd in UTC klopt niet: " + EventLog.clock(moment, ZoneOffset.UTC));
        check(EventLog.clock(0, ZoneOffset.UTC).equals(EventLog.NO_CLOCK) && EventLog.NO_CLOCK.length() == belgium.length(),
                "Een regel zonder echte tijd toont geen streepjes van dezelfde lengte: " + EventLog.clock(0, ZoneOffset.UTC));

        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(4, 3, 4), "log140-owner");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, new BlockPos(2, 3, 2), owner);
        String cardLine = "Someone used card #1001 (staff, lab) at Lab door";
        long before = System.currentTimeMillis();
        core.logEvent(EventLog.Type.ENTRY, cardLine, "Lab door", List.of("staff", "lab"));
        core.logEvent(EventLog.Type.SYSTEM, "a plain line");
        long after = System.currentTimeMillis();
        EventLog.Entry card = entry(core.log(), cardLine);
        check(card.device().equals("Lab door") && card.groups().equals(List.of("staff", "lab")),
                "De regel kent zijn apparaat of groepen niet: " + card);
        check(card.wall() >= before && card.wall() <= after, "De echte tijd van de regel is niet die van nu: " + card.wall());
        EventLog.Entry plain = entry(core.log(), "a plain line");
        check(plain.device().isEmpty() && plain.groups().isEmpty() && plain.wall() >= before,
                "Een regel zonder apparaat kreeg er toch een, of geen tijd: " + plain);

        // Markeren houdt de tijd, het apparaat en de groepen.
        check(core.log().flag(card, "why"), "De regel markeren lukte niet");
        EventLog.Entry flagged = entry(core.log(), cardLine);
        check(flagged.flag().equals("why") && flagged.wall() == card.wall() && flagged.device().equals("Lab door")
                && flagged.groups().equals(List.of("staff", "lab")), "Na het markeren is de regel iets kwijt: " + flagged);

        // Bewaren en laden: alles komt terug.
        check(EventLog.load(core.log().save()).entries().equals(core.log().entries()), "Bewaren en laden veranderde het logboek");

        // Een logboek van voor dit hoofdstuk (alleen tijd, soort en tekst): laadt zonder tijd, apparaat en groepen, en
        // wordt ook weer zo bewaard (geen lege velden erbij).
        CompoundTag oldLine = new CompoundTag();
        oldLine.putLong("T", 1234L);
        oldLine.putString("K", "ENTRY");
        oldLine.putString("X", "tunnelsensor pressed Gate button");
        ListTag oldLog = new ListTag();
        oldLog.add(oldLine);
        EventLog old = EventLog.load(oldLog);
        EventLog.Entry oldEntry = old.entries().getFirst();
        check(oldEntry.wall() == 0 && oldEntry.device().isEmpty() && oldEntry.groups().isEmpty() && oldEntry.time() == 1234L,
                "Een oude regel laadt niet zoals hij was: " + oldEntry);
        CompoundTag again = old.save().getCompound(0);
        check(!again.contains("W") && !again.contains("D") && !again.contains("G"), "Een oude regel krijgt bij het bewaren lege velden: " + again);

        // De desktop: de app Logs krijgt de tijd (w), het apparaat (d) en de groepen (g), en nog altijd "ago" voor een spel
        // met een oudere versie van de mod.
        SecurityOs.open(owner, core.getBlockPos());
        CompoundTag shown = SecurityOs.snapshot(core, level, SecurityOs.session(owner), true);
        CompoundTag cardShown = null;
        CompoundTag plainShown = null;
        for (Tag element : shown.getList("log", Tag.TAG_COMPOUND)) {
            CompoundTag line = (CompoundTag) element;
            if (line.getString("x").equals(cardLine)) {
                cardShown = line;
            } else if (line.getString("x").equals("a plain line")) {
                plainShown = line;
            }
        }
        check(cardShown != null && plainShown != null, "De regels staan niet in wat de desktop krijgt");
        check(cardShown.getString("d").equals("Lab door") && cardShown.getString("g").equals("staff, lab")
                && cardShown.getLong("w") == card.wall() && cardShown.contains("ago") && cardShown.getString("f").equals("why"),
                "De desktop krijgt de tijd, het apparaat of de groepen niet: " + cardShown);
        check(!plainShown.contains("d") && !plainShown.contains("g") && plainShown.getLong("w") == plain.wall(),
                "Een regel zonder apparaat krijgt op de desktop toch een apparaat of groep: " + plainShown);
        helper.succeed();
    }

    /** De regel met precies deze tekst (de nieuwste als er meer zijn). */
    private static EventLog.Entry entry(EventLog log, String text) {
        return log.entries().reversed().stream().filter(entry -> entry.text().equals(text)).findFirst()
                .orElseThrow(() -> new GameTestAssertException("Geen regel \"" + text + "\" in het logboek"));
    }

    // ================================================================ Geen maximum van 16 programma's meer

    /** Bewaart een serverdiagram via de desktop, zoals de app Logic dat doet (de knop Save). */
    private static void save(ServerPlayer player, BlockPos coreAbs, String name, String code) {
        CompoundTag args = new CompoundTag();
        args.putString("old", "");
        args.putString("name", name);
        args.put("graph", GraphConverter.toGraph(ScriptParser.parseUnchecked(code, ProgramKind.SERVER, Library.EMPTY), null).save());
        args.putString("source", code);
        args.putString("kind", ProgramKind.SERVER.name());
        SecurityOs.handleAction(player, new OsActionPayload(coreAbs, "logic_save", args));
    }

    /**
     * Wat de app Logic van de server krijgt, stuk voor stuk, tot er niets meer komt: elk stuk gaat door de echte code van
     * het bericht (inpakken en weer uitpakken), want pas bij het uitpakken telt Minecraft of het onder de 2 MB blijft. Een
     * testspeler krijgt zijn berichten anders rechtstreeks, zonder die controle. Geeft de programma's op hun naam (kleine
     * letters), zoals je spel ze onthoudt. {@code stats}: [0] = hoeveel stukken, [1] = het grootste stuk in bytes, [2] =
     * hoeveel programma's er in het laatste stuk zaten.
     */
    private static Map<String, LogicProgram> receive(SecurityCoreBlockEntity core, SecurityOs.Session session, int[] stats) {
        Map<String, LogicProgram> known = new LinkedHashMap<>();
        stats[0] = 0;
        stats[1] = 0;
        stats[2] = 0;
        for (int round = 0; round < 500; round++) {
            CompoundTag data = new CompoundTag();
            SecurityOs.logicSnapshot(data, core.logic(), session);
            if (!data.contains("logic")) {
                return known;
            }
            io.netty.buffer.ByteBuf buffer = io.netty.buffer.Unpooled.buffer();
            CompoundTag logic;
            try {
                OsSnapshotPayload.STREAM_CODEC.encode(buffer, new OsSnapshotPayload(core.getBlockPos(), data));
                logic = OsSnapshotPayload.STREAM_CODEC.decode(buffer).data().getCompound("logic");
            } finally {
                buffer.release();
            }
            if (logic.getBoolean("full")) {
                known.clear();
            }
            for (Tag element : logic.getList("programs", Tag.TAG_COMPOUND)) {
                LogicProgram program = LogicProgram.load((CompoundTag) element);
                known.put(program.name().toLowerCase(Locale.ROOT), program);
            }
            Set<String> names = new HashSet<>();
            for (Tag element : logic.getList("order", Tag.TAG_STRING)) {
                names.add(element.getAsString().toLowerCase(Locale.ROOT));
            }
            known.keySet().retainAll(names);
            stats[0]++;
            stats[1] = Math.max(stats[1], logic.sizeInBytes());
            stats[2] = logic.getList("programs", Tag.TAG_COMPOUND).size();
            if (!logic.getBoolean("more")) {
                return known;
            }
        }
        throw new GameTestAssertException("De server bleef stukken van de programmalijst sturen (meer dan 500)");
    }

    /** Een programma zo groot als het maar kan: 200 blokjes met lange teksten, en 8000 tekens code. */
    private static LogicProgram bigProgram(String name) {
        LogicGraph graph = new LogicGraph();
        LogicGraph.Node last = graph.add(Op.EVERY, 0, 0);
        last.number = 60;
        String text = "A long line for the log, so that this block is about as big as a block can be. ".repeat(2);
        for (int i = 1; i < LogicGraph.MAX_NODES; i++) {
            LogicGraph.Node next = graph.add(Op.LOG, (i % 10) * 60, (i / 10) * 30);
            next.text = text + i;
            last.next = next.id;
            last = next;
        }
        return new LogicProgram(name, false, graph, ("# " + "x".repeat(77) + "\n").repeat(100));
    }

    /**
     * Jouw wens: "max 16 diagrams, haal dit maximum weg", en later: "ik wil dat je zoveel scripts (diagrammen) kunt maken
     * als je wilt, de sd card formaten blijven gewoon hoe het nu is".
     *
     * Veertig diagrammen bewaren lukt (eerst zei de zeventiende "a server holds at most 16 diagrams"). De lijst gaat in
     * stukken naar je spel: twintig programma's zo groot als het maar kan zijn samen ruim 2 MB, meer dan Minecraft in één
     * bericht toelaat (je viel dan van de server), en komen nu in een paar stukken die elk ruim onder die grens blijven.
     * Daarna stuurt de server alleen nog wat veranderde. Bewaren en laden houdt alles, en de veiligheidsgrens uit de config
     * ([logic] maxPrograms) houdt een nieuw programma tegen.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "security_os")
    public static void logic_holds_many_programs(GameTestHelper helper) {
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(4, 3, 4), "many-owner");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, new BlockPos(2, 3, 2), owner);
        BlockPos rack = new BlockPos(4, 3, 2);
        ImtTechGameTests.placeServer(helper, rack, core);
        BlockPos abs = core.getBlockPos();
        helper.runAfterDelay(3, () -> {
            ImtTechGameTests.startServer(helper, rack, core);
            SecurityOs.open(owner, abs);
            for (int i = 1; i <= 40; i++) {
                save(owner, abs, "Diagram " + i, "when every(" + (10 + i) + "):\n    log(\"tick " + i + "\")\n");
            }
            LogicStore store = core.logic();
            check(store.programs().size() == 40, "Van de 40 diagrammen zijn er " + store.programs().size() + " bewaard");
            SecurityOs.Session session = SecurityOs.session(owner);
            check(session != null, "De desktop staat niet open");

            // Een desktop die net opengaat, krijgt alle 40 (klein: in één stuk).
            int[] stats = new int[3];
            SecurityOs.forgetSentLogic(session);
            Map<String, LogicProgram> got = receive(core, session, stats);
            check(got.size() == 40 && got.containsKey("diagram 17") && got.get("diagram 40").graph().size() == 2,
                    "Het scherm kreeg " + got.size() + " van de 40 diagrammen (in " + stats[0] + " stukken)");
            check(stats[0] == 1, "40 kleine diagrammen kwamen in " + stats[0] + " stukken in plaats van 1");

            // Twintig programma's zo groot als het kan: samen te groot voor één bericht, dus in stukken.
            for (int i = 1; i <= 20; i++) {
                store.put(null, bigProgram("Big " + i));
            }
            SecurityOs.forgetSentLogic(session);
            got = receive(core, session, stats);
            check(got.size() == 60, "Het scherm kreeg " + got.size() + " van de 60 programma's (in " + stats[0] + " stukken)");
            check(stats[0] >= 3, "20 volle programma's kwamen in " + stats[0] + " stuk(ken): dat past niet in één bericht");
            check(stats[1] < 1_500_000, "Een stuk van de lijst was " + stats[1] + " bytes: te dicht bij de 2 MB van Minecraft");
            check(got.get("big 20").graph().size() == LogicGraph.MAX_NODES && got.get("big 20").source().length() == 8000,
                    "Een groot programma kwam niet heel aan: " + got.get("big 20").graph().size() + " blokjes");

            // Niets veranderd: er komt niets. Eén diagram erbij: alleen dat ene gaat mee, met alle namen.
            CompoundTag nothing = new CompoundTag();
            SecurityOs.logicSnapshot(nothing, store, session);
            check(!nothing.contains("logic"), "Zonder verandering stuurde de server de programma's toch opnieuw");
            // (Rechtstreeks in de lijst: Save op de desktop stuurt het nieuwe diagram zelf al meteen naar het scherm.)
            String newCode = "when every(99):\n    log(\"new\")\n";
            store.put(null, new LogicProgram("Diagram 41", true,
                    GraphConverter.toGraph(ScriptParser.parseUnchecked(newCode, ProgramKind.SERVER, Library.EMPTY), null), newCode));
            Map<String, LogicProgram> delta = receive(core, session, stats);
            check(stats[0] == 1 && stats[2] == 1 && delta.containsKey("diagram 41"),
                    "Na één nieuw diagram gingen er " + stats[2] + " programma's mee in " + stats[0] + " stukken (verwacht 1 en 1)");
            // Een diagram weg: het staat niet meer bij de namen.
            check(store.remove("Diagram 1"), "Diagram 1 weghalen lukte niet");
            CompoundTag removed = new CompoundTag();
            SecurityOs.logicSnapshot(removed, store, session);
            Set<String> names = new HashSet<>();
            for (Tag element : removed.getCompound("logic").getList("order", Tag.TAG_STRING)) {
                names.add(element.getAsString());
            }
            check(names.size() == 60 && !names.contains("Diagram 1") && names.contains("Diagram 41")
                    && removed.getCompound("logic").getList("programs", Tag.TAG_COMPOUND).isEmpty(),
                    "Na het weghalen van een diagram klopt de lijst met namen niet: " + names.size() + " namen");

            // Bewaren en laden (en een backup terugzetten) houdt ze alle 60; eerst vielen ze na de zestiende weg.
            LogicStore loaded = LogicStore.load(store.save());
            check(loaded.programs().size() == 60, "Na bewaren en laden zijn er nog " + loaded.programs().size() + " van de 60");
            LogicStore restored = LogicStore.load(new CompoundTag());
            restored.restoreFrom(loaded, false);
            check(restored.programs().size() == 60, "Een backup zette " + restored.programs().size() + " van de 60 terug");

            // De veiligheidsgrens uit de config: is die bereikt, dan komt er geen nieuw programma bij.
            float ceiling = ImtConfig.Logic.MAX_PROGRAMS;
            try {
                ImtConfig.Logic.MAX_PROGRAMS = 60;
                save(owner, abs, "One too many", "when every(5):\n    log(\"x\")\n");
                check(store.program("One too many") == null, "Boven de veiligheidsgrens kwam er toch een programma bij");
                ImtConfig.Logic.MAX_PROGRAMS = 0; // 0 = geen grens
                save(owner, abs, "One more", "when every(5):\n    log(\"x\")\n");
                check(store.program("One more") != null, "Zonder veiligheidsgrens (0) lukte bewaren niet");
            } finally {
                ImtConfig.Logic.MAX_PROGRAMS = ceiling;
            }
            helper.succeed();
        });
    }

    /**
     * De lijst met RC programs op het scherm van een RC Car (de knop Program). Zonder maximum kunnen dat er veel zijn; het
     * bericht droeg er 32 en liet de knop daarboven stil niets doen. Nu gaan ze allemaal mee, met hun code zolang die samen
     * in het bericht past; het programma dat op de auto staat, krijgt zijn code altijd. De rest laad je gewoon, en lees je
     * in de app Logic.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "security_os")
    public static void rc_car_lists_many_programs(GameTestHelper helper) {
        List<LogicProgram> all = new ArrayList<>();
        for (int i = 1; i <= 300; i++) {
            String code = "def route" + i + "():\n" + "    forward(1)\n".repeat(120);
            all.add(new LogicProgram("Route " + i, true, new LogicGraph(), code, ProgramKind.CAR));
        }
        all.add(new LogicProgram("Secret", true, new LogicGraph(), "def go():\n    forward(1)\n", ProgramKind.CAR, true, "someone"));
        List<RcCarProgramsPayload.Program> list = RcCars.programList(all, "Route 250");
        check(list.size() == 301 && list.getFirst().name().equals("Route 1") && list.get(249).name().equals("Route 250"),
                "De lijst heeft " + list.size() + " RC programs in plaats van 301, of een andere volgorde");
        int code = 0;
        int previews = 0;
        for (RcCarProgramsPayload.Program program : list) {
            code += program.source().length();
            previews += program.preview() && !program.locked() ? 1 : 0;
            check(program.preview() || program.source().isEmpty(), program.name() + " heeft code maar geen preview");
        }
        check(code <= RcCarProgramsPayload.CODE_BUDGET, "Er gaat " + code + " tekens code mee, meer dan het bericht mag dragen");
        check(previews > 32 && previews < 300, previews + " van de 300 RC programs kregen hun code mee");
        RcCarProgramsPayload.Program onCar = list.get(249);
        check(onCar.preview() && onCar.source().startsWith("def route250():"), "Het programma dat op de auto staat, kreeg zijn code niet mee");
        RcCarProgramsPayload.Program locked = list.getLast();
        check(locked.locked() && locked.preview() && locked.source().isEmpty(), "Een programma op slot ging niet zonder code mee: " + locked);
        // Het hele bericht, door zijn eigen code heen en terug (eerst mislukte het inpakken boven de 32 programma's).
        RcCarProgramsPayload payload = new RcCarProgramsPayload(1, "many-owner", false, true, "many-owner", "", "Route 250", false,
                false, "", "", false, list);
        io.netty.buffer.ByteBuf buffer = io.netty.buffer.Unpooled.buffer();
        try {
            RcCarProgramsPayload.STREAM_CODEC.encode(buffer, payload);
            check(buffer.readableBytes() < 1_000_000, "Het bericht met de RC programs is " + buffer.readableBytes() + " bytes");
            check(RcCarProgramsPayload.STREAM_CODEC.decode(buffer).programs().equals(list), "De lijst kwam anders uit het bericht");
        } finally {
            buffer.release();
        }
        // Een gewone server met een paar programma's: elk met zijn code, zoals altijd.
        List<RcCarProgramsPayload.Program> few = RcCars.programList(all.subList(0, 16), "");
        check(few.stream().allMatch(program -> program.preview() && !program.source().isEmpty()), "Met 16 RC programs ging niet van elk de code mee");
        helper.succeed();
    }

    /**
     * De volumebalk "I.M.T Technology" (jouw wens: "al de IMT technology sounds zijn vaak heel luid, kun je zorgen dat je
     * dit in instelling kunt aanpassen met een eigen balk en dat standaard alles wat stiller is").
     *
     * De balk zelf leeft in het spel van een speler (client/ImtVolume en twee mixins), en een testserver heeft geen geluid:
     * dat deel bekijkt de fotoronde ({@code -Ponly=volume}). Wat hier wel kan: je spel herkent een geluid van de mod aan
     * zijn naam ({@code imttech:...}), dus elk geluid dat de mod registreert, moet in sounds.json staan (anders speelt het
     * niet eens), en wat daar staat, moet naar een bestand wijzen dat er is. Zo valt een nieuw geluid nooit buiten de balk.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "voice")
    public static void every_mod_sound_is_known_to_the_volume_slider(GameTestHelper helper) {
        com.google.gson.JsonObject sounds;
        String path = "/assets/" + ImtTech.MODID + "/sounds.json";
        try (java.io.InputStream in = Small140GameTests.class.getResourceAsStream(path)) {
            check(in != null, "Het bestand " + path + " is er niet");
            sounds = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in,
                    java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new GameTestAssertException("Het bestand " + path + " kon niet gelezen worden: " + e.getMessage());
        }
        int registered = 0;
        for (ResourceLocation id : net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.keySet()) {
            if (!id.getNamespace().equals(ImtTech.MODID)) {
                continue;
            }
            registered++;
            check(sounds.has(id.getPath()), "Het geluid " + id + " staat niet in sounds.json: het speelt dan niet, en de "
                    + "volumebalk kent het niet");
        }
        check(registered > 50, "Er zijn maar " + registered + " geluiden van de mod geregistreerd");
        for (var entry : sounds.entrySet()) {
            var files = entry.getValue().getAsJsonObject().getAsJsonArray("sounds");
            check(files != null && !files.isEmpty(), "Het geluid " + entry.getKey() + " in sounds.json heeft geen bestanden");
            for (com.google.gson.JsonElement file : files) {
                boolean other = file.isJsonObject() && file.getAsJsonObject().has("type")
                        && "event".equals(file.getAsJsonObject().get("type").getAsString());
                String name = file.isJsonObject() ? file.getAsJsonObject().get("name").getAsString() : file.getAsString();
                ResourceLocation location = ResourceLocation.parse(name);
                if (other || !location.getNamespace().equals(ImtTech.MODID)) {
                    continue; // een verwijzing naar een ander geluid, of een bestand van Minecraft zelf
                }
                String ogg = "/assets/" + ImtTech.MODID + "/sounds/" + location.getPath() + ".ogg";
                check(Small140GameTests.class.getResource(ogg) != null, "Het geluid " + entry.getKey()
                        + " in sounds.json wijst naar " + ogg + ", en dat bestand is er niet");
            }
        }
        helper.succeed();
    }
}
