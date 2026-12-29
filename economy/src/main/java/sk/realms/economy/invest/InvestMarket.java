package sk.realms.economy.invest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import sk.realms.economy.core.Tuning;
import sk.realms.economy.core.EventJournal;
import sk.realms.economy.core.EventVisibility;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxResult;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyRegistry;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.npc.FirmStyle;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.NpcEconomy;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.npc.Sector;

/**
 * Burza a fondy mesta (docs/economy/22). Jeden dávkový prepočet raz za herný deň, po NPC ekonomike.
 *
 * <p>Protistranou obchodov a fondov je účet NPC investorov {@link #MARKET_ACCOUNT}. Smie ísť do mínusu (peniaze
 * od CB), takže všetky zisky a straty sú vidieť v jednej knihe. Pri hráčskych firmách smie trh do akcií vložiť
 * najviac toľko, koľko na jeho akcie pripadá z peňazí firmy, inak by sa dali nafúknutými ziskami tlačiť peniaze.</p>
 *
 * <p>Trieda nie je vláknovo bezpečná; volá sa len zo serverového vlákna. Ukladá sa ako JSON ({@code InvestSavedData}).</p>
 */
public final class InvestMarket {
    public static final String MARKET_ACCOUNT = "market:city";
    public static final int HISTORY = Listing.HISTORY;
    /** Dlhá nálada okolo akcie: denný krok podľa typu firmy a ako pomaly sa vracia k nule (dni). */
    private static final double[] DRIFT = {0.007, 0.010, 0.014};
    /** Dlhý trend sa vracia k nule asi za dve tretiny roka, bežný zisk sa hýbe tri roky. */
    private static final double DRIFT_YEARS = 250 / 364.0;
    private static final double NORMAL_YEARS = 3;
    private static final double[] NOISE = {0.01, 0.025, 0.05};
    private static final double[] REVERT = {0.25, 0.15, 0.08};
    public static final long MIN_INVEST = 10;

    /** Dôvod odmietnutia; kľúč prekladu {@code realms_economy.exchange.refusal.<name>}. */
    public enum Refusal {
        NONE, NOT_FOUND, NOT_TRADING, NO_SHARES, NOT_ENOUGH_SHARES, FUNDS, AMOUNT, NOT_OWNER, NOT_JOINT_STOCK,
        CAPITAL, REPORTS, FLOAT, MARKET_LIMIT, ALREADY, NOT_ALL_SHARES, NOT_INVESTMENT_COMPANY, COMPANY_FUNDS,
        AT_BOARD, TOO_MANY_ORDERS;

        public String translationKey() { return "realms_economy.exchange.refusal." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    public record Result(Refusal refusal, long amount) {
        static Result ok(long amount) { return new Result(Refusal.NONE, amount); }
        static Result no(Refusal r) { return new Result(r, 0); }
        public boolean ok() { return refusal == Refusal.NONE; }
    }

    /** Všetko, čo burza číta a kam píše. */
    public record Ctx(Ledger ledger, EventJournal events, CompanyRegistry companies, NpcEconomy npc, InvestRules rules,
                      int rateBps, long inflationBps, long day) {
        long time() { return day * 24_000L; }
    }

    /** Pobočky v cudzích mestách a vlastné peniaze spoločností. */
    public BranchBook branches = new BranchBook();
    public long seed = 1;
    public long lastDay = -1;
    public Map<String, Listing> listings = new LinkedHashMap<>();
    public Map<String, Fund> funds = new LinkedHashMap<>();
    public List<Shock> shocks = new ArrayList<>();
    /** Čisté peniaze, ktoré trh vložil do akcií hráčskej firmy (kúpil − predal). */
    public Map<String, Long> marketOutlay = new LinkedHashMap<>();
    /** Posledných 7 denných výnosov surovín (priemer chráni pred manipuláciou). */
    public List<Double> commodity = new ArrayList<>();
    /** Denný výnos indexu burzy (pre fondy a obrazovku). */
    public List<Long> index = new ArrayList<>();

    /** Pokyny maklérom (čakajúce a vybavené za posledných 14 dní). */
    public List<BrokerOrder> orders = new ArrayList<>();
    public long nextOrder = 1;
    /** Vybraný maklér hráča: účet → firma (prázdne = Mestská investičná). */
    public Map<String, String> brokers = new LinkedHashMap<>();
    /** Poplatok za pokyn, ktorý si určila investičná spoločnosť. */
    public Map<String, Integer> brokerFees = new LinkedHashMap<>();

    /** Maklér, cez ktorého domácnosti tento týždeň obchodovali: účet skupiny → firma (prázdne = Mestská investičná). */
    public Map<String, String> npcBrokers = new LinkedHashMap<>();
    /** Poplatky od klientov, ktoré spoločnosť zarobila za posledných 7 dní (dnešok je posledný). */
    public Map<String, List<Long>> earned = new LinkedHashMap<>();

    /** Do koľkých tikov po prepočte príde výnos na účet: 3 herné hodiny. */
    public static final int PAYOUT_TICKS = 3_000;
    /** Poplatok za správu fondu je v % za herný rok. */
    /** Odchýlky boli nastavené na rok 364 dní; pri kratšom hernom roku sa denný pohyb zväčší tak, aby ročný ostal rovnaký. */
    private static double pace(InvestRules r) {
        return Math.sqrt(364.0 / r.rateDays());
    }
    public static final int MAX_ORDERS = 10;
    public static final int DEFAULT_BROKER_BPS = 50;
    /** Bežný strop poplatku makléra; vyšší hra dovolí (klienti však pôjdu k lacnejšiemu), aj záporný (spoločnosť klientom platí). {@link #FEE_HARD} bráni len pretečeniu. */
    public static final int MAX_BROKER_BPS = 300, FEE_HARD = 1_000_000;
    /** Bežné stropy poplatkov fondu v poradí vstup, správa, výkon, výstup (do 24. 12. tvrdé). */
    public static final int[] FUND_USUAL = {500, 300, 2_000, 300};

    // ---------------------------------------------------------------- prístup

    public static void ensureAccounts(Ledger ledger, long day) {
        ledger.openCreditAccount(MARKET_ACCOUNT, "", "exchange.market", day);
    }

    /** Dopyt po sektore podľa udalostí a krízy, 10 000 = bez zmeny. */
    public int demandBps(Sector sector, long day) {
        int bps = 10_000;
        for (Shock s : shocks) if (s.active(day) && (s.sector() < 0 || s.sector() == sector.ordinal())) bps += s.effectBps();
        return Math.max(4_000, Math.min(17_000, bps));
    }

    public Shock crisis(long day) {
        for (Shock s : shocks) if (s.sector() < 0 && s.active(day)) return s;
        return null;
    }

    public NpcFirm firm(NpcEconomy npc, String id) {
        for (NpcFirm f : npc.firms()) if (f.id().equals(id)) return f;
        return null;
    }

    /** Koľko akcií firmy drží účet. */
    public long shares(Ctx c, Listing l, String account) {
        if (!l.npc) return l.holders.getOrDefault(account, 0L);
        NpcFirm f = firm(c.npc(), l.id);
        return f == null ? 0 : f.owners().getOrDefault(account, 0) / 10;
    }

    private void move(Ctx c, Listing l, String from, String to, long n) {
        if (l.npc) {
            Map<String, Integer> owners = firm(c.npc(), l.id).owners();
            int bps = (int) (n * 10);
            owners.merge(from, -bps, Integer::sum);
            owners.merge(to, bps, Integer::sum);
            if (owners.getOrDefault(from, 0) <= 0) owners.remove(from);
        } else {
            l.holders.merge(from, -n, Long::sum);
            l.holders.merge(to, n, Long::sum);
            if (l.holders.getOrDefault(from, 0L) <= 0) l.holders.remove(from);
        }
    }

    /** Bezplatný prevod akcií medzi účtami jedného majiteľa (holding, zástava banky). Vráti počet prevedených. */
    public long transfer(Ctx c, String listingId, String from, String to, long n) {
        Listing l = listings.get(listingId);
        if (l == null || from.equals(to)) return 0;
        long held = shares(c, l, from);
        long moved = Math.min(n, held);
        if (moved <= 0) return 0;
        long cost = l.costs.getOrDefault(from, 0L) * moved / held;
        l.costs.merge(from, -cost, Long::sum);
        if (l.costs.getOrDefault(from, 0L) <= 0) l.costs.remove(from);
        l.costs.merge(to, cost, Long::sum);
        move(c, l, from, to, moved);
        return moved;
    }

    public long buyCost(InvestRules r, Listing l, long n) {
        return Math.max(1, ceil(n * l.price * (10_000 + r.spreadBps()), 1_000_000));
    }

    public long sellProceeds(InvestRules r, Listing l, long n) {
        return n * l.price * (10_000 - r.spreadBps()) / 1_000_000;
    }

    private static long ceil(long a, long b) { return (a + b - 1) / b; }

    // ---------------------------------------------------------------- obchod s akciami

    public Result buy(Ctx c, String account, String listingId, long n) {
        Listing l = listings.get(listingId);
        if (l == null) return Result.no(Refusal.NOT_FOUND);
        if (l.halted || Tuning.get("exchange.halt", 0) != 0) return Result.no(Refusal.NOT_TRADING);
        if (n <= 0 || n > Listing.SHARES) return Result.no(Refusal.AMOUNT);
        if (shares(c, l, MARKET_ACCOUNT) < n) return Result.no(Refusal.NO_SHARES);
        long cost = buyCost(c.rules(), l, n);
        if (c.ledger().balance(account) < cost) return Result.no(Refusal.FUNDS);
        TxResult tx = c.ledger().transfer(TxType.SHARE_TRADE, account, MARKET_ACCOUNT, cost, "buy " + l.id, "", c.day(), c.time());
        if (!tx.ok()) return Result.no(Refusal.FUNDS);
        move(c, l, MARKET_ACCOUNT, account, n);
        l.costs.merge(account, cost, Long::sum);
        if (!l.npc) marketOutlay.merge(l.id, -cost, Long::sum);
        impact(l, n);
        return Result.ok(cost);
    }

    public Result sell(Ctx c, String account, String listingId, long n) {
        Listing l = listings.get(listingId);
        if (l == null) return Result.no(Refusal.NOT_FOUND);
        if (l.halted || Tuning.get("exchange.halt", 0) != 0) return Result.no(Refusal.NOT_TRADING);
        if (n <= 0 || n > shares(c, l, account)) return Result.no(Refusal.NOT_ENOUGH_SHARES);
        long money = sellProceeds(c.rules(), l, n);
        if (money <= 0) return Result.no(Refusal.AMOUNT);
        if (!l.npc && marketOutlay.getOrDefault(l.id, 0L) + money > marketRoom(c, l, n)) return Result.no(Refusal.MARKET_LIMIT);
        TxResult tx = c.ledger().transfer(TxType.SHARE_TRADE, MARKET_ACCOUNT, account, money, "sell " + l.id, "", c.day(), c.time());
        if (!tx.ok()) return Result.no(Refusal.AMOUNT);
        long held = shares(c, l, account);
        l.costs.computeIfPresent(account, (a, cost) -> held == n ? null : cost - cost * n / held);
        move(c, l, account, MARKET_ACCOUNT, n);
        if (!l.npc) marketOutlay.merge(l.id, money, Long::sum);
        impact(l, -n);
        return Result.ok(money);
    }

    /**
     * Koľko najviac smie mať trh vložené v hráčskej firme, keď kúpi ďalších {@code n} akcií: časť peňazí firmy, ktorá na jeho
     * akcie pripadá. Aj keby majiteľ firmu hneď potom vyprázdnil dividendou, trh dostane späť, čo zaplatil (audit Z4).
     */
    private long marketRoom(Ctx c, Listing l, long n) {
        long cash = Math.max(0, c.ledger().balance(Company.accountId(l.id)));
        return cash * (shares(c, l, MARKET_ACCOUNT) + n) / Listing.SHARES;
    }

    /**
     * Koľko NPC investori zaplatia firme pri vstupe na burzu: hodnota podľa výsledkov, najviac podiel na jej peniazoch po vstupe
     * a nikdy viac, než už firma na účte má.
     */
    public long proceeds(Ctx c, Company co, long floatShares) { return proceeds(c, prospectus(c, co), floatShares); }

    private long proceeds(Ctx c, Listing l, long floatShares) {
        long byValue = sellProceeds(c.rules(), l, floatShares);
        long cash = Math.max(0, c.companies().company(l.id).map(co -> cash(c, co)).orElse(0L));
        long claim = floatShares >= Listing.SHARES ? cash : cash * floatShares / (Listing.SHARES - floatShares);
        return Math.min(byValue, Math.min(cash, claim));
    }

    private void impact(Listing l, long n) {
        l.orderImpact = Math.max(-0.02, Math.min(0.02, l.orderImpact + n * 0.2 / Listing.SHARES));
    }

    // ---------------------------------------------------------------- makléri (obchod na diaľku z knihy)

    /** Či firma smie byť maklérom: činná investičná spoločnosť s licenciou. */
    public static boolean canBroker(Company co) {
        return co.active() && co.type() == CompanyType.INVESTMENT_COMPANY && co.licensed();
    }

    /** Maklér hráča; ak spoločnosť medzitým zanikla, zastúpi ju Mestská investičná. */
    public String brokerOf(Ctx c, String account) { return activeBroker(c, brokers.getOrDefault(account, "")); }

    private static String activeBroker(Ctx c, String id) {
        return !id.isEmpty() && c.companies().company(id).filter(InvestMarket::canBroker).isPresent() ? id : "";
    }

    /** Mestská investičná (prázdne) a všetky činné investičné spoločnosti. */
    List<String> activeBrokers(Ctx c) {
        List<String> out = new ArrayList<>();
        out.add("");
        for (Company co : c.companies().all()) if (canBroker(co)) out.add(co.id());
        return out;
    }

    /** Či má fond činného správcu; do fondu zatvorenej spoločnosti domácnosti nevkladajú a postupne z neho odídu. */
    boolean managed(Ctx c, Fund f) { return f.companyId.isEmpty() || !activeBroker(c, f.companyId).isEmpty(); }

    public void earn(String companyId, long amount) {
        if (companyId.isEmpty() || amount <= 0) return;
        List<Long> days = earned.computeIfAbsent(companyId, k -> new ArrayList<>(List.of(0L)));
        days.set(days.size() - 1, days.getLast() + amount);
    }

    public long earnedWeek(String companyId) {
        return earned.getOrDefault(companyId, List.of()).stream().mapToLong(Long::longValue).sum();
    }

    /** Domácnosti a hráči, ktorí majú peniaze vo fonde. */
    public int clients(Ctx c, Fund f) {
        int n = 0;
        java.util.Set<String> groups = new java.util.HashSet<>();
        for (HouseholdGroup g : c.npc().groups()) {
            groups.add(g.accountId());
            n += NpcInvestors.households(this, g, f);
        }
        for (String account : f.holders.keySet()) if (!groups.contains(account)) n += account.startsWith("trade:") ? BranchBook.clients(f.value(account)) : 1;
        return n;
    }

    /** Domácnosti, ktoré tento týždeň obchodovali cez makléra, a hráči, ktorí si ho vybrali. */
    public int brokerClients(Ctx c, String broker) {
        int n = 0;
        for (HouseholdGroup g : c.npc().groups()) if (broker.equals(npcBrokers.get(g.accountId()))) n += g.households();
        for (String b : brokers.values()) if (b.equals(broker)) n++;
        return n;
    }

    /** Pokyn domácností: vykoná sa hneď v dennej dávke, poplatok dostane maklér. */
    void npcOrder(Ctx c, String account, String listingId, boolean buy, long n, String broker) {
        BrokerOrder o = new BrokerOrder();
        o.account = account;
        o.listing = listingId;
        o.buy = buy;
        o.shares = n;
        o.broker = broker;
        execute(c, o);
    }

    public int brokerBps(InvestRules r, String broker) {
        return broker.isEmpty() ? r.cityBrokerBps() : brokerFees.getOrDefault(broker, DEFAULT_BROKER_BPS);
    }

    public Result chooseBroker(Ctx c, String account, String broker) {
        if (!activeBroker(c, broker).equals(broker)) return Result.no(Refusal.NOT_FOUND);
        brokers.put(account, broker);
        return Result.ok(0);
    }

    public Result setBrokerFee(Ctx c, String owner, String companyId, long bps) {
        Company co = c.companies().company(companyId).orElse(null);
        if (co == null || !co.ownedBy(OwnerKind.PLAYER, owner)) return Result.no(Refusal.NOT_OWNER);
        if (!canBroker(co)) return Result.no(Refusal.NOT_INVESTMENT_COMPANY);
        brokerFees.put(companyId, (int) Math.max(-FEE_HARD, Math.min(FEE_HARD, bps)));
        return Result.ok(0);
    }

    /** Podá pokyn; vykoná ho {@link #executeOrders} po prepočte cien ďalšieho dňa. */
    public Result order(Ctx c, String account, String listingId, boolean buy, long n) {
        Listing l = listings.get(listingId);
        if (l == null) return Result.no(Refusal.NOT_FOUND);
        if (l.halted || Tuning.get("exchange.halt", 0) != 0) return Result.no(Refusal.NOT_TRADING);
        if (n <= 0 || n > Listing.SHARES) return Result.no(Refusal.AMOUNT);
        long pending = 0;
        long selling = 0;
        for (BrokerOrder o : orders) {
            if (!o.pending() || !o.account.equals(account)) continue;
            pending++;
            if (!o.buy && o.listing.equals(listingId)) selling += o.shares;
        }
        if (pending >= MAX_ORDERS) return Result.no(Refusal.TOO_MANY_ORDERS);
        if (!buy && selling + n > shares(c, l, account)) return Result.no(Refusal.NOT_ENOUGH_SHARES);
        BrokerOrder o = new BrokerOrder();
        o.id = nextOrder++;
        o.account = account;
        o.listing = listingId;
        o.name = l.name;
        o.npc = l.npc;
        o.buy = buy;
        o.shares = n;
        o.broker = brokerOf(c, account);
        o.day = c.day();
        orders.add(o);
        return Result.ok(0);
    }

    public Result cancelOrder(String account, long id) {
        return orders.removeIf(o -> o.id == id && o.pending() && o.account.equals(account)) ? Result.ok(0) : Result.no(Refusal.NOT_FOUND);
    }

    private void executeOrders(Ctx c) {
        orders.removeIf(o -> !o.pending() && o.doneDay < c.day() - 14);
        for (BrokerOrder o : orders) {
            if (!o.pending() || o.day >= c.day()) continue;
            o.doneDay = c.day();
            o.broker = activeBroker(c, o.broker);
            Result r = execute(c, o);
            o.refusal = r.refusal();
            o.amount = r.amount();
        }
    }

    private Result execute(Ctx c, BrokerOrder o) {
        int bps = brokerBps(c.rules(), o.broker);
        Listing l = listings.get(o.listing);
        if (l == null) return Result.no(Refusal.NOT_FOUND);
        Result r;
        long fee;
        if (o.buy) {
            fee = ceil(buyCost(c.rules(), l, o.shares) * bps, 10_000);
            if (c.ledger().balance(o.account) < buyCost(c.rules(), l, o.shares) + Math.max(0, fee)) return Result.no(Refusal.FUNDS);
            r = buy(c, o.account, o.listing, o.shares);
        } else {
            r = sell(c, o.account, o.listing, o.shares);
            fee = Math.min(r.amount(), ceil(r.amount() * bps, 10_000));
        }
        if (!r.ok()) return r;
        String to = o.broker.isEmpty() ? MARKET_ACCOUNT : Company.accountId(o.broker);
        if (fee < 0) {
            // Záporný poplatok: maklér klientovi za pokyn zaplatí, najviac koľko má.
            long gift = Math.min(-fee, Math.max(0, c.ledger().balance(to)));
            if (gift > 0 && c.ledger().transfer(TxType.BROKER_FEE, to, o.account, gift, "order " + o.id, "", c.day(), c.time()).ok()) o.fee = -gift;
        }
        if (fee > 0) {
            if (c.ledger().transfer(TxType.BROKER_FEE, o.account, to, fee, "order " + o.id, "", c.day(), c.time()).ok()) {
                o.fee = fee;
                earn(o.broker, fee);
            }
        }
        return Result.ok(o.buy ? r.amount() + o.fee : r.amount() - o.fee);
    }

    // ---------------------------------------------------------------- vstup hráčskych firiem

    /** Prečo firma (ešte) nemôže na burzu, alebo {@link Refusal#NONE}. */
    public Refusal listingCheck(Ctx c, String companyId) {
        Company co = c.companies().company(companyId).orElse(null);
        if (co == null || !co.active()) return Refusal.NOT_FOUND;
        if (listings.containsKey(companyId)) return Refusal.ALREADY;
        if (co.form() != LegalForm.JOINT_STOCK) return Refusal.NOT_JOINT_STOCK;
        if (c.companies().pooled(companyId) ? c.ledger().balance(co.accountId()) < c.rules().listingMinCapital() : co.capital() < c.rules().listingMinCapital()) return Refusal.CAPITAL;
        List<Long> profits = c.companies().profits(companyId);
        if (profits.size() < c.rules().listingReports()
                || profits.stream().filter(p -> p > 0).count() < c.rules().listingProfitable()) return Refusal.REPORTS;
        return Refusal.NONE;
    }

    /** Peniaze firmy na burze: podnik v spoločnej peňaženke dostane pri vstupe imanie z účtu majiteľa. */
    private static long cash(Ctx c, Company co) { return c.companies().pooled(co.id()) ? c.rules().listingMinCapital() : c.ledger().balance(co.accountId()); }

    private Listing prospectus(Ctx c, Company co) {
        Listing l = new Listing();
        l.id = co.id();
        l.name = co.name();
        l.sector = sectorOf(co.type());
        l.style = FirmStyle.STABLE;
        l.profits = new ArrayList<>(c.companies().profits(co.id()));
        l.value = earningsValue(c.rules(), l, 0, cash(c, co));
        l.price = l.value;
        return l;
    }

    /** Odhad ceny jednej akcie firmy (v centoch), keby dnes vstúpila na burzu. */
    public long estimate(Ctx c, Company co) { return prospectus(c, co).price; }

    /** Vstup na burzu: {@code floatShares} akcií kúpia NPC investori. Peniaze dostane firma, nie majiteľ; z jej účtu ide aj poplatok. */
    public Result list(Ctx c, String account, String owner, String companyId, long floatShares) {
        Company co = c.companies().company(companyId).orElse(null);
        if (co == null || !co.ownedBy(OwnerKind.PLAYER, owner)) return Result.no(Refusal.NOT_OWNER);
        Refusal check = listingCheck(c, companyId);
        if (check != Refusal.NONE) return Result.no(check);
        if (floatShares < Listing.SHARES * c.rules().listingMinFloatBps() / 10_000 || floatShares > Listing.SHARES) {
            return Result.no(Refusal.FLOAT);
        }
        if (!c.companies().separate(companyId, c.rules().listingMinCapital(), c.day(), c.time())) return Result.no(Refusal.CAPITAL);
        Listing l = prospectus(c, co);
        l.history.add(l.price);
        l.holders.put(account, Listing.SHARES);
        long money = proceeds(c, l, floatShares);
        long fee = c.rules().listingFee();
        if (money <= 0 || c.ledger().balance(co.accountId()) + money < fee) {
            c.companies().repool(c.day(), c.time());
            return Result.no(money <= 0 ? Refusal.MARKET_LIMIT : Refusal.COMPANY_FUNDS);
        }
        c.ledger().transfer(TxType.SHARE_TRADE, MARKET_ACCOUNT, co.accountId(), money, "ipo " + companyId, "", c.day(), c.time());
        if (fee > 0) {
            c.ledger().transfer(TxType.LISTING_FEE, co.accountId(), CompanyRegistry.cityAccountId(co.cityId()), fee, "listing " + companyId, "",
                    c.day(), c.time());
        }
        c.companies().capWages(companyId, c.rules().listedMaxWage(), c.day());
        listings.put(companyId, l);
        move(c, l, account, MARKET_ACCOUNT, floatShares);
        marketOutlay.put(companyId, money);
        c.events().record(c.day(), "exchange_listed", EventVisibility.PUBLIC, co.accountId(), money,
                Map.of("company", companyId, "name", co.name(), "shares", Long.toString(floatShares)));
        return Result.ok(money);
    }

    /** Dividenda hráčskej a.s.: suma z účtu firmy sa rozdelí akcionárom podľa počtu akcií. */
    public Result dividend(Ctx c, String owner, String companyId, long amount) {
        Listing l = listings.get(companyId);
        Company co = c.companies().company(companyId).orElse(null);
        if (l == null || l.npc || co == null) return Result.no(Refusal.NOT_FOUND);
        if (!co.ownedBy(OwnerKind.PLAYER, owner)) return Result.no(Refusal.NOT_OWNER);
        if (amount <= 0) return Result.no(Refusal.AMOUNT);
        if (c.ledger().balance(co.accountId()) < amount) return Result.no(Refusal.COMPANY_FUNDS);
        List<Leg> legs = new ArrayList<>();
        long left = amount;
        int i = 0;
        for (Map.Entry<String, Long> e : l.holders.entrySet()) {
            long part = ++i == l.holders.size() ? left : amount * e.getValue() / Listing.SHARES;
            left -= part;
            if (part > 0) legs.add(new Leg(co.accountId(), e.getKey(), part));
        }
        TxResult tx = c.ledger().post(TxType.DIVIDEND, legs, "dividend " + companyId, "", c.day(), c.time());
        if (!tx.ok()) return Result.no(Refusal.AMOUNT);
        for (Leg leg : legs) if (leg.to().equals(MARKET_ACCOUNT)) marketOutlay.merge(companyId, -leg.amount(), Long::sum);
        l.dividend = amount;
        c.events().record(c.day(), "exchange_dividend", EventVisibility.PUBLIC, co.accountId(), amount, Map.of("name", co.name()));
        return Result.ok(amount);
    }

    public Result delist(Ctx c, String account, String owner, String companyId) {
        Listing l = listings.get(companyId);
        if (l == null || l.npc) return Result.no(Refusal.NOT_FOUND);
        Company co = c.companies().company(companyId).orElse(null);
        if (co == null || !co.ownedBy(OwnerKind.PLAYER, owner)) return Result.no(Refusal.NOT_OWNER);
        if (shares(c, l, account) < Listing.SHARES) return Result.no(Refusal.NOT_ALL_SHARES);
        listings.remove(companyId);
        marketOutlay.remove(companyId);
        c.events().record(c.day(), "exchange_delisted", EventVisibility.PUBLIC, co.accountId(), 0, Map.of("name", co.name()));
        return Result.ok(0);
    }

    public static Sector sectorOf(CompanyType type) {
        return switch (type) {
            case FARM, FISHERY, BAKERY, BREWERY, TAVERN, RESTAURANT -> Sector.FOOD;
            case FORESTRY, MINING -> Sector.MINING;
            case CONSTRUCTION, DEVELOPER, HOTEL, TRANSPORT -> Sector.HOUSING;
            default -> Sector.CRAFTS;
        };
    }

    // ---------------------------------------------------------------- fondy

    public Fund fund(String id) { return funds.get(id); }

    /** Fondy Mestskej investičnej (NPC): všetkých päť, aby sa dalo investovať hneď. */
    private void ensureCityFunds() {
        for (FundType t : FundType.values()) funds.computeIfAbsent("city_" + t.key(), id -> new Fund(id, "", t));
        for (Fund f : funds.values()) if (!f.companyId.isEmpty()) f.upgrade(listings::containsKey);
    }

    public Result createFund(Ctx c, String owner, String companyId, FundType type) {
        Company co = c.companies().company(companyId).orElse(null);
        if (co == null || !co.ownedBy(OwnerKind.PLAYER, owner)) return Result.no(Refusal.NOT_OWNER);
        if (co.type() != CompanyType.INVESTMENT_COMPANY || !co.licensed()) return Result.no(Refusal.NOT_INVESTMENT_COMPANY);
        String id = companyId + "_" + type.key();
        if (funds.containsKey(id)) return Result.no(Refusal.ALREADY);
        Fund f = new Fund(id, companyId, type);
        f.parts.putAll(Fund.start(type));
        funds.put(id, f);
        c.events().record(c.day(), "fund_opened", EventVisibility.PUBLIC, co.accountId(), 0, Map.of("name", co.name(), "type", type.name()));
        return Result.ok(0);
    }

    public Result invest(Ctx c, String account, String fundId, long amount) {
        Fund f = funds.get(fundId);
        if (f == null) return Result.no(Refusal.NOT_FOUND);
        if (amount < MIN_INVEST) return Result.no(Refusal.AMOUNT);
        if (c.ledger().balance(account) < amount) return Result.no(Refusal.FUNDS);
        return put(c, account, f, amount);
    }

    /** Vklad bez kontroly zostatku: účet cudzieho mesta smie ísť do mínusu (sú to peniaze zvonka). Spoločnosť si sama poplatok neplatí. */
    Result put(Ctx c, String account, Fund f, long amount) {
        String fundId = f.id;
        boolean own = account.equals(managerAccount(c, f));
        // Vstupný poplatok nezoberie celý vklad; záporný spoločnosť klientovi do fondu priplatí, najviac koľko má.
        long fee = own ? 0 : Math.max(-gift(c, f), Math.min(amount - 1, amount * f.entryBps / 10_000));
        long net = amount - fee;
        c.ledger().openAccount(f.accountId(), sk.realms.economy.core.AccountKind.BANK, "", "fund." + f.type.key(), c.day());
        List<Leg> legs = new ArrayList<>();
        legs.add(new Leg(account, f.accountId(), Math.min(net, amount)));
        if (fee > 0) legs.add(new Leg(account, managerAccount(c, f), fee));
        if (fee < 0) legs.add(new Leg(managerAccount(c, f), f.accountId(), -fee));
        TxResult tx = c.ledger().post(own ? TxType.OWN_FUND : TxType.FUND_INVEST, legs, "invest " + fundId, "", c.day(), c.time());
        if (!tx.ok()) return Result.no(Refusal.FUNDS);
        if (managed(c, f)) earn(f.companyId, fee);
        Fund.Holding h = f.holders.computeIfAbsent(account, a -> new Fund.Holding());
        // Výnos sa predvolene pripisuje k vkladu (zložené úročenie); výplatu na účet si hráč zapne sám.
        if (h.units == 0) h.payout = account.startsWith("player:") && !c.rules().reinvest();
        h.units += net * 10_000_000L / f.nav;
        h.cost += net;
        return Result.ok(amount);
    }

    /** Výber z fondu; {@code amount} ≤ 0 alebo nad hodnotu = všetko. Vráti vyplatenú sumu po poplatkoch. */
    public Result redeem(Ctx c, String account, String fundId, long amount) { return redeem(c, account, fundId, amount, -1); }

    /** {@code principal} = koľko z vyplatenej sumy sú vložené peniaze (−1 = pomerne); zvyšok je výnos, z ktorého je poplatok. */
    private Result redeem(Ctx c, String account, String fundId, long amount, long principal) {
        Fund f = funds.get(fundId);
        if (f == null) return Result.no(Refusal.NOT_FOUND);
        Fund.Holding h = f.holders.get(account);
        long value = f.value(account);
        if (h == null || value <= 0) return Result.no(Refusal.AMOUNT);
        long gross = amount <= 0 || amount >= value ? value : amount;
        long units = gross == value ? h.units : Math.min(h.units, ceil(gross * 10_000_000L, f.nav));
        long cost = principal >= 0 ? principal : units == h.units ? h.cost : h.cost * units / h.units;
        boolean own = account.equals(managerAccount(c, f));
        long perf = own ? 0 : Math.max(0, gross - cost) * f.perfBps / 10_000;
        long fee = own ? 0 : Math.max(-gift(c, f), Math.min(gross, perf + gross * f.exitBps / 10_000));
        long pay = gross - fee;
        // Od posledného vyrovnania sa mohla suma na účte fondu líšiť o zaokrúhlenie.
        long short_ = gross - c.ledger().balance(f.accountId());
        if (short_ > 0) c.ledger().transfer(TxType.FUND_SETTLEMENT, MARKET_ACCOUNT, f.accountId(), short_, "settle " + fundId, "", c.day(), c.time());
        List<Leg> legs = new ArrayList<>();
        // Poplatok platí klient zo svojho výberu (nie fond), aby register firiem vedel, od koho tržba prišla.
        if (gross > 0) legs.add(new Leg(f.accountId(), account, gross));
        if (fee > 0) legs.add(new Leg(account, managerAccount(c, f), fee));
        if (fee < 0) legs.add(new Leg(managerAccount(c, f), account, -fee));
        TxResult tx = c.ledger().post(own ? TxType.OWN_FUND : TxType.FUND_REDEEM, legs, "redeem " + fundId, "", c.day(), c.time());
        if (!tx.ok()) return Result.no(Refusal.AMOUNT);
        if (managed(c, f)) earn(f.companyId, fee);
        h.units -= units;
        h.cost -= cost;
        if (h.units <= 0) f.holders.remove(account);
        return Result.ok(pay);
    }

    // ---------------------------------------------------------------- výplata výnosu

    /** Výnos, ktorý príde na účet v danom čase (tik sveta). */
    public record Payout(String account, String fund, long amount, long at) {
    }

    /** Výnosy na ceste: počítajú sa v dennej dávke, na účet prídu do troch herných hodín. */
    public List<Payout> payouts = new ArrayList<>();

    /** Voľba klienta: výnos vyplácať, alebo nechať rásť. */
    public Result payout(String account, String fundId, boolean on) {
        Fund f = funds.get(fundId);
        Fund.Holding h = f == null ? null : f.holders.get(account);
        if (h == null) return Result.no(Refusal.NOT_FOUND);
        h.payout = on;
        return Result.ok(0);
    }

    /** Denný výnos každého podielu; kto chce vyplácať, dostane zisk nad vložené peniaze (strata sa najprv dorovná). */
    private void gains(Fund f, long before, long day, int within, Random rnd) {
        for (Map.Entry<String, Fund.Holding> e : f.holders.entrySet()) {
            Fund.Holding h = e.getValue();
            long value = f.value(e.getKey());
            h.dayGain = value - (h.units * before + 5_000_000L) / 10_000_000L;
            long profit = value - h.cost;
            if (h.payout && profit > 0 && payouts.stream().noneMatch(p -> p.account.equals(e.getKey()) && p.fund.equals(f.id))) {
                payouts.add(new Payout(e.getKey(), f.id, profit, day * 24_000L + 200 + rnd.nextInt(Math.max(1, within - 200))));
            }
        }
    }

    /** Vyplatí výnosy, ktorých čas prišiel. Poplatok z výnosu je rovnaký ako pri výbere. */
    public List<Payout> payDue(Ctx c, long time) {
        List<Payout> paid = new ArrayList<>();
        for (Payout p : List.copyOf(payouts)) {
            if (p.at > time) continue;
            payouts.remove(p);
            Fund f = funds.get(p.fund);
            Fund.Holding h = f == null ? null : f.holders.get(p.account);
            if (h == null || !h.payout) continue;
            long cost = h.cost;
            long gross = Math.min(p.amount, f.value(p.account) - cost);
            if (gross <= 0) continue;
            Result r = redeem(c, p.account, p.fund, gross, 0);
            Fund.Holding left = f.holders.get(p.account);
            // Vyplatil sa len výnos, vložené peniaze ostávajú rovnaké.
            if (left != null) left.cost = cost;
            if (r.ok()) paid.add(new Payout(p.account, p.fund, r.amount(), p.at));
        }
        return paid;
    }

    /** Poplatky idú spoločnosti; pri Mestskej investičnej (alebo zatvorenej) späť NPC investorom. */
    private String managerAccount(Ctx c, Fund f) {
        Company co = f.companyId.isEmpty() ? null : c.companies().company(f.companyId).orElse(null);
        return co != null && co.active() ? co.accountId() : MARKET_ACCOUNT;
    }

    /** Koľko si spoločnosť môže dovoliť klientom priplatiť pri zápornom poplatku. */
    private long gift(Ctx c, Fund f) { return f.companyId.isEmpty() ? 0 : Math.max(0, c.ledger().balance(managerAccount(c, f))); }

    /** Nastavenie fondu vlastníkom; rozsahy poplatkov dáva hra, výšku spoločnosť. */
    public static void clamp(Fund f) {
        f.entryBps = Math.max(-FEE_HARD, Math.min(FEE_HARD, f.entryBps));
        f.manageBps = Math.max(-FEE_HARD, Math.min(FEE_HARD, f.manageBps));
        f.perfBps = Math.max(-FEE_HARD, Math.min(FEE_HARD, f.perfBps));
        f.exitBps = Math.max(-FEE_HARD, Math.min(FEE_HARD, f.exitBps));
        f.mix = Math.max(0, Math.min(100, f.mix));
        f.mixStocks = Math.max(0, Math.min(100 - (f.type == FundType.MIXED ? f.mix : 0), f.mixStocks));
        f.top = Math.max(0, Math.min(25, f.top));
    }

    /** Firmy, do ktorých akciový fond práve investuje. */
    public List<Listing> selection(Fund f) {
        List<Listing> all = new ArrayList<>();
        for (Listing l : listings.values()) if (!l.halted) all.add(l);
        if (f.wholeMarket) return all;
        if (!f.picks.isEmpty()) {
            all.removeIf(l -> !f.picks.contains(l.id));
            return all;
        }
        all.removeIf(l -> (f.sector >= 0 && l.sector.ordinal() != f.sector) || (f.style >= 0 && l.style.ordinal() != f.style));
        all.sort(Comparator.comparingLong((Listing l) -> l.changeBps(7)).reversed());
        return f.top > 0 && all.size() > f.top ? new ArrayList<>(all.subList(0, f.top)) : all;
    }

    /** Známka rizika 1–7. */
    public int risk(Fund f) {
        if (!f.parts.isEmpty()) {
            double sum = 0;
            for (var e : f.parts.entrySet()) sum += e.getValue() * switch (e.getKey()) {
                case Fund.CITY_BONDS -> 1.5;
                case Fund.FIRM_BONDS -> 3;
                case Fund.HOUSES -> 4;
                case Fund.GOODS -> 5;
                case Fund.MARKET, Fund.WORLD -> 5.5;
                default -> {
                    // Jedna firma je vždy riskantnejšia než celá burza; veľký podiel v nej ešte viac.
                    Listing l = listings.get(e.getKey());
                    yield (l != null && l.style == FirmStyle.SPECULATIVE ? 7 : 6) + e.getValue() / 50.0;
                }
            };
            return (int) Math.max(1, Math.min(7, Math.round((sum + Math.max(0, f.part(Fund.CASH))) / 100)));
        }
        return switch (f.type) {
            case MONEY -> 1;
            case BOND -> f.mix >= 50 ? 2 : 3;
            case MIXED -> {
                int risky = 100 - f.mix;
                int r = 3 + (risky >= 50 ? 1 : 0) + (risky >= 75 ? 1 : 0) - (f.hedge ? 1 : 0);
                yield Math.max(2, Math.min(5, r));
            }
            case EQUITY -> {
                List<Listing> s = selection(f);
                long speculative = s.stream().filter(l -> l.style == FirmStyle.SPECULATIVE).count();
                yield s.size() <= 2 && speculative > 0 ? 7 : speculative * 3 > s.size() || s.size() <= 2 ? 6 : 5;
            }
            case REAL_ESTATE -> 4;
        };
    }

    // ---------------------------------------------------------------- denná dávka

    public void onNewDay(Ctx c) {
        long day = c.day();
        if (day <= lastDay) return;
        lastDay = day;
        Random rnd = new Random(seed * 31 + day * 0x9E3779B97F4A7C15L);
        ensureAccounts(c.ledger(), day);
        ensureCityFunds();
        for (List<Long> days : earned.values()) {
            days.add(0L);
            while (days.size() > 7) days.remove(0);
        }
        syncListings(c);
        rollShocks(c, rnd);
        double stockReturn = updatePrices(c, rnd);
        executeOrders(c);
        index.add(Math.round(stockReturn * 10_000));
        while (index.size() > HISTORY) index.remove(0);
        commodity.add(Math.max(-0.03, Math.min(0.03, c.inflationBps() / 10_000.0 / 7)));
        while (commodity.size() > 7) commodity.remove(0);
        updateFunds(c, rnd);
        branches.onNewDay(this, c);
        // Deň po výplate a týždenných výkazoch, prvýkrát až keď sa na burze obchoduje.
        if (day % 7 == 1 && !index.isEmpty() && c.rules().npcInvestBps() > 0 && listings.values().stream().anyMatch(l -> !l.halted)) {
            NpcInvestors.week(this, c, rnd);
            Shock now = crisis(day);
            branches.week(this, c, now != null && now.effectBps() < 0);
        }
    }

    /** Firmy, ktoré dnes z burzy vypadli krachom: akciové fondy, ktoré ich držali, o ne prídu. */
    private transient List<Listing> gone = new ArrayList<>();

    private void syncListings(Ctx c) {
        gone = new ArrayList<>();
        for (NpcFirm f : c.npc().firms()) {
            if (!f.founding()) continue;
            Listing l = listings.get(f.id());
            if (f.active() && l == null && c.npc().seeded()) {
                l = new Listing();
                l.id = f.id();
                l.npc = true;
                l.name = f.nameKey();
                l.sector = f.sector();
                l.style = f.style();
                l.halted = true;
                listings.put(l.id, l);
                takeFloat(f, c.rules().marketHoldBps());
            } else if (!f.active() && l != null) {
                listings.remove(f.id());
                if (!l.halted) gone.add(l);
                c.events().record(c.day(), "exchange_delisted", EventVisibility.PUBLIC, f.accountId(), 0, Map.of("name", f.nameKey()));
            }
        }
        listings.values().removeIf(l -> !l.npc && c.companies().company(l.id).map(co -> !co.active()).orElse(true));
    }

    /** NPC investori pri zápise firmy na burzu odkúpia od domácností časť akcií (po celých akciách = 10 bázických bodov). */
    private void takeFloat(NpcFirm f, int bps) {
        Map<String, Integer> owners = f.owners();
        int total = owners.values().stream().mapToInt(Integer::intValue).sum();
        if (total <= 0) return;
        int taken = 0;
        for (String holder : new ArrayList<>(owners.keySet())) {
            int part = (int) ((long) owners.get(holder) * bps / total / 10 * 10);
            if (part <= 0) continue;
            owners.merge(holder, -part, Integer::sum);
            taken += part;
        }
        owners.merge(MARKET_ACCOUNT, taken, Integer::sum);
    }

    private void rollShocks(Ctx c, Random rnd) {
        long day = c.day();
        shocks.removeIf(s -> s.end() < day - 7);
        for (Sector sector : Sector.values()) {
            boolean recent = shocks.stream().anyMatch(s -> s.sector() == sector.ordinal() && (s.end() >= day || day - s.hintDay() < 7));
            if (recent || rnd.nextInt(10_000) >= c.rules().eventChanceBps()) continue;
            int effect = (500 + rnd.nextInt(2_001)) * (rnd.nextBoolean() ? 1 : -1);
            Shock s = new Shock(sector.ordinal(), day, day + 1, day + 3 + rnd.nextInt(5), effect, rnd.nextInt(2));
            shocks.add(s);
            c.events().record(day, "exchange_hint", EventVisibility.PUBLIC, "", effect > 0 ? 1 : -1,
                    Map.of("sector", sector.key(), "up", Boolean.toString(effect > 0), "text", Integer.toString(s.text())));
        }
        boolean running = shocks.stream().anyMatch(s -> s.sector() < 0 && s.end() >= day);
        if (!running && rnd.nextInt(10_000) < c.rules().crisisChanceBps()) {
            int effect = (2_000 + rnd.nextInt(2_001)) * (rnd.nextBoolean() ? 1 : -1);
            shocks.add(new Shock(-1, day, day, day + 7 + rnd.nextInt(22), effect, 0));
            c.events().record(day, effect > 0 ? "exchange_boom" : "exchange_crisis", EventVisibility.PUBLIC, "", effect, Map.of());
        }
    }

    /** Známka od audítora: o koľko % viac či menej ľudia za firmu hráča dajú. */
    private transient java.util.function.ToIntFunction<String> trust;

    public void setTrust(java.util.function.ToIntFunction<String> f) { trust = f; }

    /** Koľko % bežnej ceny ľudia za firmu dajú podľa známky audítora. */
    public int trustPct(String company) { return trust == null ? 100 : trust.applyAsInt(company); }

    /**
     * Hodnota akcie v centoch. Mestská firma: toľko rokov bežného zisku akcionárov, koľko určujú pravidlá, upravené podľa toho,
     * ako sa jej darí teraz oproti jej bežnému zisku (tlmene, o −20 až +25 %, aby zlý štvrťrok nebol koniec sveta).
     * Firma hráča: násobok priemerného týždenného zisku mínus dlh.
     */
    private long earningsValue(InvestRules r, Listing l, long debt, long cash) {
        double avg = l.profits.stream().mapToLong(Long::longValue).average().orElse(0);
        long floor = Math.max(100, cash * 100 / Listing.SHARES / 2);
        if (!l.npc) return Math.max(floor, Math.round((avg * r.playerFirmWeeks() - debt) * trustPct(l.id) / Listing.SHARES));
        if (l.normal <= 0) return Math.max(100, Math.round(avg * r.multiple(l.style.ordinal()) * 100 / Listing.SHARES));
        // Prvého pol roka sa firma hodnotí len podľa bežného zisku: začiatky sú nadpriemerné a o firme veľa nehovoria.
        double form = l.yearly.size() < 26 ? 1 : Math.max(0.8, Math.min(1.25, Math.pow(Math.max(0, avg) / l.normal, 0.25)));
        return Math.max(100, Math.round(l.normal * form * r.multiple(l.style.ordinal()) * 100 / Listing.SHARES));
    }

    /** Vráti denný výnos indexu (váhy podľa trhovej hodnoty) vrátane dividend. */
    private double updatePrices(Ctx c, Random rnd) {
        if (Tuning.get("exchange.halt", 0) != 0) return 0;
        long day = c.day();
        double sum = 0;
        double weight = 0;
        for (Listing l : listings.values()) {
            double dividendYield = 0;
            boolean fresh = false;
            boolean troubled = false;
            double trouble = 1;
            long cash;
            l.dayYield = 0;
            if (l.npc) {
                NpcFirm f = firm(c.npc(), l.id);
                troubled = f.distress() > 1;
                // Ťažkosti a reštrukturalizácia sú v cene skôr, než firma skončí: kto si to všimne, stihne predať.
                trouble = f.distress() <= 0 ? 1 : f.distress() == 1 ? 0.9 : 0.65;
                cash = c.ledger().balance(f.accountId());
                if (day % 7 == 0) {
                    // Zisk, ktorý patrí akcionárom (po podieloch rodín zakladateľov).
                    long profit = f.lastWeekProfit() * c.npc().shareholderBps() / 10_000;
                    // Firma, ktorá ešte celý týždeň nepredávala (nový svet), výkaz nemá; nula by akciu otvorila za euro.
                    if (!l.halted || profit != 0) l.profits.add(profit);
                    // Bežný zisk sa mení pomaly (roky); nová firma začína pod prvým výkazom, lebo začiatky bývajú nadpriemerné.
                    // Stratový prvý týždeň o bežnom zisku nič nehovorí: firma sa dovtedy hodnotí podľa priemeru výkazov.
                    if (l.normal <= 0) l.normal = profit > 0 ? Math.max(1, profit * c.rules().startPct() / 100.0) : 0;
                    else l.normal = Math.max(1, l.normal + (profit - l.normal) / (NORMAL_YEARS * c.rules().weeks()));
                    l.debt = f.loan() + c.npc().bondDebt(f);
                    l.dividend = f.lastDividend();
                    fresh = true;
                }
            } else {
                cash = c.ledger().balance(Company.accountId(l.id));
                var report = c.companies().lastReport(l.id).orElse(null);
                if (report != null && report.toDay() > l.reportDay) {
                    l.profits = new ArrayList<>(c.companies().profits(l.id));
                    l.reportDay = report.toDay();
                }
            }
            while (l.profits.size() > Math.max(1, c.rules().profitWeeks())) l.profits.remove(0);
            long previous = l.price;
            if (!l.profits.isEmpty()) l.value = earningsValue(c.rules(), l, l.debt, cash);
            if (l.halted) {
                if (!fresh || l.npc && l.normal <= 0 && l.profits.size() < 4) continue;
                // Prvý výkaz otvorí obchodovanie priamo na hodnote (predtým sa s akciou neobchoduje).
                l.halted = false;
                l.price = l.value;
                l.history.add(l.price);
                l.yearly.add(l.price);
                continue;
            }
            int style = l.style.ordinal();
            double noise = (rnd.nextDouble() * 2 - 1) * NOISE[style] * c.rules().swingPct() / 100.0;
            double shock = 0;
            for (Shock s : shocks) {
                if (s.start() == day && (s.sector() < 0 || s.sector() == l.sector.ordinal())) shock += s.effectBps() / 20_000.0;
            }
            l.mood = l.mood * (1 - REVERT[style]) + noise + shock + l.orderImpact;
            l.mood = Math.max(-0.5, Math.min(0.5, l.mood));
            l.orderImpact = 0;
            if (l.npc) l.trend += -l.trend / (DRIFT_YEARS * c.rules().rateDays()) + rnd.nextGaussian() * DRIFT[style] * pace(c.rules()) * c.rules().swingPct() / 100.0;
            // Zdravá firma dlhodobo rastie (hospodárstvo, ceny, nové trhy); firma v ťažkostiach nie.
            if (l.npc && trouble >= 1) l.growth += c.rules().growthBps() / 10_000.0 / c.rules().rateDays();
            long target = Math.round(l.value * trouble * (1 + l.mood) * Math.exp(l.trend + l.growth));
            l.price = Math.max(100, Math.max(ceil(previous * 9, 10), Math.min(previous * 11 / 10, target)));
            // Ročné pásmo: cena sa od ceny spred roka nevzdiali viac, než dovoľujú pravidlá. Firma v ťažkostiach dno nemá.
            if (!l.yearly.isEmpty()) {
                long low = Long.MAX_VALUE, high = 0, paid = 0;
                for (long p : l.yearly) {
                    low = Math.min(low, p);
                    high = Math.max(high, p);
                }
                for (long d : l.paid) paid += d;
                // Od najnižšej ceny roka najviac o yearMaxPct vrátane dividend, od najvyššej najviac o yearMinPct nadol.
                long bottom = troubled ? 100 : Math.round(high * (100 + c.rules().yearMinPct()) / 100.0);
                long top = Math.max(bottom, Math.round(low * (100 + c.rules().yearMaxPct()) / 100.0) - paid);
                long banded = Math.max(bottom, Math.min(top, l.price));
                // Ani pásmo nepohne cenou o viac než desatinu za deň.
                l.price = Math.max(100, Math.max(ceil(previous * 9, 10), Math.min(previous * 11 / 10, banded)));
            }
            if (day % 7 == 0) {
                l.yearly.add(l.price);
                while (l.yearly.size() > c.rules().weeks()) l.yearly.remove(0);
                l.paid.add(l.npc && fresh ? l.dividend * 100 / Listing.SHARES : 0);
                while (l.paid.size() > c.rules().weeks()) l.paid.remove(0);
            }
            l.history.add(l.price);
            while (l.history.size() > HISTORY) l.history.remove(0);
            if (fresh && l.dividend > 0) dividendYield = l.dividend * 100.0 / Listing.SHARES / previous;
            l.dayYield = dividendYield;
            double cap = previous;
            sum += cap * ((l.price - previous) / (double) previous + dividendYield);
            weight += cap;
        }
        return weight == 0 ? 0 : sum / weight;
    }

    /** Dĺžka herného roka z pravidiel (pre výpočty mimo dňa). */
    public transient int yearDays = 56;

    private void updateFunds(Ctx c, Random rnd) {
        yearDays = c.rules().rateDays();
        double rate = c.rateBps() / 10_000.0 / c.rules().rateDays();
        Shock crisis = crisis(c.day());
        boolean bad = crisis != null && crisis.effectBps() < 0;
        long city = c.ledger().balance(CompanyRegistry.cityAccountId(c.npc().city()));
        double cityBond = rate + (city > 0 ? 0.01 : 0.025) / c.rules().rateDays();
        double debtPremium = 0.01;
        int firms = 0;
        double debts = 0;
        for (Listing l : listings.values()) {
            firms++;
            debts += Math.min(0.05, l.debt / 600_000.0);
        }
        if (firms > 0) debtPremium += debts / firms;
        double corpBond = rate + debtPremium / c.rules().rateDays() - (bad ? 0.0004 : 0);
        double commodityReturn = commodity.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double stocks = index.isEmpty() ? 0 : index.get(index.size() - 1) / 10_000.0;
        // Vonkajší svet: jedno náhodné číslo za deň pre všetkých.
        double world = (rnd.nextDouble() * 2 - 1) * 0.012 * pace(c.rules()) + c.rules().worldDriftBps() / 10_000.0 / c.rules().rateDays() + (bad ? -0.004 : 0);
        for (Fund f : funds.values()) {
            double bonds = (f.type == FundType.BOND ? f.mix : 60) / 100.0;
            double bondReturn = bonds * cityBond + (1 - bonds) * corpBond;
            double houses = c.rules().realSectorPct() / 100.0 * sectorReturn(Sector.HOUSING) + (1 - c.rules().realSectorPct() / 100.0) * (rate + c.rules().rentBps() / 10_000.0 / c.rules().rateDays());
            double r = !f.parts.isEmpty() ? partsReturn(f, rate, cityBond, corpBond, stocks, world, commodityReturn, houses) : switch (f.type) {
                case MONEY -> rate;
                case BOND -> bondReturn;
                case MIXED -> {
                    double risky = (f.mix * bondReturn + f.mixStocks * stocks + (100 - f.mix - f.mixStocks) * commodityReturn) / 100.0;
                    yield f.hedge ? (rate + risky) / 2 : risky;
                }
                case EQUITY -> f.mix / 100.0 * selectionReturn(f) + (1 - f.mix / 100.0) * world;
                case REAL_ESTATE -> houses;
            };
            long aumBefore = f.assets();
            // Požičaná časť zarába skutočný úrok (accrue), nie vypočítaný výnos dlhopisov.
            int own = f.part(Fund.CITY_BONDS) + f.part(Fund.FIRM_BONDS);
            if (own > 0) bondReturn = (f.part(Fund.CITY_BONDS) * cityBond + f.part(Fund.FIRM_BONDS) * corpBond) / own;
            if (f.lent > 0 && aumBefore > 0) r -= Math.min(1, f.lent / (double) aumBefore) * bondReturn;
            // Za deň sa zoberie najviac polovica fondu; z prázdneho fondu nič. Záporný poplatok platí spoločnosť, kým má z čoho.
            double fee = Math.min(0.5, f.manageBps / 10_000.0 / c.rules().rateDays());
            if (fee > 0 && f.nav <= 10_000 || fee < 0 && gift(c, f) < aumBefore * -fee + 1) fee = 0;
            long before = f.nav;
            f.nav = Math.max(10_000, Math.round(f.nav * (1 + r - fee)));
            gains(f, before, c.day(), PAYOUT_TICKS, rnd);
            f.history.add(f.nav);
            while (f.history.size() > HISTORY) f.history.remove(0);
            // Poplatok za správu sa zbiera po centoch, aby malý fond neplatil nič len kvôli zaokrúhleniu.
            f.feeOwed += aumBefore * fee;
            long due = (long) Math.floor(f.feeOwed);
            f.feeOwed -= due;
            settle(c, f, due);
            if (!f.companyId.isEmpty()) {
                f.people.add(clients(c, f));
                while (f.people.size() > 8) f.people.removeFirst();
            }
        }
    }

    /** Výnos fondu, ktorý má zloženie v %: každá časť za svoje, hotovosť nesie sadzbu. Firma, ktorá z burzy zmizla, je preč aj s peniazmi. */
    private double partsReturn(Fund f, double rate, double cityBond, double corpBond, double stocks, double world, double goods, double houses) {
        double r = Math.max(0, f.part(Fund.CASH)) / 100.0 * rate;
        for (var e : List.copyOf(f.parts.entrySet())) {
            double one = switch (e.getKey()) {
                case Fund.CITY_BONDS -> cityBond;
                case Fund.FIRM_BONDS -> corpBond;
                case Fund.MARKET -> stocks;
                case Fund.WORLD -> world;
                case Fund.GOODS -> goods;
                case Fund.HOUSES -> houses;
                default -> {
                    Listing l = listings.get(e.getKey());
                    if (l != null) yield l.halted ? 0 : l.changeBps() / 10_000.0 + l.dayYield;
                    f.parts.remove(e.getKey());
                    yield -1;
                }
            };
            r += e.getValue() / 100.0 * one;
        }
        return r;
    }

    private double selectionReturn(Fund f) {
        double sum = 0;
        List<Listing> s = selection(f);
        for (Listing l : s) sum += l.changeBps() / 10_000.0 + l.dayYield;
        int lost = 0;
        for (Listing l : gone) {
            boolean held = f.wholeMarket || (!f.picks.isEmpty() ? f.picks.contains(l.id)
                    : (f.sector < 0 || l.sector.ordinal() == f.sector) && (f.style < 0 || l.style.ordinal() == f.style) && f.top == 0);
            if (held) lost++;
        }
        return s.size() + lost == 0 ? 0 : (sum - lost) / (s.size() + lost);
    }

    private double sectorReturn(Sector sector) {
        double sum = 0;
        int n = 0;
        for (Listing l : listings.values()) {
            if (l.sector != sector || l.halted) continue;
            sum += l.changeBps() / 10_000.0 + l.dayYield;
            n++;
        }
        return n == 0 ? 0 : sum / n;
    }

    /** Skutočný výnos (alebo strata) fondu z požičaných peňazí: hneď zmení hodnotu podielu. */
    public void accrue(Fund f, long amount) {
        long assets = f.assets();
        if (assets <= 0 || amount == 0) return;
        Map<String, Long> was = new LinkedHashMap<>();
        for (String account : f.holders.keySet()) was.put(account, f.value(account));
        f.nav = Math.max(10_000, Math.round(f.nav * (1 + amount / (double) assets)));
        for (Map.Entry<String, Fund.Holding> e : f.holders.entrySet()) e.getValue().dayGain += f.value(e.getKey()) - was.get(e.getKey());
        if (!f.history.isEmpty()) f.history.set(f.history.size() - 1, f.nav);
    }

    /** Účet fondu a požičané peniaze majú byť spolu presne toľko, koľko majú podiely; rozdiel a poplatok za správu vyrovná trh. */
    private void settle(Ctx c, Fund f, long managerFee) {
        if (!c.ledger().hasAccount(f.accountId())) return;
        long balance = c.ledger().balance(f.accountId()), diff = f.assets() - f.lent - balance;
        if (diff > 0) c.ledger().transfer(TxType.FUND_SETTLEMENT, MARKET_ACCOUNT, f.accountId(), diff, "settle " + f.id, "", c.day(), c.time());
        // Keď klienti vybrali viac, než fond mal na účte, trh dostane peniaze späť, až keď dlžníci zaplatia.
        diff = Math.max(diff, -Math.max(0, balance));
        if (diff < 0) c.ledger().transfer(TxType.FUND_SETTLEMENT, f.accountId(), MARKET_ACCOUNT, -diff, "settle " + f.id, "", c.day(), c.time());
        String manager = managerAccount(c, f);
        if (managerFee < 0 && !manager.equals(MARKET_ACCOUNT)) c.ledger().transfer(TxType.FUND_FEE, manager, MARKET_ACCOUNT, -managerFee, "fee " + f.id, "", c.day(), c.time());
        if (managerFee > 0 && !manager.equals(MARKET_ACCOUNT)) {
            c.ledger().transfer(TxType.FUND_FEE, MARKET_ACCOUNT, manager, managerFee, "fee " + f.id, "", c.day(), c.time());
            earn(f.companyId, managerFee);
        }
    }
}
