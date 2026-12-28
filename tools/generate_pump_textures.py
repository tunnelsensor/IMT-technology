"""De plaatjes van de Pump: donker staal, een blauwe ring op de wateraansluitingen, oranje op de stroompunten.
Draai: py -3.12 tools/generate_pump_textures.py"""
import random
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/imttech/textures/block"
DARK, STEEL, LIGHT = (30, 33, 39), (62, 68, 78), (118, 126, 138)
BLUE, BLUE_LIGHT = (38, 128, 224), (120, 200, 255)
ORANGE, ORANGE_LIGHT = (208, 112, 34), (255, 176, 84)


def casing(rng):
    img = Image.new("RGB", (16, 16))
    for y in range(16):
        for x in range(16):
            n = rng.randint(-3, 3)
            img.putpixel((x, y), tuple(c + n for c in STEEL))
    return img


def rect(img, x0, y0, x1, y1, colour):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            img.putpixel((x, y), colour)


def side(rng):
    img = casing(rng)
    # Het pomphuis gebruikt u 4..12, v 6..14: een lichte rand boven, een blauwe band en ribben eronder.
    rect(img, 0, 6, 15, 6, LIGHT)
    rect(img, 0, 11, 15, 11, BLUE)
    rect(img, 0, 13, 15, 13, DARK)
    for x in (5, 7, 9, 11):
        rect(img, x, 7, x, 9, DARK)
    rect(img, 0, 14, 15, 15, (44, 48, 56))
    return img


def top(rng):
    img = casing(rng)
    rect(img, 4, 4, 11, 11, LIGHT)
    rect(img, 5, 5, 10, 10, DARK)
    for x in (6, 8):
        rect(img, x, 5, x, 10, STEEL)
    return img


def port(rng, ring, glow):
    """Een aansluiting, midden op (8, 9): daar kijkt het model."""
    img = casing(rng)
    rect(img, 5, 6, 10, 11, LIGHT)
    rect(img, 6, 7, 9, 10, ring)
    rect(img, 7, 8, 8, 9, DARK)
    img.putpixel((6, 7), glow)
    return img


def main():
    rng = random.Random(161)
    side(rng).save(OUT / "pump_side.png")
    top(rng).save(OUT / "pump_top.png")
    port(rng, BLUE, BLUE_LIGHT).save(OUT / "pump_front.png")
    port(rng, ORANGE, ORANGE_LIGHT).save(OUT / "pump_power.png")


if __name__ == "__main__":
    main()
