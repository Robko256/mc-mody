# Míľnik C9: háčiky pre ďalšie mody

Posledný míľnik Civilization podľa `13-koncept-dalej.md` §4. Civilization má budovy a ľudí, pravidlá do nich dodajú Religion, Maritime, Magic, World a Governance. Kým tie mody nie sú, budovy robia jednoduchú vlastnú prácu, aby nestáli prázdne.

Čísla nižšie zvolil Claude ako predpoklad, ladia sa až po hraní.

## Nové budovy (5 druhov × 7 zameraní = 35 stavieb)

| Budova | Povolanie | Čo robí sama |
|---|---|---|
| Prístav | rybár (4) | Loví podľa podielu vody v okolí 16 blokov, najviac 120 rýb denne. Pod 10 % vody neloví. Prístav na oboch koncoch cesty = tovar medzi sídlami príde za polovicu času. |
| Lodenica | lodiar (4) | Stavia člny, člny s truhlicou a sudy do cieľovej zásoby. S prístavmi unesie jedna cesta dvojnásobok (1152 ks). |
| Kostol s kryptou | kňaz (2) | Jeden kňaz obslúži 60 ľudí: spokojnosť +5, smútok ubúda o deň rýchlejšie. Prví idú smútiaci. |
| Fakulta | učenec (3) | Jeden učenec denne zlepší 10 ľudí s najnižšou zručnosťou o 2 %, najviac na 80 %. |
| Úrad | úradník (3) | Jeden úradník obslúži 80 ľudí: spokojnosť +3. S úradom sa daň štátu vyberie celá, bez neho 60 %. |

Každá má vlastný pult; v ich katalógu, plánoch štvrtí aj u správcov sú rovnocenné s ostatnými.

## Rozhranie (`sk.realms.civilization.api`)

- `CivilizationApi` – čítanie sídiel, ľudí, budov a skladu; `take`/`give` so skladom (nikdy do mínusu, nikdy nad kapacitu); `settle`, `found`, `build` pre cudzie sídla; registrácie.
- `InstitutionRules` – pravidlá jednej inštitúcie: denná dávka so zoznamom zamestnancov, vlastná obrazovka po kliknutí na pult, dva riadky na stránku pracoviska, vypnutie základného správania.
- `CitizenEvent` (príchod, narodenie, presun, odchod, smrť) a `SettlementEvent` (založenie, stavba, zbúranie) na `NeoForge.EVENT_BUS`.

| Mod | Čo použije |
|---|---|
| Religion | `setRules("church")`, `setMood(FAITH)`, udalosti ľudí; vieru si vedie sama podľa ID človeka |
| Maritime | `setRules("port")`, `setRules("shipyard")`, `setFreight` (skutočná plavba) |
| Magic | `setRules("academy")`, `setMood(MAGIC)` |
| World | `registerSpecies` (dĺžka života a výkon v povolaniach), `found`, `settle`, `build`, `setMood(WORLD)` |
| Governance | obyvatelia, spokojnosť, daň; hotové, viď nižšie |

Pravidlá: jeden mod zmení spokojnosť človeka najviac o 15 bodov. Chyba v cudzom mode sa zapíše do logu a osada beží ďalej. Odobratý mod nezmaže ľudí ani budovy, tie sa vrátia k základnému správaniu; neznámy druh sa správa ako človek.

## Prepojenie s Governance (hotové, nepovinné)

- Obyvatelia osád na území štátu sa pripočítajú k jeho obyvateľom.
- Priemerná spokojnosť osád mení náladu štátu o −12 až +12 (55 % = bez vplyvu).
- Štát zdaní mzdy, ktoré osada vyplatila, sadzbou dane z príjmu. Platí pokladnica osady, v rozpočte je riadok „Daň štátu“. Čo sa nevyberie, zapíše sa štátu ako únik.
- Daň nad 10 % kazí ľuďom náladu: bod za každé 3 percentá.

Civilization bez Governance beží rovnako ako doteraz (`-Pbez_governance` pri vývoji).

## Čo v C9 nie je

Viera, mágia, skutočná plavba, rasy a cudzie národy: to sú samostatné mody. Druh bytosti zatiaľ nemení vzhľad postavy.
