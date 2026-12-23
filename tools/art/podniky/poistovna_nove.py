"""Poisťovňa: nové pobočky, stredné domy a nová veža."""
from interier import *


def desk_hall(z, x0, x1, sign_="POISTKY", y=1, npcs=1):
    """Priehradka poisťovne cez miestnosť pri z (klienti na juhu)."""
    teller(Frame(x0, y, z), x1 - x0 + 1)
    W = min(72, (x1 - x0 + 1) * 16 - 4)
    counter_sign(Frame(x0, y, z).at((x1 - x0 + 1) // 2 - W // 32, 0, 0), W, sign_, 58)
    for i in range(npcs): npc(x0 + (x1 - x0 + 1) * (i + .5) / npcs, y, z - .8, 0, "cartographer")


@podnik("Poisťovňa", 1, "Roľnícka pobočka", "11 × 11", [], "Biely dom na tufovom sokli s krytou verandou, tmavou strechou a medenými okenicami. Poisťuje úrodu, dobytok a stodoly; hore spí strážnik.")
def poistovna1():
    theme("burg", ("lime", "lime_shade")); LAMP[0] = "basket"
    style(door='spruce', sill='spruce', trim='spruce', lintel=None, shutter='waxed_oxidized_copper', glass='glass_pane', roof='deepslate_tile')
    X, Z = 5, 5
    log = lambda x, y, z: "stripped_spruce_log[axis=y]" if abs(z) == Z and abs(x) == X else "polished_tuff" if y < 2 else "white_concrete"
    ys, top = levels(-X, -Z, X, Z, (4,), log, "spruce_planks", base="polished_tuff", plaster=None)
    q = sub(-X, -Z, X, Z, "x", 1, 1)
    v = (( -X - 1, Z + 1, X + 2, Z + 5), lambda x, z: -1 + (Z + 2 - z) * .4 if Z + 1 <= z <= Z + 5 and -X - 1 <= x <= X + 2 else None)
    smooth(top, "wood", q, v)
    for g in (Frame(-X, top, -Z, "w"), Frame(X, top, Z, "e")): gable_end(g, 11, q, top, "stripped_spruce_wood"); window(g.at(5, 1, 0), 1, 2, hood=None)
    fs = faces(-X, -Z, X, Z, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    # veranda
    fill(-X, 0, Z + 1, X, 0, Z + 3, "spruce_planks")
    for x in (-5, -2, 2, 5): Frame(x, 1, Z + 3).box(5, 0, 5, 11, 46, 11, DOK); Frame(x, 1, Z + 3).box(3, 40, 3, 13, 46, 13, SPR)
    for a, L in ((-5, 48), (2, 48)): railing(Frame(a, 1, Z + 3), L, DOK, SPR)
    door(s.at(5, 1, 0), 3, 1, False); fill(-1, 0, Z + 4, 1, 0, Z + 4, "spruce_slab[type=bottom]")
    window(s.at(1, 2, 0), 3, 2, box=False, hood=None); window(s.at(7, 2, 0), 3, 2, hood=None)
    hanging_lamp(Frame(-3, 3, Z + 2), 0); hanging_lamp(Frame(3, 3, Z + 2), 0); bench(Frame(-4, 1, Z + 1), 2); [Frame(4, 1, Z + 1).put(0, k, 0, "barrel[facing=up]") for k in (0,)]
    sign(Frame(-3, 4, Z + 4), 112, "POISŤOVŇA", 1, 5, z=2)
    for g in (e, w): rows(g, 2, (2, 7), lambda h: window(h, 2, 2, hood=None))
    window(n.at(4, 2, 0), 3, 2, hood=None); mod(s.at(6, 2, 1), "insurance_plaque")
    chimney(-4, -3, 6, 13, 1, 1, "polished_tuff")
    desk_hall(-1, -4, 2); fill(3, 1, -1, 3, 2, -1, AIR); stairs(4, 1, 4, "n", 5)
    k = Room(-4, -4, 2, -2, 1, 4, "Archív zmlúv"); archive(k)
    r = Room(-4, 0, 3, 4, 1, 4, "Miestnosť klientov", "insurance_table"); r.put(lambda f: fireplace(f, 4), 3, 4, 2, sides="we"); waiting(r); r.rug(1)
    u = Room(-4, -2, 4, 2, 6, 3, "Izba strážnika a likvidátor škôd"); guard(u); office(u)
    street(-8, 9, 8, 13, mix(("coarse_dirt", 60), ("rooted_dirt", 40))); fence(Frame(-10, 0, 12), 48); fence(Frame(7, 0, 12), 48)
    fill(8, 0, -2, 9, 0, 1, "hay_block[axis=x]"); fill(8, 1, -1, 9, 1, 0, "hay_block[axis=x]"); tree(-11, 2); tree(13, -5); lamp_post(4, 0, 11)
    outside("ext", "Od cesty", 13, 17, 34, .18)
    outside("ext2", "Veranda", 7, 13, -20, .04, at=(0, 3.2, 8))
    peek(r, "in1", "Priehradka"); peek(u, "in2")


@podnik("Poisťovňa", 1, "Hrázdený dom s presahom", "11 × 13", [], "Mestský hrázdený dom, každé poschodie presahuje nad ulicu. Dole mapový stôl, hore likvidácia škôd, pod strechou archív.")
def poistovna2():
    theme("burg", ("sand", "sand_shade")); LAMP[0] = "lantern"
    style(door='mangrove', sill='mangrove', trim='polished_deepslate', lintel=None, glass='light_gray_stained_glass_pane', roof='deepslate_tile')
    X, Z = 4, 5
    PL = lambda x, y, z: "stripped_dark_oak_log[axis=y]" if y in (5, 10) or (abs(x) == 5 and z in (-5, 6)) or (abs(z) in (5, 6) and x in (-2, 2)) or (abs(x) == 5 and z in (-1, 2)) else "white_concrete"
    ys, _ = levels(-X, -Z, X, Z, (4,), "polished_deepslate", checker("polished_granite", "polished_andesite"), base="polished_deepslate", plaster="cream")
    # presahujúce poschodia
    room(-5, -5, 5, 6, 5, 10, PL); fill(-4, 5, -4, 4, 5, 5, "spruce_planks"); fill(-4, 10, -4, 4, 10, 5, "spruce_planks"); fitout(-4, -4, 4, 5, 6, 9)
    q = sub(-5, -5, 5, 6, "z", 1.3, 1)
    smooth(11, "clay", q)
    for g in (Frame(-5, 11, 6), Frame(5, 11, -5, "n")): gable_end(g, 11, q, 11, PL); window(g.at(5, 1, 0), 1, 2, hood=None)
    s2, e2, n2, w2 = (faces(-5, -5, 5, 6, 0)[k][0] for k in "senw")
    for g, ix in ((s2, (1, 4, 8)), (n2, (1, 8)), (e2, (5,)), (w2, (5,))): rows(g, 7, ix, lambda h: window(h, 2 if h.x != -1 else 3, 2, hood=None, box=g is s2))
    fs = faces(-X, -Z, X, Z, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    door(s.at(6, 1, 0), 3, 1, False); shopfront(s.at(1, 1, 0), 4, 3, awn=False); mod(s.at(7, 2, 1), "insurance_plaque")
    sign(s2.at(2, 5, 0), 112, "POISŤOVŇA", 1, 0, z=17)
    for g in (e, w): rows(g, 2, (2, 7), lambda h: window(h, 2, 2))
    chimney(-3, -2, 14, 20)
    desk_hall(-1, -3, 1, "POISTKY"); fill(2, 1, -1, 3, 1, -1, AIR); stairs(3, 1, 3, "n", 5); stairs(3, 6, 3, "n", 5)
    k = Room(-3, -4, 1, -2, 1, 4, "Zázemie"); archive(k)
    r = Room(-3, 0, 2, 4, 1, 4, "Mapový stôl"); panel(Frame(-1, 1, 2), "insurance_table", 3, 1); waiting(r); r.rug(1)
    a = Room(-4, -4, 4, 5, 6, 4, "Likvidácia škôd"); office(a); fill_rest(a, 2)
    b = Room(-3, -4, 3, 5, 11, 4, "Podkrovný archív"); archive(b); fill_rest(b, 1)
    street(-9, 6, 9, 13); lamp_post(-7, 0, 11); lamp_post(7, 0, 11); tree(11, 1); tree(-12, -3); bench(Frame(-8, 0, 7), 2)
    outside("ext", "Z ulice", 21, 17, 32, .13)
    outside("ext2", "Presah a výklad", 9, 13, -22, .0, at=(0, 5, 6))
    peek(r, "in1", "Mapový stôl a priehradka"); peek(a, "in2"); peek(b, "in3", corner=3)


@podnik("Poisťovňa", 1, "Biela pobočka so zvonicou", "13 × 11", [], "Biely betónový dom s tyrkysovou strechou a zvonicou, ktorá zvoní pri požiari. Vedro a sekera sú vždy poruke.")
def poistovna6():
    theme("burg", ("white", "lime")); LAMP[0] = "globe"
    style(door='warped', sill='warped', trim='smooth_quartz', lintel=None, shutter='warped', glass='light_blue_stained_glass_pane', roof='dark_prismarine')
    X, Z = 6, 5
    W = "white_concrete"
    ys, top = levels(-X, -Z, X, Z, (4, 3), W, checker("dark_prismarine", "smooth_quartz"), "oak_planks", plaster="white")
    smooth(top, "blue", sub(-X, -Z, X, Z, None, .75, 1))
    fs = faces(-X, -Z, X, Z, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    # zvonica nad vchodom
    fill(-2, 1, Z, 2, 15, Z, W); fill(-1, 10, Z + 0, 1, 12, Z, AIR); sada.roofs -= {(x, y, Z) for x in (-1, 0, 1) for y in (10, 11, 12, 13)}; fill(-2, 9, Z - 1, 2, 9, Z, W)
    c = Frame(-2, 0, Z)
    arch(c.at(1, 10, 0), 3, 4, "minecraft:block/calcite", "open", d=3); bell(Frame(0, 11, Z), 1.0, False); Frame(-1, 13, Z).box(0, 2, 6, 48, 6, 10, DOK)
    for i in range(4): c.box(i * 8 - 3, 16 * 16 + i * 5, 0, 83 - i * 8, 16 * 16 + i * 5 + 5, 18, Q if i % 2 else QL)
    finial(Frame(0, 17, Z), .8)
    arch(c.at(1, 1, 0), 3, 4, "minecraft:block/calcite", "door"); emblem(c.at(0, 5, 0), 26, 40, 50, "shield")
    for i in (1, 9): arch(s.at(i, 2, 0), 3, 3, "minecraft:block/calcite", "glass"); window(s.at(i, 7, 0), 3, 2, hood=None)
    for g in (e, w): rows(g, 2, (2, 6), lambda h: arch(h, 3, 3, "minecraft:block/calcite", "glass")); rows(g, 7, (2, 7), lambda h: window(h, 2, 2, hood=None))
    rows(n, 7, (2, 9), lambda h: window(h, 2, 2, hood=None)); rows(n, 2, (5,), lambda h: window(h, 3, 2, hood=None))
    sign(s.at(1, 6, 0), 48, "KRYTIE", 1, -10); sign(s.at(9, 6, 0), 48, "ŠKODY", 1, -10)
    mod(s.at(8, 2, 1), "insurance_plaque")
    desk_hall(-1, -5, -1, "POISTKY"); desk_hall(-1, 1, 3, "ŠKODY"); fill(0, 1, -1, 0, 3, -1, AIR); fill(4, 1, -1, 5, 3, -1, AIR)
    stairs(5, 1, -4, "w", 5)
    k = Room(-5, -4, 0, -2, 1, 4, "Zázemie"); archive(k)
    r = Room(-5, 0, 5, 4, 1, 4, "Miestnosť klientov"); r.put(lambda f: buckets(f, 2), 2, 3); waiting(r); r.rug(1); fill_rest(r, 2)
    partition(0, -2, 0, 3, 6, 3, ((0, 0),), "stripped_oak_wood")
    a = Room(-5, -4, -1, 4, 6, 3, "Mapa rizík"); maproom(a)
    b = Room(1, -2, 5, 3, 6, 3, "Likvidátori škôd"); office(b); fill_rest(b, 2)
    street(-9, 6, 9, 12); both(lambda: (lamp_post(7, 0, 10), bed(4, 6, 6, 6), cypress(9, 2, 5))); tree(-14, -4)
    outside("ext", "Z návsi", 18, 18, 33, .16)
    outside("ext2", "Vchod a zvon", 13, 13, -18, .0, at=(0, 7, 5))
    peek(r, "in1", "Prízemie"); peek(a, "in2"); peek(b, "in3")


@podnik("Poisťovňa", 1, "Mestský dom s výklenkom", "9 × 13", [], "Štíhly dom zo červenej terakoty so zaobleným výklenkom cez tri podlažia a tmavou manzardou. Hodí sa do radovej ulice.")
def poistovna7():
    theme("burg", ("cream", "sand_shade")); LAMP[0] = "globe"
    style(door='dark_oak', sill='dark_oak', trim='smooth_quartz', lintel=None, pillar='smooth_quartz', glass='light_gray_stained_glass_pane', awning='dark_oak_trapdoor', roof='deepslate_tile')
    X, Z = 4, 6
    W = "red_terracotta"
    ys, top = levels(-X, -Z, X, Z, (4, 4, 4), W, checker("smooth_quartz", "red_terracotta"), plaster="cream")
    prof = lambda d: 2.6 * d if d < 1.5 else 3.9 + (d - 1.5) * .5
    smooth(top, "plum", sub(-X, -Z, X, Z, None, 1, 0, 0, prof))
    fs = faces(-X, -Z, X, Z, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    # osemhranný výklenok
    for y0 in (6, 11):
        fill(-3, y0, Z, 0, y0 + 3, Z, AIR)
        for x, z in ((-3, 7), (0, 7), (-2, 8), (-1, 8)): put(x, y0 - 1, z, "smooth_quartz"); put(x, y0, z, W); put(x, y0 + 3, z, "smooth_quartz")
        put(-2, y0 - 1, 7, "spruce_planks"); put(-1, y0 - 1, 7, "spruce_planks"); fill(-2, y0 + 3, 7, -1, y0 + 3, 7, "smooth_quartz")
        window(Frame(-2, y0 + 1, 8), 2, 2, hood=None); window(Frame(0, y0 + 1, 7, "e"), 1, 2, hood=None); window(Frame(-3, y0 + 1, 7, "w"), 1, 2, hood=None)
    fill(-2, 10, 7, -1, 10, 7, "spruce_planks"); fill(-2, 4, 7, -1, 4, 7, "smooth_quartz")
    fill(-3, 15, 7, 0, 15, 7, "smooth_quartz_slab[type=bottom]"); fill(-2, 15, 8, -1, 15, 8, "smooth_quartz_slab[type=bottom]")
    door(s.at(6, 1, 0), 3, 1); shopfront(s.at(1, 1, 0), 4, 3, awn=True)
    for y in (7, 12): window(s.at(6, y, 0), 2, 2, hood="gable", box=True)
    for y in (2, 7, 12): rows(n, y, (1, 5), lambda h: window(h, 2, 2)); [rows(g, y, (4, 9), lambda h: window(h, 2, 2)) for g in (e, w)] if y > 2 else None
    for x in (6,): dormer(s.at(x, top, 0)); dormer(s.at(1, top, 0))
    quoins(fs, 14, "sn", y=16); band(fs, top * 16 - 8, 8, 1, gold=True, dent=True)
    sign(s.at(5, 5, 0), 60, "POISTKY", 1, -4); mod(s.at(8, 2, 1), "insurance_plaque")
    desk_hall(0, -3, 1); fill(2, 1, 0, 2, 2, 0, AIR)
    for y in (1, 6, 11): stairs(3, y, 1, "n", 5)
    k = Room(-3, -5, 2, -1, 1, 4, "Trezor zmlúv"); vault(k); fill_rest(k, 1)
    r = Room(-3, 1, 3, 5, 1, 4, "Miestnosť klientov", "insurance_table"); waiting(r); r.rug(1)
    a = Room(-3, -5, 3, 5, 6, 4, "Životné poistky"); office(a); fill_rest(a, 2)
    b = Room(-3, -5, 3, 5, 11, 4, "Riaditeľ"); office(b, True); fill_rest(b, 2)
    c = Room(-3, -5, 3, 5, 16, 3, "Archív v manzarde"); archive(c)
    street(-9, 7, 9, 13); lamp_post(-7, 0, 11); lamp_post(7, 0, 11); tree(10, 2); tree(-10, -3)
    outside("ext", "Z ulice", 23, 16, 30, .12)
    outside("ext2", "Výklenok", 14, 12, -24, .0, at=(-.5, 7.4, 7))
    peek(r, "in1", "Prízemie"); peek(a, "in2"); peek(b, "in3")


@podnik("Poisťovňa", 2, "Severská sieň", "17 × 19", [], "Severská sieň z betónu, bridlice a medi, nehorľavá zvonka aj pri blesku. Tri strechy nad sebou a dračie hlavy. Vysoká hala s ohniskom, ochodza s kanceláriami.")
def poistovna8():
    theme("burg", ("lime", "lime_shade"), wood=(DOK, SPR)); LAMP[0] = "ring"
    style(door='waxed_oxidized_copper', sill=None, trim='polished_deepslate', lintel=None, glass='orange_stained_glass_pane', roof=(('polished_deepslate', 0), ('deepslate_tile', 0.4), ('waxed_oxidized_cut_copper', 0.8)), rim='waxed_cut_copper')
    X, Z = 8, 9
    V = lambda x, y, z: "polished_deepslate" if (x + z) % 4 == 0 else "waxed_cut_copper" if y in (5, 11) else "light_gray_concrete"
    fill(-X, -1, -Z, X, 0, Z, "polished_deepslate"); room(-X, -Z, X, Z, 1, 5, V); fill(-X + 1, 0, -Z + 1, X - 1, 0, Z - 1, "spruce_planks")
    fitout(-7, -8, 7, 8, 1, 5, plaster=None)
    room(-5, -6, 5, 6, 6, 11, V); fill(-7, 6, -8, 7, 6, 8, lambda x, y, z: "spruce_planks" if (abs(x) > 5 or abs(z) > 6) else blocks.get((x, y, z), AIR))
    # plášť medzi prízemím a hornou loďou: strop ochodze
    q1 = sub(-X, -Z, X, Z, None, .9, 1); q2 = sub(-5, -6, 5, 6, "z", 1.6, 1, 0, None, 2)
    smooth(6, "wood", q1, hole={(x, z) for x in range(-5, 6) for z in range(-6, 7)})
    smooth(12, "wood", q2)
    for g in (Frame(-5, 12, 6), Frame(5, 12, -6, "n")): gable_end(g, 11, q2, 12, "waxed_oxidized_copper"); window(g.at(5, 2, 0), 1, 3, hood=None)
    # vežička na hrebeni
    room(-1, -1, 1, 1, 17, 21, "waxed_oxidized_copper"); fill(0, 17, 0, 0, 21, 0, AIR)
    for k, (g, L) in faces(-1, -1, 1, 1, 0).items(): window(g.at(1, 20, 0), 1, 1, hood=None)
    q3 = sub(-1, -1, 1, 1, None, 2.6, 1); smooth(22, "wood", q3); finial(Frame(0, 26, 0), 1); sada.roofs -= {(0, y, 0) for y in range(17, 22)}
    for z, fc in ((8, "s"), (-8, "n")):                      # dračie hlavy
        f = Frame(0, 20, z, fc)
        for i in range(5): f.box(6 - i * .3, i * 5 - 4, i * 3, 10 + i * .3, i * 5 + 2, i * 3 + 6, "gold_dark")
        f.box(5, 20, 12, 11, 26, 26, "gold"); f.box(6, 18, 14, 10, 20, 24, "burg"); f.box(4.6, 23, 16, 5.2, 25, 18, "glow"); f.box(10.8, 23, 16, 11.4, 25, 18, "glow")
    fs = faces(-X, -Z, X, Z, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    arch(s.at(7, 1, 0), 3, 4, "minecraft:block/dark_oak_planks", "door"); 
    p = sub(-2, Z - 1, 2, Z + 1, "z", 1.4, 0, 0, None, 1)
    for x in (-2, 2): fill(x, 0, Z + 2, x, 0, Z + 2, "polished_deepslate"); fill(x, 1, Z + 2, x, 4, Z + 2, "polished_deepslate")
    smooth(5, "wood", sub(-2, Z + 1, 2, Z + 2, "z", 1.3, 1, 0, None, 1)); gable_end(Frame(-2, 5, Z + 2), 5, sub(-2, Z + 1, 2, Z + 2, "z", 1.3, 1, 0, None, 1), 5, "waxed_oxidized_copper"); emblem(Frame(-2, 5, Z + 2), 18, 40, 12, "shield", 17)
    for g, ix in ((s, (2, 13)), (n, (3, 12)), (e, (3, 8, 13)), (w, (3, 8, 13))): rows(g, 2, ix, lambda h: window(h, 2, 3, hood=None))
    f2 = faces(-5, -6, 5, 6, 0)
    for k in "ew": rows(f2[k][0], 9, (2, 6, 9), lambda h: window(h, 2 if h.x else 2, 2, hood=None))
    rows(f2["s"][0], 9, (2, 7), lambda h: window(h, 2, 2, hood=None))
    sign(Frame(-3, 11, 6), 112, "POISŤOVŇA", 1, 0, z=19); mod(s.at(6, 2, 1), "insurance_plaque")
    # sieň: stĺpy, ohnisko, ochodza
    for x in (-5, 5):
        for z in (-6, -2, 2, 6): fill(x, 1, z, x, 5, z, "polished_deepslate")
    fill(-4, 6, -5, 4, 6, 5, AIR); fill(-5, 6, -6, 5, 6, 6, lambda x, y, z: V(x, y, z) if abs(x) == 5 or abs(z) == 6 else AIR)
    fill(-4, 6, -5, 4, 6, -2, "spruce_planks"); fitout(-4, -5, 4, 5, 7, 11, plaster=None, crown=False)
    for i in range(-4, 5, 1): railing(Frame(i, 7, -2), 16, DOK, SPR)
    beams(-4, -5, 4, 5, 11, "x", 4)
    c = Frame(-1, 1, 1)
    c.box(0, 0, 0, 48, 6, 32, QL); c.box(4, 6, 4, 44, 8, 28, "soot"); [c.box(10 + i * 9, 8, 9 + i % 2 * 6, 16 + i * 9, 18 - i, 15 + i % 2 * 6, "ember", 15) for i in range(3)]; light(0, 2, 2, 15)
    stairs(4, 1, 4, "n", 6)
    desk_hall(-4, -4, 0, "POISTKY"); desk_hall(-4, 1, 3, "ŠKODY")
    r = Room(-7, -3, 6, 8, 1, 5, "Sieň s ohniskom"); r.put(lambda f: bench(f, 2), 2, 1, n=4); r.put(lambda f: buckets(f, 3), 3, 3); r.put(lambda f: ledger_shelf(f, 2, 3, 3), 2, 3, n=2); fill_rest(r, 3)
    k = Room(-7, -8, 6, -5, 1, 5, "Archív a zázemie", "insurance_table"); archive(k)
    a = Room(-4, -5, 4, -3, 7, 4, "Ochodza likvidátorov"); office(a); fill_rest(a, 2)
    street(-11, 10, 11, 17, mix(("gravel", 40), ("stone_bricks", 60))); both(lambda: (lamp_post(6, 0, 14), hedge(10, -9, 10, 8))); tree(15, 6); tree(-15, -2); tree(14, -10)
    outside("ext", "Celá sieň", 27, 24, 33, .16)
    outside("ext2", "Vchod", 12, 17, -22, .02, at=(0, 5.4, 10))
    look("in1", "Sieň s ohniskom", (.5, 3.6, 8), (.5, 3.2, -3), 92); peek(a, "in2"); peek(k, "in3")


@podnik("Poisťovňa", 2, "Kláštorný dvor", "25 × 23", [], "Biele krídla s medenou strechou okolo záhrady s krížovou chodbou a studňou. Tichá budova pre životné a nemocenské poistky.")
def poistovna9():
    theme("burg", ("sand", "sand_shade")); LAMP[0] = "basket"
    style(door='cherry', sill='cherry', trim='smooth_quartz', lintel=None, glass='glass_pane', roof='waxed_cut_copper')
    X, Z = 12, 11
    W = lambda x, y, z: "light_blue_terracotta" if y < 2 else "white_concrete"; SS = "minecraft:block/sandstone_top"
    fill(-X, -1, -Z, X, 0, Z, "polished_andesite")
    room(-X, -Z, X, Z, 1, 5, W); fill(-X + 1, 0, -Z + 1, X - 1, 0, Z - 1, checker("polished_granite", "smooth_quartz")); fill(-X + 1, 5, -Z + 1, X - 1, 5, Z - 1, "spruce_planks")
    room(-7, -6, 7, 6, 1, 5, W)
    fill(-6, 1, -5, 6, 5, 5, AIR); fill(-4, 0, -3, 4, 0, 3, "grass_block"); fill(-4, -1, -3, 4, -1, 3, "dirt")
    # krížová chodba: arkáda okolo záhrady
    for k, (g, L) in faces(-5, -4, 5, 4, 1).items():
        for i in range(0, L, 2 if L % 2 else 2):
            c = g.at(i, 0, 0)
            c.oct(8, 8, 4, 0, 4, QL); c.oct(8, 8, 2.6, 4, 44, Q); c.oct(8, 8, 4.4, 44, 50, QL)
        g.box(0, 50, 3, L * 16, 64, 13, Q); g.box(-2, 62, 1, L * 16 + 2, 66, 15, QL)
    # strecha: štyri krídla do dvora aj von, dvor otvorený
    def h(x, z):
        a = min(x + X + 1, X + 2 - x, z + Z + 1, Z + 2 - z) - 1                  # od vonkajšej steny
        b = max(abs(x - .5) - 4.5, abs(z - .5) - 3.5)                           # od okraja záhrady
        return min(a * .8, b * .8)
    bloky.roof({(x, z) for x in range(-X - 1, X + 2) for z in range(-Z - 1, Z + 2) if not (-4 <= x <= 4 and -3 <= z <= 3)}, h, 6, bloky.S["roof"])
    fill(-6, 5, -5, 6, 5, 5, lambda x, y, z: "spruce_planks" if abs(x) > 4 or abs(z) > 3 else AIR)
    fs = faces(-X, -Z, X, Z, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    # brána s vežičkou
    fill(-3, 1, Z, 3, 12, Z + 0, W); fill(-3, 6, Z - 4, 3, 12, Z, lambda x, y, z: W(x, y, z) if abs(x) == 3 or z in (Z - 4, Z) else ("spruce_planks" if y == 6 else AIR))
    for c in [c for c in sada.items if abs(c[0]) <= 3 and Z - 4 <= c[2] <= Z and c[1] <= 12]: del sada.items[c]
    sada.roofs -= {c for c in sada.roofs if abs(c[0]) <= 3 and Z - 4 <= c[2] <= Z}
    smooth(13, "clay", sub(-3, Z - 4, 3, Z, None, 1.1, 1)); finial(Frame(0, 16, Z - 2), 1)
    for k, (g, L) in faces(-3, Z - 4, 3, Z, 0).items(): arch(g.at(L // 2 - 1, 9, 0), 3, 3, SS, "open")
    bell(Frame(0, 10, Z - 2), 1.2, False); Frame(-2, 12, Z - 2).box(0, 2, 6, 80, 6, 10, DOK)
    arch(s.at(11, 1, 0), 3, 4, SS, "door"); emblem(s.at(12, 6, 0), 20, 8, 38, "shield"); sign(s.at(9, 6, 0), 112, "POISŤOVŇA", 1, 7)
    for g, ix in ((s, (2, 6, 16, 20)), (n, (2, 7, 11, 15, 20)), (e, (3, 8, 12, 17)), (w, (3, 8, 12, 17))): rows(g, 2, ix, lambda h_: arch(h_, 3, 3, SS, "glass"))
    mod(s.at(10, 2, 1), "insurance_plaque")
    # priečky krídel a dvere do krížovej chodby
    for x0, z0, x1, z1, d in ((-7, 6, 7, 6, ((0, 6), (-5, 6), (5, 6))), (-7, -6, 7, -6, ((0, -6), (-5, -6), (5, -6))), (-7, -5, -7, 5, ((-7, 0),)), (7, -5, 7, 5, ((7, 0),))): partition(x0, z0, x1, z1, 1, 4, d, "smooth_quartz")
    for x in (-3, 3): partition(x, 7, x, 10, 1, 4, ((x, 8),), "smooth_quartz"); partition(x, -10, x, -7, 1, 4, ((x, -8),), "smooth_quartz")
    for x in (-1, 1):
        for z in (-6, 6): partition(*((8, z, 11, z) if x > 0 else (-11, z, -8, z)), 1, 4, (((9 if x > 0 else -9), z),), "smooth_quartz")
    fitout(-11, -10, 11, -7, 1, 4); fitout(-11, 7, 11, 10, 1, 4); fitout(-11, -5, -8, 5, 1, 4); fitout(8, -5, 11, 5, 1, 4)
    g = Frame(0, 1, 0)                                         # studňa a záhrada
    cyl(0, 0, 0, 0, 14, 20, Q, 14); cyl(0, 0, 0, 0, 8, 14, "sea"); [Frame(x, 0, 0).box(7, 14, 7, 9, 44, 9, DOK) for x in (-1, 1)]; smooth(3, "clay", sub(-1, 0, 1, 0, "x", 1, 1, 0, None, 0), t=.2)
    for x, z in ((-3, -2), (3, -2), (-3, 2), (3, 2)): put(x, 1, z, "flowering_azalea_leaves[persistent=true]")
    fill(-4, 1, -3, 4, 1, 3, lambda x, y, z: blocks.get((x, y, z)) or (("oxeye_daisy", "allium", "red_tulip", "short_grass", AIR, AIR)[hsh(x, 3, z) % 6] if abs(x) > 1 or abs(z) > 1 else AIR))
    for x in (-6, 0, 6): hanging_lamp(Frame(x, 4, 5), 0); hanging_lamp(Frame(x, 4, -5), 0)
    for x in (-6, 6): hanging_lamp(Frame(x, 4, 0), 0)
    names = ((-2, 7, 2, 10, "Vstup", waiting), (-11, 7, -4, 10, "Životné poistky", office), (4, 7, 11, 10, "Nemocenské poistky", office), (-11, -5, -8, 5, "Mapa rizík", maproom), (8, -5, 11, 5, "Archív zmlúv", archive),
             (-11, -10, -4, -7, "Kuchynka a jedáleň", kitchen), (-2, -10, 2, -7, "Trezor", vault), (4, -10, 11, -7, "Riaditeľ", office))
    got = {}
    for x0, z0, x1, z1, nm, fn in names: q = Room(x0, z0, x1, z1, 1, 4, nm); fn(q); fill_rest(q, 2) if nm != "Vstup" else None; got[nm] = q
    street(-15, 12, 15, 18); both(lambda: (lamp_post(5, 0, 15), cypress(14, 8, 6), cypress(14, 0, 6), cypress(14, -8, 6)))
    outside("ext", "Celý dvor", 17, 32, 32, .42)
    outside("ext2", "Brána so zvonicou", 14, 18, -22, .02, at=(0, 6.4, 11))
    look("in1", "Krížová chodba a záhrada", (-5.4, 3, 5.3), (4, 1.6, -3), 85)
    peek(got["Životné poistky"], "in2"); peek(got["Mapa rizík"], "in3")


@podnik("Poisťovňa", 2, "Zámoček poisťovne", "23 × 17", [], "Zámoček z bieleho betónu s tyrkysovými pásmi so štyrmi okrúhlymi vežičkami a tyrkysovou strechou. Schodisková hala, salónik klientov, pracovne vo vežiach.")
def poistovna10():
    theme("burg", ("cream", "sand_shade")); LAMP[0] = "globe"
    style(door='dark_oak', sill='dark_oak', trim='smooth_quartz', lintel='smooth_quartz', pillar='polished_deepslate', glass='light_blue_stained_glass_pane', roof='warped')
    X, Z = 9, 6
    W = lambda x, y, z: "polished_deepslate" if y < 2 else "dark_prismarine" if y in (6, 11, 15) else "white_concrete"; SS = "minecraft:block/calcite"
    ys, top = levels(-X, -Z, X, Z, (5, 4), W, checker("smooth_quartz", "polished_granite"), "oak_planks", plaster="cream")
    prof = lambda d: 1.7 * d
    q = sub(-X, -Z, X, Z, None, 1.7, 1, 0, lambda d: min(1.7 * d, 8.5))
    rooms8 = []
    TW = [(sx * 10, sz * 7) for sx in (-1, 1) for sz in (-1, 1)]
    hole = set()
    for cx, cz in TW:
        T = lambda x, z: max(abs(x - cx), abs(z - cz), (abs(x - cx) + abs(z - cz)) * .72)
        hole |= {(x, z) for x in range(cx - 4, cx + 5) for z in range(cz - 4, cz + 5) if T(x, z) <= 3.3}
    smooth(top, "blue", q, sub(-3, Z - 5, 3, Z + 1, "z", 1.3, 0, 0, None, 0), hole=hole)
    for cx, cz in TW:
        sx, sz = (1 if cx > 0 else -1), (1 if cz > 0 else -1)
        for x in range(cx - 3, cx + 4):
            for z in range(cz - 3, cz + 4):
                if (x, z) in hole: put(x, 0, z, "polished_andesite"); put(x, -1, z, "stone_bricks")
        I = tower8(cx, cz, 3.3, 1, 15, W, (6, 11), "oak_planks")
        for y in (1, 7):
            for a, b in ((cx - 2 * sx, cz - 2 * sz), (cx - 2 * sx, cz - sz), (cx - sx, cz - 2 * sz), (cx - 3 * sx, cz - sz), (cx - sx, cz - 3 * sz), (cx - 3 * sx, cz - 2 * sz), (cx - 2 * sx, cz - 3 * sz)):
                if abs(a) < X and abs(b) < Z or (a, b) in hole: fill(a, y, b, a, y + 2, b, AIR)
        for y in (2, 8, 12):
            window(Frame(cx + 3 * sx, y, cz, "e" if sx > 0 else "w"), 1, 2, hood=None); window(Frame(cx, y, cz + 3 * sz, "s" if sz > 0 else "n"), 1, 2, hood=None)
        smooth(15, "blue", oct_sub(cx, cz, 3.6, lambda d: 2.6 * d if d > 0 else .5 * d, 1), t=.4); finial(Frame(cx, 24, cz), 1)
        rooms8 += [(cx, cz, y, sx, sz) for y in (1, 7)]
    fs = faces(-X, -Z, X, Z, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    # stredný rizalit so štítom
    fill(-3, 1, Z + 1, 3, 11, Z + 1, W); fill(-2, 1, Z, 2, 5, Z, AIR); fill(-2, 7, Z, 2, 10, Z, AIR); fill(-3, 0, Z + 1, 3, 0, Z + 1, "polished_andesite"); fill(-3, 6, Z, 3, 6, Z + 1, W)
    gable_end(Frame(-3, 12, Z + 1), 7, sub(-3, Z - 3, 3, Z + 1, "z", 1.3, 0, 0, None, 0), 12, "white_concrete")
    m = Frame(-3, 0, Z + 1)
    arch(m.at(2, 1, 0), 3, 5, SS, "door"); arch(m.at(2, 7, 0), 3, 4, SS, "glass"); emblem(m.at(3, 12, 0), 26, 8, 26, "shield"); sign(m.at(0, 6, 0), 112, "POISŤOVŇA", 1, -7, z=23)
    for i in (3, 13): window(s.at(i, 2, 0), 3, 3, hood="gable"); window(s.at(i, 8, 0), 3, 2, hood="flat", box=True)
    for g in (e, w): window(g.at(5, 2, 0), 3, 3, hood="gable"); window(g.at(5, 8, 0), 3, 2, hood="flat")
    rows(n, 2, (4, 8, 12), lambda h: window(h, 3, 3)); rows(n, 8, (4, 8, 12), lambda h: window(h, 3, 2))
    band(fs, 6 * 16 + 5, 5, gold=True); mod(m.at(1, 2, 1), "insurance_plaque")
    for i in (4, 13): dormer(s.at(i, top, 0), -30)
    chimney(-4, -1, top + 5, top + 11); chimney(4, -1, top + 5, top + 11)
    # vnútro
    stairs(-3, 1, -4, "e", 6); partition(-4, -5, -4, 5, 1, 5, ((-4, 3), (-4, 1))); partition(4, -5, 4, 5, 1, 5, ((4, 3), (4, 1)))
    r = Room(-3, -3, 3, 6, 1, 5, "Schodisková hala"); r.put(statue_scales, 1, 3, sides="ew"); r.put(lambda f: bench(f, 2), 2, 1, n=2); r.put(lambda f: plant(f, 5), 1, 1, n=2); r.rug(1)
    a = Room(-8, -5, -5, 5, 1, 5, "Poistky majetku"); a.keep |= {(-6, z) for z in range(-5, 6)}; a.keep |= {(-7, z) for z in (-4, 4)}; office(a); fill_rest(a, 2)
    b = Room(5, -5, 8, 5, 1, 5, "Salónik klientov"); lounge(b); fill_rest(b, 2)
    partition(-4, -5, -4, 5, 7, 4, ((-4, 1),)); partition(4, -5, 4, 5, 7, 4, ((4, 1),))
    c = Room(-3, -3, 3, 5, 7, 4, "Zasadačka"); board(c); fill_rest(c, 1)
    d = Room(-8, -5, -5, 5, 7, 4, "Mapa rizík"); maproom(d); fill_rest(d, 1)
    f_ = Room(5, -5, 8, 5, 7, 4, "Riaditeľ"); f_.keep |= {(6, z) for z in range(-5, 6)} | {(7, z) for z in (-4, 4)}; office(f_, True); fill_rest(f_, 1)
    for i, (cx, cz, y, sx, sz) in enumerate(rooms8):
        Room(cx - 1, cz - 1, cx + 1, cz + 1, y, 4, f"Vežička {i + 1}")
        [lambda g: round_table(g, 8, "lamp"), telescope, globe, lambda g: plant(g, 4)][i % 4](Frame(cx + sx, y, cz + sz))
    street(-14, 9, 14, 17); both(lambda: (lamp_post(5, 0, 13), bed(7, 15, 12, 16), cypress(15, 3, 6), cypress(15, -5, 6)))
    outside("ext", "Zo záhrady", 25, 27, 30, .16)
    outside("ext2", "Hlavný vchod", 15, 18, -22, .02, at=(0, 7, 8))
    peek(r, "in1", "Schodisková hala"); peek(b, "in2"); peek(d, "in3")


@podnik("Poisťovňa", 3, "Veža poisťovne", "21 × 21", [], "Štíhla vápencová veža s hodinami a požiarnou hliadkou na vrchole. Šesť poschodí kancelárií nad verejnou sálou, svetlo v každom rohu.")
def poistovna5():
    theme("burg", ("lime", "lime_shade")); LAMP[0] = "globe"
    style(door='mangrove', sill=None, trim='smooth_quartz', lintel=None, spandrel='red_terracotta', glass='light_gray_stained_glass_pane', roof='waxed_oxidized_cut_copper')
    X = 10
    W, SM = "white_concrete", "minecraft:block/calcite"
    ys, top = levels(-X, -X, X, X, (6,), W, checker("smooth_quartz", "polished_granite", "polished_blackstone", (-9, -9, 9, 9)), "smooth_quartz", plaster="cream")
    fs = faces(-X, -X, X, X, 0)
    s, e, n, w = (fs[k][0] for k in "senw")
    for g, L in fs.values():
        for i in (0, 5, 15, 20): pier(g.at(i, 1, 0), 6, 12, 5, base=True)
    arch(s.at(8, 1, 0), 5, 6, SM, "door", d=5)
    for g, ix in ((s, (1, 17)), (e, (1, 7, 11, 17)), (w, (1, 7, 11, 17)), (n, (1, 7, 11, 17))): rows(g, 2, ix, lambda h: arch(h, 3, 4, SM, "glass"))
    band(fs, 7 * 16 + 2, 12, 1.2, gold=True, dent=True); mod(s.at(6, 2, 1), "insurance_plaque"); sign(s.at(6, 6, 0), 144, "POISŤOVŇA", 1, 5, z=20)
    for k, (g, L) in faces(-X, -X, X, X, top).items():
        balustrade(g, L * 16)
        for i in (0, 5, 15, 20): pedestal(g.at(i, 0, 0))
    smooth(top, "blue", (( -9, -9, 10, 10), lambda x, z: min(2.4, .8 * min(x + 9, 10 - x, z + 9, 10 - z))), hole={(x, z) for x in range(-6, 7) for z in range(-6, 7)})
    # driek 13 × 13, šesť poschodí
    B, N = 6, 6
    y0 = top
    room(-B, -B, B, B, y0 - 1, y0 + N * 5 - 1, W)
    for j in range(N + 1): fill(-B + 1, y0 + j * 5 - 1, -B + 1, B - 1, y0 + j * 5 - 1, B - 1, "spruce_planks")
    for j in range(N): fitout(-B + 1, -B + 1, B - 1, B - 1, y0 + j * 5, y0 + j * 5 + 3)
    sh = faces(-B, -B, B, B, 0)
    for k, (g, L) in sh.items():
        for i in (0, 4, 8, 12): pier(g.at(i, y0, 0), N * 5, 9, 5, base=False)
        for j in range(N):
            for i in (1, 5, 9): arch(g.at(i, y0 + j * 5 + 1, 0), 3, 3, SM, "glass", trim=None, key=False); g.box(i * 16 + 3, (y0 + j * 5) * 16 + 2, 15, i * 16 + 45, (y0 + j * 5) * 16 + 13, 17, "blue"); g.box(i * 16 + 20, (y0 + j * 5) * 16 + 4, 17, i * 16 + 28, (y0 + j * 5) * 16 + 11, 18, "gold")
    yt = y0 + N * 5
    band({k: (g, L) for k, (g, L) in sh.items()}, yt * 16 - 6, 12, 1.2, gold=True, dent=True)
    # hodinové poschodie
    room(-B, -B, B, B, yt - 1, yt + 5, W); fill(-B + 1, yt - 1, -B + 1, B - 1, yt - 1, B - 1, "spruce_planks"); fill(-B + 1, yt + 5, -B + 1, B - 1, yt + 5, B - 1, "polished_andesite"); fitout(-B + 1, -B + 1, B - 1, B - 1, yt, yt + 4)
    for k, (g, L) in sh.items(): clock(g.at(4, yt, 0), 72); [window(g.at(i, yt + 1, 0), 2, 3, hood="arch") for i in (1, 10)]
    band({k: (g, L) for k, (g, L) in sh.items()}, (yt + 6) * 16 - 6, 14, 1.2, gold=True, dent=True)
    # hliadka: osemhranná otvorená lucerna so zvonom
    yl = yt + 6
    for k, (g, L) in faces(-B, -B, B, B, yl).items(): balustrade(g, L * 16)
    for x in (-B, B):
        for z in (-B, B): pinnacle(Frame(x, yl, z), 60, 1.5)
    for a in range(8):
        t = math.tau * (a + .5) / 8
        Frame(0, yl, 0).box(8 + math.cos(t) * 60 - 5, 0, 8 + math.sin(t) * 60 - 5, 8 + math.cos(t) * 60 + 5, 80, 8 + math.sin(t) * 60 + 5, Q)
    cyl(0, 0, yl + 5, 0, 8, 70, Q, 40); cyl(0, 0, yl + 5, 4, 7, 73, "gold", 60); cyl(0, 0, yl + 5, 0, 4, 60, "wood", 0)
    smooth(yl + 5, "blue", oct_sub(0, 0, 4.4, lambda d: .4 * d if d < 0 else 2.2 * d if d < 1.6 else 3.52 + (d - 1.6) * 3.6, 1), t=.4); finial(Frame(0, yl + 17, 0), 1.6); flag(0, yl + 18, 0, 60, 28)
    bell(Frame(0, yl + 3, 0), 1.6, False)
    # vnútro: sála
    for x in (-6, 6):
        for z in (-6, 0, 6): column(x, z, 1, 6, r=6)
    desk_hall(-2, -4, -1, "POISTKY", npcs=2); desk_hall(-2, 1, 4, "ŠKODY", npcs=2)
    stairs(4, 1, -3, "w", 7)
    for j in range(N): stairs(3, y0 + j * 5, -5, "w", 5)
    stairs(4, yt, -5, "w", 6)
    lift(-5, -5, [1, *(y0 + j * 5 for j in range(N)), yt, yl])
    r = Room(-9, -1, 9, 9, 1, 6, "Verejná sála"); panel(Frame(-7, 1, 3, "e"), "insurance_table", 3, 1); panel(Frame(7, 1, 3, "w"), "contract_table", 3, 1); r.put(lambda f: bench(f, 2), 2, 1, n=4); r.put(lambda f: plant(f, 5), 1, 1, n=4); r.rug(3)
    k = Room(-9, -9, 9, -5, 1, 6, "Zázemie a archív"); archive(k); fill_rest(k, 2)
    PL = ((mail, "Podateľňa"), (office, "Poistky majetku"), (office, "Likvidácia škôd"), (maproom, "Mapa rizík"), (archive, "Archív zmlúv"), (board, "Zasadačka predstavenstva"))
    got = {}
    for j, (fn, nm) in enumerate(PL):
        q = Room(-5, -4, 5, 5, y0 + j * 5, 4, nm); fn(q); fill_rest(q, 2); got[nm] = q
    h = Room(-5, -4, 5, 5, yt, 5, "Riaditeľ za hodinami"); office(h, True); fill_rest(h, 2)
    telescope(Frame(4, yl, 4)); telescope(Frame(-4, yl, 4)); LAMP[0] = "globe"; hanging_lamp(Frame(2, yl + 4, 2), 0); hanging_lamp(Frame(-2, yl + 4, 2), 0)
    street(-14, 11, 14, 20); fill(-14, -1, -12, -11, -1, 10, PAVE); fill(11, -1, -12, 14, -1, 10, PAVE)
    both(lambda: (lamp_post(5, 0, 16), lamp_post(13, 0, 16), bed(7, 17, 12, 19), cypress(13, 5), cypress(13, -4), tree(20, 8), tree(19, -9)))
    outside("ext", "Celá veža", 66, 24, 32, .08)
    outside("ext2", "Vstup z ulice", 16, 24, -24, .02, at=(0, 7, 10))
    outside("top", "Hodiny a hliadka", 28, 16, -32, .22, at=(0, yt + 10, 0))
    peek(r, "in1", "Verejná sála"); peek(got["Mapa rizík"], "in2"); peek(h, "in3")
    look("in4", "Výťah: svietiaci blok v podlahe", (-1.4, y0 + 2.8, -1.2), (-4.6, y0 + .2, -4.8), 75)
