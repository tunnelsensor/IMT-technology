package com.senne.imttech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.senne.imttech.vault.VaultDoorBlock;
import com.senne.imttech.vault.VaultDoorBlockEntity;
import com.senne.imttech.vault.VaultDoorPanelBlock;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/**
 * De bladen van een security door (hoofdstuk 179), open, dicht en onderweg: de hele deur is één ontwerp dat met de breedte en
 * de hoogte meegroeit ({@link VaultDoorDesign}). Elk deurblok tekent zijn rij van zijn eigen helft. Schuiven is hetzelfde
 * plaatje, verschoven en bij de muur afgeknipt: daarom is er geen sprong als de deur stilvalt. De panelen zelf tekenen niets.
 */
public class VaultDoorRenderer implements BlockEntityRenderer<VaultDoorBlockEntity> {
    /** Zo lang (ticks) onthoudt een deurblok zijn maten: het zoeken kijkt tot 20 blokken ver. */
    private static final int REMEMBER = 10;
    private static final int MAX_ROWS = 24;
    private static final float NEAR = 7f / 16f, FAR = 9f / 16f;

    public VaultDoorRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(VaultDoorBlockEntity door, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = door.getLevel();
        if (level == null) {
            return;
        }
        BlockState state = door.getBlockState();
        boolean sliding = door.sliding();
        if (!sliding && state.getValue(VaultDoorBlock.OPEN)) {
            return;
        }
        int[] shape = shape(door, level, state);
        int gap = shape[0];
        if (gap <= 0) {
            return;
        }
        float full = gap / 2.0f;
        float length = (sliding ? door.closedness(partialTick) : 1f) * full;
        if (length <= 1.0e-4f) {
            return;
        }
        leaf(pose.last(), buffers.getBuffer(RenderType.entitySolid(VaultDoorDesign.texture(gap, shape[1]))), level,
                door.getBlockPos(), state.getValue(VaultDoorBlock.FACING), length, full, shape[1], shape[2], sliding);
    }

    private static int[] shape(VaultDoorBlockEntity door, Level level, BlockState state) {
        long now = level.getGameTime();
        if (door.drawnShape == null || now < door.drawnShapeAt || now - door.drawnShapeAt > REMEMBER) {
            BlockPos pos = door.getBlockPos();
            int gap = VaultDoorBlock.gap(level, pos, state);
            int below = 0, above = 0;
            while (below < MAX_ROWS && sameRow(level, pos.below(below + 1), state, gap)) {
                below++;
            }
            while (above < MAX_ROWS && sameRow(level, pos.above(above + 1), state, gap)) {
                above++;
            }
            door.drawnShape = new int[] {gap, below + above + 1, below};
            door.drawnShapeAt = now;
        }
        return door.drawnShape;
    }

    private static boolean sameRow(Level level, BlockPos pos, BlockState state, int gap) {
        BlockState there = level.getBlockState(pos);
        return there.getBlock() instanceof VaultDoorBlock
                && there.getValue(VaultDoorBlock.FACING) == state.getValue(VaultDoorBlock.FACING)
                && VaultDoorBlock.gap(level, pos, there) == gap;
    }

    /** Eén rij van één blad: {@code length} blokken vanaf de muur, {@code full} als de deur dicht is. */
    private static void leaf(PoseStack.Pose pose, VertexConsumer out, Level level, BlockPos pos, Direction along, float length,
                             float full, int rows, int row, boolean sliding) {
        boolean x = along.getAxis() == Direction.Axis.X;
        int step = along.getAxisDirection().getStep();
        float edge = step > 0 ? 1f : 0f;
        float shift = full - length; // zoveel van het ontwerp zit nog in de muur
        float v0 = (float) (rows - row - 1) / rows, v1 = (float) (rows - row) / rows;
        // Per blok van de opening, vanaf de muur.
        for (int cell = 0; cell < length - 1.0e-4f; cell++) {
            float from = cell, to = Math.min(length, cell + 1f);
            BlockPos at = pos.relative(along, cell + 1);
            // Stil en dicht: alleen waar echt een paneel staat (een gat waar iemand in staat, mag er niet dicht uitzien).
            if (!sliding) {
                BlockState there = level.getBlockState(at);
                if (!(there.getBlock() instanceof VaultDoorPanelBlock) || !there.getValue(VaultDoorPanelBlock.HIDDEN)) {
                    continue;
                }
            }
            int light = LevelRenderer.getLightColor(level, at);
            float p = edge + step * from, q = edge + step * to;
            float u0 = (from + shift) / full, u1 = (to + shift) / full;
            for (int s = 0; s < 2; s++) {
                float depth = s == 0 ? NEAR : FAR;
                int normal = s == 0 ? -1 : 1;
                quad(pose, out, light, x ? 0 : normal, 0, x ? normal : 0,
                        at(x, p, 0, depth), at(x, q, 0, depth), at(x, q, 1, depth), at(x, p, 1, depth), u0, u1, v0, v1);
            }
            if (row == rows - 1) {
                quad(pose, out, light, 0, 1, 0, at(x, p, 1, NEAR), at(x, q, 1, NEAR), at(x, q, 1, FAR), at(x, p, 1, FAR),
                        u0, u1, v0, v0 + 0.01f);
            }
            if (to >= length - 1.0e-4f) { // het uiteinde
                quad(pose, out, light, x ? step : 0, 0, x ? 0 : step,
                        at(x, q, 0, NEAR), at(x, q, 0, FAR), at(x, q, 1, FAR), at(x, q, 1, NEAR), 0.98f, 1f, v0, v1);
            }
        }
    }

    private static Vector3f at(boolean alongX, float along, float y, float depth) {
        return alongX ? new Vector3f(along, y, depth) : new Vector3f(depth, y, along);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer out, int light, float nx, float ny, float nz,
                             Vector3f a, Vector3f b, Vector3f c, Vector3f d, float u0, float u1, float v0, float v1) {
        // De voorkant van een vlak ligt aan de kant waar de normaal heen wijst: anders de hoeken in omgekeerde volgorde.
        boolean flip = new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a)).dot(nx, ny, nz) < 0;
        Vector3f[] corners = {a, b, c, d};
        float[][] uv = {{u0, v1}, {u1, v1}, {u1, v0}, {u0, v0}};
        for (int i = 0; i < 4; i++) {
            int k = flip ? 3 - i : i;
            out.addVertex(pose, corners[k].x, corners[k].y, corners[k].z)
                    .setColor(1f, 1f, 1f, 1f)
                    .setUv(uv[k][0], uv[k][1])
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose, nx, ny, nz);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(VaultDoorBlockEntity door) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256; // de panelen tekenen zelf niets: een dichte deur mag op afstand niet verdwijnen
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(VaultDoorBlockEntity door) {
        return new net.minecraft.world.phys.AABB(door.getBlockPos()).inflate(11, 1, 11);
    }
}
