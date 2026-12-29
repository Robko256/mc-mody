package sk.realms.economy.world;

import com.google.gson.Gson;
import java.util.ArrayList;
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
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.commerce.Commerce.Refusal;
import sk.realms.economy.commerce.Commerce.Result;
import sk.realms.economy.commerce.CommerceRules;
import sk.realms.economy.commerce.CommerceState;
import sk.realms.economy.commerce.DirectorBook;
import sk.realms.economy.commerce.DealBook;
import sk.realms.economy.commerce.Evening;
import sk.realms.economy.commerce.ForwardBook;
import sk.realms.economy.commerce.MarketEvents;
import sk.realms.economy.commerce.PlaceBook;
import sk.realms.economy.commerce.ShopBook;
import sk.realms.economy.commerce.ShopLive;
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
import sk.realms.economy.net.ShopVisits;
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
        managers(server, s, day);
        s.onNewDay(FinanceService.ctx(server, day), CommerceConfig.rules());
        dirty(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            for (ForwardBook.Contract k : s.forwards.closedOn(day, p.getUUID().toString())) p.sendSystemMessage(closed(k, p.getUUID().toString()));
            if (p.containerMenu instanceof CommerceMenu menu) menu.refreshIfNewDay(p);
        }
    }

    /** Starý svet: manažéri dcérskych firiem holdingu sa stanú riaditeľmi, ktorých ukazuje impérium. */
    private static void managers(MinecraftServer server, CommerceState s, long day) {
        for (var g : FinanceService.state(server).holding.groups.values()) g.daughters.forEach((id, d) -> {
            if (d.manager <= 0 || s.shops.shops.get(id) == null) return;
            if (s.directors.directors.get(id) == null) s.directors.hire(id, sk.realms.economy.people.Calendar.at(true, id.hashCode() & 0xFFFF), sk.realms.economy.commerce.DirectorBook.Goal.values()[0], day);
            d.manager = 0;
        });
    }

    // ---------------------------------------------------------------- predaj naživo a večer (docs/economy/60)

    /** Ako často prichádzajú zákazníci (tiky) a z akej diaľky ich hráč vidí. */
    private static final int LIVE_TICKS = 40, SEE = 48;

    static void live(MinecraftServer server, long day) {
        if (server.getTickCount() % LIVE_TICKS != 0) return;
        CommerceState s = state(server);
        if (!NpcConfig.enabled() || s.lastDay != day || s.shops.shops.isEmpty()) return;
        int tick = (int) Math.floorMod(EconomyService.time(server), EconomyService.TICKS_PER_DAY);
        boolean open = s.live.day != day || s.live.upTo < ShopLive.OPEN_TICKS;
        if (!open) return;
        Ctx c = FinanceService.ctx(server, day);
        List<ShopLive.Visit> visits = s.live.run(c, CommerceConfig.rules(), s.shops, day, tick, new java.util.Random());
        dirty(server);
        if (!visits.isEmpty()) show(server, s, visits);
        if (s.live.upTo >= ShopLive.OPEN_TICKS) for (ServerPlayer p : server.getPlayerList().getPlayers()) evening(p);
    }

    /** Každému pultu jeho ľudia; pri viacerých pultoch sa striedajú. */
    private static void show(MinecraftServer server, CommerceState s, List<ShopLive.Visit> visits) {
        Map<String, List<ShopVisits.Visit>> at = new java.util.LinkedHashMap<>();
        for (ShopLive.Visit v : visits) {
            ShopBook.Shop shop = s.shops.shops.get(v.company());
            if (shop == null || shop.places.isEmpty()) continue;
            String place = shop.places.stream().skip(server.getTickCount() / LIVE_TICKS % shop.places.size()).findFirst().orElseThrow();
            List<ShopVisits.Visit> list = at.computeIfAbsent(place, k -> new ArrayList<>());
            ShopBook.Line l = shop.line(v.item());
            if (list.size() < ShopVisits.MAX) list.add(new ShopVisits.Visit(v.who(), v.item(), v.price(), v.why().ordinal(), l == null ? 0 : l.usual));
        }
        at.forEach((place, list) -> {
            if (!(levelAt(server, place) instanceof ServerLevel level)) return;
            BlockPos pos = posOf(place);
            for (ServerPlayer p : level.players()) {
                if (p.blockPosition().closerThan(pos, SEE) && p.connection != null && p.connection.hasChannel(ShopVisits.TYPE)) PacketDistributor.sendToPlayer(p, new ShopVisits(pos, list));
            }
        });
    }

    private static final String LESSONS = "realms_lessons";

    /** Obchody zavreli: hráč dostane jednu kartu za všetky svoje podniky. Sama sa otvorí len tomu, kto stojí pri svojom podniku a nič nerobí. */
    private static void evening(ServerPlayer p) {
        Evening.Card card = card(p);
        if (card == null) return;
        p.sendSystemMessage(Component.translatable("realms_economy.evening.note", card.profit() < 0 ? Component.literal("−").append(CompanyService.money(-card.profit())) : Component.literal("+").append(CompanyService.money(card.profit()))));
        if (p.containerMenu != p.inventoryMenu || p.isSleeping() || p.tickCount - p.getLastHurtByMobTimestamp() < 200 && p.getLastHurtByMob() != null) return;
        CommerceState s = state(p.level().getServer());
        for (Evening.Day d : card.days()) {
            for (String place : s.shops.shops.get(d.company()).places) {
                if (levelAt(p.level().getServer(), place) == p.level() && p.blockPosition().closerThan(posOf(place), 24)) {
                    CommerceMenu.open(p, CommerceMenu.Kind.EVENING);
                    return;
                }
            }
        }
    }

    /** Dnešná karta hráča; počas dňa posledná uložená. */
    public static Evening.@Nullable Card card(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        CommerceState s = state(server);
        String id = p.getUUID().toString();
        Evening.Card had = s.evenings.get(id);
        long day = EconomyService.day(server);
        if (had != null && had.day() == day || s.live.day != day || s.live.upTo < ShopLive.OPEN_TICKS) return had;
        List<ShopBook.Shop> mine = new ArrayList<>();
        for (Company co : CompanyService.companiesOf(p)) if (s.shops.shops.containsKey(co.id())) mine.add(s.shops.shops.get(co.id()));
        java.util.Set<String> seen = new java.util.LinkedHashSet<>(List.of(GuideTrack.kept(p).getStringOr(LESSONS, "").split(",")));
        Evening.Card card = Evening.of(FinanceService.ctx(server), CommerceConfig.rules(), s.live, mine, seen);
        if (card == null) return had;
        // Keď hráč videl všetky lekcie, začnú sa opakovať.
        if (!seen.add(card.lesson().key())) seen.clear();
        GuideTrack.keep(p, t -> t.putString(LESSONS, String.join(",", seen)));
        s.evenings.put(id, card);
        CommerceSavedData.get(server).setDirty();
        return card;
    }

    /** Hráč si vybral pokus: hra ho zariadi a zajtra večer povie, čo spravil. */
    private static EconomyService.Outcome attempt(ServerPlayer p, int index) {
        MinecraftServer server = p.level().getServer();
        CommerceState s = state(server);
        Evening.Card card = s.evenings.get(p.getUUID().toString());
        if (card == null || index < 0 || index >= card.ideas().size()) return no(Refusal.NOT_FOUND);
        Evening.Idea i = card.ideas().get(index);
        ShopBook.Shop shop = s.shops.shops.get(i.company());
        if (shop == null || CompanyService.owned(p, i.company()).isEmpty()) return no(Refusal.NOT_OWNER);
        if (shop.triedDay == card.day()) return no(Refusal.ALREADY);
        EconomyService.Outcome out = switch (i.kind()) {
            case STAFF -> CompanyService.staff(p, i.company(), ShopBook.workers(EconomyService.state(server).companies(), i.company()) + 1, i.value());
            case TERMINAL -> terminal(p, shop);
            default -> done(Evening.act(FinanceService.ctx(server), CommerceConfig.rules(), s.shops, s.live, shop, i), "tried", 0);
        };
        if (!out.ok()) return out;
        shop.tried = i;
        shop.triedDay = card.day();
        shop.triedProfit = card.days().stream().filter(d -> d.company().equals(i.company())).mapToLong(Evening.Day::profit).findFirst().orElse(0);
        return new EconomyService.Outcome(true, "realms_economy.commerce.msg.tried", 0, 0);
    }

    // ---------------------------------------------------------------- impérium a riaditelia

    private static EconomyService.Outcome direct(ServerPlayer p, CommerceRequest r) {
        MinecraftServer server = p.level().getServer();
        if (CompanyService.owned(p, r.id()).filter(Company::active).isEmpty()) return no(Refusal.NOT_OWNER);
        DirectorBook book = state(server).directors;
        DirectorBook.Director d = book.of(r.id());
        if (r.a() == 0) {
            if (d == null) return no(Refusal.NOT_FOUND);
            book.directors.remove(r.id());
            return done(Result.ok(0), "director_gone", 0);
        }
        if (r.a() > DirectorBook.Goal.values().length) return no(Refusal.NOT_FOUND);
        DirectorBook.Goal goal = DirectorBook.Goal.values()[r.a() - 1];
        if (d != null) {
            d.goal = goal;
            return done(Result.ok(0), "director_goal", 0);
        }
        var rnd = server.overworld().getRandom();
        book.hire(r.id(), sk.realms.economy.people.Calendar.at(rnd.nextBoolean(), rnd.nextInt(10_000)), goal, EconomyService.day(server));
        return done(Result.ok(0), "director", 0);
    }

    private static EconomyService.Outcome grant(ServerPlayer p, String company) {
        MinecraftServer server = p.level().getServer();
        CommerceState s = state(server);
        DirectorBook.Director d = s.directors.of(company);
        if (d == null || CompanyService.owned(p, company).isEmpty()) return no(Refusal.NOT_OWNER);
        if (d.wish != DirectorBook.Wish.TERMINAL) return done(s.directors.grant(FinanceService.ctx(server), CommerceConfig.rules(), s, company, p.getUUID().toString()), "granted", 0);
        ShopBook.Shop shop = s.shops.shops.get(company);
        EconomyService.Outcome out = shop == null ? no(Refusal.NOT_FOUND) : terminal(p, shop);
        if (out.ok()) d.wish = DirectorBook.Wish.NONE;
        return out;
    }

    private static void empire(CommerceSnapshot.View v, Ctx c, ServerPlayer p) {
        CommerceState s = state(p.level().getServer());
        for (Company co : CompanyService.companiesOf(p)) {
            if (!co.active()) continue;
            DirectorBook.Director d = s.directors.of(co.id());
            ShopBook.Shop shop = s.shops.shops.get(co.id());
            long week = DirectorBook.week(c, s, co.id());
            String trouble = HubService.alert(co, shop, c.ledger().balance(co.accountId()));
            if (trouble == null && !ShopBook.sectors(co.type()).isEmpty() && (shop == null || shop.places.isEmpty())) trouble = "closed";
            if (trouble == null && co.type() == CompanyType.BANK && lowReserves(c, co)) trouble = "reserves";
            // Riaditeľ volá, až keď si s tým nevie rady; majiteľ vidí stratu hneď.
            if (trouble == null && (d == null ? week < 0 : d.losing >= 3)) trouble = "loss";
            v.empire.add(new CommerceSnapshot.Realm(co.id(), co.name(), co.type().name(), week, d == null ? "" : d.name, d == null ? -1 : d.goal.ordinal(),
                    trouble == null ? "" : trouble, d == null ? 0 : d.wish.ordinal(), d == null ? 0 : d.wishCost));
        }
        v.empire.sort(java.util.Comparator.comparingLong(x -> -x.week()));
    }

    private static boolean lowReserves(Ctx c, Company co) {
        for (sk.realms.economy.npc.NpcBank b : c.npc().banks()) {
            if (b.active() && co.id().equals(b.companyId())) return c.ledger().balance(b.accountId()) < c.npc().requiredReserves(c.ledger(), c.npcRules(), b.id());
        }
        return false;
    }

    // ---------------------------------------------------------------- otvorenie a vylepšenia podniku

    private static EconomyService.Outcome found(ServerPlayer p, CommerceMenu menu, CommerceRequest r) {
        CompanyType[] types = CompanyType.values();
        if (r.a() >= types.length) return no(Refusal.NOT_FOUND);
        CompanyType type = types[r.a()];
        MinecraftServer server = p.level().getServer();
        ShopBook book = state(server).shops;
        boolean counter = menu.kind() == CommerceMenu.Kind.SHOP && book.at(menu.where()) == null && !ShopBook.sectors(type).isEmpty();
        var res = CompanyService.open(p, r.id(), type, counter, menu.session + ":" + type + ":" + r.id());
        if (res == null) return new EconomyService.Outcome(false, "realms_economy.company.refusal.banned", 0, 0);
        if (!res.ok()) return new EconomyService.Outcome(false, res.refusal().translationKey(), 0, 0);
        if (counter) attach(server, res.company().id(), menu.where());
        return new EconomyService.Outcome(true, "realms_economy.commerce.msg." + (counter ? "founded" : "founded_kit"), 0, 0);
    }

    /** Pult začne patriť podniku; prvý pult dostane aj prvý tovar. */
    public static Result attach(MinecraftServer server, String company, String where) {
        CommerceState s = state(server);
        Ctx c = FinanceService.ctx(server);
        Result r = s.shops.open(c, company, where);
        if (r.ok()) {
            s.shops.stockUp(c, CommerceConfig.rules(), s.shops.shops.get(company), s.live);
            VenueSite.moveIn(server, c.companies().company(company).orElseThrow(), where);
        }
        return r;
    }

    /** Podnik skončil: vlastný tovar ide majiteľovi do batohu, zvyšok prepadne; pult aj trhovisko sú voľné pre ďalší podnik. */
    static void clearOut(ServerPlayer p, String company) {
        CommerceState s = state(p.level().getServer());
        ShopBook.Shop shop = s.shops.shops.get(company);
        if (shop != null) for (ShopBook.Line l : shop.lines) {
            if (sk.realms.economy.commerce.Wares.intangible(l.item)) continue;
            Item item = MarketService.item(l.item);
            int out = s.shops.take(shop, l.item, (int) Math.min(ShopBook.MAX_STOCK, MarketService.space(p, item)));
            if (out > 0) MarketService.give(p, item, out);
        }
        forget(p.level().getServer(), company);
    }

    private static void forget(MinecraftServer server, String company) {
        CommerceState s = state(server);
        s.shops.shops.remove(company);
        s.places.places.remove(company);
        s.directors.directors.remove(company);
        dirty(server);
    }

    /** Terminál sa kupuje v banke, kde má hráč účet, a podniku pribudne sám. */
    /** Terminál kúpený na prepážke banky: dostane ho prvý podnik hráča, ktorý ho ešte nemá. */
    static EconomyService.Outcome terminal(ServerPlayer p) {
        CommerceState all = state(p.level().getServer());
        for (Company co : CompanyService.companiesOf(p)) {
            ShopBook.Shop s = all.shops.shops.get(co.id());
            if (co.active() && s != null && !s.terminal) return terminal(p, s);
        }
        return new EconomyService.Outcome(false, "realms_economy.msg.terminal_nowhere", 0, 0);
    }

    private static EconomyService.Outcome terminal(ServerPlayer p, ShopBook.Shop s) {
        if (s.terminal) return no(Refusal.ALREADY);
        Ctx c = FinanceService.ctx(p.level().getServer());
        long cost = Math.max(0, BankService.rules(p).terminalFee());
        String bank = BankService.home(p).accountId();
        // Vlastná banka: peniaze ostanú v rodine, no banke pribudnú.
        if (cost > 0 && !c.pay(sk.realms.economy.core.TxType.SHOP_COST, Company.accountId(s.company), bank, cost, "terminal")) return no(Refusal.COMPANY_FUNDS);
        s.terminal = true;
        return done(Result.ok(cost), "terminal", 0);
    }

    static long branchCost(ShopBook.Shop s) { return sk.realms.economy.core.PriceLevel.of(500L * Math.max(1, s.places.size())); }

    /** Ďalšia pobočka: hráč dostane pult toho istého podniku a postaví ho v inej ulici. */
    private static EconomyService.Outcome branch(ServerPlayer p, ShopBook.Shop s) {
        Ctx c = FinanceService.ctx(p.level().getServer());
        long cost = branchCost(s);
        if (!c.pay(sk.realms.economy.core.TxType.SHOP_COST, Company.accountId(s.company), c.cityTreasury(), cost, "branch")) return no(Refusal.COMPANY_FUNDS);
        p.getInventory().placeItemBackInInventory(new net.minecraft.world.item.ItemStack(sk.realms.economy.content.CommerceContent.SHOP_COUNTER.get()));
        return done(Result.ok(cost), "branch", 0);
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
        /** Cenová tabuľa na ulici: ceny vecí v poradí {@link #items} a či ich nikto v meste nemá lacnejšie. */
        public List<Long> prices = new ArrayList<>();
        public List<Boolean> best = new ArrayList<>();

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
            case CommercePanel.PriceBoard b -> {
                ShopBook.Shop shop = VenueSite.vacantAt(level, be.origin()) ? null : nearest(s, level, be.origin());
                if (shop != null) {
                    sign.name = name(server, shop.company);
                    for (ShopBook.Line l : shop.lines) {
                        if (sign.items.size() == 4) break;
                        sign.items.add(l.item);
                        sign.prices.add(l.price);
                        sign.best.add(s.shops.shops.values().stream().map(x -> x.line(l.item)).noneMatch(x -> x != null && x.price > 0 && x.price < l.price));
                    }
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

    /** Podnik, ktorého pult je k miestu najbližšie (do 24 blokov). */
    private static ShopBook.@Nullable Shop nearest(CommerceState s, ServerLevel level, BlockPos at) {
        ShopBook.Shop best = null;
        double near = 24 * 24;
        String here = level.dimension().identifier() + "|";
        for (ShopBook.Shop x : s.shops.shops.values()) for (String place : x.places) {
            if (!place.startsWith(here) || posOf(place).distSqr(at) >= near) continue;
            near = posOf(place).distSqr(at);
            best = x;
        }
        return best;
    }

    private static String name(MinecraftServer server, String company) {
        return EconomyService.state(server).companies().company(company).map(Company::name).orElse("");
    }

    // ---------------------------------------------------------------- otvorenie a spoločný stôl

    public static void opened(ServerPlayer p, CommerceMenu menu) {
        if (menu.kind() == CommerceMenu.Kind.SHOP) {
            // Pult patrí podniku, ktorý na ten svoj ešte čaká; netreba nič vyberať.
            CommerceState s = state(p.level().getServer());
            ShopBook.Shop here = s.shops.at(menu.where());
            // Pult po podniku, ktorý už skončil (krach, staršie svety), je voľný.
            if (here != null && EconomyService.state(p.level().getServer()).companies().company(here.company).filter(Company::active).isEmpty()) {
                forget(p.level().getServer(), here.company);
                VenueSite.vacate(p.level().getServer(), here.company);
                here = null;
            }
            if (here != null) return;
            List<Company> waiting = CompanyService.companiesOf(p).stream().filter(co -> co.active() && !ShopBook.sectors(co.type()).isEmpty()
                    && (!s.shops.shops.containsKey(co.id()) || s.shops.shops.get(co.id()).places.isEmpty())).toList();
            if (waiting.size() == 1) {
                attach(p.level().getServer(), waiting.getFirst().id(), menu.where());
                dirty(p.level().getServer());
            }
            return;
        }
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
            case SHOP -> r.action() == CommerceRequest.FOUND ? found(p, menu, r) : r.action() <= CommerceRequest.DROP ? shop(p, menu, r) : null;
            case OPEN -> r.action() == CommerceRequest.FOUND ? found(p, menu, r) : null;
            case EVENING -> r.action() == CommerceRequest.TRY ? attempt(p, r.a()) : null;
            case EMPIRE -> r.action() == CommerceRequest.DIRECT ? direct(p, r) : r.action() == CommerceRequest.GRANT ? grant(p, r.id()) : null;
            case WEALTH -> null;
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
            return CompanyService.owned(p, r.id()).isEmpty() ? no(Refusal.NOT_OWNER) : done(attach(server, r.id(), menu.where()), "shop_opened", 0);
        }
        ShopBook.Shop s = book.at(menu.where());
        if (s == null) return no(Refusal.NOT_FOUND);
        boolean hand = r.action() == CommerceRequest.BUY || r.action() == CommerceRequest.PUT || r.action() == CommerceRequest.TAKE;
        if (hand && sk.realms.economy.commerce.Wares.intangible(r.id())) return no(Refusal.ONLY_PEOPLE);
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
            case CommerceRequest.DAILY -> done(book.daily(c, rules, s, r.id(), r.amount()), "daily", n);
            case CommerceRequest.OFFER -> done(book.offer(c, rules, s, r.id(), state(server).live), "offered", 0);
            case CommerceRequest.DROP -> done(book.drop(s, r.id()), "saved", 0);
            case CommerceRequest.STAFF -> CompanyService.staff(p, s.company, r.a(), r.amount());
            case CommerceRequest.ACCOUNTANT -> CompanyService.toggleAccountant(p, s.company);
            case CommerceRequest.AUDIT -> CapitalService.audit(p, s.company);
            case CommerceRequest.TERMINAL -> terminal(p, s);
            case CommerceRequest.BRANCH -> branch(p, s);
            case CommerceRequest.WAY -> {
                if (r.a() >= ShopBook.Way.values().length) yield no(Refusal.AMOUNT);
                s.way = ShopBook.Way.values()[r.a()];
                yield done(Result.ok(0), "saved", 0);
            }
            case CommerceRequest.CLOSE -> close(p, s.company, r.a() == 1);
            default -> null;
        };
    }

    /** Zatvorený podnik už nemá okno: zavrie sa a hráč dostane správu. */
    private static EconomyService.Outcome close(ServerPlayer p, String company, boolean raze) {
        String name = name(p.level().getServer(), company);
        EconomyService.Outcome out = CompanyService.close(p, company, raze);
        if (!out.ok()) return out;
        p.closeContainer();
        p.sendSystemMessage(Component.translatable("realms_economy.shop.closed" + (raze ? ".razed" : ""), name).withStyle(net.minecraft.ChatFormatting.GOLD));
        return out;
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
            case OPEN -> openable(server, v);
            case EVENING -> v.evening = card(p);
            case EMPIRE -> empire(v, c, p);
            case WEALTH -> WealthService.view(v, p);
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

    /** Čo sa dá otvoriť a za koľko; poradie je poradie skupín na obrazovke. */
    private static void openable(MinecraftServer server, CommerceSnapshot.View v) {
        var rules = EconomyConfig.companyRules(NpcService.cityMoney(server));
        for (CompanyType t : sk.realms.economy.core.company.CompanyRules.OPENABLE) v.open.add(new CommerceSnapshot.Open(t.name(), rules.openingPrice(t), rules.openingCapital(t)));
    }

    private static void shop(CommerceSnapshot.View v, Ctx c, ServerPlayer p, String where) {
        MinecraftServer server = p.level().getServer();
        CommerceState st = state(server);
        CommerceRules rules = CommerceConfig.rules();
        ShopBook.Shop s = st.shops.at(where);
        if (s == null) {
            for (Company co : CompanyService.companiesOf(p)) if (co.active() && !ShopBook.sectors(co.type()).isEmpty()) v.firms.add(firm(c, co));
            openable(server, v);
            return;
        }
        Company co = c.companies().company(s.company).orElse(null);
        if (co == null) return;
        v.name = co.name();
        v.mine = CompanyService.owned(p, s.company).isPresent();
        for (ShopBook.Line l : s.lines) {
            int carried = sk.realms.economy.commerce.Wares.intangible(l.item) ? 0 : (int) MarketService.countInInventory(p, MarketService.item(l.item));
            // Cudzí vidí len ponuku; ostatné patrí majiteľovi.
            v.lines.add(v.mine ? new CommerceSnapshot.Line(l.item, l.price, l.stock, l.refill, l.stock - l.bulk, l.nowSold, l.nowMissed, l.usual, ShopBook.unitCost(rules, s, l), carried, st.live.forecast(c, rules, s, l))
                    : new CommerceSnapshot.Line(l.item, l.price, l.stock - l.bulk, 0, 0, 0, 0, l.usual, 0, 0, null));
        }
        if (!v.mine) return;
        long wage = 0, accountant = 0;
        for (sk.realms.economy.core.company.Employment e : c.companies().employees(s.company)) {
            if (e.accountant()) accountant = e.dailyWage();
            else if (e.npc()) wage = e.dailyWage();
        }
        double[] mine = ShopBook.traits(c.npcRules(), rules, c.companies(), s).values(), others = ShopBook.others(c.npc().activeFirms(), ShopBook.sectors(co.type()), st.port(() -> c, rules));
        Evening.Card today = Evening.of(c, rules, st.live, List.of(s), java.util.Set.of());
        long revenue = today == null ? 0 : today.days().getFirst().revenue(), profit = today == null ? 0 : today.profit();
        sk.realms.economy.capital.CapitalState audits = CapitalService.state(p.level().getServer());
        sk.realms.economy.capital.AuditBook.Opinion mark = audits.audits.opinion(co.accountId(), c.day());
        v.panel = new CommerceSnapshot.Panel(s.company, co.type().name(), ShopBook.workers(c.companies(), s.company), wage, c.companies().marketWage(0), accountant > 0,
                accountant > 0 ? accountant : CompanyService.accountantWage(c.companies(), s.company), s.terminal, Math.max(0, BankService.rules(p).terminalFee()), s.advert, s.materials, s.equipment,
                s.equipment < rules.equipmentCost().size() ? rules.equipmentCost().get(s.equipment) : 0, s.way.ordinal(), s.places.size(), branchCost(s),
                ShopBook.serves(rules, c.npcRules(), c.companies(), s), (int) Math.round(mine[0] * 100), (int) Math.round(others[0] * 100), (int) Math.round(mine[1] * 100),
                (int) Math.round(others[1] * 100), s.now.visitors[0] + s.now.visitors[1] + s.now.visitors[2], s.now.bought[0] + s.now.bought[1] + s.now.bought[2], revenue, profit,
                (int) Math.max(0, s.posterUntil - c.day()),
                today == null ? List.of(0L, 0L, 0L, 0L) : List.of(revenue, today.days().getFirst().goods(), today.days().getFirst().wages(), today.days().getFirst().running()),
                List.of(s.now.leftPrice, s.now.leftStock, s.now.leftQueue),
                audits.audits.grade(co.accountId(), c.day()), mark == null ? 0 : mark.until - c.day(), sk.realms.economy.config.CapitalConfig.rules().auditFee(), sk.realms.economy.capital.AuditBook.weakness(c, audits, co.id()),
                !VenueData.get(server).of(co.id()).isEmpty(), FinanceService.state(server).credit.debt(co.accountId()));
        for (String item : sk.realms.economy.commerce.Wares.of(co.type())) {
            ShopProduct x = rules.product(item);
            if (x == null || s.line(item) != null) continue;
            ShopBook.Line probe = new ShopBook.Line();
            probe.item = item;
            sk.realms.economy.commerce.Forecast f = st.live.forecast(c, rules, s, probe);
            if (f != null) v.more.add(new CommerceSnapshot.More(item, f.usual, f.profit(f.usual)));
        }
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
        v.opened = x.open;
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
