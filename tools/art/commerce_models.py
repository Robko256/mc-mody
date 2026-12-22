"""Modely, stavy a recepty blokov míľnika 3: pult predajne, brána trhoviska, zmluvný stôl.

Rovnaké pravidlá ako finance_models.py (priestor 48×48×48 px, predok = sever). Spustenie: python3 tools/art/commerce_models.py"""
from finance_models import *


def counter():
    """Pult s debničkami na tovar (tovar kreslí hra podľa skladu), váhou, vrecom a tabuľou na meno."""
    c = [([1, 0, 14], [47, 3, 34], W(False)), ([2, 3, 15], [46, 15, 33], W()), ([0, 15, 12], [48, 18, 36], W(False)), ([0, 15, 11.4], [48, 16.2, 12], B)]
    for i in range(4): x = 3 + i * 11; c.append(([x, 5, 14.4], [x + 9, 13.6, 15], lambda face, f: raised_panel(f, 0, 0, f.w, f.h)))
    c += [([5, 6, 12.6], [43, 13, 14.4], plain(WALNUT, WALNUT_HI, WALNUT_DARK)), ([4, 13, 12.4], [44, 13.8, 14.4], B), ([4, 5.2, 12.4], [44, 6, 14.4], B)]
    # Štyri priehradky: každá pre jeden tovar.
    for i in range(4):
        x = 1.6 + i * 5.45
        c += [([x, 18, 14], [x + 5.2, 18.6, 29], oak), ([x, 18.6, 14], [x + .6, 20.8, 29], W(False)), ([x + 4.6, 18.6, 14], [x + 5.2, 20.8, 29], W(False)),
              ([x + .6, 18.6, 14], [x + 4.6, 19.8, 14.8], W(False)), ([x + .6, 18.6, 28.2], [x + 4.6, 21.6, 29], W(False))]
    c += [([33, 18, 17], [45, 24, 29], plain(BRASS, BRASS_HI, BRASS_DARK)), ([35, 24, 22], [43, 30, 28], plain(BRASS, BRASS_HI, BRASS_DARK)), ([36, 25.4, 21.6], [42, 28.6, 22], plain([CREAM[1]], INK, INK)), ([34, 18.6, 15], [44, 21, 17], W(False))]
    c += [([35 + i * 2.6, 22, 15.6], [36.6 + i * 2.6, 23.4, 17], plain([WHITE])) for i in range(4)]
    c += [([25, 18, 20], [31, 26, 27], plain([(196, 168, 118), (184, 156, 106)], (218, 192, 142), (140, 114, 72))), ([26, 26, 21.4], [30, 27.4, 25.6], plain([(160, 130, 84)])),
          ([23.8, 18, 12.4], [32.6, 26, 13.4], plain(SLATE, (150, 110, 60), (110, 76, 40))), ([26, 18, 13.4], [30.4, 19, 17], W(False))]
    return c


# Brána má 7×5 blokov: súradnice x 0–112, y 0–80, z 0–48. Kusy sú rozdelené tak, aby každý ležal v dosahu svojej nosnej časti.
SLATE = [(38, 46, 52), (42, 51, 57), (35, 42, 48)]
FLAGS = [RED, CANVAS, [(58, 104, 160), (66, 114, 172)], [(214, 168, 56), (224, 180, 70)], [(70, 128, 72), (80, 140, 80)]]
def gate():
    """Vysoká brána ako v schválenom návrhu: kamenné pätky, hrubé stĺpy, trám s menom, strieška, lampáše a vlajočky."""
    out = {}
    def post(m):
        X = lambda a, b: [a, b] if m > 0 else [112 - b, 112 - a]
        def q(x0, y0, z0, x1, y1, z1, p): a = X(x0, x1); return ([a[0], y0, z0], [a[1], y1, z1], p)
        S = lambda face, f: stone(f)
        low = [q(2, 0, 16, 16, 3, 32, S), q(3, 3, 17, 15, 12, 31, S), q(2.4, 12, 16.4, 15.6, 14, 31.6, S), q(4, 14, 18, 14, 44, 30, W()), q(3.5, 22, 17.5, 14.5, 23.6, 30.5, B)]
        # Debničky s tovarom pri pätke, z vonkajšej strany nízko, aby sa dalo prejsť.
        low += [q(1, 0, 6, 9, 6, 14.6, crate), q(9.6, 0, 7.4, 16.6, 5, 14.6, plain([(196, 168, 118), (184, 156, 106)], (218, 192, 142), (140, 114, 72)))]
        low += [q(1.8 + (k % 3) * 2.3, 6, 7 + k // 3 * 3.4, 3.8 + (k % 3) * 2.3, 8, 9.4 + k // 3 * 3.4, plain([[(196, 60, 46)], [(206, 150, 50)], LEAF][k % 3])) for k in range(6)]
        high = [q(4, 44, 18, 14, 58, 30, W()), q(3.5, 48, 17.5, 14.5, 49.6, 30.5, B)]
        high += [q(14 + k * 2.6, 46 + k * 3, 21, 17 + k * 2.6, 50 + k * 3, 27, W()) for k in range(4)]
        # Lampáš na konzole.
        high += [q(8.4, 45, 12, 9.6, 46, 18, I), q(8.6, 43, 12.4, 9.4, 45, 13.2, I), q(7, 37, 10.8, 11, 42, 14.8, plain([(255, 214, 120), (255, 232, 160)], IRON_DARK, IRON_DARK)), q(6.6, 42, 10.4, 11.4, 43, 15.2, I), q(6.6, 36, 10.4, 11.4, 37, 15.2, I)]
        return low, high
    (a, b), (c, d) = post(1), post(-1)
    out["market_gate_0"], out["market_gate_1"], out["market_gate_2"], out["market_gate_3"] = (a, 7), (b, 21), (c, 13), (d, 27)
    for n, (x0, x1, part) in enumerate(((0, 37, 22), (37, 75, 24), (75, 112, 26))):
        k = [([x0, 58, 18], [x1, 74, 30], W(False)), ([x0, 57, 17], [x1, 58.6, 31], W(False)), ([x0, 74, 14], [x1, 76, 34], W(False)), ([x0, 76, 17], [x1, 78, 31], W(False)), ([x0, 78, 20], [x1, 79.6, 28], W(False))]
        lo, hi = max(x0, 14), min(x1, 98)
        for z0, z1 in ((17, 18), (30, 31)):
            k += [([lo, 60, z0], [hi, 72.6, z1], plain(WALNUT)), ([lo, 59.4, z0 - .2], [hi, 60.4, z1 + .2], B), ([lo, 72.2, z0 - .2], [hi, 73.2, z1 + .2], B)]
        if n != 1: e = 14 if n == 0 else 97; k += [([e, 59.4, 16.8], [e + 1, 73.2, 31.2], B)]
        # Vlajočky na šnúre: v strede visia nižšie.
        for i in range(12):
            x = 17 + i * 6.6
            if not x0 <= x < x1: continue
            y = 56 - 4 * math.sin(math.pi * (x - 14) / 84); p = plain(FLAGS[i % 5])
            k += [([x - .4, y, 23.7], [min(x + 6.6, 98), y + .5, 24.3], plain([(120, 96, 66)])), ([x + .6, y - 2, 23.8], [x + 5, y, 24.2], p), ([x + 1.4, y - 4, 23.8], [x + 4.2, y - 2, 24.2], p), ([x + 2.2, y - 5.4, 23.8], [x + 3.4, y - 4, 24.2], p)]
        out[f"market_gate_{n + 4}"] = (k, part)
    return out


def deal():
    """Stôl so zeleným súknom, listinou s dvoma pečaťami, mincami a debničkou; dva brká a kalamáre."""
    c = [([4, 0, 13], [8, 13, 17], W()), ([40, 0, 13], [44, 13, 17], W()), ([4, 0, 35], [8, 13, 39], W()), ([40, 0, 35], [44, 13, 39], W()), ([5, 4, 24], [43, 6, 28], W(False)), ([1, 13, 11], [47, 16, 41], W(False)), ([.6, 14, 10.6], [47.4, 15, 41.4], B),
         ([3, 16, 13], [45, 16.5, 39], plain([(46, 92, 62), (50, 100, 68), (42, 84, 56)], (74, 128, 92), (30, 62, 42)))]
    def deed(face, f):
        f.noise(PARCH); f.bevel(0, 0, f.w, f.h, WHITE, PARCH_DARK)
        if face == "up":
            f.rect(3, 2, f.w - 3, 4, INK)
            for y in range(6, f.h - 6, 2): f.rect(2, y, f.w - 2 - y % 4, y + 1, (140, 124, 98))
    c += [([15, 16.5, 15], [33, 17.1, 37], deed), ([17, 17.1, 31], [21.4, 18.1, 36], plain([(150, 38, 40), (160, 46, 46)], (206, 92, 86), (96, 22, 26))), ([26.6, 17.1, 31], [31, 18.1, 36], plain([NAVY[1]], NAVY_HI, NAVY[2]))]
    for x, z, n in ((6, 18, 9), (9.6, 21, 6), (6, 24, 11), (10, 17, 4)):
        c.append(([x, 16.5, z], [x + 3, 16.5 + n * .7, z + 3.6], plain([GOLD_COIN[1], GOLD_COIN[0]], (255, 236, 150), BRASS_DARK)))
    c += [([35, 16.5, 15], [43, 21.4, 25], crate), ([36, 21.4, 16.4], [38.6, 23, 19.4], plain([(214, 214, 218)], WHITE, (140, 140, 148))), ([39.4, 21.4, 18], [42, 23, 21], plain([(214, 214, 218)], WHITE, (140, 140, 148))), ([37, 21.4, 20.6], [39.6, 23, 23.6], plain([(196, 196, 202)], WHITE, (140, 140, 148)))]
    for x in (12, 34.6): c += [([x, 16.5, 32], [x + 2.4, 19, 36], plain([(38, 34, 40), (30, 26, 32)], (80, 76, 82))), ([x + .8, 19, 33.4], [x + 1.6, 26.4, 34.6], plain([WHITE]))]
    return c


# ---------------------------------------------------------------- udalosti na trhu: veci pred stánkami, kreslí ich hra len počas udalosti
def boxes(full):
    c = []
    for x, z in ((3, 20), (18, 24)):
        c += [([x, 0, z], [x + 13, 1.4, z + 13], oak), ([x, 1.4, z], [x + 1.2, 8, z + 13], oak), ([x + 11.8, 1.4, z], [x + 13, 8, z + 13], oak), ([x, 1.4, z], [x + 13, 7, z + 1.2], oak), ([x, 1.4, z + 11.8], [x + 13, 8, z + 13], oak)]
        if full: c.append(([x + 1.2, 1.4, z + 1.2], [x + 11.8, 6.4, z + 11.8], plain([(222, 190, 96), (208, 172, 80), (196, 158, 70)])))
    return c
def post_sign(cols): return [([37, 0, 24], [39, 28, 26], W()), ([30, 16, 22.6], [48, 28, 24], plain(cols, WALNUT_HI, WALNUT_DARK))]
def scarce():
    c = boxes(False); r = random.Random(2)
    for _ in range(26): x, z = r.uniform(4, 28), r.uniform(12, 36); c.append(([x, .1 if z < 20 else 1.5, z], [x + r.uniform(2, 6), .6 if z < 20 else 2.2, z + .7], plain([(176, 140, 70), (150, 112, 54)])))
    return c + post_sign([(196, 60, 46), (186, 54, 42)])
def plenty(): return boxes(True) + [([5, 0, 11], [13, 8, 18], plain([(196, 168, 118), (184, 156, 106)], (218, 192, 142), (140, 114, 72))), ([7, 8, 12.4], [11, 9.4, 16.6], plain([(160, 130, 84)]))] + post_sign([(56, 112, 62), (50, 104, 56)])
def feast():
    c = [([3, 0, 20], [15, 14, 32], oak), ([2.6, 3, 19.6], [15.4, 4.4, 32.4], I), ([2.6, 10, 19.6], [15.4, 11.4, 32.4], I), ([1, 14, 18], [30, 15.6, 34], plain(CANVAS, WHITE, (186, 172, 140))), ([18, 0, 20], [28, 14, 32], oak),
         ([5, 15.6, 22], [13, 19.4, 30], plain([(244, 238, 226)], WHITE, (216, 150, 150))), ([5, 15.6, 22], [13, 17, 30.1], plain([(176, 108, 62)]))]
    c += [([6 + i * 2.6, 19.4, 23 + i % 2 * 4], [7.6 + i * 2.6, 20.8, 24.6 + i % 2 * 4], plain([(206, 50, 44)])) for i in range(3)]
    for x in (17, 21.4, 25.6): c += [([x, 15.6, 22], [x + 3, 20, 25], plain([(176, 128, 74), (166, 118, 66)], (206, 160, 104), (110, 74, 40))), ([x + .3, 20, 22.3], [x + 2.7, 20.8, 24.7], plain([WHITE])), ([x + 1, 16.8, 21], [x + 2, 19, 22], plain([(110, 74, 40)]))]
    return c + post_sign([NAVY[1], NAVY[0]])
def garland():
    c = [([16, 14, 23.8], [32, 14.5, 24.2], plain([(120, 96, 66)]))]
    for i in range(4): x = 16.2 + i * 4; c += [([x, 12, 23.8], [x + 3.4, 14, 24.2], plain(FLAGS[i])), ([x + .6, 10.4, 23.8], [x + 2.8, 12, 24.2], plain(FLAGS[i])), ([x + 1.2, 9.2, 23.8], [x + 2.2, 10.4, 24.2], plain(FLAGS[i]))]
    return c


if __name__ == "__main__":
    emit("shop_counter", move(counter(), sz=.7), 256, (16, 0, 16))
    G = gate()
    for n, (cubes, part) in G.items(): emit(n, cubes, 256, (part % 7 * 16, part // 7 * 16, 16))
    q = 47 / 112  # zmenšenina celej brány pre inventár
    emit("market_gate", [([a[0] * q, a[1] * q, 24 + (a[2] - 24) * q], [b[0] * q, b[1] * q, 24 + (b[2] - 24) * q], p) for cubes, _ in G.values() for a, b, p in cubes], 256)
    item("market_gate", "market_gate", .31, 0)
    for n, f in (("event_scarce", scarce), ("event_plenty", plenty), ("event_feast", feast), ("event_garland", garland)):
        emit(n, f(), 256, (16, 0, 16)); write(f"items/{n}.json", {"model": {"type": "minecraft:model", "model": f"realms_economy:block/{n}"}})
    emit("contract_table", move(deal(), sz=.62), 256, (16, 0, 16))
    for n, part, parts, scale, lift in (("shop_counter", 1, 3, .32, -4), ("contract_table", 1, 3, .32, -4)):
        states(n, parts, lambda p, s: n if p == part else None)
        item(n, n, scale, lift)
    states("market_gate", 35, lambda p, s: next((n for n, (_, part) in G.items() if part == p), None))
    NEW = {"shop_counter": (["SGS", "PXP", "PPP"], {"S": "#minecraft:wooden_slabs", "G": "minecraft:gold_ingot", "X": "minecraft:chest", "P": "#minecraft:planks"}),
           "market_gate": (["WRW", "SLS", "C C"], {"W": "minecraft:white_wool", "R": "minecraft:red_wool", "S": "#minecraft:logs", "L": "minecraft:lantern", "C": "minecraft:cobblestone"}),
           "contract_table": (["FIB", "PPP", "S S"], {"F": "minecraft:feather", "I": "minecraft:ink_sac", "B": "minecraft:paper", "P": "#minecraft:planks", "S": "minecraft:stick"})}
    for n, (pattern, key) in NEW.items():
        data(f"realms_economy/recipe/{n}.json", {"type": "minecraft:crafting_shaped", "category": "misc", "key": key, "pattern": pattern, "result": {"id": f"realms_economy:{n}"}})
        data(f"realms_economy/loot_table/blocks/{n}.json", {"type": "minecraft:block", "pools": [{"bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}], "entries": [{"type": "minecraft:item", "name": f"realms_economy:{n}"}], "rolls": 1.0}], "random_sequence": f"realms_economy:blocks/{n}"})
    t = json.loads(axe.read_text())
    t["values"] += [f"realms_economy:{n}" for n in NEW if f"realms_economy:{n}" not in t["values"]]
    axe.write_text(json.dumps(t, indent=2) + "\n")
