# Mestské domy a ulice: moderný stredovek a antika

Druhá časť vzhľadu z [33](33-ludia-velkomesta.md). Zakladateľ ju schválil 26. 12. o 11:30 na karte („Ľudia aj domy“). Koncept: `art/civilization/koncept/mesto.js`, `domy.js`, `ulica.js`.

## Ako je to v hre
- **Štyri podoby malého aj rodinného domu** pre každé zo šiestich zameraní (48 plánov): `a` hrazdený s obchodom, `b` tehlový so stupňovitým štítom a hodinami, `c` mestský palác, `d` domček chudobných (malý) alebo vila s jazierkom (rodinný). Farby omietky, tehly a látok závisia od zamerania (`LOOK` v nástroji).
- Podoby jedného druhu majú rovnaký pozemok a počet postelí, preto ich štvrť aj správca **striedajú** podľa počtu stojacich domov (`Blueprint.of(focus, kind, n)`). V katalógu si hráč podobu vyberie tlačidlom **Podoba 1/4**.
- **33 nových blokov** `town_*` (`content/Facade`, tvorivá ponuka Civilization, v hre na prežitie cez kamenorez): mramor, omietky, tehly, stĺpy, oblúky, okná, markízy, zástavy, debny s tovarom, zábradlia, hodiny, vlajočky. Stĺp, okno, oblúk a markíza sa so susedom spoja samy; klik na debnu zmení tovar.
- **Ulice**: dláždená cesta je zo svetlých veľkých platní, nad hlavnou ulicou visia vlajočky (patria k časti Hlavné ulice), kvetináče sú mramorové. Hlavné mesto má svoju dlažbu. Hradby ostávajú z kameňa mesta.
- Staré domy a cesty v uložených svetoch ostávajú, ako sú; nahradené plány sú v `stavby/stare.txt`.

## Nástroje
`tools/art/civ/bloky_mesto.py` (bloky), `mesto.py` (plány), potom `zariadenie.py` na tie isté plány, `katalog.py` po snímkach `REVIEW_SCENE=domy`. Jedno zameranie aj s interiérmi: `REVIEW_SCENE=domy_trade`, ulica s ľuďmi: `REVIEW_SCENE=ulica`.

## Návrh (nerozhodnuté)
- Verejné budovy (radnica, pokladnica, krčma, tržnica) majú ešte starší vzhľad. Kúpele a aréna z konceptu v hre nemajú druh stavby.
