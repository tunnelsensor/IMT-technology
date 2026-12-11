package com.senne.imttech.client.howto;

import com.senne.imttech.bypass.WireTangle;
import com.senne.imttech.client.bypass.WireScreen;
import com.senne.imttech.client.hud.HudStyle;
import com.senne.imttech.client.pickpocket.PocketScreen;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.howto.HowToCue;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * Het echte scherm van een minigame dat zichzelf speelt in een animatie (hoofdstuk 168, {@link HowToCue.Live}): de
 * laserpoort ({@link WireScreen}) of het zakkenrollen ({@link PocketScreen}), in hun demo-modus. Het scherm schuift
 * rechts in beeld, zoals een plaatje van een scherm, en links staat het ballonnetje van dat moment.
 *
 * Zoals de rest van How it works hangt alles alleen af van de tijd: het scherm telt zijn ticks. Spoel je terug (of spring
 * je naar een hoofdstukje), dan bouwen we het opnieuw op uit zijn seed en spelen we het in één keer tot dat moment.
 */
final class LiveScreen {
    private LiveScreen() {}

    private static final int PANEL = 0x0E1216;
    private static final int EDGE = 0x465460;

    /** Het scherm dat nu speelt, voor welke cue, en hoeveel ticks het al kreeg. */
    private static @Nullable HowToCue.Live shown;
    private static @Nullable Screen screen;
    private static int ticked;

    /** Tekent het scherm van {@code live} op tijdstip {@code time} in het vak ({@code x}, {@code y}, {@code w}, {@code h}). */
    static void render(GuiGraphics g, Font font, HowToCue.Live live, float time, int x, int y, int w, int h) {
        float fade = ScenePlayer.fade(time, live.tick(), live.duration());
        if (fade <= 0.0f) {
            return;
        }
        int local = Math.max(0, Math.min(live.duration(), (int) Math.floor(time - live.tick())));
        if (screen == null || shown != live || local < ticked) {
            screen = create(live);
            shown = live;
            ticked = 0;
        }
        while (ticked < local) {
            screen.tick();
            ticked++;
        }
        float partial = Mth.clamp(time - live.tick() - local, 0.0f, 1.0f);

        g.pose().pushPose();
        // Boven de voorwerpjes van de klikken en de tekstballonnen uit (zoals een plaatje van een scherm).
        g.pose().translate(0, 0, 500);
        g.fill(x, y, x + w, y + h, HudStyle.argb(Math.round(fade * 170), 0x04070A));
        // Zo groot mogelijk in de rechterkant, met de verhouding van het scherm; het schuift erin en op het eind er weer uit.
        float ratio = live.width() / (float) live.height();
        int sh = Math.min(h - 16, Math.round(w * 0.62f / ratio));
        int sw = Math.round(sh * ratio);
        float in = Math.min(1.0f, Math.min(time - live.tick(), live.tick() + live.duration() - time) / 10.0f);
        float slide = (1.0f - in) * (1.0f - in) * w * 0.6f;
        int sx = x + w - sw - 8 + Math.round(slide);
        int sy = y + (h - sh) / 2;
        float scale = sh / (float) live.height();
        g.enableScissor(Math.max(sx, x), sy, Math.min(sx + sw, x + w), sy + sh);
        g.pose().pushPose();
        g.pose().translate(sx, sy, 0);
        g.pose().scale(scale, scale, 1.0f);
        // De wereld achter het scherm (in het spel zie je die door de verduistering heen): hier gewoon donker.
        g.fill(0, 0, live.width(), live.height(), HudStyle.argb(255, 0x0A1016));
        screen.render(g, -1000, -1000, partial);
        g.pose().popPose();
        g.disableScissor();
        int alpha = Math.max(8, Math.round(fade * 255));
        g.renderOutline(sx - 1, sy - 1, sw + 2, sh + 2, HudStyle.argb(alpha, HudStyle.CYAN));

        // Het ballonnetje van dit moment: links, met een lijntje naar de plek op het scherm.
        HowToCue.Note note = null;
        int noteEnd = live.duration();
        List<HowToCue.Note> notes = live.notes();
        for (int i = 0; i < notes.size(); i++) {
            if (notes.get(i).at() <= time - live.tick()) {
                note = notes.get(i);
                noteEnd = i + 1 < notes.size() ? notes.get(i + 1).at() : live.duration();
            }
        }
        if (note != null) {
            note(g, font, note, ScenePlayer.fade(time - live.tick(), note.at(), noteEnd - note.at()) * fade, x, y, h, sx, sy, sw, sh);
        }
        g.pose().popPose();
    }

    private static void note(GuiGraphics g, Font font, HowToCue.Note note, float shown, int x, int y, int h, int sx, int sy,
                             int sw, int sh) {
        if (shown <= 0.0f) {
            return;
        }
        int labelW = Math.max(60, Math.min(200, sx - x - 26));
        List<FormattedCharSequence> lines = font.split(SceneOverlays.styled(note.label().getString()), labelW - 12);
        int bw = 12;
        for (FormattedCharSequence line : lines) {
            bw = Math.max(bw, font.width(line) + 12);
        }
        int bh = lines.size() * 10 + 7;
        boolean pointer = note.x() >= 0.0f;
        float tx = sx + note.x() * sw;
        float ty = sy + note.y() * sh;
        int bx = x + 8;
        int by = pointer ? Mth.clamp(Math.round(ty) - bh / 2, y + 6, y + h - bh - 6) : y + (h - bh) / 2;
        int a = Math.max(8, Math.round(shown * 255));
        int back = Math.round(shown * 235);
        if (pointer) {
            SceneOverlays.line(g, bx + bw, by + bh / 2.0f, tx, ty, HudStyle.argb(Math.round(shown * 200), HudStyle.CYAN));
            SceneOverlays.dot(g, tx, ty, HudStyle.argb(a, HudStyle.CYAN));
        }
        g.fill(bx, by, bx + bw, by + bh, HudStyle.argb(back, PANEL));
        g.renderOutline(bx, by, bw, bh, HudStyle.argb(back, EDGE));
        // Het streepje van I.M.T aan de kant van het lijntje.
        g.fill(bx + bw - 2, by, bx + bw, by + bh, HudStyle.argb(a, HudStyle.CYAN));
        int line = by + 4;
        for (FormattedCharSequence text : lines) {
            g.drawString(font, text, bx + 6, line, HudStyle.argb(a, HudStyle.WHITE), false);
            line += 10;
        }
    }

    /**
     * Het scherm van een minigame in zijn demo-modus. {@code wires}: de draden van een laserpoort volgen en de goede
     * knippen; {@code wires_guess}: gokken en de verkeerde knippen. {@code pocket}: rustig een kaart uit een zak halen;
     * {@code pocket_rush}: graaien, en betrapt worden. Draden en tijd zoals een poort van één zender ze in het spel krijgt.
     */
    private static Screen create(HowToCue.Live live) {
        int wires = WireTangle.wiresFor(1);
        int lock = Math.round(ImtConfig.Bypass.LASER_LOCK_SECONDS);
        return switch (live.game()) {
            case "wires", "wires_guess" -> WireScreen.demo("Laser Emitter", live.seed(), wires, WireTangle.ticksFor(wires), lock,
                    live.game().equals("wires_guess")).demoSize(live.width(), live.height());
            case "pocket", "pocket_rush" -> PocketScreen.demo("Alex", 2, live.seed(), live.game().equals("pocket_rush"))
                    .demoSize(live.width(), live.height());
            default -> throw new IllegalArgumentException("Geen minigame met de naam " + live.game());
        };
    }
}
