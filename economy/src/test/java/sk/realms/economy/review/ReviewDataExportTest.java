package sk.realms.economy.review;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import sk.realms.economy.core.BuybackRule;
import sk.realms.economy.core.BankRules;
import sk.realms.economy.core.CentralBank;
import sk.realms.economy.core.CommercialBank;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxResult;

/**
 * Exportuje skutočné výsledky doménovej logiky pre REALMS Review Studio ({@code build/review-data/*.json}).
 * Studio tieto čísla len zobrazuje – nepočíta ekonomiku samo.
 */
class ReviewDataExportTest {
    private static final Path OUT = Path.of(System.getProperty("realms.review.data", "build/review-data"));

    @Test
    void exportBuybackCurves() throws IOException {
        List<Object> curves = new ArrayList<>();
        for (BuybackRule rule : List.of(BuybackRule.DIAMOND, BuybackRule.EMERALD)) {
            List<Long> prices = new ArrayList<>();
            List<Long> totals = new ArrayList<>();
            for (int i = 0; i < rule.weeklyLimit(); i++) {
                prices.add(rule.priceOfUnit(i));
                totals.add(rule.priceOf(0, i + 1));
            }
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("material", rule.material());
            c.put("base_price", rule.basePrice());
            c.put("floor_price", rule.floorPrice());
            c.put("period_limit", rule.weeklyLimit());
            c.put("decay_bps", rule.decayBasisPoints());
            c.put("unit_prices", prices);
            c.put("cumulative", totals);
            curves.add(c);
        }
        write("buyback_curves", Map.of("source", "BuybackRule (predvolené hodnoty configu)", "curves", curves));
    }

    @Test
    void exportPlayerScenario() throws IOException {
        EconomyState state = EconomyState.fresh(300);
        Ledger ledger = state.ledger();
        CentralBank cb = state.centralBank();
        String alice = state.playerAccount(UUID.nameUUIDFromBytes("alice".getBytes()), "Alice", 0).id();
        List<Object> steps = new ArrayList<>();

        CentralBank.BuybackResult sold = cb.buyback(ledger, state.events(), BuybackRule.DIAMOND, "alice", alice, 40, 0, 0, 7, "r1");
        steps.add(step(0, "Predá 40 diamantov", sold.result(), "vykúpených " + sold.accepted() + " ks za " + sold.paid() + " zl.", ledger, alice));
        CentralBank.BuybackResult more = cb.buyback(ledger, state.events(), BuybackRule.DIAMOND, "alice", alice, 1, 3, 0, 7, "r2");
        steps.add(step(3, "Na 3. deň skúsi predať ďalší diamant", more.result(), "", ledger, alice));
        CommercialBank bank = state.cityBank();
        BankRules rules = BankRules.DEFAULTS;
        String aliceId = UUID.nameUUIDFromBytes("alice".getBytes()).toString();
        steps.add(step(3, "Prepážka banky: vyberie 100 zl. v minciach",
                bank.withdrawAtBranch(ledger, state.events(), rules, alice, 100, 3, 0, "r3").tx(), "trezor banky: " + bank.vaultCash() + " zl.", ledger, alice));
        steps.add(step(4, "Prepážka: vloží 50 zl. v minciach", bank.deposit(ledger, state.events(), alice, 50, "branch", 4, 0, "r4").tx(), "", ledger, alice));
        steps.add(step(4, "Prepážka: vloží 500 zl. v minciach, ktoré CB nevydala",
                bank.deposit(ledger, state.events(), alice, 500, "branch", 4, 0, "r5").tx(), "", ledger, alice));
        steps.add(step(4, "Rovnaká požiadavka r4 prišla znova (dvojklik/lag)",
                bank.deposit(ledger, state.events(), alice, 50, "branch", 4, 0, "r4").tx(), "duplicitná požiadavka sa nezaúčtovala druhýkrát", ledger, alice));
        steps.add(step(4, "Prepážka: chce naraz 600 zl.", bank.withdrawAtBranch(ledger, state.events(), rules, alice, 600, 4, 0, "r5b").tx(),
                "nad " + rules.instantLimit() + " zl. treba výber ohlásiť", ledger, alice));
        CommercialBank.Result card = bank.issueCard(ledger, state.events(), rules, aliceId, alice, 4, 0, "r6");
        steps.add(step(4, "Prepážka: vydá si platobnú kartu", card.tx(), "karta MB-" + String.format("%04d", card.number()) + ", poplatok " + rules.cardFee() + " zl.", ledger, alice));
        steps.add(step(4, "Bankomat: vyberie 200 zl. kartou", bank.withdrawAtAtm(ledger, state.events(), rules, aliceId, alice, card.number(), 200, 4, 0, "r7").tx(),
                "zostáva dnes " + bank.atmRemaining(rules, card.number()) + " zl.", ledger, alice));
        steps.add(step(4, "Bankomat: chce ďalších 200 zl.", bank.withdrawAtAtm(ledger, state.events(), rules, aliceId, alice, card.number(), 200, 4, 0, "r8").tx(),
                "denný limit " + rules.atmDailyLimit() + " zl. na kartu", ledger, alice));
        String bob = state.playerAccount(UUID.nameUUIDFromBytes("bob".getBytes()), "Bob", 4).id();
        cb.buyback(ledger, state.events(), BuybackRule.EMERALD, "bob", bob, 2, 4, 0, 7, "rb");
        long terminal = bank.issueTerminal(ledger, state.events(), rules, "bob", bob, 4, 0, "rb2").number();
        long bobBefore = ledger.balance(bob);
        steps.add(step(5, "Zaplatí kartou 120 zl. na termináli obchodníka Boba", bank.pay(ledger, state.events(), rules, terminal, 120, 120, aliceId, alice,
                card.number(), bob, 5, 0, "r9").tx(), "Bob dostal " + (ledger.balance(bob) - bobBefore) + " zl. (poplatok banke " + rules.paymentFee(120) + " zl. platí obchodník)", ledger, alice));
        steps.add(step(5, "Bob medzitým zmenil cenu na 150 zl.", bank.pay(ledger, state.events(), rules, terminal, 150, 120, aliceId, alice,
                card.number(), bob, 5, 0, "r10").tx(), "zaplatí sa len cena, ktorú zákazník videl", ledger, alice));
        CommercialBank.Result order = bank.orderCash(ledger, state.events(), rules, aliceId, alice, 300, 5, 0, "r11");
        steps.add(step(5, "Prepážka: ohlási výber 300 zl.", order.tx(), "suma zablokovaná, mince od dňa " + (5 + rules.orderDelayDays()), ledger, alice));
        steps.add(step(5, "Hneď chce mince vyzdvihnúť", bank.collectOrder(ledger, state.events(), aliceId, order.number(), 5, 0).tx(), "", ledger, alice));
        steps.add(step(6, "Na 6. deň vyzdvihne ohlásené mince", bank.collectOrder(ledger, state.events(), aliceId, order.number(), 6, 0).tx(), "", ledger, alice));
        CentralBank.BuybackResult week2 = cb.buyback(ledger, state.events(), BuybackRule.DIAMOND, "alice", alice, 1, 7, 0, 7, "r12");
        steps.add(step(7, "Na 7. deň (nové obdobie) predá 1 diamant", week2.result(), "cena " + week2.paid() + " zl.", ledger, alice));

        assertEquals(0, ledger.checksum());
        write("player_scenario", Map.of("source", "CentralBank + CommercialBank + Ledger (rovnaký kód ako v hre)", "steps", steps));
    }

    private static Map<String, Object> step(long day, String action, TxResult result, String detail, Ledger ledger, String account) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("day", day);
        m.put("action", action);
        m.put("ok", result.ok());
        m.put("reason", result.ok() ? "" : String.valueOf(result.reason()));
        m.put("detail", detail);
        m.put("balance", ledger.balance(account));
        m.put("money_supply", ledger.moneySupply());
        m.put("cash_in_circulation", ledger.cashInCirculation());
        m.put("checksum", ledger.checksum());
        return m;
    }

    private static void write(String name, Object data) throws IOException {
        Files.createDirectories(OUT);
        Files.writeString(OUT.resolve(name + ".json"), Json.write(data));
    }

    /** Minimálny JSON zapisovač (testy nemajú Gson na classpath zaručený). */
    static final class Json {
        static String write(Object o) {
            StringBuilder sb = new StringBuilder();
            append(sb, o);
            return sb.toString();
        }

        private static void append(StringBuilder sb, Object o) {
            if (o == null) sb.append("null");
            else if (o instanceof Number || o instanceof Boolean) sb.append(o);
            else if (o instanceof Map<?, ?> m) {
                sb.append('{');
                boolean first = true;
                for (Map.Entry<?, ?> e : m.entrySet()) {
                    if (!first) sb.append(',');
                    first = false;
                    append(sb, String.valueOf(e.getKey()));
                    sb.append(':');
                    append(sb, e.getValue());
                }
                sb.append('}');
            } else if (o instanceof List<?> l) {
                sb.append('[');
                for (int i = 0; i < l.size(); i++) {
                    if (i > 0) sb.append(',');
                    append(sb, l.get(i));
                }
                sb.append(']');
            } else {
                sb.append('"');
                for (char c : o.toString().toCharArray()) {
                    switch (c) {
                        case '"' -> sb.append("\\\"");
                        case '\\' -> sb.append("\\\\");
                        case '\n' -> sb.append("\\n");
                        default -> {
                            if (c < 0x20) sb.append(String.format("\\u%04x", (int) c)); else sb.append(c);
                        }
                    }
                }
                sb.append('"');
            }
        }
    }
}
