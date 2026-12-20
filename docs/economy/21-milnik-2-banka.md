# Economy – míľnik 2: Mestská banka, bankomat, terminál (implementácia)

Stav k 2026-12-20. Vetva `claude/project-thread-fi98at` (nad PR #2 a #3). Čísla sú ilustračné a konfigurovateľné (`serverconfig/realms_economy-server.toml`, sekcia `city_bank`).

## Dohodnuté (zo schválenej koncepcie 03, 12 a 17, len implementované)
- Hotovosť sa vyberá v **pobočke alebo bankomate**, platí sa cez **terminál**, ktorý vydáva len banka pod svojou značkou a berie poplatok z platieb (03).
- **Karta funguje len vo vlastnej sieti banky** (12). Hotovosť je obmedzená: banka objednáva mince od CB s doručením do 1 herného dňa, veľký výber treba ohlásiť (03).
- Peniaze sú len zostatky v jednej účtovnej knihe; karta a terminál sú predmety, ktoré nesú len kópiu záznamu.

## Návrh Claude (platí, ak zakladateľ nenamietne)
1. **Mestská banka**: zatiaľ jediná banka sveta, fiktívna NPC inštitúcia. Vedie účty všetkých hráčov. Svoj účet má v tej istej knihe a pripisujú sa naň poplatky (zisk banky). NPC banky s konkurenciou a banka hráča prídu v ďalších míľnikoch (17, body 4 a 5).
2. **Prepážka Mestskej banky** (vyrobiteľný blok: 3× železné mreže, kniha – truhla – kniha, 3× dosky): zostatok, výpis, vklad a výber mincí (10/50/100/500 zl.), vydanie karty, vydanie terminálu a ohlásený výber.
3. **Trezor**: zásoba ešte nevydaných mincí (na začiatku 2 000 zl.). Výber ju zmenšuje, vklad zväčšuje. Raz za herný deň banka doobjedná mince od CB do 2 000 zl. a dorazia na druhý deň. Keď trezor nestačí, výber sa odmietne a treba ho ohlásiť.
4. **Ohlásený výber**: nad 500 zl. (tlačidlo „Ohlásiť 1 000 zl.“). Suma sa hneď zablokuje na účte objednávok banky. Mince si hráč vyzdvihne od nasledujúceho herného dňa, kedykoľvek ho môže zrušiť a suma sa vráti. Vyzdvihnúť sa dá len raz.
5. **Bankomat** (vyrobiteľný blok: kamenné tehly – zlatý ingot – kamenné tehly, železo – truhla – železo, 3× kamenné tehly): funguje len s platnou kartou v inventári. Výber 10/20/50/100 zl. s denným limitom 300 zl. na kartu a vklad mincí. Vlastný bankomat je bez poplatku. Poplatok za cudzí bankomat príde s druhou bankou.
6. **Platobná karta** (vydá ju prepážka za 5 zl., nedá sa vyrobiť): nesie meno majiteľa a číslo (MB-0001). Platí len majiteľovi a len ak je to jeho posledná vydaná karta. Nová karta zneplatní starú, takže stratená alebo ukradnutá kópia nič nezmôže.
7. **Platobný terminál** (vydá ho prepážka za 25 zl., nedá sa vyrobiť): položiť ho môže len majiteľ. Pri rozbití vypadne vždy, aj pri výbuchu, a ostanú mu údaje. Majiteľ nastaví cenu (±1/10/100). Zákazník zaplatí kartou cenu, ktorú vidí. Ak sa cena medzitým zmení, platba sa odmietne. Na jedno otvorenie terminálu prejde jedna platba, takže dvojklik nezaplatí dvakrát. **Poplatok banke je 1 % (zaokrúhlený nadol) a platí ho obchodník.** Zákazník platí presne cenu.
8. **Pokladňa CB** od tohto míľnika len vykupuje suroviny a ukazuje zostatok a výpis. Vklad a výber mincí sa presunuli do banky (03, otvorený bod z [20](20-milnik-1-peniaze.md)). O tom, či pokladňa neskôr zanikne, rozhodne zakladateľ.

## Evidencia pre nástenku a noviny
Nové udalosti (`EconomicEventPosted`): `card_issued`, `terminal_issued`, `card_payment`, `cash_withdrawn` a `cash_deposited` (s kanálom branch/atm/order), `cash_order_placed`, `cash_order_cancelled`, `bank_coins_ordered`, `bank_coins_delivered` a verejný denný prehľad banky `bank_daily` (platby, poplatky, počet kariet a terminálov, kapitál).

## Technika
- `core/CommercialBank` + `core/BankRules` (bez Minecraftu, JUnit). Uloženie: `city_bank` v `EconomySavedData`, schéma 2. Svet z míľnika 1 dostane pri načítaní novú banku so zásobou v trezore.
- Účty banky: `bank:city` (poplatky) a `bank:city:orders` (zablokované ohlásené výbery).
- `world/BankService`: predmety (mince, karta, terminál) sa vydajú až po úspešnej transakcii, v tom istom serverovom kroku.
