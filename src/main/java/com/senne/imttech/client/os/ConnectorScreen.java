package com.senne.imttech.client.os;

import com.senne.imttech.network.ConnectorSavePayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Het scherm van een connectorblok (/bw connector): een lijst met per regel {@code kamer dx dy dz [in]}. Dx dy dz is van het
 * blok tot de ingang van die kamer (het midden van haar noordkant); negatief mag, dan steken de kamers in elkaar. "next" is
 * waar de volgende kamer van de ruggengraat begint. Save stuurt de tekst naar de server, die hem nakijkt.
 */
public class ConnectorScreen extends Screen {
    private final BlockPos pos;
    private final String start;
    private MultiLineEditBox box;

    public ConnectorScreen(BlockPos pos, String text) {
        super(Component.literal("Connector"));
        this.pos = pos;
        this.start = text;
    }

    @Override
    protected void init() {
        int width = Math.min(360, this.width - 24);
        int left = (this.width - width) / 2;
        box = new MultiLineEditBox(font, left, 44, width, this.height - 100,
                Component.literal("stairs 0 -9 4"), Component.literal("Connections"));
        box.setValue(start);
        addRenderableWidget(box);
        setInitialFocus(box);
        addRenderableWidget(Button.builder(Component.literal("Save"), button -> save()).bounds(left + width - 160, this.height - 46, 78, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Cancel"), button -> onClose()).bounds(left + width - 78, this.height - 46, 78, 20).build());
    }

    private void save() {
        PacketDistributor.sendToServer(new ConnectorSavePayload(pos, box.getValue()));
        onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int left = (this.width - Math.min(360, this.width - 24)) / 2;
        graphics.drawString(font, "Connector: one room per line, 'room dx dy dz [entry height]'", left, 12, 0xFFFFFF);
        graphics.drawString(font, "dx dy dz = from this block to that room's entrance (negative is fine).", left, 24, 0xAAAAAA);
        graphics.drawString(font, "'next 0 0 5' = where the next room of the spine starts. Lines after # are notes.", left, 34 - 0, 0xAAAAAA);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
