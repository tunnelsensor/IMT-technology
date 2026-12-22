package com.senne.imttech.client.os;

import com.senne.imttech.client.hud.HudStyle;
import com.senne.imttech.training.TrainingReport;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * De app Training van de Security OS-desktop (hoofdstuk 26): de training die nu bezig is (wie, hoeveel levens, treffers,
 * hoe lang al), met een knop Stop, en daaronder de rapporten van de laatste trainingen (de nieuwste eerst).
 *
 * <pre>
 *  NOW  Bootcamp: Senne                                   [Stop]
 *       training shots   2/3 lives   1 hit   1:12 / 2:00
 *  REPORTS
 *  Bootcamp  Senne  PASSED  reached the goal          2:14
 *     3 hits: Guard 2 x2, Guard 1 x1; 2 robots down
 * </pre>
 * Alles komt van de server (zie training/Trainings.snapshot), om de seconde opnieuw.
 *
 * Loopt er geen training, dan staat er een startregel (hoofdstuk 154, en de open bug van hoofdstuk 139: je kon een
 * inbraakoefening niet van buiten je basis starten):
 * <pre>
 *  NOW  No training running.
 *  START [Break-in drill] [Training shots] [3 lives] [2:00]     [Start]
 *        "Vault": you are the trainee. Also from your laptop.
 * </pre>
 * Een klik op een knop kiest de volgende mogelijkheid; Start begint de training met jou als trainee. Omdat je de desktop
 * ook op afstand opent met je Hacking Laptop, start je zo een inbraakoefening van buiten.
 */
final class TrainingApp {
    private static final int REPORT_H = 22;

    private final SecurityOsScreen screen;
    private int scroll;
    /** Hoofdstuk 155: de lijst toont de spydrone-rapporten in plaats van de trainingen. */
    private boolean spyView;
    /** Hoofdstuk 155: welk spydrone-rapport open staat (de plek in de lijst van de server), -1 = geen. */
    private int spyOpen = -1;

    TrainingApp(SecurityOsScreen screen) {
        this.screen = screen;
    }

    /** Alleen voor de showcase (hoofdstuk 155): de lijst met spydrone-rapporten, met rapport {@code open} open (-1 = de lijst). */
    void tourSpy(int open) {
        spyView = true;
        spyOpen = open;
        scroll = 0;
    }

    private CompoundTag data() {
        return screen.data().getCompound("training");
    }

    /** De tijden die de knop voor de tijdslimiet afloopt (seconden; 0 = geen limiet). */
    private static final int[] LIMITS = {0, 60, 120, 300, 600, 1800, 3600};

    /** Eén knop van de startregel: wat erop staat, waar hij staat, en wat een klik stuurt (null = de knop Start). */
    private record StartButton(String label, int x, int w, @org.jetbrains.annotations.Nullable CompoundTag set) {}

    /** De instellingen waarmee Start een training begint (van de server), als de vier knoppen en de knop Start. */
    private List<StartButton> startButtons(Font font, SecurityOsScreen.Area a) {
        com.senne.imttech.training.Training.Settings now = com.senne.imttech.training.Training.Settings.load(data().getCompound("start"));
        List<StartButton> buttons = new ArrayList<>();
        int x = a.x() + 5 + 34;
        com.senne.imttech.training.Training.Kind[] kinds = com.senne.imttech.training.Training.Kind.values();
        com.senne.imttech.training.Training.Kind nextKind = kinds[(now.kind().ordinal() + 1) % kinds.length];
        x = add(buttons, font, x, now.kind().title(),
                new com.senne.imttech.training.Training.Settings(now.name(), now.mode(), now.lives(), now.seconds(), nextKind));
        com.senne.imttech.training.Training.Mode[] modes = com.senne.imttech.training.Training.Mode.values();
        x = add(buttons, font, x, now.mode().title(), new com.senne.imttech.training.Training.Settings(now.name(),
                modes[(now.mode().ordinal() + 1) % modes.length], now.lives(), now.seconds(), now.kind()));
        if (now.mode().usesLives()) {
            int lives = now.lives() >= com.senne.imttech.training.Training.Settings.MAX_LIVES ? 1 : now.lives() + 1;
            x = add(buttons, font, x, now.lives() + (now.lives() == 1 ? " life" : " lives"),
                    new com.senne.imttech.training.Training.Settings(now.name(), now.mode(), lives, now.seconds(), now.kind()));
        }
        int next = LIMITS[0];
        for (int limit : LIMITS) {
            if (limit > now.seconds()) {
                next = limit;
                break;
            }
        }
        add(buttons, font, x, now.seconds() <= 0 ? "no time limit" : TrainingReport.time(now.seconds() * 20L),
                new com.senne.imttech.training.Training.Settings(now.name(), now.mode(), now.lives(), next, now.kind()));
        int w = OsDraw.buttonWidth(font, "Start");
        buttons.add(new StartButton("Start", a.x() + a.w() - 4 - w, w, null));
        return buttons;
    }

    private static int add(List<StartButton> buttons, Font font, int x, String label, com.senne.imttech.training.Training.Settings next) {
        int w = OsDraw.buttonWidth(font, label);
        buttons.add(new StartButton(label, x, w, next.save()));
        return x + w + 3;
    }

    private List<CompoundTag> reports() {
        List<CompoundTag> list = new ArrayList<>();
        for (Tag element : data().getList("reports", Tag.TAG_COMPOUND)) {
            list.add((CompoundTag) element);
        }
        return list;
    }

    private List<CompoundTag> spyReports() {
        List<CompoundTag> list = new ArrayList<>();
        for (Tag element : data().getList("spy", Tag.TAG_COMPOUND)) {
            list.add((CompoundTag) element);
        }
        return list;
    }

    /** De hoogte waar de kop REPORTS staat (hangt af van de regels erboven). */
    private int reportsTop(SecurityOsScreen.Area a) {
        return a.y() + 4 + (data().getCompound("now").isEmpty() ? 52 : 26);
    }

    /** De twee knoppen rechts naast de kop REPORTS: Training en Spy drone (index 0 en 1), met hun x en breedte. */
    private int[] tabBounds(Font font, SecurityOsScreen.Area a, int index) {
        int w1 = OsDraw.buttonWidth(font, "Training");
        int w2 = OsDraw.buttonWidth(font, "Spy drone");
        int x2 = a.x() + a.w() - 4 - w2;
        return index == 1 ? new int[] {x2, w2} : new int[] {x2 - 3 - w1, w1};
    }

    private static String clock(long wall) {
        return java.time.format.DateTimeFormatter.ofPattern("dd/MM/yy - HH:mm")
                .format(java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(wall), java.time.ZoneId.systemDefault()));
    }

    /** De spydrone-rapporten (hoofdstuk 155): een lijst met datum, doelwit en aantal regels; een klik opent er één. */
    private void renderSpy(GuiGraphics g, Font font, SecurityOsScreen.Area a, int y) {
        int x = a.x() + 5;
        List<CompoundTag> reports = spyReports();
        if (spyOpen >= reports.size()) {
            spyOpen = -1;
        }
        if (spyOpen >= 0) {
            CompoundTag report = reports.get(spyOpen);
            String head = clock(report.getLong("Wall")) + "  " + report.getString("Target");
            g.drawString(font, OsDraw.fitRight(font, head, a.w() - 50), x, y, HudStyle.argb(255, HudStyle.WHITE), false);
            OsDraw.button(g, font, a.x() + a.w() - 4 - OsDraw.buttonWidth(font, "Back"), y - 2, "Back", true, HudStyle.CYAN);
            y += 14;
            net.minecraft.nbt.ListTag lines = report.getList("Lines", Tag.TAG_STRING);
            scroll = Math.max(0, Math.min(scroll, Math.max(0, lines.size() - 1)));
            for (int i = scroll; i < lines.size() && y + 10 <= a.y() + a.h(); i++) {
                g.drawString(font, OsDraw.fitRight(font, lines.getString(i), a.w() - 12), x + 2, y,
                        HudStyle.argb(255, 0x9FC9D6), false);
                y += 10;
            }
            return;
        }
        if (reports.isEmpty()) {
            g.drawString(font, "No spy reports yet.", x, y, HudStyle.argb(255, OsDraw.GREY), false);
            return;
        }
        scroll = Math.max(0, Math.min(scroll, reports.size() - 1));
        for (int i = scroll; i < reports.size() && y + 12 <= a.y() + a.h(); i++) {
            CompoundTag report = reports.get(i);
            int count = report.getList("Lines", Tag.TAG_STRING).size();
            String right = count + (count == 1 ? " line" : " lines");
            g.drawString(font, clock(report.getLong("Wall")) + "  " + report.getString("Target"), x, y,
                    HudStyle.argb(255, HudStyle.WHITE), false);
            g.drawString(font, right, a.x() + a.w() - 5 - font.width(right), y, HudStyle.argb(255, OsDraw.GREY), false);
            y += 12;
        }
    }

    void render(GuiGraphics g, Font font, SecurityOsScreen.Area a, int mx, int my) {
        OsDraw.field(g, a.x(), a.y(), a.x() + a.w(), a.y() + a.h(), false);
        int x = a.x() + 5;
        int y = a.y() + 4;
        CompoundTag now = data().getCompound("now");
        g.drawString(font, "NOW", x, y, HudStyle.argb(255, HudStyle.ORANGE), false);
        if (now.isEmpty()) {
            g.drawString(font, "No training running.", x + 26, y, HudStyle.argb(255, OsDraw.GREY), false);
            // De startregel (hoofdstuk 154): vier knoppen met de instellingen, en rechts Start.
            g.drawString(font, "START", x, y + 15, HudStyle.argb(255, HudStyle.ORANGE), false);
            for (StartButton button : startButtons(font, a)) {
                OsDraw.button(g, font, button.x(), y + 13, button.label(), true, button.set() == null ? HudStyle.GREEN : HudStyle.CYAN);
            }
            String name = com.senne.imttech.training.Training.Settings.load(data().getCompound("start")).name();
            g.drawString(font, OsDraw.fitRight(font, "\"" + name + "\": you are the trainee. Also from your laptop.",
                    a.w() - 44), x + 34, y + 28, HudStyle.argb(255, 0x9FC9D6), false);
            y += 26;
        } else {
            // Een oefening (hoofdstuk 27) zegt welke: "Break-in drill Vault: Senne".
            String kind = now.getString("kind");
            String title = (kind.isEmpty() || kind.equals("Training") ? "" : kind + " ") + now.getString("name") + ": "
                    + now.getString("trainee");
            g.drawString(font, title, x + 26, y, HudStyle.argb(255, kind.contains("drill") ? HudStyle.ORANGE : HudStyle.WHITE), false);
            OsDraw.button(g, font, a.x() + a.w() - 4 - OsDraw.buttonWidth(font, "Stop"), y - 2, "Stop", true, HudStyle.RED);
            // Lethal (19 oktober) heeft geen levens: dan de gezondheid van de trainee.
            String lives = now.contains("health") ? "health " + now.getInt("health") + "/" + now.getInt("maxHealth")
                    : now.getInt("lives") + "/" + now.getInt("max") + " lives";
            String state = !now.getBoolean("running") ? "counting down..."
                    : now.getString("mode").toLowerCase(java.util.Locale.ROOT) + "   " + lives
                    + "   " + now.getInt("hits") + (now.getInt("hits") == 1 ? " hit   " : " hits   ")
                    + TrainingReport.time(now.getLong("ticks")) + (now.getInt("limit") > 0 ? " / " + TrainingReport.time(now.getInt("limit") * 20L) : "");
            g.drawString(font, state, x + 26, y + 11, HudStyle.argb(255, now.getBoolean("running") ? HudStyle.GREEN : HudStyle.ORANGE), false);
        }
        y += 26;
        g.drawString(font, "REPORTS", x, y, HudStyle.argb(255, HudStyle.ORANGE), false);
        for (int tab = 0; tab < 2; tab++) {
            int[] bounds = tabBounds(font, a, tab);
            OsDraw.button(g, font, bounds[0], y - 3, tab == 0 ? "Training" : "Spy drone", true,
                    (tab == 1) == spyView ? HudStyle.GREEN : HudStyle.CYAN);
        }
        y += 11;
        if (spyView) {
            renderSpy(g, font, a, y);
            return;
        }
        List<CompoundTag> reports = reports();
        if (reports.isEmpty()) {
            g.drawString(font, "No trainings yet.", x, y, HudStyle.argb(255, OsDraw.GREY), false);
            return;
        }
        scroll = Math.max(0, Math.min(scroll, reports.size() - 1));
        for (int i = scroll; i < reports.size() && y + REPORT_H <= a.y() + a.h(); i++) {
            CompoundTag report = reports.get(i);
            boolean passed = report.getBoolean("passed");
            // Een oefening (hoofdstuk 27): "Break-in Vault  Senne".
            String kind = switch (report.getString("Kind")) {
                case "BREAK_IN" -> "Break-in ";
                case "BREAK_OUT" -> "Break-out ";
                default -> "";
            };
            String head = kind + report.getString("Name") + "  " + report.getString("Trainee");
            g.drawString(font, head, x, y, HudStyle.argb(255, HudStyle.WHITE), false);
            int rx = x + font.width(head) + 6;
            String verdict = passed ? "PASSED" : report.getString("Result").equals("STOPPED") ? "STOPPED" : "FAILED";
            g.drawString(font, verdict, rx, y, HudStyle.argb(255, passed ? HudStyle.GREEN : verdict.equals("STOPPED") ? HudStyle.ORANGE
                    : HudStyle.RED), false);
            rx += font.width(verdict) + 6;
            String time = TrainingReport.time(report.getLong("Ticks"));
            g.drawString(font, OsDraw.fitRight(font, report.getString("text"), a.x() + a.w() - 8 - font.width(time) - rx), rx, y,
                    HudStyle.argb(255, OsDraw.GREY), false);
            g.drawString(font, time, a.x() + a.w() - 5 - font.width(time), y, HudStyle.argb(255, OsDraw.GREY), false);
            int hits = report.getInt("Hits");
            int closest = report.contains("Closest") ? report.getInt("Closest") : -1;
            String details = (closest >= 0 ? "closest " + closest + (closest == 1 ? " block" : " blocks") + " from the core; " : "")
                    + hits + (hits == 1 ? " hit" : " hits") + (report.getString("HitsBy").isEmpty() ? "" : ": " + report.getString("HitsBy"))
                    + (report.getInt("Downed") > 0 ? "; " + report.getInt("Downed") + (report.getInt("Downed") == 1 ? " robot down" : " robots down") : "");
            // Hoofdstuk 154: de regels die je diagram met raportLog(...) toevoegde, erachter.
            net.minecraft.nbt.ListTag notes = report.getList("Notes", 8);
            for (int n = 0; n < notes.size(); n++) {
                details += " | " + notes.getString(n);
            }
            g.drawString(font, OsDraw.fitRight(font, details, a.w() - 18), x + 8, y + 10, HudStyle.argb(255, 0x9FC9D6), false);
            y += REPORT_H;
        }
    }

    void mouseClicked(Font font, SecurityOsScreen.Area a, int mx, int my) {
        // Hoofdstuk 155: de knoppen Training / Spy drone naast REPORTS, en de lijst met spydrone-rapporten.
        int top = reportsTop(a);
        for (int tab = 0; tab < 2; tab++) {
            int[] bounds = tabBounds(font, a, tab);
            if (OsDraw.inside(mx, my, bounds[0], top - 3, bounds[1], OsDraw.BUTTON_H)) {
                spyView = tab == 1;
                spyOpen = -1;
                scroll = 0;
                return;
            }
        }
        if (spyView) {
            if (spyOpen >= 0) {
                int w = OsDraw.buttonWidth(font, "Back");
                if (OsDraw.inside(mx, my, a.x() + a.w() - 4 - w, top - 2, w, OsDraw.BUTTON_H)) {
                    spyOpen = -1;
                    scroll = 0;
                }
                return;
            }
            int row = (my - (top + 11)) / 12;
            int index = scroll + row;
            if (my >= top + 11 && index < spyReports().size()) {
                spyOpen = index;
                scroll = 0;
            }
            return;
        }
        if (data().getCompound("now").isEmpty()) {
            // De startregel: een klik op een knop kiest de volgende mogelijkheid, Start begint.
            for (StartButton button : startButtons(font, a)) {
                if (OsDraw.inside(mx, my, button.x(), a.y() + 4 + 13, button.w(), OsDraw.BUTTON_H)) {
                    screen.send(button.set() == null ? "training_start" : "training_set",
                            button.set() == null ? new CompoundTag() : button.set());
                    return;
                }
            }
            return;
        }
        int w = OsDraw.buttonWidth(font, "Stop");
        if (OsDraw.inside(mx, my, a.x() + a.w() - 4 - w, a.y() + 2, w, OsDraw.BUTTON_H)) {
            screen.send("training_stop", new CompoundTag());
        }
    }

    void mouseScrolled(double scrollY) {
        scroll = Math.max(0, scroll - (int) Math.signum(scrollY));
    }
}
