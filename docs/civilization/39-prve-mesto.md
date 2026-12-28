# 39 – Prvé mesto a skutočný konkurent (26. 12.)

## Dohodnuté (zadanie zakladateľa 26. 12.)
- V hre je na výber mesto, ale vo svete žiadne nestojí. Nový svet, **plochý aj obyčajný**, má začínať s predbudovaným mestom: „taká prvá civilizácia“.
- V meste je **priamy konkurent**, „nie len čísla v kóde“: má vlastné budovy, ceny a zákazníkov, ktorých vidno na ulici.
- Zmysel: nové veci sa dajú skúšať hneď, bez stavania a nastavovania.

- (28. 12.) Hráč **nezačína s podnikom**, o ktorý nežiadal. Podnik sa musí dať kedykoľvek zavrieť.

## Ako to funguje
- **Mesto Korunov** (`world/FirstTown`) stojí hneď po vzniku sveta: 16 stavieb osady (radnica, tržnica, pokladnica, strážnica, statok s dozretými poľami, sklad, kuchyňa, stavitelia, kostol a sedem domov), šesť podnikov na hlavnej ulici, dláždené námestie a asi 40 ľudí s prácou a rodinami. Majiteľom je hráč, hrá sa ním ako s každou vlastnou osadou.
- Pri námestí (vľavo) je **voľná budova s pekárňou**, tabuľa hlási „Voľné“. Klikom na jej pult si hráč môže otvoriť podnik, nemusí. **Presne oproti** má pekáreň Barón Kráľ, ďalej krčmu a krajčíra. Reštaurácia a vyhňa patria nezávislým.
- **Cenová tabuľa** (`price_board`) pred každým podnikom ukazuje skutočné ceny, najnižšia v meste je zlatá. Hráč si ju môže aj vyrobiť.
- **Konkurent reaguje** (`DirectorBook.react`, `RivalService`): keď je hráč lacnejší alebo rovnaký, počas dňa zlacní o euro pod neho, nikdy však pod svoj náklad. Hráč dostane správu s cenami. Barón stojí pred svojím podnikom a chodí si prečítať hráčovu tabuľu.
- **Ľudia nakupujú naozaj po ulici** (`CivilizationService.shopping`): vo voľnom čase idú k otvoreným podnikom, častejšie tam, kde sa viac predáva.
- **Sprievodca** má kapitolu Mesto a konkurent: pozri konkurenta, otvor si podnik vo voľnej budove, nastav cenu, predbehni ho.
- **Starý svet**: príkaz `/mesto` postaví mesto asi 1500 blokov od hráča, len tam, kde ešte nikto nebol. Keď mesto stojí, ten istý príkaz prenesie na hlavnú ulicu. Smie ho operátor a majiteľ sveta.
- Vypnutie: `first_town = false` v `serverconfig/realms_civilization-server.toml`.

## Technika
- Vo vlastnom svete sa stavia počas načítania (`ServerStartedEvent`), na serveri po krokoch v tikoch po príchode prvého hráča. Postup je v uložených dátach `first_town`, prerušená stavba pokračuje. Chunky sú vynútene načítané len počas stavby.
- Miesto: najrovnejšia suchá plocha do 384 blokov od začiatku sveta podľa výšok z generátora, bez vody, hôr, púšte, snehu a dedín. Terén mesta sa zarovná, okraj 14 blokov sa zviaže svahom.
- Mesto sa samo nestavia pri GameTestoch a snímkach. Test `civ_first_town`, snímky `REVIEW_SCENE=prve_mesto` a `prve_mesto_flat`.
- Opravené pri tom: okraj stavby podniku už nenavŕši hlinu na živý plot suseda (`VenueSite.neighbour`).

## Návrh (nepotvrdené)
- Názov Korunov, výber a poradie stavieb, počet ľudí, začiatok 30 000 € v pokladnici mesta.
- Mesto patrí hráčovi (nie cudziemu NPC), aby sa v ňom dalo všetko skúšať bez obmedzení.
