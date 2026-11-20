package com.senne.imttech.client.dev;

import com.senne.imttech.armor.PlateTier;
import com.senne.imttech.backpack.BackpackItem;
import com.senne.imttech.client.LaserCannonControl;
import com.senne.imttech.guns.Attachment;
import com.senne.imttech.guns.FirearmItem;
import com.senne.imttech.guns.FirearmType;
import com.senne.imttech.guns.Gear;
import com.senne.imttech.guns.GearItem;
import com.senne.imttech.guns.GunMaterial;
import com.senne.imttech.guns.MagazineItem;
import com.senne.imttech.holo.HoloMode;
import com.senne.imttech.holo.HoloTableBlockEntity;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.workbench.HoloPiece;
import com.senne.imttech.workbench.SuitWorkbenchBlockEntity;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.phys.Vec3;

/**
 * De bugs uit hoofdstuk 139 die je moet ZIEN ({@code gradlew runVisualCheck -Ponly=bugs139}). De foto's heten b139_...:
 * <ol>
 *   <li>01: het keuzescherm van de magazijnpouch met extended magazijnen ("33 / 33", niet "33 / 15");</li>
 *   <li>02: het QUICKDRAW-wiel met een Glock met een extended magazijn (het magazijn blijft binnen de tegel);</li>
 *   <li>03: de melding over de beschermde zone, over twee regels (ook op een smal scherm);</li>
 *   <li>04: Bram met een AWP aan zijn sling, zonder rugzak en over elke rugzak, van opzij en van achteren;</li>
 *   <li>05: vliegen en recht naar beneden kijken (geen vlammen in je eigen ogen; met F5 wel);</li>
 *   <li>06: het harnas, dunner: van voren, van achteren, van opzij, en je arm in je eigen beeld;</li>
 *   <li>08: de harnas-werkbank zonder stroom (geen hologram) en met stroom, met een kist erachter;</li>
 *   <li>09: de holotafel met de satelliet, met kisten erachter.</li>
 * </ol>
 * Bram is een nep-speler; aan het eind gaat hij weer weg (zoals in GunScaleTour).
 */
final class Bugs139Tour {
    private Bugs139Tour() {}

    /** Het veldje (de vloer): ver van de andere veldjes van de rondleiding. */
    static final BlockPos YARD = new BlockPos(-760, -61, -120);

    static void tour(DevScript t) {
        BlockPos y = YARD;
        double cx = y.getX() + 0.5;
        double floor = y.getY() + 1;
        double cz = y.getZ() + 0.5;
        t.view(0, cx, floor, cz, 180, 0);
        t.waitUntil(600, () -> VisualCheck.raidLeaveTicking(y));
        t.onServer(5, Bugs139Tour::buildYard);
        t.camera(0, CameraType.FIRST_PERSON);

        // ---- 06: het harnas op Bram, van voren, van achteren en van opzij (ingezoomd, zonder HUD).
        Vec3 bram = new Vec3(cx, floor, cz);
        t.step(0, () -> Minecraft.getInstance().options.hideGui = true);
        t.step(0, () -> Minecraft.getInstance().options.fov().set(30));
        t.onServer(0, player -> bram(player, bram));
        t.onServer(4, player -> wear(player, true, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
        // Bram kijkt naar het westen (-x): van voren is dus vanaf het westen.
        viewAt(t, 6, bram.add(-4.6, 1.3, 0.0), bram.add(0, 1.0, 0));
        t.shot(14, "b139_06a_suit_front");
        viewAt(t, 0, bram.add(4.6, 1.3, 0.0), bram.add(0, 1.0, 0));
        t.shot(10, "b139_06b_suit_back");
        viewAt(t, 0, bram.add(0.0, 1.3, -4.6), bram.add(0, 1.0, 0));
        t.shot(10, "b139_06c_suit_side");
        viewAt(t, 0, bram.add(-3.0, 2.6, -2.6), bram.add(0, 1.0, 0));
        t.shot(10, "b139_06d_suit_from_above");

        // ---- 04: de AWP (met kijker en demper, zoals op jouw foto) aan de sling op zijn rug.
        String[] names = {"nopack", "assault", "patrol", "rucksack", "rucksack_pouches", "vest_patrol", "nosuit_rucksack"};
        for (int i = 0; i < names.length; i++) {
            int set = i;
            t.onServer(4, player -> wearSet(player, set));
            viewAt(t, 4, bram.add(0.0, 1.3, -5.2), bram.add(0.15, 1.0, 0));
            t.shot(12, "b139_04" + (char) ('a' + i) + "_" + names[i] + "_side");
            viewAt(t, 0, bram.add(5.2, 1.4, 0.0), bram.add(0, 1.0, 0));
            t.shot(10, "b139_04" + (char) ('a' + i) + "_" + names[i] + "_back");
        }
        t.onServer(0, Bugs139Tour::bramGone);
        t.step(0, () -> Minecraft.getInstance().options.fov().set(70));
        t.step(0, () -> Minecraft.getInstance().options.hideGui = false);

        // ---- 09: de holotafel met de satelliet, met kisten erachter (jouw screenshot).
        t.onServer(0, Bugs139Tour::buildHoloCorner);
        t.step(0, () -> Minecraft.getInstance().options.hideGui = true);
        BlockPos table = y.offset(-6, 1, -5);
        viewAt(t, 30, Vec3.atCenterOf(table).add(0.0, 1.0, 3.2), Vec3.atCenterOf(table).add(0, 1.3, 0));
        t.shot(60, "b139_09a_satellite_before_chests");
        viewAt(t, 0, Vec3.atCenterOf(table).add(1.6, 0.9, 2.6), Vec3.atCenterOf(table).add(0, 1.3, 0));
        t.shot(12, "b139_09b_satellite_before_chests_angle");
        // De drones in je arsenaal: ook die zweven voor de kisten.
        t.onServer(0, player -> {
            if (player.serverLevel().getBlockEntity(table) instanceof HoloTableBlockEntity holo) {
                holo.setMode(HoloMode.ARSENAL);
            }
        });
        t.shot(30, "b139_09c_arsenal_before_chests");

        // ---- 08: de werkbank zonder stroom (geen hologram), en met stroom (het blauwe stuk, met een kist erachter).
        BlockPos bench = y.offset(6, 1, -5);
        t.step(0, () -> Minecraft.getInstance().options.hideGui = false);
        viewAt(t, 0, Vec3.atCenterOf(bench).add(0.0, 1.2, 3.4), Vec3.atCenterOf(bench).add(0, 1.2, 0));
        t.shot(30, "b139_08a_workbench_no_power");
        viewAt(t, 0, Vec3.atCenterOf(bench).add(0.0, 1.2, 3.4), Vec3.atCenterOf(bench).add(0, 0.2, 0));
        t.shot(12, "b139_08b_workbench_no_power_card");
        t.onServer(0, player -> {
            ServerLevel level = player.serverLevel();
            level.setBlockAndUpdate(bench.east(), ModBlocks.HEAT_GENERATOR.get().defaultBlockState());
            if (level.getBlockEntity(bench.east()) instanceof com.senne.imttech.station.ChargerBlockEntity generator) {
                generator.fill(200_000);
            }
        });
        viewAt(t, 0, Vec3.atCenterOf(bench).add(0.0, 1.2, 3.4), Vec3.atCenterOf(bench).add(0, 1.2, 0));
        t.shot(40, "b139_08c_workbench_power_hologram_before_chest");

        // ---- 03: de melding over de beschermde zone (de echte tekst, met de naam van de eigenaar).
        t.stand(0, cx, floor, cz + 4, 180, 0);
        t.onServer(10, player -> player.displayClientMessage(Component.translatable("security.imttech.msg.in_zone",
                "tunnelsensor").withStyle(ChatFormatting.RED), true));
        t.shot(6, "b139_03a_zone_message");
        t.onServer(50, player -> player.displayClientMessage(Component.translatable("security.imttech.msg.in_building")
                .withStyle(ChatFormatting.RED), true));
        t.shot(6, "b139_03b_building_message");
        // Een lange melding zonder enter: die breekt vanzelf af, in ongeveer even lange regels.
        t.onServer(50, player -> player.displayClientMessage(Component.literal("This is a long test message without a line"
                + " break, to see that it wraps between two words and that both lines get about the same length."), true));
        t.shot(6, "b139_03c_long_message_wraps");
        // En een korte: die tekent Minecraft zelf, zoals altijd.
        t.onServer(50, player -> player.displayClientMessage(Component.literal("A short message."), true));
        t.shot(6, "b139_03d_short_message");

        // ---- 01 en 02: de magazijnpouch met extended magazijnen, en het wiel met een Glock met een extended magazijn.
        t.command(30, "gamemode survival @a");
        t.onServer(0, Bugs139Tour::giveMagazines);
        t.step(5, () -> select(0));
        t.open(10, () -> new com.senne.imttech.client.guns.MagPickerScreen(FirearmType.GLOCK_19));
        t.shot(15, "b139_01_mag_picker_extended");
        t.close(0);
        t.step(5, () -> select(8));
        t.wheel(10, true);
        t.shot(15, "b139_02_wheel_extended_glock");
        t.wheel(2, false);

        // ---- 06 in je eigen beeld: het harnas aan, met de Glock in je hand, en met de laser cannon aan.
        t.onServer(10, Bugs139Tour::wearSuit);
        t.step(5, () -> select(0));
        t.shot(30, "b139_06e_first_person_glock");
        t.step(5, () -> select(8));
        t.step(10, LaserCannonControl::toggle);
        t.shot(30, "b139_06f_first_person_laser_cannon");
        t.step(5, LaserCannonControl::toggle);

        // ---- 05: vliegen en recht naar beneden kijken. Dubbel tikken op spatie zet de stuwraketten aan.
        t.stand(10, cx, floor, cz + 8, 180, 0);
        t.key(30, () -> Minecraft.getInstance().options.keyJump, true);
        t.key(2, () -> Minecraft.getInstance().options.keyJump, false);
        t.key(2, () -> Minecraft.getInstance().options.keyJump, true);
        t.key(30, () -> Minecraft.getInstance().options.keyJump, false);
        t.probe(10, "bugs139 vliegt");
        t.look(0, 180, 90);
        t.shot(10, "b139_05a_flying_look_down_own_eyes");
        t.look(0, 180, 20);
        t.camera(0, CameraType.THIRD_PERSON_BACK);
        t.shot(10, "b139_05b_flying_third_person");
        t.camera(0, CameraType.FIRST_PERSON);
        t.key(0, () -> Minecraft.getInstance().options.keyShift, true);
        t.key(60, () -> Minecraft.getInstance().options.keyShift, false);
        t.command(0, "gamemode creative @a");
        t.onServer(0, player -> {
            player.getInventory().clearContent();
            for (GearItem.Kind kind : GearItem.Kind.values()) {
                Gear.set(player, kind, ItemStack.EMPTY);
            }
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        });
    }

    // ================================================================ Het veldje

    /** Een vloer van gladde steen met een witte muur in het noorden (een rustige achtergrond). */
    private static void buildYard(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos y = YARD;
        for (BlockPos pos : BlockPos.betweenClosed(y.offset(-10, 1, -8), y.offset(10, 7, 12))) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        for (BlockPos pos : BlockPos.betweenClosed(y.offset(-10, 0, -8), y.offset(10, 0, 12))) {
            level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
        }
        for (BlockPos pos : BlockPos.betweenClosed(y.offset(-10, 1, -8), y.offset(10, 6, -8))) {
            level.setBlockAndUpdate(pos, Blocks.WHITE_CONCRETE.defaultBlockState());
        }
    }

    /**
     * De holotafel (stand: satelliet) met twee rijen kisten erachter, en de harnas-werkbank zonder stroom met een kist
     * erachter. Je kijkt vanaf het zuiden: "erachter" is het noorden (-z).
     */
    private static void buildHoloCorner(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos table = YARD.offset(-6, 1, -5);
        level.setBlockAndUpdate(table, ModBlocks.HOLO_TABLE.get().defaultBlockState());
        // Een holotafel zonder stroom toont alleen een rood ringetje: een volle generator ernaast.
        level.setBlockAndUpdate(table.west(), ModBlocks.HEAT_GENERATOR.get().defaultBlockState());
        if (level.getBlockEntity(table.west()) instanceof com.senne.imttech.station.ChargerBlockEntity generator) {
            generator.fill(200_000);
        }
        if (level.getBlockEntity(table) instanceof HoloTableBlockEntity holo) {
            holo.setMode(HoloMode.SATELLITE);
            holo.setSpin(false);
        }
        // Kisten achter de tafel, drie hoog: het hologram zweeft ervoor.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 2; dy++) {
                level.setBlockAndUpdate(table.offset(dx, dy, -2), Blocks.CHEST.defaultBlockState()
                        .setValue(ChestBlock.FACING, Direction.SOUTH));
            }
        }
        BlockPos bench = YARD.offset(6, 1, -5);
        level.setBlockAndUpdate(bench, ModBlocks.SUIT_WORKBENCH.get().defaultBlockState());
        if (level.getBlockEntity(bench) instanceof SuitWorkbenchBlockEntity be) {
            be.select(null, HoloPiece.CHEST);
        }
        for (int dy = 0; dy <= 2; dy++) {
            level.setBlockAndUpdate(bench.offset(0, dy, -2), Blocks.CHEST.defaultBlockState()
                    .setValue(ChestBlock.FACING, Direction.SOUTH));
        }
    }

    // ================================================================ Bram

    /** Bram (een nep-speler) op zijn plek, naar het westen gekeerd: zijn rechterkant wijst naar het noorden. */
    private static void bram(ServerPlayer player, Vec3 at) {
        ServerLevel level = player.serverLevel();
        ServerPlayer bram = DevWorld.fakePlayerAt(level, "Bram", BlockPos.containing(at));
        bram.teleportTo(level, at.x, at.y, at.z, 90, 0);
        bram.setYHeadRot(90);
        bram.setYBodyRot(90);
    }

    private static ServerPlayer bramOf(ServerPlayer player) {
        return player.serverLevel().getServer().getPlayerList().getPlayerByName("Bram");
    }

    /** Wat Bram draagt: wel of geen harnas, deze rugzak, dit vest, en dit geweer op zijn rug. */
    private static void wear(ServerPlayer player, boolean suit, ItemStack pack, ItemStack vest, ItemStack onBack) {
        ServerPlayer bram = bramOf(player);
        if (bram == null) {
            return;
        }
        bram.getInventory().clearContent();
        for (GearItem.Kind kind : GearItem.Kind.values()) {
            Gear.set(bram, kind, ItemStack.EMPTY);
        }
        Gear.setSling(bram, 0, onBack);
        Gear.setSling(bram, 1, ItemStack.EMPTY);
        Gear.setBack(bram, pack);
        Gear.setVest(bram, vest);
        bram.setItemSlot(EquipmentSlot.CHEST, suit ? new ItemStack(ModItems.TECH_CHESTPLATE.get()) : ItemStack.EMPTY);
        bram.setItemSlot(EquipmentSlot.LEGS, suit ? new ItemStack(ModItems.TECH_LEGGINGS.get()) : ItemStack.EMPTY);
        bram.setItemSlot(EquipmentSlot.FEET, suit ? new ItemStack(ModItems.TECH_BOOTS.get()) : ItemStack.EMPTY);
        bram.setYHeadRot(90);
        bram.setYBodyRot(90);
        // Een nep-speler tikt niet, dus Minecraft stuurt zelf niet door wat hij aanheeft.
        bram.serverLevel().getChunkSource().broadcast(bram, new ClientboundSetEquipmentPacket(bram.getId(), List.of(
                com.mojang.datafixers.util.Pair.of(EquipmentSlot.MAINHAND, ItemStack.EMPTY),
                com.mojang.datafixers.util.Pair.of(EquipmentSlot.CHEST, bram.getItemBySlot(EquipmentSlot.CHEST).copy()),
                com.mojang.datafixers.util.Pair.of(EquipmentSlot.LEGS, bram.getItemBySlot(EquipmentSlot.LEGS).copy()),
                com.mojang.datafixers.util.Pair.of(EquipmentSlot.FEET, bram.getItemBySlot(EquipmentSlot.FEET).copy()))));
    }

    /** De AWP van jouw foto: met een Sniper Scope en een demper. */
    private static ItemStack awp() {
        ItemStack gun = FirearmItem.loaded(FirearmType.AWP, GunMaterial.STEEL);
        FirearmItem.setAttachment(gun, Attachment.SNIPER_SCOPE);
        FirearmItem.setAttachment(gun, Attachment.SUPPRESSOR_RIFLE);
        return gun;
    }

    /** De zeven combinaties van stap 04 (zie {@code names} in {@link #tour}). */
    private static void wearSet(ServerPlayer player, int set) {
        ItemStack lilac = BackpackTour.pack(BackpackItem.Size.ASSAULT, 0xD9C7F2);
        switch (set) {
            case 0 -> wear(player, true, ItemStack.EMPTY, ItemStack.EMPTY, awp());
            case 1 -> wear(player, true, lilac, ItemStack.EMPTY, awp());
            case 2 -> wear(player, true, BackpackTour.pack(BackpackItem.Size.PATROL, 0xB02E26), ItemStack.EMPTY, awp());
            case 3 -> wear(player, true, BackpackTour.pack(BackpackItem.Size.RUCKSACK, -1), ItemStack.EMPTY, awp());
            case 4 -> wear(player, true, BackpackTour.withPouches(BackpackTour.pack(BackpackItem.Size.RUCKSACK, -2)),
                    ItemStack.EMPTY, awp());
            case 5 -> wear(player, false, BackpackTour.pack(BackpackItem.Size.PATROL, -1),
                    VestTour.vest(PlateTier.STEEL, PlateTier.STEEL, 2, "SWAT", DyeColor.WHITE, -1), awp());
            default -> wear(player, false, BackpackTour.pack(BackpackItem.Size.RUCKSACK, -1), ItemStack.EMPTY, awp());
        }
    }

    /** Bram verlaat het spel, zonder iets bij zich (een latere ronde maakt hem opnieuw). */
    private static void bramGone(ServerPlayer player) {
        ServerPlayer bram = bramOf(player);
        if (bram != null) {
            wear(player, false, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
            player.serverLevel().getServer().getPlayerList().remove(bram);
        }
    }

    // ================================================================ Jijzelf

    /**
     * Een Glock in je hand, een Glock met een extended magazijn in je holster, en een magazijnpouch met gewone en
     * extended magazijnen (zoals op jouw foto: "33 / 15" hoort "33 / 33" te zijn).
     */
    private static void giveMagazines(ServerPlayer player) {
        var inventory = player.getInventory();
        inventory.clearContent();
        // clearContent haalt ook je bril weg; zonder bril geen HUD, geen laser cannon en geen stuwraketten.
        DevWorld.wearGlasses(player);
        inventory.setItem(0, FirearmItem.loaded(FirearmType.GLOCK_19, GunMaterial.STEEL));
        ItemStack inHolster = FirearmItem.loaded(FirearmType.GLOCK_19, GunMaterial.STEEL);
        FirearmItem.setMagazine(inHolster, MagazineItem.of(FirearmType.GLOCK_19, true, 33));
        ItemStack holster = new ItemStack(ModItems.HOLSTER.get());
        GearItem.setContents(holster, List.of(inHolster));
        Gear.set(player, GearItem.Kind.HOLSTER, holster);
        ItemStack pouch = new ItemStack(ModItems.MAG_POUCH.get());
        GearItem.setContents(pouch, List.of(
                MagazineItem.of(FirearmType.GLOCK_19, 15),
                MagazineItem.of(FirearmType.GLOCK_19, 9),
                MagazineItem.of(FirearmType.GLOCK_19, true, 33),
                MagazineItem.of(FirearmType.GLOCK_19, true, 20),
                MagazineItem.of(FirearmType.MP5, true, 40),
                MagazineItem.of(FirearmType.GLOCK_19, true, 0)));
        Gear.set(player, GearItem.Kind.MAG_POUCH, pouch);
        Gear.setSling(player, 0, ItemStack.EMPTY);
        Gear.setSling(player, 1, ItemStack.EMPTY);
        Gear.setBack(player, ItemStack.EMPTY);
        Gear.setVest(player, ItemStack.EMPTY);
    }

    private static void wearSuit(ServerPlayer player) {
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.TECH_CHESTPLATE.get()));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.TECH_LEGGINGS.get()));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.TECH_BOOTS.get()));
    }

    private static void select(int slot) {
        if (Minecraft.getInstance().player != null) {
            Minecraft.getInstance().player.getInventory().selected = slot;
        }
    }

    /** De camera (jij, zwevend) met je ogen op {@code eye}, kijkend naar {@code to}. */
    private static void viewAt(DevScript t, int wait, Vec3 eye, Vec3 to) {
        Vec3 d = to.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        t.view(wait, eye.x, eye.y - 1.62, eye.z, yaw, pitch);
    }
}
