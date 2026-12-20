# Economy – prvá verzia a technický základ

Stav k 2026-12-20. **Návrh Claude – platí, ak zakladateľ nenamietne.**

## Verzia
- **Minecraft Java 26.1.2 + NeoForge 26.1.2 (stabilná vetva).** NeoForge 26.1 je podľa vývojárov ďalšia stabilná verzia pre módy po 1.21.1; pre 26.4 NeoForge zatiaľ nie je. Pred štartom overiť aktuálne čísla verzií.
- Existujúci Economy kód: v repozitári nie je. Predpoklad: začína sa od nuly; ak niekde existuje, najprv audit a vychádzať z neho.

## Fáza 1 – prvý hrateľný prototyp (singleplayer, jedno mesto)
1. Peniaze: mince ako predmet, účty, centrálna banka (sadzba podľa inflácie, rezervy), hotovosť cez pobočku a bankomat, platobný terminál.
2. Trh v meste: predaj mestu podľa zásob a spotreby, trhovisko (okamžité a limitné objednávky), cenník s grafom.
3. Firmy: zakladanie (typ, forma, register, licencia), účet firmy, mzdy, výsledok za 7 dní.
4. Banka hráča: konfigurátor (bežný účet, sporiaci účet, úver), automat schvaľovania, terminály, bankomaty, pobočky.
5. NPC: domácnosti v 12 skupinách, 1–2 NPC banky, jednoduché NPC firmy, výber banky podielmi.
6. Evidencia: výpis z účtu, výsledok firmy (karty s vysvetlením).

## Fáza 2
Poisťovňa (majetok, zásielky), obchod medzi mestami (zásielky, obchodné domy), burza (akcie, dlhopisy), investičná spoločnosť (5 bežných fondov), holding, úverový register, run na banku.

## Fáza 3
Fondy kvalifikovaných investorov (PE, hedge, infraštruktúra), developer a nehnuteľnosti (po území z Civilization), NPC magnáti, udalosti, noviny, viac mien, karavány a lode, ladenie čísel.

Dôvod poradia: banka a peniaze sú základ, na ktorom stojí všetko ostatné; Fáza 1 musí byť hrateľná sama.
