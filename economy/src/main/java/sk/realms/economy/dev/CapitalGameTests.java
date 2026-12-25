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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.capital.BondBook;
import sk.realms.economy.capital.CapitalState;
import sk.realms.economy.capital.EquityBook;
import sk.realms.economy.capital.FundBook;
import sk.realms.economy.capital.InfraBook;
import sk.realms.economy.capital.LenderBook;
import sk.realms.economy.capital.TraceBook;
import sk.realms.economy.content.CapitalBlockEntity;
import sk.realms.economy.content.CapitalContent;
import sk.realms.economy.content.CapitalPanel;
import sk.realms.economy.content.PanelBlock;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.menu.CapitalMenu;
import sk.realms.economy.menu.ExchangeMenu;
import sk.realms.economy.net.CapitalRequest;
import sk.realms.economy.world.CapitalSavedData;
import sk.realms.economy.world.CapitalService;
import sk.realms.economy.world.EconomyService;

/** GameTesty míľnika 5: bloky, veľký fond, pôžička v nebankovke, dlhopis, pečať na dverách a uloženie. */
public final class CapitalGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsEconomy.MODID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BLOCKS = TESTS.register("capital_blocks", () -> CapitalGameTests::blocks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FUND = TESTS.register("capital_fund", () -> CapitalGameTests::fund);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LOAN = TESTS.register("capital_loan", () -> CapitalGameTests::loan);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BONDS = TESTS.register("capital_bonds", () -> CapitalGameTests::bonds);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL = TESTS.register("capital_seal", () -> CapitalGameTests::seal);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SAVE = TESTS.register("capital_save_reload", () -> CapitalGameTests::saveReload);

    private static final BlockPos AT = new BlockPos(1, 1, 1);

    private CapitalGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper helper, long money) {
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(AT);
        p.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() - 2.5);
        String account = EconomyService.account(p).id();
        if (money > 0) eco(helper).ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, account, money)), "test", null, day(helper), 0);
        return p;
    }

    private static MinecraftServer server(GameTestHelper helper) { return helper.getLevel().getServer(); }
    private static EconomyState eco(GameTestHelper helper) { return EconomyService.state(server(helper)); }
    private static CapitalState state(GameTestHelper helper) { return CapitalService.state(server(helper)); }
    private static long day(GameTestHelper helper) { return EconomyService.day(server(helper)); }
    private static void ledger(GameTestHelper helper) { helper.assertTrue(eco(helper).ledger().checksum() == 0, "Kniha musí sedieť"); }

    private static void build(GameTestHelper helper, PanelBlock block) {
        BlockPos pos = helper.absolutePos(AT);
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-2, 0, 0), pos.offset(2, 5, 0))) helper.getLevel().setBlock(q, Blocks.AIR.defaultBlockState(), 2 | 16);
        PanelBlock.placeAt(helper.getLevel(), block, pos, Direction.NORTH);
    }

    /** Otvorí blok tak, ako ho otvorí hráč kliknutím. */
    private static CapitalMenu open(GameTestHelper helper, ServerPlayer p, CapitalMenu.Kind kind) {
        CapitalService.open(p, helper.getLevel(), helper.absolutePos(AT));
        if (!(p.containerMenu instanceof CapitalMenu menu)) throw helper.assertionException("Okno " + kind + " sa neotvorilo");
        helper.assertTrue(menu.kind() == kind, "Čaká sa " + kind + ", otvorilo sa " + menu.kind());
        return menu;
    }

    private static boolean act(CapitalMenu menu, ServerPlayer p, int action, String id, int a, int b, long amount) {
        menu.handle(p, new CapitalRequest(menu.containerId, action, id, a, b, amount));
        return menu.lastOutcome() != null && menu.lastOutcome().ok();
    }

    private static void ok(GameTestHelper helper, CapitalMenu menu, ServerPlayer p, int action, String id, int a, int b, long amount) {
        helper.assertTrue(act(menu, p, action, id, a, b, amount), "Akcia " + action + " má prejsť: " + (menu.lastOutcome() == null ? "null" : menu.lastOutcome().messageKey()));
    }

    private static Company found(GameTestHelper helper, ServerPlayer p, String name, CompanyType type, long capital) {
        // Imanie a zápis sú v násobkoch mzdy mesta (trojnásobok súm, na ktoré sú testy písané); rozdiel hráč dostane navyše.
        give(helper, EconomyService.account(p).id(), capital * 2 + eco(helper).companies().rules().registryFee() * 2 / 3);
        var r = eco(helper).companies().found(new FoundingRequest(name + " " + p.getUUID().toString().substring(0, 6), type, LegalForm.LLC, OwnerKind.PLAYER, p.getUUID().toString(),
                EconomyService.account(p).id(), capital * 3, "city", "city", "capital-gt-" + name + p.getUUID()), day(helper), 0);
        if (r.company() == null) throw helper.assertionException("Firma " + name + " nevznikla: " + r.refusal());
        return r.company();
    }

    private static void give(GameTestHelper helper, String account, long money) {
        eco(helper).ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, account, money)), "test", null, day(helper), 0);
    }

    /** Veľké bloky sa postavia celé a rozbitím jednej časti zmiznú. */
    private static void blocks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = player(helper, 0);
        int x = 4;
        for (CapitalPanel b : List.<CapitalPanel>of(CapitalContent.HOURGLASS.get(), CapitalContent.SCALES.get(), CapitalContent.TOLL_GATE.get(), CapitalContent.OFFICE_DESK.get())) {
            BlockPos o = helper.absolutePos(new BlockPos(x, 2, 60));
            PanelBlock.placeAt(level, b, o, Direction.SOUTH);
            for (int i = 0; i < b.parts(); i++) helper.assertTrue(level.getBlockState(b.pos(o, Direction.SOUTH, i)).is(b), b + " chýba časť " + i);
            BlockPos last = b.pos(o, Direction.SOUTH, b.parts() - 1);
            level.getBlockState(last).getBlock().playerWillDestroy(level, last, level.getBlockState(last), p);
            level.setBlock(last, Blocks.AIR.defaultBlockState(), 3);
            for (int i = 0; i < b.parts(); i++) helper.assertTrue(level.getBlockState(b.pos(o, Direction.SOUTH, i)).isAir(), b + " ostala časť " + i);
            x += 7;
        }
        helper.succeed();
    }

    /** Fond otvorí len majiteľ, vklad ide na účet fondu, preverenie odkryje stopu a cudzí hráč nerozhoduje. */
    private static void fund(GameTestHelper helper) {
        ServerPlayer a = player(helper, 120_000), b = player(helper, 50_000);
        Company co = found(helper, a, "Fondy", CompanyType.INVESTMENT_COMPANY, 60_000);
        build(helper, CapitalContent.HOURGLASS.get());
        CapitalMenu ma = open(helper, a, CapitalMenu.Kind.EQUITY);
        helper.assertTrue(ma.company().equals(co.id()), "Hodiny patria spoločnosti toho, kto ich prvý otvoril");
        ok(helper, ma, a, CapitalRequest.OPEN, "", 200, 2_000, 0);
        FundBook.BigFund f = state(helper).funds.of(co.id(), FundBook.Kind.EQUITY);
        CapitalMenu mb = open(helper, b, CapitalMenu.Kind.EQUITY);
        ok(helper, mb, b, CapitalRequest.INVEST, "", 0, 0, 40_000);
        helper.assertTrue(eco(helper).ledger().balance(f.account()) == 40_000 && EconomyService.account(b).balance() == 10_000, "Vklad je na účte fondu");
        EquityBook.Firm firm = new EquityBook.Firm();
        firm.id = 900_000 + f.no;
        firm.price = 20_000;
        firm.base = 40_000;
        firm.until = day(helper) + 10;
        firm.options.addAll(List.of(0, 1, 2, 3));
        state(helper).equity.firms.add(firm);
        helper.assertTrue(!act(mb, b, CapitalRequest.PROBE, "", 0, 0, firm.id), "Investor firmy nepreveruje");
        ok(helper, ma, a, CapitalRequest.PROBE, "", 1, 0, firm.id);
        helper.assertTrue(firm.probes == 2, "Preverený je sklad");
        ok(helper, ma, a, CapitalRequest.BUY, "", 0, 0, firm.id);
        ok(helper, ma, a, CapitalRequest.DECIDE, "", 1, 0, firm.id);
        helper.assertTrue(!act(ma, a, CapitalRequest.DECIDE, "", 0, 0, firm.id), "Do výkazu len jedno rozhodnutie");
        ledger(helper);
        state(helper).equity.firms.remove(firm);
        helper.succeed();
    }

    /** Hráč ručí tovarom zo skladu: pri pôžičke tovar odíde, po splatení sa vráti. */
    private static void loan(GameTestHelper helper) {
        ServerPlayer a = player(helper, 60_000), b = player(helper, 500);
        Company co = found(helper, a, "Rýchla", CompanyType.MONEYLENDER, 20_000);
        build(helper, CapitalContent.OFFICE_DESK.get());
        open(helper, a, CapitalMenu.Kind.SERVICE); // stôl bez firmy je mestský úrad
        CapitalService.switchCompany(a, helper.getLevel(), helper.absolutePos(AT));
        CapitalMenu ma = open(helper, a, CapitalMenu.Kind.LENDER);
        CapitalMenu mb = open(helper, b, CapitalMenu.Kind.SERVICE);
        String me = b.getUUID().toString(), iron = "minecraft:iron_ingot";
        eco(helper).market().addToWarehouse(me, iron, 64);
        helper.assertTrue(!act(mb, b, CapitalRequest.APPLY, iron, 65, 0, 400), "Viac tovaru, než mám, založiť nejde");
        ok(helper, mb, b, CapitalRequest.APPLY, iron, 64, 0, 400);
        LenderBook.Applicant ask = state(helper).lender.applicants.stream().filter(x -> x.player.equals(me)).findFirst().orElseThrow();
        helper.assertTrue(!act(mb, b, CapitalRequest.LEND, "", 0, 0, ask.id), "Požičať si sám nemôžem");
        ok(helper, ma, a, CapitalRequest.LEND, "", 0, 0, ask.id);
        helper.assertTrue(EconomyService.account(b).balance() == 900 && eco(helper).market().warehouseOf(me, iron) == 0, "Peniaze prišli, zástava je u nebankovky");
        LenderBook.Quick l = state(helper).lender.loans.stream().filter(x -> x.who.player.equals(me)).findFirst().orElseThrow();
        ok(helper, mb, b, CapitalRequest.PAY, "", 0, 0, l.id);
        helper.assertTrue(EconomyService.account(b).balance() == 900 - 480 && eco(helper).market().warehouseOf(me, iron) == 64, "Po splatení 480 € sa zástava vráti");
        ledger(helper);
        helper.succeed();
    }

    /** Dlhopis cudzej firmy sa dá kúpiť na burze, investor dostane listinu a peniaze má firma. */
    private static void bonds(GameTestHelper helper) {
        ServerPlayer a = player(helper, 60_000), b = player(helper, 5_000);
        Company co = found(helper, a, "Tehelňa", CompanyType.WORKSHOP, 20_000);
        BondBook book = state(helper).bonds;
        BondBook.Bond x = new BondBook.Bond();
        x.id = 800_000;
        x.issuer = co.accountId();
        x.word = "t:" + co.name();
        x.asked = 3_000;
        x.rateBps = 600;
        x.days = 28;
        x.issued = day(helper);
        x.due = x.nextInterest = day(helper) + 28;
        book.bonds.add(x);
        long was = eco(helper).ledger().balance(co.accountId());
        ExchangeMenu menu = new ExchangeMenu(1, b.getInventory());
        menu.handle(b, new sk.realms.economy.net.ExchangeRequest(1, sk.realms.economy.net.ExchangeRequest.BOND_BUY, "", "800000", 0, 1_000));
        helper.assertTrue(EconomyService.account(b).balance() == 4_000 && eco(helper).ledger().balance(co.accountId()) == was + 1_000 && x.left() == 1_000, "Firma si od hráča požičala 1 000 €");
        helper.assertTrue(b.getInventory().getNonEquipmentItems().stream().anyMatch(s -> s.is(CapitalContent.BOND.get())), "Investor má listinu");
        ledger(helper);
        book.bonds.remove(x);
        // Emisná služba: majiteľ si nastaví províziu a najhoršiu známku, mimo rozsahu ani cudzí hráč ju nezmenia.
        Company desk = found(helper, a, "Emisie", CompanyType.INVESTMENT_COMPANY, 30_000);
        ExchangeMenu own = new ExchangeMenu(2, a.getInventory());
        own.handle(a, new sk.realms.economy.net.ExchangeRequest(2, sk.realms.economy.net.ExchangeRequest.DESK_FEE, desk.id(), "", 0, 250));
        own.handle(a, new sk.realms.economy.net.ExchangeRequest(2, sk.realms.economy.net.ExchangeRequest.DESK_FEE, desk.id(), "", 0, 2_000_000));
        own.handle(a, new sk.realms.economy.net.ExchangeRequest(2, sk.realms.economy.net.ExchangeRequest.DESK_WORST, desk.id(), "", 0, 1));
        menu.handle(b, new sk.realms.economy.net.ExchangeRequest(1, sk.realms.economy.net.ExchangeRequest.DESK_FEE, desk.id(), "", 0, 100));
        var service = state(helper).desk.service(desk.id());
        helper.assertTrue(service.feeBps == 250 && service.worst == 1, "Provízia 2,5 % a známka B, je " + service.feeBps + " a " + service.worst);
        // Pobočka v cudzom meste: majiteľ ju otvorí z peňazí spoločnosti, cudzí hráč ju nezavrie.
        long had = desk.capital();
        own.handle(a, new sk.realms.economy.net.ExchangeRequest(2, sk.realms.economy.net.ExchangeRequest.BRANCH_OPEN, desk.id(), "", 1, 0));
        menu.handle(b, new sk.realms.economy.net.ExchangeRequest(1, sk.realms.economy.net.ExchangeRequest.BRANCH_CLOSE, desk.id(), "", 1, 0));
        own.handle(a, new sk.realms.economy.net.ExchangeRequest(2, sk.realms.economy.net.ExchangeRequest.BRANCH_OPEN, desk.id(), "", 9, 0));
        var branches = sk.realms.economy.world.InvestService.market(helper.getLevel().getServer()).branches;
        boolean paid = EconomyService.state(helper.getLevel().getServer()).ledger().balance(desk.accountId()) < had;
        helper.assertTrue(branches.level(desk.id(), 1) == 1 && branches.level(desk.id(), 0) == 0 && paid, "Jedna zaplatená pobočka v Hornom meste");
        own.handle(a, new sk.realms.economy.net.ExchangeRequest(2, sk.realms.economy.net.ExchangeRequest.BRANCH_CLOSE, desk.id(), "", 1, 0));
        helper.assertTrue(branches.level(desk.id(), 1) == 0, "Majiteľ pobočku zavrel");
        helper.succeed();
    }

    /** Pečať visí pred dverami dlžníka, dvere za ňou sa dajú používať a s dverami zmizne. */
    private static void seal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos door = helper.absolutePos(new BlockPos(5, 2, 80)), bed = door.offset(0, 0, 3);
        for (BlockPos q : BlockPos.betweenClosed(door.offset(-13, -5, -13), door.offset(13, 5, 16))) if (!level.getBlockState(q).isAir()) level.setBlock(q, Blocks.AIR.defaultBlockState(), 2 | 16);
        level.setBlock(door.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(door, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH), 2 | 16);
        level.setBlock(door.above(), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);
        String at = CapitalService.hang(level, bed);
        BlockPos spot = null;
        for (Direction d : Direction.Plane.HORIZONTAL) for (int up = 0; up < 2; up++) if (level.getBlockState(door.above(up).relative(d)).is(CapitalContent.BAILIFF_SEAL.get())) spot = door.above(up).relative(d);
        helper.assertTrue(at != null && spot != null, "Pečať má visieť pri dverách");
        Direction out = level.getBlockState(spot).getValue(HorizontalDirectionalBlock.FACING);
        helper.assertTrue(level.getBlockState(spot.relative(out.getOpposite())).getBlock() instanceof DoorBlock, "Za páskou sú dvere");
        level.setBlock(door.above(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(door, Blocks.AIR.defaultBlockState(), 3);
        helper.assertTrue(level.getBlockState(spot).isAir(), "Bez dverí pečať zmizne");
        helper.succeed();
    }

    private static void saveReload(GameTestHelper helper) {
        CapitalState s = new CapitalState();
        s.lastDay = 33;
        FundBook.BigFund f = new FundBook.BigFund();
        f.id = "equity7";
        f.company = "x";
        f.holders.computeIfAbsent("player:a", k -> new FundBook.Holder()).paid = 500;
        s.funds.funds.add(f);
        EquityBook.Firm e = new EquityBook.Firm();
        e.id = 4;
        e.problem = EquityBook.Problem.THEFT;
        e.probes = 5;
        s.equity.firms.add(e);
        s.infra.site(InfraBook.Project.ROAD).state = InfraBook.OPEN;
        s.infra.site(InfraBook.Project.ROAD).toll = 60;
        BondBook.Bond b = new BondBook.Bond();
        b.id = 9;
        b.holders.put("player:a", 700L);
        s.bonds.bonds.add(b);
        TraceBook.Trace t = new TraceBook.Trace();
        t.company = "x";
        t.gain = 1_234;
        s.traces.traces.add(t);
        s.bailiffs.doors.put(-3L, "dvere");
        var tag = CapitalSavedData.TYPE.codec().encodeStart(NbtOps.INSTANCE, new CapitalSavedData(s)).getOrThrow();
        helper.assertTrue(tag instanceof CompoundTag, "Uložené dáta majú byť NBT");
        CapitalState back = CapitalSavedData.TYPE.codec().parse(NbtOps.INSTANCE, tag).getOrThrow().state();
        InfraBook.Site road = back.infra.site(InfraBook.Project.ROAD);
        helper.assertTrue(back.lastDay == 33 && back.funds.get("equity7").paid() == 500 && back.equity.get(4).problem == EquityBook.Problem.THEFT && back.equity.get(4).probes == 5
                && back.infra.sites.size() == InfraBook.Project.values().length && road.state == InfraBook.OPEN && road.toll == 60 && back.bonds.get(9).left() == 700 && back.traces.gain("x") == 1_234
                && "dvere".equals(back.bailiffs.doors.get(-3L)), "Stav sa má po načítaní zhodovať");
        helper.succeed();
    }
}
