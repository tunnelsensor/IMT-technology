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
 * elk deurblok één blad, van zijn kant tot de helft van het gat als de deur dicht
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
        int gap = VaultDoorBlock.gap(door.getLevel(), door.getBlockPos(), state);
        if (gap <= 0) {
            return;
        }
        Direction along = state.getValue(VaultDoorBlock.FACING);
        float closed = door.closedness(partialTick);
        // Elk deurblok schuift zijn blad van zijn kant naar het midden: dicht is het blad de helft van het gat lang.
        double leaf = closed * gap / 2.0;
        BlockState panel = ModBlocks.VAULT_DOOR_PANEL.get().defaultBlockState()
                .setValue(VaultDoorPanelBlock.AXIS, along.getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
        int lit = LevelRenderer.getLightColor(door.getLevel(), door.getBlockPos().relative(along, 1));
        segment(pose, buffers, panel, along, 0, leaf, 1, lit);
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
