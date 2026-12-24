# Míľnik C8: viac sídiel

Zadanie: `13-koncept-celeho-modu.md` §4 (C8) a schválené formy expanzie v `01-design.md`. Čísla nižšie zvolil Claude ako
**návrh**, ladia sa po hraní.

## Čo pribudlo
- **Viac sídiel jedného hráča** (najviac 12). Prvé je hlavné. Kronika sa otvorí na sídle, v ktorom hráč stojí; medzi sídlami
  sa prepína na stránke Prehľad → Sídla.
- **Založenie:** sídlo s aspoň 10 ľuďmi vystrojí osadníkov (drevo, kameň, jedlo). Náklad odíde zo skladu a stane sa prvou
  zásobou nového sídla; pri zrušení sa celý vráti. Hráč potom položí novú radnicu mimo svojich území. Presťahuje sa rodina,
  ktorej je doma najhoršie, a jej dospelí sú tam zakladateľmi. Ak nikto odísť nemôže, príde nový pár.
- **Druhy:**

| Druh | Územie | Strop ľudí | Drevo / kameň / jedlo | Výhoda |
|---|---|---|---|---|
| Mesto | 100 % | bez stropu | 128 / 128 / 1200 | všetko ako prvé sídlo |
| Dedina | 75 % | 120 | 64 / 48 / 800 | farma, lesník a kuchyňa +20 % |
| Ťažobná osada | 60 % | 80 | 96 / 32 / 800 | baňa, kamenárstvo a kováčňa +20 % |
| Vysunutá stanica | 50 % | 24 | 48 / 32 / 600 | výprava do Netheru o deň kratšia a +20 % nálezu |
| Obchodná základňa | 60 % | 80 | 96 / 48 / 600 | tržnica a sklad +20 %, vozy o tretinu rýchlejšie |

  Od 30 ľudí sa dá sídlo povýšiť na mesto (128 dreva, 128 kameňa); stratí strop aj prirážku.
- **Spoločný trh práce:** raz za herný deň rodina porovná domov (práca 40, strecha 30, spokojnosť 30 bodov) s ponukou inde
  (voľné miesta, postele, spokojnosť, rozdiel mzdy najviac 15 bodov). Pohne sa pri rozdiele aspoň 20 bodov. Zo sídla odíde za
  deň najviac 1 rodina a ďalšia za každých 50 ľudí. Cieľ musí mať posteľ pre celú rodinu a zásobu jedla; sídlo so zatvoreným
  príchodom neprijíma. Nesťahujú sa zakladatelia, chorí, smútiaci, správcovia, majitelia domov, ľudia s prácou určenou
  hráčom a ľudia so zmluvou alebo dlhom v paláci. Hráč vie jednu rodinu poslať aj sám.
- **Presun** mení ten istý záznam (`CivilizationState.moveCitizen`), úspory idú cez účtovnú knihu (`Purses.carry`).
- **Vozy:** najviac 576 kusov na voz a 6 vozov zo sídla. Cesta trvá štvrť dňa plus 1 deň na 2 400 blokov. Tovar je v sklade,
  na voze alebo čaká pred plným skladom, nikdy na dvoch miestach. **Stále zásobovanie** raz denne pošle, čo v cieli chýba;
  polovica zásoby vždy ostane v zdroji. Vozy sú záznamy, vo svete ich zatiaľ nevidno.
- **Dotácia:** hlavné sídlo dorovná pokladnicu ostatných na tri dni miezd, najviac z polovice svojich peňazí. Dá sa vypnúť.
- **Výprava do Netheru:** treba zapálený portál na území, 4 dospelých, jedlo na tri dni a 8 železa. Vrátia sa o 3 dni s
  kremeňom, žiarivým prachom, zlatom, kameňom, pieskom duší a bradavicou. Diamanty, smaragdy ani staroveké trosky nenosia.
  Zraniť sa môže 25 % ľudí, so strážnikom 10 %; nikto nezomrie. Dajú sa zapnúť stále výpravy.
- **Beh v dátach:** nič z toho nepotrebuje načítaný svet, nenačítavajú sa žiadne chunky.

## Nie je v tomto míľniku
Baňa priamo v Netheri (koncept hovorí „neskôr“), viditeľné vozy na cestách, spoločné dane a hranice (Governance).

## Overenie
GameTesty `civ_realm_*` (8): založenie bez straty nákladu, presun rodiny bez duplikátu, trh práce, vozy, Nether, 3 sídla s 500
ľuďmi, uloženie, práva cudzieho hráča. JUnit `MovingTest`, `AssetIntegrityTest.realmIsComplete`. Snímky: `REVIEW_SCENE=sidla`.
