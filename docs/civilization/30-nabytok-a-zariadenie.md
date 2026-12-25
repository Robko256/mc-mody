# 30 – Nábytok a zariadenie stavieb osady (25. 12.)

## Dohodnuté
- Šimon (25. 12., 23:13): modernizáciu použiť na všetky mody, pri stavbách sa pozrieť na iné mody a dať veci tam, kde budú vhodné.

## Čo ukázali vzorové mody
Pozreté boli Macaw's Furniture a Paladin's Furniture (len princípy, nič prevzaté). Izba pôsobí zariadene, keď má tri vrstvy: kusy pri múre, veci vo výške očí a niečo na stole. Každý kus sa dá použiť a susedné kusy sa spoja. Stavby osady mali prázdne steny, stoličky zo schodov s tabuľkami a stoly z plota s nášľapnou platňou.

## Čo je v hre
| Kus | Čo robí |
|---|---|
| Stolička, lavica | sadne sa na ňu, aj mimo osady |
| Stôl | susedné stoly sa spoja do jedného, klik zmení prestretie (prázdny, sviečka, jedlo, knihy) |
| Kuchynská linka | štyri podoby (zásuvky, hrniec, umývadlo, doska s chlebom); v osade je to sklad |
| Skriňa | v osade sklad |
| Nástenná polica, závesný rám | štyri podoby (riad, zaváraniny, knihy, náradie; bylinky, údené, panvice) |
| Nočný stolík | klik zapáli alebo zhasne sviečku |
| Záves | spojí sa cez celé okno, klik ho zatiahne |

Každý kus je v smreku, dube, tmavom dube a breze, každá drevina má inú farbu látky. Dá sa vyrobiť aj ručne.

Zariadených je 131 stavieb šiestich zameraní. Spálňa má skriňu a stolík pri posteli, kuchyňa linku pri peci, dielňa náradie, úrad knihy. Hlavné mesto sa nemenilo, má vlastnú sadu.

## Technika
- Modely `tools/art/civ/bloky_nabytok.py`, bloky `content/Furniture`, rozmiestnenie `tools/art/civ/zariadenie.py`. Skript sa spúšťa ako posledný, po `detaily.py` a `domy.py`, a opakuje sa, kým sa plány menia (dva až tri razy).
- Kus sa položí len k plnému múru pod strechou, nie k dverám, schodom a rebríku. Keď by po ňom ostalo niektoré miesto nedostupné, izba ostane bez neho.
- Nábytok stojí 1 až 2 diely dreva alebo vlny z tisícky na stavbu.
- Snímky `REVIEW_SCENE=zariadenie`.

## Predpoklady (moje)
- Stavby postavené pred touto zmenou sa samy neprerobia. Staviteľ staré stoličky a stoly neberie ako poškodenie.
- Nábytkové mody (docs/economy/55) sa v osade nepoužívajú, aby plán, cena a oprava stavby vždy sedeli.
