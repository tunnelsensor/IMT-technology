package com.senne.imttech.client.os;

import com.senne.imttech.network.ConnectorSavePayload;
import com.senne.imttech.structures.Connectors;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Het scherm van een connectorblok (/bw connector): een tabel, één rij per kamer die eraan hangt, met elk onderdeel in een
 * eigen vakje:
 *
 * <pre>
 *  Room        Width Height Depth Entry
 *  [stairs   ] [0 ] [-9] [4 ] [1 ]  [x]
 *  [next     ] [0 ] [0 ] [12] [  ]  [x]
 *  [+ Add room]                      [Save] [Cancel]
 * </pre>
 * Width (x), Height (y) en Depth (z) zijn de afstand van dit blok tot de ingang van die kamer (het midden van haar noordkant); negatief mag, dan steken de
 * kamers in elkaar. Entry is de hoogte waarop je die kamer binnenkomt (leeg = 1). De kamer "next" is geen plek maar een
 * correctie: de volgende kamer van de ruggengraat komt op de gewone plek, en Width/Height/Depth schuiven haar daar vandaan. Er gaat gewoon tekst naar de server ("kamer dx dy dz [in]" per regel), die hem nakijkt.
 */
public class ConnectorScreen extends Screen {
    private static final int ROW = 22;
    private static final int W_ROOM = 120;
    private static final int W_NUM = 48;
    private static final int GAP = 4;

    private final BlockPos pos;
    /** De rijen: kamer, x, y, z, entry (alles als tekst, zoals het in de vakjes staat). */
    private final List<String[]> rows = new ArrayList<>();
    private final List<EditBox[]> boxes = new ArrayList<>();
    private int scroll;

    /** Welke kamers je kunt kiezen (de kamers van dit gebouw, en "next"). */
    private final List<String> rooms;
    /** Welke rij een kamer kiest (de lijst staat dan in beeld), of -1. */
    private int picking = -1;

    public ConnectorScreen(BlockPos pos, String text, List<String> rooms) {
        super(Component.literal("Connector"));
        this.pos = pos;
        this.rooms = List.copyOf(rooms);
        for (Connectors.Link link : Connectors.parse(text)) {
            rows.add(new String[] {link.room(), String.valueOf(link.offset().getX()), String.valueOf(link.offset().getY()),
                    String.valueOf(link.offset().getZ()), link.in() == 1 ? "" : String.valueOf(link.in())});
        }
        if (rows.isEmpty()) {
            rows.add(new String[] {"", "0", "0", "0", ""});
        }
    }

    private int tableWidth() {
        return W_ROOM + 4 * (W_NUM + GAP) + 20 + GAP;
    }

    private int left() {
        return (width - tableWidth()) / 2;
    }

    private static final String INTRO = "Each row is a room that hangs on this block. Width, Height and Depth = how far from this block to "
            + "that room's entrance (its north side, middle; width = x, height = y, depth = z). Negative is fine: the rooms then overlap. Entry = the height you walk in at "
            + "(empty = 1). The room 'next' is only a nudge: the next spine room still goes where the normal rule puts it, and Width/Height/Depth shift it from there.";

    /** De uitleg, afgebroken op de breedte van de tabel (anders loopt hij van het scherm). */
    private List<net.minecraft.util.FormattedCharSequence> intro() {
        return font.split(Component.literal(INTRO), Math.min(tableWidth(), width - 16));
    }

    /** Waar de kolomkoppen staan: onder de titel en de uitleg. */
    private int headerY() {
        return 22 + intro().size() * 10 + 4;
    }

    private int visibleRows() {
        return Math.max(1, (height - headerY() - 12 - 40) / ROW);
    }

    @Override
    protected void init() {
        clearWidgets();
        boxes.clear();
        if (picking >= 0) {
            initPicker();
            return;
        }
        scroll = Math.max(0, Math.min(scroll, rows.size() - visibleRows()));
        int left = left();
        int top = headerY() + 11;
        for (int i = scroll; i < rows.size() && i < scroll + visibleRows(); i++) {
            int index = i;
            String[] row = rows.get(i);
            int y = top + (i - scroll) * ROW;
            EditBox room = box(left, y, W_ROOM - 22, row[0], 40, "room", "[a-z0-9_]*");
            EditBox x = box(left + W_ROOM + GAP, y, W_NUM, row[1], 5, "0", "-?\\d*");
            EditBox yy = box(left + W_ROOM + GAP + (W_NUM + GAP), y, W_NUM, row[2], 5, "0", "-?\\d*");
            EditBox z = box(left + W_ROOM + GAP + 2 * (W_NUM + GAP), y, W_NUM, row[3], 5, "0", "-?\\d*");
            EditBox in = box(left + W_ROOM + GAP + 3 * (W_NUM + GAP), y, W_NUM, row[4], 4, "1", "\\d*");
            boxes.add(new EditBox[] {room, x, yy, z, in});
            addRenderableWidget(Button.builder(Component.literal("v"), button -> {
                remember();
                picking = index;
                rebuild();
            }).bounds(left + W_ROOM - 20, y, 20, 18).tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Choose a room from the list"))).build());
            addRenderableWidget(Button.builder(Component.literal("x"), button -> {
                remember();
                rows.remove(index);
                if (rows.isEmpty()) {
                    rows.add(new String[] {"", "0", "0", "0", ""});
                }
                rebuild();
            }).bounds(left + W_ROOM + GAP + 4 * (W_NUM + GAP), y, 20, 18).build());
        }
        int bottom = height - 30;
        addRenderableWidget(Button.builder(Component.literal("+ Add room"), button -> {
            if (rows.size() < Connectors.MAX_LINKS) {
                remember();
                rows.add(new String[] {"", "0", "0", "0", ""});
                scroll = Math.max(0, rows.size() - visibleRows());
                rebuild();
            }
        }).bounds(left, bottom, 90, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Save"), button -> save())
                .bounds(left + tableWidth() - 130, bottom, 62, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Cancel"), button -> onClose())
                .bounds(left + tableWidth() - 64, bottom, 64, 20).build());
        if (!boxes.isEmpty()) {
            setInitialFocus(boxes.getFirst()[0]);
        }
    }

    /** De lijst met kamers: een knop per kamer, in een raster; kiezen zet hem in het vakje van die rij. */
    private void initPicker() {
        int columns = 3;
        int buttonWidth = (tableWidth() - (columns - 1) * GAP) / columns;
        int per = Math.max(columns, ((height - 90) / 22) * columns);
        int left = left();
        for (int i = 0; i < rooms.size() && i < per; i++) {
            String room = rooms.get(i);
            addRenderableWidget(Button.builder(Component.literal(room), button -> {
                rows.get(picking)[0] = room;
                picking = -1;
                rebuild();
            }).bounds(left + (i % columns) * (buttonWidth + GAP), 40 + (i / columns) * 22, buttonWidth, 20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Back"), button -> {
            picking = -1;
            rebuild();
        }).bounds(left + tableWidth() - 64, height - 30, 64, 20).build());
    }

    private EditBox box(int x, int y, int w, String value, int max, String hint, String allowed) {
        EditBox box = new EditBox(font, x, y, w, 18, Component.literal(hint));
        box.setMaxLength(max);
        box.setFilter(text -> text.matches(allowed));
        box.setHint(Component.literal(hint).withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        box.setValue(value);
        addRenderableWidget(box);
        return box;
    }

    private void rebuild() {
        rebuildWidgets();
    }

    /** Wat in de vakjes staat terug in de rijen zetten (voor een knop die de rijen verandert). */
    private void remember() {
        for (int i = 0; i < boxes.size() && scroll + i < rows.size(); i++) {
            String[] row = rows.get(scroll + i);
            for (int k = 0; k < 5; k++) {
                row[k] = boxes.get(i)[k].getValue();
            }
        }
    }

    private void save() {
        remember();
        StringBuilder text = new StringBuilder();
        for (String[] row : rows) {
            if (row[0].isBlank()) {
                continue; // een lege rij is geen kamer
            }
            text.append(row[0]);
            for (int k = 1; k <= 3; k++) {
                text.append(' ').append(number(row[k]));
            }
            if (!row[4].isBlank() && !row[4].equals("1")) {
                text.append(' ').append(number(row[4]));
            }
            text.append('\n');
        }
        PacketDistributor.sendToServer(new ConnectorSavePayload(pos, text.toString()));
        onClose();
    }

    /** Een leeg of half vakje ("-") telt als 0. */
    private static String number(String text) {
        return text.isEmpty() || text.equals("-") ? "0" : text;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (picking < 0 && rows.size() > visibleRows()) {
            remember();
            scroll = Math.max(0, Math.min(rows.size() - visibleRows(), scroll - (int) Math.signum(dy)));
            rebuild();
            return true;
        }
        return super.mouseScrolled(mx, my, dx, dy);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int left = left();
        graphics.drawString(font, "Connector", left, 10, 0xFFFFFF);
        if (picking >= 0) {
            graphics.drawString(font, "Choose the room for row " + (picking + 1) + " (" + rooms.size() + " available)", left, 24, 0xFFFF55);
            return;
        }
        int y = 22;
        for (net.minecraft.util.FormattedCharSequence line : intro()) {
            graphics.drawString(font, line, left, y, 0xAAAAAA);
            y += 10;
        }
        int head = headerY();
        graphics.drawString(font, "Room", left + 2, head, 0xFFFF55);
        graphics.drawString(font, "Width", left + W_ROOM + GAP + 2, head, 0xFFFF55);
        graphics.drawString(font, "Height", left + W_ROOM + GAP + (W_NUM + GAP) + 2, head, 0xFFFF55);
        graphics.drawString(font, "Depth", left + W_ROOM + GAP + 2 * (W_NUM + GAP) + 2, head, 0xFFFF55);
        graphics.drawString(font, "Entry", left + W_ROOM + GAP + 3 * (W_NUM + GAP) + 2, head, 0xFFFF55);
        if (rows.size() > visibleRows()) {
            graphics.drawString(font, "Scroll for more (" + rows.size() + " rows)", left + 100, height - 24, 0x888888);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
