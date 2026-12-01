package com.senne.imttech.mixin;

import com.senne.imttech.client.zoom.BlockZoom;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Inzoomen op een blok (hoofdstuk 170 en 171, zie client/zoom/BlockZoom): nadat Minecraft de camera bij je ogen heeft
 * gezet, zetten wij hem recht voor de voorkant van het blok, en laten hem ernaar kijken. Alleen zolang er een view actief
 * is; anders verandert er niets.
 *
 * Staat in de lijst "client" van imttech.mixins.json: een server zonder scherm heeft geen camera.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "setup", at = @At("TAIL"))
    private void imttech$zoomOnBlock(BlockGetter level, Entity entity, boolean detached, boolean thirdPersonReverse,
                                     float partialTick, CallbackInfo info) {
        BlockZoom.View view = BlockZoom.view();
        if (view != null) {
            setRotation(view.yaw(), 0.0f);
            setPosition(view.cameraPos());
        }
    }
}
