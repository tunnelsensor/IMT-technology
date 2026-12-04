package com.senne.imttech.bouwwereld;

import com.senne.imttech.ImtTech;
import com.senne.imttech.arsenal.DroneDockBlock;
import com.senne.imttech.arsenal.DroneDockBlockEntity;
import com.senne.imttech.bot.BotBoard;
import com.senne.imttech.bot.BotModule;
import com.senne.imttech.logic.LogicStore;
import com.senne.imttech.logic.program.GraphConverter;
import com.senne.imttech.logic.program.LogicException;
import com.senne.imttech.logic.program.LogicProgram;
import com.senne.imttech.logic.program.ProgramKind;
import com.senne.imttech.logic.program.ScriptParser;
import com.senne.imttech.network.ModNetwork;
import com.senne.imttech.network.SpawnBlockOpenPayload;
import com.senne.imttech.network.SpawnBlockSavePayload;
import com.senne.imttech.raven.BiebiaBunkerPiece;
import com.senne.imttech.raven.RavenRoutes;
import com.senne.imttech.raven.RavenSites;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.robot.RobotDockBlock;
import com.senne.imttech.robot.RobotDockBlockEntity;
import com.senne.imttech.robot.RobotParts;
import com.senne.imttech.robot.TowerDrones;
import com.senne.imttech.robot.TowerRobots;
import com.senne.imttech.structures.TowerGuards;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.Nullable;

/**
 * Het spawnblok (hoofdstuk 165a, stap 5): het scherm openen en bewaren, en het wezen neerzetten. Zie SpawnBlock.
 */
public final class SpawnBlocks {
    private SpawnBlocks() {}

    /** Zo ver mag een stap van de route van het blok af liggen. */
    public static final int MAX_STEP = 48;

    // ---------------------------------------------------------------- het scherm

    /** Wie een spawnblok mag openen: met cheats, in creative (de bouwwereld, of een kaartenmaker). */
    private static boolean mayEdit(ServerPlayer player) {
        return player.hasPermissions(2) && player.isCreative();
    }

    public static void open(ServerPlayer player, BlockPos pos) {
        if (!mayEdit(player)) {
            player.displayClientMessage(Component.literal("Only in creative, with cheats (the build world).")
                    .withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        if (!(player.serverLevel().getBlockEntity(pos) instanceof SpawnBlockEntity block)) {
            return;
        }
        CompoundTag data = new CompoundTag();
        block.write(data);
        data.putString("Kind", block.kind().name());
        data.putString("Facing", block.getBlockState().getValue(SpawnBlock.FACING).getSerializedName());
        // Waar de editor mee begint als er nog geen code is: Biebia's programma's van de toren.
        data.putString("DefaultRobot", TowerRobots.PROGRAM);
        data.putString("DefaultDrone", TowerDrones.PROGRAM);
        ModNetwork.sendTo(player, new SpawnBlockOpenPayload(pos.immutable(), data));
    }

    /** Het scherm drukte op Save: alles opnieuw nakijken, en alleen bewaren als het klopt. */
    public static void save(ServerPlayer player, SpawnBlockSavePayload payload) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = payload.pos();
        if (!mayEdit(player) || player.distanceToSqr(pos.getCenter()) > 10 * 10
                || !(level.getBlockEntity(pos) instanceof SpawnBlockEntity block)) {
            return;
        }
        CompoundTag data = payload.data();
        SpawnKind kind = SpawnKind.of(data.getString("Kind"));
        String label = cleanName(data.getString("Label"));
        String squad = cleanName(data.getString("Squad"));
        String programName = cleanName(data.getString("ProgName"));
        String code = data.getString("Code");
        if (code.length() > LogicProgram.MAX_SOURCE) {
            tell(player, "The code is too long (at most " + LogicProgram.MAX_SOURCE + " characters).", true);
            return;
        }
        List<String> pins;
        try {
            pins = parsePins(data.getString("Modules"));
        } catch (IllegalArgumentException e) {
            tell(player, e.getMessage(), true);
            return;
        }
        List<BlockPos> route;
        try {
            route = parseRoute(data.getString("Route"));
        } catch (IllegalArgumentException e) {
            tell(player, e.getMessage(), true);
            return;
        }
        String groups = cleanGroups(data.getString("CardGroups"));
        int colour = Math.max(0, Math.min(8, data.getInt("CardColour")));
        if (kind.isBot() && !code.isBlank()) {
            try {
                ScriptParser.parse(code, programKind(kind));
            } catch (LogicException e) {
                tell(player, "Not saved: " + e.describe(), true);
                return;
            }
        }
        Direction facing = block.getBlockState().getValue(SpawnBlock.FACING);
        block.apply(kind, label, squad, programName, kind.isBot() ? code : "", kind.isBot() ? pins : BotBoard.EMPTY.pins(),
                kind.isBot() && data.getBoolean("Dock"), kind == SpawnKind.BIEBIA_GUARD ? groups : "",
                kind == SpawnKind.BIEBIA_GUARD ? colour : 0, kind.hasRoute() ? route : List.of(), facing);
        tell(player, "Spawn block saved: " + kind.label() + (label.isEmpty() ? "" : " \"" + label + "\""), false);
    }

    private static void tell(ServerPlayer player, String text, boolean bad) {
        player.displayClientMessage(Component.literal(text).withStyle(bad ? ChatFormatting.RED : ChatFormatting.GREEN), true);
    }

    private static String cleanName(String name) {
        String clean = name.replace("\"", "").replace("\\", "").strip();
        return clean.length() > 24 ? clean.substring(0, 24) : clean;
    }

    /** "staff, Armory" -> "staff,Armory" (elke groep een geldige naam, hooguit 8). */
    private static String cleanGroups(String text) {
        List<String> groups = new ArrayList<>();
        for (String part : text.split(",")) {
            String group = cleanName(part);
            if (!group.isEmpty() && LogicStore.validGroupName(group) && groups.size() < 8) {
                groups.add(group);
            }
        }
        return String.join(",", groups);
    }

    /** "scan, face_recognition, laser" -> pin 1, 2, 3 (de namen of de id's van de modules). */
    static List<String> parsePins(String text) {
        List<String> pins = new ArrayList<>(BotBoard.EMPTY.pins());
        int pin = 0;
        for (String part : text.split(",")) {
            String word = part.strip();
            if (word.isEmpty()) {
                continue;
            }
            BotModule module = moduleNamed(word);
            if (module == null || module == BotModule.BURNT) {
                throw new IllegalArgumentException("Unknown module: " + word);
            }
            if (pin >= pins.size()) {
                throw new IllegalArgumentException("A board has only " + pins.size() + " pins.");
            }
            pins.set(pin++, module.id());
        }
        return pins;
    }

    private static @Nullable BotModule moduleNamed(String word) {
        String key = word.replace(' ', '_');
        BotModule byId = BotModule.byId(key.toLowerCase(java.util.Locale.ROOT));
        if (byId != null) {
            return byId;
        }
        for (BotModule module : BotModule.values()) {
            if (module.title().equalsIgnoreCase(word)) {
                return module;
            }
        }
        return null;
    }

    /** "0,0,5; 4,0,5; 4,0,0" -> de stappen vanaf het blok (hooguit MAX_ROUTE, elk hooguit MAX_STEP ver). */
    static List<BlockPos> parseRoute(String text) {
        List<BlockPos> route = new ArrayList<>();
        for (String part : text.split(";")) {
            String step = part.strip();
            if (step.isEmpty()) {
                continue;
            }
            String[] numbers = step.split(",");
            if (numbers.length != 3) {
                throw new IllegalArgumentException("A route step needs three numbers: x, y, z (\"" + step + "\")");
            }
            int[] xyz = new int[3];
            for (int i = 0; i < 3; i++) {
                try {
                    xyz[i] = Integer.parseInt(numbers[i].strip());
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("Not a number in the route: " + numbers[i].strip());
                }
                if (Math.abs(xyz[i]) > MAX_STEP) {
                    throw new IllegalArgumentException("A route step may be at most " + MAX_STEP + " blocks from the block.");
                }
            }
            if (route.size() >= SpawnBlockEntity.MAX_ROUTE) {
                throw new IllegalArgumentException("A route has at most " + SpawnBlockEntity.MAX_ROUTE + " steps.");
            }
            route.add(new BlockPos(xyz[0], xyz[1], xyz[2]));
        }
        return route;
    }

    static ProgramKind programKind(SpawnKind kind) {
        return kind == SpawnKind.SECURITY_DRONE ? ProgramKind.DRONE : ProgramKind.ROBOT;
    }

    // ---------------------------------------------------------------- neerzetten

    /** Hoeveel het gebouw gedraaid is sinds de route geschreven werd (het blok keek toen naar {@code from}). */
    static Rotation turnBetween(Direction from, Direction to) {
        for (Rotation rotation : Rotation.values()) {
            if (rotation.rotate(from) == to) {
                return rotation;
            }
        }
        return Rotation.NONE;
    }

    /** De route op zijn plek in de wereld, even ver gedraaid als het gebouw (zoals RavenRoutes het voor de oude markeringen doet). */
    public static List<BlockPos> worldRoute(BlockPos pos, Direction facing, SpawnBlockEntity block) {
        Rotation turn = turnBetween(block.facing0(), facing);
        List<BlockPos> route = new ArrayList<>();
        for (BlockPos step : block.route()) {
            route.add(pos.offset(StructureTemplate.transform(step, Mirror.NONE, turn, BlockPos.ZERO)));
        }
        return route;
    }

    /** Zet het wezen neer en haalt het blok weg (een robot of drone met een dock: dan komt het dock op die plek). */
    static void spawn(ServerLevel level, BlockPos pos, BlockState state, SpawnBlockEntity block) {
        Direction facing = state.getValue(SpawnBlock.FACING);
        List<BlockPos> route = worldRoute(pos, facing, block);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        switch (block.kind()) {
            case GUARD_ROBOT -> {
                RobotDockBlockEntity dock = null;
                if (block.dock()) {
                    level.setBlock(pos, ModBlocks.ROBOT_DOCK.get().defaultBlockState().setValue(RobotDockBlock.FACING, facing),
                            Block.UPDATE_ALL);
                    dock = level.getBlockEntity(pos) instanceof RobotDockBlockEntity found ? found : null;
                }
                TowerRobots.spawn(level, pos, facing, RobotParts.DEFAULT, board(block, TowerRobots.board()),
                        program(block, ProgramKind.ROBOT, TowerRobots.program()), or(block.squad(), TowerRobots.SQUAD),
                        or(block.label(), "Tower guard"), dock);
            }
            case SECURITY_DRONE -> {
                DroneDockBlockEntity dock = null;
                if (block.dock()) {
                    level.setBlock(pos, ModBlocks.DRONE_DOCK.get().defaultBlockState().setValue(DroneDockBlock.FACING, facing),
                            Block.UPDATE_ALL);
                    dock = level.getBlockEntity(pos) instanceof DroneDockBlockEntity found ? found : null;
                }
                TowerDrones.spawn(level, pos, facing, board(block, TowerDrones.board()),
                        program(block, ProgramKind.DRONE, TowerDrones.program()), or(block.squad(), TowerDrones.SQUAD),
                        or(block.label(), "Tower drone"), dock);
            }
            case RAVEN_SOLDIER -> BiebiaBunkerPiece.spawnSoldier(level, pos, level.random, route);
            case BIEBIA_GUARD -> TowerGuards.spawnGuard(level, pos, facing.toYRot(), route, block.cardGroups(), block.label(),
                    block.cardColour());
            case RAVEN_ENTRY -> RavenSites.placeEntry(level, pos);
        }
    }

    private static String or(String value, String fallback) {
        return value.isBlank() ? fallback : value;
    }

    private static BotBoard board(SpawnBlockEntity block, BotBoard fallback) {
        BotBoard board = block.board();
        return board.pins().stream().allMatch(String::isEmpty) ? fallback : board;
    }

    /** Het programma van het blok; zonder code dat van de toren. Klopt de code niet meer (de taal veranderde), dan geen programma. */
    private static @Nullable LogicProgram program(SpawnBlockEntity block, ProgramKind kind, LogicProgram fallback) {
        if (block.code().isBlank()) {
            return fallback;
        }
        String name = or(block.programName(), kind == ProgramKind.DRONE ? "Drone program" : "Robot program");
        try {
            return new LogicProgram(name, true, GraphConverter.toGraph(ScriptParser.parse(block.code(), kind), null),
                    block.code(), kind);
        } catch (LogicException e) {
            ImtTech.LOGGER.warn("[spawnblok] de code van het spawnblok op {} klopt niet meer: {}", block.getBlockPos(), e.describe());
            return null;
        }
    }

    // ---------------------------------------------------------------- de oude markeringen

    /**
     * {@code /bw markers}: de oude markeringen (structure blocks in DATA-modus met "raven_soldier", "raven_guard" of
     * "raven_entry" en hun route) op alle kavels worden spawnblokken met dezelfde route. Geeft hoeveel.
     */
    public static int convertMarkers(ServerLevel level) {
        int converted = 0;
        for (Kavels.Kavel kavel : Kavels.get(level).all()) {
            var box = kavel.box();
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (!level.getBlockState(pos).is(Blocks.STRUCTURE_BLOCK) || level.getBlockEntity(pos) == null) {
                    continue;
                }
                CompoundTag data = level.getBlockEntity(pos).saveWithoutMetadata(level.registryAccess());
                String metadata = data.getString("metadata");
                if (!"DATA".equals(data.getString("mode"))) {
                    continue;
                }
                SpawnKind kind = RavenRoutes.isSoldier(metadata) ? SpawnKind.RAVEN_SOLDIER
                        : RavenRoutes.isGuard(metadata) ? SpawnKind.BIEBIA_GUARD
                        : RavenRoutes.isEntry(metadata) ? SpawnKind.RAVEN_ENTRY : null;
                if (kind == null) {
                    continue;
                }
                List<BlockPos> route = RavenRoutes.route(metadata, BlockPos.ZERO, Rotation.NONE);
                BlockPos at = pos.immutable();
                level.setBlock(at, ModBlocks.SPAWN_BLOCK.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                if (level.getBlockEntity(at) instanceof SpawnBlockEntity block) {
                    block.apply(kind, "", "", "", "", BotBoard.EMPTY.pins(), false, "", 0, kind.hasRoute() ? route : List.of(),
                            Direction.NORTH);
                    converted++;
                }
            }
        }
        return converted;
    }
}
