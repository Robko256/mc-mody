# 15 – Zamerania miest a stavebné bloky miest (23. 12. 2026)

## Dohodnuté (zakladateľ 23. 12.)
- MineColonies je **inšpirácia**: tvary stavieb preberáme, bloky a dizajnové prvky robíme vlastné. Viac stredoveku.
- Mesto má **zameranie** (finančné, univerzitné, námorné, obchodné, remeselné, výrobné a ďalšie, počet nie je obmedzený). Celé mesto ladí do jedného štýlu vrátane inštitúcií; finančné mesto ladí s bankami a poisťovňami z Economy.
- Nové bloky sú **spoločná sada** pre stavby Economy aj Civilization. Stavby zameraní prechádzajú kontrolou ako stavby Economy (dostupnosť, svetlo, výťah, funkčné bloky).

## Stav
- **Bloky** (`content/CityContent`, `CityParts`, generuje `tools/art/civ/bloky_mod.py`): 6 zameraní × 18 blokov = 108, mená `city_<zameranie>_<diel>`. Diely: škridla (kocka, schody, polblok), kvádre (kocka, schody, polblok, múrik), omietka, hrazdenie (rám, vzpera, vzpera opačná, kríž, stĺpiky, priečky), okenica (dvierka), dvere, olovené sklo (blok, tabuľa). Tvary a správanie sú triedy blokov hry, mení sa len textúra. Vlastná karta v tvorivom režime. Recepty zatiaľ nemajú.
- **Stavby** (`tools/art/civ/zamerania.py`): 36 stavieb, na každé zameranie dom, veľký dom, radnica a tri typické stavby. Tvary z balíkov MineColonies (GPL-3.0, plány nie sú v repozitári), bloky miest podľa zamerania.
- **Kontrola** (`tools/art/civ/kontrola.py`, výsledok v `meta.json` stavby): cesta z ulice na miesta pod strechou, dostupnosť postelí a riadiaceho pultu, svetlo najviac 7 (doplní lampáše a fakle), výťah `realms_economy:lift`, keď je najvyššie poschodie aspoň 10 blokov nad najnižším. Výšku terénu vyberie kontrola podľa toho, odkiaľ sa dá dostať najďalej.
- Výsledok: 30 z 36 bez výhrad. Na ručnú opravu: Strážna veža pokladnice, Radnica výrobného mesta (hrad), Strojáreň (kontrola nenašla cestu dovnútra), Knižnica (53 %), Kupecký dom (1 posteľ), Hostinec (pult).

## Návrh (nerozhodnuté)
- Funkčné bloky Civilization (riadiaci blok stavby, postele obyvateľov) nahradia zástupný pult a postele hry v C2.
- Vlastné tvary domov pre každé zameranie, ozdobné prvky (erby, vývesné štíty, rímsy), ďalšie zamerania (banské, poľnohospodárske, vojenské, kráľovské sídlo, náboženské).
- Banky, poisťovne a investičné spoločnosti majú vzhľad „Finančné mesto“ (docs/economy/37), čaká na schválenie.
- Neoverené: výkon na MacBooku, hra dvoch hráčov, chôdza obyvateľov po stavbách v hre.
