# REALMS – Elite: skúšanie členov

## Dohodnuté (zakladateľ, 25. 12.)
- Kým pozície nemajú svojich hráčov, zakladateľ si vie vyskúšať každého člena a prepínať medzi nimi cez rozhranie.
- Orákulum je vyradené, druhú pozíciu má Sudca (docs/magic/elite/judge.md).
- Podoby Dimenzionistu a Prízraka sú schválené (25. 12., 03:16). Dimenzionista, Prízrak, Sudca, Architekt mysle aj Vládca svorky sú hrateľní.

## Ako to funguje
- Okno Členovia Elity: kláves **N**, položka v hlavnom menu (B) alebo sprievodca. Vidí ho len zakladateľ.
- Vyskúšať = premena do podoby člena a jeho schopnosti. Späť k sebe = návrat k zakladateľovi; palica, hmyz a okno zakladateľa ostávajú jeho.
- Kláves V mení podobu člena, ktorého práve skúša.
- Keď pozíciu dostane skutočný hráč, skúšanie sa skončí a zakladateľ sa vráti k sebe.

| Pozícia | Člen | Stav |
|---|---|---|
| I | Zakladateľ | hrateľný |
| II | Sudca | hrateľný: prísahy, tribunál a štyri ďalšie moci (R) |
| III | Dimenzionista | hrateľný: osem mocí (R), brány, kotva |
| IV | Prízrak | hrateľný: cudzie tváre a šesť klamov (R) |
| V | Nekromant | hrateľný (1. časť), karmínová alebo tyrkysová |
| VI | Architekt mysle | hrateľný: hlavy, spomienky, sny a štyri ďalšie moci (R) |
| VII | Vládca svorky | hrateľný: svorka, Alfa, štyri aspekty a ďalšie moci (R) |

## Návrh (predpoklady bez rozhodnutia)
- Naraz je zakladateľ len jedným členom.
- Finančné výhody ostávajú viazané na zakladateľa ako hráča, nie na práve skúšanú podobu.

## Pre ďalšieho člena
Pozícia v `trial/Seat`, podoby v `Trial.LOOKS` a `Looks.NAMES`, správanie cez `trial/Member` (vstup, odchod, okno, držiteľ, farba). Model: `tools/art/elite/vox/`, hustota kociek v `build.mjs` (`grain`).
