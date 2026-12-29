package sk.realms.economy.power;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.capital.BondBook;
import sk.realms.economy.capital.CapitalState;
import sk.realms.economy.capital.FundBook;
import sk.realms.economy.casino.CasinoState;
import sk.realms.economy.commerce.CommerceRules;
import sk.realms.economy.commerce.ShopBook;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.MarketRules;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyRegistry;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.finance.Loan;
import sk.realms.economy.finance.TradeBook;
import sk.realms.economy.invest.Fund;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.npc.NpcBank;

/**
 * Ocenenie firiem a celého majetku (docs/economy/62). Jediné miesto, kde sa majetok počíta; len číta, nič nemení. Firma mimo burzy má
 * cenu väčšieho z dvoch čísel: čo vlastní, alebo koľko zarába (priemerný týždenný zisk krát násobok burzy). K tomu sa pripočítajú jej
 * cenné papiere a odpočítajú dlhy. Firma na burze má cenu svojich akcií.
 */
public final class Valuation {
    /** Priemer sa ráta vždy zo štyroch týždňov: jeden vydarený týždeň z novej firmy poklad neurobí. */
    public static final int WEEKS = CompanyRegistry.PROFIT_HISTORY;

    /** Čo drží svet a nie účtovná kniha. */
    public interface Outside {
        Outside NONE = new Outside() { };

        /** Za koľko by sa dnes postavili budovy podniku. */
        default long buildings(String company) { return 0; }

        default @Nullable CasinoState casino() { return null; }

        default CommerceRules rules() { return CommerceRules.DEFAULTS; }
    }

    /**
     * Ocenená firma. {@code profit} = priemerný zisk za týždeň, {@code earns} = cena podľa zisku, {@code owns} = cena podľa majetku
     * (peniaze, tovar, vybavenie, budova), {@code invested} = cenné papiere, {@code share} = podiel majiteľa v ‰, ak je na burze (inak −1).
     */
    public record Firm(String id, String name, String type, long profit, long earns, long cash, long stock, long kit, long building,
                       long invested, long debt, int share, long value) {
        public long owns() { return cash + stock + kit + building; }

        /** Rozhodol zisk, nie majetok? */
        public boolean byProfit() { return earns > owns(); }
    }

    /** Ostatný majetok; {@code word} podľa {@link Words}, {@code count} = kusy (0 = neuvádza sa). */
    public record Item(int part, String word, long count, long value) { }

    /** Celý majetok účtu po položkách. */
    public static final class Sheet {
        public StandingBook.Parts parts = new StandingBook.Parts();
        public List<Firm> firms = new ArrayList<>();
        public List<Item> items = new ArrayList<>();

        private void add(int part, String word, long count, long value) {
            if (value <= 0) return;
            items.add(new Item(part, word, count, value));
            switch (part) {
                case StandingBook.CASH -> parts.cash += value;
                case StandingBook.SHARES -> parts.shares += value;
                case StandingBook.FUNDS -> parts.funds += value;
                case StandingBook.GOODS -> parts.goods += value;
                default -> parts.debt += value;
            }
        }
    }

    /** Firmy podľa majiteľa a dlhy podľa účtu spočítané raz pre všetkých; inak by denná dávka rástla s druhou mocninou počtu firiem. */
    static final class Index {
        final Map<String, List<Company>> firms = new HashMap<>();
        final Map<String, Long> debts = new HashMap<>();

        Index(Finance.Ctx c, PowerState all) {
            for (Company co : c.companies().all()) if (co.active()) firms.computeIfAbsent(owner(co), k -> new ArrayList<>()).add(co);
            for (Loan l : all.finance().credit.loans) if (l.open()) debts.merge(l.borrower, l.left + l.owedInterest, Long::sum);
        }
    }

    private Valuation() {
    }

    static String owner(Company co) { return co.ownerKind() == OwnerKind.PLAYER ? "player:" + co.owner() : co.owner(); }

    // ---------------------------------------------------------------- firma

    public static Firm firm(Finance.Ctx c, PowerState all, Company co) { return firm(c, all, co, all.finance().credit.debt(co.accountId())); }

    private static Firm firm(Finance.Ctx c, PowerState all, Company co, long loans) {
        long profit = profit(c, co);
        long earns = Math.max(0, profit) * c.investCtx().rules().playerFirmWeeks() * c.invest().trustPct(co.id()) / 100;
        long cash = Math.max(0, c.companies().ownCash(co)), stock = 0, kit = 0;
        CapitalState capital = all.capital();
        if (co.type() == CompanyType.BANK) {
            // Vklady patria klientom; majiteľova je len banka po ich vyplatení.
            NpcBank b = c.npc().playerBankOf(co.id());
            if (b != null) cash = Math.max(0, cash + c.npc().loans(c.ledger(), b.id()) - c.npc().allDeposits(c.ledger(), b.id())
                    - c.economy().centralBank().loans().getOrDefault(b.accountId(), 0L));
        }
        if (capital != null) cash += capital.lender.lent(co.accountId());
        CommerceRules rules = all.outside().rules();
        ShopBook.Shop shop = all.shops().shops.get(co.id());
        if (shop != null) {
            // Tovar za nákupnú cenu, nie za tú, ktorú si majiteľ napísal na pult.
            for (ShopBook.Line l : shop.lines) stock += (l.stock + l.bulk) * l.usual * rules.wholesalePct() / 100;
            for (int i = 0; i < Math.min(shop.equipment, rules.equipmentCost().size()); i++) kit += rules.equipmentCost().get(i);
        }
        long building = all.outside().buildings(co.id());
        long invested = MagnateBook.shareValue(c, all.finance(), co.accountId());
        for (Fund f : c.invest().funds.values()) invested += f.value(co.accountId());
        long debt = loans;
        if (capital != null) {
            for (FundBook.BigFund f : capital.funds.funds) invested += capital.funds.value(c, capital, f, f.holders.get(co.accountId()));
            for (BondBook.Bond b : capital.bonds.bonds) if (b.status == BondBook.RUNNING) invested += b.holders.getOrDefault(co.accountId(), 0L);
            debt += capital.bonds.debt(co.accountId());
        }
        long value = invested + Math.max(earns, cash + stock + kit + building) - debt;
        // Firma s vlastnou pokladnicou ručí len tým, čo má; dlh podniku v spoločnej peňaženke platí majiteľ.
        if (!c.companies().pooled(co.id())) value = Math.max(0, value);
        int share = -1;
        Listing l = c.invest().listings.get(co.id());
        if (l != null) {
            share = (int) MagnateBook.holds(c, all.finance(), l, owner(co));
            value = share * l.price / 100;
        }
        return new Firm(co.id(), co.name(), co.type().name(), profit, earns, cash, stock, kit, building, invested, debt, share, value);
    }

    /** Priemerný zisk za týždeň. */
    private static long profit(Finance.Ctx c, Company co) { return c.companies().profits(co.id()).stream().mapToLong(Long::longValue).sum() / WEEKS; }

    // ---------------------------------------------------------------- celý majetok

    public static Sheet of(Finance.Ctx c, PowerState all, String account) { return of(c, all, account, new Index(c, all)); }

    static Sheet of(Finance.Ctx c, PowerState all, String account, Index index) {
        Sheet s = new Sheet();
        CapitalState capital = all.capital();
        boolean player = account.startsWith("player:");
        String id = player ? account.substring(7) : account;
        s.add(StandingBook.CASH, Words.key("wealth.item.account"), 0, balance(c, account));
        for (Company co : index.firms.getOrDefault(account, List.of())) {
            Firm f = firm(c, all, co, index.debts.getOrDefault(co.accountId(), 0L));
            s.firms.add(f);
            s.parts.firms += f.value;
        }
        for (Listing l : c.invest().listings.values()) {
            // Akcie vlastnej firmy už sú medzi firmami.
            if (!l.npc && s.firms.stream().anyMatch(f -> f.id.equals(l.id))) continue;
            long n = MagnateBook.holds(c, all.finance(), l, account);
            s.add(StandingBook.SHARES, Words.listing(c, l), n, n * l.price / 100);
        }
        for (Fund f : c.invest().funds.values()) s.add(StandingBook.FUNDS, Words.key("fund.type." + f.type.key()), 0, f.value(account));
        if (capital != null) {
            for (FundBook.BigFund f : capital.funds.funds) s.add(StandingBook.FUNDS, Words.key("capital.fund." + f.kind.key()), 0, capital.funds.value(c, capital, f, f.holders.get(account)));
            for (BondBook.Bond b : capital.bonds.bonds) if (b.status == BondBook.RUNNING) s.add(StandingBook.FUNDS, Words.key("wealth.item.bond"), 0, b.holders.getOrDefault(account, 0L));
        }
        if (player) player(c, all, s, account, id);
        s.add(StandingBook.DEBT, Words.key("wealth.item.loans"), 0, index.debts.getOrDefault(account, 0L));
        s.firms.sort(Comparator.comparingLong(Firm::value).reversed());
        s.items.sort(Comparator.comparingLong(Item::value).reversed());
        return s;
    }

    private static void player(Finance.Ctx c, PowerState all, Sheet s, String account, String id) {
        s.add(StandingBook.CASH, Words.key("wealth.item.notes"), 0, all.standing.pocket.getOrDefault(account, 0L));
        s.add(StandingBook.CASH, Words.key("wealth.item.chips"), 0, balance(c, CasinoState.chips(id)));
        MarketRules r = c.marketRules();
        CityMarket m = c.economy().market();
        Map<String, Long> goods = new HashMap<>(m.warehouseOf(id));
        for (CityMarket.Order o : m.ordersOf(id)) {
            if (o.side() == CityMarket.Side.SELL) goods.merge(o.good(), o.remaining(), Long::sum);
            else s.add(StandingBook.CASH, Words.key("wealth.item.orders"), 0, o.escrowLeft());
        }
        for (Loan l : all.finance().credit.loans) if (l.open() && l.collateral == Loan.GOODS && l.borrower.equals(account)) goods.merge(l.pledge, l.pledgeUnits, Long::sum);
        goods.forEach((good, n) -> s.add(StandingBook.GOODS, Words.item(good), n, n * m.mid(good, r) / 100));
        for (TradeBook.Shipment x : all.finance().trade.travelling(id)) if (!x.prepaid) s.add(StandingBook.GOODS, Words.key("wealth.item.cart"), 0, x.money);
        CasinoState casino = all.outside().casino();
        if (casino == null || !casino.founded || !casino.founder.equals(id)) return;
        long week = casino.evenings.stream().mapToLong(e -> e.profit).sum() / WEEKS, bank = balance(c, CasinoState.HOUSE);
        long earns = Math.max(0, week) * c.investCtx().rules().playerFirmWeeks();
        Firm f = new Firm("", "", "CASINO", week, earns, bank, 0, 0, 0, 0, 0, -1, Math.max(bank, earns));
        s.firms.add(f);
        s.parts.firms += f.value;
    }

    private static long balance(Finance.Ctx c, String account) { return c.ledger().hasAccount(account) ? Math.max(0, c.ledger().balance(account)) : 0; }
}
