package sk.realms.economy.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Komerčná banka (Fáza 1: jedna fiktívna NPC banka „Mestská banka“). Vedie účty klientov, vydáva platobné karty
 * a terminály, prevádzkuje pobočku (prepážku) a bankomaty a drží trezor mincí.
 *
 * <p>Peniaze sú vždy len zostatky v jednej účtovnej knihe ({@link Ledger}); banka tu drží iba prevádzkové záznamy:</p>
 * <ul>
 *   <li><b>Trezor</b> – zásoba ešte nevydaných mincí v správe banky (nie sú to peniaze v obehu). Výber ju zmenší,
 *       vklad zväčší. Raz za deň si banka doobjedná mince od CB, doručenie na druhý deň.</li>
 *   <li><b>Karty</b> – majiteľ → číslo aktívnej karty. Predmet karty je len kópia; platí, iba ak sa číslo zhoduje.</li>
 *   <li><b>Terminály</b> – číslo terminálu → majiteľ (príjemca platieb).</li>
 *   <li><b>Ohlásené výbery</b> – suma je hneď zablokovaná na účte objednávok banky, mince sú pripravené neskôr.</li>
 * </ul>
 * Trieda nie je vláknovo bezpečná; volá sa len zo serverového vlákna.
 */
public final class CommercialBank {
    public static final String CITY_BANK = "city";

    /** Ohlásený výber hotovosti. */
    public record CashOrder(long id, String owner, String accountId, long amount, long readyDay) {
    }

    /** Výsledok operácie banky: transakcia + prípadné číslo vydanej karty, terminálu či objednávky. */
    public record Result(TxResult tx, long number) {
        public boolean ok() { return tx.ok(); }
        public TxResult.Reject reason() { return tx.reason(); }
        static Result fail(TxResult.Reject reason) { return new Result(TxResult.rejected(reason), 0); }
    }

    private final String id;
    private long vaultCash;
    private long incomingCash;
    private long nextCardNumber = 1;
    private long nextTerminalId = 1;
    private long nextOrderId = 1;
    private long feesToday;
    private long paymentsToday;
    private final Map<String, Long> cards = new LinkedHashMap<>();
    private final Map<Long, String> terminals = new LinkedHashMap<>();
    private final Map<Long, Long> atmUsedToday = new LinkedHashMap<>();
    private final List<CashOrder> orders = new ArrayList<>();

    private final String account;

    public CommercialBank(String id) {
        this(id, "bank:" + id);
    }

    /** Banka s vlastným účtom príjmov; banka hráča má príjmy na účte svojej firmy ({@code company:<id>}). */
    public CommercialBank(String id, String account) {
        this.id = id;
        this.account = account == null || account.isEmpty() ? "bank:" + id : account;
    }

    public String id() { return id; }
    /** Účet banky: príjmy z poplatkov (vlastný kapitál banky). */
    public String accountId() { return account; }
    /** Účet zablokovaných súm ohlásených výberov. */
    public String ordersAccountId() { return "bank:" + id + ":orders"; }
    public String nameKey() { return "bank." + id; }

    public long vaultCash() { return vaultCash; }
    public long incomingCash() { return incomingCash; }
    public long feesToday() { return feesToday; }
    public long paymentsToday() { return paymentsToday; }
    public long nextCardNumber() { return nextCardNumber; }
    public long nextTerminalId() { return nextTerminalId; }
    public long nextOrderId() { return nextOrderId; }
    public Map<String, Long> cards() { return cards; }
    public Map<Long, String> terminals() { return terminals; }
    public Map<Long, Long> atmUsedToday() { return atmUsedToday; }
    public List<CashOrder> orders() { return orders; }

    /** Otvorí účty banky v knihe (idempotentné). */
    public void ensureAccounts(Ledger ledger, long day) {
        if (!ledger.hasAccount(accountId())) ledger.openAccount(accountId(), AccountKind.BANK, "", nameKey(), day);
        ledger.openAccount(ordersAccountId(), AccountKind.BANK, "", nameKey() + ".orders", day);
    }

    public void restore(long vault, long incoming, long cardNo, long terminalNo, long orderNo, long fees, long payments,
                        Map<String, Long> savedCards, Map<Long, String> savedTerminals, Map<Long, Long> atm, List<CashOrder> savedOrders) {
        vaultCash = vault;
        incomingCash = incoming;
        nextCardNumber = Math.max(1, cardNo);
        nextTerminalId = Math.max(1, terminalNo);
        nextOrderId = Math.max(1, orderNo);
        feesToday = fees;
        paymentsToday = payments;
        cards.clear();
        cards.putAll(savedCards);
        terminals.clear();
        terminals.putAll(savedTerminals);
        atmUsedToday.clear();
        atmUsedToday.putAll(atm);
        orders.clear();
        orders.addAll(savedOrders);
        for (long cardNumber : cards.values()) nextCardNumber = Math.max(nextCardNumber, cardNumber + 1);
        for (long terminal : terminals.keySet()) nextTerminalId = Math.max(nextTerminalId, terminal + 1);
        for (CashOrder order : orders) nextOrderId = Math.max(nextOrderId, order.id() + 1);
    }

    // ---------------------------------------------------------------- karty a terminály

    /** Platí karta s týmto číslom pre tohto hráča? (Kópia karty po vydaní novej už neplatí.) */
    public boolean cardValid(String owner, long cardNumber) {
        Long active = cards.get(owner);
        return active != null && cardNumber > 0 && active == cardNumber;
    }

    public long activeCard(String owner) { return cards.getOrDefault(owner, 0L); }

    /** Vydá novú kartu za poplatok; predchádzajúca karta hráča prestane platiť. */
    public Result issueCard(Ledger ledger, EventJournal events, BankRules rules, String owner, String accountId,
                            long day, long time, String requestId) {
        TxResult fee = chargeFee(ledger, accountId, rules.cardFee(), "card", requestId, day, time);
        if (!fee.ok()) return new Result(fee, 0);
        long number = nextCardNumber++;
        Long previous = cards.put(owner, number);
        events.record(day, "card_issued", EventVisibility.PRIVATE, accountId, rules.cardFee(), Map.of(
                "bank", id, "card", Long.toString(number), "replaced", previous == null ? "" : Long.toString(previous)));
        return new Result(fee, number);
    }

    /** Vydá platobný terminál za poplatok; platby z neho idú na účet majiteľa. */
    public Result issueTerminal(Ledger ledger, EventJournal events, BankRules rules, String owner, String accountId,
                                long day, long time, String requestId) {
        TxResult fee = chargeFee(ledger, accountId, rules.terminalFee(), "terminal", requestId, day, time);
        if (!fee.ok()) return new Result(fee, 0);
        long number = nextTerminalId++;
        terminals.put(number, owner);
        events.record(day, "terminal_issued", EventVisibility.PRIVATE, accountId, rules.terminalFee(), Map.of(
                "bank", id, "terminal", Long.toString(number)));
        return new Result(fee, number);
    }

    public String terminalOwner(long terminalId) { return terminals.get(terminalId); }

    private TxResult chargeFee(Ledger ledger, String accountId, long fee, String what, String requestId, long day, long time) {
        if (fee < 0) {
            // Záporná cena služby: banka klientovi priplatí, najviac koľko má.
            long gift = Math.min(-fee, Math.max(0, ledger.balance(accountId())));
            return gift <= 0 ? TxResult.ok(null) : ledger.transfer(TxType.FEE, accountId(), accountId, gift, what, requestId, day, time);
        }
        if (fee == 0) return TxResult.ok(null);
        TxResult result = ledger.transfer(TxType.FEE, accountId, accountId(), fee, what, requestId, day, time);
        if (result.ok()) feesToday += fee;
        return result;
    }

    /**
     * Platba kartou na termináli. Atomicky: zákazník → obchodník celá suma, obchodník → banka poplatok.
     *
     * @param expectedPrice cena, ktorú zákazník videl; ak sa medzitým zmenila, platba sa odmietne
     */
    public Result pay(Ledger ledger, EventJournal events, BankRules rules, long terminalId, long price, long expectedPrice,
                      String payer, String payerAccount, long cardNumber, String merchantAccount,
                      long day, long time, String requestId) {
        String merchant = terminals.get(terminalId);
        if (merchant == null || price <= 0) return Result.fail(TxResult.Reject.TERMINAL_INVALID);
        if (price != expectedPrice) return Result.fail(TxResult.Reject.PRICE_CHANGED);
        if (!cardValid(payer, cardNumber)) return Result.fail(TxResult.Reject.CARD_INVALID);
        if (merchant.equals(payer)) return Result.fail(TxResult.Reject.SAME_ACCOUNT);
        // Poplatok nad 100 % zoberie obchodníkovi najviac to, čo má; záporný mu banka priplatí zo svojho.
        long fee = Math.max(-Math.max(0, ledger.balance(accountId())), Math.min(rules.paymentFee(price), price + Math.max(0, ledger.balance(merchantAccount))));
        List<Leg> legs = fee > 0
                ? List.of(new Leg(payerAccount, merchantAccount, price), new Leg(merchantAccount, accountId(), fee))
                : fee < 0 ? List.of(new Leg(payerAccount, merchantAccount, price), new Leg(accountId(), merchantAccount, -fee)) : List.of(new Leg(payerAccount, merchantAccount, price));
        TxResult result = ledger.post(TxType.CARD_PAYMENT, legs, "terminal " + terminalId, requestId, day, time);
        if (result.ok()) {
            feesToday += fee;
            paymentsToday += price;
            events.record(day, "card_payment", EventVisibility.PRIVATE, merchantAccount, price, Map.of(
                    "bank", id, "terminal", Long.toString(terminalId), "payer", payerAccount, "fee", Long.toString(fee)));
        }
        return new Result(result, terminalId);
    }

    // ---------------------------------------------------------------- hotovosť

    /** Okamžitý výber v pobočke: do hranice bez ohlásenia a do zásoby trezoru. Mince vydá volajúci po úspechu. */
    public Result withdrawAtBranch(Ledger ledger, EventJournal events, BankRules rules, String accountId, long amount,
                                   long day, long time, String requestId) {
        if (amount <= 0) return Result.fail(TxResult.Reject.NON_POSITIVE_AMOUNT);
        if (amount > rules.instantLimit()) return Result.fail(TxResult.Reject.ORDER_REQUIRED);
        return withdrawFromVault(ledger, events, accountId, amount, "branch", day, time, requestId);
    }

    /** Výber z bankomatu: len s platnou kartou a do denného limitu na kartu. */
    public Result withdrawAtAtm(Ledger ledger, EventJournal events, BankRules rules, String owner, String accountId, long cardNumber,
                                long amount, long day, long time, String requestId) {
        if (!cardValid(owner, cardNumber)) return Result.fail(TxResult.Reject.CARD_INVALID);
        if (amount <= 0) return Result.fail(TxResult.Reject.NON_POSITIVE_AMOUNT);
        long used = atmUsedToday.getOrDefault(cardNumber, 0L);
        if (used + amount > rules.atmDailyLimit()) return Result.fail(TxResult.Reject.ATM_LIMIT);
        Result result = withdrawFromVault(ledger, events, accountId, amount, "atm", day, time, requestId);
        if (result.tx().ok()) atmUsedToday.put(cardNumber, used + amount);
        return result;
    }

    public long atmRemaining(BankRules rules, long cardNumber) {
        return Math.max(0, rules.atmDailyLimit() - atmUsedToday.getOrDefault(cardNumber, 0L));
    }

    private Result withdrawFromVault(Ledger ledger, EventJournal events, String accountId, long amount, String channel,
                                     long day, long time, String requestId) {
        if (amount > vaultCash) return Result.fail(TxResult.Reject.VAULT_SHORT);
        TxResult result = ledger.transfer(TxType.CASH_WITHDRAWAL, accountId, Ledger.CASH, amount, channel, requestId, day, time);
        if (result.ok()) {
            vaultCash -= amount;
            events.record(day, "cash_withdrawn", EventVisibility.PRIVATE, accountId, amount, Map.of("bank", id, "channel", channel));
        }
        return new Result(result, 0);
    }

    /** Vklad mincí (pobočka aj bankomat). Mince prejdú do trezoru; volajúci ich zničí po úspechu. */
    public Result deposit(Ledger ledger, EventJournal events, String accountId, long amount, String channel,
                          long day, long time, String requestId) {
        if (amount <= 0) return Result.fail(TxResult.Reject.NON_POSITIVE_AMOUNT);
        TxResult result = ledger.transfer(TxType.CASH_DEPOSIT, Ledger.CASH, accountId, amount, channel, requestId, day, time);
        if (result.ok()) {
            vaultCash += amount;
            events.record(day, "cash_deposited", EventVisibility.PRIVATE, accountId, amount, Map.of("bank", id, "channel", channel));
        } else if (result.reason() == TxResult.Reject.CASH_NOT_ISSUED) {
            events.record(day, "cash_rejected", EventVisibility.PRIVATE, accountId, amount,
                    Map.of("bank", id, "cash_in_circulation", Long.toString(ledger.cashInCirculation())));
        }
        return new Result(result, 0);
    }

    /** Ohlásenie veľkého výberu: suma sa hneď zablokuje, mince od CB budú pripravené o {@code orderDelayDays}. */
    public Result orderCash(Ledger ledger, EventJournal events, BankRules rules, String owner, String accountId, long amount,
                            long day, long time, String requestId) {
        if (amount <= 0) return Result.fail(TxResult.Reject.NON_POSITIVE_AMOUNT);
        TxResult result = ledger.transfer(TxType.CASH_ORDER, accountId, ordersAccountId(), amount, "", requestId, day, time);
        if (result.status() != TxResult.Status.OK) return new Result(result, 0);
        CashOrder order = new CashOrder(nextOrderId++, owner, accountId, amount, day + Math.max(1, rules.orderDelayDays()));
        orders.add(order);
        events.record(day, "cash_order_placed", EventVisibility.PRIVATE, accountId, amount, Map.of(
                "bank", id, "order", Long.toString(order.id()), "ready_day", Long.toString(order.readyDay())));
        return new Result(result, order.id());
    }

    public List<CashOrder> ordersOf(String owner) {
        List<CashOrder> out = new ArrayList<>();
        for (CashOrder order : orders) if (order.owner().equals(owner)) out.add(order);
        return out;
    }

    /** Vyzdvihnutie pripravených mincí: zablokovaná suma → hotovosť v obehu. Mince vydá volajúci po úspechu. */
    public Result collectOrder(Ledger ledger, EventJournal events, String owner, long orderId, long day, long time) {
        CashOrder order = find(owner, orderId);
        if (order == null) return Result.fail(TxResult.Reject.NO_ORDER);
        if (day < order.readyDay()) return Result.fail(TxResult.Reject.NOT_READY);
        TxResult result = ledger.transfer(TxType.CASH_WITHDRAWAL, ordersAccountId(), Ledger.CASH, order.amount(),
                "order " + order.id(), "order-collect:" + id + ":" + order.id(), day, time);
        if (!result.ok()) return new Result(result, 0);
        orders.remove(order);
        events.record(day, "cash_withdrawn", EventVisibility.PRIVATE, order.accountId(), order.amount(),
                Map.of("bank", id, "channel", "order", "order", Long.toString(order.id())));
        return new Result(result, order.amount());
    }

    /** Zrušenie ohláseného výberu: zablokovaná suma sa vráti na účet klienta. */
    public Result cancelOrder(Ledger ledger, EventJournal events, String owner, long orderId, long day, long time) {
        CashOrder order = find(owner, orderId);
        if (order == null) return Result.fail(TxResult.Reject.NO_ORDER);
        TxResult result = ledger.transfer(TxType.CASH_ORDER_CANCEL, ordersAccountId(), order.accountId(), order.amount(),
                "order " + order.id(), "order-cancel:" + id + ":" + order.id(), day, time);
        if (!result.ok()) return new Result(result, 0);
        orders.remove(order);
        events.record(day, "cash_order_cancelled", EventVisibility.PRIVATE, order.accountId(), order.amount(),
                Map.of("bank", id, "order", Long.toString(order.id())));
        return new Result(result, order.amount());
    }

    private CashOrder find(String owner, long orderId) {
        for (CashOrder order : orders) if (order.id() == orderId && order.owner().equals(owner)) return order;
        return null;
    }

    // ---------------------------------------------------------------- denná dávka

    /** Nový herný deň: doručené mince do trezoru, nová objednávka od CB, nulovanie denných limitov, verejný prehľad. */
    public void onNewDay(Ledger ledger, EventJournal events, BankRules rules, long newDay) {
        if (incomingCash > 0) {
            vaultCash += incomingCash;
            events.record(newDay, "bank_coins_delivered", EventVisibility.PRIVATE, accountId(), incomingCash, Map.of("bank", id));
            incomingCash = 0;
        }
        events.record(newDay, "bank_daily", EventVisibility.PUBLIC, accountId(), paymentsToday, Map.of(
                "bank", id, "fees", Long.toString(feesToday), "cards", Integer.toString(cards.size()),
                "terminals", Integer.toString(terminals.size()), "capital", Long.toString(ledger.balance(accountId()))));
        feesToday = 0;
        paymentsToday = 0;
        atmUsedToday.clear();
        if (vaultCash < rules.vaultTarget()) {
            incomingCash = rules.vaultTarget() - vaultCash;
            events.record(newDay, "bank_coins_ordered", EventVisibility.PRIVATE, accountId(), incomingCash, Map.of("bank", id));
        }
    }

    /** Prvé otvorenie banky v novom (alebo starom) svete: počiatočná zásoba mincí v trezore. */
    public void openVault(BankRules rules) {
        if (vaultCash == 0 && incomingCash == 0) vaultCash = rules.vaultTarget();
    }
}
