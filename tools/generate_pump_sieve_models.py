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


def port(name, tex, parts):
    write(name, tex, parts)


def state(name, apply):
    path = OUT.parent.parent / "blockstates" / f"{name}.json"
    path.write_text(json.dumps({"multipart": apply}, indent=2) + "\n")


ROT = {"north": 0, "east": 90, "south": 180, "west": 270}


def part(model, side=None, **when):
    apply = {"model": f"imttech:block/{model}"}
    if side and ROT[side]:
        apply["y"] = ROT[side]
    return {"when": when, "apply": apply}


def pump():
    t = {k: f"imttech:block/pump_{k}" for k in ("front", "side", "top")}
    t.update(particle=t["side"], water=t["front"], power="imttech:block/pump_power")
    body = [
        box((3, 0, 3), (13, 2, 13)),                                   # voetplaat
        box((4, 2, 4), (12, 10, 12), up="#top", skip=("down",)),       # pomphuis
        box((5, 10, 5), (11, 12, 11), up="#top", skip=("down",)),      # motorkap
        box((6, 5, 3.5), (10, 9, 4), north="#water", skip=("south",)),  # blauw merk: hierheen pompt hij
    ]
    # Aansluitstukjes, naar het noorden getekend (de blockstate draait ze).
    pipe = [box((6, 5, 0), (10, 9, 3.5), skip=("south",)), box((5, 4, 0), (11, 10, 1.5), north="#water")]
    power = [box((6.5, 1, 0), (9.5, 4, 4), north="#power", skip=("south",))]  # op de hoogte van een getekende kabel
    power[0]["faces"]["north"]["uv"] = [6.5, 7.5, 9.5, 10.5]
    pipe_up = [box((6, 12, 6), (10, 16, 10), up="#water", skip=("down",))]
    power_up = [box((6.5, 12, 6.5), (9.5, 16, 9.5), up="#power", skip=("down",))]
    write("pump", t, body)
    write("pump_pipe", t, pipe)
    write("pump_power", t, power)
    write("pump_pipe_up", t, pipe_up)
    write("pump_power_up", t, power_up)
    intake = lambda tex: [screw((6, -5, 6), (10, 0, 10)), box((5, -5.5, 5), (11, -4, 11))]
    for name, tex in (("pump_intake", "pump_screw_still"), ("pump_intake_running", "pump_screw")):
        write(name, dict(t, screw=f"imttech:block/{tex}"), intake(tex))
    write("pump_item", dict(t, screw="imttech:block/pump_screw_still"), body + pipe + intake(None),
          display={"gui": {"rotation": [30, 225, 0], "translation": [0, 1, 0], "scale": [0.68, 0.68, 0.68]}})
    parts = [part("pump", side, facing=side) for side in ROT]
    parts.append(part("pump_intake", intake="true", running="false"))
    parts.append(part("pump_intake_running", intake="true", running="true"))
    for side in ROT:
        parts.append(part("pump_pipe", side, **{side: "pipe"}))
        parts.append(part("pump_power", side, **{side: "power"}))
    parts.append(part("pump_pipe_up", up="pipe"))
    parts.append(part("pump_power_up", up="power"))
    state("pump", parts)
    (OUT.parent / "item" / "pump.json").write_text('{\n  "parent": "imttech:block/pump_item"\n}\n')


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
    ], display={"gui": {"rotation": [30, 225, 0], "scale": [0.68, 0.68, 0.68]},
                "fixed": {"scale": [0.6, 0.6, 0.6]}})
    write("sieve_port", t, [box((6, 6.5, 0), (10, 9.5, 2), skip=("south",))])
    state("sieve", [{"apply": {"model": "imttech:block/sieve"}}] + [part("sieve_port", side, **{side: "true"}) for side in ROT])


if __name__ == "__main__":
    pump()
    sieve()
