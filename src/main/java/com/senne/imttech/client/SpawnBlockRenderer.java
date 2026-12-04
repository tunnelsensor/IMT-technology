package com.senne.imttech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.senne.imttech.bouwwereld.Bouwwereld;
import com.senne.imttech.bouwwereld.SpawnBlock;
import com.senne.imttech.bouwwereld.SpawnBlockEntity;
import com.senne.imttech.bouwwereld.SpawnBlocks;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;

/**
 * In de bouwwereld (hoofdstuk 165a, stap 5): boven een spawnblok staat wat er verschijnt ("Guard robot: Bunker guard"), en op
 * elk punt van zijn route een nummertje, zodat je de route ziet zonder het scherm te openen. Buiten de bouwwereld niets.
 */
public class SpawnBlockRenderer implements BlockEntityRenderer<SpawnBlockEntity> {
    private static final int INK = 0xFFB8F5C6;
    private static final int ROUTE_INK = 0xFFFFD27A;

    public SpawnBlockRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(SpawnBlockEntity block, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!Bouwwereld.ENABLED) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        String title = block.kind().label() + (block.label().isEmpty() ? "" : ": " + block.label());
        label(pose, buffers, font, title, 0.5, 1.45, 0.5, INK, 0.02f);
        BlockPos pos = block.getBlockPos();
        List<BlockPos> route = SpawnBlocks.worldRoute(pos, block.getBlockState().getValue(SpawnBlock.FACING), block);
        for (int i = 0; i < route.size(); i++) {
            BlockPos step = route.get(i).subtract(pos);
            label(pose, buffers, font, Integer.toString(i + 1), step.getX() + 0.5, step.getY() + 0.6, step.getZ() + 0.5, ROUTE_INK, 0.03f);
        }
    }

    /** Een tekstje dat altijd naar de camera kijkt, zoals een naamkaartje, ook door muren heen. */
    private static void label(PoseStack pose, MultiBufferSource buffers, Font font, String text, double x, double y, double z,
                              int colour, float scale) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        pose.scale(scale, -scale, scale);
        float width = font.width(text);
        font.drawInBatch(text, -width / 2f, 0, colour, false, pose.last().pose(), buffers, Font.DisplayMode.SEE_THROUGH,
                0x60000000, 0xF000F0);
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(SpawnBlockEntity block) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 48;
    }
}
