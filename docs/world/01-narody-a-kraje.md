# World – národy, kraje, mestá a dungeony

**Stav: rozpracované na vetve, vzhľad čaká na názor zakladateľa. Do main až po jeho slove.**

## Dohodnuté (zakladateľ 29. 12.)
- Magic zatiaľ nie, len World. Vzorom zážitku je prieskum v modpacku Better Minecraft; široký záber, aby si každý hráč našiel svoje.
- Koncept sa ukazuje obrázkami z hry, nie textom.
- **Nové pravidlo**: stavby, dungeony aj kraje stoja z **vlastných blokov**, nie z blokov hry. Vlastné biomy, prostredie prispôsobené stavbám, podstatne viac než tri rasy a pár stavieb.

## Čo je v móde `realms_world` (`world/`)
Funguje samostatne, nezávisí od Economy. Potrebuje GeckoLib a TerraBlender (oba v JAR).

| Národ | Kraj | Hlavné mesto | Dungeon | Vládca |
|---|---|---|---|---|
| dwarf | Medené hory | brána v hore, trónna sieň, lávová priepasť | Zabudnutá kováčňa | Podhorský kráľ |
| elf | Strieborný les | veľký strom s vežami a mostmi | Koreňová krypta | Strieborný kráľ |
| dusk | Súmračný les | tŕňová katedrála s mesiacom | Obrátená katedrála | Kráľovná súmraku |
| hill | Zlaté kopce | domy v kopcoch, mlyn | Sudová pivnica | Pán žatvy |
| drake | Sopečný kraj | drak okolo sopky | Dračia kostra | Popolavý cisár |
| orc | Kostená step | tábor pod obrou kostrou | Kostená jama | Kráľ kostí |
| goblin | Šrotové močiare | kráčajúca veža zo šrotu | Stroj | Šrotový barón |
| sea | Perlový záliv | palác v ulite | Vnútro ulity | Vládca prílivu |
| giant | Modrý ľadovec | pevnosť so zamrznutým kráľom | Hrobka obra | Zamrznutý kráľ |
| bird | Lietajúce ostrovy | ostrovy vo vzduchu so zlatými krídlami | Rozbitá veža búrok | Slnečný vládca |
| fox | Karmínové sady | šesťstrešná pagoda | Tisíc brán | Deväťchvostá |
| dune | Sklenená púšť | palác s tyrkysovou kupolou | Obrátená pyramída | Sklenený faraón |

- 44 blokov na národ (múr, dlažba, strecha, znak 3 × 3, svetlo, zem, strom, rastliny, truhla …), 3 stromy a 3 prírodné dominanty na kraj.
- 36 postáv: obyvateľ, strážca a vládca (vlastný pruh života). Strážcovia miest sa len bránia, strážcovia dungeonov útočia (značka `realms_dungeon`).
- Príkaz `/narod <meno>` a `/narod <meno> dungeon` prenesie pred najbližšie mesto alebo vchod do dungeonu (len správca sveta).

## Technika
Všetko robia nástroje v `tools/art/world`, v zdrojoch modu sa nič ručne neupravuje. Poradie po zmene: `bloky.py` (maže svoje priečinky aj preklady) → `postavy.py` → `priroda.py` → `mesta.py` → `dungeony.py`.
- `narody.py` farby a vzory; `vox.py` stavebnica: maľuje sa v polovičných blokoch, výsledok sú len celé bloky, schody a polbloky.
- `dungeony.py` každý dungeon sám prejde od povrchu a vypíše truhlu alebo postavu, ku ktorej sa nedá dostať. Výpis `NEDOSTUPN…` = chyba.
- Mestá a dungeony sú rozrezané na dlaždice 16 × 16 (`gen/Tiles`): jeden veľký plán by hra čítala celý znova pre každý kúsok sveta.
- Fotenie: `tools/review/world/start.sh`, príkazy `c.sh` (`cakaj x z r` počká, kým je okolie nakreslené).

- Dungeon si vyberá miesto sám (`gen/Site`): ak okolo vchodu terén prudko klesá, nepostaví sa, inak by zo svahu trčali steny podzemných siení.
- Farba svetla lámp a najnižšie svetlo v podzemí patria kraju (`GLOW`, `AMBIENT` v `priroda.py`); bežné teplé svetlo mení tyrkysové steny na zelené.

## Čo chýba
Obchodovanie s národmi, priateľstvo a nepriateľstvo, zvláštne moci vládcov, vlastné predmety a zbrane, prepojenie s Economy, Elitou a Religion. Neoverené: hranie rukou, výkon na cieľovom stroji, vlastný server, spolu s ostatnými piatimi modmi.
