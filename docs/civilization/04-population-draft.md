# Civilization – populácia: návrh 0.1
Stav: **STARŠÍ DRAFT – nahradený rozhodnutiami v [05-population-decisions.md](05-population-decisions.md).** Návrh z pokračovania brainstormingu 20. 12. 2026. Existujúce schválené smerovanie v 01-design.md zachované; čísla nížšie sú štartovací balans, nie schválená implementácia ani výsledky testov. Nezačínať programovať.

## Ciele a už dohodnuté hranice
Reálna populácia s migráciou, pôrodmi, úmrtiami, bývaním podľa funkčnej kapacity, pracovným a spoločenským životom. Nerobiť zo správcu mesta opatrovateľa každého NPC. Rast a kvalifikácia majú hodnotu, ale nemajú blokovať prvé hodiny hry. Mestá majú mať priestor pre rôzne špecializácie. Žiadne povinné pevné populačné limity z výskumného stromu. Civilization musí byť samostatne hrateľný bez Economy, Governance, Religion, Magic a World. Vnútromestská logistika stále odložená na koniec.

## 1. Začiatok osady
- Navrhovaná prvá skupina: 6 dospelých občanov po legitímnom založení osady, schválenom mieste a dostupnom základnom štartovacom zázemí (tábor alebo prvý dom/ubytovňa) a potravinách. Presný spôsob získania štartovacieho vybavenia ešte dohodnúť pri výstavbe. Žiadne okamžité bezplatné veľké stavby ani bezplatné nekonečné NPC.
- 2 začínajúci stavitelia, ostatní univerzálni obyvatelia s rôznymi talentmi; funkcie zvolí hráč, nie povinný zoznam baník/farmár. V prvých minútach dostupné základné práce, netreba univerzitu ani veľký town hall.
- Štartovacie ubytovanie má byť regulárne a jednoduché, nie nútená krčma. Hráč si rozširuje bývanie a pracoviská podľa svojho zámeru. Radnica je centrálna evidencia, nemusí ísť o palác.

## 2. Príchody a odchody
- Prirodzený rast najmä od migrácie v prvých hodinách. Noví dospelí (jednotlivci, rodiny; neskôr kvalifikovaní odborníci) prichádzajú v malých dávkach po deterministicky limitovaných intervaloch. Návrh interval: 20 minút aktívnej simulácie, nie každé preskočené svitanie. Pri dobrej začínajúcej osade 1–2 príchody v jednom intervale, pri atraktívnom rozvinutom meste 1–3 alebo viac podľa otestovaného balansu.
- Atraktivita podľa dostupného vhodného bývania, dostatku jedla, pracovných možností a kvality života. Pracovné miesta/obytné miesta a jedlo obmedzujú rast, NIE počet bodov výskumu. Zakúpené/dovezené potraviny platia rovnako ako lokálne vyrobené. Obmedzený počet uchádzačov môže prísť aj bez okamžitého pracovného miesta; žiadny slepý cyklus, pri ktorom chýbajú pracovníci na výstavbu domov.
- Tri jednoduché režimy navrhovanej politiky príjmu: otvorené (automatický nábor), kontrolované (cieľ počtu obyvateľov alebo vybrané profesie), pozastavené (neprijímať nových prisťahovalcov). Pôrody nie sú tlačidlo prisťahovalectva. Rozšírené hranice a zákony neskôr Governance.
- Cielený nábor odborníkov: zadáš profesiu/zručnosť; mesto ponúkne kandidátov po rozumnom čase. Atraktívnejšie mesto/lepší kampus priláka väčší výber; nie náhodný „respawn“ kandidátov bez hraníc. Náklady a mzdy až integrácia Economy, samostatná verzia používa potreby a vysvetliteľné obmedzenia bez nutnosti peňazí.
- Migranti môžu byť dočasne generovaní z abstraktného externého poolu; neskôr World prepojí so skutočnými obcami. Vznik/zánik občana iba raz, perzistentná ID. Viditeľný príchod na miesto/ubytovanie, bez dlhých fyzicky simulovaných trás.
- Odchod len pri dlhodobo zlom stave, po varovaní a primeranej lehote. Dočasný nedostatok jedla alebo pracovná prestávka nespustí masový odchod. Žiadne náhodné vlny straty populácie bez vysvetlenia. Rozhodnúť, či je dobrovoľná emigrácia súčasťou štandardného balansu.

## 3. Rodiny, deti a demografické hodiny
- Rodiny a domácnosti sa prirodzene vytvárajú podľa vzťahov, dostupného vhodného bývania a podmienok. Nie každý dospelý musí vytvoriť rodinu a rodičovstvo nie je povinné. Hráč nemusí ručne určovať páry, ani aktívne zbierať deti.
- Pôrody v rozumných intervaloch, limit podľa domácností, možností a životných podmienok; priebežný rast, nie exponenciálne množenie bez hraníc. Nenarodené deti nemajú vopred obsadené pracovné miesta, ale plánovanie kapacity upozorní na budúce potreby.
- Návrh troch možných časových profilov (porovnať): rýchly 1 h aktívnej simulácie = 1 rok NPC, vyvážený 2 h = 1 rok, pomalý 4 h = 1 rok. Odporúčanie vyvážený: dospelosť v 18 rokoch po 36 h, 100 h hrania = 50 rokov simulačného veku. Vek pri príchode rôzny; prirodzená výmena generácií. Čísla NESHCVÁLENÉ. Komprimovať čas, nie preskakovať náhle medzi vekmi; voľba rýchlosti pri založení sveta/konfigurácii. Vypnutá hra nestarne; živý SMP server využíva jednotný simulačný čas a čas plynie počas skutočnej aktivity podľa neskôr nastavenej politiky servera. Spánok/časové príkazy nesmú opakovane vynulovať pôrodné, vekové alebo imigračné intervaly.
- Navrhované etapy: 0–5 predškolák, 6–17 žiak, od 18 pracujúci dospelý, neskôr starší občan (orientačne 60+). Dieťa a žiak sa nezaoberajú plnohodnotnou produkciou. Škola rozvíja schopnosti, ďalšie vzdelávanie/učňovské miesta až po základnom veku; detaily vzdelávania ďalší krok.
- Starší dokážu pracovať primerane schopnostiam a odovzdávať skúsenosti (mentori, správcovia); žiadne okamžité povinné vyradenie v 60. roku. Prirodzená smrť postupná a variabilná (ilustračný vek 70–90), zdravotný stav a starostlivosť môžu ovplyvniť pravdepodobnosť. Nie všetci naraz. Nový odborník alebo vyškolený nástupca, organizácia pokračuje; skúsenosti zosnulého sa neprenesú magicky celé. Úmrtia pre prirodzené/herné príčiny (napr. nehody/monštrá, dlhodobý nedostatok), nie náhodné bezdôvodné tresty. Zdravie a choroby detailne neskôr. Systém eviduje mená/rodiny/vek/úmrtia, pamätníky/krypty podľa voľby hráča; náboženský obsah nezávislý.
- Nezavádzať simulátor komplikovaných individuálnych životov či LLM. Malý perzistentný súbor údajov: identita, vek, domácnosť, vzťahy potrebné pre hru, schopnosti, povolanie/pracovisko, miesto pobytu, zdravotný stav a jednoduchá spokojnosť; počet ďalších dát obmedziť.

## 4. Kapacita a bývanie
- Hra skoordinuje reálnu ubytovaciu kapacitu podľa vhodných lôžok a vymedzenia bytov/izieb/ubytovní. Nie podľa úrovne budovy. Fyzické lôžka a záznamy musia byť konzistentné; náhodné pridané postele po svete sa bez registrácie nezapočítajú. Základné kvantitatívne požiadavky bezpečného priestoru, prístupu a vhodnej kapacity; komfort/dizajn bonus. Neriešiť ručne každú posteľ.
- Rodiny sa snažia zostať spolu; priraďovanie vhodného voľného bývania automaticky, ak možno blízko práce, s manuálnou výnimkou. Jednoduchá dočasná rezerva (ubytovňa) pre nových ľudí a prechodné výpadky bývania. Nevyhadzovať rodiny z domov z dôvodu zmeny práce ani nedostatočnej úrovne domu.
- Rozlišovať počet ľudí, voľné lôžka, pracovné miesta, počet dospelých pracujúcich/uchádzačov, žiakov a seniorov. Nie umelý limit 25 občanov, odomykaný univerzitou. Technický limit počtu aktívne simulovaných entít (nie to isté ako kapacita mesta) konfigurácia a benchmark.

## 5. Hráčska kontrola a príklad
Ilustračný vývoj pri splnení podmienok, nie prísľub: štart 6 dospelých; 2 h 12–18 obyvateľov; 10 h 35–60; veľké mesto 100+ až podľa ubytovania, práce, potravín a výkonu. Nezakladať rast na pasívnom nechávaní hry zapnutej bez zdrojov.
Príklad mesta 100 ľudí: 64 bežných dospelých, 21 detí/žiakov, 15 seniorov; 58 dospelých a 4 seniori pracujú = 62 zamestnaných; 6 dospelých mimo práce + 11 seniorov bez práce + 21 detí = 38. 112 miest na bývanie, 68 pracovných miest -> 6 voľných. Pribudnutie ľudí zodpovedá reálnym potrebám, radnica ukáže konkrétny dôvod zdržania rastu. Tvojím rozhodnutím je prilákať odborníkov, rozšíriť školu alebo bývanie, nie prideľovať každému posteľ.
- Identita a rodinná história zostávajú v dátach aj keď NPC nie je fyzicky načítaný. Hra lokálne zobrazí reálne osoby podľa miesta a dennej rutiny, abstraktnú populáciu aktualizuje dávkovo mimo aktívnej oblasti; ľudia/trasy nevynucujú načítanie chunkov. Nespawnovať dvojnásobný počet alebo nekonzistentné fyzické a dátové identity. Presný detail miestnej optimalizácie až audit/výkonnostné testy.
- Neskôr nastaviteľné tempo populácie, starnutie, odchody a technický limit bez zmeny pravidiel existujúceho sveta bez upozornenia. Standard najprv bez encyklopédie nastavení.

## Rozhodnutia na explicitné schválenie
- štart 6 dospelých a dobrovoľná skladba pracovných miest;
- hlavný zdroj rýchleho rastu sú dospelí migranti, pôrody dlhodobý vývoj;
- odporúčaný vyvážený časový model 2 h / rok, alternatívy 1 h a 4 h;
- spôsob kontroly náboru, prechodná rezerva bývania, pomalá a vysvetlená emigrácia;
- čo má byť štandardná úmrtnosť (prirodzený vek + herné príčiny; neskôr nastavenia).
Po odpovedi zakladateľa pretaviť schválené body do 01-design.md; tento dokument následne označiť ako schválený alebo aktualizovať. Ďalšia téma pracovná sila/bytový fond/vzdelávanie. Logistika posledná.
