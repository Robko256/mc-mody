"""Scéna snímok míľnika 5 (REVIEW_SCENE=m5): firma vo fonde, váhy dvoch miest, most s mýtom, zapečatený dom a úradný stôl podľa schváleného návrhu.

Riadky výstupu ako v m4_scene.py."""
import sys
from pathlib import Path

from scene_kit import *

# private equity: schátraná tkáčovňa v oprave
x = 0; cottage(x - 4, -2)
for px, py, pz, s in ((-4, 1, -2, "cobblestone"), (-3, 1, -2, "mossy_cobblestone"), (-4, 0, -2, "mossy_cobblestone"), (-3, 4, -1, "air"), (-4, 4, -1, "air"), (-2, 5, -2, "air"), (-3, 5, -2, "air"), (-3, 2, -2, "oak_trapdoor[open=true,facing=south]"), (-2, 2, -2, "spruce_planks"), (-3, 3, -2, "spruce_planks"), (-3, 0, -1, "dead_bush"), (-2, 0, -1, "cobblestone_slab"), (-1, 3, -1, "air")): b(x + px, py, pz, s)
fill(x + 5, 0, -1, x + 5, 4, -1, "scaffolding[distance=0]"); b(x + 5, 0, 1, "bricks"); b(x + 6, 0, 1, "spruce_planks"); b(x + 5, 1, 1, "lantern")
panel("fund_hourglass", x - 5, 0, 1); person(x + 3.4, 1.4, 170, "mason", 3); person(x - .1, 3.2, 215, "librarian", 5); tree_(x + 9, 0); tree_(x - 9, -3, 6)
view("pe/street", "Private equity: firma v oprave a presýpacie hodiny fondu, ktorému ubúda čas", x - .7, 2.3, 7.2, 180, 1)
view("pe/close", "Hodiny zblízka: piesok ukazuje, koľko fondu ostáva", x - 4.5, 1.9, 5.4, 180, 2)
# hedge: kancelária s váhami
x = 40; room(x, -6, 10, "stripped_dark_oak_wood", "polished_andesite"); fill(x + 3, 0, -4, x + 7, 0, 1, "blue_carpet"); fill(x + 3, 0, -3, x + 7, 0, -3, "air"); panel("fund_scales", x + 5, 0, -3); fill(x + 1, 0, -5, x + 1, 2, -5, "bookshelf"); fill(x + 9, 0, -5, x + 9, 2, -5, "bookshelf"); person(x + 8.6, -1.3, 60, "cartographer", 4)
view("hedge/room", "Hedge fond: váhy ukazujú tovar s najväčším rozdielom ceny medzi mestami", x + 5.5, 1.3, 1.9, 180, 3)
# most a mýtna závora
x = 90
fill(x - 14, -1, -10, x + 18, -1, 10, "grass_block"); fill(x - 4, -3, -14, x + 8, -1, 14, "water"); fill(x - 5, -1, -14, x - 5, -1, 14, "stone_bricks"); fill(x + 9, -1, -14, x + 9, -1, 14, "stone_bricks")
for i, px in enumerate(range(x - 7, x + 12)):
    h = [0, 0, 1, 1, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 1, 1, 0, 0][i]; fill(px, h, -3, px, h, 1, "polished_andesite" if i % 6 else "stone_bricks")
    if h: fill(px, h - 1, -3, px, h - 1, 1, "stone_bricks")
    fill(px, h + 1, 1, px, h + 1, 1, "stone_brick_wall"); fill(px, h + 1, -3, px, h + 1, -3, "stone_brick_wall")
for px in (x - 2, x + 2, x + 6): fill(px, -3, -3, px, 0, 1, "stone_bricks"); b(px, 4, 1, "lantern"); b(px, 4, -3, "lantern")
fill(x - 1, 0, 1, x + 1, 0, 1, "air"); fill(x + 3, 0, 1, x + 5, 0, 1, "air")
for px in (x - 1, x + 3): b(px, 0, 1, "stone_brick_stairs[facing=west,half=top]"); b(px + 2, 0, 1, "stone_brick_stairs[facing=east,half=top]"); b(px + 1, 1, 1, "stone_brick_slab[type=top]")
fill(x - 14, -1, -2, x - 8, -1, 0, "dirt_path"); fill(x + 12, -1, -2, x + 18, -1, 0, "dirt_path"); panel("toll_gate", x - 10, 0, 1); person(x - 11.8, 3.0, 210, "toolsmith"); mob("horse", x + 2.5, -1, 90, ",Variant:3,Tame:1b"); L[-1] = L[-1].replace(f" {Y} ", f" {Y + 3} "); tree_(x + 14, -6); tree_(x - 11, -6, 6)
view("bridge/view", "Infraštruktúra: mýtna závora pri moste. Most si zatiaľ staviaš sám, hra pozná skratku na mape obchodu", x - 4.2, 3.4, 9.2, 184, 10)
view("bridge/toll", "Závora zblízka: mýto určuje fond", x - 9.4, 1.6, 4.6, 180, 3)
# exekúcia
x = 130; cottage(x - 4, -2); wall("bailiff_seal", x, 0, -1); person(x + 2.5, .8, 30, "weaponsmith", 4); b(x - 2, 0, 1, "barrel[facing=up]"); b(x - 3, 0, 1, "chest[facing=south]"); b(x - 2, 1, 1, "lantern"); b(x - 3, 0, 2, "red_bed[part=foot,facing=east]"); b(x - 2, 0, 2, "red_bed[part=head,facing=east]"); tree_(x + 8, 1); tree_(x - 8, 1, 6)
view("seal/house", "Exekútor zapečatil dvere dlžníka. Do truhlíc ani inventára nesiaha", x + .4, 2.1, 6.2, 180, 3)
view("seal/close", "Pečať zblízka: po kliknutí v podrepe povie dlh a deň predaja", x + .5, 1.3, 1.6, 180, 24)
# úradný stôl
x = 160; room(x, -6, 10, "bricks", "spruce_planks"); panel("office_desk", x + 5, 0, -3); fill(x + 1, 0, -5, x + 1, 2, -5, "bookshelf"); fill(x + 9, 0, -5, x + 9, 1, -5, "barrel[facing=south]"); b(x + 9, 2, -5, "lantern"); person(x + 5.5, -3.9, 0, "librarian", 5); person(x + 3.2, -.6, 200, "fisherman")
view("desk/room", "Úradný stôl: nebankovka, exekútor alebo audítor podľa toho, ktorá firma ho postavila", x + 5.5, 1.7, 1.7, 180, 6)
# len na otvorenie okien
panel("office_desk", 200, 0, 0); L.append("EXCHANGE 212 0"); panel("office_desk", 222, 0, 0); panel("office_desk", 230, 0, 0); panel("office_desk", 238, 0, 0)
Path(sys.argv[1]).write_text("\n".join(L), encoding="utf-8")
