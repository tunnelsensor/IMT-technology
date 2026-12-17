package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.car.DrillHead;
import com.senne.imttech.car.RcCarData;
import com.senne.imttech.car.RcCarEntity;
import com.senne.imttech.car.RcCarItem;
import com.senne.imttech.car.RcKind;
import com.senne.imttech.registry.ModEntities;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.weapons.EnergyCellItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Hoofdstuk 141: de drie soorten RC Car en het oogsten van de farming auto. */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class RcCarKindGameTests {
    private RcCarKindGameTests() {}

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    private static RcCarEntity car(GameTestHelper helper, BlockPos pos, RcKind kind, String code) {
        RcCarEntity car = helper.spawn(ModEntities.RC_CAR.get(), pos);
        car.setKind(kind);
        car.setDrill(DrillHead.NETHERITE);
        car.setRobotArm(true);
        car.body().setFacing(Direction.NORTH);
        car.swapCell(EnergyCellItem.withCharge(EnergyCellItem.FULL));
        String problem = car.setSource(code);
        check(problem == null, "De code van de test klopt niet: " + problem);
        return car;
    }

    /** Elke soort heeft zijn eigen item, en de soort gaat mee in het item en terug in de auto. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void rc_car_kinds_have_their_own_items(GameTestHelper helper) {
        for (RcKind kind : RcKind.values()) {
            RcCarEntity car = car(helper, new BlockPos(3 + kind.ordinal() * 3, 2, 7), kind, "");
            ItemStack item = car.toItem();
            check(item.getItem() instanceof RcCarItem rc && rc.kind() == kind, "Het item van " + kind + " is van een andere soort");
            check(item.getItem() == ModItems.rcCar(kind), "Het item van " + kind + " is niet zijn eigen item");
            check(RcCarItem.data(item).kind() == kind, "De soort " + kind + " zit niet in het item");
            RcCarEntity again = ModEntities.RC_CAR.get().create(helper.getLevel());
            again.applyData(RcCarItem.data(item));
            check(again.kind() == kind, "Een neergezette auto is niet meer " + kind);
        }
        check(RcCarItem.data(new ItemStack(ModItems.RC_CAR.get())).kind() == RcKind.MINING, "De gewone RC Car is geen mining auto");
        check(RcCarItem.data(new ItemStack(ModItems.RC_CAR_FARMING.get())).kind() == RcKind.FARMING
                && RcCarItem.data(new ItemStack(ModItems.RC_CAR_FARMING.get())).robotArm(), "Een nieuwe farming auto heeft geen arm");
        check(RcCarData.DEFAULT.kind() == RcKind.MINING, "Een auto van voor hoofdstuk 141 is geen mining auto");
        helper.succeed();
    }

    /**
     * harvest(): een volgroeid gewas wordt geoogst en zaait zich opnieuw, ook een jong gewas gaat weg (18 december: "harvesting
     * moet altijd alles harvesten"), met if car.crop_ready: wacht hij op een jong gewas, een mining auto oogst niets, en van
     * suikerriet blijft het onderste blok staan.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void rc_car_harvests_only_grown_crops(GameTestHelper helper) {
        BlockPos a = new BlockPos(2, 2, 7);
        BlockPos b = new BlockPos(5, 2, 7);
        BlockPos c = new BlockPos(8, 2, 7);
        BlockPos d = new BlockPos(11, 2, 7);
        for (BlockPos pos : new BlockPos[] {a, b, c}) {
            helper.setBlock(pos.north().below(), Blocks.FARMLAND);
        }
        helper.setBlock(a.north(), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
        helper.setBlock(b.north(), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 3));
        helper.setBlock(c.north(), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
        BlockPos e = new BlockPos(5, 2, 11);
        helper.setBlock(e.north().below(), Blocks.FARMLAND);
        helper.setBlock(e.north(), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 3));
        helper.setBlock(d.north().below(), Blocks.DIRT); // zand zou vallen
        helper.setBlock(d.north().below().east(), Blocks.WATER); // suikerriet wil water naast zijn voet
        helper.setBlock(d.north(), Blocks.SUGAR_CANE);
        RcCarEntity grown = car(helper, a, RcKind.FARMING, "def go():\n    harvest()\n");
        RcCarEntity young = car(helper, b, RcKind.FARMING, "def go():\n    if car.crop_ready:\n        harvest()\n");
        RcCarEntity eager = car(helper, e, RcKind.FARMING, "def go():\n    harvest()\n");
        RcCarEntity mining = car(helper, c, RcKind.MINING, "def go():\n    harvest()\n");
        RcCarEntity cane = car(helper, d, RcKind.FARMING, "def go():\n    harvest()\n");
        for (RcCarEntity car : new RcCarEntity[] {grown, young, eager, mining, cane}) {
            check(car.brain().startFunction("go"), "De functie go begon niet");
        }
        helper.succeedWhen(() -> {
            check(!grown.brain().busy() && !young.brain().busy() && !eager.brain().busy() && !mining.brain().busy() && !cane.brain().busy(), "Nog bezig");
            helper.assertBlockPresent(Blocks.WHEAT, a.north());
            check(helper.getBlockState(a.north()).getValue(CropBlock.AGE) == 0, "Het volgroeide gewas zaaide zich niet opnieuw");
            check(grown.trunk().countItem(Items.WHEAT) >= 1, "De farming auto kreeg geen tarwe");
            check(young.trunk().countItem(Items.WHEAT) == 0 && helper.getBlockState(b.north()).getValue(CropBlock.AGE) == 3,
                    "Met if car.crop_ready is een jong gewas toch geoogst");
            check(helper.getBlockState(e.north()).getValue(CropBlock.AGE) == 0, "harvest() zonder voorwaarde oogstte een jong gewas niet");
            check(mining.trunk().countItem(Items.WHEAT) == 0 && helper.getBlockState(c.north()).getValue(CropBlock.AGE) == 7,
                    "Een mining auto oogstte");
            helper.assertBlockPresent(Blocks.SUGAR_CANE, d.north()); // het onderste blok blijft staan
        });
    }

    /** Eigen code op de auto zelf: bewaard zonder server, een kopie van een RC program wordt eigen code, fouten laten het oude staan. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void rc_car_keeps_its_own_code(GameTestHelper helper) {
        RcCarEntity car = car(helper, new BlockPos(5, 2, 5), RcKind.MINING, "");
        check(car.loadProgram("Digger", "def dig():\n    mine()\n", "some-server") == null, "Een kopie van een RC program laadde niet");
        check(car.programName().equals("Digger"), "De auto kent zijn programma niet");
        String problem = car.writeCode("def dig():\n    mine(\n");
        check(problem != null && car.source().contains("mine()"), "Code met een fout verving de oude: " + problem);
        check(car.programName().equals("Digger"), "Een mislukt bewaren haalde de programmanaam weg");
        check(car.writeCode("def own():\n    forward(2)\n") == null, "Goede eigen code werd niet bewaard");
        check(car.source().contains("forward(2)") && car.programName().isEmpty() && car.programServer().isEmpty(),
                "Eigen code is nog een kopie van een RC program");
        check(car.functions().contains("own"), "De functie own is niet bij de auto bekend");
        RcCarEntity again = ModEntities.RC_CAR.get().create(helper.getLevel());
        again.applyData(car.toData());
        check(again.source().contains("forward(2)"), "Eigen code ging niet mee in het item");
        var payload = new com.senne.imttech.network.RcCarCodePayload(1, "x", false, true, car.source(), false, "", "Saved", false);
        var buffer = io.netty.buffer.Unpooled.buffer();
        com.senne.imttech.network.RcCarCodePayload.STREAM_CODEC.encode(buffer, payload);
        check(com.senne.imttech.network.RcCarCodePayload.STREAM_CODEC.decode(buffer).equals(payload), "Het bericht kwam anders aan");
        helper.succeed();
    }
}
