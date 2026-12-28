package sk.realms.elite.client.review;

import java.util.List;
import java.util.Map;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.core.Flock;
import sk.realms.elite.core.Order;
import sk.realms.elite.core.Reign;
import sk.realms.elite.reign.Act;
import sk.realms.elite.reign.Arcana;
import sk.realms.elite.reign.PlumeNetwork;
import sk.realms.elite.reign.Plumes;
import sk.realms.elite.reign.Possession;
import sk.realms.elite.reign.ReignService;
import sk.realms.elite.reign.client.PlumeWheel;
import sk.realms.elite.world.EliteService;

/** Argos sám: premena, plášť, kĺzanie, kupola, pávie koleso, cudzie podoby, let akumy, maska z očí a tvár nad mestom. */
final class ArgosScene {
    private ArgosScene() {
    }

    private static String at(double x, double y, double z) { return ReviewCapture.at(x, y, z); }

    private static void view(ReviewCapture r, CameraType type, int fov, boolean gui) {
        r.client("kamera", mc -> {
            mc.options.setCameraType(type);
            mc.options.fov().set(fov);
            mc.options.hideGui = !gui;
        });
    }

    private static void ask(ReviewCapture r, int action, int number) { r.client("žiadosť " + action, mc -> ClientPacketDistributor.sendToServer(new PlumeNetwork.Request(action, number))); }

    private static void slow(ReviewCapture r, boolean on) {
        r.command("tick rate " + (on ? 6 : 20));
        r.waitTicks(3);
    }

    private static void might(ReviewCapture r, Flock.Might m, boolean deep) {
        r.server(srv -> {
            Flock f = Plumes.flock(srv);
            java.util.Arrays.fill(f.rest, 0);
            java.util.Arrays.fill(f.deep, 0);
            f.selected = m.ordinal();
        });
        ask(r, PlumeNetwork.USE, deep ? 1 : 0);
    }

    static void script(ReviewCapture r, String only) {
        r.command("difficulty normal", "gamerule mob_griefing true", "fill " + at(-30, -1, -60) + " " + at(30, -1, -4) + " minecraft:polished_deepslate", "time set 13200");
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            EliteService.appoint(p);
            EliteService.member(p).cane.clear();
            for (int i = 0; i < 3; i++) EliteService.order(srv).store(p.getUUID(), Order.piece(Order.MOTH, i));
            p.getInventory().clearContent();
        });
        r.command("gamemode survival @a", "effect give @a minecraft:resistance infinite 4 true", "tp @a " + at(0.5, 0, -20) + " 0 4");
        r.waitTicks(20);
        if (only.isEmpty() || only.equals("premena")) change(r);
        else r.server(srv -> { if (!EliteService.magic(ReviewCapture.player(srv))) EliteService.change(ReviewCapture.player(srv)); });
        r.waitTicks(50);
        if (only.isEmpty() || only.equals("plast")) cloak(r);
        if (only.isEmpty() || only.equals("moci")) mights(r);
        if (only.equals("volne")) free(r);
        if (only.equals("boj")) fight(r);
        if (only.equals("vyjavy")) acts(r);
        if (only.equals("tvar")) face(r);
        if (only.equals("telo")) for (int i = 0; i < 2; i++) possession(r);
        if (only.isEmpty() || only.equals("okna")) windows(r);
    }

    private static void change(ReviewCapture r) {
        view(r, CameraType.THIRD_PERSON_FRONT, 45, false);
        r.waitTicks(20);
        slow(r, true);
        r.server(srv -> EliteService.change(ReviewCapture.player(srv)));
        r.film("premena", 48);
        r.server(srv -> EliteService.change(ReviewCapture.player(srv)));
        r.film("navrat", 48);
        r.server(srv -> EliteService.change(ReviewCapture.player(srv)));
        r.film("premena2", 44);
        slow(r, false);
    }

    private static void hands(ReviewCapture r) {
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            p.getInventory().clearContent();
            p.getInventory().setSelectedSlot(0);
            p.getInventory().setItem(0, new ItemStack(EliteContent.CANE.get()));
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(EliteContent.FAN.get()));
        });
    }

    private static void cloak(ReviewCapture r) {
        hands(r);
        view(r, CameraType.THIRD_PERSON_FRONT, 45, false);
        r.waitTicks(30);
        r.shot("plast/spredu", "Argos", "world", null, null);
        view(r, CameraType.THIRD_PERSON_BACK, 45, false);
        r.waitTicks(10);
        r.shot("plast/zozadu", "Plášť", "world", null, null);
        slow(r, true);
        r.client("choď", mc -> mc.options.keyUp.setDown(true));
        r.film("chodza", 40);
        r.client("stoj", mc -> mc.options.keyUp.setDown(false));
        r.film("zastal", 20);
        r.command("tp @a " + at(0.5, 0, -20) + " 180 6");
        r.waitTicks(10);
        r.client("štít", mc -> mc.options.keyUse.setDown(true));
        r.film("kupola", 30);
        r.shot("plast/kupola", "Kupola z vejára", "world", null, null);
        view(r, CameraType.FIRST_PERSON, 70, true);
        r.waitTicks(6);
        r.shot("plast/kupola_oci", "Kupola očami Argosa", "world", null, null);
        r.client("pusti", mc -> mc.options.keyUse.setDown(false));
        r.waitTicks(10);
        // Kĺzanie: skok z výšky a druhé stlačenie medzerníka.
        view(r, CameraType.THIRD_PERSON_BACK, 70, true);
        r.command("tp @a " + at(0.5, 44, 20) + " 180 14");
        r.waitTicks(7);
        r.client("medzerník", mc -> mc.options.keyJump.setDown(true));
        r.waitTicks(2);
        r.client("medzerník", mc -> mc.options.keyJump.setDown(false));
        r.film("klzanie", 60);
        r.client("doprava", mc -> mc.player.turn(220, 0));
        r.film("zakruta", 24);
        r.shot("plast/klzanie", "Kĺzanie na plášti", "world", null, null);
        view(r, CameraType.THIRD_PERSON_FRONT, 70, false);
        r.waitTicks(4);
        r.shot("plast/klzanie_spredu", "Kĺzanie spredu", "world", null, null);
        r.film("spredu", 24);
        slow(r, false);
        r.waitTicks(80);
    }

    private static void mights(ReviewCapture r) {
        hands(r);
        r.command("tp @a " + at(0.5, 0, -20) + " 180 4");
        r.server(srv -> {
            for (int i = 0; i < 5; i++) ReignScene.person(ReviewCapture.player(srv), -4 + i * 2.2, -27 - i % 2);
        });
        view(r, CameraType.THIRD_PERSON_BACK, 60, false);
        r.waitTicks(20);
        slow(r, true);
        ask(r, PlumeNetwork.AUTHORITY, 0);
        r.film("koleso", 50);
        r.shot("moci/koleso", "Pávie koleso", "world", null, null);
        slow(r, false);
        view(r, CameraType.THIRD_PERSON_FRONT, 60, false);
        r.waitTicks(10);
        r.shot("moci/koleso_spredu", "Pávie koleso spredu", "world", null, null);
        r.waitTicks(130);
        // Cudzia podoba.
        r.command("kill @e[type=!player]", "summon minecraft:ravager " + at(0.5, 0, -28) + " {NoAI:1b,PersistenceRequired:1b}");
        r.waitTicks(15);
        slow(r, true);
        might(r, Flock.Might.METAMORPHOSIS, false);
        r.film("metamorphosis", 46);
        r.shot("moci/metamorphosis", "Argos ako pustošiteľ", "world", null, null);
        r.command("kill @e[type=minecraft:ravager]");
        might(r, Flock.Might.METAMORPHOSIS, false);
        r.film("metamorphosis_spat", 40);
        // Let akumy.
        view(r, CameraType.THIRD_PERSON_BACK, 60, true);
        r.command("tp @a " + at(0.5, 0, -20) + " 180 -8");
        r.server(srv -> {
            for (int i = 0; i < 3; i++) {
                java.util.UUID who = ReignScene.person(ReviewCapture.player(srv), -5 + i * 5, -34 - i * 2);
                sk.realms.economy.mind.Minds.impose(srv, who, sk.realms.economy.mind.Emotion.ANGER, 80, "", "", 3);
            }
        });
        might(r, Flock.Might.AKUMA, false);
        r.waitTicks(4);
        r.client("leť", mc -> mc.options.keyUp.setDown(true));
        r.film("let", 26);
        r.client("doľava", mc -> mc.player.turn(-120, 20));
        r.film("let2", 20);
        r.client("stoj", mc -> mc.options.keyUp.setDown(false));
        r.shot("moci/let", "Let akumy", "world", null, null);
        slow(r, false);
        r.server(srv -> Possession.back(srv));
        r.waitTicks(20);
        possession(r);
        // Astrálna podoba.
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            Possession.project(p, p.level(), p.position().add(3, 0, 0), 2);
        });
        view(r, CameraType.THIRD_PERSON_FRONT, 50, false);
        r.waitTicks(30);
        r.shot("moci/astral", "Astrálna podoba", "world", null, null);
        r.server(srv -> Possession.back(srv));
        r.waitTicks(20);
        face(r);
    }

    /** V tele agenta, rozhovor s ním a návrat. */
    private static void possession(ReviewCapture r) {
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            ReignScene.akuma(srv, sk.realms.elite.core.Akuma.VERBATIM, 0.5, -26, 180);
        });
        r.waitTicks(60);
        view(r, CameraType.FIRST_PERSON, 60, true);
        r.server(srv -> {
            Reign.Refusal no = Possession.drive(ReviewCapture.player(srv), ReignScene.servant(srv, 0));
            if (no != Reign.Refusal.NONE) throw new IllegalStateException("telo: " + no);
        });
        r.waitTicks(20);
        r.shot("moci/telo", "V tele agenta", "world", null, null);
        view(r, CameraType.THIRD_PERSON_FRONT, 45, false);
        r.waitTicks(10);
        r.shot("moci/telo_oci", "Possession: svietia mu oči", "world", null, null);
        // Rozhovor: svet zmizne a ostanú len oni dvaja.
        view(r, CameraType.FIRST_PERSON, 65, true);
        r.server(srv -> sk.realms.elite.reign.Eyes.speak(ReviewCapture.player(srv), "Počúvaj ma. Stráž námestie."));
        r.until("Intrusion", mc -> mc.level != null && mc.level.dimension().identifier().getPath().equals("astral") && mc.screen == null);
        r.waitTicks(50);
        r.shot("moci/intrusion", "Intrusion očami Argosa", "world", null, null);
        view(r, CameraType.THIRD_PERSON_FRONT, 65, false);
        r.waitTicks(10);
        r.shot("moci/intrusion_on", "Argos v Intrusion", "world", null, null);
        r.server(srv -> sk.realms.elite.astral.Meeting.key(ReviewCapture.player(srv)));
        r.waitTicks(40);
        r.server(srv -> {
            Possession.back(srv);
            for (Reign.Servant s : List.copyOf(ReignService.reign(srv).servants)) ReignService.end(srv, s, Map.of());
        });
        r.waitTicks(20);
    }

    private static void face(ReviewCapture r) {
        // Tvár nad mestom.
        r.command("tp @a " + at(0.5, 0, -20) + " 180 -62");
        view(r, CameraType.FIRST_PERSON, 75, false);
        r.waitTicks(10);
        ask(r, PlumeNetwork.SNAP, 0);
        r.waitTicks(2);
        r.command("tp @a " + at(0.5, 0, -20) + " 180 -28");
        r.film("hlava", 60);
        r.server(srv -> sk.realms.elite.reign.Mights.speak(ReviewCapture.player(srv), "Ľudia. Dnes vám dám moc, ktorú vám vzali."));
        r.film("hlava_rec", 40);
        r.waitTicks(20);
        r.shot("moci/tvar", "Tvár nad mestom", "world", null, null);
        r.command("tp @a " + at(0.5, 0, -20) + " 180 -30");
        r.waitTicks(10);
        r.shot("moci/tvar_dalej", "Tvár nad mestom, pohľad pred seba", "world", null, null);
    }

    private static void windows(ReviewCapture r) {
        hands(r);
        r.command("tp @a " + at(0.5, 0, -20) + " 180 4");
        r.server(srv -> {
            Flock f = Plumes.flock(srv);
            f.selected = Flock.Might.HOLLOW.ordinal();
            f.pulled = 1;
            f.plant(java.util.UUID.randomUUID().toString(), "Skúška");
            Plumes.wheel(ReviewCapture.player(srv));
        });
        view(r, CameraType.FIRST_PERSON, 70, true);
        r.waitTicks(30);
        r.shot("okna/hud", "Zvolená moc", "gui", null, null);
        for (PlumeWheel.Kind kind : PlumeWheel.Kind.values()) {
            r.client("koleso", mc -> mc.setScreen(new PlumeWheel(kind)));
            r.waitTicks(8);
            r.shot("okna/" + kind.name().toLowerCase(java.util.Locale.ROOT), "Koleso " + kind, "gui", null, null);
            if (kind == PlumeWheel.Kind.MIGHT) {
                for (Flock.Might m : Flock.Might.values()) {
                    r.client("ukáž", mc -> sk.realms.economy.client.ui.Wheel.point = m.ordinal());
                    r.waitTicks(4);
                    r.shot("okna/moc_" + m.key(), "Popis moci", "gui", null, null);
                }
                r.client("neukazuj", mc -> sk.realms.economy.client.ui.Wheel.point = -1);
            }
        }
        r.client("zavri", mc -> mc.setScreen(null));
    }

    private static void herd(ReviewCapture r) { r.command("summon minecraft:zombie " + at(0.5, 0, -27) + " {PersistenceRequired:1b,NoAI:1b}", "summon minecraft:cow " + at(-2.5, 0, -28) + " {NoAI:1b}", "summon minecraft:creeper " + at(3.5, 0, -28) + " {NoAI:1b}", "summon minecraft:spider " + at(-5.5, 0, -30) + " {NoAI:1b}"); }

    /** Prázdny svet s obyčajnými tvormi: zánik, Red Moon, Ripper, Devourer, strach okolo seba, trón a tvár. */
    private static void free(ReviewCapture r) {
        hands(r);
        herd(r);
        r.command("tp @a " + at(0.5, 0, -20) + " 180 6");
        view(r, CameraType.FIRST_PERSON, 70, true);
        r.waitTicks(30);
        r.shot("volne/klavesy", "Čo robia klávesy", "gui", null, null);
        slow(r, true);
        ask(r, PlumeNetwork.DOOM, 0);
        r.film("zanik", 34);
        slow(r, false);
        herd(r);
        r.server(srv -> {
            java.util.Arrays.fill(Plumes.flock(srv).rest, 0);
            Plumes.summon(ReviewCapture.player(srv), sk.realms.elite.core.Senti.RED_MOON.ordinal());
        });
        r.waitTicks(50);
        r.shot("volne/mesiac", "Red Moon a klávesy", "gui", null, null);
        slow(r, true);
        ask(r, PlumeNetwork.SNAP, 0);
        r.film("mesiac_jeden", 34);
        r.command("tp @a " + at(0.5, 0, -20) + " 180 -20");
        r.waitTicks(10);
        ask(r, PlumeNetwork.SNAP, 0);
        r.film("mesiac_vsetci", 44);
        slow(r, false);
        ask(r, PlumeNetwork.DOOM, 1);
        r.until("mesiac", mc -> mc.level != null && !mc.level.dimension().identifier().getPath().equals("overworld") && mc.screen == null);
        r.waitTicks(80);
        r.shot("volne/na_mesiaci", "Tvory na mesiaci", "gui", null, null);
        ask(r, PlumeNetwork.SNAP, 0);
        r.until("späť", mc -> mc.level != null && mc.level.dimension().identifier().getPath().equals("overworld") && mc.screen == null);
        r.server(srv -> { for (Reign.Servant s : List.copyOf(ReignService.reign(srv).servants)) ReignService.end(srv, s, Map.of()); });
        r.waitTicks(20);
        for (var k : List.of(sk.realms.elite.core.Senti.RIPPER, sk.realms.elite.core.Senti.DEVOURER)) {
            r.command("kill @e[type=!player]", "tp @a " + at(0.5, 0, -18) + " 180 6");
            herd(r);
            r.server(srv -> {
                java.util.Arrays.fill(Plumes.flock(srv).rest, 0);
                Plumes.summon(ReviewCapture.player(srv), k.ordinal());
            });
            r.waitTicks(40);
            r.shot("volne/" + k.key(), k.key(), "gui", null, null);
            ask(r, PlumeNetwork.SNAP, 0);
            r.film("volne_" + k.key(), 80);
            r.server(srv -> { for (Reign.Servant s : List.copyOf(ReignService.reign(srv).servants)) ReignService.end(srv, s, Map.of()); });
            r.waitTicks(20);
        }
        herd(r);
        might(r, Flock.Might.MOTHFALL, false);
        r.film("mothfall", 30);
        r.server(srv -> sk.realms.elite.menu.EliteMenu.open(ReviewCapture.player(srv)));
        r.waitTicks(20);
        r.client("svet", mc -> ((sk.realms.elite.client.EliteScreen) mc.screen).selectTab(sk.realms.elite.client.EliteScreen.TAB_WORLD));
        r.waitTicks(20);
        r.shot("volne/svet", "Pokoj a strach okolo", "gui", null, null);
        r.client("zavri", mc -> { if (mc.player != null) mc.player.closeContainer(); });
        r.waitTicks(5);
        face(r);
        // Trón.
        r.command("execute in realms_elite:astral run tp @a 0.5 131 -14 0 0");
        r.until("Dvor", mc -> mc.level != null && mc.level.dimension().identifier().getPath().equals("astral") && mc.screen == null);
        r.waitTicks(60);
        view(r, CameraType.THIRD_PERSON_FRONT, 60, false);
        r.server(srv -> sk.realms.elite.astral.AstralService.review(ReviewCapture.player(srv), true));
        r.film("tron", 40);
        r.waitTicks(20);
        r.shot("volne/tron", "Argos na tróne", "world", null, null);
    }

    /** Boj a pohyb: perá, odveta, super skok a rýchlosť, všetko skutočnými klávesmi. */
    private static void fight(ReviewCapture r) {
        hands(r);
        herd(r);
        r.command("tp @a " + at(0.5, 0, -20) + " 180 6", "summon minecraft:zombie " + at(3, 0, -18) + " {NoAI:1b}", "summon minecraft:zombie " + at(-2, 0, -17) + " {NoAI:1b}", "summon minecraft:zombie " + at(0.5, 0, -23) + " {NoAI:1b}");
        view(r, CameraType.FIRST_PERSON, 80, true);
        r.client("štít", mc -> mc.options.keyUse.setDown(true));
        r.waitTicks(20);
        slow(r, true);
        r.client("ľavý klik", mc -> net.minecraft.client.KeyMapping.click(mc.options.keyAttack.getKey()));
        r.film("pera", 24);
        r.shot("boj/stit", "Klávesy s otvoreným vejárom", "gui", null, null);
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            var z = p.level().getNearestEntity(net.minecraft.world.entity.monster.zombie.Zombie.class, net.minecraft.world.entity.ai.targeting.TargetingConditions.forNonCombat(), p, p.getX(), p.getY(), p.getZ(), p.getBoundingBox().inflate(12));
            if (z != null) p.hurtServer(p.level(), p.level().damageSources().mobAttack(z), 6);
        });
        r.waitTicks(6);
        view(r, CameraType.THIRD_PERSON_BACK, 80, true);
        r.waitTicks(4);
        r.client("zakrádanie", mc -> mc.options.keyShift.setDown(true));
        r.film("odveta", 26);
        r.client("pusti", mc -> {
            mc.options.keyShift.setDown(false);
            mc.options.keyUse.setDown(false);
        });
        r.command("kill @e[type=!player]", "tp @a " + at(0.5, 0, -20) + " 0 10");
        r.waitTicks(10);
        r.client("skok", mc -> {
            mc.options.keyShift.setDown(true);
            mc.options.keyUp.setDown(true);
        });
        r.waitTicks(3);
        r.client("skok", mc -> mc.options.keyJump.setDown(true));
        r.waitTicks(2);
        r.client("skok", mc -> {
            mc.options.keyJump.setDown(false);
            mc.options.keyShift.setDown(false);
        });
        r.film("skok", 40);
        r.client("plášť", mc -> mc.options.keyJump.setDown(true));
        r.waitTicks(2);
        r.client("plášť", mc -> mc.options.keyJump.setDown(false));
        r.film("skok_plast", 30);
        slow(r, false);
        r.waitTicks(100);
        r.client("rýchlosť", mc -> net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(org.lwjgl.glfw.GLFW.GLFW_KEY_GRAVE_ACCENT)));
        r.waitTicks(4);
        r.film("rychlost", 30);
        r.shot("boj/rychlost", "Rýchlosť", "gui", null, null);
        r.client("stoj", mc -> mc.options.keyUp.setDown(false));
    }

    /** Všetky 3D výjavy mocí: každý model zblízka a každý druh pohybu. */
    private static void acts(ReviewCapture r) {
        r.command("time set 6000", "kill @e[type=!player]", "gamemode spectator @a", "tp @a " + at(0.5, 1, -20) + " 180 8");
        view(r, CameraType.FIRST_PERSON, 60, false);
        r.waitTicks(20);
        slow(r, true);
        Act[] all = Act.values();
        for (int page = 0; page * 8 < all.length; page++) {
            int from = page * 8;
            r.server(srv -> {
                for (int i = 0; i < 8 && from + i < all.length; i++) {
                    Act what = all[from + i];
                    var to = here(srv).add(i % 4 * 2.2 - 3.3, i / 4 * 2.4 - 0.6, -7);
                    if (what.way == Act.Way.LINKS) Arcana.chain(ReviewCapture.player(srv).level(), to.add(-1, 0.3, 0), to.add(1, 0.6, 0), what);
                    else Arcana.play(ReviewCapture.player(srv).level(), to, what, 180, what == Act.HODINY ? 0.25 : what.size < 0.8F ? 1.6 : 0.9, 0);
                }
            });
            r.film("vyjavy" + page, 34);
        }
        play(r, "kruhy", (l, at) -> {
            Arcana.ring(l, at.add(-4, 0, -9), Act.MORA, 3);
            Arcana.ring(l, at.add(4, 0, -9), Act.LAD, 2.4);
            Arcana.ring(l, at.add(0, 0, -15), Act.STIT, 4);
        });
        play(r, "rozlet", (l, at) -> {
            Arcana.burst(l, Act.MORA, at.x - 4, at.y + 1, at.z - 7, 9, 0.4);
            Arcana.burst(l, Act.PERO, at.x, at.y + 1, at.z - 7, 9, 0.4);
            Arcana.burst(l, Act.MINCA, at.x + 4, at.y + 1, at.z - 7, 11, 0.4);
        });
        play(r, "spoje", (l, at) -> {
            Arcana.chain(l, at.add(-5, 1.4, -8), at.add(5, 0.6, -8), Act.RETAZ);
            Arcana.chain(l, at.add(-5, 2.8, -9), at.add(5, 2.2, -9), Act.NIT);
            Arcana.fly(l, at.add(-6, 1, -6), at.add(6, 2, -9), Act.MORA);
            Arcana.play(l, at.add(3, 0, -7), Act.KOTVA);
        });
        slow(r, false);
    }

    private static net.minecraft.world.phys.Vec3 here(net.minecraft.server.MinecraftServer srv) { return ReviewCapture.player(srv).position(); }

    private static void play(ReviewCapture r, String film, java.util.function.BiConsumer<net.minecraft.server.level.ServerLevel, net.minecraft.world.phys.Vec3> show) {
        r.waitTicks(20);
        r.server(srv -> show.accept(ReviewCapture.player(srv).level(), here(srv).subtract(0, 1, 0)));
        r.film(film, 36);
    }
}
