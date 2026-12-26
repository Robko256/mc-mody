package sk.realms.economy.dev;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.api.CasinoApi;
import sk.realms.economy.casino.CasinoState;
import sk.realms.economy.casino.Odds;
import sk.realms.economy.content.CasinoBlock;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.menu.CasinoMenu;
import sk.realms.economy.net.CasinoRequest;
import sk.realms.economy.world.CasinoHouse;
import sk.realms.economy.world.CasinoService;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.VenueData;
import sk.realms.economy.world.VenueSite;

/** GameTest kasína (docs/economy/59): chrám stojí, brána počúva Dare, stôl a recepcia počítajú peniaze v účtovnej knihe. */
public final class CasinoGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsEconomy.MODID);

    static {
        TESTS.register("casino_house", () -> CasinoGameTests::house);
    }

    private CasinoGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    private static void ask(ServerPlayer p, int action, int a, long amount) {
        CasinoMenu menu = (CasinoMenu) p.containerMenu;
        menu.handle(p, new CasinoRequest(menu.containerId, action, "", a, amount));
    }

    @SuppressWarnings("removal")
    private static void house(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel level = server.overworld();
        BlockPos o = new BlockPos(5_000, 80, 5_000);
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            level.setChunkForced((o.getX() >> 4) + x, (o.getZ() >> 4) + z, true);
            level.getChunk((o.getX() >> 4) + x, (o.getZ() >> 4) + z);
        }
        ServerPlayer p = h.makeMockServerPlayerInLevel(), stranger = h.makeMockServerPlayerInLevel();
        CasinoState s = CasinoService.state(server);
        s.founder = p.getUUID().toString();
        VenueData.Site site = VenueSite.buildNow(level, CasinoHouse.PLAN, CasinoHouse.BUILDER, "Chrám Fortúny", s.founder, o, Direction.EAST);
        if (!s.founded) CasinoHouse.finish(level, site);
        h.assertTrue(CasinoService.founder(p) && !CasinoService.founder(stranger), "kasíno má len zakladateľ");
        int[] cores = new int[CasinoBlock.Piece.values().length];
        List<BlockPos> gate = new java.util.ArrayList<>(), table = new java.util.ArrayList<>();
        BlockPos.betweenClosedStream(site.whole()).forEach(q -> {
            var b = level.getBlockState(q);
            if (!(b.getBlock() instanceof CasinoBlock c) || c.part(b) != c.piece.core()) return;
            cores[c.piece.ordinal()]++;
            if (c.piece == CasinoBlock.Piece.GATE) gate.add(q.immutable());
            if (c.piece == CasinoBlock.Piece.ROULETTE) table.add(q.immutable());
        });
        h.assertTrue(gate.size() == 1 && table.size() == 4 + 1 && cores[CasinoBlock.Piece.WHEEL.ordinal()] == 1, "brána, ruletové stoly a obrie koleso stoja: " + java.util.Arrays.toString(cores));
        h.assertFalse(level.getBlockState(gate.getFirst()).getValue(CasinoBlock.OPEN), "bez Dare je ALL IN zamknuté");
        CasinoApi.dare(server, 3);
        h.assertTrue(level.getBlockState(gate.getFirst()).getValue(CasinoBlock.OPEN), "Dare otvorí bránu");
        CasinoApi.dare(server, 0);
        h.assertFalse(level.getBlockState(gate.getFirst()).getValue(CasinoBlock.OPEN), "po Dare sa brána zavrie");

        Ledger ledger = EconomyService.state(server).ledger();
        String me = EconomyService.account(p).id(), chips = CasinoState.chips(me.substring(me.indexOf(':') + 1));
        ledger.transfer(TxType.OPERATOR, Ledger.ISSUANCE, me, 60_000, "", null, 0, 0);
        CasinoService.openOwner(stranger);
        h.assertFalse(stranger.containerMenu instanceof CasinoMenu, "cudzí hráč okno zakladateľa neotvorí");
        CasinoService.openOwner(p);
        long till = ledger.balance(CasinoState.HOUSE), mine = ledger.balance(me);
        ask(p, CasinoRequest.FILL, 0, 50_000);
        h.assertTrue(ledger.balance(CasinoState.HOUSE) == till + 50_000 && ledger.balance(me) == mine - 50_000, "vklad do kasy");
        p.snapTo(table.getFirst().getX() + .5, table.getFirst().getY(), table.getFirst().getZ() + 2.5);
        CasinoMenu.open(p, CasinoMenu.Kind.DESK, CasinoState.Section.HALL, table.getFirst());
        ask(p, CasinoRequest.BUY, 0, 1_000);
        long total = ledger.balance(me);
        CasinoMenu.open(p, CasinoMenu.Kind.ROULETTE, CasinoState.Section.HALL, table.getFirst());
        ask(p, CasinoRequest.SPIN, Odds.RED, 50);
        ask(p, CasinoRequest.SPIN, Odds.RED, 5_000);
        long house = ledger.balance(CasinoState.HOUSE);
        h.assertTrue(house == till + 50_050 || house == till + 49_950, "platí len povolená stávka: " + (house - till));
        CasinoMenu.open(p, CasinoMenu.Kind.DESK, CasinoState.Section.HALL, table.getFirst());
        ask(p, CasinoRequest.CASH, 0, house > till + 50_000 ? 950 : 1_050);
        h.assertTrue(ledger.balance(me) == total + (house > till + 50_000 ? 950 : 1_050) && ledger.checksum() == 0, "žetóny sa vrátia na účet: " + chips);
        h.assertTrue(level.getEntitiesOfClass(sk.realms.economy.content.StaffPerson.class, net.minecraft.world.phys.AABB.of(site.whole())).size() == 20, "personál stojí aj v suteréne");
        VenueSite.razeNow(level, site);
        h.assertTrue(level.getEntitiesOfClass(sk.realms.economy.content.StaffPerson.class, net.minecraft.world.phys.AABB.of(site.whole())).isEmpty(), "personál odišiel aj zo suterénu");
        h.assertTrue(CasinoHouse.site(server) == null, "po zbúraní sa dá stavať znova");
        h.succeed();
    }
}
