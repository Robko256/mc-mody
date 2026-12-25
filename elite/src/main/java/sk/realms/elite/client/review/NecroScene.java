package sk.realms.elite.client.review;

import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import sk.realms.elite.necro.Necro;
import sk.realms.elite.necro.NecroArmy;
import sk.realms.elite.necro.NecroMenu;
import sk.realms.elite.necro.NecroNetwork;
import sk.realms.elite.necro.NecroService;
import sk.realms.elite.necro.client.NecroScreen;

/** Snímky Nekromanta (REVIEW_SCENE=nekromant): Kosa v ruke a v inventári, duše, vstávanie, armáda v oboch farbách, koleso a okno. */
final class NecroScene {
    private NecroScene() {
    }

    private static String at(double x, double y, double z) { return ReviewCapture.at(x, y, z); }

    static void script(ReviewCapture r) {
        r.command("difficulty normal", "gamemode survival @a", "clear @a", "effect give @a minecraft:resistance infinite 4 true", "effect give @a minecraft:saturation infinite 1 true",
                "tp @a " + at(0.5, 0, 0.5) + " 0 8", "time set 12700");
        r.waitTicks(40);
        r.command("fill " + at(-16, -1, -16) + " " + at(16, -1, 24) + " minecraft:grass_block", "kill @e[type=!player]");
        r.server(srv -> NecroService.appoint(ReviewCapture.player(srv)));
        r.client("z vlastných očí", mc -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.fov().set(70);
            mc.options.hideGui = false;
        });
        r.waitTicks(30);
        r.shot("kosa/ruka", "Kosa smrti z vlastných očí", "world", null, null);
        // Duše: krava, zombie a pomenovaný dedinčan.
        r.command("summon minecraft:cow " + at(-1.6, 0, 4.2) + " {NoAI:1b}", "summon minecraft:zombie " + at(0.5, 0, 4.6) + " {NoAI:1b}", "summon minecraft:villager " + at(2.6, 0, 4.2) + " {NoAI:1b,CustomName:\"Kráľ Ondrej\"}");
        r.waitTicks(5);
        r.command("kill @e[type=minecraft:cow]", "kill @e[type=minecraft:zombie]", "kill @e[type=minecraft:villager]");
        r.waitTicks(32);
        r.shot("duse/karmin", "Po smrti ostane duša. Zlatá je vzácna.", "world", null, null);
        r.server(srv -> NecroService.wield(ReviewCapture.player(srv), NecroNetwork.Action.SNEAK_CLICK, 0));
        r.waitTicks(11);
        r.shot("armada/vstava", "Zombie vstáva zo zeme", "world", null, null);
        r.waitTicks(30);
        army(r);
        for (int color = 0; color < Necro.COLORS; color++) {
            int c = color;
            String name = c == 0 ? "karmin" : "tyrkys";
            r.server(srv -> NecroService.color(ReviewCapture.player(srv), c));
            r.client("spredu", mc -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                mc.options.hideGui = true;
                mc.options.fov().set(60);
            });
            r.command("tp @a " + at(0.5, 0, 8.5) + " 180 6");
            muster(r);
            r.shot("armada/" + name, "Armáda za Nekromantom", "world", null, null);
            r.command("tp @a " + at(0.5, 0, 8.5) + " 215 4");
            r.client("bližšie", mc -> mc.options.fov().set(40));
            r.waitTicks(4);
            r.shot("kosa/tretia_" + name, "Kosa v ruke Nekromanta", "world", null, null);
        }
        r.server(srv -> NecroService.color(ReviewCapture.player(srv), 0));
        r.client("z vlastných očí", mc -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.fov().set(70);
            mc.options.hideGui = false;
        });
        r.command("time set 12600", "tp @a " + at(0.5, 0, 0.5) + " 0 8", "summon minecraft:husk " + at(0.5, 0, 10.5) + " {NoAI:1b,CustomName:\"Púštny pán\",attributes:[{id:\"minecraft:max_health\",base:300}],Health:300f}");
        muster(r);
        r.server(srv -> NecroService.wield(ReviewCapture.player(srv), NecroNetwork.Action.CLICK, 0));
        for (int i = 1; i < 4; i++) {
            r.waitTicks(45);
            r.shot("armada/utok" + i, "Armáda ide do útoku", "world", null, null);
        }
        r.server(srv -> {
            for (var m : NecroArmy.loaded()) sk.realms.elite.RealmsElite.LOGGER.info("[review] vojak {} cieľ {} poloha {}", m.getType(), m.getTarget(), m.position());
        });
        r.waitTicks(5);
        r.shot("armada/utok", "Jeden klik a armáda útočí", "world", null, null);
        r.command("kill @e[type=minecraft:husk]");
        r.waitTicks(10);
        r.client("drž pravé tlačidlo", mc -> KeyMapping.set(mc.options.keyUse.getKey(), true));
        r.waitTicks(20);
        r.shot("gui/koleso", "Koleso rozkazov", "gui", null, null);
        r.client("pusť", mc -> {
            KeyMapping.set(mc.options.keyUse.getKey(), false);
            mc.setScreen(null);
        });
        r.server(srv -> {
            Necro n = NecroService.necro(srv);
            n.souls = 37;
            n.cage("Kráľ Ondrej");
            NecroMenu.open(ReviewCapture.player(srv));
        });
        r.until("okno", mc -> mc.screen instanceof NecroScreen s && s.getMenu().view() != null);
        String[] tabs = {"kosa", "armada", "rozkazy"};
        for (int color = 0; color < Necro.COLORS; color++)
            for (int tab = 0; tab < 3; tab++) {
                int t = tab;
                r.client("záložka", mc -> ((NecroScreen) mc.screen).selectTab(t));
                r.waitTicks(8);
                r.shot("gui/" + tabs[tab] + (color == 0 ? "" : "_tyrkys"), "Okno Nekromanta", "gui", null, null);
                if (tab == 2 && color == 0) {
                    r.server(srv -> {
                        NecroService.color(ReviewCapture.player(srv), 1);
                        NecroMenu.open(ReviewCapture.player(srv));
                    });
                    r.until("okno", mc -> mc.screen instanceof NecroScreen s && s.getMenu().view() != null && s.getMenu().view().color == 1);
                }
            }
        r.client("inventár", mc -> {
            mc.player.closeContainer();
            mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        });
        r.waitTicks(10);
        r.shot("kosa/inventar", "Kosa v inventári", "gui", null, null);
        r.client("zavrieť", mc -> mc.setScreen(null));
    }

    /** Odvolá a znova privolá armádu, aby stála v zástupe za Nekromantom. */
    private static void muster(ReviewCapture r) {
        r.waitTicks(10);
        r.server(srv -> {
            NecroArmy.recallAll(srv);
            for (Necro.Kind k : Necro.Kind.values()) while (NecroArmy.send(ReviewCapture.player(srv), k) == Necro.Refusal.NONE) continue;
        });
        r.waitTicks(45);
    }

    /** Po jednom z každého druhu a zopár navyše. */
    private static void army(ReviewCapture r) {
        r.server(srv -> {
            Necro n = NecroService.necro(srv);
            for (Necro.Kind k : new Necro.Kind[]{Necro.Kind.WITHER_SKELETON, Necro.Kind.SKELETON, Necro.Kind.SKELETON_HORSE, Necro.Kind.DROWNED, Necro.Kind.ZOMBIE, Necro.Kind.SKELETON, Necro.Kind.PHANTOM, Necro.Kind.WITHER_SKELETON}) {
                n.raise(k, 0);
                NecroArmy.send(ReviewCapture.player(srv), k);
            }
        });
        r.waitTicks(40);
    }
}
