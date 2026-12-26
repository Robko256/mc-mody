# Míľnik C7: mesto a správa

Vetva `claude/project-thread-xzdv5o`, 24. 12. 2026. Základ: poradie míľnikov v [13](13-koncept-celeho-modu.md) a pokyn zakladateľa z 23. 12. dorobiť rozrobené mody bez čakania na schválenie. Pravidlá a čísla nižšie zvolil Claude (predpoklady), nie sú schválené.

Všetko je v radnici: Prehľad → **Mesto** (Mapa, Správa, Stav).

## Ako to funguje
- **Územie:** rozširuje sa po 16 blokoch na každú stranu, najviac na polomer 128 (nastavenie servera `max_territory`). Treba 15, 30, 50, 80 a 120 obyvateľov a kameň s drevom zo skladu.
- **Štvrť:** hráč na mape potiahne obdĺžnik (strana 20 až 112 blokov) a vyberie Bývanie, Prácu alebo Zmiešanú. Osada navrhne ulicu a najviac 24 budov podľa terénu; na mape sa dá každá vynechať. Bez súhlasu sa nič nepostaví. Vode, útesom a stojacim stavbám sa návrh vyhne.
- **Hradby:** obdĺžnik okolo mesta. Brána vznikne tam, kde obvod pretína cesta, na strane bez cesty v strede. Veže majú vchod z mesta a rebrík na ochodzu. Stavajú voľní stavitelia zo skladu, rozobratie materiál vráti. Čo hráč postavil v obvode sám, sa neprepíše; hradby sa tam nedajú zadať.
- **Chátranie:** dom stráca 0,8 % denne, pracovisko 1,2 %, cintorín 0,4 % (nastavenie `decay`, 0 = vypnuté). Pod 50 % klesá výkon pracoviska až na 60 %, pod 40 % sú obyvatelia domu nespokojní. Budova sa sama nezrúti.
- **Údržbári** sú dve miesta v Dome staviteľa. Opravujú najhoršiu budovu surovinami zo skladu a vracajú bloky zničené výbuchom. Čo hráč prestaval alebo vybúral sám, neopravujú.
- **Strážnica:** štyria strážnici, cez deň aj v noci je v službe časť z nich. Hliadkujú po meste a zabíjajú nestvory. Bezpečnosť v % = 40 + 40 podľa počtu stráží (1 na 15 ľudí) + 20 za hradby. Na náladu pôsobí od 20 obyvateľov.
- **Vlastná budova:** hráč postaví dom sám, vyznačí ho a osada ho zapíše. Rozhodne pracovný stôl vnútri, bez neho je to dom podľa postelí. Treba dvere, strechu nad posteľou či stolom a voľné miesto. Zrušenie zápisu bloky nezbúra a vlastné budovy nechátrajú.
- **Správcovia:** Mesto, Sklad a obchod, Stavby. Chorého správcu zastúpi zdravý správca iného úradu (26. 12.). Každý buď navrhuje, koná do denného limitu, alebo koná sám. Výdavok nad štvrtinu pokladnice schvaľuje vždy hráč. V režime „do limitu“ sa nestavia ani nerozširuje územie. Všetko je v denníku.

## Bloky a budovy
Strážny pult a Strážnica v 7 štýloch, spolu 147 plánov. Hlavné mesto má vlastný návrh, ostatné sú upravené plány MineColonies (GPL-3.0).

## Technika
`core/Admin`, `core/Wall`, `build/DistrictService`, `build/WallService`, `build/OwnBuild`, `world/TownService`, `world/StewardService`, `net/TownSnapshot`, `client/TownPages`. Jeden vybraný GameTest: `./gradlew :civilization:runGameTestServer "-Pgametests=realms_civilization:civ_town_*"`.

## Overené
JUnit, GameTesty Civilization 119 (8 nových `civ_town_*`), Economy 62, Governance 83, 29 snímok z hry. Testy pokrývajú návrh štvrte na rovine, kopcoch, svahu, pri jazere a na zráze (7 až 12 budov, do 100 ms), hradby na rovine a v kopcoch (celá ochodza dostupná pešo, rozobratie vráti materiál a nenechá žiadny blok), 80 dní chátrania a opravu po výbuchu, 30 dní so správcami, stráž proti zombíkovi, vlastnú budovu, práva cudzieho hráča a uloženie. Prehľad mesta s 300 ľuďmi a 150 budovami sa pripraví v cloude za 2 až 5 ms a má 51 kB.

## Neoverené
FPS a pamäť na MacBooku, viac hráčov naraz, obyčajný (nie plochý) svet v ručnom hraní, vyváženie chátrania a cien.

## Neskôr
Podsvetie (docs/civilization/14, P2 a P3), povozy a viac sídiel (C8), háčiky pre ďalšie mody (C9).
