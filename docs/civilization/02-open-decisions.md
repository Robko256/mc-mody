# Civilization – ďalšia diskusia a rozhodnutia
Aktualizácia 20. 12. 2026. Toto je handoff pre nový chat; nezačínať programovať. Používateľ chce logistiku riešiť až úplne na konci. V nasledujúcich diskusiách uzatvárať mechaniku po mechanike, ponúknuť zrozumiteľné varianty a konkrétne príklady, protinávrhy. Po súhlase rozhodnutia zapísať do 01-design.md a aktualizovať tento zoznam. Neopakovať starý brainstorming a neukladať súhlas asistenta ako schválenie zakladateľa.

## Stav: brainstorming Civilization obnovený
Zakladateľ 20. 12. 2026 potvrdil návrat k Civilization po preskúmaní rozpracovaných Economy dokumentov. Dostatočný koncepčný základ existuje; Economy implementácia nie je overená. Výstavba a územné plánovanie koncepčne schválené; pokračovať výrobou a prírodnými zdrojmi. Logistika posledná. Zatiaľ bez programovania. Pri implementácii skontrolovať skutočné ekonomické rozhrania.

## Aktuálny návrh na odsúhlasenie
- [Populácia – rozhodnutia 0.2](05-population-decisions.md) – smer potvrdený, numerický balans a konkrétne filtre otvorené. Pôvodný 04-population-draft.md je historický návrh. Populácia koncepčne uzavretá; doplnené zdravie, rekreácia a fantasy rozšíriteľnosť. Presné filtre a balans otvorené.
- [Zamestnávanie a vzdelávanie – rozhodnutia 0.2](07-employment-education-decisions.md) – autonómia, konkurencia na trhu práce a dopytovo riadené vzdelávanie potvrdené; jednoduchý profesijný kariérny postup, manažérska vetva, benefity a zdravotníctvo potvrdené koncepčne; konkrétne stupne a balans doladiť. Pokračovať výstavbou a územím až po návrate k Civilization.

- [Výstavba a územie – návrh 0.1](08-construction-planning-draft.md) – koncepčný smer schválený (automatická príprava terénu, existujúce stavby, automatické štvrte).
- [Výroba a prírodné zdroje – návrh 0.1](09-production-resources-draft.md) – lesníctvo, statok/remeslá a baníctvo koncepčne potvrdené; vylúčiť diamanty/smaragdy, bez regionálnych monopolov; progres a fyzické rozširovanie/vylepšovanie existujúcej bane potvrdené; kombinovaný Nether model (expedície → fyzická vysunutá baňa, limitovaná automatizácia ancient debris) potvrdený; detaily zmiešaných baní a progresu doladiť.

- [Autonómia a mestské služby – návrh 0.1](10-autonomy-city-services-draft.md) – všetky tri režimy A (poradný), B (obmedzená) a C (úplná autonómia podľa cieľov) schválené ako voliteľné. Významné finančné operácie predvolene vlastník, zakladanie mestských podnikov v C povolené, samostatné prepínače právomocí a mierne automatizované opotrebovanie/údržba schválené; konkrétne prahy a ďalšie právomoci otvorené.

## Prioritná agenda ďalších diskusií
1. [x] Začiatok hry a populácia (smer; časový balans a konkrétne štartovacie kroky ešte testovať): založenie osady, prví ľudia, nábor, migrácia, pôrody, smrť, starnutie, herný čas, obmedzené kapacity, prepojenie živého sveta na abstraktný stav. Ako vyzerá prvých 30 minút/2 hodiny/10 hodín?
2. [x] Pracovná sila, bytový fond a vzdelávanie (koncepčný smer potvrdený; parametre kariéry a kvalifikácie na doladenie): talent/zručnosti, učni a majstri, škôlka/škola/univerzita; zamestnávanie podľa schopností a automatika; otázka domácností a komfortu; tempo učenia a pracovného života; interoperabilita s inými modmi.
3. [x] Inštitúcie, výstavba, komplexy a územie (koncepčne schválené; detaily balansu neskôr): rozlíšiť organizačné oddelenie a fyzické pracovisko, kapacity, postupný rozvoj, stavebné čaty a rýchlosť, plánovanie štvrtí, prevencia kolízií, vlastné budovy, pripojenie ďalšieho pozemku, spôsoby rozširovania územia bez strážnych veží. Vymedziť potrebné funkcie prvého prototypu.
4. [ ] Produkcia a prírodné zdroje (smer potvrdený vrátane rozširovania a vylepšovania bane; zmiešané bane a presný progres ešte doladiť): presné pravidlá baní (geológ, výber suroviny, denné limity, strop, definícia dňa, generovanie blokov, výpočet výnosu, ochrana pred duplikáciami, parametre schváleného Nether modelu), lesníctvo (výsadba, čas rastu, parcely, druhy), farmy, remeslá, potraviny, udržiavanie výrobných rezerv, recepty, remeselné oddelenia.
5. [ ] Autonómia a mestské služby (režimy A, B, C, prepínače právomocí a mierna automatizovaná údržba schválené): hranice oprávnení správcov, automatická práca vs rozhodnutia hráča, priority, výnimky, parametre údržby, návrhy projektov, bežné služby pre hráča, správanie a večerný život.
6. [ ] Progres, špecializácia a vlastníctvo (NPC podnikanie koncepčne vyriešené v Economy 16-npc-ekonomika.md, nie duplikovať; integrácia fyzických pracovísk a domácností ešte otvorená): rozvoj osady do veľkomesta bez povinných výrobných odvetví, zapojenie súkromných podnikov, oprávnenia, ekonomický prístav, univerzitné mesto. Samostatne testovať bez Economy; integračné hranice neskôr zosúladiť s aktuálnym kódom.
7. [ ] Hlavné rozhranie a hráčsky tok: jedna radnica/dashboards, jasné dôvody nedostatku, výstavba/obyvatelia/oddelenia, vyhľadávanie, automatika a manuálna voľba; minimum povinných obrazoviek. Vývojárske debug nástroje oddeliť.
8. [ ] **Posledné: logistika.** Centrálny sklad, pracovníci kuriéri, lokálne zásobovanie. Porovnať vylepšenú fyzickú dopravu, hybrid (viditeľní kuriéri + garantovaný simulačný čas a kapacita), a spoločný prístup k zásobám. Rozhodnúť dopad vzdialenosti, kapacitu, stav rezervácií a vplyv cestnej infraštruktúry. Pri zlyhaní bezpečne obnoviť bez straty/duplikácie; nevyžadovať ručné zásahy. Na medzimestský obchod schválená abstraktná simulácia, nie fyzické entity po celej mape.

## Economy koncepčne uzavretý (20. 12. 2026)
Zakladateľ oznámil dokončenie koncepcie Economy; kontrola dokumentov 01–18 potvrdila NPC firmy, holdingy, agregované domácnosti, plán prototypu a imperátorské nástroje. Kód v hlavnom strome repozitára nie je. [Integračné zistenia a rozpory](10-autonomy-city-services-draft.md) – pred integráciou zosúladiť domácnosti, fyzické/abstraktné firmy, rytmus miezd, opravy a oprávnenia; nenavrhovať druhý ekonomický systém.

## Pred finálnym zadaním pre Claude Code
- [ ] Overiť verziu Minecraftu, loader, Java, vývojovú/Test platformu na MacBooku a zvolenú verziu Economy.
- [ ] Audit MineColonies, SlimColonies a Pathfinding Edition. Rozhodnúť addon/fork/samostatné rozšírenie podľa licencií, kompatibility, náročnosti, behaviorálnych testov; nepredpokladať, že sa dajú bez úprav zlúčiť. Žiadne kopírovanie nepovolených aktív.
- [ ] Explicitné MVP vs neskoršie funkcie, reálne akceptačné kritériá, testovacie scenáre (ploty, svah, schody, stavebné prekážky, nedostatok zásob, save/reload, multiplayer neskôr, žiadne duplikácie, benchmark).
- [ ] Budúce integračné rozhrania podľa skutočného stavu Economy a ostatných modulov; zachovať standalone.
- [ ] Ujasniť herný balans, časové jednotky, výkonnostné rozpočty a používateľské nastavenia. Odhady nie sú namerané hodnoty.
- [ ] Vytvoriť finálny implementačný brief a odovzdať Claude Code. Dovtedy vývoj Civilization nezačať.

## Prompt na pokračovanie nového chatu
Pracuj s repozitárom Robko256/mc-mody. Najprv prečítaj docs/00-roadmap.md a docs/civilization/01-design.md, docs/civilization/02-open-decisions.md, docs/civilization/03-research.md. Pokračujeme v brainstormingu Civilization, nie v programovaní. Rozpracuj prvú nezavretú oblasť v poradí. Ponúkni konkrétne herné príklady, možnosti a nezávislé protiargumenty. Logistiku nechaj ako poslednú tému. Po uzavretí rozhodnutí ich ulož do príslušných dokumentov repozitára; nezasahuj do Economy. Nezamieňaj ilustračné hodnoty za schválený balans. Na konci kompletného dizajnu pripravíme zadanie pre Claude Code.
