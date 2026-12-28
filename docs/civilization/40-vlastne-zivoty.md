# Vlastné životy ľudí

28. 12. 2026. Nadväzuje na `38-svedkovia-a-reakcie.md`.

## Dohodnuté
- Zakladateľ 28. 12.: „rob to v poradí, a nejde len o pamäť. Ide aj o vlastné životy.“ Poradie: deň, klebety, povesť, návraty, tajomstvá, prepojenie, prehľad v menu, rôzne vety, výkon.
- Zakladateľ 28. 12.: „Farmári boli strašní, oni len kúkali na plodinu… ja chcem živé mestá, živý život.“ **Človek pri práci sa preto musí viditeľne hýbať**; nikdy nestojí na jednom mieste s pohľadom do zeme.

## Ako to funguje
- **Práca** (`world/Chores`): roľník ide po poli políčko po políčku, okopáva, sadí, polieva a nosí úrodu do budovy, na pastvine kŕmi zvieratá. Drevorubač rúbe a polieva stromy. Remeselník chodí medzi skladom, stolom a pecou. Po nábytku sa nechodí. Je to obraz práce, množstvo počíta ďalej `WorkService`.
- **Deň**: každý má mierne iný čas. Obed a večer trávi s priateľom alebo milovanou osobou na vlastnom mieste.
- **Vlastný cieľ** (`core/Fate.Goal`): dom, láska, remeslo, bohatstvo, priatelia, pokoj, pomsta, odchod, úrad. Ľudia si požičiavajú, splácajú, hádajú sa, zosobášia aj rozídu bez hráča.
- **Klebety** (`mind/Rumor`): šíria sa medzi ľuďmi, ktorí sa rozprávajú, a časom sa zveličujú. Po dvoch týždňoch stíchnu.
- **Povesť**: pozdrav, vyhýbanie sa a odmietnutie obsluhy v cudzích obchodoch (`Minds.shunned`).
- **Návraty** (`Fate.Arc`): koho hráč veľmi ublížil alebo pomohol, odíde a vráti sa ako obchodník, bitkár, pisár, politik, zlodej alebo dobrodinec podľa povahy. Dá sa odškodniť, zamestnať, odmietnuť alebo vysmiať. Silnú krivdu zdedí dospelé dieťa.
- **Tajomstvá** (`Fate.Hidden`): zlodej, záletník, hazardný hráč, pašerák, básnik. V noci sa dajú prichytiť; hráč nahlási, mlčí alebo vydiera.
- **Okno „Ľudia a ty“** (hlavné menu): kto si ťa pamätá, reči v meste, životy. Na karte človeka pribudla záložka Príbeh.

## Prepojenie
- Priamo: konkurenčný podnik (prevezme ho ten, kto sa vrátil), noviny, kasíno (kto prehrá, viní majiteľa), pokladnica osady.
- Cez spoločnú myseľ (`Minds`): moci Elity, kult aj politici pracujú s tými istými pocitmi a spomienkami. Vymazaná spomienka ukončí návrat.
- **Kult** (`CivilizationApi.setFaith`, Religion `compat/CivilizationLink`): členstvo je tajomstvo `CULTIST`. Členovia sa každú tretiu noc schádzajú na jednom mieste; prezradeného kult stratí. Vlastného boha sa neskrývajú.
- **Štát** (`CivilizationApi.setPolitics`, `GovernanceApi.seat`): kto sa vrátil ako politik, zasadne v rade štátu namiesto vymysleného radcu a hlasuje podľa toho, čo cíti k hlave štátu.
- **Elita** (`CivilizationApi.setCircle`, Elite `compat/CivilizationLink`): koho sa dotkla cudzia moc (alebo je veľmi bystrý a odvážny), začne po Elite pátrať (`Fate.Hidden.SEEKER`, najviac dvaja v osade). Asi za dva týždne to povie novinám (`life_seeker`, bez mien). Člen Elity ho môže zasvätiť (`ACOLYTE`: brzdí ďalších pátračov a hlási, kto sa na Elitu chystá), odplašiť alebo nechať tak. Iný hráč ho musí v noci prichytiť a môže ho podporiť; o Elite sa z karty nedozvie.
- **EliNews**: príbehy ľudí vychádzajú ako správy z mesta, tajná strana menuje pátračov a tých, čo sa na členov chystajú (`CivilizationApi.whispers`, najviac dva riadky).

## Predpoklady (návrh, dajú sa zmeniť)
- Naraz sa vracia najviac 5 ľudí osady. Odchádzajú len z osady od 8 ľudí. Smrť je konečná.
- Odškodné je 3 denné mzdy.
- Klebety, dedenie a návraty menia len názor a povolanie človeka. Žiadna hierarchia nepriateľov (US 10,926,179; vlastný výklad, nie právne posúdenie).

## Kód a overenie
- Pravidlá bez sveta `core/{Fate,Lives}`, uloženie `world/LivesData`, priebeh `world/LivesService`, vety `world/Chatter`, okno `world/FolkService` + `client/FolkScreen`. V Economy `mind/{Rumor,Say}`, bublina `client/people/Speech`, pohyby `content/Gesture`.
- Životy sa počítajú raz za herný deň v dávke. 200 ľudí v cloude: priemer 2,8 ms na deň.
- Testy `LivesTest`, `civ_lives_*` (`civ_lives_field` = roľník naozaj chodí po poli). Snímky a videá `REVIEW_SCENE=robota`, `zivoty`, pátrač po Elite `patraci` (religion).
