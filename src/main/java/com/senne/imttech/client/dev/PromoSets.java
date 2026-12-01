package com.senne.imttech.client.dev;

import com.mojang.datafixers.util.Pair;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModEntities;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.shield.LaserEmitterBlock;
import com.senne.imttech.shield.ShieldColor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Bouwen en aankleden voor de promofoto's: zalen met onzichtbaar licht, en mensen (nep-spelers) met een uitrusting. */
final class PromoSets {
    private PromoSets() {}

    // ================================================================ Bouwen

    static void fill(ServerLevel level, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        for (BlockPos pos : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) {
            level.setBlock(pos, state, 2);
        }
    }

    /** Een dichte zaal: vloer, muren en plafond, binnenin leeg. */
    static void shell(ServerLevel level, int x0, int y0, int z0, int x1, int y1, int z1,
                      BlockState floor, BlockState wall, BlockState ceiling) {
        for (BlockPos pos : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) {
            BlockState state;
            if (pos.getY() == y0) {
                state = floor;
            } else if (pos.getY() == y1) {
                state = ceiling;
            } else if (pos.getX() == x0 || pos.getX() == x1 || pos.getZ() == z0 || pos.getZ() == z1) {
                state = wall;
            } else {
                state = Blocks.AIR.defaultBlockState();
            }
            level.setBlock(pos, state, 2);
        }
    }

    /** Een onzichtbaar lampje (een light-blok), alleen waar het leeg is. */
    static void light(ServerLevel level, BlockPos pos, int strength) {
        if (level.getBlockState(pos).isAir()) {
            level.setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, strength), 3);
        }
    }

    static void clearEntities(ServerLevel level, AABB area) {
        for (Entity old : level.getEntities((Entity) null, area, e -> !(e instanceof Player))) {
            old.discard();
        }
    }

    static void heat(ServerLevel level, BlockPos pos) {
        DevWorld.powerNextTo(level, pos);
    }

    // ================================================================ Mensen

    static final List<String> ACTORS = new ArrayList<>();

    /** Een nep-speler die hier stilstaat en deze kant op kijkt. */
    static ServerPlayer actor(ServerLevel level, String name, double x, double y, double z, float yaw, float pitch) {
        ServerPlayer actor = DevWorld.fakePlayerAt(level, name, BlockPos.containing(x, y, z));
        actor.setGameMode(GameType.SURVIVAL);
        actor.getInventory().clearContent();
        actor.teleportTo(level, x, y, z, yaw, pitch);
        actor.setYHeadRot(yaw);
        actor.setYBodyRot(yaw);
        if (!ACTORS.contains(name)) {
            ACTORS.add(name);
        }
        return actor;
    }

    /** Wat hij vasthoudt en draagt, en dat meteen aan jouw spel vertellen (een nep-speler tikt niet vanzelf). */
    static void dress(ServerPlayer actor, ItemStack main, ItemStack head, ItemStack chest, ItemStack legs, ItemStack feet) {
        actor.getInventory().selected = 0;
        actor.setItemSlot(EquipmentSlot.MAINHAND, main);
        actor.setItemSlot(EquipmentSlot.HEAD, head);
        actor.setItemSlot(EquipmentSlot.CHEST, chest);
        actor.setItemSlot(EquipmentSlot.LEGS, legs);
        actor.setItemSlot(EquipmentSlot.FEET, feet);
        resend(actor);
    }

    static void resend(ServerPlayer actor) {
        List<Pair<EquipmentSlot, ItemStack>> list = new ArrayList<>();
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD,
                EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            list.add(Pair.of(slot, actor.getItemBySlot(slot).copy()));
        }
        actor.serverLevel().getChunkSource().broadcast(actor, new ClientboundSetEquipmentPacket(actor.getId(), list));
    }

    static void removeActors(ServerPlayer player) {
        var list = player.getServer().getPlayerList();
        for (String name : ACTORS) {
            ServerPlayer actor = list.getPlayerByName(name);
            if (actor != null) {
                actor.getInventory().clearContent();
                list.remove(actor);
            }
        }
        ACTORS.clear();
    }

    /** Zwart geverfd leer: ziet eruit als een tactisch pak. */
    static ItemStack black(net.minecraft.world.item.Item leather) {
        ItemStack stack = new ItemStack(leather);
        stack.set(DataComponents.DYED_COLOR, new DyedItemColor(0x1C1D22, false));
        return stack;
    }

    /** Een soldaat in zwart met een vest met tekst op de rug, en dit in zijn hand. */
    static void operator(ServerPlayer actor, ItemStack inHand, String backText, boolean helmet) {
        dress(actor, inHand, helmet ? black(Items.LEATHER_HELMET) : ItemStack.EMPTY, black(Items.LEATHER_CHESTPLATE),
                black(Items.LEATHER_LEGGINGS), black(Items.LEATHER_BOOTS));
        com.senne.imttech.guns.Gear.setVest(actor, VestTour.vest(com.senne.imttech.armor.PlateTier.STEEL,
                com.senne.imttech.armor.PlateTier.STEEL, 3, backText, net.minecraft.world.item.DyeColor.WHITE, -1));
        resend(actor);
    }

    // ================================================================ De wapenkamer

    static final BlockPos ARMORY = new BlockPos(3000, 150, 3000);

    static void armory(ServerLevel level) {
        BlockPos o = ARMORY;
        int x = o.getX(), y = o.getY(), z = o.getZ();
        BlockState tiles = Blocks.DEEPSLATE_TILES.defaultBlockState();
        shell(level, x - 9, y, z - 10, x + 9, y + 8, z + 6, Blocks.POLISHED_DEEPSLATE.defaultBlockState(), tiles,
                Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
        VisualCheck.buildArmoryAt(level, o);
        // De zaal van de rondleiding is lichtgrijs: wij maken de vloer en de muren donker.
        for (BlockPos pos : BlockPos.betweenClosed(x - 8, y, z - 9, x + 8, y + 4, z + 5)) {
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.SMOOTH_STONE)) {
                level.setBlock(pos, Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 2);
            } else if (state.is(Blocks.STONE_BRICKS)) {
                level.setBlock(pos, Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 2);
            }
        }
        // Wat buildArmoryAt leeg maakte, weer dicht: achterwand, zijmuren en pilaren.
        fill(level, x - 8, y + 1, z + 5, x + 8, y + 7, z + 5, tiles);
        fill(level, x - 8, y + 5, z + 4, x + 8, y + 7, z + 4, tiles);
        fill(level, x - 4, y + 5, z + 4, x + 4, y + 5, z + 4, Blocks.CHISELED_DEEPSLATE.defaultBlockState());
        for (int dx : new int[] {-7, 7}) {
            fill(level, x + dx, y + 1, z + 4, x + dx, y + 7, z + 4, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
        }
        // Een gele streep op de vloer voor de wand.
        fill(level, x - 8, y, z, x + 8, y, z, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
        // Werkbanken langs de kanten.
        level.setBlock(new BlockPos(x - 5, y + 1, z + 3), ModBlocks.GUNSMITH_TABLE.get().defaultBlockState(), 3);
        level.setBlock(new BlockPos(x - 6, y + 1, z + 3), ModBlocks.RELOADING_BENCH.get().defaultBlockState(), 3);
        level.setBlock(new BlockPos(x + 5, y + 1, z + 3), com.senne.imttech.armor.ArmorRegistry.ARMOR_WORKBENCH.get().defaultBlockState(), 3);
        level.setBlock(new BlockPos(x + 6, y + 1, z + 3), ModBlocks.LASER_WORKBENCH.get().defaultBlockState(), 3);
        // Licht: elk blok verder is een stapje minder, dus lampjes laag en dicht bij wat je wilt zien.
        for (int dx = -6; dx <= 6; dx += 2) {
            light(level, new BlockPos(x + dx, y + 5, z + 2), 15);
            light(level, new BlockPos(x + dx, y + 1, z + 1), 10);
        }
        for (int dx = -6; dx <= 6; dx += 4) {
            light(level, new BlockPos(x + dx, y + 4, z - 2), 14);
            light(level, new BlockPos(x + dx, y + 4, z - 6), 12);
        }
        light(level, new BlockPos(x + 1, y + 3, z + 1), 14);
        light(level, new BlockPos(x - 3, y + 3, z - 1), 14);
    }

    // ================================================================ De laserhal

    static final BlockPos LASERS = new BlockPos(3040, 150, 3000);

    static void laserHall(ServerLevel level, ServerPlayer owner) {
        BlockPos o = LASERS;
        int x = o.getX(), y = o.getY(), z = o.getZ();
        shell(level, x - 1, y - 1, z - 2, x + 9, y + 6, z + 24, Blocks.DEEPSLATE.defaultBlockState(),
                Blocks.DEEPSLATE.defaultBlockState(), Blocks.DEEPSLATE.defaultBlockState());
        shell(level, x, y, z - 1, x + 8, y + 6, z + 23, Blocks.POLISHED_DEEPSLATE.defaultBlockState(),
                Blocks.DEEPSLATE_TILES.defaultBlockState(), Blocks.DEEPSLATE_TILES.defaultBlockState());
        fill(level, x + 4, y, z, x + 4, y, z + 22, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
        for (int dz = 1; dz <= 21; dz += 4) {
            fill(level, x, y + 1, z + dz, x, y + 5, z + dz, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
            fill(level, x + 8, y + 1, z + dz, x + 8, y + 5, z + dz, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
            fill(level, x + 1, y + 5, z + dz, x + 7, y + 5, z + dz, Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
        }
        // Een rooster: liggende velden van muur tot muur, en staande van vloer tot plafond.
        gate(level, 6, ShieldColor.RED, 3);
        bar(level, owner, 2, 7, ShieldColor.RED);
        gate(level, 9, ShieldColor.CYAN, 1);
        bar(level, owner, 6, 10, ShieldColor.RED);
        gate(level, 11, ShieldColor.RED, 4);
        gate(level, 12, ShieldColor.PURPLE, 2);
        bar(level, owner, 3, 13, ShieldColor.CYAN);
        gate(level, 15, ShieldColor.RED, 1);
        bar(level, owner, 5, 16, ShieldColor.RED);
        gate(level, 18, ShieldColor.BLUE, 3);
        // Achterin twee torentjes en twee wachtrobots.
        for (int dx : new int[] {2, 6}) {
            BlockPos turret = new BlockPos(x + dx, y + 1, z + 21);
            level.setBlock(turret, ModBlocks.SECURITY_TURRET.get().defaultBlockState(), 3);
        }
        robot(level, new Vec3(x + 3.5, y + 1, z + 20.5), 180, com.senne.imttech.robot.RobotStyle.SUPER_BATTLE, owner);
        robot(level, new Vec3(x + 5.5, y + 1, z + 20.5), 180, com.senne.imttech.robot.RobotStyle.COMMANDO, owner);
        for (int dz = 1; dz <= 21; dz += 3) {
            light(level, new BlockPos(x + 1, y + 4, z + dz + 1), 11);
            light(level, new BlockPos(x + 7, y + 4, z + dz + 1), 11);
        }
        light(level, new BlockPos(x + 4, y + 4, z + 20), 14);
        light(level, new BlockPos(x + 4, y + 4, z + 1), 12);
    }

    private static void gate(ServerLevel level, int dz, ShieldColor colour, int height) {
        int x = LASERS.getX(), y = LASERS.getY(), z = LASERS.getZ() + dz;
        for (int side : new int[] {1, 7}) {
            Direction facing = side == 1 ? Direction.EAST : Direction.WEST;
            int back = side == 1 ? x : x + 8;
            heat(level, new BlockPos(back, y + 1, z));
            for (int h = 2; h <= height; h++) {
                level.setBlock(new BlockPos(back, y + h, z), ModBlocks.CABLE.get().defaultBlockState(), 3);
            }
            level.setBlockAndUpdate(new BlockPos(x + side, y + height, z), ModBlocks.LASER_EMITTER.get().defaultBlockState()
                    .setValue(LaserEmitterBlock.FACING, facing).setValue(LaserEmitterBlock.COLOR, colour));
        }
    }

    /** Een staand veld: een zender in de vloer en een in het plafond; de stroom loopt onzichtbaar door de blokken. */
    private static void bar(ServerLevel level, ServerPlayer owner, int dx, int dz, ShieldColor colour) {
        int x = LASERS.getX() + dx, y = LASERS.getY(), z = LASERS.getZ() + dz;
        heat(level, new BlockPos(x, y, z));
        // Plafond: een getekende stroomkabel door het plafond naar een generator buiten de zaal.
        for (int cx = x; cx >= LASERS.getX(); cx--) {
            com.senne.imttech.energy.Cables.add(com.senne.imttech.energy.CableKind.POWER, level,
                    new BlockPos(cx, y + 6, z), owner.getUUID());
        }
        heat(level, new BlockPos(LASERS.getX() - 1, y + 6, z));
        level.setBlockAndUpdate(new BlockPos(x, y + 1, z), ModBlocks.LASER_EMITTER.get().defaultBlockState()
                .setValue(LaserEmitterBlock.FACING, Direction.UP).setValue(LaserEmitterBlock.COLOR, colour));
        level.setBlockAndUpdate(new BlockPos(x, y + 5, z), ModBlocks.LASER_EMITTER.get().defaultBlockState()
                .setValue(LaserEmitterBlock.FACING, Direction.DOWN).setValue(LaserEmitterBlock.COLOR, colour));
    }

    static com.senne.imttech.robot.GuardRobotEntity robot(ServerLevel level, Vec3 at, float yaw,
                                                         com.senne.imttech.robot.RobotStyle style, ServerPlayer owner) {
        return robot(level, at, yaw, new com.senne.imttech.robot.RobotParts(style, style, style, style), owner);
    }

    static com.senne.imttech.robot.GuardRobotEntity robot(ServerLevel level, Vec3 at, float yaw,
                                                         com.senne.imttech.robot.RobotParts parts, ServerPlayer owner) {
        if (DevWorld.spawnStill(level, ModEntities.GUARD_ROBOT.get(), BlockPos.containing(at), yaw)
                instanceof com.senne.imttech.robot.GuardRobotEntity robot) {
            robot.moveTo(at.x, at.y, at.z, yaw, 0);
            robot.setYBodyRot(yaw);
            robot.setYHeadRot(yaw);
            robot.setParts(parts);
            if (owner != null) {
                robot.setOwner(owner);
            }
            robot.setActive(true);
            return robot;
        }
        return null;
    }

    static com.senne.imttech.raven.RavenSoldierEntity raven(ServerLevel level, Vec3 at, float yaw,
                                                           com.senne.imttech.guns.FirearmType gun) {
        if (!(DevWorld.spawnStill(level, ModEntities.RAVEN_SOLDIER.get(), BlockPos.containing(at), yaw)
                instanceof com.senne.imttech.raven.RavenSoldierEntity soldier)) {
            return null;
        }
        soldier.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)),
                net.minecraft.world.entity.MobSpawnType.SPAWN_EGG, null);
        soldier.moveTo(at.x, at.y, at.z, yaw, 0);
        soldier.setYBodyRot(yaw);
        soldier.setYHeadRot(yaw);
        ItemStack weapon = com.senne.imttech.guns.FirearmItem.loaded(gun, com.senne.imttech.guns.GunMaterial.STEEL);
        if (gun == com.senne.imttech.guns.FirearmType.MP5) {
            com.senne.imttech.guns.FirearmItem.setAttachment(weapon, com.senne.imttech.guns.Attachment.RED_DOT);
        } else if (gun == com.senne.imttech.guns.FirearmType.AWP) {
            com.senne.imttech.guns.FirearmItem.setAttachment(weapon, com.senne.imttech.guns.Attachment.SNIPER_SCOPE);
        }
        soldier.arm(weapon);
        soldier.setPack(ItemStack.EMPTY);
        return soldier;
    }

    // ================================================================ De serverzaal

    static final BlockPos SERVERS = new BlockPos(3080, 150, 3000);

    static void serverRoom(ServerLevel level, ServerPlayer owner) {
        BlockPos o = SERVERS;
        int x = o.getX(), y = o.getY(), z = o.getZ();
        shell(level, x - 1, y - 2, z - 3, x + 11, y + 6, z + 19, Blocks.DEEPSLATE.defaultBlockState(),
                Blocks.DEEPSLATE.defaultBlockState(), Blocks.DEEPSLATE.defaultBlockState());
        shell(level, x, y, z - 2, x + 10, y + 6, z + 18, Blocks.POLISHED_DEEPSLATE.defaultBlockState(),
                Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), Blocks.DEEPSLATE_TILES.defaultBlockState());
        fill(level, x + 4, y, z - 1, x + 6, y, z + 17, Blocks.GRAY_CONCRETE.defaultBlockState());
        fill(level, x + 5, y, z - 1, x + 5, y, z + 17, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
        BlockPos core = new BlockPos(x + 5, y + 1, z + 15);
        heat(level, core.below());
        level.setBlock(core, ModBlocks.SECURITY_CORE.get().defaultBlockState()
                .setValue(com.senne.imttech.security.SecurityCoreBlock.FACING, Direction.NORTH), 3);
        if (level.getBlockEntity(core) instanceof com.senne.imttech.security.SecurityCoreBlockEntity be) {
            be.setOwner(owner);
            be.ensureSystem(level);
        }
        List<BlockPos> racks = new ArrayList<>();
        for (int dz = 3; dz <= 14; dz++) {
            for (int side : new int[] {2, 8}) {
                for (int h = 1; h <= 3; h++) {
                    racks.add(new BlockPos(x + side, y + h, z + dz));
                }
            }
        }
        for (int dx : new int[] {2, 3, 4, 6, 7, 8}) {
            racks.add(new BlockPos(x + dx, y + 1, z + 15));
        }
        for (BlockPos pos : racks) {
            if (pos.getY() == y + 1) {
                heat(level, pos.below());
            }
        }
        for (BlockPos pos : racks) {
            Direction facing = pos.getZ() == z + 15 ? Direction.NORTH : pos.getX() < x + 5 ? Direction.EAST : Direction.WEST;
            level.setBlock(pos, ModBlocks.SERVER_RACK.get().defaultBlockState()
                    .setValue(com.senne.imttech.logic.ServerRackBlock.FACING, facing), 3);
        }
        for (BlockPos pos : racks) {
            if (level.getBlockEntity(pos) instanceof com.senne.imttech.logic.ServerRackBlockEntity rack) {
                for (ItemStack part : new ItemStack[] {new ItemStack(ModItems.SERVER_CPU.get()), new ItemStack(ModItems.SERVER_GPU.get()),
                        new ItemStack(ModItems.SERVER_RAM.get()), new ItemStack(ModItems.SERVER_SSD.get()),
                        new ItemStack(ModItems.SERVER_FAN.get()), new ItemStack(ModItems.SERVER_FAN.get()),
                        new ItemStack(ModItems.SERVER_FAN.get()), new ItemStack(ModItems.SERVER_FAN.get())}) {
                    rack.insert(part);
                }
                rack.refresh();
            }
        }
        // Koel licht boven het gangpad, en een gloed achterin.
        for (int dz = 0; dz <= 14; dz += 2) {
            light(level, new BlockPos(x + 4, y + 4, z + dz), 14);
            light(level, new BlockPos(x + 6, y + 4, z + dz), 14);
        }
        light(level, new BlockPos(x + 5, y + 3, z + 17), 15);
        light(level, new BlockPos(x + 5, y + 4, z + 14), 15);
    }

    // ================================================================ De camerakamer

    /** De kern van de schermmuur (de vloer ligt eronder). */
    static final BlockPos CAMWALL = new BlockPos(3130, 151, 3000);

    static void cameraRoom(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos core = CAMWALL;
        int x = core.getX(), y = core.getY(), z = core.getZ();
        shell(level, x - 10, y - 1, z - 9, x + 10, y + 5, z + 9, Blocks.POLISHED_DEEPSLATE.defaultBlockState(),
                Blocks.DEEPSLATE_TILES.defaultBlockState(), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
        VisualCheck.buildCameraWall(player, core);
        for (BlockPos pos : BlockPos.betweenClosed(x - 9, y - 1, z - 8, x + 9, y + 4, z + 8)) {
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.POLISHED_ANDESITE)) {
                level.setBlock(pos, Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 2);
            } else if (state.is(Blocks.STONE_BRICKS)) {
                level.setBlock(pos, Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 2);
            } else if (state.is(Blocks.RED_WOOL) || state.is(Blocks.BLUE_WOOL) || state.is(Blocks.YELLOW_WOOL)) {
                level.setBlock(pos, Blocks.CHISELED_DEEPSLATE.defaultBlockState(), 2);
            }
        }
        // Geen koe of husk, maar indringers: twee Raven-soldaten die de camera's zien.
        for (Entity old : level.getEntities((Entity) null, new AABB(core).inflate(12),
                e -> e instanceof net.minecraft.world.entity.animal.Cow || e instanceof net.minecraft.world.entity.monster.Husk)) {
            old.discard();
        }
        raven(level, new Vec3(x + 5.5, y, z - 2.5), 90, com.senne.imttech.guns.FirearmType.MP5);
        raven(level, new Vec3(x - 4.5, y, z - 2.5), -90, com.senne.imttech.guns.FirearmType.AK_47);
        for (int dz = -1; dz <= 1; dz++) {
            level.setBlock(new BlockPos(x + 7, y, z - 3 + dz), Blocks.BARREL.defaultBlockState(), 3);
            level.setBlock(new BlockPos(x - 7, y, z - 3 + dz), Blocks.IRON_BLOCK.defaultBlockState(), 3);
        }
        for (int dx = -8; dx <= 8; dx += 2) {
            light(level, new BlockPos(x + dx, y + 3, z - 4), 14);
            light(level, new BlockPos(x + dx, y + 3, z - 1), 14);
            light(level, new BlockPos(x + dx, y + 3, z + 4), 13);
        }
    }
}
