"""Investičná spoločnosť: maklérska kancelária, pasáž, klub a dvojvežové sídlo; burzová hala bokom."""
from interier import *

DS = mix(("deepslate_bricks", 88), ("cracked_deepslate_bricks", 12))


def pit(cx, cz, y, r, n=3):
    """Osemuholníkový obchodný kruh: stupne okolo zníženého stredu."""
    f = Frame(cx, y, cz)
    for i in range(n):
        cyl(cx, cz, y, 0, 5 + i * 5, r - (n - 1 - i) * 14, "wood_light" if i % 2 else "wood", r - (n - 1 - i) * 14 - 14, 8)
        cyl(cx, cz, y, 5 + i * 5, 6 + i * 5, r - (n - 1 - i) * 14, "gold_dark", r - (n - 1 - i) * 14 - 2, 8)
    cyl(cx, cz, y, 0, 1, r - n * 14, "blue", 0, 8); cyl(cx, cz, y, 1, 1.6, r - n * 14 - 3, "gold", r - n * 14 - 5, 4)


@podnik("Investičná spoločnosť", 1, "Maklérska kancelária", "11 × 10", ["1 kurzová tabuľa", "stôl makléra"], "Úzky bridlicový dom s okrúhlou nárožnou vežičkou. Dole živé kurzy, hore stôl makléra.")
def investicna1():
    theme("petrol", ("lime", "lime_shade"))
    fill(-5, -1, -5, 5, 0, 4, "deepslate_bricks")
    room(-5, -5, 5, 4, 1, 10, lambda x, y, z: DS(x, y, z) if y < 6 else "smooth_quartz")
    fill(-4, 0, -4, 4, 0, 3, checker("polished_blackstone", "smooth_quartz")); fill(-4, 6, -4, 4, 6, 3, "spruce_planks"); fill(-4, 10, -4, 4, 10, 3, "spruce_planks")
    fs = faces(-5, -5, 5, 4, 1)
    f = fs["s"][0]
    plinth(fs, 10, 4, gaps=(("s", 74, 134),)); quoins(fs, 5, sides="nw"); band(fs, 80, 7, gold=True); band(fs, 146, 11, dent=True, gold=True)
    shopfront(f.at(1, 0, 0), 3, 3); door(f.at(5, 0, 0), 4, 1); window(f.at(7, 1, 0), 1, 3, hood="flat")
    sign(f.at(1, 3, 0), 60, "INVESTÍCIE", 1, 17)
    for i in (1, 5): arch(f.at(i, 6, 0), 2, 3, "minecraft:block/quartz_block_bottom", "glass"); flower_box(f.at(i, 6, 1), 32)
    hang_sign(f.at(0, 3, 1), "chart")
    for k in "ew":
        g = fs[k][0]
        for i in (2, 6) if k == "w" else (4, 7): window(g.at(i, 1, 0), 2, 3, hood="flat"); window(g.at(i, 6, 0), 2, 3, hood="gable")
    g = fs["n"][0]
    for i in (2, 7): window(g.at(i, 6, 0), 2, 3, hood="flat")
    door(g.at(7, 0, 0), 3); window(g.at(2, 1, 0), 2, 3, hood="flat")
    # nárožná vežička na konzole
    cx, cz, c = 5, 4, (8, 8)
    for i in range(6): cyl(cx, cz, 4, i * 5 - 14, i * 5 - 9, 8 + i * 4.6, "lime" if i % 2 else "lime_shade", 0, 4, c)
    for y in range(4, 14): put(cx, y, cz, AIR)
    n = len(kit.boxes)
    cyl(cx, cz, 5, 0, 100, 30, "white", 24, 4, c)
    m = len(kit.boxes)
    for ax, az, sz in ((8, 36, 1), (36, 8, 0), (28, 28, 2)): x, z = cx * 16 + ax, cz * 16 + az; carve(n, x - 9, 5 * 16 + 24, z - 9, x + 9, 5 * 16 + 74, z + 9)
    cyl(cx, cz, 5, 24, 74, 27, "glass", 26, 4, c)
    for y0, y1, r, t in ((0, 4, 33, "lime"), (4, 6, 32, "gold"), (20, 24, 33, "lime"), (74, 78, 32, "lime"), (88, 91, 33, "gold"), (91, 95, 35, "lime")): cyl(cx, cz, 5, y0, y1, r, t, 24, 4, c)
    for a in range(8): Frame(cx, 5, cz).box(8 + math.cos(a * .785 + .39) * 29 - 2, 24, 8 + math.sin(a * .785 + .39) * 29 - 2, 8 + math.cos(a * .785 + .39) * 29 + 2, 74, 8 + math.sin(a * .785 + .39) * 29 + 2, "lime_shade")
    for a in (0, 1, 2): Frame(cx, 5, cz).box(8 + (30, 21, 0)[a] - 4, 8, 8 + (0, 21, 30)[a] - 4, 8 + (30, 21, 0)[a] + 1, 18, 8 + (0, 21, 30)[a] + 1, "blue")
    cyl(cx, cz, 11, 15, 72, 31, "white", 20, 4, c); cyl(cx, cz, 11, 60, 64, 33, "gold", 24, 4, c); cyl(cx, cz, 11, 68, 72, 35, "lime", 24, 4, c)
    smooth(15, "slate", oct_sub(cx, cz, 2.3, lambda d: 2.7 * d if d > 0 else .5 * d, 1), t=.4); finial(Frame(cx, 20, cz), 1)
    for y in range(6, 10): fill(4, y, 3, 4, y, 3, AIR)
    put(cx, 6, cz, "spruce_slab[type=top]"); light(cx, 8, cz, 14)
    # strecha: hladká, dva vikiere do ulice
    prof = lambda d: (d + .6) / .24 if d < .12 else 3 + (d - .12) / 1.7
    smooth(11, "slate", sub(-5, -5, 5, 4, None, 1, 1, 0, lambda d: 2.5 + 2.35 * d if d < 0 else 2.5 + 4.2 * d if d < .12 else prof(d)))
    for i in (1, 6): dormer(f.at(i, 12, 0))
    chimney(-4, -2, 13, 18)
    # vnútro: prepážka makléra, stôl makléra, analytici pod strechou
    LAMP[0] = "globe"
    fitout(-4, -4, 4, 3, 1, 5); fitout(-4, -4, 4, 3, 7, 9); beams(-4, -4, 4, 3, 5)
    panel(Frame(-1, 2, -4), "exchange", 5, 3); fill(-3, 1, -4, 1, 1, -4, "dark_oak_planks")
    teller(Frame(-4, 1, -1), 5); npc(-2.5, 1, -1.8, 0, level=5); npc(-.5, 1, -1.8, 0, "cartographer")
    stairs(4, 1, 2, "n", 6); stairs(-4, 7, 2, "n", 4)
    both(lambda: light(3, 3, 2, 13)); r = Room(-4, 0, 3, 3, 1, 5, "Kurzová tabuľa"); waiting(r); r.rug(1)
    u = Room(-4, -4, 4, 3, 7, 3, "Stôl makléra", "contract_table"); broker(u); fill_rest(u, 2)
    k = Room(-3, -3, 3, 2, 11, 4, "Analytici pod strechou"); office(k); archive(k)
    street(-8, 5, 9, 11); fill(0, 0, 5, 0, 0, 5, "polished_andesite_slab[type=bottom]"); lamp_post(-7, 0, 8); lamp_post(8, 0, 9); bed(-7, 5, -5, 5); hedge(-7, -5, -7, 4); hedge(7, -5, 7, 3); tree(-12, 0); tree(12, -4)
    outside("ext", "Z ulice", 21, 16, 38, .12)
    outside("ext2", "Priečelie", 11, 14, -20, .02, at=(0, 5, 4))
    peek(r, "in1"); peek(u, "in2"); peek(k, "in3", corner=3)


@podnik("Investičná spoločnosť", 2, "Presklená pasáž", "13 × 19", ["2 kurzové tabule", "zmluvný stôl"], "Ulička pod sklenenou klenbou s maklérskymi priehradkami po stranách. Na konci veľká tabuľa kurzov.")
def investicna2():
    theme("petrol", ("lime", "lime_shade"), wood=("iron_dark", "petrol_dark"))
    X, Z0, Z1 = 6, -10, 8
    fill(-X, -1, Z0, X, 0, Z1, "polished_blackstone_bricks")
    room(-X, Z0, X, Z1, 1, 9, "smooth_quartz")
    for x in range(-5, 6):
        for z in range(-9, 8):
            a = abs(x)
            put(x, 0, z, "polished_blackstone" if a == 2 else ("smooth_quartz" if (x + z) % 2 else "dark_prismarine") if a < 2 else "spruce_planks")
    fs = faces(-X, Z0, X, Z1, 1)
    f = fs["s"][0]
    plinth(fs, 10, 3, "marble_dark", sides="enw")
    # kované priečelie: celé sklo v mosadzi
    for x in range(-5, 6):
        for y in range(1, 10): put(x, y, Z1, AIR)
    for y in range(1, 10): put(-6, y, Z1, "polished_blackstone_bricks"); put(6, y, Z1, "polished_blackstone_bricks")
    W = 13 * 16
    carve_from = len(kit.boxes); f.box(16, 0, 7, W - 16, 12, 12, "petrol_dark")
    f.box(16, 12, 8, W - 16, 60, 9, "glass"); f.box(16, 72, 8, W - 16, 144, 9, "glass")
    for x in (0, 32, 64, 80 - 4, W - 80 + 4, W - 64, W - 32, W):
        x = min(max(x, 6), W - 6)
        big = x in (76, W - 76, 6, W - 6)
        q = 5 if big else 1.6
        f.box(x - q, 0, 4 if big else 6, x + q, 144, 20 if big else 12, "iron_dark"); 
        if big:
            f.box(x - q - 1.5, 0, 3, x + q + 1.5, 10, 22, "iron"); f.box(x - q - 1.5, 134, 3, x + q + 1.5, 144, 23, "iron"); f.box(x - q - .6, 130, 3.4, x + q + .6, 133, 22, "gold"); f.box(x - 1.5, 14, 20, x + 1.5, 126, 21.4, "gold")
    carve(carve_from, (-6 + 5) * 16, 16, Z1 * 16, (-6 + 8) * 16, 16 + 60, Z1 * 16 + 30)
    f.box(0, 60, 5, W, 72, 21, "iron_dark"); f.box(0, 58.5, 5, W, 60, 22, "gold"); sign(f.at(2, 0, 0), W - 64, "INVESTÍCIE", 1, 59, z=21)
    for x in range(24, W - 16, 12):
        if not 72 < x < W - 72: f.box(x - .6, 12, 7, x + .6, 60, 10, "iron_dark")
        f.box(x - .6, 72, 7, x + .6, 144, 10, "iron_dark")
    for y in (96, 120): f.box(16, y, 7, W - 16, y + 1.4, 10.4, "iron_dark")
    for a in (76, W - 80): f.box(a, 0, -16, a + 4, 52, 5, "petrol_dark"); f.box(a - .6, 10, -13, a + 4.6, 48, 2, "glass"); f.box(a - 1, 22, -12, a + 5, 28, -10, "gold")
    # vejár nad vchodom v čele klenby
    G = f.at(0, 9, 0)
    f.box(-3, 144, 0, W + 3, 152, 24, "iron_dark"); f.box(-4, 152, 0, W + 4, 154, 25, "gold")
    H = 92
    for g in (G, fs["n"][0].at(0, 9, 0)):
        for k in range(8, H // 4):
            w = (W / 2 - 4) * math.sqrt(1 - ((k * 4 - 8) / (H - 8)) ** 2) if k * 4 > 8 else W / 2
            g.box(W / 2 - w, k * 4, 8, W / 2 + w, k * 4 + 4, 9, "glass")
        for k in range(2, 8):
            w = (W / 2 - 4) * math.sqrt(max(0, 1 - ((k * 4 - 8) / (H - 8)) ** 2)); g.box(W / 2 - w, k * 4, 8, W / 2 + w, k * 4 + 4, 9, "glass")
        for i in range(-4, 5):
            a = i * 20
            f_ = 78
            g.box(W / 2 - 1, 10, 7, W / 2 + 1, 24, 11, "gold", 0, ("z", a, (W / 2, 10, 9)))
            for r in range(24, 84, 14):
                x, y = W / 2 - math.sin(math.radians(a)) * r, 10 + math.cos(math.radians(a)) * r
                g.box(x - 1, y - 7.4, 7, x + 1, y + 7.4, 10.4, "iron_dark", 0, ("z", a, (x, y, 9)))
        n = 48
        for i in range(n):                                # vonkajší oblúk
            a0, a1 = math.pi * i / n, math.pi * (i + 1) / n
            xs = sorted((W / 2 - math.cos(a0) * W / 2, W / 2 - math.cos(a1) * W / 2)); ys = sorted((8 + math.sin(a0) * (H - 8), 8 + math.sin(a1) * (H - 8)))
            g.box(xs[0] - 2, ys[0] - 1, 3, xs[1] + 2, ys[1] + 4, 21, "iron_dark"); g.box(xs[0] - 1, ys[1] + 4, 5, xs[1] + 1, ys[1] + 5.4, 22, "gold")
        emblem(g, 40, W / 2, 24, "chart", 11)
        g.oct(W / 2, 10, 3, H + 4, H + 12, "gold_dark"); g.oct(W / 2, 10, 5, H + 12, H + 22, "gold")
    barrel(-X, X, Z0, Z1, 10, 84, every=3)
    for k in "ew":
        g, L = fs[k]
        band(fs, 144, 8, gold=True, sides=k, tex="iron_dark"); 
        for i in range(0, L, 3): pier(g, 9, 9, 4, i * 16 + 8, tex="lime")
        for i in range(1, L - 1, 3): window(g.at(i, 1, 0), 2, 3, hood="none"); arch(g.at(i, 6, 0), 2, 3, "minecraft:block/quartz_block_bottom", "glass", trim=None)
    fill(-5, 1, Z0, 5, 9, Z0, DS); fill(-4, 10, Z0, 4, 10, Z0, AIR)
    g = fs["n"][0]
    band(fs, 144, 8, gold=True, sides="n"); door(g.at(1, 0, 0), 3)
    # galérie po stranách nad priehradkami
    @both
    def gal():
        fill(3, 5, -9, 5, 5, 7, "spruce_planks")
        Frame(3, 5, -9, "w").box(0, 0, 14, 17 * 16, 16, 18, "iron_dark"); Frame(3, 5, -9, "w").box(0, 13, 18, 17 * 16, 15, 19, "gold")
        railing(Frame(3, 6, -9, "w"), 17 * 16)
        for z in range(-9, 8, 4):
            c = Frame(3, 1, z); c.oct(8, 8, 5, 0, 4, "iron"); c.oct(8, 8, 2.6, 4, 58, "iron_dark"); c.oct(8, 8, 4, 54, 57, "gold"); c.oct(8, 8, 5.5, 58, 64, "iron")
            for s in (-1, 1): beam(Frame(3, 1, z, "w"), 8, 48, 8 + s * 14, 63, z=6, d=4, tex="iron_dark")
        for z in (-7, -3, 1, 5):
            if kit._mirror and z == -7: continue
            desk(Frame(4, 1, z - 0, "w").at(-1 + 0, 0, 0), 2, seat=False); npc(5.4, 1, z + .5, 90, ("librarian", "cartographer")[z % 2])
        for z in (-9, -5, -1, 3): fill(5, 1, z, 5, 3, z, "dark_oak_planks")
        lamps(4, ((4, -7), (4, -3), (4, 1), (4, 5)), 2)
        for z in (-6, 0, 5): ledger_shelf(Frame(5, 6, z - 1, "w"), 2, 3, z)
        round_table(Frame(4, 6, 1), item="lamp") if not kit._mirror else armchair(Frame(4, 6, 1, "w"))
    # koniec: tabuľa
    panel(Frame(0, 2, -9), "exchange", 5, 3); fill(-2, 1, -9, 2, 1, -9, "polished_blackstone"); price_board(Frame(-2, 6, -9), 5, 3, "TRH", 4, False)
    panel(Frame(0, 1, -5), "contract_table", 3, 1); both(lambda: plant(Frame(1, 1, 6), 3, 1.2)); rug(-1, -3, 1, 4, 1)
    for i in range(5): put(-5, 1 + i, -4 - i, "spruce_stairs[facing=north,half=bottom]"); fill(-5, 1, -4 - i, -5, i, -4 - i, "dark_oak_planks") if i else None
    fill(-5, 5, -7, -5, 5, -4, AIR); 
    for y, z in ((3, -2), (3, 3), (8, -5), (8, 0), (8, 5), (11, -2), (11, 3)): light(0, y, z, 13)
    for z in (-5, 0, 5): f0 = Frame(0, 9, z); hanging_lamp(f0, 84)
    fitout(-5, -9, 5, 7, 1, 4, sides="we"); fitout(-5, -9, 5, 7, 6, 9, sides="we", dado=0)
    street(-10, 9, 10, 15); both(lambda: (lamp_post(8, 0, 12), bed(7, 9, 9, 10), hedge(8, -10, 8, 8), tree(13, 2), tree(13, -8)))
    fill(-1, 0, 9, 1, 0, 9, "polished_andesite_slab[type=bottom]")
    outside("ext", "Z ulice", 19, 21, 33, .16, k=1.08)
    outside("ext2", "Priečelie", 16, 15, -16, .02, at=(0, 7, 8))
    outside("top", "Sklenená klenba", 13, 21, -42, .6, at=(0, 9, -1))
    look("in1", "Pasáž", (.5, 4.2, 7), (.5, 4.8, -8), 85)
    look("in2", "Z galérie", (-3.6, 8.4, 6.6), (2.6, 4, -6), 85)


@podnik("Investičná spoločnosť", 3, "Klub investorov", "23 × 17", ["1 kurzová tabuľa", "šachový stôl", "2 zmluvné stoly", "presýpacie hodiny fondu"], "Biela vila v záhrade. Knižnica s kozubom, šachový salónik, fondová miestnosť a terasa.")
def investicna3():
    theme("petrol", ("white", "lime"))
    WQ, WT = "smooth_quartz", "minecraft:block/quartz_block_bottom"
    fill(-11, -1, -8, 11, 1, 8, "stone_bricks")
    Y = 2
    room(-11, -8, 11, 8, Y, 12, WQ)
    fill(-10, 1, -7, 10, 1, 7, "spruce_planks"); fill(-3, 1, -7, 3, 1, 7, checker("smooth_quartz", "polished_blackstone")); fill(-10, 7, -7, 10, 7, 7, "spruce_planks"); fill(-10, 12, -7, 10, 12, 7, "spruce_planks")
    fs = faces(-11, -8, 11, 8, Y)
    f = fs["s"][0]
    for k, (g, L) in fs.items(): g.box(-4, -8, 15, L * 16 + 4, 0, 20, "white"); g.box(-3, -11, 15, L * 16 + 3, -8, 18, "lime")
    quoins(fs, 10, d=2); band(fs, 80, 6); band(fs, 162, 15, 1.2, gold=True, dent=True)
    for i in (1, 5, 15, 19):
        window(f.at(i, 1, 0), 3, 3, hood="gable"); window(f.at(i, 6, 0), 3, 3, hood="flat", box=True)
    arch(f.at(10, 0, 0), 3, 5, WT, "door"); arch(f.at(10, 6, 0), 3, 4, WT, "door", trim="lime")
    for k in "ew":
        g = fs[k][0]
        for i in (2, 7, 12): window(g.at(i, 1, 0), 3, 3, hood="gable"); window(g.at(i, 6, 0), 3, 3, hood="flat")
    g = fs["n"][0]
    for i in (2, 6, 14, 18): window(g.at(i, 1, 0), 3, 3, hood="flat"); window(g.at(i, 6, 0), 3, 3, hood="flat")
    arch(g.at(10, 0, 0), 3, 4, WT, "door"); arch(g.at(10, 6, 0), 3, 4, WT, "glass")
    # polkruhový portikus so 6 stĺpmi
    n0 = len(kit.boxes)
    for y0, y1, r, t in ((0, 16, 92, "minecraft:block/stone_bricks"), (16, 30, 88, "minecraft:block/stone_bricks"), (30, 32, 90, "white")): cyl(0, 9, 0, y0, y1, r, t, 0, 4, (8, 0))
    for y0, y1, r, t in ((0, 4, 82, "lime"), (4, 14, 80, "white"), (14, 16, 84, "gold"), (16, 22, 88, "white"), (22, 26, 94, "lime")): cyl(0, 9, 12, y0, y1, r, t, 0, 4, (8, 0))
    carve(n0, -200, -16, 0, 200, 400, 9 * 16)
    for a in (12, 48, 84, 96, 132, 168)[0:0] + (15, 52, 128, 165):
        t = math.radians(a)
        x, z = 8 + math.cos(t) * 74 - 8, math.sin(t) * 74 - 8
        class O(Frame):
            def box(self, p, q, r, s, u, v, *w): Frame.box(self, p + x, q, r + z, s + x, u, v + z, *w)
        c = O(0, Y, 9); H = 160
        c.oct(8, 8, 9, 0, 4, "white"); c.oct(8, 8, 7.5, 4, 8, "lime"); c.oct(8, 8, 6, 8, H - 18, "minecraft:block/quartz_pillar"); c.oct(8, 8, 7, H - 20, H - 18, "gold"); c.oct(8, 8, 7.5, H - 18, H - 8, "lime"); c.oct(8, 8, 9.5, H - 8, H, "white")
        for d in (-7, 4): c.box(8 + d, H - 14, -1, 11 + d, H - 7, 17, "gold")
        for i in range(1): c.oct(8, 8, 6, 185, 190, "white"); c.oct(8, 8, 3, 190, 200, "gold")
    n1 = len(kit.boxes)
    cyl(0, 9, 13, 10, 13, 86, "white", 80, 4, (8, 0)); cyl(0, 9, 13, 22, 25, 87, "white", 79, 4, (8, 0))
    for a in range(5, 180, 7): t = math.radians(a); x, z = 8 + math.cos(t) * 83, math.sin(t) * 83; Frame(0, 13, 9).box(x - 1.6, 13, z - 1.6, x + 1.6, 22, z + 1.6, "lime")
    carve(n1, -200, 0, 0, 200, 400, 9 * 16)
    fill(-2, 7, 9, 2, 7, 10, WQ); railing(Frame(-2, 8, 10), 80); railing(Frame(2, 8, 10, "e"), 28); railing(Frame(-2, 8, 9, "w"), 28); p = Frame(-2, 7, 10); p.box(-3, 8, -16, 83, 16, 20, "white")
    for a in (0, 70): p.box(a, -4, -16, a + 10, 8, 14, "lime")
    sign(Frame(-2, 12, 14), 80, "KLUB", 1, 2, z=6)
    fill(-3, 0, 14, 3, 1, 14, "stone_bricks"); fill(-3, 1, 14, 3, 1, 14, "smooth_quartz"); fill(-3, 0, 15, 3, 0, 15, "smooth_quartz"); fill(-3, 1, 15, 3, 1, 15, "smooth_quartz_slab[type=bottom]"); fill(-3, 0, 16, 3, 0, 16, "smooth_quartz_slab[type=bottom]"); fill(-2, 0, 13, 2, 1, 13, "smooth_quartz")
    # strecha s kupolkou
    smooth(13, "slate", sub(-11, -8, 11, 8, None, 1, 1, 0, lambda d: min(4.6, (d + .3) / 1.35)), hole={(x, z) for x in range(-2, 3) for z in range(-2, 3)})
    fill(-2, 16, -2, 2, 19, 2, lambda x, y, z: WQ if y == 19 or max(abs(x), abs(z)) == 2 else AIR); fill(-1, 13, -1, 1, 18, 1, AIR)
    for k, (g, L) in faces(-2, -2, 2, 2, 18).items(): arch(g.at(1, 0, 0), 3, 2, WT, "glass", trim=None, rise=14, warm=True); g.box(-4, 32, 0, 84, 38, 21, "white"); g.box(-3, 30, 0, 83, 32, 19, "gold"); [g.box(a, 0, 15, a + 6, 30, 19, "lime") for a in (0, 74)]
    dome(0, 0, 20, 46, 40, ("slate_roof", "slate_roof2"), t=46); Frame(0, 20, 0).box(-34, 0, -34, 50, 6, 50, "white"); finial(Frame(0, 22, 0).at(0, 0, 0), 1.6); flag(0, 23, 0, 52, 24)
    both(lambda: (chimney(9, -2, 14, 19, 1, 2)))
    # hala
    fill(-4, Y, -7, -4, 6, 7, WQ); fill(4, Y, -7, 4, 6, 7, WQ)
    both(lambda: (fill(4, Y, 2, 4, 4, 3, AIR), fill(4, Y, -5, 4, 4, -4, AIR)))
    for i in range(6): fill(-1, Y + i, -1 - i, 0, Y + i, -1 - i, "smooth_quartz_stairs[facing=north,half=bottom]") if i < 5 else None
    for i in range(5): 
        if i: fill(-1, Y, -1 - i, 0, Y + i - 1, -1 - i, WQ)
    fill(-1, 7, -6, 0, 7, -6, "smooth_quartz_stairs[facing=north,half=bottom]"); fill(-1, Y, -6, 0, 6, -6, WQ); fill(-1, 7, -5, 0, 7, -2, AIR)
    railing(Frame(1, 8, -2, "e"), 64); railing(Frame(-2, 8, -5, "w"), 64); railing(Frame(-1, 8, -1), 32)
    statue_scales(Frame(2, Y, 5)); plant(Frame(-2, Y, 5), 4, 1.3); tall_clock(Frame(-3, Y, 0, "e")); rug(-1, 1, 1, 6, Y)
    # knižnica vľavo
    for z, w in ((-7, 5),): ledger_shelf(Frame(-9, Y, z), 5, 4, 3)
    ledger_shelf(Frame(-10, Y, 1, "e"), 1, 4, 5); fireplace(Frame(-5, Y, -1, "w"), 5)
    for z in (-3, 1): armchair(Frame(-8, Y, z, "s" if z < 0 else "n"))
    round_table(Frame(-8, Y, -1)); globe(Frame(-10, Y, 6)); panel(Frame(-7, Y, 5, "n"), "chess_table", 3, 1); rug(-9, -3, -7, 1, Y); npc(-7.5, Y, 2.8, 0, "librarian", level=5); npc(-7.5, Y, 7.2, 180, "cartographer")
    lamps(6, ((-8, -4), (-8, 3)), 2)
    # fondy vpravo
    panel(Frame(7, Y + 1, -7), "exchange", 5, 3); fill(5, Y, -7, 9, Y, -7, "dark_oak_planks"); panel(Frame(9, Y, 3, "w"), "fund_hourglass", 3, 4); panel(Frame(7, Y, -2), "contract_table", 3, 1); npc(7.5, Y, -3.2, 0, level=5); both(lambda: None); chair(Frame(7, Y, 0, "n")); chair(Frame(8, Y, 0, "n"))
    lamps(6, ((7, -4), (7, 4)), 2); rug(6, -3, 8, 0, Y); plant(Frame(5, Y, 7), 6, 1.2)
    fitout(-10, -7, -5, 7, Y, 6); fitout(5, -7, 10, 7, Y, 6); fitout(-3, -7, 3, 7, Y, 6, sides="we", plaster="petrol_v"); fitout(-10, -7, 10, 7, 8, 11)
    # poschodie: každá izba má svoj účel; pod kupolou súkromný salónik
    LAMP[0] = "globe"
    for x in (-4, 4): partition(x, -7, x, 7, 8, 4, ((x, 4),), "stripped_dark_oak_wood")
    for a, b in ((-10, -5), (5, 10)): partition(a, 0, b, 0, 8, 4, ((-7 if a < 0 else 7, 0),), "stripped_dark_oak_wood")
    stairs(3, 8, 1, "n", 5)
    K = {}
    for x0, z0, x1, z1, y, h, nm, fn in ((-10, -7, -5, 7, Y, 5, "Knižnica a šach", None), (5, -7, 10, 7, Y, 5, "Predaj fondov", None), (-3, 1, 3, 7, Y, 5, "Hala", None),
                                         (-10, 1, -5, 7, 8, 4, "Porady členov", board), (-10, -7, -5, -1, 8, 4, "Archív výnosov", archive), (5, 1, 10, 7, 8, 4, "Správca fondov", lambda r: office(r, True)), (5, -7, 10, -1, 8, 4, "Maklérska izba", broker),
                                         (-3, 0, 3, 7, 8, 4, "Čitáreň nad vchodom", waiting), (-8, -4, 0, 4, 13, 3, "Súkromný salónik pod kupolou", lounge), (1, 0, 8, 4, 13, 3, "Vinotéka klubu", kitchen)):
        r = Room(x0, z0, x1, z1, y, h, nm); K[nm] = r
        if fn: fn(r)
        fill_rest(r, 2)
    # záhrada
    fill(-2, -1, 14, 2, -1, 27, mix(("smooth_stone", 60), ("polished_andesite", 40)))
    street(-13, -10, 13, -9); fill(-13, -1, -10, -12, -1, 13, PAVE); fill(12, -1, -10, 13, -1, 13, PAVE); fill(-13, -1, 9, 13, -1, 13, PAVE)
    @both
    def gd():
        hedge(4, 17, 12, 17); hedge(4, 25, 12, 25); hedge(12, 18, 12, 24); hedge(4, 18, 4, 19); hedge(4, 23, 4, 24); bed(6, 19, 10, 23); cypress(3, 27, 5); cypress(13, 15, 6); cypress(14, 6, 6); cypress(14, -2, 6); lamp_post(3, 0, 21); bench(Frame(9, 0, 11, "s"), 2); tree(18, 10); tree(18, -6)
        f = Frame(8, 0, 21); f.box(-2, 0, -2, 18, 6, 18, "lime"); f.oct(8, 8, 5, 6, 20, "white"); f.oct(8, 8, 9, 20, 24, "white"); f.oct(8, 8, 7, 24, 34, "leaf"); f.oct(8, 8, 4, 34, 38, "bloom_red")
    outside("ext", "Zo záhrady", 30, 36, 25, .16, k=.95, at=(0, 10, 4))
    outside("ext2", "Portikus", 15, 18, -28, .02, at=(0, 7.6, 10))
    look("in1", "Knižnica s kozubom", (-8.7, 5, 6.6), (-6.4, 3.4, -3), 85)
    look("in2", "Fondová miestnosť", (6.3, 5, 6.4), (8, 3.4, -4), 85)
    peek(K["Súkromný salónik pod kupolou"], "in3"); peek(K["Správca fondov"], "in4")
    for y, z in ((5, 5), (5, 1), (6, -6), (10, 0)): light(0, y, z, 15)


@podnik("Burza", 3, "Obchodná hala", "25 × 33", ["3 kurzové tabule", "váhy dvoch miest", "3 zmluvné stoly", "8 pultov makléra"], "Burzový dom s veľkým oblúkovým oknom a sklenenou klenbou nad obchodným kruhom. Galéria pre klientov.")
def burza1():
    theme("petrol", ("sand", "sand_shade"))
    X, Z0, Z1 = 12, -17, 14
    BK = "brown_terracotta"
    wl = mix(("mud_bricks", 100)); WT = "minecraft:block/mud_bricks"
    fill(-X, -1, Z0, X, 1, Z1, "deepslate_bricks")
    Y = 2
    room(-X, Z0, X, Z1, Y, 12, wl); fill(-X, 13, Z1, X, 13, Z1, wl); fill(-X, 13, Z0, X, 13, Z0, wl)
    for x in range(-11, 12):
        for z in range(Z0 + 1, Z1): put(x, 1, z, "polished_blackstone" if abs(x) in (8, 6) or z in (-12, 8) else "smooth_quartz" if (x + z) % 2 else "polished_granite" if abs(x) > 6 else "dark_prismarine")
    fs = faces(-X, Z0, X, Z1, Y)
    f = fs["s"][0]
    for k, (g, L) in fs.items(): g.box(-4, -10, 15, L * 16 + 4, 0, 20, Q); g.box(-3, -13, 15, L * 16 + 3, -10, 18, QL)
    quoins(fs, 11, d=2.4); band(fs, 84, 7, gold=True, sides="enw"); band(fs, 176, 14, 1.2, gold=True, dent=True, sides="enw")
    # čelo: obrovský oblúk medzi dvoma vežami
    for sx in (-1, 1):
        x0 = 9 if sx > 0 else -13
        fill(x0, 0, 12, x0 + 4, 1, 16, "deepslate_bricks"); fill(x0, Y, 12, x0 + 4, 23, 16, wl); fill(x0 + 1, Y, 13, x0 + 3, 22, 15, AIR)
        t = faces(x0, 12, x0 + 4, 16, Y)
        for k, (g, L) in t.items():
            for i in (0, 72): g.box(i - (2 if i == 0 else 0), 0, 15, i + 8 + (2 if i else 0), 350, 19, Q)
            for y, d in ((84, 7), (176, 10), (262, 8)): cornice(g, 0, 80, y, depth=d, gold=y == 176)
            cornice(g, 0, 80, 336, depth=13, gold=True, dent=True)
            if k in "s" + ("e" if sx > 0 else "w") + "n":
                if k != "n": window(g.at(2, 1, 0), 1, 3, hood="flat"); arch(g.at(1, 6, 0), 3, 4, WT, "glass")
                arch(g.at(1, 12, 0), 3, 4, WT, "glass", warm=True); arch(g.at(1, 17, 0), 3, 4, WT, "open")
            else: arch(g.at(1, 17, 0), 3, 4, WT, "open")
            g.box(0, 352, 0, 80, 356, 18, QL)
        roof(x0, 12, x0 + 4, 16, 24, 7, lambda h: -.8 + h * .5 if h < 1.5 else -.05 + (h - 1.5) * .47, ("cop_roof", "cop_roof2"), core="waxed_oxidized_cut_copper"); finial(Frame(x0 + 2, 30, 14), 1.2); flag(x0 + 2, 31, 14, 48, 22)
        fill(x0 + 1, 18, 13, x0 + 3, 18, 15, "spruce_planks"); bell(Frame(x0 + 2, 20, 14), 1.4, frame=False); light(x0 + 1, 20, 14, 13); light(x0 + 2, 15, 13, 14); light(x0 + 2, 9, 13, 13)
    fill(-8, 13, Z1, 8, 20, Z1, wl)
    A = Frame(-7, Y, Z1)
    arch(A.at(0, 5, 0), 15, 13, WT, "glass", d=6, rise=112, wood="petrol_dark")
    for i in range(-5, 6): 
        a = i * 15
        for r in range(26, 112, 15): x, y = 120 - math.sin(math.radians(a)) * r, 176 + math.cos(math.radians(a)) * r * .93; A.box(x - 1.3, y - 8, 9, x + 1.3, y + 8, 11.6, "gold_dark", 0, ("z", a, (x, y, 10)))
    emblem(A, 54, 120, 176, "chart", 11, 4)
    A.box(-4, 66, 12, 244, 82, 24, Q); A.box(-4, 62, 12, 244, 66, 21, "gold"); sign(A.at(2, 0, 0), 176, "BURZA", 2, 59, z=24)
    for i in (1, 6, 11): arch(A.at(i, 0, 0), 3, 4, WT, "door", d=4)
    for i in (0, 4.5, 9.5, 14): A.box(i * 16 + 3, 0, 15, i * 16 + 13, 60, 22, Q); A.box(i * 16 + 1, 0, 15, i * 16 + 15, 8, 24, QL); A.box(i * 16 + 1, 52, 15, i * 16 + 15, 60, 24, QL); A.box(i * 16 + 2, 49, 15, i * 16 + 14, 52, 23, "gold")
    n = 30                                                # čelný štít nad oblúkom
    for i in range(n):
        a0, a1 = math.pi * i / n, math.pi * (i + 1) / n
        xs = sorted((120 - math.cos(a0) * 144, 120 - math.cos(a1) * 144)); ys = sorted((184 + math.sin(a0) * 128, 184 + math.sin(a1) * 128))
        if xs[1] < -18 or xs[0] > 258: continue
        A.box(max(-20, xs[0]) - 1, ys[0], 2, min(260, xs[1]) + 1, ys[1] + 6, 24, Q); A.box(max(-20, xs[0]) - 1, ys[1] + 6, 2, min(260, xs[1]) + 1, ys[1] + 9, 27, QL)
    for x in range(-8, 9):
        for y in range(14, 22):
            if (x * 16) ** 2 / 144 ** 2 + ((y - 13.5) * 16) ** 2 / 122 ** 2 > .97: put(x, y, Z1, AIR)
    statue_scales(Frame(0, 21, Z1).at(0, 1, 0))
    fill(-9, 0, 15, 9, 1, 15, "polished_andesite") ; fill(-8, 0, 16, 8, 0, 17, "polished_andesite"); fill(-8, 1, 16, 8, 1, 16, "polished_andesite_slab[type=bottom]"); fill(-8, 0, 18, 8, 0, 18, "polished_andesite_slab[type=bottom]")
    # strechy: bočné lode nízke, hlavná klenba zo skla
    for x0, x1 in ((-12, -9), (9, 12)): fill(x0, 13, Z0, x1, 13, 11, "deepslate_tiles")
    for k, (g, L) in faces(-12, Z0, 12, 11, 13).items():
        if k in "ew":
            for i in range(0, L, 4): pedestal(g.at(i, 1, 0), ball=i % 8 == 0)
            balustrade(g.at(0, 1, 0), L * 16)
    fill(-9, 13, Z0, -9, 14, 13, wl); fill(9, 13, Z0, 9, 14, 13, wl); fill(-8, 13, Z0, 8, 14, Z0, wl)
    for x, fc in ((-9, "w"), (9, "e")): g = Frame(x, 14, Z0 if fc == "w" else 13, fc); cornice(g, 0, 31 * 16, 4, depth=8, gold=True)
    barrel(-9, 9, Z0, 13, 15, 128, every=4)
    g = Frame(9, 15, Z0, "n")
    for k in range(32): w = 152 * math.sqrt(1 - (k / 32) ** 2); g.box(152 - w, k * 4, 8, 152 + w, k * 4 + 4, 9, "glass")
    for a in range(-120, 121, 24): g.box(152 + a - 1, 0, 7, 152 + a + 1, 128 * math.sqrt(1 - (a / 152) ** 2), 11, "iron_dark")
    for k in "ew":
        g = fs[k][0]
        for i in range(2, 28, 5): 
            j = i if k == "w" else 31 - i - 2
            window(g.at(j, 1, 0), 3, 4, hood="flat"); arch(g.at(j, 7, 0), 3, 3, WT, "glass"); 
        for i in range(0, 30, 5): j = i if k == "w" else 31 - i; pilaster(g.at(j, 0, 1), 11, w=10, d=5)
    for i in (3, 8, 14, 19): window(fs["n"][0].at(i, 1, 0), 3, 4, hood="flat"); window(fs["n"][0].at(i, 7, 0), 3, 3, hood="flat")
    # HALA: galéria a stĺpy
    @both
    def gal():
        fill(8, 7, -16, 11, 7, 11, "spruce_planks"); g = Frame(8, 7, -16, "w"); g.box(0, 0, 14, 28 * 16, 6, 18, Q); g.box(0, 6, 14, 28 * 16, 16, 21, QL); g.box(0, 13, 21, 28 * 16, 15, 22, "gold"); railing(Frame(8, 8, -16, "w"), 28 * 16)
        for z in range(-15, 11, 5): column(8, z, Y, 6, r=5.5); 
        for z in range(-15, 11, 5):
            c = Frame(8, 8, z); c.oct(8, 8, 3, 0, 100, "iron_dark"); c.oct(8, 8, 4.4, 40, 43, "gold"); c.oct(8, 8, 5, 94, 100, "gold")
        for z in (-13, -8, -3, 2): teller(Frame(9, Y, z - 1, "w"), 3); npc(10.6, Y, z + .5, 90, ("librarian", "cartographer")[z % 2])
        for z in (-12, -7, -2, 3): lamps(6, ((10, z),), 6)
        for z in (-15, -5, 5): ledger_shelf(Frame(11, 8, z, "w"), 1, 4, z)
        for z in (-10, 0): round_table(Frame(10, 8, z), item="lamp"); armchair(Frame(10, 8, z + 1, "n")); armchair(Frame(10, 8, z - 1, "s"))
        light(10, 10, -13, 13); light(10, 10, -3, 13); light(10, 10, 7, 13)
    fill(-7, 7, -16, 7, 7, -14, "spruce_planks"); g = Frame(-7, 7, -14); g.box(0, 0, 14, 240, 6, 18, Q); g.box(0, 6, 14, 240, 16, 21, QL); railing(Frame(-7, 8, -14), 240)
    pit(0, -2, Y, 88, 3)
    p = Frame(0, Y, -2); p.oct(8, 8, 8, 1, 12, "marble_dark"); p.oct(8, 8, 9.5, 12, 14, "gold"); 
    class Up(Frame):
        def box(self, a, b, c, d, e, g, *q): Frame.box(self, a * 1.4 - 3.2, b * 1.4 + 14, c * 1.4 - 3.2, d * 1.4 - 3.2, e * 1.4 + 14, g * 1.4 - 3.2, *q)
    bell(Frame(0, Y + 1, -2), 1.3, frame=False)
    for a, t in ((25, 0), (110, 1), (200, 2), (290, 3), (335, 4)): r = 3.9; x, z = .5 + math.cos(math.radians(a)) * r, -1.5 + math.sin(math.radians(a)) * r; npc(round(x, 2), Y + .62, round(z, 2), round(math.degrees(math.atan2(x - .5, -(z + 1.5)))), ("librarian", "cartographer", "cleric", "librarian", "cartographer")[t], ("plains", "savanna", "snow", "taiga", "plains")[t])
    # čelná stena: tabule
    fill(-7, Y, -14, 7, 6, -14, "dark_oak_planks"); panel(Frame(0, Y + 1, -13), "exchange", 5, 3)
    for x in (-5, 5): panel(Frame(x, Y + 1, -13), "exchange", 5, 3)
    fill(-7, Y, -13, 7, Y, -13, "polished_blackstone"); fill(-7, 6, -13, 7, 6, -13, AIR)
    price_board(Frame(-5, 9, -16), 11, 4, "KURZY DŇA", 6)
    panel(Frame(0, Y, 10), "contract_table", 3, 1); 
    # predsieň s galériou
    fill(-8, 7, 11, 8, 7, 13, "spruce_planks"); g = Frame(8, 7, 11, "n"); g.box(16, 0, 14, 256, 6, 18, Q); g.box(16, 6, 14, 256, 16, 21, QL); railing(Frame(7, 8, 11, "n"), 240); panel(Frame(0, 8, 12, "n"), "fund_scales", 5, 5); both(lambda: (panel(Frame(5, 8, 12, "n"), "contract_table", 3, 1)))
    both(lambda: hanging_lamp(Frame(4, 5, 11), 16))
    for i in range(6): put(-11, Y + i, 9 - i, "spruce_stairs[facing=north,half=bottom]"); fill(-11, Y, 9 - i, -11, Y + i - 1, 9 - i, "spruce_planks") if i else None
    fill(-11, 7, 5, -11, 7, 8, AIR); railing(Frame(-10, 8, 8, "e"), 64)
    for z in (-9, 5): chandelier(Frame(0, 13, z), 34, 118)
    rug(-1, 4, 1, 8, Y)
    for x, y, z in ((0, 6, 3), (4, 6, -6), (-4, 6, -6), (0, 5, -9), (4, 5, 4), (-4, 5, 4), (0, 10, -12)): light(x, y, z, 15)
    fitout(-11, -16, 11, 10, Y, 6, sides="we"); fitout(-11, -16, 11, 10, 8, 12, sides="we", dado=0)
    street(-17, 16, 17, 27); fill(-15, -1, -18, -13, -1, 15, PAVE); fill(13, -1, -18, 15, -1, 15, PAVE)
    both(lambda: (lamp_post(11, 0, 20), lamp_post(5, 0, 22), bed(9, 23, 15, 26), hedge(14, -17, 14, 11), cypress(16, 14), tree(20, 6), tree(20, -8)))
    outside("ext", "Z námestia", 33, 38, 28, .2, k=1.02, at=(0, 13, 4))
    outside("ext2", "Vchod", 20, 25, -22, .02, at=(0, 9, 15))
    outside("top", "Sklenená klenba", 24, 34, -42, .55, at=(0, 14, -1))
    look("in1", "Obchodný kruh", (.5, 5.6, 8.6), (.5, 5.2, -10), 92)
    look("in2", "Z galérie", (-9.4, 11, 9.4), (2, 4, -6), 88)
    look("in3", "Priehradky maklérov", (5.8, 4.6, 7), (10, 3.4, -6), 82)


@podnik("Investičná spoločnosť", 5, "Dvojvežové sídlo", "33 × 21", ["4 kurzové tabule", "presýpacie hodiny fondu", "váhy dvoch miest", "4 zmluvné stoly", "strom holdingu"], "Najväčšie sídlo v ponuke: dve bridlicové veže spojené presklenou halou a mostom vo výške. V korune zasadačka.")
def investicna5():
    theme("petrol", ("lime", "lime_shade"))
    BD, BT = mix(("deepslate_bricks", 100)), "minecraft:block/deepslate_bricks"
    F = 1
    fill(-17, -1, -10, 17, 0, 10, "polished_blackstone_bricks")
    # spojovacia hala
    room(-6, -8, 6, 7, F, 13, BD); fill(-5, 0, -7, 5, 0, 6, checker("smooth_quartz", "dark_prismarine")); fill(-6, 14, -8, 6, 14, 7, "deepslate_tiles")
    # veže
    HE = {1: 9, -1: 7}
    def tower(s):
        x0, x1 = (6, 16) if s > 0 else (-16, -6)
        N = HE[s]
        room(x0, -8, x1, 8, F, F + N * 5 - 1, BD)
        t = faces(x0, -8, x1, 8, F)
        for j in range(N + 1): fill(x0 + 1, F - 1 + j * 5, -7, x1 - 1, F - 1 + j * 5, 7, "spruce_planks" if 0 < j < N else checker("smooth_quartz", "dark_prismarine") if j == 0 else "deepslate_tiles")
        inner = "w" if s > 0 else "e"
        for k, (g, L) in t.items():
            H = N * 80
            for i in range(0, L, 5 if L == 11 else 4):
                i = min(i, L - 1); pier(g, N * 5, 12, 7, i * 16 + 8, base=k != inner)
                Z = g.at(i, N * 5, 0); Z.box(2, -4, 8, 14, 8, 25, "lime"); Z.box(3.5, 8, 10, 12.5, 26, 23, BT); Z.box(2.5, 26, 9, 13.5, 30, 24, "lime"); Z.oct(8, 16.5, 3.4, 30, 40, "gold")
            for j in range(N):
                for i in (range(1, L - 1, 5) if L == 11 else range(1, L - 1, 4)):
                    w = 4 if L == 11 else 3
                    if k == inner and (j < 3 or j == 5): continue
                    if k == "s" and j == 0: arch(g.at(i, 0, 0), w, 4, BT, "glass", sill=8, wood="petrol_dark")
                    elif j == N - 1: arch(g.at(i, j * 5, 0), w, 4, BT, "glass", wood="petrol_dark", trim="lime")
                    else: office_window(g.at(i, j * 5 + 1, 0), w, 3)
                if j % 3 == 2: g.box(-6, j * 80 + 70, 14, L * 16 + 6, j * 80 + 76, 25, "lime"); g.box(-5, j * 80 + 68, 14, L * 16 + 5, j * 80 + 70, 24, "gold")
            g.box(-6, H - 12, 14, L * 16 + 6, H - 4, 26, "lime"); g.box(-5, H - 15, 14, L * 16 + 5, H - 12, 24, "gold")
        Y = F + N * 5
        smooth(Y, "copper", sub(x0 + 1, -7, x1 - 1, 7, None, 1, 0, 0, lambda d: (d + .1) / .42 if d < 2 else min(9.4, 5 + ((d - 2) / .32) ** .77)))
        for k, (g, L) in faces(x0 + 1, -7, x1 - 1, 7, Y).items():
            c = L * 8
            for dx in ((0,) if L < 12 else (-56, 0, 56)):
                g.box(c + dx - 15, 0, -10, c + dx + 15, 34, 14, "lime"); g.box(c + dx - 10, 6, 14, c + dx + 10, 30, 14.8, "glass_warm", 12); g.box(c + dx - 1, 6, 14.6, c + dx + 1, 30, 16, "gold"); [g.box(c + dx - 18 + i * 3, 34 + i * 4, -14, c + dx + 18 - i * 3, 38 + i * 4, 17, "cop_roof2" if i % 2 else "cop_roof") for i in range(6)]
        cx = (x0 + x1) // 2
        q = Frame(cx, Y + 10, 0); q.box(-10, -6, -30, 26, 2, 46, "lime"); q.box(-8, 2, -28, 24, 4, 44, "gold")
        for z in (-26, 34): q.oct(8, z + 4, 2.4, 4, 20, "gold_dark"); q.oct(8, z + 4, 4.5, 20, 30, "gold")
        flag(cx, Y + 10, 0, 76, 34)
    tower(1); tower(-1)
    # presklené priečelie haly
    A = Frame(-5, F, 7)
    fill(-5, F, 7, 5, 13, 7, BD)
    arch(A.at(0, 4, 0), 11, 9, BT, "glass", d=6, rise=70, wood="petrol_dark")
    for i in range(-4, 5):
        for r in range(22, 72, 14): a = i * 20; x, y = 88 - math.sin(math.radians(a)) * r, 138 + math.cos(math.radians(a)) * r * .8; A.box(x - 1.2, y - 7, 9, x + 1.2, y + 7, 11.4, "gold_dark", 0, ("z", a, (x, y, 10)))
    emblem(A, 44, 88, 138, "chart", 11, 4)
    fill(-1, F, 7, 1, 4, 7, AIR); arch(A.at(4, 0, 0), 3, 4, BT, "door", d=8)
    for i in (0, 8): arch(A.at(i, 0, 0), 3, 4, BT, "glass", sill=8, wood="petrol_dark")
    A.box(-3, 62, 14, 179, 80, 27, "lime"); A.box(-3, 59, 14, 179, 62, 25, "gold"); sign(A.at(0, 0, 0), 176, "INVESTÍCIE", 2, 60, z=27) if True else None
    cornice(A, 0, 176, 210, depth=14, gold=True, dent=True, ends=(False, False)); 
    for z, y in ((8, 14),): balustrade(Frame(-5, 14, 7), 176, y=14)
    N = Frame(5, F, -8, "n")
    for i in (1, 5): office_window(N.at(i, 2, 0), 4, 4); office_window(N.at(i, 8, 0), 4, 4)
    fill(-4, 14, -5, 4, 14, 3, AIR); fill(-5, 14, -6, 5, 15, -6, BD); fill(-5, 14, 4, 5, 15, 4, BD); fill(-5, 14, -6, -5, 15, 4, BD); fill(5, 14, -6, 5, 15, 4, BD); barrel(-5, 5, -6, 4, 16, 64)
    for z, fc in ((-6, "n"), (4, "s")):
        g = Frame(-5 if fc == "s" else 5, 16, z, fc)
        for k in range(16): w = 88 * math.sqrt(1 - (k / 16) ** 2); g.box(88 - w, k * 4, 8, 88 + w, k * 4 + 4, 9, "glass")
        for a in range(-72, 73, 24): g.box(88 + a - 1, 0, 7, 88 + a + 1, 64 * math.sqrt(1 - (a / 88) ** 2), 11, "iron_dark")
    # most vo výške
    BY = 26
    fill(-5, BY - 1, -3, 5, BY - 1, 3, "polished_blackstone_bricks"); fill(-5, BY, -2, 5, BY + 3, 2, AIR); fill(-5, BY + 4, -3, 5, BY + 4, 3, "deepslate_tiles")
    for z, fc in ((3, "s"), (-3, "n")):
        g = Frame(-5 if fc == "s" else 5, BY, z, fc)
        g.box(0, 0, 4, 176, 10, 12, "petrol_dark"); g.box(0, 10, 7, 176, 64, 8, "glass"); g.box(0, 10, 3, 176, 12, 13, "gold"); g.box(0, 58, 3, 176, 64, 13, "iron_dark")
        for i in range(12): g.box(i * 16 - 1, 10, 5, i * 16 + 1, 64, 11, "iron_dark")
        g.box(0, -20, 6, 176, 0, 20, "lime"); g.box(0, -4, 20, 176, -2, 21, "gold"); g.box(0, 64, 4, 176, 78, 21, "lime"); g.box(0, 78, 0, 176, 81, 23, "gold"); emblem(g, 30, 88, 32, "chart", 13)
        for i in range(8):                                # oblúk pod mostom
            for e in (0, 1): a = i * 11; y = -20 - 34 * (1 - math.sqrt(1 - (1 - (i + .5) / 8) ** 2)); x = a if e == 0 else 176 - a - 11; g.box(x, y - 6, 7, x + 11, -19, 17, "iron_dark"); g.box(x, y - 8, 6, x + 11, y - 6, 18, "gold")
    for x in (6, -6): fill(x, BY, -1, x, BY + 2, 1, AIR); fill(x, BY + 3, -1, x, BY + 3, 1, BD)
    for a, b in ((80, 113), (-97, -64)):                  # priechody z haly a mosta do veží
        for y0, h in ((F, 4), (6, 4), (11, 3), (BY, 3)): carve(0, a, y0 * 16, -16, b, (y0 + h) * 16, 32)
    rug(-5, -1, 5, 1, BY)
    for x in (-3, 0, 3): hanging_lamp(Frame(x, BY + 3, 0), 2)
    for x in (-4, 4): armchair(Frame(x, BY, 2, "n")); plant(Frame(x, BY, -2), 4)
    # HALA
    for x in (-6, 6):
        for y0 in (F, 6, 11): fill(x, y0, -1, x, y0 + (3 if y0 < 11 else 2), 1, AIR)
    @both
    def gl():
        for y in (5, 10): fill(4, y, -7, 5, y, 6, "spruce_planks"); g = Frame(4, y, -7, "w"); g.box(0, 0, 13, 224, 6, 17, "lime"); g.box(0, 6, 13, 224, 16, 20, "lime_shade"); g.box(0, 13, 20, 224, 15, 21, "gold"); railing(Frame(4, y + 1, -7, "w"), 224)
        for z in (-6, -2, 2, 6):
            c = Frame(3, F, z); c.oct(8, 8, 8, 0, 6, "marble_dark"); c.oct(8, 8, 4.6, 6, 144, "minecraft:block/quartz_pillar"); [c.oct(8, 8, 6.4, a, a + 4, "gold") for a in (8, 60, 138)]
        plant(Frame(5, F, 6), 5, 1.4); wall_lamp(Frame(5, 3, 4, "w")); wall_lamp(Frame(5, 3, -4, "w"))
    fill(-3, F, -7, 3, F, -7, "polished_blackstone"); panel(Frame(0, F + 1, -7), "exchange", 5, 3); price_board(Frame(-3, 7, -7), 7, 5, "KURZY DŇA", 9)
    pit(0, 0, F, 44, 2); bell(Frame(0, F, 0).at(0, 0, 0), 1.4, frame=False); chandelier(Frame(0, 10, 0), 32, 180); rug(-1, 4, 1, 6, F)
    for x, y, z in ((0, 4, 3), (0, 4, -3), (0, 8, 3), (0, 8, -4), (0, 12, 0)): light(x, y, z, 15)
    fitout(-5, -7, 5, 6, F, 13, sides="we")
    # poschodia veží: účel každého poschodia zdola nahor
    LAMP[0] = "globe"; got = {}
    PLAN = {1: ((waiting, "Predaj fondov"), (mail, "Podateľňa"), (office, "Správa fondov"), (broker, "Maklérska sála"), (archive, "Archív zmlúv"), (maproom, "Obchod medzi mestami"), (kitchen, "Jedáleň zamestnancov"), (lounge, "Salónik klientov"), (board, "Predstavenstvo")),
            -1: ((waiting, "Predaj akcií"), (office, "Analytici"), (broker, "Obchodovanie"), (office, "Dlhopisy"), (archive, "Výkazy firiem"), (vault, "Úschova cenných papierov"), (lambda r: office(r, True), "Riaditeľ"))}
    for s in (1, -1):
        x0 = 7 if s > 0 else -15
        for j in range(HE[s]):
            y = F + j * 5
            fitout(x0, -7, x0 + 8, 7, y, y + 3, sides="nswe"); beams(x0, -7, x0 + 8, 7, y + 3, every=5)
        for j in range(HE[s] - 1): stairs(x0 + 7, F + j * 5, -7, "w", 5)
        for j, (fn, nm) in enumerate(PLAN[s]):
            y = F + j * 5
            if j == 0:
                teller(Frame(x0 + 4, y, -3 if s > 0 else 2, "w" if s > 0 else "e"), 6); npc(x0 + (5.6 if s > 0 else 3.4), y, .5, 90 if s > 0 else -90); counter_sign(Frame(x0 + 4, y, -3 if s > 0 else 2, "w" if s > 0 else "e"), 96, "FONDY" if s > 0 else "AKCIE"); ledger_shelf(Frame(x0 + (8 if s > 0 else 0), y, -3 if s > 0 else 2, "w" if s > 0 else "e"), 6, 4, 4)
            if nm == "Predstavenstvo": panel(Frame(x0 + 4, y, 7, "n"), "holding_tree", 5, 4)
            if nm == "Správa fondov": panel(Frame(x0 + 4, y, 7, "n"), "fund_hourglass", 3, 4)
            if nm in ("Maklérska sála", "Obchodovanie"): panel(Frame(x0 + 4, y, 7, "n"), "exchange", 5, 3)
            if nm in ("Salónik klientov", "Dlhopisy"): panel(Frame(x0 + 5, y, 3), "contract_table", 3, 1)
            r = Room(x0, -5, x0 + 8, 7, y, 4, nm); r.keep |= {(x0 + 1, z) for z in range(-5, 8)}; fn(r); fill_rest(r, 3); got[nm] = r
    s = 1
    street(-21, 11, 21, 22); both(lambda: (fill(18, -1, -12, 20, -1, 10, PAVE), lamp_post(5, 0, 14), lamp_post(14, 0, 14), bed(9, 17, 16, 20), cypress(19, 7), cypress(19, 0), cypress(19, -7), tree(25, 8), tree(25, -6)))
    fill(-3, 0, 8, 3, 0, 10, "polished_blackstone_bricks"); fill(-3, 0, 11, 3, 0, 11, "polished_blackstone_brick_slab[type=bottom]"); both(lambda: lion(Frame(5, 1, 10)))
    outside("ext", "Celé sídlo", 62, 44, 27, .08)
    outside("ext2", "Vstup do haly", 18, 26, -20, .02, at=(0, 8.4, 9))
    outside("top", "Most medzi vežami", 28, 34, 32, .14, at=(0, 31, 0))
    look("in1", "Hala", (.5, 4.2, 6.4), (.5, 5.6, -6), 95)
    look("in2", "Fondy pri prepážke", (7.6, 3.4, 6.4), (12, 2.2, -2), 82)
    peek(got["Maklérska sála"], "in3"); peek(got["Predstavenstvo"], "in5")
    look("in4", "Vnútri mosta", (-5, 28.4, 0.5), (6, 27.4, .5), 80)
