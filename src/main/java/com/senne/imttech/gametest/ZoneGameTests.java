package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.energy.CableSpoolItem;
import com.senne.imttech.energy.PowerCables;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.SecurityCores;
import com.senne.imttech.security.os.EventLog;
import com.senne.imttech.security.zone.ZoneBox;
import com.senne.imttech.security.zone.ZoneChunks;
import com.senne.imttech.security.zone.ZoneApp;
import com.senne.imttech.security.zone.ZoneData;
import com.senne.imttech.security.zone.ZoneMarkerItem;
import com.senne.imttech.security.zone.ZoneNames;
import com.senne.imttech.security.zone.ZoneSelection;
import com.senne.imttech.security.zone.ZoneShape;
import com.senne.imttech.security.zone.ZoneSync;
import com.senne.imttech.security.zone.Zones;
import com.senne.imttech.station.ChargerBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor zones (hoofdstuk 10 van het plan, 8 oktober): in een zone mag alleen wie
 * toestemming heeft plaatsen en breken. (De lading die erdoor komt, eerst C4 en nu de Remote Frag: zie
 * RemoteFragGameTests.)
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class ZoneGameTests {
    private ZoneGameTests() {}

    private static final String ARENA = "empty";
    /** De kern staat in elke test hier, met zijn generator eronder (zie ImtTechGameTests.placeCore). */
    private static final BlockPos CORE = new BlockPos(2, 3, 2);

    /** Een kern van {@code owner} met één kubus van (5, 2, 5) tot (12, 8, 12). */
    static SecurityCoreBlockEntity zoneCore(GameTestHelper helper, ServerPlayer owner) {
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, CORE, owner);
        core.setZoneBoxes(List.of(box(helper, new BlockPos(5, 2, 5), new BlockPos(12, 8, 12))));
        return core;
    }

    /**
     * Klaar: de zone weg (zodat hij niet blijft liggen waar een latere test komt), en geslaagd.
     */
    static void finish(GameTestHelper helper, SecurityCoreBlockEntity core) {
        core.setZoneBoxes(List.of());
        helper.succeed();
    }

    /** Een kubus tussen twee plekken van de test. */
    static ZoneBox box(GameTestHelper helper, BlockPos a, BlockPos b) {
        return ZoneBox.of(helper.absolutePos(a), helper.absolutePos(b));
    }

    /**
     * Laat de speler {@code item} op een kant van het blok {@code against} zetten, zoals een
     * rechtsklik dat doet (via NeoForge, dus met het plaats-event). Geeft terug of het lukte.
     */
    static boolean place(GameTestHelper helper, ServerPlayer player, Item item, BlockPos against, Direction face) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        BlockPos abs = helper.absolutePos(against);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs).relative(face, 0.5), face, abs, false);
        InteractionResult result = player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        return result.consumesAction();
    }

    /** Laat de speler een blok breken (alsof hij het helemaal kapot gehakt heeft). Geeft terug of het lukte. */
    static boolean breakBlock(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        return player.gameMode.destroyBlock(helper.absolutePos(pos));
    }

    /** Zet de speler boven {@code pos} en laat hem recht naar beneden kijken. */
    static void lookDownAt(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        Vec3 above = helper.absoluteVec(Vec3.atBottomCenterOf(pos.above(2)));
        player.moveTo(above.x, above.y, above.z, 0.0f, 90.0f);
    }

    /**
     * Hoofdstuk 45: de Autoscan. Een dichte kamer van stenen bakstenen om de kern (0,2,0 tot 8,8,8): de scan vanaf de
     * kern vindt de kamer (244 blokken lucht) plus de muur eromheen, als een paar kubussen die de hele schil dekken; de
     * app zet ze in de zone. Een los kwartsbouwsel in de lucht: de scan vanaf zo'n blok is "open" en legt er een doos
     * omheen met de marge uit de config (zoneScanMargin, sinds hoofdstuk 117 standaard 10), en de Zone Marker voegt die
     * toe. Een natuurlijk blok (steen) telt niet als gebouw.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones")
    public static void autoscan_finds_rooms_and_buildings(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(4, 3, 4), "scan-owner");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, CORE, owner);
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 2, 0), new BlockPos(8, 8, 8))) {
            boolean shell = pos.getX() == 0 || pos.getX() == 8 || pos.getY() == 2 || pos.getY() == 8 || pos.getZ() == 0 || pos.getZ() == 8;
            if (shell && !pos.equals(CORE.below())) {
                helper.setBlock(pos.immutable(), Blocks.STONE_BRICKS);
            }
        }
        ZoneBox limit = ZoneBox.of(core.zoneLow(), core.zoneHigh());
        com.senne.imttech.security.zone.ZoneScan.Result room = com.senne.imttech.security.zone.ZoneScan.scan(level,
                helper.absolutePos(new BlockPos(2, 4, 2)), limit, 48);
        if (!room.ok() || !room.enclosed() || room.cells() != 244) {
            throw new GameTestAssertException("De scan van de kamer klopt niet: " + room);
        }
        for (BlockPos corner : new BlockPos[] {new BlockPos(0, 2, 0), new BlockPos(8, 8, 8), new BlockPos(4, 8, 4), new BlockPos(8, 5, 0)}) {
            if (!com.senne.imttech.security.zone.ZoneShape.inAny(room.boxes(), helper.absolutePos(corner))) {
                throw new GameTestAssertException("De muur op " + corner + " zit niet in de scan: " + room.boxes());
            }
        }
        // Hoofdstuk 117: de rand komt uit de config (zoneScanMargin, standaard 10; tot dan vast 3).
        int margin = Math.round(ImtConfig.Security.ZONE_SCAN_MARGIN);
        BlockPos tooFar = new BlockPos(8 + margin + 2, 5, 8 + margin + 2);
        if (com.senne.imttech.security.zone.ZoneShape.inAny(room.boxes(), helper.absolutePos(tooFar))) {
            throw new GameTestAssertException("De scan van de kamer ging te ver (" + tooFar + " hoort er niet bij)");
        }
        // Via de app: de kubussen in de zone.
        com.senne.imttech.security.os.SecurityOs.open(owner, helper.absolutePos(CORE));
        com.senne.imttech.security.os.SecurityOs.handleAction(owner, new com.senne.imttech.network.OsActionPayload(
                helper.absolutePos(CORE), "zone_scan", new net.minecraft.nbt.CompoundTag()));
        if (core.zoneBoxes().isEmpty() || !core.zone().contains(helper.absolutePos(new BlockPos(0, 2, 0)))) {
            throw new GameTestAssertException("Autoscan in de app zette de kamer niet in de zone: " + core.zoneBoxes());
        }
        int afterRoom = core.zoneBoxes().size();
        // Een los bouwsel van kwarts in de lucht (de vloer van de arena is gepolijst andesiet: dat zou meetellen als gebouw).
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(14, 3, 14), new BlockPos(16, 4, 16))) {
            helper.setBlock(pos.immutable(), Blocks.QUARTZ_BLOCK);
        }
        com.senne.imttech.security.zone.ZoneScan.Result open = com.senne.imttech.security.zone.ZoneScan.scan(level,
                helper.absolutePos(new BlockPos(14, 3, 14)), limit, 48);
        // De doos om het bouwsel (14..16, 3..4, 14..16) met de rand erbij, maar niet onder de wereld.
        ZoneBox expected = box(helper, new BlockPos(14 - margin, 3 - margin, 14 - margin), new BlockPos(16 + margin, 4 + margin, 16 + margin))
                .clamp(limit.min(), limit.max());
        if (!open.ok() || open.enclosed() || open.cells() != 18 || open.boxes().size() != 1 || !open.boxes().getFirst().equals(expected)) {
            throw new GameTestAssertException("De scan van het bouwsel klopt niet (verwachtte " + expected + "): " + open);
        }
        // Met de Zone Marker (sluipen + rechtsklik zonder hoeken, op een blok van het bouwsel). In de testwereld zit elke
        // arena in een doos van barrières, dus "de lucht rond het bouwsel" is hier een dichte kamer: daarom beginnen we
        // op het kwarts zelf (in een echte wereld loopt het vullen weg naar buiten en gebeurt hetzelfde).
        com.senne.imttech.security.zone.ZoneMarkerItem.autoscan(level, owner, helper.absolutePos(new BlockPos(14, 3, 14)),
                helper.absolutePos(new BlockPos(14, 3, 14)));
        if (core.zoneBoxes().size() != afterRoom + 1 || !core.zone().contains(helper.absolutePos(new BlockPos(16, 4, 16)))) {
            throw new GameTestAssertException("De marker zette het bouwsel niet in de zone: " + core.zoneBoxes());
        }
        // Nog eens scannen verandert niets (de kubussen liggen er al).
        com.senne.imttech.security.zone.ZoneMarkerItem.autoscan(level, owner, helper.absolutePos(new BlockPos(14, 3, 14)),
                helper.absolutePos(new BlockPos(14, 3, 14)));
        if (core.zoneBoxes().size() != afterRoom + 1) {
            throw new GameTestAssertException("Een tweede scan zou geen kubus mogen toevoegen: " + core.zoneBoxes());
        }
        // Een natuurlijk blok is geen gebouw.
        helper.setBlock(new BlockPos(20, 3, 20), Blocks.STONE);
        com.senne.imttech.security.zone.ZoneScan.Result natural = com.senne.imttech.security.zone.ZoneScan.scan(level,
                helper.absolutePos(new BlockPos(20, 3, 20)), limit, 48);
        if (natural.ok()) {
            throw new GameTestAssertException("Een scan vanaf steen zou moeten zeggen dat het natuur is: " + natural);
        }
        finish(helper, core);
    }

    /** Stroom onder de kern: weg (null) of weer vol. */
    static void power(GameTestHelper helper, boolean on) {
        BlockPos generator = CORE.below();
        if (on) {
            helper.setBlock(generator, ModBlocks.HEAT_GENERATOR.get());
            ((ChargerBlockEntity) helper.getBlockEntity(generator)).fill(5_000);
        } else {
            helper.setBlock(generator, Blocks.AIR);
        }
    }

    /**
     * Jouw wens: "binnen deze zone kunnen enkel players met toestemming plaatsen/breken". Een vreemde
     * kan in de zone niets breken of neerzetten (wel erbuiten); de eigenaar wel, een vertrouwde speler
     * ook. Iemand uit het scoreboard-team van de eigenaar alleen als {@code [rules] teamsAreFriends} aan staat
     * (hoofdstuk 110: standaard niet). Wie de kern overneemt, krijgt de zone: dan mag de oude eigenaar er niet
     * meer bouwen.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones")
    public static void zone_only_builders_place_and_break(GameTestHelper helper) {
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 3, 7), "zone-owner");
        ServerPlayer outsider = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(14, 3, 14), "zone-outsider");
        SecurityCoreBlockEntity core = zoneCore(helper, owner);
        BlockPos wall = new BlockPos(8, 3, 8);
        helper.setBlock(wall, Blocks.STONE);

        // Een vreemde: niet breken, niet bovenop zetten.
        if (breakBlock(helper, outsider, wall)) {
            throw new GameTestAssertException("Een vreemde kon een blok in de zone breken");
        }
        helper.assertBlockPresent(Blocks.STONE, wall);
        if (place(helper, outsider, Items.COBBLESTONE, wall, Direction.UP)) {
            throw new GameTestAssertException("Een vreemde kon een blok in de zone zetten");
        }
        helper.assertBlockNotPresent(Blocks.COBBLESTONE, wall.above());
        // De kern zelf hoort ook bij de zone (hij staat buiten de kubus).
        if (breakBlock(helper, outsider, CORE)) {
            throw new GameTestAssertException("Een vreemde kon de kern van de zone weghakken");
        }
        // Buiten de zone mag hij gewoon alles.
        BlockPos outside = new BlockPos(16, 3, 16);
        helper.setBlock(outside, Blocks.STONE);
        if (!place(helper, outsider, Items.COBBLESTONE, outside, Direction.UP) || !breakBlock(helper, outsider, outside)) {
            throw new GameTestAssertException("Buiten de zone kon de vreemde niet bouwen of breken");
        }

        // De eigenaar mag alles.
        if (!place(helper, owner, Items.COBBLESTONE, wall, Direction.UP) || !breakBlock(helper, owner, wall.above())) {
            throw new GameTestAssertException("De eigenaar kon in zijn eigen zone niet bouwen of breken");
        }

        // Een vertrouwde speler (de app Access) ook, en daarna weer niet.
        core.addTrusted(outsider.getUUID(), outsider.getGameProfile().getName());
        if (!place(helper, outsider, Items.COBBLESTONE, wall, Direction.UP) || !breakBlock(helper, outsider, wall.above())) {
            throw new GameTestAssertException("Een vertrouwde speler kon in de zone niet bouwen of breken");
        }
        core.removeTrusted(outsider.getGameProfile().getName());
        if (breakBlock(helper, outsider, wall)) {
            throw new GameTestAssertException("Na weghalen uit Access kon de speler nog steeds breken");
        }

        // Iemand uit het scoreboard-team van de eigenaar (hoofdstuk 110): standaard een vreemde (een rangen-mod zet vaak
        // iedereen in één team), alleen met [rules] teamsAreFriends = true een vriend.
        Scoreboard scoreboard = helper.getLevel().getScoreboard();
        PlayerTeam team = scoreboard.addPlayerTeam("zone_test_team");
        boolean teamsWere = com.senne.imttech.config.ImtConfig.Rules.TEAMS_ARE_FRIENDS;
        try {
            scoreboard.addPlayerToTeam("zone-owner", team);
            scoreboard.addPlayerToTeam("zone-outsider", team);
            com.senne.imttech.config.ImtConfig.Rules.TEAMS_ARE_FRIENDS = false;
            if (breakBlock(helper, outsider, wall) || place(helper, outsider, Items.COBBLESTONE, wall, Direction.UP)) {
                throw new GameTestAssertException("Een teamgenoot kon in de zone bouwen of breken, terwijl teams standaard niet tellen");
            }
            helper.assertBlockPresent(Blocks.STONE, wall);
            com.senne.imttech.config.ImtConfig.Rules.TEAMS_ARE_FRIENDS = true;
            if (!place(helper, outsider, Items.COBBLESTONE, wall, Direction.UP) || !breakBlock(helper, outsider, wall.above())) {
                throw new GameTestAssertException("Met teamsAreFriends kon een teamgenoot van de eigenaar in de zone niet bouwen of breken");
            }
        } finally {
            com.senne.imttech.config.ImtConfig.Rules.TEAMS_ARE_FRIENDS = teamsWere;
            scoreboard.removePlayerTeam(team);
        }

        // Overgenomen (zoals na een hack): de zone is van de nieuwe eigenaar.
        core.setOwner(outsider);
        core.resetAccessForNewOwner();
        if (breakBlock(helper, owner, wall)) {
            throw new GameTestAssertException("Na de overname kon de oude eigenaar nog in de zone breken");
        }
        if (!breakBlock(helper, outsider, wall)) {
            throw new GameTestAssertException("Na de overname kon de nieuwe eigenaar niet breken");
        }
        finish(helper, core);
    }

    /**
     * Jouw wens: ladders, scaffolding, klimplanten, fakkels en lantaarns mag iedereen in een zone
     * plaatsen en weer weghalen ("in het echt zou dat ook gaan"). Een gewoon blok nog steeds niet.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones")
    public static void zone_free_blocks_for_everyone(GameTestHelper helper) {
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 3, 7), "zone-owner");
        ServerPlayer outsider = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(14, 3, 14), "zone-outsider");
        SecurityCoreBlockEntity core = zoneCore(helper, owner);
        BlockPos wall = new BlockPos(8, 3, 8);
        helper.setBlock(wall, Blocks.STONE);
        helper.setBlock(new BlockPos(10, 2, 10), Blocks.STONE);
        helper.setBlock(new BlockPos(6, 2, 10), Blocks.STONE);

        // Een ladder tegen de muur (zuidkant), een fakkel en een lantaarn op de grond, scaffolding.
        if (!place(helper, outsider, Items.LADDER, wall, Direction.SOUTH)) {
            throw new GameTestAssertException("Een vreemde kon geen ladder in de zone zetten");
        }
        helper.assertBlockPresent(Blocks.LADDER, wall.south());
        if (!place(helper, outsider, Items.TORCH, wall, Direction.UP)) {
            throw new GameTestAssertException("Een vreemde kon geen fakkel in de zone zetten");
        }
        if (!place(helper, outsider, Items.LANTERN, new BlockPos(10, 2, 10), Direction.UP)) {
            throw new GameTestAssertException("Een vreemde kon geen lantaarn in de zone zetten");
        }
        if (!place(helper, outsider, Items.SCAFFOLDING, new BlockPos(6, 2, 10), Direction.UP)) {
            throw new GameTestAssertException("Een vreemde kon geen scaffolding in de zone zetten");
        }
        // En weer weghalen mag ook (ook een ladder die de eigenaar zelf zette).
        if (!breakBlock(helper, outsider, wall.south()) || !breakBlock(helper, outsider, wall.above())) {
            throw new GameTestAssertException("Een vreemde kon de ladder of fakkel niet weghalen");
        }
        // Maar de muur zelf blijft op slot.
        if (breakBlock(helper, outsider, wall)) {
            throw new GameTestAssertException("Een vreemde kon de muur breken");
        }
        finish(helper, core);
    }

    /**
     * Jouw melding van 21 november: "Omdat je niet kunt bouwen in een zone kun je ook geen laptop gebruiken om te
     * hacken". De Hacking Laptop zet zichzelf opengeklapt bovenop de kern, en NeoForge meldt elk blok dat een item zo
     * verandert als "een blok plaatsen": de zone draaide de laptop dus meteen terug. Nu staat hij bij de vrije blokken
     * (zoals de Remote Frag): een vreemde in de zone klikt met de laptop op de kern en de hack begint, en hij mag zijn
     * laptop ook weer weghalen. Een gewoon blok op de kern blijft op slot.
     * <p>
     * We klikken echt met het item ({@link #place}, via ItemStack.useOn): alleen die weg gaat langs het plaats-event.
     * De tests van de hack zelf roepen TowerHack.placeLaptop rechtstreeks aan, en zagen dit daarom niet.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones")
    public static void zone_lets_an_outsider_hack_the_core(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 3, 7), "zone-owner");
        ServerPlayer hacker = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(4, 3, 2), "zone-hacker");
        hacker.getAbilities().instabuild = false; // anders blijft de laptop (zoals in creative) in je hand
        SecurityCoreBlockEntity core = zoneCore(helper, owner);
        // Een kleine kubus om de kern zelf (zoals de Autoscan een kamer met de kern erin vindt): zo ligt ook de plek
        // bovenop de kern in de zone.
        core.setZoneBoxes(List.of(box(helper, new BlockPos(1, 2, 1), new BlockPos(6, 7, 6))));
        BlockPos top = CORE.above();
        if (!Zones.denies(level, helper.absolutePos(top), hacker)) {
            throw new GameTestAssertException("De plek bovenop de kern hoort in een actieve zone te liggen (anders test dit niets)");
        }

        // Een gewoon blok op de kern: nog altijd niet.
        if (place(helper, hacker, Items.COBBLESTONE, CORE, Direction.UP)) {
            throw new GameTestAssertException("Een vreemde kon een gewoon blok op de kern van de zone zetten");
        }
        helper.assertBlockNotPresent(Blocks.COBBLESTONE, top);

        // De laptop wel: hij staat op de kern, de terminal is open, en de laptop is uit je hand.
        if (!place(helper, hacker, ModItems.HACKING_LAPTOP.get(), CORE, Direction.UP)) {
            throw new GameTestAssertException("Met de laptop op de kern van een zone klikken deed niets");
        }
        helper.assertBlockPresent(ModBlocks.HACKING_LAPTOP.get(), top);
        if (!com.senne.imttech.security.TowerHack.isHacking(hacker)) {
            throw new GameTestAssertException("De laptop staat op de kern, maar de hack ging niet open");
        }
        if (!hacker.getMainHandItem().isEmpty()) {
            throw new GameTestAssertException("De laptop staat op de kern en zit ook nog in je hand");
        }

        // Je eigen laptop pak je terug (het scherm gaat dan dicht); de kern blijft staan.
        if (!breakBlock(helper, hacker, top)) {
            throw new GameTestAssertException("De hacker kon zijn laptop niet van de kern in de zone halen");
        }
        helper.assertBlockNotPresent(ModBlocks.HACKING_LAPTOP.get(), top);
        helper.assertBlockPresent(ModBlocks.SECURITY_CORE.get(), CORE);
        if (com.senne.imttech.security.TowerHack.isHacking(hacker)) {
            throw new GameTestAssertException("De laptop is weg, maar de terminal bleef open");
        }
        finish(helper, core);
    }

    /**
     * Jouw keuze: de zone werkt alleen als de kern stroom heeft. Zonder stroom (of met te weinig voor
     * de zone) kan iedereen er weer bouwen; dat staat in het logboek. Komt de stroom terug, dan is hij
     * weer beschermd. Een grote zone kost meer stroom (1 per ZONE_BLOCKS_PER_POWER blokken).
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones")
    public static void zone_needs_power(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 3, 7), "zone-owner");
        ServerPlayer outsider = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(14, 3, 14), "zone-outsider");
        SecurityCoreBlockEntity core = zoneCore(helper, owner);
        BlockPos wall = new BlockPos(8, 3, 8);
        helper.setBlock(wall, Blocks.STONE);
        // 8 x 7 x 8 = 448 blokken: 1 stroom per ZONE_BLOCKS_PER_POWER blokken (hoofdstuk 46: 200, dus 3 FE).
        int expected = (int) Math.ceil(448 / ImtConfig.Power.ZONE_BLOCKS_PER_POWER);
        if (core.zoneUpkeep() != expected) {
            throw new GameTestAssertException("Een zone van 448 blokken zou " + expected + " stroom moeten kosten, niet " + core.zoneUpkeep());
        }
        core.powerTick(level);
        if (breakBlock(helper, outsider, wall)) {
            throw new GameTestAssertException("Met stroom kon een vreemde in de zone breken");
        }

        // De stroom weg: de zone staat uit.
        power(helper, false);
        core.powerTick(level);
        if (core.isOnline() || core.zone() == null || core.zone().powered()) {
            throw new GameTestAssertException("Zonder stroom zou de zone uit moeten staan");
        }
        if (!DatacenterGameTests.logged(core, EventLog.Type.ZONE, "Zone offline")) {
            throw new GameTestAssertException("Het logboek zegt niet dat de zone uitviel");
        }
        if (!breakBlock(helper, outsider, wall)) {
            throw new GameTestAssertException("Zonder stroom zou iedereen in de zone moeten kunnen breken");
        }

        // De stroom terug: weer beschermd.
        power(helper, true);
        helper.setBlock(wall, Blocks.STONE);
        core.powerTick(level);
        if (!core.zone().powered() || breakBlock(helper, outsider, wall)) {
            throw new GameTestAssertException("Met de stroom terug zou de zone weer moeten beschermen");
        }
        if (!DatacenterGameTests.logged(core, EventLog.Type.ZONE, "Zone online")) {
            throw new GameTestAssertException("Het logboek zegt niet dat de zone terug is");
        }

        // Genoeg voor de kern, maar niet voor een grote zone: alleen de zone valt uit.
        float oldPerPower = ImtConfig.Power.ZONE_BLOCKS_PER_POWER;
        try {
            ImtConfig.Power.ZONE_BLOCKS_PER_POWER = 1; // elk blok 1 stroom: 448 extra
            BlockPos generator = CORE.below();
            ChargerBlockEntity charger = (ChargerBlockEntity) helper.getBlockEntity(generator);
            charger.drain(charger.energy());
            charger.fill((int) ImtConfig.Power.SECURITY_CORE_UPKEEP + 100);
            core.powerTick(level);
            if (!core.isOnline() || core.zone().powered()) {
                throw new GameTestAssertException("Met stroom voor de kern maar niet voor de zone zou alleen de zone uit moeten zijn");
            }
        } finally {
            ImtConfig.Power.ZONE_BLOCKS_PER_POWER = oldPerPower;
        }
        finish(helper, core);
    }

    /**
     * De kubussen: wat verder dan ZONE_RANGE van de kern steekt valt eraf, een kubus helemaal erbuiten
     * verdwijnt, meer dan ZONE_MAX_BOXES kan niet, kubussen die over elkaar liggen tellen één keer, en
     * na opslaan en laden is alles er nog.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "zones_fit")
    public static void zone_boxes_fit_and_are_saved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 3, 7), "zone-owner");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, CORE, owner);
        BlockPos coreAbs = helper.absolutePos(CORE);
        int r = Math.round(ImtConfig.Security.ZONE_RANGE);
        List<ZoneBox> wanted = new ArrayList<>();
        // Steekt 10 blokken uit naar het oosten: wordt afgeknipt op ZONE_RANGE.
        wanted.add(ZoneBox.of(coreAbs.offset(r - 5, 0, 0), coreAbs.offset(r + 10, 3, 4)));
        // Helemaal te ver: valt weg.
        wanted.add(ZoneBox.of(coreAbs.offset(r + 5, 0, 0), coreAbs.offset(r + 8, 2, 2)));
        // Twee kubussen die voor de helft over elkaar liggen: 4x4x4 + 4x4x4 - 2x4x4 = 96 blokken.
        wanted.add(ZoneBox.of(coreAbs.offset(-10, 0, -10), coreAbs.offset(-7, 3, -7)));
        wanted.add(ZoneBox.of(coreAbs.offset(-8, 0, -10), coreAbs.offset(-5, 3, -7)));
        List<ZoneBox> fitted = core.setZoneBoxes(wanted);
        if (fitted.size() != 3) {
            throw new GameTestAssertException("Er zouden 3 kubussen over moeten blijven, niet " + fitted.size());
        }
        if (fitted.getFirst().max().getX() != coreAbs.getX() + r || fitted.getFirst().sizeX() != 6) {
            throw new GameTestAssertException("De eerste kubus is niet afgeknipt op de rand: " + fitted.getFirst());
        }
        long expected = 6L * 4 * 5 + 96;
        if (core.zone().volume() != expected) {
            throw new GameTestAssertException("De zone zou " + expected + " blokken moeten tellen, niet " + core.zone().volume());
        }
        // Meer dan het maximum: de rest valt weg.
        List<ZoneBox> many = new ArrayList<>();
        for (int i = 0; i < ImtConfig.Security.ZONE_MAX_BOXES + 3; i++) {
            many.add(ZoneBox.of(coreAbs.offset(i - 20, 0, 5), coreAbs.offset(i - 20, 1, 6)));
        }
        if (core.setZoneBoxes(many).size() != ImtConfig.Security.ZONE_MAX_BOXES) {
            throw new GameTestAssertException("Meer dan " + ImtConfig.Security.ZONE_MAX_BOXES + " kubussen zou niet mogen");
        }
        // Opslaan en weer laden.
        core.setZoneBoxes(fitted);
        GlobalPos here = GlobalPos.of(level.dimension(), coreAbs);
        List<ZoneBox> reloaded = ZoneData.boxesAfterReload(ZoneData.get(level), here, level.registryAccess());
        if (!reloaded.equals(fitted)) {
            throw new GameTestAssertException("Na opslaan en laden zijn de kubussen anders: " + reloaded);
        }
        finish(helper, core);
    }

    /**
     * Jouw wens (9 oktober): een vreemde mag in een zone een emmer leeggieten, maar alleen op de grond.
     * Tegen een muur niet (anders klom hij met water omhoog).
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones")
    public static void zone_buckets_only_on_the_ground(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 3, 7), "zone-owner");
        ServerPlayer outsider = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(14, 3, 14), "zone-outsider");
        SecurityCoreBlockEntity core = zoneCore(helper, owner);
        BlockPos floor = new BlockPos(6, 2, 10);
        helper.setBlock(floor, Blocks.STONE);
        // Op de grond: mag.
        lookDownAt(helper, outsider, floor);
        outsider.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        outsider.gameMode.useItem(outsider, level, outsider.getMainHandItem(), InteractionHand.MAIN_HAND);
        helper.assertBlockPresent(Blocks.WATER, floor.above());
        // Tegen een muur: niet.
        BlockPos wall = new BlockPos(8, 5, 8);
        helper.setBlock(wall, Blocks.STONE);
        Vec3 eye = helper.absoluteVec(new Vec3(10.5, 5.5 - 1.62, 8.5));
        outsider.moveTo(eye.x, eye.y, eye.z, 90.0f, 0.0f);
        outsider.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        outsider.gameMode.useItem(outsider, level, outsider.getMainHandItem(), InteractionHand.MAIN_HAND);
        helper.assertBlockNotPresent(Blocks.WATER, wall.east());
        if (!outsider.getMainHandItem().is(Items.WATER_BUCKET)) {
            throw new GameTestAssertException("Tegen een muur zou de emmer vol moeten blijven");
        }
        finish(helper, core);
    }

    /**
     * Wat een vreemde in een zone ook mag (jouw wens, 9 oktober): vuur aansteken, een bijl op een stam,
     * een schoffel op aarde, en stroomkabels leggen en knippen. Een gewoon blok neerzetten nog steeds niet.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones")
    public static void zone_allows_fire_tools_and_cables(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 3, 7), "zone-owner");
        ServerPlayer outsider = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(14, 3, 14), "zone-outsider");
        SecurityCoreBlockEntity core = zoneCore(helper, owner);
        helper.setBlock(new BlockPos(6, 2, 6), Blocks.STONE);
        helper.setBlock(new BlockPos(8, 3, 8), Blocks.OAK_LOG);
        helper.setBlock(new BlockPos(10, 2, 10), Blocks.DIRT);
        if (!place(helper, outsider, Items.FLINT_AND_STEEL, new BlockPos(6, 2, 6), Direction.UP)) {
            throw new GameTestAssertException("Een vreemde zou in een zone vuur moeten kunnen aansteken");
        }
        helper.assertBlockPresent(Blocks.FIRE, new BlockPos(6, 3, 6));
        helper.setBlock(new BlockPos(6, 3, 6), Blocks.AIR);
        place(helper, outsider, Items.IRON_AXE, new BlockPos(8, 3, 8), Direction.UP);
        helper.assertBlockPresent(Blocks.STRIPPED_OAK_LOG, new BlockPos(8, 3, 8));
        place(helper, outsider, Items.IRON_HOE, new BlockPos(10, 2, 10), Direction.UP);
        helper.assertBlockPresent(Blocks.FARMLAND, new BlockPos(10, 2, 10));
        if (place(helper, outsider, Items.COBBLESTONE, new BlockPos(6, 2, 6), Direction.UP)) {
            throw new GameTestAssertException("Een gewoon blok neerzetten zou nog steeds niet mogen");
        }
        // Kabels: leggen en knippen.
        BlockPos floor = new BlockPos(8, 2, 10);
        helper.setBlock(floor, Blocks.STONE);
        BlockPos cell = helper.absolutePos(floor.above());
        CableSpoolItem spool = (CableSpoolItem) ModItems.CABLE.get();
        lookDownAt(helper, outsider, floor);
        ItemStack cables = new ItemStack(ModItems.CABLE.get(), 16);
        outsider.setItemInHand(InteractionHand.MAIN_HAND, cables);
        spool.onUseTick(level, outsider, cables, 0);
        spool.releaseUsing(cables, level, outsider, 0);
        if (!PowerCables.has(level, cell)) {
            throw new GameTestAssertException("Een vreemde zou in een zone een kabel moeten kunnen leggen");
        }
        outsider.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
        CableSpoolItem.onRightClickItem(new PlayerInteractEvent.RightClickItem(outsider, InteractionHand.MAIN_HAND));
        if (PowerCables.has(level, cell)) {
            throw new GameTestAssertException("Een vreemde zou in een zone een kabel moeten kunnen doorknippen");
        }
        finish(helper, core);
    }

    /**
     * De rand: alleen de echte buitenkant van de zone. Een L van twee kubussen die elkaar raken
     * (4x2x2 en 2x2x3): 40 + 32 vlakjes, min twee keer de 4 waar ze tegen elkaar liggen = 64. Twee
     * kubussen die half over elkaar liggen zijn samen één doos van 6x4x4: 128 vlakjes, niets dubbel.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "zones")
    public static void zone_border_is_only_the_outside(GameTestHelper helper) {
        List<ZoneBox> l = List.of(ZoneBox.of(new BlockPos(0, 0, 0), new BlockPos(3, 1, 1)),
                ZoneBox.of(new BlockPos(0, 0, 2), new BlockPos(1, 1, 4)));
        long lArea = ZoneShape.boundary(l).stream().mapToLong(ZoneShape.Rect::area).sum();
        if (lArea != 64) {
            throw new GameTestAssertException("De L zou 64 vlakjes buitenkant moeten hebben, niet " + lArea);
        }
        List<ZoneBox> overlap = List.of(ZoneBox.of(new BlockPos(0, 0, 0), new BlockPos(3, 3, 3)),
                ZoneBox.of(new BlockPos(2, 0, 0), new BlockPos(5, 3, 3)));
        long overlapArea = ZoneShape.boundary(overlap).stream().mapToLong(ZoneShape.Rect::area).sum();
        if (overlapArea != 128) {
            throw new GameTestAssertException("Twee kubussen over elkaar zouden 128 vlakjes moeten hebben, niet " + overlapArea);
        }
        helper.succeed();
    }

    /**
     * Jouw keuze: de rand zien alleen de eigenaar en zijn vrienden. De server stuurt de zone dus naar
     * de eigenaar en een vertrouwde speler, niet naar een vreemde. Zonder stroom krijgt de eigenaar
     * hem nog wel (zijn spel tekent hem dan rood).
     *
     * Hoofdstuk 110 (jouw melding, 14 november: een dief vond je basis aan je rand): iemand die alleen in het
     * scoreboard-team van de eigenaar zit, krijgt de rand nooit, ook niet met {@code [rules] teamsAreFriends} aan.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones")
    public static void zone_border_only_for_friends(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 3, 7), "zone-owner");
        ServerPlayer outsider = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(14, 3, 14), "zone-outsider");
        ServerPlayer friend = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(16, 3, 14), "zone-friend");
        SecurityCoreBlockEntity core = zoneCore(helper, owner);
        core.addTrusted(friend.getUUID(), friend.getGameProfile().getName());
        BlockPos coreAbs = helper.absolutePos(CORE);
        if (!seesZone(owner, coreAbs, true) || !seesZone(friend, coreAbs, true)) {
            throw new GameTestAssertException("De eigenaar en zijn vriend zouden de zone moeten krijgen");
        }
        if (seesZone(outsider, coreAbs, true) || seesZone(outsider, coreAbs, false)) {
            throw new GameTestAssertException("Een vreemde zou de zone niet mogen krijgen");
        }
        Scoreboard scoreboard = level.getScoreboard();
        PlayerTeam team = scoreboard.addPlayerTeam("zone_border_team");
        boolean teamsWere = com.senne.imttech.config.ImtConfig.Rules.TEAMS_ARE_FRIENDS;
        try {
            scoreboard.addPlayerToTeam("zone-owner", team);
            scoreboard.addPlayerToTeam("zone-outsider", team);
            for (boolean teams : new boolean[] {false, true}) {
                com.senne.imttech.config.ImtConfig.Rules.TEAMS_ARE_FRIENDS = teams;
                if (seesZone(outsider, coreAbs, true)) {
                    throw new GameTestAssertException("Een teamgenoot (niet in Access) kreeg de rand van de zone"
                            + (teams ? ", met teamsAreFriends aan" : ""));
                }
            }
        } finally {
            com.senne.imttech.config.ImtConfig.Rules.TEAMS_ARE_FRIENDS = teamsWere;
            scoreboard.removePlayerTeam(team);
        }
        power(helper, false);
        core.powerTick(level);
        if (!seesZone(owner, coreAbs, false)) {
            throw new GameTestAssertException("Zonder stroom zou de eigenaar de zone nog krijgen, als 'uit'");
        }
        finish(helper, core);
    }

    /**
     * Hoofdstuk 99: in een actieve zone ziet een vreemde je naam niet (zo verraadt je naamtag je basis niet), wie er mag
     * bouwen wel (de eigenaar en een vertrouwde speler), ook die van een indringer. Buiten de zone, of zonder stroom, ziet
     * iedereen je naam.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones")
    public static void nametag_hidden_in_an_active_zone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(8, 3, 8), "zone-owner");
        ServerPlayer outsider = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(14, 3, 14), "zone-outsider");
        ServerPlayer friend = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(16, 3, 14), "zone-friend");
        SecurityCoreBlockEntity core = zoneCore(helper, owner);
        core.addTrusted(friend.getUUID(), friend.getGameProfile().getName());
        if (!ZoneNames.hiddenFor(owner, outsider)) {
            throw new GameTestAssertException("Een vreemde ziet de naam van de eigenaar in zijn zone");
        }
        if (ZoneNames.hiddenFor(owner, friend)) {
            throw new GameTestAssertException("Een vertrouwde speler ziet de naam van de eigenaar in zijn zone niet");
        }
        if (ZoneNames.hiddenFor(outsider, owner) || ZoneNames.hiddenFor(friend, outsider)) {
            throw new GameTestAssertException("Buiten de zone is een naam verborgen");
        }
        // De vreemde loopt de basis in: de eigenaar en zijn vriend zien zijn naam (een indringer), een andere vreemde niet.
        ServerPlayer stranger = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(16, 3, 16), "zone-stranger");
        Vec3 inside = helper.absoluteVec(new Vec3(10.5, 3, 10.5));
        outsider.moveTo(inside.x, inside.y, inside.z);
        if (ZoneNames.hiddenFor(outsider, owner) || ZoneNames.hiddenFor(outsider, friend)) {
            throw new GameTestAssertException("De eigenaar of zijn vriend ziet de naam van een indringer niet");
        }
        if (!ZoneNames.hiddenFor(outsider, stranger)) {
            throw new GameTestAssertException("Een andere vreemde ziet de naam van iemand in de zone");
        }
        // Zonder stroom beschermt de zone niet: dan ziet iedereen weer iedereen.
        power(helper, false);
        core.powerTick(level);
        if (ZoneNames.hiddenFor(owner, stranger) || ZoneNames.hiddenFor(outsider, stranger)) {
            throw new GameTestAssertException("Zonder stroom is een naam toch verborgen");
        }
        finish(helper, core);
    }

    /**
     * Hoofdstuk 92: met de bril zie je door een muur heen alleen je eigen kabels (waar ook) en alle kabels in een zone waar
     * je mag bouwen (de zones die de server je stuurt voor de rand). Een vreemde ziet de kabels in de basis van een ander
     * niet, ook niet die van niemand; wel een kabel die hij er zelf legde. De vriend van de eigenaar ziet ze allemaal.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones")
    public static void cable_xray_only_yours_or_in_your_zone(GameTestHelper helper) {
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 3, 7), "zone-owner");
        ServerPlayer outsider = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(14, 3, 14), "zone-outsider");
        ServerPlayer friend = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(16, 3, 14), "zone-friend");
        SecurityCoreBlockEntity core = zoneCore(helper, owner);
        core.addTrusted(friend.getUUID(), friend.getGameProfile().getName());
        BlockPos inZone = helper.absolutePos(new BlockPos(8, 3, 8));
        BlockPos outside = helper.absolutePos(new BlockPos(1, 3, 14));
        java.util.UUID o = owner.getUUID();
        java.util.UUID x = outsider.getUUID();
        // De eigenaar: zijn eigen kabels overal, en alles in zijn zone (ook van de vreemde, en oude van niemand).
        checkXray(owner, o, outside, true, "de eigenaar zijn eigen kabel buiten de zone");
        checkXray(owner, o, inZone, true, "de eigenaar zijn eigen kabel in zijn zone");
        checkXray(owner, x, inZone, true, "de eigenaar de kabel die een vreemde in zijn zone legde");
        checkXray(owner, null, inZone, true, "de eigenaar een kabel van niemand in zijn zone");
        checkXray(owner, x, outside, false, "de eigenaar de kabel van een vreemde buiten zijn zone");
        checkXray(owner, null, outside, false, "de eigenaar een kabel van niemand buiten een zone");
        // De vreemde: niets van de eigenaar, ook niet in de zone; wel wat hij er zelf legde.
        checkXray(outsider, o, inZone, false, "de vreemde de kabel van de eigenaar in diens zone");
        checkXray(outsider, o, outside, false, "de vreemde de kabel van de eigenaar buiten de zone");
        checkXray(outsider, null, inZone, false, "de vreemde een kabel van niemand in de zone van een ander");
        checkXray(outsider, x, inZone, true, "de vreemde zijn eigen kabel in de zone van een ander");
        // De vriend (vertrouwd op de kern): alles in de zone, niet de kabels van de eigenaar erbuiten.
        checkXray(friend, o, inZone, true, "de vriend de kabel van de eigenaar in diens zone");
        checkXray(friend, null, inZone, true, "de vriend een kabel van niemand in de zone");
        checkXray(friend, o, outside, false, "de vriend de kabel van de eigenaar buiten de zone");
        finish(helper, core);
    }

    /** Ziet {@code viewer} (met de zones die de server hem stuurt) een kabel van {@code cableOwner} op {@code cell} door de muur? */
    private static void checkXray(ServerPlayer viewer, @org.jetbrains.annotations.Nullable java.util.UUID cableOwner,
                                  BlockPos cell, boolean expected, String what) {
        boolean sees = com.senne.imttech.energy.CableSight.mayXray(cableOwner, viewer.getUUID(), ZoneSync.visibleTo(viewer), cell);
        if (sees != expected) {
            throw new GameTestAssertException("Met de bril zou " + what
                    + (expected ? " door de muur moeten zien" : " niet door de muur mogen zien"));
        }
    }

    /** Krijgt deze speler van de server de zone van de kern op {@code core} (actief of niet)? */
    private static boolean seesZone(ServerPlayer player, BlockPos core, boolean active) {
        return ZoneSync.visibleTo(player).stream().anyMatch(view -> view.core().equals(core) && view.active() == active);
    }

    /** Rechtsklik met de Zone Marker op dit blok (via onItemUseFirst, zoals in het echt). */
    private static void markerRightClick(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        ItemStack marker = player.getMainHandItem();
        BlockPos abs = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs).relative(Direction.UP, 0.5), Direction.UP, abs, false);
        ((ZoneMarkerItem) marker.getItem()).onItemUseFirst(marker, new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    /**
     * De Zone Marker: linksklik = hoek 1, rechtsklik = hoek 2, sluipen + rechtsklik = de kubus erbij
     * (de keuze is daarna weer leeg). Sluipen + linksklik in die kubus vraagt het eerst, de tweede klik
     * haalt hem weg. Een vreemde kan met een marker niets aan jouw zone doen.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones")
    public static void zone_marker_adds_and_removes_boxes(GameTestHelper helper) {
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(8, 3, 4), "zone-owner");
        ServerPlayer outsider = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(9, 3, 4), "zone-outsider");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, CORE, owner);
        // Een kern meldt zich pas een tick na het neerzetten aan (dan pas vindt de marker hem).
        helper.runAfterDelay(2, () -> {
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.ZONE_MARKER.get()));
            ZoneMarkerItem.leftClick(owner, helper.absolutePos(new BlockPos(5, 2, 5)));
            markerRightClick(helper, owner, new BlockPos(10, 6, 9));
            ZoneBox chosen = ZoneMarkerItem.selection(owner.getMainHandItem()).box();
            ZoneBox expected = box(helper, new BlockPos(5, 2, 5), new BlockPos(10, 6, 9));
            if (!expected.equals(chosen)) {
                throw new GameTestAssertException("De marker zou de kubus " + expected + " moeten kiezen, niet " + chosen);
            }
            // Een vreemde met dezelfde keuze kan hem niet aan de zone van de eigenaar toevoegen.
            ItemStack outsiderMarker = new ItemStack(ModItems.ZONE_MARKER.get());
            outsiderMarker.set(com.senne.imttech.registry.ModDataComponents.ZONE_SELECTION.get(),
                    ZoneMarkerItem.selection(owner.getMainHandItem()));
            outsider.setItemInHand(InteractionHand.MAIN_HAND, outsiderMarker);
            outsider.setShiftKeyDown(true);
            outsiderMarker.getItem().use(helper.getLevel(), outsider, InteractionHand.MAIN_HAND);
            if (!core.zoneBoxes().isEmpty()) {
                throw new GameTestAssertException("Een vreemde kon een kubus aan de zone van een ander toevoegen");
            }
            // De eigenaar: sluipen + rechtsklik voegt hem toe.
            owner.setShiftKeyDown(true);
            owner.getMainHandItem().getItem().use(helper.getLevel(), owner, InteractionHand.MAIN_HAND);
            if (!core.zoneBoxes().equals(List.of(expected))) {
                throw new GameTestAssertException("Na sluipen + rechtsklik zou de zone die kubus moeten hebben: " + core.zoneBoxes());
            }
            if (ZoneMarkerItem.selection(owner.getMainHandItem()).box() != null) {
                throw new GameTestAssertException("Na het toevoegen zou de keuze van de marker leeg moeten zijn");
            }
            if (!DatacenterGameTests.logged(core, EventLog.Type.ZONE, "box 1 added")) {
                throw new GameTestAssertException("Het logboek zegt niet dat er een kubus bij kwam");
            }
            // Sluipen + linksklik in de kubus: eerst de vraag, dan weg.
            BlockPos inside = helper.absolutePos(new BlockPos(7, 3, 7));
            ZoneMarkerItem.leftClick(owner, inside);
            if (core.zoneBoxes().isEmpty()) {
                throw new GameTestAssertException("De eerste klik zou het alleen moeten vragen");
            }
            ZoneMarkerItem.leftClick(owner, inside);
            if (!core.zoneBoxes().isEmpty()) {
                throw new GameTestAssertException("De tweede klik zou de kubus moeten weghalen: " + core.zoneBoxes());
            }
            finish(helper, core);
        });
    }

    /**
     * De app Zone: New box zet een kubus van 7 x 5 x 7 waar je staat; een + schuift een kant een blok
     * naar buiten, een - naar binnen (maar nooit kleiner dan één blok); getypte getallen worden de
     * hoeken (verder dan ZONE_RANGE van de kern: nee); Delete haalt hem weg; meer dan 16 kan niet.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones")
    public static void zone_app_edits_boxes(GameTestHelper helper) {
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(8, 3, 8), "zone-owner");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, CORE, owner);
        BlockPos feet = owner.blockPosition();
        ZoneApp.handle(owner, core, "zone_new", new CompoundTag(), false);
        ZoneBox first = ZoneBox.of(feet.offset(-3, -1, -3), feet.offset(3, 3, 3));
        if (!core.zoneBoxes().equals(List.of(first))) {
            throw new GameTestAssertException("New box zou " + first + " moeten maken, niet " + core.zoneBoxes());
        }
        // De oostkant een blok naar buiten, dan de westkant een naar binnen.
        CompoundTag grow = new CompoundTag();
        grow.putInt("i", 0);
        grow.putInt("side", 5);
        grow.putInt("by", 1);
        ZoneApp.handle(owner, core, "zone_grow", grow, false);
        grow.putInt("side", 4);
        grow.putInt("by", -1);
        ZoneApp.handle(owner, core, "zone_grow", grow, false);
        ZoneBox moved = core.zoneBoxes().getFirst();
        if (moved.max().getX() != first.max().getX() + 1 || moved.min().getX() != first.min().getX() + 1 || moved.sizeX() != 7) {
            throw new GameTestAssertException("Na + oost en - west zou de kubus een blok naar het oosten moeten liggen: " + moved);
        }
        // Kleiner dan één blok kan niet.
        grow.putInt("side", 1);
        grow.putInt("by", -10);
        ZoneApp.Result tooSmall = ZoneApp.handle(owner, core, "zone_grow", grow, false);
        if (!tooSmall.error() || !core.zoneBoxes().getFirst().equals(moved)) {
            throw new GameTestAssertException("Een kubus kleiner dan één blok zou niet mogen");
        }
        // Getypte getallen.
        BlockPos a = helper.absolutePos(new BlockPos(4, 2, 4));
        BlockPos b = helper.absolutePos(new BlockPos(12, 9, 11));
        CompoundTag set = new CompoundTag();
        set.putInt("i", 0);
        set.putIntArray("box", new int[] {a.getX(), a.getY(), a.getZ(), b.getX(), b.getY(), b.getZ()});
        ZoneApp.handle(owner, core, "zone_set", set, false);
        if (!core.zoneBoxes().getFirst().equals(ZoneBox.of(a, b))) {
            throw new GameTestAssertException("De getypte hoeken zouden de kubus moeten worden: " + core.zoneBoxes());
        }
        BlockPos far = helper.absolutePos(CORE).offset(Math.round(ImtConfig.Security.ZONE_RANGE) + 5, 0, 0);
        set.putIntArray("box", new int[] {far.getX(), far.getY(), far.getZ(), far.getX() + 3, far.getY() + 3, far.getZ() + 3});
        ZoneApp.Result outside = ZoneApp.handle(owner, core, "zone_set", set, false);
        if (!outside.error() || !core.zoneBoxes().getFirst().equals(ZoneBox.of(a, b))) {
            throw new GameTestAssertException("Een kubus helemaal te ver van de kern zou niet mogen (en de oude zou moeten blijven)");
        }
        // Weg ermee.
        CompoundTag delete = new CompoundTag();
        delete.putInt("i", 0);
        ZoneApp.handle(owner, core, "zone_delete", delete, false);
        if (!core.zoneBoxes().isEmpty()) {
            throw new GameTestAssertException("Delete zou de kubus moeten weghalen");
        }
        // Meer dan het maximum kan niet.
        for (int i = 0; i < ImtConfig.Security.ZONE_MAX_BOXES; i++) {
            ZoneApp.handle(owner, core, "zone_new", new CompoundTag(), false);
        }
        ZoneApp.Result full = ZoneApp.handle(owner, core, "zone_new", new CompoundTag(), false);
        if (!full.error() || core.zoneBoxes().size() != ImtConfig.Security.ZONE_MAX_BOXES) {
            throw new GameTestAssertException("Meer dan " + ImtConfig.Security.ZONE_MAX_BOXES + " kubussen zou niet mogen");
        }
        finish(helper, core);
    }

    /**
     * Hoofdstuk 117 (was hoofdstuk 10, stap 13 en 14): een zone mag tot ZONE_RANGE blokken van de kern liggen (in deze test
     * even 200, zodat hij niet verder hoeft te laden dan vroeger), en een kern met een zone reikt precies zo ver als die
     * zone. Een kubus 150 blokken ver mag (getypt in de app, en met de Zone Marker 120 blokken ver) en beschermt; groter
     * maken stopt op de rand. Niet over de zone van een andere kern, en niet om een andere kern heen. Een plek in de zone
     * hoort bij de kern (een apparaat 150 blokken ver, ook voor zijn drones); een plek vlak naast de kern maar buiten zijn
     * zone niet meer. Zet je de range op 100, dan beschermt de zone 150 blokken ver meteen niet meer; weer 200: wel weer.
     *
     * Een eigen batch, en alles naar het zuiden: de testserver ruimt oude arena's niet op en zet ze in
     * rijen naar het zuiden (8 naast elkaar, naar het oosten). Ten noorden en westen staan dus de kernen
     * van eerdere tests; ten zuiden staat nog niets.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones_reach")
    public static void zone_range_and_reach_follow_the_config(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(8, 3, 8), "zone-owner");
        ServerPlayer neighbour = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(14, 3, 8), "zone-neighbour");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, CORE, owner);
        BlockPos coreAbs = helper.absolutePos(CORE);
        // Een tweede kern 150 blokken naar het zuiden en 150 naar het oosten, van een buurman.
        BlockPos otherPos = coreAbs.offset(150, 0, 150);
        level.setBlockAndUpdate(otherPos, com.senne.imttech.registry.ModBlocks.SECURITY_CORE.get().defaultBlockState());
        SecurityCoreBlockEntity other = (SecurityCoreBlockEntity) level.getBlockEntity(otherPos);
        other.setOwner(neighbour);
        // Een kern meldt zich pas een tick na het neerzetten aan.
        helper.runAfterDelay(2, () -> {
            float oldRange = ImtConfig.Security.ZONE_RANGE;
            int reach = 200;
            ImtConfig.Security.ZONE_RANGE = reach;
            try {
                zoneRangeChecks(helper, level, owner, core, other, coreAbs, otherPos, reach);
            } finally {
                ImtConfig.Security.ZONE_RANGE = oldRange;
            }
            finish(helper, core);
        });
    }

    /** Het eigenlijke werk van {@link #zone_range_and_reach_follow_the_config}, met ZONE_RANGE op {@code reach}. */
    private static void zoneRangeChecks(GameTestHelper helper, ServerLevel level, ServerPlayer owner, SecurityCoreBlockEntity core,
            SecurityCoreBlockEntity other, BlockPos coreAbs, BlockPos otherPos, int reach) {
        {
            // 150 blokken naar het zuiden, getypt in de app: mag, en beschermt.
            ZoneApp.handle(owner, core, "zone_new", new CompoundTag(), false);
            BlockPos far = coreAbs.offset(0, 0, 150);
            ZoneBox farBox = ZoneBox.of(far.offset(-3, 0, -3), far.offset(3, 4, 3));
            CompoundTag set = new CompoundTag();
            set.putInt("i", 0);
            set.putIntArray("box", farBox.save().getAsIntArray());
            ZoneApp.Result typed = ZoneApp.handle(owner, core, "zone_set", set, false);
            if (typed.error() || !core.zoneBoxes().equals(List.of(farBox))) {
                throw new GameTestAssertException("Een kubus 150 blokken ver zou moeten mogen: " + typed.text() + " " + core.zoneBoxes());
            }
            if (Zones.activeAt(level, far) == null) {
                throw new GameTestAssertException("De zone 150 blokken van de kern beschermt niet");
            }
            // De zuidkant 60 blokken verder: hij stopt op de rand (200 blokken van de kern), en verder kan niet.
            CompoundTag grow = new CompoundTag();
            grow.putInt("i", 0);
            grow.putInt("side", 3);
            grow.putInt("by", 60);
            ZoneApp.handle(owner, core, "zone_grow", grow, false);
            if (core.zoneBoxes().getFirst().max().getZ() != coreAbs.getZ() + reach) {
                throw new GameTestAssertException("De kubus zou op " + reach + " blokken van de kern moeten stoppen: " + core.zoneBoxes());
            }
            if (!ZoneApp.handle(owner, core, "zone_grow", grow, false).error()) {
                throw new GameTestAssertException("Verder dan " + reach + " blokken zou de app moeten weigeren");
            }

            // Met de Zone Marker: een kubus 120 blokken naar het zuiden (je kern is ver weg, maar binnen de range).
            BlockPos south = coreAbs.offset(0, 0, 120);
            ZoneBox southBox = ZoneBox.of(south, south.offset(4, 3, 4));
            ItemStack marker = new ItemStack(ModItems.ZONE_MARKER.get());
            marker.set(com.senne.imttech.registry.ModDataComponents.ZONE_SELECTION.get(),
                    ZoneSelection.EMPTY.withFirst(southBox.min()).withSecond(southBox.max()));
            owner.setItemInHand(InteractionHand.MAIN_HAND, marker);
            owner.setShiftKeyDown(true);
            marker.getItem().use(level, owner, InteractionHand.MAIN_HAND);
            owner.setShiftKeyDown(false);
            if (core.zoneBoxes().size() != 2 || !core.zoneBoxes().getLast().equals(southBox)) {
                throw new GameTestAssertException("De Zone Marker zou een kubus 120 blokken ver moeten toevoegen: " + core.zoneBoxes());
            }

            // Over de zone van de andere kern: nee (en ook niet erin groeien). Ernaast: ja.
            other.setZoneBoxes(List.of(ZoneBox.of(coreAbs.offset(100, 0, 100), coreAbs.offset(105, 3, 103))));
            set.putInt("i", 1);
            set.putIntArray("box", ZoneBox.of(coreAbs.offset(95, 0, 100), coreAbs.offset(101, 3, 103)).save().getAsIntArray());
            if (!ZoneApp.handle(owner, core, "zone_set", set, false).error() || !core.zoneBoxes().getLast().equals(southBox)) {
                throw new GameTestAssertException("Een kubus over de zone van een ander zou niet mogen");
            }
            ZoneBox beside = ZoneBox.of(coreAbs.offset(90, 0, 100), coreAbs.offset(94, 3, 103));
            set.putIntArray("box", beside.save().getAsIntArray());
            if (ZoneApp.handle(owner, core, "zone_set", set, false).error() || !core.zoneBoxes().getLast().equals(beside)) {
                throw new GameTestAssertException("Een kubus naast de zone van een ander zou wel moeten mogen: " + core.zoneBoxes());
            }
            grow.putInt("i", 1);
            grow.putInt("side", 5);
            grow.putInt("by", 7);
            if (!ZoneApp.handle(owner, core, "zone_grow", grow, false).error() || !core.zoneBoxes().getLast().equals(beside)) {
                throw new GameTestAssertException("Groeien tot in de zone van een ander zou niet mogen");
            }
            // Om de andere kern heen (zonder zijn zone te raken): ook nee.
            set.putIntArray("box", ZoneBox.of(otherPos.offset(-2, 0, -2), otherPos.offset(2, 2, 2)).save().getAsIntArray());
            if (!ZoneApp.handle(owner, core, "zone_set", set, false).error() || !core.zoneBoxes().getLast().equals(beside)) {
                throw new GameTestAssertException("Een kubus om de kern van een ander heen zou niet mogen");
            }
            // De tweede kern weg (dan is zijn zone ook weg).
            level.setBlockAndUpdate(otherPos, Blocks.AIR.defaultBlockState());

            // De zone is het bereik: een plek in de zone, 150 blokken ver, hoort bij de kern (ook voor zijn drones)...
            BlockPos device = coreAbs.offset(0, 0, 150);
            if (!SecurityCores.inArea(level, coreAbs, device) || !core.area().contains(Vec3.atCenterOf(device))
                    || SecurityCores.coreAt(level, device) != core) {
                throw new GameTestAssertException("Een apparaat in de zone, 150 blokken ver, zou bij de kern moeten horen");
            }
            // ...en een plek vlak naast de kern, buiten zijn zone, niet meer.
            BlockPos next = coreAbs.offset(3, 0, 0);
            if (SecurityCores.inArea(level, coreAbs, next) || SecurityCores.coreAt(level, next) == core) {
                throw new GameTestAssertException("Een plek naast de kern maar buiten zijn zone zou niet meer bij hem moeten horen");
            }
            // De range op 100 in de config: meteen ligt die plek erbuiten, en beschermt de zone daar niet meer.
            ImtConfig.Security.ZONE_RANGE = 100;
            if (SecurityCores.inArea(level, coreAbs, device) || Zones.activeAt(level, far) != null) {
                throw new GameTestAssertException("Met een range van 100 zou de zone 150 blokken ver niet meer moeten tellen");
            }
            // Weer 200: de getekende kubus is er nog, dus de zone daar beschermt weer.
            ImtConfig.Security.ZONE_RANGE = reach;
            if (Zones.activeAt(level, far) == null) {
                throw new GameTestAssertException("Met de range weer op 200 zou de zone 150 blokken ver weer moeten beschermen");
            }
        }
    }

    /**
     * Hoofdstuk 117 (jouw wens: "zorg dat je base security core's altijd vlak bij elkaar kunt zetten als er geen protected
     * zone is"): kern A heeft een zone, kern B van een buurman staat 6 blokken verder en heeft er geen.
     * <ul>
     *   <li>Een plek in de zone van A hoort bij A, ook vlak bij B; een plek naast A buiten zijn zone hoort bij B (de kern
     *       zonder zone die daar reikt).</li>
     *   <li>A mag zijn zone niet om B heen trekken; vlak ernaast wel.</li>
     *   <li>In de zone van A mag geen kern, ook niet als die geen stroom heeft; naast B (zonder zone) wel.</li>
     *   <li>Een toren of bunker van Biebia's hoort bij zijn eigen kern (ook gehackt), ook onder een oude zone van een ander:
     *       daarin mag geen kern en geen nieuwe zone, vlak ernaast wel; en duikt hij op onder de zone van een ander, dan
     *       gaan de kubussen die hem raken weg.</li>
     * </ul>
     * Met het bereik even klein (ImtTechGameTests.withReach), zodat de kernen van andere tests niet meetellen. Dat gebeurt
     * in één tick, dus de andere test in deze batch merkt daar niets van.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones_reach")
    public static void cores_stand_close_and_the_zone_is_the_reach(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(12, 3, 4), "reach-owner");
        ServerPlayer neighbour = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(14, 3, 4), "reach-neighbour");
        BlockPos aPos = new BlockPos(10, 3, 10);
        BlockPos bPos = new BlockPos(16, 3, 10);
        SecurityCoreBlockEntity a = ImtTechGameTests.placeCore(helper, aPos, owner);
        SecurityCoreBlockEntity b = ImtTechGameTests.placeCore(helper, bPos, neighbour);
        a.setZoneBoxes(List.of(box(helper, new BlockPos(6, 2, 6), new BlockPos(13, 8, 14))));
        // Een kern meldt zich pas een tick na het neerzetten aan.
        helper.runAfterDelay(2, () -> {
            ImtTechGameTests.withReach(12, () -> {
                BlockPos inZone = helper.absolutePos(new BlockPos(13, 3, 10)); // 3 blokken van B, maar in de zone van A
                check(SecurityCores.coreAt(level, inZone) == a && SecurityCores.ownedBy(level, a, inZone)
                        && !SecurityCores.ownedBy(level, b, inZone), "Een plek in de zone van A hoort niet bij A");
                BlockPos outside = helper.absolutePos(new BlockPos(10, 3, 16)); // naast A, buiten zijn zone
                check(SecurityCores.coreAt(level, outside) == b && !SecurityCores.inArea(level, a.getBlockPos(), outside)
                        && !a.area().contains(Vec3.atCenterOf(outside)) && a.area().contains(Vec3.atCenterOf(inZone)),
                        "Een plek naast A buiten zijn zone zou bij B moeten horen (de kern zonder zone)");
                check(a.zoneBoxBlocked(box(helper, new BlockPos(14, 2, 8), new BlockPos(18, 6, 12))),
                        "A mocht zijn zone om de kern van B heen trekken");
                check(!a.zoneBoxBlocked(box(helper, new BlockPos(14, 2, 13), new BlockPos(18, 6, 16))),
                        "Een kubus van A vlak naast B zou moeten mogen");
                return null;
            });
            ZoneData.get(level).setPowered(GlobalPos.of(level.dimension(), a.getBlockPos()), false);
            check(SecurityCores.placementProblem(level, helper.absolutePos(new BlockPos(8, 3, 8))) != null,
                    "Een kern in de zone van A (zonder stroom) zou niet mogen");
            check(SecurityCores.placementProblem(level, helper.absolutePos(new BlockPos(18, 3, 13))) == null,
                    "Een kern vlak naast B (zonder zone) zou moeten mogen");
            // B staat nu (voor de test) in een gebouw van Biebia's: de stukken van x 14 tot 18 en z 8 tot 12 (een gehackte
            // toren: hij heeft een eigenaar). A had daar al een kubus liggen, van voor het gebouw bekend was.
            ZoneBox oldBox = box(helper, new BlockPos(14, 2, 11), new BlockPos(15, 4, 12));
            a.setZoneBoxes(List.of(box(helper, new BlockPos(6, 2, 6), new BlockPos(13, 8, 14)), oldBox));
            SecurityCores.pretendBuildingForTests(level, b.getBlockPos(),
                    List.of(box(helper, new BlockPos(14, 2, 8), new BlockPos(18, 6, 12))));
            try {
                BlockPos building = helper.absolutePos(new BlockPos(14, 3, 11)); // in het gebouw, en in de oude kubus van A
                check(SecurityCores.coreAt(level, building) == b && SecurityCores.ownedBy(level, b, building)
                        && !SecurityCores.ownedBy(level, a, building),
                        "Een gebouw van Biebia's zou bij zijn eigen kern moeten horen, ook onder de zone van een ander");
                check(SecurityCores.placementProblem(level, helper.absolutePos(new BlockPos(17, 3, 9))) != null,
                        "Een kern in een gebouw van Biebia's zou niet mogen");
                check(SecurityCores.placementProblem(level, helper.absolutePos(new BlockPos(18, 3, 13))) == null,
                        "Vlak naast een gebouw van Biebia's zou een kern moeten mogen");
                check(a.zoneBoxBlocked(box(helper, new BlockPos(17, 2, 12), new BlockPos(18, 4, 13))),
                        "Een nieuwe kubus over een gebouw van Biebia's zou niet mogen");
                check(!a.zoneBoxBlocked(box(helper, new BlockPos(16, 2, 13), new BlockPos(17, 4, 14))),
                        "Een kubus vlak naast een gebouw van Biebia's zou moeten mogen");
                // Het gebouw maakt zich vrij: de oude kubus van A eroverheen gaat weg, de rest blijft.
                SecurityCores.freeBuilding(level, b.getBlockPos());
                check(a.zoneBoxes().size() == 1 && !a.zoneBoxes().contains(oldBox),
                        "Het gebouw zou de kubus van A die erover lag, weg moeten halen: " + a.zoneBoxes());
            } finally {
                SecurityCores.pretendBuildingForTests(level, b.getBlockPos(), null);
            }
            // Opruimen.
            helper.setBlock(bPos, Blocks.AIR);
            helper.setBlock(aPos, Blocks.AIR);
            helper.succeed();
        });
    }

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    // ================================================================ Stap 4: alleen frags komen erdoor

    /**
     * Een explosie zonder TNT of satelliet (zoals een creeper) naast de zone: de aarde erbuiten vliegt
     * weg, de aarde in de zone blijft.
     * Stak de eigenaar hem zelf aan, dan gaat zijn eigen zone wel kapot (je eigen TNT in je eigen basis).
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones")
    public static void zone_stops_explosions(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 3, 18), "zone-owner");
        SecurityCoreBlockEntity core = zoneCore(helper, owner);
        for (int x = 10; x <= 15; x++) {
            helper.setBlock(new BlockPos(x, 3, 8), Blocks.DIRT);
        }
        Vec3 blast = helper.absoluteVec(new Vec3(13.5, 3.5, 8.5));
        level.explode(null, blast.x, blast.y, blast.z, 3.0f, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        helper.assertBlockNotPresent(Blocks.DIRT, new BlockPos(14, 3, 8));
        helper.assertBlockPresent(Blocks.DIRT, new BlockPos(12, 3, 8));
        helper.assertBlockPresent(Blocks.DIRT, new BlockPos(11, 3, 8));
        // Nu door de eigenaar zelf.
        level.explode(owner, blast.x, blast.y, blast.z, 3.0f, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        helper.assertBlockNotPresent(Blocks.DIRT, new BlockPos(12, 3, 8));
        finish(helper, core);
    }

    /**
     * Vuur brandt geen blokken van een zone weg (FireBlockMixin): een vuur op een plank in de zone en
     * een op een plank erbuiten branden 300 keer; de plank erbuiten is weg, die in de zone niet. Lava
     * steekt in de zone ook niets aan.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones")
    public static void zone_stops_fire_and_lava(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 3, 18), "zone-owner");
        SecurityCoreBlockEntity core = zoneCore(helper, owner);
        BlockPos inside = new BlockPos(8, 3, 8);
        BlockPos outside = new BlockPos(18, 3, 18);
        helper.setBlock(inside, Blocks.OAK_PLANKS);
        helper.setBlock(outside, Blocks.OAK_PLANKS);
        // De testwereld zet vuur standaard stil (doFireTick uit); alleen voor deze lus even aan.
        var fireTick = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOFIRETICK);
        boolean wasOn = fireTick.get();
        fireTick.set(true, level.getServer());
        try {
            for (int i = 0; i < 300; i++) {
                for (BlockPos planks : new BlockPos[] {inside, outside}) {
                    BlockPos fire = helper.absolutePos(planks.above());
                    if (!level.getBlockState(helper.absolutePos(planks)).is(Blocks.OAK_PLANKS)) {
                        continue;
                    }
                    if (!level.getBlockState(fire).is(Blocks.FIRE)) {
                        level.setBlock(fire, Blocks.FIRE.defaultBlockState(), 2);
                    }
                    level.getBlockState(fire).tick(level, fire, level.random);
                }
            }
        } finally {
            fireTick.set(wasOn, level.getServer());
        }
        helper.setBlock(inside.above(), Blocks.AIR);
        helper.setBlock(outside.above(), Blocks.AIR);
        helper.assertBlockNotPresent(Blocks.OAK_PLANKS, outside);
        helper.assertBlockPresent(Blocks.OAK_PLANKS, inside);
        // Lava die vuur zou maken: in de zone niet, erbuiten wel.
        BlockPos lavaInside = helper.absolutePos(new BlockPos(9, 4, 8));
        BlockPos lavaOutside = helper.absolutePos(new BlockPos(19, 4, 18));
        if (net.neoforged.neoforge.event.EventHooks.fireFluidPlaceBlockEvent(level, lavaInside.west(), lavaInside,
                Blocks.FIRE.defaultBlockState()).is(Blocks.FIRE)) {
            throw new GameTestAssertException("Lava stak in de zone iets aan");
        }
        if (!net.neoforged.neoforge.event.EventHooks.fireFluidPlaceBlockEvent(level, lavaOutside.west(), lavaOutside,
                Blocks.FIRE.defaultBlockState()).is(Blocks.FIRE)) {
            throw new GameTestAssertException("Lava buiten de zone zou wel iets moeten aansteken");
        }
        finish(helper, core);
    }

    /**
     * Een zuiger buiten de zone duwt geen blok de zone in (of erdoor); een zuiger erbuiten, zonder
     * zone, duwt gewoon.
     */
    @GameTest(template = ARENA, timeoutTicks = 60, batch = "zones")
    public static void zone_stops_pistons(GameTestHelper helper) {
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 3, 18), "zone-owner");
        SecurityCoreBlockEntity core = zoneCore(helper, owner);
        net.minecraft.world.level.block.state.BlockState piston = Blocks.PISTON.defaultBlockState()
                .setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING, Direction.WEST);
        helper.setBlock(new BlockPos(12, 3, 8), Blocks.STONE);
        helper.setBlock(new BlockPos(13, 3, 8), piston);
        helper.setBlock(new BlockPos(17, 3, 16), Blocks.STONE);
        helper.setBlock(new BlockPos(18, 3, 16), piston);
        helper.setBlock(new BlockPos(13, 4, 8), Blocks.REDSTONE_BLOCK);
        helper.setBlock(new BlockPos(18, 4, 16), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(8, () -> {
            helper.assertBlockPresent(Blocks.STONE, new BlockPos(16, 3, 16)); // buiten de zone: geduwd
            helper.assertBlockPresent(Blocks.STONE, new BlockPos(12, 3, 8));  // de zone: niet
            helper.assertBlockNotPresent(Blocks.STONE, new BlockPos(11, 3, 8));
            finish(helper, core);
        });
    }

    /**
     * Monsters (hier een enderman) mogen in en vlak bij een zone geen blokken pakken of breken; ver
     * ervandaan wel (zoals altijd in Minecraft).
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones")
    public static void zone_stops_mob_griefing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 3, 18), "zone-owner");
        SecurityCoreBlockEntity core = zoneCore(helper, owner);
        var near = helper.spawn(net.minecraft.world.entity.EntityType.ENDERMAN, new BlockPos(13, 3, 8));
        var far = helper.spawn(net.minecraft.world.entity.EntityType.ENDERMAN, new BlockPos(21, 3, 21));
        near.setNoAi(true);
        far.setNoAi(true);
        boolean griefing = level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING);
        if (net.neoforged.neoforge.event.EventHooks.canEntityGrief(level, near)) {
            throw new GameTestAssertException("Een enderman vlak bij de zone zou geen blokken mogen pakken");
        }
        if (griefing && !net.neoforged.neoforge.event.EventHooks.canEntityGrief(level, far)) {
            throw new GameTestAssertException("Een enderman ver van de zone zou wel blokken mogen pakken");
        }
        near.discard();
        far.discard();
        finish(helper, core);
    }

    /**
     * Jouw wens (9 oktober): TNT en de satelliet komen ook door een zone, maar TNT doet heel weinig. TNT
     * van een vreemde breekt in de zone alleen een plank vlakbij; de stenen muur krijgt barsten en
     * breekt pas na drie TNT op dezelfde plek. Een raket van de satelliet doet meer: na twee is de steen weg.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones")
    public static void zone_tnt_and_satellite_do_a_little(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 3, 20), "zone-owner");
        ServerPlayer outsider = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(18, 3, 20), "zone-outsider");
        SecurityCoreBlockEntity core = zoneCore(helper, owner);
        RemoteFragGameTests.wall(helper, 8, Blocks.STONE);
        BlockPos stone = new BlockPos(8, 3, 8);
        BlockPos planks = new BlockPos(9, 4, 8);
        helper.setBlock(planks, Blocks.OAK_PLANKS);
        Vec3 at = helper.absoluteVec(new Vec3(9.5, 3.5, 8.5));
        for (int i = 1; i <= 3; i++) {
            net.minecraft.world.entity.item.PrimedTnt tnt = new net.minecraft.world.entity.item.PrimedTnt(level, at.x, at.y, at.z, outsider);
            level.explode(tnt, at.x, at.y, at.z, 4.0f, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
            if (i == 1) {
                helper.assertBlockNotPresent(Blocks.OAK_PLANKS, planks);
                helper.assertBlockPresent(Blocks.STONE, stone);
                if (com.senne.imttech.breach.Cracks.damage(level, helper.absolutePos(stone)) <= 0) {
                    throw new GameTestAssertException("Na één TNT zou de steen barsten moeten hebben");
                }
            } else if (i == 2) {
                helper.assertBlockPresent(Blocks.STONE, stone);
            }
        }
        helper.assertBlockNotPresent(Blocks.STONE, stone);
        if (!DatacenterGameTests.logged(core, EventLog.Type.ALARM, "TNT blast at")) {
            throw new GameTestAssertException("Het logboek zegt niets over de TNT");
        }
        // De satelliet: twee raketten tegen een ander stuk muur (ver genoeg van de TNT, zonder barsten).
        BlockPos high = new BlockPos(8, 5, 6);
        Vec3 sky = helper.absoluteVec(new Vec3(9.5, 5.5, 6.5));
        Runnable rocket = () -> level.explode(outsider, sky.x, sky.y, sky.z, 5.0f, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        com.senne.imttech.security.zone.Zones.satelliteExplosion(rocket);
        helper.assertBlockPresent(Blocks.STONE, high);
        com.senne.imttech.security.zone.Zones.satelliteExplosion(rocket);
        helper.assertBlockNotPresent(Blocks.STONE, high);
        finish(helper, core);
    }

    // ================================================================ Hoofdstuk 116: de opening, de grot erbij, geen lag

    /** Het gat in de oostmuur van de bunker (zie {@link #buildBunkerWithCave}). */
    private static final BlockPos BUNKER_HOLE = new BlockPos(7, 4, 4);
    /** De kern in de bunker (zijn generator zit in de vloer). */
    private static final BlockPos CAVE_CORE = new BlockPos(2, 4, 2);

    /**
     * Een bunker van stenen bakstenen (1,3,1 tot 7,8,7: 100 blokken lucht binnen) met een gat in de oostmuur
     * ({@link #BUNKER_HOLE}), en daarachter door een gat in zijn westmuur een "grot" van natuursteen (8,3,0 tot 21,11,15:
     * 1176 blokken lucht binnen). Samen 1278 blokken: met een kamergrens van 400 is dat een grot. Alles zweeft een blok
     * boven de vloer van de arena (die ligt op y = 1 en is van gepolijst andesiet: dat telt als gebouw, en dan zou de doos
     * om de bunker de hele vloer meenemen).
     */
    private static void buildBunkerWithCave(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(8, 3, 0), new BlockPos(21, 11, 15))) {
            boolean shell = pos.getX() == 8 || pos.getX() == 21 || pos.getY() == 3 || pos.getY() == 11 || pos.getZ() == 0 || pos.getZ() == 15;
            helper.setBlock(pos.immutable(), shell ? Blocks.STONE : Blocks.AIR);
        }
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(1, 3, 1), new BlockPos(7, 8, 7))) {
            boolean shell = pos.getX() == 1 || pos.getX() == 7 || pos.getY() == 3 || pos.getY() == 8 || pos.getZ() == 1 || pos.getZ() == 7;
            helper.setBlock(pos.immutable(), shell ? Blocks.STONE_BRICKS : Blocks.AIR);
        }
        helper.setBlock(BUNKER_HOLE, Blocks.AIR);
        helper.setBlock(BUNKER_HOLE.east(), Blocks.AIR);
    }

    /** Ruim om de arena heen: zo ver mag de scan in deze tests (de bunker en de grot liggen er ver binnen). */
    private static ZoneBox arenaLimit(GameTestHelper helper) {
        return box(helper, new BlockPos(-2, 0, -2), new BlockPos(25, 15, 25));
    }

    /**
     * Jouw wens (hoofdstuk 116): "ik wil dat je een ping krijgt van waar die autoscan dat ziet" en "de 'er is een cave dus
     * autoscan werkt niet' moet je kunnen overriden ... als dit lag zou veroorzaken door dat het een giga cave is mag het
     * toch niet". Een bunker met een gat naar een grot: de gewone scan (kamergrens 400) zegt "open to a cave", biedt aan
     * de grot erbij te nemen en wijst precies het gat in de bunkermuur aan. Met de grot erbij (grens 2000) lukt het en
     * dekken de kubussen de grot. Met een grens van 1000 is de grot te groot (een "giga cave"): dat mag niet.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones")
    public static void autoscan_points_at_the_hole_into_a_cave(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        buildBunkerWithCave(helper);
        ZoneBox limit = arenaLimit(helper);
        // Midden in de kamer (geen gebouwd blok ernaast, dus geen doos om het gebouw als vervanging).
        BlockPos start = helper.absolutePos(new BlockPos(4, 5, 4));
        com.senne.imttech.security.zone.ZoneScan.Result first = com.senne.imttech.security.zone.ZoneScan.scan(level, start, limit,
                48, 400, 400, 0);
        if (first.ok() || !"Include cave".equals(first.offer()) || first.marks().isEmpty()) {
            throw new GameTestAssertException("De bunker loopt door in een grot: de scan zou 'open to a cave' moeten zeggen: " + first);
        }
        BlockPos ping = first.marks().getFirst().pos();
        if (!ping.equals(helper.absolutePos(BUNKER_HOLE)) || first.marks().getFirst().kind() != com.senne.imttech.security.zone.ZoneScan.Kind.CAVE) {
            throw new GameTestAssertException("De ping zou op het gat " + helper.absolutePos(BUNKER_HOLE) + " moeten staan, niet " + first.marks());
        }
        // "Include cave": dezelfde scan met een grens van 2000.
        com.senne.imttech.security.zone.ZoneScan.Result cave = com.senne.imttech.security.zone.ZoneScan.scan(level, start, limit,
                48, 400, 2000, 0);
        if (!cave.ok() || !cave.enclosed() || !cave.cave() || cave.cells() != 1278) {
            throw new GameTestAssertException("Met de grot erbij zou de scan 1278 blokken moeten vinden: " + cave);
        }
        for (BlockPos inCave : new BlockPos[] {new BlockPos(9, 4, 1), new BlockPos(20, 10, 14), new BlockPos(15, 7, 8), new BlockPos(21, 11, 15)}) {
            if (!ZoneShape.inAny(cave.boxes(), helper.absolutePos(inCave))) {
                throw new GameTestAssertException("De grot op " + inCave + " zit niet in de kubussen: " + cave.boxes());
            }
        }
        // Een giga cave (meer dan de grens van 1000): mag niet, met de ping nog steeds op het gat.
        com.senne.imttech.security.zone.ZoneScan.Result giant = com.senne.imttech.security.zone.ZoneScan.scan(level, start, limit,
                48, 400, 1000, 0);
        if (giant.ok() || giant.offer() != null || giant.problem() == null || !giant.problem().contains("too big")
                || giant.marks().isEmpty() || !giant.marks().getFirst().pos().equals(helper.absolutePos(BUNKER_HOLE))) {
            throw new GameTestAssertException("Een grot boven de grens zou 'too big' moeten zijn, met de ping op het gat: " + giant);
        }
        // Het gat dicht: dan is het gewoon een dichte bunker van 100 blokken.
        helper.setBlock(BUNKER_HOLE, Blocks.STONE_BRICKS);
        com.senne.imttech.security.zone.ZoneScan.Result closed = com.senne.imttech.security.zone.ZoneScan.scan(level, start, limit,
                48, 400, 400, 0);
        if (!closed.ok() || !closed.enclosed() || closed.cave() || closed.cells() != 100 || !closed.marks().isEmpty()) {
            throw new GameTestAssertException("Met het gat dicht is het een gewone bunker van 100 blokken: " + closed);
        }
        helper.succeed();
    }

    /**
     * Hoofdstuk 116: een huisje met een deuropening naar de open lucht (een arena zonder dak). De scan vanaf het midden
     * van de kamer (geen gebouwd blok ernaast) zegt "open to the outside" met een rode ping in de deuropening. Vanaf de
     * vloer (een gebouwd blok ernaast) wordt het zoals altijd een doos om het huisje, met dezelfde ping erbij. Het huisje
     * staat op natuursteen, zodat de vloer van de arena (gepolijst andesiet, dat telt als gebouw) er niet aan vastzit.
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones", skyAccess = true)
    public static void autoscan_shows_the_door_to_the_open_sky(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(10, 2, 10))) {
            helper.setBlock(pos.immutable(), Blocks.STONE);
        }
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(2, 3, 2), new BlockPos(8, 8, 8))) {
            boolean shell = pos.getX() == 2 || pos.getX() == 8 || pos.getY() == 3 || pos.getY() == 8 || pos.getZ() == 2 || pos.getZ() == 8;
            helper.setBlock(pos.immutable(), shell ? Blocks.OAK_PLANKS : Blocks.AIR);
        }
        BlockPos door = new BlockPos(8, 4, 5);
        helper.setBlock(door, Blocks.AIR);
        helper.setBlock(door.above(), Blocks.AIR);
        ZoneBox limit = arenaLimit(helper);
        com.senne.imttech.security.zone.ZoneScan.Result middle = com.senne.imttech.security.zone.ZoneScan.scan(level,
                helper.absolutePos(new BlockPos(5, 5, 5)), limit, 48);
        // De ping staat in de deuropening (de bovenste helft: die ligt vanuit het midden het dichtst bij).
        BlockPos pinged = middle.marks().isEmpty() ? null : middle.marks().getFirst().pos();
        if (middle.ok() || middle.offer() != null || middle.marks().size() != 1
                || middle.marks().getFirst().kind() != com.senne.imttech.security.zone.ZoneScan.Kind.OUTSIDE
                || !helper.absolutePos(door).equals(pinged) && !helper.absolutePos(door.above()).equals(pinged)) {
            throw new GameTestAssertException("Vanuit het midden: 'open to the outside' met de ping in de deur " + helper.absolutePos(door)
                    + " verwacht: " + middle);
        }
        com.senne.imttech.security.zone.ZoneScan.Result floor = com.senne.imttech.security.zone.ZoneScan.scan(level,
                helper.absolutePos(new BlockPos(5, 4, 5)), limit, 48);
        // De marge uit de config (hoofdstuk 117: standaard 10, was 3), niet verder dan de grens van de scan.
        int m = com.senne.imttech.security.zone.ZoneScan.margin();
        ZoneBox expected = box(helper, new BlockPos(2 - m, 3 - m, 2 - m), new BlockPos(8 + m, 8 + m, 8 + m)).clamp(limit.min(), limit.max());
        if (!floor.ok() || floor.enclosed() || floor.boxes().size() != 1 || !floor.boxes().getFirst().equals(expected)
                || floor.marks().isEmpty() || floor.headline() == null || floor.note() == null) {
            throw new GameTestAssertException("Vanaf de vloer: een doos om het huisje (" + expected + ") met de ping erbij verwacht: " + floor);
        }
        helper.succeed();
    }

    /**
     * Hoofdstuk 116, zoals jij het doet: in de app Zone op de kern de knop Autoscan (je staat op de vloer, dus je krijgt
     * meteen een doos om de bunker, met de ping en het aanbod erbij), dan "Include cave", dan Undo. En met de Zone Marker:
     * sluipen + rechtsklik midden in de kamer (het aanbod), en een tijdje later opnieuw vlak bij de ping (de grot erbij).
     * De kamergrens staat in elke stap even op 1000 (zo is de grot van 1277 blokken een grot), alleen binnen die stap,
     * zodat geen andere test die grens ziet.
     */
    @GameTest(template = ARENA, timeoutTicks = 120, batch = "zones")
    public static void autoscan_cave_on_the_desktop_and_with_the_marker(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        buildBunkerWithCave(helper);
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(4, 4, 4), "cave-owner");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, CAVE_CORE, owner);
        BlockPos corePos = helper.absolutePos(CAVE_CORE);
        // Een plek in de grot verder van de bunker (oostmuur op x = 7) dan de marge van de doos eromheen (hoofdstuk 117:
        // standaard 10 blokken, was 3): die ligt pas in de zone als de grot erbij komt.
        BlockPos inCave = helper.absolutePos(new BlockPos(Math.min(20, 7 + com.senne.imttech.security.zone.ZoneScan.margin() + 1), 7, 8));
        withRoomMax(1000, () -> {
            ZoneApp.Result said = ZoneApp.handle(owner, core, "zone_scan", new CompoundTag(), false);
            if (core.zoneBoxes().isEmpty() || core.zone().contains(inCave)
                    || com.senne.imttech.security.zone.ZoneScanReports.offer(owner, core) == null) {
                throw new GameTestAssertException("Autoscan op de vloer: een doos om de bunker, nog niet de grot, en het aanbod verwacht: "
                        + core.zoneBoxes() + " (de app zei: " + said.text() + ")");
            }
            CompoundTag snapshot = ZoneApp.snapshot(level, core, owner, false);
            if (!"Include cave".equals(snapshot.getCompound("scan").getString("offer"))
                    || snapshot.getCompound("scan").getList("marks", 11).isEmpty() || !snapshot.getBoolean("undo")) {
                throw new GameTestAssertException("De app krijgt het aanbod, de ping en Undo niet mee: " + snapshot);
            }
        });
        helper.runAfterDelay(15, () -> {
            List<ZoneBox> building = List.copyOf(core.zoneBoxes());
            withRoomMax(1000, () -> {
                CompoundTag cave = new CompoundTag();
                cave.putBoolean("cave", true);
                // Via de desktop zelf, zoals de knop het stuurt.
                com.senne.imttech.security.os.SecurityOs.open(owner, corePos);
                com.senne.imttech.security.os.SecurityOs.handleAction(owner, new com.senne.imttech.network.OsActionPayload(corePos, "zone_scan", cave));
                if (!core.zone().contains(inCave) || com.senne.imttech.security.zone.ZoneScanReports.offer(owner, core) != null) {
                    throw new GameTestAssertException("'Include cave' zette de grot niet in de zone (of het aanbod bleef staan): " + core.zoneBoxes());
                }
                // Undo: terug naar alleen de doos om de bunker.
                ZoneApp.Result undone = ZoneApp.handle(owner, core, "zone_undo", new CompoundTag(), false);
                if (!core.zoneBoxes().equals(building)) {
                    throw new GameTestAssertException("Undo zette de zone niet terug: " + core.zoneBoxes() + " in plaats van " + building
                            + " (de app zei: " + undone.text() + ")");
                }
            });
            helper.runAfterDelay(15, () -> {
                // Met de Zone Marker: midden in de kamer (geen gebouwd blok ernaast) eerst alleen het aanbod.
                core.setZoneBoxes(List.of());
                BlockPos inRoom = helper.absolutePos(new BlockPos(5, 5, 5));
                withRoomMax(1000, () -> {
                    ZoneMarkerItem.autoscan(level, owner, inRoom, null);
                    if (!core.zoneBoxes().isEmpty() || com.senne.imttech.security.zone.ZoneScanReports.offer(owner, core) == null) {
                        throw new GameTestAssertException("De marker zou eerst alleen 'open to a cave' moeten zeggen: " + core.zoneBoxes());
                    }
                    // Meteen nog eens (een ingehouden knop): dat telt niet als "ja".
                    ZoneMarkerItem.autoscan(level, owner, inRoom.east(), null);
                    if (!core.zoneBoxes().isEmpty()) {
                        throw new GameTestAssertException("Een tweede klik in dezelfde tik nam de grot al mee");
                    }
                });
                helper.runAfterDelay(30, () -> {
                    // Een nieuwe klik vlak bij de ping (het gat zit 2 blokken verderop): de grot erbij.
                    withRoomMax(1000, () -> ZoneMarkerItem.autoscan(level, owner, inRoom.east(), null));
                    if (core.zone() == null || !core.zone().contains(inCave)) {
                        throw new GameTestAssertException("Sluipen + rechtsklik bij de ping nam de grot niet mee: " + core.zoneBoxes());
                    }
                    finish(helper, core);
                });
            });
        });
    }

    /** Doet {@code work} met de kamergrens van de Autoscan even op {@code max}, en zet hem daarna terug (ook bij een fout). */
    private static void withRoomMax(float max, Runnable work) {
        float was = ImtConfig.Security.ZONE_SCAN_MAX;
        try {
            ImtConfig.Security.ZONE_SCAN_MAX = max;
            work.run();
        } finally {
            ImtConfig.Security.ZONE_SCAN_MAX = was;
        }
    }

    /**
     * Hoofdstuk 116 ("als dit lag zou veroorzaken ... mag het toch niet"): de scan laadt nooit een stuk wereld. Een scan
     * ver weg, waar niets geladen is, zegt dat het niet geladen is, en dat stuk is daarna nog steeds niet geladen. En een
     * gang die in een geladen stuk begint en tot aan een stuk loopt dat niet geladen is: het vullen stopt daar ("not
     * loaded"), en dat buurstuk is daarna nog steeds niet geladen.
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "zones")
    public static void autoscan_never_loads_the_world(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos far = helper.absolutePos(new BlockPos(4, 3, 4)).offset(250_000, 0, 250_000);
        com.senne.imttech.security.zone.ZoneScan.Result result = com.senne.imttech.security.zone.ZoneScan.scan(level, far,
                ZoneBox.of(far.offset(-20, -3, -20), far.offset(20, 20, 20)), 48);
        if (result.ok() || result.problem() == null || !result.problem().contains("not loaded")) {
            throw new GameTestAssertException("Een scan ver weg zou 'not loaded' moeten zeggen: " + result);
        }
        if (level.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) != null) {
            throw new GameTestAssertException("De scan laadde een stuk wereld op " + far);
        }
        // Een stuk wereld nog verder weg laden we zelf (alleen dat ene stuk wordt helemaal klaar), met een gang van steen
        // die aan de oostkant open is, tegen het buurstuk aan dat niet geladen is.
        BlockPos corner = helper.absolutePos(new BlockPos(4, 6, 4)).offset(300_000, 0, 300_000);
        int cx = corner.getX() >> 4;
        int cz = corner.getZ() >> 4;
        level.getChunk(cx, cz);
        if (level.getChunkSource().getChunkNow(cx + 1, cz) != null) {
            helper.succeed(); // het buurstuk was er toch al (dan valt hier niets te bewijzen)
            return;
        }
        int x0 = cx << 4;
        int z = (cz << 4) + 8;
        int y = corner.getY();
        net.minecraft.world.level.block.state.BlockState stone = Blocks.STONE.defaultBlockState();
        net.minecraft.world.level.block.state.BlockState air = Blocks.AIR.defaultBlockState();
        int quiet = net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE;
        for (int x = x0 + 3; x <= x0 + 15; x++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    boolean inside = dy == 0 && dz == 0 && x > x0 + 3;
                    level.setBlock(new BlockPos(x, y + dy, z + dz), inside ? air : stone, quiet);
                }
            }
        }
        BlockPos start = new BlockPos(x0 + 4, y, z);
        com.senne.imttech.security.zone.ZoneScan.Result corridor = com.senne.imttech.security.zone.ZoneScan.scan(level, start,
                ZoneBox.of(start.offset(-20, -10, -20), start.offset(30, 10, 20)), 48);
        if (corridor.ok() || corridor.problem() == null || !corridor.problem().contains("not loaded")) {
            throw new GameTestAssertException("Een gang tot een stuk dat niet geladen is, zou 'not loaded' moeten zeggen: " + corridor);
        }
        if (level.getChunkSource().getChunkNow(cx + 1, cz) != null) {
            throw new GameTestAssertException("De scan laadde het buurstuk van de gang");
        }
        helper.succeed();
    }

    /**
     * Hoofdstuk 116: een grillige "grot" van zo'n 150.000 blokken (bolletjes langs een kronkelpad, steeds hetzelfde)
     * wordt hooguit 48 kubussen die elk blok dekken, en dat gaat snel (ruim onder de seconde; vroeger kon het
     * samenvoegen van duizenden kubussen minuten duren).
     */
    @GameTest(template = ARENA, timeoutTicks = 20, batch = "zones")
    public static void zone_boxes_stay_quick_for_a_big_cave(GameTestHelper helper) {
        java.util.Random random = new java.util.Random(116);
        it.unimi.dsi.fastutil.longs.LongOpenHashSet cells = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        double x = 0;
        double y = 0;
        double z = 0;
        while (cells.size() < 150_000) {
            x += random.nextGaussian() * 4;
            y = Math.max(-40, Math.min(40, y + random.nextGaussian() * 2));
            z += random.nextGaussian() * 4;
            int r = 3 + random.nextInt(5);
            for (int dx = -r; dx <= r; dx++) {
                for (int dy = -r; dy <= r; dy++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (dx * dx + dy * dy + dz * dz <= r * r) {
                            cells.add(BlockPos.asLong((int) x + dx, (int) y + dy, (int) z + dz));
                        }
                    }
                }
            }
        }
        long started = System.nanoTime();
        List<ZoneBox> boxes = com.senne.imttech.security.zone.ZoneScan.boxes(cells, 48);
        long millis = (System.nanoTime() - started) / 1_000_000;
        if (boxes.size() > 48) {
            throw new GameTestAssertException("Te veel kubussen: " + boxes.size());
        }
        for (long cell : cells) {
            if (!ZoneShape.inAny(boxes, BlockPos.of(cell))) {
                throw new GameTestAssertException("Een blok van de grot valt buiten de kubussen: " + BlockPos.of(cell));
            }
        }
        if (millis > 1000) {
            throw new GameTestAssertException("Kubussen maken duurde " + millis + " ms voor " + cells.size() + " blokken");
        }
        helper.succeed();
    }

    // ================================================================ Hoofdstuk 120: de zone blijft geladen

    private static long chunk(int x, int z) {
        return net.minecraft.world.level.ChunkPos.asLong(x, z);
    }

    /** De stukken wereld als "x,z", op volgorde (voor een foutmelding die je kunt lezen). */
    private static String chunkNames(java.util.Collection<Long> chunks) {
        List<String> names = new ArrayList<>();
        for (long chunk : chunks) {
            names.add(net.minecraft.world.level.ChunkPos.getX(chunk) + "," + net.minecraft.world.level.ChunkPos.getZ(chunk));
        }
        names.sort(null);
        return names.toString();
    }

    private static java.util.Set<Long> chunkSet(long... chunks) {
        java.util.Set<Long> set = new java.util.HashSet<>();
        for (long chunk : chunks) {
            set.add(chunk);
        }
        return set;
    }

    /** Geeft {@code got} precies deze stukken wereld (elk één keer)? */
    private static void expectChunks(String what, it.unimi.dsi.fastutil.longs.LongList got, java.util.Set<Long> expected) {
        java.util.Set<Long> set = chunkSet(got.toLongArray());
        if (set.size() != got.size() || !set.equals(expected)) {
            throw new GameTestAssertException(what + ": verwachtte de stukken " + chunkNames(expected) + ", kreeg "
                    + chunkNames(got));
        }
    }

    /** Staat er in de wereld een ticket van een "ticket controller" (in de testwereld alleen ZoneChunks) op dit stuk? */
    private static boolean ticketed(ServerLevel level, long chunk) {
        net.minecraft.world.level.ForcedChunksSavedData data = level.getDataStorage().get(
                net.minecraft.world.level.ForcedChunksSavedData.factory(), "chunks");
        if (data == null) {
            return false;
        }
        java.util.Map<?, it.unimi.dsi.fastutil.longs.LongSet> owners = data.getBlockForcedChunks().getChunks();
        for (it.unimi.dsi.fastutil.longs.LongSet chunks : owners.values()) {
            if (chunks.contains(chunk)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Hoofdstuk 120 (jouw wens: "zorg dat een zone ook chunkloaded is behalve de laatste range van 10 omdat dat toch geen
     * base is"): welke stukken wereld (chunks) van een zone geladen blijven. Alleen rekenen, zonder wereld:
     * <ul>
     *   <li>een basis van precies 2 x 2 stukken met 10 blokken rand eromheen: alleen die 4 (met de rand zouden het er 16
     *       zijn), het stuk van de kern eerst;</li>
     *   <li>met rand 0: alle 16;</li>
     *   <li>twee kubussen tegen elkaar: de naad ertussen blijft geladen (het vierkant mag over beide liggen);</li>
     *   <li>een smal kubusje (8 breed, te smal voor 10 blokken rand): zijn midden toch, ook als het met een hoek tegen de
     *       basis ligt;</li>
     *   <li>een zone van de oude Autoscan (3 blokken rand, van voor hoofdstuk 117): een hal, een gang en een generatorkamer
     *       houden alle drie hun stukken (de nalezing vond dat de generatorkamer eerst helemaal wegviel);</li>
     *   <li>een kern buiten zijn zone: zijn eigen stuk erbij, als eerste;</li>
     *   <li>een reuzenzone: hooguit het maximum, de stukken het dichtst bij de kern;</li>
     *   <li>geen kubussen: niets.</li>
     * </ul>
     */
    @GameTest(template = ARENA, timeoutTicks = 40, batch = "zones")
    public static void zone_chunks_leave_out_the_outer_margin(GameTestHelper helper) {
        // De basis: x en z van 0 tot en met 31 (de stukken 0 en 1), met de 10 blokken rand van de Autoscan eromheen.
        ZoneBox base = ZoneBox.of(new BlockPos(-10, 50, -10), new BlockPos(41, 80, 41));
        BlockPos core = new BlockPos(5, 64, 5);
        java.util.Set<Long> four = chunkSet(chunk(0, 0), chunk(1, 0), chunk(0, 1), chunk(1, 1));
        it.unimi.dsi.fastutil.longs.LongList basis = ZoneChunks.wanted(List.of(base), core, 10, 256);
        expectChunks("Een basis van 2 x 2 stukken met 10 blokken rand", basis, four);
        if (basis.getLong(0) != chunk(0, 0)) {
            throw new GameTestAssertException("Het stuk van de kern hoort eerst: " + chunkNames(basis));
        }
        // Zonder rand: de hele zone, van stuk -1 tot en met 2 (in x en in z).
        int all = ZoneChunks.wanted(List.of(base), core, 0, 256).size();
        if (all != 16) {
            throw new GameTestAssertException("Zonder rand zou de hele zone (16 stukken) geladen blijven, niet " + all);
        }
        // Twee kubussen tegen elkaar (x 42 tot 93 sluit aan op 41): samen ligt x 0 tot 83 diep genoeg, dus de stukken 0
        // tot en met 5. Elke kubus apart had de naad (stuk 2, x 32 tot 47) laten vallen.
        ZoneBox next = ZoneBox.of(new BlockPos(42, 50, -10), new BlockPos(93, 80, 41));
        java.util.Set<Long> twelve = new java.util.HashSet<>();
        for (int x = 0; x <= 5; x++) {
            twelve.add(chunk(x, 0));
            twelve.add(chunk(x, 1));
        }
        expectChunks("Twee kubussen tegen elkaar", ZoneChunks.wanted(List.of(base, next), core, 10, 256), twelve);
        // Een los kubusje van 8 x 8 ver weg: te smal voor 10 blokken rand, maar zijn midden blijft geladen.
        ZoneBox post = ZoneBox.of(new BlockPos(200, 60, 0), new BlockPos(207, 70, 7));
        java.util.Set<Long> withPost = new java.util.HashSet<>(four);
        withPost.add(chunk(12, 0));
        expectChunks("Een basis en een los smal kubusje", ZoneChunks.wanted(List.of(base, post), core, 10, 256), withPost);
        // Hetzelfde kubusje met een hoek tegen de basis (42..49 raakt 41 schuin): ook zijn midden (stuk 2,2).
        ZoneBox corner = ZoneBox.of(new BlockPos(42, 60, 42), new BlockPos(49, 70, 49));
        java.util.Set<Long> withCorner = new java.util.HashSet<>(four);
        withCorner.add(chunk(2, 2));
        expectChunks("Een smal kubusje met een hoek tegen de basis", ZoneChunks.wanted(List.of(base, corner), core, 10, 256),
                withCorner);
        // Een zone van de oude Autoscan, elke kamer 3 blokken groter: een hal (0..19), een gang van 3 breed (x 20..79) en
        // een generatorkamer (x 80..89). Alle drie houden hun stukken: de hal 0, de gang 1 tot 4, de generatorkamer 5.
        List<ZoneBox> legacy = List.of(ZoneBox.of(new BlockPos(-3, 60, -3), new BlockPos(22, 70, 22)),
                ZoneBox.of(new BlockPos(17, 60, 5), new BlockPos(82, 70, 13)),
                ZoneBox.of(new BlockPos(77, 60, 1), new BlockPos(92, 70, 16)));
        expectChunks("Een zone van de oude Autoscan (3 blokken rand)", ZoneChunks.wanted(legacy, new BlockPos(10, 64, 10), 10, 256),
                chunkSet(chunk(0, 0), chunk(1, 0), chunk(2, 0), chunk(3, 0), chunk(4, 0), chunk(5, 0)));
        // De kern buiten zijn zone: zijn eigen stuk eerst, dan de basis.
        it.unimi.dsi.fastutil.longs.LongList outside = ZoneChunks.wanted(List.of(base), new BlockPos(300, 64, 300), 10, 256);
        java.util.Set<Long> withCore = new java.util.HashSet<>(four);
        withCore.add(chunk(18, 18));
        expectChunks("De kern buiten zijn zone", outside, withCore);
        if (outside.getLong(0) != chunk(18, 18)) {
            throw new GameTestAssertException("Het stuk van de kern hoort eerst, ook buiten de zone: " + chunkNames(outside));
        }
        // Een reuzenzone met een maximum van 20: precies 20 stukken, het stuk van de kern eerst, de rest er vlak omheen.
        ZoneBox huge = ZoneBox.of(new BlockPos(-500, 50, -500), new BlockPos(500, 80, 500));
        it.unimi.dsi.fastutil.longs.LongList capped = ZoneChunks.wanted(List.of(huge), new BlockPos(0, 64, 0), 10, 20);
        if (capped.size() != 20 || capped.getLong(0) != chunk(0, 0)) {
            throw new GameTestAssertException("Een reuzenzone met maximum 20 gaf " + capped.size() + " stukken: " + chunkNames(capped));
        }
        for (long c : capped) {
            if (Math.abs(net.minecraft.world.level.ChunkPos.getX(c)) > 2 || Math.abs(net.minecraft.world.level.ChunkPos.getZ(c)) > 2) {
                throw new GameTestAssertException("De 20 stukken horen het dichtst bij de kern te liggen: " + chunkNames(capped));
            }
        }
        if (!ZoneChunks.wanted(List.of(), core, 10, 256).isEmpty()) {
            throw new GameTestAssertException("Zonder kubussen hoort er niets geladen te blijven");
        }
        helper.succeed();
    }

    /**
     * Hoofdstuk 120: een zone ver van de kern (en van elke speler) blijft echt geladen en draait, met tickets die
     * Minecraft in de wereld bewaart; de rand van 10 blokken niet. Het net van de kern houdt NetworkKeeper dan ook geladen.
     * Staat zoneChunkLoading uit, of is de zone weg, dan laten we alles los. (In de tests staat de ronde van elke tick uit,
     * zie ZoneChunks.onServerTick: deze test roept ZoneChunks.syncNow zelf aan.)
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "zones")
    public static void a_zone_stays_loaded_without_anyone_near(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(4, 3, 4), "loaded-owner");
        ImtTechGameTests.placeCore(helper, CORE, owner);
        BlockPos corePos = helper.absolutePos(CORE);
        GlobalPos here = GlobalPos.of(level.dimension(), corePos);
        // Een basis van 2 x 2 stukken wereld, 320 blokken ten westen van deze test (de tests liggen in rijen van 8 naar het
        // oosten, dus daar staat geen arena), met de 10 blokken rand eromheen.
        int cx = (corePos.getX() - 320) >> 4;
        int cz = corePos.getZ() >> 4;
        ZoneBox far = ZoneBox.of(new BlockPos((cx << 4) - 10, corePos.getY() - 5, (cz << 4) - 10),
                new BlockPos((cx << 4) + 41, corePos.getY() + 10, (cz << 4) + 41));
        java.util.Set<Long> expected = chunkSet(chunk(corePos.getX() >> 4, corePos.getZ() >> 4),
                chunk(cx, cz), chunk(cx + 1, cz), chunk(cx, cz + 1), chunk(cx + 1, cz + 1));
        ZoneData data = ZoneData.get(level);
        boolean wasOn = ImtConfig.Security.ZONE_CHUNK_LOADING;
        data.setBoxes(here, List.of(far));
        ZoneChunks.syncNow(level, corePos);
        try {
            java.util.Set<Long> kept = chunkSet(ZoneChunks.kept(level, corePos));
            if (!kept.equals(expected)) {
                throw new GameTestAssertException("Geladen gehouden: " + chunkNames(kept) + ", verwachtte " + chunkNames(expected));
            }
            for (long c : expected) {
                if (!ticketed(level, c)) {
                    throw new GameTestAssertException("Geen ticket in de wereld op stuk " + chunkNames(List.of(c)));
                }
            }
            // Het stuk ten westen van de basis is alleen rand (10 blokken): dat krijgt geen ticket.
            if (ticketed(level, chunk(cx - 1, cz))) {
                throw new GameTestAssertException("Het stuk met alleen de rand van 10 blokken kreeg toch een ticket");
            }
            if (!com.senne.imttech.lan.NetworkKeeper.inUse(level).contains(corePos)) {
                throw new GameTestAssertException("Het net van een kern met een geladen zone hoort ook geladen te blijven");
            }
            if (!ZoneChunks.worthKeeping(data.zone(here))) {
                throw new GameTestAssertException("Na een herstart zou deze zone geladen moeten blijven");
            }
        } catch (RuntimeException failure) {
            data.setBoxes(here, List.of());
            ZoneChunks.syncNow(level, corePos);
            throw failure;
        }
        // Een paar ticks later: de stukken ver weg zijn er, en ze draaien (wezens en blokken tikken er), zonder speler.
        helper.runAfterDelay(3, () -> {
            try {
                var distance = level.getChunkSource().chunkMap.getDistanceManager();
                for (long c : expected) {
                    int x = net.minecraft.world.level.ChunkPos.getX(c);
                    int z = net.minecraft.world.level.ChunkPos.getZ(c);
                    if (level.getChunkSource().getChunkNow(x, z) == null || !distance.inEntityTickingRange(c)) {
                        throw new GameTestAssertException("Stuk " + x + "," + z + " is niet geladen of draait niet");
                    }
                }
                // De config uit: alles los. En weer aan: alles terug.
                ImtConfig.Security.ZONE_CHUNK_LOADING = false;
                ZoneChunks.syncNow(level, corePos);
                if (ZoneChunks.kept(level, corePos).length != 0 || ticketed(level, chunk(cx, cz))
                        || ZoneChunks.worthKeeping(data.zone(here))) {
                    throw new GameTestAssertException("Met zoneChunkLoading = false hoort er niets geladen te blijven");
                }
                ImtConfig.Security.ZONE_CHUNK_LOADING = true;
                ZoneChunks.syncNow(level, corePos);
                if (!chunkSet(ZoneChunks.kept(level, corePos)).equals(expected)) {
                    throw new GameTestAssertException("Met de config weer aan horen dezelfde stukken terug te komen");
                }
                // De zone weg: alles los, ook het net.
                data.setBoxes(here, List.of());
                ZoneChunks.syncNow(level, corePos);
                for (long c : expected) {
                    if (ticketed(level, c)) {
                        throw new GameTestAssertException("Zonder zone staat er nog een ticket op " + chunkNames(List.of(c)));
                    }
                }
                if (ZoneChunks.kept(level, corePos).length != 0
                        || com.senne.imttech.lan.NetworkKeeper.inUse(level).contains(corePos)) {
                    throw new GameTestAssertException("Zonder zone hoort de kern niets meer geladen te houden");
                }
                // Een zone waarvan de kern verdwenen is zonder afgebroken te worden (een gewist stuk wereld): die vergeten we,
                // net als Zones.activeAt (de nalezing vond dat ze anders elke paar seconden opnieuw laadde).
                BlockPos ghost = helper.absolutePos(new BlockPos(12, 3, 12));
                GlobalPos ghostKey = GlobalPos.of(level.dimension(), ghost);
                data.report(ghostKey, owner.getUUID(), owner.getScoreboardName(), List.of());
                data.setBoxes(ghostKey, List.of(ZoneBox.of(ghost.offset(-2, -1, -2), ghost.offset(2, 3, 2))));
                ZoneChunks.syncNow(level, ghost);
                if (data.zone(ghostKey) != null || ZoneChunks.kept(level, ghost).length != 0) {
                    data.forget(ghostKey);
                    throw new GameTestAssertException("Een zone zonder kern hoort vergeten te worden");
                }
            } finally {
                ImtConfig.Security.ZONE_CHUNK_LOADING = wasOn;
                data.setBoxes(here, List.of());
                ZoneChunks.syncNow(level, corePos);
            }
            helper.succeed();
        });
    }
}
