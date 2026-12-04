"""
Bouwt de Biebia's Industries Tower als Minecraft-structuurbestand (.nbt).

Gebruik (vanuit de hoofdmap van het project):
    python tools/generate_structure.py

Het resultaat komt in src/main/resources/data/imttech/structure/biebia_tower.nbt.

De toren is 41 x 110 x 41 blokken (met het voorplein erbij 41 x 110 x 55) en loopt
trapsgewijs naar boven toe smaller: elke keer dat de gevel een stukje naar binnen springt,
blijft de vloer eronder liggen als terras met een reling en lampjes. Van onder naar boven:

    0       het plein, met opritten, lichtmasten en plantenbakken
    1-11    de lobby: receptie met logowand, werkhoek, laadstation, zithoeken, vitrines
   12-22    het lab: watertanks, een pakstelling, een teslaspoel, werkbanken
   23-33    het archief: boekenkasten, leestafels, kaartentafel, betoveringstafel
   34-44    de hangar: landingscirkel, drone-docks (Biebia's security drones), een hangardeur, generatoren
   45-55    de woonverdieping: keuken, eettafel, tv-hoek, slaapkamer
   56-66    de beveiliging: schermenwand, serverkasten, een holotafel, de verborgen krachtcentrale
   67-76    de lasergang: negen rayshields en de omweg met drie deuren
   77-87    DE KLUIS: hier ligt de bril, achter bewakers en een laserkooi-val
   88-98    het penthouse: bar, lounge, piano, slaapplek, holotafel
   99-105   het dak: landingsdek, een uitstekend landingsplatform voor het harnas (oostkant),
            zonnepanelen, schotel, de arc-reactor-kroon met een baken
  106-109   de antennes

Buiten heeft hij koperen ribben over de volle hoogte, verlichte randen per verdieping en
een verlicht BIEBIA-logo op de zuidgevel.

De route naar boven: een glazen liftkoker (met ladder) van de lobby tot in de lasergang,
dan langs of om de lasers heen naar de ladder naar de kluis, en vanuit de kluis een ladder
langs de oostmuur door het penthouse tot op het dak.

Tip: je kunt de toren ook in het spel verbouwen met een structuurblok (Structure Block),
opslaan als "imttech:biebia_tower" en het .nbt-bestand uit je wereldmap (generated/)
hierheen kopiëren. Draai dit script dan niet meer, anders overschrijf je je eigen versie.
"""
import gzip
import struct
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "data" / "imttech" / "structure" / "biebia_tower.nbt"

# Minecraft 1.21.1 "world_version" (zie version.json in de Minecraft-jar).
DATA_VERSION = 3955

# Afmetingen van de toren: breedte (x), hoogte (y), diepte (z). De mal is aan de zuidkant
# langer dan de toren zelf: daar ligt het voorplein (FORECOURT blokken diep). Zo blijft alles in
# de toren op dezelfde plek staan.
SIZE_X, SIZE_Y = 41, 110
TOWER_Z = 41
FORECOURT = 14
SIZE_Z = TOWER_Z + FORECOURT

# De vloer van elke verdieping, en hoe ver de gevel daar naar binnen staat.
# (Grotere inset = smaller; daardoor ontstaan de terrassen.)
LOBBY_Y, LOBBY_IN = 1, 2
LAB_Y, LAB_IN = 12, 4
ARCHIVE_Y, ARCHIVE_IN = 23, 5
HANGAR_Y, HANGAR_IN = 34, 6
LIVING_Y, LIVING_IN = 45, 7
SECURITY_Y, SECURITY_IN = 56, 8
LASERS_Y, LASERS_IN = 67, 9
VAULT_Y, VAULT_IN = 77, 9
PENTHOUSE_Y, PENTHOUSE_IN = 88, 10
ROOF_Y, ROOF_IN = 99, 10
CROWN_Y = 104

# Het midden van de toren.
MID = SIZE_X // 2

# De liftkoker (een ladder in een glazen buis) van de lobby tot in de lasergang: hij komt
# boven aan de zuidkant van de lasergang uit. De ladder hangt tegen de achterwand (z + 1).
SHAFT_X, SHAFT_Z = MID, 30
# De ladder van de kluis door het penthouse naar het dak, langs de oostmuur.
EAST_LADDER_X, EAST_LADDER_Z = 29, MID


# --------------------------------------------------------------------- Heel kleine NBT-schrijver

TAG_END, TAG_INT, TAG_DOUBLE, TAG_STRING, TAG_LIST, TAG_COMPOUND = 0, 3, 6, 8, 9, 10


class Int:
    def __init__(self, value):
        self.value = value


class Double:
    """Een kommagetal in NBT (bijvoorbeeld de plek van een entity)."""
    def __init__(self, value):
        self.value = value


def tag_type(value):
    if isinstance(value, Int):
        return TAG_INT
    if isinstance(value, Double):
        return TAG_DOUBLE
    if isinstance(value, str):
        return TAG_STRING
    if isinstance(value, list):
        return TAG_LIST
    if isinstance(value, dict):
        return TAG_COMPOUND
    raise TypeError(value)


def write_payload(out, value):
    t = tag_type(value)
    if t == TAG_INT:
        out += struct.pack(">i", value.value)
    elif t == TAG_DOUBLE:
        out += struct.pack(">d", value.value)
    elif t == TAG_STRING:
        data = value.encode("utf-8")
        out += struct.pack(">H", len(data)) + data
    elif t == TAG_LIST:
        element_type = tag_type(value[0]) if value else TAG_END
        out += struct.pack(">bi", element_type, len(value))
        for item in value:
            write_payload(out, item)
    elif t == TAG_COMPOUND:
        for key, item in value.items():
            data = key.encode("utf-8")
            out += struct.pack(">b", tag_type(item)) + struct.pack(">H", len(data)) + data
            write_payload(out, item)
        out += struct.pack(">b", TAG_END)


def write_nbt(path, root):
    out = bytearray()
    out += struct.pack(">b", TAG_COMPOUND) + struct.pack(">H", 0)
    write_payload(out, root)
    path.parent.mkdir(parents=True, exist_ok=True)
    with gzip.open(path, "wb") as file:
        file.write(bytes(out))


# --------------------------------------------------------------------- Bouwstenen

blocks = {}


def put(x, y, z, block, props=None, nbt=None):
    """
    Zet één blok. props zijn de blokstanden (bv. facing), nbt is extra data (bv. een kist).
    Standen die je niet noemt, krijgen hun gewone waarde (dat doet Minecraft bij het laden).
    """
    if 0 <= x < SIZE_X and 0 <= y < SIZE_Y and 0 <= z < SIZE_Z:
        blocks[(x, y, z)] = (block, props or {}, nbt)


def fill(x0, y0, z0, x1, y1, z1, block, props=None):
    for x in range(min(x0, x1), max(x0, x1) + 1):
        for y in range(min(y0, y1), max(y0, y1) + 1):
            for z in range(min(z0, z1), max(z0, z1) + 1):
                put(x, y, z, block, props)


def frame(y, x0, z0, x1, z1, block, props=None):
    """Alleen de rand van een rechthoek op hoogte y."""
    for x in range(x0, x1 + 1):
        put(x, y, z0, block, props)
        put(x, y, z1, block, props)
    for z in range(z0, z1 + 1):
        put(x0, y, z, block, props)
        put(x1, y, z, block, props)


GLASS = "minecraft:light_blue_stained_glass"
DARK_GLASS = "minecraft:gray_stained_glass"
FRAME_BLOCK = "minecraft:light_gray_concrete"
FLOOR = "minecraft:white_concrete"
DARK_FLOOR = "minecraft:polished_deepslate"
STRIPE = "minecraft:light_blue_concrete"
TRIM = "minecraft:smooth_quartz"
LIGHT = "minecraft:sea_lantern"
# Gewaxt koper: dat blijft glanzend en wordt niet groen (het rood-goud blijft).
COPPER = "minecraft:waxed_copper_block"
RAIL = "minecraft:iron_bars"
DARK_WOOD = "minecraft:dark_oak_stairs"
QUARTZ_STAIRS = "minecraft:quartz_stairs"

LOOT = "imttech:chests/biebia_tower"
VAULT_LOOT = "imttech:chests/biebia_vault"

BARS = {"north": "false", "south": "false", "east": "false", "west": "false", "waterlogged": "false"}


def chest(x, y, z, facing, loot=LOOT):
    put(x, y, z, "minecraft:chest", {"facing": facing, "type": "single", "waterlogged": "false"},
        {"id": "minecraft:chest", "LootTable": loot})


def robot_dock(x, y, z, facing):
    """Een Robot Dock (hoofdstuk 60): hier zet Biebia's kern een bewakersrobot op (zie TowerRobots); op een kabel."""
    put(x, y, z, "imttech:robot_dock", {"facing": facing})


def security_turret(x, y, z):
    """Een beveiligingstorentje: schiet op indringers, tot iemand de toren hackt."""
    put(x, y, z, "imttech:security_turret", {"enabled": "true"})


def security_camera(x, y, z, face, facing, name, pan=0, tilt=0):
    """
    Een bewakingscamera (zie CameraBlock in de mod): aan de muur ("wall"), aan het plafond
    ("ceiling") of op de vloer ("floor"), kijkend naar {@code facing}, met een naam voor de
    bewakingsmuur. pan draait hem naar rechts (+) of links (-), tilt omlaag (+) of omhoog (-), in
    graden. Stroom krijgt hij van een kabel ernaast (zie wire_cameras).
    """
    put(x, y, z, "imttech:security_camera", {"face": face, "facing": facing, "online": "false"},
        {"id": "imttech:security_camera", "Name": name, "Pan": Int(pan), "Tilt": Int(tilt)})


def spawner(x, y, z, mob):
    """Een bewaker die pas wakker wordt als je dichtbij komt."""
    put(x, y, z, "minecraft:spawner", None,
        {"id": "minecraft:mob_spawner", "SpawnData": {"entity": {"id": mob}}})


def bounds(inset):
    """De vier randen van de gevel bij deze inset."""
    return inset, inset, SIZE_X - 1 - inset, TOWER_Z - 1 - inset


def stairs(x, y, z, facing, block=QUARTZ_STAIRS):
    """
    Een trap. De hoge kant zit aan de kant van {@code facing}: als stoel is dat de rugleuning,
    dus wie erop zit, kijkt de andere kant op.
    """
    put(x, y, z, block, {"facing": facing, "half": "bottom", "shape": "straight", "waterlogged": "false"})


def top_slab(x, y, z, block="minecraft:smooth_quartz_slab"):
    """Een halve plaat in de bovenste helft: een tafelblad zonder poten."""
    put(x, y, z, block, {"type": "top", "waterlogged": "false"})


def bottom_slab(x, y, z, block="minecraft:smooth_quartz_slab"):
    put(x, y, z, block, {"type": "bottom", "waterlogged": "false"})


def bulb(x, y, z):
    """Een koperen lamp die aan staat (en aan blijft: hij schakelt alleen op een redstone-puls)."""
    put(x, y, z, "minecraft:waxed_copper_bulb", {"lit": "true", "powered": "false"})


def hanging_lamp(x, y, z, chain=1):
    """Een lantaarn aan een ketting; y is het eerste blok onder het plafond."""
    for i in range(chain):
        put(x, y - i, z, "minecraft:chain", {"axis": "y", "waterlogged": "false"})
    put(x, y - chain, z, "minecraft:lantern", {"hanging": "true", "waterlogged": "false"})


def table_lamp(x, y, z):
    put(x, y, z, "minecraft:lantern", {"hanging": "false", "waterlogged": "false"})


def plant(x, y, z, kind="potted_fern"):
    put(x, y, z, "minecraft:" + kind)


def planter(x, y, z, flowering=True):
    """Een plantenbak: mos met een azalea erop (y is de hoogte van het mos)."""
    put(x, y, z, "minecraft:moss_block")
    put(x, y + 1, z, "minecraft:flowering_azalea" if flowering else "minecraft:azalea")


def rug(x0, z0, x1, z1, y, colour):
    fill(x0, y, z0, x1, y, z1, "minecraft:%s_carpet" % colour)


def desk(x, y, z, length, facing="south", chairs=(0,)):
    """Een bureau van quartz met een blad erop; de stoelen (trappen) staan aan de zuidkant."""
    for i in range(length):
        put(x + i, y, z, TRIM)
        bottom_slab(x + i, y + 1, z)
    for i in chairs:
        stairs(x + i, y, z + 1, facing, "minecraft:oak_stairs")


def screen(x0, y0, z, width, height, backlight_z=None):
    """
    Een scherm: een zwarte rand met blauw glas erin. Hangt het tegen een muur, geef dan
    {@code backlight_z}: daar (in de muur) komen lampen achter het glas, zodat het oplicht.
    """
    for i in range(width):
        for h in range(height):
            edge = i in (0, width - 1) or h in (0, height - 1)
            if edge:
                put(x0 + i, y0 + h, z, "minecraft:black_concrete")
            else:
                glass = "minecraft:cyan_stained_glass" if (i + h) % 3 == 0 else "minecraft:light_blue_stained_glass"
                put(x0 + i, y0 + h, z, glass)
                if backlight_z is not None:
                    put(x0 + i, y0 + h, backlight_z, LIGHT)


def server_rack(x, y, z, height, facing):
    """Een serverkast: een kolom roosterblokken (crafters) met bovenop een brandend lampje."""
    for h in range(height):
        put(x, y + h, z, "minecraft:crafter", {"orientation": facing + "_up", "crafting": "false",
                                               "triggered": "false"})
    bulb(x, y + height, z)


def arc_reactor(cx, cy, z):
    """Het arc-reactor-embleem, rechtop in het vlak z: een blauwe ring om een lichtgevende kern."""
    for dx in range(-2, 3):
        for dy in range(-2, 3):
            ring = max(abs(dx), abs(dy)) == 2
            corner = abs(dx) == 2 and abs(dy) == 2
            if corner:
                continue
            if ring:
                put(cx + dx, cy + dy, z, STRIPE)
            elif dx == 0 and dy == 0:
                put(cx + dx, cy + dy, z, LIGHT)
            else:
                put(cx + dx, cy + dy, z, "minecraft:white_concrete")


# --------------------------------------------------------------------- Gevel, terras en vloer

def curtain_wall(y0, y1, inset, glass=GLASS):
    """De glazen gevel: grote ramen tussen stalen kolommen, met koperen ribben op de hoeken."""
    x0, z0, x1, z1 = bounds(inset)
    for y in range(y0, y1 + 1):
        frame(y, x0, z0, x1, z1, glass)
        # De hoeken zijn koperen ribben: die lopen over de hele hoogte door, met om de drie
        # blokken een koperen lamp erin (zo zie je de toren 's nachts van ver).
        for (x, z) in ((x0, z0), (x0, z1), (x1, z0), (x1, z1)):
            if y % 3 == 0:
                bulb(x, y, z)
            else:
                put(x, y, z, COPPER)
        # Stalen kolommen ertussen, om de zes blokken.
        for x in range(x0 + 6, x1, 6):
            put(x, y, z0, FRAME_BLOCK)
            put(x, y, z1, FRAME_BLOCK)
        for z in range(z0 + 6, z1, 6):
            put(x0, y, z, FRAME_BLOCK)
            put(x1, y, z, FRAME_BLOCK)
        # Elke vijf blokken een quartz-band rond de toren.
        if (y - y0) % 5 == 4:
            frame(y, x0, z0, x1, z1, TRIM)


def terrace(y, outer_inset, inner_inset):
    """
    Het terras dat ontstaat waar de gevel naar binnen springt: de vloer van de verdieping
    eronder blijft liggen, met een reling en om de vier blokken een lampje in de rand (zo is
    elke verdieping 's nachts van ver te zien).
    """
    ox0, oz0, ox1, oz1 = bounds(outer_inset)
    ix0, iz0, ix1, iz1 = bounds(inner_inset)
    for x in range(ox0, ox1 + 1):
        for z in range(oz0, oz1 + 1):
            if x < ix0 or x > ix1 or z < iz0 or z > iz1:
                put(x, y, z, TRIM)
    for x in range(ox0, ox1 + 1):
        put(x, y + 1, oz0, RAIL, BARS)
        put(x, y + 1, oz1, RAIL, BARS)
        if (x - ox0) % 4 == 0:
            put(x, y, oz0, LIGHT)
            put(x, y, oz1, LIGHT)
    for z in range(oz0, oz1 + 1):
        put(ox0, y + 1, z, RAIL, BARS)
        put(ox1, y + 1, z, RAIL, BARS)
        if (z - oz0) % 4 == 0:
            put(ox0, y, z, LIGHT)
            put(ox1, y, z, LIGHT)


def floor_slab(y, inset, material=FLOOR, light_step=7):
    """
    Een verdiepingsvloer (en dus het plafond van de verdieping eronder), met een blauwe streep
    en lampen in een raster. De lampen zitten ín de vloer: van onderen zijn het plafondlampen,
    van boven lichtjes in de vloer. (Eerst werden ze hier weer overschreven door de vloer zelf,
    en was het binnen overal donker.)
    """
    x0, z0, x1, z1 = bounds(inset)
    fill(x0, y, z0, x1, y, z1, material)
    for x in range(x0, x1 + 1):
        put(x, y, MID, STRIPE)
    if light_step:
        for x in range(x0 + 3, x1, light_step):
            for z in range(z0 + 3, z1, light_step):
                put(x, y, z, LIGHT)


# --------------------------------------------------------------------- Het logo

# De letters van BIEBIA (Biebia's Industries), 5 hoog. De B, de E en de A zijn 4 breed, de I
# maar 3 (anders staat hij scheef): daarom heeft elke letter zijn eigen breedte. Samen 27
# breed: dat past ruim tussen de koperen hoeken van het lab (33 breed).
LOGO = {
    "B": ["###.", "#..#", "###.", "#..#", "###."],
    "I": ["###", ".#.", ".#.", ".#.", "###"],
    "E": ["####", "#...", "###.", "#...", "####"],
    "A": [".##.", "#..#", "####", "#..#", "#..#"],
}


def biebia_logo(y, z):
    """
    Het BIEBIA-logo in de gevel, van koperen lampen: overdag koper, 's nachts verlicht.
    y is de onderste rij. (Het zat eerst op de lobby, waar het terras erboven de bovenste rij
    van elke letter wegvaagde.) Tussen twee letters zit één lege kolom.
    """
    text = "BIEBIA"
    width = sum(len(LOGO[letter][0]) for letter in text) + len(text) - 1
    x = MID - width // 2
    for letter in text:
        rows = LOGO[letter]
        for row in range(5):
            for col in range(len(rows[row])):
                if rows[row][col] == "#":
                    bulb(x + col, y + (4 - row), z)
        x += len(rows[0]) + 1


# --------------------------------------------------------------------- Het plein en de lobby

def build_plaza():
    """Het plein onderaan: een brede voet met lichtmasten, en aan de zuidkant het voorplein."""
    fill(0, 0, 0, SIZE_X - 1, 0, TOWER_Z - 1, "minecraft:polished_andesite")
    fill(2, 0, 2, SIZE_X - 3, 0, TOWER_Z - 1, FLOOR)
    for x in range(2, SIZE_X - 2):
        put(x, 0, MID, STRIPE)
    for z in range(2, TOWER_Z):
        put(MID, 0, z, STRIPE)
    # Lichtmasten aan de noordkant (aan de zuidkant staan ze op het voorplein).
    for x in range(3, SIZE_X - 3, 8):
        put(x, 0, 1, LIGHT)
        put(x, 1, 1, RAIL, BARS)
        put(x, 2, 1, "minecraft:end_rod", {"facing": "up"})
    build_forecourt()


def tree(x, z, height=4):
    """Een boompje in een bak: een stam van eik op mos, met een kruin van bloeiende azalea."""
    put(x, 0, z, "minecraft:moss_block")
    for h in range(1, height + 1):
        put(x, h, z, "minecraft:oak_log", {"axis": "y"})
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            for dy in range(height - 1, height + 2):
                if abs(dx) + abs(dz) + max(0, dy - height) * 2 > 3 or (dx == 0 and dz == 0 and dy <= height):
                    continue
                kind = "minecraft:flowering_azalea_leaves" if (dx + dz + dy) % 3 == 0 else "minecraft:azalea_leaves"
                put(x + dx, dy, z + dz, kind, {"distance": "1", "persistent": "true", "waterlogged": "false"})


def lamp_post(x, z):
    """Een lantaarnpaal: ijzeren staven met een lantaarn eraan, en een lichtje in de voet."""
    put(x, 0, z, LIGHT)
    for h in range(1, 4):
        put(x, h, z, RAIL, BARS)
    put(x, 4, z, TRIM)
    put(x, 5, z, "minecraft:end_rod", {"facing": "up"})
    for (dx, dz) in ((1, 0), (-1, 0)):
        put(x + dx, 3, z + dz, "minecraft:lantern", {"hanging": "true", "waterlogged": "false"})
        put(x + dx, 4, z + dz, "minecraft:smooth_quartz_slab", {"type": "top", "waterlogged": "false"})


def flag(x, z, towards):
    """Een vlaggenmast van 9 hoog met een rood-gouden vlag (van wol) die naar {@code towards} wappert."""
    put(x, 0, z, TRIM)
    for h in range(1, 10):
        put(x, h, z, RAIL, BARS)
    put(x, 10, z, "minecraft:lightning_rod", {"facing": "up", "powered": "false", "waterlogged": "false"})
    for i in range(1, 4):
        for h in (7, 8, 9):
            colour = "minecraft:yellow_wool" if h == 8 and i == 2 else "minecraft:red_wool"
            put(x + towards * i, h, z, colour)


def build_forecourt():
    """
    Het voorplein aan de zuidkant (voor de ingang): een geplaveid plein met een ronde fontein, met
    in het midden het arc-reactor-embleem op een sokkel. Paden lopen van de ingang om de fontein
    heen naar voren, met bankjes rond de fontein, bomen in de hoeken, lantaarnpalen langs de rand
    en twee vlaggenmasten voorin.
    """
    z0, z1 = TOWER_Z, SIZE_Z - 1
    fill(0, 0, z0, SIZE_X - 1, 0, z1, "minecraft:polished_andesite")
    # Tegels: lichtgrijs met witte voegen om de vier blokken.
    for x in range(2, SIZE_X - 2):
        for z in range(z0, z1 - 1):
            grout = (x - MID) % 4 == 0 or (z - z0) % 4 == 3
            put(x, 0, z, FLOOR if grout else "minecraft:light_gray_concrete")
    # Het pad van de ingang naar voren: wit, met de blauwe streep in het midden.
    for z in range(z0 - 2, z1 - 1):
        for x in range(MID - 2, MID + 3):
            put(x, 0, z, FLOOR)
        put(MID, 0, z, STRIPE)

    # De fontein: een rand van quartz, water op donkere prismarine, in het midden een sokkel
    # met het arc-reactor-embleem (dat 's nachts gloeit).
    fx, fz = MID, z0 + 7
    for dx in range(-5, 6):
        for dz in range(-5, 6):
            d = dx * dx + dz * dz
            if d <= 4 * 4 + 2:
                put(fx + dx, 0, fz + dz, "minecraft:dark_prismarine")
                put(fx + dx, 1, fz + dz, "minecraft:water", {"level": "0"})
            elif d <= 5 * 5 + 3:
                # Een rand van volle blokken: een halve plaat naast water maakt Minecraft bij het
                # neerzetten "nat", en daaruit stroomt het water dan het plein over.
                put(fx + dx, 0, fz + dz, TRIM)
                put(fx + dx, 1, fz + dz, TRIM)
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            put(fx + dx, 1, fz + dz, TRIM)
    put(fx, 2, fz, TRIM)
    put(fx, 3, fz, TRIM)
    arc_reactor(fx, 6, fz)
    for (dx, dz) in ((2, 2), (-2, 2), (2, -2), (-2, -2)):
        put(fx + dx, 0, fz + dz, LIGHT)

    # Bankjes rond de fontein (de rugleuning aan de buitenkant).
    for dz in range(-2, 3):
        stairs(fx - 7, 1, fz + dz, "west")
        stairs(fx + 7, 1, fz + dz, "east")
    # Bomen in de hoeken, lantaarnpalen langs de rand, vlaggen voorin.
    for (x, z) in ((5, z0 + 3), (SIZE_X - 6, z0 + 3), (5, z1 - 4), (SIZE_X - 6, z1 - 4)):
        tree(x, z)
    for z in (z0 + 1, z0 + 7, z1 - 2):
        lamp_post(2, z)
        lamp_post(SIZE_X - 3, z)
    flag(MID - 9, z1 - 1, -1)
    flag(MID + 9, z1 - 1, 1)
    # Een lage haag langs de voorkant, met een opening voor het pad.
    for x in range(1, SIZE_X - 1):
        if abs(x - MID) > 3:
            put(x, 1, z1, "minecraft:azalea_leaves", {"distance": "1", "persistent": "true", "waterlogged": "false"})


def build_canopy():
    """
    Een luifel boven de ingang: een dak van quartz met lampen erin dat vier blokken naar voren
    steekt, op twee zuilen, met een koperen rand.
    """
    x0, z0, x1, z1 = bounds(LOBBY_IN)
    y = LOBBY_Y + 5
    for x in range(MID - 3, MID + 4):
        for z in range(z1 + 1, z1 + 5):
            edge = abs(x - MID) == 3 or z == z1 + 4
            put(x, y, z, COPPER if edge else (LIGHT if (x + z) % 2 == 0 else TRIM))
    for x in (MID - 3, MID + 3):
        for h in range(LOBBY_Y, y):
            put(x, h, z1 + 4, "minecraft:quartz_pillar", {"axis": "y"})


def build_lobby():
    """De lobby: hoog en licht, met receptie, logowand, werkhoek, zithoeken en vitrines."""
    curtain_wall(LOBBY_Y, LAB_Y - 1, LOBBY_IN)
    x0, z0, x1, z1 = bounds(LOBBY_IN)
    y = LOBBY_Y

    # De ingang: vijf breed en vijf hoog, met een koperen luifel.
    for x in range(MID - 2, MID + 3):
        for h in range(y, y + 5):
            put(x, h, z1, "minecraft:air")
    for x in range(MID - 3, MID + 4):
        put(x, y + 5, z1, COPPER)
    # Plantenbakken aan weerskanten van de ingang, binnen.
    for x in (MID - 5, MID - 4, MID + 4, MID + 5):
        planter(x, y, z1 - 1)

    # De logowand achter de receptie, met het arc-reactor-embleem.
    fill(MID - 6, y, MID - 7, MID + 6, y + 6, MID - 7, FRAME_BLOCK)
    fill(MID - 6, y + 7, MID - 7, MID + 6, y + 7, MID - 7, TRIM)
    arc_reactor(MID, y + 3, MID - 7)
    for x in (MID - 6, MID + 6):
        put(x, y + 8, MID - 7, "minecraft:end_rod", {"facing": "up"})
    # Een bewakingscamera hoog op de logowand, met zicht op de receptie en de ingang.
    security_camera(MID + 5, y + 6, MID - 6, "wall", "south", "Lobby")
    # De receptiebalie ervoor, met twee stoelen erachter.
    for x in range(MID - 4, MID + 5):
        put(x, y, MID - 3, TRIM)
        bottom_slab(x, y + 1, MID - 3)
    # De uiteinden buigen naar voren, met een lamp erop (een lantaarn wil op een vol blok staan).
    put(MID - 4, y, MID - 2, TRIM)
    put(MID + 4, y, MID - 2, TRIM)
    table_lamp(MID - 4, y + 1, MID - 2)
    table_lamp(MID + 4, y + 1, MID - 2)
    stairs(MID - 2, y, MID - 5, "north")
    stairs(MID + 2, y, MID - 5, "north")
    hanging_lamp(MID - 2, LAB_Y - 2, MID - 3, 2)
    hanging_lamp(MID + 2, LAB_Y - 2, MID - 3, 2)

    # Werkhoek links achterin (met het laadstation in het midden: daar zoekt de test het).
    put(x0 + 3, y, z0 + 3, "minecraft:crafting_table")
    put(x0 + 4, y, z0 + 3, "minecraft:smithing_table")
    put(x0 + 5, y, z0 + 3, "minecraft:anvil", {"facing": "south"})
    put(x0 + 6, y, z0 + 3, "minecraft:grindstone", {"face": "floor", "facing": "south"})
    put(MID, y, z0 + 3, "imttech:charging_station", {"facing": "south"})
    put(x1 - 3, y, z0 + 3, "minecraft:blast_furnace", {"facing": "south", "lit": "false"})
    put(x1 - 4, y, z0 + 3, "minecraft:furnace", {"facing": "south", "lit": "false"})
    for x in range(x0 + 3, x1 - 2):
        put(x, LAB_Y - 2, z0 + 2, "minecraft:end_rod", {"facing": "down"})

    # Vitrines langs de westmuur: prototypes op een sokkel, met een lichtje in de vloer ervoor.
    for z in (MID - 6, MID - 2, MID + 2):
        put(x0 + 3, y, z, TRIM)
        put(x0 + 3, y + 1, z, "minecraft:conduit", {"waterlogged": "false"})
        put(x0 + 4, y - 1, z, LIGHT)
    # Planten langs de oostmuur.
    for z in range(MID - 8, MID + 5, 4):
        planter(x1 - 2, y, z)

    # Zithoek links voor, bij het raam.
    for i in range(4):
        stairs(x0 + 4 + i, y, z1 - 4, "south")
    rug(x0 + 4, z1 - 7, x0 + 7, z1 - 5, y, "light_gray")
    top_slab(x0 + 5, y, z1 - 6)
    top_slab(x0 + 6, y, z1 - 6)
    plant(x0 + 3, y, z1 - 4, "potted_flowering_azalea_bush")
    plant(x0 + 8, y, z1 - 4, "potted_bamboo")
    chest(x0 + 3, y, z1 - 6, "north")

    # Zithoek rechts voor: twee banken tegenover elkaar met een salontafel.
    rug(x1 - 11, MID + 4, x1 - 4, MID + 8, y, "gray")
    for x in range(x1 - 10, x1 - 4):
        stairs(x, y, MID + 3, "north")
        stairs(x, y, MID + 9, "south")
    for x in range(x1 - 9, x1 - 6):
        top_slab(x, y, MID + 6)
    chest(x1 - 3, y, z1 - 6, "north")
    # Twee beveiligingstorentjes bij de lift: de enige weg naar boven.
    security_turret(MID - 5, y, MID + 6)
    security_turret(MID + 5, y, MID + 6)
    # Hoofdstuk 60: twee Robot Docks ertussen, op de kabel van de torentjes, voor Biebia's bewakersrobots.
    robot_dock(MID - 3, y, MID + 6, "south")
    robot_dock(MID + 3, y, MID + 6, "south")

    floor_slab(LAB_Y - 1, LOBBY_IN)


# --------------------------------------------------------------------- Lab en archief

def water_tank(x, y, z):
    """Een glazen tank met water, met een lamp in de bodem."""
    for h in range(4):
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                if dx or dz:
                    put(x + dx, y + h, z + dz, "minecraft:glass")
    put(x, y, z, LIGHT)
    put(x, y + 1, z, "minecraft:water", {"level": "0"})
    put(x, y + 2, z, "minecraft:water", {"level": "0"})
    put(x, y + 3, z, "minecraft:glass")


def build_lab():
    """Het lab: brouwerij, watertanks, werkbanken, een pakstelling en een teslaspoel."""
    terrace(LAB_Y - 1, LOBBY_IN, LAB_IN)
    curtain_wall(LAB_Y, ARCHIVE_Y - 1, LAB_IN)
    x0, z0, x1, z1 = bounds(LAB_IN)
    y = LAB_Y

    # Het BIEBIA-logo op de zuidgevel, midden op de verdieping.
    biebia_logo(y + 3, z1)

    for x in (x0 + 2, x1 - 2):
        put(x, y, z0 + 3, "minecraft:brewing_stand",
            {"has_bottle_0": "false", "has_bottle_1": "false", "has_bottle_2": "false"})
        put(x, y, z0 + 4, "minecraft:cauldron")
    water_tank(x0 + 6, y, z0 + 3)
    water_tank(x0 + 10, y, z0 + 3)
    water_tank(x1 - 10, y, z0 + 3)

    # Het werkeiland in het midden, met lampen erboven.
    fill(MID - 5, y, MID - 1, MID + 5, y, MID + 1, DARK_FLOOR)
    for x in range(MID - 5, MID + 6, 2):
        put(x, y + 1, MID, "minecraft:end_rod", {"facing": "up"})
    for x in (MID - 4, MID, MID + 4):
        hanging_lamp(x, ARCHIVE_Y - 2, MID, 2)

    # Werkbanken langs de westmuur, met lampjes ertussen.
    tools = ["crafter", "loom", "cartography_table", "fletching_table", "stonecutter", "smithing_table"]
    for i, tool in enumerate(tools):
        z = z0 + 8 + i * 2
        props = {"facing": "east"} if tool == "stonecutter" else None
        if tool == "crafter":
            props = {"orientation": "east_up", "crafting": "false", "triggered": "false"}
        put(x0 + 2, y, z, "minecraft:" + tool, props)
        put(x0 + 2, y, z + 1, TRIM)
        table_lamp(x0 + 2, y + 1, z + 1)

    # Een computerplek: bureau met schermen.
    desk(MID - 5, y, MID + 3, 10, chairs=(1, 4, 7))
    screen(MID - 5, y + 2, MID + 2, 10, 3)

    # De pakstelling: een platform met twee palen en een balk, kettingen eraan.
    fill(x1 - 6, y, MID - 3, x1 - 4, y, MID + 3, "minecraft:iron_trapdoor", {"half": "bottom", "open": "false"})
    for z in (MID - 3, MID + 3):
        for h in range(y, y + 5):
            put(x1 - 5, h, z, RAIL, BARS)
    for z in range(MID - 3, MID + 4):
        put(x1 - 5, y + 5, z, "minecraft:iron_block")
    for z in (MID - 1, MID + 1):
        for h in (y + 4, y + 3):
            put(x1 - 5, h, z, "minecraft:chain", {"axis": "y", "waterlogged": "false"})

    # De harnas-werkbank voor de pakstelling: hier bouw je het harnas en zet je er upgrades in.
    # Stroom komt van een warmtegenerator ernaast, op een gloeiend magmablok in de vloer.
    put(x1 - 8, y, MID, "imttech:suit_workbench", {"facing": "west"})
    put(x1 - 8, y, MID + 1, "imttech:heat_generator", {"facing": "west"})
    put(x1 - 8, y - 1, MID + 1, "minecraft:magma_block")

    # Een teslaspoel in de hoek.
    tx, tz = x1 - 4, z1 - 5
    put(tx, y, tz, COPPER)
    put(tx, y + 1, tz, "minecraft:waxed_copper_grate")
    put(tx, y + 2, tz, "minecraft:lightning_rod", {"facing": "up", "powered": "false", "waterlogged": "false"})
    for (dx, dz) in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        put(tx + dx, y, tz + dz, "minecraft:end_rod", {"facing": "up"})

    chest(x0 + 2, y, z1 - 3, "north")
    chest(x1 - 2, y, z1 - 3, "north")
    plant(x0 + 2, y, z0 + 2)
    plant(x1 - 2, y, z0 + 2, "potted_bamboo")
    # Op het terras een zonnepaneel: die ziet hier de lucht.
    put(MID + 3, y, bounds(LOBBY_IN)[3] - 1, "imttech:solar_panel")
    floor_slab(ARCHIVE_Y - 1, LAB_IN)


def build_archive():
    """Het archief: boekenkasten, leestafels, een kaartentafel en een betoveringstafel."""
    terrace(ARCHIVE_Y - 1, LAB_IN, ARCHIVE_IN)
    curtain_wall(ARCHIVE_Y, HANGAR_Y - 1, ARCHIVE_IN)
    x0, z0, x1, z1 = bounds(ARCHIVE_IN)
    y = ARCHIVE_Y

    # Boekenkasten langs de wanden, met een lampje erop.
    for z in range(z0 + 2, z1 - 1, 3):
        for x in (x0 + 1, x1 - 1):
            fill(x, y, z, x, y + 3, z, "minecraft:bookshelf")
            put(x, y + 4, z, "minecraft:end_rod", {"facing": "up"})

    # Het midden: een rood kleed, de betoveringstafel met kasten eromheen.
    rug(MID - 4, MID - 4, MID + 4, MID + 4, y, "red")
    put(MID, y, MID, "minecraft:enchanting_table")
    for (dx, dz) in ((-2, 0), (2, 0), (0, -2), (0, 2)):
        put(MID + dx, y, MID + dz, "minecraft:bookshelf")
    hanging_lamp(MID, HANGAR_Y - 2, MID, 3)

    # Twee rijen losse kasten in de noordoosthoek (gewone en gebeitelde).
    for z in (z0 + 4, z0 + 7):
        for x in range(MID + 4, x1 - 3):
            for h in range(3):
                if (x + h) % 2 == 0:
                    put(x, y + h, z, "minecraft:chiseled_bookshelf", {"facing": "south"})
                else:
                    put(x, y + h, z, "minecraft:bookshelf")

    # Leestafels met stoelen en een lamp erboven.
    for z in (z0 + 7, MID + 4):
        for x in range(x0 + 5, x0 + 8):
            top_slab(x, y, z)
            stairs(x, y, z - 1, "north", DARK_WOOD)
            stairs(x, y, z + 1, "south", DARK_WOOD)
        hanging_lamp(x0 + 6, HANGAR_Y - 2, z, 2)
    put(x1 - 7, y, MID + 5, "minecraft:lectern", {"facing": "west", "has_book": "false", "powered": "false"})
    put(x1 - 7, y, MID + 8, "minecraft:lectern", {"facing": "west", "has_book": "false", "powered": "false"})

    # De kaartentafel, met een wereldbol (lodestone) en de cartografietafel.
    desk(MID - 4, y, MID + 6, 8, chairs=(2, 5))
    put(MID - 5, y, MID + 6, "minecraft:cartography_table")
    put(MID + 4, y, MID + 6, "minecraft:lodestone")

    chest(x0 + 2, y, z0 + 2, "south")
    chest(x1 - 2, y, z0 + 2, "south")
    floor_slab(HANGAR_Y - 1, ARCHIVE_IN)


# --------------------------------------------------------------------- Hangar en woonverdieping

def build_hangar():
    """
    De hangar: een landingscirkel met waarschuwingsstrepen in de vloer, zes drone-docks,
    werkbanken, generatoren met lava-ketels en een grote open hangardeur naar het oosten.

    De drone-docks staan langs de noordmuur. Sinds hoofdstuk 25 zet de kern van de toren op de
    eerste vier Biebia's security drones (zie TowerDrones in de Java-code); na het hacken zijn ze van
    jou. Ze laden er: een kabel langs de muur brengt stroom van een warmtegenerator in de hoek (met
    een ketel lava ernaast).
    """
    terrace(HANGAR_Y - 1, ARCHIVE_IN, HANGAR_IN)
    curtain_wall(HANGAR_Y, LIVING_Y - 1, HANGAR_IN, DARK_GLASS)
    x0, z0, x1, z1 = bounds(HANGAR_IN)
    y = HANGAR_Y
    ground = y - 1

    # De landingscirkel: een kruis in de vloer, en een ring van gele en zwarte strepen van tapijt
    # (in de vloerplaat zelf zag je hem ook als plafond van het archief).
    for i in range(-5, 6):
        put(MID + i, ground, MID, STRIPE)
        put(MID, ground, MID + i, STRIPE)
    for dx in range(-7, 8):
        for dz in range(-7, 8):
            if 6 * 6 <= dx * dx + dz * dz <= 7 * 7 + 3:
                colour = "yellow" if (dx + dz) % 4 < 2 else "black"
                put(MID + dx, y, MID + dz, "minecraft:%s_carpet" % colour)
    for (dx, dz) in ((-5, -5), (-5, 5), (5, -5), (5, 5)):
        put(MID + dx, ground, MID + dz, LIGHT)

    # Drone-docks langs de noordmuur, met een kabel ertussen naar de generator in de hoek. Boven
    # elke dock hangt een lamp met een laadpen aan het plafond.
    docks = list(range(x0 + 4, x1 - 2, 4))
    for x in range(x0 + 2, docks[-1] + 1):
        if x in docks:
            put(x, y, z0 + 1, "imttech:drone_dock", {"facing": "south"})
            bulb(x, LIVING_Y - 2, z0 + 1)
            put(x, LIVING_Y - 3, z0 + 1, "minecraft:lightning_rod", {"facing": "down", "powered": "false", "waterlogged": "false"})
        else:
            cable(x, y, z0 + 1)
    put(x0 + 1, y, z0 + 1, "imttech:heat_generator", {"facing": "south"})
    put(x0 + 1, y, z0 + 2, "minecraft:lava_cauldron")

    # Gereedschapsrekken langs de westmuur (niet voor de hangardeur).
    for z in range(z0 + 6, z1 - 1, 4):
        put(x0 + 1, y, z, "minecraft:barrel", {"facing": "up", "open": "false"})
        if abs(z - MID) > 3:
            put(x1 - 1, y, z, "minecraft:barrel", {"facing": "up", "open": "false"})
    # Werkbanken aan de zuidkant.
    put(x0 + 5, y, z1 - 1, "minecraft:anvil", {"facing": "east"})
    put(x0 + 6, y, z1 - 1, "minecraft:grindstone", {"face": "floor", "facing": "north"})
    put(x0 + 7, y, z1 - 1, "minecraft:smithing_table")
    put(x0 + 8, y, z1 - 1, "minecraft:crafting_table")
    # Generatoren met een ketel lava ernaast (die is heet, dus ze werken ook).
    put(x0 + 2, y, z1 - 2, "imttech:heat_generator", {"facing": "north"})
    put(x0 + 3, y, z1 - 2, "minecraft:lava_cauldron")
    put(x1 - 2, y, z1 - 2, "imttech:heat_generator", {"facing": "north"})
    put(x1 - 3, y, z1 - 2, "minecraft:lava_cauldron")
    chest(x0 + 2, y, z0 + 2, "south")
    # Kettingen met haken aan het plafond.
    for x in (MID - 6, MID + 6):
        for z in (MID - 6, MID + 6):
            for h in range(3):
                put(x, LIVING_Y - 2 - h, z, "minecraft:chain", {"axis": "y", "waterlogged": "false"})

    # De hangardeur: een groot gat in de oostgevel, met lampen in de rand.
    for z in range(MID - 2, MID + 3):
        for h in range(y, y + 5):
            put(x1, h, z, "minecraft:air")
    for z in range(MID - 3, MID + 4):
        put(x1, y + 5, z, LIGHT)
    for h in range(y, y + 5):
        put(x1, h, MID - 3, LIGHT)
        put(x1, h, MID + 3, LIGHT)
    floor_slab(LIVING_Y - 1, HANGAR_IN)


def build_living():
    """De woonverdieping: keuken, eettafel, tv-hoek, slaapkamer en groen."""
    terrace(LIVING_Y - 1, HANGAR_IN, LIVING_IN)
    curtain_wall(LIVING_Y, SECURITY_Y - 1, LIVING_IN)
    x0, z0, x1, z1 = bounds(LIVING_IN)
    y = LIVING_Y

    # Keuken langs de noordmuur, met een kookeiland en krukjes.
    desk(x0 + 1, y, z0 + 2, 6, chairs=())
    put(x0 + 7, y, z0 + 2, "minecraft:smoker", {"facing": "south", "lit": "false"})
    put(x0 + 8, y, z0 + 2, "minecraft:water_cauldron", {"level": "3"})
    put(x0 + 9, y, z0 + 2, "minecraft:barrel", {"facing": "up", "open": "false"})
    put(x0 + 10, y, z0 + 2, "minecraft:iron_block")
    put(x0 + 10, y + 1, z0 + 2, "minecraft:iron_block")
    for x in range(x0 + 3, x0 + 8):
        put(x, y, z0 + 5, TRIM)
        bottom_slab(x, y + 1, z0 + 5)
        stairs(x, y, z0 + 6, "south")
    hanging_lamp(x0 + 5, SECURITY_Y - 2, z0 + 5, 2)

    # De eettafel met zes stoelen.
    for x in range(MID - 2, MID + 3):
        top_slab(x, y, MID - 5)
        top_slab(x, y, MID - 4)
    for x in (MID - 2, MID, MID + 2):
        stairs(x, y, MID - 6, "north", DARK_WOOD)
        stairs(x, y, MID - 3, "south", DARK_WOOD)
    hanging_lamp(MID - 1, SECURITY_Y - 2, MID - 5, 2)
    hanging_lamp(MID + 1, SECURITY_Y - 2, MID - 4, 2)

    # De tv-hoek: een groot scherm tegen de westmuur, een bank ervoor en een kleed.
    for z in range(MID - 3, MID + 4):
        for h in range(y + 1, y + 5):
            edge = z in (MID - 3, MID + 3) or h in (y + 1, y + 4)
            put(x0 + 1, h, z, "minecraft:black_concrete" if edge else "minecraft:tinted_glass")
        top_slab(x0 + 1, y, z, "minecraft:dark_oak_slab")
    rug(x0 + 2, MID - 3, x0 + 5, MID + 3, y, "gray")
    for z in range(MID - 2, MID + 3):
        stairs(x0 + 6, y, z, "east", DARK_WOOD)
    top_slab(x0 + 4, y, MID - 1)
    top_slab(x0 + 4, y, MID)
    top_slab(x0 + 4, y, MID + 1)

    # De slaapkamer in de zuidoosthoek, achter een wand van boekenkasten.
    for x in range(x1 - 6, x1):
        for h in range(3):
            put(x, y + h, z1 - 7, "minecraft:bookshelf")
    for dx in (2, 5):
        put(x1 - dx, y, z1 - 3, "minecraft:red_bed", {"facing": "north", "occupied": "false", "part": "foot"})
        put(x1 - dx, y, z1 - 4, "minecraft:red_bed", {"facing": "north", "occupied": "false", "part": "head"})
    for x in (x1 - 1, x1 - 3, x1 - 4):
        put(x, y, z1 - 4, "minecraft:barrel", {"facing": "up", "open": "false"})
        table_lamp(x, y + 1, z1 - 4)
    rug(x1 - 6, z1 - 2, x1 - 1, z1 - 1, y, "white")

    # Een bank bij het raam en groen in de hoeken.
    for i in range(5):
        stairs(x0 + 3 + i, y, z1 - 2, "south")
    for (x, z) in ((x0 + 1, z1 - 1), (x0 + 1, z0 + 1), (x1 - 1, z0 + 1)):
        planter(x, y, z)
    chest(MID, y, z0 + 2, "south")
    floor_slab(SECURITY_Y - 1, LIVING_IN)


# --------------------------------------------------------------------- Beveiliging en krachtcentrale

def build_security():
    """
    De beveiligingsverdieping: donker, met een grote schermenwand, bureaus, serverkasten, een
    holotafel met de kaart van de omgeving, en bewakingscamera's in de hoeken. De holotafel
    krijgt stroom van een warmtegenerator onder de vloer, op een magmablok.
    """
    terrace(SECURITY_Y - 1, LIVING_IN, SECURITY_IN)
    curtain_wall(SECURITY_Y, LASERS_Y - 1, SECURITY_IN, DARK_GLASS)
    x0, z0, x1, z1 = bounds(SECURITY_IN)
    fill(x0 + 1, SECURITY_Y, z0 + 1, x1 - 1, SECURITY_Y, z1 - 1, DARK_FLOOR)
    y = SECURITY_Y + 1   # de vloer ligt hier een blok hoger (donkere tegels)

    # De schermenwand tegen de noordgevel; de lampen erachter zitten in de gevel.
    screen(MID - 6, y, z0 + 1, 13, 5, backlight_z=z0)
    desk(MID - 4, y, z0 + 3, 9, chairs=(1, 4, 7))
    for x in (MID - 4, MID + 4):
        put(x, y + 1, z0 + 3, "minecraft:tinted_glass")

    # Serverkasten in twee rijen aan de westkant.
    for z in range(MID - 6, MID + 7):
        if z == MID:
            continue
        server_rack(x0 + 2, y, z, 3, "east")
        server_rack(x0 + 5, y, z, 3, "west")

    # De holotafel in het midden, op een generator onder de vloer.
    put(MID, SECURITY_Y - 1, MID, "minecraft:magma_block")
    put(MID, SECURITY_Y, MID, "imttech:heat_generator", {"facing": "north"})
    put(MID, y, MID, "imttech:holo_table")
    rug(MID - 2, MID - 2, MID + 2, MID + 2, y, "cyan")
    put(MID, y, MID, "imttech:holo_table")

    # Bewakingscamera's in drie hoeken, aan het plafond. Elk kijkt langs een muur en is 45 graden
    # naar links gedraaid: zo kijkt hij schuin de kamer in.
    for (x, z, facing, name) in ((x0 + 1, z0 + 1, "south", "Security NW"), (x1 - 1, z1 - 1, "north", "Security SE"),
                                 (x0 + 1, z1 - 1, "east", "Security SW")):
        security_camera(x, LASERS_Y - 2, z, "ceiling", facing, name, pan=-45)

    chest(x0 + 2, y, z1 - 2, "north")
    chest(x1 - 2, y, z1 - 2, "north")

    # De beveiligingskern: de "hoofdserver" in het gat midden in de rij serverkasten. Hij
    # beschermt de hele toren (en zet Biebia's drones in de hangar); met een laptop kun je hem
    # hacken, en dan werkt de beveiliging voor jou.
    put(x0 + 2, y, MID, "imttech:security_core", {"facing": "east", "claimed": "false"})
    security_turret(x0 + 2, y, z0 + 2)
    security_turret(x1 - 2, y, z0 + 2)
    # Hoofdstuk 60: twee Robot Docks voor de schermenwand, op de kabel langs de noordgevel, voor Biebia's bewakersrobots.
    robot_dock(MID - 6, y, z0 + 2, "south")
    robot_dock(MID + 6, y, z0 + 2, "south")
    floor_slab(LASERS_Y - 1, SECURITY_IN, DARK_FLOOR, light_step=9)


# Waar de kabel van de krachtcentrale het plafond in gaat (buiten de rij plafondlampen).
POWER_Z = SECURITY_IN + 4
POWER_X = SIZE_X - 1 - SECURITY_IN - 3


def build_power_plant():
    """
    De verborgen krachtcentrale voor de lasergang: een dichtgemetseld blok in de hoek van de
    beveiligingsverdieping. Binnenin twee warmtegeneratoren, elk in een ring van lava (dat is
    hitte, dus stroom). Een kabel loopt omhoog het plafond in en dan naar de twee lijnen onder de
    zenders. Knip je die kabels door, dan gaan de lasers uit.
    """
    y0, y1 = SECURITY_Y + 1, LASERS_Y - 2
    fill(POWER_X - 2, y0, POWER_Z - 2, POWER_X + 2, y1, POWER_Z + 2, "minecraft:deepslate_bricks")
    # Een mantel van obsidiaan: wie bij de stroomkast wil, moet zich er lang doorheen hakken,
    # terwijl de beveiliging op hem schiet.
    for y in range(y0, y1 + 1):
        frame(y, POWER_X - 2, POWER_Z - 2, POWER_X + 2, POWER_Z + 2, "minecraft:obsidian")
    for gy in (SECURITY_Y + 2, SECURITY_Y + 5):
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                put(POWER_X + dx, gy, POWER_Z + dz, "minecraft:lava", {"level": "0"})
        put(POWER_X, gy, POWER_Z, "imttech:heat_generator")
    # De kabel omhoog, tussen en boven de generatoren, tot in het plafond.
    for y in range(SECURITY_Y + 3, LASERS_Y):
        if y != SECURITY_Y + 5:
            cable(POWER_X, y, POWER_Z)
    # In het plafond naar de twee lijnen onder de zenders.
    for x in range(MID - 2, POWER_X + 1):
        cable(x, LASERS_Y - 1, POWER_Z)
    # Een paar zwarte panelen op het blok, zodat het op een serverkast lijkt.
    for y in range(y0 + 1, y1, 2):
        put(POWER_X - 3, y, POWER_Z, "minecraft:black_concrete")


# --------------------------------------------------------------------- Lasergang en kluis

def build_laser_gauntlet():
    """
    De lasergang: de enige weg naar de kluis, dwars doorsneden door rayshields.

    De velden staan aan zolang er stroom is (hoofdstuk 39: geen redstone meer; de zenders staan
    gewoon aan). Die stroom komt uit een verborgen krachtcentrale op de
    verdieping eronder (zie build_power_plant), via kabels in het plafond. Er komt niemand
    doorheen, dus je moet eromheen: drie kamers aan de zijkant, elk achter een ijzeren deur
    met de schakelaar ernaast. Of je vindt de kabels in het plafond en knipt ze door...

    Je komt binnen aan de zuidkant (de liftkoker), de ladder naar de kluis is aan de noordkant.
    """
    terrace(LASERS_Y - 1, SECURITY_IN, LASERS_IN)
    curtain_wall(LASERS_Y, VAULT_Y - 1, LASERS_IN, DARK_GLASS)
    x0, z0, x1, z1 = bounds(LASERS_IN)
    fill(x0 + 1, LASERS_Y, z0 + 1, x1 - 1, LASERS_Y, z1 - 1, DARK_FLOOR)

    # De middengang.
    for z in range(z0 + 1, z1):
        fill(MID - 3, LASERS_Y + 1, z, MID - 3, LASERS_Y + 5, z, "minecraft:deepslate_tiles")
        fill(MID + 3, LASERS_Y + 1, z, MID + 3, LASERS_Y + 5, z, "minecraft:deepslate_tiles")

    colours = ["red", "blue", "green", "yellow", "purple", "cyan"]
    laser_rows = list(range(z0 + 3, z1 - 2, 2))
    for i, z in enumerate(laser_rows):
        colour = colours[i % len(colours)]
        # Aan, maar de wand komt pas als ze stroom hebben (hoofdstuk 39: zonder redstone).
        put(MID - 2, LASERS_Y + 1, z, "imttech:laser_emitter",
            {"facing": "east", "powered": "false", "color": colour, "switched_on": "true"})
        put(MID + 2, LASERS_Y + 1, z, "imttech:laser_emitter",
            {"facing": "west", "powered": "false", "color": colour, "switched_on": "true"})
        # Stroom via een kabel eronder.
        cable(MID - 2, LASERS_Y, z)
        cable(MID + 2, LASERS_Y, z)
    # De kabels in het plafond van de beveiligingsverdieping: een lijn onder elke rij zenders.
    for z in range(POWER_Z, laser_rows[-1] + 1):
        cable(MID - 2, LASERS_Y - 1, z)
        cable(MID + 2, LASERS_Y - 1, z)

    # De omweg: drie kamers achter een ijzeren deur, schakelaar pal ernaast.
    doors = [
        (x0 + 2, z0 + 5, "east"),
        (x0 + 2, z1 - 6, "east"),
        (x1 - 2, z1 - 6, "west"),
    ]
    for (x, z, facing) in doors:
        for y in range(LASERS_Y + 1, LASERS_Y + 5):
            for dz in range(-2, 3):
                put(x, y, z + dz, "minecraft:deepslate_bricks")
        put(x, LASERS_Y + 1, z, "minecraft:iron_door",
            {"facing": facing, "half": "lower", "hinge": "left", "open": "false", "powered": "false"})
        put(x, LASERS_Y + 2, z, "minecraft:iron_door",
            {"facing": facing, "half": "upper", "hinge": "left", "open": "false", "powered": "false"})
        lever_x = x + 1 if facing == "east" else x - 1
        put(lever_x, LASERS_Y + 2, z + 1, "minecraft:lever",
            {"face": "wall", "facing": facing, "powered": "false"})
        put(x, LASERS_Y + 3, z, LIGHT)

    # Een camera aan het plafond aan de zuidkant, die de hele gang in kijkt.
    security_camera(MID, VAULT_Y - 2, z1 - 2, "ceiling", "north", "Laser hall")

    floor_slab(VAULT_Y - 1, LASERS_IN, DARK_FLOOR, light_step=9)
    # De schacht omhoog naar de kluis.
    for x in range(MID - 1, MID + 2):
        put(x, VAULT_Y - 1, z0 + 2, "minecraft:air")
    for y in range(LASERS_Y + 1, VAULT_Y):
        put(MID - 1, y, z0 + 2, "minecraft:ladder", {"facing": "east", "waterlogged": "false"})
        put(MID - 2, y, z0 + 2, "minecraft:deepslate_tiles")


def build_vault():
    """
    DE KLUIS. Hier ligt de bril, en hier word je opgewacht.

    Dichte wanden van deepslate met versterkte hoeken, de kluiskist op een sokkel in het
    midden, vier bewakers in de hoeken, en een val: voor de sokkel ligt een drukplaat, met in
    de vloer eromheen vier laserzenders die omhoog kijken (uit). Stap je op de plaat, dan hoort een
    relay emitter onder de vloer dat, en zet hij de vier zenders aan (hoofdstuk 39: geen redstone in de
    zenders, maar zoals I.M.T ze schakelt): er schieten vier laserzuilen tot aan het plafond omhoog,
    en je staat in een kooi. Eruit? Hak een zender uit de vloer, of zorg dat er geen stroom is (de
    zenders hangen via een kabel door de muur van de lasergang aan de krachtcentrale).
    """
    x0, z0, x1, z1 = bounds(VAULT_IN)
    for y in range(VAULT_Y, PENTHOUSE_Y - 1):
        frame(y, x0, z0, x1, z1, "minecraft:deepslate_bricks")
        # Van buiten hetzelfde ritme als de rest van de toren: kolommen en een lichte band.
        for x in range(x0 + 6, x1, 6):
            put(x, y, z0, "minecraft:polished_blackstone")
            put(x, y, z1, "minecraft:polished_blackstone")
        for z in range(z0 + 6, z1, 6):
            put(x0, y, z, "minecraft:polished_blackstone")
            put(x1, y, z, "minecraft:polished_blackstone")
        if (y - VAULT_Y) % 5 == 4:
            frame(y, x0, z0, x1, z1, TRIM)
        for (x, z) in ((x0, z0), (x0, z1), (x1, z0), (x1, z1)):
            put(x, y, z, "minecraft:reinforced_deepslate")
    fill(x0 + 1, VAULT_Y, z0 + 1, x1 - 1, VAULT_Y, z1 - 1, DARK_FLOOR)
    y = VAULT_Y + 1

    # Rode lijnen in de vloer die naar de sokkel wijzen.
    for i in range(x0 + 2, x1 - 1):
        put(i, VAULT_Y, MID, "minecraft:red_concrete")
        put(MID, VAULT_Y, i, "minecraft:red_concrete")

    # De sokkel met de kluiskist.
    fill(MID - 2, VAULT_Y, MID - 2, MID + 2, VAULT_Y, MID + 2, "minecraft:chiseled_deepslate")
    fill(MID - 1, y, MID - 1, MID + 1, y, MID + 1, "minecraft:chiseled_deepslate")
    put(MID, y + 1, MID, "minecraft:chiseled_deepslate")
    chest(MID, y + 2, MID, "south", VAULT_LOOT)
    for (dx, dz) in ((-3, -3), (3, -3), (-3, 3), (3, 3)):
        put(MID + dx, VAULT_Y, MID + dz, LIGHT)
        put(MID + dx, y, MID + dz, "minecraft:end_rod", {"facing": "up"})

    # Lichtzuilen, en vitrines met prototypes langs de wanden.
    for (x, z) in ((x0 + 5, z0 + 5), (x1 - 5, z0 + 5), (x0 + 5, z1 - 5), (x1 - 5, z1 - 5)):
        fill(x, y, z, x, y + 2, z, "minecraft:polished_blackstone")
        bulb(x, y + 3, z)
    for z in (MID - 5, MID + 5):
        for x in (x0 + 1, x1 - 1):
            put(x, y, z, TRIM)
            put(x, y + 1, z, "minecraft:heavy_core" if z < MID else "minecraft:conduit",
                {"waterlogged": "false"})
            put(x, y + 2, z, "minecraft:glass")

    # Een reling om het luik waar je binnenkomt.
    for z in range(z0 + 1, z0 + 4):
        put(MID - 2, y, z, RAIL, BARS)
        put(MID + 2, y, z, RAIL, BARS)

    # De val: de drukplaat voor de sokkel, en vier zenders in de vloer eromheen die omhoog
    # kijken (uit). Onder de vloer liggen kabels, die via de muur van de lasergang aan het net hangen.
    # Onder het vloerblok onder de plaat een relay emitter (hoofdstuk 39): de plaat geeft dat blok
    # stroom, de emitter hoort het en zet de vier zenders aan zolang de plaat ingedrukt is. Hij heeft
    # geen eigenaar; "LinkAround" laat hem zelf de zenders om hem heen zoeken (zie
    # RelayEmitterBlockEntity).
    plate_z = MID + 3
    put(MID, y, plate_z, "minecraft:heavy_weighted_pressure_plate", {"power": "0"})
    for (dx, dz) in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        put(MID + dx, VAULT_Y, plate_z + dz, "imttech:laser_emitter",
            {"facing": "up", "powered": "false", "color": "red", "switched_on": "false"})
        cable(MID + dx, VAULT_Y - 1, plate_z + dz)
    cable(MID, VAULT_Y - 1, plate_z)
    put(MID, VAULT_Y - 1, plate_z, "imttech:relay_emitter", {"powered": "false"},
        {"LinkAround": Int(2), "Mode": "FOLLOW"})
    # Van onder de val, door het plafond van de lasergang, langs de oostmuur van de gang omlaag
    # naar de kabel onder de zenders van de lasergang.
    riser_x = MID + 3
    cable(MID + 2, VAULT_Y - 1, plate_z)
    cable(riser_x, VAULT_Y - 1, plate_z)
    for yy in range(LASERS_Y, VAULT_Y - 1):
        cable(riser_x, yy, plate_z)
    cable(MID + 2, LASERS_Y, plate_z)

    # De bewakers: vier beveiligingstorentjes in de hoeken (tot iemand de toren hackt).
    for (x, z) in ((x0 + 2, z0 + 2), (x1 - 2, z0 + 2), (x0 + 2, z1 - 2), (x1 - 2, z1 - 2)):
        security_turret(x, y, z)

    # De ingang vanuit de lasergang.
    for x in range(MID - 1, MID + 2):
        put(x, VAULT_Y, z0 + 2, "minecraft:air")
    # Een camera boven het luik, op de noordmuur, met zicht op de sokkel.
    security_camera(MID, VAULT_Y + 5, z0 + 1, "wall", "south", "Vault")
    floor_slab(PENTHOUSE_Y - 1, VAULT_IN, DARK_FLOOR, light_step=9)


# --------------------------------------------------------------------- Penthouse en dak

def build_penthouse():
    """Het penthouse: glas rondom, een bar, een lounge, een piano, een slaapplek en een holotafel."""
    terrace(PENTHOUSE_Y - 1, VAULT_IN, PENTHOUSE_IN)
    curtain_wall(PENTHOUSE_Y, ROOF_Y - 1, PENTHOUSE_IN)
    x0, z0, x1, z1 = bounds(PENTHOUSE_IN)
    fill(x0 + 1, PENTHOUSE_Y, z0 + 1, x1 - 1, PENTHOUSE_Y, z1 - 1, FLOOR)
    y = PENTHOUSE_Y + 1   # de witte vloer ligt een blok hoger

    put(MID, y, MID, "imttech:charging_station", {"facing": "south"})
    desk(MID - 7, y, z0 + 2, 6, chairs=(1, 4))

    # De bar in de noordoosthoek, met krukken en een rek erachter.
    for x in range(MID + 2, x1 - 1):
        put(x, y, z0 + 3, TRIM)
        bottom_slab(x, y + 1, z0 + 3)
        stairs(x, y, z0 + 4, "south")
        put(x, y, z0 + 1, "minecraft:barrel", {"facing": "south", "open": "false"})
        table_lamp(x, y + 1, z0 + 1)
    hanging_lamp(MID + 4, ROOF_Y - 2, z0 + 3, 2)
    hanging_lamp(MID + 7, ROOF_Y - 2, z0 + 3, 2)

    # De lounge in de zuidwesthoek: een hoekbank, een salontafel en een kleed.
    rug(x0 + 2, MID + 2, x0 + 8, z1 - 2, y, "light_gray")
    for x in range(x0 + 2, x0 + 8):
        stairs(x, y, z1 - 1, "south")
    for z in range(MID + 3, z1 - 1):
        stairs(x0 + 1, y, z, "west")
    for x in range(x0 + 4, x0 + 6):
        for z in range(MID + 5, MID + 7):
            top_slab(x, y, z)

    # Een vleugel: nootblokken met een zwarte klep, en een krukje.
    for x in range(MID + 3, MID + 6):
        put(x, y, z1 - 3, "minecraft:note_block")
        bottom_slab(x, y + 1, z1 - 3, "minecraft:blackstone_slab")
    put(MID + 4, y, z1 - 2, "minecraft:polished_blackstone_slab", {"type": "bottom", "waterlogged": "false"})

    # Een slaapplek aan de oostkant.
    for dz in (0, 1):
        put(x1 - 3, y, MID + 4 + dz, "minecraft:white_bed", {"facing": "west", "occupied": "false", "part": "head"})
        put(x1 - 2, y, MID + 4 + dz, "minecraft:white_bed", {"facing": "west", "occupied": "false", "part": "foot"})
    for z in (MID + 3, MID + 6):
        put(x1 - 3, y, z, "minecraft:barrel", {"facing": "up", "open": "false"})
        table_lamp(x1 - 3, y + 1, z)

    # Een holotafel, op een generator in de vloer met een magmablok eronder (in het plafond van
    # de kluis: een gloeiende tegel daar).
    hx, hz = x0 + 5, z0 + 6
    put(hx, PENTHOUSE_Y - 1, hz, "minecraft:magma_block")
    put(hx, PENTHOUSE_Y, hz, "imttech:heat_generator", {"facing": "north"})
    put(hx, y, hz, "imttech:holo_table")

    for (x, z) in ((x0 + 1, z0 + 1), (x0 + 1, z1 - 1)):
        planter(x, y, z)
    plant(x1 - 1, y, z1 - 1, "potted_flowering_azalea_bush")
    chest(x0 + 2, y, MID, "east")
    floor_slab(ROOF_Y - 1, PENTHOUSE_IN)


def build_roof():
    """
    Het dak: landingsdek, een rij zonnepanelen, een schotel, de arc-reactor-kroon met een
    baken erin (een blauwe lichtstraal tot in de wolken) en de antennes.
    """
    x0, z0, x1, z1 = bounds(ROOF_IN)
    fill(x0, ROOF_Y, z0, x1, ROOF_Y, z1, FLOOR)
    frame(ROOF_Y, x0, z0, x1, z1, TRIM)
    for i in range(-6, 7):
        put(MID + i, ROOF_Y, MID, STRIPE)
        put(MID, ROOF_Y, MID + i, STRIPE)
    # Een ring om de kroon heen: het landingsdek.
    for dx in range(-8, 9):
        for dz in range(-8, 9):
            if 7 * 7 <= dx * dx + dz * dz <= 8 * 8:
                put(MID + dx, ROOF_Y, MID + dz, STRIPE)
    # Landingslichten en zoeklichten.
    for (x, z) in ((x0 + 2, z0 + 2), (x0 + 2, z1 - 2), (x1 - 2, z0 + 2), (x1 - 2, z1 - 2)):
        put(x, ROOF_Y, z, LIGHT)
        put(x, ROOF_Y + 1, z, "minecraft:end_rod", {"facing": "up"})
        put(x, ROOF_Y + 2, z, "minecraft:end_rod", {"facing": "up"})
    # Reling rond het dak.
    for x in range(x0, x1 + 1):
        put(x, ROOF_Y + 1, z0, RAIL, BARS)
        put(x, ROOF_Y + 1, z1, RAIL, BARS)
    for z in range(z0, z1 + 1):
        put(x0, ROOF_Y + 1, z, RAIL, BARS)
        put(x1, ROOF_Y + 1, z, RAIL, BARS)

    # Zonnepanelen aan de zuidkant, en een schotel in de noordwesthoek.
    for x in list(range(x0 + 2, x0 + 7)) + list(range(x1 - 6, x1 - 1)):
        put(x, ROOF_Y + 1, z1 - 2, "imttech:solar_panel")
    dx, dz = x0 + 3, z0 + 4
    put(dx, ROOF_Y + 1, dz, RAIL, BARS)
    put(dx, ROOF_Y + 2, dz, RAIL, BARS)
    for ax in (-1, 0, 1):
        for az in (-1, 0, 1):
            bottom_slab(dx + ax, ROOF_Y + 3, dz + az)
    put(dx, ROOF_Y + 3, dz, "minecraft:lightning_rod", {"facing": "up", "powered": "false", "waterlogged": "false"})

    # De arc-reactor-kroon: een glazen doos met koperen hoeken en een lichtplafond...
    for y in range(ROOF_Y + 1, CROWN_Y + 1):
        frame(y, MID - 5, MID - 5, MID + 5, MID + 5, GLASS)
        for (x, z) in ((MID - 5, MID - 5), (MID - 5, MID + 5), (MID + 5, MID - 5), (MID + 5, MID + 5)):
            put(x, y, z, COPPER)
    frame(CROWN_Y, MID - 5, MID - 5, MID + 5, MID + 5, TRIM)
    fill(MID - 4, CROWN_Y - 1, MID - 4, MID + 4, CROWN_Y - 1, MID + 4, LIGHT)
    fill(MID - 3, CROWN_Y, MID - 3, MID + 3, CROWN_Y, MID + 3, "minecraft:tinted_glass")
    for i in range(-3, 4):
        for (x, z) in ((MID + i, MID - 3), (MID + i, MID + 3), (MID - 3, MID + i), (MID + 3, MID + i)):
            put(x, CROWN_Y, z, STRIPE)
    # ...en in het midden een baken op ijzer. Recht erboven zit gekleurd glas (daar kleurt de
    # straal blauw van) en geen dicht blok, anders ziet hij de lucht niet.
    fill(MID - 1, ROOF_Y, MID - 1, MID + 1, ROOF_Y, MID + 1, "minecraft:iron_block")
    put(MID, ROOF_Y + 1, MID, "minecraft:beacon")
    put(MID, CROWN_Y - 1, MID, GLASS)
    put(MID, CROWN_Y, MID, GLASS)

    build_landing_platform(x1)

    # Antennes (van ijzeren staven: daar gaat de straal gewoon doorheen).
    for y in range(CROWN_Y + 1, SIZE_Y - 1):
        put(MID, y, MID, RAIL, BARS)
    put(MID, SIZE_Y - 1, MID, "minecraft:lightning_rod",
        {"facing": "up", "powered": "false", "waterlogged": "false"})
    for (x, z) in ((MID - 5, MID - 5), (MID + 5, MID + 5)):
        for dy in (1, 2, 3, 4):
            put(x, CROWN_Y + dy, z, "minecraft:end_rod", {"facing": "up"})


def build_landing_platform(roof_x1):
    """
    Het landingsplatform voor het harnas: een dek van 9 x 9 dat aan de oostkant uit het dak
    steekt, zoals in The Avengers. In het midden het Landing Pad-blok (daar land je, en daar laadt
    je bril op), met een blauwe ring om het landingsvak van 5 x 5 en geel-zwarte strepen langs
    de rand. Onder het midden hangt een warmtegenerator tussen drie magmablokken: die geeft het
    platform stroom, en van onderen zie je hem gloeien als een motor.

    Van het platform loop je zo het dak op (de reling is daar open), en de ladder naast de
    opening brengt je naar het penthouse.
    """
    y = ROOF_Y
    x0, x1 = roof_x1 + 1, roof_x1 + 9
    z0, z1 = MID - 4, MID + 4
    cx, cz = roof_x1 + 5, MID
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            ring = max(abs(x - cx), abs(z - cz))
            if ring == 4:
                block = "minecraft:yellow_concrete" if (x + z) % 2 == 0 else "minecraft:black_concrete"
            elif ring == 3:
                block = STRIPE
            else:
                block = "minecraft:gray_concrete"
            put(x, y, z, block)
    put(cx, y, cz, "imttech:landing_pad")
    # Landingslichten op de vier hoeken.
    for (x, z) in ((x0, z0), (x0, z1), (x1, z0), (x1, z1)):
        put(x, y, z, LIGHT)
        put(x, y + 1, z, "minecraft:end_rod", {"facing": "up"})
    # De reling van het dak gaat open waar het platform begint.
    for z in range(z0 + 1, z1):
        put(roof_x1, y + 1, z, "minecraft:air")
    # Draagbalken eronder, en de generator met zijn magma.
    for x in range(x0, x1 + 1):
        put(x, y - 1, z0, TRIM)
        put(x, y - 1, z1, TRIM)
    for z in range(z0, z1 + 1):
        put(x1, y - 1, z, TRIM)
    put(cx, y - 1, cz, "imttech:heat_generator", {"facing": "east"})
    put(cx, y - 2, cz, "minecraft:magma_block")
    put(cx - 1, y - 1, cz, "minecraft:magma_block")
    put(cx + 1, y - 1, cz, "minecraft:magma_block")


# --------------------------------------------------------------------- Extra inrichting

def free(x, y, z):
    """Staat hier nog niets (of lucht)?"""
    block = blocks.get((x, y, z))
    return block is None or block[0] == "minecraft:air"


def sign(x, y, z, facing, text):
    """Een bordje tegen een muur, met één regel tekst."""
    put(x, y, z, "minecraft:birch_wall_sign", {"facing": facing, "waterlogged": "false"},
        {"id": "minecraft:sign", "front_text": {"messages": ['"%s"' % text, '""', '""', '""']}})


# Harnassen voor de vitrines: benen, romp en hoofd (van onderen naar boven). Eigen namen (17 oktober,
# jouw keuze voor het publiceren): vroeger stonden hier de nummers van de Iron Man-harnassen.
SUITS = {
    "TECH SUIT V1": ("minecraft:iron_block", "minecraft:iron_block", "minecraft:iron_block"),
    "TECH SUIT V2": ("minecraft:light_gray_concrete", "minecraft:light_gray_concrete", "minecraft:iron_block"),
    "TECH SUIT V3": ("minecraft:red_concrete", "minecraft:red_concrete", "minecraft:gold_block"),
    "TECH SUIT V4": ("minecraft:gold_block", "minecraft:red_concrete", "minecraft:gold_block"),
    "TECH SUIT V5": ("minecraft:gold_block", "minecraft:gold_block", "minecraft:red_concrete"),
    "TECH SUIT V6": ("minecraft:red_concrete", "minecraft:red_concrete", "minecraft:gold_block"),
}


def suit_capsule(cx, y, cz, mark):
    """
    Een vitrine van 3 x 3 met een harnas erin (Biebia's Hall of Armor): een voet en een dak van
    quartz met een lamp, koperen hoeken achter, glas opzij, en vooraan (zuid) open met helder glas
    op de hoeken, zodat je het harnas goed ziet. Voor de voet een bordje met de naam.
    """
    legs, torso, head = SUITS[mark]
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            put(cx + dx, y, cz + dz, LIGHT if dx == 0 and dz == 0 else TRIM)
            put(cx + dx, y + 4, cz + dz, LIGHT if dx == 0 and dz == 0 else TRIM)
            if dx == 0 and dz == 0:
                continue
            for h in (1, 2, 3):
                if dz == 1:
                    block = "minecraft:air" if dx == 0 else "minecraft:glass"
                elif dz == -1 and dx:
                    block = COPPER
                else:
                    block = GLASS
                put(cx + dx, y + h, cz + dz, block)
    put(cx, y + 1, cz, legs)
    put(cx, y + 2, cz, torso)
    put(cx, y + 3, cz, head)
    sign(cx, y, cz + 2, "south", mark)


def globe(cx, y, cz):
    """Een wereldbol van 7 blokken op een voet: blauwe zee met groene stukken land en witte polen."""
    for h in range(3):
        put(cx, y + h, cz, "minecraft:quartz_pillar", {"axis": "y"})
    cy = y + 6
    for dx in range(-3, 4):
        for dy in range(-3, 4):
            for dz in range(-3, 4):
                if dx * dx + dy * dy + dz * dz <= 10:
                    if abs(dy) == 3:
                        block = "minecraft:white_concrete"
                    elif (dx * 3 + dz * 5 + dy * 7) % 5 in (0, 1):
                        block = "minecraft:lime_concrete"
                    else:
                        block = "minecraft:light_blue_concrete"
                    put(cx + dx, cy + dy, cz + dz, block)


def window_plants(y, inset, skip=()):
    """
    Plantjes in potten langs de ramen, telkens tussen twee stalen kolommen, maar alleen waar
    niets in de weg staat. {@code skip}: plekken (x, z) waar hij er beslist geen neerzet.
    """
    x0, z0, x1, z1 = bounds(inset)
    kinds = ["potted_fern", "potted_bamboo", "potted_flowering_azalea_bush", "potted_azalea_bush"]
    spots = []
    for x in range(x0 + 3, x1, 6):
        spots += [(x, z0 + 1, 0, 1), (x, z1 - 1, 0, -1)]
    for z in range(z0 + 3, z1, 6):
        spots += [(x0 + 1, z, 1, 0), (x1 - 1, z, -1, 0)]
    for i, (x, z, ix, iz) in enumerate(spots):
        if (x, z) in skip:
            continue
        around = [(x, z), (x + ix, z + iz), (x + iz, z + ix), (x - iz, z - ix)]
        if all(free(ax, y, az) and free(ax, y + 1, az) for (ax, az) in around):
            plant(x, y, z, kinds[i % len(kinds)])


def furnish():
    """
    Meer inrichting, verdieping voor verdieping (de grote witte vloeren waren nogal leeg):

    - lobby: een vergaderzaal met glazen wanden, en een koffiebar;
    - lab: de Hall of Armor (vijf harnassen in glazen vitrines) en twee werkplekken met schermen;
    - archief: een wereldbol en een leeshoek met fauteuils;
    - woonverdieping: een aquarium tegen de oostgevel en een pooltafel;
    - penthouse: een zithoek en nog een harnas in een vitrine;
    - overal: plantjes langs de ramen.

    Sinds hoofdstuk 51 (4 november) is dit per verdieping een eigen functie, zodat de toren-kamers (tools/bouwwereld.py) elke
    verdieping apart kan bouwen; hier samen geeft het precies dezelfde toren als vroeger.
    """
    furnish_lobby()
    furnish_lab()
    furnish_archive()
    furnish_living()
    furnish_penthouse()
    furnish_plants()


def furnish_lobby():
    """De lobby: een vergaderzaal met glazen wanden, en een koffiebar."""
    # --- Lobby
    y = LOBBY_Y
    for x in range(24, 35):
        for z in range(7, 12):
            if x in (24, 34) or z in (7, 11):
                for h in range(3):
                    put(x, y + h, z, GLASS)
                put(x, y + 3, z, TRIM)
    for h in (0, 1):
        put(24, y + h, 9, "minecraft:air")   # de deur
    for x in range(27, 32):
        top_slab(x, y, 9)
    for x in (27, 29, 31):
        stairs(x, y, 8, "north", "minecraft:dark_oak_stairs")
        stairs(x, y, 10, "south", "minecraft:dark_oak_stairs")
    hanging_lamp(29, LAB_Y - 2, 9, 3)
    plant(25, y, 8, "potted_bamboo")
    plant(33, y, 10, "potted_flowering_azalea_bush")
    # De koffiebar: een toonbank met een koffiemachine, krukjes ervoor en tonnen erachter.
    for x in range(6, 13):
        put(x, y, 8, TRIM)
        put(x, y, 7, "minecraft:barrel", {"facing": "south", "open": "false"})
    put(7, y + 1, 8, "minecraft:brewing_stand", {"has_bottle_0": "true", "has_bottle_1": "false", "has_bottle_2": "true"})
    put(10, y + 1, 8, "minecraft:decorated_pot", {"cracked": "false", "facing": "south", "waterlogged": "false"})
    table_lamp(12, y + 1, 8)
    for x in (7, 9, 11):
        bottom_slab(x, y, 10, "minecraft:dark_oak_slab")



def furnish_lab():
    """Het lab: de Hall of Armor en twee werkplekken met schermen."""
    # --- Lab: Hall of Armor, en werkplekken
    y = LAB_Y
    for cx, mark in zip((12, 16, 20, 24, 28), ("TECH SUIT V1", "TECH SUIT V2", "TECH SUIT V3", "TECH SUIT V4",
                                                "TECH SUIT V5")):
        suit_capsule(cx, y, 12, mark)
    for x in range(11, 30):
        put(x, y - 1, 15, STRIPE)   # een blauwe loper ervoor, in de vloer
    for x0 in (24, 30):
        desk(x0, y, 26, 4, chairs=(1, 2))
        screen(x0, y + 1, 25, 4, 3)



def furnish_archive():
    """Het archief: een wereldbol en een leeshoek."""
    # --- Archief: wereldbol en leeshoek
    y = ARCHIVE_Y
    globe(12, y, 31)
    put(9, y, 31, "minecraft:cartography_table")
    put(15, y, 31, "minecraft:lectern", {"facing": "west", "has_book": "false", "powered": "false"})
    rug(25, 15, 29, 19, y, "red")
    top_slab(27, y, 17, "minecraft:dark_oak_slab")
    stairs(27, y, 15, "north", "minecraft:spruce_stairs")
    stairs(27, y, 19, "south", "minecraft:spruce_stairs")
    stairs(25, y, 17, "west", "minecraft:spruce_stairs")
    stairs(29, y, 17, "east", "minecraft:spruce_stairs")
    put(29, y, 15, "minecraft:dark_oak_fence")
    table_lamp(29, y + 1, 15)



def furnish_living():
    """De woonverdieping: een aquarium en een pooltafel."""
    # --- Woonverdieping: aquarium en pooltafel
    y = LIVING_Y
    for z in range(11, 21):
        for h in range(4):
            put(30, y + h, z, GLASS)
    for x in (31, 32):
        for h in range(4):
            put(x, y + h, 11, GLASS)
            put(x, y + h, 20, GLASS)
        for z in range(12, 20):
            for h in range(3):
                put(x, y + h, z, "minecraft:water", {"level": "0"})
            put(x, y + 3, z, GLASS)
    for (x, z) in ((31, 13), (32, 16), (31, 18)):
        put(x, y, z, "minecraft:sea_pickle", {"pickles": "4", "waterlogged": "true"})
    for (x, z) in ((32, 12), (31, 15), (32, 19)):
        put(x, y, z, "minecraft:seagrass")
    put(32, y, 14, "minecraft:tube_coral_block")
    put(31, y, 17, "minecraft:brain_coral_block")
    for x in range(22, 26):
        for z in (12, 13):
            top_slab(x, y, z, "minecraft:dark_oak_slab")
            put(x, y + 1, z, "minecraft:green_carpet")
    hanging_lamp(23, SECURITY_Y - 2, 12, 3)



def furnish_penthouse():
    """Het penthouse: een zithoek en nog een harnas."""
    # --- Penthouse: zithoek en een harnas
    y = PENTHOUSE_Y + 1
    rug(22, 15, 26, 19, y, "light_blue")
    for x in (23, 24, 25):
        stairs(x, y, 15, "north", "minecraft:quartz_stairs")
        stairs(x, y, 19, "south", "minecraft:quartz_stairs")
    top_slab(24, y, 17)
    suit_capsule(21, y, 24, "TECH SUIT V6")



def furnish_plants():
    """Plantjes langs de ramen van de lobby, het lab, het archief, de woonverdieping en het penthouse."""
    # --- Plantjes langs de ramen
    window_plants(LOBBY_Y, LOBBY_IN, skip={(MID + dx, 37) for dx in range(-4, 5)})
    window_plants(LAB_Y, LAB_IN)
    window_plants(ARCHIVE_Y, ARCHIVE_IN)
    window_plants(LIVING_Y, LIVING_IN)
    window_plants(PENTHOUSE_Y + 1, PENTHOUSE_IN)


# --------------------------------------------------------------------- De route naar boven

def build_routes():
    """
    De ladders, als allerlaatste (anders bouwt een verdieping er weer overheen):

    1. De liftkoker van de lobby tot in de lasergang: een ladder tegen een quartz achterwand, met
       glas aan de zijkanten en aan de voorkant. Op elke verdieping zit er vooraan een opening van
       twee hoog, zodat je er daar uit kunt stappen (en niet halverwege naar beneden valt).
    2. Van de kluis langs de oostmuur door het penthouse tot op het dak.
    """
    walk_levels = {LOBBY_Y, LAB_Y, ARCHIVE_Y, HANGAR_Y, LIVING_Y, SECURITY_Y + 1}
    for y in range(LOBBY_Y, LASERS_Y + 1):
        put(SHAFT_X, y, SHAFT_Z, "minecraft:ladder", {"facing": "north", "waterlogged": "false"})
        if y == LASERS_Y:
            continue   # hier komt hij in de vloer van de lasergang uit
        put(SHAFT_X, y, SHAFT_Z + 1, TRIM)
        put(SHAFT_X - 1, y, SHAFT_Z, GLASS)
        put(SHAFT_X + 1, y, SHAFT_Z, GLASS)
        put(SHAFT_X - 1, y, SHAFT_Z + 1, COPPER)
        put(SHAFT_X + 1, y, SHAFT_Z + 1, COPPER)
        opening = any(level <= y <= level + 1 for level in walk_levels)
        put(SHAFT_X, y, SHAFT_Z - 1, "minecraft:air" if opening else GLASS)

    # Van de kluis naar het dak: tegen een zuiltje in de kluis, daarboven tegen het glas.
    for y in range(VAULT_Y + 1, ROOF_Y + 1):
        put(EAST_LADDER_X, y, EAST_LADDER_Z, "minecraft:ladder", {"facing": "west", "waterlogged": "false"})
        if y < PENTHOUSE_Y - 1:
            put(EAST_LADDER_X + 1, y, EAST_LADDER_Z, "minecraft:polished_deepslate")


def route(*points):
    """
    Een kabel langs deze punten: van elk punt naar het volgende in rechte stukken, eerst langs
    x, dan z, dan y. Zo trek je een kabel door een vloer of een muur.
    """
    for (ax, ay, az), (bx, by, bz) in zip(points, points[1:]):
        x, y, z = ax, ay, az
        cable(x, y, z)
        while x != bx:
            x += 1 if bx > x else -1
            cable(x, y, z)
        while z != bz:
            z += 1 if bz > z else -1
            cable(x, y, z)
        while y != by:
            y += 1 if by > y else -1
            cable(x, y, z)


def wire_security():
    """
    De stroom voor de beveiliging (jouw wens, 27 september: torentjes en beveiliging werken
    alleen op stroom, en de stroomplek is goed beschermd).

    In het dichtgemetselde blok van de krachtcentrale (met een mantel van obsidiaan) zit een
    STROOMKAST, halverwege de kabel die van de generatoren omhoog loopt. Hij heeft drie groepen:
    - onder en rechts: de stroom van de twee generatoren;
    - boven: de lasers van de lasergang en de kluis (met de vier kluistorentjes);
    - achter/links (de noordkant): de beveiliging: de beveiligingskern, de torentjes op de
      beveiligingsverdieping, en via de koperen zuil van de liftkoker de twee torentjes in de
      lobby.
    Alle kabels lopen verborgen in vloeren en in de zuil: met de bril zie je ze door de muren
    heen. Knip je er een door, dan valt alles daarachter uit.
    """
    cabinet = (POWER_X, LASERS_Y - 4, POWER_Z)                    # (29, 63, 12)
    cables.discard(cabinet)
    put(*cabinet, "imttech:power_cabinet", {"facing": "west"})
    cx, cy, cz = cabinet
    # Hoofdstuk 38: het netwerk gaat niet door de stroomkast (alleen stroom). Eén stukje netwerkkabel om de kast heen
    # verbindt de beveiliging (de noordkant, met de kern) met de lasers (de kabel boven de kast), zodat de kern ook de
    # lasergang en de kluis ziet en bedient. Het zit in de mantel van de krachtcentrale.
    net_cable(cx, cy + 1, cz - 1)
    # Generator A (onderaan) via de oostmantel naar de rechterkant van de kast.
    route((cx + 1, cy, cz), (cx + 2, cy, cz), (cx + 2, SECURITY_Y + 3, cz), (cx, SECURITY_Y + 3, cz))
    # De beveiliging: via de noordmantel omlaag de vloer in.
    floor = SECURITY_Y
    x0, z0, x1, z1 = bounds(SECURITY_IN)
    route((cx, cy, cz - 1), (cx, cy, cz - 2), (cx, floor, cz - 2))
    # In de vloer naar het torentje in de noordwesthoek en de beveiligingskern.
    route((cx, floor, z0 + 2), (x0 + 2, floor, z0 + 2), (x0 + 2, floor, MID))
    # Twee extra torentjes: één bij de krachtcentrale, één bij de uitgang van de lift.
    guard_power = (cx - 4, SECURITY_Y + 1, MID - 3)                # (25, 57, 17)
    guard_lift = (MID + 4, SECURITY_Y + 1, MID + 6)                # (24, 57, 26)
    security_turret(*guard_power)
    security_turret(*guard_lift)
    route((cx, floor, z0 + 2), (cx, floor, guard_lift[2]), (guard_lift[0], floor, guard_lift[2]))
    route((cx, floor, guard_power[2]), (guard_power[0], floor, guard_power[2]))
    # Naar de koperen zuil van de liftkoker, daarin omlaag tot de lobby, en in de lobbyvloer
    # naar de twee torentjes bij de lift.
    column = (SHAFT_X + 1, SHAFT_Z + 1)
    route((guard_lift[0], floor, guard_lift[2]), (guard_lift[0], floor, column[1]), (column[0], floor, column[1]),
          (column[0], 0, column[1]))
    route((column[0], 0, column[1]), (column[0], 0, MID + 6), (MID - 5, 0, MID + 6))
    route((column[0], 0, MID + 6), (MID + 5, 0, MID + 6))
    # De vier kluistorentjes hangen aan de lasers: in de kluisvloer, vanaf de zenders van de val.
    vx0, vz0, vx1, vz1 = bounds(VAULT_IN)
    plate_z = MID + 3
    route((MID + 2, VAULT_Y, plate_z), (vx1 - 2, VAULT_Y, plate_z), (vx1 - 2, VAULT_Y, vz0 + 2))
    route((vx1 - 2, VAULT_Y, plate_z), (vx1 - 2, VAULT_Y, vz1 - 2))
    route((MID - 2, VAULT_Y, plate_z), (vx0 + 2, VAULT_Y, plate_z), (vx0 + 2, VAULT_Y, vz0 + 2))
    route((vx0 + 2, VAULT_Y, plate_z), (vx0 + 2, VAULT_Y, vz1 - 2))


def wire_cameras():
    """
    Stroom voor de bewakingscamera's: elk krijgt een verborgen kabel naast zich, aangesloten op een
    kabel die er al ligt.
    - beveiligingsverdieping: in het plafond, vanaf de kabels onder de lasers;
    - lasergang: in het plafond, vanaf de kabel naar de val in de kluis;
    - kluis: in de vloer en de noordmuur, vanaf de kabel naar het torentje in de noordwesthoek;
    - lobby: in de fundering en de logowand, vanaf de kabel naar de torentjes bij de lift.
    Ze hangen dus aan hetzelfde net als de lasers (de lobby aan dat van de beveiliging): valt dat
    uit, dan geven ook de camera's "NO SIGNAL".
    """
    ceiling = LASERS_Y - 1
    x0, z0, x1, z1 = bounds(SECURITY_IN)
    lx0, lz0, lx1, lz1 = bounds(LASERS_IN)
    last_row = list(range(lz0 + 3, lz1 - 2, 2))[-1]
    route((MID - 2, ceiling, POWER_Z), (x0 + 1, ceiling, POWER_Z), (x0 + 1, ceiling, z0 + 1))
    route((MID + 2, ceiling, last_row), (MID + 2, ceiling, z1 - 1), (x1 - 1, ceiling, z1 - 1))
    route((MID - 2, ceiling, last_row), (MID - 2, ceiling, z1 - 1), (x0 + 1, ceiling, z1 - 1))
    plate_z = MID + 3
    route((MID + 3, VAULT_Y - 1, plate_z), (MID + 3, VAULT_Y - 1, lz1 - 2), (MID, VAULT_Y - 1, lz1 - 2))
    vx0, vz0, vx1, vz1 = bounds(VAULT_IN)
    route((vx0 + 2, VAULT_Y, vz0 + 2), (vx0 + 2, VAULT_Y, vz0 + 1), (MID, VAULT_Y, vz0 + 1), (MID, VAULT_Y, vz0),
          (MID, VAULT_Y + 5, vz0))
    route((MID + 5, 0, MID + 6), (MID + 5, 0, MID - 7), (MID + 5, LOBBY_Y + 6, MID - 7))


def build():
    build_plaza()
    build_lobby()
    build_canopy()
    build_lab()
    build_archive()
    build_hangar()
    build_living()
    build_security()
    build_power_plant()
    build_laser_gauntlet()
    build_vault()
    build_penthouse()
    build_roof()
    furnish()
    build_routes()
    wire_security()
    wire_cameras()


# Blokken waar een stroomkabel op aansluit (zie PowerConnectable in de mod).
POWER_BLOCKS = {"imttech:cable", "imttech:laser_emitter", "imttech:heat_generator", "imttech:solar_panel",
                "imttech:charging_station", "imttech:dome_generator", "imttech:holo_table",
                "imttech:suit_workbench", "imttech:drone_dock", "imttech:robot_dock"}


# De plekken met een stroomkabel (zie cable() en cable_markers()).
cables = set()


def cable(x, y, z):
    """
    Een stroomkabel. In de mod is een kabel geen blok maar een getekende lijn die bij de chunk
    hoort; het blok dat hier staat (een muur, vloer, plafond, of lucht) blijft dus gewoon staan.
    We zetten er een onzichtbare "marker" neer (een gewone Minecraft-entity met een labeltje);
    zodra die in de wereld komt, maakt de mod er een kabel van en haalt hij de marker weg
    (zie PowerCables.onEntityJoin).
    """
    if 0 <= x < SIZE_X and 0 <= y < SIZE_Y and 0 <= z < SIZE_Z:
        cables.add((x, y, z))


# Hoofdstuk 38: de plekken met alleen een netwerkkabel (zie net_cable()). Daarnaast krijgt elke stroomkabel van de
# toren ook een netwerkkabel op dezelfde plek (zie cable_markers()): de beveiliging van de toren hangt zo met een
# netwerkkabel aan de kern, langs dezelfde verborgen wegen als de stroom. Knip je die door, dan valt het uit.
net_cables = set()


def net_cable(x, y, z):
    """Alleen een netwerkkabel (geen stroom), op dezelfde manier als cable()."""
    if 0 <= x < SIZE_X and 0 <= y < SIZE_Y and 0 <= z < SIZE_Z:
        net_cables.add((x, y, z))


def cable_markers():
    """
    De markers voor alle kabels, zoals ze in het NBT-bestand bij "entities" horen. Een stroomkabel krijgt het labeltje
    "imttech_cable", en (hoofdstuk 38) ook "imttech_net_cable": daar ligt dan ook een netwerkkabel. Een plek uit
    net_cables krijgt alleen de netwerkkabel.
    """
    markers = []
    for (x, y, z) in sorted(cables | net_cables):
        data = {"imttech_net_cable": Int(1)}
        if (x, y, z) in cables:
            data["imttech_cable"] = Int(1)
        markers.append({
            "blockPos": [Int(x), Int(y), Int(z)],
            "pos": [Double(x + 0.5), Double(y + 0.5), Double(z + 0.5)],
            "nbt": {"id": "minecraft:marker", "data": data},
        })
    return markers


def to_nbt():
    palette = []
    palette_index = {}
    block_list = []
    for (x, y, z), (block, props, nbt) in sorted(blocks.items(), key=lambda item: (item[0][1], item[0][2], item[0][0])):
        key = (block, tuple(sorted(props.items())))
        if key not in palette_index:
            palette_index[key] = len(palette)
            entry = {"Name": block}
            if props:
                entry["Properties"] = dict(props)
            palette.append(entry)
        entry = {"pos": [Int(x), Int(y), Int(z)], "state": Int(palette_index[key])}
        if nbt:
            entry["nbt"] = nbt
        block_list.append(entry)
    return {
        "size": [Int(SIZE_X), Int(SIZE_Y), Int(SIZE_Z)],
        "entities": cable_markers(),
        "blocks": block_list,
        "palette": palette,
        "DataVersion": Int(DATA_VERSION),
    }


if __name__ == "__main__":
    build()
    write_nbt(OUT, to_nbt())
    print(f"geschreven: {OUT} ({len(blocks)} blokken)")
