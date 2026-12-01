package com.senne.imttech.client.dev;

import com.senne.imttech.ImtTech;
import com.senne.imttech.structures.TowerLayout;
import com.senne.imttech.structures.TowerPiece;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Landschap voor de promofoto's: een vlakke plek zoeken, een plein maken en de toren erop zetten. */
final class PromoLand {
    private PromoLand() {}

    /** De hoogte van de vaste grond (zonder bomen en bladeren): het eerste lege blok erboven. */
    static int solid(ServerLevel level, int x, int z) {
        int y = PromoStudio.ground(level, x, z);
        while (y > level.getMinBuildHeight() + 1) {
            BlockState below = level.getBlockState(new BlockPos(x, y - 1, z));
            if (below.isAir() || below.is(BlockTags.LOGS) || below.is(BlockTags.LEAVES) || below.canBeReplaced()
                    && below.getFluidState().isEmpty()) {
                y--;
            } else {
                break;
            }
        }
        return y;
    }

    static boolean water(ServerLevel level, int x, int z) {
        int y = solid(level, x, z);
        return !level.getBlockState(new BlockPos(x, y - 1, z)).getFluidState().isEmpty();
    }

    /**
     * Zoekt rond ({@code cx}, {@code cz}) een zo vlak en droog mogelijk stuk van {@code half} blokken naar elke kant.
     * Geeft het midden terug, op de hoogte van de middelste grond.
     */
    static BlockPos findFlat(ServerLevel level, int cx, int cz, int range, int half) {
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (int x = cx - range; x <= cx + range; x += 8) {
            for (int z = cz - range; z <= cz + range; z += 8) {
                List<Integer> heights = new ArrayList<>();
                int wet = 0;
                for (int dx = -half; dx <= half; dx += 6) {
                    for (int dz = -half; dz <= half; dz += 6) {
                        heights.add(solid(level, x + dx, z + dz));
                        if (water(level, x + dx, z + dz)) {
                            wet++;
                        }
                    }
                }
                heights.sort(null);
                int median = heights.get(heights.size() / 2);
                double spread = 0;
                for (int h : heights) {
                    spread += Math.abs(h - median);
                }
                double score = spread / heights.size() + wet * 60.0 / heights.size();
                if (median < 63) {
                    score += 5;
                }
                if (score < bestScore) {
                    bestScore = score;
                    best = new BlockPos(x, median, z);
                }
            }
        }
        ImtTech.LOGGER.info("[promo] vlakke plek bij {},{}: {} (score {})", cx, cz, best, String.format("%.2f", bestScore));
        return best;
    }

    /**
     * Maakt van x0..x1, z0..z1 een vlak veld met de bovenste grond op {@code top}, met een rand van {@code blend}
     * blokken die vloeiend in het landschap overloopt. Bomen erboven gaan weg.
     */
    static void flatten(ServerLevel level, int x0, int z0, int x1, int z1, int top, int blend) {
        for (int x = x0 - blend; x <= x1 + blend; x++) {
            for (int z = z0 - blend; z <= z1 + blend; z++) {
                double dx = Math.max(Math.max(x0 - x, 0), x - x1);
                double dz = Math.max(Math.max(z0 - z, 0), z - z1);
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > blend || onTower(x, z)) {
                    continue;
                }
                int natural = solid(level, x, z) - 1;
                double mix = distance / blend;
                mix = mix * mix * (3 - 2 * mix);
                int target = (int) Math.round(top + (natural - top) * mix);
                int canopy = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                for (int y = target + 1; y <= Math.max(canopy, natural) + 2; y++) {
                    level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 2 | 16);
                }
                if (target != natural || distance == 0) {
                    boolean wetEdge = target < 62 && distance > 0;
                    for (int y = Math.min(natural, target) - 2; y < target; y++) {
                        level.setBlock(new BlockPos(x, y, z), Blocks.DIRT.defaultBlockState(), 2 | 16);
                    }
                    level.setBlock(new BlockPos(x, target, z),
                            (wetEdge ? Blocks.SAND : Blocks.GRASS_BLOCK).defaultBlockState(), 2 | 16);
                }
            }
        }
    }

    // ================================================================ De toren

    /** Staat de toren er, dan blijft alles op zijn voetafdruk (met het plein ervoor) zoals het is. */
    static boolean onTower(int x, int z) {
        return tower != null && x >= tower.getX() - 24 && x <= tower.getX() + 36 && Math.abs(z - tower.getZ()) <= 22;
    }

    /** Het midden van de toren (op de grond); null tot hij er staat. */
    static BlockPos tower;

    private static final List<String> LAYOUT = List.of(TowerLayout.LOBBY, "lab", "hangar", TowerLayout.POWER,
            "server_farm", TowerLayout.SECURITY, "museum", TowerLayout.TOP);

    /**
     * Zet de toren neer op een vlakke plek bij ({@code cx}, {@code cz}), met de ingang naar het oosten. Dezelfde
     * stukken als het spel gebruikt, alleen staat de voet nu op de grond.
     */
    static void placeTower(ServerLevel level, int cx, int cz) {
        BlockPos spot = findFlat(level, cx, cz, 72, 30);
        int top = spot.getY() - 1;
        BlockPos foot = new BlockPos(spot.getX() - 20, top, spot.getZ() + 20);
        flatten(level, foot.getX() - 4, foot.getZ() - 44, foot.getX() + 58, foot.getZ() + 4, top, 18);
        for (int i = 0; i < LAYOUT.size(); i++) {
            TowerPiece piece = new TowerPiece(level.getStructureManager(), LAYOUT.get(i), foot.above(TowerLayout.baseOf(i)),
                    Rotation.COUNTERCLOCKWISE_90);
            piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.random,
                    piece.getBoundingBox(), new ChunkPos(foot), foot);
        }
        tower = new BlockPos(spot.getX(), top + 1, spot.getZ());
        ImtTech.LOGGER.info("[promo] toren neergezet: midden {}, hoogte {}", tower, TowerLayout.height(LAYOUT));
    }
}
