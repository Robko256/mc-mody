# 59 Podnikanie bez papierov (26. 12. 2026) – NÁVRH, neschválené

## Dohodnuté (slová zakladateľa, 26. 12.)
- Economy je „strašná byrokracia“ a nebaví. Chce predajne a podniky, ktoré hráčov učia podnikať.
- Cisárska pečať neplní účel a zavadzia.

## Namerané na dnešnej verzii (kód a `REVIEW_SCENE=hrac`)
- Po prvý predaj: 5 okien (stánok, banka, register, firma, pult), asi 30 klikov a polí, poplatok za založenie 450 €.
- Domácnosti nakupujú raz za deň v dávke (`ShopBook.onNewDay`). Postavy pred pultom (`ShopRenderer`) sú len obraz včerajška; hráč nikdy nevidí, že mu niekto platí.
- Skript s jedným predavačom a účtovníkom (360 € za deň) a jednorazovou zásobou 64 chlebov: po 7 dňoch dlh na mzdách 3 080 €, pult pritom ukazoval mzdy 0 € a stratu 30 € za deň.

## Návrh
1. **Otvorenie:** klik na pult, výber zo šiestich podnikov, meno predvyplnené. Bez registra, formy a poplatkov. Podnik má peniaze spoločné s majiteľom.
2. **Predaj naživo:** zákazník príde, povie si, zaplatí hneď; kto odíde, povie prečo. Cena kolieskom myši, tovar klikom alebo zo suda za pultom.
3. **Večer:** jedna karta – zisk, jedna lekcia z toho, čo sa stalo, výber jednej z troch vecí na zajtra. Nahrádza Rady, výkazy a účtovníka.
4. **Päť veľkostí:** Pultík, Predajňa, Podnik, Sieť, Impérium. Každá prinesie nanajvýš dve nové veci; právnu formu mení hra sama.
5. **Moc namiesto pečate:** namieriť na podnik, človeka alebo oblohu, podržať, vybrať z kolesa (`client/ui/Wheel`), účinok hneď vo svete.
6. **Zmizne:** register a zakladanie, forma, licencie, presuny peňazí, účtovník, audítor, výkazy, tabuľky pečate, zmluvný a šachový stôl, terminál, dodávka vopred.

Jadro (účtovná kniha, trh, NPC ekonomika) ostáva pod povrchom, používajú ho Civilization, Governance a Elite. Staré svety: firma s predajňou sa zmení na podnik. Sumy a hranice veľkostí sú na ukážku.

Obrázky a zdroj: projektový priečinok `economy/zjednodusenie`, pozadia `REVIEW_SCENE=podnikanie`.
