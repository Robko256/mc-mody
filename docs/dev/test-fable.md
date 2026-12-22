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
