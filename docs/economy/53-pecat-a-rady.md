# 53 – Cisárska pečať a rady pre podnik (25. 12. 2026)

## Dohodnuté (Šimon)
- Pečať bola chaotická. Zvolil podobu **A + C**: otvorí sa na zisku firmy a radách, klik na číslo otvorí posuvník.
- Hra má radiť, ako byť stále v zisku, poraziť konkurenciu a rozširovať sa.
- Vzhľad „Čistá tma“ platí pre všetky okná.

## Ako to funguje
- **Radca** (`commerce/Advisor`) číta skutočné čísla firmy: zákazníkov, ktorí odišli od prázdneho pultu, kvalitu, meno, reklamu, mzdy, zostatok a najsilnejšieho súpera v odbore. Odhad zisku ráta podľa `Appeal.weight`, teda rovnako, ako si domácnosti vyberajú obchod. Najviac 6 rád: naliehavé prvé, ostatné podľa odhadu zisku.
- **Neradí len zlacniť.** Kto pýta viac, ako kvalita unesie, dostane radu zlepšiť tovar. Zdražiť radí len po hranicu, pri ktorej neklesne meno (kvalita − 40 percentuálnych bodov nad bežnú cenu).
- **Štyri kroky:** byť v zisku (3 dni po sebe) → mať rezervu (7 dní zisku a mzdy na 7 dní) → poraziť súperov (meno a kvalita o 5 bodov nad priemerom) → rozšíriť sa.
- **Biele tlačidlo** radu vykoná (doplnenie tovaru, cena, suroviny, výbava, reklama), inak otvorí správne okno. Server radu pred vykonaním zráta znova (`world/AdviceService`).
- Rady sú **v pečati aj v hlavnom menu** (kláves B, záložka Rady), kreslí ich jeden panel `client/DeskPanel`. Sprievodca má krok „Buď tri dni v zisku“.
- **Pečať** (`client/SealScreen`) má tri stĺpce: kam idem, čo tam je, čo s tým. Jedna vec (tovar, firma, banka) je jeden riadok, jej čísla sú až v detaile. Posuvník ide do dvojnásobku dneška, presné číslo sa dá napísať bez stropu. „Čo sa stane“ má pri vlastnej cene a mene spočítaný zisk a kupujúcich, inde jednu vetu.
- Zmena platí raz, niekoľko dní, natrvalo alebo sa k cieľu posúva postupne.

## Predpoklady
- Z pôvodného okna zmizla voľba cesty (rovno, kolísať, skokom) a šance: postupná zmena kolíše, je istá a noviny jej dajú dôvod. Server ostatné možnosti stále vie.
- Odhad zisku je na ďalší deň pri rovnakom záujme mesta; hra ho nesľubuje.
- Firmy bez predajne (banka, poisťovňa) majú len rady k peniazom, mzdám a strate.

Snímky: `REVIEW_SCENE=pecat tools/review/capture.sh economy sk_sk` (asi 1,5 min).
