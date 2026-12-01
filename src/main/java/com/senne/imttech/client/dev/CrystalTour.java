package com.senne.imttech.client.dev;

import com.senne.imttech.body.BodyMenu;
import com.senne.imttech.body.PlayerBodyEntity;
import com.senne.imttech.backpack.BackpackRegistry;
import com.senne.imttech.crystal.Blood;
import com.senne.imttech.crystal.CrystalCradleBlockEntity;
import com.senne.imttech.crystal.CrystalRegistry;
import com.senne.imttech.crystal.SoulLink;
import com.senne.imttech.crystal.StolenChest;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.structures.RoomPlacer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Hoofdstuk 164 in de rondleiding ({@code gradlew runVisualCheck -Ponly=crystal}): het End Lab van buiten en van binnen, de
 * machine in de kluis (uit, laden, geladen, het bloed erin, onstabiel, de overname met de balk bovenaan), de ender chest van
 * een ander, het bloedvakje in het scherm van een lichaam, en de nieuwe dingen in je inventaris. De foto's heten ec01 tot
 * ec12.
 *
 * Het lab staat hier in de gewone testwereld (niet in de End): dezelfde blokken, alleen zonder eiland eronder.
 */
final class CrystalTour {
    private CrystalTour() {}

    /** De hoek van het lab: ver van de andere veldjes (de rondleiding van het gas staat op -480, -260). */
    static final BlockPos YARD = new BlockPos(-600, -61, -440);
    /** De naam van de nep-speler wiens bloed in het kristal gaat. */
    private static final String VICTIM = "Lotte";

    /** De cradle (zie tools/generate_end_lab.py: CRADLE = 16, 2, 38; de vloer van de rondleiding ligt op laag 0). */
    static BlockPos cradle(BlockPos o) {
        return o.offset(16, 2, 38);
    }

    static void build(ServerLevel level, BlockPos o) {
        for (BlockPos pos : BlockPos.betweenClosed(o.offset(-6, 1, -14), o.offset(38, 14, 50))) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        for (BlockPos pos : BlockPos.betweenClosed(o.offset(-6, 0, -14), o.offset(38, 0, 50))) {
            level.setBlockAndUpdate(pos, Blocks.END_STONE.defaultBlockState());
        }
        RoomPlacer.placeEndLab(level, o, Rotation.NONE);
        // De generatoren meteen vol (anders wacht de rondleiding een halve minuut), en de rayshields aan (een lab uit de
        // wereldgeneratie zet ze aan bij een willekeurige tik, zoals de toren).
        for (BlockPos pos : BlockPos.betweenClosed(o, o.offset(33, 10, 45))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(ModBlocks.HEAT_GENERATOR.get())) {
                DevWorld.fillGenerator(level, pos.immutable());
            } else if (state.is(ModBlocks.LASER_EMITTER.get())) {
                state.randomTick(level, pos.immutable(), level.random);
            }
        }
    }

    private static CrystalCradleBlockEntity machine(ServerPlayer player, BlockPos o) {
        return player.serverLevel().getBlockEntity(cradle(o)) instanceof CrystalCradleBlockEntity cradle ? cradle : null;
    }

    static void tour(DevScript t) {
        BlockPos o = YARD;
        t.stand(0, o.getX() + 16.5, o.getY() + 1, o.getZ() - 10.5, 0, 10);
        t.waitUntil(600, () -> {
            var server = Minecraft.getInstance().getSingleplayerServer();
            return server != null && server.overworld().isPositionEntityTicking(o.offset(16, 0, 20));
        });
        // In creative: de torentjes en robots van het lab schieten dan niet op je (voor hen ben je geen indringer).
        t.command(0, "gamemode creative @a");
        t.command(0, "time set noon");
        t.onServer(10, player -> build(player.serverLevel(), o));
        t.step(0, () -> Minecraft.getInstance().options.hideGui = true);
        t.pause(40);

        // Van buiten: het platform, de poort met de rayshield, de lezer, de torentjes op het dak.
        t.view(20, o.getX() + 16.5, o.getY() + 9, o.getZ() - 14.5, 0, 22);
        t.shot(10, "ec01_end_lab_outside");
        t.view(10, o.getX() + 21.5, o.getY() + 3.5, o.getZ() + 1.5, 30, 10);
        t.shot(10, "ec02_lab_gate_and_reader");
        // Binnen: de hal en de lasergang.
        t.stand(10, o.getX() + 16.5, o.getY() + 2, o.getZ() + 9.5, 0, 5);
        t.shot(15, "ec03_lab_hall");
        t.stand(10, o.getX() + 16.5, o.getY() + 2, o.getZ() + 20.5, 0, 5);
        t.shot(15, "ec04_laser_corridor");

        // De kluis: de machine, uit. (De rondleiding gaat erheen zonder door de rayshields te lopen.)
        BlockPos c = cradle(o);
        t.view(20, c.getX() + 0.5, c.getY() + 3.2, c.getZ() - 3.5, 0, 38);
        t.shot(10, "ec05_vault_machine_off");
        // Aan: de lasers laden het kristal.
        t.onServer(0, player -> {
            CrystalCradleBlockEntity cradle = machine(player, o);
            if (cradle != null && !cradle.isOn()) {
                cradle.toggle(player);
            }
        });
        t.shot(50, "ec06_machine_charging");
        t.waitUntil(400, () -> phase(o) == CrystalCradleBlockEntity.Phase.READY);
        t.shot(10, "ec07_machine_charged");
        // Het bloed erin, en dit kristal wordt onstabiel (de rondleiding kiest het lot): rood, en de melding onderaan.
        t.step(0, () -> Minecraft.getInstance().options.hideGui = false);
        t.onServer(0, player -> {
            CrystalCradleBlockEntity cradle = machine(player, o);
            ServerPlayer victim = DevWorld.fakePlayerAt(player.serverLevel(), VICTIM, o.offset(-3, 1, -10));
            if (cradle != null) {
                cradle.insertBlood(player, Blood.drop(victim.getUUID(), VICTIM));
                cradle.forceFate(true, 10);
            }
        });
        t.shot(25, "ec08_machine_unstable");
        // De noodstop: niets ontploft, maar het kristal is kapot.
        t.onServer(0, player -> {
            CrystalCradleBlockEntity cradle = machine(player, o);
            if (cradle != null) {
                cradle.toggle(player);
            }
        });
        t.shot(6, "ec09_cancelled_crystal_broken");
        // Een nieuw kristal, en nu blijft het stabiel: de overname, met de balk bovenaan.
        t.onServer(0, player -> {
            CrystalCradleBlockEntity cradle = machine(player, o);
            if (cradle != null) {
                cradle.insertCrystal(player, new ItemStack(CrystalRegistry.SOUL_CRYSTAL.get()));
                cradle.toggle(player);
            }
        });
        t.waitUntil(400, () -> phase(o) == CrystalCradleBlockEntity.Phase.READY);
        t.onServer(0, player -> {
            CrystalCradleBlockEntity cradle = machine(player, o);
            ServerPlayer victim = player.getServer().getPlayerList().getPlayerByName(VICTIM);
            if (cradle != null && victim != null) {
                victim.getEnderChestInventory().setItem(0, new ItemStack(Items.DIAMOND, 24));
                victim.getEnderChestInventory().setItem(4, new ItemStack(Items.NETHERITE_INGOT, 3));
                victim.getEnderChestInventory().setItem(13, new ItemStack(Items.ELYTRA));
                cradle.insertBlood(player, Blood.drop(victim.getUUID(), VICTIM));
                cradle.forceFate(false, 0);
            }
        });
        t.waitUntil(200, () -> phase(o) == CrystalCradleBlockEntity.Phase.LINKED);
        t.shot(10, "ec10_soul_link");
        // De ender chest naast de machine: de kist van Lotte.
        t.onServer(0, player -> {
            SoulLink.Link link = SoulLink.of(player);
            BlockPos chest = c.offset(4, 0, 3);
            if (link != null && player.serverLevel().getBlockEntity(chest) instanceof EnderChestBlockEntity ender) {
                StolenChest.open(player, link, ender);
            }
        });
        t.shot(8, "ec11_her_ender_chest");
        t.close(0);
        t.onServer(0, player -> SoulLink.end(player.server, player.getUUID()));
        // Na de overname is het kristal leeg (jouw antwoord van 1 december): weer aan, en het laadt op (de melding onderaan).
        t.waitUntil(60, () -> phase(o) == CrystalCradleBlockEntity.Phase.IDLE);
        t.onServer(0, player -> {
            CrystalCradleBlockEntity cradle = machine(player, o);
            if (cradle != null && !cradle.isOn()) {
                cradle.toggle(player);
            }
        });
        t.shot(30, "ec11b_empty_crystal_recharging");
        t.onServer(0, player -> {
            CrystalCradleBlockEntity cradle = machine(player, o);
            if (cradle != null && cradle.isOn()) {
                cradle.toggle(player);
            }
        });

        // Het bloedvakje in het scherm van een lichaam (Lotte, door een speler gedood), met de tooltip.
        t.onServer(0, player -> {
            ServerLevel level = player.serverLevel();
            ServerPlayer victim = player.getServer().getPlayerList().getPlayerByName(VICTIM);
            PlayerBodyEntity body = BackpackRegistry.PLAYER_BODY.get().create(level);
            if (body != null && victim != null) {
                body.moveTo(player.getX() + 1.5, player.getY(), player.getZ(), 90, 0);
                body.setOwner(victim.getUUID(), VICTIM);
                body.setBlood(true);
                body.loot().setItem(0, new ItemStack(Items.IRON_SWORD));
                body.loot().setItem(9, new ItemStack(Items.COOKED_BEEF, 12));
                level.addFreshEntity(body);
                BodyMenu.open(player, body);
            }
        });
        t.step(6, () -> {
            if (Minecraft.getInstance().screen instanceof com.senne.imttech.client.body.BodyScreen screen) {
                HowToTour.mouseTo(screen.getGuiLeft() + BodyMenu.BLOOD_X + 8, screen.getGuiTop() + BodyMenu.BLOOD_Y + 8);
            }
        });
        t.shot(4, "ec12_body_blood_slot");
        t.close(0);
        // Je eigen lichaam (Lotte doodde jou): "Everything back" staat nu rechts op de rij van "Inventory", naast het bloed.
        t.onServer(0, player -> {
            ServerLevel level = player.serverLevel();
            PlayerBodyEntity body = BackpackRegistry.PLAYER_BODY.get().create(level);
            if (body != null) {
                body.moveTo(player.getX() - 1.5, player.getY(), player.getZ(), 90, 0);
                body.setOwner(player.getUUID(), player.getGameProfile().getName());
                body.setBlood(true);
                body.loot().setItem(2, new ItemStack(Items.GOLDEN_APPLE, 3));
                level.addFreshEntity(body);
                BodyMenu.open(player, body);
            }
        });
        t.step(6, () -> HowToTour.mouseTo(0, 0));
        t.shot(4, "ec12b_own_body_everything_back");
        t.close(0);

        // De nieuwe dingen in je inventaris: het kristal, een bloeddruppel van Lotte, de cradle en de laser (tooltip van de druppel).
        t.onServer(0, player -> {
            ServerPlayer victim = player.getServer().getPlayerList().getPlayerByName(VICTIM);
            player.getInventory().clearContent();
            player.getInventory().setItem(9, new ItemStack(CrystalRegistry.SOUL_CRYSTAL.get()));
            player.getInventory().setItem(10, victim == null ? new ItemStack(CrystalRegistry.BLOOD_DROP.get())
                    : Blood.drop(victim.getUUID(), VICTIM));
            player.getInventory().setItem(11, new ItemStack(CrystalRegistry.CRYSTAL_CRADLE_ITEM.get()));
            player.getInventory().setItem(12, new ItemStack(CrystalRegistry.FOCUS_LASER_ITEM.get()));
        });
        t.command(0, "gamemode survival @a");
        t.open(10, () -> new InventoryScreen(Minecraft.getInstance().player));
        t.step(3, () -> {
            if (Minecraft.getInstance().screen instanceof InventoryScreen inventory) {
                // Het tweede vakje van de bovenste rij van je inventaris: de bloeddruppel.
                HowToTour.mouseTo(inventory.getGuiLeft() + 8 + 18 + 8, inventory.getGuiTop() + 84 + 8);
            }
        });
        t.shot(4, "ec13_inventory_blood_drop");
        t.close(0);
        t.onServer(0, player -> {
            ServerPlayer victim = player.getServer().getPlayerList().getPlayerByName(VICTIM);
            if (victim != null) {
                player.getServer().getPlayerList().remove(victim);
            }
        });
        t.command(0, "gamemode creative @a");
        t.command(0, "time set noon");
        t.pause(20);
    }

    /** De fase van de machine zoals jouw spel hem kent (een stap van de rondleiding kan de wereld van de server niet lezen). */
    private static CrystalCradleBlockEntity.Phase phase(BlockPos o) {
        var level = Minecraft.getInstance().level;
        return level != null && level.getBlockEntity(cradle(o)) instanceof CrystalCradleBlockEntity cradle ? cradle.phase()
                : CrystalCradleBlockEntity.Phase.IDLE;
    }
}
