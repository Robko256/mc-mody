# 51 – Čísla bez stropu a vývoj trhu (25. 12. 2026)

## Dohodnuté (zakladateľ, 25. 12.)
- Vadilo mu, že bol „limitovaný úrokmi a také veci“ a nemohol si dať číslo, aké chcel.
- Chýbal mu vývin trhu.

## Urobené (návrh Claude)
- **Hráč smie napísať aj číslo, ktoré mu uškodí.** Doterajšie stropy sú „bežná hranica“: nad ňou hra varuje červeným textom a následok nesie simulácia
  (klienti odídu k lacnejšiemu, banka prerobí, stánkari odídu, investori fond obídu, dlžníci nesplatia). Ostali len technické hranice proti pretečeniu.

| Čo | Bežne do | Teraz najviac |
|---|---|---|
| Vlastná banka: úrok sporenia a úveru za 7 dní | 5 % | 100 % |
| Vlastná banka: poplatky, karta, terminál, limity | 3 000 € až 10 mil. € | 1 mld. € |
| Vlastná banka: dĺžka úveru | 52 týždňov | 520 týždňov |
| Poplatok makléra, poplatky fondu, emisná provízia | 3 až 20 % | 100 % |
| Poplatok trhoviska (aj vlastné % popri 0 až 3 %) | 3 % | 100 % |
| Úrok nebankovky (aj vlastné % popri 10, 20, 30 %) | 30 % | 1 000 % |
| Fond private equity, hedge, infraštruktúra: správa a výkon (aj vlastné %) | 3 % a 30 % | 100 % |
| Cena v predajni, na termináli, novín, reklamy | 50 € až 1 mil. € | 1 mil. až 1 mld. € |
| Cisárska pečať: ceny, sadzby, peniaze | rôzne | 1 mld. €, 1 000 %, 100 mld. € |

- **Čo ostalo pravidlom mesta a štátu** (hráč ich nemení, len cez centrálnu banku, zákon štátu alebo pečať): rozsah sadzby centrálnej banky,
  povinné rezervy bánk, koľko banka požičia hráčovi (známka a zástava), počet otvorených objednávok, počty stánkov, zón a dcér, dane a zákony štátu.
  Podiely a šance ostávajú od 0 do 100 %.
- **Strana Trh v hlavnom menu (kláves B)**: Mesto (cenová hladina, sadzba, inflácia, práca, peniaze domácností, firmy, cena jedla a bývania),
  Tovar, Akcie, Fondy. Pri každom posledná hodnota, šípka, graf, zmena, najmenej a najviac. Dáta hra už zapisovala (`world/MarketTrend`), nič sa nepočíta navyše.
- Kód: `BankProducts.usual/max`, `InvestMarket.FEE_HARD`, `PlaceBook.FEE_HARD`, `LenderBook.RATE_HARD`, `FundBook.FEE_HARD`, `LedgerScreen.ownPercent`, `HubScreen.market`.

## Doplnené 25. 12. (pripomienky z PDF)
- Zakladateľ: žiadne limity na poplatky a %, dovoliť aj záporné hodnoty, ukázať približne koľko ľudí príde a ako ich udržať.
- Vlastná banka a investičná spoločnosť prijmú každé číslo, aj záporné. Záporný poplatok je odmena klientovi, záporný úrok úveru platí banka dlžníkovi.
- Okno pri písaní ukazuje odhad: koľko ľudí ponuka pritiahne a tri rady, čím ich udržať (`NpcEconomy.targetClients`, `tips`).
- Tabuľka vyššie pre tieto dve firmy platí už len ako hranica varovania („bežne do“).

## Neurobené
- Poistné tarify, dlhopisy (pevné voľby úroku a dĺžky) a mzdy majú stále pevné voľby.
- Graf priamo pri trhovom stánku (je v menu a na kurzovej tabuli).
- Varovanie pri poplatkoch fondu je len červené číslo, bez vety.
