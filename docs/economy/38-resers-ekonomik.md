# 38 – Rešerš 45 ekonomík a druhé kolo čísel (23.12.2026)

Stav: **Návrh, nastavené a odsimulované** na vetve `claude/project-thread-hrynar` (PR 29). Nasadí sa po potvrdení zakladateľa.

## 1. Čo ukazujú skutočné ekonomiky

Údaje: Svetová banka (World Development Indicators, stiahnuté 23.12.2026; posledný dostupný rok, rast a inflácia ako medián 2015–2025). Skupina A je 15 najväčších ekonomík, B je 15 krajín okolo mediánu HDP na obyvateľa, C je 15 najchudobnejších. Brazília je náhodou v A aj B. Pomlčka znamená, že údaj chýba.

### A. 15 najsilnejších ekonomík (podľa veľkosti HDP)

| Krajina | HDP/obyv. USD | Rast % | Inflácia % | Úrok z vkladu % | Úrok z úveru % | Úspory % HDP | Spotreba domácností % HDP | Úvery firmám a ľuďom % HDP | Burza % HDP |
|---|---|---|---|---|---|---|---|---|---|
| USA | 90 027 | 2,6 | 2,3 | – | 3,2 | 18,5 | 67,7 | 201,3 | 224,0 |
| Čína | 13 862 | 6,1 | 1,6 | 1,5 | 4,3 | 43,8 | 39,0 | 194,3 | 79,5 |
| Nemecko | 61 283 | 1,2 | 1,7 | – | – | 27,3 | 53,3 | 76,6 | 56,6 |
| Japonsko | 35 951 | 0,8 | 0,8 | 0,3 | 1,0 | 30,6 | 53,6 | 188,7 | 171,6 |
| Spojené kráľovstvo | 57 679 | 1,6 | 2,5 | – | – | 16,1 | 62,2 | 111,8 | 97,0 |
| India | 2 670 | 7,3 | 4,9 | – | 8,6 | 31,7 | 59,0 | 44,0 | 270,1 |
| Francúzsko | 48 985 | 1,6 | 1,1 | 0,8 | – | 21,6 | 54,3 | 106,0 | 85,1 |
| Rusko | 17 547 | 1,8 | 6,7 | 14,6 | 17,1 | 28,6 | 51,3 | 54,6 | 31,8 |
| Taliansko | 43 422 | 1,0 | 1,1 | – | 4,9 | 21,7 | 58,4 | 60,1 | – |
| Kanada | 55 728 | 2,0 | 2,1 | 0,1 | 2,7 | 20,3 | 56,8 | – | 199,1 |
| Brazília | 10 713 | 1,8 | 4,6 | 7,7 | 45,3 | 14,6 | 64,0 | 75,1 | 38,2 |
| Španielsko | 38 690 | 2,9 | 2,0 | – | – | 22,6 | 56,4 | 72,1 | 67,9 |
| Južná Kórea | 36 408 | 2,9 | 1,9 | 2,7 | 4,2 | 35,5 | 49,0 | 159,9 | 146,5 |
| Mexiko | 13 907 | 1,9 | 4,7 | 2,5 | 8,8 | 20,0 | 68,9 | 35,5 | 30,5 |
| Austrália | 65 369 | 2,2 | 1,9 | 1,6 | 5,1 | 22,3 | 52,9 | 133,3 | 113,5 |
| **Medián** | **38 690** | **1,9** | **2,0** | **1,6** | **4,9** | **22,3** | **56,4** | **91,3** | **91,0** |

### B. 15 priemerných ekonomík (okolo mediánu HDP na obyvateľa)

| Krajina | HDP/obyv. USD | Rast % | Inflácia % | Úrok z vkladu % | Úrok z úveru % | Úspory % HDP | Spotreba domácností % HDP | Úvery firmám a ľuďom % HDP | Burza % HDP |
|---|---|---|---|---|---|---|---|---|---|
| Kosovo | 7 880 | 4,6 | 1,6 | 1,3 | 6,7 | 26,5 | 83,0 | 65,5 | – |
| Jamajka | 8 003 | 2,3 | 4,4 | 5,2 | 11,9 | – | – | 45,8 | 51,0 |
| Thajsko | 8 056 | 2,6 | 0,7 | 1,2 | 5,0 | 28,0 | 52,3 | 143,1 | 88,8 |
| Kolumbia | 8 556 | 2,6 | 5,0 | 9,0 | 14,3 | 14,5 | 70,7 | 39,9 | 29,0 |
| Moldavsko | 8 562 | 2,4 | 6,4 | 4,8 | 9,0 | 15,5 | 85,6 | 33,6 | – |
| Gabon | 9 160 | 2,4 | 2,1 | 2,5 | – | 38,4 | 40,4 | 13,4 | – |
| Arménsko | 9 495 | 5,9 | 2,0 | 8,0 | 13,8 | 17,4 | 75,3 | 70,4 | 18,6 |
| Kuba | 9 605 | 0,9 | – | – | – | – | 55,9 | – | – |
| Peru | 9 684 | 3,3 | 3,0 | 4,8 | 12,6 | 20,4 | 63,9 | 39,6 | 31,4 |
| Gruzínsko | 10 045 | 6,1 | 4,0 | 10,6 | 15,9 | 19,2 | 71,5 | 66,7 | – |
| Bielorusko | 10 283 | 1,4 | 6,0 | 6,8 | 10,9 | 27,5 | 53,9 | 29,2 | 5,9 |
| Bosna a Hercegovina | 10 672 | 3,2 | 1,4 | 1,9 | 4,1 | 19,0 | 73,5 | 49,1 | – |
| Brazília | 10 713 | 1,8 | 4,6 | 7,7 | 45,3 | 14,6 | 64,0 | 75,1 | 38,2 |
| Dominikánska republika | 11 059 | 5,0 | 3,6 | 9,8 | 15,3 | 23,8 | 68,7 | 32,8 | – |
| Severné Macedónsko | 11 108 | 2,9 | 1,5 | 2,7 | 5,4 | 27,3 | 67,4 | 53,2 | – |
| **Medián** | **9 605** | **2,6** | **3,3** | **5,0** | **11,9** | **20,4** | **68,1** | **47,5** | **31,4** |

### C. 15 najchudobnejších ekonomík (HDP na obyvateľa, krajiny s HDP nad 5 mld. USD)

| Krajina | HDP/obyv. USD | Rast % | Inflácia % | Úrok z vkladu % | Úrok z úveru % | Úspory % HDP | Spotreba domácností % HDP | Úvery firmám a ľuďom % HDP | Burza % HDP |
|---|---|---|---|---|---|---|---|---|---|
| Afganistan | 417 | 1,7 | 3,3 | – | 14,8 | -2,7 | 97,6 | 3,1 | – |
| Madagaskar | 595 | 4,0 | 7,6 | 12,1 | 60,0 | 15,5 | 72,4 | 16,5 | – |
| Jemen | 634 | -7,2 | – | – | – | -4,8 | 113,5 | – | – |
| Malawi | 636 | 2,5 | 21,0 | – | 37,1 | 4,2 | 75,8 | 7,9 | – |
| Mozambik | 661 | 2,6 | 4,4 | 5,8 | 17,5 | 10,5 | 68,9 | 17,3 | – |
| Somálsko | 673 | 3,5 | – | – | – | – | 123,2 | 5,6 | – |
| Niger | 760 | 5,5 | 2,9 | 6,9 | 5,3 | 21,7 | 68,3 | 9,8 | – |
| Kongo (DR) | 823 | 6,1 | 1,8 | 7,9 | 24,1 | 24,3 | 59,5 | 11,3 | – |
| Sierra Leone | 846 | 4,6 | 14,8 | 7,0 | 21,4 | 10,0 | 88,2 | 5,5 | – |
| Libéria | 910 | 2,5 | 8,8 | 3,8 | 13,0 | – | – | 15,4 | – |
| Etiópia | 933 | 7,6 | 15,8 | – | – | 27,3 | 71,2 | – | – |
| Čad | 1 022 | 4,0 | 4,3 | 2,5 | – | – | 62,8 | 8,3 | – |
| Sýria | 1 057 | 0,4 | 18,1 | – | – | – | 107,3 | – | – |
| Južný Sudán | 1 080 | -10,8 | 68,1 | 0,1 | 14,3 | 6,2 | – | 3,3 | – |
| Rwanda | 1 124 | 8,4 | 5,9 | 10,3 | 16,0 | 19,2 | 68,5 | 22,1 | 19,6 |
| **Medián** | **823** | **3,5** | **7,6** | **6,9** | **16,8** | **10,5** | **72,4** | **9,0** | **19,6** |

### Čo z toho plynie
| | Silné | Priemerné | Chudobné |
|---|---|---|---|
| Inflácia | 2 % | 3,3 % | 7,6 % |
| Úrok z vkladu | 1,6 % | 5 % | 6,9 % |
| Úrok z úveru | 4,9 % | 11,9 % | 16,8 % |
| Rozdiel úver − vklad | asi 3 body | asi 7 bodov | asi 10 bodov |
| Úspory z HDP | 22 % | 20 % | 10 % |
| Úvery v hospodárstve k HDP | 91 % | 47 % | 9 % |
| Burza k HDP | 91 % | 31 % | takmer žiadna |

Výnosy investícií (dlhodobé, vyspelé trhy):
- Akcie: 6,6 % ročne nad infláciu za roky 1900–2025, dlhopisy 1,6 % (UBS Global Investment Returns Yearbook 2026). S infláciou okolo 2–3 % je to asi 9–10 % ročne.
- Americký index S&P 500 od roku 1928: 9,9 % ročne, 73 % rokov v pluse, teda približne každý štvrtý rok strata.
- Portfólio 60 % akcie a 40 % dlhopisy: asi 8 % ročne, najhoršie roky −27 % (1931), −21 % (1937), −18 % (2022).
- Bývanie: približne rovnaký dlhodobý výnos ako akcie (okolo 7 % nad infláciu), ale s menšími výkyvmi (Jordà a kol., The Rate of Return on Everything).
- Dividendy veľkých indexov bývajú 2–4 % ročne, zvyšok výnosu je rast ceny.
- Pekáreň alebo malý obchod: čistý zisk 5–10 % z tržby.

## 2. Päť jednoduchých princípov pre hru
1. **Riziko sa platí.** Vklad a peňažný fond zarobia najmenej a nikdy veľa nestratia. Dlhopisy o niečo viac. Akcie najviac, ale približne každý štvrtý rok sú v strate.
2. **Čas je spojenec.** Výnos fondu sa sám pripisuje k vkladu a zarába ďalej (zložené úročenie). Hráč si kedykoľvek vyberie ľubovoľnú sumu.
3. **Úver je drahší než vklad.** Banka žije z rozdielu. V silnej ekonomike sú to 3 body, v slabej 10.
4. **Peniaze musia obiehať.** Čo domácnosti zarobia, to míňajú; čo si nasporia nad rezervu, postupne minú. Kde peniaze stoja (silné krajiny sporia 22 %, chudobné 10 %), tam firmy nemajú komu predať.
5. **Práca a nápad zarobia viac než držanie.** Dobrá predajňa vynesie majiteľovi toľko ako plat bohatého mešťana, akcie za 100 000 € asi desatinu toho.

Mesto v hre je nastavené ako **silná ekonomika** (nízka inflácia, lacný úver, fungujúca burza). Všetky čísla sú v configu, takže neskôr (Governance) sa dá z mesta urobiť „Luxembursko alebo Rumunsko“.

## 3. Výsledky po druhom kole (12 seedov × 2 roky po 364 dní)

Pozor: od tretieho kola má herný rok 56 dní a platia čísla z `39-bezny-zivot-a-kalendar.md`.
| Čo | Prvé kolo | Druhé kolo | Skutočný svet |
|---|---|---|---|
| Akcia zdravej firmy | +3,5 % (−23 až +44) | **+15,6 %** (−27 až +44), 24 % rokov v strate | jednotlivé akcie okolo 10 % |
| Dividenda | 5,3 % | 5,6 % | 2–4 % |
| Akciový fond | −8 % (−27 až +11) | **+6,9 %** (−8 až +18), 25 % rokov v strate | 9–10 %, 27 % rokov v strate |
| Zmiešaný fond | +0,7 % (−4 až +3) | **+5 %** (−0,5 až +10,7) | 8 %, zlé roky −18 % |
| Realitný fond | +10 % (−15 až +21) | **+7 %** (−0,5 až +15), 8 % rokov v strate | výnos ako akcie, menšie výkyvy |
| Dlhopisový / peňažný fond | 2,1 / 0,4 % | 2,0 / 0,3 % | 3–4 / 1,6 % |
| Akcionár (kupuje a predáva sám) | +1 % | +6,3 % (−19 až +13) | |
| Krachy firiem | 18 zo 180 | 8 zo 191 | |
| Pekáreň dobrá / slabá, vlastný tovar (zisk za rok) | 167 / 143 tis. € | 156 / 109 tis. € | |
| Pekáreň dobrá / slabá, tovar z veľkoobchodu | krach / krach | **+17 tis. € / +3 tis. €** | čistý zisk 5–10 % z tržby |
| Úspory domácností bez hráčov po 4 rokoch | 285 → 455–550 tis. € | 285 → 390–450 tis. € (ustália sa) | |

Poznámka k dividendám: 5,6 % je už viac než v skutočnosti. Vyšší celkový výnos akcií som preto urobil rastom ceny, nie vyššou dividendou.

## 4. Čo sa zmenilo
- **Automatické reinvestovanie.** Výnos fondu sa hráčovi predvolene pripisuje k vkladu. Výplatu na účet si zapne sám; vybrať môže kedykoľvek ľubovoľnú sumu (`reinvest`).
- **Banský reťazec.** Bane dodávajú kameň a kov aj stavbám a skladom, nielen remeslám (`housing_input_bps`). Krachy baní klesli z 13 na 3.
- **Domácnosti míňajú úspory.** Domácnosť (rodina obyvateľov mesta: chudobná, stredná, bohatá) si drží rezervu dve týždenné mzdy a zvyšok postupne míňa na remeslá a služby (`household_reserve_weeks`). Predtým chudobné domácnosti len hromadili peniaze a remeslá s baňami upadali.
- **Zmiešaný fond** má predvolene 40 % dlhopisov, 50 % akcií a 10 % komodít.
- **Realitný fond** je zo 70 % nájom a z 30 % akcie stavebných firiem (`real_sector_pct`, `rent_bps`).
- **Zdravá firma dlhodobo rastie** o 1 % ročne navyše k rastu zisku (`growth_bps`).
- **Veľkoobchod.** Predajňa si môže tovar nechať dovážať od mestských výrobcov za 45 % bežnej ceny (`wholesale_pct`). Peniaze idú výrobcom a cez mzdy späť domácnostiam. Tovar z veľkoobchodu sa predáva len obyvateľom, hráč ho z pultu nevezme.
- **Nájom z tržby** 10 % (`rent_turnover_bps`) ide mestu a to ho vracia domácnostiam.
- **Zručnosť predavačov** zvyšuje kapacitu viac (`skill_serve_pct` 150).

## 5. Otvorené a návrhy riešení
1. **Bohatý hráč a úspory domácností.** Dobrá pekáreň pri najlepšej cene stále zníži úspory domácností z 259 na 175 tis. € za rok, ak majiteľ zisk len drží. Možnosti: (a) nájom z tržby zvýšiť na 15–20 %, (b) daň zo zisku až s Governance, (c) povinná údržba a opotrebenie vybavenia platené remeslám, (d) drahé veci na míňanie (stavby, licencie, vybavenie), ktoré vracajú peniaze mestu. Odporúčam (a) hneď a (d) priebežne.
2. **Pomer predajňa a investovanie.** Predajňa 156 tis. € ročne je asi plat bohatého mešťana (400 € denne = 146 tis. € ročne) a 5-násobok platu robotníka. Akcie za 100 000 € vynesú asi 7–15 tis. €. Ak má byť podnikanie menej výnosné, páka je nájom z tržby.
3. **„Majstri a všetko naraz“** sa pri chlebe neoplatí, pri tortách áno. Je to zámer: luxus patrí k drahému tovaru.
4. **Peňažný a dlhopisový fond** sú nižšie než v skutočnosti (0,3 a 2 %). Dá sa zdvihnúť sadzbou CB.
5. Výnosy fondov a rast cien akcií vypláca účet burzy. Je to rovnaké ako predtým, len pri vyšších výnosoch väčšie.
6. Neoverené: poistné a škody, banka hráča, investičná spoločnosť hráča, noviny, private equity, hedge, magnáti a prevzatia, skutočná hra, viac hráčov, Mac.

Zdroje: data.worldbank.org (WDI), UBS Global Investment Returns Yearbook 2026, FRBSF working paper 2017-25 (Jordà a kol.), awealthofcommonsense.com (história portfólia 60/40).
