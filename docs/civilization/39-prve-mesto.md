# 39 – Prvé mesto a skutočný konkurent (26. 12.)

## Dohodnuté (zadanie zakladateľa 26. 12.)
- V hre je na výber mesto, ale vo svete žiadne nestojí. Nový svet, **plochý aj obyčajný**, má začínať s predbudovaným mestom: „taká prvá civilizácia“.
- V meste je **priamy konkurent**, „nie len čísla v kóde“: má vlastné budovy, ceny a zákazníkov, ktorých vidno na ulici.
- Zmysel: nové veci sa dajú skúšať hneď, bez stavania a nastavovania.

- (28. 12.) „Chcel som na úvod **mesto, nie ulicu**. Také menšie, ale mesto.“
- (28. 12.) Hráč **nezačína s podnikom**, o ktorý nežiadal. Podnik sa musí dať kedykoľvek zavrieť.

## Ako to funguje
- **Mesto Korunov** (`world/FirstTown`) stojí hneď po vzniku sveta: 29 stavieb osady a šesť podnikov za **hradbami so štyrmi bránami**. V strede je námestie s fontánou, trhom, radnicou, pokladnicou, tržnicou, krčmou a reštauráciou, na juh od neho obchodná ulica, na západe dielne a stavitelia, na východe strážnica a úrad, na juhu kostol, škola, kúpele, kuchyňa a pekáreň osady, pod severnou hradbou statok a mestské záhrady. Medzi nimi je 15 domov a vyše 50 ľudí s prácou a rodinami. Majiteľom je hráč, hrá sa ním ako s každou vlastnou osadou.
- Hráč prichádza na južný okraj námestia. Na obchodnej ulici je **voľná budova s pekárňou**, tabuľa hlási „Voľné“. Klikom na jej pult si hráč môže otvoriť podnik, nemusí. **Presne oproti** má pekáreň Barón Kráľ, vedľa nej krajčíra a na námestí krčmu. Reštaurácia a vyhňa patria nezávislým.
- **Cenová tabuľa** (`price_board`) pred každým podnikom ukazuje skutočné ceny, najnižšia v meste je zlatá. Hráč si ju môže aj vyrobiť.
- **Konkurent reaguje** (`DirectorBook.react`, `RivalService`): keď je hráč lacnejší alebo rovnaký, počas dňa zlacní o euro pod neho, nikdy však pod svoj náklad. Hráč dostane správu s cenami. Barón stojí pred svojím podnikom a chodí si prečítať hráčovu tabuľu.
- **Ľudia nakupujú naozaj po ulici** (`CivilizationService.shopping`): vo voľnom čase idú k otvoreným podnikom, častejšie tam, kde sa viac predáva.
- **Práca po celom meste** (28. 12.): ľudia dostanú prácu hneď pri založení a cestu si vedia naplánovať na 112 blokov, inak by z námestia nedošli do záhrad pri hradbách. Na svadbu idú najprv tí, čo nemajú prácu. Meranie `REVIEW_SCENE=prve_mesto_zivot` vypíše, kto sa hýbe a kto stojí a prečo.
- **Sprievodca** má kapitolu Mesto a konkurent: pozri konkurenta, otvor si podnik vo voľnej budove, nastav cenu, predbehni ho.
- **Starý svet**: príkaz `/mesto` postaví mesto asi 1500 blokov od hráča, len tam, kde ešte nikto nebol. Keď mesto stojí, ten istý príkaz prenesie na námestie. Smie ho operátor a majiteľ sveta.
- Vypnutie: `first_town = false` v `serverconfig/realms_civilization-server.toml`.

## Technika
- **Pôdorys** kreslí `python3 tools/art/civ/prve_mesto.py [nahlad.png]` do `prve_mesto.txt`: stavby, podniky, ulice, dlažba, polia, hradby, stánky, lampy a stromy. Skončí chybou, keď sa niečo prekrýva alebo stojí v ulici. V Jave sa súradnice nepíšu. Zmena platí len pre nové svety.
- Lampy, lavičky a stromy sú z pôdorysu, preto má mesto samočinné zapnuté len námestie a smerovníky. Hradby sú bežné hradby osady (`WallService`), brána vznikne tam, kde ich pretne ulica.
- Vo vlastnom svete sa stavia počas načítania (`ServerStartedEvent`), na serveri po krokoch v tikoch po príchode prvého hráča. Postup je v uložených dátach `first_town`, prerušená stavba pokračuje. Chunky sú vynútene načítané len počas stavby.
- Miesto: najrovnejšia suchá plocha do 384 blokov od začiatku sveta podľa výšok z generátora, bez vody, hôr, púšte, snehu a dedín. Terén mesta sa zarovná, okraj 14 blokov sa zviaže svahom.  Vzorka je po 32 blokoch: vznik mesta v obyčajnom svete trvá v cloude asi 22 s, v plochom 3 s.
- Mesto sa samo nestavia pri GameTestoch a snímkach. Test `civ_first_town`, snímky `REVIEW_SCENE=prve_mesto`, `prve_mesto_flat` a `prve_mesto_prikaz` (len príkaz /mesto).
- Opravené pri tom: okraj stavby podniku už nenavŕši hlinu na živý plot suseda (`VenueSite.neighbour`).

## Návrh (nepotvrdené)
- Názov Korunov, výber stavieb a pôdorys, hradby, počet ľudí, začiatok 30 000 € v pokladnici mesta.
- Mesto patrí hráčovi (nie cudziemu NPC), aby sa v ňom dalo všetko skúšať bez obmedzení.
