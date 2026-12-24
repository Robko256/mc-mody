# Kontrola Civilization a Governance (24. 12. 2026)

Porovnanie zadaní (docs/civilization/13, 16–26, docs/governance/03–10) a rozhodnutí zakladateľa s tým, čo je v hre. Hralo sa skriptom, ktorý kliká ako hráč (`REVIEW_SCENE=hranie`): obyčajný svet, hra na prežitie, 8 herných dní, oba mody naraz.

## Overené hraním
- Založenie osady rukou, zameranie, plán domu, sklad, stavba domu za 1 deň, bývanie, jedlo, nálada, peniaze osady.
- Založenie štátu cez okno, daň z príjmu, 6 okien štátu. Uloženie, odchod do menu a návrat: stav sedí na euro.
- Výkon v cloude: 2 až 3 ms na tick so sídlom a štátom (rezerva do 50 ms). Bez chýb v logu.
- GameTesty: Civilization 176, Governance 83, Economy 62.

## Opravené v tejto kontrole
- Stavbu blokovala ruda v zemi („miesto je obsadené“). V obyčajnom svete to vyradilo veľa miest; testy bežali len na plochom svete.
- Výbuch (creeper) zničil radnicu aj iné funkčné bloky. Teraz ich výbuch nezničí; budovy osady si opravuje staviteľ ako doteraz.
- Klik na obyvateľa písal len riadok do chatu. Teraz otvorí jeho kartu v knihe osady.
- Záložky tvorivého inventára: čo mod registruje a v záložke chýbalo (napr. Cisárska pečať), sa doplní samo (`TabFill`), stráži to test.

## Nie je chyba, ale hráča zmätie
- Štát prvých 7 dní nevyberie z mesta nič: mesto vypláca mzdy raz za 7 dní, daň príde deň po výplate (pri 20 % asi 84 000 €).
- Nový hráč má 0 €, založenie štátu stojí 1000 €. Okno to povie, ale nepovie, kde peniaze vziať.
- V kopcovitom teréne je veľa miest „príliš strmých“ (dom: 38 zo 120 skúšaných miest, statok 46). Hra nepovie, ktorý blok prekáža.
- Obyvateľ má stav „stavia“, aj keď čaká na materiál.

## Čo chýba alebo je plytké (na rozhodnutie zakladateľa)
1. **Mesto z Economy nie je osada hráča.** Rozhodnutie Q5-A hovorilo, že mesto Economy sa stane osadou; v hre sú to dva oddelené svety (600 obyvateľov mesta nie sú postavy).
2. **Prepojenie Civilization a Governance je tenké**: len počet obyvateľov, nálada a daň zo mzdy. Dva oddelené systémy zákonov (radnica a štát), dve podsvetia, rody a rodiny sa nepoznajú, odvody neberú obyvateľov, štrajk nezastaví dielne, rozpočet štátu (stráže, školy) sa neprejaví v budovách, územie štátu a osady sú nezávislé.
3. **Budovy nerastú na mieste** (schválený princíp MineColonies: úrovne budovy). Dnes sa stavia nová budova.
4. **Prvý dom je drahý**: 327 dreva a 295 kameňa, pozemok 14 × 14.
5. Civilization, čo je len výpočet alebo záznam: vozy kuriérov nevidno, baňa sa nekope, konkurenčné gangy sú zoznam. Z konceptu chýba korupcia správcov, žobráci, učni, kúpele, ubytovňa, knižnica, lešenie.
6. Governance: výber hlavy štátu podľa majetku, zásluh, viery a sily nemá mechaniku; mesto Economy patrí len prvému štátu (ďalšie majú 0 ľudí); vojna je len na mape; voliči NPC sú štatistická vzorka.
7. Výbuchy v osade: budovy opraví staviteľ, ale diery ostanú, kým na ne nepríde rad.

## Neoverené
MacBook Air M4 (FPS, pamäť), viac hráčov, dlhá hra (desiatky dní, stovky obyvateľov ručne), vyváženie cien.

## Nástroje
`REVIEW_SCENE=hranie` (týždeň hry, 20 min), `dane` (9 dní daní na plochom svete), `miesta` (koľko miest v obyčajnom svete prejde kontrolou pozemku, 3 min). Nikdy nepúšťať dve snímania naraz, prepíšu si svet.
