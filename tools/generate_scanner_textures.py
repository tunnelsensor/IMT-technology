"""Tekent opnieuw de twaalf plaatjes van de scanners en de bewegingssensor (alleen deze; generate_textures.py
herschrijft er veel meer). Gebruik: py -3 tools/generate_scanner_textures.py"""
import math
import os
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "imttech", "textures", "block")
BODY, EDGE, SCREEN, SLOT, LED = (40, 43, 50, 255), (22, 23, 27, 255), (12, 13, 16, 255), (66, 70, 80, 255), (63, 216, 255, 255)
STATES = {"ok": (80, 230, 120, 255), "busy": (255, 170, 40, 255), "denied": (240, 70, 60, 255), "off": (150, 160, 170, 255)}


def base():
    im = Image.new("RGBA", (16, 16), BODY)
    for i in range(16):
        for xy in ((i, 0), (i, 15), (0, i), (15, i)):
            im.putpixel(xy, EDGE)
    for y in range(2, 11):          # het scherm
        for x in range(2, 14):
            im.putpixel((x, y), SCREEN)
    for x in range(4, 12):          # de gleuf eronder
        im.putpixel((x, 12), SLOT)
        im.putpixel((x, 13), EDGE)
    im.putpixel((13, 13), LED)      # lampje
    return im


def put(im, x, y, c):
    if 2 <= x <= 13 and 2 <= y <= 10:
        im.putpixel((x, y), c)


def eye(c):
    im = base()
    cx, cy = 7.5, 6.0
    for x in range(2, 14):
        t = (x - cx) / 5.5
        if abs(t) <= 1:
            h = 3.2 * (1 - t * t) ** 0.8
            put(im, x, round(cy - h), c)   # bovenste ooglid
            put(im, x, round(cy + h), c)   # onderste ooglid
    for dx, dy in ((-1, -1), (0, -1), (1, -1), (-1, 0), (1, 0), (-1, 1), (0, 1), (1, 1)):
        put(im, round(cx - 0.5) + dx, 6 + dy, c)   # iris
    put(im, 7, 6, SCREEN)
    put(im, 8, 6, SCREEN)                          # pupil
    return im


FINGER = [
    "...####...",
    "..#....#..",
    ".#..##..#.",
    ".#.#..#.#.",
    ".#.#..#.#.",
    ".#.#.##.#.",
    ".#.#....#.",
    "...#..#...",
    "....##....",
]


def fingerprint(c):
    im = base()
    for row, line in enumerate(FINGER):
        for col, ch in enumerate(line):
            if ch == "#":
                put(im, 3 + col, 2 + row, c)
    return im


def motion(c):
    im = base()
    for dx in range(-2, 3):
        for dy in range(-2, 3):
            if dx * dx + dy * dy <= 5:
                put(im, 5 + dx, 6 + dy, c)             # de koepel
    for r in (4.0, 6.0):                               # de golven
        for a in range(-50, 51, 5):
            put(im, round(5 + r * math.cos(math.radians(a))), round(6 + r * math.sin(math.radians(a))), c)
    return im


for name, fn in (("eye_scanner", eye), ("fingerprint_scanner", fingerprint), ("motion_sensor", motion)):
    for state, colour in STATES.items():
        fn(colour).save(os.path.join(OUT, f"{name}_{state}.png"))
print("klaar")
