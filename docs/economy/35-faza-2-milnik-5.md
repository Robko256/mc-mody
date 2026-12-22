# 35 – Fáza 2, míľnik 5: veľké fondy a dlhy

**Stav 22. 12. 2026: naprogramované, čaká na schválenie náhľadu.** Zadanie a rozhodnutia zakladateľa sú v [32](32-zvysok-economy-navrh.md), princíp podvodov v [02](../02-podvody-a-odhalenie.md). Čísla sú v `realms_economy-fondy.toml`, ladia sa až v audite.

**Zásada:** hra ukáže fakty a stopy, nikdy nie výsledok vopred.

## Čo pribudlo
| Vec | V hre | Kód |
|---|---|---|
| Private equity | blok **Presýpacie hodiny** | `capital/EquityBook`, `FundBook` |
| Hedge fond | blok **Váhy** | `capital/HedgeBook` |
| Infraštruktúra | blok **Mýtna závora** | `capital/InfraBook` |
| Dlhopisy | Burza, prepínač Dlhopisy; dlhopis ako predmet | `capital/BondBook`, `client/BondPages` |
| Nebankovka | firma a blok **Úradný stôl** | `capital/LenderBook` |
| Exekútor | firma, Úradný stôl a **pečať na dverách** | `capital/BailiffBook` |
| Audítor | firma a Úradný stôl | `capital/AuditBook` |
| Stopy po podvodoch | záložka Stopy na Úradnom stole | `capital/TraceBook` |

Fondy otvára investičná spoločnosť. Vklady sú na účte fondu, oddelené od peňazí spoločnosti. Hodnota podielu sa ráta z peňazí a z toho, čo fond za majetok zaplatil; dnešnú cenu majetku nikto nepozná, kým sa nepredá.

## Private equity
- Fond trvá 56 dní, prvých 14 prijíma vklady (od 100 €), potom sú peniaze zamknuté. Predčasný výber stojí 20 %.
- Každá slabá firma má **jeden skrytý problém** a všetky stopy naň sedia: výkazy, ľudia, sklad, účtovné knihy. Preverenie platí fond.
- Medzi dvoma výkazmi (7 dní) je jedno rozhodnutie. Čo spôsobilo, ukáže až ďalší výkaz, cenu firmy až jej predaj. Po predaji hra vysvetlí, v čom bol problém a či sa riešil včas.
- Fond môže časť peňazí požičiavať firmám, ktoré banka odmietla.

## Hedge
- Kúpi tovar v jednom cudzom meste a predá v druhom, voz ide 3 dni. Predajná cena je zo správy, ktorá môže byť niekoľko dní stará.
- Hra ukáže obe ceny, koľko mesto za týždeň kúpi a poplatok 5 % z predaja. **Zisk si hráč počíta sám.** Kto pošle viac, než mesto kúpi, zrazí si cenu.
- Vklad od 10 000 €, výber raz za 7 dní zadarmo, inak za 10 %.

## Infraštruktúra
- Dva projekty: most a cesta. Fond vyzbiera cenu, stavba sa postaví a skráti cestu na mape obchodu o deň. Stavba je záznam a závora pri stanici; **fyzické mosty prídu s modom Civilization, mólo s modom Maritime.**
- Mýto 20, 40 alebo 60 € za voz. Vysoké mýto pošle časť vozov okolo. Investori dostávajú mýto raz za 7 dní, kým nedostanú 130 % ceny stavby, potom cesta patrí mestu.

## Dlhopisy
- Vydať ich môže s.r.o. alebo a.s. a mesto: úrok 4, 6 alebo 8 % za 28 dní, na 28, 56 alebo 112 dní. Kupujú domácnosti, fondy, magnáti aj hráči.
- Záujem závisí od známky audítora, úroku a od toho, koľko dlhu firma unesie. Firma ho vidí pred vydaním.
- Kto do 3 dní po termíne nezaplatí, tomu investori zoberú, čo je na účte, a známka spadne na E.

## Nebankovka a exekútor
- Nebankovka nesmie brať vklady, požičiava len vlastné peniaze ľuďom, ktorých banka odmietla. Splatnosť 14 dní, úrok 10, 20 alebo 30 %. Hráč si v cudzej nebankovke môže požičať tiež a založí tovar zo skladu trhoviska.
- Kto nezaplatí: počkať 7 dní, alebo exekútor.
- Exekútor zapečatí **len zástavu**, nikdy inventár ani bloky hráča. Dlžník má 3 dni na zaplatenie, potom sa zástava predá hneď alebo v dražbe. Odmena je 15 % z predaja, zvyšok nad dlh sa vracia dlžníkovi. Vec, ktorú nezoberie firma hráča, rieši mestský exekútor.

## Audítor a stopy
- Známka A až E vzniká zo skutočných čísel firmy, platí 56 dní a mení úrok dlhopisov. Vlastnú firmu si nikto auditovať nesmie.
- Hráč s audítorskou firmou dostane čísla firmy a stav skladu a známku určí sám. O 14 dní sa ukáže, či sedela, a podľa toho sa zmení jeho meno. Firma mu môže ponúknuť peniaze za lepšiu známku.
- Skrášlené výkazy, zobraté peniaze a zakrývanie nechajú stopu. Stopy s časom silnejú, zakrytie ich stlmí na 14 dní, ale pridá ďalšiu. Šanca na odhalenie tak rastie k istote. Hráč nevidí percentá, len náznak.
- Odhalenie: pokuta, známka E a správa v novinách. Priznanie stojí 150 % výhody a meno ostane.

## Predpoklady (rozhodnuté bez zakladateľa, dajú sa zmeniť)
- Úradný stôl je jeden blok pre nebankovku, exekútora aj audítora. Bez priradenej firmy je to mestský úrad, kde si každý objedná audit svojej firmy.
- Investičná spoločnosť má naraz jeden fond z každého druhu, fond najviac 500 000 €.
- Dlhopisy sú na burze v záložkách Fondy a Moja firma, aby nepribudla šiesta záložka. Firma sa mení klikom na riadok so známkou.
- Znehodnotenie dlhopisu ako predmetu nič nestojí: platí záznam v knihe, predmet je len kópia.

## Uloženie
Stav bez peňazí je v samostatnom súbore (`world/CapitalSavedData`), peniaze sú len v účtovnej knihe. Denná dávka beží v `EconomyService.advance`.
