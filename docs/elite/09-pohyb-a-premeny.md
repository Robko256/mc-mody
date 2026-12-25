# Elite: pohyb, premeny, tvory a koleso (25. 12. 2026)

Zadanie zakladateľa: technologická modernizácia a prerábka Elite. Platí na všetko **okrem zakladateľa**; jeho postava, moci, okná a premena v kŕdli ostali bez zmeny. Moci, čísla, členstvo ani uložené dáta sa nemenia.

## Čo je v kóde
- **Pohyb postavy**: 19 spoločných giest (`economy/motion`) a 20 vlastných animácií členov (`client/Poise` vyberá postoj a chôdzu) cez Player Animation Library. Gesto pustí server, až keď sa moc podarila.
- **Premena** (`client/Metamorph`): 44 tikov, stará podoba prejde do novej v jednej vlne, každý člen inak (lávka duší, prekladanie priestoru, rozpad obrazu, vlákna mysle, pečať a pravítko, srsť a listy). Beží pri zmene podoby člena, Alfy a aspektov. Vlastný zvuk zo skriptu `tools/art/sound/elita.py`.
- **Koleso mocí** (`economy/client/ui/Wheel`): jeden základ pre šesť členov, každý má svoju kresbu. Zmestí sa pri každej mierke okna; ide myšou, kolieskom aj číslicou (1–9, 0 je stred); ukazuje čakanie, trvanie a počet dní.
- **Tvory Vládcu svorky** cez GeckoLib: kostra s kolenami, čeľusťou, ušami a dvojdielnym chvostom (`tools/art/elite/vox/beast.mjs`, `geo.py`), pohyby stoj, chôdza, beh, útok, let a poklona (`tools/art/motion/tvory.py`). ID, správanie a uložené svorky sú rovnaké.
- **Opravený starý nedostatok**: útok tvorov sa nikdy nepohol, lebo `swing` sa pri zvieratách nepočíta sám (`Beast.aiStep` teraz volá `updateSwingTime`).

- **Podoba skutočných členov** (`trial/Trial.sync`): kto drží pozíciu, toho vidia ostatní v jeho podobe. Kláves premeny ho prepne do civilu a späť, moc mu ostáva. Zapamätá sa v `Order.civil`, po prihlásení a zmene sveta sa pošle znova.

## Predpoklady (moje, dajú sa zmeniť)
- Nový člen je hneď v podobe svojej pozície, do civilu sa vracia sám klávesom premeny.
- Mierka a farby tvorov ostali podľa schváleného jednoduchého štýlu, pribudli len kĺby.
- Knižnice sú v `docs/dev/kniznice.md` (čo berieme, čo nie a prečo).

## Čo ešte nie je
- Zariadenie sídiel členov a stavebnica architektúry (časti E a 6 zadania).
- Hranie dvoch skutočných hráčov a výkon na cieľovom stroji.
