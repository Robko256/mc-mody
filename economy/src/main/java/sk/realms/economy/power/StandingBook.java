package sk.realms.economy.power;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyRegistry;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.finance.FinanceState;
import sk.realms.economy.finance.Loan;
import sk.realms.economy.invest.Fund;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.npc.Sector;

/** Postavenie hráčov a magnátov v meste: majetok, podiely na trhu a poradie za posledných 28 dní. Len meria, nič nemení. */
public final class StandingBook {
    public static final int HISTORY = 28;
    static final int TREND_DAYS = 7;

    /** Z čoho sa majetok skladá; dlhy sú kladné číslo. */
    public static final class Parts {
        public long cash;
        public long firms;
        public long shares;
        public long funds;
        public long debt;

        public long total() { return cash + firms + shares + funds - debt; }

        long part(int i) { return switch (i) { case 0 -> cash; case 1 -> firms; case 2 -> shares; case 3 -> funds; default -> -debt; }; }
    }

    static final String[] PART = {"cash", "firms", "shares", "funds", "debt"};

    /** Majetok účtu po dňoch, najnovší na konci. */
    public Map<String, List<Parts>> wealth = new LinkedHashMap<>();
    /** Podiel firmy na jej trhu po dňoch v bázických bodoch. */
    public Map<String, List<Integer>> share = new LinkedHashMap<>();
    /** Miesto v poradí po dňoch. */
    public Map<String, List<Integer>> place = new LinkedHashMap<>();

    /** Riadok rebríčka v novinách. {@code word} = meno ako slovo, {@code owns} = čo má a koľko z toho. */
    public static final class Rank {
        public String account = "";
        public String word = "";
        /** Prázdne = hráč; inak povaha magnáta. */
        public String nature = "";
        public long wealth;
        /** −1 klesá, 0 drží sa, 1 rastie. */
        public int trend;
        public List<PressBook.Row> owns = new ArrayList<>();
        public long debt;
        /** Posledný ťah magnáta: druh, slová, pred koľkými dňami. */
        public String move = "";
        public List<String> moveArgs = new ArrayList<>();
        public long moveDay = -1;
        /** Čo sa o ňom vie: kľúč vety a jej slová. */
        public List<Fact> facts = new ArrayList<>();
    }

    public record Fact(String key, List<String> args) {
        static Fact of(String key, String... args) { return new Fact(key, List.of(args)); }
    }

    // ---------------------------------------------------------------- výpočet

    public static Parts parts(Finance.Ctx c, FinanceState f, String account) {
        return parts(c, f, account, null, null);
    }

    /** Ako {@link #parts(Finance.Ctx, FinanceState, String)}, ale s vopred spočítanými firmami a dlhmi (denná dávka pre všetkých naraz). */
    private static Parts parts(Finance.Ctx c, FinanceState f, String account, Map<String, List<Company>> firms, Map<String, Long> debts) {
        Parts p = new Parts();
        p.cash = Math.max(0, c.ledger().balance(account));
        p.shares = MagnateBook.shareValue(c, f, account);
        p.debt = debts == null ? f.credit.debt(account) : debts.getOrDefault(account, 0L);
        for (Fund x : c.invest().funds.values()) p.funds += x.value(account);
        for (Company co : firms == null ? companies(c, account) : firms.getOrDefault(account, List.of())) {
            p.debt += debts == null ? f.credit.debt(co.accountId()) : debts.getOrDefault(co.accountId(), 0L);
            p.firms += Math.max(0, c.ledger().balance(co.accountId())) + MagnateBook.shareValue(c, f, co.accountId());
        }
        return p;
    }

    /** Firmy účtu, ktoré nie sú na burze (tie na burze sú v akciách). */
    private static List<Company> companies(Finance.Ctx c, String account) {
        List<Company> out = new ArrayList<>();
        boolean player = account.startsWith("player:");
        for (Company co : c.companies().ownedBy(player ? OwnerKind.PLAYER : OwnerKind.NPC, player ? account.substring(7) : account)) {
            if (co.active() && !c.companies().listed(co.id())) out.add(co);
        }
        return out;
    }

    void onNewDay(Finance.Ctx c, PowerState all) {
        List<String> who = accounts(c, all);
        wealth.keySet().retainAll(who);
        place.keySet().retainAll(who);
        // Firmy a dlhy sa spočítajú raz pre všetkých; inak by dávka rástla s druhou mocninou počtu firiem.
        Map<String, List<Company>> firms = new java.util.HashMap<>();
        Map<Sector, Long> sectors = new java.util.EnumMap<>(Sector.class);
        for (Company co : c.companies().all()) {
            if (!co.active()) continue;
            if (co.ownerKind() == OwnerKind.PLAYER && co.type() != CompanyType.BANK) sectors.merge(InvestMarket.sectorOf(co.type()), revenue(c, co), Long::sum);
            if (c.companies().listed(co.id())) continue;
            firms.computeIfAbsent(co.ownerKind() == OwnerKind.PLAYER ? "player:" + co.owner() : co.owner(), k -> new ArrayList<>()).add(co);
        }
        Map<String, Long> debts = new java.util.HashMap<>();
        for (sk.realms.economy.finance.Loan l : all.finance().credit.loans) if (l.open()) debts.merge(l.borrower, l.left + l.owedInterest, Long::sum);
        for (String a : who) push(wealth.computeIfAbsent(a, k -> new ArrayList<>()), parts(c, all.finance(), a, firms, debts));
        who.sort(Comparator.comparingLong((String a) -> last(wealth.get(a)).total()).reversed());
        for (int i = 0; i < who.size(); i++) push(place.computeIfAbsent(who.get(i), k -> new ArrayList<>()), i + 1);
        List<String> alive = new ArrayList<>();
        for (Company co : c.companies().all()) {
            if (!co.active() || co.ownerKind() != OwnerKind.PLAYER) continue;
            alive.add(co.id());
            push(share.computeIfAbsent(co.id(), k -> new ArrayList<>()), shareBps(c, all, co, sectors));
        }
        share.keySet().retainAll(alive);
    }

    private static <T> void push(List<T> l, T v) {
        l.add(v);
        while (l.size() > HISTORY) l.removeFirst();
    }

    private static <T> T last(List<T> l) { return l.getLast(); }

    /** Hráči s účtom a činní magnáti. */
    private static List<String> accounts(Finance.Ctx c, PowerState all) {
        List<String> out = new ArrayList<>();
        for (Account a : c.ledger().accounts()) if (a.kind() == AccountKind.PLAYER) out.add(a.id());
        for (MagnateBook.Magnate m : all.magnates.active()) out.add(m.account());
        return out;
    }

    /** Podiel firmy na jej trhu: vklady, čitatelia alebo tržby odvetvia za 7 dní. */
    public static int shareBps(Finance.Ctx c, PowerState all, Company co) { return shareBps(c, all, co, null); }

    private static int shareBps(Finance.Ctx c, PowerState all, Company co, Map<Sector, Long> playerRevenue) {
        if (co.type() == CompanyType.BANK) {
            NpcBank b = c.npc().playerBankOf(co.id());
            long sum = 0;
            for (NpcBank x : c.npc().banks()) if (x.active()) sum += c.npc().allDeposits(c.ledger(), x.id());
            return b == null || sum <= 0 ? 0 : (int) (c.npc().allDeposits(c.ledger(), b.id()) * 10_000 / sum);
        }
        if (co.type() == CompanyType.PUBLISHER) {
            PressBook.Paper p = all.press.paper(co.id());
            return p == null ? 0 : PressBook.reachBps(c, p);
        }
        Sector s = InvestMarket.sectorOf(co.type());
        long mine = revenue(c, co), sum = 0;
        if (playerRevenue != null) sum = playerRevenue.getOrDefault(s, 0L);
        else for (Company x : c.companies().all()) if (x.active() && x.ownerKind() == OwnerKind.PLAYER && x.type() != CompanyType.BANK && InvestMarket.sectorOf(x.type()) == s) sum += revenue(c, x);
        for (NpcFirm f : c.npc().activeFirms()) if (f.sector() == s) sum += f.lastWeekRevenue() > 0 ? f.lastWeekRevenue() : f.revenueWeek();
        return sum <= 0 ? 0 : (int) (mine * 10_000 / sum);
    }

    private static long revenue(Finance.Ctx c, Company co) {
        CompanyRegistry.Book b = c.companies().book(co.id());
        long sum = 0;
        if (b != null) for (var e : b.days.entrySet()) if (e.getKey() > c.day() - 8) sum += e.getValue().revenue;
        // Po uzávierke sa denné tržby začnú odznova, chýbajúce dni doplní posledný výkaz.
        if (b != null && b.lastReport != null) {
            long days = Math.max(1, b.lastReport.toDay() - b.lastReport.fromDay()), missing = 7 - Math.clamp(c.day() - b.lastReport.toDay(), 0, 7);
            sum += b.lastReport.revenue() * Math.min(days, missing) / days;
        }
        return sum;
    }

    /** Čoho je to podiel (kľúč {@code realms_economy.standing.of.<kľúč>}). */
    public static String of(CompanyType t) {
        return t == CompanyType.BANK ? "deposits" : t == CompanyType.PUBLISHER ? "readers" : InvestMarket.sectorOf(t).key();
    }

    // ---------------------------------------------------------------- čítanie

    /** Podiel teraz a pred 28 dňami (alebo najstarší známy). */
    public int change(String company) {
        List<Integer> l = share.getOrDefault(company, List.of());
        return l.size() < 2 ? 0 : l.getLast() - l.getFirst();
    }

    public int share(String company) { return share.getOrDefault(company, List.of(0)).getLast(); }

    public int place(String account) { return place.containsKey(account) ? place.get(account).getLast() : 0; }

    public int placeBefore(String account) { return place.containsKey(account) ? place.get(account).getFirst() : 0; }

    /** Dve vety o tom, čo hráča najviac posunulo: najväčší zisk a najväčšia strata za sledované dni. */
    public List<Fact> why(Finance.Ctx c, String account) {
        List<Fact> out = new ArrayList<>();
        Company up = null, down = null;
        if (account.startsWith("player:")) for (Company co : c.companies().ownedBy(OwnerKind.PLAYER, account.substring(7))) {
            if (!share.containsKey(co.id())) continue;
            int d = change(co.id());
            if (d >= 100 && (up == null || d > change(up.id()))) up = co;
            if (d <= -100 && (down == null || d < change(down.id()))) down = co;
        }
        if (up != null) out.add(Fact.of("share_up_" + of(up.type()), Words.text(up.name()), Words.whole(change(up.id()))));
        if (down != null) out.add(Fact.of("share_down_" + of(down.type()), Words.text(down.name()), Words.whole(-change(down.id()))));
        List<Parts> h = wealth.getOrDefault(account, List.of());
        if (out.size() < 2 && h.size() > 1) {
            int best = -1;
            long top = 0;
            for (int i = 0; i < PART.length; i++) {
                long d = h.getLast().part(i) - h.getFirst().part(i);
                if (Math.abs(d) > Math.abs(top)) {
                    top = d;
                    best = i;
                }
            }
            if (best >= 0 && Math.abs(top) >= 100) out.add(Fact.of(PART[best] + (top > 0 ? "_up" : "_down"), Words.money(Math.abs(top))));
        }
        return out;
    }

    /** Poradie, ako ho vytlačia noviny. */
    public List<Rank> ranking(Finance.Ctx c, PowerState all) {
        List<Rank> out = new ArrayList<>();
        for (String a : accounts(c, all)) {
            Rank r = new Rank();
            r.account = a;
            Parts p = parts(c, all.finance(), a);
            r.wealth = p.total();
            r.debt = p.debt;
            List<Parts> h = wealth.getOrDefault(a, List.of());
            long was = h.size() < 2 ? r.wealth : h.get(Math.max(0, h.size() - TREND_DAYS)).total();
            long d = r.wealth - was;
            r.trend = Math.abs(d) * 200 < Math.abs(was) ? 0 : Long.signum(d);
            for (Company co : companies(c, a)) r.owns.add(new PressBook.Row(Words.text(co.name()), Words.whole(10_000), PressBook.FLAT));
            for (Listing l : c.invest().listings.values()) {
                long n = MagnateBook.holds(c, all.finance(), l, a);
                if (n >= 20) r.owns.add(new PressBook.Row(Words.listing(c, l), Words.whole(n * 10), PressBook.FLAT));
            }
            for (NpcFirm f : c.npc().activeFirms()) {
                if (!c.invest().listings.containsKey(f.id()) && f.owners().containsKey(a)) r.owns.add(new PressBook.Row(Words.firm(f), Words.whole(f.owners().get(a)), PressBook.FLAT));
            }
            r.owns.sort(Comparator.comparingLong((PressBook.Row x) -> Long.parseLong(x.value().substring(2))).reversed());
            while (r.owns.size() > 3) r.owns.removeLast();
            MagnateBook.Magnate m = all.magnates.byAccount(a);
            if (m == null) r.word = Words.text(c.ledger().account(a).name());
            else magnate(c, all, m, r);
            out.add(r);
        }
        out.sort(Comparator.comparingLong((Rank r) -> r.wealth).reversed());
        while (out.size() > 12) out.removeLast();
        return out;
    }

    private static void magnate(Finance.Ctx c, PowerState all, MagnateBook.Magnate m, Rank r) {
        r.word = m.word();
        r.nature = m.nature.name().toLowerCase(java.util.Locale.ROOT);
        r.move = m.lastType;
        r.moveArgs.addAll(m.lastArgs);
        r.moveDay = m.lastDay;
        for (Loan l : all.finance().credit.of(m.account())) {
            if (!l.open()) continue;
            NpcBank b = c.npc().bank(l.bank);
            if (l.lateSince >= 0) r.facts.add(Fact.of("late", Words.bank(b)));
            else if (l.collateral == Loan.SHARES && c.invest().listings.containsKey(l.pledge)) r.facts.add(Fact.of("pledge", Words.bank(b), Words.listing(c, c.invest().listings.get(l.pledge))));
            else r.facts.add(Fact.of("loan", Words.bank(b)));
            break;
        }
        for (MagnateBook.Bid b : all.magnates.bids.values()) {
            if (b.bidder.equals(m.account()) && c.invest().listings.containsKey(b.listing)) r.facts.add(Fact.of("bid", Words.listing(c, c.invest().listings.get(b.listing))));
        }
        for (var e : all.magnates.wars.entrySet()) {
            NpcFirm f = c.npc().firm(e.getKey());
            if (e.getValue().magnate().equals(m.id) && f != null) r.facts.add(Fact.of("war", Words.firm(f)));
        }
        long cash = c.ledger().balance(m.account());
        if (cash < 15_000) r.facts.add(Fact.of("poor"));
        else if (cash > 40_000) r.facts.add(Fact.of("rich", Words.money(cash / 1_000 * 1_000)));
        if (r.facts.isEmpty()) r.facts.add(Fact.of("quiet"));
        while (r.facts.size() > 2) r.facts.removeLast();
    }
}
