package com.senne.imttech.client.bypass;

import com.senne.imttech.bypass.Bypass;
import com.senne.imttech.bypass.PanelOrders;
import com.senne.imttech.client.hud.HudStyle;
import com.senne.imttech.client.zoom.BlockZoom;
import com.senne.imttech.client.zoom.BlockZoomScreen;
import com.senne.imttech.logic.CodePanelBlock;
import com.senne.imttech.logic.InputDeviceBlockEntity;
import com.senne.imttech.network.BypassPayload;
import com.senne.imttech.registry.ModSounds;
import java.util.ArrayList;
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
import org.lwjgl.glfw.GLFW;

/**
 * Een codepaneel kraken op het paneel zelf (hoofdstuk 170, jouw keuze: "op het paneel in de wereld", en "ja, net zo"
 * ingezoomd als de keycardlezer). Dit vervangt het oude scherm met de getekende toetsen (hoofdstuk 12).
 *
 * Je camera zoomt in op het echte paneel. Wat erop gebeurt, tekent het blok zelf (client/CodePanelRenderer), dus de spelers
 * in de buurt zien hetzelfde op gewone grootte:
 * <ol>
 *   <li><b>Stoffen</b>: houd de muisknop ingedrukt en beweeg over de toetsen. De toets onder je muis krijgt stof (je eigen
 *       spel laat het meteen zien; de server telt hooguit één veeg per tick). Is een toets helemaal gestoft, dan stuurt de
 *       server zijn afdrukken naar iedereen in de buurt: op de cijfers van de code vingerafdrukken (dikker als het cijfer er
 *       vaker in zit).</li>
 *   <li><b>De volgorde</b>: zijn alle tien cijfers gestoft, dan klik je een volgorde op de toetsen (alleen cijfers met
 *       afdrukken tellen), C wist, OK laat de kit hem proberen. De server zegt hoeveel cijfers op de goede plek staan; je
 *       hoort evenveel klikjes, en rechts staat hoeveel volgordes nog kunnen.</li>
 * </ol>
 * Esc geeft het op: met het alarm als je al begon te stoffen (dan heb je iets gezien), anders zonder.
 */
public class PanelZoomScreen extends BlockZoomScreen implements BypassScreen {
    private enum Phase { DUST, ORDER, WAIT, DONE }

    /** Het kastje van een paneel is 12 pixels hoog: zo hoog moet het beeld zijn (met wat rand). */
    private static final double FACE_HEIGHT = 12.0 / 16.0;
    private static final int RESULT_TICKS = 70;

    /** Voor de showcase: het scherm speelt zichzelf (stoffen, raden). */
    public static boolean autoPlay;

    private final BlockPos panel;
    private final String panelName;
    private final int length;
    private int triesLeft;
    private Phase phase = Phase.DUST;
    /** Stof dat je eigen spel al toont terwijl de server het nog telt (per toets, 0 tot 1). */
    private final float[] localDust = new float[CodePanelBlock.KEY_COUNT];
    private boolean brushing;
    private double mouseX;
    private double mouseY;
    private int hovered = -1;
    private int dustedTicks;
    /** De afdrukken per cijfer 0-9, zodra alles gestoft is (zoals het blok ze laat zien). */
    private final int[] prints = new int[10];
    private String typed = "";
    private final List<PanelOrders.Try> tries = new ArrayList<>();
    private long possible = -1;
    private int clicksToPlay;
    private int clickTimer;
    private String result = "";
    private String cracked = "";
    private int resultTicks;
    private boolean finished;
    private int autoTicks;
    /** De showcase: de volgorde die hij nu intikt, en hoeveel cijfers daarvan al. */
    private String autoOrder = "";
    private int autoTyped;

    public PanelZoomScreen(BlockPos panel, String panelName, int length, int triesLeft) {
        super(Component.literal(panelName), view(panel));
        this.panel = panel;
        this.panelName = panelName;
        this.length = length;
        this.triesLeft = triesLeft;
    }

    /** Recht voor de voorkant van het kastje: die ligt 6 pixels uit het midden van het blok, aan de kant van de muur. */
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
        return panel;
    }

    // ================================================================ Voor de tekenaar van het blok

    /** Het stof dat jouw spel al toont op deze toets van dit paneel (0 als je dit paneel niet aan het kraken bent). */
    public static float localDust(BlockPos pos, int key) {
        return Minecraft.getInstance().screen instanceof PanelZoomScreen screen && screen.panel.equals(pos)
                && key >= 0 && key < screen.localDust.length ? screen.localDust[key] : 0.0f;
    }

    /** De toets onder je muis op dit paneel, of -1 (niet aan het kraken, of je muis staat ernaast). */
    public static int hoveredKey(BlockPos pos) {
        return Minecraft.getInstance().screen instanceof PanelZoomScreen screen && screen.panel.equals(pos)
                && screen.phase != Phase.DONE ? screen.hovered : -1;
    }

    private InputDeviceBlockEntity panelEntity() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.getBlockEntity(panel) instanceof InputDeviceBlockEntity device ? device : null;
    }

    private long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0 : mc.level.getGameTime();
    }

    /** Het stof op deze toets zoals jij het ziet: wat de server zegt, of wat je eigen spel al toont. */
    private float dustOn(int key) {
        InputDeviceBlockEntity device = panelEntity();
        return Math.max(localDust[key], device == null ? 0.0f : device.dust(key, now()));
    }

    private static boolean isDigit(int key) {
        return key >= 0 && key != CodePanelBlock.KEY_CLEAR && key != CodePanelBlock.KEY_OK;
    }

    private static int digitOf(int key) {
        return isDigit(key) ? CodePanelBlock.keyText(key).charAt(0) - '0' : -1;
    }

    private int dustedDigits() {
        InputDeviceBlockEntity device = panelEntity();
        int done = 0;
        for (int key = 0; key < CodePanelBlock.KEY_COUNT; key++) {
            if (isDigit(key) && device != null && device.dusted(key, now())) {
                done++;
            }
        }
        return done;
    }

    // ================================================================ Tekenen

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int frame = phase == Phase.DONE ? (result.equals("cracked") ? HudStyle.GREEN : HudStyle.RED) : HudStyle.CYAN;
        titleBar(g, "BYPASS > " + panelName.toUpperCase(Locale.ROOT), "CODE: " + length + (length == 1 ? " digit" : " digits"), frame);

        // Links: wat je nu intikt (het paneel zelf toont alleen groene puntjes, net als voor een gewone code).
        int lx = 8;
        int lw = Math.max(80, width * 30 / 100 - 16);
        box(g, lx, 28, lw, 34, frame);
        g.drawString(font, "YOUR ORDER", lx + 8, 33, HudStyle.argb(255, 0x7F93A0), false);
        String shown = phase == Phase.DONE && !cracked.isEmpty() ? cracked : typed;
        StringBuilder slots = new StringBuilder();
        for (int i = 0; i < length; i++) {
            slots.append(i < shown.length() ? shown.charAt(i) : '_');
            if (i < length - 1) {
                slots.append(' ');
            }
        }
        g.drawString(font, slots.toString(), lx + 8, 46, HudStyle.argb(255, phase == Phase.DONE && result.equals("cracked")
                ? HudStyle.GREEN : HudStyle.WHITE), false);

        // Rechts: uitleg, of je pogingen.
        int rx = boxLeft();
        int rw = boxWidth();
        int inner = rw - 16;
        if (phase == Phase.DUST) {
            String one = "Fingers leave grease on the keys they press.";
            String two = "Hold the mouse button and brush powder over every number key.";
            int h = 14 + paragraphHeight(one, inner) + 4 + paragraphHeight(two, inner) + 34;
            box(g, rx, 28, rw, h, frame);
            int ty = paragraph(g, one, rx + 8, 36, inner, HudStyle.WHITE);
            ty = paragraph(g, two, rx + 8, ty + 4, inner, 0x7F93A0);
            int done = dustedDigits();
            g.drawString(font, "Keys dusted: " + done + " / 10", rx + 8, ty + 8, HudStyle.argb(255, HudStyle.CYAN), false);
            HudStyle.bar(g, rx + 8, ty + 20, inner, 4, done / 10f, HudStyle.CYAN);
        } else {
            renderOrder(g, rx, 28, rw, frame);
        }

        // Onderaan: wat je kunt doen, of hoe het afliep.
        String one;
        String two;
        int colour = HudStyle.WHITE;
        if (phase == Phase.DONE) {
            boolean ok = result.equals("cracked");
            one = ok ? "CODE CRACKED: " + cracked + ". The kit typed it in." : "The panel locked itself and raised the alarm.";
            two = ok ? "Remember it: next time you just type it." : "The owner is warned, the security hunts you.";
            colour = ok ? HudStyle.GREEN : HudStyle.RED;
        } else if (phase == Phase.DUST) {
            one = "Hold the mouse button and move over the keys.";
            two = "Esc: give up (alarm once you started brushing)";
        } else {
            one = "Click the keys: only digits with prints count. OK lets the kit try the order.";
            two = "Digits, Enter = OK, Backspace = C    Esc: give up (alarm)";
        }
        helpLines(g, one, two, colour);
    }

    /** Het vak met je pogingen: per poging de volgorde en hoeveel er goed stonden, wat er nog kan, en je pogingen. */
    private void renderOrder(GuiGraphics g, int rx, int ty, int rw, int frame) {
        int rows = Math.min(tries.size(), 6);
        int h = 30 + rows * 11 + 36;
        box(g, rx, ty, rw, h, frame);
        int y = ty + 8;
        g.drawString(font, "The kit hears one click per digit", rx + 8, y, HudStyle.argb(255, HudStyle.WHITE), false);
        g.drawString(font, "in the right place.", rx + 8, y + 10, HudStyle.argb(255, HudStyle.WHITE), false);
        y += 24;
        for (int i = Math.max(0, tries.size() - rows); i < tries.size(); i++) {
            PanelOrders.Try attempt = tries.get(i);
            String code = String.join(" ", attempt.code().split(""));
            int colour = attempt.right() == length ? HudStyle.GREEN : HudStyle.WHITE;
            g.drawString(font, code, rx + 8, y, HudStyle.argb(255, colour), false);
            String right = attempt.right() + " right";
            g.drawString(font, right, rx + rw - 8 - font.width(right), y, HudStyle.argb(255, HudStyle.CYAN), false);
            y += 11;
        }
        y += 4;
        String orders = possible < 0 ? "" : "Possible orders: " + possible;
        g.drawString(font, orders, rx + 8, y, HudStyle.argb(255, 0x7F93A0), false);
        g.drawString(font, "Tries left: " + triesLeft, rx + 8, y + 11,
                HudStyle.argb(255, triesLeft <= 1 ? HudStyle.RED : HudStyle.ORANGE), false);
    }

    // ================================================================ Muis en toetsen

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        updateHover();
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        updateHover();
        return true;
    }

    private void updateHover() {
        double[] at = pixelsAt(mouseX, mouseY);
        hovered = at == null ? -1 : CodePanelBlock.keyAtPixels(at[0], at[1]);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        updateHover();
        if (phase == Phase.DUST) {
            brushing = true;
            return true;
        }
        if (phase == Phase.ORDER && hovered >= 0) {
            press(hovered);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        brushing = false;
        return true;
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (phase == Phase.ORDER && codePoint >= '0' && codePoint <= '9') {
            press(CodePanelBlock.keyOf(codePoint));
            return true;
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (phase == Phase.ORDER) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                press(CodePanelBlock.KEY_OK);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                press(CodePanelBlock.KEY_CLEAR);
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /**
     * Een toets op het paneel: de server laat hem oplichten (voor iedereen) en houdt de volgorde bij; jouw spel toont alvast
     * wat je typt. OK met een volle rij: wachten op de kit.
     */
    private void press(int key) {
        if (phase != Phase.ORDER || key < 0) {
            return;
        }
        int digit = digitOf(key);
        if (key == CodePanelBlock.KEY_CLEAR) {
            typed = "";
        } else if (key == CodePanelBlock.KEY_OK) {
            if (typed.length() == length) {
                phase = Phase.WAIT;
                resultTicks = 0;
            }
        } else if (digit >= 0 && prints[digit] > 0 && typed.length() < length) {
            typed += (char) ('0' + digit);
        }
        CompoundTag args = new CompoundTag();
        args.putInt("key", key);
        PacketDistributor.sendToServer(new BypassPayload(panel, "key", args));
        if (key == CodePanelBlock.KEY_OK && phase != Phase.WAIT) {
            typed = "";
        }
    }

    // ================================================================ Elke tick

    @Override
    public void tick() {
        super.tick();
        if (clicksToPlay > 0 && --clickTimer <= 0) {
            clicksToPlay--;
            clickTimer = 4;
            play(SoundEvents.UI_BUTTON_CLICK.value(), 1.8f, 0.35f);
        }
        switch (phase) {
            case DUST -> tickDust();
            case ORDER -> {
                if (autoPlay) {
                    tickAutoOrder();
                }
            }
            case WAIT -> {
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

    private void tickDust() {
        if (autoPlay) {
            // De showcase veegt van links naar rechts over alle toetsen.
            hovered = (autoTicks++ / 4) % CodePanelBlock.KEY_COUNT;
            brushing = true;
        }
        if (brushing && hovered >= 0 && dustOn(hovered) < 1.0f) {
            localDust[hovered] = Math.min(1.0f, localDust[hovered] + Bypass.DUST_PER_TICK);
            CompoundTag args = new CompoundTag();
            args.putInt("key", hovered);
            PacketDistributor.sendToServer(new BypassPayload(panel, "dust", args));
            if (autoTicks % 4 == 0 || !autoPlay) {
                play(SoundEvents.BRUSH_GENERIC, 1.2f, 0.25f);
            }
        }
        if (dustedDigits() == 10 && ++dustedTicks >= 20) {
            InputDeviceBlockEntity device = panelEntity();
            for (int key = 0; key < CodePanelBlock.KEY_COUNT; key++) {
                int digit = digitOf(key);
                if (digit >= 0 && device != null) {
                    prints[digit] = device.prints(key, now());
                }
            }
            possible = PanelOrders.count(prints, length, tries);
            phase = Phase.ORDER;
            brushing = false;
            autoTicks = 0;
            play(ModSounds.IMT_CONFIRM.get(), 1.3f, 0.5f);
        }
    }

    /** De showcase raadt zelf: steeds een volgorde die nog kan, cijfer voor cijfer op de toetsen. */
    private void tickAutoOrder() {
        if (++autoTicks < 8) {
            return;
        }
        autoTicks = 0;
        if (autoOrder.isEmpty()) {
            String next = PanelOrders.firstPossible(prints, length, tries);
            if (next == null) {
                return;
            }
            autoOrder = next;
            autoTyped = 0;
        }
        if (autoTyped < autoOrder.length()) {
            press(CodePanelBlock.keyOf(autoOrder.charAt(autoTyped++)));
        } else {
            autoOrder = "";
            press(CodePanelBlock.KEY_OK);
        }
    }

    // ================================================================ Antwoorden van de server

    /** De server probeerde je volgorde: zoveel cijfers stonden goed. */
    public void onGuess(String code, int right, int left) {
        if (phase != Phase.WAIT) {
            return;
        }
        tries.add(new PanelOrders.Try(code, right));
        triesLeft = left;
        possible = PanelOrders.count(prints, length, tries);
        typed = "";
        clicksToPlay = right;
        clickTimer = 6;
        phase = Phase.ORDER;
        if (right == 0) {
            play(ModSounds.IMT_DENIED.get(), 1.2f, 0.3f);
        }
    }

    @Override
    public void onResult(CompoundTag args) {
        if (phase == Phase.DONE) {
            return;
        }
        finished = true;
        result = args.getString("result");
        cracked = args.getString("code");
        if (result.equals("cracked")) {
            tries.add(new PanelOrders.Try(cracked, length));
            clicksToPlay = length;
            clickTimer = 6;
            play(ModSounds.IMT_CONFIRM.get(), 1.0f, 1.0f);
        } else {
            play(ModSounds.IMT_DENIED.get(), 0.8f, 1.0f);
        }
        phase = Phase.DONE;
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
            PacketDistributor.sendToServer(BypassPayload.of(panel, "cancel"));
        }
    }

    // ================================================================ Voor de screenshot-rondleiding

    /**
     * Toont zoveel toetsen alvast als gestoft in je eigen spel (in de volgorde 1, 2, 3, ...). Alleen het beeld: de rondleiding
     * stoft ze op de server zelf (InputDeviceBlockEntity.addDust), want de server telt maar één veeg per tick.
     */
    public void tourDust(int keys) {
        for (int key = 0; key < Math.min(keys, CodePanelBlock.KEY_COUNT); key++) {
            localDust[key] = 1.0f;
        }
    }

    /** Typt deze cijfers op de toetsen (eerst C: wat er stond, gaat weg). Pas als alles gestoft is. */
    public void tourType(String digits) {
        if (phase != Phase.ORDER) {
            return;
        }
        press(CodePanelBlock.KEY_CLEAR);
        for (char digit : digits.toCharArray()) {
            press(CodePanelBlock.keyOf(digit));
        }
    }

    /** Laat de kit de volgorde proberen die er nu staat (OK). */
    public void tourTry() {
        press(CodePanelBlock.KEY_OK);
    }

    /** Zet de muis van de rondleiding op deze toets (de toets licht op, zoals bij een echte muis). */
    public void tourHover(int key) {
        hovered = key;
    }

    /** Waar de muis voor de rondleiding naartoe gaat: het midden van deze toets op je scherm. */
    public int[] tourKeyOnScreen(int key) {
        BlockZoom.View current = view;
        Vec3 centre = CodePanelBlock.keyCentre(current.facing(), panel, key);
        Direction right = current.right();
        double across = (centre.x - current.target().x) * right.getStepX() + (centre.z - current.target().z) * right.getStepZ();
        double up = centre.y - current.target().y;
        double half = current.halfHeight();
        double aspect = width / (double) height;
        int x = (int) Math.round((across / (half * aspect) + 1.0) / 2.0 * width);
        int y = (int) Math.round((1.0 - up / half) / 2.0 * height);
        return new int[] {x, y};
    }

    private static void play(SoundEvent sound, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }
}
