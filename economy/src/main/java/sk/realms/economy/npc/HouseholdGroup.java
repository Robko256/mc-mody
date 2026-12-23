package sk.realms.economy.npc;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Skupina domácností mesta (vzdelanie × povaha). Trieda skupiny sa počíta z majetku a príjmu a časom sa mení. Peniaze skupiny sú zostatok jedného účtu v knihe; podiely bánk hovoria,
 * aká časť vkladov skupiny je v ktorej banke (posúvajú sa pomaly podľa atraktivity bánk).
 */
public final class HouseholdGroup {
    private final String city;
    private final Education education;
    private HouseholdClass householdClass;
    private int unemployed;
    private final Temperament temperament;
    private int households;
    private final Map<String, Integer> bankShares = new LinkedHashMap<>();
    /** Úvery domácností skupiny (bývanie, spotreba) podľa banky; istina je na úverovom účte banky. */
    private final Map<String, Long> loans = new LinkedHashMap<>();
    // Posledný deň (pre obrazovku a nástenku).
    private int employed;
    private long income;
    private long spending;
    private int fulfilledBps = 10_000;

    public HouseholdGroup(String city, Education education, Temperament temperament, int households) {
        this.city = city;
        this.education = education;
        this.householdClass = education.startClass();
        this.temperament = temperament;
        this.households = households;
    }

    public String city() { return city; }
    public HouseholdClass householdClass() { return householdClass; }
    public Temperament temperament() { return temperament; }
    public Education education() { return education; }
    public String key() { return education.key() + "_" + temperament.key(); }
    /** Koľko domácností skupiny je dnes bez práce. */
    public int unemployed() { return unemployed; }
    public void setHouseholdClass(HouseholdClass c) { householdClass = c; }
    void setUnemployed(int n) { unemployed = Math.max(0, n); }
    public void restoreUnemployed(int n) { setUnemployed(n); }
    public String accountId() { return "household:" + city + ":" + key(); }
    public int households() { return households; }
    public Map<String, Integer> bankShares() { return bankShares; }
    public Map<String, Long> loans() { return loans; }
    public long loan(String bankId) { return loans.getOrDefault(bankId, 0L); }
    public long loanTotal() {
        long sum = 0;
        for (long v : loans.values()) sum += v;
        return sum;
    }
    public int employed() { return employed; }
    public long income() { return income; }
    public long spending() { return spending; }
    /** Aká časť potrieb sa včera naplnila (10 000 = všetko). */
    public int fulfilledBps() { return fulfilledBps; }

    public int share(String bankId) { return bankShares.getOrDefault(bankId, 0); }

    void setHouseholds(int value) { households = Math.max(0, value); }
    void setDay(int employed, long income, long spending, int fulfilledBps) {
        this.employed = employed;
        this.income = income;
        this.spending = spending;
        this.fulfilledBps = fulfilledBps;
    }

    public void restore(int employed, long income, long spending, int fulfilledBps) {
        setDay(employed, income, spending, fulfilledBps);
    }
}
