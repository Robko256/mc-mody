"""Prototyp pre náhľad: stavbu z cb/kit.py zapíše ako resource pack na nepoužitých múrikoch + building.txt pre scénu „podniky“.

Do modu nič nepridáva. Po schválení sa z tvarov urobia bloky modu rovnako ako pri centrálnej banke (kit.export).
"""
import json, shutil
from pathlib import Path
import kit

CARRIERS = [w + "_wall" for w in ("mud_brick", "red_sandstone", "sandstone", "granite", "end_stone_brick", "prismarine", "resin_brick", "red_nether_brick", "nether_brick",
            "brick", "mossy_cobblestone", "tuff", "tuff_brick", "polished_tuff", "cobblestone", "blackstone", "mossy_stone_brick", "diorite", "andesite", "stone_brick",
            "cobbled_deepslate", "deepslate_brick", "deepslate_tile", "polished_deepslate", "polished_blackstone", "polished_blackstone_brick")]


def export(out: Path, name):
    pack = out / "pack"
    if out.exists(): shutil.rmtree(out)
    md, bd = pack / "assets/cb/models/block", pack / "assets/minecraft/blockstates"
    md.mkdir(parents=True)
    bd.mkdir(parents=True)
    kit.make_textures(pack / "assets/realms_economy/textures/block/cb")
    (pack / "pack.mcmeta").write_text(json.dumps({"pack": {"description": name, "min_format": [84, 0], "max_format": [84, 0]}}))
    lv = ("none", "low", "tall")
    states = [f"east={e},north={n},south={s},up={u},west={w}" for u in ("true", "false") for n in lv for e in lv for s in lv for w in lv]
    slots = [(c, s) for c in CARRIERS for s in states]
    cells, _, dropped = kit._cells()
    ids, lines = {}, []
    variants = {c: {s: {"model": "minecraft:block/air"} for s in states} for c in CARRIERS}
    for k, els in cells.items():
        key = tuple(sorted(els, key=repr))
        if key not in ids:
            if len(ids) >= len(slots): raise SystemExit(f"{name}: priveľa tvarov")
            car, st = slots[len(ids)]
            variants[car][st] = {"model": f"cb:block/m{len(ids)}"}
            (md / f"m{len(ids)}.json").write_text(json.dumps(kit._model(key)))
            ids[key] = f"{car}[{st}]"
        lines.append("%d %d %d minecraft:%s" % (*k, ids[key]))
    for c, v in variants.items(): (bd / f"{c}.json").write_text(json.dumps({"variants": v}))
    nid = lambda s: s if ":" in s.split("[")[0] else "minecraft:" + s
    for k, s in kit.blocks.items():
        if s.split("[")[0] in CARRIERS: raise ValueError(s)
        lines.append("%d %d %d %s" % (*k, nid(s)))
    lines += ["%d %d %d minecraft:air" % c for c in kit.dug if c not in kit.blocks and c not in cells]
    for (x, y, z), l in kit.lights.items():
        for d in ((0, 0, 0),) + kit.N6:
            c = (x + d[0], y + d[1], z + d[2])
            if c not in kit.blocks and c not in cells:
                lines.append("%d %d %d minecraft:light[level=%d]" % (*c, l))
                break
    (out / "building.txt").write_text("\n".join(lines + kit.entities + kit.views) + "\n")
    return len(cells), len(ids), dropped
