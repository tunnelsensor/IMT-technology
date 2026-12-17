package com.senne.imttech.resources;

import com.senne.imttech.ImtTech;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Het vloeibare ijzer als echte vloeistof (hoofdstuk 142, open stuk): een vloeistoftype met bron en stroom, een blok en een
 * emmer. De smelter en de gietvormen laten het via de vloeistof-capability van NeoForge door, dus buizen van andere mods
 * kunnen het ook pompen. Het is heet: wie erin staat vat vuur (net als lava, maar het stroomt traag en verspreidt zich
 * niet ver).
 */
public final class MoltenIron {
    private MoltenIron() {}

    public static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, ImtTech.MODID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, ImtTech.MODID);

    public static final DeferredHolder<FluidType, FluidType> TYPE = TYPES.register("molten_iron", () -> new FluidType(
            FluidType.Properties.create().density(3000).viscosity(6000).temperature(1800).lightLevel(12)
                    .canSwim(false).canDrown(false).sound(SoundActions.BUCKET_FILL, net.minecraft.sounds.SoundEvents.BUCKET_FILL_LAVA)
                    .sound(SoundActions.BUCKET_EMPTY, net.minecraft.sounds.SoundEvents.BUCKET_EMPTY_LAVA)));

    public static final DeferredHolder<Fluid, FlowingFluid> SOURCE = FLUIDS.register("molten_iron",
            () -> new BaseFlowingFluid.Source(properties()));
    public static final DeferredHolder<Fluid, FlowingFluid> FLOWING = FLUIDS.register("flowing_molten_iron",
            () -> new BaseFlowingFluid.Flowing(properties()));

    public static final DeferredBlock<LiquidBlock> BLOCK = ModBlocks.BLOCKS.register("molten_iron",
            () -> new LiquidBlock(SOURCE.get(), BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).replaceable()
                    .noCollission().strength(100.0f).noLootTable().pushReaction(PushReaction.DESTROY).lightLevel(state -> 12)
                    .liquid()));

    public static final net.neoforged.neoforge.registries.DeferredItem<Item> BUCKET = ModItems.ITEMS.register("molten_iron_bucket",
            () -> new BucketItem(SOURCE.get(), new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));

    private static BaseFlowingFluid.Properties properties() {
        return new BaseFlowingFluid.Properties(TYPE, SOURCE, FLOWING).block(BLOCK).bucket(BUCKET).slopeFindDistance(2)
                .levelDecreasePerBlock(2).tickRate(30);
    }

    public static void register(IEventBus modEventBus) {
        TYPES.register(modEventBus);
        FLUIDS.register(modEventBus);
    }
}
