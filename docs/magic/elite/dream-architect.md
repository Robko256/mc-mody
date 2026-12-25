# REALMS Magic – Elita: Architekt snov (Boh snov a podvedomia)
Dátum: 25. 12. 2026. Pracovný prepracovaný dizajn; detaily schopností nie sú schválené ani implementované.

## Rozhodnutia zakladateľa (25. 12.)
- Žiadne bežné procedurálne sny hráčov pri spánku. Generovanie snov a nočných môr je zamerané na NPC a dátovú simuláciu, nie neustále generovanie fyzických svetov. Toto je interpretácia formulácie zakladateľa; bežné hráčske spanie ostáva vanilla/REALMS.
- Najmenej približne **10 000 odlišných možných kombinácií** snov/nočných môr, kombinatorický systém namiesto niekoľkých predpripravených snov. Legálne kombinácie overiť testom, nie odhadom z počtu parametrov.
- Architekt potrebuje širšiu moc nad spánkom, snami, podvedomím a psychikou, nielen izolované snové scenáre.
- Členovia Elity nemusia mať artefakt. U Architekta snov nenavrhujeme povinný artefakt; pôvodná Lucerna snov vyradená z hlavného návrhu. Schopnosti dostupné priamo hráčovi cez spoločný systém schopností.

## Návrh: procedurálny generátor dátových snov
- Skladá kompozíciu z modulov: 20 archetypov/motívov, 12 prostredí, 10 dejových konfliktov a 8 záverov/emocionálnych rozuzlení = 19 200 hrubých kombinácií pred filtráciou; postavy, nálada, symboly a detaily pridávajú ďalšie variácie. Čísla sú návrh; kompatibilné kombinácie a unikátnosť validovať a rozšíriť šablóny, kým test preukáže >= 10 000 zmysluplných unikátnych výsledkov vrátane nočných môr.
- Generátor využíva deterministický seed, váhy konkrétneho NPC (osobnosť, skutočné udalosti, vzťahy, povolanie, náboženstvo, spokojnosť a stres ak sú dostupné), pravidlá kompatibility a viacvetvové šablóny. Žiadne LLM, nové svety alebo fyzické entity pre každý sen; text/štruktúra sa vytvorí len keď je potrebná.
- Pozadie: denné dávky v rámci reálneho simulačného času, len relevantní NPC. Bežný sen môže byť krátky dátový záznam (seed, motív, emócia, následok), história s limitom alebo súhrnom; bez permanentných pamäťových záznamov pre každého. Pri veľkej populácii agregácia. Pri vypnutej hre nič nebeží. Prirodzený spánok hráčov nemeníme.
- Architekt môže čítať významné sny, vložiť vlastný motív, vyvolať nočnú moru, potlačiť ju alebo vytvoriť spoločný motív pre skupinu. Sny nie sú spoľahlivá predpoveď, nesmú odhaľovať neexistujúce udalosti alebo tajné fakty Orákula.

## Návrh: schopnosti nad rámec snov
- Spánok: uspatie jedného cieľa/skupiny, prebudenie, ochrana spánku, pokoj a regenerácia, krátka paralýza, zóna uspania (omeškaná, s limitom cieľov, odolnosťou a ochranou po prebudení). Nepôsobí na neprípustné typy alebo vlastníka autority bez pravidiel. Hráčske PvP bez trvalého vyradenia.
- Podvedomie: cielené snové posolstvo, čítanie dominantných motívov a emocionálnych tendencií NPC (iba skutočné simulačné dáta), zasadenie obmedzenej myšlienky/impulzu, potlačenie alebo posilnenie strachu, pokoj či odvaha, inšpirácia. Účinok na váhy správania, nie okamžité prepísanie identity, vôle alebo výsledku volieb.
- Kolektívny sen: štvrť/mesto/skupina dostane spoločný motív cez dávkový efekt; náboženské zjavenia cez Religion, morálka a spokojnosť cez Civilization/Governance rozhrania. Viac opakovaní má klesajúci efekt a odolnosť; žiadne nové paralelné systémy viery či politiky.
- Nočná mora v bdelom stave: krátke psychické oslabenie, dezorientácia, narušenie sústredenia na vlastné zložité schopnosti, strach a obmedzenie pohybu; klientsky ohraničený vizuál, nie generovanie hráčskeho sna. Odolnosť a protiopatrenia, nenahrádza ilúzie Prízraka.
- Zhmmotnené nočné mory: dočasný Manifest/Nightmare Echo podľa motívu, limitovaná fyzická bytosť/známy modelový archetyp, žiadny loot/XP farm, spoločný serverový kapacitný limit a okamžité upratanie po trvaní alebo zániku vlastníka. Nezakladá armádu ako Nekromant.
- Snové puto: dobrovoľné spojenie spojencov na zdieľanie posolstiev, pokojný spánok a obranný účinok voči strachu; nie neobmedzená telepatická kontrola ani získavanie skrytých informácií.
- Snový útlm/zajatie: ak sa použije na hráča, len krátky umelo vyvolaný bojový efekt pri splnení PvP pravidiel, s prebudením/únikom. Žiadne automatické hráčske sny pri spaní, žiadny povinný fyzický svet pre tento efekt. NPC sny zostávajú abstraktné; možnosť cieleného vizualizovaného vstupu Architekta do obmedzenej preddefinovanej Astrálnej zóny je otvorená, nie povinnosť generovať každú kombináciu fyzicky.
- Architekt má vlastnú rezidenciu Palác snov v spoločnom Astrále (astral.md), surrealistické záhrady, archív motívov a pracovný priestor. Žiadna samostatná dimenzia na každý sen, žiadna trvalá simulácia v rezidencii mimo prítomnosti hráčov.
- Prízrak klame zmysly/identitu, Orákulum spracúva poznanie/predvídanie, Dimenzionista priestor, Nekromant duše, Zakladateľ autoritu. Architekt mení pocity, spánok a podvedomé impulzy; nie úplné posadnutie alebo hromadná absolútna poslušnosť.

## Otvorené
Schváliť nové schopnosti, prístupové pravidlá, trvanie, ceny/cooldowny, obrany, dávkovací interval, maximálnu históriu, interakcie s existujúcimi NPC dátami a multiplayer. Výkon preukázať testovaním. Nezačínať implementáciu len z tohto návrhu.
