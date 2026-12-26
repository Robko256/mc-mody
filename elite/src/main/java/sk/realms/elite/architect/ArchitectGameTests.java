package sk.realms.elite.architect;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.content.BuildingContent;
import sk.realms.economy.content.VenueVisitor;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Happening;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Townsfolk;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.architect.Architect.Command;
import sk.realms.elite.architect.Architect.Power;
import sk.realms.elite.architect.Architect.Refusal;

/** GameTesty Architekta. Je vo svete jeden, preto má každý test vlastné prostredie a na konci po sebe uprace. */
public final class ArchitectGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsElite.MODID);

    static {
        TESTS.register("architect_head", () -> ArchitectGameTests::head);
        TESTS.register("architect_memory", () -> ArchitectGameTests::memory);
        TESTS.register("architect_order", () -> ArchitectGameTests::order);
        TESTS.register("architect_sleep", () -> ArchitectGameTests::sleep);
        TESTS.register("architect_strike", () -> ArchitectGameTests::strike);
        TESTS.register("architect_dream", () -> ArchitectGameTests::dream);
    }

    private ArchitectGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    private static MinecraftServer server(GameTestHelper h) { return h.getLevel().getServer(); }

    private static Architect architect(GameTestHelper h) { return ArchitectService.architect(server(h)); }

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
        ArchitectService.dismiss(server(h));
        Psyche.reset();
        Architect a = architect(h);
        a.minds.clear();
        a.traces.clear();
        a.dreams.clear();
        a.laid.clear();
        a.today.clear();
        a.chosen = "";
        a.command = Command.STOP;
        a.selected = Power.HEAD;
        a.used = 0;
        a.city = -1;
    }

    /** Architekt sa pozerá pozdĺž osi x na miesto, kde bude stáť cieľ. */
    private static ServerPlayer appointed(GameTestHelper h) {
        clear(h);
        server(h).setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        ServerPlayer p = player(h, "architekt-test", 2, 4, -90);
        h.assertTrue(ArchitectService.appoint(p) == Refusal.NONE, "Architekt sa nedal určiť");
        return p;
    }

    private static void done(GameTestHelper h) {
        clear(h);
        server(h).setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true);
        h.succeed();
    }

    private static Refusal use(ServerPlayer p, Power power, boolean sneaking) {
        Psyche.select(p, power.ordinal());
        return Psyche.use(p, sneaking);
    }

    /** Skutočný mešťan s čistou mysľou. */
    private static VenueVisitor townsman(GameTestHelper h, int which, int x, int z) {
        VenueVisitor v = new VenueVisitor(BuildingContent.VISITOR.get(), h.getLevel());
        v.person = new Townsfolk().all(server(h)).stream().filter(Folk.Person::adult).skip(which).findFirst().orElseThrow().id();
        stand(h, v, x, z, 90);
        v.setNoAi(true);
        h.getLevel().addFreshEntity(v);
        Mind m = Minds.edit(server(h), v.person);
        m.feelings.clear();
        m.memories.clear();
        m.ties.clear();
        m.grip = null;
        return v;
    }

    private static Mob mob(GameTestHelper h, EntityType<? extends Mob> type, int x, int z) {
        Mob m = h.spawn(type, new BlockPos(x, 1, z));
        stand(h, m, x, z, 90);
        return m;
    }

    /** Do hlavy sa dostane len k človeku so záznamom mysle; vnútenú emóciu a cudzie puto nechá tak. */
    private static void head(GameTestHelper h) {
        ServerPlayer p = appointed(h), other = player(h, "iny", 5, 4, 90);
        MinecraftServer server = server(h);
        long day = Minds.day(server);
        h.assertTrue(use(p, Power.HEAD, false) == Refusal.PLAYER, "do hlavy hráča sa vstúpiť nesmie");
        h.assertTrue(use(other, Power.HEAD, false) == Refusal.NOT_YOURS, "cudzí hráč moc nemá");
        stand(h, other, 7, 7, 0);
        VenueVisitor v = townsman(h, 6, 5, 4);
        String who = v.person.toString();
        Mind m = Minds.edit(server, v.person);
        m.feel(Emotion.ANGER, 40, "", "", "", day);
        Minds.impose(server, v.person, Emotion.FEAR, 90, "", "Zakladateľ", 3);
        h.assertTrue(use(p, Power.HEAD, false) == Refusal.NONE && architect(h).minds.contains(who), "vstup do hlavy");
        h.assertTrue(p.containerMenu instanceof ArchitectMenu, "okno sa má otvoriť samo");
        ArchitectMenu menu = (ArchitectMenu) p.containerMenu;
        menu.handle(p, ArchitectNetwork.Action.TUNE_DOWN, Emotion.FEAR.ordinal(), "");
        h.assertTrue(m.level(Emotion.FEAR, day) == 90, "vnútený strach patrí Zakladateľovi");
        menu.handle(p, ArchitectNetwork.Action.TUNE_UP, Emotion.AMBITION.ordinal(), "");
        h.assertTrue(m.level(Emotion.AMBITION, day) == 0, "novú emóciu Architekt nevloží");
        menu.handle(p, ArchitectNetwork.Action.TUNE_DOWN, Emotion.ANGER.ordinal(), "");
        h.assertTrue(m.level(Emotion.ANGER, day) == 20, "hnev sa mal stíšiť na polovicu, je " + m.level(Emotion.ANGER, day));
        menu.handle(p, ArchitectNetwork.Action.TUNE_DOWN, Emotion.ANGER.ordinal(), "");
        h.assertTrue(m.level(Emotion.ANGER, day) == 20, "ladiť sa dá raz za deň");
        ArchitectMenu.View seen = ArchitectMenu.view(p);
        h.assertTrue(seen.inside != null && seen.inside.feelings.size() == 2 && ArchitectMenu.view(other).minds.isEmpty(), "obsah hlavy vidí len Architekt");
        Minds.bind(server, v.person, "pan", "akuma", 0);
        h.assertTrue(ArchitectService.lay(p, v.person, Dream.of(5)) == Refusal.OWNED, "ovládnutého drží silnejšia moc");
        Minds.unbind(server, v.person);
        done(h);
    }

    /** Falošná spomienka aj zámok po siedmich dňoch pominú a dôvera sa vráti presne tam, kde bola. */
    private static void memory(GameTestHelper h) {
        ServerPlayer p = appointed(h);
        MinecraftServer server = server(h);
        long day = Minds.day(server);
        VenueVisitor v = townsman(h, 7, 5, 4);
        String who = v.person.toString(), me = p.getUUID().toString();
        Mind m = Minds.edit(server, v.person);
        Minds.happen(server, v.person, Happening.QUARREL, me, "Architekt");
        int trust = m.tie(me).trust, id = m.memories.getFirst().id;
        use(p, Power.HEAD, false);
        ArchitectMenu menu = (ArchitectMenu) p.containerMenu;
        menu.handle(p, ArchitectNetwork.Action.LOCK, id, "");
        h.assertTrue(m.memories.isEmpty() && ArchitectMenu.view(p).inside.memories.getFirst().locked, "zamknutú spomienku si človek nevybaví");
        menu.handle(p, ArchitectNetwork.Action.PLANT, 2, "");
        h.assertTrue(m.memories.size() == 1 && m.memories.getFirst().altered && m.tie(me).trust > trust, "falošná spomienka má zmeniť dôveru");
        menu.handle(p, ArchitectNetwork.Action.PLANT, 0, "");
        h.assertTrue(m.memories.size() == 1, "druhá falošná spomienka v ten istý deň nejde");
        Architect a = architect(h);
        for (Architect.Trace t : a.traces) t.until = day;
        a.day = day - 1;
        ArchitectService.dawn(server);
        h.assertTrue(a.traces.isEmpty() && m.memories.size() == 1 && m.memories.getFirst().id == id && m.tie(me).trust == trust, "po týždni má byť myseľ ako predtým");
        done(h);
    }

    /** Príkaz poslúchne každý tvor, aj nemŕtvy; rana ho zlomí. */
    private static void order(GameTestHelper h) {
        ServerPlayer p = appointed(h);
        Mob zombie = mob(h, EntityType.HUSK, 5, 4);
        zombie.setTarget(p);
        h.assertTrue(use(p, Power.ORDER, false) == Refusal.NONE && Psyche.holds(zombie) && zombie.getTarget() == null, "poslúchnuť má aj zombík");
        zombie.discard();
        Psyche.rested();
        Mob pillager = mob(h, EntityType.PILLAGER, 5, 4);
        pillager.setTarget(p);
        h.assertTrue(use(p, Power.ORDER, false) == Refusal.NONE && Psyche.holds(pillager) && pillager.getTarget() == null, "pillager mal poslúchnuť");
        pillager.setTarget(p);
        h.assertTrue(pillager.getTarget() == null && Psyche.frozen(pillager), "kým príkaz trvá, nikoho nenapadne");
        h.assertTrue(use(p, Power.ORDER, false) == Refusal.COOLDOWN, "príkaz má čakanie");
        h.assertTrue(use(p, Power.ORDER, true) == Refusal.NONE && architect(h).command == Command.CALM, "so zakrádaním sa mení príkaz");
        pillager.hurtServer(h.getLevel(), h.getLevel().damageSources().playerAttack(p), 1);
        h.assertTrue(!Psyche.holds(pillager), "rana má príkaz zlomiť");
        done(h);
    }

    /** Uspatý leží a zobudí ho rana; po odvolaní Architekta je každý hneď voľný. */
    private static void sleep(GameTestHelper h) {
        ServerPlayer p = appointed(h);
        Mob a = mob(h, EntityType.VINDICATOR, 5, 4), b = mob(h, EntityType.PILLAGER, 6, 5);
        h.assertTrue(use(p, Power.SLEEP, false) == Refusal.NONE && Psyche.asleep(a) && Psyche.asleep(b) && a.getPose() == Pose.SLEEPING, "obaja mali zaspať");
        a.hurtServer(h.getLevel(), h.getLevel().damageSources().playerAttack(p), 1);
        h.assertTrue(!Psyche.asleep(a) && a.getPose() == Pose.STANDING && Psyche.asleep(b), "rana prebudí len toho, koho zasiahla");
        ArchitectService.dismiss(server(h));
        h.assertTrue(!Psyche.asleep(b) && b.getPose() == Pose.STANDING, "bez Architekta spánok končí");
        done(h);
    }

    /** Úder zraní a zastaví každého tvora aj nemŕtveho a hráča nechytí dvakrát po sebe. Štít zoberie to, čo zahmlieva myseľ. */
    private static void strike(GameTestHelper h) {
        ServerPlayer p = appointed(h), a = player(h, "a", 4, 5, 0);
        Mob spider = mob(h, EntityType.SPIDER, 5, 4), husk = mob(h, EntityType.HUSK, 3, 6);
        float health = spider.getHealth();
        h.assertTrue(use(p, Power.STRIKE, false) == Refusal.NONE && Psyche.holds(spider) && Psyche.holds(husk) && spider.getHealth() < health, "úder má zraniť a omráčiť každého");
        h.assertTrue(a.hasEffect(MobEffects.SLOWNESS) && a.getHealth() > 0, "hráča má na chvíľu prerušiť");
        a.removeAllEffects();
        Psyche.strike(p);
        h.assertTrue(!a.hasEffect(MobEffects.SLOWNESS), "hráč má byť po údere chvíľu odolný");
        a.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 400));
        a.addEffect(new MobEffectInstance(MobEffects.POISON, 400));
        h.assertTrue(use(p, Power.SHIELD, false) == Refusal.NONE && !a.hasEffect(MobEffects.BLINDNESS) && a.hasEffect(MobEffects.POISON), "štít chráni myseľ, nie telo");
        h.assertTrue(use(p, Power.SHIELD, true) == Refusal.NONE && !Psyche.shielded(), "štít sa dá zhasnúť");
        done(h);
    }

    /** Sen sa prejaví až ráno, jeden na noc; sen celého mesta sa hneď zopakovať nedá. */
    private static void dream(GameTestHelper h) {
        ServerPlayer p = appointed(h);
        MinecraftServer server = server(h);
        long day = Minds.day(server);
        VenueVisitor v = townsman(h, 9, 5, 4);
        String who = v.person.toString();
        Architect a = architect(h);
        a.draft = new Dream(0, 0, 5, 5).number();
        h.assertTrue(use(p, Power.DREAM, false) == Refusal.NONE && a.dreams.get(who) == a.draft, "sen sa mal vložiť");
        Mind m = Minds.edit(server, v.person);
        a.day = day - 1;
        ArchitectService.dawn(server);
        h.assertTrue(m.level(Emotion.FEAR, day) == 0 && a.dreams.containsKey(who), "v ten istý deň sa ešte nič nedeje");
        a.laid.put(who, day - 1);
        a.day = day - 1;
        ArchitectService.dawn(server);
        h.assertTrue(m.level(Emotion.FEAR, day) > 0 && a.dreams.isEmpty() && m.memories.size() == 1, "nočná mora má ráno zanechať strach");
        for (Folk.Person one : new Townsfolk().all(server))
            h.assertTrue(sk.realms.elite.world.Influence.neighbours(server, one.id()).size() > 1, one.name() + " (" + one.age() + ") nepatrí k mestu");
        int n = ArchitectService.layCity(p, v.person, Dream.of(3));
        h.assertTrue(n > 1 && n <= Architect.CITY && a.dreams.size() == n, "celé mesto má snívať to isté, počet " + n);
        h.assertTrue(ArchitectService.layCity(p, v.person, Dream.of(4)) == 0, "sen mesta je raz za týždeň");
        done(h);
    }
}
