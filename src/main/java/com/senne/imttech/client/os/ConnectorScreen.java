package com.senne.imttech.client.os;

import com.senne.imttech.network.ConnectorSavePayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Het scherm van een connectorblok (/bw connector): drie vakjes X, Y, Z met de correctie op de standaardregel. */
public class ConnectorScreen extends Screen {
    private static final int BOX = 60;
    private static final int GAP = 6;
    private static final int WIDE = 3 * BOX + 2 * GAP;

    private final BlockPos pos;
    /** Wat in de vakjes staat (blijft bewaard als het venster van grootte verandert). */
    private final String[] values;
    private final EditBox[] boxes = new EditBox[3];

    public ConnectorScreen(BlockPos pos, BlockPos offset) {
        super(Component.literal("Connector"));
        this.pos = pos;
        this.values = new String[] {String.valueOf(offset.getX()), String.valueOf(offset.getY()), String.valueOf(offset.getZ())};
    }

    private int left() {
        return (width - WIDE) / 2;
    }

    private int top() {
        return height / 2 - 30;
    }

    @Override
    protected void init() {
        for (int i = 0; i < 3; i++) {
            int k = i;
            EditBox box = new EditBox(font, left() + i * (BOX + GAP), top() + 12, BOX, 18, Component.literal("XYZ".substring(i, i + 1)));
            box.setMaxLength(4);
            box.setFilter(text -> text.matches("-?\\d*"));
            box.setValue(values[i]);
            box.setResponder(text -> values[k] = text);
            boxes[i] = addRenderableWidget(box);
        }
        addRenderableWidget(Button.builder(Component.literal("Save"), button -> save())
                .bounds(left(), top() + 40, (WIDE - GAP) / 2, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Cancel"), button -> onClose())
                .bounds(left() + (WIDE + GAP) / 2, top() + 40, (WIDE - GAP) / 2, 20).build());
        setInitialFocus(boxes[0]);
    }

    private void save() {
        PacketDistributor.sendToServer(new ConnectorSavePayload(pos, new BlockPos(number(values[0]), number(values[1]), number(values[2]))));
        onClose();
    }

    /** Een leeg of half vakje ("-") telt als 0. */
    private static int number(String text) {
        return text.isEmpty() || text.equals("-") ? 0 : Integer.parseInt(text);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, "Connector", width / 2, top() - 30, 0xFFFFFF);
        graphics.drawCenteredString(font, "Offset of the next room from its normal place", width / 2, top() - 16, 0xAAAAAA);
        for (int i = 0; i < 3; i++) {
            graphics.drawString(font, "XYZ".substring(i, i + 1), left() + i * (BOX + GAP) + 2, top(), 0xFFFF55);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
