"""Prevod stavebných plánov MineColonies (.blueprint, GPL-3.0) na bloky hry bez modov Structurize a Domum Ornamentum.

Bloky Domum Ornamentum sa nahrádzajú blokmi hry podľa materiálu (šindeľ → schody, hrazdenie → blok výplne s trámami),
staré bloky (tehly, okruhliak) modernejšími. Plány sa do repozitára neukladajú: čítajú sa z priečinka MC_BLUEPRINTS
(klon github.com/ldtteam/minecolonies, src/main/resources/blueprints/minecolonies). Len na náhľad a výber vzhľadu.
"""
import gzip, io, os, struct, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "podniky"))
from lib import *
import proto

ROOT = Path(os.environ.get("MC_BLUEPRINTS", "/tmp/mc-dl/repo/src/main/resources/blueprints/minecolonies"))
VENUES.clear()
ALL_CARRIERS = list(proto.CARRIERS)
GROUND = "auto"            # auto = odhad terénu z vrstiev zeme, lower = o blok nižšie, zero = spodok plánu


def nbt(path):
    d = open(path, "rb").read()
    try: d = gzip.decompress(d)
    except OSError: pass
    f = io.BytesIO(d)
    s = lambda fmt: struct.unpack(fmt, f.read(struct.calcsize(fmt)))
    name = lambda: f.read(s(">H")[0]).decode("utf8", "replace")

    def val(t):
        if t in (1, 2, 3, 4, 5, 6): return s(">" + " bhiqfd"[t])[0]
        if t == 7: return f.read(s(">i")[0])
        if t == 8: return name()
        if t == 9:
            tt, n = s(">b")[0], s(">i")[0]
            return [val(tt) for _ in range(n)]
        if t == 10:
            o = {}
            while True:
                tt = s(">b")[0]
                if tt == 0: return o
                k = name(); o[k] = val(tt)
        if t in (11, 12):
            n = s(">i")[0]
            return list(struct.unpack(">%d%s" % (n, "iq"[t - 11]), f.read((4, 8)[t - 11] * n)))
        raise ValueError(t)
    t = s(">b")[0]; name()
    return val(t)


# materiál → rodina blokov hry (schody, polblok, múrik)
EXTRA = {"red_brick_extra": "mangrove_planks", "brick_extra": "mangrove_planks", "blue_cobblestone_extra": "deepslate_tiles", "gray_brick_extra": "tuff_bricks",
         "black_brick_extra": "polished_blackstone_bricks", "cobblestone_extra": "tuff_bricks", "wheat_extra": "bamboo_planks", "paper_extra": "calcite", "white_paper_extra": "calcite",
         "brown_bricks": "mud_bricks", "beige_bricks": "mud_bricks", "cream_bricks": "smooth_sandstone", "cream_stone_bricks": "smooth_sandstone", "brown_stone_bricks": "mud_bricks",
         "bricks": "mud_bricks", "cobblestone": "tuff_bricks", "mossy_cobblestone": "mossy_stone_bricks", "cracked_deepslate_tiles": "deepslate_tiles", "gold_block": "cut_copper"}
FAMILY = {"stone_bricks": "stone_brick", "mud_bricks": "mud_brick", "tuff_bricks": "tuff_brick", "deepslate_tiles": "deepslate_tile", "polished_blackstone_bricks": "polished_blackstone_brick",
          "quartz_block": "quartz", "quartz_pillar": "quartz", "chiseled_quartz_block": "quartz", "quartz_bricks": "quartz", "smooth_quartz": "smooth_quartz", "calcite": "smooth_quartz",
          "mossy_stone_bricks": "mossy_stone_brick", "end_stone_bricks": "end_stone_brick", "nether_bricks": "nether_brick", "copper_block": "cut_copper", "bookshelf": "spruce",
          "deepslate_bricks": "deepslate_brick", "prismarine_bricks": "prismarine_brick", "purpur_block": "purpur", "smooth_stone": "stone", "bamboo_mosaic": "bamboo_mosaic"}
SAME = ("stone", "andesite", "diorite", "granite", "polished_andesite", "polished_diorite", "polished_granite", "sandstone", "smooth_sandstone", "red_sandstone", "dark_prismarine", "prismarine",
        "polished_blackstone", "blackstone", "cut_copper", "polished_tuff", "tuff", "polished_deepslate", "cobbled_deepslate", "smooth_quartz")
WALLS = {"polished_diorite": "diorite", "quartz": "diorite", "smooth_quartz": "diorite", "polished_andesite": "andesite", "smooth_sandstone": "sandstone", "cut_copper": "sandstone",
         "dark_prismarine": "prismarine", "stone": "stone_brick", "polished_granite": "granite"}
WOODS = ("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson", "warped", "pale_oak")
RENAME = {"grass": "short_grass", "chain": "iron_chain", "bricks": "mud_bricks", "brick_stairs": "mud_brick_stairs", "brick_slab": "mud_brick_slab", "brick_wall": "mud_brick_wall",
          "cobblestone": "tuff_bricks", "cobblestone_stairs": "tuff_brick_stairs", "cobblestone_slab": "tuff_brick_slab", "cobblestone_wall": "tuff_brick_wall",
          "mossy_cobblestone": "mossy_stone_bricks", "mossy_cobblestone_stairs": "mossy_stone_brick_stairs", "mossy_cobblestone_slab": "mossy_stone_brick_slab", "mossy_cobblestone_wall": "mossy_stone_brick_wall"}
FRAMES = {"plain": "pr", "framed": "pr", "one_crossed_lr": "prl", "one_crossed_rl": "prd", "double_crossed": "prld", "side_framed": "p", "horizontal_plain": "r", "side_framed_horizontal": "r",
          "up_gated": "pr", "down_gated": "pr", "one_crossed_lr_flipped": "prd", "one_crossed_rl_flipped": "prl"}


def mat(m):
    m = (m or "oak_planks").split(":")[-1]
    return EXTRA.get(m, m)


def wood(m):
    m = mat(m)
    for w in sorted(WOODS, key=len, reverse=True):
        if w in m and m.replace("stripped_", "").startswith(w): return w
    return None


def family(m):
    m = mat(m)
    w = wood(m)
    if w: return w
    if m in FAMILY: return FAMILY[m]
    if m in SAME: return m
    return "stone_brick"


def props(p, keys):
    q = ",".join(f"{k}={v}" for k, v in sorted(p.items()) if k in keys)
    return f"[{q}]" if q else ""


def tex(m):
    m = mat(m)
    m = m.replace("_wood", "_log")
    return "minecraft:block/" + {"quartz_block": "quartz_block_side", "smooth_quartz": "quartz_block_bottom", "quartz_pillar": "quartz_pillar", "smooth_sandstone": "sandstone_top",
                                 "smooth_stone": "smooth_stone", "sandstone": "sandstone"}.get(m, m)


def frame_cell(x, y, z, kind, frame, center):
    """Hrazdenie: výplň s trámami po obvode a krížmi na všetkých štyroch stranách."""
    f = Frame(x, y, z)
    T = tex(frame)
    f.box(.5, 0, .5, 15.5, 16, 15.5, tex(center))
    if "p" in kind:
        for a in (0, 13.5):
            for b in (0, 13.5): f.box(a, 0, b, a + 2.5, 16, b + 2.5, T)
    if "r" in kind:
        for yy in (0, 13.5):
            for a in (0, 13.5): f.box(0, yy, a, 16, yy + 2.5, a + 2.5, T); f.box(a, yy, 0, a + 2.5, yy + 2.5, 16, T)
    for d in "ld":
        if d not in kind: continue
        for i in range(5):
            u = 2.5 + i * 2.2
            v = u if d == "l" else 13.5 - u - 2.2 + 2.5 - 2.5 + 0
            v = u if d == "l" else 11.3 - i * 2.2
            for zz in ((0, .5), (15.5, 16)): f.box(u, v, zz[0], u + 2.4, v + 2.4, zz[1], T); f.box(zz[0], v, u, zz[1], v + 2.4, u + 2.4, T)


def convert(name, td, p):
    """Blok plánu → stav bloku hry, None = nechať terén, ("frame", …) = hrazdenie."""
    ns, n = name.split(":")
    if ns == "minecraft":
        n2 = RENAME.get(n, n)
        if n in ("air", "cave_air", "structure_void"): return "air"
        if "banner" in n: return "air"
        return n2 + props(p, [k for k in p if k not in ("waterlogged",)] if n2 == n or "stairs" in n2 or "slab" in n2 else [k for k in p if k != "waterlogged"])
    if ns == "structurize": return None if n == "blocksubstitution" else "dirt" if "solid" in n else "air"
    if ns == "minecolonies":
        if n.startswith("blockhut"): return "lectern[facing=%s]" % p.get("facing", "north")
        if "rack" in n or "stash" in n: return "barrel[facing=up]"
        if "barrel" in n: return "composter"
        if "dirt" in n: return "dirt"
        if "gate" in n: return "iron_bars"
        return "air"
    v = list(td.values())
    k = lambda key: td.get("minecraft:block/" + key)
    if n == "shingle": return family(k("clay")) + "_stairs" + props(p, ("facing", "half", "shape"))
    if n in ("shingle_slab", "shingle_flat"): return family(k("oak_planks")) + "_slab[type=bottom]"
    if n in FRAMES: return ("frame", FRAMES[n], k("oak_planks"), k("dark_oak_planks"))
    if n == "vanilla_stairs_compat": return family(k("oak_planks")) + "_stairs" + props(p, ("facing", "half", "shape"))
    if n == "vanilla_slab_compat": return family(k("oak_planks")) + "_slab" + props(p, ("type",))
    if n in ("vanilla_wall_compat", "blockpillar", "squarepillar"):
        m = k("oak_planks"); w = wood(m)
        if n != "vanilla_wall_compat":
            if w: return f"stripped_{w}_log[axis=y]"
            if "quartz" in mat(m): return "quartz_pillar[axis=y]"
            return WALLS.get(family(m), family(m)) + "_wall[up=true]"
        if w: return w + "_fence" + props({a: ("true" if b != "none" else "false") for a, b in p.items()}, ("east", "north", "south", "west"))
        return WALLS.get(family(m), family(m)) + "_wall" + props(p, ("east", "north", "south", "west", "up"))
    if n == "vanilla_fence_compat": return (wood(k("oak_planks")) or "dark_oak") + "_fence" + props(p, ("east", "north", "south", "west"))
    if n == "vanilla_fence_gate_compat": return (wood(k("oak_planks")) or "dark_oak") + "_fence_gate" + props(p, ("facing", "open", "in_wall"))
    if n in ("panel", "vanilla_trapdoors_compat", "fancy_trapdoors"):
        m = mat(k("oak_planks")); w = wood(m)
        t = w or ("copper" if "copper" in m else "dark_oak" if "black" in m or "deepslate" in m else "warped" if "prismarine" in m else "pale_oak")
        return t + "_trapdoor" + props(p, ("facing", "half", "open"))
    if n in ("fancy_door", "vanilla_doors_compat"): return (wood(k("oak_planks")) or "dark_oak") + "_door" + props(p, ("facing", "half", "hinge", "open"))
    if n == "blockpaperwall": return "glass_pane" + props(p, ("east", "north", "south", "west"))
    if n == "center_light": return mat(k("glowstone") or "shroomlight")
    if n.startswith("blockbarreldeco"): return "barrel[facing=%s]" % ("up" if "standing" in n else p.get("facing", "north"))
    if n.endswith("floating_carpet"): return n.replace("_floating", "")
    if n in EXTRA: return EXTRA[n]
    if n.endswith("_extra"): return "calcite"
    return mat(v[0]) if v else "stone_bricks"


def build(path):
    d = nbt(ROOT / path)
    sx, sy, sz = d["size_x"], d["size_y"], d["size_z"]
    ids = []
    for v in d["blocks"]: ids += [(v >> 16) & 0xffff, v & 0xffff]
    te = {(t["x"], t["y"], t["z"]): t.get("textureData", {}) for t in d["tile_entities"]}
    ground = 0
    for t in d["tile_entities"]:
        b = t.get("blueprintDataProvider")
        if b and "corner1" in b:
            for tag in b.get("posTagMap", []):
                if any(n.get("tagName") == "groundlevel" for n in tag.get("tagNameList", [])): ground = tag["tagPos"]["y"] - b["corner1"]["y"]
    if not ground and GROUND != "zero":                        # plán bez značky terénu: stavba stojí na vlastnom kuse zeme, zapustíme ju
        earth = ("minecraft:grass_block", "minecraft:dirt", "minecraft:coarse_dirt", "minecraft:podzol", "structurize:blocksolidsubstitution", "minecraft:dirt_path")
        for y in range(min(sy, 12)):
            if sum(d["palette"][ids[y * sz * sx + i]]["Name"] in earth for i in range(sx * sz)) >= sx * sz * .2: ground = y + 1
        if GROUND == "lower": ground = max(0, ground - 1)
    ox, oz, used = sx // 2, sz // 2, set()
    for y in range(sy):
        for z in range(sz):
            for x in range(sx):
                p = d["palette"][ids[y * sz * sx + z * sx + x]]
                s = convert(p["Name"], te.get((x, y, z), {}), p.get("Properties", {}))
                c = (x - ox, y - ground - 1, z - oz)
                if s == "air" and c[1] < 0: UNDER.add(c)
                if s is None or (s == "air" and c[1] < 0): continue
                if s == "dirt" and c[1] == -1 and p["Name"].startswith("structurize"): s = "grass_block"
                if isinstance(s, tuple): frame_cell(*c, *s[1:])
                elif s == "air": kit.dug.add(c) if hasattr(kit, "dug") else None
                else:
                    put(*c, s); used.add(s.split("[")[0])
    proto.CARRIERS[:] = [c for c in ALL_CARRIERS if c not in used]
    H, W = sy - ground, max(sx, sz)
    for i, deg in enumerate((35, 215)): outside(("ext", "ext2", "ext3", "ext4")[i], ("Pohľad 1", "Pohľad 2", "Pohľad 3", "Pohľad 4")[i], H + 1, W, deg, .22, k=.84, at=(0, H * .42, 0))


UNDER = set()                                               # vzduch pod úrovňou trávy (pivnice), potrebuje ho plány.py
PACKS = {"medievaloak": "Stredoveký dub", "medievalspruce": "Stredoveký smrek", "medievaldarkoak": "Stredoveký tmavý dub", "medievalbirch": "Stredoveká breza", "nordic": "Severský",
         "caledonia": "Kaledónia", "colonial": "Koloniálny", "fortress": "Pevnosť", "shire": "Kraj", "acacia": "Mestská savana", "birch": "Mestská breza", "ancientathens": "Antické Atény",
         "pagoda": "Pagoda", "sandstone": "Púštna oáza", "incan": "Incký", "lostcity": "Stratené mesto", "warped": "Holandský", "darkoak": "Stromové domy, tmavý dub",
         "jungle": "Stromové domy, džungľa", "original": "Pôvodný"}
KINDS = (("fundamentals/residence", "Dom", (1, 3, 5)), ("fundamentals/townhall", "Radnica", (5,)), ("fundamentals/tavern", "Krčma", (3,)), ("fundamentals/builder", "Stavebný úrad", (3,)),
         ("craftsmanship/storage/warehouse", "Sklad", (3,)), ("military/barracks", "Kasárne", (5,)), ("education/university", "Univerzita", (5,)))
for pack, pname in PACKS.items():
    for stem, kname, levels in KINDS:
        for lv in levels:
            rel = f"{pack}/{stem}{lv}.blueprint"
            if not (ROOT / rel).exists(): continue
            vid = f"{pack}_{stem.split('/')[-1]}{lv}"
            VENUES[vid] = dict(id=vid, kind=kname, tier=lv, name=f"{kname} {lv} – {pname}", size="", blocks=[], note=f"Podľa MineColonies, balík {pack}.", fn=lambda rel=rel: build(rel))
