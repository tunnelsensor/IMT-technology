package com.senne.imttech.client.dev;

import com.senne.imttech.ImtTech;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;

/**
 * Gereedschap voor de promofoto's (alleen in de fotokopie van het project): een gewone wereld in plaats van een platte,
 * een vrije camera, foto's in 5K (die we daarna verkleinen: dat haalt de kartels weg) en de HUD uit zonder je hand te
 * verbergen.
 */
final class PromoStudio {
    private PromoStudio() {}

    static final int WIDTH = 5120;
    static final int HEIGHT = 2880;

    /** Geen HUD en geen vizierkruisje, maar je hand (met een wapen) blijft wel zichtbaar. */
    static boolean noHud;
    /** Hoe ver de camera achter (of voor) je staat in derde persoon; -1 = gewoon. */
    static float cameraDistance = -1;
    /** Geen naamplaatjes boven spelers. */
    static boolean noNames = true;

    static void hooks() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (RenderGuiEvent.Pre event) -> {
            if (noHud) {
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener((RenderNameTagEvent event) -> {
            if (noNames) {
                event.setCanRender(TriState.FALSE);
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent event) -> {
            if (cameraDistance > 0) {
                event.setDistance(cameraDistance);
            }
        });
        // Geen meldingen in de hoek ("New Recipes Unlocked!", "Advancement Made!").
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ToastAddEvent event) -> event.setCanceled(true));
    }

    /** Een gewone wereld met dit zaadje (de vorige keer gooien we weg, dan is elke ronde hetzelfde). */
    static void createWorld(Minecraft mc, String name, long seed) {
        Path folder = mc.gameDirectory.toPath().resolve("saves").resolve(name);
        if (Files.exists(folder)) {
            try (Stream<Path> files = Files.walk(folder)) {
                files.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
            } catch (IOException e) {
                ImtTech.LOGGER.warn("[promo] oude wereld niet weg te krijgen", e);
            }
        }
        LevelSettings settings = new LevelSettings(name, GameType.CREATIVE, false, Difficulty.EASY, true,
                new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(seed, true, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
                        .getHolderOrThrow(WorldPresets.NORMAL).value().createWorldDimensions(),
                new TitleScreen());
    }

    /** De mooiste instellingen. */
    static void prettyOptions(Minecraft mc, int renderDistance) {
        mc.options.graphicsMode().set(GraphicsStatus.FANCY);
        mc.options.cloudStatus().set(CloudStatus.FANCY);
        mc.options.particles().set(ParticleStatus.ALL);
        mc.options.renderDistance().set(renderDistance);
        mc.options.simulationDistance().set(10);
        mc.options.entityDistanceScaling().set(3.0);
        mc.options.entityShadows().set(true);
        mc.options.ambientOcclusion().set(true);
        mc.options.biomeBlendRadius().set(5);
        mc.options.mipmapLevels().set(4);
        mc.options.enableVsync().set(false);
        mc.options.framerateLimit().set(60);
        mc.options.bobView().set(false);
        mc.options.gamma().set(0.5);
        mc.options.fov().set(70);
        mc.options.fovEffectScale().set(0.0);
        mc.options.screenEffectScale().set(0.0);
        mc.options.showSubtitles().set(false);
        mc.options.save();
    }

    /** Teken het spel op dit formaat (los van hoe groot het venster is). */
    static void size(int width, int height, int guiScale) {
        Minecraft mc = Minecraft.getInstance();
        mc.getWindow().setWidth(width);
        mc.getWindow().setHeight(height);
        // Pas na het nieuwe formaat: Minecraft knipt de GUI-schaal af op wat nu past.
        mc.options.guiScale().set(guiScale);
        mc.resizeDisplay();
    }

    /** Zet de vrije camera: je ogen op {@code eye}, kijkend naar {@code target} (de speler moet vliegen of toeschouwer zijn). */
    static void cam(DevScript t, int wait, Vec3 eye, Vec3 target) {
        Vec3 d = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        t.view(wait, eye.x, eye.y - 1.62, eye.z, yaw, pitch);
    }

    static void fov(DevScript t, int fov) {
        t.step(0, () -> Minecraft.getInstance().options.fov().set(fov));
    }

    /** Wachten tot de wereld om je heen helemaal getekend is. */
    static void chunks(DevScript t, int settle) {
        final int[] calm = {0};
        t.pause(20);
        t.waitUntil(1800, () -> {
            if (Minecraft.getInstance().levelRenderer.hasRenderedAllSections()) {
                return ++calm[0] >= 40;
            }
            calm[0] = 0;
            return false;
        });
        t.step(0, () -> calm[0] = 0);
        t.pause(settle);
    }

    /** De hoogte van de grond (het eerste lege blok erboven); maakt het stuk wereld eerst aan. */
    static int ground(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    static BlockPos surface(ServerLevel level, int x, int z) {
        return new BlockPos(x, ground(level, x, z), z);
    }
}
