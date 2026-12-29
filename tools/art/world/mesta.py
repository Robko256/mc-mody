#!/usr/bin/env python3
"""Hlavné mestá dvanástich národov: každé má inú myšlienku, nie iné farby toho istého domu.

Použitie: python3 tools/art/world/mesta.py [nahlad] [národ …]   → data/realms_world/structure/mesto/<národ>.nbt
Predok mesta je na juhu (+z), zem je y = 0, pod ňou 12 blokov základov, aby mesto sedelo aj na svahu.
"""
import json, math, random, sys
from pathlib import Path
import numpy as np
sys.path.insert(0, str(Path(__file__).resolve().parent))
from narody import N
from vox import V, fbm, noise, preview
from priroda import L, TREES, W, _paste, crag, dump, isle, one, ring, skull, torii
C = {}
AIR = "minecraft:air"


def city(n, w, h, d=None, y0=12, clear=26):
    return lambda f: C.setdefault(n, (f, w, h, d or w, y0, clear))


# ---------------------------------------------------------------- diely
def roof(v, x, z, y, R, H, kind="cone", sides=0, turn=0, mat="roof", tip=True, hollow=True):
    P = {"cone": lambda t: R * (1 - t), "swept": lambda t: R * (1 - t) ** 2.1 + .35, "pagoda": lambda t: R * (1 - t) ** 1.6 + .3, "dome": lambda t: R * np.sqrt(np.clip(1 - t * t, 0, 1)),
         "onion": lambda t: R * np.where(t < .55, np.sqrt(np.clip(1.18 - ((t - .22) / .5) ** 2, 0, 2)), 1.0 * np.clip((1 - t) / .45, 0, 1) ** 1.7 * .87) + .2, "bell": lambda t: R * (1 - t ** .7) + .4}[kind]
    v.rot(x, z, y, y + H, P, mat, sides, turn)
    if hollow and R > 3: v.rot(x, z, y - .1, y + H * .8, lambda t: P(np.clip(t * .8 + .06, 0, 1)) - 1.2, None, sides, turn, only=mat)
    if tip: v.rot(x, z, y + H - .5, y + H + 2, .5, "metal"); v.b(x, y + H + 2, z, "lamp")


def tower(v, x, z, y, h, R, sides=0, mat="wall", rf=None, step=6, win=6, turn=0, taper=0., band="trim", cap="dark", inside=True, glass="glass"):
    P = lambda t: R * (1 - taper * t)
    v.rot(x, z, y, y + h, P, mat, sides, turn)
    if inside and R > 2.4: v.rot(x, z, y, y + h - 1, lambda t: P(t) - 1.1, None, sides, turn)
    for k in range(step, int(h), step):
        q = P(k / h); v.rot(x, z, y + k - 1, y + k, q + .55, band, sides, turn, only=None)
        if inside and R > 2.4: v.rot(x, z, y + k - 1, y + k, q - 1.1, "floor", sides, turn)
    if win and R > 1.8:
        for k in range(0, int(h) - 3, step):
            q = P(k / h)
            v.put((x - R - 1, y + k + 1.5, z - R - 1, x + R + 1, y + k + min(4.5, step - 1.2), z + R + 1), lambda X, Y, Z: (lambda a, r: (np.abs(((a * win / (2 * math.pi)) % 1) - .5) * 2 * math.pi / win * r < .85) & (r > q - 1.6))(np.arctan2(Z - z, X - x) + turn, np.hypot(X - x, Z - z)), glass, only=mat)
    v.rot(x, z, y + h - 1, y + h + .5, P(1) + 1, cap, sides, turn)
    if inside: v.b(x, y + 1, z, "lamp"); [v.b(x, y + k + 1, z, "lamp") for k in range(step, int(h) - 2, step * 2)]
    if rf: roof(v, x, z, y + h + .5, P(1) + rf[2] if len(rf) > 2 else P(1) + 1.8, rf[1], rf[0], sides, turn)


def door(v, x, z, y, face, w=3, h=4, frame="trim", deep=2.2):
    ax = "z" if face in ("s", "n") else "x"; v.arch(x, y, z, w + 2, h + 1, deep * .75, frame, ax); v.arch(x, y, z, w, h, deep + 1, None, ax)


def steps(v, x, z0, z1, y0, y1, w, mat="floor", side="dark"):
    """Schodisko stúpajúce od z1 (dole) k z0 (hore)."""
    f = lambda Z: y0 + (y1 - y0) * np.clip((z1 - Z) / (z1 - z0), 0, 1)
    v.put((x - w / 2 - 1, y0 - 3, min(z0, z1), x + w / 2 + 1, y1 + 1, max(z0, z1)), lambda X, Y, Z: (Y < f(Z)) & (np.abs(X - x) < w / 2), mat); v.put((x - w / 2 - 1, y0 - 3, min(z0, z1), x + w / 2 + 1, y1 + 2, max(z0, z1)), lambda X, Y, Z: (Y < f(Z) + 1) & (np.abs(np.abs(X - x) - w / 2 - .5) < .5), side)


def bridge(v, a, b, w=2, sag=-3., mat="floor", rail="dark", arch=True):
    """Mostík medzi dvoma bodmi (x, y, z); sag < 0 = klenutý hore."""
    a, b = np.array(a, float), np.array(b, float); l = math.hypot(b[0] - a[0], b[2] - a[2]); u = ((b[0] - a[0]) / l, (b[2] - a[2]) / l)
    def T(X, Z): return ((X - a[0]) * u[0] + (Z - a[2]) * u[1]) / l, np.abs(-(X - a[0]) * u[1] + (Z - a[2]) * u[0])
    top = lambda t: a[1] + (b[1] - a[1]) * t - sag * 4 * t * (1 - t)
    bx = (min(a[0], b[0]) - w - 1, min(a[1], b[1]) - 8 + min(0, -sag), min(a[2], b[2]) - w - 1, max(a[0], b[0]) + w + 1, max(a[1], b[1]) + 3 + max(0, -sag), max(a[2], b[2]) + w + 1)
    def m(X, Y, Z, lo, hi, w0, w1): t, q = T(X, Z); return (t > 0) & (t < 1) & (q < w1) & (q >= w0) & (Y > top(t) + (lo(t) if callable(lo) else lo)) & (Y < top(t) + hi)
    v.put(bx, lambda X, Y, Z: m(X, Y, Z, (lambda t: -1.2 - 5 * (2 * t - 1) ** 4) if arch else -1, 0, 0, w), mat); v.put(bx, lambda X, Y, Z: m(X, Y, Z, 0, 1, w - .6, w + .5), rail)


def ground(v, R, seed, amp=2., hill=None, wob=.16):
    """Zem mesta s nepravidelným okrajom, ktorý klesá do okolia."""
    n, e = fbm(seed, 14), fbm(seed + 9, 18)
    edge = lambda x, z: R * (1 - wob + 2 * wob * e(x, z))
    v.terrain(lambda x, z: np.where(True, 0. + (hill(x, z) if hill else 0) + 0 * x, 0) - np.clip(np.hypot(x, z) - edge(x, z) + 5, 0, 99) * .9 + (amp * (n(x, z) - .5) * (np.hypot(x, z) > R * .3)), lambda x, z: np.hypot(x, z) < edge(x, z) + 5); return v


def path(v, pts, w, mat="floor", y=0):
    for a, b in zip(pts, pts[1:]):
        L2 = (b[0] - a[0]) ** 2 + (b[1] - a[1]) ** 2
        def fn(X, Y, Z): t = np.clip(((X - a[0]) * (b[0] - a[0]) + (Z - a[1]) * (b[1] - a[1])) / L2, 0, 1); return np.hypot(X - a[0] - (b[0] - a[0]) * t, Z - a[1] - (b[1] - a[1]) * t) < w
        v.put((min(a[0], b[0]) - w, y - 1, min(a[1], b[1]) - w, max(a[0], b[0]) + w, y, max(a[1], b[1]) + w), fn, mat)
        v.put((min(a[0], b[0]) - w, y, min(a[1], b[1]) - w, max(a[0], b[0]) + w, y + 3, max(a[1], b[1]) + w), fn, None, only=["turf", "soil", "rock"])


def tree(v, x, z, y, k=0, seed=1):
    t = V(v.n, 34, 40, 34, 2); TREES[v.n](t, random.Random(seed), k); _paste(v, t, x, y, z)


def plants(v, r, n, R):
    """Kvety a tráva na trávnik, svetlo nikde nechýba."""
    S = v.surface(); B = v.g[::2, ::2, ::2]; T = v.ids.get("turf", -1)
    for _ in range(n):
        i, k = r.randrange(v.w), r.randrange(v.d); j = S[i, k]
        if 0 <= j < v.h - 1 and B[i, j, k] == T and (i, j + 1, k) not in v.over and v.g[2 * i, 2 * j + 1, 2 * k] == T: v.over[i, j + 1, k] = "bloom" if r.random() < .3 else "sprout"


def fluid(v, x, z, R, y0, y1, what="minecraft:water"):
    for i in range(int(-R - 1), int(R + 2)):
        for k in range(int(-R - 1), int(R + 2)):
            if math.hypot(i, k) < R:
                for y in range(y0, y1): v.b(x + i, y, z + k, what)


def post(v, x, z, y, h=4, mat="pillar"): v.b(x, y, z, "dark"); [v.b(x, y + i, z, mat) for i in range(1, h)]; v.b(x, y + h, z, "lamp")


# ---------------------------------------------------------------- 1. trpaslíci: brána v hore
def dwarf_statue(v, x, y, z, k):
    """Kamenný kráľ opretý o kladivo; k = mierka."""
    b = lambda x0, y0, z0, x1, y1, z1, m="wall": v.box(x + x0 * k, y + y0 * k, z + z0 * k, x + x1 * k, y + y1 * k, z + z1 * k, m)
    v.box(x - 5 * k, y - 3, z - 4 * k, x + 5 * k, y, z + 5 * k, "dark"); v.box(x - 5 * k, y - 1, z - 4 * k, x + 5 * k, y, z + 5 * k, "trim")
    v.plate([(x - 4.2 * k, y), (x + 4.2 * k, y), (x + 3.6 * k, y + 6 * k), (x - 3.6 * k, y + 6 * k)], "z", z - 2.6 * k, z + 2.4 * k, "dark"); b(-3.8, 5, -2.8, 3.8, 6.2, 2.8, "metal"); b(-3.9, 6, -2.6, 3.9, 11, 2.4)
    for s in (-1, 1): v.ell(x + s * 4.6 * k, y + 10 * k, z, 2.2 * k, 1.9 * k, 2.4 * k, "metal"); v.tube([(x + s * 4.8 * k, y + 9 * k, z), (x + s * 4.4 * k, y + 6.4 * k, z + 2 * k), (x + s * 1 * k, y + 6.6 * k, z + 4 * k)], 1.25 * k, "wall"); b(s * 2 - 1.3, 0, .5, s * 2 + 1.3, 1.6, 4)
    v.ell(x, y + 13 * k, z + .2 * k, 2.7 * k, 2.6 * k, 2.6 * k, "wall"); v.plate([(x - 2.7 * k, y + 12.6 * k), (x + 2.7 * k, y + 12.6 * k), (x + 1.6 * k, y + 7.4 * k), (x, y + 6 * k), (x - 1.6 * k, y + 7.4 * k)], "z", z + 1.6 * k, z + 3.6 * k, "metal")
    v.ell(x, y + 14.4 * k, z, 3.1 * k, 2.4 * k, 3.0 * k, "dark", cut=lambda X, Y, Z: Y > y + 14 * k); b(-3.2, 13.7, -3.1, 3.2, 14.5, 3.1, "metal"); b(-.4, 13, 2, .4, 16.8, 3, "metal"); b(-.6, 12.2, 2.4, .6, 13.4, 3.2)
    for s in (-1, 1): v.curve([(x + s * 2.6 * k, y + 15 * k, z, 1 * k), (x + s * 4.8 * k, y + 16 * k, z, .8 * k), (x + s * 5 * k, y + 18.4 * k, z, .5 * k)], .7 * k, "pillar"); v.b(x + s * 1.2 * k - .5, y + 13 * k, z + 2.4 * k, "lamp")
    b(-.5, 0, 3.6, .5, 8, 4.6, "pillar"); b(-2.8, -.2, 2.8, 2.8, 2.4, 5.4, "dark"); b(-3.2, -.3, 2.7, -2.2, 2.6, 5.5, "metal"); b(2.2, -.3, 2.7, 3.2, 2.6, 5.5, "metal")


@city("dwarf", 110, 100, 110)
def _(v, r):
    n, q = fbm(3, 16, 4), fbm(8, 6)
    peaks = ((0, -30, 74, 30), (-30, -26, 50, 22), (31, -28, 56, 22), (-14, -40, 58, 20), (16, -42, 62, 20))
    hill = lambda x, z: np.maximum.reduce([np.clip(H * (1 - (np.hypot(x - a, z - b) / R) ** 1.25), 0, 99) for a, b, H, R in peaks]) * (.72 + .5 * n(x, z)) * np.clip((-z - 5) / 5, 0, 1)
    ground(v, 47, 4, 1.4, hill, .1)
    v.box(-34, -1, -14, 34, 0, 34, "floor", only=["turf", "soil", "rock"])
    # priečelie vytesané do skaly
    v.box(-19, 0, -12, 19, 44, -5, "dark"); v.box(-16, 0, -12, 16, 47, -5.5, "wall"); v.plate([(-20, 44), (20, 44), (13, 52), (0, 58), (-13, 52)], "z", -12, -4, "dark"); v.plate([(-16, 45), (16, 45), (10, 51), (0, 55), (-10, 51)], "z", -12, -4.6, "wall")
    v.arch(0, 0, -5, 18, 31, 3, "metal"); v.arch(0, 0, -5, 15, 29, 14, None); v.arch(0, 0, -8, 12, 26, 12, None)
    for s in (-1, 1):
        for x in (12, 17): v.rot(s * x, -5, 0, 40, 1.9, "pillar", 8, .39); v.rot(s * x, -5, 0, 2, 2.6, "dark", 8, .39); v.rot(s * x, -5, 38, 41, lambda t: 2 + 1.2 * t, "metal", 8, .39); v.rot(s * x, -5, 19, 20, 2.4, "metal", 8, .39)
        dwarf_statue(v, s * 28, 3, 1, 2.05); tower(v, s * 42, -8, -2, 40, 5.5, 8, "wall", ("dome", 6), 7, 8, .39)
    v.box(-20, 33, -6, 20, 34, -3.6, "trim"); v.box(-20, 41, -6, 20, 42, -3.6, "trim"); v.crest(0, 37, -4.5, "south"); v.crest(-7, 37, -4.5, "south"); v.crest(6, 37, -4.5, "south"); v.ell(0, 48, -5, 3.4, 3.4, 2, "metal"); v.ell(0, 48, -4, 2.2, 2.2, 1.6, "lamp")
    # trónna sieň v hore
    v.box(-13, 0, -46, 13, 22, -10, "wall", only="solid"); v.put((-13, 0, -46, 13, 30, -9), lambda x, y, z: (np.abs(x) < 12) & (y < 18 + np.sqrt(np.clip(144 - x * x, 0, 200)) * .8), None); v.box(-12, -1, -46, 12, 0, -9, "floor"); v.box(-1.5, -1, -40, 1.5, 0, 34, "trim")
    for z in range(-42, -10, 7):
        for s in (-1, 1): v.rot(s * 8, z, 0, 19, 1.5, "pillar", 8, .39); v.rot(s * 8, z, 17, 20, lambda t: 1.5 + 2 * t, "metal", 8, .39); v.b(s * 8, 9, z + 2, "lamp"), v.b(s * 5 - .5, 0, z, "lamp"); v.box(s * 11 - 1, 3, z + 2, s * 11 + 1, 10, z + 5, "panel", only="wall")
    v.box(-6, 0, -45, 6, 3, -38, "dark"); steps(v, 0, -38, -33, 0, 3, 8); v.box(-3, 3, -44, 3, 5, -40, "wall"); v.box(-3, 3, -45, 3, 14, -43.6, "metal"); v.crest(0, 9, -43, "south")
    # vyhne: komíny na hrebeni
    for x, z, y, h in ((-27, -24, 26, 22), (25, -26, 30, 24), (-12, -34, 46, 18)): v.rot(x, z, y - 14, y + h, lambda t: 3.6 - t * 1.4, "dark", 8); v.rot(x, z, y + h - 1, y + h + 1, 3, "metal", 8); v.rot(x, z, y + h - 1, y + h + 2, 1.6, "lamp")
    for i in range(46):
        x, y = r.uniform(-34, 34), r.uniform(14, 44); w = v.win(x, y, -30, x + 1, y + 1, 6); col = v.g[w].any((0, 1)); kz = np.argwhere(col)
        if abs(x) > 21 and len(kz): z = (w[2].start + kz.max()) / 2 - v.d / 2; [v.b(x, y + a, z, "lamp") for a in (0,)]; v.b(x, y + 1, z, "metal"); v.b(x, y - 1, z, "metal")
    # rokľa so žeravou riekou a most
    v.box(-60, -10, 13, 60, 0, 21, None); v.box(-60, -10, 12, 60, -8, 22, "rock"); [v.b(x, -8, z, "minecraft:lava") for x in range(-50, 50) for z in range(13, 21) if v.g[tuple(2 * k for k in v.idx(x, -9, z))]]
    for z in (12, 21): v.box(-40, -9, z, 40, 0, z + 1, "dark", only="solid")
    bridge(v, (0, 0, 11), (0, 0, 23), 5, -.8)
    for s in (-1, 1): [post(v, s * 6 - .5, z, 0, 5, "metal") for z in (10, 23, 32)]
    for x, z, h in ((-30, 30, 9), (30, 30, 9), (-18, 31, 7), (18, 31, 7)): tower(v, x, z, 0, h, 4.6, 8, "wall", ("dome", 4), 5, 8, .39); door(v, x, z - 4.6, 0, "n", 2, 3)


@city("elf", 100, 100)
def _(v, r):
    ground(v, 43, 21, 3.); fl = lambda R0, R1, y0, y1, m, **k: v.rot(0, 0, y0, y1, R1, m, **k)
    v.rot(0, 0, -5, 0, 22, "wall"); v.rot(0, 0, -4, 1, 20.5, None); v.rot(0, 0, -5, 0, 11, "floor"); fluid(v, 0, 0, 20.5, -4, -1)
    v.rot(0, 0, -5, 0, 11, "rock"); v.rot(0, 0, -1, 0, 11, "turf")
    for i in range(280):     # prstenec vody ostáva mimo ostrova
        pass
    v.curve([(0, -4, 0, 7), (1, 10, 0, 5), (-1, 28, .5, 4.2), (1, 46, 0, 3.6), (0, 62, 0, 2.4)], 4, "log")
    for i in range(9): q = i * .7; v.curve([(math.cos(q) * 4, 7, math.sin(q) * 4, 2), (math.cos(q) * 9, 1.6, math.sin(q) * 9, 1.6), (math.cos(q) * 13, -3, math.sin(q) * 13, 1.2)], 1.4, "log", 7)
    for i in range(13):
        q = i * 2.4; y = 38 + i * 2.3; l = 25 - i * 1.25; x, z = math.cos(q) * l, math.sin(q) * l; v.curve([(0, y - 9, 0, 2), (x * .5, y - 2, z * .5, 1.5), (x, y, z, .9)], 1.2, "log", 8); one(v, i, x * .95, y + 3, z * .95, 8.4, 3.6)
        for k in range(5): one(v, i * 9 + k, x + math.cos(k * 1.3) * 5.5, y + 2 + (k % 3), z + math.sin(k * 1.3) * 5.5, 4.6, 2.4)
        for k in (-1, 1): v.b(x * .72 + k, y - 4, z * .72, "lamp"), v.b(x * .72 + k, y - 3, z * .72, "metal")
    for k in range(4): one(v, k + 77, math.cos(k * 1.6) * 4, 68 + k, math.sin(k * 1.6) * 4, 7.5, 4)
    # točité schodisko okolo kmeňa a plošiny
    v.put((-11, 0, -11, 11, 48, 11), lambda x, y, z: (lambda a, R: (R < 8.6 - y * .03) & (R > 3.4) & (np.abs(((y - a * 11 / (2 * math.pi)) + 5.5) % 11 - 5.5) < .6) & (y < 46))(np.arctan2(z, x), np.hypot(x, z)), "floor", only="air")
    for y, R in ((22, 13), (35, 11)):
        v.rot(0, 0, y - 1.5, y, lambda t: R - 3 + 3 * t, "floor"); v.rot(0, 0, y, y + 1, R, "trim"); v.rot(0, 0, y, y + 2, R - 1, None, only="trim")
        for i in range(8): q = i * math.pi / 4 + .39; v.rot(math.cos(q) * (R - .8), math.sin(q) * (R - .8), y, y + 6, .6, "pillar")
        v.rot(0, 0, y + 6, y + 7, R + .4, "metal"); v.rot(0, 0, y + 7, y + 11, lambda t: (R + 1.6) * (1 - t) ** 1.6 + 3, "roof"); v.curve([(0, y - 9, 0, 3), (0, y - 1, 0, 5)], 4, "log")
    # päť veží okolo jazera a oblúkové mosty
    T = ((33, 40, 4.4), (25, 56, 5), (31, 46, 4.4), (27, 36, 4.2), (33, 62, 5.2))
    for i, (d, h, R) in enumerate(T):
        q = i * 2 * math.pi / 5 + .95; x, z = math.cos(q) * d, math.sin(q) * d
        tower(v, x, z, -3, h + 3, R, 0, "wall", ("swept", h * .42), 8, 6, taper=.22); v.rot(x, z, h * .55, h * .55 + 3, lambda t: R * .85 + 2.4 * t, "dark"); v.rot(x, z, h * .55 + 3, h * .55 + 4, R + 1.5, "trim"); door(v, x - math.cos(q) * R, z - math.sin(q) * R, 0, "s" if abs(math.sin(q)) > .7 else "e", 2, 4, deep=2)
        for k in range(3): a = q + k * 2.1; X, Z = x + math.cos(a) * (R + 1.6), z + math.sin(a) * (R + 1.6); tower(v, X, Z, h * .5, h * .22, 1.5, 0, "wall", ("swept", 9, 1), 99, 0, inside=False); v.rot(X, Z, h * .5 - 4, h * .5, lambda t: .3 + t * 1.3, "dark")
        bridge(v, (math.cos(q) * 12, 22 if i % 2 else 0, math.sin(q) * 12), (math.cos(q) * (d - R + .5), 24 if i % 2 else 0, math.sin(q) * (d - R + .5)), 1.6, -4 if i % 2 else -1.6)
    for i in range(10):
        q = i * .628 + .3
        if min(abs((q - (k * 2 * math.pi / 5 + .95) + math.pi) % (2 * math.pi) - math.pi) for k in range(5)) > .25: post(v, math.cos(q) * 24, math.sin(q) * 24, 0, 4)
    for i, (x, z) in enumerate(((-36, 14), (14, 38), (38, -12), (-20, -36))): tree(v, x, z, 0, 1, i)


@city("dusk", 96, 104)
def _(v, r):
    ground(v, 42, 31, 3.); v.rot(0, 0, -1, 0, 26, "floor", 6); v.rot(0, 0, -4, 0, 30, "dark", 6, only=["turf", "soil", "rock"]); v.rot(0, 0, 0, 1.5, 21, "dark", 6); v.rot(0, 0, 1.5, 3, 18, "floor", 6)
    steps(v, 0, 17, 25, 0, 3, 9)
    tower(v, 0, 0, 3, 50, 9, 6, "wall", None, 10, 6, taper=.34); roof(v, 0, 0, 52, 7.6, 34, "swept", 6)
    # tŕne: oporné oblúky z rohov vyrastajú k veži
    for i in range(6):
        q = i * math.pi / 3 + math.pi / 6; c, s = math.cos(q), math.sin(q)
        v.curve([(c * 27, -3, s * 27, 2.4), (c * 27, 14, s * 27, 2), (c * 20, 30, s * 20, 1.7), (c * 10, 40, s * 10, 1.3), (c * 5, 47, s * 5, 1)], 1.6, "dark"); v.curve([(c * 26, 16, s * 26, 1.6), (c * 31, 26, s * 31, 1.1), (c * 29, 37, s * 29, .5)], 1, "dark"); v.curve([(c * 18, 32, s * 18, 1.3), (c * 21, 42, s * 21, .9), (c * 18, 51, s * 18, .4)], 1, "dark")
        x, z = c * 17, s * 17; tower(v, x, z, 1, 24 + 4 * (i % 2), 3.6, 6, "wall", ("swept", 18, 1.6), 8, 6, taper=.15); [v.b(c * k, y, s * k, "lamp") for k, y in ((27, 9), (22, 26), (30, 24))]
        for k in range(5): R = 24 - k * 3; v.b(c * R + r.uniform(-1, 1), 33 - abs(k - 2) * 3 - 6, s * R, "metal")
    # polmesiac nad bránou
    v.put((-22, 44, 4, 22, 92, 13), lambda x, y, z: (np.hypot(x, y - 66) < 17) & (np.hypot(x - 1.5, y - 71.5) > 14.6) & (np.abs(z - 9.5) < 1.7 - .06 * np.abs(x)), "metal"); v.put((-22, 44, 4, 22, 92, 13), lambda x, y, z: (np.hypot(x, y - 66) < 15.6) & (np.hypot(x - 1.5, y - 71.5) > 15.4) & (np.abs(z - 9.5) < 2.2), "lamp", only="metal")
    v.tube([(0, 49, 9.5), (0, 47, 5)], 1.6, "dark"); v.ell(0, 70, 9.5, 3.2, 3.2, 2, "lamp"); ring(v, 0, 70, 9.5, 4.6, .9, .7, "metal")
    v.arch(0, 3, 8.5, 9, 17, 2.4, "metal", point=1.5); v.arch(0, 3, 8.5, 6.4, 15, 6, None, point=1.5); v.crest(0, 24, 9, "south")
    v.ell(0, 27.5, 7.6, 3.4, 3.4, 2, "glass"); ring(v, 0, 27.5, 8.2, 4.4, 1.2, 1.2, "metal")
    # tiché jazierka so svetlom a stromy
    for i, (x, z, R) in enumerate(((-29, 20, 6), (30, 17, 6), (-32, -12, 5), (29, -20, 5))): v.ell(x, 0, z, R + 1.5, 3, R + 1.5, "dark"); v.ell(x, .6, z, R + .4, 2.6, R + .4, None); fluid(v, x, z, R, -1, 0); v.b(x, -2, z, "lamp")
    for i, (x, z, k) in enumerate(((-36, 2, 2), (35, 0, 1), (-18, 34, 1), (19, 34, 2), (-20, -33, 2), (14, -37, 1))): tree(v, x, z, 0, k, i)
    for s in (-1, 1): [post(v, s * 6 - .5, z, 0, 5, "dark") for z in (27, 33, 39)]
    path(v, [(0, 24), (0, 44)], 3.4)


@city("hill", 104, 66)
def _(v, r):
    M = ((-24, -14, 17, 13), (6, -24, 21, 17), (32, -6, 15, 11), (-32, 16, 13, 9.5), (28, 24, 13, 9), (-4, -44, 12, 9))
    h = lambda x, z: np.maximum.reduce([H * np.clip(1 - ((x - a) ** 2 + (z - b) ** 2) / R ** 2, 0, 1) ** .62 for a, b, R, H in M]); ground(v, 46, 41, 2., h, .08)
    # obydlia v kopcoch: guľaté dvere, okná, komín, izba
    for i, (a, b, R, H) in enumerate(M[:5]):
        zf = b + R * .86; k = 1 if H < 11 else 1.25
        v.ell(a, 1, zf - 5, 9 * k, 7.6 * k, 6, "wall", cut=lambda x, y, z: y > 0); v.put((a - 11, -1, zf - 6, a + 11, 12, zf + 5), lambda x, y, z: (((x - a) / (9.6 * k)) ** 2 + ((y - 1) / (8.4 * k)) ** 2 < 1) & (((x - a) / (8.4 * k)) ** 2 + ((y - 1) / (7.2 * k)) ** 2 > 1) & (z < zf + 1.6) & (z > zf - 5) & (y > 0), "roof")
        v.ell(a, 1, zf - 7, 8 * k, 6.4 * k, 7, None, cut=lambda x, y, z: (y > 0) & (z < zf - .6)); v.box(a - 7 * k, -1, zf - 13, a + 7 * k, 0, zf + 1, "planks"); v.put((a - 9, 0, zf - 1.4, a + 9, 9, zf + 1), lambda x, y, z: (np.hypot(x - a, y - 1) < 8), None, only="turf")
        ring(v, a, 2.6, zf + .4, 3, 1, 1.2, "metal"); v.put((a - 3, 0, zf - 3, a + 3, 6, zf + 3), lambda x, y, z: np.hypot(x - a, y - 2.6) < 2, None); 
        for s in (-1, 1): v.ell(a + s * 5.4 * k, 3.4, zf, 1.5, 1.5, 2.4, "glass"); ring(v, a + s * 5.4 * k, 3.4, zf + .4, 2.3, .8, .9, "dark"); v.b(a + s * 3.6, 6, zf + .5, "lamp")
        v.rot(a + 5, b, H * .5, H + 4.5, 1.4, "wall", 4, .78); v.rot(a + 5, b, H + 4, H + 5.5, 2, "dark", 4, .78); v.b(a, 5, zf - 8, "lamp"), v.b(a + 3, 1, zf - 10, "lamp"); v.box(a - 6, 0, zf - 13, a + 6, 3, zf - 11.6, "panel", only="air")
        path(v, [(a, zf + 2), (a * .55, zf * .5 + 9), (0, 14)], 1.7)
    # veterný mlyn na najvyššom kopci
    x, z, y = 6, -26, 15; tower(v, x, z, y, 20, 6.6, 8, "wall", None, 7, 4, taper=.3, cap="dark"); roof(v, x, z, y + 20, 7, 10, "bell"); v.rot(x, z, y - 5, y + 1, 7.4, "rock", 8); door(v, x, z + 6.6, y + 1, "s", 2, 4, "dark"); Y, Zz = y + 21, z + 8
    v.tube([(x, Y, z), (x, Y, Zz + 1)], 1.3, "log"); v.ell(x, Y, Zz + 1, 1.8, 1.8, 1.4, "metal")
    for i in range(4):
        q = i * math.pi / 2 + .5; c, s = math.cos(q), math.sin(q); v.tube([(x, Y, Zz), (x + c * 18, Y + s * 18, Zz)], .7, "log")
        v.put((x - 21, Y - 21, Zz - 1, x + 21, Y + 21, Zz + 1), lambda X, YY, Z: (lambda u, w: (u > 4) & (u < 18) & (w > .6) & (w < 5.2) & (np.abs(Z - Zz) < .5) & ~((u % 3.5 < .5) & (w > 4.4)))((X - x) * c + (YY - Y) * s, -(X - x) * s + (YY - Y) * c), "roof")
    # námestie so stromom, stolmi a potokom
    path(v, [(0, 13), (0.1, 13)], 10); path(v, [(0, 14), (0, 46)], 2.6); tree(v, 0, 13, 0, 2, 4)
    for i in range(8): q = i * .785 + .2; post(v, math.cos(q) * 10, 13 + math.sin(q) * 10, 0, 4, "log")
    for s in (-1, 1): v.box(s * 6 - 3.5, .5, 21, s * 6 + 3.5, 1.5, 23, "planks"); v.box(s * 6 - .5, 0, 21.5, s * 6 + .5, 1, 22.5, "dark")
    v.put((-50, -3, 26, 50, 1, 46), lambda X, YY, Z: np.abs(Z - 35 - 4 * np.sin(X * .09)) < 3, "rock", only="solid"); v.put((-50, -1.6, 26, 50, 3, 46), lambda X, YY, Z: np.abs(Z - 35 - 4 * np.sin(X * .09)) < 2.4, None)
    [v.b(X, -2, Z, "minecraft:water") for X in range(-46, 46) for Z in range(26, 46) if abs(Z + .5 - 35 - 4 * math.sin((X + .5) * .09)) < 2.6 and v.g[2 * v.idx(X, -3, Z)[0], 2 * v.idx(X, -3, Z)[1], 2 * v.idx(X, -3, Z)[2]]]
    bridge(v, (0, 0, 31), (0, 0, 39), 2.4, -1.4, "planks", "log")
    for i in range(5): X = -20 + i * 2.6; v.box(X, -1, 24, X + 1, 0, 31, "soil"); [v.b(X, 0, zz, "metal" if (zz + i) % 3 == 0 else "bloom") for zz in range(24, 31)]
    for i, (a, b, k) in enumerate(((40, 8, 1), (-42, -4, 1), (-14, 40, 0), (20, 40, 1), (-38, 34, 1))): tree(v, a, b, 0, k, i)


@city("drake", 116, 100)
def _(v, r):
    n = fbm(51, 13, 4); cone = lambda x, z: (lambda d, a: np.where(d < 10, 46 - (10 - d) * 2.2, np.clip(58 - d * 1.28, 0, 99)) * (.82 + .34 * n(x, z)) * (1 - .10 * np.abs(np.sin(a * 5))) * (d < 46))(np.hypot(x, z + 10), np.arctan2(z + 10, x)); ground(v, 50, 52, 2., lambda x, z: np.clip(cone(x, z), 0, 60), .08)
    v.ell(0, 44, -10, 9.5, 9, 9.5, None, cut=lambda x, y, z: y > 34); v.rot(0, -10, 30, 37, 10, "lamp", only="solid"); [v.b(x, 37, z - 10, "minecraft:lava") for x in range(-7, 8) for z in range(-7, 8) if math.hypot(x, z) < 7.5]
    for i in range(7): q = i * .9 + .2; P = [(math.cos(q + .12 * math.sin(k)) * (9 + k * 5), math.sin(q + .12 * math.sin(k)) * (9 + k * 5)) for k in range(8)]; [v.put((min(a[0], b[0]) - 2, 0, min(a[1], b[1]) - 12, max(a[0], b[0]) + 2, 50, max(a[1], b[1]) - 8), lambda X, Y, Z: (lambda t: np.hypot(X - a[0] - (b[0] - a[0]) * t, Z + 10 - a[1] - (b[1] - a[1]) * t) < .8)(np.clip(((X - a[0]) * (b[0] - a[0]) + (Z + 10 - a[1]) * (b[1] - a[1])) / ((b[0] - a[0]) ** 2 + (b[1] - a[1]) ** 2), 0, 1)), "lamp", only="rock") for a, b in zip(P, P[1:])] if i not in (1, 2) else 0
    # drak ovinutý okolo sopky, hlava nad bránou
    pts = []
    for k in range(30): t = k / 29; q = 1.1 + t * 4.4 * math.pi; R = 46 - t * 31; pts.append((math.cos(q) * R * 1.0, 3 + t * 44, -10 + math.sin(q) * R, .9 + 4.2 * min(1, t * 1.6)))
    v.curve(pts, 3, "dark", 8)
    for a, b in zip(pts[4:], pts[5:]): m = [(a[i] + b[i]) / 2 for i in range(4)]; v.rot(m[0], m[2], m[1] + m[3] - .6, m[1] + m[3] + 3, lambda t: 1.5 * (1 - t) + .3, "metal")
    e = pts[-1]; v.curve([(*e[:3], 5), (6, 58, -14, 5), (8, 66, -2, 4.6), (4, 64, 10, 4.2), (0, 58, 16, 4)], 4.5, "dark"); X, Y, Z, K = 0, 55, 18, 2.1
    v.ell(X, Y + 3 * K, Z, 3.4 * K, 2.8 * K, 3.8 * K, "dark"); v.ell(X, Y + 2.6 * K, Z + 5 * K, 2.2 * K, 1.4 * K, 4.6 * K, "dark"); v.ell(X, Y - .3 * K, Z + 3.6 * K, 1.9 * K, .8 * K, 4.6 * K, "dark"); v.ell(X, Y + .9 * K, Z + 4 * K, 1.5 * K, 1 * K, 4 * K, "lamp")
    for s in (-1, 1):
        v.ell(s * 2.6 * K, Y + 3.8 * K, Z + 2 * K, .9 * K, .7 * K, 1.2 * K, "lamp"); v.curve([(s * 2 * K, Y + 5 * K, Z - K, 1 * K), (s * 4 * K, Y + 7 * K, Z - 4 * K, .8 * K), (s * 4.6 * K, Y + 9.4 * K, Z - 8 * K, .4 * K)], .8 * K, "metal"); v.curve([(s * 3 * K, Y + 2 * K, Z, .7 * K), (s * 5 * K, Y + 2 * K, Z - 3 * K, .5 * K), (s * 6 * K, Y + 3 * K, Z - 5 * K, .3 * K)], .8 * K, "metal")
        for j in range(4): v.rot(s * 1.5 * K, Z + (4 + j * 1.3) * K, Y + .4 * K, Y + 1.8 * K, lambda t: .2 + .7 * t, "pillar")
        # krídla
        A, tips = (s * 13, 50, -14), ((s * 50, 78, -26), (s * 54, 58, -20), (s * 46, 42, -16), (s * 34, 34, -14)); v.curve([(s * 8, 48, -14, 2.4), (s * 24, 72, -20, 2), (s * 50, 80, -26, .9)], 2, "dark")
        for tp in tips[1:]: v.curve([(s * 24, 72, -20, 1.4), ((s * 24 + tp[0]) / 2 + s * 3, (72 + tp[1]) / 2 + 3, -20, 1.1), (*tp, .6)], 1, "dark")
        poly = [(s * 9, 46), (s * 24, 71), (s * 50, 79), (s * 47, 68), (s * 54, 58), (s * 43, 53), (s * 46, 42), (s * 35, 44), (s * 34, 34), (s * 22, 42)]; v.plate(poly, "z", -19.6, -18.4, "roof", only="air")
    # brána, schody a kasárne
    v.box(-13, 0, 24, 13, 24, 33, "wall"); v.plate([(-15, 24), (15, 24), (11, 30), (6, 27), (0, 34), (-6, 27), (-11, 30)], "z", 25, 32, "dark"); v.arch(0, 0, 30, 14, 19, 5, "metal", point=1.4); v.arch(0, 0, 28, 11, 17, 18, None, point=1.4); v.box(-6, -1, 6, 6, 0, 52, "floor"); v.crest(0, 21, 33, "south"); v.ell(0, 7, 4, 13, 14, 14, None, cut=lambda x, y, z: y > 0); v.rot(0, 4, -1, 0, 13, "floor"); v.rot(0, 4, 0, 2, 4, "dark", 8); v.b(0, 2, 4, "lamp"); [post(v, math.cos(i) * 9, 4 + math.sin(i) * 9, 0, 6) for i in range(0, 6)]
    for s in (-1, 1):
        tower(v, s * 17, 29, 0, 34, 5, 6, "wall", ("swept", 15, 1.6), 8, 6, taper=.2); [v.curve([(s * (17 + 4 * k), 30, 29 + 3 * k, 1.1), (s * (20 + 5 * k), 34, 29 + 4 * k, .8), (s * (20 + 4 * k), 40, 29 + 4 * k, .4)], .8, "metal") for k in (0, 1)]
        for x, z, h in ((36, 30, 20), (45, 12, 24)): tower(v, s * x, z, 0, h, 4, 6, "wall", ("swept", 11, 1.4), 7, 6, taper=.15)
        for a, b in (((20, 30), (34, 31)), ((37, 27), (44, 15))): v.put((-60, 0, 0, 60, 13, 50), lambda x, y, z: (lambda t: (np.hypot(x - s * (a[0] + (b[0] - a[0]) * t), z - (a[1] + (b[1] - a[1]) * t)) < 1.4) & (y < 11 + (((t * 14) % 2) < 1) * 1.6))(np.clip(((x * s - a[0]) * (b[0] - a[0]) + (z - a[1]) * (b[1] - a[1])) / ((b[0] - a[0]) ** 2 + (b[1] - a[1]) ** 2), 0, 1)), "dark", only="air")
    for s in (-1, 1): [post(v, s * 8 - .5, z, 0, 5) for z in (38, 44, 50)]


@city("orc", 110, 66)
def _(v, r):
    ground(v, 48, 61, 3.)
    # kostra obra: chrbtica, rebrá, lebka ako trónna sieň
    v.curve([(0, 7, 30, 1.6), (0, 25, 20, 2.4), (0, 33, 4, 2.8), (0, 31, -12, 2.8), (0, 24, -26, 2.4)], 2.6, "wall")
    for i in range(9):
        z = 21 - i * 5.4; y = 33 - ((z - 2) / 24) ** 2 * 8; w = 21 - abs(z - 2) * .3; v.rot(0, z, y + 1.5, y + 5.5, lambda t: 2 * (1 - t) + .4, "wall")
        for s in (-1, 1): v.curve([(0, y, z, 1.8), (s * w * .7, y - 1, z, 1.7), (s * w * 1.06, y - 12, z, 1.6), (s * w, y - 23, z, 1.4), (s * w * .8, -4, z, 1.1)], 1.6, "wall", 9)
    skull(v, 0, 5, -39, 3.5, False)
    for s in (-1, 1): v.curve([(s * 8, 24, -42, 2.6), (s * 19, 30, -44, 2.2), (s * 27, 40, -38, 1.6), (s * 27, 51, -30, .7)], 2, "wall"); v.curve([(s * 6, 6, -12, 1.8), (s * 12, 8, -8, 1.5), (s * 13, 16, -7, .7)], 1.4, "wall"); v.b(s * 7 - .5, 18, -30, "lamp"); v.b(s * 6 - .5, 18, -30, "lamp"); v.b(s * 7 - .5, 17, -30, "lamp")
    v.ell(0, 5, -28, 6, 8, 17, None, cut=lambda x, y, z: y > 0); v.box(-6, -1, -44, 6, 0, -10, "floor"); v.box(-3, 0, -41, 3, 3, -36, "dark"); v.box(-2, 3, -41, 2, 9, -39.8, "metal"); v.b(-4, 3, -38, "lamp"), v.b(3, 3, -38, "lamp")
    # jama pre súboje uprostred
    v.rot(0, 4, -5, 0, 10, "dark"); v.rot(0, 4, -4, 3, 8.6, None); v.rot(0, 4, -5, -4, 8.6, "soil"); v.rot(0, 4, 0, 1, 10, "log"); v.rot(0, 4, 0, 2, 8.8, None); v.put((-2, -5, 11, 2, 1, 17), lambda x, y, z: (np.abs(x) < 1.6) & (y > (z - 12) * 1.0 - 4), None)
    # stany z koží
    for i, (x, z, R, H) in enumerate(((-34, -8, 8, 14), (35, -6, 8, 15), (-31, 17, 7, 12), (31, 20, 7, 12), (-33, -29, 6, 11), (34, -28, 6, 11), (-13, 37, 5.4, 10), (14, 37, 5.4, 10))):
        v.rot(x, z, 0, H, lambda t: R * (1 - t) ** 1.25 + .5, "roof"); v.rot(x, z, 0, H - 1.6, lambda t: R * (1 - t) ** 1.25 - .9, None); v.rot(x, z, 0, 1, R + .3, "wall", only="roof"); v.rot(x, z, H * .3, H * .3 + 1, R * .68 + .5, "metal", only="roof")
        for k in range(6): q = k * math.pi / 3 + .3; v.tube([(x + math.cos(q) * R * .9, 0, z + math.sin(q) * R * .9), (x + math.cos(q) * .6, H * .92, z + math.sin(q) * .6), (x - math.cos(q) * 2, H + 3.4, z - math.sin(q) * 2)], .55, "log")
        q = math.atan2(4 - z, -x); v.ell(x + math.cos(q) * R * .85, 1, z + math.sin(q) * R * .85, 2, 4.4, 2, None, only=["roof", "wall", "log", "metal"]) if False else v.ell(x + math.cos(q) * R * .85, 1, z + math.sin(q) * R * .85, 2, 4.4, 2, None, cut=lambda X, Y, Z: Y > 0); v.b(x, 0, z, "lamp"); v.box(x - 1.5, 0, z - R * .6, x + 1.5, 1, z - R * .35, "planks")
    # hradba z kolov
    for i in range(150):
        q = i * 2 * math.pi / 150; R = 45 + 1.5 * math.sin(q * 5); x, z = math.cos(q) * R, math.sin(q) * R
        if abs(x) < 6 and z > 0: continue
        h = 7 + (i * 7 % 4); v.rot(x, z, -4, h, 1, "log"); v.rot(x, z, h, h + 2, lambda t: 1 - t, "wall")
    for s in (-1, 1): v.curve([(s * 7, -2, 45, 2), (s * 8.5, 9, 46, 1.8), (s * 5, 17, 46, 1.4), (s * .5, 20, 46, .8)], 1.6, "wall"); tower(v, s * 12, 44, 0, 14, 3, 4, "log", None, 99, 0, .78, inside=False); v.rot(s * 12, 44, 14, 15, 4.6, "planks", 4, .78); v.rot(s * 12, 44, 18, 22, lambda t: 5 * (1 - t) + .4, "roof", 4, .78); [v.rot(s * 12 + a, 44 + b, 15, 18.4, .5, "log") for a in (-2.4, 2.4) for b in (-2.4, 2.4)]; v.b(s * 12, 15, 44, "lamp")
    for x, z in ((-20, 6), (19, 6), (-9, 25), (8, 25), (-18, -22), (17, -22)): v.rot(x, z, 0, 1, 2.2, "rock"); v.rot(x, z, 1, 2, 1.2, "lamp"); [v.tube([(x + math.cos(k * 2.1) * 2, 0, z + math.sin(k * 2.1) * 2), (x, 4.6, z)], .5, "log") for k in range(3)]
    path(v, [(0, 14), (0, 48)], 3, "soil")


@city("goblin", 100, 96)
def _(v, r):
    ground(v, 43, 71, 3.); v.ell(0, -1, 0, 30, 4, 28, "soil"); v.ell(0, 1, 0, 28, 4, 26, None); fluid(v, 0, 0, 24, -3, -1)
    # kráčajúca veža zo šrotu na štyroch nohách
    for sx in (-1, 1):
        for sz in (-1, 1): v.curve([(sx * 9, 20, sz * 8, 2.8), (sx * 21, 25, sz * 18, 2.4), (sx * 23, 12, sz * 20, 2.2), (sx * 20, -3, sz * 18, 2.2)], 2.4, "dark"); v.ell(sx * 21, 24.5, sz * 18, 3.8, 3.8, 3.8, "metal"); v.rot(sx * 20, sz * 18, -4, 1.4, lambda t: 5.4 - 2 * t, "metal", 8); v.ell(sx * 9, 20, sz * 8, 3.6, 3.6, 3.6, "metal")
    B = [(-13, 16, -11, 13, 29, 11, "wall"), (-10, 29, -12, 14, 39, 8, "roof"), (-14, 39, -8, 7, 49, 9, "wall"), (-7, 49, -9, 11, 58, 6, "dark"), (-10, 58, -6, 5, 66, 6, "wall"), (-4, 66, -4, 5, 73, 4, "roof")]
    for i, (a, b, c, d, e, f, m) in enumerate(B):
        v.box(a, b, c, d, e, f, m); v.box(a - 1, e - 1, c - 1, d + 1, e, f + 1, "metal" if i % 2 else "planks"); v.box(a + 1.2, b, c + 1.2, d - 1.2, e - 1, f - 1.2, None); v.box(a + 1, b, c + 1, d - 1, b + 1, f - 1, "planks")
        for k in range(int((d - a) // 5)): x = a + 2.5 + k * 5; v.box(x - 1, b + 4, f - 2, x + 1, b + 6, f + 1, "glass", only=m); v.box(x - 1.6, b + 3.4, f, x + 1.6, b + 4, f + .8, "metal")
        for k in range(int((f - c) // 6)): z = c + 3 + k * 6; v.box(d - 2, b + 4, z - 1, d + 1, b + 6, z + 1, "glass", only=m); v.box(a - 1, b + 4, z - 1, a + 2, b + 6, z + 1, "glass", only=m)
        v.b((a + d) / 2, b + 2, (c + f) / 2, "lamp")
    # tvár stroja, súkolesie, komíny, žeriav
    for s in (-1, 1): ring(v, s * 6, 24, 11.6, 3.6, 1.2, 1.4, "metal"); v.ell(s * 6, 24, 11, 2.2, 2.2, 1.6, "lamp")
    v.box(-8, 17, 10.4, 8, 20, 12.4, "dark"); [v.box(x, 17.6, 11, x + 1.4, 20, 13.2, "metal") for x in (-7, -4, -1, 2, 5)]
    for x, y, z, R, t in ((16, 34, 9.6, 8, 11), (6, 45, 10.4, 6, 9), (-12, 33, 9.6, 5, 7), (-15, 53, 7, 5, 7)): ring(v, x, y, z, R, 2.2, 1.1, "metal", teeth=t); [v.tube([(x, y, z), (x + math.cos(k * 2.09) * (R - 1), y + math.sin(k * 2.09) * (R - 1), z)], .8, "metal") for k in range(3)]; v.ell(x, y, z, 1.6, 1.6, 2, "dark")
    for x, z, y, h in ((8, -5, 56, 20), (-10, 0, 47, 26), (12, -8, 38, 16)): v.rot(x, z, y, y + h, 1.7, "roof"); v.rot(x, z, y + h - 2, y + h + 1, 2.6, "metal"); v.rot(x, z, y + h, y + h + 2, 1.4, "lamp"); v.rot(x, z, y + h * .5, y + h * .5 + 1, 2.4, "metal")
    v.curve([(13, 24, -6, 1.6), (22, 30, -8, 1.5), (23, 44, -6, 1.5), (14, 47, -4, 1.4)], 1.5, "roof"); v.tube([(0, 70, 0), (24, 80, 10)], 1, "planks"); v.tube([(24, 79, 10), (24, 58, 10)], .55, "metal"); v.box(22, 54, 8, 26, 58, 12, "planks"); v.tube([(0, 73, 0), (0, 82, 0)], .7, "log"); v.put((0, 76, -1, 9, 83, 1), lambda x, y, z: (y - 79.5 < 2.6 - x * .3) & (y - 79.5 > -2.6 + x * .3) & (np.abs(z) < .5), "roof")
    # schody a chatrče na koloch v močiari
    v.put((-3, -1, 10, 3, 18, 40), lambda x, y, z: (np.abs(x) < 2) & (np.abs(y - (17 - (z - 11) * .62)) < .8), "planks"); [v.rot(s * 2, z, -4, 17 - (z - 11) * .62, .6, "log") for z in (18, 25, 32) for s in (-1, 1)]
    for i in range(9):
        q = i * .7 + .55 + (i > 1) * .15; R = 34 + (i % 3) * 3; x, z = math.cos(q) * R, math.sin(q) * R; y = 3 + (i % 3) * 2; w = 3.4 + (i % 2)
        if abs(x) < 6 and z > 0: x += 9
        v.box(x - w, y, z - w, x + w, y + 6, z + w, ("wall", "planks", "dark")[i % 3]); v.box(x - w + 1, y + 1, z - w + 1, x + w - 1, y + 6, z + w - 1, None); v.box(x - w - 1.6, y - 1, z - w - 1.6, x + w + 1.6, y, z + w + 1.6, "planks"); [v.rot(x + a * w, z + b * w, -5, y, .8, "log") for a in (-1, 1) for b in (-1, 1)]
        v.put((x - w - 2, y + 5, z - w - 2, x + w + 2, y + 13, z + w + 2), lambda X, Y, Z: (np.abs(X - x) < w + 1.2) & (np.abs(Z - z) < w + 1.2) & (Y < y + 6.5 + (X - x + w) * (.5 if i % 2 else -.5) + (0 if i % 2 else 2 * w * .5)) & (Y > y + 5.4 + (X - x + w) * (.5 if i % 2 else -.5) + (0 if i % 2 else 2 * w * .5)), "roof" if i % 2 else "metal")
        v.arch(x - math.copysign(w, x), y, z, 2, 4, 2, None, "x"); v.box(x - 1, y + 2.6, z + w - 1.4, x + 1, y + 4.4, z + w + .6, "glass"); v.b(x, y + 4, z, "lamp"); v.rot(x + w - 1, z - w + 1, y + 5, y + 12, .8, "metal")
    for i in range(16): q = i * .4; x, z = math.cos(q) * 27, math.sin(q) * 26; bridge(v, (x, 1, z), (math.cos(q + .4) * 27, 1, math.sin(q + .4) * 26), 1.4, 0, "planks", "planks", False); v.rot(x, z, -4, 1, .7, "log")
    for i, (x, z, k) in enumerate(((-38, 12, 1), (36, -20, 2), (-24, -36, 1), (26, 34, 1))): tree(v, x, z, 0, k, i)


def shell(v, x, y, z, R, H, turns=4.2, a="wall", b="dark", turn=0.):
    """Stojaca ulita: závit sa stáča nahor."""
    m = int(turns * 26)
    for i in range(m): t = i / (m - 1); q = t * turns * 2 * math.pi + turn; k = R * .56 * (1 - t) ** .9 + .5; d = R * .52 * (1 - t); v.ell(x + math.cos(q) * d, y + H * t + k * .5, z + math.sin(q) * d, k, k * .92, k, a if (i // 4) % 4 else b)


@city("sea", 104, 84)
def _(v, r):
    ground(v, 45, 81, 2.); v.ell(0, 0, 2, 40, 5, 38, "soil"); v.ell(0, 1.4, 2, 38.5, 5, 36.5, None); fluid(v, 0, 2, 37, -4, 0)
    for R, y in ((25, 1), (20, 3), (15, 5)): v.put((-30, -5, -34, 30, y, 28), lambda X, Y, Z: np.hypot(X, Z + 4) < R + 1.4 * np.cos(np.arctan2(Z + 4, X) * 13), "wall" if R != 20 else "dark"); v.rot(0, -4, y - 1, y, R - 1.4, "floor")
    # nautilus: palác stočený v zvislej rovine
    X0, Y0, Z0 = -2, 27, -8; m = 240
    for i in range(m):
        t = i / (m - 1); q = -.35 - t * 2.35 * 2 * math.pi; d = 19 * math.exp(-t * 2.3); k = 10.6 * math.exp(-t * 2.2) + .4; v.ell(X0 + math.cos(q) * d, Y0 + math.sin(q) * d, Z0, k, k, k * .95, "wall" if (i // 7) % 3 else "dark")
    m0 = (X0 + math.cos(-.35) * 19, Y0 + math.sin(-.35) * 19); v.ell(m0[0], m0[1], Z0, 9.2, 9.2, 8.8, None); v.ell(m0[0] + 3, m0[1] - 3, Z0 + 8, 6.4, 8, 9, None, cut=lambda x, y, z: y > 5); ring(v, X0, Y0, Z0 + 9.6, 3.4, 1.4, 1.2, "metal"); v.ell(X0, Y0, Z0 + 9, 2.4, 2.4, 2.4, "lamp")
    v.rot(m0[0], Z0, 5, m0[1] - 6, 8, "wall"); v.rot(m0[0], Z0, 5, m0[1] - 5, 6.6, None); v.rot(m0[0], Z0, 4, 5, 7, "floor"); door(v, m0[0], Z0 + 8, 5, "s", 4, 7, "metal"); v.b(m0[0], 12, Z0, "lamp"); v.b(m0[0], 5, Z0, "lamp"); v.rot(X0 - 4, Z0, 4, 16, lambda t: 9 - 3 * t, "wall"); v.rot(X0 - 4, Z0, 5, 13, lambda t: 7 - 3 * t, None)
    # veže z ulít a perly na korálových stĺpoch
    for x, z, R, H in ((-27, -14, 9, 40), (28, -18, 10, 48), (-22, 14, 7, 26), (25, 13, 7, 30)): v.rot(x, z, -5, 3, R * .9, "wall"); shell(v, x, 1, z, R * 1.15, H, 5, turn=x); v.ell(x, 5, z, R * .55, 4, R * .55, None, cut=lambda X, Y, Z: Y > 3); door(v, x - math.copysign(R * .7, x), z, 3, "e", 2.4, 4, "metal", 3); v.b(x, 3, z, "lamp"); bridge(v, (x - math.copysign(R * .8, x), 3, z), (math.copysign(15, x), 3, z * .55 - 3), 1.7, -1.6); v.ell(x, H + 3, z, 1.8, 1.8, 1.8, "lamp")
    for x, z, h, R in ((-11, 23, 13, 3.6), (12, 23, 13, 3.6), (0, -33, 34, 5), (-36, 6, 16, 3.4), (37, 2, 18, 3.4)):
        for k in range(3): q = k * 2.1 + x; v.curve([(x + math.cos(q) * 3.4, -5, z + math.sin(q) * 3.4, 1.3), (x + math.cos(q + 1.4) * 1.6, h * .5, z + math.sin(q + 1.4) * 1.6, 1), (x + math.cos(q + 2.6) * R * .85, h + .5, z + math.sin(q + 2.6) * R * .85, .8)], 1, "log")
        v.ell(x, h + R, z, R, R, R, "glass"); v.ell(x, h + R, z, R - 1, R - 1, R - 1, "lamp")
    steps(v, 0, 13, 22, 0, 5, 8); bridge(v, (0, 0, 24), (0, 0, 43), 3, -2.4); [post(v, s * 4 - .5, z, 0, 5) for s in (-1, 1) for z in (30, 38)]
    for i, (x, z) in enumerate(((-33, 26), (33, 28), (-38, -22), (18, 33), (-14, -34), (38, -30))): tree(v, x, z, -1, i % 3, i)


def ice_king(v, x, y, z, k):
    """Zamrznutý kráľ na tróne s mečom medzi kolenami."""
    b = lambda x0, y0, z0, x1, y1, z1, m="wall": v.box(x + x0 * k, y + y0 * k, z + z0 * k, x + x1 * k, y + y1 * k, z + z1 * k, m)
    b(-6, 0, -5, 6, 5, 3, "dark"); b(-7, 0, -6, 7, 22, -3.4, "dark"); b(-8, 0, -6, -5.4, 9, 4, "dark"); b(5.4, 0, -6, 8, 9, 4, "dark"); b(-8.3, 8, -6.2, -5.1, 9.4, 4.4, "metal"); b(5.1, 8, -6.2, 8.3, 9.4, 4.4, "metal")
    for i, h in ((-6, 25), (-3, 28), (0, 32), (3, 28), (6, 25)): v.rot(x + i * k, z - 4.7 * k, y + 20 * k, y + h * k, lambda t: 1.5 * k * (1 - t) + .3, "glass", 4, .78)
    for s in (-1, 1): b(s * 2.6 - 1.9, 5, -2, s * 2.6 + 1.9, 8, 5.4); b(s * 2.6 - 1.7, 0, 2.6, s * 2.6 + 1.7, 6, 5.6); b(s * 2.6 - 2, 0, 2.6, s * 2.6 + 2, 1.4, 7.6, "dark"); b(s * 2.6 - 2.1, 5.6, 4.6, s * 2.6 + 2.1, 8.4, 6.2, "metal"); v.ell(x + s * 5 * k, y + 15.4 * k, z - .6 * k, 2.5 * k, 2.1 * k, 2.4 * k, "metal"); v.tube([(x + s * 5.4 * k, y + 14.6 * k, z - .6 * k), (x + s * 5.8 * k, y + 10.4 * k, z + .6 * k), (x + s * 1.2 * k, y + 10.6 * k, z + 6.4 * k)], 1.35 * k, "wall")
    v.plate([(x - 3.4 * k, y + 7 * k), (x + 3.4 * k, y + 7 * k), (x + 4.8 * k, y + 16 * k), (x - 4.8 * k, y + 16 * k)], "z", z - 3 * k, z + 1.4 * k, "wall"); b(-3.7, 7.4, -3.2, 3.7, 8.8, 1.8, "metal"); v.ell(x, y + 18.6 * k, z - .4 * k, 2.5 * k, 2.9 * k, 2.5 * k, "wall"); v.plate([(x - 2.4 * k, y + 18 * k), (x + 2.4 * k, y + 18 * k), (x + 1.4 * k, y + 12.4 * k), (x, y + 10.8 * k), (x - 1.4 * k, y + 12.4 * k)], "z", z + 1 * k, z + 2.8 * k, "metal"); b(-2.7, 19.8, -3, 2.7, 21, 2.3, "metal")
    for i in range(7): q = i * .9; v.rot(x + math.cos(q) * 2.3 * k, z - .4 * k + math.sin(q) * 2.3 * k, y + 20.6 * k, y + (23.4 + (i % 2) * 1.4) * k, lambda t: .7 * k * (1 - t) + .2, "glass")
    for s in (-1, 1): v.b(x + s * 1.1 * k - .5, y + 18.8 * k, z + 2 * k, "lamp"); v.b(x + s * 1.1 * k - .5, y + 18.8 * k, z + 2 * k - 1, "lamp")
    v.plate([(x - 1.2 * k, y + 9 * k), (x + 1.2 * k, y + 9 * k), (x + 1.1 * k, y + 1.6 * k), (x, y - .6 * k), (x - 1.1 * k, y + 1.6 * k)], "z", z + 6.4 * k, z + 7.4 * k, "glass"); b(-3.4, 9, 6.1, 3.4, 10, 7.7, "metal"); b(-.5, 10, 6.4, .5, 13, 7.4, "log"); v.ell(x, y + 13.4 * k, z + 6.9 * k, .9 * k, .9 * k, .9 * k, "metal")


@city("giant", 112, 100)
def _(v, r):
    n = fbm(93, 12, 4); ground(v, 49, 91, 2.5, lambda x, z: np.clip(40 - np.hypot(x * .72, z + 44) * 1.25, 0, 50) * (.7 + .6 * n(x, z)), .08)
    v.box(-30, -1, -30, 30, 0, 36, "floor", only=["turf", "soil", "rock"]); v.box(-20, 0, -28, 20, 3, 5, "dark"); v.box(-19, 3, -28, 19, 5, 1, "wall"); steps(v, 0, 1, 11, 0, 5, 16); ice_king(v, 0, 5, -11, 1.75)
    for s in (-1, 1):
        for x, z, h in ((30, -24, 54), (38, 6, 42), (30, 34, 34)):
            X = s * x; v.box(X - 7, -3, z - 7, X + 7, h, z + 7, "wall"); v.box(X - 5, 0, z - 5, X + 5, h - 2, z + 5, None); v.box(X - 5, h * .5, z - 5, X + 5, h * .5 + 1, z + 5, "floor")
            for k in range(8, h - 4, 11): v.box(X - 7.6, k, z - 7.6, X + 7.6, k + 1, z + 7.6, "trim", only="air"); [v.arch(X, k + 2, z, 3, 6, 9, "glass", a, 1.4, only="wall") for a in "xz"]
            for a in (-1, 1):
                for b in (-1, 1): v.put((X - 11, 0, z - 11, X + 11, h + 14, z + 11), lambda x_, y, z_: (np.abs(x_ - X - a * 7) + np.abs(z_ - z - b * 7) < 3.2 * np.clip((h + 12 - y) / 24, 0, 1)) , "dark"); v.rot(X + a * 5.6, z + b * 2, h, h + 5, lambda t: 1.6 * (1 - t) + .2, "glass", 4)
            v.rot(X, z, h - 1, h + 1, 9, "dark", 4, .78); v.rot(X, z, h + 1, h + 22, lambda t: 7.4 * (1 - t) ** 1.3 + .3, "roof", 4, .78); v.b(X, h * .5 + 1, z, "lamp"), v.b(X, 0, z, "lamp"); door(v, X - s * 7, z, 0, "e", 5, 10, "trim", 2.6)
            for k in range(-6, 7, 3): L1 = r.uniform(3, 7); v.rot(X + k, z + 7.6, h - 2 - L1, h - 1, lambda t: .2 + .8 * t, "glass"); v.rot(X - s * 7.6, z + k, h - 2 - L1, h - 1, lambda t: .2 + .8 * t, "glass")
        for z0, z1, x in ((-17, -1, 34), (13, 27, 34)): v.box(s * x - 3, -3, z0, s * x + 3, 24, z1, "wall"); [v.box(s * x - 3, 24, z, s * x + 3, 27, z + 2, "dark") for z in range(int(z0), int(z1), 4)]; v.arch(s * x, 0, (z0 + z1) / 2, 6, 14, 5, None, "x", 1.4)
    # brána pre obrov
    v.box(-24, -3, 32, 24, 30, 39, "wall"); v.arch(0, 0, 36, 19, 27, 4.2, "metal", point=1.3); v.arch(0, 0, 36, 15, 25, 6, None, point=1.3); [v.box(x, 30, 32, x + 3, 34, 39, "dark") for x in range(-23, 23, 6)]; v.crest(-14, 20, 39, "south"); v.crest(13, 20, 39, "south"); v.box(-24, 27, 39, 24, 28, 40, "trim")
    for i in range(12): x = -22 + i * 4; L1 = r.uniform(4, 9) * (1 if abs(x) > 9 else .5); v.rot(x, 39.6, 27 - L1, 28, lambda t: .2 + .9 * t, "glass")
    for s in (-1, 1): [(v.rot(s * 12, z, 0, 9, 1.8, "dark", 8), v.rot(s * 12, z, 9, 11, 2.8, "metal", 8), v.rot(s * 12, z, 11, 13, 1.9, "lamp")) for z in (14, 24)]; crag(sub := V("giant", 30, 34, 30, 3), r, 20, 7, 7, "glass", "lamp"); _paste(v, sub, s * 45, 0, 22)


@city("bird", 108, 108)
def _(v, r):
    ground(v, 30, 101, 2.); v.ell(0, 0, 0, 17, 4, 17, "wall"); v.ell(0, 1.4, 0, 15.6, 4, 15.6, None); fluid(v, 0, 0, 15, -3, 0)
    J = [(0, 52, 0, 22, 26), (-33, 40, 14, 13, 17), (32, 44, 17, 13, 16), (-26, 62, -26, 12, 15), (29, 66, -25, 12, 15), (4, 36, 38, 11, 13)]
    for i, (x, y, z, R, D) in enumerate(J): isle(v, R, y, D, 110 + i, x, z)
    # vodopády z hlavného ostrova do jazera
    for q in (.6, 2.3, 4.2): x, z = math.cos(q) * 13.5, math.sin(q) * 13.5; [v.b(x + a, y, z + b, "minecraft:water") for a in (0, 1) for b in (0, 1) for y in range(0, 54)]
    def rotunda(x, y, z, R, H, dome):
        v.rot(x, z, y, y + 1.5, R + 2, "floor"); v.rot(x, z, y + .5, y + 1.5, R + 1, "wall")
        for k in range(8): q = k * math.pi / 4 + .39; v.rot(x + math.cos(q) * R, z + math.sin(q) * R, y + 1, y + H, .95, "pillar"); v.b(x + math.cos(q) * (R - 2), y + 1, z + math.sin(q) * (R - 2), "bloom" if k % 2 else "lamp")
        v.rot(x, z, y + H, y + H + 1.5, R + 1.4, "trim"); v.rot(x, z, y + H + 1, y + H + 2, R + 2, "metal"); roof(v, x, z, y + H + 2, R + .6, dome, "onion"); v.rot(x, z, y + 1, y + 4, 1.4, "dark"); v.b(x, y + 4, z, "lamp")
    rotunda(0, 53, 0, 10, 15, 20)
    for (x, y, z, R, D), k in zip(J[1:], (5.4, 5.4, 5, 5, 4.6)): rotunda(x, y + 1, z, k, 9, 11); [bridge(v, (0 + (x / math.hypot(x, z)) * 18, 53, (z / math.hypot(x, z)) * 18), (x - x / math.hypot(x, z) * (R - 2.5), y + 1, z - z / math.hypot(x, z) * (R - 2.5)), 1.6, 2.4, "planks", "metal", False)]
    # zlaté krídla za hlavným chrámom
    for s in (-1, 1):
        for k in range(9): a = .22 + k * .14; l = 33 - k * 2.4; c, u = math.cos(a + .55 - k * .05), math.sin(a + .55 - k * .05); p0 = (s * (6 + k * .3), 70 - k * 1.7, -15); p1 = (s * (6 + l * .55 * c), 70 - k * 1.7 + l * .62 * u + 3, -17); p2 = (s * (6 + l * math.cos(.75 - k * .16)), 70 - k * 1.7 + l * math.sin(.75 - k * .16), -19); v.curve([(*p0, 1.7), (*p1, 1.8), (*p2, .7)], 1.6, "metal" if k % 3 == 0 else "wall", 9)
    v.rot(0, -15, 52, 74, lambda t: 3.4 - 1.6 * t, "wall"); v.ell(0, 76, -14, 3, 3.4, 3, "wall"); v.plate([(-13, 74.6), (-9, 76), (-13, 77.6)], "x", -.9, .9, "metal"); ring(v, 0, 82, -14, 5, 1.2, .8, "metal"); v.b(-2, 77, -12, "lamp"), v.b(1, 77, -12, "lamp"); v.plate([(-12.4, 77.4), (-12.4, 75), (-7.4, 75.4)], "x", -1, 1, "metal")
    # špirálové schody z vody nahor
    v.rot(0, 0, -5, 46, 2, "pillar"); v.put((-8, 0, -8, 8, 53, 8), lambda x, y, z: (lambda a, R: (R < 6.6) & (R > 1.6) & (np.abs(((y - a * 9 / (2 * math.pi)) + 4.5) % 9 - 4.5) < .6))(np.arctan2(z, x), np.hypot(x, z)), "floor"); v.rot(0, 0, 24, 55, 6.8, None, only=["rock", "soil", "turf"]); [v.b(math.cos(k * 1.4) * 5.5, k * 4 + 3, math.sin(k * 1.4) * 5.5, "lamp") for k in range(12)]; bridge(v, (0, 0, 6), (0, 0, 30), 2, -1.2)
    for i, (x, y, z, k) in enumerate(((13, 53, 11, 1), (-15, 53, 8, 1), (12, 53, -12, 0), (-40, 41, 18, 0), (38, 45, 22, 0), (-22, 0, -14, 2), (23, 0, 6, 1), (8, 37, 43, 0))): tree(v, x, z, y, k, i)


@city("fox", 104, 92)
def _(v, r):
    n = fbm(121, 15); H = lambda x, z: 15 * np.clip((16 - z) / 26, 0, 1) ** 1.0 * np.clip(1.5 - np.abs(x) / 38, 0, 1); ground(v, 46, 122, 2., H, .08)
    v.box(-20, 2, -34, 20, 15, -4, "rock"); v.box(-21, 14, -35, 21, 16, -3, "wall"); v.box(-20, 15, -34, 20, 16, -4, "floor"); [v.box(x - .5, 16, -4, x + .5, 17, -3, "dark") for x in range(-20, 21, 2) if abs(x) > 5]
    steps(v, 0, -3, 19, 0, 16, 7); [torii(v, 9, 9, z, 0, "dark", max(0, 16 * min(1, (19 - z) / 22))) for z in (4, 9, 14, 20, 27, 34, 41)]
    # pagoda so šiestimi strechami
    y = 16; v.box(-12, 16, -31, 12, 18, -7, "wall"); y = 18
    for i in range(6):
        R = 9.6 - i * 1.25; h = 7 - (i > 2); v.rot(0, -19, y, y + h, R, "wall", 4, .785); v.rot(0, -19, y, y + h, R - 1.1, None, 4, .785); v.rot(0, -19, y - .01, y + .9, R + 1.6, "planks", 4, .785)
        for sx in (-1, 0, 1):
            for sz in (-1, 0, 1):
                if (sx or sz): v.rot(sx * (R - .4), -19 + sz * (R - .4), y, y + h, .75, "dark")
        for s in (-1, 1): v.box(-R + 2, y + 2, -19 + s * R - 1.3, R - 2, y + h - 2, -19 + s * R + 1.3, "glass", only="wall"); v.box(s * R - 1.3, y + 2, -19 - R + 2, s * R + 1.3, y + h - 2, -19 + R - 2, "glass", only="wall")
        W2 = R + 5.2
        v.put((-20, y + h - 2, -40, 20, y + h + 5, 2), lambda x, Y, z: (lambda m, c: (m < W2) & (lambda top: (Y < top) & (Y > top - 1.5))(y + h + 3.6 * np.clip((W2 - m) / 5.2, 0, 1) ** 1.5 + 2.6 * (np.abs(c) / W2) ** 5 - .6))(np.maximum(np.abs(x), np.abs(z + 19)), np.minimum(np.abs(x), np.abs(z + 19))), "roof")
        [v.b(a * (W2 - 1), y + h + 0, -19 + b * (W2 - 1), "lamp") for a in (-1, 1) for b in (-1, 1)]; v.b(0, y + 1, -19, "lamp"); v.rot(0, -19, y + h - .5, y + h + 2.4, R - .2, "dark", 4, .785, only="air"); y += h + 2.2
    v.rot(0, -19, y - 1, y + 5, lambda t: 4.6 * (1 - t) ** 1.5 + .5, "roof", 4, .785); v.rot(0, -19, y + 4, y + 13, .7, "metal"); [v.rot(0, -19, y + 6 + k * 2, y + 7 + k * 2, 2 - k * .35, "metal") for k in range(4)]; door(v, 0, -9.4, 18, "s", 4, 5, "dark")
    # deväťchvosté líšky pri schodoch
    for s in (-1, 1):
        x, z = s * 15, 1; v.box(x - 4.5, 0, z - 5, x + 4.5, 16.5, z + 5, "wall"); v.box(x - 5, 16, z - 5.5, x + 5, 17, z + 5.5, "trim"); Y = 17
        v.ell(x, Y + 4, z - 1, 2.6, 4.4, 3, "wall"); v.ell(x, Y + 9.4, z + 1, 2.3, 2.1, 2.3, "wall"); v.ell(x, Y + 8.8, z + 3.4, 1, .9, 1.7, "wall"); v.b(x - .5, Y + 9, z + 4.4, "dark")
        for k in (-1, 1): v.put((x - 3, Y + 10, z - 1, x + 3, Y + 15, z + 2), lambda X, YY, Z: (np.abs(X - x - k * 1.4) < 1.0 * (Y + 14 - YY) / 3) & (np.abs(Z - z - .4) < .7), "wall"); v.tube([(x + k * 1.4, Y, z + 2.2), (x + k * 1.3, Y + 5, z + 1.2)], .9, "wall"); v.b(x + k * 1.2 - .5, Y + 9.6, z + 2.6, "lamp")
        for k in range(9): a = math.pi * (.08 + .105 * k); v.curve([(x, Y + 1.5, z - 3, 1), (x + math.cos(a) * 5, Y + 3 + math.sin(a) * 6, z - 5, 1.5), (x + math.cos(a) * 8.4, Y + 4 + math.sin(a) * 10, z - 4, 1.2)], 1.2, "wall", 7); v.ell(x + math.cos(a) * 8.8, Y + 4.4 + math.sin(a) * 10.6, z - 3.8, 1.2, 1.2, 1.2, "metal")
    # domy, rybník, most
    for x, z, w, d in ((-29, 12, 6, 5), (30, 14, 6, 5), (-34, -8, 5, 6), (35, -8, 5, 6), (-24, 30, 6, 4.6), (25, 32, 6, 4.6)):
        y = math.floor(float(H(np.array(x), np.array(z)))); v.box(x - w - 1, y - 4, z - d - 1, x + w + 1, y + 1, z + d + 1, "rock"); v.box(x - w, y + 1, z - d, x + w, y + 7, z + d, "wall"); v.box(x - w + 1, y + 1, z - d + 1, x + w - 1, y + 7, z + d - 1, None); v.box(x - w, y, z - d, x + w, y + 1, z + d, "planks")
        for a in (-1, 0, 1): [v.box(x + a * (w - .5) - .5, y + 1, z + b * (d - .5) - .5, x + a * (w - .5) + .5, y + 7, z + b * (d - .5) + .5, "dark") for b in (-1, 1)]
        W1, D1 = w + 3, d + 3; v.put((x - W1, y + 5, z - D1, x + W1, y + 16, z + D1), lambda X, Y, Z: (lambda e, g: (Y < e) & (Y > e - 1.7) | (Y < e) & (np.abs(X - x) < w) & (np.abs(Z - z) < d) & (np.abs(X - x) > w - 1.1))(y + 6.6 + 5.4 * np.clip(1 - np.abs(Z - z) / D1, 0, 1) ** 1.5 + 1.6 * (np.abs(X - x) / W1) ** 6, 0), "roof"); v.box(x - 1, y + 1, z + d - 1.4, x + 1, y + 4, z + d + 1, None); [v.box(x + a * w * .55 - 1, y + 2, z + d - 1.4, x + a * w * .55 + 1, y + 5, z + d + .4, "glass", only="wall") for a in (-1, 1)]; v.b(x, y + 5, z, "lamp"); v.b(x + 1.5, y + 4, z + d + .5, "lamp")
    for x, z, R in ((-14, 38, 6), (14, 39, 6)): v.ell(x, 0, z, R + 1.6, 3, R + 1.6, "rock"); v.ell(x, .8, z, R + .4, 2.8, R + .4, None); fluid(v, x, z, R, -2, 0)
    path(v, [(0, 19), (0, 47)], 3.4)
    for i, (x, z, k) in enumerate(((-20, 18, 2), (21, 20, 1), (-40, 22, 1), (40, 24, 2), (-29, -24, 2), (29, -24, 2), (-37, 36, 0), (0, -42, 1))): tree(v, x, z, math.floor(float(H(np.array(x), np.array(z)))), k, i)
    for s in (-1, 1): [v.b(s * 6, 0, z, "wall_wall") or v.b(s * 6, 1, z, "lamp") for z in (24, 31, 38, 45)]


def cat(v, x, y, z, k, turn=1):
    """Ležiaca mačka s tyrkysovým golierom."""
    v.box(x - 5 * k, y, z - 11 * k, x + 5 * k, y + 1.4 * k, z + 11 * k, "dark"); Y = y + 1.4 * k; v.ell(x, Y + 3 * k, z - 3.4 * k, 3.6 * k, 3.6 * k, 7 * k, "wall", cut=lambda X, YY, Z: YY > Y)
    for s in (-1, 1): v.box(x + s * 2.4 * k - 1.1 * k, Y, z, x + s * 2.4 * k + 1.1 * k, Y + 1.9 * k, z + 9.6 * k, "wall"); v.ell(x + s * 2.8 * k, Y + 2.2 * k, z - 6.5 * k, 1.9 * k, 2.8 * k, 3.4 * k, "wall", cut=lambda X, YY, Z: YY > Y); v.put((x - 4 * k, Y + 10 * k, z, x + 4 * k, Y + 16 * k, z + 4 * k), lambda X, YY, Z: (np.abs(X - x - s * 1.9 * k) < 1.2 * k * (Y + 14.4 * k - YY) / (3.4 * k)) & (np.abs(Z - z - 2 * k) < .8 * k), "wall"); v.b(x + s * 1.3 * k - .5, Y + 9.4 * k, z + 4.7 * k, "lamp")
    v.ell(x, Y + 5 * k, z + 1.6 * k, 3 * k, 5.2 * k, 2.8 * k, "wall"); v.ell(x, Y + 9.2 * k, z + 2.4 * k, 3 * k, 2.6 * k, 2.8 * k, "wall"); v.ell(x, Y + 8.4 * k, z + 4.8 * k, 1.5 * k, 1.1 * k, 1.3 * k, "wall"); v.rot(x, z + 1.8 * k, Y + 5.8 * k, Y + 7.2 * k, 3.3 * k, "metal"); v.curve([(x, Y + k, z - 10 * k, 1 * k), (x + turn * 4 * k, Y + k, z - 9 * k, .9 * k), (x + turn * 4.6 * k, Y + k, z - 3 * k, .8 * k)], .9 * k, "wall")


@city("dune", 110, 88)
def _(v, r):
    ground(v, 48, 131, 2.); v.box(-34, -1, -34, 34, 0, 40, "floor", only=["turf", "soil", "rock"])
    # palác: iwan s hviezdami, veľká kupola, štyri malé, minarety
    v.box(-24, 0, -32, 24, 17, -4, "wall"); v.box(-22, 1, -30, 22, 16, -6, None); v.box(-22, 0, -30, 22, 1, -6, "floor"); v.box(-24.5, 15, -32.5, 24.5, 16, -3.5, "trim"); v.box(-24.5, 5, -32.5, 24.5, 6, -3.5, "dark", only=None); v.box(-22, 1, -30, 22, 15, -6, None); [v.box(x, 17, z, x + 1, 19, z + 1, "dark") for x in range(-24, 24, 2) for z in (-32, -5)]; [v.box(x, 17, z, x + 1, 19, z + 1, "dark") for z in range(-32, -4, 2) for x in (-24, 23)]
    v.rot(0, -18, 16, 23, 14.6, "wall", 8, .39); v.rot(0, -18, 14, 23, 12.6, None); v.rot(0, -18, 22, 23.5, 15.4, "trim"); v.put((-16, 17, -34, 16, 22, -2), lambda x, y, z: (np.abs(((np.arctan2(z + 18, x) * 16 / (2 * math.pi)) % 1) - .5) < .22) & (np.hypot(x, z + 18) > 12) & (y > 18) & (y < 21.6), "glass", only="wall"); roof(v, 0, -18, 23.5, 14.6, 25, "onion"); v.rot(0, -18, 24, 25, 15.2, "metal", only="roof"); v.rot(0, -18, 1, 3, 4, "dark", 8); v.rot(0, -18, 1.9, 3.4, 3, None); fluid(v, 0, -18, 3, 2, 3); [v.rot(sx * 9, -18 + sz * 8, 1, 16, 1.2, "pillar") for sx in (-1, 1) for sz in (-1, 1)]; v.b(0, 14, -18, "lamp")
    for x, z in ((-17, -26), (17, -26), (-17, -10), (17, -10)): v.rot(x, z, 17, 20, 5, "dark", 8, .39); roof(v, x, z, 20, 4.8, 9, "onion"); v.b(x, 8, z, "lamp")
    v.box(-12, 0, -6, 12, 25, -1, "wall"); v.box(-12.5, 24, -6.5, 12.5, 25.5, -.5, "metal"); v.box(-10, 1, -1.4, 10, 23, -.9, "roof"); v.arch(0, 0, -2, 15, 21, 2.5, "dark", point=1.35); v.arch(0, 0, -2, 12.6, 19.4, 7, None, point=1.35); v.crest(0, 22, -1, "south") if False else None; [v.b(x, 23, -1, "trim") for x in range(-12, 12)]
    for x, z, h in ((-29, -34, 50), (29, -34, 50), (-29, 1, 44), (29, 1, 44)):
        v.rot(x, z, -3, 6, 4.4, "dark", 8, .39); tower(v, x, z, 0, h, 3.2, 0, "wall", None, 12, 4, taper=.2, band="metal"); v.rot(x, z, h * .72, h * .72 + 3, lambda t: 2.8 + 2 * t, "dark"); v.rot(x, z, h * .72 + 3, h * .72 + 4, 4.8, "trim"); v.rot(x, z, h * .72 + 4, h * .72 + 6, 3.8, None, only="trim"); [v.rot(x + math.cos(k) * 2, z + math.sin(k) * 2, h, h + 5, .5, "pillar") for k in np.arange(0, 6.2, 1.04)]; v.rot(x, z, h + 4, h + 5, 3.2, "dark"); roof(v, x, z, h + 5, 2.9, 7, "onion"); v.b(x, h + 1, z, "lamp")
    # nádvorie s bazénom, palmami a mačkami
    v.box(-6, -3, 6, 6, 0, 30, "dark"); v.box(-5, -2, 7, 5, 1, 29, None); [v.b(x, y, z, "minecraft:water") for x in range(-5, 5) for z in range(7, 29) for y in (-2, -1)]; [v.b(x, -3, z, "lamp") for x in (-3, 2) for z in range(9, 29, 5)]; v.box(-1.5, -1, 5, 1.5, 0, 31, "trim") if False else None
    for s in (-1, 1): cat(v, s * 17, 0, 24, 1.35, s); [tree(v, s * 9, z, 0, 1, z) for z in (8, 28)]; [post(v, s * 7 - .5, z, 0, 4) for z in (12, 18, 24)]
    # mestské domy a hradba s bránou
    for i, (x, z, w, h) in enumerate(((-38, 14, 5, 9), (39, 15, 5, 11), (-39, -12, 5, 12), (40, -14, 5, 9), (-34, 32, 4.4, 8), (34, 33, 4.4, 10), (-40, 1, 4, 7), (41, 1, 4, 7))): v.box(x - w, -3, z - w, x + w, h, z + w, ("wall", "dark")[i % 2]); v.box(x - w + 1, 0, z - w + 1, x + w - 1, h - 1, z + w - 1, None); v.box(x - w - .5, h - 1, z - w - .5, x + w + .5, h, z + w + .5, "trim"); v.box(x - w + 1, h, z - w + 1, x + w - 1, h + 2, z + w - 1, None); (roof(v, x, z, h, w - .8, w + 2, "onion") if i % 3 != 2 else v.box(x - w + 1, h + 2, z - w + 1, x + w - 1, h + 3, z + w - 1, "roof")); door(v, x - math.copysign(w, x), z, 0, "e", 2, 4, "roof", 1.8); [v.arch(x + a * 2.4, h - 5, z + w, 1.6, 3, 1.4, "glass", only=["wall", "dark"]) for a in (-1, 1)]; v.b(x, 1, z, "lamp")
    v.box(-46, -4, 39, 46, 9, 42, "wall"); [v.box(x, 9, 39, x + 1.5, 11, 42, "dark") for x in range(-46, 46, 3)]; v.box(-9, -3, 37, 9, 18, 43, "wall"); v.box(-9.5, 17, 36.5, 9.5, 18.5, 43.5, "metal"); v.box(-7, 1, 42.6, 7, 16, 43.4, "roof"); v.arch(0, 0, 40, 10, 14, 3.6, "dark", point=1.35); v.arch(0, 0, 40, 8, 13, 5, None, point=1.35); [tower(v, s * 11, 40, 0, 20, 3.4, 8, "wall", ("onion", 8, 1), 8, 4, .39) for s in (-1, 1)]; v.put((-60, -5, 36, 60, 12, 45), lambda x, y, z: np.hypot(x, z) > 58, None)


def build(n, show=False):
    f, w, h, d, y0, clear = C[n]; v = V(n, w, h, d, y0); r = random.Random(sum(map(ord, n))); f(v, r); plants(v, r, 900, w)
    for x, z, k in ((3, d * .28, "guard"), (-4, d * .3, "guard"), (5, d * .2, "folk"), (-7, d * .22, "folk"), (9, d * .25, "folk")):
        i, _, k2 = v.idx(x, 0, z); col = v.g[2 * i, :, 2 * k2] > 0; free = [y for y in range(y0 - 2, y0 + 20) if col[2 * y - 1] and not col[2 * y:2 * y + 5].any()]
        if free: v.ent(x, free[0] - y0, z, f"{n}_{k}", 180.)
    S = v.surface(); X, Z = np.meshgrid(np.arange(w) + .5 - w / 2, np.arange(d) + .5 - d / 2, indexing="ij"); In = (S >= 0) & (np.hypot(X, Z) < min(w, d) * .47)
    Y = np.arange(h)[None, :, None]; air = In[:, None, :] & (Y >= y0) & (Y < y0 + clear) if n != "bird" else np.zeros((w, h, d), bool)
    B = v.save(W / f"structure/mesto/{n}.nbt", air, tile=16)
    if show: preview(v, B, f"/tmp/w/mesta/{n}.png", scale=6)
    return n, len(B)


def worldgen():
    for i, n in enumerate(C):
        y0 = C[n][4]; ident = f"realms_world:{n}_city"
        dump(W / f"worldgen/template_pool/{n}_city.json", {"fallback": "minecraft:empty", "elements": [{"weight": 1, "element": {"element_type": "realms_world:dlazdice", "location": f"realms_world:mesto/{n}", "size": [C[n][1], C[n][2], C[n][3]], "tile": 16, "projection": "rigid"}}]})
        dump(W / f"worldgen/structure/{n}_city.json", {"type": "minecraft:jigsaw", "biomes": f"realms_world:{n}", "max_distance_from_center": 80, "project_start_to_heightmap": "WORLD_SURFACE_WG", "size": 1, "spawn_overrides": {"monster": {"bounding_box": "full", "spawns": []}}, "start_height": {"absolute": 1 - y0 if n != "sea" else 1 - y0}, "start_pool": f"realms_world:{n}_city", "step": "surface_structures", "terrain_adaptation": "none", "use_expansion_hack": False})
        dump(W / f"worldgen/structure_set/{n}_city.json", {"placement": {"type": "minecraft:random_spread", "spacing": 26, "separation": 12, "salt": 7120000 + i * 977}, "structures": [{"structure": ident, "weight": 1}]})


if __name__ == "__main__":
    from multiprocessing import Pool
    Path("/tmp/w/mesta").mkdir(parents=True, exist_ok=True); show = "nahlad" in sys.argv; want = [a for a in sys.argv[1:] if a in C] or list(C)
    with Pool(4) as p: [print(n, k, "blokov", flush=True) for n, k in p.starmap(build, [(n, show) for n in want], 1)]
    worldgen()
