"""Komerčná banka: nové pobočky a stredne veľké domy."""
from interier import *


def hall(z, x0, x1, y=1, signs=("PREPÁŽKA",), branch=None):
    """Rad prepážok cez sálu pri z (klienti stoja na juhu): dve okienka + skutočná pobočka."""
    n = x1 - x0 + 1
    b = branch if branch is not None else x0 + n // 2
    if b > x0: teller(Frame(x0, y, z), b - x0)
    mod(Frame(b, y, z), "player_bank_branch")
    if b < x1: teller(Frame(b + 1, y, z), x1 - b)
    w = min(80, n * 16 - 4)
    k = len(signs)
    for i, t in enumerate(signs):
        W = min(64, n * 16 // k - 6)
        g = Frame(x0, y, z)
        counter_sign(g.at(int((i + .5) * n / k - W / 32), 0, 0), W, t, 58)


@podnik("Komerčná banka", 1, "Pobočka s vežičkou", "13 × 11", [], "Biely nárožný dom s vežičkou z oxidovanej medi nad vchodom. Dole prepážky a trezor, hore úvery a kancelária vedúceho.")
def banka2():
    theme("green", ("sand", "sand_shade"))
    style(door='dark_oak', sill='dark_oak', trim='smooth_quartz', lintel='smooth_quartz', pillar='polished_deepslate', glass='gray_stained_glass_pane', roof='deepslate_tile')
    X, Z = 6, 5
    ys, top = levels(-X, -Z, X, Z, (4, 4), ("polished_deepslate", "white_concrete"), checker("smooth_quartz", "polished_andesite"), fit=False)
    # osemhranná veža na nároží, vchod v nej
    T = lambda x, z: max(abs(x - 5), abs(z - 4), (abs(x - 5) + abs(z - 4)) * .72)
    for x in range(1, 10):
        for z in range(0, 9):
            d = T(x, z)
            if d <= 3.3:
                for y in range(1, 17):
                    if d > 2.4: put(x, y, z, "waxed_oxidized_cut_copper" if y not in (5, 10, 15) else "smooth_quartz")
                    else: put(x, y, z, "spruce_planks" if y in (5, 10, 15) else AIR)
                put(x, 0, z, "polished_andesite" if d < 2.5 else "polished_deepslate")
    TC = {(x, z) for x in range(1, 10) for z in range(0, 9) if T(x, z) <= 2.4}
    for y in (1, 6): fitout(0, 0, 0, 0, y, y + 3, cells=TC | {(x, z) for x in range(-5, 5) for z in range(-4, 5) if not solid((x, y, z))})
    for y in (1, 6): fill(2, y, 0, 4, y + 2, 2, AIR); fill(1, y, 1, 2, y + 2, 3, AIR)
    f = Frame(0, 0, 0)
    door(Frame(5, 1, 7), 3, 1); atm(Frame(8, 1, 4, "e"))
    for y in (6, 11):
        window(Frame(5, y + 1, 7), 1, 2, hood="arch"); window(Frame(8, y + 1, 4, "e"), 1, 2, hood="arch")
    window(Frame(5, 12, 1, "n"), 1, 2, hood="arch"); window(Frame(2, 12, 4, "w"), 1, 2, hood="arch")
    smooth(16, "copper", oct_sub(5, 4, 3.6, lambda d: 2.4 * d if d > 0 else .5 * d, 1), t=.4)
    finial(Frame(5, 24, 4), 1.1)
    q = sub(-X, -Z, X, Z, "x", 1, 1)
    hole = {(x, z) for x in range(1, 10) for z in range(0, 9) if T(x, z) <= 3.3}
    smooth(top, "slate", q, hole=hole)
    gable_end(Frame(-X, top, -Z, "w"), 11, q, top, "white_concrete"); gable_end(Frame(X, top, Z, "e"), 11, q, top, "white_concrete")
    fs = faces(-X, -Z, X, Z, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    shopfront(s.at(1, 1, 0), 4); sign(s.at(1, 5, 0), 62, "BANKA", 1, -1)
    for i in (1, 4): window(s.at(i, 7, 0), 2, 3 - 1, hood="arch", box=True)
    rows(w, 2, (2, 7), lambda g: window(g, 2, 2)); rows(w, 7, (2, 7), lambda g: window(g, 2, 2))
    rows(e, 7, (7,), lambda g: window(g, 2, 2)); rows(e, 2, (7,), lambda g: window(g, 2, 2)); rows(n, 7, (2, 6, 9), lambda g: window(g, 2, 2))
    window(w.at(5, 13, 0), 1, 2, hood="arch")
    chimney(-4, -3, top + 1, top + 6)
    # vnútro
    hall(-1, -5, 1, signs=("PREPÁŽKA",), branch=-2); fill(2, 1, -1, 2, 2, -1, AIR)
    npc(-3.5, 1, -1.8, 0); npc(.5, 1, -1.8, 0, "cartographer")
    stairs(5, 1, -4, "w", 5)
    ledger_shelf(Frame(-5, 1, -4), 2, 3, 4); safe(Frame(-3, 1, -4), 2, 2); filing(Frame(-5, 1, -2, "e"), 1, 2)
    r = Room(-5, 0, 1, 4, 1, 4, "Sála klientov"); waiting(r); r.rug(1)
    u = Room(-5, -3, 5, 4, 6, 4, "Úvery a vedúci"); office(u); fill_rest(u, 2)
    street(-9, 6, 12, 12)
    for x in (-8, 10): lamp_post(x, 0, 10)
    bed(-8, 6, -4, 7); tree(-12, 1); tree(14, -4); hedge(-8, -5, -8, 4)
    outside("ext", "Z ulice", 24, 18, 38, .14, at=(1, 9, 1))
    outside("ext2", "Vchod vo vežičke a výklad", 9, 14, 20, .02, at=(2, 4.4, 6))
    peek(r, "in1", "Prepážky"); peek(u, "in2", "Úvery a vedúci")


@podnik("Komerčná banka", 1, "Radový dom na námestí", "9 × 13", [], "Úzky priečelný dom so zvonovitým štítom medzi susedov. Štyri podlažia: sála, úvery, zasadačka, archív.")
def banka7():
    theme("green", ("white", "lime")); LAMP[0] = "globe"
    style(door='warped', sill='warped', trim='smooth_quartz', lintel=None, pillar='smooth_quartz', spandrel='dark_prismarine', glass='light_gray_stained_glass_pane', roof='deepslate_tile')
    X, Z = 4, 6
    ys, top = levels(-X, -Z, X, Z, (4, 4, 4), lambda x, y, z: "dark_prismarine" if y in (5, 10, 15) else "white_concrete" if z == Z else "polished_tuff", checker("smooth_quartz", "polished_blackstone"))
    prof = sub(-X, -Z, X, Z - 1, "z", 1.5, 0, 1)
    for x in (-X, X): fill(x, top, -Z, x, top, Z - 1, "polished_tuff")
    smooth(top, "slate", prof)
    gable_end(Frame(X, top, -Z, "n"), 9, prof, top, "polished_tuff")
    fs = faces(-X, -Z, X, Z, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    # zvonovitý štít
    bell_ = [(0, 9, 2), (1, 7, 2), (1.6, 5.8, 2), (2.6, 3.8, 1.5), (3.4, 2.2, 1)]
    y = 0
    for a, b, h in bell_:
        x0 = 72 - b * 8
        s.box(x0, top * 16 + y, 4, 144 - x0, top * 16 + y + h * 16, 16, "minecraft:block/white_concrete")
        for p in (x0, 144 - x0 - 5): s.box(p - 1, top * 16 + y, 3, p + 6, top * 16 + y + h * 16, 19, Q)
        s.box(x0 - 3, top * 16 + y + h * 16, 2, 147 - x0, top * 16 + y + h * 16 + 4, 20, Q); y += h * 16
    s.box(60, top * 16 + y, 3, 84, top * 16 + y + 8, 19, Q); s.oct(72, 11, 5, top * 16 + y + 8, top * 16 + y + 17, "gold")
    emblem(s, 26, 72, top * 16 + 46, "coin")
    door(s.at(4, 1, 0), 3, 1); window(s.at(1, 2, 0), 2, 2, box=True); atm(s.at(6, 1, 0))
    sign(s.at(1, 5, 0), 112, "BANKA", 1, -4)
    for y in (6, 11): rows(s, y + 1, (1, 4, 6), lambda g: window(g, 2 if g.x != 0 else 1, 3, hood="gable" if y == 6 else "arch"))
    for k in "ew": rows(fs[k][0], 12, (3, 8), lambda g: window(g, 2, 2))
    for y in (2, 7, 12): rows(n, y, (1, 5), lambda g: window(g, 2, 2))
    quoins(fs, 14, "s", y=16); band({k: (g.at(0, 0, 0), L) for k, (g, L) in fs.items()}, top * 16 - 6, 6, sides="s")
    chimney(3, -4, top, top + 6)
    hall(1, -3, 1, signs=("PREPÁŽKA",)); fill(2, 1, 1, 2, 2, 1, AIR); npc(-1.5, 1, .2, 0); npc(1.4, 1, .2, 0, "cartographer")
    for y in (1, 6, 11): stairs(3, y, 2, "n", 5) if y == 1 else stairs(3, y, 2, "n", 5)
    r = Room(-3, 2, 3, 5, 1, 4, "Sála klientov"); waiting(r)
    v = Room(-3, -5, 2, -1, 1, 4, "Trezor"); vault(v)
    a = Room(-3, -5, 3, 5, 6, 4, "Úvery"); office(a); fill_rest(a, 2)
    b = Room(-3, -5, 3, 5, 11, 4, "Zasadačka"); board(b); fill_rest(b, 2)
    c = Room(-3, -5, 3, 4, 16, 3, "Archív v podkroví"); archive(c)
    street(-9, 7, 9, 13)
    for x in (-7, 7): lamp_post(x, 0, 11)
    bench(Frame(-7, 0, 8), 2); tree(10, 3); tree(-11, -2)
    outside("ext", "Z námestia", 26, 16, 28, .12)
    outside("ext2", "Priečelie zospodu", 13, 11, -16, -.0, at=(0, 6.4, 6))
    peek(r, "in1", "Prepážka"); peek(a, "in2"); peek(b, "in3")


@podnik("Komerčná banka", 2, "Loggiová banka", "19 × 15", [], "Biely dom s otvorenou loggiou, čerešňovými okenicami, medenou strechou a fontánou. Vysoká sála, trezor za mrežou, kancelárie do ulice.")
def banka8():
    theme("green", ("sand", "sand_shade")); LAMP[0] = "basket"
    style(door='cherry', sill='cherry', shutter='cherry', trim='smooth_quartz', lintel='cherry', pillar='smooth_quartz', roof='waxed_cut_copper')
    X, Z = 9, 7
    W = "white_concrete"
    ys, top = levels(-X, -Z, X, Z, (5, 4), (W, "pink_terracotta"), checker("smooth_quartz", "pink_terracotta"), "oak_planks", plaster="cream")
    fs = faces(-X, -Z, X, Z, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    # loggia cez celé priečelie: vnútorná stena pri z = 3
    fill(-8, 1, 3, 8, 5, 3, W); fill(-8, 1, 4, 8, 5, 6, AIR)
    for i in (1, 7, 13): arch(s.at(i, 1, 0), 5, 5, "minecraft:block/sandstone_top", "open", rise=34)
    for i in (1, 7, 13): fill(-X + i, 0, Z + 1, -X + i + 4, 0, Z + 1, "smooth_quartz_slab[type=bottom]")
    g = Frame(-9, 0, 3)
    arch(g.at(8, 1, 0), 3, 4, "minecraft:block/sandstone_top", "door"); atm(g.at(6, 1, 0)); atm(g.at(12, 1, 0))
    for i in (2, 14): window(g.at(i, 2, 0), 3, 2, hood="flat")
    for x in (-6, 0, 6): hanging_lamp(Frame(x, 5, 5), 4)
    for x in (-7, 7): bench(Frame(x - 1 if x < 0 else x, 1, 4), 2)
    fitout(-8, -6, 8, 2, 1, 5); fitout(-8, -6, 8, 6, 7, 10)
    for i in (1, 7, 13): arch(s.at(i + 1, 7, 0), 3, 3, "minecraft:block/yellow_terracotta", "glass")
    for i in (6, 12): emblem(s.at(i, 7, 0), 14, 8, 26, "coin")
    band(fs, 6 * 16 + 5, 7, gold=True); quoins(fs, 5, y=16)
    rows(e, 2, (6, 10), lambda q: window(q, 2, 3)); rows(w, 2, (3, 7), lambda q: window(q, 2, 3))
    for k in "ew": rows(fs[k][0], 8, (2, 7, 11), lambda q: window(q, 2, 2, hood="arch"))
    rows(n, 8, (2, 8, 14), lambda q: window(q, 3, 2, hood="arch")); rows(n, 3, (2, 14), lambda q: window(q, 3, 2))
    sign(s.at(5, 6, 0), 144, "BANKA", 1, -9, z=22)
    smooth(top, "clay", sub(-X, -Z, X, Z, None, .5, 1.0 and 1))
    sada.roofs -= {(x, y, z) for x in range(-3, 2) for z in range(-6, -1) for y in range(top, top + 6)}
    # vežička s výhľadom
    room(-3, -6, 1, -2, top, top + 5, W); fill(-2, top + 5, -5, 0, top + 5, -3, "oak_planks")
    for k, (q, L) in faces(-3, -6, 1, -2, top).items(): arch(q.at(1, 2, 0), 3, 3, "minecraft:block/sandstone_top", "open")
    smooth(top + 6, "clay", sub(-3, -6, 1, -2, None, .5, 1)); finial(Frame(-1, top + 7, -4), .9)
    # vnútro
    hall(-2, -8, -2, signs=("VKLADY",), branch=-5); hall(-2, 2, 8, signs=("ÚVERY",), branch=5); fill(-1, 1, -2, 1, 5, -2, AIR)
    for x in (-6.5, -3.5, 3.5, 6.5): npc(x, 1, -2.8, 0, "cartographer" if x > 0 else "librarian")
    partition(-4, -6, -4, -3, 1, 5, ((-4, -4),), "cherry_planks")
    stairs(3, 1, -6, "e", 6)
    r = Room(-8, -1, 8, 2, 1, 5, "Sála"); r.put(lambda f: plant(f, 3), 1, 1, n=3); r.centre(1, 1, lambda g: round_table(g, 9), dx=-4); r.centre(1, 1, lambda g: round_table(g, 9), dx=4); r.put(lambda f: bench(f, 2), 2, 1, n=2); r.rug(1)
    v = Room(-8, -6, -5, -3, 1, 5, "Trezor"); vault(v)
    b = Room(-3, -6, 2, -3, 1, 5, "Pokladničný archív"); archive(b)
    partition(-3, -6, -3, 6, 7, 4, ((-3, 0),), "stripped_oak_wood"); partition(3, -4, 3, 6, 7, 4, ((3, 1),), "stripped_oak_wood")
    a = Room(-8, -6, -4, 6, 7, 4, "Kancelária riaditeľa"); office(a, True); fill_rest(a, 2)
    c = Room(-2, -4, 2, 6, 7, 4, "Zasadačka"); board(c)
    d = Room(4, -4, 8, 6, 7, 4, "Úvery"); office(d); fill_rest(d, 2)
    street(-12, 8, 12, 16)
    for x in (-10, 10): lamp_post(x, 0, 14); cypress(x + (2 if x > 0 else -2), 2, 6); cypress(x + (2 if x > 0 else -2), -4, 5)
    cyl(0, 13, 0, 0, 8, 34, Q, 28); cyl(0, 13, 0, 0, 5, 28, "sea"); cyl(0, 13, 0, 5, 20, 5, Q); cyl(0, 13, 0, 20, 24, 14, Q); cyl(0, 13, 0, 24, 25, 12, "sea")
    outside("ext", "Z námestia", 17, 24, 30, .2)
    outside("ext2", "Loggia a bankomaty", 9, 18, -24, .03, at=(0, 4.8, 7))
    peek(r, "in1", "Sála"); peek(a, "in2"); peek(d, "in3")


@podnik("Komerčná banka", 3, "Pevnosť pokladu", "25 × 21", [], "Moderná pevnosť zo svetlého betónu a čiernej bridlice so štyrmi vežami s medenými strechami. Pokladnica je v jadre za dvojitými dverami, po obvode banka, vo vežiach pracovne.")
def banka10():
    theme("green", ("lime", "lime_shade")); LAMP[0] = "ring"
    style(door='dark_oak', sill=None, trim='polished_deepslate', lintel=None, glass='gray_stained_glass_pane', roof='waxed_oxidized_cut_copper')
    X, Z = 10, 8
    ST = lambda x, y, z: "waxed_cut_copper" if y in (6, 11, 16) else "polished_deepslate" if y < 3 else "light_gray_concrete"
    ys, top = levels(-X, -Z, X, Z, (5, 4), ST, checker("polished_andesite", "polished_deepslate"), "spruce_planks", plaster="cream")
    fill(-X, top - 1, -Z, X, top - 1, Z, "polished_andesite")
    # cimburie
    for k, (g, L) in faces(-X, -Z, X, Z, top).items():
        for i in range(L):
            g.put(i, 0, 0, "polished_deepslate")
            if i % 2 == 0: g.put(i, 1, 0, "polished_deepslate"); g.box(i * 16 - 1, 32, -1, i * 16 + 17, 35, 17, Q)
            g.box(i * 16 + 3, -12, 15, i * 16 + 13, 0, 21, QL)
        g.box(0, 0, 15, L * 16, 4, 22, Q)
    # veže
    for sx in (-1, 1):
        for sz in (-1, 1):
            cx, cz = sx * 11, sz * 9
            T = lambda x, z: max(abs(x - cx), abs(z - cz), (abs(x - cx) + abs(z - cz)) * .72)
            C = {(x, z) for x in range(cx - 4, cx + 5) for z in range(cz - 4, cz + 5) if T(x, z) <= 3.3}
            I = {c for c in C if T(*c) <= 2.4}
            for x, z in C:
                put(x, 0, z, "polished_deepslate"); put(x, -1, z, "polished_deepslate")
                for y in range(1, 18): put(x, y, z, AIR if (x, z) in I and y not in (6, 11, 16) else ("spruce_planks" if (x, z) in I else ST(x, y, z)))
            for y in (1, 7, 12): fitout(0, 0, 0, 0, y, y + (4 if y == 1 else 3), cells=I)
            for y in (1, 7): 
                for d in range(1, 5): 
                    for a, b in ((cx - sx * d, cz - sz), (cx - sx, cz - sz * d)):
                        if T(a, b) > 2.4 and d == 3: fill(a, y, b, a, y + 1, b, AIR)
            for y in (3, 8, 13):
                window(Frame(cx + 3 * sx, y, cz, "e" if sx > 0 else "w"), 1, 2, hood="arch"); window(Frame(cx, y, cz + 3 * sz, "s" if sz > 0 else "n"), 1, 2, hood="arch")
            smooth(17, "slate", oct_sub(cx, cz, 3.6, lambda d: 1.9 * d if d > 0 else .5 * d, 1), t=.4); finial(Frame(cx, 24, cz), 1); flag(cx, 25, cz, 40, 22)
    fs = faces(-X, -Z, X, Z, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    SB = "minecraft:block/stone_bricks"
    arch(s.at(8, 1, 0), 5, 5, SB, "door", d=5)
    for i in (4, 15): arch(s.at(i, 2, 0), 2, 3, SB, "glass", gothic=True)
    for i in (4, 9, 15): arch(s.at(i, 7, 0), 3 if i == 9 else 2, 3, SB, "glass", gothic=True)
    for i in (6, 14): atm(s.at(i, 1, 0)) if i == 6 else atm(s.at(i, 1, 0))
    for k in "ew": rows(fs[k][0], 2, (4, 7, 11), lambda g: arch(g, 2, 3, SB, "glass", gothic=True)); rows(fs[k][0], 7, (4, 7, 11), lambda g: arch(g, 2, 3, SB, "glass", gothic=True))
    rows(n, 7, (4, 9, 15), lambda g: arch(g, 2, 3, SB, "glass", gothic=True))
    sign(s.at(7, 6, 0), 112, "POKLADNICA", 1, 2, z=20); emblem(s.at(10, 10, 0), 26, 8, 14, "coin"); banner(s.at(7, 10, 1), "coin", 30); banner(s.at(13, 10, 1), "coin", 30)
    # vnútro: jadro s trezorom
    fill(-5, 1, -7, 5, 5, -3, "deepslate_tiles"); fill(-4, 1, -7, 4, 5, -4, AIR); fill(-5, 1, -8, 5, 5, -8, "deepslate_tiles"); fitout(-4, -7, 4, -4, 1, 5, plaster="iron", dado=0)
    vault_door(Frame(0, 3, -3)); fill(4, 1, -3, 4, 2, -3, AIR)
    hall(1, -9, -4, signs=("VKLADY",), branch=-7); hall(1, 4, 9, signs=("ÚVERY",), branch=7); fill(-8, 1, -2, -8, 1, -2, AIR)
    for x in (-8.4, -5.5, 5.5, 8.4): npc(x, 1, .2, 0)
    stairs(-9, 1, -1, "n", 6); stairs(9, 1, -1, "n", 6)
    r = Room(-9, 2, 9, 7, 1, 5, "Sála"); r.rug(2); r.put(lambda f: bench(f, 2), 2, 1, n=4); r.put(lambda f: plant(f, 3), 1, 1, n=4); [r.centre(1, 1, lambda g: round_table(g, 9), dx=k) for k in (-5, 5)]
    v = Room(-4, -7, 4, -4, 1, 5, "Pokladnica"); vault(v); v.centre(1, 1, lambda g: gold_bars(g, 3, 5), dx=2); v.centre(1, 1, lambda g: gold_bars(g, 3, 5), dx=-2)
    partition(-4, -7, -4, 7, 7, 4, ((-4, 2),)); partition(4, -7, 4, 7, 7, 4, ((4, 2),))
    a = Room(-9, -7, -5, 7, 7, 4, "Úvery"); office(a); fill_rest(a, 3)
    c = Room(-3, -7, 3, 7, 7, 4, "Rytierska zasadačka"); board(c); c.put(lambda f: fireplace(f, 4), 3, 4, 2, mid=True); fill_rest(c, 3)
    d = Room(5, -7, 9, 7, 7, 4, "Archív a podateľňa"); mail(d); archive(d)
    for i, (sx, sz, y) in enumerate(((-1, 1, 1), (1, 1, 1), (-1, -1, 1), (1, -1, 1), (-1, 1, 7), (1, 1, 7), (-1, -1, 7), (1, -1, 7))):
        cx, cz = sx * 11, sz * 9
        Room(cx - 1, cz - 1, cx + 1, cz + 1, y, 4, f"Vežová izba {i + 1}")
        [lambda g: round_table(g, 8, "lamp"), globe, telescope, lambda g: gold_bars(g, 3, 4)][i % 4](Frame(cx + sx, y, cz + sz))
    street(-15, 9, 15, 19)
    for x in (-8, 8): lamp_post(x, 0, 14)
    both(lambda: (bed(4, 17, 8, 18), tree(20, 4), tree(19, -8)))
    outside("ext", "Celá pevnosť", 26, 32, 32, .22)
    outside("ext2", "Brána", 14, 20, -22, .02, at=(0, 6.4, 8))
    peek(r, "in1", "Sála"); peek(v, "in2"); peek(c, "in3")
