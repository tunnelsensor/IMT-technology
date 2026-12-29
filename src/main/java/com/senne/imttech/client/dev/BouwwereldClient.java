package com.senne.imttech.client.dev;

import com.senne.imttech.ImtTech;
import com.senne.imttech.bouwwereld.Bouwwereld;
import java.nio.file.Files;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * De kant van het spel voor de bouwwereld (hoofdstuk 165a): bij het titelscherm meteen de wereld "Bouwwereld" openen,
 * of hem de eerste keer maken (plat, creative, vrede, met cheats). Anders dan de showcase gooit dit de wereld nooit weg:
 * wat je bouwt, blijft. Een nieuwe beginnen: {@code python tools/bouwwereld.py --nieuw}.
 *
 * <p>De kavels zelf zet de server neer (zie bouwwereld/Bouwwereld.onLogin).
 */
public final class BouwwereldClient {
    private BouwwereldClient() {}

    private static final String WORLD = "Bouwwereld";
    private static boolean opened;

    public static void registerIfEnabled() {
        if (!Bouwwereld.ENABLED) {
            return;
        }
        NeoForge.EVENT_BUS.addListener(BouwwereldClient::onClientTick);
        // Het venster van /bw gui, en het antwoord van het spel onderaan dat venster.
        Bouwwereld.openGui = BouwScreen::open;
        NeoForge.EVENT_BUS.addListener(BouwScreen::onChat);
    }

    /**
     * Voor het nakijken zonder handen (gradlew runBouwwereld -Pauto="..."): stappen gescheiden door ";", zoals
     * "wait 100;cmd bw save all;tp 0 -60 -10 0 20;shot bw01;quit". Leeg = niets (jij speelt zelf).
     */
    private static final java.util.ArrayDeque<String> AUTO = new java.util.ArrayDeque<>(java.util.stream.Stream.concat(
            java.util.Arrays.stream(autoSteps(System.getProperty("imttech.bouwwereld.auto", ""))), autoFile().stream())
            .map(String::trim).filter(s -> !s.isEmpty()).toList());
    /** De stappen: gescheiden door ";", of door "|" als die erin staat (dan mag een stap zelf een ";" bevatten, zoals SNBT). */
    private static String[] autoSteps(String text) {
        return text.contains("|") ? text.split("[|]") : text.split(";");
    }

    /**
     * Lange lijsten (-Pautofile=stappen.txt): één stap per regel, zodat een stap alles mag bevatten (ook ";" en "|").
     * Een regel die met # begint is commentaar.
     */
    private static java.util.List<String> autoFile() {
        String path = System.getProperty("imttech.bouwwereld.autofile", "");
        if (path.isBlank()) {
            return java.util.List.of();
        }
        try {
            return Files.readAllLines(java.nio.file.Path.of(path.strip())).stream().filter(line -> !line.strip().startsWith("#"))
                    .toList();
        } catch (java.io.IOException e) {
            ImtTech.LOGGER.warn("[bouwwereld] auto: kan {} niet lezen", path, e);
            return java.util.List.of();
        }
    }

    private static int inWorld;
    private static int waitUntil;

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (opened && mc.player != null && mc.getSingleplayerServer() != null && !AUTO.isEmpty()
                && (mc.screen == null || mc.screen instanceof com.senne.imttech.client.os.SpawnBlockScreen
                        || mc.screen instanceof com.senne.imttech.client.os.SecurityOsScreen
                        || mc.screen instanceof BouwScreen)) {
            autoTick(mc);
        }
        if (opened || !(mc.screen instanceof TitleScreen || mc.screen instanceof AccessibilityOnboardingScreen)) {
            return;
        }
        opened = true;
        mc.options.onboardAccessibility = false;
        mc.options.tutorialStep = TutorialSteps.NONE;
        mc.getTutorial().setStep(TutorialSteps.NONE);
        mc.options.save();
        String proef = System.getProperty("imttech.bouwwereld.proef", "");
        if (!proef.isBlank()) {
            // Hoofdstuk 165b: een gewone wereld met dit zaadje (elke keer nieuw), om een gebouw te zien zoals het spel het neerzet.
            long seed = Long.parseLong(proef.strip());
            String name = "Proef-" + seed;
            ImtTech.LOGGER.info("[bouwwereld] gewone proefwereld {} maken", name);
            java.nio.file.Path folder = mc.gameDirectory.toPath().resolve("saves").resolve(name);
            if (Files.isDirectory(folder)) {
                try (java.util.stream.Stream<java.nio.file.Path> files = Files.walk(folder)) {
                    files.sorted(java.util.Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
                } catch (java.io.IOException e) {
                    ImtTech.LOGGER.warn("[bouwwereld] oude proefwereld niet weg", e);
                }
            }
            GameRules rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            LevelSettings settings = new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules,
                    WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(seed, true, false),
                    registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
                            .getHolderOrThrow(WorldPresets.NORMAL).value().createWorldDimensions(),
                    new TitleScreen());
            return;
        }
        if (Files.isDirectory(mc.gameDirectory.toPath().resolve("saves").resolve(WORLD))) {
            ImtTech.LOGGER.info("[bouwwereld] wereld openen");
            mc.createWorldOpenFlows().openWorld(WORLD, () -> mc.setScreen(new TitleScreen()));
            return;
        }
        ImtTech.LOGGER.info("[bouwwereld] nieuwe wereld maken");
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules,
                WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(165L, false, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
                        .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                new TitleScreen());
    }

    private static void autoTick(Minecraft mc) {
        if (++inWorld < waitUntil || inWorld < 60) {
            return;
        }
        String step = AUTO.poll();
        ImtTech.LOGGER.info("[bouwwereld] auto: {}", step);
        String rest = step.contains(" ") ? step.substring(step.indexOf(' ') + 1) : "";
        switch (step.split(" ")[0]) {
            case "wait" -> waitUntil = inWorld + Integer.parseInt(rest);
            case "cmd" -> DevWorld.command(rest);
            // Als de speler zelf (dan werkt alles wat de speler verplaatst, zoals /bw test en /bw goto).
            case "pcmd" -> DevWorld.onServer(player -> player.server.getCommands().performPrefixedCommand(
                    player.createCommandSourceStack(), rest));
            case "tp" -> DevWorld.command("tp @p " + rest);
            case "shot" -> {
                net.minecraft.client.Screenshot.grab(mc.gameDirectory, rest + ".png", mc.getMainRenderTarget(), m -> {});
                waitUntil = inWorld + 5;
            }
            case "screen" -> { // het scherm van het spawnblok op x y z (hoofdstuk 165a stap 5)
                String[] xyz = rest.split(" ");
                net.minecraft.core.BlockPos at = new net.minecraft.core.BlockPos(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]),
                        Integer.parseInt(xyz[2]));
                DevWorld.onServer(player -> com.senne.imttech.bouwwereld.SpawnBlocks.open(player, at));
                waitUntil = inWorld + 10;
            }
            case "esc" -> mc.setScreen(null);
            case "quit" -> mc.stop();
            default -> ImtTech.LOGGER.warn("[bouwwereld] auto: onbekende stap {}", step);
        }
    }
}
