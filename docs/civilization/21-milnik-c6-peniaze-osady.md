# Míľnik C6: peniaze osady

Vetva `claude/project-thread-xzdv5o`, 24. 12. 2026. Základ: poradie míľnikov v [13](13-koncept-celeho-modu.md) a pokyn zakladateľa z 23. 12. dorobiť rozrobené mody bez čakania na schválenie. Pravidlá a čísla nižšie zvolil Claude (predpoklady), nie sú schválené.

## Ako to funguje
- **Účet osady je dobrovoľný.** Bez neho žije osada z naturálií ako doteraz. Po otvorení má v účtovnej knihe Economy dva účty: pokladnicu (`settlement:<id>`) a spoločný účet ľudí (`settlers:<id>`). Úspory obyvateľa sú jeho podiel, súčet podielov sa vždy rovná zostatku. Žiadne peniaze nevznikajú ani nemiznú.
- **NPC mesto Economy ostáva.** Osada ho nenahrádza, obchoduje s jeho trhom za jeho ceny.
- **Sadzby v %:** mzda osady 25 % mzdy mesta, nájom 30 %, jedlo 35 %, dôchodok a podpora 70 % mzdy osady. Každé povolanie 0 až 300 %, majster +25 %, chorý dostane polovicu. Vypláca sa raz za herný deň. Keď peniaze nestačia, každý dostane rovnaký podiel a klesne spokojnosť.
- **Tržnica:** obchodník vybaví denne 96 kusov. Predáva to, čo je nad nastavenou zásobou (nie pod 60 % bežnej ceny), a dokupuje, čo chýba (najviac za 150 % bežnej ceny a polovicu pokladnice). Ľudia míňajú úspory nad 5 denných miezd.
- **Domy:** predaj obyvateľom je predvolene vypnutý, cena je nájom za 20 dní. Dedí partner, potom deti, inak osada. Kto odíde, berie si peniaze so sebou do mesta. Prisťahovalec prinesie 3 denné mzdy.
- **Parcely:** 4 až 48 blokov, najviac 24, na predaj alebo prenájom iným hráčom. Stavia na nich len držiteľ. Po 3 nezaplatených dňoch nájom končí.
- **Pracovisko firmy:** hráč ho zverí svojej firme, tá platí mzdy a osada jej za odpracovaný deň zaplatí 120 % mzdy. Tovar ostáva osade.
- **Krčma:** opitého hráča môžu okradnúť, najviac o pätinu bankoviek. Peniaze skončia na účte ľudí.

## Bloky a budovy
Trhový pult, Mestská pokladňa a Kniha katastra. Tržnica a Pokladnica v 7 štýloch, spolu 140 plánov. Hlavné mesto má vlastné návrhy, ostatné sú upravené plány MineColonies (GPL-3.0). Pokladnica Finančného centra je z iného plánu než ostatné, lebo pôvodný mal holú pergolu a hnedú strechu.

## Technika
`core/Budget` (sadzby, obchody, denník), `core/Purses` (výpočet dňa bez Minecraftu), `core/Parcel`, `world/MoneyService` (kniha Economy, denná dávka, obchod, parcely), `net/MoneySnapshot`, `client/MoneyPages`. Rámec obrazoviek Economy zvláda šesť záložiek.

## Overené
JUnit, GameTesty Civilization 111/111 (6 nových `civ_money_*`: peniaze sa zachovajú, obchod, parcely, práva hráča, okradnutie, 1000 obyvateľov), Economy 62/62, Governance 80/80, 38 snímok z hry. Denná dávka peňazí pri 1000 obyvateľoch v cloude 15 až 25 ms, raz za herný deň.

## Neoverené
FPS a pamäť na MacBooku, viac hráčov naraz, ručné hranie, vyváženie sadzieb. Osada v scéne bola v strate (15 ľudí z 24 bez práce), obchod ju sám neuživí.

## Neskôr
Dane a zákony mesta (C7), povozy medzi sídlami (C8).
