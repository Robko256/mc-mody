package sk.realms.economy.finance;

/** Úver banky hráčovi alebo jeho firme. Peniaze sú v knihe, tu je len zmluva a stav splácania. */
public final class Loan {
    public static final int ACTIVE = 0, PAID = 1, RECOVERY = 2;
    public static final int NONE = 0, GOODS = 1, SHARES = 2;

    public long id;
    /** Účet dlžníka ({@code player:…} alebo {@code company:…}); zároveň kľúč záznamu v registri. */
    public String borrower = "";
    /** UUID hráča, ktorému chodia upomienky. */
    public String owner = "";
    public String bank = "";
    public long principal;
    public long left;
    public int weeks;
    public int rateBps;
    public long day;
    public long nextDue;
    /** Splatné, no nezaplatené. */
    public long owedPrincipal;
    public long owedInterest;
    public long lateSince = -1;
    public int reminders;
    public int status;
    public long doneDay = -1;
    public int collateral;
    /** Zástava: tovar a kusy, alebo firma na burze a akcie. */
    public String pledge = "";
    public long pledgeUnits;
    /** Dlh na kreditnej karte: jeden na účet a banku, čerpaním rastie a splátka sa ráta z aktuálneho dlhu. */
    public boolean card;

    public boolean open() { return status != PAID; }
    public long owed() { return owedPrincipal + owedInterest; }
    public long lateDays(long today) { return lateSince < 0 ? 0 : today - lateSince; }
    public long installment() { return Math.min(left, Finance.ceil(principal, Math.max(1, weeks))) + interest(); }
    public long interest() { return rateBps <= 0 ? 0 : Math.max(1, left * rateBps / 10_000); }
    /** Pri zápornom úroku platí banka dlžníkovi toľkoto za týždeň. */
    public long bonus() { return rateBps >= 0 ? 0 : left * -rateBps / 10_000; }
    public String pledgeAccount() { return "pledge:" + id; }
}
