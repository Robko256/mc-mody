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
- **Licencia: GPL-3.0** (kód aj plány). Repozitár aj mody sú od 25. 12. 2026 verejné pod GPL-3.0, autori a úpravy sú v `NOTICE.md`.

## Hlavné mesto (vlastný štýl zo stavebnice podnikov)
- `palac.py` postaví 10 budov zamerania `capital` a pridá ich nové tvary **na koniec** stavebnej sady Economy (doterajšie čísla sa nemenia).
  Postup: `python3 tools/art/podniky/main.py /tmp/podniky --mod`, potom `python3 tools/art/civ/palac.py /tmp/podniky`.
  Po každom `podniky/plany.py` treba spustiť aj `mesto.py` a `palac.py`. Snímky: `REVIEW_SCENE=mesto` (aj cesty), len cesty `REVIEW_SCENE=cesty`.

## Plány v mode (C2)
- `plany.py` zapíše 30 plánov do `civilization/src/main/resources/data/realms_civilization/stavby/` (treba klon MineColonies, pozri vyššie). Od 23. 12. 2026 smú byť upravené plány v súkromnom repozitári.
- `bloky_c2.py` modely, textúry a recepty blokov Civilization; `katalog.py` obrázky katalógu zo snímok z hry.
- `bloky_ulice.py` pouličné vybavenie (lampy, lavička, kvetináč, smerovník, kanál); spúšťať po `bloky_c2.py` a `bloky_c3.py`. Snímky: `REVIEW_SCENE=cesty`.

## Ľudia a rodiny (C4)
- `postavy.py` vrstvy postáv (pleť, vlasy, odev podľa práce, plášť, batoh, šatka, klobúky) do Economy `textures/entity/person/`; hra ich skladá podľa `economy/people/Look` a `economy/client/people` (spoločné pre obyvateľov osady aj ľudí v budovách Economy).
- `bloky_c4.py` bloky školy, ošetrovne a cintorína, spúšťať po `bloky_ulice.py`. Snímky: `REVIEW_SCENE=ludia`, s katalógom `REVIEW_SCENE=rodiny`, potom `katalog.py`.

## Remeslá a baňa (C5)
- `plany.py` píla, kováčňa, kamenárstvo, pekáreň a baňa v 6 štýloch, `palac.py` tie isté pre Hlavné mesto. Oheň, láva a kovové bloky sa pri prevode nahradia (`SWAP`).
- `bloky_c5.py` pílový stôl, vyhňa, kamenársky stôl, pec na chlieb a banská tabuľa, spúšťať po `bloky_c4.py`. Snímky: `REVIEW_SCENE=dielne`, s katalógom `REVIEW_SCENE=remesla`, potom `katalog.py`.

## Tržnica a pokladnica (C6)
Bloky `bloky_c6.py`, budovy `plany.py` (druhy `market` a `treasury`) a `palac.py`, obchodník v `postavy.py`. Snímky: `REVIEW_SCENE=trznice`, potom `katalog.py`, potom `REVIEW_SCENE=peniaze` a `tools/review/civ_artifact.py`.

## Strážnica (C7)
Pult `bloky_c7.py`, budovy `plany.py` (druh `guardhouse`) a `palac.py`, strážnik, údržbár a správca v `postavy.py`. Snímky: `REVIEW_SCENE=straznice`, potom `katalog.py`, potom `REVIEW_SCENE=sprava` a `tools/review/civ_artifact.py`.

## Inštitúcie (C9)
Pulty `bloky_c9.py`, budovy `plany.py` (druhy `port`, `shipyard`, `church`, `academy`, `office`) a `palac.py`, odev piatich povolaní v `postavy.py`. Loď pri lodenici kreslí `lod()` v `plany.py`. Snímky: `REVIEW_SCENE=instituce`, potom `katalog.py`, potom `REVIEW_SCENE=haciky` a `tools/review/civ_artifact.py`. Zoznam `stavby.txt` sa prepíše len pri spustení `plany.py` s aspoň dvoma budovami.

## Nábytok a zariadenie
`bloky_nabytok.py` modely nábytku, `zariadenie.py` ho rozmiestni do plánov (posledný krok, opakovať, kým sa plány menia). Snímky: `REVIEW_SCENE=zariadenie`.
