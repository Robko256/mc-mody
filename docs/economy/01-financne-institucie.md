# Economy – finančné inštitúcie: dizajnový brief
Dátum: 20. 12. 2026. Stav: pracovný dizajn z brainstormingu so zakladateľom (chat s Claude), nie implementácia. „Dohodnuté“ = smer potvrdený zakladateľom. „Návrh“ = predložené, zatiaľ neschválené. Všetky čísla sú ilustračné, nie schválený balans.

Tento dokument nevychádza z auditu existujúceho Economy kódu, ktorý je podľa zakladateľa vo vývoji v Claude Code. Pred implementáciou porovnať s aktuálnym stavom kódu, nepredpokladať zhodu a neprepisovať súbežné Economy práce.

## 1. Rámec – dohodnuté
- **Moderné finančné mechanizmy v stredovekom svete.** Úroky, rizikové modely, fondy a trhové podiely fungujú ako dnes; kulisy sú stredoveké až renesančné (kamenné budovy, trezory, pečate, listiny).
- **Na začiatku sveta neexistuje žiadna komerčná finančná inštitúcia.** Existuje len fiktívna centrálna banka ([04](04-centralna-banka.md)). NPC finančné firmy vznikajú postupne ([03](03-zaklad-ekonomiky.md), bod 13). Hráč má šancu byť prvý a vybudovať finančný holding.
- **Voľný trh.** Podnik ľubovoľného ponúkaného typu môže založiť ktokoľvek (hráč, kamarát na SMP, NPC rod). *Aktualizované:* finančné firmy potrebujú licenciu (plnú alebo ľahkú), ktorú vydá centrálna banka automaticky po splnení podmienok – nikto ju nemôže odmietnuť ([09](09-firmy.md), [08](08-regulacia.md)). Byť prvý dáva náskok v dôvere a klientoch, nie zákonnú ochranu. Politická regulácia (stropy, záchrany) patrí do Governance.
- **Čisté roly.** Banka robí bankovníctvo (vklady, úvery, platby a prevody, zmenky, úschova). Poisťovňa poisťuje. Investičná spoločnosť spravuje fondy; *aktualizované:* smie aj viesť burzu a sprostredkovať obchody, banka smie mať zmenáreň (doplnkové činnosti, [09](09-firmy.md)). **Investičná banka ako samostatný typ sa nerobí.**
- **Ďalšie banky a konkurencia sú povolené.** Otázka nie je či, ale ako konkurujú. Hráč musí vedieť vytvárať konkurencieschopné produkty.
- **Konfigurátor bankových produktov** (vklad, úver, platby skladané z parametrov) – zakladateľ potvrdil ako správny smer.
- Burza: rozhodnutá v [07-burza.md](07-burza.md). Podporné inštitúcie: audítor a ratingová agentúra a exekútor sú v katalógu ([09](09-firmy.md)); samostatný maklér nevzniká (sprostredkuje investičná spoločnosť); úverový register a register vlastníctva – otvorené.
- Holding: hráč môže vlastniť banku, poisťovňu a investičnú spoločnosť pod jednou hlavou.
- Hranice s inými modulmi podľa roadmapy: Economy vlastní peniaze, ceny, zmluvy a finančné operácie; Civilization vlastní populáciu, budovy, výrobu a zásoby. Fyzické priestory a zamestnanci finančných podnikov sa môžu neskôr integrovať s Civilization.

## 2. Banka – stav
- Dohodnuté: konfigurátor produktov.
- Návrh parametrov vkladu: pevný/pohyblivý úrok, viazanosť, poplatok za predčasný výber, minimálny vklad, frekvencia pripisovania úrokov.
- Návrh parametrov úveru: úrok + prirážka podľa kreditného skóre, dĺžka a splátky, zábezpeka (pozemok, budova, loď, tovar, bez zábezpeky), cieľová skupina, sankcia pri omeškaní.
- Návrh: platby medzi mestami za poplatok; hodnota služby rastie s počtom pobočiek.
- **Dohodnuté:** pri tvorbe produktu hra **neukazuje odhad, koľko klientov pritiahne**. Cenu si hráč určuje voľne; drahý produkt môže uspieť, ak má podnik reputáciu a klientov.
- Návrh: rezerva v trezore, index dôvery, run na banku ako udalosť s viditeľnými NPC pred pobočkou.

## 3. Poisťovňa
Podrobný návrh: [02-poistovne-navrh.md](02-poistovne-navrh.md). Na odsúhlasenie.

## 4. Investičná spoločnosť a fondy
- Návrh typov: podielový, indexový/ETF, private equity, venture, realitný, komoditný, penzijný. Konfigurátor: stratégia, riziko, poplatky, likvidita, minimum.
- **Private equity: zakladateľ dodá vlastnú predstavu fungovania.** Pracovná poznámka zakladateľa: PE fond by mohol byť bonusom k inému modu, konkrétne k Civilization (prepracované MineColonies) – napr. kupovanie, reštrukturalizácia a predaj podnikov/inštitúcií osád. Hranicu Economy vs Civilization určiť až po jeho popise.

## 5. Dopyt a konkurencia – návrh
- NPC klienti s profilmi (opatrný, chamtivý, lojálny, pohodlný) a bohatstvom; kritériá: cena/výnos, dôvera, dostupnosť, kvalita služby, zvyk. Pravdepodobnostný výber → trhové podiely, nie „víťaz berie všetko“.
- NPC konkurencia vstupuje podľa ziskovosti odvetvia; stratégie lacná / prémiová / riskantná; kopírovanie úspešných produktov s oneskorením; krach riskantného hráča znižuje dôveru v celé odvetvie (nákaza).
- Páky odlíšenia: povesť a kapitál, sieť pobočiek, schopnosti zamestnancov, balíky v holdingu, inovácia produktov, reklama.
- Ťahy hráča: cenová vojna, kúpa konkurenta, prebratie zamestnancov, špecializácia, prevzatie klientov po krachu.

## 6. Ďalšie dohodnuté princípy
- **Čas:** žiadne mesačné obdobia. Najdlhšie zúčtovacie obdobie (napr. poistné) je 7 herných dní.
- **Nastavenia nechať na hráčoch:** limity, vlastné rezervy, kapitál nad minimum licencie, spôsob likvidácie a podobné parametre si každý podnik nastavuje sám. Výnimka: povinné rezervy v centrálnej banke a podmienky licencie. Hra nevynucuje „správne“ hodnoty; zlé nastavenie má mať trhové následky. Hráči môžu mať vlastné metodiky a snažiť sa hýbať trhom.
- **Navrhovať s pohľadom multiplayeru** (SMP s viacerými hráčmi-podnikateľmi), singleplayer ako jeho podmnožina s NPC.
- **Interaktívny sandbox** (artefakt MAGNÁT Economy) slúži na skúšanie výpočtov bánk, poistiek a fondov; vzorce a čísla v ňom sú testovacie.

## 7. Princíp „nie Excel“
Časť finančných činností musí prebiehať vo svete, nie iba v menu: obhliadka zábezpeky alebo poisteného objektu, vymáhanie dlhov, otvorenie pobočky v meste, ochrana trezoru, vyšetrovanie poistného podvodu, run na banku pred budovou. Konkrétne mechaniky doplniť pri každej inštitúcii.

## 8. Vizuálne podklady
Koncepčné PDF z brainstormingu (mimo repozitára): katalóg 37 inštitúcií s variantmi A/B/C a „Finančný holding od nuly“ s ukážkami GUI. Slúžia ako inšpirácia, nie ako schválená špecifikácia.
