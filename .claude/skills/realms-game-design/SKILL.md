---
name: realms-game-design
description: Návrh a kontrola herných slučiek REALMS – motivácia, progresia, odmeny, rozhodnutia, vyváženie. Použi pred návrhom novej mechaniky a keď je existujúca nudná, zbytočná alebo mätúca.
---

# REALMS – návrh hry

Schválené mechaniky sa podľa tohto skillu nemenia. Slabé miesto = konkrétny návrh zakladateľovi. Rozhodnutia o ekonomike: `economy-kontext`.

## Karta mechaniky (vyplň pred kódom, najviac 10 riadkov)
1. **Chcem:** prečo to hráč chce práve teraz (moc, majetok, vzhľad, príbeh, pomsta, zvedavosť).
2. **Robím:** sloveso. Ak je to len „kliknem v okne a čakám“, pridaj činnosť vo svete.
3. **Rozhodujem:** aspoň dve možnosti, z ktorých ani jedna nie je vždy najlepšia, a čo pri voľbe stratím.
4. **Dostanem:** hneď (do 5 s), za chvíľu (do herného dňa), neskôr (týždeň).
5. **Svet sa zmení:** čo uvidí hráč, ktorý okno nikdy neotvorí.
6. **Ďalej:** čo to odomkne alebo s ktorým iným modom sa to stretne.
7. **Zlyhanie:** čo sa stane, prečo je zaujímavé a ako sa z neho dostanem.

Chýba 2, 3 alebo 5: mechaniku neprogramuj, prerob návrh.

## Slučky
- **Krátka (30 s – 2 min):** úkon s odozvou. Musí baviť aj bez odmeny.
- **Stredná (jeden herný deň, 20 min):** cieľ, ktorý sa dá dokončiť pri jednom sadnutí.
- **Dlhá (herné týždne):** zmena postavenia hráča, nie len väčšie číslo.
Každá mechanika patrí aspoň do dvoch. Hráč má mať stále jeden blízky a jeden vzdialený cieľ (`GuideTrack` ukazuje ten blízky).

## Progresia a odmeny
- Nový stupeň pridá možnosť, nie len percentá. Prvá odmena príde do 5 minút od začiatku.
- Striedaj druhy odmien: schopnosť, vzhľad, reakcia ľudí, miesto, príbeh. Peniaze samé rýchlo zovšednejú.
- Čakanie musí mať zmysluplnú činnosť popri tom. Žiadna denná povinnosť ani trest za neprítomnosť.
- Silný hráč potrebuje silnejšiu protiváhu (súper, svedkovia, následky), nie obmedzenie moci.

## Skúška zbytočnosti
Zmaž mechaniku v mysli: všimne si to hráč do hodiny? Vie povedať jednou vetou, načo je? Ak nie, zlúč ju s inou. Zložitosť smie rásť len vtedy, keď pribúdajú zaujímavé rozhodnutia.

## Overenie
Čísla over výpočtom alebo testom (čas do prvej odmeny, návratnosť, najlepšia stratégia). Zábavnosť over podľa `realms-playtesting` a rozlíš, čo je odohrané a čo odhad.
