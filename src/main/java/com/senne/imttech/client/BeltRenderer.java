package com.senne.imttech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.senne.imttech.resources.BeltBlock;
import com.senne.imttech.resources.BeltBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Hoofdstuk 178 (jouw notitie: "de belts zijn niet zo smooth, kijk naar de belts van Create"): het voorwerp op de band schuift
 * zichtbaar van achter naar voren over het blok, in de tijd die de band over een stap doet (de pijlpunten op de band lopen
 * mee, zie belt_top.png). Een stapel laat een paar voorwerpen achter elkaar zien.
 */
public class BeltRenderer implements BlockEntityRenderer<BeltBlockEntity> {
    public BeltRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(BeltBlockEntity belt, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ItemStack stack = belt.buffer();
        if (stack.isEmpty() || belt.getLevel() == null) {
            return;
        }
        Direction facing = belt.getBlockState().getValue(BeltBlock.FACING);
        int step = BeltBlockEntity.stepTicks();
        boolean running = belt.getBlockState().getValue(BeltBlock.RUNNING);
        // Zonder stroom staat het voorwerp stil, in het midden van de band.
        float progress = running ? ((belt.getLevel().getGameTime() % step) + partialTick) / step : 0.5f;
        int shown = Math.min(3, stack.getCount());
        BeltBlock.Course course = belt.getBlockState().getValue(BeltBlock.COURSE);
        Direction side = BeltBlock.inSide(facing, course);
        for (int i = 0; i < shown; i++) {
            pose.pushPose();
            // t loopt van de ingang (0) via het midden (0,5) naar de uitgang (1); een bocht gaat eerst zijwaarts, dan vooruit
            float t = Math.max(0f, Math.min(1f, progress + (shown - 1) * 0.12f - i * 0.24f));
            double dx = t < 0.5f ? side.getStepX() * (0.5 - t) : facing.getStepX() * (t - 0.5);
            double dz = t < 0.5f ? side.getStepZ() * (0.5 - t) : facing.getStepZ() * (t - 0.5);
            double y = 0.3 + (course == BeltBlock.Course.UP ? t : course == BeltBlock.Course.DOWN ? 1 - t : 0);
            pose.translate(0.5 + dx, y, 0.5 + dz);
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-facing.toYRot()));
            pose.scale(0.32f, 0.32f, 0.32f);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, overlay, pose, buffers,
                    belt.getLevel(), 0);
            pose.popPose();
        }
    }
}
