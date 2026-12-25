# Živé budovy (24. 12. 2026)

Zadanie zakladateľa: stavby majú byť naozaj funkčné, nie kulisy. Inšpirácia (len nápady, žiadny cudzí kód ani textúry): SecurityCraft (kódové zámky, alarm, zoznam pustených), nábytkové mody (nábytok, ktorý niečo robí), Create (ukážky), MineColonies (kde sa hráč stratí).

## Dohodnuté (slová zakladateľa)
- Budovy sú pekné, ale nefunkčné; prejsť všetky stavby, aby fungovali.
- Trezor centrálnej banky má mať PIN. Schránka za poplatok je v poriadku.
- Mody majú byť komplexné, ale ľahké na pochopenie, hrateľné bez návodov zvonka (24. 12. 14:31). Hlavné kritérium ďalšej prerábky.

## Návrh (moje predpoklady, dajú sa zmeniť)
- **Nábytok robí to, čo vyzerá** (`content/Fittings`, zoznam `data/realms_economy/podniky/nabytok.txt` generuje `tools/art/podniky/nabytok.py`): stoličky a lavice na sedenie, regály a kartotéky sú sklad, sejf a bezpečnostné schránky s PIN, písací stôl otvorí zápisník, stôl šéfa správu budovy, cenová tabuľa burzu, zvonček privolá úradníka, lampy a kozub sa dajú zhasnúť. Platí vo všetkých 29 stavbách podnikov aj v už postavených (rovnaké bloky).
- **Prevádzka** (`world/VenueLife`): otvorené 7:00 až 19:00 podľa slnka, ráno prídu zamestnanci a rozsvieti sa, večer sa zhasne a zamkne. Režimy Cez deň, Nonstop, Zatvorené. Lampy pod holým nebom svietia aj v noci.
- **Návštevníci** (`content/VenueVisitor`): idú od vchodu k prepážke, povedia vetu a odídu. Počet podľa skutočných klientov podniku. Sú obraz klientov, peniaze nehýbu a neukladajú sa.
- **Prístup** (`world/VenueAccess`): majiteľ, pustení hráči, PIN dverí, alarm po troch zlých kódoch, záznam. Cudzí hráč v hotovej budove nerozbije blok. Správa budovy je aj v zápisníku (kláves B).
- **PIN zámok** (`pin_lock`, od 25. 12. nahradený trezorovými dverami, docs/economy/54): blok na stenu pri železných dverách, vyrobiteľný; tri zlé kódy = 30 s blok.
- **Trezor CB**: dvere sa zatvoria voľne, otvoria na osobný PIN, ktorý si hráč zvolí pri prvom použití; schránka sa pýta PIN, ak ho hráč v posledných 2 minútach nezadal.
- Poplatok za bezpečnostnú schránku v budove podniku ide firme, ktorej budova patrí.
- Vchod `investicna3` má schody namiesto polblokov (ľudia sa nedostali dnu); len pri novej stavbe.

## Nerobené
Lev a stĺpy ako jeden model, guvernér s viac možnosťami, kreditné karty, vlastné plagáty.
