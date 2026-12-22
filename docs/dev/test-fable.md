# Tvrdý audit Economy (Fable) – priebežný denník

Vetva `test/fable-audit` (z main `93c9452`). Cieľ: mod rozbiť. Ku každej chybe najprv zlyhávajúci test, potom oprava. Balans a schválené rozhodnutia sa nemenia, návrhy sú zvlášť na konci.

## Krok 1 – východiskový stav (22. 12. 2026)
- `./gradlew build`: OK, JUnit 169/169.
- `./gradlew :economy:runGameTestServer`: 52/52.
- Rozsah: 310 súborov Java, asi 51 700 riadkov (jadro bez klienta asi 23 500).

## Krok 2 – peniaze a súčet knihy
**Kde peniaze vznikajú a zanikajú** (účty, ktoré smú do mínusu; všetko ostatné sú len presuny):
| Zdroj | Účet | Typy transakcií |
|---|---|---|
| Centrálna banka | `cb:issuance` | BUYBACK (výkup), NPC_SEED (štart mesta 575 000 €), CB_LOAN / CB_LOAN_REPAYMENT (mesto, banky, núdzový úver), OPERATOR (pečať) |
| Úvery bánk | `bank:<id>:credit` | LOAN, LOAN_REPAYMENT, odpis pri zlyhaní, INTERBANK pri prechode firmy |
| Trh burzy | `market:city` | SHARE_TRADE, FUND_SETTLEMENT, FUND_FEE, BROKER_FEE, DIVIDEND, primárna ponuka |
| Cudzie mestá | `trade:port`, `trade:high` | FOREIGN_TRADE (aj hedge a private equity) |
| Mestská poisťovňa a zaisťovňa | `insurer:city`, `insurer:re` | INSURANCE_PREMIUM, INSURANCE_CLAIM |

Hotovosť (`cb:cash`) nie je zdroj: výber a vklad len menia formu peňazí.

**Testy:** `audit/AuditWorld` (celá Economy bez Minecraftu, poradie dávky ako `EconomyService.advance`, sleduje čistý prítok peňazí podľa zdroja) a `audit/LedgerFuzzTest`: 3 seedy × 150 dní × 40 náhodných operácií denne (56 druhov operácií, sumy vrátane záporných, nuly a `Long.MAX_VALUE`), spolu asi 18 000 operácií a 21 000 transakcií. Po každej operácii: súčet = 0, žiadny bežný účet v mínuse, zábezpeka trhu = otvorené objednávky, sklady ≥ 0, akcie každej firmy = 1000.
**Výsledok:** bez pádu a bez porušenia. Kniha samotná drží; chyby sú v pravidlách nad ňou (krok 3).

## Krok 3 – zneužitia
Testy: `audit/ExploitTest` (JUnit, každý najprv zlyhal) a `audit/RestartTest`. Vlastné GameTesty `audit_*` nevznikli (pozri „Neoverené“).

| # | Závažnosť | Chyba | Dôkaz pred opravou | Oprava |
|---|---|---|---|---|
| Z3 | kritická | **Tlač peňazí cez banku hráča.** Hráč presunie účet do (vlastnej) banky, banka dostane 100 % jeho zostatku ako rezervy (ak ich Mestská banka nemá, vytvorí ich CB), vlastník si „voľné rezervy“ vyberie, účet sa presunie späť. | 3 kolá s účtom 1 000 000 €: +1 500 000 € pre dvojicu, CB vytvorila 1 952 231 € | S účtom hráča prechádza len povinná rezerva (10 %), CB kvôli presunu nič nevytvára (`PlayerBankService.moveAccount`). Dotýka sa docs/economy/29, pozri Návrhy. |
| Z2 | kritická | **Falošné tržby zadarmo.** Majiteľ kúpi vo vlastnej predajni 10 chlebov po 20 000 €, peniaze si vyberie späť; firma vykáže zisk 200 000 € týždenne, vstúpi na burzu a trh (účet, ktorý smie do mínusu) jej akcie zaplatí. To isté cez poplatky vlastného fondu, inzerát vo vlastných novinách, poistné vo vlastnej poisťovni. | po 5 týždňoch za 30 % akcií 712 550 € z ničoho, náklad asi 500 € | Príjem od vlastníka alebo od inej firmy toho istého vlastníka nie je tržba, ráta sa ako vklad vlastníka (`CompanyRegistry.relatedPayer`). Poplatok pri výbere z fondu platí klient zo svojho výberu, aby bolo vidno, od koho je. Dvaja hráči sa dohodnúť stále môžu (to je podvod, na ktorý sú stopy a audítor). |
| Z1 | nízka | Lacný tovar (cena do 4 €) má nulové rozpätie a mesto platilo cenu pred obchodom: nákup a spätný predaj zarobil. | kameň: +2 € za kolo (2 pakety) | Mesto pri výkupe platí cenu po obchode (`CityMarket.payAt`). |
| H1 | nízka | Odmietnuté pripojenie kótovanej firmy k holdingu (hráč má menej než 51 %) aj tak presunulo všetky jeho akcie na účet holdingu. | 400 akcií hráča → 0 | `HoldingBook.attach` overí kontrolu pred presunom. |
| **Z4** | **kritická, NEOPRAVENÁ** | **Falošné tržby s komplicom.** Dvaja hráči (alebo hráč s druhým účtom) si 5 týždňov posielajú tých istých 150 000 € ako „tržby“ a späť. Firma potom vstúpi na burzu a trh (účet, ktorý smie do mínusu) kúpi akcie za hodnotu podľa vymyslených ziskov. Jediná brzda je `marketRoom` = hotovosť na účte firmy, a tú si majiteľ deň pred vstupom vloží a hneď po vstupe vyplatí ako dividendu. | `StrategySimTest`: hotovosť dvojice 399 850 € → 570 486 € za 36 dní (+170 636 €) pri predaji len 11 % akcií, majiteľ si necháva 89 %. Opakovateľné s ďalšou firmou. | Oprava je dizajnové rozhodnutie, pozri Návrhy N1. |

**Reštart servera:** `RestartTest` po 60 dňoch náhodných operácií prevedie všetkých 7 stavov cez tie isté kodeky ako uloženie sveta a nechá bežať pôvodný aj načítaný svet ďalších 60 dní. Zostatky všetkých účtov sú zhodné každý deň. Bez nálezu.

**Prečítané bez nálezu (kódom, nie testom):** všetky sieťové požiadavky majú `valid()` (záporné a obrovské sumy sa zahodia; `PlayerBankRequest` ho nemá, ale jeho hodnoty overuje služba), server pri každej požiadavke kontroluje otvorené menu, jeho `containerId`, `stillValid` (vzdialenosť od bloku) a vlastníctvo firmy; pečať operátora kontroluje oprávnenie na serveri; vklad/výber hotovosti najprv zapíše knihu, potom dá predmety.

## Krok 4 – dlhá simulácia
Testy: `audit/StrategySimTest` (364 dní, 3 seedy, 9 hráčov po 200 000 €) a `audit/NpcLongRunTest` (4 herné roky bez hráčov, 2 seedy). Sú to merania; padnú len pri porušení účtovných pravidiel alebo kolapse mesta.

| Stratégia | Majetok po roku (štart 200 000 €) | Záver |
|---|---|---|
| Pasívny | 200 000 | základ |
| Sporiteľ (peňažný + dlhopisový fond mesta) | 225 000 – 284 000 (+13 až +42 %) | bez rizika porazí väčšinu aktívnych stratégií |
| Akcionár (kúp a drž všetky NPC akcie) | 292 000 – 348 000 (+46 až +74 %) | najlepšia poctivá stratégia, žiadna práca |
| Špekulant (denne do akcie, čo včera rástla) | 199 800 – 201 500 | momentum nefunguje, poplatky zjedia zisk |
| Dlžník (všetky úvery, do akcií) | 201 700 – 218 900, dlh do 3 000 | úver bez zástavy má strop 3 000 € → pri týchto majetkoch mŕtva mechanika |
| Obchodník (trh mesta ↔ 2 cudzie mestá, s.r.o. 150 000 €) | 265 000 – 280 000 (+33 až +40 %) | funguje, brzdí ho 6 zásielok naraz |
| Monopolista (skúpi chlieb, predáva o 50 % drahšie) | 33 000 – 36 000 (−83 %) | trh sa skúpiť nedá, mesto dorába zásobu |
| Podvodník + komplic | +170 636 € za 36 dní | Z4, dominantná stratégia, kým sa neopraví |

**Peniaze v meste (bez hráčov, 4 roky):** peňažná zásoba je stabilná (575 000 → 600 000 až 690 000 €), 10 NPC firiem žije stále, obe banky tiež, jeden krach firmy asi za 200 dní (nahradí ju nová). Krach bez príčiny som nenašiel.
- **Magnáti vysajú mesto.** Za rok majú 3 magnáti 330 000 € (54 % všetkých peňazí), po 2 rokoch 385 000 – 437 000 € (65 %). Domácnosti padnú z 360 000 € na 68 000 – 83 000 € po roku a 35 000 – 45 000 € natrvalo. Magnáti peniaze neutrácajú. Kúpna sila zákazníkov je po roku pätinová.
- **Ceny skáču.** Košík trhu sa hýbe medzi 114 % a 210 % základných cien bez trendu; sadzba CB medzi 0,5 % a 2,9 %.
- **Burza tlačí peniaze hráčom.** Dividendy hráčom a výnosy fondov platí účet `market:city` z ničoho: za rok 48 000 – 78 000 € na dividendách a 39 000 – 82 000 € na fondoch pri 9 hráčoch. Preto akcionár a sporiteľ zarábajú bez toho, aby to niekomu v meste chýbalo.

## Krok 5 – výkon
Test: `audit/PerformanceTest` (N hráčov, každý firma s 3 zamestnancami, úver, podiel vo fonde, predajňa, dodávka vopred, 4 objednávky). Stroj: cloud kontajner, nie MacBook Air M4.

| Hráčov / firiem | Účtov | Denná dávka pred opravou | Po oprave | 7. deň po oprave | Uloženie + načítanie |
|---|---|---|---|---|---|
| 0 (len NPC) | 47 | 1,5 ms | 1,2 ms | 1,7 ms | 118 ms |
| 200 | 447 | 15 ms | 7,7 ms | 8,3 ms | 204 ms |
| 1 000 | 2 047 | 223 ms | 60 ms | 69 ms | 242 ms |
| 3 000 | 6 051 | 3 005 ms | 496 ms | 647 ms | 456 ms |

**V1 (opravené):** rebríček majetku (`power/`) prechádzal pre každého hráča a každú akciu všetky úvery a pre každú firmu všetky firmy. `CreditBook.sharePledgesOf` (zoznam podľa dlžníka) a jeden prechod firiem v `StandingBook.onNewDay`. Správanie sa nemení (JUnit 180/180, GameTesty 52/52).
**Zostáva:** časť „moc“ (noviny, magnáti) stále rastie rýchlejšie než počet firiem: pri 3 000 firmách 420 ms z 496 ms. Pre súkromný server (desiatky firiem) je dávka pod 10 ms. 7-dňová dávka nie je výrazne drahšia než denná.

## Návrhy
**Stav 22. 12. (neskôr): N1 až N6 vyriešené, Z4 opravená, pozri [docs/economy/36](../economy/36-uzavretie-economy.md).** Pôvodné znenie návrhov:

- **N1 – Z4, vstup na burzu.** Varianty: (a) peniaze z predaja akcií pri vstupe idú na účet firmy, nie majiteľovi, a dividenda je 4 týždne po vstupe najviac zisk posledného výkazu; (b) do ziskov pre burzu sa nerátajú tržby od hráča, ktorému majiteľ v tom istom období poslal peniaze; (c) trh zaplatí pri vstupe najviac 1× priemerný týždenný zisk namiesto hotovosti firmy. Odporúčam (a) + (b). Pri (a) by dvojica zo simulácie získala 0 € namiesto 170 636 €.
- **N2 – magnáti.** Magnát nech míňa: týždenne 2 – 3 % hotovosti späť domácnostiam (spotreba, mzdy služobníctva) alebo strop hotovosti 60 000 € a zvyšok do nových firiem. Cieľ: domácnosti neklesnú pod 150 000 €.
- **N3 – výnosy z ničoho.** Fondy mesta: výnos naviazať na sadzbu CB (dnes 13 – 42 % ročne pri sadzbe 0,5 – 2,9 %). Dividendy z NPC firiem platiť z účtu firmy, nie z `market:city`.
- **N4 – úver bez zástavy.** Strop 3 000 € je pri firmách s imaním 5 000 – 50 000 € bezvýznamný; navrhujem 10 000 / 25 000 / 60 000 € podľa známky.
- **N5 – banka hráča (súvisí s opravou Z3).** Presun účtu hráča teraz prenáša len povinnú rezervu 10 % namiesto 100 % zostatku. To mení schválený docs/economy/29; ak má ostať 100 %, treba zakázať výber týchto rezerv vlastníkom.
- **N6 – pád servera.** Predmety hráča sa ukladajú pri odhlásení, stav Economy až pri automatickom uložení sveta. Po páde môže hráč mať bankovky aj zostatok. Navrhujem uložiť Economy pri každom výbere a vklade hotovosti nad 1 000 €.

## Neoverené
- Nič v skutočnej hre (klient, obrazovky, dvaja prihlásení hráči, odpojenie počas otvoreného menu). Simulácia beží nad jadrom bez Minecraftu.
- Falošné sieťové pakety a duplikácia predmetov cez sloty: len čítaním kódu, bez vlastných GameTestov.
- Pád servera uprostred operácie (N6) a neatomické ukladanie 7 súborov stavu: len úvaha, bez testu.
- Banka hráča, poisťovňa, noviny, private equity, hedge a infraštruktúra nemali v ročnej simulácii vlastnú stratégiu; pokrýva ich len náhodný test (bez porušenia knihy).
- Prečo akcionárovi po roku ostala väčšina majetku v hotovosti (predpoklad: prevzatia a odkupy magnátmi), som nedohľadával.
- Výkon na MacBooku Air M4 a s plnou knihou transakcií (v teste je strop 20 000 záznamov).
- Vlastná kótovaná firma vo vlastnom akciovom fonde, opakované IPO a delist, `CreditBook.seize` pri prázdnych rezervách banky.
