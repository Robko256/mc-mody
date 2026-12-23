# C3: Práca a jedlo

Vetva `claude/project-thread-gv1lct` nad C2 ([16](16-milnik-c2-stavitel.md), PR 33). Predchádza: [13 koncept](13-koncept-celeho-modu.md), [14 podsvetie](14-podsvetie.md) (alkohol patrí k C3).

## Dohodnuté
- Les, statok, nábor, migrácia (otvorená, regulovaná, zatvorená), hlad s následkami, zručnosť z praxe (koncept, C3).
- Od C3 má každý míľnik záťažový test s 1000 obyvateľmi. Vo svete stojí najviac 60 postáv pri hráčovi, ostatní sú záznam.
- Alkohol a krčma patria k C3, návyk hráča, zákony a látky až neskôr (podsvetie).
- V hre nikde zlomky, všade %.

## Ako to funguje
1. **Budovy s prácou:** lesovňa (4 miesta), statok (6), kuchyňa (3), krčma (2), pivovar (3), každá v 6 štýloch zameraní. Spolu je v katalógu 60 stavieb.
2. **Pozemky:** v radnici alebo na pracovisku sa dvoma klikmi do mapy vyznačí pole, vinič, pastvina alebo les (4 až 32 blokov na stranu, najviac 4 na budovu). Do pozemku sa nedá stavať.
3. **Práca:** roľníci orú, žnú a sejú skutočné plodiny, lesníci rúbu celé stromy a sadia nové, zvieratá žerú pšenicu a dávajú mäso, kožu, vlnu a mláďatá. Kuchyňa varí zo skladu a potrebuje palivo. Pivovar robí pivo, víno a pálenku.
4. **Bez hráča** ide všetko ďalej ako záznam. Po návrate sa svet zosúladí, nič sa nezapíše dvakrát a to, čo si hráč zoberie sám, do skladu nepríde.
5. **Ľudia:** prácu rozdelí radnica sama, alebo ju hráč určí po jednom. Výkon začína na 75 % a praxou rastie na 125 %. Hladný robí na polovicu, po 3 dňoch hladu odíde (zakladatelia nikdy).
6. **Krčma:** chodia do nej hostia s remeslom. Usadenie stojí tovar, ktorý chcú, a voľnú posteľ. Kto nedostane, po 3 dňoch odíde. Večerný pohár pridá na druhý deň 10 % výkonu.
7. **Opitosť hráča:** pivo 15 %, víno 25 %, pálenka 40 %. Od 60 % sa točí hlava, pri 100 % hráč vypadne a zobudí sa v krčme. Ubúda 1 % za 5 sekúnd.

## Návrh (moje predpoklady, dajú sa zmeniť)
- Rast: pšenica, zemiaky a mrkva podľa druhu v `core/ZoneUse`, hrozno a stromy 3 herné dni. Strašiak zrýchli rast o 15 %. Rýchlosť rastu aj práce je v nastaveniach (`growth_speed`, `work_speed`).
- Pastvina bez kŕmidla stojí. Zviera zje 2 pšenice za deň.
- Jeden druh tovaru zaberie najviac štvrtinu skladu, potom sa preň nepracuje.
- Kuchyňa drží zásobu na 5 dní. Várka nápoja berie 12 surovín, pivo trvá 1 deň, pálenka 2 a víno 3.
- Väčšia osada láka viac ľudí: 1 denne a k tomu 1 za každých 25 obyvateľov, najviac 10.
- Na obed a večer ide do budovy len časť osady, všetci by sa nezmestili.

## Vynechané
Pílenie na dosky, studňa, jedálenské stoly, hraničné kamene, ukazovateľ plnosti sýpky, ročníky vína; návyk a zákony (C7), okradnutie opitého (C6), nosenie tovaru medzi budovami (C5).

## Technika
- `core/` (`Zone`, `ZoneUse`, `Workplace`, `Drink`, `Guest`, `MigrationMode`), `world/WorkService` (raz za sekundu na osadu), `world/Drunkenness`, `client/TerritoryMap`.
- Bloky a predmety: `tools/art/civ/bloky_c3.py`. Plány: `tools/art/civ/plany.py`. Snímky: `REVIEW_SCENE=podniky`, potom `katalog.py`, potom `REVIEW_SCENE=praca`.
- Stavba na starom chodníku ho najprv zmení na zem z plánu, inak by z neho vypadla tráva a koľajnice (chyba nájdená testom).

## Merania (cloudový stroj, nie MacBook)
Osada s 1000 obyvateľmi a 65 budovami, 48 polí po 32 × 32 a 4 lesy, bez hráča: sekunda osady priemerne 0,12 až 0,19 ms, denná dávka 5 až 12 ms, prehľad pre obrazovku 1 ms a 98 kB. Najhoršia jednotlivá sekunda bola podľa behu 0,4 až 22 ms.
Mesiac bez zásahu: osada s 20 ľuďmi, dvoma poľami 16 × 16, kuchyňou a lesovňou narástla na 60 obyvateľov (viac postelí nemala) a nikto nehladoval.

## Neoverené
FPS a pamäť na MacBooku Air M4, 60 postáv pri hráčovi vo veľkom meste, viac hráčov naraz, dlhé hranie, obyčajný vygenerovaný svet. Vyváženie čísel je odhad overený len simuláciou: dve polia stačia na 60 ľudí aj s veľkým prebytkom pšenice.
