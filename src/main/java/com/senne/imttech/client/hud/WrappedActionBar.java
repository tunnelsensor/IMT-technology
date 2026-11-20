package com.senne.imttech.client.hud;

import com.senne.imttech.mixin.GuiOverlayAccessor;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * Een melding in de actiebalk die te breed is voor je scherm, over meer regels (hoofdstuk 139, jouw wens: "de message
 * '... the protected zone of tunnelsensor ...' komt een deel uit beeld, zorg dat hier een enter tussen zit").
 *
 * De actiebalk is de ene regel tekst net boven je werkbalk. Minecraft tekent die altijd op één regel, gecentreerd: is de
 * tekst breder dan je scherm, dan valt hij er links en rechts af. Dat hangt af van je scherm: op 1080p met GUI-schaal 4
 * is je scherm 480 pixels breed, goed voor zo'n 80 letters.
 *
 * Wat we doen: net voor Minecraft de actiebalk tekent, kijken we of de melding past. Past hij op één regel (en staat er
 * geen enter in), dan doen we niets en tekent Minecraft hem zoals altijd. Anders tekenen wij hem zelf:
 * <ul>
 *   <li>een enter in de tekst ({@code \n} in en_us.json) begint altijd een nieuwe regel, op de plek die wij kozen;</li>
 *   <li>zonder enter breken we af tussen twee woorden, en verdelen we de tekst gelijk (geen los woordje op regel 2);</li>
 *   <li>de onderste regel staat waar Minecraft de melding zou zetten, de rest erboven, dus er komt niets over je
 *       hartjes of je werkbalk;</li>
 *   <li>dezelfde kleur, schaduw, vervaging en donkere achtergrond (als je die aan hebt staan) als Minecraft.</li>
 * </ul>
 * Dit geldt voor elke melding in de actiebalk, ook van Minecraft zelf of van een andere mod.
 */
public final class WrappedActionBar {
    /** Zoveel pixels blijft er links en rechts van de tekst vrij. */
    private static final int MARGIN = 8;
    /** De hoogte van één regel: 9 pixels letter en 2 pixels lucht. */
    private static final int LINE = 11;

    private WrappedActionBar() {
    }

    /** Net voor Minecraft een laag van de HUD tekent; ons gaat het alleen om de actiebalk. */
    public static void onRenderLayer(RenderGuiLayerEvent.Pre event) {
        if (!event.getName().equals(VanillaGuiLayers.OVERLAY_MESSAGE)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!((Object) mc.gui instanceof GuiOverlayAccessor gui)) {
            return;
        }
        Component message = gui.imttech$overlayMessage();
        int time = gui.imttech$overlayTime();
        if (message == null || time <= 0) {
            return;
        }
        GuiGraphics g = event.getGuiGraphics();
        List<FormattedCharSequence> lines = lines(mc.font, message, g.guiWidth() - 2 * MARGIN);
        if (lines.size() <= 1) {
            return; // past op één regel: Minecraft tekent hem zelf
        }
        event.setCanceled(true);
        // Vanaf hier hetzelfde als Gui.renderOverlayMessage, maar per regel.
        float left = time - event.getPartialTick().getGameTimeDeltaPartialTick(false);
        int alpha = Math.min(255, (int) (left * 255.0f / 20.0f));
        if (alpha <= 8) {
            return;
        }
        int colour = gui.imttech$overlayAnimated() ? Mth.hsvToArgb(left / 50.0f, 0.7f, 0.6f, alpha)
                : FastColor.ARGB32.color(alpha, -1);
        int backdrop = mc.options.getBackgroundColor(0.0f);
        // Waar Minecraft de (enige) regel zet: boven je hartjes en honger, minstens 68 pixels boven de onderrand.
        int shift = Math.max(mc.gui.leftHeight, mc.gui.rightHeight) + (68 - 59);
        int bottomLine = g.guiHeight() - Math.max(shift, 68) - 4;
        int y = bottomLine - (lines.size() - 1) * LINE;
        for (FormattedCharSequence line : lines) {
            int width = mc.font.width(line);
            int x = (g.guiWidth() - width) / 2;
            if (backdrop != 0) {
                g.fill(x - 2, y - 2, x + width + 2, y + 9 + 2, FastColor.ARGB32.multiply(backdrop, colour));
            }
            g.drawString(mc.font, line, x, y, colour, true);
            y += LINE;
        }
    }

    /**
     * De melding in regels van hoogstens {@code maxWidth} pixels. Eén regel = hij past zoals hij is.
     *
     * Staat er een enter in, dan breken we alleen daar (en verder waar het echt moet). Zonder enter zoeken we de smalste
     * breedte waarbij hij nog op even weinig regels past: dan zijn de regels ongeveer even lang.
     */
    public static List<FormattedCharSequence> lines(Font font, Component message, int maxWidth) {
        maxWidth = Math.max(40, maxWidth);
        List<FormattedCharSequence> widest = font.split(message, maxWidth);
        if (widest.size() <= 1 || message.getString().indexOf('\n') >= 0) {
            return widest;
        }
        int total = font.width(message);
        // Minstens zo breed als de tekst gedeeld door het aantal regels; daarna per 8 pixels breder tot het past.
        for (int width = Math.max(40, total / widest.size()); width < maxWidth; width += 8) {
            List<FormattedCharSequence> balanced = font.split(message, width);
            if (balanced.size() <= widest.size()) {
                return balanced;
            }
        }
        return widest;
    }
}
