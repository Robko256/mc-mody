# Zoznam z hrania (25. 12. večer) – POZASTAVENÉ

Zakladateľ najprv vypíše všetky chyby, dovtedy sa pracuje len koncepčne. Nič z tejto vetvy nezlučovať, kým nepovie. ZIP neposielať, kým si oň nepovie.

Stav kódu na vetve: rozrobené, neskompilované, netestované.

| # | Čo hlásil | Stav | Plán |
|---|---|---|---|
| 1 | Vchod Centrálnej banky: posuvné dvere, „ako trojo dverí“ | Rozrobené: `SlidingDoorBlock`, `SlidingDoorEntity`, `SlidingDoorRenderer`, registrácia, `VenueWalk` | Chýbajú modely `sliding_leaf_*` a blok (`tools/art/posuvne.py`), blockstate, item, recept, loot, lang, výmena vo `facade()` v `tools/art/cb/building.py`, úprava `CentralBankGameTests`, `big_blocks_drop_once` |
| 2 | Skrytie sprievodcu | Je v hre, našiel ho | Prípadne ho len zviditeľniť v lístku na obrazovke |
| 3 | Ľudia v osade sa nechcú rozprávať | Nezačaté | Klik na obyvateľa otvorí kartu človeka (`PersonMenu`), nie knihu osady; hovoriť sa dá vždy, dôvera rastie raz za deň; z karty tlačidlo do knihy osady |
| 4 | Tvory z našich modov po zásahu nesčervenejú | Napísané: `InsectRenderer`, `CultistRenderer` | Overiť v hre |
| 5 | „Dobehni súpera“ nie je zrozumiteľné | Nezačaté | Prepísať `advice.behind.*` na konkrétnu radu s číslami (napr. „Zlepši kvalitu tovaru“) |
| 6 | Vlastný plagát nevidno na tabuli | Nezačaté | `PowerService.refresh`: prvé miesto na tabuli dostane plagát hráča s menom firmy; obnoviť hneď po kúpe |
| 7 | Stavby majú len finančné podniky | Nezačaté | Plány štýlu Hlavné mesto z Civilization previesť na plány Economy pre ostatné typy |
| 8 | Trezorové dvere | Fungujú | – |

Neskúšal X3, X5–X9.
