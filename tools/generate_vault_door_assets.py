"""Maakt de vier plaatjes van de vault door (hoofdstuk 167). Draai: py -3.12 tools/generate_vault_door_assets.py
Los van generate_textures.py, zodat die niet veertig andere plaatjes overschrijft."""
import random
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/imttech/textures/block"


def steel(rng, base=(86, 92, 100)):
    img = Image.new("RGB", (16, 16))
    for y in range(16):
        for x in range(16):
            n = rng.randint(-5, 5)
            img.putpixel((x, y), tuple(max(0, min(255, c + n)) for c in base))
    return img


def rivets(img):
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        img.putpixel((x, y), (150, 156, 164))
        img.putpixel((x + 1 if x < 8 else x - 1, y), (50, 54, 60))
    return img


def frame(img, light=(120, 126, 134), dark=(52, 56, 62)):
    for i in range(16):
        img.putpixel((i, 0), light)
        img.putpixel((0, i), light)
        img.putpixel((i, 15), dark)
        img.putpixel((15, i), dark)
    return img


def front(rng, glow):
    img = rivets(frame(steel(rng, (70, 76, 84))))
    # een rond draaiwiel in het midden, met een lampje
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if 4.5 <= d < 6:
                img.putpixel((x, y), (150, 156, 164))
            elif d < 2.2:
                img.putpixel((x, y), glow)
    for i in range(3, 13):
        img.putpixel((i, 7), (110, 116, 124))
        img.putpixel((7, i), (110, 116, 124))
    img.putpixel((7, 7), glow)
    img.putpixel((8, 8), glow)
    return img


def main():
    rng = random.Random(167)
    OUT.mkdir(parents=True, exist_ok=True)
    rivets(frame(steel(rng))).save(OUT / "vault_door_panel.png")
    frame(steel(rng, (64, 70, 78))).save(OUT / "vault_door_side.png")
    front(rng, (220, 50, 40)).save(OUT / "vault_door_front.png")
    front(rng, (60, 220, 90)).save(OUT / "vault_door_front_open.png")


if __name__ == "__main__":
    main()
