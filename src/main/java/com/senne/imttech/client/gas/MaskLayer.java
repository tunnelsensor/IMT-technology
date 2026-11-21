package com.senne.imttech.client.gas;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.senne.imttech.ImtTech;
import com.senne.imttech.client.weapons.WeaponModels;
import com.senne.imttech.gas.GasMasks;
import java.util.function.Function;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Het gasmasker op een gezicht (hoofdstuk 160): voor spelers (voor anderen, en voor jezelf met F5 en in je inventaris) en het
 * lichaam van een speler. Het masker draait mee met het hoofd (rondkijken, knikken, bukken).
 *
 * Het model (models/weapon/gas_mask/worn.json, uit tools/generate_weapon_models.py) staat in de pixels van een hoofd: x 4 tot
 * 12, y 4 (je kin) tot 12 (je kruin), z 4 (je achterhoofd) tot 12 (je gezicht). Het zit onder je ogen, zodat je I.M.T-bril er
 * gewoon boven past.
 *
 * @param <T> het soort wezen
 * @param <M> zijn model (een mensmodel: speler, lichaam)
 */
public class MaskLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    /** Het masker zoals je het draagt, met de band om je hoofd (een los model, zie GasClient). */
    public static final ModelResourceLocation WORN = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "weapon/gas_mask/worn"));

    /** Welk masker dit wezen draagt (leeg = geen). */
    private final Function<T, ItemStack> mask;

    public MaskLayer(RenderLayerParent<T, M> parent, Function<T, ItemStack> mask) {
        super(parent);
        this.mask = mask;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (entity.isInvisible() || !GasMasks.isMask(mask.apply(entity))) {
            return;
        }
        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        renderOnHead(pose, buffers, light);
        pose.popPose();
    }

    /**
     * Het masker op een hoofd, met {@code pose} in de ruimte van het hoofd van een mensmodel (na head.translateAndRotate: de
     * oorsprong in je nek, +y omlaag, -z je gezicht).
     */
    public static void renderOnHead(PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        // Van de pixels van het hoofd naar de ruimte van het hoofd: een halve draai om x (boven wordt onder, je gezicht komt
        // vooraan), en je kin (y 4 in het model) in je nek.
        pose.mulPose(Axis.XP.rotationDegrees(180));
        pose.translate(-0.5, -0.25, -0.5);
        WeaponModels.render(pose, buffers, WORN, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
