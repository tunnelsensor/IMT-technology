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


# De bocht (20 december): een kwart cirkel om de linkerbovenhoek, van de westkant naar de noordkant. Voor de rechterbocht
# spiegelt het model dit plaatje. De pijlpunten lopen over de boog; frame 0..7 schuift ze 1 pixel op.
import math


def turn_frame(shift):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))   # buiten de boog doorzichtig (het model is cutout)
    for y in range(16):
        for x in range(16):
            r = math.hypot(x + 0.5, y + 0.5)
            if r <= 16.0:                                    # even breed als de rechte band: tot de overkant van het blok
                if r < 2.0 or r > 14.0:
                    im.putpixel((x, y), RAIL)
                else:
                    im.putpixel((x, y), BAND2 if int(r * 1.5 + shift) % 4 == 0 else BAND)
    period = 8.0
    for k in range(3):
        s = (k * period + shift) % (period * 3)             # afstand langs de boog (pixels) vanaf de westkant
        a = math.pi / 2 - s / 8.0                           # hoek: 90 graden = westkant, 0 = noordkant
        if a < -0.1:
            continue
        nx, ny = math.cos(a), math.sin(a)                   # naar buiten
        tx, ty = math.sin(a), -math.cos(a)                  # looprichting
        for w in range(-4, 4):
            for t in (0.0, 1.0):
                px = 8 * nx + (w + 0.5) * nx * 0 + (w + 0.5) * (-ty) * -1 * 0
                # punt: midden van de boog + zijwaarts w langs de straal, een stukje terug naarmate |w| groter
                cx = 8 * nx + (w + 0.5) * nx - (abs(w + 0.5) - t) * tx * 1.0
                cy = 8 * ny + (w + 0.5) * ny - (abs(w + 0.5) - t) * ty * 1.0
                ix, iy = int(cx), int(cy)
                if 0 <= ix < 16 and 0 <= iy < 16 and 3.0 <= math.hypot(ix + 0.5, iy + 0.5) <= 13.0:
                    im.putpixel((ix, iy), CHEV)
    return im


turn = Image.new("RGBA", (16, 16 * FRAMES))
for f in range(FRAMES):
    turn.paste(turn_frame(f), (0, 16 * f))
turn.save(os.path.join(OUT, "belt_turn.png"))
turn_frame(0).save(os.path.join(OUT, "belt_turn_still.png"))
with open(os.path.join(OUT, "belt_turn.png.mcmeta"), "w") as fh:
    json.dump({"animation": {"frametime": 2}}, fh)
