package com.senne.imttech.client.bypass;

import com.senne.imttech.bypass.CircuitPuzzle;
import com.senne.imttech.bypass.ReaderTamper;
import com.senne.imttech.client.hud.HudStyle;
import com.senne.imttech.client.zoom.BlockZoom;
import com.senne.imttech.client.zoom.BlockZoomScreen;
import com.senne.imttech.network.BypassPayload;
import com.senne.imttech.registry.ModSounds;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Een keycardlezer kraken (of repareren) op de lezer zelf, ingezoomd (hoofdstuk 171, jouw wens: "zodat je de game fysiek
 * speelt zoals het codepaneel", "het is nog een soort GUI, maar de andere spelers rondom zien de gebeurtenissen live op het
 * blok"). Dit vervangt het oude scherm met het getekende raster (hoofdstuk 12).
 *
 * Het circuit tekent het blok zelf (ReaderCircuitRenderer). Dit scherm kiest eerst de kaart die je namaakt (een groep van
 * zijn netwerk), en laat je dan de stukjes draaien: linksklik rechtsom, rechtsklik linksom. Elke draai gaat naar de server,
 * die het voor iedereen in de buurt op het blok zet en zelf ziet of het signaal ALARM raakt (een seconde om het weg te
 * draaien) of klaar is. Met een Reader Receiver bij je moet het signaal ook bij RECEIVER komen.
 *
 * Bij een reparatie (de eigenaar, met een kit op zijn gekraakte lezer) is er geen klok en geen alarm: leid het signaal weer
 * van CARD naar ACCEPT zonder de oranje TRIGGER te raken.
 */
public class ReaderZoomScreen extends BlockZoomScreen implements BypassScreen {
    private enum Phase { CHOOSE, PLAY, WAIT, DONE }

    /** Een groep van het netwerk van de lezer, en hoe diep hij in andere groepen zit (0 = bovenaan). */
    public record Group(String name, int depth) {}

    /** De voorkant van een lezer is 10 pixels hoog. */
    private static final double FACE_HEIGHT = 10.0 / 16.0;
    private static final int RESULT_TICKS = 70;
    private static final int ROW_H = 11;

    /** Voor de showcase: het scherm speelt zichzelf (kiest {@link #autoGroup} en draait de goede stukjes). */
    public static boolean autoPlay;
    /** Welke groep het scherm dan kiest (bestaat hij niet, dan de eerste). */
    public static String autoGroup = "";

    private final BlockPos reader;
    private final String readerName;
    private final long seed;
    private final List<Group> groups;
    private final boolean receiver;
    private final boolean repair;
    private Phase phase;
    private String group = "";
    private CircuitPuzzle puzzle;
    private int[] rotations;
    private CircuitPuzzle.Signal signal;
    private int ticksLeft;
    private int alarmTicks;
    private int hovered = -1;
    private double mouseX;
    private double mouseY;
    private int scroll;
    private String result = "";
    private int corner = -1;
    private boolean receiverInstalled;
    private int resultTicks;
    private boolean finished;
    private int autoTicks;

    public ReaderZoomScreen(BlockPos reader, String readerName, long seed, List<Group> groups,
                            boolean receiver, boolean repair) {
        super(Component.literal(readerName), view(reader), 6.0 / 16.0);
        this.reader = reader;
        this.readerName = readerName;
        this.seed = seed;
        this.groups = groups;
        this.receiver = receiver;
        this.repair = repair;
        this.puzzle = repair ? CircuitPuzzle.repair(seed) : CircuitPuzzle.generate(seed, receiver);
        this.rotations = puzzle.start();
        this.signal = puzzle.signal(rotations);
        this.phase = repair ? Phase.PLAY : Phase.CHOOSE;
    }

    /** Recht voor de voorkant van het kastje (6 pixels uit het midden, aan de kant van de muur), midden op hoogte 8. */
    static BlockZoom.View view(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        BlockState state = mc.level == null ? null : mc.level.getBlockState(pos);
        Direction facing = state != null && state.hasProperty(HorizontalDirectionalBlock.FACING)
                ? state.getValue(HorizontalDirectionalBlock.FACING) : Direction.NORTH;
        double depth = -6.0 / 16.0;
        Vec3 target = Vec3.atCenterOf(pos).add(facing.getStepX() * depth, 0, facing.getStepZ() * depth);
        return BlockZoom.fitting(pos, target, facing, FACE_HEIGHT);
    }

    @Override
    public BlockPos device() {
        return reader;
    }

    // ================================================================ Voor de tekenaar van het blok

    /** Toont het blok het circuit van dit scherm (en niet dat van de server)? Zodra er gekozen is, en tot het klaar is. */
    boolean showsCircuit() {
        return phase == Phase.PLAY || phase == Phase.WAIT;
    }

    int mode() {
        return repair ? 3 : receiver ? 2 : 1;
    }

    long seed() {
        return seed;
    }

    int[] rotations() {
        return rotations;
    }

    int hoveredCell() {
        return phase == Phase.PLAY ? hovered : -1;
    }

    // ================================================================ Tekenen

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        boolean done = phase == Phase.DONE;
        boolean good = result.equals("ok") || result.equals("repaired");
        int frame = done ? (good ? HudStyle.GREEN : HudStyle.RED) : repair ? HudStyle.ORANGE : HudStyle.CYAN;
        String right = repair ? "REPAIR" : phase == Phase.CHOOSE ? "SECURITY CARD"
                : String.format(Locale.ROOT, "%d:%02d", Math.max(0, ticksLeft) / 1200, Math.max(0, ticksLeft) / 20 % 60);
        titleBar(g, (repair ? "REPAIR > " : "BYPASS > ") + readerName.toUpperCase(Locale.ROOT), right, frame);

        int lx = 8;
        int lw = leftBoxWidth();
        if (phase == Phase.CHOOSE) {
            renderChoose(g, lx, 28, lw, mouseX, mouseY);
        } else {
            renderLegend(g, lx, 28, lw, frame);
        }
        int rx = boxLeft();
        int rw = boxWidth();
        int inner = rw - 16;
        String one;
        String two;
        if (repair) {
            one = "Someone rewired this reader: an orange TRIGGER wire opens it without a card.";
            two = "Lead the signal from CARD to ACCEPT again, without touching TRIGGER. No clock, no alarm.";
        } else if (phase == Phase.CHOOSE) {
            one = "You opened the reader. Which group's card do you fake?";
            two = "Then lead the card signal to ACCEPT. Don't let it touch ALARM.";
        } else {
            one = "Lead the card signal from CARD (bottom) to ACCEPT (top). A red ALARM point: 1 second to turn that wire away.";
            two = receiver ? "You carry a Reader Receiver: lead the signal to RECEIVER (yellow) too." : "";
        }
        int h = 14 + paragraphHeight(one, inner) + (two.isEmpty() ? 0 : 4 + paragraphHeight(two, inner));
        box(g, rx, 28, rw, h, frame);
        int ty = paragraph(g, one, rx + 8, 36, inner, HudStyle.WHITE);
        if (!two.isEmpty()) {
            paragraph(g, two, rx + 8, ty + 4, inner, 0x7F93A0);
        }

        String help;
        String help2;
        int colour = HudStyle.WHITE;
        if (done) {
            if (result.equals("ok")) {
                help = "READER CRACKED. Trigger button: " + ReaderTamper.cornerName(corner) + " corner (sneak + right-click).";
                help2 = receiverInstalled ? "The Receiver is in: link a Reader Remote by clicking the reader with it."
                        : "It opens as often as you like, until the owner repairs it.";
                colour = HudStyle.GREEN;
            } else if (result.equals("repaired")) {
                help = "REPAIRED: the wires are right again.";
                help2 = "The trigger button and any remote no longer work.";
                colour = HudStyle.GREEN;
            } else {
                help = "The reader raised the alarm and locked itself.";
                help2 = "The owner is warned, the security hunts you.";
                colour = HudStyle.RED;
            }
        } else if (phase == Phase.CHOOSE) {
            help = "Click a group.";
            help2 = "Esc: stop (no alarm yet)";
        } else {
            help = "Left click: turn right    Right click: turn left";
            help2 = repair ? "Esc: stop" : "Esc: give up (alarm)";
            if (signal.accepted() && signal.alarms().isEmpty() && signal.receiverNeeded() && !signal.receiverReached()) {
                help = "ACCEPT is reached, but you carry a Receiver: lead the signal to RECEIVER (yellow) too!";
                colour = 0xFFE46A;
            }
        }
        helpLines(g, help, help2, colour);
    }

    /** Links: de groepen om uit te kiezen (een boom, zoals in de app Keycards van de eigenaar). */
    private void renderChoose(GuiGraphics g, int x, int y, int w, int mouseX, int mouseY) {
        int rows = Math.max(1, groups.size());
        int visible = Math.max(1, Math.min(rows, (height - 80 - y) / ROW_H));
        box(g, x, y, w, 14 + visible * ROW_H, HudStyle.CYAN);
        for (int i = 0; i < visible; i++) {
            int index = i + scroll;
            if (index >= rows) {
                break;
            }
            int ry = y + 8 + i * ROW_H;
            boolean hover = mouseX >= x && mouseX < x + w && mouseY >= ry - 1 && mouseY < ry + ROW_H - 1;
            if (hover) {
                g.fill(x + 3, ry - 2, x + w - 3, ry + ROW_H - 2, HudStyle.argb(60, HudStyle.CYAN));
            }
            String label = groups.isEmpty() ? "Card without a group"
                    : "  ".repeat(groups.get(index).depth()) + groups.get(index).name();
            g.drawString(font, font.plainSubstrByWidth(label, w - 14), x + 8, ry,
                    HudStyle.argb(255, hover ? HudStyle.WHITE : 0xB8C8D0), false);
        }
    }

    /** Links, na het kiezen: welke kaart, en wat de aansluitpunten betekenen. */
    private void renderLegend(GuiGraphics g, int x, int y, int w, int frame) {
        int lines = 4 + (receiver ? 1 : 0) + (repair ? 1 : 0);
        box(g, x, y, w, 14 + lines * 11, frame);
        int ly = y + 8;
        if (!repair) {
            String card = group.isEmpty() ? "NO GROUP" : group.toUpperCase(Locale.ROOT);
            g.drawString(font, font.plainSubstrByWidth(card + " CARD", w - 16), x + 8, ly, HudStyle.argb(255, HudStyle.CYAN), false);
            ly += 11;
        }
        ly = legend(g, x + 8, ly, 0xE8F4FF, "CARD: start");
        ly = legend(g, x + 8, ly, 0x7CFF8A, "ACCEPT: goal");
        if (!repair) {
            ly = legend(g, x + 8, ly, 0xFF6A5A, "ALARM: never");
        }
        if (receiver) {
            ly = legend(g, x + 8, ly, 0xFFE46A, "RECEIVER: too");
        }
        if (repair) {
            legend(g, x + 8, ly, 0xFFB060, "TRIGGER: keep off");
        }
    }

    private int legend(GuiGraphics g, int x, int y, int rgb, String text) {
        g.fill(x, y + 2, x + 6, y + 6, HudStyle.argb(255, rgb));
        g.drawString(font, text, x + 10, y, HudStyle.argb(255, HudStyle.WHITE), false);
        return y + 11;
    }

    // ================================================================ Muis

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        updateHover();
    }

    private void updateHover() {
        double[] at = pixelsAt(mouseX, mouseY);
        hovered = at == null ? -1 : ReaderCircuitRenderer.cellAt(puzzle, at[0], at[1]);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        if (phase == Phase.CHOOSE) {
            int x = 8;
            int w = leftBoxWidth();
            int row = (int) Math.floor((mouseY - 28 - 8 + 1) / ROW_H) + scroll;
            if (mouseX >= x && mouseX < x + w && mouseY >= 28 + 6 && row >= 0 && row < Math.max(1, groups.size())) {
                choose(row);
            }
            return true;
        }
        updateHover();
        if (phase == Phase.PLAY && hovered >= 0) {
            turn(hovered, button == 1 ? -1 : 1);
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (phase == Phase.CHOOSE) {
            scroll = Math.max(0, Math.min(Math.max(0, groups.size() - 1), scroll - (int) Math.signum(scrollY)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** Regel {@code row} gekozen: de klok begint, en de server weet welke kaart je namaakt. */
    private void choose(int row) {
        group = groups.isEmpty() ? "" : groups.get(Math.max(0, Math.min(groups.size() - 1, row))).name();
        ticksLeft = CircuitPuzzle.circuitTicks();
        phase = Phase.PLAY;
        CompoundTag args = new CompoundTag();
        args.putString("group", group);
        PacketDistributor.sendToServer(new BypassPayload(reader, "group", args));
        play(SoundEvents.IRON_TRAPDOOR_OPEN, 1.5f, 0.5f);
    }

    /** Draait een stukje een kwart (1 = rechtsom, -1 = linksom); de server doet hetzelfde en beslist. */
    private void turn(int cell, int direction) {
        rotations[cell] = Math.floorMod(rotations[cell] + direction, 4);
        play(ModSounds.IMT_SELECT.get(), 1.7f + 0.1f * direction, 0.25f);
        boolean wasLit = signal.lit()[cell];
        signal = puzzle.signal(rotations);
        CompoundTag args = new CompoundTag();
        args.putInt("cell", cell);
        args.putInt("dir", direction);
        PacketDistributor.sendToServer(new BypassPayload(reader, "rot", args));
        if (signal.solved()) {
            phase = Phase.WAIT;
            resultTicks = 0;
            sendSolve();
            play(ModSounds.IMT_CONFIRM.get(), 1.4f, 0.6f);
        } else if (!wasLit && signal.lit()[cell]) {
            play(ModSounds.IMT_BLIP.get(), 1.8f, 0.2f);
        }
    }

    /** Meldt de server de hele stand van het circuit; die controleert het zelf en antwoordt "ok" of "retry". */
    private void sendSolve() {
        byte[] sent = new byte[rotations.length];
        for (int i = 0; i < sent.length; i++) {
            sent[i] = (byte) rotations[i];
        }
        CompoundTag args = new CompoundTag();
        args.putByteArray("rot", sent);
        PacketDistributor.sendToServer(new BypassPayload(reader, "solve", args));
    }

    // ================================================================ Elke tick

    @Override
    public void tick() {
        super.tick();
        switch (phase) {
            case CHOOSE -> {
                if (autoPlay && ++autoTicks >= 30) {
                    choose(rowOf(autoGroup));
                    autoTicks = 0;
                }
            }
            case PLAY -> {
                if (!repair) {
                    if (--ticksLeft <= 0) {
                        CompoundTag args = new CompoundTag();
                        args.putString("why", "time");
                        PacketDistributor.sendToServer(new BypassPayload(reader, "fail", args));
                        finish("time");
                        return;
                    }
                    if (!signal.alarms().isEmpty()) {
                        if (alarmTicks++ % 5 == 0) {
                            play(ModSounds.IMT_ALERT.get(), 1.6f, 0.5f);
                        }
                    } else {
                        alarmTicks = 0;
                    }
                }
                if (autoPlay && ++autoTicks >= 7) {
                    autoTicks = 0;
                    autoStep();
                }
            }
            case WAIT -> {
                if (resultTicks % 20 == 19) {
                    sendSolve(); // het "rot"-bericht kan verloren zijn: stuur de hele stand nog eens
                }
                if (++resultTicks > 100) {
                    onClose(); // geen antwoord van de server
                }
            }
            case DONE -> {
                if (++resultTicks > RESULT_TICKS) {
                    onClose();
                }
            }
        }
    }

    private int rowOf(String name) {
        for (int i = 0; i < groups.size(); i++) {
            if (groups.get(i).name().equalsIgnoreCase(name)) {
                return i;
            }
        }
        return 0;
    }

    /** De showcase: draai een stukje van de oplossing een kwart de goede kant op (van CARD naar ACCEPT). */
    private void autoStep() {
        int[] goal = puzzle.solution();
        for (int cell : puzzle.pathOrder()) {
            if (puzzle.connections(cell, rotations) != puzzle.connections(cell, goal)) {
                turn(cell, Math.floorMod(goal[cell] - rotations[cell], 4) == 3 ? -1 : 1);
                return;
            }
        }
        for (int cell = 0; cell < puzzle.cells(); cell++) {
            if (puzzle.isOnPath(cell) && puzzle.connections(cell, rotations) != puzzle.connections(cell, goal)) {
                turn(cell, Math.floorMod(goal[cell] - rotations[cell], 4) == 3 ? -1 : 1);
                return;
            }
        }
    }

    private void finish(String how) {
        finished = true;
        result = how;
        phase = Phase.DONE;
        resultTicks = 0;
        boolean good = how.equals("ok") || how.equals("repaired");
        play(good ? ModSounds.IMT_CONFIRM.get() : ModSounds.IMT_DENIED.get(), good ? 1.0f : 0.8f, 1.0f);
    }

    // ================================================================ Antwoorden van de server

    @Override
    public void onResult(CompoundTag args) {
        String how = args.getString("result");
        if (phase == Phase.DONE) {
            return;
        }
        if (how.equals("retry")) {
            phase = Phase.PLAY;
            return;
        }
        corner = args.contains("corner") ? args.getInt("corner") : -1;
        receiverInstalled = args.getBoolean("receiver");
        finish(how);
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
            PacketDistributor.sendToServer(BypassPayload.of(reader, "cancel"));
        }
    }

    // ================================================================ Voor de screenshot-rondleiding

    /** Kiest meteen deze groep (bestaat hij niet, dan de eerste). */
    public void tourChoose(String chosen) {
        if (phase == Phase.CHOOSE) {
            choose(rowOf(chosen));
        }
    }

    /** Draait zoveel keer een stukje van het pad een kwart de goede kant op (-1 = de helft van wat nog moet). */
    public void tourSolve(int steps) {
        if (steps < 0) {
            int[] goal = puzzle.solution();
            int left = 0;
            for (int cell = 0; cell < puzzle.cells(); cell++) {
                if (puzzle.isOnPath(cell) && puzzle.connections(cell, rotations) != puzzle.connections(cell, goal)) {
                    left += Math.floorMod(goal[cell] - rotations[cell], 4) == 2 ? 2 : 1;
                }
            }
            steps = left / 2;
        }
        for (int i = 0; i < steps && phase == Phase.PLAY; i++) {
            autoStep();
        }
    }

    /**
     * Laat het signaal een ALARM raken: zet het pad vanaf CARD stukje voor stukje goed, tot je een stukje zo kunt draaien
     * dat het signaal bij een ALARM komt, maar nog niet bij ACCEPT. Elke draai gaat ook naar de server (zoals bij een speler).
     */
    public void tourTouchAlarm() {
        if (phase != Phase.PLAY || repair) {
            return;
        }
        int[] goal = puzzle.solution();
        for (int cellOnPath : puzzle.pathOrder()) {
            for (int cell = 0; cell < puzzle.cells(); cell++) {
                for (int turns = 1; turns < 4; turns++) {
                    int[] trial = rotations.clone();
                    trial[cell] = Math.floorMod(trial[cell] + turns, 4);
                    CircuitPuzzle.Signal test = puzzle.signal(trial);
                    if (!test.alarms().isEmpty() && !test.accepted()) {
                        for (int i = 0; i < turns; i++) {
                            turn(cell, 1);
                        }
                        return;
                    }
                }
            }
            while (puzzle.connections(cellOnPath, rotations) != puzzle.connections(cellOnPath, goal) && phase == Phase.PLAY) {
                turn(cellOnPath, 1);
            }
        }
    }

    private static void play(SoundEvent sound, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }
}
