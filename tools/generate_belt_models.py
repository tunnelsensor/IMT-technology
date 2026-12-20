"""Bouwt de bochtmodellen van de Belt (hoofdstuk 178, review 20 december): een gebogen band van vijf stukjes (boog van
de westkant naar de noordkant, om de linkerbovenhoek), zodat het blok alleen de band is en niet een vierkante plaat.
Schrijft belt_left/right(_off).json. Gebruik: py -3 tools/generate_belt_models.py"""
import json
import math
import os

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "imttech", "models", "block")
H = 4.0
T = 4.6    # lengte van een stukje langs de boog
W = 10.0   # breedte van de band (straal 3 tot 13)


def segments(mirror):
    result = []
    for a_deg in (0, 22.5, 45, 67.5, 90):
        a = math.radians(a_deg)
        cx, cz = 8 * math.cos(a), 8 * math.sin(a)
        swapped = a_deg > 45                  # stukjes bij de westkant: breedte langs z
        theta = (90 - a_deg) if swapped else -a_deg
        if a_deg == 0:
            cz = max(cz, T / 2)               # niet buiten het blok steken
        if a_deg == 90:
            cx = max(cx, T / 2)
        dx, dz = (T, W) if swapped else (W, T)
        x0, x1 = cx - dx / 2, cx + dx / 2
        z0, z1 = cz - dz / 2, cz + dz / 2
        y1 = H - 0.01 * len(result)
        tex_rot = 90 if swapped else 0
        uv = [3, 0, 13, 5]
        if mirror:
            x0, x1 = 16 - x1, 16 - x0
            theta = -theta
            tex_rot = (360 - tex_rot) % 360
            uv = [13, 0, 3, 5]
        face_up = {"uv": uv, "texture": "#top"}
        if tex_rot:
            face_up["rotation"] = tex_rot
        side = {"uv": [0, 12, 16, 16], "texture": "#side"}
        result.append({
            "from": [round(x0, 3), 0, round(z0, 3)], "to": [round(x1, 3), y1, round(z1, 3)],
            "rotation": {"angle": theta, "axis": "y", "origin": [round((x0 + x1) / 2, 3), 0, round((z0 + z1) / 2, 3)]},
            "faces": {"up": face_up, "down": {"uv": [0, 0, 16, 16], "texture": "#side"},
                      "north": dict(side), "south": dict(side), "east": dict(side), "west": dict(side)}})
    return result


for name, mirror in (("left", False), ("right", True)):
    for off in ("", "_off"):
        model = {"parent": "minecraft:block/block",
                 "textures": {"top": "imttech:block/belt_top" + ("_still" if off else ""), "side": "imttech:block/belt_side",
                              "particle": "imttech:block/belt_side"},
                 "elements": segments(mirror)}
        with open(os.path.join(OUT, "belt_%s%s.json" % (name, off)), "w") as fh:
            json.dump(model, fh, indent=2)
print("klaar")
