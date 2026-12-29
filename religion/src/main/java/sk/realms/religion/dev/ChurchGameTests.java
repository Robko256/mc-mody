package sk.realms.religion.dev;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.world.FirstTown;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.TxType;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.RivalService;
import sk.realms.elite.world.EliteService;
import sk.realms.religion.church.ChurchMenu;
import sk.realms.religion.church.ChurchService;
import sk.realms.religion.content.Cleric;
import sk.realms.religion.core.Church;
import sk.realms.religion.core.Church.Answer;
import sk.realms.religion.core.ChurchData;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.CultData;

/** Katolícka cirkev v hotovom meste: farnosť, dar, kázeň, spoveď, telá duchovných a biskup kultu. */
final class ChurchGameTests {
    private static final BlockPos AT = new BlockPos(3_400_000, 64, 3_400_000);

    private ChurchGameTests() {
    }

    static void church(GameTestHelper h) {
        ServerLevel level = h.getLevel().getServer().overworld();
        MinecraftServer server = level.getServer();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        EliteService.dismiss(server);
        EliteService.appoint(p);
        CultData.get(server).reset();
        ChurchData.get(server).church = new Church();
        Settlement s = FirstTown.devBuild(server, p.getUUID(), "Farnosť", AT);
        force(level, s.hall(), true);
        Ledger ledger = EconomyService.state(server).ledger();
        String account = EconomyService.account(p).id();
        ledger.post(TxType.NPC_SEED, java.util.List.of(new Leg(Ledger.ISSUANCE, account, 200_000)), "test", null, 0, 0);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(ChurchService.parish(server, s.id()) != null, "mesto nemá farnosť")).thenExecute(() -> {
            var parish = ChurchService.parish(server, s.id());
            h.assertTrue(ChurchService.preach(p, s.id(), false) == Answer.NO_FAVOUR, "biskup káže aj bez priazne");
            long before = ledger.balance(account);
            h.assertTrue(ChurchService.donate(p, s.id(), 1) == Answer.NONE && ledger.balance(account) < before, "dar neprešiel");
            h.assertTrue(ChurchService.preach(p, s.id(), false) == Answer.NONE, "kázeň neprešla");
            h.assertTrue(ChurchService.preach(p, s.id(), true) == Answer.WAIT, "dve kázne za týždeň");
            h.assertTrue(ChurchService.sway(p, s.id(), 1, true) == Answer.NO_STATE, "hlas bez štátu");
            Church church = ChurchData.get(server).church;
            church.day = EconomyService.day(server) - 3;
            ChurchService.daily(server);
            h.assertTrue(church.diocese(s.id().toString()).sins.size() >= 2, "farár nikoho nevyspovedal");
            h.assertTrue(ChurchService.take(p, s.id()) == Answer.LEVEL, "biskup sa dá kúpiť bez 5. úrovne");
            Cult c = sk.realms.religion.world.CultService.cult(server);
            c.level = Cult.LEVELS;
            h.assertTrue(ChurchService.take(p, s.id()) == Answer.NONE, "biskup sa nedá kúpiť");
            h.assertTrue(!c.confessed.isEmpty(), "spovede neprešli do archívu kultu");
            h.assertTrue(new ChurchMenu(1).at(s.id()).view(p).sins.size() >= 2, "boh nevidí spovede: " + ChurchService.parishes(server).size() + " farností");
            ServerPlayer stranger = h.makeMockServerPlayerInLevel();
            h.assertTrue(new ChurchMenu(2).at(s.id()).view(stranger).sins.isEmpty(), "cudzí vidí spovede");
            level.getServer().getPlayerList().remove(stranger);
            p.teleportTo(level, parish.desk().getX() + .5, parish.desk().getY(), parish.desk().getZ() + .5, java.util.Set.of(), 0, 0, false);
        }).thenWaitUntil(() -> {
            sk.realms.religion.church.ChurchLife.second(server);
            var around = AABB.ofSize(Vec3.atCenterOf(s.hall()), 300, 200, 300);
            h.assertTrue(level.getEntitiesOfClass(Cleric.class, around).size() >= 3 || level.isDarkOutside(), "duchovní v kostole nestoja: " + level.getEntitiesOfClass(Cleric.class, around).size());
        }).thenExecute(() -> {
            sk.realms.religion.church.ChurchLife.reset();
            level.getEntitiesOfClass(Cleric.class, AABB.ofSize(Vec3.atCenterOf(s.hall()), 300, 200, 300)).forEach(Cleric::discard);
            CultData.get(server).reset();
            ChurchData.get(server).church = new Church();
            EliteService.dismiss(server);
            RivalService.devClear(level, s.hall(), 200);
            FirstTown.devForget(server);
            force(level, s.hall(), false);
            level.getServer().getPlayerList().remove(p);
        }).thenSucceed();
    }

    private static void force(ServerLevel level, BlockPos at, boolean on) {
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            level.setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, on);
            if (on) level.getChunk((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
        }
    }
}
