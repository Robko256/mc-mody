# Kontrola modelov podľa štandardu `realms-vizualny-styl` (25. 12. 2026)

Prvý prechod, len podľa počtu prvkov geometrie v `models/block` (bez stavebných dielov `biz_`, `city_`, `cb_`). Málo prvkov neznamená automaticky slabý model (plagát, páska, figúrka môžu byť správne jednoduché), ale tieto kusy treba pozrieť v hre ako prvé. Poradie: najmenej prvkov na diel hore.

| Mod | Model | Dielov | Prvkov spolu |
|---|---|---|---|
| civilization | `false_wall` | 2 | 3 |
| economy | `dev_strongbox` | 1 | 2 |
| economy | `poster_man` | 1 | 2 |
| economy | `chess_light_paper` | 1 | 2 |
| economy | `chess_dark_paper` | 1 | 2 |
| economy | `poster_feast` | 1 | 2 |
| economy | `poster_bank` | 1 | 2 |
| civilization | `stage` | 1 | 2 |
| civilization | `path_post` | 2 | 5 |
| economy | `scales_pile_metal` | 1 | 3 |
| economy | `scales_pile_food` | 1 | 3 |
| economy | `scales_pile_coal` | 1 | 3 |
| economy | `scales_pile_wool` | 1 | 3 |
| economy | `scales_pile_gold` | 1 | 3 |
| economy | `scales_pile_clay` | 1 | 3 |
| economy | `scales_pile_gem` | 1 | 3 |
| economy | `scales_pile_stone` | 1 | 3 |
| economy | `scales_pile_leather` | 1 | 3 |
| economy | `scales_pile_wood` | 1 | 3 |
| civilization | `street_post` | 2 | 7 |
| economy | `chess_dark_house` | 1 | 4 |
| economy | `chess_light_house` | 1 | 4 |
| economy | `poster_board` | 5 | 22 |
| economy | `chess_dark_man` | 1 | 5 |
| economy | `hazard_tape` | 1 | 5 |
| civilization | `signpost` | 1 | 5 |
| civilization | `lodge_curtain` | 2 | 11 |
| economy | `trade_board` | 1 | 6 |
| civilization | `headstone` | 1 | 6 |
| economy | `company_registry` | 2 | 13 |
| economy | `reminder_letter` | 3 | 21 |
| economy | `trade_cart_away` | 1 | 7 |
| civilization | `listening_tube` | 1 | 7 |
| economy | `atm` | 2 | 15 |
| economy | `insurance_plaque` | 3 | 24 |
| civilization | `vent_shaft` | 1 | 8 |
| governance | `state_flag` | 1 | 8 |

## Čo zoznam nevidí
- Predmety (`models/item`), bytosti (vojaci Governance, tanečníci, ľudia) a textúry: treba ich prejsť na snímkach z hry.
- Stavby osady sú plány z blokov, nie modely: rieši ich `tools/art/civ/okolie.py` a ďalšie kroky prerábky.

## Postup
Pri míľniku, ktorého sa model týka, ho zaradiť do triedy Basic, Functional alebo Signature, prerobiť a doložiť snímkou z hry. Stabilné ID blokov ostávajú.
