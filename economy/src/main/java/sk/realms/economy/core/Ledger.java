package sk.realms.economy.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Jediná účtovná kniha REALMS Economy (podvojný zápis).
 *
 * <p>Invarianty:</p>
 * <ul>
 *   <li>Súčet zostatkov všetkých účtov je vždy 0. Peniaze v ekonomike = −zostatok emisného účtu CB.</li>
 *   <li>Do mínusu smie ísť len emisný účet {@link #ISSUANCE} a úverové účty bánk ({@link #openCreditAccount}).
 *       Peniaze teda vznikajú a zanikajú výhradne pohybom z/na tieto účty (výkup, úver CB, úver banky, splátka).</li>
 *   <li>Hotovosť v obehu ({@link #CASH}) je počet eur vydaných v bankovkách; nikdy nie je záporná,
 *       takže vložiť sa dá najviac toľko mincí, koľko CB vydala.</li>
 *   <li>Transakcia je atomická: najprv sa overí celá, potom sa zapíše celá.</li>
 *   <li>Rovnaké ID požiadavky sa zapíše len raz (dvojklik, opakované odoslanie).</li>
 * </ul>
 * Trieda nie je vláknovo bezpečná; volá sa len zo serverového vlákna.
 */
public final class Ledger {
    /** Emisný účet centrálnej banky: protistrana vzniku a zániku peňazí. */
    public static final String ISSUANCE = "cb:issuance";
    /** Hotovosť v obehu: zlaté vydané v minciach. */
    public static final String CASH = "cb:cash";
    /** Pokladnica sveta: zisky centrálnej banky (úroky). */
    public static final String TREASURY = "cb:treasury";

    public static final int DEFAULT_JOURNAL_LIMIT = 20_000;
    private static final int REQUEST_MEMORY = 4_096;

    private final Map<String, Account> accounts = new LinkedHashMap<>();
    private final ArrayDeque<Transaction> journal = new ArrayDeque<>();
    private final LinkedHashMap<String, Long> processedRequests = new LinkedHashMap<>();
    private final List<Consumer<Transaction>> listeners = new ArrayList<>();
    private long nextTxId = 1;
    private int journalLimit = DEFAULT_JOURNAL_LIMIT;

    public Ledger() {
        ensureSystemAccounts();
    }

    public static String playerAccountId(UUID player) {
        return "player:" + player;
    }

    public void ensureSystemAccounts() {
        accounts.computeIfAbsent(ISSUANCE, id -> new Account(id, AccountKind.SYSTEM, "", "central_bank.issuance", true, 0, 0));
        accounts.computeIfAbsent(CASH, id -> new Account(id, AccountKind.SYSTEM, "", "central_bank.cash", false, 0, 0));
        accounts.computeIfAbsent(TREASURY, id -> new Account(id, AccountKind.SYSTEM, "", "central_bank.treasury", false, 0, 0));
    }

    /** Otvorí účet, alebo vráti existujúci s rovnakým ID (nikdy nevznikne duplicitný účet). */
    public Account openAccount(String id, AccountKind kind, String owner, String name, long day) {
        if (kind == AccountKind.SYSTEM) throw new IllegalArgumentException("Systémové účty vytvára len kniha");
        return accounts.computeIfAbsent(id, key -> new Account(key, kind, owner, name, false, day, 0));
    }

    /**
     * Úverový účet banky: smie ísť do mínusu, záporný zostatok = požičané peniaze (úver banky vytvára nové peniaze,
     * splátka ich ničí). Koľko smie banka požičať, stráži volajúci (povinné rezervy).
     */
    public Account openCreditAccount(String id, String owner, String name, long day) {
        return accounts.computeIfAbsent(id, key -> new Account(key, AccountKind.BANK, owner, name, true, day, 0));
    }

    public boolean hasAccount(String id) { return accounts.containsKey(id); }

    public Account account(String id) { return accounts.get(id); }

    /**
     * Spoločná peňaženka (docs/economy/59): účet podniku nemá vlastné peniaze, všetky jeho pohyby idú z účtu majiteľa. Zápis v knihe
     * si pamätá účet podniku, preto má každý podnik ďalej vlastný výsledok. Neukladá sa, po načítaní ju obnoví register firiem.
     */
    private final Map<String, String> purses = new HashMap<>();

    /** Účet, na ktorom peniaze naozaj ležia. */
    public String purse(String id) { return purses.getOrDefault(id, id); }

    public boolean pooled(String id) { return purses.containsKey(id); }

    /** Spojí prázdny účet podniku s účtom majiteľa. */
    public void pool(String id, String owner) {
        if (id.equals(owner) || purses.containsKey(owner) || !accounts.containsKey(id) || !accounts.containsKey(owner)) throw new IllegalArgumentException(id + " → " + owner);
        if (accounts.get(id).balance() != 0) throw new IllegalStateException("Účet " + id + " ešte má vlastné peniaze");
        purses.put(id, owner);
    }

    /** Oddelí účet podniku; začína s nulou. */
    public void unpool(String id) { purses.remove(id); }

    public long balance(String id) {
        Account account = accounts.get(purse(id));
        return account == null ? 0 : account.balance();
    }

    public Collection<Account> accounts() { return Collections.unmodifiableCollection(accounts.values()); }

    /** Peniaze v ekonomike (zostatky + hotovosť): to, čo vydala CB, plus to, čo vytvorili úvery bánk. */
    public long moneySupply() {
        long sum = 0;
        for (Account account : accounts.values()) if (account.mayGoNegative()) sum -= account.balance();
        return sum;
    }

    /** Úspory domácností mesta: miera toho, aké je mesto bohaté (peniaze hráčov sa nerátajú). */
    public long householdMoney() {
        long sum = 0;
        for (Account account : accounts.values()) if (account.id().startsWith("household:")) sum += Math.max(0, account.balance());
        return sum;
    }

    public long cashInCirculation() { return balance(CASH); }

    /** Súčet všetkých zostatkov – musí byť vždy 0. */
    public long checksum() {
        long sum = 0;
        for (Account account : accounts.values()) sum = Math.addExact(sum, account.balance());
        return sum;
    }

    public void addListener(Consumer<Transaction> listener) { listeners.add(listener); }

    public void setJournalLimit(int limit) {
        journalLimit = Math.max(100, limit);
        trimJournal();
    }

    public TxResult transfer(TxType type, String from, String to, long amount, String memo, String requestId, long day, long time) {
        return post(type, List.of(new Leg(from, to, amount)), memo, requestId, day, time);
    }

    /** Atomicky zapíše transakciu z jednej alebo viacerých nôh. */
    public TxResult post(TxType type, List<Leg> legs, String memo, String requestId, long day, long time) {
        if (requestId != null && !requestId.isEmpty()) {
            Long previous = processedRequests.get(requestId);
            if (previous != null) return TxResult.duplicate(find(previous));
        }
        if (legs == null || legs.isEmpty()) return TxResult.rejected(TxResult.Reject.EMPTY);

        Map<String, Long> delta = new HashMap<>();
        try {
            for (Leg leg : legs) {
                if (leg.amount() <= 0) return TxResult.rejected(TxResult.Reject.NON_POSITIVE_AMOUNT);
                if (leg.from().equals(leg.to())) return TxResult.rejected(TxResult.Reject.SAME_ACCOUNT);
                if (!accounts.containsKey(leg.from()) || !accounts.containsKey(leg.to())) {
                    return TxResult.rejected(TxResult.Reject.UNKNOWN_ACCOUNT);
                }
                String from = purse(leg.from()), to = purse(leg.to());
                if (from.equals(to)) {
                    // V jednej peňaženke sa nič nehýbe, len sa zapíše, čí to bol výdavok.
                    delta.merge(from, 0L, Math::addExact);
                    continue;
                }
                delta.merge(from, -leg.amount(), Math::addExact);
                delta.merge(to, leg.amount(), Math::addExact);
            }
            Map<String, Long> next = new HashMap<>();
            for (Map.Entry<String, Long> e : delta.entrySet()) {
                Account account = accounts.get(e.getKey());
                long nb = Math.addExact(account.balance(), e.getValue());
                if (nb < 0 && !account.mayGoNegative()) {
                    return TxResult.rejected(e.getKey().equals(CASH) ? TxResult.Reject.CASH_NOT_ISSUED : TxResult.Reject.INSUFFICIENT_FUNDS);
                }
                next.put(e.getKey(), nb);
            }
            // Overené – zapísať všetko naraz.
            for (Map.Entry<String, Long> e : next.entrySet()) accounts.get(e.getKey()).setBalance(e.getValue());
        } catch (ArithmeticException overflow) {
            return TxResult.rejected(TxResult.Reject.OVERFLOW);
        }

        Transaction tx = new Transaction(nextTxId++, day, time, type, legs, memo, requestId);
        journal.addLast(tx);
        trimJournal();
        if (requestId != null && !requestId.isEmpty()) rememberRequest(requestId, tx.id());
        for (Consumer<Transaction> listener : listeners) listener.accept(tx);
        return TxResult.ok(tx);
    }

    /** Posledné transakcie účtu, najnovšie prvé. */
    public List<Transaction> statement(String accountId, int limit) {
        List<Transaction> out = new ArrayList<>();
        Iterator<Transaction> it = journal.descendingIterator();
        while (it.hasNext() && out.size() < limit) {
            Transaction tx = it.next();
            if (tx.touches(accountId) && !purses.containsValue(accountId) || net(tx, accountId) != 0) out.add(tx);
        }
        return out;
    }

    /** Zmena zostatku účtu v transakcii; pri účte majiteľa aj s pohybmi jeho podnikov v spoločnej peňaženke. */
    public long net(Transaction tx, String accountId) {
        long net = tx.netFor(accountId);
        for (Leg leg : tx.legs()) {
            if (accountId.equals(purses.get(leg.to()))) net += leg.amount();
            if (accountId.equals(purses.get(leg.from()))) net -= leg.amount();
        }
        return net;
    }

    public List<Transaction> journal() { return List.copyOf(journal); }

    /** Transakcie od dňa {@code fromDay}, najnovšie prvé (bez kopírovania celej histórie). */
    public Iterable<Transaction> recent(long fromDay) {
        return () -> new Iterator<>() {
            private final Iterator<Transaction> it = journal.descendingIterator();
            private Transaction next = step();

            private Transaction step() {
                Transaction t = it.hasNext() ? it.next() : null;
                return t == null || t.gameDay() < fromDay ? null : t;
            }

            @Override
            public boolean hasNext() { return next != null; }

            @Override
            public Transaction next() {
                Transaction t = next;
                next = step();
                return t;
            }
        };
    }

    public long nextTxId() { return nextTxId; }

    public Map<String, Long> processedRequests() { return Collections.unmodifiableMap(processedRequests); }

    private Transaction find(long id) {
        Iterator<Transaction> it = journal.descendingIterator();
        while (it.hasNext()) {
            Transaction tx = it.next();
            if (tx.id() == id) return tx;
            if (tx.id() < id) break;
        }
        return null;
    }

    private void rememberRequest(String requestId, long txId) {
        processedRequests.put(requestId, txId);
        while (processedRequests.size() > REQUEST_MEMORY) {
            processedRequests.remove(processedRequests.keySet().iterator().next());
        }
    }

    private void trimJournal() {
        while (journal.size() > journalLimit) journal.removeFirst();
    }

    // --- Obnova z uloženého stavu (len pre perzistenciu) ---

    /** Obnoví knihu z uložených dát. Konzistenciu (súčet = 0) overí volajúci cez {@link #checksum()}. */
    public static Ledger restore(List<Account> savedAccounts, List<Transaction> savedJournal, long nextTxId, Map<String, Long> requests) {
        Ledger ledger = new Ledger();
        for (Account account : savedAccounts) ledger.accounts.put(account.id(), account);
        ledger.ensureSystemAccounts();
        ledger.journal.addAll(savedJournal);
        ledger.nextTxId = Math.max(nextTxId, savedJournal.isEmpty() ? 1 : savedJournal.getLast().id() + 1);
        ledger.processedRequests.putAll(requests);
        return ledger;
    }
}
