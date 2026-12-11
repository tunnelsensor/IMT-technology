package com.senne.imttech.structures;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.senne.imttech.config.ImtConfig;
import java.util.Optional;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/**
 * Een gewone "random_spread"-plaatsing, maar hoe ver de gebouwen uit elkaar staan komt uit de config (ImtConfig.Worldgen):
 * "zoveel per 5000 x 5000 blokken". De plaatsing leest het getal bij elke vraag, dus je past het toml-bestand aan en
 * chunks die nog niet bestaan volgen. Met {@code /locate structure} werkt hij gewoon, want hij is een
 * RandomSpreadStructurePlacement.
 */
public class ConfigSpreadPlacement extends RandomSpreadStructurePlacement {
    public static final MapCodec<ConfigSpreadPlacement> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            com.mojang.serialization.Codec.STRING.fieldOf("kind").forGetter(placement -> placement.kind),
            com.mojang.serialization.Codec.INT.fieldOf("salt").forGetter(placement -> placement.salt()))
            .apply(instance, ConfigSpreadPlacement::new));

    private static final double AREA = 5000.0 * 5000.0;

    private final String kind;

    public ConfigSpreadPlacement(String kind, int salt) {
        super(Vec3i.ZERO, FrequencyReductionMethod.DEFAULT, 1.0f, salt, Optional.empty(), 32, 8, RandomSpreadType.LINEAR);
        this.kind = kind;
    }

    /** Hoeveel er per 5000 x 5000 blokken moeten komen. */
    private float perArea() {
        return switch (kind) {
            case "tower" -> ImtConfig.Worldgen.TOWERS_PER_5000;
            case "bunker" -> ImtConfig.Worldgen.BUNKERS_PER_5000;
            case "satellite" -> ImtConfig.Worldgen.SATELLITES_PER_5000;
            default -> ImtConfig.Worldgen.END_LABS_PER_5000;
        };
    }

    /** De zijde van een vak in chunks: in elk vak van spacing x spacing chunks staat er één. */
    @Override
    public int spacing() {
        double blocks = Math.sqrt(AREA / Math.max(0.1, perArea()));
        return Math.max(3, (int) Math.round(blocks / 16.0));
    }

    /** Het minste dat twee gebouwen uit elkaar staan: een kwart van het vak. */
    @Override
    public int separation() {
        return Math.max(1, spacing() / 4);
    }

    @Override
    public ChunkPos getPotentialStructureChunk(long seed, int chunkX, int chunkZ) {
        int spacing = spacing();
        int gridX = Math.floorDiv(chunkX, spacing);
        int gridZ = Math.floorDiv(chunkZ, spacing);
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setLargeFeatureWithSalt(seed, gridX, gridZ, salt());
        int range = spacing - separation();
        return new ChunkPos(gridX * spacing + spreadType().evaluate(random, range),
                gridZ * spacing + spreadType().evaluate(random, range));
    }

    @Override
    protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int chunkX, int chunkZ) {
        ChunkPos chunk = getPotentialStructureChunk(state.getLevelSeed(), chunkX, chunkZ);
        return chunk.x == chunkX && chunk.z == chunkZ;
    }

    @Override
    public StructurePlacementType<?> type() {
        return com.senne.imttech.registry.ModStructures.CONFIG_SPREAD.get();
    }
}
