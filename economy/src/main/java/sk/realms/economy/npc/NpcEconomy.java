package sk.realms.economy.npc;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.api.CompanyApi;
import sk.realms.economy.core.CentralBank;
import sk.realms.economy.core.company.CompanyResult;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.EventJournal;
import sk.realms.economy.core.EventVisibility;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.Tuning;
import sk.realms.economy.core.TxResult;
import sk.realms.economy.core.TxType;

/**
 * NPC ekonomika jedného mesta (docs/economy/16, Fáza 1 bod 5): 12 skupín domácností, NPC banky a NPC firmy.
 *
 * <p>Všetko sa počíta raz za herný deň v jednej dávke ({@link #onNewDay}); úroky, dividendy, výsledky firiem, vznik
 * a krach firiem raz za 7 dní. Peniaze sú len zostatky v jednej účtovnej knihe – každý pohyb je transakcia, súčet
 * zostatkov ostáva 0. Denné toky idú cez zúčtovací účet mesta v niekoľkých transakciách s viacerými nohami, aby
 * história knihy nerástla s počtom domácností a firiem.</p>
 *
 * Trieda nie je vláknovo bezpečná; volá sa len zo serverového vlákna.
 */
public final class NpcEconomy {
    public static final int SCHEMA_VERSION = 1;
    public static final String CITY = "city";
    public static final int HISTORY_DAYS = 30;
    private static final int BPS = 10_000;
    private static final long SEED_BASE = 0x5EED_CAFEL;
    private static final String[] FOUNDER_NAMES = {
            "novak", "horvath", "kovac", "balaz", "toth", "simko", "varga", "lukac", "molnar", "hudak", "polak", "kral"};

    /** Denný súhrn mesta pre graf a nástenku. */
    public record DaySummary(long day, int employmentBps, long householdMoney, long foodPrice, long craftsPrice,
                             long housingPrice, int fulfilledBps, int activeFirms) {
    }

    private final String city;
    private final List<HouseholdGroup> groups = new ArrayList<>();
    private final List<NpcFirm> firms = new ArrayList<>();
    private final List<NpcBank> banks = new ArrayList<>();
    private final ArrayDeque<DaySummary> history = new ArrayDeque<>();
    private final long[] demandWeek = new long[Sector.values().length];
    private final long[] soldWeek = new long[Sector.values().length];
    private boolean seeded;
    private long lastProcessedDay;
    private long nextFirmNo = 1;
    private MarketPort market = MarketPort.NONE;
    private CompanyApi registry;
    /** Vklady hráčov, ktorí majú účet v danej banke (banka hráča); nastaví služba sveta. */
    private java.util.function.ToLongFunction<String> clientDeposits = id -> 0;
    /** Krach banky hráča: služba sveta presunie účty hráčov do nástupníckej banky. */
    private java.util.function.BiConsumer<NpcBank, NpcBank> onPlayerBankFailed = (a, b) -> { };

    public NpcEconomy(String city) {
        this.city = city;
    }

    /** Nové mesto podľa pravidiel. Účty a počiatočný majetok vzniknú pri prvom dni ({@link #onNewDay}). */
    public static NpcEconomy create(NpcRules rules) {
        NpcEconomy economy = new NpcEconomy(CITY);
        economy.baseWage = rules.baseWage;
        economy.school = rules.school;
        economy.university = rules.university;
        for (Education c : Education.values()) {
            long[] split = apportion(rules.households[c.ordinal()], toDoubles(rules.temperamentBps));
            for (Temperament t : Temperament.values()) {
                economy.groups.add(new HouseholdGroup(CITY, c, t, (int) split[t.ordinal()]));
            }
        }
        for (NpcRules.BankDefaults b : rules.banks) {
            economy.banks.add(new NpcBank(b.id(), b.depositRateBps(), b.loanRateBps(), b.network(), b.reputation(), b.capital()));
        }
        for (NpcRules.FirmDefaults f : rules.firms) {
            NpcFirm firm = new NpcFirm(f.id(), f.sector(), f.style(), f.bankId(), "realms_economy.firm." + f.id(), "",
                    true, 0, f.workers(), 1);
            economy.firms.add(firm);
        }
        for (NpcFirm firm : economy.firms) firm.setPrice(economy.fairPrice(rules, firm, economy.avgPrice(Sector.MINING, null, null)));
        // Vlastníci zakladajúcich firiem: domácnosti podľa triedy a počtu domácností (podiely sa neskôr dajú predať na burze).
        for (NpcFirm firm : economy.firms) {
            List<HouseholdGroup> holders = new ArrayList<>();
            List<Double> weights = new ArrayList<>();
            for (HouseholdGroup g : economy.groups) {
                double w = rules.ownershipBps[g.education().ordinal()] * (double) g.households();
                if (w > 0) {
                    holders.add(g);
                    weights.add(w);
                }
            }
            double[] w = new double[weights.size()];
            for (int i = 0; i < w.length; i++) w[i] = weights.get(i);
            long[] split = apportion(BPS, w);
            for (int i = 0; i < split.length; i++) if (split[i] > 0) firm.owners().put(holders.get(i).accountId(), (int) split[i]);
        }
        for (HouseholdGroup g : economy.groups) economy.setInitialShares(rules, g);
        return economy;
    }

    // ---------------------------------------------------------------- prístup

    public String city() { return city; }

    // ---------------------------------------------------------------- trh práce (docs/economy/40)

    /** Základná mzda mesta: denná mzda človeka bez vzdelania. Hýbe ju nezamestnanosť a ceny, raz za 7 dní. */
    private double baseWage;
    private int school = -1;
    private int university = -1;
    private double lastPriceLevel;
    private int students;
    private final double[] idle = new double[Education.values().length];
    private final double[] supplyNow = new double[Education.values().length];
    private int[] playerJobsNow;
    private java.util.function.Supplier<int[]> playerJobs = () -> new int[Education.values().length];

    /** Umiestnenie ľudí na miesta: {@code fill} je obsadenosť miest stupňa, {@code placed[vzdelanie][stupeň miesta]} v NPC firmách. */
    record Labor(double[] fill, double[][] placed, double[][] atPlayers, double[] supply, double[] idle) {
    }

    public double baseWage() { return baseWage; }
    public long baseWageEuro() { return Math.max(1, Math.round(baseWage)); }
    public int school() { return Math.max(0, school); }
    public int university() { return Math.max(0, university); }
    public void setSchool(int v) { school = Math.max(0, Math.min(100, v)); }
    public void setUniversity(int v) { university = Math.max(0, Math.min(100, v)); }
    public void setBaseWage(double v) { baseWage = Math.max(1, v); }
    /** Koľko ľudí práve dobieha vzdelanie, ktoré škola a univerzita mesta dovolia. */
    public int students() { return students; }
    public double lastPriceLevel() { return lastPriceLevel; }
    public void restoreLabor(double wage, int school, int university, double priceLevel, int students) {
        this.baseWage = wage;
        this.school = school;
        this.university = university;
        this.lastPriceLevel = priceLevel;
        this.students = students;
    }

    /** Pracovné miesta vo firmách hráčov podľa stupňa (ľudí berú z toho istého trhu práce ako NPC firmy). */
    public void setPlayerJobs(java.util.function.Supplier<int[]> jobs) { playerJobs = jobs == null ? () -> new int[Education.values().length] : jobs; }

    /** Bežná denná mzda v meste za prácu daného stupňa (bez príplatku odvetvia, keď {@code sector} chýba). */
    public long marketWage(NpcRules rules, int level, Sector sector) {
        return rules.wage(baseWage > 0 ? baseWage : rules.baseWage, Math.max(0, Math.min(Education.values().length - 1, level)), sector);
    }

    /** Voľní ľudia, ktorí zvládnu prácu daného stupňa (vrátane vzdelanejších bez práce). */
    public int freeWorkers(int level) {
        double sum = 0;
        for (int e = Math.max(0, level); e < idle.length; e++) sum += idle[e];
        return (int) Math.ceil(sum - 1e-6);
    }

    /** Nezamestnanosť ľudí s daným vzdelaním (10 000 = všetci). */
    public int unemploymentBps(Education e) {
        double s = supplyNow[e.ordinal()];
        return s <= 0 ? 0 : (int) Math.round(idle[e.ordinal()] * BPS / s);
    }

    public int unemploymentBps() {
        double s = 0, u = 0;
        for (int e = 0; e < idle.length; e++) {
            s += supplyNow[e];
            u += idle[e];
        }
        return s <= 0 ? 0 : (int) Math.round(u * BPS / s);
    }

    public int households(Education e) {
        int n = 0;
        for (HouseholdGroup g : groups) if (g.education() == e) n += g.households();
        return n;
    }

    /** O koľko sú pevné sumy hry vyššie než pri mzde, ku ktorej sú napísané (10 000 = rovnako). */
    public int wageIndexBps(NpcRules rules) {
        double base = baseWage > 0 ? baseWage : rules.baseWage;
        return (int) Math.max(100, Math.round(base * BPS / Math.max(1, rules.referenceWage)));
    }

    /** Finančná gramotnosť mesta: ako veľmi domácnosti investujú (10 000 = bežne). Dáva ju škola a univerzita. */
    public int literacyBps() { return 5_000 + 50 * school() + 75 * university(); }

    /** Podiel výplaty, ktorý patrí akcionárom (z pravidiel poslednej dávky); burza ním oceňuje firmy. */
    private int shareholderBps = NpcRules.defaults().shareholderBps;

    public int shareholderBps() { return shareholderBps; }
    public List<HouseholdGroup> groups() { return Collections.unmodifiableList(groups); }
    public List<NpcFirm> firms() { return Collections.unmodifiableList(firms); }
    public List<NpcBank> banks() { return Collections.unmodifiableList(banks); }
    public List<DaySummary> history() { return List.copyOf(history); }
    public boolean seeded() { return seeded; }
    public long lastProcessedDay() { return lastProcessedDay; }
    public long nextFirmNo() { return nextFirmNo; }
    public long[] demandWeek() { return demandWeek; }
    public long[] soldWeek() { return soldWeek; }
    public String clearingAccountId() { return "household:" + city + ":clearing"; }

    /** Dlhopisy firiem (docs/economy/41); mapy sa čítajú raz pri začiatku dennej dávky. */
    private transient BondPort bonds = BondPort.NONE;
    private transient int boostPct, boostDays;
    private transient Map<String, Long> bondDebt = Map.of(), bondCash = Map.of();

    /** Pripojí dlhopisy: firma s emisiou na {@code days} dní miezd vyrobí o {@code pct} % viac. */
    public void setBonds(BondPort port, int pct, int days) {
        bonds = port == null ? BondPort.NONE : port;
        boostPct = pct;
        boostDays = days;
    }

    /** Koľko firma dlhuje na dlhopisoch (stav zo začiatku dňa). */
    public long bondDebt(NpcFirm f) { return bondDebt.getOrDefault(f.accountId(), 0L); }

    public double baseWage(NpcRules rules) { return baseWage > 0 ? baseWage : rules.baseWage; }

    /** O koľko viac firma vyrobí vďaka tomu, čo z požičaných peňazí už investovala (1 = bez zmeny). */
    private double boost(NpcRules rules, NpcFirm f) {
        long invested = bondDebt(f) - bondCash.getOrDefault(f.accountId(), 0L);
        if (invested <= 0 || boostPct <= 0 || boostDays <= 0) return 1;
        double full = rules.wagePerWorker(baseWage(rules), f.sector()) * Math.max(1, f.workers()) * boostDays;
        return 1 + boostPct / 100.0 * Math.min(1, invested / full);
    }

    /** Udalosti a krízy burzy (docs/economy/22): dopyt po sektore v bázických bodoch, 10 000 = bez zmeny. */
    private java.util.function.ToIntFunction<Sector> demandShock = s -> BPS;

    public void setDemandShock(java.util.function.ToIntFunction<Sector> shock) { demandShock = shock == null ? s -> BPS : shock; }

    /** Pripojí trh v meste (míľnik „trh“). Bez neho platí index 100 %. */
    public void setMarket(MarketPort port) { market = port == null ? MarketPort.NONE : port; }

    private ShopPort shops = ShopPort.NONE;

    /** Pripojí predajne hráčov a trhoviská: domácnosti si vyberajú medzi nimi a NPC firmami podľa {@link Appeal}. */
    public void setShops(ShopPort port) { shops = port == null ? ShopPort.NONE : port; }

    /** Register firiem mesta (PR 6): NPC firmy sa v ňom zapíšu ako {@code OwnerKind.NPC}. Bez registra (JUnit) bežia samy. */
    public void setRegistry(CompanyApi api) { registry = api; }

    /** Vklady hráčov podľa banky (hráč má účet v jednej banke; banka hráča ich počíta do povinných rezerv). */
    public void setClientDeposits(java.util.function.ToLongFunction<String> f) { clientDeposits = f == null ? id -> 0 : f; }

    public void onPlayerBankFailed(java.util.function.BiConsumer<NpcBank, NpcBank> f) { onPlayerBankFailed = f == null ? (a, b) -> { } : f; }

    /**
     * Týždeň banky hráča: úrok sporiaceho účtu na sporiacu časť vkladov (len skupiny nad minimálnym vkladom),
     * poplatok za bežný účet od každej domácnosti klienta. Banka platí úroky nanajvýš z toho, čo má.
     */
    private void playerBankWeek(NpcRules rules, NpcBank b, Map<String, Long> cash, List<Leg> interest, List<Leg> fees) {
        BankProducts p = b.products();
        List<Leg> legs = new ArrayList<>();
        long total = 0, before = cash.get(b.accountId());
        for (HouseholdGroup g : groups) {
            int share = g.share(b.id());
            if (share <= 0) continue;
            long inBank = cash.get(g.accountId()) * share / BPS;
            long perHousehold = cash.get(g.accountId()) / Math.max(1, g.households());
            long savings = inBank * savingsShareBps(rules, g) / BPS;
            if (perHousehold * savingsShareBps(rules, g) / BPS >= p.savingsMin()) {
                long amount = savings * p.savingsRateBps() / BPS;
                if (amount > 0) {
                    legs.add(new Leg(b.accountId(), g.accountId(), amount));
                    total += amount;
                } else if (amount < 0) {
                    // Záporný úrok: sporiteľ platí banke za to, že mu peniaze drží.
                    charge(b, g, Math.min(cash.get(g.accountId()), -amount), cash, fees);
                }
            }
            long households = (long) g.households() * share / BPS;
            long fee = households * p.currentFee();
            if (fee > 0) charge(b, g, Math.min(cash.get(g.accountId()), fee), cash, fees);
            else if (fee < 0) {
                // Záporný poplatok: banka platí klientom za to, že u nej majú účet.
                legs.add(new Leg(b.accountId(), g.accountId(), -fee));
                total += -fee;
            }
        }
        // Poplatky z tejto dávky sa účtujú až po úrokoch, preto sa s nimi ešte neráta.
        long have = Math.max(0, Math.min(before, cash.get(b.accountId())));
        if (total <= 0) return;
        if (total > have) {
            // Banka sľúbila viac, než má: rozdelí sa všetko, čo má, pomerne, a ľudia jej prestanú veriť.
            List<Leg> part = new ArrayList<>();
            for (Leg leg : legs) {
                long amount = (long) ((double) leg.amount() / total * have);
                if (amount > 0) part.add(new Leg(leg.from(), leg.to(), amount));
            }
            legs = part;
            total = legs.stream().mapToLong(Leg::amount).sum();
            b.setReputation(b.reputation() - 25);
        }
        for (Leg leg : legs) cash.merge(leg.to(), leg.amount(), Long::sum);
        cash.merge(b.accountId(), -total, Long::sum);
        b.addInterestPaid(total);
        interest.addAll(legs);
    }

    private static void charge(NpcBank b, HouseholdGroup g, long amount, Map<String, Long> cash, List<Leg> fees) {
        if (amount <= 0) return;
        fees.add(new Leg(g.accountId(), b.accountId(), amount));
        cash.merge(g.accountId(), -amount, Long::sum);
        cash.merge(b.accountId(), amount, Long::sum);
        b.addFees(amount);
    }

    /** Záporný úrok úveru: banka platí dlžníkovi, najviac koľko má. */
    private static void reward(NpcBank b, String to, long amount, Map<String, Long> cash, List<Leg> interest) {
        long pay = Math.min(amount, Math.max(0, cash.get(b.accountId())));
        if (pay <= 0) return;
        cash.merge(b.accountId(), -pay, Long::sum);
        cash.merge(to, pay, Long::sum);
        b.addInterestPaid(pay);
        interest.add(new Leg(b.accountId(), to, pay));
    }

    /**
     * Firmy prechádzajú k banke s lacnejším úverom (aspoň o {@link NpcRules#firmSwitchBps}): najviac jedna firma
     * týždenne do každej banky. Firma s úverom prejde len vtedy, ak nová banka úver prevezme (refinancovanie) a jej
     * automat ho schváli. Vklad firmy sa vyrovná medzi bankami.
     */
    private void switchFirmBanks(Ledger ledger, EventJournal events, NpcRules rules, long day) {
        java.util.Set<String> took = new java.util.HashSet<>();
        for (NpcFirm f : activeFirms()) {
            NpcBank current = bank(f.bankId());
            if (f.distress() > 0) continue;
            // Firma bez úveru sa sťahuje len pri výraznom rozdiele (trojnásobok hranice); inak by banka s o málo drahším
            // úverom prišla o všetky vklady firiem a s nimi o rezervy.
            // Prevádzkový úver sa neráta: stojí oproti nemu vklad firmy v tej istej banke.
            long line = Math.round(rules.wagePerWorker(baseWage > 0 ? baseWage : rules.baseWage, f.sector()) * Math.max(1, f.workers()) * rules.firmCreditDays);
            int needed = f.loan() > line ? rules.firmSwitchBps : rules.firmSwitchBps * 3;
            NpcBank best = null;
            for (NpcBank b : banks) {
                if (!b.active() || b == current || took.contains(b.id()) || b.network() <= 0) continue;
                if (current != null && current.active() && b.loanRateBps() + needed > current.loanRateBps()) continue;
                if (best == null || b.loanRateBps() < best.loanRateBps()) best = b;
            }
            if (best == null) continue;
            long debt = f.loan();
            if (debt > 0) {
                if (debt > loanRoom(ledger, rules, best)) continue;
                if (best.isPlayer()) {
                    BankProducts p = best.products();
                    long revenue = Math.max(f.lastWeekRevenue(), f.revenueWeek());
                    if (debt > p.autoApproveMax() || p.weeklyInstallment(debt) * BPS > revenue * p.maxInstallmentBps()) continue;
                }
            }
            List<Leg> legs = new ArrayList<>();
            if (debt > 0 && current != null) legs.add(new Leg(best.creditAccountId(), current.creditAccountId(), debt));
            long deposit = Math.max(0, ledger.balance(f.accountId()));
            if (deposit > 0 && current != null && current.active()) {
                legs.add(new Leg(current.accountId(), best.accountId(), Math.min(deposit, Math.max(0, ledger.balance(current.accountId())))));
            }
            legs.removeIf(l -> l.amount() <= 0);
            if (!legs.isEmpty()) {
                TxResult r = ledger.post(TxType.INTERBANK, legs, "firm switch " + f.id(), null, day, day * 24_000L);
                if (r.status() == TxResult.Status.REJECTED) continue;
            }
            String from = f.bankId();
            f.setBank(best.id());
            took.add(best.id());
            events.record(day, "npc_firm_switched_bank", EventVisibility.PUBLIC, f.accountId(), debt, Map.of(
                    "firm", f.id(), "from", from, "to", best.id()));
        }
    }

    /**
     * Dohľad CB raz za 7 dní nad bankami hráčov: rezervy pod povinnou časťou vkladov = verejné upozornenie
     * a strata reputácie; tretie upozornenie po sebe = pokuta 1 % kapitálu do pokladnice sveta. Rezervy v poriadku
     * znížia počet upozornení.
     */
    private void supervise(Ledger ledger, EventJournal events, NpcRules rules, long day) {
        for (NpcBank b : banks) {
            if (!b.isPlayer() || !b.active()) continue;
            long reserves = ledger.balance(b.accountId());
            long required = requiredReserves(ledger, rules, b.id());
            if (reserves >= required) {
                b.setSupervisionStrikes(b.supervisionStrikes() - 1);
                continue;
            }
            b.setSupervisionStrikes(b.supervisionStrikes() + 1);
            b.setReputation(b.reputation() - 3);
            long fine = 0;
            if (b.supervisionStrikes() >= 3) {
                fine = Math.max(0, reserves) / 100;
                if (fine > 0) ledger.transfer(TxType.FEE, b.accountId(), Ledger.TREASURY, fine, "cb fine " + b.id(), null, day, day * 24_000L);
            }
            events.record(day, fine > 0 ? "cb_supervision_fine" : "cb_supervision_warning", EventVisibility.PUBLIC, b.accountId(),
                    fine, Map.of("bank", b.id(), "strikes", Integer.toString(b.supervisionStrikes())));
        }
    }

    // ---------------------------------------------------------------- banka hráča (17, bod 4)

    /** ID banky hráča podľa firmy. */
    public static String playerBankId(String companyId) { return "p" + companyId; }

    /**
     * Zaradí novú banku hráča medzi banky mesta (po založení firmy typu BANK s plnou licenciou). Klientov dostane,
     * až keď otvorí pobočku alebo bankomat. Opakované volanie vráti existujúcu banku.
     */
    public NpcBank addPlayerBank(Ledger ledger, NpcRules rules, String companyId, String owner, String name, long day) {
        NpcBank existing = playerBankOf(companyId);
        if (existing != null) return existing;
        NpcBank b = NpcBank.player(playerBankId(companyId), companyId, owner, name, rules.playerBankReputation);
        banks.add(b);
        for (HouseholdGroup g : groups) g.bankShares().putIfAbsent(b.id(), 0);
        ledger.openCreditAccount(b.creditAccountId(), owner, "bank.player.credit", day);
        return b;
    }

    public NpcBank playerBankOf(String companyId) {
        for (NpcBank b : banks) if (b.isPlayer() && b.companyId().equals(companyId)) return b;
        return null;
    }

    public List<NpcBank> playerBanks() {
        List<NpcBank> out = new ArrayList<>();
        for (NpcBank b : banks) if (b.isPlayer()) out.add(b);
        return out;
    }

    /** Povinné rezervy (nezverejnené): časť všetkých vkladov banky. */
    public long requiredReserves(Ledger ledger, NpcRules rules, String bankId) {
        return allDeposits(ledger, bankId) * rules.reserveRatioBps / BPS;
    }

    /** Koľko ešte banka smie požičať, aby rezervy pokryli povinnú časť vkladov. */
    public long loanRoom(Ledger ledger, NpcRules rules, NpcBank bank) {
        if (Tuning.get("loan.stop", 0) != 0) return 0;
        long reserves = ledger.balance(bank.accountId()) - rules.bankMinCapital;
        return Math.max(0, reserves * BPS / Math.max(1, rules.reserveRatioBps) - allDeposits(ledger, bank.id()));
    }

    /** Úvery banky po firmách (pre prehľad vlastníka). */
    public List<NpcFirm> borrowers(String bankId) {
        List<NpcFirm> out = new ArrayList<>();
        for (NpcFirm f : firms) if (f.active() && f.bankId().equals(bankId) && f.loan() > 0) out.add(f);
        return out;
    }

    /** Odhad cieľa, keby banka mala iné produkty; nič sa neuloží. */
    public int targetClients(Ledger ledger, NpcRules rules, String bankId, BankProducts products) {
        NpcBank b = bank(bankId);
        if (b == null || !b.isPlayer()) return 0;
        BankProducts now = b.products();
        b.setProducts(products);
        try {
            return targetClients(ledger, rules, bankId);
        } finally {
            b.setProducts(now);
        }
    }

    /** Od koľkých bps peňazí domácnosti za týždeň je cena banky vydieračská. */
    private static final double GREED_BPS = 1_000;

    /** Rada, ako pritiahnuť a udržať ľudí: čo zmeniť ({@link #TIP_BRANCH}, {@link #TIP_TRUST} alebo pole produktu), na koľko a k akému počtu domácností to vedie. */
    public record Tip(int field, long value, int clients) {
    }

    public static final int TIP_BRANCH = -1, TIP_TRUST = -2;

    /** Najviac tri zmeny, ktoré pri dnešnom trhu privedú najviac ľudí; každá je prepočítaná rovnako ako skutočné prechody medzi bankami. */
    public List<Tip> tips(Ledger ledger, NpcRules rules, String bankId) {
        NpcBank b = bank(bankId);
        if (b == null || !b.isPlayer() || !b.active()) return List.of();
        int now = targetClients(ledger, rules, bankId);
        BankProducts p = b.products();
        int rate = 0, loan = Integer.MAX_VALUE;
        for (NpcBank o : banks) if (o.active() && o != b) {
            rate = Math.max(rate, o.depositRateBps());
            loan = Math.min(loan, o.loanRateBps());
        }
        List<Tip> out = new ArrayList<>();
        java.util.function.BiConsumer<Integer, Long> test = (f, v) -> out.add(new Tip(f, v, targetClients(ledger, rules, bankId, p.with(f, v))));
        if (p.currentFee() > 0) test.accept(0, p.currentFee() / 2);
        int better = Math.max(p.savingsRateBps(), 0) + Math.max(5, rate / 2);
        test.accept(1, (long) better);
        if (p.savingsMin() > 0) test.accept(2, 0L);
        if (loan != Integer.MAX_VALUE && p.loanRateBps() > loan - 10) test.accept(4, (long) loan - 10);
        int branches = b.branches(), atms = b.atms();
        b.setNetwork(branches + 1, atms);
        out.add(new Tip(TIP_BRANCH, branches + 1, targetClients(ledger, rules, bankId)));
        b.setNetwork(branches, atms);
        int trust = b.reputation();
        if (trust < 80) {
            b.setReputation(80);
            out.add(new Tip(TIP_TRUST, 80, targetClients(ledger, rules, bankId)));
            b.setReputation(trust);
        }
        out.removeIf(t -> t.clients() <= now);
        out.sort((x, y) -> y.clients() - x.clients());
        return List.copyOf(out.subList(0, Math.min(3, out.size())));
    }

    /** Ku koľkým domácnostiam banka so súčasnou ponukou smeruje; ľudia prechádzajú postupne, takže je to odhad cieľa, nie sľub. */
    public int targetClients(Ledger ledger, NpcRules rules, String bankId) {
        int at = -1;
        for (int i = 0; i < banks.size(); i++) if (banks.get(i).id().equals(bankId)) at = i;
        if (at < 0) return 0;
        long sum = 0;
        for (HouseholdGroup g : groups) sum += (long) g.households() * targetShares(rules, g, ledger.balance(g.accountId()))[at];
        return (int) (sum / BPS);
    }

    /**
     * Peniaze ľudí mesta vrátane miezd, ktoré si už odpracovali a čakajú na výplatu. Samotné úspory skáču s každou výplatou
     * a v novom svete sú polovičné, lebo prvá výplata ešte neprišla; podľa nich by bola banka v prvý týždeň za polovicu.
     */
    public long settledHouseholdMoney(Ledger ledger, NpcRules rules, long day) {
        long owed = 0, bill = 0;
        for (NpcFirm f : activeFirms()) {
            owed += f.wagesOwedTotal();
            int[] mix = rules.workerMix[f.sector().ordinal()];
            for (int c = 0; c < mix.length; c++) bill += Math.round(f.workers() * mix[c] / (double) BPS * rules.wage(baseWage, c, f.sector()));
        }
        if (day < rules.wagePeriodDays) owed = Math.max(owed, bill * rules.wagePeriodDays);
        return ledger.householdMoney() + owed;
    }

    public int clients(String bankId) {
        long sum = 0;
        for (HouseholdGroup g : groups) sum += (long) g.households() * g.share(bankId);
        return (int) (sum / BPS);
    }

    /** Banka vymohla od NPC firmy časť dlhu (upomienka): najviac polovicu peňazí na jej účte. Vráti splatenú sumu. */
    public long collectLoan(Ledger ledger, NpcFirm f, long amount, long day) {
        NpcBank b = bank(f.bankId());
        long pay = Math.min(Math.min(amount, f.loan()), Math.max(0, ledger.balance(f.accountId()) / 2));
        if (b == null || pay <= 0) return 0;
        if (!ledger.transfer(TxType.LOAN_REPAYMENT, f.accountId(), b.creditAccountId(), pay, "reminder " + f.id(), null, day, day * 24_000L).ok()) return 0;
        f.reduceLoan(pay);
        return pay;
    }

    public enum LoanDecision { APPROVED, NO_REQUEST, NO_ROOM, FIRM_GONE, REJECTED }

    /** Vlastník schválil žiadosť o úver nad hranicou automatu: úver sa poskytne hneď, ak to rezervy dovolia. */
    public LoanDecision approveLoan(Ledger ledger, EventJournal events, NpcRules rules, String bankId, String firmId, long day) {
        NpcBank bank = bank(bankId);
        LoanRequest req = bank == null ? null : pendingOf(bank, firmId);
        if (req == null) return LoanDecision.NO_REQUEST;
        NpcFirm f = firm(firmId);
        bank.pending().remove(req);
        if (f == null || !f.active() || !f.bankId().equals(bankId)) return LoanDecision.FIRM_GONE;
        long amount = Math.min(req.amount(), loanRoom(ledger, rules, bank));
        if (amount <= 0) return LoanDecision.NO_ROOM;
        TxResult result = ledger.transfer(TxType.LOAN, bank.creditAccountId(), f.accountId(), amount, "loan " + f.id(),
                null, day, day * 24_000L);
        if (!result.ok()) return LoanDecision.NO_ROOM;
        f.addLoan(amount);
        events.record(day, "player_bank_loan", EventVisibility.PRIVATE, bank.accountId(), amount, Map.of(
                "bank", bank.id(), "firm", f.id(), "by", "owner"));
        return LoanDecision.APPROVED;
    }

    public LoanDecision rejectLoan(EventJournal events, String bankId, String firmId, long day) {
        NpcBank bank = bank(bankId);
        LoanRequest req = bank == null ? null : pendingOf(bank, firmId);
        if (req == null) return LoanDecision.NO_REQUEST;
        bank.pending().remove(req);
        events.record(day, "player_bank_loan_rejected", EventVisibility.PRIVATE, bank.accountId(), req.amount(), Map.of(
                "bank", bank.id(), "firm", firmId, "by", "owner"));
        return LoanDecision.REJECTED;
    }

    private static LoanRequest pendingOf(NpcBank bank, String firmId) {
        for (LoanRequest r : bank.pending()) if (r.firmId().equals(firmId)) return r;
        return null;
    }

    /** Časť peňazí domácnosti, ktorú má na sporiacom účte (podľa triedy). */
    static int savingsShareBps(NpcRules rules, HouseholdGroup g) {
        return rules.savingsShareBps[g.householdClass().ordinal()];
    }

    /**
     * Ponuka banky pre skupinu v bázických bodoch za 7 dní: NPC banka = úrok z vkladov; banka hráča = úrok sporiaceho
     * účtu na sporiacej časti (ak domácnosť splní minimálny vklad) mínus poplatok za bežný účet voči peniazom domácnosti.
     */
    double offerBps(NpcRules rules, NpcBank b, HouseholdGroup g, long groupMoney) {
        if (!b.isPlayer()) return b.depositRateBps();
        BankProducts p = b.products();
        long perHousehold = groupMoney / Math.max(1, g.households());
        long savings = perHousehold * savingsShareBps(rules, g) / BPS;
        double rate = savings >= p.savingsMin() ? p.savingsRateBps() * (double) savingsShareBps(rules, g) / BPS : 0;
        double fee = perHousehold <= 0 ? 0 : p.currentFee() * (double) BPS / perHousehold;
        return rate - fee;
    }

    public NpcBank bank(String id) {
        for (NpcBank b : banks) if (b.id().equals(id)) return b;
        return null;
    }

    public NpcFirm firm(String id) {
        for (NpcFirm f : firms) if (f.id().equals(id)) return f;
        return null;
    }

    public List<NpcFirm> activeFirms() {
        List<NpcFirm> out = new ArrayList<>();
        for (NpcFirm f : firms) if (f.active()) out.add(f);
        return out;
    }

    /** Vklady domácností v banke (zostatky skupín × podiel banky). */
    public long deposits(Ledger ledger, String bankId) {
        long sum = 0;
        for (HouseholdGroup g : groups) sum += ledger.balance(g.accountId()) * g.share(bankId) / BPS;
        return sum;
    }

    /** Všetky vklady v banke: domácnosti + účty NPC firiem, ktoré banka vedie (podklad pre povinné rezervy). */
    public long allDeposits(Ledger ledger, String bankId) {
        long sum = deposits(ledger, bankId);
        for (NpcFirm f : firms) if (f.active() && f.bankId().equals(bankId)) sum += Math.max(0, ledger.balance(f.accountId()));
        return sum + clientDeposits.applyAsLong(bankId);
    }

    /** Úvery banky firmám (kladné číslo). */
    public long loans(Ledger ledger, String bankId) {
        NpcBank b = bank(bankId);
        return b == null ? 0 : Math.max(0, -ledger.balance(b.creditAccountId()));
    }

    private long allDeposits(Map<String, Long> cash, String bankId) {
        long sum = 0;
        for (HouseholdGroup g : groups) sum += cash.get(g.accountId()) * g.share(bankId) / BPS;
        for (NpcFirm f : firms) if (f.active() && f.bankId().equals(bankId)) sum += Math.max(0, cash.getOrDefault(f.accountId(), 0L));
        return sum + clientDeposits.applyAsLong(bankId);
    }

    public long householdMoney(Ledger ledger) {
        long sum = 0;
        for (HouseholdGroup g : groups) sum += ledger.balance(g.accountId());
        return sum;
    }

    // ---------------------------------------------------------------- obnova z uloženia

    public void restore(boolean seeded, long lastDay, long nextFirmNo, List<HouseholdGroup> savedGroups, List<NpcFirm> savedFirms,
                        List<NpcBank> savedBanks, List<DaySummary> savedHistory, long[] demand, long[] sold) {
        this.seeded = seeded;
        this.lastProcessedDay = lastDay;
        this.nextFirmNo = Math.max(1, nextFirmNo);
        groups.clear();
        groups.addAll(savedGroups);
        firms.clear();
        firms.addAll(savedFirms);
        banks.clear();
        banks.addAll(savedBanks);
        history.clear();
        history.addAll(savedHistory);
        System.arraycopy(demand, 0, demandWeek, 0, Math.min(demand.length, demandWeek.length));
        System.arraycopy(sold, 0, soldWeek, 0, Math.min(sold.length, soldWeek.length));
    }

    // ---------------------------------------------------------------- denná dávka

    /**
     * Posunie NPC ekonomiku na {@code currentDay}; každý deň spracuje práve raz. Pri vypnutej hre čas nebeží, preto
     * sa nič nedobieha (najviac 1 deň naraz, rovnako ako {@code EconomyState}).
     */
    public int advanceTo(Ledger ledger, EventJournal events, CentralBank cb, NpcRules rules, long currentDay) {
        if (currentDay - lastProcessedDay > 1) lastProcessedDay = currentDay - 1;
        int processed = 0;
        while (lastProcessedDay < currentDay) {
            lastProcessedDay++;
            onNewDay(ledger, events, cb, rules, lastProcessedDay);
            processed++;
        }
        return processed;
    }

    /**
     * Počiatočný kapitál mesta hneď po vzniku sveta. Bez toho by banky prvý herný deň nemali z čoho požičať a ľudia za čo
     * nakupovať (nález z hrania 24. 12.: úver aj kreditná karta v novom svete odmietnuté).
     */
    public boolean seedNow(Ledger ledger, EventJournal events, NpcRules rules, long day) {
        if (seeded) return false;
        registerFirms(ledger, day);
        ensureAccounts(ledger, day);
        shareholderBps = rules.shareholderBps;
        seed(ledger, events, rules, day);
        return seeded;
    }

    public void onNewDay(Ledger ledger, EventJournal events, CentralBank cb, NpcRules rules, long day) {
        lastProcessedDay = Math.max(lastProcessedDay, day);
        bondDebt = bonds.debts();
        bondCash = bonds.unspent();
        registerFirms(ledger, day);
        ensureAccounts(ledger, day);
        shareholderBps = rules.shareholderBps;
        if (!seeded) seed(ledger, events, rules, day);
        Random rnd = new Random(SEED_BASE ^ (day * 0x9E3779B97F4A7C15L));
        Map<String, Long> cash = new HashMap<>();
        for (NpcFirm f : firms) cash.put(f.accountId(), ledger.balance(f.accountId()));
        for (HouseholdGroup g : groups) cash.put(g.accountId(), ledger.balance(g.accountId()));
        for (NpcBank b : banks) cash.put(b.accountId(), ledger.balance(b.accountId()));

        List<NpcFirm> active = activeFirms();
        if (baseWage <= 0) baseWage = rules.baseWage;
        if (school < 0) school = rules.school;
        if (university < 0) university = rules.university;
        if (registry != null) playerJobsNow = registry.npcJobs();
        Labor labor = labor(rules, active);
        double[] fill = labor.fill();
        if (registry != null) {
            long[] wages = new long[Education.values().length];
            int[] free = new int[wages.length];
            for (int i = 0; i < wages.length; i++) {
                wages[i] = marketWage(rules, i, null);
                free[i] = freeWorkers(i);
            }
            registry.setLabor(wages, free);
        }
        Map<NpcFirm, Double> paidRatio = payWages(ledger, events, rules, active, labor, cash, day);

        // Kapacita firiem dnes.
        Map<NpcFirm, Long> capacity = new LinkedHashMap<>();
        for (NpcFirm f : active) {
            double noise = 1 + (rnd.nextDouble() * 2 - 1) * noiseFor(f.style());
            double eff = effectiveWorkers(rules, f, fill) * paidRatio.getOrDefault(f, 1.0);
            capacity.put(f, Math.max(0, Math.round(eff * boost(rules, f) * rules.productivity[f.sector().ordinal()] * noise * (BPS - workStop.getAsInt()) / BPS
                    * (BPS - Math.min(BPS, Tuning.get("city.sick", 0))) / BPS)));
            if (Tuning.get("closed|" + f.id(), 0) != 0) capacity.put(f, 0L);
        }
        int[] index = new int[Sector.values().length];
        for (Sector s : Sector.values()) index[s.ordinal()] = Math.max(1, market.priceIndexBps(city, s, day));

        // Dopyt domácností a nákupy.
        Map<NpcFirm, Long> rawDemand = new HashMap<>();
        long[] sectorDemand = new long[Sector.values().length];
        long[] sectorSold = new long[Sector.values().length];
        Map<HouseholdGroup, long[]> wanted = householdDemand(rules, capacity, index, cash, day);
        Map<HouseholdGroup, long[]> needed = new LinkedHashMap<>();
        wanted.forEach((g, u) -> needed.put(g, u.clone()));
        List<Leg> sales = new ArrayList<>();
        Map<HouseholdGroup, Long> spent = new HashMap<>();
        Map<HouseholdGroup, long[]> boughtUnits = new HashMap<>();
        ShopPort.Live live = shops.live();
        for (HouseholdGroup g : groups) {
            long[] got = live.units().get(g.accountId());
            if (got == null) continue;
            boughtUnits.put(g, got.clone());
            spent.merge(g, live.spent().getOrDefault(g.accountId(), 0L), Long::sum);
            long[] w = wanted.get(g);
            for (int i = 0; i < w.length; i++) w[i] = Math.max(0, w[i] - got[i]);
        }
        for (Sector s : Sector.values()) {
            if (!s.consumer()) continue;
            long already = 0;
            for (long[] u : live.units().values()) already += u[s.ordinal()];
            long demand = 0;
            for (long[] w : wanted.values()) demand += w[s.ordinal()];
            sectorDemand[s.ordinal()] = demand + already;
            // Najprv predajne hráčov (celé kusy za celé eurá), zvyšok dopytu ide k NPC firmám.
            long shopUnits = shopping(rules, s, 1 - live.covered(), wanted, capacity, index, cash, spent, boughtUnits, sales, rnd);
            long[] byClass = classDemand(wanted, s);
            Map<NpcFirm, Long> sold = allocate(rules, s, byClass, capacity, index, rawDemand);
            long soldUnits = 0;
            double revenue = 0;
            for (Map.Entry<NpcFirm, Long> e : sold.entrySet()) {
                soldUnits += e.getValue();
                revenue += e.getValue() * effectivePrice(e.getKey(), index) / (double) BPS;
            }
            sectorSold[s.ordinal()] = soldUnits + shopUnits + already;
            long rest = byClass[0] + byClass[1] + byClass[2];
            if (rest == 0 || soldUnits == 0) continue;
            double fulfilled = soldUnits / (double) rest;
            double avgPaid = revenue / soldUnits; // zlatých za stotinu jednotky
            long total = 0;
            for (Map.Entry<HouseholdGroup, long[]> e : wanted.entrySet()) {
                HouseholdGroup g = e.getKey();
                long units = Math.round(e.getValue()[s.ordinal()] * fulfilled);
                long pay = Math.min(cash.get(g.accountId()), Math.round(units * avgPaid));
                if (pay <= 0) continue;
                cash.merge(g.accountId(), -pay, Long::sum);
                spent.merge(g, pay, Long::sum);
                boughtUnits.computeIfAbsent(g, k -> new long[Sector.values().length])[s.ordinal()] += units;
                sales.add(new Leg(g.accountId(), clearingAccountId(), pay));
                total += pay;
            }
            List<NpcFirm> sellers = new ArrayList<>(sold.keySet());
            double[] weights = new double[sellers.size()];
            for (int i = 0; i < sellers.size(); i++) weights[i] = sold.get(sellers.get(i)) * (double) effectivePrice(sellers.get(i), index);
            long[] receipts = apportion(total, weights);
            for (int i = 0; i < sellers.size(); i++) {
                if (receipts[i] <= 0) continue;
                NpcFirm f = sellers.get(i);
                cash.merge(f.accountId(), receipts[i], Long::sum);
                f.addRevenue(receipts[i]);
                sales.add(new Leg(clearingAccountId(), f.accountId(), receipts[i]));
            }
            market.reportConsumption(city, s, soldUnits, total, day);
        }
        post(ledger, events, TxType.NPC_SALES, sales, "npc sales", day);

        // Suroviny: remeslá a stavby kupujú od baníctva (kov, kameň).
        long inputDemand = 0;
        Map<NpcFirm, Long> inputUnits = new LinkedHashMap<>();
        for (NpcFirm f : active) {
            int inputBps = rules.inputBps(f.sector());
            if (inputBps <= 0) continue;
            long sold = soldOf(f, rawDemand, capacity);
            long need = sold * inputBps / BPS * demandShock.applyAsInt(Sector.MINING) / BPS;
            inputUnits.put(f, need);
            inputDemand += need;
        }
        sectorDemand[Sector.MINING.ordinal()] = inputDemand;
        Map<NpcFirm, Long> minerSold = allocate(rules, Sector.MINING, new long[]{inputDemand}, capacity, index, rawDemand);
        long minedUnits = 0;
        double minedValue = 0;
        for (Map.Entry<NpcFirm, Long> e : minerSold.entrySet()) {
            minedUnits += e.getValue();
            minedValue += e.getValue() * effectivePrice(e.getKey(), index) / (double) BPS;
        }
        sectorSold[Sector.MINING.ordinal()] = minedUnits;
        if (minedUnits > 0 && inputDemand > 0) {
            List<Leg> inputs = new ArrayList<>();
            double fulfilled = minedUnits / (double) inputDemand;
            double avg = minedValue / minedUnits;
            long total = 0;
            for (Map.Entry<NpcFirm, Long> e : inputUnits.entrySet()) {
                NpcFirm buyer = e.getKey();
                long pay = Math.min(cash.get(buyer.accountId()), Math.round(e.getValue() * fulfilled * avg));
                if (pay <= 0) continue;
                cash.merge(buyer.accountId(), -pay, Long::sum);
                buyer.addCost(pay);
                inputs.add(new Leg(buyer.accountId(), clearingAccountId(), pay));
                total += pay;
            }
            List<NpcFirm> sellers = new ArrayList<>(minerSold.keySet());
            double[] weights = new double[sellers.size()];
            for (int i = 0; i < sellers.size(); i++) weights[i] = minerSold.get(sellers.get(i)) * (double) effectivePrice(sellers.get(i), index);
            long[] receipts = apportion(total, weights);
            for (int i = 0; i < sellers.size(); i++) {
                if (receipts[i] <= 0) continue;
                cash.merge(sellers.get(i).accountId(), receipts[i], Long::sum);
                sellers.get(i).addRevenue(receipts[i]);
                inputs.add(new Leg(clearingAccountId(), sellers.get(i).accountId(), receipts[i]));
            }
            post(ledger, events, TxType.NPC_INPUTS, inputs, "npc inputs", day);
        }

        // Štatistika dňa a prispôsobenie firiem.
        for (Sector s : Sector.values()) {
            demandWeek[s.ordinal()] += sectorDemand[s.ordinal()];
            soldWeek[s.ordinal()] += sectorSold[s.ordinal()];
        }
        for (NpcFirm f : active) {
            long raw = rawDemand.getOrDefault(f, 0L);
            f.setDay(raw, soldOf(f, rawDemand, capacity), capacity.getOrDefault(f, 0L));
        }
        adaptFirms(rules, active, fill, paidRatio, rnd);
        recordGroups(rules, labor, needed, boughtUnits, spent);
        shiftBankShares(ledger, events, cb, rules, day);

        if (day % 7 == 0) {
            laborWeek(ledger, events, cb, rules, day);
            weekly(ledger, events, cb, rules, day);
            householdLoans(ledger, events, rules, day);
        }
        recordDay(ledger, events, rules, day, fill);
    }

    // ---------------------------------------------------------------- účty a počiatočný stav

    /**
     * Zapíše NPC firmy do registra mesta (raz). Firma, ktorá už má peniaze na starom účte {@code company:<id>},
     * ostane mimo registra, aby sa peniaze nestratili.
     */
    private void registerFirms(Ledger ledger, long day) {
        if (registry == null) return;
        for (NpcFirm f : firms) {
            if (!f.active() || !f.companyId().isEmpty()) continue;
            if (ledger.account(f.accountId()) != null && ledger.balance(f.accountId()) != 0) continue;
            register(f, day);
        }
    }

    private void register(NpcFirm f, long day) {
        String base = NpcNames.registryName(f);
        CompanyResult r = registry.registerNpc(base, NpcNames.companyType(f), f.founding() ? LegalForm.JOINT_STOCK : LegalForm.LLC,
                "npc:" + city, city, day);
        if (!r.ok()) r = registry.registerNpc(base + " " + f.id().replace("new_", ""), NpcNames.companyType(f), LegalForm.LLC,
                "npc:" + city, city, day);
        if (r.ok() && r.company() != null) f.setCompanyId(r.company().id());
    }

    private void ensureAccounts(Ledger ledger, long day) {
        ledger.openAccount(clearingAccountId(), AccountKind.HOUSEHOLD, "", "npc.clearing", day);
        for (HouseholdGroup g : groups) ledger.openAccount(g.accountId(), AccountKind.HOUSEHOLD, "", "npc.group." + g.key(), day);
        for (NpcBank b : banks) {
            ledger.openAccount(b.accountId(), AccountKind.BANK, "", b.nameKey(), day);
            ledger.openCreditAccount(b.creditAccountId(), "", b.nameKey() + ".credit", day);
        }
        for (NpcFirm f : firms) ledger.openAccount(f.accountId(), AccountKind.COMPANY, "", f.nameKey(), day);
    }

    /** Raz za život sveta: počiatočné úspory domácností, kapitál firiem a bánk (nové peniaze od CB, verejne zapísané). */
    private void seed(Ledger ledger, EventJournal events, NpcRules rules, long day) {
        List<Leg> legs = new ArrayList<>();
        long total = 0;
        for (HouseholdGroup g : groups) {
            long amount = (long) g.households() * rules.seedSavings[g.education().ordinal()];
            // Časť úspor sú peniaze z úverov bánk: v obehu je rovnako peňazí, ale banky majú komu požičiavať.
            long borrowed = banks.isEmpty() ? 0 : amount * rules.householdLoanBps / BPS;
            long left = borrowed;
            for (int i = 0; i < banks.size() && borrowed > 0; i++) {
                NpcBank b = banks.get(i);
                long part = i == banks.size() - 1 ? left : Math.min(left, borrowed * g.share(b.id()) / BPS);
                if (part <= 0) continue;
                legs.add(new Leg(b.creditAccountId(), g.accountId(), part));
                g.loans().merge(b.id(), part, Long::sum);
                left -= part;
            }
            if (amount - borrowed > 0) legs.add(new Leg(Ledger.ISSUANCE, g.accountId(), amount - borrowed));
            total += amount;
        }
        for (NpcRules.FirmDefaults fd : rules.firms) {
            NpcFirm f = firm(fd.id());
            if (f != null && fd.capital() > 0) {
                legs.add(new Leg(Ledger.ISSUANCE, f.accountId(), fd.capital()));
                total += fd.capital();
            }
        }
        for (NpcBank b : banks) {
            if (b.targetCapital() > 0) {
                legs.add(new Leg(Ledger.ISSUANCE, b.accountId(), b.targetCapital()));
                total += b.targetCapital();
            }
        }
        TxResult result = ledger.post(TxType.NPC_SEED, legs, "npc seed " + city, "npc-seed:" + city, day, day * 24_000L);
        seeded = result.status() != TxResult.Status.REJECTED;
        events.record(day, "npc_city_founded", EventVisibility.PUBLIC, city, total, Map.of(
                "households", Integer.toString(rules.totalHouseholds()), "firms", Integer.toString(firms.size()),
                "banks", Integer.toString(banks.size())));
    }

    /** Úvery domácností spolu (pre prehľad banky a mesta). */
    public long householdLoans(String bankId) {
        long sum = 0;
        for (HouseholdGroup g : groups) sum += g.loan(bankId);
        return sum;
    }

    /**
     * Raz za 7 dní: úver domácností rastie s mzdami mesta a sťahuje sa za bankou, v ktorej má skupina účet
     * (refinancovanie). Nový úver sú nové peniaze banky, splátka ich ruší na jej úverovom účte.
     */
    private void householdLoans(Ledger ledger, EventJournal events, NpcRules rules, long day) {
        if (rules.householdLoanBps <= 0) return;
        List<Leg> up = new ArrayList<>(), down = new ArrayList<>();
        Map<String, Long> room = new HashMap<>();
        for (HouseholdGroup g : groups) {
            long seedLoan = (long) g.households() * rules.seedSavings[g.education().ordinal()] * rules.householdLoanBps / BPS;
            // Úver s mzdami rastie, pri poklese miezd ostáva: splácanie v zlých časoch by z mesta sťahovalo peniaze.
            long target = Math.max(g.loanTotal(), Math.round(seedLoan * (rules.householdLoanTargetBps / (double) BPS) * (baseWage > 0 ? baseWage : rules.baseWage) / Math.max(1, rules.baseWage)));
            long money = ledger.balance(g.accountId()), net = 0;
            for (NpcBank b : banks) {
                long have = g.loan(b.id());
                long want = b.active() ? target * g.share(b.id()) / BPS : 0;
                long step = (want - have) * rules.householdLoanStepBps / BPS;
                if (Math.abs(want - have) < 50) step = want - have;
                if (!b.active() && have > 0) step = -have;
                if (step > 0) {
                    // Banka požičia len toľko, koľko jej dovolia rezervy; inak by ju odliv vkladov položil.
                    long left = room.computeIfAbsent(b.id(), id -> Math.max(0, (ledger.balance(b.accountId()) - rules.bankMinCapital) * BPS / Math.max(1, rules.reserveRatioBps)
                            - allDeposits(ledger, b.id())));
                    step = Math.min(step, left);
                    room.put(b.id(), left - step);
                }
                if (step > 0) {
                    up.add(new Leg(b.creditAccountId(), g.accountId(), step));
                    g.loans().merge(b.id(), step, Long::sum);
                    net += step;
                } else if (step < 0 && money + net + step >= 0) {
                    down.add(new Leg(g.accountId(), b.creditAccountId(), -step));
                    g.loans().merge(b.id(), step, Long::sum);
                    net += step;
                }
            }
        }
        up.addAll(down);
        post(ledger, events, TxType.LOAN, up, "household loans", day);
    }

    private void setInitialShares(NpcRules rules, HouseholdGroup g) {
        int[] target = targetShares(rules, g);
        g.bankShares().clear();
        for (int i = 0; i < banks.size(); i++) g.bankShares().put(banks.get(i).id(), target[i]);
    }

    // ---------------------------------------------------------------- práca a mzdy

    /**
     * Trh práce dňa. Ľudia najprv obsadia miesta svojho stupňa; kto ostane, berie voľné miesto o stupeň nižšie
     * (vzdelanejší skôr). Miesto vyššieho stupňa človek s nižším vzdelaním nezvládne. Firmy hráčov majú prednosť:
     * ľudí si vybrali menovite a platia im dohodnutú mzdu.
     */
    private Labor labor(NpcRules rules, List<NpcFirm> active) {
        int n = Education.values().length;
        double[] supply = new double[n], firms = new double[n], free = new double[n], fill = new double[n];
        double[][] placed = new double[n][n], atPlayers = new double[n][n];
        for (HouseholdGroup g : groups) supply[g.education().ordinal()] += g.households();
        for (NpcFirm f : active) {
            int[] mix = rules.workerMix[f.sector().ordinal()];
            for (int j = 0; j < n; j++) firms[j] += f.workers() * mix[j] / (double) BPS;
        }
        int[] players = playerJobsNow != null ? playerJobsNow : playerJobs.get();
        double[] open = new double[n], openPlayers = new double[n];
        for (int j = 0; j < n; j++) {
            free[j] = supply[j];
            openPlayers[j] = j < players.length ? Math.max(0, players[j]) : 0;
            open[j] = firms[j];
        }
        // Časť ľudí je vždy medzi dvoma miestami (hľadajú, sťahujú sa): firmy mesta ich neobsadia, hráč ich najať môže.
        double[] between = new double[n];
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 1) {
                for (int e = 0; e < n; e++) {
                    between[e] = Math.min(free[e], supply[e] * rules.frictionalBps / BPS);
                    free[e] -= between[e];
                }
            }
            double[] jobs = pass == 0 ? openPlayers : open;
            double[][] into = pass == 0 ? atPlayers : placed;
            for (int round = 0; round < 2; round++) {
                for (int e = n - 1; e >= 0; e--) {
                    for (int j = round == 0 ? e : e - 1; j >= (round == 0 ? e : 0) && free[e] > 0; j--) {
                        double take = Math.min(free[e], jobs[j]);
                        if (take <= 0) continue;
                        into[e][j] += take;
                        free[e] -= take;
                        jobs[j] -= take;
                    }
                }
            }
        }
        for (int j = 0; j < n; j++) fill[j] = firms[j] <= 0 ? 1 : Math.min(1, (firms[j] - open[j]) / firms[j]);
        for (int e = 0; e < n; e++) free[e] += between[e];
        System.arraycopy(free, 0, idle, 0, n);
        System.arraycopy(supply, 0, supplyNow, 0, n);
        return new Labor(fill, placed, atPlayers, supply, free);
    }

    private static double effectiveWorkers(NpcRules rules, NpcFirm f, double[] fill) {
        int[] mix = rules.workerMix[f.sector().ordinal()];
        double eff = 0;
        for (int c = 0; c < mix.length; c++) eff += f.workers() * mix[c] / (double) BPS * fill[c];
        return eff;
    }

    /**
     * Mzdy: každý deň sa odpracované mzdy pripíšu firme ako záväzok, vyplácajú sa raz za {@link NpcRules#wagePeriodDays}
     * dní (predvolene týždenne). Firma, ktorá na výplatu nemá, si požičia; čo nevyplatí, prepadne
     * a ľudia odídu (pomer vyplatenia ide do prispôsobenia firiem).
     */
    private Map<NpcFirm, Double> payWages(Ledger ledger, EventJournal events, NpcRules rules, List<NpcFirm> active,
                                          Labor labor, Map<String, Long> cash, long day) {
        double[] fill = labor.fill();
        Map<NpcFirm, Double> paidRatio = new HashMap<>();
        boolean payday = rules.wagePeriodDays <= 1 || day % rules.wagePeriodDays == 0;
        double[] payroll = new double[Education.values().length];
        List<Leg> legs = new ArrayList<>();
        long totalPaid = 0;
        for (NpcFirm f : active) {
            int[] mix = rules.workerMix[f.sector().ordinal()];
            long[] owed = f.wagesOwed();
            for (int c = 0; c < mix.length; c++) owed[c] += Math.round(f.workers() * mix[c] / (double) BPS * fill[c] * rules.wage(baseWage, c, f.sector()));
            long due = f.wagesOwedTotal();
            if (due <= 0) continue;
            // Firma si požičia včas, aby na výplatu mala (najviac na 7 dní miezd dopredu).
            long weekBill = Math.max(due, due * rules.wagePeriodDays / Math.max(1, daysSincePayday(rules, day)));
            if (cash.get(f.accountId()) < due) borrow(ledger, events, rules, f, weekBill - cash.get(f.accountId()), cash, day);
            long available = cash.get(f.accountId());
            if (!payday) {
                paidRatio.put(f, Math.min(1.0, available / (double) due));
                continue;
            }
            long paid = Math.min(available, due);
            double ratio = paid / (double) due;
            paidRatio.put(f, ratio);
            for (int c = 0; c < mix.length; c++) {
                payroll[c] += owed[c] * ratio;
                owed[c] = 0;
            }
            if (paid <= 0) continue;
            cash.merge(f.accountId(), -paid, Long::sum);
            f.addCost(paid);
            legs.add(new Leg(f.accountId(), clearingAccountId(), paid));
            totalPaid += paid;
        }
        if (totalPaid == 0) return paidRatio;
        // Mzdy za miesta stupňa dostanú ľudia, ktorí na nich pracujú (aj vzdelanejší, ktorí vzali horšiu prácu);
        // v rámci vzdelania sa delia medzi skupiny podľa počtu domácností.
        long[] perLevel = apportion(totalPaid, payroll);
        Map<HouseholdGroup, Long> pay = new LinkedHashMap<>();
        for (int j = 0; j < perLevel.length; j++) {
            if (perLevel[j] <= 0) continue;
            List<HouseholdGroup> members = new ArrayList<>();
            List<Double> weights = new ArrayList<>();
            for (HouseholdGroup g : groups) {
                int e = g.education().ordinal();
                double w = labor.supply()[e] <= 0 ? 0 : labor.placed()[e][j] * g.households() / labor.supply()[e];
                if (w <= 0) continue;
                members.add(g);
                weights.add(w);
            }
            if (members.isEmpty()) {
                for (HouseholdGroup g : groups) if (g.education().ordinal() == j) {
                    members.add(g);
                    weights.add((double) g.households() + 1);
                }
            }
            double[] w = new double[members.size()];
            for (int i = 0; i < w.length; i++) w[i] = weights.get(i);
            long[] split = apportion(perLevel[j], w);
            for (int i = 0; i < split.length; i++) if (split[i] > 0) pay.merge(members.get(i), split[i], Long::sum);
        }
        pay.forEach((g, amount) -> {
            cash.merge(g.accountId(), amount, Long::sum);
            legs.add(new Leg(clearingAccountId(), g.accountId(), amount));
        });
        post(ledger, events, TxType.WAGE, legs, "npc wages", day);
        return paidRatio;
    }

    private static long daysSincePayday(NpcRules rules, long day) {
        if (rules.wagePeriodDays <= 1) return 1;
        long d = day % rules.wagePeriodDays;
        return d == 0 ? rules.wagePeriodDays : d;
    }

    /**
     * Úver od banky firmy. Banka požičiava z vkladov (úver vytvorí nové peniaze na účte firmy), no len kým jej rezervy
     * pokrývajú povinnú časť všetkých vkladov vrátane nového úveru. Firma má limit podľa mzdových nákladov.
     */
    private void borrow(Ledger ledger, EventJournal events, NpcRules rules, NpcFirm f, long wanted, Map<String, Long> cash, long day) {
        NpcBank bank = bank(f.bankId());
        if (bank == null || !bank.active() || wanted <= 0 || f.distress() >= 2) return;
        long limit = Math.round(rules.wagePerWorker(baseWage > 0 ? baseWage : rules.baseWage, f.sector()) * Math.max(1, f.workers()) * rules.maxLoanDays);
        long reserves = cash.getOrDefault(bank.accountId(), 0L) - rules.bankMinCapital;
        long room = reserves * BPS / Math.max(1, rules.reserveRatioBps) - allDeposits(cash, bank.id());
        long amount = Math.min(wanted, Math.min(limit - f.loan(), room));
        // Koľko najviac požičia, určil majiteľ; firma s väčšou chuťou dostane len toľko.
        if (bank.isPlayer()) amount = Math.min(amount, bank.products().autoApproveMax());
        if (amount <= 0) return;
        if (bank.isPlayer() && !autoApprove(rules, bank, f, amount, events, day)) return;
        TxResult result = ledger.transfer(TxType.LOAN, bank.creditAccountId(), f.accountId(), amount, "npc loan " + f.id(),
                null, day, day * 24_000L);
        if (!result.ok()) return;
        f.addLoan(amount);
        cash.merge(f.accountId(), amount, Long::sum);
        events.record(day, "npc_firm_loan", EventVisibility.PRIVATE, f.accountId(), amount, Map.of("bank", bank.id()));
        if (bank.isPlayer()) events.record(day, "player_bank_loan", EventVisibility.PRIVATE, bank.accountId(), amount, Map.of(
                "bank", bank.id(), "firm", f.id(), "by", "auto"));
    }

    /**
     * Automat schvaľovania banky hráča (12, bod 3): úver schváli, ak týždenná splátka celého dlhu nepresiahne zvolenú
     * časť týždenných tržieb firmy. Majiteľ jednotlivé žiadosti nerieši (docs/economy/60).
     */
    private boolean autoApprove(NpcRules rules, NpcBank bank, NpcFirm f, long amount, EventJournal events, long day) {
        BankProducts p = bank.products();
        long revenue = Math.max(f.lastWeekRevenue(), f.revenueWeek());
        long installment = p.weeklyInstallment(f.loan() + amount);
        if (installment * BPS > revenue * p.maxInstallmentBps()) {
            if (day % 7 == 0) events.record(day, "player_bank_loan_declined", EventVisibility.PRIVATE, bank.accountId(), amount,
                    Map.of("bank", bank.id(), "firm", f.id(), "installment", Long.toString(installment)));
            return false;
        }
        return true;
    }

    // ---------------------------------------------------------------- dopyt a trh

    private Map<HouseholdGroup, long[]> householdDemand(NpcRules rules, Map<NpcFirm, Long> capacity, int[] index, Map<String, Long> cash,
                                                        long day) {
        // Výplata je raz za týždeň: domácnosť si peniaze rozloží do ďalšej výplaty, aby jej nedošli pred koncom týždňa.
        long daysLeft = rules.wagePeriodDays <= 1 ? 1 : rules.wagePeriodDays - day % rules.wagePeriodDays;
        Map<HouseholdGroup, long[]> out = new LinkedHashMap<>();
        Sector[] priority = {Sector.FOOD, Sector.HOUSING, Sector.CRAFTS};
        long[] price = new long[Sector.values().length];
        for (Sector s : Sector.values()) price[s.ordinal()] = avgPrice(s, capacity, index);
        for (HouseholdGroup g : groups) {
            long[] units = new long[Sector.values().length];
            int c = g.householdClass().ordinal();
            int t = g.temperament().ordinal();
            long budget = cash.get(g.accountId()) / Math.max(1, daysLeft);
            for (Sector s : priority) {
                if (price[s.ordinal()] <= 0) continue;
                long want = (long) g.households() * rules.needs[c][s.ordinal()];
                if (s == Sector.CRAFTS) {
                    want = want * rules.craftsNeedBps[t] / BPS;
                    // Z úspor nad rezervu (toľko, koľko domácnosť minie za rezervné týždne) ide časť denne na remeslá a služby.
                    long reserve = (long) g.households() * rules.wage(baseWage, g.education().ordinal(), null) * rules.wagePeriodDays * rules.reserveWeeks;
                    long extraMoney = Math.min(budget, Math.max(0, cash.get(g.accountId()) - reserve) * rules.wealthSpendBps[t] / BPS);
                    want += extraMoney * BPS / price[s.ordinal()];
                }
                want = want * demandShock.applyAsInt(s) / BPS * Math.max(0, BPS - Tuning.get("city.slump", 0)) / BPS;
                long cost = ceilDiv(want * price[s.ordinal()], BPS);
                if (cost > budget) {
                    want = budget * BPS / price[s.ordinal()];
                    cost = want * price[s.ordinal()] / BPS;
                }
                units[s.ordinal()] = Math.max(0, want);
                budget -= cost;
            }
            out.put(g, units);
        }
        return out;
    }

    /** Dopyt po tovare sektora na deň {@code day} pre predaj naživo; nič nemení. */
    public Crowd crowd(Ledger ledger, NpcRules rules, Sector s, long day) {
        Map<String, Long> cash = new HashMap<>();
        for (HouseholdGroup g : groups) cash.put(g.accountId(), ledger.balance(g.accountId()));
        Map<NpcFirm, Long> capacity = new LinkedHashMap<>();
        for (NpcFirm f : activeFirms()) capacity.put(f, f.capacityToday());
        int[] index = new int[Sector.values().length];
        for (Sector x : Sector.values()) index[x.ordinal()] = Math.max(1, market.priceIndexBps(city, x, day));
        long avg = avgPrice(s, capacity, index);
        if (avg <= 0) return Crowd.NONE;
        long[] demand = classDemand(householdDemand(rules, capacity, index, cash, day), s);
        double[] want = new double[demand.length], rivals = new double[demand.length];
        for (HouseholdClass c : HouseholdClass.values()) {
            want[c.ordinal()] = demand[c.ordinal()];
            for (NpcFirm f : capacity.keySet()) if (f.sector() == s) rivals[c.ordinal()] += pull(rules, f, c, avg, index);
        }
        return new Crowd(avg, want, rivals);
    }

    /** Kto z triedy príde k pultu a má na zaplatenie; väčšie skupiny chodia častejšie. {@code null} = nikto nemá dosť. */
    public HouseholdGroup payer(Ledger ledger, HouseholdClass c, long price, Random rnd) {
        long homes = 0;
        for (HouseholdGroup g : groups) if (g.householdClass() == c && ledger.balance(g.accountId()) >= price) homes += g.households();
        if (homes <= 0) return null;
        long at = (long) (rnd.nextDouble() * homes);
        for (HouseholdGroup g : groups) {
            if (g.householdClass() != c || ledger.balance(g.accountId()) < price) continue;
            at -= g.households();
            if (at < 0) return g;
        }
        return null;
    }

    /** Dopyt sektora podľa tried domácností. */
    private static long[] classDemand(Map<HouseholdGroup, long[]> wanted, Sector s) {
        long[] out = new long[HouseholdClass.values().length];
        wanted.forEach((g, u) -> out[g.householdClass().ordinal()] += u[s.ordinal()]);
        return out;
    }

    /** Váha NPC firmy pri výbere triedy; suroviny kupujú remeslá len podľa ceny. */
    private double pull(NpcRules rules, NpcFirm f, HouseholdClass c, double avg, int[] index) {
        double ratio = effectivePrice(f, index) / Math.max(1, avg);
        if (!f.sector().consumer()) return Math.sqrt(Math.max(1, f.workers())) * Math.pow(1 / Math.max(0.01, ratio), rules.priceElasticity);
        return Math.max(1e-6, Appeal.weight(c, shops.traits(f), Math.max(1, f.workers()), ratio) * (BPS + Tuning.get("crowd|" + f.id(), 0)) / BPS);
    }

    /**
     * Nákupy v predajniach hráčov. Každá trieda rozdelí svoj dopyt medzi predajne a NPC firmy podľa {@link Appeal}; predajňa
     * predá najviac toľko, koľko má na pulte a koľko stihnú predavači. Zníži {@code wanted} o nakúpené a o minuté peniaze.
     *
     * @return predané množstvo v stotinách jednotky
     */
    private long shopping(NpcRules rules, Sector s, double open, Map<HouseholdGroup, long[]> wanted, Map<NpcFirm, Long> capacity, int[] index,
                          Map<String, Long> cash, Map<HouseholdGroup, Long> spent, Map<HouseholdGroup, long[]> boughtUnits,
                          List<Leg> sales, Random rnd) {
        long avg = avgPrice(s, capacity, index);
        if (avg <= 0 || open <= 0) return 0;
        List<Storefront> fronts = shops.open(s, avg);
        if (fronts.isEmpty()) return 0;
        long[] demand = classDemand(wanted, s);
        HouseholdClass[] classes = HouseholdClass.values();
        // Záujem o každú predajňu.
        for (HouseholdClass c : classes) {
            int k = c.ordinal();
            double npc = 0;
            for (NpcFirm f : capacity.keySet()) if (f.sector() == s) npc += pull(rules, f, c, avg, index);
            double[] w = new double[fronts.size()];
            double all = npc;
            for (int i = 0; i < w.length; i++) {
                Storefront f = fronts.get(i);
                w[i] = Appeal.weight(c, f.traits, f.size, ratio(f, avg));
                all += w[i];
            }
            if (all <= 0) continue;
            for (int i = 0; i < w.length; i++) {
                Storefront f = fronts.get(i);
                double usual = Appeal.weight(c, f.traits, f.size, Math.min(1, ratio(f, avg)));
                f.wanted[k] = whole(open * demand[k] * w[i] / all / f.unit, rnd);
                f.visitors[k] = Math.max(f.wanted[k], (int) Math.round(open * demand[k] * usual / (all - w[i] + usual) / f.unit));
            }
        }
        // Predaj po kusoch: keď tovar alebo predavači nestačia, dostane sa na každú triedu pomerne.
        long[] units = new long[classes.length];
        long[] money = new long[classes.length];
        for (Storefront f : fronts) {
            int asked = f.wanted[0] + f.wanted[1] + f.wanted[2];
            // Kapacita predavačov je v nákupoch: drahší (väčší) tovar jej minie viac, inak by torty vyniesli trikrát viac než chlieb.
            int can = Math.min(asked, Math.min(f.stock, f.till.left / f.unit));
            if (can <= 0) continue;
            long[] split = apportion(can, toDoubles(f.wanted));
            for (int k = 0; k < split.length; k++) {
                long budget = demand[k] * avg / BPS - money[k];
                int n = (int) Math.max(0, Math.min(split[k], Math.min(budget / f.price, (demand[k] - units[k]) / f.unit)));
                long pay = n * f.price;
                if (n == 0 || !charge(classes[k], s, wanted, pay, cash, spent, sales)) continue;
                f.bought[k] = n;
                f.till.left -= n * f.unit;
                units[k] += (long) n * f.unit;
                money[k] += pay;
                sales.add(new Leg(clearingAccountId(), f.account, pay));
            }
        }
        // Zvyšok dopytu pre NPC firmy: čo ešte treba a na čo ešte ostali peniaze.
        long sum = 0;
        for (Map.Entry<HouseholdGroup, long[]> e : wanted.entrySet()) {
            int k = e.getKey().householdClass().ordinal();
            if (units[k] == 0) continue;
            long w = e.getValue()[s.ordinal()];
            double left = Math.min(demand[k] - units[k], (demand[k] * (double) avg / BPS - money[k]) * BPS / avg) / demand[k];
            e.getValue()[s.ordinal()] = (long) (w * Math.max(0, left));
            boughtUnits.computeIfAbsent(e.getKey(), g -> new long[Sector.values().length])[s.ordinal()] += units[k] * w / demand[k];
        }
        for (long u : units) sum += u;
        return sum;
    }

    private static double ratio(Storefront f, long avg) { return f.price * (double) BPS / (avg * (double) f.unit); }

    /** Celé kusy: zvyšok rozhodne náhoda, aby aj malý záujem občas znamenal zákazníka. */
    private static int whole(double v, Random rnd) { return (int) Math.floor(v + rnd.nextDouble()); }

    /** Stiahne sumu od skupín triedy podľa ich dopytu; {@code false} a nič, ak spolu nemajú dosť. */
    private boolean charge(HouseholdClass c, Sector s, Map<HouseholdGroup, long[]> wanted, long pay, Map<String, Long> cash,
                           Map<HouseholdGroup, Long> spent, List<Leg> sales) {
        List<HouseholdGroup> members = new ArrayList<>();
        for (HouseholdGroup g : wanted.keySet()) if (g.householdClass() == c && wanted.get(g)[s.ordinal()] > 0) members.add(g);
        double[] w = new double[members.size()];
        for (int i = 0; i < w.length; i++) w[i] = wanted.get(members.get(i))[s.ordinal()];
        if (w.length == 0) return false;
        long[] split = apportion(pay, w);
        for (int i = 0; i < w.length; i++) if (cash.get(members.get(i).accountId()) < split[i]) return false;
        for (int i = 0; i < w.length; i++) {
            if (split[i] <= 0) continue;
            cash.merge(members.get(i).accountId(), -split[i], Long::sum);
            spent.merge(members.get(i), split[i], Long::sum);
            sales.add(new Leg(members.get(i).accountId(), clearingAccountId(), split[i]));
        }
        return true;
    }

    /**
     * Rozdelí dopyt sektora (podľa tried) medzi firmy podľa toho, čo ponúkajú a za koľko (trhové podiely, nie víťaz berie
     * všetko). Do {@code rawDemand} zapíše nekrátený dopyt po firme (podklad pre nábor).
     */
    private Map<NpcFirm, Long> allocate(NpcRules rules, Sector s, long[] byClass, Map<NpcFirm, Long> capacity, int[] index,
                                        Map<NpcFirm, Long> rawDemand) {
        Map<NpcFirm, Long> sold = new LinkedHashMap<>();
        List<NpcFirm> sellers = new ArrayList<>();
        for (NpcFirm f : capacity.keySet()) if (f.sector() == s) sellers.add(f);
        long demand = 0;
        for (long d : byClass) demand += d;
        if (sellers.isEmpty() || demand <= 0) return sold;
        double avg = avgPrice(s, capacity, index);
        double[] weight = new double[sellers.size()];
        double sum = demand;
        for (int k = 0; k < byClass.length; k++) {
            double[] w = new double[weight.length];
            double all = 0;
            for (int i = 0; i < w.length; i++) all += w[i] = pull(rules, sellers.get(i), HouseholdClass.values()[k], avg, index);
            for (int i = 0; i < w.length; i++) weight[i] += byClass[k] * w[i] / all;
        }
        long[] left = new long[weight.length];
        long remaining = demand;
        for (int i = 0; i < weight.length; i++) {
            NpcFirm f = sellers.get(i);
            long share = Math.round(demand * weight[i] / sum);
            rawDemand.put(f, share);
            long cap = capacity.getOrDefault(f, 0L);
            long take = Math.min(cap, share);
            sold.put(f, take);
            left[i] = cap - take;
            remaining -= take;
        }
        // Druhé kolo: nesplnený dopyt k firmám s voľnou kapacitou.
        for (int i = 0; i < weight.length && remaining > 0; i++) {
            long take = Math.min(left[i], remaining);
            if (take <= 0) continue;
            sold.merge(sellers.get(i), take, Long::sum);
            remaining -= take;
        }
        return sold;
    }

    private long soldOf(NpcFirm f, Map<NpcFirm, Long> rawDemand, Map<NpcFirm, Long> capacity) {
        return Math.min(rawDemand.getOrDefault(f, 0L), capacity.getOrDefault(f, 0L));
    }

    private static long effectivePrice(NpcFirm f, int[] index) {
        return Math.max(1, f.priceCenti() * index[f.sector().ordinal()] / BPS);
    }

    /** Priemerná cena sektora vážená kapacitou (stotiny zlatého za jednotku); 0, ak sektor nemá firmu. */
    private long avgPrice(Sector s, Map<NpcFirm, Long> capacity, int[] index) {
        double sum = 0;
        double weight = 0;
        for (NpcFirm f : firms) {
            if (!f.active() || f.sector() != s) continue;
            double w = capacity == null ? Math.max(1, f.workers()) : Math.max(1, capacity.getOrDefault(f, 0L));
            sum += (index == null ? f.priceCenti() : effectivePrice(f, index)) * w;
            weight += w;
        }
        return weight == 0 ? 0 : Math.round(sum / weight);
    }

    /** Priemerná cena sektora bez trhového indexu (pre obrazovku a nástenku). */
    public long sectorPrice(Sector s) { return avgPrice(s, null, null); }

    /** Zaokrúhli cenu v stotinách na krok cenníka (pri {@code priceStepCenti = 100} celé eurá). */
    private static long step(NpcRules rules, long centi) {
        long step = Math.max(1, rules.priceStepCenti);
        return Math.max(step, (centi + step / 2) / step * step);
    }

    // ---------------------------------------------------------------- prispôsobenie firiem

    private long fairPrice(NpcRules rules, NpcFirm f, long miningPrice) {
        double labor = rules.wagePerWorker(baseWage > 0 ? baseWage : rules.baseWage, f.sector()) * 100.0 * BPS / rules.productivity[f.sector().ordinal()];
        double input = miningPrice * rules.inputBps(f.sector()) / (double) BPS;
        int competitors = 0;
        for (NpcFirm o : firms) if (o.active() && o.sector() == f.sector()) competitors++;
        int margin = rules.marginBps[f.sector().ordinal()] - rules.competitorDiscountBps * Math.max(0, competitors - 1);
        if (f.style() == FirmStyle.SPECULATIVE) margin += 500;
        margin = Math.max(rules.minMarginBps, margin);
        return step(rules, Math.round((labor / 100.0 + input) * (BPS + margin) / BPS * (BPS + f.scarcityBps()) / BPS));
    }

    private void adaptFirms(NpcRules rules, List<NpcFirm> active, double[] fill, Map<NpcFirm, Double> paidRatio, Random rnd) {
        long miningPrice = avgPrice(Sector.MINING, null, null);
        for (NpcFirm f : active) {
            // Keď v meste nie sú ľudia, ďalšie voľné miesta výrobu nezvýšia: firma ich vypisuje len o málo viac, než by stačilo.
            double perWorker = boost(rules, f) * rules.productivity[f.sector().ordinal()] * Math.max(0.85, effectiveWorkers(rules, f, fill) / Math.max(1, f.workers()));
            int target = (int) Math.ceil(f.demandToday() * 1.05 / perWorker);
            double speed = switch (f.style()) {
                case STABLE -> 0.10;
                case GROWTH -> 0.15;
                case SPECULATIVE -> 0.20;
            };
            int diff = target - f.workers();
            int step = (int) Math.round(diff * speed);
            if (step == 0 && diff != 0) step = Integer.signum(diff);
            if (paidRatio.getOrDefault(f, 1.0) < 1.0) step = Math.min(step, -Math.max(1, f.workers() / 10));
            f.setWorkers(Math.max(1, f.workers() + step));
            // Nedostatok tovaru zvyšuje cenu, nadbytok ju vracia k nákladom + marži.
            boolean short_ = f.demandToday() > f.capacityToday() * 105 / 100;
            int scarcity = f.scarcityBps() + (short_ ? 200 : -200);
            if (f.style() == FirmStyle.SPECULATIVE) scarcity += (int) Math.round((rnd.nextDouble() * 2 - 1) * 150);
            f.setScarcity(Math.max(0, Math.min(3_000, scarcity)));
            f.setPrice(step(rules, fairPrice(rules, f, miningPrice) * (BPS - Math.max(0, Math.min(8_000, priceCut.applyAsInt(f)))) / BPS
                    * (BPS + Math.max(0, Math.min(10_000, salesTax.applyAsInt(f)))) / BPS));
        }
    }

    private static double noiseFor(FirmStyle style) {
        return switch (style) {
            case STABLE -> 0.02;
            case GROWTH -> 0.04;
            case SPECULATIVE -> 0.10;
        };
    }

    // ---------------------------------------------------------------- banky

    // ---------------------------------------------------------------- noviny, magnáti a pečať operátora (míľnik 4)

    private java.util.function.ToIntFunction<NpcFirm> priceCut = f -> 0;
    /** Daň z predaja (Governance) v bázických bodoch, ktorú firma premietne do ceny. */
    private java.util.function.ToIntFunction<NpcFirm> salesTax = f -> 0;

    private java.util.function.IntSupplier workStop = () -> 0;

    /** Koľko bázických bodov výroby dnes chýba pre štrajk alebo nepokoje (Governance). */
    public void setWorkStop(java.util.function.IntSupplier bps) { workStop = bps == null ? () -> 0 : bps; }

    public void setSalesTax(java.util.function.ToIntFunction<NpcFirm> f) { salesTax = f == null ? x -> 0 : f; }

    /** Cenová vojna: o koľko bázických bodov firma dnes predáva pod svojou cenou. */
    public void setPriceCut(java.util.function.ToIntFunction<NpcFirm> f) { priceCut = f == null ? x -> 0 : f; }

    /** Posun dobrého mena banky (správa v novinách, zásah operátora). */
    public void setReputation(NpcBank b, int value) { b.setReputation(value); }

    /** Ľudia začnú vyberať vklady z tejto banky. */
    public void startPanic(NpcBank b, int days) { if (b.active()) b.setPanicDays(Math.max(b.panicDays(), days)); }

    /**
     * Odpustí {@code bps} z úverov mestských firiem a domácností. Bankám príde rovnaká suma ({@code from}), takže na tom neprerobia.
     */
    public long forgive(Ledger ledger, String from, int bps, long day) {
        long all = 0;
        for (NpcFirm f : activeFirms()) {
            NpcBank b = bank(f.bankId());
            long part = f.loan() * Math.min(BPS, bps) / BPS;
            if (part <= 0 || b == null || !ledger.transfer(TxType.OPERATOR, from, b.creditAccountId(), part, "forgive", null, day, day * 24_000L).ok()) continue;
            f.reduceLoan(part);
            all += part;
        }
        for (HouseholdGroup g : groups) for (var e : g.loans().entrySet()) {
            NpcBank b = bank(e.getKey());
            long part = e.getValue() * Math.min(BPS, bps) / BPS;
            if (part <= 0 || b == null || !ledger.transfer(TxType.OPERATOR, from, b.creditAccountId(), part, "forgive", null, day, day * 24_000L).ok()) continue;
            e.setValue(e.getValue() - part);
            all += part;
        }
        return all;
    }

    /** Upokojí ľudí: panika v banke hneď skončí. */
    public void calm(NpcBank b) { b.setPanicDays(0); }

    /** Do mesta príde (alebo z neho odíde) {@code n} domácností, rovnomerne podľa toho, koľko v ktorej skupine už žije. Vráti skutočnú zmenu. */
    public int settle(int n) {
        double[] homes = groups.stream().mapToDouble(HouseholdGroup::households).toArray();
        long[] part = apportion(Math.abs(n), homes);
        int done = 0;
        for (int i = 0; i < part.length; i++) {
            HouseholdGroup g = groups.get(i);
            int move = n > 0 ? (int) part[i] : -(int) Math.min(part[i], Math.max(0, g.households() - 1));
            g.setHouseholds(g.households() + move);
            done += move;
        }
        return done;
    }

    public void setWorkers(NpcFirm f, int n) { if (f.active()) f.setWorkers(Math.max(1, n)); }

    public void setPrice(NpcFirm f, long centi) { if (f.active()) f.setPrice(centi); }

    public void setDepositRate(NpcBank b, int bps) { if (!b.isPlayer()) b.setDepositRate(bps); }

    /** Okamžitý krach firmy so všetkými bežnými následkami (veritelia, vlastníci, banka). */
    public void crash(Ledger ledger, EventJournal events, CentralBank cb, NpcRules rules, NpcFirm f, long day) {
        if (!f.active()) return;
        Map<String, Long> cash = new HashMap<>();
        for (NpcFirm x : firms) cash.put(x.accountId(), ledger.balance(x.accountId()));
        for (NpcBank b : banks) cash.put(b.accountId(), ledger.balance(b.accountId()));
        closeFirm(ledger, events, cb, rules, f, day, cash);
    }

    /** Je banka v panike? (Nízka reputácia alebo rezervy pod povinnou časťou vkladov.) */
    public boolean panic(NpcBank b) { return b.active() && b.panicDays() > 0; }

    /** Cieľové podiely bánk pre skupinu podľa povahy: úrok, sieť, reputácia (súčet 10 000). Banka v panike stráca dôveru. */
    int[] targetShares(NpcRules rules, HouseholdGroup g) {
        return targetShares(rules, g, 0);
    }

    /** Banka hráča bez pobočky a bankomatu nemá kde prijať klientov (podiel 0). Ponuka s poplatkom môže byť záporná. */
    int[] targetShares(NpcRules rules, HouseholdGroup g, long groupMoney) {
        int n = banks.size();
        int[] out = new int[n];
        if (n == 0) return out;
        double maxRate = 1;
        double maxNet = 1;
        double[] offer = new double[n];
        for (int i = 0; i < n; i++) {
            NpcBank b = banks.get(i);
            if (!b.active()) continue;
            offer[i] = offerBps(rules, b, g, groupMoney);
            maxRate = Math.max(maxRate, offer[i]);
            maxNet = Math.max(maxNet, b.network());
        }
        // Kto má úver, pozerá aj na jeho cenu: drahšia banka je o rozdiel úrokov menej výhodná.
        int cheapest = Integer.MAX_VALUE;
        for (NpcBank b : banks) if (b.active()) cheapest = Math.min(cheapest, b.loanRateBps());
        double owing = groupMoney <= 0 ? 0 : Math.min(1.5, g.loanTotal() / (double) groupMoney);
        for (int i = 0; i < n; i++) if (banks.get(i).active()) offer[i] -= (banks.get(i).loanRateBps() - cheapest) * owing;
        int[] w = rules.bankWeights[g.temperament().ordinal()];
        double[] score = new double[n];
        for (int i = 0; i < n; i++) {
            NpcBank b = banks.get(i);
            if (!b.active() || (b.isPlayer() && b.network() <= 0)) continue;
            double rate = Math.max(-maxRate, offer[i]);
            double s = 0.15 + (w[0] * rate / maxRate + w[1] * b.network() / maxNet + w[2] * b.reputation() / 100.0) / BPS;
            s = Math.max(0.01, s);
            // Banka, ktorá zoberie viac než desatinu peňazí za týždeň, odplaší ľudí tým viac, čím viac pýta.
            if (offer[i] < -GREED_BPS) s *= GREED_BPS / -offer[i];
            if (panic(b)) s *= g.temperament() == Temperament.LOYAL ? 0.5 : 0.1;
            score[i] = s * s;
        }
        long[] split = apportion(BPS, score);
        for (int i = 0; i < n; i++) out[i] = (int) split[i];
        return out;
    }

    /**
     * Vklady sa presúvajú pomaly: každý deň len časť rozdielu k cieľu (verný takmer vôbec, pri panike rýchlo).
     * Presunuté vklady banka vyrovná z rezerv banke, kam odišli (zúčtovanie medzi bankami). Keď rezervy nestačia,
     * požiada CB o núdzový úver; Mestskú banku CB zachráni vždy, inú banku len do limitu – potom banka skrachuje.
     */
    private void shiftBankShares(Ledger ledger, EventJournal events, CentralBank cb, NpcRules rules, long day) {
        updatePanic(ledger, rules);
        long[] moved = new long[banks.size()];
        List<Leg> penalties = new ArrayList<>();
        for (HouseholdGroup g : groups) {
            int[] target = targetShares(rules, g, ledger.balance(g.accountId()));
            int speed = rules.switchSpeedBps[g.temperament().ordinal()];
            boolean anyPanic = false;
            for (NpcBank b : banks) anyPanic |= panic(b) && g.share(b.id()) > 0;
            if (anyPanic) speed = Math.min(BPS, speed * (g.temperament() == Temperament.LOYAL ? 2 : rules.panicSpeedMultiplier));
            double[] next = new double[banks.size()];
            for (int i = 0; i < banks.size(); i++) {
                int current = g.share(banks.get(i).id());
                next[i] = current + (target[i] - current) * (double) speed / BPS;
            }
            // Nápor, ktorý určil operátor: z každej domácnosti odíde presne toľko vkladov.
            for (int i = 0; i < banks.size(); i++) {
                int run = Math.min(BPS, Tuning.get("run|" + banks.get(i).id(), 0)), have = g.share(banks.get(i).id());
                if (run <= 0 || have <= 0) continue;
                double stay = have * (double) (BPS - run) / BPS, gone = Math.max(0, next[i] - stay), rest = 0;
                for (int j = 0; j < next.length; j++) if (j != i && banks.get(j).active()) rest += next[j];
                if (rest <= 0) continue;
                next[i] -= gone;
                for (int j = 0; j < next.length; j++) if (j != i && banks.get(j).active()) next[j] += gone * next[j] / rest;
            }
            long[] split = apportion(BPS, next);
            long balance = ledger.balance(g.accountId());
            for (int i = 0; i < banks.size(); i++) {
                int before = g.share(banks.get(i).id());
                g.bankShares().put(banks.get(i).id(), (int) split[i]);
                moved[i] += balance * (split[i] - before) / BPS;
                NpcBank b = banks.get(i);
                // Sankcia za predčasný výber zo sporiaceho účtu banky hráča pri odchode do inej banky.
                if (b.isPlayer() && b.active() && split[i] < before && b.products().earlyWithdrawalBps() != 0) {
                    long out = balance * (before - split[i]) / BPS * savingsShareBps(rules, g) / BPS;
                    long fee = Math.min(out * b.products().earlyWithdrawalBps() / BPS, ledger.balance(g.accountId()) / Math.max(1, banks.size()));
                    if (fee < 0) {
                        // Záporná sankcia: banka klientovi na odchod priplatí.
                        long bonus = Math.min(-fee, Math.max(0, ledger.balance(b.accountId())) / Math.max(1, groups.size()));
                        if (bonus > 0) penalties.add(new Leg(b.accountId(), g.accountId(), bonus));
                        b.addInterestPaid(bonus);
                    } else if (fee > 0) {
                        penalties.add(new Leg(g.accountId(), b.accountId(), fee));
                        b.addFees(fee);
                    }
                }
            }
        }
        post(ledger, events, TxType.FEE, penalties, "early withdrawal", day);
        settle(ledger, events, cb, rules, day, moved);
    }

    /** Zúčtovanie medzi bankami: banky, z ktorých vklady odišli, pošlú rezervy bankám, kam prišli. */
    private void settle(Ledger ledger, EventJournal events, CentralBank cb, NpcRules rules, long day, long[] moved) {
        long inflow = 0;
        for (long m : moved) if (m > 0) inflow += m;
        if (inflow == 0) return;
        double[] weights = new double[moved.length];
        for (int i = 0; i < moved.length; i++) weights[i] = Math.max(0, moved[i]);
        for (int i = 0; i < moved.length; i++) {
            if (moved[i] >= 0) continue;
            NpcBank payer = banks.get(i);
            if (!payer.active()) continue;
            long due = -moved[i];
            long have = ledger.balance(payer.accountId());
            if (have < due && !emergencyLoan(ledger, events, cb, rules, payer, due - have, day)) {
                failBank(ledger, events, rules, payer, day);
                continue;
            }
            long[] parts = apportion(due, weights);
            List<Leg> legs = new ArrayList<>();
            for (int j = 0; j < parts.length; j++) {
                if (parts[j] > 0 && j != i && banks.get(j).active()) legs.add(new Leg(payer.accountId(), banks.get(j).accountId(), parts[j]));
            }
            post(ledger, events, TxType.INTERBANK, legs, "interbank " + payer.id(), day);
        }
    }

    /** Panika (run na banku): reputácia pod hranicou alebo rezervy pod povinnou časťou vkladov. Trvá aspoň 3 dni. */
    private void updatePanic(Ledger ledger, NpcRules rules) {
        for (NpcBank b : banks) {
            if (!b.active()) continue;
            long reserves = ledger.balance(b.accountId());
            boolean shortReserves = reserves * BPS < (long) rules.reserveRatioBps * allDeposits(ledger, b.id()) / 2;
            if (b.reputation() < rules.panicReputation || shortReserves) b.setPanicDays(Math.max(b.panicDays(), 3));
            else b.setPanicDays(b.panicDays() - 1);
        }
    }

    /** Núdzový úver CB banke. Mestská banka je systémová – CB ju zachráni vždy; iná banka len do limitu. */
    private boolean emergencyLoan(Ledger ledger, EventJournal events, CentralBank cb, NpcRules rules, NpcBank b, long amount, long day) {
        if (cb == null) return false;
        boolean systemic = b.id().equals("city");
        long already = cb.loans().getOrDefault(b.accountId(), 0L);
        if (!systemic && already + amount > rules.cbEmergencyLimit) return false;
        TxResult result = cb.issueLoan(ledger, events, b.accountId(), amount, day, day * 24_000L, null);
        if (!result.ok()) return false;
        b.setReputation(b.reputation() - 5);
        events.record(day, systemic ? "npc_bank_rescued" : "npc_bank_emergency", EventVisibility.PUBLIC, b.accountId(), amount,
                Map.of("bank", b.id()));
        return true;
    }

    /**
     * Krach banky: vkladatelia prídu o časť vkladov v nej, zvyšok aj s rezervami a úvermi firiem prevezme najsilnejšia
     * fungujúca banka (podiely a firmy sa presunú k nej).
     */
    private void failBank(Ledger ledger, EventJournal events, NpcRules rules, NpcBank failed, long day) {
        NpcBank heir = heir(ledger, failed);
        if (heir == null) return; // posledná banka v meste nesmie zaniknúť
        List<Leg> legs = new ArrayList<>();
        long lost = 0;
        for (HouseholdGroup g : groups) {
            long inBank = ledger.balance(g.accountId()) * g.share(failed.id()) / BPS;
            long haircut = inBank * rules.failureHaircutBps / BPS;
            if (haircut > 0) {
                legs.add(new Leg(g.accountId(), heir.accountId(), haircut));
                lost += haircut;
            }
        }
        long reserves = ledger.balance(failed.accountId());
        if (reserves > 0) legs.add(new Leg(failed.accountId(), heir.accountId(), reserves));
        long book = handOver(ledger, events, failed, heir, legs, "bank failure " + failed.id(), day);
        if (failed.isPlayer() && registry != null) registry.close(failed.companyId(), heir.accountId(), day, day * 24_000L);
        events.record(day, "npc_bank_failed", EventVisibility.PUBLIC, failed.accountId(), lost, Map.of(
                "bank", failed.id(), "heir", heir.id(), "loans", Long.toString(Math.max(0, book))));
    }

    /** Najsilnejšia iná fungujúca banka; {@code null} = žiadna nie je. */
    private NpcBank heir(Ledger ledger, NpcBank gone) {
        NpcBank heir = null;
        for (NpcBank b : banks) {
            if (b == gone || !b.active()) continue;
            if (heir == null || ledger.balance(b.accountId()) > ledger.balance(heir.accountId())) heir = b;
        }
        return heir;
    }

    /** Nástupca prevezme úvery, vkladateľov, firmy aj hráčov; banka prestane fungovať. Vráti hodnotu prevzatých úverov. */
    private long handOver(Ledger ledger, EventJournal events, NpcBank failed, NpcBank heir, List<Leg> legs, String reason, long day) {
        long book = -ledger.balance(failed.creditAccountId());
        if (book > 0) legs.add(new Leg(heir.creditAccountId(), failed.creditAccountId(), book));
        post(ledger, events, TxType.NPC_BANKRUPTCY, legs, reason, day);
        for (HouseholdGroup g : groups) {
            int share = g.share(failed.id());
            g.bankShares().put(failed.id(), 0);
            g.bankShares().merge(heir.id(), share, Integer::sum);
            Long moved = g.loans().remove(failed.id());
            if (moved != null && moved > 0) g.loans().merge(heir.id(), moved, Long::sum);
        }
        for (NpcFirm f : firms) if (f.bankId().equals(failed.id())) f.setBank(heir.id());
        failed.fail(day);
        failed.pending().clear();
        if (failed.isPlayer()) onPlayerBankFailed.accept(failed, heir);
        return book;
    }

    /** Majiteľ svoju banku zatvára: nikto nepríde o vklad, rezervy ostávajú majiteľovi. {@code false} = niet jej nástupcu. */
    public boolean windDown(Ledger ledger, EventJournal events, NpcBank bank, long day) {
        NpcBank heir = heir(ledger, bank);
        if (heir == null) return false;
        handOver(ledger, events, bank, heir, new ArrayList<>(), "bank closed " + bank.id(), day);
        events.record(day, "npc_bank_closed", EventVisibility.PRIVATE, bank.accountId(), 0, Map.of("bank", bank.id(), "heir", heir.id()));
        return true;
    }

    // ---------------------------------------------------------------- 7-dňová dávka

    private void weekly(Ledger ledger, EventJournal events, CentralBank cb, NpcRules rules, long day) {
        Map<String, Long> cash = new HashMap<>();
        for (NpcFirm f : firms) cash.put(f.accountId(), ledger.balance(f.accountId()));
        for (HouseholdGroup g : groups) cash.put(g.accountId(), ledger.balance(g.accountId()));
        for (NpcBank b : banks) cash.put(b.accountId(), ledger.balance(b.accountId()));

        // Úroky z úverov firiem bankám (výnos banky = jej kapitál).
        List<Leg> interest = new ArrayList<>();
        List<Leg> fees = new ArrayList<>();
        for (NpcFirm f : activeFirms()) {
            NpcBank b = bank(f.bankId());
            if (b == null || f.loan() <= 0 || b.loanRateBps() == 0) continue;
            if (b.loanRateBps() < 0) {
                reward(b, f.accountId(), -f.loan() * b.loanRateBps() / BPS, cash, interest);
                continue;
            }
            long due = Math.max(1, f.loan() * b.loanRateBps() / BPS);
            long pay = Math.min(due, cash.get(f.accountId()));
            if (pay <= 0) continue;
            cash.merge(f.accountId(), -pay, Long::sum);
            cash.merge(b.accountId(), pay, Long::sum);
            f.addCost(pay);
            b.addInterestEarned(pay);
            interest.add(new Leg(f.accountId(), b.accountId(), pay));
        }
        // Úroky z úverov domácností (bývanie, spotreba) banke, v ktorej úver majú.
        for (HouseholdGroup g : groups) {
            for (NpcBank b : banks) {
                long loan = g.loan(b.id());
                if (!b.active() || loan <= 0 || b.loanRateBps() == 0) continue;
                if (b.loanRateBps() < 0) {
                    reward(b, g.accountId(), -loan * b.loanRateBps() / BPS, cash, interest);
                    continue;
                }
                long pay = Math.min(Math.max(1, loan * b.loanRateBps() / BPS), cash.get(g.accountId()));
                if (pay <= 0) continue;
                cash.merge(g.accountId(), -pay, Long::sum);
                cash.merge(b.accountId(), pay, Long::sum);
                b.addInterestEarned(pay);
                interest.add(new Leg(g.accountId(), b.accountId(), pay));
            }
        }
        // Úroky z vkladov domácnostiam (banka platí z vlastného kapitálu, nanajvýš čo má).
        for (NpcBank b : banks) {
            if (!b.active()) continue;
            if (b.isPlayer()) {
                playerBankWeek(rules, b, cash, interest, fees);
                continue;
            }
            List<Leg> legs = new ArrayList<>();
            long total = 0;
            for (HouseholdGroup g : groups) {
                long amount = cash.get(g.accountId()) * g.share(b.id()) / BPS * b.depositRateBps() / BPS;
                if (amount > 0) {
                    legs.add(new Leg(b.accountId(), g.accountId(), amount));
                    total += amount;
                }
            }
            if (total > 0 && total <= cash.get(b.accountId())) {
                for (Leg leg : legs) cash.merge(leg.to(), leg.amount(), Long::sum);
                cash.merge(b.accountId(), -total, Long::sum);
                b.addInterestPaid(total);
                interest.addAll(legs);
            }
        }
        post(ledger, events, TxType.INTEREST, interest, "npc interest", day);
        post(ledger, events, TxType.FEE, fees, "bank fees", day);

        // Splátky (istina zaniká na úverovom účte banky), dividendy vlastníkom podľa podielov a výsledok firiem.
        List<Leg> repay = new ArrayList<>();
        List<Leg> dividends = new ArrayList<>();
        List<Leg> shares = new ArrayList<>();
        for (NpcFirm f : activeFirms()) {
            long dailyCost = Math.max(1, f.costsWeek() / 7);
            long reserve = dailyCost * rules.reserveDays;
            NpcBank b = bank(f.bankId());
            // Prevádzkový úver: zdravá firma drží v banke úverový rámec na niekoľko dní miezd a nespláca ho, kým sa jej darí.
            boolean healthy = f.distress() == 0 && f.revenueWeek() >= f.costsWeek();
            long line = healthy && rules.firmCreditDays > 0
                    ? Math.round(rules.wagePerWorker(baseWage > 0 ? baseWage : rules.baseWage, f.sector()) * Math.max(1, f.workers()) * rules.firmCreditDays) : 0;
            if (line > f.loan()) borrow(ledger, events, rules, f, line - f.loan(), cash, day);
            long kept = Math.min(f.loan(), line), owed = f.loan() - kept;
            // Peniaze z dlhopisov sú na investície, nie na splátky ani dividendu.
            long surplus = cash.get(f.accountId()) - reserve - kept - bondCash.getOrDefault(f.accountId(), 0L);
            if (b != null && b.isPlayer() && owed > 0) {
                // Úver banky hráča: aspoň splátka podľa dĺžky úveru z konfigurátora, nanajvýš čo firma má.
                long minimum = (owed + b.products().loanTermWeeks() - 1) / Math.max(1, b.products().loanTermWeeks());
                long amount = Math.min(owed, Math.max(minimum, surplus > 0 ? surplus * rules.loanRepayBps / BPS : 0));
                amount = Math.min(amount, Math.max(0, cash.get(f.accountId())));
                if (amount > 0) {
                    repay.add(new Leg(f.accountId(), b.creditAccountId(), amount));
                    cash.merge(f.accountId(), -amount, Long::sum);
                    f.reduceLoan(amount);
                    surplus -= amount;
                }
            } else if (surplus > 0 && owed > 0 && b != null) {
                long amount = Math.min(owed, Math.max(1, surplus * rules.loanRepayBps / BPS));
                repay.add(new Leg(f.accountId(), b.creditAccountId(), amount));
                cash.merge(f.accountId(), -amount, Long::sum);
                f.reduceLoan(amount);
                surplus -= amount;
            }
            long dividend = 0;
            if (surplus > 0 && f.revenueWeek() > f.costsWeek() && f.distress() == 0 && !f.owners().isEmpty()) {
                long payout = surplus * rules.dividendPayoutBps / BPS;
                // Väčšinu výplaty dostanú rodiny zakladateľov a ľudia firmy ako podiel na zisku; akcionárom patrí zvyšok.
                long total = payout * rules.shareholderBps / BPS;
                long family = payout - total;
                // Rodiny = domácnosti a magnáti medzi vlastníkmi; podiel akcií, ktorý drží burza, hráči a fondy, pripadne domácnostiam.
                List<String> kin = new ArrayList<>();
                List<Double> kw = new ArrayList<>();
                double held = 0;
                for (Map.Entry<String, Integer> o : f.owners().entrySet()) {
                    if (o.getValue() <= 0 || !o.getKey().startsWith("household:") && !o.getKey().startsWith("magnate:")) continue;
                    kin.add(o.getKey());
                    kw.add((double) o.getValue());
                    held += o.getValue();
                }
                double rest = Math.max(0, BPS - held);
                double classes = 0;
                for (HouseholdGroup g : groups) classes += rules.ownershipBps[g.education().ordinal()] * (double) g.households();
                for (HouseholdGroup g : groups) {
                    double w = classes <= 0 ? 0 : rest * rules.ownershipBps[g.education().ordinal()] * g.households() / classes;
                    if (w <= 0) continue;
                    int at = kin.indexOf(g.accountId());
                    if (at >= 0) kw.set(at, kw.get(at) + w);
                    else {
                        kin.add(g.accountId());
                        kw.add(w);
                    }
                }
                if (family > 0 && !kin.isEmpty()) {
                    double[] weights = new double[kin.size()];
                    for (int i = 0; i < weights.length; i++) weights[i] = kw.get(i);
                    long[] part = apportion(family, weights);
                    for (int i = 0; i < part.length; i++) {
                        if (part[i] <= 0) continue;
                        shares.add(new Leg(f.accountId(), kin.get(i), part[i]));
                        cash.merge(kin.get(i), part[i], Long::sum);
                        cash.merge(f.accountId(), -part[i], Long::sum);
                    }
                } else {
                    total = payout;
                }
                List<String> holders = new ArrayList<>(f.owners().keySet());
                double[] w = new double[holders.size()];
                for (int i = 0; i < w.length; i++) w[i] = f.owners().get(holders.get(i));
                long[] split = apportion(total, w);
                for (int i = 0; i < split.length; i++) {
                    if (split[i] <= 0) continue;
                    dividends.add(new Leg(f.accountId(), holders.get(i), split[i]));
                    cash.merge(holders.get(i), split[i], Long::sum);
                    dividend += split[i];
                }
                cash.merge(f.accountId(), -dividend, Long::sum);
            }
            f.closeWeek(dividend);
            events.record(day, "npc_firm_week", EventVisibility.PUBLIC, f.accountId(), f.lastWeekProfit(), Map.of(
                    "firm", f.id(), "sector", f.sector().key(), "style", f.style().key(),
                    "revenue", Long.toString(f.lastWeekRevenue()), "dividend", Long.toString(dividend),
                    "workers", Integer.toString(f.workers()), "price", Long.toString(f.priceCenti()),
                    "debt", Long.toString(f.loan()), "distress", Integer.toString(f.distress())));
        }
        post(ledger, events, TxType.LOAN_REPAYMENT, repay, "npc repay", day);
        post(ledger, events, TxType.DIVIDEND, dividends, "npc dividends", day);
        post(ledger, events, TxType.DIVIDEND, shares, "npc profit shares", day);

        distress(ledger, events, cb, rules, day, cash);
        foundFirm(ledger, events, rules, day, cash);
        switchFirmBanks(ledger, events, rules, day);
        supervise(ledger, events, rules, day);
        adjustBanks(ledger, events, cb, rules, day);
        payBack(ledger, events, cb, rules, day);
        java.util.Arrays.fill(demandWeek, 0);
        java.util.Arrays.fill(soldWeek, 0);
    }

    /**
     * Postupný krach (platí aj pre zakladajúce firmy mesta): týždeň so stratou a bez rezervy na mzdy posunie firmu
     * o stupeň nižšie – 1 ťažkosti, 2 reštrukturalizácia (banka už nepožičia, prepúšťa), 3 konkurz (posledná šanca,
     * prepúšťa). Ďalší zlý týždeň v konkurze = zánik. Ziskový týždeň vráti firmu o stupeň vyššie.
     */
    private void distress(Ledger ledger, EventJournal events, CentralBank cb, NpcRules rules, long day, Map<String, Long> cash) {
        for (NpcFirm f : activeFirms()) {
            long dailyBill = Math.round(rules.wagePerWorker(baseWage > 0 ? baseWage : rules.baseWage, f.sector()) * Math.max(1, f.workers()));
            boolean trouble = f.lastWeekProfit() <= 0 && cash.get(f.accountId()) - bondCash.getOrDefault(f.accountId(), 0L) < dailyBill * rules.reserveDays;
            if (!trouble) {
                if (f.distress() > 0 && f.lastWeekProfit() > 0) {
                    f.setDistress(f.distress() - 1);
                    events.record(day, "npc_firm_recovering", EventVisibility.PUBLIC, f.accountId(), f.distress(), Map.of(
                            "firm", f.id(), "stage", Integer.toString(f.distress())));
                }
                continue;
            }
            if (f.distress() >= 3) {
                closeFirm(ledger, events, cb, rules, f, day, cash);
                continue;
            }
            f.setDistress(f.distress() + 1);
            int layoff = rules.distressLayoffBps[Math.min(rules.distressLayoffBps.length - 1, f.distress() - 1)];
            int before = f.workers();
            if (layoff > 0) f.setWorkers(Math.max(1, (int) (before - (long) before * layoff / BPS)));
            events.record(day, "npc_firm_distress", EventVisibility.PUBLIC, f.accountId(), f.distress(), Map.of(
                    "debt", Long.toString(f.loan()),
                    "firm", f.id(), "stage", Integer.toString(f.distress()), "workers", Integer.toString(f.workers()),
                    "laid_off", Integer.toString(before - f.workers())));
        }
    }

    /** Zánik firmy: zvyšok peňazí ide na splátku úveru, nesplatenú časť odpíše banka zo svojho kapitálu. */
    private void closeFirm(Ledger ledger, EventJournal events, CentralBank cb, NpcRules rules, NpcFirm f, long day,
                           Map<String, Long> cash) {
        NpcBank b = bank(f.bankId());
        long rest = cash.get(f.accountId());
        List<Leg> legs = new ArrayList<>();
        long recovered = 0;
        if (rest > 0 && b != null && f.loan() > 0) {
            recovered = Math.min(rest, f.loan());
            legs.add(new Leg(f.accountId(), b.creditAccountId(), recovered));
        }
        long leftover = rest - recovered;
        // Po banke sú na rade investori z dlhopisov, až potom vlastníci.
        for (Map.Entry<String, Long> e : bonds.close(f.accountId(), Math.max(0, leftover)).entrySet()) {
            legs.add(new Leg(f.accountId(), e.getKey(), e.getValue()));
            leftover -= e.getValue();
        }
        if (leftover > 0 && !f.owners().isEmpty()) {
            // Čo zostane po veriteľoch, dostanú vlastníci podľa podielov.
            List<String> holders = new ArrayList<>(f.owners().keySet());
            double[] w = new double[holders.size()];
            for (int i = 0; i < w.length; i++) w[i] = f.owners().get(holders.get(i));
            long[] split = apportion(leftover, w);
            for (int i = 0; i < split.length; i++) if (split[i] > 0) legs.add(new Leg(f.accountId(), holders.get(i), split[i]));
        }
        long lost = b == null ? 0 : f.loan() - recovered;
        if (lost > 0) {
            long capital = ledger.balance(b.accountId());
            if (capital < lost) emergencyLoan(ledger, events, cb, rules, b, lost - capital, day);
            long writeOff = Math.min(lost, ledger.balance(b.accountId()));
            if (writeOff > 0) legs.add(new Leg(b.accountId(), b.creditAccountId(), writeOff));
            lost -= writeOff;
        }
        post(ledger, events, TxType.NPC_BANKRUPTCY, legs, "npc bankruptcy " + f.id(), day);
        for (Leg leg : legs) {
            cash.merge(leg.from(), -leg.amount(), Long::sum);
            cash.merge(leg.to(), leg.amount(), Long::sum);
        }
        long written = f.loan() - recovered;
        f.reduceLoan(f.loan());
        f.close();
        if (registry != null && !f.companyId().isEmpty()) registry.close(f.companyId(), clearingAccountId(), day, day * 24_000L);
        if (b != null && written > 0) b.setReputation(b.reputation() - 2);
        events.record(day, "npc_firm_bankrupt", EventVisibility.PUBLIC, f.accountId(), written, Map.of(
                "firm", f.id(), "sector", f.sector().key(), "bank", f.bankId(), "recovered", Long.toString(recovered)));
        // Banka nemá čím odpísať stratu a CB ju nezachránila = krach banky (nesplatená časť prejde na nástupcu).
        if (b != null && lost > 0 && b.active()) failBank(ledger, events, rules, b, day);
    }

    /** Nová firma vznikne v sektore, ktorý 7 dní nestíha dopyt a je ziskový; kapitál vložia najbohatší. */
    private void foundFirm(Ledger ledger, EventJournal events, NpcRules rules, long day, Map<String, Long> cash) {
        List<NpcFirm> active = activeFirms();
        if (active.size() >= rules.cityFirmLimit()) return;
        Sector best = null;
        long bestShortage = 0;
        for (Sector s : Sector.values()) {
            long demand = demandWeek[s.ordinal()];
            if (demand <= 0) continue;
            long shortage = (demand - soldWeek[s.ordinal()]) * BPS / demand;
            int count = 0;
            long profit = 0;
            for (NpcFirm f : active) {
                if (f.sector() != s) continue;
                count++;
                profit += f.lastWeekProfit();
            }
            if (count >= rules.maxFirmsPerSector || profit <= 0 || shortage < rules.foundingShortageBps) continue;
            if (shortage > bestShortage) {
                best = s;
                bestShortage = shortage;
            }
        }
        if (best == null) return;
        HouseholdGroup investor = null;
        for (HouseholdGroup g : groupsOf(HouseholdClass.RICH)) {
            if (investor == null || cash.get(g.accountId()) > cash.get(investor.accountId())) investor = g;
        }
        if (investor == null || cash.get(investor.accountId()) < rules.foundingCapital * 2) return;
        NpcFirm firm = found(ledger, events, rules, day, best, investor.accountId(), rules.foundingCapital, bestShortage);
        if (firm != null) cash.merge(investor.accountId(), -rules.foundingCapital, Long::sum);
    }

    /** Založí NPC firmu za peniaze jedného účtu (najbohatší alebo magnát); {@code null}, ak nemá peniaze alebo je mesto plné. */
    public NpcFirm found(Ledger ledger, EventJournal events, NpcRules rules, long day, Sector best, String investor, long capital, long bestShortage) {
        if (activeFirms().size() >= rules.cityFirmLimit() || ledger.balance(investor) < capital) return null;
        NpcBank lender = null;
        for (NpcBank b : banks) if (b.active() && (lender == null || b.loanRateBps() < lender.loanRateBps())) lender = b;
        long no = nextFirmNo++;
        String founder = FOUNDER_NAMES[(int) ((no - 1) % FOUNDER_NAMES.length)];
        FirmStyle style = no % 3 == 0 ? FirmStyle.SPECULATIVE : (no % 2 == 0 ? FirmStyle.GROWTH : FirmStyle.STABLE);
        NpcFirm firm = new NpcFirm("new_" + no, best, style, lender == null ? "" : lender.id(),
                "realms_economy.npc.new_firm." + best.key(), founder, false, day, 3, 1);
        firms.add(firm);
        firm.setPrice(fairPrice(rules, firm, avgPrice(Sector.MINING, null, null)));
        if (registry != null) register(firm, day);
        ledger.openAccount(firm.accountId(), AccountKind.COMPANY, "", firm.nameKey(), day);
        TxResult result = ledger.transfer(TxType.COMPANY_CAPITAL, investor, firm.accountId(), capital,
                "npc founding " + firm.id(), "npc-found:" + city + ":" + no, day, day * 24_000L);
        if (!result.ok()) {
            firm.close();
            return null;
        }
        firm.owners().put(investor, BPS);
        events.record(day, "npc_firm_founded", EventVisibility.PUBLIC, firm.accountId(), capital, Map.of(
                "firm", firm.id(), "sector", best.key(), "founder", founder, "style", style.key(),
                "shortage_bps", Long.toString(bestShortage)));
        return firm;
    }

    /**
     * NPC banka: pri nízkom kapitáli zníži úrok z vkladov a stráca reputáciu, pri vysokom úrok zvýši.
     * Núdzový úver CB spláca, keď má kapitál nad cieľom.
     */
    /**
     * Peniaze sa nesmú hromadiť tam, kde ich nikto nemíňa: mesto raz za 7 dní minie časť prebytku nad rozpočet na služby
     * a verejné práce (rovnako každej domácnosti) a mestská banka vyplatí časť kapitálu nad rezervu svojim vlastníkom
     * (strednej a bohatej vrstve podľa úspor). Bez toho domácnosti za pár rokov schudobnejú.
     */
    private void payBack(Ledger ledger, EventJournal events, CentralBank cb, NpcRules rules, long day) {
        String treasury = sk.realms.economy.core.company.CompanyRegistry.cityAccountId(city);
        long cityDebt = cb == null ? 0 : cb.loans().getOrDefault(treasury, 0L);
        long surplus = ledger.hasAccount(treasury) ? ledger.balance(treasury) - rules.cityReserve : 0;
        if (cityDebt == 0 && surplus > 0 && rules.citySpendBps > 0) {
            double[] w = new double[groups.size()];
            for (int i = 0; i < w.length; i++) w[i] = groups.get(i).households();
            long[] split = apportion(surplus * rules.citySpendBps / BPS, w);
            List<Leg> legs = new ArrayList<>();
            for (int i = 0; i < split.length; i++) if (split[i] > 0) legs.add(new Leg(treasury, groups.get(i).accountId(), split[i]));
            post(ledger, events, TxType.WAGE, legs, "city services", day);
        }
        if (rules.bankPayoutBps <= 0) return;
        for (NpcBank b : banks) {
            if (!b.active() || b.isPlayer()) continue;
            if (cb != null && cb.loans().getOrDefault(b.accountId(), 0L) > 0) continue;
            long keep = Math.max(b.targetCapital() * 11 / 10, rules.bankMinCapital + allDeposits(ledger, b.id()) * rules.reserveRatioBps / BPS * 2);
            long extra = (ledger.balance(b.accountId()) - keep) * rules.bankPayoutBps / BPS;
            if (extra <= 0) continue;
            double[] w = new double[groups.size()];
            for (int i = 0; i < w.length; i++) {
                HouseholdGroup g = groups.get(i);
                w[i] = g.householdClass().ordinal() == 0 ? 0 : Math.max(0, ledger.balance(g.accountId())) + 1;
            }
            long[] split = apportion(extra, w);
            List<Leg> legs = new ArrayList<>();
            for (int i = 0; i < split.length; i++) if (split[i] > 0) legs.add(new Leg(b.accountId(), groups.get(i).accountId(), split[i]));
            post(ledger, events, TxType.DIVIDEND, legs, "bank dividend " + b.id(), day);
        }
    }

    private void adjustBanks(Ledger ledger, EventJournal events, CentralBank cb, NpcRules rules, long day) {
        for (NpcBank b : banks) {
            if (!b.active()) continue;
            long capital = ledger.balance(b.accountId());
            long owed = cb == null ? 0 : cb.loans().getOrDefault(b.accountId(), 0L);
            if (owed > 0 && capital > b.targetCapital()) {
                long principal = Math.min(owed, capital - b.targetCapital());
                long fee = Math.max(0, principal * cb.baseRateBps() / BPS);
                if (principal + fee > capital) fee = 0;
                if (cb.repayLoan(ledger, events, b.accountId(), principal, fee, day, day * 24_000L, null).ok()) {
                    capital = ledger.balance(b.accountId());
                    owed -= principal;
                }
            }
            // Banka s nízkymi rezervami bojuje o vklady vyšším úrokom (lacnejšie než strácať rezervy odlivom vkladov).
            // Banka s dostatkom rezerv a bez výnosu z úverov úrok znižuje, aby si nejedla kapitál.
            boolean losing = b.interestEarnedWeek() < b.interestPaidWeek();
            if (b.isPlayer()) {
                // Banka hráča: sadzby určuje vlastník, reputácia rastie s históriou bez problémov.
                if (b.supervisionStrikes() == 0 && owed == 0 && b.network() > 0 && b.reputation() < (sk.realms.economy.api.Prestige.finance(b.owner()) ? 100 : 80)) b.setReputation(b.reputation() + 1);
                events.record(day, "player_bank_week", EventVisibility.PRIVATE, b.accountId(), capital, Map.of(
                        "bank", b.id(), "deposits", Long.toString(allDeposits(ledger, b.id())),
                        "loans", Long.toString(loans(ledger, b.id())), "cb_loan", Long.toString(owed),
                        "fees", Long.toString(b.feesWeek()), "reputation", Integer.toString(b.reputation()),
                        "interest_paid", Long.toString(b.interestPaidWeek()), "interest_earned", Long.toString(b.interestEarnedWeek())));
                b.resetWeek();
                b.pending().removeIf(r -> day - r.day() > LoanRequest.EXPIRE_DAYS * 3L);
                continue;
            }
            if (capital < b.targetCapital() * 4 / 5) b.setDepositRate(Math.min(60, b.depositRateBps() + 2));
            else if (capital > b.targetCapital() * 3 / 2 || losing) b.setDepositRate(b.depositRateBps() - 2);
            if (capital < b.targetCapital() / 4) b.setReputation(b.reputation() - 1);
            else if (capital >= b.targetCapital() && owed == 0 && b.reputation() < 80) b.setReputation(b.reputation() + 1);
            events.record(day, "npc_bank_week", EventVisibility.PUBLIC, b.accountId(), capital, Map.of(
                    "bank", b.id(), "deposits", Long.toString(allDeposits(ledger, b.id())),
                    "loans", Long.toString(loans(ledger, b.id())), "cb_loan", Long.toString(owed),
                    "deposit_rate_bps", Integer.toString(b.depositRateBps()), "reputation", Integer.toString(b.reputation()),
                    "interest_paid", Long.toString(b.interestPaidWeek()), "interest_earned", Long.toString(b.interestEarnedWeek())));
            b.resetWeek();
        }
    }

    // ---------------------------------------------------------------- týždeň trhu práce

    /**
     * Raz za 7 dní: mesto vyplatí podporu ľuďom bez práce, základná mzda sa pohne podľa nezamestnanosti a cien,
     * ľudia dobiehajú vzdelanie, ktoré škola a univerzita dovolia, a skupiny sa zaradia do tried podľa majetku a príjmu.
     */
    private void laborWeek(Ledger ledger, EventJournal events, CentralBank cb, NpcRules rules, long day) {
        String treasury = sk.realms.economy.core.company.CompanyRegistry.cityAccountId(city);
        // Podpora: z pokladnice mesta, kým má z čoho.
        long benefit = 0;
        if (rules.benefitBps > 0 && ledger.hasAccount(treasury)) {
            double[] w = new double[groups.size()];
            double people = 0;
            for (int i = 0; i < w.length; i++) people += w[i] = groups.get(i).unemployed();
            long want = Math.round(people * baseWage * 7 * rules.benefitBps / BPS);
            benefit = Math.min(want, Math.max(0, ledger.balance(treasury)));
            if (benefit > 0) {
                long[] split = apportion(benefit, w);
                List<Leg> legs = new ArrayList<>();
                for (int i = 0; i < split.length; i++) if (split[i] > 0) legs.add(new Leg(treasury, groups.get(i).accountId(), split[i]));
                post(ledger, events, TxType.WAGE, legs, "city benefit", day);
            }
        }
        // Základná mzda.
        int unemployment = unemploymentBps();
        double step = (rules.naturalUnemploymentBps - unemployment) / 100.0 * rules.wageSensitivityBps;
        step = Math.max(-rules.wageMaxStepBps, Math.min(rules.wageMaxStepBps, step));
        double level = 0;
        for (Sector s : Sector.values()) if (s.consumer()) level += avgPrice(s, null, null);
        double pass = 0;
        if (lastPriceLevel > 0 && level > 0) pass = Math.max(-50, Math.min(50, (level / lastPriceLevel - 1) * rules.wagePricePassBps));
        lastPriceLevel = level;
        double before = baseWage;
        baseWage = Math.max(1, baseWage * (1 + (step + pass) / BPS));
        study(ledger, rules, day);
        classify(ledger, rules);
        events.record(day, "npc_labor_week", EventVisibility.PUBLIC, city, baseWageEuro(), Map.of(
                "unemployment_bps", Integer.toString(unemployment), "base_wage_before", Long.toString(Math.round(before)),
                "benefit", Long.toString(benefit), "students", Integer.toString(students)));
    }

    /** Vzdelanie mesta sa pomaly blíži k tomu, čo dovolí škola a univerzita. Človek si pri postupe berie svoje úspory. */
    private void study(Ledger ledger, NpcRules rules, long day) {
        int n = Education.values().length;
        int total = 0;
        int[] count = new int[n];
        for (HouseholdGroup g : groups) {
            count[g.education().ordinal()] += g.households();
            total += g.households();
        }
        int[] target = rules.educationTarget(total, school(), university());
        students = 0;
        for (int k = n - 1; k >= 1; k--) {
            int have = 0, want = 0;
            for (int e = k; e < n; e++) {
                have += count[e];
                want += target[e];
            }
            int gap = want - have;
            if (gap > 0) {
                students += gap;
                int moved = move(ledger, k - 1, k, Math.max(1, Math.round(gap * rules.educationSpeedBps / (float) BPS)), day);
                count[k - 1] -= moved;
                count[k] += moved;
            } else if (gap < 0) {
                int moved = move(ledger, k, k - 1, Math.max(1, Math.round(-gap * rules.educationSpeedBps / (float) BPS / 4)), day);
                count[k] -= moved;
                count[k - 1] += moved;
            }
        }
    }

    private int move(Ledger ledger, int from, int to, int people, long day) {
        int moved = 0;
        for (int i = 0; i < people; i++) {
            HouseholdGroup src = null;
            for (HouseholdGroup g : groups) {
                if (g.education().ordinal() == from && g.households() > 1 && (src == null || g.households() > src.households())) src = g;
            }
            if (src == null) break;
            HouseholdGroup dst = null;
            for (HouseholdGroup g : groups) if (g.education().ordinal() == to && g.temperament() == src.temperament()) dst = g;
            if (dst == null) break;
            long money = Math.max(0, ledger.balance(src.accountId())) / src.households();
            if (money > 0) ledger.transfer(TxType.TRANSFER, src.accountId(), dst.accountId(), money, "education", null, day, day * 24_000L);
            src.setHouseholds(src.households() - 1);
            dst.setHouseholds(dst.households() + 1);
            moved++;
        }
        return moved;
    }

    /** Trieda skupiny: týždenný príjem domácnosti plus osmina úspor, v násobkoch týždennej základnej mzdy. */
    private void classify(Ledger ledger, NpcRules rules) {
        double week = Math.max(1, baseWage * 7);
        HouseholdGroup top = null, low = null;
        double topScore = 0, lowScore = 0;
        boolean rich = false, poor = false;
        for (HouseholdGroup g : groups) {
            if (g.households() <= 0) continue;
            double income = (g.income() * 7.0 + g.unemployed() * baseWage * 7 * rules.benefitBps / BPS) / g.households();
            double score = (income + Math.max(0, ledger.balance(g.accountId())) / (double) g.households() / 8) / week * BPS;
            HouseholdClass now = g.householdClass();
            double up = 1.1, down = 0.9;
            HouseholdClass next = now;
            if (now == HouseholdClass.POOR && score >= rules.classMiddleBps * up) next = score >= rules.classRichBps * up ? HouseholdClass.RICH : HouseholdClass.MIDDLE;
            else if (now == HouseholdClass.MIDDLE && score >= rules.classRichBps * up) next = HouseholdClass.RICH;
            else if (now == HouseholdClass.MIDDLE && score < rules.classMiddleBps * down) next = HouseholdClass.POOR;
            else if (now == HouseholdClass.RICH && score < rules.classRichBps * down) next = score < rules.classMiddleBps * down ? HouseholdClass.POOR : HouseholdClass.MIDDLE;
            g.setHouseholdClass(next);
            if (top == null || score > topScore) {
                top = g;
                topScore = score;
            }
            if (low == null || score < lowScore) {
                low = g;
                lowScore = score;
            }
            rich |= next == HouseholdClass.RICH;
            poor |= next == HouseholdClass.POOR;
        }
        // V meste je vždy niekto najbohatší a niekto najchudobnejší.
        if (!rich && top != null) top.setHouseholdClass(HouseholdClass.RICH);
        if (!poor && low != null && low != top) low.setHouseholdClass(HouseholdClass.POOR);
    }

    // ---------------------------------------------------------------- štatistika

    private void recordGroups(NpcRules rules, Labor labor, Map<HouseholdGroup, long[]> wanted,
                              Map<HouseholdGroup, long[]> bought, Map<HouseholdGroup, Long> spent) {
        int n = Education.values().length;
        double[] working = new double[n], earned = new double[n];
        for (int e = 0; e < n; e++) {
            for (int j = 0; j < n; j++) {
                double people = labor.placed()[e][j] + labor.atPlayers()[e][j];
                working[e] += people;
                earned[e] += people * rules.wage(baseWage, j, null);
            }
        }
        for (HouseholdGroup g : groups) {
            int c = g.householdClass().ordinal();
            int e = g.education().ordinal();
            double supply = labor.supply()[e];
            double rate = supply <= 0 ? 0 : Math.min(1, working[e] / supply);
            int emp = (int) Math.round(g.households() * rate);
            long income = supply <= 0 ? 0 : Math.round(earned[e] * g.households() / supply);
            g.setUnemployed(g.households() - emp);
            long need = 0;
            long got = 0;
            long[] w = wanted.get(g);
            long[] b = bought.getOrDefault(g, new long[Sector.values().length]);
            for (Sector s : Sector.values()) {
                if (!s.consumer()) continue;
                long base = (long) g.households() * rules.needs[c][s.ordinal()];
                need += base;
                got += Math.min(base, b[s.ordinal()]);
            }
            int fulfilled = need == 0 ? BPS : (int) (got * BPS / need);
            g.setDay(emp, income, spent.getOrDefault(g, 0L), w == null ? 0 : fulfilled);
        }
    }

    private void recordDay(Ledger ledger, EventJournal events, NpcRules rules, long day, double[] fill) {
        int employed = 0;
        int households = 0;
        long fulfilledWeighted = 0;
        for (HouseholdGroup g : groups) {
            employed += g.employed();
            households += g.households();
            fulfilledWeighted += (long) g.fulfilledBps() * g.households();
        }
        int employmentBps = households == 0 ? 0 : employed * BPS / households;
        int fulfilled = households == 0 ? 0 : (int) (fulfilledWeighted / households);
        DaySummary summary = new DaySummary(day, employmentBps, householdMoney(ledger), step(rules, sectorPrice(Sector.FOOD)),
                step(rules, sectorPrice(Sector.CRAFTS)), step(rules, sectorPrice(Sector.HOUSING)), fulfilled, activeFirms().size());
        history.addLast(summary);
        while (history.size() > HISTORY_DAYS) history.removeFirst();
        events.record(day, "npc_city_daily", EventVisibility.PUBLIC, city, summary.householdMoney(), Map.of(
                "employment_bps", Integer.toString(employmentBps), "fulfilled_bps", Integer.toString(fulfilled),
                "food_price", Long.toString(summary.foodPrice()), "crafts_price", Long.toString(summary.craftsPrice()),
                "housing_price", Long.toString(summary.housingPrice()), "firms", Integer.toString(summary.activeFirms())));
    }

    // ---------------------------------------------------------------- pomocné

    public List<HouseholdGroup> groupsOf(HouseholdClass c) {
        List<HouseholdGroup> out = new ArrayList<>();
        for (HouseholdGroup g : groups) if (g.householdClass() == c) out.add(g);
        return out;
    }

    private void post(Ledger ledger, EventJournal events, TxType type, List<Leg> legs, String memo, long day) {
        if (legs.isEmpty()) return;
        TxResult result = ledger.post(type, legs, memo, null, day, day * 24_000L);
        if (!result.ok()) {
            // Nemalo by nastať (sumy sú vopred obmedzené zostatkami). Nič sa nezapísalo – zaznamenať a pokračovať.
            events.record(day, "npc_tx_rejected", EventVisibility.PRIVATE, city, legs.size(), Map.of(
                    "type", type.name(), "reason", result.reason().name()));
        }
    }

    private static long ceilDiv(long a, long b) { return (a + b - 1) / b; }

    private static double[] toDoubles(int[] values) {
        double[] out = new double[values.length];
        for (int i = 0; i < values.length; i++) out[i] = values[i];
        return out;
    }

    /** Rozdelí celé číslo podľa váh metódou najväčších zvyškov (súčet výsledku = {@code total}). */
    static long[] apportion(long total, double[] weights) {
        long[] out = new long[weights.length];
        if (weights.length == 0 || total <= 0) return out;
        double sum = 0;
        for (double w : weights) sum += Math.max(0, w);
        if (sum <= 0) {
            out[0] = total;
            return out;
        }
        long used = 0;
        double[] rest = new double[weights.length];
        for (int i = 0; i < weights.length; i++) {
            double exact = total * Math.max(0, weights[i]) / sum;
            out[i] = (long) Math.floor(exact);
            rest[i] = exact - out[i];
            used += out[i];
        }
        while (used < total) {
            int best = 0;
            for (int i = 1; i < rest.length; i++) if (rest[i] > rest[best]) best = i;
            out[best]++;
            rest[best] = -1;
            used++;
        }
        return out;
    }
}
