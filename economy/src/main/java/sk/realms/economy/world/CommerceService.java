package sk.realms.economy.world;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.commerce.Commerce.Refusal;
import sk.realms.economy.commerce.Commerce.Result;
import sk.realms.economy.commerce.CommerceRules;
import sk.realms.economy.commerce.CommerceState;
import sk.realms.economy.commerce.DealBook;
import sk.realms.economy.commerce.ForwardBook;
import sk.realms.economy.commerce.MarketEvents;
import sk.realms.economy.commerce.PlaceBook;
import sk.realms.economy.commerce.ShopBook;
import sk.realms.economy.commerce.ShopProduct;
import sk.realms.economy.config.CommerceConfig;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.config.NpcConfig;
import sk.realms.economy.content.CommerceBlockEntity;
import sk.realms.economy.content.CommercePanel;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.EventVisibility;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.finance.FinanceState;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.menu.CommerceMenu;
import sk.realms.economy.net.CommerceRequest;
import sk.realms.economy.net.CommerceSnapshot;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.NpcFirm;

/** Predajne, trhoviská, dodávka vopred a zmluvný stôl na serveri: denná dávka, akcie hráča s overením a prehľady. */
public final class CommerceService {
    private static final Gson GSON = new Gson();

    private CommerceService() {
    }

    public static CommerceState state(MinecraftServer server) { return CommerceSavedData.get(server).state(); }

    public static long lastDay(MinecraftServer server) { return state(server).lastDay; }

    static void dirty(MinecraftServer server) {
        CommerceSavedData.get(server).setDirty();
        FinanceService.dirty(server);
    }

    /** Miesto bloku v uloženom stave: {@code dimenzia|x|y|z}. */
    public static String key(Level level, BlockPos p) { return level.dimension().identifier() + "|" + p.getX() + "|" + p.getY() + "|" + p.getZ(); }

    public static BlockPos posOf(String key) { return FinanceWorld.unpack(key); }

    public static @Nullable Level levelAt(MinecraftServer server, String key) { return FinanceWorld.levelOf(server, key); }

    /** Tovar z rúk a založenie prevádzky len pri bloku; ostatné sa dá aj zo zápisníka. */
    private static final java.util.Set<Integer> AT_BLOCK = java.util.Set.of(CommerceRequest.OPEN_SHOP, CommerceRequest.OPEN_PLACE, CommerceRequest.BUY, CommerceRequest.PUT, CommerceRequest.TAKE);

    // ---------------------------------------------------------------- denná dávka

    /** Pred trhom a NPC ekonomikou: udalosti, predajne a trhoviská (len odkazy, nič sa nepočíta). */
    /** Pult v budove podniku začne patriť jej firme, len čo stavba stojí. */
    static void openShop(ServerLevel level, String company, BlockPos counter) {
        state(level.getServer()).shops.open(FinanceService.ctx(level.getServer()), company, key(level, counter));
        CommerceSavedData.get(level.getServer()).setDirty();
    }

    static void wire(MinecraftServer server) {
        state(server).wire(() -> FinanceService.ctx(server), CommerceConfig.rules(), EconomyService.state(server), NpcService.city(server));
    }

    /** Po dennom prepočte trhu a pred fondmi: cena očistená o vplyv jedného hráča. */
    static void beforeFunds(MinecraftServer server, long day) {
        CommerceState s = state(server);
        if (s.fair.lastDay >= day) return;
        EconomyState economy = EconomyService.state(server);
        s.fair.onNewDay(economy.market(), EconomyConfig.marketRules(), CommerceConfig.rules().influenceBps(), day, (who, n) -> {
            String account = Ledger.playerAccountId(UUID.fromString(who));
            if (economy.ledger().hasAccount(account)) {
                economy.events().record(day, "fund_manipulation", EventVisibility.PUBLIC, account, n, Map.of("name", economy.ledger().account(account).name()));
            }
        });
        CommerceSavedData.get(server).setDirty();
    }

    static void tick(MinecraftServer server, long day) {
        CommerceState s = state(server);
        if (!NpcConfig.enabled() || s.lastDay >= day || FinanceService.lastDay(server) < day) return;
        s.onNewDay(FinanceService.ctx(server, day), CommerceConfig.rules());
        dirty(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            for (ForwardBook.Contract k : s.forwards.closedOn(day, p.getUUID().toString())) p.sendSystemMessage(closed(k, p.getUUID().toString()));
            if (p.containerMenu instanceof CommerceMenu menu) menu.refreshIfNewDay(p);
        }
    }

    private static Component closed(ForwardBook.Contract k, String player) {
        boolean buyer = k.buyerKind == ForwardBook.Side.PLAYER && k.buyer.equals(player);
        String key = switch (k.status) {
            case DONE -> buyer ? "bought" : "sold";
            case SELLER_FAILED -> buyer ? "got_deposit" : "lost_deposit";
            case BUYER_FAILED -> buyer ? "lost_deposit" : "got_deposit";
            default -> "expired";
        };
        return Component.translatable("realms_economy.commerce.forward." + key, new net.minecraft.world.item.ItemStack(MarketService.item(k.good)).getHoverName(),
                k.units, CompanyService.money(k.status == ForwardBook.Status.DONE ? k.total() : k.deposit));
    }

    // ---------------------------------------------------------------- bloky

    public static void touchStall(ServerLevel level, BlockPos pos, String owner, String name) {
        CommerceState s = state(level.getServer());
        if (!s.places.places.isEmpty()) s.places.touch(key(level, pos), owner, name, CommerceConfig.rules().placeRadius(), EconomyService.day(level.getServer()));
    }

    /** Udalosť, ktorú dnes na trhu vidno (najnovšia prebiehajúca), inak prázdne. */
    public static String eventToday(MinecraftServer server) {
        CommerceState s = state(server);
        String out = "";
        for (MarketEvents.Event e : s.events.events) if (e.on(Math.max(s.lastDay, EconomyService.day(server)))) out = e.kind().key();
        return out;
    }

    public static void removeStall(ServerLevel level, BlockPos pos) { state(level.getServer()).places.removeStall(key(level, pos)); }

    /** Trhovisko, ku ktorému stánok patrí; {@code null} = mestské. */
    public static PlaceBook.@Nullable Place placeOfStall(MinecraftServer server, String where) {
        for (PlaceBook.Place p : state(server).places.places.values()) if (p.stalls.containsKey(where)) return p;
        return null;
    }

    /** Pult, brána alebo stôl zmizli zo sveta. Tovar predajne ostáva firme. */
    public static void removed(ServerLevel level, BlockPos origin) {
        CommerceState s = state(level.getServer());
        String where = key(level, origin);
        s.shops.closePlace(where);
        s.places.close(where);
        s.deals.tables.remove(where);
        CommerceSavedData.get(level.getServer()).setDirty();
    }

    /** Čo je na bloku vidno (JSON). {@code crowd}: koľko ľudí každej triedy včera prišlo a koľko kúpilo. */
    public static final class Sign {
        public String name = "";
        public String note = "";
        /** Cena prvého tovaru na pulte, píše sa na tabuľku. */
        public long price;
        public List<String> items = new ArrayList<>();
        public int[] crowd = new int[3];
        public int[] bought = new int[3];

        public static Sign parse(String json) {
            Sign s = json.isEmpty() ? null : GSON.fromJson(json, Sign.class);
            return s == null ? new Sign() : s;
        }
    }

    public static void refresh(ServerLevel level, CommerceBlockEntity be) {
        MinecraftServer server = level.getServer();
        CommerceState s = state(server);
        String where = key(level, be.origin());
        Sign sign = new Sign();
        switch (be.getBlockState().getBlock()) {
            case CommercePanel.Counter c -> {
                ShopBook.Shop shop = s.shops.at(where);
                if (shop != null) {
                    sign.name = name(server, shop.company);
                    for (ShopBook.Line l : shop.lines) if (l.stock > 0 && sign.items.size() < 4) sign.items.add(l.item);
                    for (ShopBook.Line l : shop.lines) if (l.stock > 0 && sign.price == 0) sign.price = l.price;
                    sign.crowd = shop.visitors.clone();
                    sign.bought = shop.bought.clone();
                }
            }
            case CommercePanel.Gate g -> {
                PlaceBook.Place p = s.places.at(where);
                if (p != null) sign.name = name(server, p.company);
            }
            case CommercePanel.DealTable d -> {
                DealBook.Table t = s.deals.tables.get(where);
                if (t != null) {
                    sign.name = t.seats[0].name;
                    sign.note = t.seats[1].name;
                }
            }
            default -> {
            }
        }
        be.setText(GSON.toJson(sign));
    }

    private static String name(MinecraftServer server, String company) {
        return EconomyService.state(server).companies().company(company).map(Company::name).orElse("");
    }

    // ---------------------------------------------------------------- otvorenie a spoločný stôl

    public static void opened(ServerPlayer p, CommerceMenu menu) {
        if (menu.kind() != CommerceMenu.Kind.DEAL) return;
        MinecraftServer server = p.level().getServer();
        state(server).deals.sit(menu.where(), p.getUUID().toString(), p.getGameProfile().name(), EconomyService.account(p).id(), EconomyService.day(server));
        refreshOthers(p, menu.where());
    }

    /** Kto nič neponúka a odíde, uvoľní miesto; ponuka na stole inak počká. */
    public static void closed(ServerPlayer p, String where) {
        DealBook deals = state(p.level().getServer()).deals;
        DealBook.Table t = deals.tables.get(where);
        int at = t == null ? -1 : t.seatOf(p.getUUID().toString());
        if (at < 0 || !t.seats[at].empty()) return;
        deals.leave(where, p.getUUID().toString());
        if (!t.seats[0].taken() && !t.seats[1].taken()) deals.tables.remove(where);
        refreshOthers(p, where);
    }

    /** Všetci pri tom istom bloku vidia zmenu hneď. */
    public static void refreshOthers(ServerPlayer from, String where) {
        for (ServerPlayer p : from.level().getServer().getPlayerList().getPlayers()) {
            if (p != from && p.containerMenu instanceof CommerceMenu m && m.where().equals(where)) m.refresh(p);
        }
    }

    // ---------------------------------------------------------------- akcie hráča

    public static EconomyService.Outcome handle(ServerPlayer p, CommerceMenu menu, CommerceRequest r) {
        if (menu.away() && AT_BLOCK.contains(r.action())) return HubService.AT_BLOCK;
        MinecraftServer server = p.level().getServer();
        wire(server);
        EconomyService.Outcome out = switch (menu.kind()) {
            case SHOP -> r.action() <= CommerceRequest.BUY ? shop(p, menu, r) : null;
            case MARKETPLACE -> r.action() >= CommerceRequest.OPEN_PLACE && r.action() <= CommerceRequest.INVITE ? place(p, menu, r) : null;
            case FORWARD -> r.action() >= CommerceRequest.POST && r.action() <= CommerceRequest.DELIVER ? forward(p, r) : null;
            case DEAL -> r.action() >= CommerceRequest.MONEY ? deal(p, menu, r) : null;
        };
        dirty(server);
        return out;
    }

    private static EconomyService.Outcome done(Result r, String key, int units) {
        return r.ok() ? new EconomyService.Outcome(true, "realms_economy.commerce.msg." + key, r.amount(), units) : new EconomyService.Outcome(false, r.refusal().translationKey(), 0, 0);
    }

    private static EconomyService.Outcome no(Refusal r) { return done(Result.no(r), "", 0); }

    private static EconomyService.Outcome shop(ServerPlayer p, CommerceMenu menu, CommerceRequest r) {
        MinecraftServer server = p.level().getServer();
        ShopBook book = state(server).shops;
        CommerceRules rules = CommerceConfig.rules();
        Ctx c = FinanceService.ctx(server);
        if (r.action() == CommerceRequest.OPEN_SHOP) {
            return CompanyService.owned(p, r.id()).isEmpty() ? no(Refusal.NOT_OWNER) : done(book.open(c, r.id(), menu.where()), "shop_opened", 0);
        }
        ShopBook.Shop s = book.at(menu.where());
        if (s == null) return no(Refusal.NOT_FOUND);
        Item item = MarketService.item(r.id());
        int n = (int) Math.min(ShopBook.MAX_STOCK, r.amount());
        if (r.action() == CommerceRequest.BUY) {
            if (MarketService.space(p, item) < n) return no(Refusal.NO_SPACE);
            Result res = book.buy(c, s, EconomyService.account(p).id(), r.id(), n);
            if (res.ok()) MarketService.give(p, item, n);
            return done(res, "bought", n);
        }
        if (CompanyService.owned(p, s.company).isEmpty()) return no(Refusal.NOT_OWNER);
        return switch (r.action()) {
            case CommerceRequest.PRICE -> done(book.price(s, r.id(), r.amount()), "price", 0);
            case CommerceRequest.PUT -> {
                if (n <= 0) yield no(Refusal.AMOUNT);
                if (MarketService.countInInventory(p, item) < n) yield no(Refusal.NO_GOODS);
                Result res = book.put(c, rules, s, r.id(), n);
                if (res.ok()) MarketService.removeFromInventory(p, item, n);
                yield done(res, "put", n);
            }
            case CommerceRequest.TAKE -> {
                int out = book.take(s, r.id(), (int) Math.min(n, MarketService.space(p, item)));
                if (out > 0) MarketService.give(p, item, out);
                yield out > 0 ? done(Result.ok(0), "taken", out) : no(Refusal.NO_SPACE);
            }
            case CommerceRequest.REFILL -> done(book.refill(c, s, r.id(), r.amount()), r.amount() > 0 ? "refill" : "refill_off", n);
            case CommerceRequest.REMOVE_LINE -> done(book.remove(s, r.id()), "saved", 0);
            case CommerceRequest.MATERIALS -> done(book.materials(rules, s, r.a()), "saved", 0);
            case CommerceRequest.ADVERT -> done(book.advert(rules, s, r.a()), "saved", 0);
            case CommerceRequest.UPGRADE -> done(book.upgrade(c, rules, s), "upgraded", 0);
            default -> null;
        };
    }

    private static EconomyService.Outcome place(ServerPlayer p, CommerceMenu menu, CommerceRequest r) {
        MinecraftServer server = p.level().getServer();
        PlaceBook book = state(server).places;
        if (r.action() == CommerceRequest.OPEN_PLACE) {
            return CompanyService.owned(p, r.id()).isEmpty() ? no(Refusal.NOT_OWNER) : done(book.open(FinanceService.ctx(server), r.id(), menu.where()), "place_opened", 0);
        }
        PlaceBook.Place x = book.at(menu.where());
        if (x == null) return no(Refusal.NOT_FOUND);
        if (CompanyService.owned(p, x.company).isEmpty()) return no(Refusal.NOT_OWNER);
        return switch (r.action()) {
            case CommerceRequest.FEE -> done(book.fee(x, r.amount()), "saved", 0);
            case CommerceRequest.RENT -> done(book.rent(x, r.amount()), "saved", 0);
            case CommerceRequest.STORAGE -> done(book.storage(x, r.amount()), "saved", 0);
            case CommerceRequest.ACCESS -> {
                x.open = r.a() == 1;
                yield done(Result.ok(0), "saved", 0);
            }
            case CommerceRequest.INVITE -> done(book.invite(x, r.id()), "saved", 0);
            default -> null;
        };
    }

    private static EconomyService.Outcome forward(ServerPlayer p, CommerceRequest r) {
        MinecraftServer server = p.level().getServer();
        ForwardBook book = state(server).forwards;
        Ctx c = FinanceService.ctx(server);
        String owner = p.getUUID().toString(), name = p.getGameProfile().name(), account = EconomyService.account(p).id();
        return switch (r.action()) {
            case CommerceRequest.POST -> done(book.post(c, CommerceConfig.rules(), owner, name, account, r.id(), r.b(), r.amount(), r.a()), "posted", 0);
            case CommerceRequest.SIGN -> done(book.sign(c, r.amount(), owner, name, account), "signed", 0);
            case CommerceRequest.WITHDRAW -> done(book.withdraw(c, r.amount(), owner), "withdrawn", 0);
            case CommerceRequest.DELIVER -> done(book.deliver(c, r.amount(), owner), "delivered", 0);
            default -> null;
        };
    }

    private static EconomyService.Outcome deal(ServerPlayer p, CommerceMenu menu, CommerceRequest r) {
        MinecraftServer server = p.level().getServer();
        DealBook book = state(server).deals;
        FinanceState f = FinanceService.state(server);
        Ctx c = FinanceService.ctx(server);
        String owner = p.getUUID().toString(), where = menu.where();
        return switch (r.action()) {
            case CommerceRequest.MONEY -> done(book.money(c, where, owner, r.amount()), "offer", 0);
            case CommerceRequest.GOOD -> done(book.good(c, where, owner, r.id(), r.amount()), "offer", 0);
            case CommerceRequest.SHARES -> done(book.shares(c, where, owner, r.id(), r.amount()), "offer", 0);
            case CommerceRequest.FIRM -> done(book.firm(c, f, where, owner, r.id(), r.a() == 1), "offer", 0);
            case CommerceRequest.SEAL -> {
                Result res = book.seal(c, f, where, owner);
                yield done(res, res.amount() == 1 ? "swapped" : "sealed", 0);
            }
            case CommerceRequest.UNSEAL -> done(book.unseal(c, where, owner), "unsealed", 0);
            case CommerceRequest.LEAVE -> done(book.leave(where, owner), "left", 0);
            default -> null;
        };
    }

    // ---------------------------------------------------------------- prehľady

    public static CommerceSnapshot.View view(ServerPlayer p, CommerceMenu menu, EconomyService.@Nullable Outcome outcome) {
        MinecraftServer server = p.level().getServer();
        Ctx c = FinanceService.ctx(server);
        CommerceSnapshot.View v = new CommerceSnapshot.View();
        v.day = c.day();
        v.balance = c.ledger().balance(EconomyService.account(p).id());
        switch (menu.kind()) {
            case SHOP -> shop(v, c, p, menu.where());
            case MARKETPLACE -> place(v, c, p, menu.where());
            case FORWARD -> forward(v, c, p);
            case DEAL -> deal(v, c, p, menu.where());
        }
        if (outcome != null) {
            v.message = outcome.messageKey();
            v.messageAmount = outcome.amount();
            v.messageUnits = outcome.units();
            v.messageOk = outcome.ok();
        }
        return v;
    }

    private static CommerceSnapshot.Firm firm(Ctx c, Company co) { return new CommerceSnapshot.Firm(co.id(), co.name(), c.ledger().balance(co.accountId())); }

    private static List<Double> list(double[] v) { return Arrays.stream(v).boxed().toList(); }

    private static void shop(CommerceSnapshot.View v, Ctx c, ServerPlayer p, String where) {
        CommerceState st = state(p.level().getServer());
        CommerceRules rules = CommerceConfig.rules();
        ShopBook.Shop s = st.shops.at(where);
        if (s == null) {
            for (Company co : CompanyService.companiesOf(p)) if (co.active() && !ShopBook.sectors(co.type()).isEmpty()) v.firms.add(firm(c, co));
            return;
        }
        Company co = c.companies().company(s.company).orElse(null);
        if (co == null) return;
        v.name = co.name();
        v.mine = CompanyService.owned(p, s.company).isPresent();
        for (ShopBook.Line l : s.lines) {
            // Cudzí vidí len ponuku; dokupovanie a predaj patria majiteľovi.
            v.lines.add(new CommerceSnapshot.Line(l.item, l.price, l.stock, v.mine ? l.refill : 0, v.mine ? l.sold : 0, l.usual, v.mine ? l.missed : 0, c.marketRules().good(l.item) != null));
        }
        if (!v.mine) return;
        List<Integer> pct = new ArrayList<>();
        int visitors = 0, bought = 0;
        for (HouseholdClass k : HouseholdClass.values()) {
            pct.add(ShopBook.boughtPct(s, k));
            visitors += s.visitors[k.ordinal()];
            bought += s.bought[k.ordinal()];
        }
        v.books = new CommerceSnapshot.Books(s.lastDay, s.revenue, s.materialsCost, s.refillCost, s.wages, s.running, s.profit(), s.soldItems, visitors, Math.max(0, visitors - bought),
                s.leftPrice, s.leftStock, pct, list(ShopBook.traits(c.npcRules(), rules, c.companies(), s).values()),
                list(ShopBook.others(c.npc().activeFirms(), ShopBook.sectors(co.type()), st.port(() -> c, rules))), (int) Math.round(s.nameChange * 10_000),
                List.copyOf(s.profits), s.materials, s.equipment, s.advert, ShopBook.workers(c.companies(), s.company), ShopBook.serves(rules, c.npcRules(), c.companies(), s), s.places.size(),
                c.ledger().balance(co.accountId()), s.equipment < rules.equipmentCost().size() ? rules.equipmentCost().get(s.equipment) : 0);
        for (ShopProduct x : rules.products()) {
            if (!ShopBook.sells(co.type(), x)) continue;
            long n = MarketService.countInInventory(p, MarketService.item(x.item()));
            // Aj to, čo hráč pri sebe nemá: Sklad tak ukáže všetko, čo táto firma smie predávať.
            v.inventory.add(new CommerceSnapshot.Goods(x.item(), (int) n));
        }
        v.inventory.sort(java.util.Comparator.comparing((CommerceSnapshot.Goods x) -> x.count() == 0));
        v.equipmentCost.addAll(rules.equipmentCost());
        v.materialsBps.addAll(rules.materialsBps());
        v.advertCost.addAll(rules.advertCost());
    }

    /** Meno NPC firmy pre klienta: {@code kľúč prekladu|zakladateľ}. */
    private static String npcName(@Nullable NpcFirm f) { return f == null ? "" : f.nameKey() + "|" + f.nameArg(); }

    private static void place(CommerceSnapshot.View v, Ctx c, ServerPlayer p, String where) {
        CommerceRules rules = CommerceConfig.rules();
        v.radius = rules.placeRadius();
        v.cityFeeBps = c.marketRules().feeBps();
        PlaceBook.Place x = state(p.level().getServer()).places.at(where);
        if (x == null) {
            PlaceBook book = state(p.level().getServer()).places;
            for (Company co : CompanyService.companiesOf(p)) {
                if (co.active() && co.type() == CompanyType.MARKETPLACE && !book.places.containsKey(co.id())) v.firms.add(firm(c, co));
            }
            return;
        }
        v.name = name(p.level().getServer(), x.company);
        v.mine = CompanyService.owned(p, x.company).isPresent();
        v.feeBps = x.feeBps;
        v.rent = x.rent;
        v.storage = x.storage;
        v.open = x.open;
        String owner = p.getUUID().toString();
        String landlord = c.companies().company(x.company).map(Company::owner).orElse("");
        for (PlaceBook.Stall s : x.stalls.values()) {
            List<String> goods = new ArrayList<>();
            if (!s.owner.equals(landlord)) {
                for (CityMarket.Order o : c.economy().market().ordersOf(s.owner)) {
                    if (o.side() == CityMarket.Side.SELL && !goods.contains(o.good()) && goods.size() < 2) goods.add(o.good());
                }
            }
            v.stalls.add(new CommerceSnapshot.Stall(s.ownerName, s.owner.equals(owner), npcName(c.npc().firm(s.tenant)), v.mine ? s.week : 0, v.mine ? s.lastWeek : 0, v.mine ? s.owes : 0, goods));
        }
        if (!v.mine) return;
        v.firms.add(firm(c, c.companies().company(x.company).orElseThrow()));
        v.invited.addAll(x.invited);
        for (long n : x.week) v.week.add(n);
        for (long n : x.lastWeek) v.lastWeek.add(n);
    }

    private static void goods(CommerceSnapshot.View v, Ctx c, String owner) {
        CityMarket m = c.economy().market();
        for (MarketGood g : c.marketRules().goods()) {
            v.goods.add(new CommerceSnapshot.Good(g.id(), Math.max(1, Math.round(m.mid(g.id(), c.marketRules()) / 100.0)), m.warehouseOf(owner, g.id())));
        }
    }

    private static void forward(CommerceSnapshot.View v, Ctx c, ServerPlayer p) {
        String owner = p.getUUID().toString();
        goods(v, c, owner);
        v.depositBps = CommerceConfig.rules().forwardBps();
        for (ForwardBook.Contract k : state(p.level().getServer()).forwards.contracts) {
            boolean buy = k.buyerKind == ForwardBook.Side.PLAYER && k.buyer.equals(owner), sell = k.sellerKind == ForwardBook.Side.PLAYER && k.seller.equals(owner);
            if (k.status != ForwardBook.Status.OPEN && !buy && !sell) continue;
            v.forwards.add(new CommerceSnapshot.Forward(k.id, k.buyerKind.ordinal(), k.buyerName, k.sellerKind.ordinal(), k.sellerName, k.good, k.units, k.price, k.deposit, k.due,
                    k.status.ordinal(), buy ? 1 : sell ? 2 : 0));
        }
    }

    private static CommerceSnapshot.Seat seat(Ctx c, DealBook.Seat s) {
        List<CommerceSnapshot.Item> items = new ArrayList<>();
        s.goods.forEach((good, n) -> items.add(new CommerceSnapshot.Item(0, good, "", n)));
        s.shares.forEach((id, n) -> items.add(new CommerceSnapshot.Item(1, id, c.invest().listings.containsKey(id) ? c.invest().listings.get(id).name : "", n)));
        for (String id : s.firms) items.add(new CommerceSnapshot.Item(2, id, c.companies().company(id).map(Company::name).orElse(""), 1));
        return new CommerceSnapshot.Seat(s.name, s.money, items, s.sealed);
    }

    private static void deal(CommerceSnapshot.View v, Ctx c, ServerPlayer p, String where) {
        MinecraftServer server = p.level().getServer();
        String owner = p.getUUID().toString(), account = EconomyService.account(p).id();
        FinanceState f = FinanceService.state(server);
        DealBook.Table t = state(server).deals.table(where);
        v.seat = t.seatOf(owner);
        v.done = t.done;
        for (DealBook.Seat s : t.seats) {
            v.seats.add(seat(c, s));
            for (String id : s.firms) {
                List<Long> profits = c.companies().profits(id);
                v.facts.add(new CommerceSnapshot.FirmFacts(id, c.ledger().balance(Company.accountId(id)), f.credit.debt(Company.accountId(id)),
                        profits.isEmpty() ? 0 : profits.getLast(), ShopBook.workers(c.companies(), id)));
            }
        }
        if (v.seat < 0) return;
        c.economy().market().warehouseOf(owner).forEach((good, n) -> {
            if (n > 0) v.mineItems.add(new CommerceSnapshot.Item(0, good, "", n));
        });
        for (Listing l : c.invest().listings.values()) {
            long n = c.invest().shares(c.investCtx(), l, account);
            if (n > 0) v.mineItems.add(new CommerceSnapshot.Item(1, l.id, l.name, n));
        }
        for (Company co : CompanyService.companiesOf(p)) {
            if (DealBook.saleable(c, f, co.id(), owner) == Refusal.NONE) v.mineItems.add(new CommerceSnapshot.Item(2, co.id(), co.name(), 1));
        }
    }
}
