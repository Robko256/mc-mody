package sk.realms.elite.client.review;

import java.util.List;
import java.util.Map;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.astral.AstralService;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.core.Flock;
import sk.realms.elite.core.Order;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Senti;
import sk.realms.elite.reign.Plumes;
import sk.realms.elite.reign.ReignMenu;
import sk.realms.elite.reign.ReignService;
import sk.realms.elite.reign.client.PlumeWheel;
import sk.realms.elite.reign.client.ReignScreen;
import sk.realms.elite.world.EliteService;

/** Snímky páva a mory (REVIEW_SCENE=pav): zakladateľ s vejárom, koleso, pätnásť sentimonštier, moci a virárium. */
final class PlumeScene {
    private PlumeScene() {
    }

    private static String at(double x, double y, double z) { return ReviewCapture.at(x, y, z); }

    /** Vyvolá sentimonštrum bez čakania a postaví ho na miesto. */
    private static Reign.Servant senti(MinecraftServer srv, Senti k, double x, double y, double z, float yaw) {
        ServerPlayer p = ReviewCapture.player(srv);
        Reign r = ReignService.reign(srv);
        r.flock.blue = 20;
        java.util.Arrays.fill(r.flock.rest, 0);
        Reign.Refusal no = Plumes.summon(p, k.ordinal());
        if (no != Reign.Refusal.NONE) throw new IllegalStateException(k + ": " + no);
        Reign.Servant s = r.servants.getLast();
        s.order = Reign.Order.LIVE.ordinal();
        ReignScene.put(s, x, y, z, yaw);
        return s;
    }

    private static void clear(MinecraftServer srv) { for (Reign.Servant s : List.copyOf(ReignService.reign(srv).servants)) ReignService.end(srv, s, Map.of()); }

    private static void view(ReviewCapture r, CameraType type, int fov, boolean gui) {
        r.client("kamera", mc -> {
            mc.options.setCameraType(type);
            mc.options.fov().set(fov);
            mc.options.hideGui = !gui;
        });
    }

    static void script(ReviewCapture r, boolean only) {
        r.command("difficulty normal", "gamerule mob_griefing true", "fill " + at(-24, -1, -44) + " " + at(24, -1, -4) + " minecraft:grass_block");
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            EliteService.appoint(p);
            if (!EliteService.magic(p)) EliteService.order(srv).flip(p.getUUID());
            EliteService.restore(p);
            var m = EliteService.member(p);
            m.cane.clear();
            m.changed = 1;
            for (int i = 0; i < 3; i++) EliteService.order(srv).store(p.getUUID(), Order.piece(Order.MOTH, i));
            Flock f = Plumes.flock(srv);
            f.white = true;
            f.blue = 4;
            f.moths = 6;
            f.cocoons = 12;
            f.selected = Flock.Might.AKUMA.ordinal();
            p.getInventory().clearContent();
            p.getInventory().setItem(0, new ItemStack(EliteContent.CANE.get()));
            p.getInventory().setSelectedSlot(0);
            p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(EliteContent.FAN.get()));
        });
        r.command("gamemode survival @a", "effect give @a minecraft:resistance infinite 4 true", "tp @a " + at(0.5, 0, -20) + " 180 6");
        if (only) {
            ruins(r);
            return;
        }
        founder(r);
        creatures(r);
        windows(r);
        mights(r);
        vivarium(r);
    }

    private static void founder(ReviewCapture r) {
        r.waitTicks(30);
        view(r, CameraType.THIRD_PERSON_FRONT, 45, false);
        r.waitTicks(15);
        r.shot("zakladatel/vejar", "Palica v pravej ruke, vejár v ľavej", "world", null, null);
        r.client("bok", mc -> mc.player.setYBodyRot(mc.player.getYRot()));
        r.shot("zakladatel/vejar_bok", "Držanie vejára zboku", "world", null, null);
        r.waitTicks(10);
        r.client("štít", mc -> mc.options.keyUse.setDown(true));
        r.waitTicks(12);
        r.shot("zakladatel/stit", "Vejár zastavuje rany spredu", "world", null, null);
        view(r, CameraType.FIRST_PERSON, 70, true);
        r.waitTicks(10);
        r.shot("zakladatel/stit_oci", "Vejár očami zakladateľa", "world", null, null);
        r.client("pusti", mc -> mc.options.keyUse.setDown(false));
        r.waitTicks(10);
        r.shot("zakladatel/hud", "Zvolená moc, pierka, mory a kukly", "world", null, null);
        r.server(srv -> Plumes.use(ReviewCapture.player(srv), Flock.Might.OCI));
        view(r, CameraType.THIRD_PERSON_BACK, 45, false);
        r.waitTicks(30);
        r.shot("moci/oci", "Sto očí na plášti", "world", null, null);
    }

    private static void creatures(ReviewCapture r) {
        r.waitTicks(150);
        r.command("gamemode spectator @a");
        for (Senti k : Senti.values()) {
            if (k == Senti.DVOJNIK) continue;
            boolean sun = k == Senti.SLNKO;
            r.server(srv -> {
                clear(srv);
                senti(srv, k, 0.5, 0, -26, 0);
            });
            if (sun) {
                ReignScene.camera(r, at(9, 6, -4) + " 158 -36", 60);
                r.waitTicks(25);
                r.shot("sentimonstra/slnko", "slnko", "world", null, null);
                continue;
            }
            double far = Math.max(3.4, Math.max(k.height, k.width) * 1.7) + (sun ? 6 : 0);
            ReignScene.camera(r, at(0.5 + far * 0.35, k.height * 0.55 - 1.2, -26 + far) + " 160 6", 55);
            r.waitTicks(15);
            r.shot("sentimonstra/" + k.key(), k.key(), "world", null, null);
        }
        r.server(srv -> {
            clear(srv);
            int i = 0;
            for (Senti k : Senti.values()) if (k != Senti.DVOJNIK) {
                boolean sun = k == Senti.SLNKO;
                senti(srv, k, sun ? 0.5 : -11 + i % 7 * 3.8, sun ? 11 : 0, sun ? -40 : -27 - i / 7 * 7, 0);
                if (!sun) i++;
            }
        });
        ReignScene.camera(r, at(0.5, 2.6, -13) + " 180 6", 60);
        r.waitTicks(15);
        r.shot("sentimonstra/vsetky", "Štrnásť sentimonštier vedľa seba", "world", null, null);
    }

    private static void windows(ReviewCapture r) {
        r.command("gamemode survival @a", "tp @a " + at(0.5, 0, -20) + " 0 0");
        view(r, CameraType.FIRST_PERSON, 70, true);
        for (boolean feathers : new boolean[] {false, true}) {
            r.client("koleso", mc -> mc.setScreen(new PlumeWheel(feathers)));
            r.waitTicks(8);
            r.shot("gui/koleso" + (feathers ? "_15" : ""), feathers ? "Z jedného pierka ktorékoľvek z pätnástich" : "Osem mocí na jednom kolese", "gui", null, null);
        }
        r.client("zavri koleso", mc -> mc.setScreen(null));
        r.server(srv -> {
            var s = ReignService.reign(srv).servants.get(9);
            s.purpose = true;
            s.progress = 42;
            ReignMenu.open(ReviewCapture.player(srv));
        });
        r.until("okno", mc -> mc.screen instanceof ReignScreen s && s.getMenu().view() != null);
        r.client("záložka", mc -> ((ReignScreen) mc.screen).selectTab(ReignScreen.SENTI));
        r.waitTicks(10);
        r.shot("gui/sentimonstra", "Pravidlo, údel a slabina každého", "gui", null, null);
        r.client("orloj", mc -> ((ReignScreen) mc.screen).senti(Senti.ORLOJ.ordinal()));
        r.waitTicks(6);
        r.shot("gui/sentimonstra_orloj", "Orloj", "gui", null, null);
        r.client("služobníci", mc -> {
            ReignScreen s = (ReignScreen) mc.screen;
            s.ask(ReignMenu.Action.SELECT, s.getMenu().view().slots.get(9).id, "");
            s.selectTab(ReignScreen.SERVANTS);
        });
        r.waitTicks(20);
        r.shot("gui/sluzobnik", "Sentimonštrum s údelom", "gui", null, null);
        r.client("zavrieť", mc -> mc.player.closeContainer());
        r.server(PlumeScene::clear);
    }

    private static void mights(ReviewCapture r) {
        r.command("time set 6000", "tp @a " + at(0.5, 0, -20) + " 180 4");
        for (double x : new double[] {-1.4, 0.8, 2.6}) r.command("summon minecraft:husk " + at(x, 0, -26) + " {NoAI:0b,PersistenceRequired:1b}");
        view(r, CameraType.THIRD_PERSON_BACK, 60, false);
        r.waitTicks(15);
        r.server(srv -> {
            java.util.Arrays.fill(Plumes.flock(srv).rest, 0);
            if (Plumes.use(ReviewCapture.player(srv), Flock.Might.KRDEL) != Reign.Refusal.NONE) throw new IllegalStateException("kŕdeľ nič nenašiel");
        });
        r.waitTicks(14);
        r.shot("moci/krdel", "Kŕdeľ zdvihne troch naraz", "world", null, null);
        r.command("kill @e[type=minecraft:husk]");
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            var who = ReignScene.person(p, 0.5, -24);
            Minds.impose(srv, who, Emotion.ANGER, 90, "", "", 5);
            Reign.Refusal no = Plumes.use(p, Flock.Might.KUKLA);
            if (no != Reign.Refusal.NONE) throw new IllegalStateException("kukla: " + no);
        });
        r.command("gamemode spectator @a");
        ReignScene.camera(r, at(1.8, 0.2, -20.5) + " 155 8", 50);
        r.waitTicks(20);
        r.shot("moci/kukla", "Človek zatvorený v kukle", "world", null, null);
        r.server(srv -> Plumes.uncage(srv));
        ruins(r);
        r.command("gamemode survival @a", "tp @a " + at(0.5, 0, -20) + " 180 -4");
        view(r, CameraType.THIRD_PERSON_BACK, 70, false);
        r.server(srv -> sk.realms.elite.reign.PlumeNetwork.send(ReviewCapture.player(srv), new sk.realms.elite.reign.PlumeNetwork.Fx(sk.realms.elite.reign.PlumeNetwork.NIGHT, 0, 1200)));
        r.waitTicks(30);
        r.shot("moci/noc", "Noc môr: nebo sčervenie", "world", null, null);
        r.client("po noci", mc -> { });
        r.server(srv -> sk.realms.elite.reign.PlumeNetwork.send(ReviewCapture.player(srv), new sk.realms.elite.reign.PlumeNetwork.Fx(sk.realms.elite.reign.PlumeNetwork.NIGHT, 0, 0)));
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            senti(srv, Senti.STITONOS, 40, 0, -26, 0);
            p.getInventory().clearContent();
            var s = ReignService.reign(srv).servants.getLast();
            ItemStack clock = new ItemStack(Items.CLOCK);
            clock.set(sk.realms.elite.reign.ReignContent.LINK.get(), new sk.realms.elite.reign.AnchorItem.Link(s.id, s.serial));
            p.getInventory().setItem(0, clock);
            ItemStack key = new ItemStack(EliteContent.RING.get());
            key.set(sk.realms.elite.reign.ReignContent.LINK.get(), new sk.realms.elite.reign.AnchorItem.Link(s.id, s.serial));
            p.getInventory().setItem(1, key);
            p.getInventory().setItem(2, new ItemStack(EliteContent.FAN.get()));
            p.getInventory().setItem(3, new ItemStack(EliteContent.CANE.get()));
        });
        view(r, CameraType.FIRST_PERSON, 70, true);
        r.waitTicks(20);
        r.shot("moci/predmet", "Pierko v predmete prezradí modrý znak", "world", null, null);
        r.server(PlumeScene::clear);
    }

    /** Baran prerazí dom, zakladateľ ho odvolá a dom sa zloží späť. */
    private static void ruins(ReviewCapture r) {
        r.command("gamemode spectator @a");
        r.waitTicks(80);
        for (int x : new int[] {-10, -2, 6}) house(r, x);
        r.server(srv -> {
            Reign.Servant s = senti(srv, Senti.BARAN, 0.5, 0, -24, 180);
            ReignService.body(s).setNoAi(false);
            s.spot = new int[] {(int) ReviewCapture.spot(0.5, 0, -37).x, (int) ReviewCapture.spot(0, 0, 0).y, (int) ReviewCapture.spot(0, 0, -37).z};
            sk.realms.elite.reign.Sentis.command(srv, s, null, new net.minecraft.core.BlockPos(s.spot[0], s.spot[1], s.spot[2]));
        });
        ReignScene.camera(r, at(12, 5, -20) + " 143 8", 65);
        r.waitTicks(2);
        r.shot("moci/baran", "Baran cez dom", "world", null, null);
        r.waitTicks(60);
        r.server(PlumeScene::clear);
        ReignScene.camera(r, at(12, 5, -20) + " 143 8", 65);
        r.waitTicks(10);
        r.shot("moci/skaza", "Dom po Baranovi", "world", null, null);
        r.server(srv -> ReignMenu.open(ReviewCapture.player(srv)));
        r.until("okno", mc -> mc.screen instanceof ReignScreen w && w.getMenu().view() != null);
        r.client("záložka", mc -> ((ReignScreen) mc.screen).selectTab(ReignScreen.SENTI));
        r.waitTicks(5);
        r.shot("moci/skaza_okno", "Obnova v okne moci", "gui", null, null);
        r.client("zavrieť", mc -> mc.player.closeContainer());
        r.server(srv -> sk.realms.elite.reign.Ruins.restore(srv));
        r.waitTicks(16);
        r.shot("moci/obnova", "Dom sa skladá späť", "world", null, null);
        r.waitTicks(120);
        r.shot("moci/obnovene", "Dom po obnove", "world", null, null);
    }

    /** Dom so siedmimi blokmi do šírky: kamenný spodok, omietka, trámy, okná a strecha. */
    private static void house(ReviewCapture r, int x) {
        r.command(fill(x, 0, -41, x + 6, 2, -35, "stone_bricks hollow"), fill(x, 3, -41, x + 6, 6, -35, "calcite hollow"), fill(x, 3, -35, x + 6, 3, -35, "stripped_dark_oak_log[axis=x]"));
        for (int c : new int[] {x, x + 6}) r.command(fill(c, 0, -35, c, 6, -35, "dark_oak_log"), fill(c, 0, -41, c, 6, -41, "dark_oak_log"));
        r.command(fill(x + 1, 4, -35, x + 2, 5, -35, "glass"), fill(x + 4, 4, -35, x + 5, 5, -35, "glass"), fill(x + 1, 1, -35, x + 2, 1, -35, "glass"), fill(x + 4, 0, -35, x + 4, 1, -35, "air"));
        for (int i = 0; i < 4; i++) {
            r.command(fill(x + i, 7 + i, -42, x + i, 7 + i, -34, "brick_stairs[facing=east]"), fill(x + 6 - i, 7 + i, -42, x + 6 - i, 7 + i, -34, "brick_stairs[facing=west]"));
            if (i < 3) r.command(fill(x + i + 1, 7 + i, -35, x + 5 - i, 7 + i, -35, "calcite"), fill(x + i + 1, 7 + i, -41, x + 5 - i, 7 + i, -41, "calcite"));
        }
        r.command(fill(x + 3, 10, -42, x + 3, 10, -34, "brick_slab"));
    }

    private static String fill(int x, int y, int z, int a, int b, int c, String block) {
        return "fill " + ReviewCapture.block(x, y, z) + " " + ReviewCapture.block(a, b, c) + " minecraft:" + block;
    }

    private static void vivarium(ReviewCapture r) {
        r.server(srv -> {
            Flock f = Plumes.flock(srv);
            f.white = true;
            f.blue = 5;
            f.cocoons = 11;
            f.moths = 8;
            f.eggs.clear();
            f.eggs.add(Minds.day(srv));
            for (int i = 0; i < 4; i++) f.larvae.get(i).since = Minds.day(srv);
            f.larvae.get(1).person = java.util.UUID.randomUUID().toString();
            f.larvae.get(1).name = "Skúška";
            if (!AstralService.cross(ReviewCapture.player(srv))) throw new IllegalStateException("Dvor neotvoril");
        });
        r.until("Dvor", mc -> mc.level != null && mc.level.dimension() == AstralService.ASTRAL && mc.screen == null);
        view(r, CameraType.FIRST_PERSON, 75, false);
        String[][] v = {{"den", "79.5 102.5 -4.5 0 4", "Denná polovica: biely páv a jeho modré pávy"}, {"noc", "79.5 102.5 16.5 0 -4", "Nočná polovica: húsenice a kukly pod stropom"}, {"strop", "79.5 101.5 16 0 -38", "Kukly na strope"}, {"hniezdo", "75.5 102.2 0.5 45 14", "Vajce v hniezde"},
                {"husenica", "75.2 102.2 18.4 50 14", "Húsenica čaká na vec obete"}, {"pavy", "76.5 100.6 -2 -25 10", "Pávy zblízka"}, {"most", "79.5 106 13 180 14", "Z mostíka do dňa"}};
        for (String[] s : v) {
            r.command("gamemode spectator @a", "execute in realms_elite:astral run tp @a " + s[1]);
            r.waitTicks(s == v[0] ? 100 : 40);
            r.shot("virarium/" + s[0], s[2], "world", null, null);
        }
        r.server(srv -> Plumes.flock(srv).white = false);
        r.command("execute in realms_elite:astral run tp @a 79.5 101.4 -1 0 14");
        r.waitTicks(40);
        r.shot("virarium/prve", "Prvé vajce čaká na tvoj cit", "world", null, null);
    }
}
