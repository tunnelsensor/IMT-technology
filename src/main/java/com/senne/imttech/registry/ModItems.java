package com.senne.imttech.registry;

import com.senne.imttech.ImtTech;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.imt.ImtGlassesItem;
import com.senne.imttech.imt.UpgradeItem;
import com.senne.imttech.arsenal.DroneItem;
import com.senne.imttech.robot.RobotPartItem;
import com.senne.imttech.robot.RobotSlot;
import com.senne.imttech.robot.RobotStyle;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import com.senne.imttech.suit.RocketPackItem;
import com.senne.imttech.suit.TechSuitItem;
import net.minecraft.world.item.ArmorItem;
import com.senne.imttech.illusion.EmpItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Alle items van de mod.
 */
public final class ModItems {
    private ModItems() {}

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ImtTech.MODID);

    static {
        // C4 bestaat niet meer (26 oktober): C4 van vroeger wordt een Remote Frag, de detonator een Frag Trigger.
        ITEMS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "timed_c4"),
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "remote_frag"));
        ITEMS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "remote_c4"),
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "remote_frag"));
        ITEMS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "detonator"),
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "frag_trigger"));
    }

    /**
     * De bril. Hij zit in het helm-slot (ArmorItem.Type.HELMET) en gaat nooit kapot
     * (geen duurzaamheid ingesteld).
     */
    public static final DeferredItem<ImtGlassesItem> IMT_GLASSES = ITEMS.registerItem("imt_glasses",
            properties -> new ImtGlassesItem(properties),
            new Item.Properties()
                    .stacksTo(1)
                    .rarity(Rarity.EPIC)
                    .fireResistant());

    /** Onderdeel om de bril en het laadstation te craften. */
    /** Hoofdstuk 146: de face chip. Zet hem in een bewakingscamera (rechtsklik): die meldt dan wie hij ziet (when seen:). */
    /** Hoofdstuk 146: de AI chip (een camera die zelf herkent), het fototoestel en de foto waarmee je hem omzeilt. */
    public static final DeferredItem<Item> AI_CHIP = ITEMS.registerSimpleItem("ai_chip");
    public static final DeferredItem<com.senne.imttech.security.PhotoCameraItem> PHOTO_CAMERA = ITEMS.registerItem(
            "photo_camera", com.senne.imttech.security.PhotoCameraItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> PHOTO = ITEMS.registerSimpleItem("photo");
    public static final DeferredItem<Item> FACE_CHIP = ITEMS.registerSimpleItem("face_chip");
    public static final DeferredItem<Item> COMPUTER_CHIP = ITEMS.registerSimpleItem("computer_chip",
            new Item.Properties().rarity(Rarity.UNCOMMON));

    public static final DeferredItem<UpgradeItem> BATTERY_UPGRADE = ITEMS.registerItem("battery_upgrade",
            properties -> new UpgradeItem(UpgradeItem.Type.BATTERY, properties),
            new Item.Properties().stacksTo(16).rarity(Rarity.RARE));

    public static final DeferredItem<UpgradeItem> SCANNER_UPGRADE = ITEMS.registerItem("scanner_upgrade",
            properties -> new UpgradeItem(UpgradeItem.Type.SCANNER, properties),
            new Item.Properties().stacksTo(16).rarity(Rarity.RARE));

    public static final DeferredItem<UpgradeItem> DRONE_UPGRADE = ITEMS.registerItem("drone_upgrade",
            properties -> new UpgradeItem(UpgradeItem.Type.DRONE, properties),
            new Item.Properties().stacksTo(16).rarity(Rarity.RARE));

    public static final DeferredItem<BlockItem> CHARGING_STATION = ITEMS.registerSimpleBlockItem("charging_station",
            ModBlocks.CHARGING_STATION);

    /** Het zonnepaneel: laadt je bril op met daglicht. */
    public static final DeferredItem<BlockItem> SOLAR_PANEL = ITEMS.registerSimpleBlockItem("solar_panel",
            ModBlocks.SOLAR_PANEL);
    // De Power Battery (hoofdstuk 47): wand, glas, cel en poort.
    public static final DeferredItem<BlockItem> BATTERY_CASING = ITEMS.registerSimpleBlockItem("battery_casing", ModBlocks.BATTERY_CASING);
    public static final DeferredItem<BlockItem> BATTERY_GLASS = ITEMS.registerSimpleBlockItem("battery_glass", ModBlocks.BATTERY_GLASS);
    public static final DeferredItem<BlockItem> BATTERY_CELL = ITEMS.registerSimpleBlockItem("battery_cell", ModBlocks.BATTERY_CELL);
    public static final DeferredItem<BlockItem> BATTERY_PORT = ITEMS.registerSimpleBlockItem("battery_port", ModBlocks.BATTERY_PORT);

    /** De warmtegenerator: laadt op brandstof en op de hitte om hem heen. */
    public static final DeferredItem<BlockItem> HEAT_GENERATOR = ITEMS.registerSimpleBlockItem("heat_generator",
            ModBlocks.HEAT_GENERATOR);

    public static final DeferredItem<BlockItem> RELAY = ITEMS.registerSimpleBlockItem("relay", ModBlocks.RELAY);
    public static final DeferredItem<BlockItem> RELAY_EMITTER = ITEMS.registerSimpleBlockItem("relay_emitter", ModBlocks.RELAY_EMITTER);
    /** De stroomkabel voor het stroomnet. */
    /** Een rol stroomkabel: daarmee teken je kabels (zie CableSpoolItem). Vroeger een blok. */
    public static final DeferredItem<com.senne.imttech.energy.CableSpoolItem> CABLE = ITEMS.registerItem("cable",
            properties -> new com.senne.imttech.energy.CableSpoolItem(properties, com.senne.imttech.energy.CableKind.POWER),
            new Item.Properties());
    /** Hoofdstuk 38: een rol netwerkkabel (wit), van de desktop van een Security Core naar zijn apparaten. */
    public static final DeferredItem<com.senne.imttech.energy.CableSpoolItem> NETWORK_CABLE = ITEMS.registerItem("network_cable",
            properties -> new com.senne.imttech.energy.CableSpoolItem(properties, com.senne.imttech.energy.CableKind.NETWORK),
            new Item.Properties());
    /** Hoofdstuk 38: een rol PoE-kabel (groen): stroom en netwerk in één kabel. */
    public static final DeferredItem<com.senne.imttech.energy.CableSpoolItem> POE_CABLE = ITEMS.registerItem("poe_cable",
            properties -> new com.senne.imttech.energy.CableSpoolItem(properties, com.senne.imttech.energy.CableKind.POE),
            new Item.Properties());

    // Fase 11: rayshield (de laserwand zelf heeft geen item: die hoort bij de zenders)
    /** Fase 12: de E.M.P.-zender waarmee je illusies platlegt. */
    public static final DeferredItem<EmpItem> EMP = ITEMS.registerItem("emp",
            EmpItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    /** Een eigen item (hoofdstuk 33): een weggehakte zender met doorgeknipte draden blijft kapot (zie LaserEmitterItem). */
    public static final DeferredItem<com.senne.imttech.shield.LaserEmitterItem> LASER_EMITTER = ITEMS.registerItem("laser_emitter",
            properties -> new com.senne.imttech.shield.LaserEmitterItem(ModBlocks.LASER_EMITTER.get(), properties));
    /** Hoofdstuk 34: de laserbrug (de brugplaten zelf hebben geen item: die horen bij de zender). */
    public static final DeferredItem<BlockItem> LASER_BRIDGE = ITEMS.registerSimpleBlockItem("laser_bridge",
            ModBlocks.LASER_BRIDGE);
    /** Hoofdstuk 167: de vault door (de panelen hebben geen item: die zet de motor zelf neer). */
    public static final DeferredItem<BlockItem> VAULT_DOOR = ITEMS.registerSimpleBlockItem("vault_door",
            ModBlocks.VAULT_DOOR);
    public static final DeferredItem<BlockItem> DOME_GENERATOR = ITEMS.registerSimpleBlockItem("dome_generator",
            ModBlocks.DOME_GENERATOR);
    public static final DeferredItem<BlockItem> POWER_CABINET = ITEMS.registerSimpleBlockItem("power_cabinet",
            ModBlocks.POWER_CABINET, new Item.Properties().rarity(Rarity.UNCOMMON));
    /** Hoofdstuk 38: de Network Switch. */
    public static final DeferredItem<BlockItem> NETWORK_SWITCH = ITEMS.registerSimpleBlockItem("network_switch",
            ModBlocks.NETWORK_SWITCH, new Item.Properties().rarity(Rarity.UNCOMMON));
    /** Hoofdstuk 112: de Router. */
    public static final DeferredItem<BlockItem> ROUTER = ITEMS.registerSimpleBlockItem("router",
            ModBlocks.ROUTER, new Item.Properties().rarity(Rarity.UNCOMMON));
    /** Hoofdstuk 158: de Interdimensional Transmitter. */
    public static final DeferredItem<BlockItem> INTERDIMENSIONAL_TRANSMITTER = ITEMS.registerSimpleBlockItem(
            "interdimensional_transmitter", ModBlocks.INTERDIMENSIONAL_TRANSMITTER, new Item.Properties().rarity(Rarity.RARE));
    /** Hoofdstuk 40: de Computer en de Monitor. */
    public static final DeferredItem<BlockItem> COMPUTER = ITEMS.registerSimpleBlockItem("computer",
            ModBlocks.COMPUTER, new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<BlockItem> MONITOR = ITEMS.registerSimpleBlockItem("monitor",
            ModBlocks.MONITOR, new Item.Properties());
    /** 19 oktober: de Camera Monitor. */
    public static final DeferredItem<BlockItem> CAMERA_MONITOR = ITEMS.registerSimpleBlockItem("camera_monitor",
            ModBlocks.CAMERA_MONITOR, new Item.Properties());
    // ---------------------------------------------------------------- Fase 15: het harnas
    /** De borstplaat: hier zit de reactor, dus hier komt de laser cannon vandaan. */
    // stacksTo(1): het harnas heeft geen duurzaamheid, en dan laat Minecraft het anders tot 64
    // op elkaar stapelen.
    public static final DeferredItem<TechSuitItem> TECH_CHESTPLATE = ITEMS.registerItem("tech_chestplate",
            properties -> new TechSuitItem(ArmorItem.Type.CHESTPLATE, properties),
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    public static final DeferredItem<TechSuitItem> TECH_LEGGINGS = ITEMS.registerItem("tech_leggings",
            properties -> new TechSuitItem(ArmorItem.Type.LEGGINGS, properties),
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    /** De laarzen: hiermee land je zonder schade. */
    public static final DeferredItem<TechSuitItem> TECH_BOOTS = ITEMS.registerItem("tech_boots",
            properties -> new TechSuitItem(ArmorItem.Type.BOOTS, properties),
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    /** Een drone-dock voor je hangar. */
    public static final DeferredItem<BlockItem> DRONE_DOCK = ITEMS.registerSimpleBlockItem("drone_dock",
            ModBlocks.DRONE_DOCK, new Item.Properties().rarity(Rarity.UNCOMMON));
    /** Een landingsplatform voor het harnas. */
    public static final DeferredItem<BlockItem> LANDING_PAD = ITEMS.registerSimpleBlockItem("landing_pad",
            ModBlocks.LANDING_PAD, new Item.Properties().rarity(Rarity.UNCOMMON));
    /** De harnas-werkbank, en de upgrades die je daar in het harnas bouwt. */
    public static final DeferredItem<BlockItem> SUIT_WORKBENCH = ITEMS.registerSimpleBlockItem("suit_workbench",
            ModBlocks.SUIT_WORKBENCH, new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<com.senne.imttech.workbench.SuitModuleItem> THRUSTER_UPGRADE = ITEMS.registerItem(
            "thruster_upgrade", properties -> new com.senne.imttech.workbench.SuitModuleItem(
                    com.senne.imttech.workbench.SuitModuleItem.Kind.THRUSTERS, properties),
            new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<com.senne.imttech.workbench.SuitModuleItem> ARMOR_PLATING = ITEMS.registerItem(
            "armor_plating", properties -> new com.senne.imttech.workbench.SuitModuleItem(
                    com.senne.imttech.workbench.SuitModuleItem.Kind.PLATING, properties),
            new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<com.senne.imttech.workbench.SuitModuleItem> LASER_CANNON_CAPACITOR = ITEMS.registerItem(
            "laser_cannon_capacitor", properties -> new com.senne.imttech.workbench.SuitModuleItem(
                    com.senne.imttech.workbench.SuitModuleItem.Kind.CAPACITOR, properties),
            new Item.Properties().rarity(Rarity.UNCOMMON));
    /** Sterkere mini-raketten (raketkop) en meer per salvo (magazijn); alleen met een raketpakket. */
    public static final DeferredItem<com.senne.imttech.workbench.SuitModuleItem> ROCKET_WARHEAD = ITEMS.registerItem(
            "rocket_warhead", properties -> new com.senne.imttech.workbench.SuitModuleItem(
                    com.senne.imttech.workbench.SuitModuleItem.Kind.WARHEAD, properties),
            new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<com.senne.imttech.workbench.SuitModuleItem> ROCKET_MAGAZINE = ITEMS.registerItem(
            "rocket_magazine", properties -> new com.senne.imttech.workbench.SuitModuleItem(
                    com.senne.imttech.workbench.SuitModuleItem.Kind.MAGAZINE, properties),
            new Item.Properties().rarity(Rarity.RARE));

    /** Mini-raketten voor op de borstplaat (te maken met een Raven-onderdeel). */
    public static final DeferredItem<RocketPackItem> ROCKET_PACK = ITEMS.registerItem("rocket_pack",
            RocketPackItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

    /** Fase 15: de holotafel. */
    public static final DeferredItem<BlockItem> HOLO_TABLE = ITEMS.registerSimpleBlockItem("holo_table",
            ModBlocks.HOLO_TABLE);

    /** Het automatische torentje, en de raketten die je erin stopt. */
    public static final DeferredItem<BlockItem> ROCKET_TURRET = ITEMS.registerSimpleBlockItem("rocket_turret",
            ModBlocks.ROCKET_TURRET, new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<BlockItem> RAVEN_TURRET = ITEMS.registerSimpleBlockItem("raven_turret",
            ModBlocks.RAVEN_TURRET, new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<BlockItem> SECURITY_TURRET = ITEMS.registerSimpleBlockItem("security_turret",
            ModBlocks.SECURITY_TURRET, new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<BlockItem> SECURITY_CAMERA = ITEMS.registerSimpleBlockItem("security_camera",
            ModBlocks.SECURITY_CAMERA, new Item.Properties().rarity(Rarity.UNCOMMON));
    /** Hoofdstuk 126: de Alarm Speaker (afgebroken houdt hij zijn naam, zijn geluid en zijn instellingen). */
    public static final DeferredItem<BlockItem> ALARM_SPEAKER = ITEMS.registerSimpleBlockItem("alarm_speaker",
            ModBlocks.ALARM_SPEAKER, new Item.Properties().rarity(Rarity.UNCOMMON));
    /** De beveiligingskern: weggehakt houdt hij al zijn instellingen (zie SecurityCoreItem). */
    public static final DeferredItem<com.senne.imttech.security.SecurityCoreItem> SECURITY_CORE = ITEMS.registerItem("security_core",
            properties -> new com.senne.imttech.security.SecurityCoreItem(ModBlocks.SECURITY_CORE.get(), properties),
            new Item.Properties().rarity(Rarity.EPIC));
    // ---------------------------------------------------------------- De server (7 oktober)
    public static final DeferredItem<BlockItem> SERVER_RACK = ITEMS.registerSimpleBlockItem("server_rack",
            ModBlocks.SERVER_RACK, new Item.Properties().rarity(Rarity.UNCOMMON));
    /** Een CPU voor een serverrack: de server reageert sneller. */
    public static final DeferredItem<com.senne.imttech.logic.ServerPartItem> SERVER_CPU = ITEMS.registerItem("server_cpu",
            properties -> new com.senne.imttech.logic.ServerPartItem(com.senne.imttech.logic.ServerPartItem.Kind.CPU, properties),
            new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
    /** Een GPU (8 oktober): half zo goed voor Logic, dubbel zo goed voor het brein van I.M.T */
    public static final DeferredItem<com.senne.imttech.logic.ServerPartItem> SERVER_GPU = ITEMS.registerItem("server_gpu",
            properties -> new com.senne.imttech.logic.ServerPartItem(com.senne.imttech.logic.ServerPartItem.Kind.GPU, properties),
            new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
    /** Een fan (8 oktober): koelt het datacenter. */
    public static final DeferredItem<com.senne.imttech.logic.ServerPartItem> SERVER_FAN = ITEMS.registerItem("server_fan",
            properties -> new com.senne.imttech.logic.ServerPartItem(com.senne.imttech.logic.ServerPartItem.Kind.FAN, properties),
            new Item.Properties().stacksTo(16));
    /** Een RAM-latje: meer diagrammen tegelijk bezig. */
    public static final DeferredItem<com.senne.imttech.logic.ServerPartItem> SERVER_RAM = ITEMS.registerItem("server_ram",
            properties -> new com.senne.imttech.logic.ServerPartItem(com.senne.imttech.logic.ServerPartItem.Kind.RAM, properties),
            new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
    /** Een SSD: meer blokjes in je diagrammen. */
    public static final DeferredItem<com.senne.imttech.logic.ServerPartItem> SERVER_SSD = ITEMS.registerItem("server_ssd",
            properties -> new com.senne.imttech.logic.ServerPartItem(com.senne.imttech.logic.ServerPartItem.Kind.SSD, properties),
            new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));

    /** Een keycard: leeg gecraft, op de desktop geschreven (naam, niveau, nummer). */
    public static final DeferredItem<com.senne.imttech.logic.KeycardItem> KEYCARD = ITEMS.registerItem("keycard",
            com.senne.imttech.logic.KeycardItem::new, new Item.Properties().stacksTo(16));
    public static final DeferredItem<BlockItem> KEYCARD_READER = ITEMS.registerSimpleBlockItem("keycard_reader",
            ModBlocks.KEYCARD_READER, new Item.Properties());
    public static final DeferredItem<BlockItem> CODE_PANEL = ITEMS.registerSimpleBlockItem("code_panel",
            ModBlocks.CODE_PANEL, new Item.Properties());
    /** De Auth Console (hoofdstuk 49). */
    public static final DeferredItem<BlockItem> AUTH_CONSOLE = ITEMS.registerSimpleBlockItem("auth_console",
            ModBlocks.AUTH_CONSOLE, new Item.Properties());
    /** De netwerkknop en -hendel (hoofdstuk 38): ze starten je diagram, via een netwerkkabel. */
    public static final DeferredItem<BlockItem> NETWORK_BUTTON = ITEMS.registerSimpleBlockItem("network_button",
            ModBlocks.NETWORK_BUTTON, new Item.Properties());
    public static final DeferredItem<BlockItem> NETWORK_LEVER = ITEMS.registerSimpleBlockItem("network_lever",
            ModBlocks.NETWORK_LEVER, new Item.Properties());
    /** De Bypass Kit (hoofdstuk 12): een keycardlezer of codepaneel hacken met een minigame. */
    public static final DeferredItem<com.senne.imttech.bypass.BypassKitItem> BYPASS_KIT = ITEMS.registerItem("bypass_kit",
            com.senne.imttech.bypass.BypassKitItem::new,
            new Item.Properties().durability(ImtConfig.Bypass.KIT_USES).rarity(Rarity.UNCOMMON));
    /** Hoofdstuk 171: de Reader Remote opent gekraakte keycardlezers (met een Receiver erin) van ver weg. */
    public static final DeferredItem<com.senne.imttech.bypass.ReaderRemoteItem> READER_REMOTE = ITEMS.registerItem("reader_remote",
            com.senne.imttech.bypass.ReaderRemoteItem::new, new Item.Properties());
    /** Hoofdstuk 171: de Reader Receiver: heb je hem bij je als je een lezer kraakt, dan kun je hem aan de draden hangen. */
    public static final DeferredItem<com.senne.imttech.bypass.ReaderReceiverItem> READER_RECEIVER = ITEMS.registerItem("reader_receiver",
            com.senne.imttech.bypass.ReaderReceiverItem::new, new Item.Properties());

    /**
     * De Zone Marker (hoofdstuk 10): linksklik en rechtsklik zetten de twee hoeken van een kubus,
     * sluipen + rechtsklik voegt hem toe aan je zone.
     */
    public static final DeferredItem<com.senne.imttech.security.zone.ZoneMarkerItem> ZONE_MARKER = ITEMS.registerItem(
            "zone_marker", com.senne.imttech.security.zone.ZoneMarkerItem::new, new Item.Properties().stacksTo(1));

    /** Repair Paste (hoofdstuk 11): rechtsklik op een blok met barsten, en ze zijn opgevuld. */
    public static final DeferredItem<com.senne.imttech.breach.RepairPasteItem> REPAIR_PASTE = ITEMS.registerItem(
            "repair_paste", com.senne.imttech.breach.RepairPasteItem::new, new Item.Properties());
    /** De Block Reinforcer (hoofdstuk 44): rechtsklik op een blok, en het is zo sterk als obsidiaan (kost een plaat). */
    public static final DeferredItem<com.senne.imttech.breach.BlockReinforcerItem> BLOCK_REINFORCER = ITEMS.registerItem(
            "block_reinforcer", com.senne.imttech.breach.BlockReinforcerItem::new, new Item.Properties().stacksTo(1));
    /** Een Reinforcement Plate (hoofdstuk 44): wat de Block Reinforcer per blok verbruikt (ijzer en obsidiaan). */
    public static final DeferredItem<Item> REINFORCEMENT_PLATE = ITEMS.registerSimpleItem("reinforcement_plate");
    /** Handboeien (hoofdstuk 48): rechtsklik twee seconden vasthouden op een speler, een Raven-soldaat of een guard robot. */
    public static final DeferredItem<com.senne.imttech.cuffs.HandcuffsItem> HANDCUFFS = ITEMS.registerItem(
            "handcuffs", com.senne.imttech.cuffs.HandcuffsItem::new, new Item.Properties().stacksTo(16));
    /** De sleutel van de handboeien (hoofdstuk 48): rechtsklik op wie geboeid is, en hij is los. */
    public static final DeferredItem<com.senne.imttech.cuffs.HandcuffKeyItem> HANDCUFF_KEY = ITEMS.registerItem(
            "handcuff_key", com.senne.imttech.cuffs.HandcuffKeyItem::new, new Item.Properties().stacksTo(1));
    /** Een gebarsten blok (hoofdstuk 11): wat je overhoudt als je een blok met barsten weghakt. */
    public static final DeferredItem<com.senne.imttech.repair.FromBlockItem> CRACKED_BLOCK = ITEMS.registerItem(
            "cracked_block", properties -> new com.senne.imttech.repair.FromBlockItem(properties,
                    "item.imttech.cracked_block.of", "tooltip.imttech.cracked_block"), new Item.Properties());
    /** Poeder van een blok (hoofdstuk 11): wat de Crusher van een gebarsten blok maakt. */
    public static final DeferredItem<com.senne.imttech.repair.FromBlockItem> BLOCK_POWDER = ITEMS.registerItem(
            "block_powder", properties -> new com.senne.imttech.repair.FromBlockItem(properties,
                    "item.imttech.block_powder.of", "tooltip.imttech.block_powder"), new Item.Properties());
    public static final DeferredItem<BlockItem> CRUSHER = ITEMS.registerSimpleBlockItem("crusher",
            ModBlocks.CRUSHER, new Item.Properties());
    public static final DeferredItem<BlockItem> COMPACTOR = ITEMS.registerSimpleBlockItem("compactor",
            ModBlocks.COMPACTOR, new Item.Properties());
    /** Hoofdstuk 142: de Pomp, het zeefblok, de Belt en de drie zeefmeshes. */
    public static final DeferredItem<BlockItem> PUMP = ITEMS.registerSimpleBlockItem("pump", ModBlocks.PUMP, new Item.Properties());
    public static final DeferredItem<BlockItem> SIEVE = ITEMS.registerSimpleBlockItem("sieve", ModBlocks.SIEVE, new Item.Properties());
    public static final DeferredItem<BlockItem> BELT = ITEMS.registerSimpleBlockItem("belt", ModBlocks.BELT, new Item.Properties());
    public static final DeferredItem<BlockItem> SMELTER = ITEMS.registerSimpleBlockItem("smelter", ModBlocks.SMELTER, new Item.Properties());
    public static final DeferredItem<BlockItem> SMELTER_CASING = ITEMS.registerSimpleBlockItem("smelter_casing", ModBlocks.SMELTER_CASING, new Item.Properties());
    public static final DeferredItem<BlockItem> PIPE = ITEMS.registerSimpleBlockItem("pipe", ModBlocks.PIPE, new Item.Properties());
    public static final DeferredItem<BlockItem> CAST = ITEMS.registerSimpleBlockItem("cast", ModBlocks.CAST, new Item.Properties());
    public static final DeferredItem<Item> MESH_STRING = ITEMS.registerSimpleItem("mesh_string", new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> MESH_IRON = ITEMS.registerSimpleItem("mesh_iron", new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> MESH_DIAMOND = ITEMS.registerSimpleItem("mesh_diamond", new Item.Properties().stacksTo(16));
    /** Hoofdstuk 85: de Polymerizer (kool en water worden polymeer). */
    public static final DeferredItem<BlockItem> POLYMERIZER = ITEMS.registerSimpleBlockItem("polymerizer",
            ModBlocks.POLYMERIZER, new Item.Properties());
    /** Hoofdstuk 87: de Electric Furnace (smelten op netstroom). */
    public static final DeferredItem<BlockItem> ELECTRIC_FURNACE = ITEMS.registerSimpleBlockItem("electric_furnace",
            ModBlocks.ELECTRIC_FURNACE, new Item.Properties());
    /** De Arc Lamp (9 oktober): lichtniveau 100 op netstroom. */
    public static final DeferredItem<BlockItem> ARC_LAMP = ITEMS.registerSimpleBlockItem("arc_lamp",
            ModBlocks.ARC_LAMP, new Item.Properties().rarity(Rarity.UNCOMMON));
    /** Hoofdstuk 166: de relay piston en de plakkerige. */
    public static final DeferredItem<BlockItem> RELAY_PISTON = ITEMS.registerSimpleBlockItem("relay_piston", ModBlocks.RELAY_PISTON);
    public static final DeferredItem<BlockItem> RELAY_STICKY_PISTON = ITEMS.registerSimpleBlockItem("relay_sticky_piston",
            ModBlocks.RELAY_STICKY_PISTON);

    /** De lichtschakelaar (9 oktober): op een kabel; aan = stroom erdoor. */
    public static final DeferredItem<BlockItem> LIGHT_SWITCH = ITEMS.registerSimpleBlockItem("light_switch",
            ModBlocks.LIGHT_SWITCH, new Item.Properties());

    /** De laptop waarmee je de beveiliging van een Biebia's Industries Tower hackt. */
    public static final DeferredItem<com.senne.imttech.security.HackingLaptopItem> HACKING_LAPTOP = ITEMS.registerItem(
            "hacking_laptop", com.senne.imttech.security.HackingLaptopItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    /** De I.M.T Phone (hoofdstuk 50): de desktop van je kern in je zak, met een PIN. */
    public static final DeferredItem<com.senne.imttech.security.PhoneItem> PHONE = ITEMS.registerItem(
            "phone", com.senne.imttech.security.PhoneItem::new, new Item.Properties().stacksTo(1));
    /**
     * Hoofdstuk 130: de SD-kaarten, in drie maten. Je steekt er een in een Security Core of een Computer en kopieert je
     * programma's en bestanden erop (open of op slot), om ze door te geven of te verkopen. Eén per stapel: elke kaart heeft
     * zijn eigen inhoud (op de server, zie SdCards).
     */
    public static final DeferredItem<com.senne.imttech.sdcard.SdCardItem> SD_CARD_8GB = ITEMS.registerItem(
            "sd_card_8gb", properties -> new com.senne.imttech.sdcard.SdCardItem(0, properties),
            new Item.Properties().stacksTo(1));
    public static final DeferredItem<com.senne.imttech.sdcard.SdCardItem> SD_CARD_32GB = ITEMS.registerItem(
            "sd_card_32gb", properties -> new com.senne.imttech.sdcard.SdCardItem(1, properties),
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<com.senne.imttech.sdcard.SdCardItem> SD_CARD_128GB = ITEMS.registerItem(
            "sd_card_128gb", properties -> new com.senne.imttech.sdcard.SdCardItem(2, properties),
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    public static final DeferredItem<Item> ROCKET_AMMO = ITEMS.registerSimpleItem("rocket_ammo",
            new Item.Properties());

    // ---------------------------------------------------------------- Raven

    /** Raven-tech uit de bunker: nodig voor het raketpakket en de torentjes. */
    public static final DeferredItem<Item> RAVEN_CIRCUIT = ITEMS.registerSimpleItem("raven_circuit",
            new Item.Properties().rarity(Rarity.RARE));

    /** Om een Raven-soldaat neer te zetten (creative). */
    public static final DeferredItem<DeferredSpawnEggItem> RAVEN_SOLDIER_SPAWN_EGG = ITEMS.register(
            "raven_soldier_spawn_egg", () -> new DeferredSpawnEggItem(ModEntities.RAVEN_SOLDIER, 0x18191C, 0xCD2020,
                    new Item.Properties()));

    /** Hoofdstuk 21: een guard robot met willekeurige onderdelen (creative). */
    public static final DeferredItem<DeferredSpawnEggItem> GUARD_ROBOT_SPAWN_EGG = ITEMS.register(
            "guard_robot_spawn_egg", () -> new DeferredSpawnEggItem(ModEntities.GUARD_ROBOT, 0x464A50, 0xCDBA8C,
                    new Item.Properties()));

    /**
     * Hoofdstuk 21: de 16 onderdelen van een guard robot, per onderdeel (hoofd, lijf, armen, benen) de vier
     * stijlen op volgorde van RobotStyle. Ze heten "commando_head" tot "super_battle_legs". Ze stapelen niet
     * (16 oktober: "maak al de robot part non stackble"): één onderdeel per vakje.
     */
    public static final Map<RobotSlot, List<DeferredItem<RobotPartItem>>> ROBOT_PARTS = registerRobotParts();

    private static Map<RobotSlot, List<DeferredItem<RobotPartItem>>> registerRobotParts() {
        Map<RobotSlot, List<DeferredItem<RobotPartItem>>> parts = new EnumMap<>(RobotSlot.class);
        for (RobotSlot slot : RobotSlot.values()) {
            List<DeferredItem<RobotPartItem>> styles = new ArrayList<>();
            for (RobotStyle style : RobotStyle.values()) {
                styles.add(ITEMS.registerItem(RobotPartItem.id(slot, style),
                        properties -> new RobotPartItem(properties, slot, style), new Item.Properties().stacksTo(1)));
            }
            parts.put(slot, List.copyOf(styles));
        }
        return parts;
    }

    /** Hoofdstuk 21: de printplaat met 8 pinnen, het brein van een robot. */
    public static final DeferredItem<com.senne.imttech.bot.CircuitBoardItem> ROBOT_CIRCUIT_BOARD = ITEMS.registerItem(
            "robot_circuit_board", com.senne.imttech.bot.CircuitBoardItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    /** Hoofdstuk 21: de werkbank waarop je een guard robot in elkaar zet. */
    public static final DeferredItem<BlockItem> ROBOT_ASSEMBLER = ITEMS.registerSimpleBlockItem("robot_assembler",
            ModBlocks.ROBOT_ASSEMBLER, new Item.Properties().rarity(Rarity.UNCOMMON));

    /** Hoofdstuk 21: het laadstation van een guard robot. */
    public static final DeferredItem<BlockItem> ROBOT_DOCK = ITEMS.registerSimpleBlockItem("robot_dock",
            ModBlocks.ROBOT_DOCK, new Item.Properties());

    /** Hoofdstuk 165a stap 5: het spawnblok (in geen enkel tabblad; in de bouwwereld krijg je het met /bw spawn). */
    public static final DeferredItem<BlockItem> SPAWN_BLOCK = ITEMS.registerSimpleBlockItem("spawn_block",
            ModBlocks.SPAWN_BLOCK, new Item.Properties());

    /** Het connectorblok (in geen enkel tabblad; in de bouwwereld krijg je het met /bw connector). */
    public static final DeferredItem<BlockItem> CONNECTOR_BLOCK = ITEMS.registerSimpleBlockItem("connector_block",
            ModBlocks.CONNECTOR_BLOCK, new Item.Properties());

    /** Hoofdstuk 26: de trainingsblokken. */
    public static final DeferredItem<BlockItem> TRAINING_START = ITEMS.registerSimpleBlockItem("training_start",
            ModBlocks.TRAINING_START, new Item.Properties());
    public static final DeferredItem<BlockItem> TRAINING_END = ITEMS.registerSimpleBlockItem("training_end",
            ModBlocks.TRAINING_END, new Item.Properties());
    public static final DeferredItem<BlockItem> TRAINING_GOAL = ITEMS.registerSimpleBlockItem("training_goal",
            ModBlocks.TRAINING_GOAL, new Item.Properties());

    /** Hoofdstuk 21: een samengestelde guard robot (uit de Robot Assembler); rechtsklik zet hem neer. */
    public static final DeferredItem<com.senne.imttech.robot.GuardRobotItem> GUARD_ROBOT = ITEMS.registerItem(
            "guard_robot", com.senne.imttech.robot.GuardRobotItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    /** Hoofdstuk 25: een security drone die je zelf bouwt (met een printplaat), om op een Drone Dock te zetten. */
    public static final DeferredItem<com.senne.imttech.robot.GuardDroneItem> GUARD_DRONE = ITEMS.registerItem(
            "guard_drone", com.senne.imttech.robot.GuardDroneItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    /**
     * Hoofdstuk 108: de RC Car, het autootje dat je programmeert om te mijnen en te bouwen; rechtsklik zet hem neer.
     * Zijn naam, programma, energiecel en kofferbak zitten in het item (zie RcCarData).
     */
    public static final DeferredItem<com.senne.imttech.car.RcCarItem> RC_CAR = ITEMS.registerItem(
            "rc_car", com.senne.imttech.car.RcCarItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    /** Hoofdstuk 141: de farming RC Car (oogst gewassen) en de storage RC Car (werkt voor het opslagsysteem). */
    public static final DeferredItem<com.senne.imttech.car.RcCarItem> RC_CAR_FARMING = ITEMS.registerItem(
            "rc_car_farming", props -> new com.senne.imttech.car.RcCarItem(props, com.senne.imttech.car.RcKind.FARMING),
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<com.senne.imttech.car.RcCarItem> RC_CAR_STORAGE = ITEMS.registerItem(
            "rc_car_storage", props -> new com.senne.imttech.car.RcCarItem(props, com.senne.imttech.car.RcKind.STORAGE),
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    /** Het auto-item van deze soort. */
    public static Item rcCar(com.senne.imttech.car.RcKind kind) {
        return switch (kind) {
            case FARMING -> RC_CAR_FARMING.get();
            case STORAGE -> RC_CAR_STORAGE.get();
            default -> RC_CAR.get();
        };
    }

    /** Hoofdstuk 108: de RC Controller: de functies van je RC Car van ver starten. */
    public static final DeferredItem<com.senne.imttech.car.RcControllerItem> RC_CONTROLLER = ITEMS.registerItem(
            "rc_controller", com.senne.imttech.car.RcControllerItem::new, new Item.Properties().stacksTo(1));

    /**
     * Hoofdstuk 108: de boorkoppen van de RC Car (zie car/DrillHead): ijzer (de kop van een nieuwe auto, traag), steel,
     * titanium en netherite (zo snel als jij met ijzeren gereedschap). Rechtsklik op de auto met een kop: die zit erop.
     */
    public static final DeferredItem<com.senne.imttech.car.DrillHeadItem> IRON_DRILL_HEAD = drillHead(com.senne.imttech.car.DrillHead.IRON);
    public static final DeferredItem<com.senne.imttech.car.DrillHeadItem> STEEL_DRILL_HEAD = drillHead(com.senne.imttech.car.DrillHead.STEEL);
    public static final DeferredItem<com.senne.imttech.car.DrillHeadItem> TITANIUM_DRILL_HEAD = drillHead(com.senne.imttech.car.DrillHead.TITANIUM);
    public static final DeferredItem<com.senne.imttech.car.DrillHeadItem> NETHERITE_DRILL_HEAD = drillHead(com.senne.imttech.car.DrillHead.NETHERITE);

    private static DeferredItem<com.senne.imttech.car.DrillHeadItem> drillHead(com.senne.imttech.car.DrillHead head) {
        Item.Properties properties = new Item.Properties().stacksTo(16);
        if (head == com.senne.imttech.car.DrillHead.NETHERITE) {
            properties.fireResistant(); // zoals alles van netherite: lava doet hem niets
        }
        return ITEMS.registerItem(head.getSerializedName() + "_drill_head",
                itemProperties -> new com.senne.imttech.car.DrillHeadItem(head, itemProperties), properties);
    }

    /**
     * Hoofdstuk 118: de RC Robot Arm. Zonder arm breekt een RC Car alleen het blok recht voor zich; met deze arm (rechtsklik
     * op de auto) ook hoger, boven en onder zich, en bereikt hij kisten tot vijf blokken hoger (hoofdstuk 121).
     */
    public static final DeferredItem<com.senne.imttech.car.RcRobotArmItem> RC_ROBOT_ARM = ITEMS.registerItem(
            "rc_robot_arm", com.senne.imttech.car.RcRobotArmItem::new, new Item.Properties().stacksTo(16));

    /**
     * Hoofdstuk 22: de modules die je op de printplaat soldeert ("scan_module" tot "camera_module"), en de
     * verbrande module die overblijft na een kortsluiting ("burnt_module").
     */
    public static final Map<com.senne.imttech.bot.BotModule, DeferredItem<com.senne.imttech.bot.BotModuleItem>> ROBOT_MODULES =
            registerModules();

    private static Map<com.senne.imttech.bot.BotModule, DeferredItem<com.senne.imttech.bot.BotModuleItem>> registerModules() {
        Map<com.senne.imttech.bot.BotModule, DeferredItem<com.senne.imttech.bot.BotModuleItem>> modules =
                new EnumMap<>(com.senne.imttech.bot.BotModule.class);
        for (com.senne.imttech.bot.BotModule module : com.senne.imttech.bot.BotModule.values()) {
            modules.put(module, ITEMS.registerItem(module.id() + "_module",
                    properties -> new com.senne.imttech.bot.BotModuleItem(properties, module), new Item.Properties().stacksTo(16)));
        }
        return modules;
    }

    /** Hoofdstuk 22: de soldeerbout (slijt; hoeft alleen in je rugzak). */
    public static final DeferredItem<com.senne.imttech.bot.SolderingIronItem> SOLDERING_IRON = ITEMS.registerItem(
            "soldering_iron", com.senne.imttech.bot.SolderingIronItem::new,
            new Item.Properties().durability(com.senne.imttech.bot.SolderingIronItem.USES));

    /** Hoofdstuk 24: kogels voor de Gun-module (rechtsklik op een robot laadt ze). */
    public static final DeferredItem<com.senne.imttech.bot.RobotAmmoItem> ROBOT_AMMO = ITEMS.registerItem(
            "robot_ammo", com.senne.imttech.bot.RobotAmmoItem::new, new Item.Properties());

    /** Hoofdstuk 24: de Ion Blaster legt robots neer zonder ze kapot te maken (slijt). */
    public static final DeferredItem<com.senne.imttech.robot.IonBlasterItem> ION_BLASTER = ITEMS.registerItem(
            "ion_blaster", com.senne.imttech.robot.IonBlasterItem::new,
            new Item.Properties().durability(com.senne.imttech.robot.IonBlasterItem.USES));

    /** Hoofdstuk 35: de EMP Grenade, een bol die rolt. Schakelt alles in de buurt even uit. */
    public static final DeferredItem<com.senne.imttech.weapons.GrenadeItem> EMP_GRENADE = ITEMS.registerItem(
            "emp_grenade", properties -> new com.senne.imttech.weapons.GrenadeItem(properties,
                    com.senne.imttech.weapons.GrenadeItem.Kind.EMP),
            new Item.Properties());

    /** Hoofdstuk 35: de Sticky EMP Grenade, een halve bol die vastplakt. */
    public static final DeferredItem<com.senne.imttech.weapons.GrenadeItem> STICKY_EMP_GRENADE = ITEMS.registerItem(
            "sticky_emp_grenade", properties -> new com.senne.imttech.weapons.GrenadeItem(properties,
                    com.senne.imttech.weapons.GrenadeItem.Kind.STICKY_EMP),
            new Item.Properties());

    /** Hoofdstuk 35: de Frag Grenade, de EMP-bol als explosief (blaast blokken uit een muur; geen EMP). */
    public static final DeferredItem<com.senne.imttech.weapons.GrenadeItem> FRAG_GRENADE = ITEMS.registerItem(
            "frag_grenade", properties -> new com.senne.imttech.weapons.GrenadeItem(properties,
                    com.senne.imttech.weapons.GrenadeItem.Kind.FRAG),
            new Item.Properties());

    /** Hoofdstuk 35: de Sticky Frag Grenade, de sticky als explosief. */
    public static final DeferredItem<com.senne.imttech.weapons.GrenadeItem> STICKY_FRAG_GRENADE = ITEMS.registerItem(
            "sticky_frag_grenade", properties -> new com.senne.imttech.weapons.GrenadeItem(properties,
                    com.senne.imttech.weapons.GrenadeItem.Kind.STICKY_FRAG),
            new Item.Properties());

    /** Hoofdstuk 35: de Remote EMP (plak hem, en laat hem afgaan met een EMP Trigger). */
    public static final DeferredItem<com.senne.imttech.weapons.RemoteChargeItem> REMOTE_EMP = ITEMS.registerItem("remote_emp",
            properties -> new com.senne.imttech.weapons.RemoteChargeItem(ModBlocks.REMOTE_EMP.get(), properties),
            new Item.Properties().stacksTo(16));

    /** Hoofdstuk 35: de EMP Trigger: rechtsklik laat al zijn Remote EMP's afgaan. */
    public static final DeferredItem<com.senne.imttech.weapons.TriggerItem> EMP_TRIGGER = ITEMS.registerItem(
            "emp_trigger", properties -> new com.senne.imttech.weapons.TriggerItem(
                    com.senne.imttech.weapons.RemoteChargeBlock.Kind.EMP, properties), new Item.Properties());

    /** Hoofdstuk 35 (in plaats van C4): de Remote Frag (plak hem, en laat hem afgaan met een Frag Trigger). */
    public static final DeferredItem<com.senne.imttech.weapons.RemoteChargeItem> REMOTE_FRAG = ITEMS.registerItem("remote_frag",
            properties -> new com.senne.imttech.weapons.RemoteChargeItem(ModBlocks.REMOTE_FRAG.get(), properties),
            new Item.Properties().stacksTo(16));

    /** Hoofdstuk 35 (in plaats van de detonator): de Frag Trigger: rechtsklik laat al zijn Remote Frags afgaan. */
    public static final DeferredItem<com.senne.imttech.weapons.TriggerItem> FRAG_TRIGGER = ITEMS.registerItem(
            "frag_trigger", properties -> new com.senne.imttech.weapons.TriggerItem(
                    com.senne.imttech.weapons.RemoteChargeBlock.Kind.FRAG, properties), new Item.Properties());

    /** Hoofdstuk 35: de energiecel, het magazijn van de lasergeweren (stapelt niet: elke cel heeft zijn eigen lading). */
    public static final DeferredItem<com.senne.imttech.weapons.EnergyCellItem> ENERGY_CELL = ITEMS.registerItem(
            "energy_cell", com.senne.imttech.weapons.EnergyCellItem::new, new Item.Properties());

    /** Hoofdstuk 150: de drie powerbanks om de bril onderweg op te laden. */
    public static final DeferredItem<com.senne.imttech.weapons.PowerBankItem> POWER_BANK_SMALL = ITEMS.registerItem(
            "power_bank_small", p -> new com.senne.imttech.weapons.PowerBankItem(p, com.senne.imttech.weapons.PowerBankItem.Size.SMALL),
            new Item.Properties());
    public static final DeferredItem<com.senne.imttech.weapons.PowerBankItem> POWER_BANK_MEDIUM = ITEMS.registerItem(
            "power_bank_medium", p -> new com.senne.imttech.weapons.PowerBankItem(p, com.senne.imttech.weapons.PowerBankItem.Size.MEDIUM),
            new Item.Properties());
    public static final DeferredItem<com.senne.imttech.weapons.PowerBankItem> POWER_BANK_LARGE = ITEMS.registerItem(
            "power_bank_large", p -> new com.senne.imttech.weapons.PowerBankItem(p, com.senne.imttech.weapons.PowerBankItem.Size.LARGE),
            new Item.Properties());

    /** Hoofdstuk 35: de vier lasergeweren. */
    public static final DeferredItem<com.senne.imttech.weapons.LaserGunItem> LASER_PISTOL = gun(com.senne.imttech.weapons.GunType.PISTOL);
    public static final DeferredItem<com.senne.imttech.weapons.LaserGunItem> LASER_RIFLE = gun(com.senne.imttech.weapons.GunType.RIFLE);
    public static final DeferredItem<com.senne.imttech.weapons.LaserGunItem> LASER_SNIPER = gun(com.senne.imttech.weapons.GunType.SNIPER);
    public static final DeferredItem<com.senne.imttech.weapons.LaserGunItem> LASER_SHOTGUN = gun(com.senne.imttech.weapons.GunType.SHOTGUN);

    private static DeferredItem<com.senne.imttech.weapons.LaserGunItem> gun(com.senne.imttech.weapons.GunType type) {
        return ITEMS.registerItem(type.id, properties -> new com.senne.imttech.weapons.LaserGunItem(properties, type),
                new Item.Properties().rarity(Rarity.UNCOMMON));
    }

    /** Het lasergeweer van deze soort. */
    public static com.senne.imttech.weapons.LaserGunItem laserGun(com.senne.imttech.weapons.GunType type) {
        return switch (type) {
            case PISTOL -> LASER_PISTOL.get();
            case RIFLE -> LASER_RIFLE.get();
            case SNIPER -> LASER_SNIPER.get();
            case SHOTGUN -> LASER_SHOTGUN.get();
        };
    }

    /** Hoofdstuk 35: de Smoke Grenade, een bol die een wolk rook maakt (grijs, of in de kleur van een kleurstof). */
    public static final DeferredItem<com.senne.imttech.weapons.GrenadeItem> SMOKE_GRENADE = ITEMS.registerItem(
            "smoke_grenade", properties -> new com.senne.imttech.weapons.GrenadeItem(properties,
                    com.senne.imttech.weapons.GrenadeItem.Kind.SMOKE),
            new Item.Properties());

    /** Hoofdstuk 35: de Flashbang, een bol die fel flitst (alleen spelers merken het). */
    public static final DeferredItem<com.senne.imttech.weapons.GrenadeItem> FLASHBANG = ITEMS.registerItem(
            "flashbang", properties -> new com.senne.imttech.weapons.GrenadeItem(properties,
                    com.senne.imttech.weapons.GrenadeItem.Kind.FLASH),
            new Item.Properties());

    /** Het item van deze module. */
    public static com.senne.imttech.bot.BotModuleItem robotModule(com.senne.imttech.bot.BotModule module) {
        return ROBOT_MODULES.get(module).get();
    }

    /** Het onderdeel-item van deze soort in deze stijl. */
    public static RobotPartItem robotPart(RobotSlot slot, RobotStyle style) {
        return ROBOT_PARTS.get(slot).get(style.ordinal()).get();
    }

    /** Fase 15: een gebouwde drone. Gebruik hem en hij vliegt naar je arsenaal in een baan. */
    public static final DeferredItem<DroneItem> DRONE = ITEMS.registerItem("drone",
            DroneItem::new, new Item.Properties().rarity(Rarity.UNCOMMON));

    // ================================================================ Vuurwapens (hoofdstuk 52)

    /** Hoofdstuk 52: de Glock 19 (jouw keuze: eerst alleen een Glock, de 19 van de airsoftwinkel). */
    public static final DeferredItem<com.senne.imttech.guns.FirearmItem> GLOCK_19 = ITEMS.registerItem("glock_19",
            properties -> new com.senne.imttech.guns.FirearmItem(properties, com.senne.imttech.guns.FirearmType.GLOCK_19),
            new Item.Properties().rarity(Rarity.UNCOMMON));

    /** Hoofdstuk 52: het magazijn van de Glock 19 (15 patronen, kogel per kogel te vullen). */
    public static final DeferredItem<com.senne.imttech.guns.MagazineItem> GLOCK_19_MAGAZINE = ITEMS.registerItem("glock_19_magazine",
            properties -> new com.senne.imttech.guns.MagazineItem(properties, com.senne.imttech.guns.FirearmType.GLOCK_19, false),
            new Item.Properties());

    /** Hoofdstuk 103 (de grote update): de MP5, en zijn gebogen magazijn van 30 patronen (dezelfde 9mm als de Glock). */
    public static final DeferredItem<com.senne.imttech.guns.FirearmItem> MP5 = ITEMS.registerItem("mp5",
            properties -> new com.senne.imttech.guns.FirearmItem(properties, com.senne.imttech.guns.FirearmType.MP5),
            new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<com.senne.imttech.guns.MagazineItem> MP5_MAGAZINE = ITEMS.registerItem("mp5_magazine",
            properties -> new com.senne.imttech.guns.MagazineItem(properties, com.senne.imttech.guns.FirearmType.MP5, false),
            new Item.Properties());

    /** Hoofdstuk 103, stap 2: de AK-47, en zijn gebogen magazijn van 30 patronen (7.62x39mm, zijn eigen patroon). */
    public static final DeferredItem<com.senne.imttech.guns.FirearmItem> AK_47 = ITEMS.registerItem("ak_47",
            properties -> new com.senne.imttech.guns.FirearmItem(properties, com.senne.imttech.guns.FirearmType.AK_47),
            new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<com.senne.imttech.guns.MagazineItem> AK_47_MAGAZINE = ITEMS.registerItem("ak_47_magazine",
            properties -> new com.senne.imttech.guns.MagazineItem(properties, com.senne.imttech.guns.FirearmType.AK_47, false),
            new Item.Properties());

    /** Hoofdstuk 103, stap 3: de AWP (een grendelgeweer), en zijn magazijn van 5 patronen (.338 Lapua Magnum). */
    public static final DeferredItem<com.senne.imttech.guns.FirearmItem> AWP = ITEMS.registerItem("awp",
            properties -> new com.senne.imttech.guns.FirearmItem(properties, com.senne.imttech.guns.FirearmType.AWP),
            new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<com.senne.imttech.guns.MagazineItem> AWP_MAGAZINE = ITEMS.registerItem("awp_magazine",
            properties -> new com.senne.imttech.guns.MagazineItem(properties, com.senne.imttech.guns.FirearmType.AWP, false),
            new Item.Properties());

    /** Hoofdstuk 103, stap 4: de Remington 870 (een pompgeweer). Hij heeft geen magazijn: de patronen zitten in zijn buis. */
    public static final DeferredItem<com.senne.imttech.guns.FirearmItem> REMINGTON_870 = ITEMS.registerItem("remington_870",
            properties -> new com.senne.imttech.guns.FirearmItem(properties, com.senne.imttech.guns.FirearmType.REMINGTON_870),
            new Item.Properties().rarity(Rarity.UNCOMMON));

    /**
     * Hoofdstuk 103, stap 5 en 6: de attachments (je maakt ze op de Gunsmith Table en zet ze daar op een wapen). Eén item
     * per attachment, met de naam uit {@link com.senne.imttech.guns.Attachment#id}.
     */
    private static final java.util.Map<com.senne.imttech.guns.Attachment, DeferredItem<com.senne.imttech.guns.AttachmentItem>>
            ATTACHMENTS = new java.util.EnumMap<>(com.senne.imttech.guns.Attachment.class);

    static {
        for (com.senne.imttech.guns.Attachment attachment : com.senne.imttech.guns.Attachment.values()) {
            boolean special = attachment == com.senne.imttech.guns.Attachment.SNIPER_SCOPE;
            ATTACHMENTS.put(attachment, ITEMS.registerItem(attachment.id,
                    properties -> new com.senne.imttech.guns.AttachmentItem(properties, attachment),
                    special ? new Item.Properties().rarity(Rarity.UNCOMMON) : new Item.Properties()));
        }
    }

    public static final DeferredItem<com.senne.imttech.guns.AttachmentItem> RED_DOT_SIGHT =
            ATTACHMENTS.get(com.senne.imttech.guns.Attachment.RED_DOT);
    public static final DeferredItem<com.senne.imttech.guns.AttachmentItem> SNIPER_SCOPE =
            ATTACHMENTS.get(com.senne.imttech.guns.Attachment.SNIPER_SCOPE);

    /** Het item van dit attachment. */
    public static com.senne.imttech.guns.AttachmentItem attachment(com.senne.imttech.guns.Attachment attachment) {
        return ATTACHMENTS.get(attachment).get();
    }

    /**
     * Hoofdstuk 52: de zes onderdelen (elk in zijn materialen, zie GunPartItem). Sinds hoofdstuk 103 per wapen: de Glock
     * houdt zijn oude namen ("gun_slide"), de andere wapens heten naar hun wapen ("mp5_slide").
     */
    private static final Map<com.senne.imttech.guns.FirearmType, Map<com.senne.imttech.guns.GunPart, DeferredItem<com.senne.imttech.guns.GunPartItem>>> GUN_PARTS =
            new EnumMap<>(com.senne.imttech.guns.FirearmType.class);

    static {
        for (com.senne.imttech.guns.FirearmType type : com.senne.imttech.guns.FirearmType.values()) {
            Map<com.senne.imttech.guns.GunPart, DeferredItem<com.senne.imttech.guns.GunPartItem>> parts =
                    new EnumMap<>(com.senne.imttech.guns.GunPart.class);
            for (com.senne.imttech.guns.GunPart part : com.senne.imttech.guns.GunPart.values()) {
                parts.put(part, ITEMS.registerItem(part.itemId(type),
                        properties -> new com.senne.imttech.guns.GunPartItem(properties, type, part), new Item.Properties()));
            }
            GUN_PARTS.put(type, parts);
        }
    }

    /** Het onderdeel-item van de Glock. */
    public static com.senne.imttech.guns.GunPartItem gunPart(com.senne.imttech.guns.GunPart part) {
        return gunPart(com.senne.imttech.guns.FirearmType.GLOCK_19, part);
    }

    /** Het onderdeel-item van dit wapen. */
    public static com.senne.imttech.guns.GunPartItem gunPart(com.senne.imttech.guns.FirearmType type,
                                                             com.senne.imttech.guns.GunPart part) {
        return GUN_PARTS.get(type).get(part).get();
    }

    public static com.senne.imttech.guns.FirearmItem firearm(com.senne.imttech.guns.FirearmType type) {
        return switch (type) {
            case GLOCK_19 -> GLOCK_19.get();
            case MP5 -> MP5.get();
            case AK_47 -> AK_47.get();
            case AWP -> AWP.get();
            case REMINGTON_870 -> REMINGTON_870.get();
        };
    }

    /** Het gewone magazijn van dit wapen. */
    public static com.senne.imttech.guns.MagazineItem magazine(com.senne.imttech.guns.FirearmType type) {
        return magazine(type, false);
    }

    /**
     * Hoofdstuk 103, stap 6b: het lange magazijn (de extended mag) van elk wapen met een magazijn. Jouw keuze: "een eigen
     * groter magazijn": een eigen item ("mp5_extended_magazine"), dat je laadt en wisselt zoals het gewone.
     */
    private static final java.util.Map<com.senne.imttech.guns.FirearmType, DeferredItem<com.senne.imttech.guns.MagazineItem>>
            EXTENDED_MAGAZINES = new java.util.EnumMap<>(com.senne.imttech.guns.FirearmType.class);

    static {
        for (com.senne.imttech.guns.FirearmType type : com.senne.imttech.guns.FirearmType.values()) {
            if (!type.tube()) {
                EXTENDED_MAGAZINES.put(type, ITEMS.registerItem(type.id + "_extended_magazine",
                        properties -> new com.senne.imttech.guns.MagazineItem(properties, type, true), new Item.Properties()));
            }
        }
    }

    /** Het magazijn van dit wapen: het gewone, of (hoofdstuk 103) het lange (de extended mag). */
    public static com.senne.imttech.guns.MagazineItem magazine(com.senne.imttech.guns.FirearmType type, boolean extended) {
        if (type.tube()) {
            throw new IllegalArgumentException("De Remington 870 heeft geen magazijn (hij heeft een buis)");
        }
        if (extended) {
            return EXTENDED_MAGAZINES.get(type).get();
        }
        return switch (type) {
            case GLOCK_19 -> GLOCK_19_MAGAZINE.get();
            case MP5 -> MP5_MAGAZINE.get();
            case AK_47 -> AK_47_MAGAZINE.get();
            case AWP -> AWP_MAGAZINE.get();
            case REMINGTON_870 -> throw new IllegalArgumentException("De Remington 870 heeft geen magazijn (hij heeft een buis)");
        };
    }

    /** Alle magazijnen van alle vuurwapens, de gewone en de lange (voor de modellen en het Pegboard). */
    public static java.util.List<com.senne.imttech.guns.MagazineItem> magazines() {
        java.util.List<com.senne.imttech.guns.MagazineItem> all = new java.util.ArrayList<>(java.util.List.of(
                GLOCK_19_MAGAZINE.get(), MP5_MAGAZINE.get(), AK_47_MAGAZINE.get(), AWP_MAGAZINE.get()));
        for (DeferredItem<com.senne.imttech.guns.MagazineItem> extended : EXTENDED_MAGAZINES.values()) {
            all.add(extended.get());
        }
        return all;
    }

    /** Hoofdstuk 103: de patroon, de lege huls en de kogelpunt van dit kaliber. */
    public static Item round(com.senne.imttech.guns.Caliber caliber) {
        return switch (caliber) {
            case MM9 -> ROUND_9MM.get();
            case R762 -> ROUND_762.get();
            case L338 -> ROUND_338.get();
            case G12 -> ROUND_12G.get();
        };
    }

    public static Item casing(com.senne.imttech.guns.Caliber caliber) {
        return switch (caliber) {
            case MM9 -> CASING_9MM.get();
            case R762 -> CASING_762.get();
            case L338 -> CASING_338.get();
            case G12 -> CASING_12G.get();
        };
    }

    public static Item bullet(com.senne.imttech.guns.Caliber caliber) {
        return switch (caliber) {
            case MM9 -> BULLET_9MM.get();
            case R762 -> BULLET_762.get();
            case L338 -> BULLET_338.get();
            case G12 -> BULLET_12G.get();
        };
    }

    /** Hoofdstuk 52: een 9mm-patroon (huls + kogelpunt + Crushed Gunpowder sinds hoofdstuk 76, geperst op de Reloading Bench). */
    public static final DeferredItem<Item> ROUND_9MM = ITEMS.registerSimpleItem("round_9mm", new Item.Properties());
    /** Een lege huls: springt bij elk schot uit het pistool; oprapen met rechtsklik op de grond. */
    public static final DeferredItem<Item> CASING_9MM = ITEMS.registerSimpleItem("casing_9mm", new Item.Properties());
    /** De kogelpunt (koper om lood). */
    public static final DeferredItem<Item> BULLET_9MM = ITEMS.registerSimpleItem("bullet_9mm", new Item.Properties());
    /** Hoofdstuk 103, stap 2: de patroon van de AK-47 (7.62x39mm), zijn lege huls en zijn kogelpunt. */
    public static final DeferredItem<Item> ROUND_762 = ITEMS.registerSimpleItem("round_762", new Item.Properties());
    public static final DeferredItem<Item> CASING_762 = ITEMS.registerSimpleItem("casing_762", new Item.Properties());
    public static final DeferredItem<Item> BULLET_762 = ITEMS.registerSimpleItem("bullet_762", new Item.Properties());
    /** Hoofdstuk 103, stap 3: de patroon van de AWP (.338 Lapua Magnum), zijn lege huls en zijn kogelpunt. */
    public static final DeferredItem<Item> ROUND_338 = ITEMS.registerSimpleItem("round_338", new Item.Properties());
    public static final DeferredItem<Item> CASING_338 = ITEMS.registerSimpleItem("casing_338", new Item.Properties());
    public static final DeferredItem<Item> BULLET_338 = ITEMS.registerSimpleItem("bullet_338", new Item.Properties());
    /** Hoofdstuk 103, stap 4: de hagelpatroon van de Remington 870 (12 Gauge), zijn lege huls en zijn hagel. */
    public static final DeferredItem<Item> ROUND_12G = ITEMS.registerSimpleItem("round_12g", new Item.Properties());
    public static final DeferredItem<Item> CASING_12G = ITEMS.registerSimpleItem("casing_12g", new Item.Properties());
    public static final DeferredItem<Item> BULLET_12G = ITEMS.registerSimpleItem("bullet_12g", new Item.Properties());
    /** Hoofdstuk 76: fijngemalen buskruit uit de Crusher (1 buskruit = 10), één per 9mm-patroon op de Reloading Bench. */
    public static final DeferredItem<com.senne.imttech.guns.CrushedGunpowderItem> CRUSHED_GUNPOWDER = ITEMS.registerItem(
            "crushed_gunpowder", com.senne.imttech.guns.CrushedGunpowderItem::new, new Item.Properties());

    /**
     * Hoofdstuk 52: de materialen. Staal en titanium smelt je uit een blend. Polymeer maakte je van slijm en kool; sinds
     * hoofdstuk 85 maakt de Polymerizer het van kool en water.
     */
    public static final DeferredItem<Item> STEEL_BLEND = ITEMS.registerSimpleItem("steel_blend", new Item.Properties());
    public static final DeferredItem<Item> STEEL_INGOT = ITEMS.registerSimpleItem("steel_ingot", new Item.Properties());
    public static final DeferredItem<Item> TITANIUM_BLEND = ITEMS.registerSimpleItem("titanium_blend", new Item.Properties());
    public static final DeferredItem<Item> TITANIUM_INGOT = ITEMS.registerSimpleItem("titanium_ingot", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> POLYMER = ITEMS.registerSimpleItem("polymer", new Item.Properties());
    /**
     * Hoofdstuk 85 (jouw wens: "een cabel word gemaakt van copper wire en plastic"): koperdraad (de Crusher maakt het van een
     * koperstaaf) en plastic (polymeer, gesmolten in een oven). Ze gaan alleen in de recepten van de kabels.
     */
    public static final DeferredItem<Item> COPPER_WIRE = ITEMS.registerSimpleItem("copper_wire", new Item.Properties());
    public static final DeferredItem<Item> PLASTIC = ITEMS.registerSimpleItem("plastic", new Item.Properties());

    /** Hoofdstuk 52: de Gunsmith Table (het pistool in elkaar slepen) en de Reloading Bench (patronen persen). */
    public static final DeferredItem<BlockItem> GUNSMITH_TABLE = ITEMS.registerSimpleBlockItem("gunsmith_table",
            ModBlocks.GUNSMITH_TABLE, new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<BlockItem> RELOADING_BENCH = ITEMS.registerSimpleBlockItem("reloading_bench",
            ModBlocks.RELOADING_BENCH, new Item.Properties());

    /** Hoofdstuk 52 (stap 2): de holster (één pistool), de granaatpouch en de magazijnpouch. */
    public static final DeferredItem<com.senne.imttech.guns.GearItem> HOLSTER = ITEMS.registerItem("holster",
            properties -> new com.senne.imttech.guns.GearItem(properties, com.senne.imttech.guns.GearItem.Kind.HOLSTER), new Item.Properties());
    public static final DeferredItem<com.senne.imttech.guns.GearItem> GRENADE_POUCH = ITEMS.registerItem("grenade_pouch",
            properties -> new com.senne.imttech.guns.GearItem(properties, com.senne.imttech.guns.GearItem.Kind.GRENADE_POUCH), new Item.Properties());
    public static final DeferredItem<com.senne.imttech.guns.GearItem> MAG_POUCH = ITEMS.registerItem("mag_pouch",
            properties -> new com.senne.imttech.guns.GearItem(properties, com.senne.imttech.guns.GearItem.Kind.MAG_POUCH), new Item.Properties());

    // ================================================================ Lasergeweren uit onderdelen (hoofdstuk 55)

    /** Hoofdstuk 55: de zes onderdelen van elk lasergeweer (elk in titanium of netherite, zie LaserPartItem): 24 items. */
    private static final Map<com.senne.imttech.weapons.GunType, Map<com.senne.imttech.weapons.LaserPart, DeferredItem<com.senne.imttech.weapons.LaserPartItem>>> LASER_PARTS =
            new EnumMap<>(com.senne.imttech.weapons.GunType.class);

    static {
        for (com.senne.imttech.weapons.GunType type : com.senne.imttech.weapons.GunType.values()) {
            Map<com.senne.imttech.weapons.LaserPart, DeferredItem<com.senne.imttech.weapons.LaserPartItem>> parts =
                    new EnumMap<>(com.senne.imttech.weapons.LaserPart.class);
            for (com.senne.imttech.weapons.LaserPart part : com.senne.imttech.weapons.LaserPart.wearing()) {
                parts.put(part, ITEMS.registerItem(part.itemId(type),
                        properties -> new com.senne.imttech.weapons.LaserPartItem(properties, type, part),
                        new Item.Properties().rarity(Rarity.RARE)));
            }
            LASER_PARTS.put(type, parts);
        }
    }

    public static com.senne.imttech.weapons.LaserPartItem laserPart(com.senne.imttech.weapons.GunType type,
                                                                   com.senne.imttech.weapons.LaserPart part) {
        return LASER_PARTS.get(type).get(part).get();
    }

    /** Hoofdstuk 55: de Gun Sling, die je op de Laser Workbench aan een rifle, sniper of shotgun hangt. */
    public static final DeferredItem<com.senne.imttech.weapons.GunSlingItem> GUN_SLING = ITEMS.registerItem("gun_sling",
            com.senne.imttech.weapons.GunSlingItem::new, new Item.Properties());

    /** Hoofdstuk 55: de Laser Workbench (een lasergeweer in elkaar slepen, de Nether Star en de sling erin). */
    public static final DeferredItem<BlockItem> LASER_WORKBENCH = ITEMS.registerSimpleBlockItem("laser_workbench",
            ModBlocks.LASER_WORKBENCH, new Item.Properties().rarity(Rarity.RARE));

    // ================================================================ De armory (hoofdstuk 67)

    /** Hoofdstuk 67: het Pegboard (wapens en uitrusting aan de muur hangen). */
    public static final DeferredItem<BlockItem> PEGBOARD = ITEMS.registerSimpleBlockItem("pegboard",
            ModBlocks.PEGBOARD, new Item.Properties());
    /** Hoofdstuk 67: de Ammo Box. Afgebroken houdt hij zijn inhoud (zoals een shulkerdoos), dus hooguit 16 op een stapel. */
    public static final DeferredItem<BlockItem> AMMO_BOX = ITEMS.registerSimpleBlockItem("ammo_box",
            ModBlocks.AMMO_BOX, new Item.Properties().stacksTo(16));
}
