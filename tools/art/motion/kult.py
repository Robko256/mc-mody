"""Pohyby ľudí kultu pre GeckoLib. Spustenie: python3 tools/art/motion/kult.py (po tools/art/religion/mesh.py)

Uhly v stupňoch sú odchýlka od postoja v koncepte. x + = predklon, voľne visiaca vec ide dozadu; pre ruku je teda − dopredu a hore. z: ľavá ruka − od tela, pravá +.
Kto drží jednu vec oboma rukami, tomu sa hýbu len ramená a obe rovnako, inak by sa ruky od veci odlepili. Kosti sú v mesh.py.
"""
import json, pathlib
from tvory import write, sin, cos, bump, ramp

ROOT = pathlib.Path(__file__).parents[3]
OUT = ROOT / 'religion/src/main/resources/assets/realms_religion/geckolib/animations/entity/cult'
RANKS = ('pope', 'archcardinal', 'cardinal', 'bishop', 'priest', 'fanatic', 'believer')
KNEEL = 7.4  # o koľko bodov klesne telo, keď sú kolená na zemi


def add(*poses):
    out = {}
    for p in poses:
        for k, v in p.items(): out[k] = tuple(a + b for a, b in zip(out.get(k, (0, 0, 0)), v))
    return out


def arms(me, k=1.0, up=0, fore=0, out=0, side=None):
    """Zdvihne ruky: up dopredu, fore lakeť, out od tela. Obe na jednej veci -> len ramená; palica ostáva stáť."""
    if me['both']: return {'arm_l': (-up * k * .45, 0, 0), 'arm_r': (-up * k * .45, 0, 0)}
    pose = {}
    for s in side or 'lr':
        if s in me['staff']: continue
        z = -1 if s == 'l' else 1
        pose['arm_' + s] = (-up * k, 0, z * out * k); pose['fore_' + s] = (-fore * k, 0, 0); pose['hand_' + s] = ((up + fore) * k * .55, 0, 0)  # čo drží, sa nepreváži
    return pose


def breath(u, me):
    b = sin(u * 2)
    pose = {'body': (.7 * b, 1.2 * sin(u), 0), 'head': (-.7 * b + 1.5 * sin(u + .2), 2.5 * sin(u + .4), 0), 'robe': (-1.2 * b + 1.2 * sin(u + .1), 0, 1.2 * sin(u)), 'hem': (0, 0, 0),
            'cape': (1.2 + 1.2 * sin(u * 2 - .15), 0, .8 * sin(u - .1)), 'train': (2 + 2.5 * sin(u * 2 - .3), 0, 1.5 * sin(u - .2)), 'back': (0, 1.5 * sin(u - .1), 0)}
    if me['both']: return add(pose, {'arm_l': (1.4 * b, 0, 0), 'arm_r': (1.4 * b, 0, 0)})
    for s in 'lr':
        z = -1 if s == 'l' else 1
        if s not in me['staff']: pose['arm_' + s] = (1.4 * b, 0, z * (1 + b)); pose['fore_' + s] = (-1.5 * sin(u * 2 - .1), 0, 0); pose['hand_' + s] = (1.5 * sin(u * 2 - .2), 0, 1.5 * sin(u))
    return pose


def thump(me, u, a, b):
    """Zdvihne palicu a udrie ňou o zem."""
    up = ramp(u, a, b) * (1 - ramp(u, b, b + .035)); pose = {}
    for s in me['staff']: pose['arm_' + s] = (-7 * up, 0, 0); pose['hand_' + s + '@p'] = (0, 3.4 * up, 0)
    hit = bump(u, b + .02, b + .12)
    return add(pose, {'body': (2.5 * hit, 0, 0), 'head': (3 * hit, 0, 0), 'robe': (-4 * hit, 0, 0), 'cape': (5 * hit, 0, 0), 'train': (7 * bump(u, b + .05, b + .2), 0, 0)})


def gesture(rank, me):
    free = [s for s in 'lr' if s not in me['staff']]; hand = 'r' if 'r' in free else 'l'; z = 1 if hand == 'r' else -1
    def f(u):
        on = ramp(u, .04, .2) * (1 - ramp(u, .8, .97)); base = breath(u, me)
        if rank == 'pope':  # požehnanie: rozpaží, zdvihne tvár a rukou opíše kríž
            wide = arms(me, on, 26, 14, 24, free); cross = {} if me['both'] else {'arm_' + hand: (-16 * bump(u, .34, .52) + 12 * bump(u, .44, .6), 0, z * (14 * bump(u, .56, .68) - 14 * bump(u, .64, .78))), 'hand_' + hand: (-8 * on, 0, 0)}
            return add(base, wide, cross, thump(me, u, .04, .16) if me['staff'] else {}, {'head': (-10 * on + 14 * bump(u, .4, .75), 0, 0), 'body': (-4 * on + 5 * bump(u, .4, .75), 0, 0), 'cape': (5 * on, 0, 0), 'back': (0, 0, 5 * sin(u * 2) * on)})
        if rank == 'archcardinal':  # dvakrát udrie palicou a prejde očami sieň
            return add(base, thump(me, u, .06, .2), thump(me, u, .24, .36), arms(me, on, 34, 34, 8, free), {'head': (-3 * on, 26 * sin((u - .4) / .5) * bump(u, .4, .9), 0), 'body': (0, 8 * sin((u - .42) / .5) * bump(u, .4, .92), 0)})
        if rank == 'cardinal':  # prinesie si svoju vec pred oči a prezerá ju
            return add(base, arms(me, on, 30 if me['both'] else 13, 14, 4, free), {'head': (15 * on + 4 * sin(u * 4) * on, 7 * sin(u * 2) * on, 0), 'body': (3 * on, 0, 0)}, {} if me['both'] else {'hand_' + hand: (0, 24 * sin(u * 2) * on, z * 10 * sin(u * 2) * on)})
        if rank == 'bishop':  # nakloní sa k človeku, zdvihne ruku a pomaly prikývne
            nod = bump(u, .3, .42) + bump(u, .44, .56)
            return add(base, arms(me, on, 40, 32, 10, [hand]), {'body': (7 * on, 0, 3 * on), 'head': (4 * on + 10 * nod, 0, 6 * on), 'robe': (-6 * on, 0, -2 * on)}, {} if me['both'] else {'hand_' + hand: (-14 * on, 0, z * 16 * sin(u * 5) * on)}, thump(me, u, .6, .7) if me['staff'] else {})
        if rank == 'priest':  # hojdá kadidlom, alebo číta z knihy a dvíha ju k nebu
            if me['both']: up = bump(u, .5, .95); return add(base, arms(me, 1, 30 * on + 46 * up, 0, 0), {'head': (16 * on * (1 - up) - 14 * up, 9 * sin(u * 5) * on * (1 - up), 0), 'body': (4 * on - 8 * up, 0, 0), 'cape': (4 * up, 0, 0)})
            swing = sin(u * 6) * on
            return add(base, arms(me, on, 26, 10, 6, free), {'fore_' + hand: (-20 * swing, 0, 0), 'hand_' + hand: (30 * sin(u * 6 - .12) * on, 0, 0), 'body': (0, 9 * sin(u * 3) * on, 2 * swing), 'robe': (3 * swing, 0, 0), 'head': (8 * on, -9 * sin(u * 3) * on, 0)})
        if rank == 'fanatic':  # stráž: zdvihne svetlo a obzrie sa na obe strany
            look = 44 * (bump(u, .16, .5) - bump(u, .46, .84))
            return add(base, arms(me, on, 28, 16, 6, free), {'head': (3 * on, look * .75, 0), 'body': (5 * on, look * .3, 0), 'robe': (-4 * on, look * -.15, 0), 'cape': (0, -look * .1, 0)}, {'hand_' + s: (5 * on, 0, 0) for s in me['staff']})
        # veriaci: ruky k perám, skloní hlavu a dvakrát sa pohne v modlitbe
        rock = bump(u, .28, .5) + bump(u, .52, .74)
        return add(base, arms(me, on, 30, 30, -6), {'head': (20 * on + 6 * rock, 0, 0), 'body': (5 * on + 7 * rock, 0, 0), 'robe': (-5 * on - 7 * rock, 0, 0)})
    return f


def walk(me):
    def f(u):
        s, pose = sin(u), {}
        pose = {'root@p': (.35 * s, .55 * abs(cos(u)) - .3, 0), 'root': (0, 0, 1.6 * s), 'body': (3, 4 * s, 0), 'head': (-2, -4 * s, -1.6 * s), 'robe': (3 + 5 * cos(u * 2), 9 * s, 3 * sin(u - .12)), 'hem': (3 + 4 * cos(u * 2 - .15), 0, 2 * sin(u - .2)),
                'cape': (9 + 3 * cos(u * 2 - .1), 0, 3 * sin(u - .15)), 'train': (10 + 6 * cos(u * 2 - .25), 0, 5 * sin(u - .25)), 'back': (2 * cos(u * 2), 0, -2 * s),
                'leg_l': (-24 * s, 0, 0), 'leg_r': (24 * s, 0, 0), 'shin_l': (30 * max(0, cos(u)), 0, 0), 'shin_r': (30 * max(0, -cos(u)), 0, 0)}
        if me['both']: k = 2.2 * cos(u * 2); return add(pose, {'arm_l': (k, 0, 0), 'arm_r': (k, 0, 0)})
        for q, z in (('l', 1), ('r', -1)):
            if q in me['staff']: up = max(0, sin(u + (.25 if q == 'l' else .75))); pose['arm_' + q] = (-7 * up, 0, 0); pose['hand_' + q + '@p'] = (0, 2 * up, 0)
            else: pose['arm_' + q] = (15 * z * s, 0, -z * 2); pose['fore_' + q] = (-6 - 6 * max(0, -z * s), 0, 0); pose['hand_' + q] = (-7 * z * sin(u - .12), 0, 0)
        return pose
    return f


def upright(me, lean):
    """Telo sa nakloní, palica opretá o zem ostane zvislá."""
    return {'arm_' + s: (-lean, 0, 0) for s in me['staff']} if not me['both'] else {}


def kneel(rank, me):
    def f(u):
        b = sin(u); slow = {'body': (b, 0, 0), 'head': (1.5 * sin(u - .1), 0, 0), 'cape': (sin(u - .15), 0, 0)}
        if rank == 'pope':  # hlava kultu nekľačí, hlboko sa skloní
            return add(slow, {'body': (17, 0, 0), 'robe': (-15, 0, 0), 'head': (20, 0, 0), 'cape': (-9, 0, 0)}, arms(me, 1, 18, 34, -8), upright(me, 17))
        return add(slow, {'root@p': (0, -KNEEL, 0), 'body': (9, 0, 0), 'robe': (-13, 0, 0), 'hem': (84, 0, 0), 'head': (24, 0, 0), 'cape': (-2, 0, 0), 'train': (74, 0, 0), 'leg_l': (-6, 0, 0), 'leg_r': (-6, 0, 0), 'shin_l': (92, 0, 0), 'shin_r': (92, 0, 0)}, arms(me, 1, 20, 44, -8), upright(me, 9))
    return f


def bow(me):
    def f(u):
        b = sin(u)
        return add({'body': (25 + b, 0, 0), 'robe': (-25, 0, 0), 'head': (15 + b, 0, 0), 'cape': (-14, 0, 0), 'leg_l': (0, 0, 0)}, arms(me, 1, 8, 58, -10, [s for s in 'r' if s not in me['staff']] or None), upright(me, 25))
    return f


def birth(me):
    """Z kŕdľa sa poskladá skrčený, zakrúti sa, rozpaží a dosadne do svojho postoja."""
    def f(u):
        low, wide, spin = 1 - ramp(u, .35, .7), bump(u, .4, .98), 1 - ramp(u, .1, .8)
        return add({'root': (0, 420 * spin, 0), 'root@p': (0, 5 * bump(u, .3, .85), 0), 'body': (34 * low - 12 * wide, 0, 0), 'head': (30 * low - 18 * wide, 0, 0), 'robe': (-30 * low + 6 * wide, 0, 0), 'hem': (18 * low, 0, 0), 'cape': (26 * bump(u, .2, .95), 0, 0), 'train': (24 * bump(u, .3, 1), 0, 0)}, arms(me, wide, 60, 10, 50, 'lr'))
    return f


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for n, me in json.loads((ROOT / 'tools/art/religion/people.json').read_text()).items():
        rank = n.split('_')[-1]
        moves = {'stoj': write(8, lambda u: breath(u, me), 32, True), 'gesto': write(6, gesture(rank, me), 60, False), 'chod': write(1.3, walk(me), 16, True),
                 'klak': write(5, kneel(rank, me), 20, True), 'uklon': write(4, bow(me), 16, True), 'zrod': write(5, birth(me), 50, False)}
        (OUT / f'{n}.animation.json').write_text(json.dumps({'format_version': '1.8.0', 'animations': moves}, separators=(',', ':'), sort_keys=True) + '\n')
        print(n, RANKS.index(rank), me)


if __name__ == '__main__': main()
