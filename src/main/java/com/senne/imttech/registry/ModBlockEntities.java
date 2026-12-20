package com.senne.imttech.registry;

import com.senne.imttech.ImtTech;
import com.senne.imttech.holo.HoloTableBlockEntity;
import com.senne.imttech.shield.DomeGeneratorBlockEntity;
import com.senne.imttech.station.ChargingStationBlockEntity;
import com.senne.imttech.station.SolarPanelBlockEntity;
import com.senne.imttech.station.HeatGeneratorBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * "Block entities" zijn blokken met extra gegevens, zoals een inventaris of opgeslagen energie.
 */
public final class ModBlockEntities {
    private ModBlockEntities() {}

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ImtTech.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChargingStationBlockEntity>> CHARGING_STATION =
            BLOCK_ENTITIES.register("charging_station",
                    () -> new BlockEntityType<>(ChargingStationBlockEntity::new,
                            java.util.Set.of(ModBlocks.CHARGING_STATION.get()), null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SolarPanelBlockEntity>> SOLAR_PANEL =
            BLOCK_ENTITIES.register("solar_panel",
                    () -> new BlockEntityType<>(SolarPanelBlockEntity::new,
                            java.util.Set.of(ModBlocks.SOLAR_PANEL.get()), null));

    /** De Battery Port (hoofdstuk 47): het brein van een Power Battery. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.battery.BatteryPortBlockEntity>> BATTERY_PORT =
            BLOCK_ENTITIES.register("battery_port",
                    () -> new BlockEntityType<>(com.senne.imttech.battery.BatteryPortBlockEntity::new,
                            java.util.Set.of(ModBlocks.BATTERY_PORT.get()), null));

    /** De stroomkast: van wie hij is (voor schakelen op afstand). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.energy.PowerCabinetBlockEntity>> POWER_CABINET =
            BLOCK_ENTITIES.register("power_cabinet",
                    () -> new BlockEntityType<>(com.senne.imttech.energy.PowerCabinetBlockEntity::new,
                            java.util.Set.of(ModBlocks.POWER_CABINET.get()), null));

    /** Hoofdstuk 38: de Network Switch (naam, eigenaar, en of hij stroom heeft). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.lan.NetworkSwitchBlockEntity>> NETWORK_SWITCH =
            BLOCK_ENTITIES.register("network_switch",
                    () -> new BlockEntityType<>(com.senne.imttech.lan.NetworkSwitchBlockEntity::new,
                            java.util.Set.of(ModBlocks.NETWORK_SWITCH.get()), null));

    /** Hoofdstuk 112: de Router (naam, eigenaar, en of hij stroom heeft). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.lan.RouterBlockEntity>> ROUTER =
            BLOCK_ENTITIES.register("router",
                    () -> new BlockEntityType<>(com.senne.imttech.lan.RouterBlockEntity::new,
                            java.util.Set.of(ModBlocks.ROUTER.get()), null));

    /** Hoofdstuk 158: de Interdimensional Transmitter (eigenaar, en of hij stroom heeft). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.lan.TransmitterBlockEntity>> INTERDIMENSIONAL_TRANSMITTER =
            BLOCK_ENTITIES.register("interdimensional_transmitter",
                    () -> new BlockEntityType<>(com.senne.imttech.lan.TransmitterBlockEntity::new,
                            java.util.Set.of(ModBlocks.INTERDIMENSIONAL_TRANSMITTER.get()), null));

    /** Hoofdstuk 40: de Computer (naam, eigenaar, en wat de kern erop toestaat). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.computer.ComputerBlockEntity>> COMPUTER =
            BLOCK_ENTITIES.register("computer",
                    () -> new BlockEntityType<>(com.senne.imttech.computer.ComputerBlockEntity::new,
                            java.util.Set.of(ModBlocks.COMPUTER.get()), null));

    /** 19 oktober: de Camera Monitor (wie hem neerzette, en de camera die hier begint). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.security.wall.CameraMonitorBlockEntity>> CAMERA_MONITOR =
            BLOCK_ENTITIES.register("camera_monitor",
                    () -> new BlockEntityType<>(com.senne.imttech.security.wall.CameraMonitorBlockEntity::new,
                            java.util.Set.of(ModBlocks.CAMERA_MONITOR.get()), null));

    /** De schildkoepel-generator: zijn instellingen, schildkracht en of de koepel staat. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DomeGeneratorBlockEntity>> DOME_GENERATOR =
            BLOCK_ENTITIES.register("dome_generator",
                    () -> new BlockEntityType<>(DomeGeneratorBlockEntity::new,
                            java.util.Set.of(ModBlocks.DOME_GENERATOR.get()), null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HoloTableBlockEntity>> HOLO_TABLE =
            BLOCK_ENTITIES.register("holo_table",
                    () -> new BlockEntityType<>(HoloTableBlockEntity::new,
                            java.util.Set.of(ModBlocks.HOLO_TABLE.get()), null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HeatGeneratorBlockEntity>> HEAT_GENERATOR =
            BLOCK_ENTITIES.register("heat_generator",
                    () -> new BlockEntityType<>(HeatGeneratorBlockEntity::new,
                            java.util.Set.of(ModBlocks.HEAT_GENERATOR.get()), null));

    /** Beide torentjes (raket en Raven) gebruiken dezelfde binnenkant. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.turret.TurretBlockEntity>> TURRET =
            BLOCK_ENTITIES.register("turret",
                    () -> new BlockEntityType<>(com.senne.imttech.turret.TurretBlockEntity::new,
                            java.util.Set.of(ModBlocks.ROCKET_TURRET.get(), ModBlocks.RAVEN_TURRET.get(),
                                    ModBlocks.SECURITY_TURRET.get()), null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.security.SecurityCoreBlockEntity>> SECURITY_CORE =
            BLOCK_ENTITIES.register("security_core",
                    () -> new BlockEntityType<>(com.senne.imttech.security.SecurityCoreBlockEntity::new,
                            java.util.Set.of(ModBlocks.SECURITY_CORE.get()), null));

    /** Hoofdstuk 35: de Remote EMP (wie hem plakte, bij welke trigger hij hoort, en wanneer hij afgaat). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.weapons.RemoteChargeBlockEntity>> REMOTE_EMP =
            BLOCK_ENTITIES.register("remote_emp",
                    () -> new BlockEntityType<>(com.senne.imttech.weapons.RemoteChargeBlockEntity::new,
                            java.util.Set.of(ModBlocks.REMOTE_EMP.get()), null));

    /** Hoofdstuk 35: de Remote Frag (hetzelfde, en of de zone al gewaarschuwd is). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.weapons.RemoteChargeBlockEntity>> REMOTE_FRAG =
            BLOCK_ENTITIES.register("remote_frag",
                    () -> new BlockEntityType<>(com.senne.imttech.weapons.RemoteChargeBlockEntity::new,
                            java.util.Set.of(ModBlocks.REMOTE_FRAG.get()), null));

    /** De binnenkant van een Crusher of Compactor (hoofdstuk 11): zijn twee vakjes en hoe ver hij is. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.repair.CrackMachineBlockEntity>> CRACK_MACHINE =
            BLOCK_ENTITIES.register("crack_machine",
                    () -> new BlockEntityType<>(com.senne.imttech.repair.CrackMachineBlockEntity::new,
                            java.util.Set.of(ModBlocks.CRUSHER.get(), ModBlocks.COMPACTOR.get()), null));

    /** De binnenkant van de Polymerizer (hoofdstuk 85): zijn drie vakjes, zijn watertank en hoe ver hij is. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.plastic.PolymerizerBlockEntity>> POLYMERIZER =
            BLOCK_ENTITIES.register("polymerizer",
                    () -> new BlockEntityType<>(com.senne.imttech.plastic.PolymerizerBlockEntity::new,
                            java.util.Set.of(ModBlocks.POLYMERIZER.get()), null));

    /** Hoofdstuk 142: het zeefblok en de Belt hebben een binnenkant. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.resources.SieveBlockEntity>> SIEVE =
            BLOCK_ENTITIES.register("sieve",
                    () -> new BlockEntityType<>(com.senne.imttech.resources.SieveBlockEntity::new,
                            java.util.Set.of(ModBlocks.SIEVE.get()), null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.resources.SmelterBlockEntity>> SMELTER =
            BLOCK_ENTITIES.register("smelter",
                    () -> new BlockEntityType<>(com.senne.imttech.resources.SmelterBlockEntity::new,
                            java.util.Set.of(ModBlocks.SMELTER.get()), null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.resources.CastBlockEntity>> CAST =
            BLOCK_ENTITIES.register("cast",
                    () -> new BlockEntityType<>(com.senne.imttech.resources.CastBlockEntity::new,
                            java.util.Set.of(ModBlocks.CAST.get()), null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.resources.BeltBlockEntity>> BELT =
            BLOCK_ENTITIES.register("belt",
                    () -> new BlockEntityType<>(com.senne.imttech.resources.BeltBlockEntity::new,
                            java.util.Set.of(ModBlocks.BELT.get()), null));

    /** De binnenkant van de Electric Furnace (hoofdstuk 87): zijn twee vakjes, hoe ver hij is en de opgespaarde ervaring. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.furnace.ElectricFurnaceBlockEntity>> ELECTRIC_FURNACE =
            BLOCK_ENTITIES.register("electric_furnace",
                    () -> new BlockEntityType<>(com.senne.imttech.furnace.ElectricFurnaceBlockEntity::new,
                            java.util.Set.of(ModBlocks.ELECTRIC_FURNACE.get()), null));

    /** De bewakingscamera: zijn naam en hoe hij gedraaid en gekanteld is. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.security.CameraBlockEntity>> SECURITY_CAMERA =
            BLOCK_ENTITIES.register("security_camera",
                    () -> new BlockEntityType<>(com.senne.imttech.security.CameraBlockEntity::new,
                            java.util.Set.of(ModBlocks.SECURITY_CAMERA.get()), null));

    /** Hoofdstuk 126: de Alarm Speaker (naam, eigenaar, welk geluid, hoe hard, hoe ver en hoe lang). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.alarm.AlarmSpeakerBlockEntity>> ALARM_SPEAKER =
            BLOCK_ENTITIES.register("alarm_speaker",
                    () -> new BlockEntityType<>(com.senne.imttech.alarm.AlarmSpeakerBlockEntity::new,
                            java.util.Set.of(ModBlocks.ALARM_SPEAKER.get()), null));

    /** Het serverrack: zijn vier vakjes (CPU, RAM, SSD) en of hij meedraait. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.logic.ServerRackBlockEntity>> SERVER_RACK =
            BLOCK_ENTITIES.register("server_rack",
                    () -> new BlockEntityType<>(com.senne.imttech.logic.ServerRackBlockEntity::new,
                            java.util.Set.of(ModBlocks.SERVER_RACK.get()), null));

    /** Een keycardlezer, codepaneel of (hoofdstuk 38) netwerkknop of -hendel: zijn naam en eigenaar. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.logic.InputDeviceBlockEntity>> INPUT_DEVICE =
            BLOCK_ENTITIES.register("input_device",
                    () -> new BlockEntityType<>(com.senne.imttech.logic.InputDeviceBlockEntity::new,
                            java.util.Set.of(ModBlocks.KEYCARD_READER.get(), ModBlocks.CODE_PANEL.get(),
                                    ModBlocks.NETWORK_BUTTON.get(), ModBlocks.NETWORK_LEVER.get(),
                                    ModBlocks.AUTH_CONSOLE.get(),
                                    com.senne.imttech.scanner.ScannerRegistry.FINGERPRINT_SCANNER.get(),
                                    com.senne.imttech.scanner.ScannerRegistry.EYE_SCANNER.get(),
                                    com.senne.imttech.scanner.ScannerRegistry.MOTION_SENSOR.get()), null));

    /** De laptop op een kern: van wie hij is, en wat er al getypt is (de voortgang van de hack). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.security.HackingLaptopBlockEntity>> HACKING_LAPTOP =
            BLOCK_ENTITIES.register("hacking_laptop",
                    () -> new BlockEntityType<>(com.senne.imttech.security.HackingLaptopBlockEntity::new,
                            java.util.Set.of(ModBlocks.HACKING_LAPTOP.get()), null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.workbench.SuitWorkbenchBlockEntity>> SUIT_WORKBENCH =
            BLOCK_ENTITIES.register("suit_workbench",
                    () -> new BlockEntityType<>(com.senne.imttech.workbench.SuitWorkbenchBlockEntity::new,
                            java.util.Set.of(ModBlocks.SUIT_WORKBENCH.get()), null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.arsenal.DroneDockBlockEntity>> DRONE_DOCK =
            BLOCK_ENTITIES.register("drone_dock",
                    () -> new BlockEntityType<>(com.senne.imttech.arsenal.DroneDockBlockEntity::new,
                            java.util.Set.of(ModBlocks.DRONE_DOCK.get()), null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.suit.LandingPadBlockEntity>> LANDING_PAD =
            BLOCK_ENTITIES.register("landing_pad",
                    () -> new BlockEntityType<>(com.senne.imttech.suit.LandingPadBlockEntity::new,
                            java.util.Set.of(ModBlocks.LANDING_PAD.get()), null));

    /** De Arc Lamp: haalt elke tick stroom en zet hem aan of uit (9 oktober). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.light.ArcLampBlockEntity>> ARC_LAMP =
            BLOCK_ENTITIES.register("arc_lamp",
                    () -> new BlockEntityType<>(com.senne.imttech.light.ArcLampBlockEntity::new,
                            java.util.Set.of(ModBlocks.ARC_LAMP.get()), null));

    /** Het I.M.T-relais: van wie het is (13 oktober: alleen de eigenaar kan het bewerken). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.redstone.RelayBlockEntity>> RELAY =
            BLOCK_ENTITIES.register("relay",
                    () -> new BlockEntityType<>(com.senne.imttech.redstone.RelayBlockEntity::new,
                            java.util.Set.of(ModBlocks.RELAY.get()), null));

    /** De relay emitter: van wie hij is, welke relais hij schakelt en hoe (13 oktober). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.redstone.RelayEmitterBlockEntity>> RELAY_EMITTER =
            BLOCK_ENTITIES.register("relay_emitter",
                    () -> new BlockEntityType<>(com.senne.imttech.redstone.RelayEmitterBlockEntity::new,
                            java.util.Set.of(ModBlocks.RELAY_EMITTER.get()), null));

    /** De laserzender: van wie hij is (13 oktober: alleen hij en vertrouwde spelers openen zijn scherm). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.shield.LaserEmitterBlockEntity>> LASER_EMITTER =
            BLOCK_ENTITIES.register("laser_emitter",
                    () -> new BlockEntityType<>(com.senne.imttech.shield.LaserEmitterBlockEntity::new,
                            java.util.Set.of(ModBlocks.LASER_EMITTER.get()), null));

    /** De laserbrug (hoofdstuk 34): van wie hij is (alleen hij en vertrouwde spelers openen zijn scherm). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.shield.LaserBridgeBlockEntity>> LASER_BRIDGE =
            BLOCK_ENTITIES.register("laser_bridge",
                    () -> new BlockEntityType<>(com.senne.imttech.shield.LaserBridgeBlockEntity::new,
                            java.util.Set.of(ModBlocks.LASER_BRIDGE.get()), null));

    /** De vault door (hoofdstuk 167): de motor onthoudt van wie hij is. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.vault.VaultDoorBlockEntity>> VAULT_DOOR =
            BLOCK_ENTITIES.register("vault_door",
                    () -> new BlockEntityType<>(com.senne.imttech.vault.VaultDoorBlockEntity::new,
                            java.util.Set.of(ModBlocks.VAULT_DOOR.get()), null));

    /** De Robot Assembler (hoofdstuk 21): zijn zes vakjes. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.robot.RobotAssemblerBlockEntity>> ROBOT_ASSEMBLER =
            BLOCK_ENTITIES.register("robot_assembler",
                    () -> new BlockEntityType<>(com.senne.imttech.robot.RobotAssemblerBlockEntity::new,
                            java.util.Set.of(ModBlocks.ROBOT_ASSEMBLER.get()), null));

    /** Het Robot Dock (hoofdstuk 21): welke robot hier thuis is. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.robot.RobotDockBlockEntity>> ROBOT_DOCK =
            BLOCK_ENTITIES.register("robot_dock",
                    () -> new BlockEntityType<>(com.senne.imttech.robot.RobotDockBlockEntity::new,
                            java.util.Set.of(ModBlocks.ROBOT_DOCK.get()), null));

    /** Hoofdstuk 26: de instellingen van een Training Start-blok. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.training.TrainingStartBlockEntity>> TRAINING_START =
            BLOCK_ENTITIES.register("training_start",
                    () -> new BlockEntityType<>(com.senne.imttech.training.TrainingStartBlockEntity::new,
                            java.util.Set.of(ModBlocks.TRAINING_START.get()), null));

    /** Hoofdstuk 165a stap 5: wat een spawnblok neerzet (soort, code, route, kaart). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.bouwwereld.SpawnBlockEntity>> SPAWN_BLOCK =
            BLOCK_ENTITIES.register("spawn_block",
                    () -> new BlockEntityType<>(com.senne.imttech.bouwwereld.SpawnBlockEntity::new,
                            java.util.Set.of(ModBlocks.SPAWN_BLOCK.get()), null));

    /** De lijst van een connectorblok (/bw connector). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.bouwwereld.ConnectorBlockEntity>> CONNECTOR_BLOCK =
            BLOCK_ENTITIES.register("connector_block",
                    () -> new BlockEntityType<>(com.senne.imttech.bouwwereld.ConnectorBlockEntity::new,
                            java.util.Set.of(ModBlocks.CONNECTOR_BLOCK.get()), null));

    /** Hoofdstuk 26: het programma van een Training End-blok. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.training.TrainingEndBlockEntity>> TRAINING_END =
            BLOCK_ENTITIES.register("training_end",
                    () -> new BlockEntityType<>(com.senne.imttech.training.TrainingEndBlockEntity::new,
                            java.util.Set.of(ModBlocks.TRAINING_END.get()), null));

    /** Hoofdstuk 26: een Training Goal-blok (meldt zich aan bij TrainingGoals). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.training.TrainingGoalBlockEntity>> TRAINING_GOAL =
            BLOCK_ENTITIES.register("training_goal",
                    () -> new BlockEntityType<>(com.senne.imttech.training.TrainingGoalBlockEntity::new,
                            java.util.Set.of(ModBlocks.TRAINING_GOAL.get()), null));

    /** Hoofdstuk 52: de Gunsmith Table (het pistool dat erop ligt). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.guns.GunsmithTableBlockEntity>> GUNSMITH_TABLE =
            BLOCK_ENTITIES.register("gunsmith_table",
                    () -> new BlockEntityType<>(com.senne.imttech.guns.GunsmithTableBlockEntity::new,
                            java.util.Set.of(ModBlocks.GUNSMITH_TABLE.get()), null));

    /** Hoofdstuk 52: de Reloading Bench (zijn drie vakjes). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.guns.ReloadingBenchBlockEntity>> RELOADING_BENCH =
            BLOCK_ENTITIES.register("reloading_bench",
                    () -> new BlockEntityType<>(com.senne.imttech.guns.ReloadingBenchBlockEntity::new,
                            java.util.Set.of(ModBlocks.RELOADING_BENCH.get()), null));

    /** Hoofdstuk 55: de Laser Workbench (het lasergeweer dat erop ligt). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.weapons.LaserWorkbenchBlockEntity>> LASER_WORKBENCH =
            BLOCK_ENTITIES.register("laser_workbench",
                    () -> new BlockEntityType<>(com.senne.imttech.weapons.LaserWorkbenchBlockEntity::new,
                            java.util.Set.of(ModBlocks.LASER_WORKBENCH.get()), null));

    /** Hoofdstuk 67: het Pegboard (wat erop hangt). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.armory.PegboardBlockEntity>> PEGBOARD =
            BLOCK_ENTITIES.register("pegboard",
                    () -> new BlockEntityType<>(com.senne.imttech.armory.PegboardBlockEntity::new,
                            java.util.Set.of(ModBlocks.PEGBOARD.get()), null));

    /** Hoofdstuk 67: de Ammo Box (wat erin zit). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.senne.imttech.armory.AmmoBoxBlockEntity>> AMMO_BOX =
            BLOCK_ENTITIES.register("ammo_box",
                    () -> new BlockEntityType<>(com.senne.imttech.armory.AmmoBoxBlockEntity::new,
                            java.util.Set.of(ModBlocks.AMMO_BOX.get()), null));
}
