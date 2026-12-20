package com.senne.imttech.structures;

import com.mojang.serialization.MapCodec;
import com.senne.imttech.registry.ModStructures;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.Vec3i;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.Nullable;

/**
 * De nieuwe bunker van Biebia's (hoofdstuk 165b, 4 december), zoals jouw eigen bunker: een ingang, een lange trap, de
 * voorpoort, een gang met kamers aan beide kanten, en achteraan de beveiligde vleugel met de kern. Uit kamers die je in de
 * bouwwereld bewerkt; de regels staan in structure/raven_bunker/building.json (zie {@link SpinePlan}).
 *
 * <p>Jouw antwoord "Allebei": in de bergen komt de ingang in een rotswand (variant "mountain", met een korte trap), overal
 * anders ligt de bunker onder de grond, met een verborgen luik en een lange trap (variant "underground").
 *
 * <p><b>Waarom het plan rond het midden van het stuk wereld ligt</b>: Minecraft bouwt een gebouw alleen tot 8 chunks van zijn
 * startpunt. De bunker is ongeveer 150 blokken lang; met het midden van de bunker op het midden van het startstuk blijft alles
 * binnen 7 chunks.
 *
 * <p><b>Diepte</b>: nooit lager dan {@link #MIN_Y} (de lavazee begint op -54), niet in de deep dark (geen wardens of ancient
 * city erdoorheen), en overal minstens {@link #COVER} blokken gesteente boven het plafond (anders stak de gang uit een dal).
 */
public class RavenBunkerStructure extends Structure {
    public static final MapCodec<RavenBunkerStructure> CODEC = simpleCodec(RavenBunkerStructure::new);

    /** Het laagste blok van de bunker (de bodem van de kuil onder de laserbrug). */
    static final int MIN_Y = -40;
    /** Zoveel gesteente moet er boven elke kamer liggen (behalve de ingang en de trap). */
    static final int COVER = 6;
    /** In de bergen mag het iets minder: de berg is daar steil. */
    static final int MOUNTAIN_COVER = 4;
    /** Zo ver (in chunks) van het startstuk mag een kamer liggen (Minecraft: 8; één chunk speling). */
    static final int WINDOW = 7;
    /** Zo scheef mag de grond rond het luik zijn. */
    private static final int HATCH_SLOPE = 2;
    /** Zoveel keer proberen we een plan (andere draaiing, andere kamers). */
    private static final int TRIES = 6;
    /** In de bergen meer: een goede rotswand vind je zelden op de eerste plek. */
    private static final int MOUNTAIN_TRIES = 12;
    /** Vanaf deze hoogte proberen we ook buiten een berg-biome eerst een deur in een rotswand. */
    private static final int HIGH_GROUND = 95;

    public RavenBunkerStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.RAVEN_BUNKER.get();
    }

    /** Een gevonden plek: waar elke kamer in de wereld komt, en waar de ingang is (voor /locate en de biome). */
    record Site(List<SpinePlan.Placed> pieces, BlockPos entrance) {}

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BuildingRules rules = BuildingRules.get(RavenBunkerPiece.BUILDING);
        if (rules == null || rules.spine.isEmpty()) {
            return Optional.empty();
        }
        Random random = new Random(context.random().nextLong());
        Map<String, Vec3i> sizes = new HashMap<>();
        Function<String, Vec3i> sizeOf = room -> sizes.computeIfAbsent(room,
                r -> context.structureTemplateManager().getOrCreate(RavenBunkerPiece.template(r)).getSize());
        Map<String, List<Connectors.Connector>> connectors = new HashMap<>();
        Function<String, List<Connectors.Connector>> connectorsOf = room -> connectors.computeIfAbsent(room,
                r -> Connectors.of(context.structureTemplateManager().getOrCreate(RavenBunkerPiece.template(r))));
        int midX = context.chunkPos().getMiddleBlockX();
        int midZ = context.chunkPos().getMiddleBlockZ();
        int ground = height(context, midX, midZ);
        if (ground != oceanFloor(context, midX, midZ)) {
            return Optional.empty(); // in het water: nooit
        }
        Site site = null;
        // In de bergen, of op hoge grond (heuvels en hoogvlaktes): eerst een deur in een rotswand proberen.
        if ((isMountain(context, midX, ground, midZ) || ground >= HIGH_GROUND) && rules.entrances.containsKey("mountain")) {
            site = findMountain(context, rules, random, sizeOf, connectorsOf);
        }
        if (site == null && rules.entrances.containsKey("underground")) {
            site = findUnderground(context, rules, random, sizeOf, connectorsOf);
        }
        if (site == null) {
            return Optional.empty();
        }
        Site found = site;
        return Optional.of(new GenerationStub(found.entrance(), builder -> {
            for (SpinePlan.Placed placed : found.pieces()) {
                builder.addPiece(new RavenBunkerPiece(context.structureTemplateManager(), placed.room(), placed.pos(), placed.rotation(),
                        RavenBunkerPiece.terrain(placed.terrain()), placed.keepBoxes(found.pieces(), sizeOf)));
            }
        }));
    }

    // ================================================================ ondergronds: een luik en een lange trap

    private static @Nullable Site findUnderground(GenerationContext context, BuildingRules rules, Random random,
                                                  Function<String, Vec3i> sizeOf,
                                                  Function<String, List<Connectors.Connector>> connectorsOf) {
        for (int attempt = 0; attempt < TRIES; attempt++) {
            Rotation turn = Rotation.values()[random.nextInt(4)];
            List<SpinePlan.Placed> plan;
            try {
                plan = SpinePlan.plan(rules, "underground", random, sizeOf, connectorsOf);
            } catch (SpinePlan.PlanException e) {
                return null;
            }
            // Het plan gedraaid, met het midden op het midden van het startstuk.
            List<SpinePlan.Placed> turned = plan.stream().map(p -> p.inWorld(BlockPos.ZERO, turn)).toList();
            BoundingBox all = SpinePlan.bounds(turned, sizeOf);
            int shiftX = context.chunkPos().getMiddleBlockX() - (all.minX() + all.maxX()) / 2;
            int shiftZ = context.chunkPos().getMiddleBlockZ() - (all.minZ() + all.maxZ()) / 2;
            // Het luik: de eerste kamer. Zijn bovenste laag met blokken komt op de grond.
            SpinePlan.Placed hatch = turned.getFirst();
            Vec3i hatchSize = sizeOf.apply(hatch.room());
            BoundingBox hatchBox = hatch.box(hatchSize);
            int[] heights = new int[5];
            int[][] spots = {{hatchBox.minX(), hatchBox.minZ()}, {hatchBox.maxX(), hatchBox.minZ()}, {hatchBox.minX(), hatchBox.maxZ()},
                    {hatchBox.maxX(), hatchBox.maxZ()}, {(hatchBox.minX() + hatchBox.maxX()) / 2, (hatchBox.minZ() + hatchBox.maxZ()) / 2}};
            int low = Integer.MAX_VALUE;
            int high = Integer.MIN_VALUE;
            boolean dry = true;
            for (int i = 0; i < spots.length; i++) {
                int x = spots[i][0] + shiftX;
                int z = spots[i][1] + shiftZ;
                heights[i] = height(context, x, z);
                low = Math.min(low, heights[i]);
                high = Math.max(high, heights[i]);
                dry &= heights[i] == oceanFloor(context, x, z);
            }
            if (!dry || high - low > HATCH_SLOPE) {
                continue;
            }
            // De "grondlaag" van het luik (rules: de laag met het luik) op het middelste meetpunt.
            int surfaceLayer = surfaceLayer(rules, hatchSize);
            int shiftY = heights[4] - (hatchBox.minY() + surfaceLayer);
            BlockPos shift = new BlockPos(shiftX, shiftY, shiftZ);
            List<SpinePlan.Placed> placed = turned.stream().map(p -> moved(p, shift)).toList();
            if (!fits(context, placed, sizeOf, entranceParts(rules, "underground"), COVER)) {
                continue;
            }
            BlockPos entrance = new BlockPos(spots[4][0] + shiftX, heights[4], spots[4][1] + shiftZ);
            return new Site(placed, entrance);
        }
        return null;
    }

    /** Op welke hoogte in het bestand van het luik de grond ligt: zijn bovenste laag min 2 (daarboven lucht tegen gras en bloemen). */
    private static int surfaceLayer(BuildingRules rules, Vec3i hatchSize) {
        return Math.max(0, hatchSize.getY() - 3);
    }

    // ================================================================ in de bergen: een deur in de rotswand

    private static @Nullable Site findMountain(GenerationContext context, BuildingRules rules, Random random,
                                               Function<String, Vec3i> sizeOf,
                                               Function<String, List<Connectors.Connector>> connectorsOf) {
        for (int attempt = 0; attempt < MOUNTAIN_TRIES; attempt++) {
            Rotation turn = Rotation.values()[random.nextInt(4)];
            Direction out = turn.rotate(Direction.NORTH);
            List<SpinePlan.Placed> plan;
            try {
                plan = SpinePlan.plan(rules, "mountain", random, sizeOf, connectorsOf);
            } catch (SpinePlan.PlanException e) {
                return null;
            }
            List<SpinePlan.Placed> turned = plan.stream().map(p -> p.inWorld(BlockPos.ZERO, turn)).toList();
            BoundingBox all = SpinePlan.bounds(turned, sizeOf);
            // De ingang ligt op (0, 0, 0) van het plan; we schuiven de bunker wat langs zijn as om een rotswand te vinden.
            for (int slide = -32; slide <= 32; slide += 8) {
                int shiftX = context.chunkPos().getMiddleBlockX() - (all.minX() + all.maxX()) / 2 + out.getStepX() * slide;
                int shiftZ = context.chunkPos().getMiddleBlockZ() - (all.minZ() + all.maxZ()) / 2 + out.getStepZ() * slide;
                // Voor de deur (buiten) ligt de grond: daar loop je binnen.
                int frontX = shiftX + out.getStepX();
                int frontZ = shiftZ + out.getStepZ();
                int floor = height(context, frontX, frontZ);
                if (floor != oceanFloor(context, frontX, frontZ)) {
                    continue;
                }
                // Snel afwijzen: 12 blokken achter de deur moet de berg hoog oprijzen.
                if (height(context, shiftX - out.getStepX() * 12, shiftZ - out.getStepZ() * 12) < floor + 10) {
                    continue;
                }
                if (!frontOpen(context, frontX, frontZ, out, floor)) {
                    continue;
                }
                BlockPos shift = new BlockPos(shiftX, floor + 1, shiftZ);
                List<SpinePlan.Placed> placed = turned.stream().map(p -> moved(p, shift)).toList();
                if (!fits(context, placed, sizeOf, entranceParts(rules, "mountain"), MOUNTAIN_COVER)) {
                    continue;
                }
                return new Site(placed, new BlockPos(frontX, floor + 1, frontZ));
            }
        }
        return null;
    }

    /** Voor de deur een vlak stuk (hooguit één hoger dan de vloer, 6 ver) en verder een open uitzicht (geen kuil). */
    private static boolean frontOpen(GenerationContext context, int x, int z, Direction out, int floor) {
        for (int distance = 1; distance <= 6; distance++) {
            if (height(context, x + out.getStepX() * distance, z + out.getStepZ() * distance) > floor + 1) {
                return false;
            }
        }
        for (int distance = 8; distance <= 16; distance += 4) {
            if (height(context, x + out.getStepX() * distance, z + out.getStepZ() * distance) > floor + 4) {
                return false;
            }
        }
        return true;
    }

    // ================================================================ samen

    /** Hoeveel kamers aan het begin bij de ingang horen (het luik of de deur, en de trap): die hoeven niet bedekt te zijn. */
    private static int entranceParts(BuildingRules rules, String variant) {
        return rules.entrances.getOrDefault(variant, List.of()).size();
    }

    private static SpinePlan.Placed moved(SpinePlan.Placed placed, BlockPos shift) {
        return placed.moved(shift);
    }

    /**
     * Past het plan hier? Alles binnen het venster rond het startstuk, niet te diep, overal gesteente boven (behalve bij de
     * ingang: de stukken van de ingang tellen we per soort, de trap kan meerdere stukken zijn), en de kern niet in de deep dark.
     */
    private static boolean fits(GenerationContext context, List<SpinePlan.Placed> placed, Function<String, Vec3i> sizeOf,
                                int entranceKinds, int cover) {
        int startX = context.chunkPos().x;
        int startZ = context.chunkPos().z;
        // Welke kamers bij de ingang horen: de eerste kamers van de ruggengraat tot de eerste kamer van een nieuwe soort na
        // entranceKinds soorten.
        int entranceCount = 0;
        String previous = null;
        int kinds = 0;
        for (SpinePlan.Placed p : placed) {
            if (p.side()) {
                break;
            }
            if (!p.room().equals(previous)) {
                kinds++;
                previous = p.room();
            }
            if (kinds > entranceKinds) {
                break;
            }
            entranceCount++;
        }
        for (int i = 0; i < placed.size(); i++) {
            SpinePlan.Placed p = placed.get(i);
            BoundingBox box = p.box(sizeOf.apply(p.room()));
            if (Math.abs(SectionPos.blockToSectionCoord(box.minX()) - startX) > WINDOW
                    || Math.abs(SectionPos.blockToSectionCoord(box.maxX()) - startX) > WINDOW
                    || Math.abs(SectionPos.blockToSectionCoord(box.minZ()) - startZ) > WINDOW
                    || Math.abs(SectionPos.blockToSectionCoord(box.maxZ()) - startZ) > WINDOW) {
                return false;
            }
            if (box.minY() < MIN_Y || box.minY() < context.heightAccessor().getMinBuildHeight() + 8) {
                return false;
            }
            if (i < entranceCount) {
                continue;
            }
            int cx = (box.minX() + box.maxX()) / 2;
            int cz = (box.minZ() + box.maxZ()) / 2;
            if (height(context, cx, cz) < box.maxY() + cover) {
                return false;
            }
        }
        // De laatste kamer van de ruggengraat (de kern) niet in de deep dark.
        SpinePlan.Placed core = null;
        for (SpinePlan.Placed p : placed) {
            if (!p.side()) {
                core = p;
            }
        }
        if (core != null) {
            BoundingBox box = core.box(sizeOf.apply(core.room()));
            Holder<Biome> biome = context.biomeSource().getNoiseBiome(QuartPos.fromBlock((box.minX() + box.maxX()) / 2),
                    QuartPos.fromBlock(box.minY() + 2), QuartPos.fromBlock((box.minZ() + box.maxZ()) / 2),
                    context.randomState().sampler());
            if (biome.is(Biomes.DEEP_DARK)) {
                return false;
            }
        }
        return true;
    }

    /** Ligt dit stuk wereld in de bergen (dan proberen we eerst een deur in de rotswand)? */
    private static boolean isMountain(GenerationContext context, int x, int y, int z) {
        Holder<Biome> biome = context.biomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y + 1), QuartPos.fromBlock(z),
                context.randomState().sampler());
        return biome.is(BiomeTags.IS_MOUNTAIN) || biome.is(BiomeTags.IS_HILL);
    }

    /** Het bovenste vaste blok hier (zonder bomen: die komen pas later). */
    static int height(GenerationContext context, int x, int z) {
        return context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(),
                context.randomState());
    }

    private static int oceanFloor(GenerationContext context, int x, int z) {
        return context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(),
                context.randomState());
    }

    /** Voor RoomPlacer en de tests: een plan in de wereld zetten met de ingang op {@code entrance} (plan-punt (0, 0, 0)). */
    public static List<SpinePlan.Placed> placedAt(List<SpinePlan.Placed> plan, BlockPos entrance, Rotation turn) {
        return plan.stream().map(p -> p.inWorld(entrance, turn)).toList();
    }

    /** Ongebruikt, maar handig bij het nalezen: het punt van het plan in de wereld. */
    static BlockPos toWorld(BlockPos origin, BlockPos framePos, Rotation turn) {
        return origin.offset(StructureTemplate.transform(framePos, Mirror.NONE, turn, BlockPos.ZERO));
    }
}
