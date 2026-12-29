---
name: realms-animation-direction
description: Réžia animácií REALMS – pózy, časovanie, hmotnosť, prelínanie, druhotný pohyb a kontrola priebehu snímku po snímke. Použi pri tvorbe alebo oprave každej animácie tvora, postavy, moci, premeny či predmetu.
---

# REALMS – réžia animácie

Ako má pohyb vyzerať. Kam ho v kóde zapojiť a akou knižnicou: `realms-pohyb`. Referencia kvality: Mowzie's Mobs, Alex's Mobs, Ice and Fire (úroveň, nie predloha na kopírovanie).

## Postup
1. **Jedna veta:** kto to je, koľko váži, čo chce. Ťažký tvor začína z panvy a spomaľuje dlho, ľahký mení smer skokom.
2. **Kľúčové pózy bez medzikrokov:** pokoj, príprava, vrchol, dopad, návrat. Každá musí byť čitateľná ako silueta; ak nie, medzikroky ju nezachránia.
3. **Časy:** pózy rozlož nerovnomerne. Príprava dlhšia, úder 1–3 tiky, dopad podržať 2–4 tiky, návrat najdlhší.
4. **Krivky:** v pohybe `catmullrom`, do úderu `linear` alebo zrýchlenie, z pokoja a do pokoja spomaliť. Rovnaké lineárne kľúče na všetkých kostiach sú polotovar.
5. **Presah:** panva → hruď → rameno → ruka → zbraň, každá ďalšia kosť o 1–2 tiky neskôr.
6. **Druhotný pohyb:** chvost, uši, plášť, vlasy, krídla meškajú 2–4 tiky a raz prekmitnú. Najviac 2–3 prvky.

## Hmotnosť
- Stojaca noha sa po zemi nekĺže: dĺžka kroku × kroky za sekundu = rýchlosť entity.
- Pri kroku panva klesá na došliapnutí a stúpa v strede. Ťažké telo klesá viac a pomalšie.
- Rana pohne celým telom, nie len rukou. Druhá strana tela vyvažuje.

## Prelínanie
- Zmena stavu 3–6 tikov (GeckoLib: dĺžka prechodu radiča); úder smie začať za 0–2, smrť za 0.
- Chôdza a útok na samostatných radičoch, aby sa dalo útočiť za pochodu. Dva radiče nesmú hýbať tou istou kosťou.
- Prvý a posledný kľúč slučky sú zhodné. Pokojová slučka má 3–6 s a nie je dokonale súmerná.

## Povinná kontrola priebehu
Existencia súboru ani zelený `MovesTest` nie je kontrola animácie.
1. `.bbmodel`: MCP `bbmodel_validate_animations` (zapadanie do zeme, oddelené časti, kľúče mimo dĺžky) a `bbmodel_sample_pose` v čase vrcholu. Export `bbmodel_export_bedrock_animation` vracia uhly ako text a otočené znamienka X/Y; pred použitím v GeckoLib over načítanie v hre.
2. V hre: scéna s videom (`capture.sh` + `video.sh`) alebo `play.sh film`. Otvor prehľad snímok a prezri príprava – vrchol – dopad – návrat, spredu aj zboku.
3. Zapíš čísla snímok s chybou a oprav ich. Aspoň jedna oprava po prvom pozretí.

Chyba, ktorá vracia prácu: kĺzanie nôh, skok medzi stavmi, časti prechádzajúce telom, všetko sa hýbe naraz, vrchol nesedí so zásahom či zvukom, mŕtvy postoj bez dychu.
