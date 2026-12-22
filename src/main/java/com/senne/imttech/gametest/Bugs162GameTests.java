package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.energy.PowerGrid;
import com.senne.imttech.logic.InputDeviceBlockEntity;
import com.senne.imttech.logic.LogicEvents;
import com.senne.imttech.network.RelayActionPayload;
import com.senne.imttech.redstone.ImtRedstone;
import com.senne.imttech.redstone.RelayBlock;
import com.senne.imttech.redstone.RelayBlockEntity;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.security.HackingLaptopBlockEntity;
import com.senne.imttech.security.PhoneItem;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.SecurityCores;
import com.senne.imttech.security.TowerHack;
import com.senne.imttech.security.net.DeviceKey;
import com.senne.imttech.security.net.Networks;
import com.senne.imttech.security.os.EventLog;
import com.senne.imttech.security.os.Phones;
import com.senne.imttech.security.os.SecurityOs;
import com.senne.imttech.security.zone.ZoneBox;
import com.senne.imttech.security.zone.ZoneMarkerItem;
import com.senne.imttech.training.Training;
import com.senne.imttech.turret.TurretBlock;
import com.senne.imttech.turret.TurretBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor de bugs van hoofdstuk 162 (jouw lijst van 27 november) die geen eigen plek hebben. De unload staat bij de
 * pouch (GearGameTests.unload_goes_to_the_inventory_not_the_pouch), de klap tijdens het vliegen bij het harnas
 * (ImtTechGameTests.suit_flight_survives_a_hit).
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class Bugs162GameTests {
    private Bugs162GameTests() {}

    private static final String ARENA = "empty";

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    /**
     * Jouw melding: "zonder stroom mag de seccore niet opengaan of iets kunnen doen".
     *
     * Een kern zonder stroom gaat niet open, ook niet voor zijn eigenaar, en je kunt hem niet hacken (de laptop gaat er
     * niet eens op). Hij onthoudt dat hij uit staat als de wereld opnieuw geladen wordt. Met stroom gaat hij open; valt de
     * stroom weg terwijl het scherm openstaat, dan doet een actie niets meer en gaat het scherm dicht.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "security_os")
    public static void security_core_without_power_stays_shut(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 3, 3), "nopower-owner");
        ServerPlayer hacker = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(3, 3, 4), "nopower-hacker");
        BlockPos pos = new BlockPos(2, 3, 2);
        BlockPos abs = helper.absolutePos(pos);
        // Een kern zonder generator: na zijn stroomronde weet hij dat hij uit staat.
        helper.setBlock(pos, ModBlocks.SECURITY_CORE.get());
        SecurityCoreBlockEntity core = (SecurityCoreBlockEntity) helper.getBlockEntity(pos);
        core.setOwner(owner);
        core.ensureSystem(level);
        core.powerTick(level);
        check(!core.isOnline(), "Een kern zonder generator denkt dat hij stroom heeft");
        SecurityOs.open(owner, abs);
        check(!SecurityOs.hasDesktop(owner), "Een kern zonder stroom ging open voor zijn eigenaar");
        ItemStack laptop = new ItemStack(ModItems.HACKING_LAPTOP.get());
        check(!TowerHack.placeLaptop(hacker, abs, laptop), "Een kern zonder stroom liet een hack beginnen");
        check(!level.getBlockState(abs.above()).is(ModBlocks.HACKING_LAPTOP.get()) && laptop.getCount() == 1,
                "De laptop ging op een kern zonder stroom staan");
        // Opnieuw geladen: hij staat nog uit (zonder dit ging hij tot zijn eerste stroomronde toch open).
        CompoundTag saved = core.saveWithFullMetadata(level.registryAccess());
        BlockEntity loaded = BlockEntity.loadStatic(abs, level.getBlockState(abs), saved, level.registryAccess());
        check(loaded instanceof SecurityCoreBlockEntity again && !again.isOnline(), "Na het laden denkt een kern zonder stroom dat hij aan staat");
        // Een nieuwe kern kijkt meteen of hij stroom heeft (ook zonder stroomronde).
        BlockPos fresh = new BlockPos(5, 3, 5);
        helper.setBlock(fresh, ModBlocks.SECURITY_CORE.get());
        SecurityCoreBlockEntity placed = (SecurityCoreBlockEntity) helper.getBlockEntity(fresh);
        check(placed.isOnline(), "Een kern begint niet meer als 'aan' (dan flikkert alles bij het laden)");
        placed.refreshOnline(level);
        check(!placed.isOnline(), "Een net neergezette kern zonder stroom merkt dat niet meteen");

        // Met stroom (een volle generator eronder) gaat hij open.
        ImtTechGameTests.powerTurret(helper, pos.below());
        core.powerTick(level);
        check(core.isOnline(), "Met een generator eronder heeft de kern geen stroom");
        SecurityOs.open(owner, abs);
        check(SecurityOs.hasDesktop(owner), "Met stroom ging de kern niet open");
        ImtTechGameTests.osAction(owner, abs, "fs_mkdir", "path", "/home/withpower");
        check(core.fs().get("/home/withpower") != null, "Met stroom maakte het scherm geen map aan (de test klopt niet meer)");
        check(SecurityCoreBlockEntity.class.cast(BlockEntity.loadStatic(abs, level.getBlockState(abs),
                core.saveWithFullMetadata(level.registryAccess()), level.registryAccess())).isOnline(), "Na het laden staat een kern met stroom uit");
        // De stroom valt weg terwijl het scherm openstaat.
        helper.setBlock(pos.below(), Blocks.STONE);
        core.powerTick(level);
        check(!core.isOnline(), "Zonder generator heeft de kern nog stroom");
        ImtTechGameTests.osAction(owner, abs, "fs_mkdir", "path", "/home/nopower");
        check(core.fs().get("/home/nopower") == null, "Een kern zonder stroom voerde nog een actie van het scherm uit");
        SecurityOs.onPlayerTick(new PlayerTickEvent.Post(owner));
        check(!SecurityOs.hasDesktop(owner), "De desktop bleef open toen de stroom wegviel");
        helper.succeed();
    }

    /**
     * De hack en een kern zonder stroom (nalezing van hoofdstuk 162). Valt de stroom weg terwijl je de terminal open hebt,
     * dan gaat hij dicht: een commando telt niet meer (jouw spel speelt elk commando zelf mee, dus een scherm dat
     * openblijft, loopt uit de pas) en je voortgang blijft op de laptop. Zonder stroom gaat de terminal ook niet open,
     * niet met een rechtsklik op de laptop en niet met een tweede laptop op de kern. Met stroom ga je verder waar je was.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "security_os")
    public static void hack_pauses_when_the_core_loses_power(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = new BlockPos(2, 3, 2);
        BlockPos abs = helper.absolutePos(pos);
        BlockPos laptopAbs = abs.above();
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, pos, null);
        core.powerTick(level);
        check(core.isOnline(), "Een kern met een generator eronder heeft geen stroom (de test klopt niet meer)");
        ServerPlayer hacker = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(2, 3, 4), "pause-hacker");
        hacker.getAbilities().instabuild = false; // anders blijft de laptop (zoals in creative) in je hand
        ItemStack item = new ItemStack(ModItems.HACKING_LAPTOP.get());
        check(TowerHack.placeLaptop(hacker, abs, item) && TowerHack.isHacking(hacker), "De hack begon niet op een kern met stroom");
        HackingLaptopBlockEntity laptop = (HackingLaptopBlockEntity) helper.getBlockEntity(pos.above());
        List<String> solution = ImtTechGameTests.hackSolution(laptop);
        ImtTechGameTests.typeOnLaptop(hacker, laptopAbs, solution.subList(0, 1));
        check(laptop.commands().size() == 1, "Met stroom onthield de laptop het eerste commando niet");

        // De stroom valt weg: het volgende commando telt niet, en de terminal gaat dicht.
        helper.setBlock(pos.below(), Blocks.STONE);
        core.powerTick(level);
        check(!core.isOnline(), "Zonder generator heeft de kern nog stroom");
        ImtTechGameTests.typeOnLaptop(hacker, laptopAbs, solution.subList(1, 2));
        check(laptop.commands().size() == 1, "Een kern zonder stroom nam nog een commando van de hack aan");
        check(!TowerHack.isHacking(hacker), "De terminal bleef open toen de kern geen stroom meer had");
        // Zonder stroom gaat hij niet open: niet met een rechtsklik op de laptop, niet met een tweede laptop op de kern.
        TowerHack.open(hacker, laptopAbs);
        check(!TowerHack.isHacking(hacker), "De terminal ging open op een kern zonder stroom");
        ItemStack second = new ItemStack(ModItems.HACKING_LAPTOP.get());
        TowerHack.placeLaptop(hacker, abs, second);
        check(!TowerHack.isHacking(hacker) && second.getCount() == 1, "Met een tweede laptop ging de terminal toch open");

        // Met stroom ga je verder waar je was.
        ImtTechGameTests.powerTurret(helper, pos.below());
        core.powerTick(level);
        check(core.isOnline(), "Met de generator terug heeft de kern geen stroom");
        TowerHack.open(hacker, laptopAbs);
        check(TowerHack.isHacking(hacker), "Met stroom ging de terminal niet weer open");
        ImtTechGameTests.typeOnLaptop(hacker, laptopAbs, solution.subList(1, 2));
        check(laptop.commands().size() == 2, "Met stroom ging de hack niet verder waar hij was: " + laptop.commands());
        // Valt de stroom weg zonder dat je typt, dan sluit de controle van elke seconde de terminal.
        helper.setBlock(pos.below(), Blocks.STONE);
        core.powerTick(level);
        TowerHack.check(hacker);
        check(!TowerHack.isHacking(hacker), "De controle van elke seconde sloot de terminal niet toen de stroom wegviel");
        helper.succeed();
    }

    /**
     * Nalezing van hoofdstuk 162: de DLA-bunker die de wereld bouwt, bestaat uit zalen (hoofdstuk 51), en de stroom komt uit
     * het reactorstuk. Daar ontbrak het knooppunt boven de twee generatoren (en het torentje op de zuil had geen kabel): de
     * kern, de torentjes en de laserwanden van elke gebouwde bunker hadden geen stroom, en sinds hoofdstuk 162 kun je een kern
     * zonder stroom niet hacken. De andere tests van de bunker zetten het oude bestand in één stuk neer, dat wel klopte. Deze
     * zet het reactorstuk zelf neer: de kern heeft stroom, en de drie torentjes ook.
     */
    @GameTest(template = "bunker/reactor", timeoutTicks = 100, batch = "bunker")
    public static void bunker_reactor_room_powers_its_core(GameTestHelper helper) {
        helper.runAfterDelay(40, () -> {
            ServerLevel level = helper.getLevel();
            List<BlockPos> turrets = new ArrayList<>();
            BlockPos corePos = null;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int x = 0; x < 35; x++) {
                for (int y = 0; y < 8; y++) {
                    for (int z = 0; z < 14; z++) {
                        BlockState state = helper.getBlockState(pos.set(x, y, z));
                        if (state.is(ModBlocks.SECURITY_TURRET.get())) {
                            turrets.add(pos.immutable());
                        } else if (state.is(ModBlocks.SECURITY_CORE.get())) {
                            corePos = pos.immutable();
                        }
                    }
                }
            }
            check(corePos != null && turrets.size() == 3, "In het reactorstuk staan " + turrets.size() + " torentjes in plaats van 3"
                    + (corePos == null ? ", en geen kern" : ""));
            // Eerst de torentjes (de kern betaalt bij zijn stroomronde zijn eigen verbruik van hetzelfde net).
            List<BlockPos> dark = turrets.stream().filter(p -> PowerGrid.available(level, helper.absolutePos(p))
                    < ImtConfig.Power.TURRET_LASER_SHOT).toList();
            check(dark.isEmpty(), "Deze torentjes in het reactorstuk hebben geen stroom: " + dark);
            SecurityCoreBlockEntity core = (SecurityCoreBlockEntity) helper.getBlockEntity(corePos);
            core.powerTick(level);
            check(core.isOnline(), "De kern van het reactorstuk heeft geen stroom (" + PowerGrid.available(level, helper.absolutePos(corePos))
                    + "): zo kan niemand een bunker hacken");
            helper.succeed();
        });
    }

    /**
     * Hoofdstuk 162 (vervolg): een bunker die vóór 1 december in een wereld kwam, mist de stukken kabel die de fix in het
     * reactorstuk legde. Deze test doet zo'n oude bunker na (het reactorstuk, met die stukken weer weggehaald): de kern heeft
     * geen stroom. Dan legt het reactorstuk ze erbij (zoals de kern van een bunker bij zijn eerste tick), en heeft de kern weer
     * stroom; een tweede keer verandert niets.
     */
    @GameTest(template = "bunker/reactor", timeoutTicks = 100, batch = "bunker")
    public static void old_bunker_gets_its_missing_cables(GameTestHelper helper) {
        helper.runAfterDelay(40, () -> {
            ServerLevel level = helper.getLevel();
            // Een test zet zijn structuur één blok boven zijn hoek neer: plek (x, y, z) in het bestand = (x, y + 1, z) hier.
            BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0));
            check(helper.getBlockState(new BlockPos(27, 2, 10)).is(ModBlocks.SECURITY_CORE.get()),
                    "De kern staat niet waar het reactorstuk hem zet (de test klopt niet meer)");
            // Een bunker van vóór 1 december: zonder het knooppunt boven de generatoren en de kabel de zuil op.
            for (BlockPos local : List.of(new BlockPos(30, 5, 6), new BlockPos(11, 1, 12), new BlockPos(11, 2, 12))) {
                com.senne.imttech.energy.Cables.remove(com.senne.imttech.energy.CableKind.POWER, level, origin.offset(local));
                com.senne.imttech.energy.Cables.remove(com.senne.imttech.energy.CableKind.NETWORK, level, origin.offset(local));
            }
            SecurityCoreBlockEntity core = (SecurityCoreBlockEntity) helper.getBlockEntity(new BlockPos(27, 2, 10));
            core.powerTick(level);
            check(!core.isOnline(), "Zonder de twee stukken kabel heeft de kern toch stroom (de test doet geen oude bunker na)");
            // Het reactorstuk zoals de wereld het neerzette (hier zonder draaien, op de plek van de test).
            var piece = new com.senne.imttech.dla.DlaClassicBunkerPiece(level.getStructureManager(),
                    com.senne.imttech.dla.DlaClassicBunkerPiece.REACTOR, origin, net.minecraft.world.level.block.Rotation.NONE);
            int added = piece.addMissingCables(level);
            check(added == 6, "Er kwamen " + added + " stukken kabel bij in plaats van 6 (drie plekken, stroom en netwerk)");
            core.powerTick(level);
            check(core.isOnline(), "Met de stukken kabel terug heeft de kern van een oude bunker nog geen stroom");
            check(PowerGrid.available(level, origin.offset(11, 3, 12)) >= ImtConfig.Power.TURRET_LASER_SHOT,
                    "Het torentje op de zuil heeft nog geen stroom");
            check(piece.addMissingCables(level) == 0, "Een tweede keer kwamen er weer stukken kabel bij");
            helper.succeed();
        });
    }

    /**
     * Nalezing van hoofdstuk 162 (jouw melding: "zonder stroom mag de seccore niet opengaan of iets kunnen doen"). De desktop
     * ging al niet meer open, maar een kern zonder stroom deed nog dit, en dat doet hij niet meer:
     * de telefoon vroeg een PIN en de kern controleerde hem (een foute PIN gaf een regel in het logboek en een alarm); een
     * Training Start-blok begon een training; een mislukte hack van een lezer liet het alarm afgaan en de beveiliging jagen;
     * een beveiligingstorentje met zijn eigen generator schoot op wie de kern een indringer noemt; een forward bleef werken;
     * de Zone Marker haalde een kubus van de zone weg; en met de bril (in creative, zonder datacenter-eis) schakelde je zijn
     * relais. Met stroom werkt alles weer.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "security_os")
    public static void unpowered_core_does_nothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(4, 3, 4), "dark-owner");
        ServerPlayer stranger = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(6, 3, 4), "dark-stranger");
        BlockPos pos = new BlockPos(2, 3, 2);
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, pos, owner);
        core.setPassword("dark12", level.random);
        core.powerTick(level);
        check(core.isOnline(), "Een kern met een generator eronder heeft geen stroom (de test klopt niet meer)");
        // Een zone over de hele arena: dan hoort alles hier bij deze kern (en niet bij een kern van een andere test).
        check(core.setZoneBoxes(List.of(ZoneBox.of(helper.absolutePos(new BlockPos(0, 1, 0)), helper.absolutePos(new BlockPos(14, 8, 14)))))
                .size() == 1, "De zone paste niet");

        // Een lezer, een beveiligingstorentje met zijn eigen generator, en een relais op het netwerk van de kern.
        BlockPos reader = helper.absolutePos(new BlockPos(8, 3, 8));
        helper.setBlock(new BlockPos(8, 3, 8), ModBlocks.KEYCARD_READER.get());
        ((InputDeviceBlockEntity) helper.getBlockEntity(new BlockPos(8, 3, 8))).setName("Dark door");
        BlockPos turretPos = new BlockPos(10, 3, 10);
        helper.setBlock(turretPos, ModBlocks.SECURITY_TURRET.get());
        ImtTechGameTests.powerTurret(helper, turretPos.east());
        TurretBlockEntity turret = (TurretBlockEntity) helper.getBlockEntity(turretPos);
        // Een net neergezette kern meldt zich pas een tick later bij SecurityCores (onLoad): daarna verder.
        helper.runAfterDelay(3, () -> darkChecks(helper, owner, stranger, core, pos, reader, turretPos, turret));
    }

    /** Het vervolg van {@link #unpowered_core_does_nothing}, als de kern zich gemeld heeft. */
    private static void darkChecks(GameTestHelper helper, ServerPlayer owner, ServerPlayer stranger, SecurityCoreBlockEntity core,
                                   BlockPos pos, BlockPos reader, BlockPos turretPos, TurretBlockEntity turret) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(pos);
        check(SecurityCores.deviceCore(level, reader) == core && SecurityCores.deviceCore(level, helper.absolutePos(turretPos)) == core,
                "De lezer of het torentje hoort niet bij de kern van deze test (de test klopt niet meer)");
        // Met stroom: een telefoon verbinden (PIN 1234), en het PIN-scherm openen.
        ItemStack phone = new ItemStack(ModItems.PHONE.get());
        owner.setItemInHand(InteractionHand.MAIN_HAND, phone);
        Phones.use(owner, phone);
        Phones.login(owner, core.ip(), "dark12");
        Phones.pin(owner, "1234");
        check(PhoneItem.link(phone) != null && SecurityOs.hasDesktop(owner), "De telefoon raakte niet verbonden (de test klopt niet meer)");
        SecurityOs.close(owner);
        Phones.use(owner, phone);
        check(turret.refreshOnline(level).getValue(TurretBlock.ONLINE), "Met stroom op de kern staat het torentje uit");
        BlockPos lamp = new BlockPos(8, 3, 2);
        helper.setBlock(lamp, ModBlocks.RELAY.get());
        ((RelayBlockEntity) helper.getBlockEntity(lamp)).setOwner(owner);
        ForwardGameTests.nameInNetwork(level, core, helper.absolutePos(lamp), "Dark lamp");
        ForwardGameTests.connectGlasses(owner, core, "dark12");
        owner.setGameMode(GameType.CREATIVE); // in creative hoeft de bril geen datacenter: dan beslist alleen de kern
        ImtRedstone.handleAction(owner, RelayActionPayload.switchNamed("Dark lamp", ImtRedstone.Op.ON));
        check(helper.getBlockState(lamp).getValue(RelayBlock.POWERED), "Met stroom zette de bril het relais niet aan (I.M.T zei: '"
                + ImtRedstone.lastToldText() + "')");

        // De stroom valt weg.
        helper.setBlock(pos.below(), Blocks.STONE);
        core.powerTick(level);
        check(!core.isOnline(), "Zonder generator heeft de kern nog stroom");

        // De telefoon: het PIN-scherm stond open, maar de kern controleert niets meer, en een nieuw PIN-scherm komt er niet.
        Phones.pin(owner, "0000");
        check(core.log().entries().stream().noneMatch(entry -> entry.type() == EventLog.Type.LOGIN_FAIL)
                && core.messages().stream().noneMatch(message -> message.text().contains("wrong PIN")),
                "Een kern zonder stroom controleerde nog een PIN van de telefoon");
        Phones.use(owner, phone);
        Phones.pin(owner, "1234");
        check(!SecurityOs.hasDesktop(owner), "De telefoon ging open op een kern zonder stroom");
        // Een training.
        check(Training.start(level, core, owner, Training.Settings.DEFAULT, null) != null && Training.at(level, abs) == null,
                "Een kern zonder stroom begon een training");
        // Het alarm na een mislukte hack van een lezer.
        LogicEvents.tampered(level, reader, stranger);
        check(core.log().entries().stream().noneMatch(entry -> entry.type() == EventLog.Type.ALARM) && !core.isHunted(stranger.getUUID()),
                "Een kern zonder stroom liet het alarm afgaan na een mislukte hack");
        // Een beveiligingstorentje met zijn eigen generator.
        check(!turret.refreshOnline(level).getValue(TurretBlock.ONLINE), "Een torentje van een kern zonder stroom staat nog aan");
        // Een forward van een apparaat van deze kern (de forward zelf wordt pas na de stroom bekeken).
        check(Networks.forwardState(level.getServer(), core.systemId(), new DeviceKey(level.dimension(), reader, -1), null)
                == Networks.ForwardState.NO_POWER, "Een kern zonder stroom forwardt nog");
        // De bril (in creative): het relais schakelt niet.
        ImtRedstone.handleAction(owner, RelayActionPayload.switchNamed("Dark lamp", ImtRedstone.Op.OFF));
        check(helper.getBlockState(lamp).getValue(RelayBlock.POWERED), "De bril schakelde een relais van een kern zonder stroom");
        owner.setGameMode(GameType.SURVIVAL);
        // De Zone Marker: sluipen en twee keer linksklikken haalt de kubus niet weg.
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.ZONE_MARKER.get()));
        owner.setShiftKeyDown(true);
        ZoneMarkerItem.leftClick(owner, helper.absolutePos(new BlockPos(6, 3, 6)));
        ZoneMarkerItem.leftClick(owner, helper.absolutePos(new BlockPos(6, 3, 6)));
        owner.setShiftKeyDown(false);
        check(core.zoneBoxes().size() == 1, "De Zone Marker haalde een kubus weg van een kern zonder stroom");

        // Met stroom werkt het weer.
        ImtTechGameTests.powerTurret(helper, pos.below());
        core.powerTick(level);
        check(core.isOnline() && turret.refreshOnline(level).getValue(TurretBlock.ONLINE),
                "Met de generator terug staat de kern of het torentje nog uit");
        helper.succeed();
    }
}
