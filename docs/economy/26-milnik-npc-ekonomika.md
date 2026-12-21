# Economy – míľnik NPC ekonomika (17, bod 5)

Stav k 2026-12-21. Vetva `claude/project-thread-e5yn90`. Čísla sú ilustračné (config `serverconfig/realms_economy-npc.toml` + `NpcRules`).

## Dohodnuté (zo schválených 03, 12, 16, 17, len implementované)
- Domácnosti ako 12 skupín na mesto: 3 triedy (chudobní, stredná trieda, bohatí) × 4 povahy (opatrní, chamtiví, verní, pohodlní). Každý herný deň mzda → jedlo, bývanie, remeslá a služby → úspory.
- Výber banky podielmi (cena, sieť, reputácia, vernosť), nie víťaz berie všetko; pri zmene odchádza len časť vkladov a pomaly. Verní takmer nemenia banku.
- NPC firmy sú dátové záznamy: cena = náklady + marža, pri konkurencii klesá; platia mzdy, nakupujú suroviny, berú úvery, pri zisku rastú, pri dlhodobej strate krachujú a zvyšok peňazí ide veriteľskej banke. Vznikajú podľa ziskovosti odvetvia s limitom podľa veľkosti mesta.
- Výkon: všetko raz za herný deň v jednej dávke; úroky, dividendy, výsledky, vznik a krach firiem raz za 7 dní; pri vypnutej hre nič, žiadne entity ani načítané chunky.
- Peniaze len v jednej účtovnej knihe, súčet = 0. Nové peniaze vzniknú raz pri založení mesta (verejne zapísaný počiatočný majetok) a ďalej len úvermi bánk a CB; splátkou zanikajú.

### Rozhodnutia zakladateľa 21.12. (2. kolo)
- **Firmy krachujú postupne, aj zakladajúce firmy mesta.** Stratový týždeň bez rezervy na mzdy posunie firmu o stupeň: 1 ťažkosti → 2 reštrukturalizácia (banka už nepožičia, prepúšťa 20 %) → 3 konkurz (prepúšťa 33 %, posledná šanca) → ďalší zlý týždeň zánik. Ziskový týždeň vráti firmu o stupeň späť. Každý stupeň je verejná udalosť (podklad pre nástenku a burzu).
- **Dividendy podľa podielov.** Každá firma má vlastníkov s podielmi; zakladajúce firmy vlastnia domácnosti strednej (20 %) a bohatej triedy (80 %) podľa počtu domácností, novú firmu 100 % skupina, ktorá vložila kapitál. Pri zániku ide zvyšok po veriteľoch vlastníkom podľa podielov.
- **Banky požičiavajú aj z vkladov** (čiastočné rezervy): úver vytvorí nové peniaze na úverovom účte banky, splátka ich zruší. Banka požičia najviac toľko, aby rezervy (jej účet) pokryli aspoň 10 % vkladov (nezverejnené). Rovnaký model použije banka hráča.
- **Runy a krachy bánk:** pri reputácii pod 30 alebo nedostatku rezerv vypukne panika, ľudia berú vklady 4× rýchlejšie (verní 2×). Banka bez rezerv žiada núdzový úver CB; Mestskú banku CB zachráni vždy (systémová), Kupeckú len do limitu 3 000 €. Bez pomoci banka skrachuje: vkladatelia v nej prídu o 30 % vkladov, zvyšok, rezervy aj úvery firiem prevezme najsilnejšia banka. Nedobytný úver odpíše banka zo svojho kapitálu; ak nemá z čoho, krachuje.
- **Dotácia mesta** áno; výšku určí cenník tovarov a služieb (vlákno trhu). Mzdy a ceny NPC sa naň napoja cez `MarketPort`, keď bude cenník v main.

## Implementované
- `npc/NpcEconomy`: denná dávka (práca a mzdy, nákupy domácností, suroviny remesiel z baníctva, nábor, ceny, presun vkladov) a 7-dňová (úroky z úverov a vkladov, splátky, dividendy vlastníkom, výsledok firmy ako verejná udalosť `npc_firm_week`, krach, nová firma, sadzby NPC bánk).
- Druhá NPC banka **Kupecká banka** (vyšší úrok, menšia sieť, nižšia reputácia) vedľa Mestskej banky. Banka pri nízkom kapitáli zníži úrok z vkladov a stráca reputáciu.
- 8 NPC firiem = tie isté firmy, sektory a typy ako v koncepte burzy (22): Mlyny Zlatý klas, Rybárske cechy, Železné vrchy, Strieborná žila, Kováčsky cech, Tkáčovňa Modrá niť, Kamenársky dom, Prístavné sklady. Burza tak neskôr môže brať skutočné výsledky firiem namiesto vymyslených.
- Rozhrania: `MarketPort` (trh dostáva dennú spotrebu obyvateľov, vracia cenový index sektora), `BankOffer` (banka hráča sa pripojí ako ďalšia banka), `FirmRecord` (dočasné, kým nie je zlúčené API firiem z PR 6).
- Obrazovka **Ekonomika mesta** (tlačidlo v pokladni CB): Domácnosti (3 karty tried, graf práce a potrieb za 30 dní, veta „prečo“), Banky (vklady, podiel, úrok, sieť, reputácia, kapitál, ako si ľudia vyberajú), Firmy (odvetvie, typ, ľudia, cena, zisk za 7 dní).
- Uloženie v samostatnom súbore `data/realms_economy_npc.dat` (peniaze ostávajú v knihe).

## Návrh Claude (platí, ak zakladateľ nenamietne)
1. **Veľkosť mesta:** 200 domácností (120 / 60 / 20), mzdy 80 / 150 / 400 € za deň (cenník v reálnych eurách schválený 21.12., ceny NPC len v celých eurách). Zamestnanosť sa ustáli okolo 70 %, potreby sú naplnené na ~99 %.
2. ~~Zakladajúce firmy nekrachujú~~ – nahradené rozhodnutím o postupnom krachu.
3. Firma drží rezervu na 5 dní nákladov, dividenda je 80 % prebytku nad ňou a nevypláca sa v ťažkostiach.
4. ~~Banky požičiavajú len z kapitálu~~ – nahradené rozhodnutím o úveroch z vkladov. Banka s nízkymi rezervami zvyšuje úrok z vkladov (bojuje o vklady), banka s dostatkom rezerv a bez výnosu z úverov ho znižuje (až na 0), aby si nejedla kapitál; v pokojnom meste tak banka sama od seba nekrachuje (overené 720 dní pri súčasných aj navrhnutých cenách); núdzový úver CB spláca, keď má kapitál nad cieľom.
5. **Počiatočný majetok mesta** vznikne raz pri prvom dni (úspory domácností 360 000 €, kapitál firiem 95 000 €, bánk 2 × 60 000 €, spolu 575 000 €; s pokladnicou mesta 25 000 € (trh) je dotácia mesta 600 000 €, schválené 21.12.), zapíše sa verejne.
6. **Mzdy týždenne** (zakladateľ sa 21.12. pýtal, prečo nie týždenne alebo mesačne; navrhujem týždenne): sadzba 80 / 150 / 400 € je za deň, výplata raz za 7 herných dní (robotník 560 €). Firma si odpracované mzdy vedie ako záväzok a na výplatu si včas požičia; domácnosť si peniaze rozloží do ďalšej výplaty. Simulácia 720 dní: potreby ~97 % počas celého týždňa. Interval je jedno číslo (`wagePeriodDays`), mesačne = 30.
7. Úrok bánk sa udáva za 7 dní (Mestská 0,10 %, Kupecká 0,25 %).

## Napojenie na Firmy (PR 6, zlúčené)
NPC firmy sú zapísané v registri mesta cez `registerNpc` (`OwnerKind.NPC`, zakladajúce ako a.s., nové ako s.r.o.) a platia z účtu registra `company:<id registra>`, takže register im počíta výsledok ako hráčskym firmám. Zánik NPC firmy firmu v registri zatvorí. Transakcie používajú spoločné `WAGE`, `LOAN`, `LOAN_REPAYMENT`, `INTEREST`, `DIVIDEND`, `COMPANY_CAPITAL`; vlastné ostali `NPC_SEED`, `NPC_SALES`, `NPC_INPUTS`, `NPC_BANKRUPTCY`.

## Mena (rozhodnutie zakladateľa 21.12.)
Mena je € bez krytia, hotovosť sú bankovky (vlákno meny), diamantový štandard zrušený. Kniha v celých eurách; ceny NPC firiem sú len v celých eurách (`priceStepCenti = 100`). Založenie mesta je jedna verejná transakcia `NPC_SEED` (575 000 €).
