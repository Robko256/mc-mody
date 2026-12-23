package sk.realms.economy.dev;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.content.CentralSeat;
import sk.realms.economy.content.LiftBlock;
import sk.realms.economy.content.VenueBlock;
import sk.realms.economy.content.VenueContent;
import sk.realms.economy.content.VenueOrder;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.VenueData;
import sk.realms.economy.world.VenuePlan;
import sk.realms.economy.world.VenueSite;

/** GameTest stavebnej sady podnikov: tvary sa dajú otočiť, svietidlá svietia, na sedadlo sa dá sadnúť. */
public final class VenueGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsEconomy.MODID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SET = TESTS.register("venue_set", () -> VenueGameTests::set);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIFT = TESTS.register("venue_lift", () -> VenueGameTests::lift);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLANS = TESTS.register("venue_plans", () -> VenueGameTests::plans);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SITE = TESTS.register("venue_site", () -> VenueGameTests::site);

    private VenueGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    @SuppressWarnings("removal")
    private static void set(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        VenueContent.SET.forEach((id, block) -> {
            VenueBlock b = block.get();
            for (int part : b.part().getPossibleValues()) {
                BlockState s = b.defaultBlockState().setValue(b.part(), part);
                var full = s.getShape(h.getLevel(), at);
                var turned = s.rotate(h.getLevel(), at, Rotation.CLOCKWISE_180).rotate(h.getLevel(), at, Rotation.CLOCKWISE_180).getShape(h.getLevel(), at);
                h.assertTrue(full.equals(turned), id + " " + part + ": dvojité otočenie o 180° musí vrátiť ten istý tvar");
            }
        });
        h.assertTrue(VenueContent.SET.get("biz_lamp").get().defaultBlockState().getLightEmission(h.getLevel(), at) == 15, "Svietidlo svieti naplno");
        VenueBlock seat = VenueContent.SET.get("biz_seat").get();
        h.getLevel().setBlockAndUpdate(at, seat.defaultBlockState());
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.setPos(Vec3.atBottomCenterOf(at.south()));
        h.getLevel().getBlockState(at).useWithoutItem(h.getLevel(), p, new BlockHitResult(Vec3.atCenterOf(at), Direction.SOUTH, at, false));
        h.assertTrue(p.getVehicle() instanceof CentralSeat, "Na stoličku podniku sa dá sadnúť");
        p.stopRiding();
        h.succeed();
    }

    @SuppressWarnings("removal")
    private static void lift(GameTestHelper h) {
        BlockPos a = h.absolutePos(new BlockPos(1, 1, 1)), b = a.above(5), c = a.above(10);
        for (BlockPos q : new BlockPos[] {a, b, c}) h.getLevel().setBlockAndUpdate(q, VenueContent.LIFT.get().defaultBlockState());
        h.assertTrue(b.equals(LiftBlock.next(h.getLevel(), a, true)) && LiftBlock.next(h.getLevel(), a, false) == null && LiftBlock.next(h.getLevel(), c, true) == null,
                "Výťah ide na najbližšie poschodie a za posledným končí");
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.setPos(Vec3.atBottomCenterOf(a.above()));
        h.assertTrue(LiftBlock.ride(p, true) && p.blockPosition().equals(b.above()), "Skok vyvezie hráča o poschodie vyššie");
        h.assertTrue(!LiftBlock.ride(p, true), "Hneď po jazde výťah chvíľu počká");
        h.getLevel().setBlockAndUpdate(b.above(2), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        h.assertTrue(c.equals(LiftBlock.next(h.getLevel(), a, true)), "Zastavané poschodie výťah preskočí");
        h.getLevel().setBlockAndUpdate(b.above(2), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        h.runAfterDelay(12, () -> {
            p.setPos(Vec3.atBottomCenterOf(b.above()));
            h.assertTrue(LiftBlock.ride(p, false) && p.blockPosition().equals(a.above()), "Prikrčenie zvezie hráča nižšie");
            p.setPos(Vec3.atBottomCenterOf(a.above().east(3)));
            h.assertTrue(!LiftBlock.ride(p, true), "Mimo výťahu sa nič nedeje");
            h.succeed();
        });
    }

    /** Každý plán z ponuky sa dá načítať, zmestí sa na svoj pozemok a má sľúbené vybavenie, zamestnancov aj tabuľu. */
    private static void plans(GameTestHelper h) {
        for (CompanyType type : List.of(CompanyType.BANK, CompanyType.INSURANCE, CompanyType.INVESTMENT_COMPANY)) h.assertTrue(VenueSite.offers(type).size() >= 9, "Málo stavieb pre " + type);
        h.assertTrue(VenueSite.offers(CompanyType.BAKERY).isEmpty(), "Pekáreň nemá stavby v ponuke");
        for (VenuePlan.Info info : VenuePlan.all()) {
            VenuePlan plan = VenuePlan.get(info.id());
            Map<String, Integer> have = new HashMap<>();
            for (int i = 0; i < plan.pos.length; i++) {
                BlockPos p = plan.pos[i];
                h.assertTrue(p.getX() >= info.x0() && p.getX() <= info.x1() && p.getZ() >= info.z0() && p.getZ() <= info.z1() && p.getY() >= info.low() && p.getY() <= info.top(), info.id() + ": blok mimo pozemku " + p);
                have.merge(BuiltInRegistries.BLOCK.getKey(plan.state[i].getBlock()).getPath(), 1, Integer::sum);
            }
            if (VenuePlan.hasCity(info.id())) {
                VenuePlan city = VenuePlan.get(VenuePlan.key(info.id(), true));
                int changed = 0;
                for (int i = 0; i < plan.pos.length; i++) {
                    if (city.state[i] == plan.state[i]) continue;
                    changed++;
                    h.assertTrue(BuiltInRegistries.BLOCK.getKey(plan.state[i].getBlock()).getNamespace().equals("minecraft"), info.id() + ": vzhľad mesta nesmie meniť zariadenie");
                }
                h.assertTrue(changed > 50 && city.info == info && city.pos.length == plan.pos.length, info.id() + ": vzhľad mesta chýba");
            }
            info.parts().forEach((part, n) -> h.assertTrue(have.getOrDefault(part, 0) >= n, info.id() + ": " + part + " má byť " + n + ", je " + have.getOrDefault(part, 0)));
            h.assertTrue(info.price() > 0 && !plan.clerks.isEmpty() && (!plan.boards.isEmpty() || info.id().equals("burza1")), info.id() + ": cena, zamestnanci alebo tabuľa chýba");
        }
        h.succeed();
    }

    /** Celá cesta: odmietnutie, platba, otočená samostavba, napojenie na banku, obsadený pozemok, zbúranie. */
    @SuppressWarnings("removal")
    private static void site(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel level = server.overworld();
        for (int x = 184; x <= 190; x++) for (int z = 184; z <= 190; z++) {
            level.setChunkForced(x, z, true);
            level.getChunk(x, z);
        }
        BlockPos front = new BlockPos(3_000, level.getChunk(187, 187).getHeight(Heightmap.Types.WORLD_SURFACE, 8, 8) + 1, 3_000);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.setServerLevel(level);
        p.setPos(front.getX() + 20, front.getY(), front.getZ());
        NpcBank bank = PlayerBankGameTests.foundBank(h, p, "Banka Stavba");
        EconomyState state = EconomyService.state(server);
        VenuePlan.Info info = VenueSite.offers(CompanyType.BANK).getFirst();
        VenueOrder order = new VenueOrder(bank.companyId(), bank.displayName(), VenuePlan.key(info.id(), true), Optional.of(front), Direction.EAST);
        h.assertTrue(!VenueSite.order(p, new VenueOrder(bank.companyId(), "", VenueSite.offers(CompanyType.INSURANCE).getFirst().id(), Optional.of(front), Direction.EAST)).ok(), "Banka si nesmie postaviť poisťovňu");
        h.assertTrue(!VenueSite.order(p, new VenueOrder("cudzia", "", info.id(), Optional.of(front), Direction.EAST)).ok(), "Za cudziu firmu sa stavať nedá");
        String account = bank.accountId();
        long own = state.ledger().balance(account);
        state.ledger().transfer(TxType.NPC_SEED, account, Ledger.ISSUANCE, own, "test", null, 0, 0);
        h.assertTrue(!VenueSite.order(p, order).ok() && state.ledger().balance(account) == 0, "Bez peňazí sa nestavia");
        state.ledger().transfer(TxType.NPC_SEED, Ledger.ISSUANCE, account, own + info.price(), "test", null, 0, 0);
        EconomyService.Outcome plan = VenueSite.givePlan(p, bank.companyId(), info.id());
        h.assertTrue(plan.ok() && p.getInventory().contains(s -> s.has(VenueContent.ORDER.get())), "Stavebný plán: " + plan.messageKey());
        EconomyService.Outcome paid = VenueSite.order(p, order);
        h.assertTrue(paid.ok(), "Objednávka: " + paid.messageKey());
        h.assertTrue(state.ledger().balance(account) == own, "Firma platí cenu stavby práve raz");
        h.assertTrue(!VenueSite.order(p, order).ok() && state.ledger().balance(account) == own, "Na obsadenom pozemku sa nestavia ani neplatí");
        h.assertTrue(state.ledger().checksum() == 0, "Účtovná kniha nesedí");
        BlockPos origin = info.origin(front, Direction.EAST);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(VenueData.get(server).of(bank.companyId()).getFirst().done(), "Stavba ešte nestojí")).thenExecute(() -> {
            VenuePlan blocks = VenuePlan.get(order.venue());
            for (int i = 0; i < blocks.pos.length; i++) {
                BlockPos at = origin.offset(blocks.pos[i].rotate(VenuePlan.turn(Direction.EAST)));
                h.assertTrue(level.getBlockState(at).is(blocks.state[i].getBlock()), "Na " + blocks.pos[i] + " má byť " + blocks.state[i] + ", je " + level.getBlockState(at));
            }
            h.assertTrue(bank.branches() == info.parts().getOrDefault("player_bank_branch", 0) && bank.atms() == info.parts().getOrDefault("player_bank_atm", 0) && bank.branches() > 0,
                    "Pobočky a bankomaty patria banke: " + bank.branches() + ", " + bank.atms());
            var tag = com.mojang.serialization.JsonOps.INSTANCE;
            VenueData again = VenueData.CODEC.parse(tag, VenueData.CODEC.encodeStart(tag, VenueData.get(server)).getOrThrow()).getOrThrow();
            h.assertTrue(again.of(bank.companyId()).size() == 1 && again.of(bank.companyId()).getFirst().done(), "Stavba prežije uloženie sveta");
            h.assertTrue(VenueSite.raze(p, bank.companyId()).ok() && !VenueSite.raze(p, bank.companyId()).ok(), "Zbúrať sa dá raz");
        }).thenWaitUntil(() -> h.assertTrue(VenueSite.problem(level, info, origin, Direction.EAST) == null, "Pozemok ešte nie je voľný")).thenExecute(() -> {
            h.assertTrue(bank.branches() == 0 && bank.atms() == 0, "Zbúraná pobočka sa nepočíta");
            h.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(origin).inflate(40), e -> e.entityTags().contains(VenueSite.TAG)).isEmpty(), "Zamestnanci a tabuľa zmizli so stavbou");
        }).thenSucceed();
    }
}
