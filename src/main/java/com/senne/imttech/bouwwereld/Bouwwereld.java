package com.senne.imttech.bouwwereld;

import com.senne.imttech.ImtTech;
import java.nio.file.Path;
import java.nio.file.Paths;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * De bouwwereld (hoofdstuk 165a, 3 december): een wereld met elke kamer van elk gebouw van de mod op een eigen kavel,
 * om te bewerken en terug op te slaan in de bestanden van de mod.
 *
 * <p>Jouw wens: "Ik wil dat in deze wereld elke building die in de mod gemaakt zijn staan, de buildings worden gemaakt
 * van verschillende kamers. Daarom moet elke kamer er apart staan. Ik wil dat ik de buildings kan bewerken."
 *
 * <p>Start met {@code python tools/bouwwereld.py} (dat draait {@code gradlew runBouwwereld}). Alleen dan staat de
 * system property {@code imttech.bouwwereld} aan; in een gewoon spel of op een server doet niets hiervan iets.
 *
 * <p>De waarheid zijn de bestanden in {@code src/main/resources/data/imttech/structure/}: de bouwwereld leest ze daar
 * (niet uit de jar) en schrijft ze daar terug. Zo zit wat je opslaat in de volgende build. Het pad komt uit de system
 * property {@code imttech.bouwwereld.bron} (zie build.gradle, de run "bouwwereld").
 */
public final class Bouwwereld {
    private Bouwwereld() {}

    /** Staat de bouwwereld aan? Alleen met {@code gradlew runBouwwereld}. */
    public static final boolean ENABLED = Boolean.getBoolean("imttech.bouwwereld");

    /**
     * Jouw wens (5 december): "een ander dev tool waarmee ik al de kabels, signal, power door muren kan zien". In de
     * bouwwereld zie je ALLE kabels door muren heen, zonder bril en ver weg; een kabel die in de lucht hangt (niet in een
     * muur, vloer of plafond) is rood. {@code /bw xray} zet het aan of uit. De bouwwereld is één spel op één computer: de
     * server zet dit, je eigen spel (CableRenderer) leest het.
     */
    public static volatile boolean cableXray = true;

    /** {@code /bw outline}: de omtrek van elke kamer (zie client/dev/PlotOutlines). */
    public static volatile boolean outlines = true;
    /** {@code /bw zone}: de zones van alle kernen tekenen (oranje kubussen). */
    public static volatile boolean showZones = false;
    /** {@code /bw gui}: opent het venster; de kant van het scherm zet dit (zie client/dev/BouwwereldClient), anders null. */
    public static volatile Runnable openGui;
    /** De kubussen van die zones (elke 10 ticks ververst, voor de tekenaar: dit is één proces). */
    public static volatile java.util.List<com.senne.imttech.security.zone.ZoneBox> zoneBoxes = java.util.List.of();

    /** Een kopie van de kavels voor je eigen spel (de server ververst hem, zie onTick). */
    public static volatile java.util.List<Kavels.Kavel> plots = java.util.List.of();

    /**
     * Hangt deze kabel in de lucht? Een kabel hoort in een muur, vloer of plafond (een vol blok), of in het apparaat waar hij
     * op uitkomt (een lezer, een rack, een generator...). Al het andere (lucht, tralies, een trede) is "los": rood in de
     * xray, en {@code /bw cables} noemt hem. De test van de kamerbestanden gebruikt dezelfde regel.
     */
    public static boolean looseCable(net.minecraft.world.level.BlockGetter level, BlockPos cell) {
        net.minecraft.world.level.block.state.BlockState state = level.getBlockState(cell);
        if (state.isCollisionShapeFullBlock(level, cell)) {
            return false;
        }
        net.minecraft.world.level.block.Block block = state.getBlock();
        return !(block instanceof com.senne.imttech.lan.NetworkConnectable || block instanceof com.senne.imttech.energy.PowerConnectable
                || state.hasBlockEntity());
    }

    /** De map met de structuurbestanden van de mod (in de broncode, niet in de build). */
    public static Path source() {
        String path = System.getProperty("imttech.bouwwereld.bron", "");
        return Paths.get(path.isEmpty() ? "src/main/resources/data/imttech/structure" : path);
    }

    /** Waar een reservekopie komt van elk bestand dat we overschrijven (in run-bouwwereld/). */
    public static Path backups() {
        return Paths.get("bouwwereld-backups");
    }

    public static void registerIfEnabled() {
        if (!ENABLED) {
            return;
        }
        ImtTech.LOGGER.info("[bouwwereld] aan; bestanden in {}", source().toAbsolutePath());
        NeoForge.EVENT_BUS.addListener(Bouwwereld::onCommands);
        NeoForge.EVENT_BUS.addListener(Bouwwereld::onLogin);
        NeoForge.EVENT_BUS.addListener(Bouwwereld::onTick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) -> plots = java.util.List.of());
    }

    private static void onTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 10 == 0) {
            ServerLevel level = event.getServer().overworld();
            plots = isBuildWorld(level) ? java.util.List.copyOf(Kavels.get(level).all()) : java.util.List.of();
            if (showZones && isBuildWorld(level)) {
                java.util.List<com.senne.imttech.security.zone.ZoneBox> all = new java.util.ArrayList<>();
                for (com.senne.imttech.security.zone.ZoneData.Zone zone : com.senne.imttech.security.zone.ZoneData.get(level)
                        .in(net.minecraft.world.level.Level.OVERWORLD)) {
                    all.addAll(zone.boxes());
                }
                zoneBoxes = java.util.List.copyOf(all);
            } else if (!zoneBoxes.isEmpty()) {
                zoneBoxes = java.util.List.of();
            }
        }
    }

    private static void onCommands(RegisterCommandsEvent event) {
        BouwCommands.register(event.getDispatcher());
    }

    /** De eerste keer dat je de wereld in komt: alle kavels neerzetten. Daarna alleen nog de nieuwe kamers. */
    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel level = player.server.overworld();
        if (!isBuildWorld(level)) {
            return; // een gewone proefwereld (-Pproef): daar komen geen kavels
        }
        Kavels kavels = Kavels.get(level);
        boolean first = kavels.all().isEmpty();
        Kavels.retire(level);
        int added = Kavels.layOut(level);
        if (first) {
            BouwCommands.runQuiet(level, "time set noon");
            BouwCommands.runQuiet(level, "weather clear");
            BouwCommands.runQuiet(level, "gamerule doDaylightCycle false");
            BouwCommands.runQuiet(level, "gamerule doWeatherCycle false");
            BouwCommands.runQuiet(level, "gamerule doMobSpawning false");
            BouwCommands.runQuiet(level, "gamerule doPatrolSpawning false");
            BouwCommands.runQuiet(level, "gamerule doTraderSpawning false");
            BouwCommands.runQuiet(level, "gamerule doInsomnia false");
            BouwCommands.runQuiet(level, "gamerule keepInventory true");
            BlockPos start = kavels.start();
            player.teleportTo(level, start.getX() + 0.5, start.getY(), start.getZ() + 0.5, -45, 10);
        }
        if (added > 0) {
            player.sendSystemMessage(Component.literal("Build world: " + added + " room(s) placed. Type /bw for help."));
        } else {
            player.sendSystemMessage(Component.literal("Build world. Type /bw for help."));
        }
    }

    /** {@code /bw core}: de volgende desktop die opengaat, begint in de app Logic (de bouwwereld is één proces). */
    public static volatile boolean openLogic;

    /** Is dit de bouwwereld zelf (en niet een gewone proefwereld van {@code -Pproef})? */
    public static boolean isBuildWorld(ServerLevel level) {
        return "Bouwwereld".equals(level.getServer().getWorldData().getLevelName());
    }

    /**
     * Staat dit blok op een kavel van de bouwwereld? Daar zet een kern van DLA geen robots of drones neer (je wil de
     * kamer bewerken, niet bevochten worden); op de testplek ({@code /bw test}) wel.
     */
    public static boolean isRoomPlot(Level level, BlockPos pos) {
        if (!ENABLED || !(level instanceof ServerLevel server) || level.dimension() != Level.OVERWORLD) {
            return false;
        }
        return Kavels.get(server).at(pos) != null;
    }

    /** Mag deze speler een apparaat op een kavel een naam geven, ook zonder kern? Alleen in de bouwwereld, met cheats, in creative. */
    public static boolean mayNameDevices(net.minecraft.server.level.ServerPlayer player, BlockPos pos) {
        return ENABLED && player.hasPermissions(2) && player.isCreative() && isRoomPlot(player.serverLevel(), pos);
    }

    /**
     * Hoofdstuk 165a stap 3: mag deze speler de desktop van deze kern openen en hem programmeren alsof hij de eigenaar is? Alleen
     * in de bouwwereld, alleen voor een kern van niemand (DLA's systeem) op een kavel, en alleen met cheats (zoals /bw).
     * Buiten de bouwwereld is dit altijd false.
     */
    public static boolean mayEditCore(net.minecraft.server.level.ServerPlayer player,
                                      com.senne.imttech.security.SecurityCoreBlockEntity core) {
        return ENABLED && core.ownerId() == null && player.hasPermissions(2)
                && isRoomPlot(player.serverLevel(), core.getBlockPos());
    }
}
