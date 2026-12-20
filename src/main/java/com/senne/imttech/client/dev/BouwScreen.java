package com.senne.imttech.client.dev;

import com.senne.imttech.bouwwereld.Bouwwereld;
import com.senne.imttech.bouwwereld.KamerBestand;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;

/**
 * Het venster van de bouwwereld ({@code /bw gui}): alle commando's van {@code /bw} als knoppen. Elke knop typt gewoon het
 * commando voor je (je ziet het antwoord onderaan), dus de slash-commando's blijven precies hetzelfde werken. Links kies je
 * het gebouw, daarna de kamer; rechts staat wat je ermee kunt doen.
 *
 * <p>Niet in dit venster (die hebben een plek of een bestand nodig): {@code /bw cable}, {@code /bw hang} en
 * {@code /bw program}; die typ je zelf.
 */
public final class BouwScreen extends Screen {
    private static final int ROW_H = 12;
    private static final int LIST_W = 112;

    /** Het laatste antwoord in de chat (voor onderaan het venster), en wanneer het kwam. */
    private static volatile String lastReply = "";
    private static volatile long lastReplyAt;

    private final List<String> buildings = new ArrayList<>();
    private Map<String, List<String>> catalog = Map.of();
    private int building = -1;
    private int room = -1;
    private int buildingScroll;
    private int roomScroll;
    private int top;
    private int listRows;

    private EditBox wBox;
    private EditBox hBox;
    private EditBox dBox;
    private EditBox newBuilding;
    private EditBox newRoom;
    private EditBox nameBox;
    private EditBox groupBox;
    private EditBox runBox;

    // Het tweede blad (Tools): goto, cable, hang en program.
    private final List<AbstractWidget> page1 = new ArrayList<>();
    private final List<AbstractWidget> page2 = new ArrayList<>();
    private final List<int[]> labelPos = new ArrayList<>();
    private final List<String> labelText = new ArrayList<>();
    private List<AbstractWidget> into = page1;
    private int page;
    private EditBox nBox;
    private EditBox fromBox;
    private EditBox toBox;
    private EditBox hangPos;
    private EditBox hangX;
    private EditBox hangY;
    private EditBox programName;
    private Button cableKindButton;
    private Button hangItemButton;
    private Button hangUpButton;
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

    @Override
    protected void init() {
        page1.clear();
        page2.clear();
        into = page1;
        catalog = KamerBestand.catalog();
        String keep = building >= 0 && building < buildings.size() ? buildings.get(building) : null;
        buildings.clear();
        buildings.addAll(catalog.keySet());
        building = keep == null ? -1 : buildings.indexOf(keep);
        top = 24;
        listRows = Math.max(4, (height - top - 40) / ROW_H);

        int x = 10 + LIST_W * 2 + 14;
        int w = Math.min(width - x - 8, 190);
        int y = top;
        // Wat je met de gekozen kamer kunt doen.
        int half = (w - 4) / 4;
        put(Button.builder(Component.literal("Go"), b -> go()).bounds(x, y, half, 16).build());
        put(Button.builder(Component.literal("Save"), b -> room("save")).bounds(x + half + 2, y, half, 16).build());
        put(Button.builder(Component.literal("Reset"), b -> room("reset")).bounds(x + 2 * (half + 2), y, half, 16).build());
        put(Button.builder(Component.literal("Cables"), b -> cables()).bounds(x + 3 * (half + 2), y, half, 16).build());
        y += 20;
        int cell = (w - 4 - 38) / 3;
        wBox = box(x, y, cell, "w");
        hBox = box(x + cell + 2, y, cell, "h");
        dBox = box(x + 2 * (cell + 2), y, cell, "d");
        put(Button.builder(Component.literal("Resize"), b -> resize()).bounds(x + 3 * (cell + 2), y - 1, 38, 18).build());
        y += 28;
        // Het hele gebouw.
        put(Button.builder(Component.literal("Save building"), b -> building("save")).bounds(x, y, w / 2 - 1, 16).build());
        put(Button.builder(Component.literal("Cables"), b -> buildingCables()).bounds(x + w / 2 + 1, y, w / 2 - 1, 16).build());
        y += 20;
        put(Button.builder(Component.literal("Test building"), b -> building("test")).bounds(x, y, w / 2 - 1, 16).build());
        put(Button.builder(Component.literal("Test clear"), b -> send("bw test clear")).bounds(x + w / 2 + 1, y, w / 2 - 1, 16).build());
        y += 28;
        // Een nieuwe kamer.
        newBuilding = box(x, y, w / 2 - 1, "building");
        newRoom = box(x + w / 2 + 1, y, w / 2 - 1, "room");
        y += 22;
        put(Button.builder(Component.literal("New room (size = w h d above)"), b -> newRoom()).bounds(x, y, w, 16).build());
        y += 20;
        // De maat van een nieuwe kamer komt uit dezelfde velden als Resize (w, h, d).
        // Een naam of groep voor het apparaat waar je naar kijkt.
        nameBox = box(x, y, w - 44, "name (device you look at)");
        put(Button.builder(Component.literal("Name"), b -> sendText("bw name ", nameBox)).bounds(x + w - 42, y - 1, 42, 18).build());
        y += 22;
        groupBox = box(x, y, w - 44, "group (- = none)");
        put(Button.builder(Component.literal("Group"), b -> sendText("bw group ", groupBox)).bounds(x + w - 42, y - 1, 42, 18).build());
        y += 22;
        runBox = box(x, y, w - 44, "command (from the room corner)");
        put(Button.builder(Component.literal("Run"), b -> runInRoom()).bounds(x + w - 42, y - 1, 42, 18).build());

        // Alles tegelijk, rechts naast de lijsten of eronder.
        int gx = x + w + 8;
        int gw = Math.min(width - gx - 8, 110);
        if (gw >= 70) {
            int gy = top;
            gy = global(gx, gy, gw, "Save all", "bw save all");
            gy = global(gx, gy, gw, "Reset all", "bw reset all");
            gy = global(gx, gy, gw, "Outline", "bw outline");
            gy = global(gx, gy, gw, "Zone", "bw zone");
            gy = global(gx, gy, gw, "X-ray", "bw xray");
            gy = global(gx, gy, gw, "Structure void", "bw structurevoid");
            gy = global(gx, gy, gw, "Spawn block", "bw spawn");
            gy = global(gx, gy, gw, "Markers", "bw markers");
            gy = global(gx, gy, gw, "All cables", "bw cables");
            put(Button.builder(Component.literal("Refresh list"), b -> rebuildWidgets()).bounds(gx, gy, gw, 16).build());
        }
        fillSelectionFields();
        into = page2;
        buildTools();
        into = page1;
        // Het wisselknopje tussen de twee bladen staat altijd boven.
        addRenderableWidget(Button.builder(Component.literal(page == 0 ? "Tools >" : "< Rooms"), b -> {
            page = 1 - page;
            rebuildWidgets();
        }).bounds(width - 70, 4, 62, 16).build());
        for (AbstractWidget widget : page1) {
            widget.visible = page == 0;
            widget.active = page == 0;
        }
        for (AbstractWidget widget : page2) {
            widget.visible = page == 1;
            widget.active = page == 1;
        }
    }

    private void label(int x, int y, String text) {
        labelPos.add(new int[] {x, y});
        labelText.add(text);
    }

    /** Het tweede blad: wat een plek, een bestand of een nummer nodig heeft. */
    private void buildTools() {
        labelPos.clear();
        labelText.clear();
        int x = 10;
        int w = Math.min(width - 20, 340);
        int y = top;
        // goto
        label(x, y - 11, "Go inside a room of the last test building (/bw goto)");
        nBox = box(x, y, 40, "n");
        put(Button.builder(Component.literal("Goto the chosen room"), b -> gotoRoom()).bounds(x + 44, y - 1, 150, 18).build());
        y += 34;
        // cable
        label(x, y - 11, "Cables between two corners (/bw cable). Look at a block, then press Look.");
        cableKindButton = put(Button.builder(Component.literal(CABLE_KINDS.get(cableKind)), b -> {
            cableKind = (cableKind + 1) % CABLE_KINDS.size();
            b.setMessage(Component.literal(CABLE_KINDS.get(cableKind)));
        }).bounds(x, y - 1, 54, 18).build());
        fromBox = box(x + 58, y, 90, "from x y z");
        put(Button.builder(Component.literal("Look"), b -> look(fromBox)).bounds(x + 150, y - 1, 36, 18).build());
        toBox = box(x + 190, y, 90, "to x y z");
        put(Button.builder(Component.literal("Look"), b -> look(toBox)).bounds(x + 282, y - 1, 36, 18).build());
        y += 22;
        put(Button.builder(Component.literal("Lay / clear the cable"), b -> cable()).bounds(x, y, 150, 16).build());
        y += 34;
        // hang
        label(x, y - 11, "Hang an item on a pegboard (/bw hang). Look at the pegboard, press Look.");
        hangPos = box(x, y, 90, "pegboard x y z");
        put(Button.builder(Component.literal("Look"), b -> look(hangPos)).bounds(x + 92, y - 1, 36, 18).build());
        hangX = box(x + 132, y, 28, "x");
        hangY = box(x + 162, y, 28, "y");
        hangUpButton = put(Button.builder(Component.literal(hangUp ? "up" : "left"), b -> {
            hangUp = !hangUp;
            b.setMessage(Component.literal(hangUp ? "up" : "left"));
        }).bounds(x + 194, y - 1, 40, 18).build());
        y += 22;
        loadHangItems();
        hangItemButton = put(Button.builder(Component.literal(hangItems.isEmpty() ? "(no items)" : hangItems.get(hangItem)), b -> {
            if (!hangItems.isEmpty()) {
                hangItem = (hangItem + 1) % hangItems.size();
                b.setMessage(Component.literal(hangItems.get(hangItem)));
            }
        }).bounds(x, y - 1, Math.min(w, 200), 18).build());
        put(Button.builder(Component.literal("Hang"), b -> hang()).bounds(x + Math.min(w, 200) + 4, y - 1, 50, 18).build());
        y += 34;
        // program
        label(x, y - 11, "Program for the core of the chosen room (/bw program); files in bouwwereld-programmas/");
        programName = box(x, y, 110, "program name");
        loadFiles();
        fileButton = put(Button.builder(Component.literal(fileLabel()), b -> {
            if (!files.isEmpty()) {
                file = (file + 1) % files.size();
                b.setMessage(Component.literal(fileLabel()));
            }
        }).bounds(x + 114, y - 1, 170, 18).build());
        put(Button.builder(Component.literal("Rescan"), b -> {
            loadFiles();
            fileButton.setMessage(Component.literal(fileLabel()));
        }).bounds(x + 288, y - 1, 50, 18).build());
        y += 22;
        put(Button.builder(Component.literal("Send program to the core"), b -> program()).bounds(x, y, 160, 16).build());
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
        send("bw cable " + kind + " " + fromBox.getValue().strip() + " " + toBox.getValue().strip());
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

    private int global(int x, int y, int w, String label, String command) {
        put(Button.builder(Component.literal(label), b -> send(command)).bounds(x, y, w, 16).build());
        return y + 20;
    }

    private <T extends AbstractWidget> T put(T widget) {
        addRenderableWidget(widget);
        into.add(widget);
        return widget;
    }

    private EditBox box(int x, int y, int w, String hint) {
        EditBox box = new EditBox(font, x, y, w, 16, Component.literal(hint));
        box.setHint(Component.literal(hint));
        box.setMaxLength(120);
        put(box);
        return box;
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

    private void fillSelectionFields() {
        if (newBuilding != null && newBuilding.getValue().isEmpty()) {
            newBuilding.setValue(buildingName());
        }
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
            say("Pick a building and a room first.");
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

    private void buildingCables() {
        if (buildingName().isEmpty()) {
            say("Pick a building first.");
        } else {
            send("bw cables " + buildingName());
        }
    }

    private void building(String verb) {
        if (buildingName().isEmpty()) {
            say("Pick a building first.");
        } else {
            send("bw " + verb + " " + buildingName());
        }
    }

    private String size() {
        return wBox.getValue().strip() + " " + hBox.getValue().strip() + " " + dBox.getValue().strip();
    }

    private boolean haveSize() {
        if (!size().matches("\\d+ \\d+ \\d+")) {
            say("Fill in w, h and d (whole numbers) first.");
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

    // ---------------------------------------------------------------- tekenen en klikken

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        g.drawString(font, "Build world", 10, 8, 0xFFFFD27F);
        String chosen = roomName().isEmpty() ? (buildingName().isEmpty() ? "nothing chosen" : buildingName()) : target();
        if (page == 1) {
            for (int i = 0; i < labelText.size(); i++) {
                g.drawString(font, font.plainSubstrByWidth(labelText.get(i), width - 20), labelPos.get(i)[0], labelPos.get(i)[1], 0xFFAAAAAA);
            }
            g.drawString(font, "Room: " + chosen, 100, 8, 0xFF7FD2FF);
        } else {
            g.drawString(font, "Building", 10, top - 11, 0xFFAAAAAA);
            g.drawString(font, "Room", 10 + LIST_W + 6, top - 11, 0xFFAAAAAA);
            list(g, 10, buildings, building, buildingScroll, mouseX, mouseY);
            list(g, 10 + LIST_W + 6, rooms(), room, roomScroll, mouseX, mouseY);
            int x = 10 + LIST_W * 2 + 14;
            g.drawString(font, chosen, x, top - 11, 0xFF7FD2FF);
        }
        String reply = lastReply;
        if (!reply.isEmpty() && System.currentTimeMillis() - lastReplyAt < 60_000) {
            g.drawString(font, font.plainSubstrByWidth(reply, width - 20), 10, height - 14, 0xFFB8FFB8);
        } else {
            g.drawString(font, "Every button types the /bw command for you. Esc closes.", 10, height - 14, 0xFF777777);
        }
    }

    private void list(GuiGraphics g, int x, List<String> items, int selected, int scroll, int mouseX, int mouseY) {
        g.fill(x - 1, top - 1, x + LIST_W + 1, top + listRows * ROW_H + 1, 0xFF303030);
        g.fill(x, top, x + LIST_W, top + listRows * ROW_H, 0xFF101010);
        for (int i = 0; i < listRows; i++) {
            int index = i + scroll;
            if (index >= items.size()) {
                break;
            }
            int y = top + i * ROW_H;
            boolean hover = mouseX >= x && mouseX < x + LIST_W && mouseY >= y && mouseY < y + ROW_H;
            if (index == selected) {
                g.fill(x, y, x + LIST_W, y + ROW_H, 0xFF2F5F8F);
            } else if (hover) {
                g.fill(x, y, x + LIST_W, y + ROW_H, 0xFF2A2A2A);
            }
            g.drawString(font, font.plainSubstrByWidth(items.get(index), LIST_W - 4), x + 3, y + 2, 0xFFFFFFFF);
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
        if (page == 1) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        int row = rowAt(mouseX, mouseY, 10);
        if (row >= 0 && row + buildingScroll < buildings.size()) {
            building = row + buildingScroll;
            room = -1;
            roomScroll = 0;
            newBuilding.setValue(buildingName());
            return true;
        }
        row = rowAt(mouseX, mouseY, 10 + LIST_W + 6);
        if (row >= 0 && row + roomScroll < rooms().size()) {
            room = row + roomScroll;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (page == 1) {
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
