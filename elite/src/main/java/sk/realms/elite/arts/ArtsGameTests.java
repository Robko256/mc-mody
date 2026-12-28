package sk.realms.elite.arts;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.architect.ArchitectService;
import sk.realms.elite.beast.BeastService;
import sk.realms.elite.dimen.DimenService;
import sk.realms.elite.judge.JudgeService;
import sk.realms.elite.necro.NecroArmy;
import sk.realms.elite.necro.NecroService;
import sk.realms.elite.phantom.Figment;
import sk.realms.elite.phantom.PhantomService;
import sk.realms.elite.trial.Seat;

/** Štyri činy každého člena proti obyčajným tvorom: príšery aj krava, bez jediného obyvateľa. */
public final class ArtsGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsElite.MODID);
    private static final List<EntityType<? extends Mob>> KINDS = List.of(EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER, EntityType.CREEPER, EntityType.COW);

    static {
        TESTS.register("arts_architect", () -> ArtsGameTests::architect);
        TESTS.register("arts_judge", () -> ArtsGameTests::judge);
        TESTS.register("arts_phantom", () -> ArtsGameTests::phantom);
        TESTS.register("arts_necro", () -> ArtsGameTests::necro);
        TESTS.register("arts_necro_bare", () -> ArtsGameTests::bareNecro);
        TESTS.register("arts_pack", () -> ArtsGameTests::pack);
        TESTS.register("arts_dimen", () -> ArtsGameTests::dimen);
    }

    private ArtsGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    private static void dismiss(MinecraftServer s) {
        ArchitectService.dismiss(s);
        JudgeService.dismiss(s);
        PhantomService.dismiss(s);
        NecroService.dismiss(s);
        BeastService.dismiss(s);
        DimenService.dismiss(s);
        Arts.reset();
    }

    private static void stand(GameTestHelper h, Entity e, double x, double z, float yaw) {
        BlockPos at = h.absolutePos(new BlockPos(0, 1, 0));
        e.snapTo(at.getX() + x + 0.5, at.getY(), at.getZ() + z + 0.5, yaw, 0);
        e.setYHeadRot(yaw);
        e.setDeltaMovement(Vec3.ZERO);
        e.setOnGround(true);
    }

    private static ServerPlayer appointed(GameTestHelper h, Seat seat) {
        MinecraftServer s = h.getLevel().getServer();
        dismiss(s);
        s.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "clen-test"), false);
        ServerPlayer p = new ServerPlayer(s, h.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        s.getPlayerList().placeNewPlayer(connection, p, cookie);
        p.connection.markClientLoaded();
        p.setGameMode(GameType.SURVIVAL);
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 2000, 4));
        stand(h, p, 2, 4, -90);
        switch (seat) {
            case MIND_ARCHITECT -> ArchitectService.appoint(p);
            case JUDGE -> JudgeService.appoint(p);
            case PHANTOM -> PhantomService.appoint(p);
            case NECROMANCER -> NecroService.appoint(p);
            case PACK_LORD -> BeastService.appoint(p);
            default -> DimenService.appoint(p);
        }
        h.assertTrue(Arts.seat(p) == seat, "hráč nekoná za člena " + seat);
        return p;
    }

    private static Mob mob(GameTestHelper h, EntityType<? extends Mob> type, double x, double z) {
        Mob m = h.spawn(type, new BlockPos(1, 1, 1));
        m.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 2000, 0));
        stand(h, m, x, z, 90);
        return m;
    }

    /** Nekromant s holými rukami: úder zraní aj človeka, rozkaz platí a vojak človeka zabije. */
    private static void bareNecro(GameTestHelper h) {
        ServerPlayer p = appointed(h, Seat.NECROMANCER);
        MinecraftServer s = h.getLevel().getServer();
        p.getInventory().clearContent();
        sk.realms.economy.content.VenueVisitor v = visitor(h, 5, 4);
        UUID who = v.person;
        use(h, p, Act.STRIKE);
        h.assertTrue(v.getHealth() < v.getMaxHealth() && v.isAlive(), "úder bez Kosy človeka nezranil: " + v.getHealth());
        NecroService.wield(p, sk.realms.elite.necro.NecroNetwork.Action.COMMAND, 2);
        h.assertTrue(NecroService.necro(s).command == sk.realms.elite.necro.Necro.Command.values()[2], "rozkaz bez Kosy neplatil");
        v.invulnerableTime = 0;
        h.assertTrue(!v.hurtServer(h.getLevel(), h.getLevel().damageSources().lava(), 4), "človeka zranila láva");
        for (int i = 0; i < 3 && v.isAlive(); i++) Arts.hurt(p, v, 9);
        h.assertTrue(!v.isAlive() && sk.realms.economy.mind.Folk.find(s, who) == null, "zabitý mešťan ostal v meste");
        dismiss(s);
        h.succeed();
    }

    private static sk.realms.economy.content.VenueVisitor visitor(GameTestHelper h, double x, double z) {
        sk.realms.economy.content.VenueVisitor v = h.spawn(sk.realms.economy.content.BuildingContent.VISITOR.get(), new BlockPos(1, 1, 1));
        v.sheltered = true;
        v.setNoAi(true);
        v.person = sk.realms.economy.mind.Townsfolk.pick(h.getLevel().getServer(), h.getLevel().getRandom());
        v.look();
        stand(h, v, x, z, 90);
        return v;
    }

    private static void use(GameTestHelper h, ServerPlayer p, Act a) {
        String no = Arts.use(p, a);
        h.assertTrue(no == null, a + " sa nedalo použiť: " + no);
    }

    private static boolean struck(ServerPlayer p, LivingEntity e) { return !e.isAlive() || (e.getLastHurtByMob() == p || Brawl.serves(e, p)) && e.getHealth() < e.getMaxHealth(); }

    /** Každý druh dostane čin sám a do {@code wait} tikov ho musí pocítiť. */
    private static void each(GameTestHelper h, GameTestSequence seq, ServerPlayer p, Act a, double x, int wait) {
        for (EntityType<? extends Mob> type : KINDS) {
            Mob[] m = new Mob[1];
            seq.thenExecute(() -> {
                Arts.reset();
                stand(h, p, 2, 4, -90);
                m[0] = mob(h, type, x, 4);
                use(h, p, a);
            }).thenExecuteAfter(wait, () -> {
                h.assertTrue(struck(p, m[0]), a + " nezasiahol tvora " + type.getDescriptionId());
                m[0].discard();
            });
        }
    }

    private static List<Mob> all(GameTestHelper h) {
        List<Mob> out = new ArrayList<>();
        for (int i = 0; i < KINDS.size(); i++) out.add(mob(h, KINDS.get(i), 4 + i % 2 * 2, 1 + i * 1.5));
        return out;
    }

    private static void done(GameTestHelper h, GameTestSequence seq) {
        seq.thenExecute(() -> {
            MinecraftServer s = h.getLevel().getServer();
            dismiss(s);
            // Korisť porazených nesmie ostať ležať pre ďalšie skúšky.
            for (var e : h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(h.absolutePos(net.minecraft.core.BlockPos.ZERO)).inflate(48))) e.discard();
            s.setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true);
        }).thenSucceed();
    }

    /** Hod zraní hodeného aj toho, do koho letí; bludisko všetkých zmätie a zrúti sa; myseľ preživšieho bojuje za Architekta. */
    private static void architect(GameTestHelper h) {
        ServerPlayer p = appointed(h, Seat.MIND_ARCHITECT);
        GameTestSequence seq = h.startSequence();
        each(h, seq, p, Act.STRIKE, 5, 30);
        each(h, seq, p, Act.FINISH, 5, 24);
        List<Mob> crowd = new ArrayList<>();
        Mob[] tough = new Mob[1];
        seq.thenExecute(() -> {
            Arts.reset();
            stand(h, p, 4, 4, -90);
            crowd.addAll(all(h));
            use(h, p, Act.CROWD);
            h.assertTrue(crowd.stream().allMatch(m -> Brawl.mode(m) == Brawl.Mode.LOST), "niekto v bludisku nezablúdil");
            h.assertTrue(!h.getLevel().getEntitiesOfClass(MazeWall.class, p.getBoundingBox().inflate(14)).isEmpty(), "múry nevyrástli");
        }).thenExecuteAfter(MindArts.MAZE + 12, () -> {
            h.assertTrue(crowd.stream().anyMatch(m -> struck(p, m)), "zrútené múry nikoho nezranili");
            h.assertTrue(h.getLevel().getEntitiesOfClass(MazeWall.class, p.getBoundingBox().inflate(30)).isEmpty(), "múry ostali stáť");
            crowd.forEach(Entity::discard);
            Arts.reset();
            stand(h, p, 2, 4, -90);
            tough[0] = mob(h, EntityType.IRON_GOLEM, 5, 4);
            use(h, p, Act.FINISH);
        }).thenExecuteAfter(24, () -> {
            h.assertTrue(tough[0].isAlive() && Brawl.serves(tough[0], p), "preživší sa nestal bábkou");
            tough[0].discard();
            use(h, p, Act.DASH);
        });
        done(h, seq);
    }

    /** Reťaz pritiahne; tribunál všetkých podrží a potom vracia rany; vina robí kladivo ťažším. */
    private static void judge(GameTestHelper h) {
        ServerPlayer p = appointed(h, Seat.JUDGE);
        GameTestSequence seq = h.startSequence();
        each(h, seq, p, Act.STRIKE, 6, 8);
        each(h, seq, p, Act.FINISH, 5, 18);
        List<Mob> crowd = new ArrayList<>();
        seq.thenExecute(() -> {
            Arts.reset();
            stand(h, p, 4, 4, -90);
            crowd.addAll(all(h));
            use(h, p, Act.CROWD);
        }).thenExecuteAfter(12, () -> {
            h.assertTrue(crowd.stream().allMatch(Arts::held), "niekto nekľačí");
            Mob z = crowd.getFirst();
            float mine = p.getHealth(), his = z.getHealth();
            p.hurtServer(h.getLevel(), h.getLevel().damageSources().mobAttack(z), 4);
            h.assertTrue(p.getHealth() >= mine && z.getHealth() < his, "rana odsúdeného sa nevrátila jemu");
        }).thenExecuteAfter(LawArts.KNEEL, () -> {
            h.assertTrue(crowd.stream().noneMatch(Arts::held), "reťaze nepovolili");
            crowd.forEach(Entity::discard);
            use(h, p, Act.DASH);
        });
        done(h, seq);
    }

    /** Bodnutie nechá na mieste dvojníka; maskovaní sa pobijú medzi sebou; pohyb vymení miesta. */
    private static void phantom(GameTestHelper h) {
        ServerPlayer p = appointed(h, Seat.PHANTOM);
        GameTestSequence seq = h.startSequence();
        each(h, seq, p, Act.STRIKE, 5, 2);
        seq.thenExecute(() -> h.assertTrue(!h.getLevel().getEntitiesOfClass(Figment.class, p.getBoundingBox().inflate(12)).isEmpty(), "po bodnutí neostal dvojník"));
        each(h, seq, p, Act.FINISH, 5, 26);
        List<Mob> crowd = new ArrayList<>();
        seq.thenExecute(() -> {
            Arts.reset();
            stand(h, p, 4, 4, -90);
            crowd.addAll(all(h));
            use(h, p, Act.CROWD);
        }).thenExecuteAfter(120, () -> {
            h.assertTrue(crowd.stream().filter(m -> !m.isAlive() || m.getHealth() < m.getMaxHealth()).count() >= 2, "maskovaní sa nepobili");
            crowd.forEach(Entity::discard);
            h.getLevel().getEntitiesOfClass(Figment.class, p.getBoundingBox().inflate(40)).forEach(Entity::discard);
            Arts.reset();
            stand(h, p, 2, 4, -90);
            Vec3 was = p.position();
            use(h, p, Act.DASH);
            h.assertTrue(p.position().distanceTo(was) > 1.5, "Prízrak sa nepohol");
            Vec3 there = p.position();
            Figment f = h.getLevel().getEntitiesOfClass(Figment.class, p.getBoundingBox().inflate(20)).getFirst();
            h.assertTrue(f.position().distanceTo(was) < 0.5, "na starom mieste nie je dvojník");
            Vec3 d = f.getBoundingBox().getCenter().subtract(p.getEyePosition());
            p.snapTo(there.x, there.y, there.z, (float) Math.toDegrees(Math.atan2(-d.x, d.z)), 0);
            p.setYHeadRot(p.getYRot());
            Arts.reset();
            use(h, p, Act.DASH);
            h.assertTrue(p.position().distanceTo(was) < 0.5 && f.position().distanceTo(there) < 0.5, "miesta sa nevymenili");
            f.discard();
        });
        done(h, seq);
    }

    /** Kto padne pod Kosou, vstane ako vojak vo vlastnom tele; ruky držia; Kolos udrie. */
    private static void necro(GameTestHelper h) {
        ServerPlayer p = appointed(h, Seat.NECROMANCER);
        GameTestSequence seq = h.startSequence();
        each(h, seq, p, Act.STRIKE, 4, 2);
        each(h, seq, p, Act.FINISH, 6, GraveArts.FIST + 3);
        List<Mob> crowd = new ArrayList<>();
        seq.thenExecute(() -> {
            Arts.reset();
            stand(h, p, 2, 4, -90);
            Mob cow = mob(h, EntityType.COW, 4, 4);
            cow.setHealth(1);
            use(h, p, Act.STRIKE);
            h.assertTrue(!cow.isAlive(), "krava prežila");
        }).thenExecuteAfter(3, () -> {
            h.assertTrue(NecroArmy.loaded().stream().anyMatch(m -> m.getType() == EntityType.COW), "krava nevstala ako vojak");
            crowd.addAll(all(h));
            Arts.reset();
            stand(h, p, 4, 4, -90);
            use(h, p, Act.CROWD);
            h.assertTrue(crowd.stream().allMatch(Arts::held), "niekoho ruky nedržia");
        }).thenExecuteAfter(15, () -> {
            h.assertTrue(crowd.stream().allMatch(m -> struck(p, m)), "ruky neškrtia");
            crowd.forEach(Entity::discard);
            Arts.reset();
            Vec3 was = p.position();
            use(h, p, Act.DASH);
            h.runAfterDelay(11, () -> h.assertTrue(p.position().distanceTo(was) > 1, "Nekromant nevstal inde"));
        }).thenIdle(14);
        done(h, seq);
    }

    /** Pazúry, rev, ktorý odhodí, a spoločný skok. */
    private static void pack(GameTestHelper h) {
        ServerPlayer p = appointed(h, Seat.PACK_LORD);
        GameTestSequence seq = h.startSequence();
        each(h, seq, p, Act.STRIKE, 4, 2);
        each(h, seq, p, Act.FINISH, 6, PackArts.LEAP + 3);
        List<Mob> crowd = new ArrayList<>();
        List<Double> far = new ArrayList<>();
        seq.thenExecute(() -> {
            Arts.reset();
            stand(h, p, 4, 4, -90);
            crowd.addAll(all(h));
            crowd.forEach(m -> far.add(m.position().distanceTo(p.position())));
            use(h, p, Act.CROWD);
        }).thenExecuteAfter(8, () -> {
            h.assertTrue(crowd.stream().allMatch(m -> struck(p, m)), "rev niekoho nezasiahol");
            int n = 0;
            for (int i = 0; i < crowd.size(); i++) if (!crowd.get(i).isAlive() || crowd.get(i).position().distanceTo(p.position()) > far.get(i) + 0.5) n++;
            h.assertTrue(n >= 4, "rev odhodil len " + n);
            crowd.forEach(Entity::discard);
            use(h, p, Act.DASH);
            h.assertTrue(p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH) > 0.6, "beh nepridal skok");
        });
        done(h, seq);
    }

    /** Rez, obrátený priestor, zloženie a skoky. */
    private static void dimen(GameTestHelper h) {
        ServerPlayer p = appointed(h, Seat.DIMENSIONIST);
        GameTestSequence seq = h.startSequence();
        each(h, seq, p, Act.STRIKE, 6, 2);
        each(h, seq, p, Act.FINISH, 6, RiftArts.FOLD + 2);
        seq.thenExecute(() -> {
            Arts.reset();
            stand(h, p, 2, 4, -90);
            use(h, p, Act.CROWD);
            for (Mob m : all(h)) {
                float mine = p.getHealth(), his = m.getHealth();
                p.invulnerableTime = 0;
                p.hurtServer(h.getLevel(), h.getLevel().damageSources().mobAttack(m), 5);
                h.assertTrue(p.getHealth() >= mine && m.getHealth() < his, "rana sa nevrátila: " + m.getType().getDescriptionId());
                m.discard();
            }
            Vec3 was = p.position();
            use(h, p, Act.DASH);
            h.runAfterDelay(12, () -> h.assertTrue(p.position().distanceTo(was) > 1.5, "Dimenzionista neskočil"));
        }).thenIdle(14);
        done(h, seq);
    }
}
