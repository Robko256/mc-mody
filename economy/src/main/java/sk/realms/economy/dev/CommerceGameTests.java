package sk.realms.economy.dev;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.commerce.CommerceState;
import sk.realms.economy.commerce.ForwardBook;
import sk.realms.economy.commerce.PlaceBook;
import sk.realms.economy.commerce.ShopBook;
import sk.realms.economy.content.CommerceContent;
import sk.realms.economy.content.CommercePanel;
import sk.realms.economy.content.PanelBlock;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.menu.CommerceMenu;
import sk.realms.economy.net.CommerceRequest;
import sk.realms.economy.world.CommerceSavedData;
import sk.realms.economy.world.CommerceService;
import sk.realms.economy.world.EconomyClock;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.guide.Guide;
import sk.realms.economy.world.GuideTrack;
import sk.realms.economy.world.HubService;
import sk.realms.economy.world.MarketService;

/** GameTesty míľnika 3: predajňa, trhovisko so stánkom, dodávka vopred, zmluvný stôl, bloky a uloženie. */
public final class CommerceGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsEconomy.MODID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHOP = TESTS.register("commerce_shop", () -> CommerceGameTests::shop);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CLOSE = TESTS.register("commerce_close", () -> CommerceGameTests::close);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLACE = TESTS.register("commerce_marketplace", () -> CommerceGameTests::marketplace);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FORWARD = TESTS.register("commerce_forward", () -> CommerceGameTests::forward);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DEAL = TESTS.register("commerce_deal", () -> CommerceGameTests::deal);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PATH = TESTS.register("guide_path", () -> CommerceGameTests::path);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HUB = TESTS.register("hub_away", () -> CommerceGameTests::hub);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CLOCK = TESTS.register("clock_sleep", () -> CommerceGameTests::clock);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BLOCKS = TESTS.register("commerce_blocks", () -> CommerceGameTests::blocks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SAVE = TESTS.register("commerce_save_reload", () -> CommerceGameTests::saveReload);

    private static final BlockPos AT = new BlockPos(1, 1, 1);
    private static final String BREAD = "minecraft:bread";

    private CommerceGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper helper, long money) {
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(AT);
        p.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() - 2.5);
        Account acc = EconomyService.account(p);
        if (money > 0) eco(helper).ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, acc.id(), money)), "test", null, EconomyService.day(server(helper)), 0);
        return p;
    }

    private static MinecraftServer server(GameTestHelper helper) { return helper.getLevel().getServer(); }
    private static EconomyState eco(GameTestHelper helper) { return EconomyService.state(server(helper)); }
    private static CommerceState state(GameTestHelper helper) { return CommerceService.state(server(helper)); }

    private static void build(GameTestHelper helper, PanelBlock block) {
        BlockPos pos = helper.absolutePos(AT);
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-1, 0, 0), pos.offset(1, 2, 0))) helper.getLevel().setBlock(q, Blocks.AIR.defaultBlockState(), 2 | 16);
        PanelBlock.placeAt(helper.getLevel(), block, pos, Direction.NORTH);
    }

    private static CommerceMenu open(GameTestHelper helper, ServerPlayer p, CommerceMenu.Kind kind) {
        CommerceMenu.open(p, kind, helper.getLevel(), helper.absolutePos(AT));
        if (!(p.containerMenu instanceof CommerceMenu menu)) throw helper.assertionException("Okno " + kind + " sa neotvorilo");
        return menu;
    }

    private static boolean act(CommerceMenu menu, ServerPlayer p, int action, String id, int a, int b, long amount) {
        menu.handle(p, new CommerceRequest(menu.containerId, action, id, a, b, amount));
        return menu.lastOutcome() != null && menu.lastOutcome().ok();
    }

    private static void ok(GameTestHelper helper, CommerceMenu menu, ServerPlayer p, int action, String id, int a, int b, long amount) {
        helper.assertTrue(act(menu, p, action, id, a, b, amount), "Akcia " + action + " má prejsť: " + (menu.lastOutcome() == null ? "null" : menu.lastOutcome().messageKey()));
    }

    private static Company found(GameTestHelper helper, ServerPlayer p, String name, CompanyType type) {
        String account = EconomyService.account(p).id();
        var r = eco(helper).companies().found(new FoundingRequest(name + " " + p.getUUID().toString().substring(0, 6), type, LegalForm.SINGLE_MEMBER_LLC, OwnerKind.PLAYER, p.getUUID().toString(), account, 30_000,
                "city", "city", "commerce-gt-" + name + p.getUUID()), EconomyService.day(server(helper)), 0);
        if (r.company() == null) throw helper.assertionException("Firma " + name + " nevznikla: " + r.refusal());
        return r.company();
    }

    /** Nový podnik začína s prvým tovarom; test si pult vyprázdni, aby počty sedeli. */
    private static ShopBook.Shop bare(GameTestHelper helper, Company co) {
        ShopBook.Shop s = state(helper).shops.shops.get(co.id());
        helper.assertTrue(s != null && !s.lines.isEmpty() && s.lines.stream().allMatch(l -> l.stock + l.bulk > 0 && l.price > 0), "Pult sám patrí jedinému podniku a má prvý tovar");
        for (ShopBook.Line l : s.lines) l.stock = l.bulk = l.refill = 0;
        return s;
    }

    private static void ledger(GameTestHelper helper) { helper.assertTrue(eco(helper).ledger().checksum() == 0, "Kniha musí sedieť"); }

    /** Tovar ide z inventára na pult, cudzí hráč ho kúpi, kusy ani peniaze nepribudnú. */
    private static void shop(GameTestHelper helper) {
        ServerPlayer p = player(helper, 50_000);
        ServerPlayer guest = player(helper, 1_000);
        Company co = found(helper, p, "Pekáreň", CompanyType.BAKERY);
        build(helper, CommerceContent.SHOP_COUNTER.get());
        CommerceMenu menu = open(helper, p, CommerceMenu.Kind.SHOP);
        CommerceMenu foreign = open(helper, guest, CommerceMenu.Kind.SHOP);
        helper.assertTrue(!act(foreign, guest, CommerceRequest.OPEN_SHOP, co.id(), 0, 0, 0), "Cudziu firmu otvoriť nejde");
        bare(helper, co);
        helper.assertTrue(!act(menu, p, CommerceRequest.PUT, BREAD, 0, 0, 5), "Bez tovaru sa na pult nič nedá");
        p.getInventory().add(new ItemStack(Items.BREAD, 20));
        ok(helper, menu, p, CommerceRequest.PUT, BREAD, 0, 0, 15);
        helper.assertTrue(MarketService.countInInventory(p, Items.BREAD) == 5, "Z inventára odíde 15 kusov");
        ok(helper, menu, p, CommerceRequest.PRICE, BREAD, 0, 0, 9);
        helper.assertTrue(!act(foreign, guest, CommerceRequest.TAKE, BREAD, 0, 0, 5), "Cudzí hráč z pultu brať nesmie");
        long before = eco(helper).ledger().balance(co.accountId());
        ok(helper, foreign, guest, CommerceRequest.BUY, BREAD, 0, 0, 4);
        helper.assertTrue(MarketService.countInInventory(guest, Items.BREAD) == 4 && eco(helper).ledger().balance(co.accountId()) == before + 36, "Nákup za 36 € má sedieť");
        helper.assertTrue(!act(foreign, guest, CommerceRequest.BUY, BREAD, 0, 0, 12), "Viac, než je na pulte, sa kúpiť nedá");
        ok(helper, menu, p, CommerceRequest.TAKE, BREAD, 0, 0, 64);
        helper.assertTrue(MarketService.countInInventory(p, Items.BREAD) == 16, "Späť príde zvyšných 11 kusov");
        ShopBook.Shop s = state(helper).shops.shops.get(co.id());
        helper.assertTrue(s.line(BREAD) != null && s.line(BREAD).stock == 0, "Pult je prázdny");
        // Vlastný plagát: prvý klik na tabuľu len povie cenu, druhý ho kúpi z účtu firmy a visí 7 dní.
        BlockPos board = helper.absolutePos(new BlockPos(1, 2, 1));
        long day = sk.realms.economy.world.EconomyService.day(helper.getLevel().getServer()), firm = eco(helper).ledger().balance(co.accountId());
        sk.realms.economy.content.PanelBlock.placeAt(helper.getLevel(), sk.realms.economy.content.PowerContent.POSTER_BOARD.get(), board, net.minecraft.core.Direction.NORTH);
        sk.realms.economy.world.PowerService.aboutBoard(p, helper.getLevel(), board);
        helper.assertTrue(s.posterUntil == 0 && eco(helper).ledger().balance(co.accountId()) == firm, "Prvý klik plagát nekúpi");
        sk.realms.economy.world.PowerService.aboutBoard(p, helper.getLevel(), board);
        helper.assertTrue(s.posterUntil == day + ShopBook.POSTER_DAYS && eco(helper).ledger().balance(co.accountId()) < firm, "Druhý klik plagát kúpi: visí do " + s.posterUntil + ", firma " + firm + " -> " + eco(helper).ledger().balance(co.accountId()));
        helper.assertTrue(helper.getLevel().getBlockEntity(board) instanceof sk.realms.economy.content.PowerBlockEntity b && sk.realms.economy.world.PowerService.Sign.parse(b.text()).items.getFirst().equals("poster_shop|" + co.name() + "|" + BREAD),
                "Plagát predajne visí na tabuli hneď po kúpe");
        long paid = eco(helper).ledger().balance(co.accountId());
        sk.realms.economy.world.PowerService.aboutBoard(p, helper.getLevel(), board);
        sk.realms.economy.world.PowerService.aboutBoard(p, helper.getLevel(), board);
        helper.assertTrue(eco(helper).ledger().balance(co.accountId()) == paid, "Kým plagát visí, druhý sa nekúpi");
        ledger(helper);
        helper.succeed();
    }

    /** Zatvorenie podniku: s tovarom na pulte aj s úverom, vlastný tovar sa vráti, pult je hneď voľný a budova čaká na ďalší podnik. */
    private static void close(GameTestHelper helper) {
        ServerPlayer p = player(helper, 50_000), guest = player(helper, 0);
        Company co = found(helper, p, "Koniec", CompanyType.BAKERY);
        build(helper, CommerceContent.SHOP_COUNTER.get());
        CommerceMenu menu = open(helper, p, CommerceMenu.Kind.SHOP);
        p.getInventory().add(new ItemStack(Items.BREAD, 20));
        ok(helper, menu, p, CommerceRequest.PUT, BREAD, 0, 0, 20);
        ShopBook.Shop s = state(helper).shops.shops.get(co.id());
        helper.assertTrue(s.stock() > 20 && MarketService.countInInventory(p, Items.BREAD) == 0, "Na pulte je prvý aj vlastný tovar");
        CommerceMenu foreign = open(helper, guest, CommerceMenu.Kind.SHOP);
        helper.assertTrue(!act(foreign, guest, CommerceRequest.CLOSE, "", 0, 0, 0), "Cudzí hráč podnik nezatvorí");
        long day = EconomyService.day(server(helper));
        String owner = p.getUUID().toString();
        eco(helper).market().addToWarehouse(owner, "minecraft:wheat", 300);
        var c = sk.realms.economy.world.FinanceService.ctx(server(helper));
        var credit = sk.realms.economy.world.FinanceService.state(server(helper)).credit;
        var loan = credit.take(c, co.accountId(), owner, "city", 200, 4, sk.realms.economy.finance.Loan.GOODS, "minecraft:wheat", 300);
        helper.assertTrue(loan.ok() && credit.debt(co.accountId()) > 0, "Úver: " + loan.refusal());
        ok(helper, menu, p, CommerceRequest.CLOSE, "", 0, 0, 0);
        helper.assertTrue(!eco(helper).companies().company(co.id()).orElseThrow().active(), "Podnik sa s tovarom na pulte nezatvoril");
        helper.assertTrue(credit.debt(co.accountId()) == 0 && EconomyService.account(p).balance() > 0, "Úver sa nedoplatil");
        helper.assertTrue(MarketService.countInInventory(p, Items.BREAD) == 20, "Vlastný tovar sa nevrátil: " + MarketService.countInInventory(p, Items.BREAD));
        helper.assertTrue(!state(helper).shops.shops.containsKey(co.id()) && eco(helper).companies().employees(co.id()).isEmpty(), "Po podniku ostal pult alebo ľudia");
        // Na tom istom pulte sa dá hneď otvoriť ďalší, aj keď ten starý zatvoril krach a pult po ňom ostal obsadený.
        Company next = found(helper, p, "Druhy", CompanyType.TAVERN);
        open(helper, p, CommerceMenu.Kind.SHOP);
        helper.assertTrue(state(helper).shops.shops.get(next.id()).places.size() == 1, "Pult po zatvorenom podniku nie je voľný");
        eco(helper).companies().close(next.id(), EconomyService.account(p).id(), day, 0);
        Company third = found(helper, p, "Treti", CompanyType.BAKERY);
        open(helper, p, CommerceMenu.Kind.SHOP);
        helper.assertTrue(state(helper).shops.shops.get(third.id()) != null, "Pult po krachu nie je voľný");
        helper.assertTrue(sk.realms.economy.world.CompanyService.close(p, third.id(), false).ok(), "Tretí podnik sa nezatvoril");
        ledger(helper);
        helper.succeed();
    }

    /** Ďalší krok: nový hráč má pred sebou prvé peniaze, firma je zamknutá; cesty sa odomykajú a krok vie otvoriť svoje okno. */
    private static void path(GameTestHelper helper) {
        ServerPlayer p = player(helper, 0);
        GuideTrack.Now n = GuideTrack.now(p);
        helper.assertTrue(n != null && n.chapter().key().equals("realms_economy.guide.start") && n.step().key().equals("money"), "Nový hráč má začať prvými peniazmi");
        Guide.Chapter firm = Guide.chapter("realms_economy.guide.firm"), big = Guide.chapter("realms_economy.guide.big");
        helper.assertTrue(!Guide.unlocked(firm, p) && !Guide.unlocked(big, p), "Firma a veľké podniky sú na začiatku zamknuté");
        GuideTrack.choose(p, firm.key());
        helper.assertTrue(GuideTrack.chosen(p).equals(firm.key()) && GuideTrack.now(p).chapter() == firm, "Hráč si vyberie aj cestu, ktorú by mu hra ešte neponúkla");
        GuideTrack.mark(p, firm.key() + "|found");
        helper.assertTrue(GuideTrack.now(p).step().key().equals("shop") && Guide.look(firm, firm.steps().getFirst(), p) == Guide.MINE, "Krok odškrtnutý hráčom je hotový");
        GuideTrack.mark(p, firm.key() + "|found");
        helper.assertTrue(GuideTrack.now(p).step().key().equals("found"), "Odškrtnutie sa dá zrušiť");
        GuideTrack.choose(p, "");
        HubService.open(p, HubService.Target.PIN.ordinal(), "market.city");
        helper.assertTrue(HubService.view(p).pins.equals(List.of("market.city")), "Stránka sa dá pripnúť");
        for (int i = 0; i < 6; i++) HubService.open(p, HubService.Target.PIN.ordinal(), "x" + i);
        helper.assertTrue(HubService.view(p).pins.size() == HubService.MAX_PINS && !HubService.view(p).pins.contains("market.city"), "Najviac päť pripnutých, najstaršia odíde");
        sk.realms.economy.net.PurseHud purse = sk.realms.economy.world.PurseService.of(p);
        helper.assertTrue(purse.balance() == EconomyService.account(p).balance() && purse.today() == 0, "Peniaze na obrazovke sú zostatok účtu");
        var view = HubService.view(p);
        helper.assertTrue(view.paths.size() >= 4 && view.paths.get(1).locked() && view.tracked.equals("realms_economy.guide.start"), "Zápisník ukazuje cesty a zámky");
        eco(helper).ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, EconomyService.account(p).id(), 50_000)), "test", null, EconomyService.day(server(helper)), 0);
        helper.assertTrue(sk.realms.economy.world.PurseService.of(p).today() == 50_000, "Dnešná zmena je príjem");
        n = GuideTrack.now(p);
        helper.assertTrue(n.step().key().equals("card") && n.step().open() != null && Guide.unlocked(firm, p), "Po prvých peniazoch ide karta a odomkne sa firma");
        GuideTrack.choose(p, firm.key());
        n = GuideTrack.now(p);
        helper.assertTrue(n.chapter() == firm && n.step().key().equals("found"), "Zvolená cesta má prednosť");
        GuideTrack.act(p, firm.key());
        helper.assertTrue(p.containerMenu instanceof CommerceMenu m && m.kind() == CommerceMenu.Kind.OPEN, "Krok Otvor podnik otvorí výber podnikov");
        p.closeContainer();
        Company co = found(helper, p, "Cesta", CompanyType.BAKERY);
        n = GuideTrack.now(p);
        helper.assertTrue(n.step().key().equals("shop") && n.done() == 1 && n.all() == 6, "Po založení je na rade predajňa");
        build(helper, CommerceContent.SHOP_COUNTER.get());
        CommerceMenu near = open(helper, p, CommerceMenu.Kind.SHOP);
        bare(helper, co);
        var desks = sk.realms.economy.world.HubService.view(p).desks;
        helper.assertTrue(desks.size() == 1 && desks.getFirst().report().tips().getFirst().key().equals("empty"), "Prázdny pult je prvá rada v hlavnom menu");
        sk.realms.economy.world.HubService.open(p, sk.realms.economy.world.HubService.Target.ADVICE.ordinal(), "0|" + co.id() + "|empty");
        helper.assertTrue(p.containerMenu instanceof CommerceMenu, "Rada otvorí okno predajne");
        p.closeContainer();
        n = GuideTrack.now(p);
        helper.assertTrue(n.step().key().equals("price") && helper.absolutePos(AT).equals(GuideTrack.place(n.step(), p)), "Cena: hra ukáže pult podniku");
        p.getInventory().add(new ItemStack(Items.BREAD, 4));
        near = open(helper, p, CommerceMenu.Kind.SHOP);
        ok(helper, near, p, CommerceRequest.PUT, BREAD, 0, 0, 4);
        ok(helper, near, p, CommerceRequest.PRICE, BREAD, 0, 0, 9);
        helper.assertTrue(GuideTrack.now(p).step().key().equals("evening"), "Po vlastnej cene je na rade večerný pokus");
        helper.assertTrue(HubService.alerts(p).isEmpty(), "S tovarom na pulte nič nehorí");
        ok(helper, near, p, CommerceRequest.TAKE, BREAD, 0, 0, 4);
        p.closeContainer();
        var alerts = HubService.alerts(p);
        helper.assertTrue(alerts.size() == 1 && alerts.getFirst().key().equals("empty") && HubService.view(p).firms.getFirst().alert().equals("empty"), "Prázdny pult hra ohlási");
        GuideTrack.hide(p, true);
        helper.assertTrue(GuideTrack.hidden(p) && !HubService.view(p).hud, "Pás sa dá vypnúť");
        ledger(helper);
        helper.succeed();
    }

    /** Zo zápisníka majiteľ riadi predajňu z diaľky, tovar z rúk ostáva pri pulte a cudzí hráč sa k nej nedostane. */
    private static void hub(GameTestHelper helper) {
        ServerPlayer p = player(helper, 50_000);
        ServerPlayer guest = player(helper, 0);
        Company co = found(helper, p, "Diaľka", CompanyType.BAKERY);
        build(helper, CommerceContent.SHOP_COUNTER.get());
        p.getInventory().add(new ItemStack(Items.BREAD, 20));
        CommerceMenu near = open(helper, p, CommerceMenu.Kind.SHOP);
        bare(helper, co);
        ok(helper, near, p, CommerceRequest.PUT, BREAD, 0, 0, 10);
        p.closeContainer();
        p.setPos(p.getX() + 500, p.getY(), p.getZ());
        HubService.open(guest, HubService.Target.SHOP.ordinal(), co.id());
        helper.assertTrue(guest.containerMenu == guest.inventoryMenu, "Cudziu predajňu zo zápisníka otvoriť nejde");
        HubService.open(p, HubService.Target.SHOP.ordinal(), co.id());
        if (!(p.containerMenu instanceof CommerceMenu away)) throw helper.assertionException("Predajňa sa zo zápisníka neotvorila");
        ok(helper, away, p, CommerceRequest.PRICE, BREAD, 0, 0, 7);
        helper.assertTrue(state(helper).shops.shops.get(co.id()).line(BREAD).price == 7, "Cena sa zmenila na diaľku");
        helper.assertTrue(!act(away, p, CommerceRequest.PUT, BREAD, 0, 0, 5) && !act(away, p, CommerceRequest.TAKE, BREAD, 0, 0, 5), "Tovar z rúk len pri pulte");
        for (HubService.Target t : List.of(HubService.Target.FIRM, HubService.Target.CARD, HubService.Target.LOANS, HubService.Target.TRADE, HubService.Target.OPEN, HubService.Target.EVENING, HubService.Target.HUB)) {
            p.closeContainer();
            HubService.open(p, t.ordinal(), t == HubService.Target.FIRM ? co.id() : "");
            helper.assertTrue(p.containerMenu != p.inventoryMenu && p.containerMenu.stillValid(p), "Okno " + t + " sa má otvoriť a ostať otvorené");
        }
        p.closeContainer();
        HubService.open(p, HubService.Target.EXCHANGE.ordinal(), "");
        helper.assertTrue(p.containerMenu != p.inventoryMenu, "Burza sa z hlavného menu otvorí aj bez maklérskej knihy");
        p.closeContainer();
        ledger(helper);
        helper.succeed();
    }

    /** Prespaný čas sa pripočíta k ekonomike, /time nie. Všetko sa vráti v tom istom tiku, aby sa deň ostatným testom neposunul. */
    private static void clock(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        var world = server.overworld();
        var clocks = server.clockManager();
        var clock = world.dimensionType().defaultClock().orElseThrow();
        long before = EconomyService.time(server), day = EconomyService.day(server);
        clocks.addTicks(clock, 5_000);
        EconomyClock.tick(server);
        helper.assertTrue(EconomyService.time(server) == before, "Príkaz /time ekonomiku neposúva");
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.level.SleepFinishedTimeEvent(world,
                new net.neoforged.neoforge.common.util.ClockAdjustment.Marker(net.minecraft.world.clock.ClockTimeMarkers.WAKE_UP_FROM_SLEEP)));
        clocks.addTicks(clock, 11_000);
        EconomyClock.tick(server);
        long slept = EconomyService.time(server) - before;
        EconomyClock.get(server).skip(24_000);
        long next = EconomyService.day(server);
        EconomyClock.get(server).skip(-24_000 - slept);
        clocks.addTicks(clock, -16_000);
        helper.assertTrue(slept == 11_000, "Noc má posunúť ekonomiku o 11 000 tikov, je " + slept);
        helper.assertTrue(next > day && EconomyService.time(server) == before, "Pretočený deň je celý deň");
        helper.succeed();
    }

    /** Stánok v dosahu patrí trhovisku, pravidlá mení len majiteľ a po zbúraní brány trhovisko zanikne. */
    private static void marketplace(GameTestHelper helper) {
        ServerPlayer p = player(helper, 50_000);
        ServerPlayer guest = player(helper, 0);
        Company co = found(helper, p, "Trh", CompanyType.MARKETPLACE);
        build(helper, CommerceContent.MARKET_GATE.get());
        CommerceMenu menu = open(helper, p, CommerceMenu.Kind.MARKETPLACE);
        ok(helper, menu, p, CommerceRequest.OPEN_PLACE, co.id(), 0, 0, 0);
        ok(helper, menu, p, CommerceRequest.FEE, "", 0, 0, 250);
        helper.assertTrue(!act(menu, p, CommerceRequest.FEE, "", 0, 0, 20_000), "Poplatok nad 100 % neprejde");
        CommerceMenu foreign = open(helper, guest, CommerceMenu.Kind.MARKETPLACE);
        helper.assertTrue(!act(foreign, guest, CommerceRequest.FEE, "", 0, 0, 0), "Cudzí hráč pravidlá nemení");
        BlockPos stall = helper.absolutePos(new BlockPos(4, 1, 1));
        CommerceService.touchStall(helper.getLevel(), stall, guest.getUUID().toString(), "Hosť");
        String where = CommerceService.key(helper.getLevel(), stall);
        PlaceBook.Place place = CommerceService.placeOfStall(server(helper), where);
        helper.assertTrue(place != null && place.company.equals(co.id()) && place.feeBps == 250, "Stánok patrí k bráne vo svojom okolí");
        CommerceService.removeStall(helper.getLevel(), stall);
        helper.assertTrue(CommerceService.placeOfStall(server(helper), where) == null, "Zbúraný stánok sa odhlási");
        BlockPos gate = helper.absolutePos(AT);
        helper.getLevel().getBlockState(gate).getBlock().playerWillDestroy(helper.getLevel(), gate, helper.getLevel().getBlockState(gate), p);
        helper.getLevel().setBlock(gate, Blocks.AIR.defaultBlockState(), 3);
        helper.assertTrue(state(helper).places.at(CommerceService.key(helper.getLevel(), gate)) == null, "Bez brány trhovisko nie je");
        helper.succeed();
    }

    /** Dopyt, podpis a dodanie medzi dvoma hráčmi: zálohy sa vrátia, tovar a peniaze sa vymenia raz. */
    private static void forward(GameTestHelper helper) {
        ServerPlayer buyer = player(helper, 10_000), seller = player(helper, 10_000);
        String iron = "minecraft:iron_ingot";
        build(helper, CommerceContent.SHOP_COUNTER.get());
        CommerceMenu b = open(helper, buyer, CommerceMenu.Kind.FORWARD), s = open(helper, seller, CommerceMenu.Kind.FORWARD);
        ok(helper, b, buyer, CommerceRequest.POST, iron, 3, 100, 15);
        ForwardBook.Contract k = state(helper).forwards.contracts.stream().filter(x -> x.buyer.equals(buyer.getUUID().toString())).findFirst().orElseThrow();
        helper.assertTrue(k.deposit == 150 && EconomyService.account(buyer).balance() == 9_850, "Kupujúci zloží zálohu 10 %");
        helper.assertTrue(!act(b, buyer, CommerceRequest.SIGN, "", 0, 0, k.id), "Vlastný dopyt sa podpísať nedá");
        ok(helper, s, seller, CommerceRequest.SIGN, "", 0, 0, k.id);
        helper.assertTrue(!act(s, seller, CommerceRequest.DELIVER, "", 0, 0, k.id), "Bez tovaru v sklade sa nedodá");
        eco(helper).market().addToWarehouse(seller.getUUID().toString(), iron, 100);
        ok(helper, s, seller, CommerceRequest.DELIVER, "", 0, 0, k.id);
        helper.assertTrue(!act(s, seller, CommerceRequest.DELIVER, "", 0, 0, k.id), "Druhýkrát sa dodať nedá");
        helper.assertTrue(EconomyService.account(buyer).balance() == 8_500 && EconomyService.account(seller).balance() == 11_500, "Zaplatí sa presne 1 500 €");
        helper.assertTrue(eco(helper).market().warehouseOf(buyer.getUUID().toString(), iron) == 100 && eco(helper).market().warehouseOf(seller.getUUID().toString(), iron) == 0, "Tovar zmení majiteľa");
        helper.assertTrue(state(helper).forwards.escrowOwed() == eco(helper).ledger().balance(ForwardBook.ESCROW), "Zálohy v knihe sedia");
        ledger(helper);
        helper.succeed();
    }

    /** Firma a tovar za peniaze; zmena ponuky po pečati druhú stranu nechytí do pasce. */
    private static void deal(GameTestHelper helper) {
        ServerPlayer a = player(helper, 50_000), b = player(helper, 50_000);
        Company co = found(helper, a, "Dielňa", CompanyType.WORKSHOP);
        eco(helper).market().addToWarehouse(a.getUUID().toString(), "minecraft:coal", 64);
        build(helper, CommerceContent.CONTRACT_TABLE.get());
        CommerceMenu ma = open(helper, a, CommerceMenu.Kind.DEAL), mb = open(helper, b, CommerceMenu.Kind.DEAL);
        ServerPlayer third = player(helper, 100);
        CommerceMenu mc = open(helper, third, CommerceMenu.Kind.DEAL);
        helper.assertTrue(!act(mc, third, CommerceRequest.MONEY, "", 0, 0, 10), "Tretí hráč k stolu nesadne");
        long wasA = EconomyService.account(a).balance(), wasB = EconomyService.account(b).balance();
        ok(helper, ma, a, CommerceRequest.FIRM, co.id(), 1, 0, 0);
        ok(helper, ma, a, CommerceRequest.GOOD, "minecraft:coal", 0, 0, 64);
        ok(helper, mb, b, CommerceRequest.MONEY, "", 0, 0, 12_000);
        ok(helper, mb, b, CommerceRequest.SEAL, "", 0, 0, 0);
        ok(helper, ma, a, CommerceRequest.GOOD, "minecraft:coal", 0, 0, 0);
        ok(helper, ma, a, CommerceRequest.SEAL, "", 0, 0, 0);
        helper.assertTrue(EconomyService.account(b).balance() == wasB, "Zmena ponuky zruší obe pečate");
        ok(helper, ma, a, CommerceRequest.GOOD, "minecraft:coal", 0, 0, 64);
        ok(helper, ma, a, CommerceRequest.SEAL, "", 0, 0, 0);
        ok(helper, mb, b, CommerceRequest.SEAL, "", 0, 0, 0);
        helper.assertTrue(EconomyService.account(a).balance() == wasA + 12_000 && EconomyService.account(b).balance() == wasB - 12_000, "Peniaze prejdú naraz");
        helper.assertTrue(eco(helper).companies().company(co.id()).orElseThrow().owner().equals(b.getUUID().toString()), "Firma má nového majiteľa");
        helper.assertTrue(eco(helper).market().warehouseOf(b.getUUID().toString(), "minecraft:coal") == 64, "Uhlie je v sklade kupujúceho");
        ledger(helper);
        helper.succeed();
    }

    /** Veľké bloky sa postavia celé a rozbitím jednej časti zmiznú. */
    private static void blocks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = player(helper, 0);
        int x = 2;
        for (CommercePanel b : List.<CommercePanel>of(CommerceContent.SHOP_COUNTER.get(), CommerceContent.MARKET_GATE.get(), CommerceContent.CONTRACT_TABLE.get())) {
            BlockPos o = helper.absolutePos(new BlockPos(x, 2, 40));
            PanelBlock.placeAt(level, b, o, Direction.SOUTH);
            for (int i = 0; i < b.parts(); i++) helper.assertTrue(level.getBlockState(b.pos(o, Direction.SOUTH, i)).is(b), b + " chýba časť " + i);
            BlockPos last = b.pos(o, Direction.SOUTH, b.parts() - 1);
            level.getBlockState(last).getBlock().playerWillDestroy(level, last, level.getBlockState(last), p);
            level.setBlock(last, Blocks.AIR.defaultBlockState(), 3);
            for (int i = 0; i < b.parts(); i++) helper.assertTrue(level.getBlockState(b.pos(o, Direction.SOUTH, i)).isAir(), b + " ostala časť " + i);
            x += 5;
        }
        helper.succeed();
    }

    private static void saveReload(GameTestHelper helper) {
        ServerPlayer p = player(helper, 50_000);
        Company co = found(helper, p, "Krám", CompanyType.SHOP);
        build(helper, CommerceContent.SHOP_COUNTER.get());
        CommerceMenu menu = open(helper, p, CommerceMenu.Kind.SHOP);
        bare(helper, co);
        p.getInventory().add(new ItemStack(Items.BREAD, 10));
        ok(helper, menu, p, CommerceRequest.PUT, BREAD, 0, 0, 10);
        ok(helper, menu, p, CommerceRequest.MATERIALS, "", 2, 0, 0);
        var tag = CommerceSavedData.TYPE.codec().encodeStart(NbtOps.INSTANCE, CommerceSavedData.get(server(helper))).getOrThrow();
        helper.assertTrue(tag instanceof CompoundTag, "Uložené dáta majú byť NBT");
        CommerceState back = CommerceSavedData.TYPE.codec().parse(NbtOps.INSTANCE, tag).getOrThrow().state();
        ShopBook.Shop s = back.shops.shops.get(co.id());
        helper.assertTrue(s != null && s.materials == 2 && s.line(BREAD).stock == 10 && s.places.contains(menu.where()), "Predajňa sa má po načítaní zhodovať");
        helper.succeed();
    }
}
