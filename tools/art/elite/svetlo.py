"""Koža premeny Argosa (reign/client/Morphs): tmavý základ s tenkými fialovými žilami, dá sa klásť vedľa seba bez švu.
Mora a žiara hlavy nad mestom (reign/client/Visage) a obloha Intrusion (client/AstralSky).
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


def silhouette():
    """Celá mora jednou farbou; hra ju zafarbí (tvár a oči hlavy nad mestom)."""
    img = Image.open(OUT + 'mora.png').convert('RGBA')
    img.putdata([(255, 255, 255, 255) if a > 100 else (0, 0, 0, 0) for r, g, b, a in img.getdata()])
    img.save(OUT + 'mora_biela.png')


def intrusion():
    """Obloha Intrusion: tma, za Argosom aj za druhým široká fialová žiara, pod obzorom čierno ako podlaha."""
    w, h = 512, 256
    img, r = Image.new('RGB', (w, h)), random.Random(5)
    for y in range(h):
        up = (h / 2 - y) / (h / 2)
        for x in range(w):
            a = min(abs(x - w / 2), x, w - x) / (w / 4)
            d = (a * a * 1.1 + ((up - 0.16) * 2.1) ** 2) ** 0.5
            k = max(0, 1 - d / 1.25) ** 1.35 if up > 0 else 0
            k += (r.random() - 0.5) * 0.012
            img.putpixel((x, y), tuple(int(max(0, min(255, b + (c - b) * k))) for b, c in zip((6, 4, 12) if up > 0 else (3, 3, 6), (112, 62, 158))))
    img.save('elite/src/main/resources/assets/realms_elite/textures/environment/intrusion.png')


def red():
    """Hmota Red Moona: tá istá koža, obrys a mora, len fialová je červená."""
    for n in ('tma', 'obrys', 'mora'):
        img = Image.open(OUT + n + '.png').convert('RGBA')
        img.putdata([(max(r, b), min(r, g, b) * 7 // 10, min(r, g, b) * 3 // 4, a) for r, g, b, a in img.getdata()])
        img.save(OUT + n + '_cervena.png')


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
    red()
    silhouette()
    intrusion()
    glow()


main()
