package sk.realms.economy.core;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fiktívna centrálna banka (NPC inštitúcia, hráč ju nevlastní). Jediná smie vytvárať peniaze:
 * výkupom vzácnych surovín a úvermi bankám. Peniaze zanikajú pri splatení istiny úveru.
 * Mince vydáva výberom z účtu a ničí pri vklade.
 *
 * <p>Stav (sadzba, počítadlá výkupu, úvery) je súčasťou uložených dát sveta.</p>
 */
public final class CentralBank {
    private int baseRateBps;
    private long windowIndex;
    /** predajca|surovina → predané kusy v aktuálnom 7-dňovom období. */
    private final Map<String, Integer> soldInWindow = new HashMap<>();
    /** surovina → [kusy, vyplatené €] v aktuálnom období (pre týždenný prehľad). */
    private final Map<String, long[]> windowStats = new LinkedHashMap<>();
    /** účet banky → nesplatená istina úveru od CB. */
    private final Map<String, Long> loans = new LinkedHashMap<>();
    /** Výkup za aktuálny deň (pre denný prehľad). */
    private long boughtToday;

    public CentralBank(int baseRateBps) {
        this.baseRateBps = baseRateBps;
    }

    public int baseRateBps() { return baseRateBps; }
    /** Zásah operátora; ďalšia pravidelná kontrola sadzby pokračuje od novej hodnoty. */
    public void setBaseRate(int bps) { baseRateBps = Math.max(0, bps); }
    public long windowIndex() { return windowIndex; }
    public Map<String, Integer> soldInWindow() { return soldInWindow; }
    public Map<String, long[]> windowStats() { return windowStats; }
    public Map<String, Long> loans() { return loans; }
    public long boughtToday() { return boughtToday; }

    public void restore(int rate, long window, Map<String, Integer> sold, Map<String, long[]> stats, Map<String, Long> savedLoans, long today) {
        baseRateBps = rate;
        windowIndex = window;
        soldInWindow.clear();
        soldInWindow.putAll(sold);
        windowStats.clear();
        stats.forEach((k, v) -> windowStats.put(k, v.clone()));
        loans.clear();
        loans.putAll(savedLoans);
        boughtToday = today;
    }

    // ---------------------------------------------------------------- výkup

    public record Quote(int accepted, long total, int remaining, long nextUnitPrice) {
    }

    public record BuybackResult(TxResult result, int accepted, long paid) {
        public boolean ok() { return result.ok(); }
    }

    public int soldBy(String seller, String material, long day, int periodDays) {
        rollWindow(day, periodDays);
        return soldInWindow.getOrDefault(seller + "|" + material, 0);
    }

    /** Koľko kusov CB vykúpi a za koľko (bez zmeny stavu). */
    public Quote quote(BuybackRule rule, String seller, int units, long day, int periodDays) {
        int sold = soldBy(seller, rule.material(), day, periodDays);
        int remaining = Math.max(0, rule.weeklyLimit() - sold);
        int accepted = Math.min(Math.max(units, 0), remaining);
        long total = rule.priceOf(sold, accepted);
        long next = remaining - accepted > 0 ? rule.priceOfUnit(sold + accepted) : 0;
        return new Quote(accepted, total, remaining - accepted, next);
    }

    /**
     * Vykúpi až {@code units} kusov a pripíše nové peniaze na účet predajcu. Volajúci odoberie hráčovi
     * presne {@link BuybackResult#accepted()} kusov až po úspechu (v tom istom serverovom kroku).
     */
    public BuybackResult buyback(Ledger ledger, EventJournal events, BuybackRule rule, String seller, String accountId,
                                 int units, long day, long time, int periodDays, String requestId) {
        if (rule == null) return new BuybackResult(TxResult.rejected(TxResult.Reject.NOT_ACCEPTED), 0, 0);
        Quote quote = quote(rule, seller, units, day, periodDays);
        if (quote.accepted() <= 0) return new BuybackResult(TxResult.rejected(TxResult.Reject.LIMIT_REACHED), 0, 0);
        if (quote.total() <= 0) return new BuybackResult(TxResult.rejected(TxResult.Reject.NON_POSITIVE_AMOUNT), 0, 0);
        TxResult result = ledger.transfer(TxType.BUYBACK, Ledger.ISSUANCE, accountId, quote.total(),
                rule.material() + " x" + quote.accepted(), requestId, day, time);
        if (result.status() == TxResult.Status.DUPLICATE) return new BuybackResult(result, 0, 0);
        if (!result.ok()) return new BuybackResult(result, 0, 0);
        soldInWindow.merge(seller + "|" + rule.material(), quote.accepted(), Integer::sum);
        long[] stats = windowStats.computeIfAbsent(rule.material(), k -> new long[2]);
        stats[0] += quote.accepted();
        stats[1] += quote.total();
        boughtToday += quote.total();
        events.record(day, "buyback", EventVisibility.PRIVATE, accountId, quote.total(),
                Map.of("material", rule.material(), "units", Integer.toString(quote.accepted())));
        return new BuybackResult(result, quote.accepted(), quote.total());
    }

    // ---------------------------------------------------------------- hotovosť

    /** Výber: zostatok → hotovosť v obehu. Volajúci vydá mince až po úspechu. */
    public TxResult withdrawCash(Ledger ledger, EventJournal events, String accountId, long amount, long day, long time, String requestId) {
        TxResult result = ledger.transfer(TxType.CASH_WITHDRAWAL, accountId, Ledger.CASH, amount, "", requestId, day, time);
        if (result.ok()) events.record(day, "cash_withdrawn", EventVisibility.PRIVATE, accountId, amount, Map.of());
        return result;
    }

    /** Vklad: hotovosť v obehu → zostatok. Volajúci zničí mince až po úspechu. */
    public TxResult depositCash(Ledger ledger, EventJournal events, String accountId, long amount, long day, long time, String requestId) {
        TxResult result = ledger.transfer(TxType.CASH_DEPOSIT, Ledger.CASH, accountId, amount, "", requestId, day, time);
        if (result.ok()) {
            events.record(day, "cash_deposited", EventVisibility.PRIVATE, accountId, amount, Map.of());
        } else if (result.reason() == TxResult.Reject.CASH_NOT_ISSUED) {
            events.record(day, "cash_rejected", EventVisibility.PRIVATE, accountId, amount,
                    Map.of("cash_in_circulation", Long.toString(ledger.cashInCirculation())));
        }
        return result;
    }

    // ---------------------------------------------------------------- úvery bankám (API pre ďalšie míľniky)

    /** Úver CB banke za základnú sadzbu: vznikajú nové peniaze. */
    public TxResult issueLoan(Ledger ledger, EventJournal events, String bankAccountId, long amount, long day, long time, String requestId) {
        Account bank = ledger.account(bankAccountId);
        if (bank == null || (bank.kind() != AccountKind.BANK && bank.kind() != AccountKind.CITY)) return TxResult.rejected(TxResult.Reject.UNKNOWN_ACCOUNT);
        TxResult result = ledger.transfer(TxType.CB_LOAN, Ledger.ISSUANCE, bankAccountId, amount, "", requestId, day, time);
        if (result.ok()) {
            loans.merge(bankAccountId, amount, Long::sum);
            events.record(day, "cb_loan", EventVisibility.PRIVATE, bankAccountId, amount, Map.of("rate_bps", Integer.toString(baseRateBps)));
        }
        return result;
    }

    /** Splátka: istina zaniká (späť na emisný účet), úrok ide do pokladnice sveta. */
    public TxResult repayLoan(Ledger ledger, EventJournal events, String bankAccountId, long principal, long interest, long day, long time, String requestId) {
        long outstanding = loans.getOrDefault(bankAccountId, 0L);
        if (principal > outstanding) return TxResult.rejected(TxResult.Reject.LOAN_EXCEEDS_OUTSTANDING);
        List<Leg> legs = interest > 0
                ? List.of(new Leg(bankAccountId, Ledger.ISSUANCE, principal), new Leg(bankAccountId, Ledger.TREASURY, interest))
                : List.of(new Leg(bankAccountId, Ledger.ISSUANCE, principal));
        TxResult result = ledger.post(TxType.CB_LOAN_REPAYMENT, legs, "", requestId, day, time);
        if (result.ok()) {
            long rest = outstanding - principal;
            if (rest == 0) loans.remove(bankAccountId); else loans.put(bankAccountId, rest);
            events.record(day, "cb_loan_repaid", EventVisibility.PRIVATE, bankAccountId, principal, Map.of("interest", Long.toString(interest)));
        }
        return result;
    }

    // ---------------------------------------------------------------- denná a 7-dňová dávka

    /**
     * Spracovanie prechodu na nový herný deň (volá sa raz za deň). Zapíše verejný denný prehľad a raz za
     * obdobie oznámi sadzbu a súhrn výkupu.
     */
    public void onNewDay(Ledger ledger, EventJournal events, long newDay, int periodDays) {
        events.record(newDay, "daily_summary", EventVisibility.PUBLIC, "", ledger.moneySupply(), Map.of(
                "cash_in_circulation", Long.toString(ledger.cashInCirculation()),
                "bought_yesterday", Long.toString(boughtToday),
                "treasury", Long.toString(ledger.balance(Ledger.TREASURY))));
        boughtToday = 0;
        if (newDay % Math.max(1, periodDays) == 0) {
            Map<String, String> data = new LinkedHashMap<>();
            long paid = 0;
            for (Map.Entry<String, long[]> e : windowStats.entrySet()) {
                data.put("units:" + e.getKey(), Long.toString(e.getValue()[0]));
                paid += e.getValue()[1];
            }
            events.record(newDay, "buyback_period", EventVisibility.PUBLIC, "", paid, data);
        }
        rollWindow(newDay, periodDays);
    }

    // ---------------------------------------------------------------- sadzba podľa inflácie (míľnik 3)

    /** Záznam o sadzbe: deň, sadzba po rozhodnutí, inflácia košíka za obdobie (bázické body). */
    public record RateRecord(long day, int rateBps, long inflationBps) {
    }

    public static final int RATE_HISTORY = 26;
    private final java.util.ArrayDeque<RateRecord> rateHistory = new java.util.ArrayDeque<>();

    public List<RateRecord> rateHistory() { return List.copyOf(rateHistory); }

    public void restoreRateHistory(List<RateRecord> saved) {
        rateHistory.clear();
        rateHistory.addAll(saved);
    }

    /**
     * Raz za obdobie: CB porovná infláciu košíka cien mestského trhu s cieľom a posunie základnú sadzbu
     * ({@link RateRules}). Rozhodnutie je verejné ({@code cb_rate}, nástenka).
     */
    public void reviewRate(EventJournal events, long day, long inflationBps, RateRules rules) {
        int old = baseRateBps;
        baseRateBps = rules.next(old, inflationBps);
        rateHistory.addLast(new RateRecord(day, baseRateBps, inflationBps));
        while (rateHistory.size() > RATE_HISTORY) rateHistory.removeFirst();
        events.record(day, "cb_rate", EventVisibility.PUBLIC, "", baseRateBps, Map.of(
                "changed", Boolean.toString(old != baseRateBps),
                "previous", Integer.toString(old),
                "inflation_bps", Long.toString(inflationBps)));
    }

    private void rollWindow(long day, int periodDays) {
        long window = day / Math.max(1, periodDays);
        if (window != windowIndex) {
            windowIndex = window;
            soldInWindow.clear();
            windowStats.clear();
        }
    }
}
