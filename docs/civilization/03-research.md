# MineColonies – výskumné poznámky
Záznam výskumu z brainstormingu 20. 12. 2026. Internetové zdroje sú dôkazom konkrétnych hlásení, nie reprezentatívny prieskum všetkých hráčov. Historicky opravené chyby sa nesmú automaticky označovať za aktuálne. Konkrétna Minecraft verzia zatiaľ nezvolená.

## Existujúce kandidáty
- [MineColonies](https://github.com/ldtteam/minecolonies) – zdrojový kód dostupný pod GPL-3.0; [samostatná licencia aktív](https://github.com/ldtteam/minecolonies/blob/version/main/src/main/resources/assets/minecolonies/LICENSE) uvádza All Rights Reserved. Overiť presné licencie konkrétnych častí/verzie a podmienky pri distribúcii; preferovať používanie chránených aktív cez originálny nainštalovaný mod alebo vlastné/licencované aktíva.
- [SlimColonies](https://github.com/haggbart/SlimColonies), [CurseForge](https://www.curseforge.com/minecraft/mc-mods/slimcolonies) – GPL-3.0; v overenom zozname 1.20.1 Forge (release 17.4.1, marec 2026). Zjednodušuje mikromanažment, kuriérske limity, postup a recepty, prioritu rúd; odstraňuje niektoré herné systémy (spokojnosť, nájazdy, choroby). Nie automaticky vhodné: zachováme progres a sociálny život; overiť verziu a správanie.
- [Pathfinding Edition](https://www.curseforge.com/minecraft/mc-mods/pathfinding-edition-for-minecolonies) – GPL-3.0, verzie 1.20.1 Forge a 1.21.1 NeoForge; v overenej ponuke release pre 1.21.1 z novembra 2026. Upravuje správanie pracovníkov, kuriérov, navigáciu, jedenie. Autor odporúča konkrétne kompatibilné verzie; testovať. Netvrdiť, že to vyriešilo všetky chyby. Kompatibilita so SlimColonies neoverená.
- [Millénaire](https://millenaire.wiki.gg/wiki/Mill%C3%A9naire_Wiki/about) – inšpirácia pre živé dediny, kultúry, rodiny a rast; [reputácia](https://millenaire.wiki.gg/wiki/Reputation). Nejde o potvrdenú aktuálnu integráciu.

## Komunitné problémy/nápady
| Zdroj | Zistenie alebo návrh |
|---|---|
| [#6542](https://github.com/ldtteam/minecolonies/issues/6542) | Historické zasekávanie obyvateľov na koľajniciach. |
| [#10003](https://github.com/ldtteam/minecolonies/issues/10003), [#10249](https://github.com/ldtteam/minecolonies/issues/10249) | Staviteľ sa uväznil pri svojej stavbe alebo sa nevedel dostať von. |
| [#10972](https://github.com/ldtteam/minecolonies/issues/10972) | Hlásenia sekania; kolízie podozrivé, nie preukázaná jediná príčina. |
| [Dokumentácia Requests](https://minecolonies.com/wiki/systems/request/), [diskusia o kuriéroch](https://www.reddit.com/r/Minecolonies/comments/zyoh7j) | Zložitý systém požiadaviek a nejasné načasovanie doručovania. |
| [Feature #881](https://github.com/ldtteam/minecolonies-features/issues/881), [#538](https://github.com/ldtteam/minecolonies-features/issues/538) | Efektívnejší logistický systém, menej kuriérskych huts; skúsenosť veľkej kolónie 300+ obyvateľov. |
| [Feature #950](https://github.com/ldtteam/minecolonies-features/issues/950), [historické #1140](https://github.com/ldtteam/minecolonies/issues/1140) | Viacerí pracovníci/stavitelia v jednom pracovisku/projekte. Vývojári historicky spomínali CPU a komplikácie. |
| [Feature #810](https://github.com/ldtteam/minecolonies-features/issues/810) | Registrácia hráčom postavenej funkčnej budovy podľa vybavenia. |
| [Feature #948](https://github.com/ldtteam/minecolonies-features/issues/948) | Prieskum a samostatné rozširovanie hraníc mesta. |
| [Feature #508](https://github.com/ldtteam/minecolonies-features/issues/508) | Zobrazovanie rozpracovaných plánov. |
| [#788](https://github.com/ldtteam/minecolonies/issues/788) | Historická žiadosť o premiestnenie a zmenu štýlu budovy. |
| [Diskusia #10032](https://github.com/ldtteam/minecolonies/discussions/10032) | V r. 2024 spomínané krajiny/viacero kolónií; aktuálny stav overiť. |
| [Feature #976](https://github.com/ldtteam/minecolonies-features/issues/976), [diskusia marec 2026](https://www.reddit.com/r/Minecolonies/comments/1ridpjg/if_you_were_to_remove_one_feature_from/) | Nezrozumiteľná strava/menu a podmienky pestovania; zjednodušiť bez odstránenia hladu. |
| [Komunitný wishlist január 2026](https://www.reddit.com/r/Minecolonies/comments/1q6dq6f/minecolonies_wishlist/) | Živší voľný čas, špecializácie miest, cudzie osady, doprava. |
| [#4855](https://github.com/ldtteam/minecolonies/issues/4855), [Feature #234](https://github.com/ldtteam/minecolonies-features/issues/234) | Výrobné kvóty a rozdiel medzi udržiavaním zásob / blokovanou rezervou. |

## Pôvodných 51 funkčných typov – mapa na nový dizajn
Zdroj: [oficiálny index v navigácii Wiki](https://minecolonies.com/wiki/buildings/townhall/). Zoznam dokumentácie nemusí presne zodpovedať starším verziám. Pôvodné názvy iba na identifikáciu mechaník. Poradie čísel je z brainstormingu.

| Č. | Pôvodný typ | Nový smer |
|---:|---|---|
| 1 | Town Hall | Radnica/palác/magistrát |
| 2 | Residence | Nové bývanie podľa reálnej kapacity |
| 3 | Tavern | Sociálny život, nábor; ubytovanie nie hlavný účel |
| 4 | Warehouse | Centrálny sklad |
| 5 | Courier's Hut | Zlúčiť so skladom |
| 6 | Builder's Hut | Staviteľský úrad s čatami |
| 7 | Farmer's Hut | Statok |
| 8 | Plantation | Statok, oddelenie plodín |
| 9 | Chicken Farmer's Hut | Statok, chov sliepok |
| 10 | Cowhand's Hut | Statok, chov kráv |
| 11 | Shepherd's Hut | Statok, chov oviec |
| 12 | Swineherd's Hut | Statok, chov prasiat |
| 13 | Rabbit Hutch | Statok, chov králikov |
| 14 | Apiary | Statok, včelárstvo |
| 15 | Fisher's Hut | Rybárstvo, voliteľne pri vode |
| 16 | Flowershop | Samostatnú budovu odstrániť; kvety voliteľný výstup |
| 17 | Composter's Hut | Integrované kompostovanie na statku |
| 18 | Bakery | Gastronomický komplex; voliteľne samostatné remeslo |
| 19 | Chef's Kitchen | Gastronomický komplex |
| 20 | Dining Hall | Gastronomický komplex, zlúčiť s kuchyňou |
| 21 | Mine | Špecializovaný ťažobný podnik |
| 22 | Quarry | Ťažobný podnik, lom |
| 23 | Nether Mine | Otvorená neskoršia špecializácia |
| 24 | Forester's Hut | Vymedzený hospodársky les a obnova |
| 25 | Sifter's Hut | Zrušiť ako samostatný typ; neobchádzať limity rúd |
| 26 | Blacksmith's Hut | Remeselnícky komplex |
| 27 | Brick Yard | Remeselnícky komplex |
| 28 | Concrete Mixer's Hut | Remeselnícky komplex; spojiť s drvičkou |
| 29 | Crusher's Hut | Remeselnícky komplex; spojiť s betónom |
| 30 | Dyer's Hut | Remeselnícky komplex |
| 31 | Fletcher's Hut | Remeselnícky komplex |
| 32 | Glassblower's Hut | Remeselnícky komplex |
| 33 | Mechanic's Hut | Remeselnícky komplex |
| 34 | Sawmill | Lesnícky alebo remeselnícky podnik |
| 35 | Smeltery | Remeselnícky komplex |
| 36 | Stonemason's Hut | Remeselnícky komplex |
| 37 | School | Škôlka + škola |
| 38 | Library | Univerzitný kampus |
| 39 | University | Prepracovaný univerzitný kampus |
| 40 | Hospital | Zachovať, detaily otvorené |
| 41 | Graveyard | Cirkevný komplex / krypta / pamätník |
| 42 | Mystical Site | Prepracovať v rámci kampusu/mystického priestoru, neskôr Religion/Magic; nie povinný bonus |
| 43 | Alchemist Laboratory | Univerzitný kampus |
| 44 | Enchanter's Tower | Univerzitný kampus |
| 45 | Guard Tower | Nepovinná fyzická obranná infraštruktúra; nie mechanika hraníc |
| 46 | Barracks | Zlúčené kasárne |
| 47 | Barracks Tower | Zrušiť samostatný hut, funkcia kasární |
| 48 | Gatehouse | Brána v rámci hradieb/infraštruktúry |
| 49 | Combat Academy | Odborná časť univerzitného kampusu, voliteľná |
| 50 | Archery | Ako odborná akadémia v kampuse |
| 51 | Stable | Pre jazdecké NPC pri kasárňach; civilné varianty otvorené |

Doplnenia: prístav a lodenica, tržnica, geológia, geodézia, samospráva, palác, cechy a vzdelávanie. Banka/burza cez Economy; kostol fyzický priestor, plná viera cez Religion. Detailné hranice neskôr.

## Užitočná dokumentácia pôvodného systému
- [Residence](https://minecolonies.com/wiki/buildings/residence/) – aktuálna wiki opisuje 1 miesto za úroveň obytného domu.
- [Builder](https://minecolonies.com/wiki/buildings/builder/) – adaptability zrýchľuje kladenie blokov, athletics ich rozbíjanie.
- [School](https://minecolonies.com/wiki/buildings/school/), [Library](https://minecolonies.com/wiki/buildings/library/), [University](https://minecolonies.com/wiki/buildings/university/) – existujúce vzdelávanie a výskum.
- [Mine](https://minecolonies.com/wiki/buildings/miner/), [Quarry](https://minecolonies.com/wiki/buildings/quarry/), [Nether Mine](https://minecolonies.com/wiki/buildings/netherworker/), [Sifter](https://minecolonies.com/wiki/buildings/sifter/) – bane, lom, simulované expedície a možnosť rúd zo štrku v pôvodnom systéme.
- [Forester](https://minecolonies.com/wiki/buildings/lumberjack/) – pôvodný mod už umožňuje nastavovať oblasť výrubu.
- [Dining Hall](https://minecolonies.com/wiki/buildings/cook/), [Chef's Kitchen](https://minecolonies.com/wiki/buildings/kitchen/), [Plantation](https://minecolonies.com/wiki/buildings/plantation/) – pôvodné oddelené kuchyne, pestovanie.
- [Mystical Site](https://minecolonies.com/wiki/buildings/mysticalsite/) – pasívny bonus spokojnosti a oživovania v pôvodnom mode; nie nový návrh.
- [Colony Border](https://minecolonies.com/wiki/systems/border/) – rozširovanie územia cez huts; cieľ zmeniť.
