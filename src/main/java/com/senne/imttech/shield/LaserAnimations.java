package com.senne.imttech.shield;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;

/**
 * Het open- en dichtschuiven van een rayshield.
 *
 * Een rayshield klapt niet in één keer aan: het veld schuift uit de zender naar voren tot het
 * eind, en schuift bij het uitgaan weer terug de zender in. Dat geeft je net genoeg tijd om er
 * nog doorheen te duiken. (Vroeger groeide het van twee kanten naar het midden, maar zonder
 * tweede zender aan de overkant kwam er dan een wand uit het niets.)
 *
 * Per stap zetten we één blok neer (of halen we er één weg), om de paar ticks.
 *
 * Sinds hoofdstuk 34 schuift de laserbrug (zie LaserBridgeBlock) op dezelfde manier uit en in: dan zijn het
 * brugplaten in plaats van stukken laserwand.
 */
public final class LaserAnimations {
    private LaserAnimations() {}

    /** Hoeveel ticks tussen twee stappen. Lager = sneller dicht. */
    private static final int TICKS_PER_STEP = 1;

    /** Eén wand die op dit moment open- of dichtschuift. */
    private static final class Sliding {
        private final ResourceKey<Level> dimension;
        private final List<BlockPos> cells;
        private final BlockState wall;
        private final ShieldColor color;
        private final boolean closing;
        private int step;
        private int cooldown;

        private Sliding(ResourceKey<Level> dimension, List<BlockPos> cells, BlockState wall,
                        ShieldColor color, boolean closing) {
            this.dimension = dimension;
            this.cells = cells;
            this.wall = wall;
            this.color = color;
            this.closing = closing;
        }
    }

    private static final List<Sliding> RUNNING = new ArrayList<>();

    /**
     * Begin met dichtschuiven (of openschuiven) van deze wand.
     * Een wand die al bezig was op dezelfde plek, laten we los: de nieuwe opdracht wint.
     *
     * @param wall het blok van het veld. Bij dichtschuiven zetten we precies dit neer; bij openschuiven halen we
     *             alleen blokken van deze soort weg (een laserwand, of een brugplaat van een laserbrug).
     */
    public static void start(ServerLevel level, List<BlockPos> cells, BlockState wall, ShieldColor color, boolean closing) {
        if (cells.isEmpty()) {
            return;
        }
        RUNNING.removeIf(running -> running.dimension == level.dimension() && running.cells.equals(cells));
        RUNNING.add(new Sliding(level.dimension(), List.copyOf(cells), wall, color, closing));
    }

    /**
     * Een stuk van het veld dat weg is terwijl het veld aan staat, schuift er weer in (hoofdstuk 139, jouw wens: "als een
     * rayshield pane wordt gebroken, dan moet die geregenereerd worden in plaats van wachten op een nieuwe pulse").
     *
     * Een pane kan verdwijnen doordat iemand in creative hem breekt, of doordat het spel de plek leegmaakt (het
     * obsidiaan-platform in het End: telkens als iemand het End binnenkomt, maakt het spel dat platform opnieuw en haalt
     * het de blokken erboven weg). De zender zette zijn veld alleen neer op het moment dat hij aanging; daarna keek hij
     * er niet meer naar. Nu roept hij dit elke seconde dat hij aan staat (zie LaserEmitterBlock.tick en
     * LaserBridgeBlock.tick): elke lege plek in zijn veld krijgt weer een pane, één per tick en met een vonkje, zoals bij
     * het uitschuiven.
     *
     * @param cells de plekken van het veld (lucht of veld), op volgorde vanaf de zender
     * @param wall  wat we neerzetten als er geen enkel stuk veld meer staat om na te doen
     * @return true als er iets te herstellen was
     */
    public static boolean repair(ServerLevel level, List<BlockPos> cells, BlockState wall, ShieldColor color) {
        // Schuift dit veld nog uit of in? Dan zijn de lege plekken de bedoeling.
        if (cells.isEmpty() || sliding(level, cells)) {
            return false;
        }
        List<BlockPos> missing = new ArrayList<>();
        BlockState same = null;
        for (BlockPos cell : cells) {
            BlockState there = level.getBlockState(cell);
            if (there.isAir()) {
                missing.add(cell);
            } else if (same == null && there.is(wall.getBlock())) {
                // Een stuk dat er nog staat: precies zo zetten we de rest terug (de zender aan de overkant kan het veld
                // gemaakt hebben, en dan wijst het de andere kant op).
                same = there;
            }
        }
        if (missing.isEmpty()) {
            return false;
        }
        start(level, missing, same != null ? same : wall, color, true);
        return true;
    }

    /** Schuift er nu een veld uit of in op een van deze plekken? */
    public static boolean sliding(ServerLevel level, List<BlockPos> cells) {
        for (Sliding running : RUNNING) {
            if (running.dimension == level.dimension() && running.step < running.cells.size()
                    && !java.util.Collections.disjoint(running.cells, cells)) {
                return true;
            }
        }
        return false;
    }

    /** Stopt de animatie voor deze plekken (bv. als de zender gesloopt wordt). */
    public static void forget(ServerLevel level, List<BlockPos> cells) {
        RUNNING.removeIf(running -> running.dimension == level.dimension() && running.cells.equals(cells));
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (RUNNING.isEmpty()) {
            return;
        }
        // We lopen door een kopie van de lijst: een blok neerzetten laat de buren reageren, en een
        // zender ernaast kan dan zelf een wand starten of stoppen (en dus RUNNING veranderen).
        // Door de echte lijst lopen terwijl die verandert, liet de server crashen.
        for (Sliding sliding : List.copyOf(RUNNING)) {
            if (!RUNNING.contains(sliding)) {
                continue; // intussen vervangen of gestopt
            }
            if (--sliding.cooldown > 0) {
                continue;
            }
            sliding.cooldown = TICKS_PER_STEP;
            ServerLevel level = event.getServer().getLevel(sliding.dimension);
            if (level == null || sliding.step >= sliding.cells.size()) {
                RUNNING.remove(sliding);
                continue;
            }
            BlockPos target = nextCell(sliding);
            sliding.step++;
            if (!level.hasChunkAt(target)) {
                continue;
            }
            if (sliding.closing) {
                if (level.getBlockState(target).isAir()) {
                    level.setBlock(target, sliding.wall, Block.UPDATE_ALL);
                    spark(level, target, sliding.color);
                }
            } else if (level.getBlockState(target).is(sliding.wall.getBlock())) {
                level.setBlock(target, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                spark(level, target, sliding.color);
            }
        }
    }

    /**
     * Welke plek is nu aan de beurt? De plekken staan op volgorde vanaf de zender. Dichtschuiven
     * gaat van de zender naar het eind, openschuiven van het eind terug naar de zender.
     */
    private static BlockPos nextCell(Sliding sliding) {
        int size = sliding.cells.size();
        return sliding.closing ? sliding.cells.get(sliding.step) : sliding.cells.get(size - 1 - sliding.step);
    }

    /** Een vonkje in de kleur van het veld, op de plek die net veranderde. */
    private static void spark(ServerLevel level, BlockPos pos, ShieldColor color) {
        float r = ((color.rgb() >> 16) & 0xFF) / 255.0f;
        float g = ((color.rgb() >> 8) & 0xFF) / 255.0f;
        float b = (color.rgb() & 0xFF) / 255.0f;
        level.sendParticles(new DustParticleOptions(new Vector3f(r, g, b), 1.0f),
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.25, 0.25, 0.25, 0.0);
    }

    /** Wereld gesloten: niets meer te schuiven. */
    public static void clear() {
        RUNNING.clear();
    }
}
