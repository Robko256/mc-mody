#!/usr/bin/env python3
"""Náhľad míľnika Civilization pre zakladateľa zo skutočných snímok hry (tools/review/capture.sh civilization sk_sk).

Použitie: python3 -I tools/review/civ_artifact.py <priečinok snímok osady> <priečinok snímok stavieb> <výstup> "<titulok>" "<zhrnutie>"
Priečinky obsahujú captures.json + PNG; výstup je index.html a img/*.jpg.
"""
import html
import json
import sys
from pathlib import Path

from PIL import Image

SECTIONS = [
    ("postup", "Od plánu po hotový dom", ["svet/nahlad", "svet/nahlad_zle", "svet/stavba", "svet/svah"]),
    ("mesto", "Mesto po prvých stavbách", ["svet/namestie", "svet/noc"]),
    ("vnutri", "Vnútri budov", ["vnutri/"]),
    ("obrazovky", "Obrazovky", ["gui/"]),
    ("bloky", "Nové bloky a predmety", ["block/", "inventory"]),
]
# Míľnik C3 (scéna praca) má vlastné poradie snímok.
WORK = [
    ("praca", "Práca vonku", ["svet/pole", "svet/vinic", "svet/pastvina", "svet/les", "svet/lesovna", "svet/krcma"]),
    ("vnutri", "Vnútri budov", ["vnutri/"]),
    ("obrazovky", "Obrazovky", ["gui/"]),
    ("bloky", "Nové bloky a predmety", ["block/", "inventory"]),
]
# Cesty a štýl Hlavné mesto (scéna mesto).
ROADS = [
    ("cesty", "Ulice a námestie", ["svet/infra_"]),
    ("vnutri", "Vnútri budov", ["vnutri/"]),
    ("obrazovky", "Obrazovky", ["gui/"]),
    ("bloky", "", []),
]
# Ľudia a rodiny, C4 (scéna rodiny).
PEOPLE = [
    ("ludia", "Ľudia", ["svet/ludia_", "svet/rodina"]),
    ("zivot", "Život v osade", ["svet/svadba", "svet/cintorin", "svet/lavicka", "svet/rodiny_mesto"]),
    ("vnutri", "Vnútri budov", ["vnutri/"]),
    ("obrazovky", "Obrazovky", ["gui/"]),
    ("bloky", "", []),
]
# Remeslá a kuriéri, C5 (scéna remesla alebo dielne).
CRAFT = [
    ("remesla", "Remeselníci a kuriéri", ["svet/remeselnici", "svet/kurieri", "svet/bana", "svet/remesla_mesto"]),
    ("vnutri", "Vnútri budov", ["vnutri/"]),
    ("obrazovky", "Obrazovky", ["gui/"]),
    ("bloky", "Nové bloky", ["block/"]),
]
# Peniaze osady, C6 (scéna peniaze).
MONEY = [
    ("peniaze", "Tržnica, pokladnica a ľudia", ["svet/trznica", "svet/pokladnica", "svet/obchodnici"]),
    ("vnutri", "Vnútri budov", ["vnutri/"]),
    ("obrazovky", "Obrazovky", ["gui/"]),
    ("bloky", "Nové bloky", ["block/"]),
]
# Viac sídiel, C8 (scéna sidla).
REALM = [
    ("sidla", "Sídla", ["svet/dedina", "svet/zakladna", "svet/portal"]),
    ("vnutri", "", []),
    ("obrazovky", "Obrazovky", ["gui/"]),
    ("bloky", "", []),
]
# Inštitúcie a háčiky, C9 (scéna haciky).
HOOKS = [
    ("mesto", "Prístav a mesto", ["svet/pristav", "svet/institucie"]),
    ("vnutri", "Vnútri budov", ["vnutri/"]),
    ("obrazovky", "Obrazovky", ["gui/"]),
    ("bloky", "", []),
]
# Mesto a správa, C7 (scéna sprava).
CITY = [
    ("mesto", "Mesto s hradbami", ["svet/brana", "svet/ochodza", "svet/straze", "svet/stvrt", "svet/straznica", "svet/vlastna"]),
    ("vnutri", "Vnútri budov", ["vnutri/"]),
    ("obrazovky", "Obrazovky", ["gui/"]),
    ("bloky", "Nové bloky", ["block/"]),
]
# Podsvetie, P2 (scéna vecer); videá z tools/review/video.sh.
DEN = [
    ("palac", "Kamenný palác", ["svet/palac_vecer", "svet/sala", "svet/tanec", "svet/publikum"]),
    ("vnutri", "Pivnica", ["vnutri/"]),
    ("obrazovky", "Obrazovky", ["gui/"]),
    ("bloky", "", []),
]
FOCUS = [("capital", "Hlavné"), ("trade", "Obchodné"), ("finance", "Finančné"), ("university", "Univerzitné"), ("harbor", "Námorné"), ("craft", "Remeselné"), ("industry", "Výrobné")]
KINDS = [("house", "Malý dom"), ("large_house", "Rodinný dom"), ("builder", "Stavebný úrad"), ("warehouse", "Sklad"), ("town_hall", "Radnica"),
         ("farm", "Statok"), ("forester", "Lesovňa"), ("kitchen", "Kuchyňa"), ("brewery", "Pivovar"), ("tavern", "Krčma"),
         ("school", "Škola"), ("infirmary", "Ošetrovňa"), ("cemetery", "Cintorín"),
         ("sawmill", "Píla"), ("smithy", "Kováčňa"), ("masonry", "Kamenárstvo"), ("bakery", "Pekáreň"), ("mine", "Baňa"), ("market", "Tržnica"), ("treasury", "Pokladnica"), ("guardhouse", "Strážnica"), ("palace", "Kamenný palác"),
         ("port", "Prístav"), ("shipyard", "Lodenica"), ("church", "Kostol"), ("academy", "Fakulta"), ("office", "Úrad")]
STYLE = """
:root{color-scheme:light dark;--bg:light-dark(#fff,#1b1512);--ink:light-dark(#241a14,#f4ebe0);--mute:light-dark(#6d5c50,#b9a898);--roof:#a5301f;--line:light-dark(#e4d9cc,#3a2e27)}
:root[data-theme=light]{color-scheme:light}:root[data-theme=dark]{color-scheme:dark}
*{box-sizing:border-box;min-width:0}html{scroll-padding-top:16px}
body{margin:0;background:var(--bg);color:var(--ink);font:16px/1.55 Inter,system-ui,sans-serif;overflow-x:clip}
header{background:var(--roof);color:#fff}header>div,main,nav{max-width:1240px;margin:0 auto;padding:0 16px}
header>div{padding-top:26px;padding-bottom:22px}h1{font:700 clamp(32px,5vw,50px)/1.05 'Source Serif 4',Georgia,serif;margin:0 0 10px;text-wrap:balance}
header p{max-width:68ch;margin:0}.hero{width:100%;display:block;max-height:62vh;object-fit:cover}
nav{display:flex;gap:18px;overflow-x:auto;padding-top:12px;padding-bottom:12px}nav a{color:var(--ink);white-space:nowrap;padding:10px 0}
h2{font:700 28px/1.1 'Source Serif 4',Georgia,serif;margin:30px 0 14px}h3{font-size:17px;margin:20px 0 8px}
.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,460px),1fr));gap:18px}
.five{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,210px),1fr));gap:10px}
figure{margin:0}img,video{width:100%;display:block}figcaption{font-size:14px;color:var(--mute);padding-top:6px}main{padding-bottom:48px}
"""


def load(d: Path):
    return json.loads((d / "captures.json").read_text(encoding="utf-8"))


def main():
    town, houses, out, title, summary = Path(sys.argv[1]), Path(sys.argv[2]), Path(sys.argv[3]), sys.argv[4], sys.argv[5]
    (out / "img").mkdir(parents=True, exist_ok=True)
    data = load(town)
    shots = {s["name"]: s for s in data["shots"]}

    def figure(folder, s, width=1280):
        im = Image.open(folder / s["file"]).convert("RGB")
        if s["name"].startswith("gui/"):
            im = im.crop((220, 90, 1060, 640))
        elif s["name"].startswith("stavby/"):
            im = im.crop((160, 90, 1120, 630))
        elif s["name"] == "inventory":
            im = im.crop((420, 170, 860, 550))
        if im.width > width:
            im = im.resize((width, round(im.height * width / im.width)), Image.LANCZOS)
        name = s["name"].replace("/", "_") + ".jpg"
        im.save(out / "img" / name, "JPEG", quality=86)
        return name

    def card(folder, s, caption, width=1280):
        return f'<figure><img loading="lazy" src="img/{figure(folder, s, width)}" alt="{html.escape(caption)}"><figcaption>{html.escape(caption)}</figcaption></figure>'

    parts = []
    sections = HOOKS if "svet/pristav" in shots else REALM if "svet/dedina" in shots else DEN if "svet/palac_vecer" in shots else CITY if "svet/mesto_hradby" in shots else MONEY if "svet/trh_mesto" in shots else WORK if "svet/pole" in shots else PEOPLE if "svet/rodina" in shots else CRAFT if "svet/remeselnici" in shots else ROADS if "svet/infra_dlazba" in shots else SECTIONS
    for sid, head, prefixes in sections:
        names = [n for p in prefixes for n in shots if n == p or p.endswith(("/", "_")) and n.startswith(p)]
        parts.append(f'<section id="{sid}"><h2>{head}</h2><div class="grid">{"".join(card(town, shots[n], shots[n]["title"]) for n in names)}</div></section>')
    built = {s["name"]: s for s in load(houses)["shots"]}
    rows = "".join(f'<h3>{fn} mesto</h3><div class="five">' + "".join(card(houses, built[f"stavby/{f}_{k}"], kn, 640) for k, kn in KINDS if f"stavby/{f}_{k}" in built) + "</div>" for f, fn in FOCUS if any(f"stavby/{f}_{k}" in built for k, _ in KINDS))
    parts.insert(len(sections) - 3, f'<section id="katalog"><h2>Katalóg stavieb</h2>{rows}</section>')
    clips = sorted((town / "video").glob("*.mp4"))
    if clips:
        names = {"sala": "Celá sála", "podium": "Tanec zblízka", "publikum": "Publikum"}
        for c in clips:
            (out / "img" / c.name).write_bytes(c.read_bytes())
        parts.insert(0, '<section id="video"><h2>Video z hry</h2><div class="grid">' + "".join(f'<figure><video controls loop muted playsinline preload="metadata" src="img/{c.name}#t=1"></video><figcaption>{names.get(c.stem, c.stem)}</figcaption></figure>' for c in sorted(clips, key=lambda c: list(names).index(c.stem) if c.stem in names else 9)) + "</div></section>")
    parts = [p for p in parts if "<figure" in p]
    top = shots.get("svet/pristav") or shots.get("svet/dedina") or shots.get("svet/bylinkaren") or shots.get("svet/palac_vecer") or shots.get("svet/mesto_hradby") or shots.get("svet/trh_mesto") or shots.get("svet/svadba") or shots.get("svet/kurieri") or shots.get("svet/infra_namestie") or shots.get("svet/hlavne_mesto") or shots["svet/mesto"]
    hero = figure(town, top)
    nav = "".join(f'<a href="#{i}">{h}</a>' for i, h in [("video", "Video")] + [(sid, head) for sid, head, _ in sections[:-3]] + [("katalog", "Katalóg"), ("vnutri", "Vnútri"), ("obrazovky", "Obrazovky"), ("bloky", "Bloky")] if any(f'id="{i}"' in p for p in parts))
    (out / "index.html").write_text(f"""<!DOCTYPE html><html lang="sk"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>{html.escape(title)}</title>
<meta name="claude:search" content="Náhľad míľnika modu pre Minecraft so skutočnými snímkami z hry: {html.escape(summary)}">
<link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;600&family=Source+Serif+4:wght@700&display=swap" rel="stylesheet">
<style>{STYLE}</style></head><body>
<header><div><h1>{html.escape(title)}</h1><p>{html.escape(summary)}</p></div></header>
<img class="hero" src="img/{hero}" alt="{html.escape(top['title'])}">
<nav>{nav}</nav><main>{"".join(parts)}</main></body></html>""", encoding="utf-8")
    print(out / "index.html", len(shots), "+", len(built), "snímok, chyby:", data["errors"])


if __name__ == "__main__":
    main()
