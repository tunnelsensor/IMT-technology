package com.senne.imttech.structures;

import com.mojang.serialization.MapCodec;
import com.senne.imttech.registry.ModStructures;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Het End Lab van Biebia's Industries (hoofdstuk 164, jouw wens: "je moet naar de end om een crystal te halen, dit vind je
 * in een kamer in een nieuwe structure die heel goed beveiligd is"). In de kluis staat de machine met het Soul Crystal.
 *
 * <b>Waar</b>: alleen op de buitenste eilanden van de End (verder dan MIN_DISTANCE blokken van het midden: niet op het
 * eiland van de draak), in de biomes van data/imttech/tags/worldgen/biome/has_structure/end_lab.json, en alleen waar het
 * eiland onder het hele lab ligt: op de vier hoeken en in het midden moet er grond zijn, niet te laag en niet te scheef.
 * Zo hangt het lab nooit half boven de leegte. Wat er onder de vloer nog ontbreekt, vult Minecraft op met eindsteen (de
 * "terrain_adaptation" in data/imttech/worldgen/structure/end_lab.json).
 *
 * <b>Hoe vaak</b>: data/imttech/worldgen/structure_set/end_labs.json (zeldzamer dan een End City). Met
 * {@code /locate structure imttech:end_lab} vind je het dichtstbijzijnde.
 */
public class EndLabStructure extends Structure {
    public static final MapCodec<EndLabStructure> CODEC = simpleCodec(EndLabStructure::new);

    /** Zo ver van het midden van de End moet het lab minstens staan (de buitenste eilanden beginnen rond 1000). */
    public static final int MIN_DISTANCE = 1100;
    /** De grond onder het lab moet minstens zo hoog liggen (een End City wil 60; de eilanden liggen rond 55 tot 70). */
    private static final int MIN_GROUND = 50;
    /** Zoveel mag de grond onder het lab hooguit verschillen. */
    private static final int MAX_SLOPE = 8;

    public EndLabStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.END_LAB.get();
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();
        if ((long) x * x + (long) z * z < (long) MIN_DISTANCE * MIN_DISTANCE) {
            return Optional.empty();
        }
        Rotation rotation = Rotation.getRandom(context.random());
        StructureTemplate template = context.structureTemplateManager().getOrCreate(EndLabPiece.TEMPLATE);
        BlockPos corner = new BlockPos(x, 0, z);
        BoundingBox box = template.getBoundingBox(EndLabPiece.settings(rotation), corner);
        int[][] spots = {
                {box.minX(), box.minZ()}, {box.maxX(), box.minZ()}, {box.minX(), box.maxZ()}, {box.maxX(), box.maxZ()},
                {(box.minX() + box.maxX()) / 2, (box.minZ() + box.maxZ()) / 2},
        };
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int[] spot : spots) {
            int y = context.chunkGenerator().getFirstOccupiedHeight(spot[0], spot[1], Heightmap.Types.WORLD_SURFACE_WG,
                    context.heightAccessor(), context.randomState());
            low = Math.min(low, y);
            high = Math.max(high, y);
        }
        if (low < MIN_GROUND || high - low > MAX_SLOPE) {
            return Optional.empty();
        }
        // De fundering (laag 0 van het bestand) op de laagste grond; wat hoger ligt, gaat in de vloer op.
        BlockPos origin = new BlockPos(x, low - 1, z);
        return Optional.of(new GenerationStub(origin, builder ->
                builder.addPiece(new EndLabPiece(context.structureTemplateManager(), origin, rotation))));
    }
}
