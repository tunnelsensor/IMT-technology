package com.senne.imttech.bouwwereld;

import com.senne.imttech.ImtTech;
import com.senne.imttech.energy.CableKind;
import com.senne.imttech.energy.Cables;
import com.senne.imttech.structures.BunkerLayout;
import com.senne.imttech.structures.TowerLayout;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * Een kamer als bestand (een .nbt-structuur in src/main/resources/data/imttech/structure/) en als stuk wereld: lezen,
 * neerzetten, uit de wereld halen en terugschrijven.
 *
 * <p>Twee dingen die een gewone structure block niet doet:
 * <ul>
 *   <li><b>Kabels</b> liggen niet als blok in de wereld maar in een lijst per chunk (zie energy/Cables). In het bestand
 *   is elke kabelplek een onzichtbare "marker" met een labeltje per soort (stroom, netwerk, PoE; zie CableKind.marker),
 *   zoals tools/generate_structure.py ze schreef. Bij het neerzetten worden de markers weer kabels, bij het opslaan
 *   worden de kabels weer markers.</li>
 *   <li><b>Eigenaars eruit</b>: wat jij in de bouwwereld neerzet, is van jou (een lezer, een torentje, een relais...).
 *   In het bestand mag dat niet: dan zou elk gebouw in elke wereld van jou zijn. Dus gaan "Owner", "OwnerName" en
 *   andere verwijzingen naar spelers of wezens eruit, en een kern gaat terug naar "van niemand" (DLA's systeem; wat
 *   je op de kern programmeert, gaat in stap 3 mee).</li>
 * </ul>
 */
public final class KamerBestand {
    private KamerBestand() {}

    /** De oude gebouwen uit één stuk (tests en showcase gebruiken ze nog) en het lege bestand: geen kavel. */
    private static final Set<String> NOT_A_ROOM = Set.of("dla_tower", "dla_classic_bunker", "empty");

    /**
     * Gebouwen die niet meer in nieuwe stukken wereld komen (hoofdstuk 165b: de oude bunker, opgevolgd door dla_bunker). Hun
     * bestanden blijven (voor werelden waar zo'n gebouw half staat), maar in de bouwwereld staan ze niet meer.
     */
    public static final Set<String> RETIRED = Set.of("bunker");

    /** Sleutels in de gegevens van een blok die naar een speler of wezen in een bepaalde wereld wijzen. */
    private static final Set<String> PERSONAL_KEYS = Set.of("Owner", "OwnerName", "Bot", "Robot", "Network", "SdCardBy",
            "Hacker", "BloodId", "Trigger", "OrderedBy", "FlyTo", "ListedFor", "author");

    /**
     * Sleutels van onze blokken die tijdens het spelen vanzelf veranderen (opgeslagen stroom, temperatuur, waar een
     * machine mee bezig is). In de bouwwereld lopen de generatoren gewoon; dat hoort niet in het bestand.
     */
    private static final Set<String> RUNTIME_KEYS = Set.of("Energy", "energy", "TotalProduced", "BurnTicks", "Temp", "Status",
            "Progress", "Phase", "Doomed", "Beams", "UnstableAt", "Spent", "Job", "JobPiece", "Powered",
            // Hoofdstuk 165a stap 3: wat de Bypass Kit en het spelen achterlaten (doorgeknipte draden, een gekraakte lezer, een
            // brandend serverrek) en wat een relay emitter zelf weer opzoekt (zijn doelen met vaste plekken, of hij mag).
            "Cut", "LockedUntil", "Tamper", "BurnUntil", "FireTicks", "Targets", "Allowed",
            // Hoofdstuk 165b: het IP van een computer of router uit de bouwwereld (in elk gebouw krijgt hij een eigen IP).
            "Ip");

    /** Blokken die het spel zelf maakt zolang er stroom is (een laserwand, de platen van een laserbrug): in het bestand lucht. */
    private static final Set<String> MADE_BY_POWER = Set.of("imttech:laser_wall", "imttech:laser_bridge_plate");

    // ---------------------------------------------------------------- welke kamers er zijn

    /**
     * Alle kamers uit de bestanden, per gebouw, in de volgorde van de straat: eerst de toren en de bunker (met de vaste
     * kamers voorop en achteraan, zoals ze gestapeld worden), dan de rest op naam. Een gebouw uit één stuk (het End Lab,
     * het satellietwrak) is één kamer met dezelfde naam.
     */
    public static Map<String, List<String>> catalog() {
        Map<String, List<String>> result = new TreeMap<>(Comparator.comparingInt(KamerBestand::buildingRank)
                .thenComparing(Comparator.naturalOrder()));
        Path root = Bouwwereld.source();
        if (!Files.isDirectory(root)) {
            ImtTech.LOGGER.warn("[bouwwereld] map met bestanden niet gevonden: {}", root.toAbsolutePath());
            return result;
        }
        try (Stream<Path> files = Files.walk(root)) {
            files.filter(path -> path.toString().endsWith(".nbt")).forEach(path -> {
                String name = root.relativize(path).toString().replace('\\', '/');
                name = name.substring(0, name.length() - ".nbt".length());
                if (NOT_A_ROOM.contains(name)) {
                    return;
                }
                String building = name.contains("/") ? name.substring(0, name.indexOf('/')) : name;
                if (RETIRED.contains(building)) {
                    return;
                }
                result.computeIfAbsent(building, b -> new ArrayList<>()).add(name);
            });
        } catch (IOException e) {
            ImtTech.LOGGER.warn("[bouwwereld] kan de bestanden niet lezen", e);
        }
        Map<String, List<String>> ordered = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> entry : result.entrySet()) {
            List<String> rooms = entry.getValue();
            rooms.sort(Comparator.comparingInt((String room) -> roomRank(entry.getKey(), room)).thenComparing(Comparator.naturalOrder()));
            ordered.put(entry.getKey(), rooms);
        }
        return ordered;
    }

    private static int buildingRank(String building) {
        return switch (building) {
            case "dla_tower" -> 0;
            case "bunker", "dla_bunker" -> 1;
            default -> 2;
        };
    }

    /** De vaste kamers voorop (lobby, ingang), dan de verplichte, dan de rest, en het dak of de kluis achteraan. */
    private static int roomRank(String building, String name) {
        String room = name.substring(name.indexOf('/') + 1);
        // Hoofdstuk 165a stap 6: een gebouw met regels (building.json) in de volgorde waarin je zijn kamers tegenkomt.
        com.senne.imttech.structures.BuildingRules rules = com.senne.imttech.structures.BuildingRules.get(building);
        if (rules != null && rules.stack.equals("spine")) {
            return rules.rank(room);
        }
        if (building.equals("dla_tower")) {
            if (room.equals(TowerLayout.LOBBY)) {
                return 0;
            }
            if (room.equals(TowerLayout.SECURITY) || room.equals(TowerLayout.POWER)) {
                return 1;
            }
            return room.equals(TowerLayout.TOP) ? 3 : 2;
        }
        if (building.equals("bunker")) {
            if (room.equals(BunkerLayout.ENTRANCE)) {
                return 0;
            }
            if (room.equals(BunkerLayout.REACTOR)) {
                return 1;
            }
            return room.equals(BunkerLayout.VAULT) ? 3 : 2;
        }
        return 2;
    }

    public static Path file(String name) {
        return Bouwwereld.source().resolve(name + ".nbt");
    }

    // ---------------------------------------------------------------- lezen en schrijven

    public static @Nullable CompoundTag read(String name) {
        Path path = file(name);
        if (!Files.exists(path)) {
            return null;
        }
        try {
            return NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap());
        } catch (IOException e) {
            ImtTech.LOGGER.warn("[bouwwereld] kan {} niet lezen", path, e);
            return null;
        }
    }

    /** Schrijft de kamer terug; het oude bestand gaat eerst naar bouwwereld-backups/(datum)/ in run-bouwwereld. */
    public static void write(String name, CompoundTag tag) throws IOException {
        Path path = file(name);
        if (Files.exists(path)) {
            String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
            Path backup = Bouwwereld.backups().resolve(stamp).resolve(name + ".nbt");
            Files.createDirectories(backup.getParent());
            Files.copy(path, backup);
        }
        Files.createDirectories(path.getParent());
        NbtIo.writeCompressed(tag, path);
    }

    /** Een lege kamer van deze maat (geen blokken: op het kavel overal structure void), voor {@code /bw new}. */
    public static CompoundTag empty(Vec3i size) {
        CompoundTag tag = new CompoundTag();
        tag.put("size", ints(size.getX(), size.getY(), size.getZ()));
        tag.put("palette", new ListTag());
        tag.put("blocks", new ListTag());
        tag.put("entities", new ListTag());
        tag.putInt("DataVersion", net.minecraft.SharedConstants.getCurrentVersion().getDataVersion().getVersion());
        return tag;
    }

    /**
     * Zet een kopie van een kamer in de reservekopieën voordat we het kavel weghalen (de oude bunker, zie {@link #RETIRED}): wat
     * er in de bouwwereld stond, gaat niet zomaar verloren. In bouwwereld-backups/(datum)/weggehaald/.
     */
    public static void backup(String name, CompoundTag tag) throws IOException {
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
        Path backup = Bouwwereld.backups().resolve(stamp).resolve("weggehaald").resolve(name + ".nbt");
        Files.createDirectories(backup.getParent());
        NbtIo.writeCompressed(tag, backup);
    }

    public static Vec3i sizeOf(CompoundTag tag) {
        ListTag size = tag.getList("size", Tag.TAG_INT);
        return new Vec3i(size.getInt(0), size.getInt(1), size.getInt(2));
    }

    public static StructureTemplate template(ServerLevel level, CompoundTag tag) {
        return level.getStructureManager().readStructure(tag);
    }

    // ---------------------------------------------------------------- neerzetten

    /**
     * Zet een kamer neer met haar noordwesthoek onderaan op {@code origin}, niet gedraaid. De markeringen van soldaten
     * en bewakers (structure blocks in DATA-modus) blijven staan, zodat je ze kunt bewerken; de kabelmarkers worden
     * kabels.
     */
    public static void place(ServerLevel level, CompoundTag tag, BlockPos origin) {
        StructureTemplate template = template(level, tag);
        // Precies zoals het bestand, zonder dat blokken naar hun buren kijken: een banner aan de muur van de vorige zaal of
        // een lantaarn op de vloer van de verdieping eronder (de naad tussen twee kamers) zou op een los kavel anders
        // vallen, en dan bij het opslaan weg zijn. De testopbouw (/bw test) doet het wel zoals het echte spel.
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(Rotation.NONE).setMirror(Mirror.NONE)
                .setIgnoreEntities(true).setKnownShape(true);
        template.placeInWorld(level, origin, origin, settings, level.random, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        for (Map.Entry<BlockPos, Set<CableKind>> cable : cablesIn(tag).entrySet()) {
            for (CableKind kind : cable.getValue()) {
                Cables.add(kind, level, origin.offset(cable.getKey()));
            }
        }
        fillVoids(level, tag, origin);
    }

    /**
     * Hoofdstuk 165a stap 3: een plek die niet in het bestand staat, laat in het echte spel het gesteente staan (een kamer in
     * een berg of onder de grond). Op het kavel zetten we daar structure void neer (onzichtbaar, je loopt erdoor): capture
     * slaat die over, zodat de plek ook na {@code /bw save} niet in het bestand komt. Zonder dit werd hij lucht, en groef het
     * gebouw daar een gat in de berg.
     */
    private static void fillVoids(ServerLevel level, CompoundTag tag, BlockPos origin) {
        Set<BlockPos> present = new java.util.HashSet<>();
        ListTag blocks = tag.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < blocks.size(); i++) {
            ListTag pos = blocks.getCompound(i).getList("pos", Tag.TAG_INT);
            present.add(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)));
        }
        Vec3i size = sizeOf(tag);
        for (BlockPos local : BlockPos.betweenClosed(0, 0, 0, size.getX() - 1, size.getY() - 1, size.getZ() - 1)) {
            if (!present.contains(local)) {
                BlockPos world = origin.offset(local);
                if (level.getBlockState(world).isAir()) {
                    level.setBlock(world, Blocks.STRUCTURE_VOID.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
        }
    }

    /** De kabelplekken in een bestand (plek binnen de kamer, welke soorten). */
    public static Map<BlockPos, Set<CableKind>> cablesIn(CompoundTag tag) {
        Map<BlockPos, Set<CableKind>> result = new LinkedHashMap<>();
        ListTag entities = tag.getList("entities", Tag.TAG_COMPOUND);
        for (int i = 0; i < entities.size(); i++) {
            CompoundTag entity = entities.getCompound(i);
            CompoundTag nbt = entity.getCompound("nbt");
            if (!"minecraft:marker".equals(nbt.getString("id"))) {
                continue;
            }
            CompoundTag data = nbt.getCompound("data");
            ListTag pos = entity.getList("blockPos", Tag.TAG_INT);
            BlockPos at = new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2));
            for (CableKind kind : CableKind.values()) {
                if (data.getBoolean(kind.marker())) {
                    result.computeIfAbsent(at, p -> EnumSet.noneOf(CableKind.class)).add(kind);
                }
            }
        }
        return result;
    }

    // ---------------------------------------------------------------- uit de wereld halen

    /**
     * Haalt een stuk wereld op als kamerbestand: alle blokken (ook lucht, zodat een kamer in een berg zijn gangen
     * uitgraaft; structure void slaan we over, zoals een structure block), de kabels als markers, en zonder eigenaars.
     */
    public static CompoundTag capture(ServerLevel level, BlockPos origin, Vec3i size, @Nullable CompoundTag original) {
        StructureTemplate template = new StructureTemplate();
        template.fillFromWorld(level, origin, size, false, Blocks.STRUCTURE_VOID);
        CompoundTag tag = template.save(new CompoundTag());
        ListTag palette = tag.getList("palette", Tag.TAG_COMPOUND);
        cleanPalette(palette);
        Map<BlockPos, String> lootTables = original == null ? Map.of() : lootTables(original);
        ListTag blocks = tag.getList("blocks", Tag.TAG_COMPOUND);
        ListTag kept = new ListTag();
        int air = -1;
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompound(i);
            CompoundTag state = palette.getCompound(block.getInt("state"));
            // Stromend water of lava (niet de bron) en de laserwand van een laserzender die stroom heeft, maakt het spel
            // zelf; in het bestand is daar lucht (anders bleef er in een berg steen staan).
            if (isFlowingFluid(state) || MADE_BY_POWER.contains(state.getString("Name"))) {
                if (air < 0) {
                    air = airIndex(palette);
                }
                block.putInt("state", air);
                block.remove("nbt");
                kept.add(block);
                continue;
            }
            if (block.contains("nbt", Tag.TAG_COMPOUND)) {
                CompoundTag nbt = block.getCompound("nbt");
                ListTag pos = block.getList("pos", Tag.TAG_INT);
                BlockPos local = new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2));
                BlockPos world = origin.offset(local);
                String loot = lootTables.get(local);
                String id = nbt.getString("id");
                // Hoofdstuk 165a stap 3: een kern geeft zijn blauwdruk mee (programma's, groepen, bestanden), zonder wat bij
                // deze ene kern hoort (zie SecurityCoreBlockEntity.saveBlueprint).
                if (id.equals("imttech:security_core")
                        && level.getBlockEntity(world) instanceof com.senne.imttech.security.SecurityCoreBlockEntity core) {
                    core.ensureSystem(level);
                    block.put("nbt", core.saveBlueprint(level));
                    kept.add(block);
                    continue;
                }
                // Een apparaat met een naam in een netwerkboek (een poort, relais of brug in de kamer van de kern) draagt die
                // naam en groep voortaan in zijn blok, zodat ze in elk gebouw terugkomen.
                net.minecraft.world.level.block.state.BlockState live = level.getBlockState(world);
                if (com.senne.imttech.security.net.Networks.isBookDevice(live)) {
                    String[] named = com.senne.imttech.security.net.Networks.bookName(level,
                            com.senne.imttech.security.net.Networks.members(level, world));
                    if (named != null) {
                        CompoundTag data = nbt.getCompound("NeoForgeData");
                        data.putString(com.senne.imttech.security.net.Networks.CARRIED_NAME, named[0]);
                        data.putString(com.senne.imttech.security.net.Networks.CARRIED_GROUP, named[1]);
                        nbt.put("NeoForgeData", data);
                    }
                }
                if (loot != null && loot.startsWith(id + "|") && !nbt.contains("LootTable")) {
                    // Een lootkist die je in de bouwwereld opende, had zijn buit al uitgepakt: de loottabel blijft
                    // (alleen als er nog hetzelfde soort kist staat).
                    nbt = new CompoundTag();
                    nbt.putString("id", id);
                    nbt.putString("LootTable", loot.substring(id.length() + 1));
                    block.put("nbt", nbt);
                }
                if (!clean(nbt) || isDefault(level, state, nbt)) {
                    block.remove("nbt");
                }
            }
            kept.add(block);
        }
        tag.put("blocks", kept);
        tag.put("entities", cableMarkers(level, origin, size));
        return tag;
    }

    private static boolean isFlowingFluid(CompoundTag state) {
        String name = state.getString("Name");
        return (name.equals("minecraft:water") || name.equals("minecraft:lava"))
                && !"0".equals(state.getCompound("Properties").getString("level"));
    }

    /** Waar het oude bestand een kist met een loottabel had (plek in de kamer, welke tabel). */
    private static Map<BlockPos, String> lootTables(CompoundTag original) {
        Map<BlockPos, String> result = new java.util.HashMap<>();
        ListTag blocks = original.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompound(i);
            CompoundTag nbt = block.getCompound("nbt");
            if (nbt.contains("LootTable", Tag.TAG_STRING)) {
                ListTag pos = block.getList("pos", Tag.TAG_INT);
                result.put(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)),
                        nbt.getString("id") + "|" + nbt.getString("LootTable"));
            }
        }
        return result;
    }

    /**
     * Zijn deze gegevens (na het opschonen) precies die van een nieuw blok? Dan laten we ze weg, zoals de oude
     * Python-bestanden: het blok maakt ze bij het neerzetten zelf. Zo blijven de bestanden klein en zie je in git alleen
     * wat je echt veranderde.
     */
    private static boolean isDefault(ServerLevel level, CompoundTag stateTag, CompoundTag nbt) {
        try {
            net.minecraft.world.level.block.state.BlockState state = net.minecraft.nbt.NbtUtils.readBlockState(
                    level.holderLookup(net.minecraft.core.registries.Registries.BLOCK), stateTag);
            if (!(state.getBlock() instanceof net.minecraft.world.level.block.EntityBlock entityBlock)) {
                return false;
            }
            net.minecraft.world.level.block.entity.BlockEntity fresh = entityBlock.newBlockEntity(BlockPos.ZERO, state);
            if (fresh == null) {
                return false;
            }
            CompoundTag blank = fresh.saveWithId(level.registryAccess());
            clean(blank);
            return blank.equals(nbt);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /**
     * Blokstanden die tijdens het spelen vanzelf veranderen, terug naar "uit": een kern van niemand ("claimed"), een
     * torentje of camera dat online is, een brandende generator, een laserzender die stroom krijgt. Het spel zet ze zelf
     * weer aan zodra er stroom is.
     */
    private static void cleanPalette(ListTag palette) {
        for (int i = 0; i < palette.size(); i++) {
            CompoundTag state = palette.getCompound(i);
            String name = state.getString("Name");
            if (!name.startsWith("imttech:") || !state.contains("Properties", Tag.TAG_COMPOUND)) {
                continue;
            }
            CompoundTag properties = state.getCompound("Properties");
            // Hoofdstuk 165a stap 3: ook het lampje van een lezer of paneel, een speaker die afgaat, een ingedrukte knop en een
            // kaart in een kern of computer.
            for (String key : List.of("claimed", "online", "lit", "sounding", "pressed", "card")) {
                if (properties.contains(key)) {
                    properties.putString(key, "false");
                }
            }
            if (properties.contains("light")) {
                properties.putString("light", "off");
            }
            if ((name.equals("imttech:laser_emitter") || name.equals("imttech:laser_bridge") || name.equals("imttech:relay_emitter"))
                    && properties.contains("powered")) {
                properties.putString("powered", "false");
            }
        }
    }

    /** De plek van "lucht" in de lijst met blokstanden (erbij gezet als hij er nog niet in stond). */
    private static int airIndex(ListTag palette) {
        for (int i = 0; i < palette.size(); i++) {
            if ("minecraft:air".equals(palette.getCompound(i).getString("Name"))) {
                return i;
            }
        }
        CompoundTag air = new CompoundTag();
        air.putString("Name", "minecraft:air");
        palette.add(air);
        return palette.size() - 1;
    }

    /**
     * Haalt de persoonlijke gegevens uit de gegevens van één blok. Geeft false als het blok helemaal geen gegevens mag
     * meenemen (dan maakt het blok bij het neerzetten zijn eigen, nieuwe gegevens, zoals bij de oude Python-bestanden).
     */
    static boolean clean(CompoundTag nbt) {
        String id = nbt.getString("id");
        if (id.equals("imttech:security_core")) {
            // Een kern zonder blauwdruk (capture maakt die uit de kern zelf, zie hierboven) neemt niets mee: zijn netwerknummer,
            // IP, logboek en eigenaar horen bij één wereld.
            return nbt.getBoolean("Blueprint");
        }
        if (id.equals("minecraft:structure_block") && "DATA".equals(nbt.getString("mode"))) {
            // Een markering (soldaat, bewaker, ingang): alleen het woord telt, zoals in de oude bestanden.
            String metadata = nbt.getString("metadata");
            for (String key : new ArrayList<>(nbt.getAllKeys())) {
                nbt.remove(key);
            }
            nbt.putString("id", id);
            nbt.putString("mode", "DATA");
            nbt.putString("metadata", metadata);
            return true;
        }
        for (String key : PERSONAL_KEYS) {
            nbt.remove(key);
        }
        // Het zaadje van een lootkist kiest het spel bij het neerzetten zelf (anders had elke kist dezelfde buit).
        nbt.remove("LootTableSeed");
        if (id.startsWith("imttech:")) {
            for (String key : RUNTIME_KEYS) {
                nbt.remove(key);
            }
        }
        return true;
    }

    /** Alle kabels in dit stuk wereld als markers (zoals cable_markers() in tools/generate_structure.py). */
    private static ListTag cableMarkers(ServerLevel level, BlockPos origin, Vec3i size) {
        BoundingBox box = BoundingBox.fromCorners(origin, origin.offset(size).offset(-1, -1, -1));
        Map<BlockPos, Set<CableKind>> found = new TreeMap<>(Comparator.<BlockPos>comparingInt(p -> p.getY())
                .thenComparingInt(p -> p.getZ()).thenComparingInt(p -> p.getX()));
        forEachCable(level, box, (kind, pos) -> found.computeIfAbsent(pos.subtract(origin).immutable(),
                p -> EnumSet.noneOf(CableKind.class)).add(kind));
        ListTag markers = new ListTag();
        for (Map.Entry<BlockPos, Set<CableKind>> entry : found.entrySet()) {
            BlockPos p = entry.getKey();
            CompoundTag data = new CompoundTag();
            for (CableKind kind : entry.getValue()) {
                data.putInt(kind.marker(), 1);
            }
            CompoundTag nbt = new CompoundTag();
            nbt.putString("id", "minecraft:marker");
            nbt.put("data", data);
            CompoundTag marker = new CompoundTag();
            marker.put("blockPos", ints(p.getX(), p.getY(), p.getZ()));
            marker.put("pos", doubles(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5));
            marker.put("nbt", nbt);
            markers.add(marker);
        }
        return markers;
    }

    private interface CableVisitor {
        void visit(CableKind kind, BlockPos pos);
    }

    private static void forEachCable(ServerLevel level, BoundingBox box, CableVisitor visitor) {
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                LevelChunk chunk = level.getChunk(cx, cz);
                for (CableKind kind : CableKind.values()) {
                    Cables.in(kind, chunk).forEach(pos -> {
                        if (box.isInside(pos)) {
                            visitor.visit(kind, pos.immutable());
                        }
                    });
                }
            }
        }
    }

    private static ListTag ints(int... values) {
        ListTag list = new ListTag();
        for (int value : values) {
            list.add(IntTag.valueOf(value));
        }
        return list;
    }

    private static ListTag doubles(double... values) {
        ListTag list = new ListTag();
        for (double value : values) {
            list.add(DoubleTag.valueOf(value));
        }
        return list;
    }

    // ---------------------------------------------------------------- leegmaken

    /**
     * Maakt een stuk wereld leeg: kisten eerst leeg (anders vallen de spullen eruit), dan alles lucht, de kabels weg, en
     * alle wezens weg behalve spelers (soldaten en robots van een test, gevallen spullen).
     */
    public static void clear(ServerLevel level, BoundingBox box) {
        List<Map.Entry<CableKind, BlockPos>> cables = new ArrayList<>();
        forEachCable(level, box, (kind, pos) -> cables.add(Map.entry(kind, pos)));
        for (Map.Entry<CableKind, BlockPos> cable : cables) {
            Cables.remove(cable.getKey(), level, cable.getValue());
        }
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (level.getBlockEntity(pos) instanceof Container container) {
                container.clearContent();
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (!level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        AABB area = AABB.of(box).inflate(2);
        for (Entity entity : level.getEntities((Entity) null, area, entity -> !(entity instanceof Player))) {
            entity.discard();
        }
    }
}
