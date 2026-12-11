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

    /** Een overname wist ook het gewone wachtwoord. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "security")
    public static void takeover_wipes_plain_password(GameTestHelper helper) {
        SecurityCoreBlockEntity core = core(helper);
        core.setPassword("abc12", helper.getLevel().random);
        core.resetAccessForNewOwner();
        check(core.plainPassword() == null && !core.hasPassword(), "Na de overname bleef het wachtwoord staan");
        helper.succeed();
    }

    /** Een oude kern (zonder gewoon wachtwoord) leert het bij de eerste goede login. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "security")
    public static void old_core_learns_plain_password(GameTestHelper helper) {
        SecurityCoreBlockEntity core = core(helper);
        core.setPassword("abc12", helper.getLevel().random);
        var registries = helper.getLevel().registryAccess();
        var tag = core.saveWithFullMetadata(registries);
        tag.remove("PlainPassword");
        core.loadCustomOnly(tag, registries);
        check(core.hasPassword() && core.plainPassword() == null, "Een oude kern kent zijn gewone wachtwoord al");
        check(!core.checkPassword("wrong1"), "Een fout wachtwoord werkte");
        check(core.checkPassword("abc12") && "abc12".equals(core.plainPassword()), "De kern leerde zijn wachtwoord niet");
        helper.succeed();
    }

    /** Elk fout woord uit de dump komt als een login_fail-regel in het logboek; de goede gok geeft geen regel. */
    @GameTest(template = "empty", timeoutTicks = 60, batch = "security")
    public static void wrong_dump_word_is_logged(GameTestHelper helper) {
        BlockPos pos = new BlockPos(12, 3, 12);
        var core = ImtTechGameTests.placeCore(helper, pos, null);
        core.ensureSystem(helper.getLevel());
        core.setPassword("abc12", helper.getLevel().random);
        var hacker = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(12, 3, 15));
        hacker.getAbilities().invulnerable = true;
        hacker.getAbilities().instabuild = false;
        check(com.senne.imttech.security.TowerHack.placeLaptop(hacker, helper.absolutePos(pos),
                new net.minecraft.world.item.ItemStack(com.senne.imttech.registry.ModItems.HACKING_LAPTOP.get())), "Laptop ging niet op de kern");
        var laptop = (com.senne.imttech.security.HackingLaptopBlockEntity) helper.getBlockEntity(pos.above());
        var abs = helper.absolutePos(pos.above());
        var fresh = laptop.fresh();
        long before = core.log().entries().stream().filter(e -> e.type() == com.senne.imttech.security.os.EventLog.Type.LOGIN_FAIL).count();
        ImtTechGameTests.typeOnLaptop(hacker, abs, java.util.List.of("connect " + fresh.openPort()));
        laptop.busyFor(0, 0); // geen wachttijd van het vorige commando
        String wrong = laptop.terminal().candidates().stream().filter(w -> !w.equalsIgnoreCase("abc12")).findFirst().orElse("zzzzz");
        ImtTechGameTests.typeOnLaptop(hacker, abs, java.util.List.of("login " + wrong.toLowerCase()));
        laptop.busyFor(0, 0);
        long afterWrong = core.log().entries().stream().filter(e -> e.type() == com.senne.imttech.security.os.EventLog.Type.LOGIN_FAIL).count();
        check(afterWrong == before + 1, "Een fout woord gaf " + (afterWrong - before) + " regels in het logboek; stage " + laptop.terminal().stage()
                + ", uitvoer " + laptop.terminal().output().stream().map(l -> l.text()).toList() + ", woord " + wrong);
        ImtTechGameTests.typeOnLaptop(hacker, abs, java.util.List.of("login abc12"));
        long afterRight = core.log().entries().stream().filter(e -> e.type() == com.senne.imttech.security.os.EventLog.Type.LOGIN_FAIL).count();
        check(afterRight == afterWrong, "De goede gok kwam in het logboek");
        helper.succeed();
    }
}
