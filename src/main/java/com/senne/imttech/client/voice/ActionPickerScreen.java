package com.senne.imttech.client.voice;

import com.senne.imttech.client.ScrollBar;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Het keuzescherm voor een actie (in "Spraakcommando's": een klik op een actie of op "+ action").
 *
 * Bovenaan een knop per groep (Combat, Scanners, Navigation, Questions, Tech, Glasses & screens) en een zoekvak;
 * daaronder de acties van de gekozen groep, één per regel: de naam in het wit en erachter in het grijs wat hij doet. Past
 * het niet, dan scrol je (wieltje of de balk). Typ je in het zoekvak, dan zie je alle acties van alle groepen die passen.
 *
 * Tot hoofdstuk 140 stonden alle acties in kolommen onder elkaar, zonder scrollen: de groep Combat (21 acties) was 418
 * pixels hoog, en een scherm op 1080p is er 270. De onderste negen kon je dus niet kiezen.
 */
public class ActionPickerScreen extends Screen {
    private static final int ROW_H = 18;
    private static final int WHITE = 0xFFE8FBFF;
    private static final int CYAN = 0xFF3FD8FF;
    private static final int GREY = 0xFF8A9BA0;

    private final Screen parent;
    private final Consumer<VoiceAction> onChosen;
    private VoiceAction.Group group = VoiceAction.Group.COMBAT;
    private String filter = "";
    private int scroll;
    private final ScrollBar bar = new ScrollBar();
    /** De acties die nu in de lijst staan (van de groep, of die bij het zoekvak passen). */
    private final List<VoiceAction> shown = new ArrayList<>();

    // Plekken, uitgerekend in init()
    private int left;
    private int top;
    private int panelW;
    private int panelH;
    private int rowsY;
    private int rows;
    private int rowW;

    public ActionPickerScreen(Screen parent, Consumer<VoiceAction> onChosen) {
        super(Component.translatable("screen.imttech.voice_edit.pick_action"));
        this.parent = parent;
        this.onChosen = onChosen;
    }

    @Override
    protected void init() {
        panelW = Math.min(width - 16, 480);
        panelH = Math.min(height - 16, 310);
        left = (width - panelW) / 2;
        top = (height - panelH) / 2;

        // De groepen: zes naast elkaar als dat past, anders twee rijen van drie.
        VoiceAction.Group[] groups = VoiceAction.Group.values();
        int perRow = panelW >= 420 ? groups.length : (groups.length + 1) / 2;
        int groupW = (panelW - (perRow - 1) * 2) / perRow;
        int y = top + 14;
        for (int i = 0; i < groups.length; i++) {
            VoiceAction.Group which = groups[i];
            Component label = Component.translatable("screen.imttech.voice_edit.group." + which.name().toLowerCase(Locale.ROOT));
            boolean chosen = which == group && filter.isBlank();
            addRenderableWidget(Button.builder(chosen ? Component.literal("» ").append(label) : label, b -> {
                group = which;
                filter = "";
                scroll = 0;
                rebuildWidgets();
            }).bounds(left + (i % perRow) * (groupW + 2), y + (i / perRow) * 18, groupW, 16).build());
        }
        y += ((groups.length + perRow - 1) / perRow) * 18 + 2;

        EditBox search = new EditBox(font, left, y, panelW, 16, Component.translatable("screen.imttech.voice_edit.search"));
        search.setMaxLength(40);
        search.setValue(filter);
        search.setHint(Component.translatable("screen.imttech.voice_edit.pick_search"));
        search.setResponder(value -> {
            filter = value;
            scroll = 0;
            rebuildWidgets();
            children().stream().filter(child -> child instanceof EditBox).findFirst().ifPresent(this::setFocused);
        });
        addRenderableWidget(search);
        y += 20;

        // De lijst.
        shown.clear();
        String wanted = filter.toLowerCase(Locale.ROOT).strip();
        for (VoiceAction action : VoiceAction.values()) {
            boolean hit = wanted.isEmpty() ? action.group() == group
                    : Component.translatable(action.translationKey()).getString().toLowerCase(Locale.ROOT).contains(wanted)
                    || Component.translatable(action.translationKey() + ".desc").getString().toLowerCase(Locale.ROOT).contains(wanted)
                    || action.id().contains(wanted.replace(' ', '_'));
            if (hit) {
                shown.add(action);
            }
        }
        rowsY = y;
        int listBottom = top + panelH - 26;
        rows = Math.max(1, (listBottom - rowsY) / ROW_H);
        scroll = Math.max(0, Math.min(scroll, shown.size() - rows));
        bar.set(left + panelW - ScrollBar.WIDTH, rowsY, rows * ROW_H - 2, shown.size(), rows, scroll);
        rowW = panelW - (bar.needed() ? ScrollBar.WIDTH + 3 : 0);
        for (int row = 0; row < rows && scroll + row < shown.size(); row++) {
            VoiceAction action = shown.get(scroll + row);
            // De knop zelf heeft geen tekst: render() tekent de naam links en de uitleg erachter (een knop zet zijn tekst
            // in het midden). Zo blijven de klik, het geluid en de Tab-toets van een gewone knop.
            addRenderableWidget(Button.builder(Component.empty(), b -> {
                onChosen.accept(action);
                minecraft.setScreen(parent);
            }).bounds(left, rowsY + row * ROW_H, rowW, ROW_H - 2).build());
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
                .bounds(left + panelW / 2 - 50, top + panelH - 20, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float a) {
        super.render(g, mouseX, mouseY, a);
        g.drawCenteredString(font, title, left + panelW / 2, top + 2, CYAN);
        for (int row = 0; row < rows && scroll + row < shown.size(); row++) {
            VoiceAction action = shown.get(scroll + row);
            int y = rowsY + row * ROW_H + 4;
            String name = Component.translatable(action.translationKey()).getString();
            g.drawString(font, cut(name, rowW - 12), left + 6, y, WHITE, false);
            int descX = left + 6 + font.width(name) + 8;
            int descW = left + rowW - 6 - descX;
            if (descW > 30) {
                g.drawString(font, cut(Component.translatable(action.translationKey() + ".desc").getString(), descW), descX, y, GREY, false);
            }
        }
        if (shown.isEmpty()) {
            g.drawString(font, Component.translatable("screen.imttech.voice_edit.pick_none"), left + 6, rowsY + 4, GREY, false);
        }
        bar.render(g, mouseX, mouseY);
    }

    /** Een tekst die nooit breder wordt dan dit: te lang, dan afgekapt met "…". */
    private String cut(String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        return font.plainSubstrByWidth(text, Math.max(0, maxWidth - font.width("…"))) + "…";
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (bar.needed() && scrollY != 0) {
            setScroll(Math.max(0, Math.min(bar.max(), scroll - (int) Math.signum(scrollY) * 2)));
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == 0) {
            int to = bar.mouseClicked(x, y);
            if (to >= 0) {
                setScroll(to);
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (bar.isDragging()) {
            setScroll(bar.mouseDragged(y));
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        bar.mouseReleased();
        return super.mouseReleased(x, y, button);
    }

    private void setScroll(int to) {
        if (to != scroll) {
            scroll = to;
            rebuildWidgets();
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    // ---------------------------------------------------------------- Voor de fotoronde (runVisualCheck)

    /** Kiest een groep (zoals een klik op zijn knop). */
    public void tourGroup(VoiceAction.Group which) {
        group = which;
        filter = "";
        scroll = 0;
        rebuildWidgets();
    }

    /** Typt in het zoekvak. */
    public void tourSearch(String text) {
        filter = text;
        scroll = 0;
        rebuildWidgets();
    }
}
