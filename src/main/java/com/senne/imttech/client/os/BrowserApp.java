package com.senne.imttech.client.os;

import com.senne.imttech.client.hud.HudStyle;
import com.senne.imttech.howto.HowToTopic;
import com.senne.imttech.howto.HowToTopics;
import com.senne.imttech.client.howto.HowToScreen;
import com.senne.imttech.logic.program.GraphConverter;
import com.senne.imttech.logic.program.LogicException;
import com.senne.imttech.logic.program.ScriptParser;
import com.senne.imttech.logic.program.Tutorials;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

/**
 * Hoofdstuk 152: de Browser op de security core (jouw wens van 19 november: "een browser, hier vind je al de tutorials,
 * met blokken en lijnen, voor elk ding code 1 nuttig voorbeeld"). Het Help-paneel van de Logic-app is hiervoor weggegaan.
 *
 * <pre>
 *  Doors and readers      | Open a door for a valid card
 *   > Open a door ...     | A when line starts a row of blocks. keycard(...) runs when ...
 *     A door that needs.. | [Code] [Blocks]                       [How it works]
 *  Devices                | when keycard("Reader 1"):
 *   ...                   |     if card.valid: ...
 * </pre>
 *
 * Links de tutorials per groep (scrollen), rechts wat het doet en het ene voorbeeld: als code of als blokjes (dezelfde
 * code, door GraphConverter omgezet). Een tutorial met een How it works-onderwerp heeft een knop die er heen springt.
 * Alles is alleen om te lezen: wat je ziet, kopieer je niet naar een diagram (dat doe je in de Logic-app).
 */
final class BrowserApp {
    private static final int ROW = 11;
    private static final int LIST_W = 128;

    /** Een regel in de lijst: een kopje (tutorial == null) of een tutorial. */
    private record Line(String label, @Nullable Tutorials.Tutorial tutorial) {}

    private record Hit(int x, int y, int w, int h, Runnable action) {}

    private final SecurityOsScreen screen;
    private final List<Line> lines = new ArrayList<>();
    private final List<Hit> hits = new ArrayList<>();
    private int scroll;
    private int visibleRows = 1;
    private int selected = 0;
    private boolean blocks;
    private BlockCanvas canvas;
    private int canvasFor = -1;
    private @Nullable String canvasError;

    BrowserApp(SecurityOsScreen screen) {
        this.screen = screen;
        String section = "";
        for (Tutorials.Tutorial tutorial : Tutorials.all()) {
            if (!tutorial.section().equals(section)) {
                section = tutorial.section();
                lines.add(new Line(section, null));
            }
            lines.add(new Line(tutorial.title(), tutorial));
        }
    }

    /** De gekozen tutorial (altijd een: de lijst is nooit leeg). */
    private Tutorials.Tutorial current() {
        List<Tutorials.Tutorial> all = Tutorials.all();
        return all.get(Math.max(0, Math.min(selected, all.size() - 1)));
    }

    /** Kies een tutorial bij zijn naam (voor de screenshot-rondleiding). */
    void tourSelect(String title) {
        List<Tutorials.Tutorial> all = Tutorials.all();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).title().equals(title)) {
                selected = i;
                blocks = false;
                return;
            }
        }
    }

    void tourBlocks(boolean show) {
        blocks = show;
    }

    /** De blokjes van de gekozen tutorial (opnieuw gebouwd als je een andere kiest). */
    private void prepareCanvas() {
        if (canvasFor == selected && canvas != null) {
            return;
        }
        canvasFor = selected;
        canvasError = null;
        Tutorials.Tutorial tutorial = current();
        canvas = new BlockCanvas(CompoundTag::new, () -> {}, text -> {});
        canvas.setKind(tutorial.kind());
        try {
            canvas.setGraph(GraphConverter.toGraph(ScriptParser.parse(tutorial.code(), tutorial.kind()), null));
        } catch (LogicException e) {
            canvasError = e.getMessage();
        }
    }

    void render(GuiGraphics g, Font font, SecurityOsScreen.Area a, int mx, int my, float partialTick) {
        hits.clear();
        int x = a.x();
        int y = a.y();
        int bottom = y + a.h();
        // Links: de lijst.
        OsDraw.field(g, x, y, x + LIST_W, bottom, false);
        visibleRows = Math.max(1, (a.h() - 4) / ROW);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, lines.size() - visibleRows)));
        int ly = y + 2;
        for (int i = scroll; i < lines.size() && ly + ROW <= bottom; i++, ly += ROW) {
            Line line = lines.get(i);
            Tutorials.Tutorial tutorial = line.tutorial();
            if (tutorial == null) {
                g.drawString(font, OsDraw.fitRight(font, line.label(), LIST_W - 6), x + 3, ly + 2, HudStyle.argb(255, HudStyle.CYAN), false);
                continue;
            }
            boolean picked = Tutorials.all().indexOf(tutorial) == selected;
            if (picked) {
                g.fill(x + 1, ly, x + LIST_W - 1, ly + ROW, HudStyle.argb(90, HudStyle.CYAN));
            } else if (OsDraw.inside(mx, my, x, ly, LIST_W, ROW)) {
                g.fill(x + 1, ly, x + LIST_W - 1, ly + ROW, HudStyle.argb(40, HudStyle.WHITE));
            }
            int index = Tutorials.all().indexOf(tutorial);
            hits.add(new Hit(x, ly, LIST_W, ROW, () -> {
                selected = index;
                blocks = false;
            }));
            g.drawString(font, OsDraw.fitRight(font, tutorial.title(), LIST_W - 10), x + 6, ly + 2,
                    HudStyle.argb(255, picked ? HudStyle.WHITE : 0xCFE3EA), false);
        }
        // Rechts: de gekozen tutorial.
        Tutorials.Tutorial tutorial = current();
        int rx = x + LIST_W + 6;
        int rw = a.w() - LIST_W - 6;
        g.drawString(font, OsDraw.fitRight(font, tutorial.title(), rw), rx, y + 1, HudStyle.argb(255, HudStyle.WHITE), false);
        int ty = y + 13;
        for (String text : OsDraw.wrap(font, tutorial.text(), rw, 4)) {
            g.drawString(font, text, rx, ty, HudStyle.argb(255, 0xCFE3EA), false);
            ty += 10;
        }
        int by = ty + 3;
        int bx = rx;
        bx += tab(g, font, bx, by, "Code", !blocks, () -> blocks = false) + 3;
        bx += tab(g, font, bx, by, "Blocks", blocks, () -> blocks = true) + 6;
        HowToTopic topic = tutorial.howTo() == null ? null : HowToTopics.byId(tutorial.howTo());
        if (topic != null) {
            int w = OsDraw.buttonWidth(font, "How it works");
            int hx = rx + rw - w;
            OsDraw.button(g, font, hx, by, "How it works", true, HudStyle.GREEN);
            hits.add(new Hit(hx, by, w, OsDraw.BUTTON_H, () -> HowToScreen.open(topic)));
        }
        int top = by + OsDraw.BUTTON_H + 3;
        OsDraw.field(g, rx, top, rx + rw, bottom, false);
        if (blocks) {
            prepareCanvas();
            if (canvasError != null) {
                g.drawString(font, OsDraw.fitRight(font, canvasError, rw - 6), rx + 3, top + 3, HudStyle.argb(255, HudStyle.RED), false);
            } else {
                g.enableScissor(rx + 1, top + 1, rx + rw - 1, bottom - 1);
                canvas.render(g, font, rx + 1, top + 1, rw - 2, bottom - top - 2, -1, -1, partialTick);
                g.disableScissor();
            }
        } else {
            int cy = top + 3;
            for (String code : tutorial.code().split("\n", -1)) {
                if (cy + 9 > bottom) {
                    break;
                }
                int colour = code.stripLeading().startsWith("when ") || code.startsWith("def ") ? HudStyle.CYAN : HudStyle.WHITE;
                g.drawString(font, OsDraw.fitRight(font, code.replace("\t", "    "), rw - 6), rx + 4, cy, HudStyle.argb(255, colour), false);
                cy += 10;
            }
        }
    }

    /** Een knop die je kunt kiezen (met een lijntje eronder als hij gekozen is). */
    private int tab(GuiGraphics g, Font font, int x, int y, String label, boolean on, Runnable action) {
        int w = OsDraw.button(g, font, x, y, label, true, on ? HudStyle.CYAN : OsDraw.GREY);
        hits.add(new Hit(x, y, w, OsDraw.BUTTON_H, action));
        return w;
    }

    boolean mouseClicked(Font font, SecurityOsScreen.Area a, int mx, int my) {
        for (Hit hit : hits) {
            if (OsDraw.inside(mx, my, hit.x(), hit.y(), hit.w(), hit.h())) {
                hit.action().run();
                return true;
            }
        }
        return false;
    }

    void mouseScrolled(double scrollY) {
        scroll = Math.max(0, scroll - (int) Math.signum(scrollY) * 2);
    }
}
