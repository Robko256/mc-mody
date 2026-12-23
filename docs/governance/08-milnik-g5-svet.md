# Míľnik G5 – susedné krajiny, zmluvy, clá, spolky a majetok štátu
23. 12. 2026. Nadväzuje na [07](07-milnik-g4-korupcia.md). Čísla sú návrh na testovanie.

## Čo sa dá v hre
1. **Svet** – piate okno štátu (mapová miestnosť): Krajiny, Zmluvy, Spolok, Majetok. Otvorí ho nový blok **Glóbus** alebo tlačidlo v ostatných oknách.
2. **Krajiny:** Prístavné (kupecká republika) a Horné mesto (absolútna monarchia) sú mestá, s ktorými už obchoduje Economy; pribudnú aj štáty ostatných hráčov. Vidno vládcu, vzťah v % a dôvody vzťahu.
3. **Clo** 0–50 % po 5 %. Vyberá ho skutočná zásielka v obchodnej stanici Economy a ide do pokladnice. Vyššie clo krajina oplatí rovnakým.
4. **Embargo:** hranica sa zavrie a tovar neprejde. Krajina s veľmi zlým vzťahom ju zavrie sama.
5. **Zmluvy:** neútočenie, voľný obchod (clo 0 % oboma smermi) a spojenectvo. Okno ukáže odhad súhlasu a dôvody. Výpoveď trvá 7 dní, porušenie platí hneď a krajina si ho dlho pamätá.
6. **Dar** z pokladnice zlepší vzťah.
7. **Spolok krajín:** obchodný spolok, spoločná pokladnica, politická únia s príspevkom 0–10 %. O zmene hlasujú členovia.
8. **Majetok štátu:** akcie firiem z mestskej burzy (dividendy idú do pokladnice), znárodnenie s náhradou 0, 50 alebo 100 %, vklad do fondov Economy a štátne dlhopisy, ktoré kupujú obyvatelia.
9. O zmluvách, clách, embargách a spolkoch rozhoduje ten, komu to dáva ústava. S majetkom narába ten, kto rozhoduje o rozpočte.

## Predpoklady (návrh)
- Menu spolku ani spoločnú banku G5 nemá; mena ostáva jediná (€ z Economy).
- Znárodniť sa dá jedna firma za 28 dní. Čím nižšia náhrada, tým viac klesne dôvera ľudí a krajín s voľným trhom.
- Majetok (akcie, fond, dlhopisy) má len prvý štát, lebo Economy má jedno mesto s burzou.
- Dlhopis: úrok 4, 6 alebo 8 % za 28 dní, splatnosť 28, 56 alebo 112 dní. Nesplatený zníži dôveru.
- Neútočenie a spoločná obrana únie začnú platiť s armádou v G7; dnes menia len vzťahy.

## Čo ešte nič nerobí
Veľvyslanectvá, tajná služba v cudzine (G6), vojna a hranice (G7).

## Technika
`core/Diplomacy` (vzťahy, zmluvy, spolky, denná dávka), `core/Nation`, `Treaty`, `League`, `Relation`; `world/StateProperty` (akcie, znárodnenie, fondy, dlhopisy nad Economy); okno `client/WorldScreen`, vzhľad `Skin.WORLD`. V Economy: `TradeBook.Customs` a druhy pohybov CUSTOMS a STATE_TRANSFER, `BondBook.issueState`. Testy `DiplomacyTest`, `PropertyTest` (skutočná burza Economy, 40 dní), GameTesty `gov_world_trade`, `gov_world_cheats`.
