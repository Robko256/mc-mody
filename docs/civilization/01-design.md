# Civilization – dizajnový brief
Dátum: 20. 12. 2026. Stav: pracovný dizajn, nie implementácia. „Dohodnuté“ = smer potvrdený v brainstormingu; konkrétne čísla a mechanizmy označené ako návrh sa testujú alebo ešte schvaľujú.

## 1. Cieľ a hranice
Prepracovať zážitok MineColonies, nie začať od nuly z princípu a nie slepo kopírovať celý existujúci mod. Najskôr preskúmať pôvodný kód a existujúce kompatibilné vylepšenia (pozri výskum). Pôvodný mod bol zábavný vďaka skutočným staviteľom, pracovníkom, postupnej výstavbe a mestám. Najväčšie problémy používateľa: zasekávanie NPC (ploty, svahy, vchody; musel vyrovnávať terén WorldEditom), zložité racks/sklady/requests, veľmi pomalé doručovanie (používal elixíry rýchlosti), bývanie, umelé závislosti a nepraktické cheat/repair nástroje. Cieľ: spoľahlivá živá spoločnosť, v ktorej s rozvojom rastie hráčova sloboda a schopnosti, nie objem rutinných povinností.

Minecraft zostáva hrou: skutočné budovy, stavanie blok po bloku alebo v dávkach staviteľmi, skutočné zdroje, pracovníci, cestovanie a objavovanie. Nie Excel, nie okamžité neobmedzené umiestnenie hradu. Singleplayer, neskôr SMP, MacBook Air M4, bez plateného API počas hry. Hráč navrhuje a testuje, Claude Code/Codex implementujú. Neprepisovať Economy, neimplementovať Governance/Religion/Maritime/Magic/World ako jadro Civilization.

## 2. Základná koncepcia – schválený smer
**Budova = nehnuteľnosť; inštitúcia = organizácia; oddelenie = funkcia; občania = pracovná sila.**
- Namiesto desiatok malých povinných huts zoskupiť funkcie do rozširovateľných inštitúcií a komplexov.
- Začiatočník nemusí postaviť megakomplex. Začína s jadrom, pridáva oddelenia a pracovné miesta podľa potreby. Rozsah a fyzické vybavenie určujú kapacitu, nie mechanické „1 hut = 1 worker“.
- Oddelenia nemusia fyzicky stáť v jednej stavbe ani na jednom pozemku. Inštitúcia môže spravovať vzdialené polia alebo dielne, a hráč si môže zvoliť viac samostatných špecializovaných podnikov. Zachovať voľbu architektúry a veľkosti.
- Špecializácie mesta vznikajú z reálnych odvetví, infraštruktúry a odborníkov, nie zo svojvoľných buffov/debuffov alebo povinného výberu role. Obchodné/finančné, univerzitné, banské, poľnohospodárske, prístavné a ďalšie mestá. Nie každé musí byť sebestačné.
- Radnica ponúka jeden zrozumiteľný prehľad obyvateľov, pracovných miest, zásob (dostupné/rezervované), projektov, stavu a konkrétneho dôvodu zdržania; detail voliteľný. Hráč rozhoduje, čo rozvíjať, nie prečo NPC stojí v kúte.

## 3. Konsolidované typy (približne 18, nie pevný limit)
| Inštitúcia/komplex | Funkcie a oddelenia |
|---|---|
| Radnica / palác / magistrát | Správa mesta, obyvateľstvo, evidencia, územné plánovanie/geodézia. Palác nie povinná architektúra. |
| Obytné budovy | Malé domy, mestské rezidencie, ubytovne, luxusné sídla podľa reálnej kapacity a komfortu. |
| Krčma | Spoločenské centrum, večerný život, návštevníci/nábor, oslavy. Dočasné ubytovanie už nie hlavný účel. |
| Centrálny sklad | Jedno hlavné rozhranie a spoločná evidencia zásob, pracovníci kuriéri priamo v sklade, kapacitné rozšírenia. |
| Staviteľský úrad | Stavitelia, čaty, architekti/stavbyvedúci, plánovanie, infraštruktúra. |
| Poľnohospodársky statok | Farma + plantáž, chov kráv, oviec, sliepok, prasiat, králikov, včelárstvo, kompostovanie ako integrovaný proces. Kvety voliteľný výstup, nie samostatný povinný hut. |
| Rybárstvo | Samostatná voliteľná prevádzka pri vode. |
| Gastronomický komplex | Kuchyňa + jedáleň/reštaurácia, pekárenské oddelenie; možnosť špecializovanej pekárne. |
| Ťažobný podnik | Geológia, špecializované bane, kameňolomy a iné stavebné suroviny. Nether: najprv expedície, potom fyzická vysunutá baňa (schválený kombinovaný model), preosievaciu stanicu zrušiť ako samostatný typ a nevytvárať obchádzku limitov rúd. |
| Lesnícky podnik | Vymedzený hospodársky les, výsadba, rast, zber, obnova, voliteľná píla. |
| Remeselnícky komplex | Kováčstvo, huta, skláreň, kamenárstvo, tehelňa, drvička + betón, farbiareň, výrobňa lukov/vláknových výrobkov, mechanická dielňa, stolárstvo/píla. Funkcie/oddelenia, nie povinné samostatné huts. |
| Škola | Škôlka + základné vzdelávanie. |
| Univerzitný kampus | Knižnica, odborné fakulty, výskum, alchýmia, magická akadémia/mystické miesto, bojová a lukostrelecká akadémia ako voliteľné odborné časti. Postupný rozvoj; magické/náboženské pravidlá neskôr samostatné mody. |
| Zdravotnícky komplex | Nemocnica + voliteľné kúpele, liečenie, zdravotníctvo, oddych a regenerácia; detaily nemocnice a výskumu otvorené. |
| Cirkevný komplex | Kostol/chrám, spoločenský život, krypty, pamätné steny, hrobky a evidencia úmrtí ako možnosť. Religion následne implementuje vieru a praktiky. Cintorín nemusí zaberať veľké pozemky. |
| Kasárne | Konsolidované stráže a ubytovanie, stajne pre jazdeckých NPC. Žiadne povinné kasárenské či strážne veže pre rozširovanie územia. |
| Prístav | Miesto námorných služieb a voliteľná lodenica; plná plavba v Maritime neskôr. |
| Tržnica | Obchodný priestor a zákaznícke služby; peniaze a transakcie v Economy. |

Hradby, vstupné brány, cesty a mosty sú infraštruktúra, nie povinné samostatné pracovné huts. Banky, burza, poisťovne a investičné spoločnosti zakladá hráč cez Economy; fyzické priestory a zamestnanci môžu byť neskôr integrovaní. Geologická stanica/geodetický úrad majú zmysluplnú funkciu v oddeleniach; ich presné organizačné zaradenie otvorené.

## 4. Výstavba
**Dohodnuté:** zachovať skutočných staviteľov, spotrebu materiálov a postupný proces. Majoritne zrýchliť oproti pôvodnej skúsenosti, ale rýchlosť závisí od zručností staviteľov, vybavenia a kapacity. Nemá vzniknúť instant placement obrovského hradu v survival.
- Návrh: stavebné čaty, viacerí stavitelia na jedinom projekte; úlohy rozdelené na neprekrývajúce sa časti, atomická rezervácia skutočného materiálu. Učeň -> staviteľ -> majster, koordinátor pre veľké projekty.
- Návrh: predlohy, náhľad umiestnenia a budúcich úrovní, zrozumiteľný úplný zoznam potrebných materiálov, viditeľný postup, rozpracované projekty a priority. Pri výstavbe na svahu automatické základy v povolenom rozsahu, s náhľadom a bez nechceného ničenia hráčových blokov. Možnosť ciest/mostov, námestí, hradieb, dekorácií, celých ulíc a štvrtí. Navyše registrácia vlastnej/objavenej existujúcej stavby podľa priestoru a funkčného vybavenia ako návrh.
- Návrh: presun stavieb zachováva dáta a využije zachránený materiál, bez duplikácie. Nie požiadavka na prvý prototyp.
- Ilustračné, neschválené časy: menšia/stredná radnica jeden začiatočník 30 min, skúsený 15 min, 3 stavitelia 8 min, 5 skúsených 4 min. Veľký hrad môže trvať hodiny. Testovať balans, nepredstierať nameraný výkon.
- Pracovníci fyzicky pracujú, bloky umiestňovať v obmedzených dávkach. Projekt nedokončiť bez skutočne spotrebovaných materiálov. Pri zlyhaní pathfindingu bezpečné preplánovanie/náhrada, bez teleportovania do nebezpečia a bez blokovania celého mesta jedným NPC.

**Doplnenie – potvrdené 20. 12. 2026:** Automatická príprava terénu podľa vybranej šablóny, registrácia vlastnej/už existujúcej stavby a automatický návrh celých ulíc a štvrtí (hráč určí cieľ a schváli návrh). [Podrobnosti](08-construction-planning-draft.md). Konkrétne parametre a technické hranice ešte testovať.

## 5. Obyvatelia, bývanie a vzdelávanie
**Dohodnuté:** migrácia a nábor, pôrody aj úmrtia. Žiadne nejasné umelé populačné obmedzenia. Bývanie podľa skutočnej kapacity/funkcie, nie 1 obyvateľ za úroveň obytného domu. Automatické priraďovanie bývania blízko práce, s manuálnou možnosťou a zachovaním domácností. Návrh: dočasná ubytovňa pri nedostatku, jasný prehľad dostupnej kapacity. Rôzne typy obydlí a vyššia kvalita ako komfort, nie umelý limit produktivity.
- Návrh kapacít: dom 2–4, mestský dom 6–10, ubytovňa 12–20, luxusné sídlo 4–8. Ilustrácie, nie schválené čísla.
- Zručnosti podľa reálnej skúsenosti, talentu a vzdelania. Automatické obsadzovanie podľa vhodnosti a počtu voľných miest, manuálne prehodnotiteľné. Nezavádzať náhodné nepochopiteľné zmeny práce.
- Škôlka + škola, remeselnícka odborná príprava (cechy/učni a majstri), univerzita a knižnica pre zlepšovanie schopností, špecializáciu a skutočný výskum; nie odomykanie základného fungovania mesta. Napr. stavebníctvo, poľnohospodárstvo, medicína, ekonomika, alchýmia, magické štúdium (hranice Magic neskôr).
- Občania majú život mimo práce: návšteva krčmy, námestia, rodiny, slávnosti, spoločenské aktivity; bez potreby LLM API počas hry. Kostol/chrám a evidencia úmrtí neskôr napojiteľné na Religion. Rozhodnúť presné pravidlá demografie, starnutia, smrti, chorôb a spokojnosti v ďalšom čete.

### Doplnenie populácie (20. 12. 2026)
Podrobnosti a rozhodnutia: [Populácia – 0.2](05-population-decisions.md). Namiesto šiestich štartujú dvaja zakladajúci obyvatelia. Dohodnuté: hráčom regulovaná migrácia vrátane otvoreného príjmu pri nedostatku bývania; rozmanité vzhľady, orientácie, rodiny a osobnosti; prirodzená demografia; bezdomovectvo a opraviteľné spoločenské udalosti; emigračný úmysel s dôvodom, varovaním a možnosťou reakcie, bez simulácie dlhých trás alebo fingovanej smrti. Seniori môžu pracovať, hráč ovplyvňuje dôchodky a financovanie. Civilization má minimálny samostatný ekonomický základ, ktorý sa neskôr nahradí/deleguje cez Economy adaptér; nezavádzať druhú burzu ani paralelné zostatky. Konkrétne migračné možnosti, časový balans (návrh 1 h = 1,5 roka), sociálne udalosti, ekonomické pravidlá ešte testovať/doladiť. Logistika posledná.

- Dodatočne dohodnuté: zdravie a dlhovekosť (herné potraviny, bývanie, starostlivosť, pohyb a oddych), rekreačné služby v krčme a kúpeľoch (žiadne povinné parky/športoviská) a budúca rozšíriteľnosť o fantasy druhy až v World. Detail druhov v World, magické zmeny života v Magic. Využiť dávkovú simuláciu, lokálne vizuálne aktivity. [Doplnenie populácie](05-population-decisions.md).

### Zamestnávanie a vzdelávanie – doplnené rozhodnutia
Automatika obsadzuje miesta podľa kvalifikácie a potrieb mesta. NPC sa samostatne vzdelávajú, sledujú záujmy a kariérne príležitosti, menia zamestnania a rozvíjajú odbornosti cez prax a štúdium. Školy a univerzity zohľadňujú prognózu dopytu; učňovstvo je rovnocenná praktická cesta. Medicína najdrahšie odborné štúdium. Univerzita primárne pre NPC, knižnica prakticky využiteľná hráčom. Konkurenčný pracovný trh a súkromní zamestnávatelia, s autoritatívnym Economy po integrácii, nie duplikácia systému. [Podrobné rozhodnutia a otvorené kariérne mechaniky](07-employment-education-decisions.md).

- Uzavreté doplnenia: jednoduché, profesijne špecifické kariérne stupne, dve kariérne vetvy, obmedzené pracovné benefity; dotovateľné štúdium medicíny a nákladná zdravotná starostlivosť s možnosťou základnej súkromnej úhrady alebo mestského financovania. Podrobné poistenie až Economy/Governance; konkrétne čísla a úhrady otvorené. Civilization dočasne pozastavený, najprv Economy.

## 6. Výroba a služby
- Automaticky známe bežné platné recepty podľa povolania; nie ručne učiť všetky recepty. Komplexné kompatibilné recepty a výnimky riešiť neskôr. Nevytvárať materiál bez vstupov.
- Automatické udržiavanie zásob, cieľové množstvá, zreteľné chýbajúce vstupy a kapacita výroby. Prednostne možnosť výroby bez mikroinštrukcií. Vstupy/výstupy miestneho podniku pripraviť na neskoršie pripojenie Economy.
- Potraviny: jednoduché, dostupné jedlo má postačovať na fungovanie; rozmanitosť a kvalita bonus. Kompostovanie integrované do statku. Zrušiť zbytočne obmedzujúce menu/biomové obmedzenia, pokiaľ to dáva zmysel, ale neodstraňovať hlad a hodnotu poľnohospodárstva.
- Mestské služby ako progres hráča (návrhy): objednávka výrobkov, stavebná zákazka na súkromné sídlo, výskum nájdeného artefaktu, prieskum. Vedecký a magický obsah rozlíšiť od neskoršieho Magic/World. Nie vytvárať len administratívu.

## 7. Bane a lesy
**Dohodnuté bane:** geológ identifikuje miesto; stavitelia postavia skutočnú baňu. V určených pracovných zónach sa postupne dogenerujú ťažiteľné rudné bloky, ktoré ťažia baníci (alebo hráč). Ložisko nevyčerpá natrvalo. Má denný produkčný limit, ktorý sa môže zvyšovať odbornosťou, nástrojmi, úrovňou a infraštruktúrou, ale existuje tvrdý strop. **Žiadne diamanty ani smaragdy z automatizovanej ťažby**; hráč ich hľadá a ťaží osobne (Economy, prieskum). Nie nekonečné fyzické hľadanie pod celým svetom. Materiál sa musí dostať do skladu efektívne (logistika zatiaľ otvorená). Rôzne špecializácie rúd, kameňolomov a prípadne materiálov.
- Návrh na testovanie (NESCHVÁLENÝ balans): kameň 128–1024/deň, uhlie 24–192, surové železo 16–96, surová meď 24–128, zlato 4–24, diamanty/smaragdy v automatizovaných ložiskách 0 (schválené). Konkrétne čísla, definícia produkčného dňa a vzťah k Economy sa ešte dohodnú.
- Navrhované poistky: limit pre spoločné ložisko, nie na baníka či každú novú budovu; manuálna ťažba generovaných rúd spotrebuje rovnaký limit. Generovať len vo vymedzenej schválenej pracovnej zóne, nezničiť hráčove stavby, nezískať dvojaký výnos (fyzický blok vs abstraktná zásoba), nepridávať quota pri opätovnom načítaní. Testovať sleep/time skip, save/reload. Presná regenerácia a geologické pravidlá otvorené.
**Dohodnuté lesy:** geodet/lesník určí hospodársky les; sadenie -> rast (vrátane podpory rastu ak je prípustná) -> výrub -> opätovná výsadba. Vymedzené sektory, druhy stromov, žiadne nekontrolované ničenie okolitej krajiny. Výnos a rýchlosť rastu majú byť primerané, konkrétne čísla otvorené. Píla môže byť oddelením pri lese alebo remeselnom komplexe.

**Doplnenie – potvrdené:** bežné rudy bez povinných regionálnych monopolov, lokálna kvalita a kapacita sa líšia. Zmiešané bane potvrdené koncepčne; existujúcu baňu musí byť možné fyzicky rozširovať a vylepšovať (potvrdené zakladateľom). Presné odomykanie sektorov, postupný prieskum, zdieľaný pracovný limit a stropy jednotlivých surovín ešte doladiť. Lesy, statok a remeslá so zvoleným automatizovaným výrobním režimom potvrdené. Nether schválený ako kombinácia expedičnej stanice a neskôr fyzickej pobočky v dimenzii, bez povinnej kompletnej kolónie; automatizácia ancient debris je povolená s nízkym stropom a vyššími nárokmi na prevádzku. Presný balans a technické riešenie otvorené. [Rozhodnutia a návrh](09-production-resources-draft.md).

## 8. Územie, samospráva a vlastníctvo
- Územný rozvoj nezávislý od strážnych veží a umelého umiestňovania budov na hraniciach. Vymedziť územie, obytné/výrobné/lesné/banské zóny, budúce štvrte a cesty. Spôsob rozšírenia, rezervácie a povolení ešte rozhodnúť, komplexné zákony v Governance.
- Správca mesta, skladu, stavieb, bývania, univerzity ako návrhy rozvoja delegovania. Schválené tri voliteľné režimy: A – poradný, B – obmedzená autonómia v pridelenom rozpočte/právomociach, C – plná autonómia chodu a rozvoja podľa strategických cieľov hráča. Aj v režime C sú významné finančné operácie (najmä zadlženie a predaj majetku) štandardne pod kontrolou vlastníka; správca smie zakladať mestské podniky, samostatné prepínače finančných právomocí schválené. Presný rozsah právomocí, počty, prahy a predvolený režim otvorené. Mesto má vedieť fungovať aj keď hráč objavuje svet. [Podrobnosti](10-autonomy-city-services-draft.md).
- Mestské, súkromné a spoločné vlastníctvo; hráč môže vlastniť baňu, stavebnú firmu alebo iný podnik bez vlastného celého mesta. Neskôr Economy rieši ceny/obchod/kapitál, Governance vlastní právne pravidlá. Presné vlastníctvo, oprávnenia a integrácia otvorené.
- Návrh pre samotný runtime: diagnostika a testovacie/repair nástroje pre vývojára, oddelené od bežného survival hrania. Zakladateľ sa nimi nechce zaoberať v kreatívnom brainstormingu; technický návrh delegovať vývojárovi.

- Údržba budov a vybavenia: mierne chátranie/opotrebenie a občasné opravy, automatizované podľa právomocí a zdrojov (schválené B); bez povinnej stálej ručnej údržby alebo samovoľnej premeny celého mesta na ruiny. Presný model a balans otvorené. [Rozhodnutia](10-autonomy-city-services-draft.md).

## 9. Optimalizácia
Schválená fyzická simulácia lokálne a abstraktná mimo dosahu hráča. Podrobnejšie v roadmap. NPC sa nesmú natrvalo zaseknúť a znemožniť hru; preplánovanie, bezpečné zotavenie a časový limit navrhnúť po audite pôvodného kódu. Žiadne nútené chunk loading po celých trasách, žiadne dáta aktualizované zbytočne každý tick, perzistencia a bez dupikácie. Na začiatku porovnať pôvodný MineColonies a kandidátne úpravy na rovnakom svete (napr. 10/30/50 obyvateľov), merať MSPT, FPS oddelene, zastavenia NPC, trvanie výstavby, počet manuálnych zásahov, save/reload. Výsledky až po meraní.
**Logistika v rámci sídla:** schválený hybridný model B (21. 12. 2026), pozri §12. Schválený je jeden centrálny sklad ako používateľský systém, kuriéri priamo v ňom, žiadne ručné obiehanie regálov a spoľahlivá doprava; presný algoritmus a parametre ostávajú otvorené.

## 10. Progres civilizácie, viac sídiel a správa – schválené 20. 12. 2026
- Hráč od začiatku zakladá civilizáciu s perspektívou vlastného štátu, nie izolovanú kolóniu. Prirodzený rozvoj od osady k mestu a prípadne hlavnému mestu štátu; nejde o povinné pevné herné levely a hráč nemusí založiť ďalšie sídlo.
- Schválené formy expanzie: plnohodnotné mesto, menšia dedina (napr. poľnohospodárska), ťažobná osada (bane a zázemie pracovníkov), vysunutá stanica (prieskum, Nether, vzdialené zdroje), obchodná základňa (obchod a budúce námorné spojenia). Nie každá expanzia musí byť plnohodnotným mestom. Typy neznamenajú povinné huts ani nové moduly.
- Schválená voľba C: kombinovaný model centralizovanej správy a miestnej samosprávy. Zakladateľ určuje a môže meniť mieru samostatnosti jednotlivých miest; centralizácia alebo miestny správca s vlastnými prioritami a rozpočtom podľa nastavenej delegácie. Platí spolu s už schválenými režimami autonómie a prepínačmi právomocí, nie ako náhrada finančných oprávnení.
- Civilization zabezpečuje fyzický rozvoj a prevádzku sídiel, Economy hospodárstvo a Governance neskôr politické usporiadanie, pravidlá štátu, diplomaciu a zákony. Konkrétne podmienky založenia ďalšieho sídla, hranice, právomoci, integrácia rozpočtov a progresový balans ostávajú otvorené. Logistika posledná.

### Medzimestská migrácia – schválené doplnenie
Zakladateľ preferuje samostatnú dobrovoľnú migráciu NPC medzi sídlami vlastnej civilizácie tak, aby sa obyvateľstvo priebežne približovalo k hráčom požadovanej skladbe a potrebám jednotlivých sídiel, bez ručného presúvania každého občana. Nadväzuje na reguláciu migrácie, dopytovo riadené vzdelávanie a autonómny pracovný trh. Pracovné návrhy (ešte nie schválené): zadať cieľové profesijné/kapacitné pásma alebo priority náboru, uplatniť pracovné príležitosti, bývanie, individuálne preferencie a domácnosti; brzdiť chaotické opakované sťahovanie a neželaný odliv nenahraditeľných pracovníkov. Presun zachováva identitu občana a nesmie vytvoriť duplikát. Presné podmienky, čas presunu, výnimky a integračné rozhrania ostávajú otvorené.

**Potvrdenie zakladateľa (ďalšia reakcia):** spoločný pracovný trh civilizácie, dobrovoľné rozhodovanie NPC o presťahovaní aj s domácnosťou, zohľadnenie pracovných príležitostí, miezd, bývania, benefitov a kvality verejných služieb; mestá medzi sebou súťažia o odborníkov. Strategické ciele skladby obyvateľstva nie sú okamžité povinné kvóty; migrácia sa má priebežne prispôsobovať, s možným prirodzeným odlivom talentov. Presné váhy, intervaly, pravidlá pre kritické profesie a technický presun zostávajú na návrh/testovanie.

## 11. Hlavné rozhranie – schválený prístup 21. 12. 2026
- Radnica je primárne fyzické centrum správy civilizácie. Zakladateľ chce navyše prenosný predmet umožňujúci prístup k správe; napr. správcovská kniha, kronika alebo pečať je zatiaľ návrh názvu/formy. Klávesová skratka nie je schválená. Presný spôsob získania, oprávnenia a prípadné rozdiely oproti radnici zostávajú otvorené.
- Jeden prehľad civilizácie s možnosťou detailu sídla je pracovný návrh UI nad už schválenými potrebami (obyvatelia, voľné pracovné miesta, dostupné a rezervované zásoby, projekty, konkrétne problémy a možnosti riešenia). Navrhované sekcie územie, obyvatelia, výstavba, výroba, vzdelávanie, správa a Economy integrácia; konkrétne rozloženie a dizajn obrazoviek ešte schváliť. Ilustračné čísla nie sú balans. Logistika posledná.

## 12. Logistika – schválený hybrid B (21. 12. 2026)
Zakladateľ zvolil B: viditeľní kuriéri, povozy, sklady a fyzické prejavy zásobovania; dodávky majú nenulové simulačné trvanie a obmedzenú kapacitu, ale zaseknutá vizuálna entita nesmie zablokovať fungovanie mesta. Nejde o okamžitý neobmedzený prístup k zásobám ani o úplnú závislosť zásobovania od per-tick pathfindingu. Nadväzuje na už schválenú lokálnu fyzickú a mimo dosahu abstraktnú simuláciu, jednu skladovú evidenciu a spoľahlivé doručovanie. Presné pravidlá lokálnych rezervácií, kapacity, vzdialenosti, vplyvu ciest, poradia zákaziek, vozidiel a správania v prípade nedostupnosti sú otvorené. Medzimestský obchod zostáva samostatnou abstraktnou prepravou; nerobiť duplicitné zásoby a nevyžadovať nútené načítanie celej trasy.

### Potvrdené doplnenia (21. 12. 2026)
- Jeden centrálny sklad a jedno rozhranie pre každé mesto; kapacitu možno fyzicky rozširovať ďalšími budovami/halami. Spoločný prehľad, vyhľadávanie, vkladanie, vyberanie, automatické triedenie. Fyzické kapacity a vlastníctvo rešpektovať; nie magicky neobmedzený inventár.
- Kuriér → ručný vozík → povozy ako progres dopravnej kapacity. Kvalitnejšie cesty, skúsení kuriéri a lepšie vybavenie zlepšujú kapacitu/rýchlosť. Čísla a podmienky odomknutia otvorené. Vizuálny pathfinding nesmie zablokovať autoritatívnu dodávku.
- Prevádzky automaticky objednávajú potrebný materiál; nastaviteľné priority (kritická, vysoká, normálna, nízka). Predvolené príklady: potraviny/nemocnica, výstavba, výroba, rezervy. Hráč si ich môže upraviť. Konkrétne plánovanie a rezervácie technický návrh.
- Zakladateľ výslovne potvrdil, že lode budú súčasťou logistiky. Zabezpečiť neskoršie prepojenie lokálneho skladu, prístavu a lodenice na námornú prepravu. Civilization spravuje fyzické zásoby/prístavné pracoviská, Maritime lode a plavbu, Economy objednávku, cenu a vlastnícke/obchodné transakcie. Jeden autoritatívny záznam zásielky, žiadna dvojitá produkcia alebo doručenie. Vlastníctvo rozhraní a technický kontrakt dohodnúť s Maritime/Economy; neimplementovať samotné lode teraz do Civilization.

Hlavné dizajnové oblasti koncepčne prebraté; implementačné a balančné detaily nie sú všetky uzavreté. Nasleduje technický audit, míľniky a akceptačné kritériá. Bez začatia kódovania Civilization pred schválením technického plánu.
