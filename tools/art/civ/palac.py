#!/usr/bin/env python3
"""Štýl „Hlavné mesto“ (zameranie capital): 28 budov osady zo stavebnice podnikov Economy, podľa Banky s kupolou, Bankovej centrály, Paláca
poisťovne, Presklenej pasáže, Klubu investorov a Dvojvežového sídla. Vlastné návrhy REALMS, bez plánov MineColonies.

Použitie (tvary podnikov si drží stavebnica Economy, preto najprv ona):
  python3 tools/art/podniky/main.py /tmp/podniky --mod
  python3 tools/art/civ/palac.py /tmp/podniky [budova …]
Doterajšie tvary si nechajú číslo a nové sa pridajú na koniec sady, takže postavené podniky vo svete ostanú, ako sú.
Po každom prepočte podnikov (`podniky/plany.py`) treba spustiť aj toto.
"""
import json, os, subprocess, sys
from pathlib import Path
ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / "tools/art/podniky"))
import lib, interier, plany
from lib import *
from interier import *
from lib import _full

TEX, WQ, WS = "minecraft:block/quartz_block_bottom", "smooth_quartz", "smooth_sandstone"
FACE = sada.FACE
FLOOR = checker("smooth_quartz", "polished_blackstone")
STAVBY = {}
C5 = 17                                # poradie poslednej budovy z C5 v STAVBY
DVERE = 0                              # rad steny s hlavným vchodom (x = 0)
_rng = lambda a, b: range(min(a, b), max(a, b) + 1)


def stavba(fn):
    STAVBY[fn.__name__] = fn
    return fn


# ---------------------------------------------------------------- spoločné časti domu
def telo(x0, z0, x1, z1, hs, wall=WQ, ground=FLOOR, gate=(), corner=True):
    """Sokel, múry, stropy, nárožia, medziposchodové rímsy a zlatá hlavná rímsa. Vracia steny, úrovne podláh a výšku nad stropom."""
    global DVERE
    DVERE = z1
    ys, T = levels(x0, z0, x1, z1, hs, wall, ground=ground, fit=False)
    fs = faces(x0, z0, x1, z1, 1)
    plinth(fs, 10, 3, gaps=gate)
    if corner: quoins(fs, T - 2, d=2)
    for y in ys[1:]: band(fs, (y - 2) * 16 + 4, 6, .7)
    band(fs, (T - 1) * 16 - 22, 14, 1.35, gold=True, dent=True)
    return fs, ys, T


def okna(g, L, y, w, h, idx, hood="flat", box=False):
    """Okná súmerne podľa stredu steny; idx = ľavé okraje v ľavej polovici."""
    for i in sorted({j for i in idx for j in (i, L - i - w)}): window(g.at(i, y - 1, 0), w, h, hood=hood, box=box)


def manzarda(x0, z0, x1, z1, T, vik=(), low=False):
    """Bridlicová manzarda; vik = (strana, poloha). low = nižšia pre prízemné domy. Schody do podkrovia až po nej, inak by strecha zamurovala ich otvor."""
    if low: M = lambda d: min(5.5, 1.9 + 1.6 * d if d < 0 else (d + .9) / .425 if d < .8 else 4 + (d - .8) / 1.7)
    else: M = lambda d: min(7, 2.65 + 2.2 * d if d < 0 else (d + .9) / .34 if d < .8 else 5 + (d - .8) / 1.6)
    smooth(T, "slate", sub(x0, z0, x1, z1, None, 1, 1, 0, M))
    fs = faces(x0, z0, x1, z1, T + (2 if low else 3))
    for k, i in vik: dormer(fs[k][0].at(i, 0, 0))


def atika(x0, z0, x1, z1, T, every=4):
    """Plochá strecha zo svetlého kameňa so zábradlím a podstavcami."""
    fill(x0, T - 1, z0, x1, T - 1, z1, lambda x, y, z: "smooth_stone" if x in (x0, x1) or z in (z0, z1) else "polished_andesite")
    for k, (g, L) in faces(x0, z0, x1, z1, T).items():
        for i in range(0, L, every): pedestal(g.at(i, 0, 0), ball=i % (2 * every) == 0)
        balustrade(g, L * 16)


def predpolie(x0, x1, z, w=1, d=3):
    """Dlažba pred domom, živý plot, záhony a lampy. z = prvý rad pred stenou."""
    fill(x0, -1, z, x1, -1, z + d - 1, PAVE)
    for a, b in ((x0, -w - 2), (w + 2, x1)):
        if b - a >= 2:
            if (a, 0, z) not in blocks: hedge(a, z, b, z)
    for x in (-w - 2, w + 2): parts.lamp_post(x, 0, z + d - 1)


def pult(f, n):
    """Výčapný a jedálenský pult s mramorovou doskou (bez bankovej mreže)."""
    W = n * 16
    f.box(0, 0, 3, W, 2, 14, "marble_dark"); f.box(0, 2, 4, W, 14, 13, DOK); f.box(-1, 14, 2, W + 1, 16, 15, "marble"); f.box(-1, 13, 3, W + 1, 14, 14, "gold")
    for i in range(n): f.box(i * 16 + 2, 4, 13, i * 16 + 14, 11, 13.8, SPR)


def lucerna(cx, cz, y, k=1.0):
    """Presvetlená vežička s medenou kupolou na hrebeni strechy."""
    fill(cx - 1, y - 2, cz - 1, cx + 1, y - 1, cz + 1, WQ)
    cyl(cx, cz, y, 0, 6, 26, Q); cyl(cx, cz, y, 6, 30, 16, "glass_warm", em=8)
    for a in range(8):
        t = math.tau * a / 8
        Frame(cx, y, cz).box(8 + math.cos(t) * 18 - 2.5, 6, 8 + math.sin(t) * 18 - 2.5, 8 + math.cos(t) * 18 + 2.5, 30, 8 + math.sin(t) * 18 + 2.5, Q)
    cyl(cx, cz, y, 30, 35, 26, Q); dome(cx, cz, y + 2, 22, 24, ribs=8, t=22, c=(8, 8)); finial(Frame(cx, y + 3, cz), 1.2)


def kupola(y):
    """Medená kupola Banky s kupolou: tambur s dvanástimi oknami, rebrá, lucerna a zástava. y = prvý voľný blok nad strechou."""
    for x in range(-8, 9):
        for z in range(-8, 9):
            r = math.hypot(x, z)
            for q in (y - 2, y - 1): put(x, q, z, AIR if r < 5.9 else WQ)
    cyl(0, 0, y - 2, 0, 32, 100, "cream", 94); cyl(0, 0, y, 0, 8, 124, Q, 94); cyl(0, 0, y, 8, 14, 118, QL, 94)
    n = len(kit.boxes)
    cyl(0, 0, y, 14, 84, 110, "lime", 94)
    ring = [(8 + math.cos(math.tau * a / 24), 8 + math.sin(math.tau * a / 24), math.tau * a / 24) for a in range(24)]
    for a in range(0, 24, 2):
        t = ring[a][2]
        x, z = 8 + math.cos(t) * 102, 8 + math.sin(t) * 102
        carve(n, x - 11, y * 16 + 26, z - 11, x + 11, y * 16 + 70, z + 11)
    F = Frame(0, y, 0)
    for a in range(12):
        t = math.tau * a / 12
        x, z = 8 + math.cos(t) * 101, 8 + math.sin(t) * 101
        wx, wz = (8 if abs(math.cos(t)) < .7 else .5), (8 if abs(math.sin(t)) < .7 else .5)
        F.box(x - wx, 26, z - wz, x + wx, 70, z + wz, "glass")
        t += math.tau / 24
        x, z = 8 + math.cos(t) * 113, 8 + math.sin(t) * 113
        F.box(x - 5, 14, z - 5, x + 5, 18, z + 5, QL); F.box(x - 3.5, 18, z - 3.5, x + 3.5, 78, z + 3.5, Q)
        F.box(x - 4.5, 74, z - 4.5, x + 4.5, 77, z + 4.5, "gold"); F.box(x - 5, 78, z - 5, x + 5, 84, z + 5, QL)
    cyl(0, 0, y + 5, 4, 10, 122, Q, 90); cyl(0, 0, y + 5, 10, 14, 126, QL, 90); cyl(0, 0, y + 5, 14, 16, 120, "gold", 90)
    dome(0, 0, y + 6, 114, 112, inner="blue", ribs=12, top=20)
    cyl(0, 0, y + 12, 8, 14, 28, Q); cyl(0, 0, y + 12, 14, 44, 16, "glass_warm", em=8)
    for a in range(8):
        t = math.tau * a / 8
        Frame(0, y + 12, 0).box(8 + math.cos(t) * 18 - 2.5, 14, 8 + math.sin(t) * 18 - 2.5, 8 + math.cos(t) * 18 + 2.5, 44, 8 + math.sin(t) * 18 + 2.5, Q)
    cyl(0, 0, y + 12, 44, 49, 26, Q); dome(0, 0, y + 15, 22, 24, ribs=8, t=22, c=(8, 8)); finial(Frame(0, y + 16, 0), 1.2); flag(0, y + 17, 0, 60, 26)


def portikus(x, z, y1, xs):
    """Stĺpový predsieň: podlaha, stĺpy, architráv a terasa so zábradlím vo výške y1 + 1. z = rad stĺpov, x = polovičná šírka."""
    fill(-x, 0, z - 1, x, 0, z, "polished_andesite")
    for a in range(-x, x + 1): put(a, 0, z + 1, "polished_andesite_slab[type=bottom]")
    for a in xs: column(a, z, 1, y1 - 1, r=5.5)
    fill(-x, y1, z - 1, x, y1, z, WQ)
    q, W = Frame(-x, y1, z), (2 * x + 1) * 16
    q.box(-3, 2, -18, W + 3, 10, 19, Q); q.box(-5, 10, -18, W + 5, 16, 22, QL); q.box(-3, 0, -18, W + 3, 2, 18, "gold")
    balustrade(Frame(-x, y1 + 1, z), W); balustrade(Frame(x, y1 + 1, z, "e"), 32); balustrade(Frame(-x, y1 + 1, z - 1, "w"), 32)
    return q


def presklena(f, L, y, h, mull=2):
    """Čierno-zlatá presklená stena ako na Pasáži: f = ľavý dolný blok, L × h blokov."""
    for i in range(L):
        for j in range(y, y + h): f.put(i, j, 0, AIR)
    a, b, W = y * 16, (y + h) * 16, L * 16
    f.box(0, a, 7, W, a + 10, 12, "iron_dark"); f.box(0, a + 10, 8, W, b, 9, "glass")
    for i in range(0, L + 1, mull):
        x = min(max(i * 16, 2), W - 2)
        f.box(x - 2, a, 5, x + 2, b, 14, "iron_dark"); f.box(x - .8, a + 12, 14, x + .8, b - 6, 15, "gold")
    f.box(0, b - 4, 5, W, b, 16, "iron_dark"); f.box(0, b - 5.5, 5, W, b - 4, 17, "gold")
    f.box(0, a + 40, 7, W, a + 41.4, 10.4, "iron_dark")


def klenba(x0, x1, z0, z1, y, rise=64):
    """Sklená valená klenba so zlatým hrebeňom a presklenými čelami (Presklená pasáž)."""
    barrel(x0, x1, z0, z1, y, rise)
    W, n = (x1 - x0 + 1) * 16, rise // 4
    for g in (Frame(x0, y, z1), Frame(x1, y, z0, "n")):
        for k in range(n):
            w = W / 2 * math.sqrt(1 - (k / n) ** 2)
            g.box(W / 2 - w, k * 4, 8, W / 2 + w, k * 4 + 4, 9, "glass")
        for i in range(1, x1 - x0 + 1):
            t = rise * math.sqrt(max(0, 1 - ((i * 16 - W / 2) / (W / 2)) ** 2))
            g.box(i * 16 - .8, 0, 7, i * 16 + .8, t, 10, "iron_dark")
        g.box(0, 0, 6, W, 3, 12, "iron_dark")


# ---------------------------------------------------------------- zariadenie
def blok(name):
    return lambda f: f.put(0, 0, 0, f"realms_civilization:{name}[facing={FACE[f.f]}]")


def praca(r, name, n=1, sides="nwes", mid=True):
    if r.put(blok(name), 1, 1, n=n, mid=mid, sides=sides) < n: raise SystemExit(f"{r.name}: nie je miesto na {name}")


def postel(f):
    a, b = FACE[sada.OPP[f.f]], FACE[f.f]
    f.put(0, 0, 0, f"green_bed[facing={a},part=head]"); f.put(0, 0, 1, f"green_bed[facing={a},part=foot]"); f.put(1, 0, 0, f"chest[facing={b}]")


def spalna(r, n, sides="swen"):
    if r.put(postel, 2, 1, 2, n=n, sides=sides) < n: raise SystemExit(f"{r.name}: nezmestí sa {n} postelí")
    r.put(lambda f: ledger_shelf(f, 2, 3, r.y), 2, 3); interier._paint(r, ("land", "house", "portrait"), 2); r.put(lambda f: plant(f, 3), 1, 1, n=2); r.rug()


def domov(r):
    """Prízemie domu: kuchynský kút, jedálenský stôl, kozub a kreslá."""
    praca(r, "home_book", sides="wen", mid=False)
    r.put(lambda f: fireplace(f, r.h), 3, r.h, 2, mid=True, sides="ewn")
    r.put(lambda f: (f.put(0, 0, 0, f"smoker[facing={FACE[f.f]},lit=false]"), f.put(1, 0, 0, "barrel[facing=up]"), f.put(2, 0, 0, "water_cauldron[level=3]"), f.put(1, 1, 0, "potted_fern")), 3, 2, sides="wen")
    r.centre(1, 3, lambda g: (chair(g), round_table(g.at(0, 0, 1), 9), chair(Frame(*g.cell(0, 0, 2), sada.OPP[g.f]))), "s")
    r.put(lambda f: armchair(f), 1, 1, n=2, sides="ew"); r.put(lambda f: ledger_shelf(f, 2, 3, 5), 2, 3); interier._paint(r, ("land", "ship", "portrait"), 2); r.put(lambda f: plant(f, 1), 1, 1, n=2, sides="sewn"); r.rug()


def stolovanie(r, n=3):
    """Stoly so stoličkami pre hostí."""
    for i in range(n):
        r.centre(3, 1, lambda g: (chair(Frame(g.x, g.y, g.z, "e")), round_table(g.at(1, 0, 0), 9, ("papers", "lamp")[i % 2]), chair(Frame(*g.cell(2, 0, 0), "w"))), "s")


def _skupina(i, big):
    """Voľné plochy domov osady vypĺňa posedenie, zeleň a lavice, nie váhy a glóbusy z kancelárií."""
    def seats(g):
        round_table(g, 9, ("papers", "lamp")[i % 2])
        for dx, fc in ((-1, "e"), (1, "w")): (armchair if i % 2 else chair)(Frame(g.x + dx, g.y, g.z, fc))
    return (seats, lambda g: plant(g, i), lambda g: bench(Frame(g.x - 1, g.y, g.z, "s"), 2))[i % 3]


interier._group = _skupina
_busy = interier.busy


def busy(c):
    """Nábytok smie stáť aj pod oknom: vnútorný parapet okna v bunke miestnosti nie je prekážka."""
    return _busy(c) and not (c in sada.items and sada.items[c][0] == "biz_window" and c not in blocks)


interier.busy = busy


# ---------------------------------------------------------------- budovy
@stavba
def house():
    """Mestský dom: prízemie a manzarda s tromi posteľami."""
    fs, ys, T = telo(-6, -5, 6, 5, (5,), WS, "spruce_planks", (("s", 78, 130),))
    f = fs["s"][0]
    arch(f.at(5, 0, 0), 3, 4, TEX, "door"); okna(f, 13, 2, 2, 3, (2,), "gable", True)
    for k in "ew": okna(fs[k][0], 11, 2, 2, 3, (2,))
    okna(fs["n"][0], 13, 3, 2, 2, (2,))
    manzarda(-6, -5, 6, 5, T, [("s", 2), ("s", 9), ("n", 2), ("n", 9), ("e", 4), ("w", 5)], low=True)
    stairs(-3, 1, -4, "e", 6)
    chimney(-5, -1, T + 2, T + 8)
    A = Room(-5, -4, 5, 4, T, 4, "Podkrovie")
    lucerna(0, 0, T + 6)
    R = Room(-5, -4, 5, 4, 1, 5, "Prízemie"); domov(R); spalna(A, 3); wall_lamp(Frame(-3, 3, 6)); wall_lamp(Frame(3, 3, 6))
    predpolie(-6, 6, 6)


@stavba
def large_house():
    """Mestský palác: dve podlažia, stĺpový balkón, manzarda; päť postelí."""
    fs, ys, T = telo(-8, -6, 8, 6, (5, 4), WS, FLOOR, (("s", 110, 162),))
    f = fs["s"][0]
    arch(f.at(7, 0, 0), 3, 4, TEX, "door"); arch(f.at(7, 6, 0), 3, 4, TEX, "glass")
    okna(f, 17, 2, 2, 3, (1, 4), "flat"); okna(f, 17, 8, 2, 3, (1, 4), "gable", True)
    for k in "ew":
        for y in (2, 8): okna(fs[k][0], 13, y, 2, 3, (2, 5))
    for y in (3, 8): okna(fs["n"][0], 17, y, 2, 2 if y < 5 else 3, (2, 6))
    portikus(3, 8, 6, (-3, 3))
    manzarda(-8, -6, 8, 6, T, [("s", 3), ("s", 12), ("n", 3), ("n", 12), ("e", 5), ("w", 6)])
    stairs(-5, 1, -5, "e", 6)
    stairs(5, 7, -5, "w", 5)
    A = Room(-7, -5, 7, 5, T, 5, "Podkrovie")
    lucerna(0, 0, T + 7); both(lambda: chimney(7, -3, T + 3, T + 9))
    domov(Room(-7, -5, 7, 5, 1, 5, "Prízemie"))
    U = Room(-7, -5, 7, 5, 7, 4, "Poschodie"); spalna(U, 3); fill_rest(U, 2); spalna(A, 2)
    both(lambda: wall_lamp(Frame(2, 3, 7))); predpolie(-8, 8, 7, 3, 4)


@stavba
def builder():
    """Stavebný úrad: presklená dielňa dole, kresliareň pod medenou manzardou."""
    fs, ys, T = telo(-7, -5, 7, 5, (5,), WQ, FLOOR, (("s", 0, 240),))
    f = fs["s"][0]
    presklena(f.at(1, 0, 0), 5, 0, 5); presklena(f.at(9, 0, 0), 5, 0, 5); arch(f.at(6, 0, 0), 3, 4, TEX, "door")
    sign(f.at(4, 4, 0), 112, "STAVBY", 1, 8, z=18)
    for k in "ew": okna(fs[k][0], 11, 2, 2, 3, (2,), "flat")
    okna(fs["n"][0], 15, 3, 2, 2, (2,))
    manzarda(-7, -5, 7, 5, T, [("s", 3), ("s", 10), ("n", 3), ("n", 10), ("e", 4), ("w", 5)], low=True)
    stairs(-3, 1, -4, "e", 6)
    chimney(5, -3, T + 2, T + 8)
    A = Room(-6, -4, 6, 4, T, 4, "Podkrovie")
    R = Room(-6, -4, 6, 4, 1, 5, "Dielňa"); praca(R, "drafting_table", sides="we")
    for s in ("stonecutter[facing=%s]", "crafting_table", "cartography_table", "barrel[facing=up]"): R.put(lambda f: f.put(0, 0, 0, s % FACE[f.f] if "%" in s else s), 1, 2, sides="ewn")
    interier._small_desk(R); R.put(lambda f: ledger_shelf(f, 2, 3, 2), 2, 3); interier._paint(R, ("map", "house"), 2); fill_rest(R, 2)
    board(A); A.put(lambda f: ledger_shelf(f, 2, 3, 4), 2, 3, n=2)
    predpolie(-7, 7, 6)


@stavba
def warehouse():
    """Mestský sklad: vysoká hala s pilastrami a sklenou klenbou podľa Pasáže."""
    fs, ys, T = telo(-10, -7, 10, 7, (7,), WQ, checker("polished_andesite", "smooth_stone"), (("s", 126, 210), ("n", 126, 210)))
    for k in "sn":
        g = fs[k][0]
        arch(g.at(8, 0, 0), 5, 6, TEX, "door"); okna(g, 21, 4, 2, 3, (2, 5), "flat")
    for k in "ew": okna(fs[k][0], 15, 5, 2, 3, (2, 6), "flat")
    for k, xs in (("s", (1, 4, 7, 13, 16, 19)), ("n", (1, 4, 7, 13, 16, 19)), ("e", (1, 5, 9, 13)), ("w", (1, 5, 9, 13))):
        for i in xs: pilaster(fs[k][0].at(i, 0, 1), 6, w=8, d=3, gold=True)
    sign(fs["s"][0].at(8, 6, 0), 80, "SKLAD", 1, 2, z=20)
    atika(-10, -7, 10, 7, T)
    fill(-4, T - 1, -5, 4, T - 1, 5, AIR); klenba(-4, 4, -5, 5, T)
    for s_ in (-1, 1):
        for z in _rng(-5, 5):
            for y in (1, 2): put(9 * s_, y, z, "realms_civilization:storage_shelf")
    R = Room(-9, -6, 9, 6, 1, 7, "Hala")
    praca(R, "warehouse", sides="ns", mid=False)
    for x in (-5, 5):
        for z in (-3, 0, 3): put(x, 1, z, "barrel[facing=up]"); put(x, 1, z + 1, "hay_block[axis=y]"); put(x, 2, z, "barrel[facing=up]")
    R.put(lambda f: filing(f, 2, 2), 2, 2, n=2, sides="ns"); interier._small_desk(R)
    both(lambda: wall_lamp(Frame(3, 4, 8))); predpolie(-10, 10, 8, 2)


@stavba
def town_hall():
    """Radnica: ústredná sála pod medenou kupolou, stĺpový portikus so štítom, úrady v krídlach."""
    fs, ys, T = telo(-11, -8, 11, 8, (5, 4), WQ, "smooth_quartz", (("s", 150, 218),))
    for x in range(-6, 7):
        for z in range(-6, 7):
            r = math.hypot(x, z)
            if 5.6 < r < 6.6: put(x, 0, z, "polished_blackstone")
            elif r <= 5.6: put(x, 0, z, ("dark_prismarine", "smooth_quartz")[int((math.atan2(z, x) + math.pi) / math.tau * 16) % 2] if r > 1.5 else "waxed_cut_copper")
            if r < 4.6: put(x, 6, z, AIR)
    f = fs["s"][0]
    arch(f.at(10, 0, 0), 3, 5, TEX, "door"); arch(f.at(10, 6, 0), 3, 4, TEX, "glass")
    for y in (2, 8):
        hood = "flat" if y < 5 else "gable"
        okna(f, 23, y, 2, 3, (2, 5), hood); okna(fs["n"][0], 23, y, 2, 3, (3, 7), hood)
        for k in "ew": okna(fs[k][0], 17, y, 2, 3, (2, 6), hood)
    atika(-11, -8, 11, 8, T)
    # portikus na výšku dvoch podlaží
    fill(-6, 0, 9, 6, 0, 11, "polished_andesite")
    for a in range(-6, 7): put(a, 0, 12, "polished_andesite_slab[type=bottom]")
    for x in (-5, -2, 2, 5): column(x, 11, 1, T - 4, r=5.5)
    fill(-6, T - 3, 9, 6, T - 2, 11, WQ); c = Frame(-6, T - 3, 11)
    c.box(-3, 0, -32, 211, 2, 18, "gold"); c.box(-3, 2, -32, 211, 20, 17, Q); cornice(c, 0, 208, 18, depth=12, gold=True)
    sign(c.at(2, 0, 0), 144, "RADNICA", 1, 4, z=17)
    for i in range(8): c.box(4 + i * 12, 34 + i * 5, 0, 204 - i * 12, 39 + i * 5, 17, QL); c.box(i * 12, 38 + i * 5, 0, 14 + i * 12, 42 + i * 5, 23, Q); c.box(194 - i * 12, 38 + i * 5, 0, 208 - i * 12, 42 + i * 5, 23, Q)
    fill(-6, T - 1, 9, 6, T - 1, 10, WQ)
    im = Image.new("L", (26, 18)); d = ImageDraw.Draw(im)
    d.polygon([(1, 13), (0, 3), (7, 9), (13, 0), (19, 9), (25, 3), (24, 13)], fill=255); d.rectangle([2, 15, 23, 17], fill=255)
    c.relief(im, 91, 62, 17, 19.5, "gold")
    kupola(T); chandelier(Frame(0, T + 1, 0), 32, 110)
    # galéria okolo sály
    Y, hole = 7, {(x, z) for x in range(-6, 7) for z in range(-6, 7) if math.hypot(x, z) < 4.6}
    for x, z in hole:
        for k, (a, b) in interier._D.items():
            if (x + a, z + b) not in hole: railing(Frame(x + a, Y, z + b, sada.OPP[k]), 16, z0=8)
    for x in (-4, 4):
        for z in (-4, 4): column(x, z, 1, 5, r=6)
    both(lambda: (partition(7, -7, 7, 7, 1, 5, ((7, 0), (7, 1)), "stripped_dark_oak_wood"), partition(7, -7, 7, 7, 7, 4, ((7, 0),), "stripped_dark_oak_wood")))
    stairs(-3, 1, -7, "e", 6)
    put(0, 1, 6, AIR)
    H = Room(-6, -6, 6, 7, 1, 5, "Sála pod kupolou")
    H.put(lambda f: bench(f, 2), 2, 1, n=4, sides="ew")
    put(0, 1, -5, "realms_civilization:town_hall[facing=south]"); rug(-1, -3, 1, 6, 1)
    interier.office(Room(8, -7, 10, 7, 1, 5, "Matrika")); archive(Room(-10, -7, -8, 7, 1, 5, "Kronika"))
    interier.office(Room(8, -7, 10, 7, 7, 4, "Starosta")); interier.office(Room(-10, -7, -8, 7, 7, 4, "Rada")); G = Room(-6, -7, 6, 7, 7, 4, "Galéria"); G.put(lambda f: plant(f, 3), 1, 1, n=4, sides="ewsn")
    predpolie(-11, 11, 9, 6, 4)


@stavba
def forester():
    """Horáreň: pavilón so zvonovou medenou strechou Paláca a otvorený prístrešok na drevo."""
    fs, ys, T = telo(-5, -6, 5, 3, (5,), WS, "spruce_planks", (("s", 62, 114),))
    f = fs["s"][0]
    arch(f.at(4, 0, 0), 3, 4, TEX, "door"); okna(f, 11, 2, 2, 3, (1,), "gable")
    okna(fs["n"][0], 11, 2, 2, 3, (2,)); okna(fs["w"][0], 10, 2, 2, 3, (2,)); window(fs["e"][0].at(4, 1, 0), 2, 3)
    bellp = lambda h: -.7 + h * .9 if h < 1.5 else .65 + (h - 1.5) * .22 if h < 5 else 1.42 + (h - 5) ** 1.35 * .62
    roof(-5, -6, 5, 3, T, 9, bellp, ("cop_roof", "cop_roof2"), core="waxed_oxidized_cut_copper")
    L0 = Frame(0, T + 8, -2); L0.box(-10, 0, -2, 26, 6, 34, Q); L0.box(-4, 6, 4, 20, 32, 28, "glass_warm", 10)
    for x in (-6, 18):
        for z in (2, 26): L0.box(x, 6, z, x + 4, 32, z + 4, Q)
    L0.box(-9, 32, -1, 25, 36, 33, Q); L0.box(-6, 36, 2, 22, 41, 30, "cop_roof"); L0.box(-1, 41, 7, 17, 47, 25, "cop_roof2"); L0.box(4, 47, 12, 12, 53, 20, "cop_roof"); L0.oct(8, 16, 4, 53, 62, "gold")
    # prístrešok na drevo
    fill(6, -1, -5, 9, 0, 2, "polished_andesite")
    for z in (-5, -2, 1): column(9, z, 1, 3, r=5)
    fill(6, 4, -5, 9, 4, 2, WQ); q = Frame(9, 4, 2, "e"); q.box(-3, 0, 0, 131, 2, 18, "gold"); q.box(-3, 2, 0, 131, 10, 19, Q); q.box(-5, 10, 0, 133, 16, 22, QL); balustrade(Frame(9, 5, 2, "e"), 128)
    for z, y in ((-5, 1), (-4, 1), (-3, 1), (-5, 2), (-4, 2), (0, 1), (1, 1)): fill(7, y, z, 8, y, z, "spruce_log[axis=x]")
    R = Room(-4, -5, 4, 2, 1, 5, "Izba horára"); praca(R, "sawhorse", sides="we")
    R.put(lambda f: fireplace(f, 5), 3, 5, 2, mid=True, sides="nwe"); R.put(postel, 2, 1, 2); interier._small_desk(R); interier._paint(R, ("land",), 2); R.put(lambda f: ledger_shelf(f, 2, 3, 1), 2, 3); R.rug()
    predpolie(-5, 5, 4)


@stavba
def farm():
    """Statok: sýpka s veľkou bránou pod manzardou, izba čeľade a skleník na boku."""
    fs, ys, T = telo(-8, -5, 8, 5, (5,), WS, checker("polished_andesite", "smooth_stone"), (("s", 94, 178),))
    f = fs["s"][0]
    arch(f.at(6, 0, 0), 5, 5, TEX, "door"); okna(f, 17, 2, 2, 3, (2,), "gable", True)
    okna(fs["n"][0], 17, 3, 2, 2, (3,)); okna(fs["w"][0], 11, 2, 2, 3, (2,))
    manzarda(-8, -5, 8, 5, T, [("s", 3), ("s", 12), ("n", 3), ("n", 12), ("w", 5)], low=True); lucerna(0, 0, T + 6)
    stairs(-3, 1, -4, "e", 6)
    chimney(-7, -2, T + 2, T + 8)
    A = Room(-7, -4, 7, 4, T, 4, "Podkrovie")
    # skleník
    fill(9, -1, -4, 13, 0, 4, "stone_bricks"); fill(10, 0, -3, 12, 0, 3, "polished_andesite")
    fill(9, 1, -4, 13, 3, 4, AIR); put(8, 1, 0, AIR); put(8, 2, 0, AIR)
    for k, (g, L) in faces(9, -4, 13, 4, 1).items():
        if k != "w": presklena(g, L, 0, 3)
    klenba(9, 13, -4, 4, 4, 40)
    for z in _rng(-3, 3):
        if z: put(12, 1, z, "composter[level=8]" if z % 3 == 0 else ("potted_fern", "potted_azalea_bush", "potted_red_tulip")[z % 3]); put(10, 1, z, "hay_block[axis=y]") if abs(z) == 3 else None
    R = Room(-7, -4, 7, 4, 1, 5, "Sýpka"); praca(R, "granary", sides="we")
    for x, z in ((-6, -3), (-6, -2), (-5, -3), (6, -3), (6, -2), (5, -3)): put(x, 1, z, "hay_block[axis=y]")
    put(-6, 2, -3, "hay_block[axis=y]"); put(6, 2, -3, "hay_block[axis=y]")
    R.put(lambda f: (f.put(0, 0, 0, "barrel[facing=up]"), f.put(0, 1, 0, "barrel[facing=up]"), f.put(1, 0, 0, "barrel[facing=up]")), 2, 2, n=3); R.put(lambda f: buckets(f, 2), 2, 3)
    spalna(A, 1); A.put(lambda f: fireplace(f, 4), 3, 4, 2, sides="ew"); fill_rest(A, 3)
    predpolie(-8, 8, 6, 3)


@stavba
def kitchen():
    """Mestská kuchyňa: polkruhový stĺpový portikus Klubu investorov, jedáleň a kuchyňa, hore salónik."""
    fs, ys, T = telo(-8, -6, 8, 6, (5, 4), WQ, FLOOR, (("s", 110, 162),))
    f = fs["s"][0]
    arch(f.at(7, 0, 0), 3, 4, TEX, "door"); arch(f.at(7, 6, 0), 3, 4, TEX, "door", trim="lime")
    okna(f, 17, 2, 2, 3, (1,), "gable"); okna(f, 17, 8, 2, 3, (1, 4), "flat", True)
    for k in "ew":
        for y in (2, 8): okna(fs[k][0], 13, y, 2, 3, (2, 5), "gable" if y < 5 else "flat")
    for y in (3, 8): okna(fs["n"][0], 17, y, 2, 2 if y < 5 else 3, (2, 6))
    # polkruhový portikus so štyrmi stĺpmi a balkónom
    n0 = len(kit.boxes)
    for y0, y1, r, t in ((0, 8, 84, "minecraft:block/stone_bricks"), (8, 16, 76, "minecraft:block/stone_bricks")): cyl(0, 7, 0, y0, y1, r, t, 0, 4, (8, 0))
    for y0, y1, r, t in ((0, 4, 70, QL), (4, 14, 68, Q), (14, 16, 72, "gold")): cyl(0, 7, 6, y0, y1, r, t, 0, 4, (8, 0))
    carve(n0, -200, -16, 0, 200, 400, 7 * 16)
    for a in (15, 55, 125, 165):
        t = math.radians(a); x, z = math.cos(t) * 60, math.sin(t) * 60 - 8

        class O(Frame):
            def box(self, p, q, r, s, u, v, *w): Frame.box(self, p + x, q, r + z, s + x, u, v + z, *w)
        c = O(0, 1, 7); H = 80
        c.oct(8, 8, 9, 0, 4, Q); c.oct(8, 8, 7.5, 4, 8, QL); c.oct(8, 8, 6, 8, H - 18, "minecraft:block/quartz_pillar"); c.oct(8, 8, 7, H - 20, H - 18, "gold"); c.oct(8, 8, 7.5, H - 18, H - 8, QL); c.oct(8, 8, 9.5, H - 8, H, Q)
    n1 = len(kit.boxes)
    cyl(0, 7, 7, 0, 3, 68, Q, 62, 4, (8, 0)); cyl(0, 7, 7, 12, 15, 69, Q, 61, 4, (8, 0))
    for a in range(5, 180, 9): t = math.radians(a); x, z = 8 + math.cos(t) * 65, math.sin(t) * 65; Frame(0, 7, 7).box(x - 1.6, 3, z - 1.6, x + 1.6, 12, z + 1.6, QL)
    carve(n1, -200, 0, 0, 200, 400, 7 * 16)
    sign(f.at(5, 4, 0), 112, "KUCHYŇA", 1, 6, z=17)
    both(lambda: chimney(6, -4, T, T + 3)); fill(-2, T, -2, 2, T + 2, 2, lambda x, y, z: WQ if max(abs(x), abs(z)) == 2 or y == T + 2 else AIR); fill(-1, T - 1, -1, 1, T + 1, 1, AIR)
    for k, (g, L) in faces(-2, -2, 2, 2, T).items(): window(g.at(1, 0, 0), 3, 2, hood=None); cornice(g, 0, 80, 34, depth=8, gold=True)
    dome(0, 0, T + 3, 44, 40, ribs=8); finial(Frame(0, T + 5, 0).at(0, 0, 0), 1.4)
    stairs(-5, 1, -5, "e", 6); atika(-8, -6, 8, 6, T)
    R = Room(-7, -5, 7, 5, 1, 5, "Jedáleň a kuchyňa"); praca(R, "stove", sides="wen", mid=False)
    pult(Frame(-6, 1, 0), 3); R.put(lambda f: (f.put(0, 0, 0, f"smoker[facing={FACE[f.f]},lit=true]"), f.put(1, 0, 0, "water_cauldron[level=3]"), f.put(2, 0, 0, "barrel[facing=up]")), 3, 2, sides="we", n=2)
    stolovanie(R, 5); R.put(lambda f: ledger_shelf(f, 2, 3, 2), 2, 3, n=2); fill_rest(R, 2)
    U = Room(-7, -5, 7, 5, 7, 4, "Salónik"); stolovanie(U, 4); lounge(U); fill_rest(U, 3)
    fill(-8, -1, 7, 8, -1, 12, PAVE)
    for x in (-7, 7): parts.lamp_post(x, 0, 12)
    both(lambda: hedge(6, 7, 8, 7))


@stavba
def tavern():
    """Krčma: presklený výčap s markízou, štyri hosťovské izby pod manzardou."""
    fs, ys, T = telo(-9, -6, 9, 6, (5, 4), WS, "spruce_planks", (("s", 0, 304),))
    f = fs["s"][0]
    presklena(f.at(1, 0, 0), 6, 0, 5); presklena(f.at(12, 0, 0), 6, 0, 5); arch(f.at(8, 0, 0), 3, 4, TEX, "door")
    sign(f.at(6, 4, 0), 112, "KRČMA", 1, 6, z=18)
    both(lambda: awning(Frame(3, 5, 7), 96, y=8, a="blue", b=Q))
    okna(f, 19, 8, 2, 3, (2, 6), "gable", True); arch(f.at(8, 6, 0), 3, 4, TEX, "glass")
    for k in "ew":
        for y in (2, 8): okna(fs[k][0], 13, y, 2, 3, (2, 5))
    for y in (3, 8): okna(fs["n"][0], 19, y, 2, 2 if y < 5 else 3, (2, 6))
    manzarda(-9, -6, 9, 6, T, [("s", 3), ("s", 8), ("s", 14), ("n", 3), ("n", 14), ("e", 5), ("w", 6)]); both(lambda: chimney(8, -3, T + 3, T + 9))
    stairs(-5, 1, -5, "e", 6)
    stairs(6, 7, -5, "w", 5)
    A = Room(-8, -5, 8, 5, T, 5, "Podkrovie")
    R = Room(-8, -5, 8, 5, 1, 5, "Výčap")
    pult(Frame(3, 1, -1), 5); praca(R, "tap", sides="en")
    R.put(lambda f: fireplace(f, 5), 3, 5, 2, mid=True, sides="we"); R.put(lambda f: (f.put(0, 0, 0, "barrel[facing=up]"), f.put(0, 1, 0, "barrel[facing=up]")), 1, 2, n=4, sides="en")
    stolovanie(R, 6); interier._paint(R, ("ship", "land"), 2); fill_rest(R, 2)
    U = Room(-8, -5, 8, 5, 7, 4, "Hosťovské izby"); spalna(U, 2); fill_rest(U, 2); spalna(A, 2); lounge(A); fill_rest(A, 3)
    predpolie(-9, 9, 7, 1, 4)


@stavba
def brewery():
    """Pivovar: varňa za oblúkmi, deväť kadí, dve medené kupoly nad varňou."""
    fs, ys, T = telo(-9, -6, 9, 6, (7,), WQ, checker("polished_andesite", "polished_blackstone"), (("s", 126, 178),))
    f = fs["s"][0]
    arch(f.at(8, 0, 0), 3, 5, TEX, "door"); both(lambda: None)
    for i in (2, 13): arch(f.at(i, 1, 0), 4, 5, TEX, "glass", warm=True)
    for k in "ew":
        for i in (2, 8): arch(fs[k][0].at(i, 1, 0), 3, 5, TEX, "glass")
    okna(fs["n"][0], 19, 4, 2, 3, (2, 6))
    for i in (1, 7, 11, 17): pilaster(f.at(i, 0, 1), 6, w=8, d=3)
    sign(f.at(6, 6, 0), 112, "PIVOVAR", 1, 1, z=20)
    atika(-9, -6, 9, 6, T)
    for x in (-5, 5):
        cyl(x, 0, T, 0, 10, 60, Q); cyl(x, 0, T, 10, 30, 54, "lime"); cyl(x, 0, T, 30, 34, 60, Q); cyl(x, 0, T, 34, 36, 58, "gold")
        dome(x, 0, T + 2, 56, 56, ribs=8); cyl(x, 0, T + 5, 6, 12, 14, "gold"); finial(Frame(x, T + 5, 0).at(0, 0, 0), 1.6)
        for a in range(8):
            t = math.tau * a / 8
            Frame(x, T, 0).box(8 + math.cos(t) * 54 - 3, 14, 8 + math.sin(t) * 54 - 3, 8 + math.cos(t) * 54 + 3, 27, 8 + math.sin(t) * 54 + 3, "glass_warm", 8)
    chimney(-1, -5, T, T + 6, 2, 1)
    R = Room(-8, -5, 8, 5, 1, 7, "Varňa")
    for s_ in (-1, 1):
        for x in (3, 5, 7):
            if s_ * x: put(s_ * x, 1, -2, "realms_civilization:brew_vat[facing=south]")
    for x in (-5, 3, 5): put(x, 1, 1, "realms_civilization:brew_vat[facing=south]")
    R.put(lambda f: (f.put(0, 0, 0, "barrel[facing=up]"), f.put(0, 1, 0, "barrel[facing=up]"), f.put(1, 0, 0, "barrel[facing=up]")), 2, 2, n=6, sides="nwe")
    R.put(writing_desk, 2, 2); R.put(lambda f: ledger_shelf(f, 2, 3, 2), 2, 3); R.put(lambda f: plant(f, 2), 1, 1, n=2, sides="sew")
    predpolie(-9, 9, 7)


@stavba
def school():
    """Škola: dve triedy nad sebou za vysokými oblúkmi, zvonica s medenou kupolou a hodinami nad vchodom."""
    fs, ys, T = telo(-9, -6, 9, 6, (5, 5), WQ, FLOOR, (("s", 126, 178),))
    f = fs["s"][0]
    arch(f.at(8, 0, 0), 3, 4, TEX, "door")
    for i in (2, 13): arch(f.at(i, 1, 0), 4, 4, TEX, "glass", warm=True)
    okna(f, 19, 8, 2, 3, (2, 5), "gable", True); okna(f, 19, 8, 3, 3, (8,), "flat")
    for k in "ew":
        for y in (2, 8): okna(fs[k][0], 13, y, 2, 3, (2, 5))
    for y in (3, 8): okna(fs["n"][0], 19, y, 2, 2 if y < 5 else 3, (2, 6))
    for i in (1, 7, 11, 17): pilaster(f.at(i, 0, 1), 5, w=8, d=3)
    sign(f.at(6, 4, 0), 112, "ŠKOLA", 1, 8, z=18)
    manzarda(-9, -6, 9, 6, T, [("s", 3), ("s", 14), ("n", 3), ("n", 14), ("e", 5), ("w", 6)])
    stairs(-5, 1, -5, "e", 6)
    stairs(6, 7, -5, "w", 6)
    A = Room(-8, -5, 8, 5, T, 5, "Podkrovie")
    lucerna(0, 0, T + 7, 1.2); both(lambda: chimney(8, -3, T + 3, T + 9))
    def trieda(r, rows):
        for i in range(rows):
            r.centre(3, 1, lambda g: (bench(Frame(g.x, g.y, g.z, "s"), 3)), "s")
        r.put(lambda f: ledger_shelf(f, 2, 3, r.y), 2, 3, n=2); interier._paint(r, ("map", "house", "ship"), 3)
    R = Room(-8, -5, 8, 5, 1, 5, "Trieda malých"); praca(R, "teacher_desk", sides="we"); trieda(R, 4); R.put(globe, 1, 2); fill_rest(R, 2)
    U = Room(-8, -5, 8, 5, 7, 5, "Trieda veľkých"); interier._small_desk(U); trieda(U, 4); U.put(globe, 1, 2); fill_rest(U, 2)
    A.put(lambda f: ledger_shelf(f, 2, 3, 4), 2, 3, n=4); lounge(A); fill_rest(A, 3)
    predpolie(-9, 9, 7, 1, 4)


@stavba
def infirmary():
    """Ošetrovňa s kúpeľmi: stĺpový vchod, izba chorých a teplé kúpele pod sklenou klenbou."""
    fs, ys, T = telo(-9, -6, 9, 6, (5,), WQ, checker("smooth_quartz", "prismarine_bricks"), (("s", 126, 178),))
    f = fs["s"][0]
    arch(f.at(8, 0, 0), 3, 4, TEX, "door"); okna(f, 19, 2, 2, 3, (1, 4), "gable")
    for k in "ew": okna(fs[k][0], 13, 2, 2, 3, (2, 5), "flat")
    okna(fs["n"][0], 19, 2, 2, 3, (2, 6))
    portikus(3, 8, 5, (-3, 3))
    sign(f.at(5, 4, 0), 144, "OŠETROVŇA", 1, 8, z=17)
    atika(-9, -6, 9, 6, T)
    fill(2, T - 1, -4, 8, T - 1, 4, AIR); klenba(2, 8, -4, 4, T, 48)
    # kúpele: bazén so schodíkom a lemom
    fill(3, 0, -4, 7, 0, 3, "prismarine_bricks"); fill(3, -1, -4, 7, -1, 3, "dark_prismarine"); fill(4, 0, -3, 6, 0, 2, "water")
    R = Room(-8, -5, 8, 5, 1, 5, "Izba chorých a kúpele"); praca(R, "medicine_cabinet", sides="nw", mid=False)
    for z in (-3, 0, 3): put(-8, 1, z, "white_bed[facing=west,part=head]"); put(-7, 1, z, "white_bed[facing=west,part=foot]")
    interier._small_desk(R); R.put(lambda f: ledger_shelf(f, 2, 3, 2), 2, 3); interier._paint(R, ("land", "portrait"), 2); R.put(lambda f: plant(f, 3), 1, 1, n=2)
    both(lambda: wall_lamp(Frame(2, 3, 7))); wall_lamp(Frame(-2, 3, -5, "s")); wall_lamp(Frame(2, 3, -5, "s"))
    fill(-9, -1, 7, 9, -1, 10, PAVE)
    for x in (-6, 6): parts.lamp_post(x, 0, 10)
    both(lambda: hedge(5, 7, 9, 7))


@stavba
def cemetery():
    """Cintorín: kaplnka s medenou kupolou, pamätná stena v nej, hroby medzi živým plotom a cyprusmi."""
    fs, ys, T = telo(-4, -9, 4, -2, (5,), WQ, FLOOR, (("s", 46, 98),))
    f = fs["s"][0]
    arch(f.at(3, 0, 0), 3, 4, TEX, "door")
    for k in "ew": arch(fs[k][0].at(3, 1, 0), 2, 3, TEX, "glass", warm=True)
    atika(-4, -9, 4, -2, T)
    cyl(0, -6, T, 0, 10, 58, Q, c=(8, 16)); cyl(0, -6, T, 10, 30, 52, "lime", c=(8, 16)); cyl(0, -6, T, 30, 36, 58, "gold", c=(8, 16))
    dome(0, -6, T + 2, 54, 52, ribs=8, c=(8, 16)); finial(Frame(0, T + 5, -6), 1.4)
    R = Room(-3, -8, 3, -3, 1, 5, "Kaplnka"); praca(R, "memorial_stone", sides="n"); R.centre(3, 1, lambda g: bench(Frame(g.x, g.y, g.z, "s"), 3), "s"); R.put(lambda f: plant(f, 3), 1, 1, n=2)
    fill(-8, -1, -1, 8, -1, 9, "grass_block"); fill(-1, -1, -1, 1, -1, 9, PAVE)
    for s_ in (-1, 1):
        hedge(min(8 * s_, 8 * s_), -1, 8 * s_, 9); hedge(min(2 * s_, 7 * s_), 9, max(2 * s_, 7 * s_), 9)
        for x in (3, 6):
            for z in (1, 4, 7): put(x * s_, 0, z, "realms_civilization:headstone[facing=south]")
        for z in (2, 5): put(4 * s_ + s_, 0, z, "azure_bluet"); put(3 * s_, 0, z, "poppy")
        cypress(7 * s_, -4, 6)
        parts.lamp_post(2 * s_, 0, 8)


# ---------------------------------------------------------------- C5: remeslá a baňa
def dielna(L, napis, sz, name, title, T_=5, ground=None):
    """Spoločná hala remesla: tri oblúky v priečelí, vysoké okná, nápis nad vchodom. Vráti (steny, strop, miestnosť)."""
    h = L // 2; d = (L - 3) // 2
    fs, ys, T = telo(-h, -5, h, 5, (T_,), WQ, ground or checker("polished_andesite", "polished_blackstone"), (("s", d * 16 - 2, (d + 3) * 16 + 2),))
    f = fs["s"][0]
    arch(f.at(d, 0, 0), 3, 4, TEX, "door")
    for i in (1, L - 5): arch(f.at(i, 1, 0), 4, 3 if T_ < 6 else 4, TEX, "glass", warm=True)
    for k in "ew": okna(fs[k][0], 11, 2, 2, 3, (2,), "flat")
    okna(fs["n"][0], L, 2, 2, 3, (2, 5) if L > 13 else (2,))
    for i in (0, L - 1): pilaster(f.at(i, 0, 1), T_, w=8, d=3)
    sign(f.at((L - 7) // 2, 4 if T_ < 6 else 5, 0), 112, napis, 1, 8, z=18)
    return fs, T, Room(1 - h, -4, h - 1, 4, 1, T_, title)


@stavba
def sawmill():
    """Píla: hala pod sklenou klenbou a otvorený sklad guľatiny na stĺpoch."""
    fs, T, R = dielna(13, "PÍLA", 0, "saw_bench", "Pilnica", ground="spruce_planks")
    atika(-6, -5, 6, 5, T); fill(-3, T - 1, -3, 3, T - 1, 3, AIR); klenba(-3, 3, -3, 3, T, 44)
    fill(7, -1, -4, 11, 0, 3, "polished_andesite")
    for z in (-4, 0, 3): column(11, z, 1, 3, r=5)
    fill(7, 4, -4, 11, 4, 3, WQ); q = Frame(11, 4, 3, "e"); q.box(-3, 0, 0, 131, 2, 18, "gold"); q.box(-3, 2, 0, 131, 10, 19, Q); balustrade(Frame(11, 5, 3, "e"), 128)
    for z, n in ((-4, 3), (-3, 3), (-2, 2), (1, 3), (2, 2)):
        for y in range(1, 1 + n): fill(8, y, z, 10, y, z, "stripped_oak_log[axis=x]" if (y + z) % 3 == 0 else "oak_log[axis=x]")
    praca(R, "saw_bench", sides="nwe"); R.put(lambda f: (f.put(0, 0, 0, "barrel[facing=up]"), f.put(1, 0, 0, "crafting_table")), 2, 2, n=2); interier._small_desk(R); R.put(lambda f: ledger_shelf(f, 2, 3, 2), 2, 3); fill_rest(R, 2)
    predpolie(-6, 6, 6)


@stavba
def smithy():
    """Kováčňa: hala s dvoma komínmi, medenou kupolou nad vyhňou a dvorom s nákovou."""
    fs, T, R = dielna(13, "KOVÁČ", 0, "forge", "Vyhňa")
    atika(-6, -5, 6, 5, T)
    cyl(0, 0, T, 0, 10, 60, Q); cyl(0, 0, T, 10, 28, 54, "lime"); cyl(0, 0, T, 28, 34, 60, "gold"); dome(0, 0, T + 2, 56, 52, ribs=8); finial(Frame(0, T + 5, 0), 1.4)
    chimney(-5, -4, T, T + 6, 2, 1); chimney(4, -4, T, T + 6, 2, 1)
    praca(R, "forge", sides="n"); R.put(lambda f: fireplace(f, 5), 3, 5, 2, mid=True, sides="we"); R.put(lambda f: f.put(0, 0, 0, "smithing_table"), 1, 1, n=1); R.put(lambda f: (f.put(0, 0, 0, "barrel[facing=up]"), f.put(0, 1, 0, "barrel[facing=up]")), 1, 2, n=3); interier._small_desk(R); fill_rest(R, 2)
    predpolie(-6, 6, 6)


@stavba
def masonry():
    """Kamenárstvo: hala s balustrádou a dvor s kvádrami pod altánom."""
    fs, T, R = dielna(13, "KAMENÁR", 0, "mason_bench", "Dielňa kamenára")
    atika(-6, -5, 6, 5, T); lucerna(0, 0, T, 1.4)
    fill(-11, -1, -4, -7, 0, 3, "polished_andesite")
    for z in (-4, 3): column(-11, z, 1, 3, r=5)
    fill(-11, 4, -4, -7, 4, 3, WQ); q = Frame(-11, 4, -4, "w"); q.box(-3, 0, 0, 131, 2, 18, "gold"); q.box(-3, 2, 0, 131, 10, 19, Q); balustrade(Frame(-11, 5, -4, "w"), 128)
    for x, z, n, b in ((-10, -3, 2, "smooth_stone"), (-9, -3, 1, "stone_bricks"), (-10, 0, 1, "polished_andesite"), (-9, 1, 2, "smooth_stone"), (-9, 2, 1, "chiseled_stone_bricks"), (-10, 2, 1, "stone_bricks")): fill(x, 1, z, x, n, z, b)
    praca(R, "mason_bench", sides="nwe"); R.put(lambda f: f.put(0, 0, 0, "stonecutter[facing=%s]" % FACE[f.f]), 1, 1, n=2); R.put(globe, 1, 2); interier._small_desk(R); R.put(lambda f: ledger_shelf(f, 2, 3, 2), 2, 3); fill_rest(R, 2)
    predpolie(-6, 6, 6)


@stavba
def bakery():
    """Pekáreň: výklady, manzarda s vikiermi a komín pece."""
    fs, T, R = dielna(13, "PEKÁREŇ", 0, "bread_oven", "Pekáreň s predajňou", ground=checker("smooth_quartz", "polished_granite"))
    manzarda(-6, -5, 6, 5, T, [("s", 2), ("s", 9), ("n", 2), ("n", 9)], low=True); chimney(-4, -4, T, T + 7, 2, 1)
    praca(R, "bread_oven", sides="n"); R.put(lambda f: (f.put(0, 0, 0, "barrel[facing=up]"), f.put(1, 0, 0, "smoker[facing=%s]" % FACE[f.f])), 2, 2, n=2); stolovanie(R, 2); R.put(lambda f: ledger_shelf(f, 2, 3, 2), 2, 3); R.put(lambda f: plant(f, 3), 1, 1, n=2)
    predpolie(-6, 6, 6)


@stavba
def mine():
    """Banský podnik: strojovňa a ťažná veža s kolesom nad šachtou, vozíky na koľajach."""
    fs, T, R = dielna(13, "BAŇA", 0, "ore_board", "Strojovňa")
    atika(-6, -5, 6, 5, T); chimney(-5, -4, T, T + 6, 2, 1)
    # ťažná veža nad šachtou vpravo
    fill(7, -1, -4, 13, -1, 4, "polished_andesite"); fill(9, -6, -1, 11, -1, 1, AIR)
    for y in range(-6, -1): fill(8, y, -2, 12, y, 2, "stone_bricks"); fill(9, y, -1, 11, y, 1, AIR)
    fill(9, -6, -1, 11, -6, 1, "polished_andesite");
    for y in range(-5, 0): put(9, y, 0, "ladder[facing=east]")
    for x in (8, 12):
        for z in (-2, 2): fill(x, 0, z, x, 7, z, "dark_oak_log[axis=y]")
    for y in (3, 7):
        fill(9, y, -2, 11, y, -2, "dark_oak_log[axis=x]"); fill(9, y, 2, 11, y, 2, "dark_oak_log[axis=x]"); fill(8, y, -1, 8, y, 1, "dark_oak_log[axis=z]"); fill(12, y, -1, 12, y, 1, "dark_oak_log[axis=z]")
    w = Frame(10, 9, 0, "e")
    for a in range(16):
        t = math.tau * a / 16; u, v = 8 + math.cos(t) * 26, 8 + math.sin(t) * 26
        w.box(u - 6, v - 6, 5, u + 6, v + 6, 11, "gold")
    for a in range(4):
        t = math.tau * a / 8
        for r in (-18, -9, 9, 18): w.box(8 + math.cos(t) * r - 4, 8 + math.sin(t) * r - 4, 6, 8 + math.cos(t) * r + 4, 8 + math.sin(t) * r + 4, 10, "cop_roof")
    w.box(2, 2, 2, 14, 14, 14, "gold"); fill(10, 1, 0, 10, 7, 0, "iron_chain[axis=y]")
    for x in range(-1, 14): put(x, 0, 7, "rail[shape=east_west]") if x > 2 else None
    for x, b in ((8, "coal"), (13, "iron")): put(x, 0, 4, "barrel[facing=up]")
    praca(R, "ore_board", sides="we"); R.put(lambda f: (f.put(0, 0, 0, "barrel[facing=up]"), f.put(0, 1, 0, "barrel[facing=up]"), f.put(1, 0, 0, "barrel[facing=up]")), 2, 2, n=2); interier._small_desk(R); R.put(lambda f: ledger_shelf(f, 2, 3, 2), 2, 3); interier._paint(R, ("map", "land"), 2); fill_rest(R, 2)
    fill(-7, -1, 6, 13, -1, 8, PAVE)
    for x in (-5, 5): parts.lamp_post(x, 0, 8)


# ---------------------------------------------------------------- C6: tržnica a pokladnica
@stavba
def market():
    """Tržnica: krytá sieň pod sklenou klenbou s oblúkmi do námestia, dva rady stánkov a predajné markízy zvonka."""
    fs, ys, T = telo(-9, -6, 9, 6, (6,), WQ, FLOOR, (("s", 126, 178),))
    f = fs["s"][0]
    arch(f.at(8, 0, 0), 3, 5, TEX, "door")
    for i in (2, 13): arch(f.at(i, 1, 0), 4, 4, TEX, "glass", warm=True)
    for k in "ew":
        for i in (1, 8): arch(fs[k][0].at(i, 1, 0), 4, 4, TEX, "glass")
    okna(fs["n"][0], 19, 3, 2, 3, (2, 6))
    for i in (1, 7, 11, 17): pilaster(f.at(i, 0, 1), 6, w=8, d=3)
    sign(f.at(6, 5, 0), 112, "TRŽNICA", 1, 8, z=20)
    atika(-9, -6, 9, 6, T); fill(-5, T - 1, -4, 5, T - 1, 4, AIR); klenba(-5, 5, -4, 4, T, 72)
    both(lambda: awning(Frame(4, 5, 7), 64, y=8, a="blue", b=Q))
    R = Room(-8, -5, 8, 5, 1, 6, "Trhová sieň")
    for x in (-5, -3, 3, 5):
        for z, g in ((-2, "south"), (2, "north")): put(x, 1, z, f"realms_civilization:market_stall[facing={g}]")
    R.put(lambda f: (f.put(0, 0, 0, "barrel[facing=up]"), f.put(0, 1, 0, "barrel[facing=up]"), f.put(1, 0, 0, "barrel[facing=up]")), 2, 2, n=5, sides="nwe")
    interier._small_desk(R); R.put(lambda f: ledger_shelf(f, 2, 3, 2), 2, 3); R.put(lambda f: plant(f, 3), 1, 1, n=2, sides="sew"); fill_rest(R, 2)
    fill(-9, -1, 7, 9, -1, 12, PAVE)
    for x in (-8, 8): parts.lamp_post(x, 0, 12)
    for x, b in ((-6, "barrel[facing=up]"), (-5, "hay_block[axis=y]"), (5, "barrel[facing=up]"), (6, "barrel[facing=up]")): put(x, 0, 8, b)


@stavba
def treasury():
    """Mestská pokladnica: stĺpový vchod, medená kupola nad dvoranou, priehradky, kataster a trezor za mrežou."""
    fs, ys, T = telo(-8, -6, 8, 6, (6,), WQ, FLOOR, (("s", 110, 162),))
    f = fs["s"][0]
    arch(f.at(7, 0, 0), 3, 5, TEX, "door"); okna(f, 17, 2, 2, 3, (1, 4), "gable")
    for k in "ew": okna(fs[k][0], 13, 2, 2, 3, (2, 5), "flat")
    okna(fs["n"][0], 17, 3, 2, 3, (2, 5))
    portikus(3, 8, 6, (-3, 3)); sign(f.at(4, 5, 0), 144, "POKLADNICA", 1, 6, z=17)
    atika(-8, -6, 8, 6, T)
    cyl(0, 0, T, 0, 10, 76, Q); cyl(0, 0, T, 10, 32, 68, "lime"); cyl(0, 0, T, 32, 38, 76, "gold")
    dome(0, 0, T + 2, 72, 68, ribs=10); lucerna(0, 0, T + 7)
    R = Room(-7, -5, 7, 5, 1, 6, "Dvorana a trezor")
    partition(4, -5, 4, 5, 1, 6, ((4, 0), (4, 1)), "stripped_dark_oak_wood")
    for x in (-3, 0): put(x, 1, -2, "realms_civilization:city_treasury[facing=south]")
    put(-6, 1, 1, "realms_civilization:cadastre_book[facing=east]")
    V = Room(5, -5, 7, 5, 1, 6, "Trezor"); V.put(lambda f: (f.put(0, 0, 0, "barrel[facing=up]"), f.put(0, 1, 0, "barrel[facing=up]")), 1, 2, n=4, sides="en"); V.put(lambda f: f.put(0, 0, 0, "iron_block"), 1, 1, n=2, sides="es")
    H = Room(-7, -5, 3, 5, 1, 6, "Dvorana"); H.put(lambda f: ledger_shelf(f, 2, 3, 2), 2, 3, n=3, sides="nw"); H.put(writing_desk, 2, 2); H.put(lambda f: plant(f, 3), 1, 1, n=2); interier._paint(H, ("map", "portrait"), 2)
    chandelier(Frame(0, 7, 1), 26, 60); both(lambda: wall_lamp(Frame(2, 3, 7)))
    fill(-8, -1, 7, 8, -1, 12, PAVE)
    for x in (-6, 6): parts.lamp_post(x, 0, 12)
    both(lambda: hedge(5, 7, 8, 7))


# ---------------------------------------------------------------- C7: strážnica
@stavba
def guardhouse():
    """Strážnica: pevný dom s nárožnou vežou pod medenou kupolou, zbrojnica dole, tri lôžka hore."""
    fs, ys, T = telo(-7, -5, 7, 5, (5, 4), WQ, FLOOR, (("s", 94, 146),))
    f = fs["s"][0]
    arch(f.at(6, 0, 0), 3, 4, TEX, "door"); okna(f, 15, 2, 2, 3, (2,), "gable"); okna(f, 15, 8, 2, 3, (2,), "flat"); okna(f, 15, 8, 3, 3, (6,), "flat")
    for k in "ew":
        for y in (2, 8): okna(fs[k][0], 11, y, 2, 3, (2,), "flat")
    for y in (3, 8): okna(fs["n"][0], 15, y, 2, 2 if y < 5 else 3, (2,))
    sign(f.at(4, 4, 0), 112, "STRÁŽ", 1, 8, z=18)
    atika(-7, -5, 7, 5, T)
    # veža s ochodzou
    for x in _rng(-3, 3):
        for z in _rng(-3, 3):
            edge = max(abs(x), abs(z)) == 3
            for y in range(T, T + 5):
                if edge: put(x, y, z, WQ)
    for k, (g, L) in faces(-3, -3, 3, 3, T).items(): window(g.at(2, 1, 0), 3, 3, hood="flat"); cornice(g, 0, 112, 66, depth=9, gold=True)
    fill(-3, T + 4, -3, 3, T + 4, 3, WQ)
    cyl(0, 0, T + 5, 0, 8, 54, Q); cyl(0, 0, T + 5, 8, 12, 50, "gold"); dome(0, 0, T + 5, 52, 50, ribs=8); lucerna(0, 0, T + 9); flag(0, T + 11, 0, 60, 26)
    stairs(-3, 1, -4, "e", 6)
    R = Room(-6, -4, 6, 4, 1, 5, "Zbrojnica"); praca(R, "guard_post", sides="ew")
    R.put(lambda f: fireplace(f, 5), 3, 5, 2, mid=True, sides="we"); R.put(lambda f: (f.put(0, 0, 0, "barrel[facing=up]"), f.put(0, 1, 0, "barrel[facing=up]")), 1, 2, n=2)
    stolovanie(R, 2); interier._paint(R, ("map", "portrait"), 2); R.put(lambda f: ledger_shelf(f, 2, 3, 2), 2, 3); fill_rest(R, 2)
    U = Room(-6, -4, 6, 4, 7, 4, "Lôžka stráže"); spalna(U, 3); fill_rest(U, 3)
    predpolie(-7, 7, 6)


# ---------------------------------------------------------------- podsvetie P2: kamenný palác
def civ(name, f, q=0, y=0, d=0, open_=None):
    f.put(q, y, d, f"realms_civilization:{name}[facing={FACE[f.f]}" + ("" if open_ is None else f",open={str(open_).lower()}") + "]")


@stavba
def palace():
    """Kamenný palác: sála s pódiom pod galériou, výčap, lóže, salónik, šatňa, izby a kancelária; v pivnici víno, tajný salón, skrýša a zadný východ."""
    interier.LOWEST = -5
    fs, ys, T = telo(-11, -8, 11, 8, (6, 5), "stone_bricks", checker("polished_andesite", "polished_blackstone"), (("s", 158, 210),))
    f = fs["s"][0]
    arch(f.at(10, 0, 0), 3, 4, TEX, "door"); arch(f.at(10, 7, 0), 3, 4, TEX, "glass", warm=True)
    okna(f, 23, 2, 2, 4, (2, 6), "gable"); okna(f, 23, 9, 2, 3, (2, 6), "flat", True)
    for k in "ew":
        okna(fs[k][0], 17, 2, 2, 4, (2,), "gable"); okna(fs[k][0], 17, 9, 2, 3, (2, 6), "flat")
    okna(fs["n"][0], 23, 9, 2, 3, (2, 6), "flat")
    portikus(4, 10, 6, (-4, -2, 2, 4)); sign(f.at(8, 5, 2), 112, "PALÁC", 1, 6, z=22)
    manzarda(-11, -8, 11, 8, T, [("s", 3), ("s", 8), ("s", 13), ("s", 18), ("n", 3), ("n", 18), ("e", 4), ("e", 11), ("w", 4), ("w", 11)])
    lucerna(0, 0, T + 9); both(lambda: chimney(10, -5, T + 3, T + 9))
    # galéria nad sálou
    fill(1, 7, -3, 7, 7, 3, AIR)
    for x in range(1, 8): railing(Frame(x, 8, -4, "s"), 16, z0=8); railing(Frame(x, 8, 4, "n"), 16, z0=8)
    for z in range(-3, 4): railing(Frame(0, 8, z, "e"), 16, z0=8); railing(Frame(8, 8, z, "w"), 16, z0=8)
    # pivnica
    fill(-11, -6, -8, 11, -2, 8, "stone_bricks"); fill(-10, -5, -7, 10, -2, 7, AIR); fill(-10, -6, -7, 10, -6, 7, checker("polished_andesite", "polished_deepslate"))
    fill(-4, -5, -7, -4, -2, 7, "stone_bricks"); fill(-4, -5, 3, -4, -4, 3, AIR)
    fill(6, -5, -7, 6, -2, 7, "stone_bricks")
    for y in (-5, -4): put(6, y, 0, "realms_civilization:false_wall[facing=west,open=false]"); put(9, y, -8, "realms_civilization:false_wall[facing=north,open=false]")
    # zadný východ: schody hore za palácom
    fill(8, -6, -15, 10, 0, -9, "stone_bricks")
    for i in range(6): fill(9, -5 + i, -9 - i, 9, 2, -9 - i, AIR); put(9, -5 + i, -9 - i, "stone_brick_stairs[facing=north,half=bottom]") if i else None
    put(9, 0, -15, "polished_andesite")
    # priečky prízemia a poschodia
    partition(-6, -7, -6, 7, 1, 6, ((-6, 1),)); partition(-10, 3, -7, 3, 1, 6, ((-7, 3),))
    partition(-2, -7, -2, 7, 8, 5, ((-2, -1),)); partition(-10, 1, -3, 1, 8, 5, ((-4, 1),))
    stairs(-8, -5, -6, "s", 6)
    stairs(-10, 1, 1, "n", 7)
    # sála
    for z in _rng(-3, 3):
        for x in (7, 8, 9): put(x, 1, z, "realms_civilization:stage[facing=west]")
        for y in (1, 3): put(10, y, z, "realms_civilization:lodge_curtain[facing=west,open=false]")
    for x, z in ((7, -4), (7, 4)): put(x, 1, z, "realms_civilization:red_lantern[facing=west,open=true]")
    H = Room(-5, -7, 10, 7, 1, 6, "Sála")
    for i in range(4): put(-3 + i, 1, -5, "realms_civilization:den_bar[facing=south]")
    for x in (3, 6):
        for d, z, zz in (("n", 7, 5), ("s", -7, -5)):
            bench(Frame(x + (1 if d == "n" else 0), 1, z, d), 2)
            for q in (0, 1): put(x + q, 1, zz, f"realms_civilization:lodge_curtain[facing={'north' if d == 'n' else 'south'},open={'true' if x == 3 else 'false'}]")
    put(-3, 1, 6, "realms_civilization:guest_book[facing=east]")
    stolovanie(H, 4); interier._paint(H, ("portrait", "land"), 2); H.put(lambda f: plant(f, 1), 1, 1, n=3)
    O = Room(-10, 4, -7, 7, 1, 6, "Kancelária"); interier._small_desk(O); O.put(blok("bond_chest"), 1, 1); O.put(lambda f: ledger_shelf(f, 2, 3, 2), 2, 3); fill_rest(O, 1)
    Room(-10, -7, -7, 2, 1, 6, "Schodisko")
    A = Room(-10, 2, -3, 7, 8, 5, "Izby zamestnancov"); spalna(A, 3)
    B = Room(-10, -7, -3, 0, 8, 5, "Šatňa"); B.put(lambda f: ledger_shelf(f, 2, 3, 2), 2, 3, n=2); interier._paint(B, ("portrait", "land"), 2); fill_rest(B, 2)
    G = Room(-1, -7, 10, 7, 8, 5, "Galéria a salónik"); lounge(G); stolovanie(G, 1); interier._paint(G, ("ship", "portrait", "land"), 3); fill_rest(G, 1)
    # pivnica
    V = Room(-10, -7, -5, 7, -5, 4, "Vínna pivnica")
    V.put(lambda f: (f.put(0, 0, 0, f"barrel[facing={FACE[f.f]}]"), f.put(0, 1, 0, f"barrel[facing={FACE[f.f]}]")), 1, 2, n=9, sides="sew")
    S = Room(-3, -7, 5, 7, -5, 4, "Tajný salón")
    S.centre(1, 1, lambda g: (g.put(0, 0, 0, "realms_civilization:den_table[facing=south]"), *[armchair(Frame(g.x + a, g.y, g.z + b, d)) for a, b, d in ((-1, 0, "e"), (1, 0, "w"), (0, -1, "s"), (0, 1, "n"))]))
    S.put(blok("listening_tube"), 1, 2, n=2, sides="sn"); S.put(blok("red_lantern"), 1, 2, n=2, sides="n", front=0); S.put(lambda f: fireplace(f, 4), 3, 4, 2, sides="s", mid=True); interier._paint(S, ("portrait", "land"), 2); S.rug(2); fill_rest(S, 2)
    K = Room(7, -7, 10, 7, -5, 4, "Skrýša"); praca(K, "secret_cabinet", sides="e"); K.put(lambda f: (f.put(0, 0, 0, f"chest[facing={FACE[f.f]}]")), 1, 1, n=3, sides="es"); K.put(lambda f: (f.put(0, 0, 0, "barrel[facing=up]"), f.put(0, 1, 0, "barrel[facing=up]")), 1, 2, n=3, sides="s")
    predpolie(-11, 11, 9, 4, 4)
    for x in (-6, 6): put(x, 0, 11, "realms_civilization:red_lantern[facing=south,open=true]")


@stavba
def herbary():
    """Bylinkáreň: predajňa bylín s pultom a sušenými zväzkami, vzadu za falošnou stenou schody do pivnice, kde je dielňa."""
    interier.LOWEST = -5
    fs, ys, T = telo(-8, -6, 8, 6, (5,), WQ, checker("polished_andesite", "mossy_stone_bricks"), (("s", 110, 162),))
    f = fs["s"][0]
    arch(f.at(7, 0, 0), 3, 4, TEX, "door")
    for i in (2, 11): arch(f.at(i, 1, 0), 4, 3, TEX, "glass", warm=True)
    okna(fs["e"][0], 13, 2, 2, 3, (2, 5), "flat"); okna(fs["n"][0], 17, 2, 2, 3, (2,), "flat")
    for i in (0, 16): pilaster(f.at(i, 0, 1), 5, w=8, d=3)
    sign(f.at(4, 4, 0), 144, "BYLINKÁREŇ", 1, 8, z=18)
    manzarda(-8, -6, 8, 6, T, [("s", 3), ("s", 12), ("n", 3), ("n", 12)], low=True); lucerna(0, 0, T + 5, .9); both(lambda: chimney(7, -4, T, T + 6))
    # pivnica
    fill(-8, -6, -6, 8, -2, 6, "stone_bricks"); fill(-7, -5, -5, 7, -2, 5, AIR); fill(-7, -6, -5, 7, -6, 5, checker("polished_deepslate", "polished_andesite"))
    fill(2, -5, -5, 2, -2, 5, "stone_bricks"); fill(2, -5, 0, 2, -4, 0, AIR)
    # komora so schodmi za falošnou stenou
    partition(-5, -5, -5, 5, 1, 5, ((-5, 3),))
    for y in (1, 2): put(-5, y, 3, "realms_civilization:false_wall[facing=west,open=true]")
    stairs(-7, -5, -4, "s", 6)
    R = Room(-4, -5, 7, 5, 1, 5, "Predajňa bylín"); praca(R, "herb_counter", sides="n")
    R.put(blok("herb_counter"), 1, 1, n=1, sides="n"); R.put(lambda f: ledger_shelf(f, 2, 3, 2), 2, 3, n=2, sides="ne"); stolovanie(R, 1); interier._paint(R, ("land", "portrait"), 2)
    R.put(lambda f: f.put(0, 0, 0, "composter"), 1, 1, n=1); R.put(lambda f: plant(f, 3), 1, 1, n=4); R.put(lambda f: plant(f, 1), 1, 1, n=2)
    K = Room(-7, 3, -6, 5, 1, 5, "Komora")
    A = Room(-7, -5, 1, 5, -5, 4, "Dielňa")
    for name, n in (("drying_rack", 4), ("spark_mill", 1), ("copper_kettle", 1), ("seal_table", 1), ("vent_shaft", 1)): A.put(blok(name), 1, 1, n=n, sides="nes")
    A.put(lambda f: (f.put(0, 0, 0, "barrel[facing=up]"), f.put(0, 1, 0, "barrel[facing=up]")), 1, 2, n=4)
    # dlhý pracovný stôl uprostred: z oboch strán sa dá obísť
    for x, b in ((-4, "seal_table"), (-3, "spark_mill"), (-2, "copper_kettle"), (-1, "seal_table")): put(x, -5, 0, f"realms_civilization:{b}[facing=south]")
    B = Room(3, -5, 7, 5, -5, 4, "Skrytá záhrada")
    for x in (4, 6):
        for z in (-3, -1, 2): put(x, -5, z, "realms_civilization:hidden_bed[facing=south,age=3]")
    for z in (-3, 2, 4): put(7, -5, z, "realms_civilization:night_hive[facing=west,age=3]")
    put(3, -5, -5, "realms_civilization:spark_fungus[facing=south,age=3]"); put(5, -5, 5, "realms_civilization:spark_fungus[facing=south,age=2]"); put(3, -5, 5, "allium"); put(7, -5, 0, "azure_bluet")
    predpolie(-8, 8, 7, 1, 4)
    for x in (-6, 6): put(x, 0, 9, "potted_fern")


# ---------------------------------------------------------------- C9: inštitúcie pre ďalšie mody
def dlazba(x0, x1, z0, z1):
    fill(x0, -1, z0, x1, -1, z1, PAVE)


@stavba
def port():
    """Prístavný úrad: colná sieň za oblúkmi, vyhliadková veža s majákom pod medenou kupolou a žeriav s nákladom na nábreží."""
    fs, ys, T = telo(-8, -5, 8, 5, (5, 4), WQ, FLOOR, (("s", 110, 162),))
    f = fs["s"][0]
    arch(f.at(7, 0, 0), 3, 4, TEX, "door")
    for i in (1, 13): arch(f.at(i, 1, 0), 3, 4, TEX, "glass", warm=True)
    okna(f, 17, 8, 2, 3, (2, 5), "gable", True)
    for k in "ew":
        for y in (2, 8): okna(fs[k][0], 11, y, 2, 3, (2,), "flat")
    for y in (3, 8): okna(fs["n"][0], 17, y, 2, 2 if y < 5 else 3, (2, 5))
    sign(f.at(5, 4, 0), 112, "PRÍSTAV", 1, 8, z=18)
    atika(-8, -5, 8, 5, T)
    for x in _rng(-3, 3):
        for z in _rng(-3, 3):
            if max(abs(x), abs(z)) == 3:
                for y in range(T, T + 5): put(x, y, z, WQ)
    for k, (g, L) in faces(-3, -3, 3, 3, T).items(): window(g.at(2, 1, 0), 3, 3, hood="flat"); cornice(g, 0, 112, 66, depth=9, gold=True)
    fill(-3, T + 4, -3, 3, T + 4, 3, WQ)
    cyl(0, 0, T + 5, 0, 8, 54, Q); cyl(0, 0, T + 5, 8, 40, 38, "glass_warm", em=10)
    for a in range(8):
        t = math.tau * a / 8
        Frame(0, T + 5, 0).box(8 + math.cos(t) * 42 - 3, 8, 8 + math.sin(t) * 42 - 3, 8 + math.cos(t) * 42 + 3, 40, 8 + math.sin(t) * 42 + 3, Q)
    cyl(0, 0, T + 5, 40, 47, 54, "gold"); dome(0, 0, T + 8, 50, 44, ribs=8); lucerna(0, 0, T + 12); flag(0, T + 14, 0, 60, 26)
    stairs(-4, 1, -4, "e", 6)
    R = Room(-7, -4, 7, 4, 1, 5, "Colná sieň"); praca(R, "harbor_desk", sides="ew")
    R.put(lambda f: (f.put(0, 0, 0, "barrel[facing=up]"), f.put(0, 1, 0, "barrel[facing=up]"), f.put(1, 0, 0, "barrel[facing=up]")), 2, 2, n=3); R.put(lambda f: ledger_shelf(f, 2, 3, 2), 2, 3, n=2)
    stolovanie(R, 1); interier._paint(R, ("ship", "map"), 3); fill_rest(R, 2)
    U = Room(-7, -4, 7, 4, 7, 4, "Kancelária správcu prístavu"); interier._small_desk(U); U.put(globe, 1, 2); lounge(U); interier._paint(U, ("ship", "map"), 2); fill_rest(U, 3)
    dlazba(-8, 8, 6, 11)
    for x in (-7, 7): parts.lamp_post(x, 0, 11)
    # nábrežný žeriav: stĺp, rameno a debna na lane
    for y in range(0, 7): put(5, y, 9, "stripped_dark_oak_log[axis=y]")
    for z in range(6, 12): put(5, 7, z, "stripped_dark_oak_log[axis=z]")
    for y in (4, 5, 6): put(5, y, 11, "iron_chain[axis=y]")
    put(5, 3, 11, "barrel[facing=up]")
    for x, y, z in ((3, 0, 9), (2, 0, 9), (3, 1, 9), (6, 0, 10), (-4, 0, 8), (-5, 0, 8), (-4, 1, 8)): put(x, y, z, "barrel[facing=up]")


@stavba
def shipyard():
    """Lodenica: presklená hala na sklze s trupom lode, kreslareň s modelom vedľa nej."""
    fs, ys, T = telo(-11, -8, 11, 8, (8,), WQ, checker("polished_andesite", "smooth_stone"), (("s", 158, 210),))
    f = fs["s"][0]
    arch(f.at(10, 0, 0), 3, 5, TEX, "door")
    for i in (1, 6, 14, 19): arch(f.at(i, 1, 0), 3, 5, TEX, "glass", warm=True)
    for k in "ew":
        for i in (1, 7, 12): arch(fs[k][0].at(i, 1, 0), 4, 6, TEX, "glass")
    okna(fs["n"][0], 23, 3, 2, 4, (2, 6))
    for i in (0, 5, 9, 13, 17, 22): pilaster(f.at(i, 0, 1), 8, w=8, d=3)
    sign(f.at(8, 6, 0), 112, "LODENICA", 1, 8, z=20)
    atika(-11, -8, 11, 8, T); fill(-9, T - 1, -5, 9, T - 1, 5, AIR); klenba(-9, 9, -5, 5, T, 80)
    R = Room(-10, -7, 10, 7, 1, 8, "Hala")
    # trup na podperách pozdĺž haly: dno, boky a predná výstuž
    for x in range(-7, 8):
        w = 2 if -5 <= x <= 4 else 1 if x < 7 else 0
        put(x, 2, 0, "stripped_dark_oak_log[axis=x]")
        for z in range(-w, w + 1): put(x, 3, z, "spruce_planks") if x < 7 else None
        for y in (4, 5):
            for z in {-w, w}: put(x, y, z, "dark_oak_planks" if y == 5 else "spruce_planks")
        if x % 3 == 0:
            for z in (-w, w): put(x, 1, z, "spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]"); put(x, 2, z, "spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]")
            put(x, 1, 0, "stripped_dark_oak_log[axis=y]")
    for y in (4, 5, 6): put(7, y, 0, "stripped_dark_oak_log[axis=y]")
    for y in (4, 5, 6, 7): put(-1, y, 0, "stripped_spruce_log[axis=y]")
    praca(R, "ship_table", sides="n")
    R.put(lambda f: (f.put(0, 0, 0, "stripped_spruce_log[axis=y]"), f.put(0, 1, 0, "stripped_spruce_log[axis=y]"), f.put(1, 0, 0, "stripped_spruce_log[axis=y]")), 2, 2, n=4, sides="nwe")
    interier._small_desk(R); R.put(lambda f: ledger_shelf(f, 2, 3, 2), 2, 3, n=2, sides="nwe"); fill_rest(R, 2)
    predpolie(-11, 11, 9, 1, 4)


@stavba
def church():
    """Kostol: loď pod valenou klenbou, vysoké okná, veža so zvonom nad vchodom a schody do krypty pod oltárom."""
    interier.LOWEST = -5
    fs, ys, T = telo(-6, -11, 6, 8, (10,), WQ, FLOOR, (("s", 78, 130),))
    f = fs["s"][0]
    arch(f.at(5, 0, 0), 3, 5, TEX, "door"); window(f.at(5, 6, 0), 3, 3, hood="gable")
    for i in (1, 10): window(f.at(i, 2, 0), 2, 5, hood="flat")
    for k in "ew":
        for i in (2, 6, 10, 14): arch(fs[k][0].at(i, 1, 0), 3, 8, TEX, "glass", warm=True)
        for i in (1, 5, 9, 13, 17): pilaster(fs[k][0].at(i, 0, 1), 10, w=8, d=4)
    arch(fs["n"][0].at(4, 2, 0), 5, 7, TEX, "glass", warm=True)
    manzarda(-6, -11, 6, 8, T, low=True)
    # zvonica
    for y in range(T, T + 9):
        for x in _rng(-3, 3):
            for z in _rng(2, 8):
                if max(abs(x), abs(z - 5)) == 3: put(x, y, z, WQ)
                elif y >= T + 4: put(x, y, z, AIR)
    for k, (g, L) in faces(-3, 2, 3, 8, T).items(): arch(g.at(2, 4, 0), 3, 4, TEX, "open"); cornice(g, 0, 112, 130, depth=9, gold=True)
    fill(-2, T + 3, 3, 2, T + 3, 7, WQ); fill(-3, T + 8, 2, 3, T + 8, 8, WQ)
    put(0, T + 7, 5, "bell[attachment=ceiling,facing=north,powered=false]")
    cyl(0, 5, T + 9, 0, 8, 54, Q); cyl(0, 5, T + 9, 8, 12, 50, "gold"); dome(0, 5, T + 9, 52, 58, ribs=8); lucerna(0, 5, T + 13); flag(0, T + 15, 5, 40, 18)
    fill(-6, -6, -11, 6, -6, 5, "polished_andesite"); fill(-6, -5, -11, 6, -2, 5, lambda x, y, z: "polished_andesite" if x in (-6, 6) or z in (-11, 5) else AIR)
    stairs(-5, -5, -2, "s", 6)
    K = Room(-5, -10, 5, 4, -5, 4, "Krypta")
    for x, z in ((-4, -9), (4, -9), (4, 3), (0, -6), (0, 0)): put(x, -2, z, "lantern[hanging=true,waterlogged=false]")
    for z in (-8, -5, 1):
        for x in (-2, 3): put(x, -5, z, "smooth_quartz"); put(x + 1, -5, z, "smooth_quartz"); put(x, -4, z, "polished_blackstone_slab[type=bottom,waterlogged=false]"); put(x + 1, -4, z, "polished_blackstone_slab[type=bottom,waterlogged=false]")
    for x in (-1, 1): put(x, -5, -10, "candle[candles=3,lit=true,waterlogged=false]")
    put(0, 1, -9, "realms_civilization:altar[facing=south]")
    for x in (-2, 2): put(x, 1, -9, "candle[candles=4,lit=true,waterlogged=false]")
    for z in (-5, -3, -1, 1, 3):
        for x in (2, 3, 4): put(x, 1, z, "dark_oak_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]")
        if z > 0:
            for x in (-4, -3, -2): put(x, 1, z, "dark_oak_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]")
    for z in range(-7, 8): put(0, 1, z, "red_carpet")
    chandelier(Frame(0, 10, -3), 26, 60)
    predpolie(-6, 6, 9, 1, 4)


@stavba
def academy():
    """Fakulta: stĺpový vchod, dve poschodia posluchární a hvezdáreň pod veľkou medenou kupolou."""
    fs, ys, T = telo(-10, -8, 10, 8, (5, 5), WQ, FLOOR, (("s", 142, 194),))
    f = fs["s"][0]
    arch(f.at(9, 0, 0), 3, 4, TEX, "door")
    for y in (2, 8): okna(f, 21, y, 2, 3, (2, 5), "gable" if y > 5 else "flat", y > 5)
    okna(f, 21, 8, 3, 3, (9,), "flat")
    for k in "ew":
        for y in (2, 8): okna(fs[k][0], 17, y, 2, 3, (2, 6))
    for y in (3, 8): okna(fs["n"][0], 21, y, 2, 2 if y < 5 else 3, (2, 6))
    portikus(3, 10, 5, (-3, 3)); sign(f.at(6, 4, 0), 144, "FAKULTA", 1, 8, z=17)
    atika(-10, -8, 10, 8, T); kupola(T)
    stairs(-6, 1, -7, "e", 6)
    R = Room(-9, -7, 9, 7, 1, 5, "Veľká poslucháreň"); praca(R, "rune_lectern", sides="ew")
    for z in (-3, 0, 3): R.centre(3, 1, lambda g: bench(Frame(g.x, g.y, g.z, "s"), 3), "s")
    R.put(lambda f: ledger_shelf(f, 2, 3, 2), 2, 3, n=5); R.put(globe, 1, 2, n=2); interier._paint(R, ("map", "portrait"), 2); fill_rest(R, 2)
    U = Room(-9, -7, 9, 7, 7, 5, "Knižnica a hvezdáreň"); U.put(lambda f: ledger_shelf(f, 2, 3, 3), 2, 3, n=6); interier._small_desk(U); U.put(globe, 1, 2, n=2); lounge(U); fill_rest(U, 3)
    predpolie(-10, 10, 11, 1, 4)


@stavba
def office():
    """Úrad: dvorana s priehradkami za širokým stĺporadím, kancelárie hore a zástava na streche."""
    fs, ys, T = telo(-9, -6, 9, 6, (6, 4), WQ, FLOOR, (("s", 126, 178),))
    f = fs["s"][0]
    arch(f.at(8, 0, 0), 3, 5, TEX, "door"); okna(f, 19, 2, 2, 3, (1, 4), "gable"); okna(f, 19, 9, 2, 3, (2, 5), "flat"); okna(f, 19, 9, 3, 3, (8,), "flat")
    for k in "ew": okna(fs[k][0], 13, 2, 2, 3, (2, 5), "flat"); okna(fs[k][0], 13, 9, 2, 3, (2, 5), "flat")
    for y in (3, 9): okna(fs["n"][0], 19, y, 2, 3, (2, 6))
    portikus(6, 8, 6, (-6, -3, 3, 6)); sign(f.at(5, 5, 0), 144, "ÚRAD", 1, 8, z=17)
    manzarda(-9, -6, 9, 6, T, [("s", 3), ("s", 14), ("n", 3), ("n", 14)])
    lucerna(0, 0, T + 7, 1.2); flag(0, T + 9, 0, 60, 26)
    stairs(-5, 1, -5, "e", 7)
    R = Room(-8, -5, 8, 5, 1, 6, "Dvorana"); praca(R, "office_desk", sides="we"); R.put(blok("office_desk"), 1, 1, n=2, sides="wen")
    R.put(lambda f: ledger_shelf(f, 2, 3, 2), 2, 3, n=3); R.put(lambda f: plant(f, 3), 1, 1, n=2); R.centre(3, 1, lambda g: bench(Frame(g.x, g.y, g.z, "s"), 3), "s"); interier._paint(R, ("map", "portrait"), 3); fill_rest(R, 2)
    U = Room(-8, -5, 8, 5, 8, 4, "Kancelárie"); U.put(writing_desk, 2, 2, n=3); U.put(lambda f: ledger_shelf(f, 2, 3, 4), 2, 3, n=3); lounge(U); fill_rest(U, 3)
    predpolie(-9, 9, 9, 1, 4)


# ---------------------------------------------------------------- výstup
def jedna(name, out):
    """Postaví jednu budovu, skontroluje ju a uloží podklad plánu."""
    theme("green", ("lime", "lime_shade"))
    style(modern=False, trim="smooth_quartz")
    STAVBY[name]()
    interier.dense()
    for late in lib.LATE: late()
    lib.bloky.finish()
    added = interier.autolight()
    for c in [c for c, q in sada.items.items() if q[0] == "biz_window" and c in blocks and not _full(blocks[c])]: del sada.items[c]
    zmax = max(c[2] for c in blocks if c[1] == -1)
    check = interier.audit((0, 0, zmax))
    cells, shapes, dropped = plany.collect(out / name)
    solid = [c for c in blocks if c[1] >= -1]
    lot = [min(c[0] for c in solid), min(c[2] for c in solid), max(c[0] for c in solid), max(c[2] for c in solid)]
    (out / name / "meta.json").write_text(json.dumps(dict(lot=lot, door=[0, 1, DVERE])))
    print(f"{name}: {len(blocks)} blokov, tvarovaných {cells}, vlastných tvarov {shapes}, pozemok {lot}, dvere {DVERE}, svetlá +{added}, tma {check['lights']}, nedostupné {check['unreached']}")
    for r in check["rooms"]:
        if r["reach"] < r["free"] * .9 or r["light"] < 8 or r["empty"] > 5: print("   <<<", r)


def main(src, names):
    out = Path("/tmp/palac")
    todo, run = list(names), []
    while todo or run:
        while todo and len(run) < (os.cpu_count() or 2): run.append(subprocess.Popen([sys.executable, __file__, "--jedna", todo.pop(0), str(out)]))
        if run.pop(0).wait(): raise SystemExit("stavba zlyhala")
    _, where, full = plany.register(src)
    plans = {n: (json.loads((out / n / "meta.json").read_text()), json.loads((out / n / "plan.json").read_text())) for n in STAVBY}
    fresh = {}
    for n, (m, p) in plans.items():
        x0, z0, x1, z1 = m["lot"]
        p["piece"] = [q for q in p["piece"] if x0 <= q[0] <= x1 and z0 <= q[2] <= z1]
        for *_, b, k, _f in p["piece"]:
            if (b, k) not in where: fresh.setdefault(b, {}).setdefault(k, max(0, list(STAVBY).index(n) - C5))
    before = sum(map(len, full.values()))
    own = sum(len(v) for b, v in full.items() if b.startswith("biz_own_"))
    for b, keys in sorted(fresh.items()):
        # Tvary budov po C5 zoradené spolu, každá ďalšia budova až za nimi: postavené domy vo svete si držia svoje čísla.
        for k in sorted(keys, key=lambda k: (keys[k], k)):
            t = f"biz_own_{own // sada.OWN}" if b == "own" else b
            own += b == "own"
            where[b, k] = (t, len(full.setdefault(t, [])))
            full[t].append(k)
    reg = out / "sada.json"
    reg.write_text(json.dumps(full))
    sada.export(reg, ROOT / "economy/src/main/resources", clean=False)
    print("tvary sady:", before, "+", sum(map(len, full.values())) - before)
    res = ROOT / "civilization/src/main/resources/data/realms_civilization/stavby"
    rows = [l for l in (res / "stavby.txt").read_text().splitlines() if not l.startswith("capital_")]
    for n, (m, p) in plans.items():
        x0, z0, x1, z1 = m["lot"]
        cells = {(x, y, z): s for x, y, z, s in p["plain"] if x0 <= x <= x1 and z0 <= z <= z1}
        for x, y, z, b, k, f in p["piece"]: cells[x, y, z] = "realms_economy:%s[facing=%s,part=%d]" % (where[b, k][0], f, where[b, k][1])
        for c in plany.hanging(cells): del cells[c]
        pal, lines, run = {}, [], None
        for (x, y, z), s in sorted(cells.items(), key=lambda i: (i[0][1], i[0][2], i[0][0])):
            q = pal.setdefault(s, len(pal))
            if run and run[1:3] == [y, z] and run[4] == q and run[0] + run[3] == x: run[3] += 1; continue
            if run: lines.append("B " + " ".join(map(str, run)))
            run = [x, y, z, 1, q]
        lines.append("B " + " ".join(map(str, run)))
        (res / f"capital_{n}.txt").write_text("\n".join(["P " + s for s in pal] + lines) + "\n")
        rows.append(" ".join(map(str, (f"capital_{n}", "capital", n, x0, z0, x1, z1, min(c[1] for c in cells), max(c[1] for c in cells), "south", *m["door"]))))
    (res / "stavby.txt").write_text("\n".join(rows) + "\n")


if __name__ == "__main__":
    if sys.argv[1] == "--jedna": jedna(sys.argv[2], Path(sys.argv[3]))
    else: main(Path(sys.argv[1]), sys.argv[2:] or list(STAVBY))
