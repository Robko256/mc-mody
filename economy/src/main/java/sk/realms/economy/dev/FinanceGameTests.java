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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.content.FinanceContent;
import sk.realms.economy.content.FinancePanel;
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
import sk.realms.economy.finance.Finance;
import sk.realms.economy.finance.FinanceState;
import sk.realms.economy.finance.InsuranceBook;
import sk.realms.economy.finance.Loan;
import sk.realms.economy.finance.TradeBook;
import sk.realms.economy.finance.Zone;
import sk.realms.economy.menu.FinanceMenu;
import sk.realms.economy.net.FinanceRequest;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.FinanceSavedData;
import sk.realms.economy.world.FinanceService;
import sk.realms.economy.world.FinanceWorld;

/** GameTesty míľnika 2: poistený dom po výbuchu, vlastná škoda, cudzí hráč, úver, holding, zásielka, bloky a uloženie. */
public final class FinanceGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsEconomy.MODID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> REPAIR = TESTS.register("finance_insurance_repair", () -> FinanceGameTests::repair);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> OWN = TESTS.register("finance_insurance_own_damage", () -> FinanceGameTests::ownDamage);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FIRE = TESTS.register("finance_insurance_fire", () -> FinanceGameTests::fire);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FIRE_TWICE = TESTS.register("finance_insurance_fire_twice", () -> FinanceGameTests::fireTwice);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LOAN = TESTS.register("finance_loan", () -> FinanceGameTests::loan);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GROUP = TESTS.register("finance_holding", () -> FinanceGameTests::holding);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TRADE = TESTS.register("finance_trade", () -> FinanceGameTests::trade);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BLOCKS = TESTS.register("finance_blocks", () -> FinanceGameTests::blocks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SAVE = TESTS.register("finance_save_reload", () -> FinanceGameTests::saveReload);

    private FinanceGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper helper, long money) {
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(1, 1, 1));
        p.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() - 2.5);
        Account acc = EconomyService.account(p);
        eco(helper).ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, acc.id(), money)), "test", null, EconomyService.day(server(helper)), 0);
        return p;
    }

    private static MinecraftServer server(GameTestHelper helper) { return helper.getLevel().getServer(); }
    private static EconomyState eco(GameTestHelper helper) { return EconomyService.state(server(helper)); }
    private static FinanceState fin(GameTestHelper helper) { return FinanceService.state(server(helper)); }

    private static FinanceMenu open(GameTestHelper helper, ServerPlayer p, FinanceMenu.Kind kind, PanelBlock block) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-1, 0, 0), pos.offset(1, 2, 0))) helper.getLevel().setBlock(q, Blocks.AIR.defaultBlockState(), 2 | 16);
        PanelBlock.placeAt(helper.getLevel(), block, pos, Direction.NORTH);
        FinanceMenu.open(p, kind, helper.getLevel(), pos, null);
        if (!(p.containerMenu instanceof FinanceMenu menu)) throw helper.assertionException("Okno " + kind + " sa neotvorilo");
        return menu;
    }

    private static void ok(GameTestHelper helper, FinanceMenu menu, ServerPlayer p, int action, String id, String target, int a, int b, long amount) {
        menu.handle(p, new FinanceRequest(menu.containerId, action, id, target, a, b, amount));
        helper.assertTrue(menu.lastOutcome() != null && menu.lastOutcome().ok(), "Akcia " + action + " má prejsť: " + (menu.lastOutcome() == null ? "null" : menu.lastOutcome().messageKey()));
    }

    /** Domček 5×4×5 z dosiek; vráti jeho spodný roh (absolútne). Stojí vo výške, lebo na zemi doň vedľajší test postaví hráča a stavbári na neho čakajú. */
    private static BlockPos house(GameTestHelper helper, int dx) {
        BlockPos o = helper.absolutePos(new BlockPos(dx, 30, 20));
        for (int x = 0; x < 5; x++) for (int y = 0; y < 4; y++) for (int z = 0; z < 5; z++) {
            boolean wall = x == 0 || z == 0 || x == 4 || z == 4 || y == 0 || y == 3;
            helper.getLevel().setBlock(o.offset(x, y, z), wall ? Blocks.OAK_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
        }
        return o;
    }

    private static InsuranceBook.Policy insure(GameTestHelper helper, ServerPlayer p, BlockPos house) {
        FinanceWorld.mark(p, house);
        FinanceWorld.mark(p, house.offset(4, 0, 4));
        List<Zone> draft = fin(helper).insurance.drafts.get(p.getUUID().toString());
        helper.assertTrue(draft != null && draft.size() == 1, "Obhliadka má mať jednu časť");
        helper.assertTrue(draft.getFirst().sy == 4, "Obhliadka má nájsť strechu, výška je " + draft.getFirst().sy);
        helper.assertTrue(draft.getFirst().value == 82 * 3, "82 dosiek po 1 € krát práca, je " + draft.getFirst().value);
        FinanceMenu menu = open(helper, p, FinanceMenu.Kind.INSURANCE, FinanceContent.INSURANCE_TABLE.get());
        ok(helper, menu, p, FinanceRequest.SIGN, InsuranceBook.CITY, "", 0, 0, 0);
        helper.assertTrue(p.getInventory().contains(s -> s.is(FinanceContent.INSURANCE_POLICY.get())), "Hráč má dostať zmluvu");
        InsuranceBook.Policy policy = fin(helper).insurance.of(p.getUUID().toString()).getFirst();
        policy.starts = 0; // čakacia lehota jedného dňa je overená v JUnit
        return policy;
    }

    private static int planks(ServerLevel level, BlockPos o) {
        int n = 0;
        for (int x = 0; x < 5; x++) for (int y = 0; y < 4; y++) for (int z = 0; z < 5; z++) if (level.getBlockState(o.offset(x, y, z)).is(Blocks.OAK_PLANKS)) n++;
        return n;
    }

    private static int items(ServerLevel level, BlockPos o) {
        return level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(o).inflate(10)).size();
    }

    /** Creeper vyhodí dom do vzduchu: žiadne padnuté dosky, páska, po súhlase stavbári vrátia každý blok. */
    private static void repair(GameTestHelper helper) {
        ServerPlayer p = player(helper, 10_000);
        BlockPos o = house(helper, 0);
        InsuranceBook.Policy policy = insure(helper, p, o);
        ServerLevel level = helper.getLevel();
        var creeper = EntityType.CREEPER.create(level, EntitySpawnReason.EVENT);
        creeper.setPos(o.getX() + 2.5, o.getY() + 1, o.getZ() + 2.5);
        int before = items(level, o); // vedľajší test môže mať svoje veci na zemi
        level.explode(creeper, o.getX() + 2.5, o.getY() + 1.2, o.getZ() + 2.5, 3F, Level.ExplosionInteraction.TNT);
        int left = planks(level, o);
        helper.assertTrue(left < 82, "Výbuch má zničiť časť domu");
        List<InsuranceBook.Claim> claims = fin(helper).insurance.claimsOf(policy.id);
        helper.assertTrue(claims.size() == 1 && claims.getFirst().cause == InsuranceBook.CREEPER, "Má vzniknúť jedna škoda s príčinou creeper");
        InsuranceBook.Claim claim = claims.getFirst();
        helper.assertTrue(claim.cells.size() == 82 - left, "Škoda má presne zničené bloky");
        int drops = items(level, o) - before;
        helper.assertTrue(drops == 0, "Z poistených blokov nesmie nič padnúť, padlo " + drops);
        ok(helper, (FinanceMenu) p.containerMenu, p, FinanceRequest.SETTLE, Long.toString(claim.id), "", 0, 0, 0);
        helper.succeedWhen(() -> {
            helper.assertTrue(claim.status == InsuranceBook.REPAIRED, "Oprava ešte beží: " + claim.repaired + " z " + claim.cells.size() + ", dom načítaný " + level.isLoaded(o)
                    + ", hráči v dome " + level.getEntitiesOfClass(net.minecraft.world.entity.player.Player.class, new net.minecraft.world.phys.AABB(o).expandTowards(4, 3, 4)).stream().map(q -> q.position().subtract(net.minecraft.world.phys.Vec3.atLowerCornerOf(o)).toString()).toList());
            helper.assertTrue(planks(level, o) == 82, "Všetky bloky majú byť späť");
            helper.assertTrue(eco(helper).ledger().checksum() == 0, "Kniha musí sedieť");
        });
    }

    /** Vlastný výbuch a vlastné búranie poisťovňa neplatí; cudzí hráč áno a z bloku nič nepadne. */
    private static void ownDamage(GameTestHelper helper) {
        ServerPlayer p = player(helper, 10_000);
        BlockPos o = house(helper, 0);
        InsuranceBook.Policy policy = insure(helper, p, o);
        ServerLevel level = helper.getLevel();
        level.explode(p, o.getX() + 0.5, o.getY() + 1.2, o.getZ() + 0.5, 2F, Level.ExplosionInteraction.TNT);
        helper.assertTrue(planks(level, o) < 82, "Výbuch má niečo zničiť");
        helper.assertTrue(fin(helper).insurance.claimsOf(policy.id).isEmpty(), "Vlastná škoda nesmie vytvoriť poistnú udalosť");
        BlockPos roof = o.offset(3, 3, 3);
        level.setBlock(roof, Blocks.OAK_PLANKS.defaultBlockState(), 3);
        ServerPlayer thief = player(helper, 0);
        thief.setPos(roof.getX() + 0.5, roof.getY() + 1, roof.getZ() + 0.5);
        thief.gameMode.destroyBlock(roof);
        List<InsuranceBook.Claim> claims = fin(helper).insurance.claimsOf(policy.id);
        helper.assertTrue(claims.size() == 1 && claims.getFirst().cause == InsuranceBook.PLAYER, "Blok rozbitý cudzím hráčom je škoda");
        helper.assertTrue(claims.getFirst().culprit.equals("player:" + thief.getUUID()), "Poisťovňa vie, od koho ju vymáhať");
        helper.succeed();
    }

    /** Čo zhorí po zásahu bleskom, zapíše sa ako blesk. */
    private static void fire(GameTestHelper helper) {
        ServerPlayer p = player(helper, 10_000);
        BlockPos o = house(helper, 0);
        InsuranceBook.Policy policy = insure(helper, p, o);
        ServerLevel level = helper.getLevel();
        var bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
        bolt.setVisualOnly(true);
        bolt.setPos(o.getX() + 2.5, o.getY() + 4, o.getZ() + 2.5);
        level.addFreshEntity(bolt);
        level.setBlock(o.offset(2, 4, 2), Blocks.FIRE.defaultBlockState(), 3);
        level.setBlock(o.offset(2, 3, 2), Blocks.AIR.defaultBlockState(), 3); // to, čo spraví oheň
        helper.succeedWhen(() -> {
            List<InsuranceBook.Claim> claims = fin(helper).insurance.claimsOf(policy.id);
            helper.assertTrue(claims.size() == 1 && claims.getFirst().cause == InsuranceBook.LIGHTNING, "Zhorený blok má byť škoda po blesku");
        });
    }

    private static void burn(ServerLevel level, BlockPos roof) {
        level.setBlock(roof.above(), Blocks.FIRE.defaultBlockState(), 3);
        level.setBlock(roof, Blocks.AIR.defaultBlockState(), 3);
    }

    private static int douse(ServerLevel level, BlockPos o) {
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed(o.offset(-3, -1, -3), o.offset(7, 8, 7))) {
            if (!level.getBlockState(q).is(Blocks.FIRE)) continue;
            level.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
            n++;
        }
        return n;
    }

    /** Oheň zhasne a rozhorí sa znova skôr, než majiteľ škodu nahlási: opraví sa všetko, čo zhorelo prvý aj druhý raz. */
    private static void fireTwice(GameTestHelper helper) {
        ServerPlayer p = player(helper, 10_000);
        BlockPos o = house(helper, 0);
        InsuranceBook.Policy policy = insure(helper, p, o);
        ServerLevel level = helper.getLevel();
        burn(level, o.offset(1, 3, 1));
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(!fin(helper).insurance.claimsOf(policy.id).isEmpty(), "Prvý oheň má byť škoda");
            douse(level, o);
        });
        helper.runAfterDelay(400, () -> burn(level, o.offset(3, 3, 3)));
        helper.runAfterDelay(460, () -> helper.succeedWhen(() -> {
            int burning = douse(level, o);
            for (InsuranceBook.Claim k : List.copyOf(fin(helper).insurance.claimsOf(policy.id))) {
                if (k.status == InsuranceBook.NEW) ok(helper, (FinanceMenu) p.containerMenu, p, FinanceRequest.SETTLE, Long.toString(k.id), "", 0, 0, 0);
            }
            helper.assertTrue(burning == 0, "Ešte horí");
            helper.assertTrue(planks(level, o) == 82, "Dom má byť celý, dosiek je " + planks(level, o));
        }));
    }

    private static void loan(GameTestHelper helper) {
        ServerPlayer p = player(helper, 500);
        FinanceMenu menu = open(helper, p, FinanceMenu.Kind.LOANS, FinanceContent.CREDIT_REGISTER.get());
        String account = EconomyService.account(p).id();
        // Hráči ostatných testov majú v tej istej banke milióny; bez rezerv by nemala z čoho požičať.
        eco(helper).ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, eco(helper).cityBank().accountId(), 1_000_000)), "test", null, 0, 0);
        ok(helper, menu, p, FinanceRequest.TAKE_LOAN, "", "city|", 8, 0, 1_000);
        helper.assertTrue(eco(helper).ledger().balance(account) == 1_500, "Úver má prísť na účet");
        Loan l = fin(helper).credit.of(account).getFirst();
        menu.handle(p, new FinanceRequest(menu.containerId, FinanceRequest.TAKE_LOAN, "", "city|", 8, 0, 90_000));
        helper.assertTrue(!menu.lastOutcome().ok() && menu.lastOutcome().messageKey().equals(Finance.Refusal.LIMIT.translationKey()), "Nad limit banka nepožičia");
        ServerPlayer other = player(helper, 5_000);
        FinanceMenu foreign = open(helper, other, FinanceMenu.Kind.LOANS, FinanceContent.CREDIT_REGISTER.get());
        foreign.handle(other, new FinanceRequest(foreign.containerId, FinanceRequest.REPAY, "", Long.toString(l.id), 0, 0, 100));
        helper.assertTrue(!foreign.lastOutcome().ok(), "Cudzí úver sa nedá splácať ani čítať");
        ok(helper, menu, p, FinanceRequest.REPAY, "", Long.toString(l.id), 0, 0, 0);
        helper.assertTrue(l.status == Loan.PAID && eco(helper).ledger().balance(account) == 500, "Po splatení ostane pôvodných 500 €");
        helper.assertTrue(eco(helper).ledger().checksum() == 0, "Kniha musí sedieť");
        helper.succeed();
    }

    private static Company found(GameTestHelper helper, ServerPlayer p, String name, CompanyType type, LegalForm form, long capital) {
        String account = EconomyService.account(p).id();
        var r = eco(helper).companies().found(new FoundingRequest(name + " " + p.getUUID().toString().substring(0, 6), type, form, OwnerKind.PLAYER, p.getUUID().toString(), account, capital * 3,
                "city", "city", "finance-gt-" + name + p.getUUID()), EconomyService.day(server(helper)), 0);
        if (r.company() == null) throw helper.assertionException("Firma " + name + " nevznikla: " + r.refusal());
        return r.company();
    }

    private static void holding(GameTestHelper helper) {
        ServerPlayer p = player(helper, 200_000);
        Company h = found(helper, p, "Skupina test", CompanyType.HOLDING, LegalForm.JOINT_STOCK, 40_000);
        Company d = found(helper, p, "Pekáreň test", CompanyType.WORKSHOP, LegalForm.SINGLE_MEMBER_LLC, 10_000);
        FinanceMenu menu = open(helper, p, FinanceMenu.Kind.HOLDING, FinanceContent.HOLDING_TREE.get());
        ok(helper, menu, p, FinanceRequest.ATTACH, h.id(), d.id(), 0, 0, 0);
        ok(helper, menu, p, FinanceRequest.MANAGE, h.id(), d.id(), 3, 1 | 4 << 2, 0);
        long before = eco(helper).ledger().balance(h.accountId());
        ok(helper, menu, p, FinanceRequest.MOVE, h.id(), d.id(), 0, 0, 5_000);
        helper.assertTrue(eco(helper).ledger().balance(h.accountId()) == before && eco(helper).ledger().balance(d.accountId()) == before, "Holding a jeho podnik majú jednu peňaženku, presun nič nemení");
        menu.handle(p, new FinanceRequest(menu.containerId, FinanceRequest.SIPHON, h.id(), d.id(), 0, 0, 1_000));
        helper.assertTrue(!menu.lastOutcome().ok(), "Zo stromu sa presun zadať nedá");
        FinanceMenu safe = open(helper, p, FinanceMenu.Kind.PORTRAIT, FinanceContent.HOLDING_PORTRAIT.get());
        ok(helper, safe, p, FinanceRequest.SIPHON, h.id(), d.id(), 0, 0, 1_000);
        helper.assertTrue(fin(helper).holding.group(h.id()).daughters.get(d.id()).suspicion == 0, "Vlastná firma bez veriteľov nie je tunelovanie");
        ServerPlayer other = player(helper, 0);
        FinanceMenu foreign = open(helper, other, FinanceMenu.Kind.HOLDING, FinanceContent.HOLDING_TREE.get());
        foreign.handle(other, new FinanceRequest(foreign.containerId, FinanceRequest.MOVE, h.id(), d.id(), 1, 0, 100));
        helper.assertTrue(!foreign.lastOutcome().ok(), "Cudzí holding sa ovládať nedá");
        helper.succeed();
    }

    private static void trade(GameTestHelper helper) {
        ServerPlayer p = player(helper, 100_000);
        Company co = found(helper, p, "Kupci test", CompanyType.WORKSHOP, LegalForm.SINGLE_MEMBER_LLC, 20_000);
        String owner = p.getUUID().toString();
        eco(helper).market().addToWarehouse(owner, "minecraft:bread", 100);
        FinanceMenu menu = open(helper, p, FinanceMenu.Kind.TRADE, FinanceContent.TRADE_BOARD.get());
        ok(helper, menu, p, FinanceRequest.SEND, co.id(), "minecraft:bread", 0, 1 | 2, 100);
        helper.assertTrue(eco(helper).market().warehouseOf(owner, "minecraft:bread") == 0, "Tovar odíde zo skladu");
        helper.assertTrue(p.getInventory().contains(s -> s.is(FinanceContent.WAYBILL.get())), "Hráč má nákladný list");
        menu.handle(p, new FinanceRequest(menu.containerId, FinanceRequest.SEND, co.id(), "minecraft:bread", 0, 1, 100));
        helper.assertTrue(!menu.lastOutcome().ok(), "Bez tovaru sa posielať nedá");
        helper.assertTrue(fin(helper).trade.travelling(owner).size() == 1 && fin(helper).trade.travelling(owner).getFirst().status == TradeBook.TRAVELLING, "Voz je na ceste");
        helper.assertTrue(eco(helper).ledger().checksum() == 0, "Kniha musí sedieť");
        helper.succeed();
    }

    /** Veľké bloky sa postavia celé a rozbitím jednej časti zmiznú. */
    private static void blocks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = player(helper, 0);
        int x = 2;
        for (FinancePanel b : List.of(FinanceContent.INSURANCE_TABLE.get(), FinanceContent.HOLDING_TREE.get(), FinanceContent.HOLDING_PORTRAIT.get(), FinanceContent.CREDIT_REGISTER.get(),
                FinanceContent.TRADE_BOARD.get(), FinanceContent.TRADE_CART.get(), FinanceContent.TRADE_SIGNPOST.get())) {
            BlockPos o = helper.absolutePos(new BlockPos(x, 2, 30));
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
        ServerPlayer p = player(helper, 10_000);
        InsuranceBook.Policy policy = insure(helper, p, house(helper, 0));
        var data = FinanceSavedData.get(server(helper));
        var tag = FinanceSavedData.TYPE.codec().encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        helper.assertTrue(tag instanceof CompoundTag, "Uložené dáta majú byť NBT");
        FinanceState back = FinanceSavedData.TYPE.codec().parse(NbtOps.INSTANCE, tag).getOrThrow().state();
        InsuranceBook.Policy same = back.insurance.policy(policy.id);
        helper.assertTrue(same != null && same.value() == policy.value() && same.zones.getFirst().insured(0), "Zmluva sa má po načítaní zhodovať");
        helper.succeed();
    }
}
