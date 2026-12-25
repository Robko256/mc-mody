package sk.realms.elite.client.review;

import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.phantom.Guile;
import sk.realms.elite.phantom.Phantom;
import sk.realms.elite.phantom.Phantom.Power;
import sk.realms.elite.phantom.PhantomMenu;
import sk.realms.elite.phantom.PhantomService;
import sk.realms.elite.phantom.client.PhantomClient;
import sk.realms.elite.phantom.client.PhantomScreen;
import sk.realms.elite.trial.Trial;
import sk.realms.elite.world.EliteService;

/** Snímky Prízraka (REVIEW_SCENE=prizrak): podoba, ukradnutá tvár, dvojníci, stena, armáda, smrť, koleso a okno. */
final class PhantomScene {
    private PhantomScene() {
    }

    private static String at(double x, double y, double z) { return ReviewCapture.at(x, y, z); }

    private static void camera(ReviewCapture r, CameraType type, int fov, boolean gui) {
        r.client("kamera", mc -> {
            mc.options.setCameraType(type);
            mc.options.fov().set(fov);
            mc.options.hideGui = !gui;
        });
    }

    private static void use(ReviewCapture r, Power p, boolean sneaking) {
        r.server(srv -> {
            ServerPlayer sp = ReviewCapture.player(srv);
            Guile.select(sp, p.ordinal());
            RealmsElite.LOGGER.info("[review] klam {} -> {}", p, Guile.use(sp, sneaking));
        });
    }

    private static void empty(ReviewCapture r) {
        r.server(srv -> {
            for (var e : java.util.stream.StreamSupport.stream(ReviewCapture.player(srv).level().getAllEntities().spliterator(), false).toList())
                if (!(e instanceof net.minecraft.world.entity.player.Player)) e.discard();
        });
    }

    /** Kamenný múr s priechodom širokým päť blokov. */
    private static void wall(ReviewCapture r, boolean up) {
        r.server(srv -> {
            for (int x = -10; x <= 10; x++) for (int y = 0; y < 5; y++) if (Math.abs(x) > 2 || y == 4)
                ReviewCapture.player(srv).level().setBlockAndUpdate(net.minecraft.core.BlockPos.containing(ReviewCapture.spot(x + 0.5, y, 5.5)), (up ? net.minecraft.world.level.block.Blocks.STONE_BRICKS : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState());
        });
    }

    private static void stranger(ReviewCapture r, boolean on) { r.client("pohľad cudzieho", mc -> PhantomClient.stranger = on); }

    static void script(ReviewCapture r) {
        r.command("difficulty normal", "gamemode creative @a", "clear @a", "tp @a " + at(0.5, 0, 0.5) + " 0 6", "time set 6000", "weather clear");
        r.waitTicks(40);
        r.command("fill " + at(-20, -1, -16) + " " + at(20, -1, 26) + " minecraft:grass_block", "fill " + at(-20, 0, -16) + " " + at(20, 12, 26) + " minecraft:air", "kill @e[type=!player]");
        r.server(srv -> {
            ServerPlayer sp = ReviewCapture.player(srv);
            EliteService.appoint(sp);
            Trial.play(sp, Trial.PHANTOM);
            RealmsElite.LOGGER.info("[review] Prízrak -> {}", PhantomService.appoint(sp));
            sp.getInventory().clearContent();
        });
        r.waitTicks(70);
        camera(r, CameraType.THIRD_PERSON_FRONT, 55, false);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 20 4");
        r.waitTicks(20);
        r.shot("prizrak/podoba", "Prízrak", "world", null, null);
        camera(r, CameraType.THIRD_PERSON_BACK, 55, false);
        r.waitTicks(10);
        r.shot("prizrak/podoba_zad", "Prízrak zozadu", "world", null, null);

        // Tvár: dedinčan stojí vedľa, Prízrak si ju vezme.
        r.command("summon minecraft:villager " + at(0.5, 0, 3.5) + " {NoAI:1b,Rotation:[180f,0f],CustomName:\"Tibor\",VillagerData:{profession:\"minecraft:weaponsmith\",level:2,type:\"minecraft:plains\"}}", "tp @a " + at(0.5, 0, 0.5) + " 0 2");
        camera(r, CameraType.FIRST_PERSON, 70, true);
        r.waitTicks(20);
        use(r, Power.STEAL, false);
        r.waitTicks(8);
        r.shot("prizrak/kradez", "Ukradnutie tváre", "world", null, null);
        r.waitTicks(40);
        r.shot("prizrak/ruka", "Ruka v cudzej tvári a vybraný klam", "world", null, null);
        camera(r, CameraType.THIRD_PERSON_FRONT, 55, false);
        r.command("tp @e[type=minecraft:villager] " + at(1.9, 0, 0.9) + " 0 0", "tp @a " + at(0.5, 0, 0.5) + " 0 4");
        r.waitTicks(15);
        r.shot("prizrak/tvar", "Vľavo pravý, vpravo Prízrak s jeho tvárou", "world", null, null);
        r.command("kill @e[type=minecraft:villager]");
        use(r, Power.FACE, false);
        r.waitTicks(5);
        r.shot("prizrak/zlozenie", "Zloženie tváre", "world", null, null);
        r.waitTicks(80);

        // Klamy v boji.
        camera(r, CameraType.THIRD_PERSON_BACK, 70, false);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 0 18");
        r.command("summon minecraft:husk " + at(-2, 0, 9) + " {NoAI:1b,Rotation:[180f,0f]}", "summon minecraft:pillager " + at(2.6, 0, 9.5) + " {NoAI:1b,Rotation:[180f,0f]}");
        use(r, Power.DECOYS, false);
        r.waitTicks(18);
        r.shot("prizrak/dvojnici", "Dvojníci sa rozbehnú", "world", null, null);
        r.waitTicks(20);
        empty(r);
        r.waitTicks(10);
        camera(r, CameraType.THIRD_PERSON_FRONT, 70, false);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 0 10");
        use(r, Power.DECOYS, true);
        r.waitTicks(30);
        r.shot("prizrak/dvojnici_stoja", "Dvojníci stoja (zakrádanie)", "world", null, null);
        empty(r);
        r.waitTicks(20);

        camera(r, CameraType.FIRST_PERSON, 70, false);
        wall(r, true);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 0 2");
        r.waitTicks(15);
        r.shot("prizrak/stena_pred", "Priechod v múre", "world", null, null);
        r.command("tp @a " + at(0.5, 0, 0.9) + " 0 2");
        stranger(r, true);
        use(r, Power.WALL, false);
        r.waitTicks(80);
        r.command("tp @a " + at(0.5, 0, -4) + " 0 2");
        r.waitTicks(15);
        r.shot("prizrak/stena_cudzi", "Falošná stena, ako ju vidí cudzí", "world", null, null);
        stranger(r, false);
        r.waitTicks(10);
        r.shot("prizrak/stena_ja", "Falošná stena, ako ju vidí Prízrak", "world", null, null);
        use(r, Power.WALL, true);
        r.waitTicks(10);
        wall(r, false);
        r.command("tp @a " + at(0.5, 0, -8) + " 0 10");
        camera(r, CameraType.THIRD_PERSON_BACK, 80, false);
        r.waitTicks(10);
        use(r, Power.ARMY, false);
        r.waitTicks(50);
        r.shot("prizrak/armada_nastup", "Armáda vychádza z hmly", "world", null, null);
        r.waitTicks(70);
        r.command("tp @a " + at(0.5, 0, 9) + " 180 4");
        camera(r, CameraType.FIRST_PERSON, 70, false);
        r.waitTicks(15);
        r.shot("prizrak/armada", "Falošná armáda spredu", "world", null, null);
        use(r, Power.ARMY, true);
        r.waitTicks(40);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 0 16");
        camera(r, CameraType.THIRD_PERSON_BACK, 70, false);
        r.waitTicks(10);
        use(r, Power.DEATH, false);
        r.waitTicks(14);
        r.shot("prizrak/smrt", "Predstieraná smrť", "world", null, null);
        r.waitTicks(220);

        // Koleso, výber na obrazovke a okno.
        empty(r);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 0 6");
        camera(r, CameraType.FIRST_PERSON, 70, true);
        r.waitTicks(10);
        r.client("drž kláves", mc -> {
            KeyMapping.click(PhantomClient.KEY.getKey());
            KeyMapping.set(PhantomClient.KEY.getKey(), true);
        });
        r.waitTicks(20);
        r.shot("gui/prizrak_koleso", "Koleso klamov", "gui", null, null);
        r.client("pusť", mc -> {
            KeyMapping.set(PhantomClient.KEY.getKey(), false);
            mc.setScreen(null);
        });
        r.server(srv -> {
            Phantom ph = PhantomService.phantom(srv);
            ph.create("Ema Lipová", Phantom.another(41, true), 1, "trader");
            ph.create("Starý Ondrej", Phantom.another(12, false), 2, "scholar");
            ph.create("Stráž od brány", Phantom.another(77, false), 1, "guard");
            PhantomMenu.open(ReviewCapture.player(srv));
        });
        r.until("okno", mc -> mc.screen instanceof PhantomScreen s && s.getMenu().view() != null);
        String[] tabs = {"tvare", "klamy", "ovladanie"};
        for (int tab = 0; tab < 3; tab++) {
            int t = tab;
            r.client("záložka", mc -> ((PhantomScreen) mc.screen).selectTab(t));
            r.waitTicks(8);
            r.shot("gui/prizrak_" + tabs[tab], "Okno Prízraka", "gui", null, null);
        }
        r.client("zavrieť", mc -> mc.player.closeContainer());
    }
}
