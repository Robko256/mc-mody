package sk.realms.economy.npc;

/**
 * NPC banka mesta (Mestská banka, Kupecká banka). Peniaze má len ako zostatok svojho účtu v knihe; tu sú ceny
 * produktov, sieť, reputácia a evidencia úverov firmám. Sadzbu vkladov si raz za 7 dní upraví podľa kapitálu.
 */
public final class NpcBank implements BankOffer {
    private final String id;
    private int depositRateBps;
    private int loanRateBps;
    private int network;
    private int reputation;
    private long targetCapital;
    private long interestPaidWeek;
    private long interestEarnedWeek;
    private boolean active = true;
    private long failedDay;
    private int panicDays;
    // Banka hráča (firma typu BANK). Pri NPC banke je companyId prázdne.
    private String companyId = "";
    private String owner = "";
    private String displayName = "";
    private BankProducts products = BankProducts.DEFAULTS;
    private int branches;
    private int atms;
    private int supervisionStrikes;
    private final java.util.List<LoanRequest> pending = new java.util.ArrayList<>();
    private long feesWeek;
    private long lastWeekProfit;

    public NpcBank(String id, int depositRateBps, int loanRateBps, int network, int reputation, long targetCapital) {
        this.id = id;
        this.depositRateBps = depositRateBps;
        this.loanRateBps = loanRateBps;
        this.network = network;
        this.reputation = reputation;
        this.targetCapital = targetCapital;
    }

    @Override public String id() { return id; }
    /** Rezervy banky. Banka hráča má rezervy (aj kapitál) na účte svojej firmy, aby ich register videl vo výsledku. */
    @Override public String accountId() { return isPlayer() ? "company:" + companyId : "bank:" + id; }
    @Override public String nameKey() { return "bank." + id; }
    @Override public int depositRateBps() { return isPlayer() ? products.savingsRateBps() : depositRateBps; }
    @Override public int loanRateBps() { return isPlayer() ? products.loanRateBps() : loanRateBps; }
    /** Sieť: NPC banka podľa pravidiel, banka hráča = 2 za pobočku + 1 za bankomat. */
    @Override public int network() { return isPlayer() ? branches * 2 + atms : network; }

    /** Nová banka hráča (po založení firmy typu BANK). */
    public static NpcBank player(String id, String companyId, String owner, String name, int reputation) {
        NpcBank b = new NpcBank(id, 0, 0, 0, reputation, 0);
        b.companyId = companyId;
        b.owner = owner;
        b.displayName = name;
        return b;
    }

    public boolean isPlayer() { return !companyId.isEmpty(); }
    public String companyId() { return companyId; }
    /** UUID vlastníka (hráča) ako text. */
    public String owner() { return owner; }
    /** Meno banky hráča (doslovné); NPC banka ho nemá a používa {@link #nameKey()}. */
    public String displayName() { return displayName; }
    public BankProducts products() { return products; }
    public void setProducts(BankProducts p) { products = p == null ? BankProducts.DEFAULTS : p.clamped(); }
    public int branches() { return branches; }
    public int atms() { return atms; }
    public void setNetwork(int branches, int atms) {
        this.branches = Math.max(0, branches);
        this.atms = Math.max(0, atms);
    }
    public int supervisionStrikes() { return supervisionStrikes; }
    void setSupervisionStrikes(int v) { supervisionStrikes = Math.max(0, v); }
    /** Žiadosti o úver nad hranicou automatu, ktoré čakajú na vlastníka. */
    public java.util.List<LoanRequest> pending() { return pending; }
    public long feesWeek() { return feesWeek; }
    void addFees(long v) { feesWeek += v; }
    /** Výnos banky za posledných 7 dní (úroky z úverov + poplatky − úroky z vkladov). */
    public long lastWeekProfit() { return lastWeekProfit; }

    public void restorePlayer(String companyId, String owner, String name, BankProducts products, int branches, int atms,
                              int strikes, long fees, long lastProfit, java.util.List<LoanRequest> requests) {
        this.companyId = companyId == null ? "" : companyId;
        this.owner = owner == null ? "" : owner;
        this.displayName = name == null ? "" : name;
        setProducts(products);
        setNetwork(branches, atms);
        supervisionStrikes = strikes;
        feesWeek = fees;
        lastWeekProfit = lastProfit;
        pending.clear();
        if (requests != null) pending.addAll(requests);
    }
    /** Majiteľ s výsadným menom ({@link sk.realms.economy.api.Prestige}) drží povesť banky nad spodnou hranicou. */
    @Override public int reputation() { return sk.realms.economy.api.Prestige.bankReputation(reputation, owner); }
    /** Úverový účet: záporný zostatok = úvery firmám (peniaze, ktoré banka vytvorila). */
    public String creditAccountId() { return "bank:" + id + ":credit"; }
    /** Banka funguje (neskrachovala). */
    public boolean active() { return active; }
    public long failedDay() { return failedDay; }
    /** Koľko dní po sebe trvá panika (run na banku). */
    public int panicDays() { return panicDays; }
    public long targetCapital() { return targetCapital; }
    public long interestPaidWeek() { return interestPaidWeek; }
    public long interestEarnedWeek() { return interestEarnedWeek; }

    void setDepositRate(int bps) { depositRateBps = Math.max(0, bps); }
    void setReputation(int value) { reputation = sk.realms.economy.api.Prestige.bankReputation(Math.max(0, Math.min(100, value)), owner); }
    void setNetwork(int value) { network = Math.max(0, value); }
    void addInterestPaid(long amount) { interestPaidWeek += amount; }
    public void addInterestEarned(long amount) { interestEarnedWeek += amount; }
    void resetWeek() {
        lastWeekProfit = interestEarnedWeek + feesWeek - interestPaidWeek;
        interestPaidWeek = 0;
        interestEarnedWeek = 0;
        feesWeek = 0;
    }
    void setPanicDays(int days) { panicDays = Math.max(0, days); }
    void fail(long day) { active = false; failedDay = day; panicDays = 0; }

    public void restoreState(boolean active, long failedDay, int panicDays) {
        this.active = active;
        this.failedDay = failedDay;
        this.panicDays = panicDays;
    }

    public void restore(int deposit, int loan, int net, int rep, long target, long paid, long earned) {
        depositRateBps = deposit;
        loanRateBps = loan;
        network = net;
        reputation = rep;
        targetCapital = target;
        interestPaidWeek = paid;
        interestEarnedWeek = earned;
    }
}
