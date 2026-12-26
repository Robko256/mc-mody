#!/usr/bin/env python3
"""Zapíše modely kasína z `bloky.cjs` do modu: textúra, OBJ, model a stavy bloku (docs/economy/59).

Blok je mriežka šírka × hĺbka × výška; celý model nesie jedna bunka (stred spodného radu vpredu dole), ostatné sú neviditeľné časti.
Rozmery musia sedieť s Java `content/CasinoBlock.Piece`. Použitie: python3 tools/art/kasino/bloky.py <výstup bloky.cjs>"""
import json, sys
from pathlib import Path
from PIL import Image

RES = Path(__file__).resolve().parents[3] / "economy/src/main/resources/assets/realms_economy"
NS = "realms_economy:block/casino/"
#        šírka, hĺbka, výška, modely (druhý = otvorené)
PIECES = {"roulette": (5, 2, 1, ["roulette"]), "blackjack": (3, 2, 1, ["blackjack"]), "poker": (5, 3, 1, ["poker"]), "slots": (1, 1, 2, ["slots"]), "slots_citrus": (1, 1, 2, ["slots_citrus"]),
          "slots_grape": (1, 1, 2, ["slots_grape"]), "slots_gold": (1, 1, 2, ["slots_gold"]), "desk": (5, 1, 3, ["desk"]), "stool": (1, 1, 1, ["stool"]), "gate": (5, 1, 5, ["gate", "gate_open"]),
          "wheel": (7, 7, 1, ["wheel"]), "crest": (1, 1, 1, ["crest"]), "fortune": (1, 1, 4, ["fortune"]), "throne": (3, 2, 4, ["throne"]), "candelabra": (1, 1, 3, ["candelabra"]), "chips": (1, 1, 1, ["chips"]),
          "shelf": (5, 1, 4, ["shelf"]), "bar": (5, 1, 1, ["bar"]), "sofa": (3, 1, 1, ["sofa"]), "sofa_plum": (3, 1, 1, ["sofa_plum"]), "sign": (1, 1, 1, ["sign"]), "luster": (1, 1, 1, ["luster"]),
          "luster_violet": (1, 1, 1, ["luster_violet"])}
# Pohyblivé časti kreslí client/CasinoRenderer ako model predmetu.
ROTORS = ["roulette_rotor", "wheel_rotor"]
TURN = {"south": 0, "west": 90, "north": 180, "east": 270}


def main(src):
    md, tx = RES / "models/block/casino", RES / "textures/block/casino"
    for d in (md, tx): d.mkdir(parents=True, exist_ok=True)
    dump = lambda p, o: p.write_text(json.dumps(o, separators=(",", ":")) + "\n")
    (md / "casino.mtl").write_text("newmtl t\nKa 0 0 0\nKd 1 1 1\nmap_Kd #t\n")
    dump(md / "part.json", {"textures": {"particle": "minecraft:block/dark_oak_planks"}, "elements": []})
    for name, (w, d, h, models) in [*PIECES.items(), *((r, (1, 1, 1, [r])) for r in ROTORS)]:
        for m in models:
            if not (src / f"{m}.size").exists(): continue
            size = tuple(map(int, (src / f"{m}.size").read_text().split()))
            im = Image.frombytes("RGBA", size, (src / f"{m}.rgba").read_bytes())
            solid = Image.new("RGBA", size, (63, 36, 24, 255)); solid.alpha_composite(im)
            solid.convert("RGB").quantize(256, dither=Image.Dither.NONE).save(tx / f"{m}.png")
            lines = (src / f"{m}.obj").read_text().splitlines()
            if d % 2 == 0:                                        # párna hĺbka: stred kusa je na hranici dvoch radov
                lines = [f"v {a} {b} {float(c) + .5:.4f}" if l.startswith("v ") else l for l in lines for _, a, b, c in [l.split() if l.startswith("v ") else ("", "", "", "0")]]
            (md / f"{m}.obj").write_text("\n".join(lines) + "\n")
            dump(md / f"{m}.json", {"loader": "neoforge:obj", "model": f"realms_economy:models/block/casino/{m}.obj", "flip_v": False, "emissive_ambient": False, "ambientocclusion": False, "texture_size": list(size),
                                    "textures": {"t": NS + m, "particle": NS + m}})
        if name in ROTORS:
            dump(RES / f"items/casino_{name}.json", {"model": {"type": "minecraft:model", "model": NS + name}})
            continue
        var, core = {}, (d - 1) // 2 * w + w // 2
        for f, y in TURN.items():
            for part in range(w * d * h):
                for i, m in enumerate(models):
                    key = [f"facing={f}"] + ([f"open={'true' if i else 'false'}"] if len(models) > 1 else []) + ([f"part={part}"] if w * d * h > 1 else [])
                    var[",".join(key)] = {"model": NS + (m if part == core else "part"), **({"y": y} if y else {})}
        dump(RES / f"blockstates/casino_{name}.json", {"variants": var})


if __name__ == "__main__": main(Path(sys.argv[1]))
