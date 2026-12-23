"""Komerčná banka: päť stavieb od rohovej pobočky po centrálu."""
from interier import *


def wood_floor(x0, z0, x1, z1, y, s="spruce_planks"): fill(x0, y, z0, x1, y, z1, s)


@podnik("Komerčná banka", 1, "Rohová pobočka", "11 × 9", ["1 pobočka banky", "1 bankomat"], "Biely dom na tufovom prízemí s nárožiami z bledého duba a medenou strechou. Dole prepážka, hore kancelária vedúceho.")
def banka1():
    theme("green", ("cream", "sand_shade")); LAMP[0] = "lantern"
    style(door='pale_oak', sill='pale_oak', trim='polished_tuff', lintel='polished_tuff', pillar='stripped_pale_oak_log[axis=y]', spandrel='waxed_oxidized_copper', glass='light_gray_stained_glass_pane', roof='waxed_oxidized_cut_copper')
    X, Z = 5, 4
    fill(-X, -1, -Z, X, 0, Z, "polished_deepslate")
    brick = mix(("polished_tuff", 100))
    room(-X, -Z, X, Z, 1, 9, lambda x, y, z: brick(x, y, z) if y < 6 else "white_concrete")
    fill(-4, 0, -3, 4, 0, 3, checker("smooth_quartz", "polished_andesite", "dark_prismarine", (-4, -3, 4, 3)))
    wood_floor(-4, -3, 4, 3, 5); wood_floor(-4, -3, 4, 3, 10)
    fs = faces(-X, -Z, X, Z, 1)
    f = fs["s"][0]
    plinth(fs, 9, gaps=(("s", 14, 162),))
    quoins(fs, 4)
    band(fs, 64, 5, sides="enw"); band(fs, 138, 9, 1.2, gold=True, dent=True)
    shopfront(f.at(1, 0, 0), 3)
    door(f.at(5, 0, 0), 3, hood=False)
    atm(f.at(7, 0, 0)); fill(2, 1, 3, 2, 3, 3, "spruce_planks")
    window(f.at(9, 1, 0), 1, 2, hood="gable")
    sign(f.at(0, 4, 0), 62, "BANKA", 1, 1); sign(f.at(7, 4, 0), 62, "POBOČKA", 1, 1)
    for i in (1, 8): window(f.at(i, 6, 0), 2, 2, hood="flat", box=True)
    oriel(f.at(4, 5, 0), 3, 4, 13)
    hang_sign(f.at(10, 3, 1), "coin")
    for k in "ew":
        g = fs[k][0]
        for i in (1, 6): window(g.at(i, 1, 0), 2, 3, hood="flat"); window(g.at(i, 6, 0), 2, 2, hood="flat", box=True)
    g = fs["n"][0]
    for i in (2, 7): window(g.at(i, 6, 0), 2, 2, hood="flat")
    door(g.at(8, 0, 0), 3)
    fill(-4, 10, -3, 4, 10, 3, AIR); fill(-5, 10, -4, 5, 10, -4, "white_concrete"); fill(-5, 10, 4, 5, 10, 4, "white_concrete"); fill(-5, 10, -4, -5, 10, 4, "white_concrete"); fill(5, 10, -4, 5, 10, 4, "white_concrete")
    smooth(11, "slate", sub(-X, -Z, X, Z, "x", 1, 1, 0, lambda d: .9 + (.35 if d < 0 else .95) * d))
    for g in (Frame(-X, 11, -Z, "w"), Frame(X, 11, Z, "e")): gable_end(g, 9, sub(-X, -Z, X, Z, "x", 1, 1, 0, lambda d: .9 + (.35 if d < 0 else .95) * d), 11, "white_concrete")
    for g in (Frame(-X, 11, -Z, "w"), Frame(X, 11, Z, "e")): window(g.at(4, 1, 0), 1, 2, hood="arch")
    chimney(4, -3, 11, 17, 1, 1)
    # vnútro
    beams(-4, -3, 4, 3, 4)
    fitout(-4, -3, 4, 3, 1, 4); fitout(-4, -3, 4, 3, 6, 9)
    teller(Frame(-4, 1, -1), 3); mod(Frame(-1, 1, -1), "player_bank_branch"); teller(Frame(0, 1, -1), 2)
    counter_sign(Frame(-3, 1, -1), 80, "PREPÁŽKA", 58)
    npc(-1.5, 1, -1.6, 0); npc(.5, 1, -1.6, 0, "cartographer")
    safe(Frame(-4, 1, -3), 2, 2); ledger_shelf(Frame(-2, 1, -3), 2, 3, 4)
    gold_bars(Frame(-4, 3, -3), 2, 3, 1, 1)
    stairs(4, 1, -3, "w", 5); fill(3, 1, -1, 4, 3, -1, AIR)
    bench(Frame(-4, 1, 3, "e"), 2); plant(Frame(-4, 1, 0), 3); writing_desk(Frame(3, 1, 2, "w"))
    painting(Frame(4, 1, 0, "w"), 30, 24, -8, 30, "land"); rug(-1, 1, 1, 3, 1)
    desk(Frame(-3, 6, 0), 2); npc(-2, 6, -.4, 0, level=5)
    chair(Frame(-2, 6, 2, "n")); armchair(Frame(2, 6, 2, "w")); round_table(Frame(2, 6, 1))
    ledger_shelf(Frame(-4, 6, -3), 3, 3, 2); plant(Frame(4, 6, 3), 5); rug(-3, 1, 0, 3, 6)
    painting(Frame(-4, 6, 1, "e"), 28, 22, -6, 26, "portrait")
    r = Room(-4, 0, 4, 3, 1, 4, "Prepážka"); fill_rest(r, 1)
    u = Room(-4, -2, 4, 3, 6, 4, "Kancelária vedúceho"); fill_rest(u, 2)
    # okolie
    street(-8, 5, 8, 11); fill(-1, 0, 5, 1, 0, 5, "polished_tuff_slab[type=bottom]")
    for x in (-7, 7): lamp_post(x, 0, 9)
    bed(-8, 5, -6, 7); bed(6, 5, 8, 7); hedge(-7, -4, -7, 3); hedge(7, -4, 7, 3); tree(12, 1); tree(-12, -3)
    outside("ext", "Z ulice", 20, 17, 32, .16)
    outside("ext2", "Vchod, výklad a bankomat", 9, 13, -28, .02, at=(0, 4.4, 5))
    peek(r, "in1"); peek(u, "in2")


@podnik("Komerčná banka", 4, "Banka s kupolou", "27 × 21", ["4 pobočky banky", "6 bankomatov", "úverový register", "zmluvný stôl"], "Reprezentačný dom s medenou kupolou. Kruhový pult pod kupolou, trezor v osi, kancelárie v krídlach.")
def banka4():
    theme("green", ("lime", "lime_shade"))
    style(modern=False, trim='smooth_quartz', roof='waxed_oxidized_cut_copper')
    LB, LM = mix(("white_concrete", 100)), "minecraft:block/white_concrete"
    fill(-14, -1, -11, 14, 1, 10, mix(("polished_andesite", 55), ("stone_bricks", 45)))
    F = 2
    room(-13, -10, 13, 9, F, 11, LB)
    fill(-12, 1, -9, 12, 1, 8, checker("smooth_quartz", "polished_andesite"))
    for x in range(-7, 8):
        for z in range(-7, 8):
            r = math.hypot(x, z)
            if 5.6 < r < 6.6: put(x, 1, z, "polished_blackstone")
            elif r < 5.6: put(x, 1, z, ("dark_prismarine", "smooth_quartz", "waxed_cut_copper")[int((math.atan2(z, x) + math.pi) / math.tau * 16 + r * .0) % 2 if r > 1.5 else 2])
    fs = faces(-13, -10, 13, 9, F)
    f = fs["s"][0]
    plinth(fs, 10, 4, gaps=(("s", 172, 260),))
    quoins(fs, 9, d=2.4)
    for k, (g, L) in fs.items(): g.box(-3, 60, 15, L * 16 + 3, 66, 19, Q); g.box(-2, 66, 15, L * 16 + 2, 69, 18, QL)
    band(fs, 134, 16, 1.4, gold=True, dent=True)
    fill(-13, 12, -10, 13, 12, 9, "polished_andesite")
    # atika so zábradlím
    for k, (g, L) in faces(-13, -10, 13, 9, 13).items():
        for i in range(0, L, 3): pedestal(g.at(min(i, L - 1), 0, 0), ball=i in (0, 12, 24) or i >= L - 3)
        balustrade(g.at(0, 0, 0), L * 16)
    # vstup: víťazný oblúk
    fill(-4, F, 9, 4, 14, 10, LB); fill(-2, F, 10, 2, 8, 10, AIR)
    e = Frame(-4, F, 10)
    arch(e.at(2, 0, 0), 5, 8, LM, "open", d=4)
    arch(Frame(-2, F, 9), 5, 7, LM, "door", trim=None)
    @both
    def ent():
        column(3, 11, F, 9, r=5.5); column(5, 11, F, 9, r=5.5)
        fill(3, 10, 10, 5, 11, 10, LB)
        a = Frame(2, 10, 11)
        a.box(8, 0, -16, 66, 6, 18, Q); a.box(8, 6, -16, 66, 18, 14, QL); a.box(8, 18, -16, 68, 24, 20, Q); a.box(8, 24, -16, 70, 30, 24, Q); a.box(8, 17, -16, 67, 18.4, 16, "gold")
        pedestal(Frame(3, 12, 11)); pedestal(Frame(5, 12, 11))
    sign(e.at(2, 9, 0), 80, "BANKA", 2, 6)
    c = Frame(-4, 14, 10)
    cornice(c, 0, 144, 6, depth=12, gold=True)
    for i in range(5): c.box(20 + i * 10, 22 + i * 5, 2, 124 - i * 10, 27 + i * 5, 20 - i * .5, Q if i % 2 == 0 else QL)
    emblem(c, 30, 72, 34, "coin", 20)
    fill(-5, 0, 10, 5, 1, 11, "polished_andesite")
    for i in range(4):                                    # schody
        y2 = 3 - i
        for x in range(-6, 7):
            if y2 % 2: 
                put(x, y2 // 2, 12 + i, "smooth_quartz_slab[type=bottom]")
                if y2 > 1: put(x, 0, 12 + i, "polished_andesite")
            elif y2: put(x, 0, 12 + i, "smooth_quartz")
    fill(-6, 0, 11, 6, 1, 11, "polished_andesite")
    for x in (-8, 8):
        fill(x - 1, 0, 11, x + 1, 1, 13, "polished_andesite"); g = Frame(x - 1, 1, 13); g.box(-2, 13, -34, 50, 18, 18, Q)
    @both
    def lions():
        class Off(Frame):
            def box(self, a, b, c, d, e, g, *q): Frame.box(self, a * 1.2 - 1.6, b * 1.2 + 2, c * 1.2, d * 1.2 - 1.6, e * 1.2 + 2, g * 1.2, *q)
        lion(Off(8, 2, 12))
    # okná a bankomaty
    for i in (1, 5): 
        for m in (0, 1):
            j = i if not m else 27 - i - 3
            window(f.at(j, 5, 0), 3, 3, hood="gable"); 
    for j in (1, 2, 3, 23, 24, 25): atm(f.at(j, 0, 0))
    for j in (5, 19): window(f.at(j, 1, 0), 3, 2, hood="flat")
    for k in "ew":
        g = fs[k][0]
        for i in (1, 6, 11, 16): window(g.at(i, 1, 0), 3, 2, hood="flat"); window(g.at(i, 5, 0), 3, 3, hood="gable")
        for i in (4, 9, 14): pilaster(g.at(i, 0, 1), 8, w=10, d=3, gold=False)
    g = fs["n"][0]
    for i in (2, 7, 17, 22): window(g.at(i, 5, 0), 3, 3, hood="gable"); window(g.at(i, 1, 0), 3, 2, hood="flat")
    # tambur a kupola
    for x in range(-8, 9):
        for z in range(-8, 9):
            r = math.hypot(x, z)
            if r < 5.9:
                for y in (11, 12): put(x, y, z, AIR)
    fill(-12, 11, -9, 12, 11, 8, lambda x, y, z: "smooth_quartz" if math.hypot(x, z) >= 5.9 else AIR)
    cyl(0, 0, 11, 0, 32, 100, "cream", 94)
    cyl(0, 0, 13, 0, 8, 124, Q, 94); cyl(0, 0, 13, 8, 14, 118, QL, 94)
    n = len(kit.boxes)
    cyl(0, 0, 13, 14, 84, 110, "lime", 94)
    for a in range(12):                                   # okná v tambure
        t = math.tau * a / 12
        x, z = 8 + math.cos(t) * 102, 8 + math.sin(t) * 102
        carve(n, x - 11, 13 * 16 + 26, z - 11, x + 11, 13 * 16 + 70, z + 11)
    T = Frame(0, 13, 0)
    for a in range(12):
        t = math.tau * a / 12
        x, z = 8 + math.cos(t) * 101, 8 + math.sin(t) * 101
        T.box(x - 8 if abs(math.cos(t)) < .7 else x - .5, 26, z - 8 if abs(math.sin(t)) < .7 else z - .5, x + 8 if abs(math.cos(t)) < .7 else x + .5, 70, z + 8 if abs(math.sin(t)) < .7 else z + .5, "glass")
        t += math.tau / 24
        x, z = 8 + math.cos(t) * 113, 8 + math.sin(t) * 113
        T.box(x - 5, 14, z - 5, x + 5, 18, z + 5, QL); T.box(x - 3.5, 18, z - 3.5, x + 3.5, 78, z + 3.5, Q); T.box(x - 4.5, 74, z - 4.5, x + 4.5, 77, z + 4.5, "gold"); T.box(x - 5, 78, z - 5, x + 5, 84, z + 5, QL)
    cyl(0, 0, 18, 4, 10, 122, Q, 90); cyl(0, 0, 18, 10, 14, 126, QL, 90); cyl(0, 0, 18, 14, 16, 120, "gold", 90)
    dome(0, 0, 19, 114, 112, inner="blue", ribs=12, top=20)
    cyl(0, 0, 25, 8, 14, 28, Q); cyl(0, 0, 25, 14, 44, 16, "glass_warm", em=8)
    for a in range(8):
        t = math.tau * a / 8
        Frame(0, 25, 0).box(8 + math.cos(t) * 18 - 2.5, 14, 8 + math.sin(t) * 18 - 2.5, 8 + math.cos(t) * 18 + 2.5, 44, 8 + math.sin(t) * 18 + 2.5, Q)
    cyl(0, 0, 25, 44, 49, 26, Q); dome(0, 0, 28, 22, 24, ribs=8, t=22, c=(8, 8)); finial(Frame(0, 29, 0), 1.2); flag(0, 30, 0, 60, 26)
    both(lambda: chimney(11, -7, 13, 16, 1, 1))
    # vnútro: stĺpy a prstenec pod kupolou
    for a in range(8):
        t = math.tau * (a + .5) / 8
        x, z = round(math.cos(t) * 7), round(math.sin(t) * 7)
        column(x, z, F, 10, r=6)
    cyl(0, 0, 10, 8, 16, 112, Q, 95); cyl(0, 0, 10, 6, 8, 110, "gold", 94)
    chandelier(Frame(0, 12, 0), 40, 150)
    # kruhový pult
    C = Frame(0, F, 0)
    for a0, t0, t1, r0, r1 in ((0, 0, 15, 62, 50), (0, 15, 17, 66, 47)):
        n = len(kit.boxes)
        cyl(0, 0, F, t0, t1, r0, "marble" if t0 else DOK, r1)
        carve(n, 0, F * 16, -80, 16, F * 16 + 20, 0)       # priechod pre zamestnancov vzadu
    cyl(0, 0, F, 17, 18, 60, "gold", 58)
    for a in range(16):
        t = math.tau * (a + .5) / 16
        C.box(8 + math.cos(t) * 63 - 2, 3, 8 + math.sin(t) * 63 - 2, 8 + math.cos(t) * 63 + 2, 12, 8 + math.sin(t) * 63 + 2, "gold")
    mod(Frame(0, F, 3), "player_bank_branch"); mod(Frame(3, F, 0, "e"), "player_bank_branch"); mod(Frame(-3, F, 0, "w"), "player_bank_branch")
    for x, z in ((-1, 2), (2, 1), (-2, -1), (1, -2)): desk_lamp(Frame(round(x * 1.7), F, round(z * 1.7)), 8, 17, 8)
    for x, z, y in ((.5, 2.2, 0), (2.4, .5, -90), (-1.4, .5, 90)): npc(x, F, z, y, "librarian", level=5)
    p = Frame(0, F, 0); p.oct(8, 8, 10, 0, 14, DOK); p.oct(8, 8, 12, 14, 16, "marble"); tall_clock(Frame(0, F + 1, 0))
    # trezor v osi
    fill(-6, F, -8, 6, 10, -8, "tuff_bricks"); vault_door(Frame(0, F + 2, -8))
    for x in (-5, -3, 3, 5): pilaster(Frame(x, F, -7), 9, w=9, d=4)
    for x in (-4, 4): wall_lamp(Frame(x, F + 3, -7)); gold_bars(Frame(x, F, -7), 3, 6)
    sign(Frame(-3, F + 6, -8), 112, "TREZOR", 1, 0)
    # krídla: dole prepážky, hore kancelárie
    @both
    def wing():
        fill(8, 6, -9, 12, 6, 8, "spruce_planks"); fill(8, F, -9, 8, 5, -9, LB)
        Frame(8, 6, -9, "w").box(0, 0, 15, 18 * 16, 16, 18, Q); Frame(8, 6, -9, "w").box(0, 13, 18, 18 * 16, 16, 20, "gold")
        balustrade(Frame(8, 7, -9, "w"), 18 * 16)
        teller(Frame(9, F, -2, "w"), 4); npc(10.6, F, 0, 90, "cartographer")
        ledger_shelf(Frame(12, F, -3, "w"), 6, 4, 6)
        desk(Frame(11, 7, -2, "w"), 2); npc(11.8, 7, -1, 90); chair(Frame(9, 7, -2, "e")); ledger_shelf(Frame(12, 7, -7, "w"), 4, 4, 2)
        bench(Frame(6, F, 8, "n"), 2); plant(Frame(4, F, 7), 6, 1.3)
    panel(Frame(11, F, -7, "w"), "credit_register", 3, 3); counter_sign(Frame(9, F, -2, "w"), 64, "ÚVERY"); counter_sign(Frame(-9, F, 1, "e"), 64, "KARTY")
    panel(Frame(-10, F, -6, "s"), "contract_table", 3, 1)
    for x, z in ((0, 5), (5, 0), (-5, 0), (0, -5), (4, 4), (-4, 4)): light(x, 6, z, 15)
    for a in range(0, 8): light(round(math.cos(a * .785) * 4), 17, round(math.sin(a * .785) * 4), 15)
    rug(-1, 5, 1, 8, F)
    for x in (12, -12): stairs(x, F, 7, "n", 5)
    LAMP[0] = "globe"
    a = Room(9, -9, 12, 8, 7, 4, "Úvery v krídle"); office(a); fill_rest(a, 3)
    b = Room(-12, -9, -9, 8, 7, 4, "Riaditeľstvo v krídle"); office(b); fill_rest(b, 3)
    c = Room(9, -9, 12, 8, F, 4, "Prepážky vpravo"); archive(c)
    d = Room(-12, -9, -9, 8, F, 4, "Prepážky vľavo"); archive(d)
    m = Room(-7, -7, 7, 8, F, 8, "Kruhová sála"); m.put(lambda f: bench(f, 2), 2, 1, n=3); m.put(lambda f: plant(f, 3), 1, 1, n=4)
    street(-17, 11, 17, 21); fill(-17, -1, -13, -15, -1, 10, PAVE); fill(15, -1, -13, 17, -1, 10, PAVE)
    both(lambda: (lamp_post(7, 0, 17), bed(10, 14, 15, 18), lamp_post(16, 0, 12), hedge(15, -9, 15, 8), tree(21, 8), tree(21, -6)))
    outside("ext", "Z námestia", 33, 32, 32, .2, k=.95)
    outside("ext2", "Vstup", 15, 22, -24, .02, at=(0, 7.4, 11))
    outside("top", "Kupola", 18, 26, -40, .5, at=(0, 20, 0))
    look("in1", "Kruhová sála", (.5, 4.8, 6.6), (.5, 5.6, -6), 88)
    look("in2", "Pohľad do kupoly", (4.4, 4.6, 4.4), (-1, 18, -2), 90)
    peek(a, "in3", "Úvery v krídle")


@podnik("Komerčná banka", 5, "Banková centrála", "25 × 21", ["6 pobočiek banky", "8 bankomatov", "úverový register", "2 zmluvné stoly", "strom holdingu"], "Korporátna veža: dvojpodlažná hala, päť poschodí kancelárií, zasadačka predstavenstva pod medenou korunou.")
def banka5():
    theme("green", ("sand", "sand_shade"), wood=("minecraft:block/dark_oak_planks", "minecraft:block/spruce_planks"))
    style(modern=False, trim='smooth_quartz')
    S, SS = "smooth_sandstone", "minecraft:block/sandstone_top"
    F = 1
    fill(-13, -1, -11, 13, 0, 11, "polished_blackstone_bricks")
    # podnož: hala na dve podlažia + poschodie
    room(-12, -10, 12, 10, F, 15, S)
    fill(-11, 0, -9, 11, 0, 9, checker("smooth_quartz", "polished_blackstone", "dark_prismarine", (-11, -9, 11, 9)))
    fill(-11, 10, -9, 11, 10, 9, "dark_prismarine"); fill(-11, 15, -9, 11, 15, 9, S)
    fs = faces(-12, -10, 12, 10, F)
    f = fs["s"][0]
    plinth(fs, 18, 5, "marble_dark", gaps=(("s", 154, 246), ("s", 12, 84), ("s", 316, 388)))
    for k, (g, L) in fs.items():
        for i in range(0, L, 4): pier(g, 16, 14, 7, i * 16 + 8, y=0 if (k, i) != ("s", 12) else 12 * 16, base=(k, i) != ("s", 12))
        for i in range(1, L - 1, 4):
            if k == "s" and i in (9, 13): continue
            office_window(g.at(i, 3 if not (k == "s" and i in (1, 21)) else 4, 0), 3, 5 if not (k == "s" and i in (1, 21)) else 4, spandrel=not (k == "s" and i in (1, 21)))
            office_window(g.at(i, 10, 0), 3, 3)
        g.box(-6, 244, 15, L * 16 + 6, 252, 26, Q); g.box(-8, 252, 15, L * 16 + 8, 258, 28, QL); g.box(-6, 240, 15, L * 16 + 6, 244, 24, "gold")
    for j in (1, 2, 3, 21, 22, 23): atm(f.at(j, 0, 0))
    # vstup cez dve podlažia
    fill(-3, F, 10, 3, 9, 10, AIR)
    e = Frame(-3, F, 10)
    W = 112
    for i, t in enumerate(("sand", "gold", "marble_dark", "sand_shade")):       # odstupňovaný portál
        for a, b in ((i * 5 - 2, i * 5 + 3), (W - i * 5 - 3, W - i * 5 + 2)): e.box(a, 0, 2, b, 144 - i * 7, 26 - i * 5, t)
        e.box(i * 5 - 2, 144 - i * 7, 2, W - i * 5 + 2, 149 - i * 7, 26 - i * 5, t)
    e.box(18, 52, 6, W - 18, 126, 7, "glass_warm", 6)
    for a in range(18, W - 17, 11): e.box(a - .8, 52, 5, a + .8, 126, 9, "gold")
    for y in (52, 76, 100): e.box(18, y, 4, W - 18, y + 3, 10, "gold_dark")
    emblem(e, 40, W / 2, 92, "coin", 9)
    for k in range(7):                                    # vejár lúčov nad dverami
        e.box(W / 2 - 1, 52, 9, W / 2 + 1, 74, 10, "gold", 0, ("z", -66 + k * 22, (W / 2, 52, 9)))
    for x in (18, 52, 58, W - 20): e.box(x, 0, 5, x + 2, 52, 10, "gold_dark")
    sign(f.at(8, 10, 0), 144, "BANKA", 2, -14, z=23); emblem(e, 50, W / 2, 200, "coin", 27)
    # terasa
    for k, (g, L) in faces(-12, -10, 12, 10, 17).items(): balustrade(g.at(0, 0, 0), L * 16)
    fill(-12, 16, -10, 12, 16, 10, S)
    both(lambda: (hedge(10, 6, 10, 8, 17), hedge(10, -8, 10, -6, 17)))
    for x in (-12, 12):                                   # nárožné vežičky podnože
        for z in (-10, 10):
            for y0, y1, r, t in ((-160, 0, 20, "sand"), (0, 8, 25, "sand_shade"), (8, 60, 19, "sand"), (60, 63, 22, "gold"), (63, 70, 25, "sand_shade")): cyl(x, z, 17, y0 if y0 > 0 else 0, y1, r, t) if y1 > 0 else None
            for a in range(8): Frame(x, 17, z).box(8 + math.cos(a * .785) * 19 - 3, 18, 8 + math.sin(a * .785) * 19 - 3, 8 + math.cos(a * .785) * 19 + 3, 50, 8 + math.sin(a * .785) * 19 + 3, "blue_dark" if a % 2 else "glow", 0 if a % 2 else 12)
            cone(x, z, 21, 25, 88, ("cop_roof", "cop_roof2"), bell=.35)
    # driek
    def shaft(X, y0, floors, step=3, off=1):
        fz = faces(-X, -X, X, X, y0)
        room(-X, -X, X, X, y0, y0 + floors * 5 - 1, S)
        L = 2 * X + 1
        for j in range(floors): fill(-X, y0 + j * 5 - 1, -X, X, y0 + j * 5 - 1, X, "spruce_planks")
        for k, (g, _) in fz.items():
            for i in range(0, L, 4 if X == 6 else step):
                pier(g, floors * 5, 10, 6, i * 16 + 8, base=False)
                g.box(i * 16 + 5, floors * 80, 14, i * 16 + 11, floors * 80 + 14, 22, Q); g.box(i * 16 + 6.5, floors * 80 + 14, 16, i * 16 + 9.5, floors * 80 + 20, 19, "gold")
            w = (4 if X == 6 else step) - 1
            for i in range(1, L - 1, w + 1):
                for j in range(floors): office_window(g.at(i, j * 5 + 1, 0), w, 3)
            g.box(-4, floors * 80 - 4, 14, L * 16 + 4, floors * 80 + 5, 24, Q); g.box(-3, floors * 80 - 8, 14, L * 16 + 3, floors * 80 - 4, 21, "gold")
        fill(-X, y0 + floors * 5 - 1, -X, X, y0 + floors * 5 - 1, X, S)
    shaft(8, 17, 4, 4); shaft(6, 37, 2); shaft(4, 47, 1, 2)
    for k, (g, L) in faces(-4, -4, 4, 4, 52).items(): balustrade(g, L * 16)
    roof(-3, -3, 3, 3, 52, 9, lambda h: -.3 + h * .28 if h < 5 else 1.1 + (h - 5) * .62, ("cop_roof", "cop_roof2"), core="waxed_oxidized_cut_copper")
    for k, (g, L) in faces(-3, -3, 3, 3, 52).items():
        g.box(38, 0, 8, 74, 58, 18, Q); g.box(44, 6, 18, 68, 50, 19, "glass_warm", 12); g.box(55, 6, 18.6, 57, 50, 20, "gold"); g.box(34, 58, 4, 78, 62, 20, "gold")
        for i in range(4): g.box(38 + i * 4, 62 + i * 4, 2, 74 - i * 4, 66 + i * 4, 17, "cop_roof")
    finial(Frame(0, 60, 0), 1.6); flag(0, 61, 0, 76, 32)
    # HALA
    for x in (-7, 7):
        for z in (-6, 0, 6): column(x, z, F, 9, r=7)
    for z in (-6, 0, 6): Frame(-11, 9, z).box(0, 8, 2, 368, 16, 14, Q); Frame(-11, 9, z).box(0, 6, 4, 368, 8, 12, "gold")
    for x in (-7, 0, 7): Frame(x, 9, -9).box(2, 8, 0, 14, 16, 304, Q)
    chandelier(Frame(0, 7, 3), 34, 14); chandelier(Frame(0, 7, -3), 34, 14)
    @both
    def hala():
        teller(Frame(8, F, -5, "w"), 3); mod(Frame(8, F, -2, "w"), "player_bank_branch"); teller(Frame(8, F, -1, "w"), 3); mod(Frame(8, F, 2, "w"), "player_bank_branch"); teller(Frame(8, F, 3, "w"), 2)
        for z in (-4, 0, 4): ledger_shelf(Frame(11, F, z - 1, "w"), 2, 4, z)
        npc(9.6, F, -3.5, 90); npc(9.6, F, .5, 90, "cartographer"); npc(9.6, F, 4, 90)
        lamps(5, ((10, -4), (10, 0), (10, 4)), 48)
        bench(Frame(5, F, 4, "w"), 2); bench(Frame(5, F, -3, "w"), 2); plant(Frame(5, F, 8), 3, 1.4); plant(Frame(3, F, -8), 5, 1.4)
        rope_post(Frame(4, F, 1), None)
        banner(Frame(7, 7, 3, "w")); banner(Frame(7, 7, -3, "w"))
    for a, b, t in ((-4, 1, "VKLADY"), (0, -1, "KARTY")): counter_sign(Frame(8, F, a - 1, "w"), 48, t)
    counter_sign(Frame(-8, F, 1, "e"), 48, "ÚVERY"); counter_sign(Frame(-8, F, -3, "e"), 48, "FIRMY")
    fill(-4, F, -7, 4, 9, -7, "polished_blackstone_bricks"); emblem(Frame(0, 5, -7), 60, 8, 20, "coin"); panel(Frame(0, F, -6), "credit_register", 3, 3)
    for x in (-3, 3): wall_lamp(Frame(x, 4, -6))
    rug(-1, -2, 1, 9, F)
    # schodisko: jadro vzadu, na terase dvere do veže
    LAMP[0] = "globe"
    fill(-11, 10, -9, 11, 10, 9, "dark_prismarine"); stairs(10, 1, -9, "w", 10); stairs(9, 11, -9, "w", 6)
    wipe(1, 17, -9, 3, 20, -7); fill(1, 17, -8, 3, 20, -8, S); door(Frame(2, 17, -8, "n"), 3, 1, False)
    for y in (17, 22, 27, 32, 37): stairs(3, y, -5, "w", 5)
    stairs(3, 42, 3, "w", 5)
    lift(-3, -3, (1, 11, 17, 22, 27, 32, 37, 42, 47))
    PL = ((office, "Úvery"), (archive, "Archív zmlúv"), (office, "Firemní klienti"), (kitchen, "Kuchynka"), (mail, "Podateľňa"), (broker, "Dealing"), (office, "Rezervy a riziko"), (lounge, "Salónik klientov"))
    see = {}
    partition(-11, -4, 11, -4, 11, 4, ((-7, -4), (0, -4), (7, -4)), "stripped_dark_oak_wood")
    for x in (-4, 4): partition(x, -3, x, 9, 11, 4, (), "stripped_dark_oak_wood")
    for x0, x1, fn, nm in ((-11, -5, archive, "Hlavný archív"), (-3, 3, board, "Schvaľovanie úverov"), (5, 11, office, "Oddelenie úverov")):
        q = Room(x0, -3, x1, 9, 11, 4, nm); fn(q); fill_rest(q, 3); see[nm] = q
    q = Room(-11, -8, 11, -5, 11, 4, "Chodba s čakárňou"); waiting(q); fill_rest(q, 2)
    for i, y in enumerate((17, 22, 27, 32)):
        partition(-7, -2, 7, -2, y, 4, ((-4, -2), (4, -2)), "stripped_dark_oak_wood"); partition(0, -1, 0, 7, y, 4, (), "stripped_dark_oak_wood")
        for j, (x0, x1) in enumerate(((-7, -1), (1, 7))):
            fn, nm = PL[i * 2 + j]
            q = Room(x0, -1, x1, 7, y, 4, nm); fn(q); fill_rest(q, 3); see[nm] = q
        q = Room(-7, -7, 7, -3, y, 4, f"Vestibul {i + 1}"); waiting(q); fill_rest(q, 1)
    v = Room(-5, -4, 5, 5, 37, 4, "Generálny riaditeľ"); office(v, True); fill_rest(v, 3)
    z = Room(-5, -4, 5, 5, 42, 4, "Predstavenstvo"); board(z); fill_rest(z, 2)
    panel(Frame(0, 47, -3), "holding_tree", 5, 4); h = Room(-3, -3, 3, 3, 47, 4, "Strom holdingu"); h.put(armchair, 1, 1, n=2, back=False)
    street(-16, 11, 16, 20); fill(-16, -1, -13, -14, -1, 10, PAVE); fill(14, -1, -13, 16, -1, 10, PAVE)
    fill(-4, 0, 11, 4, 0, 11, "smooth_sandstone_slab[type=bottom]")
    both(lambda: (lamp_post(6, 0, 15), lamp_post(14, 0, 15), bed(8, 17, 13, 19), cypress(15, 6), cypress(15, 0), cypress(15, -6), tree(20, 12), tree(21, -4)))
    outside("ext", "Celá veža", 63, 30, 33, .1)
    outside("ext2", "Vstup z ulice", 19, 27, -26, .02, at=(0, 9, 11))
    outside("top", "Koruna", 26, 14, -35, .3, at=(0, 49, 0))
    look("in1", "Hala", (.5, 4.2, 9.2), (.5, 5, -7), 95)
    peek(see["Dealing"], "in2"); peek(z, "in3")
