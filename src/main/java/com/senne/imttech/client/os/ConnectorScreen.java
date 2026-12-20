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
 *  Room        X    Y    Z    Entry
 *  [stairs   ] [0 ] [-9] [4 ] [1 ]  [x]
 *  [next     ] [0 ] [0 ] [12] [  ]  [x]
 *  [+ Add room]                      [Save] [Cancel]
 * </pre>
 * X Y Z is de afstand van dit blok tot de ingang van die kamer (het midden van haar noordkant); negatief mag, dan steken de
 * kamers in elkaar. Entry is de hoogte waarop je die kamer binnenkomt (leeg = 1). De kamer "next" is waar de volgende kamer van
 * de ruggengraat begint. Er gaat gewoon tekst naar de server ("kamer dx dy dz [in]" per regel), die hem nakijkt.
 */
public class ConnectorScreen extends Screen {
    private static final int ROW = 22;
    private static final int W_ROOM = 120;
    private static final int W_NUM = 40;
    private static final int GAP = 4;

    private final BlockPos pos;
    /** De rijen: kamer, x, y, z, entry (alles als tekst, zoals het in de vakjes staat). */
    private final List<String[]> rows = new ArrayList<>();
    private final List<EditBox[]> boxes = new ArrayList<>();
    private int scroll;

    public ConnectorScreen(BlockPos pos, String text) {
        super(Component.literal("Connector"));
        this.pos = pos;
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

    private int visibleRows() {
        return Math.max(1, (height - 120) / ROW);
    }

    @Override
    protected void init() {
        clearWidgets();
        boxes.clear();
        scroll = Math.max(0, Math.min(scroll, rows.size() - visibleRows()));
        int left = left();
        int top = 62;
        for (int i = scroll; i < rows.size() && i < scroll + visibleRows(); i++) {
            int index = i;
            String[] row = rows.get(i);
            int y = top + (i - scroll) * ROW;
            EditBox room = box(left, y, W_ROOM, row[0], 40, "room", "[a-z0-9_]*");
            EditBox x = box(left + W_ROOM + GAP, y, W_NUM, row[1], 5, "0", "-?\\d*");
            EditBox yy = box(left + W_ROOM + GAP + (W_NUM + GAP), y, W_NUM, row[2], 5, "0", "-?\\d*");
            EditBox z = box(left + W_ROOM + GAP + 2 * (W_NUM + GAP), y, W_NUM, row[3], 5, "0", "-?\\d*");
            EditBox in = box(left + W_ROOM + GAP + 3 * (W_NUM + GAP), y, W_NUM, row[4], 4, "1", "\\d*");
            boxes.add(new EditBox[] {room, x, yy, z, in});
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
        if (rows.size() > visibleRows()) {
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
        graphics.drawString(font, "Each row is a room that hangs on this block. X Y Z = from this block to that room's entrance", left, 22, 0xAAAAAA);
        graphics.drawString(font, "(its north side, middle). Negative is fine: the rooms then overlap. Entry = height you walk in at (empty = 1).", left, 32, 0xAAAAAA);
        graphics.drawString(font, "Room 'next' = where the next room of the building's spine starts.", left, 42, 0xAAAAAA);
        graphics.drawString(font, "Room", left + 2, 53, 0xFFFF55);
        graphics.drawString(font, "X", left + W_ROOM + GAP + 2, 53, 0xFFFF55);
        graphics.drawString(font, "Y", left + W_ROOM + GAP + (W_NUM + GAP) + 2, 53, 0xFFFF55);
        graphics.drawString(font, "Z", left + W_ROOM + GAP + 2 * (W_NUM + GAP) + 2, 53, 0xFFFF55);
        graphics.drawString(font, "Entry", left + W_ROOM + GAP + 3 * (W_NUM + GAP) + 2, 53, 0xFFFF55);
        if (rows.size() > visibleRows()) {
            graphics.drawString(font, "Scroll for more (" + rows.size() + " rows)", left + 100, height - 24, 0x888888);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
