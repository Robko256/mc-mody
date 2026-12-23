# C2: Staviteľ a prvý dom zo skladu

Vetva `claude/project-thread-xzdv5o` (obsahuje aj C1, PR 13). Predchádza: [13 koncept](13-koncept-celeho-modu.md), [15 zamerania a bloky](15-zamerania-a-bloky-miest.md).

## Dohodnuté
- Civilization beží naplno, neplatí už „najprv Economy“ (zakladateľ, 23. 12. 2026).
- Stavby vychádzajú z plánov MineColonies, prerobených do blokov miest `city_*`. Upravené plány smú byť v súkromnom repozitári aj v mode (zakladateľ, 23. 12.). **Licencia GPL-3.0:** pri zverejnení ide mod pod GPL-3.0 so zdrojmi a autormi, alebo sa plány nahradia vlastnými.
- Vzor fungovania je MineColonies; sklad je evidencia, radnica je budova (otázky konceptu, všade A).

## Ako to funguje
1. Záložka **Plány** (radnica, kronika, rysovacia doska): 6 zameraní mesta × 5 stavieb (malý dom, rodinný dom, stavebný úrad, sklad, radnica), snímka, rozmery, lôžka, suroviny.
2. **Stavebný plán** v ruke ukáže stavbu v krajine. Klik ju pripne, klik v kľaku otočí, klik do obrysu začne stavbu. Pri zlom mieste je pozemok červený s dôvodom.
3. **Stavitelia** pozemok zrežú a dosypú (najviac 6 blokov hore aj dole), potom kladú blok po bloku. Každý blok sa najprv zaplatí zo skladu. Bez materiálu pokračujú tým, na čo je, potom čakajú. Tabuľa pri stavbe ukazuje postup a čo chýba.
4. **Zbúranie** aj zrušenie rozostavanej stavby vráti presne tie suroviny, ktoré sa minuli.
5. **Sklad** má pult a regály, ktoré ukazujú skutočný tovar. Rozbitie pultu zásoby nestratí. Každý pohyb má záznam.
6. Do hotového domu sa nasťahujú ľudia bez postele, zakladajúci pár spolu. Úrad sa do novej radnice presťahuje sám.

## Návrh (moje predpoklady, dajú sa zmeniť)
- **Economy je povinná závislosť** modu Civilization, lebo má bloky miest a spoločný rámec obrazoviek.
- Zameranie sa volí pred prvou stavbou a potom je zamknuté.
- 1 surovina = 4 diely; doska, schod či okno stojí diely surovín (`build/Cost`). Osem surovín: drevo, kameň, hlina, piesok, vlna, železo, uhlie, pšenica.
- Tempo 10 tickov na blok a staviteľa, v čate najviac 3 (`ticks_per_block`, `crew`). Malý dom vo dvojici trvá podľa počtu blokov asi 4 minúty skutočného času, výrobná radnica (najväčšia) asi 25.
- V noci sa nestavia. Keď je hráč ďaleko, čas sa len počíta a stavba sa po návrate dostavia zo skladu.
- Prvá stavba zamestná najviac dvoch ľudí bez práce sama.
- Plán je zadarmo, hráč má naraz jeden. Kapacita: pult 54 a regál 27 miest po 64 kusov.
- Čata nikdy nezbúra truhlicu ani iný blok s obsahom. Hráč môže pomáhať, jeho bloky sa neplatia.

## Vynechané
Lešenie a vytyčovacie kolíky; vlastné stavby hráča (C5); úrovne rastu domu; záťažový test stoviek obyvateľov (C3).

## Technika
- `core/` (`Stock`, `Material`, `Site`, `Focus`, `Job`), `build/` (`Blueprint`, `Cost`, `BuildSite`, `BuildService`), `menu/CivMenu`, `net/Civ*`, `client/CivScreen`, `PlanOutline`.
- Práca = porovnanie plánu so svetom, preto uloženie, výpadok ani pomoc hráča nič nepokazia. Zo susedov pri stavbe nič nevypadne (`UPDATE_SUPPRESS_DROPS`), ozdoby čakajú na oporu.
- Plány: `tools/art/civ/plany.py` → `data/realms_civilization/stavby/`. Bloky: `tools/art/civ/bloky_c2.py`. Obrázky katalógu: `REVIEW_SCENE=stavby tools/review/capture.sh civilization sk_sk`, potom `tools/art/civ/katalog.py`.
- **Pozor:** zmena plánu už postavenej stavby zmení aj to, čo vráti zbúranie.

## Neoverené
FPS a pamäť na MacBooku Air M4, dvaja hráči naraz, dlhé hranie, stavba v obyčajnom vygenerovanom svete (snímky sú z plochého sveta s umelým svahom). Prístup k miestnostiam podľa kontroly plánov: väčšinou 89 – 100 %, námorné stavby 66 – 72 % (okrem úradu).
