"""Pohyby štyroch tvorov Vládcu svorky pre GeckoLib. Spustenie: python3 tools/art/motion/tvory.py

Kosti sú v tools/art/elite/vox/beast.mjs (kostra). Uhly v stupňoch: x + = nos dole a noha dozadu, y + = doprava, z + = ľavé krídlo von a dole.
Kosť s 'p' na konci mena je posun v bodoch modelu (y hore). Stoj má osem sekúnd a v ňom drobný zvyk druhu, aby tvory nestáli rovnako.
"""
import json, math, pathlib

LEGS = ('fl', 'fr', 'bl', 'br')
OUT = pathlib.Path(__file__).parents[3] / 'elite/src/main/resources/assets/realms_elite/geckolib/animations/entity'


def sin(u): return math.sin(u * math.tau)
def cos(u): return math.cos(u * math.tau)
def bump(u, a, b):
    """Hladký kopec 0..1..0 medzi a a b."""
    return math.sin((u - a) / (b - a) * math.pi) ** 2 if a < u < b else 0.0
def ramp(u, a, b):
    x = min(1, max(0, (u - a) / (b - a)))
    return x * x * (3 - 2 * x)


def write(length, f, steps, loop):
    bones = {}
    for i in range(steps + 1):
        for k, v in f(i / steps).items():
            bone, kind = (k[:-2], 'position') if k.endswith('@p') else (k, 'rotation')
            bones.setdefault(bone, {}).setdefault(kind, []).append([round(x, 2) for x in v])
    out = {}
    for bone, kinds in bones.items():
        for kind, vs in kinds.items():
            if all(v == vs[0] for v in vs): keys = {'0.0': {'vector': vs[0]}}
            else:
                # Kľúč, ktorý leží na priamke medzi susedmi, netreba.
                keep = [i for i in range(len(vs)) if i in (0, len(vs) - 1) or any(abs(vs[i][a] * 2 - vs[i - 1][a] - vs[i + 1][a]) > 0.05 for a in range(3))]
                keys = {('%.3f' % (length * i / steps) if i else '0.0'): {'vector': vs[i], 'easing': 'linear'} for i in keep}
            out.setdefault(bone, {})[kind] = keys
    return {'loop': loop, 'animation_length': length, 'bones': out}


def legs(u, swing, bend, phase, lift=0):
    pose = {}
    for n in LEGS:
        p = u + phase[n]
        pose['leg_' + n] = (-swing * sin(p) - lift * max(0, cos(p)), 0, 0)
        pose['shin_' + n] = (bend * max(0, cos(p)) ** 1.3, 0, 0)
    return pose


TROT = {'fl': 0, 'br': .06, 'fr': .5, 'bl': .56}
AMBLE = {'fl': 0, 'br': .25, 'fr': .5, 'bl': .75}
GALLOP = {'fl': 0, 'fr': .1, 'bl': .45, 'br': .55}


def pahrebnik():
    def idle(u):
        b, sniff = sin(u * 2), bump(u, .55, .8)
        jerk = sin(u * 16) * bump(u, .6, .78)
        return {'body': (0, 0, 0), 'body@p': (0, .18 * b - .1, 0), 'head': (2 * b + 24 * sniff + 3 * jerk, 9 * sin(u) * (1 - sniff), 0), 'jaw': (3 + 3 * b, 0, 0),
                'ear_l': (0, 0, -3 * b - 26 * bump(u, .2, .25) - 20 * bump(u, .27, .31)), 'ear_r': (-14 * sniff, 0, 3 * b + 22 * bump(u, .42, .47)),
                'tail': (5 * b, 14 * sin(u * 3), 0), 'tail_tip': (6 * sin(u * 2 - .12), 18 * sin(u * 3 - .13), 0)}
    def walk(u):
        return {**legs(u, 30, 42, TROT), 'body': (1.5 * sin(u * 2), 2 * sin(u), 2 * sin(u)), 'body@p': (0, .5 * cos(u * 2), 0), 'head': (3 * sin(u * 2 + .2), -2 * sin(u), 0), 'jaw': (5, 0, 0),
                'tail': (-6 + 5 * sin(u * 2 - .15), 12 * sin(u - .1), 0), 'tail_tip': (-4 + 6 * sin(u * 2 - .3), 16 * sin(u - .25), 0), 'ear_l': (-6, 0, 0), 'ear_r': (-6, 0, 0)}
    def run(u):
        return {**legs(u, 48, 62, GALLOP), 'body': (9 * sin(u + .1), 0, 0), 'body@p': (0, 1.4 * cos(u + .1), 0), 'head': (-8 * sin(u + .1) + 6, 0, 0), 'jaw': (14 + 5 * sin(u), 0, 0),
                'tail': (24 + 10 * sin(u - .15), 0, 0), 'tail_tip': (14 + 14 * sin(u - .3), 0, 0), 'ear_l': (-34, 0, -8), 'ear_r': (-34, 0, 8)}
    def attack(u):
        w, h = bump(u, 0, .42), ramp(u, .2, .4) - ramp(u, .55, 1)
        return {'body': (-9 * w + 8 * h, 0, 0), 'body@p': (0, .8 * w, 1.5 * w - 4 * h), 'head': (-20 * w + 16 * h, 0, 14 * h * sin(u * 2.5)), 'jaw': (44 * w + 34 * bump(u, .1, .55), 0, 0),
                'ear_l': (-30 * h, 0, 0), 'ear_r': (-30 * h, 0, 0), 'tail': (26 * h, 0, 0)}
    return idle, walk, run, attack, None, dict(front=34, head=30, sway=8)


def balvanec():
    def idle(u):
        b, yawn = sin(u * 1), ramp(u, .55, .66) - ramp(u, .8, .9)
        return {'body': (0, 0, 0), 'body@p': (0, .3 * b, 0), 'head': (3 * b - 20 * yawn, 7 * sin(u * 1) * (1 - yawn), 5 * yawn * sin(u * 5)), 'jaw': (3 + 36 * yawn, 0, 0),
                'plate_0': (1.5 * b + 5 * yawn, 0, 0), 'plate_1': (1.5 * sin(u - .05) + 4 * yawn, 0, 0), 'plate_2': (1.5 * sin(u - .1) + 3 * yawn, 0, 0),
                'ear_l': (0, 0, -4 * b - 24 * bump(u, .3, .34)), 'ear_r': (0, 0, 4 * b + 24 * bump(u, .36, .4))}
    def walk(u):
        return {**legs(u, 24, 28, AMBLE), 'body': (1.5 * sin(u * 2), 0, 4.5 * sin(u + .1)), 'body@p': (.8 * sin(u + .1), .7 * cos(u * 2), 0), 'head': (4 * sin(u * 2 + .2), 3 * sin(u), -4 * sin(u + .1)), 'jaw': (3, 0, 0),
                'plate_0': (0, 0, 2.5 * sin(u - .02)), 'plate_1': (0, 0, 3 * sin(u - .08)), 'plate_2': (0, 0, 3.5 * sin(u - .14)), 'ear_l': (0, 0, -5 * sin(u * 2)), 'ear_r': (0, 0, 5 * sin(u * 2))}
    def run(u):
        return {**legs(u, 40, 46, GALLOP), 'body': (8 * sin(u + .1), 0, 0), 'body@p': (0, 2 * cos(u + .1), 0), 'head': (-6 * sin(u + .1) + 10, 0, 0), 'jaw': (12 + 6 * sin(u), 0, 0),
                **{'plate_%d' % i: (5 * sin(u - .08 * i), 0, 0) for i in range(3)}, 'ear_l': (-25, 0, 0), 'ear_r': (-25, 0, 0)}
    def attack(u):
        up, hit = ramp(u, 0, .38) - ramp(u, .4, .56), ramp(u, .42, .56) - ramp(u, .65, 1)
        return {'body': (-22 * up + 9 * hit, 0, 0), 'body@p': (0, 3.5 * up - 1.5 * hit, 0), 'head': (-14 * up + 20 * hit, 0, 0), 'jaw': (38 * up + 12 * hit, 0, 0),
                'leg_fl': (-58 * up - 10 * hit, 0, 0), 'leg_fr': (-52 * up - 10 * hit, 0, 0), 'shin_fl': (42 * up, 0, 0), 'shin_fr': (48 * up, 0, 0),
                **{'plate_%d' % i: (8 * hit * (1 - .2 * i), 0, 0) for i in range(3)}}
    return idle, walk, run, attack, None, dict(front=26, head=26, sway=0)


def perorozec():
    fold = lambda b=0.0: {'wing_l': (14, 0, 24 + b), 'wing_r': (14, 0, -24 - b)}
    def idle(u):
        b, shake, ruffle = sin(u * 2), bump(u, .3, .42), bump(u, .62, .76)
        stamp = bump(u, .86, .91) + bump(u, .92, .97)
        f = fold(2 * b + 16 * ruffle + 5 * ruffle * sin(u * 28))
        return {**f, 'body': (0, 0, 0), 'body@p': (0, .2 * b, 0), 'neck': (2.5 * b + 5 * stamp, 6 * sin(u), 0), 'head': (-2 * b, 5 * sin(u) + 13 * shake * sin(u * 26), 0),
                'ear_l': (0, 0, 10 * b + 20 * bump(u, .5, .54)), 'ear_r': (0, 0, -10 * b - 20 * bump(u, .14, .18)), 'tail': (4 * b - 22 * bump(u, .44, .5), 10 * sin(u * 3), 0),
                'leg_fr': (-26 * stamp, 0, 0), 'shin_fr': (52 * stamp, 0, 0), 'leg_fl': (0, 0, 0), 'shin_fl': (0, 0, 0)}
    def walk(u):
        return {**fold(2 * sin(u * 2)), **legs(u, 27, 44, TROT, 6), 'body': (1.2 * sin(u * 2), 0, 1.5 * sin(u)), 'body@p': (0, .6 * cos(u * 2), 0), 'neck': (5 * sin(u * 2 + .15), 0, 0), 'head': (-4 * sin(u * 2 + .15), 0, 0),
                'tail': (6 * sin(u * 2 - .1), 8 * sin(u), 0), 'ear_l': (0, 0, 6), 'ear_r': (0, 0, -6)}
    def run(u):
        return {'wing_l': (20, 0, 14 + 7 * sin(u)), 'wing_r': (20, 0, -14 - 7 * sin(u)), **legs(u, 46, 66, GALLOP, 6), 'body': (7 * sin(u + .1), 0, 0), 'body@p': (0, 2 * cos(u + .1), 0), 'neck': (16 - 7 * sin(u + .1), 0, 0), 'head': (-10, 0, 0),
                'tail': (24 + 10 * sin(u - .15), 0, 0), 'ear_l': (-30, 0, 14), 'ear_r': (-30, 0, -14)}
    def attack(u):
        up, hit = ramp(u, 0, .35), ramp(u, .32, .5) - ramp(u, .6, 1)
        up *= 1 - ramp(u, .35, .5)
        return {'body': (-6 * up + 6 * hit, 0, 0), 'body@p': (0, 0, 1.5 * up - 4 * hit), 'neck': (-16 * up + 40 * hit, 0, 0), 'head': (12 * up + 34 * hit, 0, 0), 'wing_l': (14, 0, 24 + 34 * (up + hit)), 'wing_r': (14, 0, -24 - 34 * (up + hit)),
                'ear_l': (-30, 0, 10), 'ear_r': (-30, 0, -10)}
    def fly(u):
        # Úder dolu je rýchlejší než zdvih, telo na ňom stúpne.
        v = u + .07 * sin(u)
        beat = cos(v)
        return {'wing_l': (6 + 10 * sin(v), 0, 62 - 40 * beat), 'wing_r': (6 + 10 * sin(v), 0, -62 + 40 * beat), 'body': (3 + 2 * sin(v), 0, 0), 'body@p': (0, -1.8 * beat, 0), 'neck': (12 + 3 * sin(v), 0, 0), 'head': (-8 - 3 * sin(v), 0, 0),
                'leg_fl': (-48 + 4 * sin(u), 0, 0), 'leg_fr': (-30 - 4 * sin(u), 0, 0), 'shin_fl': (92, 0, 0), 'shin_fr': (76, 0, 0), 'leg_bl': (40 + 5 * sin(u + .2), 0, 0), 'leg_br': (52 - 5 * sin(u + .2), 0, 0), 'shin_bl': (18, 0, 0), 'shin_br': (26, 0, 0),
                'tail': (24 + 8 * sin(v - .2), 0, 0), 'ear_l': (-20, 0, 8), 'ear_r': (-20, 0, -8)}
    return idle, walk, run, attack, fly, dict(front=46, head=36, sway=5)


def sepotka():
    def idle(u):
        b, listen = sin(u * 3), ramp(u, .4, .45) - ramp(u, .62, .68)
        flick = bump(u, .12, .15) + bump(u, .17, .2)
        return {'body': (0, 0, 0), 'body@p': (0, .12 * b, 0), 'head': (2 * b - 6 * listen, 10 * sin(u) * (1 - listen), 20 * listen), 'ear_l': (0, 24 * listen, 6 * b + 24 * flick - 10 * listen), 'ear_r': (0, 14 * listen, -6 * b - 20 * bump(u, .3, .33)),
                'tail': (4 * b, 20 * sin(u * 3), 0), 'tail_tip': (6 * sin(u * 3 - .15), 26 * sin(u * 3 - .14), 0),
                'wing_l': (16, 0, 26 + 2 * b + 14 * bump(u, .78, .9) * (1 + sin(u * 36))), 'wing_r': (16, 0, -26 - 2 * b - 14 * bump(u, .78, .9) * (1 + sin(u * 36)))}
    def walk(u):
        return {**legs(u, 32, 0, TROT), 'body': (2 * sin(u * 2), 0, 2 * sin(u)), 'body@p': (0, .5 * cos(u * 2), 0), 'head': (3 * sin(u * 2 + .2), 0, 0), 'tail': (4 * sin(u * 2 - .15), 16 * sin(u - .1), 0), 'tail_tip': (6 * sin(u * 2 - .3), 20 * sin(u - .25), 0),
                'ear_l': (-8 + 6 * sin(u * 2), 0, 0), 'ear_r': (-8 + 6 * sin(u * 2), 0, 0), 'wing_l': (16, 0, 24), 'wing_r': (16, 0, -24)}
    def run(u):
        return {**legs(u, 50, 0, GALLOP), 'body': (12 * sin(u + .1), 0, 0), 'body@p': (0, 1.3 * cos(u + .1), 0), 'head': (-8 * sin(u + .1), 0, 0), 'tail': (18 + 12 * sin(u - .15), 0, 0), 'tail_tip': (12 + 16 * sin(u - .3), 0, 0),
                'ear_l': (-38, 0, 12), 'ear_r': (-38, 0, -12), 'wing_l': (24, 0, 14 + 10 * sin(u)), 'wing_r': (24, 0, -14 - 10 * sin(u))}
    def attack(u):
        w, h = bump(u, 0, .45), ramp(u, .2, .42) - ramp(u, .55, 1)
        return {'body': (-14 * w + 10 * h, 0, 0), 'body@p': (0, 1.2 * w, 1 * w - 3 * h), 'head': (-14 * w + 18 * h, 0, 0), 'ear_l': (-40 * h, 0, 0), 'ear_r': (-40 * h, 0, 0)}
    def fly(u):
        v = u + .06 * sin(u)
        beat = cos(v)
        return {'wing_l': (8 + 12 * sin(v), 0, 66 - 44 * beat), 'wing_r': (8 + 12 * sin(v), 0, -66 + 44 * beat), 'body': (-6 + 3 * sin(v), 0, 0), 'body@p': (0, -.9 * beat, 0), 'head': (6 - 3 * sin(v), 0, 0),
                'leg_fl': (34 + 6 * sin(u), 0, 0), 'leg_fr': (28 - 6 * sin(u), 0, 0), 'leg_bl': (46 - 6 * sin(u), 0, 0), 'leg_br': (40 + 6 * sin(u), 0, 0),
                'tail': (-4 + 8 * sin(v - .15), 0, 0), 'tail_tip': (-6 + 12 * sin(v - .3), 0, 0), 'ear_l': (-18 + 8 * sin(v - .2), 0, 6), 'ear_r': (-18 + 8 * sin(v - .2), 0, -6)}
    return idle, walk, run, attack, fly, dict(front=0, head=34, sway=16)


def carry(f, hips, front, back):
    """Nohy visia na tele: keď sa telo dvihne alebo nakloní, pohne sa s ním aj bedro. front/back = koľko z toho (0 = laba drží na zemi)."""
    def g(u):
        pose = f(u)
        tilt, (x, y, z) = math.radians(pose.get('body', (0, 0, 0))[0]), pose.get('body@p', (0, 0, 0))
        for n, at in hips.items():
            k = front if n[4] == 'f' else back
            if k: pose[n + '@p'] = (x * k, (y - at * math.sin(tilt)) * k, z * k)
        return pose
    return g


def bow(front, head, sway, low):
    """Poklona pred Alfou: predok klesne na zohnuté nohy, hlava k zemi, chvost pomaly vlaje."""
    def f(u):
        b = sin(u)
        pose = {'body': (12 + .6 * b, 0, 0), 'body@p': (0, -low + .2 * b, 0), 'head': (head + 2 * b, 0, 0), 'tail': (-6, sway * b, 0), 'ear_l': (-24, 0, 0), 'ear_r': (-24, 0, 0)}
        for s in 'lr':
            pose['leg_f' + s] = (-front, 0, 0) if front else (-52, 0, 0)
            pose['shin_f' + s] = (front * 2.1, 0, 0)
        return pose
    return f


if __name__ == '__main__':
    OUT.mkdir(parents=True, exist_ok=True)
    speed = {'pahrebnik': (.7, .5, .55, 2.2), 'balvanec': (1.4, .8, .8, 1), 'perorozec': (1, .6, .6, 2.4), 'sepotka': (.5, .4, .45, .8)}
    for fn in (pahrebnik, balvanec, perorozec, sepotka):
        n = fn.__name__
        idle, walk, run, attack, fly, b = fn()
        bones = json.loads((OUT.parents[1] / f'models/entity/{n}.geo.json').read_text())['minecraft:geometry'][0]['bones']
        hips = {b['name']: -b['pivot'][2] for b in bones if b['name'].startswith('leg_') and '_g' not in b['name']}
        walk, run, attack, fly = carry(walk, hips, .7, .7), carry(run, hips, 1, 1), carry(attack, hips, 1, .3), fly and carry(fly, hips, 1, 1)
        w, r, hit, low = speed[n]
        anims = {'stoj': write(8, idle, 160, True), 'chod': write(w, walk, 16, True), 'beh': write(r, run, 16, True), 'utok': write(hit, attack, 16, False), 'poklona': write(3, bow(low=low, **b), 12, True)}
        if fly: anims['let'] = write(.8 if n == 'perorozec' else .32, fly, 16, True)
        if n == 'perorozec': anims['poklona']['bones'].update(neck={'rotation': {'0.0': {'vector': [42, 0, 0]}}}, wing_l={'rotation': {'0.0': {'vector': [8, 0, 62]}}}, wing_r={'rotation': {'0.0': {'vector': [8, 0, -62]}}})
        if n == 'sepotka': anims['poklona']['bones'].update(wing_l={'rotation': {'0.0': {'vector': [8, 0, 70]}}}, wing_r={'rotation': {'0.0': {'vector': [8, 0, -70]}}})
        # Spoločné pohyby (poklona, nohy) píšu aj kosti, ktoré druh nemá: Balvanec nemá chvost, Šepotka kolená.
        have = {b['name'] for b in bones}
        for a in anims.values(): a['bones'] = {k: v for k, v in a['bones'].items() if k in have}
        (OUT / f'{n}.animation.json').write_text(json.dumps({'format_version': '1.8.0', 'animations': anims}, separators=(',', ':'), sort_keys=True) + '\n')
        print(n, sorted(anims))
