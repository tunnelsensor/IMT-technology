package com.senne.imttech.client.bypass;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.senne.imttech.bypass.CircuitPuzzle;
import com.senne.imttech.client.hud.HudStyle;
import com.senne.imttech.logic.InputDeviceBlockEntity;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
import org.jetbrains.annotations.Nullable;

/**
 * Het circuit in een keycardlezer, getekend op het blok zelf (hoofdstuk 171, jouw wens: "realistisch, met kleuren rood,
 * geel, blauw, groen en niet in hologramstijl, en het gaat niet buiten het paneel"). Wie de lezer kraakt, ziet het
 * ingezoomd (ReaderZoomScreen); wie in de buurt staat, ziet hetzelfde live op gewone grootte (de server stuurt hoe elk stukje
 * gedraaid is, zie InputDeviceBlockEntity.setCircuit).
 *
 * In de lezer zit een donkergroene printplaat met het raster rechtop: CARD onderaan (de kaart komt van onder), ACCEPT
 * bovenaan. Elk stukje is een echte draad met isolatie in een van vier kleuren (de kleur verklapt niets), met een soldeerpunt
 * in het midden; waar het signaal loopt, brandt een lampje. De aansluitpunten zitten aan de rand: CARD (wit), ACCEPT
 * (groen), ALARM (rood), RECEIVER (geel, met een antenne) en bij het repareren TRIGGER (oranje).
 *
 * Een gekraakte lezer met het deksel dicht heeft een smalle donkere spleet langs zijn rechterrand en een geel draadje dat
 * eronder uitsteekt (de vonkjes komen van KeycardReaderBlock.animateTick).
 *
 * We tekenen zoals CodePanelRenderer: in pixels van het blok, in de ruimte van een lezer die naar het zuiden kijkt (x van
 * links naar rechts voor wie ervoor staat, y omhoog), met de voorkant van het kastje op z = 2.
 */
public final class ReaderCircuitRenderer {
    private ReaderCircuitRenderer() {}

    private static final float FRONT = 2.0f;
    /** De voorkant van de lezer, in pixels: van links 5 tot 11, van onder 3 tot 13. */
    private static final float LEFT = 5.0f;
    private static final float RIGHT = 11.0f;
    private static final float BOTTOM = 3.0f;
    private static final float TOP = 13.0f;
    /** Vast palet: een kabel zonder stroom is koper, met stroom geel; bron, doelen en alarm hebben elk hun eigen kleur. */
    private static final int WIRE_OFF = 0x9A6232;
    private static final int WIRE_ON = 0xFFD23F;
    private static final int BOARD = 0x123A22;
    private static final int COVER = 0x3A3F46;

    /** Een paar rasters onthouden: uit hetzelfde getal komt hetzelfde raster, en elk beeld opnieuw rekenen is zonde. */
    private static final Map<Long, CircuitPuzzle> PUZZLES = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, CircuitPuzzle> eldest) {
            return size() > 8;
        }
    };

    /** Het raster van dit getal en deze soort (1 = een hack, 2 = met een Receiver, 3 = een reparatie). */
    public static CircuitPuzzle puzzle(long seed, int mode) {
        return PUZZLES.computeIfAbsent(seed * 4 + mode, key -> mode == 3 ? CircuitPuzzle.repair(seed)
                : CircuitPuzzle.generate(seed, mode == 2));
    }

    // ================================================================ Waar een vakje zit

    /** Hoe groot een vakje is (pixels): het raster past rechtop in de 6 bij 8 pixels van de printplaat. */
    public static float cell(CircuitPuzzle puzzle) {
        return Math.min(6.0f / puzzle.rows(), 8.0f / puzzle.columns());
    }

    /** Links (x) en onder (y) van het raster, in pixels. */
    private static float gridLeft(CircuitPuzzle puzzle) {
        return 8.0f - puzzle.rows() * cell(puzzle) / 2.0f;
    }

    private static float gridBottom(CircuitPuzzle puzzle) {
        return 8.0f - puzzle.columns() * cell(puzzle) / 2.0f;
    }

    /**
     * Welk vakje ligt er op deze plek van de voorkant ({@code u} van links, {@code v} van boven, in pixels zoals
     * BlockZoom.pixels ze geeft)? -1 = naast het raster.
     */
    public static int cellAt(CircuitPuzzle puzzle, double u, double v) {
        float size = cell(puzzle);
        double y = 16.0 - v;
        int row = (int) Math.floor((u - gridLeft(puzzle)) / size);
        int column = (int) Math.floor((y - gridBottom(puzzle)) / size);
        if (row < 0 || row >= puzzle.rows() || column < 0 || column >= puzzle.columns()) {
            return -1;
        }
        return row * puzzle.columns() + column;
    }

    // ================================================================ Tekenen

    /** Tekent wat er op deze lezer te zien is (niets, als hij heel en dicht is). */
    public static void render(InputDeviceBlockEntity device, PoseStack pose, MultiBufferSource buffers) {
        int mode = device.circuitMode();
        long seed = device.circuitSeed();
        int[] rotations = device.circuitRotations();
        int hovered = -1;
        if (Minecraft.getInstance().screen instanceof ReaderZoomScreen screen && screen.device().equals(device.getBlockPos())
                && screen.showsCircuit()) {
            mode = screen.mode();
            seed = screen.seed();
            rotations = screen.rotations();
            hovered = screen.hoveredCell();
        }
        boolean tampered = device.tampered();
        if (mode == 0 && !tampered) {
            return;
        }
        BlockState state = device.getBlockState();
        Direction facing = state.hasProperty(HorizontalDirectionalBlock.FACING)
                ? state.getValue(HorizontalDirectionalBlock.FACING) : Direction.NORTH;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.translate(-0.5, 0, -0.5);
        pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
        Matrix4f matrix = pose.last().pose();
        VertexConsumer flat = buffers.getBuffer(RenderType.textBackground());
        if (mode == 0) {
            // Dicht, maar gekraakt: het deksel sluit niet meer: langs de rechterrand zie je de groene printplaat door een
            // spleet, en onderaan steekt een geel draadje uit.
            quad(flat, matrix, RIGHT - 0.75f, BOTTOM + 0.5f, RIGHT - 0.45f, TOP - 0.5f, HudStyle.argb(255, 0x2A7A46), 0.02f);
            quad(flat, matrix, RIGHT - 1.4f, BOTTOM - 0.5f, RIGHT - 1.1f, BOTTOM + 0.7f, HudStyle.argb(255, 0xE0B32A), 0.05f);
        } else {
            CircuitPuzzle puzzle = puzzle(seed, mode);
            if (rotations.length == puzzle.cells()) {
                board(flat, matrix, puzzle, rotations, hovered, device.getLevel() == null ? 0 : device.getLevel().getGameTime());
            }
        }
        pose.popPose();
    }

    private static void board(VertexConsumer flat, Matrix4f matrix, CircuitPuzzle puzzle, int[] rotations, int hovered, long now) {
        // Het open deksel: scharniert aan de linkerkant naar je toe.
        sideQuad(flat, matrix, LEFT, BOTTOM, TOP, FRONT, FRONT + 6.0f, HudStyle.argb(255, COVER));
        // De printplaat.
        quad(flat, matrix, LEFT, BOTTOM, RIGHT, TOP, HudStyle.argb(255, BOARD), 0.01f);
        CircuitPuzzle.Signal signal = puzzle.signal(rotations);
        float size = cell(puzzle);
        float half = size / 2;
        float wire = size * 0.24f;
        for (int cell = 0; cell < puzzle.cells(); cell++) {
            float[] centre = centre(puzzle, cell);
            int mask = puzzle.connections(cell, rotations);
            int shade = signal.lit()[cell] ? WIRE_ON : WIRE_OFF;
            for (int side : CircuitPuzzle.SIDES) {
                if ((mask & side) == 0) {
                    continue;
                }
                float[] to = step(side, half);
                float x0 = Math.min(centre[0], centre[0] + to[0]) - (to[0] == 0 ? wire / 2 : 0);
                float x1 = Math.max(centre[0], centre[0] + to[0]) + (to[0] == 0 ? wire / 2 : 0);
                float y0 = Math.min(centre[1], centre[1] + to[1]) - (to[1] == 0 ? wire / 2 : 0);
                float y1 = Math.max(centre[1], centre[1] + to[1]) + (to[1] == 0 ? wire / 2 : 0);
                quad(flat, matrix, x0, y0, x1, y1, HudStyle.argb(255, shade), 0.02f);
            }
            // Het soldeerpunt en het lampje.
            float dot = size * 0.17f;
            quad(flat, matrix, centre[0] - dot, centre[1] - dot, centre[0] + dot, centre[1] + dot, HudStyle.argb(255, 0x9AA0A6), 0.03f);
            if (signal.lit()[cell]) {
                float led = size * 0.09f;
                quad(flat, matrix, centre[0] - led, centre[1] - led, centre[0] + led, centre[1] + led, HudStyle.argb(255, 0xB8FFB0), 0.04f);
            }
        }
        if (hovered >= 0 && hovered < puzzle.cells()) {
            // De rand van het vakje onder de muis, bovenop alles (hoger dan de kabels, de punten en de alarmgloed).
            float[] centre = centre(puzzle, hovered);
            float edge = Math.max(0.25f, size * 0.07f);
            float x0 = centre[0] - half;
            float x1 = centre[0] + half;
            float y0 = centre[1] - half;
            float y1 = centre[1] + half;
            int white = HudStyle.argb(255, 0xFFFFFF);
            quad(flat, matrix, x0, y0, x1, y0 + edge, white, 0.1f);
            quad(flat, matrix, x0, y1 - edge, x1, y1, white, 0.1f);
            quad(flat, matrix, x0, y0, x0 + edge, y1, white, 0.1f);
            quad(flat, matrix, x1 - edge, y0, x1, y1, white, 0.1f);
        }
        // De aansluitpunten aan de rand.
        terminal(flat, matrix, puzzle, new CircuitPuzzle.Terminal(puzzle.cardRow() * puzzle.columns(), CircuitPuzzle.W), 0xE8F4FF);
        terminal(flat, matrix, puzzle, new CircuitPuzzle.Terminal(puzzle.acceptRow() * puzzle.columns() + puzzle.columns() - 1,
                CircuitPuzzle.E), signal.accepted() ? 0x7CFF8A : 0x2F9A47);
        boolean blink = (now / 4) % 2 == 0;
        for (CircuitPuzzle.Terminal alarm : puzzle.alarms()) {
            boolean hit = signal.alarms().contains(alarm);
            terminal(flat, matrix, puzzle, alarm, hit && blink ? 0xFF6A5A : 0xA8231B);
        }
        if (puzzle.receiver() != null) {
            terminal(flat, matrix, puzzle, puzzle.receiver(), signal.receiverReached() ? 0xFFE46A : 0xC89A1E);
        }
        if (puzzle.trigger() != null) {
            terminal(flat, matrix, puzzle, puzzle.trigger(), signal.triggerReached() && blink ? 0xFFB060 : 0xD06A10);
        }
        if (!signal.alarms().isEmpty() && blink) {
            quad(flat, matrix, LEFT, BOTTOM, RIGHT, TOP, HudStyle.argb(50, 0xFF2020), 0.06f);
        }
    }

    /** Het midden van een vakje, in pixels (x van links, y van onder). */
    private static float[] centre(CircuitPuzzle puzzle, int cell) {
        float size = cell(puzzle);
        int column = cell % puzzle.columns();
        int row = cell / puzzle.columns();
        return new float[] {gridLeft(puzzle) + (row + 0.5f) * size, gridBottom(puzzle) + (column + 0.5f) * size};
    }

    /** Waar een kant van het raster op de lezer naartoe wijst: N links, S rechts, W omlaag (CARD), E omhoog (ACCEPT). */
    private static float[] step(int side, float length) {
        return switch (side) {
            case CircuitPuzzle.N -> new float[] {-length, 0};
            case CircuitPuzzle.S -> new float[] {length, 0};
            case CircuitPuzzle.W -> new float[] {0, -length};
            default -> new float[] {0, length};
        };
    }

    /** Een aansluitpunt: een gekleurd plaatje op de rand van het vakje, aan zijn kant. */
    private static void terminal(VertexConsumer flat, Matrix4f matrix, CircuitPuzzle puzzle, CircuitPuzzle.Terminal terminal, int rgb) {
        float size = cell(puzzle);
        float[] centre = centre(puzzle, terminal.cell());
        float[] to = step(terminal.side(), size / 2);
        float ex = centre[0] + to[0];
        float ey = centre[1] + to[1];
        float along = size * 0.32f;
        float across = size * 0.14f;
        if (to[0] == 0) {
            quad(flat, matrix, ex - along, ey - across, ex + along, ey + across, HudStyle.argb(255, rgb), 0.035f);
        } else {
            quad(flat, matrix, ex - across, ey - along, ex + across, ey + along, HudStyle.argb(255, rgb), 0.035f);
        }
    }

    /** Een plat vlakje net voor de voorkant (tegen de klok in, van voren gezien). */
    private static void quad(VertexConsumer flat, Matrix4f matrix, float x0, float y0, float x1, float y1, int argb, float lift) {
        float z = FRONT + lift;
        flat.addVertex(matrix, x0, y0, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        flat.addVertex(matrix, x1, y0, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        flat.addVertex(matrix, x1, y1, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        flat.addVertex(matrix, x0, y1, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
    }

    /** Het open deksel: een vlak dwars op de voorkant, langs x, aan beide kanten zichtbaar. */
    private static void sideQuad(VertexConsumer flat, Matrix4f matrix, float x, float y0, float y1, float z0, float z1, @Nullable Integer argb) {
        int colour = argb == null ? 0xFF000000 : argb;
        flat.addVertex(matrix, x, y0, z0).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
        flat.addVertex(matrix, x, y0, z1).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
        flat.addVertex(matrix, x, y1, z1).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
        flat.addVertex(matrix, x, y1, z0).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
        flat.addVertex(matrix, x, y1, z0).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
        flat.addVertex(matrix, x, y1, z1).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
        flat.addVertex(matrix, x, y0, z1).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
        flat.addVertex(matrix, x, y0, z0).setColor(colour).setLight(LightTexture.FULL_BRIGHT);
    }
}
