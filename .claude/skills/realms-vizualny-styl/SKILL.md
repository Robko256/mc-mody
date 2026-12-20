---
name: realms-vizualny-styl
description: Vizuálny štýl REALMS a tvorba 3D modelov a textúr (Blockbench headless MCP, Java block modely, PNG). Použi pri každom novom bloku, predmete, ikone alebo modeli.
---

# REALMS – vizuálny štýl a modely

## Štýl
- Stredovek, renesancia, fantasy. Moderná ekonomika ≠ moderný vzhľad: bankomat = kamenný/mosadzný automat s mechanizmom, terminál = ručná pečatná doska, burza = drevená tabuľa s kriedou, trezor = kovaná truhla.
- Kompatibilita s vanilla: 16 texelov na blok (pri 32×32 textúre použi `texture_size` [32,32] a UV v pixeloch Blockbench rozlíšenia), žiadne HD, žiadne gradienty ani fotky.
- Paleta (prvé návrhy): tmavý dub #4A2F1C–#624026, kované železo #484A50–#70747C, mosadz #B08434/#D4A84A, pergamen #E8D9B0, kráľovská modrá #2E3F6E, bordová #6E2430. Svetlo zhora-zľava.
- Geometria: čo najmenej kociek (cieľ ≤ 12 na blok), žiadne rotácie mimo 22,5° krokov, bez mesh v Java blokoch.

## Postup (cloud, bez desktopu)
1. Textúra: deterministický Python generátor v `tools/art/` (pevný seed) → `art/<modul>/<nazov>.png`. Ručné úpravy pixelov ukladaj späť do PNG.
2. Model: MCP server `blockbench` (headless): `bbmodel_create` (format `java_block`, resolution podľa textúry) → `bbmodel_add_texture` (`image`) → `bbmodel_edit` (add_cube s face UV) → `bbmodel_validate`.
3. V .bbmodel nastav texture `namespace`=`realms_<modul>`, `folder`=`block`/`item`, `particle`=true a top-level `parent`=`block/block` (inak export dá zlé cesty a chýba display).
4. Export: `bbmodel_export_java_block` (version 1.21.6) do `assets/realms_<modul>/models/block/`. PNG skopíruj do `textures/block/`.
5. Náhľad: `python3 -I tools/art/preview_model.py <model.json> <png> art/<modul>/<nazov>_preview.png` (CPU; `bbmodel_render` v cloude nefunguje – chýba GPU/npm cez proxy).
6. Blockstate, `items/<nazov>.json`, loot table, preklad `sk_sk` + `en_us`. JUnit `AssetIntegrityTest` overí odkazy a rozmery.
Bez MCP: `bash tools/mcp/blockbench.sh` je stdio server; jednorazové volanie cez `bun run ~/.cache/realms-tools/blockbench-mcp-*/headless/call.ts --root . <tool> '<json>'`.

## Licencie
Len originálne aktíva. Nekopíruj textúry z Minecraftu ani iných modov; vanilla modely použi len ako `parent`.
