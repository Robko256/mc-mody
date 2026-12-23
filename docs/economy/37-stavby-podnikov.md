# 37 – Stavby pre podniky hráča (návrh, 23. 12. 2026)

## Dohodnuté (zakladateľ 23. 12.)
- Návrhy stavieb pre **poisťovňu, investičnú spoločnosť a komerčnú banku**, od normálnych pobočiek po korporáty. Hráč si budovu vyberie a podnik sa mu vopred postaví sám.
- Druhé kolo (10:58): **30 návrhov, 10 na každý typ**, rôzne štýly a viac pobočiek, využité priestory, dobré osvetlenie, nové bloky, na konci audit.
- Tretie kolo (13:02, platí namiesto starších): **nikde tehly ani staré bloky, strechy z obyčajných schodov a polblokov, moderné bloky hry, viac farieb, šetriť výkon, vo vysokých budovách výťah.**
  - Banka: von Vidiecka sporiteľňa, Pobočka s nárožným podlubím, Hanzová banka; iné bloky Pobočka s vežičkou a Loggiová banka.
  - Poisťovňa: Námorná von („hrozná“), Palác „super“, Veža lepšia, ale s výťahom; iné bloky Roľnícka, Biela, Hrázdený dom, Severská sieň (nesmie zhorieť od blesku), Kláštorný dvor, Zámoček.
  - Investičná: von Kupecký dom, Dom s hvezdárňou a Sídlo so zimnou záhradou; Terasový dom iné bloky a farby; Dvojvežové sídlo výťah; Úzky dom s presklením ostáva.
  - **Obchodná hala patrí na burzu**, nie investičnej spoločnosti.
- Staré prepážky v mode majú vzhľad prepážok z týchto stavieb.

## Návrh (čaká na schválenie vzhľadu)

| Podnik | Stavba | Kľúč | Pôdorys | Výška | Postavenie | Funkčné bloky |
|---|---|---|---|---|---|---|
| Komerčná banka | Rohová pobočka | `banka1` | 11 × 9 | 18 | 8 000 € | 1 pobočka banky, 1 bankomat |
| Komerčná banka | Medený pavilón | `banka6` | 17 × 13 | 9 | 9 000 € | 1 pobočka banky, 3 bankomaty |
| Komerčná banka | Sklená pobočka | `banka3` | 15 × 12 | 11 | 10 000 € | 1 pobočka banky, 2 bankomaty |
| Komerčná banka | Pobočka s vežičkou | `banka2` | 13 × 11 | 25 | 12 000 € | 1 pobočka banky, 1 bankomat |
| Komerčná banka | Radový dom na námestí | `banka7` | 9 × 13 | 26 | 12 000 € | 1 pobočka banky, 1 bankomat |
| Komerčná banka | Loggiová banka | `banka8` | 19 × 15 | 20 | 22 000 € | 2 pobočky banky, 2 bankomaty |
| Komerčná banka | Banka s átriom | `banka9` | 19 × 17 | 25 | 29 000 € | 2 pobočky banky, 4 bankomaty |
| Komerčná banka | Pevnosť pokladu | `banka10` | 25 × 21 | 28 | 33 000 € | 2 pobočky banky, 2 bankomaty |
| Komerčná banka | Banka s kupolou | `banka4` | 27 × 21 | 33 | 55 000 € | 3 pobočky banky, 6 bankomatov, 1 zmluvný stôl, 1 úverový register |
| Komerčná banka | Banková centrála | `banka5` | 25 × 21 | 64 | 84 000 € | 4 pobočky banky, 6 bankomatov, 1 úverový register, 1 strom holdingu, 1 kurzová tabuľa |
| Poisťovňa | Roľnícka pobočka | `poistovna1` | 11 × 11 | 14 | 6 000 € | 1 mapový stôl, 1 značka poisťovne |
| Poisťovňa | Hrázdený dom s presahom | `poistovna2` | 11 × 13 | 22 | 8 000 € | 1 mapový stôl, 1 značka poisťovne |
| Poisťovňa | Biela pobočka so zvonicou | `poistovna6` | 13 × 11 | 18 | 10 000 € | 1 mapový stôl, 1 značka poisťovne |
| Poisťovňa | Mestský dom s výklenkom | `poistovna7` | 9 × 13 | 21 | 13 000 € | 1 mapový stôl, 1 značka poisťovne |
| Poisťovňa | Dom pod dáždnikom | `poistovna3` | 19 × 15 | 16 | 14 000 € | 1 mapový stôl, 1 značka poisťovne |
| Poisťovňa | Severská sieň | `poistovna8` | 17 × 19 | 27 | 16 000 € | 1 mapový stôl, 1 značka poisťovne |
| Poisťovňa | Kláštorný dvor | `poistovna9` | 25 × 23 | 17 | 25 000 € | 1 mapový stôl, 1 značka poisťovne |
| Poisťovňa | Zámoček poisťovne | `poistovna10` | 23 × 17 | 25 | 28 000 € | 1 mapový stôl, 1 značka poisťovne |
| Poisťovňa | Veža poisťovne | `poistovna5` | 21 × 21 | 65 | 51 000 € | 1 zmluvný stôl, 2 mapové stoly, 1 značka poisťovne |
| Poisťovňa | Palác poisťovne | `poistovna4` | 35 × 25 | 33 | 76 000 € | 1 zmluvný stôl, 1 úverový register, 1 mapový stôl, 1 značka poisťovne |
| Investičná spoločnosť | Maklérska kancelária | `investicna1` | 11 × 10 | 21 | 10 000 € | 1 zmluvný stôl, 1 kurzová tabuľa |
| Investičná spoločnosť | Úzky dom s presklením | `investicna6` | 7 × 13 | 21 | 10 000 € | 1 zmluvný stôl, 1 kurzová tabuľa |
| Investičná spoločnosť | Mestský dom z bledého duba | `investicna7` | 11 × 13 | 15 | 10 000 € | 1 zmluvný stôl, 1 kurzová tabuľa |
| Investičná spoločnosť | Záhradný pavilón | `investicna8` | 15 × 15 | 22 | 12 000 € | 1 zmluvný stôl, 1 kurzová tabuľa |
| Investičná spoločnosť | Obchodný loft | `investicna9` | 21 × 15 | 14 | 18 000 € | 1 zmluvný stôl, 1 kurzová tabuľa |
| Investičná spoločnosť | Presklená pasáž | `investicna2` | 13 × 19 | 17 | 19 000 € | 1 zmluvný stôl, 1 kurzová tabuľa |
| Investičná spoločnosť | Terasový dom | `investicna10` | 19 × 17 | 18 | 22 000 € | 2 zmluvné stoly, 1 kurzová tabuľa |
| Investičná spoločnosť | Čierny fondový dom | `investicna4` | 15 × 15 | 40 | 38 000 € | 1 zmluvný stôl, 1 kurzová tabuľa |
| Investičná spoločnosť | Klub investorov | `investicna3` | 23 × 17 | 26 | 43 000 € | 1 zmluvný stôl, 1 kurzová tabuľa, 1 presýpacie hodiny fondu, 1 šachový stôl |
| Investičná spoločnosť | Dvojvežové sídlo | `investicna5` | 33 × 21 | 59 | 113 000 € | 2 zmluvné stoly, 1 strom holdingu, 1 mapový stôl, 4 kurzové tabule, 1 presýpacie hodiny fondu |

Mimo ponuky: **Obchodná hala** (`burza1`, 25 × 33, 71 000 €) ako budova pre burzu.

- **Cena** = materiál × 3 za prácu, rovnaké pravidlo ako hodnota bloku v poisťovni (docs/economy/31), zaokrúhlené na tisíce. Doladí audit čísel.
- **Funkčné minimum:** banka pobočka + bankomat, poisťovňa značka + mapový stôl, investičná spoločnosť zmluvný stôl + kurzová tabuľa.
- **Výber** v obrazovke podniku (obrázok, rozmer, cena, funkčné bloky), pred stavbou obrys na pozemku a otočenie. Samostavba ako pri budove CB (docs/economy/23). Zatiaľ nie je naprogramované.
- **Značka:** na tabuli meno firmy hráča, farba podľa hráča. Vlastná stavba hráča zostáva možná.
- Trezory, zvony a bežný nábytok sú dekorácia, na stoličky sa dá sadnúť.

## Technika
- **Bežné bloky hry** kladie `tools/art/podniky/bloky.py`: strechy z výškového poľa ako schody a polbloky, okná zo skla, dvere, oblúky, rímsy. Tvary rohových schodov a napojenie skla počíta `finish()` rovnako ako hra. Materiály domu určuje `style(…)`; `modern=False` nechá pôvodné tvarované okná (Kupola, Centrála, Palác, Pasáž, Klub, Dvojvežové sídlo).
- **Moderné stavby** sú v `moderne.py`.
- **Výťah** (`realms_economy:lift`, `content/LiftBlock`): podlahový blok na každom poschodí v jednom stĺpci, skok = vyššie, prikrčenie = nižšie, pravý klik ukáže poschodie. Rozhoduje server, dosah medzi poschodiami 32 blokov, zastavané poschodie preskočí. Dá sa aj vyrobiť. Test `venue_lift`.
- **Stavebná sada `biz_*`** (`content/VenueContent`, `VenueBlock`, `VenueParts`): zdieľané bloky so stavmi `facing` × `part` na nábytok, svietidlá, prepážky, trezory a rastliny. Kolízie a svetlo sú v `data/realms_economy/podniky/sada.txt`. Bloky nemajú predmety, kladie ich hra.
- Generátor `tools/art/podniky/`: `main.py <priečinok> [stavby]` postaví a skontroluje, potom `sada.py <priečinok>/sada.json` prepíše modely, textúry a tvary v mode. Pred exportom vždy vygenerovať všetky stavby do čistého priečinka.
- **Audit v `main.py`** označí `<<<`: miestnosť dostupná pod 90 %, svetlo najviac 7, prázdny štvorec 6 × 6, dieru v streche, chýbajúci alebo neúplný funkčný blok. Všetkých 30 prešlo.
- Jednorazové ozdoby (tabule, značky, sochy) sú zatiaľ len v resource packu náhľadu, pri samostavbe z nich treba urobiť bloky.
- Neoverené: FPS a pamäť na MacBooku. Sada má 2 440 tvarov, v druhom kole ich bolo okolo 5 000.
