# Governance – doplnené pravidlá a plán míľnikov
23. 12. 2026. Nahrádza poradie v [02](02-implementation-roadmap.md); rozhodnutia z [01](01-design.md) platia ďalej. Governance sa robí tu, popri Economy a Civilization.

## Dohodnuté (zakladateľ, 23. 12. 2026)
1. **Dane (A):** daň z príjmu, zo zisku firiem, z predaja a z pozemkov, každá 0 až 50 %, začínajú na 0 %. Mení ich ten, komu to dáva ústava. Neplatičov rieši exekútor z Economy. Dane majú byť naozaj používaný nástroj, nie ozdoba.
2. **Občianstvo (A):** po 28 herných dňoch pobytu, volí sa od 18 rokov. Záleží na tom, ako si to nastavia hráči a mesto: čakacia doba, vek aj okruh voličov sú články ústavy, 28 a 18 sú len východiskové hodnoty.
3. **Voľby (A):** strany, kreslá pomerne podľa hlasov, voľby každých 28 dní, pri remíze druhé kolo. Neprítomný hráč hlasuje za vlastnú stranu. Pomer kresiel k obyvateľom prerátať (nižšie).
4. **Tresty hráčov (A):** pokuta, náhrada škody, zákaz úradu alebo podnikania. Väzenie len pre NPC.
5. **Susedia (A):** dve cudzie obchodné mestá z Economy sa stanú štátmi, ďalšie dodá World.
6. **Poradie (A):** pozri míľniky.

## Prepočet kresiel
Pôvodne 1 kreslo na 100 obyvateľov. Mesto z Economy má 200 domácností, teda okolo 600 obyvateľov, a Civilization mieri na 1 000. Pomerné voľby potrebujú dosť kresiel, inak malé strany nedostanú nič.

| Obyvatelia | 1 na 100 | 1 na 50 | **1 na 20** | 1 na 10 |
|---|---|---|---|---|
| 60 | 1 | 1 | **3** | 5 |
| 200 | 1 | 3 | **9** | 19 |
| 600 | 5 | 11 | **29** | 59 |
| 1 000 | 9 | 19 | **49** | 99 |
| 3 000 | 29 | 59 | **149** | 149 |
| Na 1 kreslo treba pri 600 obyvateľoch asi | 17 % | 8 % | **3 %** | 2 % |

Zvolené: **1 kreslo na celých 20 obyvateľov**, párny počet nadol na nepárny, najmenej 1, najviac 149. Podiel v poslednom riadku je hranica 1 / (kreslá + 1) pri pomernom rozdelení. Číslo je jedna konštanta (`Seats.PER`). Počet kresiel sa mení len pri obnove rady.

## Míľniky
| | Obsah | Hotové, keď |
|---|---|---|
| **G1** | Štát, 12 foriem vlády, 6 hospodárskych modelov, ústava s históriou, úrady, rada, súd, vlajka ([04](04-milnik-g1-stat-a-ustava.md)) | štát sa dá založiť, zmeniť ústavu hlasovaním aj presadením |
| **G2** | Občianstvo, strany, kampaň, voľby, vláda a koalície, zákony, verejná mienka, správy v novinách ([05](05-milnik-g2-politika.md)) | prebehne celé volebné obdobie, jeden zákon prejde a jeden nie |
| **G3** | Štyri dane, rozpočet a výdavky, účinok hospodárskeho modelu, súdne spory, pokuty a zákazy, voliteľný Political Imperator ([06](06-milnik-g3-dane-a-sud.md)) | zmena dane má merateľný dôsledok, peniaze sedia na euro |
| **G4** | Korupcia: úplatky, predražené zákazky, tunelovanie, lobing, vyšetrovanie, médiá, rozsudky ([07](07-milnik-g4-korupcia.md)) | podvod sa dá spraviť, odhaliť aj potrestať |
| **G5** | Susedné štáty, zmluvy, organizácie, štátne firmy, fondy a dlhopisy ([08](08-milnik-g5-svet.md)) | zmluva mení clo a dá sa vypovedať |
| **G6** | Krízy, štrajky, prevraty, tajná služba, organizovaný zločin, šľachta a dynastie ([09](09-milnik-g6-krizy-a-moc.md)) | štát môže prejsť krízou a zmenou vlády |
| **G7** | Provincie, dynamické hranice, politická mapa, armáda a vojna ([10](10-milnik-g7-mapa-a-vojna.md)) | mapa sa počas vojny mení, mier ju uzavrie |

Každý míľnik má jeden náhľad so snímkami z hry a jeden PR. Teokracia a cirkevný štát sa neskôr napoja na Religion, nekrokracia na Magic.
