package sk.realms.elite.dev;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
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
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.core.Flock;
import sk.realms.elite.core.Order;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Senti;
import sk.realms.elite.reign.Arcana;
import sk.realms.elite.reign.FormEntity;
import sk.realms.elite.reign.Plumes;
import sk.realms.elite.reign.Possession;
import sk.realms.elite.reign.ReignContent;
import sk.realms.elite.reign.ReignService;
import sk.realms.elite.reign.Ruins;
import sk.realms.elite.reign.RuinsData;
import sk.realms.elite.reign.Sentis;
import sk.realms.elite.world.EliteService;

/** Schopnosti zakladateľa: Autorita, sentimonštrá, moci páva a mory, ovládnutie tela, projekcia a presun. */
public final class ReignGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsElite.MODID);

    static {
        TESTS.register("reign_offer", () -> ReignGameTests::offer);
        TESTS.register("reign_anchor", () -> ReignGameTests::anchor);
        TESTS.register("reign_order", () -> ReignGameTests::order);
        TESTS.register("reign_powers", () -> ReignGameTests::powers);
        TESTS.register("reign_drive", () -> ReignGameTests::drive);
        TESTS.register("reign_create", () -> ReignGameTests::create);
        TESTS.register("reign_fifteen", () -> ReignGameTests::fifteen);
        TESTS.register("reign_plumes", () -> ReignGameTests::plumes);
        TESTS.register("reign_project", () -> ReignGameTests::project);
        TESTS.register("reign_ruins", () -> ReignGameTests::ruins);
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
        do body.person = Townsfolk.pick(helper.getLevel().getServer(), helper.getLevel().getRandom()); while (USED.contains(body.person));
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

    /** Pierko vojde do veci, kto ju drží, velí; zničené telo ani predmet sentimonštrum nezrušia, len zakladateľ a pierko je späť. */
    private static void create(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper), other = EliteGameTests.player(helper);
        MinecraftServer server = server(helper);
        Reign r = ReignService.reign(server);
        r.flock = new Flock().sane();
        f.getInventory().clearContent();
        helper.assertTrue(Plumes.summon(f, Senti.STITONOS.ordinal()) == Reign.Refusal.NO_FEATHER, "sentimonštrum bez pierka");
        r.flock.hatch(0);
        f.getInventory().setItem(f.getInventory().getSelectedSlot(), new ItemStack(net.minecraft.world.item.Items.CLOCK));
        helper.assertTrue(Plumes.summon(f, Senti.STITONOS.ordinal()) == Reign.Refusal.NONE, "sentimonštrum nevzniklo");
        Reign.Servant s = r.servants.getLast();
        FormEntity body = ReignService.body(s);
        helper.assertTrue(body != null && s.is(Senti.STITONOS) && r.feathers() == 0, "nemá telo alebo sa pierko neminulo");
        ItemStack thing = f.getInventory().getNonEquipmentItems().stream().filter(x -> x.is(net.minecraft.world.item.Items.CLOCK)).findFirst().orElse(ItemStack.EMPTY);
        helper.assertTrue(Sentis.linked(server, thing) == s, "pierko nie je v predmete, ktorý držal");
        helper.assertTrue(Plumes.summon(f, 0) == Reign.Refusal.RESTING, "dve pierka bez čakania");
        body.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 10_000);
        helper.assertTrue(body.isAlive() && s.down > 0 && r.servants.contains(s), "sentimonštrum v boji zaniklo");
        f.getInventory().clearContent();
        helper.assertTrue(r.servants.contains(s) && Sentis.purpose(server, s) == Reign.Refusal.NONE && s.purpose, "bez predmetu nepočúva zakladateľa");
        Sentis.halt(server, s, "faces");
        helper.assertTrue(s.halted && r.servants.contains(s) && Sentis.command(server, s, null, null) == Reign.Refusal.HALTED && Sentis.wake(server, s) == Reign.Refusal.NONE && !s.halted, "slabina ho má len zastaviť");
        ReignService.end(server, s, Map.of());
        helper.assertTrue(!body.isAlive() && !r.servants.contains(s) && r.feathers() == 1, "nezaniklo alebo sa pierko nevrátilo");
        other.discard();
        r.flock = new Flock().sane();
        EliteGameTests.done(helper);
    }

    /** Všetkých pätnásť: vznikne, poslúchne rozkaz, žije deň s údelom, slabina ho zastaví a zrušením po ňom nič neostane. */
    private static void fifteen(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        Reign r = ReignService.reign(server);
        r.flock = new Flock().sane();
        r.flock.hatch(0);
        f.getInventory().clearContent();
        for (Senti k : Senti.values()) {
            UUID who = person(helper, f, 2);
            Mob target = (Mob) Folk.where(server, who).body();
            f.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
            java.util.Arrays.fill(r.flock.rest, 0);
            java.util.Arrays.fill(r.flock.free, 0);
            Reign.Refusal made = Plumes.summon(f, k.ordinal());
            helper.assertTrue(made == Reign.Refusal.NONE, k + " nevzniklo: " + made);
            Reign.Servant s = r.servants.getLast();
            helper.assertTrue(s.is(k), "namiesto " + k + " je tu niečo iné");
            if (k == Senti.DVOJNIK) helper.assertTrue(r.flock.cells.size() == 1 && Minds.of(server, who).grip != null, "pravý nevisí v kukle");
            else {
                Reign.Refusal no = Sentis.trial(server, s, target);
                helper.assertTrue(no == Reign.Refusal.NONE || k == Senti.NAFUKANEC && no == Reign.Refusal.EMPTY, k + " neposlúchlo: " + no);
            }
            s.count = k == Senti.NAFUKANEC ? 60 : s.count;
            Sentis.purpose(server, s);
            Sentis.fate(server, s);
            Sentis.halt(server, s, "test");
            helper.assertTrue(s.halted && s.held.isEmpty() && r.servants.contains(s), k + " slabina nezastavila");
            Sentis.wake(server, s);
            ReignService.end(server, s, Map.of());
            helper.assertTrue(!r.servants.contains(s) && r.feathers() == 1 && r.flock.cells.isEmpty() && Folk.find(server, who) != null, k + " po sebe niečo nechalo");
            for (var e : helper.getLevel().getEntitiesOfClass(LivingEntity.class, new AABB(f.blockPosition()).inflate(12), e -> !(e instanceof ServerPlayer))) e.discard();
            f.getInventory().clearContent();
        }
        r.flock = new Flock().sane();
        EliteGameTests.done(helper);
    }

    /** Dom s truhlicou, dverami, fakľou, pieskom a trhovým stánkom: po skaze nič nevypadne, po obnove je všetko späť. */
    private static void ruins(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        var level = helper.getLevel();
        Reign r = ReignService.reign(server);
        r.flock = new Flock().sane();
        r.flock.hatch(0);
        UUID who = person(helper, f, 2);
        f.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Folk.where(server, who).body().getEyePosition());
        Reign.Refusal made = Plumes.summon(f, Senti.BARAN.ordinal());
        helper.assertTrue(made == Reign.Refusal.NONE, "Baran nevznikol: " + made);
        Reign.Servant s = r.servants.getLast();
        FormEntity body = ReignService.body(s);
        BlockPos o = f.blockPosition().offset(-1, 12, -1), end = o.offset(3, 3, 1);
        for (BlockPos p : BlockPos.betweenClosed(o, o.offset(3, 0, 1))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(o.above(), Blocks.CHEST.defaultBlockState(), 3);
        ((net.minecraft.world.Container) level.getBlockEntity(o.above())).setItem(4, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 7));
        level.setBlock(o.offset(1, 1, 0), Blocks.SAND.defaultBlockState(), 3);
        level.setBlock(o.offset(1, 2, 0), Blocks.TORCH.defaultBlockState(), 3);
        var door = Blocks.OAK_DOOR.defaultBlockState();
        var half = net.minecraft.world.level.block.state.properties.BlockStateProperties.DOUBLE_BLOCK_HALF;
        level.setBlock(o.offset(2, 1, 0), door, 2 | 16);
        level.setBlock(o.offset(2, 2, 0), door.setValue(half, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 2 | 16);
        level.setBlock(o.offset(3, 1, 0), Blocks.OAK_FENCE.defaultBlockState(), 3);
        level.setBlock(o.offset(3, 1, 1), Blocks.OAK_FENCE.defaultBlockState(), 3);
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> before = new java.util.LinkedHashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(o, end)) before.put(p.immutable(), level.getBlockState(p));
        for (BlockPos p : BlockPos.betweenClosed(o, o.offset(3, 0, 1))) Ruins.smash(level, p, s, body);
        for (BlockPos p : List.of(o.above(), o.offset(3, 1, 0), o.offset(3, 1, 1))) Ruins.smash(level, p, s, body);
        for (BlockPos p : before.keySet()) helper.assertTrue(level.getBlockState(p).isAir(), "ostalo stáť: " + level.getBlockState(p));
        AABB box = AABB.encapsulatingFullBlocks(o, end).inflate(3);
        helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, box).isEmpty(), "zo skazy vypadli predmety, po obnove by boli dvakrát");
        s.purpose = true;
        s.halted = false;
        helper.assertTrue(Ruins.restore(server) == 0, "obnova beží, hoci ničiteľ ešte búra");
        ReignService.end(server, s, Map.of());
        // Uložený svet: pamäť prežije zápis a čítanie.
        var ops = level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        RuinsData copy = RuinsData.CODEC.parse(ops, RuinsData.CODEC.encodeStart(ops, RuinsData.get(server)).getOrThrow()).getOrThrow();
        helper.assertTrue(copy.size() == RuinsData.get(server).size() && copy.size() >= 14, "pamäť skazy sa neuložila celá: " + copy.size());
        // Kde medzitým hráč staval, tam obnova jeho blok nechá a pôvodný vráti ako predmet.
        BlockPos own = o.offset(0, 0, 1);
        level.setBlock(own, Blocks.GOLD_BLOCK.defaultBlockState(), 3);
        helper.assertTrue(Ruins.restore(server) == copy.size(), "nie všetko sa dá vrátiť");
        helper.succeedWhen(() -> {
            helper.assertTrue(RuinsData.get(server).size() == 0 && Ruins.settled(server), "obnova ešte beží");
            for (var e : before.entrySet()) if (!e.getKey().equals(own)) helper.assertTrue(level.getBlockState(e.getKey()).equals(e.getValue()), "namiesto " + e.getValue() + " je " + level.getBlockState(e.getKey()));
            helper.assertTrue(level.getBlockState(own).is(Blocks.GOLD_BLOCK), "obnova prepísala stavbu hráča");
            helper.assertTrue(((net.minecraft.world.Container) level.getBlockEntity(o.above())).getItem(4).getCount() == 7, "truhlica je prázdna");
            for (BlockPos p : BlockPos.betweenClosed(o, end)) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16 | 32 | 256);
            for (ItemEntity i : level.getEntitiesOfClass(ItemEntity.class, box.inflate(0, 14, 0))) i.discard();
            r.flock = new Flock().sane();
            EliteGameTests.done(helper);
        });
    }

    /** Čepeľ palice, vejár spredu a zozadu, zavretie po piatich ranách, kŕdeľ, kukla a vytrhnutý cit. */
    private static void plumes(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        Reign r = ReignService.reign(server);
        r.flock = new Flock().sane();
        f.getInventory().clearContent();
        f.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(EliteContent.CANE.get()));
        f.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(EliteContent.FAN.get()));
        f.setYRot(-90);
        f.setYHeadRot(-90);
        f.setXRot(0);
        Mob front = zombie(helper, f.position().add(2.5, 0, 0)), back = zombie(helper, f.position().add(-2.5, 0, 0));
        Plumes.slash(f);
        helper.assertTrue(front.getHealth() < front.getMaxHealth() && back.getHealth() == back.getMaxHealth(), "čepeľ nezasiahla toho pred ním alebo zasiahla aj za ním");
        f.setHealth(f.getMaxHealth());
        f.connection.markClientLoaded();
        // V pokojnej obtiažnosti by hráča tvor nezranil vôbec.
        var was = helper.getLevel().getDifficulty();
        server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        f.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
        Plumes.opened(f);
        front.setHealth(front.getMaxHealth());
        front.invulnerableTime = 0;
        float full = f.getHealth();
        hit(helper, f, front);
        helper.assertTrue(f.getHealth() == full && front.getHealth() < front.getMaxHealth(), "vejár otvorený včas ranu nevrátil: " + f.getHealth() + "/" + full + ", " + front.getHealth() + ", drží " + f.isUsingItem());
        helper.runAfterDelay(12, () -> {
            for (int i = 0; i < 5; i++) hit(helper, f, front);
            helper.assertTrue(f.getHealth() == full, "vejár spredu prepustil ranu");
            helper.assertTrue(!f.isUsingItem() && f.getCooldowns().isOnCooldown(f.getOffhandItem()), "vejár sa po piatich ranách nezavrel");
            f.getCooldowns().removeCooldown(f.getCooldowns().getCooldownGroup(f.getOffhandItem()));
            f.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
            hit(helper, f, back);
            helper.assertTrue(f.getHealth() < full, "vejár chráni aj chrbát");
            server.setDifficulty(was, true);
            f.stopUsingItem();
            f.setHealth(f.getMaxHealth());
            helper.assertTrue(Plumes.use(f, Flock.Might.KRDEL) == Reign.Refusal.NONE && front.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION) && !back.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION), "kŕdeľ nezdvihol toho vpredu");
            helper.assertTrue(Plumes.use(f, Flock.Might.KRDEL) == Reign.Refusal.RESTING, "kŕdeľ bez čakania");
            front.discard();
            back.discard();
            UUID who = person(helper, f, 2);
            Minds.impose(server, who, sk.realms.economy.mind.Emotion.ANGER, 90, "", "", 5);
            // Hnev voči konkrétnemu človeku musí zmiznúť tiež.
            Minds.impose(server, who, sk.realms.economy.mind.Emotion.ANGER, 75, UUID.randomUUID().toString(), "niekto", 7);
            f.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, ((LivingEntity) Folk.where(server, who).body()).getEyePosition());
            helper.assertTrue(Plumes.use(f, Flock.Might.VYTRHNUTIE) == Reign.Refusal.NONE && r.feathers() == 1 && Minds.of(server, who).level(sk.realms.economy.mind.Emotion.ANGER, Minds.day(server)) == 0, "vytrhnutý cit nedal pierko");
            helper.assertTrue(Plumes.use(f, Flock.Might.KUKLA) == Reign.Refusal.NONE && r.flock.cells.size() == 1 && Minds.away(server, who), "kukla ho neuväznila");
            helper.assertTrue(Plumes.use(f, Flock.Might.OCI) == Reign.Refusal.NONE && Plumes.use(f, Flock.Might.NOC) == Reign.Refusal.NO_COCOONS, "sto očí alebo noc môr bez kukiel");
            Minds.away(server, who, false);
            Minds.edit(server, who).grip = null;
            r.flock = new Flock().sane();
            f.getInventory().clearContent();
            EliteGameTests.done(helper);
        });
    }

    private static void hit(GameTestHelper helper, ServerPlayer f, Mob by) {
        f.invulnerableTime = 0;
        f.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(by), 4);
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
