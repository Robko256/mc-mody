package sk.realms.economy.world;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.config.CommerceConfig;
import sk.realms.economy.config.NpcConfig;
import sk.realms.economy.config.PowerConfig;
import sk.realms.economy.content.PowerBlockEntity;
import sk.realms.economy.content.PowerContent;
import sk.realms.economy.content.PowerItems;
import sk.realms.economy.content.PowerPanel;
import sk.realms.economy.core.Tuning;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.commerce.ShopBook;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.finance.Loan;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.menu.PowerMenu;
import sk.realms.economy.net.ExchangeRequest;
import sk.realms.economy.net.ExchangeSnapshot;
import sk.realms.economy.net.PowerRequest;
import sk.realms.economy.net.PowerSnapshot;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.power.MagnateBook;
import sk.realms.economy.power.Numbers;
import sk.realms.economy.power.Power.Refusal;
import sk.realms.economy.power.Power.Result;
import sk.realms.economy.power.PowerRules;
import sk.realms.economy.power.PowerState;
import sk.realms.economy.power.PressBook;
import sk.realms.economy.power.SealBook;
import sk.realms.economy.power.StandingBook;
import sk.realms.economy.power.Words;

/** Noviny, magnáti, šachový stôl a cisárska pečať na serveri: denná dávka, akcie s overením, bloky a prehľady. */
public final class PowerService {
    private static final Gson GSON = new Gson();
    /** Ako často sa kontrolujú ťahy magnátov, doručenie novín a návštevy (tiky). */
    private static final int SLOW = 40;
    private static final int LOG_SHOWN = 80;

    private PowerService() {
    }

    public static PowerState state(MinecraftServer server) { return PowerSavedData.get(server).state(); }

    public static long lastDay(MinecraftServer server) { return state(server).lastDay; }

    /** Zmení vzťah magnáta k hráčovi (emócie magnáta, {@link sk.realms.economy.mind.Townsfolk}). */
    public static void like(MinecraftServer server, MagnateBook.Magnate m, String player, int d) {
        if (d == 0) return;
        m.relation.merge(player, d, (a, b) -> Math.max(-100, Math.min(100, a + b)));
        PowerSavedData.get(server).setDirty();
    }

    static void dirty(MinecraftServer server) {
        PowerSavedData.get(server).setDirty();
        CommerceSavedData.get(server).setDirty();
        FinanceService.dirty(server);
    }

    public static void register(IEventBus bus) {
        // Hodnoty prepísané pečaťou patria jednému svetu.
        bus.addListener(ServerStoppedEvent.class, e -> {
            Tuning.clear();
            MagnateVisits.clear();
        });
        bus.addListener(RegisterCommandsEvent.class, e -> {
            for (String name : new String[]{"pecat", "seal"}) {
                e.getDispatcher().register(Commands.literal(name).requires(PowerService::mayCommand).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    give(p, new ItemStack(PowerContent.IMPERIAL_SEAL.get()));
                    return 1;
                }));
            }
        });
        MagnateVisits.register(bus);
    }

    private static boolean mayCommand(CommandSourceStack s) { return s.getPlayer() != null && operator(s.getPlayer()); }

    /** Pečať smie držať len operátor servera alebo majiteľ sveta pre jedného hráča; hostia v LAN s povolenými príkazmi nie. */
    public static boolean operator(ServerPlayer p) {
        MinecraftServer s = p.level().getServer();
        return s.getPlayerList().getOps().get(p.nameAndId()) != null || s.isSingleplayerOwner(p.nameAndId());
    }

    // ---------------------------------------------------------------- denná dávka

    static void wire(MinecraftServer server) { state(server).wire(FinanceService.ctx(server), CommerceService.state(server), FinanceService.state(server)); }

    static void tick(MinecraftServer server, long day) {
        if (!NpcConfig.enabled()) return;
        PowerState s = state(server);
        if (s.lastDay < day && CommerceService.lastDay(server) >= day) {
            s.onNewDay(FinanceService.ctx(server, day), PowerConfig.rules());
            dirty(server);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.containerMenu instanceof PowerMenu menu) menu.refreshIfNewDay(p);
            deliver(server, s);
        }
        long time = server.overworld().getGameTime();
        if (time % SLOW != 0) return;
        if (!s.magnates.planned.isEmpty() && s.magnates.due(FinanceService.ctx(server), PowerConfig.rules(), s, EconomyService.time(server) % EconomyService.TICKS_PER_DAY)) dirty(server);
        MagnateVisits.tick(server, s);
        if (time % (SLOW * 5) == 0) deliver(server, s);
    }

    /** Predplatné a správy vopred prídu do ruky, len keď je hráč v hre. */
    private static void deliver(MinecraftServer server, PowerState s) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            for (PressBook.Issue i : s.press.deliver(p.getUUID().toString())) {
                give(p, PowerItems.newspaper(i));
                PowerSavedData.get(server).setDirty();
            }
        }
        Ctx c = null;
        for (PressBook.Paper paper : s.press.papers.values()) {
            if (!paper.license) continue;
            if (c == null) c = FinanceService.ctx(server);
            ServerPlayer p = owner(server, c, paper.company);
            if (p == null || !s.press.early(c, paper)) continue;
            for (PressBook.Story x : s.press.stories) {
                if (x.publicDay <= c.day() || x.id <= paper.told) continue;
                paper.told = x.id;
                give(p, PowerItems.pigeon(x));
                PowerSavedData.get(server).setDirty();
            }
        }
    }

    private static @Nullable ServerPlayer owner(MinecraftServer server, Ctx c, String company) {
        Company co = c.companies().company(company).orElse(null);
        return co == null || co.ownerKind() != OwnerKind.PLAYER ? null : server.getPlayerList().getPlayer(UUID.fromString(co.owner()));
    }

    private static void give(ServerPlayer p, ItemStack stack) { if (!p.getInventory().add(stack)) p.drop(stack, false); }

    // ---------------------------------------------------------------- bloky

    private static PressBook.@Nullable Paper mine(ServerPlayer p) {
        PowerState s = state(p.level().getServer());
        for (Company co : CompanyService.companiesOf(p)) if (co.active() && s.press.paper(co.id()) != null) return s.press.paper(co.id());
        return null;
    }

    public static void placed(ServerPlayer p, ServerLevel level, BlockPos pos, PowerBlockEntity be) {
        be.setOwner(p.getUUID().toString());
        PowerState s = state(level.getServer());
        String where = CommerceService.key(level, pos);
        switch (be.getBlockState().getBlock()) {
            // Nový stánok a tabuľa vydavateľa patria hneď jeho novinám.
            case PowerPanel.Stand x -> { if (mine(p) != null) assign(p, level, pos, false); }
            case PowerPanel.Posters x -> { if (mine(p) != null) assign(p, level, pos, true); }
            case PowerPanel.Dovecote x -> s.press.dovecotes.put(where, p.getUUID().toString());
            default -> { }
        }
        PowerSavedData.get(level.getServer()).setDirty();
        refresh(level, be);
    }

    public static void removed(ServerLevel level, BlockPos origin) {
        state(level.getServer()).press.removed(CommerceService.key(level, origin));
        PowerSavedData.get(level.getServer()).setDirty();
    }

    public static void assign(ServerPlayer p, Level level, BlockPos origin, boolean board) {
        PressBook.Paper paper = mine(p);
        String kind = board ? "board" : "stand";
        if (paper == null) {
            p.sendSystemMessage(Component.translatable("realms_economy.press." + kind + ".no_paper"), true);
            return;
        }
        Result r = state(p.level().getServer()).press.assign(paper, CommerceService.key(level, origin), board);
        p.sendSystemMessage(r.ok() ? Component.translatable("realms_economy.press." + kind + (r.amount() == 1 ? ".mine" : ".free"), name(p.level().getServer(), paper))
                : Component.translatable(r.refusal().translationKey()), true);
        dirty(p.level().getServer());
        if (level instanceof ServerLevel sl && level.getBlockEntity(origin) instanceof PowerBlockEntity be) refresh(sl, be);
    }

    private static Component name(MinecraftServer server, PressBook.Paper p) {
        return p.city() ? Component.translatable("realms_economy.press.city_paper")
                : Component.literal(EconomyService.state(server).companies().company(p.company).map(sk.realms.economy.api.Prestige::pressName).orElse(""));
    }

    /** Kto a kedy sa na tabuli pýtal na cenu plagátu: druhý klik do piatich sekúnd ho kúpi. */
    private static final java.util.Map<java.util.UUID, String> POSTER_ASKED = new java.util.HashMap<>();

    /** Predajňa hráča, ktorej plagát sa vyvesí: prvá aktívna firma s predajňou. */
    private static sk.realms.economy.commerce.ShopBook.@Nullable Shop shopOf(ServerPlayer p) {
        var shops = CommerceService.state(p.level().getServer()).shops.shops;
        for (Company co : CompanyService.companiesOf(p)) if (co.active() && shops.get(co.id()) != null) return shops.get(co.id());
        return null;
    }

    public static void aboutBoard(ServerPlayer p, Level level, BlockPos origin) {
        MinecraftServer server = p.level().getServer();
        PressBook.Paper x = state(server).press.atBoard(CommerceService.key(level, origin));
        var shop = shopOf(p);
        if (shop == null) {
            p.sendSystemMessage(x == null ? Component.translatable("realms_economy.press.board.city") : Component.translatable("realms_economy.press.board.rents", name(server, x), CompanyService.money(x.posterPrice)), true);
            return;
        }
        Ctx c = FinanceService.ctx(server);
        long day = EconomyService.day(server);
        String shopName = EconomyService.state(server).companies().company(shop.company).map(Company::name).orElse("");
        if (shop.posterUntil > day) {
            // Plagát zo staršieho sveta ešte nemá svoju tabuľu.
            if (shop.posterAt.isEmpty()) hang(level, origin, shop);
            p.sendSystemMessage(Component.translatable("realms_economy.press.board.hangs", shopName, shop.posterUntil - day), true);
            return;
        }
        String ask = CommerceService.key(level, origin) + "|" + EconomyService.time(server) / 100;
        long price = PressBook.ownPosterPrice(c, PowerConfig.rules(), x);
        String last = POSTER_ASKED.put(p.getUUID(), ask);
        String before = CommerceService.key(level, origin) + "|" + (EconomyService.time(server) / 100 - 1);
        if (!ask.equals(last) && !before.equals(last)) {
            p.sendSystemMessage(Component.translatable("realms_economy.press.board.offer", shopName, sk.realms.economy.commerce.ShopBook.POSTER_DAYS, CompanyService.money(price)), true);
            return;
        }
        POSTER_ASKED.remove(p.getUUID());
        Result r = state(server).press.ownPoster(c, PowerConfig.rules(), x, Company.accountId(shop.company));
        if (r.ok()) {
            shop.posterUntil = day + sk.realms.economy.commerce.ShopBook.POSTER_DAYS;
            hang(level, origin, shop);
            dirty(server);
        }
        p.sendSystemMessage(r.ok() ? Component.translatable("realms_economy.press.board.bought", shopName, sk.realms.economy.commerce.ShopBook.POSTER_DAYS, CompanyService.money(r.amount()))
                : Component.translatable("realms_economy.press.board.no_money", CompanyService.money(price)), true);
    }

    /** Zavesí plagát predajne na túto tabuľu; vidno ho hneď. */
    private static void hang(Level level, BlockPos origin, sk.realms.economy.commerce.ShopBook.Shop shop) {
        shop.posterAt = CommerceService.key(level, origin);
        CommerceSavedData.get(level.getServer()).setDirty();
        if (level instanceof ServerLevel sl && level.getBlockEntity(origin) instanceof PowerBlockEntity be) refresh(sl, be);
    }

    /** Plagáty predajní, ktoré visia na tejto tabuli: {@code poster_shop|meno|tovar}. */
    private static void shopPosters(MinecraftServer server, String where, List<String> out) {
        long day = EconomyService.day(server);
        for (var shop : CommerceSavedData.get(server).state().shops.shops.values()) {
            if (shop.posterUntil <= day || !where.equals(shop.posterAt) || out.size() >= POSTERS.length) continue;
            String name = EconomyService.state(server).companies().company(shop.company).map(Company::name).orElse("");
            String item = shop.lines.stream().filter(l -> l.stock > 0).findFirst().or(() -> shop.lines.stream().findFirst()).map(l -> l.item).orElse("");
            if (!name.isEmpty()) out.add(SHOP_POSTER + "|" + name.replace('|', ' ') + "|" + item);
        }
    }

    public static void aboutDovecote(ServerPlayer p, Level level, BlockPos origin) {
        MinecraftServer server = p.level().getServer();
        boolean own = p.getUUID().toString().equals(state(server).press.dovecotes.get(CommerceService.key(level, origin)));
        PressBook.Paper x = mine(p);
        String key = !own ? "other" : x == null ? "no_paper" : x.license ? "works" : "no_license";
        p.sendSystemMessage(Component.translatable("realms_economy.press.dovecote." + key), true);
    }

    /** Čo je na bloku vidno (JSON): meno novín, plagáty a figúrky na doske ({@code farba|druh|stĺpec|rad}). */
    public static final class Sign {
        public String name = "";
        public boolean city;
        public List<String> items = new ArrayList<>();

        public static Sign parse(String json) {
            Sign s = json.isEmpty() ? null : GSON.fromJson(json, Sign.class);
            return s == null ? new Sign() : s;
        }
    }

    /** Plagát predajne: hra naň dopíše meno a nakreslí tovar. */
    public static final String SHOP_POSTER = "poster_shop";
    private static final String[] POSTERS = {"poster_feast", "poster_man", "poster_bank"};

    public static void refresh(ServerLevel level, PowerBlockEntity be) {
        MinecraftServer server = level.getServer();
        PowerState s = state(server);
        String where = CommerceService.key(level, be.origin());
        Sign sign = new Sign();
        switch (be.getBlockState().getBlock()) {
            case PowerPanel.Stand x -> {
                PressBook.Paper p = s.press.atStand(where);
                sign.city = p.city();
                sign.name = p.city() ? "" : name(server, p).getString();
            }
            case PowerPanel.Posters x -> {
                PressBook.Paper p = s.press.atBoard(where);
                // Voľnú tabuľu polepí mesto; na prenajatej visí len to, čo si firmy zaplatili.
                int n = p == null ? POSTERS.length : p.boards.isEmpty() ? 0 : (int) Math.ceil(p.last.posterCount / (double) p.boards.size());
                shopPosters(server, where, sign.items);
                for (int i = 0; i < n && sign.items.size() < POSTERS.length; i++) sign.items.add(POSTERS[i]);
            }
            case PowerPanel.Chess x -> pieces(server, s, be.owner(), sign.items);
            default -> {
            }
        }
        be.setText(GSON.toJson(sign));
    }

    private static final int[][] BANK = {{2, 1}, {6, 0}}, HOUSE = {{1, 3}, {5, 3}, {7, 2}}, DARK_BANK = {{5, 5}, {1, 6}}, DARK_MAN = {{3, 7}, {6, 7}}, DARK_HOUSE = {{2, 5}, {7, 5}};

    /** Svetlé figúrky sú majiteľove banky, firmy a noviny, tmavé jeho súperi. Čím väčší podiel, tým viac figúrok. */
    private static void pieces(MinecraftServer server, PowerState s, String owner, List<String> out) {
        if (owner.isEmpty()) return;
        Ctx c = FinanceService.ctx(server);
        out.add("light|king|4|1");
        int banks = 0, houses = 0, bankShare = 0;
        boolean paper = false;
        for (Company co : c.companies().ownedBy(OwnerKind.PLAYER, owner)) {
            if (!co.active()) continue;
            int share = s.standing.share(co.id());
            if (co.type() == CompanyType.BANK) {
                banks++;
                bankShare = Math.max(bankShare, share);
            } else if (co.type() == CompanyType.PUBLISHER) paper = true;
            else houses++;
        }
        put(out, "light|bank", BANK, bankShare >= 2_500 ? 2 : Math.min(1, banks));
        put(out, "light|house", HOUSE, houses);
        if (paper) out.add("light|paper|3|3");
        else if (s.press.city().latest() != null) out.add("dark|paper|3|5");
        put(out, "dark|bank", DARK_BANK, bankShare >= 5_000 ? 1 : 2);
        String account = "player:" + owner;
        int stronger = 0;
        for (MagnateBook.Magnate m : s.magnates.active()) if (s.standing.place(account) == 0 || s.standing.place(m.account()) < s.standing.place(account)) stronger++;
        put(out, "dark|man", DARK_MAN, Math.max(Math.min(1, s.magnates.active().size()), stronger));
        put(out, "dark|house", DARK_HOUSE, houses >= 3 ? 1 : 2);
    }

    private static void put(List<String> out, String kind, int[][] places, int n) {
        for (int i = 0; i < Math.min(n, places.length); i++) out.add(kind + "|" + places[i][0] + "|" + places[i][1]);
    }

    // ---------------------------------------------------------------- akcie

    private static EconomyService.Outcome done(Result r, String key) {
        return r.ok() ? new EconomyService.Outcome(true, "realms_economy.power.msg." + key, r.amount(), 0) : new EconomyService.Outcome(false, r.refusal().translationKey(), 0, 0);
    }

    private static EconomyService.Outcome no(Refusal r) { return done(Result.no(r), ""); }

    public static EconomyService.Outcome handle(ServerPlayer p, PowerMenu menu, PowerRequest r) {
        if (!r.valid()) return null;
        MinecraftServer server = p.level().getServer();
        wire(server);
        CommerceService.wire(server);
        EconomyService.Outcome out = switch (menu.kind()) {
            case PRESS -> r.action() <= PowerRequest.RELEASE ? press(p, menu, r) : null;
            case READ -> r.action() >= PowerRequest.BUY && r.action() <= PowerRequest.SEE_OFFER ? read(p, menu, r) : null;
            case OFFER -> r.action() == PowerRequest.ANSWER ? answer(p, r) : null;
            case SEAL -> r.action() >= PowerRequest.SET ? seal(p, r) : null;
            case CHESS -> null; // šachový stôl len ukazuje
        };
        dirty(server);
        return out;
    }

    private static EconomyService.Outcome press(ServerPlayer p, PowerMenu menu, PowerRequest r) {
        PressBook book = state(p.level().getServer()).press;
        Ctx c = FinanceService.ctx(p.level().getServer());
        PowerRules rules = PowerConfig.rules();
        if (r.action() == PowerRequest.OPEN_PRESS && menu.away()) return HubService.AT_BLOCK;
        if (r.action() == PowerRequest.OPEN_PRESS) return CompanyService.owned(p, r.id()).isEmpty() ? no(Refusal.NOT_OWNER) : done(book.open(c, r.id(), menu.where()), "press_opened");
        PressBook.Paper x = book.atPress(menu.where());
        if (x == null) return no(Refusal.NOT_FOUND);
        if (CompanyService.owned(p, x.company).isEmpty()) return no(Refusal.NOT_OWNER);
        return switch (r.action()) {
            case PowerRequest.PRINT -> done(book.print(c, x, r.amount(), r.a()), "print");
            case PowerRequest.PRICE -> done(book.price(x, r.amount()), "price");
            case PowerRequest.SUBSCRIPTION -> done(book.subscription(x, r.amount()), "price");
            case PowerRequest.AD_PRICE -> done(book.adPrice(x, r.amount()), "price");
            case PowerRequest.POSTER_PRICE -> done(book.posterPrice(x, r.amount()), "price");
            case PowerRequest.LICENSE -> done(book.license(c, rules, x), "license");
            case PowerRequest.RELEASE -> {
                boolean board = x.boards.contains(r.id());
                yield board || x.stands.contains(r.id()) ? done(book.assign(x, r.id(), board), "released") : no(Refusal.NOT_FOUND);
            }
            default -> null;
        };
    }

    private static EconomyService.Outcome read(ServerPlayer p, PowerMenu menu, PowerRequest r) {
        PowerState s = state(p.level().getServer());
        Ctx c = FinanceService.ctx(p.level().getServer());
        String account = EconomyService.account(p).id(), me = p.getUUID().toString();
        switch (r.action()) {
            case PowerRequest.BUY -> {
                if (menu.where().isEmpty()) return no(Refusal.NOT_FOUND);
                if (p.getInventory().getFreeSlot() < 0) return no(Refusal.NO_SPACE);
                PressBook.Paper x = s.press.atStand(menu.where());
                Result res = s.press.buy(c, x, account);
                if (res.ok()) {
                    give(p, PowerItems.newspaper(x.latest()));
                    menu.bought(PowerItems.json(x.latest()));
                }
                return done(res, "paper");
            }
            case PowerRequest.SUBSCRIBE -> {
                PressBook.Paper x = paper(s, menu);
                return x == null ? no(Refusal.NOT_FOUND) : done(s.press.subscribe(c, PowerConfig.rules(), x, me, account), "subscribed");
            }
            case PowerRequest.PROPOSE -> {
                String[] id = r.id().split("\\|", 2);
                String[] msg = {"joint", "borrowed", "pact"};
                return r.a() > MagnateBook.PACT ? null : done(s.magnates.propose(c, PowerConfig.rules(), s, id[0], me, account, r.a(), id.length > 1 ? id[1] : "", r.amount()), msg[r.a()]);
            }
            case PowerRequest.SEE_OFFER -> {
                for (MagnateBook.Offer o : s.magnates.offers) if (o.owner.equals(me) && o.company.equals(r.id())) PowerMenu.open(p, PowerMenu.Kind.OFFER, null, null, o.company);
                return null;
            }
            default -> {
                return null;
            }
        }
    }

    private static PressBook.@Nullable Paper paper(PowerState s, PowerMenu menu) {
        if (!menu.where().isEmpty()) return s.press.atStand(menu.where());
        PressBook.Issue i = PowerItems.issue(menu.subject());
        return i == null ? null : s.press.paper(i.paper);
    }

    private static EconomyService.Outcome answer(ServerPlayer p, PowerRequest r) {
        PowerState s = state(p.level().getServer());
        EconomyService.Outcome out = done(s.magnates.answer(FinanceService.ctx(p.level().getServer()), p.getUUID().toString(), EconomyService.account(p).id(), r.id(), r.a() == 1), r.a() == 1 ? "sold_company" : "declined");
        if (out.ok()) MagnateVisits.leave(p.level().getServer(), r.id());
        return out;
    }

    private static EconomyService.Outcome seal(ServerPlayer p, PowerRequest r) {
        if (!operator(p)) return no(Refusal.NOT_OPERATOR);
        PowerState s = state(p.level().getServer());
        Ctx c = FinanceService.ctx(p.level().getServer());
        String who = p.getGameProfile().name();
        return switch (r.action()) {
            case PowerRequest.SET -> done(s.seal.set(c, s, who, r.id(), r.amount(), r.a(), r.b()), "seal_set");
            case PowerRequest.PLAN -> done(s.seal.plan(c, s, who, r.id(), r.amount(), r.days(), r.a(), r.sure(), r.tell()), "seal_plan");
            case PowerRequest.FATE -> r.a() < SealBook.Fate.values().length ? done(s.seal.fate(c, s, who, SealBook.Fate.values()[r.a()], r.id(), r.days(), r.tell()), "seal_fate") : null;
            case PowerRequest.EVENT -> r.a() < SealBook.Event.values().length
                    ? done(s.seal.event(c, s, who, SealBook.Event.values()[r.a()], (int) Math.min(9, r.amount()), r.sure() ? p.getUUID().toString() : "", r.tell()), "seal_event") : null;
            case PowerRequest.ADVICE -> AdviceService.act(p, r.id(), r.a());
            case PowerRequest.UNDO -> done(s.seal.undo(c, s, who, r.amount()), "seal_undo");
            default -> null;
        };
    }

    // ---------------------------------------------------------------- prevzatie (kurzová tabuľa)

    static EconomyService.Outcome defend(ServerPlayer p, ExchangeRequest r) {
        MinecraftServer server = p.level().getServer();
        wire(server);
        PowerState s = state(server);
        Ctx c = FinanceService.ctx(server);
        if (CompanyService.owned(p, r.id()).isEmpty()) return no(Refusal.NOT_OWNER);
        EconomyService.Outcome out = r.action() == ExchangeRequest.ALLY ? done(s.magnates.ally(c, s, p.getUUID().toString(), r.id()), "ally")
                : done(s.magnates.accept(c, s, EconomyService.account(p).id(), r.id()), "tendered");
        dirty(server);
        return out;
    }

    static void takeovers(ServerPlayer p, ExchangeSnapshot.View v) {
        MinecraftServer server = p.level().getServer();
        PowerState s = state(server);
        v.offerBps = PowerConfig.rules().offerBps();
        if (s.magnates.bids.isEmpty()) return;
        wire(server);
        Ctx c = FinanceService.ctx(server);
        String account = EconomyService.account(p).id(), me = p.getUUID().toString();
        for (Company co : CompanyService.companiesOf(p)) {
            MagnateBook.Bid b = s.magnates.bids.get(co.id());
            Listing l = c.invest().listings.get(co.id());
            if (b == null || l == null) continue;
            long mine = MagnateBook.ownerShares(c, s.finance(), l), theirs = MagnateBook.holds(c, s.finance(), l, b.bidder), homes = l.holders.getOrDefault(InvestMarket.MARKET_ACCOUNT, 0L);
            long funds = l.holders.entrySet().stream().filter(e -> e.getKey().startsWith("fund:")).mapToLong(java.util.Map.Entry::getValue).sum();
            List<ExchangeSnapshot.Slice> owners = new ArrayList<>();
            owners.add(new ExchangeSnapshot.Slice(Words.key("exchange.takeover.you"), mine));
            String bidder = Words.account(c, s.magnates, b.bidder);
            owners.add(new ExchangeSnapshot.Slice(bidder, theirs));
            owners.add(new ExchangeSnapshot.Slice(Words.key("exchange.takeover.homes"), homes));
            long rest = Listing.SHARES - mine - theirs - homes - funds;
            owners.add(new ExchangeSnapshot.Slice(Words.key(rest > funds ? "exchange.takeover.others" : "exchange.takeover.funds"), funds + rest));
            long buy = Math.min(MagnateBook.missing(c, s.finance(), l), c.invest().shares(c.investCtx(), l, InvestMarket.MARKET_ACCOUNT));
            int help = 0;
            for (MagnateBook.Magnate m : s.magnates.active()) if (!m.account().equals(b.bidder)) help = Math.max(help, MagnateBook.help(m, me, c.day()));
            v.takeovers.add(new ExchangeSnapshot.Takeover(co.id(), bidder, b.price, b.end, owners, c.invest().shares(c.investCtx(), l, account), buy,
                    buy <= 0 ? 0 : c.invest().buyCost(c.investCtx().rules(), l, buy), b.ally.isEmpty() ? "" : Words.key("magnate." + b.ally), !b.ally.isEmpty(), help));
        }
    }

    // ---------------------------------------------------------------- prehľady

    public static PowerSnapshot.View view(ServerPlayer p, PowerMenu menu, EconomyService.@Nullable Outcome outcome) {
        MinecraftServer server = p.level().getServer();
        wire(server);
        PowerState s = state(server);
        Ctx c = FinanceService.ctx(server);
        PowerSnapshot.View v = new PowerSnapshot.View();
        v.day = c.day();
        v.me = EconomyService.account(p).id();
        v.balance = c.ledger().balance(v.me);
        switch (menu.kind()) {
            case PRESS -> press(v, c, s, p, menu);
            case READ -> read(v, c, s, p, menu);
            case OFFER -> offers(v, c, s, p, menu.subject());
            case CHESS -> chess(v, c, s, p);
            case SEAL -> { if (operator(p)) seal(v, c, s, p); }
        }
        if (outcome != null) {
            v.message = outcome.messageKey();
            v.messageAmount = outcome.amount();
            v.messageOk = outcome.ok();
        }
        return v;
    }

    private static void press(PowerSnapshot.View v, Ctx c, PowerState s, ServerPlayer p, PowerMenu menu) {
        PowerRules r = PowerConfig.rules();
        PressBook.Paper x = s.press.atPress(menu.where());
        v.cityPrice = r.cityPrice();
        v.licenseFee = r.licenseFee();
        v.licenseReach = r.licenseReach();
        v.people = PressBook.population(c, r);
        v.cityReachBps = PressBook.reachBps(c, s.press.city());
        if (x == null) {
            for (Company co : CompanyService.companiesOf(p)) if (co.active() && co.type() == CompanyType.PUBLISHER) v.firms.add(new PowerSnapshot.Firm(co.id(), co.name(), c.ledger().balance(co.accountId())));
            return;
        }
        Company co = c.companies().company(x.company).orElse(null);
        if (co == null) return;
        v.name = sk.realms.economy.api.Prestige.pressName(co);
        v.open = CompanyService.owned(p, x.company).isPresent();
        if (!v.open) return;
        v.firms.add(new PowerSnapshot.Firm(co.id(), co.name(), c.ledger().balance(co.accountId())));
        v.no = x.nextNo;
        v.nextDay = x.nextDay;
        v.price = x.price;
        v.subscription = x.subscription;
        v.adPrice = x.adPrice;
        v.posterPrice = x.posterPrice;
        v.stories.addAll(s.press.available(c, x).stream().limit(12).toList());
        NpcBank praise = s.press.commentBank(c, x, PressBook.PRAISE), criticize = s.press.commentBank(c, x, PressBook.CRITICIZE);
        v.praise = praise == null ? "" : Words.bank(praise);
        v.criticize = criticize == null ? "" : Words.bank(criticize);
        v.headline = x.headline;
        v.comment = x.comment;
        v.ready = x.ready;
        v.books = x.last;
        v.reachBps = PressBook.reachBps(c, x);
        v.trustBps = (int) Math.round(x.trust * 10_000);
        v.qualityBps = (int) Math.round(s.press.quality(c, x) * 10_000);
        v.networkBps = (int) Math.round(PressBook.network(c, x) * 10_000);
        v.editors = ShopBook.workers(c.companies(), x.company);
        v.reach.addAll(x.reach);
        for (String w : x.stands) v.places.add(new PowerSnapshot.Place(w, false));
        for (String w : x.boards) v.places.add(new PowerSnapshot.Place(w, true));
        v.license = x.license;
        v.early = s.press.early(c, x);
        v.adWorth = PressBook.advertWorth(r, x, x.last.sold + x.last.subscribers);
        v.posterWorth = PressBook.posterWorth(r, c);
    }

    private static void read(PowerSnapshot.View v, Ctx c, PowerState s, ServerPlayer p, PowerMenu menu) {
        PressBook.Paper x = paper(s, menu);
        String me = p.getUUID().toString();
        v.issue = PowerItems.issue(menu.subject());
        if (x != null) {
            v.subscribe = s.press.subscriptionPrice(PowerConfig.rules(), x);
            v.price = x.price;
            PressBook.Subscription sub = s.press.subscribed(me, x.company);
            if (sub != null) v.subscribedUntil = sub.until;
            v.name = x.city() ? "" : name(p.level().getServer(), x).getString();
            if (v.issue == null && x.latest() != null) {
                // Pri stánku vidno len titulnú stranu, zvyšok až po kúpe.
                v.stand = true;
                v.issue = PowerItems.issue(PowerItems.json(x.latest()));
                v.issue.market.clear();
                v.issue.exchange.clear();
                v.issue.city.clear();
                v.issue.ranking.clear();
                v.issue.news.clear();
            } else if (v.issue == null) v.stand = true;
        }
        for (MagnateBook.Magnate m : s.magnates.active()) {
            MagnateBook.Debt d = s.magnates.debt(m.id, me);
            v.partners.add(new PowerSnapshot.Partner(m.id, m.relation(me), MagnateBook.lends(c, m, me), m.asked.getOrDefault(me, -1L) >= c.day(), m.pact.getOrDefault(me, -1L),
                    d == null ? 0 : d.amount, d == null ? 0 : d.due));
        }
        for (Listing l : c.invest().listings.values()) {
            if (!l.halted && c.invest().shares(c.investCtx(), l, InvestMarket.MARKET_ACCOUNT) >= 2) v.shares.add(new PowerSnapshot.Share(l.id, Words.listing(c, l), l.price));
        }
        offers(v, c, s, p, "");
    }

    private static void offers(PowerSnapshot.View v, Ctx c, PowerState s, ServerPlayer p, String only) {
        for (MagnateBook.Offer o : s.magnates.offers) {
            if (!o.owner.equals(p.getUUID().toString()) || !only.isEmpty() && !o.company.equals(only)) continue;
            MagnateBook.Magnate m = s.magnates.get(o.magnate);
            Company co = c.companies().company(o.company).orElse(null);
            if (m == null || co == null) continue;
            List<Long> profits = c.companies().profits(co.id());
            v.offers.add(new PowerSnapshot.Offer(co.id(), co.name(), m.id, m.nature.name().toLowerCase(java.util.Locale.ROOT), o.price, o.until, c.ledger().balance(co.accountId()),
                    s.finance().credit.debt(co.accountId()), profits.isEmpty() ? 0 : profits.getLast(), ShopBook.workers(c.companies(), co.id())));
        }
    }

    private static void chess(PowerSnapshot.View v, Ctx c, PowerState s, ServerPlayer p) {
        for (Company co : CompanyService.companiesOf(p)) {
            if (co.active()) v.holds.add(new PowerSnapshot.Hold(co.id(), co.name(), StandingBook.of(co.type()), s.standing.share(co.id()), s.standing.change(co.id()), List.copyOf(s.standing.share.getOrDefault(co.id(), List.of()))));
        }
        v.holds.sort(java.util.Comparator.comparingInt(PowerSnapshot.Hold::bps).reversed());
        v.place = s.standing.place(v.me);
        v.placeBefore = s.standing.placeBefore(v.me);
        for (StandingBook.Parts x : s.standing.wealth.getOrDefault(v.me, List.of())) v.wealth.add(x.total());
        v.placeHistory.addAll(s.standing.place.getOrDefault(v.me, List.of()));
        v.parts = StandingBook.parts(c, s.finance(), v.me);
        v.why.addAll(s.standing.why(c, v.me));
        v.ranking.addAll(s.standing.ranking(c, s));
    }

    private static void seal(PowerSnapshot.View v, Ctx c, PowerState s, ServerPlayer p) {
        for (Numbers.Category k : Numbers.Category.values()) v.numbers.add(Numbers.list(c, s, k));
        v.numbers.add(Numbers.mine(c, s, p.getUUID()));
        AdviceService.fill(v, p);
        s.seal.pins.forEach((id, x) -> { if (x.mode != SealBook.RELEASE) v.pins.add(new PowerSnapshot.Pin(id, x.mode, x.mode == SealBook.LOCK ? -1 : x.until)); });
        for (SealBook.Plan x : s.seal.plans) {
            if (x.fate == null) {
                Numbers.Num n = Numbers.find(c, s, x.number);
                if (n != null) v.plans.add(new PowerSnapshot.Plan(x.entry, x.number, n.key(), n.subject(), n.unit().ordinal(), x.from, x.target, x.start, x.days, x.path, x.sure));
            } else {
                v.plans.add(new PowerSnapshot.Plan(x.entry, "", "power.fate." + x.fate.name().toLowerCase(java.util.Locale.ROOT), SealBook.fateName(c, s, x.fate, x.subject), 0, 0, 0, x.start, x.days, 0, true));
            }
        }
        for (String id : s.magnates.bids.keySet()) {
            fate(v, c, s, SealBook.Fate.BID_WIN, id, "");
            fate(v, c, s, SealBook.Fate.BID_LOSE, id, "");
        }
        for (MagnateBook.Magnate m : s.magnates.active()) {
            for (MagnateBook.Move x : MagnateBook.Move.values()) fate(v, c, s, SealBook.Fate.MOVE, m.id + "|" + x, Words.key("power.move." + x.name().toLowerCase(java.util.Locale.ROOT)));
            fate(v, c, s, SealBook.Fate.BANKRUPT, m.id, "");
        }
        for (NpcFirm f : c.npc().activeFirms()) fate(v, c, s, SealBook.Fate.CRASH, f.id(), "");
        for (Loan l : s.finance().credit.loans) {
            if (l.status != Loan.ACTIVE) continue;
            fate(v, c, s, SealBook.Fate.REPAY, Long.toString(l.id), Words.money(l.left));
            fate(v, c, s, SealBook.Fate.DEFAULT, Long.toString(l.id), Words.money(l.left));
        }
        List<SealBook.Entry> log = s.seal.log;
        for (int i = log.size() - 1; i >= Math.max(0, log.size() - LOG_SHOWN); i--) v.log.add(log.get(i));
        v.secrets.addAll(SealBook.secrets(c, s));
        for (NpcBank b : c.npc().banks()) v.ownBank |= b.active() && b.isPlayer() && b.owner().equals(p.getUUID().toString());
    }

    private static void fate(PowerSnapshot.View v, Ctx c, PowerState s, SealBook.Fate f, String subject, String note) {
        String name = SealBook.fateName(c, s, f, subject);
        if (!name.isEmpty()) v.fates.add(new PowerSnapshot.Fate(f.ordinal(), subject, name, note));
    }
}
