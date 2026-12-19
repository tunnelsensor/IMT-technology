package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.redstone.ImtRedstone;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.station.ChargerBlockEntity;
import com.senne.imttech.vault.VaultDoorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor de vault door (hoofdstuk 167): de panelen, open en dicht op zijn naam, geen stroom = dicht, en niemand
 * dood drukken.
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class VaultDoorGameTests {
    private VaultDoorGameTests() {}

    private static final String ARENA = "empty";

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    /** Een motor die naar het zuiden kijkt: de deur loopt dan naar het oosten. Met of zonder warmtegenerator eronder. */
    private static void door(GameTestHelper helper, BlockPos motor, int width, int height, boolean power) {
        BlockState state = ModBlocks.VAULT_DOOR.get().defaultBlockState().setValue(VaultDoorBlock.FACING, Direction.SOUTH);
        helper.setBlock(motor, state);
        if (power) {
            helper.setBlock(motor.below(), ModBlocks.HEAT_GENERATOR.get());
            ((ChargerBlockEntity) helper.getBlockEntity(motor.below())).fill(5_000);
        }
        VaultDoorBlock.resize(helper.getLevel(), helper.absolutePos(motor), helper.getLevel().getBlockState(helper.absolutePos(motor)),
                width, height);
    }

    private static boolean panel(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).is(ModBlocks.VAULT_DOOR_PANEL.get());
    }

    private static void switchDoor(GameTestHelper helper, BlockPos motor, boolean open) {
        check(ImtRedstone.switchAt(helper.getLevel(), helper.absolutePos(motor), -1,
                open ? ImtRedstone.Op.ON : ImtRedstone.Op.OFF, 0), "Er staat geen deur om te schakelen");
    }

    /** Een deur van 3x2 vult 6 plekken rechts van de motor, en niet de motor zelf of wat erboven staat. */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "vault_door")
    public static void vault_door_fills_its_size(GameTestHelper helper) {
        BlockPos motor = new BlockPos(1, 2, 2);
        door(helper, motor, 3, 2, false);
        for (int x = 1; x <= 3; x++) {
            for (int y = 0; y < 2; y++) {
                check(panel(helper, motor.east(x).above(y)), "Paneel ontbreekt op " + x + "," + y);
            }
        }
        check(!panel(helper, motor.east(4)) && !panel(helper, motor.above(2).east()) && !panel(helper, motor.above()),
                "Er staat een paneel buiten de deur");
        VaultDoorBlock.resize(helper.getLevel(), helper.absolutePos(motor), helper.getLevel().getBlockState(helper.absolutePos(motor)), 1, 1);
        check(panel(helper, motor.east()) && !panel(helper, motor.east(2)) && !panel(helper, motor.east().above()),
                "Kleiner maken laat oude panelen staan");
        helper.succeed();
    }

    /** Open op zijn naam haalt de panelen weg, dicht zet ze terug (na het schuiven); een deur zonder stroom gaat niet open. */
    @GameTest(template = ARENA, timeoutTicks = 120, batch = "vault_door")
    public static void vault_door_opens_and_closes_by_name(GameTestHelper helper) {
        BlockPos motor = new BlockPos(1, 2, 2);
        door(helper, motor, 2, 2, true);
        switchDoor(helper, motor, true);
        check(helper.getBlockState(motor).getValue(VaultDoorBlock.OPEN), "De deur staat niet open");
        check(!panel(helper, motor.east()) && !panel(helper, motor.east(2).above()), "Open deur heeft nog panelen");
        switchDoor(helper, motor, false);
        // Hoofdstuk 179: de bladen schuiven eerst (VAULT_DOOR_SLIDE_TICKS), pas dan staan de panelen er.
        check(!panel(helper, motor.east()), "De panelen stonden er al voordat de bladen klaar waren");
        helper.startSequence()
                .thenWaitUntil(() -> check(panel(helper, motor.east()) && panel(helper, motor.east(2).above()), "Dichte deur mist panelen"))
                .thenSucceed();
    }

    @GameTest(template = ARENA, timeoutTicks = 60, batch = "vault_door")
    public static void vault_door_needs_power_to_open(GameTestHelper helper) {
        BlockPos motor = new BlockPos(1, 2, 2);
        door(helper, motor, 1, 2, false);
        ImtRedstone.switchAt(helper.getLevel(), helper.absolutePos(motor), -1, ImtRedstone.Op.ON, 0);
        check(!helper.getBlockState(motor).getValue(VaultDoorBlock.OPEN) && panel(helper, motor.east()),
                "Een deur zonder stroom ging open");
        helper.succeed();
    }

    /** Valt de stroom weg terwijl hij open staat, dan sluit hij zichzelf (jouw wens: een beveiligingsdeur). */
    @GameTest(template = ARENA, timeoutTicks = 120, batch = "vault_door")
    public static void vault_door_closes_without_power(GameTestHelper helper) {
        BlockPos motor = new BlockPos(1, 2, 2);
        door(helper, motor, 1, 1, true);
        switchDoor(helper, motor, true);
        helper.setBlock(motor.below(), Blocks.STONE);
        helper.startSequence()
                .thenWaitUntil(() -> check(!helper.getBlockState(motor).getValue(VaultDoorBlock.OPEN)
                        && panel(helper, motor.east()), "De deur bleef open zonder stroom"))
                .thenSucceed();
    }

    /** Staat er iemand in de deur, dan sluit hij niet over diegene heen; is die weg, dan sluit hij alsnog. */
    @GameTest(template = ARENA, timeoutTicks = 120, batch = "vault_door")
    public static void vault_door_waits_for_whoever_stands_in_it(GameTestHelper helper) {
        BlockPos motor = new BlockPos(1, 2, 2);
        door(helper, motor, 1, 1, true);
        switchDoor(helper, motor, true);
        var stand = helper.spawn(EntityType.ARMOR_STAND, motor.east());
        switchDoor(helper, motor, false);
        check(!panel(helper, motor.east()), "De deur sloot over iemand heen");
        stand.discard();
        helper.startSequence()
                .thenWaitUntil(() -> check(panel(helper, motor.east()), "De deur sloot niet toen de weg vrij was"))
                .thenSucceed();
    }

    /** Wordt de motor weggehaald, dan gaan de panelen mee. */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "vault_door")
    public static void vault_door_takes_its_panels_with_it(GameTestHelper helper) {
        BlockPos motor = new BlockPos(1, 2, 2);
        door(helper, motor, 2, 1, false);
        helper.setBlock(motor, Blocks.AIR);
        check(!panel(helper, motor.east()) && !panel(helper, motor.east(2)), "Panelen bleven staan zonder motor");
        helper.succeed();
    }
}
