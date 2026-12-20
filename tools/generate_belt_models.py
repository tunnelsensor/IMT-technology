"""Bouwt de bocht- en hellingmodellen van de Belt (hoofdstuk 178, review 20 december).
Bocht: een dunne plaat met de gebogen bandtextuur (cutout: buiten de boog doorzichtig) boven een lichaam van vijf stukjes
dat de boog volgt, zodat het blok alleen de band is. Helling: een schuine plank van 45 graden die precies aansluit op de
platte band ervoor (hoogte 4) en erna (hoogte 20).
Schrijft belt_left/right/up/down(_off).json. Gebruik: py -3 tools/generate_belt_models.py"""
import json
import math
import os

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "imttech", "models", "block")
H = 4.0
SIDE = {"uv": [0, 12, 16, 16], "texture": "#side"}
DOWN = {"uv": [0, 0, 16, 16], "texture": "#side"}


def bend(mirror):
    elements = []
    # Het lichaam: vijf stukjes langs de boog (alleen zijkanten en onderkant; de plaat erboven is het dek).
    for a_deg in (0, 22.5, 45, 67.5, 90):
        a = math.radians(a_deg)
        cx, cz = 8 * math.cos(a), 8 * math.sin(a)
        swapped = a_deg > 45
        theta = (90 - a_deg) if swapped else -a_deg
        t_len, w = 4.6, 10.0
        if a_deg == 0:
            cz = max(cz, t_len / 2)
        if a_deg == 90:
            cx = max(cx, t_len / 2)
        dx, dz = (t_len, w) if swapped else (w, t_len)
        x0, x1, z0, z1 = cx - dx / 2, cx + dx / 2, cz - dz / 2, cz + dz / 2
        if mirror:
            x0, x1, theta = 16 - x1, 16 - x0, -theta
        elements.append({"from": [round(x0, 3), 0, round(z0, 3)], "to": [round(x1, 3), 3.5, round(z1, 3)],
                         "rotation": {"angle": theta, "axis": "y", "origin": [round((x0 + x1) / 2, 3), 0, round((z0 + z1) / 2, 3)]},
                         "faces": {"down": DOWN, "north": SIDE, "south": SIDE, "east": SIDE, "west": SIDE}})
    uv = [16, 0, 0, 16] if mirror else [0, 0, 16, 16]
    elements.append({"from": [0, 3.5, 0], "to": [16, 4, 16], "faces": {"up": {"uv": uv, "texture": "#turn"}}})
    return elements


def ramp(up):
    length = 16 * math.sqrt(2)
    s = math.sqrt(0.5)
    # Het midden van het bovenvlak is (8, 12, 8); het lichaam hangt 2 eronder, loodrecht op het vlak.
    cy = 12 - 2 * s
    cz = 8 - 2 * s if up else 8 + 2 * s
    # up: noordkant omhoog (hoek +45); down: noordkant omlaag (hoek -45).
    return [{"from": [0, round(cy - 2, 3), round(cz - length / 2, 3)], "to": [16, round(cy + 2, 3), round(cz + length / 2, 3)],
             "rotation": {"angle": 45 if up else -45, "axis": "x", "origin": [8, round(cy, 3), round(cz, 3)]},
             "faces": {"up": {"uv": [0, 0, 16, 16], "texture": "#top"}, "down": DOWN,
                       "north": SIDE, "south": SIDE, "east": SIDE, "west": SIDE}}]


for name, elements_fn in (("left", lambda: bend(False)), ("right", lambda: bend(True)),
                          ("up", lambda: ramp(True)), ("down", lambda: ramp(False))):
    for off in ("", "_off"):
        textures = {"top": "imttech:block/belt_top" + ("_still" if off else ""), "side": "imttech:block/belt_side",
                    "particle": "imttech:block/belt_side"}
        model = {"parent": "minecraft:block/block", "textures": textures, "elements": elements_fn()}
        if name in ("left", "right"):
            textures["turn"] = "imttech:block/belt_turn" + ("_still" if off else "")
            model["render_type"] = "minecraft:cutout"
        with open(os.path.join(OUT, "belt_%s%s.json" % (name, off)), "w") as fh:
            json.dump(model, fh, indent=2)
print("klaar")
