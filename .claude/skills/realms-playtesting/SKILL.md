---
name: realms-playtesting
description: Autonómne hranie REALMS v skutočnom klientovi a hodnotenie očami hráča. Použi pred odovzdaním každej novej alebo zmenenej mechaniky, moci, tvora či obrazovky a pri hľadaní, prečo niečo nebaví.
---

# REALMS – hranie a hodnotenie

GameTest dokazuje pravidlo, snímka vzhľad. Ani jedno nedokazuje, že sa to dá hrať. Tu sa hrá klávesmi a myšou.

## Ktorý nástroj
| Otázka | Nástroj |
|---|---|
| Platí pravidlo, čísla, uloženie? | JUnit, GameTest (`minecraft-testing`) |
| Ako to vyzerá v pripravenom stave? | `REVIEW_SCENE=… tools/review/capture.sh` |
| Nájde to hráč, rozumie tomu, je to príjemné? | `tools/review/play.sh` |

## Hranie
1. `tools/review/play.sh start <modul>` (prvý raz 2 až 5 minút). `religion` načíta všetkých päť modov naraz.
2. Menu: „Create Test World“ (536 408), potom „Vytvoriť nový svet“ (480 686). S modom Elite sa ešte potvrdí experimentálny svet („Áno“, 486 410) a beží úvodná scéna (medzerník ju preskočí). Je to tvorivý režim s príkazmi. Hodnotenie postupu a odmien rob v režime prežitia.
3. Slučka: `shot` → pozri snímku → jedna akcia (`key`, `hold`, `look`, `click`, `use`, `mine`, `cmd`) → `shot`. Po akcii vždy over, že sa stala; pri otvorenom okne idú klávesy do okna.
4. Pohyb a boj: `film 3 uder -- mine 0.2`, potom otvor `uder_prehlad.png`.
5. Na konci `log` (chyby) a `stop`.

Softvérové vykresľovanie má málo snímok za sekundu. **Plynulosť, FPS, zvuk a presnosť v boji odtiaľto nehodnoť**, napíš ich ako neoverené.

## Scenáre (vyber len tie, ktorých sa zmena týka)
- **Prvý kontakt:** bez čítania kódu a dokumentácie. Čo by hráč skúsil prvé? Zapíš každé miesto, kde bolo treba vedieť niečo, čo hra nepovedala.
- **Bežné použitie:** celý úkon trikrát za sebou. Tretíkrát je vidno, čo otravuje.
- **Nešikovný hráč:** zlý predmet v ruke, plný batoh, bez peňazí, prerušenie uprostred, Escape, smrť, odchod a návrat do sveta.
- **Prázdny a plný svet:** bez ľudí a tvorov, potom v prvom meste.

## Hodnotenie
Každý bod áno / nie / neoverené, s dôkazom (snímka alebo video). Nestačí dojem.
1. Do 10 sekúnd je jasné, čo sa dá robiť, bez návodu zvonka.
2. Každý vstup má viditeľnú odozvu; nič neprebehne ticho.
3. Neúspech povie dôvod a čo s tým.
4. Počet klikov a čakanie sú úmerné výsledku (spočítaj ich).
5. Výsledok vidno vo svete, nie len v čísle.
6. Je dôvod urobiť to znova.
7. Nič nepreniká, nebliká, neprekrýva sa a v logu nie je nová chyba.

Bod 1, 2, 3 alebo 7 = nie: mechanika nie je hotová, oprav a zahraj znova. Bod 4 až 6 = nie: oprav, alebo daj zakladateľovi konkrétny návrh.

## Výstup
Do `docs/dev/stav.md` jeden riadok: čo sa hralo, čo zlyhalo, čo je neoverené. Zakladateľovi najviac tri nálezy s obrázkom. Nikdy nenapíš „zahrané“, ak bežal len GameTest alebo snímková scéna.
