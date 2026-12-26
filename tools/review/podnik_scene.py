"""Scéna snímok podniku (REVIEW_SCENE=podnik, docs/economy/59): pekáreň v dome, druhý pult na ulici a prázdne pulty pre hotel a kliniku."""
import sys
from pathlib import Path

from scene_kit import *

room(0, -6, 10, "white_terracotta", "spruce_planks"); panel("shop_counter", 5, 0, -2)
for sy in (1, 2): fill(1, sy, -5, 9, sy, -5, "spruce_trapdoor[half=bottom,facing=south]")
goods = ("bread", "cookie", "cake", "pumpkin_pie", "bread", "bread", "cookie", "cake", "bread")
for i, it in enumerate(goods): item(it, 1.5 + i, 1.5, -4.6, .55); item(goods[(i * 4 + 1) % 9], 1.5 + i, 2.5, -4.6, .55)
view("ludia", "Zákazníci chodia a platia hneď", 9.0, 2.6, 3.4, 142, 10)
for i, x in enumerate((30, 50, 70)):
    room(x - 5, -6, 10, "white_terracotta", "spruce_planks"); panel("shop_counter", x, 0, -2)
Path(sys.argv[1]).write_text("\n".join(L), encoding="utf-8")
