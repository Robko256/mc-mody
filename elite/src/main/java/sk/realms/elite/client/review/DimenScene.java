package sk.realms.elite.client.review;

import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import sk.realms.elite.dimen.Dimen;
import sk.realms.elite.dimen.Dimen.Power;
import sk.realms.elite.dimen.DimenMenu;
import sk.realms.elite.dimen.DimenService;
import sk.realms.elite.dimen.Gates;
import sk.realms.elite.dimen.Powers;
import sk.realms.elite.dimen.client.DimenClient;
import sk.realms.elite.dimen.client.DimenScreen;
import sk.realms.elite.trial.Trial;
import sk.realms.elite.world.EliteService;

/** Snímky Dimenzionistu (REVIEW_SCENE=dimenzionista): brány, Astroláb, kotva, všetky moci, koleso a okno. */
final class DimenScene {
    private DimenScene() {
    }

    private static String at(double x, double y, double z) { return ReviewCapture.at(x, y, z); }

    private static void eyes(ReviewCapture r, int fov, boolean gui) {
        r.client("z vlastných očí", mc -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.fov().set(fov);
            mc.options.hideGui = !gui;
        });
    }

    private static void behind(ReviewCapture r, boolean front) {
        r.client("zvonka", mc -> {
            mc.options.setCameraType(front ? CameraType.THIRD_PERSON_FRONT : CameraType.THIRD_PERSON_BACK);
            mc.options.fov().set(70);
            mc.options.hideGui = true;
        });
    }

    private static void use(ReviewCapture r, Power p, boolean sneaking) {
        r.server(srv -> {
            Powers.select(ReviewCapture.player(srv), p.ordinal());
            var no = Powers.use(ReviewCapture.player(srv), sneaking);
            sk.realms.elite.RealmsElite.LOGGER.info("[review] moc {} -> {}", p, no);
        });
    }

    private static void empty(ReviewCapture r) {
        r.server(srv -> {
            for (var e : java.util.List.copyOf((java.util.Collection<? extends net.minecraft.world.entity.Entity>) java.util.stream.StreamSupport.stream(ReviewCapture.player(srv).level().getAllEntities().spliterator(), false).toList()))
                if (!(e instanceof net.minecraft.world.entity.player.Player)) e.discard();
        });
    }

    private static void foes(ReviewCapture r, double z) {
        empty(r);
        r.command("summon minecraft:husk " + at(-1.2, 0, z) + " {NoAI:1b}", "summon minecraft:pillager " + at(0.5, 0, z + 0.8) + " {NoAI:1b}", "summon minecraft:husk " + at(2.3, 0, z + 0.2) + " {NoAI:1b}");
        r.waitTicks(12);
    }

    static void script(ReviewCapture r) {
        r.command("difficulty normal", "gamemode creative @a", "clear @a", "tp @a " + at(0.5, 0, 0.5) + " 0 6", "time set 6000", "weather clear");
        r.waitTicks(40);
        r.command("fill " + at(-20, -1, -16) + " " + at(20, -1, 26) + " minecraft:grass_block", "fill " + at(-20, 0, -16) + " " + at(20, 12, 26) + " minecraft:air", "kill @e[type=!player]");
        r.server(srv -> {
            var sp = ReviewCapture.player(srv);
            EliteService.appoint(sp);
            Trial.play(sp, Trial.DIMENSIONIST);
            DimenService.appoint(sp);
        });
        eyes(r, 70, true);
        r.waitTicks(40);
        r.client("vyber Astroláb", mc -> mc.player.getInventory().setSelectedSlot(0));
        r.server(srv -> {
            var sp = ReviewCapture.player(srv);
            sp.getInventory().clearContent();
            DimenService.astrolabe(sp);
        });
        r.waitTicks(20);
        r.shot("dimen/astrolab", "Astroláb v ruke", "world", null, null);
        behind(r, true);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 20 4");
        r.waitTicks(10);
        r.client("bližšie", mc -> mc.options.fov().set(45));
        r.waitTicks(5);
        r.shot("dimen/podoba", "Dimenzionista s Astrolábom", "world", null, null);

        // Brány: šesť svetov vedľa seba. Druhé konce sú len záznamy, telá stoja pred kamerou.
        r.command("clear @a", "tp @a " + at(0.5, 0, 0.5) + " 0 4");
        r.waitTicks(5);
        r.server(srv -> {
            Dimen d = DimenService.dimen(srv);
            d.gates.clear();
            String[] names = {"Hlavné mesto", "Prístav", "Hlboká baňa", "Nether", "Koniec sveta", "Astrál"};
            String[] worlds = {Dimen.OVERWORLD, Dimen.OVERWORLD, Dimen.OVERWORLD, "minecraft:the_nether", "minecraft:the_end", Dimen.OVERWORLD};
            var sp = ReviewCapture.player(srv);
            for (int i = 0; i < 6; i++) {
                Gates.place(sp.level(), net.minecraft.core.BlockPos.containing(ReviewCapture.spot(-10 + i * 4, 0, 9 + Math.abs(i - 2.5) * -0.8)), net.minecraft.core.Direction.NORTH, names[i], new Dimen.End(worlds[i], 400 + i * 210, 66, -90 * i, 0, i));
            }
            d.access(d.gates.get(0).id, Dimen.Access.PUBLIC);
            d.toll(d.gates.get(0).id, 25);
            d.access(d.gates.get(1).id, Dimen.Access.ELITE);
        });
        eyes(r, 70, false);
        r.waitTicks(50);
        r.shot("dimen/brany", "Šesť brán, každá ukazuje svoj cieľ", "world", null, null);
        r.command("tp @a " + at(-9.2, 0, 3.4) + " 4 -6");
        r.waitTicks(25);
        r.shot("dimen/brana", "Brána zblízka, s mýtom", "world", null, null);
        r.command("tp @a " + at(2.4, 0, 4.6) + " 2 -6", "time set 18000");
        r.waitTicks(25);
        r.shot("dimen/brana_noc", "Brána do Netheru v noci", "world", null, null);
        r.server(srv -> DimenMenu.open(ReviewCapture.player(srv)));
        r.until("okno", mc -> mc.screen instanceof DimenScreen s && s.getMenu().view() != null);
        String[] tabs = {"siet", "moci", "ovladanie"};
        for (int tab = 0; tab < 3; tab++) {
            int t = tab;
            r.client("záložka", mc -> ((DimenScreen) mc.screen).selectTab(t));
            r.waitTicks(8);
            r.shot("gui/dimen_" + tabs[tab], "Okno Dimenzionistu", "gui", null, null);
        }
        r.client("zavrieť", mc -> mc.player.closeContainer());
        r.server(srv -> {
            for (Dimen.Gate g : java.util.List.copyOf(DimenService.dimen(srv).gates)) Gates.remove(srv, g.id);
        });
        r.command("time set 6000", "tp @a " + at(0.5, 0, 0.5) + " 0 14", "time set 6000");
        r.server(srv -> ReviewCapture.player(srv).level().setBlockAndUpdate(net.minecraft.core.BlockPos.containing(ReviewCapture.spot(0.5, 0, 3.5)), sk.realms.elite.dimen.DimenContent.ANCHOR.get().defaultBlockState()));
        r.waitTicks(20);
        r.shot("dimen/kotva", "Priestorová kotva", "world", null, null);
        r.server(srv -> ReviewCapture.player(srv).level().removeBlock(net.minecraft.core.BlockPos.containing(ReviewCapture.spot(0.5, 0, 3.5)), false));

        // Moci.
        behind(r, false);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 0 14");
        foes(r, 7);
        use(r, Power.DISTANCE, false);
        r.waitTicks(30);
        r.shot("moci/oddialenie", "Oddialenie", "world", null, null);
        r.waitTicks(100);
        foes(r, 6);
        use(r, Power.CUT, false);
        r.waitTicks(10);
        r.shot("moci/sustredenie", "Sústredenie pred rezom", "world", null, null);
        r.waitTicks(30);
        eyes(r, 70, false);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 0 6");
        foes(r, 6);
        use(r, Power.CUT, false);
        r.waitTicks(24);
        r.shot("moci/rez", "Rez", "world", null, null);
        r.waitTicks(20);
        foes(r, 6);
        use(r, Power.CRUSH, false);
        r.waitTicks(6);
        r.shot("moci/stlacenie", "Stlačenie", "world", null, null);
        r.waitTicks(20);
        behind(r, false);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 0 20");
        foes(r, 3);
        use(r, Power.CRUSH, true);
        r.waitTicks(5);
        r.shot("moci/vybuch", "Výbuch priestoru", "world", null, null);
        r.waitTicks(20);
        eyes(r, 80, false);
        r.command("tp @a " + at(0.5, 0, -2.5) + " 0 0");
        foes(r, 6);
        use(r, Power.CAGE, false);
        r.waitTicks(20);
        r.shot("moci/klietka", "Klietka", "world", null, null);
        r.waitTicks(200);
        empty(r);
        r.command("summon minecraft:iron_golem " + at(0.5, 0, 6) + " {NoAI:0b}");
        r.waitTicks(6);
        use(r, Power.DIRECT, false);
        r.waitTicks(25);
        r.shot("moci/uchopenie", "Uchopený golem", "world", null, null);
        r.waitTicks(100);
        foes(r, 6);
        use(r, Power.DIRECT, true);
        r.waitTicks(12);
        r.shot("moci/pribitie", "Pribitie", "world", null, null);
        r.waitTicks(80);
        empty(r);
        behind(r, false);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 0 14");
        r.waitTicks(5);
        use(r, Power.DIRECT, false);
        r.waitTicks(15);
        r.shot("moci/strely", "Ohýbanie striel", "world", null, null);
        r.waitTicks(100);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 0 6");
        r.waitTicks(5);
        use(r, Power.FOLD, false);
        r.waitTicks(30);
        r.shot("moci/skladanie", "Skladanie priestoru", "world", null, null);
        r.command("tp @a " + at(0.5, 0, 16) + " 180 7");
        behind(r, true);
        r.waitTicks(10);
        foes(r, 7);
        use(r, Power.BLINK, false);
        r.waitTicks(6);
        r.shot("moci/skok", "Skok: výmena miest", "world", null, null);
        r.waitTicks(20);
        eyes(r, 70, true);
        empty(r);
        r.command("tp @a " + at(0.5, 0, 0.5) + " 0 6");
        r.waitTicks(10);
        r.client("drž kláves", mc -> {
            KeyMapping.click(DimenClient.KEY.getKey());
            KeyMapping.set(DimenClient.KEY.getKey(), true);
        });
        r.waitTicks(20);
        r.shot("gui/dimen_koleso", "Koleso mocí", "gui", null, null);
        r.client("pusť", mc -> {
            KeyMapping.set(DimenClient.KEY.getKey(), false);
            mc.setScreen(null);
        });
        r.waitTicks(5);
        r.shot("gui/dimen_hud", "Vybraná moc na obrazovke", "gui", null, null);

    }
}
