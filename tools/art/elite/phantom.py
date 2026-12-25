"""Prízrak: ikony klamov 32×32, kreslené po bodoch. python3 phantom.py"""
import pathlib
from PIL import Image
OUT = pathlib.Path(__file__).resolve().parents[3] / 'elite/src/main/resources/assets/realms_elite/textures/gui/phantom'
W, S, G, D, K = (243, 241, 247, 255), (194, 189, 206, 255), (110, 105, 121, 255), (46, 42, 55, 255), (16, 14, 20, 255)
F, FH, FD, C, R, Y, B = (217, 112, 44, 255), (240, 148, 74, 255), (160, 78, 30, 255), (242, 230, 210, 255), (176, 48, 58, 255), (232, 184, 58, 255), (127, 138, 160, 255)
class I:
    def __init__(s): s.im = Image.new('RGBA', (32, 32)); s.q = s.im.load()
    def b(s, x0, y0, x1, y1, c):
        for x in range(max(0, x0), min(31, x1) + 1):
            for y in range(max(0, y0), min(31, y1) + 1): s.q[x, y] = c
    def mask(s, x, y, w, h, c=W, d=S, eye=K):
        """Tvár: rovný vrch, zúžená brada, dva šikmé otvory pre oči."""
        for j in range(h):
            cut = 1 if j == 0 else max(0, (j - h * 2 // 3) * w // (h * 1)) 
            s.b(x + cut, y + j, x + w - 1 - cut, y + j, c); s.b(x + w - 1 - cut - max(1, w // 7), y + j, x + w - 1 - cut, y + j, d)
        e, t = max(2, w * 3 // 11), y + h * 2 // 5
        s.b(x + w // 6, t, x + w // 6 + e - 1, t + max(1, h // 9), eye); s.b(x + w - w // 6 - e, t, x + w - 1 - w // 6, t + max(1, h // 9), eye)
        s.b(x + w // 2 - 1, y + h * 3 // 4, x + w // 2, y + h * 3 // 4, eye)
    def man(s, x, y, c, d, h=20):
        s.b(x + 1, y, x + 5, y + 4, c); s.b(x + 5, y, x + 5, y + 4, d); s.b(x, y + 6, x + 6, y + 12, c); s.b(x + 5, y + 6, x + 6, y + 12, d); s.b(x + 1, y + 13, x + 2, y + h - 1, c); s.b(x + 4, y + 13, x + 5, y + h - 1, d)
    def save(s, n):
        o = s.im.copy(); p = o.load()
        for x in range(32):
            for y in range(32):
                if s.q[x, y][3] == 0 and any(0 <= x + a < 32 and 0 <= y + b < 32 and s.q[x + a, y + b][3] for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))): p[x, y] = (8, 7, 10, 255)
        OUT.mkdir(parents=True, exist_ok=True); o.save(OUT / f'{n}.png')
i = I(); i.mask(6, 3, 20, 26); i.save('face')
i = I(); i.b(5, 4, 9, 12, F); i.b(22, 4, 26, 12, F); i.b(6, 6, 7, 9, FD); i.b(24, 6, 25, 9, FD)
for j in range(18):
    c = max(0, j - 8); i.b(5 + c, 9 + j, 26 - c, 9 + j, F if j > 2 else FH)
i.b(12, 20, 19, 25, C); i.b(14, 21, 17, 23, K); i.b(8, 14, 12, 16, K); i.b(19, 14, 23, 16, K); i.save('steal')
i = I(); i.man(2, 5, G, D); i.man(23, 5, G, D); i.man(12, 7, W, S, 22); i.save('decoys')
i = I()
for r in range(5):
    y = 3 + r * 5
    for k in range(-1, 4):
        x = k * 9 + (r % 2) * 4 + 2; i.b(max(2, x), y, min(29, x + 7), y + 3, (S, G, S, G)[(k + r) % 4] if (k * 3 + r) % 5 else W)
for x, y in ((14, 8), (17, 8), (14, 13), (17, 13), (15, 18), (14, 23), (17, 23)): i.b(x - 1, y, x + 2, y + 4, (0, 0, 0, 0))
i.save('wall')
i = I()
for x, y in ((3, 3), (12, 1), (21, 3)): i.b(x + 7, y, x + 7, y + 22, G); i.b(x + 6, y, x + 8, y + 3, W)
for x, y in ((1, 9), (10, 7), (19, 9)): i.man(x, y, B, G, 20); i.b(x + 1, y, x + 5, y + 1, S); i.b(x + 2, y + 6, x + 4, y + 12, R)
i.save('army')
i = I(); i.b(3, 20, 28, 25, D); i.b(3, 20, 28, 21, G); i.b(3, 16, 8, 21, W); i.b(8, 16, 8, 21, S); i.b(5, 18, 5, 18, K); i.b(9, 18, 20, 23, S); i.b(21, 19, 28, 20, G); i.b(21, 22, 28, 23, G)
for x, y, s in ((12, 12, 3), (17, 8, 4), (12, 3, 4), (20, 2, 3), (23, 11, 2)): i.b(x, y, x + s, y + s, S if s > 3 else G)
i.save('death')
i = I(); i.b(7, 1, 24, 30, S); i.b(8, 2, 24, 2, W); i.b(9, 3, 22, 28, D); i.b(24, 2, 24, 30, G); i.mask(11, 8, 10, 14)
for k in range(5): i.b(10 + k, 8 - k, 11 + k, 8 - k, G)
i.save('hall')
