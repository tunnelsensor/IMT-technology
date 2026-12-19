"""Tekent de acht plaatjes van de vingerscanner en de oogscanner op 32x32 (veel kleine pixels: een echte vingerafdruk
en twee oogjes met detail). De bewegingssensor blijft zoals hij is (tools/generate_scanner_textures.py).
Gebruik: py -3 tools/generate_scanner_textures_hd.py"""
import math
import os
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "imttech", "textures", "block")
BODY, EDGE, SCREEN, SLOT, LED = (40, 43, 50, 255), (22, 23, 27, 255), (12, 13, 16, 255), (66, 70, 80, 255), (63, 216, 255, 255)
STATES = {"ok": (80, 230, 120, 255), "busy": (255, 170, 40, 255), "denied": (240, 70, 60, 255), "off": (150, 160, 170, 255)}
S = 32


def base():
    im = Image.new("RGBA", (S, S), BODY)
    for i in range(S):
        for t in (0, 1, S - 2, S - 1):
            im.putpixel((i, t), EDGE)
            im.putpixel((t, i), EDGE)
    for y in range(4, 22):
        for x in range(4, 28):
            im.putpixel((x, y), SCREEN)
    for x in range(8, 24):
        for y in (24, 25):
            im.putpixel((x, y), SLOT)
        im.putpixel((x, 26), EDGE)
    for dx in (0, 1):
        for dy in (0, 1):
            im.putpixel((26 + dx, 26 + dy), LED)
    return im


def dim(c, f):
    return (int(c[0] * f), int(c[1] * f), int(c[2] * f), 255)


def put(im, x, y, c):
    if 4 <= x < 28 and 4 <= y < 22:
        im.putpixel((x, y), c)


def fingerprint(c):
    im = base()
    cx, cy = 16.0, 13.4
    for y in range(4, 22):
        for x in range(4, 28):
            dx, dy = (x + 0.5 - cx) / 9.4, (y + 0.5 - cy) / 8.4
            r = math.hypot(dx, dy)
            if r > 1.0:
                continue
            a = math.atan2(dy, dx)
            # Gladde lijnen om een middelpunt (een wervel), iets uitgerekt naar beneden; een kleine onderbreking.
            w = r * 3.9 + 0.25 * r * math.sin(a + 0.6)
            if (w % 1.0) < 0.55 and not (1.4 < w < 2.2 and 0.2 < a < 1.0):
                put(im, x, y, c if r < 0.9 else dim(c, 0.7))
    return im


def eye_at(im, cx, cy, c, w=5.6, h=4.2):
    for x in range(int(cx - w - 1), int(cx + w + 2)):
        t = (x + 0.5 - cx) / w
        if abs(t) > 1:
            continue
        lid = h * (1 - t * t) ** 0.75
        yt, yb = round(cy - lid), round(cy + lid * 0.85)
        put(im, x, yt, c)
        put(im, x, yb, dim(c, 0.75))
        if abs(t) < 0.78 and x % 2 == 0:
            put(im, x, yt - 1, dim(c, 0.5))      # wimpers
    for x in range(int(cx - 3), int(cx + 4)):
        for y in range(int(cy - 3), int(cy + 4)):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if d <= 3.1 and abs(y + 0.5 - cy) < h * (1 - ((x + 0.5 - cx) / w) ** 2) ** 0.75:
                put(im, x, y, dim(c, 0.55) if d > 2.0 else c)       # het regenboogvlies
    for x in range(int(cx - 1), int(cx + 1)):
        for y in range(int(cy - 1), int(cy + 1)):
            put(im, x, y, SCREEN)                                  # de pupil
    put(im, int(cx) - 2, int(cy) - 2, (255, 255, 255, 255))        # een lichtpuntje


def eyes(c):
    im = base()
    eye_at(im, 10.0, 12.6, c)
    eye_at(im, 22.0, 12.6, c)
    return im


for name, fn in (("eye_scanner", eyes), ("fingerprint_scanner", fingerprint)):
    for state, colour in STATES.items():
        fn(colour).save(os.path.join(OUT, f"{name}_{state}.png"))
print("klaar")
