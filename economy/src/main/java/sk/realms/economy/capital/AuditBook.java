package sk.realms.economy.capital;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sk.realms.economy.capital.Capital.Refusal;
import sk.realms.economy.capital.Capital.Result;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.finance.HoldingBook;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.power.Words;

/**
 * Audítor (docs/economy/35): známka A–E zo skutočných čísel firmy. Hráč s audítorskou firmou dostáva zákazky mestských firiem a známku
 * určuje sám z toho, čo v účtoch a sklade našiel; či mal pravdu, ukáže čas.
 */
public final class AuditBook {
    public static final int DELAY = 14;

    public static final class Opinion {
        public int grade;
        public long day;
        public long until;
        /** Kto ju vydal (slovo). */
        public String by = "";
    }

    /** Zákazka mestskej firmy pre hráčovho audítora. */
    public static final class Order {
        public long id;
        public String company = "";
        public String firm = "";
        public String word = "";
        public long fee;
        public long day;
        public long until;
        /** Zisky štyroch týždňov, dlh, peniaze a sklad podľa knihy a podľa skutočnosti. */
        public List<Long> profits = new ArrayList<>();
        public long debt;
        public long cash;
        public long bookStock;
        public long realStock;
        public long bribe;
        int truth;
        /** Vydaná známka; −1 = čaká. */
        public int given = -1;
        public boolean took;
        public long checkDay = -1;
        /** 0 ešte nevieme, 1 známka sedela, 2 bola lepšia než pravda, 3 bola prísnejšia. */
        public int outcome;
    }

    public long nextId = 1;
    public Map<String, Opinion> opinions = new LinkedHashMap<>();
    public List<Order> orders = new ArrayList<>();
    /** Meno audítorskej firmy (bázické body). */
    public Map<String, Integer> names = new LinkedHashMap<>();

    public int name(String company) { return names.getOrDefault(company, 5_000); }

    private void name(String company, int change) { names.put(company, Math.max(500, Math.min(10_000, name(company) + change))); }

    public Opinion opinion(String account, long day) {
        Opinion o = opinions.get(account);
        return o == null || o.until < day ? null : o;
    }

    /** Platná známka alebo −1. */
    public int grade(String account, long day) {
        Opinion o = opinion(account, day);
        return o == null ? -1 : o.grade;
    }

    /** Bol účet v posledných 28 dňoch skontrolovaný? Taký holding sa na presuny peňazí pozerá pozornejšie. */
    boolean fresh(String companyId, long day) {
        Opinion o = opinions.get(Company.accountId(companyId));
        return o != null && day - o.day <= 28;
    }

    /** Skutočná známka: dlh voči peniazom a tržbám, zisky, platenie dlhov. */
    static int truth(Ctx c, CapitalState s, String companyId) {
        String account = Company.accountId(companyId);
        long money = Capital.balance(c, account), debt = s.finance().credit.debt(account) + s.bonds.debt(account);
        long revenue = c.companies().lastReport(companyId).map(r -> r.revenue()).orElse(0L);
        List<Long> profits = c.companies().profits(companyId);
        int bad = 0;
        if (debt > money + revenue * 4) bad += 2;
        else if (debt > money) bad++;
        long losses = profits.stream().skip(Math.max(0, profits.size() - 4)).filter(p -> p < 0).count();
        if (losses >= 3) bad += 2;
        else if (losses >= 1) bad++;
        if (profits.size() < 2) bad++; // firma bez histórie nemôže mať najlepšiu známku
        if (money < 2_000) bad++;
        if (s.finance().credit.entry(account) != null) bad += Math.max(0, s.finance().credit.grade(account) - 2);
        for (HoldingBook.Group g : s.finance().holding.groups.values()) if (g.daughters.containsKey(companyId) && g.daughters.get(companyId).suspicion >= 30) bad++;
        return Math.min(4, bad);
    }

    /** Majiteľ si objedná audit; {@code cook} = pred ním dá skrášliť výkazy. */
    public Result order(Ctx c, CapitalRules r, CapitalState s, String owner, String companyId, boolean cook) {
        Company co = c.companies().company(companyId).orElse(null);
        if (co == null || !co.active() || !co.ownedBy(OwnerKind.PLAYER, owner)) return Result.no(Refusal.NOT_OWNER);
        Opinion old = opinion(co.accountId(), c.day());
        if (old != null && c.day() - old.day < 7) return Result.no(Refusal.TOO_EARLY);
        // Audítorka iného hráča má prednosť; vlastnú firmu si nikto auditovať nesmie.
        Company by = null;
        for (Company x : c.companies().all()) {
            if (x.active() && x.type() == CompanyType.AUDITOR && x.ownerKind() == OwnerKind.PLAYER && !x.owner().equals(owner) && (by == null || name(x.id()) > name(by.id()))) by = x;
        }
        if (!c.pay(TxType.AUDIT_FEE, co.accountId(), by == null ? c.cityTreasury() : by.accountId(), r.auditFee(), "audit")) return Result.no(Refusal.COMPANY_FUNDS);
        int truth = truth(c, s, companyId), grade = truth;
        if (cook && truth > 0) {
            grade = truth - 1;
            s.traces.add(c, companyId, owner, TraceBook.Kind.BOOKS, 20, Math.max(1_000, s.bonds.debt(co.accountId()) / 10));
        }
        Opinion o = new Opinion();
        o.grade = grade;
        o.day = c.day();
        o.until = c.day() + r.auditDays();
        o.by = by == null ? Words.key("capital.audit.city") : Words.text(by.name());
        opinions.put(co.accountId(), o);
        return Result.ok(grade);
    }

    /** Odhalený podvod alebo nesplatený dlhopis: známka E, kým sa neurobí nový audit. */
    void fall(Ctx c, String account, String word) {
        Opinion o = new Opinion();
        o.grade = 4;
        o.day = c.day();
        o.until = c.day() + 56;
        o.by = Words.key("capital.audit.city");
        opinions.put(account, o);
    }

    // ---------------------------------------------------------------- zákazky

    public List<Order> of(String company) { return orders.stream().filter(o -> o.company.equals(company)).toList(); }

    public Result give(Ctx c, CapitalState s, String owner, long id, int grade, boolean bribe) {
        Order o = Capital.find(orders, x -> x.id == id);
        if (o == null || o.given >= 0 || Capital.company(c, o.company, owner, CompanyType.AUDITOR) == null) return Result.no(Refusal.NOT_FOUND);
        if (grade < 0 || grade > 4) return Result.no(Refusal.AMOUNT);
        NpcFirm f = c.npc().firm(o.firm);
        if (f == null || !f.active()) return Result.no(Refusal.CLOSED);
        String to = Company.accountId(o.company);
        long fee = Math.min(o.fee, Capital.balance(c, f.accountId())), got = c.pay(TxType.AUDIT_FEE, f.accountId(), to, fee, "audit " + id) ? fee : 0;
        long extra = Math.min(o.bribe, Capital.balance(c, f.accountId()));
        if (bribe && extra > 0 && c.pay(TxType.BRIBE, f.accountId(), to, extra, "audit " + id)) {
            o.took = true;
            grade = Math.min(grade, 1); // kto platí, chce dobrú známku
            s.traces.add(c, o.company, owner, TraceBook.Kind.BRIBE, 28, extra);
            got += extra;
        }
        o.given = grade;
        o.checkDay = c.day() + DELAY;
        Opinion x = new Opinion();
        x.grade = grade;
        x.day = c.day();
        x.until = c.day() + 56;
        x.by = Words.text(c.companies().company(o.company).map(Company::name).orElse(""));
        opinions.put(f.accountId(), x);
        return Result.ok(got);
    }

    Order create(Ctx c, String company, NpcFirm f) {
        var rnd = c.random();
        Order o = new Order();
        o.id = nextId++;
        o.company = company;
        o.firm = f.id();
        o.word = Words.firm(f);
        o.day = c.day();
        o.until = c.day() + 7;
        o.fee = Capital.round(400 + f.lastWeekRevenue() / 20.0, 50);
        // Časť firiem ukazuje v knihách tovar, ktorý v sklade nie je.
        boolean cooked = rnd.nextInt(100) < 30;
        o.truth = cooked ? 3 + rnd.nextInt(2) : Math.min(4, rnd.nextInt(3) + (f.lossWeeks() > 0 ? 1 : 0));
        long revenue = Math.max(2_000, f.lastWeekRevenue());
        for (int i = 0; i < 4; i++) {
            boolean loss = !cooked && i < o.truth && o.truth >= 2;
            o.profits.add(Capital.round(revenue * (0.05 + rnd.nextDouble() * 0.12), 10) * (loss ? -1 : 1));
        }
        java.util.Collections.shuffle(o.profits, rnd);
        o.cash = Capital.round(revenue * (1.6 - (cooked ? 0.8 : o.truth * 0.3)) * (0.9 + rnd.nextDouble() * 0.2), 100);
        o.debt = Capital.round(revenue * (cooked ? 1.4 : 0.2 + o.truth * 0.6) * (0.9 + rnd.nextDouble() * 0.2), 100);
        o.bookStock = 200 + rnd.nextInt(500);
        o.realStock = Math.round(o.bookStock * (cooked ? 0.55 + rnd.nextDouble() * 0.25 : 0.97 + rnd.nextDouble() * 0.05));
        if (cooked && rnd.nextInt(100) < 60) o.bribe = Capital.round(o.fee * (2 + rnd.nextDouble() * 2), 100);
        orders.add(o);
        return o;
    }

    void onNewDay(Ctx c, CapitalRules r, CapitalState s) {
        orders.removeIf(o -> !Capital.active(c, o.company) || o.given < 0 && c.day() > o.until || o.outcome > 0 && c.day() > o.checkDay + 28);
        for (Order o : orders) {
            if (o.outcome > 0 || o.given < 0 || c.day() < o.checkDay) continue;
            o.outcome = o.given < o.truth ? 2 : o.given > o.truth + 1 ? 3 : 1;
            name(o.company, o.outcome == 1 ? 500 : o.outcome == 2 ? -700 * (o.truth - o.given) : -300);
            if (o.outcome == 2 && o.truth >= 3) {
                String who = Words.text(c.companies().company(o.company).map(Company::name).orElse("?"));
                Capital.news(c, "audit_wrong", "exchange", 2, -1, who, o.word);
            }
        }
        for (Company x : c.companies().all()) {
            if (!x.active() || x.type() != CompanyType.AUDITOR || x.ownerKind() != OwnerKind.PLAYER) continue;
            long open = orders.stream().filter(o -> o.company.equals(x.id()) && o.given < 0).count();
            if (open >= 3 || c.random().nextInt(10_000) >= name(x.id()) * 0.6) continue;
            List<NpcFirm> firms = c.npc().activeFirms().stream().filter(f -> orders.stream().noneMatch(o -> o.firm.equals(f.id()) && c.day() - o.day < 28)).toList();
            if (!firms.isEmpty()) create(c, x.id(), firms.get(c.random().nextInt(firms.size())));
        }
        opinions.values().removeIf(o -> o.until + 56 < c.day());
    }
}
