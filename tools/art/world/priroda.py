#!/usr/bin/env python3
"""Príroda krajov: stromy, skaly a pamiatky ako plány (data/realms_world/structure/priroda) a samotné kraje (worldgen).

Použitie: python3 tools/art/world/priroda.py [nahlad]   (deterministické; s „nahlad“ uloží aj obrázky do /tmp/w/priroda)
"""
import json, math, random, shutil, sys
from pathlib import Path
import numpy as np
sys.path.insert(0, str(Path(__file__).resolve().parent))
from narody import N
from vox import V, fbm, noise, preview
D = Path(__file__).resolve().parents[3] / "world/src/main/resources/data"; W = D / "realms_world"
L = "leaves[persistent=true]"
S = {}      # meno → (funkcia, šírka, výška)


def sh(name, w, h, sink=1, **cfg): return lambda f: S.setdefault(name, (f, w, h, sink, cfg))
def rnd(seed): return random.Random(seed)
def lump(v, r, x, y, z, a, b, n=6):
    """Koruna z viacerých chumáčov s rozstrapkaným okrajom, nie hladká guľa."""
    s = r.randrange(9999); one(v, s, x, y, z, a, b)
    for i in range(n): q = i * 2 * math.pi / n + r.random(); one(v, s + i, x + math.cos(q) * a * .62, y + r.uniform(-.35, .3) * b, z + math.sin(q) * a * .62, a * .52, b * .66)
def one(v, s, x, y, z, a, b, c=None):
    c = c or a; h = lambda X, Y, Z: ((np.floor(X) * 73856093).astype(np.int64) ^ (np.floor(Y) * 19349663).astype(np.int64) ^ (np.floor(Z) * 83492791).astype(np.int64) ^ s * 7919) % 97 / 97.
    v.put((x - a - 1, y - b - 1, z - c - 1, x + a + 1, y + b + 1, z + c + 1), lambda X, Y, Z: ((X - x) / a) ** 2 + ((Y - y) / b) ** 2 + ((Z - z) / c) ** 2 < 1.12 - .62 * h(X, Y, Z), L, only="air")
def roots(v, r, R, y, n=5, l=3.5):
    for i in range(n): q = i * 2 * math.pi / n + r.random() * .6; v.curve([(math.cos(q) * R * .5, y + 2, math.sin(q) * R * .5), (math.cos(q) * (R + l * .5), y + .5, math.sin(q) * (R + l * .5)), (math.cos(q) * (R + l), y - 1.2, math.sin(q) * (R + l))], .8, "log", 6)


# ---- stromy: tri podoby na kraj
def conifer(v, r, h, R, tiers, lean=0):
    v.curve([(0, -1, 0, 1.0 if h > 16 else .75), (lean * .5, h * .5, 0, .8 if h > 16 else .6), (lean, h * .95, 0, .5)], .7, "log")
    for i in range(tiers):
        t = i / (tiers - 1); y = h * (.28 + .66 * t); q = R * (1 - t) ** .8 + 1.1; x = lean * y / h
        v.rot(x, 0, y - 1.6 - q * .2, y + 2.2, lambda u, q=q: q * (1 - u) ** .75, L, 8, r.random()); v.rot(x, 0, y - 1.6 - q * .2, y - .4 - q * .2, lambda u, q=q: (q - 1.4) * (1 - u * .5), None, only=L)
    v.rot(lean, 0, h - .5, h + 1.6, lambda u: 1.2 * (1 - u), L)
    if h > 16: roots(v, r, .8, 0, 5, 2.5)
def tall(v, r, h, R):
    p = [(0, -1, 0, 1.3), (.6, h * .3, .3, .95), (-.4, h * .6, -.3, .8), (0, h * .9, 0, .6)]; v.curve(p, 1, "log"); roots(v, r, 1.1, 0, 6, 3)
    for i in range(5):
        q = i * 2.4 + r.random(); y = h * (.52 + .1 * i); l = R * (1.05 - .13 * i); x, z = math.cos(q) * l, math.sin(q) * l; v.curve([(0, y - 2.5, 0), (x * .55, y - .3, z * .55), (x, y + .6, z)], .55, "log", 6); lump(v, r, x, y + 1.4, z, R * .52, 1.9, 5)
    lump(v, r, 0, h, 0, R * .62, 2.6)
def willow(v, r, h, R, glow=False):
    v.curve([(0, -1, 0, 1.6), (1.4, h * .35, .6, 1.2), (-.6, h * .7, -.4, 1.1), (0, h, 0, .8)], 1.2, "log"); roots(v, r, 1.4, 0, 6, 4)
    for i in range(6):
        q = i * math.pi / 3 + r.random() * .5; x, z = math.cos(q) * R * .7, math.sin(q) * R * .7; v.curve([(0, h * .72, 0), (x * .6, h + .6, z * .6), (x, h - .4, z)], .6, "log", 6)
    v.ell(0, h, 0, R, 3.4, R, L, cut=lambda x, y, z: y > h - 1.2)
    for i in range(int(R * 5)):
        q = r.random() * 2 * math.pi; k = R * r.uniform(.72, .98); x, z = math.floor(math.cos(q) * k) + .5, math.floor(math.sin(q) * k) + .5; d = r.randint(3, int(h * .62))
        for y in range(d): v.b(x, h - 1 - y, z, L)
        if glow and i % 5 == 0: v.b(x, h - 1 - d, z, "lamp")
def ball(v, r, h, R):
    v.curve([(0, -1, 0, 1.0), (.5, h * .4, 0, .8), (0, h * .8, 0, .7)], .8, "log"); roots(v, r, .8, 0, 4, 2)
    for i in range(3): q = i * 2.1 + r.random(); v.curve([(0, h * .5, 0), (math.cos(q) * R * .7, h * .85, math.sin(q) * R * .7)], .5, "log", 5)
    lump(v, r, 0, h, 0, R, R * .8, 7)
def embers(v, r, h, R):
    v.curve([(0, -1, 0, 1.5), (-1, h * .35, .8, 1.0), (.8, h * .7, -.5, .8), (.2, h, 0, .5)], 1, "log"); roots(v, r, 1.2, 0, 6, 3.5)
    for i in range(8):
        q = i * 2.4; y = h * (.35 + .07 * i); l = R * r.uniform(.6, 1); x, z = math.cos(q) * l, math.sin(q) * l; v.curve([(0, y, 0), (x * .6, y + 1.4, z * .6), (x, y + 4, z)], .5, "log", 6)
        if i % 4 != 3: one(v, r.randrange(9999), x, y + 4.4, z, 1.9, 1.2, 1.9); one(v, r.randrange(9999), x * .8, y + 3.2, z * .8, 1.3, .9, 1.3)
def umbrella(v, r, h, R):
    for s, k in ((1, 1), (-1, .72)):
        x = s * R * .45; v.curve([(0, -1, 0, 1.0), (x * .2, h * .35, 0, .8), (x, h * .75 * k, s * 1.2, .7), (x * 1.1, h * k, s * 1.4, .6)], .8, "log"); one(v, r.randrange(9999), x * 1.1, h * k + .4, s * 1.4, R * .72 * k + .8, 1.4, R * .72 * k + .8); one(v, r.randrange(9999), x * 1.1, h * k + 1.5, s * 1.4, R * .45 * k, 1.2, R * .45 * k)
def palm(v, r, h, R):
    e = r.uniform(2, 4); v.curve([(-e, -1, 0, .9), (-e * .7, h * .4, 0, .65), (0, h, 0, .6)], .7, "log")
    for i in range(8):
        q = i * math.pi / 4 + .2; c, s = math.cos(q), math.sin(q); v.curve([(0, h, 0, .7), (c * R * .45, h + 1.6, s * R * .45, .8), (c * R * .85, h + .3, s * R * .85, .65), (c * R, h - 2, s * R, .5)], .7, L, 7)
    for i in range(3): v.b(math.cos(i * 2.1) * 1.2, h - 1, math.sin(i * 2.1) * 1.2, "lamp" if i == 0 else "metal")
def layers(v, r, h, R):
    v.curve([(0, -1, 0, 1.1), (1.2, h * .35, 0, .8), (-.8, h * .7, .6, .7), (0, h, 0, .5)], .9, "log"); roots(v, r, .9, 0, 5, 3)
    for i in range(5): q = i * 2.5; y = h * (.42 + .14 * i); k = R * (.95 - .11 * i); x, z = math.cos(q) * k * .55, math.sin(q) * k * .55; v.curve([(0, y - 1.5, 0), (x, y, z)], .5, "log", 5); one(v, r.randrange(9999), x, y + .6, z, k * .75, 1.25, k * .62); one(v, r.randrange(9999), x * 1.3, y + 1.3, z * 1.3, k * .42, .9, k * .42)
def coral(v, r, h, R):
    def br(x, y, z, a, l, w, n):
        X, Y, Zz = x + math.cos(a) * l * .55, y + l, z + math.sin(a) * l * .55; v.curve([(x, y, z, w), ((x + X) / 2, y + l * .6, (z + Zz) / 2, w * .9), (X, Y, Zz, w * .8)], w, "log", 5)
        if n: [br(X, Y, Zz, a + s * r.uniform(.6, 1.1), l * .72, max(.5, w * .75), n - 1) for s in (-1, 1)]
        else: one(v, r.randrange(9999), X, Y + .4, Zz, 1.3, 1.0, 1.3)
    for i in range(3): br(0, -1, 0, i * 2.1 + r.random(), h * .4, 1.1, 2)


TREES = {"dwarf": lambda v, r, i: conifer(v, r, (12, 17, 23)[i], (4, 5, 6.5)[i], (5, 6, 8)[i], (0, 1, -1)[i]), "elf": lambda v, r, i: tall(v, r, (15, 20, 26)[i], (5.5, 7, 8.5)[i]), "dusk": lambda v, r, i: willow(v, r, (9, 12, 16)[i], (5, 6.5, 8.5)[i], i > 0),
         "hill": lambda v, r, i: ball(v, r, (6, 8, 10)[i], (3.2, 4.2, 5.4)[i]), "drake": lambda v, r, i: embers(v, r, (9, 13, 17)[i], (4, 5.5, 7)[i]), "orc": lambda v, r, i: umbrella(v, r, (7, 9, 12)[i], (5, 6.5, 8.5)[i]),
         "goblin": lambda v, r, i: willow(v, r, (7, 9, 11)[i], (4.5, 6, 7)[i]), "sea": lambda v, r, i: coral(v, r, (7, 10, 13)[i], 5), "giant": lambda v, r, i: conifer(v, r, (16, 22, 29)[i], (5, 6.5, 8.5)[i], (6, 8, 9)[i]),
         "bird": lambda v, r, i: ball(v, r, (7, 9, 12)[i], (3.6, 4.8, 6.4)[i]), "fox": lambda v, r, i: layers(v, r, (8, 11, 14)[i], (5, 6.5, 8)[i]), "dune": lambda v, r, i: palm(v, r, (8, 11, 14)[i], (4.5, 5.5, 6.5)[i])}


# ---- skaly a pamiatky
def crag(v, r, h, R, n=7, mat="rock", glow=None, lean=.25):
    """Zhluk naklonených hranolov (kryštál, čadič, ľad)."""
    for i in range(n):
        q = i * 2.4 + r.random(); d = 0 if i == 0 else R * r.uniform(.35, .8); H = h * (1 if i == 0 else r.uniform(.35, .75)); x, z = math.cos(q) * d, math.sin(q) * d; k = R * (.42 if i == 0 else r.uniform(.2, .32)); a, b = math.cos(q) * lean * (i > 0) + .08, math.sin(q) * lean * (i > 0)
        def fn(X, Y, Z): dx, dz = X - x - a * Y, Z - z - b * Y; t = np.clip((Y - H * .72) / (H * .28), 0, 1); return (np.maximum(np.abs(dx), np.abs(dx * .5 + dz * .87)) < k * (1 - t * .9)) & (np.abs(dx * .5 - dz * .87) < k * (1 - t * .9)) & (Y < H)
        v.put((-15, -3, -15, 15, H, 15), fn, mat)
        if glow: v.put((-15, -3, -15, 15, H, 15), lambda X, Y, Z: fn(X, Y, Z) & (np.sin(X * 1.1 + Y * .9 + Z * 1.3 + i) > .93), glow, only=mat)
def boulder(v, r, R, mat="rock"):
    for i in range(4): q = i * 1.7 + r.random(); v.ell(math.cos(q) * R * .5 * (i > 0), R * .3, math.sin(q) * R * .5 * (i > 0), R * r.uniform(.55, .85), R * r.uniform(.6, 1.0), R * r.uniform(.55, .8), mat)
def ring(v, x, y, z, R, w, d, mat, axis="z", teeth=0):
    def fn(X, Y, Z):
        u, c = (X - x, Z - z) if axis == "z" else (Z - z, X - x); q, a = np.hypot(u, Y - y), np.arctan2(Y - y, u); o = R + (np.cos(a * teeth) > .1) * 1.6 if teeth else R; return (q < o) & (q > R - w) & (np.abs(c) < d)
    v.put((x - R - 2, y - R - 2, z - R - 2, x + R + 2, y + R + 2, z + R + 2), fn, mat)


@sh("dwarf_runestone", 13, 16)
def _(v, r):
    v.rot(0, 0, -1, 1, 5.5, "dark", 8); v.rot(0, 0, 1, 2, 4.5, "wall", 8); v.put((-3, 2, -2, 3, 14, 2), lambda x, y, z: (np.abs(x) < 2.6 - np.clip(y - 10, 0, 9) * .55) & (np.abs(z) < 1.5 - y * .04), "wall"); v.crest(0, 6, 1, "south"); v.crest(0, 6, -2, "north")
    for y in (3, 9): v.b(-1, y, 1, "trim"), v.b(0, y, 1, "trim"), v.b(1, y, 1, "trim")
    for s in (-4, 3): v.b(s, 2, 0, "lamp")
@sh("dwarf_crag", 28, 24, 3, slope=9)
def _(v, r): crag(v, r, 20, 9, 9, glow="metal")
@sh("dwarf_drill", 20, 22, 6, slope=8)
def _(v, r):
    """Stratený vŕtací stroj: kužeľ so závitom trčí šikmo zo zeme."""
    for i in range(26): t = i / 25; v.ell(-6 + t * 11, -3 + t * 17, 0, 1 + t * 4, 1 + t * 4, 1 + t * 4, "metal" if i % 5 < 2 else "dark")
    ring(v, 5, 14, 0, 6.5, 1.6, 1.2, "metal"); v.b(5, 14, 5, "lamp"), v.b(5, 14, -6, "lamp")
@sh("elf_arch", 26, 18, 2, slope=5)
def _(v, r):
    for a in (0, .5): v.curve([(-10, -2, 3 - a * 8, 1.5), (-8, 7, 2 - a * 5, 1.2), (0, 14, 0, 1), (8, 7, -2 + a * 5, 1.2), (10, -2, -3 + a * 8, 1.5)], 1.2, "wall")
    v.b(0, 11, 0, "metal"), v.b(0, 10, 0, "lamp"); [v.b(r.randint(-9, 9), 14 - r.randint(0, 6), r.randint(-2, 2), L) for _ in range(5)]
@sh("elf_great", 32, 34, 2, slope=6)
def _(v, r):
    v.curve([(0, -2, 0, 3.4), (.5, 8, .3, 2.4), (-.5, 17, 0, 2), (0, 26, 0, 1.3)], 2, "log"); roots(v, r, 3, 0, 8, 6)
    for i in range(9): q = i * 2.4; y = 13 + i * 1.7; l = 11.5 - i * .75; x, z = math.cos(q) * l, math.sin(q) * l; v.curve([(0, y - 3, 0, 1), (x * .5, y, z * .5, .8), (x, y + 1, z, .6)], .8, "log", 7); lump(v, r, x * .95, y + 2, z * .95, 4.6, 2.1, 5); v.b(x * .7, y - 2, z * .7, "lamp")
    lump(v, r, 0, 29, 0, 5.5, 3, 6)
@sh("elf_statue", 13, 17)
def _(v, r):
    v.rot(0, 0, -1, 1.5, 4.6, "wall", 8); v.rot(0, 0, 1.5, 9, lambda t: 2.6 - 1.3 * t ** .6, "wall"); v.ell(0, 10.3, 0, 1.1, 1.3, 1.1, "wall")
    for s in (-1, 1): v.curve([(s * 1.1, 8.6, 0, .6), (s * 2.6, 9.6, 1, .5), (s * 2, 12.5, 1.4, .5)], .5, "wall")
    ring(v, 0, 13.4, 1, 2.4, .9, .6, "metal"); v.b(0, 13, 1, "lamp")
def shroom(v, x, z, h, R, r):
    v.curve([(x, -1, z, .9), (x + .8, h * .5, z, .7), (x, h, z, .8)], .8, "pillar"); v.ell(x, h, z, R, R * .62, R, "metal", cut=lambda X, Y, Z: Y > h - .2); v.rot(x, z, h - .9, h - .1, R * .86, "lamp"); v.rot(x, z, h - 1.2, h - .5, R * .5, None, only="lamp")
@sh("dusk_shrooms", 24, 18, slope=5)
def _(v, r): shroom(v, 0, 0, 12, 5.5, r); shroom(v, 7, 3, 7, 3.4, r); shroom(v, -6, 5, 5, 2.8, r); shroom(v, -3, -7, 8, 3.6, r)
@sh("dusk_thorns", 28, 18, 3, slope=6)
def _(v, r):
    for i in range(5): q = i * 1.26; c, s = math.cos(q), math.sin(q); v.curve([(c * 11, -3, s * 11, 1.8), (c * 10, 7, s * 10, 1.4), (c * 4, 13, s * 4, .9), (c * .6, 14, s * .6, .4)], 1, "dark"); [v.tube([(c * k, y, s * k, .8), (c * (k + 2.4), y + 1.8, s * (k + 2.4), .3)], .5, "dark") for k, y in ((10.6, 4), (8.4, 9.5))]
    v.rot(0, 0, 0, 1, 3, "floor"); v.b(0, 1, 0, "lamp")
@sh("dusk_moon", 18, 18, slope=5)
def _(v, r):
    v.rot(0, 0, -1, 1, 5, "dark", 6); v.put((-8, 0, -2, 8, 17, 2), lambda x, y, z: (np.hypot(x, y - 9) < 7.6) & (np.hypot(x - 2.4, y - 11) > 6.4) & (np.abs(z) < 1.2), "metal"); v.b(2, 11, 0, "lamp"), v.b(3, 10, 0, "lamp")
@sh("hill_hay", 18, 9)
def _(v, r):
    for x, z, R in ((-4, 2, 2.6), (3, -3, 2.6), (2.5, 4, 2.1)): v.put((x - 3, -1, z - 3, x + 3, 6, z + 3), lambda X, Y, Z: (np.hypot(X - x, Y - R + .3) < R) & (np.abs(Z - z) < 1.6), "roof")
@sh("hill_gourd", 20, 14)
def _(v, r):
    """Obrovská tekvica s dverami: niekto v nej býva."""
    v.put((-8, -1, -8, 8, 11, 8), lambda x, y, z: (np.hypot(x, z) / (7.4 + .6 * np.cos(np.arctan2(z, x) * 9))) ** 2 + ((y - 4.6) / 5) ** 2 < 1, "metal"); v.ell(0, 4, 0, 5.4, 3.4, 5.4, None); v.box(-6, 0, -6, 6, 1, 6, "planks", only="metal"); v.curve([(0, 9, 0, 1), (.6, 11, 0, .8), (2, 12.4, 0, .6)], .8, "log")
    v.arch(0, 1, 7, 2.2, 3, 3); [v.b(x, 5, 6 if abs(x) < 4 else 5, "glass") for x in (-4, 3)]; v.b(0, 7, 0, "lamp")
@sh("hill_standing", 22, 9)
def _(v, r):
    for i in range(8): q = i * math.pi / 4; v.put((-10, -1, -10, 10, 7, 10), lambda x, y, z: (np.abs((x - math.cos(q) * 8) * math.cos(q) + (z - math.sin(q) * 8) * math.sin(q)) < .8) & (np.abs(-(x - math.cos(q) * 8) * math.sin(q) + (z - math.sin(q) * 8) * math.cos(q)) < 1.3) & (y < 4 + (i * 5 % 3)), "rock")
    v.rot(0, 0, -1, .5, 2.4, "floor"); v.b(0, 1, 0, "lamp")
@sh("drake_spikes", 30, 28, 3, slope=9)
def _(v, r): crag(v, r, 25, 10, 9, "rock", "lamp", .35)
@sh("drake_vent", 26, 11, 3, slope=6)
def _(v, r): v.rot(0, 0, -3, 7, lambda t: 11 * (1 - t) ** 1.4 + 3.6, "rock"); v.rot(0, 0, 0, 9, lambda t: 1.8 + t * 1.2, None); v.rot(0, 0, -2, 4.6, 2.6, "lamp"); [v.curve([(math.cos(q) * 3, 6.6, math.sin(q) * 3, .8), (math.cos(q) * 6, 2.6, math.sin(q) * 6, .8), (math.cos(q) * 10, -.2, math.sin(q) * 10, .8)], .8, "lamp", 6, only="rock") for q in (.4, 2.3, 4.4)]
def skull(v, x, y, z, k, horns, mat="wall"):
    """Lebka draka alebo netvora hľadiaca na juh (+z)."""
    v.ell(x, y + 3 * k, z, 3.4 * k, 3 * k, 3.6 * k, mat); v.ell(x, y + 1.8 * k, z + 4.6 * k, 2.2 * k, 1.7 * k, 4 * k, mat); v.ell(x, y + 0 * k, z + 3.6 * k, 1.9 * k, .8 * k, 4 * k, mat)
    for s in (-1, 1):
        v.ell(x + s * 1.9 * k, y + 3.4 * k, z + 2.4 * k, 1.15 * k, 1.0 * k, 1.7 * k, None); v.ell(x + s * .8 * k, y + 2.8 * k, z + 8 * k, .5 * k, .5 * k, .9 * k, None)
        for j in range(4): v.put((x - 3 * k, y - k, z, x + 3 * k, y + 2 * k, z + 9 * k), lambda X, Y, Z, j=j: (np.hypot(X - x - s * 1.5 * k, Z - z - (3 + j * 1.45) * k) < .5 * k) & (Y > y + .3 * k) & (Y < y + 1.4 * k), mat)
        if horns: v.curve([(x + s * 2 * k, y + 5 * k, z - k, .9 * k), (x + s * 4.4 * k, y + 7.4 * k, z - 3.4 * k, .7 * k), (x + s * 5.6 * k, y + 8.2 * k, z - 7 * k, .5 * k), (x + s * 5 * k, y + 10.4 * k, z - 9 * k, .3 * k)], .6, mat)
@sh("drake_skull", 26, 24, 2, slope=7)
def _(v, r): skull(v, 0, 1, -2, 1.55, True)
@sh("orc_ribs", 32, 24, 3, slope=8)
def _(v, r):
    v.curve([(0, 1, -15, 1.1), (0, 13, -9, 1.5), (0, 17, 0, 1.7), (0, 13, 9, 1.4), (0, 3, 15, .9)], 1.4, "wall")
    for i in range(6):
        z = -10 + i * 4; y = 17 - (z / 11) ** 2 * 5; w = 9.5 - abs(z) * .28
        for s in (-1, 1): v.curve([(0, y, z, 1), (s * w * .8, y - 2, z, 1), (s * w * 1.1, y - 8, z + .6, .9), (s * w * .8, 1, z + 1, .8), (s * w * .6, -3, z + 1, .7)], .9, "wall", 7)
@sh("orc_skull", 26, 18, 2, slope=6)
def _(v, r):
    skull(v, 0, .4, -3, 1.4, False)
    for s in (-1, 1): v.curve([(s * 3.4, 2, 7, 1), (s * 6.6, 3, 9.6, .9), (s * 7.4, 8, 9.4, .5)], .8, "wall")
@sh("orc_totem", 13, 20)
def _(v, r):
    v.rot(0, 0, -1, 1, 4.6, "dark"); v.curve([(0, 0, 0, 1.2), (0, 13, 0, 1)], 1, "log"); skull(v, 0, 11, -1, .8, True)
    for y in (4, 8): v.tube([(-4, y + .6, 0), (4, y + .6, 0)], .6, "log"); [v.box(x - .8, y - 2.6, -.5, x + .8, y + .3, .5, "metal") for x in (-3, 3)]
@sh("goblin_gear", 24, 22, 5, slope=5)
def _(v, r): ring(v, 0, 8, 0, 9, 3, 1.4, "metal", teeth=9); [v.tube([(0, 8, 0), (math.cos(i * 2.09) * 7, 8 + math.sin(i * 2.09) * 7, 0)], 1, "metal") for i in range(3)]; ring(v, 0, 8, 0, 2.6, 1.3, 2, "dark"); ring(v, 9, 1, 4, 5, 2, 1, "roof", "x", 7)
@sh("goblin_heap", 24, 12)
def _(v, r):
    for i in range(26): q, d = r.random() * 6.28, r.random() ** .6 * 9; k = r.uniform(.8, 2.2); y = (9 - d) * .5; x, z = math.cos(q) * d, math.sin(q) * d; v.box(x - k, y - 2.5, z - k, x + k, y + r.uniform(.3, 1.2), z + k, r.choice(("wall", "metal", "roof", "planks", "dark", "wall")))
    v.curve([(3, 3, 2, 1.3), (4, 8, 3, 1.2), (7, 9, 4, 1.2)], 1.2, "roof"); v.b(-2, 6, 1, "lamp")
@sh("goblin_robot", 20, 15, 3, slope=5)
def _(v, r): v.put((-7, -3, -6, 7, 11, 6), lambda x, y, z: (np.abs(x) < 5.6) & (np.abs(z) < 4.6) & (y < 8.5) & (np.abs(x) + y < 13), "wall"); v.box(-5, 3.5, 3.6, 5, 7, 6, "dark"); [ring(v, s * 2.6, 5.4, 4.8, 1.9, .9, .9, "metal") for s in (-1, 1)]; v.b(-3, 5, 4, "lamp"), v.b(2, 5, 4, "lamp"); [v.box(x, 1, 4, x + 1, 2.4, 5.2, "metal") for x in (-4, -2, 0, 2)]; v.tube([(0, 8, 0), (0, 11.5, 0)], .5, "metal"); v.b(0, 11, 0, "lamp"); v.curve([(-6, 5, 0, 1.2), (-8.5, 3, 2, 1.1), (-8, -1, 5, 1.2)], 1.1, "roof")
@sh("sea_clam", 24, 14, slope=6, water=True)
def _(v, r):
    rib = lambda x, z: .5 * np.cos(np.arctan2(z + 7, x) * 13)
    v.put((-10, -1, -9, 10, 3, 9), lambda x, y, z: ((x / 9) ** 2 + ((z) / (7.4 + rib(x, z))) ** 2 + ((y - 2.6) / 3.6) ** 2 < 1) & ((x / 8) ** 2 + (z / 6.4) ** 2 + ((y - 3) / 2.6) ** 2 > 1), "wall")
    v.put((-10, 2, -10, 10, 13, 9), lambda x, y, z: (lambda a, b: ((x / 9) ** 2 + (a / (7.4 + .5 * np.cos(np.arctan2(a + 7, x) * 13))) ** 2 + (b / 3) ** 2 < 1) & ((x / 8) ** 2 + (a / 6.4) ** 2 + ((b + .9) / 2.6) ** 2 > 1) & (b > -.2))((z + 7) * .64 + (y - 3) * .77 - 7, (y - 3) * .64 - (z + 7) * .77), "dark"); v.ell(0, 3.4, 1, 2.2, 2.2, 2.2, "lamp")
@sh("sea_fan", 24, 18, slope=6, water=True)
def _(v, r):
    for i in range(9): a = math.pi * (.12 + .095 * i); v.curve([(0, -1, 0, 1), (math.cos(a) * 6, math.sin(a) * 7, math.sin(i) * .8, .7), (math.cos(a) * 10, math.sin(a) * 14, math.sin(i * 2) * 1.4, .6)], .7, "metal", 6); one(v, r.randrange(9999), math.cos(a) * 10, math.sin(a) * 14, math.sin(i * 2) * 1.4, 1.1, 1.1, 1.1)
@sh("sea_shell", 22, 16, 2, slope=6, water=True)
def _(v, r):
    for i in range(70): t = i / 69; a = t * 4.3 * math.pi; R = 7.4 * (1 - t) ** 1.0; k = 3.6 * (1 - t) + .5; v.ell(math.cos(a) * R, 3 + t * 9, math.sin(a) * R, k, k, k, "wall" if i % 6 < 4 else "dark")
@sh("giant_spikes", 30, 32, 3, slope=9)
def _(v, r): crag(v, r, 29, 10, 9, "wall", "glass", .22)
@sh("giant_sword", 22, 34, 5, slope=9)
def _(v, r):
    """Meč obra zabodnutý do zeme; čepeľ dolu."""
    v.plate([(-2.6, 20), (-2.6, -1), (0, -5), (2.6, -1), (2.6, 20)], "z", -1, 1, "wall"); v.box(-.6, -4, -1.5, .6, 20, 1.5, "metal"); v.plate([(-8, 23.4), (-7, 20), (7, 20), (8, 23.4), (5, 22.4), (-5, 22.4)], "z", -1.6, 1.6, "dark"); v.box(-1, 22, -1, 1, 28, 1, "log"); v.ell(0, 28.6, 0, 1.8, 1.7, 1.8, "metal"); v.b(0, 21, 1, "lamp"), v.b(0, 21, -2, "lamp")
@sh("giant_cairn", 18, 18, slope=6)
def _(v, r): y = 0; [(v.ell(r.uniform(-.6, .6), y0, r.uniform(-.6, .6), R, h, R * .9, "rock")) for y0, R, h in ((1.4, 7, 2.4), (5, 5.2, 1.9), (8, 4, 1.7), (10.6, 2.8, 1.4), (12.8, 1.8, 1.2))]; v.b(0, 14, 0, "lamp")
def isle(v, R, y, depth, seed, x=0, z=0):
    n = fbm(seed, 7); v.put((x - R - 2, y - depth, z - R - 2, x + R + 2, y + 3, z + R + 2), lambda X, Y, Z: (lambda q, e: (Y < y + 1.2 * n(X, Z)) & (Y > y - depth * np.clip(1 - (q / e) ** 1.7, 0, 1) * (.6 + .8 * n(X * 2, Z * 2))) & (q < e))(np.hypot(X - x, Z - z), R * (.82 + .36 * n(X * .8 + 40, Z * .8))), lambda X, Y, Z: np.where(Y > y + 1.2 * n(X, Z) - 1, v.m("turf"), np.where(Y > y - 2, v.m("soil"), v.m("rock"))))
@sh("bird_isle", 28, 34, 0, lift=30)
def _(v, r): isle(v, 11, 16, 14, 5); w = V("bird", 28, 34, 28); ball(w, r, 8, 4.6); _paste(v, w, -3, 16, -2)
@sh("bird_isles", 32, 30, 0, lift=24)
def _(v, r): isle(v, 8, 12, 10, 9, -6, -5); isle(v, 5.5, 19, 8, 12, 8, 4); v.curve([(-2, 13, -1, .6), (2, 14.6, 1, .6), (5, 19.4, 3, .6)], .7, "planks", flat=1.6); w = V("bird", 28, 34, 28); ball(w, r, 6, 3.4); _paste(v, w, 8, 19, 4)
@sh("bird_nest", 20, 20)
def _(v, r):
    v.curve([(0, -1, 0, 1.4), (.6, 6, 0, 1.1), (0, 11, 0, 1.2)], 1.2, "log")
    for i in range(16): q = i * math.pi / 8; v.tube([(math.cos(q) * 4.6, 11 + (i % 3) * .7, math.sin(q) * 4.6), (math.cos(q + .9) * 5.4, 12 + (i % 2), math.sin(q + .9) * 5.4)], .7, "roof" if i % 4 == 0 else "planks")
    v.rot(0, 0, 10, 11.4, 5, "planks"); [v.ell(x, 13, z, 1.3, 1.7, 1.3, "wall") for x, z in ((-1.5, 0), (1.5, .8), (0, -1.8))]
def torii(v, w, h, z=0, x=0, mat="dark", y=0):
    for s in (-1, 1): v.box(x + s * w / 2 - 1, y - 1, z - 1, x + s * w / 2 + 1, y + h, z + 1, mat); v.box(x + s * w / 2 - 1.5, y - 1, z - 1.5, x + s * w / 2 + 1.5, y + 1, z + 1.5, "roof")
    v.box(x - w / 2 - 1.5, y + h - 4, z - .5, x + w / 2 + 1.5, y + h - 2.5, z + .5, mat); v.put((x - w, y + h - 1, z - 2, x + w, y + h + 4, z + 2), lambda X, Y, Z: (np.abs(X - x) < w / 2 + 3) & (np.abs(Z - z) < 1) & (Y > y + h - .5 + ((X - x) / w) ** 2 * 3) & (Y < y + h + .6 + ((X - x) / w) ** 2 * 3.4), mat)
    v.put((x - w, y + h - 1, z - 2, x + w, y + h + 5, z + 2), lambda X, Y, Z: (np.abs(X - x) < w / 2 + 3.6) & (np.abs(Z - z) < 1.5) & (Y > y + h + .5 + ((X - x) / w) ** 2 * 3.4) & (Y < y + h + 1.5 + ((X - x) / w) ** 2 * 3.8), "roof"); v.b(x, y + h - 2, z, "metal")
@sh("fox_gate", 20, 16)
def _(v, r): torii(v, 9, 10); v.box(-3, -1, -5, 3, 0, 5, "floor")
@sh("fox_lantern", 13, 12)
def _(v, r): v.rot(0, 0, -1, 1, 3.4, "rock", 6); v.rot(0, 0, 1, 5, 1, "wall"); v.rot(0, 0, 5, 6, 2, "dark", 4, math.pi / 4); [v.b(x, 6, z, "lamp") for x in (-1, 0) for z in (-1, 0)]; v.rot(0, 0, 7, 10, lambda t: 3.6 * (1 - t) ** 1.7 + .4, "roof", 4, math.pi / 4)
@sh("fox_rocks", 22, 14, 2, slope=6)
def _(v, r): boulder(v, r, 6.5); w = V("fox", 24, 20, 24); layers(w, r, 7, 4.4); _paste(v, w, 0, 5, 0)
@sh("dune_glass", 28, 20, 3, slope=9)
def _(v, r): crag(v, r, 16, 9, 9, "glass", "lamp", .5)
@sh("dune_columns", 26, 16, 1, slope=6)
def _(v, r):
    for i, (x, z, h) in enumerate(((-8, -5, 11), (-3, -6, 7), (3, -6, 12), (8, -5, 4), (-8, 5, 5), (8, 5, 12))): v.rot(x, z, -1, 1, 2, "dark"); v.rot(x, z, 1, h, 1.2, "pillar"); (v.rot(x, z, h, h + 1.5, lambda t: 1.3 + t, "dark") if h > 9 else None)
    v.box(-9, 12, -6, 4, 13, -4, "trim"); v.tube([(-4, .6, 3), (3, .8, 6)], 1.2, "pillar"); v.box(-6, -1, -3, 6, 0, 3, "floor")
@sh("dune_cat", 20, 20, 5, slope=7)
def _(v, r):
    """Kamenná mačka zasypaná po prsia pieskom."""
    v.ell(0, 3, -3, 5.4, 7, 6, "wall"); v.ell(0, 11, 1, 4, 3.6, 3.7, "wall"); v.ell(0, 10, 4, 2, 1.5, 1.6, "wall")
    for s in (-1, 1): v.put((-6, 12, -2, 6, 19, 3), lambda x, y, z: (np.abs(x - s * 2.5) < 1.8 * (17.4 - y) / 4.4) & (np.abs(z) < 1.1) & (y > 12.5) & (y < 17.4), "wall"); v.b(s * 1.6 - .5, 11, 4, "lamp"), v.tube([(s * 3, -4, 5), (s * 3, 1, 6)], 1.7, "wall")
    v.rot(0, 0, 6.4, 8, 4.1, "metal", only="wall"); v.put((-5, 5, -4, 5, 9, 6), lambda x, y, z: (np.hypot(x, z - 1) < 4.4) & (y > 6.6) & (y < 8.2), "metal", only="air")


def _paste(v, w, x, y, z):
    """Prenesie malý plán do väčšieho."""
    for p in np.argwhere(w.g[::2, ::2, ::2] >= 0) * 0 if False else []: pass
    ox, oy, oz = int((x + v.w / 2 - w.w / 2) * 2), int((y + v.y0 - w.y0) * 2), int((z + v.d / 2 - w.d / 2) * 2); g = w.g; I = np.argwhere(g > 0); Q = I + (ox, oy, oz); ok = ((Q >= 0) & (Q < v.g.shape)).all(1); I, Q = I[ok], Q[ok]; mp = np.array([0] + [v.m(k) for k in w.names[1:]]); v.g[tuple(Q.T)] = mp[g[tuple(I.T)]]
    for (a, b, c), t in w.over.items(): v.over[a + ox // 2, b + oy // 2, c + oz // 2] = t


# ---------------------------------------------------------------- kraje
SKY = {"dwarf": ("8fb4e8", "c8cfd8", "3f76a4"), "elf": ("a8c8ff", "e4ecff", "8fc4ee"), "dusk": ("3c3466", "4a4070", "3a4aa8"), "hill": ("8cc0ff", "f6e8c0", "4a9ae0"), "drake": ("b0705c", "a86a54", "7a3a30"), "orc": ("e0a878", "e8b890", "8a6a58"),
       "goblin": ("c8b49c", "dcc4a0", "9a6440"), "sea": ("80d8f4", "ccf4f8", "48dcea"), "giant": ("a0ccf4", "dcecfc", "6ab0ec"), "bird": ("a4ccff", "ffe4ec", "80c4ff"), "fox": ("a8c0e8", "f4d8c0", "5a88b8"), "dune": ("88d0ec", "fcdcc4", "28b4c8")}
# farba svetla lámp a najnižšie svetlo v podzemí; bežné oranžové svetlo mení tyrkysové steny na zelené
GLOW = {"elf": "f2f4ff", "dusk": "ccd6ff", "sea": "d6e4ff", "giant": "dce8ff", "bird": "fff6e8", "dune": "fff0dc", "goblin": "ffd6c0"}
AMBIENT = {"dusk": "242840", "giant": "20283a", "sea": "1c2634", "elf": "1e222c"}
DENS = {"dwarf": 5, "elf": 5, "dusk": 7, "hill": 1, "drake": 2, "orc": 1, "goblin": 4, "sea": 3, "giant": 3, "bird": 2, "fox": 6, "dune": 1}


def dump(p, o): p.parent.mkdir(parents=True, exist_ok=True); p.write_text(json.dumps(o, ensure_ascii=False, separators=(",", ":")) + "\n")


def feature(name, plans, place, **cfg):
    dump(W / f"worldgen/configured_feature/{name}.json", {"type": "realms_world:shape", "config": {"plans": [f"realms_world:priroda/{p}" for p in plans], **cfg}})
    dump(W / f"worldgen/placed_feature/{name}.json", {"feature": f"realms_world:{name}", "placement": place + [{"type": "minecraft:in_square"}, {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR_WG" if cfg.get("water") else "WORLD_SURFACE_WG"}, {"type": "minecraft:biome"}]})


def lands():
    base = json.loads(Path("/tmp/mc/data/minecraft/worldgen/biome/forest.json").read_text()) if Path("/tmp/mc").exists() else None
    if base is None: raise SystemExit("chýbajú dáta hry v /tmp/mc (rozbaľ minecraft-patched-…-sources.jar)")
    for n in N:
        sky, fog, water = SKY[n]; b = json.loads(json.dumps(base)); w = n == "sea"
        feature(f"{n}_trees", [f"{n}_tree_{i}" for i in (0, 0, 1, 1, 2)], [{"type": "minecraft:count", "count": DENS[n]}], sink=1, slope=5, water=w)
        marks = [k for k in S if k.startswith(n + "_")]
        for i, k in enumerate(marks): cfg = S[k][4]; feature(k, [k], [{"type": "minecraft:rarity_filter", "chance": 12 + i * 8}], sink=S[k][3], **cfg)
        for q, c in (("sprout", 5), ("bloom", 1)):
            dump(W / f"worldgen/configured_feature/{n}_{q}.json", {"type": "minecraft:simple_block", "config": {"to_place": {"type": "minecraft:simple_state_provider", "state": {"Name": f"realms_world:{n}_{q}"}}}})
            dump(W / f"worldgen/placed_feature/{n}_{q}.json", {"feature": f"realms_world:{n}_{q}", "placement": [{"type": "minecraft:count", "count": c}, {"type": "minecraft:in_square"}, {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"}, {"type": "minecraft:biome"}, {"type": "minecraft:count", "count": 22 if q == "sprout" else 10}, {"type": "minecraft:random_offset", "xz_spread": {"type": "minecraft:trapezoid", "max": 7, "min": -7, "plateau": 0}, "y_spread": {"type": "minecraft:trapezoid", "max": 3, "min": -3, "plateau": 0}}, {"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:all_of", "predicates": [{"type": "minecraft:matching_block_tag", "tag": "minecraft:air"}, {"type": "minecraft:would_survive", "state": {"Name": f"realms_world:{n}_{q}"}}]}}]})
        b["attributes"] = {"minecraft:audio/background_music": b["attributes"]["minecraft:audio/background_music"], "minecraft:visual/sky_color": "#" + sky, "minecraft:visual/fog_color": "#" + fog, "minecraft:visual/water_fog_color": "#" + water, "minecraft:visual/ambient_light_color": "#" + AMBIENT.get(n, "1a1714")}
        if n in GLOW: b["attributes"]["minecraft:visual/block_light_tint"] = "#" + GLOW[n]
        b["effects"] = {"water_color": "#" + water, "grass_color": "#" + N[n]["zem"][0], "foliage_color": "#" + N[n]["strom"][2]}
        b["temperature"] = {"giant": 0.0, "dune": 2.0, "drake": 2.0, "orc": 2.0}.get(n, .7); b["has_precipitation"] = n not in ("dune", "drake", "orc"); b["downfall"] = 0.4
        b["features"][4] = [f"realms_world:{k}" for k in marks]; b["features"][9] = ["minecraft:glow_lichen", f"realms_world:{n}_trees", f"realms_world:{n}_bloom", f"realms_world:{n}_sprout"]; b["features"][10] = []
        b["features"][6] = [f for f in b["features"][6] if "disk" not in f]
        if w: b["spawners"]["water_ambient"] = [{"type": "minecraft:tropical_fish", "maxCount": 8, "minCount": 8, "weight": 25}]; b["spawners"]["water_creature"] = [{"type": "minecraft:dolphin", "maxCount": 2, "minCount": 1, "weight": 2}]
        dump(W / f"worldgen/biome/{n}.json", b)
    dump(D / "minecraft/tags/worldgen/biome/is_overworld.json", {"values": [f"realms_world:{n}" for n in N]})
    for t in ("stone_ore_replaceables", "animals_spawnable_on"): dump(D / f"minecraft/tags/block/{t}.json", {"values": [f"realms_world:{n}_{'rock' if 'ore' in t else 'turf'}" for n in N]})


def main():
    out = W / "structure/priroda"; shutil.rmtree(out, ignore_errors=True)
    for p in ("configured_feature", "placed_feature", "biome"): shutil.rmtree(W / "worldgen" / p, ignore_errors=True)
    pics = Path("/tmp/w/priroda"); show = "nahlad" in sys.argv; jobs = []
    for i, n in enumerate(N):
        for k in range(3): jobs.append((f"{n}_tree_{k}", n, (18, 24, 28)[k], (22, 28, 36)[k], 2, lambda v, r, n=n, k=k: TREES[n](v, r, k)))
    for k, (f, w, h, sink, cfg) in S.items(): jobs.append((k, k.split("_")[0], w, h + sink, sink, f))
    for i, (name, n, w, h, sink, f) in enumerate(jobs):
        if "tree" in name: sink = 1
        v = V(n, w, h, w, sink); f(v, rnd(i * 7 + 3)); B = v.save(out / f"{name}.nbt")
        if show: pics.mkdir(exist_ok=True); preview(v, B, pics / f"{name}.png", scale=5)
    lands(); print(len(jobs), "podôb")


if __name__ == "__main__": main()
