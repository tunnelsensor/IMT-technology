package com.senne.imttech.structures;

import com.mojang.serialization.MapCodec;
import com.senne.imttech.registry.ModStructures;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * De Biebia's Industries Tower, gebouwd uit kamers (hoofdstuk 51, 4 november). Tot nu toe was de toren één bestand
 * (biebia_tower.nbt, dat blijft bestaan voor de showcase en de tests); in de wereld komt hij nu uit losse stukken die
 * op elkaar gestapeld worden in een willekeurige volgorde (zie {@link TowerLayout}): elke toren is anders.
 *
 * De toren staat op het oppervlak, zoals vroeger (de hoogtekaart in het midden van het stuk wereld); de stukken delen
 * één plek en één draaiing, en verschillen alleen in hoogte.
 */
public class BiebiaTowerStructure extends Structure {
    public static final MapCodec<BiebiaTowerStructure> CODEC = simpleCodec(BiebiaTowerStructure::new);

    public BiebiaTowerStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.BIEBIA_TOWER.get();
    }

    /** Zoveel plekken in de buurt probeert hij voor hij opgeeft. */
    private static final int TRIES = 8;

    /**
     * Zoek een vlakke plek: de voet van de toren op de grond, niet half op een verhoging en niet in het water. Eerst het
     * midden van het stuk wereld, dan plekken eromheen (hoogstens 64 blokken ver). Valt er niets te vinden, dan komt hier
     * geen toren. (Tot 12 december nam hij de hoogte van de wereld niet over en stond de toren op y=0, onder de grond.)
     */
    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        Random random = new Random(context.random().nextLong());
        Rotation rotation = Rotation.getRandom(context.random());
        net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate lobby =
                context.structureTemplateManager().getOrCreate(TowerPiece.template(TowerLayout.LOBBY));
        int maxSlope = Math.round(com.senne.imttech.config.ImtConfig.Worldgen.TOWER_MAX_SLOPE);
        for (int attempt = 0; attempt < TRIES; attempt++) {
            int x = context.chunkPos().getMiddleBlockX() + (attempt == 0 ? 0 : random.nextInt(129) - 64);
            int z = context.chunkPos().getMiddleBlockZ() + (attempt == 0 ? 0 : random.nextInt(129) - 64);
            net.minecraft.world.level.levelgen.structure.BoundingBox box =
                    lobby.getBoundingBox(TowerPiece.settings(rotation), new BlockPos(x, 0, z));
            // Vijf plekken (de vier hoeken en het midden, met een rand van twee blokken): een hoogte opvragen is duur.
            int[][] spots = {
                    {box.minX() - 2, box.minZ() - 2}, {box.maxX() + 2, box.minZ() - 2},
                    {box.minX() - 2, box.maxZ() + 2}, {box.maxX() + 2, box.maxZ() + 2},
                    {(box.minX() + box.maxX()) / 2, (box.minZ() + box.maxZ()) / 2}};
            int low = Integer.MAX_VALUE;
            int high = Integer.MIN_VALUE;
            for (int[] spot : spots) {
                int surface = context.chunkGenerator().getFirstOccupiedHeight(spot[0], spot[1], Heightmap.Types.WORLD_SURFACE_WG,
                        context.heightAccessor(), context.randomState());
                low = Math.min(low, surface);
                high = Math.max(high, surface);
                if (high - low > maxSlope) {
                    break;
                }
            }
            if (high - low > maxSlope) {
                continue;
            }
            // Water erboven (een meer, een rivier of de zee): dan ligt de bodem lager dan het oppervlak (ook bij ondiep water).
            boolean wet = false;
            for (int[] spot : spots) {
                int surface = context.chunkGenerator().getFirstOccupiedHeight(spot[0], spot[1], Heightmap.Types.WORLD_SURFACE_WG,
                        context.heightAccessor(), context.randomState());
                if (context.chunkGenerator().getFirstOccupiedHeight(spot[0], spot[1], Heightmap.Types.OCEAN_FLOOR_WG,
                        context.heightAccessor(), context.randomState()) != surface) {
                    wet = true;
                    break;
                }
            }
            if (wet) {
                continue;
            }
            // De voet op de laagste grond; de rand die hoger ligt gaat een stukje in de grond (hoogstens maxSlope).
            BlockPos foot = new BlockPos(x, low, z);
            return Optional.of(new GenerationStub(foot,
                    builder -> addPieces(builder, context.structureTemplateManager(), foot, rotation, random)));
        }
        return Optional.empty();
    }

    /**
     * De stukken van één toren: de lobby op {@code foot} (het plein ligt op de grond), daarboven de kamers, bovenaan de
     * top. {@code foot} krijgt zijn hoogte van onTopOfChunkCenter (de y van het oppervlak).
     */
    static void addPieces(StructurePiecesBuilder builder, StructureTemplateManager manager, BlockPos foot, Rotation rotation,
                          Random random) {
        List<String> layout = TowerLayout.random(random);
        // Hoofdstuk 165a stap 6: de hoogte van elke verdieping uit haar eigen bestand.
        java.util.function.Function<String, net.minecraft.core.Vec3i> sizeOf = room -> manager.getOrCreate(TowerPiece.template(room)).getSize();
        for (int i = 0; i < layout.size(); i++) {
            builder.addPiece(new TowerPiece(manager, layout.get(i), foot.above(TowerLayout.baseOf(layout, i, sizeOf)), rotation));
        }
    }
}
