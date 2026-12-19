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
        float progress = ((belt.getLevel().getGameTime() % step) + partialTick) / step;
        int shown = Math.min(3, stack.getCount());
        for (int i = 0; i < shown; i++) {
            pose.pushPose();
            double along = -0.5 + progress + (shown - 1) * 0.12 - i * 0.24;
            pose.translate(0.5 + facing.getStepX() * along, 0.3, 0.5 + facing.getStepZ() * along);
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-facing.toYRot()));
            pose.scale(0.32f, 0.32f, 0.32f);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, overlay, pose, buffers,
                    belt.getLevel(), 0);
            pose.popPose();
        }
    }
}
