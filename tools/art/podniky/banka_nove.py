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


@podnik("Komerčná banka", 1, "Pobočka s vežičkou", "13 × 11", [], "Nárožný tehlový dom s osemhrannou vežičkou nad vchodom. Dole prepážky a trezor, hore úvery a kancelária vedúceho.")
def banka2():
    theme("green", ("sand", "sand_shade"))
    X, Z = 6, 5
    ys, top = levels(-X, -Z, X, Z, (4, 4), ("bricks", "bricks"), checker("smooth_quartz", "polished_andesite"), fit=False)
    # osemhranná veža na nároží, vchod v nej
    T = lambda x, z: max(abs(x - 5), abs(z - 4), (abs(x - 5) + abs(z - 4)) * .72)
    for x in range(1, 10):
        for z in range(0, 9):
            d = T(x, z)
            if d <= 3.3:
                for y in range(1, 17):
                    if d > 2.4: put(x, y, z, "bricks" if y not in (5, 10, 15) else "cut_sandstone")
                    else: put(x, y, z, "spruce_planks" if y in (5, 10, 15) else AIR)
                put(x, 0, z, "polished_andesite" if d < 2.5 else "stone_bricks")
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
    gable_end(Frame(-X, top, -Z, "w"), 11, q, top, "bricks"); gable_end(Frame(X, top, Z, "e"), 11, q, top, "bricks")
    fs = faces(-X, -Z, X, Z, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    shopfront(s.at(1, 1, 0), 4); sign(s.at(1, 5, 0), 62, "BANKA", 1, -1)
    for i in (1, 4): window(s.at(i, 7, 0), 2, 3 - 1, hood="arch", box=True)
    rows(w, 2, (2, 7), lambda g: window(g, 2, 2)); rows(w, 7, (2, 7), lambda g: window(g, 2, 2))
    rows(e, 7, (7,), lambda g: window(g, 2, 2)); rows(e, 2, (7,), lambda g: window(g, 2, 2)); rows(n, 7, (2, 6, 9), lambda g: window(g, 2, 2))
    window(w.at(5, 13, 0), 1, 2, hood="arch")
    chimney(-4, -3, top + 1, top + 6)
    for k, (g, L) in fs.items():
        if k in "nw": g.box(-1, 5 * 16 + 4, 15, L * 16 + 1, 5 * 16 + 10, 18, Q)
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


@podnik("Komerčná banka", 1, "Pobočka s nárožným podlubím", "13 × 13", [], "Mestský dom s vchodom v podlubí na rohu a kaviarenskými markízami. Tri podlažia: sála, úvery s archívom, klub pre klientov.")
def banka3():
    theme("green", ("cream", "sand_shade")); LAMP[0] = "globe"
    X = 6
    W = "smooth_sandstone"
    ys, top = levels(-X, -X, X, X, (4, 4, 3), (W, W, W), checker("smooth_quartz", "green_terracotta"))
    # nárožie: vchod pod prevísajúcim poschodím, v rohu stĺp
    fill(4, 1, 4, 6, 4, 6, AIR); fill(3, 1, 3, 3, 4, 6, W); fill(3, 1, 3, 6, 4, 3, W); fill(4, 0, 4, 6, 0, 6, checker("smooth_quartz", "green_terracotta"))
    column(6, 6, 1, 4, r=6); hanging_lamp(Frame(5, 4, 5), 2)
    for c in ((7, 4), (7, 5), (7, 6), (7, 7), (6, 7), (5, 7), (4, 7)): put(c[0], 0, c[1], "smooth_stone_slab[type=bottom]")
    fs = faces(-X, -X, X, X, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    door(Frame(5, 1, 3), 3, 1, False); atm(Frame(3, 1, 5, "e"))
    shopfront(s.at(1, 1, 0), 3); shopfront(s.at(5, 1, 0), 3); shopfront(e.at(5, 1, 0), 3); shopfront(e.at(9, 1, 0), 3)
    for fr in (s, e):
        for y in (6, 11): rows(fr, y + 1, (1, 5, 9), lambda q: window(q, 3, 2, hood="gable" if y == 6 else "flat", box=y == 11))
    sign(s.at(1, 5, 0), 110, "SPORITEĽŇA", 1, -2); sign(e.at(5, 5, 0), 110, "BANKA", 1, -2)
    for k in "nw":
        for y in (2, 7, 12): rows(fs[k][0], y, (2, 8), lambda q: window(q, 2, 2))
    band(fs, 10 * 16 + 11, 5, sides="senw"); band(fs, 14 * 16 + 14, 10, 1.1, gold=True, dent=True)
    quoins(fs, 9, y=6 * 16)
    smooth(top, "clay", sub(-X, -X, X, X, None, 1))
    chimney(-4, 1, top + 2, top + 6); chimney(1, -4, top + 2, top + 6)
    # vnútro
    hall(-2, -5, 1, signs=("VKLADY", "ÚVERY")); fill(2, 1, -2, 2, 2, -2, AIR); npc(-3.5, 1, -2.8, 0); npc(.4, 1, -2.8, 0, "cartographer")
    ledger_shelf(Frame(-5, 1, -5), 3, 4, 4); deposit_boxes(Frame(-2, 1, -5), 3, 3); 
    stairs(5, 1, 0, "n", 5)
    r = Room(-5, -1, 2, 5, 1, 4, "Sála klientov"); waiting(r); r.rug(1)
    stairs(5, 6, 0, "n", 5)
    partition(-5, 0, 3, 0, 6, 4, ((1, 0),))
    a = Room(-5, 1, 3, 5, 6, 4, "Úvery"); office(a); b = Room(-5, -5, 3, -1, 6, 4, "Archív zmlúv"); archive(b)
    c = Room(-5, -5, 4, 5, 11, 3, "Klub klientov"); lounge(c); board(c); fill_rest(c, 2)
    street(-10, 7, 11, 13); street(7, -8, 11, 6)
    lamp_post(-7, 0, 11); lamp_post(9, 0, -5); bench(Frame(-4, 0, 8), 2); tree(-12, 2); tree(-9, -9); tree(12, -10)
    outside("ext", "Z križovatky", 22, 18, 45, .16)
    outside("ext2", "Vchod v podlubí", 9, 12, 45, .03, at=(4, 4.6, 4))
    peek(r, "in1", "Sála"); peek(a, "in2"); peek(c, "in3")


@podnik("Komerčná banka", 1, "Vidiecka sporiteľňa", "11 × 11", [], "Kamenné prízemie, hrázdené podkrovie a došková strecha. Najlacnejšia pobočka do dediny.")
def banka6():
    theme("green", ("lime", "lime_shade")); LAMP[0] = "basket"
    X, Z = 5, 5
    ys, top = levels(-X, -Z, X, Z, (4,), "cobblestone", "spruce_planks", plaster="white")
    q = sub(-X, -Z, X, Z, "x", 1.1, 1)
    smooth(top, "thatch", q, t=.6)
    fs = faces(-X, -Z, X, Z, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    for g in (Frame(-X, top, -Z, "w"), Frame(X, top, Z, "e")):
        gable_end(g, 11, (q[0], lambda x, z: q[1](x, z) - .3), top, "white_terracotta"); gable_frame(g, q, top, 11, (24, 60, 116, 152), (50,)); window(g.at(5, 1, 0), 1, 2, hood=None)
    for g in (e, w): window(g.at(7 if g is w else 2, 2, 0), 2, 2)
    door(s.at(5, 1, 0), 3, 1, False); window(s.at(1, 2, 0), 3, 2, box=True, hood=None); window(s.at(7, 2, 0), 3, 2, box=True, hood=None)
    mod(w.at(3, 1, 1), "player_bank_atm", half="lower"); mod(w.at(3, 1, 1), "player_bank_atm", dy=1, half="upper"); put(-6, 0, 2, "smooth_stone")
    sign(s.at(3, 5, 0), 80, "BANKA", 1, -7); window(n.at(4, 2, 0), 2, 2)
    chimney(-4, -2, 6, 13, 1, 1, "cobblestone")
    beams(-4, -4, 4, 4, 4)
    hall(-1, -4, 2, signs=("PREPÁŽKA",)); fill(3, 1, -1, 3, 2, -1, AIR); npc(-2.5, 1, -1.8, 0)
    stairs(4, 1, 4, "n", 5); safe(Frame(-4, 1, -4), 2, 2); ledger_shelf(Frame(-2, 1, -4), 3, 3, 2); filing(Frame(1, 1, -4), 1, 2)
    r = Room(-4, 0, 3, 4, 1, 4, "Sála klientov"); waiting(r); r.rug(1)
    u = Room(-4, -2, 4, 2, 6, 3, "Podkrovná kancelária"); office(u); guard(u)
    street(-7, 6, 7, 11, mix(("coarse_dirt", 50), ("rooted_dirt", 50)))
    lamp_post(4, 0, 8); fence(Frame(-8, 0, 9), 96); hedge(-8, -5, -8, 5); bed(-5, 6, -2, 6); bed(2, 6, 5, 6); tree(10, 0); tree(-12, -2)
    outside("ext", "Od cesty", 14, 15, 34, .16)
    outside("ext2", "Vchod", 7, 11, -20, .04, at=(0, 3.4, 5))
    peek(r, "in1", "Prepážka"); peek(u, "in2")


@podnik("Komerčná banka", 1, "Radový dom na námestí", "9 × 13", [], "Úzky priečelný dom so zvonovitým štítom medzi susedov. Štyri podlažia: sála, úvery, zasadačka, archív.")
def banka7():
    theme("green", ("white", "lime")); LAMP[0] = "globe"
    X, Z = 4, 6
    ys, top = levels(-X, -Z, X, Z, (4, 4, 4), "green_terracotta", checker("smooth_quartz", "polished_blackstone"))
    prof = sub(-X, -Z, X, Z - 1, "z", 1.5, 0)
    smooth(top, "slate", prof)
    gable_end(Frame(X, top, -Z, "n"), 9, prof, top, "green_terracotta")
    fs = faces(-X, -Z, X, Z, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    # zvonovitý štít
    bell_ = [(0, 9, 2), (1, 7, 2), (1.6, 5.8, 2), (2.6, 3.8, 1.5), (3.4, 2.2, 1)]
    y = 0
    for a, b, h in bell_:
        x0 = 72 - b * 8
        s.box(x0, top * 16 + y, 4, 144 - x0, top * 16 + y + h * 16, 16, "minecraft:block/green_terracotta")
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


@podnik("Komerčná banka", 2, "Loggiová banka", "19 × 15", [], "Slnečný južanský palác s otvorenou loggiou, nízkou škridlou a fontánou. Vysoká sála, trezor za mrežou, kancelárie do ulice.")
def banka8():
    theme("green", ("sand", "sand_shade")); LAMP[0] = "basket"
    X, Z = 9, 7
    W = "smooth_sandstone"
    ys, top = levels(-X, -Z, X, Z, (5, 4), (W, "yellow_terracotta"), checker("smooth_quartz", "terracotta"), "oak_planks", plaster="cream")
    fs = faces(-X, -Z, X, Z, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    # loggia cez celé priečelie: vnútorná stena pri z = 3
    fill(-8, 1, 3, 8, 5, 3, W); fill(-8, 1, 4, 8, 5, 6, AIR)
    for i in (1, 7, 13): arch(s.at(i, 1, 0), 5, 5, "minecraft:block/sandstone_top", "open", rise=34)
    for i in (1, 7, 13): fill(-X + i, 0, Z + 1, -X + i + 4, 0, Z + 1, "smooth_sandstone_slab[type=bottom]")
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
    # vežička s výhľadom
    room(-3, -6, 1, -2, top, top + 5, W); fill(-2, top + 5, -5, 0, top + 5, -3, "oak_planks")
    for k, (q, L) in faces(-3, -6, 1, -2, top).items(): arch(q.at(1, 2, 0), 3, 3, "minecraft:block/sandstone_top", "open")
    smooth(top + 6, "clay", sub(-3, -6, 1, -2, None, .5, 1)); finial(Frame(-1, top + 7, -4), .9)
    # vnútro
    hall(-2, -8, -2, signs=("VKLADY",), branch=-5); hall(-2, 2, 8, signs=("ÚVERY",), branch=5); fill(-1, 1, -2, 1, 5, -2, AIR)
    for x in (-6.5, -3.5, 3.5, 6.5): npc(x, 1, -2.8, 0, "cartographer" if x > 0 else "librarian")
    partition(-4, -6, -4, -3, 1, 5, ((-4, -4),), "smooth_sandstone")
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


@podnik("Komerčná banka", 2, "Hanzová banka", "17 × 17", [], "Tehlová gotika prístavných miest: strmá glazovaná strecha, fiály a lomené okná cez dve podlažia. Podkrovie slúži ako archív.")
def banka9():
    theme("green", ("lime", "lime_shade")); LAMP[0] = "ring"
    X, Z = 8, 8
    BR = "minecraft:block/bricks"
    ys, top = levels(-X, -Z, X, Z, (4, 4, 4), "bricks", checker("polished_andesite", "polished_blackstone"), plaster="white")
    q = sub(-X, -Z + 1, X, Z - 1, "z", 1.5, 0, 0)
    smooth(top, "green", q)
    fs = faces(-X, -Z, X, Z, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    # stupňovitý štít s lomenými nikami
    for g in (s.at(0, top, 0), n.at(0, top, 0)):
        for i in range(6):
            a = i
            g0 = g.at(a, i * 2, 0)
            for x in range(17 - 2 * a):
                for y in range(2): g0.put(x, y, 0, "bricks")
            for p in ((0, 16 - 2 * a) if i < 6 else (0,)): g0.box(p * 16 - 1, 32, 1, p * 16 + 17, 35, 18, Q); pinnacle(g0.at(p, 2, 0), 18, .62)
        for i, (x, h) in enumerate(((3, 3), (6, 7), (10, 7), (13, 3))):
            g.box(x * 16 - 1, 4, 16, x * 16 + 17, h * 16, 16.6, "white"); g.box(x * 16 + 3, h * 16, 16, x * 16 + 13, h * 16 + 8, 16.6, "white")
        window(g.at(8, 2, 0), 1, 3, hood="arch"); emblem(g.at(8, 6, 0), 26, 8, 34, "coin")
        g.box(8 * 16 - 1, 12 * 16, 0, 9 * 16 + 1, 12 * 16 + 4, 18, Q); pinnacle(g.at(8, 12, 0), 34, .9)
    arch(s.at(7, 1, 0), 3, 4, BR, "door", gothic=True)
    for i in (1, 4, 11, 14): arch(s.at(i, 2, 0), 2, 3, BR, "glass", gothic=True)
    for i in (1, 4, 7, 11, 14):
        arch(s.at(i, 7, 0), 3 if i == 7 else 2, 7 if i != 7 else 7, BR, "glass", gothic=True)
    fill(-X + 1, 10, Z, X - 1, 10, Z, lambda x, y, z: "bricks" if not busy((x, y, z)) and (x, y, z) in blocks else blocks.get((x, y, z), AIR))
    for k in "ew":
        for y in (2, 7, 12): rows(fs[k][0], y, (2, 7, 12), lambda g: arch(g, 3, 3, BR, "glass", gothic=True))
    for y in (2, 7, 12): rows(n, y, (2, 12), lambda g: arch(g, 3, 3, BR, "glass", gothic=True))
    band(fs, 5 * 16 + 8, 4, .8); band(fs, top * 16 - 6, 7, sides="ew")
    sign(s.at(5, 5, 0), 112, "BANKA", 1, 7, z=21); atm(w.at(5, 1, 0)); atm(w.at(10, 1, 0))
    # vnútro
    hall(-1, -7, 3, signs=("VKLADY", "ÚVERY"), branch=-2); fill(4, 1, -1, 5, 3, -1, AIR); [npc(x, 1, -1.8, 0) for x in (-5.5, -.5, 2.5)]
    fill(-7, 1, -4, 3, 4, -4, "stone_bricks"); fill(-6, 1, -4, -5, 3, -4, AIR); door(Frame(-5, 1, -4), 3, 1, False)
    for y in (1, 6, 11): stairs(7, y, -1, "n", 5)
    r = Room(-7, 0, 6, 7, 1, 4, "Sála klientov"); waiting(r); [r.centre(1, 1, lambda g: round_table(g, 9), dx=k) for k in (-4, 4)]; fill_rest(r, 3); r.rug(2)
    v = Room(-7, -7, 3, -5, 1, 4, "Trezor"); vault(v)
    partition(-7, 0, 5, 0, 6, 4, ((-3, 0), (3, 0)))
    a = Room(-7, 1, 6, 7, 6, 4, "Úvery a hypotéky"); office(a); fill_rest(a, 3)
    m = Room(-7, -7, 5, -1, 6, 4, "Podateľňa"); mail(m); fill_rest(m, 2)
    partition(-1, -7, -1, 7, 11, 4, ((-1, 3),))
    c = Room(-7, -7, -2, 7, 11, 4, "Zasadačka"); board(c); fill_rest(c, 2)
    d = Room(0, -7, 6, 7, 11, 4, "Riaditeľ"); office(d, True); fill_rest(d, 2)
    u = Room(-6, -7, 6, 6, 16, 4, "Archív v podkroví"); archive(u); fill_rest(u, 2)
    for z in range(-6, 7, 4): ledger_shelf(Frame(-2, 16, z), 4, 3, z)
    street(-11, 9, 11, 16)
    for x in (-9, 9): lamp_post(x, 0, 13)
    hedge(-10, -8, -10, 7); hedge(10, -8, 10, 7); tree(15, 3); tree(-15, -4)
    outside("ext", "Z námestia", 30, 22, 32, .16)
    outside("ext2", "Portál a lomené okná", 14, 18, -22, .0, at=(0, 7, 8))
    peek(r, "in1", "Sála"); peek(a, "in2"); peek(c, "in3")


@podnik("Komerčná banka", 3, "Pevnosť pokladu", "25 × 21", [], "Kamenný hrad so štyrmi vežami a nádvorím. Pokladnica je v jadre za dvojitými dverami, po obvode banka, vo vežiach pracovne.")
def banka10():
    theme("green", ("lime", "lime_shade")); LAMP[0] = "ring"
    X, Z = 10, 8
    ST = mix(("stone_bricks", 78), ("cracked_stone_bricks", 10), ("andesite", 12))
    ys, top = levels(-X, -Z, X, Z, (5, 4), ST, checker("polished_andesite", "stone_bricks"), "spruce_planks", plaster="cream")
    fill(-X, top - 1, -Z, X, top - 1, Z, "polished_andesite")
    # cimburie
    for k, (g, L) in faces(-X, -Z, X, Z, top).items():
        for i in range(L):
            g.put(i, 0, 0, "stone_bricks")
            if i % 2 == 0: g.put(i, 1, 0, "stone_bricks"); g.box(i * 16 - 1, 32, -1, i * 16 + 17, 35, 17, Q)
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
                put(x, 0, z, "stone_bricks"); put(x, -1, z, "stone_bricks")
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
