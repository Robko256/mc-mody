#!/usr/bin/env python3
"""Dungeony dvanástich národov: každý má vlastný nápad, cestu, strážcov, truhly a na konci vládcu.

Použitie: python3 tools/art/world/dungeony.py [nahlad] [národ …]   → data/realms_world/structure/dungeon/<národ>.nbt
y = 0 je zem. Izby sa kreslia dvakrát: najprv plášť z kameňa, potom dutina, takže každá miestnosť má steny aj v jaskyni.
"""
import json, math, random, sys
from pathlib import Path
import numpy as np
sys.path.insert(0, str(Path(__file__).resolve().parent))
from narody import N
from vox import V, fbm, preview
from priroda import W, _paste, crag, dump, isle, ring, skull, torii
from mesta import bridge as most, cat, dwarf_statue, fluid, plants, post, roof, tower, tree
C = {}
TAG = "realms_dungeon"


def dun(n, w, h, d=None, y0=48): return lambda f: C.setdefault(n, (f, w, h, d or w, y0))


class Mine:
    """Zoznam dutín; build() ich naraz obloží a vyreže."""
    def __init__(s, v, wall="wall", floor="floor"): s.v, s.w, s.f, s.R = v, wall, floor, []
    def hall(s, x0, y0, z0, x1, y1, z1, e=2):
        s.R.append((e, lambda E: ((x0 - E, y0 - E, z0 - E, x1 + E, y1 + E, z1 + E), lambda x, y, z: (np.abs(x - (x0 + x1) / 2) < (x1 - x0) / 2 + E) & (np.abs(z - (z0 + z1) / 2) < (z1 - z0) / 2 + E) & (y > y0 - E) & (y < y1 + E)), y0)); return s
    def vault(s, x0, y0, z0, x1, y1, z1, axis="z", e=2):
        """Klenutá sieň pozdĺž osi."""
        def g(E):
            def fn(x, y, z):
                u, c, a, b, c0, c1 = (x, z, x0, x1, z0, z1) if axis == "z" else (z, x, z0, z1, x0, x1); m, r = (a + b) / 2, (b - a) / 2 + E; k = min(r, y1 - y0)
                return (np.abs(u - m) < r) & (c > c0 - E) & (c < c1 + E) & (y > y0 - E) & (y < y1 + E - k + k * np.sqrt(np.clip(1 - ((u - m) / r) ** 2, 0, 1)))
            return (x0 - E, y0 - E, z0 - E, x1 + E, y1 + E, z1 + E), fn
        s.R.append((e, g, y0)); return s
    def dome(s, x, y, z, r, h, wall=0, e=2, sides=0):
        """Okrúhla sieň: rovná stena výšky wall a nad ňou kupola."""
        def g(E):
            def q(X, Z):
                d = np.hypot(X - x, Z - z)
                if sides: a = np.arctan2(Z - z, X - x); k = 2 * math.pi / sides; a = (a + k / 2) % k - k / 2; d = d * np.cos(a)
                return d
            return (x - r - E - 3, y - E, z - r - E - 3, x + r + E + 3, y + h + E, z + r + E + 3), lambda X, Y, Z: (Y > y - E) & (q(X, Z) < (r + E) * np.sqrt(np.clip(1 - (np.clip(Y - y - wall, 0, None) / (h - wall + E)) ** 2, 0, 1)))
        s.R.append((e, g, y)); return s
    def way(s, pts, w=2, h=5, e=1.5, floor=True):
        """Chodba po bodoch (x, y podlahy, z); šikmý úsek sa stane schodiskom."""
        for a, b in zip(pts, pts[1:]):
            a, b = np.array(a, float), np.array(b, float); l = math.hypot(b[0] - a[0], b[2] - a[2]) or .1; u = ((b[0] - a[0]) / l, (b[2] - a[2]) / l)
            def g(E, a=a, b=b, l=l, u=u):
                def fn(X, Y, Z):
                    t = ((X - a[0]) * u[0] + (Z - a[2]) * u[1]) / l; q = np.abs(-(X - a[0]) * u[1] + (Z - a[2]) * u[0]); fl = a[1] + (b[1] - a[1]) * np.clip(t, 0, 1); k = (w + E) / l * .9
                    return (t > -k) & (t < 1 + k) & (q < w + E) & (Y > fl - E) & (Y < fl + h + E - (q / (w + E)) ** 2 * 1.6)
                return (min(a[0], b[0]) - w * 2 - E - 1, min(a[1], b[1]) - E - 1, min(a[2], b[2]) - w * 2 - E - 1, max(a[0], b[0]) + w * 2 + E + 1, max(a[1], b[1]) + h + E + 1, max(a[2], b[2]) + w * 2 + E + 1), fn
            s.R.append((e, g, None if floor else 1e9)); s.v.trail.append((a, b, max(1.3, w * .55)))
        return s
    def build(s):
        v = s.v
        for e, g, y in s.R: v.put(*g(e), s.w, only=None)
        s.v.hull = getattr(v, "hull", False) | (v.g > 0)
        for e, g, y in s.R:
            v.put(*g(0), None)
        for e, g, y in s.R:
            if y == 1e9: continue
            b, f = g(0); lo = (b[0], b[1] - 1.2, b[2], b[3], b[4], b[5]); v.put(lo, lambda X, Y, Z: f(X, Y + 1, Z) & ~f(X, Y, Z), s.f, only=s.w)
        return s


def bridge(v, a, b, w=2, sag=0, mat="floor", rail="dark", arch=False): most(v, a, b, w, sag, mat, rail, arch); v.trail.append((np.array(a, float), np.array(b, float), max(1.3, w * .55)))


def free_ways(v):
    """Posledný krok: cesta po chodbách a točitých schodoch musí ostať voľná, aj keď ju ozdoby zastavali."""
    for a, b, w in v.trail:
        l = math.hypot(b[0] - a[0], b[2] - a[2]) or .1; u = ((b[0] - a[0]) / l, (b[2] - a[2]) / l); k = 1. / l
        def f(X, Y, Z, lo, hi): t = ((X - a[0]) * u[0] + (Z - a[2]) * u[1]) / l; q = np.abs(-(X - a[0]) * u[1] + (Z - a[2]) * u[0]); fl = a[1] + (b[1] - a[1]) * np.clip(t, 0, 1); return (t > -k) & (t < 1 + k) & (q < w) & (Y > fl + lo) & (Y < fl + hi)
        bx = (min(a[0], b[0]) - w - 2, min(a[1], b[1]) - 2, min(a[2], b[2]) - w - 2, max(a[0], b[0]) + w + 2, max(a[1], b[1]) + 5, max(a[2], b[2]) + w + 2)
        v.put(bx, lambda X, Y, Z: f(X, Y, Z, 0, 3.6), None); v.put(bx, lambda X, Y, Z: f(X, Y, Z, -1.1, 0), "floor", only="air")
    for q in v.helix: _spiral(v, *q)


def spiral(v, *q, **k): v.helix.append((*q, k)); _spiral(v, *q, k)


def _spiral(v, x, z, y0, y1, R, w, pitch, *more):
    mat, rail, turn, _ = (*more[:-1], *("floor", None, 0.)[len(more) - 1:], 0)
    """Točitá rampa pri stene šachty (po premene na bloky schodisko)."""
    def fn(X, Y, Z, th=1.2):
        a = (np.arctan2(Z - z, X - x) + turn) / (2 * math.pi) % 1; q = np.hypot(X - x, Z - z); k = np.round((Y - y0) / pitch - a); f = y0 + (k + a) * pitch
        return (q < R + .6) & (q > R - w) & (Y < f) & (Y > f - th) & (Y > y0 - 1) & (Y < y1)
    def up(X, Y, Z): a = (np.arctan2(Z - z, X - x) + turn) / (2 * math.pi) % 1; q = np.hypot(X - x, Z - z); k = np.floor((Y - y0) / pitch - a); f = y0 + (k + a) * pitch; return (q < R) & (q > R - w) & (Y > f) & (Y < f + 3.6) & (f > y0 - 1) & (f < y1 + .3)
    v.put((x - R - 1, y0 - 1, z - R - 1, x + R + 1, y1 + 4, z + R + 1), up, None); v.put((x - R - 1, y0 - 1, z - R - 1, x + R + 1, y1, z + R + 1), fn, mat)
    if rail:
        def fr(X, Y, Z): a = (np.arctan2(Z - z, X - x) + turn) / (2 * math.pi) % 1; q = np.hypot(X - x, Z - z); k = np.round((Y - y0) / pitch - a); f = y0 + (k + a) * pitch; return (q < R - w + 1) & (q > R - w) & (Y < f + 1) & (Y > f - 1.2) & (Y > y0 - 1) & (Y < y1)
        v.put((x - R - 1, y0 - 1, z - R - 1, x + R + 1, y1, z + R + 1), fr, rail)


def mob(v, n, *pts, kind="guard", yaw=180.): [v.ent(x, y, z, f"{n}_{kind}", yaw) for x, y, z in pts]
def chest(v, x, y, z, face="south", rich=False): v.b(x, y, z, f"chest[facing={face}]"); v.be[v.idx(x, y, z)] = {"id": "minecraft:barrel", "LootTable": f"realms_world:chests/{v.n}" + ("_king" if rich else "")}
def lamps(v, *pts): [v.b(x, y, z, "lamp") for x, y, z in pts]
def lantern(v, x, y, z, l=3): [v.b(x, y - i, z, "wall_wall") for i in range(l)]; v.b(x, y - l, z, "lamp")
def pillars(v, xs, zs, y0, y1, r=1., mat="pillar", cap="trim", light=True):
    for x in xs:
        for z in zs: v.rot(x, z, y0, y1, r, mat, 0 if r > 1.2 else 4, math.pi / 4); v.rot(x, z, y0, y0 + 1, r + .6, cap, 4, math.pi / 4); v.rot(x, z, y1 - 1, y1, r + .6, cap, 4, math.pi / 4); light and [v.b(x + a * (r + .5) - (a < 0) * 0, y0 + 3, z, "lamp") for a in (-1, 1)]
def soil(v, R, seed, amp=1.6):
    """Kúsok krajiny okolo vchodu, okraj klesá pod zem."""
    q = fbm(seed, 9); v.terrain(lambda x, z: amp * (q(x, z) - .5) * (np.hypot(x, z) > 5) - np.clip(np.hypot(x, z) - R + 5, 0, 99) * 1.1, lambda x, z: np.hypot(x, z) < R, bottom=lambda x, z: -6 + 0 * x * z, cliff=3)


# ================================================================ dvanásť dungeonov
@dun("dwarf", 72, 74)
def _(v, r):
    """Zabudnutá kováčňa: šachta s točitou rampou a obrím závažím, dole vyhňa s lávou a nákovou, na ktorej čaká kráľ."""
    m = Mine(v, "rock", "floor"); soil(v, 17, 3); m.dome(-14, -44, 0, 9, 44 + 5, 45, 2); m.way([(-5, -44, 0), (4, -44, 0)], 3, 7); m.dome(18, -44, 0, 16, 24, 9, 3); m.way([(-14, -19, 7), (-14, -19, 16)], 2, 5); m.vault(-20, -19, 16, -8, -9, 28); m.way([(-14, -35, -7), (-14, -35, -15)], 2, 5); m.vault(-21, -35, -27, -7, -26, -15); m.build()
    v.rot(-14, 0, -44, 4, 9.9, "wall", only="rock"); [v.rot(-14, 0, y, y + 1, 10, "trim", only="wall") for y in (-38, -30, -22, -14, -6)]; v.rot(-14, 0, -44, 0, 9, None); spiral(v, -14, 0, -43.9, 0, 9, 3.4, 11, "floor", "dark"); v.rot(-14, 0, -45, -44, 9, "floor")
    # veža nad šachtou so závažím
    v.rot(-14, 0, -4, 7, 11, "wall", 8, .39); v.rot(-14, 0, -4, 7, 9, None); v.rot(-14, 0, 6, 8, 11.8, "metal", 8, .39); v.rot(-14, 0, 6, 8, 9, None); [v.arch(-14 + a * 10, 0, b * 10, 4.4, 5.4, 3, None, "x" if a else "z") for a, b in ((1, 0), (0, 1), (0, -1))]; roof(v, -14, 0, 8, 12, 13, "bell", 8, .39)
    [v.b(-14, y, 0, "wall_wall") for y in range(-24, 18)]; v.rot(-14, 0, -30, -24, 3, "metal", 6); v.rot(-14, 0, -31, -29.6, 3.8, "dark", 6); v.rot(-14, 0, -25, -23.6, 1.6, "dark", 6); [v.b(-14 + 9 * math.cos(a), y, 9 * math.sin(a), "lamp") for y in range(-42, 2, 8) for a in np.arange(y, y + 6.2, 1.57)]
    # vyhňa: láva dookola, mostíky, nákova uprostred
    v.rot(18, 0, -49, -44, 18, "rock"); v.rot(18, 0, -48, -44, 15, None); [v.b(x, -47, z, "minecraft:lava") for x in range(3, 34) for z in range(-15, 16) if math.hypot(x + .5 - 18, z + .5) < 15]; v.rot(18, 0, -48, -44, 9.4, "floor"); v.rot(18, 0, -45, -44, 10, "dark"); v.box(0, -46, -3, 12, -44, 3, "floor"); v.box(0, -44, -3.5, 9, -43, -2.5, "dark"); v.box(0, -44, 2.5, 9, -43, 3.5, "dark")
    v.box(14, -44, -2, 24, -42.5, 2, "metal"); v.box(16.5, -42.5, -1.4, 21.5, -41, 1.4, "metal"); v.box(13, -41, -2, 23, -39, 2, "metal"); v.plate([(23, -39), (28, -39), (23, -41)], "z", -1.4, 1.4, "metal")
    for a in np.arange(.52, 6.2, 1.047): x, z = 18 + 13.6 * math.cos(a), 13.6 * math.sin(a); v.rot(x, z, -48, -28, 1.6, "pillar"); v.rot(x, z, -36, -34, 2.3, "trim", 6); v.b(x - 1.8 * math.cos(a), -38, z - 1.8 * math.sin(a), "lamp")
    w = V("dwarf", 24, 30, 24); dwarf_statue(w, 0, 0, 0, .62); _paste(v, w, 31, -44, 0) if False else None; v.rot(18, 0, -26, -20, lambda t: 5 + 3 * t, None)
    # pokladnica a spálňa strážcov
    pillars(v, (-18, -10), (20, 25), -19, -11, .9); chest(v, -14, -19, 26); chest(v, -17, -19, 26); v.crest(-14, -14, 28, "north"); pillars(v, (-19, -9), (-24, -18), -35, -27, .9); chest(v, -14, -35, -26, "south"); v.crest(-14, -30, -28, "south"); [v.box(x, -35, z, x + 2, -34, z + 4, "planks") for x in (-20, -10) for z in (-22,)]
    mob(v, "dwarf", (-14, -19, 20), (-11, -19, 23), (-14, -35, -20), (-17, -35, -22), (-9, -44, 0), (-14, -44, 5), (14, -44, 6), (14, -44, -6)); mob(v, "dwarf", (24.5, -44, 4), kind="king", yaw=90.); chest(v, 25, -44, -5, "west", True)


@dun("elf", 66, 76)
def _(v, r):
    """Koreňová krypta: dutý kmeň, korene sa točia dole okolo mesačného stĺpa do siene s jazerom a kruhom trónov."""
    m = Mine(v, "wall", "floor"); soil(v, 19, 5); m.dome(0, -40, 0, 20, 17, 6, 3); m.dome(0, -41, 0, 7, 45, 44, 2); m.way([(0, -17, 5), (0, -17, 14)], 2, 5); m.dome(0, -17, 19, 6, 9, 3); m.way([(0, -22, -5), (0, -22, -13)], 2, 5); m.dome(0, -22, -18, 6, 9, 3); m.build()
    v.rot(0, 0, -23, 1, 7, None); v.curve([(0, -40, 0, 1.6), (0, -20, 0, 1), (0, 0, 0, .8), (0, 10, 0, .7)], 1, "glass"); spiral(v, 0, 0, -39.9, 0, 7, 3, 10, "log", None)
    for i in range(9):
        a = i * .7; v.curve([(9 * math.cos(a), 4, 9 * math.sin(a), 1.7), (16 * math.cos(a + .3), 1.4, 16 * math.sin(a + .3), 1.2), (21 * math.cos(a + .4), -3, 21 * math.sin(a + .4), .7)], 1, "log")
        v.curve([(7.4 * math.cos(a), -22, 7.4 * math.sin(a), 1.5), (12 * math.cos(a + .5), -26, 12 * math.sin(a + .5), 1.4), (18 * math.cos(a + .9), -34, 18 * math.sin(a + .9), 1.6), (19.4 * math.cos(a + 1), -41, 19.4 * math.sin(a + 1), 2)], 1, "log")
    v.rot(0, 0, 0, 22, lambda t: 9.4 - 2.4 * t + 2 * (1 - t) ** 5, "log"); v.rot(0, 0, 0, 24, lambda t: 7 - 1.6 * t, None); v.arch(0, 0, 9, 5, 8, 4, None, point=1.3); v.arch(0, 0, -9, 5, 8, 4, None, point=1.3)
    for i in range(7): a = i * .9; x, z, y = 11 * math.cos(a), 11 * math.sin(a), 24 + i % 3 * 3; v.curve([(4 * math.cos(a), 17, 4 * math.sin(a), 2), (8 * math.cos(a), 21, 8 * math.sin(a), 1.4), (x, y, z, .9)], 1, "log"); [v.ell(x + r.uniform(-2, 2), y + r.uniform(-1, 1.5), z + r.uniform(-2, 2), r.uniform(4, 6), r.uniform(1.8, 2.6), r.uniform(4, 6), "leaves", only="air") for _ in range(3)]
    v.ell(0, 27, 0, 8, 3, 8, "leaves", only="air"); v.rot(0, 0, 23, 24, 5.6, None)
    v.rot(0, 0, -43, -40, 21, "wall"); v.rot(0, 0, -42, -40, 13, None); fluid(v, 0, 0, 13, -42, -41); v.rot(0, 0, -42, -40, 5.6, "floor"); v.rot(0, 0, -41, -40, 6, "metal"); [v.box(-1.6 if q % 2 else (5 if q == 0 else -14), -41, -1.6 if q % 2 == 0 else (5 if q == 1 else -14), 1.6 if q % 2 else (14 if q == 0 else -5), -40, 1.6 if q % 2 == 0 else (14 if q == 1 else -5), "floor") for q in range(4)]; spiral(v, 0, 0, -39.9, -22, 7, 3, 10, "log")
    for i in range(12):
        a = i * math.pi / 6 + .26; x, z = 16.4 * math.cos(a), 16.4 * math.sin(a); v.rot(x, z, -40, -37, 1.3, "wall", 4, a); v.rot(x + 1.2 * math.cos(a), z + 1.2 * math.sin(a), -40, -32, lambda t: 1.4 * (1 - t) + .4, "metal", 4, a); v.b(x + 1.2 * math.cos(a), -32, z + 1.2 * math.sin(a), "lamp"); i % 3 == 0 and v.b(11 * math.cos(a), -42, 11 * math.sin(a), "lamp")
    for z, y in ((19, -17), (-18, -22)): tree(v, 3 if z > 0 else -3, z, y, 2, 4) if False else None; v.ell(0, y + 9, z, 4, 1.2, 4, "leaves"); lamps(v, (-4, y, z), (3, y, z), (0, y + 7, z)); chest(v, 0, y, z + (3 if z > 0 else -4), "north" if z > 0 else "south"); v.crest(0, y + 4, z + (6 if z > 0 else -7), "north" if z > 0 else "south"); mob(v, "elf", (-3, y, z), (3, y, z - 1))
    mob(v, "elf", (10, -40, 10), (-10, -40, 10), (-10, -40, -10), (10, -40, -10)) if False else mob(v, "elf", (15, -40, 0), (-15, -40, 0), (0, -40, 15)); mob(v, "elf", (0, -40, -15), kind="king", yaw=0.); chest(v, 0, -40, -18, "south", True); lamps(v, *[(6.4 * math.cos(a), y, 6.4 * math.sin(a)) for y in range(-36, 0, 6) for a in (y, y + 3.1)])


@dun("dusk", 60, 84)
def _(v, r):
    """Obrátená katedrála: visí zo stropu priepasti hlavou dolu, vládkyňa čaká pod jej najdlhšou vežou."""
    m = Mine(v, "rock", "floor"); soil(v, 20, 11); m.dome(0, -44, 0, 21, 44, 30, 3); m.way([(0, -1, 26), (0, -9, 16)], 2.4, 6); m.build(); v.terrain(lambda x, z: 0 * x * z - np.clip(np.hypot(x, z) - 20, 0, 99), lambda x, z: np.hypot(x, z) < 25, bottom=lambda x, z: -5 + 0 * x * z); v.way = None
    m2 = Mine(v, "wall", "floor"); m2.way([(0, 0, 27), (0, -9, 16)], 2.4, 5.4); m2.build(); v.arch(0, 0, 27, 7, 9, 1.5, "dark", point=1.4); v.arch(0, 0, 27, 4.8, 7, 3, None, point=1.4); [v.rot(s * 5, 27, -2, 13, lambda t: 1.4 * (1 - t) + .3, "dark", 4, .78) for s in (-1, 1)]; [v.rot(17 * math.cos(a), 17 * math.sin(a), -3, 9 + 9 * abs(math.cos(a * 1.5)), lambda t: 1.8 * (1 - t) + .3, "wall", 4, a) for a in np.arange(2.3, 7.2, .54)]; [v.rot(x, z, -3, h, lambda t: 2.4 * (1 - t) + .3, "dark", 6) for x, z, h in ((0, 0, 24), (6, -5, 17), (-6, -4, 19), (4, 6, 13), (-5, 5, 12))]; [v.b(x, 1, z, "lamp") for x, z in ((3, 1), (-4, 1), (0, -4))]
    # katedrála hlavou dolu: loď, veže, okná, oporné rebrá
    v.box(-7, -20, -14, 7, -5, 12, "wall"); v.box(-5.5, -18, -12.5, 5.5, -6, 10.5, None); v.put((-9, -31, -16, 9, -19, 14), lambda x, y, z: np.abs(x) < 8 * (1 - (-20 - y) / 11), "roof", only="air"); v.box(-7.5, -20.5, -14.5, 7.5, -19.5, 12.5, "trim")
    for z in (-9, -3, 3, 9): v.put((-7, -19, z - 1.4, 7, -8, z + 1.4), lambda x, y, zz: (np.abs(x) > 5.4) & (np.abs(zz - z) < 1.3 * np.clip((y + 19) / 4, 0, 1)), "glass"); [v.plate([(s * 7, -7), (s * 12, -5), (s * 12, -7), (s * 7.5, -16)], "z", z + 2.2, z + 3.6, "dark") for s in (-1, 1)]; [v.rot(s * 11, z + 2.9, -14, -5, lambda t: .3 + 1.2 * t, "dark", 4, .78) for s in (-1, 1)]
    for x, z, l, R in ((0, 0, 37, 3.2), (-9, -12, 28, 2.6), (9, -12, 28, 2.6), (-9, 11, 24, 2.4), (9, 11, 24, 2.4)): v.rot(x, z, -l, -5, lambda t: R * np.where(t < .45, t / .45, 1) + .2, "wall" if x else "dark", 6 if x else 8); v.rot(x, z, -l * .58, -l * .58 + 1.2, R + .9, "trim", 6); v.rot(x, z, -5 - (l - 5) * .55, -8, max(.3, R - 1), "glass", 6); v.b(x, -l - 1, z, "lamp")
    v.box(-2, -18, -12.5, 2, -17, 10.5, "floor"); v.box(-3, -10, 11, 3, -9, 18, "floor"); v.box(-2.4, -9, 9, 2.4, -4, 13.5, None); v.box(-5.5, -10, -12.5, 5.5, -9, 11, "floor"); v.box(-5.5, -9, -12.5, 5.5, -6, 10.5, None); [lamps(v, (s * 5, -9, z)) for s in (-1, 0.8) for z in (-11, -5, 1, 7)]
    # cesta dole: rampa po stene priepasti
    v.box(-2, -10, -21, 2, -9, -12, "dark"); v.arch(0, -9, -14, 3, 3.4, 3, None); spiral(v, 0, 0, -43.9, -9, 21, 3.2, 35, "floor", "dark", math.pi / 2); v.rot(0, 0, -45, -44, 21, "floor"); v.rot(0, 0, -44.9, -44, 9, "dark", 8); v.rot(0, 0, -44.9, -44, 7.4, "floor", 8); v.put((-9, -45, -9, 9, -43, 9), lambda x, y, z: (y < -44) & (np.hypot(x, z) < 6.4) & (np.hypot(x - 2.4, z) > 5), "glass")
    for i in range(10): a = i * .628 + .3; v.curve([(20 * math.cos(a), -44, 20 * math.sin(a), 1.1), (17 * math.cos(a + .2), -38, 17 * math.sin(a + .2), .8), (18.6 * math.cos(a + .5), -30, 18.6 * math.sin(a + .5), .4)], 1, "log"); v.b(17 * math.cos(a), -44, 17 * math.sin(a), "bloom"); i % 2 and v.b(19.5 * math.cos(a), -36 + i, 19.5 * math.sin(a), "lamp")
    # svetlo: lampy na stĺpikoch v kruhu okolo vládkyne, bez nich je dno priepasti čierne
    for i in range(10): a = i * .628 + .62; x, z = 14.5 * math.cos(a), 14.5 * math.sin(a); v.b(x, -44, z, "pillar"); v.b(x, -43, z, "pillar"); v.b(x, -42, z, "lamp"); i % 2 or v.b(9.5 * math.cos(a), -45, 9.5 * math.sin(a), "lamp")
    v.trail.append((np.array([0, -9, 17.]), np.array([0, -9, -19.]), 1.6)); chest(v, -4, -9, -11, "south"); chest(v, -4, -9, 9, "north"); chest(v, 4, -44, -14, "south", True); mob(v, "dusk", (0, -9, 4), (-3, -9, -6), (3, -9, -2), (12, -44, 8), (-12, -44, 8), (13, -44, -6), (-13, -44, -6)); mob(v, "dusk", (0, -44, -13), kind="king", yaw=0.)


@dun("hill", 70, 56, y0=36)
def _(v, r):
    """Sudová pivnica: pod starým mlynom vedú obrie sudy ako miestnosti, posledná je dutá tekvica veľká ako kostol."""
    m = Mine(v, "soil", "planks"); soil(v, 20, 7); m.way([(0, 0, 13), (0, -8, 4), (0, -14, -5)], 2.4, 5); m.vault(-7, -16, -22, 7, -3, -7) ; m.way([(6, -16, -15), (14, -16, -15)], 2, 4.6); m.way([(-6, -16, -15), (-13, -16, -15)], 2, 4.6); m.vault(-28, -16, -22, -13, -5, -8, "x"); m.vault(14, -16, -22, 28, -5, -8, "x"); m.way([(20, -16, -9), (20, -22, 2), (15, -26, 9), (9, -30, 11)], 2.2, 5); m.dome(-3, -30, 12, 17, 19, 6, 2); m.build()
    # tri obrie sudy: dosky a obruče
    for x0, x1, z0, z1, ax in ((-7, 7, -22, -7, "z"), (-28, -13, -22, -8, "x"), (14, 28, -22, -8, "x")):
        cy = -9.5; R = 7.6; cx, cz = (x0 + x1) / 2, (z0 + z1) / 2; L = (z1 - z0) / 2 if ax == "z" else (x1 - x0) / 2
        def fn(X, Y, Z, a, b): u, w2 = (X - cx, Z - cz) if ax == "z" else (Z - cz, X - cx); q = np.hypot(u, Y - cy) + (w2 / L) ** 2 * 1.2; return (np.abs(w2) < L) & (q > a) & (q < b) & (Y > -16)
        v.put((x0 - 3, -18, z0 - 3, x1 + 3, 0, z1 + 3), lambda X, Y, Z: fn(X, Y, Z, 7, 8.6), "planks", only="solid"); v.put((x0 - 3, -18, z0 - 3, x1 + 3, 0, z1 + 3), lambda X, Y, Z: fn(X, Y, Z, 6.6, 8.6) & (np.abs(np.abs(Z - cz if ax == "z" else X - cx) - L * .55) < .6), "metal")
    [lantern(v, x, -3, -15, 4) for x in (0, -21, 21)]
    for x, z in ((-25, -20), (-19, -20), (-25, -11), (24, -20), (18, -20), (25, -11)): v.rot(x, z, -16, -12.6, lambda t: 1.6 + .7 * np.sin(t * math.pi), "planks"); v.rot(x, z, -14.8, -14, 2.5, "metal")
    # tekvica
    v.ell(-3, -21, 12, 19, 13, 19, "roof", only="solid"); [v.curve([(-3, -9.4, 12, .8), (-3 + 12 * math.cos(a), -13, 12 + 12 * math.sin(a), .8), (-3 + 17.4 * math.cos(a), -21, 12 + 17.4 * math.sin(a), .8), (-3 + 15 * math.cos(a), -30, 12 + 15 * math.sin(a), .8)], .8, "dark") for a in np.arange(.2, 6.3, .7854)]
    for i in range(60): a, q = r.random() * 6.28, r.random() ** .5 * 14; r.random() < .5 and v.b(-3 + q * math.cos(a), -30, 12 + q * math.sin(a), r.choice(("sprout", "bloom")))
    v.rot(-3, 12, -30.9, -30, 6, "dark"); v.rot(-3, 12, -30.9, -30, 5, "floor"); [lamps(v, (-3 + 15 * math.cos(a), -29, 12 + 15 * math.sin(a))) or lantern(v, -3 + 8 * math.cos(a), -15, 12 + 8 * math.sin(a), 3) for a in np.arange(0, 6.2, 1.2566)]
    # mlyn na povrchu, dvere v kopci
    v.ell(0, 0, 2, 14, 6, 11, "turf", only="air"); v.way = None; v.arch(0, 0, 13, 7, 7, 3.5, "dark"); v.arch(0, 0, 13, 5, 6, 4, None); m3 = Mine(v, "wall", "planks"); m3.way([(0, 0, 13), (0, -8, 4)], 2.4, 5); m3.build(); v.rot(0, 14.6, 0, 6, .1, None); v.rot(0, -2, 4, 17, lambda t: 5.4 - 1.4 * t, "wall", 8, .39); v.rot(0, -2, 6, 16, lambda t: 4 - 1.2 * t, None); v.rot(0, -2, 9, 10, 5.4, "dark", 8, .39); roof(v, 0, -2, 17, 5, 7, "bell", 8, .39); v.box(-1, 13, 2, 1, 15, 6, "dark")
    for a in (.5, 2.07, 3.64, 5.21): v.tube([(0, 14, 5.6), (11 * math.cos(a), 14 + 11 * math.sin(a), 5.6)], .6, "dark"); v.plate([(math.cos(a) * 3, 14 + math.sin(a) * 3), (math.cos(a) * 11, 14 + math.sin(a) * 11), (math.cos(a) * 11 - math.sin(a) * 3, 14 + math.sin(a) * 11 + math.cos(a) * 3), (math.cos(a) * 3 - math.sin(a) * 3, 14 + math.sin(a) * 3 + math.cos(a) * 3)], "z", 5, 5.9, "roof")
    lamps(v, (-4, 0, 16), (3, 0, 16)); chest(v, -26, -16, -15, "east"); chest(v, 26, -16, -15, "west"); chest(v, 0, -16, -20, "south"); chest(v, -3, -30, 25, "north", True); mob(v, "hill", (-3, -16, -14), (3, -16, -17), (-20, -16, -14), (-22, -16, -17), (21, -16, -16), (18, -16, -13), (8, -30, 8), (-12, -30, 6)); mob(v, "hill", (-3, -30, 20), kind="king", yaw=180.)


@dun("drake", 74, 74)
def _(v, r):
    """Dračia kostra: vchádza sa papuľou, chodba vedie medzi rebrami a končí v hniezde s vajcami nad lávou."""
    m = Mine(v, "rock", "floor"); soil(v, 16, 13); m.way([(0, 0, 20), (0, -6, 12)], 3.2, 7); m.vault(-7, -20, -4, 7, -7, 14) if False else m.way([(0, -6, 12), (0, -18, -4)], 5, 9); m.way([(0, -18, -4), (-9, -26, -14), (-20, -31, -10), (-22, -36, 2)], 4.4, 9); m.dome(-6, -40, 14, 19, 24, 8, 3); m.way([(5, -18, -4), (16, -18, -6)], 2, 5); m.dome(21, -18, -7, 6, 9, 3); m.build()
    P = [(0, -9, 14, 1.2), (0, -8, 6, 1.3), (0, -9, -4, 1.4), (-9, -17, -14, 1.4), (-20, -22, -10, 1.3), (-22, -27, 2, 1.1)]; 
    Q = [(0, -5, 13), (0, -11, 4), (0, -18, -4), (-5, -22, -9), (-9, -26, -14), (-15, -28, -12), (-20, -31, -10), (-21, -33, -4)]
    for i, (a, b) in enumerate(zip(Q, Q[1:])):
        for k in (0, .5):
            c = [a[j] + (b[j] - a[j]) * k for j in range(3)]; l = math.hypot(b[0] - a[0], b[2] - a[2]); u = (-(b[2] - a[2]) / l, (b[0] - a[0]) / l)
            for s in (-1, 1): v.curve([(c[0], c[1] + 9, c[2], 1.1), (c[0] + u[0] * s * 3.4, c[1] + 7.6, c[2] + u[1] * s * 3.4, .9), (c[0] + u[0] * s * 4.9, c[1] + 4, c[2] + u[1] * s * 4.9, .8), (c[0] + u[0] * s * 4.2, c[1] - .5, c[2] + u[1] * s * 4.2, .6)], .8, "planks", n=5); v.b(c[0] + u[0] * s * 4, c[1] + 2, c[2] + u[1] * s * 4, "lamp") if k and i % 2 == 0 else None
    # lebka draka nad vchodom
    v.ell(0, 7, 14, 9, 6.4, 9, "wall"); v.put((-7, 4, 14, 7, 12, 31), lambda x, y, z: (np.abs(x) < 7 - (z - 14) * .16) & (y < 10.5 - (z - 14) * .2) & (y > 6.4), "wall"); v.put((-7, -2, 14, 7, 2, 30), lambda x, y, z: (np.abs(x) < 6.4 - (z - 14) * .16) & (y < 0) & (y > -2), "wall"); v.box(-3.4, 0, 6, 3.4, 6.4, 34, None); [v.b(x, 0, 0, "lamp") for x in ()]
    for i, z in enumerate(range(17, 31, 3)): [v.rot(s * (6 - (z - 14) * .16), z, 6.8 - 3.6, 7, lambda t: .2 + .8 * t, "planks") or v.rot(s * (6 - (z - 14) * .16), z + 1.5, -.5, 2.4, lambda t: .9 - .8 * t, "planks") for s in (-1, 1)]
    for s in (-1, 1): v.ell(s * 6.6, 9.6, 15, 2, 1.6, 2.4, None); v.b(s * 6 - (s > 0), 9, 14, "lamp"); v.curve([(s * 5, 11, 10, 1.7), (s * 9, 14, 4, 1.4), (s * 10, 19, -2, 1), (s * 8, 24, -3, .5)], 1, "dark"); v.curve([(s * 8, 7, 9, 1.2), (s * 13, 8, 4, .9), (s * 15, 11, 0, .4)], 1, "dark"); v.b(s * 1.6, 9, 28.5, "dark")
    v.way = None; m4 = Mine(v, "wall", "floor"); m4.way([(0, 0, 21), (0, -6, 12)], 3.2, 6.2); m4.build()
    # hniezdo: láva, ostrov z hnevu a konárov, vajcia
    x0, z0 = -6, 14; v.rot(x0, z0, -45, -40, 21, "rock"); v.rot(x0, z0, -44, -40, 18, None); [v.b(x, -43, z, "minecraft:lava") for x in range(-24, 13) for z in range(-4, 33) if math.hypot(x + .5 - x0, z + .5 - z0) < 18]; v.rot(x0, z0, -44, -40, 12, "rock"); v.rot(x0, z0, -41, -40, 12.4, "floor"); v.way = None; v.box(-25, -44, -2, -19, -36, 8, "rock") ; bridge(v, (-22, -36, 3), (-13, -40, 9), 2.4, 0, "floor", "dark", False); v.box(-25, -36, -2, -19, -29, 6, None); v.box(-25, -37, -2, -19, -36, 4.5, "floor")
    for i in range(26): a = i * .7; v.curve([(x0 + 10.6 * math.cos(a), -39.6, z0 + 10.6 * math.sin(a), .6), (x0 + 11.6 * math.cos(a + .35), -38 + i % 3 * .7, z0 + 11.6 * math.sin(a + .35), .6), (x0 + 10.4 * math.cos(a + .7), -39, z0 + 10.4 * math.sin(a + .7), .6)], .6, "log", n=5) if not (3.0 < a % 6.283 < 4.7) else None
    for x, z, k, t in ((-2, 21, 2.2, "dark"), (2, 17, 1.7, "metal"), (-7, 23, 1.6, "wall"), (3, 11, 1.4, "dark")): v.rot(x, z, -40, -40 + k * 2.7, lambda u: k * np.sqrt(np.clip(1 - ((u - .36) / .66) ** 2, 0, 1)), t); v.b(x, -40 + k * 1.2, z - k, "lamp")
    for a in (.4, 1.4, 2.4, 5.2): x, z = x0 + 16.6 * math.cos(a), z0 + 16.6 * math.sin(a); v.curve([(x, -45, z, 2.4), (x * .98, -32, z, 1.6), (x0 + 13 * math.cos(a), -20, z0 + 13 * math.sin(a), 1.2)], 2, "rock"); v.b(x0 + 14.4 * math.cos(a), -36, z0 + 14.4 * math.sin(a), "lamp")
    chest(v, 22, -18, -9, "west"); chest(v, 21, -18, -3, "north"); lamps(v, (18, -18, -11), (24, -18, -4)); v.crest(26.5, -14, -7, "west"); chest(v, 3, -40, 14, "west", True); mob(v, "drake", (20, -18, -7), (0, -18, -3), (3, -12, 2), (-9, -26, -13), (-19, -31, -9), (-10, -40, 9), (-12, -40, 15)); mob(v, "drake", (-4, -40, 16), kind="king", yaw=90.)


@dun("orc", 68, 60, y0=40)
def _(v, r):
    """Kostená jama: aréna zapustená do zeme, dookola tribúny, klietky a obrie kly; kráľ sedí na lebke."""
    soil(v, 33, 17, 1.); m = Mine(v, "wall", "floor"); m.way([(0, -26, 24), (0, -26, 14)], 3, 6); m.way([(0, -26, 24), (0, -26, 28)], 2.4, 5); [m.way([(s * 14, -26, 0), (s * 23, -26, 0)], 2.4, 5) for s in (-1, 1)]; [m.hall(s * 26.5 - 5, -26, -5, s * 26.5 + 5, -20, 5) for s in (-1, 1)]; m.build()
    v.rot(0, 0, -28, 0, lambda t: 17 + 10 * t, "rock"); v.rot(0, 0, -26, 1, lambda t: 15 + np.floor(np.clip(t - .3, 0, 1) * 8) * 1.7, "wall"); 
    v.rot(0, 0, -26, 3, lambda t: 14 + np.floor(np.clip(t - .28, 0, 1) * 8.4) * 1.7, None); v.rot(0, 0, -27, -26, 14.4, "floor"); v.rot(0, 0, -26.9, -26, 6, "dark"); v.rot(0, 0, -26.9, -26, 5, "floor"); v.rot(0, 0, -18.6, -17.6, 15.4, "trim", only=["wall", "rock"]); m.v = v
    for s in (-1, 1): v.arch(s * 15, -26, 0, 5, 5.4, 5, None, "x"); [v.b(s * 14.5, y, z, "wall_wall") for y in range(-26, -21) for z in (-2, 0, 1)] if False else None
    v.arch(0, -26, 16, 6, 6.4, 6, None)
    # schodisko z povrchu po tribúnach
    v.put((-30, -27, 10, -20, 2, 30), lambda x, y, z: False & (x > 0), "floor"); v.put((-3, -26, 12, 3, 1, 30), lambda x, y, z: (y < (z - 13) * 1.75 - 17.4) & (z > 14), "floor", only="air") ; v.put((-3, -17.6, 13, 3, 1, 27), lambda x, y, z: y < -17.6 + (z - 14) * 1.5, "floor", only="air")
    spiral(v, 0, 0, -25.9, -17.5, 14.2, 2.6, 16.6, "planks", None, -math.pi / 2)
    for i in range(10):
        a = i * .628 + .31; c, q = math.cos(a), math.sin(a); v.curve([(27 * c, -3, 27 * q, 2.4), (31 * c, 6, 31 * q, 2), (28 * c, 15, 28 * q, 1.4), (20 * c, 20, 20 * q, .6)], 2, "wall"); v.b(25 * c, 1, 25 * q, "lamp"); v.b(13.6 * c, -21, 13.6 * q, "lamp")
    w = V("orc", 40, 40, 40); skull(w, 0, 1, 0, 1.15, True); _paste(v, w, 0, -26, -11)
    for s in (-1, 1): [v.b(s * 26.5 + x, y, z, "dark_wall") for x in (-1,) for y in range(-26, -21) for z in (-4, -2, 2, 4)]; chest(v, s * 30, -26, 0, "west" if s > 0 else "east"); lamps(v, (s * 26, -26, 4), (s * 26, -26, -5)); mob(v, "orc", (s * 24, -26, 0), (s * 28, -26, 3), (s * 9, -26, 6)); [post(v, s * 7, z, 0, 5) for z in (29,)]
    chest(v, 0, -26, 28, "north"); chest(v, 5, -26, -11, "south", True); mob(v, "orc", (0, -26, 25), (5, -26, 3), (-5, -26, 3)); mob(v, "orc", (0, -26, -3), kind="king", yaw=0.)


def gear(v, x, y, z, R, w, axis="z", mat="metal", teeth=12): ring(v, x, y, z, R, R * .3, w, mat, axis, teeth=teeth); [v.tube([(x, y, z), (x + (R * .8 * math.cos(a) if axis == "z" else 0), y + R * .8 * math.sin(a), z + (0 if axis == "z" else R * .8 * math.cos(a)))], w * .5 + .2, "dark") for a in np.arange(.3, 6.4, math.pi / 3)]; v.ell(x, y, z, w + 1.4, w + 1.4, w + 1.4, "dark")


@dun("goblin", 74, 70)
def _(v, r):
    """Stroj pod zemou: schádza sa komínom, prechádza sa medzi ozubenými kolesami a barón čaká na taviacom kotli."""
    m = Mine(v, "wall", "metal"); soil(v, 16, 19); m.dome(14, -20, 8, 6, 24, 23, 2); m.vault(-18, -24, 2, 12, -10, 14, "x"); m.way([(-15, -24, 4), (-15, -30, -7)], 2.4, 6); m.vault(-22, -40, -26, 22, -16, -6, "x", 3); m.way([(11, -20, 8), (7, -24, 8)], 2, 5); m.build()
    # komín na povrchu
    v.rot(14, 8, -4, 13, lambda t: 8.2 - 1.6 * t, "wall"); v.rot(14, 8, -4, 13, 5.4, None); v.rot(14, 8, 12, 14, 7.8, "metal"); v.rot(14, 8, 12, 14, 5.4, None); v.rot(14, 8, 5, 6.4, 8.2, "dark", only="wall"); v.arch(14, 0, 16, 4.6, 5.6, 4, None); spiral(v, 14, 8, -19.9, 0, 6, 2.8, 10, "planks", "dark", -math.pi / 2); gear(v, 5, 5, 11, 5, 1, "z"); gear(v, 23, 3, 12, 4, 1, "z", "dark")
    for x, z in ((3, 3), (25, 1), (6, -2)): v.curve([(x, -4, z, 1), (x, 7 + x % 5, z, 1), (x + (14 - x) * .5, 9 + x % 5, z + (8 - z) * .5, 1)], 1, "dark")
    # chodba piestov
    for x in (-14, -7, 0, 6): v.rot(x, 12, -24, -10, 1.4, "dark"); v.rot(x, 12, -19 + x % 4, -16 + x % 4, 2.4, "metal"); v.b(x + 2.4, -22, 13, "lamp"); v.box(x - 1, -13, 2, x + 1, -12, 14, "dark")
    gear(v, -11, -17, 2.6, 5.4, .9); gear(v, -2, -18, 2.6, 4, .9, "z", "dark"); gear(v, 5, -16, 2.6, 4.6, .9)
    # veľká hala: kotol, kolesá, lávky
    for x, y, R, z in ((-14, -29, 9, -26), (4, -27, 11, -26), (17, -31, 7, -26)): gear(v, x, y, z, R, 1.2, "z", "metal" if x != 4 else "dark", 14)
    for x, R in ((-6, 6), (12, 8)): gear(v, x, -28, -6.6, R, 1, "z", "roof", 12)
    v.rot(4, -15, -40, -35, lambda t: 8.6 - .6 * t, "dark"); v.rot(4, -15, -36, -34.6, 9, "metal"); v.rot(4, -15, -36, -34, 7, "floor"); v.rot(4, -15, -35.2, -34.6, 2.4, None); [v.b(4 + a, -36, -15 + b, "lamp") for a in (-1, 0) for b in (-1, 0)]; v.box(-10, -41, -18, -4, -35, -13, None); bridge(v, (-12, -40, -15), (-4, -34.7, -15), 2.2, 0, "metal", "dark", False)
    v.way = None; v.box(-18, -40, -10, -12, -31, -6, None); bridge(v, (-15, -30, -7), (-15, -40, -20), 2.2, 0, "metal", "dark", False); [v.box(x, -42, -28, x + 2, -41 + 1, -4, "dark") for x in (-20, -2, 18)]
    for x in (-20, -10, 0, 10, 20): v.box(x - .5, -20, -27, x + .5, -17, -5, "dark"); lantern(v, x, -18, -16, 5)
    for x, z in ((-20, -23), (20, -23), (20, -9)): v.rot(x, z, -40, -18, 1.8, "roof"); [v.rot(x, z, y, y + 1, 2.4, "metal") for y in (-38, -31, -24)]; v.b(x - (2 if x > 0 else -2), -36, z, "lamp")
    # svetlo: žiarovky v plášti kotla a rad lámp nízko nad halou
    for i in range(12): a = i * .5236; v.b(4 + 8 * math.cos(a), -37, -15 + 8 * math.sin(a), "lamp")
    for x in (-15, -5, 13, 18): lantern(v, x, -18, -10, 11); lantern(v, x, -18, -21, 11)
    chest(v, -16, -24, 8, "east"); chest(v, 9, -24, 5, "south"); chest(v, -20, -40, -17, "east"); chest(v, 19, -40, -16, "west", True); mob(v, "goblin", (-8, -24, 9), (0, -24, 7), (-13, -24, 9), (-18, -40, -12), (-8, -40, -22), (14, -40, -20), (15, -40, -10), (-3, -40, -9)); mob(v, "goblin", (4, -34, -17), kind="king", yaw=90.)


@dun("sea", 66, 64, y0=44)
def _(v, r):
    """Vnútro ulity: špirála sa zužuje a krúti dolu okolo perly, v strede je suchá sieň pod sklenou kupolou."""
    m = Mine(v, "wall", "floor"); soil(v, 17, 23); P = []
    for i in range(27): t = i / 26; a = -math.pi / 2 + t * 2 * math.pi * 1.75; q = 25 - 11 * t; P.append((q * math.cos(a), -34 * t ** .9 - 1, -q * math.sin(a)))
    for i, (a, b) in enumerate(zip(P, P[1:])): m.way([a, b], 3.4 - i * .05, 6.4 - i * .05, 1.5)
    m.dome(0, -38, 0, 13, 20, 4, 2); m.way([P[-1], (P[-1][0] * .7, -38, P[-1][2] * .7)], 2.4, 5); m.build(); v.rot(0, 0, -36, -17, lambda t: 14.6 * np.sqrt(np.clip(1 - np.clip(t - .1, 0, 1) ** 2, 0, 1)), "glass", only="wall")
    for i, p in enumerate(P[1:-1]):
        a = math.atan2(p[2], p[0]); c, s = math.cos(a), math.sin(a); mat = "dark" if i % 2 else "panel"
        [v.curve([(p[0] + c * u, p[1] + h, p[2] + s * u, .7) for u, h in ((-4, 0), (-4.2, 3.4), (-2, 6), (0, 6.6), (2, 6), (4.2, 3.4), (4, 0))], .7, "dark", n=4)] if i % 2 else None
        i % 3 == 0 and v.b(p[0] + c * 3, p[1], p[2] + s * 3, "lamp")
    # perla na mušli
    v.rot(0, 0, -39, -37, lambda t: 5 + t * 2, "dark", 10); v.rot(0, 0, -38, -36.6, 6, None); v.ell(0, -33.4, 0, 4, 4, 4, "wall"); v.ell(0, -33.4, 0, 3, 3, 3, "lamp") if False else None; [v.b(3.6 * math.cos(a), -34 + h, 3.6 * math.sin(a), "lamp") for a in np.arange(0, 6.2, 1.05) for h in (0,)]; [v.curve([(6 * math.cos(a), -38, 6 * math.sin(a), 1), (8 * math.cos(a), -35, 8 * math.sin(a), .8), (7.4 * math.cos(a), -31, 7.4 * math.sin(a), .5)], 1, "dark") for a in np.arange(0, 6.2, .7854) if abs(a - 1.5708) > .1]
    for i in range(12): a = i * .5236; v.rot(12 * math.cos(a), 12 * math.sin(a), -38, -30, .8, "pillar", 4, a); i % 2 and v.b(11 * math.cos(a), -38, 11 * math.sin(a), "lamp")
    # ulita na povrchu
    from mesta import shell; shell(v, 0, 0, -4, 8.6, 17, 3.4, "wall", "dark", 0.); v.arch(0, 0, 25, 0.1, .1, .1, None); m5 = Mine(v, "wall", "floor"); m5.way([(0, 0, 28), P[0], P[1]], 3, 6); m5.build(); v.rot(0, 27, -1, 9, .1, None); ring(v, 0, 2, 27, 6, 1.6, 1.2, "dark", "z", 0); v.box(-3, 0, 24, 3, 5.4, 33, None); lamps(v, (-5, 0, 29), (4, 0, 29))
    for s in (-1, 1): v.curve([(s * 7, -3, 24, 1.4), (s * 10, 5, 25, 1), (s * 8, 10, 26, .6)], 1, "log"); v.curve([(s * 10, 5, 25, .8), (s * 13, 9, 24, .5)], .6, "log")
    G = lambda i: (P[i][0], P[i][1] + .6, P[i][2]); mob(v, "sea", G(5), G(6), G(11), G(12), G(17), G(21), (9, -38, 3), (-9, -38, 3)); mob(v, "sea", (0, -38, 9.4), kind="king", yaw=180.); chest(v, 0, -38, -10, "south", True); [chest(v, P[i][0] * 1.05, math.floor(P[i][1] + .5), P[i][2] * 1.05, "south") for i in (7, 16, 21)]


@dun("giant", 72, 66, y0=44)
def _(v, r):
    """Hrobka obra: všetko je trikrát väčšie ako hráč – schody, dvere, meč; kráľ stráži mŕtveho obra v ľade."""
    m = Mine(v, "wall", "floor"); soil(v, 18, 29); m.way([(0, 0, 32), (0, -20, 10)], 5, 13, 2); m.vault(-9, -20, -2, 9, -3, 10); m.way([(0, -20, -2), (0, -30, -12)], 4.4, 11, 2) if False else None; m.vault(-16, -30, -31, 16, -5, 0); [m.way([(s * 9, -20, 4), (s * 17, -20, 4)], 2.4, 6) for s in (-1, 1)]; [m.hall(s * 23 - 6, -20, -1, s * 23 + 6, -11, 9) for s in (-1, 1)]; m.build()
    # obrie schody: stupne po dvoch blokoch s malými schodíkmi uprostred
    v.put((-5, -31, -13, 5, -19, 1), lambda x, y, z: (y < np.floor((z + 12) / 2.4) * 2 - 30) & (z < .5), "wall", only=["air"]) if False else None
    v.box(-9, -31, -9, 9, -20, 0, None); v.put((-9, -31, -9, 9, -20, 0), lambda x, y, z: y < np.floor((z + 9) / 1.8) * 2 - 28, "wall"); v.put((-1.5, -31, -11, 1.5, -20, 0), lambda x, y, z: y < (z + 10) * 1. - 30, "floor")
    v.put((-9, -31, -9, 9, -3, 0), lambda x, y, z: (np.abs(x) > 7) & (y < -20), "wall")
    v.put((-5, -21, 9, 5, 0, 32), lambda x, y, z: False & (x > 0), "floor")
    # stĺpy, ľadové okná
    pillars(v, (-12, 12), (-27, -20, -13), -30, -9, 1.8); pillars(v, (-7, 7), (1, 8), -20, -7, 1.2)
    # ľadová rakva s obrom
    v.box(-6, -30, -28, 6, -28.6, -13, "dark"); v.box(-6.5, -29, -28.5, 6.5, -28, -12.5, "metal"); v.box(-5, -28, -27.4, 5, -21, -13.6, "glass"); v.box(-4, -28, -26.4, 4, -22, -14.6, None); v.ell(0, -26, -24.6, 2, 2, 2, "roof"); v.box(-3, -28, -22.4, 3, -25, -17, "dark"); [v.box(s * 2.7 - .9, -28, -22, s * 2.7 + .9, -26, -17, "roof") for s in (-1, 1)]; [v.box(s * 1.4 - 1, -28, -17, s * 1.4 + 1, -26.4, -14.8, "planks") for s in (-1, 1)]; v.box(-2.4, -28, -26.2, 2.4, -27, -23, "metal"); [v.b(s * 4.2 - (s > 0), -28, z, "lamp") for s in (-1, 1) for z in (-26, -16)]
    # meč zabodnutý pred rakvou
    v.plate([(-1.6, -13), (1.6, -13), (1.4, -29), (0, -31), (-1.4, -29)], "z", -11.4, -10.2, "metal") if False else None
    v.plate([(8.6, -14), (11.4, -14), (11.2, -28), (10, -31), (8.8, -28)], "z", -9, -7.8, "metal"); v.box(6, -14, -9.4, 14, -12.6, -7.4, "dark"); v.box(9.4, -12.6, -9, 10.6, -8, -7.8, "dark"); v.ell(10, -7.4, -8.4, 1.3, 1.3, 1.3, "metal")
    # brána na povrchu
    v.box(-9, -4, 26, 9, 17, 33, "wall"); v.arch(0, 0, 30, 13, 15, 5, "dark"); v.arch(0, 0, 30, 10, 13, 6, None); v.box(-10, 16, 25.5, 10, 18.5, 33.5, "metal"); [v.rot(x, 29.5, 18, 18 + h, lambda t: 1.9 * (1 - t) + .2, "roof", 5) for x, h in ((-7, 8), (-3.4, 12), (0, 16), (3.4, 12), (7, 8))]; v.box(-5, -1, 27, 5, 0, 35, "floor"); m6 = Mine(v, "wall", "floor"); m6.way([(0, 0, 30), (0, -20, 10)], 5, 12, 0); m6.build(); [v.rot(s * 13, 31, -3, 10, lambda t: 2.6 * (1 - t) + .3, "roof", 5) for s in (-1, 1)]; [v.b(s * 5 - (s > 0), y, z, "lamp") for s in (-1, 1) for z, y in ((26, 1), (20, -5), (14, -11))]
    for s in (-1, 1): chest(v, s * 27, -20, 4, "west" if s > 0 else "east"); lamps(v, (s * 23, -20, 8), (s * 23, -20, -1)); v.box(s * 23 - 3, -20, 0, s * 23 + 3, -18, 2, "planks"); mob(v, "giant", (s * 22, -20, 5), (s * 9, -30, -14)); v.crest(s * 29 - (s < 0), -15, 4, "west" if s > 0 else "east")
    v.crest(0, -12, -31.4, "south"); chest(v, 0, -30, -30, "south", True); mob(v, "giant", (0, -20, 6), (0, -20, 3)); mob(v, "giant", (0, -30, -11), kind="king", yaw=0.)


@dun("bird", 66, 92, y0=8)
def _(v, r):
    """Rozbitá veža búrok: visí vo vzduchu, medzi kusmi sa skáče po obláčikoch a hore je hniezdo vládcu."""
    isle(v, 17, 14, 16, 31); spiral(v, 0, 0, -2, 14, 19, 3, 15, "wall", "dark"); v.hull = np.zeros(v.g.shape, bool); tower(v, 0, 0, 14, 14, 7, 0, "wall", None, 7, 6, band="metal"); v.arch(0, 14, 7, 4, 5.6, 4, None, point=1.2); spiral(v, 0, 0, 14.1, 27, 5.9, 2.4, 8, "floor")
    v.put((-9, 23, -9, 9, 30, 9), lambda x, y, z: y > 26 + 1.6 * np.sin(x * .9) + 1.4 * np.cos(z * 1.1), None); F = fbm(8, 5)
    # kusy veže vo vzduchu
    seg = [(9, 34, 6, 6, 7), (-10, 42, 3, 6, 8), (2, 51, -10, 6.4, 7)]
    for i, (x, y, z, R, h) in enumerate(seg):
        v.rot(x, z, y, y + h, R, "wall"); v.rot(x, z, y + 1, y + h + 1, R - 1.2, None); v.rot(x, z, y - 4, y, lambda t: R * t ** .6, "rock"); v.rot(x, z, y, y + 1, R + .6, "metal"); v.put((x - R - 1, y + 2, z - R - 1, x + R + 1, y + h + 1, z + R + 1), lambda X, Y, Z: (Y > y + h - 3.4 + 2.4 * np.sin(np.arctan2(Z - z, X - x) * 2 + i)) | ((np.abs(((np.arctan2(Z - z, X - x) * 6 / (2 * math.pi)) % 1) - .5) < .16) & (Y < y + 5.4)), None); lamps(v, (x, y + 1, z)); chest(v, x + 2, y + 1, z + 2, "north") if i else chest(v, x - 2, y + 1, z + 2, "north"); mob(v, "bird", (x - 2, y + 1, z), (x + 2, y + 1, z - 2))
    # hniezdo
    v.rot(0, 4, 57, 62, lambda t: 5 + 8 * t ** .5, "rock"); v.rot(0, 4, 61, 62, 13.4, "floor"); v.rot(0, 4, 61, 62, 6, "metal"); v.rot(0, 4, 61, 62, 5, "floor"); [v.curve([(12.4 * math.cos(a), 61.6, 4 + 12.4 * math.sin(a), .8), (13.6 * math.cos(a + .3), 63.4, 4 + 13.6 * math.sin(a + .3), .7), (12.6 * math.cos(a + .6), 62.4, 4 + 12.6 * math.sin(a + .6), .6)], .7, "log", n=5) for a in np.arange(0, 6.2, .42)]
    for s in (-1, 1): v.curve([(s * 9, 62, -5, 1.6), (s * 14, 70, -7, 1.3), (s * 12, 79, -6, .9), (s * 6, 83, -5, .4)], 1, "metal"); [v.plate([(s * (11.5 + i * .3), 64 + i * 3.4), (s * (19 - i * 1.2), 62 + i * 4.4), (s * (20 - i * 1.6), 65 + i * 4.4), (s * (11.5 + i * .2), 67 + i * 3.2)], "z", -7, -5.8, ("wall", "dark", "roof", "wall")[i % 4]) for i in range(4)]
    ring(v, 0, 74, -7, 6, 1.4, 1, "metal", "z", 12); v.b(0, 74, -7, "lamp"); [v.b(11 * math.cos(a), 62, 4 + 11 * math.sin(a), "lamp") for a in np.arange(.3, 6.4, .9)]
    def climb(xa, za, f0, x, z, R, top, way=1):
        """Obláčiky stúpajú po kružnici okolo ďalšieho kusa veže; posledný končí pri prielome v stene."""
        a0 = math.atan2(za - z, xa - x); n = top - f0; q = R + 2.4
        for i in range(1, n + 1):
            a = a0 + way * i * 2.7 / q; X, Z = x + q * math.cos(a), z + q * math.sin(a); y = f0 + i; v.rot(X, Z, y, y + 3.6, 1.6, None); v.rot(X, Z, y - 1, y, 1.6, ("dark", "roof")[i % 2]); v.rot(X, Z, y - 2, y - 1, 1, "rock"); i % 3 == 0 and v.b(X, y - 2, Z, "lamp")
        v.tube([(X, y + 1.7, Z), (x + (R - 3) * math.cos(a), y + 1.7, z + (R - 3) * math.sin(a))], 1.6, None)
    X0, Z0, F0 = 0, 0, 27
    for k, (x, y, z, R, h) in enumerate(seg): climb(X0, Z0, F0, x, z, R, y + 1, (-1) ** k); X0, Z0, F0 = x, z, y + 1
    climb(X0, Z0, F0, 0, 4, 13.4, 62)
    mob(v, "bird", (3, 14, 11), (-3, 14, 11), (5, 62, 8), (-5, 62, 8)); mob(v, "bird", (0, 62, 0), kind="king", yaw=0.); chest(v, 0, 62, -4, "south", True)


@dun("fox", 70, 62, y0=42)
def _(v, r):
    """Tisíc brán: karmínové brány schádzajú pod zem k čiernemu zrkadlu vody, nad ktorým sedí deväťchvostá socha."""
    m = Mine(v, "wall", "floor"); soil(v, 18, 37); P = [(0, 0, 30), (0, -5, 22), (8, -11, 14), (16, -17, 6), (14, -23, -6), (4, -28, -12)]; m.way(P, 3, 8); m.dome(-10, -34, -4, 17, 24, 10, 3); m.way([(4, -28, -12), (-2, -30, -10)], 3, 8); m.way([(17, -17, 6), (24, -17, 6)], 2, 5); m.hall(24, -17, 1, 32, -10, 11); m.build()
    for a, b in zip(P, P[1:]):
        l = math.hypot(b[0] - a[0], b[2] - a[2]); u = ((b[0] - a[0]) / l, (b[2] - a[2]) / l); n = int(l / 2.6)
        for i in range(n):
            t = (i + .5) / n; x, y, z = (a[j] + (b[j] - a[j]) * t for j in range(3)); p = (-u[1], u[0]); y = math.floor(y)
            for s in (-1, 1): v.tube([(x + p[0] * s * 2.7, y - .5, z + p[1] * s * 2.7), (x + p[0] * s * 2.7, y + 6.4, z + p[1] * s * 2.7)], .55, "dark")
            v.tube([(x - p[0] * 3.4, y + 6.8, z - p[1] * 3.4), (x + p[0] * 3.4, y + 6.8, z + p[1] * 3.4)], .6, "dark"); v.tube([(x - p[0] * 2.7, y + 5.4, z - p[1] * 2.7), (x + p[0] * 2.7, y + 5.4, z + p[1] * 2.7)], .4, "metal"); i % 2 == 0 and v.b(x, y + 5, z, "lamp")
    # vchod: veľká brána a rad malých
    torii(v, 11, 13, 31); torii(v, 8, 10, 25) ; v.box(-3, -1, 26, 3, 0, 34, "floor"); v.box(-2.4, 0, 28, 2.4, 7, 34, None); [post(v, s * 7, 30, 0, 3, "wall_wall") for s in (-1, 1)]; [tree(v, x, z, 0, 2, x) for x, z in ((-12, 18), (-9, 4))]
    # sieň so zrkadlom
    v.rot(-10, -4, -37, -34, 18, "rock"); v.rot(-10, -4, -36, -34, 15, None); fluid(v, -10, -4, 15, -36, -34); v.rot(-10, -4, -36, -34, 7.4, "floor", 8, .39); v.rot(-10, -4, -35, -34, 8, "dark", 8, .39); v.rot(-10, -4, -34.9, -34, 6.4, "floor", 8, .39); bridge(v, (-1, -30, -10), (-6, -34, -6), 2.4, 0, "planks", "dark", False); [v.b(-10 + 13 * math.cos(a), -34, -4 + 13 * math.sin(a), "lamp") for a in np.arange(0, 6.2, .5236)]
    c = (-10, 9); v.rot(c[0], c[1], -36, -31, 4.6, "dark", 8, .39); v.ell(c[0], -27.5, c[1] - 1, 2.8, 3.8, 3, "wall"); v.ell(c[0], -23, c[1] - 1.8, 2.4, 2, 2.2, "wall"); v.ell(c[0], -23.6, c[1] - 4, 1, .8, 1.4, "wall"); [v.plate([(c[0] + s * .6, -21.6), (c[0] + s * 2.4, -21.8), (c[0] + s * 1.9, -18.4)], "z", c[1] - 2.4, c[1] - 1.4, "wall") for s in (-1, 1)]; [v.b(c[0] + s * 1.2 - .5, -23, c[1] - 4, "lamp") for s in (-1, 1)]; [v.box(c[0] + s * 1.4 - .7, -31, c[1] - 4, c[0] + s * 1.4 + .7, -26, c[1] - 2.6, "wall") for s in (-1, 1)]
    for i in range(9): a = (i - 4) * .3; v.curve([(c[0], -30, c[1] + 1, .8), (c[0] + 4 * math.sin(a), -26 + 3 * math.cos(a), c[1] + 2, 1.1), (c[0] + 8 * math.sin(a), -24 + 7 * math.cos(a), c[1] + 1.6, 1.2), (c[0] + 9.4 * math.sin(a), -22.6 + 9.6 * math.cos(a), c[1] + 1, .5)], 1, "wall", n=7); v.ell(c[0] + 9.2 * math.sin(a), -22.8 + 9.2 * math.cos(a), c[1] + 1, 1, 1, 1, "metal")
    chest(v, 30, -17, 6, "west"); chest(v, 28, -17, 9, "north"); lamps(v, (25, -17, 1), (31, -17, 1)); v.crest(33 - .4, -13, 6, "west"); chest(v, -10, -34, 2, "north", True); mob(v, "fox", (27, -17, 4), (26, -17, 8), (8, -10.5, 14), (15, -16.5, 7), (14, -22.5, -5), (-6, -34, -8), (-14, -34, -8), (-14, -34, 0)); mob(v, "fox", (-10, -34, -1), kind="king", yaw=180.)


@dun("dune", 70, 72)
def _(v, r):
    """Obrátená pyramída: stupne klesajú do zeme, na dne sú dvere medzi mačkami a za nimi sieň so slnečným kruhom."""
    v.terrain(lambda x, z: 0 * x * z - np.clip(np.maximum(np.abs(x), np.abs(z)) - 29, 0, 99), lambda x, z: np.maximum(np.abs(x), np.abs(z)) < 33, bottom=lambda x, z: -6 + 0 * x * z, cliff=3); H = lambda x, z: 2 * np.floor((np.maximum(np.abs(x), np.abs(z)) - 5.99) / 2) + -22
    v.put((-28, -25, -28, 28, 0, 28), lambda x, y, z: (np.maximum(np.abs(x), np.abs(z)) < 28) & (y > H(x, z) - 4), "wall"); v.put((-28, -25, -28, 28, 3, 28), lambda x, y, z: (np.maximum(np.abs(x), np.abs(z)) < 28) & (y > H(x, z)), None); v.put((-28, -25, -28, 28, 0, 28), lambda x, y, z: (np.maximum(np.abs(x), np.abs(z)) < 28) & (y < H(x, z)) & (y > H(x, z) - 1) & ((np.floor(np.maximum(np.abs(x), np.abs(z)) / 2) % 4) == 0), "dark", only="wall"); v.hull = v.g > 0
    [v.put((-28, -25, -28, 28, 1, 28), lambda x, y, z: (np.abs(x if s else z) < 2.4) & (np.abs(z if s else x) > 5) & (y < np.abs(z if s else x) - 28) & (y > -26), "floor") for s in (0, 1)]; v.box(-6, -25, -6, 6, -22, 6, "floor"); [v.b(a * 27 - (a > 0), 0, b * 27 - (b > 0), "lamp") for a in (-1, 1) for b in (-1, 1)]
    for a in (-1, 1):
        for b in (-1, 1): v.rot(a * 26, b * 26, -3, 15, lambda t: 1.8 - .7 * t, "wall", 4, .78); v.rot(a * 26, b * 26, 15, 18, lambda t: 1.6 * (1 - t), "metal", 4, .78)
    m = Mine(v, "wall", "floor"); m.way([(0, -22, -4), (0, -26, -9)], 2.4, 5) if False else None; m.way([(4, -22, 0), (4, -22, 1)], 1, 1) if False else None
    # studňa v dne a schody pod pyramídu
    m.dome(0, -44, 0, 21, 16, 5, 3, 8); m.dome(0, -30, 0, 4.4, 8.4, 8, 1.4); [m.way([(s * 19, -44, 0), (s * 27, -44, 0)], 2, 5) for s in (-1, 1)]; [m.hall(s * 30 - 3, -44, -4, s * 30 + 3, -38, 4) for s in (-1, 1)]; m.build(); v.rot(0, 0, -43.9, -21, 4.4, None); v.rot(0, 0, -44, -21, 1, "pillar"); spiral(v, 0, 0, -43.9, -22, 4.4, 3.6, 7.4, "floor"); v.put((-6, -44, -6, 6, -30, 6), lambda x, y, z: (np.hypot(x, z) > 4.4) & (np.hypot(x, z) < 5.4), "wall"); v.arch(0, -44, 5, 3.6, 5, 2.4, None, point=1.3); v.arch(0, -44, -5, 3.6, 5, 2.4, None, point=1.3)
    for s in (-1, 1): cat(v, s * 12, -44, 9, .72, s); pillars(v, (s * 9, s * 16), (-9,), -44, -33, 1.2, "pillar", "dark")
    # slnečný kruh pri severnej stene
    ring(v, 0, -36, -18.6, 6, 1.8, 1, "metal", "z", 16); v.ell(0, -36, -18.6, 2.6, 2.6, 1.2, "dark"); v.b(0, -36, -18, "lamp"); [v.b(3 * math.cos(a), -36 + 3 * math.sin(a), -18.6, "lamp") for a in np.arange(0, 6.2, .785)]; v.box(-5, -44, -20, 5, -43, -14, "dark"); v.box(-3, -43, -20, 3, -42, -16, "metal")
    for a in np.arange(.39, 6.4, .785): v.rot(18.6 * math.cos(a), 18.6 * math.sin(a), -44, -36, 1.1, "dark", 8); v.b(17 * math.cos(a), -41, 17 * math.sin(a), "lamp")
    for s in (-1, 1): chest(v, s * 31, -44, 0, "west" if s > 0 else "east"); lamps(v, (s * 30, -44, 3), (s * 30, -44, -4)); mob(v, "dune", (s * 29, -44, 1), (s * 22, -44, 0), (s * 4, -22, 4), (s * 12, -44, -4)); torch = None
    chest(v, 0, -42, -17, "south", True); mob(v, "dune", (0, -43, -13), kind="king", yaw=0.)


# ---------------------------------------------------------------- kontrola a zápis
def walk(v, B, free, y0, jump=0):
    """Prejde dungeon ako hráč (krok hore o blok, pád najviac 3) od povrchu; vráti dosiahnuté miesta."""
    w, h, d = v.w, v.h, v.d; soft = np.zeros((w, h, d), bool); hard = np.zeros((w, h, d), bool); hot = np.zeros((w, h, d), bool)
    for p, s in B.items():
        if s.startswith("minecraft:lava"): hot[p] = True
        elif s.startswith("minecraft:water"): soft[p] = True
        elif s.split("[")[0] in ("sprout", "bloom"): soft[p] = True
        elif not s.startswith("minecraft:air"): hard[p] = True
    Y = np.arange(h)[None, :, None]; ok = ~hard & ~hot & (free | soft | (Y >= y0)); st = np.zeros((w, h, d), bool); st[:, 1:-1] = ok[:, 1:-1] & ok[:, 2:] & (hard[:, :-2] | soft[:, :-2] & ~hot[:, :-2])
    seen = {tuple(p) for p in np.argwhere(st & (Y >= y0 - 1) & (Y <= y0 + 3))} ; seen = {p for p in seen if math.hypot(p[0] - w / 2, p[2] - d / 2) > 12}; todo = list(seen); R = range(-jump - 1, jump + 2)
    while todo:
        x, y, z = todo.pop()
        for a in R:
            for b in R:
                if (a, b) == (0, 0) or (not jump and a and b): continue
                for t in ((1, 0, -1, -2, -3) if not jump else (1, 0, -1, -2)):
                    q = (x + a, y + t, z + b)
                    if q not in seen and 0 <= q[0] < w and 0 < q[1] < h and 0 <= q[2] < d and st[q] and (t < 1 or ok[x, min(h - 1, y + 2), z]) and (t > -1 or ok[q[0], y, q[2]] and ok[q[0], y + 1, q[2]]): seen.add(q); todo.append(q)
    return seen


def build(n, show=False):
    f, w, h, d, y0 = C[n]; v = V(n, w, h, d, y0); v.be = {}; v.trail, v.helix = [], []; v.hull = np.zeros((2 * w, 2 * h, 2 * d), bool); r = random.Random(sum(map(ord, n)) + 5)
    keep = Mine.build
    f(v, r)
    free_ways(v)
    if n != "bird": plants(v, r, 120, w) 
    solid = v.g > 0; hull = v.hull | solid; H = hull[::2, ::2, ::2] | hull[1::2, 1::2, 1::2]; Y = np.arange(h)[None, :, None]
    # nad zemou sa čistí len nad stavbou, pod zemou všetko vo vnútri plášťa
    X, Z = np.meshgrid(np.arange(w) + .5 - w / 2, np.arange(d) + .5 - d / 2, indexing="ij"); R = {"dune": 32, "orc": 31}.get(n, 18); above = (np.hypot(X, Z) < R)[:, None, :] & (Y >= y0) & (Y < y0 + 26) if n not in ("bird",) else np.zeros((w, h, d), bool)
    if n in ("orc", "dune"): above |= np.logical_or.accumulate(H, axis=1) & (Y < y0 + 3)
    # úlomky, ktoré po vyrezaní chodieb ostali visieť vo vzduchu (vtáčie kamene visia naschvál)
    if n != "bird":
        occ = v.g.reshape(w, 2, h, 2, d, 2).any((1, 3, 5)); rest = {tuple(p) for p in np.argwhere(occ).tolist()}; parts = []
        side = [(a, b, c) for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1) if abs(a) + abs(b) + abs(c) == 1]
        while rest:
            q = [rest.pop()]
            for a, b, c in q:
                for e, f, k in side:
                    s = (a + e, b + f, c + k)
                    if s in rest: rest.remove(s); q.append(s)
            parts.append(q)
        for q in sorted(parts, key=len)[:-1]:
            if 2 < len(q) < 120 and min(b for a, b, c in q) - y0 < -4:
                print(n, "visiaci úlomok", len(q), "pri", q[0][0] - w // 2, q[0][1] - y0, q[0][2] - d // 2)
                for a, b, c in q: v.g[2 * a:2 * a + 2, 2 * b:2 * b + 2, 2 * c:2 * c + 2] = 0; v.over.pop((a, b, c), None)
    # postavy musia stáť na zemi, nie v stene
    g = lambda i, j, k: 0 <= i < w and 0 <= j < h and 0 <= k < d and bool(v.g[2 * i:2 * i + 2, 2 * j:2 * j + 2, 2 * k:2 * k + 2].any())
    ents = []
    for x, y, z, k, yaw in v.ents:
        i, j, q = int(x), int(math.floor(y)), int(z); best = next((j + t for t in (0, 1, -1, 2, -2, 3, -3, 4, 5, -4) if g(i, j + t - 1, q) and not g(i, j + t, q) and not g(i, j + t + 1, q)), None)
        if best is None: print(n, "zle stojí", k, x - w / 2, y - y0, z - d / 2); continue
        ents.append((x, best, z, k, yaw))
    v.ents = ents
    for p in list(v.be):
        if v.g[2 * p[0]:2 * p[0] + 2, 2 * p[1]:2 * p[1] + 2, 2 * p[2]:2 * p[2] + 2].any(): print(n, "truhla v stene", p[0] - w / 2, p[1] - y0, p[2] - d / 2)
    B = v.save(W / f"structure/dungeon/{n}.nbt", (H | above), v.be, [TAG], 16)
    seen = walk(v, B, H | above, y0, 2 if n == "bird" else 0); near = lambda x, y, z, k=2: any((x + a, y + t, z + b) in seen for a in range(-k, k + 1) for b in range(-k, k + 1) for t in (0, -1, 1))
    for x, y, z, k, yaw in ents: near(int(x), int(y), int(z)) or print(n, "NEDOSTUPNÝ", k, x - w / 2, y - y0, z - d / 2)
    for p in v.be: near(*p) or print(n, "NEDOSTUPNÁ truhla", p[0] - w / 2, p[1] - y0, p[2] - d / 2)
    low = min(p[1] for p in seen) - y0 if seen else None; print(n, "najnižšie", low, "najvyššie", max([p[1] for p in seen] or [0]) - y0)
    if show:
        preview(v, B, f"/tmp/w/dungeony/{n}.png", scale=7); cut = {p: s for p, s in B.items() if p[0] - w / 2 + p[2] - d / 2 < 1 or p[1] > y0 + 99}; preview(v, cut, f"/tmp/w/dungeony/{n}_rez.png", scale=7)
    return n, len(B), len(ents)


def worldgen():
    for i, n in enumerate(C):
        y0 = C[n][4]; ident = f"realms_world:{n}_dungeon"
        dump(W / f"worldgen/template_pool/{n}_dungeon.json", {"fallback": "minecraft:empty", "elements": [{"weight": 1, "element": {"element_type": "realms_world:dlazdice", "location": f"realms_world:dungeon/{n}", "size": [C[n][1], C[n][2], C[n][3]], "tile": 16, "projection": "rigid"}}]})
        dump(W / f"worldgen/structure/{n}_dungeon.json", {"type": "realms_world:miesto", "site_radius": 30, "site_drop": 8, "biomes": f"realms_world:{n}", "max_distance_from_center": 80, "project_start_to_heightmap": "WORLD_SURFACE_WG", "size": 1, "spawn_overrides": {"monster": {"bounding_box": "full", "spawns": []}}, "start_height": {"absolute": 1 - y0}, "start_pool": ident, "step": "surface_structures", "terrain_adaptation": "none", "use_expansion_hack": False})
        dump(W / f"worldgen/structure_set/{n}_dungeon.json", {"placement": {"type": "minecraft:random_spread", "spacing": 14, "separation": 6, "salt": 8230000 + i * 613, "exclusion_zone": {"other_set": f"realms_world:{n}_city", "chunk_count": 8}}, "structures": [{"structure": ident, "weight": 1}]})
        it = lambda name, a, b, w: {"type": "minecraft:item", "name": name, "weight": w, "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": a, "max": b}}]}; own = [it(f"realms_world:{n}_{k}", a, b, w) for k, a, b, w in (("lamp", 2, 6, 6), ("panel", 6, 16, 5), ("pillar", 6, 16, 5), ("metal", 3, 9, 5), ("glass", 4, 12, 4))]
        dump(W / f"loot_table/chests/{n}.json", {"type": "minecraft:chest", "pools": [{"rolls": {"type": "minecraft:uniform", "min": 3, "max": 5}, "entries": own + [it("minecraft:gold_ingot", 2, 6, 6), it("minecraft:iron_ingot", 3, 9, 7), it("minecraft:emerald", 1, 4, 4), it("minecraft:diamond", 1, 2, 2), it("minecraft:golden_apple", 1, 1, 2), it("minecraft:bread", 2, 6, 6)]}]})
        dump(W / f"loot_table/chests/{n}_king.json", {"type": "minecraft:chest", "pools": [{"rolls": 1, "entries": [it(f"realms_world:{n}_crest_{q}", 1, 1, 1)]} for q in range(9)] + [{"rolls": {"type": "minecraft:uniform", "min": 5, "max": 7}, "entries": [it("minecraft:diamond", 3, 7, 6), it("minecraft:gold_block", 1, 4, 5), it("minecraft:emerald_block", 1, 2, 4), it("minecraft:netherite_scrap", 1, 3, 3), it("minecraft:enchanted_golden_apple", 1, 1, 1), it(f"realms_world:{n}_chest", 1, 2, 3)]}]})


if __name__ == "__main__":
    from multiprocessing import Pool
    Path("/tmp/w/dungeony").mkdir(parents=True, exist_ok=True); show = "nahlad" in sys.argv; want = [a for a in sys.argv[1:] if a in C] or list(C)
    with Pool(4) as p: [print(*q, flush=True) for q in p.starmap(build, [(n, show) for n in want], 1)]
    worldgen()
