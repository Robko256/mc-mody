"""Náhľad Java block modelu bez GPU (izometria, texel po texeli). Len osovo zarovnané kocky bez rotácie.

Použitie: python3 -I tools/art/preview_model.py <model.json> <textura.png> <vystup.png>
Slúži na rýchlu vizuálnu kontrolu v cloude a v PR; finálny vzhľad overuje zakladateľ v hre.
"""
import json
import math
import sys

from PIL import Image, ImageDraw

model = json.load(open(sys.argv[1]))
tex = Image.open(sys.argv[2]).convert("RGBA")
tw, th = model.get("texture_size", [16, 16])
sx, sy = tex.width / 16 * (16 / tw) * (tw / 16), tex.height / 16 * (16 / th) * (th / 16)
uscale = tex.width / 16  # UV 0..16 -> pixely textúry

S = 24  # pixelov na jednotku modelu
yaw, pitch = math.radians(-35), math.radians(-30)  # pohľad spredu (sever) zľava zhora


def proj(p):
    x, y, z = p[0] - 8, p[1] - 8, p[2] - 8
    x1 = x * math.cos(yaw) - z * math.sin(yaw)
    z1 = x * math.sin(yaw) + z * math.cos(yaw)
    y1 = y * math.cos(pitch) - z1 * math.sin(pitch)
    d = y * math.sin(pitch) + z1 * math.cos(pitch)
    return (256 + x1 * S, 256 - y1 * S, d)


SHADE = {"up": 1.0, "north": 0.8, "south": 0.8, "east": 0.6, "west": 0.6, "down": 0.5}
quads = []
for el in model["elements"]:
    (x0, y0, z0), (x1, y1, z1) = el["from"], el["to"]
    for face, f in el["faces"].items():
        u0, v0, u1, v1 = [c * uscale for c in f["uv"]]
        # rohy plochy: (počiatok, smer u, smer v) – u doprava, v dole pri pohľade na plochu
        if face == "north":
            o, du, dv = (x1, y1, z0), (x0 - x1, 0, 0), (0, y0 - y1, 0)
        elif face == "south":
            o, du, dv = (x0, y1, z1), (x1 - x0, 0, 0), (0, y0 - y1, 0)
        elif face == "west":
            o, du, dv = (x0, y1, z0), (0, 0, z1 - z0), (0, y0 - y1, 0)
        elif face == "east":
            o, du, dv = (x1, y1, z1), (0, 0, z0 - z1), (0, y0 - y1, 0)
        elif face == "up":
            o, du, dv = (x0, y1, z0), (x1 - x0, 0, 0), (0, 0, z1 - z0)
        else:
            o, du, dv = (x0, y0, z1), (x1 - x0, 0, 0), (0, 0, z0 - z1)
        nu, nv = max(1, round(abs(u1 - u0))), max(1, round(abs(v1 - v0)))
        for i in range(nu):
            for j in range(nv):
                c = tex.getpixel((int(min(u0, u1) + i), int(min(v0, v1) + j)))
                if c[3] == 0:
                    continue
                pts = []
                for a, b in ((i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1)):
                    p = [o[k] + du[k] * a / nu + dv[k] * b / nv for k in range(3)]
                    pts.append(proj(p))
                depth = sum(p[2] for p in pts) / 4
                col = tuple(int(ch * SHADE[face]) for ch in c[:3]) + (255,)
                quads.append((depth, [(p[0], p[1]) for p in pts], col))

img = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
dr = ImageDraw.Draw(img)
for depth, pts, col in sorted(quads, key=lambda q: -q[0]):
    dr.polygon(pts, fill=col, outline=col)
img = img.crop(img.getbbox())
img.save(sys.argv[3])
print("ok", img.size, len(quads), "texelov")
