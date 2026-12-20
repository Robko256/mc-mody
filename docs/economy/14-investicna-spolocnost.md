# Economy – investičná spoločnosť a fondy (rozhodnutia)

Stav k 2026-12-20. Platí: licencia (s.r.o. alebo a.s.), majetok klientov oddelený od firmy, burza ako činnosť (len a.s.), sprostredkovanie obchodov, slepé párovanie, verejný cenník ([07](07-burza.md), [08](08-regulacia.md), [09](09-firmy.md)). 

## Dohodnuté
1. **Typy fondov:** hra ponúka katalóg typov s popisom a vysvetlením; **zakladateľ schváli, ktoré typy budú v hre** (návrh katalógu nižšie). Ktoré fondy spoločnosť otvorí, je na nej. Indexové fondy môžu byť bežné alebo obchodované na burze (voľba spoločnosti).
2. **Model:** fondy → stratégie (spoločnosť ich skladá z vlastných fondov: konzervatívna, vyvážená, dynamická, realitná, vlastné) → zmluva a portfólio klienta.
   **Rozhodovanie o nákupoch:** vlastník určí stratégiu (pravidlá), platený NPC správca fondu ju vykonáva podľa svojich schopností a povahy.
3. **Poplatky – model podľa cenníka PARTNERS INVESTMENTS** (štruktúra, nie čísla; **schválené zakladateľom**); ktoré varianty a v akej výške, si určí spoločnosť:
   - **Vstupný:** A jednorazová investícia – % z vkladu podľa pásiem (väčší vklad = nižšie %, rizikovejšia stratégia drahšia); B1 pravidelné – % z cieľovej sumy vopred (lacnejšie); B2 pravidelné – vyššie % z cieľovej sumy priebežne z každej splátky napoly; B3 bez cieľovej sumy – pevné % z každej platby. Prekročenie cieľovej sumy bez navýšenia = poplatok z ďalších platieb. Prechod na drahšiu stratégiu = doplatok rozdielu. Vstupný sa nevracia.
   - **Správa:** % z hodnoty **celého portfólia klienta** (nie fondu), počítané každý herný deň, strhávané po 7 dňoch.
   - **Podiel z výnosu:** % zo zisku s pravidlom najvyššieho dosiahnutého stavu (high water mark).
   - **Výstupný:** napr. klesajúci s dobou držania (realitná stratégia). **Prevody** k inej spoločnosti / klientovi za pevný poplatok.
4. **Investovanie a výber:** klient investuje ako chce (jednorazovo, pravidelne, kombinácia, denne, kedykoľvek). Lehoty výberu si určí spoločnosť.
5. **Investori:** ktokoľvek (hráči, firmy, NPC domácnosti, poisťovne, mestá).
6. **Informácie pre klientov:** história výkonnosti, porovnanie s indexom, rating od ratingovej agentúry.
7. **Predaj:** priamo, alebo cez toho, komu spoločnosť dá možnosť (vlastná banka, portfólio poisťovne). Samostatný finančný sprostredkovateľ ako typ firmy nevzniká.
8. **Riziko:** známka 1–7 (vypočíta systém); NPC klienti majú povahu (opatrný 1–3, chamtivý 5–7).
9. **Private equity:** teraz kupuje firmy na trhu, mení vedenie, reštrukturalizuje a predáva; s Civilization aj mestské inštitúcie (baňa, prístav, statok zadlžených miest).

## Fondy – pevný katalóg s pomerom
- **Dohodnuté:** fondy sa neskladajú zo stavebných kociek (zrušené – príliš náročné). Hra má katalóg fondov; každý má **predvolený pomer zložiek**, ktorý môže spoločnosť posúvať (napr. vyvážený 50/50 → 30/70). Riziko 1–7 sa prepočíta samo.
- **Výpočet:** hodnota fondu raz za herný deň z pomeru a pohybu zložiek – *pevné* (peňažný trh podľa sadzby centrálnej banky), *z hry* (ceny, ktoré hra aj tak pozná: burza, trhovisko, automat cien), *náhodné* (vonkajší svet; jedno náhodné číslo za deň pre všetkých). Nič sa nesimuluje navyše.
- **Zaistený fond:** zaistenie je pomer – väčšina v peňažnom trhu, ktorý nikdy neklesne; pomer nejde posunúť tak, aby bezpečná časť nestačila na vrátenie vkladu. Dlhopisy miest nie sú bezpečná časť.

### Dohodnuté – katalóg bežných fondov
| Fond | Predvolený pomer | Čo sa dá posunúť | Riziko |
|---|---|---|---|
| Peňažný | 100 % peňažný trh | – | 1 |
| Zaistený | 80 % peňažný trh / 20 % akcie | bezpečná časť má spodnú hranicu | 2 |
| Mestský dlhopisový | dlhopisy miest | – | 2 |
| Firemný dlhopisový | dlhopisy firiem | bezpečnejšie / rizikovejšie firmy | 3 |
| Akciový domáci | akcie z burzy | veľké / malé firmy | 5 |
| Indexový | kopíruje burzu | celá burza / odvetvie | 5 |
| Svetový akciový | svetové akcie (náhodné) | – | 5 |
| Vyvážený | 50 % dlhopisy / 50 % akcie | pomer | 4 |
| Realitný | nehnuteľnosti + výstavba | pomer hotové / výstavba | 3–5 |
| Komoditný | suroviny z trhu + kovy sveta | pomer surovín a kovov | 5–6 |
- Vyradené: vysokovýnosový, fond fondov, tematický. Developerský zlúčený s realitným, vzácne kovy s komoditným.
- **Dividendy:** samostatný dividendový fond nie je; pri každom fonde si spoločnosť zvolí, či výnos vypláca (distribučný) alebo ho necháva vo fonde (akumulačný).
- **Zakladateľ: fondov je priveľa** – katalóg treba zredukovať na pár (návrh nižšie).

## Private equity a fondy kvalifikovaných investorov (FKI)
1. **Kto smie do FKI:** vysoký minimálny vklad a len firmy, poisťovne, mestá, hráči a bohaté NPC domácnosti. **Výnimka:** do PE môžu aj chudobnejší (nižšie minimum) – ak to spoločnosť povolí.
2. **Riadenie PE:** kombinácia – vlastník osobne kupuje a spravuje vybrané firmy (menu krokov: zatvoriť stratové pobočky, predať majetok, zlúčiť, zmeniť ceny, vymeniť vedenie); zvyšok fondu riadi NPC správca algoritmom a náhodou, aby vlastník nemusel spravovať celý fond. Výsledok závisí od schopností manažéra a trhu.
3. **Koniec PE:** akákoľvek možnosť – predaj (hráč, NPC magnát, firma), vstup na burzu; životnosť fondu voliteľná.
4. **VC:** voliteľné – časť investícií môže byť reálna firma v hre, časť len náhoda (abstraktná investícia).
5. **Hedge fond:** otvorené – zakladateľ potrebuje vysvetlenie.
6. **Výber z FKI:** podľa typu (oknom alebo až na konci životnosti); výber mimo okna len s vysokým poplatkom (vzor PARTNERS).

## Fondy kvalifikovaných investorov (FKI) a private equity
- **Katalóg FKI (dohodnuté, všetky):** private equity, rizikový kapitál (VC), private credit, hedge fond, infraštruktúrny (cesty, prístavy, mosty; mesto spláca z poplatkov a mýta), problémové dlhy (kúpa zlých úverov od bánk so zľavou, vymáhanie cez exekútora).
- **Kto smie:** vysoký minimálny vklad a len firmy, poisťovne, mestá, hráči a bohaté NPC domácnosti. **Výnimka:** do PE sa majú dostať aj chudobnejší (napr. nižšie minimum pri PE) – doladiť.
- **Riadenie PE:** fond riadi NPC správca algoritmom/RNG; vlastník si navyše vyberá firmy, ktoré osobne kúpi a spravuje (menu krokov: zatvoriť stratové pobočky, predať majetok, zlúčiť, zmeniť ceny, vymeniť vedenie). Výsledok závisí od schopností manažéra a trhu.
- **Koniec PE:** akákoľvek možnosť – predaj kupcovi, vstup na burzu, životnosť fondu s nútenym predajom – voľba spoločnosti.
- **VC:** voľba – časť investícií sú skutočné firmy v hre, časť čistá náhoda.
- **Výber peňazí z FKI:** podľa typu (hedge a private credit v okne, PE a VC na konci životnosti); mimo okna len s vysokým poplatkom (vzor PARTNERS).
- **Hedge fond:** zakladateľ potrebuje vysvetlenie, rozhodnutie otvorené.
