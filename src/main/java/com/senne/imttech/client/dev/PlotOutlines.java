package com.senne.imttech.client.dev;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.senne.imttech.bouwwereld.Bouwwereld;
import com.senne.imttech.bouwwereld.Kavels;
import java.util.List;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * De omtrek van elke kamer in de bouwwereld (jouw wens van 11 december: "dat ik de outline van de dingen altijd zie bij een
 * resize, zodat ik weet in welke richting ik moet resizen"): dunne lijnen die je door alles heen ziet. Vanuit de hoek van
 * de kamer zijn de drie ribben waarlangs ze groeit gekleurd (rood = width, groen = height, blauw = depth), met een pijl
 * voorbij het eind. Bij de kamer waar je in of naast staat staan de maten erbij. {@code /bw outline} zet het uit.
 */
public final class PlotOutlines {
    private PlotOutlines() {}

    private static final double RANGE = 80;
    /** Zo ver (blokken) van een kamer krijg je haar maten te zien. */
    private static final double LABEL_RANGE = 4;
    private static final int PLAIN = 0x90D0D0D0;
    private static final int WIDTH = 0xFFFF5555;
    private static final int HEIGHT = 0xFF55FF55;
    private static final int DEPTH = 0xFF5599FF;
    /** De kubussen van een zone ({@code /bw zone}). */
    private static final int ZONE = 0xFFFFAA33;

    private static final RenderType LINES = RenderType.create("imttech_plot_lines", DefaultVertexFormat.POSITION_COLOR_NORMAL,
            VertexFormat.Mode.LINES, 1536, false, false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_LINES_SHADER)
                    .setLineState(new RenderStateShard.LineStateShard(OptionalDouble.of(1.25)))
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setDepthTestState(RenderStateShard.NO_DEPTH_TEST)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .createCompositeState(false));

    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES
                || !Bouwwereld.outlines && Bouwwereld.zoneBoxes.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        List<Kavels.Kavel> plots = Bouwwereld.plots;
        if (mc.level == null || mc.player == null || mc.level.dimension() != Level.OVERWORLD
                || plots.isEmpty() && Bouwwereld.zoneBoxes.isEmpty()) {
            return;
        }
        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(LINES);
        for (Kavels.Kavel plot : Bouwwereld.outlines ? plots : List.<Kavels.Kavel>of()) {
            if (distance(plot, cam) <= RANGE) {
                box(pose, lines, plot);
            }
        }
        for (com.senne.imttech.security.zone.ZoneBox zone : Bouwwereld.zoneBoxes) {
            zoneBox(pose, lines, zone);
        }
        buffers.endBatch(LINES);
        for (Kavels.Kavel plot : Bouwwereld.outlines ? plots : List.<Kavels.Kavel>of()) {
            if (distance(plot, mc.player.position()) <= LABEL_RANGE) {
                labels(event, pose, buffers, plot);
            }
        }
        buffers.endBatch();
        pose.popPose();
    }

    private static double distance(Kavels.Kavel plot, Vec3 at) {
        BlockPos o = plot.origin();
        Vec3i s = plot.size();
        double dx = Math.max(0, Math.max(o.getX() - at.x, at.x - o.getX() - s.getX()));
        double dy = Math.max(0, Math.max(o.getY() - at.y, at.y - o.getY() - s.getY()));
        double dz = Math.max(0, Math.max(o.getZ() - at.z, at.z - o.getZ() - s.getZ()));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Een kubus van een zone: de twaalf ribben in oranje (de hoek max is een blok, dus +1). */
    private static void zoneBox(PoseStack pose, VertexConsumer out, com.senne.imttech.security.zone.ZoneBox zone) {
        double x0 = zone.min().getX();
        double y0 = zone.min().getY();
        double z0 = zone.min().getZ();
        double x1 = zone.max().getX() + 1;
        double y1 = zone.max().getY() + 1;
        double z1 = zone.max().getZ() + 1;
        line(pose, out, x0, y0, z0, x1, y0, z0, ZONE);
        line(pose, out, x0, y1, z0, x1, y1, z0, ZONE);
        line(pose, out, x0, y0, z1, x1, y0, z1, ZONE);
        line(pose, out, x0, y1, z1, x1, y1, z1, ZONE);
        line(pose, out, x0, y0, z0, x0, y1, z0, ZONE);
        line(pose, out, x1, y0, z0, x1, y1, z0, ZONE);
        line(pose, out, x0, y0, z1, x0, y1, z1, ZONE);
        line(pose, out, x1, y0, z1, x1, y1, z1, ZONE);
        line(pose, out, x0, y0, z0, x0, y0, z1, ZONE);
        line(pose, out, x1, y0, z0, x1, y0, z1, ZONE);
        line(pose, out, x0, y1, z0, x0, y1, z1, ZONE);
        line(pose, out, x1, y1, z0, x1, y1, z1, ZONE);
    }

    private static void box(PoseStack pose, VertexConsumer out, Kavels.Kavel plot) {
        double x0 = plot.origin().getX();
        double y0 = plot.origin().getY();
        double z0 = plot.origin().getZ();
        double x1 = x0 + plot.size().getX();
        double y1 = y0 + plot.size().getY();
        double z1 = z0 + plot.size().getZ();
        // De drie ribben vanuit de hoek: de richtingen waarin /bw resize groter of kleiner maakt.
        line(pose, out, x0, y0, z0, x1, y0, z0, WIDTH);
        line(pose, out, x0, y0, z0, x0, y1, z0, HEIGHT);
        line(pose, out, x0, y0, z0, x0, y0, z1, DEPTH);
        // De pijlpunten, net voorbij het eind van elke gekleurde rib.
        double a = 0.35;
        line(pose, out, x1, y0, z0, x1 + 1, y0, z0, WIDTH);
        line(pose, out, x1 + 1, y0, z0, x1 + 1 - a, y0, z0 - a, WIDTH);
        line(pose, out, x1 + 1, y0, z0, x1 + 1 - a, y0, z0 + a, WIDTH);
        line(pose, out, x0, y1, z0, x0, y1 + 1, z0, HEIGHT);
        line(pose, out, x0, y1 + 1, z0, x0 - a, y1 + 1 - a, z0, HEIGHT);
        line(pose, out, x0, y1 + 1, z0, x0 + a, y1 + 1 - a, z0, HEIGHT);
        line(pose, out, x0, y0, z1, x0, y0, z1 + 1, DEPTH);
        line(pose, out, x0, y0, z1 + 1, x0 - a, y0, z1 + 1 - a, DEPTH);
        line(pose, out, x0, y0, z1 + 1, x0 + a, y0, z1 + 1 - a, DEPTH);
        // De andere negen ribben.
        line(pose, out, x0, y1, z0, x1, y1, z0, PLAIN);
        line(pose, out, x0, y0, z1, x1, y0, z1, PLAIN);
        line(pose, out, x0, y1, z1, x1, y1, z1, PLAIN);
        line(pose, out, x1, y0, z0, x1, y1, z0, PLAIN);
        line(pose, out, x0, y0, z1, x0, y1, z1, PLAIN);
        line(pose, out, x1, y0, z1, x1, y1, z1, PLAIN);
        line(pose, out, x0, y1, z0, x0, y1, z1, PLAIN);
        line(pose, out, x1, y0, z0, x1, y0, z1, PLAIN);
        line(pose, out, x1, y1, z0, x1, y1, z1, PLAIN);
    }

    private static void line(PoseStack pose, VertexConsumer out, double ax, double ay, double az, double bx, double by, double bz,
                             int argb) {
        Vec3 along = new Vec3(bx - ax, by - ay, bz - az).normalize();
        out.addVertex(pose.last().pose(), (float) ax, (float) ay, (float) az).setColor(argb)
                .setNormal(pose.last(), (float) along.x, (float) along.y, (float) along.z);
        out.addVertex(pose.last().pose(), (float) bx, (float) by, (float) bz).setColor(argb)
                .setNormal(pose.last(), (float) along.x, (float) along.y, (float) along.z);
    }

    private static void labels(RenderLevelStageEvent event, PoseStack pose, MultiBufferSource buffers, Kavels.Kavel plot) {
        BlockPos o = plot.origin();
        Vec3i s = plot.size();
        label(event, pose, buffers, "width " + s.getX(), o.getX() + s.getX() + 1.4, o.getY() + 0.4, o.getZ(), WIDTH);
        label(event, pose, buffers, "height " + s.getY(), o.getX(), o.getY() + s.getY() + 1.5, o.getZ(), HEIGHT);
        label(event, pose, buffers, "depth " + s.getZ(), o.getX(), o.getY() + 0.4, o.getZ() + s.getZ() + 1.4, DEPTH);
    }

    private static void label(RenderLevelStageEvent event, PoseStack pose, MultiBufferSource buffers, String text, double x,
                              double y, double z, int colour) {
        Font font = Minecraft.getInstance().font;
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(event.getCamera().rotation());
        pose.scale(0.025f, -0.025f, 0.025f);
        font.drawInBatch(text, -font.width(text) / 2f, 0, colour, false, pose.last().pose(), buffers,
                Font.DisplayMode.SEE_THROUGH, 0x60000000, 0xF000F0);
        pose.popPose();
    }
}
