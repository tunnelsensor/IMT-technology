package com.senne.imttech.client.suit;

import com.senne.imttech.ImtTech;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.suit.RocketPackItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * Het 3D-model van het tech-harnas.
 *
 * Een gewoon harnas in Minecraft is een doosje om elk lichaamsdeel, net iets groter dan het
 * lichaamsdeel zelf. Dit model is dat ook, maar met extra doosjes erop die meebewegen:
 * - borst: een reactor die uitsteekt, twee borstplaten, drie buikplaten, een rugplaat met
 *   twee straalopeningen;
 * - armen: schouderplaten, onderarmbeschermers, en een laser cannon in de handpalm;
 * - laarzen: een dikkere schaal, een gouden neus en een zool met een straalbuis;
 * - broek: kniestukken, dijplaten aan de buitenkant en een gesp aan de riem;
 * - met een raketpakket: twee raketbuizen op de rug, die alleen zichtbaar zijn als de
 *   borstplaat er een heeft (zie registerExtensions).
 *
 * Er zijn twee modellen, net als in Minecraft: het BUITENSTE voor borst en laarzen, en het
 * BINNENSTE (iets strakker) voor de broek, zodat die niet door de borstplaat heen steekt.
 *
 * Het plaatje is 128x64: links boven het gewone harnas, de rest voor de extra stukken. Die
 * worden gemaakt door tools/generate_textures.py; de plekken (texOffs) moeten daar precies mee
 * kloppen. Maten in pixels: een blok is 16 pixels.
 */
public final class TechSuitModel {
    private TechSuitModel() {}

    public static final ModelLayerLocation OUTER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "tech_suit"), "outer");
    public static final ModelLayerLocation INNER =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "tech_suit"), "inner");

    /**
     * Hoe dik het harnas is: zoveel pixels staat het om je lijf heen (hoofdstuk 139, jouw wens: "het armor is veel te
     * dik", in je eigen beeld en bij anderen).
     *
     * Een gewoon harnas van Minecraft staat 1 pixel om je heen (de broek een halve), en dit pak had daar nog platen
     * bovenop: je arm van 4 pixels werd er 6, met schouderstukken van 7. Nu sluit het aan zoals een pak: een halve
     * pixel om je heen (de broek 0,4), en alle platen zijn meegekrompen en platter (zie {@link #FLATTER}). Elke arm,
     * elk been en je romp zijn daardoor een hele pixel smaller en minder diep dan eerst: je arm is nu 5 pixels, met
     * schouderstukken van 5,6.
     *
     * Lager dan 0,3 kan niet: de buitenste laag van je skin (je jas en broek) staat een kwart pixel om je heen en zou
     * er dan doorheen komen. De benen van het model zijn altijd 0,1 dunner dan de rest (zo doet Minecraft dat), dus de
     * broek op 0,4 geeft benen van 0,3.
     */
    public static final float OUTER_GROW = 0.5f;
    public static final float INNER_GROW = 0.4f;
    /** Zoveel dunner (per kant) dan het gewone harnas van 1 pixel: de platen schuiven en krimpen zoveel mee. */
    private static final float THINNER = 1.0f - OUTER_GROW;
    /**
     * De losse platen (schouderstuk, onderarmbeschermer, de schaal van de laars) staken een halve pixel uit het harnas;
     * nu zoveel minder (dus 0,3 pixel).
     */
    private static final float FLATTER = 0.2f;
    /** Hetzelfde voor de broek (eerst een halve pixel om je heen). */
    private static final float INNER_THINNER = 0.5f - INNER_GROW;
    /** De voorkant van de reactor op je borst (pixels voor het midden van je lijf): daar gloeit het licht. */
    public static final float REACTOR_FRONT = 4f - THINNER;

    private static HumanoidModel<LivingEntity> outer;
    private static HumanoidModel<LivingEntity> inner;

    /** Het model voor dit stuk harnas (de broek krijgt het binnenste). */
    public static HumanoidModel<LivingEntity> forSlot(EquipmentSlot slot) {
        return slot == EquipmentSlot.LEGS ? inner() : outer();
    }

    public static HumanoidModel<LivingEntity> outer() {
        if (outer == null) {
            outer = new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(OUTER));
        }
        return outer;
    }

    private static HumanoidModel<LivingEntity> inner() {
        if (inner == null) {
            inner = new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(INNER));
        }
        return inner;
    }

    /**
     * Vertel Minecraft dat de drie stukken harnas dit model gebruiken in plaats van het gewone
     * harnasmodel. (Minecraft neemt zelf de houding van je lichaam over.)
     */
    public static void registerExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot,
                                                          HumanoidModel<?> original) {
                HumanoidModel<LivingEntity> model = forSlot(slot);
                if (slot == EquipmentSlot.CHEST) {
                    // Hetzelfde model tekent elke borstplaat: per keer aan- of uitzetten.
                    boolean pods = RocketPackItem.installedOn(stack);
                    model.body.getChild("rocket_pod_right").visible = pods;
                    model.body.getChild("rocket_pod_left").visible = pods;
                }
                return model;
            }
        }, ModItems.TECH_CHESTPLATE.get(), ModItems.TECH_LEGGINGS.get(), ModItems.TECH_BOOTS.get());
    }

    // ================================================================ Borst en laarzen

    public static LayerDefinition createOuter() {
        // Het buitenste harnas: OUTER_GROW pixels om je heen (de benen 0,1 minder). Een gewoon harnas heeft hier 1.
        MeshDefinition mesh = HumanoidArmorModel.createBodyLayer(new CubeDeformation(OUTER_GROW));
        PartDefinition root = mesh.getRoot();

        // De platen hieronder stonden op hele en halve pixels rond een harnas van 1 pixel dik. Het harnas is nu THINNER
        // dunner, dus alles op je borst schuift zoveel naar achteren (t) en alles op je rug zoveel naar voren.
        float t = THINNER;
        PartDefinition body = root.getChild("body");
        // De reactor steekt een pixel voor de borstplaat uit, precies op het blauwe rondje.
        body.addOrReplaceChild("reactor", CubeListBuilder.create().texOffs(64, 0)
                .addBox(-1.5f, 1.5f, -4f + t, 3, 3, 1), PartPose.ZERO);
        body.addOrReplaceChild("chest_right", CubeListBuilder.create().texOffs(72, 0)
                .addBox(-4f, 0.5f, -3.5f + t, 3, 4, 1), PartPose.ZERO);
        body.addOrReplaceChild("chest_left", CubeListBuilder.create().texOffs(72, 0).mirror()
                .addBox(1f, 0.5f, -3.5f + t, 3, 4, 1), PartPose.ZERO);
        for (int i = 0; i < 3; i++) {
            body.addOrReplaceChild("abs_" + i, CubeListBuilder.create().texOffs(80, 0)
                    .addBox(-3f, 6.3f + i * 1.6f, -3.4f + t, 6, 1, 1), PartPose.ZERO);
        }
        body.addOrReplaceChild("back_plate", CubeListBuilder.create().texOffs(96, 0)
                .addBox(-3f, 1f, 2.5f - t, 6, 7, 1), PartPose.ZERO);
        body.addOrReplaceChild("vent_right", CubeListBuilder.create().texOffs(112, 0)
                .addBox(-2.5f, 8f, 2.6f - t, 2, 2, 1), PartPose.ZERO);
        body.addOrReplaceChild("vent_left", CubeListBuilder.create().texOffs(112, 0).mirror()
                .addBox(0.5f, 8f, 2.6f - t, 2, 2, 1), PartPose.ZERO);
        // Raketbuizen op de rug (raketpakket): schuin naar achteren en een beetje naar buiten.
        body.addOrReplaceChild("rocket_pod_right", CubeListBuilder.create().texOffs(96, 48)
                .addBox(-1.5f, -5f, -1.5f, 3, 5, 3), PartPose.offsetAndRotation(-3.2f, 2.5f, 5f - t, -0.25f, 0, 0.2f));
        body.addOrReplaceChild("rocket_pod_left", CubeListBuilder.create().texOffs(96, 48).mirror()
                .addBox(-1.5f, -5f, -1.5f, 3, 5, 3), PartPose.offsetAndRotation(3.2f, 2.5f, 5f - t, -0.25f, 0, -0.2f));

        // Armen: het midden van de rechterarm ligt 1 pixel naar buiten (x = -1), van de linker
        // 1 pixel de andere kant op (x = +1).
        arm(root.getChild("right_arm"), -1, false);
        arm(root.getChild("left_arm"), 1, true);
        boot(root.getChild("right_leg"), false);
        boot(root.getChild("left_leg"), true);
        return LayerDefinition.create(mesh, 128, 64);
    }

    /**
     * Een doos die rondom (links, rechts, voor en achter) {@link #THINNER} plus {@link #FLATTER} smaller is dan zijn
     * hele pixels, en even hoog blijft. Zo blijft het plaatje erop precies passen: dat hangt aan de hele pixels van de
     * doos, niet aan hoe groot hij getekend wordt.
     */
    private static final CubeDeformation SLIM = new CubeDeformation(-(THINNER + FLATTER), 0, -(THINNER + FLATTER));

    private static void arm(PartDefinition arm, float centreX, boolean mirror) {
        float t = THINNER;
        // Het schouderstuk kantelt een beetje naar buiten, zoals een schouderplaat. Het zakt mee met de bovenkant van
        // de (dunnere) arm, en is rondom zoveel smaller.
        arm.addOrReplaceChild("pauldron", mirrored(CubeListBuilder.create().texOffs(64, 16), mirror)
                .addBox(centreX - 3.5f, -3.8f + t + FLATTER, -3.5f, 7, 3, 7, SLIM),
                PartPose.rotation(0, 0, centreX * 0.12f));
        arm.addOrReplaceChild("gauntlet", mirrored(CubeListBuilder.create().texOffs(92, 16), mirror)
                .addBox(centreX - 3.5f, 6.5f, -3.5f, 7, 3, 7, SLIM), PartPose.ZERO);
        // De laser cannon in je handpalm: een halve pixel onder het eind van de arm van het harnas.
        arm.addOrReplaceChild("laser_cannon", mirrored(CubeListBuilder.create().texOffs(64, 28), mirror)
                .addBox(centreX - 1.5f, 10.5f - t, -1.5f, 3, 1, 3), PartPose.ZERO);
    }

    private static void boot(PartDefinition leg, boolean mirror) {
        float t = THINNER;
        leg.addOrReplaceChild("boot_shell", mirrored(CubeListBuilder.create().texOffs(64, 36), mirror)
                .addBox(-3.5f, 7.5f, -3.5f, 7, 4, 7, SLIM), PartPose.ZERO);
        // De neus: een kwart pixel smaller dan de schaal (anders vallen hun zijkanten precies samen en flikkeren ze).
        leg.addOrReplaceChild("boot_toe", mirrored(CubeListBuilder.create().texOffs(92, 36), mirror)
                .addBox(-3f, 10f - t, -4f + t + FLATTER, 6, 3, 1, new CubeDeformation(-0.25f - FLATTER, 0, 0)),
                PartPose.ZERO);
        leg.addOrReplaceChild("boot_sole", mirrored(CubeListBuilder.create().texOffs(64, 48), mirror)
                .addBox(-3.5f, 12f - t, -3.5f, 7, 1, 7, SLIM), PartPose.ZERO);
    }

    // ================================================================ Broek

    public static LayerDefinition createInner() {
        // Het binnenste harnas: INNER_GROW pixels om je heen (de benen 0,1 minder). Een gewoon harnas heeft hier 0,5.
        MeshDefinition mesh = HumanoidArmorModel.createBodyLayer(new CubeDeformation(INNER_GROW));
        PartDefinition root = mesh.getRoot();
        // De gesp steekt net voor de borstplaat uit, dus hij schuift mee met de borstplaat (THINNER).
        root.getChild("body").addOrReplaceChild("buckle", CubeListBuilder.create().texOffs(88, 0)
                .addBox(-1.5f, 9.5f, -3.2f + THINNER, 3, 2, 1), PartPose.ZERO);
        leg(root.getChild("right_leg"), -1, false);
        leg(root.getChild("left_leg"), 1, true);
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** {@code outside}: -1 voor het rechterbeen (buiten is -x), +1 voor het linker. */
    private static void leg(PartDefinition leg, int outside, boolean mirror) {
        // De knie en de dijplaat: mee met de (dunnere) broek, en nog eens 0,2 platter (ze staken 0,8 pixel uit).
        float in = INNER_THINNER + 0.2f;
        leg.addOrReplaceChild("knee", mirrored(CubeListBuilder.create().texOffs(64, 0), mirror)
                .addBox(-2f, 4f, -3.2f + in, 4, 3, 1), PartPose.ZERO);
        float x = outside < 0 ? -3.2f + in : 2.2f - in;
        leg.addOrReplaceChild("thigh", mirrored(CubeListBuilder.create().texOffs(76, 0), mirror)
                .addBox(x, 0.5f, -2f, 1, 4, 4), PartPose.ZERO);
    }

    private static CubeListBuilder mirrored(CubeListBuilder builder, boolean mirror) {
        return mirror ? builder.mirror() : builder;
    }
}
