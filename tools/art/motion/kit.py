"""Zápis animácií postavy -> JSON pre Player Animation Library (rovnaký formát ako Blockbench/Bedrock, dá sa v ňom otvoriť).

Uhly sú v stupňoch a v osiach Minecraftu: ruka x -90 = vodorovne dopredu, -180 = hore; z + = pravá ruka od tela, ľavá k telu.
Kľúč: (čas v sekundách, {časť: (x, y, z)}, [nábeh]). Časti: ra la rl ll (ruky, nohy), h hlava, t trup, b celé telo, bp posun tela (body modelu, y hore).
Časť, ktorá v kľúči chýba, sa medzi susednými kľúčmi plynule dopočíta.
"""
import json, math, os

BONES = {'ra': 'right_arm', 'la': 'left_arm', 'rl': 'right_leg', 'll': 'left_leg', 'h': 'head', 't': 'torso', 'b': 'body'}
MOVES = {'bp': 'body', 'rap': 'right_arm', 'lap': 'left_arm', 'rlp': 'right_leg', 'llp': 'left_leg', 'hp': 'head'}
SMOOTH = 'easeInOutSine'


def anim(keys, loop=False, length=None):
    bones = {}
    for key in keys:
        t, pose, ease = key[0], key[1], key[2] if len(key) > 2 else SMOOTH
        for k, v in pose.items():
            bone, kind = (BONES[k], 'rotation') if k in BONES else (MOVES[k], 'position')
            bones.setdefault(bone, {}).setdefault(kind, {})['%.3f' % t if t else '0.0'] = {'vector': [round(x, 2) for x in v], 'easing': ease}
    return {'loop': loop, 'animation_length': length or keys[-1][0], 'bones': bones}


def wave(length, base, swing, steps=16, offs=None):
    """Slučka: base + swing * sin(fáza + posun); offs = posun fázy častí (0..1), násobok otáčok v swing[k][3] (predvolene 1)."""
    offs, keys = offs or {}, []
    for i in range(steps + 1):
        pose = {}
        for k, b in base.items():
            s = swing.get(k)
            if s is None:
                if i in (0, steps): pose[k] = b
                continue
            n = s[3] if len(s) > 3 else 1
            m = math.sin((i / steps * n + offs.get(k, 0)) * math.tau)
            pose[k] = tuple(b[a] + s[a] * m for a in range(3))
        keys.append((length * i / steps, pose, 'linear'))
    return anim(keys, True, length)


def save(path, anims):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump({'format_version': '1.8.0', 'animations': anims}, f, separators=(',', ':'), sort_keys=True)
        f.write('\n')
    print(path, len(anims))
