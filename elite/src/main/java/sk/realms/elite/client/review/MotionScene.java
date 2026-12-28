package sk.realms.elite.client.review;

import net.minecraft.client.CameraType;
import sk.realms.economy.client.ui.Wheel;
import sk.realms.economy.motion.Gesture;
import sk.realms.economy.motion.Motion;
import sk.realms.elite.beast.Beast;
import sk.realms.elite.beast.Beast.Breed;
import sk.realms.elite.beast.BeastReview;
import sk.realms.elite.beast.Beastlord;
import sk.realms.elite.trial.Trial;
import sk.realms.elite.world.EliteService;

/** Pohyb členov Elity (REVIEW_SCENE=pohyb, alebo pohyb_1 až pohyb_6 pre jednu pozíciu): premena, postoj, chôdza a gestá. Videá zloží tools/review/video.sh. */
final class MotionScene {
    private static final String[] NAMES = {"", "sudca", "dimenzionista", "prizrak", "nekromant", "architekt", "svorka"};
    private static final Gesture[][] SIGNS = {{}, {Gesture.PRISAHA, Gesture.UDER}, {Gesture.ROZMACH, Gesture.TKAJ}, {Gesture.TVAR, Gesture.OTVOR}, {Gesture.POVEL, Gesture.PRITIAHNI}, {Gesture.SPANKY, Gesture.USPI}, {Gesture.PRIVOLAJ, Gesture.UDER}};

    /** Koľko záložiek má okno pozície. */
    private static final int[] TABS = {0, 5, 3, 3, 3, 5, 5};

    private MotionScene() {
    }

    private static void camera(ReviewCapture r, CameraType type, int fov) {
        r.client("kamera", mc -> {
            mc.options.setCameraType(type);
            mc.options.fov().set(fov);
            mc.options.hideGui = true;
        });
    }

    static void script(ReviewCapture r, String scene) {
        r.command("gamemode creative @a", "clear @a", "kill @e[type=!player]", "time set 12200");
        r.server(srv -> EliteService.appoint(ReviewCapture.player(srv)));
        for (int seat = 1; seat < NAMES.length; seat++) if (scene.equals("pohyb") || scene.equals("pohyb_ostatni") && seat < 6 || scene.equals("pohyb_" + seat)) member(r, seat);
    }

    private static void member(ReviewCapture r, int seat) {
        String name = NAMES[seat];
        r.command("tick rate 20", "tp @a " + ReviewCapture.at(0.5, 0, 0.5) + " 24 6");
        r.server(srv -> {
            Trial.play(ReviewCapture.player(srv), 0);
            if (EliteService.member(ReviewCapture.player(srv)).magic) EliteService.change(ReviewCapture.player(srv));
        });
        r.waitTicks(60);
        camera(r, CameraType.THIRD_PERSON_FRONT, 52);
        r.command("clear @a", "tick rate 5");
        r.waitTicks(3);
        r.server(srv -> Trial.play(ReviewCapture.player(srv), seat));
        r.film(name + "_premena", 78);
        r.command("tick rate 20", "clear @a");
        r.waitTicks(20);
        r.shot("pohyb/" + name + "_stoj", "Postoj: " + name, "world", null, null);
        for (Gesture g : SIGNS[seat]) {
            r.server(srv -> Motion.play(ReviewCapture.player(srv), g));
            r.waitTicks(9);
            r.shot("pohyb/" + name + "_" + g.name().toLowerCase(java.util.Locale.ROOT), "Gesto: " + g, "world", null, null);
            r.waitTicks(30);
        }
        walk(r, name + "_ide", false);
        if (seat == Trial.PACK_LORD) {
            walk(r, "lovec_bezi", true);
            r.command("tp @a " + ReviewCapture.at(0.5, 0, 0.5) + " 24 6", "tick rate 5");
            camera(r, CameraType.THIRD_PERSON_FRONT, 62);
            r.waitTicks(4);
            r.server(srv -> BeastReview.use(ReviewCapture.player(srv), Beastlord.Power.ALPHA, false));
            r.film("alfa_premena", 78);
            r.command("tick rate 20");
            r.waitTicks(10);
            r.shot("pohyb/alfa_stoj", "Postoj: alfa", "world", null, null);
            walk(r, "alfa_ide", false);
            walk(r, "alfa_bezi", true);
        }
    }

    private static void walk(ReviewCapture r, String name, boolean sprint) {
        r.command("tp @a " + ReviewCapture.at(0.5, 0, 0.5) + " 0 8", "tick rate 5");
        // Zboku: kamera sa odpojí od tváre tým, že hráč kráča bokom k nej.
        camera(r, CameraType.THIRD_PERSON_BACK, 60);
        r.client("chôdza", mc -> {
            mc.options.keyUp.setDown(true);
            mc.options.keyRight.setDown(true);
            mc.options.keySprint.setDown(sprint);
        });
        r.waitTicks(8);
        r.film(name, 40);
        r.shot("pohyb/" + name, "Pohyb: " + name, "world", null, null);
        r.client("stop", mc -> {
            mc.options.keyUp.setDown(false);
            mc.options.keyRight.setDown(false);
            mc.options.keySprint.setDown(false);
        });
        r.command("tick rate 20");
    }

    /** Šesť kolies mocí pri dvoch mierkach okna (REVIEW_SCENE=kolesa). */
    static void wheels(ReviewCapture r) {
        r.command("gamemode creative @a", "clear @a", "kill @e[type=!player]", "time set 12200", "tp @a " + ReviewCapture.at(0.5, 0, 0.5) + " 0 6");
        r.server(srv -> EliteService.appoint(ReviewCapture.player(srv)));
        for (int seat = 1; seat < NAMES.length; seat++) {
            int n = seat;
            r.command("clear @a");
            r.server(srv -> Trial.play(ReviewCapture.player(srv), n));
            r.waitTicks(70);
            r.client("kamera", mc -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.hideGui = false;
            });
            for (int scale = 2; scale <= 3; scale++) {
                int g = scale;
                r.client("mierka " + g, mc -> {
                    mc.options.guiScale().set(g);
                    mc.resizeGui();
                });
                r.waitTicks(5);
                r.client("drž", mc -> {
                    // V malej mierke koleso v pokoji, vo veľkej s vybranou mocou.
                    Wheel.point = g == 3 ? 1 : -1;
                    hold(mc, n, true);
                });
                r.waitTicks(24);
                r.shot("gui/koleso_" + NAMES[n] + "_" + g, "Koleso: " + NAMES[n] + ", mierka " + g, "gui", null, null);
                r.client("pusť", mc -> {
                    hold(mc, n, false);
                    mc.setScreen(null);
                    Wheel.point = -1;
                });
                r.waitTicks(5);
            }
            // Obrazovka v hre: traja nepriatelia pred ním, posledná moc pri výbave.
            r.command("gamemode survival @a", "summon iron_golem " + ReviewCapture.at(-1.5, 0, 5) + " {NoAI:1b,Silent:1b}", "summon iron_golem " + ReviewCapture.at(0.5, 0, 6) + " {NoAI:1b,Silent:1b}", "summon iron_golem " + ReviewCapture.at(2.5, 0, 5) + " {NoAI:1b,Silent:1b}");
            r.client("mierka 2", mc -> {
                mc.options.guiScale().set(2);
                mc.resizeGui();
                sk.realms.elite.arts.client.ArtsClient.power(1);
            });
            r.waitTicks(30);
            r.shot("gui/obrazovka_" + NAMES[n], "Obrazovka: " + NAMES[n], "gui", null, null);
            r.client("zavri", mc -> mc.setScreen(null));
            r.command("gamemode creative @a", "kill @e[type=!player]");
        }
    }

    /** Okná členov na obrazovke 16 : 10 s automatickou mierkou, kde by sa okno bez prispôsobenia nezmestilo (REVIEW_SCENE=okna_clenov). */
    static void windows(ReviewCapture r) {
        r.command("gamemode creative @a", "clear @a", "kill @e[type=!player]", "time set 6000");
        r.client("16 : 10", mc -> {
            mc.getWindow().setWindowed(1152, 720);
            mc.options.guiScale().set(0);
            mc.options.hideGui = false;
        });
        r.waitTicks(20);
        r.server(srv -> EliteService.appoint(ReviewCapture.player(srv)));
        for (int seat = 1; seat < NAMES.length; seat++) {
            int n = seat;
            r.server(srv -> Trial.play(ReviewCapture.player(srv), n));
            r.waitTicks(70);
            r.shot("gui/" + NAMES[n] + "_hud", "Obrazovka: " + NAMES[n], "gui", null, null);
            r.server(srv -> open(ReviewCapture.player(srv), n));
            r.until("okno", mc -> mc.screen instanceof sk.realms.economy.client.ui.FramedScreen<?>);
            r.waitTicks(15);
            for (int tab = 0; tab < TABS[seat]; tab++) {
                int t = tab;
                r.client("záložka", mc -> ((sk.realms.economy.client.ui.FramedScreen<?>) mc.screen).selectTab(t));
                r.waitTicks(6);
                r.shot("gui/" + NAMES[n] + "_" + t, "Okno: " + NAMES[n] + ", záložka " + t, "gui", null, null);
            }
            r.client("zavrieť", mc -> mc.player.closeContainer());
            r.waitTicks(5);
        }
    }

    private static void open(net.minecraft.server.level.ServerPlayer p, int seat) {
        var srv = p.level().getServer();
        switch (seat) {
            case 1 -> sk.realms.elite.judge.JudgeMenu.open(p);
            case 2 -> sk.realms.elite.dimen.DimenMenu.open(p);
            case 3 -> {
                var ph = sk.realms.elite.phantom.PhantomService.phantom(srv);
                ph.create("Ema Lipová", sk.realms.elite.phantom.Phantom.another(41, true), 1, "trader");
                ph.create("Starý Ondrej", sk.realms.elite.phantom.Phantom.another(12, false), 2, "scholar");
                ph.create("Stráž od brány", sk.realms.elite.phantom.Phantom.another(77, false), 1, "guard");
                sk.realms.elite.phantom.PhantomMenu.open(p);
            }
            case 4 -> {
                var necro = sk.realms.elite.necro.NecroService.necro(srv);
                necro.souls = 37;
                necro.cage("Kráľ Ondrej");
                sk.realms.elite.necro.NecroMenu.open(p);
            }
            case 5 -> sk.realms.elite.architect.ArchitectReview.draft(p, new sk.realms.elite.architect.Dream(12, 11, 9, 5));
            default -> sk.realms.elite.beast.BeastMenu.open(p);
        }
    }

    private static void hold(net.minecraft.client.Minecraft mc, int seat, boolean down) {
        var key = (seat == 4 ? mc.options.keyUse : sk.realms.elite.beast.client.BeastClient.KEY).getKey();
        if (down) net.minecraft.client.KeyMapping.click(key);
        net.minecraft.client.KeyMapping.set(key, down);
    }

    /** Štyri druhy Vládcu svorky zblízka (REVIEW_SCENE=tvory): stoj, chôdza, beh, útok, let a poklona. */
    static void beasts(ReviewCapture r) {
        r.command("gamemode spectator @a", "clear @a", "kill @e[type=!player]", "time set 1500", "gamerule minecraft:spawn_mobs false", "tick rate 20");
        r.client("bez okna", mc -> {
            mc.options.hideGui = true;
            mc.options.fov().set(50);
        });
        for (Breed b : Breed.values()) {
            String n = b.key(), id = "realms_elite:" + n;
            double size = switch (b) { case SEPOTKA -> 0.55; case PAHREBNIK -> 0.85; case PEROROZEC -> 1.35; case BALVANEC -> 1.3; };
            clear(r);
            r.command("summon " + id + " " + ReviewCapture.at(0.5, 0, 3.5) + " {Rotation:[150f,0f],NoAI:1b,OnGround:1b,PersistenceRequired:1b}");
            r.look(spot(0.5 - 1.6 * size, 1.5 * size, 3.5 - 3.6 * size), spot(0.5, 0.75 * size, 3.5));
            r.waitTicks(20);
            r.shot("tvory/" + n + "_spredu", n + " spredu", "world", null, null);
            r.command("tick rate 10");
            r.film(n + "_stoj", 160);
            r.command("tick rate 20");
            r.look(spot(0.5 + 4 * size, 1.2 * size, 3.5), spot(0.5, 0.75 * size, 3.5));
            r.waitTicks(16);
            r.shot("tvory/" + n + "_zboku", n + " zboku", "world", null, null);
            r.look(spot(0.5 + 2.2 * size, 2 * size, 3.5 + 3.4 * size), spot(0.5, 0.75 * size, 3.5));
            r.waitTicks(16);
            r.shot("tvory/" + n + "_zozadu", n + " zozadu", "world", null, null);
            r.look(spot(0.5 - 3 * size, 1.1 * size, 3.5 - 2.6 * size), spot(0.5, 0.7 * size, 3.5));
            r.waitTicks(16);
            r.command("tick rate 5");
            r.waitTicks(3);
            r.server(srv -> beast(srv).swing(net.minecraft.world.InteractionHand.MAIN_HAND));
            r.film(n + "_utok", 44);
            r.command("tick rate 20");
            r.server(srv -> beast(srv).bowFor(200));
            r.film(n + "_poklona", 50);
            r.shot("tvory/" + n + "_poklona", n + " poklona", "world", null, null);
            // Krok na mieste, aby bol celý čas v zábere.
            clear(r);
            r.command("summon " + id + " " + ReviewCapture.at(0.5, 0, 3.5) + " {Rotation:[90f,0f],NoAI:1b,OnGround:1b,PersistenceRequired:1b}");
            r.look(spot(0.5, 1.1 * size, 3.5 - 3.4 * size), spot(0.5, 0.75 * size, 3.5));
            for (float speed : new float[]{0.45F, 1}) {
                r.client("krok", mc -> r.always = m -> m.level.entitiesForRendering().forEach(e -> {
                    if (e instanceof Beast t) t.walkAnimation.setSpeed(speed);
                }));
                r.waitTicks(16);
                r.film(n + (speed < 1 ? "_chod" : "_beh"), 40);
                r.shot("tvory/" + n + (speed < 1 ? "_chod" : "_beh"), n + " ide", "world", null, null);
            }
            r.client("stoj", mc -> r.always = m -> { });
            if (!b.flies) continue;
            clear(r);
            r.command("summon " + id + " " + ReviewCapture.at(0.5, 2, 3.5) + " {Rotation:[125f,0f],NoAI:1b,NoGravity:1b,PersistenceRequired:1b}");
            r.look(spot(0.5 - 2.6 * size, 2 + 1.2 * size, 3.5 - 3.6 * size), spot(0.5, 2 + 0.8 * size, 3.5));
            r.waitTicks(16);
            r.command("tick rate 5");
            r.film(n + "_let", 60);
            r.command("tick rate 20");
            r.shot("tvory/" + n + "_let", n + " letí", "world", null, null);
        }
    }

    private static void clear(ReviewCapture r) {
        r.server(srv -> {
            var all = new java.util.ArrayList<net.minecraft.world.entity.Entity>();
            ReviewCapture.player(srv).level().getAllEntities().forEach(all::add);
            for (var e : all) if (!(e instanceof net.minecraft.world.entity.player.Player)) e.discard();
        });
    }

    private static net.minecraft.world.phys.Vec3 spot(double x, double y, double z) { return ReviewCapture.spot(x, y, z); }

    private static Beast beast(net.minecraft.server.MinecraftServer srv) {
        for (var e : ReviewCapture.player(srv).level().getAllEntities()) if (e instanceof Beast b && b.isAlive()) return b;
        throw new IllegalStateException("tvor nie je vo svete");
    }
}
