package com.senne.imttech.client.resources;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.senne.imttech.resources.BeltBlock;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Jouw notitie: "zorg dat als de items op de belt liggen het echt lijkt dat ze erop liggen zoals bij create mod". Een voorwerp
 * op een Belt dobbert en draait niet: een plat voorwerp ligt plat op de band, een blok staat erop, in de looprichting, en op een
 * helling ligt het schuin mee. Alles wat niet op een band ligt, tekent Minecraft zoals altijd.
 */
public class BeltItemRenderer extends ItemEntityRenderer {
    /** Bovenkant van een platte band (4 pixels). */
    private static final double TOP = 0.25;
    private final ItemRenderer items;

    public BeltItemRenderer(EntityRendererProvider.Context context) {
        super(context);
        items = context.getItemRenderer();
    }

    @Override
    public void render(ItemEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        double x = Mth.lerp(partialTick, entity.xOld, entity.getX());
        double y = Mth.lerp(partialTick, entity.yOld, entity.getY());
        double z = Mth.lerp(partialTick, entity.zOld, entity.getZ());
        BlockPos pos = BlockPos.containing(x, y, z);
        BlockState state = entity.level().getBlockState(pos);
        if (!(state.getBlock() instanceof BeltBlock)) {
            pos = pos.below(); // op een helling hangt het voorwerp in het blok erboven
            state = entity.level().getBlockState(pos);
        }
        if (!(state.getBlock() instanceof BeltBlock)) {
            super.render(entity, yaw, partialTick, pose, buffers, light);
            return;
        }
        Direction facing = state.getValue(BeltBlock.FACING);
        BeltBlock.Course course = state.getValue(BeltBlock.COURSE);
        double along = (x - pos.getX() - 0.5) * facing.getStepX() + (z - pos.getZ() - 0.5) * facing.getStepZ();
        along = Mth.clamp(along, -0.5, 0.5);
        double surface = pos.getY() + switch (course) {
            case UP -> 0.75 + along;
            case DOWN -> 0.75 - along;
            default -> TOP;
        };
        if (y - surface > 0.7 || y - surface < -0.5) {
            super.render(entity, yaw, partialTick, pose, buffers, light); // valt er nog op (of eronder door)
            return;
        }
        ItemStack stack = entity.getItem();
        BakedModel model = items.getModel(stack, entity.level(), null, entity.getId());
        // Alleen een blok staat rechtop; al de rest (ook een wapen of magazijn met een 3D-model) ligt op zijn zij.
        boolean block = model.isGui3d() && stack.getItem() instanceof net.minecraft.world.item.BlockItem;
        double half = model.isGui3d() ? 0.032 : 0.012;
        pose.pushPose();
        pose.translate(0, surface - y, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot())); // lokaal -z is de looprichting
        if (course == BeltBlock.Course.UP) {
            pose.mulPose(Axis.XP.rotationDegrees(45));
        } else if (course == BeltBlock.Course.DOWN) {
            pose.mulPose(Axis.XP.rotationDegrees(-45));
        }
        int copies = stack.getCount() > 32 ? 4 : stack.getCount() > 16 ? 3 : stack.getCount() > 1 ? 2 : 1;
        for (int i = 0; i < copies; i++) {
            pose.pushPose();
            // Elk volgend exemplaar iets verschoven; een plat voorwerp ligt een laagje hoger, een blok staat ernaast.
            double dx = i == 0 ? 0 : (i == 2 ? 0.045 : -0.04);
            double dz = i == 0 ? 0 : (i == 1 ? 0.045 : -0.045);
            if (block) {
                pose.translate(dx, 0.125 + i * 0.002, dz);
                pose.scale(0.5f, 0.5f, 0.5f);
            } else {
                pose.translate(dx, half + i * 0.021, dz);
                pose.mulPose(Axis.XP.rotationDegrees(-90));
                pose.scale(0.32f, 0.32f, 0.32f);
            }
            items.render(stack, ItemDisplayContext.FIXED, false, pose, buffers, light, OverlayTexture.NO_OVERLAY, model);
            pose.popPose();
        }
        pose.popPose();
    }
}
