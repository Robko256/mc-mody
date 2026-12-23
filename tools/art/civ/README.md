# Návrhy stavieb Civilization (C2)

Návrhy, nie obsah modu. Stoja na stavebnici Economy (`tools/art/cb`, `tools/art/podniky`).

- `stavby.py` – 24 stavieb: malý dom, rodinný dom a radnica v 5 štýloch (`zrub`, `hrazda`, `kamen`, `tehla`, `biely`),
  radové domy a bytový dom (hrazda, kameň, tehla), dvor s nádvorím (zrub, bielený, kameň).
- `main.py <priečinok>` – vygeneruje `building.txt` a balík textúr pre každú stavbu.
- `capture.sh [mená…]` – skutočné snímky z hry cez scénu `podniky` klienta Economy
  (výstup `economy/build/review-captures/`).

Stav 23. 12. 2026: čaká na výber štýlov zakladateľom. Potom sklad, stavebný úrad, úrovne rastu domu
a doplnky ulice; vlastné bloky do modu až po schválení vzhľadu. Rozhodnutia: `docs/civilization/13`
(vo vetve PR 13).

## Plány MineColonies (od 23. 12. 2026 hlavný smer)

Zakladateľ zamietol vlastné návrhy (`stavby.py`) a chce vychádzať zo stavieb MineColonies, upravených.
- `minecolonies.py` – prevod ich plánov (.blueprint) na bloky hry bez modov Structurize a Domum Ornamentum.
  Plány nie sú v repozitári: `git clone --filter=blob:none --sparse https://github.com/ldtteam/minecolonies`
  a `MC_BLUEPRINTS=<klon>/src/main/resources/blueprints/minecolonies`.
- Snímky: `CIV_SET=mc tools/art/civ/capture.sh <balík>_<stavba><úroveň> …` (napr. `nordic_residence5`).
- **Licencia: GPL-3.0** (kód aj plány). Súkromný mod bez povinností; pri zverejnení musia plány a mod s nimi
  ísť pod GPL-3.0 so zdrojmi a autormi, alebo sa nahradia vlastnými.
