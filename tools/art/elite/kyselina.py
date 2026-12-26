"""python3 kyselina.py: kyselina v bruchu Devourera (hladina a prúd, jantárová, pokojná, s bublinami)."""
import json, math, pathlib, random
from PIL import Image
out = pathlib.Path(__file__).parents[3] / 'elite/src/main/resources/assets/realms_elite/textures/block'
TONES = [(184, 112, 18), (194, 121, 21), (204, 131, 25), (216, 146, 33), (240, 188, 78)]


def tone(v): return TONES[0 if v < -0.62 else 1 if v < -0.12 else 2 if v < 0.62 else 3]


def sheet(size, frames, field, bubbles):
    im = Image.new('RGB', (size, size * frames))
    for f in range(frames):
        t = 2 * math.pi * f / frames
        for y in range(size):
            for x in range(size): im.putpixel((x, f * size + y), tone(field(x, y, t)))
        for bx, by, start in bubbles:                      # rastie, praskne, zmizne
            age = (f - start) % frames
            if age > 9: continue
            cells = [(0, 0)] if age < 3 else [(0, 0), (1, 0), (0, 1), (1, 1)] if age < 7 else [(-1, 0), (2, 0), (0, -1), (1, 2)]
            for dx, dy in cells: im.putpixel(((bx + dx) % size, f * size + (by + dy) % size), TONES[4] if age < 7 and (dx, dy) == (0, 0) or age > 6 else TONES[3])
    return im


k = 2 * math.pi / 16
rnd = random.Random(7)
still = sheet(16, 32, lambda x, y, t: 0.55 * math.sin(k * (x + y) + t) + 0.45 * math.sin(k * (2 * x - y) - t) + 0.25 * math.cos(k * 2 * y + t), [(rnd.randrange(16), rnd.randrange(16), rnd.randrange(32)) for _ in range(4)])
flow = sheet(32, 32, lambda x, y, t: 0.6 * math.sin(k * x + 0.8 * math.sin(k * y - 2 * t)) + 0.5 * math.sin(k * (y + x) - 2 * t), [])
for n, im in (('acid_still', still), ('acid_flow', flow)):
    im.save(out / f'{n}.png')
    (out / f'{n}.png.mcmeta').write_text(json.dumps({'animation': {'frametime': 4 if n == 'acid_still' else 3, 'interpolate': n == 'acid_still'}}) + '\n')
