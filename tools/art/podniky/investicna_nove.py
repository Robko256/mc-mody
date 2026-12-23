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
    X, Z = 3, 6
    W = "smooth_quartz"
    ys, top = levels(-X, -Z, X, Z, (4, 3, 3), W, checker("polished_blackstone", "smooth_quartz"), base="polished_blackstone_bricks", plaster="white")
    q = sub(-X, -Z, X, Z, "z", 1.9, 1, 0, None, 1)
    smooth(top, "slate", q)
    for g in (Frame(-X, top, Z), Frame(X, top, -Z, "n")): gable_end(g, 7, q, top, "smooth_quartz"); window(g.at(3, 1, 0), 1, 3, hood=None)
    fs = faces(-X, -Z, X, Z, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    office_window(s.at(1, 1, 0), 1, 3); office_window(s.at(5, 1, 0), 1, 3); door(s.at(3, 1, 0), 3, 1)
    fill(-1, 1, Z, -1, 3, Z, W); fill(1, 1, Z, 1, 3, Z, W)
    for y, h in ((6, 3), (10, 3)): office_window(s.at(1, y, 0), 5, h); s.box(8, y * 16 - 14, 15, 104, y * 16 - 2, 18, "petrol"); s.box(8, y * 16 - 3, 15, 104, y * 16 - 1, 19, "gold")
    for x in (0, 6): pier(s.at(x, 1, 0), 12, 8, 4, base=True)
    s.box(-3, top * 16 - 6, 12, 115, top * 16, 21, Q); sign(s.at(1, 4, 0), 80, "INVESTÍCIE", 1, 12, z=19)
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


@podnik("Investičná spoločnosť", 1, "Kupecký dom s kladkou", "9 × 13", [], "Biely dom so zeleným štítom, v každom poschodí nákladné dvere a hore kladka so sudom. Pre investície do tovaru a lodí.")
def investicna7():
    theme("petrol", ("sand", "sand_shade")); LAMP[0] = "lantern"
    X, Z = 4, 6
    W = lambda x, y, z: "bricks" if y < 5 else "white_terracotta"
    ys, top = levels(-X, -Z, X, Z, (4, 4), W, checker("polished_andesite", "polished_granite"), plaster="cream")
    q = sub(-X, -Z, X, Z, "z", 1.7, 1, 0, None, 1)
    smooth(top, "green", q)
    for g in (Frame(-X, top, Z), Frame(X, top, -Z, "n")): gable_end(g, 9, q, top, "white_terracotta"); gable_frame(g, q, top, 9, (16, 44, 100, 128), (56,))
    fs = faces(-X, -Z, X, Z, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    G = Frame(-X, top, Z)
    # nákladné dvere: poschodie a podkrovie, trám s kladkou
    window(s.at(3, 6, 0), 3, 3, hood=None); window(G.at(4, 1, 0), 1, 2, hood=None)
    for g, h in ((s.at(3, 6, 0), 48),):
        for a in (-9, 48): g.box(a, -1, 16, a + 9, h + 1, 18, "petrol"); g.box(a, 8, 18, a + 9, 10, 18.6, "iron_dark"); g.box(a, 38, 18, a + 9, 40, 18.6, "iron_dark")
        g.box(-10, -4, 16, 58, -1, 22, DOK)
    G.box(66, 78, -4, 78, 88, 46, DOK); G.box(68, 70, 34, 76, 78, 42, "iron_dark"); G.box(71, -46, 37, 73, 70, 39, SPR)
    G.oct(72, 38, 7, -64, -48, SPR); G.oct(72, 38, 7.6, -61, -59, "iron_dark"); G.oct(72, 38, 7.6, -53, -51, "iron_dark")
    for i in (1, 7): window(s.at(i, 7, 0), 1, 2, hood=None)
    door(s.at(4, 1, 0), 3, 1, False); window(s.at(1, 2, 0), 2, 2); window(s.at(6, 2, 0), 2, 2)
    sign(s.at(1, 4, 0), 112, "INVESTÍCIE", 1, 9, z=19)
    for y in (2, 7): [rows(g, y, (1, 9) if y == 7 and g is w else (2, 6, 9), lambda h: window(h, 2, 2, hood=None)) for g in (e, w)]; rows(n, y, (3,), lambda h: window(h, 3, 2, hood=None))
    desks(-2, -3, 0, "TOVAR"); stairs(3, 1, 1, "n", 5); stairs(3, 6, 1, "n", 5)
    k = Room(-3, -5, 2, -3, 1, 4, "Zázemie"); archive(k)
    r = Room(-3, -1, 3, 5, 1, 4, "Miestnosť klientov"); panel(Frame(-1, 1, 3), "contract_table", 3, 1); waiting(r); r.rug(1)
    panel(Frame(-3, 7, 0, "e"), "exchange", 5, 3); a = Room(-3, -5, 3, 5, 6, 4, "Obchod medzi mestami"); maproom(a); lounge(a); fill_rest(a, 2)
    b = Room(-2, -5, 2, 5, top, 5, "Sklad vzoriek"); mail(b); archive(b)
    street(-9, 7, 9, 13); [Frame(-6 + i, 0, 9).put(0, 0, 0, "barrel[facing=up]") for i in (0, 1)]; Frame(-6, 1, 9).put(0, 0, 0, "barrel[facing=up]")
    lamp_post(7, 0, 11); tree(11, 0); tree(-11, -3)
    outside("ext", "Z nábrežia", 21, 16, 30, .12)
    outside("ext2", "Kladka a štít", 13, 11, -24, .05, at=(0, 9, 6))
    peek(r, "in1", "Prízemie"); peek(a, "in2"); peek(b, "in3")


@podnik("Investičná spoločnosť", 1, "Záhradný pavilón", "15 × 15", [], "Osemhranný pavilón s oknami až po zem a zelenou zvonovou strechou. Dole poradca pri tabuli kurzov, hore salónik s výhľadom.")
def investicna8():
    theme("petrol", ("white", "lime")); LAMP[0] = "ring"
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
    sign(Frame(-3, 5, 7), 112, "INVESTÍCIE", 1, 3, z=21); fill(-1, 0, 9, 1, 0, 9, "polished_andesite_slab[type=bottom]")
    exchange_wall(-5, 0); desks(-2, -2, 1, "FONDY", npcs=2); stairs(5, 1, 3, "n", 6)
    r = Room(-5, -1, 4, 5, 1, 5, "Pavilón s tabuľou kurzov"); r.keep |= {(5, z) for z in range(-4, 5)}; waiting(r); r.put(lambda f: plant(f, 4), 1, 1, n=4, back=False); lounge(r); r.rug(2)
    u = Room(-4, -4, 4, 4, 7, 4, "Salónik s výhľadom"); lounge(u); u.centre(3, 3, lambda g: panel(g.at(1, 0, 1), "contract_table", 3, 1)); u.centre(1, 1, telescope)
    street(-2, 10, 2, 16)
    @both
    def gd(): hedge(4, 10, 10, 10); hedge(10, 4, 10, 9); hedge(10, -9, 10, -4); bed(4, 12, 9, 14); lamp_post(3, 0, 13); cypress(12, 0, 6); tree(15, -8)
    outside("ext", "Zo záhrady", 21, 20, 28, .2)
    outside("ext2", "Vchod", 11, 15, -20, .02, at=(0, 5, 7))
    peek(r, "in1", "Tabuľa kurzov"); peek(u, "in2")


@podnik("Investičná spoločnosť", 2, "Dom s hvezdárňou", "15 × 15", [], "Tmavý kamenný dom s medenou kupolou a ďalekohľadom, z ktorého analytici „čítajú trhy“. Terasa okolo kupoly je prístupná.")
def investicna9():
    theme("petrol", ("lime", "lime_shade")); LAMP[0] = "globe"
    X = 7
    W, SM = "polished_tuff", "minecraft:block/polished_tuff"
    ys, top = levels(-X, -X, X, X, (5, 4), W, checker("dark_prismarine", "smooth_quartz"), base="deepslate_bricks", plaster="cream")
    fs = faces(-X, -X, X, X, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    for g, L in fs.values():
        for i in (0, 14): pier(g.at(i, 1, 0), 10, 11, 4)
        balustrade(g.at(0, top, 0), L * 16)
    band(fs, 6 * 16 + 4, 8, gold=True); band(fs, top * 16 - 6, 12, 1.1, gold=True, dent=True)
    arch(s.at(6, 1, 0), 3, 5, SM, "door", trim="lime")
    for i in (2, 10): arch(s.at(i, 1, 0), 3, 4, SM, "glass", sill=8); 
    for i in (2, 6, 10):
        arch(s.at(i, 7, 0), 3, 3, SM, "glass", trim="lime")
        for g in (e, w, n): arch(g.at(i, 7, 0), 3, 3, SM, "glass", trim="lime"); arch(g.at(i, 1, 0), 3, 4, SM, "glass", sill=8)
    sign(s.at(3, 6, 0), 144, "INVESTÍCIE", 1, 5, z=19)
    # bubon a kupola
    fill(-6, top - 1, -6, 6, top - 1, 6, "polished_andesite")
    I = tower8(0, 0, 5.3, top, top + 4, W, plaster="cream")
    for g in (Frame(-1, top, 5), Frame(5, top, 1, "e"), Frame(1, top, -5, "n"), Frame(-5, top, -1, "w")): arch(g, 3, 4, SM, "door" if g.f == "s" else "glass", trim="lime")
    dome_ = lambda d: .6 * d if d < 0 else math.sqrt(max(0, 5.6 ** 2 - max(0, 5.6 - d) ** 2)) * 1.05
    slit = {(0, z) for z in range(0, 6)}
    smooth(top + 4, "copper", oct_sub(0, 0, 5.6, dome_, 1), hole=slit)
    smooth(top + 4, "glass", oct_sub(0, 0, 5.6, lambda d: dome_(d) - .15, 0), hole={(x, z) for x in range(-7, 8) for z in range(-7, 8)} - slit, t=.15)
    cy = top + 1
    telescope(Frame(0, top, 0)); P = Frame(0, top, 0)                     # veľký ďalekohľad mieriaci cez štrbinu
    P.oct(8, 8, 9, 0, 6, "iron_dark"); P.oct(8, 8, 5, 6, 26, "gold_dark"); P.box(3, 22, -26, 13, 32, 40, "gold", 0, ("x", -22.5, (8, 27, 8))); P.box(1.5, 20.5, 40, 14.5, 33.5, 46, "iron_dark", 0, ("x", -22.5, (8, 27, 8)))
    finial(Frame(0, top + 10, 0), 1); both(lambda: (light(2, top + 1, 2, 14), light(2, top + 1, -2, 14)))
    stairs(5, 1, -6, "w", 6); stairs(-2, 7, -4, "e", 5)
    desks(-2, -5, -2, "FONDY"); desks(-2, 2, 5, "AKCIE")
    r = Room(-6, -1, 6, 6, 1, 5, "Sála klientov"); r.put(lambda f: price_board(f.at(0, 1, 0), 5, 3, "KURZY", 5), 5, 4, sides="we", mid=True, front=0) ; r.put(lambda f: bench(f, 2), 2, 1, n=4); panel(Frame(0, 1, 3), "contract_table", 3, 1); r.rug(1); fill_rest(r, 2)
    k = Room(-6, -6, 6, -3, 1, 5, "Zázemie"); archive(k)
    partition(-6, 0, 6, 0, 7, 4, ((-3, 0), (3, 0)), "stripped_dark_oak_wood"); partition(0, 1, 0, 6, 7, 4, (), "stripped_dark_oak_wood")
    a = Room(-6, 1, -1, 6, 7, 4, "Analytici"); office(a); fill_rest(a, 2)
    b = Room(1, 1, 6, 6, 7, 4, "Riaditeľ"); office(b, True); fill_rest(b, 2)
    c = Room(-6, -6, 6, -1, 7, 4, "Maklérska sála"); broker(c); fill_rest(c, 2)
    d = Room(-3, -3, 3, 3, top, 5, "Hvezdáreň"); d.put(globe, 1, 1, back=False); d.put(lambda f: ledger_shelf(f, 1, 2, 3), 1, 2, n=2)
    street(-11, 8, 11, 15); both(lambda: (lamp_post(5, 0, 12), bed(9, 9, 11, 12), cypress(10, 4, 6), cypress(10, -4, 6))); tree(16, -7); tree(-15, 3)
    outside("ext", "Z ulice", 24, 20, 32, .16)
    outside("top", "Kupola a terasa", 13, 17, -28, .35, at=(0, top + 3, 0))
    peek(r, "in1", "Sála klientov"); peek(c, "in2"); look("in3", "Hvezdáreň", (3.4, top + 1.9, -2.4), (-1, top + 2.2, 3), 85)


@podnik("Investičná spoločnosť", 2, "Terasový dom", "19 × 17", [], "Teplý hlinený dom v troch stupňoch, na každom záhrada. Kancelárie sa otvárajú na terasy, strechy sú rovné.")
def investicna10():
    theme("petrol", ("sand", "sand_shade")); LAMP[0] = "basket"
    W, SM = "packed_mud", "minecraft:block/packed_mud"
    B = ((-9, -8, 9, 8, (5,), 1), (-7, -8, 7, 3, (4,), 7), (-4, -8, 4, -1, (4,), 12))
    for i, (x0, z0, x1, z1, hs, y) in enumerate(B):
        _, top = levels(x0, z0, x1, z1, hs, W, checker("smooth_sandstone", "cut_sandstone"), "spruce_planks", base="cut_sandstone", y=y, plaster="cream")
        fill(x0 + 1, top - 1, z0 + 1, x1 - 1, top - 1, z1 - 1, "smooth_sandstone" if i == 2 else lambda x, yy, z, i=i: "spruce_planks" if B[i + 1][0] < x < B[i + 1][2] and z < B[i + 1][3] else "smooth_sandstone")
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


@podnik("Investičná spoločnosť", 3, "Sídlo so zimnou záhradou", "27 × 17", [], "Tehlové sídlo, ku ktorému prirástla sklenená zimná záhrada s kaviarňou pre klientov. Sklo je hladké, bez trčiacich rebier.")
def investicna4():
    theme("petrol", ("lime", "lime_shade")); LAMP[0] = "globe"
    x0, x1, Z = -13, 3, 7
    W = "bricks"
    ys, top = levels(x0, -Z, x1, Z, (5, 4), W, checker("smooth_quartz", "polished_blackstone"), "oak_planks", plaster="cream")
    man = lambda d: 2.4 * d if d < 1.6 else 3.84 + (d - 1.6) * .45
    smooth(top, "slate", sub(x0, -Z, x1, Z, None, 1, 1, 0, lambda d: man(d) if d > 0 else d * .5))
    fs = faces(x0, -Z, x1, Z, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    band(fs, 6 * 16 + 4, 8, gold=True); band(fs, top * 16 - 8, 10, 1.1, dent=True); quoins(fs, 10, "swn", y=16)
    arch(s.at(7, 1, 0), 3, 5, "minecraft:block/bricks", "door"); 
    for i in (1, 4, 11, 14): window(s.at(i, 2, 0), 2, 3, hood="flat"); window(s.at(i, 8, 0), 2, 2, hood="gable", box=True)
    window(s.at(7, 8, 0), 3, 2, hood="arch"); [dormer(s.at(i, top, 0)) for i in (2, 7, 12)]; [dormer(n.at(i, top, 0)) for i in (3, 11)]
    for y in (2, 8): rows(w, y, (2, 6, 11), lambda h: window(h, 2, 2 if h.y > 5 else 3, hood="flat")); rows(n, y, (2, 7, 12), lambda h: window(h, 2, 2 if h.y > 5 else 3, hood="flat"))
    rows(e, 8, (2, 6, 11), lambda h: window(h, 2, 2, hood="flat"))
    chimney(-11, -2, top + 4, top + 9, 1, 2); chimney(1, 0, top + 4, top + 9, 1, 2)
    sign(s.at(3, 6, 0), 176, "INVESTÍCIE", 1, 5, z=20)
    # zimná záhrada: sklenené steny v tenkom ráme a hladká sklenená strecha
    gx0, gx1, gz = 4, 13, 5
    fill(gx0, -1, -gz, gx1, 0, gz, "stone_bricks"); fill(gx0, 0, -gz + 1, gx1 - 1, 0, gz - 1, checker("polished_andesite", "smooth_quartz"))
    fill(gx0, 1, -gz, gx1, 5, gz, AIR)
    for g, L in ((Frame(gx0, 0, gz), 10), (Frame(gx1, 0, gz, "e"), 11), (Frame(gx1, 0, -gz, "n"), 10)):
        for i in range(L): c = g.cell(i, 0, 0); fill(c[0], 1, c[2], c[0], 5, c[2], "smooth_quartz")
        for i in range(1, L - 1, 3 if L == 11 else 4):
            if g.f == "e" and i == 4: arch(g.at(i, 1, 0), 3, 4, "minecraft:block/quartz_block_bottom", "door", trim=None)
            else: office_window(g.at(i, 1, 0), 3 if L == 11 or i + 3 < L else L - 1 - i, 5)
    cons = lambda d: .3 * d if d < 0 else 1.3 * d if d < 2 else 2.6 + (d - 2) * .7
    smooth(6, "glass", sub(gx0 - 6, -gz, gx1, gz, None, 1, 0, 0, cons), hole={(x, z) for x in range(-3, 4) for z in range(-6, 7)}, t=.2)
    fill(3, 1, -1, 3, 3, 1, AIR); arch(Frame(3, 1, 1, "e"), 3, 4, "minecraft:block/bricks", "door")
    for x, z in ((5, -4), (8, -4), (12, -4), (12, 4), (5, 4), (8, 4)): put(x, 1, z, "flowering_azalea_leaves[persistent=true]")
    for x, z in ((6, -4), (7, -4), (11, -4)): put(x, 1, z, "azalea_leaves[persistent=true]")
    zz = Frame(9, 1, 0); cyl(9, 0, 1, 0, 9, 22, Q, 17); cyl(9, 0, 1, 0, 6, 17, "sea"); zz.oct(8, 8, 3, 0, 18, Q); zz.oct(8, 8, 8, 18, 20, Q); zz.oct(8, 8, 4, 20, 26, "gold")
    for x, z in ((6, 2), (11, 2), (6, -2), (11, -2)): round_table(Frame(x, 1, z), 9, "lamp" if x > 8 else "papers"); armchair(Frame(x + 1, 1, z, "w")) if x == 6 else armchair(Frame(x + 1, 1, z, "w")); 
    # dom
    stairs(-1, 1, -6, "w", 6); stairs(-1, 7, -6, "w", 5)
    partition(-9, 0 - 6, -9, 6, 1, 5, ((-9, 3),), "stripped_dark_oak_wood"); desks(-2, -4, -1, "FONDY", npcs=2)
    r = Room(-8, -1, 2, 6, 1, 5, "Sála klientov", "contract_table"); r.put(lambda f: price_board(f.at(0, 1, 0), 5, 3, "KURZY", 5), 5, 4, sides="w", front=0); waiting(r); r.rug(1); fill_rest(r, 2)
    k = Room(-12, -6, -10, 6, 1, 5, "Zmluvy a trezor"); vault(k); fill_rest(k, 2)
    partition(-6, -4, -6, 6, 7, 4, ((-6, -3),), "stripped_dark_oak_wood"); partition(-5, -4, 2, -4, 7, 4, ((-4, -4), (1, -4)), "stripped_dark_oak_wood")
    a = Room(-12, -4, -7, 6, 7, 4, "Riaditeľ"); office(a, True); fill_rest(a, 2)
    b = Room(-5, -3, 2, 6, 7, 4, "Maklérska sála"); broker(b); fill_rest(b, 2)
    c = Room(-11, -5, 1, 0, top, 5, "Archív v podkroví"); archive(c); fill_rest(c, 1)
    d = Room(-11, 1, 1, 5, top, 5, "Analytici v podkroví"); office(d)
    g_ = Room(4, -4, 12, 4, 1, 5, "Zimná záhrada")
    street(-17, 8, 17, 15); both(lambda: (lamp_post(6, 0, 12), tree(20, -4))); bed(5, 7, 12, 8); hedge(15, -5, 15, 6); cypress(-16, 4, 6); cypress(-16, -4, 6)
    outside("ext", "Zo záhrady", 21, 30, 30, .2)
    outside("ext2", "Zimná záhrada", 11, 16, 38, .16, at=(8, 4.4, 1))
    look("in1", "V zimnej záhrade", (4.6, 3.2, 3.6), (11, 1.8, -2), 88); peek(r, "in2"); peek(b, "in3")
