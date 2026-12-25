package sk.realms.elite.dimen;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.dimen.Dimen.Access;
import sk.realms.elite.dimen.Dimen.Gate;
import sk.realms.elite.dimen.Dimen.Power;
import sk.realms.elite.dimen.Dimen.Refusal;

/** GameTesty Dimenzionistu. Je vo svete jeden, preto má každý test vlastné prostredie a na konci po sebe uprace. */
public final class DimenGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsElite.MODID);

    static {
        TESTS.register("dimen_rules", () -> DimenGameTests::rules);
        TESTS.register("dimen_gate", () -> DimenGameTests::gate);
        TESTS.register("dimen_gate_guests", () -> DimenGameTests::guests);
        TESTS.register("dimen_powers", () -> DimenGameTests::powers);
        TESTS.register("dimen_anchor", () -> DimenGameTests::anchor);
    }

    private DimenGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    private static MinecraftServer server(GameTestHelper helper) { return helper.getLevel().getServer(); }

    private static Dimen dimen(GameTestHelper helper) { return DimenService.dimen(server(helper)); }

    private static ServerPlayer player(GameTestHelper helper, int x, int z, float yaw) {
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        stand(helper, p, x, z, yaw);
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }

    private static void stand(GameTestHelper helper, Entity e, int x, int z, float yaw) {
        BlockPos at = helper.absolutePos(new BlockPos(x, 1, z));
        e.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
        e.setYHeadRot(yaw);
    }

    private static void clear(GameTestHelper helper) {
        DimenService.dismiss(server(helper));
        Dimen d = dimen(helper);
        for (Gate g : java.util.List.copyOf(d.gates)) Gates.remove(server(helper), g.id);
        d.anchors.clear();
        d.visited.clear();
        d.selected = Power.BLINK;
        Powers.reset();
        Gates.reset();
    }

    private static ServerPlayer appointed(GameTestHelper helper, int x, int z, float yaw) {
        clear(helper);
        ServerPlayer p = player(helper, x, z, yaw);
        helper.assertTrue(DimenService.appoint(p) == Refusal.NONE, "Dimenzionista sa nedal určiť");
        return p;
    }

    private static void done(GameTestHelper helper) {
        clear(helper);
        helper.succeed();
    }

    /** Dvojica na opačných koncoch plochy; oba konce hľadia do jej stredu. */
    private static Gate pair(GameTestHelper helper, ServerPlayer p) {
        stand(helper, p, 4, 3, 180);
        Refusal a = Gates.build(p);
        helper.assertTrue(a == Refusal.NONE, "prvý koniec nestojí: " + a);
        stand(helper, p, 4, 5, 0);
        Refusal b = Gates.build(p);
        helper.assertTrue(b == Refusal.NONE, "druhý koniec nestojí: " + b);
        stand(helper, p, 1, 4, 0);
        return dimen(helper).gates.getLast();
    }

    private static Mob mob(GameTestHelper helper, EntityType<? extends Mob> type, int x, int z) {
        Mob m = helper.spawn(type, new BlockPos(x, 1, z));
        m.setNoAi(true);
        return m;
    }

    private static boolean far(GameTestHelper helper, Entity e) { return e.getZ() > helper.absolutePos(new BlockPos(4, 1, 4)).getZ() + 1; }

    private static void rules(GameTestHelper helper) {
        ServerPlayer p = appointed(helper, 4, 4, 0), other = player(helper, 1, 1, 0);
        helper.assertTrue(p.getInventory().countItem(DimenContent.ASTROLABE.get()) == 1 && DimenService.astrolabe(p) == Refusal.ALREADY, "Astroláb nemá byť dvakrát");
        helper.assertTrue(DimenService.appoint(other) == Refusal.TAKEN, "pozícia je len jedna");
        helper.assertTrue(Powers.use(other, false) == Refusal.NOT_YOURS && DimenService.astrolabe(other) == Refusal.NOT_YOURS && !DimenMenu.view(other).mine, "cudzí má prístup k moci");
        helper.assertTrue(DimenService.dismiss(server(helper)) == Refusal.NONE && p.getInventory().countItem(DimenContent.ASTROLABE.get()) == 0, "po uvoľnení ostal Astroláb");
        done(helper);
    }

    /** Verejnou bránou prejde krava, príšera nie; zrušená brána zmizne z oboch miest. */
    private static void gate(GameTestHelper helper) {
        ServerPlayer p = appointed(helper, 4, 3, 180);
        Gate g = pair(helper, p);
        helper.assertTrue(g.works() && g.cost() == 1, "brána nefunguje");
        helper.assertBlockPresent(DimenContent.GATE.get(), new BlockPos(4, 1, 0));
        helper.assertBlockPresent(DimenContent.GATE.get(), new BlockPos(4, 1, 8));
        dimen(helper).access(g.id, Access.PUBLIC);
        Mob zombie = mob(helper, EntityType.HUSK, 3, 0), cow = mob(helper, EntityType.COW, 5, 0);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(far(helper, cow), "krava neprešla");
            helper.assertTrue(!far(helper, zombie), "príšera prešla");
            zombie.discard();
            cow.discard();
            Gates.remove(server(helper), g.id);
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(4, 1, 0));
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(4, 1, 8));
            done(helper);
        });
    }

    /** Cudzí hráč: súkromná ho nepustí, verejná až po zaplatení mýta, ktoré dostane Dimenzionista. */
    private static void guests(GameTestHelper helper) {
        ServerPlayer p = appointed(helper, 4, 3, 180);
        Gate g = pair(helper, p);
        ServerPlayer guest = player(helper, 4, 0, 0);
        var state = EconomyService.state(server(helper));
        EconomyService.account(p);
        EconomyService.account(guest);
        String from = Ledger.playerAccountId(guest.getUUID()), to = Ledger.playerAccountId(p.getUUID());
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(!far(helper, guest), "súkromná brána pustila cudzieho");
            dimen(helper).access(g.id, Access.PUBLIC);
            dimen(helper).toll(g.id, 40);
            helper.assertTrue(state.ledger().post(TxType.NPC_SEED, java.util.List.of(new sk.realms.economy.core.Leg(Ledger.ISSUANCE, from, 100)), "test", null, 0, 0).ok(), "hosť nemá peniaze");
            long before = state.ledger().balance(from), mine = state.ledger().balance(to);
            helper.runAfterDelay(90, () -> {
                helper.assertTrue(far(helper, guest), "hosť neprešiel");
                helper.assertTrue(state.ledger().balance(from) == before - 40 && state.ledger().balance(to) == mine + 40, "mýto nesedí");
                helper.assertTrue(g.uses == 1 && g.earned == 40, "záznam brány nesedí");
                done(helper);
            });
        });
    }

    private static void powers(GameTestHelper helper) {
        ServerPlayer p = appointed(helper, 1, 4, -90);
        Mob cow = mob(helper, EntityType.COW, 6, 4);
        double mine = p.getX(), hers = cow.getX();
        helper.assertTrue(Powers.use(p, false) == Refusal.NONE, "skok zlyhal");
        helper.assertTrue(Math.abs(p.getX() - hers) < 0.1 && Math.abs(cow.getX() - mine) < 0.1, "miesta sa nevymenili");
        helper.assertTrue(Powers.use(p, false) == Refusal.COOLDOWN, "moc nemá čakanie");
        stand(helper, p, 1, 4, -90);
        cow.discard();
        Mob golem = mob(helper, EntityType.IRON_GOLEM, 5, 4);
        Powers.select(p, Power.CAGE.ordinal());
        helper.assertTrue(Powers.use(p, false) == Refusal.NONE && Powers.caged(golem), "klietka sa nezavrela");
        stand(helper, golem, 1, 4, 0);
        Powers.select(p, Power.DISTANCE.ordinal());
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(golem.getX() > p.getX() + 0.9, "z klietky sa dá odísť");
            float health = golem.getHealth();
            Powers.select(p, Power.CUT.ordinal());
            helper.assertTrue(Powers.use(p, false) == Refusal.NONE && golem.getHealth() == health, "rez nemá sústredenie");
            Powers.struck(p);
            helper.assertTrue(Powers.use(p, false) == Refusal.NONE, "prerušený rez nemá čakať");
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(golem.getHealth() < health, "rez nezasiahol");
                golem.discard();
                done(helper);
            });
        });
    }

    /** Kotva zastaví skok aj bránu; po rozbití prestane platiť. */
    private static void anchor(GameTestHelper helper) {
        ServerPlayer p = appointed(helper, 1, 4, -90);
        Mob cow = mob(helper, EntityType.COW, 6, 4);
        BlockPos at = new BlockPos(7, 1, 7);
        helper.setBlock(at, DimenContent.ANCHOR.get());
        helper.assertTrue(dimen(helper).anchors.size() == 1, "kotva nie je zapísaná");
        helper.assertTrue(Powers.use(p, false) == Refusal.ANCHOR, "skok cez kotvu");
        helper.assertTrue(Gates.build(p) == Refusal.ANCHOR || Gates.build(p) == Refusal.NO_ROOM, "brána pri kotve");
        helper.setBlock(at, Blocks.AIR);
        helper.assertTrue(dimen(helper).anchors.isEmpty(), "zničená kotva stále platí");
        helper.assertTrue(Powers.use(p, false) == Refusal.NONE, "skok bez kotvy zlyhal");
        cow.discard();
        done(helper);
    }
}
