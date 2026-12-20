---
name: realms-bezpecnost-vykon
description: Optimalizácia, bezpečné ukladanie sveta a ochrana proti duplikácii predmetov a peňazí v REALMS. Použi pri SavedData, simulácii, tick logike, peniazoch, inventároch a sieťových payloadoch.
---

# REALMS – výkon, bezpečnosť sveta, anti-dupe

## Výkon (cieľ MacBook Air M4)
- Žiadna práca každý tick, ak nie je nutná. Dávky: denné prepočty pri prechode herného dňa, 7-dňové raz za 7 dní; pri veľkom objeme rozdeliť na viac tickov (rozpočet ~2 ms/tick).
- Nikdy nevynucuj načítanie chunkov (`getChunk` s load=true, forceload) kvôli simulácii. Mimo hráča len abstraktné záznamy.
- Pri vypnutej hre nič nebeží (žiadny offline catch-up bez schváleného pravidla).
- Merať: GameTest/benchmark pred optimalizáciou; nesľubovať výkon bez merania.

## Ukladanie sveta
- Všetok stav v `SavedData` (Codec), `setDirty()` po každej zmene. Verzia schémy v dátach + migrácia; neznáme polia nemaž.
- Atomické transakcie: najprv validuj, potom zmeň všetky strany naraz; pri výnimke nič nemeň. Žiadny stav len v pamäti klienta.
- Test: GameTest „uložiť → načítať → rovnaké zostatky“ pre každý nový typ dát.

## Anti-dupe (CLAUDE.md: jedna účtovná kniha)
- Peniaze = záznamy v účtovnej knihe (double-entry: každý pohyb má protistranu, súčet systému sa mení len cez CB razenie/výkup). Mince ako predmet sú hotovosť: vznik/zánik vždy cez transakciu (vklad zničí predmet a pripíše zostatok v jednom kroku na serveri).
- Predmety s hodnotou (karty, zmluvy, noviny) sú len kópie/zobrazenie záznamu s ID; pravda je v SavedData.
- Inventáre/menu: všetky presuny na serveri, kontrola `stillValid`, quickMove bez duplikácie, žiadne zmeny z klientskeho payloadu bez overenia (vlastník, vzdialenosť, zostatok, limity, rate limit).
- Rizikové miesta: rozbitie bloku s inventárom, výbuch, pistony, hoppery, odpojenie počas transakcie, dvojklik/dvojité odoslanie (idempotentné ID požiadavky).
- Každá mechanika s peniazmi má GameTest invariant „suma peňazí v systéme sedí“.
