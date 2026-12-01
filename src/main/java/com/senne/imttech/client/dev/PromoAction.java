package com.senne.imttech.client.dev;

import com.senne.imttech.ImtTech;
import com.senne.imttech.config.ImtConfig;
import com.senne.imttech.imt.ImtAction;
import com.senne.imttech.registry.ModAttachments;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModEntities;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.satellite.SatelliteMode;
import com.senne.imttech.satellite.SatelliteStrikes;
import com.senne.imttech.satellite.SatelliteUpgrade;
import com.senne.imttech.satellite.SatelliteUpgrades;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** De buitenfoto's met actie, allemaal rond de toren in de vallei. */
final class PromoAction {
    private PromoAction() {}

    /** Het midden van de toren op de grond; alle plekken hieronder zijn ten opzichte hiervan. */
    private static BlockPos c() {
        return PromoLand.tower;
    }

    private static Vec3 rel(double dx, double dy, double dz) {
        BlockPos c = c();
        return new Vec3(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
    }

    /** Zet de speler (zijn ogen op {@code eye}) en laat hem naar {@code to} kijken; plekken ten opzichte van de toren. */
    static void look(DevScript t, int wait, double ex, double ey, double ez, double tx, double ty, double tz) {
        PromoTour.fromTower(t, wait, ex, ey, ez, tx, ty, tz);
    }

    private static float yawTo(Vec3 from, Vec3 to) {
        return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
    }

    private static void clearTrees(ServerLevel level, BlockPos centre, int radius, int up) {
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-radius, -4, -radius), centre.offset(radius, up, radius))) {
            BlockState state = level.getBlockState(pos);
            if ((state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)) && !PromoLand.onTower(pos.getX(), pos.getZ())) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
            }
        }
    }

    /** Geen bomen voor de camera's. */
    static void clearViews(ServerLevel level) {
        BlockPos c = c();
        double[][] cameras = {{115, 28, 35}, {88, 8, 62}, {100, 55, -70}, {70, 4, 24}, {60, 120, 90}};
        for (double[] camera : cameras) {
            clearTrees(level, c.offset((int) camera[0], (int) camera[1], (int) camera[2]), 20, 24);
        }
        for (int dx = 24; dx <= 96; dx += 24) {
            clearTrees(level, c.offset(dx, 6, 0), 26, 30);
        }
    }

    private static void removeCreatures(ServerPlayer player, double radius) {
        PromoSets.clearEntities(player.serverLevel(), new AABB(c()).inflate(radius, 160, radius));
    }

    private static void survival(DevScript t) {
        t.command(0, "gamemode survival @a");
    }

    private static void spectator(DevScript t) {
        t.command(0, "gamemode spectator @a");
    }

    // ================================================================ De robots voor de toren

    static void robots(DevScript t) {
        t.command(0, "time set 12600");
        PromoTour.big(t, 9, 20, true);
        look(t, 0, 60, 8, 0, 0, 20, 0);
        PromoStudio.chunks(t, 20);
        t.onServer(0, player -> {
            ServerLevel level = player.serverLevel();
            removeCreatures(player, 70);
            BlockPos c = c();
            PromoLand.flatten(level, c.getX() + 36, c.getZ() - 12, c.getX() + 56, c.getZ() + 12, c.getY() - 1, 8);
            var super_ = com.senne.imttech.robot.RobotStyle.SUPER_BATTLE;
            var commando = com.senne.imttech.robot.RobotStyle.COMMANDO;
            var battle = com.senne.imttech.robot.RobotStyle.BATTLE;
            var trainer = com.senne.imttech.robot.RobotStyle.TRAINER;
            PromoSets.robot(level, rel(44.0, 0, 0.5), -90, super_, player);
            PromoSets.robot(level, rel(42.6, 0, -1.7), -90, commando, player);
            PromoSets.robot(level, rel(42.6, 0, 2.7), -90, battle, player);
            PromoSets.robot(level, rel(41.2, 0, -3.9), -90, trainer, player);
            PromoSets.robot(level, rel(41.2, 0, 4.9), -90,
                    new com.senne.imttech.robot.RobotParts(battle, commando, super_, trainer), player);
        });
        PromoStudio.fov(t, 70);
        look(t, 40, 50.0, 1.35, 1.6, 30.0, 11.5, -0.2);
        PromoTour.photo(t, 20, "robots_a");
        look(t, 5, 49.0, 1.0, -3.0, 30.0, 11.0, 2.0);
        PromoTour.photo(t, 20, "robots_b");
        PromoStudio.fov(t, 58);
        look(t, 5, 51.5, 2.2, 0.5, 36.0, 6.0, 0.5);
        PromoTour.photo(t, 20, "robots_c");
        t.onServer(0, player -> removeCreatures(player, 70));
    }

    // ================================================================ De satelliet

    private static void maxSatellite(ServerPlayer player) {
        SatelliteUpgrades upgrades = SatelliteUpgrades.START;
        for (SatelliteUpgrade upgrade : SatelliteUpgrade.values()) {
            upgrades = upgrades.with(upgrade, SatelliteUpgrade.MAX_LEVEL);
        }
        player.setData(ModAttachments.SATELLITE, upgrades);
    }

    private static Vec3 onGround(ServerLevel level, double dx, double dz) {
        BlockPos c = c();
        int x = (int) Math.floor(c.getX() + dx), z = (int) Math.floor(c.getZ() + dz);
        return new Vec3(c.getX() + dx, PromoLand.solid(level, x, z), c.getZ() + dz);
    }

    private static void burst(DevScript t, String name, int count, int every) {
        for (int i = 0; i < count; i++) {
            PromoTour.photo(t, Math.max(0, every - 6), String.format(java.util.Locale.ROOT, "%s_%02d", name, i));
        }
    }

    static void strike(DevScript t) {
        t.command(0, "time set 12350");
        PromoTour.big(t, 9, 20, true);
        look(t, 0, 20, 14, -110, -6, 14, -70);
        PromoStudio.chunks(t, 40);
        t.onServer(0, player -> {
            ServerLevel level = player.serverLevel();
            removeCreatures(player, 110);
            maxSatellite(player);
            BlockPos c = c();
            PromoLand.flatten(level, c.getX() - 22, c.getZ() - 90, c.getX() + 20, c.getZ() - 56, c.getY() - 1, 10);
            for (int dx = -30; dx <= 30; dx += 20) {
                clearTrees(level, c.offset(dx, 6, -90), 18, 24);
            }
        });
        PromoStudio.fov(t, 80);
        look(t, 20, 5, 5.6, -89, -9, 13, -69);
        PromoStudio.chunks(t, 40);
        t.onServer(0, player -> {
            ServerLevel level = player.serverLevel();
            for (int i = 0; i < 5; i++) {
                Vec3 spot = onGround(level, -9 + (i % 2) * 3, -76 + i * 2.6);
                PromoSets.raven(level, spot, -125, com.senne.imttech.guns.FirearmType.values()[i % 5]);
            }
            SatelliteStrikes.start(level, onGround(level, -13, -78), player.getUUID(), SatelliteMode.SWEEP, null,
                    onGround(level, -3, -66));
        });
        t.pause(24);
        burst(t, "strike_sweep", 22, 6);
        t.pause(100);
        t.command(0, "time set 12750");
        look(t, 5, 9, 7.0, -91, -9, 10, -71);
        t.onServer(20, player -> SatelliteStrikes.start(player.serverLevel(), onGround(player.serverLevel(), -9, -73),
                player.getUUID(), SatelliteMode.BOMBARDMENT, null, null));
        t.pause(28);
        burst(t, "strike_bomb", 24, 6);
        t.pause(100);
        t.onServer(0, player -> removeCreatures(player, 110));
    }

    // ================================================================ De schildkoepel met een aanval

    private static BlockPos domeSpot;

    private static void compound(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos spot = PromoLand.findFlat(level, c().getX() + 80, c().getZ() + 150, 48, 18);
        int top = spot.getY() - 1;
        PromoLand.flatten(level, spot.getX() - 22, spot.getZ() - 20, spot.getX() + 30, spot.getZ() + 20, top, 14);
        for (int dx = -26; dx <= 46; dx += 18) {
            clearTrees(level, spot.offset(dx, 2, 0), 24, 28);
        }
        BlockPos b = new BlockPos(spot.getX(), top + 1, spot.getZ());
        domeSpot = b;
        int x = b.getX(), y = b.getY(), z = b.getZ();
        // Een klein, modern huis met een zonnepanelendak.
        BlockState wall = Blocks.WHITE_CONCRETE.defaultBlockState();
        BlockState dark = Blocks.GRAY_CONCRETE.defaultBlockState();
        PromoSets.fill(level, x - 8, y - 1, z - 6, x - 2, y - 1, z + 6, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        for (int dz = -5; dz <= 5; dz++) {
            for (int dx = -7; dx <= -3; dx++) {
                boolean edge = dx == -7 || dx == -3 || dz == -5 || dz == 5;
                if (edge) {
                    for (int h = 0; h <= 4; h++) {
                        boolean corner = (dx == -7 || dx == -3) && (dz == -5 || dz == 5);
                        BlockState state = corner || h == 4 ? dark : h >= 1 && h <= 2 && Math.abs(dz) != 5
                                ? Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState() : wall;
                        level.setBlock(new BlockPos(x + dx, y + h, z + dz), state, 2);
                    }
                }
                level.setBlock(new BlockPos(x + dx, y + 5, z + dz), dark, 2);
                if (!edge) {
                    level.setBlock(new BlockPos(x + dx, y + 6, z + dz), ModBlocks.SOLAR_PANEL.get().defaultBlockState(), 3);
                }
            }
        }
        for (int dz = -3; dz <= 3; dz += 3) {
            level.setBlock(new BlockPos(x - 5, y + 4, z + dz), Blocks.SEA_LANTERN.defaultBlockState(), 2);
        }
        PromoSets.fill(level, x - 3, y, z, x - 3, y + 2, z, Blocks.AIR.defaultBlockState());
        // De koepel.
        level.setBlockAndUpdate(b, ModBlocks.DOME_GENERATOR.get().defaultBlockState());
        DevWorld.powerNextTo(level, b.east());
        if (level.getBlockEntity(b) instanceof com.senne.imttech.shield.DomeGeneratorBlockEntity dome) {
            dome.setOwner(player);
            dome.setRadius(1);
            dome.setColour(com.senne.imttech.shield.ShieldColor.CYAN);
            dome.setEnabled(false);
        }
        // Raketturrets en lasertorentjes buiten de koepel, aan de kant van de aanval.
        for (int dz : new int[] {-12, 12}) {
            BlockPos rocket = new BlockPos(x + 13, y, z + dz);
            DevWorld.powerNextTo(level, rocket.west());
            level.setBlockAndUpdate(rocket, ModBlocks.ROCKET_TURRET.get().defaultBlockState());
            if (level.getBlockEntity(rocket) instanceof com.senne.imttech.turret.TurretBlockEntity turret) {
                turret.setOwner(player);
            }
            BlockPos laser = new BlockPos(x + 8, y, z + dz + (dz < 0 ? -3 : 3));
            level.setBlockAndUpdate(laser, ModBlocks.SECURITY_TURRET.get().defaultBlockState());
            BlockPos core = laser.west();
            DevWorld.powerNextTo(level, core.west());
            level.setBlockAndUpdate(core, ModBlocks.SECURITY_CORE.get().defaultBlockState());
            if (level.getBlockEntity(core) instanceof com.senne.imttech.security.SecurityCoreBlockEntity be) {
                be.setOwner(player);
            }
            if (level.getBlockEntity(laser) instanceof com.senne.imttech.turret.TurretBlockEntity turret) {
                turret.setOwner(player);
            }
        }
        ImtTech.LOGGER.info("[promo] koepel bij {}", b);
    }

    private static Vec3 dome(double dx, double dy, double dz) {
        return new Vec3(domeSpot.getX() + 0.5 + dx, domeSpot.getY() + dy, domeSpot.getZ() + 0.5 + dz);
    }

    private static void domeCam(DevScript t, int wait, double ex, double ey, double ez, double tx, double ty, double tz) {
        t.onServer(wait, player -> {
            Vec3 eye = dome(ex, ey, ez), to = dome(tx, ty, tz);
            Vec3 d = to.subtract(eye);
            float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(player.serverLevel(), eye.x, eye.y - 1.62, eye.z, yawTo(eye, to), pitch);
        });
    }

    static void dome(DevScript t) {
        t.command(0, "time set 12900");
        PromoTour.big(t, 9, 18, true);
        look(t, 0, 80, 30, 150, 0, 20, 60);
        PromoStudio.chunks(t, 40);
        t.onServer(0, player -> {
            removeCreatures(player, 220);
            compound(player);
        });
        t.pause(60);
        domeCam(t, 0, 34, 9, 18, 0, 6, 0);
        PromoStudio.chunks(t, 40);
        t.onServer(0, player -> {
            if (player.serverLevel().getBlockEntity(domeSpot)
                    instanceof com.senne.imttech.shield.DomeGeneratorBlockEntity dome) {
                dome.setEnabled(true);
            }
        });
        PromoStudio.fov(t, 68);
        t.pause(16);
        burst(t, "dome_rising", 4, 10);
        t.pause(60);
        PromoTour.photo(t, 0, "dome_up");
        // De aanval: raid drones van buiten, en pijlen die op het schild stuiten.
        t.onServer(0, player -> {
            ServerLevel level = player.serverLevel();
            double[][] drones = {{19, 9, -6}, {22, 13, 3}, {17, 15, 9}, {21, 7, 11}, {15, 18, -3}, {24, 11, -11}};
            for (double[] d : drones) {
                Vec3 at = dome(d[0], d[1], d[2]);
                Entity drone = DevWorld.spawnStill(level, ModEntities.RAID_DRONE.get(), BlockPos.containing(at), 90);
                if (drone != null) {
                    drone.moveTo(at.x, at.y, at.z, 90, 0);
                }
            }
            for (int i = 0; i < 5; i++) {
                var arrow = new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, level);
                Vec3 from = dome(20, 5 + i * 1.5, -8 + i * 4);
                arrow.setPos(from.x, from.y, from.z);
                arrow.setDeltaMovement(-1.8, 0.05, 0);
                level.addFreshEntity(arrow);
            }
        });
        burst(t, "dome_attack", 20, 7);
        domeCam(t, 0, 28, 3, -16, 2, 8, 2);
        t.onServer(0, player -> {
            ServerLevel level = player.serverLevel();
            double[][] drones = {{18, 10, -4}, {20, 14, 6}, {16, 8, 12}};
            for (double[] d : drones) {
                Vec3 at = dome(d[0], d[1], d[2]);
                Entity drone = DevWorld.spawnStill(level, ModEntities.RAID_DRONE.get(), BlockPos.containing(at), 90);
                if (drone != null) {
                    drone.moveTo(at.x, at.y, at.z, 90, 0);
                }
            }
        });
        burst(t, "dome_low", 14, 7);
        t.pause(40);
        t.command(0, "time set 12850");
        PromoStudio.fov(t, 66);
        domeCam(t, 5, 22, 4.2, 12.5, 0, 6.5, -1);
        PromoTour.photo(t, 30, "dome_close_a");
        domeCam(t, 5, 21, 2.0, -9, -2, 8.5, 2);
        PromoTour.photo(t, 30, "dome_close_b");
        t.command(0, "time set 13700");
        domeCam(t, 5, 22, 4.2, 12.5, 0, 6.5, -1);
        PromoTour.photo(t, 30, "dome_close_night");
        t.onServer(0, player -> PromoSets.clearEntities(player.serverLevel(), new AABB(domeSpot).inflate(60)));
    }

    // ================================================================ Vliegen met het pak

    private static void facing(DevScript t, int wait, double tx, double ty, double tz, float pitch) {
        t.step(wait, () -> {
            var player = Minecraft.getInstance().player;
            if (player != null) {
                Vec3 to = rel(tx, ty, tz);
                float yaw = yawTo(player.position(), to);
                player.setYRot(yaw);
                player.yRotO = yaw;
                player.setXRot(pitch);
                player.xRotO = pitch;
            }
        });
    }

    private static void lift(DevScript t, int wait, double dx, double dy, double dz, double tx, double ty, double tz,
                             float pitch) {
        t.onServer(wait, player -> {
            Vec3 at = rel(dx, dy, dz);
            player.teleportTo(player.serverLevel(), at.x, at.y, at.z, yawTo(at, rel(tx, ty, tz)), pitch);
        });
    }

    static void flight(DevScript t) {
        t.command(0, "time set 12850");
        PromoTour.big(t, 9, 22, true);
        look(t, 0, 104, 56, -72, 0, 56, 0);
        PromoStudio.chunks(t, 60);
        t.onServer(0, player -> {
            removeCreatures(player, 120);
            player.getInventory().clearContent();
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.TECH_CHESTPLATE.get()));
            player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.TECH_LEGGINGS.get()));
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.TECH_BOOTS.get()));
            DevWorld.wearGlasses(player);
        });
        survival(t);
        stand(t, 10, 62, 8, 0, 40, 4);
        PromoStudio.fov(t, 72);
        t.pause(40);
        // Dubbel tikken zet de stuwraketten aan; spatie vasthouden om te stijgen.
        t.key(10, () -> Minecraft.getInstance().options.keyJump, true);
        t.key(2, () -> Minecraft.getInstance().options.keyJump, false);
        t.key(2, () -> Minecraft.getInstance().options.keyJump, true);
        t.probe(30, "promo stijgen");
        t.key(0, () -> Minecraft.getInstance().options.keyJump, false);
        t.camera(0, CameraType.THIRD_PERSON_BACK);
        t.step(0, () -> PromoStudio.cameraDistance = 4.4f);
        lift(t, 2, 100, 54, -68, 0, 60, 0, 2);
        PromoStudio.chunks(t, 5);
        t.probe(0, "promo hoog");
        burst(t, "flight_hover", 3, 8);
        // Stukje schuin naast de camera, dan staat de toren niet recht achter je hoofd.
        lift(t, 2, 98, 56, -66, -6, 58, 34, 4);
        t.pause(20);
        burst(t, "flight_side", 2, 8);
        lift(t, 2, 108, 54, -74, 0, 60, 0, 2);
        t.pause(20);
        t.key(0, () -> Minecraft.getInstance().options.keyUp, true);
        t.key(0, () -> Minecraft.getInstance().options.keySprint, true);
        burst(t, "flight_boost", 6, 6);
        t.probe(0, "promo boost");
        t.key(0, () -> Minecraft.getInstance().options.keyUp, false);
        t.key(0, () -> Minecraft.getInstance().options.keySprint, false);
        // Van voren: je kijkt van de toren weg, de camera voor je kijkt terug naar de toren en de zonsondergang.
        lift(t, 20, 92, 54, -62, 190, 52, -130, -4);
        t.camera(0, CameraType.THIRD_PERSON_FRONT);
        t.step(0, () -> PromoStudio.cameraDistance = 3.4f);
        t.pause(30);
        t.probe(0, "promo voorkant");
        burst(t, "flight_front_hover", 3, 8);
        lift(t, 2, 92, 54, -62, 170, 50, -150, -10);
        t.pause(20);
        burst(t, "flight_front_low", 2, 8);
        t.camera(0, CameraType.FIRST_PERSON);
        t.step(0, () -> PromoStudio.cameraDistance = -1);
        t.onServer(0, player -> {
            for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                    EquipmentSlot.FEET}) {
                player.setItemSlot(slot, ItemStack.EMPTY);
            }
        });
        spectator(t);
    }

    // ================================================================ Eerste persoon: wapens

    private static void stand(DevScript t, int wait, double dx, double dz, double tx, double ty, double tz) {
        t.onServer(wait, player -> {
            ServerLevel level = player.serverLevel();
            Vec3 at = onGround(level, dx, dz);
            Vec3 to = rel(tx, ty, tz);
            Vec3 eye = at.add(0, 1.62, 0);
            Vec3 d = to.subtract(eye);
            float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            player.teleportTo(level, at.x, at.y, at.z, yawTo(eye, to), pitch);
        });
    }

    static void gun(DevScript t) {
        t.command(0, "time set 12450");
        PromoTour.big(t, 9, 20, false);
        look(t, 0, 70, 6, 20, 0, 20, 0);
        PromoStudio.chunks(t, 40);
        t.step(0, () -> {
            PromoStudio.noHud = true;
            Minecraft.getInstance().gameRenderer.setRenderBlockOutline(false);
        });
        survival(t);
        t.onServer(0, player -> {
            ServerLevel level = player.serverLevel();
            removeCreatures(player, 100);
            BlockPos c = c();
            PromoLand.flatten(level, c.getX() + 44, c.getZ() + 6, c.getX() + 74, c.getZ() + 34, c.getY() - 1, 8);
            player.getInventory().clearContent();
            for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                    EquipmentSlot.FEET}) {
                player.setItemSlot(slot, ItemStack.EMPTY);
            }
            ItemStack ak = com.senne.imttech.guns.FirearmItem.loaded(com.senne.imttech.guns.FirearmType.AK_47,
                    com.senne.imttech.guns.GunMaterial.STEEL);
            com.senne.imttech.guns.FirearmItem.setAttachment(ak, com.senne.imttech.guns.Attachment.RED_DOT);
            com.senne.imttech.guns.FirearmItem.setAttachment(ak, com.senne.imttech.guns.Attachment.VERTICAL_GRIP);
            player.getInventory().setItem(0, ak);
            player.getInventory().selected = 0;
        });
        PromoStudio.fov(t, 70);
        stand(t, 5, 66, 22, 30, 7, 16);
        t.pause(40);
        // Het wapen bekijken, met de toren en de zonsondergang erachter.
        t.step(0, () -> net.minecraft.client.KeyMapping.click(com.senne.imttech.client.ImtKeys.GUN_INSPECT.getKey()));
        for (int i = 0; i < 8; i++) {
            PromoTour.photo(t, 1, "gun_inspect_" + i);
        }
        t.pause(80);
        // Twee Raven-soldaten voor je, dan richten en schieten.
        t.onServer(0, player -> {
            ServerLevel level = player.serverLevel();
            PromoSets.raven(level, onGround(level, 54.5, 20.0), -90, com.senne.imttech.guns.FirearmType.MP5);
            PromoSets.raven(level, onGround(level, 52.0, 24.5), -90, com.senne.imttech.guns.FirearmType.AK_47);
        });
        stand(t, 10, 66, 22, 54.5, 1.4, 20.0);
        t.pause(30);
        PromoTour.photo(t, 0, "gun_hip");
        t.key(0, () -> Minecraft.getInstance().options.keyUse, true);
        PromoTour.photo(t, 20, "gun_aim");
        t.key(0, () -> Minecraft.getInstance().options.keyUse, false);
        t.pause(10);
        t.key(0, () -> Minecraft.getInstance().options.keyAttack, true);
        for (int i = 0; i < 6; i++) {
            t.shot(1, "gun_fire_" + i);
        }
        t.key(0, () -> Minecraft.getInstance().options.keyAttack, false);
        t.pause(10);
        t.step(0, () -> {
            PromoStudio.noHud = false;
            Minecraft.getInstance().gameRenderer.setRenderBlockOutline(true);
            Minecraft.getInstance().options.hideGui = true;
        });
        t.onServer(0, player -> {
            removeCreatures(player, 100);
            player.getInventory().clearContent();
        });
        spectator(t);
    }

    // ================================================================ De bril: HUD, doelwitten, het G-menu

    static void hud(DevScript t) {
        t.command(0, "time set 9500");
        PromoTour.big(t, 9, 20, true);
        look(t, 0, 70, 6, -24, 0, 20, 0);
        PromoStudio.chunks(t, 40);
        t.onServer(0, player -> {
            ServerLevel level = player.serverLevel();
            removeCreatures(player, 100);
            BlockPos c = c();
            PromoLand.flatten(level, c.getX() + 40, c.getZ() - 44, c.getX() + 74, c.getZ() - 12, c.getY() - 1, 8);
            player.getInventory().clearContent();
            DevWorld.wearGlasses(player);
            DevWorld.freshArsenal(player, 8);
        });
        // Ver weg en terug: dan stuurt de server dit stuk opnieuw, met het licht na het graafwerk.
        t.pause(100);
        look(t, 0, 900, 60, 700, 960, 40, 700);
        PromoStudio.chunks(t, 40);
        look(t, 0, 70, 6, -24, 0, 20, 0);
        PromoStudio.chunks(t, 60);
        survival(t);
        t.step(0, () -> Minecraft.getInstance().options.hideGui = false);
        stand(t, 0, 66, -18, 30, 6, -40);
        t.pause(150);
        t.onServer(0, player -> {
            ServerLevel level = player.serverLevel();
            Entity soldier = PromoSets.raven(level, onGround(level, 58.0, -25.0), -50, com.senne.imttech.guns.FirearmType.AK_47);
            Entity second = PromoSets.raven(level, onGround(level, 51.5, -26.0), -55, com.senne.imttech.guns.FirearmType.MP5);
            Entity husk = DevWorld.spawnStill(level, EntityType.HUSK, BlockPos.containing(onGround(level, 55.5, -33.5)), -40);
            Entity drone = DevWorld.spawnStill(level, ModEntities.RAID_DRONE.get(),
                    BlockPos.containing(onGround(level, 53.5, -31.0)).above(4), -50);
            for (Entity target : new Entity[] {soldier, second, drone}) {
                if (target != null) {
                    com.senne.imttech.imt.ImtServer.handleMark(player, target.getId());
                }
            }
        });
        t.action(10, ImtAction.TOGGLE_THREAT_SCAN);
        stand(t, 5, 66, -18, 58.0, 1.4, -25.0);
        PromoStudio.fov(t, 68);
        t.pause(130);
        PromoTour.photo(t, 0, "hud_a");
        stand(t, 5, 66, -18, 55.5, 2.2, -28.5);
        PromoTour.photo(t, 40, "hud_b");
        t.action(0, ImtAction.ORE_SCAN);
        t.pause(30);
        PromoTour.photo(t, 0, "hud_ores_a");
        stand(t, 5, 66, -18, 54.0, -1.5, -27.0);
        PromoTour.photo(t, 40, "hud_ores_b");
        stand(t, 5, 66, -18, 55.5, 2.2, -28.5);
        t.step(0, () -> com.senne.imttech.client.ImtClientState.menuTab = com.senne.imttech.client.MenuTab.DRONES);
        t.open(30, com.senne.imttech.client.ImtMenuScreen::new);
        PromoTour.photo(t, 30, "gmenu_drones");
        t.close(5);
        t.step(0, () -> com.senne.imttech.client.ImtClientState.menuTab = com.senne.imttech.client.MenuTab.COMBAT);
        t.action(5, ImtAction.TOGGLE_THREAT_SCAN);
        t.action(5, ImtAction.CLEAR_MARKS);
        t.step(5, () -> Minecraft.getInstance().options.hideGui = true);
        t.onServer(0, player -> {
            removeCreatures(player, 100);
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        });
        spectator(t);
    }

    // ================================================================ De holotafel en een drone-zwerm

    static void holo(DevScript t) {
        t.command(0, "time set 13300");
        PromoTour.big(t, 9, 20, true);
        look(t, 0, 60, 8, -30, 0, 20, 0);
        PromoStudio.chunks(t, 40);
        t.onServer(0, player -> {
            ServerLevel level = player.serverLevel();
            removeCreatures(player, 100);
            BlockPos c = c();
            PromoLand.flatten(level, c.getX() + 40, c.getZ() - 40, c.getX() + 74, c.getZ() - 12, c.getY() - 1, 8);
            BlockPos table = c.offset(52, 0, -24);
            level.setBlockAndUpdate(table, ModBlocks.HOLO_TABLE.get().defaultBlockState());
            DevWorld.powerNextTo(level, table.south());
            DevWorld.wearGlasses(player);
            if (level.getBlockEntity(table) instanceof com.senne.imttech.holo.HoloTableBlockEntity holo) {
                holo.setRange(9);
                holo.setScale(9);
                holo.setSpin(false);
                holo.setMode(com.senne.imttech.holo.HoloMode.MAP);
            }
            var tech = PromoSets.actor(level, "Sunny", c.getX() + 50.6, c.getY(), c.getZ() - 23.4, -95, 20);
            PromoSets.operator(tech, ItemStack.EMPTY, "I.M.T", false);
            tech.setItemSlot(EquipmentSlot.HEAD, DevWorld.ownGlasses(tech));
            PromoSets.resend(tech);
        });
        t.pause(260);
        PromoStudio.fov(t, 66);
        look(t, 0, 57.6, 2.9, -21.6, 49.0, 2.0, -24.0);
        PromoTour.photo(t, 40, "holo_a");
        look(t, 5, 56.5, 3.6, -27.8, 49.0, 1.8, -22.6);
        PromoTour.photo(t, 30, "holo_b");
        t.command(0, "time set 18000");
        look(t, 5, 57.6, 2.9, -21.6, 49.0, 2.0, -24.0);
        PromoTour.photo(t, 60, "holo_night");
        t.onServer(0, PromoSets::removeActors);
        t.onServer(0, player -> player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY));
    }

    static void swarm(DevScript t) {
        t.command(0, "time set 12700");
        PromoTour.big(t, 9, 20, true);
        look(t, 0, 80, 14, 0, 0, 30, 0);
        PromoStudio.chunks(t, 40);
        t.onServer(0, player -> {
            ServerLevel level = player.serverLevel();
            removeCreatures(player, 100);
            BlockPos c = c();
            PromoLand.flatten(level, c.getX() + 52, c.getZ() - 8, c.getX() + 76, c.getZ() + 8, c.getY() - 1, 8);
            var leader = PromoSets.actor(level, "Ari", c.getX() + 62.5, c.getY(), c.getZ() + 1.0, 92, -12);
            PromoSets.operator(leader, ItemStack.EMPTY, "I.M.T", false);
            leader.setItemSlot(EquipmentSlot.HEAD, DevWorld.ownGlasses(leader));
            PromoSets.resend(leader);
            // Een V van drones die van hem weg naar de toren vliegen.
            double[][] drones = {{58.5, 3.4, 0.9}, {56.0, 4.2, -2.0}, {56.0, 4.0, 3.8}, {53.0, 5.4, -4.6}, {53.0, 5.0, 6.6},
                    {49.5, 6.8, -7.4}, {49.5, 6.2, 9.4}, {52.0, 7.8, 1.2}, {47.0, 9.4, -2.6}, {47.0, 9.0, 5.0}, {60.2, 4.6, -3.4}};
            for (double[] d : drones) {
                Vec3 at = rel(d[0], d[1], d[2]);
                Entity drone = DevWorld.spawnStill(level, ModEntities.DRONE.get(), BlockPos.containing(at), 90);
                if (drone != null) {
                    drone.moveTo(at.x, at.y, at.z, 90, 0);
                }
            }
        });
        PromoStudio.fov(t, 70);
        look(t, 40, 66.6, 2.3, 3.2, 30.0, 13.0, -1.0);
        PromoTour.photo(t, 20, "swarm_a");
        PromoTour.photo(t, 3, "swarm_a2");
        look(t, 5, 66.0, 1.3, -1.6, 40.0, 11.0, 3.0);
        PromoTour.photo(t, 20, "swarm_b");
        PromoStudio.fov(t, 55);
        look(t, 5, 69.0, 3.4, 5.0, 45.0, 7.0, -1.0);
        PromoTour.photo(t, 20, "swarm_c");
        t.onServer(0, PromoSets::removeActors);
        t.onServer(0, player -> removeCreatures(player, 100));
    }

    // ================================================================ De bunker van Raven (die de wereld zelf maakte)

    static void ravens(DevScript t) {
        t.command(0, "time set 23250");
        PromoTour.big(t, 9, 16, true);
        t.onServer(0, player -> player.teleportTo(player.serverLevel(), 2820, 140, -1688, -90, 15));
        PromoStudio.chunks(t, 40);
        t.onServer(0, player -> {
            ServerLevel level = player.serverLevel();
            PromoSets.clearEntities(level, new AABB(2830, 100, -1706, 2850, 140, -1670));
            double[][] squad = {{2845.5, -1688.0}, {2846.5, -1691.0}, {2846.5, -1685.0}, {2848.0, -1693.5},
                    {2848.0, -1682.5}};
            com.senne.imttech.guns.FirearmType[] guns = {com.senne.imttech.guns.FirearmType.AK_47,
                    com.senne.imttech.guns.FirearmType.MP5, com.senne.imttech.guns.FirearmType.AWP,
                    com.senne.imttech.guns.FirearmType.REMINGTON_870, com.senne.imttech.guns.FirearmType.GLOCK_19};
            StringBuilder heights = new StringBuilder();
            for (int i = 0; i < squad.length; i++) {
                int ground = PromoLand.solid(level, (int) Math.floor(squad[i][0]), (int) Math.floor(squad[i][1]));
                heights.append(ground).append(' ');
                PromoSets.raven(level, new Vec3(squad[i][0], ground, squad[i][1]), 90, guns[i]);
            }
            ImtTech.LOGGER.info("[promo] soldaten op hoogte {}", heights);
        });
        squadCam(t, 2841.4, 0.9, -1687.0, 2852, 3.4, -1688.4, 66, "ravens_a");
        squadCam(t, 2842.6, 0.7, -1690.2, 2850, 3.2, -1686.6, 70, "ravens_b");
        squadCam(t, 2843.3, 1.5, -1686.1, 2850, 2.6, -1689.4, 64, "ravens_c");
        t.command(0, "time set 12700");
        squadCam(t, 2841.4, 0.9, -1687.0, 2852, 3.4, -1688.4, 66, "ravens_dusk_a");
        squadCam(t, 2842.6, 0.7, -1690.2, 2850, 3.2, -1686.6, 70, "ravens_dusk_b");
        t.onServer(0, player -> PromoSets.clearEntities(player.serverLevel(), new AABB(2830, 100, -1706, 2850, 140, -1670)));
    }

    /** Camera bij de bunker; de hoogtes zijn ten opzichte van de grond waar de voorste soldaat staat. */
    private static void squadCam(DevScript t, double ex, double ey, double ez, double tx, double ty, double tz, int fov,
                                 String name) {
        PromoStudio.fov(t, fov);
        t.onServer(5, player -> {
            int ground = PromoLand.solid(player.serverLevel(), 2845, -1688);
            Vec3 eye = new Vec3(ex, ground + ey, ez), to = new Vec3(tx, ground + ty, tz);
            Vec3 d = to.subtract(eye);
            float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(player.serverLevel(), eye.x, eye.y - 1.62, eye.z, yawTo(eye, to), pitch);
        });
        PromoStudio.chunks(t, 20);
        PromoTour.photo(t, 5, name);
    }

    static void bunkerLook(DevScript t) {
        t.command(0, "time set 12300");
        PromoTour.big(t, 9, 14, true);
        PromoTour.findStructure(t, "biebia_bunker", new BlockPos(-300, 80, 200), box -> PromoTour.bunkerBox = box);
        t.onServer(0, player -> {
            if (PromoTour.bunkerBox != null) {
                var box = PromoTour.bunkerBox;
                player.teleportTo(player.serverLevel(), box.minX() - 30, box.minY() + 20, (box.minZ() + box.maxZ()) / 2.0, -90, 15);
            }
        });
        PromoStudio.chunks(t, 40);
        t.onServer(0, player -> {
            if (PromoTour.bunkerBox == null) {
                return;
            }
            ServerLevel level = player.serverLevel();
            var box = PromoTour.bunkerBox;
            var registry = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
            var structure = registry.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "biebia_bunker"));
            var start = level.getChunk((box.minX() + box.maxX()) >> 5, (box.minZ() + box.maxZ()) >> 5)
                    .getStartForStructure(structure);
            var found = level.structureManager().startsForStructure(
                    new net.minecraft.world.level.ChunkPos(new BlockPos(box.getCenter())), s -> s == structure);
            var all = start != null ? java.util.List.of(start) : found;
            for (var s : all) {
                for (var piece : s.getPieces()) {
                    var tag = piece.createTag(
                            net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext.fromLevel(level));
                    ImtTech.LOGGER.info("[promo] bunkerstuk {} {} {}", tag.getString("Template"), tag.getString("Rot"),
                            piece.getBoundingBox());
                }
            }
        });
        t.pause(20);
    }
}
