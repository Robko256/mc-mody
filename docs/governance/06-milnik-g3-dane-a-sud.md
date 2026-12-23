# Míľnik G3 – dane, rozpočet, súd a Political Imperator
23. 12. 2026. Nadväzuje na [05](05-milnik-g2-politika.md). Čísla sú návrh na testovanie, okrem rozhodnutí zakladateľa (4 dane 0–50 %, tresty hráčov bez väzenia).

## Čo sa dá v hre
1. **Štátna pokladnica** (nový blok) otvorí okno Financie: Príjmy, Dane, Rozpočet, Súd a pre zakladateľa Imperátor. Sudcovský stolec otvorí to isté okno na súde. Medzi správou, politikou a financiami sa prepína tlačidlom.
2. **Štyri dane 0–50 %** po 5 %, sadzba sa vyberá kliknutím a hneď vidno vplyv na náladu a zatajovanie. Kto rozhoduje, určuje ústava.
   - z príjmu: denne zo mzdy, podielov na zisku, výberov z firmy a úrokov; platia obyvatelia aj hráči občania,
   - zo zisku: firmy raz za 7 dní, strata sa nedaní,
   - z predaja: firmy ju pripočítajú k cenám a odvedú z tržieb,
   - z pozemkov: raz za 7 dní z podnikov a domov; chudobní neplatia.
3. **Dva hospodárske zákony:** progresívna daň z príjmu (chudobní polovica, bohatí o polovicu viac) a jedlo bez dane z predaja.
4. **Rozpočet:** percentá z priemerného denného príjmu na sociálne dávky, školy a lekárov, stavby, pomoc firmám a stráže. Zvyšok ostáva v pokladnici. Kto o rozpočte rozhoduje, môže poslať aj jednorazovú sumu.
5. **Súd:** hráč žiada späť peniaze, ktoré inému hráčovi zaplatil. Dôkaz je účtovná kniha za 28 dní, žalovaný uzná alebo poprie, o 3 dni rozhodne sudca. Okno ukáže, či rozhodli dôkazy, omyl alebo nadŕžanie bohatšiemu. Súdia sa aj firmy a štát proti firmám, ktoré tajili dane.
6. **Nezaplatený dlh:** po 7 dňoch exekútor (+10 %, siaha aj na firmy dlžníka), po 14 dňoch zákaz úradu a podnikania na 28 dní. Hlava štátu môže udeliť milosť. Väzenie pre hráčov nie je.
7. **NPC strany** samy navrhujú dane a rozpočet podľa svojho vzťahu k trhu, zákony, dane a rozpočet sa striedajú po týždni.
8. **Political Imperator:** oddelený cheat pre zakladateľa, dá sa vypnúť v nastavení modu. Udržanie pri moci, okamžité návrhy, víťaz volieb, nálada, peniaze z ničoho. Každé použitie ostane v kronike.
9. Zmena dane ide na nástenku, do novín a občanom do četu.

## Predpoklady (návrh)
- Mesto z Economy zdaňuje len **najstarší štát**, kým mestá nerozdelí Civilization. Ostatné štáty žijú z vkladov.
- Hodnota pozemkov na 7 dní: firma 200 € + 30 € na zamestnanca, domácnosť strednej triedy 40 €, bohatá 200 € (pri základnej mzde 240 €, inak podľa cenovej hladiny).
- NPC zatajujú časť dane: rastie nad sadzbou 10 %, klesá s náladou a s výdavkami na stráže. Hráč daň nezatají (podvody prídu v G4).
- Firma NPC zaplatí naraz najviac polovicu peňazí, aby ju daň nezabila za deň.
- Hospodársky model mení bolesť z daní, účinok služieb a zatajovanie; merkantilizmus oslobodzuje vývoz, komunizmus berie najmenej 50 % zisku, feudalizmus viac z pozemkov.
- Súdny poplatok 5 %, najmenej 10 €. Kto poprie, čo kniha jasne ukazuje (dôkazy od 70 %), platí štátu pokutu 10 %.
- Peniaze sa len presúvajú; jediná výnimka je Imperátor, a tá ide ako operátorská emisia v účtovnej knihe.

## Merané na skutočnej ekonomike mesta (84 dní, `FiscalTest`)
| Nastavenie | Nálada | Potreby | Výber za týždeň |
|---|---|---|---|
| bez daní | 56 % | 95 % | 0 € |
| 15 % a služby | 69 % | 97 % | 261 000 € |
| 30 % a služby | 59 % | 86 % | 459 000 € |
| 50 % a služby | 46 % | 99 % | 749 000 € |
| dane podľa NPC strán | 83 až 91 % | 92 až 93 % | 133 000 až 186 000 € |

Keď sa vybrané peniaze nemíňajú, mestu chýbajú a firmy strácajú tržby. Preto má nový štát rozpočet predvyplnený na 80 % a okno varuje, keď v pokladnici leží aspoň 30 % peňazí mesta.

## Čo ešte nič nerobí
Úplatky, predražené zákazky a vyšetrovanie (G4). Clá, štátne firmy a dlhopisy (G5). Súd zatiaľ rieši len peniaze medzi hráčmi, dane a spory firiem.

## Technika
`core/Fiscal` číta nové pohyby knihy raz za deň (`State.taxCursor`), `core/Court`, `core/Imperator`; okno `client/FinanceScreen`. V Economy pribudli typy `TAX` a `STATE_SPENDING`, daň v cene (`NpcEconomy.setSalesTax`) a `api/BusinessBan`. Testy `FiscalTest`, GameTesty `gov_treasury`, `gov_court_money`, `gov_finance_cheats`.
