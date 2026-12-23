"""Poisťovňa: päť stavieb od hrázdenej kancelárie po gotické sídlo."""
from lib import *

BR = "minecraft:block/bricks"


@podnik("Poisťovňa", 1, "Poisťovacia kancelária", "9 × 11", ["1 mapový stôl", "značka poisťovne"], "Hrázdený domček s presahom do ulice. Dole mapový stôl a priehradka, hore archív zmlúv.")
def poistovna1():
    theme("burg", ("sand", "sand_shade"))
    fill(-4, -1, -5, 4, 0, 4, "cobblestone")
    stone = mix(("stone_bricks", 60), ("cobblestone", 22), ("andesite", 18))
    room(-4, -5, 4, 4, 1, 4, stone); room(-4, -5, 4, 5, 5, 9, "smooth_quartz")
    fill(-3, 0, -4, 3, 0, 3, "spruce_planks"); fill(-3, 5, -4, 3, 5, 4, "spruce_planks"); fill(-4, 5, 5, 4, 5, 5, "dark_oak_planks")
    g0, u = faces(-4, -5, 4, 4, 1), faces(-4, -5, 4, 5, 6)
    f = g0["s"][0]
    plinth(g0, 9, 2, gaps=(("s", 74, 134),))
    quoins(g0, 4, sides="senw")
    shopfront(f.at(1, 0, 0), 3, awn=False)
    door(f.at(5, 0, 0), 3, 1, hood=False); f.at(5, 0, 0)
    mod(f.at(7, 1, 1), "insurance_plaque", state=1)
    wall_lamp(f.at(4, 1, 1).at(0, 0, 0))
    # presah poschodia: konzoly a trám
    for a in (0, 2, 4, 6, 8): c = Frame(-4 + a, 4, 5); c.box(5, 4, 0, 11, 16, 14, DOK); c.box(5.5, -4, 0, 10.5, 4, 8, DOK); c.box(6, -9, 0, 10, -4, 4, DOK)
    F = u["s"][0]
    F.box(-3, -16, 15, 147, -10, 20, DOK); F.box(-2, -10, 15, 146, -2, 17, SPR)
    sign(F.at(1, 0, 0), 112, "POISŤOVŇA", 1, -17, z=20)
    for i in (1, 6): window(F.at(i, 1, 0), 2, 2, hood="none", box=True)
    window(F.at(4, 1, 0), 1, 2, hood="none")
    timber(F, 9, 4, (2.5, 60, 84, 141.5), ((4, 6, 14, 60), (140, 6, 130, 60)), rails=(0, 59))
    for k in "ew":
        g = u[k][0]
        for i in (2, 7): window(g.at(i, 1, 0), 2, 2, hood="none", box=True)
        timber(g, 11, 4, (2.5, 28, 68, 88, 108, 148, 173.5), ((70, 6, 86, 58), (106, 6, 90, 58)), rails=(0, 59))
        window(g0[k][0].at(3, 1, 0), 2, 2, hood="flat")
    g = u["n"][0]
    window(g.at(3, 1, 0), 3, 2, hood="none"); timber(g, 9, 4, (2.5, 44, 100, 141.5), ((4, 6, 42, 58), (140, 6, 102, 58)), rails=(0, 59))
    door(g0["n"][0].at(1, 0, 0), 3)
    # strecha so štítmi
    prof = lambda h: h * .72 - .05
    roof(-4, -5, 4, 5, 10, 7, lambda h: prof(h) - .45, ("clay_roof", "clay_roof2"), axis="z", over=.6, core="terracotta")
    ridge(Frame(0, 16, 5, "e").at(0, 0, 0), 176, "clay_roof2")
    for g in (u["s"][0].at(0, 4, 0), u["n"][0].at(0, 4, 0)):
        gable_wall(g, 9, 7, prof, "minecraft:block/quartz_block_bottom", trim=None)
        for x, y0, y1 in ((28, 0, 36), (116, 0, 36), (56, 0, 68), (88, 0, 68)): g.box(x - 2.5, y0, 15, x + 2.5, y1, 18, DOK)
        for y, w in ((0, 72), (34, 50), (66, 29)): g.box(72 - w, y, 15, 72 + w, y + 5, 18.6, DOK)
        beam(g, 6, 4, 26, 34); beam(g, 138, 4, 118, 34)
        g.box(58.5, 39, 16, 85.5, 66, 16.6, "glass_warm", 9); g.box(71, 39, 16, 73, 66, 18, DOK); g.box(58, 51, 16, 86, 53, 18, DOK)
        emblem(g, 18, 72, 86, "shield", 16)
        for s in (0, 1):                                  # veterná doska
            for k in range(14):
                a = prof(k / 2) * 16 - 9
                x0, x1 = (a, a + 11) if s == 0 else (144 - a - 11, 144 - a)
                g.box(x0, k * 8 - 5, 24, x1, k * 8 + 5, 27.6, DOK)
    fill(-3, 10, -4, 3, 10, 4, "spruce_planks"); chimney(3, -3, 11, 17)
    hang_sign(Frame(4, 7, 6), "shield", 18)
    # vnútro
    fitout(-3, -4, 3, 3, 1, 4); fitout(-3, -4, 3, 4, 6, 9); beams(-3, -4, 3, 3, 4); beams(-3, -4, 3, 4, 9)
    panel(Frame(-1, 1, 0), "insurance_table", 3, 1); npc(-.5, 1, -1, 0, "cartographer", level=5)
    ledger_shelf(Frame(-3, 1, -4), 2, 4, 3); filing(Frame(-1, 1, -4), 1, 2); painting(Frame(-1, 1, -4), 22, 18, -3, 38, "map")
    flight(3, 1, 0, "n", 5); fill(3, 5, -3, 3, 5, -1, AIR); railing(Frame(2, 6, -1, "e"), 48)
    chair(Frame(-2, 1, 2, "n")); chair(Frame(0, 1, 2, "n")); plant(Frame(-3, 1, 3), 4, .9); rug(-2, 1, 1, 3, 1); buckets(Frame(-3, 1, 1, "e"), 2)
    hanging_lamp(Frame(-1, 4, 1), 2); hanging_lamp(Frame(0, 9, 1), 2); light(2, 3, 2, 13)
    desk(Frame(-2, 6, 1), 2); npc(-1, 6, .6, 0); ledger_shelf(Frame(-3, 6, -4), 5, 4, 8); armchair(Frame(2, 6, 3, "w")); rug(-2, 2, 1, 4, 6)
    painting(Frame(-3, 6, 0, "e"), 26, 20, -6, 30, "house")
    street(-7, 5, 7, 11); fill(1, 0, 5, 1, 0, 5, "stone_brick_slab[type=bottom]")
    lamp_post(-6, 0, 9); bed(3, 6, 6, 7); bed(-7, 6, -4, 6); hedge(-6, -5, -6, 4); tree(10, -2); tree(-11, 2); bench(Frame(5, 0, 9, "n"), 2)
    outside("ext", "Z ulice", 20, 14, 33, .12)
    outside("ext2", "Priečelie", 11, 11, -24, .02, at=(0, 5, 5))
    look("in1", "Mapový stôl", (1.7, 3.5, 3.6), (-1.4, 1.8, -1.2), 80)
    look("in2", "Archív zmlúv", (3.2, 8.4, 4.4), (-1.4, 7.2, -1.6), 78)


@podnik("Poisťovňa", 2, "Strážna poisťovňa", "17 × 13", ["1 mapový stôl", "zmluvný stôl", "značka poisťovne"], "Poisťovňa s vlastnými hasičmi: požiarna veža so zvonom, garáž so striekačkou, kancelárie na poschodí.")
def poistovna2():
    theme("burg", ("sand", "sand_shade"))
    fill(-8, -1, -6, 8, 0, 6, "stone_bricks")
    st = mix(("stone_bricks", 72), ("andesite", 16), ("cracked_stone_bricks", 12))
    room(-3, -6, 8, 5, 1, 11, lambda x, y, z: st(x, y, z) if y < 7 else "smooth_sandstone")
    fill(-2, 0, -5, 7, 0, 4, checker("polished_andesite", "stone_bricks")); fill(-2, 6, -5, 7, 6, 4, "spruce_planks"); fill(-2, 11, -5, 7, 11, 4, "spruce_planks")
    b = faces(-3, -6, 8, 5, 1)
    f = b["s"][0]
    # veža
    room(-8, 1, -3, 6, 1, 25, st)
    t = faces(-8, 1, -3, 6, 1)
    T = t["s"][0]
    for y in (6, 11, 16, 21): fill(-7, y, 2, -4, y, 5, "spruce_planks")
    plinth(b, 12, 4, gaps=(("s", 84, 172),)); plinth(t, 14, 5, gaps=(("s", 26, 70),))
    band(b, 92, 6, gold=True, sides="sen"); band(b, 164, 11, 1.2, dent=True, sides="sen"); quoins(b, 10, sides="sen"); quoins(t, 20)
    for y in (92, 172, 252): band(t, y, 5, .8)
    # brány a okná
    arch(f.at(5, 0, 0), 6, 5, "minecraft:block/stone_bricks", "open", rise=30, trim="burg")
    for x in (5, 10):                                     # otvorené krídla garáže
        g = f.at(x, 0, 1); a = 0 if x == 5 else 13
        g.box(a, 0, 3, a + 3, 50, 46, "burg"); 
        for y in (6, 28): g.box(a - .8, y, 7, a + 3.8, y + 16, 42, "burg_dark")
        for y in (4, 24, 45): g.box(a - 1, y, 3, a + 4, y + 2, 46, "gold_dark")
    window(f.at(2, 1, 0), 2, 3, hood="gable")
    for i in (2, 5, 9): window(f.at(i, 7, 0), 2, 3, hood="gable" if i != 5 else "flat", box=True)
    window(f.at(7, 7, 0), 1, 3, hood="flat")
    sign(f.at(5, 5, 0), 96, "HASIČI", 1, 12)
    door(T.at(2, 0, 0), 3, 2); sign(T.at(0, 4, 0), 96, "POISŤOVŇA", 1, 9)
    mod(T.at(4, 1, 1), "insurance_plaque", state=1)
    emblem(T, 44, 48, 8 * 16 + 8, "shield")
    for k, (g, L) in t.items():
        for y in (12, 17): arch(g.at(2, y, 0), 2, 3, "minecraft:block/stone_bricks", "glass", warm=y == 17)
    window(t["w"][0].at(2, 7, 0), 2, 3, hood="flat"); window(t["w"][0].at(2, 1, 0), 2, 3, hood="flat")
    # ochodza so zvonom
    for k, (g, L) in faces(-8, 1, -3, 6, 21).items():
        for i in range(L * 2): g.box(i * 8 + 1, -10, 14, i * 8 + 6, 0, 24, "sand_shade"); g.box(i * 8 + 2, -16, 14, i * 8 + 5, -10, 20, "sand")
        g.box(-16, 0, 0, L * 16 + 16, 5, 32, Q); g.box(-17, 5, 14, L * 16 + 17, 7, 33, QL)
    fill(-7, 22, 2, -4, 25, 5, AIR); fill(-8, 22, 1, -3, 25, 6, AIR); fill(-7, 21, 2, -4, 21, 5, "smooth_stone")
    for k, (g, L) in faces(-9, 0, -2, 7, 21).items(): railing(g.at(0, 0, 0), L * 16, y=7, h=16)
    for x in (-8, -3):
        for z in (1, 6): Frame(x, 21, z).box(4, 7, 4, 12, 80, 12, DOK); Frame(x, 21, z).box(3, 7, 3, 13, 12, 13, Q)
    for k, (g, L) in faces(-8, 1, -3, 6, 21).items(): beam(g, 12, 56, 26, 72, z=5, d=2, w=3); beam(g, 84, 56, 70, 72, z=5, d=2, w=3); g.box(0, 72, 3, 96, 80, 13, DOK)
    bell(Frame(-6, 23, 3).at(0, 0, 0), 1.0, frame=False); B = Frame(-6, 23, 3)
    n = len(kit.boxes); 
    B.box(-20, 34, 6, 36, 38, 10, DOK); B.box(7, 16, 7, 9, 34, 9, "iron_dark")
    roof(-8, 1, -3, 6, 26, 8, lambda h: -.9 + h * .3 if h < 1 else -.6 + (h - 1) * .55, ("clay_roof", "clay_roof2"), core="terracotta")
    Z = Frame(-6, 33, 3); Z.oct(16, 16, 3, 0, 6, "gold_dark"); Z.oct(16, 16, 5, 6, 14, "gold"); flag(-5, 33, 4, 52, 24)
    # strecha domu
    roof(-3, -6, 8, 5, 12, 6, lambda h: -.8 + h * .95, ("clay_roof", "clay_roof2"), core="terracotta", row=4)
    for i in (3, 8): dormer(f.at(i, 12, 0))
    dormer(b["e"][0].at(5, 12, 0)); chimney(5, -3, 14, 19, 1, 2)
    for i in (1, 5, 9): window(b["e"][0].at(i, 7, 0), 2, 3, hood="flat"); window(b["e"][0].at(i, 1, 0), 2, 3, hood="flat")
    for i in (1, 5, 9): window(b["n"][0].at(i, 7, 0), 2, 3, hood="flat")
    door(b["n"][0].at(8, 0, 0), 3); window(b["n"][0].at(3, 1, 0), 3, 3, hood="flat"); window(b["w"][0].at(2, 7, 0), 2, 3, hood="flat"); window(b["w"][0].at(2, 1, 0), 2, 3, hood="flat")
    # vnútro: garáž a kancelária
    fill(1, 1, -5, 1, 5, 4, st); fill(1, 1, 1, 1, 3, 2, AIR); fill(-3, 1, 3, -3, 3, 4, AIR)
    fire_engine(Frame(3, 1, 0)); buckets(Frame(3, 1, -5), 3); buckets(Frame(7, 1, -3, "w"), 2); npc(6.4, 1, 3, 200, "armorer"); npc(2.6, 1, -2.6, -30, "weaponsmith")
    for a in (0, 12): Frame(6, 1, -5).box(a + 2, 0, 3, a + 4, 74, 5, "wood_light")
    for y in range(6, 72, 9): Frame(6, 1, -5).box(4, y, 3.4, 14, y + 1.6, 4.6, "wood_light")
    lamps(5, ((4, 2), (4, -3)), 2); lamps(5, ((-1, 2), (-1, -3)), 2)
    panel(Frame(-1, 1, -2), "insurance_table", 3, 1); npc(-.5, 1, -3, 0, "cartographer", level=5); ledger_shelf(Frame(-2, 1, -5), 3, 4, 3); chair(Frame(-1, 1, 0, "n")); plant(Frame(0, 1, 4), 5)
    painting(Frame(0, 1, -1, "w"), 36, 26, -10, 30, "map")
    # schody vo veži a chodba hore
    for k, y in enumerate((1, 6, 11, 16)):                 # točité schody okolo stien veže
        path = [(-7, 5), (-7, 4), (-7, 3), (-7, 2), (-6, 2)] if k % 2 == 0 else [(-4, 2), (-4, 3), (-4, 4), (-4, 5), (-5, 5)]
        d = ["north", "north", "north", "north", "east"] if k % 2 == 0 else ["south", "south", "south", "south", "west"]
        for i, ((x, z), s) in enumerate(zip(path, d)):
            put(x, y + i, z, f"spruce_stairs[facing={s},half=bottom]")
            if i: fill(x, y + 5, z, x, y + 5, z, AIR) if i < 4 else None
            if 0 < i: put(x, y + i - 1, z, "spruce_slab[type=top]")
    fill(-3, 7, 3, -3, 9, 4, AIR)
    for y in (4, 9, 14, 19): light(-5, y, 4, 13)
    for y in (22, 24): light(-5, y, 4, 14)
    # poschodie
    desk(Frame(0, 7, 1), 2); npc(1, 7, .6, 0); desk(Frame(4, 7, 1), 2); npc(5, 7, .6, 0, "cartographer"); panel(Frame(5, 7, -3), "contract_table", 3, 1)
    fireplace(Frame(-1, 7, -5), 4); armchair(Frame(1, 7, -3, "w")); armchair(Frame(-2, 7, -3, "e")); filing(Frame(7, 7, -1, "w"), 1, 2); rug(-1, 2, 6, 4, 7); lamps(10, ((1, 0), (5, 0), (5, -3)), 2)
    fitout(-2, -5, 0, 4, 1, 5); fitout(-2, -5, 7, 4, 7, 10); beams(-2, -5, 7, 4, 10); beams(-2, -5, 0, 4, 5); beams(2, -5, 7, 4, 5)
    street(-11, 6, 11, 13); lamp_post(-1, 0, 9); lamp_post(9, 0, 9); bed(-11, 8, -9, 11); hedge(10, -6, 10, 5); hedge(-10, -4, -10, 6); tree(14, 4); tree(-14, -4); tree(13, -8)
    fill(-6, 0, 7, -4, 0, 7, "stone_brick_slab[type=bottom]")
    outside("ext", "Z ulice", 36, 22, 28, .1, at=(0, 16, 0))
    outside("ext2", "Hasičská garáž", 12, 18, 30, .04, at=(1, 5, 6))
    outside("top", "Ochodza so zvonom", 14, 10, -35, .25, at=(-5, 26, 4))
    look("in1", "Striekačka v garáži", (3.2, 4, 4.4), (5.4, 2, -1), 82)
    look("in2", "Mapový stôl", (-.9, 3.7, 1.4), (-1, 1.8, -3), 88)
    look("in3", "Poschodie", (7.2, 9.4, 4.2), (0, 7.8, -2), 80)


@podnik("Poisťovňa", 3, "Námorná poisťovňa", "19 × 15", ["1 mapový stôl", "úverový register", "2 obchodné tabule", "značka poisťovne"], "Biely drevený dom s majákom na streche pre zásielky medzi mestami. V sále visí zvon, ktorý ohlasuje stratené lode.")
def poistovna3():
    theme("burg", ("white", "lime"))
    WH = "smooth_quartz"
    fill(-9, -1, -7, 9, 0, 7, "stone_bricks")
    room(-9, -7, 9, 7, 1, 11, WH)
    fill(-8, 0, -6, 8, 0, 6, "dark_oak_planks"); fill(-8, 6, -6, 8, 6, 6, "spruce_planks"); fill(-8, 11, -6, 8, 11, 6, "spruce_planks")
    fs = faces(-9, -7, 9, 7, 1)
    f = fs["s"][0]
    for k, (g, L) in fs.items(): clapboard(g, L, 10); 
    for k, (g, L) in fs.items():
        for a, b in ((-2, 9), (L * 16 - 9, L * 16 + 2)): g.box(a, 0, 15, b, 160, 19, "white"); g.box(a - 1, 0, 15, b + 1, 6, 20, "lime"); g.box(a - 1, 154, 15, b + 1, 160, 21, "white")
        g.box(-2, 82, 15, L * 16 + 2, 90, 19, "white"); g.box(-3, 90, 15, L * 16 + 3, 92, 21, "lime")
    plinth(fs, 6, 3, "minecraft:block/stone_bricks", gaps=(("s", 118, 186),)); band(fs, 160, 12, gold=True, dent=True)
    # prízemie: dva arkiere, veranda
    for i in (2, 14): 
        oriel(f.at(i, 0, 0), 3, 4, 14, roof_tex="cop_roof"); f.at(i, 0, 0).box(2, -16, 16, 46, 0, 28, "minecraft:block/stone_bricks")
    door(f.at(8, 0, 0), 4, 3, hood=False)
    fill(-3, 0, 8, 3, 0, 10, "dark_oak_planks"); fill(-2, 0, 11, 2, 0, 11, "dark_oak_slab[type=bottom]")
    both(lambda: (column(3, 10, 1, 4, r=4.5, gold=False), column(3, 8, 1, 4, r=4, gold=False)))
    fill(-3, 5, 8, 3, 5, 10, "smooth_quartz")
    p = Frame(-3, 5, 10); p.box(-4, 2, -34, 116, 10, 19, Q); p.box(-6, 10, -34, 118, 16, 22, QL); sign(p, 112, "POISŤOVŇA", 1, -2, z=19)
    balustrade(Frame(-3, 6, 10), 112); balustrade(Frame(3, 6, 10, "e"), 48); balustrade(Frame(-3, 6, 8, "w"), 48)
    hanging_lamp(Frame(0, 3, 9), 16)
    arch(f.at(8, 5, 0), 3, 4, "minecraft:block/quartz_block_bottom", "door"); 
    for i in (2, 5, 12, 15): window(f.at(i, 6, 0), 2, 3, hood="gable" if i in (2, 15) else "flat", box=i in (2, 15))
    mod(f.at(6, 1, 1), "insurance_plaque", state=1)
    for k in "ew":
        g = fs[k][0]
        for i in (2, 6, 11): window(g.at(i, 1, 0), 2, 3, hood="flat"); window(g.at(i, 6, 0), 2, 3, hood="gable")
    g = fs["n"][0]
    for i in (2, 6, 11, 15): window(g.at(i, 6, 0), 2, 3, hood="flat")
    for i in (2, 11, 15): window(g.at(i, 1, 0), 2, 3, hood="flat")
    door(g.at(7, 0, 0), 3)
    # manzardová strecha so zalomením, hrebeň pozdĺž ulice
    prof = lambda h: -.7 + h * .38 if h < 4 else .82 + (h - 4) * 1.55
    roof(-9, -7, 9, 7, 12, 8, prof, ("cop_roof", "cop_roof2"), axis="x", over=.7, core="waxed_oxidized_cut_copper")
    for g in (fs["e"][0], fs["w"][0]):
        h = g.at(0, 11, 0)
        gable_wall(h, 15, 8, lambda q: max(0, prof(q) + .45), "minecraft:block/quartz_block_bottom", trim="white", d=4)
        h.box(94, 14, 16, 146, 70, 17, "white"); h.relief(circle_img(40, 0, 18), 100, 62, 17, 17.6, "glass_warm", 10); h.relief(circle_img(40, 16, 20), 100, 62, 17, 20, "gold"); h.box(119, 24, 17, 121, 60, 19, "gold_dark"); h.box(102, 41, 17, 138, 43, 19, "gold_dark")
    for i in (2, 6, 11, 15): dormer(f.at(i, 13, 0)); dormer(fs["n"][0].at(i, 13, 0))
    # maják na hrebeni
    fill(-2, 18, -2, 2, 20, 2, WH)
    for k, (g, L) in faces(-2, -2, 2, 2, 18).items():
        for j in range(10): g.box(0, j * 4 + 4, 16, 80, j * 4 + 7, 17, "white")
        g.box(-14, 48, 0, 94, 53, 30, Q); g.box(-15, 53, 12, 95, 55, 31, QL)
        railing(g.at(-1, 3, 1), 112, y=7)
    cyl(0, 0, 21, 0, 10, 32, "burg"); cyl(0, 0, 21, 10, 44, 26, "glass"); cyl(0, 0, 21, 14, 38, 10, "glow", em=15)
    for a in range(8): Frame(0, 21, 0).box(8 + math.cos(a * .785) * 27 - 1.3, 10, 8 + math.sin(a * .785) * 27 - 1.3, 8 + math.cos(a * .785) * 27 + 1.3, 44, 8 + math.sin(a * .785) * 27 + 1.3, "iron_dark")
    cyl(0, 0, 21, 44, 48, 32, "burg"); dome(0, 0, 24, 29, 24, ("burg", "burg_dark"), t=29); finial(Frame(0, 25, 0), 1.2); light(0, 23, 2, 15); light(3, 23, 0, 15)
    chimney(-6, -2, 17, 22, 1, 2); chimney(6, 1, 17, 22, 1, 2)
    # vnútro: sála so zvonom
    fill(-3, 6, -2, 3, 6, 3, AIR)
    for g, L in ((Frame(-3, 6, -3), 7), (Frame(3, 6, 4, "n"), 7), (Frame(-4, 6, 3, "e"), 6), (Frame(4, 6, -2, "w"), 6)): balustrade(g.at(0, 1, 0), L * 16); g.box(0, 0, 16, L * 16, 16, 18, "white"); g.box(0, 12, 18, L * 16, 14, 19, "gold")
    P = Frame(0, 1, 0)                                    # kazateľnica so zvonom
    P.oct(8, 8, 30, 0, 5, DOK); P.oct(8, 8, 26, 5, 8, SPR)
    for a in range(8): P.box(8 + math.cos(a * .785 + .39) * 22 - 2, 8, 8 + math.sin(a * .785 + .39) * 22 - 2, 8 + math.cos(a * .785 + .39) * 22 + 2, 76, 8 + math.sin(a * .785 + .39) * 22 + 2, "wood_light")
    P.oct(8, 8, 27, 76, 80, "gold_dark"); P.oct(8, 8, 25, 80, 86, SPR); P.oct(8, 8, 17, 86, 92, DOK); P.oct(8, 8, 4, 92, 100, "gold"); bell(Frame(0, 3, 0), 1.7, frame=False); P.box(7, 54, 7, 9, 77, 9, "iron_dark")
    @both
    def hl():
        for z in (-3, 4): column(4, z, 1, 5, r=4.5, gold=False)
        lamps(5, ((6, 1), (6, -4), (6, 4)), 2); lamps(10, ((6, 0), (0, 5)), 2)
        plant(Frame(4, 1, 6), 3)
    panel(Frame(6, 1, 0, "w"), "insurance_table", 3, 1); npc(7.4, 1, .5, 90, "cartographer", level=5); chair(Frame(5, 1, 0, "e"))
    teller(Frame(-6, 1, 2, "e"), 4); npc(-6.6, 1, 0.5, -90); counter_sign(Frame(-6, 1, 2, "e"), 64, "ZÁSIELKY"); ledger_shelf(Frame(-8, 1, 1, "e"), 3, 4, 4)
    ship_model(Frame(5, 1, -5)); painting(Frame(-3, 1, -6), 112, 56, 0, 18, "map", seed=5); globe(Frame(-5, 1, -5))
    ship_model(Frame(6, 1, 5, "n").at(0, 0, 0)); tall_clock(Frame(-4, 1, -6))
    for i in range(6): put(8, 1 + i, 2 - i, "spruce_stairs[facing=north,half=bottom]"); fill(8, 1, 2 - i, 8, i, 2 - i, "spruce_planks") if i else None
    fill(8, 6, -2, 8, 6, 1, AIR); railing(Frame(7, 7, 1, "e"), 64)
    # poschodie
    desk(Frame(-7, 7, 3), 2); npc(-6, 7, 2.6, 0); desk(Frame(-7, 7, -2), 2); npc(-6, 7, -2.4, 0, "cartographer"); ledger_shelf(Frame(-8, 7, -6), 4, 3, 2); panel(Frame(0, 7, -6), "trade_board", 3, 3)
    telescope(Frame(6, 7, 5)); globe(Frame(5, 7, 3)); armchair(Frame(6, 7, -4, "s")); round_table(Frame(5, 7, -5)); painting(Frame(8, 7, 3, "w"), 40, 26, -10, 22, "ship"); rug(-6, 5, -4, 6, 7)
    fitout(-8, -6, 8, 6, 1, 5); fitout(-8, -6, 8, 6, 7, 10); beams(-8, -6, 8, 6, 10)
    street(-12, 8, 12, 17); street(-3, 10, 3, 11)
    both(lambda: (lamp_post(5, 0, 13), bed(5, 10, 9, 11), hedge(11, -7, 11, 7), rope_post(Frame(4, 0, 16), None), rope_post(Frame(8, 0, 16), None), tree(15, -4)))
    anchor_statue(Frame(8, 0, 14)); tree(-15, 6)
    outside("ext", "Z nábrežia", 28, 25, 32, .14)
    outside("ext2", "Veranda a arkiere", 12, 20, -26, .03, at=(0, 5.6, 8))
    outside("top", "Maják na streche", 15, 18, -36, .45, at=(0, 19, 0))
    look("in1", "Sála so zvonom", (-1.4, 4, 5), (1.6, 3, -3), 88)
    look("in2", "Mapový stôl", (3.7, 3.7, 3), (7.6, 1.8, -2), 80)
    look("in3", "Galéria nad sálou", (-5, 9.6, 5.6), (2, 7, -5), 82)


@podnik("Poisťovňa", 4, "Palác poisťovne", "35 × 25", ["2 mapové stoly", "3 zmluvné stoly", "úverový register", "značka poisťovne"], "Barokový palác s čestným dvorom. Schodisko v strednej sále, krídlo škôd, krídlo zmlúv, zasadačka nad vchodom.")
def poistovna4():
    theme("burg", ("white", "lime"))
    OC, OT = "smooth_red_sandstone", "ochre"
    wall = lambda x, y, z: "smooth_sandstone"
    fill(-17, -1, -13, 17, 0, -2, "stone_bricks"); both(lambda: fill(10, -1, -2, 17, 0, 10, "stone_bricks"))
    TOP = 14
    room(-17, -13, 17, -2, 1, TOP - 1, wall)
    @both
    def wg():
        fill(10, 1, -2, 17, TOP - 1, 10, wall); fill(11, 1, -3, 16, TOP - 1, 9, AIR)
    # stredný rizalit
    fill(-5, -1, -2, 5, 0, 1, "stone_bricks"); fill(-5, 1, -2, 5, TOP + 1, 1, wall); fill(-4, 1, -3, 4, TOP + 1, 0, AIR)
    fl = checker("smooth_quartz", "polished_blackstone")
    fill(-16, 0, -12, 16, 0, -3, "spruce_planks"); fill(-4, 0, -12, 4, 0, 0, fl); both(lambda: fill(11, 0, -3, 16, 0, 9, "spruce_planks"))
    for y in (7, 13): fill(-16, y, -12, 16, y, -3, "spruce_planks"); both(lambda: fill(11, y, -3, 16, y, 9, "spruce_planks")); fill(-4, y, -2, 4, y, 0, "spruce_planks")
    fill(-4, 7, -10, 4, 7, -2, AIR)
    # tváre: vonkajšie a dvorové
    F = {"n": (Frame(17, 1, -13, "n"), 35), "e": (Frame(17, 1, 10, "e"), 24), "w": (Frame(-17, 1, -13, "w"), 24), "se": (Frame(10, 1, 10), 8), "sw": (Frame(-17, 1, 10), 8),
         "ie": (Frame(10, 1, -1, "w"), 12), "iw": (Frame(-10, 1, 10, "e"), 12), "cl": (Frame(-9, 1, -2), 4), "cr": (Frame(6, 1, -2), 4)}
    ends = {"ie": (False, True), "iw": (True, False), "cl": (False, False), "cr": (False, False)}
    for k, (g, L) in F.items():
        e = ends.get(k, (True, True))
        a0, a1 = -3 if e[0] else 0, L * 16 + (3 if e[1] else 0)
        g.box(a0, 0, 15, a1, 12, 19, "lime"); g.box(a0, 12, 15, a1, 14, 18, "white")
        cornice(g, 0, L * 16, 92, depth=8, ends=e, gold=True, dent=False); cornice(g, 0, L * 16, 194, depth=15, ends=e, gold=True, scale=1.2)
        n = {35: (1, 5, 9, 13, 19, 23, 27, 31), 24: (2, 6, 10, 14, 18), 8: (1, 5), 12: (1, 5, 8), 4: (1,)}[L]
        for i in n:
            w = 2 if L in (8, 12, 4) else 3 if L == 24 else 3
            if L == 24: w = 3
            window(g.at(i, 1, 0), w, 4, hood="flat"); window(g.at(i, 8, 0), w, 4, hood=("gable", "arch")[(i // 3) % 2], box=L == 8)
        for i in ({35: (0, 4, 8, 12, 17, 22, 26, 30, 34), 24: (0, 5, 9, 13, 17, 23), 8: (0, 3.5, 7), 12: (0 if e[0] else 3.5, 3.5, 11 if e[1] else 7), 4: ()}[L]):
            for y, h in ((14, 78), (110, 84)): g.box(i * 16 + 3, y, 15, i * 16 + 13, y + h, 18.5, "white"); g.box(i * 16 + 1.5, y, 15, i * 16 + 14.5, y + 7, 19.5, "lime"); g.box(i * 16 + 1.5, y + h - 9, 15, i * 16 + 14.5, y + h - 1, 20, "white"); g.box(i * 16 + 2, y + h - 11, 15, i * 16 + 14, y + h - 9, 19.4, "gold")
    # strechy
    M = lambda h: -.9 + h * .34 if h < 5 else .8 + (h - 5) * 1.6
    SL = ("slate_roof", "slate_roof2")
    roof(-17, -13, 17, -2, TOP, 7, M, SL); both(lambda: roof(10, -2, 17, 10, TOP, 7, M, SL))
    for i in (2, 7, 12, 21, 26, 31): dormer(F["n"][0].at(i, 15 - 1, 0))
    for i in (3, 8, 14, 19): dormer(F["e"][0].at(i, 14, 0)); dormer(F["w"][0].at(i, 14, 0))
    for k in ("se", "sw"): dormer(F[k][0].at(3, 14, 0))
    for i in (4, 8): dormer(F["ie"][0].at(i, 14, 0)); dormer(F["iw"][0].at(12 - i - 2, 14, 0))
    both(lambda: (chimney(8, -9, 18, 23, 2, 1), chimney(14, 3, 18, 23, 1, 2)))
    # rizalit: portál, stĺpy, oblúkový štít, zvonová strecha
    c = Frame(-5, 1, 1)
    arch(c.at(4, 0, 0), 3, 6, "minecraft:block/sandstone_top", "door"); arch(c.at(4, 8, 0), 3, 5, "minecraft:block/sandstone_top", "door")
    for i in (1, 8): window(c.at(i, 1, 0), 2, 4, hood="flat"); window(c.at(i, 8, 0), 2, 4, hood="arch")
    fill(-5, 0, 2, 5, 0, 3, "polished_andesite"); fill(-6, 0, 4, 6, 0, 4, "polished_andesite_slab[type=bottom]")
    for x in (-5, -2, 2, 5): column(x, 3, 1, 6, r=5.5)
    fill(-5, 7, 2, 5, 7, 3, "smooth_quartz"); q = Frame(-5, 7, 3); q.box(-3, 2, -18, 179, 10, 19, "white"); q.box(-5, 10, -18, 181, 16, 22, "lime"); q.box(-3, 0, -18, 179, 2, 18, "gold")
    sign(q.at(1, 0, 0), 144, "POISŤOVŇA", 1, 0, z=20)
    balustrade(Frame(-5, 8, 3), 176); balustrade(Frame(5, 8, 3, "e"), 32); balustrade(Frame(-5, 8, 2, "w"), 32)
    for x in (-5, -2, 2, 5): pilaster(Frame(x, 8, 2), 6, w=10, d=4)
    cornice(c, 0, 176, 210, depth=16, gold=True, dent=True); cornice(Frame(5, 1, 1, "e"), 0, 48, 210, depth=16, ends=(False, False)); cornice(Frame(-5, 1, -1, "w"), 0, 48, 210, depth=16, ends=(False, False))
    for i in range(12):                                   # oblúkový štít
        a = 92 * math.sqrt(1 - (i / 12) ** 2)
        c.box(88 - a, 226 + i * 4, 4, 88 + a, 230 + i * 4, 20, "lime"); 
        b0 = 92 * math.sqrt(1 - min(1, (i + 1) / 12) ** 2)
        for s0, s1 in ((88 - a - 3, 88 - b0 + 3), (88 + b0 - 3, 88 + a + 3)): c.box(s0, 226 + i * 4, 4, s1, 232 + i * 4, 27, "white")
    emblem(c, 38, 88, 249, "shield", 20, 4)
    for s in (-1, 1): im = scroll_img(44, 26); c.relief(im if s > 0 else im.transpose(Image.FLIP_LEFT_RIGHT), 88 + 22 if s > 0 else 88 - 66, 254, 20, 22.5, "gold")
    fill(-5, 15, -9, 5, 17, 0, wall); fill(-4, 15, -8, 4, 17, -1, AIR) 
    for k, (g, L) in faces(-5, -9, 5, 0, 15).items():
        if k != "s": cornice(g, 0, L * 16, 32, depth=12, gold=True)
    bellp = lambda h: -.7 + h * .9 if h < 1.5 else .65 + (h - 1.5) * .22 if h < 5 else 1.42 + (h - 5) ** 1.35 * .62
    roof(-5, -9, 5, 0, 18, 9, bellp, ("cop_roof", "cop_roof2"), core="waxed_oxidized_cut_copper")
    L0 = Frame(0, 26, -5); L0.box(-10, 0, -2, 26, 6, 34, "white"); L0.box(-4, 6, 4, 20, 32, 28, "glass_warm", 10)
    for x in (-6, 18):
        for z in (2, 26): L0.box(x, 6, z, x + 4, 32, z + 4, "white")
    L0.box(-9, 32, -1, 25, 36, 33, "white"); L0.box(-6, 36, 2, 22, 41, 30, "cop_roof"); L0.box(-1, 41, 7, 17, 47, 25, "cop_roof2"); L0.box(4, 47, 12, 12, 53, 20, "cop_roof"); L0.oct(8, 16, 4, 53, 62, "gold"); flag(0, 30, -4, 60, 26)
    # SÁLA so schodiskom
    for i in range(4):
        for x in (-1, 0, 1): put(x, 1 + i, -5 - i, "smooth_quartz_stairs[facing=north,half=bottom]"); fill(x, 1, -5 - i, x, i, -5 - i, "smooth_quartz") if i else None
    fill(-1, 1, -10, 1, 3, -9, "smooth_quartz"); fill(-1, 4, -10, 1, 4, -9, "smooth_quartz")
    for i in range(3): both(lambda: (put(2 + i, 5 + i, -10, "smooth_quartz_stairs[facing=east,half=bottom]"), put(2 + i, 5 + i, -9, "smooth_quartz_stairs[facing=east,half=bottom]"), fill(2 + i, 4 + i, -10, 2 + i, 4 + i, -9, "smooth_quartz")))
    both(lambda: (fill(4, 7, -8, 4, 7, -1, "spruce_planks"), balustrade(Frame(4, 8, -8, "w"), 128), pedestal(Frame(2, 1, -4), h=18), lantern_box(Frame(2, 2, -4), 8, 6, 8, 1.2)))
    rug(-1, -4, 1, 0, 1); emblem(Frame(0, 7, -12), 50, 8, 30, "shield", 0); chandelier(Frame(0, 10, -5), 32, 30)
    both(lambda: (banner(Frame(4, 6, -6, "w"), "shield"), plant(Frame(4, 1, 0), 3, 1.3), statue_scales(Frame(4, 1, -6))))
    # prechody do krídel
    both(lambda: (fill(5, 1, -12, 5, 12, -3, "smooth_sandstone"), fill(5, 1, -5, 5, 4, -4, AIR), fill(5, 8, -5, 5, 11, -4, AIR)))
    # ľavé krídlo: škody (priehradky), pravé: zmluvy
    @both
    def wing():
        for z in (0, 5): lamps(6, ((13, z), (15, z)), 4)
        lamps(6, ((8, -7), (12, -7)), 4); lamps(12, ((8, -7), (13, -7), (13, 0), (13, 6)), 4)
        for z in (-11,): ledger_shelf(Frame(6, 1, -12), 4, 5, 3)
        plant(Frame(11, 1, 9), 4, 1.2); bench(Frame(11, 1, 3, "e"), 2)
        rug(12, -2, 14, 8, 1); 
        desk(Frame(13, 8, 2), 2); npc(14, 8, 1.6, 0); desk(Frame(13, 8, 6), 2); npc(14, 8, 5.6, 0, "cartographer"); ledger_shelf(Frame(16, 8, -2, "w"), 3, 4, 5); filing(Frame(6, 8, -12), 3, 2); meeting(Frame(7, 8, -8), 3) 
    for z, t in ((7, "ŠKODY"), (1, "ŽIVLY")): teller(Frame(-14, 1, z, "e"), 4); npc(-14.6, 1, z - 1.5, -90, "librarian"); counter_sign(Frame(-14, 1, z, "e"), 64, t)
    ledger_shelf(Frame(-16, 1, 6, "e"), 3, 5, 7); panel(Frame(-9, 1, -7), "insurance_table", 3, 1); npc(-8.5, 1, -8.2, 0, "cartographer", level=5); panel(Frame(-13, 1, -12), "credit_register", 3, 3)
    panel(Frame(9, 1, -7), "insurance_table", 3, 1); npc(9.5, 1, -8.2, 0, "cartographer", level=5)
    for z in (0, 5): panel(Frame(14, 1, z, "w"), "contract_table", 3, 1); npc(15.6, 1, z + .5, 90); chair(Frame(13, 1, z, "e"))
    # zasadačka nad vchodom
    fill(-4, 7, -3, 4, 7, 0, "spruce_planks"); balustrade(Frame(-3, 8, -4, "n").at(-6, 0, 0), 112)
    both(lambda: armchair(Frame(3, 8, -1, "n"))); round_table(Frame(0, 8, -1), 12); rug(-3, -3, 3, 0, 8)
    fireplace(Frame(14, 8, -12), 5); mod(Frame(3, 2, 2), "insurance_plaque", state=1)
    fitout(-4, -12, 4, 0, 1, 12, sides="n", dado=0, plaster="burg_v", crown=True); both(lambda: None)
    for s in (1, -1): x0, x1 = (6, 16) if s > 0 else (-16, -6); fitout(x0, -12, x1, -3, 1, 6, sides="nwe"); fitout(x0, -12, x1, -3, 8, 12, sides="nwe"); a, b = (11, 16) if s > 0 else (-16, -11); fitout(a, -2, b, 9, 1, 6, sides="swe"); fitout(a, -2, b, 9, 8, 12, sides="swe")
    # dvor
    street(-20, -15, 20, 20); fill(-17, -1, -13, 17, -1, -2, "stone_bricks")
    @both
    def court():
        fence(Frame(4, 0, 12), 92); pedestal(Frame(3, 0, 12), h=34); pedestal(Frame(10, 0, 12), h=34)
        for x0, z0, x1, z1 in ((3, 6, 7, 9),): bed(x0, z0, x1, z1); hedge(x0, z0, x1, z0); hedge(x0, z1, x1, z1)
        lamp_post(8, 0, 5); lamp_post(12, 0, 14); cypress(19, 8); cypress(19, 0); cypress(19, -8); bed(14, 15, 19, 18); tree(24, 4); tree(24, -9)
    outside("ext", "Čestný dvor", 32, 44, 26, .3, k=.95, at=(0, 13, 0))
    outside("ext2", "Vstup a balkón", 20, 24, -20, .03, at=(0, 9, 2))
    outside("top", "Zhora", 24, 40, -38, .62, at=(0, 12, -1))
    look("in1", "Schodisko", (.5, 4.4, .4), (.5, 5.2, -9), 92)
    look("in2", "Krídlo škôd", (-11.6, 4.2, 8.6), (-14, 2.8, -1), 80)
    look("in3", "Zmluvy a mapový stôl", (6.6, 4, -3.6), (12, 1.8, -10), 80)
    look("in4", "Poschodie: zasadačka krídla", (6.4, 10.6, -3.6), (12, 8.6, -10), 82)


@podnik("Poisťovňa", 5, "Veža poisťovne", "31 × 23", ["3 mapové stoly", "4 zmluvné stoly", "úverový register", "strom holdingu", "značka poisťovne"], "Gotické korporátne sídlo z červenej tehly s hodinovou vežou. Klenutá sála, dve poschodia kancelárií, pracovne vo veži.")
def poistovna5():
    theme("burg", ("sand", "sand_shade"))
    fill(-15, -1, -10, 15, 0, 9, "stone_bricks")
    bk = mix(("bricks", 100))
    room(-15, -10, 15, 9, 1, 17, bk)
    fill(-14, 0, -9, 14, 0, 8, checker("polished_andesite", "smooth_quartz", "polished_blackstone", (-14, -9, 14, 8)))
    for y in (7, 12, 17): fill(-14, y, -9, 14, y, 8, "spruce_planks")
    fs = faces(-15, -10, 15, 9, 1)
    f = fs["s"][0]
    # veža v osi
    fill(-5, -1, 3, 5, 0, 12, "stone_bricks"); fill(-5, 1, 3, 5, 38, 12, bk); fill(-4, 1, 4, 4, 38, 11, AIR); fill(-4, 1, 3, 4, 5, 3, AIR)
    tw = faces(-5, 3, 5, 12, 1)
    fill(-4, 0, 4, 4, 0, 11, checker("polished_andesite", "smooth_quartz"))
    for y in (12, 17, 22, 27, 33): fill(-4, y, 4, 4, y, 11, "spruce_planks")
    plinth(fs, 14, 5, "minecraft:block/stone_bricks", gaps=(("s", 160, 336),)); plinth(tw, 16, 6, "minecraft:block/stone_bricks", sides="sew", gaps=(("s", 50, 126),))
    for k, (g, L) in fs.items():
        for y in (92, 176): g.box(-3, y, 15, L * 16 + 3, y + 6, 20, "sand"); g.box(-2, y - 3, 15, L * 16 + 2, y, 18, "sand_shade")
        for y in (40, 128, 208): g.box(-1.2, y, 15, L * 16 + 1.2, y + 5, 17, "sand")
        band({k: (g, L)}, 256, 10, gold=True, dent=True, sides=k)
        for i in range(0, L, 5 if L == 20 else 5):        # oporné piliere
            if k == "s" and 9 < i < 21: continue
            x = min(i * 16 + 8, L * 16 - 8)
            for y0, y1, d in ((0, 90, 14), (90, 176, 10), (176, 250, 7)): g.box(x - 5, y0, 15, x + 5, y1, 16 + d, BR); g.box(x - 6, y1 - 4, 15, x + 6, y1, 18 + d, "sand"); g.box(x - 6, y0, 15, x + 6, y0 + 5, 18 + d, "sand_shade")
            pinnacle(g.at(0, 17, 1).at(int(x // 16), 0, 0), 34, .9)
        for i in range(1, L - 1, 5):
            if k == "s" and 9 < i < 20: continue
            w = 4 if i + 4 < L else 3
            if L == 20 and i > 15: w = 3
            arch(g.at(i, 1, 0), w, 5, BR, "glass", gothic=True, wood="sand_shade", rise=30, warm=False)
            for a in ((0, 2) if w == 4 else (0,)): 
                window(g.at(i + a, 7, 0), 2 if w == 4 else 3, 3, hood="flat"); arch(g.at(i + a, 12, 0), 2 if w == 4 else 3, 3, BR, "glass", gothic=True, rise=20 if w == 4 else 26)
    # strecha s priečnymi štítmi
    P = lambda h: -.6 + h * .62
    SL = ("slate_roof", "slate_roof2")
    roof(-15, -10, 15, 9, 18, 14, P, SL, axis="x", over=0)
    ridge(Frame(-15, 32, 0).at(0, 0, -1), 496)
    Pg = lambda h: h * .62 - .05
    for g in (fs["e"][0], fs["w"][0]):
        h = g.at(0, 17, 0)
        gable_wall(h, 20, 15, lambda q: q * .625, BR, trim="sand", d=5)
        for y, w in ((20, 5), (100, 3)): h.box(160 - w * 14, y, 16, 160 + w * 14, y + 56, 17, "sand"); [h.box(160 - w * 14 + 4 + i * 28, y + 5, 17, 160 - w * 14 + 24 + i * 28, y + 50, 17.6, "glass_warm", 8) for i in range(w)]
        emblem(h, 26, 160, 186, "shield")
    for x0 in (-13, 7):                                   # predné a zadné priečne štíty
        for fz, sg in ((9, "s"), (-10, "n")):
            g = Frame(x0 if sg == "s" else x0 + 6, 18, fz, sg)
            prof = lambda q: q * .44
            gable_wall(g, 7, 8, prof, BR, trim="sand", d=6)
            for i in range(3): g.box(24 + i * 22, 12, 16, 42 + i * 22, 50 + (12 if i == 1 else 0), 17, "sand"); g.box(27 + i * 22, 15, 17, 39 + i * 22, 47 + (12 if i == 1 else 0), 17.6, "glass_warm", 8)
            g.oct(56, 12, 4, 130, 140, "gold")
        z0, z1 = -10, 9
        roof(x0, -9, x0 + 6, 8, 18, 8, lambda q: q * .44 - .25, SL, axis="z", over=0)
    # strechy nesmú trčať do vežových izieb
    carve(0, -4 * 16, 18 * 16, 4 * 16, 5 * 16, 28 * 16, 12 * 16)
    fill(-5, 18, 3, 5, 27, 12, "bricks"); fill(-4, 18, 4, 4, 27, 11, AIR); fill(-4, 22, 4, 4, 22, 11, "spruce_planks")
    @both
    def ch(): chimney(3, -7, 24, 33, 2, 1); chimney(13, 1, 26, 33, 1, 2)
    # veža: portál, okná, nárožia
    T = tw["s"][0]
    arch(T.at(3, 0, 0), 5, 8, BR, "door", gothic=True, d=7, rise=58)
    for i, (t, e) in enumerate((("sand_shade", 5), ("sand", 10))):
        for a, b in ((-e, -e + 4), (80 + e - 4, 80 + e)): T.at(3, 0, 0).box(a, 0, 15, b, 72, 26 - i * 3, t)
    sign(T.at(1, 8, 0), 144, "POISŤOVŇA", 2, 8, z=16)
    mod(T.at(1, 1, 1), "insurance_plaque", state=1)
    for k, (g, L) in tw.items():
        hi = range(2, 5) if k in "ew" else range(2, 5)
        c = L * 8
        for j, y in enumerate((12, 17, 22)):
            if k == "n" and y < 22: continue
            if k in "ew" and y < 22: continue
            for i in ((1, 4, 7) if L == 11 else (1, 4, 7)): arch(g.at(i, y, 0), 3 if (L == 11) else 2, 4, BR, "glass", gothic=True, rise=26 if L == 11 else 22)
        for y in ((172, 252, 336, 420) if k != "n" else (420,)): g.box(-4, y, 15, L * 16 + 4, y + 6, 21, "sand"); g.box(-3, y - 3, 15, L * 16 + 3, y, 19, "sand_shade")
        # hodiny
        hh = g.at(L // 2, 29, 0) if L % 2 else g.at(L // 2, 29, 0)
        class S(Frame):
            def box(self, a, b, d, e, q, r, *z): Frame.box(self, a - (0 if L % 2 else 8), b, d, e - (0 if L % 2 else 8), q, r, *z)
        s = S(hh.x, hh.y, hh.z, hh.f)
        s.box(-44, -44, 15, 60, 60, 16.6, "blue_dark"); clock(s, 80); s.box(7, 8, 19.3, 9, 38, 20.4, "blue_dark"); s.box(8, 7, 19.3, 28, 9, 20.4, "blue_dark")
        kit.anchors.clear()
        # zvonica
        y = 34
        for i in ((1, 4, 7) if L == 11 else (1, 4, 7)): arch(g.at(i, y, 0), 3 if L == 11 else 2, 4, BR, "open", gothic=True, rise=26 if L == 11 else 22)
        for i in range(L * 2 + 1): g.box(i * 8 - 2, 604, 14, i * 8 + 3, 612, 25, "sand_shade")
        g.box(-8, 612, 8, L * 16 + 8, 620, 27, "sand"); g.box(-9, 608 - 2, 14, L * 16 + 9, 612, 24, "gold")
        for i in range(0, L): g.box(i * 16 + 2, 620, 10, i * 16 + 13, 632, 24, BR); g.box(i * 16 + 1, 632, 9, i * 16 + 14, 635, 25, "sand")
    for x in (-5, 5):
        for z in (3, 12):
            q = Frame(x, 1, z); sx, sz = (1 if x > 0 else -1), (1 if z > 5 else -1)
            for y0, y1, d in ((0 if sz > 0 else 272, 270, 9), (270, 430, 6), (430, 620, 4)):
                if y1 > y0: q.box(-d if sx < 0 else 4, y0, -d if sz < 0 else 4, 16 + d if sx > 0 else 12, y1, 16 + d if sz > 0 else 12, BR); q.box(-d - 2 if sx < 0 else 4, y1 - 6, -d - 2 if sz < 0 else 4, 18 + d if sx > 0 else 12, y1, 18 + d if sz > 0 else 12, "sand")
            pinnacle(Frame(x, 39, z), 84, 1.5)
    fill(-4, 39, 4, 4, 39, 11, "stone_bricks")
    roof(-4, 4, 4, 11, 39, 19, lambda h: -.2 + h * .3 if h < 1 else .1 + (h - 1) * .235, SL)
    Z = Frame(0, 55, 7); 
    Z.oct(8, 16, 4, 40, 50, "gold_dark"); Z.oct(8, 16, 6, 50, 62, "gold"); flag(0, 58, 7, 72, 32)
    for k, (g, L) in faces(-4, 4, 4, 11, 42).items():
        c = L * 8
        g.box(c - 14, 0, -4, c + 14, 34, 14, "sand"); g.box(c - 9, 5, 14, c + 9, 30, 14.8, "glass_warm", 12); g.box(c - 1, 5, 14.6, c + 1, 30, 16, "gold")
        for i in range(8): g.box(c - 17 + i * 2.2, 34 + i * 4, -8, c + 17 - i * 2.2, 38 + i * 4, 17, "slate_roof" if i % 3 else "slate_roof2")
    bell(Frame(0, 34, 7), 1.8, frame=False)
    # SÁLA: rebrová klenba
    for x in (-10, -5, 5, 10):
        for z in (-4, 3) if abs(x) > 5 else (-4, 2):
            c = Frame(x, 1, z); c.oct(8, 8, 9, 0, 5, "sand_shade"); c.oct(8, 8, 6, 5, 58, "sand"); c.oct(8, 8, 8, 55, 60, "gold"); c.oct(8, 8, 9.5, 60, 66, "sand_shade")
            for i in range(6):
                for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    a, y = 5 + i * 6, 64 + 32 * math.sqrt(1 - (1 - (i + .5) / 6) ** 2) - 4
                    x0, z0 = 8 + dx * a, 8 + dz * a
                    c.box(min(x0, x0 + dx * 6) - (2 if dz else 0), y - 4, min(z0, z0 + dz * 6) - (2 if dx else 0), max(x0, x0 + dx * 6) + (2 if dz else 0), min(96, y + 6), max(z0, z0 + dz * 6) + (2 if dx else 0), "sand")
    @both
    def hall():
        teller(Frame(12, 1, -6, "w"), 4); teller(Frame(12, 1, 1, "w"), 4); npc(13.5, 1, -4, 90); npc(13.5, 1, 3, 90, "cartographer")
        for z in (-8, -2, 3): ledger_shelf(Frame(14, 1, z, "w"), 2, 5, z)
        lamps(6, ((8, -7), (8, 0), (8, 6), (13, -4), (13, 3)), 16)
        bench(Frame(9, 1, 7, "n"), 2); plant(Frame(6, 1, 7), 4, 1.3); wall_lamp(Frame(4, 4, 6, "w")); wall_lamp(Frame(4, 4, 10, "w")); banner(Frame(4, 7, 8, "w"), "shield")
    for z, a, b in ((-6, "POVODNE", "POŽIARE"), (1, "ZÁSIELKY", "ZÁSTAVY")): counter_sign(Frame(12, 1, z, "w"), 64, a); counter_sign(Frame(-12, 1, z + 3, "e"), 64, b)
    panel(Frame(0, 1, -4), "insurance_table", 3, 1); npc(.5, 1, -5.2, 0, "cartographer", level=5); both(lambda: chair(Frame(1, 1, -2, "n"))); panel(Frame(0, 1, -9), "credit_register", 3, 3)
    painting(Frame(-4, 1, -9), 40, 52, 0, 20, "map", seed=3); painting(Frame(2, 1, -9), 40, 52, 8, 20, "map", seed=8)
    chandelier(Frame(0, 7, 7), 26, 60); rug(-1, 0, 1, 11, 1); chandelier(Frame(0, 5, 0), 26, 6)
    # schody
    def st(y, n, s=1):
        for i in range(n): put(-6 - i, y + i, -8, "spruce_stairs[facing=west,half=bottom]"); put(-6 - i, y + i, -9, "spruce_stairs[facing=west,half=bottom]")
        fill(-6 - n + 1, y + n - 1, -9, -7, y + n - 1, -8, AIR)
        for i in range(n): put(-6 - i, y + i, -8, "spruce_stairs[facing=west,half=bottom]"); put(-6 - i, y + i, -9, "spruce_stairs[facing=west,half=bottom]")
        railing(Frame(-6 - n + 1, y + n, -7), n * 16 - 16)
    st(1, 7); st(8, 5)
    # kancelárie
    for y in (8, 13):
        @both
        def off():
            for z in (-3, 2): desk(Frame(7, y, z), 2); desk(Frame(11, y, z), 2); npc(8, y, z - .4, 0); npc(12, y, z - .4, 0, "cartographer")
            ledger_shelf(Frame(14, y, -8, "w"), 3, 3, y); filing(Frame(9, y, -9), 4, 2) if not kit._mirror else None; rug(7, 5, 12, 6, y); plant(Frame(14, y, 8), y); lamps(y + 3, ((8, -1), (12, -1), (8, 4), (12, 4)), 2)
        panel(Frame(0, y, -5), "contract_table", 3, 1); lamps(y + 3, ((0, -5), (0, 0)), 2)
        fitout(-14, -9, 14, 8, y, y + 3); beams(-14, -9, 14, 8, y + 3, every=4)
    # veža: pracovne
    fill(-4, 12, 3, 4, 12, 3, "spruce_planks"); fill(-1, 13, 3, 1, 15, 3, AIR)
    meeting(Frame(-2, 13, 7), 5); lamps(16, ((-2, 7), (2, 7)), 2)
    desk(Frame(-1, 18, 7), 3); npc(.5, 18, 6.4, 0, level=5); fireplace(Frame(-1, 18, 4), 4) ; both(lambda: armchair(Frame(2, 18, 10, "n"))); rug(-2, 8, 2, 10, 18); lamps(21, ((-2, 8), (2, 8)), 2)
    panel(Frame(0, 23, 5), "holding_tree", 5, 4); both(lambda: armchair(Frame(2, 23, 9, "n"))); lamps(26, ((-3, 8), (3, 8)), 2)
    for y in (13, 18, 23): fitout(-4, 4, 4, 11, y, y + 3 if y < 23 else 26)
    for y in (13, 18): flight(4, y, 10, "n", 5); fill(4, y + 4, 7, 4, y + 4, 9, AIR); railing(Frame(3, y + 5, 9, "e"), 48)
    for y in (29, 31): light(0, y, 7, 12)
    light(0, 36, 9, 14); light(2, 36, 7, 14)
    street(-19, 10, 19, 21); both(lambda: (fill(16, -1, -12, 18, -1, 9, PAVE), lamp_post(8, 0, 14), lamp_post(16, 0, 14), bed(8, 17, 14, 19), cypress(17, 6), cypress(17, -1), cypress(17, -8), bench(Frame(11, 0, 15, "s"), 2), tree(23, 8), tree(24, -6)))
    fill(-4, 0, 13, 4, 0, 13, "stone_brick_slab[type=bottom]")
    outside("ext", "Celé sídlo", 60, 40, 30, .1)
    outside("ext2", "Portál", 18, 26, -24, .02, at=(0, 8.4, 12))
    outside("top", "Hodiny a zvonica", 30, 16, -34, .22, at=(0, 40, 7))
    look("in1", "Klenutá sála", (.5, 4.4, 9.6), (.5, 4, -6), 88)
    look("in2", "Prepážky", (8, 4.2, 7.4), (12.6, 2.8, -3), 82)
    look("in3", "Kancelárie", (5.6, 10.4, 7.6), (11, 8.8, -3), 82)
    look("in4", "Pracovňa riaditeľa vo veži", (3.4, 20.4, 10.8), (-1, 19, 5), 85)
