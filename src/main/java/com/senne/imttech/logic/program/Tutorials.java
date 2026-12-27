package com.senne.imttech.logic.program;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.jetbrains.annotations.Nullable;

/**
 * Hoofdstuk 152: de tutorials van de Browser op de security core (jouw wens: "hier vind je al de tutorials, met blokken en
 * lijnen, voor elk ding code 1 nuttig voorbeeld"). Elke tutorial heeft precies één nuttig voorbeeld in code; de Browser
 * laat dezelfde code ook als blokjes zien (via GraphConverter). Het Help-paneel van de Logic-app is hiervoor weggehaald.
 *
 * De voorbeelden staan hier als gewone tekst (Engels, want dit zie je in het spel) en worden in een test door de echte
 * parser gehaald, zodat een tutorial nooit code toont die niet werkt.
 */
public final class Tutorials {
    private Tutorials() {}

    /**
     * Eén tutorial.
     *
     * @param section de groep in de lijst ("Doors and readers")
     * @param title   de naam in de lijst
     * @param text    wat het doet, in een paar zinnen
     * @param code    het ene nuttige voorbeeld
     * @param kind    voor welke soort programma het voorbeeld is
     * @param howTo   de naam van het How it works-onderwerp om naartoe te springen, of null
     */
    public record Tutorial(String section, String title, String text, String code, ProgramKind kind, @Nullable String howTo) {}

    private static final List<Tutorial> ALL = new ArrayList<>();

    private static void add(String section, String title, String text, String code, @Nullable String howTo) {
        ALL.add(new Tutorial(section, title, text, code.stripIndent(), ProgramKind.SERVER, howTo));
    }

    private static void add(ProgramKind kind, String section, String title, String text, String code) {
        ALL.add(new Tutorial(section, title, text, code.stripIndent(), kind, null));
    }

    static {
        String logs = "Logs";
        add(logs, "Nothing is logged by itself",
                "The core keeps no line on its own. An event runs your lines, and log(...) writes what you want. log.text says what happened. flag(...) keeps the line itself, in red.",
                """
                when entry:
                    log(log.text)

                when connected:
                    log(log.text)
                """, null);
        add(logs, "Wrong passwords and traps",
                "wrong_password runs for every wrong password, code or PIN. too_many_passwords runs when several come shortly after each other.",
                """
                when wrong_password:
                    log(log.text)

                when too_many_passwords:
                    alarm("Someone is guessing passwords")

                when trap_opened:
                    flag("Trap")
                """, null);
        add(logs, "Strange connections and copies",
                "weird_connection: an unknown laptop, a back door or something sent out. file_copied: a file or program goes to an SD card.",
                """
                when weird_connection:
                    flag("Strange connection")

                when file_copied:
                    log(log.text)

                when program_installed:
                    log(log.text)
                """, null);
        add(logs, "Changes and emergencies",
                "system_changed: password, IP, backups or owner. changed: devices, diagrams, keycards and settings. zone_changed: your zone. emergency: fire, heat or a blast.",
                """
                when system_changed:
                    log(log.text)

                when changed:
                    log(log.text)

                when zone_changed:
                    log(log.text)

                when emergency:
                    log(log.text)
                """, null);
        String doors = "Doors and readers";
        add(doors, "Open a door for a valid card",
                "A when line starts a row of blocks. keycard(\"Reader 1\") runs when someone holds a card to that reader; card.valid is true for a card that works here. accept() lets them in, deny() sends them away.",
                """
                when keycard("Reader 1"):
                    if card.valid:
                        accept()
                    else:
                        deny()
                """, "keycards");
        add(doors, "A door that needs a group",
                "card.in_group(\"security\") is true if the card is valid here and in that group (or a group inside it). Groups replace card levels.",
                """
                when keycard("Vault reader"):
                    if card.in_group("security"):
                        accept()
                    else:
                        deny()
                """, "keycards");
        add(doors, "Code panel",
                "A code panel runs your lines with the code that was typed. Compare it with a text.",
                """
                when codepanel("Panel 1"):
                    if code == "1234":
                        accept()
                    else:
                        deny()
                """, null);
        add(doors, "Button and lever",
                "A button runs once per press. A lever has lever.on: use it to switch a device on and off.",
                """
                when lever("Lever 1"):
                    if lever.on:
                        on("Lamp")
                    else:
                        off("Lamp")
                """, null);
        add(doors, "Request from an Auth Console",
                "request(...) runs when someone asks for access at a console. request.accepted tells if you accepted them.",
                """
                when request("Console 1"):
                    if request.accepted:
                        pulse("Door", 5)
                    else:
                        say(player.name + " was denied")
                """, null);

        String devices = "Devices";
        add(devices, "on, off and toggle",
                "Give a device a name in its screen, then use that name in quotes. on and off follow the power; toggle flips it.",
                """
                when button("Button 1"):
                    toggle("Lamp")
                """, null);
        add(devices, "pulse and wait",
                "pulse(\"Door\", 3) switches the device on for 3 seconds. wait(2) pauses the row for 2 seconds.",
                """
                when button("Button 1"):
                    on("Lamp")
                    wait(2)
                    off("Lamp")
                """, null);
        add(devices, "React to a device",
                "turned_on and turned_off run when a device changes, by script, lever or power.",
                """
                when turned_on("Vault door"):
                    say("The vault door opened")
                """, null);
        add(devices, "Every few seconds",
                "when every(10) runs again and again, every 10 seconds.",
                """
                when every(10):
                    log("Still running")
                """, null);

        String talk = "Alarms and messages";
        add(talk, "Say, log and alarm",
                "say(...) tells the player. log(...) writes a line in your Logs app. alarm(...) sounds your alarm with a reason.",
                """
                when keycard("Reader 1"):
                    if not card.valid:
                        log("Bad card at Reader 1")
                        alarm("Intruder at Reader 1")
                """, null);
        add(talk, "Speakers",
                "playsound plays a sound from Files > sounds, playtext speaks a text. The second word picks the speakers: \"all\" or a name.",
                """
                when button("Button 1"):
                    playsound("siren", "all")
                    playtext("Alarm armed", "all")
                """, null);
        add(talk, "Messages between programs",
                "message(\"intruder\") runs when another program (or a robot) sends that word. sender.name tells who.",
                """
                when message("intruder"):
                    alarm("Intruder seen by " + sender.name)
                """, null);

        String names = "Names and repeating";
        add(names, "Names and kinds",
                "A name holds a value: int (whole number), float, string or bool. A when line can use it.",
                """
                bool lockdown = false
                when keycard("Reader 1"):
                    if card.valid and not lockdown:
                        accept()
                    else:
                        deny()
                """, null);
        add(names, "Your own def with a parameter",
                "def gives a row of blocks a name so you can use it many times. The word in brackets is a parameter.",
                """
                def open_door(string door):
                    pulse(door, 3)
                    log("Opened " + door)

                when button("Button 1"):
                    open_door("Front door")
                """, null);
        add(names, "Repeat with for",
                "for i in range(3) repeats three times; i is 0, 1, 2. A text and a number can be glued with +.",
                """
                when button("Button 1"):
                    for i in range(3):
                        pulse("Lamp " + i, 1)
                        wait(1)
                """, null);

        String guards = "Robots, squads and training";
        add(guards, "Order a robot",
                "order(name, word, x, y, z) tells a robot or squad to do something. activate and deactivate switch them on and off.",
                """
                when message("intruder"):
                    order("Guard 1", "attack", sender.x, sender.y, sender.z)
                """, "guard_robot");
        add(guards, "Waves of a training",
                "A squad is a name shared by robots. active(\"Wave 1\") counts how many are still standing; squad_down runs when the squad is gone.",
                """
                when training_started("Bootcamp"):
                    activate("Wave 1")

                when squad_down("Wave 1"):
                    activate("Wave 2")
                """, null);
        add(guards, "Training result",
                "training_ended runs when a training is over. trainee, lives, hits and passed are filled in.",
                """
                when training_ended("Bootcamp"):
                    if passed:
                        say("Well done, " + trainee)
                """, null);
        add(ProgramKind.ROBOT, guards, "Patrol with a robot",
                "A robot program starts with when started. This one walks a square and charges when its battery is low.",
                """
                when started:
                    while true:
                        if robot.battery < 20:
                            charge()
                        forward(4)
                        turn_right()
                """);
        add(ProgramKind.ROBOT, guards, "Come when called",
                "ordered(\"come\") runs when the server orders it. order.x, order.y and order.z are the place it was sent to.",
                """
                when ordered("come"):
                    goto(order.x, order.y, order.z)
                    send("arrived")
                """);

        String watch = "Watching your base";
        add(watch, "Mark suspicious lines",
                "when logged runs for every new line in your log. log.kind says what happened; flag(...) marks the line in the Logs app.",
                """
                when logged:
                    if log.kind == "login_fail":
                        flag("Wrong password")
                """, null);
        add(watch, "Know who is there",
                "seen and recognized run when a camera sees someone. trusted is true for people your base trusts.",
                """
                when seen:
                    if seen.trusted:
                        on("Door")
                    else:
                        on("Alarm")
                """, null);
        add(watch, "Shut a switch port",
                "network_intrusion runs when someone taps an open cable. port(...) turns a port of a switch off (false) or on (true).",
                """
                when network_intrusion:
                    if intrusion.result == "refused":
                        port("Switch 1", 3, false)
                        say("Intruder at the cable, port 3 is shut")
                """, null);

        String malware = "Malware (game only)";
        add(ProgramKind.MALWARE, malware, "Write a spy",
                "Only in this game: it works on Security Cores of this mod. Make it with + > Malware. when installed: runs a while after it lands; send(...) goes to your glasses and Messages. It is slow, and every action leaves a line in their log.",
                """
                when installed:
                    send("I am on " + victim.host + " " + victim.ip)

                when password_typed:
                    send(typed_password)
                """);
        add(ProgramKind.MALWARE, malware, "Back door and sabotage",
                "Get it there on an SD card: Copy locked, or Hide: it in a useful program. backdoor() lets your laptop in without the password. disable takes turrets, lasers, cameras, drones.",
                """
                when installed:
                    backdoor()
                    wait(60)
                    disable("turrets", 30)
                    spread()
                """);
        add(watch, "Find malware in your log",
                "Malware traffic is a log event of kind net, with the name of the program it hides in. Your core keeps no lines by itself: flag(...) keeps this one. Delete that program and the malware is gone.",
                """
                when logged:
                    if log.kind == "net":
                        flag("Something sends data")
                    if log.kind == "trap":
                        flag("A trap file was opened")
                """, null);

        String car = "RC Car and storage";
        add(ProgramKind.CAR, car, "Strip mine",
                "A RC program is a list of defs; every def becomes a button on the car. The car breaks and moves with the commands below.",
                """
                def strip_mine():
                    for i in range(8):
                        forward(1)
                """);
        add(ProgramKind.CAR, car, "Fill a chest: a whole storage program",
                "item(\"name\") names an item. `in chest()` looks in the chest in front of the car, `in trunk()` in its own trunk. take and put move items. Start with this program when you build storage: sort what is in the trunk into the chest, and fetch iron when it runs out.",
                """
                def store():
                    unload()

                def fetch_iron():
                    if item("iron_ingot") in chest():
                        take("iron_ingot", 8)
                """);
    }

    /** Alle tutorials, in de volgorde van de lijst. */
    public static List<Tutorial> all() {
        return List.copyOf(ALL);
    }

    /** De groepen, in volgorde van het eerste voorkomen. */
    public static List<String> sections() {
        List<String> sections = new ArrayList<>();
        for (Tutorial tutorial : ALL) {
            if (!sections.contains(tutorial.section())) {
                sections.add(tutorial.section());
            }
        }
        return sections;
    }

    /**
     * De zoekbalk van IMT BrowsingPower: alle woorden moeten ergens in de tutorial staan (titel, groep, uitleg of code),
     * hoofdletters maken niet uit. Tutorials met alle woorden in de titel of groep staan bovenaan. Niets typen geeft alles.
     */
    public static List<Tutorial> search(String query) {
        String[] words = query.strip().toLowerCase(Locale.ROOT).split("\\s+");
        List<Tutorial> inTitle = new ArrayList<>();
        List<Tutorial> elsewhere = new ArrayList<>();
        for (Tutorial tutorial : all()) {
            String head = (tutorial.title() + " " + tutorial.section()).toLowerCase(Locale.ROOT);
            String rest = head + " " + (tutorial.text() + " " + tutorial.code()).toLowerCase(Locale.ROOT);
            if (Arrays.stream(words).allMatch(head::contains)) {
                inTitle.add(tutorial);
            } else if (Arrays.stream(words).allMatch(rest::contains)) {
                elsewhere.add(tutorial);
            }
        }
        inTitle.addAll(elsewhere);
        return inTitle;
    }

}
