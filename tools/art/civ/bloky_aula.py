"""Nábytok a plochy univerzitnej auly. Volá ho bloky_oxford.main; kusy patria do toho istého zoznamu blokov oxford.txt.

Predok kusa je na severe modelu. Farba fakulty je na kresle aj na zástave: právo modrá, obchod okrová, politika fialová, medicína karmínová, teológia čierna.
"""
import math, random
FAK = {"pravo": ("2f4f9a", "Právo", "Law"), "obchod": ("b5782a", "Obchod", "Commerce"), "politika": ("5f3a96", "Politika", "Politics"), "medicina": ("a02c3a", "Medicína", "Medicine"), "teologia": ("3a3742", "Teológia", "Theology")}
ZNAK = {"pravo": ["......##......", "......##......", ".############.", ".#....##....#.", "###...##...###", "#.#...##...#.#", "#####.##.#####", ".###..##..###.", "......##......", "......##......", "....######....", "...########..."],
        "obchod": ["..............", "....######....", "...##....##...", "..##..##..##..", "..#..#..#..#..", "..#..#.....#..", "..#..#.....#..", "..#..#..#..#..", "..##..##..##..", "...##....##...", "....######....", ".............."],
        "politika": [".############.", "..##########..", "...#.#..#.#...", "...#.#..#.#...", "...#.#..#.#...", "...#.#..#.#...", "...#.#..#.#...", "...#.#..#.#...", "...#.#..#.#...", "..##########..", ".############.", ".############."],
        "medicina": ["..##########..", "..#........#..", "..##########..", "...########...", "....######....", ".....####.....", "......##......", "......##......", "......##......", ".....####.....", "....######....", "...########..."],
        "teologia": ["......##......", "......##......", "....######....", "....######....", "......##......", "......##......", ".####.##.####.", ".#...####...#.", ".#.##.##.##.#.", ".#.##.##.##.#.", ".#....##....#.", ".#####..#####."]}


class Model:
    """Kvádre s látkou; textúra sa mapuje podľa polohy, aby bol všade jeden bod na jeden bod."""
    def __init__(s, tx): s.e, s.t, s.tx = [], {}, tx
    def add(s, x0, y0, z0, x1, y1, z1, mat, rot=None, glow=0, **face):
        F = {}
        for f, (a, w, b, h) in dict(north=(16 - x1, x1 - x0, 16 - y1, y1 - y0), south=(x0, x1 - x0, 16 - y1, y1 - y0), west=(z0, z1 - z0, 16 - y1, y1 - y0), east=(16 - z1, z1 - z0, 16 - y1, y1 - y0), up=(x0, x1 - x0, z0, z1 - z0), down=(x0, x1 - x0, 16 - z1, z1 - z0)).items():
            m = face.get(f, mat)
            if m is None: continue
            full = isinstance(m, tuple); m = m[0] if full else m
            def span(p, n):
                n = min(16, n); p %= 16; p = min(p, 16 - n); return p, p + n
            u, v = span(a, w), span(b, h); s.t[m] = s.tx("oxford_" + m)
            F[f] = {"uv": [0, 0, 16, 16] if full else [round(q, 2) for q in (u[0], v[0], u[1], v[1])], "texture": "#" + m}
        q = {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": F}
        if rot: q["rotation"] = {"angle": rot[1], "axis": rot[0], "origin": list(rot[2])}
        if glow: q["light_emission"] = glow
        s.e.append(q); return s
    def json(s, particle): return {"parent": "minecraft:block/block", "textures": {"particle": s.tx("oxford_" + particle), **s.t}, "elements": s.e,
        "display": {"gui": {"rotation": [25, 215, 0], "translation": [0, -2, 0], "scale": [.5, .5, .5]}, "ground": {"scale": [.25, .25, .25]}, "fixed": {"scale": [.5, .5, .5]}, "thirdperson_righthand": {"rotation": [75, 45, 0], "scale": [.35, .35, .35]}, "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [.35, .35, .35]}}}


def build(ox, save, common):
    T, ramp, tx, model, state, reg, cube, slab = ox.T, ox.ramp, ox.tx, ox.model, ox.state, ox.reg, ox.cube, ox.slab
    P = common | {k: ramp(ox.FAM["oxford"][k]) for k in "strgqad"} | {f: ramp(v[0]) for f, v in FAK.items()} | {"re": ramp("8e2632"), "nv": ramp("3a4c86"), "pp": ramp("ece2cc"), "sk": ramp("d8a882"), "ha": ramp("8f8a92"), "fl": ramp("ffcf70")}
    def tex(n, fn, k=3, pal="w"):
        t = T(pal, k); fn(t); save("oxford_" + n, t, P); return n
    # ---- látky nábytku
    def grain(vert, k0):
        def fn(t):
            for a in range(16):
                k = k0 + (0, 0, 1, 0, 0, -1, 0, 0)[a % 8]
                for b in range(16): t(*((a, b) if vert else (b, a)), k - ((b + a * 5) % 11 == 0 and a % 3 == 0))
        return fn
    tex("m_wood", grain(True, 3)); tex("m_woodh", grain(False, 3)); tex("m_dark", grain(True, 1))
    def edge(t):
        for x in range(16):
            for y in range(16): t(x, y, 5 if y % 4 == 0 else 4 if y % 4 < 3 else 3)
    tex("m_hi", edge)
    def brass(t):
        for x in range(16):
            for y in range(16): t(x, y, 5 if (x + y) % 8 < 2 else 4 if (x + y) % 8 < 5 else 3)
    tex("m_brass", brass, pal="a")
    tex("m_wax", lambda t: [t(x, y, 5 if y < 12 else 4) for x in range(16) for y in range(16)], pal="pp")
    tex("m_flame", lambda t: [t(x, y, 6 if y > 5 else 5) for x in range(16) for y in range(16)], pal="fl")
    tex("m_paper", lambda t: [t(x, y, 2 if y % 3 == 1 and 1 < x % 8 < 7 else 5) for x in range(16) for y in range(16)], pal="pp")
    def vel(t):       # zamat: mäkké svetlo a prešité gombíky
        for x in range(16):
            for y in range(16): t(x, y, 4 if y < 3 or x < 1 else 2 if y > 13 or x > 14 else 3)
        for x, y in ((4, 5), (11, 5), (4, 11), (11, 11)): t(x, y, 1); t(x, y - 1, 4); t(x - 1, y, 2); t(x + 1, y, 2)
    for f in [*FAK, "re"]: tex("m_v_" + f, vel, pal=f)
    def fringe(t):
        for x in range(16):
            for y in range(16): t(x, y, (4 if x % 2 else 2) if y > 12 else 5 if y == 12 else 3 + (x % 5 == 1) - (x % 5 == 4), "a" if y > 11 else "re")
    tex("m_cloth", fringe, pal="re")

    def turned(n, m, kind, stuff, sk, en, more="", particle="m_wood"):
        many = isinstance(m, list)
        for i, q in enumerate(m if many else [m]): model(f"{n}_{i}" if many else n, q.json(particle))
        R = lambda name, y: {"model": tx(name), **({"y": y} if y else {})}
        state(n, {"variants": {f"facing={f}": [R(f"{n}_{i}", y) for i in range(len(m))] if many else R(n, y) for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
        reg(n, kind, stuff, sk, en, n + "_0" if many else None, more)

    # ---- kreslo poslucháča, dekana a rektora
    def seat(v, top=20):
        m = Model(tx)
        for x in (0, 14.5): m.add(x, 0, 2, x + 1.5, 11, 14, "m_wood").add(x - (0 if x else 0), 11, 1, x + 1.5, 12.2, 13.5, "m_hi")
        m.add(1.5, 4, 2.6, 14.5, 6.4, 13, "m_dark").add(1.6, 6.4, 1.6, 14.4, 9.4, 12, v, up=(v,), north=v)
        m.add(1.5, 6, 13, 14.5, top, 14.4, "m_wood").add(2, 9.4, 11, 14, top - .6, 13, v, north=(v,)).add(1, top, 11.2, 15, top + 1.6, 14.8, "m_hi")
        return m
    for f, (_, sk, en) in FAK.items(): turned(f"oxford_seat_{f}", seat("m_v_" + f).add(6, 16, 14.4, 10, 18, 14.8, "m_brass"), "seat", "wood", f"Kreslo auly – {sk}", f"Hall Seat, {en}")
    dean = seat("m_v_re", 27)
    dean.add(2.5, 28.6, 11.8, 13.5, 29.8, 14.2, "m_hi").add(5, 29.8, 12, 11, 31, 14, "m_wood").add(7, 30.4, 12.4, 9, 32, 13.6, "m_brass")
    for x in (.2, 13.8): dean.add(x, 0, 12.4, x + 2, 29, 14.6, "m_wood").add(x + .3, 29, 12.8, x + 1.7, 31.4, 14.2, "m_brass")
    turned("oxford_seat_dean", dean, "seat", "wood", "Dekanské kreslo", "Dean's Chair")
    r = Model(tx)
    r.add(-5, 0, -1, 21, 2, 15, "m_hi").add(-3, 2, 1, 19, 6.5, 13, "m_wood", north=("m_cloth",)).add(-1.5, 6.5, .6, 17.5, 9.6, 12, "m_v_politika", up=("m_v_politika",))
    for x in (-5, 17.6): r.add(x, 2, 0, x + 3.4, 12, 14, "m_wood").add(x - .3, 12, -.6, x + 3.7, 13.6, 13, "m_hi").add(x + .7, 13.6, .2, x + 2.7, 15.6, 2.2, "m_brass").add(x, 12, 11.6, x + 3.4, 28, 15, "m_wood").add(x + .5, 28, 12.2, x + 2.9, 30, 14.4, "m_hi").add(x + 1, 30, 12.8, x + 2.4, 32, 14, "m_brass")
    r.add(-1.6, 6, 13, 17.6, 28, 15, "m_wood").add(-.6, 9.6, 11.4, 16.6, 25, 13, "m_v_politika", north=("m_v_politika",)).add(-1.6, 26, 11.6, 17.6, 28, 15, "m_hi").add(1.5, 28, 12, 14.5, 30, 14.6, "m_wood").add(4.5, 30, 12.2, 11.5, 32, 14.4, "m_brass").add(5, 18.5, 11, 11, 24, 11.5, "m_brass")
    turned("oxford_throne", r, "seat", "wood", "Rektorský trón", "Rector's Throne")

    # ---- predsednícky stôl: susedné kusy tvoria jeden dlhý, zamatový prehoz visí k publiku
    tex("m_panel", lambda t: setattr(t, "g", ox.panel().g)); tabs = []
    for i in range(3):
        m = Model(tx).add(0, 0, 2, 16, 13, 3.6, "m_panel", north=("m_panel",)).add(0, 0, 1.4, 16, 2, 4.2, "m_dark").add(0, 13, 1, 16, 15, 16, "m_woodh", north="m_hi").add(0, 0, 14, 16, 13, 14.6, "m_dark")
        m.add(1, 15, 1, 15, 15.4, 15, "m_v_re").add(1, 7, .4, 15, 15.4, 1, "m_cloth", north=("m_cloth",))
        if i == 0: m.add(3, 15.4, 7, 9, 15.8, 14, "m_paper").add(11, 15.4, 8, 13, 17.4, 10, "m_dark").add(11.7, 17.4, 8.7, 12.3, 21, 9.3, "m_wax", ("z", 22.5, (12, 17, 9)))
        if i == 1: m.add(6, 15.4, 6, 10, 16.2, 10, "m_brass").add(7.2, 16.2, 7.2, 8.8, 21, 8.8, "m_wax").add(7.6, 21, 7.6, 8.4, 22.6, 8.4, "m_flame", glow=15)
        if i == 2: m.add(3, 15.4, 6, 13, 16.6, 13, "m_v_pravo").add(3.4, 16.6, 6.4, 7.9, 17.2, 12.6, "m_paper").add(8.1, 16.6, 6.4, 12.6, 17.2, 12.6, "m_paper")
        tabs.append(m)
    turned("oxford_head_table", tabs, "piece", "wood", "Predsednícky stôl", "High Table", " box=0,0,1,16,15,16")
    # ---- rečnícky pult s erbom
    m = Model(tx).add(1, 0, 2, 15, 2, 14, "m_hi").add(2.5, 2, 3.5, 13.5, 16, 12.5, "m_wood", north=("m_panel",), east=("m_panel",), west=("m_panel",)).add(5, 5, 3, 11, 12, 3.6, "m_v_pravo").add(6, 7, 2.6, 10, 10, 3, "m_brass")
    for x in (1.5, 13): m.add(x, 2, 2.6, x + 1.5, 16, 4.2, "m_hi")
    m.add(.5, 16, 2, 15.5, 17.6, 14.5, "m_hi").add(1, 18, 2.6, 15, 19.2, 14.6, "m_woodh", ("x", -22.5, (8, 18, 8))).add(3, 19.2, 4, 7.9, 19.8, 13, "m_paper", ("x", -22.5, (8, 18, 8))).add(8.1, 19.2, 4, 13, 19.8, 13, "m_paper", ("x", -22.5, (8, 18, 8)))
    turned("oxford_rostrum", m, "piece", "wood", "Rečnícky pult", "Rostrum", " box=1,0,2,15,19,14")
    # ---- zábradlie balkóna
    m = Model(tx).add(0, 0, 5.5, 16, 2, 10.5, "m_woodh").add(0, 13, 5, 16, 16, 11, "m_hi", up="m_woodh")
    for x in (1.2, 6.5, 11.8): m.add(x, 2, 6.7, x + 2.6, 4, 9.3, "m_hi").add(x + .6, 4, 7.3, x + 2, 13, 8.7, "m_wood").add(x, 5.5, 6.7, x + 2.6, 9, 9.3, "m_wood").add(x + .1, 11.6, 6.8, x + 2.5, 13, 9.2, "m_hi")
    turned("oxford_balustrade", m, "piece", "wood", "Zábradlie balkóna", "Gallery Balustrade", " box=0,0,5,16,16,11")
    # ---- zástava fakulty, tri bloky vysoká
    for f, (_, sk, en) in FAK.items():
        t = T(f, 3, 32, 48)
        for x in range(32):
            for y in range(48):
                low = 47 - abs(x - 15.5) * .8; t(x, y, 3 + (x % 11 in (3, 4)) - (x % 11 == 9))
                if x in (2, 3, 28, 29) or y in (3, 4) or low - 4 < y <= low - 2: t(x, y, 5 if x in (2, 28) or y == 3 else 4, "a")
                if y > low: t(x, y, None)
        for y in range(24):
            for x in range(28):
                if ZNAK[f][y // 2][x // 2] == "#": t(x + 2, y + 11, 5 if y < 12 else 4, "a"); t(x + 3, y + 12, 1) if t.g[y + 12][x + 3][0] != "a" else None
        q = f"m_z_{f}"; save("oxford_" + q, t, P)
        m = Model(tx).add(-9, 29.4, 13, 8, 31, 14.6, "m_brass").add(8, 29.4, 13, 25, 31, 14.6, "m_brass").add(-10, 29, 12.6, -8.6, 31.4, 15, "m_hi").add(24.6, 29, 12.6, 26, 31.4, 15, "m_hi")
        m.add(-8, -16, 13.6, 24, 30, 14, q, north=(q,), south=(q,), east=None, west=None, up=None, down=None)
        turned(f"oxford_banner_{f}", m, "piece", "wood", f"Zástava fakulty – {sk}", f"Faculty Banner, {en}", " box=0,0,13,16,16,16 open=1")
    # ---- svetlo
    def candle(m, x, y, z, rot=None): m.add(x - 1.2, y, z - 1.2, x + 1.2, y + 1, z + 1.2, "m_brass", rot).add(x - .7, y + 1, z - .7, x + .7, y + 5, z + .7, "m_wax", rot).add(x - .45, y + 5, z - .45, x + .45, y + 6.8, z + .45, "m_flame", rot, 15)
    m = Model(tx).add(7.2, -5, 7.2, 8.8, 16, 8.8, "m_brass").add(6, -7, 6, 10, -4, 10, "m_brass").add(6.4, 7, 6.4, 9.6, 9, 9.6, "m_brass").add(7.4, -8.6, 7.4, 8.6, -7, 8.6, "m_brass")
    for R, y, L in ((17, -4, 7.2), (9.5, 5, 4.1)):
        for rot in (None, ("y", 45, (8, 8, 8))):
            for a, b in ((0, -1), (0, 1), (-1, 0), (1, 0)):
                if a == 0: m.add(8 - L, y, 8 + b * R - .7, 8 + L, y + 1.4, 8 + b * R + .7, "m_brass", rot); candle(m, 8, y + 1.4, 8 + b * R, rot)
                else: m.add(8 + a * R - .7, y, 8 - L, 8 + a * R + .7, y + 1.4, 8 + L, "m_brass", rot); candle(m, 8 + a * R, y + 1.4, 8, rot)
            if not rot: m.add(8 - R, y + .2, 7.5, 8 + R, y + 1, 8.5, "m_brass").add(7.5, y + .2, 8 - R, 8.5, y + 1, 8 + R, "m_brass")
    turned("oxford_chandelier", m, "piece", "stone", "Luster auly", "Hall Chandelier", " light=15 box=4,0,4,12,16,12 open=1", "m_brass")
    m = Model(tx)
    for y in (0, 8): m.add(6.8, y + .5, 7.6, 9.2, y + 5, 8.4, "m_brass").add(7.6, y + 4, 6.8, 8.4, y + 8.6, 9.2, "m_brass")
    turned("oxford_chain", m, "piece", "stone", "Mosadzná reťaz", "Brass Chain", " box=6,0,6,10,16,10 open=1", "m_brass")
    m = Model(tx).add(6, 2, 14.4, 10, 12, 16, "m_hi").add(7.2, 4, 11, 8.8, 5.6, 14.4, "m_brass").add(3, 5, 10.2, 13, 6.4, 11.8, "m_brass"); candle(m, 4, 6.4, 11); candle(m, 12, 6.4, 11)
    turned("oxford_sconce", m, "piece", "stone", "Nástenný svietnik", "Wall Sconce", " light=13 box=3,2,10,13,14,16 open=1", "m_brass")
    # ---- portréty rektorov
    ports = []
    for i, (robe, hair) in enumerate((("pravo", "ha"), ("medicina", "w"), ("politika", "pp"), ("teologia", "ha"))):
        def face(t, robe=robe, hair=hair, i=i):
            for x in range(16):
                for y in range(16): t(x, y, 1 + (math.hypot(x - 6, y - 5) < 7), "d")
            t.rect(3, 11, 12, 15, 3, robe); t.rect(4, 10, 11, 10, 4, robe); t.rect(2, 13, 2, 15, 2, robe); t.rect(13, 13, 13, 15, 1, robe); t.rect(7, 10, 8, 13, 5, "pp"); t.rect(5, 12, 5, 15, 4, "a"); t.rect(10, 12, 10, 15, 3, "a")
            t.rect(5, 3, 10, 9, 4, "sk"); t.rect(10, 4, 10, 9, 2, "sk"); t.rect(5, 2, 10, 3, 3, hair); t.rect(4, 3, 4, 6, 2, hair); t.rect(11, 3, 11, 6, 1, hair); t(6, 6, 0, "d"); t(9, 6, 0, "d"); t(7, 7, 2, "sk"); t(7, 8, 1, "re"); t(8, 8, 1, "re")
            if i % 2 == 0: t.rect(5, 8, 10, 10, 3, hair); t(7, 8, 1, "re"); t(8, 8, 1, "re")
            if i != 2: t.rect(3, 1, 12, 1, 3, robe); t.rect(5, 0, 10, 0, 2, robe); t.rect(5, 2, 10, 2, 1, robe)
        n = f"m_port_{i}"; tex(n, face, pal="d")
        ports.append(Model(tx).add(0, 0, 14.6, 16, 16, 15.4, "m_dark", north=(n,)).add(-1, 15, 13.8, 17, 17, 16, "m_brass").add(-1, -1, 13.8, 17, 1, 16, "m_brass").add(-1, 1, 13.8, 1, 15, 16, "m_brass").add(15, 1, 13.8, 17, 15, 16, "m_brass").add(5, -2.4, 14.4, 11, -1, 16, "m_brass"))
    turned("oxford_portrait", ports, "piece", "wood", "Portrét rektora", "Rector's Portrait", " box=0,0,13,16,16,16 open=1", "m_brass")

    # ---- podlaha a strop
    def parquet(t):
        for x in range(16):
            for y in range(16):
                i, j = x // 4, y // 4; q = (i - j) % 4; h = q < 2
                a, b = ((x % 4 + 4 * q, y % 4) if h else (y % 4 + 4 * (3 - q), x % 4))
                t(x, y, (4 if h else 3) - (b == 3 or a == 7))
    tex("parquet", parquet, pal="b4"); cube("oxford_parquet", "Parkety auly", "Hall Parquet", "wood")
    def runner(t):
        for x in range(16):
            for y in range(16): t(x, y, 3 + ((x + y) % 8 == 0 and (x - y) % 8 == 0))
    tex("runner", runner, pal="re")
    model("oxford_runner", {"parent": "minecraft:block/cube_bottom_top", "textures": {"top": tx("oxford_runner"), "side": tx("oxford_planks"), "bottom": tx("oxford_planks")}}); state("oxford_runner", {"variants": {"": {"model": tx("oxford_runner")}}}); reg("oxford_runner", "cube", "wood", "Zamatový beh", "Velvet Runner")
    def side(t): runner(t); [t(x, y, (4, 2, 3, 5)[x] if x < 4 else 0, "re" if x in (1, 2) else "a") for x in range(4) for y in range(16)]
    tex("runner_edge", side, pal="re"); m = Model(tx).add(0, 0, 0, 16, 16, 16, "planks", up="runner_edge")
    for q in m.e[0]["faces"]: m.e[0]["faces"][q]["cullface"] = q
    turned("oxford_runner_edge", m, "facing", "wood", "Zamatový beh – okraj", "Velvet Runner Edge", particle="runner")
    def field(t): slab(t, 0, 0, 15, 15, 2, "nv"); [t(i, 0, 2, "nv") or t(15, i, 2, "nv") or t(i, 15, 2, "nv") for i in range(16)]
    tex("ceiling", field, pal="nv"); cube("oxford_ceiling", "Maľovaný strop", "Painted Ceiling", "wood")
    def rosette(t):
        field(t)
        for x in range(16):
            for y in range(16):
                a, b = x - 7.5, y - 7.5; d = math.hypot(a, b); w = abs((math.degrees(math.atan2(b, a)) % 45) - 22.5) / 22.5
                if d < 3 + 4 * w: t(x, y, 5 if a + b < 0 else 3, "a")
                if d < 2: t(x, y, 2 if d > 1 else 6, "a")
    tex("rosette", rosette, pal="nv"); cube("oxford_rosette", "Stropná rozeta", "Ceiling Rosette", "wood")
    return P
