"""Cenová tabuľa na ulicu (1×2 bloky): tmavá doska v orechovom ráme na dvoch nohách s mosadzným kovaním. Text a tovar kreslí hra.

Spustenie: python3 tools/art/price_board.py"""
from commerce_models import *

NIGHT = [(34, 36, 42), (36, 38, 44), (32, 34, 40)]


def board():
    c = []
    for x in (16.6, 29.4):
        c += [([x, 0, 22.8], [x + 2, 30, 25.2], W()), ([x - .3, 0, 19.5], [x + 2.3, 1.6, 28.5], W(False)), ([x, 1.6, 21], [x + 2, 3, 27], W(False)), ([x - .2, 30, 22.6], [x + 2.2, 31, 25.4], B)]
    c += [([18.6, 3.6, 23], [29.4, 28, 25], plain(NIGHT)), ([18.6, 2.4, 22.7], [29.4, 4, 25.3], W(False)), ([18.6, 28, 22.5], [29.4, 30, 25.5], W(False)),
          ([18.6, 24.2, 22.9], [29.4, 24.5, 25.1], B)]
    return c


if __name__ == "__main__":
    n = "price_board"
    emit(n, board(), 128, (16, 0, 16))
    states(n, 2, lambda p, s: n if p == 0 else None)
    item(n, n, .5, -4)
    data(f"realms_economy/recipe/{n}.json", {"type": "minecraft:crafting_shaped", "category": "misc", "key": {"P": "#minecraft:planks", "C": "minecraft:black_concrete", "S": "minecraft:stick"}, "pattern": ["PCP", "PCP", "S S"], "result": {"id": f"realms_economy:{n}"}})
    data(f"realms_economy/loot_table/blocks/{n}.json", {"type": "minecraft:block", "pools": [{"bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}], "entries": [{"type": "minecraft:item", "name": f"realms_economy:{n}"}], "rolls": 1.0}], "random_sequence": f"realms_economy:blocks/{n}"})
    t = json.loads(axe.read_text())
    if f"realms_economy:{n}" not in t["values"]: t["values"].append(f"realms_economy:{n}")
    axe.write_text(json.dumps(t, indent=2) + "\n")
