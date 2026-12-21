# Economy – míľnik NPC ekonomika (17, bod 5)

Stav k 2026-12-21. Vetva `claude/project-thread-e5yn90`. Čísla sú ilustračné (config `serverconfig/realms_economy-npc.toml` + `NpcRules`).

## Dohodnuté (zo schválených 03, 12, 16, 17, len implementované)
- Domácnosti ako 12 skupín na mesto: 3 triedy (chudobní, stredná trieda, bohatí) × 4 povahy (opatrní, chamtiví, verní, pohodlní). Každý herný deň mzda → jedlo, bývanie, remeslá a služby → úspory.
- Výber banky podielmi (cena, sieť, reputácia, vernosť), nie víťaz berie všetko; pri zmene odchádza len časť vkladov a pomaly. Verní takmer nemenia banku.
- NPC firmy sú dátové záznamy: cena = náklady + marža, pri konkurencii klesá; platia mzdy, nakupujú suroviny, berú úvery, pri zisku rastú, pri dlhodobej strate krachujú a zvyšok peňazí ide veriteľskej banke. Vznikajú podľa ziskovosti odvetvia s limitom podľa veľkosti mesta.
- Výkon: všetko raz za herný deň v jednej dávke; úroky, dividendy, výsledky, vznik a krach firiem raz za 7 dní; pri vypnutej hre nič, žiadne entity ani načítané chunky.
- Peniaze len v jednej účtovnej knihe, súčet = 0. NPC toky peniaze len presúvajú; nové vzniknú jediný raz pri založení mesta (verejne zapísaný počiatočný majetok).

## Implementované
- `npc/NpcEconomy`: denná dávka (práca a mzdy, nákupy domácností, suroviny remesiel z baníctva, nábor, ceny, presun vkladov) a 7-dňová (úroky z úverov a vkladov, splátky, dividendy vlastníkom, výsledok firmy ako verejná udalosť `npc_firm_week`, krach, nová firma, sadzby NPC bánk).
- Druhá NPC banka **Kupecká banka** (vyšší úrok, menšia sieť, nižšia reputácia) vedľa Mestskej banky. Banka pri nízkom kapitáli zníži úrok z vkladov a stráca reputáciu.
- 8 NPC firiem = tie isté firmy, sektory a typy ako v koncepte burzy (22): Mlyny Zlatý klas, Rybárske cechy, Železné vrchy, Strieborná žila, Kováčsky cech, Tkáčovňa Modrá niť, Kamenársky dom, Prístavné sklady. Burza tak neskôr môže brať skutočné výsledky firiem namiesto vymyslených.
- Rozhrania: `MarketPort` (trh dostáva dennú spotrebu obyvateľov, vracia cenový index sektora), `BankOffer` (banka hráča sa pripojí ako ďalšia banka), `FirmRecord` (dočasné, kým nie je zlúčené API firiem z PR 6).
- Obrazovka **Ekonomika mesta** (tlačidlo v pokladni CB): Domácnosti (3 karty tried, graf práce a potrieb za 30 dní, veta „prečo“), Banky (vklady, podiel, úrok, sieť, reputácia, kapitál, ako si ľudia vyberajú), Firmy (odvetvie, typ, ľudia, cena, zisk za 7 dní).
- Uloženie v samostatnom súbore `data/realms_economy_npc.dat` (peniaze ostávajú v knihe).

## Návrh Claude (platí, ak zakladateľ nenamietne)
1. **Veľkosť mesta:** 200 domácností (120 / 60 / 20), mzdy 6 / 14 / 30 € za deň. Zamestnanosť sa ustáli okolo 70 %, potreby sú naplnené na ~99 %.
2. **Zakladajúce firmy mesta nekrachujú** (sú na burze); pri dlhej strate prepustia tretinu ľudí. Krachovať môžu len firmy, ktoré vzniknú počas hry.
3. **Dividendy NPC firiem** idú bohatým (80 %) a strednej triede (20 %); firma drží rezervu na 5 dní nákladov.
4. **NPC banky požičiavajú len z vlastného kapitálu** (vklady domácností nepožičiavajú). Požičiavanie vkladov a povinné rezervy prídu s bankou hráča, aby obe banky fungovali rovnako.
5. **Počiatočný majetok mesta** vznikne raz pri prvom dni (úspory domácností, kapitál firiem a bánk, spolu ~41 000 €), zapíše sa verejne. S diamantovým štandardom treba rozhodnúť, či ho kryje rezerva CB.
6. Úrok bánk sa udáva za 7 dní (Mestská 0,10 %, Kupecká 0,25 %).

## Po zlúčení PR 6 (firmy)
NPC firmy sa zapíšu do spoločného registra ako `OwnerKind.NPC` cez `registerNpc(...)`; typy transakcií prejdú na spoločné `WAGE`, `LOAN`, `LOAN_REPAYMENT`, `INTEREST`, `DIVIDEND`, `COMPANY_CAPITAL`. Účty (`company:<id>`, `household:city:<trieda>_<povaha>`) sa nemenia.
