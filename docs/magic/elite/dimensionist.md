# REALMS Magic – Elita: Dimenzionista (Boh priestoru a dimenzií)
Dátum: 25. 12. 2026. Hlavný návrh zakladateľ schválil s úpravami nižšie; detailný balans, nové rozšírenia a implementácia otvorené.

## Schválené úpravy a hranice
- Boh priestoru, dimenzií, vzdialenosti a hraníc reality. Portálová sieť je kľúčová herná služba pre výrazné zrýchlenie cestovania, obchodu a logistiky a má význam aj pre jeho uctievanie v Religion.
- **Nevytvára nové dimenzie za behu.** Môže objavovať, navštevovať, registrovať a prepájať viac už existujúcich svetov (vanilla, REALMS aj kompatibilné modové dimenzie). Môže mať územia, základne a prístupové kotvy v rôznych svetoch, nie automatické vlastníctvo celej dimenzie.
- Všetci členovia Elity bývajú v jedinej spoločnej dimenzii Astrál s individuálnymi vizuálne odlišnými rezidenciami. Jeho Medzipriestor je jeho vlastná rezidencia/portálový uzol v Astrále, nie ďalšia generovaná dimenzia. Spoločný Astrál: [astral.md](astral.md). Nekromantovo samostatné Podsvetie ostáva účelovou existujúcou dimenziou.
- Rozšírenie schopností musí ísť nad rámec teleportácie a portálov. Ďalšie mechaniky nižšie sú nový pracovný návrh, nie už schválené jednotlivé schopnosti.
- Využívať inšpirácie z existujúcich modov a kompatibilné overené mody integrovať do modpacku ako voliteľný obsah, nie kopírovať ich aktíva alebo vyžadovať zmenu MC verzie. Portálový systém musí fungovať aj bez nich.

## Zachované dohodnuté jadro
- Teleportácia seba/skupiny, priestorová výmena, krátky skok, priestorový rez, bariéra, kotva proti teleportovaniu, odtláčanie/priťahovanie a dočasné vyhnanstvo. Vyhnanstvo výhradne do existujúcej izolovanej zóny, pod pravidlami PvP a časovým limitom, s bezpečným návratom, nie väzenie duše alebo tvorba dimenzie.
- Portály dočasné a permanentné, jednosmerné/obojsmerné, nastaviteľné destinácie, individuálne oprávnenia, verejné/súkromné, uzamknutie a vypnutie na diaľku. Povolený prenos hráčov, zvierat, predmetov, jednotiek. Možnosť spoplatnenej verejnej siete cez Economy; príjmy v existujúcom účtovníctve, nie duplikácia peňazí. Religion eviduje vieru, využívanie jeho služby môže ovplyvňovať reputáciu a príťažlivosť uctievania (nie nútená konverzia ani nekonečné farmenie viery). Civilization/Maritime logistika využije registrované spojenia iba cez rozhrania a s jednorazovým doručením, kapacitou a prípadným poplatkom.
- Prístup naprieč existujúcimi dimenziami: registrácia destinácie/bezpečného bodu, návrat, prístupové oprávnenia, uzatváranie vlastných trás, vyhostenie neoprávnenej osoby z vlastnej zóny; ochrana vybraných zón pred teleportáciou; odhaľovanie a dočasné narúšanie nechránených portálov. Neprebíja oprávnenia iných členov, dôležité progresové/questové zámky modov ani autoritu Zakladateľa.
- Pozorovacie okná iba s obmedzeným počtom a na dostupné/bezpečne načítané ciele; mimo dosahu zobraziť posledné dostupné údaje alebo nedostupnosť. Bez trvalých chunk ticketov, nerekurzívne renderovanie a žiadne desiatky živých pohľadov.
- Astroláb nekonečna (pracovný vizuálny smer schváleného konceptu): originálny 3D artefakt Signature, rotujúce prstence a levitujúci kryštál; správa sietí, kotiev, dostupných svetov a priestorových schopností. Model, textúry, animácie a presný vizuál schváli zakladateľ pri skutočnom náhľade.

## Nový návrh: moc nad priestorom mimo teleportácie
- Kompresia priestoru: dočasná ohraničená zóna stláčajúca bytosti smerom k stredu a spôsobujúca obmedzené poškodenie; neprestavuje, negeneruje ani neničí chunky.
- Expanzia priestoru: vytlačenie bytostí z ohraničenej zóny, uvoľnenie obkľúčenia, rozptýlenie skupiny. Bez ničenia budov.
- Vektorové pole: zmena smeru pohybu, odklon projektilov a kontrolované nadvihovanie/odtláčanie hráčov či mobov cez obmedzené impulzy; neprepisuje globálnu gravitáciu, čas ani AI.
- Priestorová deformácia: ochranné lokálne pole, ktoré spomalí/odkloní prichádzajúce projektily a prechod bytostí. Nejde o spomalenie času; vyhodnocuje len pohyb v jasne ohraničenej oblasti.
- Priestorová klietka: dočasné pevné hranice na existujúcom bojisku, ktoré blokujú odchod a teleportáciu (okrem schválených protiopatrení); nepremiestňuje dušu. Alternatívou k drahej simulácii fyzických blokov je ohraničené serverové pravidlo s klientským vizuálom.
- Diaľková priestorová manipulácia: uchopenie, premiestňovanie a vrhanie uvoľnených predmetov/bytostí; bez premiestňovania stavieb, vzdialeného načítavania inventárov alebo kopírovania. Vždy jeden autoritatívny predmet/entita.
- Pečať hraníc: dočasná obrana vlastných alebo oprávnene chránených oblastí proti nepriateľským teleportáciám, privolávaniu a vstupu cez cudzie portály; rešpektovať autoritu Zakladateľa a ochranu cudzích území.
Tieto nové rozšírenia vyžadujú potvrdenie; počet efektov, dosah, poškodenie, cooldown, interakcia so zálohou sveta a PvP doladiť. Nevytvárať trvalé entity alebo dynamické dimenzie pre každý efekt.

## Inšpirácie a kandidáti modpacku (overenie verejných stránok 25. 12. 2026)
Aktuálny cieľ: Minecraft 26.1.2 + NeoForge. Dostupná verzia nie je dôkaz kompatibility s REALMS, všetky kandidáty až po licenčnej kontrole, pripnutí závislostí, testoch na kópii sveta, overení progresových zámkov a výkonnostnom teste. Žiadny tu nebol inštalovaný.
- Waystones: https://modrinth.com/mod/waystones/version/26.1.2.19%2Bneoforge-26.1.2 – existuje vydanie pre cieľovú MC/NeoForge. Inšpirácia aktiváciou miest, zdieľaním a pravidlami presunu. Kandidát voliteľnej integrácie, nie druhý paralelný REALMS systém ani automaticky verejná moc každého hráča.
- The Twilight Forest: https://www.curseforge.com/minecraft/mc-mods/the-twilight-forest – stránka uvádza dostupné NeoForge 26.1.2 vydanie 4.9.4068; tematický svet na prieskum, kandidát do modpacku.
- The Bumblezone: https://modrinth.com/mod/the-bumblezone/version/7.19.9%2B26.1.2-neoforge – existuje NeoForge 26.1.2 vydanie, kandidát ďalšej dimenzie; tematickú vhodnosť ešte posúdiť. Nekopírovať chránené aktíva.
- Immersive Portals (NeoForge) https://modrinth.com/project/immersive-portals-neoforge – inšpirácia pre vizuálny priehľad a priestorové prechody, aktuálna stránka uvádza najviac MC 1.21.1; nie potvrdená závislosť 26.1.2.
- Dimensional Doors https://modrinth.com/mod/dimensionaldoors – inšpirácia záhadnými priechodmi a izolovanými priestormi, stránka uvádza najviac MC 1.21.1; nepreberáme dynamické generovanie dimenzií.
- The Aether https://modrinth.com/mod/aether/versions – inšpirácia rozdielnymi svetmi; na kontrolovanej stránke max. 1.21.1, momentálne nepotvrdený pre cieľovú verziu.
