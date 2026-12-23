# 40 – Návrh: mzdy a ceny podľa trhu práce (23.12.2026)

Stav: **Návrh na schválenie.** Nič z tohto dokumentu nie je naprogramované okrem bodu 6.

Zadanie zakladateľa (23.12.): tri pevné mzdy podľa triedy sú nefér a povrchné; chudobný človek so vzdelaním, ktorý nenájde prácu, musí byť možný. Ak tovar nejde zlacniť pod 1 €, majú stúpnuť mzdy. Nič nesmie byť nastavené pevne: v novom meste sa všetko vyvíja od ekonomiky a vplyvov, inak by všetci išli do bohatého mesta.

## 1. Čo je dnes zle
- Domácnosť má triedu (chudobná, stredná, bohatá) a trieda určuje mzdu 80, 150 alebo 400 € za deň. Majetok, vzdelanie a práca sú tak jedna vec.
- Mzdy sa nehýbu. Nezamestnanosť, ceny ani úspech firiem na ne nevplývajú.
- Chlieb stojí desatinu dennej mzdy robotníka, v skutočnosti asi 3 %.
- Poplatky a imania sú pevné sumy bez ohľadu na to, aké je mesto bohaté.

## 2. Návrh v piatich pravidlách
1. **Človek má vzdelanie, nie triedu.** Štyri stupne: bez vzdelania, vyučený, majster, odborník. Trieda (chudobný, stredný, bohatý) sa počíta z majetku a príjmu a mení sa. Vyučený bez práce je chudobný, robotník, ktorý šetril a kúpil akcie, môže zbohatnúť.
2. **Mzda = základná mzda mesta × stupeň × odvetvie × firma.**
   - Základná mzda mesta sa mení raz za týždeň: keď je málo voľných ľudí, rastie; keď je veľa nezamestnaných, klesá; ceny ju ťahajú s oneskorením.
   - Stupeň: 1 / 1,6 / 2,5 / 4.
   - Odvetvie: do ±20 % (baňa viac, služby menej).
   - Firma môže priplatiť (dostane lepších ľudí, menej odchodov) alebo platiť pod trhom (ľudia odchádzajú).
3. **Práca sa hľadá.** Na každom stupni sú voľní ľudia. Kto nenájde prácu na svojom stupni, vezme horšiu za nižšiu mzdu alebo čaká a žije z úspor a podpory mesta. Mesto platí podporu z nájmov a poplatkov.
4. **Vzdelanie dáva mesto.** Škola a univerzita určujú, koľko ľudí ročne postúpi o stupeň. Bez nich má mesto lacnú prácu a málo majstrov. Sem patrí aj finančná gramotnosť (koľko ľudí investuje).
5. **Ceny idú za mzdami.** Cena = mzdy + suroviny + nájom + marža. Keď mzdy rastú, ceny ich s oneskorením dobehnú a centrálna banka reaguje sadzbou.

## 3. Úroveň miezd a cien
- Základná mzda mesta na začiatku **240 € za deň** (dnes 80). Tovar hráčov ostáva: chlieb 8 €, pšenica 2 €, železo 12 €. Chlieb bude 3 % dennej mzdy ako v skutočnosti a nič nepôjde pod 1 €.
- Všetky sumy mestskej ekonomiky sa zdvihnú v rovnakom pomere (úspory, kapitál firiem a bánk), aby sa nezmenili pomery, ktoré sú už vyladené (výnosy, krachy, kolobeh).
- **Pevné sumy sa vyjadria v násobkoch týždennej základnej mzdy mesta**: zápis firmy, licencie, imanie s.r.o. a a.s., terminál, nájom pultu, reklama, vybavenie. V chudobnom meste budú lacnejšie, v bohatom drahšie. Imanie finančných firiem sa už ráta z úspor domácností mesta (bod 6).

## 4. Čo uvidí hráč
- Pri prijímaní človeka vyberie stupeň a uvidí bežnú mzdu v meste pre ten stupeň a odvetvie. Môže ponúknuť viac alebo menej.
- Na nástenke mesta: základná mzda, nezamestnanosť podľa stupňov, koľko ľudí študuje.
- Mesto s dobrou školou, bankami a obchodom má vyššie mzdy aj ceny. Je to výsledok hospodárenia, nie nastavenie.

## 5. Rozsah práce
Je to jeden veľký míľnik: prepis domácností v mestskej ekonomike (dnes 12 skupín podľa triedy a povahy), trh práce, podpora, vzdelanie ako číslo mesta (budovy až s Civilization a Governance), prepočet pevných súm, obrazovka zamestnancov, nové kolo simulácií všetkých čísel. Výnosy akcií a fondov, ktoré zakladateľ potvrdil, sa po zmene overia znova.

## 6. Už urobené v tomto kole (v kóde)
- **Imanie podľa mesta.** Banka potrebuje polovicu úspor domácností mesta, poisťovňa 16 %, investičná spoločnosť 8 %, nikdy nie menej než a.s. (25 000 €). Licencia je desatina imania. Peniaze hráčov sa do toho nerátajú, aby si hráč vlastným vkladom nezdvihol latku. Pri dnešnom meste (úspory domácností 250–450 tis. €) je to banka 125–225 tis. €, poisťovňa 40–72 tis. €, investičná spoločnosť 25–36 tis. €. V meste s úsporami 1 mil. € je banka 500 000 €. Nastavenie `bank_capital_city_bps`, `insurer_capital_city_bps`, `investment_capital_city_bps`, `license_capital_bps`; nula vráti pevné sumy.
- **Ročný úrok** na obrazovke mesta a pri žiadosti o úver (týždenný úrok × 8 týždňov).
- **Poistné** 0,25 % hodnoty týždenne (2 % ročne) namiesto 1 %, škody domácností štyrikrát zriedkavejšie. Poisťovňa hráča potom zarobí asi 2 500 € ročne, čo je pri novom imaní 40–72 tis. € asi 3–6 %.
