# 62 – Majetok hráča a ocenenie firiem (29. 12.)

## Dohodnuté (zakladateľ 29. 12.)
- Hra má skutočne hodnotiť majetok hráča vrátane ceny jeho firiem. Supreme dá zakladateľovi pokoj, kým majetok nedosiahne 10 000 000 € (robí modul Elite, číslo berie odtiaľto).

## V kóde
- **Jediné miesto výpočtu** je `power/Valuation`; `StandingBook.parts` (rebríčky, noviny, história), okno Majetok aj iné mody majú to isté číslo.
- **Firma mimo burzy** má cenu väčšieho z dvoch čísel, k tomu jej cenné papiere, mínus jej dlhy (úvery a dlhopisy):
  - čo vlastní: vlastná pokladnica, tovar za nákupnú cenu, vybavenie, postavená budova; banka = peniaze a úvery po vyplatení vkladov a úveru centrálnej banky; nebankovka aj to, čo požičala,
  - čo zarába: priemerný týždenný zisk × `player_firm_weeks` (predvolene 12, to isté číslo ako burza) × dôvera podľa známky audítora. Súčet zisku sa delí vždy štyrmi týždňami, nová firma teda rastie postupne.
- **Firma na burze** má cenu akcií majiteľa a neráta sa druhýkrát medzi akciami.
- **Celý majetok**: peniaze (účet, bankovky v batohu a truhle Endu, žetóny, zábezpeky nákupov) + firmy + akcie + fondy a dlhopisy + tovar (sklad trhoviska, predajné objednávky, vozy na ceste, zástavy) − osobné dlhy. Kasíno zakladateľa je medzi firmami.
- História majetku spočítaná starým spôsobom sa raz zahodí (`StandingBook.model`), aby graf neukázal rast, ktorý nebol.
- **Pre iné mody**: `api/WealthApi.worth(server, uuid)` a `WealthApi.company(server, id)`; funguje aj pre hráča mimo hry. Volať raz za deň, nie každý tik.
- **Okno Majetok** (`client/WealthScreen`): klik na peniaze vpravo hore v hlavnom menu alebo Peniaze, Majetok. Klik na firmu ukáže výpočet. Krok sprievodcu `invest.wealth`. Snímky `REVIEW_SCENE=majetok`.
- Dar kultu (percento majetku) sa ráta bez ceny firiem (`Parts.liquid`), platí sa totiž hotovosťou.

## Návrh (predpoklady, zakladateľ nepotvrdil)
- Neráta sa pokladnica osady a štátu, bankovky v obyčajných truhliciach ani peniaze klientov.
- Ponuka magnáta a záložňa kasína (`MagnateBook.worth`) ostali podľa starého výpočtu, dávajú teda menej než ocenenie.
