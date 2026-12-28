"""Maakt de vier plaatjes van de vault door (hoofdstuk 167). Draai: py -3.12 tools/generate_vault_door_assets.py
Los van generate_textures.py, zodat die niet veertig andere plaatjes overschrijft."""
import random
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/imttech/textures/block"


S = 32  # 32x32: genoeg voor groeven en schuine hoeken

DARK, GROOVE, BASE, PLATE, LIGHT = (34, 37, 42), (48, 52, 59), (96, 102, 110), (116, 122, 131), (158, 165, 174)


def noise(rng, colour, amount=3):
    n = rng.randint(-amount, amount)
    return tuple(max(0, min(255, c + n)) for c in colour)


def base(rng, colour=BASE):
    img = Image.new("RGB", (S, S))
    for y in range(S):
        for x in range(S):
            img.putpixel((x, y), noise(rng, colour))
    return img


def plate(rng, img, x0, y0, x1, y1, cut, fill=PLATE):
    """Een verhoogde plaat met afgeschuinde hoeken: licht boven en links, donker onder en rechts."""
    def inside(x, y):
        if not (x0 <= x <= x1 and y0 <= y <= y1):
            return False
        return min(x - x0, x1 - x) + min(y - y0, y1 - y) >= cut

    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            if not inside(x, y):
                continue
            if not inside(x, y - 1) or not inside(x - 1, y):
                colour = LIGHT
            elif not inside(x, y + 1) or not inside(x + 1, y):
                colour = DARK
            else:
                colour = noise(rng, fill)
            img.putpixel((x, y), colour)


def rect(img, x0, y0, x1, y1, colour):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            img.putpixel((x, y), colour)


def panel(rng):
    """Blastdoor: zware platen met schuine hoeken en diepe groeven. Sluit links/rechts en boven/onder op zichzelf aan."""
    img = base(rng)
    rect(img, 0, 0, 31, 1, DARK)          # diepe voeg tussen de rijen
    rect(img, 0, 2, 31, 2, LIGHT)
    rect(img, 0, 31, 31, 31, GROOVE)
    plate(rng, img, 2, 5, 29, 28, 6)
    plate(rng, img, 6, 9, 25, 24, 4, BASE)
    for y in (13, 18):                    # twee brede sleuven
        rect(img, 9, y, 22, y + 1, DARK)
        rect(img, 9, y + 2, 22, y + 2, LIGHT)
    rect(img, 0, 15, 1, 18, DARK)         # koppeling met het volgende paneel
    rect(img, 30, 15, 31, 18, DARK)
    return img


def side(rng):
    img = base(rng, (70, 76, 85))
    rect(img, 0, 0, 31, 1, DARK)
    for x in (7, 23):
        rect(img, x, 2, x + 1, 31, DARK)
        rect(img, x + 2, 2, x + 2, 31, LIGHT)
    return img


def front(rng, glow):
    """De motor: een plaat met drie schuine strepen en een lampje (rood dicht, groen open)."""
    img = base(rng)
    plate(rng, img, 1, 1, 30, 30, 5)
    plate(rng, img, 5, 5, 26, 17, 3, BASE)
    rect(img, 9, 9, 22, 13, DARK)
    rect(img, 10, 10, 21, 12, glow)
    for y in range(21, 27):
        for x in range(6, 26):
            img.putpixel((x, y), DARK if ((x + y) // 3) % 2 else (214, 170, 40))
    return img


def main():
    rng = random.Random(167)
    OUT.mkdir(parents=True, exist_ok=True)
    panel(rng).save(OUT / "vault_door_panel.png")
    side(rng).save(OUT / "vault_door_side.png")
    front(rng, (220, 50, 40)).save(OUT / "vault_door_front.png")
    front(rng, (60, 220, 90)).save(OUT / "vault_door_front_open.png")


if __name__ == "__main__":
    main()
