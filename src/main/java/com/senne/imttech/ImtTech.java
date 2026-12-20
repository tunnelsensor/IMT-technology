package com.senne.imttech;

import com.mojang.logging.LogUtils;
import com.senne.imttech.arsenal.ArsenalServer;
import com.senne.imttech.comms.ImtComms;
import com.senne.imttech.config.ImtConfigLoader;
import com.senne.imttech.imt.ImtServer;
import com.senne.imttech.imt.ImtThreats;
import com.senne.imttech.gametest.ImtTechGameTests;
import com.senne.imttech.network.ModNetwork;
import com.senne.imttech.registry.ModArmorMaterials;
import com.senne.imttech.registry.ModAttachments;
import com.senne.imttech.registry.ModBlockEntities;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModCreativeTabs;
import com.senne.imttech.registry.ModDataComponents;
import com.senne.imttech.registry.ModEntities;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.registry.ModMenus;
import com.senne.imttech.registry.ModSounds;
import com.senne.imttech.hack.ImtHack;
import com.senne.imttech.illusion.ImtIllusions;
import com.senne.imttech.redstone.ImtRedstone;
import com.senne.imttech.satellite.SatelliteStrikes;
import com.senne.imttech.satellite.SatelliteWorkshop;
import com.senne.imttech.shield.ImtShield;
import com.senne.imttech.shield.LaserAnimations;
import com.senne.imttech.raid.ImtRaids;
import com.senne.imttech.raid.ModGameRules;
import com.senne.imttech.shield.ImtDomes;
import com.senne.imttech.spy.ImtSpy;
import com.senne.imttech.suit.ImtSuit;
import com.senne.imttech.suit.SuitRockets;
import com.senne.imttech.transport.ImtTransport;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import org.slf4j.Logger;

/**
 * Het startpunt van de mod. NeoForge maakt deze klasse aan als het spel opstart.
 * Hier melden we alles aan: items, blokken, geluiden, netwerkberichten en events.
 *
 * De client-kant (HUD, toetsen, schermen) wordt aangemeld in client/ImtTechClient.
 */
@Mod(ImtTech.MODID)
public class ImtTech {
    /** De unieke naam van de mod. Moet overeenkomen met mod_id in gradle.properties. */
    public static final String MODID = "imttech";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ImtTech(IEventBus modEventBus, ModContainer modContainer) {
        // De mod heette eerst Stark Tech: zet bestanden met die oude naam over (zie LegacyFiles).
        LegacyFiles.moveToNewName();

        // Alle getallen van de mod (kosten, schade, wachttijden, stroom...) in één bestand: config/imttech.toml,
        // gemaakt uit config/ImtConfig.java. Het wordt ook naar de spelers gestuurd, zodat het menu dezelfde
        // getallen toont als de server rekent.
        modContainer.registerConfig(ModConfig.Type.SERVER, ImtConfigLoader.SPEC, ImtConfigLoader.FILE_NAME);
        modEventBus.addListener((net.neoforged.fml.event.config.ModConfigEvent.Loading event) ->
                ImtConfigLoader.onLoad(event));
        modEventBus.addListener((net.neoforged.fml.event.config.ModConfigEvent.Reloading event) ->
                ImtConfigLoader.onLoad(event));
        modEventBus.addListener((net.neoforged.fml.event.config.ModConfigEvent.Unloading event) ->
                ImtConfigLoader.onLoad(event));

        // Registers: vertellen het spel welke dingen onze mod toevoegt.
        ModDataComponents.COMPONENTS.register(modEventBus);
        ModSounds.SOUNDS.register(modEventBus);
        ModBlocks.BLOCKS.register(modEventBus);
        com.senne.imttech.resources.MoltenIron.register(modEventBus);
        // Moet vóór de items: de I.M.T-bril is een stuk armor en zoekt dit materiaal op.
        ModArmorMaterials.MATERIALS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModEntities.ENTITIES.register(modEventBus);
        com.senne.imttech.registry.ModParticles.PARTICLES.register(modEventBus);
        com.senne.imttech.registry.ModStructures.TYPES.register(modEventBus);
        com.senne.imttech.registry.ModStructures.PIECES.register(modEventBus);
        com.senne.imttech.registry.ModStructures.PLACEMENTS.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        // Hoofdstuk 78: de recepten van de Gunsmith Table (een eigen soort, de crafting table kent ze niet).
        com.senne.imttech.registry.ModRecipes.TYPES.register(modEventBus);
        com.senne.imttech.registry.ModRecipes.SERIALIZERS.register(modEventBus);
        ModAttachments.ATTACHMENTS.register(modEventBus);
        ModCreativeTabs.TABS.register(modEventBus);
        // Hoofdstuk 72: de militaire rugzakken (eigen lijsten, berichten en gebeurtenissen, zie backpack/Backpacks).
        com.senne.imttech.backpack.Backpacks.register(modEventBus);
        // Hoofdstuk 109: de body armor, het vest met plates (eigen lijsten, bericht en schade, zie armor/Vests).
        com.senne.imttech.armor.Vests.register(modEventBus);
        // Hoofdstuk 160: de Poison Grenade, het gasmasker en de filter (eigen lijsten), het gifgas elke tick, en granaten uit
        // een dispenser (zie gas/PoisonGas).
        com.senne.imttech.gas.PoisonGas.register(modEventBus);
        // Hoofdstuk 164: de e-chest hack: het Soul Crystal, de Blood Drop, de Crystal Cradle met zijn Focus Lasers, en de
        // Soul Link (zie crystal/Crystals).
        com.senne.imttech.crystal.Crystals.register(modEventBus);
        // Hoofdstuk 113: het opslagsysteem met de RC Car: de Storage Interface, de Chest Sensor en de Charging Pad (eigen
        // lijsten en berichten, zie storage/Storages).
        com.senne.imttech.storage.Storages.register(modEventBus);
        com.senne.imttech.mine.MineRegistry.register(modEventBus);
        com.senne.imttech.scanner.ScannerRegistry.register(modEventBus);
        // Hoofdstuk 126: de Alarm Speaker (eigen berichten, uploads en wie er geladen is).
        com.senne.imttech.alarm.AlarmSpeakers.register(modEventBus);

        modEventBus.addListener(ModEntities::registerAttributes);
        // Een trechter kan raketten in een Biebia's Industries-torentje doen.
        modEventBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) ->
                event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                        ModBlockEntities.TURRET.get(), (turret, side) -> turret.kind().usesAmmo() ? turret.ammo() : null));
        // Trechters en buizen bij de Crusher en de Compactor: van boven en opzij erin, van onder eruit (hoofdstuk 11).
        modEventBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) ->
                event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                        ModBlockEntities.CRACK_MACHINE.get(), (machine, side) -> side == null
                                ? new net.neoforged.neoforge.items.wrapper.InvWrapper(machine)
                                : new net.neoforged.neoforge.items.wrapper.SidedInvWrapper(machine, side)));
        // Hoofdstuk 85: de Polymerizer. Trechters en buizen zoals bij de Crusher (kool en emmers water erin, polymeer en lege
        // emmers eruit), en buizen van andere mods (Create, Mekanism...) pompen water in zijn tank.
        modEventBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) -> {
            event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                    ModBlockEntities.POLYMERIZER.get(), (machine, side) -> side == null
                            ? new net.neoforged.neoforge.items.wrapper.InvWrapper(machine)
                            : new net.neoforged.neoforge.items.wrapper.SidedInvWrapper(machine, side));
            event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK,
                    ModBlockEntities.POLYMERIZER.get(), (machine, side) -> machine.water());
        });
        // Hoofdstuk 142: trechters en belts op het zeefblok (zand en grind erin, alles uit de uitvakjes), en op de Belt.
        modEventBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) -> {
            event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                    ModBlockEntities.SIEVE.get(), (sieve, side) -> side == null
                            ? new net.neoforged.neoforge.items.wrapper.InvWrapper(sieve)
                            : new net.neoforged.neoforge.items.wrapper.SidedInvWrapper(sieve, side));
            event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                    ModBlockEntities.SMELTER.get(), (smelter, side) -> smelter.handler());
            event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                    ModBlockEntities.CAST.get(), (cast, side) -> cast.handler());
            event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK,
                    ModBlockEntities.SMELTER.get(), (smelter, side) -> smelter.fluids());
            event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK,
                    ModBlockEntities.CAST.get(), (cast, side) -> cast.fluids());
            event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK,
                    ModBlockEntities.SIEVE.get(), (sieve, side) -> sieve.fluids());
            event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                    ModBlockEntities.BELT.get(), (belt, side) -> belt.handler());
        });
        // Hoofdstuk 87: de Electric Furnace. Trechters en buizen zoals bij een oven: erin van boven of opzij, het resultaat
        // eruit van onder.
        modEventBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) ->
                event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                        ModBlockEntities.ELECTRIC_FURNACE.get(), (furnace, side) -> side == null
                                ? new net.neoforged.neoforge.items.wrapper.InvWrapper(furnace)
                                : new net.neoforged.neoforge.items.wrapper.SidedInvWrapper(furnace, side)));

        // Hoofdstuk 46: Forge Energy. Elk blok van ons met een blokentiteit praat via de energie-capability met de kabels en
        // machines van andere mods (Create Crafts & Additions, Mekanism...).
        modEventBus.addListener(com.senne.imttech.energy.FeBridge::register);

        // Netwerkberichten tussen speler en server.
        modEventBus.addListener(ModNetwork::register);

        // Automatische tests (draaien alleen met "gradlew runGameTestServer").
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(ImtTechGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.LogicGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.DatacenterGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.ZoneGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.RemoteFragGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.ProximityMineGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.ScannerGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.CrackGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.BypassGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.CoreConfigGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.LightGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.RelayGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.LaserGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.BridgeGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.RobotGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.BotProgramGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.BotSenseGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.DroneGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.RcCarGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.TrainingGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.DrillGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.KeycardGroupGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.WeaponGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.NetworkGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.ComputerGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.HandcuffGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.AuthGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.PhoneGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.StructureGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.GunGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.GearGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.SkillGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.GuardGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.HowToGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.BackpackGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.ArmorGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.ArsenalGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.UplinkGameTests.class));
        modEventBus.addListener((RegisterGameTestsEvent event) -> event.register(com.senne.imttech.gametest.BouwwereldGameTests.class));
        // Controle van de wereldgeneratie (alleen met "gradlew runStructureCheck").
        com.senne.imttech.gametest.StructureCheck.registerIfEnabled();
        // De bouwwereld: alle kamers van alle gebouwen om te bewerken (alleen met "python tools/bouwwereld.py", hoofdstuk 165a).
        com.senne.imttech.bouwwereld.Bouwwereld.registerIfEnabled();

        // Gebeurtenissen tijdens het spelen.
        // Hoofdstuk 106: ging je door een portaal, dan gaan je escorte en je zwerm mee. Dit staat VOOR de tick van de bril:
        // die roept anders in de nieuwe wereld al nieuwe escortedrones bij voordat de oude er zijn.
        NeoForge.EVENT_BUS.addListener(ArsenalServer::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(ArsenalServer::onLogout);
        NeoForge.EVENT_BUS.addListener(ImtServer::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(ImtServer::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(ArsenalServer::onLogin);
        // Klopt "On a job" in je arsenaal nog met wat je drones echt doen? (elke seconde een controle)
        NeoForge.EVENT_BUS.addListener(ArsenalServer::onServerTick);
        NeoForge.EVENT_BUS.addListener(ArsenalServer::onServerStopped);
        // Hoofdstuk 26: trainingen (aftellen, de tijd, en of de trainee er nog is).
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.training.Training::onServerTick);
        // Robots en drones die er niet meer zijn, gaan vanzelf uit je lijst (18 oktober).
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.bot.BotNetwork::onServerTick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) -> {
            com.senne.imttech.training.Training.clear();
            com.senne.imttech.training.TrainingGoals.clear();
            com.senne.imttech.training.TrainingEnds.clear();
            com.senne.imttech.car.RcCars.clear(); // hoofdstuk 108: welke RC Cars er reden
        });
        NeoForge.EVENT_BUS.addListener(ImtServer::onServerStopped);
        NeoForge.EVENT_BUS.addListener(ImtServer::onLivingDamaged);
        // Hoofdstuk 97: wie doodgaat, is voor niemand meer gemarkeerd (als laatste: een totem die je redt, gaat voor).
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, ImtServer::onLivingDeath);
        // Onthouden wie jou raakte, zodat de dreigingsscan alleen echte aanvallers toont
        NeoForge.EVENT_BUS.addListener(ImtThreats::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(ImtComms::onServerStopped);
        // Fase 6: de spionagedrone (opdrachten, rapporten en het logboek)
        NeoForge.EVENT_BUS.addListener(ImtSpy::onServerTick);
        NeoForge.EVENT_BUS.addListener(ImtSpy::onServerStopped);
        NeoForge.EVENT_BUS.addListener(ImtSpy::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(ImtSpy::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(ImtSpy::onBlockPlace);
        NeoForge.EVENT_BUS.addListener(ImtSpy::onContainerOpen);
        NeoForge.EVENT_BUS.addListener(ImtSpy::onAttack);
        NeoForge.EVENT_BUS.addListener(ImtSpy::onDeath);
        NeoForge.EVENT_BUS.addListener(ImtSpy::onChat);
        NeoForge.EVENT_BUS.addListener(ImtSpy::onChangedDimension);
        // Fase 7: vrachtdrones laten hun spullen vallen als de server uitgaat
        NeoForge.EVENT_BUS.addListener(ImtTransport::onServerStopping);
        // (Sluipen onder een drone = landen: dat vangt de drone zelf op, zie DroneEntity.catchSneakingPassenger.)
        // Fase 9: redstone-relais (pulsen aftellen)
        NeoForge.EVENT_BUS.addListener(ImtRedstone::onServerTick);
        // Getekende kabels: oude kabelblokken omzetten, en knippen met een schaar.
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.energy.PowerCables::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.energy.PowerCables::onEntityJoin);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.energy.PowerCables::onServerTick);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.energy.CableSpoolItem::onRightClickBlock);
        // Hoofdstuk 62: sneak + klik op de harnas-werkbank kiest het vorige stuk, wat je ook vasthoudt.
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.workbench.SuitWorkbenchBlock::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.energy.CableSpoolItem::onRightClickItem);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.energy.CableSpoolItem::onPlayerLoggedOut);
        // Hoofdstuk 132 (nalezing): door een portaal met de knop ingedrukt: de rol stopt.
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.energy.CableSpoolItem::onPlayerChangedDimension);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) ->
                com.senne.imttech.energy.PowerCables.clear());
        // Hoofdstuk 38: het netwerk van de beveiligingskernen (wat het onthield) vergeten, en wanneer de stroom liep.
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) -> {
            com.senne.imttech.lan.LanGrid.clear();
            com.senne.imttech.lan.CableTraffic.clear();
        });
        // Hoofdstuk 94: camerabeelden van overal (de wereld rond de camera's die je bekijkt naar je spel sturen), en het net
        // van een kern geladen houden zolang iemand het gebruikt (een camera aan een lange kabel blijft eraan hangen).
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.lan.NetworkKeeper::onServerTick);
        // Hoofdstuk 165b: de nieuwe bunker van Biebia's draait helemaal zolang er een speler in is.
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.structures.BuildingKeeper::onServerTick);
        // Hoofdstuk 158: een Interdimensional Transmitter met stroom houdt zijn stuk wereld en dat van zijn kern draaiend.
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.lan.Transmitters::onServerTick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) ->
                com.senne.imttech.lan.Transmitters.clear());
        // Hoofdstuk 120: een zone blijft geladen (behalve de buitenste rand), ook als er niemand in de buurt is. De tickets
        // horen bij een eigen "ticket controller" van NeoForge: zo bewaart Minecraft ze in de wereld.
        modEventBus.addListener((net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent event) ->
                event.register(com.senne.imttech.security.zone.ZoneChunks.CONTROLLER));
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.zone.ZoneChunks::onServerTick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) ->
                com.senne.imttech.security.zone.ZoneChunks.clear());
        // Hoofdstuk 112: een netwerkapparaat dat je neerzet, zoekt zelf een Router in de buurt (zie lan/Routers).
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.lan.Routers::onPlaced);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.feed.FeedServer::onServerTick);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.feed.FeedServer::onLoggedOut);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) ->
                com.senne.imttech.security.feed.FeedServer.clear());
        NeoForge.EVENT_BUS.addListener(ImtRedstone::onServerStopped);
        // Fase 12: cloakingdrones en hun illusies
        NeoForge.EVENT_BUS.addListener(ImtIllusions::onServerTick);
        NeoForge.EVENT_BUS.addListener(ImtIllusions::onServerStopped);
        // Fase 11: het persoonlijke schild vangt schade op
        NeoForge.EVENT_BUS.addListener(ImtShield::onIncomingDamage);

        // Fase 15: raids
        ModGameRules.register();
        NeoForge.EVENT_BUS.addListener(ImtRaids::onServerTick);
        NeoForge.EVENT_BUS.addListener(ImtRaids::onBlockBreak);
        // Hoofdstuk 108: een naamkaartje op een RC Car (alleen wie hem mag besturen, met de regels van Rename).
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.car.RcCars::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(ImtRaids::onServerStopped);
        // Hoofdstuk 75: ga je dood, dan vliegen de raiddrones weg (als allerlaatste, net als het lichaam).
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, ImtRaids::onPlayerDeath);

        // Fase 15: het harnas
        // Wapens (hoofdstuk 35): pulsen van EMP-granaten die voorbij zijn vergeten.
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.weapons.Emp::onServerTick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) ->
                com.senne.imttech.weapons.Emp.clear());
        // De lasergeweren: herladen afmaken, en wie weggaat vergeten.
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.weapons.LaserGuns::onServerTick);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.weapons.LaserGuns::onLoggedOut);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) ->
                com.senne.imttech.weapons.LaserGuns.clear());
        // De vuurwapens (hoofdstuk 52): handelingen afmaken, de slede loslaten, hulzen oprapen, en wie weggaat vergeten.
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.guns.Firearms::onServerTick);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.guns.Firearms::onLoggedOut);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.guns.Firearms::onRightClickBlock);
        // De armory (hoofdstuk 67): sneak + rechtsklik op een Ammo Box of Pegboard, en wie weggaat vergeten.
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.armory.AmmoBoxes::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.armory.AmmoBoxes::onLoggedOut);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) ->
                com.senne.imttech.armory.AmmoBoxes.clear());
        // Hoofdstuk 52 (stap 2): wat je draagt valt op de grond als je doodgaat (zonder keepInventory).
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.guns.Gear::onDeath);
        // Hoofdstuk 100: de keycard aan je nek, "over" wat je vasthoudt: terug na gebruik, bij een ander vakje, bij doodgaan
        // (als eerste, voor je lichaam alles krijgt) en bij uit- en inloggen.
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.guns.NeckCard::onServerTick);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, com.senne.imttech.guns.NeckCard::onDeath);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.guns.NeckCard::onLoggedOut);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.guns.NeckCard::onLoggedIn);
        // Hoofdstuk 158: de oude lijst van relais van een speler verhuist bij het inloggen naar de netwerkboeken van de kernen;
        // en bij het starten van de server gaan de boeken weg van kernen die nergens meer zijn.
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.net.NetworkMigration::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStartedEvent event) ->
                com.senne.imttech.security.net.NetworkBooks.get(event.getServer()).forgetOrphans(event.getServer()));
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.guns.NeckCard::onServerStopped);
        // Hoofdstuk 52 (stap 3): iemand doodschieten geeft ervaring.
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.guns.GunSkillsServer::onDeath);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) ->
                com.senne.imttech.guns.Firearms.clear());
        // De rookwolken van de smokebom: vergeten als ze op zijn.
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.weapons.Smoke::onServerTick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) ->
                com.senne.imttech.weapons.Smoke.clear());
        NeoForge.EVENT_BUS.addListener(ImtSuit::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(ImtSuit::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(ImtSuit::onFall);
        NeoForge.EVENT_BUS.addListener(ImtSuit::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(ImtSuit::onServerStopped);
        NeoForge.EVENT_BUS.addListener(SuitRockets::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(SuitRockets::onServerStopped);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.TowerHack::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.TowerHack::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.TowerHack::onServerStopped);
        // Hoofdstuk 12: lezers en panelen hacken met de Bypass Kit (wie wat hackt, weglopen, de klok).
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.bypass.Bypass::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.bypass.Bypass::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.bypass.Bypass::onServerStopped);
        // Hoofdstuk 170: een kit die een gekraakte code intikt (de toetsen lichten na elkaar op).
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.bypass.Bypass::onServerTick);
        // Hoofdstuk 12: zakkenrollen (sluipend rechtsklikken op een speler, en de zak bijhouden).
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.pickpocket.Pickpocket::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.pickpocket.Pickpocket::onServerTick);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.pickpocket.Pickpocket::onPlayerLoggedOut);
        // Hoofdstuk 66: hoe deze speler grote getallen wil zien, vergeten als hij uitlogt (zijn spel vertelt het opnieuw).
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) ->
                com.senne.imttech.config.NumberStyle.forget(event.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.pickpocket.Pickpocket::onServerStopped);
        // Handboeien (hoofdstuk 48): elke tick trekken en worstelen; een geboeide speler kan niets met zijn handen.
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.cuffs.Handcuffs::onServerTick);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.cuffs.Handcuffs::onJoin);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.cuffs.Handcuffs::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.cuffs.Handcuffs::onDeath);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.cuffs.Handcuffs::onServerStopped);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, com.senne.imttech.cuffs.Handcuffs::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, com.senne.imttech.cuffs.Handcuffs::onRightClickItem);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, com.senne.imttech.cuffs.Handcuffs::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, com.senne.imttech.cuffs.Handcuffs::onEntityInteractSpecific);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, com.senne.imttech.cuffs.Handcuffs::onLeftClickBlock);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, com.senne.imttech.cuffs.Handcuffs::onBreak);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, com.senne.imttech.cuffs.Handcuffs::onPlace);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, com.senne.imttech.cuffs.Handcuffs::onAttack);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, com.senne.imttech.cuffs.Handcuffs::onUseItemStart);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, com.senne.imttech.cuffs.Handcuffs::onToss);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.weapons.Flashbang::onServerStopped);
        // De I.M.T Phone (hoofdstuk 50).
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.os.Phones::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.os.Phones::onServerStopped);
        // De Security OS-desktop op de beveiligingskern
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.os.SecurityOs::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.os.SecurityOs::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.os.SecurityOs::onServerStopped);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) ->
                com.senne.imttech.security.SecurityCores.clear());
        // Hoofdstuk 10: zones. Met HIGH, zodat een geweigerd blok niet eerst nog door de spionagedrone
        // of de raids geteld wordt (die krijgen een geannuleerd event niet meer te zien).
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, com.senne.imttech.security.zone.Zones::onLeftClick);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, com.senne.imttech.security.zone.Zones::onBreak);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, com.senne.imttech.security.zone.Zones::onPlace);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, com.senne.imttech.security.zone.Zones::onUseItem);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, com.senne.imttech.security.zone.Zones::onToolModification);
        // Alleen frags komen door een zone (TNT en de satelliet een beetje): geen andere explosies, zuigers, monsters of
        // lava (vuur: zie FireBlockMixin).
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.zone.Zones::onExplosion);
        // Hoofdstuk 60: lawaai dat de bewakers horen (rennen, blokken, deuren, vallen, ontploffingen).
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.raven.Noises::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.raven.Noises::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.raven.Noises::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.raven.Noises::onFall);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.raven.Noises::onExplosion);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.raven.RavenSites::onServerTick);
        // Hoofdstuk 60, stap 5: een dode soldaat laat een lichaam liggen met zijn buit erin.
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.raven.Bodies::onLivingDrops);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.raven.Bodies::onServerStopped);
        // 8 november: met een zwaard langs achter een bewaker neersteken (stil, in één keer).
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.raven.Takedown::onAttack);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.raven.Takedown::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.raven.Takedown::onServerStopped);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.zone.Zones::onPiston);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.zone.Zones::onMobGriefing);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.zone.Zones::onFluidPlace);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.zone.Zones::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.zone.Zones::onServerStopped);
        // De rand van je zone: de server stuurt je zones naar jou en je vrienden.
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.zone.ZoneSync::onServerTick);
        // Hoofdstuk 99: in een actieve zone ziet alleen wie er mag bouwen je naam boven je hoofd.
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.zone.ZoneNames::onServerTick);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.zone.ZoneNames::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.zone.ZoneNames::onServerStopped);
        // De barsten van een klap blijven zichtbaar zolang ze er zijn (tot je ze herstelt).
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.breach.Cracks::onServerTick);
        // Een blok met barsten weghakken geeft een gebarsten blok. Als laatste: pas als niemand het
        // breken tegenhield (een zone bijvoorbeeld).
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, com.senne.imttech.repair.CrackDrops::onBreak);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.repair.CrackDrops::onDrops);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.repair.CrackDrops::onServerTick);
        // Hoofdstuk 159: een verstevigd blok weghakken geeft een verstevigd blok (of de plaat terug). Het breken als
        // laatste (pas als niemand het tegenhield), wat eruit valt na de gebarsten blokken hierboven (zodat we zien wat er
        // echt uitvalt), en een neergezet verstevigd blok krijgt zijn plaat pas als het plaats-event (als laatste, ook als
        // het geweigerd werd) zegt dat het mag. Een explosie na de zones (dan weten we wat er echt kapotgaat).
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, com.senne.imttech.breach.ReinforcedMoves::onBreak);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOW, com.senne.imttech.breach.ReinforcedMoves::onDrops);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, true, com.senne.imttech.breach.ReinforcedMoves::onPlaced);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOW, com.senne.imttech.breach.ReinforcedMoves::onDetonate);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.breach.ReinforcedMoves::onServerTick);
        // Het alarm van een zone bij explosieven: het verslag als je weer inlogt, en de hint "alleen met een schaar"
        // bij een Remote Frag.
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.breach.BlastAlarm::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.breach.BlastAlarm::onServerTick);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.breach.BlastAlarm::onServerStopped);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.weapons.RemoteChargeBlock::onLeftClick);
        // Hoofdstuk 69: sneak + lege hand haalt een Remote EMP of Remote Frag eraf (nog scherp), en een opgeraapte
        // granaat aan je muis telt ook af.
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.weapons.RemoteChargeBlock::onRightClick);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.weapons.GrenadePickup::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.zone.ZoneSync::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.security.zone.ZoneSync::onServerStopped);
        // Fase 11: rayshields schuiven open en dicht in plaats van in één klap aan te gaan
        NeoForge.EVENT_BUS.addListener(LaserAnimations::onServerTick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> LaserAnimations.clear());
        // Fase 10: privéberichten onderscheppen (hack player)
        NeoForge.EVENT_BUS.addListener(ImtHack::onCommand);
        NeoForge.EVENT_BUS.addListener(ImtHack::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(ImtHack::onServerStopped);
        NeoForge.EVENT_BUS.addListener(SatelliteStrikes::onServerTick);
        NeoForge.EVENT_BUS.addListener(SatelliteStrikes::onServerStopped);
        NeoForge.EVENT_BUS.addListener(ImtDomes::onServerStopped);
        // Satelliet-upgrades: onderdelen die met drones naar boven gaan
        NeoForge.EVENT_BUS.addListener(SatelliteWorkshop::onServerTick);
        NeoForge.EVENT_BUS.addListener(SatelliteWorkshop::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(SatelliteWorkshop::onServerStopped);
        // De Arc Lamp (lichtniveau 100): metingen afmaken, opnieuw meten na het laden van chunks, oud licht opruimen.
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.light.ArcLampLight::onServerTick);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.light.ArcLampLight::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.light.ArcLampLight::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(com.senne.imttech.light.ArcLampLight::onServerStopped);

        LOGGER.info("I.M.T Technology loaded. I.M.T is standing by.");
    }
}
