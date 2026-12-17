package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.resources.BeltBlock;
import com.senne.imttech.resources.PumpBlock;
import com.senne.imttech.resources.SieveBlockEntity;
import com.senne.imttech.resources.SieveMeshes;
import com.senne.imttech.station.ChargerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor de grondstoffenketen, ronde 1 (hoofdstuk 142): de Pomp, het zeefblok met zijn meshes en de Belt.
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class ResourceGameTests {
    private ResourceGameTests() {}

    private static final String ARENA = "empty";

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    private static int count(SieveBlockEntity sieve, net.minecraft.world.item.Item item) {
        int total = 0;
        for (int slot = SieveBlockEntity.FIRST_OUT; slot < SieveBlockEntity.SLOT_COUNT; slot++) {
            if (sieve.getItem(slot).is(item)) {
                total += sieve.getItem(slot).getCount();
            }
        }
        return total;
    }

    private static void power(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.HEAT_GENERATOR.get());
        ((ChargerBlockEntity) helper.getBlockEntity(pos)).fill(20_000);
    }

    /** De Pomp op water, met stroom en een zeefblok met een mesh voor zich: van water komt zand. Zonder mesh niet. */
    @GameTest(template = ARENA, timeoutTicks = 400, batch = "resources")
    public static void pump_and_sieve_make_sand_from_water(GameTestHelper helper) {
        BlockPos pump = new BlockPos(6, 3, 6);
        helper.setBlock(pump.below(), Blocks.WATER);
        power(helper, pump.west());
        helper.setBlock(pump, ModBlocks.PUMP.get().defaultBlockState().setValue(PumpBlock.FACING, Direction.EAST));
        helper.setBlock(pump.east(), ModBlocks.SIEVE.get());
        SieveBlockEntity sieve = (SieveBlockEntity) helper.getBlockEntity(pump.east());
        helper.runAfterDelay(150, () -> {
            check(sieve.water() > 0, "De Pomp had water in het zeefblok moeten duwen");
            check(count(sieve, Items.SAND) == 0, "Zonder mesh mag er geen zand komen");
            sieve.setItem(SieveBlockEntity.SLOT_MESH, new ItemStack(ModItems.MESH_STRING.get()));
        });
        helper.succeedWhen(() -> check(count(sieve, Items.SAND) > 0, "Met een mesh had er zand uit het water moeten komen"));
    }

    /** Zand geeft grind, vuursteen of klei; grind geeft ijzerklompjes met een kans die met het level van het mesh stijgt. */
    @GameTest(template = ARENA, batch = "resources")
    public static void sieve_chances_follow_mesh_level(GameTestHelper helper) {
        RandomSource random = RandomSource.create(142);
        int[] nuggets = new int[4];
        for (int level = 1; level <= 3; level++) {
            for (int i = 0; i < 20_000; i++) {
                if (SieveBlockEntity.roll(new ItemStack(Items.GRAVEL), level, random).is(Items.IRON_NUGGET)) {
                    nuggets[level]++;
                }
            }
        }
        check(nuggets[1] > 100 && nuggets[1] < 300, "Level 1 (1%) gaf " + nuggets[1] + " van 20000");
        check(nuggets[2] > 800 && nuggets[2] < 1200, "Level 2 (5%) gaf " + nuggets[2] + " van 20000");
        check(nuggets[3] > 1800 && nuggets[3] < 2200, "Level 3 (10%) gaf " + nuggets[3] + " van 20000");
        boolean gravel = false, flint = false, clay = false;
        for (int i = 0; i < 500; i++) {
            ItemStack out = SieveBlockEntity.roll(new ItemStack(Items.SAND), 1, random);
            gravel |= out.is(Items.GRAVEL);
            flint |= out.is(Items.FLINT);
            clay |= out.is(Items.CLAY_BALL);
            check(!out.isEmpty(), "Zand geeft altijd iets");
        }
        check(gravel && flint && clay, "Uit zand horen grind, vuursteen en klei te komen");
        check(SieveMeshes.level(new ItemStack(ModItems.MESH_DIAMOND.get())) == 3 && SieveMeshes.level(new ItemStack(Items.STICK)) == 0,
                "Meshlevels kloppen niet");
        helper.succeed();
    }

    /** Een Belt haalt voorwerpen uit een kist achter hem en legt ze in het zeefblok voor hem, maar alleen met stroom. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "resources")
    public static void belt_moves_items_only_with_power(GameTestHelper helper) {
        BlockPos belt = new BlockPos(6, 3, 6);
        helper.setBlock(belt.west(), Blocks.CHEST);
        ((ChestBlockEntity) helper.getBlockEntity(belt.west())).setItem(0, new ItemStack(Items.GRAVEL, 8));
        helper.setBlock(belt.east(), ModBlocks.SIEVE.get());
        helper.setBlock(belt, ModBlocks.BELT.get().defaultBlockState().setValue(BeltBlock.FACING, Direction.EAST));
        SieveBlockEntity sieve = (SieveBlockEntity) helper.getBlockEntity(belt.east());
        helper.runAfterDelay(60, () -> {
            check(sieve.getItem(SieveBlockEntity.SLOT_IN).isEmpty(), "Zonder stroom mag de Belt niets verplaatsen");
            power(helper, belt.north());
        });
        helper.succeedWhen(() -> check(sieve.getItem(SieveBlockEntity.SLOT_IN).is(Items.GRAVEL),
                "Met stroom had het grind in het zeefblok moeten liggen"));
    }

    /** Een smelter met zijn kubus van casings, midden op (6,4,6), voorkant naar het zuiden (zijn gietvorm komt op z = 8). */
    private static com.senne.imttech.resources.SmelterBlockEntity smelter(GameTestHelper helper, boolean complete) {
        BlockPos center = new BlockPos(6, 4, 6);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dy != 0 || dz != 0) {
                        helper.setBlock(center.offset(dx, dy, dz), ModBlocks.SMELTER_CASING.get());
                    }
                }
            }
        }
        BlockPos front = center.south();
        helper.setBlock(front, ModBlocks.SMELTER.get().defaultBlockState()
                .setValue(com.senne.imttech.resources.SmelterBlock.FACING, Direction.SOUTH));
        if (!complete) {
            helper.setBlock(center.north(), Blocks.AIR);
        }
        power(helper, center.east(2));
        return (com.senne.imttech.resources.SmelterBlockEntity) helper.getBlockEntity(front);
    }

    /** Negen ijzerklompjes in de smelter worden vloeibaar ijzer, door een gietvorm tegen hem aan een ingot. */
    @GameTest(template = ARENA, timeoutTicks = 600, batch = "resources")
    public static void smelter_makes_an_ingot_in_a_cast(GameTestHelper helper) {
        var smelter = smelter(helper, true);
        BlockPos cast = new BlockPos(6, 4, 8);
        helper.setBlock(cast, ModBlocks.CAST.get());
        var castEntity = (com.senne.imttech.resources.CastBlockEntity) helper.getBlockEntity(cast);
        check(smelter.handler().insertItem(0, new ItemStack(Items.IRON_NUGGET, 9), false).isEmpty(), "Klompjes moeten erin");
        check(smelter.handler().insertItem(0, new ItemStack(Items.GOLD_NUGGET), true).getCount() == 1, "Alleen ijzer");
        helper.succeedWhen(() -> check(castEntity.ingot().is(Items.IRON_INGOT), "De gietvorm had een ingot moeten geven"));
    }

    /** Zonder complete kubus smelt hij niet. */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "resources")
    public static void smelter_needs_the_full_cube(GameTestHelper helper) {
        var smelter = smelter(helper, false);
        smelter.handler().insertItem(0, new ItemStack(Items.IRON_NUGGET, 9), false);
        helper.runAfterDelay(120, () -> {
            check(smelter.molten() == 0 && smelter.buffer().getCount() == 9, "Een onvolledige kubus mag niet smelten");
            helper.succeed();
        });
    }

    /** Door pijpen stroomt het ijzer alleen als er een Pomp met stroom tegen het pijpennet staat. */
    @GameTest(template = ARENA, timeoutTicks = 700, batch = "resources")
    public static void pipes_need_a_pump_to_flow(GameTestHelper helper) {
        var smelter = smelter(helper, true);
        helper.setBlock(new BlockPos(6, 4, 8), ModBlocks.PIPE.get());
        helper.setBlock(new BlockPos(6, 4, 9), ModBlocks.PIPE.get());
        BlockPos cast = new BlockPos(6, 4, 10);
        helper.setBlock(cast, ModBlocks.CAST.get());
        var castEntity = (com.senne.imttech.resources.CastBlockEntity) helper.getBlockEntity(cast);
        smelter.setMolten(90);
        helper.runAfterDelay(80, () -> {
            check(castEntity.molten() == 0 && smelter.molten() == 90, "Zonder pomp mag er niets stromen");
            power(helper, new BlockPos(5, 4, 9).west());
            helper.setBlock(new BlockPos(5, 4, 9), ModBlocks.PUMP.get());
        });
        helper.succeedWhen(() -> check(castEntity.ingot().is(Items.IRON_INGOT), "Met een pomp had er een ingot moeten komen"));
    }

    /** Een Pomp op water duwt het door pijpen in de watertank van een Polymerizer (alleen met stroom). */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "resources")
    public static void pump_pushes_water_through_pipes_into_a_tank(GameTestHelper helper) {
        BlockPos pump = new BlockPos(6, 3, 6);
        helper.setBlock(pump.below(), Blocks.WATER);
        helper.setBlock(pump.east(), ModBlocks.PIPE.get());
        helper.setBlock(pump.east(2), ModBlocks.PIPE.get());
        helper.setBlock(pump.east(3), ModBlocks.POLYMERIZER.get());
        helper.setBlock(pump, ModBlocks.PUMP.get());
        var tank = (com.senne.imttech.plastic.PolymerizerBlockEntity) helper.getBlockEntity(pump.east(3));
        helper.runAfterDelay(40, () -> {
            check(tank.waterAmount() == 0, "Zonder stroom mag er geen water komen");
            power(helper, pump.west());
        });
        helper.succeedWhen(() -> check(tank.waterAmount() > 0, "Met stroom had er water in de tank moeten komen"));
    }

    /** Het vloeibare ijzer is een echte vloeistof: de smelter laat het eruit, een gietvorm neemt het aan, ander water niet. */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "resources")
    public static void molten_iron_is_a_real_fluid(GameTestHelper helper) {
        var smelter = smelter(helper, true);
        smelter.setMolten(100);
        BlockPos cast = new BlockPos(6, 4, 8);
        helper.setBlock(cast, ModBlocks.CAST.get());
        var castEntity = (com.senne.imttech.resources.CastBlockEntity) helper.getBlockEntity(cast);
        var iron = com.senne.imttech.resources.MoltenIron.SOURCE.get();
        var drained = smelter.fluids().drain(40, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        check(drained.getFluid() == iron && drained.getAmount() == 40 && smelter.molten() == 60, "De smelter had 40 mB moeten afgeven");
        check(castEntity.fluids().fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 50),
                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE) == 0, "Water mag niet in een gietvorm");
        check(castEntity.fluids().fill(new net.neoforged.neoforge.fluids.FluidStack(iron, 500),
                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE) == com.senne.imttech.resources.Molten.perIngot(),
                "Een gietvorm neemt precies één ingot aan");
        helper.succeedWhen(() -> check(castEntity.ingot().is(Items.IRON_INGOT), "Er had een ingot moeten komen"));
    }
}
