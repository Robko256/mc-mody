# Tvrdý audit Economy (Fable) – priebežný denník

Vetva `test/fable-audit` (z main `93c9452`). Cieľ: mod rozbiť. Ku každej chybe najprv zlyhávajúci test, potom oprava. Balans a schválené rozhodnutia sa nemenia, návrhy sú zvlášť na konci.

## Krok 1 – východiskový stav (22. 12. 2026)
- `./gradlew build`: OK, JUnit 169/169.
- `./gradlew :economy:runGameTestServer`: 52/52.
- Rozsah: 310 súborov Java, asi 51 700 riadkov (jadro bez klienta asi 23 500).

## Krok 2 – peniaze a súčet knihy
**Kde peniaze vznikajú a zanikajú** (účty, ktoré smú do mínusu; všetko ostatné sú len presuny):
| Zdroj | Účet | Typy transakcií |
|---|---|---|
| Centrálna banka | `cb:issuance` | BUYBACK (výkup), NPC_SEED (štart mesta 575 000 €), CB_LOAN / CB_LOAN_REPAYMENT (mesto, banky, núdzový úver), OPERATOR (pečať) |
| Úvery bánk | `bank:<id>:credit` | LOAN, LOAN_REPAYMENT, odpis pri zlyhaní, INTERBANK pri prechode firmy |
| Trh burzy | `market:city` | SHARE_TRADE, FUND_SETTLEMENT, FUND_FEE, BROKER_FEE, DIVIDEND, primárna ponuka |
| Cudzie mestá | `trade:port`, `trade:high` | FOREIGN_TRADE (aj hedge a private equity) |
| Mestská poisťovňa a zaisťovňa | `insurer:city`, `insurer:re` | INSURANCE_PREMIUM, INSURANCE_CLAIM |

Hotovosť (`cb:cash`) nie je zdroj: výber a vklad len menia formu peňazí.

**Testy:** `audit/AuditWorld` (celá Economy bez Minecraftu, poradie dávky ako `EconomyService.advance`, sleduje čistý prítok peňazí podľa zdroja) a `audit/LedgerFuzzTest`: 3 seedy × 150 dní × 40 náhodných operácií denne (56 druhov operácií, sumy vrátane záporných, nuly a `Long.MAX_VALUE`), spolu asi 18 000 operácií a 21 000 transakcií. Po každej operácii: súčet = 0, žiadny bežný účet v mínuse, zábezpeka trhu = otvorené objednávky, sklady ≥ 0, akcie každej firmy = 1000.
**Výsledok:** bez pádu a bez porušenia. Kniha samotná drží; chyby sú v pravidlách nad ňou (krok 3).

## Krok 3 – zneužitia (priebežne)
Testy: `audit/ExploitTest` (JUnit, každý najprv zlyhal), GameTesty `audit_*`.

| # | Závažnosť | Chyba | Dôkaz pred opravou | Oprava |
|---|---|---|---|---|
| Z3 | kritická | **Tlač peňazí cez banku hráča.** Hráč presunie účet do (vlastnej) banky, banka dostane 100 % jeho zostatku ako rezervy (ak ich Mestská banka nemá, vytvorí ich CB), vlastník si „voľné rezervy“ vyberie, účet sa presunie späť. | 3 kolá s účtom 1 000 000 €: +1 500 000 € pre dvojicu, CB vytvorila 1 952 231 € | S účtom hráča prechádza len povinná rezerva (10 %), CB kvôli presunu nič nevytvára (`PlayerBankService.moveAccount`). Dotýka sa docs/economy/29, pozri Návrhy. |
| Z2 | kritická | **Falošné tržby zadarmo.** Majiteľ kúpi vo vlastnej predajni 10 chlebov po 20 000 €, peniaze si vyberie späť; firma vykáže zisk 200 000 € týždenne, vstúpi na burzu a trh (účet, ktorý smie do mínusu) jej akcie zaplatí. To isté cez poplatky vlastného fondu, inzerát vo vlastných novinách, poistné vo vlastnej poisťovni. | po 5 týždňoch za 30 % akcií 712 550 € z ničoho, náklad asi 500 € | Príjem od vlastníka alebo od inej firmy toho istého vlastníka nie je tržba, ráta sa ako vklad vlastníka (`CompanyRegistry.relatedPayer`). Poplatok pri výbere z fondu platí klient zo svojho výberu, aby bolo vidno, od koho je. Dvaja hráči sa dohodnúť stále môžu (to je podvod, na ktorý sú stopy a audítor). |
| Z1 | nízka | Lacný tovar (cena do 4 €) má nulové rozpätie a mesto platilo cenu pred obchodom: nákup a spätný predaj zarobil. | kameň: +2 € za kolo (2 pakety) | Mesto pri výkupe platí cenu po obchode (`CityMarket.payAt`). |
