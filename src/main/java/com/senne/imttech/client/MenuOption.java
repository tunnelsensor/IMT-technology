package com.senne.imttech.client;

/**
 * De opties van het G-menu die geen ImtAction zijn: wat alleen in jouw eigen spel gebeurt (een scherm openen, een
 * instelling van je bril omzetten). Samen met de ImtActions is dit de lijst van "functies van de bril".
 *
 * Waarom een aparte lijst (hoofdstuk 140): jouw regel is dat elke brilfunctie een stemcommando heeft. Elke optie in
 * ImtMenuScreen moet zeggen welke functie ze is (een ImtAction of een van deze), en
 * {@code client/voice/VoiceCoverage} moet voor elke functie zeggen welk stemcommando erbij hoort. Komt hier een optie bij
 * en vergeet je haar stemcommando, dan compileert de mod niet; en een test kijkt na dat de standaardlijst er echt een zin
 * voor heeft.
 *
 * Deze klasse gebruikt niets van Minecraft, zodat die test haar op de testserver kan laden (ImtMenuScreen zelf kan dat
 * niet: dat is een scherm).
 */
public enum MenuOption {
    // Combat
    LASER_CANNON,
    // Satellite & Arsenal
    SATELLITE_SCREEN,
    ARSENAL_SCREEN,
    // Drones
    MARK_TARGET,
    // Tech
    REDSTONE_SCREEN,
    MUSIC_SCREEN,
    // Information
    CABLE_XRAY,
    CABLE_SIGNALS,
    POWER_FLOW,
    ZONE_BORDER,
    NUMBERS,
    // Navigation
    NAVIGATION_SCREEN,
    PING,
    COMMS_SCREEN,
    COORDINATES,
    // Systems
    VOICE,
    VOICE_CONTROL,
    BRAIN_SCREEN,
    COMMANDS_SCREEN,
    VOICE_TEXT,
    DATACENTER_SCREEN
}
