package sk.realms.elite.client.review;

import java.util.List;
import java.util.Map;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import sk.realms.economy.content.BuildingContent;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Townsfolk;
import sk.realms.elite.astral.Meeting;
import sk.realms.elite.core.Akuma;
import sk.realms.elite.core.Order;
import sk.realms.elite.core.Reign;
import sk.realms.elite.reign.ReignContent;
import sk.realms.elite.reign.Sentis;
import sk.realms.elite.reign.FormEntity;
import sk.realms.elite.reign.ReignMenu;
import sk.realms.elite.reign.ReignService;
import sk.realms.elite.reign.client.ReignScreen;
import sk.realms.elite.world.EliteService;

/** Akumovia (REVIEW_SCENE=akumovia podoby a okno, akumovia_ikony predloha obrázkov, akumovia_svety Intrusion, akumovia_pohyb a akumovia_moc videá). */
final class ReignScene {
    private static final java.util.Set<java.util.UUID> USED = new java.util.HashSet<>();

    private ReignScene() {
    }

    private static String at(double x, double y, double z) { return ReviewCapture.at(x, y, z); }

    static Reign.Servant servant(MinecraftServer srv, int i) { return ReignService.reign(srv).servants.get(i); }

    static java.util.UUID person(ServerPlayer p, double x, double z) {
        var body = BuildingContent.VISITOR.get().create(p.level(), EntitySpawnReason.MOB_SUMMONED);
        do body.person = Townsfolk.pick(p.level().getServer(), p.getRandom()); while (!USED.add(body.person));
        body.setNoAi(true);
        Vec3 at = ReviewCapture.spot(x, 0, z);
        body.snapTo(at.x, at.y, at.z, 180, 0);
        body.setYHeadRot(180);
        p.level().addFreshEntity(body);
        return body.person;
    }

    /** Akuma, s ktorým sa dá hrať: z náhodného človeka, z tvora z jeho druhu. */
    static Reign.Servant akuma(MinecraftServer srv, Akuma k, double x, double z, float yaw) {
        ServerPlayer p = ReviewCapture.player(srv);
        EliteService.order(srv).store(p.getUUID(), Order.piece(Order.MOTH, 1));
        Reign.Refusal no;
        if (k.human()) no = ReignService.offer(p, person(p, x, z), k, true, false);
        else {
            Entity e = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace(k.beast)).create(p.level(), EntitySpawnReason.COMMAND);
            e.snapTo(ReviewCapture.spot(x, 0, z));
            p.level().addFreshEntity(e);
            no = ReignService.offer(p, (LivingEntity) e, true);
        }
        if (no != Reign.Refusal.NONE) throw new IllegalStateException(k + ": " + no);
        Reign.Servant s = ReignService.reign(srv).of(k);
        put(s, x, 0, z, yaw);
        return s;
    }

    static void clear(MinecraftServer srv) { for (Reign.Servant s : List.copyOf(ReignService.reign(srv).servants)) ReignService.end(srv, s, Map.of()); }

    /** Len telo na pozeranie, bez záznamu. */
    private static void body(MinecraftServer srv, Akuma k, boolean female, double x, double z, float yaw) {
        ServerPlayer p = ReviewCapture.player(srv);
        Reign.Servant s = new Reign.Servant();
        s.akuma = k.ordinal() + 1;
        FormEntity b = ReignContent.type(s).create(p.level(), EntitySpawnReason.COMMAND);
        b.female(female);
        b.setNoAi(true);
        b.setNoGravity(true);
        Vec3 at = ReviewCapture.spot(x, 0, z);
        b.snapTo(at.x, at.y, at.z, yaw, 0);
        b.setYHeadRot(yaw);
        b.setYBodyRot(yaw);
        p.level().addFreshEntity(b);
    }

    private static void away(MinecraftServer srv) {
        var all = new java.util.ArrayList<Entity>();
        ReviewCapture.player(srv).level().getAllEntities().forEach(all::add);
        for (Entity e : all) if (!(e instanceof ServerPlayer) && e instanceof LivingEntity) e.discard();
    }

    static void put(Reign.Servant s, double x, double y, double z, float yaw) {
        FormEntity b = ReignService.body(s);
        if (b == null) throw new IllegalStateException("bez tela: " + s.name);
        Vec3 at = ReviewCapture.spot(x, y, z);
        b.setNoAi(true);
        b.snapTo(at.x, at.y, at.z, yaw, 0);
        b.setYHeadRot(yaw);
        b.setYBodyRot(yaw);
    }

    static void camera(ReviewCapture r, String at, int fov) {
        r.command("tp @a " + at);
        r.client("zorný uhol", mc -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.fov().set(fov);
            mc.options.hideGui = true;
        });
        r.waitTicks(25);
    }

    /** Vyplní priestor; príkaz fill by desatinné súradnice nezobral. */
    private static void box(ReviewCapture r, int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
        r.server(srv -> {
            var level = ReviewCapture.player(srv).level();
            for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(ReviewCapture.spot(x0, y0, z0)), BlockPos.containing(ReviewCapture.spot(x1, y1, z1)))) level.setBlock(p, b.defaultBlockState(), 2);
        });
    }

    static void script(ReviewCapture r, String scene) {
        r.command("difficulty normal", "gamerule mob_griefing false", "gamemode creative @a", "tp @a " + at(0.5, 0, -20) + " 180 4");
        r.waitTicks(80);
        box(r, -60, -1, -90, 60, -1, 30, Blocks.POLISHED_BLACKSTONE);
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            EliteService.appoint(p);
            if (!EliteService.magic(p)) EliteService.order(srv).flip(p.getUUID());
            EliteService.restore(p);
        });
        switch (scene) {
            case "akumovia" -> {
                portraits(r);
                window(r);
            }
            case "akumovia_ikony" -> icons(r);
            case "akumovia_svety" -> worlds(r);
            case "akumovia_pohyb" -> moves(r);
            default -> deeds(r);
        }
    }

    /** Muž a žena vedľa seba, potom všetci spolu. */
    private static void portraits(ReviewCapture r) {
        r.command("time set 1000", "gamemode spectator @a");
        for (Akuma k : Akuma.values()) {
            r.server(srv -> {
                away(srv);
                double side = k.gendered() ? Math.max(0.9, k.width() * 0.8) : 0;
                body(srv, k, false, 0.5 - side, -26, 10);
                if (k.gendered()) body(srv, k, true, 0.5 + side, -26, -10);
            });
            double tall = Math.max(2, k.height()), far = Math.max(3.4, Math.max(tall, k.width() * (k.gendered() ? 2 : 1.2)) * 1.45);
            camera(r, at(0.5, tall * 0.55 - 1.3, -26 + far) + " 180 5", 55);
            r.shot("akumovia/" + k.key(), k.key(), "world", null, null);
        }
        r.server(srv -> {
            away(srv);
            for (Akuma k : Akuma.values()) body(srv, k, k.ordinal() % 2 == 0, -12 + k.ordinal() % 7 * 4.2, -18 - k.ordinal() / 7 * 5, 0);
        });
        camera(r, at(0.5, 5, -6) + " 180 17", 65);
        r.shot("akumovia/vsetci", "Všetkých dvadsaťosem", "world", null, null);
        r.server(ReignScene::away);
    }

    /** Predloha obrázkov do okna: postava pred jednofarebnou stenou, ktorú tools/art/elite/akumy_ikony.py odstráni. */
    private static void icons(ReviewCapture r) {
        r.command("time set 6000", "gamemode spectator @a");
        box(r, -20, -1, -36, 20, -1, -8, Blocks.LIME_CONCRETE);
        box(r, -20, 0, -36, 20, 20, -36, Blocks.LIME_CONCRETE);
        for (Akuma k : Akuma.values()) {
            r.server(srv -> {
                away(srv);
                body(srv, k, k == Akuma.GORGON || k == Akuma.BRIDE || k == Akuma.GOVERNESS || k == Akuma.MAJORITY || k == Akuma.POSTSCRIPT || k == Akuma.PLUSONE, 0.5, -26, -20);
            });
            double tall = Math.max(1.4, k.height() * (k == Akuma.CERBERUS || k == Akuma.PAV ? 1.8 : 1));
            camera(r, at(0.5, tall * 0.55 + (k == Akuma.INSOMNIA || k == Akuma.ECHO ? 0.6 : 0) - 1.62, -26 + tall * 2.6) + " 180 0", 40);
            r.shot("ikony/" + k.key(), k.key(), "world", null, null);
        }
    }

    /** Okno: komu, čo z neho bude a ako ho vie niekto poraziť; potom služobníci. */
    private static void window(ReviewCapture r) {
        r.command("tp @a " + at(0.5, 0, -20) + " 180 4", "gamemode creative @a");
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            for (int i = 0; i < 9; i++) {
                var who = person(p, -8 + i * 2, -34);
                Minds.impose(srv, who, new Emotion[] {Emotion.INJUSTICE, Emotion.FEAR, Emotion.ENVY, Emotion.SADNESS}[i % 4], 90 - i * 6, "", "", 5);
            }
            akuma(srv, Akuma.GOVERNESS, 3, -30, 0);
            EliteService.order(srv).store(p.getUUID(), Order.piece(Order.MOTH, 1));
            ReignMenu.open(p);
        });
        r.until("okno", mc -> mc.screen instanceof ReignScreen s && s.getMenu().view() != null);
        r.client("výber", mc -> {
            ReignScreen s = (ReignScreen) mc.screen;
            for (var row : s.getMenu().view().rows) if (row.servant == 0 && !row.player) {
                s.ask(ReignMenu.Action.PICK, 0, row.id);
                break;
            }
        });
        r.until("človek", mc -> mc.screen instanceof ReignScreen s && s.getMenu().view().detail != null);
        r.client("záložka", mc -> ((ReignScreen) mc.screen).selectTab(0));
        r.waitTicks(10);
        r.shot("okno/ludia", "Ľudia: nájdi kohokoľvek na svete", "gui", null, null);
        for (Akuma k : Akuma.values()) if (k.human()) {
            r.client("ponuka", mc -> {
                ((ReignScreen) mc.screen).selectTab(1);
                ((ReignScreen) mc.screen).choose(k.ordinal(), k.ordinal() % 2 == 1);
            });
            r.waitTicks(4);
            r.shot("okno/" + k.key(), "Akumovia: " + k.key(), "gui", null, null);
        }
        r.client("služobníci", mc -> ((ReignScreen) mc.screen).selectTab(2));
        r.waitTicks(10);
        r.shot("okno/sluzobnici", "Služobníci a rozkazy", "gui", null, null);
        r.client("zavrieť", mc -> mc.player.closeContainer());
        r.server(ReignScene::clear);
    }

    /** Svet v hlave, tri vety a premena, od výberu v okne po návrat. */
    private static void worlds(ReviewCapture r) {
        for (Akuma k : Akuma.values()) if (k.human()) {
            r.command("gamemode survival @a", "tp @a " + at(0.5, 0, -20) + " 180 4");
            r.server(srv -> {
                ServerPlayer p = ReviewCapture.player(srv);
                away(srv);
                EliteService.order(srv).store(p.getUUID(), Order.piece(Order.MOTH, 1));
                var who = person(p, 0.5, -26);
                Meeting.reset();
                Meeting.Refusal no = Meeting.begin(p, who);
                if (no != Meeting.Refusal.NONE) throw new IllegalStateException("rozhovor: " + no);
            });
            r.until("Intrusion", mc -> mc.level != null && mc.level.dimension().identifier().getPath().equals("astral") && mc.screen == null);
            r.waitTicks(20);
            r.server(srv -> {
                Reign.Refusal no = Meeting.offer(ReviewCapture.player(srv), k, true);
                if (no != Reign.Refusal.NONE) throw new IllegalStateException(k + ": " + no);
            });
            r.client("oči", mc -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.fov().set(80);
                mc.options.hideGui = false;
            });
            r.waitTicks(26);
            r.shot("svety/" + k.key(), "Svet v hlave: " + k.key(), "world", null, null);
            if (k == Akuma.MONTECRISTO || k == Akuma.GORGON || k == Akuma.OVERTIME) r.film("svet_" + k.key(), 200);
            else r.waitTicks(150);
            r.until("späť", mc -> mc.level != null && mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD && mc.screen == null);
            r.server(ReignScene::clear);
            r.waitTicks(20);
        }
    }

    /** Pohyby: moc a veľká moc každého. */
    private static void moves(ReviewCapture r) {
        r.command("time set 1000", "gamemode spectator @a");
        for (Akuma k : Akuma.values()) {
            r.server(srv -> {
                away(srv);
                body(srv, k, k.ordinal() % 2 == 0, 0.5, -26, -15);
            });
            double tall = Math.max(2, k.height()), far = Math.max(3.2, Math.max(tall, k.width()) * 1.6);
            camera(r, at(0.5, tall * 0.6 - 1.3, -26 + far) + " 180 6", 55);
            r.film(k.key(), 4);
            for (InteractionHand hand : InteractionHand.values()) {
                r.server(srv -> {
                    for (Entity e : ReviewCapture.player(srv).level().getAllEntities()) if (e instanceof FormEntity f) f.swing(hand, true);
                });
                r.film(k.key() + (hand == InteractionHand.OFF_HAND ? "_velka" : "_moc"), 34);
            }
        }
        r.server(ReignScene::away);
    }

    /** Čo robia na ulici: moc na človeka a na nepriateľa. */
    private static void deeds(ReviewCapture r) {
        r.command("time set 1000", "gamemode spectator @a");
        for (int x : new int[] {-14, -5, 4, 13}) PlumeScene.house(r, x);
        for (Akuma k : new Akuma[] {Akuma.MONTECRISTO, Akuma.HYDE, Akuma.FORECAST, Akuma.STRINGS, Akuma.FROSTBITE, Akuma.GORGON, Akuma.BASTION, Akuma.PLUSONE, Akuma.BLUEPRINT, Akuma.BLACKOUT, Akuma.FREEFALL, Akuma.PAV}) {
            r.server(srv -> {
                clear(srv);
                away(srv);
                Reign.Servant s = akuma(srv, k, -2.5, -26, 300);
                ServerPlayer p = ReviewCapture.player(srv);
                person(p, 2.5, -23);
                person(p, 4, -25.5);
                var foe = EntityType.PILLAGER.create(p.level(), EntitySpawnReason.COMMAND);
                foe.setNoAi(true);
                foe.snapTo(ReviewCapture.spot(2.6, 0, -27).x, ReviewCapture.spot(2.6, 0, -27).y, ReviewCapture.spot(2.6, 0, -27).z, 90, 0);
                foe.setYHeadRot(90);
                foe.setYBodyRot(90);
                p.level().addFreshEntity(foe);
                s.order = Reign.Order.LIVE.ordinal();
            });
            // Vytrvalá búrka v pomalom cloude rozkmitá hmlu hry, preto každý záber začína jasným dňom.
            r.command("weather clear", "time set 1000");
            camera(r, k == Akuma.BLUEPRINT || k == Akuma.BASTION || k == Akuma.PAV ? at(1, 2.4, -14) + " 180 6" : at(0.6, 0.6, -19.5) + " 180 2", 60);
            r.film("cin_" + k.key(), 0, 6);
            r.server(srv -> strike(srv, k, true));
            r.film("cin_" + k.key(), 6, 46);
            r.server(srv -> strike(srv, k, false));
            r.film("cin_" + k.key(), 46, 100);
        }
        r.server(ReignScene::clear);
    }

    private static void strike(MinecraftServer srv, Akuma k, boolean foe) {
        Reign.Servant s = ReignService.reign(srv).of(k);
        if (s == null) return;
        java.util.Arrays.fill(s.rest, 0);
        FormEntity b = ReignService.body(s);
        LivingEntity at = b.level().getEntitiesOfClass(LivingEntity.class, b.getBoundingBox().inflate(12), e -> foe ? e instanceof Pillager : Folk.of(e) != null && !(e instanceof FormEntity)).stream().findFirst().orElse(null);
        Sentis.trial(srv, s, at);
    }
}
