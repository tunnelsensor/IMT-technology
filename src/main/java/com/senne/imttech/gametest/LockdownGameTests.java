package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.lan.NetworkSwitchBlock;
import com.senne.imttech.lan.NetworkSwitchBlockEntity;
import com.senne.imttech.logic.LogicRunner;
import com.senne.imttech.logic.program.GraphConverter;
import com.senne.imttech.logic.program.Library;
import com.senne.imttech.logic.program.LogicException;
import com.senne.imttech.logic.program.ProgramKind;
import com.senne.imttech.logic.program.ScriptParser;
import com.senne.imttech.network.OsActionPayload;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.os.SecurityOs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Hoofdstuk 148, jouw lockdown: {@code when network_intrusion:} start als een laptop aan een kabel van het netwerk hangt, en
 * {@code port("Switch 1", 3, false)} zet een poort van een switch uit.
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class LockdownGameTests {
    private LockdownGameTests() {}

    private static final String ARENA = "empty";

    private static final String LOCKDOWN = """
            when network_intrusion:
                if intrusion.result == "refused":
                    port("Switch 1", 3, false)
            """;

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    /** Een inbraakpoging op de kabel sluit via het diagram poort 3 van de switch; een andere uitkomst doet niets; een slechte poort kan niet. */
    @GameTest(template = ARENA, timeoutTicks = 200, batch = "security_os")
    public static void intrusion_trigger_shuts_a_switch_port(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(4, 3, 4), "lockdown-owner");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, new BlockPos(2, 3, 2), owner);
        BlockPos rack = new BlockPos(4, 3, 2);
        ImtTechGameTests.placeServer(helper, rack, core);
        BlockPos switchPos = new BlockPos(8, 3, 2);
        helper.setBlock(switchPos, ModBlocks.NETWORK_SWITCH.get());
        NetworkSwitchBlockEntity entity = (NetworkSwitchBlockEntity) helper.getBlockEntity(switchPos);
        entity.setName("Switch 1");
        BlockPos abs = core.getBlockPos();
        BlockPos switchAbs = helper.absolutePos(switchPos);
        Direction front = level.getBlockState(switchAbs).getValue(NetworkSwitchBlock.FACING);
        Direction port3 = front.getClockWise(); // poort 3 = rechts, zoals in Devices
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    ImtTechGameTests.startServer(helper, rack, core);
                    SecurityOs.open(owner, abs);
                    check(NetworkSwitchBlock.isOn(level.getBlockState(switchAbs), port3), "Poort 3 staat niet aan om mee te beginnen");
                    String code = LOCKDOWN;
                    try {
                        ScriptParser.parse(code, ProgramKind.SERVER);
                    } catch (LogicException e) {
                        throw new GameTestAssertException("Check keurt het lockdown-diagram af: " + e.describe());
                    }
                    CompoundTag args = new CompoundTag();
                    args.putString("old", "");
                    args.putString("name", "Lockdown");
                    args.put("graph", GraphConverter.toGraph(ScriptParser.parseUnchecked(code, ProgramKind.SERVER, Library.EMPTY), null).save());
                    args.putString("source", code);
                    args.putString("kind", ProgramKind.SERVER.name());
                    SecurityOs.handleAction(owner, new OsActionPayload(abs, "logic_save", args));
                    check(core.logic().program("Lockdown") != null, "Het diagram Lockdown werd niet bewaard");
                    // Eerst een uitkomst waar het diagram niets mee doet.
                    LogicRunner.networkIntrusion(level, core, "02:AA:BB:CC:DD:EE", "joined", abs);
                })
                .thenExecuteAfter(30, () -> {
                    check(NetworkSwitchBlock.isOn(level.getBlockState(switchAbs), port3), "Bij 'joined' ging de poort uit");
                    LogicRunner.networkIntrusion(level, core, "02:AA:BB:CC:DD:EE", "refused", abs);
                })
                .thenWaitUntil(() -> check(!NetworkSwitchBlock.isOn(level.getBlockState(switchAbs), port3),
                        "Na een geweigerde inbraak ging poort 3 niet uit"))
                .thenExecute(() -> {
                    check(com.senne.imttech.security.SecurityDevices.switchPortByName(level, core, "Switch 1", 7, true) != null,
                            "Een poort 7 werd aangenomen");
                    check(com.senne.imttech.security.SecurityDevices.switchPortByName(level, core, "Nope", 3, true) != null,
                            "Een switch die niet bestaat werd aangenomen");
                    check(com.senne.imttech.security.SecurityDevices.switchPortByName(level, core, "switch 1", 3, true) == null,
                            "Poort 3 weer aanzetten lukte niet (de naam mag in kleine letters)");
                    check(NetworkSwitchBlock.isOn(level.getBlockState(switchAbs), port3), "Poort 3 stond na aanzetten nog uit");
                })
                .thenSucceed();
    }
}
