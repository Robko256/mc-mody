"""Investičná spoločnosť: nové pobočky, hvezdáreň, terasy a sídlo so zimnou záhradou."""
from interier import *


def exchange_wall(z, x, y=1):
    """Tabuľa burzy na tmavom podstavci pri severnej stene (x = stred)."""
    fill(x - 2, y, z, x + 2, y, z, "polished_blackstone"); panel(Frame(x, y + 1, z), "exchange", 5, 3)


def desks(z, x0, x1, sign_="FONDY", y=1, npcs=1):
    teller(Frame(x0, y, z), x1 - x0 + 1)
    W = min(72, (x1 - x0 + 1) * 16 - 4)
    counter_sign(Frame(x0, y, z).at((x1 - x0 + 1) // 2 - W // 32, 0, 0), W, sign_, 58)
    for i in range(npcs): npc(x0 + (x1 - x0 + 1) * (i + .5) / npcs, y, z - .8, 0, ("librarian", "cartographer")[i % 2], level=5)


@podnik("Investičná spoločnosť", 1, "Úzky dom s presklením", "7 × 13", [], "Štíhly kupecký dom, celé priečelie je z malých sklenených tabuliek. Štyri podlažia svetla, ideálny do radovej ulice.")
def investicna6():
    theme("petrol", ("white", "lime")); LAMP[0] = "globe"
    style(door='dark_oak', sill=None, trim='smooth_quartz', lintel=None, glass='cyan_stained_glass_pane', spandrel='dark_prismarine', pillar='smooth_quartz', roof='deepslate_tile')
    X, Z = 3, 6
    W = "smooth_quartz"
    ys, top = levels(-X, -Z, X, Z, (4, 3, 3), W, checker("polished_blackstone", "smooth_quartz"), base="polished_blackstone_bricks", plaster="white")
    q = sub(-X, -Z, X, Z, "z", 1.9, 1, 1, None, 1)
    for x in (-X, X): fill(x, top, -Z, x, top, Z, W)
    smooth(top, "slate", q)
    for g in (Frame(-X, top, Z), Frame(X, top, -Z, "n")): gable_end(g, 7, q, top, "smooth_quartz"); window(g.at(3, 1, 0), 1, 3, hood=None)
    fs = faces(-X, -Z, X, Z, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    office_window(s.at(1, 1, 0), 1, 3); office_window(s.at(5, 1, 0), 1, 3); door(s.at(3, 1, 0), 3, 1)
    fill(-1, 1, Z, -1, 3, Z, W); fill(1, 1, Z, 1, 3, Z, W)
    for y, h in ((6, 3), (10, 3)): office_window(s.at(1, y, 0), 5, h); s.box(8, y * 16 - 14, 15, 104, y * 16 - 2, 18, "petrol"); s.box(8, y * 16 - 3, 15, 104, y * 16 - 1, 19, "gold")
    for x in (0, 6): pier(s.at(x, 1, 0), 12, 8, 4, base=True)
    s.box(0, top * 16 - 6, 12, 112, top * 16, 21, Q); sign(s.at(1, 4, 0), 80, "INVESTÍCIE", 1, 12, z=19)
    rows(n, 6, (2,), lambda h: window(h, 3, 2, hood=None)); rows(n, 10, (2,), lambda h: window(h, 3, 2, hood=None)); rows(n, 2, (2,), lambda h: window(h, 3, 2, hood=None))
    for y, h in ((2, 2), (6, 2), (10, 2)): [rows(g, y, (2, 9) if g is w else (2, 9), lambda k: window(k, 2, h, hood=None)) for g in (e, w)]
    stairs(2, 1, 2, "n", 5); stairs(2, 6, 2, "n", 4); stairs(2, 10, 2, "n", 4)
    exchange_wall(-5, 0)
    desks(-2, -2, 0, "FONDY")
    r = Room(-2, -1, 2, 5, 1, 4, "Klienti a kurzy", "contract_table"); waiting(r); r.rug(1)
    a = Room(-2, -5, 2, 5, 6, 3, "Makléri"); office(a); fill_rest(a, 2)
    b = Room(-2, -5, 2, 5, 10, 3, "Správca fondu"); office(b, True); fill_rest(b, 2)
    c = Room(-1, -5, 1, 5, top, 4, "Archív pod hrebeňom"); archive(c)
    street(-8, 7, 8, 13); lamp_post(-6, 0, 11); lamp_post(6, 0, 11); tree(10, 2); tree(-10, -3)
    outside("ext", "Z ulice", 22, 14, 30, .12)
    outside("ext2", "Presklené priečelie", 14, 9, -14, .02, at=(0, 7, 6))
    peek(r, "in1", "Prízemie"); peek(a, "in2"); peek(b, "in3")


@podnik("Investičná spoločnosť", 1, "Záhradný pavilón", "15 × 15", [], "Osemhranný pavilón s oknami až po zem a zelenou zvonovou strechou. Dole poradca pri tabuli kurzov, hore salónik s výhľadom.")
def investicna8():
    theme("petrol", ("white", "lime")); LAMP[0] = "ring"
    style(door='waxed_oxidized_copper', sill='waxed_oxidized_copper', trim='smooth_quartz', lintel=None, glass='glass_pane', roof='waxed_oxidized_cut_copper')
    W, SM = "smooth_quartz", "minecraft:block/quartz_block_bottom"
    T = lambda x, z: max(abs(x), abs(z), (abs(x) + abs(z)) * .72)
    for x in range(-9, 10):
        for z in range(-9, 10):
            if T(x, z) <= 8.6: put(x, 0, z, "polished_andesite" if T(x, z) > 6.4 else "smooth_quartz" if (x + z) % 2 else "dark_prismarine"); put(x, -1, z, "stone_bricks")
    tower8(0, 0, 7.3, 1, 7, W, (6,), "oak_planks", "white")
    for g in (Frame(-3, 1, 7), Frame(7, 1, 3, "e"), Frame(3, 1, -7, "n"), Frame(-7, 1, -3, "w")):
        if g.f == "s": arch(g.at(2, 0, 0), 3, 5, SM, "door"); [arch(g.at(i, 0, 0), 2, 4, SM, "glass") for i in (0, 5)]
        else: arch(g.at(0, 0, 0), 3, 5, SM, "glass"); arch(g.at(4, 0, 0), 3, 5, SM, "glass")
    for sx in (-1, 1):
        for sz in (-1, 1):
            for d in (0, 1): window(Frame(sx * (6 - d), 2, sz * (4 + d), "e" if sx > 0 else "w"), 1, 3, hood=None)
    for a in range(8):
        t = math.tau * (a + .5) / 8; Frame(0, 1, 0).oct(8 + math.cos(t) * 126, 8 + math.sin(t) * 126, 5, 0, 92, Q); Frame(0, 1, 0).oct(8 + math.cos(t) * 126, 8 + math.sin(t) * 126, 6.4, 86, 90, "gold")
    bell_ = lambda d: .5 * d if d < 0 else 2.6 * d if d < 1.7 else 4.42 + (d - 1.7) * .62
    lan = {(x, z) for x in range(-3, 4) for z in range(-3, 4) if T(x, z) <= 2.3}
    smooth(7, "green", oct_sub(0, 0, 7.6, bell_, 1), hole=lan)
    for x, z in lan:
        for y in range(13, 17): put(x, y, z, W if T(x, z) > 1.4 else AIR)
        for y in range(7, 13): put(x, y, z, AIR)
    for g in (Frame(-1, 14, 2), Frame(2, 14, 1, "e"), Frame(1, 14, -2, "n"), Frame(-2, 14, -1, "w")): arch(g, 3, 2, SM, "glass", trim=None)
    smooth(17, "green", oct_sub(0, 0, 2.6, lambda d: 1.7 * d if d > 0 else .4 * d, 1), t=.3); finial(Frame(0, 21, 0), 1.2)
    sign(Frame(-3, 5, 7), 112, "INVESTÍCIE", 1, -5, z=21); fill(-1, 0, 9, 1, 0, 9, "polished_andesite_slab[type=bottom]")
    exchange_wall(-5, 0); desks(-2, -2, 1, "FONDY", npcs=2); stairs(5, 1, 3, "n", 6)
    r = Room(-5, -1, 4, 5, 1, 5, "Pavilón s tabuľou kurzov"); r.keep |= {(5, z) for z in range(-4, 5)}; waiting(r); r.put(lambda f: plant(f, 4), 1, 1, n=4, back=False); lounge(r); r.rug(2)
    u = Room(-4, -4, 4, 4, 7, 4, "Salónik s výhľadom"); lounge(u); u.centre(3, 3, lambda g: panel(g.at(1, 0, 1), "contract_table", 3, 1)); u.centre(1, 1, telescope)
    street(-2, 10, 2, 16)
    @both
    def gd(): hedge(4, 10, 10, 10); hedge(10, 4, 10, 9); hedge(10, -9, 10, -4); bed(4, 12, 9, 14); lamp_post(3, 0, 13); cypress(12, 0, 6); tree(15, -8)
    outside("ext", "Zo záhrady", 21, 20, 28, .2)
    outside("ext2", "Vchod", 11, 15, -20, .02, at=(0, 5, 7))
    peek(r, "in1", "Tabuľa kurzov"); peek(u, "in2")


@podnik("Investičná spoločnosť", 2, "Terasový dom", "19 × 17", [], "Červený pieskovec, svetlý pieskovec a kremeň v troch stupňoch, na každom záhrada. Kancelárie sa otvárajú na terasy, strechy sú rovné.")
def investicna10():
    theme("petrol", ("sand", "sand_shade")); LAMP[0] = "basket"
    style(door='dark_oak', sill='dark_oak', trim='smooth_sandstone', lintel=None, glass='light_gray_stained_glass_pane', roof='waxed_oxidized_cut_copper')
    W, SM = lambda x, y, z: "smooth_red_sandstone" if y < 7 else "smooth_sandstone" if y < 12 else "smooth_quartz", "minecraft:block/packed_mud"
    B = ((-9, -8, 9, 8, (5,), 1), (-7, -8, 7, 3, (4,), 7), (-4, -8, 4, -1, (4,), 12))
    for i, (x0, z0, x1, z1, hs, y) in enumerate(B):
        _, top = levels(x0, z0, x1, z1, hs, W, checker("smooth_quartz", "polished_tuff"), "spruce_planks", base="polished_tuff", y=y, plaster="cream")
        fill(x0 + 1, top - 1, z0 + 1, x1 - 1, top - 1, z1 - 1, "smooth_quartz" if i == 2 else lambda x, yy, z, i=i: "spruce_planks" if B[i + 1][0] < x < B[i + 1][2] and z < B[i + 1][3] else "smooth_quartz")
        for k, (g, L) in faces(x0, z0, x1, z1, 0).items():
            g.box(-3, top * 16 - 8, 14, L * 16 + 3, top * 16 + 3, 20, Q); g.box(-2, top * 16 - 11, 14, L * 16 + 2, top * 16 - 8, 18, "petrol")
            for a in range(8, L * 16 - 4, 24): g.box(a - 3, top * 16 - 18, 15, a + 3, top * 16 - 12, 24, DOK)
            if not (k == "n"): railing(g.at(0, top, 0), L * 16, z0=8)
    fs = [faces(*b[:4], 0) for b in B]
    s, e, n, w = (fs[0][k][0] for k in "senw")
    arch(s.at(8, 1, 0), 3, 4, SM, "door", trim="sand"); [arch(s.at(i, 1, 0), 3, 4, SM, "glass", trim="sand", sill=6) for i in (1, 5, 11, 15)]
    for g in (e, w): [arch(g.at(i, 1, 0), 3, 4, SM, "glass", trim="sand", sill=6) for i in (2, 7, 12)]
    rows(n, 2, (3, 8, 13), lambda h: window(h, 3, 2, hood=None))
    s1, e1, n1, w1 = (fs[1][k][0] for k in "senw")
    arch(s1.at(6, 7, 0), 3, 3, SM, "door", trim="sand"); [window(s1.at(i, 8, 0), 2, 2, hood=None) for i in (2, 11)]
    for g in (e1, w1): rows(g, 8, (2, 7), lambda h: window(h, 3, 2, hood=None))
    rows(n1, 8, (3, 9), lambda h: window(h, 3, 2, hood=None))
    s2, e2, n2, w2 = (fs[2][k][0] for k in "senw")
    arch(s2.at(3, 12, 0), 3, 3, SM, "door", trim="sand")
    for g in (e2, w2): window(g.at(3, 13, 0), 2, 2, hood=None)
    window(n2.at(3, 13, 0), 3, 2, hood=None)
    # markízy a záhrady na terasách
    sign(s.at(6, 5, 0), 112, "INVESTÍCIE", 1, 3, z=21)
    @both
    def gardens():
        for x, y, z in ((8, 7, 6), (8, 7, 0), (6, 12, 2), (4, 7, 6)): plant(Frame(x if x < 8 else 7, y, z), 5, 1.2)
        for x in range(3, 7): put(x, 7, 7, "flowering_azalea_leaves[persistent=true]")
    for x in (-5, 5): bench(Frame(x, 7, 5), 2)
    for g, y in ((s1.at(5, 0, 0), 10),): awning(g.at(0, y, 1), 80, a="petrol", b="white")
    stairs(3, 1, -6, "w", 6); stairs(-2, 7, -7, "e", 5)
    desks(-3, -8, -5, "FONDY", npcs=2); desks(-3, 5, 8, "AKCIE", npcs=2)
    r = Room(-8, -2, 8, 7, 1, 5, "Sála klientov"); exchange = r.put(lambda f: price_board(f.at(0, 1, 0), 5, 3, "KURZY", 3), 5, 4, sides="ew", mid=True, front=0); panel(Frame(-4, 1, 3), "contract_table", 3, 1); panel(Frame(4, 1, 3), "contract_table", 3, 1); lounge(r); r.put(lambda f: bench(f, 2), 2, 1, n=3); r.put(lambda f: plant(f, 5), 1, 1, n=4); r.rug(2)
    k = Room(-8, -7, 8, -4, 1, 5, "Zázemie"); archive(k); fill_rest(k, 2)
    partition(-6, -2, 6, -2, 7, 4, ((-3, -2), (4, -2)), "stripped_spruce_wood"); partition(-2, -1, -2, 2, 7, 4, ((-2, 1),), "stripped_spruce_wood"); partition(2, -1, 2, 2, 7, 4, ((2, 1),), "stripped_spruce_wood")
    a = Room(-6, -1, -3, 2, 7, 4, "Poradca"); office(a); fill_rest(a, 1)
    b = Room(3, -1, 6, 2, 7, 4, "Účtovník"); office(b); fill_rest(b, 1)
    c = Room(-6, -7, 6, -3, 7, 4, "Maklérska izba"); broker(c); fill_rest(c, 2)
    d = Room(-3, -7, 3, -2, 12, 4, "Riaditeľ na streche"); office(d, True); fill_rest(d, 2)
    street(-13, 9, 13, 16); both(lambda: (lamp_post(5, 0, 13), bed(10, 3, 12, 8), cypress(12, -2, 6), cypress(12, -7, 6))); tree(17, 4); tree(-17, -5)
    outside("ext", "Celý dom", 20, 24, 32, .3)
    outside("ext2", "Vchod a prvá terasa", 12, 19, -24, .1, at=(0, 6, 7))
    peek(r, "in1", "Sála klientov"); peek(c, "in2"); peek(d, "in3")
