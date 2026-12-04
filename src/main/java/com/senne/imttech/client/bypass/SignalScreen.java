package com.senne.imttech.client.bypass;

import com.senne.imttech.network.BypassPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Hoofdstuk 173: het signaal van een Auth Console opvangen met de Bypass Kit. Een puls loopt steeds weer van links naar
 * rechts over een balk; druk op spatie (of klik) als hij in het groene venster staat. Drie rondes, elke ronde sneller.
 * Te vroeg of te laat: het antwoord op je verzoek wordt "geweigerd".
 *
 * <p>Dit scherm tekent alleen: de server kiest de golven en het venster en rekent zelf na wanneer je drukte (zie
 * bypass/Bypass.press).
 */
public class SignalScreen extends Screen implements BypassScreen {
    private static final int BAR_WIDTH = 220;
    private static final int BAR_HEIGHT = 18;
    /** Zo lang (ticks) blijft de uitslag staan. */
    private static final int RESULT_TICKS = 40;

    private final BlockPos console;
    private final String consoleName;
    private final int[] periods;
    private final int[] windows;
    private final int width;
    private int round;
    /** Ticks sinds deze ronde begon (zoals de server hem begon, min de tijd onderweg). */
    private int ticks;
    /** Gedrukt in deze ronde: wachten op de server. */
    private boolean waiting;
    private boolean finished;
    private String result = "";
    private int resultTicks;

    public SignalScreen(BlockPos console, String consoleName, int[] periods, int[] windows, int width) {
        super(Component.literal(consoleName));
        this.console = console;
        this.consoleName = consoleName;
        this.periods = periods;
        this.windows = windows;
        this.width = width;
    }

    @Override
    public BlockPos device() {
        return console;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (!result.isEmpty()) {
            if (++resultTicks > RESULT_TICKS) {
                onClose();
            }
            return;
        }
        ticks++;
    }

    /** De server zegt: goed gedrukt, de volgende ronde begint nu. */
    public void nextRound(int next) {
        round = next;
        ticks = 0;
        waiting = false;
        if (minecraft != null) {
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                    SoundEvents.NOTE_BLOCK_PLING.value(), 1.4f + round * 0.2f));
        }
    }

    private void press() {
        if (waiting || !result.isEmpty() || round >= periods.length) {
            return;
        }
        waiting = true;
        CompoundTag args = new CompoundTag();
        args.putInt("round", round);
        PacketDistributor.sendToServer(new BypassPayload(console, "press", args));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_SPACE) {
            press();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        press();
        return true;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int x = (this.width - BAR_WIDTH) / 2;
        int y = this.height / 2 - 10;
        graphics.fill(x - 12, y - 46, x + BAR_WIDTH + 12, y + BAR_HEIGHT + 40, 0xE0101418);
        graphics.drawCenteredString(font, "Intercept the answer: " + consoleName, this.width / 2, y - 38, 0xFF7FE0FF);
        graphics.drawCenteredString(font, "Press SPACE when the pulse is in the green window.", this.width / 2, y - 26, 0xFFB0B0B0);
        graphics.drawCenteredString(font, "Round " + Math.min(round + 1, periods.length) + " / " + periods.length,
                this.width / 2, y - 14, 0xFFFFFFFF);
        graphics.fill(x, y, x + BAR_WIDTH, y + BAR_HEIGHT, 0xFF202830);
        if (round < periods.length) {
            int period = periods[round];
            int left = x + Math.round(BAR_WIDTH * windows[round] / (float) period);
            int right = x + Math.round(BAR_WIDTH * (windows[round] + this.width) / (float) period);
            graphics.fill(left, y, Math.max(left + 2, right), y + BAR_HEIGHT, 0xFF2FB34A);
            float phase = ((ticks + partialTick) % period) / period;
            int needle = x + Math.round(BAR_WIDTH * phase);
            graphics.fill(needle - 1, y - 3, needle + 1, y + BAR_HEIGHT + 3, waiting ? 0xFFFFFF60 : 0xFFFFFFFF);
        }
        String bottom = result.isEmpty() ? (waiting ? "..." : "Too early or too late: the request is denied.")
                : result.equals("ok") ? "SIGNAL CAUGHT: access accepted" : "SIGNAL LOST: access denied";
        int colour = result.isEmpty() ? 0xFFB0B0B0 : result.equals("ok") ? 0xFF55FF55 : 0xFFFF5555;
        graphics.drawCenteredString(font, bottom, this.width / 2, y + BAR_HEIGHT + 12, colour);
    }

    @Override
    public void onResult(CompoundTag args) {
        finished = true;
        result = args.getString("result").equals("ok") ? "ok" : "lost";
        resultTicks = 0;
    }

    @Override
    public void closeFromServer() {
        finished = true;
        onClose();
    }

    @Override
    public void removed() {
        super.removed();
        if (!finished) {
            PacketDistributor.sendToServer(BypassPayload.of(console, "cancel"));
        }
    }
}
