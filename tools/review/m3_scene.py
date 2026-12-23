"""Scéna snímok míľnika 3 (REVIEW_SCENE=m3): predajňa, trhovisko s bránou, zmluvný stôl a udalosti na trhu so skutočnými blokmi modu.

Riadky výstupu: príkaz Minecraftu, „PANEL blok x y z“, „STALL x z farba majiteľ“ alebo „VIEW meno|popis|x|y|z|yaw|pitch“."""
import sys
from pathlib import Path

from scene_kit import *

# predajňa: miestnosť podľa schváleného návrhu a tá istá firma na ulici
room(0, -6, 10, "white_terracotta", "spruce_planks"); panel("shop_counter", 5, 0, -2)
for sy in (1, 2): fill(1, sy, -5, 9, sy, -5, "spruce_trapdoor[half=bottom,facing=south]")
goods = ("bread", "bread", "cookie", "cake", "pumpkin_pie", "bread", "honey_bottle", "wheat", "bread")
for i, it in enumerate(goods): item(it, 1.5 + i, 1.5, -4.6, .55); item(goods[(i * 4 + 1) % 9], 1.5 + i, 2.5, -4.6, .55)
view("shop/inside", "Predajňa: predavač, tovar na pulte podľa skladu a zákazníci, ktorí včera naozaj prišli", 5.5, 2.5, 2.4, 180, 20)
view("shop/counter", "Predavač obsluhuje zákazníkov; koľko ich príde, závisí od včerajška", 2.5, 1.0, -1.0, -98, 24)
view("shop/goods", "Čo vidí zákazník: tovar podľa skladu a tabuľka s cenou", 5.5, .7, -.35, 180, 38)
cottage(24, -5); fill(20, -1, -4, 38, -1, 6, "gravel"); tree_(20, -6); tree_(38, -5, 6); panel("shop_counter", 30, 0, -1)
for px in (28, 32): fill(px, 0, -3, px, 2, -3, "dark_oak_fence")
for px in range(27, 34): b(px, 3, -2, ("red" if px % 2 else "white") + "_wool"); b(px, 3, -3, ("red" if px % 2 else "white") + "_wool")
fill(27, 0, -3, 27, 1, -3, "barrel"); b(33, 0, -3, "barrel[facing=up]"); b(33, 1, -3, "lantern")
view("shop/street", "Druhý pult tej istej firmy na ulici: bližšie k ďalším ľuďom", 26.4, 1.9, 4.2, 222, 14)
# trhovisko hráča
x = 60; fill(x - 8, -1, -9, x + 14, -1, 9, "stone_bricks"); fill(x - 8, -1, -9, x + 14, -1, -9, "polished_andesite")
panel("market_gate", x + 3, 0, 1)
for i, c in enumerate(("green", "yellow", "blue", "red", "green")): stall(x - 1 + i * 2, -4, c, ("me", "Lucka", "me", "Marek", "me")[i])
fill(x - 5, 0, -5, x - 4, 1, -5, "barrel"); fill(x + 10, 0, -5, x + 11, 2, -5, "barrel"); tree_(x - 10, -4); tree_(x + 17, -5, 6)
for a, c, yy, pr in ((.6, -2.2, 190, "farmer"), (3.2, -1.8, 170, "fisherman"), (5.6, -2.3, 185, "leatherworker"), (1.6, 3.4, 0, "mason")): person(x + a, c, yy, pr)
view("place/gate", "Súkromné trhovisko: brána s menom firmy, za ňou stánky hráčov aj mestských firiem", x + 3.5, 2.0, 9.4, 180, 0)
view("place/side", "Brána zboku: pätky s debničkami, lampáše a vlajočky", x - 1.6, 1.4, 6.4, 218, -4)
# zmluvný stôl
x = 100; room(x, -6, 10, "spruce_planks", "dark_oak_planks"); fill(x + 2, 0, -4, x + 8, 0, 0, "green_carpet"); fill(x + 1, 4, -5, x + 9, 4, 3, "air"); fill(x + 1, 0, -5, x + 1, 2, -5, "bookshelf"); fill(x + 9, 0, -5, x + 9, 2, -5, "bookshelf"); b(x + 5, 2, -5, "wall_torch[facing=south]")
fill(x + 4, 0, -2, x + 6, 0, -2, "air"); panel("contract_table", x + 5, 0, -2)
for px, yy, nm, sk in ((x + 2.6, -90, "Šimon", "steve"), (x + 8.4, 90, "Marek", "alex")): L.append(f'summon mannequin {px} {Y} -1.5 {{Rotation:[{yy}f,8f],NoGravity:1b,CustomName:"{nm}",CustomNameVisible:1b,hide_description:1b,profile:{{texture:"minecraft:entity/player/wide/{sk}"}}}}')
view("deal/table", "Zmluvný stôl pre dvoch hráčov", x + 5.5, 2.3, 1.4, 180, 30)
# udalosti na trhu
x = 130; cottage(x - 1, -8); fill(x - 6, -1, -2, x + 14, -1, 8, "coarse_dirt"); tree_(x + 13, -4); tree_(x - 7, -5, 6)
for i, c in enumerate(("yellow", "orange", "red")): stall(x + 1 + i * 2, 0, c, ("Lucka", "Marek", "me")[i])
person(x + 8.2, 2.4, 140, "farmer"); person(x - 1.6, 2.4, 220, "farmer", 1); person(x + 9.4, .8, 100, "mason", 2)
for n, t in (("drought", "Neúroda: prázdne debny a ceduľa pred stánkami, kým udalosť trvá"), ("harvest", "Bohatá úroda: plné debny s tovarom, ktorého je dnes prebytok"), ("feast", "Mestský sviatok: vlajočky nad stánkami a stôl s tortou")):
    view("events/" + n, t, x + 3.5, 1.7, 6.6, 180, 7)
L.append("BOARD 160 0"); tree_(156, -3); tree_(166, -2, 6)
panel("shop_counter", 180, 0, 0); panel("market_gate", 195, 0, 0); L.append("EXCHANGE 210 0")
Path(sys.argv[1]).write_text("\n".join(L), encoding="utf-8")
