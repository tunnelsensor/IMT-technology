"""Hoofdstuk 166: maakt de plaatjes, modellen en blockstates van de relay piston.

Pakt de gewone zuiger-plaatjes uit de Minecraft-jar, kleurt ze blauw (de kleur van het relais) en schrijft de modellen. Draai:
  py tools/make_relay_piston_assets.py <pad naar minecraft_1.21.1_client.jar>
Het raakt generate_textures.py niet aan (die herschrijft zo'n 40 andere plaatjes).
"""
import io, json, sys, zipfile
from pathlib import Path
from PIL import Image

root = Path(__file__).resolve().parent.parent / "src/main/resources/assets/imttech"
jar = zipfile.ZipFile(sys.argv[1])

def tint(name, out):
    img = Image.open(io.BytesIO(jar.read(f"assets/minecraft/textures/block/{name}.png"))).convert("RGBA")
    px = img.load()
    for x in range(img.width):
        for y in range(img.height):
            r, g, b, a = px[x, y]
            v = (r * 30 + g * 59 + b * 11) / 100
            px[x, y] = (int(min(255, v * 0.55)), int(min(255, v * 0.95)), int(min(255, v * 1.25 + 8)), a)
    (root / "textures/block").mkdir(parents=True, exist_ok=True)
    img.save(root / f"textures/block/{out}.png")

tint("piston_side", "relay_piston_side")
tint("piston_bottom", "relay_piston_bottom")
tint("piston_top", "relay_piston_top")
tint("piston_top_sticky", "relay_piston_top_sticky")

def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")

for name, top in (("relay_piston", "relay_piston_top"), ("relay_sticky_piston", "relay_piston_top_sticky")):
    write(root / f"models/block/{name}.json", {"parent": "minecraft:block/template_piston", "textures": {
        "bottom": "imttech:block/relay_piston_bottom", "platform": f"imttech:block/{top}", "side": "imttech:block/relay_piston_side"}})
    write(root / f"models/block/{name}_base.json", {"parent": "minecraft:block/piston_extended", "textures": {
        "bottom": "imttech:block/relay_piston_bottom", "side": "imttech:block/relay_piston_side", "inside": "minecraft:block/piston_inner"}})
    write(root / f"models/item/{name}.json", {"parent": "minecraft:block/cube_bottom_top", "textures": {
        "bottom": "imttech:block/relay_piston_bottom", "side": "imttech:block/relay_piston_side", "top": f"imttech:block/{top}"}})
    rot = {"down": {"x": 90}, "up": {"x": 270}, "north": {}, "south": {"y": 180}, "west": {"y": 270}, "east": {"y": 90}}
    variants = {}
    for facing, r in rot.items():
        for ext in ("false", "true"):
            model = f"imttech:block/{name}" + ("_base" if ext == "true" else "")
            for on in ("false", "true"):
                variants[f"extended={ext},facing={facing},on={on}"] = {"model": model, **r}
    write(root / f"blockstates/{name}.json", {"variants": variants})
