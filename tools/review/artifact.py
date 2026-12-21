#!/usr/bin/env python3
"""Vizuálny náhľad míľnika pre zakladateľa: jeden HTML súbor (artefakt v Claude), bez servera a závislostí.

Skladá len skutočné výstupy: screenshoty z Minecraft klienta (tools/review/capture.sh), textúry z assetov,
čísla exportované testami doménovej logiky (build/review-data) a výsledky JUnit/GameTest.
Každý prvok má ID z <modul>/review/ids.json, aby sa dali písať pripomienky ("EC-GUI01.3 – zväčši").

Použitie: python3 -I tools/review/artifact.py economy "Míľnik 1 – peniaze" /mnt/project-files/economy/milnik-1/nahlad.html
"""
import base64
import html
import io
import json
import os
import subprocess
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]


def uri(img, fmt="PNG"):
    buf = io.BytesIO()
    img.convert("RGB" if fmt == "JPEG" else "RGBA").save(buf, fmt, **({"quality": 85} if fmt == "JPEG" else {}))
    return f"data:image/{fmt.lower()};base64," + base64.b64encode(buf.getvalue()).decode()


def esc(s):
    return html.escape(str(s), quote=True)


def main(module, title, out):
    mod = ROOT / module
    ids = json.loads((mod / "review/ids.json").read_text("utf-8"))
    cap_root = mod / "build/review-captures"
    langs = sorted((p.name for p in cap_root.iterdir() if (p / "captures.json").is_file()), key=lambda l: l != "sk_sk")
    cap_dir = cap_root / langs[0]
    caps = json.loads((cap_dir / "captures.json").read_text("utf-8"))
    res = mod / "src/main/resources/assets"
    ns = next(p.name for p in res.iterdir())
    lang = json.loads((res / ns / "lang/sk_sk.json").read_text("utf-8"))
    lang_en = json.loads((res / ns / "lang/en_us.json").read_text("utf-8"))
    commit = subprocess.run(["git", "rev-parse", "--short", "HEAD"], cwd=ROOT, capture_output=True, text=True).stdout.strip()
    shots = caps["shots"]
    # REVIEW_ONLY=city,central_bank_counter → len tieto obrazovky, bez blokov a predmetov (náhľad jednej časti).
    only = [x for x in os.environ.get("REVIEW_ONLY", "").split(",") if x]

    def img(shot, folder=None):
        im = Image.open((folder or cap_dir) / shot["file"])
        s = shot.get("gui_scale", 1)
        if shot.get("gui"):
            g, m = shot["gui"], 34
            box = ((g["x"] - m) * s, (g["y"] - m) * s, (g["x"] + g["w"] + m) * s, (g["y"] + g["h"] + m) * s)
            return im.crop(box), box, s
        if shot["kind"] == "world":
            w, h = im.size
            box = ((w - 760) // 2, 60, (w + 760) // 2, h - 60)
            return im.crop(box), box, s
        return im, (0, 0, im.width, im.height), s

    parts = []
    # ---- bloky
    blocks = {}
    for sh in shots:
        if sh["kind"] == "world":
            blocks.setdefault(sh["subject"], []).append(sh)
    if not only:
        parts.append("<h2>Bloky</h2>")
    for subject, views in ([] if only else blocks.items()):
        name = subject.split(":")[1]
        bid = ids.get(f"block:{name}", "?")
        thumbs = "".join(
            f'<figure><img src="{uri(img(v)[0], "JPEG")}" alt="{esc(v["title"])}"><figcaption>{esc(bid)}.{i + 1} {esc(v["title"])}</figcaption></figure>'
            for i, v in enumerate(views))
        tex = res / ns / f"textures/block/{name}.png"
        texhtml = f'<img class="px" src="{uri(Image.open(tex))}" alt="textúra">' if tex.is_file() else ""
        parts.append(f'<section class="card" id="{esc(bid)}"><h3><span class="id">{esc(bid)}</span> {esc(lang.get(f"block.{ns}.{name}", name))} <span class="muted">· EN: {esc(lang_en.get(f"block.{ns}.{name}", "chýba"))}</span></h3>'
                     f'<div class="views">{thumbs}</div><details><summary>Textúra (zväčšená)</summary>{texhtml}</details></section>')

    # ---- predmety
    if not only:
        parts.append("<h2>Predmety</h2><div class='items'>")
    for key, iid in ([] if only else ids.items()):
        if not key.startswith("item:"):
            continue
        name = key[5:]
        tex = res / ns / f"textures/item/{name}.png"
        if not tex.is_file():
            continue
        parts.append(f'<div class="card item" id="{esc(iid)}"><span class="id">{esc(iid)}</span><img class="px" src="{uri(Image.open(tex))}" alt="">'
                     f'<b>{esc(lang.get(f"item.{ns}.{name}", name))}</b><span class="muted">EN: {esc(lang_en.get(f"item.{ns}.{name}", "chýba"))}</span></div>')
    if not only:
        parts.append("</div>")
    inv = None if only else next((s for s in shots if s["kind"] == "inventory"), None)
    if inv:
        parts.append(f'<figure class="card"><img src="{uri(img(inv)[0])}" alt="inventár"><figcaption>{esc(ids.get("inventory", ""))} Screenshot z hry: predmety modu v inventári (survival)</figcaption></figure>')

    # ---- obrazovky (klikateľné stavy)
    screens = {}
    for lang_code in langs:
        lshots = json.loads((cap_root / lang_code / "captures.json").read_text("utf-8"))["shots"]
        for sh in lshots:
            if sh["kind"] == "gui" and (not only or sh["screen"] in only):
                screens.setdefault((sh["screen"], lang_code), []).append(sh)
    gui_data = {}
    parts.append("<h2>Obrazovky</h2>")
    for (screen, lang_code), states in screens.items():
        gid = ids.get(f"gui:{screen}", "?")
        key = f"{gid}-{lang_code}"
        lang_label = {"sk_sk": "slovenčina", "en_us": "angličtina"}.get(lang_code, lang_code)
        widget_names = ids.get(f"gui:{screen}:widgets", [])
        st = []
        for sh in states:
            im, box, s = img(sh, cap_root / lang_code)
            bw, bh = box[2] - box[0], box[3] - box[1]
            st.append({"state": sh["state"], "title": sh["title"], "from": sh.get("from"), "via_widget": sh.get("via_widget"),
                       "via_action": sh.get("via_action"), "src": uri(im),
                       "widgets": [{"x": (w["x"] * s - box[0]) / bw * 100, "y": (w["y"] * s - box[1]) / bh * 100,
                                    "w": w["w"] * s / bw * 100, "h": w["h"] * s / bh * 100, "text": w["text"], "active": w["active"],
                                    "id": f"{gid}.{i + 1}", "name": widget_names[i] if i < len(widget_names) else ""}
                                   for i, w in enumerate(sh.get("widgets", []))]})
        gui_data[key] = st
        regions = "".join(f'<li><b>{esc(gid)}.{esc(r["id"])}</b> {esc(r["name"])}</li>' for r in ids.get(f"gui:{screen}:regions", []))
        parts.append(f'<section class="card" id="{esc(key)}"><h3><span class="id">{esc(gid)}</span> {esc(lang.get(f"container.{ns}.{screen}", screen))} · {esc(lang_label)}</h3>'
                     f'<p class="muted">Skutočné screenshoty z hry. Klikni na tlačidlo v obrázku alebo použi šípky – prejdeš do stavu, ktorý tlačidlo v hre vyvolá.</p>'
                     f'<div class="gui" data-gui="{esc(key)}"><div class="stage"><img alt=""><div class="hot"></div></div>'
                     f'<div class="side"><div class="nav"><button class="prev">◀</button><span class="pos"></span><button class="next">▶</button></div>'
                     f'<h4 class="st-title"></h4><p class="st-how muted"></p><label><input type="checkbox" class="showids" checked> Zobraziť ID tlačidiel</label>'
                     f'<ul class="wl"></ul><p class="muted">Oblasti obrazovky:</p><ul>{regions}</ul></div></div></section>')

    # ---- mechaniky (čísla z testov)
    data_dir = mod / "build/review-data"
    curves = json.loads((data_dir / "buyback_curves.json").read_text("utf-8")) if (data_dir / "buyback_curves.json").is_file() else None
    scen = json.loads((data_dir / "player_scenario.json").read_text("utf-8")) if (data_dir / "player_scenario.json").is_file() else None
    parts.append("<h2>Mechaniky (čísla z reálneho kódu, test ReviewDataExportTest)</h2>")
    if curves:
        rows = ""
        for c in curves["curves"]:
            p = c["unit_prices"]
            mx = max(p) or 1
            bars = "".join(f'<i style="height:{v / mx * 100:.0f}%" title="{i + 1}. kus: {v} zl."></i>' for i, v in enumerate(p))
            item = c["material"].split(":")[1]
            rows += (f'<tr><td>{esc(item)}</td><td>{c["base_price"]} zl.</td><td>{c["floor_price"]} zl.</td><td>{c["period_limit"]} ks</td>'
                     f'<td>{c["decay_bps"] / 100:.0f} %</td><td>{p[-1]} zl.</td><td><b>{c["cumulative"][-1]} zl.</b></td><td><div class="bars">{bars}</div></td></tr>')
        mid = ids.get("mechanic:buyback", "?")
        parts.append(f'<section class="card" id="{esc(mid)}"><h3><span class="id">{esc(mid)}</span> Výkup surovín centrálnou bankou</h3>'
                     '<p>Cena každého ďalšieho kusu v 7-dňovom období klesá až po dno; limit je na hráča. Hodnoty sú predvolené v configu (ilustračné).</p>'
                     '<table><tr><th>Surovina</th><th>1. kus</th><th>Dno</th><th>Limit / 7 dní</th><th>Pokles</th><th>Posledný kus</th><th>Spolu za limit</th><th>Cena kusu po kusoch</th></tr>'
                     f'{rows}</table></section>')
    if scen:
        rows = "".join(
            f'<tr class="{"ok" if s["ok"] else "bad"}"><td>{s["day"]}</td><td>{esc(s["action"])}</td><td>{"áno" if s["ok"] else ("nie" if s["reason"] in ("", "NONE") else "odmietnuté: " + esc(s["reason"]))}</td>'
            f'<td>{esc(s["detail"])}</td><td>{s["balance"]} zl.</td><td>{s["money_supply"]} zl.</td><td>{s["cash_in_circulation"]} zl.</td></tr>'
            for s in scen["steps"])
        mid = ids.get("mechanic:scenario", "?")
        parts.append(f'<section class="card" id="{esc(mid)}"><h3><span class="id">{esc(mid)}</span> Scenár hráča krok za krokom</h3>'
                     '<table><tr><th>Deň</th><th>Hráč urobí</th><th>Prešlo</th><th>Detail</th><th>Zostatok</th><th>Peniaze vo svete</th><th>Hotovosť v obehu</th></tr>'
                     f'{rows}</table><p class="muted">Kontrolný súčet účtovnej knihy po každom kroku = 0.</p></section>')

    # ---- testy
    total = failed = 0
    fails = []
    for xml in sorted((mod / "build/test-results").glob("**/*.xml")):
        root = ET.parse(xml).getroot()
        for c in root.iter("testcase"):
            total += 1
            if c.find("failure") is not None or c.find("error") is not None:
                failed += 1
                fails.append(f'{c.get("classname")}.{c.get("name")}')
    parts.append(f'<h2>Automatické testy</h2><section class="card"><p class="big {"ok" if not failed else "bad"}">{total - failed}/{total} prešlo</p>'
                 + "".join(f"<p class='bad'>{esc(f)}</p>" for f in fails) + "<p class='muted'>JUnit (logika) + GameTest (headless Minecraft server).</p></section>")

    page = TEMPLATE.replace("{{TITLE}}", esc(title)).replace("{{COMMIT}}", esc(commit)).replace("{{BODY}}", "\n".join(parts))
    page = page.replace("{{GUI}}", json.dumps(gui_data, ensure_ascii=False).replace("</", "<\\/"))
    Path(out).parent.mkdir(parents=True, exist_ok=True)
    Path(out).write_text(page, "utf-8")
    print("ok", out, Path(out).stat().st_size // 1024, "KB")


TEMPLATE = """<!DOCTYPE html><html lang="sk"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>{{TITLE}}</title>
<meta name="claude:search" content="Vizuálny náhľad míľnika Minecraft modu: skutočné screenshoty blokov, predmetov a obrazovky z hry, klikateľné stavy GUI, čísla mechaník z testov a výsledky automatických testov. Každý prvok má ID na pripomienky.">
<style>
:root{--bg:#16130f;--card:#221d17;--ink:#efe6d6;--mute:#a8987f;--gold:#d9a640;--ok:#7bc47f;--bad:#e2725b}
*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--ink);font:15px/1.5 system-ui,-apple-system,sans-serif}
main{max-width:1180px;margin:auto;padding:28px 18px 80px}h1{margin:0 0 4px;font-size:28px}h2{margin:40px 0 12px;color:var(--gold);font-size:20px}
h3{margin:0 0 12px;font-size:17px}.muted{color:var(--mute);font-size:13px}.card{background:var(--card);border:1px solid #3a3127;border-radius:10px;padding:16px;margin:0 0 16px}
.id{display:inline-block;background:var(--gold);color:#1b1408;font:700 12px/1 ui-monospace,monospace;padding:4px 6px;border-radius:4px;margin-right:6px;cursor:pointer}
.views{display:grid;grid-template-columns:repeat(auto-fill,minmax(200px,1fr));gap:10px}figure{margin:0}figure img{width:100%;max-width:640px;border-radius:6px;display:block}
figcaption{font-size:12px;color:var(--mute);margin-top:4px}.px{image-rendering:pixelated;width:256px;max-width:100%;background:#0006}
.items{display:flex;gap:12px;flex-wrap:wrap}.item{display:flex;flex-direction:column;align-items:center;gap:6px;width:170px}.item .px{width:96px}
.gui{display:grid;grid-template-columns:minmax(0,1fr) 300px;gap:18px}@media(max-width:800px){.gui{grid-template-columns:1fr}}
.stage{position:relative;align-self:start}.stage img{width:100%;image-rendering:pixelated;display:block;border-radius:4px}
.hot a{position:absolute;border:2px solid transparent;border-radius:2px}.hot a.go{cursor:pointer}.hot a:hover{border-color:var(--gold)}
.hot a span{position:absolute;left:-2px;top:-17px;background:var(--gold);color:#1b1408;font:700 10px/1 monospace;padding:2px 3px;border-radius:3px}
.gui:not(.ids) .hot a span{display:none}.nav{display:flex;gap:8px;align-items:center}.nav button{background:#3a3127;color:var(--ink);border:0;border-radius:6px;padding:6px 12px;cursor:pointer}
.wl{padding-left:18px;font-size:13px}table{border-collapse:collapse;width:100%;font-size:13px}td,th{text-align:left;padding:6px 8px;border-bottom:1px solid #3a3127}
tr.bad td{color:var(--bad)}.ok{color:var(--ok)}.bad{color:var(--bad)}.big{font-size:26px;font-weight:700;margin:0}
.bars{display:flex;align-items:flex-end;gap:1px;height:40px;width:220px}.bars i{flex:1;background:var(--gold);min-height:1px}
.how{border-left:3px solid var(--gold);padding:8px 12px;background:#2a231b;border-radius:0 8px 8px 0}
</style></head><body><main>
<h1>{{TITLE}}</h1><p class="muted">Verzia {{COMMIT}} · Minecraft 26.1.2 + NeoForge · screenshoty vytvorené automaticky v cloude (reálny klient, softvérové vykreslenie)</p>
<p class="how">Pripomienky: napíš ID a čo zmeniť, napr. <b>EC-GUI01.5 – text sa nezmestí</b>. Kliknutím na ID ho skopíruješ.</p>
{{BODY}}
</main><script>
const GUI={{GUI}};
document.querySelectorAll('.id').forEach(e=>e.addEventListener('click',()=>navigator.clipboard&&navigator.clipboard.writeText(e.textContent+' – ')));
document.querySelectorAll('.gui').forEach(root=>{
  const st=GUI[root.dataset.gui];let i=0;root.classList.add('ids');
  const img=root.querySelector('.stage img'),hot=root.querySelector('.hot'),wl=root.querySelector('.wl');
  function show(n){i=(n+st.length)%st.length;const s=st[i];img.src=s.src;
    root.querySelector('.pos').textContent=(i+1)+' / '+st.length;root.querySelector('.st-title').textContent=s.title;
    const prev=st.find(x=>x.state===s.from);
    root.querySelector('.st-how').textContent=s.via_action?('Krok: '+s.via_action):(s.via_widget!=null&&prev?('Krok: stlačené tlačidlo „'+prev.widgets[s.via_widget].text+'“'):'Začiatok: hráč otvorí obrazovku');
    hot.replaceChildren();wl.replaceChildren();
    s.widgets.forEach((w,k)=>{const a=document.createElement('a');Object.assign(a.style,{left:w.x+'%',top:w.y+'%',width:w.w+'%',height:w.h+'%'});
      const lab=document.createElement('span');lab.textContent=w.id;a.appendChild(lab);
      const target=st.findIndex(x=>x.from===s.state&&x.via_widget===k);
      a.title=w.id+' '+w.text+(w.active?'':' (neaktívne)');if(target>=0){a.classList.add('go');a.addEventListener('click',()=>show(target));}
      hot.appendChild(a);const li=document.createElement('li');li.textContent=w.id+' '+(w.name||'')+' – „'+w.text+'“'+(w.active?'':' (neaktívne)')+(target>=0?' → '+st[target].title:'');wl.appendChild(li);});}
  root.querySelector('.prev').addEventListener('click',()=>show(i-1));root.querySelector('.next').addEventListener('click',()=>show(i+1));
  root.querySelector('.showids').addEventListener('change',e=>root.classList.toggle('ids',e.target.checked));show(0);});
</script></body></html>"""

if __name__ == "__main__":
    main(*sys.argv[1:4])
