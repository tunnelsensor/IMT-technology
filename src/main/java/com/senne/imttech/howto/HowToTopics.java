package com.senne.imttech.howto;

import com.senne.imttech.ImtTech;
import com.senne.imttech.guns.GunPart;
import com.senne.imttech.howto.scenes.DatacenterScenes;
import com.senne.imttech.howto.scenes.DefenceScenes;
import com.senne.imttech.howto.scenes.EquipmentScenes;
import com.senne.imttech.howto.scenes.GrenadeScenes;
import com.senne.imttech.howto.scenes.GunScenes;
import com.senne.imttech.howto.scenes.InteriorItemScenes;
import com.senne.imttech.howto.scenes.InteriorScenes;
import com.senne.imttech.howto.scenes.ScannerScenes;
import com.senne.imttech.mine.MineRegistry;
import com.senne.imttech.scanner.ScannerRegistry;
import com.senne.imttech.howto.scenes.PowerScenes;
import com.senne.imttech.howto.scenes.RobotScenes;
import com.senne.imttech.howto.scenes.SecurityItemScenes;
import com.senne.imttech.howto.scenes.SecurityScenes;
import com.senne.imttech.howto.scenes.SuitScenes;
import com.senne.imttech.howto.scenes.TrainingScenes;
import com.senne.imttech.howto.scenes.WeaponScenes;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.weapons.GunType;
import com.senne.imttech.weapons.LaserPart;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.Nullable;

/**
 * Alle onderwerpen van "How it works" (hoofdstuk 63), in de volgorde van het overzicht, en welke items welk onderwerp
 * openen. Een onderwerp zonder animaties ({@code planned}) staat al in de lijst, zodat de test weet welke items nog aan de
 * beurt komen; in het spel zie je alleen onderwerpen die klaar zijn.
 *
 * Een nieuw item van de mod moet hier ergens in: bij een onderwerp, of in {@link #craftingOnly()} als het alleen in
 * recepten gaat. De test {@code every_item_has_a_how_it_works} controleert dat.
 */
public final class HowToTopics {
    private HowToTopics() {}

    /**
     * Een categorie zonder eigen creative-tabblad: inbreken (hoofdstuk 172 tot 174). In het overzicht een eigen kopje, onderaan
     * (de naam staat in de taalbestanden als itemGroup.imttech.breach).
     */
    public static final String BREACH = "breach";

    /** Alle onderwerpen, per creative-tabblad in de volgorde van de tabbladen. */
    public static final List<HowToTopic> ALL = List.of(
            // ------------------------------------------------------------ Equipment
            topic("glasses", "equipment", "I.M.T glasses", EquipmentScenes::glasses, ModItems.IMT_GLASSES),
            topic("tech_suit", "equipment", "The tech suit", SuitScenes::techSuit, ModItems.TECH_CHESTPLATE, ModItems.TECH_LEGGINGS,
                    ModItems.TECH_BOOTS),
            topic("rocket_pack", "equipment", "Mini rockets", SuitScenes::rocketPack, ModItems.ROCKET_PACK, ModItems.ROCKET_WARHEAD,
                    ModItems.ROCKET_MAGAZINE),
            topic("drones", "equipment", "Drones", SuitScenes::drones, ModItems.DRONE),
            // Het item heette vroeger E.M.P.-zender; in het spel heet het nu Illusion Jammer.
            topic("illusion_jammer", "equipment", "Illusion Jammer", SuitScenes::illusionJammer, ModItems.EMP),
            // Hoofdstuk 104: de holster, de pouches en de rugzakken staan sinds 13 november bij Equipment (eerst Weapons).
            topic("gear", "equipment", "Holster, pouches and slings", WeaponScenes::gear, ModItems.HOLSTER, ModItems.GRENADE_POUCH,
                    ModItems.MAG_POUCH, ModItems.GUN_SLING),
            // Hoofdstuk 72: de militaire rugzakken (en van achteren openen, en het lichaam van een speler), en de MOLLE-pouches.
            topic("backpacks", "equipment", "Military backpacks", com.senne.imttech.howto.scenes.BackpackScenes::backpacks,
                    com.senne.imttech.backpack.BackpackRegistry.ASSAULT_PACK, com.senne.imttech.backpack.BackpackRegistry.PATROL_PACK,
                    com.senne.imttech.backpack.BackpackRegistry.RUCKSACK),
            topic("molle_pouches", "equipment", "MOLLE pouches", com.senne.imttech.howto.scenes.BackpackScenes::molle,
                    com.senne.imttech.backpack.BackpackRegistry.MOLLE_MAG_POUCH, com.senne.imttech.backpack.BackpackRegistry.MOLLE_GRENADE_POUCH,
                    com.senne.imttech.backpack.BackpackRegistry.DUMP_POUCH, com.senne.imttech.backpack.BackpackRegistry.IFAK,
                    com.senne.imttech.backpack.BackpackRegistry.UTILITY_POUCH),
            // Hoofdstuk 109: de body armor, het vest met een plate voor en achter, drie magazijnen en een tekst op je rug; sinds
            // hoofdstuk 111 een tweede animatie over de Armor Workbench.
            topicItems("body_armor", "equipment", "Body armor",
                    scenes(com.senne.imttech.howto.scenes.ArmorScenes::bodyArmor, com.senne.imttech.howto.scenes.ArmorScenes::workbench),
                    () -> concat(List.<Item>of(com.senne.imttech.armor.ArmorRegistry.PLATE_CARRIER.get(),
                                    com.senne.imttech.armor.ArmorRegistry.ARMOR_WORKBENCH_ITEM.get()),
                            Arrays.stream(com.senne.imttech.armor.PlateTier.values())
                                    .map(tier -> (Item) com.senne.imttech.armor.ArmorRegistry.plate(tier)).toList())),
            // ------------------------------------------------------------ Weapons
            topic("laser_guns", "weapons", "Laser guns", WeaponScenes::laserGuns, ModItems.LASER_PISTOL, ModItems.LASER_RIFLE,
                    ModItems.LASER_SNIPER, ModItems.LASER_SHOTGUN, ModItems.ENERGY_CELL),
            topic("ion_blaster", "weapons", "Ion Blaster", WeaponScenes::ionBlaster, ModItems.ION_BLASTER),
            topic("emp_grenades", "weapons", "EMP grenades", GrenadeScenes::emp, ModItems.EMP_GRENADE, ModItems.STICKY_EMP_GRENADE),
            topic("frag_grenades", "weapons", "Frag grenades", GrenadeScenes::frag, ModItems.FRAG_GRENADE, ModItems.STICKY_FRAG_GRENADE),
            topic("smoke_flashbang", "weapons", "Smoke grenade and flashbang", GrenadeScenes::smokeFlash, ModItems.SMOKE_GRENADE,
                    ModItems.FLASHBANG),
            topic("remote_charges", "weapons", "Remote EMP and Remote Frag", GrenadeScenes::remotes, ModItems.REMOTE_EMP,
                    ModItems.EMP_TRIGGER, ModItems.REMOTE_FRAG, ModItems.FRAG_TRIGGER),
            // Hoofdstuk 160: de Poison Grenade en het gasmasker (voor het teruggooien: W op de granaat opent eerst zijn eigen
            // uitleg).
            topic("poison_gas", "weapons", "Poison grenade and gas mask", com.senne.imttech.howto.scenes.GasScenes::poisonGas,
                    com.senne.imttech.gas.GasRegistry.POISON_GRENADE, com.senne.imttech.gas.GasRegistry.GAS_MASK,
                    com.senne.imttech.gas.GasRegistry.GAS_FILTER),
            // Hoofdstuk 69: oprapen en teruggooien, en ladingen verplaatsen (bij elke granaat en lading, na hun eigen uitleg).
            topic("grenade_throwback", "weapons", "Throwing grenades back", GrenadeScenes::throwback, ModItems.EMP_GRENADE,
                    ModItems.STICKY_EMP_GRENADE, ModItems.FRAG_GRENADE, ModItems.STICKY_FRAG_GRENADE, ModItems.SMOKE_GRENADE,
                    ModItems.FLASHBANG, com.senne.imttech.gas.GasRegistry.POISON_GRENADE, ModItems.REMOTE_EMP, ModItems.REMOTE_FRAG),
            // Hoofdstuk 160: elke granaat uit een dispenser.
            topic("grenade_dispenser", "weapons", "Grenades from a dispenser", com.senne.imttech.howto.scenes.GasScenes::dispenser,
                    ModItems.EMP_GRENADE, ModItems.STICKY_EMP_GRENADE, ModItems.FRAG_GRENADE, ModItems.STICKY_FRAG_GRENADE,
                    ModItems.SMOKE_GRENADE, ModItems.FLASHBANG, com.senne.imttech.gas.GasRegistry.POISON_GRENADE),
            topic("glock", "weapons", "Glock 19", WeaponScenes::glock, ModItems.GLOCK_19, ModItems.GLOCK_19_MAGAZINE, ModItems.ROUND_9MM,
                    () -> ModItems.magazine(com.senne.imttech.guns.FirearmType.GLOCK_19, true)),
            // Hoofdstuk 103, stap 9: de vuurwapens van de grote update hebben hun eigen uitleg (wat anders is dan bij de
            // Glock), en de attachments ook. Een lang magazijn opent de uitleg van zijn wapen en die van de attachments.
            topic("mp5_ak47", "weapons", "MP5 and AK-47", GunScenes::automatics, ModItems.MP5, ModItems.MP5_MAGAZINE, ModItems.AK_47,
                    ModItems.AK_47_MAGAZINE, ModItems.ROUND_762,
                    () -> ModItems.magazine(com.senne.imttech.guns.FirearmType.MP5, true),
                    () -> ModItems.magazine(com.senne.imttech.guns.FirearmType.AK_47, true)),
            topic("awp", "weapons", "AWP", GunScenes::awp, ModItems.AWP, ModItems.AWP_MAGAZINE, ModItems.ROUND_338,
                    () -> ModItems.magazine(com.senne.imttech.guns.FirearmType.AWP, true)),
            topic("remington_870", "weapons", "Remington 870", GunScenes::remington, ModItems.REMINGTON_870, ModItems.ROUND_12G),
            topic("reloading", "weapons", "Reloading Bench", WeaponScenes::reloading, ModItems.RELOADING_BENCH, ModItems.CASING_9MM,
                    ModItems.BULLET_9MM, ModItems.CRUSHED_GUNPOWDER, ModItems.ROUND_9MM, ModItems.CASING_762, ModItems.BULLET_762,
                    ModItems.CASING_338, ModItems.BULLET_338, ModItems.CASING_12G, ModItems.BULLET_12G),
            topic("armory", "weapons", "Armory: pegboard and ammo box", com.senne.imttech.howto.scenes.ArmoryScenes::armory,
                    ModItems.PEGBOARD, ModItems.AMMO_BOX),
            // ------------------------------------------------------------ Gun Parts (hoofdstuk 104)
            // Een wapen bouwen uit zijn onderdelen: de vuurwapens op de Gunsmith Table, de lasergeweren op de Laser Workbench.
            topicItems("gunsmith", "gun_parts", "Gunsmith Table", WeaponScenes::gunsmith,
                    () -> concat(Arrays.stream(com.senne.imttech.guns.FirearmType.values())
                                    .flatMap(type -> Arrays.stream(GunPart.values()).map(part -> (Item) ModItems.gunPart(type, part))).toList(),
                            List.<Item>of(ModItems.GUNSMITH_TABLE.get()))),
            topicItems("laser_workbench", "gun_parts", "Laser guns from parts", WeaponScenes::laserWorkbench,
                    () -> concat(laserParts(), List.of(ModItems.LASER_WORKBENCH.get(), ModItems.GUN_SLING.get()))),
            // ------------------------------------------------------------ Attachments (hoofdstuk 104)
            // Een lang magazijn (een eigen item, bij Weapons) opent ook deze uitleg: hij vertelt erover.
            topicItems("attachments", "attachments", "Attachments", scenes(GunScenes::attachments, GunScenes::attachmentsMore),
                    () -> concat(Arrays.stream(com.senne.imttech.guns.Attachment.values())
                                    .map(attachment -> (Item) ModItems.attachment(attachment)).toList(),
                            Arrays.stream(com.senne.imttech.guns.FirearmType.values()).filter(type -> !type.tube())
                                    .map(type -> (Item) ModItems.magazine(type, true)).toList())),
            // ------------------------------------------------------------ Power
            topic("power_battery", "power", "Power Battery", PowerScenes::battery, ModItems.BATTERY_CASING, ModItems.BATTERY_GLASS,
                    ModItems.BATTERY_CELL, ModItems.BATTERY_PORT),
            topic("making_power", "power", "Making power", PowerScenes::makingPower, ModItems.SOLAR_PANEL, ModItems.HEAT_GENERATOR),
            // Hoofdstuk 85: waar de kabels van gemaakt zijn (koperdraad, polymeer, plastic) en de Polymerizer.
            topic("making_cables", "power", "Making cables", PowerScenes::makingCables, ModItems.POLYMERIZER, ModItems.COPPER_WIRE,
                    ModItems.PLASTIC, ModItems.POLYMER),
            // Hoofdstuk 142: de grondstoffenketen, ronde 1 (pomp, zeefblok met mesh, belt).
            topic("sieve_chain", "power", "Sieve chain", com.senne.imttech.howto.scenes.ResourceScenes::sieveChain, ModItems.PUMP,
                    ModItems.SIEVE, ModItems.BELT, ModItems.MESH_STRING, ModItems.MESH_IRON, ModItems.MESH_DIAMOND, ModItems.SMELTER,
                    ModItems.SMELTER_CASING, ModItems.PIPE, ModItems.CAST,
                    com.senne.imttech.resources.MoltenIron.BUCKET),
            // Hoofdstuk 87: de Electric Furnace (smelten op netstroom).
            topic("electric_furnace", "power", "Electric Furnace", PowerScenes::electricFurnace, ModItems.ELECTRIC_FURNACE),
            topic("power_cables", "power", "Power cables", PowerScenes::cables, ModItems.CABLE),
            topic("network_cables", "power", "Network cables and PoE", PowerScenes::network, ModItems.NETWORK_CABLE, ModItems.POE_CABLE,
                    ModItems.NETWORK_SWITCH),
            // Hoofdstuk 112: de Router (het netwerk zonder kabel naar elk apparaat).
            topic("router", "power", "Access Point", PowerScenes::router, ModItems.ROUTER),
            topic("power_cabinet", "power", "The power cabinet", PowerScenes::cabinet, ModItems.POWER_CABINET),
            // ------------------------------------------------------------ Interior
            topic("holo_table", "interior", "Holo table", InteriorItemScenes::holoTable, ModItems.HOLO_TABLE),
            topic("suit_workbench", "interior", "Suit workbench and upgrades", InteriorItemScenes::suitWorkbench,
                    ModItems.SUIT_WORKBENCH, ModItems.THRUSTER_UPGRADE,
                    ModItems.ARMOR_PLATING, ModItems.LASER_CANNON_CAPACITOR, ModItems.ROCKET_WARHEAD, ModItems.ROCKET_MAGAZINE,
                    ModItems.BATTERY_UPGRADE, ModItems.SCANNER_UPGRADE, ModItems.DRONE_UPGRADE),
            topic("repairing_cracks", "interior", "Repairing cracks", InteriorItemScenes::repairingCracks, ModItems.CRUSHER,
                    ModItems.COMPACTOR, ModItems.REPAIR_PASTE, ModItems.CRACKED_BLOCK, ModItems.BLOCK_POWDER),
            topic("charging_station", "interior", "Charging station", InteriorScenes::chargingStation, ModItems.CHARGING_STATION, ModItems.ENERGY_CELL,
                    ModItems.POWER_BANK_SMALL, ModItems.POWER_BANK_MEDIUM, ModItems.POWER_BANK_LARGE),
            topic("landing_pad", "interior", "HomeChargingPad", InteriorItemScenes::landingPad, ModItems.LANDING_PAD),
            topic("arc_lamp", "interior", "Arc Lamp and light switch", InteriorItemScenes::arcLamp, ModItems.ARC_LAMP,
                    ModItems.LIGHT_SWITCH),
            topic("relays", "interior", "Redstone relays", InteriorScenes::relays, ModItems.RELAY, ModItems.RELAY_EMITTER),
            topic("relay_pistons", "interior", "Relay pistons", InteriorScenes::relayPistons, ModItems.RELAY_PISTON,
                    ModItems.RELAY_STICKY_PISTON),
            // ------------------------------------------------------------ Security
            topic("security_core", "security", "Security Core", SecurityScenes::core, ModItems.SECURITY_CORE),
            topic("computer", "security", "Computer and monitor", SecurityItemScenes::computer, ModItems.COMPUTER, ModItems.MONITOR),
            topic("scanners", "security", "Scanners, skimmer and motion sensor", ScannerScenes::scanners,
                    () -> ScannerRegistry.FINGERPRINT_SCANNER_ITEM.get(), () -> ScannerRegistry.EYE_SCANNER_ITEM.get(),
                    () -> ScannerRegistry.MOTION_SENSOR_ITEM.get(), () -> ScannerRegistry.CARD_SKIMMER.get(),
                    () -> ScannerRegistry.FINGERPRINT_COPY.get(), () -> ScannerRegistry.EYE_COPY.get()),
            topic("proximity_mine", "security", "Proximity Mine", ScannerScenes::proximityMine,
                    () -> MineRegistry.PROXIMITY_MINE_ITEM.get()),
            topic("zones", "security", "Protected zones", scenes(DefenceScenes::zones, com.senne.imttech.howto.scenes.MergeScenes::merging), ModItems.ZONE_MARKER),
            topic("block_reinforcer", "security", "Block Reinforcer", SecurityItemScenes::reinforcer, ModItems.BLOCK_REINFORCER,
                    ModItems.REINFORCEMENT_PLATE),
            topic("handcuffs", "security", "Handcuffs", SecurityItemScenes::handcuffs, ModItems.HANDCUFFS, ModItems.HANDCUFF_KEY),
            topic("keycards", "security", "Keycards and readers", SecurityScenes::keycards, ModItems.KEYCARD, ModItems.KEYCARD_READER),
            topic("code_panel", "security", "Code panel", SecurityScenes::codePanel, ModItems.CODE_PANEL),
            // Hoofdstuk 126: de sirene met je eigen geluid.
            topic("alarm_speaker", "security", "Speaker", DefenceScenes::alarm, ModItems.ALARM_SPEAKER),
            topic("auth_console", "security", "Auth codes and the Auth Console", SecurityItemScenes::auth, ModItems.AUTH_CONSOLE),
            topic("network_controls", "security", "Network button and lever", DefenceScenes::networkControls, ModItems.NETWORK_BUTTON, ModItems.NETWORK_LEVER),
            topic("laser_emitter", "security", "Laser gates", SecurityScenes::laserGate, ModItems.LASER_EMITTER),
            topic("laser_bridge", "security", "Laser bridge", DefenceScenes::laserBridge, ModItems.LASER_BRIDGE),
            topic("vault_door", "security", "Vault door", DefenceScenes::vaultDoor, ModItems.VAULT_DOOR),
            topic("shield_dome", "security", "Shield dome", DefenceScenes::dome, ModItems.DOME_GENERATOR),
            topic("cameras", "security", "Cameras and the camera wall", DefenceScenes::cameras, ModItems.SECURITY_CAMERA, ModItems.CAMERA_MONITOR),
            topic("turrets", "security", "Turrets", DefenceScenes::turrets, ModItems.SECURITY_TURRET, ModItems.ROCKET_TURRET, ModItems.ROCKET_AMMO),
            topic("hacking_laptop", "security", "Hacking Laptop", SecurityItemScenes::laptop, ModItems.HACKING_LAPTOP),
            topic("phone", "security", "I.M.T Phone", SecurityItemScenes::phone, ModItems.PHONE),
            // Hoofdstuk 158: één netwerk per kern, IP forwarding (de app Forward) en de Interdimensional Transmitter.
            topic("forwarding", "security", "Forwarding and transmitters", com.senne.imttech.howto.scenes.ForwardScenes::forwarding,
                    ModItems.INTERDIMENSIONAL_TRANSMITTER),
            // Hoofdstuk 146: de face chip, de AI chip, het fototoestel en de foto.
            topic("camera_chips", "security", "Camera chips", SecurityItemScenes::cameraChips, ModItems.FACE_CHIP, ModItems.AI_CHIP,
                    ModItems.PHOTO_CAMERA, ModItems.PHOTO),
            // Hoofdstuk 130: de SD-kaarten (programma's en bestanden doorgeven of verkopen, open of op slot).
            topic("sd_card", "security", "SD Card", SecurityItemScenes::sdCard, ModItems.SD_CARD_8GB, ModItems.SD_CARD_32GB,
                    ModItems.SD_CARD_128GB),
            // ------------------------------------------------------------ Breach (geen creative-tab: een eigen kopje)
            // Hoofdstuk 168: elke manier van inbreken, in deze volgorde.
            topic("breach_frags", BREACH, "Breaking in with frags", com.senne.imttech.howto.scenes.BreachFragScenes::frags,
                    ModItems.FRAG_GRENADE, ModItems.STICKY_FRAG_GRENADE, ModItems.REMOTE_FRAG),
            topic("breach_power", BREACH, "Cutting the power", com.senne.imttech.howto.scenes.BreachFragScenes::power,
                    ModItems.EMP_GRENADE, ModItems.CABLE),
            topic("breach_turrets", BREACH, "Past turrets and cameras", com.senne.imttech.howto.scenes.BreachDefenceScenes::turrets,
                    ModItems.EMP_GRENADE, ModItems.SMOKE_GRENADE),
            topic("breach_guards", BREACH, "Past guards", com.senne.imttech.howto.scenes.BreachDefenceScenes::guards,
                    ModItems.HANDCUFFS, ModItems.FLASHBANG),
            topic("bypass_kit", BREACH, "The Bypass Kit", com.senne.imttech.howto.scenes.BypassKitScenes::bypassKit,
                    ModItems.BYPASS_KIT, ModItems.READER_REMOTE, ModItems.READER_RECEIVER),
            topic("breach_keycard", BREACH, "Stealing a keycard", SecurityItemScenes::pickpocket, ModItems.KEYCARD,
                    ModItems.BYPASS_KIT),
            // Hoofdstuk 164: de e-chest hack (het kristal, het bloed en de machine).
            // Hoofdstuk 168 (jouw antwoord: "Haal de inbreek animaties uit security en zet het in breaking in category").
            topic("echest_hack", BREACH, "The e-chest hack", com.senne.imttech.howto.scenes.CrystalScenes::echestHack,
                    com.senne.imttech.crystal.CrystalRegistry.SOUL_CRYSTAL, com.senne.imttech.crystal.CrystalRegistry.BLOOD_DROP,
                    com.senne.imttech.crystal.CrystalRegistry.CRYSTAL_CRADLE_ITEM, com.senne.imttech.crystal.CrystalRegistry.FOCUS_LASER_ITEM),
            // Hoofdstuk 168: inloggen met een wachtwoord en de hack in twee delen (concepten, nooit het recept).
            topic("breach_password", BREACH, "Logging in with a password", com.senne.imttech.howto.scenes.HackScenes::password,
                    ModItems.HACKING_LAPTOP, ModItems.AUTH_CONSOLE),
            topic("breach_hack_one", BREACH, "Hacking a core: recon and breach", com.senne.imttech.howto.scenes.HackScenes::hackOne,
                    ModItems.HACKING_LAPTOP),
            topic("breach_hack_two", BREACH, "Hacking a core: search and override", com.senne.imttech.howto.scenes.HackScenes::hackTwo,
                    ModItems.HACKING_LAPTOP),
            // Hoofdstuk 172 tot 174 (jouw vraag van 4 december: "doe de how it works uitleg voor de nieuwe hack bij de tab breach").
            // Deze items staan ook al bij hun eigen onderwerp; W op het item opent dat eerste onderwerp.
            topic("breach_pc", BREACH, "Cracking a PC", com.senne.imttech.howto.scenes.BreachScenes::crackPc,
                    ModItems.HACKING_LAPTOP, ModItems.COMPUTER),
            topic("breach_signal", BREACH, "Intercepting a signal", com.senne.imttech.howto.scenes.BreachScenes::signal,
                    ModItems.BYPASS_KIT, ModItems.AUTH_CONSOLE),
            topic("breach_devices", BREACH, "The Bypass Kit on a PC or phone", com.senne.imttech.howto.scenes.BreachScenes::kitOnDevices,
                    ModItems.BYPASS_KIT, ModItems.PHONE),
            // ------------------------------------------------------------ Robots
            topicItems("guard_robot", "robots", "Guard robots", scenes(RobotScenes::build, RobotScenes::program),
                    () -> concat(robotParts(), List.of(ModItems.ROBOT_ASSEMBLER.get(), ModItems.ROBOT_DOCK.get(),
                            ModItems.GUARD_ROBOT.get(), ModItems.ROBOT_AMMO.get()))),
            topicItems("soldering", "robots", "Soldering modules", scenes(RobotScenes::soldering, RobotScenes::modules),
                    () -> concat(ModItems.ROBOT_MODULES.values().stream().map(module -> (Item) module.get()).toList(),
                            List.of(ModItems.ROBOT_CIRCUIT_BOARD.get(), ModItems.SOLDERING_IRON.get()))),
            topic("security_drones", "robots", "Security drones", RobotScenes::drones, ModItems.GUARD_DRONE, ModItems.DRONE_DOCK),
            // Hoofdstuk 108: de RC Car, het autootje dat je programmeert om te mijnen en te bouwen, zijn controller en
            // zijn boorkoppen.
            topic("rc_car", "robots", "RC Car", com.senne.imttech.howto.scenes.CarScenes::rcCar, ModItems.RC_CAR,
                    ModItems.RC_CONTROLLER, ModItems.IRON_DRILL_HEAD, ModItems.STEEL_DRILL_HEAD, ModItems.TITANIUM_DRILL_HEAD,
                    ModItems.NETHERITE_DRILL_HEAD, ModItems.RC_ROBOT_ARM, ModItems.RC_CAR_STORAGE, ModItems.RC_CAR_FARMING),
            // Hoofdstuk 113: het opslagsysteem waar de RC Car voor werkt: de Storage Interface, de Chest Sensor en de
            // Charging Pad.
            topic("storage", "robots", "Storage system", com.senne.imttech.howto.scenes.StorageScenes::storage,
                    com.senne.imttech.storage.StorageRegistry.STORAGE_INTERFACE_ITEM,
                    com.senne.imttech.storage.StorageRegistry.CHEST_SENSOR_ITEM,
                    com.senne.imttech.storage.StorageRegistry.CHARGING_PAD_ITEM),
            topic("training", "robots", "Training", TrainingScenes::training, ModItems.TRAINING_START, ModItems.TRAINING_END,
                    ModItems.TRAINING_GOAL),
            // ------------------------------------------------------------ Datacenter
            topic("server_racks", "datacenter", "Server racks and Logic", DatacenterScenes::racks, ModItems.SERVER_RACK, ModItems.SERVER_CPU,
                    ModItems.SERVER_RAM, ModItems.SERVER_SSD, ModItems.SERVER_GPU),
            topic("datacenter_heat", "datacenter", "Heat and fans", DatacenterScenes::heat, ModItems.SERVER_FAN, ModItems.SERVER_RACK));

    /**
     * Items die alleen in recepten gaan (of alleen voor oude werelden bestaan): bewust geen animatie (mijn invulling bij
     * hoofdstuk 63). De spawn-eieren doen wel iets, maar dat is gewoon vanilla.
     */
    public static Set<Item> craftingOnly() {
        return Set.of(ModItems.COMPUTER_CHIP.get(), ModItems.RAVEN_CIRCUIT.get(), ModItems.STEEL_BLEND.get(),
                ModItems.STEEL_INGOT.get(), ModItems.TITANIUM_BLEND.get(), ModItems.TITANIUM_INGOT.get(),
                ModItems.GUARD_ROBOT_SPAWN_EGG.get(), ModItems.RAVEN_SOLDIER_SPAWN_EGG.get(), ModItems.RAVEN_TURRET.get(),
                ModItems.SPAWN_BLOCK.get(), ModItems.CONNECTOR_BLOCK.get());
    }

    private static @Nullable Map<Item, List<HowToTopic>> byItem;

    /** De onderwerpen van dit item, ook die nog niet klaar zijn. */
    public static List<HowToTopic> allFor(Item item) {
        if (byItem == null) {
            Map<Item, List<HowToTopic>> map = new HashMap<>();
            for (HowToTopic topic : ALL) {
                for (Item each : new HashSet<>(topic.items().get())) {
                    map.computeIfAbsent(each, key -> new ArrayList<>()).add(topic);
                }
            }
            byItem = map;
        }
        return byItem.getOrDefault(item, List.of());
    }

    /** De onderwerpen van dit item die klaar zijn (wat je met W op het item ziet). */
    public static List<HowToTopic> readyFor(Item item) {
        return allFor(item).stream().filter(HowToTopic::ready).toList();
    }

    /** Heeft dit item een animatie die klaar is? */
    public static boolean has(Item item) {
        return !readyFor(item).isEmpty();
    }

    /** Het onderwerp met dit id, of null. */
    public static @Nullable HowToTopic byId(String id) {
        for (HowToTopic topic : ALL) {
            if (topic.id().equals(id)) {
                return topic;
            }
        }
        return null;
    }

    // ================================================================ Lijstjes maken

    private static Component title(String id, String english) {
        return Component.translatableWithFallback("howto." + ImtTech.MODID + ".topic." + id, english);
    }

    @SafeVarargs
    private static HowToTopic topic(String id, String tab, String english, Supplier<List<HowToScene>> scenes,
                                    Supplier<? extends ItemLike>... items) {
        return new HowToTopic(id, tab, title(id, english), list(items), scenes);
    }

    @SafeVarargs
    private static HowToTopic planned(String id, String tab, String english, Supplier<? extends ItemLike>... items) {
        return new HowToTopic(id, tab, title(id, english), list(items), null);
    }

    private static HowToTopic plannedItems(String id, String tab, String english, Supplier<List<Item>> items) {
        return new HowToTopic(id, tab, title(id, english), items, null);
    }

    /** Een onderwerp met animaties, voor een lange lijst items (bv. alle robotonderdelen). */
    private static HowToTopic topicItems(String id, String tab, String english, Supplier<List<HowToScene>> scenes,
                                         Supplier<List<Item>> items) {
        return new HowToTopic(id, tab, title(id, english), items, scenes);
    }

    /** De animaties van een paar onderwerpen na elkaar (bouwen, dan programmeren). */
    @SafeVarargs
    private static Supplier<List<HowToScene>> scenes(Supplier<List<HowToScene>>... parts) {
        return () -> {
            List<HowToScene> out = new ArrayList<>();
            for (Supplier<List<HowToScene>> part : parts) {
                out.addAll(part.get());
            }
            return out;
        };
    }

    @SafeVarargs
    private static Supplier<List<Item>> list(Supplier<? extends ItemLike>... items) {
        return () -> Arrays.stream(items).map(item -> item.get().asItem()).toList();
    }

    private static List<Item> concat(List<Item> a, List<Item> b) {
        List<Item> out = new ArrayList<>(a);
        out.addAll(b);
        return out;
    }

    /** Alle robotonderdelen: per stijl hoofd, lijf, armen en benen. */
    private static List<Item> robotParts() {
        return ModItems.ROBOT_PARTS.values().stream().flatMap(List::stream).map(part -> (Item) part.get()).toList();
    }

    /** Alle onderdelen van de lasergeweren: per geweer de zes onderdelen. */
    private static List<Item> laserParts() {
        List<Item> out = new ArrayList<>();
        for (GunType type : GunType.values()) {
            for (LaserPart part : LaserPart.wearing()) {
                out.add(ModItems.laserPart(type, part));
            }
        }
        return out;
    }
}
