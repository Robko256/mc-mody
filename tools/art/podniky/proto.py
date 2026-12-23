"""Prototyp pre náhľad: stavbu z cb/kit.py zapíše ako resource pack na nepoužitých múrikoch + building.txt pre scénu „podniky“.

Do modu nič nepridáva. Po schválení sa z tvarov urobia bloky modu rovnako ako pri centrálnej banke (kit.export).
"""
import json, shutil
from pathlib import Path
import kit, sada

CARRIERS = [w + "_wall" for w in ("mud_brick", "red_sandstone", "sandstone", "granite", "end_stone_brick", "prismarine", "resin_brick", "red_nether_brick", "nether_brick",
            "brick", "mossy_cobblestone", "tuff", "tuff_brick", "polished_tuff", "cobblestone", "blackstone", "mossy_stone_brick", "diorite", "andesite", "stone_brick",
            "cobbled_deepslate", "deepslate_brick", "deepslate_tile", "polished_deepslate", "polished_blackstone", "polished_blackstone_brick")]


def export(out: Path, name):
    pack = out / "pack"
    if out.exists(): shutil.rmtree(out)
    md, bd = pack / "assets/cb/models/block", pack / "assets/minecraft/blockstates"
    md.mkdir(parents=True)
    bd.mkdir(parents=True)
    for d in ("cb", "biz"): kit.make_textures(pack / "assets/realms_economy/textures/block" / d)
    sada.textures(pack / "assets/realms_economy/textures/block/biz")
    (pack / "pack.mcmeta").write_text(json.dumps({"pack": {"description": name, "min_format": [84, 0], "max_format": [84, 0]}}))
    lv = ("none", "low", "tall")
    states = [f"east={e},north={n},south={s},up={u},west={w}" for u in ("true", "false") for n in lv for e in lv for s in lv for w in lv]
    slots = [(c, s) for c in CARRIERS for s in states]
    with sada.Registry(out.parent / "sada.json") as reg:
        for c, (b, shape, f) in sada.items.items():
            if c in kit.blocks and (kit._full(kit.blocks[c]) or kit.blocks[c].startswith("realms_economy:")): continue      # funkčný blok má prednosť pred ozdobou
            kit.blocks[c] = f"realms_economy:{b}[facing={sada.FACE[f]},part={reg.id(b, shape)}]"
        sada.write_models(reg.data, pack / "assets/realms_economy", lambda p, o: p.write_text(json.dumps(o)))
    old, kit.N6 = kit.N6, tuple(sorted(((x, y, z) for x in (0, 1, -1) for y in (0, 1, -1) for z in (0, 1, -1) if x or y or z), key=lambda d: sum(map(abs, d))))
    cells, _, dropped = kit._cells()
    kit.N6 = old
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
