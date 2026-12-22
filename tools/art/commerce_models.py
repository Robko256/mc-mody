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
          ([25.4, 18, 14], [31, 18.6, 18.4], plain(PARCH, WHITE, PARCH_DARK)), ([26, 18.6, 15], [30, 18.8, 15.5], plain([INK])), ([26, 18.6, 16.4], [29, 18.8, 16.9], plain([INK]))]
    return c


def gate():
    """Drevená brána s kamennými pätkami, štítom na meno, pruhovanou strieškou a lampášmi."""
    def stripes(face, f):
        for x in range(f.w):
            for y in range(f.h): f.put(x, y, RED[(x + y) % 3] if x // 4 % 2 == 0 else CANVAS[(x * 3 + y) % 3])
    c = []
    for x in (0, 40):
        c += [([x, 0, 19], [x + 8, 4, 29], lambda face, f: stone(f)), ([x + 1, 4, 20], [x + 7, 34, 28], W()), ([x + .4, 9, 19.4], [x + 7.6, 10.4, 28.6], B), ([x + .4, 27, 19.4], [x + 7.6, 28.4, 28.6], B)]
    # Vzpery do oblúka.
    for i in range(4): c += [([7 + i * 2, 27 + i * 2, 22], [9.4 + i * 2, 30 + i * 2, 26], W()), ([38.6 - i * 2, 27 + i * 2, 22], [41 - i * 2, 30 + i * 2, 26], W())]
    c += [([0, 34, 20], [48, 43, 28], W(False)), ([5, 34.6, 19], [43, 42.4, 20], plain(WALNUT, BRASS[1], BRASS_DARK)), ([5, 34.6, 28], [43, 42.4, 29], plain(WALNUT, BRASS[1], BRASS_DARK))]
    # Strieška v troch stupňoch so zúbkami.
    c += [([0, 43, 14], [48, 44.6, 34], stripes), ([0, 44.6, 17], [48, 46.2, 31], stripes), ([0, 46.2, 20], [48, 47.8, 28], stripes)]
    for i in range(12): c.append(([i * 4 + .3, 41.4, 14], [i * 4 + 3.7, 43, 14.6], plain(RED if i % 2 == 0 else CANVAS)))
    for x in (2, 42):  # lampáše
        c += [([x + 1.4, 30, 14.6], [x + 2.6, 30.8, 20], I), ([x + 1.6, 28.6, 15.4], [x + 2.4, 30, 16.2], I), ([x, 23, 13.8], [x + 4, 28, 17.8], plain([(255, 214, 120), (255, 232, 160)], IRON_DARK, IRON_DARK)), ([x - .4, 28, 13.4], [x + 4.4, 28.8, 18.2], I), ([x - .4, 22.2, 13.4], [x + 4.4, 23, 18.2], I)]
    # Debničky pri pätkách.
    c += [([.6, 0, 11], [7.4, 5, 18], crate), ([1.4, 5, 12], [3.6, 7, 14.2], plain([(196, 60, 46)], (226, 100, 80))), ([4, 5, 13], [6.2, 7, 15.2], plain([(206, 150, 50)], (236, 190, 90))), ([2.6, 5, 15], [4.8, 7, 17.2], plain(LEAF)),
          ([40.6, 0, 11.4], [47, 6.4, 18], plain([(196, 168, 118), (184, 156, 106)], (218, 192, 142), (140, 114, 72))), ([42, 6.4, 13], [45.6, 7.6, 16.6], plain([(222, 190, 96), (208, 172, 80)]))]
    return c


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


if __name__ == "__main__":
    emit("shop_counter", move(counter(), sz=.7), 256)
    emit("market_gate", gate(), 256)
    emit("contract_table", move(deal(), sz=.62), 256)
    for n, part, parts, scale, lift in (("shop_counter", 1, 3, .32, -1), ("market_gate", 4, 9, .31, 0), ("contract_table", 1, 3, .32, -1)):
        states(n, parts, lambda p, s: n if p == part else None)
        item(n, n, scale, lift)
    NEW = {"shop_counter": (["SGS", "PXP", "PPP"], {"S": "#minecraft:wooden_slabs", "G": "minecraft:gold_ingot", "X": "minecraft:chest", "P": "#minecraft:planks"}),
           "market_gate": (["WRW", "SLS", "C C"], {"W": "minecraft:white_wool", "R": "minecraft:red_wool", "S": "#minecraft:logs", "L": "minecraft:lantern", "C": "minecraft:cobblestone"}),
           "contract_table": (["FIB", "PPP", "S S"], {"F": "minecraft:feather", "I": "minecraft:ink_sac", "B": "minecraft:paper", "P": "#minecraft:planks", "S": "minecraft:stick"})}
    for n, (pattern, key) in NEW.items():
        data(f"realms_economy/recipe/{n}.json", {"type": "minecraft:crafting_shaped", "category": "misc", "key": key, "pattern": pattern, "result": {"id": f"realms_economy:{n}"}})
        data(f"realms_economy/loot_table/blocks/{n}.json", {"type": "minecraft:block", "pools": [{"bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}], "entries": [{"type": "minecraft:item", "name": f"realms_economy:{n}"}], "rolls": 1.0}], "random_sequence": f"realms_economy:blocks/{n}"})
    t = json.loads(axe.read_text())
    t["values"] += [f"realms_economy:{n}" for n in NEW if f"realms_economy:{n}" not in t["values"]]
    axe.write_text(json.dumps(t, indent=2) + "\n")
