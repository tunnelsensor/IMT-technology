"""
I.M.T Technology: de bouwwereld (hoofdstuk 165a in PLAN.md).

Gebruik (vanuit de projectmap):
    python tools/bouwwereld.py            # de wereld openen (de eerste keer: maken)
    python tools/bouwwereld.py --nieuw    # de oude wereld weggooien en opnieuw beginnen
    python tools/bouwwereld.py --proef 165   # een GEWONE wereld met zaadje 165 (elke keer nieuw), om te zien hoe het
                                             # spel de gebouwen echt neerzet (/locate structure imttech:dla_bunker)

Wat je krijgt: een platte wereld (creative, altijd dag, geen mobs) met elke kamer van elk gebouw van de mod op een
eigen kavel. Per gebouw een straat: de toren, de bunker van DLA's (dla_bunker), en de gebouwen uit één stuk (het
End Lab, het satellietwrak). Voor elke kamer staat een bordje; alles binnen de grijze rand hoort bij de kamer.
De oude bunker (structure/bunker/) staat er niet meer: die komt niet meer in nieuwe stukken wereld.

De wereld blijft bewaard in run-bouwwereld/saves/Bouwwereld: wat je bouwt, staat er de volgende keer nog.

In het spel (typ /bw voor de hulp):
    /bw list                     alle kamers per gebouw (klik op een kamer om erheen te gaan)
    /bw go dla_tower lobby           naar een kamer
    /bw save dla_tower lobby         de kamer terug in zijn bestand in de mod
    /bw save all                 alle kamers terug
    /bw reset dla_tower lobby        de kamer terug zoals zijn bestand
    /bw new dla_bunker lab 11 6 11   een nieuwe, lege kamer (breed, hoog, diep); zet ze daarna in building.json
    /bw test dla_tower               een hele toren in elkaar zetten uit je kamers (willekeurige verdiepingen)
    /bw test dla_tower lab gym       een toren met precies deze verdiepingen (lobby en top komen er vanzelf bij)
    /bw test dla_bunker        de bunker van DLA's (ondergronds); met "mountain" erachter: de ingang in een berg
    /bw goto corridor 2          naar binnen in een kamer van de testopbouw (hier: de tweede gang)
    /bw test clear               de testplek weer leeg
    /bw core dla_bunker          de desktop van de kern van een gebouw, van overal; sluiten bewaart de kern
    /bw resize [kamer] 11 6 11   groter of kleiner (zonder naam: de kamer waar je in staat)
    /bw outline                  de omtrek van elke kamer: rood = width, groen = height, blauw = depth
    /bw xray, /bw cables         alle kabels door muren heen zien; de losse kabels opnoemen
    /bw cable <soort> <van> <tot>, /bw run <kamer> <commando>, /bw hang, /bw program, /bw nameat, /bw groupat

De regels van een gebouw (welke kamers vast zijn, hoeveel, waaruit gekozen wordt, hoe ze aansluiten) staan in
src/main/resources/data/imttech/structure/<gebouw>/building.json. Een kamer groter of kleiner maken mag: de maat komt
uit haar eigen bestand.

Opslaan schrijft rechtstreeks in src/main/resources/data/imttech/structure/ (de broncode). Het oude bestand gaat
eerst naar run-bouwwereld/bouwwereld-backups/. Met "git status" zie je welke kamers veranderden; na een nieuwe build
zitten ze in de mod. De oude generators voor de kamers (generate_tower_rooms.py, generate_bunker_rooms.py,
generate_end_lab.py, generate_crash_site.py) zijn weggehaald: ze zouden je werk overschrijven.

Geen extra Python-pakketten nodig.
"""
import argparse
import os
import shutil
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
GAME_DIR = os.path.join(ROOT, "run-bouwwereld")
WORLD = os.path.join(GAME_DIR, "saves", "Bouwwereld")
LOG = os.path.join(GAME_DIR, "bouwwereld-gradle.log")

# Regels uit de uitvoer van Gradle die je in de terminal wil zien (de rest staat in het logbestand).
SHOW = ("[bouwwereld]", "BUILD SUCCESSFUL", "BUILD FAILED", "FAILURE", "error:", "Exception", "Caused by")


def main():
    parser = argparse.ArgumentParser(description="De bouwwereld van I.M.T Technology starten.")
    parser.add_argument("--nieuw", action="store_true", help="de oude wereld weggooien en opnieuw beginnen")
    parser.add_argument("--proef", metavar="ZAADJE", help="een gewone wereld met dit zaadje openen (elke keer nieuw)")
    args = parser.parse_args()

    if args.nieuw and os.path.isdir(WORLD):
        print("Dit gooit de bouwwereld weg (run-bouwwereld/saves/Bouwwereld).")
        print("Wat je met /bw save opsloeg, blijft: dat staat in de bestanden van de mod.")
        if input("Typ ja om door te gaan: ").strip().lower() != "ja":
            print("Niets weggegooid.")
            return
        shutil.rmtree(WORLD)
        print("Weggegooid. Het spel maakt een nieuwe bouwwereld.")

    os.makedirs(GAME_DIR, exist_ok=True)
    gradlew = os.path.join(ROOT, "gradlew.bat" if os.name == "nt" else "gradlew")
    print("Het spel start (gradlew runBouwwereld). De eerste keer zet het alle kamers neer; dat duurt even.")
    print("Typ in het spel /bw voor de hulp. Het volledige logboek: " + os.path.relpath(LOG, ROOT))
    with open(LOG, "w", encoding="utf-8", errors="replace") as log:
        command = [gradlew, "runBouwwereld"]
        if args.proef:
            command.append("-Pproef=" + str(int(args.proef)))
        process = subprocess.Popen(command, cwd=ROOT, stdout=subprocess.PIPE,
                                   stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace")
        try:
            for line in process.stdout:
                log.write(line)
                if any(word in line for word in SHOW):
                    print(line.rstrip()[:300])
        except KeyboardInterrupt:
            print("Gestopt.")
        process.wait()
    print("Het spel is dicht.")
    return process.returncode


if __name__ == "__main__":
    sys.exit(main() or 0)
