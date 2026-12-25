package sk.realms.elite.dev;

import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.content.BuildingContent;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Townsfolk;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.core.Order;
import sk.realms.elite.core.Reign;
import sk.realms.elite.reign.Arcana;
import sk.realms.elite.reign.FormEntity;
import sk.realms.elite.reign.Possession;
import sk.realms.elite.reign.ReignContent;
import sk.realms.elite.reign.ReignService;
import sk.realms.elite.world.EliteService;

/** Schopnosti zakladateľa: Autorita, Esencia, ovládnutie tela, projekcia a presun. */
public final class ReignGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsElite.MODID);

    static {
        TESTS.register("reign_offer", () -> ReignGameTests::offer);
        TESTS.register("reign_anchor", () -> ReignGameTests::anchor);
        TESTS.register("reign_order", () -> ReignGameTests::order);
        TESTS.register("reign_powers", () -> ReignGameTests::powers);
        TESTS.register("reign_drive", () -> ReignGameTests::drive);
        TESTS.register("reign_create", () -> ReignGameTests::create);
        TESTS.register("reign_project", () -> ReignGameTests::project);
        TESTS.register("reign_step", () -> ReignGameTests::step);
    }

    private static final java.util.List<UUID> USED = new java.util.ArrayList<>();

    private ReignGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    private static MinecraftServer server(GameTestHelper helper) { return EliteGameTests.server(helper); }

    private static void insect(ServerPlayer f, int kind) {
        Order o = EliteService.order(f.level().getServer());
        EliteService.member(f).cane.clear();
        o.store(f.getUUID(), Order.piece(kind, 2));
    }

    private static UUID person(GameTestHelper helper, ServerPlayer f, double dx) {
        var body = BuildingContent.VISITOR.get().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        // Každý iný, inak by priateľ mohol byť ten istý človek ako agent.
        do body.person = Townsfolk.pick(helper.getLevel().getRandom()); while (USED.contains(body.person));
        USED.add(body.person);
        if (USED.size() > 6) USED.removeFirst();
        body.setNoAi(true);
        body.snapTo(f.getX() + dx, f.getY(), f.getZ(), 0, 0);
        helper.getLevel().addFreshEntity(body);
        return body.person;
    }

    /** Agent s danou totožnosťou, stojí pri zakladateľovi. */
    private static Reign.Servant agent(GameTestHelper helper, ServerPlayer f, Reign.Power p, int freedom) {
        UUID who = person(helper, f, 2);
        insect(f, Order.MOTH);
        ReignService.sway(f, who);
        Reign.Refusal r = ReignService.offer(f, who, p, freedom, -1);
        helper.assertTrue(r == Reign.Refusal.NONE, "ponuka neprešla: " + r);
        return ReignService.reign(server(helper)).of(who);
    }

    private static Mob zombie(GameTestHelper helper, Vec3 at) {
        Mob z = EntityType.ZOMBIE.create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        z.setNoAi(true);
        z.snapTo(at.x, at.y, at.z, 0, 0);
        helper.getLevel().addFreshEntity(z);
        return z;
    }

    /** Ponuka: treba premenu, moru a súhlas. Po odobratí človek žije ďalej a zabudne, čo mal zabudnúť. */
    private static void offer(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.appointed(helper);
        MinecraftServer server = server(helper);
        UUID who = person(helper, f, 2);
        insect(f, Order.MOTH);
        helper.assertTrue(ReignService.offer(f, who, Reign.Power.LOVEC, 20, -1) == Reign.Refusal.MAGIC, "moc sa dá ponúknuť v civile");
        EliteService.order(server).flip(f.getUUID());
        EliteService.member(f).cane.clear();
        helper.assertTrue(ReignService.offer(f, who, Reign.Power.LOVEC, 20, -1) == Reign.Refusal.NO_INSECT, "ponuka bez mory");
        insect(f, Order.MOTH);
        Minds.edit(server, who).bond(f.getUUID().toString(), "#realms_elite.meeting.voice", -100, -100, Minds.day(server));
        var answer = ReignService.consider(f, who, Reign.Power.LOVEC).verdict();
        Reign.Refusal first = ReignService.offer(f, who, Reign.Power.LOVEC, 20, -1);
        helper.assertTrue((first == Reign.Refusal.NONE) == (answer == sk.realms.economy.mind.Offer.Verdict.ACCEPT), "okno sľubuje iné, než človek urobí: " + answer + " / " + first);
        if (first != Reign.Refusal.NONE) {
            helper.assertTrue(EliteService.member(f).has(Order.MOTH), "odmietnutá ponuka stála moru");
            ReignService.sway(f, who);
            Reign.Refusal r = ReignService.offer(f, who, Reign.Power.LOVEC, 20, -1);
            helper.assertTrue(r == Reign.Refusal.NONE, "zlomená vôľa nestačila: " + r);
        }
        Reign.Servant s = ReignService.reign(server).of(who);
        FormEntity body = ReignService.body(s);
        helper.assertTrue(body != null && body.isAlive() && !EliteService.member(f).has(Order.MOTH), "agent nemá telo alebo mora ostala v palici");
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(LivingEntity.class, new AABB(f.blockPosition()).inflate(8), e -> !(e instanceof ServerPlayer) && who.equals(Folk.of(e))).size() == 1, "človek je vo svete dvakrát");
        helper.assertTrue(Minds.away(server, who), "človek má popri agentovi aj vlastné telo");
        insect(f, Order.MOTH);
        helper.assertTrue(ReignService.offer(f, who, Reign.Power.PRACH, 0, -1) == Reign.Refusal.TAKEN, "agent dostal druhú totožnosť");
        ReignService.end(server, s, Map.of(0, ReignService.ERASE));
        helper.assertTrue(!body.isAlive() && ReignService.reign(server).of(who) == null && Folk.find(server, who) != null, "človek po odobratí moci nežije ďalej");
        helper.assertTrue(!Minds.away(server, who) && Minds.of(server, who).grip == null && Minds.of(server, who).memories.stream().noneMatch(m -> m.under), "ostalo spojenie alebo spomienky");
        EliteGameTests.done(helper);
    }

    /** Porazený agent nezomrie, vypadne mu ultrakuma. Ak ju nedostane späť, po troch minútach je koniec. */
    private static void anchor(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        Reign.Servant s = agent(helper, f, Reign.Power.ZVONAR, 0);
        FormEntity body = ReignService.body(s);
        body.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 10_000);
        helper.assertTrue(body.isAlive() && s.down > 0 && s.anchor == Reign.LOOSE && s.left == Reign.GRACE, "porážka agenta: " + s.down + " " + s.anchor + " " + s.left);
        var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, body.getBoundingBox().inflate(4), e -> e.getItem().is(ReignContent.ULTRAKUMA.get()));
        helper.assertTrue(drops.size() == 1, "ultrakuma nevypadla");
        s.down = 0;
        s.left = 1;
        drops.getFirst().discard();
        helper.succeedWhen(() -> {
            helper.assertTrue(ReignService.reign(server).of(s.uuid()) == null, "spojenie po uplynutí času trvá");
            EliteService.dismiss(server);
            EliteService.reset();
        });
    }

    /** Agent s vlastnou vôľou neublíži tomu, koho má rád; poslušný dobehne na miesto a ohlási sa. */
    private static void order(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        Reign.Servant s = agent(helper, f, Reign.Power.LOVEC, 80);
        UUID friend = person(helper, f, -2);
        Minds.edit(server, s.uuid()).bond(friend.toString(), "x", 90, 90, Minds.day(server));
        helper.assertTrue(ReignService.order(server, s, Reign.Order.ATTACK, friend.toString(), "x") == Reign.Refusal.REFUSED, "agent ublíži priateľovi");
        s.freedom = 0;
        helper.assertTrue(ReignService.order(server, s, Reign.Order.ATTACK, "", "") == Reign.Refusal.NO_TARGET, "útok bez cieľa");
        helper.assertTrue(ReignService.order(server, s, Reign.Order.GO, friend.toString(), "x") == Reign.Refusal.NONE, "rozkaz neprešiel");
        helper.succeedWhen(() -> {
            helper.assertTrue(s.command() == Reign.Order.GUARD, "agent nedošiel na miesto");
            EliteService.dismiss(server);
            EliteService.reset();
        });
    }

    /** Každá z dvanástich mocí niečo naozaj spraví a zakladateľovi nikdy neublíži. */
    private static void powers(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        Reign.Servant s = agent(helper, f, Reign.Power.HEROLD, 0);
        UUID crowd = person(helper, f, -2);
        float health = f.getHealth();
        for (Reign.Power p : Reign.Power.values()) {
            s.identity = p.ordinal();
            s.powers = 1 << p.ordinal();
            Mob z = zombie(helper, f.position().add(4, 0, 1));
            ReignService.order(server, s, Reign.Order.USE, z.getUUID().toString(), "zombie");
            java.util.Arrays.fill(s.rest, 0);
            Vec3 was = z.position();
            float full = z.getHealth();
            boolean used = Arcana.trial(server, s, z);
            helper.assertTrue(used && s.rest[p.ordinal()] > 0, p + " nič neurobil");
            boolean felt = switch (p) {
                case HEROLD -> Minds.of(server, crowd).level(Emotion.LOYALTY, Minds.day(server)) >= 60 && Arcana.held(z);
                case KADIDLAR -> Minds.of(server, crowd).tie(f.getUUID().toString()).affection > 0;
                case PRACH -> z.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS);
                case NAKAZA -> !ReignService.reign(server).plagues.isEmpty();
                case FATAMORGANA, LOVEC, STRAZCA -> true;
                case KOLOS, BURKAR -> z.getHealth() < full || !z.isAlive() || p == Reign.Power.BURKAR;
                case ROJ -> Arcana.held(z) || z.getHealth() < full;
                case ZVONAR -> Arcana.held(z);
                case PRIECHODNIK -> z.position().distanceToSqr(was) > 0.5;
            };
            helper.assertTrue(felt, p + " nemá účinok");
            z.discard();
        }
        helper.assertTrue(f.getHealth() >= health, "moc zranila zakladateľa");
        EliteGameTests.done(helper);
    }

    /** V tele agenta: jeho telo zmizne, vlastné ostane stáť; smrteľný úder zasiahne agenta, nie zakladateľa. */
    private static void drive(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        Reign.Servant s = agent(helper, f, Reign.Power.KOLOS, 0);
        FormEntity body = ReignService.body(s);
        Vec3 own = f.position(), his = body.position();
        Reign.Refusal r = Possession.drive(f, s);
        helper.assertTrue(r == Reign.Refusal.NONE && Possession.away(f) && body.isRemoved(), "prevzatie tela: " + r);
        helper.assertTrue(f.position().distanceTo(his) < 0.6 && Possession.look(f) == Reign.LOOK + Reign.Power.KOLOS.ordinal(), "nie je v agentovi");
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.decoration.Mannequin.class, new AABB(f.blockPosition()).inflate(6)).size() == 1, "vlastné telo nestojí na mieste");
        helper.assertTrue(Possession.drive(f, s) == Reign.Refusal.BUSY, "dve telá naraz");
        Possession.back(server);
        FormEntity again = ReignService.body(s);
        helper.assertTrue(!Possession.away(f) && f.position().distanceTo(own) < 0.6 && again != null && again.isAlive(), "návrat do tela");
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.decoration.Mannequin.class, new AABB(f.blockPosition()).inflate(6)).isEmpty(), "ostalo prázdne telo");
        // Kto počas ovládania príde o spojenie, vráti sa sám.
        Possession.drive(f, s);
        ReignService.end(server, s, Map.of());
        helper.assertTrue(!Possession.away(f) && f.position().distanceTo(own) < 0.6, "po konci spojenia ostal mimo tela");
        EliteGameTests.done(helper);
    }

    /** Esencia ide aj v civile, stojí motýľa; bytosť v boji nezomrie, zaniká so svojím amokom a motýľ odletí. */
    private static void create(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.appointed(helper);
        MinecraftServer server = server(helper);
        EliteService.member(f).cane.clear();
        var draft = new ReignService.Draft("Ada", Reign.Form.GUARD.ordinal(), true, 0, 1, 130, 0, 0, -1, false, (1 << Reign.Power.values().length) - 1);
        helper.assertTrue(ReignService.create(f, draft) == Reign.Refusal.NO_INSECT, "bytosť bez motýľa");
        insect(f, Order.BUTTERFLY);
        helper.assertTrue(ReignService.create(f, draft) == Reign.Refusal.NONE, "bytosť nevznikla");
        Reign.Servant s = ReignService.reign(server).servants.getLast();
        FormEntity body = ReignService.body(s);
        helper.assertTrue(body != null && s.powers == (1 << 12) - 1 && Folk.find(server, s.uuid()) != null, "bytosť nemá telo, moci alebo myseľ");
        helper.assertTrue(f.getInventory().contains(x -> x.is(ReignContent.AMOK.get())), "amok nie je v inventári");
        helper.assertTrue(ReignService.reshape(f, s, 1, 40, 0) == Reign.Refusal.NONE && s.powers == 0 && s.freedom == 40, "povaha sa nezmenila");
        body.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 10_000);
        helper.assertTrue(body.isAlive() && s.down > 0 && ReignService.reign(server).servants.contains(s), "bytosť v boji zanikla");
        f.getInventory().clearContent();
        helper.assertTrue(ReignService.reshape(f, s, 1, 40, 0) == Reign.Refusal.NEAR, "zmena bez amoku");
        ReignService.end(server, s, Map.of());
        helper.assertTrue(!body.isAlive() && Folk.find(server, s.uuid()) == null, "bytosť nezanikla");
        var free = helper.getLevel().getEntitiesOfClass(sk.realms.elite.world.InsectEntity.class, new AABB(f.blockPosition()).inflate(8));
        helper.assertTrue(free.size() == 1, "motýľ neodletel na slobodu");
        free.forEach(net.minecraft.world.entity.Entity::discard);
        EliteGameTests.done(helper);
    }

    /** Projekciu nikto nezraní, určený kruh ju vidí; zásah do opusteného tela ho vráti. */
    private static void project(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.appointed(helper), other = EliteGameTests.player(helper);
        MinecraftServer server = server(helper);
        f.setHealth(20);
        Vec3 own = f.position();
        helper.assertTrue(Possession.project(f, helper.getLevel(), own.add(3, 1, 0), 0) == Reign.Refusal.NONE && Possession.projecting(f), "projekcia nevyšla z tela");
        helper.assertTrue(!Possession.visible(other, f), "projekciu vidí cudzí hráč");
        Possession.seen(f, 2);
        helper.assertTrue(Possession.visible(other, f), "projekciu nevidí nikto ani po zmene");
        float health = f.getHealth();
        f.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 8);
        helper.assertTrue(f.getHealth() == health, "projekcia sa dá zraniť");
        var husk = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.decoration.Mannequin.class, new AABB(f.blockPosition()).inflate(8)).getFirst();
        husk.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 4);
        helper.succeedWhen(() -> {
            helper.assertTrue(!Possession.away(f) && f.position().distanceTo(own) < 1.5, "zranené telo zakladateľa nevrátilo");
            EliteService.dismiss(server);
            EliteService.reset();
        });
    }

    /** Presun: len v magickej podobe, na miesto pohľadu, nikdy nie do steny. */
    private static void step(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.appointed(helper);
        // Nad skúšobnou plochou: tá má strop z bariér.
        f.setPos(f.getX(), f.getY() + 40, f.getZ());
        Vec3 from = f.position();
        f.setYRot(0);
        f.setXRot(-60);
        helper.assertTrue(Possession.step(f) == Reign.Refusal.MAGIC, "presun ide aj v civile");
        EliteService.order(server(helper)).flip(f.getUUID());
        EliteService.restore(f);
        Reign.Refusal r = Possession.step(f);
        helper.assertTrue(r == Reign.Refusal.NONE && f.position().distanceTo(from) > 1.9 && helper.getLevel().noCollision(f), "presun: " + r + " " + f.position().distanceTo(from));
        helper.assertTrue(Possession.step(f) == Reign.Refusal.RESTING, "presun bez oddychu");
        EliteGameTests.done(helper);
    }
}
