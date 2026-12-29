package sk.realms.elite.supreme;

import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.astral.AstralService;
import sk.realms.elite.core.Deed;
import sk.realms.elite.core.Flock;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Supreme;
import sk.realms.elite.core.Term;
import sk.realms.elite.dev.EliteGameTests;
import sk.realms.elite.reign.PlumeNetwork;
import sk.realms.elite.reign.Plumes;
import sk.realms.elite.world.EliteService;

/** Supreme v hre: skutočné čísla sveta, zvolanie na hviezde, spiace moci a úvodná scéna. */
public final class SupremeGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsElite.MODID);

    static {
        TESTS.register("supreme_world", () -> SupremeGameTests::world);
        TESTS.register("supreme_call", () -> SupremeGameTests::call);
        TESTS.register("supreme_sleep", () -> SupremeGameTests::sleep);
        TESTS.register("supreme_prologue", () -> SupremeGameTests::prologue);
    }

    private SupremeGameTests() {
    }

    public static void register(IEventBus bus) { TESTS.register(bus); }

    private static Supreme fresh(GameTestHelper h, ServerPlayer p) {
        SupremeSavedData.get(EliteGameTests.server(h)).supreme = new Supreme();
        Supreme s = SupremeService.supreme(EliteGameTests.server(h));
        s.met = true;
        return s;
    }

    /** Každý čin aj podmienka sa dajú v skutočnom svete zistiť a z majetku vznikne prvý cieľ. */
    private static void world(GameTestHelper h) {
        MinecraftServer server = EliteGameTests.server(h);
        ServerPlayer p = EliteGameTests.appointed(h);
        Supreme s = fresh(h, p);
        Omens w = new Omens(server, p.getUUID());
        int open = 0;
        for (Deed d : Deed.values()) for (Supreme.Target t : w.targets(d)) {
            open++;
            h.assertTrue(w.value(d, t.id()) != Supreme.World.GONE, d + " sa nedá zmerať pre " + t.name());
        }
        h.assertTrue(open >= 4, "vo svete sa dá zadať len " + open + " činov");
        for (Term t : Term.values()) if (!t.act) w.guard(t);
        for (int i = 0; i < 12; i++) h.assertTrue(!w.advice(i).isEmpty(), "rada chýba");
        for (int d = 0; d < 30; d++) SupremeService.day(server, p, s.day + 1);
        h.assertTrue(!s.awake && s.goal == null && s.offers.isEmpty(), "Supreme sa ozval pred hranicou majetku");
        h.assertTrue(EconomyService.state(server).ledger().transfer(sk.realms.economy.core.TxType.NPC_SEED, sk.realms.economy.core.Ledger.ISSUANCE, EconomyService.account(p).id(), 11_000_000, "test", null, 0, 0).ok(), "peniaze sa nepripísali");
        h.assertTrue(Worth.of(server, p.getUUID()) >= 10_000_000, "majetok je " + Worth.of(server, p.getUUID()));
        for (int d = 0; d < 7; d++) SupremeService.day(server, p, s.day + 1);
        h.assertTrue(s.awake && s.offers.size() == 1, "po siedmich dňoch nad hranicou sa neozval");
        SupremeMenu.View v = SupremeMenu.view(p);
        h.assertTrue(v.awake && v.offers.size() == 1 && !v.here, "okno ukazuje niečo iné");
        EliteGameTests.done(h);
    }

    private static void call(GameTestHelper h) {
        EliteGameTests.openAstral(h);
        MinecraftServer server = EliteGameTests.server(h);
        ServerPlayer p = EliteGameTests.appointed(h);
        Supreme s = fresh(h, p);
        h.assertTrue(!SupremeService.call(p), "zvolať sa dal mimo Dvora");
        AstralService.go(p, server.getLevel(AstralService.ASTRAL), SupremeService.STAR, 180);
        h.assertTrue(p.level().getBlockState(p.blockPosition().below()).isSolid() && p.level().getBlockState(p.blockPosition()).isAir(), "na hviezde sa nedá stáť");
        h.assertTrue(SupremeService.call(p), "mora nevyletela");
        h.runAfterDelay(60, () -> {
            h.assertTrue(!SupremeService.near(p), "prišiel, hoci si ho nemá všímať");
            h.assertTrue(s.called, "krok sprievodcu sa nesplnil");
        });
        h.runAfterDelay(150, () -> {
            s.wake(new Omens(server, p.getUUID()), Supreme.Rules.DEFAULT, new java.util.Random(1));
            h.assertTrue(SupremeService.call(p), "druhýkrát mora nevyletela");
        });
        h.runAfterDelay(230, () -> {
            h.assertTrue(SupremeService.near(p), "na zavolanie neprišiel");
            SupremeService.answer(p, SupremeMenu.Action.ADVICE, 0);
            h.assertTrue(s.last.getFirst().startsWith("supreme.advice."), "rada neprišla");
            SupremeService.answer(p, SupremeMenu.Action.TAKE, 0);
            h.assertTrue(s.goal != null, "cieľ sa nedal prijať");
            p.setPos(p.getX() + 14, p.getY(), p.getZ());
        });
        h.runAfterDelay(235, () -> {
            h.assertTrue(!SupremeService.near(p), "ostal, hoci hráč zostúpil z hviezdy");
            EliteGameTests.done(h);
        });
    }

    private static void sleep(GameTestHelper h) {
        EliteGameTests.openAstral(h);
        MinecraftServer server = EliteGameTests.server(h);
        ServerPlayer p = EliteGameTests.appointed(h);
        Supreme s = fresh(h, p);
        s.awake = true;
        Flock f = Plumes.flock(server);
        f.selected = Flock.Might.MOTHFALL.ordinal();
        h.assertTrue(!SupremeService.blocks(p, PlumeNetwork.USE, 0), "moc spí bez príčiny");
        s.asleep = Supreme.AUTHORITY;
        h.assertTrue(SupremeService.blocks(p, PlumeNetwork.USE, 0) && !SupremeService.blocks(p, PlumeNetwork.SUMMON, 0), "spí nesprávna schopnosť");
        h.assertTrue(EliteService.change(p) == sk.realms.elite.core.Order.Refusal.NONE, "premena spí, hoci nemá");
        EliteService.reset();
        s.asleep = Supreme.EVERYTHING;
        h.assertTrue(EliteService.change(p) != sk.realms.elite.core.Order.Refusal.NONE && !EliteService.changing(p), "premenil sa, hoci premena spí");
        Reign.Servant v = new Reign.Servant();
        v.akuma = 1;
        h.assertTrue(SupremeService.blocked(p, v), "akumovi sa dá veliť, hoci Autorita spí");
        h.assertTrue(EliteService.founder(p) && EliteService.member(p) != null, "Elitu nesmie stratiť");
        s.asleep = 0;
        s.goal = null;
        s.offers.clear();
        h.assertTrue(AstralService.spare(p) && s.debt, "za smrť nič nedlží");
        AstralService.reset();
        EliteGameTests.done(h);
    }

    /** Celá scéna: hráč bez moci stojí na hviezde, odíde ako Argos s celou mocou tam, odkiaľ prišiel. */
    private static void prologue(GameTestHelper h) {
        EliteGameTests.openAstral(h);
        MinecraftServer server = EliteGameTests.server(h);
        EliteService.dismiss(server);
        ServerPlayer p = EliteGameTests.player(h);
        fresh(h, p).met = false;
        var from = p.position();
        var level = p.level();
        h.assertTrue(Prologue.start(p), "scéna sa nezačala");
        for (int i = 0; i < 300; i++) Prologue.tick(server);
        h.assertTrue(AstralService.inside(p) && SupremeService.onStar(p, 1) && !EliteService.founder(p), "hráč nestojí na hviezde ako obyčajný človek");
        h.assertTrue(Prologue.where(p) == SupremeNetwork.NEAR, "Supreme neprišiel");
        for (int i = 0; i < 340; i++) Prologue.tick(server);
        h.assertTrue(EliteService.founder(p), "Argosom sa nestal");
        for (int i = 0; i < 500; i++) Prologue.tick(server);
        h.assertTrue(!Prologue.playing(p) && p.level() == level && p.position().distanceTo(from) < 1.5, "nevrátil sa tam, odkiaľ prišiel");
        Supreme s = SupremeService.supreme(server);
        h.assertTrue(EliteService.magic(p) && s.met && !s.awake && s.asleep == 0, "po scéne nemá celú moc");
        // Zopakovať sa dá a nič sa nestratí, ani keď ju hráč preskočí.
        h.assertTrue(Prologue.start(p), "scéna sa nedala zopakovať");
        for (int i = 0; i < 60; i++) Prologue.tick(server);
        Prologue.skip(p);
        for (int i = 0; i < 20; i++) Prologue.tick(server);
        h.assertTrue(!Prologue.playing(p) && EliteService.founder(p) && EliteService.magic(p), "preskočená scéna mu niečo vzala");
        EliteGameTests.done(h);
    }
}
