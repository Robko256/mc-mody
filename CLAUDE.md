# mc-mody

Súkromné Minecraft módy zakladateľa (Šimon). Zakladateľ je kreatívny riaditeľ a tester, neprogramuje. Komunikácia po slovensky, stručne.

## Stav
- Aktuálne: **Economy (MAGNÁT)** – koncept hotový, ide sa programovať Fáza 1.
- Civilization pozastavená. Ostatné moduly (Governance, Religion, Maritime, Magic, World) neskôr.

## Kde je čo
- Rozhodnutia Economy: skill `economy-kontext` (skrátený prehľad). Plné dokumenty `docs/economy/01–18` čítaj **len keď skill nestačí**, a len konkrétny súbor.
- Plán Fázy 1: `docs/economy/17-prva-verzia.md`. Roadmap: `docs/00-roadmap.md`.

## Technika
- Minecraft 26.1.2, NeoForge 26.1.2 (stabilná vetva), Java podľa NeoForge MDK. Pred štartom over aktuálne verzie.
- Výkon: prepočty raz za herný deň v dávke, 7-dňové veci raz za 7 dní, nič pri vypnutej hre, server autoritatívny, žiadne nové vynútene načítané chunky. Cieľový stroj MacBook Air M4.
- Peniaze a zmluvy sú dátové záznamy (jedna účtovná kniha), predmety sú len kópie/zobrazenie – ochrana proti duplikácii.

## Pravidlá práce
- Jeden míľnik = jedna session. Na začiatku plan mode, na konci `/clear`.
- Malé kroky: napíš, zbuilduj, zakladateľ otestuje v hre, potom ďalej.
- Neimplementuj veci z Fázy 2/3, kým nie sú v zadaní.
- Nové rozhodnutia zakladateľa zapisuj do `docs/economy/` (Dohodnuté vs. Návrh), nemeň cudzie dokumenty bez dôvodu.
- Výstup buildu a logy čítaj len posledné riadky a chyby (hook to skracuje).

# Compact instructions
Pri kompaktovaní zachovaj: aktuálny míľnik, zmenené súbory, otvorené chyby buildu, rozhodnutia zakladateľa z tejto session.
