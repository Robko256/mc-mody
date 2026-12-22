"""Scéna snímok míľnika 3 (REVIEW_SCENE=m3): predajňa, trhovisko s bránou, zmluvný stôl a udalosti na trhu so skutočnými blokmi modu.

Riadky výstupu: príkaz Minecraftu, „PANEL blok x y z“, „STALL x z farba majiteľ“ alebo „VIEW meno|popis|x|y|z|yaw|pitch“."""
import sys
from pathlib import Path

L = []
Y = -60
def b(x, y, z, s): L.append(f"setblock {x} {Y + y} {z} minecraft:{s}")
def fill(x0, y0, z0, x1, y1, z1, s): L.append(f"fill {x0} {Y + y0} {z0} {x1} {Y + y1} {z1} minecraft:{s}")
def panel(block, x, y, z, facing="south"): L.append(f"PANEL {block} {x} {Y + y} {z} {facing}")
def wall(block, x, y, z, **state): b2 = ",".join(["facing=south"] + [f"{k}={v}" for k, v in state.items()]); L.append(f"setblock {x} {Y + y} {z} realms_economy:{block}[{b2}]")
def mob(kind, x, z, yaw, extra=""): L.append(f"summon {kind} {x} {Y} {z} {{NoAI:1b,Silent:1b,Rotation:[{yaw}f,0f]{extra}}}")
def view(name, title, x, y, z, yaw, pitch): L.append(f"VIEW {name}|{title}|{x}|{Y + y}|{z}|{yaw}|{pitch}")

def cottage(x, z):
    """Hrázdený dom 9×7, predok na juh (z)."""
    fill(x, 0, z - 6, x + 8, 0, z, "stone_bricks"); fill(x, 1, z - 6, x + 8, 4, z, "white_terracotta"); fill(x + 1, 0, z - 5, x + 7, 4, z - 1, "air"); fill(x + 1, -1, z - 5, x + 7, -1, z - 1, "spruce_planks")
    for px in (x, x + 4, x + 8):
        for pz in (z, z - 6): fill(px, 0, pz, px, 4, pz, "dark_oak_log")
    fill(x, 4, z, x + 8, 4, z, "dark_oak_log[axis=x]"); fill(x, 4, z - 6, x, 4, z, "dark_oak_log[axis=z]"); fill(x + 8, 4, z - 6, x + 8, 4, z, "dark_oak_log[axis=z]")
    for i in range(5):
        fill(x - 1, 5 + i - 1, z + 1 - i, x + 9, 5 + i - 1, z + 1 - i, "spruce_stairs[facing=north]"); fill(x - 1, 5 + i - 1, z - 7 + i, x + 9, 5 + i - 1, z - 7 + i, "spruce_stairs[facing=south]")
        if i:
            for gx in (x, x + 8): fill(gx, 4 + i, z - 6 + i, gx, 4 + i, z - i, "white_terracotta")
    fill(x - 1, 8, z - 3, x + 9, 8, z - 3, "spruce_slab[type=top]")
    fill(x + 1, 2, z, x + 2, 3, z, "glass_pane[east=true,west=true]"); fill(x + 6, 2, z, x + 7, 3, z, "glass_pane[east=true,west=true]")
    b(x + 4, 0, z, "spruce_door[half=lower,facing=north]"); b(x + 4, 1, z, "spruce_door[half=upper,facing=north]")
    for fx in (x + 1, x + 2, x + 6, x + 7): b(fx, 1, z + 1, "spruce_trapdoor[half=top,facing=south,open=false]"); b(fx, 0, z + 1, "flowering_azalea" if fx % 2 else "azalea")
    b(x + 3, 3, z + 1, "wall_torch[facing=south]")
    fill(x + 3, -1, z + 1, x + 5, -1, z + 9, "dirt_path")
def room(x, z, w, wall="stripped_dark_oak_wood", floor="polished_andesite", trim="dark_oak_planks", ceil="spruce_planks", rug=None):
    """Miestnosť so stropom, trámami a lampášmi; predná stena je za kamerou."""
    fill(x, -1, z, x + w, -1, z + 9, floor); fill(x, 0, z, x + w, 4, z, wall); fill(x, 0, z, x, 4, z + 9, wall); fill(x + w, 0, z, x + w, 4, z + 9, wall); fill(x, 0, z + 9, x + w, 4, z + 9, wall)
    fill(x, 0, z, x + w, 0, z, trim); fill(x, 0, z, x, 0, z + 9, trim); fill(x + w, 0, z, x + w, 0, z + 9, trim); fill(x, 5, z, x + w, 5, z + 9, ceil)
    for bz in (z + 2, z + 5): fill(x + 1, 4, bz, x + w - 1, 4, bz, "dark_oak_log[axis=x]")
    for lx in (x + 2, x + w - 2): b(lx, 3, z + 5, "lantern[hanging=true]"); b(lx, 3, z + 2, "lantern[hanging=true]")
    fill(x + 1, 3, z + 8, x + w - 1, 3, z + 8, "light[level=15]"); fill(x + 1, 3, z + 4, x + w - 1, 3, z + 4, "light[level=14]")
    if rug: fill(x + 3, 0, z + 3, x + w - 3, 0, z + 7, rug)
def tree_(x, z, h=5):
    fill(x - 2, h - 2, z - 2, x + 2, h - 1, z + 2, "oak_leaves[persistent=true]"); fill(x - 1, h, z - 1, x + 1, h + 1, z + 1, "oak_leaves[persistent=true]"); fill(x, 0, z, x, h - 1, z, "oak_log")

def person(x, z, yaw, prof, level=3): mob("villager", x, z, yaw, f',VillagerData:{{profession:"minecraft:{prof}",level:{level},type:"minecraft:plains"}}')
def item(i, x, y, z, s=.6): L.append(f'summon item_display {x} {Y + y} {z} {{item:{{id:"minecraft:{i}",count:1}},item_display:"fixed",transformation:{{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[{s}f,{s}f,{s}f]}},brightness:{{sky:15,block:12}}}}')
def stall(x, z, color, owner): L.append(f"STALL {x} {z} {color} {owner}")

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
