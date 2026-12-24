# 47 – Opravy z hrania skriptom (24. 12.)

Zadanie zakladateľa: dve hodiny mody hrať, opravovať a znova skúšať. Hralo sa skriptom v obyčajnom svete: Economy ako nový hráč (`REVIEW_SCENE=kontrola`, `cesta`), osada a štát týždeň hry (`REVIEW_SCENE=hranie`, modul civilization).

## Čo sa našlo a opravilo
**Economy**
- Pekáreň sa vypredala a zákazníci odchádzali, hra mlčala. Teraz hlási prázdny pult, málo tovaru a firmu v mínuse: červený lístok na obrazovke a riadok pri firme v hlavnom menu (`HubService.alerts`).
- Slová: „imanie“ je „vklad do firmy“, „Private equity fond“ je „Fond na kúpu firiem“, „Hedge fond“ je „Špekulačný fond“.

**Civilization**
- Radnica položená na pozemku Centrálnej banky zmizla, ale osada ostala založená bez radnice a nič ďalšie nefungovalo. Miesto sa teraz odmietne vopred a zrušené položenie založenie vráti (`CivilizationService.townHallRefused`).
- Stavba statku stála šesť dní na poslednom kroku, lebo chýbala pšenica, a hra v noci a ráno tvrdila „Osada je v poriadku“. Stavba teraz hlási chýbajúci materiál aj v noci a prehľad povie, čo a koľko chýba.
- Prehľad osady radí aj vtedy, keď nič nie je pokazené, ale osada stojí: chýba posteľ pre nových ľudí, ľudia sú bez práce a niet pracoviska, stavbe niečo zavadzia.
- Čísla v sklade nad 99 sa prekrývali so susedným políčkom.
- Hláška „Toto pracovisko taký pozemok nemá“ sa nezmestila a nepovedala dôvod. Pri nedostavanej stavbe teraz znie „Stavba ešte nie je hotová“.
- Na schody v osade sa dá sadnúť prázdnou rukou (`world/Seats`).

**Economy, druhé kolo**
- Výstraha firmy sa s dlhším menom nezmestila. Je na dva riadky: meno firmy a čo s tým urobiť.
- Nadpis čísla v Cisárskej pečati sa pri dlhom mene firmy skracoval.

**Governance**
- Test urny občas padol v CI, lebo miesto práve pokrýval štát iného testu. Test teraz počká.

**Testy**
- Dva testy výkonu osady merali priemer a na vyťaženom stroji ich zhodila jedna pauza. Merajú stredný deň, hranica 50 ms ostáva.

## Predpoklady (rozhodol Claude, zakladateľ môže zmeniť)
- Seno v stavbách je zadarmo, čata si ho nakosí. Dôvod: prvý statok potreboval asi 135 kusov pšenice, ktorú má sám dopestovať.
- Sadnúť sa dá na každý spodný schod na území sídla, nie mimo neho.
- Výstraha firmy sa ukáže len jedna naraz, najprv dlh, potom prázdny pult, potom málo tovaru.

## Otvorené
- Pri štarte hry je v zázname asi 26 700 varovaní „Missing model for variant“ pre nepoužité čísla častí veľkých blokov (`biz_*`, `part`). V hre ich nevidno, predlžujú načítanie.
- Scéna `cesta` hru neukončila a čakala na časový limit; opravené (`finish()`).
- Číslo vpravo hore v oknách štátu je raz účet hráča, raz pokladnica štátu, bez popisu.
- Nový hráč nemá na vklad štátu (1 000 €), hra to povie, ale nenavedie, kde zarobiť.
- Dom zamerania Obchodné potrebuje vlnu, železo, uhlie a pšenicu, ktoré štartovné zásoby nemajú.
- Ručné hranie, viac hráčov a Mac nie sú overené.
