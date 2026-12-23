"""Moderné stavby pre všetky tri podniky: jednoduché prekrývajúce sa kvádre, veľké sklo, rovné strechy, dva materiály a jeden akcent."""
from interier import *
from banka_nove import hall
from poistovna_nove import desk_hall
from investicna_nove import desks, exchange_wall

LEAF = "azalea_leaves[persistent=true]"
BLOOM = "flowering_azalea_leaves[persistent=true]"


def green(x, y, z): return (LEAF, BLOOM, LEAF, "moss_block")[hsh(x, y, z) % 4]


def glazing(f, i0, i1, h, every=3, mull=None, base=None):
    """Presklená stena od i0 po i1 vysoká h, medzi tabuľami stĺpiky `mull` každých `every` blokov."""
    for i in range(i0, i1 + 1):
        m = mull and (i - i0) % (every + 1) == every and i < i1
        for j in range(h): f.put(i, j, 0, mull if m else base if base and j == 0 else bloky.S["glass"])


def flat(x0, z0, x1, z1, y, deck, edge, over=1, garden=None):
    """Rovná strecha: doska y, presah z polblokov rodiny `edge`, atika a voliteľná zeleň (x0, z0, x1, z1)."""
    fill(x0, y, z0, x1, y, z1, deck)
    for k, (f, L) in faces(x0, z0, x1, z1, y).items():
        for q in range(1, over + 1):
            for i in range(-q, L + q): bloky._hang(f, i, 0, q, slab(edge, True))
        for i in range(L): f.put(i, 1, 0, slab(edge))
    if garden:
        a, b, c, d = garden
        fill(a, y + 1, b, c, y + 1, d, green)
    else: skylights(x0 + 2, z0 + 2, x1 - 2, z1 - 2, y + 1)


def skylights(x0, z0, x1, z1, y):
    """Solárne panely na streche (denné senzory) v dvoch radoch."""
    for z in range(z0, z1 + 1, 3):
        for x in range(x0, x1 + 1):
            if (x - x0) % 4 != 3: put(x, y, z, "daylight_detector[inverted=false,power=0]")


def fins(f, idx, y0, y1, mat, k=1):
    """Zvislé lamely pred fasádou."""
    for i in idx:
        for j in range(y0, y1): bloky._hang(f, i, j, k, mat)


def paving(x0, z0, x1, z1):
    fill(x0, -1, z0, x1, -1, z1, lambda x, y, z: "polished_andesite" if (x + z) % 5 else "smooth_stone"); 


@podnik("Komerčná banka", 1, "Sklená pobočka", "15 × 12", [], "Biely kváder poschodia presahuje nad preskleným prízemím, akcentom sú medené lamely. Na streche zeleň a solárne panely.")
def banka3():
    theme("green", ("white", "lime")); LAMP[0] = "globe"
    style(door="waxed_copper", sill=None, trim="smooth_quartz", lintel=None, glass="light_gray_stained_glass_pane", spandrel=None)
    ys, _ = levels(-6, -5, 5, 4, (4,), "polished_deepslate", checker("smooth_quartz", "light_gray_concrete"), "pale_oak_planks", base="polished_deepslate")
    room(-7, -5, 7, 6, 5, 10, "white_concrete"); fill(-6, 5, -4, 6, 5, 5, "pale_oak_planks"); fill(-7, 5, 5, 7, 5, 6, "smooth_quartz")
    fill(-7, 1, 5, -7, 4, 6, "white_concrete"); fill(6, 0, -5, 7, 0, 6, "polished_deepslate"); fill(7, 1, -5, 7, 4, 6, "white_concrete")
    fill(-7, 0, 5, 7, 0, 6, "polished_andesite"); fill(-7, 0, -5, -7, 0, 6, "polished_deepslate")
    s = Frame(-6, 1, 4); glazing(s, 1, 10, 4, 4, "waxed_cut_copper"); door(s.at(7, 0, 0), 4, 2, False); atm(s.at(2, 0, 0)); atm(s.at(4, 0, 0)); [s.put(i, j, 0, "waxed_cut_copper") for i in (2, 4) for j in (3,)]
    e = Frame(5, 1, 4, "e"); w = Frame(-6, 1, -5, "w")
    glazing(e, 1, 6, 4, 9); glazing(w, 3, 8, 4, 9)
    # poschodie: pásové okno, lamely, zapustený balkón
    S = Frame(-7, 6, 6); glazing(S, 1, 9, 4, 4, "smooth_quartz"); fins(S, range(10, 14), -1, 5, "waxed_oxidized_cut_copper", 0)
    fins(S, (10, 12), 0, 5, "waxed_oxidized_copper_grate", 1)
    glazing(Frame(7, 6, 6, "e"), 2, 5, 4, 9); glazing(Frame(-7, 6, -5, "w"), 6, 9, 4, 9); rows(Frame(7, 0, -5, "n"), 7, (2, 6, 10), lambda g: office_window(g, 3, 2))
    flat(-7, -5, 7, 6, 10, "smooth_quartz", "smooth_quartz", 1, (-5, 2, 1, 4)); skylights(-5, -3, 5, 0, 11)
    sign(S.at(1, -1, 0), 72, "BANKA", 1, 2, z=16.2); emblem(S.at(11, 0, 1), 26, 16, 40, "coin", 16)
    for x in (-4, 0, 4): put(x, 4, 5, "waxed_copper_bulb[lit=true,powered=false]"); light(x, 3, 5, 15)
    hall(-1, -5, 1, signs=("PREPÁŽKA",), branch=-2); npc(-3.5, 1, -1.8, 0); npc(.5, 1, -1.8, 0, "cartographer"); stairs(4, 1, -4, "w", 5)
    k = Room(-5, -4, -1, -2, 1, 4, "Trezor"); k.keep |= {(x, -3) for x in range(-5, 0)}; vault(k)
    r = Room(-5, 0, 4, 3, 1, 4, "Sála klientov"); waiting(r); r.rug(1); fill_rest(r, 1)
    partition(1, -2, 1, 5, 6, 4, ((1, 0),), "stripped_pale_oak_wood")
    a = Room(-6, -4, 0, 5, 6, 4, "Úvery"); office(a); fill_rest(a, 2)
    b = Room(2, -2, 6, 5, 6, 4, "Vedúci pobočky"); office(b, True); fill_rest(b, 2)
    fill(-3, 0, 7, 3, 0, 7, "polished_andesite_slab[type=bottom]"); paving(-10, 7, 10, 13)
    for x in (-9, 9): lamp_post(x, 0, 11)
    bed(-10, 7, -8, 8); hedge(9, -5, 9, 5); tree(13, 1); tree(-13, -3)
    outside("ext", "Z ulice", 15, 20, 33, .2)
    outside("ext2", "Vchod a bankomaty", 11, 15, -22, .02, at=(0, 5, 6))
    peek(r, "in1", "Sála klientov"); peek(a, "in2"); peek(b, "in3")


@podnik("Komerčná banka", 1, "Medený pavilón", "17 × 13", [], "Prízemná pobočka zo skla a tufu pod veľkou vznášajúcou sa medenou strechou. Najlacnejšia a najrýchlejšia na obsluhu, bez schodov.")
def banka6():
    theme("green", ("lime", "lime_shade")); LAMP[0] = "ring"
    style(door="waxed_oxidized_copper", sill=None, trim="polished_tuff", lintel=None, glass="glass_pane")
    X, Z = 7, 5
    fill(-X, -1, -Z, X, 0, Z, "polished_tuff"); fill(-6, 0, -4, 6, 0, 4, checker("smooth_quartz", "polished_tuff"))
    room(-X, -Z, X, Z, 1, 5, "polished_tuff")
    fs = faces(-X, -Z, X, Z, 1); s, e, n, w = (fs[k][0] for k in "senw")
    glazing(s, 1, 13, 5, 3, "stripped_pale_oak_log[axis=y]"); door(s.at(6, 0, 0), 5, 3, False)
    for g in (e, w): glazing(g, 1, 9, 5, 4, "stripped_pale_oak_log[axis=y]", "polished_tuff")
    rows(n, 4, (2, 6, 10), lambda g: office_window(g, 3, 2, spandrel=False))
    atm(s.at(2, 0, 0)); atm(s.at(12, 0, 0)); atm(s.at(10, 0, 0)); fill(-5, 4, Z, -5, 5, Z, "waxed_oxidized_cut_copper")
    # strecha: nízky ihlan s hlbokým presahom na stĺpoch, uprostred svetlík
    sk = {(x, z) for x in range(-2, 3) for z in (-1, 0, 1)}
    smooth(6, (("waxed_cut_copper", 0), ("waxed_exposed_cut_copper", .35), ("waxed_weathered_cut_copper", .65)), sub(-X, -Z, X, Z, None, .5, 2, 0, lambda d: .5 * max(d, 0)), hole=sk)
    fill(-2, 9, -1, 2, 9, 1, "light_blue_stained_glass"); [put(x, 8, z, "waxed_cut_copper") for x in range(-3, 4) for z in (-2, 2)]; [put(x, 8, z, "waxed_cut_copper") for x in (-3, 3) for z in (-1, 0, 1)]
    for x in (-8, -3, 3, 8): fill(x, 0, 7, x, 5, 7, "stripped_pale_oak_log[axis=y]")
    fill(-8, -1, 6, 8, -1, 7, "polished_tuff"); fill(-8, 0, 6, 8, 0, 7, "polished_tuff_slab[type=bottom]"); [put(x, 0, 7, "polished_tuff") for x in (-8, -3, 3, 8)]
    sign(Frame(-2, 5, 7), 80, "BANKA", 1, 2, z=16.2); emblem(Frame(-7, 2, -5, "n"), 24, 8, 30, "coin")
    # vnútro
    hall(0, -6, 0, signs=("VKLADY", "KARTY"), branch=-3); npc(-4.5, 1, -.8, 0); npc(-1.4, 1, -.8, 0, "cartographer"); fill(1, 1, 0, 1, 5, 0, AIR)
    partition(2, -4, 2, 4, 1, 5, ((2, 2),), "stripped_pale_oak_wood"); partition(-6, -2, 1, -2, 1, 5, ((-5, -2), (0, -2)), "stripped_pale_oak_wood")
    r = Room(-6, 1, 1, 4, 1, 5, "Sála klientov"); r.keep |= {(1, 1), (1, 2)}; waiting(r); r.rug(1); fill_rest(r, 1)
    a = Room(3, -4, 6, 4, 1, 5, "Vedúci a úvery"); office(a); fill_rest(a, 2)
    v = Room(-6, -4, 1, -3, 1, 5, "Trezor"); v.keep |= {(x, -3) for x in range(-5, 1)}; vault(v); fill_rest(v, 1)
    paving(-10, 8, 10, 14)
    for x in (-10, 10): lamp_post(x, 0, 12)
    hedge(-10, -5, -10, 5); hedge(10, -5, 10, 5); tree(14, 2); tree(-14, -3)
    outside("ext", "Z ulice", 12, 22, 30, .26)
    outside("ext2", "Pod strechou", 8, 15, -24, .02, at=(0, 3.6, 7))
    peek(r, "in1", "Sála klientov"); peek(a, "in2"); peek(v, "in3")


@podnik("Komerčná banka", 3, "Banka s átriom", "19 × 17", [], "Štyri podlažia okolo presklenej dvorany so stromom, na streche záhrada pre zamestnancov. Výťah spája všetky poschodia.")
def banka9():
    theme("green", ("white", "lime")); LAMP[0] = "globe"
    style(door="dark_oak", sill=None, trim="smooth_quartz", lintel=None, glass="green_stained_glass_pane", spandrel=None)
    X, Z = 9, 8
    wall = lambda x, y, z: "dark_oak_planks" if y < 6 else "white_concrete"
    ys, top = levels(-X, -Z, X, Z, (5, 4, 4, 4), wall, checker("smooth_quartz", "green_terracotta"), "pale_oak_planks", base="polished_blackstone")
    fs = faces(-X, -Z, X, Z, 0); s, e, n, w = (fs[k][0] for k in "senw")
    A = (-3, -2, 3, 3)                                          # dvorana cez všetky poschodia
    for y in ys[1:]: fill(A[0], y - 1, A[1], A[2], y - 1, A[3], AIR); ring_ = faces(A[0] - 1, A[1] - 1, A[2] + 1, A[3] + 1, y - 1)
    fill(-X + 1, top - 1, -Z + 1, X - 1, top - 1, Z - 1, "smooth_quartz"); fill(A[0], top - 1, A[1], A[2], top - 1, A[3], "light_gray_stained_glass")
    # fasáda: predsadený sklený rám uprostred, pásové okná, zvislé drevené lamely
    glazing(s.at(0, 1, 0), 1, 17, 5, 3, "dark_oak_planks"); door(s.at(8, 1, 0), 5, 3, False)
    for y in ys[1:]:
        for g, L in fs.values():
            for i in range(1, L - 1, 6 if L == 19 else 5): glazing(g.at(0, y + 1, 0), i, min(i + (4 if L == 19 else 3), L - 2), 3, 9)
    for g, L in fs.values():
        fins(g, range(0, L, 6 if L == 19 else 5), 6, top, "stripped_dark_oak_log[axis=y]")
    for g in (e, w): rows(g, 2, (2, 7, 12), lambda h: office_window(h, 3, 3, spandrel=False))
    ring(fs, 6, lambda k: slab("smooth_quartz", True)); fill(-4, 6, Z + 1, 4, 6, Z + 2, "smooth_quartz_slab[type=top]")
    for x in (-3, 3): put(x, 5, Z + 1, "waxed_copper_bulb[lit=true,powered=false]")
    atm(s.at(2, 1, 0)); atm(s.at(4, 1, 0)); atm(s.at(14, 1, 0)); atm(s.at(16, 1, 0)); sign(s.at(6, 7, 0), 112, "BANKA", 1, 1, z=17)
    for k, (g, L) in faces(-X, -Z, X, Z, top).items():
        for i in range(L): g.put(i, 0, 0, "white_concrete" if i % 6 == 0 else bloky.S["glass"])
    # strešná záhrada, prístrešok výťahu a schodov
    for a in ((-8, 5, 8, 7), (-8, -4, -6, 3)): fill(a[0], top, a[1], a[2], top, a[3], lambda x, y, z: green(x, y, z))
    room(3, -7, 8, -4, top, top + 3, "white_concrete"); fill(4, top + 3, -6, 7, top + 3, -5, "smooth_quartz"); fill(2, top + 3, -8, 9, top + 3, -3, "smooth_quartz_slab[type=bottom]")
    door(Frame(5, top, -4), 2, 1, False)
    # vnútro
    for y0, n in zip(ys, (6, 5, 5, 5)): stairs(7, y0, -7, "w", n)
    lift(8, -5, (*ys, top)) if False else lift(7, -5, (*ys, top))
    for y in ys[1:]:                                           # zábradlie okolo dvorany
        for k, (g, L) in faces(A[0], A[1], A[2], A[3], y).items(): railing(Frame(*g.cell(0, 0, 1), g.f), L * 16, z0=0)
    put(0, 0, 0, "grass_block"); fill(0, 1, 0, 0, 7, 0, "pale_oak_log[axis=y]")
    for x in range(-2, 3):
        for z in range(-2, 3):
            for y in (7, 8, 9):
                if abs(x) + abs(z) + (y - 7) < 4 and (x, y, z) not in blocks or (x, y, z) in blocks and blocks[(x, y, z)] == AIR and abs(x) + abs(z) + (y - 7) < 4: put(x, y, z, "pale_oak_leaves[persistent=true]")
    for a, b in ((-1, 0), (1, 0), (0, -1), (0, 1)): put(a, 1, b, LEAF)
    hall(-3, -8, -4, signs=("VKLADY",), branch=-6); hall(-3, -2, 2, signs=("KARTY",), branch=0); [npc(x, 1, -3.8, 0) for x in (-6.5, -1.5, 1.5)]; fill(-3, 1, -3, -3, 1, -3, AIR)
    r = Room(-8, -2, 8, 7, 1, 5, "Dvorana"); r.keep |= {(x, z) for x in range(-1, 2) for z in range(-1, 2)}; r.put(lambda f: bench(f, 2), 2, 1, n=4); r.put(lambda f: plant(f, 5), 1, 1, n=4); [r.centre(1, 1, lambda g: round_table(g, 9), dx=k) for k in (-6, 6)]; r.rug(1); fill_rest(r, 2)
    v = Room(-8, -7, 2, -5, 1, 5, "Trezor"); vault(v); fill_rest(v, 2)
    got = {}
    for y, l, rr, b in zip(ys[1:], ((office, "Úvery pre ľudí"), (archive, "Archív zmlúv"), (lambda q: office(q, True), "Riaditeľ")), ((office, "Úvery pre firmy"), (kitchen, "Kuchynka"), (board, "Zasadačka")), ((waiting, "Čakáreň"), (mail, "Podateľňa"), (lounge, "Salónik"))):
        partition(-5, -2, -5, 7, y, 4, ((-5, 0), (-5, 5)), "glass"); partition(5, -2, 5, 7, y, 4, ((5, 0), (5, 5)), "glass"); partition(-5, -4, 2, -4, y, 4, ((-3, -4), (1, -4)), "glass"); partition(-8, -2, -6, -2, y, 4, ((-7, -2),), "glass"); partition(6, -2, 8, -2, y, 4, ((7, -2),), "glass")
        for (fn, nm), q in ((l, (-8, -1, -6, 7)), (rr, (6, -1, 8, 7)), (b, (-8, -7, 1, -5))): q = Room(*q, y, 4, nm); fn(q); fill_rest(q, 2); got[nm] = q
    t = Room(-5, -7, 1, 4, top, 3, "Strešná záhrada")
    t = Frame(0, top, 0); [bench(Frame(x, top, 4, "n"), 2) for x in (-1, 3)]; round_table(Frame(0, top, -5), 9)
    ROOMS.pop()
    paving(-13, 9, 13, 16)
    both(lambda: (lamp_post(6, 0, 13), bed(9, 12, 12, 14), hedge(11, -8, 11, 7))); tree(16, 3); tree(-16, -3)
    outside("ext", "Z námestia", 27, 26, 32, .16)
    outside("ext2", "Vchod", 13, 20, -24, .02, at=(0, 6, 8))
    outside("top", "Strešná záhrada", 9, 22, 30, .75, at=(0, top, 0))
    look("in1", "Dvorana", (-7.4, 3.4, 7.4), (2, 4.6, -2), 92); peek(got["Riaditeľ"], "in2"); look("in3", "Dvorana z poschodia", (4.4, ys[2] + 2.6, 4.6), (-3, ys[1] - 1, -2), 90)


@podnik("Poisťovňa", 2, "Dom pod dáždnikom", "19 × 15", [], "Jedna veľká šikmá medená strecha kryje presklenú halu aj kancelárie ako dáždnik. Pod presahom je krytá terasa.")
def poistovna3():
    theme("burg", ("white", "lime")); LAMP[0] = "globe"
    style(door="pale_oak", sill=None, trim="polished_tuff", lintel=None, glass="glass_pane", pillar=None)
    X, Z = 8, 6
    fill(-X, -1, -Z, X, 0, Z, "polished_tuff"); fill(-7, 0, -5, 7, 0, 5, checker("smooth_quartz", "polished_granite"))
    H = lambda x, z: 8.6 + (z + Z + 1) * .5                       # najnižšie vzadu, najvyššie nad ulicou
    wl = lambda x, y, z: "polished_tuff" if y < 2 else "stripped_pale_oak_wood"
    room(-X, -Z, X, Z, 1, 7, wl); fill(-7, 6, -5, 7, 6, 5, "pale_oak_planks")
    for x in range(-X, X + 1):
        for z in range(-Z, Z + 1):
            if x in (-X, X) or z in (-Z, Z):
                for y in range(7, int(H(x, z) + .5) + 1): put(x, y, z, "stripped_pale_oak_wood")
            else:
                for y in range(7, int(H(x, z) + .5)): put(x, y, z, AIR)
    reg = {(x, z) for x in range(-X - 2, X + 3) for z in range(-Z - 2, Z + 4)}
    bloky.roof(reg, H, 0, (("waxed_cut_copper", 0), ("waxed_weathered_cut_copper", .45), ("waxed_oxidized_cut_copper", .75)), "polished_deepslate")
    fs = faces(-X, -Z, X, Z, 0); s, e, n, w = (fs[k][0] for k in "senw")
    glazing(s.at(0, 1, 0), 1, 15, 5, 4, "polished_tuff"); door(s.at(7, 1, 0), 5, 3, False); glazing(s.at(0, 7, 0), 1, 15, 7, 4, "polished_tuff")
    for g in (e, w): rows(g, 2, (2, 7), lambda h: office_window(h, 4, 3, spandrel=False)); 
    glazing(e.at(0, 8, 0), 1, 5, 4, 9); glazing(w.at(0, 8, 0), 7, 11, 4, 9); rows(n, 2, (2, 7, 12), lambda h: office_window(h, 3, 2, spandrel=False))
    for x in (-9, -3, 3, 9): fill(x, -1, 8, x, int(H(x, 8)), 8, "stripped_pale_oak_log[axis=y]")
    fill(-9, -1, 7, 9, -1, 8, "polished_tuff"); fill(-8, 0, 7, 8, 0, 7, "polished_tuff_slab[type=bottom]")
    sign(s.at(3, 6, 0), 176, "POISŤOVŇA", 1, 1, z=16.2); emblem(Frame(-X, 9, -Z + 5, "w"), 30, 8, 0, "shield", 16); mod(s.at(6, 2, 1), "insurance_plaque")
    for x in (-6, 6): put(x, 6, 7, "waxed_copper_bulb[lit=true,powered=false]")
    desk_hall(-1, -7, -4, "POISTKY"); desk_hall(-1, -2, 1, "ŠKODY"); fill(-3, 1, -1, -3, 1, -1, AIR)
    partition(3, -2, 3, 5, 1, 5, ((3, 2),), "stripped_pale_oak_wood"); stairs(6, 1, -4, "w", 6)
    r = Room(-7, 0, 2, 5, 1, 5, "Presklená hala"); waiting(r); r.put(lambda f: buckets(f, 2), 2, 3); r.rug(1); fill_rest(r, 2)
    k = Room(-7, -5, 0, -2, 1, 5, "Archív zmlúv"); archive(k); fill_rest(k, 1)
    a = Room(4, -2, 7, 5, 1, 5, "Životné poistky"); office(a); fill_rest(a, 2)
    partition(-1, -3, -1, 5, 7, 3, ((-1, 0),), "stripped_pale_oak_wood")
    b = Room(-7, -3, -2, 5, 7, 3, "Mapa rizík"); maproom(b); fill_rest(b, 2)
    c = Room(0, -3, 7, 5, 7, 3, "Likvidátori škôd"); office(c); fill_rest(c, 2)
    paving(-12, 9, 12, 15); both(lambda: (lamp_post(11, 0, 13), bed(4, 9, 8, 10), hedge(11, -6, 11, 5))); tree(16, 2); tree(-16, -3)
    outside("ext", "Z ulice", 18, 24, 34, .1)
    outside("ext2", "Terasa pod strechou", 12, 18, -26, .0, at=(0, 6, 8))
    peek(r, "in1", "Presklená hala"); peek(b, "in2"); peek(c, "in3")


@podnik("Investičná spoločnosť", 3, "Smaragdový fondový dom", "15 × 15", [], "Sedem podlaží z tmavozeleného prizmarínu s bielymi rebrami a medenými svetlami. Výťah vedie z haly až na strešnú terasu.")
def investicna4():
    theme("petrol", ("lime", "lime_shade")); LAMP[0] = "globe"
    style(door="waxed_oxidized_copper", sill=None, trim="polished_blackstone", lintel=None, glass="gray_stained_glass_pane")
    X, N = 7, 6
    hs = (5,) + (4,) * N
    ys, top = levels(-X, -X, X, X, hs, "dark_prismarine", checker("polished_blackstone", "smooth_quartz"), "dark_oak_planks", base="polished_blackstone")
    fs = faces(-X, -X, X, X, 0); s, e, n, w = (fs[k][0] for k in "senw")
    for q, (g, L) in fs.items():
        for y in ys[1:]:
            for i in (1, 6, 10): glazing(g.at(0, y, 0), i, i + (3 if i != 6 else 2), 4, 9)
        for i in (0, 5, 9, 14):
            fins(g, (i,), 1, top + 1, "smooth_quartz")
            for y in ys[1:]: g.put(i, y - 1, 1, "waxed_copper_bulb[lit=true,powered=false]")
        for y in ys[1:]:
            for i in (*range(1, 5), 6, 7, 8, *range(10, 14)): g.put(i, y - 1, 0, "waxed_oxidized_cut_copper")
    glazing(s.at(0, 1, 0), 1, 13, 5, 3, "polished_blackstone"); door(s.at(6, 1, 0), 5, 3, False)
    for g in (e, w): glazing(g.at(0, 1, 0), 1, 13, 5, 3, "polished_blackstone", "dark_prismarine")
    fill(-3, 6, X + 1, 3, 6, X + 3, "waxed_oxidized_cut_copper_slab[type=top]"); [put(x, 5, X + 1, "waxed_copper_bulb[lit=true,powered=false]") for x in (-3, 3)]
    sign(Frame(-3, 6, X + 3), 112, "INVESTÍCIE", 1, 1, z=16.2); emblem(s.at(7, top - 4, 0), 34, 8, 30, "chart", 17)
    fill(-6, top - 1, -6, 6, top - 1, 6, "smooth_stone")
    for g, L in faces(-X, -X, X, X, top).values():
        for i in range(L): g.put(i, 0, 0, "dark_prismarine" if i in (0, 5, 9, 14) else bloky.S["glass"])
    room(-6, -6, 1, -3, top, top + 3, "dark_prismarine"); fill(-5, top + 3, -5, 0, top + 3, -4, "smooth_stone"); fill(-7, top + 3, -7, 2, top + 3, -2, "waxed_oxidized_cut_copper_slab[type=bottom]"); door(Frame(-1, top, -3), 2, 1, False)
    fill(3, top, -5, 5, top, 5, green); [bench(Frame(x, top, 4, "n"), 2) for x in (-3, 0)]
    for y0, h in zip(ys, hs): stairs(0, y0, -6, "w", h + 1)
    lift(-6, -4, (*ys, top)); fill(-5, top, -5, -1, top + 1, -4, AIR)
    exchange_wall(-6, 4); desks(-2, 1, 6, "FONDY", npcs=2); fill(6, 1, -2, 6, 1, -2, AIR)
    r = Room(-6, -1, 6, 6, 1, 5, "Hala s kurzami", "contract_table"); waiting(r); lounge(r); r.rug(2); fill_rest(r, 2)
    got = {}
    for y, (fn, nm) in zip(ys[1:], ((office, "Predaj fondov"), (broker, "Maklérska sála"), (office, "Analytici"), (archive, "Zmluvy"), (board, "Investičný výbor"), (lambda q: office(q, True), "Riaditeľ"))):
        partition(-6, -3, 6, -3, y, 4, ((-4, -3), (4, -3)), "glass")
        q = Room(-6, -2, 6, 6, y, 4, nm); fn(q); fill_rest(q, 3); got[nm] = q
        q = Room(2, -6, 6, -4, y, 4, nm + " – predsieň"); waiting(q)
    paving(-11, 8, 11, 15); both(lambda: (lamp_post(5, 0, 12), bed(7, 11, 10, 13), hedge(9, -7, 9, 6))); tree(14, 2); tree(-14, -4)
    outside("ext", "Celý dom", 40, 20, 32, .1)
    outside("ext2", "Vstup", 14, 17, -22, .02, at=(0, 6, 8))
    peek(r, "in1", "Hala s kurzami"); peek(got["Maklérska sála"], "in2"); peek(got["Investičný výbor"], "in3")


@podnik("Investičná spoločnosť", 1, "Mestský dom z bledého duba", "11 × 13", [], "Tri posunuté kvádre z bledého duba a bieleho betónu, v každom rohové okno a balkón so zeleňou.")
def investicna7():
    theme("petrol", ("white", "lime")); LAMP[0] = "globe"
    style(door="pale_oak", sill=None, trim="smooth_quartz", lintel=None, glass="light_gray_stained_glass_pane")
    levels(-4, -6, 4, 4, (4,), "cyan_terracotta", checker("smooth_quartz", "cyan_terracotta"), "pale_oak_planks", base="polished_deepslate")
    room(-5, -6, 5, 6, 5, 9, "stripped_pale_oak_wood"); fill(-4, 5, -5, 4, 5, 5, "pale_oak_planks")
    room(-5, -6, 4, 4, 10, 14, "white_concrete"); fill(-4, 10, -5, 3, 10, 3, "pale_oak_planks"); fill(-5, 10, 5, 5, 10, 6, "smooth_quartz"); fill(5, 10, -6, 5, 10, 4, "smooth_quartz")
    s = Frame(-4, 1, 4); glazing(s, 1, 7, 4, 9); door(s.at(5, 0, 0), 4, 1, False); fill(-5, -1, 5, 5, -1, 6, "polished_deepslate"); fill(-5, 0, 5, 5, 0, 6, "polished_deepslate_slab[type=bottom]")
    fill(-5, 0, 6, -5, 4, 6, "stripped_pale_oak_log[axis=y]"); fill(5, 0, 6, 5, 4, 6, "stripped_pale_oak_log[axis=y]")
    S = Frame(-5, 6, 6); glazing(S, 0, 6, 4, 9); glazing(Frame(-5, 6, -6, "w"), 8, 12, 4, 9); fins(S, (7, 9), 0, 4, "waxed_oxidized_copper_grate", 0)
    glazing(Frame(5, 6, 6, "e"), 3, 8, 3, 9); fill(5, 6, 1, 5, 6, 3, "stripped_pale_oak_wood")
    T = Frame(-5, 11, 4); glazing(T, 3, 9, 3, 9); door(T.at(2, 0, 0), 3, 1, False); glazing(Frame(4, 11, 4, "e"), 0, 4, 3, 9); glazing(Frame(-5, 11, -6, "w"), 2, 5, 3, 9)
    rows(Frame(4, 0, -6, "n"), 7, (2, 5), lambda h: office_window(h, 2, 2, spandrel=False)); rows(Frame(4, 0, -6, "n"), 12, (2, 5), lambda h: office_window(h, 2, 2, spandrel=False))
    for g, L in (faces(-5, -6, 5, 6, 11)["s"],): railing(g.at(0, 0, 0), L * 16, z0=8)
    fill(1, 11, 6, 4, 11, 6, green); fill(5, 11, -5, 5, 11, 3, green)
    flat(-5, -6, 4, 4, 14, "smooth_quartz", "smooth_quartz", 1)
    sign(Frame(-3, 5, 6), 112, "INVESTÍCIE", 1, 1, z=16.2); emblem(S.at(8, 0, 1), 26, 8, 34, "chart", 16)
    exchange_wall(-5, 1); desks(-2, -1, 2, "FONDY"); fill(3, 1, -2, 3, 1, -2, AIR); stairs(-3, 1, 1, "n", 5); stairs(-3, 6, 1, "n", 5)
    r = Room(-3, -1, 3, 3, 1, 4, "Klienti a kurzy", "contract_table"); waiting(r); r.rug(1)
    a = Room(-4, -5, 4, 5, 6, 4, "Makléri"); broker(a); fill_rest(a, 3)
    b = Room(-4, -5, 3, 3, 11, 3, "Správca fondu"); office(b, True); fill_rest(b, 2)
    paving(-9, 7, 9, 13); lamp_post(-7, 0, 11); lamp_post(7, 0, 11); bed(7, 7, 9, 8); tree(11, 1); tree(-11, -3)
    outside("ext", "Z ulice", 18, 16, 32, .14)
    outside("ext2", "Vchod a rohové okno", 12, 13, -28, .02, at=(0, 6, 6))
    peek(r, "in1", "Klienti a kurzy"); peek(a, "in2"); peek(b, "in3")


@podnik("Investičná spoločnosť", 2, "Obchodný loft", "21 × 15", [], "Svetlá hala s pílovitou strechou, ktorá púšťa denné svetlo zo severu. Dole obchodovanie, na galérii analytici.")
def investicna9():
    theme("petrol", ("lime", "lime_shade")); LAMP[0] = "ring"
    style(door="waxed_oxidized_copper", sill=None, trim="polished_deepslate", lintel=None, glass="light_blue_stained_glass_pane")
    X, Z = 10, 7
    wl = lambda x, y, z: "polished_deepslate" if y < 2 else "waxed_oxidized_cut_copper" if y == 6 else "light_gray_concrete"
    fill(-X, -1, -Z, X, 0, Z, "polished_deepslate"); room(-X, -Z, X, Z, 1, 10, wl); fill(-9, 0, -6, 9, 0, 6, checker("light_gray_concrete", "smooth_stone"))
    # pílovitá strecha: tri zuby so sklenou zvislou stenou
    for t in range(3):
        a = -X + t * 7
        for x in range(a, a + 7):
            y = 11 + (x - a) // 2
            for z in range(-Z, Z + 1):
                put(x, y, z, ("deepslate_tile_slab[type=bottom]" if (x - a) % 2 == 0 else "deepslate_tile_slab[type=top]")); bloky.ROOF.add((x, y, z)); sada.roofs.add((x, y, z))
                if z in (-Z, Z): fill(x, 11, z, x, y - 1, z, "light_gray_concrete") if y > 11 else None
        x = a + 6
        for z in range(-Z, Z + 1): put(x, 14, z, "deepslate_tiles"); fill(x, 11, z, x, 13, z, "light_blue_stained_glass" if z % 4 and abs(z) < Z else "polished_deepslate")
    fs = faces(-X, -Z, X, Z, 0); s, e, n, w = (fs[k][0] for k in "senw")
    for i in (1, 6, 12, 16): glazing(s.at(0, 1, 0), i, i + (3 if i != 6 else 4), 5, 9); glazing(s.at(0, 7, 0), i, i + (3 if i != 6 else 4), 3, 9)
    door(s.at(9, 1, 0), 4, 3, False); glazing(s.at(0, 1, 0), 6, 8, 5, 9); glazing(s.at(0, 1, 0), 12, 14, 5, 9)
    for g in (e, w):
        for i in (1, 6, 10): glazing(g.at(0, 2, 0), i, i + (3 if i != 6 else 2), 3, 9); glazing(g.at(0, 7, 0), i, i + (3 if i != 6 else 2), 3, 9)
    rows(n, 7, (2, 7, 12, 16), lambda h: office_window(h, 3, 3, spandrel=False))
    for g, L in fs.values(): fins(g, (0, 5, 15, 20) if L == 21 else (0, 7, 14), 1, 11, "polished_deepslate")
    fill(-2, 5, Z + 1, 2, 5, Z + 2, "waxed_oxidized_cut_copper_slab[type=top]"); sign(s.at(6, 6, 0), 144, "INVESTÍCIE", 1, 2, z=17)
    # galéria okolo dvoch strán
    fill(-9, 6, -6, 9, 6, -2, "dark_oak_planks"); fill(-9, 6, -1, -5, 6, 6, "dark_oak_planks"); [railing(Frame(x, 7, -2), 16) for x in range(-4, 10)]; [railing(Frame(-5, 7, z, "e"), 16) for z in range(-1, 7)]
    for x, z in ((-5, -2), (0, -2), (5, -2), (-5, 3)): fill(x, 1, z, x, 5, z, "polished_deepslate")
    stairs(8, 1, 4, "n", 6)
    exchange_wall(-6, 1); desks(-3, -4, -1, "FONDY", npcs=2); desks(-3, 1, 4, "AKCIE", npcs=2)
    k = Room(-9, -6, 7, -4, 1, 5, "Zázemie"); archive(k); fill_rest(k, 2)
    r = Room(-9, -1, 7, 6, 1, 5, "Obchodná sála", "contract_table"); broker(r); lounge(r); r.rug(2); r.put(lambda f: plant(f, 5), 1, 1, n=4); fill_rest(r, 2)
    a = Room(-9, -6, 7, -3, 7, 4, "Analytici na galérii"); office(a); fill_rest(a, 3)
    b = Room(-9, -1, -6, 6, 7, 4, "Riaditeľ na galérii"); office(b, True); fill_rest(b, 2)
    paving(-14, 8, 14, 15); both(lambda: (lamp_post(6, 0, 13), bed(9, 10, 13, 12), hedge(12, -7, 12, 6))); tree(17, 1); tree(-17, -3)
    outside("ext", "Z ulice", 17, 27, 32, .22)
    outside("ext2", "Vchod", 11, 18, -24, .02, at=(0, 5, 7))
    peek(r, "in1", "Obchodná sála"); peek(a, "in2"); peek(b, "in3")
