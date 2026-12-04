package com.senne.imttech.structures;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Function;
import net.minecraft.core.Vec3i;

/**
 * Welke kamers een Biebia's Industries Tower krijgt, en in welke volgorde (hoofdstuk 51, 4 november). Jouw wens: "elke
 * toren is anders"; jouw antwoorden: de lobby, de kluis en het dak liggen vast, de rest is een willekeurige keuze,
 * volgorde en aantal (5 tot 8 verdiepingen), en er mochten een stuk of zes nieuwe kamers bij.
 *
 * <p>Sinds hoofdstuk 165a stap 6 (4 december) staan de regels in {@code data/imttech/structure/tower/building.json} (zie
 * {@link BuildingRules}): welke kamer onderaan en bovenaan komt, welke er altijd bij moeten (security, en sinds hoofdstuk 54
 * power: jouw notitie "zorg dat er altijd 1 generator room sowieso is"), waaruit gekozen wordt en hoeveel. Hoe hoog elke
 * verdieping is, komt uit haar eigen bestand. De getallen hieronder gelden alleen nog als dat bestand ontbreekt.
 */
public final class TowerLayout {
    private TowerLayout() {}

    public static final String BUILDING = "tower";
    public static final String LOBBY = "lobby";
    public static final String TOP = "top";
    public static final String SECURITY = "security";
    public static final String POWER = "power";
    /** De tussenverdiepingen waaruit gekozen wordt (behalve security en power, die er altijd in zitten). */
    public static final List<String> ROOMS = List.of("lab", "archive", "hangar", "living", "gym", "greenhouse", "cinema",
            "pool", "museum", "server_farm");
    public static final int MIN_FLOORS = 5;
    public static final int MAX_FLOORS = 8;

    /** Hoe hoog de stukken zijn, en hoeveel hoger het volgende stuk begint (de vloerplaten overlappen één rij). */
    public static final int LOBBY_HEIGHT = 13;
    public static final int FLOOR_STEP = 11;
    public static final int MIDDLE_HEIGHT = 12;
    public static final int TOP_HEIGHT = 44;

    /** Een willekeurige toren: ["lobby", 5 tot 8 kamers (security en power erbij), "top"]. */
    public static List<String> random(Random random) {
        BuildingRules rules = BuildingRules.get(BUILDING);
        if (rules != null) {
            return rules.randomStack(random);
        }
        int floors = MIN_FLOORS + random.nextInt(MAX_FLOORS - MIN_FLOORS + 1);
        List<String> pool = new ArrayList<>(ROOMS);
        Collections.shuffle(pool, random);
        List<String> middle = new ArrayList<>(pool.subList(0, floors - 2));
        middle.add(random.nextInt(floors - 1), SECURITY);
        middle.add(random.nextInt(floors), POWER);
        List<String> layout = new ArrayList<>();
        layout.add(LOBBY);
        layout.addAll(middle);
        layout.add(TOP);
        return layout;
    }

    /** Hoeveel blokken boven de voet van de toren stuk {@code index} van deze indeling begint (de vaste maten van vroeger). */
    public static int baseOf(int index) {
        return index == 0 ? 0 : FLOOR_STEP * index;
    }

    /**
     * Hetzelfde met de maten uit de kamerbestanden (hoofdstuk 165a stap 6): een verdieping begint "haar hoogte min de
     * gedeelde vloerplaat" boven de vorige, of zoveel als in building.json bij "steps" staat (de lobby).
     */
    public static int baseOf(List<String> layout, int index, Function<String, Vec3i> sizeOf) {
        BuildingRules rules = BuildingRules.get(BUILDING);
        return rules == null ? baseOf(index) : rules.baseOf(layout, index, sizeOf);
    }

    /** Hoe hoog de hele toren is (van het plein tot de antenne). */
    public static int height(List<String> layout) {
        return baseOf(layout.size() - 1) + TOP_HEIGHT;
    }

    /** Klopt deze indeling met de regels hierboven? (Voor de tests.) */
    public static boolean valid(List<String> layout) {
        BuildingRules rules = BuildingRules.get(BUILDING);
        if (rules != null) {
            return rules.validStack(layout);
        }
        if (layout.size() < MIN_FLOORS + 2 || layout.size() > MAX_FLOORS + 2
                || !LOBBY.equals(layout.getFirst()) || !TOP.equals(layout.getLast())) {
            return false;
        }
        List<String> middle = layout.subList(1, layout.size() - 1);
        return middle.stream().filter(SECURITY::equals).count() == 1
                && middle.stream().filter(POWER::equals).count() == 1
                && middle.stream().distinct().count() == middle.size()
                && middle.stream().allMatch(room -> SECURITY.equals(room) || POWER.equals(room) || ROOMS.contains(room));
    }
}
