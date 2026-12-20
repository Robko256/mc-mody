# REALMS – vizuálne schvaľovanie vývoja mimo hry
20. 12. 2026

## Požiadavka zakladateľa (schválené)
Zakladateľ nechce spúšťať Minecraft a ručne testovať každý predmet, model ani jednotlivú mechaniku. Potrebuje výstupy vidieť, rozumieť ich fungovaniu a na základe nich zadávať úpravy. Vývojár zabezpečuje automatizované testy; zakladateľ hrá až ucelené hrateľné míľniky, prípadne krátky integračný test tam, kde vizuálny náhľad nestačí. Platí pre všetky moduly.

## Navrhovaná realizácia – REALMS Review Studio (overiť v cloude)
Jeden automaticky generovaný, prehľadný review balík ku každému míľniku; ideálne samostatný offline HTML súbor otvoriteľný v Safari bez nainštalovaných nástrojov, prípadne ZIP so statickými aktívami a README. Uložiť ako súkromný artefakt GitHub Actions/odkaz z PR. Nevyžadovať verejné publikovanie súkromného projektu, platený hosting, API kľúč ani lokálny vývojový server.

- **Katalóg aktív:** reálne exportované modely a textúry, ikony/inventár, minimálne viac uhlov, ideálne otáčateľný model, mierka a rozmery, názov, účel a spôsob získania. Použiť skutočné súbory buildu, nie iba konceptuálne ilustrácie.
- **GUI:** snímky reálnych obrazoviek, ak sa dá cloudovo spustiť klient; inak jasne označený náhľad zo skutočných textúr, layoutu a testovacích dát. Pridať interaktívny click-through tam, kde má hodnotu. Nezamieňať náhľad za screenshot z hry.
- **Mechaniky:** zrozumiteľné hráčske scenáre krok za krokom (čo hráč urobí, čo nastane, prečo, čo sa stane pri chybe), reálne výsledky testov/exportované fixture údaje, pred/po a konfigurovateľné parametre. Ak je simulácia len mock, označiť ju. Žiadne druhé nezávislé ekonomické jadro v JS; preferovať reálne výstupy z testov doménovej logiky.
- **Zmeny a schvaľovanie:** verzia/commit, pridané a zmenené položky, viditeľné ID každého prvku pre spätnú väzbu (napr. 'ATM-01 – zväčši displej'), stručný changelog a výsledky automatických testov. Každý dokončený míľnik má review artefakt a samostatný JAR.
- **Praktický tok:** najprv vizuál a mechanika → pripomienky zakladateľa → úprava → automatizované testy → schválený skupinový herný build. Pri väčšej zmene najprv náhľad, aby sa neimplementoval zlý dizajn.

Existujúci Python preview renderer možno využiť ako základ; webový 3D náhľad aj skutočné cloudové Minecraft screenshoty treba overiť. GameTests, JUnit a CI zostávajú povinné. Review Studio nie je herný klient; nepreukazuje skutočné FPS, pathfinding, animácie, multiplayer, presný rendering ani integráciu celého sveta. Tie sa neskôr overujú v klientovi na MacBooku pri hrateľnom míľniku.

Inkrementálna implementácia: najprv jednoduchá galéria reálnych aktív, testov a popisov pre Economy míľnik 1; interakcie, scénare, renderovanie a ďalšie sekcie rozširovať až s novými mechanikami. Neodkladať hrateľný prototyp kvôli veľkému samostatnému webovému projektu.

## Spresnenie rozsahu – 20. 12. 2026
Zakladateľ preferuje jednoduché vizuálne artefakty, nie vývoj samostatnej aplikácie Review Studio. Nahraď vyššie uvedený pracovný návrh najjednoduchším dostupným mechanizmom: Claude Artifacts / interaktívne HTML náhľady, prípadne súbory a obrázky priložené k výstupu session alebo GitHub Actions artefaktu. Zoskupuj súvisiace výstupy podľa míľnika. Použi už existujúci renderer; nevytváraj webovú platformu, dashboard, hosting, nové repo, autentifikáciu ani druhý herný engine. Ak platforma nepodporuje priamy vizuálny artifact, dodaj prenosný HTML/PNG súbor. Vývoj ekonomiky má prioritu; vizuálna revízia je forma odovzdávania, nie samostatný vývojový projekt.
