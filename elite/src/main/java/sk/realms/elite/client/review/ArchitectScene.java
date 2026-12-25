package sk.realms.elite.client.review;

import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import sk.realms.economy.content.BuildingContent;
import sk.realms.economy.content.VenueVisitor;
import sk.realms.economy.mind.Townsfolk;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.architect.Architect.Power;
import sk.realms.elite.architect.ArchitectReview;
import sk.realms.elite.architect.ArchitectService;
import sk.realms.elite.architect.Dream;
import sk.realms.elite.architect.client.ArchitectClient;
import sk.realms.elite.architect.client.ArchitectScreen;
import sk.realms.elite.trial.Trial;
import sk.realms.elite.world.EliteService;

/** Snímky Architekta mysle (REVIEW_SCENE=architekt): mentálny zrak, vstup do hlavy, príkaz, úder, uspatie, štít, sen, koleso a okno. */
final class ArchitectScene {
    private static final int[] FACES = {3, 4, 5, 8, 11};

    private ArchitectScene() {
    }

    private static String at(double x, double y, double z) { return ReviewCapture.at(x, y, z); }

    private static void camera(ReviewCapture r, CameraType type, int fov, boolean gui) {
        r.client("kamera", mc -> {
            mc.options.setCameraType(type);
            mc.options.fov().set(fov);
            mc.options.hideGui = !gui;
        });
    }

    private static void use(ReviewCapture r, Power p, boolean sneaking) { r.server(srv -> RealmsElite.LOGGER.info("[review] moc {} -> {}", p, ArchitectReview.use(ReviewCapture.player(srv), p, sneaking))); }

    private static void free(ReviewCapture r) { r.server(srv -> ArchitectReview.free(ReviewCapture.player(srv))); }

    private static void person(ReviewCapture r, int face, double x, double z, float yaw) {
        r.server(srv -> {
            VenueVisitor v = new VenueVisitor(BuildingContent.VISITOR.get(), ReviewCapture.player(srv).level());
            v.person = new Townsfolk().all(srv).stream().skip(face).findFirst().orElseThrow().id();
            Vec3 p = ReviewCapture.spot(x, 0, z);
            v.snapTo(p.x, p.y, p.z, yaw, 0);
            v.setYHeadRot(yaw);
            v.setYBodyRot(yaw);
            v.setNoAi(true);
            v.setPersistenceRequired();
            v.level().addFreshEntity(v);
        });
    }

    private static List<VenueVisitor> people(MinecraftServer srv) {
        ServerPlayer sp = ReviewCapture.player(srv);
        return sp.level().getEntitiesOfClass(VenueVisitor.class, sp.getBoundingBox().inflate(30)).stream().sorted(java.util.Comparator.comparingDouble(VenueVisitor::getX)).toList();
    }

    static void script(ReviewCapture r) {
        r.command("difficulty normal", "gamemode creative @a", "clear @a", "tp @a " + at(0.5, 0, 0.5) + " 0 6", "time set 6000", "weather clear");
        r.waitTicks(40);
        r.command("fill " + at(-20, -1, -16) + " " + at(20, -1, 26) + " minecraft:grass_block", "fill " + at(-20, 0, -16) + " " + at(20, 12, 26) + " minecraft:air", "kill @e[type=!player]");
        r.server(srv -> {
            ServerPlayer sp = ReviewCapture.player(srv);
            EliteService.appoint(sp);
            Trial.play(sp, Trial.MIND_ARCHITECT);
            RealmsElite.LOGGER.info("[review] Architekt -> {}", ArchitectService.appoint(sp));
            sp.getInventory().clearContent();
        });
        r.waitTicks(70);
        double[][] spots = {{-4.5, 6.5}, {-2, 5}, {0.5, 6}, {3, 5}, {5.5, 6.5}};
        for (int i = 0; i < spots.length; i++) person(r, FACES[i], spots[i][0], spots[i][1], 180 - (float) (spots[i][0] - 0.5) * -7);
        r.waitTicks(10);
        r.server(srv -> ArchitectReview.lives(ReviewCapture.player(srv), people(srv)));

        // Mentálny zrak: očami Architekta aj zozadu.
        use(r, Power.HEAD, true);
        camera(r, CameraType.FIRST_PERSON, 70, true);
        r.command("tp @a " + at(0.5, 0, 0) + " 0 2");
        r.waitTicks(40);
        r.shot("architekt/zrak", "Mentálny zrak očami Architekta", "world", null, null);
        camera(r, CameraType.THIRD_PERSON_BACK, 85, false);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 0 14");
        r.waitTicks(20);
        r.shot("architekt/zrak_vlakna", "Vlákna k mysliam", "world", null, null);
        use(r, Power.HEAD, true);

        // Vstup do hlavy: znak nad človekom, okno sa hneď zatvorí.
        camera(r, CameraType.FIRST_PERSON, 50, false);
        r.command("tp @a " + at(0.5, 0, 1.5) + " 0 -2");
        r.waitTicks(20);
        use(r, Power.HEAD, false);
        r.waitTicks(6);
        r.client("zavrieť", mc -> mc.player.closeContainer());
        r.waitTicks(22);
        r.shot("architekt/vstup", "Vstup do hlavy", "world", null, null);
        r.waitTicks(40);

        camera(r, CameraType.FIRST_PERSON, 65, false);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 0 2");
        r.waitTicks(10);
        use(r, Power.ORDER, false);
        r.waitTicks(30);
        r.shot("architekt/prikaz", "Príkaz: traja poslúchajú", "world", null, null);
        free(r);
        r.waitTicks(30);
        use(r, Power.SLEEP, false);
        r.waitTicks(50);
        r.shot("architekt/uspatie", "Uspatie", "world", null, null);
        free(r);
        r.waitTicks(30);
        use(r, Power.DREAM, false);
        r.waitTicks(30);
        r.shot("architekt/sen", "Sen sa vkladá do hlavy", "world", null, null);
        r.waitTicks(60);

        r.command("kill @e[type=!player]");
        r.waitTicks(10);
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3 + 0.4;
            r.command("summon minecraft:" + (i % 2 == 0 ? "pillager" : "vindicator") + " " + at(0.5 + Math.cos(a) * 5, 0, 1.5 + Math.sin(a) * 5) + " {Rotation:[" + (float) Math.toDegrees(a + Math.PI / 2) + "f,0f],PersistenceRequired:1b}");
        }
        camera(r, CameraType.THIRD_PERSON_BACK, 85, false);
        r.command("tp @a " + at(0.5, 0, 1.5) + " 0 26");
        r.waitTicks(10);
        use(r, Power.STRIKE, false);
        r.waitTicks(9);
        r.shot("architekt/uder", "Psychický úder", "world", null, null);
        r.waitTicks(20);
        r.shot("architekt/omracenie", "Po údere", "world", null, null);
        r.command("kill @e[type=!player]");
        r.waitTicks(20);

        for (int i = 0; i < 3; i++) person(r, FACES[i], -2 + i * 2.5, 6, 180);
        r.waitTicks(5);
        use(r, Power.SHIELD, false);
        r.waitTicks(50);
        camera(r, CameraType.FIRST_PERSON, 75, false);
        r.command("tp @a " + at(0.5, 0, 0) + " 0 -8");
        r.waitTicks(25);
        r.shot("architekt/stit_vnutri", "Štít zvnútra, jantárové oko nad ovplyvneným", "world", null, null);
        camera(r, CameraType.THIRD_PERSON_FRONT, 100, false);
        r.command("tp @a " + at(0.5, 0, 0) + " 28 6");
        r.waitTicks(20);
        r.shot("architekt/stit", "Mentálny štít", "world", null, null);
        use(r, Power.SHIELD, true);

        // Koleso a okno.
        camera(r, CameraType.FIRST_PERSON, 70, true);
        r.command("tp @a " + at(0.5, 0, 1.5) + " 0 2");
        r.waitTicks(20);
        r.shot("gui/architekt_hud", "Myseľ pri mieridle a vybraná moc", "gui", null, null);
        r.client("drž kláves", mc -> {
            KeyMapping.click(ArchitectClient.KEY.getKey());
            KeyMapping.set(ArchitectClient.KEY.getKey(), true);
        });
        r.waitTicks(20);
        r.shot("gui/architekt_koleso", "Koleso mocí", "gui", null, null);
        r.client("pusť", mc -> {
            KeyMapping.set(ArchitectClient.KEY.getKey(), false);
            mc.setScreen(null);
        });
        r.waitTicks(5);
        r.server(srv -> ArchitectReview.draft(ReviewCapture.player(srv), new Dream(4, 6, 0, 0)));
        r.until("okno", mc -> mc.screen instanceof ArchitectScreen s && s.getMenu().view() != null);
        String[] tabs = {"hlava", "spomienky", "sny", "moci", "ovladanie"};
        for (int tab = 0; tab < tabs.length; tab++) {
            int t = tab;
            r.client("záložka", mc -> ((ArchitectScreen) mc.screen).selectTab(t));
            r.waitTicks(8);
            r.shot("gui/architekt_" + tabs[tab], "Okno Architekta", "gui", null, null);
        }
        r.server(srv -> ArchitectReview.draft(ReviewCapture.player(srv), new Dream(12, 11, 9, 5)));
        r.waitTicks(15);
        r.shot("gui/architekt_mora", "Skladanie nočnej mory", "gui", null, null);
        r.client("zavrieť", mc -> mc.player.closeContainer());
    }
}
