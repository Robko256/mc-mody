# Vtáky v osade (25. 12.)

## Dohodnuté
- Zakladateľ chce lepších mobov a živší svet vo všetkých modoch (25. 12., 22:13).

## Predpoklad
- Od štyroch obyvateľov prilietajú na námestie holuby (najviac 7), pri hotovom statku sú tri husi.
- Holub sa zľakne človeka do 2,5 bloku a bežiaceho do 5, zoberie so sebou kŕdeľ. Zakrádajúceho sa nebojí.
- Hus neutečie, natiahne krk, rozprestrie krídla a zasyčí. Nezraní.
- Semienka pšenice (pravý klik) kŕdeľ na 20 sekúnd upokoja a pritiahnu.
- Úder vtáka nezraní, len odplaší. Nič z nich nepadá, nie sú to zvieratá na chov.
- V noci a v daždi odletia. Sú len pri hráčovi do 48 blokov, do sveta sa neukladajú.

## Kód
- `world/BirdService` (kedy a kde), `world/BirdEntity` (správanie), `client/BirdRenderer`.
- Model, päť textúr, pohyby aj zvuky robí `tools/art/civ/vtaky.py`. Nový druh = riadok v `KINDS`, `SKINS` a `BirdEntity.Kind`.
- Test `civ_birds`, snímky `REVIEW_SCENE=vtaky`.
