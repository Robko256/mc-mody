# Elite – ako sa hráč stane členom

## Dohodnuté (zakladateľ, 25. 12. 2026)
- Každý člen má odvetvie, v ktorom je dominantou. **Hráč, ktorý v tom odvetví dosiahne požadovanú úroveň, sa stane členom Elity.**
- Výhody vo finančnom sektore má len zakladateľ.

| Člen | Odvetvie |
|---|---|
| Zakladateľ | financie |
| Nekromant | pohrebníctvo, bezpečnosť, vojenské služby |
| Dimenzionista | logistika a doprava |
| Architekt snov a ďalší | ešte neurčené |

## Návrh úrovní (čísla ešte neskúšané v hre)
Všetky podmienky úrovne platia naraz. Sumy sa násobia cenovou hladinou mesta (`PriceLevel`). Tržby sa rátajú len z cudzích peňazí: vlastné firmy, vklady vlastníka a členovia rovnakého holdingu sa nepočítajú.

| Úroveň | Tržby v odvetví spolu | Zamestnanci | Podiel na odvetví v meste | Ziskové týždne po sebe |
|---|---|---|---|---|
| I. Živnostník | 5 000 € | 1 | – | – |
| II. Firma | 50 000 € | 6 | – | 1 |
| III. Dom | 250 000 € | 15 | 20 % | 2 |
| IV. Magnát | 800 000 € | 28 | 35 % | 3 |
| V. Vládca odvetvia | 2 000 000 € | 40 | 50 % | 4 |

- Pri dennej mzde 240 € stojí 40 ľudí asi 9 600 € denne, takže úroveň V vychádza na dva až tri herné roky práce. To je odhad z miezd, nie výsledok hrania.
- Úroveň V treba držať 7 herných dní. Potom príde pozvanie, ktoré vidí len ten hráč. Prijatím sa stane členom a dostane svoj artefakt.
- O Elite sa dovtedy nikde nič nepíše. Hráč vidí len úroveň svojho odvetvia ako bežnú povesť magnáta.
- Pozícia je jedna. Ak je obsadená, hráč ostáva „pripravený“ a pozvanie príde, keď sa miesto uvoľní.
- Zakladateľ dostane správu o novom členovi a môže ho vylúčiť. Súhlas vopred netreba.
- Kto odvetvie neskôr stratí, členom ostáva. O vylúčení rozhoduje zakladateľ.
- Operátor môže člena určiť aj príkazom (na skúšanie).

## Návrh: čím sa v odvetví Nekromanta zarába
Typ firmy Bezpečnostná služba už existuje, ale nemá vlastný zdroj tržieb. Preto pribudnú:
- **Zákazky na stráženie**: mestá, NPC firmy a hráči platia denný poplatok, jeden strážnik zvládne jednu zákazku. Nekromant môže namiesto strážnika nasadiť vojaka zo zálohy. Nestojí mzdu, ale berie miesto v jeho 24 bodoch, takže výhoda má strop.
- **Pohrebníctvo**: nový typ firmy, objednávky vznikajú z úmrtí v osadách. Nekromant má obrad lacnejší, dušu zosnulého obyvateľa si vziať nesmie bez dohody s rodinou.
- **Vojenské služby**: prenájom skupiny na obranu, zmluva cez Governance, rovnaký strop bodov.

## V kóde
Nič z tejto strany zatiaľ nie je naprogramované. Členstvo a zákazky sú samostatná časť po Kose, dušiach a armáde; dovtedy člena určuje operátor.
