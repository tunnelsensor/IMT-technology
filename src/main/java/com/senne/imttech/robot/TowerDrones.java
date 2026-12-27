package com.senne.imttech.robot;

import com.senne.imttech.arsenal.DroneDockBlock;
import com.senne.imttech.arsenal.DroneDockBlockEntity;
import com.senne.imttech.bot.BotBoard;
import com.senne.imttech.bot.BotModule;
import com.senne.imttech.bot.BotNetwork;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.logic.program.GraphConverter;
import com.senne.imttech.logic.program.LogicProgram;
import com.senne.imttech.logic.program.ProgramKind;
import com.senne.imttech.logic.program.ScriptParser;
import com.senne.imttech.registry.ModEntities;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.SecurityCores;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * De drones van DLA in een DLA Tower (hoofdstuk 25, jouw antwoord van 14 oktober: "de DLA Tower krijgt docks
 * met drones die DLA al geprogrammeerd heeft"). Een kern van niemand (DLA's systeem) zet één keer een security
 * drone op de eerste {@code TOWER_DRONES} Drone Docks van de toren (die staan in de hangar): met Scan, Face
 * Recognition, Laser en Pathfinding gesoldeerd, en het programma "Tower patrol" (hieronder).
 * <ul>
 *   <li>Ze zijn van niemand: voor hen is iedereen een vreemde, dus ze schieten op elke speler die ze zien (niet in
 *       creative). Ook zonder PvP: het is de toren die schiet, niet een speler (zie BotShot).</li>
 *   <li>Begint iemand de kern te hacken (het alarm), dan krijgen ze de opdracht "alarm" met zijn plek: ze vliegen
 *       ernaartoe, als ze er kunnen komen.</li>
 *   <li>Wie de toren hackt, krijgt ze: dan zijn ze van hem (zie TowerHack), met zijn regels voor vrienden.</li>
 *   <li>Een drone die kapot gaat, komt niet terug (de kern maakt geen gratis drones meer).</li>
 * </ul>
 * Hoofdstuk 137: een drone ziet je alleen nog met een Scan die zijn programma leest, alleen aan de voorkant (30 blokken),
 * en {@code when spotted:} bestaat niet meer. Het programma leest dus zelf zijn Scan: zijn laser staat aan en schiet op wie
 * zijn Scan ziet, hij blijft hangen zolang hij iemand ziet, en is zijn meter vol ({@code drone.alert} 100), dan meldt hij
 * één keer "contact". Een drone uit een oude wereld krijgt dit programma bij het laden ({@link #upgrade}).
 */
public final class TowerDrones {
    private TowerDrones() {}

    /** Hoe DLA zijn programma noemde (zo staat het in de app Robots). */
    public static final String PROGRAM_NAME = "Tower patrol";

    /**
     * Hoe DLA's programma begint (elke versie; oudere werelden schrijven nog "Biebia" of "Bibie"): zo herkennen we een
     * oude versie bij het laden ({@link #upgrade}).
     */
    static final java.util.List<String> HEADERS = java.util.List.of("# DLA's drones:", "# Biebia's drones:", "# Bibie's drones:");

    /**
     * DLA's programma: de hangar rondvliegen, op vreemden schieten, en komen kijken als het alarm gaat. Sinds hoofdstuk
     * 137 leest het zijn Scan ({@code read(scanPin)}): zonder dat zag hij niemand en schoot zijn laser recht vooruit.
     */
    public static final String PROGRAM = """
            # DLA's drones: patrol the hangar, shoot strangers the Scan sees, call the others once,
            # and come when the alarm goes off.
            scanPin = pin(1)
            facePin = pin(2)
            laserPin = pin(3)
            reported = false

            def look():
                if read(scanPin) and drone.alert >= 100:
                    if not reported:
                        reported = true
                        send("contact")
                elif drone.alert == 0:
                    reported = false

            when started:
                write(facePin, "strangers")
                write(laserPin, true)
                up(2)
                while true:
                    while read(scanPin):
                        wait(0.5)
                    if drone.battery < 25:
                        charge()
                    forward(3)
                    turn_right()

            when started:
                while true:
                    look()
                    wait(0.5)

            when heard:
                look()
                if not read(scanPin):
                    goto(sound.x, sound.y + 2, sound.z)
                    wait(3)

            when body_seen:
                send("man down")

            when ordered("alarm"):
                goto(order.x, order.y + 2, order.z)
            """;

    /** De squad van DLA's drones (hoofdstuk 60; de robots heten "Tower guards"). */
    public static final String SQUAD = "Tower drones";

    /** Zo ver (blokken) van de kern zoeken we docks: de toren is 41 breed, en de hangar ligt 22 blokken lager. */
    private static final int REACH_SIDE = 40;
    private static final int REACH_DOWN = 40;
    private static final int REACH_UP = 16;

    /** Wat DLA op hun printplaat soldeerde: Scan op pin 1, Face Recognition op 2, Laser op 3, Pathfinding op 4. */
    public static BotBoard board() {
        return BotBoard.EMPTY.with(1, BotModule.SCAN.id()).with(2, BotModule.FACE_RECOGNITION.id())
                .with(3, BotModule.LASER.id()).with(4, BotModule.PATHFINDING.id());
    }

    /** DLA's programma, als droneprogramma. */
    public static LogicProgram program() {
        return new LogicProgram(PROGRAM_NAME, true, GraphConverter.toGraph(ScriptParser.parse(PROGRAM, ProgramKind.DRONE), null),
                PROGRAM, ProgramKind.DRONE);
    }

    /**
     * Hoofdstuk 137: is dit een oude versie van DLA's programma? Dan het nieuwe, anders null. Een oude versie zette zijn
     * laser aan zonder zijn Scan te lezen: met de nieuwe regel zag hij niemand en schoot hij om de anderhalve seconde recht
     * vooruit. We herkennen hem aan zijn naam en zijn eerste regel; wie de drone bezit, maakt niet uit (ook een gehackte
     * drone draait nog DLA's code). Een programma dat je zelf schreef, raakt dit nooit.
     */
    public static @org.jetbrains.annotations.Nullable LogicProgram upgrade(LogicProgram program) {
        if (program.kind() != ProgramKind.DRONE || program.locked() || !program.name().equals(PROGRAM_NAME)
                || HEADERS.stream().noneMatch(program.source()::startsWith) || program.source().equals(PROGRAM)) {
            return null;
        }
        return program();
    }

    /**
     * Zet DLA's drones op de lege Drone Docks rond deze kern (van west naar oost, van noord naar zuid), hooguit
     * {@code TOWER_DRONES}. De kern doet dit één keer (zie SecurityCoreBlockEntity). Alleen docks in een stuk wereld
     * dat nu geladen is. Geeft hoeveel drones er kwamen.
     */
    public static int fill(ServerLevel level, SecurityCoreBlockEntity core) {
        BlockPos center = core.getBlockPos();
        List<DroneDockBlockEntity> docks = new ArrayList<>();
        for (int cx = (center.getX() - REACH_SIDE) >> 4; cx <= (center.getX() + REACH_SIDE) >> 4; cx++) {
            for (int cz = (center.getZ() - REACH_SIDE) >> 4; cz <= (center.getZ() + REACH_SIDE) >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    BlockPos pos = entity.getBlockPos();
                    if (entity instanceof DroneDockBlockEntity dock && dock.bot() == null
                            && Math.abs(pos.getX() - center.getX()) <= REACH_SIDE && Math.abs(pos.getZ() - center.getZ()) <= REACH_SIDE
                            && pos.getY() >= center.getY() - REACH_DOWN && pos.getY() <= center.getY() + REACH_UP
                            && (SecurityCores.coreAt(level, pos) == core // alleen de docks van deze toren
                                    || com.senne.imttech.lan.LanGrid.coreOf(level, pos) == core)) { // of aan zijn kabel (165a)
                        docks.add(dock);
                    }
                }
            }
        }
        docks.sort(Comparator.comparingInt((DroneDockBlockEntity dock) -> dock.getBlockPos().getY())
                .thenComparingInt(dock -> dock.getBlockPos().getZ()).thenComparingInt(dock -> dock.getBlockPos().getX()));
        int wanted = Math.round(ImtConfig.Security.TOWER_DRONES);
        int placed = 0;
        for (DroneDockBlockEntity dock : docks) {
            if (placed >= wanted) {
                break;
            }
            if (place(level, dock) != null) {
                placed++;
            }
        }
        return placed;
    }

    /** Eén drone van DLA op dit dock: aan, met een volle batterij, zijn printplaat en zijn programma. */
    private static GuardDroneEntity place(ServerLevel level, DroneDockBlockEntity dock) {
        BlockPos pos = dock.getBlockPos();
        BlockState state = level.getBlockState(pos);
        Direction facing = state.getBlock() instanceof DroneDockBlock ? state.getValue(DroneDockBlock.FACING) : Direction.SOUTH;
        return spawn(level, pos, facing, board(), program(), SQUAD, "Tower drone", dock);
    }

    /**
     * Een drone van DLA op deze plek (hoofdstuk 165a stap 5: ook uit een spawnblok): van niemand, aan, met deze printplaat,
     * dit programma (of geen), deze squad en een naam die nog niet bestaat. Met een dock: daarop, en dat is zijn thuis.
     */
    public static @org.jetbrains.annotations.Nullable GuardDroneEntity spawn(ServerLevel level, BlockPos pos, Direction facing,
            com.senne.imttech.bot.BotBoard board, @org.jetbrains.annotations.Nullable com.senne.imttech.logic.program.LogicProgram program,
            String squad, String namePrefix, @org.jetbrains.annotations.Nullable DroneDockBlockEntity dock) {
        GuardDroneEntity drone = ModEntities.GUARD_DRONE.get().create(level);
        if (drone == null) {
            return null;
        }
        drone.moveTo(pos.getX() + 0.5, pos.getY() + (dock != null ? 4.0 / 16.0 : 0.0), pos.getZ() + 0.5, facing.toYRot(), 0);
        drone.setYaw(facing.toYRot());
        drone.brain().body().setFacing(facing);
        drone.setBoard(board);
        if (program != null) {
            drone.setProgram(program);
        }
        BotNetwork network = BotNetwork.get(level);
        int number = 1;
        while (network.nameTaken(null, namePrefix + " " + number, null)) {
            number++;
        }
        drone.setCustomName(Component.literal(namePrefix + " " + number));
        drone.setSquad(squad);
        if (dock != null) {
            drone.setHome(pos);
            dock.setBot(drone.getUUID());
        }
        level.addFreshEntity(drone);
        drone.setActive(true);
        network.update(drone);
        return drone;
    }

    /** DLA's drones in het gebied van deze kern (die van niemand zijn). */
    private static List<GuardDroneEntity> of(ServerLevel level, SecurityCoreBlockEntity core) {
        return level.getEntitiesOfClass(GuardDroneEntity.class, core.area(),
                drone -> drone.isAlive() && drone.owner() == null && SecurityCores.coreAt(level, drone.blockPosition()) == core);
    }

    /** Het alarm: iemand begint de kern te hacken. DLA's drones krijgen de opdracht "alarm", met zijn plek. */
    public static void alarm(ServerLevel level, SecurityCoreBlockEntity core, ServerPlayer intruder) {
        for (GuardDroneEntity drone : of(level, core)) {
            drone.brain().order("alarm", intruder.blockPosition());
        }
    }

    /**
     * De toren is gehackt: DLA's drones zijn nu van de hacker (en volgen zijn regels voor vrienden). Heeft hij al
     * een robot of drone met dezelfde naam, dan krijgt de drone een nieuwe ("Drone 3").
     */
    public static void handOver(ServerLevel level, SecurityCoreBlockEntity core, ServerPlayer player) {
        BotNetwork network = BotNetwork.get(level);
        for (GuardDroneEntity drone : of(level, core)) {
            drone.setOwner(player);
            if (network.nameTaken(player.getUUID(), drone.getName().getString(), drone.getUUID())) {
                drone.setCustomName(Component.literal(network.freeName(player.getUUID(), ProgramKind.DRONE)));
            }
            network.update(drone);
        }
    }
}
