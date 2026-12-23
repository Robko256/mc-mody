# Míľnik C5: remeslá, kuriéri a priority

Vetva `claude/project-thread-xzdv5o`, 23. a 24. 12. 2026. Základ: poradie míľnikov v [13](13-koncept-celeho-modu.md) a pokyn zakladateľa z 23. 12. dorobiť rozrobené mody bez čakania na schválenie. Čísla nižšie zvolil Claude (predpoklady), nie sú schválené.

## Ako to funguje
- **Dielne:** píla, kováčňa, kamenárstvo a pekáreň vyrábajú to, čoho je oproti cieľovej zásobe najmenej. Cieľ každého výrobku mení hráč na obrazovke Výroba, vie ho aj zastaviť. Pomery surovín sú ako v hre (z polena 4 dosky), výroba teda nič nepridáva.
- **Stavby majú prednosť:** dielňa nechá v sklade suroviny, ktoré ešte potrebujú rozostavané stavby. Výnimkou je pracovisko s kritickou dôležitosťou.
- **Baňa:** kameň, uhlie, železo, meď, zlato, íl a piesok. Kvalita ložiska v % závisí od miesta, meď, zlato, íl alebo piesok môžu úplne chýbať. Každá ruda má dennú hranicu. Ďalšia štôlňa (najviac 5) hranicu zdvihne, stojí drevo, kameň, železo a prácu. Diamanty a smaragdy nachádza len hráč. Baňa nekope do sveta, je to výpočet.
- **Kuriéri:** patria k skladu (najviac 4). Hotový tovar čaká na pracovisku, kuriér ho odnesie podľa dôležitosti, po ceste ide o tretinu rýchlejšie. S kuriérmi stihnú pracovníci o 15 % viac. Bez kuriérov si tovar nosia sami, výroba nikdy nestojí. Zásielka má čas príchodu, takže dorazí, aj keď sa postava zasekne alebo hráč nie je pri osade.
- **Dôležitosť pracoviska:** kritická, vysoká, bežná, nízka. Určuje poradie pre ľudí, suroviny aj kuriérov.
- **Nástroje:** roľník, lesník, tesár, kamenár a baník si vezmú zo skladu železný nástroj, robia s ním o 20 % viac a vydrží 20 dní práce. Bez nástroja pracujú ďalej.

## Budovy
Päť budov v 7 štýloch miest, spolu 126 plánov. Pre Hlavné mesto vlastné návrhy, ostatné sú upravené plány MineColonies (GPL-3.0, pozri `tools/art/civ/README.md`). Výrobné mesto má baňu z iného balíka, lebo pôvodná mala podlahu nad zemou.

## Technika
- `core/Recipe` recepty a ložiská, `core/Workplace` ciele, štôlne, tovar na odvoz a zásielky, `world/SupplyService` doprava, `WorkService.craft` výroba. Každý kus je v evidencii práve raz: na pracovisku, na ceste alebo v sklade.
- Oprava ciest: zmena povrchu počas stavby cesty nechala na nej kus starého povrchu.

## Overené
JUnit, GameTesty Civilization 105/105 (6 nových `civ_craft_*`: pomery surovín, denná hranica, súčet tovaru každú sekundu, dôležitosť, práva hráča, uloženie), snímky z hry. Záťaž v cloude, 1000 obyvateľov a 89 budov: sekunda osady priemer 0,7 až 1,0 ms (v C4 pri 65 budovách 0,2 ms), denná dávka do 10 ms.

## Neoverené
FPS a pamäť na MacBooku, viac hráčov, obyčajný svet s kopcami, ručné hranie, vyváženie čísel.

## Neskôr
Prístavba a vylepšovanie budov, registrácia vlastnej stavby hráča (C7), povozy a tržnica (C6), Nether.
