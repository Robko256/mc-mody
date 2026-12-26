#!/usr/bin/env python3
"""Chrám Fortúny (docs/economy/59): kasíno zakladateľa podľa schváleného konceptu. Prízemie recepcia a spoločná sála, poschodie VIP galéria
a súkromný salón, suterén ALL IN za bránou, ktorú otvorí až Dare. Bez zelenej.

Použitie: python3 tools/art/podniky/kasino.py (prepíše plán kasino1 a jeho riadok v zozname stavieb)."""
import math
from dvere import DATA, write

ID, KIND, PRICE = "kasino1", "casino", 40000
FLOOR, UPPER, CELLAR, CEIL = 2, 9, -13, 16          # výšky podláh (stojí sa o 1 vyššie) a stropu
PIECES = {"roulette": (5, 2, 1), "blackjack": (3, 2, 1), "poker": (5, 3, 1), "slots": (1, 1, 2), "slots_gold": (1, 1, 2), "desk": (5, 1, 3), "stool": (1, 1, 1),
          "gate": (5, 1, 5), "wheel": (7, 7, 1), "crest": (1, 1, 1), "fortune": (1, 1, 4),
          "slots_citrus": (1, 1, 2), "slots_grape": (1, 1, 2), "throne": (3, 2, 4), "candelabra": (1, 1, 3), "chips": (1, 1, 1), "shelf": (5, 1, 4), "bar": (5, 1, 1),
          "sofa": (3, 1, 1), "sofa_plum": (3, 1, 1), "sign": (1, 1, 1), "luster": (1, 1, 1), "luster_violet": (1, 1, 1)}
TABLES = {"roulette", "blackjack", "poker", "slots", "slots_citrus", "slots_grape", "slots_gold", "wheel"}
DIR = {"south": (0, 1), "north": (0, -1), "east": (1, 0), "west": (-1, 0)}
RIGHT = {"south": (1, 0), "east": (0, -1), "north": (-1, 0), "west": (0, 1)}
YAW = {"south": 0, "west": 90, "north": 180, "east": -90}

K = "realms_economy:casino_"
cells, clerks, LAMPS, COUNT = {}, [], {}, {}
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
    put(x, y, z, f"{kind if kind.startswith(K) else kind + '_stairs'}[facing={facing},half={half}]")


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
    COUNT[name] = COUNT.get(name, 0) + 1
    if dealer:
        back = 1 + (d - 1) // 2
        clerks.append(f"E {x - fx * back + .5} {y} {z - fz * back + .5} {YAW[facing]} librarian 5")


def checker(a, b, n=2):
    return lambda x, y, z: a if (math.floor(x / n) + math.floor(z / n)) % 2 else b


def deco(name, x, y, z, **prop):
    """Blok sady Chrámu Fortúny (tools/art/kasino/steny.py)."""
    put(x, y, z, f"realms_economy:casino_{name}" + (f"[{','.join(f'{k}={v}' for k, v in prop.items())}]" if prop else ""))


def tiles(a, b, n=2): return checker(K + "tile_" + a, K + "tile_" + b, n)


def chandelier(x, z, y, violet=False):
    """Visí na reťazi, ktorá siaha po najbližší strop; y je rad s ramenami, susedné bunky ostávajú voľné."""
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            for dy in (0, 1):
                if cells.get((x + dx, y + dy, z + dz), "minecraft:air") != "minecraft:air": raise SystemExit(f"luster {x} {y} {z}: obsadené {cells[x + dx, y + dy, z + dz]}")
    piece("luster_violet" if violet else "luster", x, y, z)
    k = y + 1
    while cells.get((x, k, z), "minecraft:air") == "minecraft:air" and k < 40: put(x, k, z, "iron_chain[axis=y]"); k += 1


def wall(cs, y0, y1, colour, face=None, posts=(), sconce=None):
    """Stena miestnosti: obklad, tapeta, rímsa; na súradniciach {@code posts} je pilaster, pri {@code sconce} aj svietnik v tej výške. {@code face} = kam sa stena díva."""
    dark = colour == "plum"
    along = 0 if len({z for _, z in cs}) == 1 and len(cs) > 1 else 1
    for c in cs:
        x, z = c
        post = c[along] in posts
        for y in range(y0, y1 + 1):
            if y == y1: deco("cornice_dark" if dark else "cornice_light", x, y, z)
            elif post: deco(("capital_" if y in (y0, y1 - 1) else "column_") + ("dark" if dark else "wine"), x, y, z)
            else: deco(("panel_" if y == y0 else "damask_") + colour, x, y, z)
        if post and sconce is not None:
            dx, dz = DIR[face]
            LAMPS[x + dx, sconce, z + dz] = f"{K}sconce_{'violet' if dark else 'warm'}[facing={face}]"


def drape(x, y0, y1, z, face, colour):
    """Záves pri stene za ním; {@code face} = kam sa díva."""
    for y in range(y0, y1 + 1): deco("drape_" + colour, x, y, z, facing=face, part="top" if y == y1 else "bottom" if y == y0 else "middle")


def runner(x0, x1, y, z0, z1, colour):
    """Koberec pozdĺž osi z so zlatými krajmi."""
    for z in range(z0, z1 + 1):
        for x in range(x0, x1 + 1):
            if x in (x0, x1): deco("runner_side_" + colour, x, y, z, facing="south" if x == x1 else "north")
            else: deco("runner_" + colour, x, y, z, facing="south")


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
    for lo, hi, colour in ((FLOOR + 1, UPPER - 1, "wine"), (UPPER, CEIL - 1, "plum")):
        wall([(x, -21) for x in range(-14, 15)], lo, hi, colour, "south", posts=(-14, -10, -4, 4, 10, 14), sconce=lo + 3)
        wall([(x, 10) for x in range(-14, 15)], lo, hi, colour, "north", posts=(-12, -8, -4, 0, 4, 8, 12), sconce=lo + 3)
        for x, f in ((-14, "east"), (14, "west")): wall([(x, z) for z in range(-21, 11)], lo, hi, colour, f, posts=(-18, -12, -6, 0, 6), sconce=lo + (4 if lo > 5 else 3))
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
                    put(x, y, z, WHITE if min(rib, 45 - rib) * d < 32 and d > 1.6 else GOLD)
    top = max(y for (x, y, z) in cells if x == 0 and z == cz)
    put(0, top + 1, cz, GOLD)
    put(0, top + 2, cz, "lightning_rod[facing=up]")
    # strop: kazety z tmavého duba, nad stredom sály otvorená kupola
    for x in range(-13, 14):
        for z in range(-20, 10):
            if far(x, z) < R - .5: continue
            if (x, CEIL, z) not in cells: deco("coffer_wood", x, CEIL, z)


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
    runner(-1, 1, 3, 12, 17, "wine")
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
    fill(-13, FLOOR, 5, 13, FLOOR, 10, tiles("wine", "light"))
    fill(-13, FLOOR, -20, 13, FLOOR, 4, tiles("dark", "light"))
    fill(-13, UPPER, -20, 7, UPPER, 9, tiles("light", "plum"))                        # poschodie: krém a fialová, v salóne vínová a čierna
    fill(8, UPPER, -20, 13, UPPER, 9, tiles("wine", "dark"))
    clear(-7, UPPER, -12, 7, UPPER, 3)                                                # sála je cez dve poschodia
    # stena medzi recepciou a sálou s oblúkom
    for s in (-1, 1): wall([(s * x, 4) for x in range(3, 14)], 3, 8, "wine", posts=(s * 3, s * 8, s * 13))
    for x in range(-2, 3): deco("cornice_light", x, 8, 4)
    for s in (-1, 1): stairs(s * 2, 7, 4, "east" if s > 0 else "west", half="top")
    # recepcia: pult vľavo, za ním regál záloh; vpravo schody hore
    piece("desk", -8, 3, 7)
    clerks.append("E -8.5 3 6.5 0 librarian 5")
    clerks.append("E -6.5 3 6.5 0 librarian 4")
    for x in range(-12, -8):
        for y in range(4, 7): put(x, y, 4, "chiseled_bookshelf[facing=south,slot_0_occupied=true,slot_1_occupied=true,slot_2_occupied=true,slot_4_occupied=true,slot_5_occupied=true]")
    for x in range(-7, -3):
        for y in range(4, 7): put(x, y, 4, "chiseled_bookshelf[facing=south,slot_0_occupied=true,slot_2_occupied=true,slot_3_occupied=true,slot_4_occupied=true]")
    piece("sofa", -8, 3, 9, "north")
    for x in (-11, -5): piece("candelabra", x, 3, 9)
    for i in range(7):
        x = 5 + i
        for z in (5, 6, 7):
            if i: fill(x, 3, z, x, 2 + i, z, DARK)
            clear(x, 4 + i, z, x, UPPER + 2, z)
            stairs(x, 3 + i, z, "east", "dark_oak")
        for k in range(3, 4 + i): deco("cornice_light" if k == 3 + i else "panel_wine", x, k, 8)
        if i < 5: deco("rail", x, 4 + i, 8, facing="south")
    clear(5, UPPER, 5, 10, UPPER, 7)
    fill(5, UPPER, 8, 10, UPPER, 8, "realms_economy:casino_cornice_light")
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
            deco("cornice_light", x, UPPER, z)
    for x in range(-7, 8): deco("cornice_light", x, UPPER, -13); deco("cornice_light", x, UPPER, 4)
    # zadná stena s bránou
    for s in (-1, 1): wall([(s * x, -17) for x in range(3, 14)], 3, 8, "wine", "south", posts=(s * 3, s * 7, s * 13), sconce=6)
    for x in range(-2, 3): deco("cornice_light", x, 8, -17)
    runner(-1, 1, 3, -16, 9, "wine")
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
    # automaty pod galériami: štvorice, každý iný, medzi nimi svietnik
    kinds = ["slots", "slots_citrus", "slots_grape", "slots_gold"]
    for s, f in ((-1, "east"), (1, "west")):
        for i, z in enumerate(range(-15, 3)):
            if i % 5 == 4: piece("candelabra", s * 13, 3, z, f); continue
            piece(kinds[(i % 5 + i // 5 * 3 + (s > 0) * 2) % 4], s * 13, 3, z, f)
            piece("stool", s * 12, 3, z, f)
        for z in (-14, -10, -6, -2, 2): put(s * 10, 8, z, "lantern[hanging=true]")
    for x in (-10, -3, 3): put(x, 8, 8, "lantern[hanging=true]")
    for x, z, y in ((0, -6, 12), (-4, -2, 14), (4, -2, 14), (-4, -10, 14), (4, -10, 14)): chandelier(x, z, y)


# ================================================================ poschodie: VIP galéria a súkromný salón

def upper():
    y = UPPER + 1
    rail = lambda x, z: deco("rail", x, y, z, facing="east" if x == -8 or x == 4 and z in (5, 6, 7) else "south")
    for z in range(-12, 4): rail(-8, z)
    for x in range(-7, 8): rail(x, -13); rail(x, 4)
    for x in (-8, 8):
        for z in range(-16, 4, 4):
            for k in range(y, CEIL): put(x, k, z, PILLAR + "[axis=y]" if y < k < CEIL - 1 else "chiseled_quartz_block")
    for x in range(4, 11): rail(x, 8)
    for z in (5, 6, 7): rail(4, z)
    # okná so závesmi po bokoch; kde stojí krupiér, je záves krátky
    for s in (-1, 1):
        for z in (-15, -9, -3, 2):
            for w in (z, z + 1):
                if w > 3: continue
                clear(s * 14, 12, w, s * 15, 14, w)
                for k in range(12, 15): put(s * 15, k, w, "orange_stained_glass_pane")
            for w in (z - 1, z + 2):
                if w < 4: drape(s * 13, 12 if w in (-13, -7, -1, -8, -2) else y, 14, w, "west" if s > 0 else "east", "plum")
    # VIP: stoly pozdĺž galérie, bar v prednom salóniku
    piece("roulette", -12, y, -1, "east", "vip", dealer=True)
    piece("blackjack", -12, y, -7, "east", "vip", dealer=True)
    piece("poker", -11, y, -13, "east", "vip", dealer=True)
    for z in (-8, -6): piece("stool", -10, y, z, "east")
    wall([(x, 4) for x in range(-11, -6)], y, CEIL - 1, "plum", posts=(-11, -7))
    piece("shelf", -9, y, 5)
    piece("bar", -9, y, 7)
    for x in (-11, -9, -7): piece("stool", x, y, 8)
    clerks.append(f"E -8.5 {y} 6.5 0 librarian 5")
    for s in (-1, 1):                                                                 # zadný salónik
        piece("sofa_plum", s * 6, y, -20)
        piece("candelabra", s * 9, y, -20)
        deco(("suit_heart", "suit_spade")[s > 0], s * 2, y + 1, -20); deco(("suit_diamond", "suit_club")[s > 0], s * 2, y + 4, -20)
    for x in range(-3, 4):                                                            # hviezdna stena s erbom nad sálou
        for k in range(y, CEIL):
            if (x, k, -20) not in cells: deco("cornice_dark" if k == CEIL - 1 else "column_dark" if abs(x) == 3 else "panel_plum" if k == y else "coffer_night", x, k, -20)
    piece("crest", 0, 13, -19)
    # súkromný salón: východná galéria za stenou
    wall([(8, z) for z in range(-16, 4) if (8, y, z) not in cells], y, CEIL - 1, "plum")
    for z in (-17, 4): wall([(x, z) for x in range(8, 14)], y, CEIL - 1, "plum", posts=(8, 13))
    for z in (-14, -10, -6, -2, 2):
        for w in (z - 1, z, z + 1): drape(7, y, CEIL - 2, w, "west", "wine") if w < 4 else None
    clear(11, y, 4, 11, y + 1, 4)
    for k in (0, 1): put(11, y + k, 4, f"dark_oak_door[facing=north,half={'upper' if k else 'lower'},hinge=left,open=false]")
    piece("poker", 11, y, -2, "west", "salon", dealer=True)
    piece("blackjack", 12, y, -8, "west", "salon", dealer=True)
    piece("roulette", 12, y, -13, "west", "salon", dealer=True)
    for z in (-9, -7): piece("stool", 10, y, z, "west")
    for x, z in ((-11, -4), (-11, -11), (11, -5), (11, -11), (-9, 8), (0, 7), (-5, -17), (5, -17)): chandelier(x, z, CEIL - 3)


# ================================================================ suterén: ALL IN

def cellar():
    """Vysoká tmavá sála: bar pod schodmi, uprostred obrie koleso, na konci na stupňoch trón pod nápisom ALL IN."""
    y, top = CELLAR + 1, -2
    fill(-15, CELLAR, -22, 15, top, 12, NIGHT)
    clear(-13, y, -16, 13, top, 10)
    fill(-13, CELLAR, -16, 13, CELLAR, 10, tiles("dark", "plum"))
    for x in range(-5, 6):
        for z in range(-9, 2):
            if max(abs(x), abs(z + 4)) == 5: deco("inlay", x, CELLAR, z)
    fill(-14, -1, -21, 14, -1, 11, "realms_economy:casino_coffer_night")
    # Schody za bránou: najprv popri zadnej stene do rohov, potom popri bočných stenách dolu do sály.
    clear(-13, y, -20, 13, 8, -18)
    tile = K + "tile_dark"
    fill(-3, CELLAR, -20, 3, FLOOR, -18, tile)
    wall([(x, -21) for x in range(-13, 14)], -6, 2, "plum", "south", posts=(-13, -9, -4, 4, 9, 13), sconce=0)
    for s in (-1, 1):
        for i in range(8):
            x, k = s * (4 + i), FLOOR - i
            for z in (-20, -19, -18):
                fill(x, CELLAR, z, x, k - 1, z, tile)
                stairs(x, k, z, "west" if s > 0 else "east", K + "stairs_dark")
        fill(s * 12, CELLAR, -20, s * 13, -6, -17, tile)
    wall([(x, -17) for x in range(-13, 14)], y, FLOOR, "plum", "south", posts=(-9, -3, 3, 9), sconce=y + 6)
    for s in (-1, 1):
        clear(s * 12, -5, -17, s * 13, top, -17)
        for j in range(7):
            k, z = -6 - j, -16 + j
            for x in (12, 13):
                fill(s * x, CELLAR, z, s * x, k - 1, z, tile)
                stairs(s * x, k, z, "north", K + "stairs_dark")
            for h in range(y, k + 2): deco("cornice_dark" if h == k + 1 else "panel_plum", s * 11, h, z)
        # bočné steny: pilastre oproti stĺpom, medzi nimi závesy
        side = "west" if s > 0 else "east"
        wall([(s * 14, z) for z in range(-20, 11)], y, top, "plum", side, posts=(-16, -10, -4, 2, 8), sconce=y + 5)
        for z in (-7, -1, 5):
            for w in (z - 1, z, z + 1): drape(s * 13, y, top - 1, w, side, "plum")
        for z in (-10, -4, 2, 8):
            for k in range(y, top + 1): deco("capital_dark" if k in (y, top) else "column_dark", s * 8, k, z)
    # bar na severe
    for x in (-6, 0, 6):
        piece("shelf", x, y, -16)
        piece("bar", x, y, -13)
        for d in (-1, 1): piece("stool", x + d, y, -12)
    clerks.append(f"E 0.5 {y} -13.5 0 librarian 5")
    # hry
    piece("wheel", 0, y, -4, section="all_in")
    clerks.append(f"E 0.5 {y} -7.5 0 librarian 5")
    piece("roulette", -11, y, -5, section="all_in", dealer=True)
    piece("blackjack", 11, y, -5, section="all_in", dealer=True)
    piece("poker", -11, y, 2, section="all_in", dealer=True)
    piece("poker", 11, y, 2, section="all_in", dealer=True)
    # trón pre Dare na južnom konci
    for s in (-1, 1): wall([(s * x, 11) for x in range(1, 14)], y, top, "plum", "north", posts=(s * 3, s * 8, s * 13), sconce=y + 5)
    wall([(0, 11)], y, top, "plum")
    fill(-6, y, 6, 6, y, 10, tile)
    for x in range(-6, 7): stairs(x, y, 5, "south", K + "stairs_dark")
    fill(-3, y + 1, 8, 3, y + 1, 10, tile)
    for x in range(-3, 4): stairs(x, y + 1, 7, "south", K + "stairs_dark")
    for s in (-1, 1):
        for z in range(6, 11): deco("cornice_dark", s * 6, y, z)
        for z in (8, 9, 10): deco("cornice_dark", s * 3, y + 1, z)
    piece("throne", 0, y + 2, 9, "north")
    piece("sign", 0, y + 7, 10, "north")
    for x in (-2, 2): put(x, y + 4, 7, "light[level=15]")                             # na Dareho je vidieť
    for x, n in ((6, "heart"), (4, "spade"), (-4, "diamond"), (-6, "club")): deco("suit_" + n, x, y + 7, 11)
    runner(-1, 1, y, 1, 4, "plum")
    runner(-1, 1, y + 1, 6, 6, "plum")
    for s in (-1, 1):
        for x in (9, 10, 11, 12): drape(s * x, y, top - 1, 10, "north", "plum")
        piece("sofa_plum", s * 11, y, 9, "north")
        piece("candelabra", s * 5, y + 1, 9)
        piece("candelabra", s * 7, y, 5)
        piece("candelabra", s * 7, y, -10)
        piece("chips", s * 4, y + 1, 7, "north")
        piece("chips", s * 5, y + 1, 7, "north")
        piece("chips", s * 2, y + 2, 10, "north")
        piece("chips", s * 9, y, 6, "north")
    for x, z in ((-5, -9), (5, -9), (-5, 1), (5, 1)): chandelier(x, z, -4, True)


def glow():
    """Nástenné svietniky a neviditeľné svetlá tam, kam lampáše nedosiahnu; suterén ostáva prítmím."""
    for (x, y, z), s in LAMPS.items():
        if cells.get((x, y, z), "minecraft:air") == "minecraft:air": put(x, y, z, s)
    for x in range(-12, 13, 4):
        for z in range(-20, 10, 4):
            for y, l in ((FLOOR + 3, 13), (UPPER + 3, 13), (CELLAR + 4, 13), (CELLAR + 8, 11)):
                if cells.get((x, y, z), "minecraft:air") == "minecraft:air": put(x, y, z, f"light[level={l}]")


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
    parts = ",".join(f"casino_{n}:{COUNT[n]}" for n in PIECES if n in TABLES | {"desk", "throne"})
    index.write_text("\n".join(old + [f"{ID} {KIND} {PRICE} {min(xs)} {min(zs)} {max(xs)} {max(zs)} {min(ys)} {max(ys)} {parts}"]) + "\n")
    print(ID, len(cells), "blokov", min(xs), max(xs), min(ys), max(ys), min(zs), max(zs), "zamestnancov", len(clerks))


if __name__ == "__main__": main()
