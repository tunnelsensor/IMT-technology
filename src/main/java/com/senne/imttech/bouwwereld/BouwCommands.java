package com.senne.imttech.bouwwereld;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.senne.imttech.ImtTech;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * De commando's van de bouwwereld (alleen met {@code gradlew runBouwwereld}). Alles staat in het Engels, zoals de rest
 * van het spel; de uitleg in het Nederlands staat in LEESMIJ.md en in tools/bouwwereld.py.
 *
 * <pre>
 * /bw                         hulp
 * /bw list                    alle kamers per gebouw (klik om erheen te gaan)
 * /bw go &lt;room&gt;              naar een kamer
 * /bw save &lt;building&gt; &lt;room&gt;  de kamer terug in zijn bestand (src/main/resources/...)
 * /bw save &lt;building&gt;         alle kamers van een gebouw
 * /bw save all                alle kamers
 * /bw reset &lt;room&gt;           de kamer terug zoals zijn bestand
 * /bw test &lt;building&gt; [rooms] het hele gebouw in elkaar op de testplek
 * /bw test clear              de testplek leeg
 * </pre>
 */
public final class BouwCommands {
    private BouwCommands() {}

    /** De kamers van het gebouw dat je net typte ({@code /bw save raven_bunker <kamer>}). */
    private static final SuggestionProvider<CommandSourceStack> ROOMS_OF_BUILDING = (context, builder) -> {
        String building = StringArgumentType.getString(context, "building");
        List<String> rooms = KamerBestand.catalog().getOrDefault(building, List.of());
        return SharedSuggestionProvider.suggest(rooms.stream().map(TestGebouw::roomOf).sorted(), builder);
    };

    private static final SuggestionProvider<CommandSourceStack> KINDS = (context, builder) ->
            SharedSuggestionProvider.suggest(List.of("power", "network", "poe"), builder);

    private static final SuggestionProvider<CommandSourceStack> BUILDINGS = (context, builder) ->
            SharedSuggestionProvider.suggest(KamerBestand.catalog().keySet(), builder);

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("bw")
                .requires(source -> source.hasPermission(2))
                .executes(BouwCommands::help)
                .then(Commands.literal("list").executes(BouwCommands::list))
                .then(Commands.literal("go").then(inRoom(context -> go(context, roomName(context)))))
                .then(Commands.literal("save")
                        .then(Commands.literal("all").executes(BouwCommands::saveAll))
                        .then(Commands.argument("building", StringArgumentType.word()).suggests(BUILDINGS)
                                .executes(context -> saveBuilding(context, StringArgumentType.getString(context, "building")))
                                .then(Commands.argument("room", StringArgumentType.word()).suggests(ROOMS_OF_BUILDING)
                                        .executes(context -> save(context, roomName(context))))))
                .then(Commands.literal("reset")
                        .then(Commands.literal("all").executes(BouwCommands::resetAll))
                        .then(Commands.argument("building", StringArgumentType.word()).suggests(BUILDINGS)
                                .executes(context -> resetBuilding(context, StringArgumentType.getString(context, "building")))
                                .then(Commands.argument("room", StringArgumentType.word()).suggests(ROOMS_OF_BUILDING)
                                        .executes(context -> reset(context, roomName(context))))))
                .then(Commands.literal("name").then(Commands.argument("name", StringArgumentType.greedyString())
                        .executes(context -> name(context, StringArgumentType.getString(context, "name")))))
                .then(Commands.literal("group").then(Commands.argument("group", StringArgumentType.greedyString())
                        .executes(context -> group(context, StringArgumentType.getString(context, "group")))))
                .then(Commands.literal("new").then(Commands.argument("building", StringArgumentType.word()).suggests(BUILDINGS)
                        .then(Commands.argument("room", StringArgumentType.word())
                                .then(Commands.argument("width", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 64))
                                        .then(Commands.argument("height", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 64))
                                                .then(Commands.argument("depth", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 64))
                                                        .executes(BouwCommands::newRoom)))))))
                .then(Commands.literal("goto").then(Commands.argument("room", StringArgumentType.word())
                        .executes(context -> gotoRoom(context, StringArgumentType.getString(context, "room"), 0))
                        .then(Commands.argument("n", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 20))
                                .executes(context -> gotoRoom(context, StringArgumentType.getString(context, "room"),
                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "n") - 1)))))
                .then(Commands.literal("spawn").executes(BouwCommands::giveSpawnBlock))
                .then(Commands.literal("connector").executes(BouwCommands::giveConnector))
                .then(Commands.literal("markers").executes(BouwCommands::markers))
                .then(Commands.literal("xray").executes(BouwCommands::xray))
                .then(Commands.literal("run").then(inRoom(null,
                        Commands.argument("command", StringArgumentType.greedyString()).executes(BouwCommands::runIn))))
                .then(Commands.literal("hang").then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                        .then(Commands.argument("x", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 7))
                                .then(Commands.argument("y", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 7))
                                        .then(Commands.argument("item", net.minecraft.commands.arguments.ResourceLocationArgument.id())
                                                .executes(context -> hang(context, false))
                                                .then(Commands.literal("up").executes(context -> hang(context, true))))))))
                .then(Commands.literal("program").then(inRoom(null,
                        Commands.argument("name", StringArgumentType.string())
                                .then(Commands.argument("file", StringArgumentType.greedyString()).executes(BouwCommands::program)))))
                .then(Commands.literal("cable")
                        .then(Commands.literal("clear").then(Commands.argument("from", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                .then(Commands.argument("to", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(context -> cable(context, null, false)))))
                        .then(Commands.argument("kind", StringArgumentType.word()).suggests(KINDS)
                                .then(Commands.argument("from", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .then(Commands.argument("to", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                                .executes(context -> cable(context, StringArgumentType.getString(context, "kind"), true))))))
                .then(Commands.literal("nameat").then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                .executes(context -> nameAt(context, net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(context, "pos"),
                                        StringArgumentType.getString(context, "name"))))))
                .then(Commands.literal("groupat").then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                        .then(Commands.argument("group", StringArgumentType.greedyString())
                                .executes(context -> groupAt(context, net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(context, "pos"),
                                        StringArgumentType.getString(context, "group"))))))
                .then(Commands.literal("resize")
                        .then(sizes(context -> resize(context, here(context))))
                        .then(inRoom(null, sizes(context -> resize(context, find(context, roomName(context)))))))
                .then(Commands.literal("gui").executes(BouwCommands::gui))
                .then(Commands.literal("outline").executes(BouwCommands::outline))
                .then(Commands.literal("zone").executes(BouwCommands::zone))
                .then(Commands.literal("structurevoid").executes(BouwCommands::structureVoid))
                .then(Commands.literal("cables").executes(context -> cables(context, ""))
                        .then(Commands.argument("building", StringArgumentType.word()).suggests(BUILDINGS)
                                .executes(context -> cables(context, StringArgumentType.getString(context, "building") + "/"))
                                .then(Commands.argument("room", StringArgumentType.word()).suggests(ROOMS_OF_BUILDING)
                                        .executes(context -> cables(context, roomName(context))))))
                .then(Commands.literal("test")
                        .then(Commands.literal("clear").executes(BouwCommands::testClear))
                        .then(Commands.argument("building", StringArgumentType.word()).suggests(BUILDINGS)
                                .executes(context -> test(context, StringArgumentType.getString(context, "building"), ""))
                                .then(Commands.argument("rooms", StringArgumentType.greedyString())
                                        .executes(context -> test(context, StringArgumentType.getString(context, "building"),
                                                StringArgumentType.getString(context, "rooms")))))));
    }

    /** Een commando zonder uitvoer (voor de spelregels bij het begin). */
    static void runQuiet(ServerLevel level, String command) {
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(),
                command);
    }

    private static int help(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        source.sendSystemMessage(Component.literal("Build world").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        source.sendSystemMessage(Component.literal("Every room of every building stands on its own plot. Only what is inside "
                + "the grey border belongs to the room. Build, wire (power, network, PoE) and place redstone as usual.")
                .withStyle(ChatFormatting.GRAY));
        line(source, "/bw gui", "a window with every command as buttons");
        line(source, "/bw list", "all rooms per building (click one to go there)");
        line(source, "/bw go <building> <room>", "go to a room");
        line(source, "/bw save <building> <room>", "write the room back to its file in the mod (e.g. /bw save raven_bunker servers)");
        line(source, "/bw save <building>", "write every room of a building back");
        line(source, "/bw save all", "write every room back");
        line(source, "/bw reset <building> <room>", "put the room back as its file is");
        line(source, "/bw reset <building>", "every room of a building back as its file is");
        line(source, "/bw reset all", "every room back as its file is");
        line(source, "/bw name <name>", "name the device you look at (gate, relay, bridge, turret, reader, camera...)");
        line(source, "/bw group <group>", "put the device you look at in a device group (- = none)");
        line(source, "/bw new <building> <room> <width> <height> <depth>", "a new, empty room on its own plot (also a new building)");
        line(source, "/bw spawn", "get a spawn block: a robot, drone, soldier or guard appears there (right-click to set it up)");
        line(source, "/bw markers", "turn the old soldier/guard markers on all plots into spawn blocks");
        line(source, "/bw xray", "see every cable through walls (on by default); a cable in the air is red");
        line(source, "/bw cables [building [room]]", "list every cable that is not inside a wall, floor or ceiling");
        line(source, "/bw run <building> <room> <command>", "run a command from the corner of a room: ~x ~y ~z are spots in its file");
        line(source, "/bw cable <power|network|poe> <from> <to>", "lay cable in every spot between two corners");
        line(source, "/bw cable clear <from> <to>", "take away every cable between two corners");
        line(source, "/bw nameat <pos> <name>", "like /bw name, for the device at a spot");
        line(source, "/bw groupat <pos> <group>", "like /bw group, for the device at a spot");
        line(source, "/bw resize [building room] <width> <height> <depth>", "bigger or smaller, no name = the room you stand in");
        line(source, "/bw zone", "show or hide the zone of every core (orange boxes, through walls)");
        line(source, "/bw structurevoid", "toggle: all air in every room becomes structure void, again = exactly that air back (never /bw save in between)");
        line(source, "/bw outline", "the outline of every room: red = width, green = height, blue = depth");
        line(source, "/bw test <building> [rooms]", "assemble the whole building on the test site");
        line(source, "/bw test clear", "empty the test site");
        line(source, "/bw goto <room> [n]", "go inside a room of the test building (the n-th one, like a corridor)");
        return 1;
    }

    private static void line(CommandSourceStack source, String command, String what) {
        String suggest = command.contains("<") || command.contains("[") ? command.substring(0, command.indexOf(' ', 4) + 1) : command;
        source.sendSystemMessage(Component.literal(command).withStyle(Style.EMPTY.withColor(ChatFormatting.AQUA)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, suggest)))
                .append(Component.literal("  " + what).withStyle(ChatFormatting.GRAY)));
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        Kavels kavels = Kavels.get(context.getSource().getLevel());
        Map<String, List<String>> catalog = KamerBestand.catalog();
        for (Map.Entry<String, List<String>> building : catalog.entrySet()) {
            MutableComponent text = Component.literal(building.getKey() + ": ").withStyle(ChatFormatting.GOLD);
            boolean first = true;
            for (String room : building.getValue().stream().sorted(java.util.Comparator.comparing(TestGebouw::roomOf)).toList()) {
                if (!first) {
                    text.append(Component.literal(", ").withStyle(ChatFormatting.DARK_GRAY));
                }
                first = false;
                boolean placed = kavels.get(room) != null;
                text.append(Component.literal(TestGebouw.roomOf(room)).withStyle(Style.EMPTY
                        .withColor(placed ? ChatFormatting.AQUA : ChatFormatting.RED)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/bw go " + room.replace("/", " ")))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Go to " + room)))));
            }
            context.getSource().sendSystemMessage(text);
        }
        return catalog.size();
    }

    private static Kavels.Kavel find(CommandContext<CommandSourceStack> context, String room) {
        Kavels kavels = Kavels.get(context.getSource().getLevel());
        Kavels.Kavel kavel = kavels.get(room.trim());
        if (kavel == null) {
            // Ook alleen de naam van de kamer ("servers" voor "raven_bunker/servers"), als maar één gebouw er zo een heeft.
            List<Kavels.Kavel> matches = kavels.all().stream().filter(k -> k.name().endsWith("/" + room.trim())).toList();
            kavel = matches.size() == 1 ? matches.getFirst() : null;
        }
        if (kavel == null) {
            context.getSource().sendFailure(Component.literal("No room called '" + room + "'. See /bw list."));
        }
        return kavel;
    }

    private static int go(CommandContext<CommandSourceStack> context, String room) {
        Kavels.Kavel kavel = find(context, room);
        if (kavel == null || !(context.getSource().getEntity() instanceof ServerPlayer player)) {
            return 0;
        }
        BlockPos front = kavel.front();
        player.teleportTo(context.getSource().getLevel(), front.getX() + 0.5, front.getY(), front.getZ() + 0.5, 0, 15);
        context.getSource().sendSystemMessage(Component.literal(kavel.name()).withStyle(ChatFormatting.AQUA));
        return 1;
    }

    private static int save(CommandContext<CommandSourceStack> context, String room) {
        Kavels.Kavel kavel = find(context, room);
        if (kavel == null) {
            return 0;
        }
        return saveOne(context.getSource(), kavel) ? 1 : 0;
    }

    /** {@code /bw save <gebouw>}: elke kamer van dat gebouw die op een kavel staat. */
    private static int saveBuilding(CommandContext<CommandSourceStack> context, String building) {
        int saved = 0;
        for (Kavels.Kavel kavel : Kavels.get(context.getSource().getLevel()).all()) {
            if ((kavel.name().startsWith(building + "/") || kavel.name().equals(building)) && saveOne(context.getSource(), kavel)) {
                saved++;
            }
        }
        if (saved == 0) {
            context.getSource().sendFailure(Component.literal("No rooms of '" + building + "' on a plot. See /bw list."));
        }
        return saved;
    }

    private static int saveAll(CommandContext<CommandSourceStack> context) {
        int saved = 0;
        for (Kavels.Kavel kavel : Kavels.get(context.getSource().getLevel()).all()) {
            if (saveOne(context.getSource(), kavel)) {
                saved++;
            }
        }
        return saved;
    }

    private static boolean saveOne(CommandSourceStack source, Kavels.Kavel kavel) {
        ServerLevel level = source.getLevel();
        CompoundTag tag = KamerBestand.capture(level, kavel.origin(), kavel.size(), KamerBestand.read(kavel.name()));
        try {
            KamerBestand.write(kavel.name(), tag);
        } catch (IOException e) {
            ImtTech.LOGGER.error("[bouwwereld] opslaan van {} mislukt", kavel.name(), e);
            source.sendFailure(Component.literal("Could not save " + kavel.name() + ": " + e.getMessage()));
            return false;
        }
        int cables = tag.getList("entities", 10).size();
        int blocks = tag.getList("blocks", 10).size();
        source.sendSystemMessage(Component.literal("Saved " + kavel.name()).withStyle(ChatFormatting.GREEN)
                .append(Component.literal(" (" + blocks + " blocks, " + cables + " cable spots)").withStyle(ChatFormatting.GRAY)));
        ImtTech.LOGGER.info("[bouwwereld] {} opgeslagen in {}", kavel.name(), KamerBestand.file(kavel.name()).toAbsolutePath());
        return true;
    }

    private static int reset(CommandContext<CommandSourceStack> context, String room) {
        Kavels.Kavel kavel = find(context, room);
        return kavel != null && resetOne(context.getSource(), kavel) ? 1 : 0;
    }

    /** {@code /bw reset <gebouw>}: elke kamer van dat gebouw terug zoals zijn bestand. */
    private static int resetBuilding(CommandContext<CommandSourceStack> context, String building) {
        int done = 0;
        for (Kavels.Kavel kavel : List.copyOf(Kavels.get(context.getSource().getLevel()).all())) {
            if ((kavel.name().startsWith(building + "/") || kavel.name().equals(building)) && resetOne(context.getSource(), kavel)) {
                done++;
            }
        }
        if (done == 0) {
            context.getSource().sendFailure(Component.literal("No rooms of '" + building + "' on a plot. See /bw list."));
        }
        return done;
    }

    /** {@code /bw reset all}: elke kamer terug zoals zijn bestand (wat je niet bewaarde, is weg). */
    private static int resetAll(CommandContext<CommandSourceStack> context) {
        int done = 0;
        for (Kavels.Kavel kavel : List.copyOf(Kavels.get(context.getSource().getLevel()).all())) {
            if (resetOne(context.getSource(), kavel)) {
                done++;
            }
        }
        context.getSource().sendSystemMessage(Component.literal("Reset " + done + " room(s) to their files.").withStyle(ChatFormatting.YELLOW));
        return done;
    }

    private static boolean resetOne(CommandSourceStack source, Kavels.Kavel kavel) {
        ServerLevel level = source.getLevel();
        CompoundTag tag = KamerBestand.read(kavel.name());
        if (tag == null) {
            source.sendFailure(Component.literal("The file of " + kavel.name() + " is gone."));
            return false;
        }
        Vec3i size = KamerBestand.sizeOf(tag);
        BlockPos o = kavel.origin();
        BlockPos far = o.offset(Math.max(size.getX(), kavel.size().getX()) - 1, Math.max(size.getY(), kavel.size().getY()) - 1,
                Math.max(size.getZ(), kavel.size().getZ()) - 1);
        KamerBestand.clear(level, BoundingBox.fromCorners(o, far));
        KamerBestand.place(level, tag, o);
        Kavels.get(level).resize(kavel.name(), size);
        Kavels.markPlot(level, Kavels.get(level).get(kavel.name()));
        source.sendSystemMessage(Component.literal("Reset " + kavel.name() + " to its file.").withStyle(ChatFormatting.YELLOW));
        return true;
    }

    // ---------------------------------------------------------------- nieuwe kamers (hoofdstuk 165a, stap 6)

    /**
     * {@code /bw new <building> <room> <w> <h> <d>}: een lege kamer op een nieuw kavel achteraan de straat van het gebouw (een
     * nieuw gebouw krijgt een nieuwe straat). Het bestand wordt meteen geschreven. Een kamer van een gebouw met regels
     * (building.json) komt pas in het gebouw als ze in die regels staat.
     */
    private static int newRoom(CommandContext<CommandSourceStack> context) {
        String building = StringArgumentType.getString(context, "building").toLowerCase(java.util.Locale.ROOT);
        String room = StringArgumentType.getString(context, "room").toLowerCase(java.util.Locale.ROOT);
        if (!building.matches("[a-z0-9_]+") || !room.matches("[a-z0-9_]+")) {
            context.getSource().sendFailure(Component.literal("Use only a-z, 0-9 and _ in names."));
            return 0;
        }
        String name = building + "/" + room;
        ServerLevel level = context.getSource().getLevel();
        if (Kavels.get(level).get(name) != null || KamerBestand.read(name) != null) {
            context.getSource().sendFailure(Component.literal(name + " already exists. Use /bw go " + name.replace("/", " ") + "."));
            return 0;
        }
        Vec3i size = new Vec3i(com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "width"),
                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "height"),
                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "depth"));
        Kavels.Kavel kavel;
        try {
            kavel = Kavels.newRoom(level, name, size);
        } catch (IOException e) {
            context.getSource().sendFailure(Component.literal("Could not write " + name + ": " + e.getMessage()));
            return 0;
        }
        if (context.getSource().getEntity() instanceof ServerPlayer player) {
            BlockPos front = kavel.front();
            player.teleportTo(level, front.getX() + 0.5, front.getY(), front.getZ() + 0.5, 0, 15);
        }
        com.senne.imttech.structures.BuildingRules rules = com.senne.imttech.structures.BuildingRules.get(building);
        context.getSource().sendSystemMessage(Component.literal("New room " + name + " (" + size.getX() + "x" + size.getY() + "x"
                + size.getZ() + "). Build it, then /bw save " + name.replace("/", " ") + ".").withStyle(ChatFormatting.GREEN));
        if (rules != null && !rules.rooms().contains(room)) {
            context.getSource().sendSystemMessage(Component.literal("Add '" + room + "' to " + building + "/building.json to use it in the building.")
                    .withStyle(ChatFormatting.GRAY));
        }
        return 1;
    }

    // ---------------------------------------------------------------- het spawnblok (hoofdstuk 165a, stap 5)

    /** {@code /bw spawn}: een spawnblok in je hand (het staat in geen enkel tabblad). */
    private static int giveSpawnBlock(CommandContext<CommandSourceStack> context) {
        if (!(context.getSource().getEntity() instanceof ServerPlayer player)) {
            return 0;
        }
        player.getInventory().add(new net.minecraft.world.item.ItemStack(com.senne.imttech.registry.ModItems.SPAWN_BLOCK.get()));
        context.getSource().sendSystemMessage(Component.literal("Spawn block: place it where something should appear (it faces the way "
                + "you look), then right-click it to choose what.").withStyle(ChatFormatting.GREEN));
        return 1;
    }

    /** {@code /bw connector}: een connectorblok in je hand (het staat in geen enkel tabblad). */
    private static int giveConnector(CommandContext<CommandSourceStack> context) {
        if (!(context.getSource().getEntity() instanceof ServerPlayer player)) {
            return 0;
        }
        player.getInventory().add(new net.minecraft.world.item.ItemStack(com.senne.imttech.registry.ModItems.CONNECTOR_BLOCK.get()));
        context.getSource().sendSystemMessage(Component.literal("Connector: place it in a room, right-click it and list the rooms "
                + "that hang on it as 'room dx dy dz' (dx dy dz = from the connector to that room's entrance; negative is fine). "
                + "'next' sets where the next spine room starts.").withStyle(ChatFormatting.GREEN));
        return 1;
    }

    /** {@code /bw markers}: de oude markeringen (structure blocks met raven_soldier, raven_guard, raven_entry) worden spawnblokken. */
    private static int markers(CommandContext<CommandSourceStack> context) {
        int converted = SpawnBlocks.convertMarkers(context.getSource().getLevel());
        context.getSource().sendSystemMessage(Component.literal(converted + " marker(s) became spawn blocks. Use /bw save to keep them.")
                .withStyle(ChatFormatting.GREEN));
        return converted;
    }

    // ---------------------------------------------------------------- namen en groepen (hoofdstuk 165a, stap 3)

    /** Het blok waar de speler naar kijkt (tot 8 blokken ver), of null (met een melding). */
    private static @org.jetbrains.annotations.Nullable BlockPos lookedAt(CommandContext<CommandSourceStack> context) {
        if (!(context.getSource().getEntity() instanceof ServerPlayer player)) {
            return null;
        }
        net.minecraft.world.phys.HitResult hit = player.pick(8, 1, false);
        if (hit instanceof net.minecraft.world.phys.BlockHitResult block && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            return block.getBlockPos();
        }
        context.getSource().sendFailure(Component.literal("Look at a device first (at most 8 blocks away)."));
        return null;
    }

    /**
     * {@code /bw run <room> <command>}: een commando vanaf de hoek van een kamer, zodat {@code ~x ~y ~z} de plek in haar
     * bestand is (de hoek is 0 0 0). Zo bewerk je een kamer met fill, setblock, clone of /bw cable zonder de coördinaten
     * van het kavel te kennen, ook in een rij stappen zonder handen ({@code -Pauto}).
     */
    private static int runIn(CommandContext<CommandSourceStack> context) {
        Kavels.Kavel kavel = find(context, roomName(context));
        if (kavel == null) {
            return 0;
        }
        CommandSourceStack at = context.getSource().withPosition(net.minecraft.world.phys.Vec3.atLowerCornerOf(kavel.origin()))
                .withRotation(net.minecraft.world.phys.Vec2.ZERO);
        context.getSource().getServer().getCommands().performPrefixedCommand(at, StringArgumentType.getString(context, "command"));
        return 1;
    }

    /**
     * {@code /bw hang <plek> <x> <y> <item> [up]}: hang een item aan het Pegboard op die plek, met zijn gaatje linksonder op
     * (x, y) van dat paneel (0 tot 7). Een vuurwapen komt er leeg aan (alle onderdelen, geen magazijn), een lasergeweer
     * compleet zonder cel. Om een wapenkamer zonder handen te vullen; in het spel hang je ze gewoon zelf op.
     */
    private static int hang(CommandContext<CommandSourceStack> context, boolean up)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerLevel level = context.getSource().getLevel();
        BlockPos pos = net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(context, "pos");
        if (!(level.getBlockEntity(pos) instanceof com.senne.imttech.armory.PegboardBlockEntity board)) {
            context.getSource().sendFailure(Component.literal("No pegboard there."));
            return 0;
        }
        net.minecraft.resources.ResourceLocation id = net.minecraft.commands.arguments.ResourceLocationArgument.getId(context, "item");
        net.minecraft.world.item.Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        if (item == null) {
            context.getSource().sendFailure(Component.literal("No item called " + id + "."));
            return 0;
        }
        net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(item);
        com.senne.imttech.guns.FirearmType firearm = com.senne.imttech.guns.FirearmItem.typeOf(stack);
        com.senne.imttech.weapons.GunType laser = com.senne.imttech.weapons.LaserGunItem.typeOf(stack);
        if (firearm != null) {
            stack = com.senne.imttech.guns.FirearmItem.withParts(firearm, com.senne.imttech.guns.GunParts.classic(firearm));
        } else if (laser != null) {
            stack = com.senne.imttech.weapons.LaserGunItem.complete(laser, com.senne.imttech.guns.GunMaterial.STEEL);
        }
        if (!com.senne.imttech.armory.Pegboard.hangable(stack)) {
            context.getSource().sendFailure(Component.literal(id + " can't hang on a pegboard."));
            return 0;
        }
        net.minecraft.core.Direction wall = board.facing();
        com.senne.imttech.armory.Pegboard.Turn turn = up ? com.senne.imttech.armory.Pegboard.Turn.UP
                : com.senne.imttech.armory.Pegboard.Turn.LEFT;
        int u = com.senne.imttech.armory.Pegboard.column(pos, wall) * com.senne.imttech.armory.Pegboard.CELLS
                + com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "x");
        int v = pos.getY() * com.senne.imttech.armory.Pegboard.CELLS + com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "y");
        int[] size = com.senne.imttech.armory.Pegboard.size(stack, turn);
        if (!com.senne.imttech.armory.Pegboard.fits(level, pos, wall, u, v, size[0], size[1], null)) {
            context.getSource().sendFailure(Component.literal("It doesn't fit there (" + size[0] + " x " + size[1] + " holes)."));
            return 0;
        }
        board.add(stack, wall, u, v, turn, false);
        context.getSource().sendSystemMessage(Component.literal("Hung " + stack.getHoverName().getString()).withStyle(ChatFormatting.GREEN));
        return 1;
    }

    /**
     * {@code /bw program <kamer> <naam> <bestand>}: de code van programma {@code naam} van de kern op dat kavel wordt wat in
     * het bestand staat (een pad op deze computer); bestaat het nog niet, dan komt het erbij. Om zonder handen een programma
     * te veranderen; in het spel doe je dat gewoon in de app Logic. Een fout in de code: niets veranderd.
     */
    private static int program(CommandContext<CommandSourceStack> context) {
        Kavels.Kavel kavel = find(context, roomName(context));
        if (kavel == null) {
            return 0;
        }
        ServerLevel level = context.getSource().getLevel();
        com.senne.imttech.security.SecurityCoreBlockEntity core = null;
        for (BlockPos pos : BlockPos.betweenClosed(kavel.box().minX(), kavel.box().minY(), kavel.box().minZ(), kavel.box().maxX(),
                kavel.box().maxY(), kavel.box().maxZ())) {
            if (level.getBlockEntity(pos) instanceof com.senne.imttech.security.SecurityCoreBlockEntity found) {
                core = found;
                break;
            }
        }
        if (core == null) {
            context.getSource().sendFailure(Component.literal("No security core in " + kavel.name() + "."));
            return 0;
        }
        String name = StringArgumentType.getString(context, "name");
        String source;
        try {
            source = java.nio.file.Files.readString(java.nio.file.Path.of(StringArgumentType.getString(context, "file").strip()))
                    .replace("\r\n", "\n");
        } catch (IOException | RuntimeException e) {
            context.getSource().sendFailure(Component.literal("Can't read that file: " + e.getMessage()));
            return 0;
        }
        com.senne.imttech.logic.program.LogicProgram old = core.logic().program(name);
        com.senne.imttech.logic.program.ProgramKind kind = old != null ? old.kind() : com.senne.imttech.logic.program.ProgramKind.SERVER;
        List<com.senne.imttech.logic.program.LogicProgram> globals = core.logic().programs().stream()
                .filter(program -> program.graph().global()).toList();
        try {
            com.senne.imttech.logic.program.Script script = com.senne.imttech.logic.program.ScriptParser.parse(source, kind,
                    com.senne.imttech.logic.program.Library.of(globals, name));
            com.senne.imttech.logic.program.LogicGraph graph = com.senne.imttech.logic.program.GraphConverter.toGraph(script,
                    old != null ? old.graph() : null);
            core.logic().put(old != null ? old.name() : null,
                    new com.senne.imttech.logic.program.LogicProgram(name, old == null || old.enabled(), graph, source, kind));
        } catch (com.senne.imttech.logic.program.LogicException e) {
            context.getSource().sendFailure(Component.literal("Error in the code: " + e.describe()));
            return 0;
        }
        core.setChanged();
        context.getSource().sendSystemMessage(Component.literal("Program " + name + " saved in " + kavel.name()).withStyle(ChatFormatting.GREEN));
        ImtTech.LOGGER.info("[bouwwereld] programma {} in {} uit een bestand", name, kavel.name());
        return 1;
    }

    /**
     * {@code /bw cable <kind> <from> <to>}: kabel op elke plek tussen twee hoeken (een rechte lijn, of een blok), van niemand,
     * zoals een gebouw zijn kabels legt; {@code /bw cable clear <from> <to>} haalt elke soort kabel daar weg.
     */
    private static int cable(CommandContext<CommandSourceStack> context, @org.jetbrains.annotations.Nullable String kindName, boolean add) {
        com.senne.imttech.energy.CableKind kind = null;
        if (kindName != null) {
            try {
                kind = com.senne.imttech.energy.CableKind.valueOf(kindName.toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException e) {
                context.getSource().sendFailure(Component.literal("Unknown cable '" + kindName + "': power, network or poe."));
                return 0;
            }
        }
        BlockPos from = net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(context, "from");
        BlockPos to = net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(context, "to");
        BoundingBox box = BoundingBox.fromCorners(from, to);
        if ((long) box.getXSpan() * box.getYSpan() * box.getZSpan() > 4096) {
            context.getSource().sendFailure(Component.literal("At most 4096 spots at once."));
            return 0;
        }
        ServerLevel level = context.getSource().getLevel();
        int changed = 0;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (add) {
                changed += com.senne.imttech.energy.Cables.add(kind, level, pos) ? 1 : 0;
            } else {
                for (com.senne.imttech.energy.CableKind each : com.senne.imttech.energy.CableKind.values()) {
                    changed += com.senne.imttech.energy.Cables.remove(each, level, pos) ? 1 : 0;
                }
            }
        }
        int done = changed;
        context.getSource().sendSuccess(() -> Component.literal((add ? "Laid " : "Took away ") + done + " cable spot(s)."), false);
        return changed;
    }

    /**
     * Het argument voor een kamer: eerst het gebouw, dan de kamer ({@code /bw go raven_bunker servers}). {@code run} is wat er
     * gebeurt na de kamer zelf (of null), {@code tails} wat er nog achter kan komen.
     */
    @SafeVarargs
    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> inRoom(
            @org.jetbrains.annotations.Nullable com.mojang.brigadier.Command<CommandSourceStack> run,
            com.mojang.brigadier.builder.ArgumentBuilder<CommandSourceStack, ?>... tails) {
        com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> room =
                Commands.argument("room", StringArgumentType.word()).suggests(ROOMS_OF_BUILDING);
        if (run != null) {
            room.executes(run);
        }
        for (com.mojang.brigadier.builder.ArgumentBuilder<CommandSourceStack, ?> tail : tails) {
            room.then(tail);
        }
        return Commands.argument("building", StringArgumentType.word()).suggests(BUILDINGS).then(room);
    }

    /** De volle naam van de kamer uit {@code <building> <room>}: {@code gebouw/kamer}. */
    private static String roomName(CommandContext<CommandSourceStack> context) {
        String building = StringArgumentType.getString(context, "building");
        String room = StringArgumentType.getString(context, "room");
        // Een gebouw uit één stuk (end_lab, crashed_satellite) is één kamer met dezelfde naam.
        return building.equals(room) ? building : building + "/" + room;
    }

    /** {@code <width> <height> <depth>}. */
    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, Integer> sizes(
            com.mojang.brigadier.Command<CommandSourceStack> run) {
        var size = com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 64);
        return Commands.argument("width", size).then(Commands.argument("height", size)
                .then(Commands.argument("depth", size).executes(run)));
    }

    /** De kamer waar je in of vlak bij staat (voor {@code /bw resize} zonder kamernaam): na /bw go sta je er een paar voor. */
    private static Kavels.Kavel here(CommandContext<CommandSourceStack> context) {
        BlockPos at = BlockPos.containing(context.getSource().getPosition());
        Kavels.Kavel best = null;
        int closest = 9;
        for (Kavels.Kavel kavel : Kavels.get(context.getSource().getLevel()).all()) {
            BoundingBox box = kavel.box();
            // Alleen x en z: ook boven het dak telt.
            int dx = Math.max(0, Math.max(box.minX() - at.getX(), at.getX() - box.maxX()));
            int dz = Math.max(0, Math.max(box.minZ() - at.getZ(), at.getZ() - box.maxZ()));
            if (dx + dz < closest) {
                closest = dx + dz;
                best = kavel;
            }
        }
        if (best == null) {
            context.getSource().sendFailure(Component.literal("Stand in a room, or name it: /bw resize <room> <width> <height> <depth>"));
        }
        return best;
    }

    /** {@code /bw resize [room] <width> <height> <depth>}: een kamer groter of kleiner (zie Kavels.resizeRoom). */
    private static int resize(CommandContext<CommandSourceStack> context, Kavels.Kavel kavel) {
        if (kavel == null) {
            return 0;
        }
        Vec3i size = new Vec3i(com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "width"),
                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "height"),
                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "depth"));
        Vec3i was = kavel.size();
        try {
            Kavels.Kavel moved = Kavels.resizeRoom(context.getSource().getLevel(), kavel.name(), size);
            context.getSource().sendSystemMessage(Component.literal(kavel.name() + ": " + was.getX() + "x" + was.getY() + "x"
                    + was.getZ() + " is now " + size.getX() + "x" + size.getY() + "x" + size.getZ()
                    + " (it moved to the end of its street). Use /bw save to keep it.").withStyle(ChatFormatting.GREEN));
            if (context.getSource().getEntity() instanceof ServerPlayer) {
                go(context, moved.name());
            }
            return 1;
        } catch (IOException e) {
            context.getSource().sendFailure(Component.literal("Could not resize " + kavel.name() + ": " + e.getMessage()));
            return 0;
        }
    }

    /**
     * {@code /bw structurevoid}: een wisselknop voor alle kamers. Staat er ergens lucht op een kavel, dan wordt alle lucht
     * structure void (in het echte spel blijft daar dan het gesteente staan). Staat er geen lucht meer, dan wordt de structure
     * void weer lucht op precies de plekken waar het kamerbestand lucht heeft; structure void dat ook in het bestand "niet
     * in het bestand" is, blijft void. Zo hoeft het commando niets te onthouden (ook niet na een herstart), en komt er nooit
     * lucht bij die niet in het bestand stond. Bewaar (/bw save) niet tussen de twee keren: dan mist het bestand zijn lucht.
     */
    private static int structureVoid(CommandContext<CommandSourceStack> context) {
        ServerLevel level = context.getSource().getLevel();
        int flags = net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE;
        net.minecraft.world.level.block.state.BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        net.minecraft.world.level.block.state.BlockState nothing = net.minecraft.world.level.block.Blocks.STRUCTURE_VOID.defaultBlockState();
        boolean anyAir = false;
        for (Kavels.Kavel kavel : Kavels.get(level).all()) {
            BoundingBox box = kavel.box();
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (level.getBlockState(pos).isAir()) {
                    anyAir = true;
                    level.setBlock(pos, nothing, flags);
                }
            }
        }
        if (anyAir) {
            context.getSource().sendSystemMessage(Component.literal("Air became structure void. Run /bw structurevoid again to put the "
                    + "air back where the files have it. Do not /bw save in between.").withStyle(ChatFormatting.GREEN));
            return 1;
        }
        int back = 0;
        for (Kavels.Kavel kavel : Kavels.get(level).all()) {
            CompoundTag tag = KamerBestand.read(kavel.name());
            if (tag == null) {
                continue;
            }
            net.minecraft.nbt.ListTag palette = tag.getList("palette", net.minecraft.nbt.Tag.TAG_COMPOUND);
            net.minecraft.nbt.ListTag blocks = tag.getList("blocks", net.minecraft.nbt.Tag.TAG_COMPOUND);
            for (int i = 0; i < blocks.size(); i++) {
                CompoundTag block = blocks.getCompound(i);
                if (!"minecraft:air".equals(palette.getCompound(block.getInt("state")).getString("Name"))) {
                    continue;
                }
                net.minecraft.nbt.ListTag at = block.getList("pos", net.minecraft.nbt.Tag.TAG_INT);
                BlockPos pos = kavel.origin().offset(at.getInt(0), at.getInt(1), at.getInt(2));
                if (level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.STRUCTURE_VOID)) {
                    level.setBlock(pos, air, flags);
                    back++;
                }
            }
        }
        context.getSource().sendSystemMessage(Component.literal(back + " structure void blocks became air (where the files have air).")
                .withStyle(ChatFormatting.GREEN));
        return back;
    }

    /** {@code /bw gui}: het venster met alle commando's (alleen als dit spel ook het scherm heeft: de bouwwereld is één proces). */
    private static int gui(CommandContext<CommandSourceStack> context) {
        Runnable open = Bouwwereld.openGui;
        if (open == null) {
            context.getSource().sendFailure(Component.literal("The GUI only opens in the game window of the build world."));
            return 0;
        }
        open.run();
        return 1;
    }

    /** {@code /bw zone}: de zones van alle kernen zien (oranje kubussen), aan of uit. */
    private static int zone(CommandContext<CommandSourceStack> context) {
        Bouwwereld.showZones = !Bouwwereld.showZones;
        context.getSource().sendSystemMessage(Component.literal(Bouwwereld.showZones
                ? "Zones on: every core's zone as orange boxes. Use the Autoscan or /bw zone again to refresh or hide."
                : "Zones off.").withStyle(Bouwwereld.showZones ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
        return 1;
    }

    /** {@code /bw outline}: de omtrek van elke kamer (standaard aan). */
    private static int outline(CommandContext<CommandSourceStack> context) {
        Bouwwereld.outlines = !Bouwwereld.outlines;
        context.getSource().sendSystemMessage(Component.literal(Bouwwereld.outlines
                ? "Room outlines on: red = width, green = height, blue = depth." : "Room outlines off.")
                .withStyle(Bouwwereld.outlines ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
        return 1;
    }

    /** {@code /bw xray}: alle kabels door muren heen zien (standaard aan), een kabel in de lucht in het rood. */
    private static int xray(CommandContext<CommandSourceStack> context) {
        Bouwwereld.cableXray = !Bouwwereld.cableXray;
        context.getSource().sendSystemMessage(Component.literal(Bouwwereld.cableXray
                ? "Cable X-ray on: every cable through walls. Red = a cable in the air (it belongs in a wall, floor or ceiling)."
                : "Cable X-ray off.").withStyle(Bouwwereld.cableXray ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
        return 1;
    }

    /**
     * {@code /bw cables [room]}: elke kabel die niet in een muur, vloer of plafond zit (zie Bouwwereld.looseCable), per kamer,
     * met de plek in het kamerbestand (x y z vanaf de hoek). Ook in het log, voor het nakijken zonder handen.
     */
    private static int cables(CommandContext<CommandSourceStack> context, String room) {
        ServerLevel level = context.getSource().getLevel();
        List<Kavels.Kavel> plots = new java.util.ArrayList<>();
        if (room.isEmpty()) {
            plots.addAll(Kavels.get(level).all());
        } else if (room.endsWith("/")) {
            for (Kavels.Kavel kavel : Kavels.get(level).all()) {
                if (kavel.name().startsWith(room)) {
                    plots.add(kavel);
                }
            }
            if (plots.isEmpty()) {
                context.getSource().sendFailure(Component.literal("No rooms of '" + room.substring(0, room.length() - 1) + "'. See /bw list."));
                return 0;
            }
        } else {
            Kavels.Kavel one = Kavels.get(level).get(room);
            if (one == null) {
                context.getSource().sendFailure(Component.literal("No room called '" + room + "'. See /bw list."));
                return 0;
            }
            plots.add(one);
        }
        int total = 0;
        int rooms = 0;
        for (Kavels.Kavel kavel : plots) {
            net.minecraft.world.level.levelgen.structure.BoundingBox box = kavel.box();
            List<String> loose = new java.util.ArrayList<>();
            for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
                for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                    net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunk(cx, cz);
                    for (com.senne.imttech.energy.CableKind kind : com.senne.imttech.energy.CableKind.values()) {
                        com.senne.imttech.energy.Cables.in(kind, chunk).forEach(cell -> {
                            if (box.isInside(cell) && Bouwwereld.looseCable(level, cell)) {
                                BlockPos local = cell.subtract(kavel.origin());
                                loose.add(kind.name().toLowerCase(java.util.Locale.ROOT) + " " + local.getX() + " " + local.getY() + " "
                                        + local.getZ());
                            }
                        });
                    }
                }
            }
            if (loose.isEmpty()) {
                continue;
            }
            java.util.Collections.sort(loose);
            total += loose.size();
            rooms++;
            String list = String.join(", ", loose.subList(0, Math.min(12, loose.size()))) + (loose.size() > 12 ? ", ..." : "");
            com.senne.imttech.ImtTech.LOGGER.info("[bouwwereld] losse kabels in {}: {}", kavel.name(), loose);
            context.getSource().sendSystemMessage(Component.literal(kavel.name() + ": " + loose.size() + " loose").withStyle(ChatFormatting.RED)
                    .append(Component.literal("  " + list).withStyle(ChatFormatting.GRAY)));
        }
        com.senne.imttech.ImtTech.LOGGER.info("[bouwwereld] losse kabels: {} in {} kamers", total, rooms);
        context.getSource().sendSystemMessage(total == 0
                ? Component.literal("No loose cables: every cable is inside a wall, floor, ceiling or device.").withStyle(ChatFormatting.GREEN)
                : Component.literal(total + " loose cable spot(s) in " + rooms + " room(s).").withStyle(ChatFormatting.YELLOW));
        return total;
    }

    /**
     * {@code /bw name <name>}: een naam voor het apparaat waar je naar kijkt. Een lezer, codepaneel, knop of hendel draagt zijn
     * naam altijd in zijn blok; een poort, relais, brug, torentje, camera of speaker krijgt hem in zijn blok (zie
     * Networks.carry), zodat hij meegaat in het kamerbestand, ook op een kavel zonder kern.
     */
    private static int name(CommandContext<CommandSourceStack> context, String name) {
        BlockPos pos = lookedAt(context);
        return pos == null ? 0 : nameAt(context, pos, name);
    }

    /** {@code /bw nameat <pos> <name>}: hetzelfde voor het apparaat op die plek (voor het nakijken zonder handen). */
    private static int nameAt(CommandContext<CommandSourceStack> context, BlockPos pos, String name) {
        ServerLevel level = context.getSource().getLevel();
        String clean = name.strip();
        if (level.getBlockEntity(pos) instanceof com.senne.imttech.logic.InputDeviceBlockEntity input) {
            String cleaned = com.senne.imttech.logic.InputDeviceBlockEntity.cleanName(clean);
            if (cleaned.isEmpty()) {
                context.getSource().sendFailure(Component.literal("That name can't be used (no quotes, at most 24 characters)."));
                return 0;
            }
            input.setName(cleaned);
            context.getSource().sendSystemMessage(Component.literal("Named " + cleaned).withStyle(ChatFormatting.GREEN));
            return 1;
        }
        if (!com.senne.imttech.security.net.Networks.isBookDevice(level.getBlockState(pos))) {
            context.getSource().sendFailure(Component.literal("This block can't have a name in a network."));
            return 0;
        }
        String cleaned = com.senne.imttech.redstone.ImtRedstone.clean(clean, com.senne.imttech.redstone.DeviceNames.MAX_NAME, "");
        if (cleaned.isEmpty()) {
            context.getSource().sendFailure(Component.literal("That name can't be used."));
            return 0;
        }
        java.util.List<BlockPos> members = com.senne.imttech.security.net.Networks.members(level, pos);
        com.senne.imttech.security.net.Networks.carry(level, members, cleaned, null);
        if (com.senne.imttech.security.net.Networks.coreOf(level, pos) != null) {
            com.senne.imttech.security.net.Networks.rename(level, members, pos, cleaned);
        } else {
            com.senne.imttech.security.net.Networks.syncBlockName(level, pos, cleaned);
        }
        context.getSource().sendSystemMessage(Component.literal("Named " + cleaned
                + (members.size() > 1 ? " (" + members.size() + " blocks)" : "")).withStyle(ChatFormatting.GREEN));
        return 1;
    }

    /** {@code /bw group <group>}: het apparaat waar je naar kijkt in een groep van apparaten ("-" = geen groep). */
    private static int group(CommandContext<CommandSourceStack> context, String group) {
        BlockPos pos = lookedAt(context);
        return pos == null ? 0 : groupAt(context, pos, group);
    }

    /** {@code /bw groupat <pos> <group>}: hetzelfde voor het apparaat op die plek. */
    private static int groupAt(CommandContext<CommandSourceStack> context, BlockPos pos, String group) {
        ServerLevel level = context.getSource().getLevel();
        if (!com.senne.imttech.security.net.Networks.isBookDevice(level.getBlockState(pos))) {
            context.getSource().sendFailure(Component.literal("This block can't be in a device group."));
            return 0;
        }
        String clean = group.strip().equals("-") ? ""
                : com.senne.imttech.redstone.ImtRedstone.clean(group.strip(), com.senne.imttech.redstone.DeviceNames.MAX_NAME, "");
        java.util.List<BlockPos> members = com.senne.imttech.security.net.Networks.members(level, pos);
        com.senne.imttech.security.net.Networks.carry(level, members, null, clean);
        // Staat de kern op dit kavel, dan ook meteen in zijn boek (dan zie je het op de desktop).
        com.senne.imttech.security.SecurityCoreBlockEntity core = com.senne.imttech.security.net.Networks.coreOf(level, pos);
        com.senne.imttech.redstone.Relay entry = com.senne.imttech.security.net.Networks.entryOf(level, members);
        if (core != null && core.systemId() != null && entry != null) {
            com.senne.imttech.security.net.NetworkBooks books = com.senne.imttech.security.net.NetworkBooks.get(level.getServer());
            com.senne.imttech.security.net.NetworkBook book = books.bookOf(core.systemId());
            if (!clean.isEmpty() && !book.devices().hasGroup(clean)) {
                books.setTree(core.systemId(), book.devices().withGroup(clean, ""));
            }
            books.setGroup(core.systemId(), com.senne.imttech.security.net.DeviceKey.of(entry), clean);
        }
        context.getSource().sendSystemMessage(Component.literal(clean.isEmpty() ? "No group" : "In group " + clean)
                .withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static int test(CommandContext<CommandSourceStack> context, String building, String rooms) {
        List<String> wanted = new ArrayList<>();
        if (!rooms.isBlank()) {
            wanted.addAll(Arrays.asList(rooms.trim().split("[ ,]+")));
        }
        TestGebouw.Result result;
        try {
            result = TestGebouw.build(context.getSource().getLevel(), building, wanted);
        } catch (RuntimeException e) {
            ImtTech.LOGGER.error("[bouwwereld] /bw test {} mislukt", building, e);
            context.getSource().sendFailure(Component.literal("Test failed: " + e));
            return 0;
        }
        ImtTech.LOGGER.info("[bouwwereld] test: {} (sta op {})", result.message(), result.standAt());
        if (result.standAt() == null) {
            context.getSource().sendFailure(Component.literal(result.message()));
            return 0;
        }
        if (context.getSource().getEntity() instanceof ServerPlayer player) {
            BlockPos at = result.standAt();
            player.teleportTo(context.getSource().getLevel(), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, -45, 0);
        }
        context.getSource().sendSystemMessage(Component.literal(result.message()).withStyle(ChatFormatting.GREEN)
                .append(Component.literal("  (changes here are not saved; /bw test clear to remove it)").withStyle(ChatFormatting.GRAY)));
        return 1;
    }

    /** {@code /bw goto <room> [n]}: naar binnen in een kamer van de laatste testopbouw (een gebouw met een ruggengraat). */
    private static int gotoRoom(CommandContext<CommandSourceStack> context, String room, int index) {
        BlockPos at = TestGebouw.inside(context.getSource().getLevel(), room, index);
        if (at == null || !(context.getSource().getEntity() instanceof ServerPlayer player)) {
            context.getSource().sendFailure(Component.literal("No room '" + room + "' in the last test building."));
            return 0;
        }
        player.teleportTo(context.getSource().getLevel(), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180, 10);
        return 1;
    }

    private static int testClear(CommandContext<CommandSourceStack> context) {
        boolean cleared = TestGebouw.clear(context.getSource().getLevel());
        context.getSource().sendSystemMessage(Component.literal(cleared ? "Test site cleared." : "The test site is already empty."));
        return 1;
    }
}
