package sk.realms.economy.npc;

/**
 * NPC firma ako jeden dátový záznam (docs/economy/16, bod 3): pracovníci, cena, úver a výsledok za 7 dní.
 * Peniaze firmy sú zostatok jej účtu v knihe.
 */
public final class NpcFirm {
    private final String id;
    private String companyId = "";
    private final Sector sector;
    private final FirmStyle style;
    private String bankId;
    /** Vlastníci: účet vlastníka → podiel v bázických bodoch (súčet 10 000). Dividendy idú podľa podielov. */
    private final java.util.Map<String, Integer> owners = new java.util.LinkedHashMap<>();
    /** Ťažkosti: 0 = v poriadku, 1 = ťažkosti, 2 = reštrukturalizácia, 3 = konkurz. */
    private int distress;
    /** Odpracované, ešte nevyplatené mzdy podľa triedy (mzdy sa vyplácajú raz za 7 dní). */
    private final long[] wagesOwed = new long[4];
    /** Kľúč prekladu názvu; pri založených firmách vzor s menom zakladateľa v {@link #nameArg}. */
    private final String nameKey;
    private final String nameArg;
    private final boolean founding;
    private final long foundedDay;
    private boolean active = true;
    private int workers;
    private long priceCenti;
    private int scarcityBps;
    private long loan;
    private int lossWeeks;
    // Posledný deň.
    private long demandToday;
    private long soldToday;
    private long capacityToday;
    // Bežiacich 7 dní.
    private long revenueWeek;
    private long costsWeek;
    // Posledný uzavretý 7-dňový výsledok.
    private long lastWeekRevenue;
    private long lastWeekProfit;
    private long lastDividend;

    public NpcFirm(String id, Sector sector, FirmStyle style, String bankId, String nameKey, String nameArg,
                   boolean founding, long foundedDay, int workers, long priceCenti) {
        this.id = id;
        this.sector = sector;
        this.style = style;
        this.bankId = bankId;
        this.nameKey = nameKey;
        this.nameArg = nameArg == null ? "" : nameArg;
        this.founding = founding;
        this.foundedDay = foundedDay;
        this.workers = workers;
        this.priceCenti = priceCenti;
    }

    public String id() { return id; }
    /** Účet v knihe: firma zapísaná v registri má účet registra, inak (testy bez registra) {@code company:<id>}. */
    public String accountId() {
        return companyId.isEmpty() ? sk.realms.economy.core.company.Company.accountId(id)
                : sk.realms.economy.core.company.Company.accountId(companyId);
    }

    /** ID firmy v registri mesta ({@code CompanyApi}); prázdne, kým nie je zapísaná. */
    public String companyId() { return companyId; }

    public void setCompanyId(String value) { companyId = value == null ? "" : value; }
    public Sector sector() { return sector; }
    public String bankId() { return bankId; }
    public boolean active() { return active; }
    public FirmStyle style() { return style; }
    public java.util.Map<String, Integer> owners() { return owners; }
    public int distress() { return distress; }
    void setDistress(int value) { distress = Math.max(0, Math.min(3, value)); }
    void setBank(String id) { bankId = id; }
    public String nameKey() { return nameKey; }
    public String nameArg() { return nameArg; }
    /** Zakladajúca firma mesta (z konceptu burzy, je na burze). Krachuje rovnako postupne ako ostatné. */
    public boolean founding() { return founding; }
    public long foundedDay() { return foundedDay; }
    public int workers() { return workers; }
    /** Cena jednotky v stotinách zlatého. */
    public long priceCenti() { return priceCenti; }
    public int scarcityBps() { return scarcityBps; }
    public long loan() { return loan; }
    public int lossWeeks() { return lossWeeks; }
    public long demandToday() { return demandToday; }
    public long soldToday() { return soldToday; }
    public long capacityToday() { return capacityToday; }
    public long revenueWeek() { return revenueWeek; }
    public long costsWeek() { return costsWeek; }
    public long lastWeekRevenue() { return lastWeekRevenue; }
    public long lastWeekProfit() { return lastWeekProfit; }
    public long lastDividend() { return lastDividend; }

    void setWorkers(int value) { workers = Math.max(0, value); }
    void setPrice(long centi) { priceCenti = Math.max(1, centi); }
    void setScarcity(int bps) { scarcityBps = bps; }
    void addLoan(long amount) { loan += amount; }
    void reduceLoan(long amount) { loan = Math.max(0, loan - amount); }
    void setDay(long demand, long sold, long capacity) { demandToday = demand; soldToday = sold; capacityToday = capacity; }
    /** Príjem a náklad mimo dávky NPC ekonomiky (predajne a trhoviská hráčov); peniaze presunul volajúci. */
    public void earn(long amount) { addRevenue(amount); }
    public void charge(long amount) { addCost(amount); }
    void addRevenue(long amount) { revenueWeek += amount; }
    void addCost(long amount) { costsWeek += amount; }
    void closeWeek(long dividend) {
        lastWeekRevenue = revenueWeek;
        lastWeekProfit = revenueWeek - costsWeek;
        lastDividend = dividend;
        lossWeeks = lastWeekProfit < 0 ? lossWeeks + 1 : 0;
        revenueWeek = 0;
        costsWeek = 0;
    }
    void close() { active = false; workers = 0; }

    public void restoreDistress(int value) { distress = value; }

    public long[] wagesOwed() { return wagesOwed; }

    public long wagesOwedTotal() {
        long sum = 0;
        for (long v : wagesOwed) sum += v;
        return sum;
    }

    public void restore(boolean active, int scarcity, long loan, int lossWeeks, long demand, long sold, long capacity,
                 long revenueWeek, long costsWeek, long lastRevenue, long lastProfit, long lastDividend) {
        this.active = active;
        this.scarcityBps = scarcity;
        this.loan = loan;
        this.lossWeeks = lossWeeks;
        this.demandToday = demand;
        this.soldToday = sold;
        this.capacityToday = capacity;
        this.revenueWeek = revenueWeek;
        this.costsWeek = costsWeek;
        this.lastWeekRevenue = lastRevenue;
        this.lastWeekProfit = lastProfit;
        this.lastDividend = lastDividend;
    }
}
