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
import sk.realms.elite.core.Akuma;
import sk.realms.elite.core.Order;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Senti;
import sk.realms.elite.reign.FormEntity;
import sk.realms.elite.reign.Mights;
import sk.realms.elite.reign.Plumes;
import sk.realms.elite.reign.Possession;
import sk.realms.elite.reign.ReignContent;
import sk.realms.elite.reign.ReignService;
import sk.realms.elite.reign.Ruins;
import sk.realms.elite.reign.RuinsData;
import sk.realms.elite.reign.SentiTrials;
import sk.realms.elite.reign.Sentis;
import sk.realms.elite.reign.Shape;
import sk.realms.elite.world.EliteService;

/** Schopnosti zakladateľa: Autorita, sentimonštrá, moci páva a mory, ovládnutie tela, projekcia a presun. */
public final class ReignGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsElite.MODID);

    static {
        TESTS.register("reign_offer", () -> ReignGameTests::offer);
        TESTS.register("reign_anchor", () -> ReignGameTests::anchor);
        TESTS.register("reign_order", () -> ReignGameTests::order);
        TESTS.register("reign_akumas", () -> ReignGameTests::akumas);
        TESTS.register("reign_medicine", () -> ReignGameTests::medicine);
        TESTS.register("reign_prowess", () -> ReignGameTests::prowess);
        TESTS.register("reign_wild", () -> ReignGameTests::wild);
        TESTS.register("reign_wild_akumas", () -> ReignGameTests::wildAkumas);
        TESTS.register("reign_wild_mights", () -> ReignGameTests::wildMights);
        TESTS.register("reign_drive", () -> ReignGameTests::drive);
        TESTS.register("reign_create", () -> ReignGameTests::create);
        TESTS.register("reign_amoks", () -> ReignGameTests::seventeen);
        TESTS.register("reign_holder", () -> ReignGameTests::holder);
        TESTS.register("reign_moon", () -> ReignGameTests::moon);
        TESTS.register("reign_abyss", () -> ReignGameTests::abyss);
        TESTS.register("reign_spectacle", () -> ReignGameTests::spectacle);
        TESTS.register("reign_acid", () -> ReignGameTests::acid);
        TESTS.register("reign_money", () -> ReignGameTests::money);
        TESTS.register("reign_plumes", () -> ReignGameTests::plumes);
        TESTS.register("reign_mights", () -> ReignGameTests::mights);
        TESTS.register("reign_shape", () -> ReignGameTests::shape);
        TESTS.register("reign_flight", () -> ReignGameTests::flight);
        TESTS.register("reign_project", () -> ReignGameTests::project);
        TESTS.register("reign_ruins", () -> ReignGameTests::ruins);
        TESTS.register("reign_intrusion", () -> ReignGameTests::intrusion);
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
        // Každý iný, inak by priateľ mohol byť ten istý človek ako agent. Kto má telo inde (zostalo po inej skúške) alebo je v cudzej
        // moci, toho by akuma pri sebe nenašiel.
        MinecraftServer server = server(helper);
        for (int i = 0; i < 400; i++) {
            body.person = Townsfolk.pick(server, helper.getLevel().getRandom());
            if (!USED.contains(body.person) && Folk.where(server, body.person) == null && Minds.of(server, body.person).grip == null) break;
        }
        USED.add(body.person);
        if (USED.size() > 6) USED.removeFirst();
        // Ten istý mešťan mohol ostať stáť vo vzdialenej stavbe po inej skúške; akuma by potom vznikol tam a tu by ho nikto nenašiel.
        helper.getLevel().getEntities(BuildingContent.VISITOR.get(), v -> body.person.equals(v.person)).forEach(net.minecraft.world.entity.Entity::discard);
        body.setNoAi(true);
        body.snapTo(f.getX() + dx, f.getY(), f.getZ(), 0, 0);
        helper.getLevel().addFreshEntity(body);
        return body.person;
    }

    /** Akuma z človeka, stojí pri zakladateľovi. */
    private static Reign.Servant akuma(GameTestHelper helper, ServerPlayer f, Akuma k, int freedom) {
        UUID who = person(helper, f, 2);
        insect(f, Order.MOTH);
        ReignService.sway(f, who);
        Reign.Refusal r = ReignService.offer(f, who, k, false, false);
        helper.assertTrue(r == Reign.Refusal.NONE, "ponuka neprešla: " + r);
        Reign.Servant s = ReignService.reign(server(helper)).of(who);
        s.freedom = freedom;
        return s;
    }

    private static Mob zombie(GameTestHelper helper, Vec3 at) {
        Mob z = EntityType.ZOMBIE.create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        z.setNoAi(true);
        z.snapTo(at.x, at.y, at.z, 0, 0);
        helper.getLevel().addFreshEntity(z);
        return z;
    }

    /** Ponuka: treba premenu, moru a súhlas, naraz najviac traja a z každého jeden. Po oslobodení človek žije ďalej a zabudne, čo mal zabudnúť. */
    private static void offer(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.appointed(helper);
        MinecraftServer server = server(helper);
        UUID who = person(helper, f, 2);
        insect(f, Order.MOTH);
        Akuma k = Akuma.HYDE;
        helper.assertTrue(ReignService.offer(f, who, k, false, false) == Reign.Refusal.MAGIC, "moc sa dá ponúknuť v civile");
        EliteService.order(server).flip(f.getUUID());
        EliteService.member(f).cane.clear();
        helper.assertTrue(ReignService.offer(f, who, k, false, false) == Reign.Refusal.NO_INSECT, "ponuka bez mory");
        insect(f, Order.MOTH);
        helper.assertTrue(ReignService.offer(f, who, Akuma.CERBERUS, false, false) == Reign.Refusal.NO_BEAST, "z človeka vznikol tvor");
        Minds.edit(server, who).bond(f.getUUID().toString(), "#realms_elite.meeting.voice", -100, -100, Minds.day(server));
        Reign.Refusal sure = ReignService.check(f, who, k, false, false), first = ReignService.offer(f, who, k, false, false);
        helper.assertTrue(sure == first, "okno sľubuje iné, než človek urobí: " + sure + " / " + first);
        if (first != Reign.Refusal.NONE) {
            helper.assertTrue(first == Reign.Refusal.REFUSED && EliteService.member(f).has(Order.MOTH), "odmietnutá ponuka stála moru");
            Reign.Refusal r = ReignService.offer(f, who, k, true, false);
            helper.assertTrue(r == Reign.Refusal.NONE, "ultrakuma vôľu nezlomila: " + r);
        }
        Reign.Servant s = ReignService.reign(server).of(who);
        FormEntity body = ReignService.body(s);
        helper.assertTrue(body != null && body.isAlive() && s.is(k) && s.purpose && !EliteService.member(f).has(Order.MOTH), "akuma nemá telo alebo mora ostala v palici");
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(LivingEntity.class, new AABB(f.blockPosition()).inflate(8), e -> !(e instanceof ServerPlayer) && who.equals(Folk.of(e))).size() == 1, "človek je vo svete dvakrát");
        helper.assertTrue(Minds.away(server, who), "človek má popri akumovi aj vlastné telo");
        insect(f, Order.MOTH);
        helper.assertTrue(ReignService.offer(f, who, Akuma.BRIDE, true, false) == Reign.Refusal.TAKEN, "akuma dostal druhú podobu");
        helper.assertTrue(ReignService.offer(f, person(helper, f, -2), k, true, false) == Reign.Refusal.SAME, "ten istý akuma je dvakrát");
        akuma(helper, f, Akuma.BRIDE, 0);
        akuma(helper, f, Akuma.MARTYR, 0);
        insect(f, Order.MOTH);
        helper.assertTrue(ReignService.offer(f, person(helper, f, -3), Akuma.GORGON, true, false) == Reign.Refusal.THREE, "štvrtý akuma");
        ReignService.end(server, s, Map.of(0, ReignService.ERASE));
        helper.assertTrue(!body.isAlive() && ReignService.reign(server).of(who) == null && Folk.find(server, who) != null, "človek po odobratí moci nežije ďalej");
        helper.assertTrue(!Minds.away(server, who) && Minds.of(server, who).grip == null && Minds.of(server, who).memories.stream().noneMatch(m -> m.under), "ostalo spojenie alebo spomienky");
        EliteGameTests.done(helper);
    }

    /** Porazený akuma nezomrie ani nezmizne: kľačí, vstane a slúži ďalej. Nič z neho nevypadne. */
    private static void anchor(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        Reign.Servant s = akuma(helper, f, Akuma.GOVERNESS, 0);
        FormEntity body = ReignService.body(s);
        // Počítajú sa len veci, ktoré pribudli: korisť zo susednej skúšky sem môže dokotúľať.
        var lying = helper.getLevel().getEntitiesOfClass(ItemEntity.class, body.getBoundingBox().inflate(4));
        body.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 10_000);
        helper.assertTrue(body.isAlive() && s.down > 0 && s.left < 0 && ReignService.reign(server).servants.contains(s), "porážka akumu: " + s.down + " " + s.left);
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, body.getBoundingBox().inflate(4), x -> !lying.contains(x)).isEmpty(), "niečo z neho vypadlo");
        EliteGameTests.done(helper);
    }

    /** Kto má veľa vlastnej vôle, neublíži tomu, koho má rád; poslušný dobehne na miesto a ohlási sa. */
    private static void order(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        Reign.Servant s = akuma(helper, f, Akuma.OVERTIME, 80);
        UUID friend = person(helper, f, -2);
        Minds.edit(server, s.uuid()).bond(friend.toString(), "x", 90, 90, Minds.day(server));
        helper.assertTrue(ReignService.order(server, s, Reign.Order.ATTACK, friend.toString(), "x") == Reign.Refusal.REFUSED, "akuma ublíži priateľovi");
        s.freedom = 0;
        helper.assertTrue(ReignService.order(server, s, Reign.Order.ATTACK, "", "") == Reign.Refusal.NO_TARGET, "útok bez cieľa");
        helper.assertTrue(ReignService.order(server, s, Reign.Order.GO, friend.toString(), "x") == Reign.Refusal.NONE, "rozkaz neprešiel");
        helper.succeedWhen(() -> {
            helper.assertTrue(s.command() == Reign.Order.GUARD, "akuma nedošiel na miesto");
            EliteService.dismiss(server);
            EliteService.reset();
        });
    }

    /** Akuma daného druhu z človeka, tvor z tvora. Vracia záznam, telo stojí vedľa zakladateľa. */
    private static Reign.Servant any(GameTestHelper helper, ServerPlayer f, Akuma k) {
        insect(f, Order.MOTH);
        Reign.Refusal r;
        if (k.human()) r = ReignService.offer(f, person(helper, f, 2), k, true, false);
        else {
            var e = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(k.beast)).create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
            e.snapTo(f.getX() + 2, f.getY(), f.getZ(), 0, 0);
            e.setCustomName(net.minecraft.network.chat.Component.literal("Rexo"));
            helper.getLevel().addFreshEntity(e);
            r = ReignService.offer(f, (LivingEntity) e, true);
        }
        helper.assertTrue(r == Reign.Refusal.NONE, k + " nevznikol: " + r);
        Reign.Servant s = ReignService.reign(server(helper)).of(k);
        helper.assertTrue(s != null && ReignService.body(s) != null, k + " nemá telo");
        return s;
    }

    private static void sweep(GameTestHelper helper, ServerPlayer f) {
        for (var e : helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(f.blockPosition()).inflate(20), e -> !(e instanceof ServerPlayer))) e.discard();
    }

    /** Všetkých dvadsaťosem: vznikne, použije moc na človeka aj na nepriateľa, prežije deň, veľký deň a po konci po ňom nič neostane. */
    private static void akumas(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        Reign r = ReignService.reign(server);
        float health = f.getHealth();
        for (Akuma k : Akuma.values()) {
            Reign.Servant s = any(helper, f, k);
            UUID who = person(helper, f, -2);
            person(helper, f, -3);
            Mob z = zombie(helper, f.position().add(3, 0, 2));
            LivingEntity folk = (LivingEntity) Folk.where(server, who).body();
            Reign.Refusal town = k == Akuma.HEIST || k == Akuma.PAV || k == Akuma.BASTION ? Reign.Refusal.NONE : Sentis.trial(server, s, folk);
            helper.assertTrue(town == Reign.Refusal.NONE, k + " človeku nič neurobil: " + town);
            java.util.Arrays.fill(s.rest, 0);
            Reign.Refusal foe = Sentis.trial(server, s, z);
            boolean speaks = java.util.List.of(Akuma.STRINGS, Akuma.VERBATIM, Akuma.INSOMNIA, Akuma.GOVERNESS, Akuma.MAJORITY, Akuma.POSTSCRIPT, Akuma.ECHO, Akuma.HEIST).contains(k);
            helper.assertTrue(speaks || foe == Reign.Refusal.NONE, k + " nepriateľovi nič neurobil: " + foe);
            if (k == Akuma.PAV) {
                helper.assertTrue(SentiTrials.mount(f, s) && f.getVehicle() == ReignService.body(s), "na páva sa nedá nasadnúť");
                f.stopRiding();
            }
            SentiTrials.seconds(server, s, 7);
            Sentis.fate(server, s);
            helper.assertTrue(r.servants.contains(s), k + " skončil sám od seba");
            ReignService.end(server, s, Map.of());
            helper.assertTrue(!r.servants.contains(s) && r.patches.stream().allMatch(p -> p.until == 0), k + " po sebe niečo nechal");
            for (UUID id : Folk.all(server).keySet()) helper.assertTrue(Minds.of(server, id).grip == null || !Minds.of(server, id).grip.power.startsWith("realms_elite.akuma."), k + " stále niekoho drží");
            if (!k.human()) helper.assertTrue(!helper.getLevel().getEntitiesOfClass(LivingEntity.class, new AABB(f.blockPosition()).inflate(20), e -> e.hasCustomName() && e.getCustomName().getString().equals("Rexo") && ReignService.beast(e) == k).isEmpty(), k + ": tvor sa nevrátil");
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(sk.realms.elite.reign.Echo.class, new AABB(f.blockPosition()).inflate(20)).isEmpty(), k + " nechal po sebe podobu človeka");
            sweep(helper, f);
        }
        helper.assertTrue(f.getHealth() >= health, "moc zranila zakladateľa");
        helper.succeedWhen(() -> {
            // Miesta v nenačítanej časti sveta podľa pravidla čakajú, kým tam niekto príde.
            long left = r.patches.stream().filter(p -> helper.getLevel().isLoaded(BlockPos.of(p.at))).count();
            helper.assertTrue(left == 0, "zmenené bloky sa nevrátili: " + left + " z " + r.patches.size());
            r.patches.clear();
            EliteService.dismiss(server);
            EliteService.reset();
        });
    }

    /** Každého porazí jeho vlastná medicína presne tak, ako ju sľubuje popis, a hostiteľ je zase slobodný. */
    private static void medicine(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        Reign r = ReignService.reign(server);
        java.util.List<Akuma> slow = java.util.List.of(Akuma.MONTECRISTO, Akuma.HYDE, Akuma.FORECAST);
        // Rematch a Plus One počítajú, kto stojí okolo; hráči z iných skúšok tu nemajú čo robiť.
        for (ServerPlayer p : java.util.List.copyOf(helper.getLevel().players())) if (p != f) p.discard();
        for (Akuma k : Akuma.values()) if (!slow.contains(k)) {
            Reign.Servant s = any(helper, f, k);
            // Každý raz iný hrdina: znehybnený z minulého súboja by nikoho nezranil.
            ServerPlayer hero = EliteGameTests.player(helper);
            hero.setPos(f.getX() + 4, f.getY(), f.getZ());
            SentiTrials.cure(server, s, hero);
            helper.assertTrue(!r.servants.contains(s), k + ": medicína nezabrala");
            if (k.human()) helper.assertTrue(!Minds.away(server, s.uuid()) && Minds.of(server, s.uuid()).grip == null, k + ": hostiteľ nie je slobodný");
            hero.discard();
            sweep(helper, f);
        }
        java.util.List<Reign.Servant> three = slow.stream().map(k -> {
            Reign.Servant s = any(helper, f, k);
            Mob z = zombie(helper, ReignService.body(s).position());
            ReignService.body(s).setNoAi(true);
            for (int i = 0; i < 3; i++) {
                java.util.Arrays.fill(s.rest, 0);
                helper.assertTrue(Sentis.trial(server, s, z) == Reign.Refusal.NONE, k + " neposlúchol");
            }
            z.discard();
            // Hostiteľ s krivdou z inej skúšky by hneď odišiel za vinníkom a jeho vlastná moc by ho minula.
            ReignService.order(server, s, Reign.Order.LIVE, "", "");
            return s;
        }).toList();
        helper.runAfterDelay(50, () -> {
            for (Reign.Servant s : three) helper.assertTrue(!r.servants.contains(s), s.demon() + ": vlastná moc ho neporazila");
            EliteGameTests.done(helper);
        });
    }

    /** Argus a Possession: pozerá sa očami služobníka, vedie jeho telo a vlastné ostane doma; po konci je zase vo svojom. */
    private static void drive(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        Reign.Servant s = akuma(helper, f, Akuma.HYDE, 0);
        FormEntity body = ReignService.body(s);
        Vec3 own = f.position();
        var game = f.gameMode.getGameModeForPlayer();
        Reign.Refusal r = Possession.drive(f, s);
        helper.assertTrue(r == Reign.Refusal.NONE && Possession.mode(f) == Reign.STEER && body.isAlive() && f.getCamera() == body && f.gameMode.getGameModeForPlayer() == net.minecraft.world.level.GameType.SPECTATOR, "vedenie tela: " + r + " " + Possession.mode(f) + " " + (f.getCamera() == body) + " " + f.gameMode.getGameModeForPlayer());
        helper.assertTrue(Mights.use(f, Flock.Might.AKUMA, false) == Reign.Refusal.BUSY, "akuma, kým nie je vo svojom tele");
        Vec3 his = body.position();
        for (int i = 1; i <= 20; i++) helper.runAfterDelay(i, () -> sk.realms.elite.reign.Eyes.steer(f, 0, 0, 1));
        helper.runAfterDelay(24, () -> {
            helper.assertTrue(body.position().distanceTo(his) > 0.8, "telo nejde, kam ho vedie: " + body.position().distanceTo(his));
            Possession.back(server);
            helper.assertTrue(!Possession.away(f) && f.position().distanceTo(own) < 0.6 && f.gameMode.getGameModeForPlayer() == game && f.getCamera() == f && body.isAlive(), "návrat do tela");
            Possession.drive(f, s);
            ReignService.end(server, s, Map.of());
        });
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(!Possession.away(f) && f.position().distanceTo(own) < 0.6, "po konci spojenia ostal mimo tela");
            EliteGameTests.done(helper);
        });
    }

    /** Kto hovorí so služobníkom, je s ním v Intrusion: rozkaz počuje telo vo svete a po rozhovore sa Argos vráti do toho istého tela. */
    private static void intrusion(GameTestHelper helper) {
        EliteGameTests.openAstral(helper);
        sk.realms.elite.astral.Meeting.reset();
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        Reign.Servant s = akuma(helper, f, Akuma.HYDE, 0);
        FormEntity body = ReignService.body(s);
        Vec3 own = f.position();
        s.order = Reign.Order.LIVE.ordinal();
        Possession.drive(f, s);
        helper.assertTrue(sk.realms.elite.reign.Eyes.speak(f, "Stráž toto miesto."), "slová nikto nepočul");
        helper.assertTrue(sk.realms.elite.astral.Meeting.host(f) && sk.realms.elite.astral.Meeting.zone(f) && sk.realms.elite.astral.Meeting.person(f) == null, "rozhovor nie je v Intrusion");
        helper.assertTrue(!Possession.away(f) && body.isAlive() && s.order == Reign.Order.GUARD.ordinal(), "rozkaz sa k telu nedostal: " + s.order);
        helper.assertTrue(f.level().getEntitiesOfClass(FormEntity.class, f.getBoundingBox().inflate(12)).size() == 1, "stojí tam sám");
        helper.assertTrue(sk.realms.elite.astral.Meeting.key(f) && !sk.realms.elite.astral.Meeting.host(f) && Possession.mode(f) == Reign.STEER, "nevrátil sa do jeho tela");
        Possession.back(server);
        helper.assertTrue(!Possession.away(f) && f.position().distanceTo(own) < 0.6, "nevrátil sa do seba");
        sk.realms.elite.astral.Meeting.reset();
        EliteGameTests.done(helper);
    }

    /** Pierko vojde do veci, kto ju drží, velí; zničené telo ani predmet amok nezrušia, len zakladateľ a pierko je späť. */
    private static void create(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper), other = EliteGameTests.player(helper);
        MinecraftServer server = server(helper);
        Reign r = ReignService.reign(server);
        r.flock = new Flock().sane();
        f.getInventory().clearContent();
        f.getInventory().setItem(f.getInventory().getSelectedSlot(), new ItemStack(net.minecraft.world.item.Items.CLOCK));
        helper.assertTrue(Plumes.summon(f, Senti.BUTLER.ordinal()) == Reign.Refusal.NONE, "amok nevzniklo");
        Reign.Servant s = r.servants.getLast();
        FormEntity body = ReignService.body(s);
        helper.assertTrue(body != null && s.is(Senti.BUTLER), "nemá telo");
        ItemStack thing = f.getInventory().getNonEquipmentItems().stream().filter(x -> x.is(net.minecraft.world.item.Items.CLOCK)).findFirst().orElse(ItemStack.EMPTY);
        helper.assertTrue(Sentis.linked(server, thing) == s, "pierko nie je v predmete, ktorý držal");
        helper.assertTrue(Plumes.summon(f, Senti.SAINT.ordinal()) == Reign.Refusal.RESTING, "dve pierka bez čakania");
        body.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 10_000);
        helper.assertTrue(body.isAlive() && s.down > 0 && r.servants.contains(s), "amok v boji zaniklo");
        f.getInventory().clearContent();
        helper.assertTrue(r.servants.contains(s) && Sentis.purpose(server, s) == Reign.Refusal.NONE && s.purpose, "bez predmetu nepočúva zakladateľa");
        Sentis.halt(server, s);
        helper.assertTrue(s.halted && r.servants.contains(s) && Sentis.command(server, s, null, null) == Reign.Refusal.HALTED && Sentis.wake(server, s) == Reign.Refusal.NONE && !s.halted, "slabina ho má len zastaviť");
        ReignService.end(server, s, Map.of());
        helper.assertTrue(!body.isAlive() && !r.servants.contains(s), "nezaniklo");
        other.discard();
        r.flock = new Flock().sane();
        EliteGameTests.done(helper);
    }

    /** Všetkých sedemnásť: vznikne, poslúchne rozkaz, žije deň s údelom, slabina ho zastaví a zrušením po ňom nič neostane. */
    private static void seventeen(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        Reign r = ReignService.reign(server);
        r.flock = new Flock().sane();
        for (Senti k : Senti.values()) {
            f.getInventory().clearContent();
            f.getInventory().setItem(f.getInventory().getSelectedSlot(), new ItemStack(net.minecraft.world.item.Items.CLOCK));
            UUID who = person(helper, f, 2);
            Mob target = (Mob) Folk.where(server, who).body();
            // Na javisko a k hodinám treba aspoň dvoch.
            person(helper, f, -2);
            look(f, target);
            java.util.Arrays.fill(r.flock.rest, 0);
            Reign.Refusal made = Plumes.summon(f, k.ordinal());
            helper.assertTrue(made == Reign.Refusal.NONE, k + " nevznikol: " + made);
            Reign.Servant s = r.servants.getLast();
            helper.assertTrue(s.is(k), "namiesto " + k + " je tu niečo iné");
            // Behemoth hryzie dom, nie človeka.
            helper.getLevel().setBlock(f.blockPosition().offset(1, 0, 1), Blocks.OAK_PLANKS.defaultBlockState(), 3);
            s.spot = new int[] {f.blockPosition().getX() + 1, f.blockPosition().getY(), f.blockPosition().getZ()};
            Reign.Refusal no = Sentis.trial(server, s, target);
            helper.assertTrue(no == Reign.Refusal.NONE, k + " neposlúchol: " + no);
            SentiTrials.seconds(server, s, 7);
            Sentis.purpose(server, s);
            Sentis.fate(server, s);
            Sentis.halt(server, s);
            helper.assertTrue(s.halted && s.notes.isEmpty() && r.servants.contains(s), k + ": slabina ho nezastavila");
            Sentis.wake(server, s);
            Sentis.fate(server, s);
            ReignService.end(server, s, Map.of());
            helper.assertTrue(!r.servants.contains(s) && r.captives.isEmpty(), k + " po sebe niečo nechal");
            for (UUID id : Folk.all(server).keySet()) helper.assertTrue(Minds.of(server, id).grip == null || !Minds.of(server, id).grip.power.startsWith("realms_elite.senti."), k + " stále niekoho drží");
            for (var e : helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(f.blockPosition()).inflate(16), e -> !(e instanceof ServerPlayer))) {
                helper.assertTrue(!(e instanceof sk.realms.elite.reign.Echo) && !(e instanceof sk.realms.elite.reign.Prop p && p.kind() <= sk.realms.elite.reign.Prop.FEATHER), k + " nechal po sebe sochu alebo vec");
                e.discard();
            }
        }
        helper.getLevel().setBlock(f.blockPosition().offset(1, 0, 1), Blocks.AIR.defaultBlockState(), 3);
        f.getInventory().clearContent();
        r.flock = new Flock().sane();
        EliteGameTests.done(helper);
    }

    private static Mob sheep(GameTestHelper helper, Vec3 at) {
        Mob m = EntityType.SHEEP.create(helper.getLevel(), EntitySpawnReason.TRIGGERED);
        m.snapTo(at.x, at.y, at.z, 0, 0);
        helper.getLevel().addFreshEntity(m);
        return m;
    }

    /** Ovca a dve príšery, žiadny človek široko-ďaleko. */
    private static List<Mob> herd(GameTestHelper helper, ServerPlayer f) {
        List<Mob> out = new java.util.ArrayList<>();
        out.add(sheep(helper, f.position().add(3, 0, 1)));
        out.add(zombie(helper, f.position().add(4, 0, -1)));
        out.add(zombie(helper, f.position().add(4, 0, 2)));
        for (Mob m : out) m.setNoAi(false);
        helper.assertTrue(!touched(out), "skúšobné tvory už niečo majú");
        return out;
    }

    /** Stalo sa niektorému z nich niečo, čo je vidieť? */
    private static boolean touched(List<Mob> all) {
        for (Mob m : all) if (m.isRemoved() || !m.isAlive() || m.getHealth() < m.getMaxHealth() || !SentiTrials.mood(m).isEmpty() || !m.getActiveEffects().isEmpty() || m.isNoAi() || m.entityTags().size() > 0) return true;
        return false;
    }

    private static void deserted(GameTestHelper helper, ServerPlayer f) {
        MinecraftServer server = server(helper);
        for (UUID id : List.copyOf(Folk.all(server).keySet())) {
            // Telá, ktoré ostali po iných skúškach.
            if (Folk.where(server, id) instanceof Folk.Where x && x.body() != null && !(x.body() instanceof ServerPlayer)) x.body().discard();
            Folk.Where w = Folk.where(server, id);
            helper.assertTrue(w == null || w.level() != helper.getLevel().dimension() || w.pos().distToCenterSqr(f.position()) > 96 * 96, "v prázdnom svete je človek");
        }
    }

    /** Svet bez jediného človeka: každý zo sedemnástich amokov musí obyčajným tvorom niečo urobiť, na rozkaz aj sám od seba. */
    private static void wild(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        deserted(helper, f);
        StringBuilder bad = new StringBuilder();
        for (Senti k : Senti.values()) {
            Reign.Servant s = amok(helper, f, k);
            List<Mob> herd = herd(helper, f);
            Reign.Refusal on = Sentis.trial(server, s, herd.getFirst());
            SentiTrials.seconds(server, s, 5);
            if (on != Reign.Refusal.NONE || !touched(herd) && !(s.command() == Reign.Order.ATTACK && s.target.equals(herd.getFirst().getUUID().toString()))) bad.append(k).append(" rozkaz: ").append(on).append("; ");
            for (Mob m : herd) m.discard();
            java.util.Arrays.fill(s.rest, 0);
            herd = herd(helper, f);
            Sentis.fate(server, s);
            SentiTrials.seconds(server, s, 5);
            if (k != Senti.BEHEMOTH && k != Senti.SLAYER && !touched(herd)) bad.append(k).append(" údel nič; ");
            ReignService.end(server, s, Map.of());
            sweep(helper, f);
        }
        helper.assertTrue(bad.isEmpty(), bad.toString());
        EliteGameTests.done(helper);
    }

    /** To isté akumovia: z obyčajného tvora vznikne ktorýkoľvek z nich a na obyčajných tvorov aj účinkuje. */
    private static void wildAkumas(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        Reign r = ReignService.reign(server);
        deserted(helper, f);
        StringBuilder bad = new StringBuilder();
        for (Akuma k : Akuma.values()) {
            f.setHealth(f.getMaxHealth());
            EliteService.order(server).store(f.getUUID(), Order.piece(Order.MOTH, 0));
            Mob host = zombie(helper, f.position().add(-2, 0, 0));
            Reign.Refusal made = ReignService.offer(f, host, k, false);
            helper.assertTrue(made == Reign.Refusal.NONE && host.isRemoved(), k + " z tvora nevznikol: " + made);
            Reign.Servant s = r.of(k);
            List<Mob> herd = herd(helper, f);
            java.util.Arrays.fill(s.rest, 0);
            Reign.Refusal on = Sentis.trial(server, s, herd.getFirst());
            SentiTrials.seconds(server, s, 5);
            if (k != Akuma.PAV && k != Akuma.BASTION && (on != Reign.Refusal.NONE || !touched(herd) && ReignService.body(s).getTarget() != herd.getFirst())) bad.append(k).append(" rozkaz: ").append(on).append("; ");
            ReignService.end(server, s, Map.of());
            helper.assertTrue(!r.servants.contains(s), k + " neskončil");
            sweep(helper, f);
        }
        helper.assertTrue(bad.isEmpty(), bad.toString());
        EliteGameTests.done(helper);
    }

    /** Perá z vejára, odveta v obkľúčení na všetky strany a rýchlosť. */
    private static void prowess(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        f.connection.markClientLoaded();
        var was = server.getWorldData().getDifficulty();
        server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        f.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(EliteContent.FAN.get()));
        f.getCooldowns().removeCooldown(f.getCooldowns().getCooldownGroup(f.getOffhandItem()));
        Vec3 look = Vec3.directionFromRotation(0, f.getYRot());
        Mob front = zombie(helper, f.position().add(look.scale(3))), back = zombie(helper, f.position().subtract(look.scale(3))), side = zombie(helper, f.position().add(look.yRot(1.6F).scale(3)));
        // Na slnku by horeli a rany by sa plietli.
        for (Mob m : List.of(front, back, side)) m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.CARVED_PUMPKIN));
        Mob cow = sheep(helper, f.position().add(look.yRot(-1.6F).scale(3)));
        // Stojí ako zombíky: na okraji plochy by spadla o tri bloky a rany by sa plietli.
        cow.setNoAi(true);
        look(f, front);
        sk.realms.elite.reign.Prowess.blades(f);
        helper.assertTrue(front.getHealth() == front.getMaxHealth(), "perá letia aj zo zavretého vejára");
        f.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
        int from = server.getTickCount();
        // Otvorený už dávno, aby sa rany nevracali jednotlivo; hra to počíta v tikoch servera, tie sa s časom testu nemusia zhodovať.
        helper.runAfterDelay(12, () -> settled(helper, from + 12, () -> visible(helper, f, List.of(front, back, side, cow), () -> {
            sk.realms.elite.reign.Prowess.blades(f);
            helper.assertTrue(front.getHealth() < front.getMaxHealth() && back.getHealth() == back.getMaxHealth(), "perá nezasiahli toho pred ním: " + front.getHealth() + ", " + back.getHealth());
            float full = f.getHealth();
            hit(helper, f, front);
            helper.assertTrue(f.isUsingItem() && back.getHealth() == back.getMaxHealth(), "odveta prišla hneď po prvej rane");
            hit(helper, f, front);
            helper.assertTrue(f.getHealth() == full && back.getHealth() < back.getMaxHealth() && side.getHealth() < side.getMaxHealth() && !f.isUsingItem(), "obkľúčený Argos ranu nevrátil všetkým: " + back.getHealth() + ", " + side.getHealth() + ", kupola " + f.isUsingItem() + ", zdravie " + f.getHealth() + " z " + full + ", predný " + front.getHealth() + ", vzdialení " + front.distanceTo(f) + " " + back.distanceTo(f) + " " + side.distanceTo(f) + ", tikov od otvorenia " + (server.getTickCount() - from) + ", obtiažnosť " + helper.getLevel().getDifficulty());
            helper.assertTrue(cow.getHealth() == cow.getMaxHealth(), "odveta zranila ovcu: " + cow.getLastDamageSource() + " " + cow.position().subtract(f.position()));
            f.setShiftKeyDown(true);
            EliteContent.CANE.get().use(helper.getLevel(), f, net.minecraft.world.InteractionHand.MAIN_HAND);
            f.setShiftKeyDown(false);
            helper.assertTrue(EliteService.magic(f), "zakrádanie pri odvete zmenilo podobu");
            double walk = f.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            sk.realms.elite.reign.Prowess.speed(f);
            helper.assertTrue(f.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) > walk * 2, "rýchlosť nič nezrýchlila");
            sk.realms.elite.reign.Prowess.speed(f);
            helper.assertTrue(f.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) == walk, "rýchlosť sa nevypla");
            server.setDifficulty(was, true);
            for (Mob m : List.of(front, back, side, cow)) m.discard();
            EliteGameTests.done(helper);
        })));
    }

    private static void settled(GameTestHelper helper, int tick, Runnable then) {
        if (server(helper).getTickCount() >= tick) then.run();
        else helper.runAfterDelay(1, () -> settled(helper, tick, then));
    }

    /** Lusknutie, zánik, mesiac a moci samotného Argosa bez jediného človeka. */
    private static void wildMights(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        Reign r = ReignService.reign(server);
        r.flock = new Flock().sane();
        List<Mob> herd = herd(helper, f);
        look(f, herd.getFirst());
        Reign.Refusal hollow = Mights.use(f, Flock.Might.HOLLOW, false);
        helper.assertTrue(hollow == Reign.Refusal.NONE && r.flock.pulled > 0, "Hollow z tvora nič nevytiahol: " + hollow);
        helper.assertTrue(Mights.use(f, Flock.Might.NOCTURNE, false) == Reign.Refusal.NONE && r.flock.sleepers.size() == 1, "mora v tvorovi nezaspala");
        helper.assertTrue(Mights.use(f, Flock.Might.MOTHFALL, false) == Reign.Refusal.NONE && r.servants.size() == 1 && r.servants.getFirst().being, "spiaca mora z tvora akumu nespravila");
        ReignService.end(server, r.servants.getFirst(), Map.of());
        sweep(helper, f);
        herd = herd(helper, f);
        java.util.Arrays.fill(r.flock.rest, 0);
        helper.assertTrue(SentiTrials.plan(f).equals("RAGE") || SentiTrials.plan(f).equals("HEAD"), "lusknutie bez amokov nerobí nič: " + SentiTrials.plan(f));
        helper.assertTrue(Mights.use(f, Flock.Might.MOTHFALL, false) == Reign.Refusal.NONE && SentiTrials.mood(herd.get(1)).equals("RAGE"), "Mothfall tvory nerozzúril");
        helper.assertTrue(Mights.use(f, Flock.Might.MOTHFALL, true) == Reign.Refusal.NONE && SentiTrials.mood(herd.get(1)).equals("STILL"), "Curtain Call tvory nezastavil");
        look(f, herd.getFirst());
        SentiTrials.doom(f);
        helper.assertTrue(herd.getFirst().isRemoved(), "zánik ovcu nezrušil");
        Reign.Servant moon = amok(helper, f, Senti.RED_MOON);
        look(f, herd.get(1));
        SentiTrials.snap(f, Mights.SNAP);
        helper.assertTrue(herd.get(1).isRemoved() && moon.holds() == 1, "lusknutie zombíka na mesiac nevzalo: " + SentiTrials.plan(f));
        look(f, herd.get(2));
        SentiTrials.snap(f, Mights.SNAP);
        helper.assertTrue(herd.get(2).isRemoved() && moon.holds() == 2, "druhé lusknutie hneď po prvom nefunguje: " + herd.get(2).isRemoved() + moon.holds() + " " + SentiTrials.plan(f) + " " + Possession.target(f, 64) + moon.rest[0] + moon.count);
        SentiTrials.snap(f, Mights.MERCY);
        helper.assertTrue(moon.holds() == 0 && r.servants.contains(moon) && !helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Zombie.class, new AABB(f.blockPosition()).inflate(16)).isEmpty(), "lusknutie v zakrádaní tvory z mesiaca nepustilo");
        Mob gone = zombie(helper, f.position().add(4, 0, 1));
        look(f, gone);
        SentiTrials.snap(f, Mights.SNAP);
        SentiTrials.erase(server, moon);
        helper.assertTrue(moon.holds() == 0, "zadržané tvory nezanikli");
        Mob back = zombie(helper, f.position().add(4, 0, 1));
        look(f, back);
        SentiTrials.snap(f, Mights.SNAP);
        ReignService.end(server, moon, Map.of());
        helper.assertTrue(!helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Zombie.class, new AABB(f.blockPosition()).inflate(8)).isEmpty(), "po konci mesiaca sa zombík nevrátil");
        sweep(helper, f);
        Reign.Servant dog = amok(helper, f, Senti.BEHEMOTH);
        SentiTrials.snap(f, Mights.SNAP_HOLD);
        helper.assertTrue(dog.count > 0 && dog.grown > 0, "podržané lusknutie z Behemotha obra nespravilo: " + SentiTrials.plan(f));
        java.util.Arrays.fill(dog.rest, 0);
        SentiTrials.snap(f, Mights.SNAP_HOLD);
        helper.assertTrue(dog.count == 0 && dog.grown == 0, "druhé podržanie obra neupokojilo");
        ReignService.end(server, dog, Map.of());
        sweep(helper, f);
        Mob ride = sheep(helper, f.position().add(3, 0, 0));
        look(f, ride);
        helper.assertTrue(Mights.use(f, Flock.Might.ARGUS, true) == Reign.Refusal.NONE && Shape.on(f) && ride.isRemoved(), "do tela ovce sa nedá vojsť");
        Shape.shed(f);
        helper.assertTrue(!helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.sheep.Sheep.class, new AABB(f.blockPosition()).inflate(8)).isEmpty(), "ovca sa po zložení podoby nevrátila");
        sweep(helper, f);
        List<Mob> flee = herd(helper, f);
        helper.assertTrue(sk.realms.elite.world.Influence.near(f, Order.MOTH) == sk.realms.elite.world.Influence.Refusal.NONE && SentiTrials.mood(flee.get(1)).equals("FEAR"), "strach okolo seba nefunguje na tvory");
        sweep(helper, f);
        r.flock = new Flock().sane();
        f.getInventory().clearContent();
        EliteGameTests.done(helper);
    }

    private static Reign.Servant amok(GameTestHelper helper, ServerPlayer f, Senti k) {
        Reign r = ReignService.reign(server(helper));
        r.flock = new Flock().sane();
        // Nový svet v prvej sekunde upratuje sentimonštrá zo starých čias; skúška začína skôr.
        r.amoks = true;
        f.getInventory().clearContent();
        f.getInventory().setItem(f.getInventory().getSelectedSlot(), new ItemStack(net.minecraft.world.item.Items.CLOCK));
        Reign.Refusal made = Plumes.summon(f, k.ordinal());
        helper.assertTrue(made == Reign.Refusal.NONE, k + " nevznikol: " + made);
        return r.servants.getLast();
    }

    /** Predmet v batohu cudzieho hráča: ten velí, Argos ho však počúva vždy; bez predmetu velenie končí. */
    private static void holder(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper), other = EliteGameTests.player(helper);
        MinecraftServer server = server(helper);
        Reign.Servant s = amok(helper, f, Senti.DOCTOR);
        int slot = -1;
        for (int i = 0; i < f.getInventory().getContainerSize(); i++) if (Sentis.linked(server, f.getInventory().getItem(i)) == s) slot = i;
        helper.assertTrue(slot >= 0, "predmet s amokom nie je v batohu");
        helper.assertTrue(SentiTrials.holder(server, s) == f && s.deputy.isEmpty(), "Argos má byť pánom bez zástupcu");
        ItemStack thing = f.getInventory().removeItemNoUpdate(slot);
        other.getInventory().clearContent();
        other.getInventory().setItem(20, thing);
        helper.assertTrue(SentiTrials.holder(server, s) == other && s.deputy.equals(other.getUUID().toString()), "kto má predmet v batohu, nevelí");
        helper.assertTrue(ReignService.order(server, s, Reign.Order.FOLLOW, "", "") == Reign.Refusal.NONE, "Argosa už nepočúva");
        other.getInventory().clearContent();
        helper.assertTrue(SentiTrials.holder(server, s) == f && s.deputy.isEmpty() && r(server).servants.contains(s), "bez predmetu velí ďalej alebo amok zmizol");
        ReignService.end(server, s, Map.of());
        other.discard();
        EliteGameTests.done(helper);
    }

    private static Reign r(MinecraftServer server) { return ReignService.reign(server); }

    /** Red Moon vezme človeka preč zo sveta, po dňoch ho pustí poznačeného; koho vymaže, ten nikdy nebol. */
    private static void moon(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        Reign.Servant s = amok(helper, f, Senti.RED_MOON);
        UUID a = person(helper, f, 2), b = person(helper, f, -2);
        helper.assertTrue(SentiTrials.hold(server, s, a) && SentiTrials.hold(server, s, b) && !SentiTrials.hold(server, s, b), "človeka nevzal alebo ho vzal dvakrát");
        helper.assertTrue(Folk.where(server, a) == null || Folk.where(server, a).body() == null, "telo ostalo vo svete");
        helper.assertTrue(Minds.of(server, a).grip != null && s.holds() == 2, "nedrží ich");
        SentiTrials.days(server, s, 4);
        SentiTrials.free(server, s, a);
        long day = Minds.day(server);
        helper.assertTrue(Minds.of(server, a).grip == null && Minds.of(server, a).level(sk.realms.economy.mind.Emotion.FEAR, day) >= 90, "vrátil sa, akoby sa nič nestalo");
        SentiTrials.erase(server, s);
        helper.assertTrue(s.holds() == 0 && Folk.find(server, b) == null, "vymazaný človek stále je");
        ReignService.end(server, s, Map.of());
        r(server).flock = new Flock().sane();
        EliteGameTests.done(helper);
    }

    /** Brucho a mesiac sú skutočné svety: hráč sa v nich ocitne a po uvoľnení je tam, kde bol. */
    private static void abyss(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper), other = EliteGameTests.player(helper);
        MinecraftServer server = server(helper);
        EliteGameTests.open(helper, sk.realms.elite.reign.Abyss.MOON, b -> new sk.realms.elite.reign.AbyssGenerator(b, true));
        EliteGameTests.open(helper, sk.realms.elite.reign.Abyss.BELLY, b -> new sk.realms.elite.reign.AbyssGenerator(b, false));
        for (Senti k : new Senti[] {Senti.DEVOURER, Senti.RED_MOON}) {
            Reign.Servant s = amok(helper, f, k);
            Vec3 home = other.position();
            helper.assertTrue(SentiTrials.swallow(server, s, other), k + ": hráč sa dnu nedostal");
            helper.assertTrue(SentiTrials.inside(other) && r(server).captives.size() == 1 && s.holds() == 1, k + ": hráč nie je vnútri");
            BlockPos at = other.blockPosition();
            boolean floor = false;
            for (int i = 0; i < 12 && !floor; i++) floor = !other.level().getBlockState(at.below(i)).isAir();
            helper.assertTrue(floor, k + ": pod nohami nič nie je");
            Sentis.halt(server, s);
            helper.assertTrue(other.level() == helper.getLevel() && other.position().distanceTo(home) < 3 && r(server).captives.isEmpty(), k + ": zastavený amok hráča nevrátil");
            ReignService.end(server, s, Map.of());
        }
        other.discard();
        r(server).flock = new Flock().sane();
        EliteGameTests.done(helper);
    }

    /** Doomsday vystúpi nad mesto, s dňami rastie a po konci sa vráti; Theatre narastie, odohrá hru so skutočnými ľuďmi a splní ju. */
    private static void spectacle(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        Reign.Servant clock = amok(helper, f, Senti.DOOMSDAY);
        double from = ReignService.body(clock).getY(), high = ReignService.body(clock).getBbHeight();
        helper.assertTrue(SentiTrials.use(server, clock) == Reign.Refusal.NONE && clock.count == 3, "odpočet sa nezačal");
        // Čaká na skutočný rast, nie na pevný čas.
        helper.startSequence().thenWaitUntil(() -> {
            FormEntity now = ReignService.body(clock);
            helper.assertTrue(now != null && now.getY() > from + 10 && now.getBbHeight() > high * 5, "Doomsday je malý: " + clock.grown + " %, " + now + ", dní " + clock.count + ", zastavený " + clock.halted);
        }).thenExecute(() -> {
            FormEntity big = ReignService.body(clock);
            SentiTrials.days(server, clock, 3);
            helper.assertTrue(clock.count == 0, "odpočet neskončil");
            Sentis.halt(server, clock);
            helper.assertTrue(Math.abs(big.getY() - from) < 1 && big.getBbHeight() < high * 1.1, "zastavené hodiny ostali nad mestom");
            ReignService.end(server, clock, Map.of());
            Reign.Servant s = amok(helper, f, Senti.THEATRE);
            // Viac ľudí, než hra potrebuje: niekto z nich môže mať práve inú prácu (kult, noviny).
            for (int i = 2; i < 8; i++) person(helper, f, -i * 0.6);
            helper.assertTrue(SentiTrials.play(server, s, 0) == Reign.Refusal.NONE && s.notes.size() == 2, "hra sa nezačala");
            FormEntity body = ReignService.body(s);
            helper.assertTrue(body.getBbHeight() > 10 && body.look() == 2, "javisko nenarástlo alebo je opona hore");
            UUID one = UUID.fromString(s.notes.get(0).id), two = UUID.fromString(s.notes.get(1).id);
            SentiTrials.seconds(server, s, 4);
            for (sk.realms.elite.reign.Echo e : helper.getLevel().getEntitiesOfClass(sk.realms.elite.reign.Echo.class, body.getBoundingBox().inflate(8)))
                helper.assertTrue(java.util.stream.Stream.of(one, two).map(id -> sk.realms.economy.mind.Folk.face(server, id)).anyMatch(x -> x.look() == e.look() && x.age() == e.age()), "herec nevyzerá ako človek, ktorý hrá");
            helper.assertTrue(body.look() == 1, "opona nešla hore");
            SentiTrials.seconds(server, s, 40);
            helper.assertTrue(s.count == 0 && s.notes.isEmpty() && s.grown == 0 && body.look() == 0, "po hre ostalo javisko");
            helper.assertTrue(Minds.of(server, one).level(Emotion.AFFECTION, Minds.day(server)) > 0 && Minds.of(server, two).level(Emotion.AFFECTION, Minds.day(server)) > 0, "čo zahrali, sa nestalo");
            for (var e : helper.getLevel().getEntities(BuildingContent.VISITOR.get(), body.getBoundingBox().inflate(12), x -> true)) e.discard();
            ReignService.end(server, s, Map.of());
            EliteGameTests.done(helper);
        });
    }

    /** Kyselina: leptá hrdinu, veci a postavené bloky, Argosa a dreva sa nedotkne; láva zo starého brucha sa na ňu zmení. */
    private static void acid(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        LivingEntity other = helper.spawn(net.minecraft.world.entity.EntityType.VILLAGER, 1, 2, 1);
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        BlockPos pool = helper.absolutePos(new BlockPos(3, 2, 3));
        for (BlockPos p : BlockPos.betweenClosed(pool.offset(-1, -1, -1), pool.offset(1, 0, 1))) level.setBlock(p, net.minecraft.world.level.block.Blocks.DARK_OAK_PLANKS.defaultBlockState(), 2);
        var acid = sk.realms.elite.reign.Acid.BLOCK.get();
        level.setBlock(pool, acid.defaultBlockState(), 2);
        float health = other.getHealth(), mine = f.getHealth();
        for (int i = 0; i < 40; i++) {
            other.tickCount = f.tickCount = i;
            other.invulnerableTime = f.invulnerableTime = 0;
            for (LivingEntity p : java.util.List.of(other, f)) acid.defaultBlockState().entityInside(level, pool, p, net.minecraft.world.entity.InsideBlockEffectApplier.NOOP, true);
        }
        helper.assertTrue(other.getHealth() < health && !other.isOnFire(), "kyselina živého neleptá alebo páli ohňom");
        helper.assertTrue(f.getHealth() == mine, "kyselina zranila Argosa");
        for (int i = 0; i < 300; i++) helper.assertTrue(!sk.realms.elite.reign.Acid.eat(level, pool, level.getRandom()), "kyselina zjedla plť");
        level.setBlock(pool.above(), net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState(), 2);
        boolean gone = false;
        for (int i = 0; i < 2000 && !gone; i++) gone = sk.realms.elite.reign.Acid.eat(level, pool, level.getRandom());
        helper.assertTrue(gone && level.getBlockState(pool.above()).isAir(), "postavený blok kyselina nerozpustila");
        BlockPos deep = pool.atY(sk.realms.elite.reign.AbyssGenerator.ACID - 4);
        level.setBlock(deep, net.minecraft.world.level.block.Blocks.LAVA.defaultBlockState(), 2);
        helper.assertTrue(sk.realms.elite.reign.Acid.cool(level, level.getChunkAt(deep)) >= 1 && level.getBlockState(deep).is(acid), "láva sa nezmenila na kyselinu");
        level.setBlock(deep, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(pool, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        other.discard();
        EliteGameTests.done(helper);
    }

    /** Peniaze: Midas berie z úspor, Butler okradne a zničí cudziu firmu; v knihe ani cent navyše. */
    private static void money(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        var ledger = sk.realms.economy.world.EconomyService.state(server).ledger();
        String account = sk.realms.economy.world.EconomyService.account(f).id();
        // Mesto dostane peniaze až so svojím vznikom.
        var state = sk.realms.economy.world.EconomyService.state(server);
        sk.realms.economy.world.NpcService.city(server).seedNow(ledger, state.events(), sk.realms.economy.config.NpcConfig.rules(), Minds.day(server));
        long supply = ledger.moneySupply(), had = ledger.balance(account);
        long got = sk.realms.economy.api.CityMoney.drain(server, f.getUUID(), 200, "realms_elite.senti.midas");
        var rivals = sk.realms.economy.api.CityMoney.rivals(server);
        helper.assertTrue(!rivals.isEmpty(), "mesto nemá firmy");
        var v = rivals.getFirst();
        got += sk.realms.economy.api.CityMoney.rob(server, v.id(), f.getUUID(), 500, "realms_elite.senti.butler");
        helper.assertTrue(got > 0 && ledger.balance(account) == had + got, "peniaze neprišli: " + got);
        helper.assertTrue(ledger.moneySupply() == supply, "vznikli nové peniaze");
        var last = rivals.getLast();
        helper.assertTrue(sk.realms.economy.api.CityMoney.ruin(server, last.id()) && sk.realms.economy.api.CityMoney.rival(server, last.id()) == null, "firma neskrachovala");
        EliteGameTests.done(helper);
    }

    /** Dom s truhlicou, dverami, fakľou, pieskom a trhovým stánkom: po skaze nič nevypadne, po obnove je všetko späť. */
    private static void ruins(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        var level = helper.getLevel();
        Reign r = ReignService.reign(server);
        r.flock = new Flock().sane();
        UUID who = person(helper, f, 2);
        f.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Folk.where(server, who).body().getEyePosition());
        Reign.Refusal made = Plumes.summon(f, Senti.BEHEMOTH.ordinal());
        helper.assertTrue(made == Reign.Refusal.NONE, "Behemoth nevznikol: " + made);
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
        int from = server.getTickCount();
        front.setHealth(front.getMaxHealth());
        front.invulnerableTime = 0;
        float full = f.getHealth();
        hit(helper, f, front);
        helper.assertTrue(f.getHealth() == full && front.getHealth() < front.getMaxHealth(), "vejár otvorený včas ranu nevrátil: " + f.getHealth() + "/" + full + ", " + front.getHealth() + ", drží " + f.isUsingItem());
        // Tiky servera, nie testu: pri zaťaženom stroji sa nezhodujú a vejár by rany ešte vracal.
        helper.runAfterDelay(12, () -> settled(helper, from + 12, () -> {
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
            front.discard();
            back.discard();
            EliteGameTests.done(helper);
        }));
    }

    /** Osem mocí v oboch podobách: cit z človeka do veci a do iného človeka, spiace mory, našepkaný cit, zhasnutie moci a pomsta amokov. */
    private static void mights(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        Reign r = ReignService.reign(server);
        r.flock = new Flock().sane();
        f.getInventory().clearContent();
        UUID who = person(helper, f, 2);
        Mob body = (Mob) Folk.where(server, who).body();
        long day = Minds.day(server);
        var anger = sk.realms.economy.mind.Emotion.ANGER;
        // Mešťan si mohol z inej skúšky priniesť silnejší cit a moc by vytiahla ten.
        Minds.release(server, who, null);
        for (var x : sk.realms.economy.mind.Emotion.values()) Minds.impose(server, who, x, 0, "", "", 7);
        Minds.impose(server, who, anger, 95, "", "", 7);
        // Cit voči konkrétnemu človeku musí zmiznúť tiež.
        Minds.impose(server, who, anger, 75, UUID.randomUUID().toString(), "niekto", 7);
        look(f, body);
        helper.assertTrue(Mights.use(f, Flock.Might.HOLLOW, true) == Reign.Refusal.EMPTY, "relikvia bez vytiahnutého citu");
        helper.assertTrue(Mights.use(f, Flock.Might.HOLLOW, false) == Reign.Refusal.NONE && r.flock.pulled == 1 + anger.ordinal() && Minds.of(server, who).level(anger, day) == 0, "Hollow cit nevytiahol");
        f.getInventory().setItem(f.getInventory().getSelectedSlot(), new ItemStack(net.minecraft.world.item.Items.CLOCK));
        helper.assertTrue(Mights.use(f, Flock.Might.HOLLOW, true) == Reign.Refusal.NONE && r.flock.pulled == 0 && f.getInventory().contains(x -> x.has(ReignContent.RELIC.get())), "Relic cit do veci nevložil");
        helper.assertTrue(Mights.use(f, Flock.Might.NOCTURNE, false) == Reign.Refusal.NONE && r.flock.sleepers.size() == 1 && Mights.use(f, Flock.Might.NOCTURNE, false) == Reign.Refusal.RESTING, "Nocturne moru neuložil");
        helper.assertTrue(Mights.use(f, Flock.Might.NOCTURNE, true) == Reign.Refusal.NONE && Mights.whisper(f, sk.realms.economy.mind.Emotion.TRUST.ordinal()) == Reign.Refusal.NONE && Minds.of(server, who).level(sk.realms.economy.mind.Emotion.TRUST, day) > 60, "Black Whisper cit nenašepkal");
        Minds.edit(server, who).grip = null;
        helper.assertTrue(Mights.use(f, Flock.Might.MOTHFALL, false) == Reign.Refusal.NONE && r.of(who) != null && r.flock.sleepers.isEmpty(), "Mothfall spiacu moru neprebudil");
        helper.assertTrue(Mights.use(f, Flock.Might.MOTHFALL, true) == Reign.Refusal.NONE && r.of(who) == null && r.flock.sleepers.size() == 1, "Curtain Call neuložil premenených spať");
        Mob husk = helper.spawn(EntityType.HUSK, helper.relativePos(f.blockPosition().offset(-2, 0, 0)));
        husk.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.STRENGTH, 600));
        look(f, husk);
        helper.assertTrue(Mights.use(f, Flock.Might.ECLIPSE, false) == Reign.Refusal.NONE && !husk.hasEffect(net.minecraft.world.effect.MobEffects.STRENGTH) && husk.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS), "Eclipse nezhasol silu tvora");
        helper.assertTrue(Mights.use(f, Flock.Might.ECLIPSE, true) == Reign.Refusal.NONE, "White Requiem nenašiel nikoho");
        husk.discard();
        java.util.Arrays.fill(r.flock.rest, 0);
        f.getInventory().setItem(f.getInventory().getSelectedSlot(), new ItemStack(net.minecraft.world.item.Items.CLOCK));
        helper.assertTrue(Plumes.summon(f, Senti.BUTLER.ordinal()) == Reign.Refusal.NONE, "amok nevzniklo");
        Reign.Servant s = r.servants.getLast();
        helper.assertTrue(Mights.use(f, Flock.Might.GENESIS, true) == Reign.Refusal.EMPTY, "Vendetta bez zastaveného amoka");
        Sentis.halt(server, s);
        helper.assertTrue(Mights.use(f, Flock.Might.GENESIS, true) == Reign.Refusal.NONE && !s.halted && r.servants.contains(s), "Vendetta ho neprivolala");
        // Predošlý človek bol medzitým premenený; koleso musí uvidieť ktokoľvek.
        UUID witness = person(helper, f, 2);
        helper.assertTrue(Mights.authority(f) == Reign.Refusal.NONE && Mights.authority(f) == Reign.Refusal.RESTING, "pávie koleso");
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(Minds.of(server, witness).level(sk.realms.economy.mind.Emotion.LOYALTY, Minds.day(server)) > 60, "kto videl koleso, nepokľakol");
            ReignService.end(server, s, Map.of());
            r.flock = new Flock().sane();
            f.getInventory().clearContent();
            EliteGameTests.done(helper);
        });
    }

    private static void look(ServerPlayer f, LivingEntity at) { f.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, at.getEyePosition()); }

    /** Metamorphosis a Nameless: je tým, čo vidí, s jeho veľkosťou a letom, a ľudia ho berú ako toho, za koho sa vydáva. */
    private static void shape(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        Reign r = ReignService.reign(server);
        r.flock = new Flock().sane();
        float tall = f.getBbHeight();
        LivingEntity bee = helper.spawn(EntityType.BEE, helper.relativePos(f.blockPosition().offset(-2, 1, 0)));
        ((Mob) bee).setNoAi(true);
        look(f, bee);
        Reign.Refusal a = Mights.use(f, Flock.Might.METAMORPHOSIS, false);
        helper.assertTrue(a == Reign.Refusal.NONE && Shape.on(f) && f.getBbHeight() < tall / 2 && f.getAbilities().mayfly, "včela: " + a + " " + f.getBbHeight());
        bee.discard();
        UUID who = person(helper, f, 2);
        r.flock.rest[Flock.Might.METAMORPHOSIS.ordinal()] = 0;
        look(f, (LivingEntity) Folk.where(server, who).body());
        Reign.Refusal b = Mights.use(f, Flock.Might.METAMORPHOSIS, true);
        helper.assertTrue(b == Reign.Refusal.NONE && Shape.nameless(f) && Minds.guise(f).id().equals(who.toString()) && r.flock.seen.size() == 2, "Nameless: " + b);
        Shape.shed(f);
        helper.assertTrue(!Shape.on(f) && f.getBbHeight() == tall && !Minds.guise(f).id().equals(who.toString()), "nie je zase sebou");
        r.flock = new Flock().sane();
        EliteGameTests.done(helper);
    }

    /** Akuma: vlastné telo stojí, on letí malý a cez V sa vráti; plášť ide otvoriť len vo vzduchu a pád nebolí. */
    private static void flight(GameTestHelper helper) {
        ServerPlayer f = EliteGameTests.transformed(helper);
        MinecraftServer server = server(helper);
        Vec3 own = f.position();
        float tall = f.getBbHeight();
        insect(f, Order.MOTH);
        Reign.Refusal a = Mights.use(f, Flock.Might.AKUMA, false);
        helper.assertTrue(a == Reign.Refusal.NONE && Possession.mode(f) == Reign.FLY && f.getAbilities().flying && Possession.look(f) == Reign.MOTH, "let akumy: " + a);
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.decoration.Mannequin.class, new AABB(BlockPos.containing(own)).inflate(4)).size() == 1, "vlastné telo nestojí");
        // Veľkosť tela sa v hre mení až pri ďalšom tiku.
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(f.getBbHeight() < tall * 0.6, "akuma je veľká " + f.getBbHeight());
            helper.assertTrue(Possession.key(f) && !Possession.away(f) && f.position().distanceTo(own) < 0.6 && !f.getAbilities().flying, "V ho nevrátilo do tela");
        });
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(f.getBbHeight() == tall, "ostal malý");
            f.setOnGround(true);
            sk.realms.elite.reign.Flight.glide(f, true);
            helper.assertTrue(!sk.realms.elite.reign.Flight.gliding(f), "kĺzanie zo zeme");
            f.setOnGround(false);
            sk.realms.elite.reign.Flight.glide(f, true);
            helper.assertTrue(sk.realms.elite.reign.Flight.gliding(f), "plášť sa neotvoril");
            // Medzi tikmi sa zdravie samo dopĺňa, porovnáva sa len pád.
            float before = f.getHealth();
            f.causeFallDamage(40, 1, helper.getLevel().damageSources().fall());
            helper.assertTrue(f.getHealth() == before, "pád bolí");
            sk.realms.elite.reign.Flight.glide(f, false);
            EliteGameTests.done(helper);
        });
    }

    /** Kus sveta sa načíta na pozadí a kým nie je hotový, telo v ňom moc nenájde: čaká sa, kým sú vidieť všetky. */
    private static void visible(GameTestHelper helper, ServerPlayer f, List<? extends Mob> mobs, Runnable then) {
        if (helper.getLevel().getEntitiesOfClass(Mob.class, f.getBoundingBox().inflate(10)).containsAll(mobs) || helper.getTick() > 300) then.run();
        else helper.runAfterDelay(1, () -> visible(helper, f, mobs, then));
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
