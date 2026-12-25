package sk.realms.elite.client.review;

import java.util.List;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import sk.realms.economy.content.BuildingContent;
import sk.realms.economy.content.VenueVisitor;
import sk.realms.economy.mind.Townsfolk;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.judge.Judge.Power;
import sk.realms.elite.judge.JudgeReview;
import sk.realms.elite.judge.JudgeService;
import sk.realms.elite.judge.client.JudgeClient;
import sk.realms.elite.judge.client.JudgeScreen;
import sk.realms.elite.trial.Trial;
import sk.realms.elite.world.EliteService;

/** Snímky Sudcu (REVIEW_SCENE=sudca): prísaha medzi ľuďmi, znak, ochrana, záväzok, súboj, tribunál, koleso a okno. */
final class JudgeScene {
    private JudgeScene() {
    }

    private static String at(double x, double y, double z) { return ReviewCapture.at(x, y, z); }

    private static void camera(ReviewCapture r, CameraType type, int fov, boolean gui) {
        r.client("kamera", mc -> {
            mc.options.setCameraType(type);
            mc.options.fov().set(fov);
            mc.options.hideGui = !gui;
        });
    }

    private static void use(ReviewCapture r, Power p, boolean sneaking) { r.server(srv -> RealmsElite.LOGGER.info("[review] moc {} -> {}", p, JudgeReview.use(ReviewCapture.player(srv), p, sneaking))); }

    /** Mešťan z Economy: skutočný človek s menom a mysľou, stojí na mieste. */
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

    private static void empty(ReviewCapture r) { r.command("kill @e[type=!player]"); }

    static void script(ReviewCapture r) {
        r.command("difficulty normal", "gamemode creative @a", "clear @a", "tp @a " + at(0.5, 0, 0.5) + " 0 6", "time set 6000", "weather clear");
        r.waitTicks(40);
        r.command("fill " + at(-20, -1, -16) + " " + at(20, -1, 26) + " minecraft:grass_block", "fill " + at(-20, 0, -16) + " " + at(20, 12, 26) + " minecraft:air");
        empty(r);
        r.server(srv -> {
            ServerPlayer sp = ReviewCapture.player(srv);
            EliteService.appoint(sp);
            Trial.play(sp, Trial.JUDGE);
            RealmsElite.LOGGER.info("[review] Sudca -> {}", JudgeService.appoint(sp));
            sp.getInventory().clearContent();
        });
        r.waitTicks(70);
        camera(r, CameraType.THIRD_PERSON_FRONT, 55, false);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 20 4");
        r.waitTicks(20);
        r.shot("sudca/podoba", "Sudca", "world", null, null);

        // Prísaha dvoch ľudí: reťaz, zvitok a pečať.
        person(r, 3, -1.4, 4.2, -90);
        person(r, 4, 2.4, 4.2, 90);
        r.command("tp @a " + at(0.5, 0, 0) + " 0 8");
        camera(r, CameraType.FIRST_PERSON, 65, false);
        r.waitTicks(20);
        r.server(srv -> JudgeReview.oaths(ReviewCapture.player(srv), people(srv).get(0), people(srv).get(1)));
        r.waitTicks(10);
        r.shot("sudca/prisaha_retaz", "Reťaz vybieha z oboch strán", "world", null, null);
        r.waitTicks(36);
        r.shot("sudca/prisaha", "Prísaha je zapečatená", "world", null, null);
        r.waitTicks(60);
        r.server(srv -> JudgeReview.breach(ReviewCapture.player(srv), people(srv).get(0)));
        r.waitTicks(14);
        r.shot("sudca/porusenie", "Prísaha sa zlomila", "world", null, null);
        r.waitTicks(90);
        r.server(srv -> JudgeReview.ward(ReviewCapture.player(srv), people(srv).get(1)));
        r.waitTicks(130);
        r.shot("sudca/znak_ochrana", "Vľavo znak porušenia, vpravo zverenec", "world", null, null);
        empty(r);

        camera(r, CameraType.THIRD_PERSON_BACK, 75, false);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 30 26");
        r.waitTicks(15);
        use(r, Power.VOW, false);
        r.waitTicks(45);
        r.shot("sudca/zavazok", "Vlastný záväzok", "world", null, null);
        use(r, Power.VOW, true);
        r.waitTicks(20);

        r.command("summon minecraft:wither_skeleton " + at(0.5, 0, 6.5) + " {NoAI:1b,Rotation:[180f,0f],equipment:{mainhand:{id:\"minecraft:stone_sword\"}}}", "tp @a " + at(0.5, 0, 0.5) + " 0 2");
        r.waitTicks(15);
        camera(r, CameraType.FIRST_PERSON, 75, true);
        use(r, Power.DUEL, false);
        r.waitTicks(40);
        r.shot("sudca/suboj_oci", "Súboj očami Sudcu", "world", null, null);
        camera(r, CameraType.THIRD_PERSON_BACK, 85, false);
        r.command("tp @a " + at(0.5, 0, -2.5) + " 0 32");
        r.waitTicks(20);
        r.shot("sudca/suboj", "Súboj s príšerou", "world", null, null);
        empty(r);
        r.waitTicks(20);

        r.command("tp @a " + at(0.5, 0, 0.5) + " 0 12");
        r.waitTicks(10);
        use(r, Power.TRIBUNAL, false);
        r.waitTicks(60);
        camera(r, CameraType.FIRST_PERSON, 80, true);
        r.command("tp @a " + at(0.5, 0, -6) + " 0 -6");
        r.waitTicks(20);
        r.shot("sudca/tribunal_vnutri", "Tribunál zvnútra a jeho pravidlá", "world", null, null);
        camera(r, CameraType.FIRST_PERSON, 80, false);
        r.command("gamemode spectator @a", "tp @a " + at(0.5, 9, -16) + " 0 24");
        r.waitTicks(25);
        r.shot("sudca/tribunal", "Tribunál", "world", null, null);
        r.command("tp @a " + at(4.6, 0.4, 7) + " -32 0");
        r.waitTicks(20);
        r.shot("sudca/doska", "Doska zákona zblízka", "world", null, null);
        r.command("gamemode creative @a", "tp @a " + at(0.5, 0, 0.5) + " 0 6");
        use(r, Power.TRIBUNAL, true);
        r.waitTicks(20);

        // Koleso a okno.
        camera(r, CameraType.FIRST_PERSON, 70, true);
        r.waitTicks(10);
        r.client("drž kláves", mc -> {
            KeyMapping.click(JudgeClient.KEY.getKey());
            KeyMapping.set(JudgeClient.KEY.getKey(), true);
        });
        r.waitTicks(20);
        r.shot("gui/sudca_koleso", "Koleso mocí", "gui", null, null);
        r.client("pusť", mc -> {
            KeyMapping.set(JudgeClient.KEY.getKey(), false);
            mc.setScreen(null);
        });
        person(r, 5, -1, 3.5, 180);
        person(r, 8, 2, 3.5, 180);
        r.waitTicks(5);
        r.server(srv -> JudgeReview.window(ReviewCapture.player(srv), people(srv).get(0), people(srv).get(1)));
        r.until("okno", mc -> mc.screen instanceof JudgeScreen s && s.getMenu().view() != null);
        String[] tabs = {"prisahy", "nova", "moci", "tribunal", "ovladanie"};
        for (int tab = 0; tab < tabs.length; tab++) {
            int t = tab;
            r.client("záložka", mc -> ((JudgeScreen) mc.screen).selectTab(t));
            r.waitTicks(8);
            r.shot("gui/sudca_" + tabs[tab], "Okno Sudcu", "gui", null, null);
        }
        r.server(srv -> JudgeReview.offer(ReviewCapture.player(srv), people(srv).get(0)));
        r.waitTicks(10);
        r.client("záložka", mc -> ((JudgeScreen) mc.screen).selectTab(0));
        r.waitTicks(8);
        r.shot("gui/sudca_ponuka", "Ponuka prísahy, ako ju vidí hráč", "gui", null, null);
        r.client("zavrieť", mc -> mc.player.closeContainer());
    }
}
