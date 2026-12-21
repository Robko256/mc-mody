# Civilization – míľnik C1: Založenie osady

Mod `realms_civilization` (balík `sk.realms.civilization`), samostatný JAR, beží bez Economy.

## Dohodnuté (zakladateľ, 21.12.2026)
- Civilization sa robí ako samostatný mod v ekosystéme REALMS, po míľnikoch:
  C1 založenie osady → C2 staviteľ a prvý dom zo skladu → C3 práca a jedlo (les, statok), nábor a migrácia →
  C4 viac budov, kuriéri, priority → C5 napojenie na Economy (mzdy, územie pre realitný fond).
- Prvý míľnik = **C1 Založenie osady**: radnica založí osadu s územím, prídu 2 zakladatelia (meno, vek, rola, domov),
  bývanie z postelí, centrálny sklad, prehľad v radnici, správcovská kronika.

## Implementované (návrh na schválenie, čísla sú v configu)
- **Radnica** (blok, 1 na hráča): položením vznikne osada. Nesmie sa prekrývať s inou osadou. Rozbiť ju môže len správca; rozbitím osada zanikne.
- **Územie**: štvorec 97 × 97 blokov okolo radnice (`territory_radius` 48).
- **Obyvatelia** sú dátové záznamy (jeden zdroj pravdy); postava v svete je len telo. Nedajú sa zabiť bežným útokom, stratené telo sa obnoví pri radnici, duplicitné telo sa odmietne.
  Majú meno a priezvisko (slovenské), vek (1 herná hodina = 1,5 roka), rolu (zakladateľ, osadník), domov a vzhľad (12 vzhľadov).
- **Bývanie**: každá posteľ v území je jedno lôžko; obyvatelia dostanú postele automaticky. V noci idú domov a spia vo svojej posteli (ak sa zaseknú, po ~40 s si ľahnú do nej).
- **Sklad** (blok, 54 miest): zásoby osady. Jedlo z neho obyvatelia jedia raz denne (výživa 6 na obyvateľa, najprv najlacnejšie).
- **Príchod obyvateľov**: max. 1 za herný deň, ak je príchod otvorený, je voľná posteľ, sklad a jedlo aspoň na 2 dni pre všetkých vrátane nového. Strop 200 obyvateľov.
- **Radnica / kronika** (obrazovka so záložkami): Prehľad (obyvatelia, lôžka, sklady, jedlo v dňoch, územie, príchod a jeho dôvod, problémy s návodom na riešenie), Obyvatelia (meno, rola, vek, stav), Sklad (všetky zásoby). Premenovanie osady a prepínanie príchodu len správca. Kronika = predmet, ktorý otvorí to isté odkiaľkoľvek.
- **Výkon**: simulácia len pri načítanom chunku radnice, denná dávka (prepočet postelí a skladov, jedlo, príchod), kontrola tiel raz za sekundu.
- **API pre iné mody**: `sk.realms.civilization.api.CivilizationApi` (osada na pozícii, meno, správca, stred, polomer, počet obyvateľov) – pre Economy (realitný fond, mzdy) v C5.

## Recepty (návrh)
- Radnica: vlna, kniha, vlna / 3× dosky / poleno, –, poleno.
- Sklad: dosky, železo, dosky / truhlica, dosky, truhlica / dosky, železo, dosky.
- Kronika: kniha + pierko + atrament (bez tvaru).

## Testy
JUnit 11 (logika bývania, jedla, príchodu, mien, problémov; parita SK/EN textov a existencia modelov), GameTesty 8
(založenie, postele, jedlo a príchod, telá bez duplikátov, obrazovka radnice, znovupoloženie radnice, uloženie a načítanie, spánok v posteli).

## Otvorené (neskôr)
- Práca obyvateľov, stavanie, výroba – C2/C3. Napojenie na peniaze – C5 (cez API, nie cudzie dáta).
- Vzhľad blokov a obrazovky: jedno kolo pripomienok na konci míľnika.
