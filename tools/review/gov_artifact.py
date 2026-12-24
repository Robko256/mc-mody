#!/usr/bin/env python3
"""Náhľad míľnika Governance pre zakladateľa zo skutočných snímok hry (tools/review/capture.sh governance sk_sk).

Použitie: python3 -I tools/review/gov_artifact.py <priečinok snímok> <výstup> "<titulok>" "<zhrnutie>" [sekcia,sekcia]
"""
import html
import json
import sys
from pathlib import Path

from PIL import Image

SECTIONS = [
    ("vojaci", "Vojaci vo svete (nové)", ["svet/vojaci", "svet/jazdec", "svet/armady", "svet/bitka"]),
    ("mapa", "Mapa: územie, provincie, vojsko a vojna (nové)", ["gui/mapa", "gui/mapa_zaber", "gui/mapa_cela", "gui/mapa_vztahy", "gui/provincia_nova", "gui/provincia", "gui/vojsko_nabor", "gui/vojsko", "gui/vojsko_zakon", "gui/vojna", "gui/mapa_vojna", "gui/mier", "block/map_table"]),
    ("stabilita", "Stabilita: krízy, prevraty, tajná služba, podsvetie a rody", ["gui/pokoj", "gui/strajk", "gui/prevrat", "gui/po_krize", "gui/sprisahanie", "gui/sluzba", "gui/sluzba_krajina", "gui/podsvetie", "gui/rody", "gui/rod_vlastny", "gui/rod_sobas", "gui/slachta_zakon", "block/alarm_bell"]),
    ("svet", "Svet: susedné krajiny a majetok štátu", ["gui/krajiny", "gui/zmluva_ponuka", "gui/zmluva_plati", "gui/dar", "gui/spolok_zalozenie", "gui/spolok", "gui/majetok_akcie", "gui/majetok_fond", "gui/majetok_dlhopisy", "gui/embargo", "gui/obchod_clo", "block/globe"]),
    ("zakulisie", "Zákulisie: korupcia, lobing a vyšetrovanie", ["gui/lobing", "gui/uplatky", "gui/uplatky_kupene", "gui/zakazky", "gui/pokladnica_pre_seba", "gui/vysetrovanie", "gui/vysetrovanie_cudzie", "gui/vysetrovanie_zakon", "gui/lobing_zakon", "block/archive"]),
    ("financie", "Dane, rozpočet a súd", ["gui/pokladnica", "gui/dane", "gui/dane_pravidla", "gui/rozpocet", "gui/sud_spory", "gui/sud_zaloba", "gui/sud_caka", "gui/imperator", "block/treasury"]),
    ("politika", "Politika", ["gui/strana_nova", "gui/strany", "gui/kampan", "gui/vysledky", "gui/vysledky_hlava", "gui/vlada", "gui/zakony", "gui/zakon_vysledok", "gui/obcania", "gui/ustava_volby", "block/ballot_box"]),
    ("zalozenie", "Založenie štátu", ["gui/zalozenie_vlada", "gui/zalozenie_system", "gui/zalozenie_vlajka", "gui/zalozenie_zhrnutie"]),
    ("sprava", "Správa štátu", ["gui/stat", "gui/ustava", "gui/ustava_forma", "gui/rada", "gui/rada_vysledok", "gui/urady", "gui/vlajka"]),
    ("bloky", "Bloky a predmety", ["block/state_desk", "block/judge_bench", "block/charter_stand", "block/state_flag", "inventory"]),
]
STYLE = """
:root{color-scheme:light dark;--bg:light-dark(#fff,#1a1213);--ink:light-dark(#24171a,#f4e9e6);--mute:light-dark(#6d5557,#bda6a6);--band:#7e1f2b}
:root[data-theme=light]{color-scheme:light}:root[data-theme=dark]{color-scheme:dark}
*{box-sizing:border-box;min-width:0}html{scroll-padding-top:16px}
body{margin:0;background:var(--bg);color:var(--ink);font:16px/1.55 Inter,system-ui,sans-serif;overflow-x:clip}
header{background:var(--band);color:#fff}header>div,main,nav{max-width:1240px;margin:0 auto;padding:0 16px}
header>div{padding-top:26px;padding-bottom:22px}h1{font:700 clamp(32px,5vw,50px)/1.05 'Source Serif 4',Georgia,serif;margin:0 0 10px;text-wrap:balance}
header p{max-width:68ch;margin:0}.hero{width:100%;display:block;max-height:62vh;object-fit:cover}
nav{display:flex;gap:18px;overflow-x:auto;padding-top:12px;padding-bottom:12px}nav a{color:var(--ink);white-space:nowrap;padding:10px 0}
h2{font:700 28px/1.1 'Source Serif 4',Georgia,serif;margin:30px 0 14px}
.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,460px),1fr));gap:18px}
figure{margin:0}img{width:100%;display:block}figcaption{font-size:14px;color:var(--mute);padding-top:6px}main{padding-bottom:48px}
"""


def main():
    src, out, title, summary = Path(sys.argv[1]), Path(sys.argv[2]), html.escape(sys.argv[3]), html.escape(sys.argv[4])
    sections = [x for x in SECTIONS if len(sys.argv) < 6 or x[0] in sys.argv[5].split(",")]
    (out / "img").mkdir(parents=True, exist_ok=True)
    data = json.loads((src / "captures.json").read_text(encoding="utf-8"))
    shots = {s["name"]: s for s in data["shots"]}

    def figure(name):
        s = shots[name]
        im = Image.open(src / s["file"]).convert("RGB")
        if name.startswith("gui/"):
            im = im.crop((190, 50, 1090, 650))
        elif name.startswith("block/"):
            im = im.crop((240, 60, 1040, 660))
        elif name == "inventory":
            im = im.crop((420, 170, 860, 550))
        file = name.replace("/", "_") + ".jpg"
        im.save(out / "img" / file, "JPEG", quality=88)
        cap = html.escape(s["title"])
        return f'<figure><img loading="lazy" src="img/{file}" alt="{cap}"><figcaption>{cap}</figcaption></figure>'

    parts = "".join(f'<section id="{i}"><h2>{h}</h2><div class="grid">{"".join(map(figure, names))}</div></section>' for i, h, names in sections)
    figure("svet/sien")
    nav = "".join(f'<a href="#{i}">{h}</a>' for i, h, _ in sections)
    (out / "index.html").write_text(f"""<!DOCTYPE html><html lang="sk"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>{title}</title>
<link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;600&family=Source+Serif+4:wght@700&display=swap" rel="stylesheet">
<style>{STYLE}</style></head><body>
<header><div><h1>{title}</h1><p>{summary}</p></div></header>
<img class="hero" src="img/svet_sien.jpg" alt="{html.escape(shots['svet/sien']['title'])}">
<nav>{nav}</nav><main>{parts}</main></body></html>""", encoding="utf-8")
    print(out / "index.html", len(shots), "snímok, chyby:", data["errors"])


if __name__ == "__main__":
    main()
