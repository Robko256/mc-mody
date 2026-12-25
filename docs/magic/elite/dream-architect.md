# REALMS Magic – Elita: Architekt mysle (predtým Architekt snov)
Dátum: 25. 12. 2026. Prepracovaný hlavný koncept a sada schopností **schválené zakladateľom** 25. 12. 2026 („Toto môže byť veľmi silný charakter. Schvaľujem.“). Presný balans, technické pravidlá a finálny vizuál otvorené; nie implementácia.

## Rozhodnutia zakladateľa
- Primárne psychická/telepatická postava pracujúca s mysľami, nie prevažne sny. Inšpirácia všeobecným konceptom mocného telepata (nie kopírovanie konkrétnej postavy, mien, aktív alebo zariadení).
- Žiadne bežné procedurálne sny hráčov pri spánku. Generovanie snov a nočných môr je zamerané na NPC/dátovú simuláciu, nie neustále generovanie fyzických svetov. Toto je interpretácia formulácie zakladateľa.
- Minimálne cca 10 000 zmysluplných možných kombinácií snov/nočných môr, kombinatorický systém. Platné kombinácie overí test.
- Členovia Elity nemusia mať artefakt. U Architekta nie je povinný; pôvodná Lucerna snov vyradená. Schopnosti priamo cez spoločný systém.
- Vlastná rezidencia v spoločnom Astrále, žiadna nová dimenzia pre každú myseľ.

## Revidovaný koncept
Domény: myseľ, vedomie, podvedomie, pamäť, emócie, telepatia a spánok/sny ako sekundárne využitie. Jeho strategická špecializácia je vplyv na myseľ jednotlivca a populácie, bojová špecializácia psychický útok a obrana. Žiadny LLM počas hry. Telepatia zisťuje to, čo konkrétna NPC postava vie alebo verí podľa existujúcich herných záznamov, nie vševedomosť Orákula ani čítanie reálnych myšlienok hráča.

## Schválená koncepčná sada schopností
1. Mentálny zrak: deteguje vedomé bytosti v obmedzenom území; prirodzená odolnosť a ochrana. Zobrazuje psychické stavy, pri NPC relevantné emócie, vedomosti, motivácie a lojalitu len ak sú v dátach (inak neznáme). Pri hráčoch iba autorizované herné stavy; nikdy čítanie reálnej komunikácie, súkromných údajov alebo úmyslov.
2. Telepatia: súkromné posolstvá, prepojenie dobrovoľnej skupiny a mentálna komunikácia cez existujúce herné rozhranie; hromadné posolstvo NPC agregovaným efektom; nastaviteľný dosah, prijatie/odmietnutie medzi hráčmi, ochrana proti spamu.
3. Mentálna invázia: získa prístup do vedomia NPC alebo voči hráčovi otvorí časovo obmedzený PvP mentálny konflikt. Vstup, odpor, účinok, ukončenie; založené na sile, obrane, stave cieľa a pravidlách. Nevyžaduje teleportáciu, vytváranie sveta či neprístupnosť hry; čisté dátové stavy a vizuálny HUD.
4. Pamäť: prezeranie existujúcich spomienok NPC viazaných na skutočné udalosti, potlačenie dostupnosti pamäte, vyvolanie/zintenzívnenie spomienky, implantovanie označenej subjektívnej (aj falošnej) spomienky. Nemení autoritatívnu históriu, súdne/finančné údaje, inventár ani objektívne fakty. Hráčske spomienky nereprezentovať ako súkromné skutočné dáta.
5. Psychická dominancia: priamy časovo obmedzený mentálny príkaz NPC (zastav, opusť oblasť, vzdaj sa, vykonaj bezpečnú podporovanú akciu), mentálne vypnutie krátkej akcie, dočasná poslušnosť podmienená odolnosťou, bojovým stavom a prevenciou ekonomickej/administratívnej manipulácie. Nie preberanie hráčskeho účtu/identity ani použitie oprávnení cieľa, permanentná poslušnosť či úplné telesné posadnutie (doména Zakladateľa). Hráčom len regulované krátke efekty v povolenom PvP, s prebudením/obranou; nemožno vynútiť obchod, zmenu vlastníka, odovzdanie predmetov, chatové správy alebo oprávnenia.
6. Emočná manipulácia: umelo zvýšiť alebo zmierniť strach, hnev, odvahu, dôveru, nádej; emócie menia váhy už existujúceho rozhodovania NPC, nie absolutistický prepis výsledku volieb. Mentálna stopa/latentný impulz môže postupne ovplyvňovať rozhodovanie; obmedzenia trvania, kumulácie a odolnosti. Vznik kolektívneho efektu je agregovaný, bez samostatnej AI simulácie.
7. Psychický boj: mentálny úder, narušenie sústredenia a kanálovania, dočasná paralýza, vnemové zmätenie, pole psychického tlaku, hromadný krátky príkaz/uspatie. Cielené protivníky nie permanentné entity, regulovať dosah, počet, cooldown, imunitu po kontrole, ochranu členov Elity, protiopatrenia a pravidlá PvP. Žiadna zmena času, fyzického priestoru alebo identity.
8. Mentálna obrana: osobný štít, ochrana spojenca/siete, odhalenie mentálnej stopy, vyčistenie vybraných psychických efektov, potlačenie nepriateľského telepatického spojenia. Ochrana len v doméne mysle, nie univerzálne rušenie všetkej Magic.
9. Projekcia vedomia: vzdialená komunikácia pozdĺž povoleného mentálneho spojenia, nie fyzická teleportácia ani permanentné sledovanie cieľovej oblasti. Mentálny duel ako reprezentácia subjektívnych stavov a symbolického prostredia cez jednoduché herné UI/klientské efekty; nebudovať každému fyzický svet. Pre hráča cielený magický efekt nie je bežný prirodzený sen; podmienky a trvania otvorené.
10. Sny: čítanie, úprava, potlačenie nočnej mory, vkladanie posolstva a kolektívne snové motívy NPC. Uspatie a prebudenie v boji sú krátke herné stavy. Zhmotnená nočná mora len ako voliteľný dočasný podporený mob/efekt s limitmi, nie nezávislá armáda; nie je jadro návrhu.

## Procedurálny generátor dátových snov (schválený princíp, pracovné parametre)
- Skladá kompozíciu z modulov: 20 archetypov/motívov, 12 prostredí, 10 dejových konfliktov a 8 záverov/emocionálnych rozuzlení = 19 200 hrubých kombinácií pred filtráciou; postavy, nálada, symboly a detaily pridávajú ďalšie variácie. Čísla sú návrh; kompatibilné kombinácie a unikátnosť validovať a rozšíriť šablóny, kým test preukáže >= 10 000 zmysluplných unikátnych výsledkov vrátane nočných môr.
- Generátor využíva deterministický seed, váhy konkrétneho NPC (osobnosť, skutočné udalosti, vzťahy, povolanie, náboženstvo, spokojnosť a stres ak sú dostupné), pravidlá kompatibility a viacvetvové šablóny. Žiadne LLM, nové svety alebo fyzické entity pre každý sen; text/štruktúra sa vytvorí len keď je potrebná.
- Pozadie: denné dávky v rámci reálneho simulačného času, len relevantní NPC. Bežný sen môže byť krátky dátový záznam (seed, motív, emócia, následok), história s limitom alebo súhrnom; bez permanentných pamäťových záznamov pre každého. Pri veľkej populácii agregácia. Pri vypnutej hre nič nebeží. Prirodzený spánok hráčov nemeníme.
- Architekt môže čítať významné sny, vložiť vlastný motív, vyvolať nočnú moru, potlačiť ju alebo vytvoriť spoločný motív pre skupinu. Sny nie sú spoľahlivá predpoveď, nesmú odhaľovať neexistujúce udalosti alebo tajné fakty Orákula.


## Spoločenské fungovanie
Architektov prehľad podvedomia ukazuje agregované emócie, motivácie, odolnosť, trend a pokrytie/istotu informácie, nie neoverené osobné percentá. Môže vyslať cielenú mentálnu alebo snovú vlnu medzi existujúcu skupinu NPC, poskytnúť ochranu pred psychickými útokmi, zasiahnuť nepriateľskú morálku, vzbudiť záujem o uctievanie. Integrácie len cez Religion/Civilization/Governance API (žiadna duplicitná populácia, viera, politika ani financie). Reakcie NPC sú vážené a časovo obmedzené, s odolnosťou, klesajúcim efektom opakovaní a alternatívnymi príčinami. Nevynucuje výsledky volieb alebo ekonomické prevody. V prípade chýbajúcich modulov iba vlastné magické efekty bez fingovania systémových dát.

## Vlastná rezidencia
Pracovný smer: Palác mysle v spoločnom Astrále (astral.md), mentálne observatórium, archív spomienok a snov, priestory psychických súbojov, súkromná sieň telepatického sústredenia, surrealistické záhrady. Observatórium je voliteľná fyzická reprezentácia/rozhranie; nie povinný predmet či samostatná aktívna dimenzia. Žiadne konkrétne zariadenie z cudzej značky.

## Kompetencie a regulácia
- Prízrak: identita, vonkajšie ilúzie; Architekt: vnútorné psychické stavy, subjektívna pamäť, emócie, sny a telepatia.
- Orákulum: poznanie/predvídanie; Architekt: iba vedomie a znalosť konkrétneho cieľa, vrátane možných omylov.
- Zakladateľ: nadradená autorita a skutočné posadnutie; Architekt nemá jeho úplné prevzatie tela/identity. Supreme výnimka mimo bežnej hierarchie.
- Žiadne permanentné per-tick skenovanie populácie, dátové dávky a indexované lokálne dotazy, obmedzená individuálna história, bezpečné ukončenie efektov pri save/reload/odpojení. Kapacity/trvania/cooldowny merateľné až v prototype. PvP ochrany a ukončenie účinkov bez permanentného vyradenia hráča. Zachovanie inventára, práv a skutočných udalostí.
- Pred implementáciou doladiť presné pravidlá konkrétnych schopností, odpor a balans. Predchádzajúci návrh primárneho boha snov je nahradený schváleným konceptom Architekta mysle.
