package com.senne.imttech.client.hud;

import com.senne.imttech.network.ImtMessagePayload;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * Hoe I.M.T eruitziet: de kleuren en de paar tekenhulpjes die overal terugkomen.
 *
 * Alles wordt getekend met rechthoekjes (fill) en tekst, dus er zijn geen plaatjes nodig.
 * Kleuren staan hier zonder doorzichtigheid (RGB); met {@link #argb} plak je er een
 * doorzichtigheid voor, want Minecraft wil 0xAARRGGBB.
 *
 * Ook de schermen (het G-menu, de navigatie, de relaislijst...) tekenen hiermee, zodat de
 * hele mod dezelfde look heeft.
 */
public final class HudStyle {
    private HudStyle() {}

    // ---------------------------------------------------------------- Kleuren (zonder alpha)
    public static final int CYAN = 0x3FD8FF;
    public static final int WHITE = 0xE8FBFF;
    public static final int ORANGE = 0xFFA93F;
    public static final int RED = 0xFF4545;
    public static final int GREEN = 0x5CFF9D;
    /** Paars: alles van de spionagedrone. */
    public static final int PURPLE = 0xD02BFF;

    /** Een kleur met doorzichtigheid: 0 = onzichtbaar, 255 = helemaal dicht. */
    public static int argb(int alpha, int rgb) {
        return (Mth.clamp(alpha, 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    /**
     * De achtergrond achter een I.M.T-scherm: een lichte verduistering in plaats van de
     * wazige achtergrond van Minecraft. De wereld blijft scherp, zodat je bijvoorbeeld het
     * hologram van de holotafel ziet veranderen terwijl je in het scherm klikt.
     */
    public static void dim(GuiGraphics g, int width, int height) {
        g.fill(0, 0, width, height, argb(70, 0x000814));
    }

    /** Een muispijl, pixel voor pixel: # is de donkere rand, o het witte binnenste. De punt zit linksboven. */
    private static final String[] CURSOR = {
            "#",
            "##",
            "#o#",
            "#oo#",
            "#ooo#",
            "#oooo#",
            "#ooooo#",
            "#oooooo#",
            "#oooo###",
            "#o#o#",
            "## #o#",
            "    ##",
    };

    /**
     * Een muispijl met zijn punt op ({@code x}, {@code y}), voor een scherm dat zichzelf speelt (hoofdstuk 168: How it
     * works). {@code pressed}: de knop is ingedrukt (dan is het binnenste cyaan).
     */
    public static void cursor(GuiGraphics g, float x, float y, boolean pressed) {
        g.pose().pushPose();
        g.pose().translate(x, y, 200);
        int edge = argb(255, 0x0B0F12);
        int inside = argb(255, pressed ? CYAN : WHITE);
        for (int row = 0; row < CURSOR.length; row++) {
            String line = CURSOR[row];
            for (int col = 0; col < line.length(); col++) {
                char c = line.charAt(col);
                if (c != ' ') {
                    g.fill(col, row, col + 1, row + 1, c == '#' ? edge : inside);
                }
            }
        }
        g.pose().popPose();
    }

    /** Vier L-vormige hoekjes (zoals een camera-zoeker). */
    public static void brackets(GuiGraphics g, int x0, int y0, int x1, int y1, int len, int color) {
        len = Math.min(len, Math.min((x1 - x0) / 2, (y1 - y0) / 2));
        // linksboven
        g.fill(x0, y0, x0 + len, y0 + 1, color);
        g.fill(x0, y0, x0 + 1, y0 + len, color);
        // rechtsboven
        g.fill(x1 - len, y0, x1, y0 + 1, color);
        g.fill(x1 - 1, y0, x1, y0 + len, color);
        // linksonder
        g.fill(x0, y1 - 1, x0 + len, y1, color);
        g.fill(x0, y1 - len, x0 + 1, y1, color);
        // rechtsonder
        g.fill(x1 - len, y1 - 1, x1, y1, color);
        g.fill(x1 - 1, y1 - len, x1, y1, color);
    }

    /** Een balkje dat voor een deel gevuld is (fraction 0.0 - 1.0). */
    public static void bar(GuiGraphics g, int x, int y, int width, int height, float fraction, int rgb) {
        fraction = Mth.clamp(fraction, 0.0f, 1.0f);
        g.fill(x, y, x + width, y + height, argb(60, rgb));
        g.fill(x, y, x + Math.round(width * fraction), y + height, argb(230, rgb));
    }

    /** Kleine, gecentreerde tekst (75% van normaal). */
    public static void smallText(GuiGraphics g, Font font, String text, int centerX, int y, int color) {
        g.pose().pushPose();
        g.pose().translate(centerX, y, 0.0f);
        g.pose().scale(0.75f, 0.75f, 1.0f);
        g.drawString(font, text, -font.width(text) / 2, 0, color, true);
        g.pose().popPose();
    }

    /**
     * Gecentreerde tekst die op meerdere regels mag, zodat een lange uitleg niet buiten het
     * paneel loopt. Geeft de y terug onder de laatste regel.
     */
    public static int wrappedCentered(GuiGraphics g, Font font, Component text, int centerX, int y,
                                      int maxWidth, int color) {
        for (FormattedCharSequence line : font.split(text, maxWidth)) {
            g.drawString(font, line, centerX - font.width(line) / 2, y, color, true);
            y += 10;
        }
        return y;
    }

    /** Kleur die bij een soort melding hoort. */
    public static int colorFor(ImtMessagePayload.Level level) {
        return switch (level) {
            case BOOT, INFO, SETTING -> CYAN;
            case WARNING -> ORANGE;
            case ALERT -> RED;
            case COMMS -> GREEN;
        };
    }
}
