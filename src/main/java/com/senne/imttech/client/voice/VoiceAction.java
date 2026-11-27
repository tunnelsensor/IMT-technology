package com.senne.imttech.client.voice;

import java.util.Locale;

/**
 * Alle acties die een spraakcommando kan uitvoeren. In het woordenboek (en in het scherm
 * "Spraakcommando's") koppel je zinnen aan een of meer van deze acties.
 *
 * Sommige acties hebben een waarde nodig (needsValue): de naam van een plek, een bericht...
 * Die waarde staat vast in het commando, of komt uit de zin zelf via een invulplek, bv.
 * "breng me naar {plek}".
 *
 * Een nieuwe actie toevoegen? Zet hem hier, geef hem een naam en een uitleg in de taalbestanden
 * ("voice.imttech.action.(naam)" en "(naam).desc"), voer hem uit in VoiceControl.execute() (zonder dat compileert de mod
 * niet), en geef hem een commando met een zin in het standaard-woordenboek (zonder dat faalt de test
 * voice_every_glasses_function_has_a_command).
 */
public enum VoiceAction {
    // Gevecht
    LAUNCH_DRONES(Group.COMBAT, false),
    ESCORT_ON(Group.COMBAT, false),
    ESCORT_OFF(Group.COMBAT, false),
    ESCORT_TOGGLE(Group.COMBAT, false),
    SATELLITE_STRIKE(Group.COMBAT, false),
    /** Fase 8: de standen van de satelliet. */
    SATELLITE_PRECISION(Group.COMBAT, false),
    SATELLITE_BOMBARDMENT(Group.COMBAT, false),
    SATELLITE_SWEEP(Group.COMBAT, false),
    MARK_TARGET(Group.COMBAT, false),
    CLEAR_MARKS(Group.COMBAT, false),
    SCOUT_DRONE(Group.COMBAT, false),
    SCOUT_RETURN(Group.COMBAT, false),
    /** Fase 5: een losse drone op het doelwit waar je naar kijkt. */
    DRONE_STRIKE(Group.COMBAT, false),
    /** Een salvo mini-raketten uit het harnas. */
    ROCKETS(Group.COMBAT, false),
    /** Fase 6: alles afbreken (zwerm, losse drone, escorte, satelliet). */
    STAND_DOWN(Group.COMBAT, false),
    /** Fase 6: spionagedrone sturen of terugroepen. */
    SPY_DRONE(Group.COMBAT, false),
    /** Fase 6: live meekijken door de spionagedrone. */
    SPY_VIEW(Group.COMBAT, false),
    /** Fase 6: het rapport van de spionagedrone openen. */
    SPY_REPORT(Group.COMBAT, false),
    /** Fase 7: laat je oppikken en vlieg zelf. */
    TRANSPORT_RIDE(Group.NAVIGATION, false),
    /** Fase 7: laat je naar je bestemming vliegen. */
    TRANSPORT_AUTOPILOT(Group.NAVIGATION, false),
    /** Fase 7: stuur spullen naar je bestemming. */
    CARGO_DRONE(Group.NAVIGATION, false),
    /** Fase 7: pak iemand op en zet hem elders neer. */
    CARRY_ENTITY(Group.NAVIGATION, false),
    // Scanners
    ORE_SCAN(Group.SCANNER, false),
    THREAT_SCAN_ON(Group.SCANNER, false),
    THREAT_SCAN_OFF(Group.SCANNER, false),
    THREAT_SCAN_TOGGLE(Group.SCANNER, false),
    NIGHT_VISION_ON(Group.SCANNER, false),
    NIGHT_VISION_OFF(Group.SCANNER, false),
    NIGHT_VISION_TOGGLE(Group.SCANNER, false),
    TARGET_ANALYSIS_ON(Group.SCANNER, false),
    TARGET_ANALYSIS_OFF(Group.SCANNER, false),
    TARGET_ANALYSIS_TOGGLE(Group.SCANNER, false),
    /** Fase 11: het persoonlijke rayshield aan of uit. */
    SHIELD_ON(Group.COMBAT, false),
    SHIELD_OFF(Group.COMBAT, false),
    SHIELD_TOGGLE(Group.COMBAT, false),
    /** Fase 10: de speler waar je naar kijkt hacken (of stoppen). */
    HACK_PLAYER(Group.TECH, false),
    HACK_STOP(Group.TECH, false),
    // Fase 13: muziek (Spotify)
    /** "speel X van Y" - de waarde is wat je wil horen. */
    MUSIC_PLAY(Group.TECH, true),
    MUSIC_PAUSE(Group.TECH, false),
    MUSIC_RESUME(Group.TECH, false),
    MUSIC_NEXT(Group.TECH, false),
    MUSIC_PREVIOUS(Group.TECH, false),
    MUSIC_WHAT(Group.TECH, false),
    // Fase 9: redstone aansturen (met de naam van een relais of groep)
    REDSTONE_ON(Group.TECH, true),
    REDSTONE_OFF(Group.TECH, true),
    REDSTONE_TOGGLE(Group.TECH, true),
    REDSTONE_PULSE(Group.TECH, true),
    // Navigatie en berichten
    PING(Group.NAVIGATION, false),
    NAVIGATE_TO(Group.NAVIGATION, true),
    NAVIGATE_HOME(Group.NAVIGATION, false),
    NAVIGATE_DEATH(Group.NAVIGATION, false),
    NEXT_DESTINATION(Group.NAVIGATION, false),
    STOP_NAVIGATION(Group.NAVIGATION, false),
    SAVE_PLACE(Group.NAVIGATION, true),
    SEND_MESSAGE(Group.NAVIGATION, true),
    OPEN_NAVIGATION(Group.NAVIGATION, false),
    OPEN_COMMS(Group.NAVIGATION, false),
    // Vragen (I.M.T antwoordt)
    SAY_TIME(Group.INFO, false),
    SAY_WEATHER(Group.INFO, false),
    SAY_BATTERY(Group.INFO, false),
    SAY_HEALTH(Group.INFO, false),
    SAY_ENEMIES(Group.INFO, false),
    SAY_POSITION(Group.INFO, false),
    SAY_TARGET(Group.INFO, false),
    SAY_DESTINATION(Group.INFO, false),
    SAY_COOLDOWNS(Group.INFO, false),
    SAY_STATUS(Group.INFO, false),
    // Hoofdstuk 140 (jouw antwoord van 20 november): elke functie van de bril heeft een stemcommando. Wat tot dan alleen
    // in het G-menu of op een toets zat, staat hieronder.
    /** De illusies van de cloakingdrones (G > Illusion). */
    ILLUSION_WALL(Group.TECH, false),
    ILLUSION_ARMY(Group.TECH, false),
    ILLUSION_CLOAK(Group.TECH, false),
    ILLUSION_STOP(Group.TECH, false),
    /** Het laserkanon van het harnas scherp of veilig. Vuren doe je daarna zelf, met de aanvalsknop. */
    LASER_CANNON_ON(Group.COMBAT, false),
    LASER_CANNON_OFF(Group.COMBAT, false),
    LASER_CANNON_TOGGLE(Group.COMBAT, false),
    /** De volgende formatie van je escorte. */
    DRONE_FORMATION(Group.COMBAT, false),
    /** Wat de bril je laat zien (G > Information en Navigation): elk één zin die het omzet. */
    CABLE_XRAY(Group.SCANNER, false),
    CABLE_SIGNALS(Group.SCANNER, false),
    POWER_FLOW(Group.SCANNER, false),
    ZONE_BORDER(Group.SCANNER, false),
    COORDINATES_TOGGLE(Group.SCANNER, false),
    NUMBER_STYLE(Group.SCANNER, false),
    /** De schermen van de bril. Niet in de lijst van het brein (zie brain()): zeg de zin zoals hij in de lijst staat. */
    OPEN_SATELLITE(Group.SYSTEM, false, false),
    OPEN_ARSENAL(Group.SYSTEM, false, false),
    OPEN_REDSTONE(Group.SYSTEM, false, false),
    OPEN_MUSIC(Group.SYSTEM, false, false),
    OPEN_DATACENTER(Group.SYSTEM, false, false),
    OPEN_BRAIN(Group.SYSTEM, false, false),
    OPEN_COMMANDS(Group.SYSTEM, false, false),
    /** De tekst van wat jij zegt en wat I.M.T antwoordt in de HUD, aan of uit. */
    VOICE_TEXT(Group.SYSTEM, false, false),
    /** Haar stem aan of uit (alleen als hij geïnstalleerd is: een download start nooit met je stem). */
    SPEECH_ON(Group.SYSTEM, false, false),
    SPEECH_OFF(Group.SYSTEM, false, false),
    /** Je bril vrijgeven voor een nieuwe eigenaar. Nooit een keuze van het brein (zie brain()). */
    AUTHORIZE_TRANSFER(Group.SYSTEM, false, false);

    /** Groepen, zodat het keuzescherm overzichtelijk blijft. */
    public enum Group {
        COMBAT, SCANNER, NAVIGATION, INFO,
        /** Techniek in je wereld: redstone, muziek, hacken, illusies. */
        TECH,
        /** De bril zelf: zijn schermen, haar stem, eigendom (hoofdstuk 140). */
        SYSTEM
    }

    private final Group group;
    private final boolean needsValue;
    private final boolean brain;

    VoiceAction(Group group, boolean needsValue) {
        this(group, needsValue, true);
    }

    VoiceAction(Group group, boolean needsValue, boolean brain) {
        this.group = group;
        this.needsValue = needsValue;
        this.brain = brain;
    }

    public Group group() {
        return group;
    }

    /**
     * Staat deze actie in de lijst die het AI-brein krijgt? Nee voor twee soorten:
     * iets wat je nooit door een verkeerd verstane zin wil laten gebeuren (je bril vrijgeven), en de schermen en
     * instellingen van de bril zelf (de groep SYSTEM). Dat laatste houdt de lijst kort: het lokale model heeft maar
     * 4096 tokens geheugen voor de lijst, je status, wat het onthield en het gesprek samen, en elke actie kost er een
     * twintigtal. Voor zo'n actie leert het brein ook geen zin.
     *
     * Ze werken wel met je stem, ook met het brein aan: zeg de zin zoals hij in het woordenboek staat ("open arsenal"),
     * dan gaat hij rechtstreeks naar het woordenboek (VoiceControl.onHeard).
     */
    public boolean brain() {
        return brain;
    }

    /** Heeft deze actie een waarde nodig (plek, naam, bericht)? */
    public boolean needsValue() {
        return needsValue;
    }

    /** De naam in het woordenboek, bv. "launch_drones". */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Sleutel voor de naam in de taalbestanden, bv. "voice.imttech.action.launch_drones". */
    public String translationKey() {
        return "voice.imttech.action." + id();
    }

    public static VoiceAction byId(String id) {
        for (VoiceAction action : values()) {
            if (action.id().equals(id)) {
                return action;
            }
        }
        return null;
    }
}
