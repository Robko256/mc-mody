"""Koža premeny Argosa (reign/client/Morphs): tmavý základ s tenkými fialovými žilami, dá sa klásť vedľa seba bez švu.
Tvár nad mestom (reign/client/Visions): každý bod obrázka je jedna mora, za ňou je žiara.
Spustenie: python3 tools/art/elite/svetlo.py"""
import random
from PIL import Image

OUT = 'elite/src/main/resources/assets/realms_elite/textures/svetlo/'


def cells(size, n, seed):
    """Vzdialenosť k hranici dvoch najbližších buniek; okraje obrázka na seba nadväzujú."""
    r = random.Random(seed)
    pts = [(r.random() * size, r.random() * size) for _ in range(n)]
    def edge(x, y):
        d = sorted(min(abs(x - a), size - abs(x - a)) ** 2 + min(abs(y - b), size - abs(y - b)) ** 2 for a, b in pts)
        return d[1] ** 0.5 - d[0] ** 0.5
    return edge


def inside(poly, x, y):
    hit = False
    for i in range(len(poly)):
        (a, b), (c, d) = poly[i], poly[i - 1]
        if (b > y) != (d > y) and x < (c - a) * (y - b) / (d - b) + a: hit = not hit
    return hit


def near(poly, x, y):
    out = 99
    for i in range(len(poly)):
        (a, b), (c, d) = poly[i], poly[i - 1]
        t = max(0, min(1, ((x - a) * (c - a) + (y - b) * (d - b)) / ((c - a) ** 2 + (d - b) ** 2)))
        out = min(out, ((x - a - t * (c - a)) ** 2 + (y - b - t * (d - b)) ** 2) ** 0.5)
    return out


def face():
    """Čierna koruna, maska z krídel, biele oči, fialová tvár a prísne ústa (schválený obraz z 26. 12.)."""
    w, h = 42, 44
    wing = [(0.5, 19), (5, 13.5), (12, 11.5), (20.5, 5), (20.5, 13), (17.5, 20), (14.5, 27.5), (9.5, 27), (4, 22.5)]
    eye = [(3.5, 21.5), (6.5, 17.6), (14.5, 14.8), (13.2, 18.4), (8.5, 21.4)]
    img = Image.new('RGBA', (w, h))
    for x in range(w):
        for y in range(h):
            a, q = abs(x + 0.5 - w / 2), y + 0.5
            wide = 13.5 * max(0, 1 - ((14 - q) / 13) ** 2) ** 0.5 if q < 14 else 16.5 if q < 24 else 16.5 * max(0, 1 - ((q - 24) / 19.5) ** 2) ** 0.5
            c = None
            if a < wide: c = (30, 17, 52) if q < 14 else (88, 40, 196) if a < wide - 5 else (68, 28, 158)
            if a < 7.5 and 33 + (a / 7.5) ** 2 * 2.4 < q < 35.4 + (a / 7.5) ** 2 * 2.8: c = (24, 13, 42)
            edge = near(wing, a, q)
            if inside(wing, a, q): c = (176, 98, 255) if edge < 1.25 else (30, 17, 52)
            if inside(eye, a, q): c = (255, 255, 255)
            if c: img.putpixel((x, y), c + (255,))
    img.save(OUT + 'tvar.png')


def glow():
    n = 48
    img = Image.new('RGBA', (n, n))
    for x in range(n):
        for y in range(n):
            d = min(1, ((x + 0.5 - n / 2) ** 2 + (y + 0.5 - n / 2) ** 2) ** 0.5 / (n / 2))
            img.putpixel((x, y), (140, 74, 240, int(150 * (1 - d) ** 1.4)))
    img.save(OUT + 'ziara.png')


def main():
    size = 32
    a, b = cells(size, 7, 4), cells(size, 26, 11)
    base = Image.new('RGBA', (size, size))
    for x in range(size):
        for y in range(size):
            e, f = a(x + 0.5, y + 0.5), b(x + 0.5, y + 0.5)
            base.putpixel((x, y), (104, 52, 196, 255) if e < 0.55 else (46, 26, 88, 255) if e < 1.3 else (24, 15, 43, 255) if f < 1.6 else (17, 11, 31, 255))
    base.save(OUT + 'tma.png')
    face()
    glow()


main()
