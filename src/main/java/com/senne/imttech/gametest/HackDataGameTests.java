package com.senne.imttech.gametest;

import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.security.HackData;
import com.senne.imttech.security.HackTerminal;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;

/** Hoofdstuk 169: de hack gebruikt de echte gegevens van de kern. */
@GameTestHolder("imttech")
@net.neoforged.neoforge.gametest.PrefixGameTestTemplate(false)
public final class HackDataGameTests {
    private HackDataGameTests() {}

    private static SecurityCoreBlockEntity core(GameTestHelper helper) {
        BlockPos pos = new BlockPos(8, 210, 8);
        helper.setBlock(pos, ModBlocks.SECURITY_CORE.get());
        return (SecurityCoreBlockEntity) helper.getBlockEntity(pos);
    }

    private static void check(boolean ok, String msg) {
        if (!ok) {
            throw new GameTestAssertException(msg);
        }
    }

    /** De open poort en de bewaker van de hack zijn die van de kern zelf. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "security")
    public static void hack_uses_real_port_and_daemon(GameTestHelper helper) {
        SecurityCoreBlockEntity core = core(helper);
        core.setPassword("abc12", helper.getLevel().random);
        var data = HackData.of(helper.getLevel(), core);
        var terminal = new HackTerminal(7L, "Hacker", data);
        check(terminal.openPort() == core.sshPort(), "De open poort is niet de SSH-poort van de kern");
        check(core.plainPassword() != null && core.plainPassword().equals("abc12"), "Het gewone wachtwoord is niet bewaard");
        helper.succeed();
    }

    /** Een kern zonder wachtwoord is nog steeds te hacken, en een oude kern (zonder gewoon wachtwoord) ook. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "security")
    public static void hack_works_without_plain_password(GameTestHelper helper) {
        SecurityCoreBlockEntity core = core(helper);
        var terminal = new HackTerminal(7L, "Hacker", HackData.of(helper.getLevel(), core));
        terminal.run("connect " + terminal.openPort(), 0); // pas daarna staat het wachtwoord vast
        check(terminal.password() != null && !terminal.password().isEmpty(), "Geen wachtwoord om te kraken");
        check(core.plainPassword() == null, "Een kern zonder wachtwoord heeft een gewoon wachtwoord");
        helper.succeed();
    }

    /** Na een nieuw wachtwoord is het oude gewone wachtwoord weg. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "security")
    public static void plain_password_follows_changes(GameTestHelper helper) {
        SecurityCoreBlockEntity core = core(helper);
        core.setPassword("first1", helper.getLevel().random);
        core.setPassword("second2", helper.getLevel().random);
        check("second2".equals(core.plainPassword()), "Het nieuwe wachtwoord staat er niet");
        check(core.checkPassword("second2"), "Het nieuwe wachtwoord werkt niet");
        check(!core.checkPassword("first1"), "Het oude wachtwoord werkt nog");
        helper.succeed();
    }
}
