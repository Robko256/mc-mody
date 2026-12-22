package sk.realms.economy.commerce;

import java.util.ArrayList;
import java.util.List;
import sk.realms.economy.commerce.Commerce.Refusal;
import sk.realms.economy.commerce.Commerce.Result;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.TxType;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.npc.Sector;

/**
 * Dodávka vopred: kupec a predajca sa dnes dohodnú na cene, tovar a peniaze sa vymenia až v deň dodania. Obaja zložia zálohu;
 * kto nedodrží slovo, príde o ňu v prospech druhého.
 */
public final class ForwardBook {
    public static final String ESCROW = "city:city:forward_escrow";
    public static final int MAX_OFFERS = 5;
    static final int NPC_OFFERS = 3;

    public enum Status { OPEN, SIGNED, DONE, SELLER_FAILED, BUYER_FAILED, WITHDRAWN }

    /** Druh kupca alebo predajcu: hráč, mesto alebo mestská firma. */
    public enum Side { PLAYER, CITY, FIRM }

    public static final class Contract {
        public long id;
        public Side buyerKind = Side.PLAYER;
        /** UUID hráča alebo ID firmy; pri meste prázdne. Meno firmy je {@code kľúč prekladu|meno zakladateľa}. */
        public String buyer = "";
        public String buyerName = "";
        public String buyerAccount = "";
        public Side sellerKind = Side.PLAYER;
        public String seller = "";
        public String sellerName = "";
        public String sellerAccount = "";
        public String good = "";
        public long units;
        /** Cena za kus v eurách. */
        public long price;
        public long deposit;
        public long posted;
        public long due;
        public long closed = -1;
        public Status status = Status.OPEN;

        public long total() { return units * price; }
        public boolean has(String player) { return buyerKind == Side.PLAYER && buyer.equals(player) || sellerKind == Side.PLAYER && seller.equals(player); }
    }

    public List<Contract> contracts = new ArrayList<>();
    public long nextId = 1;

    public Contract get(long id) {
        for (Contract k : contracts) if (k.id == id) return k;
        return null;
    }

    private static void ensure(Finance.Ctx c) { c.ledger().openAccount(ESCROW, AccountKind.CITY, "", "city.forward_escrow", c.day()); }

    static long deposit(CommerceRules r, long total) { return Math.max(1, (total * r.forwardBps() + 9_999) / 10_000); }

    // ---------------------------------------------------------------- hráč

    /** Hráč vypíše dopyt; zálohu zloží hneď, aby ponuka nebola len sľub. */
    public Result post(Finance.Ctx c, CommerceRules r, String player, String name, String account, String good, long units, long price, int days) {
        if (c.marketRules().good(good) == null) return Result.no(Refusal.NOT_FOUND);
        if (units <= 0 || units > CityMarket.MAX_UNITS || price <= 0 || price > ShopBook.MAX_PRICE || days < 2 || days > 28) return Result.no(Refusal.AMOUNT);
        if (contracts.stream().filter(k -> k.status == Status.OPEN && k.buyer.equals(player)).count() >= MAX_OFFERS) return Result.no(Refusal.TOO_MANY);
        Contract k = offer(r, Side.PLAYER, player, name, account, good, units, price, c.day(), days);
        ensure(c);
        if (!c.pay(TxType.FORWARD, account, ESCROW, k.deposit, "deposit " + k.id)) return Result.no(Refusal.FUNDS);
        contracts.add(k);
        return Result.ok(k.deposit);
    }

    private Contract offer(CommerceRules r, Side kind, String buyer, String name, String account, String good, long units, long price, long day, int days) {
        Contract k = new Contract();
        k.id = nextId++;
        k.buyerKind = kind;
        k.buyer = buyer;
        k.buyerName = name;
        k.buyerAccount = account;
        k.good = good;
        k.units = units;
        k.price = price;
        k.deposit = deposit(r, k.total());
        k.posted = day;
        k.due = day + days;
        return k;
    }

    /** Hráč sa zaviaže dodať. Tovar mať ešte nemusí, zálohu áno. */
    public Result sign(Finance.Ctx c, long id, String player, String name, String account) {
        Contract k = get(id);
        if (k == null || k.status != Status.OPEN) return Result.no(Refusal.NOT_FOUND);
        if (k.has(player)) return Result.no(Refusal.OWN_OFFER);
        if (k.due <= c.day()) return Result.no(Refusal.NOT_FOUND);
        return take(c, k, Side.PLAYER, player, name, account);
    }

    private Result take(Finance.Ctx c, Contract k, Side kind, String seller, String name, String account) {
        ensure(c);
        // Mestský kupec skladá zálohu až pri podpise; zoznam dopytov mu neviaže peniaze.
        boolean npcBuyer = k.buyerKind != Side.PLAYER;
        if (c.ledger().balance(account) < k.deposit) return Result.no(Refusal.FUNDS);
        if (npcBuyer && c.ledger().balance(k.buyerAccount) < k.deposit) return Result.no(Refusal.OTHER_FUNDS);
        List<Leg> legs = new ArrayList<>();
        legs.add(new Leg(account, ESCROW, k.deposit));
        if (npcBuyer) legs.add(new Leg(k.buyerAccount, ESCROW, k.deposit));
        if (!c.ledger().post(TxType.FORWARD, legs, "sign " + k.id, null, c.day(), c.time()).ok()) return Result.no(Refusal.FUNDS);
        k.sellerKind = kind;
        k.seller = seller;
        k.sellerName = name;
        k.sellerAccount = account;
        k.status = Status.SIGNED;
        return Result.ok(k.deposit);
    }

    public Result withdraw(Finance.Ctx c, long id, String player) {
        Contract k = get(id);
        if (k == null || k.status != Status.OPEN || k.buyerKind != Side.PLAYER || !k.buyer.equals(player)) return Result.no(Refusal.NOT_FOUND);
        if (!c.pay(TxType.FORWARD, ESCROW, k.buyerAccount, k.deposit, "withdraw " + k.id)) return Result.no(Refusal.FUNDS);
        close(k, Status.WITHDRAWN, c.day());
        return Result.ok(k.deposit);
    }

    /** Hráč dodá skôr, ako musí (tovar zo skladu trhoviska). */
    public Result deliver(Finance.Ctx c, long id, String player) {
        Contract k = get(id);
        if (k == null || k.status != Status.SIGNED || k.sellerKind != Side.PLAYER || !k.seller.equals(player)) return Result.no(Refusal.NOT_FOUND);
        if (!hasGoods(c, k)) return Result.no(Refusal.NO_GOODS);
        if (c.ledger().balance(k.buyerAccount) < k.total() - k.deposit) return Result.no(Refusal.OTHER_FUNDS);
        exchange(c, k);
        return Result.ok(k.total());
    }

    // ---------------------------------------------------------------- vyrovnanie

    private static boolean hasGoods(Finance.Ctx c, Contract k) {
        CityMarket m = c.economy().market();
        return k.sellerKind == Side.PLAYER ? m.warehouseOf(k.seller, k.good) >= k.units : m.stockOf(k.good) >= k.units;
    }

    /** Tovar kupcovi, cena predajcovi, jeho záloha späť; všetko jednou transakciou. */
    private void exchange(Finance.Ctx c, Contract k) {
        List<Leg> legs = new ArrayList<>();
        long rest = k.total() - k.deposit;
        if (rest > 0) legs.add(new Leg(k.buyerAccount, k.sellerAccount, rest));
        legs.add(new Leg(ESCROW, k.sellerAccount, 2 * k.deposit));
        if (!c.ledger().post(TxType.FORWARD, legs, "deliver " + k.id, null, c.day(), c.time()).ok()) return;
        CityMarket m = c.economy().market();
        if (k.sellerKind == Side.PLAYER) m.takeFromWarehouse(k.seller, k.good, k.units);
        else m.moveCityStock(k.good, -k.units);
        switch (k.buyerKind) {
            case PLAYER -> m.addToWarehouse(k.buyer, k.good, k.units);
            case CITY -> m.moveCityStock(k.good, k.units);
            // Firma tovar spracuje.
            case FIRM -> {
                NpcFirm f = c.npc().firm(k.buyer);
                if (f != null) f.charge(k.total());
            }
        }
        close(k, Status.DONE, c.day());
    }

    private static void close(Contract k, Status s, long day) {
        k.status = s;
        k.closed = day;
    }

    /** Zmluvy, ktoré sa dnes skončili (správa hráčovi). */
    public List<Contract> closedOn(long day, String player) { return contracts.stream().filter(k -> k.closed == day && k.has(player)).toList(); }

    void onNewDay(Finance.Ctx c, CommerceRules r) {
        ensure(c);
        for (Contract k : contracts) {
            if (k.status == Status.OPEN && k.due - 1 <= c.day()) {
                if (k.buyerKind != Side.PLAYER || c.pay(TxType.FORWARD, ESCROW, k.buyerAccount, k.deposit, "expired " + k.id)) close(k, Status.WITHDRAWN, c.day());
            } else if (k.status == Status.SIGNED && k.due <= c.day()) {
                if (!hasGoods(c, k)) {
                    if (c.pay(TxType.FORWARD, ESCROW, k.buyerAccount, 2 * k.deposit, "not delivered " + k.id)) close(k, Status.SELLER_FAILED, c.day());
                } else if (c.ledger().balance(k.buyerAccount) < k.total() - k.deposit) {
                    if (c.pay(TxType.FORWARD, ESCROW, k.sellerAccount, 2 * k.deposit, "not paid " + k.id)) close(k, Status.BUYER_FAILED, c.day());
                } else {
                    exchange(c, k);
                }
            } else if (k.status == Status.OPEN && k.buyerKind == Side.PLAYER && k.posted < c.day()) {
                cityMaySign(c, k);
            }
        }
        contracts.removeIf(k -> k.closed >= 0 && k.closed < c.day() - 14 || k.status == Status.WITHDRAWN && k.closed < c.day());
        npcOffers(c, r);
    }

    /** Mesto dodá hráčovi, keď mu za istotu ponúkne viac ako dnešnú predajnú cenu a mesto má dosť tovaru. */
    private void cityMaySign(Finance.Ctx c, Contract k) {
        CityMarket m = c.economy().market();
        long ask = m.ask(k.good, c.marketRules());
        MarketGood g = c.marketRules().good(k.good);
        if (ask == 0 || g == null || k.price * 100 < ask || m.stockOf(k.good) < k.units + g.targetStock() / 4 || c.random().nextInt(100) >= 60) return;
        take(c, k, Side.CITY, "", "", CityMarket.TREASURY);
    }

    private void npcOffers(Finance.Ctx c, CommerceRules r) {
        long open = contracts.stream().filter(k -> k.status == Status.OPEN && k.buyerKind != Side.PLAYER).count();
        if (open >= NPC_OFFERS || c.marketRules().goods().isEmpty() || c.random().nextInt(100) >= 55) return;
        List<MarketGood> goods = c.marketRules().goods();
        MarketGood g = goods.get(c.random().nextInt(goods.size()));
        if (contracts.stream().anyMatch(k -> k.status == Status.OPEN && k.good.equals(g.id()))) return;
        Sector sector = switch (g.category()) {
            case FOOD -> Sector.FOOD;
            case BUILDING -> Sector.HOUSING;
            case CRAFT -> Sector.CRAFTS;
        };
        List<NpcFirm> firms = c.npc().activeFirms().stream().filter(f -> f.sector() == sector).toList();
        boolean city = firms.isEmpty() || c.random().nextInt(3) == 0;
        NpcFirm firm = city ? null : firms.get(c.random().nextInt(firms.size()));
        // Kupec si neistotu cení rôzne, preto je cena raz pod dnešnou cenou a raz nad ňou.
        long mid = c.economy().market().mid(g.id(), c.marketRules());
        long price = Math.max(1, Math.round(mid / 100.0 * (0.85 + c.random().nextDouble() * 0.5)));
        long units = Math.max(8, g.targetStock() * (15 + c.random().nextInt(50)) / 100 / 8 * 8);
        String account = city ? CityMarket.TREASURY : firm.accountId();
        // Firma si objedná najviac za štvrtinu svojich peňazí.
        units = Math.min(units, c.ledger().balance(account) / 4 / price / 8 * 8);
        if (units < 8) return;
        contracts.add(offer(r, city ? Side.CITY : Side.FIRM, city ? "" : firm.id(), city ? "" : firm.nameKey() + "|" + firm.nameArg(), account, g.id(), units, price, c.day(), 4 + c.random().nextInt(8)));
    }

    /** Peniaze v úschove, ktoré patria otvoreným a podpísaným zmluvám. */
    public long escrowOwed() {
        long sum = 0;
        for (Contract k : contracts) {
            if (k.status == Status.SIGNED) sum += 2 * k.deposit;
            else if (k.status == Status.OPEN && k.buyerKind == Side.PLAYER) sum += k.deposit;
        }
        return sum;
    }

}
