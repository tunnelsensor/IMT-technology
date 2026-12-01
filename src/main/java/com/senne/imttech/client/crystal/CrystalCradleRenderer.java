package com.senne.imttech.client.crystal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.senne.imttech.client.suit.SuitEffects;
import com.senne.imttech.crystal.CrystalCradleBlockEntity;
import com.senne.imttech.crystal.CrystalCradleBlockEntity.Phase;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * De Crystal Cradle in jouw spel (hoofdstuk 164): het Soul Crystal zweeft boven de schaal en draait langzaam rond. Staat de
 * machine aan en schijnen de lasers, dan zie je vier stralen van de lenzen naar het kristal, en een gloed om het kristal die
 * groeit met de lading. Wat de machine doet, zie je aan de kleur:
 * <ul>
 *   <li>laden: paars, de stralen dunner, de gloed groeit;</li>
 *   <li>geladen: fel paars, het kristal draait sneller;</li>
 *   <li>het bloed zit erin: rood, het kristal trilt;</li>
 *   <li>onstabiel: rood dat knippert, steeds sneller, en het kristal schudt;</li>
 *   <li>de overname loopt: wit-paars, rustig pulserend.</li>
 * </ul>
 * Dat het kristal onstabiel gaat worden, weet jouw spel vooraf niet: de server stuurt alleen de fase (zie getUpdateTag).
 */
public class CrystalCradleRenderer implements BlockEntityRenderer<CrystalCradleBlockEntity> {
    private static final int PURPLE = 0xBE5AF5;
    private static final int WHITE = 0xF4E6FF;
    private static final int RED = 0xF0323C;
    /** Waar het kristal zweeft (ten opzichte van de hoek van het blok). */
    private static final Vec3 CRYSTAL = new Vec3(0.5, 1.15, 0.5);
    /** Waar een straal uit de lens komt: het midden van de laserkop (die is van 6 tot 14 pixels hoog). */
    private static final double LENS_Y = 10 / 16.0;

    public CrystalCradleRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(CrystalCradleBlockEntity cradle, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (cradle.getLevel() == null) {
            return;
        }
        float time = cradle.getLevel().getGameTime() + partialTick;
        Phase phase = cradle.phase();
        boolean on = cradle.isOn() && cradle.hasCrystal();
        int colour = colour(phase, time);
        if (cradle.hasCrystal()) {
            renderCrystal(cradle.crystal(), cradle, pose, buffers, overlay, time, phase, on);
        }
        if (!on) {
            return;
        }
        Matrix4f m = pose.last().pose();
        VertexConsumer glow = buffers.getBuffer(SuitEffects.GLOW);
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()
                .subtract(Vec3.atLowerCornerOf(cradle.getBlockPos()));
        float charge = cradle.charge();
        if (cradle.beams()) {
            float width = phase == Phase.CHARGING ? 0.035f + 0.04f * charge : 0.08f;
            for (int side = 0; side < CrystalCradleBlockEntity.SIDES.length; side++) {
                int distance = cradle.laserDistance(side);
                if (distance <= 0) {
                    continue;
                }
                var dir = CrystalCradleBlockEntity.SIDES[side];
                // Van de lens (de kant van de laser die naar de cradle kijkt) naar het kristal.
                Vec3 lens = new Vec3(0.5 + dir.getStepX() * (distance - 0.32), LENS_Y, 0.5 + dir.getStepZ() * (distance - 0.32));
                beam(m, glow, lens, CRYSTAL, cam, width * 2.2f, colour, 0.18f);
                beam(m, glow, lens, CRYSTAL, cam, width, WHITE, 0.55f);
            }
        }
        // De gloed om het kristal: groeit met de lading, en pulseert.
        float pulse = 0.5f + 0.5f * Mth.sin(time * (phase == Phase.UNSTABLE ? 0.9f : 0.25f));
        float size = 0.12f + 0.22f * charge + 0.05f * pulse;
        for (int i = 0; i < 3; i++) {
            float s = size * (1 + i * 0.6f);
            box(m, glow, CRYSTAL, s, colour, 0.22f / (i + 1));
        }
    }

    /** De kleur van de stralen en de gloed bij deze fase. */
    private static int colour(Phase phase, float time) {
        return switch (phase) {
            case BUILDING -> RED;
            case UNSTABLE -> Mth.sin(time * 1.1f) > 0 ? RED : WHITE;
            case LINKED -> Mth.sin(time * 0.2f) > 0 ? WHITE : PURPLE;
            default -> PURPLE;
        };
    }

    /** Het kristal zelf: het item, zwevend en draaiend; trillend als het bloed erin zit, schuddend als het onstabiel is. */
    private static void renderCrystal(ItemStack crystal, CrystalCradleBlockEntity cradle, PoseStack pose, MultiBufferSource buffers,
                                      int overlay, float time, Phase phase, boolean on) {
        pose.pushPose();
        double bob = Mth.sin(time * 0.08f) * 0.04;
        double shakeX = 0;
        double shakeZ = 0;
        if (phase == Phase.BUILDING) {
            shakeX = Mth.sin(time * 2.1f) * 0.01;
            shakeZ = Mth.cos(time * 2.3f) * 0.01;
        } else if (phase == Phase.UNSTABLE) {
            shakeX = Mth.sin(time * 3.7f) * 0.035;
            shakeZ = Mth.cos(time * 4.1f) * 0.035;
        }
        pose.translate(CRYSTAL.x + shakeX, CRYSTAL.y + bob - 0.2, CRYSTAL.z + shakeZ);
        float speed = !on ? 1.0f : phase == Phase.READY || phase == Phase.LINKED ? 6.0f : 3.0f;
        pose.mulPose(Axis.YP.rotationDegrees(time * speed % 360));
        pose.scale(1.1f, 1.1f, 1.1f);
        // Het kristal geeft zelf licht: altijd fel getekend, ook in het donker van de kluis.
        Minecraft.getInstance().getItemRenderer().renderStatic(crystal, ItemDisplayContext.GROUND, LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, pose, buffers, cradle.getLevel(), (int) cradle.getBlockPos().asLong());
        pose.popPose();
    }

    /** Een straal licht van {@code a} naar {@code b}, gedraaid naar de camera (zoals de stralen van een EMP). */
    private static void beam(Matrix4f m, VertexConsumer out, Vec3 a, Vec3 b, Vec3 cam, float width, int rgb, float alpha) {
        Vec3 dir = b.subtract(a);
        Vec3 side = dir.cross(a.subtract(cam));
        if (side.lengthSqr() < 1.0E-8) {
            return;
        }
        side = side.normalize().scale(width / 2);
        SuitEffects.quad(m, out, a.add(side), b.add(side), b.subtract(side), a.subtract(side), rgb, alpha);
    }

    /** Een doosje licht van {@code half} groot om dit punt (zes vlakken). */
    private static void box(Matrix4f m, VertexConsumer out, Vec3 c, float half, int rgb, float alpha) {
        double x0 = c.x - half, x1 = c.x + half, y0 = c.y - half, y1 = c.y + half, z0 = c.z - half, z1 = c.z + half;
        SuitEffects.quad(m, out, new Vec3(x0, y0, z0), new Vec3(x1, y0, z0), new Vec3(x1, y1, z0), new Vec3(x0, y1, z0), rgb, alpha);
        SuitEffects.quad(m, out, new Vec3(x0, y0, z1), new Vec3(x1, y0, z1), new Vec3(x1, y1, z1), new Vec3(x0, y1, z1), rgb, alpha);
        SuitEffects.quad(m, out, new Vec3(x0, y0, z0), new Vec3(x0, y0, z1), new Vec3(x0, y1, z1), new Vec3(x0, y1, z0), rgb, alpha);
        SuitEffects.quad(m, out, new Vec3(x1, y0, z0), new Vec3(x1, y0, z1), new Vec3(x1, y1, z1), new Vec3(x1, y1, z0), rgb, alpha);
        SuitEffects.quad(m, out, new Vec3(x0, y1, z0), new Vec3(x1, y1, z0), new Vec3(x1, y1, z1), new Vec3(x0, y1, z1), rgb, alpha);
        SuitEffects.quad(m, out, new Vec3(x0, y0, z0), new Vec3(x1, y0, z0), new Vec3(x1, y0, z1), new Vec3(x0, y0, z1), rgb, alpha);
    }

    /** De stralen reiken tot de lasers: anders verdwijnt alles zodra de cradle zelf net buiten beeld is. */
    @Override
    public AABB getRenderBoundingBox(CrystalCradleBlockEntity cradle) {
        return new AABB(cradle.getBlockPos()).inflate(6, 2, 6);
    }

    @Override
    public boolean shouldRenderOffScreen(CrystalCradleBlockEntity cradle) {
        return true;
    }
}
