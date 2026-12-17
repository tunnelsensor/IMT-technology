package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.redstone.ImtRedstone;
import com.senne.imttech.redstone.RelayPistonBlock;
import com.senne.imttech.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor de relay piston (hoofdstuk 166): hij gaat uit en in als I.M.T hem schakelt, duwt en trekt zoals een gewone
 * zuiger, doet niets met redstone, en zijn kop blijft staan.
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class RelayPistonGameTests {
    private RelayPistonGameTests() {}

    private static final String ARENA = "empty";

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    private static BlockState piston(Block block) {
        return block.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST);
    }

    @GameTest(template = ARENA, timeoutTicks = 80, batch = "relay_piston")
    public static void relay_piston_pushes_and_retracts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pistonPos = new BlockPos(3, 2, 3);
        BlockPos stone = pistonPos.east();
        helper.setBlock(pistonPos, piston(ModBlocks.RELAY_PISTON.get()));
        helper.setBlock(stone, Blocks.STONE);
        BlockPos abs = helper.absolutePos(pistonPos);

        check(ImtRedstone.switchAt(level, abs, -1, ImtRedstone.Op.ON, 10), "Aanzetten moet lukken");
        helper.runAfterDelay(8, () -> {
            check(helper.getBlockState(pistonPos).getValue(PistonBaseBlock.EXTENDED), "De zuiger staat uit");
            helper.assertBlock(pistonPos.east(), b -> b == Blocks.PISTON_HEAD, () -> "De kop staat voor de zuiger");
            helper.assertBlock(pistonPos.east(2), b -> b == Blocks.STONE, () -> "De steen is een blok opgeschoven");
            check(ImtRedstone.isOnAt(level, abs, -1), "Hij meldt dat hij aan staat");
            ImtRedstone.switchAt(level, abs, -1, ImtRedstone.Op.OFF, 10);
        });
        helper.runAfterDelay(20, () -> {
            check(!helper.getBlockState(pistonPos).getValue(PistonBaseBlock.EXTENDED), "De zuiger staat weer in");
            helper.assertBlock(pistonPos.east(), b -> b == Blocks.AIR, () -> "De kop is weg");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 80, batch = "relay_piston")
    public static void relay_sticky_piston_pulls_back(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pistonPos = new BlockPos(3, 2, 6);
        helper.setBlock(pistonPos, piston(ModBlocks.RELAY_STICKY_PISTON.get()));
        helper.setBlock(pistonPos.east(), Blocks.STONE);
        BlockPos abs = helper.absolutePos(pistonPos);
        ImtRedstone.switchAt(level, abs, -1, ImtRedstone.Op.ON, 10);
        helper.runAfterDelay(8, () -> {
            helper.assertBlock(pistonPos.east(2), b -> b == Blocks.STONE, () -> "De steen is opgeschoven");
            ImtRedstone.switchAt(level, abs, -1, ImtRedstone.Op.OFF, 10);
        });
        helper.runAfterDelay(25, () -> {
            helper.assertBlock(pistonPos.east(), b -> b == Blocks.STONE, () -> "De plakkerige trok de steen terug");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 80, batch = "relay_piston")
    public static void relay_piston_pulse_goes_back_by_itself(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pistonPos = new BlockPos(3, 2, 9);
        helper.setBlock(pistonPos, piston(ModBlocks.RELAY_PISTON.get()));
        BlockPos abs = helper.absolutePos(pistonPos);
        ImtRedstone.switchAt(level, abs, -1, ImtRedstone.Op.PULSE, 10);
        helper.runAfterDelay(6, () ->
                check(helper.getBlockState(pistonPos).getValue(PistonBaseBlock.EXTENDED), "Tijdens de puls staat hij uit"));
        helper.runAfterDelay(40, () -> {
            check(!helper.getBlockState(pistonPos).getValue(PistonBaseBlock.EXTENDED), "Na de puls staat hij weer in");
            check(!helper.getBlockState(pistonPos).getValue(RelayPistonBlock.ON), "En staat hij uit");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 40, batch = "relay_piston")
    public static void relay_piston_ignores_redstone(GameTestHelper helper) {
        BlockPos pistonPos = new BlockPos(3, 2, 12);
        helper.setBlock(pistonPos, piston(ModBlocks.RELAY_PISTON.get()));
        helper.setBlock(pistonPos.above(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(10, () -> {
            check(!helper.getBlockState(pistonPos).getValue(PistonBaseBlock.EXTENDED), "Redstone doet niets met hem");
            helper.succeed();
        });
    }
}
