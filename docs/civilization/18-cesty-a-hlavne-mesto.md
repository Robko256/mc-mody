# Cesty a štýl Hlavné mesto

Vetva `claude/project-thread-xzdv5o` (PR 33, spolu s C2 a schváleným C3). Vzhľad a cesty čakajú na schválenie zakladateľa.

## Dohodnuté (zakladateľ, 23. 12. 2026)
- Cesty sa majú vytvárať automaticky, hráč si ich potom len tvaruje podľa potreby.
- Nový pack stavieb podľa budov Economy, ktoré pochválil a nedal zmeniť.

## Predpoklady (zvolil Claude)
- **Predloha packu:** Banka s kupolou, Banková centrála, Palác poisťovne, Presklená pasáž, Klub investorov, Dvojvežové sídlo. Sú to jediné, ktoré zakladateľ pochválil a ostali v pôvodnom vzhľade.
- Pack je siedme zameranie mesta **Hlavné mesto** (`capital`), 10 budov: malý dom, rodinný dom, stavebný úrad, sklad, radnica, lesovňa, statok, kuchyňa, krčma, pivovar. Vlastné návrhy REALMS, nie z MineColonies.

## Cesty: ako fungujú
1. Po dokončení budovy sa od jej vchodu nájde najlacnejšia trasa k najbližšej ceste spojenej s radnicou. Staršie budovy spojí tlačidlo „Prepojiť budovy s radnicou“.
2. Trasa obchádza stavby, pozemky, hráčove bloky, kmene a príkre svahy. Na svahu je schod, cez vodu lávka z dosiek (berie drevo).
3. Povrch: **Chodník** (predvolený, zadarmo), **Dlažba** v štýle mesta (kameň zo skladu, bez kameňa čaká) alebo **Bez ciest**. Zmena povrchu prerobí aj hotové cesty a starý materiál vráti.
4. Kladú ich stavitelia cez deň, políčko po políčku. Šírka 3 bloky (`road_width` v nastaveniach 1–3).
5. **Každé políčko sa kladie len raz.** Čo hráč prestavia, ostane mu aj pri zmene povrchu alebo zrušení cesty.
6. Obrazovka Stavby → Cesty: ťahaním po mape sa nakreslí nová cesta, kliknutím sa vyberie a dá zrušiť (dlažba sa vráti do skladu).
7. Nová stavba alebo pozemok na ceste: cesta pod ňou zmizne a odrezané budovy sa prepoja okolo.

## Technika
- `core/Road`, `core/RoadStyle`, `build/RoadService`; dáta v osade (`streets`), staré svety sa načítajú s predvoleným chodníkom.
- Hľadanie trasy beží raz pri dokončení budovy, nie priebežne. Nenačítaný terén sa skúša znova každých 10 s, chunky sa nenačítavajú nasilu.
- Pack: `tools/art/civ/palac.py` nad stavebnicou podnikov; do sady pribudlo 1 423 tvarov (8 028 → 9 451), čísla starých sa nezmenili.

## Overené
JUnit, GameTesty 92/92 (Civilization) a 62/62 (Economy). Každá zo 70 stavieb postavená a zbúraná v 4 natočeniach. Cesty: prepojenie, obchádzanie, schody, lávka, hráčove zmeny, presné suroviny, uloženie, preloženie okolo novej stavby, práca čaty.

## Neoverené
FPS a pamäť na MacBooku (pribudli tvary), obyčajný vygenerovaný svet s kopcami a lesom, viac hráčov, ručné hranie.
