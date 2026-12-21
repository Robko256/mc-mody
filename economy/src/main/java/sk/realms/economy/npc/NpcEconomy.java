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
import sk.realms.economy.core.EventJournal;
import sk.realms.economy.core.EventVisibility;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.Leg;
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

    public NpcEconomy(String city) {
        this.city = city;
    }

    /** Nové mesto podľa pravidiel. Účty a počiatočný majetok vzniknú pri prvom dni ({@link #onNewDay}). */
    public static NpcEconomy create(NpcRules rules) {
        NpcEconomy economy = new NpcEconomy(CITY);
        for (HouseholdClass c : HouseholdClass.values()) {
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
        for (HouseholdGroup g : economy.groups) economy.setInitialShares(rules, g);
        return economy;
    }

    // ---------------------------------------------------------------- prístup

    public String city() { return city; }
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

    /** Pripojí trh v meste (míľnik „trh“). Bez neho platí index 100 %. */
    public void setMarket(MarketPort port) { market = port == null ? MarketPort.NONE : port; }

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
    public int advanceTo(Ledger ledger, EventJournal events, NpcRules rules, long currentDay) {
        if (currentDay - lastProcessedDay > 1) lastProcessedDay = currentDay - 1;
        int processed = 0;
        while (lastProcessedDay < currentDay) {
            lastProcessedDay++;
            onNewDay(ledger, events, rules, lastProcessedDay);
            processed++;
        }
        return processed;
    }

    public void onNewDay(Ledger ledger, EventJournal events, NpcRules rules, long day) {
        lastProcessedDay = Math.max(lastProcessedDay, day);
        ensureAccounts(ledger, day);
        if (!seeded) seed(ledger, events, rules, day);
        Random rnd = new Random(SEED_BASE ^ (day * 0x9E3779B97F4A7C15L));
        Map<String, Long> cash = new HashMap<>();
        for (NpcFirm f : firms) cash.put(f.accountId(), ledger.balance(f.accountId()));
        for (HouseholdGroup g : groups) cash.put(g.accountId(), ledger.balance(g.accountId()));
        for (NpcBank b : banks) cash.put(b.accountId(), ledger.balance(b.accountId()));

        List<NpcFirm> active = activeFirms();
        double[] fill = laborFill(rules, active);
        Map<NpcFirm, Double> paidRatio = payWages(ledger, events, rules, active, fill, cash, day);

        // Kapacita firiem dnes.
        Map<NpcFirm, Long> capacity = new LinkedHashMap<>();
        for (NpcFirm f : active) {
            double noise = 1 + (rnd.nextDouble() * 2 - 1) * noiseFor(f.style());
            double eff = effectiveWorkers(rules, f, fill) * paidRatio.getOrDefault(f, 1.0);
            capacity.put(f, Math.max(0, Math.round(eff * rules.productivity[f.sector().ordinal()] * noise)));
        }
        int[] index = new int[Sector.values().length];
        for (Sector s : Sector.values()) index[s.ordinal()] = Math.max(1, market.priceIndexBps(city, s, day));

        // Dopyt domácností a nákupy.
        Map<NpcFirm, Long> rawDemand = new HashMap<>();
        long[] sectorDemand = new long[Sector.values().length];
        long[] sectorSold = new long[Sector.values().length];
        Map<HouseholdGroup, long[]> wanted = householdDemand(rules, capacity, index, cash);
        List<Leg> sales = new ArrayList<>();
        Map<HouseholdGroup, Long> spent = new HashMap<>();
        Map<HouseholdGroup, long[]> boughtUnits = new HashMap<>();
        for (Sector s : Sector.values()) {
            if (!s.consumer()) continue;
            long demand = 0;
            for (long[] w : wanted.values()) demand += w[s.ordinal()];
            sectorDemand[s.ordinal()] = demand;
            Map<NpcFirm, Long> sold = allocate(rules, s, demand, capacity, index, rawDemand);
            long soldUnits = 0;
            double revenue = 0;
            for (Map.Entry<NpcFirm, Long> e : sold.entrySet()) {
                soldUnits += e.getValue();
                revenue += e.getValue() * effectivePrice(e.getKey(), index) / (double) BPS;
            }
            sectorSold[s.ordinal()] = soldUnits;
            if (demand == 0 || soldUnits == 0) continue;
            double fulfilled = soldUnits / (double) demand;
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

        // Suroviny: remeslá kupujú od baníctva.
        long inputDemand = 0;
        Map<NpcFirm, Long> inputUnits = new LinkedHashMap<>();
        for (NpcFirm f : active) {
            if (f.sector() != Sector.CRAFTS) continue;
            long sold = soldOf(f, rawDemand, capacity);
            long need = sold * rules.craftsInputBps / BPS;
            inputUnits.put(f, need);
            inputDemand += need;
        }
        sectorDemand[Sector.MINING.ordinal()] = inputDemand;
        Map<NpcFirm, Long> minerSold = allocate(rules, Sector.MINING, inputDemand, capacity, index, rawDemand);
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
        recordGroups(rules, fill, wanted, boughtUnits, spent);
        shiftBankShares(rules);

        if (day % 7 == 0) weekly(ledger, events, rules, day);
        recordDay(ledger, events, rules, day, fill);
    }

    // ---------------------------------------------------------------- účty a počiatočný stav

    private void ensureAccounts(Ledger ledger, long day) {
        ledger.openAccount(clearingAccountId(), AccountKind.HOUSEHOLD, "", "npc.clearing", day);
        for (HouseholdGroup g : groups) ledger.openAccount(g.accountId(), AccountKind.HOUSEHOLD, "", "npc.group." + g.key(), day);
        for (NpcBank b : banks) ledger.openAccount(b.accountId(), AccountKind.BANK, "", b.nameKey(), day);
        for (NpcFirm f : firms) ledger.openAccount(f.accountId(), AccountKind.COMPANY, "", f.nameKey(), day);
    }

    /** Raz za život sveta: počiatočné úspory domácností, kapitál firiem a bánk (nové peniaze od CB, verejne zapísané). */
    private void seed(Ledger ledger, EventJournal events, NpcRules rules, long day) {
        List<Leg> legs = new ArrayList<>();
        long total = 0;
        for (HouseholdGroup g : groups) {
            long amount = (long) g.households() * rules.seedSavings[g.householdClass().ordinal()];
            if (amount > 0) legs.add(new Leg(Ledger.ISSUANCE, g.accountId(), amount));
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

    private void setInitialShares(NpcRules rules, HouseholdGroup g) {
        int[] target = targetShares(rules, g);
        g.bankShares().clear();
        for (int i = 0; i < banks.size(); i++) g.bankShares().put(banks.get(i).id(), target[i]);
    }

    // ---------------------------------------------------------------- práca a mzdy

    /** Aká časť dopytu firiem po pracovníkoch danej triedy sa dá obsadiť (domácností je obmedzene). */
    private double[] laborFill(NpcRules rules, List<NpcFirm> active) {
        double[] demand = new double[HouseholdClass.values().length];
        for (NpcFirm f : active) {
            int[] mix = rules.workerMix[f.sector().ordinal()];
            for (int c = 0; c < demand.length; c++) demand[c] += f.workers() * mix[c] / (double) BPS;
        }
        double[] fill = new double[demand.length];
        for (int c = 0; c < demand.length; c++) {
            fill[c] = demand[c] <= 0 ? 1 : Math.min(1, rules.households[c] / demand[c]);
        }
        return fill;
    }

    private static double effectiveWorkers(NpcRules rules, NpcFirm f, double[] fill) {
        int[] mix = rules.workerMix[f.sector().ordinal()];
        double eff = 0;
        for (int c = 0; c < mix.length; c++) eff += f.workers() * mix[c] / (double) BPS * fill[c];
        return eff;
    }

    private Map<NpcFirm, Double> payWages(Ledger ledger, EventJournal events, NpcRules rules, List<NpcFirm> active,
                                          double[] fill, Map<String, Long> cash, long day) {
        Map<NpcFirm, Double> paidRatio = new HashMap<>();
        double[] payroll = new double[HouseholdClass.values().length];
        List<Leg> legs = new ArrayList<>();
        long totalPaid = 0;
        for (NpcFirm f : active) {
            int[] mix = rules.workerMix[f.sector().ordinal()];
            double[] parts = new double[mix.length];
            double bill = 0;
            for (int c = 0; c < mix.length; c++) {
                parts[c] = f.workers() * mix[c] / (double) BPS * fill[c] * rules.wage[c];
                bill += parts[c];
            }
            long due = Math.round(bill);
            if (due <= 0) continue;
            if (cash.get(f.accountId()) < due) borrow(ledger, events, rules, f, due * 7 - cash.get(f.accountId()), cash, day);
            long available = cash.get(f.accountId());
            long paid = Math.min(available, due);
            double ratio = paid / (double) due;
            paidRatio.put(f, ratio);
            if (paid <= 0) continue;
            for (int c = 0; c < mix.length; c++) payroll[c] += parts[c] * ratio;
            cash.merge(f.accountId(), -paid, Long::sum);
            f.addCost(paid);
            legs.add(new Leg(f.accountId(), clearingAccountId(), paid));
            totalPaid += paid;
        }
        if (totalPaid == 0) return paidRatio;
        // Mzdy triedy sa rozdelia medzi jej skupiny podľa počtu domácností (zamestnanosť je v triede rovnaká).
        long[] perClass = apportion(totalPaid, payroll);
        for (HouseholdClass c : HouseholdClass.values()) {
            List<HouseholdGroup> members = groupsOf(c);
            double[] w = new double[members.size()];
            for (int i = 0; i < w.length; i++) w[i] = members.get(i).households();
            long[] split = apportion(perClass[c.ordinal()], w);
            for (int i = 0; i < split.length; i++) {
                if (split[i] <= 0) continue;
                HouseholdGroup g = members.get(i);
                cash.merge(g.accountId(), split[i], Long::sum);
                legs.add(new Leg(clearingAccountId(), g.accountId(), split[i]));
            }
        }
        post(ledger, events, TxType.NPC_WAGES, legs, "npc wages", day);
        return paidRatio;
    }

    /** Úver od banky firmy: do limitu firmy a do kapitálu banky nad minimum. */
    private void borrow(Ledger ledger, EventJournal events, NpcRules rules, NpcFirm f, long wanted, Map<String, Long> cash, long day) {
        NpcBank bank = bank(f.bankId());
        if (bank == null || wanted <= 0) return;
        long limit = Math.round(rules.wagePerWorker(f.sector()) * Math.max(1, f.workers()) * rules.maxLoanDays);
        long bankFree = cash.getOrDefault(bank.accountId(), 0L) - rules.bankMinCapital;
        long amount = Math.min(wanted, Math.min(limit - f.loan(), bankFree));
        if (amount <= 0) return;
        TxResult result = ledger.transfer(TxType.NPC_LOAN, bank.accountId(), f.accountId(), amount, "npc loan " + f.id(),
                null, day, day * 24_000L);
        if (!result.ok()) return;
        f.addLoan(amount);
        cash.merge(bank.accountId(), -amount, Long::sum);
        cash.merge(f.accountId(), amount, Long::sum);
        events.record(day, "npc_firm_loan", EventVisibility.PRIVATE, f.accountId(), amount, Map.of("bank", bank.id()));
    }

    // ---------------------------------------------------------------- dopyt a trh

    private Map<HouseholdGroup, long[]> householdDemand(NpcRules rules, Map<NpcFirm, Long> capacity, int[] index, Map<String, Long> cash) {
        Map<HouseholdGroup, long[]> out = new LinkedHashMap<>();
        Sector[] priority = {Sector.FOOD, Sector.HOUSING, Sector.CRAFTS};
        long[] price = new long[Sector.values().length];
        for (Sector s : Sector.values()) price[s.ordinal()] = avgPrice(s, capacity, index);
        for (HouseholdGroup g : groups) {
            long[] units = new long[Sector.values().length];
            int c = g.householdClass().ordinal();
            int t = g.temperament().ordinal();
            long budget = cash.get(g.accountId());
            for (Sector s : priority) {
                if (price[s.ordinal()] <= 0) continue;
                long want = (long) g.households() * rules.needs[c][s.ordinal()];
                if (s == Sector.CRAFTS) {
                    want = want * rules.craftsNeedBps[t] / BPS;
                    long extraMoney = budget * rules.wealthSpendBps[t] / BPS;
                    want += extraMoney * BPS / price[s.ordinal()];
                }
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

    /**
     * Rozdelí dopyt sektora medzi firmy podľa kapacity a ceny (trhové podiely, nie víťaz berie všetko). Do
     * {@code rawDemand} zapíše nekrátený dopyt po firme (podklad pre nábor).
     */
    private Map<NpcFirm, Long> allocate(NpcRules rules, Sector s, long demand, Map<NpcFirm, Long> capacity, int[] index,
                                        Map<NpcFirm, Long> rawDemand) {
        Map<NpcFirm, Long> sold = new LinkedHashMap<>();
        List<NpcFirm> sellers = new ArrayList<>();
        for (NpcFirm f : capacity.keySet()) if (f.sector() == s) sellers.add(f);
        if (sellers.isEmpty() || demand <= 0) return sold;
        double avg = avgPrice(s, capacity, index);
        double[] weight = new double[sellers.size()];
        double sum = 0;
        for (int i = 0; i < weight.length; i++) {
            NpcFirm f = sellers.get(i);
            // Váha = odmocnina veľkosti firmy × cenová konkurencieschopnosť (veľký nevyhráva všetko).
            weight[i] = Math.sqrt(Math.max(1, f.workers())) * Math.pow(avg / Math.max(1, effectivePrice(f, index)), rules.priceElasticity);
            sum += weight[i];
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

    // ---------------------------------------------------------------- prispôsobenie firiem

    private long fairPrice(NpcRules rules, NpcFirm f, long miningPrice) {
        double labor = rules.wagePerWorker(f.sector()) * 100.0 * BPS / rules.productivity[f.sector().ordinal()];
        double input = f.sector() == Sector.CRAFTS ? miningPrice * rules.craftsInputBps / (double) BPS : 0;
        int competitors = 0;
        for (NpcFirm o : firms) if (o.active() && o.sector() == f.sector()) competitors++;
        int margin = rules.marginBps[f.sector().ordinal()] - rules.competitorDiscountBps * Math.max(0, competitors - 1);
        if (f.style() == FirmStyle.SPECULATIVE) margin += 500;
        margin = Math.max(rules.minMarginBps, margin);
        return Math.max(1, Math.round((labor / 100.0 + input) * (BPS + margin) / BPS * (BPS + f.scarcityBps()) / BPS));
    }

    private void adaptFirms(NpcRules rules, List<NpcFirm> active, double[] fill, Map<NpcFirm, Double> paidRatio, Random rnd) {
        long miningPrice = avgPrice(Sector.MINING, null, null);
        for (NpcFirm f : active) {
            double perWorker = rules.productivity[f.sector().ordinal()] * Math.max(0.1, effectiveWorkers(rules, f, fill) / Math.max(1, f.workers()));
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
            f.setPrice(fairPrice(rules, f, miningPrice));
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

    /** Cieľové podiely bánk pre skupinu podľa povahy: úrok, sieť, reputácia (súčet 10 000). */
    int[] targetShares(NpcRules rules, HouseholdGroup g) {
        int n = banks.size();
        int[] out = new int[n];
        if (n == 0) return out;
        double maxRate = 1;
        double maxNet = 1;
        for (NpcBank b : banks) {
            maxRate = Math.max(maxRate, b.depositRateBps());
            maxNet = Math.max(maxNet, b.network());
        }
        int[] w = rules.bankWeights[g.temperament().ordinal()];
        double[] score = new double[n];
        for (int i = 0; i < n; i++) {
            NpcBank b = banks.get(i);
            double s = 0.15 + (w[0] * b.depositRateBps() / maxRate + w[1] * b.network() / maxNet + w[2] * b.reputation() / 100.0) / BPS;
            score[i] = s * s;
        }
        long[] split = apportion(BPS, score);
        for (int i = 0; i < n; i++) out[i] = (int) split[i];
        return out;
    }

    /** Vklady sa presúvajú pomaly: každý deň len časť rozdielu k cieľu (verný takmer vôbec). */
    private void shiftBankShares(NpcRules rules) {
        for (HouseholdGroup g : groups) {
            int[] target = targetShares(rules, g);
            int speed = rules.switchSpeedBps[g.temperament().ordinal()];
            double[] next = new double[banks.size()];
            for (int i = 0; i < banks.size(); i++) {
                int current = g.share(banks.get(i).id());
                next[i] = current + (target[i] - current) * (double) speed / BPS;
            }
            long[] split = apportion(BPS, next);
            for (int i = 0; i < banks.size(); i++) g.bankShares().put(banks.get(i).id(), (int) split[i]);
        }
    }

    // ---------------------------------------------------------------- 7-dňová dávka

    private void weekly(Ledger ledger, EventJournal events, NpcRules rules, long day) {
        Map<String, Long> cash = new HashMap<>();
        for (NpcFirm f : firms) cash.put(f.accountId(), ledger.balance(f.accountId()));
        for (HouseholdGroup g : groups) cash.put(g.accountId(), ledger.balance(g.accountId()));
        for (NpcBank b : banks) cash.put(b.accountId(), ledger.balance(b.accountId()));

        // Úroky z úverov firiem bankám.
        List<Leg> interest = new ArrayList<>();
        for (NpcFirm f : activeFirms()) {
            NpcBank b = bank(f.bankId());
            if (b == null || f.loan() <= 0) continue;
            long due = Math.max(1, f.loan() * b.loanRateBps() / BPS);
            long pay = Math.min(due, cash.get(f.accountId()));
            if (pay <= 0) continue;
            cash.merge(f.accountId(), -pay, Long::sum);
            cash.merge(b.accountId(), pay, Long::sum);
            f.addCost(pay);
            b.addInterestEarned(pay);
            interest.add(new Leg(f.accountId(), b.accountId(), pay));
        }
        // Úroky z vkladov domácnostiam (banka platí z vlastného kapitálu, nanajvýš čo má).
        for (NpcBank b : banks) {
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
        post(ledger, events, TxType.NPC_INTEREST, interest, "npc interest", day);

        // Splátky, dividendy a výsledok firiem.
        List<Leg> repay = new ArrayList<>();
        double[] dividendByClass = new double[HouseholdClass.values().length];
        List<Leg> dividends = new ArrayList<>();
        long dividendTotal = 0;
        for (NpcFirm f : activeFirms()) {
            long dailyCost = Math.max(1, f.costsWeek() / 7);
            long reserve = dailyCost * rules.reserveDays;
            long surplus = cash.get(f.accountId()) - reserve;
            NpcBank b = bank(f.bankId());
            if (surplus > 0 && f.loan() > 0 && b != null) {
                long amount = Math.min(f.loan(), Math.max(1, surplus * rules.loanRepayBps / BPS));
                repay.add(new Leg(f.accountId(), b.accountId(), amount));
                cash.merge(f.accountId(), -amount, Long::sum);
                cash.merge(b.accountId(), amount, Long::sum);
                f.reduceLoan(amount);
                surplus -= amount;
            }
            long dividend = 0;
            if (surplus > 0 && f.revenueWeek() > f.costsWeek()) {
                dividend = surplus * rules.dividendPayoutBps / BPS;
                if (dividend > 0) {
                    cash.merge(f.accountId(), -dividend, Long::sum);
                    dividends.add(new Leg(f.accountId(), clearingAccountId(), dividend));
                    dividendTotal += dividend;
                }
            }
            f.closeWeek(dividend);
            events.record(day, "npc_firm_week", EventVisibility.PUBLIC, f.accountId(), f.lastWeekProfit(), Map.of(
                    "firm", f.id(), "sector", f.sector().key(), "style", f.style().key(),
                    "revenue", Long.toString(f.lastWeekRevenue()), "dividend", Long.toString(dividend),
                    "workers", Integer.toString(f.workers()), "price", Long.toString(f.priceCenti()),
                    "debt", Long.toString(f.loan())));
        }
        post(ledger, events, TxType.NPC_LOAN_REPAYMENT, repay, "npc repay", day);
        if (dividendTotal > 0) {
            for (int c = 0; c < dividendByClass.length; c++) dividendByClass[c] = rules.dividendSplitBps[c];
            long[] perClass = apportion(dividendTotal, dividendByClass);
            for (HouseholdClass c : HouseholdClass.values()) {
                List<HouseholdGroup> members = groupsOf(c);
                double[] w = new double[members.size()];
                for (int i = 0; i < w.length; i++) w[i] = members.get(i).households();
                long[] split = apportion(perClass[c.ordinal()], w);
                for (int i = 0; i < split.length; i++) {
                    if (split[i] <= 0) continue;
                    cash.merge(members.get(i).accountId(), split[i], Long::sum);
                    dividends.add(new Leg(clearingAccountId(), members.get(i).accountId(), split[i]));
                }
            }
            post(ledger, events, TxType.NPC_DIVIDEND, dividends, "npc dividends", day);
        }

        bankruptcies(ledger, events, rules, day, cash);
        foundFirm(ledger, events, rules, day, cash);
        adjustBanks(ledger, events, day);
        java.util.Arrays.fill(demandWeek, 0);
        java.util.Arrays.fill(soldWeek, 0);
    }

    private void bankruptcies(Ledger ledger, EventJournal events, NpcRules rules, long day, Map<String, Long> cash) {
        for (NpcFirm f : activeFirms()) {
            long dailyBill = Math.round(rules.wagePerWorker(f.sector()) * Math.max(1, f.workers()));
            // Dlhodobá strata a peniaze ani na jednodňovú mzdu (banka už nepožičala) = krach.
            boolean trouble = f.lossWeeks() >= rules.bankruptcyLossWeeks && cash.get(f.accountId()) < dailyBill;
            if (!trouble) continue;
            if (f.founding()) {
                // Zakladajúca firma mesta nekrachuje: prepustí tretinu ľudí a pokračuje s menším výkonom.
                f.setWorkers(Math.max(1, f.workers() * 2 / 3));
                events.record(day, "npc_firm_trouble", EventVisibility.PUBLIC, f.accountId(), f.loan(), Map.of(
                        "firm", f.id(), "workers", Integer.toString(f.workers())));
                continue;
            }
            NpcBank b = bank(f.bankId());
            long rest = cash.get(f.accountId());
            if (rest > 0 && b != null) {
                ledger.transfer(TxType.NPC_BANKRUPTCY, f.accountId(), b.accountId(), rest, "npc bankruptcy " + f.id(),
                        "npc-bankrupt:" + f.id(), day, day * 24_000L);
                cash.merge(f.accountId(), -rest, Long::sum);
                cash.merge(b.accountId(), rest, Long::sum);
            }
            long lost = Math.max(0, f.loan() - rest);
            if (b != null && lost > 0) b.setReputation(b.reputation() - 2);
            f.reduceLoan(f.loan());
            f.close();
            events.record(day, "npc_firm_bankrupt", EventVisibility.PUBLIC, f.accountId(), lost, Map.of(
                    "firm", f.id(), "sector", f.sector().key(), "bank", f.bankId(), "recovered", Long.toString(Math.max(0, rest))));
        }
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
        NpcBank lender = null;
        for (NpcBank b : banks) if (lender == null || b.loanRateBps() < lender.loanRateBps()) lender = b;
        long no = nextFirmNo++;
        String founder = FOUNDER_NAMES[(int) ((no - 1) % FOUNDER_NAMES.length)];
        FirmStyle style = no % 3 == 0 ? FirmStyle.SPECULATIVE : (no % 2 == 0 ? FirmStyle.GROWTH : FirmStyle.STABLE);
        NpcFirm firm = new NpcFirm("new_" + no, best, style, lender == null ? "" : lender.id(),
                "realms_economy.npc.new_firm." + best.key(), founder, false, day, 3, 1);
        firms.add(firm);
        firm.setPrice(fairPrice(rules, firm, avgPrice(Sector.MINING, null, null)));
        ledger.openAccount(firm.accountId(), AccountKind.COMPANY, "", firm.nameKey(), day);
        TxResult result = ledger.transfer(TxType.NPC_INVESTMENT, investor.accountId(), firm.accountId(), rules.foundingCapital,
                "npc founding " + firm.id(), "npc-found:" + city + ":" + no, day, day * 24_000L);
        if (!result.ok()) {
            firm.close();
            return;
        }
        cash.merge(investor.accountId(), -rules.foundingCapital, Long::sum);
        events.record(day, "npc_firm_founded", EventVisibility.PUBLIC, firm.accountId(), rules.foundingCapital, Map.of(
                "firm", firm.id(), "sector", best.key(), "founder", founder, "style", style.key(),
                "shortage_bps", Long.toString(bestShortage)));
    }

    /** NPC banka: pri nízkom kapitáli zníži úrok z vkladov a stráca reputáciu, pri vysokom úrok zvýši. */
    private void adjustBanks(Ledger ledger, EventJournal events, long day) {
        for (NpcBank b : banks) {
            long capital = ledger.balance(b.accountId());
            if (capital < b.targetCapital() * 4 / 5) b.setDepositRate(b.depositRateBps() - 2);
            else if (capital > b.targetCapital() * 3 / 2) b.setDepositRate(Math.min(60, b.depositRateBps() + 2));
            if (capital < b.targetCapital() / 2) b.setReputation(b.reputation() - 1);
            else if (capital >= b.targetCapital() && b.reputation() < 80) b.setReputation(b.reputation() + 1);
            events.record(day, "npc_bank_week", EventVisibility.PUBLIC, b.accountId(), capital, Map.of(
                    "bank", b.id(), "deposits", Long.toString(deposits(ledger, b.id())),
                    "deposit_rate_bps", Integer.toString(b.depositRateBps()), "reputation", Integer.toString(b.reputation()),
                    "interest_paid", Long.toString(b.interestPaidWeek()), "interest_earned", Long.toString(b.interestEarnedWeek())));
            b.resetWeek();
        }
    }

    // ---------------------------------------------------------------- štatistika

    private void recordGroups(NpcRules rules, double[] fill, Map<HouseholdGroup, long[]> wanted,
                              Map<HouseholdGroup, long[]> bought, Map<HouseholdGroup, Long> spent) {
        double[] employed = new double[HouseholdClass.values().length];
        for (NpcFirm f : activeFirms()) {
            int[] mix = rules.workerMix[f.sector().ordinal()];
            for (int c = 0; c < mix.length; c++) employed[c] += f.workers() * mix[c] / (double) BPS * fill[c];
        }
        for (HouseholdGroup g : groups) {
            int c = g.householdClass().ordinal();
            double rate = rules.households[c] == 0 ? 0 : Math.min(1, employed[c] / rules.households[c]);
            int emp = (int) Math.round(g.households() * rate);
            long income = Math.round(emp * (double) rules.wage[c]);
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
        DaySummary summary = new DaySummary(day, employmentBps, householdMoney(ledger), sectorPrice(Sector.FOOD),
                sectorPrice(Sector.CRAFTS), sectorPrice(Sector.HOUSING), fulfilled, activeFirms().size());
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
