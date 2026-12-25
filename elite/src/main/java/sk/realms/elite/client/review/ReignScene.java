package sk.realms.elite.client.review;

import java.util.List;
import java.util.Map;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import sk.realms.economy.content.BuildingContent;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Townsfolk;
import sk.realms.elite.core.Order;
import sk.realms.elite.core.Reign;
import sk.realms.elite.reign.Arcana;
import sk.realms.elite.reign.FormEntity;
import sk.realms.elite.reign.Possession;
import sk.realms.elite.reign.ReignMenu;
import sk.realms.elite.reign.ReignService;
import sk.realms.elite.reign.client.ReignScreen;
import sk.realms.elite.world.EliteService;

/** Snímky schopností zakladateľa (REVIEW_SCENE=autorita): agenti, bytosti, moci, okno, cudzie telo a projekcia. */
final class ReignScene {
    private static final java.util.Set<java.util.UUID> USED = new java.util.HashSet<>();

    private ReignScene() {
    }

    private static String at(double x, double y, double z) { return ReviewCapture.at(x, y, z); }

    private static Reign.Servant servant(MinecraftServer srv, int i) { return ReignService.reign(srv).servants.get(i); }

    private static java.util.UUID person(ServerPlayer p, double x, double z) {
        var body = BuildingContent.VISITOR.get().create(p.level(), EntitySpawnReason.MOB_SUMMONED);
        do body.person = Townsfolk.pick(p.getRandom()); while (!USED.add(body.person));
        body.setNoAi(true);
        Vec3 at = ReviewCapture.spot(x, 0, z);
        body.snapTo(at.x, at.y, at.z, 180, 0);
        body.setYHeadRot(180);
        p.level().addFreshEntity(body);
        return body.person;
    }

    private static void agent(ServerPlayer p, Reign.Power power) {
        java.util.UUID who = person(p, 0.5, 16);
        EliteService.order(p.level().getServer()).store(p.getUUID(), Order.piece(Order.MOTH, power.ordinal()));
        ReignService.sway(p, who);
        Reign.Refusal r = ReignService.offer(p, who, power, 20, -1);
        if (r != Reign.Refusal.NONE) throw new IllegalStateException(power + ": " + r);
    }

    private static void being(ServerPlayer p, String name, int form, int size, int powers) {
        EliteService.member(p).cane.clear();
        EliteService.order(p.level().getServer()).store(p.getUUID(), Order.piece(Order.BUTTERFLY, form));
        Reign.Refusal r = ReignService.create(p, new ReignService.Draft(name, form, true, ReignService.face(new java.util.Random(7), true), 1, size, form, 20, -1, false, powers));
        if (r != Reign.Refusal.NONE) throw new IllegalStateException(name + ": " + r);
        servant(p.level().getServer(), ReignService.reign(p.level().getServer()).servants.size() - 1).order = Reign.Order.LIVE.ordinal();
    }

    private static void put(Reign.Servant s, double x, double y, double z, float yaw) {
        FormEntity b = ReignService.body(s);
        if (b == null) throw new IllegalStateException("bez tela: " + s.name);
        Vec3 at = ReviewCapture.spot(x, y, z);
        b.setNoAi(true);
        b.snapTo(at.x, at.y, at.z, yaw, 0);
        b.setYHeadRot(yaw);
        b.setYBodyRot(yaw);
    }

    private static void camera(ReviewCapture r, String at, int fov) {
        r.command("tp @a " + at);
        r.client("zorný uhol", mc -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.fov().set(fov);
            mc.options.hideGui = true;
        });
        r.waitTicks(25);
    }

    /** {@code only} = len moci vonku, na rýchlu kontrolu. */
    static void script(ReviewCapture r, boolean only) {
        r.hall();
        r.command("fill " + at(-5, 0, 15) + " " + at(5, 0, 17) + " minecraft:polished_blackstone_slab[type=double]");
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            Order o = EliteService.order(srv);
            EliteService.member(p).cane.clear();
            if (!EliteService.magic(p)) o.flip(p.getUUID());
            EliteService.restore(p);
            for (Reign.Power x : Reign.Power.values()) agent(p, x);
            being(p, "Ada", 0, 100, 0b1001);
            being(p, "Bralo", 1, 130, 0b100000);
            being(p, "Tieň", 2, 110, 0);
            being(p, "Korvin", 3, 100, 0);
        });
        r.command("gamemode spectator @a");
        r.waitTicks(10);
        r.server(srv -> {
            for (int i = 0; i < 12; i++) put(servant(srv, i), -4.2 + i % 6 * 1.85, i < 6 ? 0 : 1, i < 6 ? 13 : 16, 180);
            for (int i = 12; i < 16; i++) put(servant(srv, i), 30 + i * 2, 0, 13, 180);
        });
        if (!only) people(r);
        powers(r);
    }

    private static void people(ReviewCapture r) {
        camera(r, at(0.5, 0.6, 7.4) + " 0 4", 60);
        r.waitTicks(80);
        r.shot("agenti/vsetci", "Dvanásť totožností", "world", null, null);
        for (int i = 0; i < 12; i++) {
            int n = i;
            r.server(srv -> {
                for (int k = 0; k < 12; k++) put(servant(srv, k), k == n ? 0.5 : -30, 0, k == n ? 11 : 13, k == n ? 160 : 180);
            });
            camera(r, at(0.5, -0.45, 7.6) + " 0 6", 45);
            String key = Reign.Power.of(i).key();
            r.shot("agenti/" + key, key, "world", null, null);
        }
        r.server(srv -> {
            for (int k = 0; k < 12; k++) put(servant(srv, k), -30, 0, 13, 180);
            for (int i = 12; i < 16; i++) put(servant(srv, i), new double[] {-1.2, 2.9, -3.2, 0.9}[i - 12], i == 15 ? 0.6 : 0, i == 13 ? 13 : 11.5, i == 14 ? 150 : 175);
        });
        camera(r, at(0.5, 0.2, 6.2) + " 0 6", 60);
        r.shot("bytosti/vsetky", "Stvorené bytosti: človek, strážca, pes a havran", "world", null, null);

        // Okno: človek so silnými pocitmi, ponuka, služobníci, stvorenie.
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            for (int i = 0; i < 9; i++) {
                var who = person(p, 60 + i, 13);
                Minds.impose(srv, who, new Emotion[] {Emotion.ANGER, Emotion.FEAR, Emotion.ENVY, Emotion.CONTENT}[i % 4], 90 - i * 6, "", "", 5);
            }
            EliteService.member(p).cane.clear();
            EliteService.order(srv).store(p.getUUID(), Order.piece(Order.MOTH, 1));
            EliteService.order(srv).store(p.getUUID(), Order.piece(Order.BUTTERFLY, 1));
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
        r.shot("gui/ludia", "Ľudia: nájdi kohokoľvek na svete", "gui", null, null);
        r.client("ponuka", mc -> {
            ((ReignScreen) mc.screen).selectTab(1);
            ((ReignScreen) mc.screen).choose(5, "20");
        });
        r.waitTicks(10);
        r.shot("gui/ponuka", "Ponuka moci: vidíš, či prijme a prečo", "gui", null, null);
        r.client("služobníci", mc -> ((ReignScreen) mc.screen).selectTab(2));
        r.waitTicks(10);
        r.shot("gui/sluzobnici", "Služobníci a rozkazy", "gui", null, null);
        r.client("bytosť", mc -> ((ReignScreen) mc.screen).ask(ReignMenu.Action.SELECT, 14, ""));
        r.waitTicks(20);
        r.shot("gui/bytost", "Stvorená bytosť", "gui", null, null);
        r.client("stvorenie", mc -> {
            ((ReignScreen) mc.screen).selectTab(3);
            ((ReignScreen) mc.screen).draft("Ada", 0, true, 1, 0b100101);
        });
        r.waitTicks(10);
        r.shot("gui/stvorenie", "Stvorenie bytosti", "gui", null, null);
        r.client("strážca", mc -> ((ReignScreen) mc.screen).draft("Bralo", 1, false, 0, 0b100000));
        r.waitTicks(10);
        r.shot("gui/stvorenie_strazca", "Stvorenie strážcu", "gui", null, null);
        r.client("zavrieť", mc -> mc.player.closeContainer());

    }

    private static void powers(ReviewCapture r) {
        r.command("difficulty normal", "time set 12600", "fill " + at(-20, -1, -40) + " " + at(20, -1, -6) + " minecraft:grass_block", "gamerule mob_griefing false");
        for (int i : new int[] {10, 9, 7, 4, 8, 3}) {
            Reign.Power p = Reign.Power.of(i);
            r.command("kill @e[type=minecraft:husk]", "weather clear", "summon minecraft:husk " + at(2.2, 0, -22) + " {NoAI:1b,Rotation:[90f,0f],PersistenceRequired:1b,attributes:[{id:\"minecraft:max_health\",base:200}],Health:200f}",
                    "summon minecraft:husk " + at(4.6, 0, -18.5) + " {NoAI:1b,Rotation:[110f,0f],PersistenceRequired:1b}", "summon minecraft:husk " + at(5.2, 0, -21.5) + " {NoAI:1b,Rotation:[70f,0f],PersistenceRequired:1b}");
            camera(r, at(0.5, 0.6, -27) + " 0 8", 60);
            r.server(srv -> {
                for (int k = 0; k < 12; k++) put(servant(srv, k), k == i ? -2 : -40, 0, k == i ? -21.5 : 13, k == i ? 270 : 180);
            });
            r.waitTicks(12);
            r.server(srv -> {
                Reign.Servant s = servant(srv, i);
                java.util.Arrays.fill(s.rest, 0);
                ServerPlayer pl = ReviewCapture.player(srv);
                var foes = pl.level().getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Husk.class, pl.getBoundingBox().inflate(40), e -> e.getMaxHealth() > 100);
                if (foes.isEmpty() || !Arcana.trial(srv, s, foes.getFirst())) throw new IllegalStateException(p + " nič neurobil");
            });
            r.waitTicks(p == Reign.Power.BURKAR ? 3 : 14);
            r.shot("moci/" + p.key(), p.key(), "world", null, null);
            r.waitTicks(p == Reign.Power.FATAMORGANA ? 60 : 10);
        }
        r.command("kill @e[type=minecraft:husk]", "weather clear", "gamemode creative @a", "tp @a " + at(0.5, 0, -20) + " 180 4");
        r.server(srv -> put(servant(srv, 5), 2.5, 0, -20, 180));
        r.waitTicks(20);
        r.server(srv -> {
            Reign.Refusal no = Possession.drive(ReviewCapture.player(srv), servant(srv, 5));
            if (no != Reign.Refusal.NONE) throw new IllegalStateException("telo: " + no);
        });
        r.waitTicks(20);
        r.client("spredu", mc -> {
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            mc.options.fov().set(60);
        });
        r.waitTicks(15);
        r.shot("telo/agent", "V tele agenta; vlastné telo stojí vedľa", "world", null, null);
        r.server(srv -> Possession.back(srv));
        r.waitTicks(20);
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            Reign.Refusal no = Possession.project(p, p.level(), p.position().add(2.4, 0, 0), 2);
            if (no != Reign.Refusal.NONE) throw new IllegalStateException("projekcia: " + no);
        });
        r.waitTicks(30);
        r.shot("telo/projekcia", "Astrálna projekcia; telo ostalo stáť", "world", null, null);
        r.server(srv -> {
            Possession.back(srv);
            for (Reign.Servant s : List.copyOf(ReignService.reign(srv).servants)) ReignService.end(srv, s, Map.of());
        });
        r.command("give @a realms_elite:ultrakuma", "give @a realms_elite:amok");
        r.client("vlastné oči", mc -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.fov().set(70);
            mc.options.hideGui = false;
            for (int i = 0; i < 9; i++) if (mc.player.getInventory().getItem(i).is(sk.realms.elite.reign.ReignContent.ULTRAKUMA.get())) mc.player.getInventory().setSelectedSlot(i);
        });
        r.waitTicks(20);
        r.shot("predmety/ultrakuma", "Ultrakuma v ruke", "world", null, null);
        r.client("amok", mc -> {
            for (int i = 0; i < 9; i++) if (mc.player.getInventory().getItem(i).is(sk.realms.elite.reign.ReignContent.AMOK.get())) mc.player.getInventory().setSelectedSlot(i);
        });
        r.waitTicks(20);
        r.shot("predmety/amok", "Amok v ruke", "world", null, null);
    }
}
