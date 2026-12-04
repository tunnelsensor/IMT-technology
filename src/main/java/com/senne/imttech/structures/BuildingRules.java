package com.senne.imttech.structures;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.senne.imttech.ImtTech;
import com.senne.imttech.bouwwereld.Bouwwereld;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.core.Vec3i;
import org.jetbrains.annotations.Nullable;

/**
 * De regels van een gebouw uit kamers (hoofdstuk 165a, stap 6): welke kamers vast zijn, welke erbij moeten, waaruit gekozen
 * wordt, hoeveel er tussen mogen en hoe ze aansluiten. Ze staan in {@code data/imttech/structure/<gebouw>/building.json},
 * naast de kamerbestanden; de maat van elke kamer komt uit haar eigen bestand. Zo kun je in de bouwwereld een kamer groter
 * of kleiner maken, of een kamer toevoegen, zonder Java.
 *
 * <p>Twee soorten:
 * <ul>
 *   <li>{@code "stack": "up"} (de toren): {@code first}, dan {@code middle} (een aantal uit {@code pool}, met elke kamer uit
 *   {@code required} precies één keer), dan {@code last}, op elkaar gestapeld. Een kamer begint {@code hoogte - overlap}
 *   hoger dan de vorige (de vloerplaat wordt gedeeld), of zoveel als bij {@code steps} staat.</li>
 *   <li>{@code "stack": "spine"} (de bunker van Biebia's): een rij kamers achter elkaar (de "ruggengraat"), met per
 *   variant een eigen begin (ondergronds een luik en een lange trap, in de bergen een deur in de rotswand). Een kamer met
 *   {@code slots} heeft links en rechts een plek voor een zijkamer, gekozen uit {@code sides}. Zie {@link SpinePlan}.</li>
 * </ul>
 *
 * <p>Buiten de bouwwereld komen de regels uit de mod zelf (één keer gelezen); in de bouwwereld uit de broncode (elke keer
 * opnieuw), zodat een aanpassing meteen in {@code /bw test} zit.
 */
public final class BuildingRules {
    /** Het bestand met de regels, in de map van het gebouw. */
    public static final String FILE = "building.json";

    private static final Map<String, BuildingRules> CACHE = new ConcurrentHashMap<>();

    public final String building;
    public final String title;
    public final String stack;
    // ---- "up"
    public final String first;
    public final String last;
    public final int minMiddle;
    public final int maxMiddle;
    public final List<String> required;
    public final List<String> pool;
    public final int overlap;
    public final Map<String, Integer> steps;
    // ---- "spine"
    public final Map<String, List<Part>> entrances;
    public final List<Part> spine;

    /**
     * Eén stuk van de ruggengraat: een kamer, hoe vaak ({@code min} tot {@code max}), op welke hoogte je binnenkomt en
     * weggaat ({@code in}, {@code out}: de eerste rij lucht boven de vloer, in de maat van het bestand), waar de zijkamers
     * zitten ({@code slots}: de z van het midden van hun deur) en welke daar komen, en hoe het gesteente eromheen moet
     * ({@code terrain}: "encapsulate" maakt het rondom dicht, "none" laat het zoals het is).
     */
    public record Part(String room, int min, int max, int in, int out, List<Integer> slots, List<String> sideRequired,
                       List<String> sidePool, String terrain) {}

    private BuildingRules(String building, JsonObject json) {
        this.building = building;
        this.title = string(json, "name", building);
        this.stack = string(json, "stack", "up");
        this.first = string(json, "first", "");
        this.last = string(json, "last", "");
        JsonObject middle = json.has("middle") ? json.getAsJsonObject("middle") : new JsonObject();
        int[] count = range(middle, "count", 0, 0);
        this.minMiddle = count[0];
        this.maxMiddle = count[1];
        this.required = strings(middle, "required");
        this.pool = strings(middle, "pool");
        this.overlap = json.has("overlap") ? json.get("overlap").getAsInt() : 1;
        Map<String, Integer> steps = new HashMap<>();
        if (json.has("steps")) {
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("steps").entrySet()) {
                steps.put(entry.getKey(), entry.getValue().getAsInt());
            }
        }
        this.steps = Map.copyOf(steps);
        Map<String, List<Part>> entrances = new LinkedHashMap<>();
        if (json.has("entrances")) {
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("entrances").entrySet()) {
                entrances.put(entry.getKey(), parts(entry.getValue().getAsJsonArray()));
            }
        }
        this.entrances = Collections.unmodifiableMap(entrances);
        this.spine = json.has("spine") ? parts(json.getAsJsonArray("spine")) : List.of();
    }

    // ================================================================ inlezen

    /** De regels van dit gebouw ("tower", "raven_bunker"), of null als het gebouw geen regelbestand heeft. */
    public static @Nullable BuildingRules get(String building) {
        if (Bouwwereld.ENABLED) {
            BuildingRules fresh = readSource(building);
            if (fresh != null) {
                return fresh;
            }
        }
        BuildingRules cached = CACHE.get(building);
        if (cached != null) {
            return cached;
        }
        String path = "/data/" + ImtTech.MODID + "/structure/" + building + "/" + FILE;
        try (InputStream in = BuildingRules.class.getResourceAsStream(path)) {
            if (in == null) {
                return null;
            }
            BuildingRules rules = parse(building, new InputStreamReader(in, StandardCharsets.UTF_8));
            if (rules != null) {
                CACHE.put(building, rules);
            }
            return rules;
        } catch (Exception e) {
            ImtTech.LOGGER.warn("[gebouwen] kan {} niet lezen", path, e);
            return null;
        }
    }

    /** In de bouwwereld: rechtstreeks uit de broncode (zie Bouwwereld.source). */
    private static @Nullable BuildingRules readSource(String building) {
        Path path = Bouwwereld.source().resolve(building).resolve(FILE);
        if (!Files.exists(path)) {
            return null;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return parse(building, reader);
        } catch (Exception e) {
            ImtTech.LOGGER.warn("[gebouwen] kan {} niet lezen", path, e);
            return null;
        }
    }

    private static @Nullable BuildingRules parse(String building, Reader reader) {
        JsonElement element = JsonParser.parseReader(reader);
        return element.isJsonObject() ? new BuildingRules(building, element.getAsJsonObject()) : null;
    }

    private static List<Part> parts(JsonArray array) {
        List<Part> parts = new ArrayList<>();
        for (JsonElement element : array) {
            JsonObject part = element.getAsJsonObject();
            int[] count = range(part, "count", 1, 1);
            List<Integer> slots = new ArrayList<>();
            if (part.has("slots")) {
                for (JsonElement slot : part.getAsJsonArray("slots")) {
                    slots.add(slot.getAsInt());
                }
            }
            JsonObject sides = part.has("sides") ? part.getAsJsonObject("sides") : new JsonObject();
            parts.add(new Part(string(part, "room", ""), count[0], count[1], part.has("in") ? part.get("in").getAsInt() : 1,
                    part.has("out") ? part.get("out").getAsInt() : 1, List.copyOf(slots), strings(sides, "required"),
                    strings(sides, "pool"), string(part, "terrain", "encapsulate")));
        }
        return List.copyOf(parts);
    }

    private static String string(JsonObject json, String key, String fallback) {
        return json.has(key) ? json.get(key).getAsString() : fallback;
    }

    private static List<String> strings(JsonObject json, String key) {
        List<String> result = new ArrayList<>();
        if (json.has(key)) {
            for (JsonElement element : json.getAsJsonArray(key)) {
                result.add(element.getAsString());
            }
        }
        return List.copyOf(result);
    }

    /** [min, max] uit een getal of een lijst van twee. */
    private static int[] range(JsonObject json, String key, int min, int max) {
        if (!json.has(key)) {
            return new int[] {min, max};
        }
        JsonElement element = json.get(key);
        if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            int a = array.get(0).getAsInt();
            int b = array.size() > 1 ? array.get(1).getAsInt() : a;
            return new int[] {Math.min(a, b), Math.max(a, b)};
        }
        int value = element.getAsInt();
        return new int[] {value, value};
    }

    // ================================================================ "up": de toren

    /**
     * Een willekeurige indeling: [first, middle..., last]. In dezelfde volgorde van toevalsgetallen als de toren altijd deed
     * (eerst het aantal, dan schudden, dan de verplichte kamers één voor één op een willekeurige plek), zodat een wereld met
     * hetzelfde zaadje dezelfde torens houdt.
     */
    public List<String> randomStack(Random random) {
        int count = minMiddle + random.nextInt(maxMiddle - minMiddle + 1);
        List<String> shuffled = new ArrayList<>(pool);
        Collections.shuffle(shuffled, random);
        List<String> middle = new ArrayList<>(shuffled.subList(0, Math.max(0, Math.min(shuffled.size(), count - required.size()))));
        for (String room : required) {
            middle.add(random.nextInt(middle.size() + 1), room);
        }
        List<String> layout = new ArrayList<>();
        if (!first.isEmpty()) {
            layout.add(first);
        }
        layout.addAll(middle);
        if (!last.isEmpty()) {
            layout.add(last);
        }
        return layout;
    }

    /** Klopt deze indeling met de regels? (Voor de tests en {@code /bw test}.) */
    public boolean validStack(List<String> layout) {
        int ends = (first.isEmpty() ? 0 : 1) + (last.isEmpty() ? 0 : 1);
        if (layout.size() < minMiddle + ends || layout.size() > maxMiddle + ends) {
            return false;
        }
        if ((!first.isEmpty() && !first.equals(layout.getFirst())) || (!last.isEmpty() && !last.equals(layout.getLast()))) {
            return false;
        }
        List<String> middle = layout.subList(first.isEmpty() ? 0 : 1, layout.size() - (last.isEmpty() ? 0 : 1));
        for (String room : required) {
            if (middle.stream().filter(room::equals).count() != 1) {
                return false;
            }
        }
        return middle.stream().distinct().count() == middle.size()
                && middle.stream().allMatch(room -> required.contains(room) || pool.contains(room));
    }

    /** Hoeveel hoger dan de vorige kamer de volgende begint. */
    public int stepOf(String room, Vec3i size) {
        Integer step = steps.get(room);
        return step != null ? step : size.getY() - overlap;
    }

    /** Hoeveel blokken boven de voet stuk {@code index} begint, met de maten uit de kamerbestanden. */
    public int baseOf(List<String> layout, int index, Function<String, Vec3i> sizeOf) {
        int base = 0;
        for (int i = 0; i < index; i++) {
            base += stepOf(layout.get(i), sizeOf.apply(layout.get(i)));
        }
        return base;
    }

    // ================================================================ alle kamers

    /** Alle kamers die in de regels staan, in de volgorde waarin je ze in het gebouw tegenkomt (voor de straat in de bouwwereld). */
    public List<String> rooms() {
        List<String> rooms = new ArrayList<>();
        java.util.function.Consumer<String> add = room -> {
            if (!room.isEmpty() && !rooms.contains(room)) {
                rooms.add(room);
            }
        };
        add.accept(first);
        required.forEach(add);
        pool.forEach(add);
        add.accept(last);
        for (List<Part> parts : entrances.values()) {
            parts.forEach(part -> add.accept(part.room()));
        }
        for (Part part : spine) {
            add.accept(part.room());
            part.sideRequired().forEach(add);
            part.sidePool().forEach(add);
        }
        return rooms;
    }

    /** De plek van deze kamer in {@link #rooms()} (voor de volgorde van de straat), of een groot getal. */
    public int rank(String room) {
        int index = rooms().indexOf(room);
        return index < 0 ? 1000 : index;
    }

    /** Leeg de opslag (voor de tests die een eigen bestand proberen). */
    public static void clearCache() {
        CACHE.clear();
    }
}
