package com.senne.imttech.client.dev;

import com.senne.imttech.client.hud.HudStyle;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Alleen voor de showcase: twee programma's naast elkaar, zodat je ziet wat de robots doen. */
final class CodeScreen extends Screen {
    private static final int W = 160;
    private static final int H = 100;

    private final String[] titles;
    private final String[] codes;

    CodeScreen(String leftTitle, String leftCode, String rightTitle, String rightCode) {
        super(Component.literal("Programs"));
        titles = new String[] {leftTitle, rightTitle};
        codes = new String[] {leftCode, rightCode};
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int top = (height - H) / 2;
        for (int i = 0; i < 2; i++) {
            int x = width / 2 - W - 4 + i * (W + 8);
            g.fill(x, top, x + W, top + H, HudStyle.argb(230, 0x0E1822));
            HudStyle.brackets(g, x, top, x + W, top + H, 6, HudStyle.argb(255, HudStyle.CYAN));
            g.drawString(font, titles[i], x + 8, top + 8, HudStyle.argb(255, HudStyle.CYAN), false);
            int y = top + 26;
            for (String line : codes[i].split("\n")) {
                g.drawString(font, line, x + 8, y, HudStyle.argb(255, HudStyle.WHITE), false);
                y += 11;
            }
        }
    }
}
