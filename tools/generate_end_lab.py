"""
Bouwt het End Lab van Biebia's Industries (hoofdstuk 164, de e-chest hack) als Minecraft-structuurbestand (.nbt).

Gebruik (vanuit de hoofdmap van het project):
    python tools/generate_end_lab.py

Het resultaat komt in src/main/resources/data/imttech/structure/end_lab.nbt. De mod zet het op de buitenste eilanden van
de End (zie EndLabStructure in de Java-code), met de voorkant naar een willekeurige kant.

Jouw wens: "je moet naar de end om een crystal te halen, dit vind je in een kamer in een nieuwe structure die heel goed
beveiligd is, in die kamer staat er een setup met langs elke kant een laser in de crystal gericht".

Hoe het in elkaar zit (x van west naar oost, z van de voorkant naar achter; de vloer is y = 1):

    z  0 -  5   het platform voor de ingang: een bewaker met een staff-kaart op zak, twee torentjes op het dak
    z  6        de voorgevel met de poort: een rayshield (zes zenders, "Lab gate") en de lezer "Lab door"
    z  7 - 20   de hal: labtafels, kisten, twee Robot Docks voor Biebia's bewakersrobots, twee soldaten op ronde
    z 21 - 32   in het midden de lasergang (vijf rijen rayshields, altijd aan), links de controlekamer met de
                beveiligingskern, rechts (vanaf z 7) de generatorkamer achter obsidiaan
    z 33        de poort van de kluis: een rayshield ("Vault gate") zonder lezer. Alleen wie de kern hackt, de draden
                doorknipt (Bypass Kit) of de stroom wegneemt, komt erdoor
    z 34 - 43   DE KLUIS: de machine (de Crystal Cradle met het Soul Crystal erin, en aan elke kant een Focus Laser),
                twee ender chests, vier torentjes in de hoeken, een camera

De muren, het dak en de fundering zijn van obsidiaan (een diamanten houweel doet er bijna tien seconden over per blok,
terwijl de torentjes schieten). Er zit één zwakke plek in, zoals in de toren: een luik van gebarsten tegels in de muur van
de generatorkamer ("VENT 7"). Valt de stroom weg, dan vallen de lasers en de torentjes uit... maar ook de kern (die kun je
dan niet hacken) en de machine in de kluis: wie de stroom stuk maakt, moet zelf stroom meebrengen.

Alle stroom komt uit de generatorkamer: vier warmtegeneratoren, elk in een ring van lava. De kabels liggen in de vloer en
in het dak (net als in de toren zijn het markers die de mod in kabels omzet; ze krijgen ook een netwerkkabel, zodat de
kern alles ziet).
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import generate_structure as gs  # noqa: E402
import generate_tower_rooms as tr  # noqa: E402

OUT = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "data" / "imttech" / "structure" / "end_lab.nbt"

SIZE_X, SIZE_Y, SIZE_Z = 33, 10, 45
FLOOR = 1          # de vloer; de kamers zijn y 2 tot en met 6
ROOF = 7

WALL = "minecraft:obsidian"
ACCENT = "minecraft:crying_obsidian"
TRIM = "minecraft:purpur_pillar"          # alleen binnen, als versiering: van buiten is alles obsidiaan
FLOOR_BLOCK = "minecraft:polished_deepslate"
STRIPE = "minecraft:purpur_block"
INNER_WALL = "minecraft:deepslate_tiles"
LAB_GLASS = "minecraft:purple_stained_glass"

LOOT_LAB = "imttech:chests/end_lab"
LOOT_VAULT = "imttech:chests/end_lab_vault"

# De poort voor (x 15-17), de lasergang (binnen x 14-18), de kluis (binnen x 8-24, z 34-42).
GATE_X0, GATE_X1 = 15, 17
FRONT_Z = 6
HALL_Z1 = 20
CORRIDOR_W, CORRIDOR_E = 13, 19            # de muren van de lasergang
CORRIDOR_Z0, CORRIDOR_Z1 = 21, 32
LASER_ROWS = [23, 25, 27, 29, 31]
VAULT_Z = 33
VAULT_X0, VAULT_X1, VAULT_Z1 = 7, 25, 43
CONTROL_X0, CONTROL_X1 = 3, 12             # de controlekamer (binnen)
GEN_X0, GEN_X1, GEN_Z0, GEN_Z1 = 21, 29, 7, 31   # de muren van de generatorkamer
BUS_X = 20                                 # de hoofdkabel, in de dikke muur tussen de lasergang en de generatoren

# De machine. De gametest en de rondleiding kijken of de cradle hier staat (zie EndLabStructure.CRADLE).
CRADLE = (16, 2, 38)
LASERS = {  # plek: de kant waar de lens naartoe wijst (naar de cradle)
    (14, 2, 38): "east",
    (18, 2, 38): "west",
    (16, 2, 36): "south",
    (16, 2, 40): "north",
}
CORE = (4, 2, 27)


def put(x, y, z, block, props=None, nbt=None):
    gs.put(x, y, z, block, props, nbt)


def fill(x0, y0, z0, x1, y1, z1, block, props=None):
    gs.fill(x0, y0, z0, x1, y1, z1, block, props)


def emitter(x, y, z, facing, colour):
    put(x, y, z, "imttech:laser_emitter", {"facing": facing, "powered": "false", "color": colour, "switched_on": "true"})


def end_rod_down(x, z):
    """Een lamp onder het dak: een end rod die naar beneden hangt (het dak blijft dicht obsidiaan, zonder zwakke lampblokken)."""
    put(x, ROOF - 1, z, "minecraft:end_rod", {"facing": "down"})


# --------------------------------------------------------------------- De romp

def shell():
    """De fundering, de vloer, de buitenmuren en het dak: allemaal obsidiaan, met een band van huilend obsidiaan."""
    fill(2, 0, FRONT_Z, 30, 0, VAULT_Z1, WALL)
    fill(3, FLOOR, FRONT_Z + 1, 29, FLOOR, VAULT_Z1 - 1, FLOOR_BLOCK)
    for y in range(FLOOR, ROOF):
        for x in range(2, 31):
            put(x, y, FRONT_Z, WALL)
            put(x, y, VAULT_Z1, WALL)
        for z in range(FRONT_Z, VAULT_Z1 + 1):
            put(2, y, z, WALL)
            put(30, y, z, WALL)
    # Een band van huilend obsidiaan op ooghoogte, en de hoeken.
    for x in range(2, 31):
        put(x, 4, FRONT_Z, ACCENT)
        put(x, 4, VAULT_Z1, ACCENT)
    for z in range(FRONT_Z, VAULT_Z1 + 1):
        put(2, 4, z, ACCENT)
        put(30, 4, z, ACCENT)
    fill(2, ROOF, FRONT_Z, 30, ROOF, VAULT_Z1, WALL)
    # Een rand op het dak, waar de torentjes achter staan.
    for x in range(2, 31):
        put(x, ROOF + 1, FRONT_Z, "minecraft:obsidian")
        put(x, ROOF + 1, VAULT_Z1, "minecraft:obsidian")
    for z in range(FRONT_Z, VAULT_Z1 + 1):
        put(2, ROOF + 1, z, "minecraft:obsidian")
        put(30, ROOF + 1, z, "minecraft:obsidian")
    # Binnen: een paars streepje over de vloer van de poort naar de kluis.
    for z in range(FRONT_Z + 1, VAULT_Z1):
        put(16, FLOOR, z, STRIPE)


def platform():
    """Het platform voor de ingang (eindsteen, met een reling), het bordje, en de bewaker met de staff-kaart."""
    fill(4, 0, 0, 28, 0, FRONT_Z - 1, "minecraft:end_stone_bricks")
    for x in range(4, 29):
        put(x, 1, 0, "minecraft:end_stone_brick_wall")
    for z in range(0, FRONT_Z):
        put(4, 1, z, "minecraft:end_stone_brick_wall")
        put(28, 1, z, "minecraft:end_stone_brick_wall")
    for x in range(GATE_X0, GATE_X1 + 1):
        put(x, 1, 0, "minecraft:air")      # de opening in de reling, recht voor de poort
    for (x, z) in ((6, 2), (26, 2)):
        put(x, 1, z, "minecraft:end_rod", {"facing": "up"})
    gs.sign(13, 3, FRONT_Z - 1, "north", "BIEBIA'S END LAB - STAFF ONLY")
    # De bewaker loopt heen en weer voor de poort: hij heeft een staff-kaart op zak (zie TowerGuards.staffCard).
    tr.guard(10, 1, 3, [(22, 3), (10, 3)])


def front_gate():
    """
    De poort in de voorgevel: een doorgang van drie breed en drie hoog, met aan weerskanten drie zenders die elkaar aankijken
    (paars): de rayshield "Lab gate". Rechts ervan, buiten, de lezer "Lab door": een staff-kaart zet de poort acht seconden
    uit (het diagram "Lab door" van Biebia's kern, zie TowerGuards).
    """
    for y in (2, 3, 4):
        for x in range(GATE_X0, GATE_X1 + 1):
            put(x, y, FRONT_Z, "minecraft:air")
        emitter(GATE_X0 - 1, y, FRONT_Z, "east", "purple")
        emitter(GATE_X1 + 1, y, FRONT_Z, "west", "purple")
    put(GATE_X1 + 2, 3, FRONT_Z - 1, "imttech:keycard_reader", {"facing": "north", "light": "off"},
        {"id": "imttech:keycard_reader", "Name": "Lab door"})
    gs.security_camera(16, 5, FRONT_Z - 1, "wall", "north", "Lab entrance")


# --------------------------------------------------------------------- Binnen

def hall():
    """De hal: labtafels met brouwstandaards, kisten, twee Robot Docks en twee soldaten die hun ronde lopen."""
    # Labtafels: een rij platen met brouwstandaards en paars glas erachter.
    for z in (10, 14, 18):
        for x in range(5, 11):
            put(x, 2, z, "minecraft:polished_blackstone_slab", {"type": "top", "waterlogged": "false"})
        put(6, 3, z, "minecraft:brewing_stand", {"has_bottle_0": "true", "has_bottle_1": "false", "has_bottle_2": "true"})
        put(9, 3, z, "minecraft:end_rod", {"facing": "up"})
        for x in range(5, 11):
            put(x, 3, z + 1, LAB_GLASS)
    gs.chest(4, 2, 19, "east", LOOT_LAB)
    gs.chest(12, 2, 8, "south", LOOT_LAB)
    # Biebia's bewakersrobots: twee Robot Docks bij de muren (de kern zet er robots op, zie TowerRobots).
    gs.robot_dock(4, 2, 8, "south")
    gs.robot_dock(19, 2, 8, "south")
    # Twee soldaten lopen hun ronde door de hal.
    tr.soldier(8, 2, 12, [(8, 2 + 10, 12), (17, 12), (17, 19), (8, 19)] and [(17, 12), (17, 19), (8, 19), (8, 12)])
    tr.soldier(18, 2, 16, [(12, 16), (12, 9), (18, 9), (18, 16)])
    for x in (5, 11, 17):
        for z in (9, 15):
            end_rod_down(x, z)
    gs.security_camera(3, ROOF - 1, FRONT_Z + 1, "ceiling", "south", "Lab hall", pan=-45)


def control_room():
    """
    De controlekamer links van de lasergang: de beveiligingskern van het lab (van niemand: het systeem van Biebia), een
    schermenwand en serverkasten. Hack de kern (met de Hacking Laptop, zoals in de toren) en het hele lab is van jou: de
    torentjes, de robots, de rayshields. Een torentje bewaakt de kern.
    """
    for y in range(2, ROOF):
        for x in range(CONTROL_X0, CORRIDOR_W):
            put(x, y, CORRIDOR_Z0, INNER_WALL)
        for z in range(CORRIDOR_Z0, VAULT_Z + 1):
            put(CORRIDOR_W, y, z, INNER_WALL)
        for x in range(CONTROL_X0, CORRIDOR_W + 1):
            put(x, y, VAULT_Z, INNER_WALL)
    # De deur vanuit de hal (twee breed, zonder deur: een torentje erachter).
    for y in (2, 3):
        for x in (6, 7):
            put(x, y, CORRIDOR_Z0, "minecraft:air")
    put(CORE[0], CORE[1], CORE[2], "imttech:security_core", {"facing": "east", "claimed": "false"})
    for z in range(CORRIDOR_Z0 + 2, VAULT_Z - 1):
        if z != CORE[2]:
            gs.server_rack(CONTROL_X0, 2, z, 3, "east")
    gs.screen(6, 3, VAULT_Z - 1, 6, 3)
    gs.security_turret(11, 2, 23)
    end_rod_down(8, 27)
    gs.sign(CORE[0] + 1, 4, CORE[2] - 1, "east", "MAIN SYSTEM - DO NOT TOUCH")


def laser_corridor():
    """
    De lasergang: de enige weg van de hal naar de kluis, met vijf rijen rayshields dwars erdoor (elk drie hoog). Ze staan
    altijd aan zolang er stroom is. Eromheen kan niet: links de controlekamer, rechts de dikke muur en de generatoren.
    """
    for y in range(2, ROOF):
        for z in range(CORRIDOR_Z0, VAULT_Z):
            put(CORRIDOR_E, y, z, INNER_WALL)
            put(BUS_X, y, z, INNER_WALL)
    colours = ["red", "purple", "red", "purple", "red"]
    for i, z in enumerate(LASER_ROWS):
        for y in (2, 3, 4):
            emitter(CORRIDOR_W, y, z, "east", colours[i])
            emitter(CORRIDOR_E, y, z, "west", colours[i])
    gs.security_camera(16, ROOF - 1, CORRIDOR_Z0, "ceiling", "south", "Laser hall")
    end_rod_down(16, 26)


def generator_room():
    """
    De generatorkamer achter obsidiaan: vier warmtegeneratoren, elk in een ring van lava achter glas. Er is geen deur. De
    zwakke plek is een luik van gebarsten tegels in de muur naar de hal, achter de labtafel ("VENT 7").
    """
    for y in range(FLOOR, ROOF):
        for z in range(GEN_Z0, GEN_Z1 + 1):
            put(GEN_X0, y, z, WALL)
            put(GEN_X1, y, z, WALL)
        for x in range(GEN_X0, GEN_X1 + 1):
            put(x, y, GEN_Z0, WALL)
            put(x, y, GEN_Z1, WALL)
    fill(GEN_X0 + 1, FLOOR, GEN_Z0 + 1, GEN_X1 - 1, FLOOR, GEN_Z1 - 1, FLOOR_BLOCK)
    for cz in (10, 16, 22, 28):
        cell(25, cz)
    # De zwakke plek: twee gebarsten tegels in de westmuur, met het bordje ernaast (in de hal).
    put(GEN_X0, 2, 13, "minecraft:cracked_deepslate_tiles")
    put(GEN_X0, 3, 13, "minecraft:cracked_deepslate_tiles")
    gs.sign(GEN_X0 - 1, 4, 13, "west", "VENT 7 - COOLANT - DO NOT BLOCK")
    end_rod_down(23, 19)


def cell(cx, cz):
    """Een generatorcel: een warmtegenerator in een ring van lava, met glas rondom en erboven; de kabel zit in de vloer."""
    for x in range(cx - 2, cx + 3):
        for z in range(cz - 2, cz + 3):
            edge = x in (cx - 2, cx + 2) or z in (cz - 2, cz + 2)
            if edge:
                put(x, 2, z, "minecraft:glass")
                put(x, 3, z, "minecraft:glass")
            else:
                put(x, 2, z, "minecraft:lava", {"level": "0"})
                put(x, 3, z, "minecraft:air")
            put(x, 4, z, "minecraft:glass")
    put(cx, 2, cz, "imttech:heat_generator", {"facing": "west"})
    gs.cable(cx, FLOOR, cz)


def vault():
    """
    De kluis achter de rayshield "Vault gate" (zonder lezer). In het midden de machine: de Crystal Cradle met het Soul
    Crystal erin en aan elke kant een Focus Laser met de lens naar het kristal. Twee ender chests, zodat de setup compleet
    is: het bloed erin, en tijdens de tien seconden open je hier de kist van de ander. Vier torentjes in de hoeken.
    """
    for y in range(FLOOR, ROOF):
        for x in range(VAULT_X0, VAULT_X1 + 1):
            put(x, y, VAULT_Z, WALL)
        for z in range(VAULT_Z, VAULT_Z1 + 1):
            put(VAULT_X0, y, z, WALL)
            put(VAULT_X1, y, z, WALL)
    for (x, z) in ((VAULT_X0, VAULT_Z), (VAULT_X1, VAULT_Z), (VAULT_X0, VAULT_Z1), (VAULT_X1, VAULT_Z1)):
        for y in range(FLOOR, ROOF):
            put(x, y, z, "minecraft:reinforced_deepslate")
    fill(VAULT_X0 + 1, FLOOR, VAULT_Z + 1, VAULT_X1 - 1, FLOOR, VAULT_Z1 - 1, "minecraft:polished_blackstone_bricks")
    # De poort van de kluis.
    for y in (2, 3, 4):
        for x in range(GATE_X0, GATE_X1 + 1):
            put(x, y, VAULT_Z, "minecraft:air")
        emitter(GATE_X0 - 1, y, VAULT_Z, "east", "red")
        emitter(GATE_X1 + 1, y, VAULT_Z, "west", "red")
    gs.sign(16, 5, VAULT_Z - 1, "north", "VAULT - SOUL CRYSTAL PROJECT")
    # De machine, op een plaat van obsidiaan met een rand van huilend obsidiaan.
    cx, cy, cz = CRADLE
    fill(cx - 3, FLOOR, cz - 3, cx + 3, FLOOR, cz + 3, WALL)
    for x in range(cx - 3, cx + 4):
        for z in range(cz - 3, cz + 4):
            if max(abs(x - cx), abs(z - cz)) == 3:
                put(x, FLOOR, z, ACCENT)
    put(cx, cy, cz, "imttech:crystal_cradle", {"lit": "false"},
        {"id": "imttech:crystal_cradle", "Crystal": {"id": "imttech:soul_crystal", "count": gs.Int(1)}})
    for (x, y, z), facing in LASERS.items():
        put(x, y, z, "imttech:focus_laser", {"facing": facing, "lit": "false"})
    put(cx - 4, 2, cz + 3, "minecraft:ender_chest", {"facing": "east", "waterlogged": "false"})
    put(cx + 4, 2, cz + 3, "minecraft:ender_chest", {"facing": "west", "waterlogged": "false"})
    gs.sign(cx, 3, VAULT_Z1 - 1, "north", "IF UNSTABLE: POWER OFF. NOW.")
    gs.sign(cx - 2, 3, VAULT_Z1 - 1, "north", "BLOOD ONLY WHEN CHARGED")
    gs.chest(VAULT_X0 + 1, 2, VAULT_Z1 - 1, "east", LOOT_VAULT)
    for (x, z) in ((VAULT_X0 + 2, VAULT_Z + 2), (VAULT_X1 - 2, VAULT_Z + 2), (VAULT_X0 + 2, VAULT_Z1 - 2), (VAULT_X1 - 2, VAULT_Z1 - 2)):
        gs.security_turret(x, 2, z)
    gs.security_camera(cx, ROOF - 1, VAULT_Z + 1, "ceiling", "south", "Vault")
    for (x, z) in ((10, 38), (22, 38)):
        end_rod_down(x, z)
    # De ruimte achter de kluis, tussen de kluis en de buitenmuur (x 3-6 en 26-29): dicht obsidiaan, zodat je er niet
    # langs de zijkant in komt.
    fill(3, FLOOR, VAULT_Z, VAULT_X0 - 1, ROOF - 1, VAULT_Z1 - 1, WALL)
    fill(VAULT_X1 + 1, FLOOR, GEN_Z1 + 1, 29, ROOF - 1, VAULT_Z1 - 1, WALL)


def roof_turrets():
    """Twee torentjes op het dak boven de voorgevel, en twee boven de kluis."""
    for (x, z) in ((4, FRONT_Z + 1), (28, FRONT_Z + 1), (4, VAULT_Z1 - 1), (28, VAULT_Z1 - 1)):
        gs.security_turret(x, ROOF + 1, z)


# --------------------------------------------------------------------- De kabels

def wiring():
    """
    Alle stroom (en het netwerk) uit de generatorkamer. De hoofdkabel loopt langs x = BUS_X in de vloer, van voor tot in de
    kluis; daarvandaan takken naar elk apparaat. Een stuk door het dak voedt de torentjes en de camera's daar.
    """
    floor = FLOOR
    # Van elke generator naar de hoofdkabel.
    for cz in (10, 16, 22, 28):
        gs.route((25, floor, cz), (BUS_X, floor, cz))
    gs.route((BUS_X, floor, FRONT_Z + 1), (BUS_X, floor, VAULT_Z1 - 2))
    # De voorpoort, de lezer en de camera boven de poort.
    gs.route((BUS_X, floor, FRONT_Z + 1), (GATE_X0 - 1, floor, FRONT_Z + 1), (GATE_X0 - 1, floor, FRONT_Z))
    gs.route((GATE_X0 - 1, floor, FRONT_Z), (GATE_X1 + 2, floor, FRONT_Z), (GATE_X1 + 2, 5, FRONT_Z), (16, 5, FRONT_Z))
    # De Robot Docks.
    gs.route((GATE_X0 - 1, floor, FRONT_Z + 1), (4, floor, FRONT_Z + 1), (4, floor, 8))
    gs.route((BUS_X, floor, 8), (19, floor, 8))
    # De lasergang: onder elke rij van de ene muur naar de andere.
    for z in LASER_ROWS:
        gs.route((BUS_X, floor, z), (CORRIDOR_W, floor, z))
    # De kern en het torentje in de controlekamer.
    gs.route((CORRIDOR_W, floor, CORE[2]), (CORE[0], floor, CORE[2]))
    gs.route((CORRIDOR_W, floor, 23), (11, floor, 23))
    # De kluis: de poort, de vier lasers van de machine, de torentjes.
    gs.route((BUS_X, floor, VAULT_Z), (GATE_X0 - 1, floor, VAULT_Z))
    cx, cy, cz = CRADLE
    gs.route((BUS_X, floor, cz), (cx - 2, floor, cz))
    gs.route((cx, floor, cz - 2), (cx, floor, cz + 2))
    gs.route((BUS_X, floor, VAULT_Z + 2), (VAULT_X0 + 2, floor, VAULT_Z + 2))
    gs.route((BUS_X, floor, VAULT_Z1 - 2), (VAULT_X0 + 2, floor, VAULT_Z1 - 2))
    gs.route((BUS_X, floor, VAULT_Z + 2), (VAULT_X1 - 2, floor, VAULT_Z + 2))
    gs.route((BUS_X, floor, VAULT_Z1 - 2), (VAULT_X1 - 2, floor, VAULT_Z1 - 2))
    # Omhoog door de muur het dak in: de torentjes op het dak en de camera's aan het plafond.
    gs.route((BUS_X, floor, FRONT_Z + 1), (BUS_X, ROOF, FRONT_Z + 1))
    gs.route((BUS_X, ROOF, FRONT_Z + 1), (3, ROOF, FRONT_Z + 1))
    gs.route((BUS_X, ROOF, FRONT_Z + 1), (28, ROOF, FRONT_Z + 1))
    gs.route((4, ROOF, FRONT_Z + 1), (4, ROOF, VAULT_Z1 - 1), (28, ROOF, VAULT_Z1 - 1))
    gs.route((16, ROOF, VAULT_Z1 - 1), (16, ROOF, CORRIDOR_Z0))
    gs.route((16, ROOF, VAULT_Z + 1), (cx, ROOF, VAULT_Z + 1))


def build():
    gs.blocks.clear()
    gs.cables.clear()
    gs.net_cables.clear()
    gs.SIZE_X, gs.SIZE_Y, gs.SIZE_Z = SIZE_X, SIZE_Y, SIZE_Z
    shell()
    platform()
    front_gate()
    hall()
    control_room()
    laser_corridor()
    generator_room()
    vault()
    roof_turrets()
    wiring()


if __name__ == "__main__":
    build()
    gs.write_nbt(OUT, gs.to_nbt())
    print(f"geschreven: {OUT.name} ({len(gs.blocks)} blokken, {len(gs.cables)} kabels)")
