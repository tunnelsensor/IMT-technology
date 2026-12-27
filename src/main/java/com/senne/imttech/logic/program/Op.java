package com.senne.imttech.logic.program;

import java.util.Locale;
import org.jetbrains.annotations.Nullable;

/**
 * Alle blokjes die je in een diagram kunt gebruiken, met hun naam in de code (Python-achtig, jouw
 * diagram-taal van 7 oktober). Er zijn vijf soorten:
 * <ul>
 *   <li><b>triggers</b> ("when ..."): waar een diagram mee begint;</li>
 *   <li><b>def</b>: je eigen blok, een rijtje acties met een naam (jouw wens: "functions, zodat je
 *       meerdere triggers hetzelfde kunt laten doen"); je gebruikt het met {@code naam()} (CALL);</li>
 *   <li><b>if</b>: een keuze met een "yes"- en een "no"-uitgang;</li>
 *   <li><b>acties</b>: wat de server doet (een relais aan, wachten, een alarm...);</li>
 *   <li><b>namen</b> (variabelen, hoofdstuk 20): {@code count = count + 1}, of helemaal links
 *       {@code count = 0} voor het hele programma.</li>
 * </ul>
 * Elk blokje zegt welke gegevens het nodig heeft: een naam (tekst tussen aanhalingstekens) en/of
 * een getal (seconden, blokken of procent), of (hoofdstuk 23) een rijtje waarden zoals {@code goto(x, y, z)}.
 * Niet elk blokje werkt in elke soort programma: zie {@link #allowedIn}.
 */
public enum Op {
    // ---------------------------------------------------------------- Triggers
    KEYCARD(Kind.TRIGGER, "keycard", Arg.DEVICE, Arg.NONE, "A keycard is held against this reader"),
    CODEPANEL(Kind.TRIGGER, "codepanel", Arg.DEVICE, Arg.NONE, "Someone types a code on this panel"),
    /** {@code when button("Doorbell"):} (hoofdstuk 38): iemand drukt op een netwerkknop. */
    BUTTON(Kind.TRIGGER, "button", Arg.DEVICE, Arg.NONE, "Someone presses this network button"),
    /** {@code when lever("Night mode"):} (hoofdstuk 38): iemand zet een netwerkhendel om; lever.on zegt hoe hij nu staat. */
    LEVER(Kind.TRIGGER, "lever", Arg.DEVICE, Arg.NONE, "Someone flips this network lever (lever.on: is it on now?)"),
    /** {@code when request("Gate"):} (hoofdstuk 49): een toegangsverzoek bij een Auth Console kreeg zijn antwoord. */
    REQUEST(Kind.TRIGGER, "request", Arg.DEVICE, Arg.NONE, "Someone asked for access at this Auth Console and got an answer "
            + "(request.accepted: yes or no)"),
    TURNED_ON(Kind.TRIGGER, "turned_on", Arg.DEVICE, Arg.NONE, "This relay (or laser, dome, turret) is switched on"),
    TURNED_OFF(Kind.TRIGGER, "turned_off", Arg.DEVICE, Arg.NONE, "This relay (or laser, dome, turret) is switched off"),
    EVERY(Kind.TRIGGER, "every", Arg.NONE, Arg.NUMBER, "Every so many seconds"),
    /** {@code when started:} (hoofdstuk 23): een robotprogramma begint. Zonder haakjes: er hoort niets bij. */
    STARTED(Kind.TRIGGER, "started", Arg.NONE, Arg.NONE, "The robot (or drone) is switched on (or gets this program). An RC car: you press Start"),
    /**
     * {@code when ordered("attack"):} (hoofdstuk 23): de server geeft deze robot een opdracht met order(...). Bij een RC
     * Car (hoofdstuk 113) komt de opdracht van zijn Storage Interface: {@code when ordered("fetch"):} (iemand bestelde
     * iets) of {@code when ordered("store"):} (iemand legde iets in om op te bergen).
     */
    ORDERED(Kind.TRIGGER, "ordered", Arg.TEXT, Arg.NONE, "The server gives this robot (or drone) an order with order(...). An RC car: "
            + "its Storage Interface asks it to fetch (when ordered(\"fetch\"):) or to store (when ordered(\"store\"):) an item"),
    /**
     * Hoofdstuk 60: de zintuigen van een bewaker, voor je eigen robots en drones (zie bot/BotAlert). {@code when spotted:}
     * hoorde erbij tot hoofdstuk 137 (jouw antwoord: "de dingen when spotted moeten weg"): een robot ziet je nu alleen met
     * een Scan die zijn code leest, met {@code read(scanPin)}. Een oud programma krijgt zijn {@code when spotted:} als
     * commentaar (CodeUpgrade), en in nieuwe code zegt de controle wat je in de plaats schrijft (ScriptParser).
     */
    HEARD(Kind.TRIGGER, "heard", Arg.NONE, Arg.NONE, "The robot (or drone) hears a noise: a shot, an explosion, a block, running, a door or a fall (sound.x/y/z, sound.kind)"),
    BODY_SEEN(Kind.TRIGGER, "body_seen", Arg.NONE, Arg.NONE, "The robot (or drone) sees a body: a fallen soldier, a handcuffed one or a downed robot (body.x/y/z)"),
    /** {@code when message("intruder"):} (hoofdstuk 23): een robot stuurt de server een bericht met send(...). */
    MESSAGE(Kind.TRIGGER, "message", Arg.TEXT, Arg.NONE, "One of your robots or drones sends this message with send(...)"),
    /** {@code when training_started("Bootcamp"):} (hoofdstuk 26): een training begint (na het aftellen). */
    TRAINING_STARTED(Kind.TRIGGER, "training_started", Arg.TEXT, Arg.NONE, "This training starts (after the countdown)"),
    /** {@code when training_hit("Bootcamp"):}: de trainee is geraakt (lives is nu een minder). */
    TRAINING_HIT(Kind.TRIGGER, "training_hit", Arg.TEXT, Arg.NONE, "The trainee of this training is hit"),
    /** {@code when training_ended("Bootcamp"):}: de training is voorbij (passed zegt of hij geslaagd is). */
    TRAINING_ENDED(Kind.TRIGGER, "training_ended", Arg.TEXT, Arg.NONE, "This training is over (passed or not)"),
    /** {@code when squad_down("Wave 1"):} (hoofdstuk 26): elke robot en drone van die squad ligt neer (of is kapot). */
    SQUAD_DOWN(Kind.TRIGGER, "squad_down", Arg.TEXT, Arg.NONE, "Every robot and drone of this squad is down, out of power or destroyed"),
    /**
     * {@code when logged:} (hoofdstuk 138): er komt een nieuwe regel in het logboek van de kern ({@code log.text},
     * {@code log.kind}). Niet na een regel van een diagram of robot zelf, of een alarm (soort LOGIC en ALARM): anders kon
     * een diagram zichzelf eindeloos starten.
     */
    LOGGED(Kind.TRIGGER, "logged", Arg.NONE, Arg.NONE, "A new line in the log: log.text, log.kind. flag(...) marks it"),
    /**
     * {@code when device_offline:} (hoofdstuk 151): een apparaat van de kern verliest zijn verbinding of stroom
     * ({@code device.name}, {@code device.status}). Een apparaat dat je zelf uitzette, telt niet.
     */
    DEVICE_OFFLINE(Kind.TRIGGER, "device_offline", Arg.NONE, Arg.NONE, "A device lost power or its network: device.name, device.status"),
    /** {@code when entry:}: een gebeurtenis om zelf te loggen (log.text, log.kind). */
    ENTRY_EVENT(Kind.TRIGGER, "entry", Arg.NONE, Arg.NONE, "Someone used a reader, panel, button or lever of this system: log.text, log.kind"),
    /** {@code when connected:}: een gebeurtenis om zelf te loggen (log.text, log.kind). */
    CONNECTED(Kind.TRIGGER, "connected", Arg.NONE, Arg.NONE, "Someone logged in or connected (core, computer, phone, glasses, from far away): log.text, log.kind"),
    /** {@code when weird_connection:}: een gebeurtenis om zelf te loggen (log.text, log.kind). */
    WEIRD_CONNECTION(Kind.TRIGGER, "weird_connection", Arg.NONE, Arg.NONE, "A strange connection: an unknown laptop on a cable, a back door, something sent out, a break-in on a computer or phone: log.text, log.kind"),
    /** {@code when wrong_password:}: een gebeurtenis om zelf te loggen (log.text, log.kind). */
    WRONG_PASSWORD(Kind.TRIGGER, "wrong_password", Arg.NONE, Arg.NONE, "Someone typed a wrong password, code or PIN: log.text, log.kind"),
    /** {@code when too_many_passwords:}: een gebeurtenis om zelf te loggen (log.text, log.kind). */
    TOO_MANY_PASSWORDS(Kind.TRIGGER, "too_many_passwords", Arg.NONE, Arg.NONE, "Several wrong passwords shortly after each other: log.text, log.kind"),
    /** {@code when trap_opened:}: een gebeurtenis om zelf te loggen (log.text, log.kind). */
    TRAP_OPENED(Kind.TRIGGER, "trap_opened", Arg.NONE, Arg.NONE, "Someone opened a trap file: log.text, log.kind"),
    /** {@code when file_copied:}: een gebeurtenis om zelf te loggen (log.text, log.kind). */
    FILE_COPIED(Kind.TRIGGER, "file_copied", Arg.NONE, Arg.NONE, "Someone copied a file or program to an SD card: log.text, log.kind"),
    /** {@code when program_installed:}: een gebeurtenis om zelf te loggen (log.text, log.kind). */
    PROGRAM_INSTALLED(Kind.TRIGGER, "program_installed", Arg.NONE, Arg.NONE, "Someone installed a program from an SD card: log.text, log.kind"),
    /** {@code when system_changed:}: een gebeurtenis om zelf te loggen (log.text, log.kind). */
    SYSTEM_CHANGED(Kind.TRIGGER, "system_changed", Arg.NONE, Arg.NONE, "The system changed: password, IP, backup, merge, forward or owner: log.text, log.kind"),
    /** {@code when changed:}: een gebeurtenis om zelf te loggen (log.text, log.kind). */
    CHANGED(Kind.TRIGGER, "changed", Arg.NONE, Arg.NONE, "A device, camera, diagram, keycard or setting was changed: log.text, log.kind"),
    /** {@code when zone_changed:}: een gebeurtenis om zelf te loggen (log.text, log.kind). */
    ZONE_CHANGED(Kind.TRIGGER, "zone_changed", Arg.NONE, Arg.NONE, "The protected zone changed: log.text, log.kind"),
    /** {@code when emergency:}: een gebeurtenis om zelf te loggen (log.text, log.kind). */
    EMERGENCY(Kind.TRIGGER, "emergency", Arg.NONE, Arg.NONE, "Fire, heat, a burned part or a blast: log.text, log.kind"),
    /**
     * {@code when seen:} (hoofdstuk 146): een bewakingscamera met een face chip ziet een speler ({@code seen.name},
     * {@code seen.trusted}, {@code seen.camera}). Het diagram beslist zelf met if/else wie erdoor mag.
     */
    SEEN(Kind.TRIGGER, "seen", Arg.NONE, Arg.NONE, "A camera with a face chip sees a player: seen.name, seen.trusted, seen.camera"),
    /** {@code when recognized:} (hoofdstuk 146): een camera met een AI chip herkent zelf een speler (recognized.name, .trusted, .camera). */
    RECOGNIZED(Kind.TRIGGER, "recognized", Arg.NONE, Arg.NONE, "A camera with an AI chip recognizes a player: recognized.name, recognized.trusted, recognized.camera"),
    /**
     * {@code when network_intrusion:} (hoofdstuk 148): iemand hangt een Hacking Laptop aan een open netwerk- of PoE-kabel van
     * dit netwerk. {@code intrusion.result} zegt hoe het afliep ("refused": het MAC-filter hield hem tegen, "joined", of
     * "copied": hij kwam binnen met het nagemaakte MAC van een apparaat), {@code intrusion.mac} wat zijn MAC-adres was en
     * {@code intrusion.x/y/z} waar de kabel ligt. Nooit wie het was: een netwerk weet dat niet.
     */
    NETWORK_INTRUSION(Kind.TRIGGER, "network_intrusion", Arg.NONE, Arg.NONE, "Someone taps a cable of this network with a laptop: "
            + "intrusion.result (refused, joined, copied), intrusion.mac, intrusion.x/y/z"),
    /** {@code when installed:} (hoofdstuk 133): malware is op een kern geïnstalleerd en begint te werken (na een tijdje). */
    INSTALLED(Kind.TRIGGER, "installed", Arg.NONE, Arg.NONE, "Malware: it is installed on someone's core and starts working "
            + "(malware is slow: this comes a while after installing)"),
    /**
     * {@code when password_typed:} (hoofdstuk 133): de keylogger. Iemand typte het wachtwoord van deze kern om van ver in te
     * loggen (laptop, telefoon), of zette een nieuw wachtwoord; {@code typed_password} is wat hij typte.
     */
    PASSWORD_TYPED(Kind.TRIGGER, "password_typed", Arg.NONE, Arg.NONE, "Malware: someone typed the password of this core "
            + "(to log in from far away, or a new one): typed_password"),

    // ---------------------------------------------------------------- Je eigen blokjes (functies)
    /** Een eigen blok: in de code {@code def open_lab():} met de acties eronder. De tekst is de naam. */
    DEF(Kind.DEF, "def", Arg.NAME, Arg.NONE, "Your own block: steps with a name. Use them in any when with name()"),
    /** Een eigen blok gebruiken: in de code {@code open_lab()}. De tekst is de naam van de def. */
    CALL(Kind.ACTION, "call", Arg.NAME, Arg.NONE, "Do all the steps of one of your defs here"),

    // ---------------------------------------------------------------- Keuze
    IF(Kind.IF, "if", Arg.NONE, Arg.NONE, "Check something: go on at yes or no"),

    // ---------------------------------------------------------------- Acties
    ON(Kind.ACTION, "on", Arg.DEVICE, Arg.NONE, "Switch a relay (or laser, dome, turret) on"),
    OFF(Kind.ACTION, "off", Arg.DEVICE, Arg.NONE, "Switch it off"),
    TOGGLE(Kind.ACTION, "toggle", Arg.DEVICE, Arg.NONE, "Switch it on if it is off, off if it is on"),
    PULSE(Kind.ACTION, "pulse", Arg.DEVICE, Arg.OPTIONAL_NUMBER, "Switch it on for a few seconds"),
    WAIT(Kind.ACTION, "wait", Arg.NONE, Arg.NUMBER, "Wait a few seconds before going on"),
    ACCEPT(Kind.ACTION, "accept", Arg.NONE, Arg.NONE, "Green light and a beep on the reader or panel"),
    DENY(Kind.ACTION, "deny", Arg.NONE, Arg.NONE, "Red light and a buzz on the reader or panel"),
    SAY(Kind.ACTION, "say", Arg.TEXT, Arg.NONE, "I.M.T tells the owner something"),
    ALARM(Kind.ACTION, "alarm", Arg.TEXT, Arg.NONE, "Alarm: I.M.T warns the owner and the security hunts the player"),
    LOG(Kind.ACTION, "log", Arg.TEXT, Arg.NONE, "Write a line in the security log"),
    /** {@code flag("Wrong password")} (hoofdstuk 138): in een {@code when logged:} die regel markeren (rood in Logs). */
    FLAG(Kind.ACTION, "flag", Arg.TEXT, Arg.NONE, "In when logged: the line turns red, I.M.T warns you"),
    /**
     * {@code playsound("siren", "Speaker 1")} of {@code playsound("siren", "all")} (hoofdstuk 136): een speaker speelt
     * een geluid uit de map sounds in Files van de kern, één keer; "default" is de ingebouwde sirene. Zonder speaker:
     * alle speakers. Het script wacht niet. Beide waarden mogen berekend zijn ({@code f"Speaker {i}"}). De waarden staan
     * in expr.
     */
    PLAYSOUND(Kind.ACTION, "playsound", Arg.VALUES, Arg.NONE, "A speaker plays a sound from the folder sounds in Files (\"default\" = "
            + "the built-in siren), once. \"all\" = every speaker. Your script does not wait"),
    /**
     * {@code playtext("Alarm armed", "all")} (hoofdstuk 136): een speaker zegt deze zin met de stem van I.M.T. Wie de stem
     * niet heeft, ziet de zin in de chat. Het script wacht niet.
     */
    PLAYTEXT(Kind.ACTION, "playtext", Arg.VALUES, Arg.NONE, "A speaker says this text with the I.M.T voice (players without "
            + "the voice see it in the chat). \"all\" = every speaker. Your script does not wait"),

    /**
     * {@code port("Switch 1", 3, false)} (hoofdstuk 148, jouw lockdown): één poort van een Network Switch aan of uit. De
     * poorten tel je zoals in Devices: 1 voor, 2 achter, 3 rechts, 4 links, 5 boven, 6 onder. De waarden staan in expr.
     */
    PORT(Kind.ACTION, "port", Arg.VALUES, Arg.NONE, "Switch one port (1-6) of a Network Switch on or off: port(\"Switch 1\", 3, false). "
            + "Your lockdown: cut off the cable of an intruder"),

    // ---------------------------------------------------------------- Een robot (hoofdstuk 23) of drone (hoofdstuk 25)
    /** {@code forward(3)}: zoveel blokken vooruit, blok voor blok. */
    FORWARD(Kind.ACTION, "forward", Arg.NONE, Arg.NUMBER, "Walk (a drone: fly, a car: drive) this many blocks forward"),
    /** {@code back(1)}: zoveel blokken achteruit (hij blijft dezelfde kant op kijken). */
    BACK(Kind.ACTION, "back", Arg.NONE, Arg.NUMBER, "Walk (or fly, or drive) this many blocks backwards (still looking the same way)"),
    TURN_LEFT(Kind.ACTION, "turn_left", Arg.NONE, Arg.NONE, "Turn a quarter to the left"),
    TURN_RIGHT(Kind.ACTION, "turn_right", Arg.NONE, Arg.NONE, "Turn a quarter to the right"),
    /** {@code up(3)} (hoofdstuk 25): een drone vliegt zoveel blokken omhoog. */
    UP(Kind.ACTION, "up", Arg.NONE, Arg.NUMBER, "Fly this many blocks up (only a drone can)"),
    /** {@code down(1)}: zoveel blokken omlaag, niet door de grond. */
    DOWN(Kind.ACTION, "down", Arg.NONE, Arg.NUMBER, "Fly this many blocks down (not through the ground)"),
    /** {@code goto(x, y, z)}: naar een plek lopen (alleen met de Pathfinding-module). De waarden staan in expr. */
    GOTO(Kind.ACTION, "goto", Arg.VALUES, Arg.NONE, "Walk (or fly) to a place: goto(x, y, z). Needs the Pathfinding module"),
    /** {@code charge()} of {@code charge(80)}: naar het dock, laden tot zoveel procent, en terug. */
    CHARGE(Kind.ACTION, "charge", Arg.NONE, Arg.OPTIONAL_NUMBER, "Go to the dock, charge (to 100%, or charge(80)) and come back"),
    /** {@code stop()}: zichzelf uitzetten; hij gaat naar zijn dock en blijft daar. */
    STOP(Kind.ACTION, "stop", Arg.NONE, Arg.NONE, "Switch yourself off: go back to the dock and stay there (an RC car: stop its program here)"),
    /** {@code write(laserPin, true)}: een pin aan of uit zetten (of een filter geven). De waarden (pin, waarde) staan in expr. */
    WRITE(Kind.ACTION, "write", Arg.VALUES, Arg.NONE, "Switch the module on a pin on or off: write(laserPin, true)"),
    /**
     * {@code aim(x, y, z)}: de wapens richten op die plek, of {@code aim()}: weer op wie de Scan ziet (jouw antwoord van 19
     * oktober: "richten op wat ik kies"). De waarden staan in expr.
     */
    AIM(Kind.ACTION, "aim", Arg.VALUES, Arg.NONE, "Point its weapons at a place: aim(x, y, z). aim() points them at whom the Scan sees again"),
    /**
     * {@code send("intruder")}: een bericht naar de server; daar begint {@code when message("intruder"):}. In malware
     * (hoofdstuk 133): naar wie de malware maakte, op zijn I.M.T-bril en in Messages op zijn kern.
     */
    SEND(Kind.ACTION, "send", Arg.TEXT, Arg.NONE, "Send the server a message: its when message(...) starts. "
            + "Malware: send it to yourself (your I.M.T glasses and Messages)"),

    // ---------------------------------------------------------------- Malware (hoofdstuk 133) en het logboek nakijken
    /** {@code backdoor()}: een achterdeur: wie de malware maakte, logt van ver in zonder het wachtwoord. */
    BACKDOOR(Kind.ACTION, "backdoor", Arg.NONE, Arg.NONE, "Malware: open a back door. You (who made it) can log in from far "
            + "away with the Hacking Laptop without the password, as long as the malware is there"),
    /** {@code disable("turrets", 30)}: een deel van de beveiliging een tijdje uit (turrets, lasers, cameras, drones). */
    DISABLE(Kind.ACTION, "disable", Arg.TEXT, Arg.NUMBER, "Malware: switch part of the security off for a while: "
            + "disable(\"turrets\", 30). Also \"lasers\", \"cameras\" and \"drones\""),
    /** {@code steal_file("/home/sam/notes.txt")}: de tekst van een bestand naar jou sturen. */
    STEAL_FILE(Kind.ACTION, "steal_file", Arg.TEXT, Arg.NONE, "Malware: send yourself the text of a file on this core: "
            + "steal_file(\"/home/sam/notes.txt\")"),
    /** {@code wipe("/home/sam/notes.txt")}: een bestand of map wissen (security.conf niet). */
    WIPE(Kind.ACTION, "wipe", Arg.TEXT, Arg.NONE, "Malware: delete a file or folder on this core (not security.conf)"),
    /** {@code spread()}: de worm. Elke SD-kaart die daarna in deze kern komt, krijgt de malware verstopt mee. */
    SPREAD(Kind.ACTION, "spread", Arg.NONE, Arg.NONE, "Malware: be a worm. Every SD card put into this core from now on gets "
            + "this malware hidden in its programs"),

    // ---------------------------------------------------------------- Een RC Car (hoofdstuk 108)
    /**
     * {@code mine()}: het blok vóór de auto breken (jouw wens: "breek voor jou, stap naar voor, breek boven jou"), op de
     * hoogte van zijn arm. Wat eruit valt, gaat in zijn kofferbak. Sinds hoofdstuk 113 zonder getal (jouw keuze: de arm
     * "gebruik je vanaf nu ook voor het minen van 1+ block range"): hoger breken doe je met {@code arm_up()}, verder weg
     * door ernaartoe te rijden.
     */
    MINE(Kind.ACTION, "mine", Arg.NONE, Arg.NONE, "Break the block in front of the car, at the height of its arm: it goes into its trunk"),
    /** {@code mine_up()}: het blok boven de auto. */
    MINE_UP(Kind.ACTION, "mine_up", Arg.NONE, Arg.NONE, "Break the block above the car (needs an RC Robot Arm)"),
    /** {@code mine_down()}: het blok onder de auto: hij zakt dan in het gat. Alleen met een RC Robot Arm (hoofdstuk 118). */
    MINE_DOWN(Kind.ACTION, "mine_down", Arg.NONE, Arg.NONE, "Break the block under the car: it drops into the hole (needs an RC Robot Arm)"),
    /**
     * {@code place()}: een blok uit zijn kofferbak vóór de auto zetten (het eerste dat hij vindt), of
     * {@code place("cobblestone")}: dat soort blok. De waarde staat in expr.
     */
    PLACE(Kind.ACTION, "place", Arg.VALUES, Arg.NONE, "Put a block from its trunk in front of the car. place(\"dirt\") takes that kind"),
    /** {@code place_up()}: een blok boven de auto zetten (een plafond). */
    PLACE_UP(Kind.ACTION, "place_up", Arg.VALUES, Arg.NONE, "Put a block from its trunk above the car"),
    /** {@code place_down()}: een blok onder zichzelf zetten: de auto komt één blok hoger te staan (zoals jij een pilaar bouwt). */
    PLACE_DOWN(Kind.ACTION, "place_down", Arg.VALUES, Arg.NONE, "Put a block under the car: it ends one block higher (a pillar)"),
    /** {@code harvest()}: het volgroeide gewas vóór de auto oogsten (hoofdstuk 141, alleen een farming RC Car). */
    HARVEST(Kind.ACTION, "harvest", Arg.NONE, Arg.NONE, "Harvest the crop in front of the car, also a young one: ask car.crop_ready first to wait (farming RC Car only)"),
    /** {@code collect()}: wat er rond de auto op de grond ligt, gaat in zijn kofferbak. */
    COLLECT(Kind.ACTION, "collect", Arg.NONE, Arg.NONE, "Pick up the items that lie around the car"),
    /** {@code unload()}: de kofferbak leegmaken in de kist vóór de auto (geen kist: op de grond voor hem). */
    UNLOAD(Kind.ACTION, "unload", Arg.NONE, Arg.NONE, "Empty the trunk into the chest in front of the car (no chest: onto the ground)"),
    /**
     * {@code arm_up()} (hoofdstuk 113, jouw keuze: een arm die je programmeert, "en deze gebruik je vanaf nu ook voor het
     * minen van 1+ block range"): de arm met de boor gaat één blok omhoog (of {@code arm_up(2)}: twee). Alles wat de auto
     * vóór zich doet ({@code mine()}, {@code place()}, {@code block()}, een kist) doet hij dan op die hoogte. Sinds
     * hoofdstuk 121 tot vijf blokken hoog ({@link #MAX_ARM}).
     */
    ARM_UP(Kind.ACTION, "arm_up", Arg.NONE, Arg.OPTIONAL_NUMBER, "Raise the arm of the car one block (arm_up(2): two), up to 5 blocks. What the car "
            + "does in front of it (mine, place, block(), a chest) happens at that height. Needs an RC Robot Arm"),
    /** {@code arm_down()}: de arm één blok omlaag (of {@code arm_down(2)}). Alleen met een RC Robot Arm (hoofdstuk 118). */
    ARM_DOWN(Kind.ACTION, "arm_down", Arg.NONE, Arg.OPTIONAL_NUMBER, "Lower the arm of the car one block (arm_down(2): two). Needs an RC Robot Arm"),
    /**
     * {@code take("iron_ingot", 8)} (hoofdstuk 113): uit de kist vóór de auto (op de hoogte van zijn arm) in zijn
     * kofferbak. {@code take("iron_ingot")}: alles van dat soort; {@code take()}: alles wat erin zit. De waarden staan in
     * expr.
     */
    TAKE(Kind.ACTION, "take", Arg.VALUES, Arg.NONE, "Take items out of the chest in front of the car into its trunk: take(\"iron_ingot\", 8). "
            + "take(\"iron_ingot\") takes all of that kind, take() everything"),
    /** {@code put("iron_ingot", 8)}: uit zijn kofferbak in de kist vóór de auto. {@code put()}: alles. */
    PUT(Kind.ACTION, "put", Arg.VALUES, Arg.NONE, "Put items from the trunk into the chest in front of the car: put(\"iron_ingot\", 8). "
            + "put(\"iron_ingot\") puts all of that kind, put() everything"),
    /**
     * {@code check()}: in de kist vóór de auto kijken. Zijn Storage Interface onthoudt dan wat erin zit (jouw wens: "de
     * interface weet de dingen door de sensors of doordat de robot dit gecheckt heeft").
     */
    CHECK(Kind.ACTION, "check", Arg.NONE, Arg.NONE, "Look into the chest in front of the car: its Storage Interface remembers what is in it"),

    // ---------------------------------------------------------------- De server geeft robots opdrachten (hoofdstuk 23)
    /**
     * {@code order("Guard 1", "attack")} of {@code order("Guard 1", "attack", x, y, z)}: de robot begint zijn
     * {@code when ordered("attack"):}. De waarden staan in expr.
     */
    ORDER(Kind.ACTION, "order", Arg.VALUES, Arg.NONE, "Give a robot (or drone) an order: its when ordered(...) starts"),
    ACTIVATE(Kind.ACTION, "activate", Arg.ROBOT, Arg.NONE, "Switch a robot, drone or squad on: it leaves its dock"),
    DEACTIVATE(Kind.ACTION, "deactivate", Arg.ROBOT, Arg.NONE, "Switch a robot, drone or squad off: it goes back to its dock"),
    // Hoofdstuk 154: een training eindig je zelf vanuit je script (de end goal is een netwerkknop met when button("endgoal"):).
    ENDGAME(Kind.ACTION, "endGame", Arg.NONE, Arg.NONE, "End the training that runs on this core: the trainee passed, and the report is made"),
    RAPORTLOG(Kind.ACTION, "raportLog", Arg.TEXT, Arg.NONE, "Add a line to the report of the training that runs on this core"),

    // ---------------------------------------------------------------- Namen (variabelen, hoofdstuk 20)
    /**
     * {@code count = count + 1} in een when of def: een naam een waarde geven. De tekst is de naam,
     * {@code expr} van het blokje de waarde (als nette code).
     */
    SET(Kind.SET, "set", Arg.VARIABLE, Arg.NONE, "Give a name a value, like count = count + 1"),
    /**
     * {@code count = 0} helemaal links: een naam voor het hele programma (alle whens en defs). Hij
     * houdt zijn waarde tussen de runs, zolang de server draait. Een wortel zonder uitgangen.
     */
    GLOBAL(Kind.SET, "var", Arg.VARIABLE, Arg.NONE, "A name for the whole program, at the left edge, like count = 0"),

    // ---------------------------------------------------------------- Lussen (hoofdstuk 20, de for-lus: 16 oktober)
    /**
     * {@code for i in range(3):} (jouw wens van 16 oktober: "zoals een for loop, zodat je je variable i ook kunt
     * gebruiken"): de stappen erin één keer voor elk getal van het bereik, met dat getal in de naam. De tekst is de
     * naam ({@code i}), {@code expr} het bereik als code: {@code 3} (0, 1, 2) of {@code 1, 4} (1, 2, 3). Uitgang YES =
     * "do", NEXT = "after". Hij kwam in de plaats van {@code repeat(3):}.
     */
    FOR(Kind.LOOP, "for", Arg.NONE, Arg.NONE, "Count: do the steps inside once for every number, like for i in range(3):"),
    /**
     * {@code while count < 3:} de stappen erin zolang de voorwaarde klopt. De tekst is de voorwaarde. {@code while true:}
     * gaat door tot een break (dat was vroeger {@code forever:}).
     */
    WHILE(Kind.LOOP, "while", Arg.NONE, Arg.NONE, "Do the steps inside as long as the check is true (while true: until break)"),
    /** {@code break}: meteen uit de binnenste lus, en verder met wat na die lus komt. */
    BREAK(Kind.ACTION, "break", Arg.NONE, Arg.NONE, "Stop the loop you are in, and go on after it");

    /** Wat voor blokje. SET = een naam een waarde geven (SET en GLOBAL); LOOP = een lus. */
    public enum Kind { TRIGGER, DEF, IF, ACTION, SET, LOOP }

    /**
     * Wat voor gegevens. DEVICE, TEXT, ROBOT (de naam van een robot) en NAME (van een def) zijn tekst,
     * NUMBER een getal (seconden, blokken of procent: zie {@link #unit}), VARIABLE de naam van een variabele
     * (de waarde staat dan apart, als code). VALUES (hoofdstuk 23) is een rijtje waarden met komma's ertussen,
     * zoals {@code goto(x, y, z)}: dat staat helemaal als code in {@code expr}.
     */
    public enum Arg { NONE, DEVICE, TEXT, ROBOT, NAME, NUMBER, OPTIONAL_NUMBER, VARIABLE, VALUES }

    /** Zo lang mag een tekst (say, alarm, log) of een naam hooguit zijn. */
    public static final int MAX_TEXT = 80;
    /**
     * Zo hoog komt de arm van een RC Car hooguit: 0 = het blok vóór hem, 5 = vijf blokken hoger, dus zes blokken boven
     * elkaar (hoofdstuk 121, jouw wens: "een rc car arm moet tot 5 blokken hoog kunnen gaan, dit maakt dat je een kamer
     * of gang simpeler kunt uitminen"; van hoofdstuk 113 tot dan was het 2). Het model van de auto heeft een stuk mast
     * per blok (RcCarModel).
     */
    public static final int MAX_ARM = 5;

    private final Kind kind;
    private final String code;
    private final Arg text;
    private final Arg number;
    private final String help;

    Op(Kind kind, String code, Arg text, Arg number, String help) {
        this.kind = kind;
        this.code = code;
        this.text = text;
        this.number = number;
        this.help = help;
    }

    public Kind kind() {
        return kind;
    }

    /** De naam in de code: {@code keycard}, {@code pulse}... */
    public String code() {
        return code;
    }

    /** Wat voor tekst dit blokje nodig heeft (een apparaat, een bericht), of NONE. */
    public Arg textArg() {
        return text;
    }

    /** Of dit blokje een getal heeft: NUMBER (moet), OPTIONAL_NUMBER (mag) of NONE. */
    public Arg numberArg() {
        return number;
    }

    /** Uitleg in het Engels (in het blokjes-palet en bij fouten). */
    public String help() {
        return help;
    }

    public boolean isTrigger() {
        return kind == Kind.TRIGGER;
    }

    /**
     * Begint hier een rij blokjes (een trigger of een def)? Daar komt nooit een draadje in, en een
     * rij die niet aan zo'n begin hangt, ligt los.
     */
    public boolean isRoot() {
        return kind == Kind.TRIGGER || kind == Kind.DEF || this == GLOBAL;
    }

    /** Het blokje met deze naam in de code, of null. */
    public static @Nullable Op byCode(String code) {
        for (Op op : values()) {
            if (op.code.equals(code)) {
                return op;
            }
        }
        return null;
    }

    /** Het blokje met deze naam zoals we hem opslaan (de enum-naam), of null. */
    public static @Nullable Op byName(String name) {
        try {
            return valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Wat het getal van dit blokje telt: "seconds" (wait, pulse, every), "blocks" (forward, back, up, down, de arm) of "percent" (charge). */
    public String unit() {
        return switch (this) {
            case FORWARD, BACK, UP, DOWN, ARM_UP, ARM_DOWN -> "blocks";
            case CHARGE -> "percent";
            default -> "seconds";
        };
    }

    /** Het kleinste en grootste getal dat dit blokje aanneemt. */
    public double minNumber() {
        return switch (this) {
            case EVERY, FORWARD, BACK, UP, DOWN, CHARGE, ARM_UP, ARM_DOWN, DISABLE -> 1;
            default -> 0.05;
        };
    }

    public double maxNumber() {
        return switch (this) {
            case EVERY -> 3600;
            case DISABLE -> 300; // hoofdstuk 133: hooguit 5 minuten
            case WAIT -> 600;
            case FORWARD, BACK, UP, DOWN -> 64;
            // Zo hoog komt de arm van een RC Car (hoofdstuk 121): vijf blokken boven het blok vóór hem, dus zes kisten hoog.
            case ARM_UP, ARM_DOWN -> MAX_ARM;
            case CHARGE -> 100;
            default -> 60;
        };
    }

    /** Als het getal weggelaten mag worden (pulse, charge), is dit de standaard. */
    public double defaultNumber() {
        return this == CHARGE ? 100 : 1;
    }

    /** Een voorbeeldgetal voor in een lijstje met suggesties: every(10), wait(2), pulse("...", 3), forward(3). */
    public int exampleNumber() {
        return switch (this) {
            case EVERY -> 10;
            case WAIT -> 2;
            case PULSE, FORWARD -> 3;
            case DISABLE -> 30;
            case UP -> 2;
            case CHARGE -> 80;
            default -> 1;
        };
    }

    /** Een voorbeeld van de tekst van dit blokje: een bericht, een opdracht, een robot. */
    public String textExample() {
        return switch (this) {
            case ALARM -> "Intruder!";
            case LOG -> "Door opened";
            case ORDERED -> "attack";
            case MESSAGE, SEND -> "intruder";
            case TRAINING_STARTED, TRAINING_HIT, TRAINING_ENDED -> "Bootcamp";
            case SQUAD_DOWN -> "Wave 1";
            case ACTIVATE, DEACTIVATE -> "Guard 1";
            case RAPORTLOG -> "Reached the vault";
            case DISABLE -> "turrets";
            case STEAL_FILE, WIPE -> "/home/notes.txt";
            case FLAG -> "Wrong password";
            default -> "Someone is at the door";
        };
    }

    /**
     * Een trigger zonder gegevens ({@code started}) schrijf je zonder haakjes: {@code when started:}.
     */
    public boolean withoutBrackets() {
        return isTrigger() && text == Arg.NONE && number == Arg.NONE;
    }

    /**
     * Een voorbeeld van hoe je dit blokje in de code schrijft. De {@code |} is waar de cursor komt
     * (tussen de aanhalingstekens): {@code on("|")}, {@code pulse("|", 3)}, {@code wait(2)},
     * {@code accept()}, {@code goto(|)}. De lijstjes van Ctrl+Spatie lezen dit, zodat een nieuw blokje daar
     * vanzelf in komt. Niet voor DEF, CALL en IF: die zien er anders uit.
     */
    public String example() {
        return example(true);
    }

    /**
     * Het voorbeeld zoals Tab het invult (16 november, jouw wens: "overal waar een voorbeeldgetal staat zoals wait(2) ...
     * tussen de haakjes zonder getal"): het voorbeeldgetal valt weg, en de cursor ({@code |}) komt op zijn plek:
     * {@code wait(|)}, {@code every(|)}, {@code charge(|)}. Staat de cursor al tussen de aanhalingstekens, dan blijft hij
     * daar en blijft het vakje voor het getal leeg: {@code pulse("|", )}. Het lijstje toont het getal nog wel (zie
     * {@link #example()}), zodat je ziet wat er hoort.
     */
    public String typedExample() {
        return example(false);
    }

    private String example(boolean withNumber) {
        if (withoutBrackets()) {
            return code;
        }
        if (this == ORDER) {
            return "order(\"|\", \"attack\")";
        }
        if (this == PLAYSOUND || this == PLAYTEXT) {
            return code + "(\"|\", \"all\")";
        }
        if (this == PORT) {
            return code + "(\"|\", 1, false)";
        }
        if (this == ARM_UP || this == ARM_DOWN) {
            return code + "()"; // meestal één blok: het getal (arm_up(2)) mag erbij
        }
        if (this == TAKE || this == PUT) {
            return code + "(\"|\")";
        }
        if (text == Arg.VALUES) {
            return code + "(|)";
        }
        StringBuilder text = new StringBuilder(code).append('(');
        boolean quotes = this.text == Arg.DEVICE || this.text == Arg.TEXT || this.text == Arg.ROBOT;
        if (quotes) {
            text.append("\"|\"");
        }
        if (number == Arg.NUMBER || number == Arg.OPTIONAL_NUMBER) {
            text.append(quotes ? ", " : "").append(withNumber ? String.valueOf(exampleNumber()) : quotes ? "" : "|");
        }
        return text.append(')').toString();
    }

    // ================================================================ Een rijtje waarden (VALUES, hoofdstuk 23)

    /** De namen van de waarden van een VALUES-blokje, zoals in de uitleg: {"x", "y", "z"}. */
    public String[] valueNames() {
        return switch (this) {
            case GOTO, AIM -> new String[] {"x", "y", "z"};
            case WRITE -> new String[] {"pin", "value"};
            case ORDER -> new String[] {"robot", "order", "x", "y", "z"};
            case PLAYSOUND -> new String[] {"sound", "speaker"};
            case PLAYTEXT -> new String[] {"text", "speaker"};
            case PORT -> new String[] {"switch", "port", "on"};
            case PLACE, PLACE_UP, PLACE_DOWN -> new String[] {"block"};
            case TAKE, PUT -> new String[] {"item", "count"};
            default -> new String[0];
        };
    }

    /** Wat elke waarde moet zijn (ANY = alles mag: write(pin, true) en write(pin, "strangers")). */
    public Expr.Type[] valueTypes() {
        return switch (this) {
            case GOTO, AIM -> new Expr.Type[] {Expr.Type.NUMBER, Expr.Type.NUMBER, Expr.Type.NUMBER};
            case WRITE -> new Expr.Type[] {Expr.Type.NUMBER, Expr.Type.ANY};
            case ORDER -> new Expr.Type[] {Expr.Type.TEXT, Expr.Type.TEXT, Expr.Type.NUMBER, Expr.Type.NUMBER, Expr.Type.NUMBER};
            case PLAYSOUND, PLAYTEXT -> new Expr.Type[] {Expr.Type.TEXT, Expr.Type.TEXT};
            case PORT -> new Expr.Type[] {Expr.Type.TEXT, Expr.Type.NUMBER, Expr.Type.BOOL};
            case PLACE, PLACE_UP, PLACE_DOWN -> new Expr.Type[] {Expr.Type.TEXT};
            case TAKE, PUT -> new Expr.Type[] {Expr.Type.TEXT, Expr.Type.NUMBER};
            default -> new Expr.Type[0];
        };
    }

    /** Hoeveel waarden er minstens moeten zijn; de rest mag weg (bij order: de plek; bij aim, place, take en put: alles). */
    public int requiredValues() {
        return switch (this) {
            case ORDER -> 2;
            case PLAYSOUND, PLAYTEXT -> 1; // zonder speaker: alle speakers
            case AIM, PLACE, PLACE_UP, PLACE_DOWN, TAKE, PUT -> 0;
            default -> valueNames().length;
        };
    }

    /**
     * Mag dit blokje zoveel waarden hebben? Meestal alles of het minste ({@code order}: 2 of 5, {@code aim}: 0 of 3). Bij
     * {@code take} en {@code put} (hoofdstuk 113) ook iets ertussenin: niets, alleen het item, of het item en een aantal.
     */
    public boolean acceptsValues(int count) {
        if (this == TAKE || this == PUT) {
            return count >= 0 && count <= valueNames().length;
        }
        return count == requiredValues() || count == valueNames().length;
    }

    /** Hoe je het schrijft, voor de foutmeldingen: {@code goto(10, 64, -20)}. */
    public String valuesExample() {
        return switch (this) {
            case GOTO -> "goto(10, 64, -20)";
            case WRITE -> "write(laserPin, true)";
            case AIM -> "aim(10, 64, -20) or aim()";
            case ORDER -> "order(\"Guard 1\", \"attack\") or order(\"Guard 1\", \"attack\", 10, 64, -20)";
            case PLAYSOUND -> "playsound(\"siren\", \"Speaker 1\") or playsound(\"siren\", \"all\")";
            case PLAYTEXT -> "playtext(\"Alarm armed\", \"Speaker 1\") or playtext(\"Alarm armed\", \"all\")";
            case PORT -> "port(\"Switch 1\", 3, false)";
            case PLACE, PLACE_UP, PLACE_DOWN -> code + "() or " + code + "(\"cobblestone\")";
            case TAKE, PUT -> code + "(), " + code + "(\"iron_ingot\") or " + code + "(\"iron_ingot\", 8)";
            default -> code + "()";
        };
    }

    /**
     * Mag dit blokje in deze soort programma (hoofdstuk 23)? Wat met lezers, panelen, relais-triggers en het
     * besturen van robots te maken heeft, hoort bij de server; lopen, pinnen en berichten sturen bij een robot
     * of een drone; omhoog en omlaag alleen bij een drone (hoofdstuk 25). De rest werkt overal (een robot schakelt
     * relais via de server). Een RC Car (hoofdstuk 108) rijdt, breekt en plaatst; hij heeft geen server, dus geen relais,
     * geen logboek en geen alarm, en geen {@code every}: hij doet alleen wat jij start.
     */
    public boolean allowedIn(ProgramKind kind) {
        return switch (this) {
            case KEYCARD, CODEPANEL, BUTTON, LEVER, REQUEST, TURNED_ON, TURNED_OFF, ACCEPT, DENY, MESSAGE,
                 TRAINING_STARTED, TRAINING_HIT, TRAINING_ENDED, SQUAD_DOWN -> kind == ProgramKind.SERVER;
            // Hoofdstuk 138: het logboek nakijken doet de server.
            case LOGGED, FLAG, SEEN, RECOGNIZED, DEVICE_OFFLINE,
                    ENTRY_EVENT, CONNECTED, WEIRD_CONNECTION, WRONG_PASSWORD, TOO_MANY_PASSWORDS, TRAP_OPENED, FILE_COPIED, PROGRAM_INSTALLED, SYSTEM_CHANGED, CHANGED, ZONE_CHANGED, EMERGENCY -> kind == ProgramKind.SERVER;
            // Hoofdstuk 148: een inbraak op het netwerk en de poorten van een switch horen bij je server.
            case NETWORK_INTRUSION, PORT -> kind == ProgramKind.SERVER;
            // Robots en squads aansturen kan ook een Training End-blok (hoofdstuk 26: deactivate("Wave 1")).
            case ORDER, ACTIVATE, DEACTIVATE -> kind == ProgramKind.SERVER;
            // Hoofdstuk 136: de speakers horen bij je server.
            case PLAYSOUND, PLAYTEXT -> kind == ProgramKind.SERVER;
            // Hoofdstuk 154: de training loopt op je server.
            case ENDGAME, RAPORTLOG -> kind == ProgramKind.SERVER;
            // Een Training End-blok doet alleen iets bij een treffer; een RC Car alleen wat jij start.
            case EVERY -> kind != ProgramKind.CAR;
            // Hoofdstuk 113: een RC Car krijgt zijn opdrachten van een Storage Interface (when ordered("fetch"):).
            case STARTED, FORWARD, BACK, TURN_LEFT, TURN_RIGHT, STOP, ORDERED -> kind.onBot() || kind == ProgramKind.CAR;
            case HEARD, BODY_SEEN, GOTO, CHARGE, WRITE, AIM -> kind.onBot();
            // Hoofdstuk 133: malware stuurt naar wie hem maakte.
            case SEND -> kind.onBot() || kind == ProgramKind.MALWARE;
            case INSTALLED, PASSWORD_TYPED, BACKDOOR, DISABLE, STEAL_FILE, WIPE, SPREAD -> kind == ProgramKind.MALWARE;
            case UP, DOWN -> kind == ProgramKind.DRONE;
            case MINE, MINE_UP, MINE_DOWN, PLACE, PLACE_UP, PLACE_DOWN, HARVEST, COLLECT, UNLOAD, ARM_UP, ARM_DOWN, TAKE, PUT, CHECK ->
                    kind == ProgramKind.CAR;
            // Wat via je server gaat (relais, het logboek, het alarm): een RC Car heeft geen server. Malware (hoofdstuk 133)
            // schakelt wel apparaten van de kern waar hij op staat, maar schrijft geen logboek en slaat geen alarm: dat
            // zou zijn slachtoffer meteen zien.
            case ON, OFF, TOGGLE, PULSE -> kind != ProgramKind.CAR;
            case ALARM, LOG -> kind != ProgramKind.CAR && kind != ProgramKind.MALWARE;
            case SAY -> kind != ProgramKind.MALWARE;
            default -> true;
        };
    }

    /**
     * Is dit woord bezet (je mag er geen def of naam zo noemen)? Voor bijna alles: ja, zo was het altijd. De woorden van
     * hoofdstuk 113 ({@code take}, {@code put}, {@code check}, {@code arm_up}, {@code arm_down}) zijn nergens bezet: het
     * zijn gewone woorden, en een programma van vóór die update mag ze als eigen naam gebruiken. Dat geldt voor een
     * serverdiagram of robotprogramma, maar ook voor het programma van een RC Car (die bestaat sinds hoofdstuk 108): een
     * eigen {@code def check():} gaat dan vóór het woord van de taal ({@code check()} roept die def aan), en een naam
     * {@code take = 0} botst nergens mee. (Gevonden bij de nalezing: eerst waren ze in een autoprogramma bezet, en dan
     * had een auto met zo'n oud programma na de update geen programma meer.)
     */
    public boolean reservedIn(@Nullable ProgramKind kind) {
        return switch (this) {
            // Hoofdstuk 138: logged en flag ook niet (een oud programma mag een naam flag of een def flag() hebben).
            // Hoofdstuk 136: ook playsound en playtext zijn nieuw; een oud programma mag ze als eigen naam hebben.
            case TAKE, PUT, CHECK, ARM_UP, ARM_DOWN, LOGGED, DEVICE_OFFLINE, SEEN, RECOGNIZED, FLAG, PLAYSOUND, PLAYTEXT, NETWORK_INTRUSION, PORT,
                    INSTALLED, PASSWORD_TYPED, BACKDOOR, DISABLE, STEAL_FILE, WIPE, SPREAD,
                    ENTRY_EVENT, CONNECTED, WEIRD_CONNECTION, WRONG_PASSWORD, TOO_MANY_PASSWORDS, TRAP_OPENED, FILE_COPIED, PROGRAM_INSTALLED, SYSTEM_CHANGED, CHANGED, ZONE_CHANGED, EMERGENCY -> false;
            default -> true;
        };
    }

    /** Een gebeurtenis van het logboek: hier bestaan log.text, log.kind en flag(...). */
    public boolean isLogEvent() {
        return switch (this) {
            case LOGGED, ENTRY_EVENT, CONNECTED, WEIRD_CONNECTION, WRONG_PASSWORD, TOO_MANY_PASSWORDS, TRAP_OPENED, FILE_COPIED, PROGRAM_INSTALLED, SYSTEM_CHANGED, CHANGED, ZONE_CHANGED, EMERGENCY -> true;
            default -> false;
        };
    }

    /** Werken {@code accept()} en {@code deny()} hier? Alleen na een keycardlezer of codepaneel. */
    public boolean hasSourceDevice() {
        return this == KEYCARD || this == CODEPANEL || this == REQUEST;
    }

    /**
     * Begint deze trigger bij een apparaat dat een speler gebruikt: een lezer, een paneel of (hoofdstuk 38) een
     * netwerkknop of -hendel? Dan is de naam die van zo'n apparaat (niet van een relais). Of je dan ook weet wie het
     * deed ({@code player.name}), zegt {@link #knowsPlayer()}.
     */
    public boolean fromInput() {
        return this == KEYCARD || this == CODEPANEL || this == BUTTON || this == LEVER || this == REQUEST;
    }

    /**
     * Kent een diagram bij deze trigger de naam van wie het deed ({@code player.name})? Bij een netwerkknop of -hendel en
     * een toegangsverzoek wel (de deurbel: "Senne is at the door"). Bij een keycardlezer NIET (hoofdstuk 115, jouw wens):
     * de lezer kent alleen de kaart, niet wie hem vasthoudt. Bij een codepaneel ook NIET (hoofdstuk 139, jouw wens:
     * "als je een code ingeeft mag je niet kunnen cheken wie die ingeeft"): het paneel kent alleen de
     * code. Anders keek je diagram gewoon naar de speler, en had het geen zin om een kaart of een code te stelen.
     *
     * {@code player.trusted} en {@code player.owner} bestaan sinds hoofdstuk 139 nergens meer (jouw wens: "je mag nergens
     * checken op is owner of trusted"): zie Expr.Variable.retired.
     */
    public boolean knowsPlayer() {
        return this == BUTTON || this == LEVER || this == REQUEST;
    }
}
