# MC Módy – vízia a roadmap
Dátum: 20. 12. 2026. Stav: dizajnové rozhodnutia z brainstormingu; bez implementácie v rámci tohto záznamu.

## Vízia zakladateľa
Minecraft Java ako dlhodobý fantasy sandbox: budovanie a správa civilizácií, ekonomika, moc získavaná hraním, obchod, vzdelávanie, prieskum. Zachovať reálny survival: materiály, fyzické stavby, obyvatelia s povolaniami, zmysluplný čas výstavby. Odstrániť frustráciu a rutinnú údržbu, nie progres. Preferovaný fantasy/stredoveký až renesančný štýl; Create a iné technické modifikácie môžu obsluhovať iné typy hráčov, ale nemajú byť povinné. Používateľ je kreatívny riaditeľ a tester, nie manuálny programátor či modelár.

Primárne singleplayer na MacBook Air M4, perspektívne SMP s kamarátmi; bez platených API kľúčov počas hrania. Modifikácie majú prioritne využívať existujúce funkčné riešenia pri rešpektovaní licencií. Neplánuje sa verejná distribúcia; súkromné použitie však automaticky neznamená povolenie kopírovať chránené aktíva. Úspora Claude Code usage: moduly, samostatné menšie míľniky, audit a testovanie pred rozsiahlym prepisom. Cieľ prvých hrateľných prototypov v dňoch, plná civilizačná hra si vyžiada iterácie a dlhšiu prácu.

## Schválené poradie modulov
| Poradie | Pracovný názov | Obsah | Stav |
|---|---|---|---|
| 1 | Economy | Trhová ekonomika, podniky, banky, investície, burza, dynamické ceny a obchod; komplexnosť na pozadí, intuitívne rozhranie a vysvetliteľné pohyby cien. | Podľa zakladateľa vo vývoji v Claude Code; tento záznam neoveruje stav jeho kódu. |
| 2 | Civilization | Prepracovanie MineColonies: fyzická civilizácia, obyvatelia, výroba, budovy, plánovanie, vzdelávanie a mestské služby. | Brainstorming obnovený; návrh výstavby a územného plánovania. Economy dizajn paralelne. |
| 3 | Governance | Štáty, inštitúcie, vlády, parlamenty, zákony, občianstvo, povolenia a diplomacia. | Hlavný koncept schválený 23. 12. 2026 ([dizajn](governance/01-design.md)); [pravidlá a míľniky](governance/03-pravidla-a-milniky.md); [G1](governance/04-milnik-g1-stat-a-ustava.md) schválený 23. 12. 2026. |
| 4 | Religion | Cirkvi, náboženstvá, kulty, uctievanie, božstvá a náboženský život. | Neskôr, samostatný mod. |
| 5 | Maritime | Lode, námorné cestovanie, prístavná infraštruktúra a služby plavby. | Neskôr. |
| 6 | Magic | Nadprirodzené systémy, magické organizácie, univerzitné fakulty a Elita; bez artefaktov a rún. | Hlavný koncept schválený 25. 12. 2026 ([dizajn](magic/01-design.md)); implementácia neoverená. |
| 7 | World | Cudzie civilizácie, kultúry, lokality, prieskum a svetové generovanie. | Úplne na koniec. |

## Závislosti a budúca integrácia
- Jeden repozitár, samostatné projekty/buildy. V tejto fáze mody navrhovať a vyvíjať nezávisle, nie navzájom podmieňovať ich spustenie. Neskôr nájsť funkčnú rovnováhu (kompatibilita, balanc, integračné rozhrania).
- Economy vlastní peniaze, ceny, obchodné kontrakty a finančné operácie. Civilization vlastní populáciu, pracovné miesta, výrobu, fyzické zásoby a stavby. Budúce integrované banky a burza sú ekonomické podniky vytvoriteľné hráčom; Civilization nemá duplikovať finančný systém. Governance vlastní politické pravidlá; Religion uctievanie a vieru; Magic nadprirodzené schopnosti; Maritime námornú prevádzku; World cudzie fyzické civilizácie a obsah sveta. Presné hranice rozhraní zatiaľ návrh.
- Navrhnúť stabilnú identitu mesta, inštitúcie, podniku, pracoviska a zásielky, konzistentné jednotky času a materiálov. Žiadne duplicitné účtovanie alebo produkcia. Najprv audit existujúceho Economy projektu, keď bude potrebné integračné rozhranie; nepredpokladať jeho implementáciu.
- V singleplayeri musí mať špecializácia mesta zmysel aj bez ostatných hráčov: možnosti NPC obchodných partnerov / simulovaných trhov. Konkrétne riešenie v Economy vs World ostáva otvorené; nemusí sa čakať na celý World, aby test trhu fungoval.
- Dôležitý herný príklad: bohaté finančné/obchodné prístavné mesto, banky, investičné firmy, univerzitná štvrť a luxusná architektúra (kremeň/kalcit a ďalšie materiály, mramor prípadne z kompatibilného modu). Základ živobytia zabezpečený, väčšina surovín nakupovaná. Iní hráči môžu prevádzkovať bane, farmy alebo Create výrobu. Žiadna povinnosť vybudovať všetky odvetvia. Prístav má byť ekonomickým centrom.
- Cez jednotlivé moduly rozvíjať naturalizovaný progres bez OP: zakladateľ osady -> správca mesta -> vlastník podnikov/územia -> vládca civilizácie. Žiadne automatické bezplatné všemocné oprávnenia.

## Schválený model optimalizácie sveta
- Fyzická simulácia v okolí hráča / načítaných relevantných chunkov: viditeľní obyvatelia, stavitelia, pracoviská, lode v prístave, obchodníci.
- Abstraktná simulácia mimo aktívnej oblasti: produkcia, populácia, obchod, zásielky a stav cestovania. Nepresúvať fyzicky každého kuriéra alebo obchodníka tisíce blokov medzi mestami; nevynucovať načítanie celej trasy.
- Zásielka je dátový záznam (obsah, vlastník, pôvod, cieľ, stav, čas). Pri doručení sa materiál presunie iba raz; pri načítanom prístave možno zobraziť príchod lode/vykladanie. Animácia nesmie byť druhým zdrojom tovaru. Vnútromestská logistika: hybrid B schválený 21. 12. 2026; viditeľní kuriéri a povozy, nenulový čas a kapacita, bez blokovania dodávky zaseknutou vizuálnou entitou. Detaily v Civilization §12 zostávajú otvorené.
- Budúce technické požiadavky: server autoritatívny, obmedzené tick rozpočty, dávková práca, perzistencia, bezpečný save/reload, bez nárastu vynútene načítaných chunkov a bez offline produkcie pri vypnutej hre bez výslovne schváleného pravidla. Výkon preukázať testovaním na MacBooku Air M4; nesľubovať výsledok bez merania.

## Postup práce
Najprv dokončiť dizajn Civilization v samostatných diskusiách. Až po uzavretí podstatných pravidiel vytvoriť finálne zadanie pre Claude Code. Logistika posledná. Zatiaľ iba dokumentácia, nie programovanie. Každú novú schválenú zmenu zaznamenať do repozitára, neprepisovať súbežné Economy práce.

## Doplnenie World (20. 12. 2026)
Zakladateľ preferuje kompaktné regióny s bližšími mestami/osadami a rezervou územia na rozširovanie. Fantasy druhy sa pridávajú až vo World. Fyzické cudzie osady a generovanie teraz neimplementovať v Civilization; abstraktné externé organizácie/trhy koordinovať s Economy. Podrobnejšie v [dokumente rozhodnutí](civilization/07-employment-education-decisions.md).

## Predchádzajúce pozastavenie (20. 12. 2026)
Zakladateľ chce pozastaviť Civilization a dokončiť Economy, pretože súvislosti miezd, pracovného trhu, zdravotníctva a verejných rozpočtov už vyžadujú pevné integračné hranice. Pokračovať v existujúcom Economy projekte, neprepisovať ho a nepredpokladať jeho reálny stav. Civilization ostáva koncepčne samostatný, s minimálnym vymeniteľným ekonomickým fallbackom. Po návrate [otvorené rozhodnutia Civilization](civilization/02-open-decisions.md): výstavba a územie; logistika posledná.

## Nápad do backlogu: noviny a spravodajstvo (20. 12. 2026)
Ďalšie nápady naprieč modmi: [napady.md](napady.md).

Zakladateľ spomenul noviny. Zatiaľ len koncept, nie ďalší schválený mod ani zmena poradia. Návrh: spoločný systém udalostí a periodických vydaní, fyzické čitateľné noviny/kronika a nástenka. Economy poskytne vysvetliteľné správy o cenách, podnikoch a obchode; Civilization miestne projekty, personálne zmeny, školstvo a obyvateľstvo; Governance vyhlásenia, voľby a zákony; Religion, Maritime, Magic a World ďalšie udalosti po integrácii. Vydavateľstvo/tlačiareň ako voliteľný podnik, možnosť nezávislých novín alebo vlastnej hráčskej redakcie až podľa potreby. Text vytváraný pravidlami z existujúcich dát/šablón, nie nutnosť LLM alebo plateného API. Oddeliť fakty, názory a hypotézy, nevymýšľať neexistujúce udalosti; historické vydania majú trvalý simulačný dátum. Nepridávať povinný hut, nové závislosti ani rozsiahle textové simulácie. Najprv dokončiť Economy; detail navrhnúť neskôr.

### Spresnenie novín a Governance – otvorený návrh
- Zakladateľ zdôrazňuje vlastnícku slobodu: v predvolenom singleplayer sandboxe nemá fikcia spravovania štátu automaticky odobrať hráčovi kontrolu nad ním založenou civilizáciou. Governance orientovať aj na medzimestské a medzinárodné organizácie, zmluvy a spoluprácu, nie povinné revolúcie alebo zosadenie hráča. Hráč si môže zvoliť politické usporiadanie/voľby v SMP. Spokojnosť občanov a právomoci správcu odlíšiť od náboženského uctievania (Religion) a samotného vlastníctva. Presný model ešte neschválený.
- Noviny navrhnuté ako voliteľný fyzický predmet, bulletin/novinový stojan/archív v knižnici, verejné a súkromné vydavateľstvá. Vydavateľstvo si zvolí oblasť pokrytia a interval (napr. raz za 30–60 aktívnych minút), redakčná práca + skutočný papier/atrament, tlač obmedzeného nákladu, distribúcia cez miestne predajné miesto a neskôr Economy (cena, predplatné, odmena, reklama). Výdaj aj predaj spotrebuje skutočný inventár; nevyžadovať fyzického doručovateľa každého výtlačku. V jednom vydaní sú napr. ekonomika (agregované ceny, príčina), miestne projekty, dopyt po pracovníkoch, verejné rozhodnutia a medzimestské udalosti. Čitateľ sa dozvie informácie a môže podľa nich konať, napr. investovať, presťahovať prevádzku alebo reagovať na pracovnú ponuku. NPC abstraktne konzumujú záznamy, ak sú dostupné, bez samostatného čítania/AI pre každé číslo. Žiadne magické zvýšenie či zníženie lojality z publikovania; jednoduchá reputácia zdroja, odlišovať overené herné udalosti od hráčskeho komentára a od odhadu. Noviny nemajú automaticky vyvolávať zmeny režimu. Samostatný modul zatiaľ nezakladať. Koncept/evidence, nie rozhodnutie o implementácii. Vlastníctvo, dôveryhodnosť, obsah a predaj doladiť po Economy a Governance.

## Návrat k Civilization (20. 12. 2026)
Zakladateľ po kontrole Economy dokumentov potvrdil návrat k dizajnu Civilization. Economy návrh je dostatočný pre koncepčnú koordináciu, kód nie je overený. Nezačínať programovať. Aktuálna téma [výstavba a plánovanie](civilization/08-construction-planning-draft.md). Zachovať samostatné moduly a logistiku na koniec.

## Návrh rozdelenia zodpovednosti a AI práce
[Pracovná matica modulov a spolupráce AI](01-module-boundaries-and-ai-workflow.md) – predložený návrh vlastníctva jednotlivých mechaník, integračných hraníc a vedúcich koncepcie; nemení schválené poradie.

## Stav Economy (20. 12. 2026, Claude)
Koncept Economy je uzavretý: dokumenty [docs/economy/01–18](economy/) (základ, centrálna banka, trh a obchod, burza, regulácia, firmy, nehnuteľnosti, banka, poisťovňa, investičná spoločnosť, holding, NPC ekonomika, prvá verzia, finančný imperátor). Ďalší krok: zadanie pre Claude Code na Fázu 1 podľa [17-prva-verzia.md](economy/17-prva-verzia.md). Ladenie čísel až po prototype.

## Civilization – hlavné oblasti koncepčne prebraté (21. 12. 2026)
Hybridná logistika, rozšíriteľné sklady, kuriéri/vozíky/povozy, vplyv ciest a nastaviteľné priority potvrdené. Námorná doprava bude prepojená do spoločnej logistiky cez prístav a Maritime, bez duplikácie objednávok alebo zásob. Následuje technický audit a hrateľné míľniky; nie tvrdenie o dokončenej implementácii. [Pracovný návrh](civilization/11-implementation-roadmap.md).

## Governance – stav k 22. 12. 2026
Hlavné tematické oblasti koncepčne prebraté: ústavné šablóny a voľba režimu, jednotný súd, voliteľná regulácia, voľby a populačné mandáty, modulárne medzinárodné organizácie, hybridná vojenská simulácia a dynamická mapa. Platné rozhodnutia sú v [01-design.md](governance/01-design.md). [Pracovný návrh hrateľných míľnikov](governance/02-implementation-roadmap.md) nie je schválením implementácie; presné pravidlá, integrácie a technický audit ostávajú otvorené. Economy implementuje Claude Code samostatne. Ďalší modul v schválenom poradí: Religion.

### Historická korekcia stavu Governance – 22. 12. 2026
Zakladateľ doplnil zásadnú otvorenú oblasť: korupcia, tunelovanie a príbuzné praktiky. Governance zatiaľ nie je koncepčne uzavretý. Pracovné míľniky sú provizórne a budú doplnené po uzavretí týchto mechaník. Religion zatiaľ nezačínať ako náhradu za dokončenie Governance.

## Governance – hlavný koncept uzavretý (23. 12. 2026)
Zakladateľ potvrdil posledný blok voľbou C. Doplnili sa korupcia a finančné delikty, politické krízy, tajné služby a podsvetie, šľachta/dynastie, modulárne administratívne členenie, hospodárska politika štátu, občianske práva a justícia, autonómia NPC, volebné pravidlá a voliteľný Political Imperator. Týmto je prekonaná historická korekcia z 22. 12. 2026. [Schválený hlavný koncept](governance/01-design.md) a [aktualizovaný pracovný plán M0–M7](governance/02-implementation-roadmap.md) sú uložené v repozitári. Implementácia Governance začala míľnikom G1 (docs/governance/04); detailné pravidlá a integrácie pred jednotlivými míľnikmi, technický audit a merania ostávajú otvorené. Nasleduje koncepčný návrh Religion v samostatnej diskusii.

## Prioritizácia po Religion (25. 12. 2026) — schválené zakladateľom
Maritime ako samostatný plnohodnotný mod odložiť na neurčito, nie definitívne zrušiť. Existujúce prístavy, lodenice, základná abstraktná doprava a ekonomické/logistické systémy ponechať v ich doterajších moduloch; nevytvárať teraz nový engine plavby. Fyzické ovládateľné lode možno neskôr riešiť kompatibilným modom po overení techniky/licencie, prípadne vlastným vývojom ak hranie preukáže potrebu. Ďalšie aktívne poradie: Magic (vrátane rozpracovanej Elite), potom World. Religion koncepčne uzavretá, implementácia stále po pridelených míľnikoch ([canon](religion/01-design.md), [brief](religion/03-implementation-brief.md)).

## Magic – hlavný koncept schválený (25. 12. 2026)
Zakladateľ schválil revíziu 2 [dizajnu Magic](magic/01-design.md): šesť disciplín a päťstupňovú progresiu, magické fakulty v univerzitách, akademickú hierarchiu, Magický koncil, božskú podriadenosť mágie Elite, patronát a edikty. Bez rún a systému artefaktov. Detailné portfóliá členov Elity sa ďalej vedú osobitne; otvorené návrhy tam neboli automaticky schválené. Čísla, implementačný brief, API audit a testovanie ostávajú otvorené. Nasledujúci aktívny modul na koncepčný návrh je World; Maritime ostáva odložený.
