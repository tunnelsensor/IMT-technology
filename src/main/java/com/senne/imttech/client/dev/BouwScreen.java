package com.senne.imttech.client.dev;

import com.senne.imttech.bouwwereld.Bouwwereld;
import com.senne.imttech.bouwwereld.KamerBestand;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;

/**
 * Het venster van de bouwwereld ({@code /bw gui}): alle commando's van {@code /bw} als knoppen. Elke knop typt gewoon het
 * commando voor je (je ziet het antwoord onderaan), dus de slash-commando's blijven precies hetzelfde werken.
 *
 * <p>Drie bladen, elk met een eigen kleur: <b>Rooms</b> (blauw: kies een gebouw en een kamer, en doe er iets mee),
 * <b>World</b> (groen: alles tegelijk, schakelaars, een nieuwe kamer, apparaten) en <b>Tools</b> (paars: goto, cable, hang,
 * program). Knoppen hebben een kleur naar wat ze doen: groen = veilig, blauw = ergens heen of iets starten, rood = maakt iets
 * ongedaan, grijs = bekijken; schakelaars zijn groen als ze aan staan. Elke knop en elk veld heeft een uitleg als je er met de
 * muis op staat.
 */
public final class BouwScreen extends Screen {
    private static final int ROW_H = 12;
    private static final int LIST_W = 96;

    private static final int SAFE = 0x2E7D32;
    private static final int GO = 0x1565C0;
    private static final int DANGER = 0xB71C1C;
    private static final int NEUTRAL = 0x455A64;
    private static final int OFF = 0x555555;
    private static final int ROOM_COLOUR = 0x42A5F5;
    private static final int WORLD_COLOUR = 0x66BB6A;
    private static final int TOOLS_COLOUR = 0xAB47BC;
    private static final int BUILDING_COLOUR = 0xFFB74D;

    /** Het laatste antwoord in de chat (voor onderaan het venster), en wanneer het kwam. */
    private static volatile String lastReply = "";
    private static volatile long lastReplyAt;

    /** Een knop met een eigen kleur (en een kleur die kan veranderen, voor een schakelaar). */
    private static final class ColourButton extends Button {
        private final IntSupplier colour;

        ColourButton(int x, int y, int w, int h, String label, IntSupplier colour, OnPress onPress) {
            super(x, y, w, h, Component.literal(label), onPress, DEFAULT_NARRATION);
            this.colour = colour;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            int base = colour.getAsInt();
            int shown = !active ? 0x333333 : isHoveredOrFocused() ? lighten(base) : base;
            g.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), 0xFF000000 | shown);
            g.renderOutline(getX(), getY(), getWidth(), getHeight(), isHoveredOrFocused() ? 0xFFFFFFFF : 0xFF000000 | shade(base, 2, 3));
            var font = Minecraft.getInstance().font;
            g.drawCenteredString(font, font.plainSubstrByWidth(getMessage().getString(), getWidth() - 4), getX() + getWidth() / 2,
                    getY() + (getHeight() - 8) / 2, active ? 0xFFFFFFFF : 0xFF888888);
        }

        private static int lighten(int rgb) {
            return (Math.min(255, ((rgb >> 16) & 255) + 40) << 16) | (Math.min(255, ((rgb >> 8) & 255) + 40) << 8) | Math.min(255, (rgb & 255) + 40);
        }
    }

    /** Een kleur donkerder: {@code rgb * top / bottom}. */
    private static int shade(int rgb, int top, int bottom) {
        return ((((rgb >> 16) & 255) * top / bottom) << 16) | ((((rgb >> 8) & 255) * top / bottom) << 8) | ((rgb & 255) * top / bottom);
    }

    /** Een kader met een titel om bij elkaar horende knoppen. */
    private record Panel(int x, int y, int w, int h, String title, int colour) {}

    private final List<String> buildings = new ArrayList<>();
    private Map<String, List<String>> catalog = Map.of();
    private int building = -1;
    private int room = -1;
    private int buildingScroll;
    private int roomScroll;
    private int top;
    private int listRows;
    private int page;

    private final List<List<AbstractWidget>> pages = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
    private final List<List<Panel>> panels = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());

    private EditBox wBox;
    private EditBox hBox;
    private EditBox dBox;
    private EditBox newBuilding;
    private EditBox newRoom;
    private EditBox nameBox;
    private EditBox groupBox;
    private EditBox runBox;
    private EditBox nBox;
    private EditBox fromBox;
    private EditBox toBox;
    private EditBox hangPos;
    private EditBox hangX;
    private EditBox hangY;
    private EditBox programName;
    private Button fileButton;
    private static final List<String> CABLE_KINDS = List.of("power", "network", "poe", "clear");
    private int cableKind;
    private final List<String> hangItems = new ArrayList<>();
    private int hangItem;
    private boolean hangUp;
    private final List<java.nio.file.Path> files = new ArrayList<>();
    private int file;

    public BouwScreen() {
        super(Component.literal("Build world"));
    }

    /** Het antwoord van het spel in de chat onthouden (aangemeld in BouwwereldClient). */
    public static void onChat(ClientChatReceivedEvent event) {
        if (Minecraft.getInstance().screen instanceof BouwScreen) {
            lastReply = event.getMessage().getString();
            lastReplyAt = System.currentTimeMillis();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---------------------------------------------------------------- opbouwen

    private <T extends AbstractWidget> T put(int onPage, T widget, String tip) {
        addRenderableWidget(widget);
        pages.get(onPage).add(widget);
        widget.setTooltip(Tooltip.create(Component.literal(tip)));
        return widget;
    }

    private ColourButton button(int onPage, int x, int y, int w, String label, int colour, String tip, Runnable action) {
        return put(onPage, new ColourButton(x, y, w, 18, label, () -> colour, b -> action.run()), tip);
    }

    private ColourButton toggle(int onPage, int x, int y, int w, String label, java.util.function.BooleanSupplier on, String command, String tip) {
        return put(onPage, new ColourButton(x, y, w, 18, label, () -> on.getAsBoolean() ? SAFE : OFF, b -> send(command)), tip);
    }

    private EditBox box(int onPage, int x, int y, int w, String hint, String tip) {
        EditBox box = new EditBox(font, x, y, w, 18, Component.literal(hint));
        box.setHint(Component.literal(hint).withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        box.setMaxLength(120);
        return put(onPage, box, tip);
    }

    private void panel(int onPage, int x, int y, int w, int h, String title, int colour) {
        panels.get(onPage).add(new Panel(x, y, w, h, title, colour));
    }

    @Override
    protected void init() {
        for (List<AbstractWidget> list : pages) {
            list.clear();
        }
        for (List<Panel> list : panels) {
            list.clear();
        }
        catalog = KamerBestand.catalog();
        String keep = building >= 0 && building < buildings.size() ? buildings.get(building) : null;
        buildings.clear();
        buildings.addAll(catalog.keySet());
        building = keep == null ? -1 : buildings.indexOf(keep);
        top = 50;
        listRows = Math.max(4, (height - top - 24) / ROW_H);

        // De drie tabbladen, bovenaan, elk in zijn eigen kleur (het gekozen blad is helder).
        String[] names = {"Rooms", "World", "Tools"};
        int[] colours = {ROOM_COLOUR, WORLD_COLOUR, TOOLS_COLOUR};
        String[] tips = {"Pick a building and a room, then go there, save, reset or resize it.",
                "Everything at once: save or reset all rooms, switches, new rooms, devices.",
                "Things that need a spot or a file: goto, cable, hang, program."};
        for (int i = 0; i < 3; i++) {
            int number = i;
            int colour = colours[i];
            ColourButton tab = new ColourButton(10 + i * 84, 8, 80, 20, names[i], () -> page == number ? colour : shade(colour, 1, 3),
                    b -> {
                        page = number;
                        updateVisible();
                    });
            tab.setTooltip(Tooltip.create(Component.literal(tips[i])));
            addRenderableWidget(tab);
        }
        buildRooms();
        buildWorld();
        buildTools();
        updateVisible();
    }

    private void updateVisible() {
        for (int i = 0; i < pages.size(); i++) {
            for (AbstractWidget widget : pages.get(i)) {
                widget.visible = i == page;
                widget.active = i == page;
            }
        }
    }

    /** Blad 1: kies een gebouw en een kamer, en wat je ermee doet. */
    private void buildRooms() {
        int x = 10 + LIST_W * 2 + 18;
        int w = Math.min(width - x - 10, 250);
        int y = top;
        panel(0, x - 4, y - 14, w + 8, 66, "ROOM", ROOM_COLOUR);
        int q = (w - 6) / 4;
        button(0, x, y, q, "Go", GO, "Teleport to the chosen room and close this window (/bw go).", this::go);
        button(0, x + q + 2, y, q, "Save", SAFE, "Write the room back to its file in the mod (/bw save). What is in the world becomes the file.",
                () -> room("save"));
        button(0, x + 2 * (q + 2), y, q, "Reset", DANGER, "Put the room back as its file is (/bw reset). Anything you did not save is gone!",
                () -> room("reset"));
        button(0, x + 3 * (q + 2), y, q, "Cables", NEUTRAL, "List every cable in the room that is not inside a wall, floor or ceiling (/bw cables).",
                this::cables);
        y += 24;
        int cell = (w - 6 - 50) / 3;
        wBox = box(0, x, y, cell, "w", "New width in blocks (1 to 64). Used by Resize here and by New room on the World page.");
        hBox = box(0, x + cell + 2, y, cell, "h", "New height in blocks (1 to 64).");
        dBox = box(0, x + 2 * (cell + 2), y, cell, "d", "New depth in blocks (1 to 64).");
        button(0, x + 3 * (cell + 2), y, 50, "Resize", GO, "Make the chosen room (or the one you stand in, if none is chosen) this big (/bw resize). "
                + "It moves to the end of its street. Save afterwards.", this::resize);

        y = top + 66;
        panel(0, x - 4, y - 14, w + 8, 88, "BUILDING", BUILDING_COLOUR);
        int h2 = (w - 2) / 2;
        button(0, x, y, h2, "Save building", SAFE, "Write every room of the chosen building back to its file (/bw save <building>).",
                () -> building("save"));
        button(0, x + h2 + 2, y, h2, "Reset building", DANGER, "Put every room of the chosen building back as its file is (/bw reset <building>). "
                + "Anything you did not save is gone!", () -> building("reset"));
        y += 22;
        button(0, x, y, h2, "Test building", GO, "Assemble the whole building on the test site and teleport there (/bw test).",
                () -> building("test"));
        button(0, x + h2 + 2, y, h2, "Test clear", NEUTRAL, "Empty the test site (/bw test clear).", () -> send("bw test clear"));
        y += 22;
        button(0, x, y, w, "Program (security core)", GO, "Open the security core of the chosen building: all its programs, with the devices "
                + "of every room. Closing the desktop saves the core into the building (/bw core).", this::core);
    }

    private void core() {
        if (buildingName().isEmpty()) {
            say("Pick a building on the Rooms page first.");
        } else {
            onClose();
            send("bw core " + buildingName());
        }
    }

    /** Blad 2: alles tegelijk, schakelaars, nieuwe kamer, apparaten. */
    private void buildWorld() {
        int x = 10;
        int col = Math.min((width - 30) / 2, 170);
        int x2 = x + col + 10;
        int y = top;
        panel(1, x - 4, y - 14, col + 8, 90, "ALL ROOMS", WORLD_COLOUR);
        button(1, x, y, col, "Save all", SAFE, "Write every room back to its file (/bw save all).", () -> send("bw save all"));
        y += 22;
        button(1, x, y, col, "Reset all", DANGER, "Put EVERY room back as its file is (/bw reset all). Anything you did not save is gone!",
                () -> send("bw reset all"));
        y += 22;
        button(1, x, y, col, "All cables", NEUTRAL, "List every loose cable in every room (/bw cables).", () -> send("bw cables"));
        y += 22;
        button(1, x, y, col, "Refresh lists", NEUTRAL, "Read the room files again (after /bw new or a file change).", this::rebuildWidgets);

        panel(1, x2 - 4, top - 14, col + 8, 90, "SWITCHES (green = on)", WORLD_COLOUR);
        int y2 = top;
        int half = (col - 2) / 2;
        toggle(1, x2, y2, half, "Outline", () -> Bouwwereld.outlines, "bw outline", "Show the outline of every room: red = width, green = height, blue = depth (/bw outline).");
        toggle(1, x2 + half + 2, y2, half, "Zones", () -> Bouwwereld.showZones, "bw zone", "Show the zone of every core as orange boxes (/bw zone).");
        y2 += 22;
        toggle(1, x2, y2, half, "X-ray", () -> Bouwwereld.cableXray, "bw xray", "See every cable through walls; a cable in the air is red (/bw xray).");
        button(1, x2 + half + 2, y2, half, "Void", NEUTRAL, "Toggle: all air becomes structure void, press again to put the air back where the files have it "
                + "(/bw structurevoid). Do not save in between!", () -> send("bw structurevoid"));
        y2 += 22;
        button(1, x2, y2, half, "Spawn block", GO, "Get a spawn block: a robot, drone, soldier or guard appears where you place it (/bw spawn).",
                () -> send("bw spawn"));
        button(1, x2 + half + 2, y2, half, "Markers", NEUTRAL, "Turn old soldier/guard markers into spawn blocks (/bw markers).", () -> send("bw markers"));

        y = top + 90;
        int full = col * 2 + 10;
        panel(1, x - 4, y - 14, full + 8, 44, "NEW ROOM (size = w h d from the Rooms page)", BUILDING_COLOUR);
        int third = (full - 4) / 3;
        newBuilding = box(1, x, y, third - 2, "building", "The building the new room belongs to (a new name makes a new building). Letters, digits and _.");
        newRoom = box(1, x + third, y, third - 2, "room", "The name of the new room. Letters, digits and _.");
        button(1, x + 2 * third, y, third, "New room", SAFE, "Make an empty room of the size w h d from the Rooms page (/bw new), and go there.", this::newRoom);

        y += 52;
        panel(1, x - 4, y - 14, full + 8, 44, "DEVICE YOU LOOK AT", GO);
        int boxW = col - 40;
        nameBox = box(1, x, y, boxW, "name", "A name for the relay, gate, turret, camera, reader... you look at (/bw name). It travels with the room file.");
        button(1, x + boxW + 2, y, 36, "Name", SAFE, "Give it this name (/bw name).", () -> sendText("bw name ", nameBox));
        groupBox = box(1, x2, y, boxW, "group (- = none)", "A device group for what you look at (/bw group); - takes it out of its group.");
        button(1, x2 + boxW + 2, y, 36, "Group", SAFE, "Put it in this group (/bw group).", () -> sendText("bw group ", groupBox));

        y += 52;
        panel(1, x - 4, y - 14, full + 8, 44, "COMMAND IN THE CHOSEN ROOM", NEUTRAL);
        runBox = box(1, x, y, full - 52, "fill ~1 ~1 ~1 ~3 ~3 ~3 air", "Any command, run from the corner of the chosen room: ~x ~y ~z are spots in its file (/bw run).");
        button(1, x + full - 50, y, 50, "Run", GO, "Run it (/bw run <building> <room> <command>).", this::runInRoom);
    }

    /** Blad 3: wat een plek, een bestand of een nummer nodig heeft. */
    private void buildTools() {
        int x = 10;
        int w = Math.min(width - 20, 340);
        int y = top;
        panel(2, x - 4, y - 14, w + 8, 44, "GOTO: INSIDE A ROOM OF THE TEST BUILDING", TOOLS_COLOUR);
        nBox = box(2, x, y, 40, "n", "Which one (1, 2, 3...) when the room is there more than once, like a corridor. Empty = the first.");
        button(2, x + 44, y, 150, "Goto the chosen room", GO, "Go inside the chosen room of the last /bw test building (/bw goto).", this::gotoRoom);

        y += 52;
        panel(2, x - 4, y - 14, w + 8, 66, "CABLE BETWEEN TWO CORNERS", TOOLS_COLOUR);
        put(2, new ColourButton(x, y, 60, 18, CABLE_KINDS.get(cableKind),
                () -> CABLE_KINDS.get(cableKind).equals("clear") ? DANGER : SAFE, b -> {
                    cableKind = (cableKind + 1) % CABLE_KINDS.size();
                    b.setMessage(Component.literal(CABLE_KINDS.get(cableKind)));
                }), "Click to choose: power, network, poe, or clear (takes away every cable).");
        fromBox = box(2, x + 64, y, 90, "from x y z", "The first corner. Type it, or look at a block before you open this window and press Look.");
        button(2, x + 156, y, 34, "Look", GO, "Fill in the block you looked at when you opened this window.", () -> look(fromBox));
        toBox = box(2, x + 194, y, 90, "to x y z", "The other corner.");
        button(2, x + 286, y, 34, "Look", GO, "Fill in the block you looked at when you opened this window.", () -> look(toBox));
        y += 24;
        button(2, x, y, 170, "Lay / clear the cable", SAFE, "Lay the chosen cable in every spot between the two corners (a line or a block), or take them away (/bw cable).",
                this::cable);

        y += 40;
        panel(2, x - 4, y - 14, w + 8, 66, "HANG AN ITEM ON A PEGBOARD", TOOLS_COLOUR);
        hangPos = box(2, x, y, 90, "pegboard x y z", "The pegboard block. Type it, or look at it before you open this window and press Look.");
        button(2, x + 92, y, 34, "Look", GO, "Fill in the block you looked at when you opened this window.", () -> look(hangPos));
        hangX = box(2, x + 130, y, 28, "x", "Hole across (0 to 7) of the item's bottom left corner on that panel.");
        hangY = box(2, x + 160, y, 28, "y", "Hole up (0 to 7) of the item's bottom left corner on that panel.");
        put(2, new ColourButton(x + 192, y, 44, 18, hangUp ? "up" : "left", () -> NEUTRAL, b -> {
            hangUp = !hangUp;
            b.setMessage(Component.literal(hangUp ? "up" : "left"));
        }), "Which way the item points: left (lying) or up (standing).");
        y += 24;
        loadHangItems();
        int itemW = Math.min(w - 54, 230);
        put(2, new ColourButton(x, y, itemW, 18, hangItems.isEmpty() ? "(no items)" : hangItems.get(hangItem), () -> NEUTRAL, b -> {
            if (!hangItems.isEmpty()) {
                hangItem = (hangItem + 1) % hangItems.size();
                b.setMessage(Component.literal(hangItems.get(hangItem)));
            }
        }), "Click to go through every item that can hang on a pegboard.");
        button(2, x + itemW + 4, y, 50, "Hang", SAFE, "Hang this item there (/bw hang). A firearm comes empty, a laser gun without a cell.", this::hang);

        y += 40;
        panel(2, x - 4, y - 14, w + 8, 66, "PROGRAM FOR THE CORE OF THE CHOSEN ROOM", TOOLS_COLOUR);
        programName = box(2, x, y, 110, "program name", "The name of the program on the core. A new name adds one; an existing name changes its code.");
        loadFiles();
        fileButton = put(2, new ColourButton(x + 114, y, 170, 18, fileLabel(), () -> NEUTRAL, b -> {
            if (!files.isEmpty()) {
                file = (file + 1) % files.size();
                b.setMessage(Component.literal(fileLabel()));
            }
        }), "Click to choose a file from bouwwereld-programmas/ (in the run-bouwwereld folder) with the code.");
        button(2, x + 288, y, 50, "Rescan", NEUTRAL, "Read the folder bouwwereld-programmas/ again.", () -> {
            loadFiles();
            fileButton.setMessage(Component.literal(fileLabel()));
        });
        y += 24;
        button(2, x, y, 170, "Send program to the core", SAFE, "Put the code of the file in that program on the core (/bw program). An error in the code changes nothing.",
                this::program);
    }

    private void loadHangItems() {
        hangItems.clear();
        for (net.minecraft.world.item.Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            net.minecraft.resources.ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
            if (!"imttech".equals(id.getNamespace())) {
                continue;
            }
            net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(item);
            if (com.senne.imttech.guns.FirearmItem.typeOf(stack) != null || com.senne.imttech.weapons.LaserGunItem.typeOf(stack) != null
                    || com.senne.imttech.armory.Pegboard.hangable(stack)) {
                hangItems.add(id.toString());
            }
        }
        java.util.Collections.sort(hangItems);
        hangItem = Math.min(hangItem, Math.max(0, hangItems.size() - 1));
    }

    private void loadFiles() {
        files.clear();
        java.nio.file.Path dir = java.nio.file.Paths.get("bouwwereld-programmas");
        try {
            java.nio.file.Files.createDirectories(dir);
            try (java.util.stream.Stream<java.nio.file.Path> list = java.nio.file.Files.list(dir)) {
                list.filter(java.nio.file.Files::isRegularFile).sorted().forEach(files::add);
            }
        } catch (java.io.IOException e) {
            say("Could not read bouwwereld-programmas: " + e.getMessage());
        }
        file = Math.min(file, Math.max(0, files.size() - 1));
    }

    private String fileLabel() {
        return files.isEmpty() ? "(put files in bouwwereld-programmas/)" : files.get(file).getFileName().toString();
    }

    // ---------------------------------------------------------------- wat je gekozen hebt

    private String buildingName() {
        return building >= 0 && building < buildings.size() ? buildings.get(building) : "";
    }

    private List<String> rooms() {
        List<String> rooms = new ArrayList<>();
        for (String full : catalog.getOrDefault(buildingName(), List.of())) {
            rooms.add(full.contains("/") ? full.substring(full.indexOf('/') + 1) : full);
        }
        return rooms;
    }

    private String roomName() {
        List<String> rooms = rooms();
        return room >= 0 && room < rooms.size() ? rooms.get(room) : "";
    }

    /** De naam van de gekozen kamer zoals de commando's hem willen: {@code gebouw kamer}. */
    private String target() {
        return buildingName() + " " + roomName();
    }

    // ---------------------------------------------------------------- de knoppen

    private void send(String command) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            lastReply = "";
            mc.player.connection.sendCommand(command);
        }
    }

    private void sendText(String command, EditBox box) {
        if (!box.getValue().isBlank()) {
            send(command + box.getValue().strip());
        }
    }

    private boolean haveRoom() {
        if (roomName().isEmpty()) {
            say("Pick a building and a room on the Rooms page first.");
            return false;
        }
        return true;
    }

    private void say(String text) {
        lastReply = text;
        lastReplyAt = System.currentTimeMillis();
    }

    private void go() {
        if (haveRoom()) {
            send("bw go " + target());
            onClose();
        }
    }

    private void room(String verb) {
        if (haveRoom()) {
            send("bw " + verb + " " + target());
        }
    }

    private void cables() {
        if (haveRoom()) {
            send("bw cables " + target());
        }
    }

    private void building(String verb) {
        if (buildingName().isEmpty()) {
            say("Pick a building on the Rooms page first.");
        } else {
            send("bw " + verb + " " + buildingName());
        }
    }

    private String size() {
        return wBox.getValue().strip() + " " + hBox.getValue().strip() + " " + dBox.getValue().strip();
    }

    private boolean haveSize() {
        if (!size().matches("\\d+ \\d+ \\d+")) {
            say("Fill in w, h and d (whole numbers) on the Rooms page first.");
            return false;
        }
        return true;
    }

    /** Resize: de gekozen kamer, of (zonder keuze) de kamer waar je in staat. */
    private void resize() {
        if (haveSize()) {
            send("bw resize " + (roomName().isEmpty() ? "" : target() + " ") + size());
        }
    }

    private void newRoom() {
        String b = newBuilding.getValue().strip().toLowerCase(java.util.Locale.ROOT);
        String r = newRoom.getValue().strip().toLowerCase(java.util.Locale.ROOT);
        if (b.isEmpty() || r.isEmpty()) {
            say("Fill in a building and a room name.");
        } else if (haveSize()) {
            send("bw new " + b + " " + r + " " + size());
        }
    }

    private void runInRoom() {
        if (haveRoom() && !runBox.getValue().isBlank()) {
            send("bw run " + target() + " " + runBox.getValue().strip());
        }
    }

    /** Het blok waar je naar keek voor je het venster opende, in het veld ({@code x y z}). */
    private void look(EditBox box) {
        net.minecraft.world.phys.HitResult hit = Minecraft.getInstance().hitResult;
        if (hit instanceof net.minecraft.world.phys.BlockHitResult block && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            net.minecraft.core.BlockPos pos = block.getBlockPos();
            box.setValue(pos.getX() + " " + pos.getY() + " " + pos.getZ());
        } else {
            say("You were not looking at a block.");
        }
    }

    private static boolean isPos(String text) {
        return text.strip().matches("-?\\d+ -?\\d+ -?\\d+");
    }

    private void gotoRoom() {
        if (!haveRoom()) {
            return;
        }
        String n = nBox.getValue().strip();
        send("bw goto " + roomName() + (n.matches("\\d+") ? " " + n : ""));
    }

    private void cable() {
        if (!isPos(fromBox.getValue()) || !isPos(toBox.getValue())) {
            say("Fill in both corners (press Look at each block).");
            return;
        }
        String kind = CABLE_KINDS.get(cableKind);
        String corners = fromBox.getValue().strip() + " " + toBox.getValue().strip();
        send(kind.equals("clear") ? "bw cable clear " + corners : "bw cable " + kind + " " + corners);
    }

    private void hang() {
        if (!isPos(hangPos.getValue()) || !hangX.getValue().strip().matches("[0-7]") || !hangY.getValue().strip().matches("[0-7]")
                || hangItems.isEmpty()) {
            say("Fill in the pegboard (Look), x and y (0 to 7) and an item.");
            return;
        }
        send("bw hang " + hangPos.getValue().strip() + " " + hangX.getValue().strip() + " " + hangY.getValue().strip() + " "
                + hangItems.get(hangItem) + (hangUp ? " up" : ""));
    }

    private void program() {
        if (!haveRoom()) {
            return;
        }
        if (programName.getValue().isBlank() || files.isEmpty()) {
            say("Fill in a program name and choose a file.");
            return;
        }
        send("bw program " + target() + " \"" + programName.getValue().strip().replace("\"", "") + "\" "
                + files.get(file).toAbsolutePath());
    }

    // ---------------------------------------------------------------- tekenen en klikken

    /** De kaders en lijsten komen op de achtergrond, onder de knoppen (de achtergrond mag maar één keer per beeld). */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        for (Panel panel : panels.get(page)) {
            g.fill(panel.x, panel.y, panel.x + panel.w, panel.y + panel.h, 0x66000000 | shade(panel.colour, 1, 3));
            g.renderOutline(panel.x, panel.y, panel.w, panel.h, 0xFF000000 | panel.colour);
            g.drawString(font, panel.title, panel.x + 4, panel.y + 3, 0xFF000000 | panel.colour);
        }
        String chosen = roomName().isEmpty() ? (buildingName().isEmpty() ? "nothing chosen yet" : buildingName()) : target();
        g.drawString(font, "Chosen: " + chosen, 10 + 3 * 84 + 8, 14, 0xFF7FD2FF);
        if (page == 0) {
            g.drawString(font, "Building", 10, top - 12, 0xFF000000 | BUILDING_COLOUR);
            g.drawString(font, "Room", 10 + LIST_W + 6, top - 12, 0xFF000000 | ROOM_COLOUR);
            list(g, 10, buildings, building, buildingScroll, mouseX, mouseY, BUILDING_COLOUR);
            list(g, 10 + LIST_W + 6, rooms(), room, roomScroll, mouseX, mouseY, ROOM_COLOUR);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        String reply = lastReply;
        if (!reply.isEmpty() && System.currentTimeMillis() - lastReplyAt < 60_000) {
            g.fill(0, height - 16, width, height, 0xCC103010);
            g.drawString(font, font.plainSubstrByWidth(reply, width - 20), 10, height - 12, 0xFFB8FFB8);
        } else {
            g.drawString(font, "Every button types the /bw command for you. Hover a button for what it does. Esc closes.", 10, height - 12, 0xFF777777);
        }
    }

    private void list(GuiGraphics g, int x, List<String> items, int selected, int scroll, int mouseX, int mouseY, int colour) {
        g.fill(x - 1, top - 1, x + LIST_W + 1, top + listRows * ROW_H + 1, 0xFF000000 | colour);
        g.fill(x, top, x + LIST_W, top + listRows * ROW_H, 0xFF101010);
        for (int i = 0; i < listRows; i++) {
            int index = i + scroll;
            if (index >= items.size()) {
                break;
            }
            int y = top + i * ROW_H;
            boolean hover = mouseX >= x && mouseX < x + LIST_W && mouseY >= y && mouseY < y + ROW_H;
            if (index == selected) {
                g.fill(x, y, x + LIST_W, y + ROW_H, 0xFF000000 | shade(colour, 2, 3));
            } else if (hover) {
                g.fill(x, y, x + LIST_W, y + ROW_H, 0xFF2A2A2A);
            }
            g.drawString(font, font.plainSubstrByWidth(items.get(index), LIST_W - 4), x + 3, y + 2, index == selected ? 0xFFFFFFFF : 0xFFCCCCCC);
        }
        if (items.size() > listRows) {
            g.drawString(font, "scroll", x + LIST_W - 30, top + listRows * ROW_H + 2, 0xFF666666);
        }
    }

    private int rowAt(double mouseX, double mouseY, int x) {
        if (mouseX < x || mouseX >= x + LIST_W || mouseY < top || mouseY >= top + listRows * ROW_H) {
            return -1;
        }
        return (int) ((mouseY - top) / ROW_H);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (page == 0) {
            int row = rowAt(mouseX, mouseY, 10);
            if (row >= 0 && row + buildingScroll < buildings.size()) {
                building = row + buildingScroll;
                room = -1;
                roomScroll = 0;
                if (newBuilding != null) {
                    newBuilding.setValue(buildingName());
                }
                return true;
            }
            row = rowAt(mouseX, mouseY, 10 + LIST_W + 6);
            if (row >= 0 && row + roomScroll < rooms().size()) {
                room = row + roomScroll;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (page != 0) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        int step = scrollY > 0 ? -1 : 1;
        if (mouseX < 10 + LIST_W + 3) {
            buildingScroll = Math.max(0, Math.min(Math.max(0, buildings.size() - listRows), buildingScroll + step));
            return true;
        }
        if (mouseX < 10 + LIST_W * 2 + 9) {
            roomScroll = Math.max(0, Math.min(Math.max(0, rooms().size() - listRows), roomScroll + step));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** Opent het venster (voor {@code /bw gui}); de kant van het scherm zet dit in {@link Bouwwereld#openGui}. */
    public static void open() {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> mc.setScreen(new BouwScreen()));
    }
}
