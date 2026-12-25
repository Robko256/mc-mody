# 28 – Okolie stavieb osady (25. 12. 2026)

Zadanie zakladateľa: prepracovať stavby. Koordinátor určil poradie: najprv stavby osady, potom budovy podnikov.

## Urobené (návrh Claude)
- Každá stavba osady okrem Hlavného mesta má okolo seba **záhradu širokú 2 bloky**: trávnik, živý plot po obvode (strana do ulice ostáva otvorená,
  rohy sú vyššie), chodník od dverí k ulici, záhony a kríky pri múroch, kvety na trávniku. Druh listov a kvetov podľa zamerania mesta.
- Všetko pridané je pre staviteľa zadarmo (`build/Cost.free`): cena stavby sa nemení. Pozemok stavby je o 2 bloky širší na každú stranu,
  štvrť preto pojme o niečo menej budov (test `civ_town_district` prechádza; pri 3 blokoch by už neprešiel).
- Generátor `tools/art/civ/okolie.py` upravuje hotové plány a `stavby.txt`, dá sa spúšťať opakovane. Po `plany.py` a `palac.py` ho treba spustiť znova.
- Už postavené domy v starom svete záhradu nedostanú samy; nové stavby áno.

## Neurobené
- Detaily na samotných domoch (kvetináče pod oknami, lampy pri dverách, zmiešané murivo) a budovy podnikov Economy.

## Detaily na domoch (25. 12.)
- `tools/art/civ/detaily.py` sa spúšťa po `okolie.py`: pod okná zvonka zavesí debničku (kvitnúce listy, spredu padacie dvierka), na dvor k múru položí kopu dreva alebo seno podľa zamerania (financie a univerzita dvor prázdny).
- Pridaných 444 detailov na 98 plánoch. Plány, kde sú okná súčasťou hrazdenej steny (krčma, kostol, strážnica), debničky nedostali.
- Listy a seno sú zadarmo, dvierka a polená stoja pár kusov dreva. Hlavné mesto sa nemení.
