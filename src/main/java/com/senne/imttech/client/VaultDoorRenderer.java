package com.senne.imttech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.senne.imttech.vault.VaultDoorBlock;
import com.senne.imttech.vault.VaultDoorBlockEntity;
import net.minecraft.client.Minecraft;
import org.joml.Vector3f;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.RenderType;
import com.senne.imttech.ImtTech;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
        int lit = LevelRenderer.getLightColor(door.getLevel(), door.getBlockPos().relative(along, 1));
        leaf(pose.last(), buffers.getBuffer(RenderType.solid()), along, (float) leaf, lit);
    }

    /**
     * Het blad van {@code length} blokken vanaf de rand van de opening, als dunne plaat. Het plaatje schuift mee uit de muur
     * (het wordt niet samengedrukt): de voorkant van het blad toont altijd het eind van een heel paneel.
     */
    private static void leaf(PoseStack.Pose pose, VertexConsumer out, Direction along, float length, int light) {
        TextureAtlasSprite face = sprite("vault_door_panel");
        TextureAtlasSprite side = sprite("vault_door_side");
        boolean x = along.getAxis() == Direction.Axis.X;
        int step = along.getAxisDirection().getStep();
        float edge = step > 0 ? 1f : 0f;
        float near = 7f / 16f, far = 9f / 16f;
        // Van het uiteinde terug naar de muur, per heel paneel: aan het uiteinde staat altijd de rand van het plaatje.
        for (float to = length; to > 1.0e-4f; to -= 1f) {
            float from = Math.max(0f, to - 1f);
            float p = edge + step * from, q = edge + step * to;
            float u0 = 1f - (to - from), u1 = 1f;
            for (int s = 0; s < 2; s++) {
                float depth = s == 0 ? near : far;
                int normal = s == 0 ? -1 : 1;
                quad(pose, out, face, light, x ? 0 : normal, 0, x ? normal : 0,
                        at(x, p, 0, depth), at(x, q, 0, depth), at(x, q, 1, depth), at(x, p, 1, depth), u0, u1, 0, 1);
            }
            quad(pose, out, side, light, 0, 1, 0, at(x, p, 1, near), at(x, q, 1, near), at(x, q, 1, far), at(x, p, 1, far),
                    0, 1, 0, 0.125f);
        }
        float tip = edge + step * length;
        quad(pose, out, side, light, x ? step : 0, 0, x ? 0 : step,
                at(x, tip, 0, near), at(x, tip, 0, far), at(x, tip, 1, far), at(x, tip, 1, near), 0, 0.125f, 0, 1);
    }

    private static Vector3f at(boolean alongX, float along, float y, float depth) {
        return alongX ? new Vector3f(along, y, depth) : new Vector3f(depth, y, along);
    }

    private static TextureAtlasSprite sprite(String name) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "block/" + name));
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer out, TextureAtlasSprite sprite, int light, float nx, float ny,
                             float nz, Vector3f a, Vector3f b, Vector3f c, Vector3f d, float u0, float u1, float v0, float v1) {
        // De voorkant van een vlak ligt aan de kant waar de normaal heen wijst: anders de hoeken in omgekeerde volgorde.
        boolean flip = new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a)).dot(nx, ny, nz) < 0;
        Vector3f[] corners = {a, b, c, d};
        float[][] uv = {{u0, v1}, {u1, v1}, {u1, v0}, {u0, v0}};
        float shade = ny != 0 ? 1f : nz != 0 ? 0.8f : 0.6f;
        for (int i = 0; i < 4; i++) {
            int k = flip ? 3 - i : i;
            out.addVertex(pose, corners[k].x, corners[k].y, corners[k].z)
                    .setColor(shade, shade, shade, 1f)
                    .setUv(sprite.getU(uv[k][0]), sprite.getV(uv[k][1]))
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
    public net.minecraft.world.phys.AABB getRenderBoundingBox(VaultDoorBlockEntity door) {
        return new net.minecraft.world.phys.AABB(door.getBlockPos()).inflate(9, 4, 9);
    }
}
