package sk.realms.economy.capital;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import sk.realms.economy.capital.Capital.Refusal;
import sk.realms.economy.capital.Capital.Result;
import sk.realms.economy.capital.BondBook.Bond;
import sk.realms.economy.capital.FundBook.BigFund;
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.CreditBook;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.invest.Fund;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.npc.Sector;
import sk.realms.economy.power.Words;

/**
 * Emisie dlhopisov firiem NPC a mesta (docs/economy/41, bod 2.1). Zdravá firma si raz za herný rok požičia na rozvoj; emisiu zariadi
 * investičná spoločnosť za províziu a dlhopisy kúpia fondy z peňazí, ktoré im inak ležia na účte. Firma peniaze postupne minie na
 * prestavbu (mzdy ľudí a materiál), takže sa vrátia do obehu. Na konci dlhopis splatí alebo vydá nový.
 */
public final class EmissionDesk {
    public static final int FEE_MIN = 100, FEE_MAX = 500, FEE_DEFAULT = 300, FEE_CITY = 300;
    /** Meno Mestskej investičnej sa nemení; nová spoločnosť začína nižšie. */
    public static final int NAME_CITY = 60, NAME_START = 30, NAME_MAX = 100;
    /** Najhoršia známka, s ktorou sa dá dlhopis vydať (0 = A). */
    public static final int WORST = 2;
    private static final int NAME_DONE = 5, NAME_DEFAULT = -20;
    /** Úrok za 28 dní podľa známky a pre mesto. */
    static final int[] RATE = {300, 400, 550, 700};
    static final int CITY_RATE = 250;
    static final int DAYS = 56, SPEND_DAYS = 28;
    /** Fondy kúpia najviac 80 %, private credit 10 %, zvyšok si týždeň môže kúpiť hocikto na burze. */
    private static final int FUNDS_PCT = 80, CREDIT_PCT = 10;
    /** Pri rovnakom mene získa o 1 % lacnejší sprostredkovateľ asi 2,7× viac emisií; rovnaký náskok dá o 50 lepšie meno. */
    private static final double FEE_CARE = 5_000, FEE_SCALE = 100, NAME_SCALE = 50;

    /** Emisná služba jednej investičnej spoločnosti. */
    public static final class Service {
        public int feeBps = FEE_DEFAULT;
        public int name = NAME_START;
        /** Najhoršia známka firmy, ktorej spoločnosť emisiu zariadi. */
        public int worst = WORST;
        public int count;
        public long volume;
        public long earned;
        public int defaults;
    }

    /** Firma v registri → jej emisná služba. */
    public Map<String, Service> services = new LinkedHashMap<>();

    public Service service(String companyId) { return services.computeIfAbsent(companyId, k -> new Service()); }

    public int feeBps(String companyId) { return companyId.isEmpty() ? FEE_CITY : service(companyId).feeBps; }

    /** Majiteľ zmení províziu ({@code worst} = false) alebo najhoršiu známku, ktorú prijme. */
    public Result set(Ctx c, String owner, String companyId, boolean worst, long value) {
        Company co = c.companies().company(companyId).orElse(null);
        if (co == null || !co.ownedBy(OwnerKind.PLAYER, owner)) return Result.no(Refusal.NOT_OWNER);
        if (!InvestMarket.canBroker(co)) return Result.no(Refusal.WRONG_COMPANY);
        if (worst ? value < 0 || value > WORST : Math.abs(value) > InvestMarket.FEE_HARD) return Result.no(Refusal.AMOUNT);
        if (worst) service(companyId).worst = (int) value;
        else service(companyId).feeBps = (int) value;
        return Result.ok(0);
    }

    /** Ako veľmi firmy chcú tohto sprostredkovateľa: lepšie meno a nižšia provízia. */
    static double weight(int feeBps, int name) { return Math.exp(name / NAME_SCALE - Math.max(-FEE_CARE, Math.min(FEE_CARE, feeBps)) / FEE_SCALE); }

    /** Akú časť emisií (v %) by spoločnosť pri tejto provízii v priemere získala. */
    public int share(Ctx c, String companyId, int feeBps) {
        double mine = weight(feeBps, service(companyId).name), sum = weight(FEE_CITY, NAME_CITY) + mine;
        for (Company co : c.companies().all()) if (InvestMarket.canBroker(co) && !co.id().equals(companyId)) sum += weight(service(co.id()).feeBps, service(co.id()).name);
        return (int) Math.round(100 * mine / sum);
    }

    /** Sprostredkovateľ emisie: prázdne = Mestská investičná. */
    private String choose(Ctx c, int grade) {
        List<String> ids = new ArrayList<>(List.of(""));
        List<Double> w = new ArrayList<>(List.of(weight(FEE_CITY, NAME_CITY)));
        double sum = w.getFirst();
        for (Company co : c.companies().all()) {
            if (!InvestMarket.canBroker(co)) continue;
            Service x = service(co.id());
            if (grade > x.worst) continue;
            double v = weight(x.feeBps, x.name);
            ids.add(co.id());
            w.add(v);
            sum += v;
        }
        if (ids.size() == 1) return "";
        double at = c.random().nextDouble() * sum;
        for (int i = 0; i < ids.size(); i++) if ((at -= w.get(i)) < 0) return ids.get(i);
        return "";
    }

    /** Koľko ešte fond smie požičať: strop z majetku a desatina majetku ostáva na účte na výbery. */
    static long room(Ctx c, CapitalRules r, Fund f) {
        long assets = f.assets();
        return Math.max(0, Math.min(f.lendable(r.lendPct()) - f.lent, Capital.balance(c, f.accountId()) - assets / 10));
    }

    private static long down(double v) { return (long) (v / BondBook.STEP) * BondBook.STEP; }

    /** Províziu Mestskej investičnej dostane pokladnica mesta, aby peniaze ostali v obehu. Provízia zo sumy, ktorú investori práve požičali alebo nechali v novom dlhopise. */
    void commission(Ctx c, Bond b, long amount) {
        if (!b.arranged || amount <= 0) return;
        boolean active = !b.arranger.isEmpty() && c.companies().company(b.arranger).filter(InvestMarket::canBroker).isPresent();
        long fee = Math.min(amount * b.feeBps / 10_000, Capital.balance(c, b.issuer));
        if (fee < 0 && active) {
            // Záporná provízia: spoločnosť firme za emisiu priplatí, najviac koľko má.
            long gift = Math.min(-fee, Math.max(0, Capital.balance(c, Company.accountId(b.arranger))));
            if (gift > 0 && c.pay(TxType.BOND_FEE, Company.accountId(b.arranger), b.issuer, gift, "bond " + b.id)) service(b.arranger).earned -= gift;
            service(b.arranger).volume += amount;
            return;
        }
        if (fee <= 0 || !c.pay(TxType.BOND_FEE, b.issuer, active ? Company.accountId(b.arranger) : c.cityTreasury(), fee, "bond " + b.id)) return;
        NpcFirm f = firm(c, b.issuer);
        if (f != null) f.charge(fee);
        if (!active) return;
        c.invest().earn(b.arranger, fee);
        Service x = service(b.arranger);
        x.earned += fee;
        x.volume += amount;
    }

    /** Dlhopis sa skončil: splatený zlepší meno sprostredkovateľa, nesplatený ho pokazí. */
    void finished(Bond b, boolean paid) {
        if (!b.arranged || b.arranger.isEmpty()) return;
        Service x = service(b.arranger);
        x.name = Math.max(0, Math.min(NAME_MAX, x.name + (paid ? NAME_DONE : NAME_DEFAULT)));
        if (!paid) x.defaults++;
    }

    static NpcFirm firm(Ctx c, String account) {
        for (NpcFirm f : c.npc().firms()) if (f.active() && f.accountId().equals(account)) return f;
        return null;
    }

    /** Koľko si firma požičiava: mzdy na niekoľko dní. */
    private static long size(Ctx c, CapitalRules r, NpcFirm f) {
        return Math.round(c.npcRules().wagePerWorker(c.npc().baseWage(c.npcRules()), f.sector()) * Math.max(1, f.workers()) * r.emissionDays());
    }

    /** Suma emisie mesta pri dnešnej mzde. */
    private static long citySize() { return PriceLevel.live(90_000); }

    /**
     * Vydá emisiu. Pri {@code old} fondy nechajú svoje peniaze v novom dlhopise, kým im to strop dovolí; ostatných investorov vyplatí
     * firma. Vráti sumu novej emisie (0 = nikto nemal záujem).
     */
    long emit(Ctx c, CapitalRules r, CapitalState s, String issuer, String word, int grade, long amount, int rateBps, Bond old) {
        long asked = Capital.round(amount, 1_000);
        if (asked < PriceLevel.live(BondBook.MIN)) return 0;
        Bond b = new Bond();
        b.issuer = issuer;
        b.word = word;
        b.grade = grade;
        b.asked = asked;
        b.rateBps = rateBps;
        b.days = DAYS;
        b.issued = c.day();
        b.due = c.day() + DAYS;
        b.nextInterest = c.day() + BondBook.PERIOD;
        b.arranged = true;
        long limit = asked * FUNDS_PCT / 100;
        List<Fund> funds = c.invest().funds.values().stream().filter(f -> f.lendable(r.lendPct()) > 0).toList();
        Map<Fund, Long> kept = new LinkedHashMap<>();
        long rolled = 0;
        if (old != null) for (Fund f : funds) {
            long have = old.holders.getOrDefault(f.accountId(), 0L);
            long keep = Math.min(Math.min(have, limit - rolled), Math.max(0, f.lendable(r.lendPct()) - f.lent + have));
            if (keep <= 0) continue;
            kept.put(f, keep);
            rolled += keep;
        }
        long rooms = 0;
        for (Fund f : funds) rooms += room(c, r, f);
        if (rolled + Math.min(rooms, limit - rolled) < BondBook.STEP) return 0;
        b.id = s.bonds.nextId++;
        b.arranger = choose(c, grade);
        b.feeBps = feeBps(b.arranger);
        // Nové peniaze najprv, aby mala firma z čoho zaplatiť províziu.
        long need = limit - rolled, fresh = 0;
        for (Fund f : funds) {
            long x = rooms <= 0 ? 0 : down(Math.min(room(c, r, f), (double) need * room(c, r, f) / rooms));
            if (x > 0 && s.bonds.lend(c, s, b, f.accountId(), x)) fresh += x;
        }
        for (Map.Entry<Fund, Long> e : kept.entrySet()) {
            String account = e.getKey().accountId();
            old.holders.merge(account, -e.getValue(), Long::sum);
            if (old.holders.get(account) <= 0) old.holders.remove(account);
            b.holders.merge(account, e.getValue(), Long::sum);
            b.raised += e.getValue();
            commission(c, b, e.getValue());
        }
        long credit = asked * CREDIT_PCT / 100;
        for (BigFund f : s.funds.funds) {
            if (f.closed || f.creditPct <= 0 || c.day() + DAYS > f.ends) continue;
            long x = down(Math.min(credit, FundBook.cash(c, f) * f.creditPct / 100.0));
            if (x > 0 && s.bonds.lend(c, s, b, f.account(), x)) {
                credit -= x;
                fresh += x;
            }
        }
        if (b.raised <= 0) return 0;
        s.bonds.bonds.add(b);
        if (!b.arranger.isEmpty()) service(b.arranger).count++;
        // Na prestavbu ide, čo ostane po provízii a po vyplatení starých investorov.
        b.toSpend = issuer.equals(c.cityTreasury()) ? 0 : Math.max(0, fresh - b.raised * b.feeBps / 10_000 - (old == null ? 0 : old.left()));
        if (old == null) Capital.news(c, "bond_issued", "exchange", 2, 0, word, Words.money(b.raised), Words.percent(rateBps));
        return b.raised;
    }

    /** Nový dlhopis namiesto starého, ktorému dnes končí splatnosť. Firme v ťažkostiach už fondy nepožičajú. */
    void renew(Ctx c, CapitalRules r, CapitalState s, List<Bond> ending) {
        for (Bond old : ending) {
            boolean city = old.issuer.equals(c.cityTreasury());
            NpcFirm f = city ? null : firm(c, old.issuer);
            if (!city && (f == null || f.distress() >= 2)) continue;
            // Najprv úrok za posledný týždeň, potom výmena starého dlhopisu za nový.
            long interest = c.day() >= old.nextInterest ? old.interest() : 0;
            if (Capital.balance(c, old.issuer) < interest) continue;
            if (interest > 0) s.bonds.payInterest(c, old, interest);
            // Splatiť naraz sa žiada najviac polovica peňazí na účte; menšia firma tak dlh znižuje postupne.
            long least = Math.round(Math.max(0, old.left() - Capital.balance(c, old.issuer) / 2) * 100.0 / FUNDS_PCT);
            int grade = city ? 0 : CreditBook.grade(f);
            // Firma, ktorej sa nedarí, na nové investície nedostane a za starý dlh platí viac.
            emit(c, r, s, old.issuer, old.word, grade, grade > WORST ? least : Math.max(least, city ? citySize() : size(c, r, f)), city ? CITY_RATE : RATE[grade], old);
        }
    }

    void onNewDay(Ctx c, CapitalRules r, CapitalState s) {
        spend(c, s);
        if (r.emissionDays() <= 0 || c.day() < 10) return;
        Set<String> owing = s.bonds.bonds.stream().filter(b -> b.status != BondBook.PAID).map(b -> b.issuer).collect(Collectors.toSet());
        if (!owing.contains(c.cityTreasury()) && c.random().nextInt(12) == 0) emit(c, r, s, c.cityTreasury(), Words.key("capital.bond.city"), 0, citySize(), CITY_RATE, null);
        for (NpcFirm f : c.npc().activeFirms()) {
            // Priemerne raz za herný rok; firma, ktorá už dlhopis má, ho na konci obnoví.
            if (f.distress() > 0 || f.lossWeeks() > 0 || f.lastWeekRevenue() <= 0 || owing.contains(f.accountId()) || c.random().nextInt(DAYS) != 0) continue;
            int grade = CreditBook.grade(f);
            emit(c, r, s, f.accountId(), Words.firm(f), grade, size(c, r, f), RATE[grade], null);
        }
    }

    /** Firmy míňajú požičané peniaze: 70 % dostanú ľudia, ktorí prestavbu robia, 30 % stavebné a banské firmy za materiál. */
    private void spend(Ctx c, CapitalState s) {
        List<NpcFirm> sellers = null;
        for (Bond b : s.bonds.bonds) {
            if (b.toSpend <= 0 || b.status != BondBook.RUNNING) continue;
            long left = Math.max(1, b.issued + SPEND_DAYS - c.day() + 1);
            long today = Math.min(Math.max(1, b.toSpend / left), Capital.balance(c, b.issuer));
            b.toSpend -= today;
            if (today <= 0) continue;
            if (sellers == null) sellers = c.npc().activeFirms().stream().filter(f -> f.sector() == Sector.HOUSING || f.sector() == Sector.MINING).toList();
            long material = sellers.isEmpty() ? 0 : today * 30 / 100;
            NpcFirm seller = sellers.isEmpty() ? null : sellers.get(c.random().nextInt(sellers.size()));
            if (material > 0 && !seller.accountId().equals(b.issuer) && c.pay(TxType.CONSTRUCTION, b.issuer, seller.accountId(), material, "bond " + b.id)) {
                seller.earn(material);
                today -= material;
            }
            long people = 0, paid = 0;
            for (HouseholdGroup g : c.npc().groups()) people += g.employed();
            for (HouseholdGroup g : c.npc().groups()) {
                long part = people <= 0 ? 0 : Math.min(today - paid, Capital.ceil(today * g.employed(), people));
                if (part > 0 && c.pay(TxType.CONSTRUCTION, b.issuer, g.accountId(), part, "bond " + b.id)) paid += part;
            }
        }
    }
}
