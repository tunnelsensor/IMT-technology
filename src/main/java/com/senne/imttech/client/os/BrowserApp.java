package com.senne.imttech.client.os;

import com.senne.imttech.client.hud.HudStyle;
import com.senne.imttech.howto.HowToTopic;
import com.senne.imttech.howto.HowToTopics;
import com.senne.imttech.client.howto.HowToScreen;
import com.senne.imttech.logic.program.GraphConverter;
import com.senne.imttech.logic.program.LogicException;
import com.senne.imttech.logic.program.ScriptParser;
import com.senne.imttech.logic.program.Tutorials;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.StringUtil;
import org.jetbrains.annotations.Nullable;

/**
 * Hoofdstuk 152 en 183: IMT BrowsingPower, de browser op de security core. Je wens van 23 december: "echt een browser",
 * met een zoekbalk zoals in Chrome. Geen echt internet: je zoekt in de tutorials.
 *
 * <pre>
 *  [&lt;] [Home]  imt://search?q=door
 *  start page: the logo, a search box, Search and All tutorials
 *  results:    per tutorial its address, its title (click it) and the first line of what it does
 *  page:       what it does and the one example, as code or as blocks, with How it works
 * </pre>
 *
 * Alles is alleen om te lezen: wat je ziet, kopieer je niet naar een diagram (dat doe je in de Logic-app).
 */
final class BrowserApp {
    private static final String NAME = "IMT BrowsingPower";
    private static final int[] LOGO_COLOURS = {0x4AA3FF, 0xFF5A4F, 0xFFC93C, 0x4AA3FF, 0x3DDC84, 0xFF5A4F};
    private static final int BAR_H = 16;
    private static final int RESULT_H = 33;
    private static final int LINK = 0x6FB7FF;
    private static final int MAX_QUERY = 60;

    private enum View { HOME, RESULTS, PAGE }

    /** Eén plek waar je was, voor de terugknop. query is waarop de resultaten gezocht zijn. */
    private record Place(View view, String query, int selected, int scroll) {}

    private record Hit(int x, int y, int w, int h, Runnable action) {}

    private final SecurityOsScreen screen;
    private final List<Hit> hits = new ArrayList<>();
    private final Deque<Place> history = new ArrayDeque<>();
    private View view = View.HOME;
    /** Wat er in de zoekbalk staat (pas na Enter wordt het de zoekopdracht). */
    private String typed = "";
    private String query = "";
    private List<Tutorials.Tutorial> results = List.of();
    private int scroll;
    private int visibleResults = 1;
    private int selected = 0;
    private boolean blocks;
    private BlockCanvas canvas;
    private int canvasFor = -1;
    private @Nullable String canvasError;

    BrowserApp(SecurityOsScreen screen) {
        this.screen = screen;
    }

    /** De gekozen tutorial (altijd een: de lijst is nooit leeg). */
    private Tutorials.Tutorial current() {
        List<Tutorials.Tutorial> all = Tutorials.all();
        return all.get(Math.max(0, Math.min(selected, all.size() - 1)));
    }

    // ================================================================ Van pagina wisselen

    private void remember() {
        history.push(new Place(view, query, selected, scroll));
    }

    private void search(String words) {
        remember();
        show(View.RESULTS, words.strip(), selected, 0);
    }

    private void open(int index) {
        remember();
        blocks = false;
        show(View.PAGE, query, index, scroll);
    }

    private void home() {
        if (view != View.HOME) {
            remember();
            show(View.HOME, "", selected, 0);
        }
        typed = "";
    }

    private void back() {
        Place place = history.poll();
        if (place != null) {
            show(place.view(), place.query(), place.selected(), place.scroll());
        }
    }

    private void show(View to, String words, int index, int at) {
        view = to;
        query = words;
        typed = words;
        selected = index;
        scroll = at;
        results = to == View.RESULTS ? Tutorials.search(words) : results;
    }

    // ================================================================ Voor de screenshot-rondleiding

    void tourHome() {
        home();
    }

    void tourType(String words) {
        typed = words;
    }

    void tourSearch() {
        search(typed);
    }

    void tourBack() {
        back();
    }

    /** Open een tutorial bij zijn naam. */
    void tourSelect(String title) {
        List<Tutorials.Tutorial> all = Tutorials.all();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).title().equals(title)) {
                open(i);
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
        renderBar(g, font, a);
        switch (view) {
            case HOME -> renderHome(g, font, a);
            case RESULTS -> renderResults(g, font, a, mx, my);
            case PAGE -> renderPage(g, font, a, partialTick);
        }
    }

    /** Bovenaan: terug, naar de startpagina en het adres (bij de resultaten is dat vak de zoekbalk). */
    private void renderBar(GuiGraphics g, Font font, SecurityOsScreen.Area a) {
        int x = a.x();
        int y = a.y();
        boolean can = !history.isEmpty();
        int w = OsDraw.button(g, font, x, y, "<", can, can ? HudStyle.CYAN : OsDraw.GREY);
        hits.add(new Hit(x, y, w, OsDraw.BUTTON_H, this::back));
        int hx = x + w + 3;
        int hw = OsDraw.button(g, font, hx, y, "Home", true, HudStyle.CYAN);
        hits.add(new Hit(hx, y, hw, OsDraw.BUTTON_H, this::home));
        int left = hx + hw + 4;
        int right = x + a.w();
        boolean input = view == View.RESULTS;
        OsDraw.field(g, left, y, right, y + OsDraw.BUTTON_H, input);
        String text = switch (view) {
            case HOME -> "imt://home";
            case RESULTS -> typed + cursor();
            case PAGE -> address(current());
        };
        g.drawString(font, OsDraw.fitLeft(font, text, right - left - 8), left + 4, y + (OsDraw.BUTTON_H - 8) / 2,
                HudStyle.argb(255, input ? HudStyle.WHITE : OsDraw.GREY), false);
    }

    private static String cursor() {
        return System.currentTimeMillis() / 500 % 2 == 0 ? "_" : "";
    }

    private static String slug(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    }

    private static String address(Tutorials.Tutorial tutorial) {
        return "imt://" + slug(tutorial.section()) + "/" + slug(tutorial.title());
    }

    /** De startpagina: het logo groot in het midden, de zoekbalk eronder en twee knoppen. */
    private void renderHome(GuiGraphics g, Font font, SecurityOsScreen.Area a) {
        int middle = a.x() + a.w() / 2;
        int y = a.y() + BAR_H + Math.max(8, (a.h() - BAR_H - 96) / 2);
        float scale = 2.5f;
        g.pose().pushPose();
        g.pose().translate(middle - font.width(NAME) * scale / 2, y, 0);
        g.pose().scale(scale, scale, 1);
        int lx = 0;
        for (int i = 0; i < NAME.length(); i++) {
            String letter = NAME.substring(i, i + 1);
            lx = g.drawString(font, letter, lx, 0, HudStyle.argb(255, LOGO_COLOURS[i % LOGO_COLOURS.length]), true) - 1;
        }
        g.pose().popPose();
        int w = Math.min(260, a.w() - 20);
        int bx = middle - w / 2;
        int by = y + 36;
        OsDraw.field(g, bx, by, bx + w, by + 18, true);
        String shown = typed.isEmpty() ? cursor() : typed + cursor();
        g.drawString(font, OsDraw.fitLeft(font, shown, w - 12), bx + 6, by + 5, HudStyle.argb(255, HudStyle.WHITE), false);
        if (typed.isEmpty()) {
            g.drawString(font, "Search the tutorials", bx + 14, by + 5, HudStyle.argb(255, OsDraw.GREY), false);
        }
        int search = OsDraw.buttonWidth(font, "Search");
        int all = OsDraw.buttonWidth(font, "All tutorials");
        int tx = middle - (search + 8 + all) / 2;
        OsDraw.button(g, font, tx, by + 26, "Search", true, HudStyle.CYAN);
        hits.add(new Hit(tx, by + 26, search, OsDraw.BUTTON_H, () -> search(typed)));
        OsDraw.button(g, font, tx + search + 8, by + 26, "All tutorials", true, HudStyle.CYAN);
        hits.add(new Hit(tx + search + 8, by + 26, all, OsDraw.BUTTON_H, () -> search("")));
    }

    /** De resultaten onder elkaar: adres, titel (klik) en het begin van de uitleg. */
    private void renderResults(GuiGraphics g, Font font, SecurityOsScreen.Area a, int mx, int my) {
        int x = a.x();
        int w = a.w();
        int y = a.y() + BAR_H + 2;
        String count = results.isEmpty() ? "No results for \"" + query + "\""
                : results.size() + (results.size() == 1 ? " result" : " results") + (query.isEmpty() ? "" : " for \"" + query + "\"");
        g.drawString(font, OsDraw.fitRight(font, count, w), x + 2, y, HudStyle.argb(255, OsDraw.GREY), false);
        y += 12;
        if (results.isEmpty()) {
            g.drawString(font, "Try another word, like door, camera or drone.", x + 2, y + 4, HudStyle.argb(255, 0xCFE3EA), false);
            return;
        }
        visibleResults = Math.max(1, (a.y() + a.h() - y) / RESULT_H);
        scroll = Math.max(0, Math.min(scroll, results.size() - visibleResults));
        for (int i = scroll; i < results.size() && i < scroll + visibleResults; i++, y += RESULT_H) {
            Tutorials.Tutorial tutorial = results.get(i);
            boolean over = OsDraw.inside(mx, my, x, y, w, RESULT_H - 2);
            if (over) {
                g.fill(x, y, x + w, y + RESULT_H - 2, HudStyle.argb(30, HudStyle.WHITE));
            }
            g.drawString(font, OsDraw.fitRight(font, address(tutorial), w - 6), x + 3, y + 1, HudStyle.argb(255, OsDraw.GREY), false);
            g.drawString(font, OsDraw.fitRight(font, tutorial.title(), w - 6), x + 3, y + 11, HudStyle.argb(255, LINK), false);
            if (over) {
                g.fill(x + 3, y + 20, x + 3 + Math.min(w - 6, font.width(tutorial.title())), y + 21, HudStyle.argb(255, LINK));
            }
            g.drawString(font, OsDraw.fitRight(font, tutorial.text(), w - 6), x + 3, y + 22, HudStyle.argb(255, 0xCFE3EA), false);
            int index = Tutorials.all().indexOf(tutorial);
            hits.add(new Hit(x, y, w, RESULT_H - 2, () -> open(index)));
        }
    }

    /** Eén tutorial over de hele breedte. */
    private void renderPage(GuiGraphics g, Font font, SecurityOsScreen.Area a, float partialTick) {
        Tutorials.Tutorial tutorial = current();
        int rx = a.x();
        int rw = a.w();
        int y = a.y() + BAR_H + 2;
        int bottom = a.y() + a.h();
        g.drawString(font, OsDraw.fitRight(font, tutorial.title(), rw), rx, y, HudStyle.argb(255, HudStyle.WHITE), false);
        int ty = y + 12;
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
        if (view == View.RESULTS) {
            scroll = Math.max(0, scroll - (int) Math.signum(scrollY));
        }
    }

    boolean charTyped(char codePoint, int modifiers) {
        if (view == View.PAGE || !StringUtil.isAllowedChatCharacter(codePoint)) {
            return false;
        }
        if (typed.length() < MAX_QUERY) {
            typed += codePoint;
        }
        return true;
    }

    /** Typen kan op de startpagina en bij de resultaten. Esc gaat door naar het bureaublad. */
    boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (view == View.PAGE) {
            return false;
        }
        if (keyCode == 259) { // backspace
            if (!typed.isEmpty()) {
                typed = typed.substring(0, typed.length() - 1);
            }
            return true;
        }
        if (keyCode == 257 || keyCode == 335) { // enter
            search(typed);
            return true;
        }
        if (Screen.isPaste(keyCode)) {
            String text = typed + StringUtil.filterText(Minecraft.getInstance().keyboardHandler.getClipboard());
            typed = text.substring(0, Math.min(MAX_QUERY, text.length()));
            return true;
        }
        return false;
    }
}
