# Economy – míľnik Firmy (17, bod 3)

> Zmenené 22. 12. 2026, platí [36](36-uzavretie-economy.md): pribudol platený účtovník.

Stav k 2026-12-21. Vetva `claude/project-thread-5nlgm7`. Čísla sú ilustračné a budú v serverovom configu (sekcia `companies`).

## Dohodnuté (zo schválenej koncepcie 03, 09, 10, 16, 17, len implementované)
- Typ firmy ≠ právna forma. Formy: živnosť, 1-os. s.r.o., s.r.o., a.s. Finančná firma nie je živnosť; banka a poisťovňa len a.s.; holding len a.s. (09, tabuľka v `CompanyType`).
- Licencie: plná (banka, poisťovňa, investičná spoločnosť) a ľahká (nebankovka, SBS, exekútor, audítor, úverový register).
- Založenie: typ a forma (meno jedinečné v meste) → imanie z účtu → firma dostane účet v banke → automatický zápis do registra mesta (+ licencia) → zamestnanci. Bez limitu počtu firiem, ale každá stojí.
- Mzdy každý herný deň, výsledok firmy raz za 7 herných dní (10, bod 1; staršia veta v 09 „mzdy každých 7 dní“ je tým nahradená).
- Evidencia: karta „Výsledok firmy“ – 3–5 čísel, graf, jedna veta vysvetlenia (03, 10). Vidí ju vlastník.
- Peniaze firmy sú len zostatok účtu v jednej účtovnej knihe. NPC firmy sú tie isté záznamy v tom istom registri (16).

## Rozhranie firmy (na schválenie skôr, aby naň stavali NPC firmy a banka hráča)
- `api/CompanyApi`: založenie, register mesta, firmy vlastníka, voľnosť mena, licencia, vklad a výber vlastníka, zamestnanci (prijať, upraviť, prepustiť), rozpracované obdobie a posledný výsledok, zatvorenie.
- `core/company/`: `Company` (stabilné ID, meno, typ, forma, vlastník hráč/NPC, mesto, banka, imanie, licencia, stav), `CompanyType` (katalóg 09 s formami, licenciou a fázou), `LegalForm`, `LicenseKind`, `Employment` (mzda ide na ľubovoľný účet – hráč alebo NPC domácnosť), `CompanyReport` (tržby, mzdy, náklady, zisk, zostatok, graf po dňoch, nezaplatené mzdy, veta), `CompanyFlow`, `CompanyRefusal`, `CompanyResult`, `FoundingRequest`.
- Účet firmy: `company:<id>`. Pokladnica mesta: `city:<mesto>` (nový druh účtu `CITY`).
- Nové typy transakcií: `COMPANY_CAPITAL` (vklad vlastníka), `COMPANY_WITHDRAWAL` (výber vlastníka), `WAGE` (mzda), `REGISTRY_FEE` (poplatok registra a licencie) a všeobecné `LOAN`, `LOAN_REPAYMENT` (úver komerčnej banky, nie je zisk ani náklad), `INTEREST` (úrok = náklad/tržba), `DIVIDEND` (výplata vlastníkom) pre banku hráča a NPC firmy.
- **Výsledok sa počíta sám:** kto firme platí (trh, terminál, NPC domácnosť), urobí obyčajný prevod na účet firmy. Register každý pohyb zaradí: príjem = tržba, okrem vkladu vlastníka a úveru; výdaj = náklad, okrem miezd (vlastná položka), výberu vlastníka a splátky istiny. Trh ani NPC ekonomika teda nemusia nič hlásiť.
- **Banka hráča** bude firma typu `BANK` (len a.s., plná licencia od CB). `CommercialBank` dostane odkaz na ID firmy; zisk banky = zostatok účtu firmy.

## Návrh Claude (platí, ak zakladateľ nenamietne)
1. **Minimálne imanie:** živnosť 0 zl., 1-os. s.r.o. 200 zl., s.r.o. 500 zl., a.s. 2 000 zl. Ľahká licencia aspoň 500 zl., plná licencia aspoň 10 000 zl. (kotva: robotník 10 zl./deň).
2. **Poplatky mestu:** zápis do registra 20 zl., ľahká licencia 50 zl., plná licencia 500 zl. Idú do pokladnice mesta (Governance ich neskôr môže meniť).
3. **Meno:** 3–32 znakov (písmená vrátane diakritiky, číslice, medzera, bodka, pomlčka, &), jedinečné v meste bez ohľadu na veľké písmená.
4. **Nezaplatené mzdy:** firma vyplatí, koľko má, zvyšok sa zapíše ako nezaplatený. NPC pracovníci po 3 dňoch bez mzdy odídu, hráč dostane správu. Automatický krach príde až s úvermi (banka hráča), lebo bez veriteľov nie je komu majetok dať.
5. **Zatvorenie:** vlastník firmu kedykoľvek zatvorí, zamestnanci sú prepustení, zostatok sa vráti vlastníkovi. Meno ostane obsadené 7 dní (ochrana pred zámenou).

## Implementované (2026-12-21)
- **Register firiem** (`core/company/CompanyRegistry`, implementuje `CompanyApi`): založenie s kontrolou mena, formy, fázy a imania; poplatky do pokladnice mesta; licencia podľa typu; vklad a výber vlastníka; zamestnanci; zatvorenie (zostatok späť vlastníkovi, meno obsadené 7 dní); NPC firmy cez `registerNpc`. Dvojklik pri založení nezaloží dve firmy (ID požiadavky, platí aj po uložení).
- **Mzdy** každé ráno (denná dávka) z účtu firmy jednou transakciou; čo firma nezaplatí, zapíše sa ako nezaplatené; NPC pracovníci po 3 dňoch bez mzdy odídu.
- **Výsledok firmy** sa skladá sám z pohybov na účte firmy (register počúva knihu, po nohách transakcie). Raz za 7 dní sa obdobie uzavrie (udalosť `company_report`). Rozpracované obdobie sa dá pozrieť kedykoľvek.
- **Blok Register firiem** (recept: kniha – pierko – kniha, 3× drevená doska, 3× dosky) a obrazovka: Moje firmy (zoznam so zostatkami), Založenie (typ, forma, imanie, podmienky registra naživo), karta Výsledok firmy (tržby, mzdy, ostatné náklady, zisk, zostatok, graf zisku po dňoch, jedna veta vysvetlenia, prepínač toto/minulé obdobie), Ľudia a mzdy (NPC pracovníci: počet a mzda; hráč na serveri: meno a mzda; prepustenie).
- **Terminál firmy**: vydá ho register za poplatok banky, ktorý platí firma; platby zákazníkov idú na účet firmy ako tržba. Položí ho a cenu nastaví vlastník firmy.
- Uloženie: časť `companies` v ekonomických dátach sveta; svet z míľnika 1–2 dostane prázdny register. Config sekcia `companies`.

### Návrh Claude (doplnené pri implementácii)
6. **NPC pracovníci** zatiaľ len stoja peniaze (mzda ide domácnostiam `household:city:poor_cautious`). Výkon (výroba) príde s trhom a Civilization; dovtedy firma zarába len predajom cez terminál firmy, neskôr na trhovisku.
7. **Hráča zamestnať** môže vlastník len keď je zamestnanec v hre (podľa mena); zamestnanec dostane správu. Súhlas zamestnanca a výpoveď z jeho strany prídu s multiplayerom.
8. **Vzhľad bloku** je dočasný (dub, knihy, register s pečiatkou); finálny vzhľad jedným kolom na konci míľnika.

## Úprava po spätnej väzbe zakladateľa (21.12., 2. kolo)
Zakladateľ: UI chaotické, register bude chaotický, blok má byť vyšší (nie jeden blok), grafika sa páči.
- **Blok** je dvojblok (spodok = pult s knihami a registrom, hore skriňa s knihami, rímsou a mosadznou tabuľkou), rovnaký vzor ako bankomat. Dá sa položiť len s voľným miestom nad ním; padá len zo spodnej polovice.
- **Obrazovka v2** – vždy len jedna vec naraz:
  - úvod so záložkami **Moje firmy** (karty firiem: meno, zostatok, typ, trend ▲ zisk / ▼ strata za posledných 7 dní, „nová“) a **Register mesta** (všetky aktívne firmy v meste: meno, typ, forma; NPC firmy označené „(mesto)“; stránkovanie po 10);
  - **založenie v 3 krokoch** s ukazovateľom (1 Typ → 2 Forma → 3 Meno a imanie), v každom kroku len jedna otázka; typ sa vyberá klikom (odvetvia vľavo, typy vpravo, typ s licenciou označený), forma klikom na jednu zo 4 kariet (minimum imania, ručenie; nepovolené sivé) – bez preklikávania šípkami (zakladateľ 21.12.); podmienky (licencia, minimum, poplatky) pri type, zhrnutie a jedna veta „prečo nie“ pri poslednom kroku; tlačidlo nesie cenu („Založiť za 620“);
  - **firma so 4 záložkami**: Výsledok (prepínač toto obdobie / minulých 7 dní, 5 čísel, graf, veta), Peniaze (zostatky, vklad/výber so sumou na tlačidle, posledné pohyby), Ľudia, Údaje (licencia, imanie, založenie, terminál za poplatok, zatvorenie s potvrdením).
- Vzor (záložky + kroky + karty) je podklad pre jednotný UI systém Economy (vlákno „Zjednotiť a sprehľadniť UI Economy“); register sa mu neskôr prispôsobí.
- **Dohodnuté 21.12.** (zakladateľ schválil cenník v reálnych eurách bez centov), v configu `companies`: register 150 €, ľahká licencia 1 000 €, plná 50 000 €, min. imanie s.r.o. 5 000 €, a.s. 25 000 €, s plnou licenciou 500 000 € (od 22.12. investičná spoločnosť len 50 000 € a licencia 5 000 €). Terminál 300 € je poplatok banky (config `bank.terminal_fee`), mení ho vlákno banky/meny. Starší config (bez `prices_version` = 2) sa pri štarte raz prepíše na nový cenník, takže existujúci svet netreba mazať.

## Výplata miezd týždenne (zakladateľ 21.12.)
- Sadzba mzdy ostáva za deň (robotník 80 €/deň), výplata je raz za obdobie výsledku (7 herných dní) za odpracované dni, zaúčtovaná v poslednom dni obdobia (patrí do jeho výsledku).
- Rozpracované obdobie ukazuje mzdy, ktoré firma už dlhuje (zarobené, ešte nevyplatené).
- Pri prepustení, zmene počtu/mzdy alebo zatvorení firmy sa odpracované dni vyplatia hneď.
- Keď firma na výplatu nemá, NPC pracovníci odídu po 1 nevyplatenej výplate (config `unpaid_paydays_to_quit`); výsledok to vysvetlí vetou.
