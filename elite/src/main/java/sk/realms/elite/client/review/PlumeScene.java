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

/** Snímky páva a mory (REVIEW_SCENE=pav, amoky, svety, skaza; videá amoky_pohyb, amoky_moc): zakladateľ s vejárom, koleso, sedemnásť amokov, mesiac, brucho a moci. */
final class PlumeScene {
    private PlumeScene() {
    }

    private static String at(double x, double y, double z) { return ReviewCapture.at(x, y, z); }

    /** Vyvolá amoka bez čakania a postaví ho na miesto. */
    private static Reign.Servant senti(MinecraftServer srv, Senti k, double x, double y, double z, float yaw) {
        ServerPlayer p = ReviewCapture.player(srv);
        Reign r = ReignService.reign(srv);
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

    static void script(ReviewCapture r, String scene) {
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
            f.selected = Flock.Might.AKUMA.ordinal();
            p.getInventory().clearContent();
            p.getInventory().setItem(0, new ItemStack(EliteContent.CANE.get()));
            p.getInventory().setSelectedSlot(0);
            p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(EliteContent.FAN.get()));
        });
        r.command("gamemode survival @a", "effect give @a minecraft:resistance infinite 4 true", "tp @a " + at(0.5, 0, -20) + " 180 6");
        switch (scene) {
            case "skaza" -> ruins(r);
            case "amoky" -> {
                creatures(r);
                windows(r);
            }
            case "svety" -> worlds(r);
            case "amoky_pohyb" -> moves(r);
            case "amoky_moc" -> deeds(r);
            case "predstavenie" -> shows(r);
            case "mory" -> moths(r);
            case "mesiac" -> moon(r);
            default -> {
                founder(r);
                mights(r);
            }
        }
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
    }

    private static void creatures(ReviewCapture r) {
        r.command("gamemode spectator @a");
        for (Senti k : Senti.values()) {
            r.server(srv -> {
                clear(srv);
                senti(srv, k, 0.5, 0, -26, 0);
            });
            double tall = Math.max(1.6, k.height), far = Math.max(3.4, Math.max(tall, k.width) * 1.7);
            ReignScene.camera(r, at(0.5 + far * 0.35, tall * 0.55 - 1.2, -26 + far) + " 160 6", 55);
            r.waitTicks(15);
            r.shot("amoky/" + k.key(), k.key(), "world", null, null);
        }
        r.server(srv -> {
            clear(srv);
            int i = 0;
            for (Senti k : Senti.values()) if (!k.rooted()) senti(srv, k, -10 + i % 6 * 4, 0, -26 - i++ / 6 * 6, 0);
        });
        ReignScene.camera(r, at(0.5, 3.2, -13) + " 180 8", 65);
        r.waitTicks(15);
        r.shot("amoky/vsetky", "Amoky vedľa seba", "world", null, null);
    }

    /** Tmavá podlaha namiesto trávy, nech vidno postavy. */
    private static void stage(ReviewCapture r) {
        r.command("time set 1000", "gamemode spectator @a");
        r.server(srv -> {
            var level = ReviewCapture.player(srv).level();
            var stone = net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE.defaultBlockState();
            for (var p : net.minecraft.core.BlockPos.betweenClosed(net.minecraft.core.BlockPos.containing(ReviewCapture.spot(-90, -1, -120)), net.minecraft.core.BlockPos.containing(ReviewCapture.spot(90, -1, 40)))) if (level.isLoaded(p)) level.setBlock(p, stone, 2);
        });
        view(r, CameraType.FIRST_PERSON, 55, false);
    }

    /** Video každého amoka: pokoj a jeho veľký pohyb. */
    private static void moves(ReviewCapture r) {
        stage(r);
        for (Senti k : Senti.values()) {
            r.server(srv -> {
                clear(srv);
                senti(srv, k, 0.5, k == Senti.RED_MOON ? 0.6 : 0, -26, 0);
            });
            double tall = Math.max(1.7, k.height), far = Math.max(2.7, Math.max(tall, k.width) * 1.35);
            ReignScene.camera(r, at(0.5 + far * 0.35, tall * 0.55 - 1.2, -26 + far) + " 160 6", 55);
            r.waitTicks(50);
            r.film(k.key(), 6);
            r.server(srv -> ReignService.body(ReignService.reign(srv).servants.getLast()).swing(net.minecraft.world.InteractionHand.MAIN_HAND, true));
            r.film(k.key() + "_moc", k.power + 6);
        }
        r.server(PlumeScene::clear);
    }

    /** Videá činov: Red Moon nad domami, Devourer hryzie dom, z teriéra je obor. */
    private static void deeds(ReviewCapture r) {
        stage(r);
        for (int x : new int[] {-10, -2, 6}) house(r, x);
        r.server(srv -> ReignService.body(senti(srv, Senti.RED_MOON, 0.5, 2, -30, 0)).setNoAi(false));
        ReignScene.camera(r, at(0.5, 2, 2) + " 180 -20", 80);
        r.waitTicks(30);
        r.server(srv -> sk.realms.elite.reign.Sentis.trial(srv, ReignService.reign(srv).servants.getLast(), null));
        r.film("cin_red_moon", 90);
        r.server(srv -> {
            clear(srv);
            Reign.Servant s = senti(srv, Senti.DEVOURER, 1.5, 0, -28, 180);
            s.grown = 60;
            ReignService.body(s).setNoAi(false);
            var to = net.minecraft.core.BlockPos.containing(ReviewCapture.spot(1.5, 0, -35));
            sk.realms.elite.reign.Sentis.command(srv, s, null, to);
        });
        ReignScene.camera(r, at(10, 3.5, -25) + " 137 12", 65);
        r.film("cin_devourer", 110);
        r.server(srv -> {
            clear(srv);
            Reign.Servant s = senti(srv, Senti.BEHEMOTH, -6.5, 0, -28, 180);
            ReignService.body(s).setNoAi(false);
        });
        ReignScene.camera(r, at(-1, 1.2, -22) + " 135 4", 65);
        r.waitTicks(20);
        r.film("cin_behemoth", 14);
        r.server(srv -> {
            var b = ReignService.body(ReignService.reign(srv).servants.getLast());
            var bait = net.minecraft.world.entity.EntityType.PIG.create((net.minecraft.server.level.ServerLevel) b.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            var at = ReviewCapture.spot(-6.5, 0, -56);
            bait.snapTo(at.x, at.y, at.z, 0, 0);
            b.level().addFreshEntity(bait);
            b.hurtServer((net.minecraft.server.level.ServerLevel) b.level(), b.damageSources().mobAttack(bait), 1);
        });
        ReignScene.camera(r, at(16, 7, -66) + " 38 6", 75);
        r.film("cin_behemoth2", 80);
        r.server(PlumeScene::clear);
    }

    /** Doomsday nad domami od začiatku odpočtu po posledný deň a jedna celá hra Theatre s hercami a obecenstvom. */
    private static void shows(ReviewCapture r) {
        stage(r);
        for (int x : new int[] {-18, -10, -2, 6, 14}) house(r, x);
        r.server(srv -> {
            Reign.Servant s = senti(srv, Senti.DOOMSDAY, 0.5, 0, -52, 0);
            ReignService.body(s).setNoAi(false);
            sk.realms.elite.reign.SentiTrials.use(srv, s);
        });
        ReignScene.camera(r, at(0.5, 2, -6) + " 180 -24", 80);
        r.film("doomsday", 160);
        for (int day = 1; day <= 2; day++) {
            int n = day;
            r.server(srv -> sk.realms.elite.reign.SentiTrials.days(srv, ReignService.reign(srv).servants.getLast(), 1));
            r.film("doomsday", 80 + 80 * n, 160 + 80 * n);
        }
        r.shot("predstavenie/doomsday", "Posledný deň", "world", null, null);
        r.server(srv -> {
            clear(srv);
            var p = ReviewCapture.player(srv);
            for (int i = 0; i < 10; i++) ReignScene.person(p, -6 + i * 1.4, -16 + i % 3);
            for (var v : p.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(60))) v.setNoAi(false);
            Reign.Servant s = senti(srv, Senti.THEATRE, 0.5, 0, -28, 0);
            ReignService.body(s).setNoAi(false);
        });
        ReignScene.camera(r, at(0.5, 3.6, -14) + " 180 -2", 60);
        r.waitTicks(20);
        r.server(srv -> sk.realms.elite.reign.SentiTrials.play(srv, ReignService.reign(srv).servants.getLast(), 0));
        r.film("theatre", 420);
        r.server(PlumeScene::clear);
    }

    /** Mesiac nad mestom, svet na mesiaci a v bruchu. */
    private static void worlds(ReviewCapture r) {
        for (int x : new int[] {-10, -2, 6}) house(r, x);
        r.server(srv -> {
            clear(srv);
            Reign.Servant s = senti(srv, Senti.RED_MOON, 0.5, 2, -24, 0);
            sk.realms.elite.reign.Sentis.trial(srv, s, null);
        });
        ReignScene.camera(r, at(0.5, 3, 4) + " 180 -28", 75);
        r.waitTicks(24);
        r.shot("amoky/mesiac_nad_mestom", "Red Moon na lusknutie", "world", null, null);
        r.waitTicks(100);
        r.command("gamemode survival @a", "tp @a " + at(0.5, 0, -20) + " 0 0");
        visit(r, Senti.RED_MOON, "moon", "mesiac");
        visit(r, Senti.DEVOURER, "belly", "brucho");
    }

    private static void visit(ReviewCapture r, Senti k, String world, String name) {
        r.server(srv -> {
            Reign reign = ReignService.reign(srv);
            Reign.Servant s = reign.servants.stream().filter(o -> o.is(k)).findFirst().orElseGet(() -> senti(srv, k, 0.5, 0, -24, 0));
            sk.realms.elite.reign.SentiTrials.fill(srv, s, 8);
            if (!sk.realms.elite.reign.SentiTrials.visit(srv, s, ReviewCapture.player(srv))) throw new IllegalStateException(name + " sa neotvoril");
        });
        r.until(name, mc -> mc.level != null && mc.level.dimension().identifier().getPath().equals(world) && mc.screen == null);
        view(r, CameraType.FIRST_PERSON, 80, false);
        r.waitTicks(80);
        for (int yaw : new int[] {0, 120, 240}) {
            r.client("pohľad", mc -> {
                // Druhý pohľad mieri na mesto, ktoré visí nad stredom mesiaca.
                if (yaw == 120 && k == Senti.RED_MOON) mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, new net.minecraft.world.phys.Vec3(0, 92, 0));
                else {
                    mc.player.setYRot(yaw);
                    mc.player.setXRot(yaw == 120 ? -35 : 4);
                }
            });
            r.waitTicks(12);
            r.shot("svety/" + name + "_" + yaw, name, "world", null, null);
        }
        // Obzretie dookola.
        for (int i = 0; i < 48; i++) {
            int frame = i;
            float turn = i * 7.5F;
            r.client("otočka", mc -> {
                mc.player.setYRot(turn);
                mc.player.yRotO = turn;
                mc.player.setXRot(k == Senti.RED_MOON ? -30 : -10);
            });
            r.film(name, frame, frame + 1);
        }
        r.server(srv -> {
            clear(srv);
        });
        r.until("späť", mc -> mc.level != null && mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD && mc.screen == null);
        r.waitTicks(30);
    }

    private static void windows(ReviewCapture r) {
        r.command("gamemode survival @a", "tp @a " + at(0.5, 0, -20) + " 0 0");
        view(r, CameraType.FIRST_PERSON, 70, true);
        for (PlumeWheel.Kind kind : PlumeWheel.Kind.values()) {
            r.client("koleso", mc -> mc.setScreen(new PlumeWheel(kind)));
            r.waitTicks(8);
            r.shot("gui/koleso_" + kind.name().toLowerCase(java.util.Locale.ROOT), "Koleso " + kind, "gui", null, null);
        }
        r.client("zavri koleso", mc -> mc.setScreen(null));
        r.server(srv -> {
            clear(srv);
            for (Senti k : new Senti[] {Senti.RED_MOON, Senti.BUTLER, Senti.MIDAS, Senti.THEATRE, Senti.SAINT}) senti(srv, k, 3, 0, -26, 0);
            var s = ReignService.reign(srv).servants.get(1);
            sk.realms.elite.reign.SentiTrials.fill(srv, ReignService.reign(srv).servants.getFirst(), 6);
            s.purpose = true;
            s.progress = 42;
            ReignMenu.open(ReviewCapture.player(srv));
        });
        r.until("okno", mc -> mc.screen instanceof ReignScreen s && s.getMenu().view() != null);
        r.client("záložka", mc -> ((ReignScreen) mc.screen).selectTab(ReignScreen.SENTI));
        r.waitTicks(10);
        r.shot("gui/amoky", "Pravidlo, údel a slabina každého", "gui", null, null);
        r.client("ripper", mc -> ((ReignScreen) mc.screen).senti(Senti.RIPPER.ordinal()));
        r.waitTicks(6);
        r.shot("gui/amok_ripper", "Ripper", "gui", null, null);
        r.client("služobníci", mc -> {
            ReignScreen s = (ReignScreen) mc.screen;
            s.ask(ReignMenu.Action.SELECT, s.getMenu().view().slots.get(1).id, "");
            s.selectTab(ReignScreen.SERVANTS);
        });
        r.waitTicks(20);
        r.shot("gui/sluzobnik", "Amok s údelom", "gui", null, null);
        r.client("firmy", mc -> ((ReignScreen) mc.screen).held(true));
        r.waitTicks(6);
        r.shot("gui/firmy", "Butler a cudzie firmy", "gui", null, null);
        for (int i : new int[] {0, 3, 4}) {
            r.client("ďalší", mc -> {
                ReignScreen s = (ReignScreen) mc.screen;
                s.ask(ReignMenu.Action.SELECT, s.getMenu().view().slots.get(i).id, "");
            });
            r.waitTicks(20);
            r.client("drží", mc -> ((ReignScreen) mc.screen).held(true));
            r.waitTicks(6);
            r.shot("gui/drzi_" + i, "Koho má v moci", "gui", null, null);
        }
        r.client("zavrieť", mc -> mc.player.closeContainer());
        r.server(PlumeScene::clear);
    }

    private static void mights(ReviewCapture r) {
        ruins(r);
        r.command("gamemode survival @a", "tp @a " + at(0.5, 0, -20) + " 180 -4");
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            senti(srv, Senti.BUTLER, 40, 0, -26, 0);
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

    /** Mesiac si vezme stádo, pustí ho späť a podržané lusknutie spraví z Behemotha obra. */
    private static void moon(ReviewCapture r) {
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            var types = List.of(net.minecraft.world.entity.EntityType.COW, net.minecraft.world.entity.EntityType.SHEEP, net.minecraft.world.entity.EntityType.PIG, net.minecraft.world.entity.EntityType.VILLAGER);
            for (int i = 0; i < 8; i++) {
                var e = (net.minecraft.world.entity.Mob) types.get(i % 4).create(p.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                var at = ReviewCapture.spot(-6 + i % 4 * 4, 0, -28 - i / 4 * 4);
                e.snapTo(at.x, at.y, at.z, 0, 0);
                e.setNoAi(true);
                p.level().addFreshEntity(e);
            }
            senti(srv, Senti.RED_MOON, 2.5, 1.5, -21, 180);
            ReignService.body(ReignService.reign(srv).servants.getLast()).setNoAi(false);
        });
        view(r, CameraType.FIRST_PERSON, 80, true);
        r.waitTicks(60);
        r.server(srv -> sk.realms.elite.reign.SentiTrials.snap(ReviewCapture.player(srv), 0));
        r.film("mesiac_berie", 90);
        r.waitTicks(60);
        r.shot("moci/mesiac_drzi", "Nápis: lusknutie v zakrádaní všetkých pustí", "world", null, null);
        r.server(srv -> sk.realms.elite.reign.SentiTrials.snap(ReviewCapture.player(srv), 2));
        r.film("mesiac_pusta", 45);
        r.server(srv -> {
            clear(srv);
            senti(srv, Senti.BEHEMOTH, 0.5, 0, -28, 0);
            ReignService.body(ReignService.reign(srv).servants.getLast()).setNoAi(false);
        });
        r.waitTicks(60);
        r.shot("moci/behemoth_napis", "Nápis: podržané lusknutie z neho spraví obra", "world", null, null);
        r.server(srv -> sk.realms.elite.reign.SentiTrials.snap(ReviewCapture.player(srv), 1));
        r.film("behemoth_rastie", 40);
        r.server(PlumeScene::clear);
    }

    /** Mory a drak nemajú telo pre morfing: ich zánik nesmie zhodiť hru ani pri obrovi, ani pri zániku od mesiaca. */
    private static void moths(ReviewCapture r) {
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            Reign.Servant s = senti(srv, Senti.BEHEMOTH, 0.5, 0, -28, 180);
            var b = ReignService.body(s);
            b.setNoAi(false);
            var types = List.of(EliteContent.MOTH.get(), net.minecraft.world.entity.EntityType.PIG, net.minecraft.world.entity.EntityType.ENDER_DRAGON);
            for (int i = 0; i < 24; i++) {
                var e = types.get(i % 8 == 0 ? 1 : 0).create(p.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                var at = ReviewCapture.spot(-4 + i % 8, 0.5, -31 - i / 8);
                e.snapTo(at.x, at.y, at.z, 0, 0);
                p.level().addFreshEntity(e);
            }
            b.hurtServer(p.level(), b.damageSources().playerAttack(p), 1);
        });
        ReignScene.camera(r, at(14, 6, -20) + " 130 14", 70);
        r.film("behemoth_mory", 60);
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            for (var t : List.of(EliteContent.MOTH.get(), net.minecraft.world.entity.EntityType.ENDER_DRAGON)) {
                var e = (net.minecraft.world.entity.LivingEntity) t.create(p.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                var at = ReviewCapture.spot(4, 1, -30);
                e.snapTo(at.x, at.y, at.z, 0, 0);
                p.level().addFreshEntity(e);
            }
        });
        r.waitTicks(10);
        r.server(srv -> sk.realms.elite.reign.SentiTrials.vanish(ReviewCapture.player(srv).level()));
        r.waitTicks(40);
        r.shot("moci/mory", "Po zániku môr a draka", "world", null, null);
        r.server(PlumeScene::clear);
    }

    /** Behemoth prerazí dom, zakladateľ ho odvolá a dom sa zloží späť. */
    private static void ruins(ReviewCapture r) {
        r.command("gamemode spectator @a");
        r.waitTicks(80);
        for (int x : new int[] {-10, -2, 6}) house(r, x);
        r.server(srv -> {
            Reign.Servant s = senti(srv, Senti.BEHEMOTH, 0.5, 0, -24, 180);
            ReignService.body(s).setNoAi(false);
            s.spot = new int[] {(int) ReviewCapture.spot(0.5, 0, -37).x, (int) ReviewCapture.spot(0, 0, 0).y, (int) ReviewCapture.spot(0, 0, -37).z};
            sk.realms.elite.reign.Sentis.command(srv, s, null, new net.minecraft.core.BlockPos(s.spot[0], s.spot[1], s.spot[2]));
        });
        ReignScene.camera(r, at(12, 5, -20) + " 143 8", 65);
        r.waitTicks(2);
        r.shot("moci/behemoth", "Behemoth cez dom", "world", null, null);
        r.waitTicks(60);
        r.server(PlumeScene::clear);
        ReignScene.camera(r, at(12, 5, -20) + " 143 8", 65);
        r.waitTicks(10);
        r.shot("moci/skaza", "Dom po Behemothovi", "world", null, null);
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
    static void house(ReviewCapture r, int x) {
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
}
