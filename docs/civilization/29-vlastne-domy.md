# 29 – Vlastné domy osady (25. 12.)

## Dohodnuté
- Šimon (25. 12., rozhodovacia karta): domy osady prerobiť od základu, vlastné návrhy namiesto plánov MineColonies.

## Čo je v hre
| Zameranie | Návrh |
|---|---|
| Remeselné | kamenné prízemie, hrazdené poschodie presadené do ulice, prístrešok s dielňou; rodinný má priečny štít nad vchodom |
| Obchodné | podlubie s pruhovanou striežkou, kladka v štíte; rodinný má dva štíty vedľa seba |
| Finančné | omietka s kvádrovými nárožiami, valbová strecha, nárožná vežička, vchod so stĺpikmi a balkónom |
| Univerzitné | arkier cez poschodie a hvezdárska veža s ochodzou |
| Námorné | dom z dosiek na kamennej podnoži s ochodzou, balkónom a člnom; rodinný má rozhľadňu na hrebeni |
| Výrobné | tmavý kameň, stupňovité štíty, dvojkomín, svetlík v streche |

Malý dom má 3 postele, rodinný 5 (rovnako ako predtým). Vnútri je kuchyňa, stôl, knižnica, truhlica, koberce, svetlá a kniha domácnosti.

## Technika
- Generátor `tools/art/civ/domy.py` (stavebnica dielov: steny, okno, vikier, komín, strechy, záhrada). Po zmene spustiť ho, potom snímky `REVIEW_SCENE=domy` a `tools/art/civ/katalog.py`.
- Nové plány majú id `<zameranie>_house2` a `<zameranie>_large_house2`. Pôvodné sú v `stare.txt`: už postavené domy sa podľa nich opravujú a búrajú, nové sa podľa nich nestavajú (`Blueprint.CURRENT`).
- Domy Hlavného mesta sa nemenili. Ostatné stavby osady (dielne, krčma, sklad…) sú stále upravené plány MineColonies.

## Návrh (predpoklady)
- Vzhľad domov schvaľuje Šimon dodatočne podľa obrázkov. Podkrovie malého finančného domu a malého výrobného domu nie je prístupné.
