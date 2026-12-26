#!/usr/bin/env python3
"""Chrám Fortúny (docs/economy/59): kasíno zakladateľa podľa schváleného konceptu. Prízemie recepcia a spoločná sála, poschodie VIP galéria
a súkromný salón, suterén ALL IN za bránou, ktorú otvorí až Dare. Bez zelenej.

Použitie: python3 tools/art/podniky/kasino.py (prepíše plán kasino1 a jeho riadok v zozname stavieb)."""
import math
from dvere import DATA, read, write

ID, KIND, PRICE = "kasino1", "casino", 40000
FLOOR, UPPER, CELLAR, CEIL = 2, 9, -7, 16          # výšky podláh (stojí sa o 1 vyššie) a stropu
PIECES = {"roulette": (5, 2, 1), "blackjack": (3, 2, 1), "poker": (5, 3, 1), "slots": (1, 1, 2), "slots_gold": (1, 1, 2), "desk": (5, 1, 3), "stool": (1, 1, 1),
          "gate": (5, 1, 5), "wheel": (7, 7, 1), "crest": (1, 1, 1), "fortune": (1, 1, 4)}
TABLES = {"roulette", "blackjack", "poker", "slots", "slots_gold", "wheel"}
DIR = {"south": (0, 1), "north": (0, -1), "east": (1, 0), "west": (-1, 0)}
RIGHT = {"south": (1, 0), "east": (0, -1), "north": (-1, 0), "west": (0, 1)}
YAW = {"south": 0, "west": 90, "north": 180, "east": -90}

cells, clerks = {}, []
q = lambda s: s if ":" in s else "minecraft:" + s
WHITE, BRICK, PILLAR, GOLD, WINE, NIGHT, DARK, BLACK = "smooth_quartz", "quartz_bricks", "quartz_pillar", "gold_block", "crimson_planks", "polished_blackstone_bricks", "dark_oak_planks", "polished_blackstone"


def put(x, y, z, s):
    cells[x, y, z] = q(s)


def fill(x0, y0, z0, x1, y1, z1, s):
    for x in range(min(x0, x1), max(x0, x1) + 1):
        for y in range(min(y0, y1), max(y0, y1) + 1):
            for z in range(min(z0, z1), max(z0, z1) + 1): put(x, y, z, s(x, y, z) if callable(s) else s)


def clear(x0, y0, z0, x1, y1, z1):
    for x in range(min(x0, x1), max(x0, x1) + 1):
        for y in range(y0, y1 + 1):
            for z in range(min(z0, z1), max(z0, z1) + 1):
                if y < 0: put(x, y, z, "air")
                else: cells.pop((x, y, z), None)


def stairs(x, y, z, facing, kind="quartz", half="bottom"):
    put(x, y, z, f"{kind}_stairs[facing={facing},half={half}]")


def piece(name, x, y, z, facing="south", section=None, dealer=False):
    """Kus kasína; (x, z) je bunka s modelom, časti idú doprava od krupiéra a smerom k hosťom."""
    w, d, h = PIECES[name]
    core, (rx, rz), (fx, fz) = (d - 1) // 2 * w + w // 2, RIGHT[facing], DIR[facing]
    for n in range(w * d * h):
        dx, dz, dy = n % w - core % w, n // w % d - core // w % d, n // (w * d)
        c = (x + rx * dx + fx * dz, y + dy, z + rz * dx + fz * dz)
        if cells.get(c, "minecraft:air") != "minecraft:air" and "carpet" not in cells[c]: raise SystemExit(f"{name} {c}: obsadené ({cells[c]})")
        prop = [f"facing={facing}"] + ([f"part={n}"] if w * d * h > 1 else []) + ([f"section={section or 'hall'}"] if name in TABLES else [])
        put(*c, f"realms_economy:casino_{name}[{','.join(prop)}]")
    if dealer:
        back = 1 + (d - 1) // 2
        clerks.append(f"E {x - fx * back + .5} {y} {z - fz * back + .5} {YAW[facing]} librarian 5")


def checker(a, b, n=2):
    return lambda x, y, z: a if (math.floor(x / n) + math.floor(z / n)) % 2 else b


def _luster():
    """Zlatý luster so sviečkami z banky (tools/art/cb/parts.py): časti voči spodnému stredu."""
    bank, _ = read(DATA / "banka5.txt")
    return {(x, y - 6, z - 3): s for (x, y, z), s in bank.items() if "biz_lamp" in s and abs(x) <= 2 and 1 <= z <= 5 and 6 <= y <= 9}


def chandelier(x, z, top, y):
    """Visí na reťazi zo stropu; y je najnižší rad lustra."""
    for (dx, dy, dz), s in LUSTER.items():
        if cells.get((x + dx, y + dy, z + dz), "minecraft:air") != "minecraft:air": raise SystemExit(f"luster {x} {y} {z}: obsadené {cells[x + dx, y + dy, z + dz]} o {dx} {dy} {dz}")
        put(x + dx, y + dy, z + dz, s)
    for k in range(y + 4, top): put(x, k, z, "iron_chain[axis=y]")


LUSTER = _luster()


# ================================================================ hmota

def shell():
    fill(-17, -1, -23, 17, -1, 17, "stone_bricks")
    fill(-17, 0, -23, 17, 1, 17, lambda x, y, z: BRICK if y == 0 else WHITE)          # podstavec
    fill(-17, FLOOR, -23, 17, FLOOR, 17, WHITE)
    for x in range(-14, 15):                                                          # schodisko pred chrámom
        kind = "red_nether_brick" if abs(x) <= 1 else "quartz"
        for i in range(3):
            fill(x, 0, 18 + i, x, 1 - i, 18 + i, BRICK) if i < 2 else None
            stairs(x, 2 - i, 18 + i, "north", kind)
    for s in (-1, 1): fill(s * 15, 0, 18, s * 17, 1, 18, BRICK)
    # steny: vonku mramor, dnu farba miestnosti
    for y in range(FLOOR + 1, CEIL + 1):
        for x in range(-15, 16):
            for z in (-22, 11): put(x, y, z, WHITE)
        for z in range(-22, 12):
            for x in (-15, 15): put(x, y, z, WHITE)
        inner = lambda x, z: GOLD if y in (UPPER - 1, CEIL - 1) else (DARK if y <= FLOOR + 1 else WINE) if y < UPPER else DARK if y == UPPER + 1 else NIGHT
        for x in range(-14, 15):
            for z in (-21, 10): put(x, y, z, inner(x, z))
        for z in range(-21, 11):
            for x in (-14, 14): put(x, y, z, inner(x, z))
    for z in range(-22, 12, 3):                                                       # polostĺpy po bokoch
        for x in (-16, 16):
            put(x, FLOOR + 1, z, "chiseled_quartz_block")
            for y in range(FLOOR + 2, 12): put(x, y, z, PILLAR + "[axis=y]")
    for x in range(-15, 16, 3):
        put(x, FLOOR + 1, -23, "chiseled_quartz_block")
        for y in range(FLOOR + 2, 12): put(x, y, -23, PILLAR + "[axis=y]")
    # portikus: osem dvojitých stĺpov
    for a in (3, 7, 11, 15):
        for s in (-1, 1):
            xs = (s * a, s * (a + 1))
            for x in xs:
                for z in (16, 17):
                    put(x, 3, z, "chiseled_quartz_block")
                    for y in range(4, 11): put(x, y, z, PILLAR + "[axis=y]")
                    put(x, 11, z, "chiseled_quartz_block")
            for z in (16, 17):
                stairs(min(xs) - 1, 11, z, "east", half="top")
                stairs(max(xs) + 1, 11, z, "west", half="top")
    fill(-17, 12, 12, 17, 12, 17, WHITE)
    for s in (-1, 1): fill(s * 16, 12, -23, s * 17, 12, 17, WHITE)
    fill(-17, 12, -23, 17, 12, -23, WHITE)
    # vlys: vínová a zlatá, nad ním rímsa
    ring = [(x, z) for x in range(-17, 18) for z in range(-23, 18) if abs(x) == 17 or z in (-23, 17)]
    for x, z in ring:
        put(x, 13, z, GOLD if (x if z in (-23, 17) else z) % 3 == 0 else "red_nether_bricks")
        put(x, 14, z, WHITE)
    fill(-16, 13, 12, 16, 14, 16, WHITE)
    for s in (-1, 1): fill(s * 16, 13, -22, s * 16, 14, 11, WHITE)
    for x in range(-18, 19):
        for z in (-24, 18): put(x, 14, z, "quartz_slab[type=top]")
    for z in range(-23, 18):
        for x in (-18, 18): put(x, 14, z, "quartz_slab[type=top]")
    roof()


def roof():
    cx, cz, R = 0, -6, 8
    far = lambda x, z: math.hypot(x - cx, z - cz)
    for x in range(-18, 19):
        t = 18 - abs(x)
        y = 15 + t // 2
        for z in range(-24, 19):
            if far(x, z) < R - .5: continue
            put(x, y, z, "smooth_quartz_slab[type=%s]" % ("bottom" if t % 2 == 0 else "top"))
        for z in (-22, 16):                                                           # štíty
            for k in range(15, y): put(x, k, z, WHITE)
        if t > 2:                                                                     # zlatý lem štítu
            for z in (-23, 17): put(x, y - 1, z, GOLD if t % 2 == 0 else "smooth_quartz")
    for z in range(-24, 19):
        if far(0, z) >= R - .5: put(0, 24, z, "gold_block" if z in (-24, 18) else "smooth_quartz_slab[type=bottom]")
    piece("crest", 0, 18, 17)
    # bubon a zlatá kupola so svetlíkom
    for x in range(-R - 1, R + 2):
        for z in range(cz - R - 1, cz + R + 2):
            d = far(x, z)
            if R - .5 <= d < R + .5:
                for y in range(CEIL, 24): put(x, y, z, WHITE if y < 23 else GOLD)
                a = round(math.degrees(math.atan2(z - cz, x))) % 45
                if a in range(18, 28):
                    for y in (20, 21): put(x, y, z, "orange_stained_glass")
            for y in range(24, 24 + R + 1):
                e = math.sqrt(d * d + (y - 23.5) ** 2 * 1.05)
                if R - .55 <= e < R + .5:
                    rib = round(math.degrees(math.atan2(z - cz, x))) % 45
                    put(x, y, z, "raw_gold_block" if min(rib, 45 - rib) * d < 32 and d > 1.6 else GOLD)
    top = max(y for (x, y, z) in cells if x == 0 and z == cz)
    put(0, top + 1, cz, GOLD)
    put(0, top + 2, cz, "lightning_rod[facing=up]")
    # strop: kazety z tmavého duba, nad stredom sály otvorená kupola
    for x in range(-13, 14):
        for z in range(-20, 10):
            if far(x, z) < R - .5: continue
            if (x, CEIL, z) not in cells: put(x, CEIL, z, GOLD if x % 4 == 0 and z % 4 == 0 else DARK if x % 4 == 0 or z % 4 == 0 else "black_concrete")


# ================================================================ priečelie

def front():
    clear(-1, 3, 10, 1, 8, 11)
    for x in (-1, 0, 1):
        for y in (3, 4): put(x, y, 11, f"dark_oak_door[facing=north,half={'upper' if y == 4 else 'lower'},hinge={'left' if x < 0 else 'right'},open=false]")
        for y in range(5, 8): put(x, y, 11, "orange_stained_glass_pane")
        put(x, 8, 11, GOLD)
    for s in (-1, 1):
        for y in range(3, 9):
            put(s * 2, y, 11, "chiseled_quartz_block" if y in (3, 8) else GOLD if y == 5 else PILLAR + "[axis=y]")
        stairs(s, 7, 10, "east" if s > 0 else "west", "dark_oak", "top")
        for a in (5, 9, 13):                                                          # vysoké teplé okná medzi stĺpmi
            for x in (s * a, s * (a + 1)):
                if abs(x) > 13: continue
                for lo, hi in ((5, 7), (UPPER + 2, 13)):
                    clear(x, lo, 10, x, hi, 11)
                    for y in range(lo, hi + 1): put(x, y, 11, "orange_stained_glass_pane")
    fill(-1, 3, 12, 1, 3, 17, "red_carpet")
    # sochy Fortúny na podstavcoch a svetlá pri schodoch
    for s in (-1, 1):
        x = s * 19
        fill(x - 1, 0, 17, x + 1, 0, 19, "chiseled_quartz_block")
        fill(x - 1, 1, 17, x + 1, 2, 19, BRICK)
        fill(x - 1, 3, 17, x + 1, 3, 19, "smooth_quartz_slab[type=bottom]")
        put(x, 3, 18, GOLD)
        piece("fortune", x, 4, 18)
        for z in (20, 22):
            x = s * (3 if z == 22 else 15)
            fill(x, 0, z, x, 1, z, PILLAR + "[axis=y]") if z == 22 or (x, 0, z) not in cells else None
            put(x, 2 if z == 22 else 1, z, GOLD)
            put(x, 3 if z == 22 else 2, z, "lantern[hanging=false]")
    for s in (-1, 1):                                                                 # vínové zástavy v portiku
        for x in (s * 6, s * 10): put(x, 10, 12, "red_wall_banner[facing=south]")
        for x in (s * 5, s * 9, s * 13): put(x, 11, 15, "lantern[hanging=true]")
    put(0, 11, 14, "lantern[hanging=true]")


# ================================================================ prízemie: recepcia a spoločná sála

def ground():
    fill(-13, FLOOR, 5, 13, FLOOR, 10, checker("red_nether_bricks", WHITE))
    fill(-13, FLOOR, -20, 13, FLOOR, 4, checker(BLACK, WHITE))
    fill(-13, UPPER, -20, 13, UPPER, 9, checker("red_nether_bricks", WHITE))          # poschodie: vínová a biela
    clear(-7, UPPER, -12, 7, UPPER, 3)                                                # sála je cez dve poschodia
    # stena medzi recepciou a sálou s oblúkom
    for x in range(-13, 14):
        for y in range(3, UPPER):
            if abs(x) <= 3 and y < 8 and not (abs(x) == 3 and y == 7): continue
            put(x, y, 4, GOLD if y == 8 else WHITE if abs(x) in (3, 4) else DARK if y == 3 else WINE)
    for s in (-1, 1):
        stairs(s * 3, 7, 4, "east" if s > 0 else "west", half="top")
        fill(s * 4, 3, 4, s * 4, 7, 4, PILLAR + "[axis=y]")
    # recepcia: pult vľavo, za ním regál záloh; vpravo schody hore
    piece("desk", -8, 3, 7)
    clerks.append("E -8.5 3 6.5 0 librarian 5")
    clerks.append("E -6.5 3 6.5 0 librarian 4")
    for x in range(-12, -4):
        for y in range(4, 8):
            put(x, y, 4, DARK if x in (-12, -9, -8, -5) else "chiseled_bookshelf[facing=south,slot_0_occupied=true,slot_2_occupied=true,slot_4_occupied=true]" if (x + y) % 3 else GOLD if y % 2 else "amethyst_block")
    for x in (-11, -5):
        put(x, 3, 9, "gold_block")
        put(x, 4, 9, "candle[candles=3,lit=true]")
    for i in range(7):
        x = 5 + i
        for z in (5, 6, 7):
            if i: fill(x, 3, z, x, 2 + i, z, DARK)
            clear(x, 4 + i, z, x, UPPER + 2, z)
            stairs(x, 3 + i, z, "east", "dark_oak")
        put(x, 3 + i, 8, GOLD if i == 0 else DARK)
        if i: fill(x, 3, 8, x, 2 + i, 8, DARK if i > 1 else DARK)
        if i < 5: put(x, 4 + i, 8, "pale_oak_fence")
    clear(5, UPPER, 5, 10, UPPER, 7)
    fill(5, UPPER, 8, 10, UPPER, 8, GOLD)
    # stĺpy s oblúkmi pod galériami
    for s in (-1, 1):
        x = s * 8
        for z in range(-16, 4, 4):
            put(x, 3, z, "chiseled_quartz_block")
            for y in range(4, 8): put(x, y, z, PILLAR + "[axis=y]")
            put(x, 8, z, "chiseled_quartz_block")
            for dz, f in ((-1, "south"), (1, "north")):
                if z + dz < 4: stairs(x, 8, z + dz, f, half="top")
        for z in range(-16, 4):
            if (x, 8, z) not in cells: put(x, 8, z, "smooth_quartz_slab[type=top]")
            put(x, UPPER, z, GOLD)
    for x in range(-7, 8): put(x, UPPER, -13, GOLD); put(x, UPPER, 4, GOLD)
    # zadná stena s bránou
    for x in range(-13, 14):
        for y in range(3, UPPER):
            if abs(x) <= 2 and y <= 7: continue
            put(x, y, -17, GOLD if y == 8 or abs(x) == 3 else DARK if y == 3 else WINE)
    fill(-1, 3, -16, 1, 3, 9, "red_carpet")
    piece("gate", 0, 3, -17)
    # stoly: krupiér stojí chrbtom k bráne, hostia prichádzajú od dverí
    piece("roulette", -5, 3, -1, dealer=True)
    piece("blackjack", 5, 3, -1, dealer=True)
    piece("blackjack", -5, 3, -6, dealer=True)
    piece("roulette", 5, 3, -6, dealer=True)
    piece("poker", -5, 3, -11, dealer=True)
    piece("poker", 5, 3, -11, dealer=True)
    for x, z in ((5, 1), (-5, -4)):
        for dx in (-1, 1): piece("stool", x + dx, 3, z)
    # automaty pod galériami
    for s, f in ((-1, "east"), (1, "west")):
        for i, z in enumerate(range(-15, 3, 2)):
            piece("slots_gold" if i % 4 == 2 else "slots", s * 13, 3, z, f)
            if i % 2: piece("stool", s * 12, 3, z, f)
            if z + 1 < 3: put(s * 13, 3, z + 1, DARK); put(s * 13, 4, z + 1, "candle[candles=2,lit=true]" if i % 2 else "red_candle[candles=3,lit=true]")
        for z in (-14, -10, -6, -2, 2): put(s * 10, 8, z, "lantern[hanging=true]")
    for x in (-10, -3, 3): put(x, 8, 8, "lantern[hanging=true]")
    chandelier(0, -6, 31, 13)
    for x, z in ((-5, 1), (5, 1), (-5, -12), (5, -12)): chandelier(x, z, CEIL, 12)


# ================================================================ poschodie: VIP galéria a súkromný salón

def upper():
    y = UPPER + 1
    rail = lambda x, z: put(x, y, z, "pale_oak_fence")
    for z in range(-12, 4):
        for x in (-8,): rail(x, z)
    for x in range(-7, 8): rail(x, -13); rail(x, 4)
    for x in (-8, 8):
        for z in range(-16, 4, 4):
            for k in range(y, CEIL): put(x, k, z, PILLAR + "[axis=y]" if y < k < CEIL - 1 else "chiseled_quartz_block")
    for x in range(4, 11): rail(x, 8)
    for z in (5, 6, 7): rail(4, z)
    # fialové závesy a okná po bokoch
    for s in (-1, 1):
        for z in (-15, -9, -3, 2):
            for w in (z, z + 1):
                if w > 3: continue
                clear(s * 14, 12, w, s * 15, 14, w)
                for k in range(12, 15): put(s * 15, k, w, "orange_stained_glass_pane")
            for w in (z - 1, z + 2):
                if w < 4: fill(s * 14, 11, w, s * 14, 14, w, "nether_wart_block")
    # VIP: stoly pozdĺž galérie, bar v prednom salóniku
    piece("roulette", -12, y, -1, "east", "vip", dealer=True)
    piece("blackjack", -12, y, -7, "east", "vip", dealer=True)
    piece("poker", -11, y, -13, "east", "vip", dealer=True)
    for z in (-8, -6): piece("stool", -10, y, z, "east")
    for z in (-4, -10):
        put(-13, y, z, DARK); put(-13, y + 1, z, "candle[candles=4,lit=true]")
    for x in range(-12, -5): put(x, y, 7, "dark_oak_slab[type=top]" if x % 3 else GOLD)
    for x in (-11, -9, -7): put(x, y + 1, 7, "brewing_stand[has_bottle_0=true,has_bottle_1=true,has_bottle_2=true]" if x == -9 else "candle[candles=3,lit=true]")
    for x in (-12, -10, -8, -6): piece("stool", x, y, 8)
    clerks.append(f"E -8.5 {y} 6.5 0 librarian 5")
    for s in (-1, 1):                                                                 # zadný salónik
        stairs(s * 5, y, -19, "north", "crimson"); stairs(s * 6, y, -19, "north", "crimson"); stairs(s * 4, y, -19, "north", "crimson")
        put(s * 9, y, -19, GOLD); put(s * 9, y + 1, -19, "candle[candles=4,lit=true]")
    fill(-3, UPPER + 1, -20, 3, CEIL - 1, -20, lambda x, k, z: GOLD if abs(x) == 3 or k in (UPPER + 1, CEIL - 1) else BLACK)
    piece("crest", 0, 13, -19)
    # súkromný salón: východná galéria za stenou
    for z in range(-16, 4):
        for k in range(y, CEIL):
            if (8, k, z) in cells and "pillar" in cells[8, k, z]: continue
            put(8, k, z, GOLD if k == CEIL - 1 else DARK if k == y else "red_stained_glass_pane" if k in (y + 1, y + 2, y + 3) else NIGHT)
    for z in (-17, 4):
        for x in range(8, 14):
            for k in range(y, CEIL): put(x, k, z, GOLD if k in (CEIL - 1, y + 3) else DARK if k == y else NIGHT)
    clear(11, y, 4, 11, y + 1, 4)
    for k in (0, 1): put(11, y + k, 4, f"dark_oak_door[facing=north,half={'upper' if k else 'lower'},hinge=left,open=false]")
    piece("poker", 11, y, -2, "west", "salon", dealer=True)
    piece("blackjack", 12, y, -8, "west", "salon", dealer=True)
    piece("roulette", 12, y, -13, "west", "salon", dealer=True)
    for z in (-9, -7): piece("stool", 10, y, z, "west")
    for x, z in ((-11, -4), (-11, -11), (11, -5), (11, -11), (-9, 7), (0, 7), (-5, -17), (5, -17)):
        chandelier(x, z, CEIL, CEIL - 4)


# ================================================================ suterén: ALL IN

def cellar():
    y = CELLAR + 1
    fill(-15, CELLAR, -22, 15, -2, 6, NIGHT)
    clear(-13, y, -20, 13, 0, 4)
    fill(-13, 0, -20, 13, 0, 4, "black_concrete")
    fill(-13, 1, -20, 13, 1, 4, BLACK)
    fill(-13, CELLAR, -20, 13, CELLAR, 4, checker("purple_concrete", BLACK, 2))
    fill(-14, -1, -21, 14, -1, 5, lambda x, k, z: GOLD if abs(x) == 14 or z in (-21, 5) else "air")
    # dve schodiská za bránou
    clear(-13, 0, -20, 13, 8, -18)
    fill(-3, CELLAR, -20, 3, FLOOR, -18, BLACK)
    for s in (-1, 1):
        for i in range(9):
            x, k = s * (4 + i), FLOOR - i
            for z in (-20, -19, -18):
                fill(x, CELLAR, z, x, k - 1, z, BLACK)
                stairs(x, k, z, "west" if s > 0 else "east", "polished_blackstone")
        fill(s * 13, CELLAR, -20, s * 13, CELLAR, -18, BLACK)
    for x in range(-12, 13):                                                          # stena medzi schodmi a sálou
        for k in range(y, 3): put(x, k, -17, GOLD if k == -1 else NIGHT)
    for s in (-1, 1): fill(s * 13, 0, -17, s * 13, 2, -17, NIGHT)
    fill(-13, FLOOR, -17, 13, FLOOR, -17, BLACK)
    # tmavé stĺpy so zlatom a fialovým svetlom
    for s in (-1, 1):
        for z in range(-14, 4, 6):
            for k in range(y, 0): put(s * 8, k, z, GOLD if k in (y, -1) else "stripped_crimson_hyphae[axis=y]")
            put(s * 7, y + 3, z, f"wall_torch[facing={'west' if s > 0 else 'east'}]")
        for z in (-14, -8, -2, 4):
            if z < 4: put(s * 13, y + 3, z, f"wall_torch[facing={'west' if s > 0 else 'east'}]")
    piece("wheel", 0, y, -7, section="all_in")
    clerks.append(f"E 0.5 {y} -11.5 0 librarian 5")
    piece("roulette", -11, y, -11, section="all_in", dealer=True)
    piece("blackjack", 11, y, -11, section="all_in", dealer=True)
    piece("poker", -11, y, -4, section="all_in", dealer=True)
    piece("poker", 11, y, -4, section="all_in", dealer=True)
    # trón pre Dare na južnom konci
    fill(-3, y, 2, 3, y, 4, BLACK)
    for x in range(-3, 4): stairs(x, y, 1, "south", "polished_blackstone")
    for x in (-1, 0, 1): put(x, y + 1, 4, GOLD); put(x, y + 2, 4, GOLD if x else "purple_wool"); put(x, y + 3, 4, GOLD if x else "amethyst_block")
    put(0, y + 4, 4, GOLD)
    stairs(0, y + 1, 3, "south", "polished_blackstone")
    for x in (-1, 1): put(x, y + 1, 3, GOLD)
    for x in (-3, 3): put(x, y + 1, 4, "gold_block"); put(x, y + 2, 4, "lantern[hanging=false]")
    for x, z in ((0, -7), (-10, -5), (10, -5)): chandelier(x, z, 0, -4)
    for s in (-1, 1):
        for x, z in ((s * 5, 3), (s * 12, 3)):
            put(x, y, z, GOLD); put(x, y + 1, z, "raw_gold_block" if x % 2 else GOLD)


def glow():
    """Neviditeľné svetlá tam, kam lampáše nedosiahnu; suterén ostáva prítmím."""
    for x in range(-12, 13, 4):
        for z in range(-20, 10, 4):
            for y, l in ((FLOOR + 3, 13), (UPPER + 3, 13), (CELLAR + 4, 9)):
                if cells.get((x, y, z), "minecraft:air") == "minecraft:air" and (y > 0 or z <= 4): put(x, y, z, f"light[level={l}]")


def attic():
    """Uzavreté dutiny pod strechou, kam sa nedá dostať, vyplní kameň (v dutine by sa rodili príšery)."""
    lo, hi = CEIL - 2, max(y for _, y, _ in cells) + 1
    full = {k for k, s in cells.items() if s.split(":")[1].split("[")[0] not in ("air", "light") and k[1] >= lo}
    todo, seen = [(-24, hi, -28)], {(-24, hi, -28)}
    while todo:
        x, y, z = todo.pop()
        for c in ((x + 1, y, z), (x - 1, y, z), (x, y + 1, z), (x, y - 1, z), (x, y, z + 1), (x, y, z - 1)):
            if c in seen or c in full or not (-24 <= c[0] <= 24 and lo <= c[1] <= hi and -28 <= c[2] <= 26): continue
            seen.add(c)
            todo.append(c)
    # Od podlahy miestností hore patrí vzduch izbám, dutiny sú len nad stropom a za štítom.
    rooms = [(x, lo, z) for x in range(-13, 14) for z in range(-20, 10) if (x, lo, z) not in full and (x, lo, z) not in seen]
    seen |= set(rooms)
    while rooms:
        x, y, z = rooms.pop()
        for c in ((x + 1, y, z), (x - 1, y, z), (x, y + 1, z), (x, y - 1, z), (x, y, z + 1), (x, y, z - 1)):
            if c in seen or c in full or c[1] < lo or c[1] > hi: continue
            seen.add(c)
            rooms.append(c)
    holes = [(x, y, z) for x in range(-17, 18) for y in range(lo, hi) for z in range(-23, 18) if (x, y, z) not in seen and (x, y, z) not in full]
    for c in holes: put(*c, WHITE)
    print("dutiny:", len(holes))


def main():
    shell()
    front()
    ground()
    upper()
    cellar()
    glow()
    attic()
    lines = clerks + ["S -4.0000 12.1500 18.0000 5.0000 12.8500 18.0600 s"]
    write(DATA / f"{ID}.txt", cells, lines)
    xs, ys, zs = zip(*cells)
    index = DATA / "stavby.txt"
    old = [l for l in index.read_text().splitlines() if l.split()[0] != ID]
    parts = "casino_roulette:5,casino_blackjack:5,casino_poker:6,casino_slots:18,casino_desk:1"
    index.write_text("\n".join(old + [f"{ID} {KIND} {PRICE} {min(xs)} {min(zs)} {max(xs)} {max(zs)} {min(ys)} {max(ys)} {parts}"]) + "\n")
    print(ID, len(cells), "blokov", min(xs), max(xs), min(ys), max(ys), min(zs), max(zs), "zamestnancov", len(clerks))


if __name__ == "__main__": main()
