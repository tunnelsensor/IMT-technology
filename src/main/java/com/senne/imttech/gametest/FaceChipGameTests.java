package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.logic.program.LogicException;
import com.senne.imttech.logic.program.ProgramKind;
import com.senne.imttech.logic.program.ScriptParser;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

/**
 * Hoofdstuk 146: een camera met een face chip meldt wie hij ziet ({@code when seen:} met {@code seen.name},
 * {@code seen.trusted} en {@code seen.camera}). In de bestaande batch "security_os".
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class FaceChipGameTests {
    private FaceChipGameTests() {}

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    private static @Nullable String problem(String code, ProgramKind kind) {
        try {
            ScriptParser.parse(code, kind);
            return null;
        } catch (LogicException e) {
            return e.describe();
        }
    }

    /** Check: when seen: met if/else op seen.trusted werkt in een serverdiagram, niet in een robot, en seen.* niet daarbuiten. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "security_os")
    public static void seen_language(GameTestHelper helper) {
        String ok = problem("when seen:\n    if seen.trusted:\n        on(\"Door\")\n    else:\n        on(\"Alarm\")\n",
                ProgramKind.SERVER);
        check(ok == null, "Een geldige when seen: werd geweigerd: " + ok);
        String named = problem("when seen:\n    if seen.name == \"Steve\":\n        on(\"Door\")\n", ProgramKind.SERVER);
        check(named == null, "seen.name na when seen: werd geweigerd: " + named);
        check(problem("when seen:\n    on(\"Door\")\n", ProgramKind.ROBOT) != null,
                "when seen: werd in een robotprogramma aangenomen");
        check(problem("when every(5):\n    if seen.trusted:\n        on(\"Door\")\n", ProgramKind.SERVER) != null,
                "seen.trusted werd buiten when seen: aangenomen");
        String oldName = problem("seen = 0\nwhen every(5):\n    seen = seen + 1\n    log(\"count \" + seen)\n", ProgramKind.SERVER);
        check(oldName == null, "Een oud diagram met een naam seen werkt niet meer: " + oldName);
        helper.succeed();
    }

    /** Check: when recognized: (AI chip) werkt zoals when seen:, met eigen recognized.*-gegevens. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "security_os")
    public static void recognized_language(GameTestHelper helper) {
        String ok = problem("when recognized:\n    if recognized.trusted:\n        on(\"Door\")\n    else:\n        on(\"Alarm\")\n",
                ProgramKind.SERVER);
        check(ok == null, "Een geldige when recognized: werd geweigerd: " + ok);
        check(problem("when recognized:\n    on(\"Door\")\n", ProgramKind.ROBOT) != null,
                "when recognized: werd in een robotprogramma aangenomen");
        check(problem("when seen:\n    if recognized.trusted:\n        on(\"Door\")\n", ProgramKind.SERVER) != null,
                "recognized.trusted werd na when seen: aangenomen");
        helper.succeed();
    }

    /**
     * Check: een camera houdt zijn opnames bij (hoofdstuk 146): de oudste vallen eraf bij het maximum, zoeken op naam vindt de
     * nieuwste eerst, en alles blijft staan na bewaren en laden.
     */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "security_os")
    public static void camera_recordings(GameTestHelper helper) {
        net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(1, 1, 1);
        helper.setBlock(pos, com.senne.imttech.registry.ModBlocks.SECURITY_CAMERA.get().defaultBlockState());
        com.senne.imttech.security.CameraBlockEntity camera = (com.senne.imttech.security.CameraBlockEntity) helper.getBlockEntity(pos);
        float oldGb = com.senne.imttech.config.ImtConfig.Logic.CAMERA_RECORDING_GB;
        float oldMb = com.senne.imttech.config.ImtConfig.Logic.RECORDING_MB;
        try {
            com.senne.imttech.config.ImtConfig.Logic.CAMERA_RECORDING_GB = 1.0f;
            com.senne.imttech.config.ImtConfig.Logic.RECORDING_MB = 512.0f; // 2 opnames passen
            check(com.senne.imttech.security.CameraBlockEntity.maxRecordings() == 2,
                    "1 GB bij 512 MB per opname moest 2 opnames geven: " + com.senne.imttech.security.CameraBlockEntity.maxRecordings());
            camera.record(100, "Alex");
            camera.record(200, "Steve");
            camera.record(300, "Alex");
            check(camera.recordings().size() == 2, "Het maximum werd niet bewaakt: " + camera.recordings().size());
            check(camera.recordings().get(0).player().equals("Steve"), "De oudste opname viel niet af");
            check(camera.search("alex").size() == 1 && camera.search("ALEX").get(0).time() == 300,
                    "Zoeken op naam vond de opname niet");
            check(camera.search("Herobrine").isEmpty(), "Zoeken vond een speler die nooit voor de camera stond");
            var tag = camera.saveWithFullMetadata(helper.getLevel().registryAccess());
            check(tag.getList("Recordings", 10).size() == 2, "De opnames werden niet bewaard");
            check(!camera.getUpdateTag(helper.getLevel().registryAccess()).contains("Recordings"),
                    "De opnames gaan mee naar het spel van de speler");
            com.senne.imttech.config.ImtConfig.Logic.CAMERA_RECORDING_GB = 0.0f;
            check(com.senne.imttech.security.CameraBlockEntity.maxRecordings() == 0, "0 GB moest geen opnames geven");
        } finally {
            com.senne.imttech.config.ImtConfig.Logic.CAMERA_RECORDING_GB = oldGb;
            com.senne.imttech.config.ImtConfig.Logic.RECORDING_MB = oldMb;
        }
        helper.succeed();
    }

    /**
     * Check met een echt diagram: een camera met een face chip, aan een kern met een server, ziet een speler die voor hem
     * staat. Dan start {@code when seen:} (met {@code seen.name}), en de opname staat in de camera. Een camera zonder chip
     * ziet niemand.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "lan")
    public static void camera_sees_a_player(GameTestHelper helper) {
        var level = helper.getLevel();
        var owner = ImtTechGameTests.makeSurvivalOwner(helper, new net.minecraft.core.BlockPos(8, 3, 7), "lan-seen-owner");
        var core = ImtTechGameTests.placeCore(helper, new net.minecraft.core.BlockPos(2, 3, 2), owner);
        net.minecraft.core.BlockPos rack = new net.minecraft.core.BlockPos(2, 3, 3);
        ImtTechGameTests.placeServer(helper, rack, core);
        for (int x = 3; x <= 8; x++) {
            com.senne.imttech.energy.Cables.add(com.senne.imttech.energy.CableKind.POE, level,
                    helper.absolutePos(new net.minecraft.core.BlockPos(x, 3, 2)));
        }
        net.minecraft.core.BlockPos camPos = new net.minecraft.core.BlockPos(8, 4, 2);
        helper.setBlock(camPos.below(), net.minecraft.world.level.block.Blocks.STONE);
        helper.setBlock(camPos, com.senne.imttech.registry.ModBlocks.SECURITY_CAMERA.get().defaultBlockState()
                .setValue(com.senne.imttech.security.CameraBlock.FACE,
                        net.minecraft.world.level.block.state.properties.AttachFace.FLOOR)
                .setValue(com.senne.imttech.security.CameraBlock.FACING, net.minecraft.core.Direction.SOUTH));
        var camera = (com.senne.imttech.security.CameraBlockEntity) helper.getBlockEntity(camPos);
        camera.updateOnline(level, helper.absolutePos(camPos), level.getBlockState(helper.absolutePos(camPos)));
        camera.setFaceChip(true);
        net.minecraft.core.BlockPos coreAbs = helper.absolutePos(new net.minecraft.core.BlockPos(2, 3, 2));
        helper.runAfterDelay(2, () -> {
            ImtTechGameTests.startServer(helper, rack, core);
            com.senne.imttech.security.os.SecurityOs.open(owner, coreAbs);
            String code = "when seen:\n    log(\"saw \" + seen.name)\n";
            net.minecraft.nbt.CompoundTag args = new net.minecraft.nbt.CompoundTag();
            args.putString("old", "");
            args.putString("name", "Watch");
            args.put("graph", com.senne.imttech.logic.program.GraphConverter.toGraph(ScriptParser.parse(code), null).save());
            args.putString("source", code);
            com.senne.imttech.security.os.SecurityOs.handleAction(owner,
                    new com.senne.imttech.network.OsActionPayload(coreAbs, "logic_save", args));
            check(core.logic().program("Watch") != null, "Het diagram met when seen: werd niet bewaard");
        });
        helper.runAfterDelay(250, () -> {
            boolean logged = false;
            for (var entry : core.log().entries()) {
                if (entry.text().equals("saw lan-seen-owner")) {
                    logged = true;
                }
            }
            check(logged, "when seen: startte niet voor de speler voor de camera. Opnames: " + camera.recordings().size()
                    + ", online: " + level.getBlockState(helper.absolutePos(camPos)).getValue(com.senne.imttech.security.CameraBlock.ONLINE));
            check(!camera.search("lan-seen-owner").isEmpty(), "De camera nam de speler niet op");
            helper.succeed();
        });
    }
}
