# Economy – poisťovne: návrh 0.1
Stav: **DRAFT – na odsúhlasenie zakladateľom.** Návrh z brainstormingu 20. 12. 2026. Rámec v [01-financne-institucie.md](01-financne-institucie.md) zachovaný. Čísla sú štartovací balans na testovanie, nie schválené hodnoty ani výsledky meraní. Nezačínať programovať.

## 1. Cieľ a hranice
Poisťovňa je podnik, ktorý za poistné preberá cudzie riziko. Zarába, keď je poistné vyššie ako vyplatené škody a náklady, a z investovania poistného, kým ho nevyplatí (float). Hrateľnosť nemá byť len formulár: oceňovanie rizika, obhliadky, likvidácia a odhaľovanie podvodov prebiehajú aj vo svete.
- Economy vlastní poistné zmluvy, poistné, výplaty, rezervy a kapitál.
- **Škodové udalosti dodávajú iné zdroje:** vanilla svet (oheň, výbuch, blesk, lúpež pri nájazde), Civilization (budovy, smrť pracovníka, úroda, zásoby), Maritime (lode), World (nájazdy cudzích civilizácií). Economy musí fungovať aj samostatne len s vanilla udalosťami.
- Poisťovňa nerobí úvery ani správu cudzích investícií (čisté roly).

## 2. Poistná zmluva = dátový záznam
- Zdroj pravdy je záznam v Economy: poistiteľ, poistník, poistený objekt/zásielka, kryté riziká, poistná suma, limit, spoluúčasť, výluky, doba, poistné, história škôd. Rovnaký princíp ako zásielka v roadmape.
- Hráč dostane **listinu (predmet)** ako kópiu s popisom podmienok. Listina nie je zdroj nároku – jej kopírovanie, strata alebo duplikácia nemení zmluvu. Zabraňuje to duplikácii plnenia.
- Poistený objekt je presne vymedzený: budova (identita z Civilization alebo hráčom označená zóna), sklad, zásielka, loď, pracovník, úroda.

## 3. Produkty
**Návrh MVP:**
1. **Majetkové poistenie budov a skladov** – požiar, výbuch, blesk, krádež pri nájazde.
2. **Poistenie zásielky** – strata alebo poškodenie tovaru na obchodnej trase (abstraktná zásielka podľa roadmapy).

**Neskôr:** zodpovednosť (podnik spôsobí škodu inému), prerušenie prevádzky (zatopená baňa, vyhorená dielňa – náhrada ušlého zisku), poistenie pracovníkov (úraz, smrť – plnenie rodine alebo podniku; Civilization), úroda a dobytok, úverové poistenie (pre banku), lodné kasko (Maritime).

## 4. Konfigurátor poistného produktu
Rovnaký princíp ako pri banke: produkt sa skladá z parametrov. Hra **neukazuje odhad dopytu** (dohodnuté v [01](01-financne-institucie.md)); cenu poistného vypočíta z rizika a vysvetlí každý vstup.
- **Kryté riziká:** zaškrtávacie (požiar, výbuch, blesk, krádež…).
- **Poistná suma a limit plnenia.**
- **Spoluúčasť:** percento alebo pevná suma.
- **Výluky:** vojna, úmysel poisteného, neudržiavaný objekt, plavba mimo sezóny…
- **Čakacia doba:** krytie začína až po N herných dňoch (proti poisteniu horiaceho domu).
- **Obdobie poistného:** **najviac 7 herných dní** (dohodnuté), automatická obnova s prepočtom ceny.
- **Platba poistného:** naraz alebo v splátkach (splátky drahšie).
- **Územie a cieľová skupina:** mesto/región, typ objektov.
- **Bonus/malus:** zľava za roky bez škody, prirážka po škodách.
- **Prevencia:** zľava za kamenné stavby, vodnú nádrž, strážcu, hromozvod.

## 5. Ocenenie rizika (upisovanie) – vo svete
Pred uzavretím zmluvy prebehne **obhliadka**. Vykoná ju NPC obhliadač poisťovne alebo hráč s nástrojom „obhliadkový zápisník“ (predmet). Mod analyzuje objekt:
- podiel horľavých blokov (drevo, vlna, slama), zdroje ohňa (láva, ohnisko, pec) a ich vzdialenosť,
- vzdialenosť k vode a hasičským prvkom,
- osvetlenie a riziko spawnu monštier, hradby a stráže v okolí,
- hodnotu majetku podľa blokov a zásob ocenenú cenami z Economy.

Výsledok: rizikové skóre a odporúčaná poistná suma. Hráč vidí konkrétne dôvody („drevená strecha +35 %“, „láva 6 blokov od skladu +20 %“).

**Varianty na výber:**
- A – pevná sadzba podľa typu objektu.
- B – sadzba zo štatistiky regiónu a typu objektu.
- C – B + bloková obhliadka s rizikovými faktormi.

## 6. Cena poistenia
**Poistné = frekvencia škôd × priemerná škoda × (1 + náklady + zisk) ± bonus/malus ± faktory obhliadky.**
- Frekvenciu a výšku škôd hra eviduje ako štatistiku udalostí po regiónoch a typoch objektov (požiare, výbuchy, nájazdy).
- Na začiatku sveta dáta nie sú: poisťovňa začína s predvolenými tabuľkami a postupne viac dôveruje vlastným dátam, ako pribúdajú zmluvy a škody. Hráč sa tak prirodzene naučí, prečo nová poisťovňa nevie presne naceniť.
- **Dohodnuté:** cenu počíta systém sám zo zadaných vstupov a pri každom vstupe vysvetlí, čo znamená. Obdobie najviac 7 herných dní.
- Ilustrácia: sklad 1 000, pravdepodobnosť škody 1 % za 7 dní, priemerná škoda 60 % hodnoty → očakávaná škoda 6, náklady a zisk +40 % → poistné 8,4 za 7 dní.

## 7. Poistná udalosť a likvidácia
1. **Udalosť:** mod zaznamená zničené alebo odcudzené bloky a predmety v poistenom objekte, s časom a príčinou.
2. **Nahlásenie:** automatická notifikácia poistníkovi aj poisťovni; poistník môže doplniť popis.
3. **Obhliadka škody:** NPC likvidátor (alebo hráč, ak vlastní poisťovňu) príde na miesto; menšie škody možno vybaviť bez obhliadky.
4. **Výpočet plnenia:** min(škoda − spoluúčasť; limit). **Podpoistenie:** ak je poistná suma nižšia ako skutočná hodnota, plnenie sa kráti pomerne. Napr. dom za 2 000 poistený na 1 000 → škoda 800 sa vyplatí len do 400. Silný vzdelávací prvok.
5. **Výplata** na účet v banke (Economy). Rýchlosť a férovosť likvidácie zvyšuje dôveru v poisťovňu, zdržiavanie šetrí peniaze, ale klienti odchádzajú.

Ilustračný príklad (spôsob likvidácie si v hre nastavuje poisťovňa): kupec poistí sklad na 3 000, spoluúčasť 5 %. Po 40 dňoch blesk zapáli strechu, zhorí tovar a bloky za 1 200. Plnenie = 1 200 − 60 = 1 140. Likvidátor príde do jedného herného dňa a peniaze sú na účte.

## 8. Podvody a morálny hazard
- Riziko: hráč alebo NPC poistí objekt nad hodnotu a sám ho podpáli. V singleplayeri je to najjednoduchší exploit.
- **Návrh poistiek:** záznam príčiny udalosti (kto zapálil, kto spôsobil výbuch) – úmysel poisteného je výluka; poistná suma nesmie výrazne prekročiť ocenenú hodnotu; čakacia doba; opakované škody zvyšujú cenu alebo vedú k výpovedi.
- **Vyšetrovanie vo svete (návrh):** pri podozrivej škode likvidátor nájde stopy (zápisy príčiny, časová súvislosť s uzavretím zmluvy, poistenie tesne pred škodou). Hráč-poisťovateľ rozhodne: vyplatiť, zamietnuť alebo nahlásiť (súd neskôr Governance).
- Zamietnutie oprávnenej škody znižuje povesť poisťovne.

## 9. Rezervy, kapitál a krach
- **Rezervy:** nezaslúžené poistné (zaplatené vopred za budúce obdobie) a rezerva na nahlásené, zatiaľ nevyplatené škody.
- **Kapitál:** vankúš na neočakávané škody. **Dohodnuté:** limity, rezervy, kapitál a pravidlá likvidácie si nastavuje každá poisťovňa sama; hra nevynucuje správne hodnoty, zlé nastavenie má trhové následky (strata, krach, odchod klientov).
- **Float:** časť rezerv môže investovať, napríklad cez vlastnú investičnú spoločnosť v holdingu. Ak investuje rizikovo a príde katastrofa, nemá z čoho platiť.
- **Krach:** keď kapitál nestačí, plnenia sa krátia, zmluvy zanikajú a klesá dôvera v celé odvetvie (prepojenie s nákazou pri bankách).

## 10. Zaistenie a katastrofy
- Riziká v jednom meste sú korelované: veľký požiar alebo nájazd zasiahne veľa zmlúv naraz.
- **Návrh:** limit kumulácie na mesto (koľko najviac môžeš mať poistené v jednom meste).
- **Zaistenie:** kvótové (odstúpiš napr. 40 % rizika aj poistného) alebo nadmerok (nad 5 000 platí zaisťovateľ). Na trhu je NPC zaisťovňa s vlastnou cenou; neskôr môže zaisťovňu založiť aj hráč.
- **Syndikát (alternatívna forma, neskôr):** viac upisovateľov (hráčov a NPC) si rozdelí jedno veľké riziko, napríklad loď. Historická predloha: Lloyd's v londýnskej kaviarni. Vhodné pre Maritime.

## 11. Dopyt NPC a konkurencia
- Poisťujú sa najmä podniky s cenným majetkom, v rizikových polohách a opatrní klienti. Bohatší viac, chudobní menej.
- **Dopyt rastie po katastrofách a v pokojných obdobiach klesá** (ľudia preceňujú to, čo nedávno videli – behaviorálny efekt, vysvetliteľný hráčovi).
- **Nepriaznivý výber:** keď poisťovňa nacení riziko príliš lacno a nerozlišuje, pritiahne najrizikovejších klientov a prerába. Poisťovňa s lepším oceňovaním (variant C) si berie dobré riziká. Prirodzená konkurenčná mechanika.
- **Distribúcia:** pobočka, NPC maklér za províziu, predaj cez banku v holdingu. Návrh: banka môže pri úvere vyžadovať poistenie zábezpeky.

## 12. Rozhranie a zobrazenie
- Kancelária poisťovne s pultom (budova, neskôr napojenie na Civilization).
- Listina zmluvy v inventári s popisom podmienok.
- Obhliadkový zápisník pri obhliadke objektu (zvýraznenie rizikových blokov).
- Oznámenie pri škode na poistenom objekte a pri likvidácii.
- Prehľad poisťovne: zmluvy, poistné, škody, rezervy, kapitál, kumulácia po mestách.

## 13. Návrh postupu
- **MVP:** majetkové poistenie (požiar, výbuch, blesk, krádež pri nájazde), konfigurátor, obhliadka variant B alebo jednoduchý C, štatistika udalostí, automatická likvidácia so záznamom príčiny, rezerva a kapitál, jeden NPC konkurent. Bez zaistenia.
- **Fáza 2:** poistenie zásielok, zaistenie, NPC makléri, bonus/malus, vyšetrovanie podvodov.
- **Fáza 3:** zodpovednosť, prerušenie prevádzky, poistenie pracovníkov (s Civilization), syndikát a lode (s Maritime).

## 14. Otvorené otázky
1. Variant ocenenia rizika (A / B / C) pre prvý prototyp.
2. Môžu sa poisťovať aj hráčove súkromné stavby u NPC poisťovne v singleplayeri (riziko exploitu), alebo len podniky?
3. Zrušené ako povinné pravidlo – nastavuje hráč (dohodnuté). Otvorené ostáva, či hra zobrazí varovanie pri riskantnom nastavení.
4. Definícia herného dňa (obdobie poistného najviac 7 herných dní je dohodnuté); žiadne škody ani plnenia pri vypnutej hre.
5. Kto smie vyšetrovať a rozhodovať o podozrivej škode, kým neexistuje Governance.
6. Ktoré udalosti z vanilla sveta sa počítajú ako poistiteľné (napr. explózia creepera vs. výbuch TNT od hráča).
