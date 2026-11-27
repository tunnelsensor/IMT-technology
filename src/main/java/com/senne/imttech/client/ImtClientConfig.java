package com.senne.imttech.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Instellingen die alleen voor jouw eigen spel gelden (niet voor de server).
 * Ze staan in het bestand config/imttech-client.toml.
 */
public final class ImtClientConfig {
    private ImtClientConfig() {}

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    /** Op welk tabblad het G-menu opent: het tabblad dat je het laatst open had. */
    public static final ModConfigSpec.EnumValue<MenuTab> MENU_TAB = BUILDER
            .comment("Which tab of the round I.M.T menu (G) was open last")
            .defineEnum("menuTab", MenuTab.COMBAT);

    /** Spreekt I.M.T haar meldingen uit? (Alleen als haar stem geïnstalleerd is.) */
    public static final ModConfigSpec.BooleanValue VOICE = BUILDER
            .comment("I.M.T speaks her messages out loud (if her voice is installed via G > Systems)")
            .define("voice", true);

    /** Luistert I.M.T naar spraakcommando's? (Alleen als spraakbesturing geïnstalleerd is.) */
    public static final ModConfigSpec.BooleanValue VOICE_COMMANDS = BUILDER
            .comment("Voice commands with the push-to-talk key (if voice control is installed via G > Systems)")
            .define("voiceCommands", true);

    /** Extra volumeknop voor de stem, bovenop de schuif "Stem/Spraak" van Minecraft. */
    public static final ModConfigSpec.DoubleValue VOICE_VOLUME = BUILDER
            .comment("Volume of I.M.T's voice (0.0 - 1.0), on top of Minecraft's Voice/Speech slider")
            .defineInRange("voiceVolume", 1.0, 0.0, 1.0);

    /** Laat de AI (oor en brein) op de videokaart rekenen: veel sneller. */
    public static final ModConfigSpec.BooleanValue AI_GPU = BUILDER
            .comment("Run I.M.T's AI on your graphics card (much faster). Set to false if it makes your game stutter.")
            .define("aiGpu", true);

    /**
     * Staat de tekst van I.M.T in de HUD (wat ze zegt, en wat jij tegen haar zei)? Uit = ze
     * praat alleen, er verschijnt geen tekst.
     */
    public static final ModConfigSpec.BooleanValue VOICE_TEXT_IN_HUD = BUILDER
            .comment("Show I.M.T's messages as text in the HUD (turn off if you only want to hear her voice)")
            .define("voiceTextInHud", true);

    /**
     * Zie je verborgen kabels (in een muur of vloer) door de muur heen als je de bril draagt? Stroomkabels grijs,
     * netwerkkabels wit, PoE-kabels gloeiend groen (hoofdstuk 38). Aan/uit via G > Information > Cable X-ray (of een
     * eigen toets). Sinds hoofdstuk 92 alleen je eigen kabels en die in een zone waar je mag bouwen (zie CableSight).
     */
    public static final ModConfigSpec.BooleanValue CABLE_XRAY = BUILDER
            .comment("With the I.M.T glasses on, see your own hidden power, network and PoE cables (and all cables in zones where you may build) glow through walls (G > Information > Cable X-ray)")
            .define("cableXray", true);

    /**
     * Zie je een signaal over een netwerk- of PoE-kabel lopen (het witte of groene vakje, hoofdstuk 38)? Aan/uit via
     * G > Information > Cable signals.
     */
    public static final ModConfigSpec.BooleanValue CABLE_SIGNALS = BUILDER
            .comment("See a signal run along network and PoE cables as a bright box (G > Information > Cable signals)")
            .define("cableSignals", true);

    /**
     * Zie je de stroom over stroom- en PoE-kabels lopen (gele streepjes, hoofdstuk 38)? Aan/uit via G > Information >
     * Power flow.
     */
    public static final ModConfigSpec.BooleanValue POWER_FLOW = BUILDER
            .comment("See power flow along power and PoE cables as moving yellow dashes (G > Information > Power flow)")
            .define("powerFlow", true);

    /**
     * Zie je de rand van je zones (en die van wie jou vertrouwt)? Aan/uit via G > Information > Zone
     * border, of een eigen toets. Alleen met je eigen bril op (hoofdstuk 10; jouw wens van 9 oktober).
     */
    public static final ModConfigSpec.BooleanValue ZONE_BORDER = BUILDER
            .comment("See the border of your protected zones and your friends' zones (G > Information > Zone border, or its own key)")
            .define("zoneBorder", true);

    /**
     * Staan je coördinaten (X, Y, Z) rechtsboven in de bril? Aan/uit via G > Navigation > Coordinates, of
     * een eigen toets (hoofdstuk 82, jouw wens van 12 november).
     */
    public static final ModConfigSpec.BooleanValue COORDINATES = BUILDER
            .comment("Show your coordinates (X, Y, Z) in the top-right corner of the I.M.T glasses (G > Navigation > Coordinates, or its own key)")
            .define("coordinates", true);

    /**
     * Het Client ID van JOUW gratis Spotify-app (zie het muziekscherm). Leeg = niet ingesteld.
     * Dit is geen wachtwoord; je logt zelf in op de site van Spotify.
     */
    public static final ModConfigSpec.ConfigValue<String> SPOTIFY_CLIENT_ID = BUILDER
            .comment("The Client ID of your own Spotify app (developer.spotify.com/dashboard).",
                    "Redirect URI in that app: http://127.0.0.1:8899/imttech")
            .define("spotifyClientId", "");

    /** Hoe I.M.T begrijpt wat je zegt (G > Systemen > AI Brain). */
    public static final ModConfigSpec.EnumValue<com.senne.imttech.client.voice.BrainMode> BRAIN = BUILDER
            .comment("How I.M.T understands what you say: DICTIONARY (fixed phrases), LOCAL (a language model on this PC)"
                    + " or CLAUDE (the Claude API with your own key). Choose it in G > Systems > AI Brain.")
            .defineEnum("brain", com.senne.imttech.client.voice.BrainMode.DICTIONARY);

    /** Welk lokaal model (auto = de mod kiest bij je pc, zie BrainModel). */
    public static final ModConfigSpec.ConfigValue<String> BRAIN_MODEL = BUILDER
            .comment("Local brain size: auto (chosen for your PC the first time), small (2B), medium (4B) or large (9B)")
            .define("brainModel", "auto");

    /**
     * Welk Claude-model het brein gebruikt. Standaard Claude Opus 5.5: nieuwer en goedkoper dan Opus 5
     * (dat je hier nog altijd kunt invullen). Een bestaand imttech-client.toml houdt zijn eigen keuze.
     */
    public static final ModConfigSpec.ConfigValue<String> CLAUDE_MODEL = BUILDER
            .comment("The Claude model for the CLAUDE brain (it must support structured outputs and effort)")
            .define("claudeModel", "claude-opus-5-5");

    /** Mag ze uit zichzelf praten (zie ImtInitiative)? */
    public static final ModConfigSpec.BooleanValue PROACTIVE = BUILDER
            .comment("Let I.M.T speak up on her own at important moments (needs the LOCAL or CLAUDE brain)")
            .define("speaksOnHerOwn", false);

    // ---------------------------------------------------------------- Bewakingscamera's (Security OS)
    /** Zo vaak per seconde wordt elk camerabeeld op de bewakingsmuur ververst (het grote beeld 2x zo vaak). */
    public static final ModConfigSpec.IntValue CAMERA_FPS = BUILDER
            .comment("Security camera wall: how often each camera image is refreshed per second (the big view twice as often)")
            .defineInRange("cameraFeedFps", 5, 1, 30);

    /** Zakt je spel onder de 60 fps, dan worden de beelden minder vaak ververst, maar nooit minder dan dit. */
    public static final ModConfigSpec.IntValue CAMERA_MIN_FPS = BUILDER
            .comment("Security camera wall: the slowest refresh per second when your game runs below 60 fps")
            .defineInRange("cameraFeedMinFps", 2, 1, 30);

    /** Zoveel milliseconden per frame mogen alle camerabeelden samen kosten (er komt altijd minstens één beeld). */
    public static final ModConfigSpec.DoubleValue CAMERA_BUDGET_MS = BUILDER
            .comment("Security camera wall: milliseconds per frame all camera images together may take")
            .defineInRange("cameraFeedBudgetMs", 3.0, 0.5, 20.0);

    /** Zover (blokken) kijkt een camera; daarachter vervaagt het beeld. */
    public static final ModConfigSpec.IntValue CAMERA_DISTANCE = BUILDER
            .comment("Security camera wall: how far a camera sees (blocks)")
            .defineInRange("cameraFeedDistance", 48, 16, 96);

    /**
     * Hoofdstuk 140 (jouw wens: "cams moeten verder uitgezoomd zijn"): hoe wijd een camerabeeld kijkt, in graden van boven
     * naar onder. Tot dan was dat altijd 70: smal, zeker naast je eigen beeld. Nu standaard 90 (op een breed beeld is dat
     * 121 graden van links naar rechts). Wijder ziet meer, maar kost meer rekenwerk per beeld.
     */
    public static final ModConfigSpec.IntValue CAMERA_FOV = BUILDER
            .comment("Security cameras: how wide a camera image looks, in degrees from top to bottom"
                    + " (90 = wide, 70 = as it was before; wider shows more but costs more per image)")
            .defineInRange("cameraFeedFov", 90, 50, 110);

    // ---------------------------------------------------------------- Rayshields
    /** Hoe hard het (stille) zoemen van een laserwand of koepel is (1 = zoals bedoeld, 0 = uit). */
    public static final ModConfigSpec.DoubleValue RAYSHIELD_HUM_VOLUME = BUILDER
            .comment("How loud the quiet hum of laser walls and domes is (1 = normal, 2 = twice as loud, 0 = off)")
            .defineInRange("rayshieldHumVolume", 1.0, 0.0, 3.0);

    // ---------------------------------------------------------------- Guard robots
    /** Hoe hard het (stille) zoemen van een robot die op zijn dock laadt is (1 = zoals bedoeld, 0 = uit). */
    public static final ModConfigSpec.DoubleValue ROBOT_HUM_VOLUME = BUILDER
            .comment("How loud the quiet hum of a guard robot charging on its dock is (1 = normal, 2 = twice as loud, 0 = off)")
            .defineInRange("robotHumVolume", 1.0, 0.0, 3.0);
    /** Hoe hard het (zachte) "brrr" van de rotors van een security drone die vliegt is (1 = zoals bedoeld, 0 = uit). */
    public static final ModConfigSpec.DoubleValue DRONE_ROTOR_VOLUME = BUILDER
            .comment("How loud the soft whir of a flying security drone's rotors is (1 = normal, 2 = twice as loud, 0 = off)")
            .defineInRange("droneRotorVolume", 1.0, 0.0, 3.0);

    // ---------------------------------------------------------------- Alarm Speaker (hoofdstuk 126)
    /** Hoe hard Alarm Speakers in jouw spel klinken (1 = zoals ingesteld op de speaker, 0 = uit). */
    public static final ModConfigSpec.DoubleValue ALARM_SPEAKER_VOLUME = BUILDER
            .comment("How loud Speakers are for you (1 = as set on the speaker, 0 = off)")
            .defineInRange("alarmSpeakerVolume", 1.0, 0.0, 1.0);
    /** Uit: je hoort nooit de geuploade geluiden van anderen, alleen de ingebouwde sirene (en je spel haalt ze niet op). */
    public static final ModConfigSpec.BooleanValue CUSTOM_ALARM_SOUNDS = BUILDER
            .comment("Play the sounds players uploaded to their cores on Speakers (false = always the built-in siren)")
            .define("customAlarmSounds", true);

    // ---------------------------------------------------------------- How it works (hoofdstuk 63)
    /** Hoe hard de geluidjes in de animaties van How it works zijn (een blok dat neerkomt, een klik). */
    public static final ModConfigSpec.DoubleValue HOWTO_VOLUME = BUILDER
            .comment("How loud the little sounds in the How it works animations are (1 = normal, 0 = off)")
            .defineInRange("howToVolume", 1.0, 0.0, 3.0);

    // ---------------------------------------------------------------- Stroom laten zien
    /** In welke tijd de schermen stroom laten zien (de knop /tick, /sec, /min, /hour in de stroomschermen). */
    public static final ModConfigSpec.EnumValue<PowerUnit> POWER_UNIT = BUILDER
            .comment("How screens show power: per TICK, SECOND, MINUTE or HOUR (the /tick button in the power screens)")
            .defineEnum("powerUnit", PowerUnit.TICK);

    /**
     * Hoe grote getallen (stroom in FE) eruitzien: 5000, 5 000, 5.000, 5,000 of 5k (hoofdstuk 66, het knopje naast /tick
     * en G > Information > Numbers). Geldt ook voor de meldingen van I.M.T: je spel vertelt de server je keuze.
     */
    public static final ModConfigSpec.EnumValue<com.senne.imttech.config.NumberStyle> NUMBER_STYLE = BUILDER
            .comment("How big numbers (power in FE) look: PLAIN (5000), SPACE (5 000), DOT (5.000), COMMA (5,000) or SHORT (5k, 5M)."
                    + " The second button next to /tick in the power screens, or G > Information > Numbers.")
            .defineEnum("numberStyle", com.senne.imttech.config.NumberStyle.DEFAULT);

    /**
     * Welke toetsindeling dit spel al heeft (zie ImtKeys.migrateOnce): 1 = de oude (vóór 2026-11-10, de snelacties op een
     * letter en de rugzak op Shift + B), 2 = de nieuwe (snelacties zonder toets, de rugzak op B). Een nieuw bestand begint
     * op 1; bij het eerste opstarten zet ImtKeys de oude toetsen om en schrijft hier 2.
     */
    public static final ModConfigSpec.IntValue KEY_LAYOUT = BUILDER
            .comment("Internal: which I.M.T key layout this game already has (2 = glasses quick actions without a default key,"
                    + " backpack on B). Set by the mod; leave it alone.")
            .defineInRange("keyLayout", 1, 1, 2);

    public static final ModConfigSpec SPEC = BUILDER.build();

    /** Hoe grote getallen eruitzien (zolang de instellingen nog niet geladen zijn: de standaard). */
    public static com.senne.imttech.config.NumberStyle numberStyle() {
        return SPEC.isLoaded() ? NUMBER_STYLE.get() : com.senne.imttech.config.NumberStyle.DEFAULT;
    }

    /** Kiest een andere stijl voor grote getallen, bewaart de keuze en vertelt het de server (voor zijn meldingen). */
    public static void setNumberStyle(com.senne.imttech.config.NumberStyle style) {
        if (SPEC.isLoaded()) {
            NUMBER_STYLE.set(style);
            SPEC.save();
        }
        sendNumberStyle();
    }

    /** Vertelt de server hoe jij grote getallen wilt zien (bij het inloggen en bij elke wissel). */
    public static void sendNumberStyle() {
        if (net.minecraft.client.Minecraft.getInstance().getConnection() != null) {
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                    new com.senne.imttech.network.NumberStylePayload(numberStyle()));
        }
    }

    /** In welke tijd de schermen stroom laten zien (zolang de instellingen nog niet geladen zijn: per tick). */
    public static PowerUnit powerUnit() {
        return SPEC.isLoaded() ? POWER_UNIT.get() : PowerUnit.TICK;
    }

    /** Kiest een andere tijd voor stroom in de schermen en bewaart de keuze. */
    public static void setPowerUnit(PowerUnit unit) {
        if (SPEC.isLoaded()) {
            POWER_UNIT.set(unit);
            SPEC.save();
        }
    }

    /** Hoe hard het zoemen van de rayshields is (zolang de instellingen nog niet geladen zijn: gewoon). */
    public static double rayshieldHumVolume() {
        return SPEC.isLoaded() ? RAYSHIELD_HUM_VOLUME.get() : 1.0;
    }

    /** Hoe hard het laadzoemen van de guard robots is (zolang de instellingen nog niet geladen zijn: gewoon). */
    public static double robotHumVolume() {
        return SPEC.isLoaded() ? ROBOT_HUM_VOLUME.get() : 1.0;
    }

    /** Hoe hard de rotors van de security drones zijn (zolang de instellingen nog niet geladen zijn: gewoon). */
    public static double droneRotorVolume() {
        return SPEC.isLoaded() ? DRONE_ROTOR_VOLUME.get() : 1.0;
    }

    public static double alarmSpeakerVolume() {
        return SPEC.isLoaded() ? ALARM_SPEAKER_VOLUME.get() : 1.0;
    }

    public static boolean customAlarmSounds() {
        return !SPEC.isLoaded() || CUSTOM_ALARM_SOUNDS.get();
    }

    /** Hoe hard de geluidjes van How it works zijn (zolang de instellingen nog niet geladen zijn: gewoon). */
    public static double howToVolume() {
        return SPEC.isLoaded() ? HOWTO_VOLUME.get() : 1.0;
    }


    /** Mag de spraaktekst in de HUD? (Zolang de instellingen nog niet geladen zijn: ja.) */
    public static boolean voiceTextInHud() {
        return !SPEC.isLoaded() || VOICE_TEXT_IN_HUD.get();
    }

    /** Zet de spraaktekst in de HUD aan of uit en bewaart de keuze. */
    public static void toggleVoiceTextInHud() {
        if (SPEC.isLoaded()) {
            VOICE_TEXT_IN_HUD.set(!VOICE_TEXT_IN_HUD.get());
            SPEC.save();
        }
    }

    /** Staat de kabel-xray aan? (Zolang de instellingen nog niet geladen zijn: ja.) */
    public static boolean cableXray() {
        return !SPEC.isLoaded() || CABLE_XRAY.get();
    }

    /** Zet de kabel-xray aan of uit, bewaart de keuze, en geeft terug of hij nu aan staat. */
    public static boolean toggleCableXray() {
        if (SPEC.isLoaded()) {
            CABLE_XRAY.set(!CABLE_XRAY.get());
            SPEC.save();
        }
        return cableXray();
    }

    /** Zie je de signalen over de kabels? (Zolang de instellingen nog niet geladen zijn: ja.) */
    public static boolean cableSignals() {
        return !SPEC.isLoaded() || CABLE_SIGNALS.get();
    }

    /** Zie je de stroom over de kabels lopen? (Zolang de instellingen nog niet geladen zijn: ja.) */
    public static boolean powerFlow() {
        return !SPEC.isLoaded() || POWER_FLOW.get();
    }

    /** Zet een van deze aan/uit-instellingen om, bewaart de keuze, en geeft terug of hij nu aan staat. */
    public static boolean toggle(ModConfigSpec.BooleanValue value) {
        if (!SPEC.isLoaded()) {
            return true;
        }
        value.set(!value.get());
        SPEC.save();
        return value.get();
    }

    /** Staan je coördinaten in de bril? (Zolang de instellingen nog niet geladen zijn: ja.) */
    public static boolean coordinates() {
        return !SPEC.isLoaded() || COORDINATES.get();
    }

    /** Zie je de rand van zones? (Zolang de instellingen nog niet geladen zijn: ja.) */
    public static boolean zoneBorder() {
        return !SPEC.isLoaded() || ZONE_BORDER.get();
    }

    /** Zet de rand van zones aan of uit, bewaart de keuze, en geeft terug of hij nu aan staat. */
    public static boolean toggleZoneBorder() {
        if (SPEC.isLoaded()) {
            ZONE_BORDER.set(!ZONE_BORDER.get());
            SPEC.save();
        }
        return zoneBorder();
    }
}
