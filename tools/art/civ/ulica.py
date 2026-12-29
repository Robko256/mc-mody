#!/usr/bin/env python3
"""Vzorová ulica nového mesta z vlastných blokov `korun_*` (bloky_korun.py). Dom sa kreslí čelom na juh a potom sa otočí.

Použitie: python3 tools/art/civ/ulica.py <plan.txt>   (riadky P/B; stred ulice x = 0, južný koniec z = 0, zem y = −1)
"""
import sys
K = "realms_civilization:korun_"; M = "minecraft:"; C = "realms_civilization:"
TURN = {"S": 0, "W": 1, "N": 2, "E": 3}; RING = ["south", "west", "north", "east"]


class Plan:
    def __init__(s): s.b = {}

    def out(s, path):
        pal, lines, rows = {}, [], sorted(s.b.items(), key=lambda i: (i[0][1], i[0][2], i[0][0]))
        for _, st in rows:
            if st not in pal: pal[st] = len(pal); lines.append("P " + st)
        i = 0
        while i < len(rows):
            (x, y, z), st = rows[i]; n = 1
            while i + n < len(rows) and rows[i + n] == ((x + n, y, z), st): n += 1
            lines.append(f"B {x} {y} {z} {n} {pal[st]}"); i += n
        open(path, "w").write("\n".join(lines) + "\n"); print(len(rows), "blokov,", len(pal), "druhov")


class House:
    """Miestne súradnice: x zľava doprava pri pohľade na čelo, z = 0 je čelná stena, dozadu záporné."""
    def __init__(s, plan, x, z, face, w, d): s.p, s.x, s.z, s.t, s.w, s.d = plan, x, z, TURN[face], w, d

    def set(s, x, y, z, name, **st):
        name = name if ":" in name else K + name
        for k, v in list(st.items()):
            if k == "facing": st[k] = RING[(RING.index(v) + s.t) % 4]
            if k == "axis" and v != "y" and s.t % 2: st[k] = {"x": "z", "z": "x"}[v]
        a, b = [(x, z), (-z, x), (-x, -z), (z, -x)][s.t]
        s.p.b[s.x + a, y, s.z + b] = name + ("[" + ",".join(f"{k}={v}" for k, v in sorted(st.items())) + "]" if st else "")

    def fill(s, x0, x1, y0, y1, z0, z1, name, **st):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1): s.set(x, y, z, name, **st)

    def shell(s, y0, y1, name, front=0, **st):
        """Štyri steny; `front` posúva čelo dopredu."""
        w, d = s.w, s.d; s.fill(0, w - 1, y0, y1, front, front, name, **st); s.fill(0, w - 1, y0, y1, 1 - d, 1 - d, name, **st)
        for x in (0, w - 1): s.fill(x, x, y0, y1, 1 - d, front, name, **st)
        s.fill(1, w - 2, y0, y1, 2 - d, front - 1, M + "air")

    def win(s, x, y, h, kind, z=0, face="south", box=False):
        for i in range(h): s.set(x, y + i, z, kind if "shop" in kind else "window_" + kind, facing=face, part=0 if h == 1 else 1 if i == 0 else 3 if i == h - 1 else 2)
        if box: s.set(x, y, z + 1, "flowerbox", facing="south")

    def door(s, x, y, kind, z=0, hinge="left"):
        for h, k in enumerate(("lower", "upper")): s.set(x, y + h, z, "door_" + kind, facing="north", half=k, hinge=hinge, open="false")

    def floor(s, y, front=0, lamp=True):
        s.fill(1, s.w - 2, y, y, 2 - s.d, front - 1, "boards")
        if lamp:
            for z in (-2, -5): s.set(s.w // 2, y - 1, z, M + "lantern", hanging="true")

    # ------------------------------------------------------------ strechy
    def gable_roof(s, y, tile, wall, front=1, steep=False, over=1):
        """Štít do ulice, hrebeň dozadu. `front` = rovina štítu, strecha ju presahuje o blok."""
        x0, x1 = -over, s.w - 1 + over; z0, z1 = -s.d, front + 1; h = y
        while x0 < x1:
            for z in range(z0, z1 + 1):
                for x, f in ((x0, "east"), (x1, "west")):
                    for k, part in enumerate(("steep_low", "steep_high") if steep else ("slope",)): s.set(x, h + k, z, f"{tile}_{part}", facing=f, half="bottom", shape="straight")
            n = 2 if steep else 1
            for k in range(n):
                for x in range(x0 + 1, x1):
                    for z in range(z0 + 1, z1): s.set(x, h + k, z, wall(x, h + k - y, x0, x1) if z in (front, 1 - s.d) else M + "air")
            x0 += 1; x1 -= 1; h += n
        if x0 == x1:
            for z in range(z0, z1 + 1): s.set(x0, h, z, tile + "_slab", type="bottom")
        return h

    def eaves_roof(s, y, tile, wall, front=0, ends=0):
        """Odkvap do ulice: hrebeň rovnobežne s ulicou, v bokoch štíty."""
        z0, z1 = -s.d, front + 1; h = y
        while z0 < z1:
            for x in range(-ends, s.w + ends):
                s.set(x, h, z1, tile + "_slope", facing="north", half="bottom", shape="straight"); s.set(x, h, z0, tile + "_slope", facing="south", half="bottom", shape="straight")
            for z in range(z0 + 1, z1):
                for x in range(0, s.w): s.set(x, h, z, wall if x in (0, s.w - 1) else M + "air")
            z0 += 1; z1 -= 1; h += 1
        if z0 == z1:
            for x in range(-ends, s.w + ends): s.set(x, h, z0, tile + "_slab", type="bottom")
        return h

    def pyramid(s, x0, x1, z0, z1, y, tile, steep=True):
        h = y; parts = ("steep_low", "steep_high") if steep else ("slope",)
        while x0 < x1:
            for k, part in enumerate(parts):
                t = f"{tile}_{part}"; q = lambda x, z, f, sh="straight": s.set(x, h + k, z, t, facing=f, half="bottom", shape=sh)
                for x in range(x0 + 1, x1): q(x, z1, "north"); q(x, z0, "south")
                for z in range(z0 + 1, z1): q(x0, z, "east"); q(x1, z, "west")
                q(x0, z0, "east", "outer_right"); q(x0, z1, "north", "outer_right"); q(x1, z1, "west", "outer_right"); q(x1, z0, "south", "outer_right")
                for x in range(x0 + 1, x1):
                    for z in range(z0 + 1, z1): s.set(x, h + k, z, "boards")
            x0 += 1; x1 -= 1; z0 += 1; z1 -= 1; h += len(parts)
        return h, x0, z0

    def dormer(s, x, y, z, tile, pl):
        """Vikier: biele okno v omietke a malá sedlová strieška."""
        for a in (0, 2): s.set(x + a, y, z, pl); s.fill(x + a, x + a, y + 1, y + 1, z - 1, z, pl)
        s.win(x + 1, y, 2, "white", z); s.set(x + 1, y + 1, z - 1, M + "air")
        s.set(x + 1, y + 3, z - 2, tile + "_slab", type="bottom")
        for c in range(z - 1, z + 2):
            s.set(x - 0, y + 2, c, tile + "_slope", facing="east", half="bottom", shape="straight"); s.set(x + 2, y + 2, c, tile + "_slope", facing="west", half="bottom", shape="straight")
            s.set(x + 1, y + 2, c, "boards" if c <= z else tile + "_slab", **({} if c <= z else {"type": "top"})); s.set(x + 1, y + 3, c, tile + "_slab", type="bottom")

    def chimney(s, x, z, y0, y1):
        s.fill(x, x, y0, y1 - 1, z, z, "brick"); s.set(x, y1, z, "smooth_slab", type="bottom")

    def awning(s, xs, y, col, z=1):
        for x in xs: s.set(x, y, z, "awning_" + col, facing="south")


# ---------------------------------------------------------------- typy domov
def timber(p, x, z, f, w, pl, tile, door, awn, sign, floors=2, d=10, steep=False):
    """Hrazdený dom so štítom do ulice: kamenné prízemie s výkladom, poschodia vysunuté o blok."""
    h = House(p, x, z, f, w, d); F = lambda how: f"frame_{pl}_{how}"
    h.shell(0, 3, "stone"); h.shell(0, 0, "rubble"); h.fill(1, w - 2, 0, 0, 2 - d, -1, M + "air"); h.floor(-1, lamp=False)
    for x0 in (0, w - 1): h.fill(x0, x0, 0, 3, 0, 0, "quoin")
    dx = w - 3; h.door(dx, 0, door); h.set(dx, 2, 0, "window_wood", facing="south", part=0); h.set(dx, -1, 1, "flags")
    for a in range(1, dx - 1): h.win(a, 0, 3, "shopfront")
    h.awning(range(1, dx - 1), 3, awn); h.set(dx - 1, 2, 1, "sign_" + sign, facing="south")
    h.fill(0, w - 1, 3, 3, 0, 0, "carved")
    y = 4
    for n in range(floors):
        fr = 1; h.shell(y, y + 3, f"plaster_{pl}", fr); h.fill(0, w - 1, y, y, fr, fr, "joists"); h.floor(y, fr)
        for a in range(w):
            edge = a in (0, w - 1); m = min(a, w - 1 - a); glass = m in (2, 3) if w > 7 else m == 2
            if w % 2 and w > 9 and a == w // 2: glass = True
            if edge: h.fill(a, a, y + 1, y + 3, fr, fr, "beam", axis="y"); continue
            h.set(a, y + 1, fr, F("cross") if glass and n % 2 == 0 else F("slash" if a < w // 2 else "back") if not glass else F("plain"))
            if glass: h.win(a, y + 2, 2, "wood", fr, box=n == 0)
            else: h.set(a, y + 2, fr, F("plain")); h.set(a, y + 3, fr, F("back" if a < w // 2 else "slash"))
        y += 4
    def wall(a, k, x0, x1):
        if a in (x0 + 1, x1 - 1): return F("slash" if a < w / 2 else "back")
        return F("cross") if k % 3 == 0 else F("plain")
    h.fill(0, w - 1, y, y, 1, 1, "joists"); h.floor(y, 1)
    top = h.gable_roof(y, tile, wall, 1, steep)
    c = w // 2
    for a in ((c,) if w % 2 else (c - 1, c)): h.win(a, y + 1 + steep, 2, "wood", 1)
    h.chimney(1, 3 - d, y, top + 1); return h


def plaster(p, x, z, f, w, pl, tile, door, floors=2, d=10, shutter=None, shop=None, vine=False, awn="blue", sign="coin", base="stone"):
    """Mešťanský dom: omietka, nárožné kvádre, okná s okenicami, rímsa, vikiere."""
    h = House(p, x, z, f, w, d); P = f"plaster_{pl}"; H = 4 + 4 * floors
    h.shell(0, H - 1, P); h.shell(0, 0, "stone"); h.fill(1, w - 2, 0, 0, 2 - d, -1, M + "air"); h.floor(-1, lamp=False)
    for x0 in (0, w - 1): h.fill(x0, x0, 0, H - 1, 0, 0, "quoin")
    c = w - 3 if shop else 2 if w < 10 else w // 2
    if shop:
        h.fill(1, w - 2, 0, 3, 0, 0, "smooth")
        for a in range(1, c - 1): h.win(a, 0, 3, "shopfront")
        h.awning(range(1, c - 1), 3, awn); h.set(c - 1, 2, 1, "sign_" + sign, facing="south")
    else:
        h.fill(1, w - 2, 1, 3, 0, 0, base if base == "stone" else P)
        for a in (c - 1, c + 1): h.fill(a, a, 0, 3, 0, 0, "quoin") if a else 0
        for a in (w - 4, w - 3) if w < 10 else (2, 3, w - 4, w - 3): h.win(a, 1, 2, "stone", box=True)
    h.door(c, 0, door); h.set(c, 2, 0, "window_stone", facing="south", part=0); h.set(c, -1, 1, "flags"); h.set(c, 3, 0, "carved")
    h.fill(0, w - 1, 4, 4, 0, 0, "smooth"); h.floor(4)
    ws = [a for a in range(2, w - 2, 3)] if w % 3 == 2 else [a for a in (2, w - 3)] if w < 9 else [2, w // 2, w - 3]
    for n in range(floors):
        y = 5 + 4 * n
        for a in ws:
            h.win(a, y, 2, "white", box=n == 0)
            if shutter:
                for b in (a - 1, a + 1):
                    if 0 < b < w - 1: h.fill(b, b, y, y + 1, 1, 1, "shutter_" + shutter, facing="south")
        if n < floors - 1: h.floor(y + 3)
    if vine:
        for a, y0, y1 in ((w - 2, 0, 9), (w - 1, 1, 7), (w - 3, 7, 9)):
            for y in range(y0, y1):
                if (a, y) not in ((w - 3, 5),) and (h.x, y) : h.set(a, y, 1, "vine", facing="south")
    h.fill(0, w - 1, H, H, 0, 0, "cornice"); h.fill(0, 0, H, H, 1 - d, -1, P); h.fill(w - 1, w - 1, H, H, 1 - d, -1, P); h.fill(0, w - 1, H, H, 1 - d, 1 - d, P); h.floor(H)
    top = h.eaves_roof(H + 1, tile, P)
    if w >= 8: h.dormer(1, H + 2, 0, tile, P); h.dormer(w - 4, H + 2, 0, tile, P)
    else: h.dormer(w // 2 - 1, H + 2, 0, tile, P)
    h.chimney(w - 2, -d // 2 - 1, H + 3, top + 1); return h


def stepped(p, x, z, f, w, mat, tile, door, floors=2, d=10, awn="red", sign="mug"):
    """Dom so stupňovitým štítom: tehla alebo omietka, oblúkové okná v kameni."""
    h = House(p, x, z, f, w, d); H = 4 + 4 * floors; c = w // 2
    h.shell(0, H, mat); h.shell(0, 0, "stone"); h.fill(1, w - 2, 0, 0, 2 - d, -1, M + "air"); h.floor(-1, lamp=False)
    for x0 in (0, w - 1): h.fill(x0, x0, 0, H, 0, 0, "quoin")
    h.fill(1, w - 2, 0, 3, 0, 0, "smooth"); h.door(1, 0, door); h.set(1, 2, 0, "window_stone", facing="south", part=0)
    for a in range(3, w - 1): h.win(a, 0, 3, "shopfront")
    h.awning(range(3, w - 1), 3, awn); h.set(2, 2, 1, "sign_" + sign, facing="south"); h.fill(0, w - 1, 3, 3, 0, 0, "carved")
    for n in range(floors):
        y = 4 + 4 * n; h.fill(0, w - 1, y, y, 0, 0, "smooth"); h.floor(y)
        for a in range(2, w - 1, 2): h.win(a, y + 1, 3 if n == 0 else 2, "stone")
    h.fill(0, w - 1, H, H, 0, 0, "cornice"); h.floor(H)
    top = h.gable_roof(H + 1, tile, lambda *a: mat, 0, False, 0)
    for a in range(w):         # stupne: dva bloky na výšku, svetlá krycia platňa
        m = min(a, w - 1 - a); t = H + 1 + m + 1 + (m == c); h.fill(a, a, H + 1, t, 0, 0, mat); h.set(a, t + 1, 0, "smooth_slab", type="bottom")
        h.p.b.pop(None, None); h.set(a, H + 1 + m, 1, M + "air")
    h.set(c, H + 2, 0, mat); h.win(c, H + 2, 2, "stone"); h.chimney(1, 3 - d, H + 1, top + 1); return h


def palace(p, x, z, f, w, tile, door, d=11):
    """Kamenný dom s podlúbím: tri oblúky, veľké okná s vitrážou svetla, rímsa a balustráda strechy."""
    h = House(p, x, z, f, w, d); H = 13
    h.shell(0, H - 1, "stone"); h.floor(-1, lamp=False)
    for x0 in (0, w - 1): h.fill(x0, x0, 0, H - 1, 0, 0, "quoin")
    piers = [0, 4, 8, 12][: (w - 1) // 4 + 1]
    h.fill(1, w - 2, 0, 4, 0, 0, M + "air"); h.fill(1, w - 2, 0, 4, -3, -3, "smooth")
    h.fill(0, w - 1, 5, 5, -2, 0, "smooth"); h.fill(0, w - 1, 5, 5, 0, 0, "carved")
    for a in piers: h.fill(a, a, 0, 4, 0, 0, "pillar", axis="y"); h.set(a, 0, 0, "smooth"); h.set(a, 3, 0, "smooth")
    for a, b in zip(piers, piers[1:]):
        h.fill(a + 1, b - 1, 4, 4, 0, 0, "smooth"); h.set(a + 2, 4, 0, "smooth_slab", type="top")
        h.set(a + 1, 4, 0, "stone_slope", facing="west", half="top", shape="straight"); h.set(b - 1, 4, 0, "stone_slope", facing="east", half="top", shape="straight")
        m = a + 2; h.set(m, 4, -1, M + "lantern", hanging="true")
        if b == piers[-1] or a == 0: h.win(m, 1, 2, "stone", -3); h.win(m - 1, 1, 2, "stone", -3); h.win(m + 1, 1, 2, "stone", -3)
        else: h.door(m, 0, door, -3); h.fill(m - 1, m - 1, 0, 2, -3, -3, "quoin"); h.fill(m + 1, m + 1, 0, 2, -3, -3, "quoin"); h.set(m, 2, -3, "crest_4", facing="south")
        h.win(m, 6, 3, "stone", box=True); h.win(m - 1, 6, 3, "stone", box=True); h.win(m + 1, 6, 3, "stone", box=True)
        for q in (m - 1, m + 1): h.win(q, 10, 2, "stone")
    h.fill(0, w - 1, 9, 9, 0, 0, "smooth"); h.floor(5); h.floor(9); h.fill(0, w - 1, H, H, 0, 0, "cornice"); h.floor(H)
    for x0 in (0, w - 1): h.fill(x0, x0, H, H, 1 - d, -1, "stone")
    top = h.eaves_roof(H + 1, tile, "stone"); h.dormer(1, H + 2, 0, tile, "stone"); h.dormer(w - 4, H + 2, 0, tile, "stone"); h.chimney(2, -7, H + 3, top + 1); return h


def tower(p, x, z):
    """Brána s hodinami na konci ulice: prejazd, erb, hodiny, zvonica a strmá strecha."""
    h = House(p, x, z, "S", 11, 9); d = 9
    h.shell(0, 21, "stone")
    for x0 in (0, 10):
        for z0 in (0, 1 - d): h.fill(x0, x0, 0, 21, z0, z0, "quoin")
    h.shell(0, 0, "rubble"); h.fill(1, 9, 0, 0, 2 - d, -1, "stone"); h.fill(1, 9, 1, 6, 2 - d, -1, "stone")
    h.fill(3, 7, 0, 4, 1 - d, 0, M + "air"); h.fill(4, 6, 5, 5, 1 - d, 0, M + "air")
    for z0 in range(1 - d, 1):
        h.set(3, 4, z0, "stone_slope", facing="west", half="top", shape="straight"); h.set(7, 4, z0, "stone_slope", facing="east", half="top", shape="straight")
        h.set(4, 5, z0, "stone_slope", facing="west", half="top", shape="straight"); h.set(6, 5, z0, "stone_slope", facing="east", half="top", shape="straight")
    for a in (2, 8): h.fill(a, a, 0, 5, 0, 0, "smooth")
    h.fill(3, 7, 6, 6, 0, 0, "smooth"); h.fill(0, 10, 7, 7, 0, 0, "carved")
    for z0 in (-2, -6): h.set(5, 5, z0, M + "lantern", hanging="true")
    for a in (1, 9): h.win(a, 9, 2, "stone"); h.win(a, 16, 2, "stone")
    for i in range(9): h.set(4 + i % 3, 10 - i // 3, 0, f"crest_{i}", facing="south"); h.set(4 + i % 3, 16 - i // 3, 0, f"clock_{i}", facing="south", hour="10")
    h.fill(0, 10, 12, 12, 0, 0, "smooth"); h.fill(0, 10, 18, 18, 0, 0, "cornice")
    # Zvonica: na každej strane tri otvory medzi stĺpmi.
    for y in range(19, 23): h.shell(y, y, "smooth")
    for a in (1, 5, 9): pass
    for z0 in (0, 1 - d):
        for a in (2, 3, 4, 6, 7, 8): h.fill(a, a, 19, 21, z0, z0, M + "air")
        for a in (2, 6): h.set(a, 21, z0, "stone_slope", facing="west", half="top", shape="straight"); h.set(a + 2, 21, z0, "stone_slope", facing="east", half="top", shape="straight")
        for a in (2, 3, 4, 6, 7, 8): h.set(a, 19, z0, "smooth_wall", east="low", west="low", up="false")
        h.fill(5, 5, 19, 21, z0, z0, "pillar", axis="y")
    h.fill(1, 9, 18, 18, 2 - d, -1, "boards"); h.set(5, 21, -4, M + "bell", attachment="ceiling", facing="north"); h.set(5, 22, -4, "beam", axis="x"); h.fill(1, 9, 23, 23, 2 - d, -1, "boards")
    h.fill(-1, 11, 23, 23, -d, 1, "cornice"); top, x0, z0 = h.pyramid(-1, 11, -d - 1, 2, 24, "tile_plum")
    return h, top


def street(p):
    L = 56; mid = lambda z: 0
    for z in range(-L - 14, 9):
        for x in range(-22, 23): p.b[x, -1, z] = K + "setts" if abs(x) < 4 else K + "flags"
    for z in range(-L - 14, 9): p.b[0, -1, z] = K + "flags"
    # západ (čelom na východ): z rastie doľava pri pohľade na čelo, preto sa dom kladie od južného rohu na sever
    def west(z, w, fn, dx=0, **k): fn(p, -5 - dx, z, "E", w, **k)
    def east(z, w, fn, dx=0, **k): fn(p, 5 + dx, z - w + 1, "W", w, **k)
    z = 0
    for w, fn, k in ((9, timber, dict(pl="cream", tile="tile", door="wine", awn="red", sign="bread", floors=2)), (8, plaster, dict(pl="blue", tile="tile_plum", door="oak", floors=2, shutter="blue")), (7, stepped, dict(mat="brick", tile="tile", door="blue", sign="mug", awn="gold")),
                     (13, palace, dict(tile="tile", door="oak")), (9, timber, dict(pl="white", tile="tile_plum", door="blue", awn="blue", sign="scissors", floors=2, steep=False)), (10, plaster, dict(pl="rose", tile="tile", door="wine", floors=2, shutter="wine", base="omietka"))):
        west(z, w, fn, dx=int(fn is palace), **k); z -= w
    z = 0
    for w, fn, k in ((8, plaster, dict(pl="ochre", tile="tile", door="blue", floors=2, shutter="wine", shop=True, awn="blue", sign="coin")), (10, timber, dict(pl="white", tile="tile", door="oak", awn="gold", sign="mug", floors=2)), (8, plaster, dict(pl="cream", tile="tile_plum", door="wine", floors=3, shutter="blue", vine=True, base="omietka")),
                     (9, stepped, dict(mat="plaster_rose", tile="tile_plum", door="oak", sign="coin", awn="blue")), (9, timber, dict(pl="ochre", tile="tile", door="wine", awn="red", sign="bread", floors=3)), (12, plaster, dict(pl="white", tile="tile_plum", door="blue", floors=2, shutter="blue"))):
        east(z, w, fn, dx=int(w in (8, 12) and z < -20), **k); z -= w
    tower(p, -5, -L - 1)
    for y in range(0, 9):
        for x in list(range(-14, -5)) + list(range(6, 15)): p.b[x, y, -L - 4] = K + ("rubble" if y == 0 else "stone" if y < 8 else "smooth")
    # drobnosti
    s = p.b
    for x, z in ((-4, -9), (-4, -24), (-4, -37), (-4, -46), (4, -1), (4, -18), (4, -27), (4, -44)):
        for y in range(3): s[x, y, z] = C + "street_post"
        s[x, 3, z] = C + "street_lamp"
    for x, z, f in ((-4, -13, "east"), (5, -20, "west"), (5, -46, "west"), (-4, -52, "east")):
        for q in (0, -1): s[x, 0, z + q] = C + f"street_bench[facing={f}]"
    for x, z in ((-4, -10), (-4, -12), (5, -24), (5, -22), (-4, -50), (5, -50), (5, -48), (-5, -28), (-5, -32)): s[x, 0, z] = C + "street_planter[facing=%s]" % ("east" if x < 0 else "west")
    for x, y, z in ((4, 0, -9), (4, 1, -9), (4, 0, -8), (-4, 0, -17)): s[x, y, z] = M + "barrel[facing=up]"


if __name__ == "__main__":
    p = Plan(); street(p); p.out(sys.argv[1])
