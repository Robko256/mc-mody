package sk.realms.elite.phantom;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.content.BuildingContent;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.phantom.Phantom.Face;
import sk.realms.elite.phantom.Phantom.Power;
import sk.realms.elite.phantom.Phantom.Refusal;

/** GameTesty Prízraka. Je vo svete jeden, preto má každý test vlastné prostredie a na konci po sebe uprace. */
public final class PhantomGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsElite.MODID);

    static {
        TESTS.register("phantom_rules", () -> PhantomGameTests::rules);
        TESTS.register("phantom_face", () -> PhantomGameTests::face);
        TESTS.register("phantom_decoys", () -> PhantomGameTests::decoys);
        TESTS.register("phantom_wall", () -> PhantomGameTests::wall);
        TESTS.register("phantom_army", () -> PhantomGameTests::army);
        TESTS.register("phantom_death", () -> PhantomGameTests::death);
    }

    private PhantomGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    private static MinecraftServer server(GameTestHelper h) { return h.getLevel().getServer(); }

    private static Phantom phantom(GameTestHelper h) { return PhantomService.phantom(server(h)); }

    private static void stand(GameTestHelper h, Entity e, int x, int z, float yaw) {
        BlockPos at = h.absolutePos(new BlockPos(x, 1, z));
        e.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
        e.setYHeadRot(yaw);
    }

    private static ServerPlayer player(GameTestHelper h, int x, int z, float yaw) {
        // Bežný skúšobný hráč sa vždy tvári ako tvorivý a príšery by si ho nevšímali.
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "prizrak-test"), false);
        ServerPlayer p = new ServerPlayer(server(h), h.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server(h).getPlayerList().placeNewPlayer(connection, p, cookie);
        stand(h, p, x, z, yaw);
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }

    private static void clear(GameTestHelper h) {
        PhantomService.dismiss(server(h));
        Guile.reset();
        Phantom p = phantom(h);
        p.faces.clear();
        p.days.clear();
        p.worn = p.chosen = p.used = 0;
        p.selected = Power.FACE;
    }

    private static ServerPlayer appointed(GameTestHelper h, int x, int z, float yaw) {
        clear(h);
        // V pokojnom svete si príšery hráča nevšímajú a test by nič nedokázal.
        server(h).setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        ServerPlayer p = player(h, x, z, yaw);
        h.assertTrue(PhantomService.appoint(p) == Refusal.NONE, "Prízrak sa nedal určiť");
        return p;
    }

    private static void done(GameTestHelper h) {
        clear(h);
        server(h).setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true);
        h.succeed();
    }

    private static Refusal use(ServerPlayer p, Power power, boolean sneaking) {
        Guile.select(p, power.ordinal());
        return Guile.use(p, sneaking);
    }

    private static <T extends Entity> List<T> near(GameTestHelper h, Class<T> type) { return h.getLevel().getEntitiesOfClass(type, new AABB(h.absolutePos(new BlockPos(4, 1, 4))).inflate(24), e -> !e.isRemoved()); }

    private static void rules(GameTestHelper h) {
        ServerPlayer p = appointed(h, 4, 4, 0), other = player(h, 1, 1, 0);
        h.assertTrue(phantom(h).faces.size() == 3, "chýbajú tri životy na začiatok");
        h.assertTrue(PhantomService.appoint(other) == Refusal.TAKEN, "pozícia je len jedna");
        h.assertTrue(Guile.use(other, false) == Refusal.NOT_YOURS && !PhantomMenu.view(other).mine, "cudzí má prístup ku klamom");
        h.assertTrue(PhantomService.dismiss(server(h)) == Refusal.NONE && phantom(h).worn == 0, "po uvoľnení ostala tvár");
        done(h);
    }

    /** Pre ľudí je iná osoba; ukradnutá tvár nesie ID predlohy; útok ju strhne. Účet a UUID ostávajú. */
    private static void face(GameTestHelper h) {
        ServerPlayer p = appointed(h, 1, 4, -90);
        UUID me = p.getUUID();
        h.assertTrue(Minds.guise(p).id().equals(me.toString()), "bez tváre má byť sám sebou");
        h.assertTrue(use(p, Power.FACE, false) == Refusal.NONE, "tvár sa nenasadila");
        Face f = phantom(h).worn();
        h.assertTrue(f != null && Minds.guise(p).id().equals(f.person) && !f.person.equals(me.toString()) && p.getUUID().equals(me), "ľudia majú vidieť inú osobu");
        h.assertTrue(phantom(h).reshape(f.id, 1, 1, "") == Refusal.BUSY && phantom(h).burn(f.id) == Refusal.BUSY, "nasadená tvár sa nesmie meniť");
        h.assertTrue(Guile.use(p, false) == Refusal.NONE && phantom(h).worn == 0, "tvár sa nedá zložiť");
        h.assertTrue(Guile.use(p, false) == Refusal.COOLDOWN, "tvár nemá čakanie");
        Mob clerk = h.spawn(BuildingContent.STAFF.get(), new BlockPos(4, 1, 4));
        clerk.setNoAi(true);
        h.assertTrue(Guile.steal(p, player(h, 7, 7, 0)) == Refusal.PLAYER, "tvár hráča sa kradnúť nesmie");
        h.assertTrue(use(p, Power.STEAL, false) == Refusal.NONE, "krádež tváre zlyhala");
        h.assertTrue(phantom(h).worn().real.equals(clerk.getUUID().toString()) && phantom(h).faces.size() == 4, "ukradnutá tvár nesedí");
        Mob husk = h.spawn(EntityType.HUSK, new BlockPos(2, 1, 6));
        husk.setNoAi(true);
        h.runAfterDelay(65, () -> {
            p.hurtServer(h.getLevel(), h.getLevel().damageSources().mobAttack(husk), 2);
            h.assertTrue(phantom(h).worn == 0, "útok tvár nestrhol");
            husk.discard();
            clerk.discard();
            done(h);
        });
    }

    private static void decoys(GameTestHelper h) {
        ServerPlayer p = appointed(h, 4, 4, 0);
        Mob husk = h.spawn(EntityType.HUSK, new BlockPos(6, 1, 6));
        husk.setNoAi(true);
        husk.setTarget(p);
        h.assertTrue(husk.getTarget() == p, "príšera nemá cieľ");
        h.assertTrue(use(p, Power.DECOYS, true) == Refusal.NONE, "dvojníci sa nezjavili");
        List<Figment> all = near(h, Figment.class);
        h.assertTrue(all.size() == 3, "dvojníkov má byť práve troch");
        h.assertTrue(husk.getTarget() instanceof Figment, "príšera dvojníkovi nenaletela");
        Figment f = (Figment) husk.getTarget();
        h.assertTrue(!f.hurtServer(h.getLevel(), h.getLevel().damageSources().playerAttack(p), 1) && !f.isRemoved(), "vlastný úder dvojníka zrušil");
        // Predmety zo susedných testov môžu ležať v dosahu; dvojník nesmie pridať žiadny ďalší.
        var foreign = h.spawnItem(net.minecraft.world.item.Items.STICK, new BlockPos(4, 1, 20));
        var before = near(h, net.minecraft.world.entity.item.ItemEntity.class);
        h.assertTrue(before.contains(foreign), "cudzí predmet nie je v dosahu");
        f.hurtServer(h.getLevel(), h.getLevel().damageSources().mobAttack(husk), 1);
        h.assertTrue(f.isRemoved(), "dvojník sa nerozplynul");
        h.assertTrue(before.containsAll(near(h, net.minecraft.world.entity.item.ItemEntity.class)), "dvojník po sebe niečo nechal");
        foreign.discard();
        husk.discard();
        clear(h);
        h.assertTrue(near(h, Figment.class).isEmpty(), "po uvoľnení ostali dvojníci");
        h.succeed();
    }

    /** Stena vyplní dvere v múre, bloky ostanú vzduchom, prejsť sa dá a príšera cez ňu nevidí. */
    private static void wall(GameTestHelper h) {
        ServerPlayer p = appointed(h, 4, 1, 0);
        for (int x = 0; x < 9; x++) for (int y = 1; y < 6; y++) if (x != 4 || y > 2) h.setBlock(new BlockPos(x, y, 5), Blocks.STONE_BRICKS);
        Mob husk = h.spawn(EntityType.HUSK, new BlockPos(4, 1, 7));
        husk.setNoAi(true);
        husk.setTarget(p);
        h.assertTrue(husk.getTarget() == p, "príšera nemá cieľ");
        h.assertTrue(use(p, Power.WALL, false) == Refusal.NONE, "stena nestojí");
        FalseWall w = near(h, FalseWall.class).getFirst();
        h.assertTrue(w.has(0, 0) && w.has(0, 1) && !w.has(0, 2) && !w.has(1, 0), "stena nevyplnila práve dvere: " + w.blockPosition());
        h.assertTrue(w.block().is(Blocks.STONE_BRICKS), "stena nevyzerá ako múr");
        h.assertBlockPresent(Blocks.AIR, new BlockPos(4, 1, 5));
        h.assertTrue(husk.getTarget() == null, "príšera vidí cez stenu");
        husk.setTarget(p);
        h.assertTrue(husk.getTarget() == null, "príšera si cez stenu znova všimla");
        h.assertTrue(use(p, Power.WALL, true) == Refusal.NONE && w.isRemoved(), "stena sa nedá zrušiť");
        husk.setTarget(p);
        h.assertTrue(husk.getTarget() == p, "bez steny má vidieť");
        husk.discard();
        for (int x = 0; x < 9; x++) for (int y = 1; y < 6; y++) h.setBlock(new BlockPos(x, y, 5), Blocks.AIR);
        done(h);
    }

    private static void army(GameTestHelper h) {
        ServerPlayer p = appointed(h, 4, 1, 0);
        Mob husk = h.spawn(EntityType.HUSK, new BlockPos(1, 1, 7));
        husk.setNoAi(true);
        husk.setTarget(p);
        h.assertTrue(use(p, Power.ARMY, false) == Refusal.NONE, "armáda nenastúpila");
        h.assertTrue(use(p, Power.ARMY, false) == Refusal.TOMORROW, "armáda má byť raz za deň");
        FalseArmy a = near(h, FalseArmy.class).getFirst();
        h.runAfterDelay(15, () -> {
            h.assertTrue(husk.getTarget() == null, "príšera armáde neuverila");
            int first = -1;
            for (int i = 0; i < FalseArmy.FIGURES && first < 0; i++) if (a.figure(i, 0) != null) first = i;
            h.assertTrue(first >= 0, "nestojí ani jeden vojak");
            int one = first;
            Vec3 at = a.figure(one, 0);
            husk.snapTo(at.x, at.y, at.z);
            h.runAfterDelay(4, () -> {
                h.assertTrue(!a.stands(one), "vojak sa po dotyku nerozplynul");
                husk.setTarget(p);
                h.assertTrue(husk.getTarget() == p, "kto klam odhalil, nemá sa báť");
                husk.discard();
                done(h);
            });
        });
    }

    private static void death(GameTestHelper h) {
        ServerPlayer p = appointed(h, 4, 4, 0);
        Mob husk = h.spawn(EntityType.HUSK, new BlockPos(6, 1, 6));
        husk.setNoAi(true);
        husk.setTarget(p);
        h.assertTrue(use(p, Power.DEATH, false) == Refusal.NONE && p.isAlive(), "falošná smrť zlyhala");
        h.assertTrue(husk.getTarget() == null && Guile.hidden(), "nezmizol");
        husk.setTarget(p);
        h.assertTrue(husk.getTarget() == null, "príšera vidí neviditeľného");
        h.assertTrue(near(h, Figment.class).size() == 1, "chýba telo");
        p.attack(husk);
        h.assertTrue(!Guile.hidden(), "útok ho mal prezradiť");
        husk.discard();
        done(h);
    }
}
