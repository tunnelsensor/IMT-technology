package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.logic.KeycardData;
import com.senne.imttech.logic.LogicEvents;
import com.senne.imttech.logic.LogicStore;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.shield.LaserEmitterBlock;
import com.senne.imttech.structures.BuildingRules;
import com.senne.imttech.structures.DlaBunkerPiece;
import com.senne.imttech.structures.DlaBunkerStructure;
import com.senne.imttech.structures.SpinePlan;
import com.senne.imttech.structures.TowerLayout;
import com.senne.imttech.structures.TowerPiece;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Hoofdstuk 165b: de nieuwe bunker van DLA's ({@code imttech:dla_bunker}) en de regels uit een bestand (165a stap 6).
 *
 * <ul>
 *   <li>De toren leest zijn regels nu uit dla_tower/building.json: met hetzelfde zaadje komt er nog steeds precies dezelfde toren
 *   (anders veranderden torens in bestaande werelden), op dezelfde hoogtes.</li>
 *   <li>Het plan van de bunker: elke verplichte kamer één keer, de zijkamers met hun deur op de muur van de gang, niets dat
 *   overlapt behalve die gedeelde muur.</li>
 *   <li>De echte wereldgenerator van Minecraft (een gewone wereld): de bunker komt op een aantal plekken, ondergronds en in de
 *   bergen, binnen het venster van 8 chunks, niet te diep.</li>
 *   <li>De kernkamer uit het kamerbestand draait echt: de blauwdruk geeft de programma's, een officierskaart opent de poort,
 *   een verkeerde kaart zet de bunker in lockdown.</li>
 * </ul>
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class DlaBunkerGameTests {
    private DlaBunkerGameTests() {}

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    // ================================================================ de toren uit zijn regelbestand

    /** De oude manier (vóór 165a stap 6), om te vergelijken. */
    private static List<String> oldTower(Random random) {
        int floors = TowerLayout.MIN_FLOORS + random.nextInt(TowerLayout.MAX_FLOORS - TowerLayout.MIN_FLOORS + 1);
        List<String> pool = new ArrayList<>(TowerLayout.ROOMS);
        Collections.shuffle(pool, random);
        List<String> middle = new ArrayList<>(pool.subList(0, floors - 2));
        middle.add(random.nextInt(floors - 1), TowerLayout.SECURITY);
        middle.add(random.nextInt(floors), TowerLayout.POWER);
        List<String> layout = new ArrayList<>();
        layout.add(TowerLayout.LOBBY);
        layout.addAll(middle);
        layout.add(TowerLayout.TOP);
        return layout;
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "rooms")
    public static void tower_rules_from_file_give_the_same_towers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        check(BuildingRules.get("dla_tower") != null, "dla_tower/building.json wordt niet gelezen");
        Function<String, Vec3i> sizeOf = room -> level.getStructureManager().getOrCreate(TowerPiece.template(room)).getSize();
        for (long seed = 0; seed < 300; seed++) {
            List<String> now = TowerLayout.random(new Random(seed));
            List<String> before = oldTower(new Random(seed));
            check(now.equals(before), "Zaadje " + seed + " geeft een andere toren: " + now + " in plaats van " + before);
            check(TowerLayout.valid(now), "Een toren die niet klopt: " + now);
            for (int i = 0; i < now.size(); i++) {
                check(TowerLayout.baseOf(now, i, sizeOf) == TowerLayout.baseOf(i),
                        "Verdieping " + i + " van " + now + " begint op een andere hoogte");
            }
        }
        helper.succeed();
    }

    // ================================================================ het plan van de bunker

    private static Function<String, Vec3i> dlaSizes(ServerLevel level) {
        Map<String, Vec3i> sizes = new HashMap<>();
        return room -> sizes.computeIfAbsent(room,
                r -> level.getStructureManager().getOrCreate(DlaBunkerPiece.template(r)).getSize());
    }

    /** Het connectorblok (/bw connector): x, y, z bewaren, en alleen van trap naar trap verschuiven. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "rooms")
    public static void connector_block_shifts_stair_to_stair(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BuildingRules rules = BuildingRules.get(DlaBunkerPiece.BUILDING);
        Function<String, Vec3i> sizeOf = dlaSizes(level);
        BlockPos offset = new BlockPos(-1, 2, -3);
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        com.senne.imttech.structures.Connectors.write(tag, offset);
        check(com.senne.imttech.structures.Connectors.read(tag).equals(offset), "bewaren: " + tag);
        net.minecraft.nbt.CompoundTag old = new net.minecraft.nbt.CompoundTag();
        old.put("Links", new net.minecraft.nbt.ListTag());
        check(com.senne.imttech.structures.Connectors.read(old).equals(BlockPos.ZERO), "een oud connectorblok is 0 0 0");
        List<SpinePlan.Placed> plain = SpinePlan.plan(rules, "underground", new Random(7), sizeOf);
        List<SpinePlan.Placed> plan = SpinePlan.plan(rules, "underground", new Random(7), sizeOf,
                room -> room.equals("stairs") ? offset : BlockPos.ZERO);
        check(plain.size() == plan.size(), "een connector zet er geen kamers bij");
        int stairs = (int) plan.stream().filter(p -> p.room().equals("stairs")).count();
        check(stairs >= 4, "trappen: " + stairs);
        int seen = 0;
        for (int i = 0; i < plan.size(); i++) {
            if (plan.get(i).side()) {
                continue;
            }
            // De n-de trap schuift n keer op; alles na de laatste trap net zo veel als die trap.
            int times = Math.min(seen, stairs - 1);
            BlockPos expected = plain.get(i).pos().offset(offset.multiply(times));
            check(plan.get(i).pos().equals(expected), plan.get(i).room() + ": " + plan.get(i).pos() + " in plaats van " + expected);
            if (plan.get(i).room().equals("stairs")) {
                seen++;
            }
        }
        check(!plan.stream().filter(p -> p.room().equals("gate")).findFirst().orElseThrow().keep().isEmpty(), "keep is leeg");
        helper.succeed();
    }

    private static final List<String> SIDE_ROOMS = List.of("security", "storage", "workshop", "armory", "barracks", "canteen",
            "vault", "power", "servers");

    @GameTest(template = "empty", timeoutTicks = 20, batch = "rooms")
    public static void dla_bunker_plan_has_every_room_once_and_nothing_overlaps(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BuildingRules rules = BuildingRules.get(DlaBunkerPiece.BUILDING);
        check(rules != null && rules.stack.equals("spine"), "dla_bunker/building.json wordt niet gelezen");
        Function<String, Vec3i> sizeOf = dlaSizes(level);
        for (String variant : List.of("underground", "mountain")) {
            for (long seed = 0; seed < 60; seed++) {
                List<SpinePlan.Placed> plan = SpinePlan.plan(rules, variant, new Random(seed), sizeOf);
                Map<String, Integer> count = new HashMap<>();
                plan.forEach(p -> count.merge(p.room(), 1, Integer::sum));
                String what = variant + " " + seed + ": " + count;
                check(count.getOrDefault(variant.equals("underground") ? "hatch" : "cliff", 0) == 1, "Geen ingang: " + what);
                int stairs = count.getOrDefault("stairs", 0);
                check(variant.equals("underground") ? stairs >= 4 && stairs <= 5 : stairs >= 1 && stairs <= 2, "Trap: " + what);
                int corridors = count.getOrDefault("corridor", 0);
                check(corridors >= 3 && corridors <= 4, "Gang: " + what);
                for (String room : List.of("gate", "auth", "bridge", "gates", "hall", "core", "power", "servers")) {
                    check(count.getOrDefault(room, 0) == 1, room + " niet precies één keer: " + what);
                }
                for (String room : SIDE_ROOMS) {
                    check(count.getOrDefault(room, 0) <= 1, room + " meer dan één keer: " + what);
                }
                // De ruggengraat: elke kamer begint precies achter de vorige, en niets overlapt.
                List<BoundingBox> axis = new ArrayList<>();
                List<SpinePlan.Placed> axisPlaced = new ArrayList<>();
                for (SpinePlan.Placed p : plan) {
                    if (!p.side()) {
                        axis.add(p.box(sizeOf.apply(p.room())));
                        axisPlaced.add(p);
                    }
                }
                for (int i = 0; i < axis.size(); i++) {
                    for (int j = i + 1; j < axis.size(); j++) {
                        check(!axis.get(i).intersects(axis.get(j)), "Kamers van de gang overlappen: " + axisPlaced.get(i).room()
                                + " en " + axisPlaced.get(j).room() + " (" + what + ")");
                    }
                    if (i > 0) {
                        check(axis.get(i).minZ() == axis.get(i - 1).maxZ() + 1, "Gat of overlap tussen " + axisPlaced.get(i - 1).room()
                                + " en " + axisPlaced.get(i).room() + " (" + what + ")");
                    }
                }
                // Zijkamers: hun deur (midden van hun rij z = 1, op hoogte 1) ligt in de zijmuur van een kamer van de gang,
                // ze raken die kamer alleen in die muur en de rij lucht ervoor (hun rij z = 0), en ze raken elkaar niet.
                List<BoundingBox> sides = new ArrayList<>();
                for (SpinePlan.Placed p : plan) {
                    if (!p.side()) {
                        continue;
                    }
                    Vec3i size = sizeOf.apply(p.room());
                    BoundingBox box = p.box(size);
                    BlockPos door = p.pos().offset(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.transform(
                            new BlockPos((size.getX() - 1) / 2, 1, 1), net.minecraft.world.level.block.Mirror.NONE, p.rotation(), BlockPos.ZERO));
                    boolean onWall = false;
                    for (int i = 0; i < axis.size(); i++) {
                        BoundingBox parent = axis.get(i);
                        boolean wall = (door.getX() == parent.minX() || door.getX() == parent.maxX())
                                && door.getZ() > parent.minZ() && door.getZ() < parent.maxZ()
                                && door.getY() == parent.minY() + 1;
                        if (wall) {
                            onWall = true;
                            // De zijkamer ligt buiten de kamer van de gang, behalve die ene muur.
                            boolean east = door.getX() == parent.maxX();
                            check(east ? box.minX() == parent.maxX() - 1 : box.maxX() == parent.minX() + 1,
                                    p.room() + " steekt de gang in (" + what + ")");
                        } else {
                            check(!box.intersects(parent), p.room() + " overlapt " + axisPlaced.get(i).room() + " (" + what + ")");
                        }
                    }
                    check(onWall, "De deur van " + p.room() + " ligt niet in een zijmuur (" + what + ")");
                    for (BoundingBox other : sides) {
                        check(!box.intersects(other), "Twee zijkamers overlappen (" + what + ")");
                    }
                    sides.add(box);
                }
            }
        }
        helper.succeed();
    }

    /**
     * Elke deur in de bunker is die van de screenshot van 20 december: een muur van 3 dik, de laserzenders in het midden, en
     * de lezers in de deuropening vlak voor of achter de zenderkolom. De doorgang moet als lucht in het bestand staan, anders
     * blijft onder de grond het gesteente (of de muur van de gang) erin zitten.
     */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "rooms")
    public static void dla_bunker_doors_are_three_thick_and_carved_out(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int doors = 0;
        for (String room : List.of("security", "storage", "workshop", "armory", "barracks", "canteen", "vault", "power",
                "servers", "cliff", "gate", "auth", "gates", "core")) {
            var template = level.getStructureManager().getOrCreate(DlaBunkerPiece.template(room));
            var settings = new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings();
            java.util.Set<BlockPos> air = new java.util.HashSet<>();
            template.filterBlocks(BlockPos.ZERO, settings, Blocks.AIR).forEach(info -> air.add(info.pos()));
            java.util.Set<BlockPos> open = new java.util.HashSet<>(air);
            template.filterBlocks(BlockPos.ZERO, settings, ModBlocks.KEYCARD_READER.get()).forEach(info -> open.add(info.pos()));
            var emitters = template.filterBlocks(BlockPos.ZERO, settings, ModBlocks.LASER_EMITTER.get());
            check(!emitters.isEmpty(), room + " heeft geen deur");
            for (var emitter : emitters) {
                var facing = emitter.state().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING);
                for (int i = 1; i <= 3; i++) {
                    BlockPos beam = emitter.pos().relative(facing, i);
                    check(air.contains(beam), room + ": de doorgang is niet uitgehakt op " + beam.toShortString());
                    check(open.contains(beam.north()) && open.contains(beam.south()),
                            room + ": de deur is geen 3 dik bij " + beam.toShortString());
                }
                for (BlockPos jamb : List.of(emitter.pos().north(), emitter.pos().south())) {
                    check(!open.contains(jamb), room + ": de zenders zitten niet midden in de muur, " + jamb.toShortString());
                }
                doors++;
            }
        }
        check(doors > 0, "Geen deuren");
        helper.succeed();
    }

    // ================================================================ de echte wereldgenerator

    /**
     * Met de generator van een gewone wereld (de testwereld zelf is plat): op een raster van plekken zoeken we waar de bunker
     * zou komen. Er moet er een paar zijn, ondergronds en in de bergen; elk ligt binnen 8 chunks van zijn startstuk (anders
     * valt in een echte wereld een stuk weg), niet dieper dan y -40, en heeft elke verplichte kamer één keer.
     */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "rooms")
    public static void dla_bunker_generates_in_a_normal_world(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RegistryAccess access = level.registryAccess();
        Structure structure = access.registryOrThrow(Registries.STRUCTURE)
                .get(ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "dla_bunker"));
        check(structure instanceof DlaBunkerStructure, "imttech:dla_bunker is niet de bunker: " + structure);
        Holder<NoiseGeneratorSettings> settings = access.registryOrThrow(Registries.NOISE_SETTINGS)
                .getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD);
        Holder<MultiNoiseBiomeSourceParameterList> preset = access.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                .getHolderOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD);
        BiomeSource biomes = MultiNoiseBiomeSource.createFromPreset(preset);
        NoiseBasedChunkGenerator generator = new NoiseBasedChunkGenerator(biomes, settings);
        int underground = 0;
        int mountain = 0;
        int tried = 0;
        long started = System.currentTimeMillis();
        // De echte startplekken: het raster van de structure set (dla_bunkers.json, nu met de nieuwe bunker).
        var set = access.registryOrThrow(Registries.STRUCTURE_SET)
                .get(ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "dla_bunkers"));
        check(set != null && set.placement() instanceof net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement,
                "De structure set van de bunker is er niet");
        var spread = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) set.placement();
        check(set.structures().stream().anyMatch(entry -> entry.structure().value() == structure),
                "De structure set zet de nieuwe bunker niet neer");
        for (long seed : new long[] {165L, 20261204L}) {
            RandomState random = RandomState.create(settings.value(), access.lookupOrThrow(Registries.NOISE), seed);
            for (int rx = -4; rx <= 4; rx++) {
                for (int rz = -4; rz <= 4; rz++) {
                    ChunkPos chunk = spread.getPotentialStructureChunk(seed, rx * spread.spacing(), rz * spread.spacing());
                    int cx = chunk.x;
                    int cz = chunk.z;
                    Structure.GenerationContext context = new Structure.GenerationContext(access, generator, biomes, random,
                            level.getStructureManager(), seed, chunk, level, structure.biomes()::contains);
                    tried++;
                    Optional<Structure.GenerationStub> stub = structure.findValidGenerationPoint(context);
                    if (stub.isEmpty()) {
                        continue;
                    }
                    List<StructurePiece> pieces = stub.get().getPiecesBuilder().build().pieces();
                    Map<String, Integer> count = new HashMap<>();
                    for (StructurePiece piece : pieces) {
                        check(piece instanceof DlaBunkerPiece, "Een stuk dat geen kamer van de bunker is: " + piece);
                        DlaBunkerPiece room = (DlaBunkerPiece) piece;
                        count.merge(room.room(), 1, Integer::sum);
                        BoundingBox box = piece.getBoundingBox();
                        check(Math.abs((box.minX() >> 4) - cx) <= 8 && Math.abs((box.maxX() >> 4) - cx) <= 8
                                        && Math.abs((box.minZ() >> 4) - cz) <= 8 && Math.abs((box.maxZ() >> 4) - cz) <= 8,
                                room.room() + " ligt verder dan 8 chunks van het startstuk " + chunk + ": " + box);
                        check(box.minY() >= -40, room.room() + " ligt te diep: " + box);
                    }
                    for (String room : List.of("gate", "auth", "bridge", "gates", "hall", "core", "power", "servers")) {
                        check(count.getOrDefault(room, 0) == 1, room + " niet precies één keer in de bunker bij " + chunk + ": " + count);
                    }
                    if (count.containsKey("hatch")) {
                        underground++;
                    } else if (count.containsKey("cliff")) {
                        mountain++;
                    }
                    // Waar hij ligt (de ingang, de voorpoort en de kern), om in een echte wereld met dit zaadje te gaan kijken.
                    BlockPos gate = null;
                    BlockPos core = null;
                    for (StructurePiece piece : pieces) {
                        BoundingBox box = piece.getBoundingBox();
                        BlockPos center = new BlockPos((box.minX() + box.maxX()) / 2, box.minY() + 1, (box.minZ() + box.maxZ()) / 2);
                        if (((DlaBunkerPiece) piece).room().equals("gate")) {
                            gate = center;
                        } else if (((DlaBunkerPiece) piece).room().equals("core")) {
                            core = center;
                        }
                    }
                    ImtTech.LOGGER.info("[test] dla_bunker zaadje {} {}: ingang {} poort {} kern {}", seed,
                            count.containsKey("hatch") ? "ondergronds" : "berg", stub.get().position().toShortString(),
                            gate == null ? "-" : gate.toShortString(), core == null ? "-" : core.toShortString());
                }
            }
        }
        ImtTech.LOGGER.info("[test] dla_bunker: {} ondergronds, {} in de bergen, op {} plekken ({} ms)", underground, mountain, tried,
                System.currentTimeMillis() - started);
        check(underground >= 3, "Te weinig bunkers onder de grond: " + underground + " op " + tried + " plekken");
        check(mountain >= 1, "Geen enkele bunker in de bergen op " + tried + " plekken");
        helper.succeed();
    }

    // ================================================================ de kernkamer draait echt

    /**
     * De kernkamer zoals het bestand is (de testarena is de kamer zelf), met stroom en een server erbij: de kern neemt bij
     * zijn eerste tick zijn blauwdruk (programma's, keycardgroepen) over. Een officierskaart op de lezer "Core exit" (binnen; de
     * "Core reader" hangt aan de andere kant van dezelfde deur) zet de poort "Core gate" even uit; een kaart van de opslag niet, en die zet de bunker in lockdown (het alarm staat aan).
     */
    /** De bunker hangt aan zijn kabels: in deze batch geldt de regel van het echte spel (zonder kabel geen netwerk). */
    @net.minecraft.gametest.framework.BeforeBatch(batch = "dla_bunker_net")
    public static void networkOn(ServerLevel level) {
        com.senne.imttech.lan.LanGrid.overrideRequired(true);
    }

    /** Daarna weer de oude regel, voor de andere tests. */
    @net.minecraft.gametest.framework.AfterBatch(batch = "dla_bunker_net")
    public static void networkOff(ServerLevel level) {
        com.senne.imttech.lan.LanGrid.overrideRequired(null);
        for (long chunk : FORCED) {
            level.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false);
        }
        FORCED.clear();
    }

    /** De stukken wereld die de test van de hele bunker laat draaien (weer los na de batch). */
    private static final List<Long> FORCED = new ArrayList<>();

    // ================================================================ de hele bunker draait op zijn eigen stroom

    /**
     * Jouw melding (5 december): bij het luik zei de lezer "No response: the server is offline". Hier staat de HELE bunker,
     * kamer voor kamer zoals de wereldgenerator hem neerzet (ver van de andere tests), zonder dat de test iets bijlegt: geen
     * stroom, geen server, geen kabel. Na tien seconden moet alles werken: de kern heeft stroom van zijn eigen generatoren,
     * zijn server draait (racks aan, CPU, RAM en SSD), en elke lezer, elk paneel en elk ander apparaat met een netwerkaansluiting
     * hangt aan de kern. Lukt het niet, dan staat in de melding precies wat er mis is.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "dla_bunker_net")
    public static void dla_bunker_whole_runs_on_its_own_power(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BuildingRules rules = BuildingRules.get(DlaBunkerPiece.BUILDING);
        check(rules != null, "dla_bunker/building.json wordt niet gelezen");
        Function<String, Vec3i> sizeOf = dlaSizes(level);
        // Ver van het raster van de andere tests, hoog genoeg dat de trap boven de bodem van de platte testwereld blijft.
        BlockPos base = helper.absolutePos(BlockPos.ZERO);
        BlockPos entrance = new BlockPos(base.getX() - 1500, 10, base.getZ());
        // Een zaadje waarbij elke zijkamer (ook de kluis en de beveiliging uit de pool) in de bunker zit, zodat de test ze
        // allemaal nakijkt.
        java.util.Set<String> wanted = new java.util.HashSet<>();
        rules.spine.forEach(part -> {
            wanted.addAll(part.sideRequired());
            wanted.addAll(part.sidePool());
        });
        // De kamers hebben connectors (/bw connector): het plan houdt er net zo rekening mee als de wereldgenerator.
        Function<String, BlockPos> offsetOf = room ->
                com.senne.imttech.structures.Connectors.of(level.getStructureManager().getOrCreate(DlaBunkerPiece.template(room)));
        long seed = 165L;
        while (!SpinePlan.plan(rules, "underground", new Random(seed), sizeOf, offsetOf).stream().map(SpinePlan.Placed::room).toList()
                .containsAll(wanted)) {
            seed++;
            check(seed < 1165L, "Geen zaadje met elke zijkamer: " + wanted);
        }
        List<SpinePlan.Placed> plan = DlaBunkerStructure.placedAt(
                SpinePlan.plan(rules, "underground", new Random(seed), sizeOf, offsetOf), entrance,
                net.minecraft.world.level.block.Rotation.NONE);
        BoundingBox all = SpinePlan.bounds(plan, sizeOf);
        for (int cx = (all.minX() >> 4) - 1; cx <= (all.maxX() >> 4) + 1; cx++) {
            for (int cz = (all.minZ() >> 4) - 1; cz <= (all.maxZ() >> 4) + 1; cz++) {
                level.setChunkForced(cx, cz, true);
                FORCED.add(ChunkPos.asLong(cx, cz));
            }
        }
        List<SpinePlan.Placed> placed = com.senne.imttech.structures.RoomPlacer.placeDlaBunker(level, entrance,
                net.minecraft.world.level.block.Rotation.NONE, "underground", new Random(seed));
        check(placed.size() == plan.size(), "De bunker werd anders neergezet dan het plan");
        long start = helper.getTick();
        helper.onEachTick(() -> {
            if (helper.getTick() - start < 240) {
                return;
            }
            List<String> problems = new ArrayList<>();
            StringBuilder report = new StringBuilder();
            SecurityCoreBlockEntity core = null;
            List<BlockPos> racks = new ArrayList<>();
            List<BlockPos> networked = new ArrayList<>();
            for (SpinePlan.Placed piece : placed) {
                BoundingBox box = piece.box(sizeOf.apply(piece.room()));
                for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                    var blockEntity = level.getBlockEntity(pos);
                    if (blockEntity instanceof SecurityCoreBlockEntity found) {
                        core = found;
                    }
                    if (level.getBlockState(pos).getBlock() instanceof com.senne.imttech.logic.ServerRackBlock) {
                        racks.add(pos.immutable());
                    }
                    if (level.getBlockState(pos).getBlock() instanceof com.senne.imttech.lan.NetworkConnectable
                            && !(blockEntity instanceof SecurityCoreBlockEntity)) {
                        networked.add(pos.immutable());
                    }
                }
            }
            check(core != null, "Geen kern in de bunker");
            int available = com.senne.imttech.energy.PowerGrid.available(level, core.getBlockPos());
            var stats = com.senne.imttech.logic.LogicServer.stats(level, core);
            report.append("kern ").append(core.getBlockPos().toShortString()).append(" systeem ").append(core.hasSystem())
                    .append(" eigenaar '").append(core.ownerName()).append("' online ").append(core.isOnline())
                    .append(" | stroom ").append(available).append(" (kern kost ")
                    .append((int) com.senne.imttech.config.ImtConfig.Power.SECURITY_CORE_UPKEEP).append(")")
                    .append(" | server: racks ").append(stats.racks()).append(" cpu ").append(stats.cpus()).append(" gpu ")
                    .append(stats.gpus()).append(" ram ").append(stats.ram()).append(" ssd ").append(stats.ssd())
                    .append(" probleem ").append(stats.problem());
            if (!core.hasSystem()) {
                problems.add("de kern heeft geen systeem");
            }
            // Jouw wens (5 december): de eigenaar heet altijd zoiets als "DLA-4821" (maar het blijft een kern van niemand).
            if (!core.ownerName().matches("DLA-[0-9]{4}") || core.ownerId() != null || !core.hostname().equals(
                    com.senne.imttech.security.os.SystemDefaults.hostFor(core.ownerName()))) {
                problems.add("eigenaar '" + core.ownerName() + "' (" + core.ownerId() + "), host " + core.hostname());
            }
            if (!core.isOnline()) {
                problems.add("de kern heeft geen stroom (" + available + ")");
            }
            if (stats.problem() != null) {
                problems.add("server: " + stats.problem());
            }
            for (BlockPos rack : racks) {
                boolean on = level.getBlockState(rack).getValue(com.senne.imttech.logic.ServerRackBlock.ONLINE);
                if (!on) {
                    problems.add("rack uit op " + rack.toShortString() + " (stroom daar "
                            + com.senne.imttech.energy.PowerGrid.available(level, rack) + ")");
                }
            }
            for (BlockPos device : networked) {
                SecurityCoreBlockEntity own = com.senne.imttech.security.SecurityCores.deviceCore(level, device);
                if (own != core) {
                    String name = level.getBlockEntity(device) instanceof com.senne.imttech.lan.NamedDevice named ? named.name() : "";
                    problems.add("niet aan de kern: " + level.getBlockState(device).getBlock().getName().getString() + " '" + name
                            + "' op " + device.toShortString() + " (kamer " + roomAt(placed, sizeOf, device) + ")");
                }
            }
            ImtTech.LOGGER.info("[test] hele bunker: {} | {} apparaten, {} racks | {} problemen: {}", report, networked.size(),
                    racks.size(), problems.size(), problems);
            check(problems.isEmpty(), "De bunker draait niet op zichzelf: " + problems + " || " + report);
            helper.succeed();
        });
    }

    /** In welke kamer van de bunker dit blok ligt (voor de meldingen). */
    private static String roomAt(List<SpinePlan.Placed> placed, Function<String, Vec3i> sizeOf, BlockPos pos) {
        for (SpinePlan.Placed piece : placed) {
            if (piece.box(sizeOf.apply(piece.room())).isInside(pos)) {
                return piece.room() + " " + pos.subtract(piece.pos()).toShortString();
            }
        }
        return "?";
    }

    @GameTest(template = "dla_bunker/core", timeoutTicks = 300, batch = "dla_bunker_net")
    public static void dla_bunker_core_room_runs_its_blueprint(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Een test zet zijn structuur één blok boven zijn hoek neer: plek (x, y, z) in het bestand = (x, y + 1, z) hier.
        // Geen robot, drone of torentjes in deze test (die zouden de testspeler aanvallen).
        for (BlockPos pos : List.of(new BlockPos(1, 2, 11), new BlockPos(9, 2, 11), new BlockPos(2, 2, 9), new BlockPos(8, 2, 9))) {
            helper.setBlock(pos, Blocks.AIR);
        }
        BlockPos corePos = new BlockPos(5, 2, 11);
        check(helper.getBlockEntity(corePos) instanceof SecurityCoreBlockEntity, "Geen kern in de kernkamer");
        SecurityCoreBlockEntity core = (SecurityCoreBlockEntity) helper.getBlockEntity(corePos);
        // Stroom onder de kern en een server op het netwerk (de PoE-lijn naar het dock loopt langs x 1).
        ImtTechGameTests.powerTurret(helper, corePos.below());
        ((com.senne.imttech.station.ChargerBlockEntity) helper.getBlockEntity(corePos.below())).fill(50_000);
        BlockPos rack = new BlockPos(2, 2, 11);
        ImtTechGameTests.placeServer(helper, rack, core);
        ((com.senne.imttech.station.ChargerBlockEntity) helper.getBlockEntity(rack.below())).fill(50_000);
        ServerPlayer player = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(7, 2, 4), "bunker-visitor");
        BlockPos reader = new BlockPos(4, 3, 2);
        BlockPos gate = new BlockPos(3, 2, 1);
        int[] number = {0, 0};
        long[] swiped = {-1, -1};
        helper.onEachTick(() -> {
            if (!core.hasSystem() || core.logic().program("Core") == null) {
                return;
            }
            if (number[0] == 0) {
                LogicStore store = core.logic();
                check(store.program("Bunker") != null && store.program("Wing") != null && store.program("Rooms") != null,
                        "De programma's uit de blauwdruk ontbreken: " + store.programs().stream().map(p -> p.name()).toList());
                check(store.program("Generator room") == null, "Het programma van de toren staat op de kern van de bunker");
                check(store.hasGroup("officer") && store.hasGroup("wing") && store.hasGroup("staff"), "De keycardgroepen ontbreken");
                LogicStore.Card officer = store.issue("Officer pass", 5, "DLA", "officer");
                LogicStore.Card storage = store.issue("Storage pass", 2, "DLA", "storage");
                check(officer != null && storage != null, "Kon geen kaarten maken");
                number[0] = officer.number();
                number[1] = storage.number();
                ImtTechGameTests.startServer(helper, rack, core);
                // De kern werkt zijn netwerkboek en telefoonboek elke vijf seconden bij; een test wacht daar niet op.
                com.senne.imttech.security.net.Networks.reconcile(level, core);
                com.senne.imttech.logic.LogicDevices.refresh(level, core);
                return;
            }
            long now = helper.getTick();
            if (swiped[0] < 0) {
                // Welke apparaten het telefoonboek van de kern wel kent (voor de melding als er één ontbreekt).
                StringBuilder known = new StringBuilder();
                for (String name : List.of("Core gate", "Core exit", "Core camera", "Core speaker")) {
                    if (!core.logic().devices(name).isEmpty()) {
                        known.append('[').append(name).append("] ");
                    }
                }
                if (core.logic().devices("Core gate").isEmpty()) {
                    BlockPos coreAbs = helper.absolutePos(corePos);
                    var devices = com.senne.imttech.lan.LanGrid.devicesOf(level, coreAbs);
                    int cables = 0;
                    for (BlockPos p : BlockPos.betweenClosed(coreAbs.offset(-6, -2, -10), coreAbs.offset(6, 6, 6))) {
                        if (com.senne.imttech.energy.Cables.has(com.senne.imttech.energy.CableKind.POE, level, p)) {
                            cables++;
                        }
                    }
                    BlockPos gateAbs = helper.absolutePos(gate);
                    throw new GameTestAssertException("Het apparaat 'Core gate' staat niet in het netwerk van de kern. Wel bekend: "
                            + known + "| PoE-cellen rond de kern: " + cables + " | apparaten op de kabel: " + devices.size()
                            + " | poort op de kabel: " + devices.contains(gateAbs) + " | kern van de poort: "
                            + com.senne.imttech.lan.LanGrid.coreOf(level, gateAbs) + " | systeem: " + core.systemId()
                            + " | LanGrid nodig: " + com.senne.imttech.lan.LanGrid.required());
                }
                swiped[0] = now;
                LogicEvents.keycard(level, helper.absolutePos(reader), player, KeycardData.forCore(core, number[0], 5, "Officer pass"));
                return;
            }
            if (swiped[1] < 0) {
                // Eerst moet de poort open gaan voor de officier.
                if (!helper.getBlockState(gate).getValue(LaserEmitterBlock.SWITCHED_ON)) {
                    swiped[1] = now;
                }
                check(now - swiped[0] < 120, "De officierskaart opende de poort niet. Laatste regel: " + lastLog(core));
                return;
            }
            if (now == swiped[1] + 100) {
                // Na Open(): drie seconden later weer dicht.
                check(helper.getBlockState(gate).getValue(LaserEmitterBlock.SWITCHED_ON), "De poort ging niet weer dicht");
                LogicEvents.keycard(level, helper.absolutePos(reader), player, KeycardData.forCore(core, number[1], 2, "Storage pass"));
            }
            if (now > swiped[1] + 100 && core.log().entries().stream().anyMatch(e -> e.text().contains("Lockdown"))) {
                check(helper.getBlockState(gate).getValue(LaserEmitterBlock.SWITCHED_ON), "De poort ging open voor een kaart van de opslag");
                check(core.log().entries().stream().anyMatch(e -> e.text().contains("Intruder at the core room")),
                        "Geen indringer in het logboek");
                helper.succeed();
            }
        });
    }

    /**
     * Hoofdstuk 172/174: wie het wachtwoord van een computer raadde (laptop) of hem kraakte (Bypass Kit), mag er een tijd op,
     * zonder vertrouwd te zijn; daarna niet meer.
     */
    @GameTest(template = "empty", timeoutTicks = 40, batch = "rooms")
    public static void cracked_computer_lets_the_hacker_in_for_a_while(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(2, 2, 2), "pc-owner");
        ServerPlayer hacker = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(4, 2, 2), "pc-hacker");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, new BlockPos(1, 2, 1), owner);
        helper.setBlock(new BlockPos(6, 2, 1), ModBlocks.COMPUTER.get());
        var computer = (com.senne.imttech.computer.ComputerBlockEntity) helper.getBlockEntity(new BlockPos(6, 2, 1));
        check(com.senne.imttech.computer.Computers.mayEnter(hacker, core, computer) != null, "Een vreemde mocht meteen op de pc");
        long now = level.getGameTime();
        computer.grantHack(hacker.getUUID(), now + 100);
        check(com.senne.imttech.computer.Computers.mayEnter(hacker, core, computer) == null, "De hacker mocht na het kraken niet op de pc");
        check(!computer.isHackedBy(owner.getUUID(), now), "Iemand anders kreeg de toegang van de hacker");
        check(!computer.isHackedBy(hacker.getUUID(), now + 101), "De toegang bleef na de tijd");
        helper.setBlock(new BlockPos(1, 2, 1), Blocks.AIR);
        helper.succeed();
    }

    private static String lastLog(SecurityCoreBlockEntity core) {
        var entries = core.log().entries();
        return entries.isEmpty() ? "" : entries.getLast().type() + ": " + entries.getLast().text();
    }
}
