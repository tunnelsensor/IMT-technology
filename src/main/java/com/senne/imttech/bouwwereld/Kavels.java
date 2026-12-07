package com.senne.imttech.bouwwereld;

import com.senne.imttech.ImtTech;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/**
 * De kavels van de bouwwereld: welke kamer waar staat. Bewaard in de wereld zelf (data/imttech_bouwwereld.dat), zodat
 * de kamers op hun plek blijven, ook als er later kamers bij komen.
 *
 * <p>Elk gebouw krijgt een straat (van west naar oost), de straten liggen achter elkaar naar het zuiden. Elke kamer
 * staat op de grond, met een bordje ervoor en een rand van grijs beton eromheen (die rand en het bordje horen niet bij
 * de kamer: alleen wat binnen de rand staat, gaat mee in het bestand).
 */
public final class Kavels extends SavedData {
    /** Ruimte tussen twee kamers in een straat. */
    private static final int GAP = 8;
    /** Ruimte tussen twee straten. */
    private static final int STREET_GAP = 24;
    private static final String NAME = "imttech_bouwwereld";

    /** Eén kavel: de naam van de kamer (zoals het bestand: "tower/lobby"), de hoek onderaan noordwest, en de maat. */
    public record Kavel(String name, BlockPos origin, Vec3i size) {
        public String building() {
            int slash = name.indexOf('/');
            return slash < 0 ? name : name.substring(0, slash);
        }

        public BoundingBox box() {
            return BoundingBox.fromCorners(origin, origin.offset(size).offset(-1, -1, -1));
        }

        /** Waar je staat als je naar deze kamer gaat: voor het bordje, kijkend naar de kamer. */
        public BlockPos front() {
            return origin.offset(size.getX() / 2, 0, -4);
        }
    }

    private final Map<String, Kavel> kavels = new LinkedHashMap<>();
    /** De hoogte van de grond (het eerste luchtblok boven het gras). */
    private int groundY = Integer.MIN_VALUE;

    public static Kavels get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Kavels::new, Kavels::load), NAME);
    }

    public List<Kavel> all() {
        return new ArrayList<>(kavels.values());
    }

    public @Nullable Kavel get(String name) {
        return kavels.get(name);
    }

    /** De kavel waar dit blok in staat, of null. */
    public @Nullable Kavel at(BlockPos pos) {
        for (Kavel kavel : kavels.values()) {
            if (kavel.box().isInside(pos)) {
                return kavel;
            }
        }
        return null;
    }

    /** Waar je de eerste keer staat: vooraan, bij het begin van de eerste straat. */
    public BlockPos start() {
        return new BlockPos(0, groundY == Integer.MIN_VALUE ? 0 : groundY, -6);
    }

    public int groundY() {
        return groundY;
    }

    /** Na {@code /bw reset}: een kamer kan groter of kleiner geworden zijn. */
    public void resize(String name, Vec3i size) {
        Kavel old = kavels.get(name);
        if (old != null && !old.size().equals(size)) {
            kavels.put(name, new Kavel(name, old.origin(), size));
            setDirty();
        }
    }

    /**
     * Zet elke kamer uit de bestanden die nog geen kavel heeft op een nieuwe kavel neer (de eerste keer: allemaal).
     * Geeft het aantal nieuwe kamers terug.
     */
    public static int layOut(ServerLevel level) {
        Kavels kavels = get(level);
        if (kavels.groundY == Integer.MIN_VALUE) {
            kavels.groundY = level.getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0);
            kavels.setDirty();
        }
        int added = 0;
        for (Map.Entry<String, List<String>> building : KamerBestand.catalog().entrySet()) {
            for (String room : building.getValue()) {
                if (kavels.kavels.containsKey(room)) {
                    continue;
                }
                CompoundTag tag = KamerBestand.read(room);
                if (tag == null) {
                    continue;
                }
                Vec3i size = KamerBestand.sizeOf(tag);
                BlockPos origin = kavels.nextPlot(building.getKey(), size);
                Kavel kavel = new Kavel(room, origin, size);
                kavels.kavels.put(room, kavel);
                kavels.setDirty();
                KamerBestand.place(level, tag, origin);
                markPlot(level, kavel);
                added++;
                ImtTech.LOGGER.info("[bouwwereld] {} op {} ({}x{}x{})", room, origin.toShortString(), size.getX(), size.getY(),
                        size.getZ());
            }
        }
        return added;
    }

    /**
     * Hoofdstuk 165b: de kavels van gebouwen die niet meer in de bouwwereld staan (de oude bunker, zie KamerBestand.RETIRED)
     * weghalen: de kamer, de rand en het bordje, en het gras terug. Hun bestanden blijven. Geeft hoeveel kavels weg zijn.
     */
    public static int retire(ServerLevel level) {
        Kavels kavels = get(level);
        int removed = 0;
        for (Kavel kavel : kavels.all()) {
            if (!KamerBestand.RETIRED.contains(kavel.building())) {
                continue;
            }
            // Eerst een reservekopie van wat er nu staat (ook als je er zelf iets in veranderd hebt).
            try {
                KamerBestand.backup(kavel.name(), KamerBestand.capture(level, kavel.origin(), kavel.size(), KamerBestand.read(kavel.name())));
            } catch (java.io.IOException e) {
                ImtTech.LOGGER.error("[bouwwereld] reservekopie van {} mislukt; het kavel blijft staan", kavel.name(), e);
                continue;
            }
            clearPlot(level, kavel);
            kavels.kavels.remove(kavel.name());
            removed++;
        }
        if (removed > 0) {
            kavels.setDirty();
            ImtTech.LOGGER.info("[bouwwereld] {} kavels van oude gebouwen weggehaald", removed);
        }
        return removed;
    }

    /** Een kavel helemaal weg: de kamer, de rand (1 rondom, een laag lager) en het bordje (2 voor de kamer), en het gras terug. */
    private static void clearPlot(ServerLevel level, Kavel kavel) {
        BoundingBox box = kavel.box();
        BoundingBox area = new BoundingBox(box.minX() - 1, box.minY(), box.minZ() - 3, box.maxX() + 1, box.maxY(), box.maxZ() + 1);
        KamerBestand.clear(level, area);
        for (int x = area.minX(); x <= area.maxX(); x++) {
            for (int z = area.minZ(); z <= area.maxZ(); z++) {
                level.setBlock(new BlockPos(x, box.minY() - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
        }
    }

    /**
     * {@code /bw resize}: een kamer groter of kleiner maken (jouw wens van 3 december: "kamers groter/kleiner"). Ze verhuist
     * naar het eind van de straat van haar gebouw (daar is altijd plek), met alles wat er nu in staat op dezelfde plek vanaf
     * de hoek; wat er bij komt is leeg (structure void), wat buiten de nieuwe maat valt is weg. Eerst een reservekopie. Het
     * bestand verandert pas bij {@code /bw save}.
     */
    public static Kavel resizeRoom(ServerLevel level, String name, Vec3i size) throws java.io.IOException {
        Kavels kavels = get(level);
        Kavel old = kavels.kavels.get(name);
        if (old == null) {
            throw new java.io.IOException("no room " + name);
        }
        CompoundTag now = KamerBestand.capture(level, old.origin(), old.size(), KamerBestand.read(name));
        KamerBestand.backup(name, now);
        clearPlot(level, old);
        kavels.kavels.remove(name);
        BlockPos origin = kavels.nextPlot(old.building(), size);
        Kavel moved = new Kavel(name, origin, size);
        kavels.kavels.put(name, moved);
        kavels.setDirty();
        KamerBestand.place(level, KamerBestand.empty(size), origin);
        KamerBestand.place(level, now, origin);
        // Kleiner gemaakt: wat nu buiten de kamer staat weer weg (per kant waar ze kleiner werd).
        Vec3i was = old.size();
        int far = Math.max(was.getX(), size.getX()) - 1;
        int high = Math.max(was.getY(), size.getY()) - 1;
        int deep = Math.max(was.getZ(), size.getZ()) - 1;
        if (was.getX() > size.getX()) {
            KamerBestand.clear(level, BoundingBox.fromCorners(origin.offset(size.getX(), 0, 0), origin.offset(far, high, deep)));
        }
        if (was.getY() > size.getY()) {
            KamerBestand.clear(level, BoundingBox.fromCorners(origin.offset(0, size.getY(), 0), origin.offset(far, high, deep)));
        }
        if (was.getZ() > size.getZ()) {
            KamerBestand.clear(level, BoundingBox.fromCorners(origin.offset(0, 0, size.getZ()), origin.offset(far, high, deep)));
        }
        markPlot(level, moved);
        return moved;
    }

    /**
     * Hoofdstuk 165a stap 6 ({@code /bw new}): een nieuwe, lege kamer van deze maat, achteraan de straat van haar gebouw. Leeg
     * betekent: overal structure void (in het bestand staat dan niets, dus in het echte spel blijft daar het gesteente). Het
     * bestand wordt meteen geschreven, zodat de kamer in {@code /bw list} staat.
     */
    public static Kavel newRoom(ServerLevel level, String name, Vec3i size) throws java.io.IOException {
        Kavels kavels = get(level);
        String building = name.contains("/") ? name.substring(0, name.indexOf('/')) : name;
        BlockPos origin = kavels.nextPlot(building, size);
        Kavel kavel = new Kavel(name, origin, size);
        CompoundTag tag = KamerBestand.empty(size);
        KamerBestand.write(name, tag);
        kavels.kavels.put(name, kavel);
        kavels.setDirty();
        KamerBestand.place(level, tag, origin);
        markPlot(level, kavel);
        return kavel;
    }

    /** De plek voor een nieuwe kamer van dit gebouw: achteraan zijn straat, of een nieuwe straat. */
    private BlockPos nextPlot(String building, Vec3i size) {
        int streetZ = Integer.MIN_VALUE;
        int nextX = 0;
        int endZ = 0;
        for (Kavel kavel : kavels.values()) {
            endZ = Math.max(endZ, kavel.origin().getZ() + kavel.size().getZ() + STREET_GAP);
            if (kavel.building().equals(building)) {
                streetZ = kavel.origin().getZ();
                nextX = Math.max(nextX, kavel.origin().getX() + kavel.size().getX() + GAP);
            }
        }
        if (streetZ == Integer.MIN_VALUE) {
            streetZ = kavels.isEmpty() ? 0 : endZ;
            nextX = 0;
        }
        return new BlockPos(nextX, groundY, streetZ);
    }

    /** Het bordje voor de kamer en de rand van grijs beton eromheen (net buiten de kamer, in de grond). */
    static void markPlot(ServerLevel level, Kavel kavel) {
        BlockPos o = kavel.origin();
        Vec3i s = kavel.size();
        int y = o.getY() - 1;
        for (int x = o.getX() - 1; x <= o.getX() + s.getX(); x++) {
            for (int z = o.getZ() - 1; z <= o.getZ() + s.getZ(); z++) {
                boolean edge = x == o.getX() - 1 || x == o.getX() + s.getX() || z == o.getZ() - 1 || z == o.getZ() + s.getZ();
                if (edge) {
                    level.setBlock(new BlockPos(x, y, z), Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState(), 2);
                }
            }
        }
        BlockPos sign = o.offset(Math.min(2, s.getX() - 1), 0, -2);
        level.setBlock(sign, Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 8), 2);
        if (level.getBlockEntity(sign) instanceof SignBlockEntity entity) {
            String building = kavel.building().toUpperCase(java.util.Locale.ROOT);
            String room = kavel.name().contains("/") ? kavel.name().substring(kavel.name().indexOf('/') + 1) : "(one piece)";
            SignText text = new SignText()
                    .setMessage(0, Component.literal(building))
                    .setMessage(1, Component.literal(room))
                    .setMessage(3, Component.literal(s.getX() + "x" + s.getY() + "x" + s.getZ()));
            entity.setText(text, true);
            entity.setWaxed(true);
            entity.setChanged();
            level.sendBlockUpdated(sign, entity.getBlockState(), entity.getBlockState(), 3);
        }
    }

    // ---------------------------------------------------------------- bewaren

    private static Kavels load(CompoundTag tag, HolderLookup.Provider registries) {
        Kavels kavels = new Kavels();
        kavels.groundY = tag.contains("GroundY") ? tag.getInt("GroundY") : Integer.MIN_VALUE;
        ListTag list = tag.getList("Kavels", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            int[] o = entry.getIntArray("Origin");
            int[] s = entry.getIntArray("Size");
            if (o.length == 3 && s.length == 3) {
                String name = entry.getString("Name");
                kavels.kavels.put(name, new Kavel(name, new BlockPos(o[0], o[1], o[2]), new Vec3i(s[0], s[1], s[2])));
            }
        }
        int[] t = tag.getIntArray("TestBox");
        if (t.length == 6) {
            kavels.testBox = new BoundingBox(t[0], t[1], t[2], t[3], t[4], t[5]);
        }
        return kavels;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (groundY != Integer.MIN_VALUE) {
            tag.putInt("GroundY", groundY);
        }
        ListTag list = new ListTag();
        for (Kavel kavel : kavels.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putString("Name", kavel.name());
            entry.putIntArray("Origin", new int[] {kavel.origin().getX(), kavel.origin().getY(), kavel.origin().getZ()});
            entry.putIntArray("Size", new int[] {kavel.size().getX(), kavel.size().getY(), kavel.size().getZ()});
            list.add(entry);
        }
        tag.put("Kavels", list);
        if (testBox != null) {
            tag.putIntArray("TestBox", new int[] {testBox.minX(), testBox.minY(), testBox.minZ(), testBox.maxX(), testBox.maxY(),
                    testBox.maxZ()});
        }
        return tag;
    }

    // ---------------------------------------------------------------- de testplek

    /** De laatste testopbouw (zie TestGebouw), om op te ruimen. */
    private @Nullable BoundingBox testBox;

    public @Nullable BoundingBox testBox() {
        return testBox;
    }

    public void setTestBox(@Nullable BoundingBox box) {
        testBox = box;
        setDirty();
    }
}
