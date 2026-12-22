package sk.realms.economy.commerce;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sk.realms.economy.commerce.Commerce.Refusal;
import sk.realms.economy.commerce.Commerce.Result;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.EventVisibility;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyCategory;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.finance.FinanceState;
import sk.realms.economy.invest.Listing;

/**
 * Zmluvný stôl: dvaja hráči dajú na stôl peniaze, tovar zo skladu trhoviska, akcie alebo celú firmu a obaja zapečatia.
 * Kým nie sú obe pečate, nič sa nehýbe; pri druhej server všetko znova overí a vymení naraz. Zmena ponuky zruší obe pečate.
 */
public final class DealBook {
    public static final int MAX_ITEMS = 5;

    /** Jedna strana stola. */
    public static final class Seat {
        public String owner = "";
        public String name = "";
        public String account = "";
        public long money;
        public Map<String, Long> goods = new LinkedHashMap<>();
        /** Akcie firiem na burze: ID → kusy. */
        public Map<String, Long> shares = new LinkedHashMap<>();
        /** Celé firmy (100 % podiel aj s vedením). */
        public List<String> firms = new ArrayList<>();
        public boolean sealed;

        public boolean taken() { return !owner.isEmpty(); }
        public boolean empty() { return money == 0 && goods.isEmpty() && shares.isEmpty() && firms.isEmpty(); }
        public int items() { return goods.size() + shares.size() + firms.size(); }
    }

    public static final class Table {
        public Seat[] seats = {new Seat(), new Seat()};
        /** Deň poslednej zmeny; opustený stôl sa po čase uvoľní. */
        public long touched;
        /** Koľko výmen sa pri stole podarilo (po výmene sa ukáže výsledok). */
        public int done;

        public int seatOf(String player) { return seats[0].owner.equals(player) ? 0 : seats[1].owner.equals(player) ? 1 : -1; }
    }

    public Map<String, Table> tables = new LinkedHashMap<>();

    public Table table(String pos) { return tables.computeIfAbsent(pos, k -> new Table()); }

    /** Posadí hráča na voľné miesto; tretí sa len pozerá (−1). */
    public int sit(String pos, String player, String name, String account, long day) {
        Table t = table(pos);
        int at = t.seatOf(player);
        if (at < 0) at = !t.seats[0].taken() ? 0 : !t.seats[1].taken() ? 1 : -1;
        if (at < 0) return -1;
        Seat s = t.seats[at];
        s.owner = player;
        s.name = name;
        s.account = account;
        t.touched = day;
        return at;
    }

    public Result leave(String pos, String player) {
        Table t = table(pos);
        int at = t.seatOf(player);
        if (at < 0) return Result.no(Refusal.NOT_FOUND);
        t.seats[at] = new Seat();
        t.seats[1 - at].sealed = false;
        return Result.ok(0);
    }

    private Seat changed(String pos, String player) {
        Table t = tables.get(pos);
        int at = t == null ? -1 : t.seatOf(player);
        return at < 0 ? null : t.seats[at];
    }

    private void touch(String pos, long day) {
        Table t = table(pos);
        t.seats[0].sealed = t.seats[1].sealed = false;
        t.touched = day;
    }

    // ---------------------------------------------------------------- ponuka

    public Result money(Finance.Ctx c, String pos, String player, long amount) {
        Seat s = changed(pos, player);
        if (s == null) return Result.no(Refusal.SEAT_TAKEN);
        if (amount < 0) return Result.no(Refusal.AMOUNT);
        if (amount > c.ledger().balance(s.account)) return Result.no(Refusal.FUNDS);
        s.money = amount;
        touch(pos, c.day());
        return Result.ok(amount);
    }

    public Result good(Finance.Ctx c, String pos, String player, String good, long units) {
        Seat s = changed(pos, player);
        if (s == null) return Result.no(Refusal.SEAT_TAKEN);
        if (c.marketRules().good(good) == null || units < 0 || units > CityMarket.MAX_UNITS) return Result.no(Refusal.AMOUNT);
        if (units > c.economy().market().warehouseOf(player, good)) return Result.no(Refusal.NO_GOODS);
        if (units > 0 && !s.goods.containsKey(good) && s.items() >= MAX_ITEMS) return Result.no(Refusal.TOO_MANY);
        if (units == 0) s.goods.remove(good); else s.goods.put(good, units);
        touch(pos, c.day());
        return Result.ok(units);
    }

    public Result shares(Finance.Ctx c, String pos, String player, String listing, long n) {
        Seat s = changed(pos, player);
        if (s == null) return Result.no(Refusal.SEAT_TAKEN);
        Listing l = c.invest().listings.get(listing);
        if (l == null) return Result.no(Refusal.NOT_FOUND);
        if (n < 0 || n > c.invest().shares(c.investCtx(), l, s.account)) return Result.no(Refusal.AMOUNT);
        if (n > 0 && !s.shares.containsKey(listing) && s.items() >= MAX_ITEMS) return Result.no(Refusal.TOO_MANY);
        if (n == 0) s.shares.remove(listing); else s.shares.put(listing, n);
        touch(pos, c.day());
        return Result.ok(n);
    }

    public Result firm(Finance.Ctx c, FinanceState f, String pos, String player, String companyId, boolean on) {
        Seat s = changed(pos, player);
        if (s == null) return Result.no(Refusal.SEAT_TAKEN);
        if (on) {
            Refusal no = saleable(c, f, companyId, player);
            if (no != Refusal.NONE) return Result.no(no);
            if (!s.firms.contains(companyId) && s.items() >= MAX_ITEMS) return Result.no(Refusal.TOO_MANY);
        }
        s.firms.remove(companyId);
        if (on) s.firms.add(companyId);
        touch(pos, c.day());
        return Result.ok(0);
    }

    /** Prečo sa firma nedá predať celá. */
    public static Refusal saleable(Finance.Ctx c, FinanceState f, String companyId, String player) {
        Company co = c.companies().company(companyId).orElse(null);
        if (co == null || !co.active() || !co.ownedBy(OwnerKind.PLAYER, player)) return Refusal.NOT_OWNER;
        // Živnosť je oprávnenie človeka, nie vec; na predaj ju treba najprv zmeniť na spoločnosť.
        if (co.form() == LegalForm.SOLE_TRADER) return Refusal.SOLE_TRADER;
        if (co.type().category() == CompanyCategory.FINANCE || co.type() == CompanyType.HOLDING || c.companies().listed(companyId)
                || f.holding.groups.values().stream().anyMatch(g -> g.daughters.containsKey(companyId))) return Refusal.NOT_FOR_SALE;
        return Refusal.NONE;
    }

    // ---------------------------------------------------------------- pečate

    public Result seal(Finance.Ctx c, FinanceState f, String pos, String player) {
        Table t = tables.get(pos);
        int at = t == null ? -1 : t.seatOf(player);
        if (at < 0) return Result.no(Refusal.SEAT_TAKEN);
        Seat mine = t.seats[at], other = t.seats[1 - at];
        if (!other.taken()) return Result.no(Refusal.WAIT_SEAL);
        if (mine.empty() && other.empty()) return Result.no(Refusal.EMPTY);
        Refusal no = check(c, f, mine);
        if (no != Refusal.NONE) return Result.no(no);
        mine.sealed = true;
        t.touched = c.day();
        if (!other.sealed) return Result.ok(0);
        no = check(c, f, other);
        if (no == Refusal.NONE) no = swap(c, mine, other);
        if (no != Refusal.NONE) {
            // Druhá strana medzitým prišla o to, čo ponúkala: obe pečate dolu a dohoda ostáva na stole.
            mine.sealed = other.sealed = false;
            return Result.no(switch (no) {
                case FUNDS -> Refusal.OTHER_FUNDS;
                case NO_GOODS -> Refusal.OTHER_GOODS;
                default -> Refusal.OTHER_SHARES;
            });
        }
        for (Seat s : t.seats) {
            s.money = 0;
            s.goods.clear();
            s.shares.clear();
            s.firms.clear();
            s.sealed = false;
        }
        t.done++;
        return Result.ok(1);
    }

    public Result unseal(Finance.Ctx c, String pos, String player) {
        Seat s = changed(pos, player);
        if (s == null) return Result.no(Refusal.SEAT_TAKEN);
        s.sealed = false;
        return Result.ok(0);
    }

    private static Refusal check(Finance.Ctx c, FinanceState f, Seat s) {
        if (c.ledger().balance(s.account) < s.money) return Refusal.FUNDS;
        for (Map.Entry<String, Long> e : s.goods.entrySet()) if (c.economy().market().warehouseOf(s.owner, e.getKey()) < e.getValue()) return Refusal.NO_GOODS;
        for (Map.Entry<String, Long> e : s.shares.entrySet()) {
            Listing l = c.invest().listings.get(e.getKey());
            if (l == null || c.invest().shares(c.investCtx(), l, s.account) < e.getValue()) return Refusal.AMOUNT;
        }
        for (String id : s.firms) {
            Refusal no = saleable(c, f, id, s.owner);
            if (no != Refusal.NONE) return no;
        }
        return Refusal.NONE;
    }

    /** Overené strany sa vymenia. Peniaze idú jednou transakciou a ako jediné môžu zlyhať, preto idú prvé. */
    private static Refusal swap(Finance.Ctx c, Seat a, Seat b) {
        List<Leg> legs = new ArrayList<>();
        if (a.money > 0) legs.add(new Leg(a.account, b.account, a.money));
        if (b.money > 0) legs.add(new Leg(b.account, a.account, b.money));
        if (!legs.isEmpty() && !c.ledger().post(TxType.CONTRACT, legs, "contract", null, c.day(), c.time()).ok()) return Refusal.FUNDS;
        give(c, a, b);
        give(c, b, a);
        return Refusal.NONE;
    }

    private static void give(Finance.Ctx c, Seat from, Seat to) {
        CityMarket m = c.economy().market();
        from.goods.forEach((good, n) -> m.addToWarehouse(to.owner, good, m.takeFromWarehouse(from.owner, good, n)));
        from.shares.forEach((id, n) -> c.invest().transfer(c.investCtx(), id, from.account, to.account, n));
        for (String id : from.firms) {
            Company co = c.companies().transfer(id, OwnerKind.PLAYER, to.owner);
            c.events().record(c.day(), "company_sold", EventVisibility.PUBLIC, co.accountId(), 0, Map.of("name", co.name()));
        }
    }

    void onNewDay(long day) { tables.values().removeIf(t -> t.touched < day - 7); }
}
