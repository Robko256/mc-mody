# Prvý príbeh: pekárka Etela

29. 12. 2026. Nadväzuje na `39-prve-mesto.md` a `40-vlastne-zivoty.md`.

## Dohodnuté
- Zakladateľ 29. 12.: hra je povrchná, nič ho nenúti hrať, chce „niečo deep, hlboké“. Týždenný súper zamietnutý.
- Moc má od prvého dňa a **nikdy sa mu neberie**. Supreme je prítomný od začiatku a ignoruje ho, kým majetok nedosiahne 10 000 000 €.
- Návrh ôsmich ľudí, z ktorých každý zaplatil za jednu moc: „Môže to byť taktiež“ (berie sa ako súhlas). Programuje sa najprv len Etela.

## Príbeh
Etele umrel v zime syn Vít. Supreme jej vzal smútok a urobil z neho moc Hollow. Etela to nevie, len necíti nič.

1. **Pozvanie**: prvý deň si po hráča príde sama a pozve ho na večeru.
2. **Druhý tanier**: stôl je prestretý pre dvoch, druhé miesto je nízka stolička. Hráč zje Vítovu večeru.
3. **Stopy** (stačia dve): stolička, značky výšky, hrob, zamknuté dvere hore.
4. **Kľúč**: na otázku, pre koho prestiera, odpovie pokojne a dá mu kľúč.
5. **Izba**: na kresbe je mama, Vít a niekto bez tváre. Hollow sa v hráčovi pohne.
6. **Rozhodnutie** (nedá sa vziať späť):

| | Vrátiť jej smútok | Vziať aj zvyšok |
|---|---|---|
| Etela | plače, nosí čierne, podvečer chodí k hrobu | zabudne na syna, slúži bez otázok |
| Dom | každé ráno plný tanier: sýtosť a na deň viac životov | tanier, stolička, izba zmiznú, ostane hrob, o ktorom nikto nič nevie |
| Hollow | ostáva, pri každom človeku hráča nakrátko zabolí | ľudia ostanú prázdni 28 dní namiesto 7 |
| Mesto | dozvie sa o dobrote | bojí sa |
| Navyše | varuje, keď sa na hráča niekto chystá | denne odovzdá zárobok |

Potom sa na hráča niekto na okamih pozrie. Viac od Supreme nepríde.

## Ako to funguje
- Záznam `core/Tale`, uloženie `world/TaleData`, svet `world/TaleService`. Miesta stôp sa čítajú z blokov domu `trade_house_etela` pri stavbe mesta, nie z čísel.
- Bloky `content/TaleBlock` (`tools/art/civ/bloky_pribeh.py`), dom `tools/art/civ/etela.py` (po `mesto.py` a `zariadenie.py`).
- `Citizen.bound`: človek z príbehu neumrie vekom, neodsťahuje sa, nevydá sa. Zabiť sa dá; potom je príbeh stratený.
- Pohyb drží `CitizenEntity.TaleGoal`, miesto určuje `TaleService.post`.
- Ostatné mody: `CivilizationApi.tales(server)` (kto, ako skončil) a `Circle.tale(...)` (obraz k chvíli, Elite kreslí mory). Dôsledok pre Hollow je `Mights.hollowed`.
- Ďalší príbeh: nový dom, bloky a kľúč v `Tale.Book.tales`. Spoločné časti vyčleniť až pri druhom príbehu.

## Predpoklady (návrh)
- Príbeh beží len členovi Elity a len v novom svete, kde dom stojí. Starý svet Etelu nemá.
- Je jeden na svet, prežije ho prvý člen Elity, ktorého Etela stretne.
- Odmietnuté pozvanie nič nepokazí, tanier čaká.

## Skúšanie
GameTest `civ_first_town` (celý príbeh, obe cesty), snímky a videá `REVIEW_SCENE=prve_mesto_etela` a `prve_mesto_etela_vziat`.
