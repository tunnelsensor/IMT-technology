"""Smelter en casing (hoofdstuk 178): stalen platen met klinknagels, en een ovendeur die dof of gloeiend is.
Schrijft smelter_casing, smelter_front(_lit), cast_side, cast_top(_ingot/_molten) en pipe (opnieuw draaien is veilig)."""
from PIL import Image
import os
OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "imttech", "textures", "block")

def plate():
    im = Image.new("RGBA", (16, 16), (0x4A, 0x50, 0x59, 255))
    for i in range(16):
        for c, pts in (((0x2C, 0x30, 0x36, 255), [(i, 0), (i, 15), (0, i), (15, i)]),):
            for p in pts:
                im.putpixel(p, c)
        im.putpixel((i, 1), (0x66, 0x6D, 0x78, 255)); im.putpixel((1, i), (0x5C, 0x63, 0x6D, 255))
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        im.putpixel((x, y), (0x8A, 0x92, 0x9E, 255)); im.putpixel((x + (1 if x < 8 else -1), y + (1 if y < 8 else -1)), (0x2C, 0x30, 0x36, 255))
    return im

def front(lit):
    im = plate()
    for y in range(3, 13):
        for x in range(3, 13):
            edge = x in (3, 12) or y in (3, 12)
            if edge:
                im.putpixel((x, y), (0x22, 0x25, 0x2A, 255))
            elif lit:
                t = (y - 4) / 8
                im.putpixel((x, y), (255, int(215 - 90 * t), int(90 - 60 * t), 255))
            else:
                im.putpixel((x, y), (0x16, 0x14, 0x14, 255))
    for y in (5, 7, 9, 11):
        for x in range(4, 12):
            im.putpixel((x, y), (0x3A, 0x2A, 0x24, 255) if lit else (0x4A, 0x40, 0x3C, 255))
    return im

plate().save(os.path.join(OUT, "smelter_casing.png"))
front(False).save(os.path.join(OUT, "smelter_front.png"))
front(True).save(os.path.join(OUT, "smelter_front_lit.png"))

# Gietvorm en pijp in dezelfde stijl (hoofdstuk 178, review 20 december): stalen platen, de bak als donkere kuil.
from PIL import Image as _Image
def _basin(name):
    old = _Image.open(os.path.join(OUT, name + ".png")).convert("RGBA") if os.path.exists(os.path.join(OUT, name + ".png")) else None
    im = plate()
    for y in range(3, 13):
        for x in range(3, 13):
            edge = x in (3, 12) or y in (3, 12)
            im.putpixel((x, y), (0x22, 0x25, 0x2A, 255) if edge else old.getpixel((x, y)))
    return im
import shutil as _sh
_keep = {n: _Image.open(os.path.join(OUT, n + ".png")).convert("RGBA") for n in ("cast_top", "cast_top_ingot", "cast_top_molten")}
for _n in _keep:
    _im = plate()
    for y in range(3, 13):
        for x in range(3, 13):
            edge = x in (3, 12) or y in (3, 12)
            _im.putpixel((x, y), (0x22, 0x25, 0x2A, 255) if edge else _keep[_n].getpixel((x, y)))
    _im.save(os.path.join(OUT, _n + ".png"))
plate().save(os.path.join(OUT, "cast_side.png"))
_p = plate()
for i in range(16):
    for y in (6, 9):
        _p.putpixel((i, y), (0x2C, 0x30, 0x36, 255))
    _p.putpixel((i, 7), (0x7A, 0x82, 0x8E, 255)); _p.putpixel((i, 8), (0x66, 0x6D, 0x78, 255))
_p.save(os.path.join(OUT, "pipe.png"))
