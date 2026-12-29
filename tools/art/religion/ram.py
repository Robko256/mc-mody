"""python3 ram.py: rám s mäsiarskymi hákmi, v ktorom zradca visí za zápästia tri noci súdu (GeckoLib, kreslí ho CocoonRenderer v mierke .85)."""
import json, pathlib
from PIL import Image
RES = pathlib.Path(__file__).resolve().parents[3] / 'religion/src/main/resources/assets/realms_religion'
W, H = 128, 128
px, state = {}, dict(x=0, y=0, row=0)
bones = [dict(name='root', pivot=[0, 0, 0], cubes=[]), dict(name='pravy', parent='root', pivot=[-13, 46, 0], cubes=[]), dict(name='lavy', parent='root', pivot=[13, 46, 0], cubes=[])]
WOOD, IRON, GOLD, STAIN = '2A2030', '4A4654', 'D4A84A', '5A1024'


def rgb(h): return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def box(bone, at, size, color, rot=None, stain=False):
    base, uv = rgb(color), {}
    for f, (a, b) in dict(north=(0, 1), south=(0, 1), east=(2, 1), west=(2, 1), up=(0, 2), down=(0, 2)).items():
        w, h = max(1, round(size[a])), max(1, round(size[b]))
        if state['x'] + w > W: state.update(x=0, y=state['y'] + state['row'], row=0)
        x, y = state['x'], state['y']
        state['x'] += w; state['row'] = max(state['row'], h)
        for v in range(h):
            for u in range(w):
                k = 1.18 if h > 2 and v == 0 else .76 if h > 2 and v == h - 1 else 1
                if color == WOOD and (u * 3 + v // 5) % 4 == 0: k *= .84
                if f == 'up': k *= 1.1
                c = tuple(min(255, round(q * k)) for q in base)
                # Zaschnutá krv steká z hornej tretiny stĺpa.
                if stain and f in ('north', 'east', 'west') and u == 1 and h * .2 < v < h * (.42 + .1 * len(f) / 5): c = rgb(STAIN)
                px[x + u, y + v] = c + (255,)
        uv[f] = dict(uv=[x, y], uv_size=[w, h])
    c = dict(origin=list(at), size=list(size), uv=uv)
    if rot: c.update(pivot=[o + d / 2 for o, d in zip(at, size)], rotation=list(rot))
    next(b for b in bones if b['name'] == bone)['cubes'].append(c)


for s in (-1, 1):
    x = s * 18
    box('root', (x - 2, 0, -2), (4, 46, 4), WOOD, stain=True)
    box('root', (x - 3, 0, -5), (6, 3, 10), WOOD)
    box('root', (x - 2.4, 36, -2.4), (4.8, 1.4, 4.8), GOLD)
    b = 'pravy' if s < 0 else 'lavy'
    # Hák na priečke, tri články reťaze a obruč na zápästí.
    h = s * 13
    box(b, (h - 1, 44.6, -1), (2, 3, 2), IRON)
    for i in range(4): box(b, (h - .5 if i % 2 else h - 1.1, 42 - i * 2.6, -1.1 if i % 2 else -.5), (1 if i % 2 else 2.2, 3, 2.2 if i % 2 else 1), IRON)
    box(b, (h - 2.6, 31.4, -2.6), (5.2, 2.4, 5.2), IRON, (0, 0, s * -40))
box('root', (-23, 46, -2.4), (46, 4, 4.8), WOOD)
box('root', (-3, 45.4, -3), (6, 5.2, 6), GOLD)
for x in (-7, 7):
    # Prázdne háky vedľa neho.
    box('root', (x - .5, 40, -.5), (1, 6, 1), IRON)
    box('root', (x - .5, 39, -2.5), (1, 1, 3), IRON)
    box('root', (x - .5, 39.6, -3.2), (1, 2.4, 1), IRON)

im = Image.new('RGBA', (W, H))
for at, c in px.items(): im.putpixel(at, c)
im.save(RES / 'textures/entity/cult/rack.png')
Image.new('RGBA', (W, H)).save(RES / 'textures/entity/cult/rack_glowmask.png')
geo = {'format_version': '1.12.0', 'minecraft:geometry': [{'description': {'identifier': 'geometry.rack', 'texture_width': W, 'texture_height': H, 'visible_bounds_width': 5, 'visible_bounds_height': 5, 'visible_bounds_offset': [0, 1.5, 0]}, 'bones': bones}]}
(RES / 'geckolib/models/entity/cult/rack.geo.json').write_text(json.dumps(geo, separators=(',', ':')) + '\n')
sway = lambda s: {f'{t / 4:.2f}': [0, 0, round(s * a, 2)] for t, a in ((0, 0), (2, 1.6), (4, 0), (6, -1.2), (8, 0), (11, 2.2), (12, -1), (16, 0))}
(RES / 'geckolib/animations/entity/cult/rack.animation.json').write_text(json.dumps({'format_version': '1.8.0', 'animations': {'stoj': {'loop': True, 'animation_length': 4, 'bones': {'pravy': {'rotation': sway(1)}, 'lavy': {'rotation': sway(-1)}}}}}) + '\n')
print(sum(len(b['cubes']) for b in bones), 'kvádrov, textúra do riadku', state['y'] + state['row'])
