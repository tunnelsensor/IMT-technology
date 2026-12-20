"""
I.M.T Technology: het gereedschapsmenu.

Gebruik (vanuit de projectmap, of dubbelklik):
    python tools/menu.py

Je ziet een lijst met alles wat je zelf nodig hebt (showcase, bouwwereld, spel starten, bouwen,
tests...). Typ het nummer en druk op Enter. Na afloop van een taak kom je weer in het menu;
met q sluit je het af. De tools die alleen voor Claude zijn (modellen en texturen maken
voor losse onderdelen, previews...) staan er bewust niet in.
"""
import os
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
GRADLE = str(ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew"))
PY = sys.executable


def py(script, *args):
    return [PY, str(ROOT / "tools" / script), *args]


def gradle(*args):
    return [GRADLE, *args]


# (titel, uitleg, commando of None, waarschuwing of None)
# Een kopje is een tuple met alleen een tekst.
ITEMS = [
    ("--- Kijken en bouwen in het spel ---",),
    ("Showcase", "alle functies één voor één laten zien", py("showcase.py")),
    ("Bouwwereld", "de bouwwereld openen (kamers van de gebouwen bewerken)", py("bouwwereld.py")),
    ("Bouwwereld: opnieuw beginnen", "gooit de oude bouwwereld weg!", py("bouwwereld.py", "--nieuw"),
     "De oude bouwwereld wordt weggegooid (alles wat je er niet met /bw save hebt opgeslagen, is weg)."),
    ("Gebouwen proefdraaien", "een gewone wereld met een zaadje, om te zien hoe het spel de gebouwen neerzet",
     "PROEF"),
    ("Spel starten (client)", "gradlew runClient: de mod proberen zonder te installeren", gradle("runClient")),
    ("Spel starten (server)", "gradlew runServer", gradle("runServer")),
    ("--- Bouwen en testen ---",),
    ("Mod bouwen (jar)", "gradlew build: de jar komt in build/libs/", gradle("build")),
    ("Alle tests (GameTests)", "gradlew runGameTestServer", gradle("runGameTestServer")),
    ("Visuele rondleiding", "screenshots van alles wat de tests niet zien", gradle("runVisualCheck")),
    ("Structuren controleren", "komen toren en satellietwrak echt in een gewone wereld?",
     gradle("runStructureCheck")),
    ("Opschonen", "gradlew clean", gradle("clean")),
    ("--- Plaatjes en geluid maken ---",),
    ("Logo maken", "tools/generate_logo.py", py("generate_logo.py")),
    ("Alle texturen opnieuw maken", "generate_textures.py", py("generate_textures.py"),
     "Dit schrijft ongeveer 40 PNG's opnieuw; je eigen aanpassingen daarin gaan verloren."),
    ("Geluiden maken", "generate_sounds.py (heeft Python 3.12 nodig)", ["py", "-3.12", str(ROOT / "tools" / "generate_sounds.py")]),
]


def keuzes():
    """Geef de lijst met nummers terug: {nummer: item}."""
    nummers = {}
    n = 0
    for it in ITEMS:
        if len(it) > 1:
            n += 1
            nummers[n] = it
    return nummers


def toon(nummers):
    print()
    print("=" * 62)
    print("  I.M.T Technology - gereedschap")
    print("=" * 62)
    n = 0
    for it in ITEMS:
        if len(it) == 1:
            print(f"\n  {it[0]}")
        else:
            n += 1
            print(f"  {n:2d}) {it[0]:<30} {it[1]}")
    print("\n   q) stoppen")


def draai(it):
    titel, _uitleg, cmd = it[0], it[1], it[2]
    waarschuwing = it[3] if len(it) > 3 else None
    if cmd == "PROEF":
        zaad = input("Zaadje (getal, Enter = 165): ").strip() or "165"
        if not zaad.lstrip("-").isdigit():
            print("Dat is geen getal.")
            return
        cmd = py("bouwwereld.py", "--proef", zaad)
    if waarschuwing:
        if input(f"LET OP: {waarschuwing}\nDoorgaan? (j/N) ").strip().lower() not in ("j", "ja", "y"):
            print("Niet gedaan.")
            return
    print(f"\n>>> {titel}\n")
    try:
        # Eigen invoer en uitvoer: de showcase en de bouwwereld vragen dingen aan jou.
        code = subprocess.run(cmd, cwd=ROOT).returncode
    except FileNotFoundError as e:
        print(f"Kon het niet starten: {e}")
        return
    except KeyboardInterrupt:
        print("\nGestopt.")
        return
    print(f"\n<<< klaar (afsluitcode {code})")


def main():
    nummers = keuzes()
    while True:
        toon(nummers)
        try:
            antwoord = input("\nWelk nummer? ").strip().lower()
        except (EOFError, KeyboardInterrupt):
            print()
            return
        if antwoord in ("q", "quit", "stop", ""):
            if antwoord == "":
                continue
            return
        if antwoord.isdigit() and int(antwoord) in nummers:
            draai(nummers[int(antwoord)])
        else:
            print("Dat nummer ken ik niet.")


if __name__ == "__main__":
    main()
