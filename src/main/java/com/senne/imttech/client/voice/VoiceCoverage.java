package com.senne.imttech.client.voice;

import com.senne.imttech.client.MenuOption;
import com.senne.imttech.imt.ImtAction;
import java.util.List;

/**
 * Welk stemcommando bij welke functie van de bril hoort (hoofdstuk 140, jouw antwoord van 20 november: "elke brilfunctie
 * heeft een stemcommando").
 *
 * De twee methodes zijn met opzet een switch die een waarde oplevert, zonder default: komt er een ImtAction of een
 * MenuOption bij, dan compileert de mod pas weer als iemand hier beslist welk stemcommando erbij hoort. Een lege lijst
 * betekent "met opzet geen" (de reden staat erbij). De test {@code voice_every_glasses_function_has_a_command} kijkt na dat
 * elke actie die hier genoemd wordt, in de standaardlijst een commando met een werkende zin heeft.
 *
 * Gebruikt niets van Minecraft (zie VoiceCheck).
 */
public final class VoiceCoverage {
    private VoiceCoverage() {}

    /** De stemacties voor een actie van de bril (wat het G-menu of een toets naar de server stuurt). */
    public static List<VoiceAction> of(ImtAction action) {
        return switch (action) {
            case TOGGLE_NIGHT_VISION -> List.of(VoiceAction.NIGHT_VISION_ON, VoiceAction.NIGHT_VISION_OFF, VoiceAction.NIGHT_VISION_TOGGLE);
            case TOGGLE_THREAT_SCAN -> List.of(VoiceAction.THREAT_SCAN_ON, VoiceAction.THREAT_SCAN_OFF, VoiceAction.THREAT_SCAN_TOGGLE);
            case TOGGLE_TARGET_ANALYSIS -> List.of(VoiceAction.TARGET_ANALYSIS_ON, VoiceAction.TARGET_ANALYSIS_OFF,
                    VoiceAction.TARGET_ANALYSIS_TOGGLE);
            case ORE_SCAN -> List.of(VoiceAction.ORE_SCAN);
            case AUTHORIZE_TRANSFER -> List.of(VoiceAction.AUTHORIZE_TRANSFER);
            case LAUNCH_DRONES -> List.of(VoiceAction.LAUNCH_DRONES);
            case TOGGLE_GUARD_DRONES -> List.of(VoiceAction.ESCORT_ON, VoiceAction.ESCORT_OFF, VoiceAction.ESCORT_TOGGLE);
            case SATELLITE_STRIKE -> List.of(VoiceAction.SATELLITE_STRIKE);
            case CLEAR_MARKS -> List.of(VoiceAction.CLEAR_MARKS);
            case DRONE_CAMERA -> List.of(VoiceAction.SCOUT_DRONE, VoiceAction.SCOUT_RETURN);
            case DRONE_STRIKE -> List.of(VoiceAction.DRONE_STRIKE);
            case SPY_DRONE -> List.of(VoiceAction.SPY_DRONE);
            case SPY_VIEW -> List.of(VoiceAction.SPY_VIEW);
            case SPY_REPORT -> List.of(VoiceAction.SPY_REPORT);
            case STAND_DOWN -> List.of(VoiceAction.STAND_DOWN);
            case TRANSPORT_RIDE -> List.of(VoiceAction.TRANSPORT_RIDE);
            case TRANSPORT_AUTOPILOT -> List.of(VoiceAction.TRANSPORT_AUTOPILOT);
            case CARGO_DRONE -> List.of(VoiceAction.CARGO_DRONE);
            case CARRY_ENTITY -> List.of(VoiceAction.CARRY_ENTITY);
            case HACK_PLAYER -> List.of(VoiceAction.HACK_PLAYER);
            case HACK_STOP -> List.of(VoiceAction.HACK_STOP);
            case TOGGLE_SHIELD -> List.of(VoiceAction.SHIELD_ON, VoiceAction.SHIELD_OFF, VoiceAction.SHIELD_TOGGLE);
            case ILLUSION_WALL -> List.of(VoiceAction.ILLUSION_WALL);
            case ILLUSION_ARMY -> List.of(VoiceAction.ILLUSION_ARMY);
            case ILLUSION_CLOAK -> List.of(VoiceAction.ILLUSION_CLOAK);
            case ILLUSION_STOP -> List.of(VoiceAction.ILLUSION_STOP);
            // Het schot zelf: dat stuurt je spel als het kanon scherp staat en je aanvalt. Scherp zetten is
            // MenuOption.LASER_CANNON.
            case LASER_CANNON -> List.of();
            case DRONE_FORMATION -> List.of(VoiceAction.DRONE_FORMATION);
            case ROCKETS -> List.of(VoiceAction.ROCKETS);
            case STRIKE_PRECISION -> List.of(VoiceAction.SATELLITE_PRECISION);
            case STRIKE_BOMBARDMENT -> List.of(VoiceAction.SATELLITE_BOMBARDMENT);
            case STRIKE_SWEEP -> List.of(VoiceAction.SATELLITE_SWEEP);
            // Geen functies: je spel meldt hiermee aan de server dat het brein nadenkt of klaar is.
            case BRAIN_THINKING, BRAIN_DONE -> List.of();
        };
    }

    /** De stemacties voor een optie van het G-menu die alleen in je eigen spel iets doet. */
    public static List<VoiceAction> of(MenuOption option) {
        return switch (option) {
            case LASER_CANNON -> List.of(VoiceAction.LASER_CANNON_ON, VoiceAction.LASER_CANNON_OFF, VoiceAction.LASER_CANNON_TOGGLE);
            case SATELLITE_SCREEN -> List.of(VoiceAction.OPEN_SATELLITE);
            case ARSENAL_SCREEN -> List.of(VoiceAction.OPEN_ARSENAL);
            case MARK_TARGET -> List.of(VoiceAction.MARK_TARGET);
            case REDSTONE_SCREEN -> List.of(VoiceAction.OPEN_REDSTONE);
            case MUSIC_SCREEN -> List.of(VoiceAction.OPEN_MUSIC);
            case CABLE_XRAY -> List.of(VoiceAction.CABLE_XRAY);
            case CABLE_SIGNALS -> List.of(VoiceAction.CABLE_SIGNALS);
            case POWER_FLOW -> List.of(VoiceAction.POWER_FLOW);
            case ZONE_BORDER -> List.of(VoiceAction.ZONE_BORDER);
            case NUMBERS -> List.of(VoiceAction.NUMBER_STYLE);
            case NAVIGATION_SCREEN -> List.of(VoiceAction.OPEN_NAVIGATION);
            case PING -> List.of(VoiceAction.PING);
            case COMMS_SCREEN -> List.of(VoiceAction.OPEN_COMMS);
            case COORDINATES -> List.of(VoiceAction.COORDINATES_TOGGLE);
            case VOICE -> List.of(VoiceAction.SPEECH_ON, VoiceAction.SPEECH_OFF);
            // Spraakbesturing zelf: zet je die met je stem uit, dan kun je haar niet meer met je stem aanzetten.
            case VOICE_CONTROL -> List.of();
            case BRAIN_SCREEN -> List.of(VoiceAction.OPEN_BRAIN);
            case COMMANDS_SCREEN -> List.of(VoiceAction.OPEN_COMMANDS);
            case VOICE_TEXT -> List.of(VoiceAction.VOICE_TEXT);
            case DATACENTER_SCREEN -> List.of(VoiceAction.OPEN_DATACENTER);
        };
    }
}
