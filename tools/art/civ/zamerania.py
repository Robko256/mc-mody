"""Zamerania miest: stredoveké stavby (tvary podľa MineColonies) s návrhom vlastných blokov REALMS v palete zamerania.

Nové bloky sú v náhľade nakreslené ako textúry na zástupných blokoch hry (rovnaké tvary: kocka, schody, polblok, múrik,
dvierka, dvere). V mode z nich budú samostatné bloky; tvary ostávajú bežné, takže hru nezaťažia.
"""
import random, re
from pathlib import Path
from PIL import Image
import minecolonies as mc
from minecolonies import *

VENUES.clear()
THEME = {}

# zameranie: farby (strecha, omietka, trám, kameň, okenica, kovanie, sklo), balík tvarov, typické stavby
Z = {
    "financne": dict(name="Finančné centrum", roof=(84, 150, 128), plaster=(216, 206, 184), beam=(50, 38, 32), stone=(190, 180, 158), shutter=(36, 82, 70), metal=(212, 170, 72), glass=(214, 196, 120),
                     pack="medievaldarkoak", extra=(("colonial/fundamentals/townhall5", "Mestský palác"), ("medievaloak/fundamentals/grachtenpand5", "Kupecký dom"), ("medievaldarkoak/military/guardtower5", "Strážna veža pokladnice"))),
    "univerzitne": dict(name="Univerzitné mesto", roof=(78, 74, 116), plaster=(228, 212, 172), beam=(98, 66, 40), stone=(192, 162, 112), shutter=(124, 40, 50), metal=(70, 66, 70), glass=(150, 190, 214),
                        pack="medievalbirch", extra=(("medievalbirch/education/university5", "Univerzita"), ("medievalbirch/education/library5", "Knižnica"), ("medievalbirch/education/school5", "Škola"))),
    "namorne": dict(name="Námorné centrum", roof=(92, 110, 128), plaster=(224, 228, 226), beam=(38, 38, 44), stone=(138, 150, 160), shutter=(36, 86, 146), metal=(60, 62, 70), glass=(140, 200, 210),
                    pack="nordic", woodroof="spruce", extra=(("nordic/agriculture/husbandry/fisherman5", "Rybársky dom"), ("nordic/craftsmanship/storage/warehouse5", "Prístavný sklad"), ("medievaloak/decorations/supplies/supplyship", "Loď"))),
    "obchodne": dict(name="Obchodné centrum", roof=(170, 76, 50), plaster=(220, 182, 108), beam=(88, 58, 36), stone=(196, 178, 146), shutter=(58, 104, 62), metal=(64, 60, 60), glass=(190, 206, 170),
                     pack="medievaloak", extra=(("medievaloak/craftsmanship/storage/warehouse5", "Kupecký sklad"), ("medievaloak/fundamentals/tavern3", "Hostinec"), ("medievaloak/craftsmanship/storage/deliveryman5", "Povoznícky dvor"))),
    "remeselne": dict(name="Remeselné centrum", roof=(114, 80, 50), plaster=(198, 172, 136), beam=(74, 50, 32), stone=(150, 140, 126), shutter=(152, 86, 44), metal=(58, 56, 58), glass=(176, 200, 196),
                      pack="medievalspruce", extra=(("medievalspruce/craftsmanship/metallurgy/blacksmith5", "Kováčska dielňa"), ("medievalspruce/craftsmanship/luxury/glassblower5", "Skláreň"), ("medievalspruce/craftsmanship/carpentry/sawmill5", "Píla"))),
    "vyrobne": dict(name="Výrobné centrum", roof=(58, 58, 66), plaster=(156, 150, 140), beam=(34, 30, 30), stone=(92, 90, 96), shutter=(86, 88, 96), metal=(150, 96, 58), glass=(206, 170, 120),
                    pack="medievaloak", alt=True, extra=(("medievaloak/craftsmanship/metallurgy/smeltery5", "Huta"), ("medievaloak/craftsmanship/metallurgy/mechanic5", "Strojáreň"), ("medievaloak/craftsmanship/masonry/stonesmeltery5", "Kamenárska pec"))),
}

# bloky miest v mode (economy/content/CityContent, generuje bloky_mod.py)
TID = {"financne": "finance", "univerzitne": "university", "namorne": "harbor", "obchodne": "trade", "remeselne": "craft", "vyrobne": "industry"}
FRAME = {"pr": "frame", "prl": "frame_brace", "prd": "frame_brace_alt", "prld": "frame_cross", "p": "frame_posts", "r": "frame_rails"}
STONY = ("mossy_stone_brick", "stone_brick", "tuff_brick", "mud_brick", "mossy_cobblestone", "cobblestone", "polished_andesite", "andesite", "smooth_stone", "stone", "brick", "cracked_stone_brick",
         "polished_tuff", "tuff", "cobbled_deepslate", "polished_diorite", "diorite")
BLOCKS = (("skridla", "Škridla", "strecha: kocka, schody, polblok"), ("kvadre", "Kvádrový kameň", "sokel, múry, schody, múrik"), ("omietka", "Omietka", "hladká stena"),
          ("hrazda_pr", "Hrazdenie, rám", ""), ("hrazda_prl", "Hrazdenie, vzpera", "aj zrkadlovo"), ("hrazda_prld", "Hrazdenie, kríž", ""), ("hrazda_p", "Hrazdenie, stĺpiky", ""),
          ("hrazda_r", "Hrazdenie, priečky", ""), ("okenica", "Okenica", "s výrezom, na kovaniach"), ("dvere_hore", "Dvere so zamrežovaným okienkom", "horná polovica"), ("sklo", "Olovené sklo", "blok aj tabuľa"))
REPORT = {}


def city(part): return f"realms_economy:city_{THEME['tid']}_{part}"


def themed(name, td, p):
    ns, n = name.split(":")
    if ns == "minecolonies" and "gate" in n: return "air"              # brána a padacia mreža ostávajú otvorené
    s = mc_convert(name, td, p)
    if ns == "domum_ornamentum":
        if n == "shingle": return city("tile_stairs") + props(p, ("facing", "half", "shape"))
        if n in ("shingle_slab", "shingle_flat"): return city("tile_slab") + "[type=bottom]"
        if n in mc.FRAMES: return city(FRAME[mc.FRAMES[n]])
        if n in ("panel", "fancy_trapdoors"): return city("shutter") + props(p, ("facing", "half", "open"))
        if n.endswith("_extra") or n.endswith("bricks"): return city("ashlar") if "brick" in n or "cobble" in n else city("plaster")
    if not isinstance(s, str): return s
    b, _, rest = s.partition("[")
    rest = "[" + rest if rest else ""
    if b.endswith("_door") and b != "iron_door": return city("door") + rest
    w = THEME.get("woodroof")
    if w and b in (w + "_planks", w + "_stairs", w + "_slab"): return city("tile" + b[len(w):].replace("_planks", "")) + rest
    if b in ("glass", "glass_pane"): return city(b) + rest
    for f in STONY:
        if b in (f, f + "s"): return city("ashlar")
        for suf in ("_stairs", "_slab", "_wall"):
            if b == f + suf: return city("ashlar" + suf) + rest
    if b in ("pink_terracotta", "polished_granite", "granite", "red_terracotta"): return city("ashlar")
    if b in ("calcite", "white_terracotta", "white_concrete") and ns == "minecraft": return city("plaster")
    return s


mc_convert = mc.convert
mc.convert = themed


# ---------------------------------------------------------------- textúry nových blokov
def _c(c, d): return tuple(max(0, min(255, v + d)) for v in c[:3]) + (255,)


def tile(c, seed=1):
    r = random.Random(seed); im = Image.new("RGBA", (16, 16))
    for row in range(4):
        off = 4 if row % 2 else 0
        tint = {i: r.randint(-9, 9) for i in range(3)}
        for x in range(16):
            i, e = ((x + off) % 16) // 8, (x + off) % 8
            for k, d in enumerate((20, 4, -6, -40)):
                dd = d + tint[i] + (-14 if e == 0 and k in (1, 2) else 0) + (-10 if k == 3 and e in (1, 7) else 0)
                im.putpixel((x, row * 4 + k), _c(c, dd + r.randint(-3, 3)))
    return im


def ashlar(c, seed=2):
    r = random.Random(seed); im = Image.new("RGBA", (16, 16))
    for y0, h, joints in ((0, 8, (15,)), (8, 8, (7,))):
        tints = [r.randint(-7, 7) for _ in range(2)]
        for x in range(16):
            i = sum(1 for j in joints if x > j) % len(tints)
            for y in range(y0, y0 + h):
                d = tints[i] + r.randint(-4, 4)
                if y == y0 + h - 1 or x in joints: d = -18
                elif y == y0: d += 8
                im.putpixel((x, y), _c(c, d))
    return im


def plaster(c, seed=3):
    r = random.Random(seed); im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16): im.putpixel((x, y), _c(c, r.choice((-5, -2, 0, 0, 0, 2, 4)) - (10 if r.random() < .03 else 0)))
    return im


def timber(kind, c, beam, seed=4):
    im = plaster(c, seed); r = random.Random(seed + 9)
    def px(x, y, edge=False):
        if 0 <= x < 16 and 0 <= y < 16: im.putpixel((x, y), _c(beam, (-12 if edge else 6) + r.randint(-4, 4)))
    for d in "ld":
        if d in kind:
            for i in range(16):
                y = 15 - i if d == "l" else i
                px(i, y - 1, True); px(i, y); px(i, y + 1, True)
    if "p" in kind:
        for y in range(16):
            px(0, y); px(1, y, True); px(15, y); px(14, y, True)
    if "r" in kind:
        for x in range(16):
            px(x, 0); px(x, 1, True); px(x, 15); px(x, 14, True)
    if kind == "pr":
        for a in (0, 15):
            for b in (0, 15): im.putpixel((a, b), _c(beam, 34))                      # drevené kolíky v rohoch
    return im


def shutter(c, metal, seed=5):
    r = random.Random(seed); im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            d = -24 if x % 4 == 3 else r.randint(-5, 5) + (8 if x % 4 == 0 else 0)
            im.putpixel((x, y), _c(c, d))
    for y in (3, 12):
        for x in range(16): im.putpixel((x, y), _c(metal, r.randint(-6, 6)))
        im.putpixel((2, y), _c(metal, 40)); im.putpixel((13, y), _c(metal, 40))
    for x, y in ((7, 6), (8, 6), (6, 7), (7, 7), (8, 7), (9, 7), (7, 8), (8, 8)): im.putpixel((x, y), (0, 0, 0, 0))
    for x in range(16): im.putpixel((x, 0), _c(c, -30)); im.putpixel((x, 15), _c(c, -30))
    return im


def door(c, metal, top, seed=6):
    im = shutter(c, metal, seed + top)
    for x, y in ((7, 6), (8, 6), (6, 7), (7, 7), (8, 7), (9, 7), (7, 8), (8, 8)): im.putpixel((x, y), _c(c, 0))
    for y in range(16): im.putpixel((0, y), _c(c, -36)); im.putpixel((15, y), _c(c, -36))
    if top:
        for y in range(5, 11):
            for x in range(5, 11): im.putpixel((x, y), _c(metal, -10) if x in (6, 9) or y in (4, 11) else (0, 0, 0, 0))
        for x in range(4, 12): im.putpixel((x, 4), _c(metal, 10)); im.putpixel((x, 11), _c(metal, 10))
        for y in range(4, 12): im.putpixel((4, y), _c(metal, 10)); im.putpixel((11, y), _c(metal, 10))
    else:
        for x, y in ((12, 1), (13, 1), (12, 2), (13, 2)): im.putpixel((x, y), _c(metal, 46))
    return im


def leaded(c, seed=7):
    im = Image.new("RGBA", (16, 16), c + (64,))
    for y in range(16):
        for x in range(16):
            if (x + y) % 6 == 0 or (x - y) % 6 == 0: im.putpixel((x, y), (52, 54, 60, 255))
            elif (x * 7 + y * 3) % 11 == 0: im.putpixel((x, y), c + (110,))
            if x in (0, 15) or y in (0, 15): im.putpixel((x, y), (40, 42, 48, 255))
    return im


def textures(t):
    """Nové bloky zamerania: názov → obrázok 16 × 16."""
    out = {"skridla": tile(t["roof"]), "kvadre": ashlar(t["stone"]), "omietka": plaster(t["plaster"]), "okenica": shutter(t["shutter"], t["metal"]),
           "dvere_hore": door(t["shutter"], t["metal"], 1), "dvere_dole": door(t["shutter"], t["metal"], 0), "sklo": leaded(t["glass"])}
    for k in FRAME: out["hrazda_" + k] = timber(k, t["plaster"], t["beam"])
    return out


def themed_build(key, rel):
    THEME.clear(); THEME.update(Z[key]); THEME["tid"] = TID[key]
    import kontrola
    best = None
    for mode in ("auto", "lower", "zero", None):                # výšku terénu vyberie kontrola: kde sa dá z ulice dostať najďalej
        if mode is None: mode = best[1]
        for store in (kit.blocks, kit.boxes, kit.views, kit.dug, kit.lights, kit.entities): store.clear()
        mc.GROUND = mode
        mc.build(rel + ".blueprint")
        if best and mode == best[1] and len(best) == 3: break
        r = kontrola.audit(kit.blocks, fix=False)
        score = (r["dostupne"], r["postele_ok"] + r["pult_ok"])
        if not best or score > best[0]: best = (score, mode)
        if mode == "zero": best = best + (1,)
    REPORT.update(kontrola.audit(kit.blocks)); REPORT["teren"] = mc.GROUND


for key, t in Z.items():
    a = "alt" if t.get("alt") else ""
    kinds = [(f"{t['pack']}/fundamentals/{a}residence3", "Dom"), (f"{t['pack']}/fundamentals/{a}residence5", "Veľký dom"), (f"{t['pack']}/fundamentals/{a}townhall5", "Radnica")] + list(t["extra"])
    for i, (rel, kname) in enumerate(kinds):
        if not (mc.ROOT / (rel + ".blueprint")).exists(): print("chýba", rel); continue
        vid = f"{key}_{i + 1}"
        VENUES[vid] = dict(id=vid, kind=kname, tier=i + 1, name=f"{kname} – {t['name']}", size="", blocks=[], note=f"Tvar podľa MineColonies ({rel.split('/')[0]}).", fn=lambda key=key, rel=rel: themed_build(key, rel))

if __name__ == "__main__":
    import sys
    out = Path(sys.argv[1]); out.mkdir(parents=True, exist_ok=True)
    for key, t in Z.items():
        for n, im in textures(t).items(): im.resize((96, 96), Image.NEAREST).save(out / f"{key}_{n}.png")
