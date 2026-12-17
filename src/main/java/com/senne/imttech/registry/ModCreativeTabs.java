package com.senne.imttech.registry;

import com.senne.imttech.ImtTech;
import com.senne.imttech.imt.ImtData;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * De tien I.M.T-tabbladen in het creative-menu, in deze volgorde: Resources, Equipment, Weapons, Gun Parts, Attachments,
 * Power, Interior, Security, Robots en Datacenter. Elk tabblad komt achter het vorige, het eerste achter het
 * vanilla-tabblad Combat. Een nieuw item moet in precies één tabblad (dat controleert de test
 * {@code every_item_is_in_one_creative_tab}).
 *
 * Eerst waren het er acht (26 oktober). Sinds 13 november (hoofdstuk 104, jouw wens: "holster tot en met utility pouch
 * moet verhuizen naar equipment, al de gun onderdelen (niet mags, bullets) moeten op hun eigen tab 'Gun parts', al de
 * attachments moeten ook op een eigen tab 'Attachments'") staan de holster, de pouches en de rugzakken bij Equipment, en
 * hebben de onderdelen van alle geweren en de attachments elk hun eigen tabblad.
 */
public final class ModCreativeTabs {
    private ModCreativeTabs() {}

    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ImtTech.MODID);

    /** Grondstoffen: de chips en alle upgrades. */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> RESOURCES = tab("resources", CreativeModeTabs.COMBAT,
            () -> new ItemStack(ModItems.COMPUTER_CHIP.get()), (parameters, output) -> {
                output.accept(ModItems.COMPUTER_CHIP.get());
                output.accept(ModItems.RAVEN_CIRCUIT.get());
                // De upgrades voor de bril (in het laadstation)...
                output.accept(ModItems.BATTERY_UPGRADE.get());
                output.accept(ModItems.SCANNER_UPGRADE.get());
                output.accept(ModItems.DRONE_UPGRADE.get());
                // ...en die voor het harnas (in de Suit Workbench).
                output.accept(ModItems.THRUSTER_UPGRADE.get());
                output.accept(ModItems.ARMOR_PLATING.get());
                output.accept(ModItems.LASER_CANNON_CAPACITOR.get());
                output.accept(ModItems.ROCKET_WARHEAD.get());
                output.accept(ModItems.ROCKET_MAGAZINE.get());
                output.accept(ModItems.REPAIR_PASTE.get());
                // De materialen van de vuurwapens (hoofdstuk 52).
                output.accept(ModItems.STEEL_BLEND.get());
                output.accept(ModItems.STEEL_INGOT.get());
                output.accept(ModItems.TITANIUM_BLEND.get());
                output.accept(ModItems.TITANIUM_INGOT.get());
                output.accept(ModItems.POLYMER.get());
                // De grondstoffen van de kabels (hoofdstuk 85).
                output.accept(ModItems.COPPER_WIRE.get());
                output.accept(ModItems.PLASTIC.get());
            });

    /**
     * Wat je draagt of bij je hebt: de bril, het harnas, het raketpakket, de drone en de Illusion Jammer, en sinds
     * hoofdstuk 104 ook de holster, de pouches, de rugzakken en de MOLLE-pouches (die stonden bij Weapons).
     */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> EQUIPMENT = tab("equipment", RESOURCES.getKey(),
            () -> new ItemStack(ModItems.IMT_GLASSES.get()), (parameters, output) -> {
                // Een lege bril (zoals je hem in survival krijgt)...
                output.accept(ModItems.IMT_GLASSES.get());
                // ...en een volledig opgeladen bril, handig om te testen.
                ItemStack charged = new ItemStack(ModItems.IMT_GLASSES.get());
                ImtData.setEnergy(charged, ImtData.getMaxEnergy(charged));
                output.accept(charged);
                output.accept(ModItems.TECH_CHESTPLATE.get());
                output.accept(ModItems.TECH_LEGGINGS.get());
                output.accept(ModItems.TECH_BOOTS.get());
                output.accept(ModItems.ROCKET_PACK.get());
                output.accept(ModItems.DRONE.get());
                output.accept(ModItems.EMP.get());
                // De holster en de pouches (hoofdstuk 52, stap 2).
                output.accept(ModItems.HOLSTER.get());
                output.accept(ModItems.GRENADE_POUCH.get());
                output.accept(ModItems.MAG_POUCH.get());
                // De rugzakken (hoofdstuk 72): olijfgroen, en elk ook in camo; dan de MOLLE-pouches, tot de Utility Pouch.
                for (com.senne.imttech.backpack.BackpackItem.Size size : com.senne.imttech.backpack.BackpackItem.Size.values()) {
                    output.accept(com.senne.imttech.backpack.BackpackRegistry.item(size));
                }
                for (com.senne.imttech.backpack.BackpackItem.Size size : com.senne.imttech.backpack.BackpackItem.Size.values()) {
                    ItemStack camo = new ItemStack(com.senne.imttech.backpack.BackpackRegistry.item(size));
                    camo.set(com.senne.imttech.backpack.BackpackRegistry.CAMO.get(), true);
                    output.accept(camo);
                }
                for (com.senne.imttech.backpack.MolleItem.Kind kind : com.senne.imttech.backpack.MolleItem.Kind.values()) {
                    output.accept(com.senne.imttech.backpack.BackpackRegistry.molle(kind));
                }
                // De body armor (hoofdstuk 109): het vest (antracietgrijs, en in camo) en de vier plates, van zwak naar sterk.
                // Hoofdstuk 111: ervoor de Armor Workbench, waar je ze maakt.
                output.accept(com.senne.imttech.armor.ArmorRegistry.ARMOR_WORKBENCH_ITEM.get());
                output.accept(com.senne.imttech.armor.ArmorRegistry.PLATE_CARRIER.get());
                ItemStack camoVest = new ItemStack(com.senne.imttech.armor.ArmorRegistry.PLATE_CARRIER.get());
                camoVest.set(com.senne.imttech.backpack.BackpackRegistry.CAMO.get(), true);
                output.accept(camoVest);
                for (com.senne.imttech.armor.PlateTier tier : com.senne.imttech.armor.PlateTier.values()) {
                    output.accept(com.senne.imttech.armor.ArmorRegistry.plate(tier));
                }
                // Hoofdstuk 160: het gasmasker en zijn filter.
                output.accept(com.senne.imttech.gas.GasRegistry.GAS_MASK.get());
                output.accept(com.senne.imttech.gas.GasRegistry.GAS_FILTER.get());
            });

    /**
     * De geweren zelf, met hun magazijnen en munitie, de granaten en de ladingen die je op afstand laat afgaan, en de
     * banken. Hun onderdelen staan sinds hoofdstuk 104 bij Gun Parts, hun attachments bij Attachments.
     */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> WEAPONS = tab("weapons", EQUIPMENT.getKey(),
            () -> new ItemStack(ModItems.LASER_RIFLE.get()), (parameters, output) -> {
                // De lasergeweren (hoofdstuk 55: compleet, titanium, met een kern en een volle cel).
                for (com.senne.imttech.weapons.GunType type : com.senne.imttech.weapons.GunType.values()) {
                    output.accept(com.senne.imttech.weapons.LaserGunItem.loaded(type));
                }
                output.accept(ModItems.ION_BLASTER.get());
                output.accept(ModItems.ENERGY_CELL.get());
                for (var bank : new com.senne.imttech.weapons.PowerBankItem[]{ModItems.POWER_BANK_SMALL.get(),
                        ModItems.POWER_BANK_MEDIUM.get(), ModItems.POWER_BANK_LARGE.get()}) {
                    output.accept(bank);
                    output.accept(bank.full());
                }
                output.accept(com.senne.imttech.weapons.EnergyCellItem.withCharge(com.senne.imttech.weapons.EnergyCellItem.FULL));
                output.accept(ModItems.EMP_GRENADE.get());
                output.accept(ModItems.STICKY_EMP_GRENADE.get());
                output.accept(ModItems.FRAG_GRENADE.get());
                output.accept(ModItems.STICKY_FRAG_GRENADE.get());
                output.accept(ModItems.SMOKE_GRENADE.get());
                output.accept(ModItems.FLASHBANG.get());
                output.accept(com.senne.imttech.gas.GasRegistry.POISON_GRENADE.get()); // hoofdstuk 160
                output.accept(ModItems.REMOTE_EMP.get());
                output.accept(ModItems.EMP_TRIGGER.get());
                output.accept(ModItems.REMOTE_FRAG.get());
                output.accept(ModItems.FRAG_TRIGGER.get());
                // De vuurwapens (hoofdstuk 52 en 103): elk wapen geladen, met zijn magazijnen (leeg, vol en het lange).
                for (com.senne.imttech.guns.FirearmType type : com.senne.imttech.guns.FirearmType.values()) {
                    output.accept(com.senne.imttech.guns.FirearmItem.loaded(type, com.senne.imttech.guns.GunMaterial.STEEL));
                    if (!type.tube()) {
                        output.accept(com.senne.imttech.guns.MagazineItem.of(type, 0));
                        output.accept(com.senne.imttech.guns.MagazineItem.of(type, type.capacity()));
                        output.accept(com.senne.imttech.guns.MagazineItem.of(type, true, type.capacity(true)));
                    }
                }
                // De munitie: per kaliber de patroon, de huls en de kogelpunt, en het buskruit.
                for (com.senne.imttech.guns.Caliber caliber : com.senne.imttech.guns.Caliber.values()) {
                    output.accept(caliber.round());
                    output.accept(caliber.casing());
                    output.accept(caliber.bullet());
                }
                output.accept(ModItems.CRUSHED_GUNPOWDER.get());
                // De banken, en de armory (hoofdstuk 67): het Pegboard en de Ammo Box.
                output.accept(ModItems.GUNSMITH_TABLE.get());
                output.accept(ModItems.LASER_WORKBENCH.get());
                output.accept(ModItems.RELOADING_BENCH.get());
                output.accept(ModItems.PEGBOARD.get());
                output.accept(ModItems.AMMO_BOX.get());
            });

    /**
     * Hoofdstuk 104: de onderdelen van alle geweren. Eerst de vuurwapens (per wapen elk onderdeel in elk materiaal waarin
     * het bestaat), dan de lasergeweren (per geweer in titanium en netherite), en de Gun Sling (die gaat er op de
     * Gunsmith Table of de Laser Workbench aan zoals een onderdeel). Magazijnen en munitie staan bij Weapons.
     */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> GUN_PARTS = tab("gun_parts", WEAPONS.getKey(),
            () -> com.senne.imttech.guns.GunPartItem.of(com.senne.imttech.guns.FirearmType.GLOCK_19,
                    com.senne.imttech.guns.GunPart.SLIDE, com.senne.imttech.guns.GunMaterial.STEEL), (parameters, output) -> {
                for (com.senne.imttech.guns.FirearmType type : com.senne.imttech.guns.FirearmType.values()) {
                    for (com.senne.imttech.guns.GunPart part : com.senne.imttech.guns.GunPart.values()) {
                        for (com.senne.imttech.guns.GunMaterial material : com.senne.imttech.guns.GunMaterial.values()) {
                            if (part.accepts(type, material)) {
                                output.accept(com.senne.imttech.guns.GunPartItem.of(type, part, material));
                            }
                        }
                    }
                }
                for (com.senne.imttech.weapons.GunType type : com.senne.imttech.weapons.GunType.values()) {
                    for (com.senne.imttech.weapons.LaserPart part : com.senne.imttech.weapons.LaserPart.wearing()) {
                        for (com.senne.imttech.guns.GunMaterial material : com.senne.imttech.weapons.LaserPart.MATERIALS) {
                            output.accept(com.senne.imttech.weapons.LaserPartItem.of(type, part, material));
                        }
                    }
                }
                output.accept(ModItems.GUN_SLING.get());
            });

    /** Hoofdstuk 104: de attachments van hoofdstuk 103 (kijkers, dempers, grips, de tweepoot en de verlengbuis). */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> ATTACHMENTS = tab("attachments", GUN_PARTS.getKey(),
            () -> new ItemStack(ModItems.attachment(com.senne.imttech.guns.Attachment.RED_DOT)), (parameters, output) -> {
                for (com.senne.imttech.guns.Attachment attachment : com.senne.imttech.guns.Attachment.values()) {
                    output.accept(ModItems.attachment(attachment));
                }
            });

    /** De kabels (stroom, netwerk, PoE) en wat stroom maakt of opslaat. */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> POWER = tab("power", ATTACHMENTS.getKey(),
            () -> new ItemStack(ModItems.SOLAR_PANEL.get()), (parameters, output) -> {
                output.accept(ModItems.CABLE.get());
                output.accept(ModItems.NETWORK_CABLE.get());
                output.accept(ModItems.POE_CABLE.get());
                output.accept(ModItems.SOLAR_PANEL.get());
                // De Power Battery (hoofdstuk 47).
                output.accept(ModItems.BATTERY_CASING.get());
                output.accept(ModItems.BATTERY_GLASS.get());
                output.accept(ModItems.BATTERY_CELL.get());
                output.accept(ModItems.BATTERY_PORT.get());
                output.accept(ModItems.HEAT_GENERATOR.get());
                output.accept(ModItems.POWER_CABINET.get());
                output.accept(ModItems.NETWORK_SWITCH.get());
                output.accept(ModItems.ROUTER.get());
                output.accept(ModItems.INTERDIMENSIONAL_TRANSMITTER.get());
            });

    /** De machines en werkbanken voor in je basis, en het licht en de relais. */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> INTERIOR = tab("interior", POWER.getKey(),
            () -> new ItemStack(ModItems.HOLO_TABLE.get()), (parameters, output) -> {
                output.accept(ModItems.HOLO_TABLE.get());
                output.accept(ModItems.SUIT_WORKBENCH.get());
                output.accept(ModItems.CRUSHER.get());
                output.accept(ModItems.COMPACTOR.get());
                output.accept(ModItems.POLYMERIZER.get());
                output.accept(ModItems.ELECTRIC_FURNACE.get());
                output.accept(ModItems.PUMP.get());
                output.accept(ModItems.SIEVE.get());
                output.accept(ModItems.BELT.get());
                output.accept(ModItems.MESH_STRING.get());
                output.accept(ModItems.MESH_IRON.get());
                output.accept(ModItems.MESH_DIAMOND.get());
                output.accept(ModItems.SMELTER.get());
                output.accept(ModItems.SMELTER_CASING.get());
                output.accept(ModItems.PIPE.get());
                output.accept(ModItems.CAST.get());
                output.accept(com.senne.imttech.resources.MoltenIron.BUCKET.get());
                output.accept(ModItems.CHARGING_STATION.get());
                output.accept(ModItems.DRONE_DOCK.get());
                output.accept(ModItems.LANDING_PAD.get());
                output.accept(ModItems.ARC_LAMP.get());
                output.accept(ModItems.LIGHT_SWITCH.get());
                output.accept(ModItems.RELAY.get());
                output.accept(ModItems.RELAY_EMITTER.get());
                output.accept(ModItems.RELAY_PISTON.get());
                output.accept(ModItems.RELAY_STICKY_PISTON.get());
            });

    /** De beveiliging van je basis (kern, lezers, lasers, torentjes) en wat je nodig hebt om erdoor te komen. */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SECURITY = tab("security", INTERIOR.getKey(),
            () -> new ItemStack(ModItems.KEYCARD_READER.get()), (parameters, output) -> {
                output.accept(ModItems.SECURITY_CORE.get());
                output.accept(ModItems.COMPUTER.get());
                output.accept(ModItems.MONITOR.get());
                output.accept(ModItems.ZONE_MARKER.get());
                output.accept(ModItems.BLOCK_REINFORCER.get());
                output.accept(ModItems.REINFORCEMENT_PLATE.get());
                output.accept(ModItems.HANDCUFFS.get());
                output.accept(ModItems.HANDCUFF_KEY.get());
                output.accept(ModItems.KEYCARD.get());
                output.accept(ModItems.KEYCARD_READER.get());
                output.accept(ModItems.CODE_PANEL.get());
                output.accept(ModItems.AUTH_CONSOLE.get());
                output.accept(ModItems.NETWORK_BUTTON.get());
                output.accept(ModItems.NETWORK_LEVER.get());
                output.accept(ModItems.LASER_EMITTER.get());
                output.accept(ModItems.LASER_BRIDGE.get());
                output.accept(ModItems.VAULT_DOOR.get()); // hoofdstuk 167
                output.accept(ModItems.DOME_GENERATOR.get());
                output.accept(ModItems.SECURITY_CAMERA.get());
                output.accept(ModItems.CAMERA_MONITOR.get());
                output.accept(ModItems.ALARM_SPEAKER.get()); // hoofdstuk 126
                output.accept(ModItems.SECURITY_TURRET.get());
                output.accept(ModItems.ROCKET_TURRET.get());
                output.accept(ModItems.ROCKET_AMMO.get());
                output.accept(ModItems.BYPASS_KIT.get());
                output.accept(ModItems.READER_REMOTE.get());
                output.accept(ModItems.READER_RECEIVER.get());
                output.accept(ModItems.HACKING_LAPTOP.get());
                output.accept(ModItems.PHONE.get());
                output.accept(ModItems.FACE_CHIP.get()); // hoofdstuk 146
                output.accept(ModItems.AI_CHIP.get());
                output.accept(ModItems.PHOTO_CAMERA.get());
                output.accept(ModItems.PHOTO.get());
                output.accept(ModItems.SD_CARD_8GB.get()); // hoofdstuk 130
                output.accept(ModItems.SD_CARD_32GB.get());
                output.accept(ModItems.SD_CARD_128GB.get());
                // Hoofdstuk 164: de e-chest hack: het kristal, een (lege) bloeddruppel en de twee blokken van de machine.
                output.accept(com.senne.imttech.crystal.CrystalRegistry.SOUL_CRYSTAL.get());
                output.accept(com.senne.imttech.crystal.CrystalRegistry.BLOOD_DROP.get());
                output.accept(com.senne.imttech.crystal.CrystalRegistry.CRYSTAL_CRADLE_ITEM.get());
                output.accept(com.senne.imttech.crystal.CrystalRegistry.FOCUS_LASER_ITEM.get());
            });

    /** Eerst alle robotonderdelen, dan alle chips, de training, en daarna de rest voor robots. */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> ROBOTS = tab("robots", SECURITY.getKey(),
            () -> new ItemStack(ModItems.GUARD_ROBOT.get()), (parameters, output) -> {
                // De onderdelen van een guard robot: per stijl hoofd, lijf, armen en benen.
                for (com.senne.imttech.robot.RobotStyle style : com.senne.imttech.robot.RobotStyle.values()) {
                    for (com.senne.imttech.robot.RobotSlot slot : com.senne.imttech.robot.RobotSlot.values()) {
                        output.accept(ModItems.robotPart(slot, style));
                    }
                }
                // De chips: de printplaat en alle modules.
                output.accept(ModItems.ROBOT_CIRCUIT_BOARD.get());
                for (com.senne.imttech.bot.BotModule module : com.senne.imttech.bot.BotModule.values()) {
                    output.accept(ModItems.robotModule(module));
                }
                output.accept(ModItems.TRAINING_START.get());
                output.accept(ModItems.TRAINING_END.get());
                output.accept(ModItems.TRAINING_GOAL.get());
                output.accept(ModItems.ROBOT_ASSEMBLER.get());
                output.accept(ModItems.ROBOT_DOCK.get());
                output.accept(ModItems.GUARD_ROBOT.get());
                output.accept(ModItems.GUARD_DRONE.get());
                // Hoofdstuk 108: de RC Car, zijn controller en zijn boorkoppen.
                output.accept(ModItems.RC_CAR.get());
                output.accept(ModItems.RC_CAR_STORAGE.get()); // hoofdstuk 141
                output.accept(ModItems.RC_CAR_FARMING.get());
                output.accept(ModItems.RC_CONTROLLER.get());
                output.accept(ModItems.IRON_DRILL_HEAD.get());
                output.accept(ModItems.STEEL_DRILL_HEAD.get());
                output.accept(ModItems.TITANIUM_DRILL_HEAD.get());
                output.accept(ModItems.NETHERITE_DRILL_HEAD.get());
                output.accept(ModItems.RC_ROBOT_ARM.get()); // hoofdstuk 118
                // Hoofdstuk 113: het opslagsysteem waar de RC Car voor werkt.
                output.accept(com.senne.imttech.storage.StorageRegistry.STORAGE_INTERFACE_ITEM.get());
                output.accept(com.senne.imttech.storage.StorageRegistry.CHEST_SENSOR_ITEM.get());
                output.accept(com.senne.imttech.mine.MineRegistry.PROXIMITY_MINE_ITEM.get());
                output.accept(com.senne.imttech.scanner.ScannerRegistry.FINGERPRINT_SCANNER_ITEM.get());
                output.accept(com.senne.imttech.scanner.ScannerRegistry.EYE_SCANNER_ITEM.get());
                output.accept(com.senne.imttech.scanner.ScannerRegistry.FINGERPRINT_COPY.get());
                output.accept(com.senne.imttech.scanner.ScannerRegistry.MOTION_SENSOR_ITEM.get());
                output.accept(com.senne.imttech.scanner.ScannerRegistry.EYE_COPY.get());
                output.accept(com.senne.imttech.scanner.ScannerRegistry.CARD_SKIMMER.get());
                output.accept(com.senne.imttech.storage.StorageRegistry.CHARGING_PAD_ITEM.get());
                output.accept(ModItems.SOLDERING_IRON.get());
                output.accept(ModItems.ROBOT_AMMO.get());
                output.accept(ModItems.GUARD_ROBOT_SPAWN_EGG.get());
                output.accept(ModItems.RAVEN_SOLDIER_SPAWN_EGG.get());
            });

    /** Het serverrek en alles wat erin gaat. */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> DATACENTER = tab("datacenter", ROBOTS.getKey(),
            () -> new ItemStack(ModItems.SERVER_RACK.get()), (parameters, output) -> {
                output.accept(ModItems.SERVER_RACK.get());
                output.accept(ModItems.SERVER_CPU.get());
                output.accept(ModItems.SERVER_GPU.get());
                output.accept(ModItems.SERVER_RAM.get());
                output.accept(ModItems.SERVER_SSD.get());
                output.accept(ModItems.SERVER_FAN.get());
            });

    /** Eén tabblad, met als naam {@code itemGroup.imttech.<name>}, direct achter het tabblad {@code after}. */
    private static DeferredHolder<CreativeModeTab, CreativeModeTab> tab(String name, ResourceKey<CreativeModeTab> after,
            Supplier<ItemStack> icon, CreativeModeTab.DisplayItemsGenerator items) {
        return TABS.register(name, () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.imttech." + name))
                .withTabsBefore(after)
                .icon(icon)
                .displayItems(items)
                .build());
    }
}
