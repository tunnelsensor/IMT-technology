"""Tekent de acht plaatjes van de vingerscanner en de oogscanner in dezelfde stijl als de keycardlezer (16x16: een klein
plaatje op de donkere achtergrond, met donkere rand, lampje, scherm en gleuf; alleen het symbool is anders). Hoofdstuk 180.
De bewegingssensor blijft zoals hij is (tools/generate_scanner_textures.py). Gebruik: py -3 tools/generate_scanner_textures_hd.py"""
import os
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "imttech", "textures", "block")
BG, EDGE, LED, HEAD, SCREEN, SLOT_DARK, SLOT = (40, 43, 50, 255), (22, 23, 27, 255), (63, 216, 255, 255), (16, 58, 76, 255), \
    (28, 31, 37, 255), (10, 10, 12, 255), (66, 70, 80, 255)
STATES = {"ok": (80, 230, 120, 255), "busy": (255, 170, 40, 255), "denied": (240, 70, 60, 255), "off": (150, 160, 170, 255)}

FINGER = [
    "..####..",
    ".#....#.",
    "#..##..#",
    "#.#..#.#",
    ".#.##.#.",
    "..#..#..",
]
EYES = [
    "........",
    ".##..##.",
    "#..##..#",
    "#..##..#",
    ".##..##.",
    "........",
]


def plate(symbol, colour):
    im = Image.new("RGBA", (16, 16), BG)
    for x in range(3, 13):                      # de plaat: 10 breed, 12 hoog, met een donkere rand
        for y in range(2, 14):
            edge = x in (3, 12) or y in (2, 13)
            im.putpixel((x, y), EDGE if edge else SCREEN)
    for x in range(4, 12):                      # de kop met het lampje (zoals bij de lezer)
        im.putpixel((x, 3), HEAD)
        im.putpixel((x, 4), HEAD)
    im.putpixel((4, 3), LED)
    for x in range(4, 12):                      # de gleuf onderaan
        im.putpixel((x, 11), SLOT_DARK)
        im.putpixel((x, 12), SLOT)
    for row, line in enumerate(symbol):         # het symbool in het scherm (x 4-11, y 5-10)
        for col, ch in enumerate(line):
            if ch == "#":
                im.putpixel((4 + col, 5 + row), colour)
    return im


for name, symbol in (("fingerprint_scanner", FINGER), ("eye_scanner", EYES)):
    for state, colour in STATES.items():
        plate(symbol, colour).save(os.path.join(OUT, f"{name}_{state}.png"))
print("klaar")
