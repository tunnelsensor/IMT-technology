package com.senne.imttech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.senne.imttech.bypass.BypassKitItem;
import com.senne.imttech.client.hud.HudStyle;
import com.senne.imttech.logic.CodePanelBlock;
import com.senne.imttech.logic.InputDeviceBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.joml.Matrix4f;

/**
 * Wat er op een codepaneel beweegt (hoofdstuk 163, jouw wens: "je moet ipv een code GUI openen de code ingeven door visueel er
 * op de klikken"). De toetsen met hun cijfers staan op het plaatje van het blok zelf; hier komt bovenop:
 * <ul>
 *   <li>de toets waar JIJ naar kijkt licht zacht op (alleen in je eigen spel), zodat je ziet wat een klik gaat doen;</li>
 *   <li>een toets die net ingedrukt werd, flitst even (voor iedereen in de buurt: de server zegt welke, zie
 *       CodePanelBlock.press);</li>
 *   <li>op het schermpje een groen blokje voor elk cijfer dat er nu staat (nooit de cijfers zelf: die kent je spel niet).</li>
 * </ul>
 * Dit hangt aan elk invoerapparaat (lezers, knoppen en hendels delen hun "binnenkant" met het paneel); voor alles wat geen
 * codepaneel is, doen we niets.
 *
 * We tekenen in de ruimte van een paneel dat naar het zuiden kijkt, in pixels van het blok: x van links naar rechts voor wie
 * ervoor staat, y omhoog, en de voorkant van het kastje op z = 2 (het is 2 pixels dik). Dat is dezelfde maat als
 * CodePanelBlock.keyAt, maar die telt van boven naar beneden.
 */
public class CodePanelRenderer implements BlockEntityRenderer<InputDeviceBlockEntity> {
    /** De voorkant van het kastje, en hoe ver daarvoor we tekenen (net genoeg om er niet doorheen te flikkeren). */
    private static final float FRONT = 2.0f;
    private static final float LIFT = 0.04f;
    /** Zo lang (ticks) flitst een ingedrukte toets. */
    private static final int FLASH_TICKS = 4;
    /** Een toets is iets kleiner dan zijn vakje (tussen de toetsen zit een voeg van een kwart pixel). */
    private static final float KEY_FACE = 1.25f;
    /** Het schermpje: waar het eerste blokje begint (van links, en van boven af geteld), hoe groot het is en hoe ver ze uit elkaar staan. */
    private static final float DOTS_LEFT = 5.95f;
    private static final float DOTS_TOP = 4.2f;
    private static final float DOT_SIZE = 0.28f;
    private static final float DOT_STEP = 0.4f;

    public CodePanelRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(InputDeviceBlockEntity device, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = device.getBlockState();
        // Hoofdstuk 171: een keycardlezer met een open circuit, of gekraakt.
        if (state.getBlock() instanceof com.senne.imttech.logic.KeycardReaderBlock) {
            com.senne.imttech.client.bypass.ReaderCircuitRenderer.render(device, pose, buffers);
            return;
        }
        if (!(state.getBlock() instanceof CodePanelBlock) || device.getLevel() == null) {
            return;
        }
        long now = device.getLevel().getGameTime();
        int hovered = hoveredKey(device, state);
        int lit = device.litKey(now, FLASH_TICKS);
        int digits = device.shownDigits(now);
        boolean dusty = hasDust(device, now);
        if (hovered < 0 && lit < 0 && digits <= 0 && !dusty) {
            return;
        }
        Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.translate(-0.5, 0, -0.5);
        pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
        Matrix4f matrix = pose.last().pose();
        VertexConsumer flat = buffers.getBuffer(RenderType.textBackground());
        if (dusty) {
            dust(flat, matrix, device, now);
        }
        if (hovered >= 0 && hovered != lit) {
            key(flat, matrix, hovered, HudStyle.argb(70, HudStyle.WHITE));
        }
        if (lit >= 0) {
            key(flat, matrix, lit, HudStyle.argb(190, HudStyle.CYAN));
        }
        for (int i = 0; i < Math.min(digits, CodePanelBlock.MAX_CODE); i++) {
            float left = DOTS_LEFT + i * DOT_STEP;
            quad(flat, matrix, left, 16 - DOTS_TOP - DOT_SIZE, left + DOT_SIZE, 16 - DOTS_TOP, HudStyle.argb(255, HudStyle.GREEN));
        }
        pose.popPose();
    }

    /**
     * De toets waar de speler nu naar kijkt (binnen bereik, zonder scherm open), of -1. Met de Bypass Kit in je hand geen;
     * kraak je dit paneel ingezoomd (hoofdstuk 170), dan de toets onder je muis.
     */
    private static int hoveredKey(InputDeviceBlockEntity device, BlockState state) {
        int zoomed = com.senne.imttech.client.bypass.PanelZoomScreen.hoveredKey(device.getBlockPos());
        if (zoomed >= 0) {
            return zoomed;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || !(mc.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(device.getBlockPos())
                || mc.player.getMainHandItem().getItem() instanceof BypassKitItem) {
            return -1;
        }
        return CodePanelBlock.keyAt(state, device.getBlockPos(), hit);
    }

    // ================================================================ Stof en afdrukken (hoofdstuk 170)

    /** Het poeder van de Bypass Kit: licht grijsbeige, met korreltjes. */
    private static final int POWDER = 0xD8D2C4;
    /** Vet van vingers, zichtbaar in het poeder. */
    private static final int GREASE = 0x4A4438;

    /** Ligt er stof op een toets (van de server, of wat je eigen spel al toont terwijl je stoft)? */
    private static boolean hasDust(InputDeviceBlockEntity device, long now) {
        for (int key = 0; key < CodePanelBlock.KEY_COUNT; key++) {
            if (dustOn(device, key, now) > 0.0f) {
                return true;
            }
        }
        return false;
    }

    private static float dustOn(InputDeviceBlockEntity device, int key, long now) {
        return Math.max(device.dust(key, now),
                com.senne.imttech.client.bypass.PanelZoomScreen.localDust(device.getBlockPos(), key));
    }

    /**
     * Op elke toets met stof een laagje poeder met korreltjes, en op een helemaal gestofte toets de afdrukken die de server
     * stuurde: ringetjes van vet, een tweede (verschoven) afdruk als het cijfer er twee keer in zit, en een derde als het er
     * vaker in zit.
     */
    private static void dust(VertexConsumer flat, Matrix4f matrix, InputDeviceBlockEntity device, long now) {
        for (int key = 0; key < CodePanelBlock.KEY_COUNT; key++) {
            float amount = dustOn(device, key, now);
            if (amount <= 0.0f) {
                continue;
            }
            float left = CodePanelBlock.KEYS_LEFT + (key % CodePanelBlock.COLUMNS) * CodePanelBlock.KEY_SIZE;
            float top = 16 - (CodePanelBlock.KEYS_TOP + (key / CodePanelBlock.COLUMNS) * CodePanelBlock.KEY_SIZE);
            quadAt(flat, matrix, left, top - KEY_FACE, left + KEY_FACE, top, HudStyle.argb(Math.round(120 * amount), POWDER), 0.015f);
            // Korreltjes: altijd op dezelfde plekjes per toets (anders schittert het), meer naarmate er meer stof ligt.
            int grains = Math.round(14 * amount);
            for (int i = 0; i < grains; i++) {
                int seed = key * 31 + i * 17;
                float gx = left + 0.1f + ((seed * 7) % 15) / 15.0f * (KEY_FACE - 0.3f);
                float gy = top - 0.1f - ((seed * 11) % 15) / 15.0f * (KEY_FACE - 0.3f);
                quadAt(flat, matrix, gx, gy - 0.12f, gx + 0.12f, gy, HudStyle.argb(Math.round(200 * amount), 0xF2EEE4), 0.02f);
            }
            int prints = device.prints(key, now);
            if (prints > 0 && amount >= 0.9f) {
                float cx = left + KEY_FACE / 2;
                float cy = top - KEY_FACE / 2;
                float s = KEY_FACE / 1.75f;
                print(flat, matrix, cx - 0.1f * s, cy + 0.05f * s, amount, s);
                if (prints >= 2) {
                    print(flat, matrix, cx + 0.22f * s, cy - 0.2f * s, amount, s);
                }
                if (prints >= 3) {
                    print(flat, matrix, cx - 0.3f * s, cy - 0.3f * s, amount, s);
                }
            }
        }
    }

    /** Een vingerafdruk: drie ovale ringetjes van korte streepjes vet, rond (cx, cy). */
    private static void print(VertexConsumer flat, Matrix4f matrix, float cx, float cy, float amount, float scale) {
        int argb = HudStyle.argb(Math.round(170 * amount), GREASE);
        for (int ring = 1; ring <= 3; ring++) {
            float rx = 0.15f * ring * scale;
            float ry = 0.2f * ring * scale;
            int pieces = 6 + ring * 4;
            for (int i = 0; i < pieces; i++) {
                double angle = Math.PI * 2 * i / pieces;
                float x = cx + (float) Math.cos(angle) * rx;
                float y = cy + (float) Math.sin(angle) * ry;
                float half = 0.05f * scale;
                quadAt(flat, matrix, x - half, y - half, x + half, y + half, argb, 0.03f);
            }
        }
    }

    /** Zoals quad, maar op een eigen hoogte boven de voorkant (stof onder de afdrukken, alles onder het oplichten). */
    private static void quadAt(VertexConsumer flat, Matrix4f matrix, float x0, float y0, float x1, float y1, int argb, float lift) {
        float z = FRONT + lift;
        flat.addVertex(matrix, x0, y0, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        flat.addVertex(matrix, x1, y0, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        flat.addVertex(matrix, x1, y1, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        flat.addVertex(matrix, x0, y1, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
    }

    /** Een doorschijnend vlakje over deze toets. */
    private static void key(VertexConsumer flat, Matrix4f matrix, int key, int argb) {
        float left = CodePanelBlock.KEYS_LEFT + (key % CodePanelBlock.COLUMNS) * CodePanelBlock.KEY_SIZE;
        float top = 16 - (CodePanelBlock.KEYS_TOP + (key / CodePanelBlock.COLUMNS) * CodePanelBlock.KEY_SIZE);
        quad(flat, matrix, left, top - KEY_FACE, left + KEY_FACE, top, argb);
    }

    /** Een plat vlakje net voor de voorkant, altijd even licht (het is een lampje, geen verf). Tegen de klok in, van voren gezien. */
    private static void quad(VertexConsumer flat, Matrix4f matrix, float x0, float y0, float x1, float y1, int argb) {
        float z = FRONT + LIFT;
        flat.addVertex(matrix, x0, y0, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        flat.addVertex(matrix, x1, y0, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        flat.addVertex(matrix, x1, y1, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        flat.addVertex(matrix, x0, y1, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
    }
}
