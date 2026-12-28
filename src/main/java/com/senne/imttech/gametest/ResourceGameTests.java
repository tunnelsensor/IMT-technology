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

    /** Een Funnel haalt uit een kist en legt op de band eronder; de Funnel aan het eind stopt het in de andere kist. */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "resources")
    public static void funnels_move_items_from_chest_over_belt_into_chest(GameTestHelper helper) {
        BlockPos first = new BlockPos(4, 3, 6);
        for (int x = 0; x < 3; x++) {
            helper.setBlock(first.east(x), ModBlocks.BELT.get().defaultBlockState().setValue(BeltBlock.FACING, Direction.EAST));
        }
        power(helper, first.north());
        BlockPos from = first.above().west();
        BlockPos to = first.above().east(3);
        helper.setBlock(from, Blocks.CHEST);
        helper.setBlock(to, Blocks.CHEST);
        ((ChestBlockEntity) helper.getBlockEntity(from)).setItem(0, new ItemStack(Items.GRAVEL, 6));
        var funnel = ModBlocks.FUNNEL.get().defaultBlockState();
        helper.setBlock(first.above(), funnel.setValue(com.senne.imttech.resources.FunnelBlock.FACING, Direction.EAST)
                .setValue(com.senne.imttech.resources.FunnelBlock.OUT, true));
        helper.setBlock(first.above().east(2), funnel.setValue(com.senne.imttech.resources.FunnelBlock.FACING, Direction.WEST));
        helper.succeedWhen(() -> {
            ChestBlockEntity chest = (ChestBlockEntity) helper.getBlockEntity(to);
            int moved = chest.countItem(Items.GRAVEL);
            check(moved == 6, "In de tweede kist: " + moved);
        });
    }

    /** Met een funnel in je hand op een band klikken (zonder sneaken) zet hem erop, met zijn rug naar de kist. */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "resources")
    public static void funnel_is_placed_on_a_belt_by_clicking_it(GameTestHelper helper) {
        BlockPos belt = new BlockPos(6, 3, 6);
        helper.setBlock(belt, ModBlocks.BELT.get().defaultBlockState().setValue(BeltBlock.FACING, Direction.EAST));
        helper.setBlock(belt.east(), Blocks.CHEST); // aan het eind van de band, op dezelfde hoogte
        var player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        ItemStack stack = new ItemStack(ModItems.FUNNEL.get());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        BlockPos at = helper.absolutePos(belt);
        player.gameMode.useItemOn(player, helper.getLevel(), stack, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atBottomCenterOf(at).add(0, 0.25, 0),
                        Direction.UP, at, false));
        var placed = helper.getBlockState(belt.above());
        check(placed.is(ModBlocks.FUNNEL.get()), "Geen funnel op de band");
        check(placed.getValue(com.senne.imttech.resources.FunnelBlock.FACING) == Direction.WEST, "De rug wijst niet naar de kist");
        check(!placed.getValue(com.senne.imttech.resources.FunnelBlock.OUT), "De band loopt naar de kist: hij hoort erin te stoppen");
        helper.succeed();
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

    private static void beltAt(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ModBlocks.BELT.get().defaultBlockState().setValue(BeltBlock.FACING, facing));
        power(helper, pos.south());
    }

    private static BeltBlock.Course courseOf(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(BeltBlock.COURSE);
    }

    /** Een bocht (hoofdstuk 178): een band die van de zijkant gevoed wordt, haalt van die kant en brengt het grind om de hoek. */
    @GameTest(template = ARENA, timeoutTicks = 400, batch = "resources")
    public static void belt_turns_a_corner(GameTestHelper helper) {
        helper.setBlock(new BlockPos(4, 3, 6), Blocks.CHEST);
        ((ChestBlockEntity) helper.getBlockEntity(new BlockPos(4, 3, 6))).setItem(0, new ItemStack(Items.GRAVEL, 8));
        helper.setBlock(new BlockPos(6, 3, 5), ModBlocks.SIEVE.get());
        beltAt(helper, new BlockPos(5, 3, 6), Direction.EAST);
        beltAt(helper, new BlockPos(6, 3, 6), Direction.NORTH);
        check(courseOf(helper, new BlockPos(6, 3, 6)) == BeltBlock.Course.LEFT, "De band naast een zijdelingse band moet een bocht zijn");
        SieveBlockEntity sieve = (SieveBlockEntity) helper.getBlockEntity(new BlockPos(6, 3, 5));
        helper.succeedWhen(() -> check(sieve.getItem(SieveBlockEntity.SLOT_IN).is(Items.GRAVEL), "Het grind had om de hoek moeten komen"));
    }

    /** Zet je een band dwars van het eind van een rij af, dan draait dat laatste blok mee en wordt het de bocht. */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "resources")
    public static void belt_corner_turns_toward_the_next_belt(GameTestHelper helper) {
        beltAt(helper, new BlockPos(7, 3, 6), Direction.WEST);
        beltAt(helper, new BlockPos(6, 3, 6), Direction.WEST);
        beltAt(helper, new BlockPos(5, 3, 6), Direction.WEST);
        helper.setBlock(new BlockPos(5, 3, 5), ModBlocks.BELT.get().defaultBlockState().setValue(BeltBlock.FACING, Direction.NORTH)); // boven het eind van de rij, wijst weg
        check(helper.getBlockState(new BlockPos(5, 3, 6)).getValue(BeltBlock.FACING) == Direction.NORTH,
                "Het laatste blok van de rij had naar de nieuwe band moeten draaien");
        check(courseOf(helper, new BlockPos(5, 3, 6)) != BeltBlock.Course.STRAIGHT, "Het hoekblok had een bocht moeten worden");
        helper.succeed();
    }

    /** Een helling omhoog: de band voor een band een blok hoger stijgt mee en brengt het grind naar boven. */
    @GameTest(template = ARENA, timeoutTicks = 400, batch = "resources")
    public static void belt_climbs_a_slope(GameTestHelper helper) {
        helper.setBlock(new BlockPos(3, 3, 6), Blocks.CHEST);
        ((ChestBlockEntity) helper.getBlockEntity(new BlockPos(3, 3, 6))).setItem(0, new ItemStack(Items.GRAVEL, 8));
        helper.setBlock(new BlockPos(7, 4, 6), ModBlocks.SIEVE.get());
        beltAt(helper, new BlockPos(4, 3, 6), Direction.EAST);
        beltAt(helper, new BlockPos(6, 4, 6), Direction.EAST);
        beltAt(helper, new BlockPos(5, 3, 6), Direction.EAST);
        check(courseOf(helper, new BlockPos(5, 3, 6)) == BeltBlock.Course.UP, "De band voor een hogere band moet stijgen");
        SieveBlockEntity sieve = (SieveBlockEntity) helper.getBlockEntity(new BlockPos(7, 4, 6));
        helper.succeedWhen(() -> check(sieve.getItem(SieveBlockEntity.SLOT_IN).is(Items.GRAVEL), "Het grind had boven moeten komen"));
    }

    /** Een helling omlaag: de band achter een hogere band daalt mee. */
    @GameTest(template = ARENA, timeoutTicks = 400, batch = "resources")
    public static void belt_descends_a_slope(GameTestHelper helper) {
        helper.setBlock(new BlockPos(3, 4, 6), Blocks.CHEST);
        ((ChestBlockEntity) helper.getBlockEntity(new BlockPos(3, 4, 6))).setItem(0, new ItemStack(Items.GRAVEL, 8));
        helper.setBlock(new BlockPos(6, 3, 6), ModBlocks.SIEVE.get());
        beltAt(helper, new BlockPos(4, 4, 6), Direction.EAST);
        beltAt(helper, new BlockPos(5, 3, 6), Direction.EAST);
        check(courseOf(helper, new BlockPos(5, 3, 6)) == BeltBlock.Course.DOWN, "De band onder een hogere band moet dalen");
        SieveBlockEntity sieve = (SieveBlockEntity) helper.getBlockEntity(new BlockPos(6, 3, 6));
        helper.succeedWhen(() -> check(sieve.getItem(SieveBlockEntity.SLOT_IN).is(Items.GRAVEL), "Het grind had beneden moeten komen"));
    }

    private static void dropItem(GameTestHelper helper, BlockPos at, ItemStack stack) {
        net.minecraft.world.phys.Vec3 v = helper.absoluteVec(new net.minecraft.world.phys.Vec3(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5));
        net.minecraft.world.entity.item.ItemEntity item = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(), v.x, v.y, v.z, stack, 0, 0, 0);
        item.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        helper.getLevel().addFreshEntity(item);
    }

    /** Wat je op een band gooit, rijdt mee (welk voorwerp ook), en één band met stroom voedt de hele keten. */
    @GameTest(template = ARENA, timeoutTicks = 400, batch = "resources")
    public static void belt_carries_dropped_items_and_shares_power(GameTestHelper helper) {
        helper.setBlock(new BlockPos(7, 3, 6), ModBlocks.SIEVE.get());
        for (int x = 3; x <= 6; x++) {
            helper.setBlock(new BlockPos(x, 3, 6), ModBlocks.BELT.get().defaultBlockState().setValue(BeltBlock.FACING, Direction.EAST));
        }
        power(helper, new BlockPos(6, 3, 6).south()); // alleen de laatste band krijgt stroom
        dropItem(helper, new BlockPos(3, 3, 6), new ItemStack(Items.GRAVEL, 3));
        SieveBlockEntity sieve = (SieveBlockEntity) helper.getBlockEntity(new BlockPos(7, 3, 6));
        helper.succeedWhen(() -> check(sieve.getItem(SieveBlockEntity.SLOT_IN).is(Items.GRAVEL),
                "Het voorwerp had over alle vier de banden naar het zeefblok moeten rijden"));
    }

    /** Aan het eind van de band valt een voorwerp eraf als daar geen blok staat. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "resources")
    public static void belt_drops_items_off_the_end(GameTestHelper helper) {
        beltAt(helper, new BlockPos(5, 3, 6), Direction.EAST);
        beltAt(helper, new BlockPos(6, 3, 6), Direction.EAST);
        dropItem(helper, new BlockPos(5, 3, 6), new ItemStack(Items.STICK));
        helper.succeedWhen(() -> {
            var items = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(net.minecraft.world.phys.Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(7, 3, 5))), net.minecraft.world.phys.Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(9, 5, 8)))));
            check(!items.isEmpty(), "De stok had van het eind van de band moeten vallen");
        });
    }

    /** De schermen (hoofdstuk 178): klompjes in het vak van de smelter, de ingot uit de gietvorm, en de meters kloppen. */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "resources")
    public static void machine_screens_work(GameTestHelper helper) {
        net.minecraft.server.level.ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos smelterPos = new BlockPos(6, 3, 6);
        helper.setBlock(smelterPos, ModBlocks.SMELTER.get());
        com.senne.imttech.resources.SmelterBlockEntity smelter = (com.senne.imttech.resources.SmelterBlockEntity) helper.getBlockEntity(smelterPos);
        com.senne.imttech.resources.MachineMenu menu = com.senne.imttech.resources.MachineMenu.smelter(1, player.getInventory(), smelter);
        menu.getSlot(0).set(new ItemStack(Items.IRON_NUGGET, 5));
        check(smelter.buffer().getCount() == 5, "Klompjes in het vak horen in de smelter te zitten");
        check(!menu.getSlot(0).mayPlace(new ItemStack(Items.STICK)), "Alleen ijzerklompjes passen in de smelter");
        check(menu.value(1) > 0 && menu.value(4) == 0, "De smelter zonder casings hoort 'niet gevormd' te zeggen");
        BlockPos castPos = new BlockPos(3, 3, 3);
        helper.setBlock(castPos, ModBlocks.CAST.get());
        com.senne.imttech.resources.CastBlockEntity cast = (com.senne.imttech.resources.CastBlockEntity) helper.getBlockEntity(castPos);
        cast.fill(com.senne.imttech.resources.Molten.perIngot());
        for (int i = 0; i < com.senne.imttech.resources.Molten.castTicks() + 2; i++) {
            cast.serverTick();
        }
        com.senne.imttech.resources.MachineMenu castMenu = com.senne.imttech.resources.MachineMenu.cast(2, player.getInventory(), cast);
        check(castMenu.getSlot(0).getItem().is(Items.IRON_INGOT), "De ingot hoort in het vak van de gietvorm te liggen");
        ItemStack taken = castMenu.getSlot(0).remove(1);
        check(taken.is(Items.IRON_INGOT) && cast.ingot().isEmpty(), "De ingot eruit pakken hoort de gietvorm leeg te maken");
        BlockPos sievePos = new BlockPos(8, 3, 8);
        helper.setBlock(sievePos, ModBlocks.SIEVE.get());
        SieveBlockEntity sieve = (SieveBlockEntity) helper.getBlockEntity(sievePos);
        sieve.addWater(500);
        com.senne.imttech.resources.MachineMenu sieveMenu = com.senne.imttech.resources.MachineMenu.sieve(3, player.getInventory(), sieve);
        check(sieveMenu.value(0) == 500 && sieveMenu.value(4) == 0, "Het zeefscherm hoort het water en 'geen mesh' te tonen");
        check(!sieveMenu.getSlot(2).mayPlace(new ItemStack(Items.SAND)), "In de uitvakken van de zeef legt niemand iets");
        helper.succeed();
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

    /** Door pijpen stroomt het ijzer vooruit en omlaag vanzelf, zonder pomp. */
    @GameTest(template = ARENA, timeoutTicks = 700, batch = "resources")
    public static void pipes_flow_forward_and_down_without_a_pump(GameTestHelper helper) {
        var smelter = smelter(helper, true);
        helper.setBlock(new BlockPos(6, 4, 8), ModBlocks.PIPE.get());
        helper.setBlock(new BlockPos(6, 4, 9), ModBlocks.PIPE.get());
        helper.setBlock(new BlockPos(6, 3, 9), ModBlocks.PIPE.get());
        BlockPos cast = new BlockPos(6, 3, 10);
        helper.setBlock(cast, ModBlocks.CAST.get());
        var castEntity = (com.senne.imttech.resources.CastBlockEntity) helper.getBlockEntity(cast);
        smelter.setMolten(90);
        helper.succeedWhen(() -> check(castEntity.ingot().is(Items.IRON_INGOT), "Zonder pomp had het ijzer vooruit en omlaag moeten stromen"));
    }

    /** Omhoog stroomt het ijzer alleen als er een Pomp met stroom tegen het pijpennet staat. */
    @GameTest(template = ARENA, timeoutTicks = 700, batch = "resources")
    public static void pipes_need_a_pump_to_flow_up(GameTestHelper helper) {
        var smelter = smelter(helper, true);
        helper.setBlock(new BlockPos(6, 4, 8), ModBlocks.PIPE.get());
        helper.setBlock(new BlockPos(6, 5, 8), ModBlocks.PIPE.get());
        helper.setBlock(new BlockPos(6, 5, 9), ModBlocks.PIPE.get());
        BlockPos cast = new BlockPos(6, 5, 10);
        helper.setBlock(cast, ModBlocks.CAST.get());
        var castEntity = (com.senne.imttech.resources.CastBlockEntity) helper.getBlockEntity(cast);
        smelter.setMolten(90);
        helper.runAfterDelay(80, () -> {
            check(castEntity.molten() == 0 && smelter.molten() == 90, "Omhoog mag er zonder pomp niets stromen");
            power(helper, new BlockPos(5, 5, 9).west());
            helper.setBlock(new BlockPos(5, 5, 9), ModBlocks.PUMP.get());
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

    /** Een Pomp op water duwt het door pijpen in een zeefblok, ook als dat niet recht voor de pomp staat. */
    @GameTest(template = ARENA, timeoutTicks = 300, batch = "resources")
    public static void pump_pipes_water_into_a_sieve(GameTestHelper helper) {
        BlockPos pump = new BlockPos(6, 3, 6);
        helper.setBlock(pump.below(), Blocks.WATER);
        helper.setBlock(pump.east(), ModBlocks.PIPE.get());
        helper.setBlock(pump.east(2), ModBlocks.PIPE.get());
        helper.setBlock(pump.east(3), ModBlocks.SIEVE.get());
        helper.setBlock(pump, ModBlocks.PUMP.get().defaultBlockState().setValue(com.senne.imttech.resources.PumpBlock.FACING, Direction.WEST));
        power(helper, pump.north());
        check(helper.getBlockState(pump.east(2)).getValue(com.senne.imttech.resources.PipeBlock.SIDES.get(Direction.EAST)), "De pijp sluit niet aan op het zeefblok");
        var sieve = (SieveBlockEntity) helper.getBlockEntity(pump.east(3));
        helper.succeedWhen(() -> check(sieve.water() > 0, "Er had water in het zeefblok moeten komen"));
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
