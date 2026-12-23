# Governance – pracovný plán hrateľných míľnikov
> Poradie nahradil [03-pravidla-a-milniky.md](03-pravidla-a-milniky.md) (23. 12. 2026).

Aktualizácia 23. 12. 2026. **Pracovný návrh**, nie schválené termíny, rozpočet, kód ani testy. Autoritatívne rozhodnutia sú v [01-design.md](01-design.md). Hlavný koncept vrátane doplnených tém je schválený zakladateľom; implementačné otázky ostávajú otvorené. Economy implementuje Claude Code; nezačínať Governance pred auditom a schválením technického zadania.

## M0 – audit, integrácie a perzistencia
- Overiť skutočné Economy/Civilization buildy, kompatibilné verzie hry/loadera/Javy a dostupné rozhrania. Nenahrádzať existujúce systémy bez auditu. 
- Navrhnúť stabilnú identitu štátu, územia, osoby, úradu, politickej funkcie, právnej normy, zmluvy a konfliktu; serverová autorita, uloženie, migrácie a spoločný simulačný čas.
- Samostatný mod s minimálnymi testovacími dátami/adaptérmi; bez druhého finančného enginu, duplicity populácie či generovania cudzích miest. Minecraft singleplayer aj SMP režimy, explicitné admin oprávnenia a záznam cheatových operácií.

## M1 – založenie štátu (prvý hrateľný prototyp)
Založiť štát, pripojiť sídlo alebo testovacie územie, zvoliť suverénny/politický sandbox, zvoliť a upraviť modulárnu ústavnú šablónu; minimálna sada ústavných právomocí, jeden povinný súd, voliteľná rada/parlament, základný zákon a evidované schválenie, modulárne administratívne členenie, identita štátu a základ hlavného rozhrania správy. Hráč si prehliadne platné pravidlá a ich históriu; trvalé uloženie a zmena ústavy bez rozbitia oprávnení. Najprv jedna monarchia a jedna republika ako reprezentatívne šablóny; zvyšné vybrané šablóny postupne, nie škrtanie z rozsahu.

## M2 – živá politika
NPC aj hráčske funkcie, politické strany, voľby a parlamentné hlasovanie v rámci ústavy, koalície a vláda. 100 % volebná účasť oprávnených voličov (SMP neprítomnosť ešte vyriešiť); povinný nepárny počet mandátov: celé stovky obyvateľov, párne nadol, minimum 1 pri existujúcom orgáne, maximum 149 pri strope 150. Doplniť pravidlá obsadzovania, ukončenia mandátu, zdržania sa, remíz, prerozdelenia kresiel a zastupovania podľa ústavy. Nastaviteľná autonómia NPC v medziach ústavy a vplyv médií s prehľadným vysvetlením rozhodnutí; spravodajstvo cez Economy. Dynastie, politické nástupníctvo, tituly a privilégiá ako voliteľný systém. Political Imperator striktne oddeliť od bežných právomocí; nástroje rozširovať podľa dostupných systémov, v SMP iba v povolenom serverovom režime. Akceptácia: jeden celý volebný cyklus a jeden platný i zamietnutý zákon, legitímna výmena vlády v sandboxe a zachovanie najvyššej moci v suverénnom režime.

## M3 – štát funguje v ekonomike
Zákony a zvolené hospodárske šablóny s reálnym účinkom, verejný rozpočet a skutočné výdavky/príjmy cez Economy; regulácie voliteľné, žiadny povinný univerzálny aparát licencií. Jeden súd rieši podporované zmluvné, občianske, trestné a ústavné prípady, s právnymi následkami podľa ústavy/zákona. Väzenie primárne pre NPC, bez dlhodobého blokovania skutočných hráčov. Štát ako plnohodnotný ekonomický subjekt: podniky, investície, financovanie, verejné zákazky, dotácie a hospodárska politika cez Economy. Ochrana fyzického majetku/technických oprávnení nezávislá od politických rozhodnutí. Občianstvo, pobyt a migrácia koordinované s Civilization, dochádzanie z externých NPC sídiel neskôr s World. Akceptácia: zmena politického pravidla má merateľný dôsledok, transakcia sa vykoná iba raz, neautorizované zásahy sú odmietnuté.

## M4 – diplomacia a organizácie
Dva testovacie štáty, diplomatické vzťahy, zmluvy a modulárna organizácia s členstvom, spoločnými a delegovanými právomocami. Postupne spoločný trh, rozpočet a mena len cez Economy, práva prístupu cez príslušné moduly. World pozdejšie dodá fyzické cudzie civilizácie. Akceptácia: zmluva aj členstvo nadobudnú účinnosť, menia pravidlá, možno ich ukončiť bez straty či duplikácie ekonomických údajov.

## M5 – zákulisie moci
Komplexná herná korupcia a finančné delikty, kontrola verejných financií, politicko-podnikateľské väzby, vplyv integrity NPC, právne dôsledky cez jeden súd a politické udalosti spracované médiami Economy. Autonómne politické krízy, voliteľné spravodajstvo a organizované podsvetie; rešpektovať režim kontroly zakladateľa. Bez paralelných finančných záznamov, duplicity členov alebo obchádzania ochrany sveta. Akceptácia: jeden fiktívny prípad s merateľným finančným a politickým následkom, autonómna reakcia NPC, odhalenie a rozhodnutie súdu, rozdiel správania v suverénnom a politickom sandboxe.

## M6 – vojenská mapa a konflikty
Dynamická strategická mapa, oddelené právne hranice a dočasná kontrola, zmeny počas fiktívnej vojny a diplomatické ukončenie. Autoritatívna hybridná simulácia jednotiek, fyzické NPC len v relevantných oblastiach; abstraktný stav mimo nich. Zdroje, mzdy, zásoby a populácia z príslušných modulov; Maritime neskôr námorné jednotky a Magic fantasy zložky. Nenútiť načítanie celej mapy. Akceptácia: mapa sa mení s uloženým simulačným stavom, príchod/odchod hráča nevytvorí duplicitné jednotky, mierová dohoda právne ukončí konflikt a ochrana uloženého sveta je zachovaná.

## M7 – integrácia a optimalizácia
Integrovať a overiť zdroje údajov: Economy financie a vlastníctvo, Civilization osoby a sídla, Religion viera a cirkevné postavenie, Maritime lode a prístavy, Magic nadprirodzené systémy, World cudzie civilizácie. Posledné štyri rozhrania najprv adaptovať postupne podľa dostupnosti samostatných modulov; ich neexistencia nesmie blokovať základný Governance. Jednotná politická/administratívna/vojenská mapa s ďalšími vrstvami podľa integrácií. Overiť celý cyklus štátu, bezpečné oprávnenia, absenciu duplikácie peňazí/osôb, perzistenciu pri načítaní, výkon singleplayer a SMP; UI a balans iterovať podľa herného testu zakladateľa.

## Akceptácia naprieč míľnikmi
- Schválený dizajn, bezpečné oprávnenia a test neplatných operácií; stabilné ID, save/reload, opakovanie udalostí bez dvojitého účinku. Testovať aj 100, 1 000, 10 000 a 15 000+ rezidentov formou fiktívnych dát (nie nutne fyzické entity).
- Testovať výkon na MacBook Air M4: MSPT/FPS, ukladanie, pamäť a počet fyzických entít; čísla až po meraní. Nevyžadovať LLM/API počas hrania.
- Rozhranie integrovať do existujúcej správy štátu, nebudovať paralelný administratívny dashboard. Každý míľnik má hrateľnú ukážku; originálne modely a vizuály, žiadna povinnosť zakladateľa ručne programovať.
- Otvorené dizajnové rozhodnutia uzatvárať pred príslušnou implementáciou; najmä detailné ústavné šablóny, volebné mechaniky, občianstvo, dane, politická autonómia, konkrétne cheatové nástroje, zmluvy a mapa. Nezamieňať koncepčne prebratú oblasť s úplne špecifikovanou alebo funkčnou implementáciou.
