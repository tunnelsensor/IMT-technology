package com.senne.imttech.client.zoom;

import com.senne.imttech.client.hud.HudStyle;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Een scherm terwijl je ingezoomd naar een blok kijkt (hoofdstuk 170 en 171, zie {@link BlockZoom}). Het is "een soort GUI"
 * (jouw woorden): je kunt niet lopen en je hebt een muispijl. Maar er wordt geen eigen paneel getekend; je kijkt naar het
 * echte blok in de wereld, en dit scherm legt er alleen een paar regels uitleg overheen: bovenaan een titel, rechts een vak
 * met uitleg, onderaan wat je kunt doen.
 *
 * Dichtgaan (Esc, of de server sluit het) zet de camera terug.
 */
public abstract class BlockZoomScreen extends Screen {
    protected final BlockZoom.View view;
    /** Hoe breed de voorkant van het blok is (blokken): de vakken met uitleg blijven links en rechts daarvan. */
    private final double faceWidth;
    private boolean zoomed;

    protected BlockZoomScreen(Component title, BlockZoom.View view, double faceWidth) {
        super(title);
        this.view = view;
        this.faceWidth = faceWidth;
    }

    @Override
    protected void init() {
        super.init();
        if (!zoomed) {
            BlockZoom.start(view);
            zoomed = true;
        }
    }

    @Override
    public void removed() {
        super.removed();
        BlockZoom.stop();
        zoomed = false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Geen donkere laag en geen waas: je kijkt naar de wereld zelf. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {}

    /** De plek op de voorkant van het blok onder de muis, in pixels ({@code [0]} van links, {@code [1]} van boven), of null. */
    protected double @Nullable [] pixelsAt(double mouseX, double mouseY) {
        Vec3 at = BlockZoom.pick(mouseX, mouseY, width, height);
        return at == null ? null : BlockZoom.pixels(view.pos(), view.facing(), at);
    }

    // ================================================================ Tekenen

    /** Een donkere balk bovenaan met de titel links en iets rechts. */
    protected void titleBar(GuiGraphics g, String left, String right, int frameRgb) {
        g.fill(0, 0, width, 18, HudStyle.argb(190, 0x0D1318));
        g.fill(0, 18, width, 19, HudStyle.argb(255, frameRgb));
        g.drawString(font, left, 8, 5, HudStyle.argb(255, HudStyle.CYAN), false);
        g.drawString(font, right, width - 8 - font.width(right), 5, HudStyle.argb(255, HudStyle.WHITE), false);
    }

    /** Waar de voorkant van het blok op je scherm begint (links) en eindigt (rechts), in schermpunten. */
    protected int faceLeft() {
        return (int) Math.floor(width / 2.0 - faceHalf());
    }

    protected int faceRight() {
        return (int) Math.ceil(width / 2.0 + faceHalf());
    }

    private double faceHalf() {
        double aspect = width / (double) Math.max(1, height);
        return faceWidth / 2.0 / (view.halfHeight() * aspect) * (width / 2.0);
    }

    /** Waar het uitlegvak rechts begint, en hoe breed het is (rechts naast het blok, nooit erover). */
    protected int boxLeft() {
        return faceRight() + 8;
    }

    protected int boxWidth() {
        return Math.max(60, Math.min(width - boxLeft() - 6, 200));
    }

    /** Hoe breed het vak links mag zijn (links naast het blok, nooit erover). */
    protected int leftBoxWidth() {
        return Math.max(60, Math.min(faceLeft() - 8 - 6, 200));
    }

    /** Een donker vak met een rand, voor de uitleg. */
    protected void box(GuiGraphics g, int x, int y, int w, int h, int frameRgb) {
        g.fill(x, y, x + w, y + h, HudStyle.argb(200, 0x0D1318));
        HudStyle.brackets(g, x, y, x + w, y + h, 6, HudStyle.argb(255, frameRgb));
    }

    /** Een stuk tekst dat afbreekt op {@code w} punten breed; geeft de y onder de laatste regel. */
    protected int paragraph(GuiGraphics g, String text, int x, int y, int w, int rgb) {
        List<FormattedCharSequence> lines = font.split(Component.literal(text), w);
        for (FormattedCharSequence line : lines) {
            g.drawString(font, line, x, y, HudStyle.argb(255, rgb), false);
            y += 10;
        }
        return y;
    }

    /** Hoe hoog {@link #paragraph} wordt. */
    protected int paragraphHeight(String text, int w) {
        return font.split(Component.literal(text), w).size() * 10;
    }

    /** Twee regels onderaan, gecentreerd, op een donkere strook. */
    protected void helpLines(GuiGraphics g, String one, String two, int rgb) {
        int y = height - 26;
        g.fill(0, y - 4, width, height, HudStyle.argb(170, 0x0D1318));
        g.drawString(font, one, (width - font.width(one)) / 2, y, HudStyle.argb(255, rgb), false);
        g.drawString(font, two, (width - font.width(two)) / 2, y + 11, HudStyle.argb(255, 0x7F93A0), false);
    }
}
