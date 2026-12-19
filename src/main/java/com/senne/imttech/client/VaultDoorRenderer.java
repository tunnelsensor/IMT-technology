package com.senne.imttech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.vault.VaultDoorBlock;
import com.senne.imttech.vault.VaultDoorBlockEntity;
import com.senne.imttech.vault.VaultDoorPanelBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Hoofdstuk 179 (jouw notitie: "meer een block zoals de laserdoors maar dan smooth dichtgaat, pixel per pixel, de dikte van een
 * laserdoor pane, van de zijkanten naar het midden"): de bladen van een security door. Zolang ze schuiven, tekent de motor ze:
 * een blad vanaf de linkerkant van de opening en een vanaf de rechterkant, elk tot de helft van de opening als de deur dicht
 * is. Staan ze stil dicht, dan zijn het gewone panelen (VaultDoorPanelBlock), met dezelfde dunne plaat: je ziet geen sprong.
 */
public class VaultDoorRenderer implements BlockEntityRenderer<VaultDoorBlockEntity> {
    public VaultDoorRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(VaultDoorBlockEntity door, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (door.getLevel() == null || !door.sliding()) {
            return;
        }
        BlockState state = door.getBlockState();
        Direction along = VaultDoorBlock.along(state);
        int width = state.getValue(VaultDoorBlock.WIDTH);
        int height = state.getValue(VaultDoorBlock.HEIGHT);
        float closed = door.closedness(partialTick);
        // De helft van de opening is zo lang als één blad dichtstaat; elk blad krijgt closed * width / 2 blokken.
        double leaf = closed * width / 2.0;
        BlockState panel = ModBlocks.VAULT_DOOR_PANEL.get().defaultBlockState()
                .setValue(VaultDoorPanelBlock.AXIS, state.getValue(VaultDoorBlock.FACING).getAxis());
        int lit = LevelRenderer.getLightColor(door.getLevel(), door.getBlockPos().relative(along, 1));
        // Afstanden zijn gemeten vanaf de rand van de opening (de grens met de motor) in de richting van de deur.
        segment(pose, buffers, panel, along, 0, leaf, height, lit);
        segment(pose, buffers, panel, along, width - leaf, width, height, lit);
    }

    /** Een stuk blad van afstand a tot b vanaf de rand van de opening, in stukjes van hooguit één blok, over de hele hoogte. */
    private static void segment(PoseStack pose, MultiBufferSource buffers, BlockState panel, Direction along, double a, double b,
                                int height, int light) {
        for (double from = a; from < b - 1.0e-4; from += 1.0) {
            double to = Math.min(b, from + 1.0);
            // Plaats in de wereld (langs de as van de deur): de rand van de opening ligt op 1 (positieve richting) of 0.
            double edge = along.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1.0 : 0.0;
            double p = edge + along.getAxisDirection().getStep() * from;
            double q = edge + along.getAxisDirection().getStep() * to;
            double min = Math.min(p, q);
            double length = Math.abs(q - p);
            for (int row = 0; row < height; row++) {
                pose.pushPose();
                pose.translate(along.getAxis() == Direction.Axis.X ? min : 0, row, along.getAxis() == Direction.Axis.Z ? min : 0);
                pose.scale(along.getAxis() == Direction.Axis.X ? (float) length : 1f, 1f, along.getAxis() == Direction.Axis.Z ? (float) length : 1f);
                Minecraft.getInstance().getBlockRenderer().renderSingleBlock(panel, pose, buffers, light, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        }
    }

    @Override
    public boolean shouldRenderOffScreen(VaultDoorBlockEntity door) {
        return true;
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(VaultDoorBlockEntity door) {
        return new net.minecraft.world.phys.AABB(door.getBlockPos()).inflate(9, 4, 9);
    }
}
