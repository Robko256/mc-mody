# Governance 11 – Ovplyvňovanie volieb a vojsko (25. 12. 2026)

## Dohodnuté (zakladateľ)
- Voľby sa musia dať viditeľne ovplyvňovať.
- Vojsko je odložené na neurčito. Smie byť najviac na mapovom stole, nie vo svete.

## Návrh
Okno Volebná urna, záložka **Ovplyvniť** (`PoliticsScreen`, `core/Canvass`). Vľavo je čakaný výsledok pred zásahom a po ňom v %, vpravo päť spôsobov, cena a stopa.

| Spôsob | Čo robí | Trestné |
|---|---|---|
| Kampaň | viac hlasov za peniaze, každé ďalšie euro pridá menej | nie |
| Sľub voličom | najviac 3 sľuby po 4 body; nesplnený zvýši nedôveru o 8 | nie |
| Očierniť súpera | súper stratí časť hlasov | áno |
| Kúpiť hlasy | najviac 35 % voličov, vždy aspoň jeden; pri tajnej voľbe príde 80 % | áno |
| Sfalšovať sčítanie | posun najviac o 25 bodov | áno |

- Špinavé spôsoby nechávajú stopu podľa sumy, ktorú vie nájsť vyšetrovanie (docs/governance/07). Ak súd odsúdi vyhrané voľby, opakujú sa.
- **Vojsko**: oddiely, rozkazy a bitky sú len na mapovom stole. Vojakov vo svete zapne nastavenie `soldiers_in_world` (predvolene 0).

Testy: JUnit `CanvassTest`, GameTest `gov_campaign_money`.
