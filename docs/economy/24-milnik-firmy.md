# Economy – míľnik Firmy (17, bod 3)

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
