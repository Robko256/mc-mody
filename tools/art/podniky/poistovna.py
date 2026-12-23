"""Poisťovňa: päť stavieb od hrázdenej kancelárie po gotické sídlo."""
from interier import *

BR = "minecraft:block/bricks"


@podnik("Poisťovňa", 4, "Palác poisťovne", "35 × 25", ["2 mapové stoly", "3 zmluvné stoly", "úverový register", "značka poisťovne"], "Barokový palác s čestným dvorom. Schodisko v strednej sále, krídlo škôd, krídlo zmlúv, zasadačka nad vchodom.")
def poistovna4():
    theme("burg", ("white", "lime"))
    style(modern=False, trim='smooth_quartz')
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
    M = lambda d: min(7, 2.65 + 2.2 * d if d < 0 else (d + .9) / .34 if d < .8 else 5 + (d - .8) / 1.6)
    smooth(TOP, "slate", *(sub(x0, z0, x1, z1, None, 1, 1, 0, M) for x0, z0, x1, z1 in ((-17, -13, 17, -2), (10, -13, 17, 10), (-17, -13, -10, 10))), hole={(x, z) for x in range(-5, 6) for z in range(-9, 2)})
    for i in (2, 7, 12, 21, 26, 31): dormer(F["n"][0].at(i, 16, 0))
    for i in (3, 8, 14, 19): dormer(F["e"][0].at(i, 16, 0)); dormer(F["w"][0].at(i, 16, 0))
    for k in ("se", "sw"): dormer(F[k][0].at(3, 16, 0))
    for i in (4, 8): dormer(F["ie"][0].at(i, 16, 0)); dormer(F["iw"][0].at(12 - i - 2, 16, 0))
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
    both(lambda: (fill(4, 7, -8, 4, 7, -1, "spruce_planks"), railing(Frame(4, 8, -8, "w"), 64, z0=8), pedestal(Frame(2, 1, -4), h=18), lantern_box(Frame(2, 2, -4), 8, 6, 8, 1.2)))
    rug(-1, -4, 1, 0, 1); emblem(Frame(0, 7, -12), 50, 8, 30, "shield", 0); chandelier(Frame(0, 10, -5), 32, 30)
    both(lambda: (banner(Frame(4, 6, -6, "w"), "shield"), plant(Frame(4, 1, 0), 3, 1.3), statue_scales(Frame(4, 1, -6))))
    # prechody do krídel a priečky
    both(lambda: (fill(5, 1, -12, 5, 12, -3, "smooth_sandstone"), fill(5, 1, -5, 5, 4, -4, AIR), fill(5, 8, -5, 5, 11, -4, AIR), fill(5, 8, -11, 5, 10, -11, AIR)))
    for s_ in (1, -1):
        x0, x1 = (6, 16) if s_ > 0 else (-16, -6); fitout(x0, -12, x1, -3, 1, 6, sides="nwe"); fitout(x0, -12, x1, -3, 8, 12, sides="nwe")
        a, b = (11, 16) if s_ > 0 else (-16, -11); fitout(a, -2, b, 9, 1, 6, sides="swe"); fitout(a, -2, b, 9, 8, 12, sides="swe")
        partition(a, -2, b, -2, 1, 6, ((13 * s_, -2), (14 * s_, -2)), "stripped_dark_oak_wood"); partition(a, -2, b, -2, 8, 5, ((13 * s_, -2),), "stripped_dark_oak_wood")
        partition(11 * s_, -12, 11 * s_, -3, 8, 5, ((11 * s_, -4),), "stripped_dark_oak_wood")
        stairs(-7 if s_ < 0 else 7, 8, -12, "w" if s_ < 0 else "e", 6)
        teller(Frame(-15 if s_ < 0 else 7, 1, -8), 3 if s_ < 0 else 4); npc(-13.5 if s_ < 0 else 9, 1, -9, 0, "librarian", level=5)
    teller(Frame(-10, 1, -8), 3); npc(-8.5, 1, -9, 0, "cartographer"); counter_sign(Frame(-15, 1, -8), 44, "ŠKODY"); counter_sign(Frame(-10, 1, -8), 44, "ŽIVLY"); counter_sign(Frame(7, 1, -8), 60, "ZMLUVY")
    panel(Frame(-12, 1, -12), "credit_register", 3, 3); panel(Frame(14, 1, -5, "w"), "contract_table", 3, 1)
    P = {}
    for x0, z0, x1, z1, y, h, nm, fn in ((-16, -12, -6, -3, 1, 6, "Sála škôd", waiting), (6, -12, 16, -3, 1, 6, "Sála zmlúv", waiting), (-16, -1, -11, 9, 1, 6, "Mapa rizík", lambda r: (maproom(r), lounge(r))), (11, -1, 16, 9, 1, 6, "Salónik klientov", lounge),
                                         (-10, -12, -6, -3, 8, 5, "Predsieň archívu", archive), (6, -12, 10, -3, 8, 5, "Podateľňa", mail), (-16, -12, -12, -3, 8, 5, "Poistky majetku", office), (12, -12, 16, -3, 8, 5, "Životné poistky", office),
                                         (-16, -1, -11, 9, 8, 5, "Likvidátori škôd", office), (11, -1, 16, 9, 8, 5, "Riaditeľ", lambda r: office(r, True)),
                                         (-15, -11, -7, -4, 14, 6, "Podkrovie: hlavný archív", archive), (7, -11, 15, -4, 14, 6, "Podkrovie: staré zmluvy", archive), (-15, -1, -12, 8, 14, 6, "Podkrovie: kuchynka", kitchen), (12, -1, 15, 8, 14, 6, "Podkrovie: nočná stráž", guard)):
        r = Room(x0, z0, x1, z1, y, h, nm); fn(r); fill_rest(r, 4 if y < 14 else 1); P[nm] = r
    both(lambda: (wall_lamp(Frame(4, 3, -2, "w")), wall_lamp(Frame(4, 3, -8, "w")), wall_lamp(Frame(4, 3, -11, "w")))); hs = Room(-4, -8, 4, 0, 1, 6, "Schodisková sála"); hs.put(lambda f: bench(f, 2), 2, 1, n=2)
    # zasadačka nad vchodom
    fill(-4, 7, -3, 4, 7, 0, "spruce_planks"); balustrade(Frame(-3, 8, -4, "n").at(-6, 0, 0), 112)
    both(lambda: armchair(Frame(3, 8, -1, "n"))); round_table(Frame(0, 8, -1), 12); rug(-3, -3, 3, 0, 8)
    mod(Frame(3, 2, 2), "insurance_plaque", state=1)
    fitout(-4, -12, 4, 0, 1, 12, sides="n", dado=0, plaster="burg_v", crown=True); both(lambda: None)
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
    peek(P["Sála škôd"], "in2"); peek(P["Riaditeľ"], "in3"); peek(P["Podkrovie: hlavný archív"], "in4")
