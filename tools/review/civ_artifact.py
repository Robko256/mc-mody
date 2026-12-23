#!/usr/bin/env python3
"""Náhľad míľnika Civilization pre zakladateľa: screenshoty SK/EN z tools/review/capture.sh -> priečinok s index.html + JPEG.

Použitie: python3 tools/review/civ_artifact.py <captures_dir> <out_dir> "<titulok>" "<zhrnutie>"
captures_dir obsahuje sk_sk/ a en_us/ (captures.json + PNG). GUI snímky sa orežú na okno, SK a EN vedľa seba.
"""
import html
import json
import sys
from pathlib import Path

from PIL import Image

GUI_BOX = (368, 130, 912, 590)  # okno 256×214 pri gui_scale 2 v strede 1280×720 + okraj

SECTIONS = [
    ("osada", "Založenie osady", ["world/founded", "world/founders"]),
    ("radnica", "Radnica: prehľad, obyvatelia, sklad", None),  # všetky GUI
    ("noc", "Noc a vzhľady obyvateľov", ["world/night", "world/skins"]),
    ("bloky", "Bloky a predmety", ["block/", "inventory"]),
]


def load(cap: Path, lang: str):
    d = json.loads((cap / lang / "captures.json").read_text(encoding="utf-8"))
    return {s["name"]: s for s in d["shots"]}, d.get("errors", [])


def jpg(src: Path, dst: Path, crop=None, width=None):
    im = Image.open(src).convert("RGB")
    if crop:
        im = im.crop(crop)
    if width and im.width > width:
        im = im.resize((width, round(im.height * width / im.width)))
    im.save(dst, "JPEG", quality=86)


def main():
    cap, out, title, summary = Path(sys.argv[1]), Path(sys.argv[2]), sys.argv[3], sys.argv[4]
    out.mkdir(parents=True, exist_ok=True)
    (out / "img").mkdir(exist_ok=True)
    sk, sk_err = load(cap, "sk_sk")
    en, en_err = load(cap, "en_us")
    parts = []
    for sid, head, prefixes in SECTIONS:
        if prefixes is None:
            names = [n for n, s in sk.items() if s["kind"] == "gui"]
        else:
            names = [n for n in sk if any(n == p or (p.endswith("/") and n.startswith(p)) for p in prefixes)]
        cards = []
        for n in names:
            s = sk[n]
            base = n.replace("/", "_")
            if s["kind"] == "gui" and n in en:
                jpg(cap / "sk_sk" / s["file"], out / "img" / f"{base}_sk.jpg", GUI_BOX)
                jpg(cap / "en_us" / en[n]["file"], out / "img" / f"{base}_en.jpg", GUI_BOX)
                cards.append(f'<figure class="gui"><div class="pair"><img src="img/{base}_sk.jpg" alt="SK"><img src="img/{base}_en.jpg" alt="EN"></div>'
                             f'<figcaption>{html.escape(s["title"])} <small>SK · EN</small></figcaption></figure>')
            else:
                small = n.startswith("block/")
                jpg(cap / "sk_sk" / s["file"], out / "img" / f"{base}.jpg", None, 640 if small else 1280)
                cls = "small" if small else "wide"
                cards.append(f'<figure class="{cls}"><img src="img/{base}.jpg" alt=""><figcaption>{html.escape(s["title"])}</figcaption></figure>')
        parts.append(f'<section id="{sid}"><h2>{html.escape(head)}</h2><div class="grid">{"".join(cards)}</div></section>')
    errs = sk_err + en_err
    nav = "".join(f'<a href="#{sid}">{html.escape(h)}</a>' for sid, h, _ in SECTIONS)
    page = f"""<!DOCTYPE html><html lang="sk"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>{html.escape(title)}</title>
<meta name="claude:search" content="Náhľad míľnika modu pre Minecraft so skutočnými snímkami z hry. Ukazuje založenie osady, obrazovku radnice v slovenčine a angličtine, obyvateľov, noc v posteliach a nové bloky.">
<link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;600&family=Inter+Tight:wght@700&display=swap" rel="stylesheet">
<style>
:root{{color-scheme:light dark;--bg:light-dark(#f6f3ec,#15140f);--ink:light-dark(#1d1b16,#f1ede2);--mute:light-dark(#6b6558,#aaa290);--band:#2f4a2a;--acc:#e0b84a}}
:root[data-theme=light]{{color-scheme:light}}:root[data-theme=dark]{{color-scheme:dark}}
*{{box-sizing:border-box;min-width:0}}body{{margin:0;background:var(--bg);color:var(--ink);font:16px/1.55 Inter,system-ui,sans-serif;overflow-x:clip}}
header{{background:var(--band);color:#f4efe0;padding:28px 16px 20px}}header>div,main,nav{{max-width:1240px;margin:0 auto}}
h1{{font:700 clamp(30px,5vw,48px)/1.05 'Inter Tight',Inter,sans-serif;margin:0 0 10px}}header p{{max-width:70ch;margin:0 0 14px}}
.hero{{width:100%;border-radius:6px;display:block;margin-top:8px}}
nav{{display:flex;gap:16px;overflow-x:auto;padding:12px 16px}}nav a{{color:var(--ink);white-space:nowrap}}
main{{padding:0 16px 40px}}h2{{font:700 26px/1.1 'Inter Tight',Inter,sans-serif;margin:28px 0 12px}}
.grid{{display:grid;grid-template-columns:repeat(auto-fill,minmax(min(100%,520px),1fr));gap:16px}}
.grid .small{{max-width:420px}}figure{{margin:0}}img{{width:100%;display:block;border-radius:4px}}
.pair{{display:grid;grid-template-columns:minmax(0,1fr) minmax(0,1fr);gap:6px}}figcaption{{font-size:14px;color:var(--mute);margin-top:6px}}
.ok{{color:var(--acc);font-weight:600}}
</style></head><body>
<header><div><h1>{html.escape(title)}</h1><p>{summary}</p>
<p class="ok">Snímky: SK {len(sk)}, EN {len(en)} · chyby snímania: {len(errs)}</p>
<img class="hero" src="img/world_founded.jpg" alt="Založená osada"></div></header>
<nav>{nav}</nav><main>{"".join(parts)}</main></body></html>"""
    (out / "index.html").write_text(page, encoding="utf-8")
    print(out / "index.html", len(sk), len(en), "chyby", errs)


if __name__ == "__main__":
    main()
