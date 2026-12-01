package com.senne.imttech.crystal;

import com.senne.imttech.ImtTech;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Alles wat Minecraft van de e-chest hack (hoofdstuk 164) moet kennen, op één plek: het Soul Crystal, de Blood Drop (met
 * het data component dat zegt van wie het bloed is), de twee blokken van de machine (de Crystal Cradle en de Focus Laser), de
 * binnenkant van de cradle en de soort schade van de overname. Net als het gasmasker en de rugzakken heeft dit zijn eigen
 * lijsten, die {@link #register} bij het opstarten aanmeldt; voor Minecraft zijn het gewoon dingen van imttech.
 */
public final class CrystalRegistry {
    private CrystalRegistry() {}

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ImtTech.MODID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ImtTech.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ImtTech.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ImtTech.MODID);

    // ================================================================ Het kristal en het bloed

    /**
     * Het Soul Crystal (jouw wens: "je moet naar de end om een crystal te halen"): je vindt het in het End Lab van Biebia's,
     * in de machine in de kluis. Er is geen recept: wie er een wil, moet er een gaan halen. Zie SoulCrystalItem.
     */
    public static final DeferredItem<SoulCrystalItem> SOUL_CRYSTAL = ITEMS.registerItem("soul_crystal", SoulCrystalItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());

    /**
     * De Blood Drop (jouw wens: "een bloed druppel, dit krijg je door een speler te killen en het uit de body te halen"). Van
     * wie het bloed is, staat in {@link #BLOOD}. Zie BloodDropItem.
     */
    public static final DeferredItem<BloodDropItem> BLOOD_DROP = ITEMS.registerItem("blood_drop", BloodDropItem::new,
            new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));

    /** Van wie een Blood Drop is (zijn nummer en zijn naam). Een druppel zonder dit (uit het creative-menu) is van niemand. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Blood>> BLOOD =
            COMPONENTS.registerComponentType("blood", builder -> builder
                    .persistent(Blood.CODEC)
                    .networkSynchronized(Blood.STREAM_CODEC));

    /**
     * Hoeveel stroom er in een Soul Crystal zit (FE). Een kristal zonder dit component is vol (zo komt het uit het End Lab en
     * het creative-menu). Na een overname is het 0: de machine laadt het weer op (jouw antwoord van 1 december).
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> CRYSTAL_ENERGY =
            COMPONENTS.registerComponentType("crystal_energy", builder -> builder
                    .persistent(com.mojang.serialization.Codec.intRange(0, Integer.MAX_VALUE))
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    // ================================================================ De machine

    /**
     * De Crystal Cradle: het hart van de machine. Het kristal ligt erin, en hier zet je de machine aan en uit. Sterk genoeg om
     * zijn eigen ontploffing te overleven (zoals obsidiaan): het kristal ontploft, de machine blijft staan.
     */
    public static final DeferredBlock<CrystalCradleBlock> CRYSTAL_CRADLE = BLOCKS.registerBlock("crystal_cradle",
            CrystalCradleBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(5.0f, 1200.0f)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(CrystalCradleBlock.LIT) ? 12 : 0));

    /**
     * De Focus Laser: vier stuks rond de cradle, elk met zijn lens naar het kristal ("een setup met langs elke kant een laser
     * in de crystal gericht"). Op netstroom. Ook zo sterk als obsidiaan.
     */
    public static final DeferredBlock<FocusLaserBlock> FOCUS_LASER = BLOCKS.registerBlock("focus_laser",
            FocusLaserBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(5.0f, 1200.0f)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(FocusLaserBlock.LIT) ? 9 : 0));

    public static final DeferredItem<BlockItem> CRYSTAL_CRADLE_ITEM = ITEMS.registerSimpleBlockItem("crystal_cradle",
            CRYSTAL_CRADLE, new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<BlockItem> FOCUS_LASER_ITEM = ITEMS.registerSimpleBlockItem("focus_laser",
            FOCUS_LASER, new Item.Properties().rarity(Rarity.UNCOMMON));

    /** De binnenkant van de cradle: het kristal, of de machine aan staat, en hoe ver hij is (zie CrystalCradleBlockEntity). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrystalCradleBlockEntity>> CRADLE_ENTITY =
            BLOCK_ENTITIES.register("crystal_cradle",
                    () -> new BlockEntityType<>(CrystalCradleBlockEntity::new, java.util.Set.of(CRYSTAL_CRADLE.get()), null));

    // ================================================================ Schade

    /**
     * De schade van de overname zelf ("jij kan dood gaan bij de overname van de speler"): gaat door je harnas, je schild en
     * je betoveringen heen en duwt je niet weg (data/imttech/damage_type/soul_link.json en de tags bij minecraft).
     */
    public static final ResourceKey<DamageType> SOUL_LINK =
            ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "soul_link"));

    public static DamageSource linkDamage(Level level) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(SOUL_LINK));
    }

    /** Bij het opstarten (Crystals.register): alle lijsten aanmelden. */
    static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        COMPONENTS.register(modEventBus);
    }
}
