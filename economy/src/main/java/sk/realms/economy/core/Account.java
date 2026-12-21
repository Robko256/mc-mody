package sk.realms.economy.core;

import java.util.Objects;

/**
 * Účet v účtovnej knihe. Zostatok mení výhradne {@link Ledger} v rámci atomickej transakcie.
 * Sumy sú celé čísla v najmenšej jednotke meny (1 = 1 zlatý).
 */
public final class Account {
    private final String id;
    private final AccountKind kind;
    private final String owner;
    private final String name;
    private final boolean mayGoNegative;
    private final long openedDay;
    private long balance;

    public Account(String id, AccountKind kind, String owner, String name, boolean mayGoNegative, long openedDay, long balance) {
        this.id = Objects.requireNonNull(id);
        this.kind = Objects.requireNonNull(kind);
        this.owner = owner == null ? "" : owner;
        this.name = name == null ? "" : name;
        this.mayGoNegative = mayGoNegative;
        this.openedDay = openedDay;
        this.balance = balance;
    }

    public String id() { return id; }
    public AccountKind kind() { return kind; }
    /** UUID vlastníka ako text, alebo prázdny reťazec pri systémovom účte. */
    public String owner() { return owner; }
    public String name() { return name; }
    /** Do mínusu smie ísť len emisný účet CB a úverové účty bánk (protistrana vzniku peňazí). */
    public boolean mayGoNegative() { return mayGoNegative; }
    public long openedDay() { return openedDay; }
    public long balance() { return balance; }

    void setBalance(long balance) { this.balance = balance; }
}
