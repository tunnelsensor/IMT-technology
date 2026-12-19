"""Tekent de bewegende bovenkant van de Belt (hoofdstuk 178): gele pijlpunten die over een donkere band naar voren lopen,
8 plaatjes onder elkaar met een .mcmeta. Alleen dit ene plaatje. Gebruik: py -3 tools/generate_belt_texture.py"""
import json
import os
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "imttech", "textures", "block")
RAIL, BAND, BAND2, CHEV = (96, 96, 104, 255), (58, 58, 66, 255), (50, 50, 58, 255), (230, 190, 40, 255)
FRAMES = 8


def frame(shift):
    im = Image.new("RGBA", (16, 16), BAND)
    for y in range(16):
        for x in range(16):
            if x < 2 or x > 13:
                im.putpixel((x, y), RAIL)
            elif (y + shift) % 4 == 0:
                im.putpixel((x, y), BAND2)          # dwarsribbels van de band
    for k in range(2):                              # twee pijlpunten per ronde van 8 pixels
        apex = (k * 8 - shift) % 16
        for dx in range(-4, 4):
            y = (apex + abs(dx + 0.5) - 0.5 + 0.5) % 16
            x = 8 + dx
            for dy in (0, 1):
                im.putpixel((x, int(y + dy) % 16), CHEV)
    return im


strip = Image.new("RGBA", (16, 16 * FRAMES))
for f in range(FRAMES):
    strip.paste(frame(f), (0, 16 * f))
strip.save(os.path.join(OUT, "belt_top.png"))
with open(os.path.join(OUT, "belt_top.png.mcmeta"), "w") as fh:
    json.dump({"animation": {"frametime": 2}}, fh)
print("klaar")
