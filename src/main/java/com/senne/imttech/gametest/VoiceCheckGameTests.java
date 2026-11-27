package com.senne.imttech.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.senne.imttech.ImtTech;
import com.senne.imttech.client.voice.VoiceAction;
import com.senne.imttech.client.voice.VoiceCheck;
import com.senne.imttech.client.voice.VoiceDictionary;
import com.senne.imttech.client.voice.VoiceMatcher;
import com.senne.imttech.client.voice.VoiceUpgrade;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

/**
 * Hoofdstuk 140, de stemcommando's. Jouw woorden: "zorg dat geen enkele voicecommande het zelfde kan zijn, add voicecommand
 * GUI beter maken, een warning geven als je zelf de zelfde voicecommands in geeft"; je antwoord van 20 november: elke
 * brilfunctie heeft een stemcommando, zonder dubbele (ook niet tussen de standaard, bijvoorbeeld rayshield en
 * rayshield-emitter), en een dubbele die iemand zelf toevoegt, wordt geweigerd.
 *
 * Alles hier is gewone Java (het woordenboek, de matcher en de controle gebruiken niets van Minecraft): het oor, het brein
 * en het scherm zelf kan een testserver niet draaien, die bekijkt de fotoronde ({@code -Ponly=commands}).
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class VoiceCheckGameTests {
    private VoiceCheckGameTests() {}

    private static final String ARENA = "empty";

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    private static VoiceDictionary defaults() {
        try {
            return VoiceDictionary.loadDefault();
        } catch (java.io.IOException e) {
            throw new GameTestAssertException("Het standaard-woordenboek kan niet geladen worden: " + e.getMessage());
        }
    }

    private static VoiceDictionary version4() {
        try {
            return VoiceDictionary.loadVersion4();
        } catch (java.io.IOException e) {
            throw new GameTestAssertException("Het woordenboek van versie 4 kan niet geladen worden: " + e.getMessage());
        }
    }

    private static VoiceDictionary.Command command(VoiceDictionary dictionary, String name) {
        for (VoiceDictionary.Command command : dictionary.commands) {
            if (command.name.equals(name)) {
                return command;
            }
        }
        throw new GameTestAssertException("Het commando " + name + " staat niet in het woordenboek");
    }

    private static @Nullable VoiceDictionary.Command find(VoiceDictionary dictionary, String name) {
        return dictionary.commands.stream().filter(command -> command.name.equals(name)).findFirst().orElse(null);
    }

    private static String describe(List<VoiceCheck.Problem> problems) {
        StringBuilder text = new StringBuilder();
        for (VoiceCheck.Problem problem : problems) {
            text.append("\n  \"").append(problem.phrase()).append("\" van ").append(problem.command().name);
            if (problem.other() != null) {
                text.append(" is hetzelfde als \"").append(problem.otherPhrase()).append("\" van ").append(problem.other().name);
            } else {
                text.append(": ").append(problem.kind());
            }
        }
        return text.toString();
    }

    /** Zegt de matcher bij deze zin het commando met deze actie (en vult hij dit in)? */
    private static void hears(VoiceMatcher matcher, String heard, VoiceAction expected, @Nullable String value) {
        VoiceMatcher.Match match = matcher.best(heard);
        check(match != null, "Niet herkend: \"" + heard + "\"");
        check(match.command().actions.stream().anyMatch(ref -> ref.action() == expected),
                "\"" + heard + "\" werd " + match.command().name + " in plaats van " + expected);
        check(value == null || match.captured().equalsIgnoreCase(value),
                "\"" + heard + "\" vulde in: \"" + match.captured() + "\" in plaats van \"" + value + "\"");
    }

    /**
     * De standaardlijst heeft geen enkele dubbele zin, en geen zin die I.M.T nooit kan herkennen. In versie 4 waren het er
     * 28, in negen groepen, plus één zin die ze nooit herkende (onder andere: "send a drone" stuurde de hele zwerm, "blow it up" vuurde het bombardement in plaats van de
     * precisieraket, "status" opende het spionagerapport, en "drone camera" stuurde een spionagedrone).
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "voice")
    public static void voice_defaults_have_no_doubles(GameTestHelper helper) {
        List<VoiceCheck.Problem> problems = VoiceCheck.check(defaults());
        check(problems.isEmpty(), problems.size() + " zinnen in het standaard-woordenboek zijn dubbel of werken niet:" + describe(problems));
        // De controle zelf moet de oude fouten wel zien: anders bewijst een lege lijst niets.
        List<VoiceCheck.Problem> before = VoiceCheck.check(version4());
        check(before.size() >= 25, "De controle vond in het woordenboek van versie 4 maar " + before.size() + " dubbele zinnen");
        check(before.stream().anyMatch(problem -> problem.phrase().equals("send a drone") && problem.other() != null
                        && problem.other().name.equals("Launch drones")),
                "De controle ziet niet dat \"send a drone\" in versie 4 de hele zwerm stuurde");
        // De controle gebruikt een matcher die onthoudt en zinnen overslaat die niets gemeen hebben met wat er gezegd is
        // (anders hapert het scherm). Die moet precies hetzelfde vinden als de matcher die naar jou luistert.
        for (VoiceDictionary dictionary : List.of(version4(), defaults())) {
            VoiceMatcher plain = new VoiceMatcher(dictionary);
            VoiceMatcher fast = new VoiceMatcher(dictionary, true);
            for (VoiceDictionary.Command command : dictionary.commands) {
                for (String phrase : command.phrases) {
                    String heard = phrase.replaceAll("\\{[^}]*}", "the front door");
                    check(plain.all(heard).equals(fast.all(heard)), "De snelle controle ziet bij \"" + heard
                            + "\" iets anders dan de gewone matcher");
                }
            }
            for (String heard : new String[] {"turn on the lights and open the gate", "drnoe camera", "shields", "please",
                    "send the swarm to the diamond mine", "toggle device night vision"}) {
                check(plain.all(heard).equals(fast.all(heard)), "De snelle controle ziet bij \"" + heard
                        + "\" iets anders dan de gewone matcher");
            }
        }
        helper.succeed();
    }

    /**
     * Elke functie van de bril heeft een stemcommando met een werkende zin (VoiceCoverage zegt welke actie bij welke
     * functie hoort), elke actie heeft een naam en een uitleg (voor het keuzescherm en het brein), en elke groep in het
     * keuzescherm heeft een titel (de groep Tech had er geen: daar stond de kale sleutel).
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "voice")
    public static void voice_every_glasses_function_has_a_command(GameTestHelper helper) {
        List<String> missing = VoiceCheck.uncovered(defaults());
        check(missing.isEmpty(), "Zonder stemcommando in het standaard-woordenboek: " + missing);
        JsonObject lang;
        try (InputStream in = VoiceCheckGameTests.class.getResourceAsStream("/assets/" + ImtTech.MODID + "/lang/en_us.json")) {
            check(in != null, "en_us.json is er niet");
            lang = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new GameTestAssertException("en_us.json kon niet gelezen worden: " + e.getMessage());
        }
        for (VoiceAction action : VoiceAction.values()) {
            check(lang.has(action.translationKey()), "De actie " + action.id() + " heeft geen naam (" + action.translationKey() + ")");
            check(lang.has(action.translationKey() + ".desc"), "De actie " + action.id() + " heeft geen uitleg ("
                    + action.translationKey() + ".desc)");
        }
        for (VoiceAction.Group group : VoiceAction.Group.values()) {
            String key = "screen.imttech.voice_edit.group." + group.name().toLowerCase(Locale.ROOT);
            check(lang.has(key), "De groep " + group + " heeft geen titel in het keuzescherm (" + key + ")");
        }
        // Wat het brein nooit mag kiezen, heeft wel een zin in het woordenboek. En noemt het brein die actie toch, dan
        // gebeurt er niets.
        check(!VoiceAction.AUTHORIZE_TRANSFER.brain(), "Het brein mag je bril niet vrijgeven");
        var decision = com.senne.imttech.client.voice.BrainDecision.parse(
                "{\"reply\": \"Done.\", \"actions\": [{\"action\": \"authorize_transfer\", \"value\": \"\"}, "
                        + "{\"action\": \"illusion_stop\", \"value\": \"\"}], \"remember\": \"\", \"forget\": \"\", \"unsure\": false}");
        check(decision.actions().size() == 1 && decision.actions().getFirst().action() == VoiceAction.ILLUSION_STOP,
                "Het brein kon een actie uitvoeren die niet in zijn lijst staat: " + decision.actions());
        helper.succeed();
    }

    /**
     * De namen die de mod zelf aan apparaten geeft, komen met elke zin om een apparaat te schakelen bij dat apparaat uit.
     * In versie 4 zette "turn on light switch 1" je nachtzicht aan ("light" was een synoniem van nachtzicht), en "turn on
     * the lamp" (het voorbeeld in How it works) ook. Heet een apparaat zoals een functie van je bril ("shield"), dan wint
     * de bril, en bereik je het apparaat met "device" ervoor.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "voice")
    public static void voice_default_device_names_are_free(GameTestHelper helper) {
        VoiceDictionary dictionary = defaults();
        VoiceMatcher matcher = new VoiceMatcher(dictionary);
        VoiceAction[] switches = {VoiceAction.REDSTONE_ON, VoiceAction.REDSTONE_OFF, VoiceAction.REDSTONE_TOGGLE, VoiceAction.REDSTONE_PULSE};
        for (String name : new String[] {"Relay 1", "Gate 1", "Bridge 1", "Turret 1", "Camera 1", "Speaker 1", "Light switch 1",
                "lamp", "front door"}) {
            for (VoiceAction action : switches) {
                VoiceDictionary.Command taken = VoiceCheck.nameTakenBy(dictionary, matcher, action, name);
                check(taken == null, "Een apparaat met de naam \"" + name + "\" bereik je niet met " + action.id()
                        + ": het commando " + (taken == null ? "" : taken.name) + " pakt die zin af");
            }
        }
        hears(matcher, "turn on light switch 1", VoiceAction.REDSTONE_ON, "light switch 1");
        hears(matcher, "turn on the lamp", VoiceAction.REDSTONE_ON, "lamp");
        hears(matcher, "turn off gate 1", VoiceAction.REDSTONE_OFF, "gate 1");
        // Een relais dat "shield" heet: de bril wint (dat meldt het scherm), en met "device" ervoor is het het relais.
        VoiceDictionary.Command taken = VoiceCheck.nameTakenBy(dictionary, matcher, VoiceAction.REDSTONE_ON, "shield");
        check(taken != null && taken.name.equals("Shield on"), "Een relais met de naam shield: verwacht dat Shield on de zin afpakt, maar: "
                + (taken == null ? "niemand" : taken.name));
        hears(matcher, "turn on the shield", VoiceAction.SHIELD_ON, null);
        hears(matcher, "device shield on", VoiceAction.REDSTONE_ON, "shield");
        hears(matcher, "device rayshield off", VoiceAction.REDSTONE_OFF, "rayshield");
        hears(matcher, "toggle device night vision", VoiceAction.REDSTONE_TOGGLE, "night vision");
        hears(matcher, "pulse device radar", VoiceAction.REDSTONE_PULSE, "radar");
        helper.succeed();
    }

    /**
     * Een zin die al bestaat, wordt geweigerd (met de naam van het commando dat hem al heeft), ook als hij anders
     * geschreven is of met synoniemen hetzelfde betekent. Een nieuwe zin mag.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "voice")
    public static void voice_double_phrase_is_refused(GameTestHelper helper) {
        VoiceDictionary dictionary = defaults();
        VoiceDictionary.Command mine = new VoiceDictionary.Command("My vault");
        mine.actions.add(new VoiceDictionary.ActionRef(VoiceAction.REDSTONE_ON, "vault"));
        dictionary.commands.add(mine);
        String[][] doubles = {
                {"radar", "Threat scan toggle"},
                {"Shields UP!", "Shield on"},
                {"turn on {thing}", "Redstone on"},
                {"rayshield", "Shield toggle"},
                {"send the swarm", "Launch drones"},
                {"please launch the robots", "Launch drones"},
        };
        for (String[] pair : doubles) {
            VoiceCheck.Problem problem = VoiceCheck.checkPhrase(dictionary, mine, pair[0]);
            check(problem != null && problem.kind() == VoiceCheck.Kind.DUPLICATE, "De zin \"" + pair[0] + "\" werd niet geweigerd: "
                    + (problem == null ? "vrij" : problem.kind()));
            check(problem.other() != null && problem.other().name.equals(pair[1]), "De zin \"" + pair[0] + "\" botst volgens de "
                    + "controle met " + (problem.other() == null ? "niets" : problem.other().name) + " in plaats van " + pair[1]);
            check(problem.command() == mine && dictionary.commands.contains(problem.other()),
                    "De controle wijst niet naar de commando's van het woordenboek zelf");
        }
        VoiceCheck.Problem ignored = VoiceCheck.checkPhrase(dictionary, mine, "please");
        check(ignored != null && ignored.kind() == VoiceCheck.Kind.NO_ANCHOR, "\"please\" (alleen een woord dat ze negeert) mocht");
        VoiceCheck.Problem slot = VoiceCheck.checkPhrase(dictionary, mine, "{thing}");
        check(slot != null && slot.kind() == VoiceCheck.Kind.ONLY_SLOT, "Een zin van alleen een invulplek mocht");
        for (String free : new String[] {"open the vault", "vault open", "seal the strongroom", "lock up {thing}"}) {
            VoiceCheck.Problem problem = VoiceCheck.checkPhrase(dictionary, mine, free);
            check(problem == null, "De nieuwe zin \"" + free + "\" werd geweigerd: " + (problem == null ? "" : problem.kind()
                    + (problem.other() == null ? "" : " met " + problem.other().name + " (\"" + problem.otherPhrase() + "\")")));
        }
        check(mine.phrases.isEmpty(), "De controle zette zelf een zin in het commando");
        // Staat hij erin, dan is hij van dit commando: dezelfde zin nog een keer bij een ANDER commando wordt geweigerd.
        mine.phrases.add("open the vault");
        VoiceDictionary.Command second = new VoiceDictionary.Command("Other");
        second.actions.add(new VoiceDictionary.ActionRef(VoiceAction.REDSTONE_OFF, "vault"));
        dictionary.commands.add(second);
        VoiceCheck.Problem again = VoiceCheck.checkPhrase(dictionary, second, "Open the Vault");
        check(again != null && again.other() == mine, "Een eigen zin kon bij een tweede commando nog een keer");
        helper.succeed();
    }

    /**
     * Een opgeslagen woordenboek van versie 4 gaat naar versie 5 zonder dat je eigen werk verdwijnt: je eigen commando's,
     * wat het brein leerde, een zin die je bij een standaardcommando zette, een zin en een commando die je weghaalde, je
     * eigen synoniemen. De nieuwe commando's komen erbij, de dubbele standaardzinnen zijn weg, en botst een eigen zin met
     * een nieuwe standaardzin, dan blijft de jouwe.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "voice")
    public static void voice_upgrade_keeps_own_phrases(GameTestHelper helper) {
        VoiceDictionary old = version4();
        VoiceDictionary saved = old.copy();
        saved.version = 4;
        // Zoals in jouw eigen bestand: een zin bij Escort on, en twee eigen commando's.
        command(saved, "Escort on").phrases.add("Watch my six");
        VoiceDictionary.Command lockdown = new VoiceDictionary.Command("Lockdown");
        lockdown.actions.add(new VoiceDictionary.ActionRef(VoiceAction.REDSTONE_ON, "lockdown"));
        lockdown.phrases.addAll(List.of("lockdown", "base lockdown", "lockdown base"));
        saved.commands.add(lockdown);
        VoiceDictionary.Command code = new VoiceDictionary.Command("Code 4");
        code.actions.add(new VoiceDictionary.ActionRef(VoiceAction.REDSTONE_OFF, "lockdown"));
        code.phrases.addAll(List.of("Code four", "Base code four", "all clear"));
        saved.commands.add(code);
        // Wat het brein leerde.
        VoiceDictionary.Command learned = new VoiceDictionary.Command("Learned: night_vision_on");
        learned.actions.add(new VoiceDictionary.ActionRef(VoiceAction.NIGHT_VISION_ON, ""));
        learned.phrases.add("i need to see in this cave");
        saved.commands.add(learned);
        // Een standaardzin weggehaald, een standaardcommando verwijderd, een standaardcommando met een eigen antwoord.
        check(command(saved, "Escort on").phrases.remove("bodyguard"), "Versie 4 heeft de zin bodyguard niet meer: pas de test aan");
        saved.commands.remove(command(saved, "Joke"));
        command(saved, "Mini rockets").reply = "Rockets away!";
        // Een eigen zin die botst met een NIEUWE standaardzin ("arsenal" opent in versie 5 het arsenaalscherm).
        VoiceDictionary.Command armory = new VoiceDictionary.Command("Armory door");
        armory.actions.add(new VoiceDictionary.ActionRef(VoiceAction.REDSTONE_TOGGLE, "armory"));
        armory.phrases.add("arsenal");
        saved.commands.add(armory);
        // Eigen synoniemen: een eigen groep, en een woord erbij in een standaardgroep.
        saved.synonyms.add(new VoiceDictionary.Synonym("vault", new ArrayList<>(List.of("strongroom", "safe room"))));
        for (int i = 0; i < saved.synonyms.size(); i++) {
            if (saved.synonyms.get(i).word().equals("drones")) {
                List<String> words = new ArrayList<>(saved.synonyms.get(i).synonyms());
                words.add("minions");
                saved.synonyms.set(i, new VoiceDictionary.Synonym("drones", words));
            }
        }
        saved.ignore.add("kindly");

        VoiceUpgrade.Result upgraded = VoiceUpgrade.merge(saved, old, defaults());
        VoiceDictionary result = upgraded.dictionary();
        check(result.version == VoiceDictionary.VERSION && VoiceDictionary.parse(result.toJson()).version == VoiceDictionary.VERSION,
                "Het bijgewerkte woordenboek heeft niet de nieuwe versie");
        check(command(result, "Escort on").phrases.contains("Watch my six"), "Je eigen zin bij Escort on is weg");
        check(!command(result, "Escort on").phrases.contains("bodyguard"), "Een standaardzin die je weghaalde, kwam terug");
        check(command(result, "Lockdown").phrases.equals(lockdown.phrases) && command(result, "Lockdown").actions.equals(lockdown.actions),
                "Je eigen commando Lockdown is veranderd");
        check(command(result, "Code 4").phrases.equals(code.phrases), "Je eigen commando Code 4 is veranderd");
        check(command(result, "Learned: night_vision_on").phrases.contains("i need to see in this cave"), "Wat het brein leerde, is weg");
        check(find(result, "Joke") == null, "Een standaardcommando dat je verwijderde, kwam terug");
        check(command(result, "Mini rockets").reply.equals("Rockets away!"), "Je eigen antwoord bij Mini rockets is weg");
        // De nieuwe standaard is er.
        check(find(result, "Stop illusions") != null && find(result, "Shield toggle") != null && find(result, "Cable X-ray") != null,
                "De nieuwe standaardcommando's zijn er niet bij gekomen");
        check(!command(result, "Single drone").phrases.contains("send a drone"), "De dubbele standaardzin \"send a drone\" staat er nog");
        check(command(result, "Shield on").phrases.contains("rayshield on"), "De nieuwe standaardzin \"rayshield on\" ontbreekt");
        int escortOff = result.commands.indexOf(command(result, "Escort off"));
        check(result.commands.get(escortOff + 1).name.equals("Escort toggle"), "Escort toggle staat niet na Escort off maar na "
                + result.commands.get(escortOff).name);
        // Je eigen zin wint van de nieuwe standaardzin.
        check(command(result, "Armory door").phrases.contains("arsenal"), "Je eigen zin \"arsenal\" is weg");
        check(!command(result, "Arsenal screen").phrases.contains("arsenal"), "De standaardzin \"arsenal\" bleef naast je eigen zin staan");
        check(command(result, "Arsenal screen").phrases.contains("open arsenal"), "Het arsenaalscherm verloor meer dan de botsende zin");
        check(upgraded.notes().stream().anyMatch(note -> note.contains("arsenal")), "Het logboek zegt niet welke standaardzin wegviel");
        // Synoniemen en vulwoorden.
        check(result.synonyms.stream().anyMatch(synonym -> synonym.word().equals("vault") && synonym.synonyms().contains("strongroom")),
                "Je eigen synoniemgroep is weg");
        check(result.synonyms.stream().anyMatch(synonym -> synonym.word().equals("drones") && synonym.synonyms().contains("minions")),
                "Het woord dat je bij een standaardgroep zette, is weg");
        check(result.synonyms.stream().noneMatch(synonym -> synonym.word().equals("night vision") && synonym.synonyms().contains("lamp")),
                "\"lamp\" is nog een synoniem van nachtzicht");
        check(result.ignore.contains("kindly"), "Je eigen vulwoord is weg");
        List<VoiceCheck.Problem> problems = VoiceCheck.check(result);
        check(problems.isEmpty(), "Na het bijwerken zijn er dubbele zinnen:" + describe(problems));
        // En alles werkt nog: je eigen zinnen en de nieuwe.
        VoiceMatcher matcher = new VoiceMatcher(result);
        hears(matcher, "watch my six", VoiceAction.ESCORT_ON, null);
        hears(matcher, "base lockdown", VoiceAction.REDSTONE_ON, null);
        hears(matcher, "all clear", VoiceAction.REDSTONE_OFF, null);
        hears(matcher, "arsenal", VoiceAction.REDSTONE_TOGGLE, null);
        hears(matcher, "open arsenal", VoiceAction.OPEN_ARSENAL, null);
        // Wie niets veranderde, krijgt precies de nieuwe standaard.
        VoiceDictionary untouched = VoiceUpgrade.merge(old.copy(), old, defaults()).dictionary();
        check(untouched.toJson().equals(defaults().toJson()), "Een ongewijzigd woordenboek van versie 4 werd niet precies de nieuwe standaard");
        helper.succeed();
    }

    /**
     * De zinnen die in versie 4 het verkeerde deden, en de functies die geen zin hadden. De bestaande test
     * voice_dictionary (in ImtTechGameTests) bewaakt wat al goed ging.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "voice")
    public static void voice_repaired_sentences(GameTestHelper helper) {
        VoiceMatcher matcher = new VoiceMatcher(defaults());
        hears(matcher, "drone camera", VoiceAction.SCOUT_DRONE, null);
        hears(matcher, "scout drone", VoiceAction.SCOUT_DRONE, null);
        hears(matcher, "spy drone", VoiceAction.SPY_DRONE, null);
        hears(matcher, "status", VoiceAction.SAY_STATUS, null);
        hears(matcher, "sitrep", VoiceAction.SAY_STATUS, null);
        hears(matcher, "report", VoiceAction.SPY_REPORT, null);
        hears(matcher, "blow it up", VoiceAction.SATELLITE_STRIKE, null);
        hears(matcher, "blow it all up", VoiceAction.SATELLITE_STRIKE, null);
        hears(matcher, "send one drone", VoiceAction.DRONE_STRIKE, null);
        hears(matcher, "fly me", VoiceAction.TRANSPORT_RIDE, null);
        hears(matcher, "fly me to my destination", VoiceAction.TRANSPORT_AUTOPILOT, null);
        hears(matcher, "stand down", VoiceAction.STAND_DOWN, null);
        hears(matcher, "escort off", VoiceAction.ESCORT_OFF, null);
        // Jouw voorbeeld: "rayshield" is je persoonlijke schild; een rayshield-emitter schakel je met zijn naam.
        hears(matcher, "rayshield on", VoiceAction.SHIELD_ON, null);
        hears(matcher, "rayshield off", VoiceAction.SHIELD_OFF, null);
        hears(matcher, "rayshield", VoiceAction.SHIELD_TOGGLE, null);
        hears(matcher, "toggle shield", VoiceAction.SHIELD_TOGGLE, null);
        hears(matcher, "turn on gate 2", VoiceAction.REDSTONE_ON, "gate 2");
        // "Wissel"-zinnen kwamen bij een relais met die naam uit.
        hears(matcher, "toggle night vision", VoiceAction.NIGHT_VISION_TOGGLE, null);
        hears(matcher, "toggle radar", VoiceAction.THREAT_SCAN_TOGGLE, null);
        hears(matcher, "toggle escort", VoiceAction.ESCORT_TOGGLE, null);
        // Functies zonder zin.
        hears(matcher, "stop illusions", VoiceAction.ILLUSION_STOP, null);
        hears(matcher, "fake wall", VoiceAction.ILLUSION_WALL, null);
        hears(matcher, "cloak", VoiceAction.ILLUSION_CLOAK, null);
        hears(matcher, "cable x-ray", VoiceAction.CABLE_XRAY, null);
        hears(matcher, "power flow", VoiceAction.POWER_FLOW, null);
        hears(matcher, "next formation", VoiceAction.DRONE_FORMATION, null);
        hears(matcher, "arm the laser cannon", VoiceAction.LASER_CANNON_ON, null);
        hears(matcher, "laser cannon off", VoiceAction.LASER_CANNON_OFF, null);
        hears(matcher, "open arsenal", VoiceAction.OPEN_ARSENAL, null);
        hears(matcher, "open satellite", VoiceAction.OPEN_SATELLITE, null);
        hears(matcher, "open the datacenter", VoiceAction.OPEN_DATACENTER, null);
        hears(matcher, "voice off", VoiceAction.SPEECH_OFF, null);
        hears(matcher, "transfer ownership", VoiceAction.AUTHORIZE_TRANSFER, null);
        // Wat goed ging, blijft goed.
        hears(matcher, "night vision on", VoiceAction.NIGHT_VISION_ON, null);
        hears(matcher, "it's too dark", VoiceAction.NIGHT_VISION_ON, null);
        hears(matcher, "coordinates", VoiceAction.SAY_POSITION, null);
        hears(matcher, "next song", VoiceAction.MUSIC_NEXT, null);
        hears(matcher, "take me to my waypoint", VoiceAction.TRANSPORT_AUTOPILOT, null);
        hears(matcher, "take me to the diamond mine", VoiceAction.NAVIGATE_TO, "diamond mine");
        helper.succeed();
    }
}
