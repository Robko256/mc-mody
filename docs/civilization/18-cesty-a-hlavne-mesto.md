# Cesty a štýl Hlavné mesto

Vetva `claude/project-thread-xzdv5o` (PR 33, spolu s C2 a schváleným C3). Pack schválený 23. 12.; cesty zakladateľ vrátil s tým, že chýba osvetlenie a infraštruktúra, preto časť Infraštruktúra.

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

## Infraštruktúra (zadanie 23. 12.: „osvetlenia a také veci chýbajú, proste infraštrukturálne riadenie“)
Predpoklad (zvolil Claude): všetko vznikne samo pri cestách, stavia to tá istá čata zo skladu a každá časť sa dá vypnúť.
- **Osvetlenie:** lampa každých 8 až 10 blokov striedavo po stranách. K dlažbe železná, k chodníku drevená; pri zmene povrchu sa vymenia. Na osvetlenej ceste sa v noci nerodia príšery.
- **Hlavné ulice:** kadiaľ k radnici chodia aspoň 3 budovy, tam je ulica široká 5 blokov s obrubníkom a kanálmi.
- **Námestie:** pred radnicou 9 až 13 blokov podľa miesta, s fontánou alebo studňou, lampami a lavičkami.
- **Lavičky, kvetináče a stromy**, **smerovníky** na križovatkách (texty sa menia, keď pribudnú budovy), **zábradlia** s lampášmi na lávkach.
- Obyvatelia chodia po chodníku o 10 % a po dlažbe o 25 % rýchlejšie.
- Čo hráč zbúra alebo prerobí, čata neobnoví ani neprepíše. Vypnutie časti ju rozoberie a suroviny vráti presne.
- Obrazovka Stavby → Infraštruktúra: osvetlenie ciest v % (merané skutočným svetlom, ráta aj hráčove lampy), stav každej časti v % a prepínače.
- Bloky má hráč aj na vlastné použitie: `street_lamp`, `street_post`, `path_lamp`, `path_post`, `street_bench`, `street_planter`, `signpost`, `street_drain` (`tools/art/civ/bloky_ulice.py`, spustiť po `bloky_c3.py`).

## Technika
- Vybavenie: `core/Fitting`, `core/Infra`, `build/InfraService`. Rozvrhuje sa len pri zmene siete ciest, nie priebežne.
- `core/Road`, `core/RoadStyle`, `build/RoadService`; dáta v osade (`streets`), staré svety sa načítajú s predvoleným chodníkom.
- Hľadanie trasy beží raz pri dokončení budovy, nie priebežne. Nenačítaný terén sa skúša znova každých 10 s, chunky sa nenačítavajú nasilu.
- Pack: `tools/art/civ/palac.py` nad stavebnicou podnikov; do sady pribudlo 1 423 tvarov (8 028 → 9 451), čísla starých sa nezmenili.

## Overené
JUnit, GameTesty 94/94 (Civilization) a 62/62 (Economy). Každá zo 70 stavieb postavená a zbúraná v 4 natočeniach. Cesty: prepojenie, obchádzanie, schody, lávka, hráčove zmeny, presné suroviny, uloženie, preloženie okolo novej stavby, práca čaty. Infraštruktúra: rozmiestnenie, 100 % osvetlenie osi ciest, výmena lámp, hráčove zmeny, presné vrátenie surovín.

## Neoverené
FPS a pamäť na MacBooku (pribudli tvary), obyčajný vygenerovaný svet s kopcami a lesom, viac hráčov, ručné hranie.
