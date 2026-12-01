"""
Hoofdstuk 164 (de e-chest hack): alles wat Minecraft nodig heeft om het Soul Crystal, de Blood Drop en de twee blokken van
de machine te tonen en te maken.

- het Soul Crystal: een paars kristal (een plat plaatje; het zweeft ook zo boven de cradle);
- de Blood Drop: een rode druppel;
- de Crystal Cradle: een voet, een zuil en een schaal, met paarse lijnen die gloeien als de machine aan staat;
- de Focus Laser: een voet met een laserkop, met de lens naar het noorden (de blockstate draait hem); de lens gloeit als hij
  schijnt.

Per blok: de plaatjes, het blokmodel, de blockstate, het model van het item, wat hij laat vallen (loot table), het recept,
en het recept in het receptenboek (advancement). Ook de soort schade van de overname (soul_link).

Draaien (schrijft alleen de bestanden van dit hoofdstuk):
    python tools/generate_crystal_assets.py
"""
import json
from pathlib import Path

from PIL import Image, ImageDraw

RESOURCES = Path(__file__).resolve().parent.parent / "src" / "main" / "resources"
ASSETS = RESOURCES / "assets" / "imttech"
DATA = RESOURCES / "data" / "imttech"

STEEL = (58, 62, 74, 255)
STEEL_DARK = (34, 36, 46, 255)
STEEL_LIGHT = (98, 104, 122, 255)
OBSIDIAN = (24, 18, 36, 255)
PURPLE = (190, 90, 245, 255)
PURPLE_DIM = (92, 46, 124, 255)
PURPLE_DARK = (52, 26, 74, 255)
PINK = (245, 170, 255, 255)
WHITE = (240, 228, 255, 255)
RED = (176, 18, 28, 255)
RED_DARK = (104, 8, 18, 255)
RED_LIGHT = (232, 70, 70, 255)
CLEAR = (0, 0, 0, 0)


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8", newline="\n")
    print("geschreven:", path.relative_to(RESOURCES))


def save_png(im, rel):
    path = ASSETS / "textures" / rel
    path.parent.mkdir(parents=True, exist_ok=True)
    im.save(path)
    print("geschreven:", path.relative_to(RESOURCES))


def face(frm, to, textures, skip=(), glow=False):
    """Eén doosje van een blokmodel: van {@code frm} tot {@code to} (pixels), met een plaatje per kant."""
    faces = {}
    for side in ("north", "south", "east", "west", "up", "down"):
        if side in skip:
            continue
        texture = textures.get(side, textures.get("rest")) if isinstance(textures, dict) else textures
        if texture:
            faces[side] = {"texture": texture}
    element = {"from": list(frm), "to": list(to), "faces": faces}
    if glow:
        element["shade"] = False
        element["neoforge_data"] = {"block_light": 15, "sky_light": 15, "ambient_occlusion": False}
    return element


def loot_table(name):
    write_json(DATA / "loot_table" / "blocks" / (name + ".json"), {
        "type": "minecraft:block",
        "pools": [{"rolls": 1, "conditions": [{"condition": "minecraft:survives_explosion"}],
                   "entries": [{"type": "minecraft:item", "name": "imttech:" + name}]}],
        "random_sequence": "imttech:blocks/" + name,
    })


def recipe(name, pattern, key, unlock):
    write_json(DATA / "recipe" / (name + ".json"), {
        "type": "minecraft:crafting_shaped", "category": "redstone", "key": key, "pattern": pattern,
        "result": {"id": "imttech:" + name},
    })
    # Het recept komt in je receptenboek zodra je het belangrijkste ingrediënt hebt.
    write_json(DATA / "advancement" / "recipes" / (name + ".json"), {
        "parent": "minecraft:recipes/root",
        "criteria": {
            "has_item": {"conditions": {"items": [{"items": unlock}]}, "trigger": "minecraft:inventory_changed"},
            "has_the_recipe": {"conditions": {"recipe": "imttech:" + name}, "trigger": "minecraft:recipe_unlocked"},
        },
        "requirements": [["has_the_recipe", "has_item"]],
        "rewards": {"recipes": ["imttech:" + name]},
    })


def add_to_tag(path, ids):
    """Zet deze ids in een tag-bestand (als ze er nog niet in staan), en laat de rest staan."""
    data = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {"replace": False, "values": []}
    for entry in ids:
        if entry not in data["values"]:
            data["values"].append(entry)
    write_json(path, data)


# ================================================================ De items

def soul_crystal():
    """Een paars kristal: een ruit met een lichte kern, een lichte rand linksboven en een donkere rechtsonder."""
    im = Image.new("RGBA", (16, 16), CLEAR)
    rows = {  # y: (x0, x1)
        1: (7, 8), 2: (6, 9), 3: (5, 10), 4: (5, 10), 5: (4, 11), 6: (4, 11), 7: (4, 11), 8: (4, 11),
        9: (5, 10), 10: (5, 10), 11: (6, 9), 12: (6, 9), 13: (7, 8), 14: (7, 8),
    }
    for y, (x0, x1) in rows.items():
        for x in range(x0, x1 + 1):
            colour = PURPLE
            if x == x0 or (y <= 2 and x <= 7):
                colour = PINK                       # de lichte kant
            if x == x1 or y >= 13:
                colour = PURPLE_DIM                 # de schaduwkant
            if x in (7, 8) and 4 <= y <= 10:
                colour = WHITE if y in (5, 6) else PINK   # de gloeiende kern
            im.putpixel((x, y), colour)
    # Een donker randje eromheen, zodat hij ook op een lichte achtergrond te zien is.
    outline = Image.new("RGBA", (16, 16), CLEAR)
    for x in range(16):
        for y in range(16):
            if im.getpixel((x, y))[3] == 0 and any(
                    0 <= x + dx < 16 and 0 <= y + dy < 16 and im.getpixel((x + dx, y + dy))[3] > 0
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                outline.putpixel((x, y), PURPLE_DARK)
    outline.alpha_composite(im)
    save_png(outline, "item/soul_crystal.png")
    write_json(ASSETS / "models" / "item" / "soul_crystal.json", {
        "parent": "minecraft:item/generated", "textures": {"layer0": "imttech:item/soul_crystal"},
    })


def blood_drop():
    """Een rode druppel met een glimlichtje."""
    im = Image.new("RGBA", (16, 16), CLEAR)
    rows = {
        2: (8, 8), 3: (7, 8), 4: (7, 9), 5: (6, 9), 6: (6, 10), 7: (5, 10), 8: (4, 11), 9: (4, 11),
        10: (4, 11), 11: (4, 11), 12: (5, 10), 13: (6, 9),
    }
    for y, (x0, x1) in rows.items():
        for x in range(x0, x1 + 1):
            colour = RED
            if x == x1 or y == 13 or (y == 12 and x >= 9):
                colour = RED_DARK
            im.putpixel((x, y), colour)
    for x, y in ((6, 8), (5, 9), (5, 10), (6, 7)):
        im.putpixel((x, y), RED_LIGHT)
    im.putpixel((6, 9), WHITE)
    save_png(im, "item/blood_drop.png")
    write_json(ASSETS / "models" / "item" / "blood_drop.json", {
        "parent": "minecraft:item/generated", "textures": {"layer0": "imttech:item/blood_drop"},
    })


# ================================================================ De Crystal Cradle

def crystal_cradle():
    """
    Een voet van donker staal met paarse lijnen, een zuil, en een schaal waar het kristal boven zweeft. Staat de machine aan,
    dan gloeien de lijnen en de ring in de schaal (een dun laagje dat zelf licht geeft).
    """
    def side(lit):
        im = Image.new("RGBA", (16, 16), STEEL_DARK)
        d = ImageDraw.Draw(im)
        d.rectangle([0, 0, 15, 15], outline=OBSIDIAN)
        d.line([2, 2, 13, 2], fill=STEEL_LIGHT)
        d.line([2, 13, 13, 13], fill=STEEL)
        line = PURPLE if lit else PURPLE_DIM
        d.line([3, 7, 12, 7], fill=line)
        d.line([7, 4, 7, 11], fill=line)
        d.line([8, 4, 8, 11], fill=line)
        return im

    def top(lit):
        im = Image.new("RGBA", (16, 16), STEEL_DARK)
        d = ImageDraw.Draw(im)
        d.rectangle([0, 0, 15, 15], outline=OBSIDIAN)
        d.rectangle([3, 3, 12, 12], outline=STEEL_LIGHT)
        ring = PURPLE if lit else PURPLE_DIM
        d.rectangle([5, 5, 10, 10], outline=ring)
        d.rectangle([7, 7, 8, 8], fill=PINK if lit else PURPLE_DARK)
        # Vier pijltjes naar de vier kanten: daar horen de lasers.
        for x, y in ((7, 1), (8, 1), (7, 14), (8, 14), (1, 7), (1, 8), (14, 7), (14, 8)):
            d.point((x, y), fill=ring)
        return im

    save_png(side(False), "block/crystal_cradle_side.png")
    save_png(top(False), "block/crystal_cradle_top.png")
    # De gloeiende laagjes: alleen het paars, de rest doorzichtig.
    for name, lit in (("crystal_cradle_side_glow", side(True)), ("crystal_cradle_top_glow", top(True))):
        glow = Image.new("RGBA", (16, 16), CLEAR)
        for x in range(16):
            for y in range(16):
                if lit.getpixel((x, y)) in (PURPLE, PINK):
                    glow.putpixel((x, y), lit.getpixel((x, y)))
        save_png(glow, "block/" + name + ".png")

    textures = {"particle": "imttech:block/crystal_cradle_side", "side": "imttech:block/crystal_cradle_side",
                "top": "imttech:block/crystal_cradle_top", "side_glow": "imttech:block/crystal_cradle_side_glow",
                "top_glow": "imttech:block/crystal_cradle_top_glow"}
    body = [
        face([1, 0, 1], [15, 3, 15], {"up": "#top", "down": "#top", "rest": "#side"}),
        face([5, 3, 5], [11, 9, 11], "#side", skip=("up", "down")),
        face([3, 9, 3], [13, 12, 13], {"up": "#top", "down": "#top", "rest": "#side"}),
    ]
    glow = [
        face([4.95, 3, 4.95], [11.05, 9, 11.05], "#side_glow", skip=("up", "down"), glow=True),
        face([3, 12, 3], [13, 12.05, 13], {"up": "#top_glow"}, glow=True),
    ]
    write_json(ASSETS / "models" / "block" / "crystal_cradle.json", {
        "parent": "block/block", "render_type": "minecraft:cutout", "textures": textures, "elements": body,
    })
    write_json(ASSETS / "models" / "block" / "crystal_cradle_on.json", {
        "parent": "block/block", "render_type": "minecraft:cutout", "textures": textures, "elements": body + glow,
    })
    write_json(ASSETS / "blockstates" / "crystal_cradle.json", {"variants": {
        "lit=false": {"model": "imttech:block/crystal_cradle"},
        "lit=true": {"model": "imttech:block/crystal_cradle_on"},
    }})
    write_json(ASSETS / "models" / "item" / "crystal_cradle.json", {"parent": "imttech:block/crystal_cradle"})
    loot_table("crystal_cradle")
    recipe("crystal_cradle", ["TET", "ODO", "TCT"], {
        "T": {"item": "imttech:titanium_ingot"}, "E": {"item": "minecraft:ender_eye"},
        "O": {"tag": "c:obsidians"}, "D": {"tag": "c:storage_blocks/diamond"}, "C": {"item": "imttech:raven_circuit"},
    }, unlock="imttech:soul_crystal")


# ================================================================ De Focus Laser

def focus_laser():
    """
    Een voet, een nek en een laserkop met de lens naar het noorden. Schijnt hij, dan gloeit de lens (een laagje dat zelf
    licht geeft) en de streep bovenop.
    """
    def body_texture():
        im = Image.new("RGBA", (16, 16), STEEL)
        d = ImageDraw.Draw(im)
        d.rectangle([0, 0, 15, 15], outline=STEEL_DARK)
        d.line([2, 3, 13, 3], fill=STEEL_LIGHT)
        for x in (4, 7, 10):
            d.line([x, 6, x, 12], fill=STEEL_DARK)     # koelribben
        return im

    def lens(lit):
        im = Image.new("RGBA", (16, 16), STEEL_DARK)
        d = ImageDraw.Draw(im)
        d.rectangle([0, 0, 15, 15], outline=OBSIDIAN)
        d.ellipse([3, 3, 12, 12], fill=OBSIDIAN, outline=STEEL_LIGHT)
        d.ellipse([5, 5, 10, 10], fill=PURPLE if lit else PURPLE_DARK)
        d.rectangle([7, 7, 8, 8], fill=WHITE if lit else PURPLE_DIM)
        return im

    save_png(body_texture(), "block/focus_laser_side.png")
    save_png(lens(False), "block/focus_laser_lens.png")
    save_png(lens(True), "block/focus_laser_lens_on.png")

    def model(lit):
        textures = {"particle": "imttech:block/focus_laser_side", "side": "imttech:block/focus_laser_side",
                    "lens": "imttech:block/focus_laser_lens_on" if lit else "imttech:block/focus_laser_lens"}
        elements = [
            face([2, 0, 2], [14, 3, 14], "#side"),
            face([5, 3, 5], [11, 6, 11], "#side", skip=("up", "down")),
            face([3, 6, 4], [13, 14, 13], "#side", skip=("north",)),
            # De voorkant van de kop, met de lens (het hele plaatje over dit vlak).
            {"from": [3, 6, 3], "to": [13, 14, 4],
             "faces": {"north": {"texture": "#lens", "uv": [0, 0, 16, 16]}, "up": {"texture": "#side"},
                       "down": {"texture": "#side"}, "east": {"texture": "#side"}, "west": {"texture": "#side"}}},
        ]
        if lit:
            elements[-1]["shade"] = False
            elements[-1]["neoforge_data"] = {"block_light": 15, "sky_light": 15, "ambient_occlusion": False}
        return {"parent": "block/block", "textures": textures, "elements": elements}

    write_json(ASSETS / "models" / "block" / "focus_laser.json", model(False))
    write_json(ASSETS / "models" / "block" / "focus_laser_on.json", model(True))
    variants = {}
    for facing, y in {"north": 0, "east": 90, "south": 180, "west": 270}.items():
        for lit in (False, True):
            option = {"model": "imttech:block/focus_laser_on" if lit else "imttech:block/focus_laser"}
            if y:
                option["y"] = y
            variants[f"facing={facing},lit={'true' if lit else 'false'}"] = option
    write_json(ASSETS / "blockstates" / "focus_laser.json", {"variants": variants})
    write_json(ASSETS / "models" / "item" / "focus_laser.json", {"parent": "imttech:block/focus_laser"})
    loot_table("focus_laser")
    recipe("focus_laser", ["TGT", "DLC", "TOT"], {
        "T": {"item": "imttech:titanium_ingot"}, "G": {"tag": "c:glass_blocks/colorless"}, "D": {"tag": "c:gems/diamond"},
        "L": {"item": "imttech:laser_emitter"}, "C": {"item": "imttech:computer_chip"}, "O": {"tag": "c:obsidians"},
    }, unlock="imttech:soul_crystal")


# ================================================================ Schade en tags

def damage_and_tags():
    """De schade van de overname: dwars door harnas, schild en betoveringen, en zonder duw (zoals het gifgas)."""
    write_json(DATA / "damage_type" / "soul_link.json", {
        "exhaustion": 0.0, "message_id": "imttech.soul_link", "scaling": "never",
    })
    tags = RESOURCES / "data" / "minecraft" / "tags"
    for name in ("bypasses_armor", "bypasses_enchantments", "bypasses_shield", "no_knockback"):
        add_to_tag(tags / "damage_type" / (name + ".json"), ["imttech:soul_link"])
    add_to_tag(tags / "block" / "mineable" / "pickaxe.json", ["imttech:crystal_cradle", "imttech:focus_laser"])
    # Net als obsidiaan: een diamanten houweel of beter.
    add_to_tag(tags / "block" / "needs_diamond_tool.json", ["imttech:crystal_cradle", "imttech:focus_laser"])


if __name__ == "__main__":
    soul_crystal()
    blood_drop()
    crystal_cradle()
    focus_laser()
    damage_and_tags()
