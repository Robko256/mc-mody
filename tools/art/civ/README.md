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
