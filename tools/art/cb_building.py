#!/usr/bin/env python3
"""Návrh budovy Centrálnej banky (CB) zo základného kameňa – deterministický generátor.

Výstup:
  economy/review/cb_building.txt  – riadky „x y z blok“ (relatívne od rohu stavby),
                                    používa ich ReviewCapture na snímky návrhu z hry
  economy/review/cb_building.json – zoznam materiálu (počty blokov) pre návrh a budúce stavenisko

Súradnice: x 0..24 (západ → východ), z 0..21 (zadná stena → schody), y 0 = terén.
Priečelie so stĺporadím je na juhu (+z).
"""
import json
from collections import Counter
from pathlib import Path

W = 24            # posledné x
HALL_Z = (0, 14)  # hala
PORTICO_Z = (15, 18)
FLOOR = 3         # podlaha haly a portika
TOP = 12          # rímsa / strop
ROOF_LAYERS = 7

blocks: dict[tuple[int, int, int], str] = {}


def put(x, y, z, state):
    blocks[(x, y, z)] = state


def box(x0, y0, z0, x1, y1, z1, state):
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1):
            for z in range(z0, z1 + 1):
                put(x, y, z, state)


def clear(x0, y0, z0, x1, y1, z1):
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1):
            for z in range(z0, z1 + 1):
                blocks.pop((x, y, z), None)


# --- podstavec (sokel) a schodisko
# dutý sokel: len obvod (vnútro pod podlahou zostane terén)
for y in range(0, FLOOR - 1):
    for x in range(0, W + 1):
        put(x, y, 0, "minecraft:stone_bricks")
        put(x, y, PORTICO_Z[1], "minecraft:stone_bricks")
    for z in range(0, PORTICO_Z[1] + 1):
        put(0, y, z, "minecraft:stone_bricks")
        put(W, y, z, "minecraft:stone_bricks")
for i, z in enumerate((19, 20, 21)):
    y = FLOOR - 1 - i
    box(3, 0, z, 21, y - 1, z, "minecraft:stone_bricks") if y > 0 else None
    box(3, y, z, 21, y, z, "minecraft:stone_brick_stairs[facing=north]")
    put(2, y, z, "minecraft:stone_bricks")
    put(22, y, z, "minecraft:stone_bricks")
    box(2, 0, z, 2, y, z, "minecraft:stone_bricks")
    box(22, 0, z, 22, y, z, "minecraft:stone_bricks")
# lampy pri schodoch
for x in (2, 22):
    put(x, FLOOR - 1 - 2 + 1, 21, "minecraft:stone_brick_wall")
    put(x, FLOOR - 1 - 2 + 2, 21, "minecraft:lantern")

# --- podlaha: šachovnica v hale, leštený andezit v portiku
for x in range(0, W + 1):
    for z in range(HALL_Z[0], HALL_Z[1] + 1):
        put(x, FLOOR - 1, z, "minecraft:polished_diorite" if (x + z) % 2 == 0 else "minecraft:polished_andesite")
    for z in range(PORTICO_Z[0], PORTICO_Z[1] + 1):
        put(x, FLOOR - 1, z, "minecraft:polished_andesite")
# červený koberec od dverí k trezoru
for z in range(5, HALL_Z[1] + 1):
    put(12, FLOOR, z, "minecraft:red_carpet")

# --- obvodové steny haly
for y in range(FLOOR, TOP + 1):
    for x in range(0, W + 1):
        for z in (HALL_Z[0], HALL_Z[1]):
            put(x, y, z, "minecraft:calcite")
    for z in range(HALL_Z[0], HALL_Z[1] + 1):
        for x in (0, W):
            put(x, y, z, "minecraft:calcite")
# sokel stien, rímsa
for x in range(0, W + 1):
    for z in (HALL_Z[0], HALL_Z[1]):
        put(x, FLOOR, z, "minecraft:stone_bricks")
for z in range(HALL_Z[0], HALL_Z[1] + 1):
    for x in (0, W):
        put(x, FLOOR, z, "minecraft:stone_bricks")
# pilastre na bočných stenách
for z in (0, 5, 9, 14):
    for x in (0, W):
        box(x, FLOOR, z, x, TOP - 1, z, "minecraft:stone_bricks")
        put(x, TOP - 1, z, "minecraft:chiseled_stone_bricks")
# vysoké okná
for zs in ((2, 3), (6, 7), (11, 12)):
    for z in zs:
        for x in (0, W):
            box(x, FLOOR + 2, z, x, FLOOR + 6, z, "minecraft:glass_pane")
            put(x, FLOOR + 1, z, "minecraft:stone_brick_slab[type=top]")
for xs in ((4, 5), (19, 20)):
    for x in xs:
        box(x, FLOOR + 2, 0, x, FLOOR + 6, 0, "minecraft:glass_pane")
# priečelie haly: dvere a okná do portika
clear(11, FLOOR, 14, 13, FLOOR + 4, 14)
put(11, FLOOR + 4, 14, "minecraft:stone_brick_stairs[facing=west,half=top]")
put(13, FLOOR + 4, 14, "minecraft:stone_brick_stairs[facing=east,half=top]")
put(12, FLOOR + 5, 14, "minecraft:chiseled_stone_bricks")
for xs in ((5, 6), (18, 19)):
    for x in xs:
        box(x, FLOOR + 2, 14, x, FLOOR + 6, 14, "minecraft:glass_pane")

# --- portikus: 6 stĺpov, kladie
for x in (2, 6, 9, 15, 18, 22):
    put(x, FLOOR, 18, "minecraft:chiseled_stone_bricks")
    box(x, FLOOR + 1, 18, x, TOP - 2, 18, "minecraft:quartz_pillar")
    put(x, TOP - 1, 18, "minecraft:chiseled_quartz_block")
box(0, TOP, PORTICO_Z[0], W, TOP, PORTICO_Z[1], "minecraft:stone_bricks")
box(0, TOP, 18, W, TOP, 18, "minecraft:polished_andesite")
# rohové piliere portika
for x in (0, W):
    box(x, FLOOR, 15, x, TOP - 1, 15, "minecraft:stone_bricks")

# --- štíty (predný nad stĺpmi, zadný) a strecha z bridlice
for k in range(ROOF_LAYERS):
    y = TOP + 1 + k
    for z in (0, 18):
        for x in range(2 * k + 1, W - 2 * k):
            put(x, y, z, "minecraft:calcite")
# znak CB v štíte
put(12, TOP + 3, 18, "minecraft:gold_block")
put(11, TOP + 3, 18, "minecraft:chiseled_quartz_block")
put(13, TOP + 3, 18, "minecraft:chiseled_quartz_block")
put(12, TOP + 2, 18, "minecraft:chiseled_quartz_block")
for k in range(ROOF_LAYERS):
    y = TOP + 1 + k
    for z in range(-1, 20):
        xl, xr = 2 * k - 1, W - 2 * k + 1
        if xl >= xr:
            continue
        put(xl, y, z, "minecraft:deepslate_tile_slab[type=bottom]")
        put(xr, y, z, "minecraft:deepslate_tile_slab[type=bottom]")
        if xl + 1 < xr - 1:
            put(xl + 1, y, z, "minecraft:deepslate_tile_stairs[facing=east]")
            put(xr - 1, y, z, "minecraft:deepslate_tile_stairs[facing=west]")
        elif xl + 1 == xr - 1:
            put(xl + 1, y, z, "minecraft:deepslate_tiles")
        if xl + 2 <= xr - 2:
            put(xl + 2, y, z, "minecraft:deepslate_tiles")
            put(xr - 2, y, z, "minecraft:deepslate_tiles")
# hrebeň
for z in range(-1, 20):
    put(12, TOP + ROOF_LAYERS, z, "minecraft:deepslate_tile_slab[type=bottom]")

# --- interiér: prepážky CB, mreže, trezor, bankomaty, svetlo
for x in range(1, W):
    if 10 <= x <= 14:
        continue
    put(x, FLOOR, 5, "minecraft:dark_oak_planks")
    box(x, FLOOR + 1, 5, x, FLOOR + 2, 5, "minecraft:iron_bars")
for x in (3, 7, 17, 21):
    put(x, FLOOR, 5, "realms_economy:central_bank_counter[facing=south]")
    clear(x, FLOOR + 1, 5, x, FLOOR + 1, 5)
# trezor (železná komora so železnými dverami)
box(10, FLOOR, 1, 14, FLOOR + 5, 5, "minecraft:polished_deepslate")
box(10, FLOOR, 5, 14, FLOOR + 3, 5, "minecraft:iron_block")
clear(11, FLOOR, 2, 13, FLOOR + 4, 4)
clear(12, FLOOR, 5, 12, FLOOR + 1, 5)
put(12, FLOOR, 5, "minecraft:iron_door[facing=north,half=lower]")
put(12, FLOOR + 1, 5, "minecraft:iron_door[facing=north,half=upper]")
put(11, FLOOR, 2, "minecraft:barrel[facing=south]")
put(13, FLOOR, 2, "minecraft:barrel[facing=south]")
put(12, FLOOR, 2, "minecraft:gold_block")
# bankomaty: dva v portiku pri dverách, dva v hale
for x in (9, 15):
    put(x, FLOOR, 15, "realms_economy:atm[facing=south,half=lower]")
    put(x, FLOOR + 1, 15, "realms_economy:atm[facing=south,half=upper]")
for x, f in ((1, "east"), (W - 1, "west")):
    put(x, FLOOR, 10, f"realms_economy:atm[facing={f},half=lower]")
    put(x, FLOOR + 1, 10, f"realms_economy:atm[facing={f},half=upper]")
# lustre
for x, z in ((6, 9), (18, 9)):
    box(x, FLOOR + 6, z, x, TOP + 1, z, "minecraft:chain")
    put(x, FLOOR + 5, z, "minecraft:lantern[hanging=true]")
# lavice pre klientov
for x in (4, 5, 19, 20):
    put(x, FLOOR, 12, "minecraft:spruce_stairs[facing=south]")

# kupola nad halou: valec s oknami a medená kopula s lucernou
import math
CX, CZ = 12, 7
DRUM_Y0, DRUM_Y1 = TOP + 5, TOP + 9
for y in range(TOP + 1, DRUM_Y1 + 1):
    for x in range(CX - 4, CX + 5):
        for z in range(CZ - 4, CZ + 5):
            d = math.hypot(x - CX, z - CZ)
            if d <= 3.6:
                blocks.pop((x, y, z), None)
            if 2.6 < d <= 3.6 and y >= DRUM_Y0 - 1:
                window = (y in (DRUM_Y0 + 1, DRUM_Y0 + 2)) and (x == CX or z == CZ or abs(x - CX) == abs(z - CZ))
                put(x, y, z, "minecraft:glass_pane" if window else ("minecraft:stone_bricks" if y in (DRUM_Y0 - 1, DRUM_Y1) else "minecraft:calcite"))
for y in range(DRUM_Y1 + 1, DRUM_Y1 + 5):
    r = math.sqrt(max(0.0, 3.6 ** 2 - ((y - DRUM_Y1) * 0.95) ** 2))
    for x in range(CX - 4, CX + 5):
        for z in range(CZ - 4, CZ + 5):
            d = math.hypot(x - CX, z - CZ)
            if r - 1.0 < d <= r:
                put(x, y, z, "minecraft:waxed_oxidized_cut_copper")
            elif d <= r - 1.0:
                blocks.pop((x, y, z), None)
top_y = DRUM_Y1 + 4
put(CX, top_y, CZ, "minecraft:waxed_oxidized_cut_copper")
put(CX, top_y + 1, CZ, "minecraft:gold_block")
put(CX, top_y + 2, CZ, "minecraft:lightning_rod")
# strop haly pod kupolou: veľký luster
box(CX, FLOOR + 7, CZ, CX, DRUM_Y1 + 3, CZ, "minecraft:chain")
put(CX, FLOOR + 6, CZ, "minecraft:lantern[hanging=true]")

# zástavy na priečelí a živý plot pri schodoch
for x in (8, 16):
    put(x, FLOOR + 5, 15, "minecraft:blue_wall_banner[facing=south]")
for x in (0, 1, 23, 24):
    for z in (19, 20):
        put(x, 0, z, "minecraft:flowering_azalea_leaves[persistent=true]")

# --- výstup
root = Path(__file__).resolve().parents[2]
out_dir = root / "economy" / "review"
cmds = [f"{x} {y} {z} {s}" for (x, y, z), s in sorted(blocks.items(), key=lambda kv: (kv[0][1], kv[0][2], kv[0][0]))]
(out_dir / "cb_building.txt").write_text("\n".join(cmds) + "\n")
mats = Counter(s.split("[")[0] for s in blocks.values())
(out_dir / "cb_building.json").write_text(json.dumps({"size": [W + 1, TOP + ROOF_LAYERS + 1, 23], "blocks": len(blocks),
                                                       "materials": dict(mats.most_common())}, indent=2) + "\n")
print(len(blocks), "blokov")
for k, v in mats.most_common():
    print(f"{v:5d}  {k}")
