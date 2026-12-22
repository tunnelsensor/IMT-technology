package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.logic.program.GraphConverter;
import com.senne.imttech.logic.program.LogicProgram;
import com.senne.imttech.logic.program.ProgramKind;
import com.senne.imttech.logic.program.ScriptParser;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.os.EventLog;
import com.senne.imttech.training.Shots;
import com.senne.imttech.training.Training;
import com.senne.imttech.training.TrainingReport;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor trainingen zoals Rookie squad (hoofdstuk 26): wat een treffer doet (trainingsschoten of echt), wanneer
 * een training stopt, het rapport, en de diagrammen die {@code when training_started/training_ended} horen.
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class TrainingGameTests {
    private TrainingGameTests() {}

    private static final String ARENA = "empty";

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    /** Hoe lang het aftellen duurt, plus een beetje. */
    private static int afterCountdown() {
        return Math.round(com.senne.imttech.config.ImtConfig.Training.COUNTDOWN_SECONDS * 20) + 5;
    }

    /** Een serverdiagram uit deze code (de code moet kloppen). */
    private static LogicProgram diagram(String name, String code) {
        return new LogicProgram(name, true, GraphConverter.toGraph(ScriptParser.parse(code, ProgramKind.SERVER), null), code,
                ProgramKind.SERVER);
    }

    private static boolean logged(SecurityCoreBlockEntity core, EventLog.Type type, String text) {
        return core.log().entries().stream().anyMatch(entry -> entry.type() == type && entry.text().equals(text));
    }

    /**
     * Trainingsschoten: een treffer doet geen schade, maar kost een leven (en maakt even trager). Een tweede treffer
     * vlak erna telt niet mee (één schot is één leven); een seconde later wel.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "training")
    public static void training_shots_do_no_damage_but_count(GameTestHelper helper) {
        ServerPlayer trainee = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(6, 2, 6), "trainee-shots");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, new BlockPos(2, 3, 2), trainee);
        helper.runAfterDelay(5, () -> check(Training.start(helper.getLevel(), core, trainee,
                new Training.Settings("Bootcamp", Training.Mode.TRAINING_SHOTS, 3, 0), null) == null, "De training begon niet"));
        helper.runAfterDelay(5 + afterCountdown(), () -> {
            Training.Session session = Training.of(trainee.getUUID());
            check(session != null && session.running(), "Na het aftellen is de training niet bezig");
            float health = trainee.getHealth();
            check(Shots.hit(helper.getLevel(), trainee, trainee.damageSources().generic(), 5, "Test turret"), "Het schot raakte niet");
            check(trainee.getHealth() == health, "Een trainingsschot deed toch schade");
            check(session.hits() == 1 && session.lives() == 2, "Na een treffer: " + session.hits() + " hits, " + session.lives() + " lives");
            check(trainee.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Na een treffer is de trainee niet trager");
            Shots.hit(helper.getLevel(), trainee, trainee.damageSources().generic(), 5, "Test turret");
            check(session.hits() == 1, "Een tweede treffer vlak erna telde toch mee");
        });
        helper.runAfterDelay(5 + afterCountdown() + 30, () -> {
            Training.Session session = Training.of(trainee.getUUID());
            Shots.hit(helper.getLevel(), trainee, trainee.damageSources().generic(), 5, "Test turret");
            check(session != null && session.hits() == 2 && session.lives() == 1, "Een seconde later telde de treffer niet");
            Training.end(helper.getLevel(), session, Training.Result.STOPPED);
            helper.succeed();
        });
    }

    /**
     * Lethal (19 oktober: "als je lethal gebruikt moet je geen levens kunnen instellen"): een treffer doet echte schade
     * en telt mee, maar kost geen leven, ook al staat Lives op 1. De training duurt tot de trainee doodgaat: de
     * diagrammen horen het (training_started en training_ended, met trainee, hits en lives 0), en de kern bewaart het
     * rapport ("died").
     */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "training_lethal")
    public static void lethal_training_lasts_until_death(GameTestHelper helper) {
        ServerPlayer trainee = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(6, 2, 6), "trainee-lethal");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, new BlockPos(2, 3, 2), trainee);
        BlockPos rack = new BlockPos(12, 3, 3);
        ImtTechGameTests.placeServer(helper, rack, core);
        String name = trainee.getGameProfile().getName();
        helper.runAfterDelay(25, () -> {
            ImtTechGameTests.startServer(helper, rack, core);
            core.logic().put(null, diagram("Watch", """
                    when training_started("Bootcamp"):
                        log("start " + trainee)

                    when training_ended("Bootcamp"):
                        if not passed:
                            log("ended " + trainee + " " + hits + " " + lives)
                    """));
            check(Training.start(helper.getLevel(), core, trainee,
                    new Training.Settings("Bootcamp", Training.Mode.LETHAL, 1, 0), null) == null, "De training begon niet");
        });
        helper.runAfterDelay(25 + afterCountdown() + 10, () -> {
            check(logged(core, EventLog.Type.LOGIC, "start " + name), "when training_started liep niet");
            Training.Session session = Training.of(trainee.getUUID());
            check(session != null && session.lives() == 1, "Lethal begon niet met zijn ene, echte leven");
            float health = trainee.getHealth();
            check(Shots.hit(helper.getLevel(), trainee, trainee.damageSources().generic(), 4, "Guard 7"), "Het schot raakte niet");
            check(trainee.getHealth() < health, "Een lethal schot deed geen schade");
            check(Training.of(trainee.getUUID()) == session && session.hits() == 1 && session.lives() == 1,
                    "Na een lethal treffer stopte de training, of kostte hij een leven (Lives stond op 1)");
        });
        helper.runAfterDelay(25 + afterCountdown() + 40, () -> {
            check(Shots.hit(helper.getLevel(), trainee, trainee.damageSources().generic(), 4, "Guard 7"), "Het tweede schot raakte niet");
            Training.Session session = Training.of(trainee.getUUID());
            check(session != null && session.hits() == 2, "Na twee lethal treffers is de training niet meer bezig");
        });
        // (Na de hitCooldown van een seconde, anders telt het laatste schot niet als treffer.)
        helper.runAfterDelay(25 + afterCountdown() + 65, () -> {
            check(Shots.hit(helper.getLevel(), trainee, trainee.damageSources().generic(), 1000, "Guard 8"), "Het laatste schot raakte niet");
            check(!trainee.isAlive(), "1000 schade doodde de trainee niet");
        });
        helper.runAfterDelay(25 + afterCountdown() + 70, () -> {
            check(Training.of(trainee.getUUID()) == null, "Dood, maar de training is niet voorbij");
            check(!core.trainingReports().isEmpty(), "De kern bewaarde geen rapport");
            TrainingReport report = core.trainingReports().getLast();
            check(report.result() == Training.Result.DIED && report.hits() == 3 && report.lives() == 0
                    && report.hitsBy().equals("Guard 7 x2, Guard 8 x1"), "Het rapport klopt niet: " + report.line());
        });
        helper.runAfterDelay(25 + afterCountdown() + 90, () -> {
            check(logged(core, EventLog.Type.LOGIC, "ended " + name + " 3 0"), "when training_ended liep niet (of zonder trainee/hits/lives)");
            helper.succeed();
        });
    }

    /**
     * Het Training Start-blok: een vreemde kan geen training beginnen (en de instellingen niet veranderen), de eigenaar
     * wel (hij is dan de trainee), en een tweede klik stopt hem. Wat hij instelt, bewaart het blok.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "training_start")
    public static void training_start_block_only_for_trusted(GameTestHelper helper) {
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(6, 2, 8), "start-owner");
        ServerPlayer stranger = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(8, 2, 6), "start-stranger");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, new BlockPos(2, 3, 2), owner);
        BlockPos block = new BlockPos(6, 2, 6);
        helper.setBlock(block, com.senne.imttech.registry.ModBlocks.TRAINING_START.get());
        BlockPos abs = helper.absolutePos(block);
        var start = (com.senne.imttech.training.TrainingStartBlockEntity) helper.getBlockEntity(block);
        helper.runAfterDelay(5, () -> {
            Training.Settings waves = new Training.Settings("Waves", Training.Mode.LETHAL, 3, 60);
            com.senne.imttech.training.TrainingBlocks.handleAction(stranger,
                    new com.senne.imttech.network.TrainingActionPayload(abs, waves.save()));
            check(start.settings().equals(Training.Settings.DEFAULT), "Een vreemde veranderde de instellingen");
            com.senne.imttech.training.TrainingBlocks.handleAction(owner,
                    new com.senne.imttech.network.TrainingActionPayload(abs, waves.save()));
            check(start.settings().equals(waves), "De eigenaar kon de instellingen niet bewaren: " + start.settings());

            com.senne.imttech.training.TrainingBlocks.useStart(stranger, abs);
            check(Training.at(helper.getLevel(), core.getBlockPos()) == null, "Een vreemde begon een training");
            com.senne.imttech.training.TrainingBlocks.useStart(owner, abs);
            Training.Session session = Training.at(helper.getLevel(), core.getBlockPos());
            // (Lives staat op 3 en blijft bewaard, maar Lethal telt geen levens: hij heeft alleen zijn echte leven.)
            check(session != null && session.trainee().equals(owner.getUUID()) && session.settings().name().equals("Waves")
                    && session.settings().lives() == 3 && session.lives() == 1, "De eigenaar begon geen training (met zijn instellingen)");
            com.senne.imttech.training.TrainingBlocks.useStart(owner, abs);
            check(Training.at(helper.getLevel(), core.getBlockPos()) == null, "Een tweede klik stopte de training niet");
            check(core.trainingReports().getLast().result() == Training.Result.STOPPED, "Het rapport zegt niet dat hij gestopt is");
            helper.succeed();
        });
    }

    /**
     * De open bug van hoofdstuk 139 ("het inbreekblok start alleen in je eigen basis: je kunt niet buiten starten") en het
     * stuk "remote starten" van hoofdstuk 154. Jouw antwoord: "Vanaf buiten, remote via de laptop".
     *
     * In de app Training op de desktop (die je ook op afstand opent met je laptop) kies je de instellingen en klik je
     * Start: jij bent de trainee, waar je ook staat. Alleen de eigenaar, zijn team en vertrouwde spelers mogen dat, zoals
     * bij het Training Start-blok: wie met een gestolen wachtwoord op afstand inlogt, kan zichzelf geen trainee maken (dan
     * schoot de basis met trainingsschoten op hem). De kern onthoudt de instellingen.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "training_start")
    public static void training_starts_from_the_desktop(GameTestHelper helper) {
        var level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(6, 2, 8), "remote-owner");
        ServerPlayer stranger = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(8, 2, 6), "remote-stranger");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, new BlockPos(2, 3, 2), owner);
        BlockPos abs = core.getBlockPos();
        helper.runAfterDelay(5, () -> {
            check(core.trainingSettings().equals(Training.Settings.DEFAULT), "Een nieuwe kern begint niet met de standaardtraining");
            // De eigenaar, op afstand (zoals met de laptop): andere instellingen en Start.
            check(com.senne.imttech.security.os.SecurityOs.openFor(owner, core, true), "De desktop ging niet open op afstand");
            Training.Settings drill = new Training.Settings("Vault", Training.Mode.TRAINING_SHOTS, 3, 120, Training.Kind.BREAK_IN);
            com.senne.imttech.security.os.SecurityOs.handleAction(owner,
                    new com.senne.imttech.network.OsActionPayload(abs, "training_set", drill.save()));
            check(core.trainingSettings().equals(drill), "De instellingen kwamen niet aan: " + core.trainingSettings());
            ImtTechGameTests.osAction(owner, abs, "training_start");
            Training.Session session = Training.at(level, abs);
            check(session != null && session.trainee().equals(owner.getUUID()) && session.settings().equals(drill),
                    "De eigenaar begon geen inbraakoefening vanaf de desktop");
            // Terwijl hij loopt, veranderen de instellingen niet.
            com.senne.imttech.security.os.SecurityOs.handleAction(owner,
                    new com.senne.imttech.network.OsActionPayload(abs, "training_set", Training.Settings.DEFAULT.save()));
            check(core.trainingSettings().equals(drill), "De instellingen veranderden tijdens een training");
            Training.end(level, session, Training.Result.STOPPED);
            // Een vreemde met een sessie op afstand (hij kent het wachtwoord): niet instellen, niet starten.
            check(com.senne.imttech.security.os.SecurityOs.openFor(stranger, core, true), "De vreemde kreeg geen sessie (de test klopt niet meer)");
            com.senne.imttech.security.os.SecurityOs.handleAction(stranger,
                    new com.senne.imttech.network.OsActionPayload(abs, "training_set", Training.Settings.DEFAULT.save()));
            check(core.trainingSettings().equals(drill), "Een vreemde veranderde de instellingen van de training");
            ImtTechGameTests.osAction(stranger, abs, "training_start");
            check(Training.at(level, abs) == null, "Een vreemde begon een training vanaf de desktop");
            // De kern onthoudt de instellingen, ook na opslaan en laden.
            var loaded = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(abs, level.getBlockState(abs),
                    core.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
            check(loaded instanceof SecurityCoreBlockEntity again && again.trainingSettings().equals(drill),
                    "Na het laden is de kern de instellingen van de training kwijt");
            com.senne.imttech.security.os.SecurityOs.close(owner);
            com.senne.imttech.security.os.SecurityOs.close(stranger);
            helper.succeed();
        });
    }

    /**
     * Het Training Goal-blok: stapt de trainee erop, dan is hij geslaagd. Staat er een doel in de basis, dan is de tijd
     * om wel mislukt (hij moest het doel halen).
     */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "training_goal")
    public static void training_goal_ends_with_success(GameTestHelper helper) {
        ServerPlayer trainee = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(6, 2, 6), "goal-trainee");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, new BlockPos(2, 3, 2), trainee);
        BlockPos goal = new BlockPos(8, 1, 6);
        helper.setBlock(goal, com.senne.imttech.registry.ModBlocks.TRAINING_GOAL.get());
        helper.runAfterDelay(5, () -> check(Training.start(helper.getLevel(), core, trainee,
                new Training.Settings("Run", Training.Mode.TRAINING_SHOTS, 1, 0), null) == null, "De training begon niet"));
        helper.runAfterDelay(5 + afterCountdown(), () -> {
            var state = helper.getBlockState(goal);
            state.getBlock().stepOn(helper.getLevel(), helper.absolutePos(goal), state, trainee);
            check(Training.of(trainee.getUUID()) == null, "Op het doel stappen stopte de training niet");
            TrainingReport report = core.trainingReports().getLast();
            check(report.result() == Training.Result.GOAL && report.result().passed(), "Het rapport klopt niet: " + report.line());
            check(Training.start(helper.getLevel(), core, trainee,
                    new Training.Settings("Run", Training.Mode.TRAINING_SHOTS, 1, 1), null) == null, "De tweede training begon niet");
        });
        helper.runAfterDelay(5 + 2 * afterCountdown() + 30, () -> {
            TrainingReport report = core.trainingReports().getLast();
            check(report.result() == Training.Result.TIME_UP && !report.result().passed(),
                    "Met een doel in de basis is de tijd om niet mislukt: " + report.line());
            helper.succeed();
        });
    }

    /**
     * Squads: twee robots in "Wave 1" gaan samen aan met activate("Wave 1"), en als ze allebei neer liggen hoort je
     * diagram {@code when squad_down("Wave 1"):}, waar {@code active("Wave 1")} dan 0 is.
     */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "training_squad")
    public static void squads_switch_together_and_report_down(GameTestHelper helper) {
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(4, 2, 4), "squad-owner");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, new BlockPos(2, 3, 2), owner);
        BlockPos rack = new BlockPos(14, 3, 3);
        ImtTechGameTests.placeServer(helper, rack, core);
        java.util.List<com.senne.imttech.robot.GuardRobotEntity> wave = new java.util.ArrayList<>();
        for (BlockPos pos : new BlockPos[] {new BlockPos(6, 2, 8), new BlockPos(9, 2, 8)}) {
            com.senne.imttech.robot.GuardRobotEntity robot = helper.spawn(com.senne.imttech.registry.ModEntities.GUARD_ROBOT.get(), pos);
            robot.setOwner(owner);
            robot.setSquad("Wave 1");
            wave.add(robot);
        }
        helper.runAfterDelay(25, () -> {
            ImtTechGameTests.startServer(helper, rack, core);
            core.logic().put(null, diagram("Waves", """
                    when squad_down("Wave 1"):
                        log("wave down " + active("Wave 1"))
                    """));
        });
        helper.runAfterDelay(50, () -> {
            var result = com.senne.imttech.bot.BotLink.switchOn(helper.getLevel(), core, "Wave 1", true);
            check(result == com.senne.imttech.bot.BotLink.Result.DONE, "activate(\"Wave 1\") lukte niet: " + result);
            check(wave.stream().allMatch(com.senne.imttech.robot.GuardRobotEntity::isActive), "Niet de hele squad ging aan");
        });
        helper.runAfterDelay(90, () -> {
            check(com.senne.imttech.bot.BotLink.active(helper.getLevel(), core, "Wave 1") == 2, "active(\"Wave 1\") is niet 2");
            wave.forEach(robot -> robot.knockDown(400));
        });
        helper.succeedWhen(() -> check(logged(core, EventLog.Type.LOGIC, "wave down 0"),
                "when squad_down(\"Wave 1\") liep niet (of active() was niet 0)"));
    }

    /**
     * Het Training End-blok: zijn programma bewaart hij alleen als het klopt. Bij een treffer geeft hij even redstone,
     * en zijn {@code when trainee_hit:} loopt op de server: met 0 levens zet het "Wave 1" uit, en het schrijft wie er geraakt is.
     */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "training_end")
    public static void training_end_block_pulses_and_runs_its_program(GameTestHelper helper) {
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(4, 2, 4), "end-owner");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, new BlockPos(2, 3, 2), owner);
        BlockPos rack = new BlockPos(14, 3, 3);
        ImtTechGameTests.placeServer(helper, rack, core);
        BlockPos block = new BlockPos(6, 2, 6);
        helper.setBlock(block, com.senne.imttech.registry.ModBlocks.TRAINING_END.get());
        BlockPos abs = helper.absolutePos(block);
        var end = (com.senne.imttech.training.TrainingEndBlockEntity) helper.getBlockEntity(block);
        java.util.List<com.senne.imttech.robot.GuardRobotEntity> wave = new java.util.ArrayList<>();
        for (BlockPos pos : new BlockPos[] {new BlockPos(9, 2, 8), new BlockPos(11, 2, 8)}) {
            com.senne.imttech.robot.GuardRobotEntity robot = helper.spawn(com.senne.imttech.registry.ModEntities.GUARD_ROBOT.get(), pos);
            robot.setOwner(owner);
            robot.setSquad("Wave 1");
            wave.add(robot);
        }
        String code = """
                when trainee_hit:
                    if lives == 0:
                        deactivate("Wave 1")
                    log("hit " + trainee + " " + hits)
                """;
        String name = owner.getGameProfile().getName();
        helper.runAfterDelay(25, () -> {
            ImtTechGameTests.startServer(helper, rack, core);
            net.minecraft.nbt.CompoundTag data = new net.minecraft.nbt.CompoundTag();
            data.putString("Code", code);
            com.senne.imttech.training.TrainingBlocks.handleAction(owner, new com.senne.imttech.network.TrainingActionPayload(abs, data));
            check(end.source().equals(code), "Het programma van het End-blok werd niet bewaard");
            data.putString("Code", "when every(5):\n    pass\n");
            com.senne.imttech.training.TrainingBlocks.handleAction(owner, new com.senne.imttech.network.TrainingActionPayload(abs, data));
            check(end.source().equals(code), "Een programma dat niet klopt (every in een End-blok) werd toch bewaard");
        });
        helper.runAfterDelay(45, () -> {
            check(com.senne.imttech.bot.BotLink.switchOn(helper.getLevel(), core, "Wave 1", true)
                    == com.senne.imttech.bot.BotLink.Result.DONE, "Wave 1 ging niet aan");
            check(Training.start(helper.getLevel(), core, owner,
                    new Training.Settings("Bootcamp", Training.Mode.TRAINING_SHOTS, 1, 0), null) == null, "De training begon niet");
        });
        helper.runAfterDelay(45 + afterCountdown(), () -> {
            check(!helper.getBlockState(block).getValue(com.senne.imttech.training.TrainingEndBlock.POWERED), "Het End-blok gaf al redstone");
            Shots.hit(helper.getLevel(), owner, owner.damageSources().generic(), 5, "Test turret");
            check(helper.getBlockState(block).getValue(com.senne.imttech.training.TrainingEndBlock.POWERED),
                    "Bij een treffer gaf het End-blok geen redstone");
        });
        helper.runAfterDelay(45 + afterCountdown() + 20, () -> check(
                !helper.getBlockState(block).getValue(com.senne.imttech.training.TrainingEndBlock.POWERED), "De puls hield niet op"));
        helper.runAfterDelay(45 + afterCountdown() + 22, () -> helper.succeedWhen(() -> {
            check(logged(core, EventLog.Type.LOGIC, "hit " + name + " 1"), "when trainee_hit: liep niet (of zonder trainee/hits)");
            check(wave.stream().noneMatch(com.senne.imttech.robot.GuardRobotEntity::isActive),
                    "Met 0 levens zette het End-blok Wave 1 niet uit");
        }));
    }

    /**
     * Robots in een training: met het filter "trainee" ziet een robot alleen de trainee, en alleen zolang de training
     * bezig is. Gaat er een neer (de Ion Blaster), dan blijft hij liggen tot de training voorbij is; dan staat hij op,
     * gaat hij uit (naar zijn dock), en zegt het rapport dat er een robot neerging.
     */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "training_robots")
    public static void robots_in_a_training(GameTestHelper helper) {
        ServerPlayer trainee = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(8, 2, 7), "robot-trainee");
        ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(10, 2, 6), "robot-bystander");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, new BlockPos(2, 3, 2), trainee);
        BlockPos rack = new BlockPos(12, 3, 2);
        ImtTechGameTests.placeServer(helper, rack, core);
        var board = com.senne.imttech.bot.BotBoard.EMPTY.with(1, "scan").with(2, "face_recognition");
        var watcher = BotSenseGameTests.robot(helper, new BlockPos(6, 2, 12), com.senne.imttech.robot.RobotStyle.COMMANDO, board,
                "who = \"\"\nwhen started:\n    write(pin(2), \"trainee\")\n    while true:\n        who = read(pin(2))\n        wait(0.1)\n");
        var downed = BotSenseGameTests.robot(helper, new BlockPos(12, 2, 12), com.senne.imttech.robot.RobotStyle.COMMANDO,
                com.senne.imttech.bot.BotBoard.EMPTY, "when started:\n    pass\n");
        watcher.setOwner(trainee);
        downed.setOwner(trainee);
        helper.runAfterDelay(2, () -> ImtTechGameTests.startServer(helper, rack, core));
        helper.runAfterDelay(20, () -> {
            check("".equals(watcher.brain().global("who")), "Zonder training zag hij met \"trainee\" toch " + watcher.brain().global("who"));
            check(Training.start(helper.getLevel(), core, trainee,
                    new Training.Settings("Bootcamp", Training.Mode.TRAINING_SHOTS, 3, 0), null) == null, "De training begon niet");
        });
        helper.runAfterDelay(20 + afterCountdown() + 10, () -> {
            check("robot-trainee".equals(watcher.brain().global("who")), "Met \"trainee\" zag hij " + watcher.brain().global("who"));
            downed.knockDown(20);
        });
        helper.runAfterDelay(20 + afterCountdown() + 50, () -> {
            check(downed.isDown(), "Na zijn gewone tijd stond hij op, terwijl de training nog bezig is");
            Training.end(helper.getLevel(), Training.of(trainee.getUUID()), Training.Result.STOPPED);
            check(!downed.isDown() && !downed.isActive(), "Na de training stond hij niet op (of ging hij niet uit)");
            check(core.trainingReports().getLast().downed() == 1, "Het rapport telde de robot die neerging niet");
            helper.succeed();
        });
    }

    /** Een schutter: hij zoekt de trainee, en schiet met zijn laser zodra hij hem ziet en klaar is. */
    private static final String SHOOTER = """
            when started:
                write(pin(2), "trainee")
                while true:
                    if read(pin(1)) and read(pin(3)):
                        write(pin(3), true)
                    wait(0.25)
            """;

    /**
     * Van begin tot eind: een robot met Scan, Face Recognition ("trainee") en Laser schiet op de trainee, ook zonder PvP
     * (in de testwereld staat PvP uit: de trainee koos er zelf voor). Met trainingsschoten doet dat geen schade, maar
     * het kost levens: na twee treffers is de training voorbij, en het rapport zegt wie er schoot.
     */
    @GameTest(template = ARENA, timeoutTicks = 400, batch = "training_shoot")
    public static void robot_shoots_the_trainee_with_training_shots(GameTestHelper helper) {
        ServerPlayer trainee = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(8, 2, 7), "shot-trainee");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, new BlockPos(2, 3, 2), trainee);
        BlockPos rack = new BlockPos(12, 3, 2);
        ImtTechGameTests.placeServer(helper, rack, core);
        var board = com.senne.imttech.bot.BotBoard.EMPTY.with(1, "scan").with(2, "face_recognition").with(3, "laser");
        var robot = BotSenseGameTests.robot(helper, new BlockPos(8, 2, 12), com.senne.imttech.robot.RobotStyle.COMMANDO, board, SHOOTER);
        robot.setOwner(trainee);
        helper.runAfterDelay(2, () -> ImtTechGameTests.startServer(helper, rack, core));
        helper.runAfterDelay(20, () -> check(Training.start(helper.getLevel(), core, trainee,
                new Training.Settings("Bootcamp", Training.Mode.TRAINING_SHOTS, 2, 0), null) == null, "De training begon niet"));
        helper.runAfterDelay(25, () -> helper.succeedWhen(() -> {
            check(Training.of(trainee.getUUID()) == null, "De training is nog niet voorbij");
            TrainingReport report = core.trainingReports().getLast();
            check(report.result() == Training.Result.OUT_OF_LIVES && report.hitsBy().contains(robot.getName().getString()),
                    "Het rapport klopt niet: " + report.line());
            check(trainee.getHealth() == trainee.getMaxHealth(), "Trainingsschoten deden toch schade");
        }));
    }

    /**
     * Een tijdslimiet zonder Goal-blok: wie het volhoudt, is geslaagd. Een tweede training bij dezelfde kern kan niet
     * tegelijk, en de trainee kan niet in twee trainingen tegelijk.
     */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "training_time")
    public static void training_time_limit_passes_without_goal(GameTestHelper helper) {
        ServerPlayer trainee = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(6, 2, 6), "trainee-time");
        ServerPlayer other = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(8, 2, 6), "trainee-other");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, new BlockPos(2, 3, 2), trainee);
        helper.runAfterDelay(5, () -> {
            check(Training.start(helper.getLevel(), core, trainee,
                    new Training.Settings("Endurance", Training.Mode.TRAINING_SHOTS, 2, 2), null) == null, "De training begon niet");
            check(Training.start(helper.getLevel(), core, other, Training.Settings.DEFAULT, null) != null,
                    "Een tweede training bij dezelfde kern begon toch");
        });
        helper.runAfterDelay(5 + afterCountdown() + 50, () -> {
            check(Training.of(trainee.getUUID()) == null, "Na 2 seconden is de training niet voorbij");
            TrainingReport report = core.trainingReports().getLast();
            check(report.result() == Training.Result.SURVIVED && report.result().passed() && report.lives() == 2,
                    "Het rapport klopt niet: " + report.line());
            helper.succeed();
        });
    }

    /**
     * Hoofdstuk 155: spydrone-rapporten en trainingsrapporten blijven op de kern, zonder limiet (MAX_REPORTS 0), ook na het
     * opnieuw laden; de app krijgt ze van de server, de nieuwste eerst.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "training")
    public static void reports_stay_on_the_core_without_a_limit(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, com.senne.imttech.registry.ModBlocks.SECURITY_CORE.get());
        SecurityCoreBlockEntity core = (SecurityCoreBlockEntity) helper.getBlockEntity(pos);
        float old = com.senne.imttech.config.ImtConfig.Training.MAX_REPORTS;
        try {
            check(com.senne.imttech.config.ImtConfig.Training.MAX_REPORTS == 0.0f, "Standaard heeft een kern een limiet op rapporten");
            for (int i = 0; i < 25; i++) {
                core.addTrainingReport(new TrainingReport("Bootcamp", "t" + i, Training.Mode.LETHAL, Training.Result.SURVIVED,
                        100L, 0, 1, "", 0, 0L));
                core.addSpyReport(new com.senne.imttech.spy.SpyReport("Target " + i, 1_000_000L + i, java.util.List.of("line a", "line b")));
            }
            check(core.trainingReports().size() == 25, "De kern gooide trainingsrapporten weg: " + core.trainingReports().size());
            check(core.spyReports().size() == 25, "De kern gooide spyrapporten weg");
            var level = helper.getLevel();
            net.minecraft.nbt.CompoundTag saved = core.saveWithFullMetadata(level.registryAccess());
            var loaded = (SecurityCoreBlockEntity) net.minecraft.world.level.block.entity.BlockEntity.loadStatic(
                    core.getBlockPos(), level.getBlockState(core.getBlockPos()), saved, level.registryAccess());
            check(loaded.spyReports().size() == 25 && loaded.spyReports().getLast().target().equals("Target 24")
                    && loaded.spyReports().getFirst().lines().equals(java.util.List.of("line a", "line b")),
                    "Na het laden klopt een spyrapport niet");
            check(loaded.trainingReports().size() == 25, "Na het laden zijn trainingsrapporten weg");
            net.minecraft.nbt.CompoundTag data = com.senne.imttech.training.Trainings.snapshot(level, core);
            net.minecraft.nbt.ListTag spies = data.getList("spy", net.minecraft.nbt.Tag.TAG_COMPOUND);
            check(spies.size() == 25 && spies.getCompound(0).getString("Target").equals("Target 24"),
                    "De app krijgt de spyrapporten niet, de nieuwste eerst");
            // Met een getal erin gaat de oudste eruit (zoals de oude instelling).
            com.senne.imttech.config.ImtConfig.Training.MAX_REPORTS = 10.0f;
            core.addTrainingReport(new TrainingReport("Bootcamp", "last", Training.Mode.LETHAL, Training.Result.SURVIVED,
                    100L, 0, 1, "", 0, 0L));
            check(core.trainingReports().size() == 10 && core.trainingReports().getLast().trainee().equals("last"),
                    "Met MAX_REPORTS 10 bleven er " + core.trainingReports().size());
        } finally {
            com.senne.imttech.config.ImtConfig.Training.MAX_REPORTS = old;
        }
        helper.succeed();
    }
}
