package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.mine.MineRegistry;
import com.senne.imttech.mine.ProximityMineBlockEntity;
import com.senne.imttech.mine.ProximityMineBlockEntity.Who;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Tests voor de Proximity Mine (hoofdstuk 144): voor wie hij afgaat, en dat hij echt ontploft. */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class ProximityMineGameTests {
    private ProximityMineGameTests() {}

    private static final String ARENA = "empty";

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    private static ProximityMineBlockEntity place(GameTestHelper helper, ServerPlayer owner, BlockPos at) {
        helper.setBlock(at.below(), net.minecraft.world.level.block.Blocks.STONE);
        helper.setBlock(at, MineRegistry.PROXIMITY_MINE.get());
        var mine = (ProximityMineBlockEntity) helper.getBlockEntity(at);
        mine.setOwner(owner);
        return mine;
    }

    /** Elke stand van "voor wie": de eigenaar en een vreemde krijgen het juiste antwoord. */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "proximity_mine")
    public static void mine_goes_off_for_the_right_people(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer stranger = helper.makeMockServerPlayerInLevel();
        ProximityMineBlockEntity mine = place(helper, owner, new BlockPos(4, 2, 4));
        mine.setWho(Who.NOT_OWNER);
        check(!mine.triggersFor(level, owner) && mine.triggersFor(level, stranger), "NOT_OWNER: alleen de vreemde");
        mine.setWho(Who.EVERYONE);
        check(mine.triggersFor(level, owner) && mine.triggersFor(level, stranger), "EVERYONE: allebei");
        mine.setWho(Who.OWNER_ONLY);
        check(mine.triggersFor(level, owner) && !mine.triggersFor(level, stranger), "OWNER_ONLY: alleen de eigenaar");
        mine.setWho(Who.STRANGERS);
        check(!mine.triggersFor(level, owner) && mine.triggersFor(level, stranger), "STRANGERS: alleen de vreemde");
        helper.succeed();
    }

    /** Een vreemde naast een scherpe mine: hij verdwijnt met een klap. De eigenaar ernaast: hij blijft liggen. */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "proximity_mine")
    public static void mine_explodes_next_to_a_stranger_only(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer stranger = helper.makeMockServerPlayerInLevel();
        BlockPos at = new BlockPos(4, 2, 4);
        ProximityMineBlockEntity mine = place(helper, owner, at);
        BlockPos abs = helper.absolutePos(at);
        owner.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
        mine.armNow();
        ProximityMineBlockEntity.serverTick(level, abs, level.getBlockState(abs), mine);
        helper.assertBlockPresent(MineRegistry.PROXIMITY_MINE.get(), at);
        owner.setPos(abs.getX() + 20.5, abs.getY(), abs.getZ() + 0.5);
        stranger.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
        mine.armNow();
        ProximityMineBlockEntity.serverTick(level, abs, level.getBlockState(abs), mine);
        helper.assertBlockNotPresent(MineRegistry.PROXIMITY_MINE.get(), at);
        helper.succeed();
    }
}
