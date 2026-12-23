#!/usr/bin/env python3
"""Stavebné bloky miest (city_<zameranie>_<diel>) pre mod: textúry, modely, stavy blokov, predmety, korisť, značky a preklady.

Tvary sa preberajú z blokov hry (schody, polblok, múrik, dvierka, dvere, tabuľa skla), mení sa len textúra.
Použitie: python3 tools/art/civ/bloky_mod.py   (prepíše súbory v economy/src/main/resources a CityParts.java)
"""
import json, re, sys, zipfile
from pathlib import Path
from PIL import Image
sys.argv = sys.argv[:1]
import zamerania as zm

ROOT = Path(__file__).resolve().parents[3]
RES = ROOT / "economy/src/main/resources"
A, D = RES / "assets/realms_economy", RES / "data"
JAR = zipfile.ZipFile(next((ROOT / "economy/build/moddev/artifacts").glob("minecraft-patched-*[0-9].jar")))
THEMES = {"financne": ("finance", "finančná", "Finance"), "univerzitne": ("university", "univerzitná", "University"), "namorne": ("harbor", "námorná", "Harbor"),
          "obchodne": ("trade", "obchodná", "Trade"), "remeselne": ("craft", "remeselná", "Craft"), "vyrobne": ("industry", "výrobná", "Industry")}
# diel: (textúra, vzor z hry, druh, slovensky, anglicky, nástroj)
PARTS = {"tile": ("skridla", "oak_planks", "cube", "škridla", "Roof Tiles", "pickaxe"), "tile_stairs": ("skridla", "oak_stairs", "stairs", "škridla, schody", "Roof Tile Stairs", "pickaxe"),
         "tile_slab": ("skridla", "oak_slab", "slab", "škridla, polblok", "Roof Tile Slab", "pickaxe"), "ashlar": ("kvadre", "oak_planks", "cube", "kvádre", "Ashlar", "pickaxe"),
         "ashlar_stairs": ("kvadre", "oak_stairs", "stairs", "kvádre, schody", "Ashlar Stairs", "pickaxe"), "ashlar_slab": ("kvadre", "oak_slab", "slab", "kvádre, polblok", "Ashlar Slab", "pickaxe"),
         "ashlar_wall": ("kvadre", "cobblestone_wall", "wall", "kvádre, múrik", "Ashlar Wall", "pickaxe"), "plaster": ("omietka", "oak_planks", "cube", "omietka", "Plaster", "pickaxe"),
         "frame": ("hrazda_pr", "oak_planks", "cube", "hrazdenie, rám", "Timber Frame", "axe"), "frame_brace": ("hrazda_prl", "oak_planks", "cube", "hrazdenie, vzpera", "Timber Frame Brace", "axe"),
         "frame_brace_alt": ("hrazda_prd", "oak_planks", "cube", "hrazdenie, vzpera opačná", "Timber Frame Brace (Mirrored)", "axe"), "frame_cross": ("hrazda_prld", "oak_planks", "cube", "hrazdenie, kríž", "Timber Frame Cross", "axe"),
         "frame_posts": ("hrazda_p", "oak_planks", "cube", "hrazdenie, stĺpiky", "Timber Frame Posts", "axe"), "frame_rails": ("hrazda_r", "oak_planks", "cube", "hrazdenie, priečky", "Timber Frame Rails", "axe"),
         "shutter": ("okenica", "oak_trapdoor", "trapdoor", "okenica", "Shutter", "axe"), "door": ("dvere", "oak_door", "door", "dvere", "Door", "axe"),
         "glass": ("sklo", "glass", "glass", "olovené sklo", "Leaded Glass", None), "glass_pane": ("sklo", "glass_pane", "pane", "olovené sklo, tabuľa", "Leaded Glass Pane", None)}


def w(p: Path, o):
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(o, indent=1, ensure_ascii=False) + "\n")


def vanilla(kind, name): return JAR.read(f"assets/minecraft/{kind}/{name}.json").decode()


def main():
    for old in list((A / "blockstates").glob("city_*")) + list((A / "models/block").glob("city_*")) + list((A / "items").glob("city_*")) + list((D / "realms_economy/loot_table/blocks").glob("city_*")): old.unlink()
    lang, tags, ids = {"sk_sk": {}, "en_us": {}}, {}, []
    for key, (tid, sk, en) in THEMES.items():
        T = zm.textures(zm.Z[key])
        tex = A / "textures/block/city"; tex.mkdir(parents=True, exist_ok=True)
        for n, im in T.items(): im.save(tex / f"{tid}_{n}.png")
        icon = Image.new("RGBA", (16, 16)); icon.paste(T["dvere_hore"].resize((8, 8), Image.NEAREST), (4, 0)); icon.paste(T["dvere_dole"].resize((8, 8), Image.NEAREST), (4, 8))
        (A / "textures/item").mkdir(parents=True, exist_ok=True); icon.save(A / f"textures/item/city_{tid}_door.png")
        for part, (t, base, kind, psk, pen, tool) in PARTS.items():
            bid = f"city_{tid}_{part}"; ids.append((bid, kind, tid, part))
            txt = f"realms_economy:block/city/{tid}_{t}"
            sub = lambda s: re.sub(r'"minecraft:block/(oak_planks|cobblestone|glass|glass_pane_top|oak_trapdoor|oak_door_top|oak_door_bottom)"',
                                   lambda m: '"%s"' % {"oak_door_top": txt + "_hore", "oak_door_bottom": txt + "_dole", "glass_pane_top": f"realms_economy:block/city/{tid}_olovo"}.get(m.group(1), txt), s)
            if kind == "cube" or kind == "glass":
                w(A / f"models/block/{bid}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": {"force_translucent": True, "sprite": txt} if kind == "glass" else txt}})
                w(A / f"blockstates/{bid}.json", {"variants": {"": {"model": f"realms_economy:block/{bid}"}}})
                item = f"realms_economy:block/{bid}"
            else:
                bs = vanilla("blockstates", base)
                models = sorted(set(re.findall(r'"minecraft:block/([a-z_]+)"', bs)))
                if kind == "wall": models.append(base + "_inventory")
                for m in models:
                    if m == "oak_planks":                       # dvojitý polblok = plný blok tej istej textúry
                        w(A / f"models/block/{bid}_double.json", {"parent": "minecraft:block/cube_all", "textures": {"all": txt}}); continue
                    (A / f"models/block/{m.replace(base, bid)}.json").write_text(sub(vanilla("models/block", m)))
                bs = bs.replace('"minecraft:block/oak_planks"', f'"realms_economy:block/{bid}_double"').replace(f"minecraft:block/{base}", f"realms_economy:block/{bid}")
                (A / f"blockstates/{bid}.json").write_text(bs)
                item = f"realms_economy:block/{bid}" + {"wall": "_inventory", "trapdoor": "_bottom"}.get(kind, "")
            if kind in ("door", "pane"):
                w(A / f"models/item/{bid}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"realms_economy:item/{bid}" if kind == "door" else txt}})
                item = f"realms_economy:item/{bid}"
            w(A / f"items/{bid}.json", {"model": {"type": "minecraft:model", "model": item}})
            pool = {"bonus_rolls": 0.0, "rolls": 1.0, "conditions": [{"condition": "minecraft:survives_explosion"}], "entries": [{"type": "minecraft:item", "name": f"realms_economy:{bid}"}]}
            if kind == "door": pool["entries"][0]["conditions"] = [{"condition": "minecraft:block_state_property", "block": f"realms_economy:{bid}", "properties": {"half": "lower"}}]
            w(D / f"realms_economy/loot_table/blocks/{bid}.json", {"type": "minecraft:block", "pools": [pool], "random_sequence": f"realms_economy:blocks/{bid}"})
            lang["sk_sk"][f"block.realms_economy.{bid}"] = f"{sk.capitalize()} {psk}"
            lang["en_us"][f"block.realms_economy.{bid}"] = f"{en} {pen}"
            for tag in ([f"mineable/{tool}"] if tool else []) + {"stairs": ["stairs"], "slab": ["slabs"], "wall": ["walls"], "trapdoor": ["trapdoors"], "door": ["doors"]}.get(kind, []):
                tags.setdefault(tag, []).append(f"realms_economy:{bid}")
        Image.new("RGBA", (16, 16), (40, 42, 48, 255)).save(tex / f"{tid}_olovo.png")
        T["dvere_hore"].save(tex / f"{tid}_dvere_hore.png"); T["dvere_dole"].save(tex / f"{tid}_dvere_dole.png")
    for tag, vals in tags.items():
        p = D / f"minecraft/tags/block/{tag}.json"
        cur = json.loads(p.read_text()) if p.exists() else {"replace": False, "values": []}
        cur["values"] = [v for v in cur["values"] if ":city_" not in v] + vals
        w(p, cur)
    for code, entries in lang.items():
        p = A / f"lang/{code}.json"; cur = json.loads(p.read_text())
        cur = {k: v for k, v in cur.items() if not k.startswith("block.realms_economy.city_")} | entries | {"itemGroup.realms_economy.city": "REALMS – stavebné bloky miest" if code == "sk_sk" else "REALMS – City Building Blocks"}
        p.write_text(json.dumps(cur, indent=2, ensure_ascii=False) + "\n")
    rows = ",\n".join(f'            new Part("{b}", "{k}")' for b, k, _, _ in ids)
    (ROOT / "economy/src/main/java/sk/realms/economy/content/CityParts.java").write_text(
        "package sk.realms.economy.content;\n\nimport java.util.List;\n\n/** Zoznam stavebných blokov miest. Generuje tools/art/civ/bloky_mod.py, neupravovať ručne. */\n"
        "public final class CityParts {\n    public record Part(String id, String kind) {\n    }\n\n    public static final List<Part> ALL = List.of(\n" + rows + ");\n\n    private CityParts() {\n    }\n}\n")
    print(len(ids), "blokov")


main()
