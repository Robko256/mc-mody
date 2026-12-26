# Architekt mysle v hre – 1. časť: hlavy, spomienky a sny

> **Novšie (26. 12.)**: klávesy, čakania a účinok na obyčajné tvory platia podľa `docs/elite/15-clenovia.md`; „raz za deň“ a „len ľudia“ v tomto zápise už neplatia.
25. 12. 2026. Koncept: [dream-architect.md](dream-architect.md) (zakladateľ ho schválil 25. 12.). Kód: `elite/`, balík `sk.realms.elite.architect`.

## Dohodnuté
- Emócie patria zakladateľovi. Architekt pocit len číta, zosilní alebo stíši; nový nevloží a vnútený (amok, akuma) nezmení.
- Hráčom do hlavy nevidí a neovláda ich. Pri zakladateľovi je myseľ zatvorená.
- Žiadna náhoda: odpor vychádza z povahy, nálady, noci a z toho, či je pri človeku niekto blízky. Vidno ho vopred v %.
- Každý zásah pominie sám a dá sa vrátiť.

## Ako sa hrá
1. Určí ho operátor `/elita architekt <hráč>`, alebo sa naň zakladateľ prepne v okne Členovia Elity (kláves N).
2. Krátke R použije vybranú moc, podržané R otvorí koleso; v jeho strede je Mesto mysle (hlava, spomienky, sny, moci, ovládanie).
3. Pri mieridle vidí, čo človek práve cíti a ako veľmi sa bráni.
4. Do koho raz vstúpil, toho si pamätá (najviac osem ľudí) a jeho myseľ otvorí odkiaľkoľvek.

## Moci (čísla sú môj návrh, meniteľné v `Architect.Power`)
| Moc | Čakanie | Trvanie | Účinok |
|---|---|---|---|
| Vstup do hlavy | 60 s | – | tri vrstvy mysle; so zakrádaním 30 s mentálny zrak na 20 blokov |
| Príkaz | 90 s | 20 s | traja ľudia sa zastavia, upokoja alebo odídu; od odporu 70 % sa nepodvolia |
| Psychický úder | 45 s | 4 s | do 8 blokov každý zastane, hráč je 2 s spomalený a potom 10 s odolný; telu neublíži |
| Uspatie | 5 min | 30 s | až šesť ľudí zaspí, rana ich zobudí |
| Mentálny štít | 2 min | 60 s | do 10 blokov zruší tmu, slepotu, zmätok a únavu, ukáže ovplyvnené mysle |
| Sen | 20 s | – | vloží zložený sen na najbližšiu noc |

## Zásahy v okne
- Pocit zosilniť alebo stíšiť: raz za deň na človeka.
- Zamknúť spomienku: jedna na človeka, po 7 dňoch sa vráti, emócia z nej zoslabne.
- Falošná spomienka (priateľstvo, hádka, dodržané alebo porušené slovo) na hráča či známeho človeka: jedna denne, po 7 dňoch vybledne aj s posunom dôvery.
- Sen sa skladá zo štyroch častí: 20 motívov, 12 miest, 10 dejov, 8 koncov = 19 200 snov. Koniec určí ranný pocit, dej jeho silu; motív blízky tomu, čo človek cíti, ho zosilní o polovicu. Celému mestu (najviac 60 ľudí) raz za 7 dní.
- Ľuďom sa snívajú aj vlastné sny, tie sa neukladajú.

## Poistky
- Stav je záznam `Architect` v `ArchitectSavedData`. Zastavené mysle, spánok a štít žijú len v pamäti, po reštarte je každý voľný.
- Nemŕtvi a golemy myseľ nemajú, príkaz ani uspatie na nich nepôsobí.
- Čo je v cudzej hlave, posiela server len Architektovi.

## Modely a snímky
`tools/art/elite/vox/mind.mjs` (`architekt_*`: rám myšlienky, tmavý rám, okrúhle bludisko, oko, veža, mesiac), ikony a kresby `tools/art/elite/architect.py`, okno `Skin.MIND`. Snímky `REVIEW_SCENE=architekt`. Len testy Architekta: `./gradlew :elite:runGameTestServer -PgameTests=realms_elite:architect_*`.

## Ešte nie je
Súboj myslí v bludisku, zmena podoby okolia vo sne, palác v Astráli, podniky a členstvo cez ne.
