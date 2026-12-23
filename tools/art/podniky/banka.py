"""Komerčná banka: päť stavieb od rohovej pobočky po centrálu."""
from lib import *


def wood_floor(x0, z0, x1, z1, y, s="spruce_planks"): fill(x0, y, z0, x1, y, z1, s)


@podnik("Komerčná banka", 1, "Rohová pobočka", "11 × 9", ["1 pobočka banky", "1 bankomat"], "Malý mestský dom s výkladom a arkierom. Dole prepážka, hore kancelária vedúceho.")
def banka1():
    theme("green", ("cream", "sand_shade"))
    X, Z = 5, 4
    fill(-X, -1, -Z, X, 0, Z, "stone_bricks")
    brick = mix(("bricks", 100))
    room(-X, -Z, X, Z, 1, 9, lambda x, y, z: brick(x, y, z) if y < 6 else "smooth_sandstone")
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
    prof = lambda h: -.7 + h * .2 if h < 1 else -.5 + (h - 1) * .62
    roof(-X, -Z, X, Z, 10, 5, prof)
    fill(-3, 14, -2, 3, 14, 2, "polished_deepslate")
    for k, (g, L) in faces(-3, -2, 3, 2, 15).items(): cresting(g, L * 16)
    for i in (2, 7): dormer(f.at(i, 11, 0))
    for g in (fs["e"][0], fs["w"][0], fs["n"][0]): dormer(g.at(fs["e"][1] // 2 - 1 if g.f != "n" else 4, 11, 0))
    chimney(4, -3, 11, 16, 1, 1)
    # vnútro
    beams(-4, -3, 4, 3, 4)
    fitout(-4, -3, 4, 3, 1, 4); fitout(-4, -3, 4, 3, 6, 9)
    teller(Frame(-3, 1, -1), 2); mod(Frame(-1, 1, -1), "player_bank_branch"); teller(Frame(0, 1, -1), 2)
    counter_sign(Frame(-3, 1, -1), 80, "PREPÁŽKA")
    npc(-1.5, 1, -1.6, 0); npc(.5, 1, -1.6, 0, "cartographer")
    safe(Frame(-4, 1, -3), 2, 2); ledger_shelf(Frame(-2, 1, -3), 2, 3, 4)
    gold_bars(Frame(-4, 3, -3), 2, 3, 1, 1)
    flight(4, 1, -3, "w", 5); fill(0, 5, -3, 3, 5, -3, AIR)
    for i in range(5): put(4 - i, 5 if i == 4 else 1 + i, -3, "spruce_stairs[facing=west,half=bottom]")
    bench(Frame(-4, 1, 3, "e"), 2); plant(Frame(-4, 1, 0), 3); writing_desk(Frame(3, 1, 2, "w"))
    painting(Frame(4, 1, 0, "w"), 30, 24, -8, 30, "land"); rug(-1, 1, 1, 3, 1)
    lamps(4, ((-2, 1), (2, 1)), 2); light(0, 3, -2, 13)
    railing(Frame(0, 6, -2), 64)
    desk(Frame(-3, 6, 0), 2); npc(-2, 6, -.4, 0, level=5)
    chair(Frame(-2, 6, 2, "n")); armchair(Frame(2, 6, 2, "w")); round_table(Frame(2, 6, 1))
    ledger_shelf(Frame(-4, 6, -3), 3, 3, 2); plant(Frame(4, 6, 3), 5); rug(-3, 1, 0, 3, 6)
    painting(Frame(-4, 6, 1, "e"), 28, 22, -6, 26, "portrait")
    lamps(9, ((-2, 0), (2, 1)), 2)
    # okolie
    street(-8, 5, 8, 11); fill(-1, 0, 5, 1, 0, 5, "smooth_sandstone_slab[type=bottom]")
    for x in (-7, 7): lamp_post(x, 0, 9)
    bed(-8, 5, -6, 7); bed(6, 5, 8, 7); hedge(-7, -4, -7, 3); hedge(7, -4, 7, 3); tree(12, 1); tree(-12, -3)
    outside("ext", "Z ulice", 20, 17, 32, .16)
    outside("ext2", "Vchod, výklad a bankomat", 9, 13, -28, .02, at=(0, 4.4, 5))
    look("in1", "Prepážka", (3.6, 3.3, 2.9), (-2, 2.3, -2), 75)
    look("in2", "Kancelária vedúceho", (4.2, 8.3, -.6), (-2.6, 7.3, .8), 75)


@podnik("Komerčná banka", 2, "Meštianska banka", "11 × 15", ["2 pobočky banky", "2 bankomaty"], "Tehlový dom so stupňovitým štítom. Prízemie so sálou a trezorovou stenou, úvery na poschodí, vedenie pod strechou.")
def banka2():
    theme("green", ("sand", "sand_shade"))
    X, Z = 5, 7
    fill(-X, -1, -Z, X, 0, Z, "stone_bricks")
    brick = mix(("bricks", 100))
    room(-X, -Z, X, Z, 1, 16, brick)
    fill(-4, 0, -6, 4, 0, 6, checker("smooth_quartz", "polished_blackstone", "dark_prismarine", (-4, -6, 4, 6)))
    for y in (6, 11, 16): wood_floor(-4, -6, 4, 6, y)
    fs = faces(-X, -Z, X, Z, 1)
    f = fs["s"][0]
    plinth(fs, 12, gaps=(("s", 58, 118), ("s", 124, 164)))
    for k, (g, L) in fs.items():                          # pieskovcové pásy v tehle
        for y in range(0, 15):
            if y % 5 in (1, 3): g.box(-1.2, y * 16 + 4, 15, L * 16 + 1.2, y * 16 + 8, 17.2, Q)
    quoins(fs, 15)
    band(fs, 80, 6, gold=True); band(fs, 160, 6); band(fs, 238, 8, dent=True, sides="ew")
    arch(f.at(4, 0, 0), 3, 5, "minecraft:block/bricks", "door")
    arch(f.at(1, 1, 0), 2, 3, "minecraft:block/bricks", "glass")
    for i in (8, 9): atm(f.at(i, 0, 0))
    fill(3, 1, 6, 4, 3, 6, "spruce_planks")
    big_coin(f, 20, 74, 16, 136)
    for j in (1, 2):
        for i, w in ((1, 2), (8, 2)): arch(f.at(i, j * 5 + 1, 0), w, 3, "minecraft:block/bricks", "glass")
    arch(f.at(4, 6, 0), 3, 4, "minecraft:block/bricks", "glass"); arch(f.at(4, 11, 0), 3, 4, "minecraft:block/bricks", "glass")
    for i in (1, 8): flower_box(f.at(i, 11, 1), 32)
    b = f.at(3, 6, 1)                                     # balkón
    b.box(-4, -6, 0, 84, 0, 15, Q); b.box(-3, -9, 0, 83, -6, 13, QL)
    for a in (0, 26, 48, 72): b.box(a, -20, 0, a + 7, -9, 5, QL); b.box(a, -13, 5, a + 7, -9, 11, QL)
    railing(b.at(0, 0, 0), 80); railing(Frame(-3 + 5, 7, 8, "e").at(0, 0, 0), 14); railing(Frame(-2, 7, 8, "w").at(0, 0, 0), 14)
    sign(b.at(0, 0, 0), 80, "BANKA", 1, -14, z=15)
    # stupňovitý štít vpredu aj vzadu
    prof = lambda h: h * .78 - .1
    for g in (f.at(0, 15, 0), fs["n"][0].at(0, 15, 0)):
        for i in range(6):
            a, y = i * 16 + (0 if i < 5 else 4), i * 20
            g.box(a, y, 3, 176 - a, y + 20, 16, "minecraft:block/bricks")
            for p, q in ((a - 2, a + 18), (158 - a, 178 - a)): g.box(p, y + 20, 0, q, y + 23, 19, Q); g.box(p + 1, y + 23, 1, q - 1, y + 25, 18, QL)
            g.box(a, y + 4, 16, 176 - a, y + 8, 17.2, Q)
        g.box(74, 120, 0, 102, 128, 18, Q); g.box(80, 128, 4, 96, 134, 14, QL)
        g.oct(88, 9, 4, 134, 138, "gold_dark"); g.oct(88, 9, 6, 138, 148, "gold")
        for i in (0, 4): 
            for a in (i * 16 + 8, 168 - i * 16): g.oct(a, 9, 3, i * 20 + 25, i * 20 + 28, Q); g.oct(a, 9, 4.5, i * 20 + 28, i * 20 + 36, QL)
        emblem(g, 34, 88, 62, "coin"); g.box(84, 88, 16, 92, 104, 17, "soot"); g.box(82, 86, 16, 94, 88, 19, Q)
    roof(-X, -Z + 1, X, Z - 1, 16, 8, prof, ("clay_roof", "clay_roof2"), axis="z", over=0, core="terracotta")
    ridge(Frame(0, 23, 6, "e").at(0, 0, 0), 208, "clay_roof2")
    f.box(84, 316, 16, 92, 324, 36, DOK); f.oct(88, 32, 3, 306, 316, "iron_dark"); f.box(87, 290, 31, 89, 306, 33, "rope")
    for k in "ew":
        g = fs[k][0]
        for i in (2, 7, 11):
            for j in (0, 1, 2): window(g.at(i, j * 5 + 1, 0), 2, 3, hood="flat")
        dormer(g.at(3, 15, 0)); dormer(g.at(10, 15, 0))
    chimney(3, -4, 18, 24, 1, 2)
    g = fs["n"][0]
    door(g.at(8, 0, 0), 3)
    for i in (2,): window(g.at(i, 6, 0), 3, 3, hood="flat"); window(g.at(i, 11, 0), 3, 3, hood="flat")
    # vnútro: prízemie
    fitout(-4, -6, 4, 6, 1, 5); fitout(-4, -6, 4, 6, 7, 10); fitout(-4, -6, 4, 6, 12, 15)
    beams(-4, -6, 4, 6, 5); beams(-4, -6, 4, 6, 10); beams(-4, -6, 4, 6, 15)
    teller(Frame(-2, 1, 4, "e"), 3); mod(Frame(-2, 1, 1, "e"), "player_bank_branch"); teller(Frame(-2, 1, 0, "e"), 3)
    counter_sign(Frame(-2, 1, 3, "e"), 64, "VKLADY"); counter_sign(Frame(-2, 1, -1, "e"), 48, "ÚVERY")
    npc(-2.5, 1, 3.5, -90); npc(-2.5, 1, -.5, -90, "cartographer")
    ledger_shelf(Frame(-4, 1, 4, "e"), 2, 4, 3); filing(Frame(-4, 1, 0, "e"), 2, 3)
    fill(-4, 1, -4, 2, 5, -4, "tuff_bricks"); vault_door(Frame(-1, 3, -4))
    deposit_boxes(Frame(-4, 1, -6), 6, 4); gold_bars(Frame(-4, 1, -5), 3, 4)
    flight(4, 1, 3, "n", 6); fill(4, 6, -1, 4, 6, 2, AIR); flight(4, 7, 3, "n", 5); fill(4, 11, 0, 4, 11, 2, AIR)
    railing(Frame(3, 7, 2, "e"), 60); railing(Frame(3, 12, 2, "e"), 48)
    bench(Frame(3, 1, 0, "w"), 2); plant(Frame(3, 1, 5), 9); rug(0, -2, 1, 5, 1)
    lamps(5, ((0, 4), (0, 0), (-3, 2)), 2); light(0, 3, -5)
    # poschodie: úvery
    desk(Frame(-3, 7, 3), 2); npc(-2, 7, 2.6, 0, "cartographer"); chair(Frame(-2, 7, 5, "n"))
    desk(Frame(-3, 7, -2), 2); npc(-2, 7, -2.4, 0); chair(Frame(-2, 7, 0, "n")); chair(Frame(-3, 7, 0, "n"))
    ledger_shelf(Frame(-4, 7, -6), 5, 3, 7); filing(Frame(-4, 7, 1, "e"), 1, 2); painting(Frame(-4, 7, -3, "e"), 30, 24, -8, 26, "chart")
    rug(-1, -4, 1, 5, 7); lamps(10, ((-1, 3), (-1, -2)), 2); plant(Frame(2, 7, -6), 2)
    # podkrovie: vedenie
    meeting(Frame(-3, 12, 3), 4); desk(Frame(-2, 12, -4), 2); npc(-1, 12, -4.4, 0, level=5)
    fireplace(Frame(-4, 12, 0, "e"), 4); armchair(Frame(1, 12, -1, "w")); ledger_shelf(Frame(-4, 12, -6), 2, 3, 5); ledger_shelf(Frame(1, 12, -6), 2, 3, 8)
    lamps(15, ((-1, 3), (-1, -3)), 2)
    street(-8, 8, 8, 14)
    for x in (-7, 7): lamp_post(x, 0, 11)
    bench(Frame(-7, 0, 9, "s"), 2); hedge(-7, -7, -7, 7); hedge(7, -7, 7, 7); tree(12, 2); tree(-13, 5); tree(-12, -7)
    outside("ext", "Z ulice", 27, 17, 34, .14)
    outside("ext2", "Portál, balkón a bankomaty", 12, 14, -25, .03, at=(0, 6, 8))
    look("in1", "Sála a trezorová stena", (2.4, 3.6, 5.8), (-1, 2.8, -4), 85)
    look("in2", "Úvery na poschodí", (2.4, 9.4, 5.6), (-2, 7.8, -3), 85)
    look("in3", "Vedenie", (2.4, 14.4, 5.4), (-2.2, 13, -1.5), 85)


@podnik("Komerčná banka", 3, "Arkádová banka", "23 × 21", ["3 pobočky banky", "4 bankomaty", "zmluvný stôl"], "Pieskovcový palác s krytou arkádou, dvojpodlažnou sálou pod presklenou strechou a okrúhlym trezorom.")
def banka3():
    theme("green", ("sand", "sand_shade"))
    fill(-11, -1, -11, 11, 0, 9, "cut_sandstone")
    W1, W2 = "cut_sandstone", "smooth_sandstone"
    SS = "minecraft:block/sandstone_top"
    room(-11, -11, 11, 9, 1, 13, lambda x, y, z: W1 if y < 7 else W2)
    fill(-10, 1, 6, 10, 6, 6, W2); fill(-10, 0, -10, 10, 0, 8, checker("smooth_quartz", "polished_granite"))
    for x in range(-6, 7):
        for z in range(-5, 6):
            m = max(abs(x), abs(z))
            if m == 5 or (abs(x) == 6): put(x, 0, z, "polished_blackstone")
            elif m == 2: put(x, 0, z, "waxed_cut_copper")
    fill(-10, 7, -10, 10, 7, 8, "spruce_planks"); fill(-6, 7, -5, 6, 7, 5, AIR); fill(-10, 13, -10, 10, 13, 8, "dark_oak_planks"); fill(-3, 13, -4, 3, 13, 4, AIR)
    fs = faces(-11, -11, 11, 9, 1)
    f = fs["s"][0]
    plinth(fs, 14, 4, gaps=[("s", (2 + 4 * i) * 16 - 6, (5 + 4 * i) * 16 + 6) for i in range(5)])
    quoins(fs, 6, d=2.4)
    band(fs, 92, 10, 1.1, gold=True, dent=True); band(fs, 190, 16, 1.3, gold=True, dent=True)
    for k, (g, L) in fs.items(): g.box(-2, 7 * 16 + 6, 15, L * 16 + 2, 7 * 16 + 12, 18, QL)
    for i in range(5):
        arch(f.at(2 + 4 * i, 0, 0), 3, 5, SS, "open")
        arch(f.at(2 + 4 * i, 8, 0), 3, 4, SS, "glass")
        if i in (0, 4): flower_box(f.at(2 + 4 * i, 8, 1), 48)
    for i in range(6):
        g = f.at(4 * i, 7, 1) if i < 5 else f.at(22, 7, 1)
        g = Frame(-11 + (4 * i + 1 if 0 < i < 5 else 0 if i == 0 else 22), 8, 10)
        pilaster(g, 5, w=9, d=4)
    for i in range(4): emblem(f, 14, (5.5 + 4 * i) * 16 + 0, 74, "coin")
    b = f.at(5, 7, 1)                                     # balkón nad stredom
    b.box(8, 3, 0, 200, 10, 20, Q); b.box(10, 0, 0, 198, 3, 17, QL)
    for a in (20, 60, 100, 140, 180): b.box(a, -14, 0, a + 8, 0, 6, QL); b.box(a, -7, 6, a + 8, 0, 14, Q)
    balustrade(Frame(-6, 8, 10).at(0, 0, 0), 208, y=10)
    sign(f.at(6, 5, 0), 176, "SPORITEĽŇA", 1, 13, z=31)
    # vnútorná stena arkády
    g = Frame(-11, 1, 6)
    arch(g.at(10, 0, 0), 3, 5, SS, "door")
    for i in (3, 4, 18, 19): atm(g.at(i, 0, 0))
    for i in (7, 14): window(g.at(i, 1, 0), 2, 3, hood="flat")
    for x in range(-10, 11, 4): hanging_lamp(Frame(x, 5, 8), 16)
    for x in (-6, 6): bench(Frame(x + 1, 1, 7, "n"), 2)
    for x in (-10, 10): fill(x, 1, 5, x, 1, 5, AIR)
    for k in "ew":
        g = fs[k][0]
        for i in (4, 9, 15):
            window(g.at(i, 1, 0), 3, 4, hood="gable"); arch(g.at(i, 8, 0), 3, 4, SS, "glass")
    g = fs["n"][0]
    for i in (2, 6, 14, 18): window(g.at(i, 8, 0), 3, 3, hood="flat")
    for i in (2, 18): window(g.at(i, 1, 0), 2, 3, hood="flat")
    arch(g.at(10, 8, 0), 3, 4, SS, "glass")
    # strecha a svetlík
    roof(-11, -11, 11, 9, 14, 3, lambda h: -.9 + h * 1.9, ("clay_roof", "clay_roof2"), core="terracotta", row=4, well=(-3, -4, 3, 4))
    fill(-5, 16, -6, 5, 16, 6, lambda x, y, z: "smooth_sandstone"); fill(-3, 14, -4, 3, 16, 4, AIR); room(-4, -5, 4, 5, 14, 17, W2)
    sk = faces(-4, -5, 4, 5, 17)
    for k, (g, L) in sk.items(): g.box(-3, 10, 15, L * 16 + 3, 16, 20, Q)
    barrel(-4, 4, -5, 5, 18, 56)
    for z, fc in ((-5, "n"), (5, "s")):                   # čelá svetlíka
        g = Frame(-4 if fc == "s" else 4, 18, z, fc)
        for k in range(14):
            w = round(72 * math.sqrt(1 - (k / 14) ** 2))
            g.box(72 - w, k * 4, 9, 72 + w, k * 4 + 4, 10, "glass")
        for a in (-48, -24, 0, 24, 48): g.box(72 + a - 1, 0, 8, 72 + a + 1, 56 * math.sqrt(1 - (a / 72) ** 2), 12, "iron_dark")
        g.box(0, 0, 7, 144, 3, 13, "iron_dark")
    both(lambda: chimney(9, -8, 15, 18, 1, 2))
    # sála
    for x in (-6, 6):
        for z in (-5, 0, 5): column(x, z, 1, 6, r=5.5); column(x, z, 8, 12, r=4.5)
    for g, L in ((Frame(-6, 7, -6), 13), (Frame(6, 7, 6, "n"), 13), (Frame(-7, 7, 5, "e"), 11), (Frame(7, 7, -5, "w"), 11)):
        g.box(0, 0, 16, L * 16, 5, 19, Q); g.box(0, 5, 16, L * 16, 11, 21, QL); g.box(0, 11, 16, L * 16, 16, 23, Q); g.box(0, 9.5, 16, L * 16, 11, 22, "gold")
        balustrade(g.at(0, 1, 0), L * 16)
    chandelier(Frame(0, 10, 0), 34, 70)
    @both
    def side():
        teller(Frame(7, 1, -5, "w"), 4); mod(Frame(7, 1, -1, "w"), "player_bank_branch"); teller(Frame(7, 1, 0, "w"), 4)
        for z in (-4, 0, 3): ledger_shelf(Frame(10, 1, z - 1, "w"), 1, 5, z)
        npc(8.6, 1, -2.5, 90); npc(8.6, 1, 2.5, 90, "cartographer")
        lamps(6, ((9, -3), (9, 2)), 2); lamps(12, ((9, -4), (9, 2)), 6)
        ledger_shelf(Frame(10, 8, -6, "w"), 2, 4, 4); desk(Frame(9, 8, -1, "w"), 2, seat=True); npc(9.7, 8, 0, 90)
        plant(Frame(5, 1, 5), 3, 1.1); rope_post(Frame(3, 1, 3), None)
        hanging_lamp(Frame(4, 5, 5), 24)
    counter_sign(Frame(7, 1, -4, "w"), 48, "VKLADY"); counter_sign(Frame(7, 1, 1, "w"), 48, "KARTY")
    counter_sign(Frame(-7, 1, 3, "e"), 48, "ÚVERY"); counter_sign(Frame(-7, 1, -2, "e"), 48, "FIRMY")
    fill(-10, 1, -6, 10, 6, -6, "tuff_bricks"); vault_door(Frame(0, 3, -6))
    for x in (-5, -3, 3, 5): pilaster(Frame(x, 1, -5), 6, w=10, d=4)
    for x in (-4, 4): wall_lamp(Frame(x, 4, -5)); gold_bars(Frame(x, 1, -5), 3, 5)
    deposit_boxes(Frame(-7, 1, -10), 15, 4)
    for x in (-6, -4, 4, 6): gold_bars(Frame(x, 1, -8), 3, 5)
    money_sack(Frame(2, 1, -9), 8, 8); lamps(5, ((-4, -8), (0, -8), (4, -8)), 16)
    # schody na galériu: v rohu za arkádou
    fill(-10, 7, 7, -4, 7, 8, "spruce_planks")
    flight(-10, 1, -9, "e", 7, w=1); fill(-9, 7, -9, -5, 7, -9, AIR); fill(-10, 1, -6, -10, 3, -6, AIR); railing(Frame(-9, 8, -8), 80)
    # galéria: zmluvná miestnosť nad arkádou
    panel(Frame(0, 8, 8, "n"), "contract_table", 3, 1)
    rug(-3, 7, 3, 7, 8); both(lambda: armchair(Frame(4, 8, 8, "n"))); both(lambda: plant(Frame(6, 8, 8), 5))
    rug(-1, -4, 1, 5, 1)
    street(-14, 10, 14, 18); fill(-14, -1, -13, -12, -1, 9, PAVE); fill(12, -1, -13, 14, -1, 9, PAVE)
    fill(-10, 0, 10, 10, 0, 10, "smooth_sandstone_slab[type=bottom]")
    both(lambda: (lamp_post(10, 0, 14), bed(6, 16, 12, 18), cypress(13, 11, 6), cypress(13, 4, 6), cypress(13, -4, 6), tree(19, 6), tree(19, -8)))
    for x in (-5, 5): bench(Frame(x, 0, 16, "s" if x > 9 else "n"), 2)
    outside("ext", "Z námestia", 22, 30, 32, .24, k=.95)
    outside("ext2", "Arkáda", 11, 22, -24, .05, at=(-1, 5.4, 9))
    outside("top", "Presklený svetlík", 13, 23, -38, .75, at=(0, 13, 0))
    look("in1", "Sála od vchodu", (.5, 4.6, 5.2), (.5, 5.4, -6), 95)
    look("in2", "Z galérie", (-8.2, 10.4, 5), (3, 5, -5), 80)


@podnik("Komerčná banka", 4, "Banka s kupolou", "27 × 21", ["4 pobočky banky", "6 bankomatov", "úverový register", "zmluvný stôl"], "Reprezentačný dom s medenou kupolou. Kruhový pult pod kupolou, trezor v osi, kancelárie v krídlach.")
def banka4():
    theme("green", ("lime", "lime_shade"))
    LB, LM = mix(("calcite", 100)), "minecraft:block/calcite"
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
        flight(12, F, 7, "n", 5); fill(12, 6, 3, 12, 6, 6, AIR); railing(Frame(11, 7, 6, "e"), 64)
        desk(Frame(11, 7, -2, "w"), 2); npc(11.8, 7, -1, 90); chair(Frame(9, 7, -2, "e")); ledger_shelf(Frame(12, 7, -7, "w"), 4, 4, 2)
        lamps(10, ((10, -5), (10, 0), (10, 5)), 2); lamps(5, ((10, -5), (10, 0), (10, 5)), 2)
        bench(Frame(6, F, 8, "n"), 2); plant(Frame(4, F, 7), 6, 1.3)
    panel(Frame(11, F, -7, "w"), "credit_register", 3, 3); counter_sign(Frame(9, F, -2, "w"), 64, "ÚVERY"); counter_sign(Frame(-9, F, 1, "e"), 64, "KARTY")
    panel(Frame(-10, F, -6, "s"), "contract_table", 3, 1)
    for x, z in ((0, 5), (5, 0), (-5, 0), (0, -5), (4, 4), (-4, 4)): light(x, 6, z, 15)
    for a in range(0, 8): light(round(math.cos(a * .785) * 4), 17, round(math.sin(a * .785) * 4), 15)
    rug(-1, 5, 1, 8, F)
    street(-17, 11, 17, 21); fill(-17, -1, -13, -15, -1, 10, PAVE); fill(15, -1, -13, 17, -1, 10, PAVE)
    both(lambda: (lamp_post(7, 0, 17), bed(10, 14, 15, 18), lamp_post(16, 0, 12), hedge(15, -9, 15, 8), tree(21, 8), tree(21, -6)))
    outside("ext", "Z námestia", 33, 32, 32, .2, k=.95)
    outside("ext2", "Vstup", 15, 22, -24, .02, at=(0, 7.4, 11))
    outside("top", "Kupola", 18, 26, -40, .5, at=(0, 20, 0))
    look("in1", "Kruhová sála", (.5, 4.8, 6.6), (.5, 5.6, -6), 88)
    look("in2", "Pohľad do kupoly", (4.4, 4.6, 4.4), (-1, 18, -2), 90)
    look("in3", "Kancelária v krídle", (9.4, 9, -8.4), (11, 7.8, 0), 85)


@podnik("Komerčná banka", 5, "Banková centrála", "25 × 21", ["6 pobočiek banky", "8 bankomatov", "úverový register", "2 zmluvné stoly", "strom holdingu"], "Korporátna veža: dvojpodlažná hala, päť poschodí kancelárií, zasadačka predstavenstva pod medenou korunou.")
def banka5():
    theme("green", ("sand", "sand_shade"), wood=("minecraft:block/dark_oak_planks", "minecraft:block/spruce_planks"))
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
    # schodisko: jadro vzadu
    def stairs(y, n, x=3):
        flight(x, y, -6 if y > 16 else -9, "w", n); fill(x - n + 1, y + n - 1, -6 if y > 16 else -9, x - 1, y + n - 1, -6 if y > 16 else -9, AIR)
        for i in range(n): put(x - i, y + i, -6 if y > 16 else -9, "spruce_stairs[facing=west,half=bottom]")
        railing(Frame(x - n + 1, y + n, (-6 if y > 16 else -9) + 1), n * 16 - 16)
    stairs(1, 10, 9); 
    flight(9, 11, -9, "w", 6); fill(4, 15, -9, 8, 16, -9, AIR)
    for y in (17, 22, 27, 32, 37): stairs(y, 5)
    # poschodie nad halou
    @both
    def p2():
        for z in (-5, -1, 3): desk(Frame(5, 11, z), 2); npc(6, 11, z - .4, 0, ("librarian", "cartographer")[z % 2])
        filing(Frame(11, 11, -4, "w"), 3, 2); ledger_shelf(Frame(11, 11, 2, "w"), 3, 3, 3); plant(Frame(10, 11, 8), 2)
        lamps(14, ((6, -4), (6, 0), (6, 4)), 2)
    rug(-2, -6, 2, 8, 11); panel(Frame(0, 11, -3), "contract_table", 3, 1); lamps(14, ((0, 5), (0, -3)), 2)
    fitout(-11, -9, 11, 9, 11, 14)
    for y in (17, 22, 27, 32): fitout(-7, -7, 7, 7, y, y + 3); beams(-7, -7, 7, 7, y + 3, every=4)
    for y in (37, 42): fitout(-5, -5, 5, 5, y, y + 3); beams(-5, -5, 5, 5, y + 3, every=5)
    # dlhé zástavy na drieku
    for x in (-4, 0, 4): long_banner(Frame(x, 35, 9, "s"), 12, 100)
    # kancelárske poschodia
    for i, y in enumerate((17, 22, 27, 32)):
        @both
        def fl():
            if i % 2 == 0:
                desk(Frame(3, y, 0), 2); desk(Frame(3, y, 4), 2); npc(4, y, -.4, 0); npc(4, y, 3.6, 0, "cartographer")
                filing(Frame(7, y, -1, "w"), 2, 2); plant(Frame(7, y, 7), y)
            else:
                meeting(Frame(2, y, 4), 4) if not kit._mirror else (desk(Frame(3, y, 1), 2), armchair(Frame(4, y, 5, "w")), round_table(Frame(3, y, 5), item="coins"))
                ledger_shelf(Frame(7, y, -3, "w"), 4, 3, y)
            lamps(y + 3, ((4, 1), (4, 5)), 2)
        painting(Frame(-6, y, -7), 34, 26, 0, 20, ("chart", "land", "map", "house")[i]); rug(-1, -4, 1, 6, y)
    # vedenie
    for y in (37,):
        desk(Frame(-1, y, 0), 3); npc(.5, y, -.6, 0, level=5); both(lambda: armchair(Frame(2, y, 3, "n"))); both(lambda: ledger_shelf(Frame(5, y, -3, "w"), 5, 3, 4))
        rug(-2, 1, 2, 4, y); lamps(y + 3, ((-3, 1), (3, 1)), 2)
    meeting(Frame(-3, 42, 1), 7); lamps(45, ((-3, 1), (0, 1), (3, 1)), 2); both(lambda: plant(Frame(5, 42, 5), 4)); painting(Frame(-3, 42, -5), 90, 34, 10, 12, "map")
    fill(-1, 41, -5, 2, 41, -5, "spruce_planks")
    panel(Frame(0, 47, -3), "holding_tree", 5, 4); lamps(50, ((-2, 2), (2, 2)), 2); both(lambda: armchair(Frame(2, 47, 2, "n")))
    street(-16, 11, 16, 20); fill(-16, -1, -13, -14, -1, 10, PAVE); fill(14, -1, -13, 16, -1, 10, PAVE)
    fill(-4, 0, 11, 4, 0, 11, "smooth_sandstone_slab[type=bottom]")
    both(lambda: (lamp_post(6, 0, 15), lamp_post(14, 0, 15), bed(8, 17, 13, 19), cypress(15, 6), cypress(15, 0), cypress(15, -6), tree(20, 12), tree(21, -4)))
    outside("ext", "Celá veža", 63, 30, 33, .1)
    outside("ext2", "Vstup z ulice", 19, 27, -26, .02, at=(0, 9, 11))
    outside("top", "Koruna", 26, 14, -35, .3, at=(0, 49, 0))
    look("in1", "Hala", (.5, 4.2, 9.2), (.5, 5, -7), 95)
    look("in2", "Kancelárie", (-6.4, 19.4, 7), (3, 18, -1), 90)
    look("in3", "Zasadačka", (5, 44.6, 4.8), (-2, 43, -1), 90)
