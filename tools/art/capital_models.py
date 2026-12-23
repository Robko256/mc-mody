"""Modely, stavy, recepty a ikony míľnika 5: presýpacie hodiny, váhy, mýtna závora, pečať na dverách a úradný stôl.

Tvary a farby sú zo schváleného konceptu (docs/economy/32). Čo sa v hre mení (piesok, rameno váh), sú voľné modely, ktoré kreslí
CapitalRenderer. Spustenie: python3 tools/art/capital_models.py"""
from power_models import *

GLASS_EDGE = plain([(190, 224, 232, 90), (206, 234, 240, 90)])
SAND = plain([(250, 226, 160), (255, 236, 180), (240, 212, 140)])
TEAL, RED_WAX = [(34, 88, 92), (40, 98, 102)], (142, 38, 42)
SLAB = plain(MARBLE, WHITE, (160, 156, 148))
FELT = plain(GREEN, GREEN_HI, GREEN_DARK)

def coins(x, y, z, n, r=1.6): return [([x - r, y + i * .8, z - r], [x + r, y + i * .8 + .7, z + r], GOLD) for i in range(n)]


# ---------------------------------------------------------------- presýpacie hodiny
def hourglass():
    c = [([8, 0, 8], [40, 3, 40], SLAB), ([10, 3, 10], [38, 6, 38], W(False)), ([10, 42, 10], [38, 45, 38], W(False)), ([14, 45, 14], [34, 47, 34], B)]
    for x in (12, 34):
        for z in (12, 34): c += [([x, 6, z], [x + 2, 42, z + 2], W()), ([x - .6, 23, z - .6], [x + 2.6, 25.4, z + 2.6], B)]
    return c
def glass():
    prof = [(6, 10), (9, 10), (12, 9.6), (15, 8), (18, 5.4), (21, 2.6), (24, 1.6), (25.5, 2.6), (28, 5.4), (31, 8), (34, 9.6), (37, 10), (40, 10)]
    return [([24 - r, y0, 24 - r], [24 + r, y1, 24 + r], GLASS_EDGE) for (y0, r), (y1, _) in zip(prof, prof[1:])]
def sand(stage):
    """0 = na začiatku je všetko hore, 6 = dosypané; stupeň 3 je koncept."""
    low = [(6.2, 9), (8, 8), (10, 6.5), (12, 5), (14, 3), (16, 2)]; high = [(25.5, 2), (28, 4.8), (31, 7.4), (32.6, 8.2), (34.2, 9), (35.8, 9.3)]
    k = min(6, stage + 2) if stage else 1; n = max(0, 6 - stage); c = []
    grow = 1 if stage >= 3 else .55 + stage * .15
    for y, r in low[:k]: c.append(([24 - r * grow, y, 24 - r * grow], [24 + r * grow, y + 2, 24 + r * grow], SAND))
    if 0 < stage < 6: c.append(([23.5, 8, 23.5], [24.5, 26, 24.5], SAND))
    for y, r in high[:n]: c.append(([24 - r, y, 24 - r], [24 + r, y + (2.6 if y < 30 else 1.6), 24 + r], SAND))
    return c


# ---------------------------------------------------------------- váhy
def scales(): return [([12, 0, 16], [36, 3, 32], SLAB), ([17, 3, 19], [31, 6, 29], B), ([22.5, 6, 22.5], [25.5, 40, 25.5], B), ([21, 36, 21], [27, 41, 27], GOLD), ([23, 41, 23], [25, 45, 25], GOLD)]
def pan(cx, y, top):
    out = [([cx - 7, y, 17], [cx + 7, y + 1.2, 31], B), ([cx - 7.6, y + 1.2, 16.4], [cx + 7.6, y + 2, 17.4], GOLD), ([cx - 7.6, y + 1.2, 30.6], [cx + 7.6, y + 2, 31.6], GOLD),
           ([cx - 7.6, y + 1.2, 17], [cx - 6.6, y + 2, 31], GOLD), ([cx + 6.6, y + 1.2, 17], [cx + 7.6, y + 2, 31], GOLD)]
    n = max(3, int((top - y) / 2))
    for k in range(n):
        t = k / n; yy = y + (top - y) * t; s = 7 * (1 - t)
        for sx in (-1, 1):
            for sz in (-1, 1): out.append(([cx + sx * s - .3, yy, 24 + sz * s - .3], [cx + sx * s + .3, yy + (top - y) / n, 24 + sz * s + .3], I))
    return out
def arm(tilt):
    """Rameno s miskami; tilt 0–3, 3 je koncept. Drahšia strana (mince) je vždy vpravo a nižšie."""
    k = tilt / 3; c = []
    for i in range(18):
        x = 5 + i * 2.1; y = 38.8 - (i - 8.5) * .42 * k
        c.append(([x, y, 23], [x + 2.2, y + 1.6, 25], B))
    ly, ry = 18.5 + 5.5 * k, 18.5 - 5.5 * k
    c += pan(7.7, ly, 38.5 + 3.5 * k) + pan(40.3, ry, 38.5 - 3.5 * k)
    c += coins(37, ry + 1.4, 21, 7) + coins(41, ry + 1.4, 21, 10) + coins(44, ry + 1.4, 26, 6) + coins(39, ry + 1.4, 27, 9)
    for cx, y, col in ((7.7, ly - 3.5, TEAL), (40.3, ry - 3.5, COPPER)): c.append(([cx - 4, y, 16.6], [cx + 4, y + 4, 17.2], plain(col, BRASS_HI, BRASS[0])))
    return c
def pile(base):
    hi, lo = tuple(min(255, v + 28) for v in base), tuple(int(v * .66) for v in base); m = plain([base, tuple(int(v * .93) for v in base)], hi, lo)
    # Spodok kôpky je v strede modelu.
    return [([x + 16.3, y - 1.4, z], [x + 20.7, y + 1.2, z + 8], m) for x, y, z in ((3, 25.4, 19), (8.4, 25.4, 19), (5.6, 28, 21))]
PILES = {"metal": (214, 214, 218), "gold": (246, 208, 86), "wood": (150, 112, 66), "stone": (134, 134, 134), "food": (206, 158, 66), "wool": (236, 234, 226), "leather": (172, 96, 54), "coal": (48, 46, 50), "gem": (92, 214, 198), "clay": (166, 92, 74)}


# ---------------------------------------------------------------- mýtna závora, pečať, úradný stôl
def toll():
    rw = striped([(186, 44, 40), (176, 40, 36)], [WHITE, (236, 230, 216)], 5); stone_block = plain(STONE, STONE_HI, STONE_DARK); slot = plain([IRON_DARK], IRON_HI, IRON_DARK)
    return [([36, 0, 18], [46, 4, 30], stone_block), ([37, 4, 19], [45, 26, 29], W()), ([36, 26, 18], [46, 28, 30], B), ([38, 14, 18], [44, 21, 19], slot), ([39, 18, 17.6], [43, 18.8, 18], plain([BLACK[0]])),
            ([38.6, 15, 17.8], [43.4, 15.8, 18.1], GOLD), ([38, 28, 21], [44, 34, 27], plain([(255, 214, 120), (255, 232, 160)], IRON_DARK, IRON_DARK)), ([37, 34, 20], [45, 36, 28], I),
            ([1, 18, 22.5], [37, 21, 25.5], rw), ([1, 0, 22], [4, 18, 26], W()), ([12, 21, 22], [28, 34, 23.4], plain([NAVY[0], NAVY[1]], BRASS_HI, BRASS[0]))]
def seal():
    tape = plain([(236, 226, 200), (228, 216, 186)]); c = []
    for i in range(16):
        c += [([8 + i * 2, 6 + i * 2.2, 23], [12 + i * 2, 9 + i * 2.2, 23.6], tape), ([36 - i * 2, 6 + i * 2.2, 22.6], [40 - i * 2, 9 + i * 2.2, 23.2], tape)]
    wax = plain([RED_WAX, (160, 48, 50)])
    for r, z in ((6, 21.6), (4.4, 21)): c += [([24 - r, 24 - r * .6, z], [24 + r, 24 + r * .6, z + 1], wax), ([24 - r * .6, 24 - r, z], [24 + r * .6, 24 + r, z + 1], wax)]
    c.append(([22, 22, 20.5], [26, 26, 21], plain([(104, 24, 28)], (190, 80, 78), (80, 16, 20))))
    # Páska visí na zadnej hrane bloku, teda hneď pred dverami, a kríž je v polovici ich výšky.
    return [([a[0], a[1] + 5, a[2] + 14], [b[0], b[1] + 5, b[2] + 14], p) for a, b, p in c]
def desk():
    lamp = plain(GREEN, GREEN_HI, GREEN_DARK); page = plain(PAPER, WHITE, PARCH_DARK)
    c = [([3, 0, 13], [45, 2, 35], W(False)), ([4, 2, 14], [17, 15, 34], W()), ([31, 2, 14], [44, 15, 34], W()), ([17, 4, 30], [31, 15, 32], W()), ([2, 15, 12], [46, 17, 36], W(False)), ([5, 17, 15], [43, 17.4, 33], FELT)]
    for x in (5.5, 32.5):
        for y in (3, 7, 11): c += [([x, y, 13.4], [x + 10, y + 3.4, 14.2], W(False)), ([x + 4, y + 1.2, 12.8], [x + 6, y + 2, 13.5], GOLD)]
    c += [([15, 17.4, 18], [24, 18.4, 29], page), ([24, 17.4, 18], [33, 18.4, 29], page), ([14.4, 17.2, 17.4], [33.6, 17.7, 29.6], plain(RED, RED_HI, RED[2])), ([23.7, 17.6, 18], [24.3, 18.8, 29], plain([RED[2]]))]
    for i in range(4): c += [([16, 18.4, 19.6 + i * 2.2], [22.4 - i, 18.55, 20.2 + i * 2.2], plain([INK])), ([25.6, 18.4, 19.6 + i * 2.2], [31.6 - i % 2 * 2, 18.55, 20.2 + i * 2.2], plain([INK if i < 3 else RED[1]]))]
    # lampa, pečiatka, zapečatené spisy
    c += [([37, 17.4, 26], [42, 18.4, 31], B), ([39, 18.4, 28], [40, 25, 29], B), ([35.4, 25, 25], [43.6, 28.4, 32], lamp), ([36.4, 24.4, 26], [42.6, 25, 31], plain([(255, 236, 170)]))]
    c += [([36, 17.4, 17], [39, 18.6, 20], plain([RED_WAX])), ([37, 18.6, 18], [38, 21, 19], W()), ([36.6, 21, 17.6], [38.4, 22.6, 19.4], GOLD)]
    for i in range(4): c.append(([6 + i % 2 * .7, 17.4 + i * 1.1, 19], [13 + i % 2 * .7, 18.4 + i * 1.1, 29], plain(PARCH if i % 2 else PAPER, WHITE, PARCH_DARK)))
    c += [([9, 21.8, 23], [11.4, 22.3, 25.4], plain([RED_WAX, (160, 48, 50)]))]
    # štít s menom firmy
    c += [([6, 17, 33], [8, 41, 35], W()), ([40, 17, 33], [42, 41, 35], W()), ([4, 31, 32.4], [44, 40, 35.6], plain(NAVY, BRASS_HI, BRASS[0])), ([3, 40, 32], [45, 42, 36], W(False)), ([21, 42, 33], [27, 44.4, 35], GOLD)]
    return c


ICONS5 = {"bond": ["................", ".oooooooooooooo.", ".oggggggggggggo.", ".ogppppppppppgo.", ".ogpkkkkkkkkpgo.", ".ogppppppppppgo.", ".ogpiiippggppgo.", ".ogpppppgGGgpgo.", ".ogpiiippggppgo.", ".ogppppppppppgo.", ".oggggggggggggo.", ".oppoppoppoppoo.", ".oppoppoppoppoo.", ".oooooooooooooo.", "................", "................"]}


if __name__ == "__main__":
    # názov: kocky, mierka z konceptu, šírka a výška v blokoch, čo ukázať v ruke, mierka a posun v inventári
    BLOCKS = {"fund_hourglass": (hourglass(), 1.2, 3, 4, hourglass() + sand(3) + glass(), .3, -4), "fund_scales": (scales(), 1.55, 5, 5, scales() + arm(3), .3, -4),
              "toll_gate": (toll(), 1.0, 3, 3, toll(), .3, -3), "office_desk": (desk(), 1.0, 3, 3, desk(), .3, -4)}
    for n, (cubes, s, cols, rows, show, scale, lift) in BLOCKS.items():
        out = build(n, cubes, s, cols, rows, s); emit(n, show, 256)
        states(n, cols * rows, lambda p, _: out.get(p)); item(n, n, scale, lift)
        data(f"realms_economy/loot_table/blocks/{n}.json", {"type": "minecraft:block", "pools": [{"bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}], "entries": [{"type": "minecraft:item", "name": f"realms_economy:{n}"}], "rolls": 1.0}], "random_sequence": f"realms_economy:blocks/{n}"})
        print(n, len(out))
    loose("hourglass_glass", glass(), 128)
    for i in range(7): loose(f"hourglass_sand_{i}", sand(i), 128)
    for i in range(4): loose(f"scales_arm_{i}", arm(i), 256)
    for n, col in PILES.items(): loose(f"scales_pile_{n}", pile(col))
    # Pečať nie je predmet: vešia a sníma ju exekútor.
    out = build("bailiff_seal", seal(), .55, 1, 1, .55)
    write("blockstates/bailiff_seal.json", {"variants": {f"facing={d}": {"model": f"realms_economy:block/{out[0]}", **({"y": y} if y else {})} for d, y in TURN.items()}})
    ICONS.clear(); ICONS.update(ICONS5); icons()
    NEW = {"fund_hourglass": (["PGP", "GSG", "PGP"], {"P": "#minecraft:planks", "G": "minecraft:glass", "S": "minecraft:sand"}),
           "fund_scales": (["IGI", "CGC", " Q "], {"I": "minecraft:iron_ingot", "C": "minecraft:copper_ingot", "G": "minecraft:gold_ingot", "Q": "minecraft:smooth_quartz"}),
           "toll_gate": (["L  ", "SRS", "P C"], {"L": "minecraft:lantern", "S": "minecraft:stick", "R": "minecraft:red_dye", "P": "#minecraft:logs", "C": "minecraft:cobblestone"}),
           "office_desk": (["WLB", "PPP", "P P"], {"W": "minecraft:green_wool", "L": "minecraft:lantern", "B": "minecraft:book", "P": "#minecraft:planks"})}
    for n, (pattern, key) in NEW.items():
        data(f"realms_economy/recipe/{n}.json", {"type": "minecraft:crafting_shaped", "category": "misc", "key": key, "pattern": pattern, "result": {"id": f"realms_economy:{n}"}})
    t = json.loads(axe.read_text())
    t["values"] += [f"realms_economy:{n}" for n in NEW if f"realms_economy:{n}" not in t["values"]]
    axe.write_text(json.dumps(t, indent=2) + "\n")
