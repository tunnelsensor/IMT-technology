package com.senne.imttech.client.os;

import com.senne.imttech.client.hud.HudStyle;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/**
 * Hoofdstuk 149: het vakje waar je het IP en het wachtwoord van de andere kern typt om hem in deze op te nemen (Settings >
 * Merge). Het antwoord van de server (gelukt, of waarom niet) staat daarna in het meldingsbalkje van de desktop.
 */
public final class MergeCoresScreen extends Screen {
    private final SecurityOsScreen parent;
    private EditBox ipBox;
    private EditBox passwordBox;

    MergeCoresScreen(SecurityOsScreen parent) {
        super(Component.literal("Merge cores"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int x = width / 2 - 80;
        int y = height / 2 - 20;
        ipBox = new EditBox(font, x, y, 160, 16, Component.literal("IP"));
        ipBox.setMaxLength(com.senne.imttech.security.net.IpAddresses.MAX_LENGTH);
        ipBox.setHint(Component.literal("IP of the other core"));
        addRenderableWidget(ipBox);
        passwordBox = new EditBox(font, x, y + 22, 160, 16, Component.literal("Password"));
        passwordBox.setMaxLength(8);
        passwordBox.setHint(Component.literal("Password of the other core"));
        addRenderableWidget(passwordBox);
        addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose()).bounds(x, y + 46, 78, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Merge"), b -> submit()).bounds(x + 82, y + 46, 78, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Unmerge all cores merged into this one"), b -> {
            parent.send("core_unmerge", new CompoundTag());
            onClose();
        }).bounds(x - 20, y + 70, 200, 18).build());
        setInitialFocus(ipBox);
    }

    private void submit() {
        if (ipBox.getValue().isBlank() || passwordBox.getValue().isEmpty()) {
            return;
        }
        CompoundTag args = new CompoundTag();
        args.putString("ip", ipBox.getValue().strip());
        args.putString("pw", passwordBox.getValue());
        parent.send("core_merge", args);
        onClose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        int y = height / 2 - 20;
        g.drawCenteredString(font, "Merge another core into this one", width / 2, y - 34, HudStyle.argb(255, HudStyle.CYAN));
        g.drawCenteredString(font, "Same owner, and the zones must touch.", width / 2, y - 22, HudStyle.argb(255, 0x8A9BA0));
        g.drawCenteredString(font, "From then on: one IP and password (this core's).", width / 2, y - 11, HudStyle.argb(255, 0x8A9BA0));
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
