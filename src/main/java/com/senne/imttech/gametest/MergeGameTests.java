package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.logic.KeycardData;
import com.senne.imttech.security.CoreMerges;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.net.CoreNetworkData;
import com.senne.imttech.security.zone.ZoneBox;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor hoofdstuk 149: twee security cores samenvoegen ({@link CoreMerges}).
 *
 * In de bestaande batch "computers" (geen nieuwe batchnaam: een nieuwe naam gooit de volgorde van alle tests om).
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class MergeGameTests {
    private MergeGameTests() {}

    private static final String ARENA = "empty";

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    /** Een kern met wachtwoord en een zone van x1 tot x2 (absoluut), rond de plek van de kern. */
    private static SecurityCoreBlockEntity core(GameTestHelper helper, BlockPos pos, ServerPlayer owner, int x1, int x2) {
        SecurityCoreBlockEntity core = ForwardGameTests.poweredCore(helper, pos, owner);
        core.setPassword("abcd12", helper.getLevel().random);
        BlockPos at = helper.absolutePos(pos);
        core.setZoneBoxes(List.of(ZoneBox.of(new BlockPos(helper.absolutePos(new BlockPos(x1, 1, 1)).getX(), at.getY() - 2, at.getZ() - 3),
                new BlockPos(helper.absolutePos(new BlockPos(x2, 1, 1)).getX(), at.getY() + 3, at.getZ() + 3))));
        return core;
    }

    @GameTest(template = ARENA, timeoutTicks = 20, batch = "computers")
    public static void merging_two_touching_cores_makes_them_one(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(2, 3, 2), "merge-owner");
        SecurityCoreBlockEntity host = core(helper, new BlockPos(5, 3, 5), owner, 3, 9);
        SecurityCoreBlockEntity partner = core(helper, new BlockPos(12, 3, 5), owner, 10, 16);
        check(host.zoneBoxes().size() == 1 && partner.zoneBoxes().size() == 1, "De zones kwamen er niet");
        UUID friend = UUID.randomUUID();
        partner.addTrusted(friend, "friend-of-partner");
        partner.fs().write("/notes.txt", "from the partner");
        String partnerIp = partner.ip();
        var card = partner.logic().issue("Lab", 1, "test", "");
        KeycardData partnerCard = KeycardData.forCore(partner, card.number(), 1, "Lab");

        CoreMerges.Result result = CoreMerges.merge(owner, host, partnerIp, "abcd12");
        check(!result.error(), "Samenvoegen mislukte: " + result.text());
        GlobalPos partnerAt = GlobalPos.of(level.dimension(), partner.getBlockPos());
        check(CoreNetworkData.get(level).find(partnerIp) == null, "Het IP van de partner is niet vrij");
        check(CoreNetworkData.get(level).ipOf(partnerAt) == null, "De partner heeft nog een IP");
        check(CoreMerges.hostOf(level, partner.getBlockPos()) != null
                && CoreMerges.hostOf(level, partner.getBlockPos()).equals(host.getBlockPos()), "De partner wijst niet naar de host");
        check(CoreMerges.partnersOf(level, host.getBlockPos()).contains(partner.getBlockPos()), "De host kent zijn partner niet");
        check(host.zoneBoxes().size() == 2 && partner.zoneBoxes().isEmpty(), "De zone is niet samengevoegd: "
                + host.zoneBoxes().size() + " / " + partner.zoneBoxes().size());
        check(host.isTrusted(friend), "De vertrouwde speler van de partner mag niet bij de host");
        check(host.fs().get("/merged-" + partner.hostname().replaceAll("[^A-Za-z0-9_-]", "-") .substring(0,
                Math.min(20, partner.hostname().length())) + "/notes.txt") != null, "Het bestand van de partner staat niet bij de host");
        // Een keycard van de partner werkt nog bij de partner (zijn vaste nummer verandert niet).
        check(partner.logic().isValid(partner, partnerCard), "Een keycard van de partner werkt niet meer");
        // En een keycard van de partner werkt nu ook bij de host.
        check(host.logic().isValid(host, partnerCard), "Een keycard van de partner werkt niet bij de host");
        // Opnieuw laden geeft de partner zijn IP niet terug.
        partner.ensureSystem(level);
        check(CoreNetworkData.get(level).ipOf(partnerAt) == null, "De partner kreeg zijn IP terug na ensureSystem");
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 20, batch = "computers")
    public static void unmerging_gives_each_core_its_ip_and_zone_back(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(2, 3, 2), "unmerge-owner");
        SecurityCoreBlockEntity host = core(helper, new BlockPos(5, 3, 5), owner, 3, 9);
        SecurityCoreBlockEntity partner = core(helper, new BlockPos(12, 3, 5), owner, 10, 16);
        String partnerIp = partner.ip();
        check(!CoreMerges.merge(owner, host, partnerIp, "abcd12").error(), "Samenvoegen mislukte");
        check(CoreMerges.unmerge(partner).error(), "Een kern zonder partners kon toch ontkoppelen");
        CoreMerges.Result result = CoreMerges.unmerge(host);
        check(!result.error(), "Ontkoppelen mislukte: " + result.text());
        GlobalPos partnerAt = GlobalPos.of(level.dimension(), partner.getBlockPos());
        check(CoreMerges.hostOf(level, partner.getBlockPos()) == null
                && CoreMerges.partnersOf(level, host.getBlockPos()).isEmpty(), "Ze zijn nog steeds samengevoegd");
        check(partnerIp.equals(CoreNetworkData.get(level).ipOf(partnerAt)), "De partner kreeg zijn oude IP niet terug");
        check(host.zoneBoxes().size() == 1 && partner.zoneBoxes().size() == 1, "De zone is niet teruggesplitst: "
                + host.zoneBoxes().size() + " / " + partner.zoneBoxes().size());
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 20, batch = "computers")
    public static void merging_is_refused_when_it_should_be(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(2, 3, 2), "merge-refuse");
        ServerPlayer stranger = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(2, 3, 14), "merge-stranger");
        SecurityCoreBlockEntity host = core(helper, new BlockPos(5, 3, 5), owner, 3, 9);
        SecurityCoreBlockEntity far = core(helper, new BlockPos(14, 3, 5), owner, 13, 17);
        SecurityCoreBlockEntity foreign = core(helper, new BlockPos(5, 3, 12), stranger, 3, 9);

        check(CoreMerges.merge(owner, host, far.ip(), "abcd12").error(), "Zones die elkaar niet raken werden toch samengevoegd");
        check(CoreMerges.merge(owner, host, far.ip(), "zzzz99").error(), "Een fout wachtwoord werd geaccepteerd");
        check(CoreMerges.merge(owner, host, host.ip(), "abcd12").error(), "Een kern werd met zichzelf samengevoegd");
        check(CoreMerges.merge(owner, host, foreign.ip(), "abcd12").error(), "Een kern van een andere eigenaar werd samengevoegd");
        check(CoreMerges.partnersOf(level, host.getBlockPos()).isEmpty() && CoreMerges.hostOf(level, far.getBlockPos()) == null,
                "Er is toch iets samengevoegd");
        check(CoreNetworkData.get(level).find(far.ip()) != null, "Het IP van een geweigerde kern is weg");
        helper.succeed();
    }

    /**
     * De zone van samengevoegde kernen blijft staan zolang een kern van de groep er is en stroom heeft: valt de host weg,
     * dan gaat de zone naar de partner; hij verdwijnt pas als de laatste kern weg is.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "computers")
    public static void merged_zone_lives_until_the_last_core_is_gone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var zones = com.senne.imttech.security.zone.ZoneData.get(level);
        BlockPos hostPos = helper.absolutePos(new BlockPos(5, 3, 5));
        BlockPos partnerPos = helper.absolutePos(new BlockPos(12, 3, 5));
        GlobalPos host = GlobalPos.of(level.dimension(), hostPos);
        GlobalPos partner = GlobalPos.of(level.dimension(), partnerPos);
        UUID owner = UUID.randomUUID();
        zones.report(host, owner, "o", List.of());
        zones.report(partner, owner, "o", List.of());
        zones.setBoxes(host, List.of(ZoneBox.of(hostPos.offset(-2, -2, -2), hostPos.offset(9, 3, 3))));
        zones.merge(host, partner);
        check(zones.zone(host).active(), "De samengevoegde zone zou aan moeten staan");
        zones.setPowered(host, false);
        check(zones.zone(host).active(), "Een partner met stroom houdt de zone aan");
        zones.setPowered(partner, false);
        check(!zones.zone(host).active(), "Zonder stroom in de hele groep is de zone uit");
        zones.setPowered(partner, true);
        check(zones.zone(host).active(), "Stroom bij de partner zet de zone weer aan");
        zones.forget(host);
        var heir = zones.zone(partner);
        check(heir != null && heir.hasBoxes() && heir.host() == null && heir.active() && owner.equals(heir.owner()),
                "De zone hoort naar de partner te gaan als de host weg is");
        zones.forget(partner);
        check(zones.zone(partner) == null && zones.zone(host) == null, "Met de laatste kern is de zone weg");
        helper.succeed();
    }
}
