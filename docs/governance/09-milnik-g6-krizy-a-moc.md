# Míľnik G6 – krízy, prevraty, tajná služba, podsvetie a rody
23. 12. 2026. Nadväzuje na [08](08-milnik-g5-svet.md). Čísla sú návrh na testovanie.

## Čo sa dá v hre
1. **Stabilita** – šieste okno štátu (strážna veža za súmraku): Krízy, Služba, Podsvetie, Rody. Otvorí ho nový blok **Poplašný zvon** alebo tlačidlo v ostatných oknách.
2. **Napätie** 0–100 % s dôvodmi: verejná mienka, škandály, cenzúra, moc v jedných rukách, podsvetie, nespokojné rody; stráže a tajná služba ho držia dole.
3. **Krízy** od 45 % napätia: štrajk (firmy v meste vyrábajú až o 45 % menej), protest a od 75 % povstanie. Kríza povie, čo žiada: nižšiu daň, dávky, voľnejší zákon, voľby alebo odchod vládcu. Štát môže ustúpiť, vyjednávať, zaplatiť alebo zasiahnuť; šance a cenu vidno vopred.
4. **Prevrat** pripravujú nespokojné rody aj hráči, ktorí nevládnu. Podpora musí prekonať obranu štátu, rozhodne sa na ďalší deň. Neúspech: zákaz úradu na 28 dní, NPC vodca ide do väzenia.
5. **Zmena moci:** prevrat zavedie diktatúru, povstanie parlamentnú republiku s voľbami do týždňa. Z pokladnice zmizne 20 %.
6. **Tajná služba** dostáva 0–10 % príjmu štátu a má päť úloh: nájsť sprisahanie, rozložiť podsvetie, poškodiť stranu, vyzvedať v krajine, zmeniť vládcu krajiny.
7. **Podsvetie:** tri skupiny (výpalné od firiem, pašovanie, herne). Štát robí razie, hráč ich môže kryť za 50 % výnosu, čo je korupčný prípad ako v G4.
8. **Rody:** päť rodov s hlavou, dedičmi, prestížou, vernosťou a rivalom. Hlava štátu udeľuje tituly rytier až vojvoda. Hráč si založí vlastný rod, dáva hostiny, dohaduje sobáše a môže vládu odovzdať dedičovi.
9. **Zákon o šľachte:** rovnosť, tituly, alebo tituly aj výsady (bohatí platia polovicu dane z príjmu).

## Predpoklady (návrh)
- Suverénny zakladateľ o moc neprichádza: padne len kancelár a klesne dôvera. V režime podľa pravidiel prísť o moc môže a môže si ju vziať späť.
- Hráč vo väzení nesedí, dostane zákaz úradu.
- Podsvetie nemá vlastnú peňaženku: čo vezme, dostanú bohatí ľudia mesta alebo hráč, ktorý ho kryje. Nočné podniky a látky ostávajú v Civilization.
- Rok v rode je 56 herných dní, dospelý je dedič od 16 rokov. Majetok rodov vlastní Economy, tu je len postavenie.
- Naraz beží najviac jedna kríza a po nej je aspoň 7 dní pokoj.

## Meranie (112 dní)
Pokojný štát: najvyššie napätie 21 %, žiadna kríza. Štát s 50 % daňami a bez výdavkov: napätie 83 %, päť kríz, z toho dva prevraty.

## Čo ešte nič nerobí
Osamostatnenie častí štátu (provincie, G7), väzenie ako budova, prepojenie rodov s rodinami z Civilization.

## Technika
`core/Unrest` (napätie, krízy, prevraty), `Agents` (tajná služba), `Mob` (podsvetie), `Nobles` (rody) a ich dáta `Crisis`, `Plot`, `Agency`, `Gang`, `House`; okno `client/UnrestScreen`, vzhľad `Skin.UNREST`. V Economy: `NpcEconomy.setWorkStop`, pohyb RACKET a osem správ `state_*`. Skryté sprisahania, patrón skupiny a tajná služba ostávajú na serveri. Testy `UnrestTest`, GameTesty `gov_power_money`, `gov_power_cheats`.
