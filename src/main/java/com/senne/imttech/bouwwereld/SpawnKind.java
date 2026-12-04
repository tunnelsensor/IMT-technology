package com.senne.imttech.bouwwereld;

import java.util.Locale;

/**
 * Wat een spawnblok neerzet (hoofdstuk 165a, stap 5). Jouw wens: "Ook wil ik de robotspawns met welke code ze hebben kunnen
 * zetten." De namen staan in het Engels, zoals alles in het spel.
 */
public enum SpawnKind {
    /** Een bewakersrobot van Biebia, met zijn printplaat, programma en squad (zie TowerRobots). */
    GUARD_ROBOT("Guard robot"),
    /** Een beveiligingsdrone van Biebia, met zijn printplaat, programma en squad (zie TowerDrones). */
    SECURITY_DRONE("Security drone"),
    /** Een Raven-soldaat met zijn route (zie BiebiaBunkerPiece.spawnSoldier). */
    RAVEN_SOLDIER("Raven soldier"),
    /** Een bewaker met een keycard van het gebouw op zak, in de groepen die je kiest (zie TowerGuards). */
    BIEBIA_GUARD("Biebia guard"),
    /** De plek waar Raven-versterking binnenkomt als een soldaat alarm slaat (zie RavenSites). */
    RAVEN_ENTRY("Raven entry");

    private final String label;

    SpawnKind(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Een robot of drone: die heeft een programma, printplaat en squad. */
    public boolean isBot() {
        return this == GUARD_ROBOT || this == SECURITY_DRONE;
    }

    /** Heeft een route (een soldaat of bewaker loopt die af). */
    public boolean hasRoute() {
        return this == RAVEN_SOLDIER || this == BIEBIA_GUARD;
    }

    public SpawnKind next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public static SpawnKind of(String name) {
        try {
            return valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return RAVEN_SOLDIER;
        }
    }
}
