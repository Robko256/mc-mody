package sk.realms.elite.beast;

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
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.beast.Beast.Breed;
import sk.realms.elite.beast.Beastlord.Aspect;
import sk.realms.elite.beast.Beastlord.Friend;
import sk.realms.elite.beast.Beastlord.Power;
import sk.realms.elite.beast.Beastlord.Refusal;
import sk.realms.elite.beast.Beastlord.State;

/** GameTesty Vládcu svorky. Je vo svete jeden, preto má každý test vlastné prostredie a na konci po sebe uprace. */
public final class BeastGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsElite.MODID);

    static {
        TESTS.register("beast_bond", () -> BeastGameTests::bond);
        TESTS.register("beast_home", () -> BeastGameTests::home);
        TESTS.register("beast_order", () -> BeastGameTests::order);
        TESTS.register("beast_loyal", () -> BeastGameTests::loyal);
        TESTS.register("beast_death", () -> BeastGameTests::death);
        TESTS.register("beast_aspect", () -> BeastGameTests::aspect);
        TESTS.register("beast_border", () -> BeastGameTests::border);
        TESTS.register("beast_gate", () -> BeastGameTests::gate);
        TESTS.register("beast_ride", () -> BeastGameTests::ride);
        TESTS.register("beast_trail", () -> BeastGameTests::trail);
    }

    private BeastGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    private static MinecraftServer server(GameTestHelper h) { return h.getLevel().getServer(); }

    private static Beastlord lord(GameTestHelper h) { return BeastService.record(server(h)); }

    private static void stand(GameTestHelper h, Entity e, int x, int z, float yaw) {
        BlockPos at = h.absolutePos(new BlockPos(x, 1, z));
        e.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
        e.setYHeadRot(yaw);
        e.setOnGround(true);
    }

    private static ServerPlayer player(GameTestHelper h, String name, int x, int z, float yaw) {
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        ServerPlayer p = new ServerPlayer(server(h), h.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server(h).getPlayerList().placeNewPlayer(connection, p, cookie);
        p.connection.markClientLoaded();
        stand(h, p, x, z, yaw);
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }

    private static void clear(GameTestHelper h) {
        BeastService.dismiss(server(h));
        for (Mob m : Pack.loaded()) m.discard();
        Pack.reset();
        Wild.reset();
        Beastlord b = lord(h);
        b.pack.clear();
        b.border = null;
        b.alpha = false;
        b.command = Beastlord.Command.FOLLOW;
        b.aspect = Aspect.WINGS;
        b.used = b.joined = b.lost = 0;
        b.rode = false;
    }

    /** Vládca sa pozerá pozdĺž osi x na miesto, kde stojí cieľ. */
    private static ServerPlayer appointed(GameTestHelper h) {
        clear(h);
        server(h).setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        ServerPlayer p = player(h, "vladca-test", 2, 4, -90);
        h.assertTrue(BeastService.appoint(p) == Refusal.NONE, "Vládca sa nedal určiť");
        return p;
    }

    private static void done(GameTestHelper h) {
        clear(h);
        server(h).setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true);
        h.succeed();
    }

    private static Refusal use(ServerPlayer p, Power power, boolean sneaking) {
        Wild.select(p, power.ordinal());
        return Wild.use(p, sneaking);
    }

    private static <T extends Mob> T spawn(GameTestHelper h, EntityType<T> type, int x, int z) {
        T m = h.spawn(type, new BlockPos(x, 1, z));
        stand(h, m, x, z, 90);
        m.setNoAi(true);
        return m;
    }

    private static void eq(GameTestHelper h, Object want, Object got, String what) { h.assertTrue(want.equals(got), what + ": čakal som " + want + ", je " + got); }

    // ------------------------------------------------------------------ testy

    /** Divoké zviera sa pridá samo; cudzie, človek a príšera nie. */
    private static void bond(GameTestHelper h) {
        ServerPlayer p = appointed(h);
        Wolf wolf = spawn(h, EntityType.WOLF, 5, 4);
        p.setXRot(20);
        eq(h, Refusal.NONE, use(p, Power.BOND, false), "vlk");
        h.assertTrue(!wolf.isTame() && Kin.of(wolf) != null, "Vlk má byť v svorke bez krotenia");
        eq(h, 1, lord(h).points(), "body");
        eq(h, Refusal.ALREADY, use(p, Power.BOND, false), "druhý raz");
        wolf.discard();
        Wolf foreign = spawn(h, EntityType.WOLF, 5, 4);
        foreign.tame(player(h, "cudzi-test", 1, 1, 0));
        eq(h, Refusal.OWNED, use(p, Power.BOND, false), "cudzí pes");
        foreign.discard();
        Mob villager = spawn(h, EntityType.VILLAGER, 5, 4);
        eq(h, true, use(p, Power.BOND, false) != Refusal.NONE, "dedinčan");
        villager.discard();
        for (int i = 0; i < 4; i++) eq(h, Refusal.NONE, Pack.take(p, spawn(h, BeastContent.type(Breed.BALVANEC), 6, 1 + i)), "balvanec " + i);
        eq(h, Refusal.LIMIT, Pack.take(p, spawn(h, BeastContent.type(Breed.BALVANEC), 6, 6)), "nad 24 bodov");
        done(h);
    }

    /** Domov odíde celé zviera a vráti sa to isté; stará kópia tela už neplatí. */
    private static void home(GameTestHelper h) {
        ServerPlayer p = appointed(h);
        Mob beast = spawn(h, BeastContent.type(Breed.PAHREBNIK), 5, 4);
        eq(h, Refusal.NONE, Pack.take(p, beast), "puto");
        beast.setHealth(12);
        Friend f = lord(h).pack.getFirst();
        Kin old = Kin.of(beast);
        eq(h, Refusal.NONE, Pack.send(server(h), f), "domov");
        h.assertTrue(beast.isRemoved() && f.state == State.HOME && lord(h).points() == 0, "Zviera má byť doma a mimo sveta");
        eq(h, Refusal.NONE, Pack.call(p, f, null), "späť");
        Mob back = Pack.body(f.id);
        h.assertTrue(back != null && back.isAlive() && back.getType() == beast.getType(), "Vrátiť sa má ten istý druh");
        h.assertTrue(back.getHealth() > 12 && back.getHealth() < back.getMaxHealth(), "Zranenie sa má zahojiť len čiastočne, zdravie " + back.getHealth());
        Mob copy = spawn(h, BeastContent.type(Breed.PAHREBNIK), 7, 7);
        copy.setData(BeastContent.KIN, old);
        h.assertTrue(!Pack.joined(copy, old, h.getLevel()), "Stará kópia sa nesmie vrátiť do sveta");
        copy.discard();
        done(h);
    }

    /** Svorka ide na určený cieľ, sama na človeka nie. */
    private static void order(GameTestHelper h) {
        ServerPlayer p = appointed(h);
        Mob beast = spawn(h, BeastContent.type(Breed.BALVANEC), 3, 6);
        Pack.take(p, beast);
        Mob villager = spawn(h, EntityType.VILLAGER, 6, 4);
        eq(h, Refusal.PEOPLE, use(p, Power.ORDER, false), "dedinčan");
        villager.discard();
        Mob zombie = spawn(h, EntityType.HUSK, 6, 4);
        zombie.setHealth(6);
        beast.setNoAi(false);
        eq(h, Refusal.NONE, use(p, Power.ORDER, false), "príšera");
        h.assertTrue(beast.getTarget() == zombie, "Balvanec má ísť na príšeru");
        h.succeedWhen(() -> {
            h.assertTrue(!zombie.isAlive(), "Príšera ešte žije");
            eq(h, 1, lord(h).pack.getFirst().wins, "víťazstvá");
            done(h);
        });
    }

    /** Zver Vládcu nikdy nenapadne, Vládca vlastných nezraní. */
    private static void loyal(GameTestHelper h) {
        ServerPlayer p = appointed(h);
        Mob bear = spawn(h, EntityType.POLAR_BEAR, 6, 4), spider = spawn(h, EntityType.SPIDER, 6, 6);
        bear.setTarget(p);
        spider.setTarget(p);
        h.assertTrue(bear.getTarget() == null && spider.getTarget() == null, "Zver nesmie ísť na Vládcu");
        ServerPlayer other = player(h, "iny-test", 1, 1, 0);
        bear.setTarget(other);
        h.assertTrue(bear.getTarget() == other, "Na iného hráča ísť smie");
        Pack.take(p, bear);
        float before = bear.getHealth();
        bear.hurtServer(h.getLevel(), h.getLevel().damageSources().playerAttack(p), 5);
        eq(h, before, bear.getHealth(), "zdravie vlastného");
        done(h);
    }

    /** Smrť je navždy. */
    private static void death(GameTestHelper h) {
        ServerPlayer p = appointed(h);
        Mob fox = spawn(h, EntityType.FOX, 5, 4);
        Pack.take(p, fox);
        fox.kill(h.getLevel());
        h.assertTrue(lord(h).pack.isEmpty() && lord(h).lost == 1, "Padlý už v svorke nie je");
        done(h);
    }

    /** Aspekt treba mať od koho vziať a po ňom nič neostane. */
    private static void aspect(GameTestHelper h) {
        ServerPlayer p = appointed(h);
        double armor = p.getAttributeValue(Attributes.ARMOR), size = p.getAttributeValue(Attributes.SCALE);
        lord(h).aspect = Aspect.STONE;
        eq(h, Refusal.NO_BEAST, use(p, Power.ASPECT, false), "bez Balvanca");
        Pack.take(p, spawn(h, BeastContent.type(Breed.BALVANEC), 6, 6));
        eq(h, Refusal.NONE, use(p, Power.ASPECT, false), "s Balvancom");
        h.assertTrue(p.getAttributeValue(Attributes.ARMOR) >= armor + 16, "Skala má dať pancier");
        eq(h, BeastService.LOOK + 2 + Aspect.STONE.ordinal(), BeastService.look(server(h)), "podoba");
        eq(h, Refusal.NONE, use(p, Power.ASPECT, false), "koniec");
        eq(h, Refusal.NONE, use(p, Power.ALPHA, false), "späť na Lovca");
        eq(h, armor, p.getAttributeValue(Attributes.ARMOR), "pancier po aspekte");
        eq(h, size, p.getAttributeValue(Attributes.SCALE), "veľkosť po aspekte");
        done(h);
    }

    /** Cudzí v divočine: najprv varovanie, potom na neho ide zver; hosť smie. */
    private static void border(GameTestHelper h) {
        ServerPlayer p = appointed(h), other = player(h, "drevorubac-test", 5, 5, 0);
        Mob bear = spawn(h, EntityType.POLAR_BEAR, 7, 7);
        eq(h, Refusal.NONE, use(p, Power.BORDER, false), "hranica");
        lord(h).border.guests.add(other.getUUID().toString());
        Wild.trespass(other, other.position());
        Wild.trespass(other, other.position());
        h.runAfterDelay(65, () -> {
            Wild.trespass(other, other.position());
            h.assertTrue(bear.getTarget() == null, "Hosť smie rúbať");
            lord(h).border.guests.clear();
            Wild.trespass(other, other.position());
            h.assertTrue(bear.getTarget() == null, "Prvý raz len varovanie");
        });
        h.runAfterDelay(135, () -> {
            Wild.trespass(other, other.position());
            h.assertTrue(bear.getTarget() == other, "Druhý raz má prísť zver");
            done(h);
        });
    }

    /** Bránou prídu všetci, čo sú doma. */
    private static void gate(GameTestHelper h) {
        ServerPlayer p = appointed(h);
        stand(h, p, 1, 4, -90);
        for (int i = 0; i < 3; i++) Pack.take(p, spawn(h, EntityType.FOX, 5, 3 + i));
        eq(h, Refusal.NONE, use(p, Power.GATE, true), "odchod");
        eq(h, 3, lord(h).count(State.HOME), "doma");
        Wild.reset();
        eq(h, Refusal.NONE, use(p, Power.GATE, false), "návrat");
        eq(h, 0, lord(h).count(State.FIELD), "brána najprv rastie");
        h.runAfterDelay(80, () -> {
            eq(h, 3, lord(h).count(State.FIELD), "vonku");
            eq(h, 3, Pack.loaded().size(), "tiel");
            done(h);
        });
    }

    /** Na Perorožcovi zo svorky jazdí Vládca, na divokom nikto. */
    private static void ride(GameTestHelper h) {
        ServerPlayer p = appointed(h);
        p.getInventory().clearContent();
        Mob horn = spawn(h, BeastContent.type(Breed.PEROROZEC), 5, 4);
        horn.interact(p, net.minecraft.world.InteractionHand.MAIN_HAND, Vec3.ZERO);
        h.assertTrue(!p.isPassenger(), "Na divokého sa nenasadá");
        Pack.take(p, horn);
        horn.interact(p, net.minecraft.world.InteractionHand.MAIN_HAND, Vec3.ZERO);
        h.assertTrue(p.getVehicle() == horn, "Vládca má sedieť v sedle");
        h.assertTrue(horn.getControllingPassenger() == p, "Vládca má Perorožca riadiť");
        h.assertTrue(lord(h).rode, "Sprievodca má o jazde vedieť");
        p.stopRiding();
        done(h);
    }

    /** Stopu nájde len tam, kde niekto šiel. */
    private static void trail(GameTestHelper h) {
        ServerPlayer p = appointed(h);
        eq(h, Refusal.NO_TRAIL, use(p, Power.TRAIL, false), "prázdne miesto");
        Mob who = spawn(h, EntityType.PIG, 7, 7);
        Vec3 at = p.position();
        Wild.walked(h.getLevel(), who, List.of(at.add(1, 0, 0), at.add(2, 0, 0), at.add(3, 0, 0), at.add(4, 0, 0)));
        eq(h, Refusal.NONE, use(p, Power.TRAIL, false), "stopa");
        Vec3 goal = Wild.scent(p, 0);
        h.assertTrue(goal != null && goal.x > at.x + 3, "Svorka má ísť po smere stopy");
        eq(h, Refusal.NONE, use(p, Power.TRAIL, false), "koniec");
        h.assertTrue(Wild.scent(p, 0) == null, "Hľadanie sa skončilo");
        done(h);
    }
}
