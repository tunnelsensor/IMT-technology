"""Tekent de twaalf plaatjes van de vingerscanner, de oogscanner en de bewegingssensor in de stijl van de keycardlezer:
hetzelfde kastje (6 bij 10 blokpixels, x 5-10, y 3-12), dezelfde rand, hetzelfde schermpje en dezelfde gleuf. Alleen het
symbool in het midden is anders en kleurt mee met de stand. 32x32 (2 pixels per blokpixel), anders past het symbool niet.
Gebruik: py -3 tools/generate_scanner_textures_hd.py"""
import os
from PIL import Image, ImageDraw

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "imttech", "textures", "block")
# Dezelfde kleuren als keycard_reader_textures in generate_textures.py.
BODY, EDGE, CYAN, CYAN_DARK = (40, 43, 50, 255), (22, 23, 27, 255), (63, 216, 255, 255), (16, 58, 76, 255)
SLOT_DARK, SLOT = (10, 10, 12, 255), (66, 70, 80, 255)
STATES = {"ok": (80, 240, 120, 255), "busy": (255, 170, 40, 255), "denied": (255, 60, 50, 255), "off": (150, 160, 170, 255)}

FINGER = [
    "..####..",
    ".#....#.",
    "#..##..#",
    "#.#..#.#",
    "#.#..#.#",
    ".#.##.#.",
    ".#....#.",
    "..#..#..",
]
EYE = [
    "........",
    "..####..",
    ".#....#.",
    "#..##..#",
    "#..##..#",
    ".#....#.",
    "..####..",
    "........",
]
MOTION = [
    ".....#..",
    "...#..#.",
    "##..#..#",
    "###.#..#",
    "###.#..#",
    "##..#..#",
    "...#..#.",
    ".....#..",
]


def plate(symbol, colour):
    im = Image.new("RGBA", (32, 32), BODY)
    d = ImageDraw.Draw(im)
    d.rectangle([10, 6, 21, 25], fill=EDGE)          # de donkere rand (1 blokpixel, zoals de lezer)
    d.rectangle([12, 8, 19, 23], fill=BODY)
    d.rectangle([12, 8, 19, 11], fill=CYAN_DARK)     # het schermpje
    d.rectangle([12, 8, 13, 9], fill=CYAN)
    for row, line in enumerate(symbol):              # het symbool (blokpixels y 6-9)
        for col, mark in enumerate(line):
            if mark == "#":
                im.putpixel((12 + col, 12 + row), colour)
    d.rectangle([12, 20, 19, 21], fill=SLOT_DARK)    # de gleuf
    d.rectangle([12, 22, 19, 23], fill=SLOT)
    return im


for name, symbol in (("fingerprint_scanner", FINGER), ("eye_scanner", EYE), ("motion_sensor", MOTION)):
    for state, colour in STATES.items():
        plate(symbol, colour).save(os.path.join(OUT, f"{name}_{state}.png"))
print("klaar")
