package com.senne.imttech.client.dev;

import com.mojang.datafixers.util.Pair;
import com.senne.imttech.ImtTech;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

/** De rondleiding voor de promofoto's: gradlew runVisualCheck -Ponly=promo,scout */
final class PromoTour {
    private PromoTour() {}

    private static Set<String> parts = Set.of();

    static long seed() {
        for (String part : parts) {
            if (part.startsWith("seed")) {
                return Long.parseLong(part.substring(4));
            }
        }
        return 8675309L;
    }

    static boolean has(String part) {
        return parts.contains(part);
    }

    static void build(DevScript t, Set<String> only) {
        parts = only;
        t.step(0, () -> {
            DevWorld.command("gamerule doDaylightCycle false");
            DevWorld.command("gamerule doWeatherCycle false");
            DevWorld.command("gamerule doMobSpawning false");
            DevWorld.command("gamerule imttechRaidGriefing false");
            DevWorld.command("gamerule imttechRaidDrones false");
            DevWorld.command("gamerule sendCommandFeedback false");
            DevWorld.command("weather clear");
            DevWorld.command("time set 1000");
            DevWorld.command("gamemode spectator @a");
        });
        if (has("scout")) {
            scout(t);
        }
        if (has("scout2")) {
            scout2(t);
        }
        if (has("sets")) {
            indoor(t);
        }
        if (has("natural")) {
            naturalTower(t);
        }
        if (has("hero")) {
            hero(t);
        }
        if (parts.stream().anyMatch(ACTION::contains) || has("action")) {
            ensureTower(t);
            java.util.Map<String, java.util.function.Consumer<DevScript>> scenes = new java.util.LinkedHashMap<>();
            scenes.put("robots", PromoAction::robots);
            scenes.put("swarm", PromoAction::swarm);
            scenes.put("holo", PromoAction::holo);
            scenes.put("hud", PromoAction::hud);
            scenes.put("gun", PromoAction::gun);
            scenes.put("flight", PromoAction::flight);
            scenes.put("strike", PromoAction::strike);
            scenes.put("dome", PromoAction::dome);
            scenes.forEach((name, scene) -> {
                if (has(name) || has("action")) {
                    scene.accept(t);
                }
            });
        }
        if (has("bunker")) {
            PromoAction.bunkerLook(t);
        }
        if (has("ravens")) {
            PromoAction.ravens(t);
        }
        t.pause(40);
    }

    private static final Set<String> ACTION = Set.of("robots", "swarm", "holo", "hud", "gun", "flight", "strike", "dome");

    // ================================================================ De toren die de wereld zelf maakt (bewijs)

    private static void naturalTower(DevScript t) {
        t.step(0, () -> {
            var mc = net.minecraft.client.Minecraft.getInstance();
            PromoStudio.size(1600, 900, 3);
            mc.options.renderDistance().set(16);
            mc.options.hideGui = true;
        });
        t.command(0, "time set 6000");
        findTower(t);
        t.onServer(0, player -> {
            if (towerBox == null) {
                return;
            }
            // De omvang van een structuur met "terrain_adaptation" is 12 blokken naar alle kanten opgerekt.
            int x0 = towerBox.minX() + 12, x1 = towerBox.maxX() - 12, z0 = towerBox.minZ() + 12, z1 = towerBox.maxZ() - 12;
            int foot = towerBox.minY() + 12, roof = towerBox.maxY() - 12;
            ServerLevel level = player.serverLevel();
            int cx = (x0 + x1) / 2, cz = (z0 + z1) / 2;
            StringBuilder around = new StringBuilder();
            for (int[] side : new int[][] {{x0 - 4, cz}, {x1 + 4, cz}, {cx, z0 - 4}, {cx, z1 + 4}}) {
                around.append(PromoLand.solid(level, side[0], side[1]) - 1).append(' ');
            }
            ImtTech.LOGGER.info("[promo] EIGEN TOREN van de wereld: voet y={}, dak y={}, grond ernaast y= {}(x {}..{}, z {}..{})",
                    foot, roof, around, x0, x1, z0, z1);
        });
        for (int angle = 45; angle < 360; angle += 90) {
            int look = angle;
            t.onServer(0, player -> {
                if (towerBox == null) {
                    return;
                }
                double cx = (towerBox.minX() + towerBox.maxX() + 1) / 2.0;
                double cz = (towerBox.minZ() + towerBox.maxZ() + 1) / 2.0;
                double rad = Math.toRadians(look);
                double x = cx - Math.sin(rad) * 85;
                double z = cz + Math.cos(rad) * 85;
                double y = Math.max(towerBox.maxY() + 25, 150);
                float yaw = (float) Math.toDegrees(Math.atan2(-(cx - x), cz - z));
                float pitch = (float) -Math.toDegrees(Math.atan2(80 - y, 85));
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                player.teleportTo(player.serverLevel(), x, y - 1.62, z, yaw, pitch);
            });
            PromoStudio.chunks(t, 20);
            t.shot(2, String.format(Locale.ROOT, "s3_natural_tower_%03d", angle));
        }
    }

    // ================================================================ De toren als blikvanger

    /** Zet de toren in de vallei en loopt eromheen. */
    static void ensureTower(DevScript t) {
        t.onServer(0, player -> {
            if (PromoLand.tower == null) {
                player.teleportTo(player.serverLevel(), -500, 140, 300, 90, 20);
            }
        });
        t.step(0, () -> net.minecraft.client.Minecraft.getInstance().options.renderDistance().set(16));
        PromoStudio.chunks(t, 40);
        t.onServer(0, player -> {
            if (PromoLand.tower == null) {
                PromoLand.placeTower(player.serverLevel(), -560, 256);
                PromoAction.clearViews(player.serverLevel());
            }
        });
        t.pause(100);
    }

    /** Camera ten opzichte van het midden van de toren (op de grond). */
    static void fromTower(DevScript t, int wait, double dx, double dy, double dz, double tx, double ty, double tz) {
        t.onServer(wait, player -> {
            BlockPos c = PromoLand.tower;
            if (c == null) {
                return;
            }
            double ex = c.getX() + dx, ey = c.getY() + dy, ez = c.getZ() + dz;
            double vx = c.getX() + tx - ex, vy = c.getY() + ty - ey, vz = c.getZ() + tz - ez;
            float yaw = (float) Math.toDegrees(Math.atan2(-vx, vz));
            float pitch = (float) -Math.toDegrees(Math.atan2(vy, Math.sqrt(vx * vx + vz * vz)));
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(player.serverLevel(), ex, ey - 1.62, ez, yaw, pitch);
        });
    }

    private static void hero(DevScript t) {
        t.command(0, "time set 12350");
        ensureTower(t);
        big(t, 9, 24, true);
        // {camera x, y, z, doel y, kijkhoek} ten opzichte van de toren; de camera staat in het oosten, de zon zakt in het
        // westen.
        double[][] views = {{100, 55, -70, 60, 62}, {60, 120, 90, 74, 64}};
        fromTower(t, 0, 100, 55, -70, 0, 60, 0);
        PromoStudio.chunks(t, 100);
        times(t, views, "dusk", 12350, 0.5);
        times(t, views, "blue", 12950, 0.6);
        times(t, views, "night", 18000, 1.0);
        gamma(t, 0.5);
    }

    private static void times(DevScript t, double[][] views, String name, int time, double light) {
        t.command(0, "time set " + time);
        gamma(t, light);
        for (int i = 0; i < views.length; i++) {
            double[] v = views[i];
            PromoStudio.fov(t, (int) v[4]);
            fromTower(t, 5, v[0], v[1], v[2], 0, v[3], 0);
            PromoStudio.chunks(t, 30);
            photo(t, 5, "hero_" + name + "_" + i);
        }
    }

    // ================================================================ Binnen: wapenkamer, laserhal, serverzaal, camerakamer

    /** De naam van de foto in het goede formaat: eerst zorgen dat het spel nog op 5K tekent. */
    static void photo(DevScript t, int wait, String name) {
        t.step(wait, () -> {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.getWindow().getWidth() != PromoStudio.WIDTH || mc.getWindow().getHeight() != PromoStudio.HEIGHT) {
                PromoStudio.size(PromoStudio.WIDTH, PromoStudio.HEIGHT, mc.options.guiScale().get());
            }
        });
        t.shot(6, name);
    }

    static void big(DevScript t, int guiScale, int renderDistance, boolean hideGui) {
        t.step(0, () -> {
            var mc = net.minecraft.client.Minecraft.getInstance();
            PromoStudio.size(PromoStudio.WIDTH, PromoStudio.HEIGHT, guiScale);
            mc.options.renderDistance().set(renderDistance);
            mc.options.hideGui = hideGui;
        });
    }

    static net.minecraft.world.phys.Vec3 at(BlockPos o, double dx, double dy, double dz) {
        return new net.minecraft.world.phys.Vec3(o.getX() + dx, o.getY() + dy, o.getZ() + dz);
    }

    /** Ga naar een zaal en wacht tot dat stuk wereld er is, bouw hem dan. */
    static void goBuild(DevScript t, BlockPos o, java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> build) {
        PromoStudio.cam(t, 0, at(o, 0.5, 3.0, -3.0), at(o, 0.5, 2.5, 8.0));
        t.pause(100);
        t.onServer(0, build);
        t.pause(20);
    }

    static void gamma(DevScript t, double value) {
        t.step(0, () -> net.minecraft.client.Minecraft.getInstance().options.gamma().set(value));
    }

    private static void indoor(DevScript t) {
        big(t, 9, 8, true);
        gamma(t, 1.0);
        t.command(0, "time set 18000");
        if (has("armory") || has("all")) {
            armory(t);
        }
        if (has("lasers") || has("all")) {
            lasers(t);
        }
        if (has("servers") || has("all")) {
            servers(t);
        }
        if (has("camwall") || has("all")) {
            cameraWall(t);
        }
        gamma(t, 0.5);
    }

    private static void armory(DevScript t) {
        BlockPos o = PromoSets.ARMORY;
        goBuild(t, o, player -> PromoSets.armory(player.serverLevel()));
        t.onServer(10, player -> {
            var level = player.serverLevel();
            var soldier = PromoSets.actor(level, "Mason", o.getX() - 1.4, o.getY() + 1, o.getZ() + 0.4, 202, 4);
            PromoSets.operator(soldier, com.senne.imttech.guns.FirearmItem.loaded(com.senne.imttech.guns.FirearmType.AK_47,
                    com.senne.imttech.guns.GunMaterial.STEEL), "SWAT", true);
        });
        PromoStudio.fov(t, 60);
        PromoStudio.cam(t, 10, at(o, 0.9, 2.7, -3.9), at(o, -0.4, 2.5, 4.0));
        PromoStudio.chunks(t, 20);
        photo(t, 5, "armory_a");
        PromoStudio.fov(t, 55);
        PromoStudio.cam(t, 5, at(o, 1.8, 2.3, -2.3), at(o, -1.7, 2.35, 2.2));
        photo(t, 20, "armory_b");
        PromoStudio.cam(t, 5, at(o, -3.4, 2.4, -1.4), at(o, -0.6, 2.4, 2.2));
        photo(t, 20, "armory_c");
        t.onServer(0, PromoSets::removeActors);
        PromoStudio.cam(t, 5, at(o, -1.6, 3.1, 0.6), at(o, 1.0, 3.0, 4.0));
        photo(t, 30, "armory_d");
    }

    private static void lasers(DevScript t) {
        BlockPos o = PromoSets.LASERS;
        goBuild(t, o, player -> PromoSets.laserHall(player.serverLevel(), player));
        t.pause(60);
        PromoStudio.fov(t, 75);
        PromoStudio.cam(t, 10, at(o, 4.5, 2.9, 1.0), at(o, 4.5, 2.3, 21.0));
        PromoStudio.chunks(t, 40);
        photo(t, 5, "lasers_a");
        PromoStudio.fov(t, 68);
        PromoStudio.cam(t, 5, at(o, 1.7, 1.7, 2.2), at(o, 5.6, 2.8, 16.0));
        photo(t, 30, "lasers_b");
        // Een inbreker die tussen de stralen door sluipt.
        t.onServer(0, player -> {
            var thief = PromoSets.actor(player.serverLevel(), "Noor", o.getX() + 4.2, o.getY() + 1, o.getZ() + 4.4, 4, 5);
            PromoSets.dress(thief, new ItemStack(com.senne.imttech.registry.ModItems.HACKING_LAPTOP.get()), ItemStack.EMPTY,
                    PromoSets.black(net.minecraft.world.item.Items.LEATHER_CHESTPLATE),
                    PromoSets.black(net.minecraft.world.item.Items.LEATHER_LEGGINGS),
                    PromoSets.black(net.minecraft.world.item.Items.LEATHER_BOOTS));
            thief.setShiftKeyDown(true);
            thief.setPose(net.minecraft.world.entity.Pose.CROUCHING);
        });
        PromoStudio.fov(t, 70);
        PromoStudio.cam(t, 20, at(o, 5.6, 3.0, 1.2), at(o, 3.8, 1.8, 14.0));
        photo(t, 30, "lasers_c");
        t.onServer(0, PromoSets::removeActors);
    }

    private static void servers(DevScript t) {
        BlockPos o = PromoSets.SERVERS;
        goBuild(t, o, player -> PromoSets.serverRoom(player.serverLevel(), player));
        t.pause(100);
        PromoStudio.fov(t, 72);
        PromoStudio.cam(t, 10, at(o, 5.5, 2.9, 0.2), at(o, 5.5, 2.3, 15.0));
        PromoStudio.chunks(t, 40);
        photo(t, 5, "servers_a");
        t.onServer(0, player -> {
            var tech = PromoSets.actor(player.serverLevel(), "Efe", o.getX() + 4.6, o.getY() + 1, o.getZ() + 5.3, -18, 6);
            PromoSets.operator(tech, ItemStack.EMPTY, "SECURITY", false);
            tech.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, DevWorld.ownGlasses(tech));
            PromoSets.resend(tech);
        });
        PromoStudio.cam(t, 20, at(o, 5.9, 2.6, 1.6), at(o, 4.8, 2.2, 14.0));
        photo(t, 30, "servers_b");
        t.onServer(0, PromoSets::removeActors);
        PromoStudio.fov(t, 62);
        PromoStudio.cam(t, 5, at(o, 6.8, 2.4, 3.6), at(o, 2.4, 2.4, 9.5));
        photo(t, 30, "servers_c");
    }

    private static final String VAULT_CODE = """
            # The lab: a card of the group lab opens the vault for 3 seconds
            def open_vault():
                accept()
                pulse("Vault door", 3)

            when keycard("Lab door"):
                if card.in_group("lab"):
                    open_vault()
                else:
                    deny()
                    alarm("Wrong card at the lab")

            when codepanel("Front door"):
                if code == "4321":
                    open_vault()
                    on("Lab lights")
                else:
                    deny()

            when every(60):
                if is_night and not is_on("Lab lights"):
                    on("Lab lights")
            """;

    private static void cameraWall(DevScript t) {
        BlockPos core = PromoSets.CAMWALL;
        BlockPos screen = core.offset(0, 1, -6);
        goBuild(t, core, PromoSets::cameraRoom);
        t.step(0, () -> com.senne.imttech.lan.LanGrid.overrideRequired(true));
        t.view(20, core.getX() + 0.5, core.getY() + 1.8 - 1.62, core.getZ() + 0.5, 180, 5);
        t.command(0, "gamemode creative @a");
        t.onServer(5, player -> VisualCheck.wakeCameraWall(player, core));
        t.onServer(25, player -> com.senne.imttech.security.wall.CameraWall.open(player, screen));
        t.step(20, () -> VisualCheck.dragCamera("Lobby", 0, 0, 1, 1));
        t.step(0, VisualCheck::dropCamera);
        t.step(8, () -> VisualCheck.dragCamera("Vault", 2, 0, 2, 0));
        t.step(0, VisualCheck::dropCamera);
        t.step(8, () -> VisualCheck.dragCamera("Guard 9", 2, 1, 2, 1));
        t.step(0, VisualCheck::dropCamera);
        t.close(30);
        t.onServer(5, player -> VisualCheck.wakeCameraWall(player, core));
        t.command(0, "gamemode spectator @a");
        t.onServer(5, player -> {
            var guard = PromoSets.actor(player.serverLevel(), "Kai", core.getX() - 0.75, core.getY(), core.getZ() - 3.4, 180, 8);
            PromoSets.operator(guard, com.senne.imttech.guns.FirearmItem.loaded(com.senne.imttech.guns.FirearmType.MP5,
                    com.senne.imttech.guns.GunMaterial.STEEL), "SECURITY", false);
        });
        PromoStudio.fov(t, 66);
        PromoStudio.cam(t, 10, at(core, 1.2, 2.15, -1.7), at(core, 0.2, 1.75, -6.0));
        PromoStudio.chunks(t, 80);
        photo(t, 20, "camwall_a");
        PromoStudio.cam(t, 5, at(core, 3.1, 2.5, -2.2), at(core, -0.4, 1.5, -5.8));
        photo(t, 40, "camwall_b");
        t.onServer(0, PromoSets::removeActors);
        PromoStudio.fov(t, 55);
        PromoStudio.cam(t, 5, at(core, 0.5, 1.9, -2.6), at(core, 0.5, 1.9, -6.0));
        photo(t, 40, "camwall_c");
        // De desktop van de kern: de app Logic met een programma.
        t.command(0, "gamemode creative @a");
        t.step(0, () -> {
            var mc = net.minecraft.client.Minecraft.getInstance();
            PromoStudio.size(PromoStudio.WIDTH, PromoStudio.HEIGHT, 10);
        });
        t.view(5, core.getX() + 0.5, core.getY(), core.getZ() + 2.0, 180, 20);
        t.onServer(5, player -> com.senne.imttech.security.os.SecurityOs.open(player, core));
        t.step(15, () -> {
            if (net.minecraft.client.Minecraft.getInstance().screen
                    instanceof com.senne.imttech.client.os.SecurityOsScreen os) {
                os.tourLogic("Lab", VAULT_CODE, false);
            }
        });
        t.waitUntil(40, HowToTour::caretHidden);
        photo(t, 0, "os_logic");
        t.close(5);
        t.step(0, () -> com.senne.imttech.lan.LanGrid.overrideRequired(false));
        t.command(0, "gamemode spectator @a");
    }

    // ================================================================ Verkennen, ronde 2

    /** Waar de toren staat die deze wereld zelf maakte (zie findTower). */
    static net.minecraft.world.level.levelgen.structure.BoundingBox towerBox;

    static net.minecraft.world.level.levelgen.structure.BoundingBox bunkerBox;

    static void findTower(DevScript t) {
        findStructure(t, "biebia_tower", new BlockPos(-864, 100, 448), box -> towerBox = box);
    }

    /** De dichtstbijzijnde structuur van de mod bij {@code near}; de omvang gaat naar {@code keep}. */
    static void findStructure(DevScript t, String name, BlockPos near,
                              java.util.function.Consumer<net.minecraft.world.level.levelgen.structure.BoundingBox> keep) {
        t.onServer(0, player -> {
            ServerLevel level = player.serverLevel();
            var registry = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
            var holder = registry.getHolderOrThrow(ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, name)));
            var found = level.getChunkSource().getGenerator().findNearestMapStructure(level,
                    net.minecraft.core.HolderSet.direct(holder), near, 100, false);
            if (found == null) {
                ImtTech.LOGGER.warn("[promo] geen {} gevonden", name);
                return;
            }
            var chunk = level.getChunk(found.getFirst().getX() >> 4, found.getFirst().getZ() >> 4);
            var start = chunk.getStartForStructure(holder.value());
            if (start != null) {
                keep.accept(start.getBoundingBox());
                ImtTech.LOGGER.info("[promo] {}: {}", name, start.getBoundingBox());
            }
        });
        t.pause(40);
    }

    /** Naar de toren: op hoek {@code angle} (0 = zuid, 90 = west), {@code radius} ver, ogen op {@code height} boven zijn voet. */
    static void towerCam(DevScript t, double angle, double radius, double height, double aim) {
        t.onServer(0, player -> {
            if (towerBox == null) {
                return;
            }
            double cx = (towerBox.minX() + towerBox.maxX() + 1) / 2.0;
            double cz = (towerBox.minZ() + towerBox.maxZ() + 1) / 2.0;
            double base = towerBox.minY();
            double rad = Math.toRadians(angle);
            double x = cx - Math.sin(rad) * radius;
            double z = cz + Math.cos(rad) * radius;
            double y = base + height;
            float yaw = (float) Math.toDegrees(Math.atan2(-(cx - x), cz - z));
            float pitch = (float) -Math.toDegrees(Math.atan2(base + aim - y, radius));
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(player.serverLevel(), x, y - 1.62, z, yaw, pitch);
        });
    }

    private static void scout2(DevScript t) {
        t.step(0, () -> PromoStudio.size(1600, 900, 3));
        t.step(0, () -> net.minecraft.client.Minecraft.getInstance().options.renderDistance().set(20));
        t.step(0, () -> net.minecraft.client.Minecraft.getInstance().options.hideGui = true);
        // De toren die de wereld zelf maakte, van acht kanten, bij zonsondergang en 's nachts.
        findTower(t);
        PromoStudio.fov(t, 65);
        t.command(0, "time set 12400");
        for (int angle = 0; angle < 360; angle += 45) {
            towerCam(t, angle, 120, 40, 55);
            PromoStudio.chunks(t, 10);
            t.shot(2, String.format(Locale.ROOT, "s2_tower_dusk_%03d", angle));
        }
        t.command(0, "time set 14000");
        for (int angle = 0; angle < 360; angle += 90) {
            towerCam(t, angle, 110, 30, 55);
            PromoStudio.chunks(t, 10);
            t.shot(2, String.format(Locale.ROOT, "s2_tower_night_%03d", angle));
        }
        // De dichtstbijzijnde Raven-bunker die de wereld zelf maakte: van vier kanten, vlak boven de grond.
        findStructure(t, "biebia_bunker", new BlockPos(-300, 80, 200), box -> bunkerBox = box);
        t.command(0, "time set 12300");
        for (int angle = 0; angle < 360; angle += 45) {
            int look = angle;
            t.onServer(0, player -> {
                if (bunkerBox == null) {
                    return;
                }
                double cx = (bunkerBox.minX() + bunkerBox.maxX() + 1) / 2.0;
                double cz = (bunkerBox.minZ() + bunkerBox.maxZ() + 1) / 2.0;
                double radius = Math.max(bunkerBox.getXSpan(), bunkerBox.getZSpan()) / 2.0 + 20;
                double rad = Math.toRadians(look);
                double x = cx - Math.sin(rad) * radius;
                double z = cz + Math.cos(rad) * radius;
                int ground = PromoStudio.ground(player.serverLevel(), (int) Math.floor(x), (int) Math.floor(z));
                double y = Math.max(ground + 6, bunkerBox.minY() + 8);
                float yaw = (float) Math.toDegrees(Math.atan2(-(cx - x), cz - z));
                float pitch = (float) -Math.toDegrees(Math.atan2(bunkerBox.minY() + 4 - y, radius));
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                player.teleportTo(player.serverLevel(), x, y - 1.62, z, yaw, pitch);
            });
            PromoStudio.chunks(t, 10);
            t.shot(2, String.format(Locale.ROOT, "s2_bunker_%03d", angle));
        }
        // De vallei en de kersenbloesem bij zonsondergang, laag bij de grond.
        t.command(0, "time set 12300");
        double[][] spots = {{-480, 256}, {-320, 384}};
        for (int s = 0; s < spots.length; s++) {
            double[] spot = spots[s];
            String name = s == 0 ? "valley" : "cherry";
            for (int yaw = 0; yaw < 360; yaw += 45) {
                int look = yaw;
                t.onServer(0, player -> {
                    ServerLevel level = player.serverLevel();
                    int y = PromoStudio.ground(level, (int) spot[0], (int) spot[1]);
                    player.getAbilities().flying = true;
                    player.onUpdateAbilities();
                    player.teleportTo(level, spot[0], y + 14, spot[1], look, 8);
                });
                PromoStudio.chunks(t, 5);
                t.shot(2, String.format(Locale.ROOT, "s2_%s_%03d", name, yaw));
            }
        }
    }

    // ================================================================ Verkennen

    private static void scout(DevScript t) {
        t.step(0, () -> PromoStudio.size(1280, 720, 3));
        t.step(0, () -> net.minecraft.client.Minecraft.getInstance().options.renderDistance().set(16));
        t.step(0, () -> net.minecraft.client.Minecraft.getInstance().options.hideGui = true);
        List<Pair<String, ResourceKey<Biome>>> wanted = List.of(
                Pair.of("cherry", Biomes.CHERRY_GROVE),
                Pair.of("peaks", Biomes.JAGGED_PEAKS),
                Pair.of("meadow", Biomes.MEADOW),
                Pair.of("grove", Biomes.GROVE),
                Pair.of("windswept", Biomes.WINDSWEPT_HILLS),
                Pair.of("flower", Biomes.FLOWER_FOREST),
                Pair.of("stony", Biomes.STONY_PEAKS),
                Pair.of("taiga", Biomes.OLD_GROWTH_PINE_TAIGA));
        for (Pair<String, ResourceKey<Biome>> entry : wanted) {
            String name = entry.getFirst();
            ResourceKey<Biome> key = entry.getSecond();
            final BlockPos[] at = {null};
            t.onServer(0, player -> {
                ServerLevel level = player.serverLevel();
                Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(biome -> biome.is(key),
                        new BlockPos(0, 100, 0), 6400, 32, 64);
                if (found == null) {
                    ImtTech.LOGGER.info("[promo] biome {} niet gevonden", name);
                    return;
                }
                BlockPos pos = found.getFirst();
                at[0] = PromoStudio.surface(level, pos.getX(), pos.getZ());
                ImtTech.LOGGER.info("[promo] biome {} op {}", name, at[0].toShortString());
                player.teleportTo(level, at[0].getX() + 0.5, at[0].getY() + 45, at[0].getZ() + 0.5, 0, 16);
            });
            t.pause(60);
            for (int yaw = 0; yaw < 360; yaw += 90) {
                int look = yaw;
                t.onServer(0, player -> {
                    if (at[0] != null) {
                        player.getAbilities().flying = true;
                        player.onUpdateAbilities();
                        player.teleportTo(player.serverLevel(), at[0].getX() + 0.5, at[0].getY() + 45, at[0].getZ() + 0.5, look, 16);
                    }
                });
                PromoStudio.chunks(t, 5);
                t.shot(2, String.format(Locale.ROOT, "scout%d_%s_%03d", seed() % 1000, name, yaw));
            }
        }
    }
}
