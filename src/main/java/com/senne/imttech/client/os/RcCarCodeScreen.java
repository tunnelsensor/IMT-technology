package com.senne.imttech.client.os;

import com.senne.imttech.car.CarProgram;
import com.senne.imttech.car.RcCarEntity;
import com.senne.imttech.client.hud.HudStyle;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.logic.program.LogicException;
import com.senne.imttech.logic.program.ProgramKind;
import com.senne.imttech.network.RcCarActionPayload;
import com.senne.imttech.network.RcCarCodePayload;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * De code op de RC Car zelf (hoofdstuk 141, jouw wens: "je kunt ook lokaal zonder server een programma maken op een rc car").
 * De knop Code op het scherm van de auto opent dit. Je schrijft hier zijn programma, zonder Security Core of server; Save
 * zet het op de auto (de server controleert het en zegt wat er mis is). Een kopie van een RC program van de server mag je
 * hier ook veranderen: het is dan geen kopie meer, maar eigen code. Een programma op slot (SD-kaart) is niet te lezen of te
 * veranderen.
 */
public class RcCarCodeScreen extends Screen {
    private static final int MARGIN = 8;
    private static final long RESULT_MS = 6000;

    private final int entityId;
    private final String owner;
    private final boolean remote;
    private final CodeEditor editor;
    private boolean locked;
    private String program;
    private String status = "";
    private boolean statusError;
    private long statusUntil;
    private int left;
    private int top;
    private int panelW;
    private int panelH;
    private @Nullable Button saveButton;

    public RcCarCodeScreen(RcCarCodePayload data) {
        super(Component.literal("RC Car code"));
        this.entityId = data.entityId();
        this.owner = data.owner();
        this.remote = data.remote();
        this.editor = new CodeEditor(Minecraft.getInstance().font);
        editor.setCompletionData(() -> new CodeCompletion.Data(List.of(), List.of(), List.of(), ProgramKind.CAR));
        editor.setText(data.code());
        apply(data);
    }

    public boolean isFor(int entityId) {
        return this.entityId == entityId;
    }

    /** Wat Save zei: de code blijft zoals jij hem schreef; bij een fout staat die onderaan. */
    public void update(RcCarCodePayload fresh) {
        apply(fresh);
    }

    private void apply(RcCarCodePayload data) {
        locked = data.locked();
        program = data.program();
        editor.setReadOnly(locked);
        if (!data.result().isEmpty()) {
            status = data.result();
            statusError = data.error();
            statusUntil = net.minecraft.Util.getMillis() + RESULT_MS;
        }
    }

    private @Nullable RcCarEntity car() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.getEntity(entityId) instanceof RcCarEntity car && car.isAlive() ? car : null;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        panelW = Math.min(width - 20, 520);
        panelH = Math.min(height - 20, 300);
        left = (width - panelW) / 2;
        top = (height - panelH) / 2;
        editor.setBounds(left + MARGIN, top + 22, panelW - 2 * MARGIN, panelH - 22 - 32);
        editor.setFocused(!locked);
        int y = top + panelH - 26;
        addRenderableWidget(Button.builder(Component.literal("Back"), b -> back())
                .bounds(left + panelW - MARGIN - 48, y, 48, 20).build());
        saveButton = addRenderableWidget(Button.builder(Component.literal("Save on car"), b -> save())
                .bounds(left + panelW - MARGIN - 48 - 4 - 80, y, 80, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Check"), b -> check())
                .bounds(left + panelW - MARGIN - 48 - 4 - 80 - 4 - 50, y, 50, 20).build());
    }

    /** Klopt de code? Dan "No problems", anders de fout met zijn regel (die kleurt rood). */
    private boolean check() {
        try {
            CarProgram.compile(editor.text());
            editor.setErrorLine(0);
            status = "No problems";
            statusError = false;
        } catch (LogicException e) {
            editor.setErrorLine(e.line());
            status = e.describe();
            statusError = true;
        }
        statusUntil = Long.MAX_VALUE;
        return !statusError;
    }

    private void save() {
        if (!locked && check()) {
            PacketDistributor.sendToServer(new RcCarActionPayload(entityId, RcCarActionPayload.Op.SAVE, editor.text()));
        }
    }

    private void back() {
        minecraft.setScreen(new com.senne.imttech.client.car.RcCarScreen(entityId, owner, remote));
    }

    @Override
    public void tick() {
        super.tick();
        RcCarEntity car = car();
        if (car == null) {
            onClose(); // opgepakt, of weg
            return;
        }
        double range = ImtConfig.RcCar.CONTROL_RANGE;
        boolean signal = minecraft.player != null && minecraft.player.distanceToSqr(car) <= range * range;
        if (saveButton != null) {
            saveButton.active = signal && !locked;
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == 256) { // Esc: terug naar het scherm van de auto (wat je niet bewaarde, is weg)
            back();
            return true;
        }
        if (editor.keyPressed(key, scan, modifiers)) {
            editor.setErrorLine(0);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        return editor.charTyped(c, modifiers) || super.charTyped(c, modifiers);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        return super.mouseClicked(mx, my, button) || editor.mouseClicked((int) mx, (int) my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return editor.mouseDragged((int) mx, (int) my) || super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        editor.mouseReleased();
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        editor.mouseScrolled(scrollY);
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float a) {
        HudStyle.dim(g, width, height);
        g.fill(left - 4, top - 4, left + panelW + 4, top + panelH + 4, HudStyle.argb(245, 0x08121A));
        HudStyle.brackets(g, left - 4, top - 4, left + panelW + 4, top + panelH + 4, 8, HudStyle.argb(220, HudStyle.ORANGE));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float a) {
        super.render(g, mouseX, mouseY, a);
        g.drawString(font, "Code on the car", left + MARGIN, top + 7, HudStyle.argb(255, HudStyle.ORANGE), true);
        String hint = locked ? "Locked: nobody can read or change it"
                : program.isEmpty() ? "Its own code: no server needed" : "A copy of " + program + ": saving makes it its own code";
        g.drawString(font, OsDraw.fitRight(font, hint, panelW - 2 * MARGIN - font.width("Code on the car") - 10),
                left + panelW - MARGIN - Math.min(font.width(hint), panelW - 2 * MARGIN - font.width("Code on the car") - 10),
                top + 7, HudStyle.argb(180, 0x9FC9D6), false);
        editor.render(g, mouseX, mouseY);
        if (!status.isEmpty() && net.minecraft.Util.getMillis() < statusUntil) {
            g.drawString(font, OsDraw.fitLeft(font, status, panelW - 2 * MARGIN - 190), left + MARGIN, top + panelH - 20,
                    HudStyle.argb(255, statusError ? HudStyle.RED : HudStyle.GREEN), false);
        }
    }
}
