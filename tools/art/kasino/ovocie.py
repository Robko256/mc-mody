#!/usr/bin/env python3
"""Obrázky automatov (docs/economy/59): ovocie, zvony, sedmičky… 16 × 16 bodov, bez zelenej (listy sú zlaté a hnedé).
Zapíše atlas do okna (gui/casino/signs.png) a pás valca pre každý automat (block/casino/reel_*.png). Poradie je `Odds.SYMBOLS`, automaty `Odds.Machine`.
Použitie: python3 tools/art/kasino/ovocie.py [náhľad.png]"""
import math, sys
from pathlib import Path
from PIL import Image

RES = Path(__file__).resolve().parents[3] / "economy/src/main/resources/assets/realms_economy"
N, h = 16, lambda c: tuple(int(c[i:i + 2], 16) for i in (1, 3, 5))
# tmavý okraj, tieň, základ, svetlo, odlesk
P = {k: [h(c) for c in v.split()] for k, v in {"red": "#5a0612 #9c1020 #d8202e #f4584a #ffd8c8", "yellow": "#8a5a06 #d89a10 #f8cc28 #ffe86a #fffbe0", "orange": "#8a3204 #d05a08 #f68a1c #ffb44a #fff0c8",
     "plum": "#200a44 #41187e #6a34b8 #9462e0 #ead8ff", "grape": "#2c0834 #5e1668 #942c9c #c45ac4 #ffdcf8", "gold": "#6e4410 #b87a1c #eab838 #ffe078 #fffbe0", "berry": "#6a0420 #b0103a #e82a50 #ff6a78 #ffe0e0",
     "gem": "#123a7a #2a6ad0 #58a8f8 #a8dcff #ffffff", "leaf": "#4a2a08 #8a5414 #b87a24 #dca648 #f0d088", "ink": "#0e0a12 #1c1622 #2a2232 #453a52 #8a7c9c"}.items()}


class Pic:
    def __init__(s): s.im = Image.new("RGBA", (N, N)); s.px = s.im.load()

    def shape(s, inside, pal, cx, cy, r, edge=True):
        """Vyplní tvar: svetlo zľava hore, tmavý okraj; inside(x, y) v stredoch bodov."""
        p = P[pal]
        for y in range(N):
            for x in range(N):
                if not inside(x + .5, y + .5): continue
                out = edge and not all(inside(x + .5 + a, y + .5 + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                l = ((x + .5 - cx) + (y + .5 - cy)) / r
                s.px[x, y] = (*(p[0] if out else p[4] if -.95 < l < -.55 and abs((x + .5 - cx) - (y + .5 - cy)) < r * .45 else p[3] if l < -.35 else p[2] if l < .5 else p[1]), 255)
        return s

    def ell(s, cx, cy, a, b, pal, t=0, edge=True):
        c, n = math.cos(math.radians(t)), math.sin(math.radians(t))
        return s.shape(lambda x, y: (((x - cx) * c + (y - cy) * n) / a) ** 2 + (((y - cy) * c - (x - cx) * n) / b) ** 2 <= 1, pal, cx, cy, max(a, b), edge)

    def dots(s, c, *pts):
        for x, y in pts: s.px[x, y] = (*c, 255)
        return s

    def rows(s, rows, pal, x0=0, y0=0):
        for y, r in enumerate(rows):
            for x, v in enumerate(r):
                if v != ".": s.px[x + x0, y + y0] = (*P[pal][int(v)], 255)
        return s


L = P["leaf"]
def cherry(): return Pic().dots(L[1], (10, 1), (9, 2), (8, 3), (7, 4), (6, 5), (5, 6), (10, 2), (11, 3), (11, 4), (12, 5), (12, 6)).ell(13, 2.4, 3, 1.6, "leaf", -20).ell(4.5, 10.5, 4.4, 4.4, "red").ell(11.5, 10.5, 4.4, 4.4, "red")
def lemon(): return Pic().shape(lambda x, y: (lambda u, v: (u / 6.9) ** 2 + (v / 5.2) ** 2 <= 1 or abs(u) < 8.6 and abs(v) < 1.7)(((x - 8) - (y - 8)) * .7071, ((x - 8) + (y - 8)) * .7071), "yellow", 8, 8, 6)
def orange(): return Pic().ell(8, 9, 6.6, 6.4, "orange").dots(P["orange"][1], (10, 7), (7, 11), (11, 11), (5, 9), (9, 13)).ell(10.4, 2.6, 3.4, 1.5, "leaf", -18).dots(L[0], (8, 2), (7, 3))
def plum(): return Pic().ell(8, 9, 6.2, 6.6, "plum").dots(P["plum"][1], (9, 3), (10, 5), (11, 7), (11, 9), (10, 11), (9, 13)).dots(L[1], (9, 1), (8, 2)).ell(12, 2.2, 3, 1.5, "leaf", -10)
def grape():
    p = Pic().dots(L[0], (8, 0), (8, 1)).ell(11.4, 2.4, 3.6, 1.9, "leaf", 12)
    for x, y in ((3.6, 5.4), (8, 4.8), (12.4, 6), (5.6, 8.6), (10.2, 8.8), (7.8, 12.4)): p.ell(x, y, 2.75, 2.75, "grape")
    return p
def berry():
    p = Pic().shape(lambda x, y: y > 3 and abs(x - 8) < 6.9 * (1 - ((y - 3) / 12.6) ** 2.1) ** .8 if y < 15.4 else False, "berry", 8, 8, 7)
    return p.dots(P["yellow"][3], (5, 7), (8, 6), (11, 7), (6, 10), (10, 10), (8, 12), (8, 9)).rows(["..3...3...", ".33323332.", "1122322211", "..1..1..1."], "leaf", 3, 1)
def banana(): return Pic().shape(lambda x, y: math.hypot(x - 5.2, y - 2) > 6.6 and math.hypot(x - 7.2, y - 5) < 8.4 and y > 2 and x > 1.2, "yellow", 9, 9, 7).dots(L[0], (14, 2), (13, 2), (1, 9))
def bell(): return Pic().ell(8, 13.4, 1.9, 1.7, "gold").shape(lambda x, y: 1.6 < y < 12.6 and abs(x - 8) < (3.6 + max(0, y - 8.4) * .95 if y > 4 else 2.6 + (y - 2) * .4) or 11 < y < 13 and abs(x - 8) < 7, "gold", 7.4, 7, 6.4).dots(P["gold"][1], (8, 0), (7, 0), (7, 1), (8, 1))
def star(): return Pic().shape(lambda x, y: (lambda r, a: r < 8 * (.5 + .5 * abs(((a / math.pi * 2.5) % 1) * 2 - 1)) - .1)(math.hypot(x - 8, y - 8.6), math.atan2(x - 8, y - 8.6) + math.pi), "gold", 8, 8, 6)
def seven(): return Pic().shape(lambda x, y: 1 < y < 5.4 and 1.6 < x < 14.4 or y >= 5 and y < 15 and abs(x - (12.4 - (y - 4.4) * .62)) < 2.3, "red", 7, 7, 7).dots(P["gold"][3], *[(x, 2) for x in range(3, 13)])
def bar():
    p = Pic().shape(lambda x, y: 0 < x < 16 and 3.9 < y < 12.1, "gold", 8, 8, 9).shape(lambda x, y: 1 < x < 15 and 5 < y < 11, "ink", 8, 8, 20, False)
    G = {"B": ["##.", "#.#", "##.", "##.", "#.#", "##."], "A": [".#.", "#.#", "#.#", "###", "#.#", "#.#"], "R": ["##.", "#.#", "#.#", "##.", "#.#", "#.#"]}
    for i, l in enumerate("BAR"): p.dots(P["gold"][3], *[(2 + i * 4 + x, 5 + y) for y in range(6) for x in range(3) if G[l][y][x] == "#"])
    return p
def crown(): return Pic().shape(lambda x, y: 5 < y < 11.6 and 1 < x < 15 and y > 2.2 + 5.6 * (1 - abs(((x - 1) / 7 % 1) * 2 - 1)) or 12 < y < 15 and 1.4 < x < 14.6 or any(math.hypot(x - a, y - 3.4) < 1.6 for a in (1.8, 8, 14.2)), "gold", 7, 8, 8).dots(P["red"][2], (4, 13), (11, 13)).dots(P["gem"][2], (7, 13), (8, 13))
def diamond(): return Pic().rows([], "gem").shape(lambda x, y: 2 < y <= 6.2 and abs(x - 8) < 4.6 + (y - 2) * .8 or 6 < y < 15 and abs(x - 8) < (15 - y) * .87, "gem", 8, 7, 7).dots(P["gem"][1], *[(x, 6) for x in range(2, 14)], (5, 7), (6, 9), (7, 11), (10, 7), (9, 9), (8, 11)).dots(P["gem"][4], (5, 3), (6, 4), (4, 4))


SYMBOLS = [cherry, lemon, orange, plum, grape, berry, banana, bell, star, bar, crown, diamond, seven]
REELS = {"slots": [0, 1, 2, 3, 7, 12], "slots_citrus": [1, 2, 6, 5, 8, 7], "slots_grape": [4, 3, 5, 0, 11, 12], "slots_gold": [9, 7, 8, 10, 11, 12]}


def main():
    pics = [f().im for f in SYMBOLS]
    atlas = Image.new("RGBA", (N * len(pics), N))
    for i, p in enumerate(pics): atlas.paste(p, (i * N, 0))
    atlas.save(RES / "textures/gui/casino/signs.png")
    for n, ids in REELS.items():
        strip = Image.new("RGBA", (N, N * 6), (248, 241, 222, 255))
        for i, k in enumerate(ids):
            strip.alpha_composite(pics[k], (0, i * N))
            for x in range(N): strip.putpixel((x, i * N), (214, 200, 168, 255))
        strip.save(RES / f"textures/block/casino/reel_{n}.png")
    if len(sys.argv) > 1:
        s = Image.new("RGB", (N * 13 * 8, N * 8), (248, 241, 222)); a = atlas.resize(s.size, Image.NEAREST); s.paste(a, (0, 0), a); s.save(sys.argv[1])


if __name__ == "__main__": main()
