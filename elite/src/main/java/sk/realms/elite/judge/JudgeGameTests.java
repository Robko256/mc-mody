package sk.realms.elite.judge;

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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.content.BuildingContent;
import sk.realms.economy.content.VenueVisitor;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Happening;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Townsfolk;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.judge.Judge.Kind;
import sk.realms.elite.judge.Judge.Oath;
import sk.realms.elite.judge.Judge.Penalty;
import sk.realms.elite.judge.Judge.Power;
import sk.realms.elite.judge.Judge.Refusal;
import sk.realms.elite.judge.Judge.State;

/** GameTesty Sudcu. Je vo svete jeden, preto má každý test vlastné prostredie a na konci po sebe uprace. */
public final class JudgeGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsElite.MODID);

    static {
        TESTS.register("judge_rules", () -> JudgeGameTests::rules);
        TESTS.register("judge_peace", () -> JudgeGameTests::peace);
        TESTS.register("judge_debt", () -> JudgeGameTests::debt);
        TESTS.register("judge_people", () -> JudgeGameTests::people);
        TESTS.register("judge_duel", () -> JudgeGameTests::duel);
        TESTS.register("judge_circle", () -> JudgeGameTests::circle);
    }

    private JudgeGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    private static MinecraftServer server(GameTestHelper h) { return h.getLevel().getServer(); }

    private static Judge judge(GameTestHelper h) { return JudgeService.judge(server(h)); }

    private static void stand(GameTestHelper h, Entity e, int x, int z, float yaw) {
        BlockPos at = h.absolutePos(new BlockPos(x, 1, z));
        e.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
        e.setYHeadRot(yaw);
    }

    private static ServerPlayer player(GameTestHelper h, String name, int x, int z, float yaw, long money) {
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        ServerPlayer p = new ServerPlayer(server(h), h.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server(h).getPlayerList().placeNewPlayer(connection, p, cookie);
        // Kým klient nehlási načítaný svet, hráč je nezraniteľný.
        p.connection.markClientLoaded();
        stand(h, p, x, z, yaw);
        p.setGameMode(GameType.SURVIVAL);
        String account = EconomyService.account(p).id();
        if (money > 0) h.assertTrue(ledger(h).transfer(TxType.BUYBACK, Ledger.ISSUANCE, account, money, "test", null, EconomyService.day(server(h)), 0).ok(), "peniaze na test");
        return p;
    }

    private static Ledger ledger(GameTestHelper h) { return EconomyService.state(server(h)).ledger(); }

    private static long money(ServerPlayer p) { return EconomyService.account(p).balance(); }

    private static void clear(GameTestHelper h) {
        JudgeService.dismiss(server(h));
        JudgeService.reset();
        Judge j = judge(h);
        j.oaths.clear();
        j.marks.clear();
        j.days.clear();
        j.echoes.clear();
        j.pending.clear();
        j.rules = 1;
        j.used = 0;
        j.selected = Power.OATH;
    }

    private static ServerPlayer appointed(GameTestHelper h, int x, int z, float yaw) {
        clear(h);
        // V pokojnom svete by príšery zmizli a hráči by sa nemohli biť.
        server(h).setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        ServerPlayer p = player(h, "sudca-test", x, z, yaw, 1000);
        h.assertTrue(JudgeService.appoint(p) == Refusal.NONE, "Sudca sa nedal určiť");
        return p;
    }

    private static void done(GameTestHelper h) {
        clear(h);
        server(h).setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true);
        h.succeed();
    }

    private static Refusal use(ServerPlayer p, Power power, boolean sneaking) {
        Edict.select(p, power.ordinal());
        return Edict.use(p, sneaking);
    }

    private static Oath oath(Kind kind, Entity a, Entity b) {
        Oath o = new Oath();
        o.kind = kind;
        o.a = JudgeService.party(a);
        o.b = JudgeService.party(b);
        return o;
    }

    private static void hit(LivingEntity by, LivingEntity victim, float amount) {
        victim.invulnerableTime = 0;
        victim.hurtServer((net.minecraft.server.level.ServerLevel) victim.level(), by instanceof ServerPlayer p ? victim.damageSources().playerAttack(p) : victim.damageSources().mobAttack(by), amount);
    }

    /** Dospelý mešťan: iná skúška mohla niekoho z mesta zabiť, poradie sa posunie a na rad by prišlo dieťa. */
    private static VenueVisitor townsman(GameTestHelper h, int face, int x, int z) {
        VenueVisitor v = h.spawn(BuildingContent.VISITOR.get(), new BlockPos(x, 1, z));
        v.person = new Townsfolk().all(server(h)).stream().filter(Folk.Person::adult).skip(face).findFirst().orElseThrow().id();
        v.setNoAi(true);
        return v;
    }

    /** Pozícia je jedna, cudzí nemá moci, prísaha platí až po súhlase a trvá aj po odvolaní Sudcu. */
    private static void rules(GameTestHelper h) {
        ServerPlayer p = appointed(h, 4, 4, 0), a = player(h, "a", 3, 4, 0, 0), b = player(h, "b", 5, 4, 0, 0);
        h.assertTrue(JudgeService.office(server(h), new Judge.Party()).isEmpty(), "Sudca bez nikoho nablízku si musí vedieť otvoriť okno");
        h.assertTrue(JudgeService.appoint(a) == Refusal.TAKEN, "pozícia je len jedna");
        h.assertTrue(Edict.use(a, false) == Refusal.NOT_YOURS && !JudgeMenu.allowed(a) && !JudgeMenu.view(a).judge, "cudzí má prístup k mociam");
        Oath o = oath(Kind.PEACE, a, b);
        h.assertTrue(JudgeService.propose(a, o) == Refusal.NOT_YOURS, "prísahu ponúka len Sudca");
        h.assertTrue(JudgeService.propose(p, o) == Refusal.WAITING && judge(h).oaths.isEmpty(), "bez súhlasu nesmie nič platiť");
        h.assertTrue(JudgeMenu.allowed(a) && JudgeMenu.view(a).offer != null, "ponuku má vidieť ten, koho sa týka");
        h.assertTrue(JudgeService.answer(a, true) == Refusal.NONE && judge(h).oaths.isEmpty(), "súhlas jedného nestačí");
        h.assertTrue(JudgeService.answer(b, false) == Refusal.NONE && JudgeService.offer(b.getUUID().toString()) == null && judge(h).oaths.isEmpty(), "odmietnutie má ponuku zrušiť");
        o = oath(Kind.PEACE, a, b);
        JudgeService.propose(p, o);
        JudgeService.answer(b, true);
        JudgeService.answer(a, true);
        h.assertTrue(o.active() && judge(h).active().size() == 1, "súhlas oboch má prísahu zapečatiť");
        h.assertTrue(JudgeService.release(a, o.id) == Refusal.EMPTY, "vzájomnú prísahu nezruší jedna strana");
        JudgeService.dismiss(server(h));
        h.assertTrue(o.active(), "prísaha má prežiť odvolanie Sudcu");
        done(h);
    }

    /** Kaucie ležia v úschove; kto udrie prvý, o svoju príde, dostane znak a Sudca mu ho môže odpustiť. */
    private static void peace(GameTestHelper h) {
        ServerPlayer p = appointed(h, 4, 4, 0), a = player(h, "a", 3, 6, 0, 500), b = player(h, "b", 5, 6, 0, 500);
        long world = ledger(h).moneySupply();
        Oath o = oath(Kind.PEACE, a, b);
        o.bail = 600;
        JudgeService.propose(p, o);
        JudgeService.answer(a, true);
        h.assertTrue(JudgeService.answer(b, true) == Refusal.NO_MONEY && !judge(h).oaths.contains(o) && money(a) == 500, "bez peňazí na kauciu sa nesmie nič strhnúť");
        o = oath(Kind.PEACE, a, b);
        o.bail = 200;
        JudgeService.propose(p, o);
        JudgeService.answer(a, true);
        JudgeService.answer(b, true);
        h.assertTrue(o.active() && money(a) == 300 && money(b) == 300, "kaucie majú byť v úschove");
        hit(a, b, 3);
        h.assertTrue(o.state == State.BROKEN && o.breaker.equals(a.getUUID().toString()), "úder má mier porušiť");
        h.assertTrue(money(a) == 300 && money(b) == 700 && ledger(h).balance(JudgeService.ESCROW) == 0 && ledger(h).moneySupply() == world, "kaucie patria poškodenému");
        h.assertTrue(judge(h).marked(a.getUUID().toString(), EconomyService.day(server(h))) && !judge(h).marked(b.getUUID().toString(), 0), "znak má mať len vinník");
        hit(b, a, 3);
        h.assertTrue(money(b) == 700, "po porušení sa už nič nevypláca");
        h.assertTrue(Edict.mark(p, b, false) == Refusal.NO_BREACH, "nevinného Sudca označiť nesmie");
        h.assertTrue(Edict.mark(p, a, true) == Refusal.NONE && judge(h).marks.isEmpty(), "milosť má znak zmazať");
        // Úder ako trest nikdy nezabije.
        a.setHealth(5);
        JudgeService.punish(server(h), JudgeService.party(a), Penalty.STRIKE);
        h.assertTrue(a.isAlive() && a.getHealth() >= 1, "trest nesmie zabiť");
        done(h);
    }

    /** Dlh sa ráta z účtovnej knihy, tovar z batoha; termín rozhodne sám. */
    private static void debt(GameTestHelper h) {
        ServerPlayer p = appointed(h, 4, 4, 0), a = player(h, "a", 3, 4, 0, 500), b = player(h, "b", 5, 4, 0, 0);
        long day = EconomyService.day(server(h));
        Oath o = oath(Kind.DEBT, a, b);
        o.goal = 300;
        JudgeService.propose(p, o);
        JudgeService.answer(a, true);
        JudgeService.answer(b, true);
        h.assertTrue(o.active() && money(a) == 500, "sľub sám peniaze neberie");
        ledger(h).transfer(TxType.TRANSFER, EconomyService.account(a).id(), EconomyService.account(b).id(), 100, "", null, day, EconomyService.time(server(h)));
        JudgeService.settle(server(h), o);
        JudgeService.settle(server(h), o);
        h.assertTrue(o.active() && o.done == 100, "bežný prevod sa má zarátať práve raz, je " + o.done);
        h.assertTrue(JudgeService.fulfil(b, o.id) == Refusal.EMPTY, "za dlžníka neplní nikto iný");
        h.assertTrue(JudgeService.fulfil(a, o.id) == Refusal.NONE && o.state == State.KEPT && money(b) == 300 && money(a) == 200, "zvyšok sa mal doplatiť");
        h.assertTrue(a.hasEffect(MobEffects.HASTE), "splnená prísaha má dať požehnanie");

        Oath bread = oath(Kind.DELIVERY, a, b);
        bread.goal = 5;
        bread.item = "minecraft:bread";
        bread.penalty = Penalty.WEAKNESS;
        JudgeService.propose(p, bread);
        JudgeService.answer(a, true);
        JudgeService.answer(b, true);
        h.assertTrue(JudgeService.fulfil(a, bread.id) == Refusal.NO_ITEM, "bez chleba sa dodať nedá");
        a.getInventory().add(new ItemStack(Items.BREAD, 3));
        h.assertTrue(JudgeService.fulfil(a, bread.id) == Refusal.NONE && bread.done == 3 && bread.active(), "časť dodávky");
        h.assertTrue(count(a) == 0 && count(b) == 3, "tovar sa nesmie stratiť ani zdvojiť");
        a.getInventory().add(new ItemStack(Items.BREAD, 9));
        h.assertTrue(JudgeService.fulfil(a, bread.id) == Refusal.NONE && bread.state == State.KEPT && count(a) == 7 && count(b) == 5, "nad sľub sa nič neberie");

        Oath late = oath(Kind.DELIVERY, a, b);
        late.goal = 5;
        late.item = "minecraft:bread";
        late.penalty = Penalty.WEAKNESS;
        h.assertTrue(JudgeService.seal(server(h), late) == Refusal.NONE, "druhá dodávka");
        late.due = day;
        JudgeService.settle(server(h), late);
        h.assertTrue(late.state == State.BROKEN && a.hasEffect(MobEffects.WEAKNESS), "zmeškaný termín má priniesť dohodnutý trest");
        done(h);
    }

    private static int count(ServerPlayer p) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(Items.BREAD)) n += p.getInventory().getItem(i).getCount();
        return n;
    }

    /** Človek z osady prisahá z vlastnej vôle; ochranca vracia ranu a o ochranu príde, kto sám zaútočí. */
    private static void people(GameTestHelper h) {
        ServerPlayer p = appointed(h, 2, 4, -90);
        VenueVisitor v = townsman(h, 3, 5, 4), w = townsman(h, 4, 5, 7);
        MinecraftServer server = server(h);
        for (VenueVisitor x : new VenueVisitor[]{v, w}) {
            Minds.release(server, x.person, null);
            Minds.unbind(server, x.person);
        }
        Minds.impose(server, v.person, Emotion.FEAR, 100, p.getUUID().toString(), "Sudca", 2);
        Oath forced = oath(Kind.PEACE, v, w);
        Refusal scared = JudgeService.propose(p, forced);
        h.assertTrue(scared == Refusal.BOUND, "zastrašený mocou prisahať nesmie: " + scared);
        Minds.release(server, v.person, null);
        Minds.happen(server, v.person, Happening.OATH_KEPT, p.getUUID().toString(), "Sudca");
        h.assertTrue(use(p, Power.WARD, false) == Refusal.NONE && judge(h).ward(v.person.toString()) != null, "ochrana sa neprijala: " + JudgeService.reason);
        h.assertTrue(use(p, Power.WARD, false) == Refusal.TOMORROW, "ochrana je raz za deň");
        Mob husk = h.spawn(EntityType.HUSK, new BlockPos(6, 1, 5));
        husk.setNoAi(true);
        float before = husk.getHealth();
        hit(husk, v, 4);
        h.assertTrue(husk.getHealth() < before, "ochranca mal ranu vrátiť");
        ServerPlayer a = player(h, "a", 3, 6, 0, 0);
        Oath mine = oath(Kind.WARD, a, p);
        JudgeService.seal(server, mine);
        hit(a, husk, 2);
        h.assertTrue(mine.active(), "príšeru zverenec udrieť smie");
        hit(a, w, 1);
        h.assertTrue(mine.state == State.BROKEN && judge(h).marks.isEmpty(), "zverenec, ktorý zaútočí, príde len o ochranu");
        done(h);
    }

    /** Súboj hráčov sa nekončí smrťou, cudzí doň nezasiahne a útek je prehra. */
    private static void duel(GameTestHelper h) {
        ServerPlayer p = appointed(h, 3, 4, -90), a = player(h, "a", 6, 4, 90, 0), c = player(h, "c", 6, 7, 0, 0);
        h.assertTrue(use(p, Power.DUEL, false) == Refusal.WAITING && !Edict.dueling(p.getUUID().toString()), "súboj čaká na súhlas");
        h.assertTrue(JudgeService.answer(a, true) == Refusal.NONE && Edict.dueling(a.getUUID().toString()), "po súhlase má začať");
        hit(c, a, 5);
        h.assertTrue(a.getHealth() == a.getMaxHealth(), "do súboja nikto nezasiahne");
        hit(p, a, 100);
        h.assertTrue(a.isAlive() && a.getHealth() > 0 && !Edict.dueling(a.getUUID().toString()), "porazený má prežiť");
        h.assertTrue(judge(h).active().size() == 1 && judge(h).active().getFirst().kind == Kind.PEACE && judge(h).active().getFirst().a.id.equals(a.getUUID().toString()), "porazený dlhuje mier");
        Mob husk = h.spawn(EntityType.HUSK, new BlockPos(5, 1, 3));
        husk.setNoAi(true);
        h.assertTrue(Edict.duel(p, husk) == Refusal.NONE, "príšera súboj prijíma vždy");
        stand(h, husk, 30, 3, 0);
        Edict.tick(server(h));
        h.assertTrue(!Edict.dueling(p.getUUID().toString()) && husk.hasEffect(MobEffects.WEAKNESS), "kto ujde z kruhu, prehral");
        done(h);
    }

    /** Záväzok tlmí rany, kým Sudca stojí v kruhu; tribunál platí rovnako pre neho. */
    private static void circle(GameTestHelper h) {
        ServerPlayer p = appointed(h, 4, 4, 0), a = player(h, "a", 5, 4, 0, 0);
        h.assertTrue(use(p, Power.VOW, false) == Refusal.NONE, "záväzok sa nevyznačil");
        hit(a, p, 10);
        h.assertTrue(Math.abs(p.getMaxHealth() - p.getHealth() - 6) < 0.01F, "rana má byť o 40 % menšia, chýba " + (p.getMaxHealth() - p.getHealth()));
        stand(h, p, 10, 4, 0);
        Edict.tick(server(h));
        h.assertTrue(Edict.lasts(server(h)).get(Power.VOW.ordinal()) == 0, "po vykročení má záväzok skončiť");
        stand(h, p, 4, 4, 0);
        h.assertTrue(use(p, Power.TRIBUNAL, false) == Refusal.NONE, "tribunál sa nevyhlásil");
        hit(p, a, 1);
        h.assertTrue(p.hasEffect(MobEffects.WEAKNESS) && !a.hasEffect(MobEffects.WEAKNESS), "zákon platí aj pre Sudcu");
        hit(a, p, 1);
        h.assertTrue(!a.hasEffect(MobEffects.WEAKNESS), "kto sa bráni, neporušil nič");
        h.assertTrue(use(p, Power.TRIBUNAL, true) == Refusal.NONE && Edict.lasts(server(h)).get(Power.TRIBUNAL.ordinal()) == 0, "tribunál sa dá ukončiť");
        done(h);
    }
}
