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

    public NpcBank(String id, int depositRateBps, int loanRateBps, int network, int reputation, long targetCapital) {
        this.id = id;
        this.depositRateBps = depositRateBps;
        this.loanRateBps = loanRateBps;
        this.network = network;
        this.reputation = reputation;
        this.targetCapital = targetCapital;
    }

    @Override public String id() { return id; }
    @Override public String accountId() { return "bank:" + id; }
    @Override public String nameKey() { return "bank." + id; }
    @Override public int depositRateBps() { return depositRateBps; }
    @Override public int loanRateBps() { return loanRateBps; }
    @Override public int network() { return network; }
    @Override public int reputation() { return reputation; }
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
    void setReputation(int value) { reputation = Math.max(0, Math.min(100, value)); }
    void setNetwork(int value) { network = Math.max(0, value); }
    void addInterestPaid(long amount) { interestPaidWeek += amount; }
    void addInterestEarned(long amount) { interestEarnedWeek += amount; }
    void resetWeek() { interestPaidWeek = 0; interestEarnedWeek = 0; }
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
