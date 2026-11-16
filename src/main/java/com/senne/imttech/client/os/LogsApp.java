package com.senne.imttech.client.os;

import com.senne.imttech.client.hud.HudStyle;
import com.senne.imttech.security.os.EventLog;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * De app Logs: het logboek van je kern als een tabel (hoofdstuk 140). Jouw wens: "logs verander aantal sec geleden naar
 * datum + tijd, maak er een mooie tabel van met datum en tijd links en wat gebeurde rechts zonder dat het uit het venster
 * gaat ... er moet ook filter zijn voor sorteer op datum, plaats... ook moet je kunnen zoeken op 1 specifiek device", en
 * later: "je moet kunnen sorteren op de naam van een device, de datum, de groep van keycards".
 *
 * <ul>
 *   <li><b>TIME</b>: de echte datum en tijd waarop de server de regel schreef ("19/11/26 - 22:18"), in de tijdzone van je
 *       eigen pc. Een regel van voor dit hoofdstuk heeft geen echte tijd: daar staan streepjes.</li>
 *   <li><b>EVENT</b>: wat er gebeurde. Een lange regel breekt af binnen het venster (hoofdstuk 138); een gemarkeerde regel
 *       is rood, met de reden ervoor.</li>
 *   <li><b>Show</b> (alles of alleen wie waar binnenkwam) en <b>Flagged</b> bestonden al.</li>
 *   <li><b>Sort</b>: op datum (de oudste bovenaan, zoals het was, of de nieuwste bovenaan), op apparaat of op de groep van
 *       de keycard. Bij apparaat en groep staat er een kopje boven elk stuk ("Lab door (3)").</li>
 *   <li>Het <b>zoekvak</b>: typ (een stuk van) de naam van een apparaat, en je ziet alleen zijn regels. Het kijkt ook in
 *       de tekst en de groepen, zodat je ook een regel vindt die het apparaat alleen noemt.</li>
 * </ul>
 *
 * Sorteren en zoeken gebeurt hier, in je eigen spel: de server stuurt toch al het hele logboek (64 regels).
 */
final class LogsApp {
    /** De hoogte van één regel tekst. */
    private static final int LINE = 10;
    /** Ruimte tussen de knoppen bovenaan. */
    private static final int GAP = 4;
    /** De kleur van de tijd en van de kopjes van de tabel. */
    private static final int TIME_COLOUR = 0x6F8C99;
    private static final String ALL = "Show: all";
    private static final String ENTRIES = "Show: entries";

    /** Hoe de regels gesorteerd zijn. De knop Sort gaat ze een voor een langs. */
    enum Sort {
        /** Zoals het altijd was: de oudste bovenaan, de nieuwste onderaan (en daar begin je). */
        OLDEST("Sort: oldest"),
        NEWEST("Sort: newest"),
        /** Per apparaat (op naam), met een kopje boven elk apparaat; regels zonder apparaat onderaan. */
        DEVICE("Sort: device"),
        /** Per groep van de keycard, met een kopje boven elke groep; regels zonder groep onderaan. */
        GROUP("Sort: group");

        final String label;

        Sort(String label) {
            this.label = label;
        }
    }

    /**
     * Eén regel op het scherm. {@code header}: een kopje bij sorteren op apparaat of groep (dan zijn tijd en tekst leeg).
     * {@code first}: de eerste schermregel van een logregel (daar staat de tijd, en erboven een dun lijntje).
     */
    private record Row(String time, String text, int colour, boolean first, @Nullable String header) {}

    /** Waar de knoppen en het zoekvak staan (voor tekenen en klikken hetzelfde). */
    private record Bar(int showX, int showW, int flagX, int flagW, int sortX, int sortW, int searchX, int searchW) {}

    private final SecurityOsScreen screen;
    /** Hoofdstuk 40: alleen de regels van lezers, codepanelen, knoppen en hendels, en wie inlogde. */
    private boolean entriesOnly;
    /** Hoofdstuk 138: alleen de regels die een diagram markeerde (when logged: met flag). */
    private boolean flaggedOnly;
    private Sort sort = Sort.OLDEST;
    private @Nullable EditBox searchBox;
    private int scroll;
    /** Zover kan de lijst schuiven (zoveel regels staan er buiten het venster), bij de laatste keer tekenen. */
    private int maxScroll;

    LogsApp(SecurityOsScreen screen) {
        this.screen = screen;
    }

    private EditBox searchBox() {
        if (searchBox == null) {
            searchBox = new EditBox(Minecraft.getInstance().font, 0, 0, 100, 10, Component.literal("Search a device"));
            searchBox.setBordered(false);
            searchBox.setMaxLength(32);
            searchBox.setTextColor(HudStyle.argb(255, HudStyle.WHITE));
            searchBox.setHint(Component.literal("search a device...").withColor(OsDraw.GREY));
            // Een andere zoektekst is een andere lijst: weer bovenaan (of onderaan) beginnen.
            searchBox.setResponder(value -> scroll = 0);
        }
        return searchBox;
    }

    /** Wat er in het zoekvak staat, in kleine letters en zonder spaties eromheen ("" = niets zoeken). */
    private String query() {
        return searchBox == null ? "" : searchBox.getValue().strip().toLowerCase(Locale.ROOT);
    }

    // ================================================================ Welke regels, en in welke volgorde

    private List<Tag> log() {
        return screen.data().getList("log", Tag.TAG_COMPOUND);
    }

    /** Waar een regel bij hoort volgens de sortering: zijn apparaat of zijn groepen ("" = geen). */
    private String key(CompoundTag line) {
        return line.getString(sort == Sort.GROUP ? "g" : "d");
    }

    /** Past deze regel bij wat er in het zoekvak staat? Eerst het apparaat, maar ook de groepen, de tekst en de markering. */
    private static boolean matches(CompoundTag line, String query) {
        return query.isEmpty()
                || line.getString("d").toLowerCase(Locale.ROOT).contains(query)
                || line.getString("g").toLowerCase(Locale.ROOT).contains(query)
                || line.getString("x").toLowerCase(Locale.ROOT).contains(query)
                || line.getString("f").toLowerCase(Locale.ROOT).contains(query);
    }

    /** De regels die je nu ziet (Show, Flagged en het zoekvak), in de gekozen volgorde. */
    private List<CompoundTag> shown() {
        String query = query();
        List<CompoundTag> lines = new ArrayList<>();
        for (Tag element : log()) {
            CompoundTag line = (CompoundTag) element;
            String kind = line.getString("k");
            boolean entry = kind.equals("ENTRY") || kind.equals("LOGIN");
            if (flaggedOnly && line.getString("f").isEmpty() || entriesOnly && !entry || !matches(line, query)) {
                continue;
            }
            lines.add(line);
        }
        // De server stuurt de oudste eerst. Sorteren op de plek in die lijst, nooit op de echte tijd: de klok van een
        // server kan verspringen, en oude regels hebben geen echte tijd. List.sort laat gelijke regels in hun volgorde.
        switch (sort) {
            case OLDEST -> { }
            case NEWEST -> java.util.Collections.reverse(lines);
            case DEVICE, GROUP -> lines.sort(Comparator.comparing((CompoundTag line) -> key(line).isEmpty())
                    .thenComparing(line -> key(line).toLowerCase(Locale.ROOT)));
        }
        return lines;
    }

    /** Hoeveel regels er gemarkeerd zijn (de knop "Flagged 3"). */
    private int flaggedCount() {
        int count = 0;
        for (Tag element : log()) {
            if (!((CompoundTag) element).getString("f").isEmpty()) {
                count++;
            }
        }
        return count;
    }

    private String flaggedLabel() {
        return "Flagged " + flaggedCount();
    }

    /** De echte tijd van een regel, in de tijdzone van deze pc (streepjes als de regel er geen heeft). */
    private static String time(CompoundTag line, ZoneId zone) {
        return EventLog.clock(line.getLong("w"), zone);
    }

    /** Alle schermregels: de kopjes, en elke logregel afgebroken op de breedte van de kolom EVENT. */
    private List<Row> rows(Font font, int textW) {
        List<CompoundTag> lines = shown();
        ZoneId zone = ZoneId.systemDefault();
        boolean sections = sort == Sort.DEVICE || sort == Sort.GROUP;
        List<Row> rows = new ArrayList<>();
        String section = null;
        for (int i = 0; i < lines.size(); i++) {
            CompoundTag line = lines.get(i);
            if (sections && !key(line).equalsIgnoreCase(section)) {
                section = key(line);
                int count = 1;
                while (i + count < lines.size() && key(lines.get(i + count)).equalsIgnoreCase(section)) {
                    count++;
                }
                String name = !section.isEmpty() ? section : sort == Sort.DEVICE ? "(no device)" : "(no keycard group)";
                rows.add(new Row("", "", HudStyle.CYAN, false, OsDraw.fitRight(font, name, Math.max(40, textW)) + " (" + count + ")"));
            }
            String flag = line.getString("f");
            String body = (flag.isEmpty() ? "" : "[" + flag + "] ") + line.getString("x");
            int colour = flag.isEmpty() ? colour(line.getString("k")) : HudStyle.RED;
            List<String> parts = OsDraw.wrap(font, body, textW, 4);
            for (int part = 0; part < parts.size(); part++) {
                rows.add(new Row(part == 0 ? time(line, zone) : "", parts.get(part), colour, part == 0, null));
            }
        }
        return rows;
    }

    private static int colour(String type) {
        return switch (type) {
            case "HACK", "TRAP", "LOGIN_FAIL", "ALARM" -> HudStyle.RED;
            case "LOGIC" -> 0xB89CFF;
            case "OWNER", "LOGIN" -> HudStyle.GREEN;
            case "SHOT", "ENTRY", "HEAT" -> HudStyle.ORANGE;
            case "DEVICE", "ZONE" -> HudStyle.CYAN;
            case "TRAINING" -> 0x8FE3FF;
            case "NET" -> 0xE8C25A; // hoofdstuk 133: een verbinding naar buiten
            default -> HudStyle.WHITE;
        };
    }

    // ================================================================ Tekenen

    /** De knoppen naast elkaar, en het zoekvak in wat er rechts overblijft (nooit over een knop heen). */
    private Bar bar(Font font, SecurityOsScreen.Area a) {
        int showW = OsDraw.buttonWidth(font, entriesOnly ? ENTRIES : ALL);
        int flagX = a.x() + showW + GAP;
        int flagW = OsDraw.buttonWidth(font, flaggedLabel());
        int sortX = flagX + flagW + GAP;
        int sortW = OsDraw.buttonWidth(font, sort.label);
        int searchX = sortX + sortW + GAP + 2;
        return new Bar(a.x(), showW, flagX, flagW, sortX, sortW, searchX, Math.max(0, a.x() + a.w() - searchX));
    }

    /** Zo breed is de kolom TIME: de tijd, en wat lucht voor de tekst begint. */
    private static int timeWidth(Font font) {
        return font.width(EventLog.NO_CLOCK) + 8;
    }

    void render(GuiGraphics g, Font font, SecurityOsScreen.Area a, int mx, int my, float partialTick) {
        Bar bar = bar(font, a);
        int y = a.y();
        OsDraw.button(g, font, bar.showX(), y, entriesOnly ? ENTRIES : ALL, true, entriesOnly ? HudStyle.ORANGE : HudStyle.CYAN);
        int flagged = flaggedCount();
        OsDraw.button(g, font, bar.flagX(), y, flaggedLabel(), true, flaggedOnly || flagged > 0 ? HudStyle.RED : OsDraw.GREY);
        if (flaggedOnly) {
            g.fill(bar.flagX() + 3, y + OsDraw.BUTTON_H - 2, bar.flagX() + bar.flagW() - 3, y + OsDraw.BUTTON_H - 1,
                    HudStyle.argb(255, HudStyle.RED));
        }
        OsDraw.button(g, font, bar.sortX(), y, sort.label, true, sort == Sort.OLDEST ? HudStyle.CYAN : HudStyle.ORANGE);
        // Het zoekvak, met een x om het leeg te maken zodra er iets in staat.
        EditBox box = searchBox();
        boolean searching = !box.getValue().isEmpty();
        if (bar.searchW() >= 40) {
            OsDraw.field(g, bar.searchX(), y, bar.searchX() + bar.searchW(), y + OsDraw.BUTTON_H, box.isFocused());
            box.setX(bar.searchX() + 3);
            box.setY(y + 2);
            box.setWidth(bar.searchW() - 6 - (searching ? 9 : 0));
            box.render(g, mx, my, partialTick);
            if (searching) {
                g.drawString(font, "x", bar.searchX() + bar.searchW() - 9, y + 2, HudStyle.argb(255, OsDraw.GREY), false);
            }
        }

        // De tabel: de kopjes, en dan de regels.
        int headerY = y + OsDraw.BUTTON_H + 4;
        int timeW = timeWidth(font);
        int textX = a.x() + timeW;
        int textW = Math.max(40, a.w() - timeW);
        OsDraw.tableHeader(g, font, a.x(), a.x() + a.w(), headerY, new int[] {a.x(), textX}, new String[] {"TIME", "EVENT"});
        int top = headerY + 13;
        List<Row> rows = rows(font, textW);
        int visible = Math.max(1, (a.y() + a.h() - top) / LINE);
        int total = rows.size();
        maxScroll = Math.max(0, total - visible);
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        // "Oldest" staat onderaan vast (de nieuwste regel onderaan, zoals het altijd was); de rest begint bovenaan.
        int first = sort == Sort.OLDEST ? Math.max(0, total - visible - scroll) : scroll;
        int end = Math.min(total, first + visible);
        int rowY = top;
        for (int i = first; i < end; i++) {
            Row row = rows.get(i);
            if (row.header() != null) {
                g.drawString(font, row.header(), a.x(), rowY + 1, HudStyle.argb(255, HudStyle.CYAN), false);
                g.fill(a.x(), rowY + LINE - 1, a.x() + a.w(), rowY + LINE, HudStyle.argb(255, OsDraw.DIM));
            } else {
                // Een dun lijntje tussen twee logregels (niet onder een kopje: dat heeft zijn eigen lijn).
                if (row.first() && i > first && rows.get(i - 1).header() == null) {
                    OsDraw.rowLine(g, a.x(), a.x() + a.w(), rowY - 1);
                }
                if (!row.time().isEmpty()) {
                    g.drawString(font, row.time(), a.x(), rowY + 1, HudStyle.argb(255, TIME_COLOUR), false);
                }
                g.drawString(font, row.text(), textX, rowY + 1, HudStyle.argb(255, row.colour()), false);
            }
            rowY += LINE;
        }
        if (rows.isEmpty()) {
            String query = box.getValue().strip();
            String empty = !query.isEmpty() ? "(no line for \"" + query + "\")"
                    : flaggedOnly ? "(nothing flagged yet)"
                    : entriesOnly ? "(nobody used a reader, panel or computer yet)" : "(no events yet)";
            g.drawString(font, OsDraw.fitRight(font, empty, a.w()), a.x(), top + 1, HudStyle.argb(255, 0x5A6B72), false);
        }
    }

    // ================================================================ Muis en toetsen

    void mouseClicked(Font font, SecurityOsScreen.Area a, int mx, int my) {
        Bar bar = bar(font, a);
        EditBox box = searchBox();
        boolean inBar = my >= a.y() && my < a.y() + OsDraw.BUTTON_H;
        boolean inSearch = inBar && bar.searchW() >= 40 && mx >= bar.searchX() && mx < bar.searchX() + bar.searchW();
        box.setFocused(inSearch);
        if (inSearch) {
            if (!box.getValue().isEmpty() && mx >= bar.searchX() + bar.searchW() - 12) {
                box.setValue(""); // de x
            } else {
                box.mouseClicked(mx, my, 0); // de cursor verplaatsen
            }
        } else if (inBar && mx >= bar.showX() && mx < bar.showX() + bar.showW()) {
            entriesOnly = !entriesOnly;
            flaggedOnly = false;
            scroll = 0;
        } else if (inBar && mx >= bar.flagX() && mx < bar.flagX() + bar.flagW()) {
            // Hoofdstuk 138: alleen de gemarkeerde regels (van elke soort: dan niet ook "Show: entries").
            flaggedOnly = !flaggedOnly;
            if (flaggedOnly) {
                entriesOnly = false;
            }
            scroll = 0;
        } else if (inBar && mx >= bar.sortX() && mx < bar.sortX() + bar.sortW()) {
            sort = Sort.values()[(sort.ordinal() + 1) % Sort.values().length];
            scroll = 0;
        }
    }

    /**
     * "Oldest" staat onderaan vast: het wiel omhoog toont oudere regels, en verder dan de oudste gaat het niet (de nalezing
     * van hoofdstuk 138). De andere volgordes beginnen bovenaan: het wiel omlaag schuift verder.
     */
    void mouseScrolled(double scrollY) {
        int step = (int) Math.signum(scrollY) * 3;
        scroll = Math.max(0, Math.min(maxScroll, scroll + (sort == Sort.OLDEST ? step : -step)));
    }

    /** Typ je in het zoekvak, dan gaan de toetsen daarheen: Esc maakt het leeg (en nog een keer: eruit), Enter gaat eruit. */
    boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (searchBox == null || !searchBox.isFocused()) {
            return false;
        }
        if (keyCode == 256) { // esc
            if (searchBox.getValue().isEmpty()) {
                searchBox.setFocused(false);
            } else {
                searchBox.setValue("");
            }
        } else if (keyCode == 257 || keyCode == 335) { // enter
            searchBox.setFocused(false);
        } else {
            searchBox.keyPressed(keyCode, scanCode, modifiers);
        }
        return true;
    }

    boolean charTyped(char codePoint, int modifiers) {
        if (searchBox == null || !searchBox.isFocused()) {
            return false;
        }
        searchBox.charTyped(codePoint, modifiers);
        return true;
    }

    /** Een ander venster kwam bovenop, of dit venster ging dicht: stop met typen (wat je zocht, blijft staan). */
    void blur() {
        if (searchBox != null) {
            searchBox.setFocused(false);
        }
    }

    // ================================================================ Alleen voor de screenshot-rondleiding

    /** Alles, alleen de entries (hoofdstuk 40), of alleen de gemarkeerde regels (hoofdstuk 138). */
    void tourShow(boolean entries, boolean flagged) {
        entriesOnly = entries;
        flaggedOnly = flagged;
        scroll = 0;
    }

    /** De volgorde: "oldest", "newest", "device" of "group". */
    void tourSort(String name) {
        sort = Sort.valueOf(name.toUpperCase(Locale.ROOT));
        scroll = 0;
    }

    /** Wat er in het zoekvak staat ("" = leeg). */
    void tourSearch(String text) {
        searchBox().setValue(text);
        scroll = 0;
    }
}
