"""Obrázky katalógu stavieb v hre zo skutočných snímok (REVIEW_SCENE=stavby tools/review/capture.sh civilization sk_sk).

Použitie: python3 -I tools/art/civ/katalog.py <koreň repozitára> [priečinok so snímkami]
Výstup: civilization/.../textures/gui/stavby/<zameranie>_<druh>.png (352 × 168, paleta 128 farieb).
"""
import json
import sys
from pathlib import Path

from PIL import Image, ImageOps

W, H = 352, 168


def main(root: Path, src: Path | None = None):
    src = src or root / "civilization/build/review-captures/sk_sk"
    out = root / "civilization/src/main/resources/assets/realms_civilization/textures/gui/stavby"
    out.mkdir(parents=True, exist_ok=True)
    shots = [s for s in json.loads((src / "captures.json").read_text(encoding="utf-8"))["shots"] if s["name"].startswith("stavby/")]
    for s in shots:
        im = Image.open(src / s["file"]).convert("RGB")
        if "_house_" in s["name"] or s["name"].endswith(("_m", "_b", "_baths", "_arena")):
            # Domy a verejné budovy sú vysoké: berie sa celá výška snímky, okolie po stranách sa zrkadlovo doplní.
            side = (im.height * W // H - im.width) // 2
            wide = Image.new("RGB", (im.width + 2 * side, im.height))
            wide.paste(im, (side, 0))
            wide.paste(ImageOps.mirror(im.crop((0, 0, side, im.height))), (0, 0))
            wide.paste(ImageOps.mirror(im.crop((im.width - side, 0, im.width, im.height))), (side + im.width, 0))
            im = wide.resize((W, H), Image.LANCZOS)
        else:
            w = im.width * 7 // 8
            h = w * H // W
            x, y = (im.width - w) // 2, (im.height - h) // 2
            im = im.crop((x, y, x + w, y + h)).resize((W, H), Image.LANCZOS)
        im.quantize(128, dither=Image.Dither.NONE).save(out / (s["name"].split("/")[1] + ".png"))
    print(len(shots), "obrázkov")


if __name__ == "__main__":
    main(Path(sys.argv[1]), Path(sys.argv[2]) if len(sys.argv) > 2 else None)
