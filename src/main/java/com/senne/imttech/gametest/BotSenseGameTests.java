package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.bot.BotBoard;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.logic.LogicServer;
import com.senne.imttech.network.OsActionPayload;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModEntities;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.robot.GuardRobotEntity;
import com.senne.imttech.robot.IonBlasterItem;
import com.senne.imttech.robot.RobotParts;
import com.senne.imttech.robot.RobotState;
import com.senne.imttech.robot.RobotStyle;
import com.senne.imttech.robot.Robots;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.os.SecurityOs;
import com.senne.imttech.shield.DomeGeneratorBlockEntity;
import com.senne.imttech.station.ChargerBlockEntity;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor de zintuigen en wapens van een robot (hoofdstuk 24): wat de modules op zijn pinnen zeggen
 * ({@code read}) en doen ({@code write}).
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class BotSenseGameTests {
    private BotSenseGameTests() {}

    private static final String ARENA = "empty";

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    /** Een robot met zijn verstand aan, die naar het noorden kijkt, met dit hoofd, deze modules en dit programma. */
    static GuardRobotEntity robot(GameTestHelper helper, BlockPos pos, RobotStyle head, BotBoard board, String code) {
        GuardRobotEntity robot = helper.spawn(ModEntities.GUARD_ROBOT.get(), pos);
        robot.setParts(RobotParts.DEFAULT.with(com.senne.imttech.robot.RobotSlot.HEAD, head));
        robot.setHealth(robot.getMaxHealth());
        robot.setBoard(board);
        robot.brain().body().setFacing(Direction.NORTH);
        robot.setProgram(BotProgramGameTests.program(code));
        robot.setActive(true);
        return robot;
    }

    /**
     * Kijkt elke paar ticks wat zijn Scan (pin 1) en Distance (pin 2) zeggen. Zijn Face Recognition (pin 3) telt alleen de
     * testspeler (zijn naam als filter).
     */
    private static final String LOOK = """
            seen = false
            far = 0
            when started:
                write(pin(3), "scan-front")
                while true:
                    seen = read(pin(1))
                    far = read(pin(2))
                    wait(0.1)
            """;

    /**
     * Scan en Distance: een speler 5 blokken voor hem ziet hij (afstand 5); een muur ertussen en hij ziet hem niet meer
     * (afstand 3, de muur). Hoofdstuk 137 (jouw wens: "in elke richting: voor, links, rechts, onder en boven, niet achter"):
     * elk hoofd ziet de hele voorste helft. 80 graden opzij ziet hij je, 100 graden (net achter opzij) niet, recht achter
     * hem ook niet (ook een Trainer-hoofd niet meer, dat keek eerst rondom), en hoog boven hem (een blok naar voren) wel.
     * Een lege pin zegt false.
     */
    @GameTest(template = ARENA, timeoutTicks = 120)
    public static void robot_scan_sees_players_in_sight(GameTestHelper helper) {
        BotBoard board = BotBoard.EMPTY.with(1, "scan").with(2, "distance").with(3, "face_recognition");
        GuardRobotEntity commando = robot(helper, new BlockPos(6, 2, 12), RobotStyle.COMMANDO, board, LOOK);
        GuardRobotEntity trainer = robot(helper, new BlockPos(14, 2, 12), RobotStyle.TRAINER, board, LOOK);
        ServerPlayer front = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(6, 2, 7), "scan-front");
        helper.runAfterDelay(10, () -> {
            check(seen(commando), "De scan zag de speler voor hem niet");
            check(Double.valueOf(5).equals(commando.brain().global("far")), "De afstand tot de speler was niet 5 maar "
                    + commando.brain().global("far"));
            check(Boolean.FALSE.equals(commando.brain().pins().read(5)), "Een lege pin zei geen false");
            check(seen(trainer), "Het Trainer-hoofd zag de speler schuin voor hem niet");
            // Een muur ertussen (twee hoog), 3 blokken voor hem.
            helper.setBlock(new BlockPos(6, 2, 9), Blocks.STONE);
            helper.setBlock(new BlockPos(6, 3, 9), Blocks.STONE);
        });
        helper.runAfterDelay(20, () -> {
            check(!seen(commando), "De scan zag door de muur");
            check(Double.valueOf(3).equals(commando.brain().global("far")), "De afstand tot de muur was niet 3 maar "
                    + commando.brain().global("far"));
            // Tussen de robots in, 0,7 blok voor hen: voor allebei 80 graden opzij (precies 90 is op het randje).
            moveTo(helper, front, 10.5, 2, 11.8);
        });
        helper.runAfterDelay(30, () -> {
            check(seen(commando) && seen(trainer), "80 graden opzij zag hij de speler niet (Commando " + seen(commando)
                    + ", Trainer " + seen(trainer) + ")");
            // 0,7 blok achter hen: 100 graden opzij, net achter hem.
            moveTo(helper, front, 10.5, 2, 13.2);
        });
        helper.runAfterDelay(40, () -> {
            check(!seen(commando) && !seen(trainer), "100 graden opzij (net achter hem) zag hij de speler toch (Commando "
                    + seen(commando) + ", Trainer " + seen(trainer) + ")");
            // Achter de robots.
            moveTo(helper, front, 10.5, 2, 16.5);
        });
        helper.runAfterDelay(50, () -> {
            check(!seen(commando), "Een Commando-hoofd zag iemand achter hem");
            check(!seen(trainer), "Een Trainer-hoofd zag iemand achter hem (sinds hoofdstuk 137 kijkt geen hoofd meer rondom)");
            // Hoog boven de Commando, een blok naar voren.
            moveTo(helper, front, 6.5, 8, 11.5);
        });
        helper.runAfterDelay(60, () -> {
            check(seen(commando), "Recht boven hem (een blok naar voren) zag de Commando de speler niet");
            moveTo(helper, front, 14.5, 8, 11.5);
        });
        helper.runAfterDelay(70, () -> {
            check(seen(trainer), "Recht boven hem (een blok naar voren) zag het Trainer-hoofd de speler niet");
            helper.succeed();
        });
    }

    /** Zag zijn Scan de testspeler de laatste keer dat zijn programma keek (de naam seen in LOOK)? */
    private static boolean seen(GuardRobotEntity robot) {
        return Boolean.TRUE.equals(robot.brain().global("seen"));
    }

    /** Zet deze speler op deze plek in de test, ook tussen blokken in. */
    private static void moveTo(GameTestHelper helper, ServerPlayer player, double x, double y, double z) {
        Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
        player.teleportTo(at.x, at.y, at.z);
    }

    /** Kijkt met een filter op zijn Face Recognition (pin 2): ziet zijn Scan (pin 1) iemand, en wie? */
    private static String faceProgram(String filter) {
        return "seen = false\nwho = \"\"\nwhen started:\n    write(pin(2), \"" + filter + "\")\n    while true:\n"
                + "        seen = read(pin(1))\n        who = read(pin(2))\n        wait(0.1)\n";
    }

    /**
     * Face Recognition: met "strangers" ziet hij de vreemde en niet de eigenaar, met "trusted" juist de eigenaar,
     * met een naam alleen die speler. Wie een vriend is, vraagt hij aan de server: zonder werkende server ziet hij met
     * "strangers" niemand meer, maar een naam herkent hij nog wel.
     */
    @GameTest(template = ARENA, timeoutTicks = 160, batch = "robot_face")
    public static void robot_face_recognition_filters(GameTestHelper helper) {
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(8, 2, 7), "face-owner");
        ServerPlayer stranger = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(10, 2, 6), "face-stranger");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, new BlockPos(2, 3, 2), owner);
        BlockPos rack = new BlockPos(12, 3, 2);
        ImtTechGameTests.placeServer(helper, rack, core);
        BotBoard board = BotBoard.EMPTY.with(1, "scan").with(2, "face_recognition");
        GuardRobotEntity strangers = robot(helper, new BlockPos(6, 2, 12), RobotStyle.COMMANDO, board, faceProgram("strangers"));
        GuardRobotEntity trusted = robot(helper, new BlockPos(9, 2, 12), RobotStyle.COMMANDO, board, faceProgram("trusted"));
        GuardRobotEntity named = robot(helper, new BlockPos(12, 2, 12), RobotStyle.COMMANDO, board, faceProgram("Face-Stranger"));
        for (GuardRobotEntity robot : java.util.List.of(strangers, trusted, named)) {
            robot.setOwner(owner);
        }
        helper.runAfterDelay(2, () -> ImtTechGameTests.startServer(helper, rack, core));
        helper.runAfterDelay(20, () -> {
            check("face-stranger".equals(strangers.brain().global("who")) && Boolean.TRUE.equals(strangers.brain().global("seen")),
                    "Met \"strangers\" zag hij " + strangers.brain().global("who"));
            check("face-owner".equals(trusted.brain().global("who")), "Met \"trusted\" zag hij " + trusted.brain().global("who"));
            check("face-stranger".equals(named.brain().global("who")), "Met een naam zag hij " + named.brain().global("who"));
            check(strangers.brain().pins().filter().equals("strangers"), "Het filter is " + strangers.brain().pins().filter());
            // Geen werkende server meer: geen verbinding.
            helper.setBlock(rack, Blocks.AIR);
            LogicServer.forgetAll();
        });
        helper.runAfterDelay(35, () -> {
            check(Boolean.FALSE.equals(strangers.brain().global("seen")) && "".equals(strangers.brain().global("who")),
                    "Zonder verbinding zag hij met \"strangers\" toch " + strangers.brain().global("who"));
            check("face-stranger".equals(named.brain().global("who")), "Zonder verbinding herkende hij de naam niet meer");
            helper.succeed();
        });
    }

    // ================================================================ Stap 3: laser en geweer

    /** Zet de laser (pin 3) aan: hij schiet zodra hij klaar is, tot je hem uitzet (19 oktober). */
    private static final String LASER = """
            when started:
                write(pin(3), true)
            """;

    /** Hetzelfde met het geweer (pin 4). */
    private static final String GUN = """
            when started:
                write(pin(4), true)
            """;

    /**
     * De laser aan (pin 3), en hij leest zijn Scan (pin 1): dan schiet hij op wie zijn Scan ziet. Zonder die read ziet hij
     * sinds hoofdstuk 137 niemand en schiet hij recht vooruit.
     */
    private static final String SCAN_LASER = """
            scanPin = pin(1)
            seen = false
            when started:
                write(pin(3), true)
                while true:
                    seen = read(scanPin)
                    wait(0.1)
            """;

    /** Hoeveel laserschoten deze robot sinds {@code before} gelost heeft (de batterij zakt ook een beetje vanzelf). */
    private static int laserShots(GuardRobotEntity robot, double before) {
        return (int) Math.floor((before - robot.battery()) / ImtConfig.Robots.LASER_ENERGY);
    }

    /**
     * De laser schiet recht vooruit (hij heeft geen Scan) en raakt de koe: dat kost batterij, en vlak na een schot is hij
     * niet klaar. Het geweer schiet niet zonder kogels; de eigenaar laadt er drie (rechtsklik met Robot Ammo), een vreemde
     * mag dat niet, en omdat het geweer aan staat, schiet hij ze dan alle drie op.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "robot_weapons")
    public static void robot_laser_and_gun_shoot(GameTestHelper helper) {
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(20, 2, 20), "gun-owner");
        ServerPlayer stranger = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(21, 2, 21), "gun-stranger");
        owner.getAbilities().instabuild = false; // testspelers houden anders creative-handen: dan raakt de stapel niet op
        stranger.getAbilities().instabuild = false;
        Cow laserCow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 2, 9));
        Cow gunCow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(12, 2, 9));
        GuardRobotEntity laser = robot(helper, new BlockPos(4, 2, 14), RobotStyle.BATTLE, BotBoard.EMPTY.with(3, "laser"), LASER);
        GuardRobotEntity gun = robot(helper, new BlockPos(12, 2, 14), RobotStyle.BATTLE, BotBoard.EMPTY.with(4, "gun"), GUN);
        gun.setOwner(owner);
        double full = laser.maxBattery();
        helper.runAfterDelay(20, () -> {
            check(laserShots(laser, full) >= 1, "De laser schoot niet: batterij " + laser.battery());
            check(Boolean.FALSE.equals(laser.brain().pins().read(3)), "Vlak na een schot was de laser al weer klaar");
            check(laserCow.getHealth() < laserCow.getMaxHealth(), "De laser raakte de koe niet");
            check(gunCow.getHealth() == gunCow.getMaxHealth(), "Het geweer schoot zonder kogels");
            // Laden: de eigenaar wel, een vreemde niet.
            stranger.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.ROBOT_AMMO.get(), 5));
            stranger.interactOn(gun, InteractionHand.MAIN_HAND);
            check(gun.ammo() == 0 && stranger.getMainHandItem().getCount() == 5, "Een vreemde kon kogels laden");
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.ROBOT_AMMO.get(), 3));
            owner.interactOn(gun, InteractionHand.MAIN_HAND);
            check(gun.ammo() == 3 && owner.getMainHandItem().isEmpty(), "Laden lukte niet: " + gun.ammo() + " kogels");
        });
        helper.runAfterDelay(140, () -> {
            check(gun.ammo() == 0, "Het geweer schoot niet drie keer: nog " + gun.ammo() + " kogels over");
            check(!gunCow.isAlive() || gunCow.getHealth() < gunCow.getMaxHealth(), "Het geweer raakte de koe niet");
            helper.succeed();
        });
    }

    /**
     * Een wapen blijft aan tot je het uitzet (19 oktober: "write(pin, true/false): je togglet die pin aan/uit"): de laser
     * schiet steeds opnieuw zolang hij aan staat, en na {@code write(pin, false)} niet meer. Opnieuw opstarten zet hem uit.
     */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "robot_weapons")
    public static void robot_weapon_stays_on_until_switched_off(GameTestHelper helper) {
        GuardRobotEntity laser = robot(helper, new BlockPos(4, 2, 14), RobotStyle.BATTLE, BotBoard.EMPTY.with(3, "laser"),
                "when started:\n    write(pin(3), true)\n\nwhen ordered(\"cease\"):\n    write(pin(3), false)\n");
        double full = laser.maxBattery();
        helper.runAfterDelay(2, () -> check(laser.brain().pins().isOn(3), "De laser ging niet aan"));
        // Battle-armen schieten om de 36 ticks: op tick 80 zijn dat er minstens twee.
        helper.runAfterDelay(80, () -> {
            check(laserShots(laser, full) >= 2, "De laser schoot maar " + laserShots(laser, full) + " keer: hij bleef niet aan");
            laser.brain().order("cease", null);
        });
        double[] after = new double[1];
        helper.runAfterDelay(84, () -> {
            check(!laser.brain().pins().isOn(3), "write(pin, false) zette de laser niet uit");
            after[0] = laser.battery();
        });
        helper.runAfterDelay(84 + 80, () -> {
            check(laserShots(laser, after[0]) == 0, "De laser schoot door terwijl hij uit stond");
            laser.setActive(false);
        });
        helper.runAfterDelay(84 + 85, () -> {
            check(!laser.brain().pins().isOn(3), "Uitgezet bleef de laser aan");
            helper.succeed();
        });
    }

    /**
     * Elke sensor kun je uitzetten: de Scan ziet dan niemand, de Distance zegt 99, de Face Recognition herkent niemand
     * (en zijn filter telt niet), goto lukt niet zonder Pathfinding, de camera geeft geen beeld, en de Solar Panel laadt
     * niet. Weer aan werkt alles zoals eerst, en ze beginnen allemaal aan.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "robot_modules")
    public static void robot_modules_switch_on_and_off(GameTestHelper helper) {
        helper.getLevel().setDayTime(6000);
        BotBoard board = BotBoard.EMPTY.with(1, "scan").with(2, "distance").with(3, "face_recognition").with(4, "pathfinding")
                .with(5, "solar_panel").with(6, "camera");
        GuardRobotEntity robot = robot(helper, new BlockPos(6, 2, 12), RobotStyle.COMMANDO, board, """
                seen = false
                far = 0
                who = "?"
                sun = 0
                blocked = false
                when started:
                    while true:
                        seen = read(pin(1))
                        far = read(pin(2))
                        who = read(pin(3))
                        sun = read(pin(5))
                        wait(0.1)

                when ordered("off"):
                    write(pin(1), false)
                    write(pin(2), false)
                    write(pin(3), false)
                    write(pin(4), false)
                    write(pin(5), false)
                    write(pin(6), false)
                    goto(robot.x, robot.y, robot.z - 1)
                    blocked = robot.blocked

                when ordered("on"):
                    write(pin(1), true)
                    write(pin(2), true)
                    write(pin(3), true)
                    write(pin(4), true)
                    write(pin(5), true)
                    write(pin(6), true)
                """);
        ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(6, 2, 7), "module-target");
        var pins = robot.brain().pins();
        helper.runAfterDelay(10, () -> {
            for (int pin = 1; pin <= 6; pin++) {
                check(pins.isOn(pin), "De module op pin " + pin + " begon niet aan");
            }
            check(!pins.isOn(7), "Een lege pin staat aan");
            check(Boolean.TRUE.equals(robot.brain().global("seen")) && Double.valueOf(5).equals(robot.brain().global("far"))
                    && "module-target".equals(robot.brain().global("who")), "Aan zagen de sensoren niet wat ze moesten zien");
            check((Double) robot.brain().global("sun") >= 90, "Aan ving de Solar Panel geen zon: " + robot.brain().global("sun"));
            check(pins.cameraOn(), "De camera stond niet aan");
            robot.setBattery(robot.maxBattery() / 2);
            robot.brain().order("off", null);
        });
        double[] battery = new double[1];
        helper.runAfterDelay(15, () -> {
            check(Boolean.TRUE.equals(robot.brain().global("blocked")), "goto lukte terwijl de Pathfinding uit stond");
            check(Boolean.FALSE.equals(pins.read(1)), "De Scan zag iemand terwijl hij uit stond");
            check(Double.valueOf(99).equals(pins.read(2)), "De Distance gaf niet 99 terwijl hij uit stond: " + pins.read(2));
            check("".equals(pins.read(3)), "De Face Recognition herkende iemand terwijl hij uit stond");
            check(Double.valueOf(0).equals(pins.read(5)), "De Solar Panel ving zon terwijl hij uit stond");
            check(!pins.cameraOn(), "De camera bleef aan");
            battery[0] = robot.battery();
        });
        helper.runAfterDelay(60, () -> {
            check(robot.battery() <= battery[0], "De Solar Panel laadde terwijl hij uit stond: " + battery[0] + " > " + robot.battery());
            robot.brain().order("on", null);
        });
        helper.runAfterDelay(66, () -> {
            for (int pin = 1; pin <= 6; pin++) {
                check(pins.isOn(pin), "De module op pin " + pin + " ging niet weer aan");
            }
            check(Boolean.TRUE.equals(pins.read(1)) && Double.valueOf(5).equals(pins.read(2)) && "module-target".equals(pins.read(3)),
                    "Weer aan zagen de sensoren niets");
            check(pins.cameraOn(), "De camera ging niet weer aan");
            helper.succeed();
        });
    }

    /**
     * Hoofdstuk 137 (jouw antwoord: "de code moet de Scan echt lezen, ergens staat read(scanPin)"): een Scan telt als de
     * code ergens read(...) doet op de pin waar hij op zit: read(scanPin) met scanPin = pin(1) (of 1) bovenaan,
     * read(pin(1)), read(1), ook in een def die nooit gebruikt wordt of in een naam bovenaan. Alleen scanPin = pin(1),
     * alleen write(scanPin, false), een andere pin lezen, een Scan op een andere pin of geen Scan: dan niet. Dat ziet hij
     * meteen aan de code. Een pin die pas tijdens het draaien uitgerekend wordt (read(p)), telt vanaf de eerste keer dat zo'n
     * read echt gebeurt.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "robot_modules")
    public static void robot_scan_counts_only_when_its_code_reads_it(GameTestHelper helper) {
        GuardRobotEntity robot = robot(helper, new BlockPos(6, 2, 12), RobotStyle.COMMANDO, BotBoard.EMPTY.with(1, "scan"),
                "when started:\n    pass\n");
        expectScan(robot, true, "scanPin = pin(1)\nseen = false\nwhen started:\n    if read(scanPin):\n        seen = true\n");
        expectScan(robot, true, "seen = false\nwhen started:\n    seen = read(pin(1))\n");
        expectScan(robot, true, "when started:\n    if read(1):\n        pass\n");
        expectScan(robot, true, "scanPin = 1\nwhen started:\n    if read(scanPin):\n        pass\n");
        expectScan(robot, true, "scanPin = pin(1)\nseen = false\ndef look():\n    seen = read(scanPin)\nwhen started:\n    pass\n");
        expectScan(robot, true, "scanPin = pin(1)\nseen = read(scanPin)\nwhen started:\n    pass\n");
        expectScan(robot, false, "scanPin = pin(1)\nwhen started:\n    pass\n");
        expectScan(robot, false, "scanPin = pin(1)\nwhen started:\n    write(scanPin, false)\n");
        expectScan(robot, false, "facePin = pin(2)\nwho = \"\"\nwhen started:\n    who = read(facePin)\n");
        GuardRobotEntity scanOnThree = robot(helper, new BlockPos(10, 2, 12), RobotStyle.COMMANDO, BotBoard.EMPTY.with(3, "scan"),
                "when started:\n    pass\n");
        expectScan(scanOnThree, false, "seen = false\nwhen started:\n    seen = read(pin(1))\n");
        GuardRobotEntity noScan = robot(helper, new BlockPos(14, 2, 12), RobotStyle.COMMANDO, BotBoard.EMPTY.with(1, "distance"),
                "when started:\n    pass\n");
        expectScan(noScan, false, "seen = false\nwhen started:\n    seen = read(pin(1))\n");
        // Een uitgerekende pin: aan de code is niet te zien welke pin p is, dus pas als read(p) echt gebeurde (p = 1).
        expectScan(robot, false, "p = 0\nseen = false\nwhen started:\n    p = p + 1\n    seen = read(p)\n");
        helper.runAfterDelay(5, () -> {
            check(Double.valueOf(1).equals(robot.brain().global("p")), "Het programma met de uitgerekende pin liep niet: p = "
                    + robot.brain().global("p"));
            check(robot.brain().pins().scanWorks(), "Nadat read(p) met p = 1 echt gebeurde, telde zijn Scan nog niet");
            helper.succeed();
        });
    }

    /** Zet dit programma op deze robot en kijk meteen (nog voor het draait) of zijn Scan telt. */
    private static void expectScan(GuardRobotEntity robot, boolean works, String code) {
        robot.setProgram(BotProgramGameTests.program(code));
        check(robot.brain().pins().scanWorks() == works, (works ? "Deze code leest zijn Scan, maar die telde niet:\n"
                : "Deze code leest zijn Scan niet, maar die telde toch:\n") + code);
    }

    /**
     * Op wie hij schiet: met een Scan die aan staat (en die zijn programma leest, hoofdstuk 137) wacht hij tot die iemand
     * ziet (de koe voor hem raakt hij niet), en dan schiet hij op die speler. Zet zijn programma de Scan uit, dan schiet hij
     * recht vooruit en raakt hij de koe. Zijn Face Recognition telt alleen "scan-target".
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "robot_weapons")
    public static void robot_with_a_scan_waits_for_someone_to_shoot(GameTestHelper helper) {
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 2, 9));
        GuardRobotEntity robot = robot(helper, new BlockPos(4, 2, 14), RobotStyle.COMMANDO,
                BotBoard.EMPTY.with(1, "scan").with(2, "face_recognition").with(3, "laser"), """
                scanPin = pin(1)
                seen = false
                when started:
                    write(pin(2), "scan-target")
                    write(pin(3), true)
                    while true:
                        seen = read(scanPin)
                        wait(0.1)

                when ordered("blind"):
                    write(scanPin, false)
                """);
        double full = robot.maxBattery();
        helper.runAfterDelay(50, () -> {
            check(laserShots(robot, full) == 0, "Hij schoot terwijl zijn Scan niemand zag");
            check(cow.getHealth() == cow.getMaxHealth(), "Hij raakte de koe terwijl hij op zijn Scan wachtte");
            check(Boolean.FALSE.equals(robot.brain().global("seen")), "Zijn Scan zag al iemand");
            ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(1, 2, 9), "scan-target");
        });
        helper.runAfterDelay(50 + 30, () -> {
            check(Boolean.TRUE.equals(robot.brain().global("seen")), "Zijn Scan zag de speler niet");
            check(laserShots(robot, full) >= 1, "Hij schoot niet op de speler die hij zag");
            check(cow.getHealth() == cow.getMaxHealth(), "Hij schoot op de koe in plaats van op de speler");
            robot.brain().order("blind", null);
        });
        helper.runAfterDelay(50 + 30 + 40, () -> {
            check(!robot.brain().pins().scanWorks(), "Uitgezet werkte zijn Scan nog");
            check(cow.getHealth() < cow.getMaxHealth(), "Met zijn Scan uit schoot hij niet recht vooruit");
            helper.succeed();
        });
    }

    /**
     * Hoofdstuk 137: een Scan kijkt verder (een Commando-hoofd 30 blokken) dan een schot gaat (24). Ziet hij iemand die zijn
     * laser niet haalt, dan wacht hij: hij schiet niet recht vooruit (de koe voor hem blijft heel). Komt die speler binnen
     * 24 blokken, dan schiet hij op hem. Zijn Face Recognition telt alleen "far-target".
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "robot_weapons")
    public static void robot_waits_for_someone_out_of_reach(GameTestHelper helper) {
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(21, 2, 16));
        GuardRobotEntity robot = robot(helper, new BlockPos(21, 2, 21), RobotStyle.COMMANDO,
                BotBoard.EMPTY.with(1, "scan").with(2, "face_recognition").with(3, "laser"), """
                scanPin = pin(1)
                seen = false
                when started:
                    write(pin(2), "far-target")
                    write(pin(3), true)
                    while true:
                        seen = read(scanPin)
                        wait(0.1)
                """);
        // Schuin over de arena: ruim 28 blokken ver, 45 graden opzij.
        ServerPlayer target = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(1, 2, 1), "far-target");
        double full = robot.maxBattery();
        helper.runAfterDelay(5, () -> {
            Vec3 to = target.getBoundingBox().getCenter().subtract(robot.getEyePosition());
            Vec3 look = Vec3.directionFromRotation(0, robot.getYHeadRot());
            double flat = Math.toDegrees(Math.acos((look.x * to.x + look.z * to.z)
                    / (Math.sqrt(look.x * look.x + look.z * look.z) * Math.sqrt(to.x * to.x + to.z * to.z))));
            check(to.length() > 24.5 && to.length() < 29.5, "De speler staat niet tussen 24,5 en 29,5 blokken ver maar " + to.length());
            check(flat < 90, "De speler staat niet voor de robot maar " + flat + " graden opzij");
            check(robot.scanRange() > to.length(), "Een Commando-hoofd kijkt maar " + robot.scanRange() + " blokken ver");
        });
        helper.runAfterDelay(50, () -> {
            check(Boolean.TRUE.equals(robot.brain().global("seen")), "Zijn Scan zag de speler niet (" + robot.scanRange() + " blokken ver)");
            check(laserShots(robot, full) == 0, "Hij schoot " + laserShots(robot, full) + " keer terwijl de speler te ver weg stond");
            check(cow.getHealth() == cow.getMaxHealth(), "Hij schoot recht vooruit op de koe terwijl hij iemand te ver weg zag");
            moveTo(helper, target, 11.5, 2, 9.5); // 15 blokken ver
        });
        helper.runAfterDelay(50 + 40, () -> {
            check(laserShots(robot, full) >= 1, "Binnen 24 blokken schoot hij niet op de speler");
            check(cow.getHealth() == cow.getMaxHealth(), "Hij schoot op de koe in plaats van op de speler");
            helper.succeed();
        });
    }

    /**
     * {@code aim(x, y, z)} (19 oktober: "richten op wat ik kies"): de robot kijkt naar het noorden maar schiet op de plek
     * die zijn programma kiest (hier uit een opdracht, naar het oosten), en raakt de koe daar. Hij blijft "vooruit" naar
     * het noorden houden. Een muur op de lijn houdt het schot tegen. {@code aim()} zet het richten op een plek weer uit
     * (dan schiet hij weer op wie zijn Scan ziet, als zijn programma die leest).
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "robot_weapons")
    public static void robot_aims_at_a_place(GameTestHelper helper) {
        Cow target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(14, 2, 14));
        Cow behindWall = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 2, 4));
        // De muur op de lijn van de robot naar die koe (de lijn loopt schuin: op z = 9 is hij bij x = 5).
        for (int x = 4; x <= 6; x++) {
            helper.setBlock(new BlockPos(x, 2, 9), Blocks.STONE);
            helper.setBlock(new BlockPos(x, 3, 9), Blocks.STONE);
        }
        Cow ignored = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(6, 2, 12));
        GuardRobotEntity robot = robot(helper, new BlockPos(6, 2, 14), RobotStyle.COMMANDO,
                BotBoard.EMPTY.with(1, "scan").with(3, "laser"), """
                when ordered("fire"):
                    aim(order.x, order.y, order.z)
                    write(pin(3), true)

                when ordered("cease"):
                    write(pin(3), false)
                    aim()
                """);
        var pins = robot.brain().pins();
        BlockPos east = helper.absolutePos(new BlockPos(14, 3, 14));
        helper.runAfterDelay(4, () -> robot.brain().order("fire", east));
        helper.runAfterDelay(30, () -> {
            check(east.getCenter().equals(pins.aimPlace()), "Hij richtte niet op de plek uit de opdracht: " + pins.aimPlace());
            check(target.getHealth() < target.getMaxHealth(), "Hij raakte de koe op de plek waar hij op richtte niet");
            check(ignored.getHealth() == ignored.getMaxHealth(), "Hij schoot op iets anders dan waar hij op richtte");
            check(robot.brain().body().facing() == Direction.NORTH, "Richten veranderde waar vooruit is: " + robot.brain().body().facing());
            check(Math.abs(net.minecraft.util.Mth.wrapDegrees(robot.getYHeadRot() + 90)) < 2,
                    "Zijn hoofd keek niet naar het oosten maar naar " + robot.getYHeadRot());
            // Nu op de plek achter de muur.
            robot.brain().order("fire", helper.absolutePos(new BlockPos(4, 3, 4)));
        });
        helper.runAfterDelay(30 + 80, () -> {
            check(behindWall.getHealth() == behindWall.getMaxHealth(), "Het schot ging door de muur");
            robot.brain().order("cease", null);
        });
        helper.runAfterDelay(30 + 85, () -> {
            check(pins.aimPlace() == null, "aim() zette het richten op een plek niet uit");
            check(!pins.isOn(3), "Hij bleef schieten");
            check(Math.abs(net.minecraft.util.Mth.wrapDegrees(robot.getYHeadRot() - Direction.NORTH.toYRot())) < 2,
                    "Na aim() keek hij niet weer vooruit maar naar " + robot.getYHeadRot());
            helper.succeed();
        });
    }

    /**
     * Wat een schot tegenhoudt: een muur en een schildkoepel (de koe erachter blijft heel). En zonder PvP (zoals in de testwereld) schiet hij wel op een speler die hij ziet, maar raakt hij
     * hem niet. (Hij leest zijn Scan, hoofdstuk 137: zo schiet hij op de speler die hij ziet, niet zomaar recht vooruit.)
     */
    @GameTest(template = ARENA, timeoutTicks = 120, batch = "robot_weapons")
    public static void robot_shots_stop_at_walls_domes_and_pvp(GameTestHelper helper) {
        ServerPlayer target = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(4, 2, 9), "pvp-target");
        GuardRobotEntity sees = robot(helper, new BlockPos(4, 2, 14), RobotStyle.COMMANDO,
                BotBoard.EMPTY.with(1, "scan").with(3, "laser"), SCAN_LASER);
        // Een muur tussen de robot en de koe.
        helper.setBlock(new BlockPos(20, 2, 12), Blocks.STONE);
        helper.setBlock(new BlockPos(20, 3, 12), Blocks.STONE);
        Cow walled = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(20, 2, 9));
        robot(helper, new BlockPos(20, 2, 14), RobotStyle.BATTLE, BotBoard.EMPTY.with(3, "laser"), LASER);
        // Een koepel (8 blokken) rond de koe in het midden; de robot staat erbuiten.
        BlockPos domePos = new BlockPos(12, 3, 12);
        helper.setBlock(domePos, ModBlocks.DOME_GENERATOR.get());
        helper.setBlock(domePos.east(), ModBlocks.HEAT_GENERATOR.get());
        ((ChargerBlockEntity) helper.getBlockEntity(domePos.east())).fill(200_000);
        DomeGeneratorBlockEntity dome = (DomeGeneratorBlockEntity) helper.getBlockEntity(domePos);
        dome.setRadius(0);
        Cow shielded = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(12, 2, 14));
        GuardRobotEntity[] outside = new GuardRobotEntity[1];
        helper.runAfterDelay(25, () -> {
            check(dome.isUp(), "De koepel ging niet op: " + dome.status());
            outside[0] = robot(helper, new BlockPos(12, 2, 22), RobotStyle.BATTLE, BotBoard.EMPTY.with(3, "laser"), LASER);
        });
        helper.runAfterDelay(50, () -> {
            check(Boolean.TRUE.equals(sees.brain().global("seen")), "De robot zag de speler voor hem niet");
            check(laserShots(sees, sees.maxBattery()) >= 1, "De robot schoot niet op de speler die hij zag");
            check(target.getHealth() == target.getMaxHealth(), "Zonder PvP raakte hij toch een speler");
            check(walled.getHealth() == walled.getMaxHealth(), "Het schot ging door de muur");
            check(laserShots(outside[0], outside[0].maxBattery()) >= 1, "De robot buiten de koepel schoot niet");
            check(shielded.getHealth() == shielded.getMaxHealth(), "Het schot ging door de koepel");
            check(dome.isUp(), "De koepel ging neer");
            helper.succeed();
        });
    }

    // ================================================================ Stap 4: het zonnepaneel

    /**
     * De Solar Panel-module laadt in de zon, ook als hij uit staat: om 12 uur 's middags (dat blijft dag, dus andere
     * tests merken het niet) zegt hij bijna 100 zon. Onder een dak, of zonder de module, laadt hij niet.
     */
    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void robot_solar_panel_charges_in_the_sun(GameTestHelper helper) {
        helper.getLevel().setDayTime(6000);
        BotBoard solar = BotBoard.EMPTY.with(5, "solar_panel");
        GuardRobotEntity sunny = still(helper, new BlockPos(6, 2, 6), solar);
        GuardRobotEntity covered = still(helper, new BlockPos(14, 2, 6), solar);
        helper.setBlock(new BlockPos(14, 5, 6), Blocks.STONE); // een dak boven zijn hoofd
        GuardRobotEntity plain = still(helper, new BlockPos(10, 2, 6), BotBoard.EMPTY);
        double half = sunny.maxBattery() / 2;
        for (GuardRobotEntity robot : java.util.List.of(sunny, covered, plain)) {
            robot.setBattery(half);
        }
        helper.runAfterDelay(45, () -> {
            check((Double) sunny.brain().pins().read(5) >= 90, "Om 12 uur ving hij maar " + sunny.brain().pins().read(5) + " zon");
            check(sunny.battery() >= half + 20 * ImtConfig.Robots.SOLAR_CHARGE * 0.9, "In de zon laadde hij niet: " + sunny.battery());
            check(Double.valueOf(0).equals(covered.brain().pins().read(5)) && covered.battery() == half,
                    "Onder een dak laadde hij toch: " + covered.battery());
            check(plain.battery() == half, "Zonder module laadde hij toch: " + plain.battery());
            helper.succeed();
        });
    }

    /** Een robot met zijn verstand aan, maar uit en zonder programma, met deze modules. */
    private static GuardRobotEntity still(GameTestHelper helper, BlockPos pos, BotBoard board) {
        GuardRobotEntity robot = helper.spawn(ModEntities.GUARD_ROBOT.get(), pos);
        robot.setParts(RobotParts.DEFAULT);
        robot.setBoard(board);
        return robot;
    }

    // ================================================================ Stap 5: de camera

    /**
     * Een robot met een Camera-module en verbinding staat in de app Cameras (met zijn nummer, zodat je spel zijn hoofd
     * volgt); zet zijn programma de camera uit, dan staat hij er "uit" bij. Zonder module of zonder verbinding staat
     * hij er niet. Kijkt iemand door zijn ogen (de app zegt het), dan is {@code read(cameraPin)} true.
     */
    @GameTest(template = ARENA, timeoutTicks = 120, batch = "robot_camera")
    public static void robot_camera_in_the_cameras_app(GameTestHelper helper) {
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(6, 3, 6), "camera-owner");
        BlockPos corePos = new BlockPos(2, 3, 2);
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, corePos, owner);
        BlockPos rack = new BlockPos(12, 3, 2);
        ImtTechGameTests.placeServer(helper, rack, core);
        BotBoard camera = BotBoard.EMPTY.with(6, "camera");
        GuardRobotEntity watcher = robot(helper, new BlockPos(6, 2, 12), RobotStyle.COMMANDO, camera,
                "watched = false\nwhen started:\n    while true:\n        watched = read(pin(6))\n        wait(0.1)\n");
        GuardRobotEntity shy = robot(helper, new BlockPos(9, 2, 12), RobotStyle.COMMANDO, camera,
                "when started:\n    write(pin(6), false)\n");
        GuardRobotEntity blind = robot(helper, new BlockPos(12, 2, 12), RobotStyle.COMMANDO, BotBoard.EMPTY, "when started:\n    pass\n");
        GuardRobotEntity stranger = robot(helper, new BlockPos(15, 2, 12), RobotStyle.COMMANDO, camera, "when started:\n    pass\n");
        for (GuardRobotEntity robot : java.util.List.of(watcher, shy, blind)) {
            robot.setOwner(owner); // "stranger" heeft geen eigenaar: geen verbinding
        }
        helper.runAfterDelay(25, () -> {
            ImtTechGameTests.startServer(helper, rack, core);
            java.util.Map<Integer, CompoundTag> listed = new java.util.HashMap<>();
            for (Tag element : Robots.cameras(helper.getLevel(), core)) {
                CompoundTag tag = (CompoundTag) element;
                listed.put(tag.getInt("robot"), tag);
            }
            check(listed.containsKey(watcher.getId()) && listed.get(watcher.getId()).getBoolean("on"),
                    "De robot met een camera staat niet (aan) in de app Cameras: " + listed);
            check(listed.containsKey(shy.getId()) && !listed.get(shy.getId()).getBoolean("on"), "De uitgezette camera staat er niet uit bij");
            check(!listed.containsKey(blind.getId()), "Een robot zonder Camera-module staat erin");
            check(!listed.containsKey(stranger.getId()), "Een robot zonder verbinding staat erin");
            check(Boolean.FALSE.equals(watcher.brain().global("watched")), "Er keek al iemand mee");
            SecurityOs.open(owner, helper.absolutePos(corePos));
            CompoundTag args = new CompoundTag();
            args.putInt("robot", watcher.getId());
            SecurityOs.handleAction(owner, new OsActionPayload(helper.absolutePos(corePos), "cam_watch", args));
        });
        helper.runAfterDelay(30, () -> {
            check(Boolean.TRUE.equals(watcher.brain().global("watched")), "read(cameraPin) zag niet dat iemand meekeek");
            helper.succeed();
        });
    }

    // ================================================================ Stap 6: de Ion Blaster

    /**
     * De Ion Blaster legt een robot neer (DOWN) zonder hem te verwonden: zijn programma stopt, en na de tijd (hier 2
     * seconden) staat hij weer op en begint zijn programma opnieuw bij when started. Een koe en een speler raakt de
     * straal wel, maar er gebeurt niets mee.
     */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "robot_ion")
    public static void ion_blaster_downs_robots_only(GameTestHelper helper) {
        ServerPlayer shooter = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(6, 2, 2), "ion-shooter");
        GuardRobotEntity robot = robot(helper, new BlockPos(6, 2, 8), RobotStyle.COMMANDO, BotBoard.EMPTY,
                "boots = 0\nwhen started:\n    boots = boots + 1\n");
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(12, 2, 8));
        ServerPlayer victim = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(18, 2, 8), "ion-victim");
        helper.runAfterDelay(5, () -> {
            check(Double.valueOf(1).equals(robot.brain().global("boots")), "Zijn programma begon niet");
            float before = ImtConfig.Robots.ION_DOWN_SECONDS;
            ImtConfig.Robots.ION_DOWN_SECONDS = 2;
            Entity hit;
            try {
                shooter.lookAt(EntityAnchorArgument.Anchor.EYES, robot.getBoundingBox().getCenter());
                hit = IonBlasterItem.fire(helper.getLevel(), shooter);
            } finally {
                ImtConfig.Robots.ION_DOWN_SECONDS = before;
            }
            check(hit == robot && robot.state() == RobotState.DOWN, "De robot ging niet neer: " + hit + ", " + robot.state());
            check(!robot.brain().started(), "Neer liep zijn programma door");
            check(robot.getHealth() == robot.getMaxHealth(), "De Ion Blaster verwondde de robot");
            shooter.lookAt(EntityAnchorArgument.Anchor.EYES, cow.getBoundingBox().getCenter());
            check(IonBlasterItem.fire(helper.getLevel(), shooter) == cow && cow.getHealth() == cow.getMaxHealth(),
                    "De straal deed de koe iets (of raakte hem niet)");
            shooter.lookAt(EntityAnchorArgument.Anchor.EYES, victim.getBoundingBox().getCenter());
            check(IonBlasterItem.fire(helper.getLevel(), shooter) == victim && victim.getHealth() == victim.getMaxHealth(),
                    "De straal deed een speler iets (of raakte hem niet)");
        });
        helper.runAfterDelay(5 + 40 + 10, () -> {
            check(robot.state() == RobotState.ACTIVE && robot.brain().started(), "Na 2 seconden stond hij niet weer op: " + robot.state());
            check(Double.valueOf(1).equals(robot.brain().global("boots")), "Opgestaan begon zijn programma niet opnieuw (vers)");
            helper.succeed();
        });
    }
}
