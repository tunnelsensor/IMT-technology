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
}
