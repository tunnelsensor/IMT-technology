"""Pomp: de schroef onder de pomp (hoofdstuk 178). Een diagonaal streepjespatroon dat per frame opschuift, zodat de schroef
lijkt te draaien als de pomp aan staat. Schrijft alleen pump_screw.png (+ mcmeta) en pump_screw_still.png."""
from PIL import Image
import os
OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "imttech", "textures", "block")
DARK, LIGHT = (0x4A, 0x52, 0x5C, 255), (0xB4, 0xBC, 0xC6, 255)

def frame(k):
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), LIGHT if (x + y - k) % 4 < 2 else DARK)
    return im

sheet = Image.new("RGBA", (16, 64))
for k in range(4):
    sheet.paste(frame(k), (0, 16 * k))
sheet.save(os.path.join(OUT, "pump_screw.png"))
open(os.path.join(OUT, "pump_screw.png.mcmeta"), "w").write('{"animation": {"frametime": 2}}')
frame(0).save(os.path.join(OUT, "pump_screw_still.png"))
