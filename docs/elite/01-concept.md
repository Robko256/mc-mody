# REALMS – ELITE: koncepčný dizajn

Dátum: 24. 12. 2026  
Stav: **rozpracovaná koncepcia, nie schválenie implementácie**.  
Kreatívne rozhodnutia: zakladateľ (Šimon). Dokument zachytáva doterajší brainstorming, najnovšie rozhodnutia majú prednosť pred staršími variantmi. Názvy domén sú pracovné.

## 1. Vízia a pevné rozhodnutia

Elite je nadprirodzená mocenská vrstva živého sveta REALMS, popri Economy, Civilization, Governance a budúcom Religion, Magic a World. Nepredstavuje náhradu ekonomiky, politiky ani plnohodnotného survivalu. Či pôjde o vlastný mod alebo súčasť Magic, ostáva na technickú a koncepčnú dohodu. Dizajn Elite sa rieši pred Religion, jeho náboženský význam však zatiaľ neurčujeme.

- **Najviac 7 členov vrátane zakladateľa.** Nie je nutné obsadiť všetky miesta.
- Zakladateľ je automaticky prvým členom a na začiatku disponuje kompletnou vlastnou mocou. Nemusí ju postupne odomykať, získavať z predmetov alebo od iných členov.
- Elita nie je rada rovnocenných jednotlivcov. Zakladateľ má absolútnu nadprirodzenú autoritu nad ostatnými členmi v Overworlde i vo všetkých aktuálnych a budúcich dimenziách vrátane obsahu World.
- Ostatní členovia ho nemôžu nadprirodzenými schopnosťami obmedziť, zbaviť moci, proti jeho vôli ovládnuť ani uväzniť. V prípade potreby si zakladateľ môže vynútiť ich podriadenie. V hernom systéme musí mať táto priorita prednosť pred účinkami ostatných portfólií. Nejde o obchádzanie skutočných serverových/administrátorských oprávnení.
- Jedinou výnimkou je tajná entita Supreme (nižšie).
- Ostatní členovia budú typicky vysoko postavení politici, podnikatelia, finančníci alebo kombinácia týchto rolí. Členstvo bude podmienené mimoriadne náročnými podmienkami; presné požiadavky a spôsob získania ich moci ešte nie sú rozhodnuté.
- Magické čísla 3, 5, 7, 9 a 12/13 majú koncepčný význam pre štruktúru sveta. Okrem stropu Elite zatiaľ nemajú definitívne pridelené funkcie.

## 2. Supreme – schválený základ

> Podrobný schválený návrh z 25. 12. 2026: `02-supreme.md`. Kde sa líši od tejto kapitoly, platí on (najmä pozastavenie moci namiesto odobratia a rozhovor na dvore).

Supreme je tajná entita mimo Elite, nezapočítava sa medzi siedmich. Existenciu Supreme pozná len zakladateľ. Ostatní členovia nemusia vedieť, odkiaľ pochádzajú jeho strategické ciele.

Supreme zadáva ciele, ktoré má zakladateľ spolu s elitou napĺňať. Zakladateľ môže členom prezentovať zadania ako svoje vlastné a určuje spôsob ich plnenia. Motiváciou nie je získanie nových schopností ani artefaktov: **zakladateľ už má všetky svoje schopnosti a pri nesplnení cieľov mu Supreme môže moc odobrať.** Predchádzajúci návrh odmien vo forme odomykania moci je týmto zrušený.

Ciele majú dlhodobý strategický charakter a potenciálne reagujú na stav sveta, hospodárstva, politickú situáciu, dimenzie a činnosť Elite. Nemajú byť len rutinné úlohy typu nazbieraj predmety. Presný pôvod a povaha Supreme, spôsob komunikácie, generovanie a vyhodnocovanie cieľov, lehoty, sankcia, prípadné obnovenie moci a vzťah k Religion sú otvorené. Žiadne samostatné rozhodnutie o koncepcii božstiev.

## 3. Civilný život a mocenské štruktúry

Zakladateľ bude verejne vystupovať predovšetkým ako finančný magnát s rozsiahlym podnikateľským vplyvom naprieč svetom, s podnikmi, investíciami a finančnými inštitúciami. Svoje postavenie si buduje hraním a nadprirodzené schopnosti mu umožňujú ovplyvňovať svet a dostať sa na vrchol; automatické pridelenie majetku ani politickej funkcie nebolo schválené.

V utajení buduje Elite a vlastnú nadprirodzenú organizáciu, ťahá za nitky, využíva agentov a zasahuje do existujúcich spoločenských systémov. Ďalší členovia môžu byť verejne politici, podnikatelia, panovníci, vojenskí predstavitelia alebo pôsobiť v iných rolách. Politická, ekonomická a nadprirodzená moc sú odlišné, vzájomne sa dopĺňajúce vrstvy.

## 4. Transformácia, civilná mágia a tajná identita

Pevná požiadavka: transformovaný hráč nesmie byť pre bežných hráčov verejne identifikovateľný ako jeho civilná postava.

- Pri transformácii sa zobrazí štandardné serverové oznámenie o odpojení hráča (left).
- Zmizne z verejného TAB a zoznamu online hráčov. Nad jeho telom sa nezobrazuje civilné používateľské meno ani bežná menovka. Navonok sa javí, že nie je na serveri ani vo svete pod civilnou identitou.
- Hráč zostáva technicky pripojený. Vzhľad transformovanej postavy sa zmení. Pri detransformácii sa objaví štandardné oznámenie o pripojení (joined).
- Skontrolovať chat, mapy, verejné štatistiky, oznámenia smrti, príkazy, online statusy a kompatibilné rozhrania ostatných modulov; nemajú cez vedľajší kanál prezradiť identitu.
- Zachovať skutočné UUID, účet, vlastníctvo, uložené dáta a administrátorské logy; nesfalšovať reálne odpojenie ani bezpečnostné oprávnenia. Herné utajenie nie je prevádzková anonymita.
- Niektoré schopnosti musia byť dostupné aj bez transformácie. Používanie jemnej mágie v civilnom stave umožňuje každodenné aktivity bez neustálej zmeny podoby.
- Návrh dostupnosti: civilná aj transformovaná; civilná v obmedzenom rozsahu; iba transformovaná. Napr. vnímanie emócií, diskrétne zásahy a vzdialená správa podriadených v civilnom stave; výrazná mágia a boj prednostne pri transformácii. Presný režim každej schopnosti ešte schváliť.

Mechanizmus, animácie, zbraň, aktivácia, vizuál a spôsob kontaktovania cieľov nie sú definované. Motýle, zvierací spoločníci a šperky nie sú povinné. Zakladateľ nemá záujem o magické artefakty ako zdroj vlastnej moci alebo progresie. Kotva vytvorenej bytosti (ak sa potvrdí) je funkčný predmet, nie zdroj zakladateľovej moci. Pravidlá odhalenia identity budú otvorené, vrátane konfliktu s prioritou zakladateľa.

## 5. Zakladateľ: Autorita, Esencia, Chaos

Najnovšia korekcia inšpirácie: Butterfly + Peacock (obdobie Shadow Motha), nie Monarch so zhromažďovaním ďalších šperkov. Scarlet Witch je sekundárnou inšpiráciou osobnej mágie. Samostatné Strange portfólio nebolo zvolené.

**Priorita: Autorita a Esencia.** Chaos a manipulácia s realitou sa majú prispôsobiť výkonu a uskutočniteľnosti. Netreba kopírovať konkrétne postavy, modely, hudbu, textúry, vizuály, kód ani konkrétnu implementáciu existujúceho módu; vytvárame vlastný originálny dizajn a mechaniky.

### 5.1 Autorita – udeľovanie a ovplyvňovanie moci

- Vnímanie emócií a motivácií, mentálny kontakt, ponúkanie nadprirodzenej schopnosti vybranému NPC; NPC je primárny cieľ.
- Reakcia na ponuku: prijatie, odmietnutie, váhanie, vyjednávanie alebo zmena názoru podľa osobnosti, nálady, záujmov, vzťahov a situácie. Presná podoba dialógu, podmienky a hranice nátlaku sú otvorené.
- Po udelení moci môže vzniknúť transformácia a mentálne spojenie. Zakladateľ sleduje stav, polohu, okolie a schopnosti svojich podriadených, komunikuje, zadáva ciele a môže ovplyvňovať či priamo riadiť NPC podľa pravidiel.
- Správa odvodenej moci: udeliť, zosilniť, oslabiť, modifikovať, preniesť, pozastaviť, obnoviť a odobrať; potenciálne viac držiteľov a hromadné udeľovanie. Podmienky, sila, trvanie a presné rozhrania ešte neurčené.
- Katalóg udeľovaných schopností bude samostatný dizajnový krok. Nie je automaticky totožný s unikátnymi prvotnými schopnosťami ostatných členov.
- Herné ovládanie skutočných hráčskych postáv treba definovať osobitne pre SMP; NPC mechaniky neznamenajú automaticky prevzatie hráčskeho účtu či práv.

### 5.2 Esencia – tvorba a riadenie bytostí

Zakladateľ dokáže vytvárať nové živé bytosti: plnohodnotné humanoidné NPC, zvieratá, magické stvorenia, obrancov, bojovníkov, pracovníkov a agentov.

Pracovný návrh tvorby: meno, vzhľad, osobnosť, inteligenciu, vlastnosti a schopnosti možno nastaviť. Výsledkom nemá byť len dočasný summon. Bytosť môže byť plnohodnotnou súčasťou Civilization, pracovať, podnikať, vlastniť majetok, budovať vzťahy, zastávať funkcie a mať vlastnú autonómiu. Jej neprirodzený pôvod môže byť utajený.

- Existenčná kotva: potenciálne predmet spätý s existenciou bytosti. Jeho držanie umožní ovládanie; odovzdanie, ukrytie, krádež, poškodenie a zánik kotvy treba definovať individuálne.
- Správa bytosti: sledovanie, komunikácia, príkazy, autonómia alebo priame riadenie, úprava podporovaných vlastností a ukončenie existencie.
- Kombinácia Autority a Esencie: vytvorený agent či NPC môže dostať ďalšiu schopnosť z katalógu.
- Zánik, vlastníctvo, zamestnanie a politické postavenie musia prejsť existujúcimi integračnými udalosťami, nevytvárať duplicitné NPC alebo účty ani neplatné záznamy.

### 5.3 Chaos – osobná mágia (sekundárny návrh)

Telekinéza (entity, predmety, vybrané bloky/projektily), telepatia, vplyv na myseľ a spomienky NPC, ilúzie (individuálne alebo spoločné), levitácia/let, energetické útoky a bariéry, transformácia hmoty, ovplyvňovanie pravdepodobnosti a lokálne zmeny reality.

Rozsiahle prepisovanie sveta nie je povinné: ak spôsobí lagy, nestabilitu, nekontrolovanú spotrebu, poškodenie uloženého sveta alebo nekonzistentné ekonomické dáta, obmedziť, nahradiť alebo prepracovať. Možné náhrady: klientské ilúzie, ohraničené zóny, explicitné podporované zmeny namiesto globálnych zásahov. Žiadny voľne vykonávaný kód ani sľub ľubovoľnej zmeny reality. Autorita a Esencia majú prednosť pred touto experimentálnou oblasťou.

## 6. Inteligentnejšie NPC (Civilization + Governance)

Pevná požiadavka: NPC sú primárne ciele a musia vierohodne reagovať. Potrebujeme životné ciele, osobnosť, emócie, motiváciu, pamäť významných udalostí, vzťahy, dôveru, lojalitu, politické preferencie a ekonomickú situáciu. Emócie nevznikajú iba náhodne: reagujú na skutočné udalosti (strata práce, bankrot, povýšenie, konflikt, voľby, rodina atď.).

Pracovný model emócií: hnev, strach, smútok, frustrácia, závisť, ambície, spokojnosť, dôvera, lojalita, pomsta, nespravodlivosť, náklonnosť. Individuálna osobnosť určuje obvyklé reakcie, intenzitu a čas odznenia. Udalosti pochádzajú z vlastníkov simulačných dát.

**Vnímanie:** prepínateľný režim, lokálne indikátory/aury, výber NPC, zobrazenie dominantnej emócie, intenzity, príčiny, túžby a motivácie; návrh vzdialeného vyhľadávania vhodných cieľov. **Ovplyvnenie:** zmeniť intenzitu alebo povahu emócie, vyhodnotiť reakciu a následky na správanie a vzťahy. Nie iba dekoratívny status efekt.

Politickí NPC musia samostatne zastávať funkcie, vyhodnocovať situácie, meniť postoje, tvoriť spojenectvá a reagovať na správanie iných predstaviteľov. Magická zmena sa prejaví v existujúcej politickej simulácii, nie v paralelnej falošnej vláde. Presné rozhodovacie faktory, rozsahy a väzby na existujúce API treba auditovať.

Výkon: kombinácia osobnostných parametrov, pamäte, rozhodovacích pravidiel a udalostí; abstraktná/dávková simulácia mimo aktívnej oblasti. Nie povinný externý LLM pre každé NPC, API kľúč či každodenné platené API. Overiť existujúce Civilization C9 háčiky a Governance systémy, nerozbiť bežiacu prácu.

## 7. Vlastná organizácia a sídlo

Organizácia zakladateľa je samostatná od sedemčlennej Elite. Môže obsahovať prirodzené aj vytvorené NPC, hráčov, držiteľov odvodenej moci, agentov, diplomatov, podnikateľov, predstaviteľov politiky, bojovníkov a magické bytosti. Návrh podpory hierarchie, funkcií, oprávnení, úloh, lojality, spravodajstva, prehľadu členov; utajená identita a prepojenia organizácie navonok. Jej členstvo nie je automaticky členstvom Elite.

Elita potrebuje vlastnú zdravú hernú základňu: budovu, tajný komplex, samostatnú sféru, magicky izolované územie alebo kombináciu. Potenciálne rokovacia sála, súkromné priestory členov, archív, správa schopností a bytostí, bezpečné úložiská. Prístup len oprávneným, bez verejného odhalenia polohy. Konkrétna podoba otvorená.

## 8. Ďalší členovia – aktuálny stav

| Pozícia | Pracovný názov | Stav |
|---|---|---|
| I | Zakladateľ (Autorita/Esencia/Chaos) | Pevný základ |
| II | Orákulum alebo Chronarcha | Otvorené; Orákulum zaujal, čas technicky rizikový |
| III | Dimenzionista | Koncept schválený |
| IV | Prízrak | Koncept schválený |
| V | Nekrarcha | Koncept schválený, očakávaná veľká moc |
| VI | Architekt snov | Silný záujem, pridelenie miesta zatiaľ návrh |
| VII | Vládca svorky | Silný záujem, podmienkou nové originálne moby; pridelenie miesta zatiaľ návrh |

Supreme je mimo počtu. Žiadny kandidát nemá efekt, ktorý by prelomil pravidlo nadradenej autority zakladateľa. Neurčovať ďalšie portfóliá ako finálne schválené bez potvrdenia.

- **Chronarcha:** pozorovanie minulosti, návrat do zaznamenaného stavu, lokálne spomalenie/zastavenie/zrýchlenie času, časová sféra. Celoserverový rollback a skutočné cestovanie časom extrémne náročné: hrozí nekonzistencia modulov, straty progresu a výkon. Neimplementovať tento model bez samostatného auditu, preferovať lokálne alebo historické reprezentácie. Pozícia otvorená.
- **Orákulum:** vzdialené pozorovanie, informácie o minulosti, vyhľadávanie artefaktov, odhaľovanie klamu a tajomstiev, identifikácia moci, predikcia pravdepodobných budúcich udalostí (nie neomylné poznanie budúcnosti). Nesmie automaticky odhaliť zakladateľa/Supreme alebo obísť jeho prioritu. Kandidát, ktorý zakladateľa zaujal.
- **Dimenzionista:** portály, teleportácia jednotlivcov/predmetov/bytostí, vlastné dimenzie, priestorová izolácia, regulácia prístupu, permanentné siete portálov. Ekonomický potenciál dopravy a logistiky.
- **Prízrak:** zmena vzhľadu/identity, neviditeľnosť, duplikáty, ilúzie, napodobňovanie NPC, astrálna projekcia, prenos vedomia, utajenie prítomnosti. Špionáž/politika/diplomacia.
- **Nekrarcha:** duše a smrť, komunikácia s mŕtvymi, oživovanie, nemŕtvi, prenos duší, uchovávanie duší, životná sila, prípadná vlastná sféra. Rozdiel od Esencie: pracuje najmä s už existujúcim životom a smrťou, nie tvorbou novej osoby z ničoho.
- **Architekt snov:** vstupovanie do snov, snové priestory, spomienky a túžby, získavanie informácií z podvedomia NPC, vplývanie na predstavy, väznenie vedomia, tajné stretnutia. Samostatné snové prostredie môže byť technicky jednoduchšie než prepisovanie reálneho sveta.
- **Vládca svorky:** vplyv na existujúce zvieratá a nehumanoidné bytosti, lojalita, ovládanie a zmyslové spojenie, zvieracie formy, výcvik/evolúcia, sieť služobníkov. Podmienka: pridávať nové originálne moby, napr. lietajúce dopravné stvorenia, pozemné obry, vodné bytosti, magické predátory, prieskumné tvory, ochrancov a vzácne prastaré stvorenia. Vzácnosť, výcvik a chov môžu tvoriť progres. Nevytvárať druhý systém Esencie.

### 8.1 Odložené alternatívy (zásobník nápadov, nie povinný obsah)

Pôvodný Elementarista a Nexus v navrhnutej podobe zakladateľa nezaujali. Ďalšie zvažované portfóliá: Zákonodarca (prísahy, zmluvy, pečate, územné pravidlá), Relikviár (zber a využívanie artefaktov – zakladateľ sám o ne nemá záujem), Evolucionista (premeny existujúcich bytostí), Alchymista výmeny (prenos vlastností výmenou), Vládca prepojení (zmyslové/mentálne spojenia a zdieľanie), Pohlcovač (absorpcia energie a mágie), Suverén rezonancie (zvuk a vibrácie). Nepridávať automaticky.

## 9. Zdroje moci a katalóg inšpirácií

Pracovný model troch zdrojov: prvotná moc (osobná), naučená mágia (štúdium a tréning, požadované), odvodená moc (udelená inou bytosťou alebo prípadne z artefaktu). Zakladateľova moc automatická od začiatku, Supreme ju môže odobrať; jej presný pôvod a pôvod moci ďalších členov otvorený. Pozvanie člena, ktorý už má moc, vs udelenie unikátneho portfólia pri prijatí: **nerozhodnuté**.

Z Miraculous boli vybrané ako inšpirácie: udeľovanie moci, tvorba bytostí, cestovanie časom, elementárne formy, portály, získavanie vybraných schopností, realita, oslobodzovanie, zvieracie formy, transformácia a kombinovanie (individuálne), krádež/prenos/odobratie a blokovanie moci, rozvoj, tajné identity, mentálne spojenie, hierarchia, emócie a vzdialená kontrola. Zakladateľ navyše skôr vyzdvihol ilúzie, Second Chance a narúšanie schopností; Lucky Charm nepovažuje za zaujímavý. Z toho nevyplýva povinnosť všetko implementovať ani dať zakladateľovi všetky portfóliá.

Z Marvelu: pravdepodobnosť, astrálna projekcia, dimenzie, myseľ, počasie, magické duplikáty a motívy Lokiho, Hely, Thanosa, Vision, súbory artefaktov (všeobecná inšpirácia, nie osobný progres zakladateľa), povinná naučená mágia, prastarý rád ochrancov podobný princípom Eternals, tajná elita a prenos vedomia. Avatar, grécka mytológia, Harry Potter a DC neboli pre ďalší brainstorming vybrané. Ďalšie inšpirácie len ako zásobník originálnych mechaník (napr. snové priestory, magické zmluvy a pečate).
 
## 10. Integrácia a technické hranice

Economy naďalej vlastní účty, zostatky, majetok, podniky, obchod a účtovanie. Civilization vlastní populáciu, život NPC, domácnosti, pracoviská, produkciu a stavby. Governance vlastní štáty, pravidlá, inštitúcie, politické funkcie a zmeny. Elite/Magic spravuje nadprirodzený stav, pôvod, účinky a oprávnenia. World dodáva budúce dimenzie a fyzický obsah, Religion zatiaľ otvorený. Žiadny nový paralelný zdroj pravdy, duplicitné účty alebo NPC. Overiť existujúce API (najmä Civilization C9 a spoločné časové pravidlá Economy).

Rešpektovať aktuálny projekt: Minecraft 26.1.2, NeoForge, Java 25; verziu nemeníme. Autoritatívny server, bezpečná perzistencia, žiadne vynútené chunky, výkon na MacBook Air M4 testovať. UI použiť spoločný rámec REALMS a hlavné menu/Guide/Hub (podľa existujúcich pravidiel). Reálne testovanie pred sľubmi. Dátové záznamy a magické udalosti musia byť konzistentné aj po save/reload a pri zmene dimenzie. Transformovaná civilná identita nesmie pretekať cez kompatibilné verejné rozhrania ani rušiť administrátorské záznamy.

## 11. Otvorené rozhodnutia a ďalší postup

1. Povaha Supreme, ciele, vyhodnotenie, spôsob sankcie a obnovy moci; bez odmien za odomykanie osobných schopností.
2. Pôvod moci ostatných členov a tvrdé podmienky členstva.
3. Potvrdiť finálnych šesť kandidátov, nahradenie časovej domény.
4. Mechanizmus transformácie, vizuál, médiá prenosu (motýle nie sú schválené).
5. Detailná dostupnosť schopností v civilnom a transformovanom stave; pravidlá odhalenia.
6. Emócie, osobnosť, pamäť a reakcie NPC vrátane politického rozhodovania: navrhnúť podľa skutočnej architektúry.
7. Katalóg udeľovaných schopností, rozsahy, parametre, počet podriadených, prípadné limity a náklady; zakladateľova autorita je nadradená všetkým členom.
8. Tvorba bytostí, autonómia a kotvy, detail organizácie.
9. Sídlo alebo samostatná sféra, nový obsah/moby.
10. Rozsah Chaosu, technický audit, bezpečný výkon a náhradné mechaniky.
11. Vzťah Elite, Supreme a Magic k budúcemu Religion a World; nerobiť náboženské rozhodnutia za zakladateľa.

**Pre Claude Code:** prečítaj tento dokument ako koncepčný podklad, najnovšie pevné rozhodnutia sú nadradené starším pracovným návrhom. Vyhodnoť realizovateľnosť v existujúcom REALMS. Nevymýšľaj schválenie neuzavretých mechaník, neimplementuj celý modul naraz a nezasahuj do súbežnej práce Economy, Civilization ani Governance. Ďalšie kroky schvaľuje zakladateľ. Tento zápis neznamená, že je Elite už naprogramovaná alebo otestovaná.


## 12. Schválené detailné rozhodnutia zakladateľa

### 12.1 Autorita – globálne vnímanie emócií (24. 12. 2026)
**Schválené: C.** Zakladateľ má prístup k emocionálnemu stavu všetkých simulovaných NPC vo všetkých aktuálnych a budúcich dimenziách, bez ohľadu na ich vzdialenosť a načítanie chunkov. Môže ich vyhľadávať a filtrovať a kontaktovať vybraný cieľ na diaľku. Vnímanie má byť dostupné aj bez transformácie. Lokálne vnímanie a vzdialený prehľad sa dopĺňajú. Používať existujúce autoritatívne dátové záznamy NPC; nevynucovať načítanie chunkov, nevymýšľať neexistujúce emócie alebo údaje, rešpektovať stav abstraktnej simulácie. Detail rozhrania, kategórie filtrov, spôsob mentálneho kontaktu a rozsah manipulácie s emóciami ešte navrhnúť a schváliť.


### 12.2 Autorita – úplná manipulácia s emóciami (schválené C)
Zakladateľ môže emócie NPC vytvárať, odstraňovať, zosilňovať, oslabovať a meniť. Určuje ich intenzitu, trvanie a cieľ (konkrétna osoba, organizácia alebo udalosť). Napríklad vytvorenie lojality k zakladateľovi, nedôvery k rivalovi alebo zvýšenie ambícií. Manipulácia musí mať reálne následky na správanie a rozhodovanie NPC, spracované cez existujúce simulačné systémy; nejde iba o číslo alebo vizuálny efekt. Presné ovládanie, civilný/transformovaný rozsah a technická reprezentácia sa doladia. Toto je schválenie hernej mechaniky, nie tvrdenie o implementácii.


### 12.3 Autorita – motýľ ako symbol a mentálny kontakt (najnovšie smerovanie)
Zakladateľ chce prepracovať návrh mentálneho kontaktu: motýle sú žiaduca tematická možnosť a majú byť jeho osobným symbolom. Referenčná inšpirácia je mentálna intrúzia a spojenie s cieľom zo seriálu Miraculous (všeobecná mechanika, vlastný originálny vizuál, názvy, pravidlá a implementácia). Cieľom je podstatne rozvinutejšia interakcia s NPC. Predchádzajúci návrh C+D bez motýľov nebol schválený. Presný spôsob vyslania, fyzická/nehmotná povaha motýľa, interakcia, postup ponuky moci, odmietnutie, trvalosť spojenia a rozhranie ostávajú na rozhodnutie; neimplementovať automaticky.


### 12.4 Autorita – chov symbolických tvorov (smerovanie)
Zakladateľ výslovne preferuje možnosť chovať živé fyzické tvory späté s jeho osobnou symbolikou a magickými schopnosťami. Nemá ísť výlučne o nehmotné manifestácie bez chovu; radosť z vlastného chovu je súčasťou zážitku. Motýle zostávajú kandidátom, ale výber osobného symbolu sa znovu otvára a ďalšie návrhy sú žiadané. Konkrétny druh, vzhľad, chov, väzba na nadprirodzenú moc a požiadavky pri kontakte zatiaľ neurčené.


### 12.5 Autorita – užší výber symbolu
Zakladateľ vybral troch favoritov osobnej symboliky a chovaných tvorov: **motýľ, moľa, had**. Definitívny symbol ani druh ešte nevybral. Ďalší dizajn má porovnať ich estetiku, spôsob chovu, mentálny kontakt a využitie v hre; prípadná kombinácia či vlastný magický druh zostávajú iba návrhmi.


### 12.6 Autorita – spoločná symbolika motýľov a môl (preferovaný návrh)
Zakladateľa zaujal spoločný koncept dennej a nočnej symbolickej čeľade, najmä význam: motýle – elegancia, tvorba, transformácia; mole – utajenie, mentálny kontakt, manipulácia. Chov fyzických tvorov zostáva požiadavkou. Finálny druh, presné odlišnosti schopností, chovné podmienky a úloha hada zostávajú otvorené; ďalší krok je rozpracovanie konkrétnej hrateľnosti.


### 12.7 Autorita/Esencia – konečný život symbolického tvora pri spojení
**Schválené:** motýľ alebo moľa použitý na vznik magického spojenia je viazaný na toto spojenie počas jeho trvania. Po ukončení spojenia zahynie, nevracia sa do chovu a nie je opakovane použiteľný. Účelom je trvalá potreba udržiavať vlastný fyzický chov. Presné dôvody a typy ukončenia, neúspešný prvý kontakt, úmrtie tvora počas aktívneho spojenia, spotreba pri krátkych úkonoch a rozdiely Autorita/Esencia ešte navrhnúť. Rozdelenie moľa = Autorita, motýľ = Esencia je preferovaný pracovný návrh, nie samostatne potvrdené pravidlo.


### 12.8 Autorita – katalóg pred limitom a riadenie podriadených
Zakladateľ chce najskôr vyriešiť, **aké konkrétne schopnosti môže udeľovať**. Zároveň upozornil na praktickú hrateľnosť aktívneho riadenia: ovládanie desiatich osôb naraz by bolo chaotické, dve sú ešte zvládnuteľné, tri už priveľa. Toto je preferencia použiteľnosti, nie zatiaľ potvrdený tvrdý magický limit. Rozlišovať počet aktívnych magických väzieb, počet autonómnych držiteľov vykonávajúcich úlohy a počet osôb v manuálnom aktívnom riadení/pozorovaní. Otázku kapacity väzieb odložiť až po návrhu katalógu a ovládania. Nezamieňať autonómnu organizáciu za neustály mikromanažment.


### 12.9 Autorita – korekcia udeľovania moci: transformované identity, nie kariérne bonusy
Zakladateľ spresnil, že cieľom nie sú prevažne pasívne bonusy charizmy, inteligencie, vyjednávania či iných profesijných zručností. Inšpiráciou je dramatická premena jednotlivca na nadprirodzeného agenta s konkrétnou mocou a možnosťou ovládať ho, vrátane NPC politických predstaviteľov. Emócie majú byť funkčným základom kontaktu, motivácie a ovládania, nie bezúčelnou numerickou mechanikou. Predložený zoznam 47 samostatných schopností nie je schválený katalóg. Ďalší návrh má odlíšiť ovládanie civilnej identity NPC, transformovaný stav a udeliteľné tematické balíky schopností. Presná miera voľby zakladateľa, väzba na emócie, trvanie, odmietnutie, autonómia a manuálne prevzatie kontroly sú otvorené.


### 12.10 Autorita – voľný výber transformovanej identity (schválené C)
Zakladateľ môže zvoliť ľubovoľnú nadprirodzenú identitu z katalógu pre ľubovoľné NPC bez obmedzenia podľa dominantnej emócie alebo túžby cieľa. Emócie naďalej slúžia na kontakt, motiváciu a ovplyvňovanie; neurčujú dostupný balík moci. Katalóg najprv prejdeme podľa rozmanitých archetypov schopností akumatizovaných postáv zo seriálu Miraculous ako referencií (vlastné názvy, vizuály, pravidlá a originálna implementácia), následne ho doplníme o archetypy z iných univerz a na mieru REALMS. Samotné tematické balíky ešte nie sú vybrané ani schválené.


### 12.11 Autorita – prvý výber katalógu podľa Miraculous
Zakladateľ výslovne vyradil položku **18 – Kwamibuster (zachytávanie magických bytostí)**. Zvyšných 46 referenčných archetypov ponechávame v pracovnom katalógu na ďalšie spracovanie; nejde o schválenie presných účinkov, vizuálov, implementácie alebo časových zásahov. Názvy postáv sú len označenia inšpirácie, nie názvy budúcich originálnych identít.
- 1–11: Puppeteer (ovládanie cez reprezentáciu), Malediktator (príkazy), Miracle Queen (hromadné podrobenie), Despair Bear (ovládanie cez kontakt), Princess Fragrance (rozptyľovaný mentálny účinok), Dark Cupid (zmena náklonnosti), Zombizou (šírenie mentálneho stavu), Oblivio (pamäť), Truth (pravda), Risk (riskovanie), Hoaxer (viera v nepravdivé informácie).
- 12–17: Reflekta (zmena vzhľadu druhých), Volpina (ilúzie), Chameleon (zmena identity), Vanisher (neviditeľnosť), Animaestro (rozličné podoby), Wishmaker (premena podľa túžby).
- 19–27: Collector (magické úložisko), Bubbler (pohyblivé bariéry), Lady Wifi (imobilizácia), Prime Queen (prenos cez prepojené médiá), Troublemaker (priechody hmotou), Timebreaker (čas za energiu), Timetagger (presun medzi obdobiami), Ephemeral (zrýchlenie procesov), Ubiquity (priechody svetmi). Časové efekty vyžadujú samostatný audit výkonu a konzistencie.
- 28–35: Evillustrator (zhmotnenie kresieb), Mime (neviditeľné konštrukcie), Style Queen (nehybné zlaté formy), Stoneheart (zosilnenie poškodením), Gorizilla (obrovská podoba), Gigantitan (rast), Cat Blanc (deštruktívna energia), Befana (premeny a imobilizácia).
- 36–47: Catalyst (zosilnenie moci), Miraculer (dočasné odcudzenie schopností), Silencer (odobratie hlasu), Lies (znehybnenie pri klamstve), Safari (označenie/prenasledovanie), Party Crasher (predvídanie pohybov), Stormy Weather (počasie), Syren (voda), Frozer (ľad), Mr. Pigeon (riadenie zvierat), Queen Wasp (paralyzujúce tvory), Pharaoh (rozličné formy).


### 12.12 Autorita – ďalší dizajn katalógu delegovaný Claudeovi
Zakladateľ chce podrobnejší návrh transformovaných identít zveriť Claudeovi. Prvý výber 46 referencií (bez Kwamibustera) je podklad, nie finálny zoznam mechaník. Ďalšie pracovné návrhy 48–62 (magické zmluvy, prevzatie tela, spomienky, obavy, ochranné zóny, izolácia, relokácia, sny, záznam udalostí, prepojenie zmyslov, životná sila, potlačenie rozpoznávania, pečate, zásobník energie, astrálna projekcia) sú neuzavretý zásobník. Claude má katalóg premyslieť, rozlíšiť prekrývajúce sa mechaniky, doplniť inú inšpiráciu a pôvodné archetypy REALMS, zhodnotiť uskutočniteľnosť a pred implementáciou predložiť na schválenie. Ďalej v koncepcii riešime fungovanie Autority a Esencie nezávisle od konkrétnej identity NPC.


### 12.13 Autorita – prijatie moci (schválené B s korekciou)
NPC môže ponúknutú nadprirodzenú moc odmietnuť. Zakladateľ však môže prostredníctvom schválenej hernej emocionálnej manipulácie ovplyvniť jeho stav a prinútiť ho ponuku prijať; nejde iba o dobrovoľné presviedčanie. Mechanika vyžaduje reakciu/prijatie NPC aj v prípade, keď je vynútené, namiesto priameho preskočenia ponuky automatickou posadnutosťou. Toto rozhodnutie sa vzťahuje na fiktívne NPC. Rozsah kontroly po prijatí, autonómia a limity manuálneho riadenia ostávajú otvorené.


### 12.14 Autorita – riadenie NPC implementované kódom
Zakladateľ spresňuje: správanie a ovládanie NPC nesmie byť závislé od generatívnej AI ani externého AI modelu. Musí fungovať prostredníctvom vlastného programového kódu a explicitných herných pravidiel. Navrhovaný technický prístup: deterministické stavové automaty, reakcie na udalosti, prioritné úlohy, podmienky a pripravené akcie jednotlivých schopností; simulácia mimo načítaného sveta cez existujúce dátové systémy. Rozhodnutie o dostupnosti príkazov, autonómie, vzdialeného pozorovania a úplného manuálneho prevzatia tela ešte nie je schválené.


### 12.15 Autorita – režimy riadenia NPC (pracovný súhlas)
Po výslovnej otázke o úplnom manuálnom prevzatí NPC používateľ odpovedal „Ok čo ďalej“. Interpretujeme ako pracovný súhlas s možnosťou manuálneho prevzatia tela popri autonómnom kódovanom správaní, príkazoch a vzdialenom pozorovaní; potvrdenie presného rozsahu ostáva možné korigovať. Návrh: zakladateľ ovláda jedno telo v danom okamihu, ostatní plnia kódované úlohy. Pri prepnutí zachovať stav skutočného tela a serverové oprávnenia. Nie je tým potvrdený celkový limit aktívnych väzieb.


### 12.16 Autorita – trvanie a ukončenie spojenia (schválené)
Zakladateľ sám určuje, ako dlho bude udelená moc a magické spojenie existovať. Môže ich ukončiť podľa vlastného rozhodnutia; nie je povinný pevný časový limit ani vopred viazaná podmienka dokončenia úlohy. Pri odobratí moci sa ukončí spojenie a viazaný tvor zahynie podľa 12.7. Súvisiace pravidlá (napr. smrť cieľa, účinok Supreme, pamäť po ukončení) ostávajú na ďalšie rozhodnutie.


### 12.17 Autorita – pamäť po ukončení posadnutia (schválené C)
Zakladateľ rozhoduje, ktoré spomienky NPC z obdobia posadnutia ponechá, odstráni alebo pozmení; môže vymazať aj všetky spomienky z tohto obdobia. Nejde automaticky o vymazanie celej predchádzajúcej životnej histórie ani objektívnych záznamov o udalostiach, účtovných transakciách a politických rozhodnutiach. Rozhranie pre výber spomienok a konkrétna reprezentácia pamäti v kóde sa ešte navrhnú.


### 12.18 Autorita – prepracovanie zraniteľnosti magického spojenia
Zakladateľ odmietol návrh priameho spojenia bez sprostredkujúceho predmetu ako príliš silný. Treba vytvoriť originálnu mechaniku, ktorá poskytne protihru pri odhalení/ukončení odvodenej väzby bez automatického obmedzenia osobnej moci zakladateľa. Nie je zatiaľ schválený typ kotvy, spôsob odhalenia, podmienky prerušenia ani následky zásahu tretej strany. Zosúladiť nové pravidlá s doterajším právom zakladateľa odobrať vlastnú udelenú moc a nadradenosťou voči ostatným členom Elite; nerozhodovať za zakladateľa.


### 12.19 Autorita – predmetová kotva (schválené)
Magické spojenie s posadnutým NPC bude naviazané na fyzický predmet, nie výlučne priamo na bytosť. Ide o zraniteľnú súčasť odvodenej väzby, ktorá má umožniť protihru a vyhnúť sa príliš silnému systému. Neodoberá zakladateľovi jeho osobnú prvotnú moc. Výber predmetu, podmienky držania, odhaľovanie, prerušenie a následky poškodenia alebo zničenia kotvy ešte navrhnúť; konkrétny postup nie je potvrdený.


### 12.20 Autorita – umiestnenie a dotyk kotvy (schválené C s korekciou)
Predmetová kotva môže byť kdekoľvek a nemusí byť neustále nosená NPC. Na transformáciu musí mať NPC s predmetom **priamy fyzický kontakt**, nie iba byť v jeho blízkosti. Presné pravidlá trvania transformovanej podoby po strate kontaktu a účinky na civilnú kontrolu, poškodenie alebo zničenie kotvy ešte určíme. Nesmie sa zamieňať dosah mentálneho spojenia s podmienkou transformácie.


### 12.21 Autorita – strata kotvy (schválené C s korekciou)
- Po aktivácii transformácie nie je nutný nepretržitý fyzický dotyk s kotvou.
- Ak je kotva zničená alebo vyhodená z inventára ovládanej postavy, začne plynúť trojminútová lehota. Po jej uplynutí sa spojenie ukončí.
- Pravidlá pre návrat kotvy do inventára pred uplynutím lehoty, prípadnú krádež a význam času pri odpojení servera ešte nie sú rozhodnuté.


### 12.22 Autorita – komunikačné a riadiace rozhranie
- Používateľ pozitívne prijal variant C: obojsmerná mentálna komunikácia, zdieľané zmysly a samostatné rozhranie pre zadávanie úloh, sledovanie polohy, emócií a aktiváciu schopností ovládaných NPC.
- Rozhranie má umožniť riadiť viac spojení bez nutnosti neustále prepínať perspektívu. Mentálna komunikácia nemá obmedzenie vzdialenosťou ani dimenziou.
- Zdieľaná perspektíva sa má technicky riešiť úsporne, bez povinného súbežného renderovania viacerých svetov alebo núteného načítania všetkých chunkov.
- Samostatnosť agenta, reakcie na rozkazy a konkrétne metódy presadzovania poslušnosti ostávajú predmetom ďalšieho rozhodnutia; seriál je iba referenciou pre diskusiu, nie záväznou špecifikáciou.


### 12.23 Autorita – miera samostatnosti agenta (schválené C)
- Zakladateľ individuálne určuje mieru samostatnosti každého ovládaného NPC, od autonómneho plnenia úloh až po absolútnu poslušnosť.
- Používateľ výslovne žiada ďalej rozpracovať samotný spôsob mentálnej komunikácie inšpirovaný seriálom. Komunikačné rozhranie z 12.22 preto nie je finálnou špecifikáciou používateľského zážitku.


### 12.24 Autorita – vizuál mentálnej projekcie
- Zakladateľ chce osobitnú mentálnu podobu s nastaviteľnou farbou; preferovaná farba je fialová.
- Vizuál má evokovať elegantnú, tajomnú a neidentifikovateľnú astrálnu siluetu (Chrysalis ako estetická referencia, nie reprodukcia jej konkrétneho dizajnu). Originálna silueta, maskovanie a efekty sa navrhnú pre REALMS.
- Mentálna podoba má byť oddelená od civilnej identity a bežnej transformácie. Voľba prostredia A/B/C a podrobnosti úprav podoby ostávajú otvorené.


### 12.25 Autorita – selektívna viditeľnosť astrálnej podoby (schválené C)
- Zakladateľ sám vyberá jednotlivcov alebo skupiny, ktorým sa astrálna projekcia zjaví; môže ju použiť aj bez existujúceho ovládacieho spojenia.
- Nevybrané osoby projekciu nevidia ani nevnímajú. Samotné zjavenie nezakladá ovládacie spojenie ani neudeľuje schopnosti; na to platia samostatné schválené pravidlá.
- Potenciálne využitie: vzdialené súkromné stretnutia Elity. Podrobnosti interakcie s fyzickým svetom zostávajú otvorené.


### 12.26 Autorita – režimy astrálnej manifestácie (schválené A + B)
- Zakladateľ môže využívať nehmotnú projekciu na pohyb, pozorovanie a komunikáciu, bez fyzickej interakcie.
- Môže tiež čiastočne manifestovať projekciu: dotýkať sa vybraných postáv a manipulovať s drobnými predmetmi.
- Úplná manifestácia s celým arzenálom nadprirodzených schopností prostredníctvom projekcie nebola vybraná. Konkrétne hranice fyzického zásahu a pravidlá prepínania režimov ostávajú na dopracovanie.


### 12.27 Autorita – nezraniteľnosť astrálnej projekcie (schválené A)
- Astrálna projekcia je nezraniteľná a protivníci ju nemôžu násilne rozptýliť ani vypudiť.
- Útoky proti projekcii nepoškodzujú skutočné telo zakladateľa. Pravidlo sa vzťahuje na nehmotný aj čiastočne manifestovaný režim.
- Projekcia tým nezískava celý bojový arzenál; zachovávajú sa hranice schválené v 12.26. Bezpečnosť a stav skutočného tela počas projekcie ostávajú otvorené.


### 12.28 Autorita – fyzické telo počas astrálnej projekcie (schválené C)
- Zakladateľ si vyberá medzi plným sústredením na astrálnu projekciu a jej súbežným používaním počas bežného civilného alebo transformovaného života.
- Pri súbežnom režime môže pokračovať v bežných činnostiach a súčasne udržiavať mentálnu komunikáciu. Pri sústredenom režime prepína pozornosť na astrálnu perspektívu.
- Astrálna projekcia sama osebe nemení zraniteľnosť skutočného tela. Spôsob ovládania kamery, notifikácií a vzdialených oblastí musí rešpektovať výkon servera.


### 12.29 Autorita – počet astrálnych projekcií (schválené A)
- Zakladateľ môže v jednom okamihu udržiavať iba jednu astrálnu projekciu. Môže ju selektívne sprístupniť viacerým príjemcom na tom istom mieste.
- Limit sa vzťahuje výhradne na astrálnu projekciu, nie na počet aktívnych ovládacích spojení, mentálnych kontaktov alebo agentov.
- Ďalšia hlavná oblasť na návrh: Esencia – tvorba vlastných živých bytostí.


### 12.30 Esencia – rozsah tvorby života (schválené C)
- Zakladateľ dokáže vytvárať magické monštrá, humanoidné postavy, zvieratá i nové druhy bytostí v rámci podporovaných herných šablón a dátových definícií.
- Humanoidné výtvory majú potenciál fungovať ako bežné NPC s civilným životom a integráciou do Economy, Civilization a Governance; nemajú byť automaticky rozpoznateľné ako umelé bytosti.
- Vzhľad, schopnosti, spôsob vzniku, životnosť, samostatnosť a technické hranice tvorby budú ďalej navrhnuté. Vlastné druhy neznamenajú nekontrolované generovanie kódu za behu servera.


### 12.31 Esencia – zdroj života (schválené C)
- Zakladateľ môže využiť vlastné emócie alebo emócie existujúcej postavy ako základ stvorenia, ale emócia nie je povinná; bytosť môže vytvoriť aj priamo vlastnou magickou energiou.
- Zakladateľ sám určuje osobnosť a vlastnosti bytosti; emócia ich neurčuje záväzne. Povolené vlastnosti budú definované systémom dátových šablón.
- Fyzická úloha chovu motýľov pri tvorbe života zostáva návrhom na samostatné potvrdenie, nie podmienkou vyplývajúcou zo schválenia zdroja života.


### 12.32 Esencia – životná kotva (schválené B)
- Každá vytvorená bytosť je existenčne naviazaná na konkrétny fyzický predmet, ktorý funguje ako jej životná kotva.
- Zničenie kotvy spôsobí zánik bytosti. Vytváranie bytostí úplne nezávislých od kotvy nebolo schválené.
- Držiteľ kotvy, kontrolné práva, možnosť presunu kotvy, spôsob zániku a prípadná ochrana predmetu budú rozhodnuté osobitne. Trojminútová lehota straty predmetu platí pre Autoritu, nie automaticky pre Esenciu.


### 12.33 Esencia – delegovaná autorita (schválené C)
- Zakladateľ je najvyššou autoritou nad každou vlastnou vytvorenou bytosťou a môže právo jej ovládania udeliť alebo odobrať inej osobe bez ohľadu na vlastníctvo životnej kotvy.
- Samotné držanie alebo získanie kotvy automaticky neudeľuje kontrolu a neodoberá zakladateľovi jeho autoritu.
- Zničenie kotvy naďalej spôsobuje zánik bytosti podľa 12.32. Rozsah delegovaných práv a osobnosť bytostí budú rozhodnuté osobitne.


### 12.34 Esencia – individuálna konfigurácia osobnosti (schválené C)
- Pri stvorení zakladateľ individuálne určuje inteligenciu, emócie, mieru samostatnosti a poslušnosti bytosti.
- Rozsah siaha od jednoduchých vykonávateľov úloh po komplexné NPC s vlastnými cieľmi, vzťahmi, ambíciami a civilným životom.
- Všetko musí byť realizované naprogramovanými pravidlami a dátovými modelmi NPC, bez generatívnej AI. Inteligencia znamená dostupné rozhodovacie mechanizmy, nie skutočné vedomie.
- Zakladateľovi zostáva nadradená autorita. Možnosť neskoršej úpravy osobnostných parametrov bude rozhodnutá samostatne.


### 12.35 Esencia – individuálny životný cyklus (schválené C)
- Pri stvorení zakladateľ určuje počiatočný vek, starnutie, biologické potreby, plodnosť a prirodzenú dĺžku života bytosti.
- Používateľ predpokladá prevažne krátkodobé, účelové využívanie stvorených bytostí; dlhý či neobmedzený život je možnosť, nie predvolená požiadavka.
- Všetky výtvory zostávajú závislé od životnej kotvy. Konkrétne pravidlá potomstva a aktívneho ukončenia existencie treba dopracovať.


### 12.36 Esencia – ukončenie existencie (schválené C)
- Bytosť zaniká zničením životnej kotvy alebo rozhodnutím zakladateľa, ktorý dokáže stiahnuť jej esenciu na diaľku bez fyzického prístupu ku kotve.
- Pri stvorení alebo počas existencie možno nastaviť podmienku automatického zániku, napríklad splnenie úlohy alebo uplynutie stanovenej doby.
- Podmienky sú realizované deterministickými hernými udalosťami a časovačmi. Dôsledky pre fyzickú kotvu, prepojený hmyz a historické záznamy budú spresnené samostatne.


### 12.37 Esencia – obmedzená úprava vytvorených bytostí (smer schválený)
- Používateľ sa priklonil k možnosti C (úprava existujúcej bytosti), avšak výslovne požaduje jej obmedzenie, aby nebolo možné bezvýhradne prepisovať všetko.
- Odporúčaný návrh: základný druh, telesná šablóna a životná kotva sú nemenné; zásadná zmena vyžaduje zánik pôvodnej bytosti a vytvorenie novej. Osobnostné parametre, schopnosti v rámci existujúcej šablóny a vzhľadové detaily je možné meniť pri priamom kontakte zakladateľa s kotvou. Toto konkrétne rozdelenie je návrh na potvrdenie, nie definitívne schválené pravidlo.
- Bežné schopnosti Autority (rozkazy, emócie, mentálna komunikácia) ostávajú odlišné od trvalej úpravy Esencie.


### 12.38 Esencia – motýle a počet bytostí (schválené 1B, 2C)
- Stvorenie jednej bytosti vyžaduje jedného motýľa z fyzického chovu zakladateľa.
- Nie je stanovený pevný herný limit počtu existujúcich bytostí; implementácia musí obsahovať ochrany výkonu servera a efektívnu správu aktívnych i neaktívnych NPC.
- Používateľ pri otázke zániku uviedol, že chce zničiť formu a motýľa, nie samotné NPC. Treba rozlíšiť pôvodné NPC ovládané Autoritou od úplne nového organizmu vytvoreného Esenciou. Dôsledok pre novo vytvorených humanoidov zatiaľ nie je potvrdený; dovtedy sa nemení pravidlo životnej kotvy.


### 12.39 Esencia – zánik bytosti a oslobodenie motýľa (schválené)
- Pri ukončení existencie Esenciou stvorená bytosť zaniká celá; nejde o navrátenie existujúceho NPC do pôvodnej podoby.
- Motýľ prepojený s bytosťou nezahynie. Po zániku bytosti sa uvoľní a odlieta ako slobodný motýľ do herného sveta.
- Toto je výslovná odlišnosť od Autority, kde pri ukončení spojenia mora zahynie a pôvodné NPC prežije.
- Možnosť opätovného odchytenia a použitia oslobodeného motýľa nie je rozhodnutá. Toto pravidlo spresňuje predchádzajúce všeobecné úvahy o hmyze pri skončení spojenia.


### 12.40 Esencia – režim stvorenia, vzhľad a schopnosti (schválené 1B, 2B, 3C)
- Zakladateľ môže Esenciu používať na stvorenie bytostí aj v civilnej podobe, bez povinnej transformácie.
- Vzhľad sa konfiguruje z pripravených originálnych modelov s nastaviteľnými farbami, rozmermi, textúrami a podporovanými detailmi.
- Stvorená bytosť môže mať ľubovoľný výber podporovaných schopností z katalógu, kombináciu viacerých schopností alebo žiadne nadprirodzené schopnosti. Neznamená to automatický prístup k zakladateľskej autorite, rekurzívnemu udeľovaniu práv alebo schopnostiam mimo technicky podporovaného katalógu; konkrétne výnimky treba schváliť.
- Ďalšia hlavná oblasť: Chaos, s dôrazom na serverovo bezpečné zásahy do reality a možnosť prepracovania alebo vypustenia náročných mechaník.


### 12.41 Zakladateľ – odloženie samostatnej oblasti Chaos
- Používateľ považuje už navrhnutú Autoritu a Esenciu za dostatočne silné a zatiaľ si nie je istý, či chce samostatnú tretiu oblasť Chaos.
- Chaos nie je schválenou súčasťou implementačného rozsahu; prednosť má doladenie existujúcich schopností a doplnkových prvkov zakladateľa. Nie je definitívne vylúčený, možno sa k nemu neskôr vrátiť.


### 12.42 Zakladateľ – poradie dopracovania
- Prednosť má chov môr a motýľov, riadiace rozhranie (interpretácia preklepu používateľa), sídlo a organizácia; ostatné otvorené oblasti sa riešia následne.


### 12.43 Chov môr a motýľov (schválené 1C, 2C, 3A, vlastný variant 4)
- Bežné voľne žijúce druhy je možné odchytiť a magicky premeniť; následne sa dajú rozmnožovať vo vlastnom chove. Kompletný životný cyklus zahŕňa vajíčko, húsenicu, kuklu a dospelého jedinca, viaceré druhy, podmienky a vzácne farebné varianty.
- Starostlivosť o chov vykonáva osobne zakladateľ, nie delegovaní zamestnanci ani plná automatizácia. Používateľ výslovne nechce otravný systém mikrosprávy; starostlivosť má byť jednoduchá, dávková, nenáročná a atmosférická. Konkrétne časovanie a nároky ostávajú na návrh/testovanie.
- Magické využitie vyžaduje fyzickú zásobu hmyzu pri zakladateľovi. Zásoba viacerých jedincov sa prenáša v originálnom špecializovanom predmete; jeho kapacita a forma sa ešte určia. Samostatné diaľkové čerpanie zo vzdialeného vivária nebolo schválené.
- Mory a motýle majú odlišné účely a osud pri skončení spojenia podľa predchádzajúcich rozhodnutí. Vzhľad chovu a nosiča má byť originálny pre REALMS.


### 12.44 Chov – prenosný zásobník v palici (schválené B)
- Zakladateľov originálny reprezentatívny magický predmet je palica s vnútorným zásobníkom živých môr a motýľov. Umožňuje prenášať viac jedincov naraz a používať ich mimo domovského chovu.
- Predbežný návrh kapacity je 64 môr a 64 motýľov, zatiaľ však nebola výslovne potvrdená.
- Presný vizuál, súbeh použitia v civilnej a transformovanej podobe, dopĺňanie zásob a dôsledky straty palice budú dopracované. Palica je nosičom hmyzu, nie zdrojom zakladateľových schopností.


### 12.45 Chov – dostupnosť palice a dopĺňanie zásob (schválené 1C, 2B, 3C)
- Zakladateľ môže palicu kedykoľvek privolať alebo skryť, vrátane použitia v civilnej podobe. Pri strate ju môže privolať späť bez ohľadu na vzdialenosť.
- Pri vstupe zakladateľa do vlastného vivária sa zásoba v palici automaticky doplní z reálne dostupných dospelých jedincov chovu, do podporovanej kapacity. Nemá tým dochádzať k vytváraniu hmyzu z ničoho ani duplikácii jedincov.
- Tým sa odstraňuje ručné odchytávanie pri každom doplnení, nie potreba osobne udržiavať a rozmnožovať chov. Kapacita palice zostáva predbežne navrhnutá, nie výslovne potvrdená.


### 12.46 Riadiace rozhranie – prístup a vyhľadávanie (schválené C, C)
- Zakladateľ otvára súkromné magické rozhranie klávesovou skratkou alebo cez palicu, aj v civilnej podobe. Je oddelené od bežného inventára.
- Rozhranie poskytuje prehľad zásob hmyzu, aktívnych spojení a agentov, stvorených bytostí, emócií, astrálnej projekcie, katalógu schopností a vivária; ilustračné údaje z návrhu nie sú kanonické NPC ani potvrdenou kapacitou palice.
- Vyhľadávanie NPC kombinuje meno, lokalitu, povolanie a mapu emocionálnych signálov s filtrami politického postavenia, majetku, emócií a spoločenského vplyvu, využívajúc údaje príslušných REALMS modulov.
- Prehľad vzdialených NPC má pracovať s evidovanými stavmi bez povinného načítania všetkých chunkov. Súkromný prístup a reálne oprávnenia sa kontrolujú na serveri.


### 12.47 Sídlo – duálne sídlo zakladateľa (schválené C)
- Zakladateľ má fyzickú luxusnú rezidenciu v Overworlde kompatibilnú s civilnou identitou finančného magnáta a tajný vstup do vlastnej súkromnej dimenzie.
- Súkromný priestor má byť skutočným centrom jeho magickej moci; navrhované funkčné priestory zahŕňajú vivárium, centrum mentálnej siete, trezor životných kotiev, priestory Esencie, súkromnú komnatu na kontakt so Supreme, obytné krídlo, záhrady a potenciálnu sieň Elity.
- Rozmiestnenie miestností, prístup hostí a členov Elity, fyzické hranice dimenzie a spôsob získania sídla sa ešte určia. Supreme ostáva tajomstvom zakladateľa. Návrh miestností sa nepovažuje za potvrdený detail každej z nich.


### 12.48 Sídlo – prístup, počiatočné vybavenie a bezpečnosť (schválené 1C, 2B, 3C, 4A)
- Zakladateľ môže do súkromnej dimenzie vstúpiť z tajného vstupu v rezidencii, otvoriť vstup kdekoľvek vo svete a vytvárať trvalé vstupy na vybraných miestach.
- Od začiatku má pripravenú súkromnú dimenziu s palácom a potrebnými funkčnými miestnosťami; výstavba počiatočného sídla nie je podmienkou použitia schopností.
- Každému členovi Elity individuálne určuje prístupové zóny a oprávnenia, ktoré môže kedykoľvek zmeniť.
- Nikto nemôže preniknúť do dimenzie bez zakladateľovho súhlasu; Supreme je jedinou výnimkou. Prítomnosť Supreme ostáva utajená. Oprávnenia musia byť vynútené na serveri, nie iba skrytím portálu.


### 12.49 Organizácia – spoločná štruktúra, vlastné impériá a médiá (schválené C, C)
- Elita má spoločnú organizáciu, pričom každý člen si môže budovať vlastné civilné impérium. Obmedzenie na sedem členov platí pre Elitu, nie pre celú organizáciu, jej zamestnancov a podriadené NPC.
- Zakladateľ individuálne určuje podriadeným úroveň utajenia a prístup k informáciám. Supreme zostáva známy iba zakladateľovi.
- Používateľ požaduje noviny a mediálny vplyv ako súčasť základného systému REALMS, nie výlučne magickú schopnosť. Noviny v hernom svete ovplyvňujú pozornosť, názory a nálady simulovaných NPC; Elita môže vlastniť alebo ovládať mediálne podniky a tým získavať ďalší civilný vplyv.
- Mediálny systém má byť prepojený s Economy, Civilization a Governance a realizovaný deterministickými pravidlami a pripravenými textovými šablónami, bez generatívnej AI. Konkrétne vlastníctvo, distribúcia, dôveryhodnosť, dosah a účinky na fiktívnych NPC zostávajú na návrh.


### 12.50 Organizácia – špeciálne noviny a úroveň utajenia (spresnenie)
- Používateľ výslovne opravuje, že bežné noviny v REALMS už existujú. Nevyvíjať druhý všeobecný novinový systém; špeciálne médiá organizácie majú rozšíriť existujúce mechanizmy a mať osobitné účinky na pozornosť, názory a nálady fiktívnych NPC. Existenciu a rozhrania aktuálnej implementácie treba pri vývoji overiť v repozitári.
- Používateľ sa predbežne priklonil k možnosti B (Elita ako nepotvrdená legenda), ale viac ho priťahuje A (úplné utajenie). Konečné pravidlo zatiaľ nie je jednoznačné; nepredpokladať verejne známu existenciu Elity.


### 12.51 Organizácia – vznik fám a povinné podmienky členstva
- Existencia Elity je spočiatku utajená. Fámy medzi NPC vznikajú prirodzene ako následok pozorovateľných nevysvetlených nadprirodzených udalostí a použitia schopností, nie ako vopred známa legenda. Samotné fámy nepotvrdzujú identitu členov ani existenciu organizácie.
- Používateľ výslovne požaduje povinné podmienky členstva. Neprijímať kandidátov iba na základe ľubovoľného výberu bez podmienok; možnosť výnimky nebola schválená. Konkrétne kritériá, prahové hodnoty a proces prijatia budú dohodnuté neskôr.


### 12.52 Organizácia – sedem kategórií prijatia (schválené, B + C)
- Povinné kategórie: I. hospodárska moc, II. spoločenské postavenie, III. reálne herné úspechy, IV. lojalita, V. kompetentnosť a zodpovednosť, VI. individuálna zásvätná úloha, VII. osobný súhlas zakladateľa.
- Prvé tri kategórie sa hodnotia kombináciou relatívnej pozície vo svete a individuálneho posúdenia oblasti pôsobenia kandidáta; konkrétne prahy ešte nie sú potvrdené (1 % bolo ilustračným príkladom).
- Kritériá sú povinné a ich splnenie nezakladá automatický nárok na prijatie. Maximálny počet členov zostáva sedem vrátane zakladateľa.


### 12.53 Zakladateľ – záverečný súbor rozhodnutí
- Osobné doplnkové schopnosti: regenerácia a teleportácia sú výslovne prijaté. Levitácia sa nezaraďuje. Štít zostáva nejasný vzhľadom na formuláciu používateľa; zatiaľ ho nezaraďovať. Ostatné ponúknuté bojové a doplnkové schopnosti neboli vybrané. Samostatný Chaos zostáva odložený.
- Transformácia: používateľ chce aktiváciu podľa toho, kde sa nachádza; schválený smer je kontextové použitie klávesovej skratky alebo palice a animačná sekvencia (2.1 C s korekciou). Presné priestorové pravidlá ešte nie sú potvrdené. Civilná a magická podoba sa dajú meniť; astrálna podoba patrí do astrálu. Už schválené mentálne a selektívne projekcie do vnímania NPC/pozvaných osôb treba odlíšiť od skutočnej fyzickej podoby; konkrétne prepojenie astrálu a projekcie sa má spresniť, nie automaticky zrušiť predchádzajúce pravidlá. Identitu môže odhaliť svedok transformácie (2.2 B); zachováva sa maskovanie mena, TAB a fingované odpojenie s pravdivými serverovými záznamami. Dostupnosť schopností je individuálna (2.3 C), bojové prejavy predvolene vyžadujú transformáciu; už schválené civilné používanie Autority a Esencie sa zachováva.
- Biologická existencia, smrť a následky (3.1 C, 3.2 B, 3.3 C): zakladateľ určuje svoj biologický vek a starnutie; pri smrti sa automaticky premiestni do vlastného sídla a regeneruje sa. Zachováva si schopnosti, spojenia a stvorené bytosti, pokiaľ ich nezávisle neukončí iná už definovaná podmienka. Dĺžka regenerácie zatiaľ neurčená.
- Autorita nad Elitou: schválených všetkých 13 právomocí – prijatie po povinných podmienkach, vylúčenie, dočasné pozastavenie a trvalé odobratie schopností, prenos magickej pozície, udeľovanie a odoberanie organizačných oprávnení, záväzné úlohy, zvolávanie zasadnutí, privolanie člena do siene, poznanie jeho polohy a stavu, vnímanie použitia jeho schopností, zamedzenie ich použitia proti zakladateľovi, úprava pravidiel a štruktúry. Pri rozhodovaní zakladateľ vyberá, čo podlieha hlasovaniu, a môže zvrátiť výsledok (C). Neplatí voči Supreme.
- Supreme (5.1 C, 5.2 všetky ponúknuté typy cieľov, 5.3 C, 5.4 B, 5.5 B): zakladateľ ho môže kontaktovať v súkromnej komnate svojho sídla, Supreme môže zakladateľa kontaktovať kedykoľvek. Ciele môžu byť civilizačné, hospodárske, politické, organizačné, prieskumné, dimenzionálne alebo nadprirodzené. Časové rámce závisia od konkrétnej úlohy. Pri nesplnení najprv upozorní a následne postupne odoberá schopnosti; obnoviť sa dajú splnením dodatočnej úlohy. Supreme je mimo Elity, utajený pred jej ostatnými členmi a populáciou, nejde o bežný zdroj nových schopností.
- Tým je hlavný koncept zakladateľa koncepčne uzavretý, s otvorenými technickými detailmi a uvedenými nejasnosťami. Pred implementáciou treba konsolidovať konfliktné staršie návrhy podľa najnovších schválených rozhodnutí a rozpracovať šesť ďalších členov Elity osobitne.


### 12.54 Elita – postupné pridávanie ďalších šiestich členov (schválené)
- Prvá verzia modulu má obsahovať iba zakladateľa I. s jeho schválenými schopnosťami a základnými spoločnými mechanizmami Elity. Pozície II.–VII. zostávajú otvorené a neobsadené aj priamo v hre.
- Predchádzajúce návrhy konkrétnych domén a titulov ostatných členov (vrátane III, IV a V) sú iba koncepčné referencie pre budúce rozšírenia, nie záväzný implementačný rozsah ani vopred uzamknuté pridelenie pozícií.
- Mod má byť rozšíriteľný: evidovať sedem pozícií, podporovať neskoršie pridávanie domén, schopností a členov bez nutnosti prerobiť zakladateľov systém alebo existujúce uložené svety. Neobsadené pozície nemajú aktívne schopnosti, NPC držiteľov ani automatické udalosti, ktoré by ich predčasne obsadili.
- Koncepčná fáza zakladateľa je uzavretá; nie je tým potvrdená implementácia ani technické testovanie. Pred vývojom sa musia najnovšie schválené rozhodnutia uprednostniť pred staršími variantmi a otvorené detaily rozlíšiť od povinných požiadaviek.


### 12.55 Pracovné návrhy ďalších členov – nezáväzný výhľad
- Používateľ pripúšťa okrajové rozpracovanie šiestich ďalších pozícií. V prvotnom implementačnom rozsahu podľa 12.54 zostávajú otvorené a neobsadené.
- Na diskusiu, bez záväzného priradenia: II. Orákulum (informácie, pravdepodobnosti, možné následky), III. Dimenzionista (portály, presuny, priestorové hranice), IV. Prízrak (nehmotnosť, utajenie, ilúzie), V. Nekrarcha (mŕtvi, nekromancia, prízračné bytosti), VI. Architekt snov (sny, dočasné mentálne priestory), VII. Vládca svorky (zvieratá a nové špecifické druhy tvorov). Ide o pracovné názvy a domény nadväzujúce na predošlé nápady.
- Orákulum nemá simulovať presnú budúcnosť celého servera ani cestovať v čase; predpovede môžu byť dátové alebo pravdepodobnostné. Nekrarcha nemanipuluje životnou Esenciou zakladateľa. Prízrak a Architekt snov nesmú odoberať jeho nadradenú autoritu. Všetky schopnosti ostatných členov a ich konkrétne limity zostávajú otvorené.


### 12.56 Priorita budúcich domén Elity (schválené)
- Používateľ chce prednostne rozpracovať a postupne vytvoriť tri ďalšie domény: Nekromant (predtým Nekrarcha), Dimenzionista a Architekt snov. Presné poradie implementácie medzi nimi zatiaľ neurčil.
- Orákulum, Prízrak a Vládca svorky zostávajú odložené, nezáväzné návrhy. Pozície a schopnosti sa nemajú automaticky obsadiť ani sprístupniť bez ďalšieho schválenia.
- Prvá verzia zakladateľa zostáva základom; tri prioritné domény možno dopracovať ako samostatné rozšírenia alebo moduly v neskorších etapách. Čísla pozícií z pracovného návrhu nie sú definitívne pridelené.


### 12.57 Tri prioritné domény – pracovný balík na rýchle schválenie
- Nekromant: animácia pozostatkov, privolanie a riadenie nemŕtvych, komunikácia s dušami, vysávanie životnej energie, dočasná nemŕtva premena a špecializovaní originálni nemŕtvi mobovia. Na potvrdenie: spôsob získavania duší, organizácia armád, zánik nemŕtvych.
- Dimenzionista: osobné aj skupinové portály, sieť trvalých priechodov, presun medzi povolenými dimenziami, izolované priestorové komory, zatváranie vlastných portálov. Na potvrdenie: podmienky nových cieľov, rozsah vlastných priestorov a komu možno sprístupniť priechody. Prístup do súkromnej dimenzie zakladateľa vyžaduje jeho povolenie.
- Architekt snov: vyvolávanie spánku, vstup do snov, tvorba samostatných alebo spoločných snových scén, nočné mory, dočasné snové uväznenie a zmena emócií v rámci snovej scény. Na potvrdenie: vstup do bdelého vedomia, následky prebudenia a podmienky úniku. Sny nemajú automaticky prepisovať reálny svet; Autorita zakladateľa ostáva nadradená.
- Všetko uvedené je pracovný návrh, nie schválená implementácia. Ďalšie tri domény zostávajú otvorené.
