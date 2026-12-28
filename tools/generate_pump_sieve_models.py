"""De kleine modellen van de Pump en de Sieve. Draai: py -3.12 tools/generate_pump_sieve_models.py
De aansluitingen lopen tot de rand van het blok (kabels en pijpen sluiten daar aan)."""
import json
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/imttech/models/block"
SIDES = ("north", "south", "east", "west", "up", "down")


def box(a, b, tex="#side", skip=(), **over):
    faces = {s: {"texture": over.get(s, tex)} for s in SIDES if s not in skip}
    if min(a) < 0 or max(b) > 16:
        # Buiten het blok rekent Minecraft een uv buiten het plaatje uit (dan zie je een ander plaatje): zelf opgeven.
        dx, dy, dz = (min(16, b[i] - a[i]) for i in range(3))
        for s, f in faces.items():
            w, h = (dx, dy) if s in ("north", "south") else (dz, dy) if s in ("east", "west") else (dx, dz)
            f["uv"] = [0, 0, w, h]
    return {"from": list(a), "to": list(b), "faces": faces}


def screw(a, b):
    e = box(a, b, skip=("up", "down"), tex="#screw")
    for f in e["faces"].values():
        f["uv"] = [0, 0, b[0] - a[0], b[1] - a[1]]
    return e


def write(name, textures, elements, display=None):
    model = {"parent": "minecraft:block/block", "textures": textures, "elements": elements}
    if display:
        model["display"] = display
    (OUT / f"{name}.json").write_text(json.dumps(model, indent=2) + "\n")


def pump(name, screw_texture):
    t = {k: f"imttech:block/pump_{k}" for k in ("front", "side", "top")}
    t["particle"] = t["side"]
    t["screw"] = f"imttech:block/{screw_texture}"
    t["water"] = "imttech:block/pump_front"
    t["power"] = "imttech:block/pump_power"
    write(name, t, [
        box((3, 0, 3), (13, 2, 13)),                                   # voetplaat
        box((4, 2, 4), (12, 10, 12), up="#top", skip=("down",)),       # pomphuis
        box((5, 10, 5), (11, 12, 11), up="#top", skip=("down",)),      # motorkap
        box((6.5, 12, 6.5), (9.5, 16, 9.5), up="#water", skip=("down",)),  # aansluiting boven
        box((6, 5, 0), (10, 9, 4), skip=("south",)),                   # uitlaat (voorkant)
        box((5, 4, -0.5), (11, 10, 1), north="#front"),                # flens van de uitlaat
        box((6.5, 5.5, 12), (9.5, 8.5, 16), south="#water", skip=("north",)),          # aansluiting achter
        box((0, 5.5, 6.5), (4, 8.5, 9.5), west="#power", skip=("east",)),             # aansluitingen opzij (kabel)
        box((12, 5.5, 6.5), (16, 8.5, 9.5), east="#power", skip=("west",)),
        screw((6, -5, 6), (10, 0, 10)),                                # inlaat met schroef in het water
        box((5, -5.5, 5), (11, -4, 11)),
    ], display={"gui": {"rotation": [30, 225, 0], "translation": [0, 1, 0], "scale": [0.68, 0.68, 0.68]}})


def sieve():
    t = {"top": "imttech:block/sieve_top", "side": "imttech:block/sieve_side", "particle": "imttech:block/sieve_side"}
    legs = [box((x, 0, z), (x + 2, 6, z + 2), skip=("up",)) for x in (3, 11) for z in (3, 11)]
    mesh = box((3.5, 8, 3.5), (12.5, 8, 12.5), skip=("north", "south", "east", "west", "down"))
    mesh["faces"]["up"] = {"texture": "#top", "uv": [0, 0, 16, 16]}
    write("sieve", t, legs + [
        box((3, 5.5, 3), (13, 6, 13), skip=("up",)),                   # rand onder
        box((2, 6, 2), (14, 12, 3.5)),                                 # de vier wanden van de bak
        box((2, 6, 12.5), (14, 12, 14)),
        box((2, 6, 3.5), (3.5, 12, 12.5), skip=("north", "south")),
        box((12.5, 6, 3.5), (14, 12, 12.5), skip=("north", "south")),
        mesh,
        box((6, 6.5, 0), (10, 9.5, 2), skip=("south",)),               # aansluitstukjes voor pijpen
        box((6, 6.5, 14), (10, 9.5, 16), skip=("north",)),
        box((0, 6.5, 6), (2, 9.5, 10), skip=("east",)),
        box((14, 6.5, 6), (16, 9.5, 10), skip=("west",)),
    ], display={"gui": {"rotation": [30, 225, 0], "scale": [0.68, 0.68, 0.68]},
                "fixed": {"scale": [0.6, 0.6, 0.6]}})


if __name__ == "__main__":
    pump("pump", "pump_screw_still")
    pump("pump_running", "pump_screw")
    sieve()
