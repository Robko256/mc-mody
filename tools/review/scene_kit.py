"""Spoločné pomôcky scén snímok (domy, miestnosti, stromy, postavy, pohľady); používajú ich m3_scene.py a m4_scene.py."""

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
