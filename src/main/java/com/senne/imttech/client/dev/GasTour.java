package com.senne.imttech.client.dev;

import com.senne.imttech.gas.GasMasks;
import com.senne.imttech.gas.GasRegistry;
import com.senne.imttech.guns.Gear;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.weapons.RollingGrenade;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Hoofdstuk 160 in de rondleiding ({@code gradlew runVisualCheck -Ponly=gas}): het gasmasker op je gezicht (alleen, met je
 * bril, met een helm, van achteren), het maskervakje in je inventaris, een kamer vol gifgas van buiten en van binnen (groene
 * hartjes), een dispenser die een granaat laat vallen, en het Pegboard met het masker, de filter en de Poison Grenade. De
 * foto's heten ga01 tot ga10.
 */
final class GasTour {
    private GasTour() {}

    /** Het veldje: ver van de andere veldjes (het vest ligt op -430, -210). */
    static final BlockPos YARD = new BlockPos(-480, -61, -260);

    static void buildYard(ServerLevel level, BlockPos o) {
        for (BlockPos pos : BlockPos.betweenClosed(o.offset(-8, 1, -8), o.offset(8, 7, 8))) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        for (BlockPos pos : BlockPos.betweenClosed(o.offset(-8, 0, -8), o.offset(8, 0, 8))) {
            level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
        }
        // Een kamer (binnen x +3 tot +6, z -2 tot +2, twee hoog) met een glazen dak en een open deur aan de westkant.
        for (int x = 2; x <= 7; x++) {
            for (int z = -3; z <= 3; z++) {
                for (int y = 1; y <= 3; y++) {
                    boolean wall = x == 2 || x == 7 || z == -3 || z == 3;
                    if (y == 3) {
                        level.setBlockAndUpdate(o.offset(x, y, z), Blocks.GLASS.defaultBlockState());
                    } else if (wall) {
                        level.setBlockAndUpdate(o.offset(x, y, z), Blocks.STONE_BRICKS.defaultBlockState());
                    }
                }
            }
        }
        BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.WEST)
                .setValue(DoorBlock.HINGE, DoorHingeSide.LEFT).setValue(DoorBlock.OPEN, false);
        level.setBlockAndUpdate(o.offset(2, 1, 0), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        level.setBlockAndUpdate(o.offset(2, 2, 0), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        // Een dispenser in de lucht die naar beneden kijkt (met een EMP Grenade), ten westen van de kamer.
        level.setBlockAndUpdate(dispenser(o), Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.DOWN));
        if (level.getBlockEntity(dispenser(o)) instanceof DispenserBlockEntity box) {
            box.setItem(0, new ItemStack(ModItems.EMP_GRENADE.get()));
        }
        // Een Pegboard aan een muurtje in het noorden, met het masker, de filter en de Poison Grenade.
        for (BlockPos pos : BlockPos.betweenClosed(o.offset(-6, 1, -6), o.offset(-3, 2, -6))) {
            level.setBlockAndUpdate(pos, Blocks.STONE_BRICKS.defaultBlockState());
        }
        BlockPos board = o.offset(-5, 1, -5);
        level.setBlockAndUpdate(board, com.senne.imttech.registry.ModBlocks.PEGBOARD.get().defaultBlockState()
                .setValue(com.senne.imttech.armory.PegboardBlock.FACING, Direction.SOUTH));
        int cells = com.senne.imttech.armory.Pegboard.CELLS;
        double column = com.senne.imttech.armory.Pegboard.column(board, Direction.SOUTH) * cells;
        double row = board.getY() * cells;
        ItemStack used = new ItemStack(GasRegistry.GAS_MASK.get());
        GasMasks.setFilter(used, 0.4f);
        com.senne.imttech.armory.PegboardBlock.hangAt(null, level, board, Direction.SOUTH, column + 2.5, row + 5.5, used,
                com.senne.imttech.armory.Pegboard.Turn.LEFT);
        com.senne.imttech.armory.PegboardBlock.hangAt(null, level, board, Direction.SOUTH, column + 2.0, row + 2.0,
                new ItemStack(GasRegistry.GAS_FILTER.get()), com.senne.imttech.armory.Pegboard.Turn.LEFT);
        com.senne.imttech.armory.PegboardBlock.hangAt(null, level, board, Direction.SOUTH, column + 5.5, row + 2.0,
                new ItemStack(GasRegistry.POISON_GRENADE.get()), com.senne.imttech.armory.Pegboard.Turn.LEFT);
    }

    static BlockPos dispenser(BlockPos o) {
        return o.offset(-3, 4, 3);
    }

    /** Alles van je hoofd af, dan dit masker op (en eventueel iets op je hoofd: je bril of een helm). */
    static void wear(ServerPlayer player, ItemStack head) {
        player.getInventory().clearContent();
        player.setItemSlot(EquipmentSlot.HEAD, head);
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        Gear.setVest(player, ItemStack.EMPTY);
        Gear.setBack(player, ItemStack.EMPTY);
        Gear.setMask(player, new ItemStack(GasRegistry.GAS_MASK.get()));
    }

    /** Een Poison Grenade in de kamer die over 2 ticks gas maakt (voor de rondleiding en de showcase). */
    static void throwPoison(ServerPlayer player, BlockPos o) {
        RollingGrenade grenade = new RollingGrenade(GasRegistry.POISON_GRENADE_ENTITY.get(), player.serverLevel());
        grenade.setPos(o.getX() + 4.5, o.getY() + 1, o.getZ() + 0.5);
        grenade.arm(2);
        player.serverLevel().addFreshEntity(grenade);
    }

    /** Een redstoneblok op de dispenser: hij laat zijn granaat vallen (weg is het blok niet: dat doet de rondleiding niet). */
    static void fireDispenser(ServerPlayer player, BlockPos o) {
        player.serverLevel().setBlockAndUpdate(dispenser(o).above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
    }

    private static void shots(DevScript t, double x, double y, double z, String back, String front) {
        // Een paar blokken van de kamer af, met je gezicht naar het noorden: de camera van voren staat dan in het open veld.
        t.stand(5, x, y, z, 180, 0);
        t.camera(0, CameraType.THIRD_PERSON_BACK);
        if (back != null) {
            t.shot(12, back);
        }
        t.camera(0, CameraType.THIRD_PERSON_FRONT);
        t.shot(12, front);
        t.camera(0, CameraType.FIRST_PERSON);
    }

    static void tour(DevScript t) {
        BlockPos o = YARD;
        double sx = o.getX() - 3.5;
        double sy = o.getY() + 1;
        double sz = o.getZ() + 0.5;
        t.stand(0, sx, sy, sz, 180, 10);
        // Een vers stukje wereld: eerst wachten tot het echt meedoet (anders bewegen wezens niet en hangt het afsluiten).
        t.waitUntil(600, () -> {
            var server = Minecraft.getInstance().getSingleplayerServer();
            return server != null && server.overworld().isPositionEntityTicking(o);
        });
        t.onServer(5, player -> buildYard(player.serverLevel(), o));
        t.command(0, "gamemode survival @a");
        t.command(0, "time set noon");
        t.step(0, () -> Minecraft.getInstance().options.hideGui = true);
        t.step(0, () -> Minecraft.getInstance().options.fov().set(45));

        // Het masker op je gezicht: alleen, met je bril, met een ijzeren helm.
        t.onServer(0, player -> wear(player, ItemStack.EMPTY));
        shots(t, sx, sy, sz, "ga01_mask_back", "ga02_mask_front");
        t.onServer(0, player -> wear(player, DevWorld.ownGlasses(player)));
        shots(t, sx, sy, sz, null, "ga03_mask_with_glasses");
        t.onServer(0, player -> wear(player, new ItemStack(Items.IRON_HELMET)));
        shots(t, sx, sy, sz, null, "ga04_mask_with_helmet");
        t.step(0, () -> Minecraft.getInstance().options.fov().set(70));

        // Het maskervakje in je inventaris (links naast je helm, boven het vest-vakje), met de tooltip van het masker.
        t.onServer(0, player -> {
            wear(player, DevWorld.ownGlasses(player));
            ItemStack mask = Gear.mask(player);
            GasMasks.setFilter(mask, 0.62f);
            Gear.setMask(player, mask);
            player.getInventory().add(new ItemStack(GasRegistry.GAS_FILTER.get(), 3));
            player.getInventory().add(new ItemStack(GasRegistry.POISON_GRENADE.get(), 4));
        });
        t.step(0, () -> Minecraft.getInstance().options.hideGui = false);
        t.open(10, () -> new InventoryScreen(Minecraft.getInstance().player));
        t.step(0, () -> Minecraft.getInstance().getToasts().clear());
        t.step(3, () -> {
            if (Minecraft.getInstance().screen instanceof InventoryScreen inventory) {
                HowToTour.mouseTo(inventory.getGuiLeft() - 22 + 9, inventory.getGuiTop() + 7 + 9);
            }
        });
        t.shot(4, "ga05_mask_slot");
        t.close(0);

        // Een kamer vol gifgas: van buiten (schuin van boven, door het glazen dak) en van binnen (groene hartjes).
        t.step(0, () -> Minecraft.getInstance().options.hideGui = true);
        t.onServer(0, player -> throwPoison(player, o));
        t.command(0, "gamemode creative @a");
        t.view(70, o.getX() - 1.5, o.getY() + 6.5, o.getZ() + 6.5, -145, 45);
        t.shot(10, "ga06_gas_room");
        // Binnen, zonder masker: je krijgt gif (groene hartjes, en onderaan wat er aan de hand is).
        t.command(0, "gamemode survival @a");
        t.onServer(0, player -> {
            Gear.setMask(player, ItemStack.EMPTY);
            player.setHealth(player.getMaxHealth());
        });
        t.stand(5, o.getX() + 5.5, sy, o.getZ() + 1.5, 120, 10);
        t.step(0, () -> Minecraft.getInstance().options.hideGui = false);
        t.shot(30, "ga07_in_the_gas");
        // Met het masker op: niets aan de hand, en onderaan hoeveel filter je nog hebt.
        t.onServer(0, player -> {
            player.setHealth(player.getMaxHealth());
            player.removeAllEffects();
            Gear.setMask(player, new ItemStack(GasRegistry.GAS_MASK.get()));
        });
        t.shot(25, "ga08_in_the_gas_with_mask");

        // Een dispenser die een EMP Grenade laat vallen (een redstoneblok erop).
        t.step(0, () -> Minecraft.getInstance().options.hideGui = true);
        t.stand(5, o.getX() - 3.5, sy, o.getZ() - 1.5, 0, -25);
        t.onServer(0, player -> fireDispenser(player, o));
        t.shot(8, "ga09_dispenser_drops_a_grenade");

        // Het Pegboard: het masker (met zijn filterbalkje niet: dat is alleen in je inventaris), de filter en de Poison Grenade.
        t.stand(40, o.getX() - 4.5, sy, o.getZ() - 3.0, 180, 10);
        t.shot(15, "ga10_pegboard");
        t.step(0, () -> Minecraft.getInstance().options.hideGui = false);
        t.command(0, "gamemode creative @a");
        t.pause(20);
    }
}
