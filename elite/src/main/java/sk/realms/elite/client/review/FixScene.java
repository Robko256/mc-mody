package sk.realms.elite.client.review;

import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.astral.AstralService;
import sk.realms.elite.astral.ManorService;
import sk.realms.elite.world.EliteService;

/** Opravy z prvého hrania zakladateľa (REVIEW_SCENE=opravy): okno na B, vejár v ruke, brána na ulicu, portál v otočenom dome, sedenie. */
final class FixScene {
    private FixScene() {
    }

    private static void view(ReviewCapture r, CameraType type, int fov, boolean gui) {
        r.client("kamera", mc -> {
            mc.options.setCameraType(type);
            mc.options.fov().set(fov);
            mc.options.hideGui = !gui;
        });
    }

    static void script(ReviewCapture r, boolean fanOnly) {
        r.command("tp @a 0.5 -60 0.5 -90 0", "gamemode survival @a", "clear @a", "effect give @a minecraft:resistance infinite 4 true");
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            EliteService.appoint(p);
            if (!EliteService.magic(p)) EliteService.order(srv).flip(p.getUUID());
            EliteService.restore(p);
        });
        r.waitTicks(30);
        fan(r);
        if (fanOnly) return;
        r.client("kláves B", mc -> net.minecraft.client.KeyMapping.click(sk.realms.economy.client.HubScreen.KEY.getKey()));
        r.until("hlavné menu", mc -> mc.screen instanceof sk.realms.economy.client.HubScreen);
        r.waitTicks(15);
        r.shot("opravy/menu", "Kláves B otvorí Elitu", "gui", null, null);
        r.client("zavri", mc -> mc.player.closeContainer());
        // Dom otočený o 90 stupňov: hráč sa pozerá na východ.
        r.server(srv -> {
            ManorService.Refusal no = ManorService.toggle(ReviewCapture.player(srv));
            if (no != ManorService.Refusal.NONE) throw new IllegalStateException("dom: " + no);
        });
        r.waitTicks(160);
        view(r, CameraType.FIRST_PERSON, 70, false);
        r.command("tp @a -14.5 -60 0.5 -90 -4");
        r.waitTicks(40);
        r.shot("opravy/brana_zatvorena", "Brána zatvorená", "world", null, null);
        r.command("tp @a -1.5 -60 0.5 -90 -4");
        r.waitTicks(40);
        r.shot("opravy/brana_otvorena", "Brána otvorená", "world", null, null);
        r.server(srv -> {
            var m = EliteService.order(srv).manor;
            ServerPlayer p = ReviewCapture.player(srv);
            p.teleportTo(p.level(), m.x - 4.5, m.y + 15, m.z + 0.5, java.util.Set.of(), -90, 0, true);
        });
        r.waitTicks(50);
        r.shot("opravy/portal", "Portál v podkroví", "world", null, null);
        r.client("vpred", mc -> mc.options.keyUp.setDown(true));
        r.waitTicks(40);
        r.client("stoj", mc -> {
            mc.options.keyUp.setDown(false);
            RealmsElite.LOGGER.info("[review] po prechode portálom: {} {}", mc.level.dimension().identifier(), mc.player.position());
        });
        r.until("Dvor Siedmich", mc -> mc.level != null && mc.level.dimension() == AstralService.ASTRAL && mc.screen == null);
        r.command("execute in realms_elite:astral run tp @a 0.5 111 -55 180 0");
        r.waitTicks(80);
        r.server(srv -> AstralService.review(ReviewCapture.player(srv), true));
        r.waitTicks(20);
        seat(r, "tron");
        r.server(srv -> ReviewCapture.player(srv).stopRiding());
        r.waitTicks(20);
        r.server(srv -> AstralService.review(ReviewCapture.player(srv), false));
        r.waitTicks(20);
        seat(r, "kreslo");
    }

    private static void seat(ReviewCapture r, String name) {
        view(r, CameraType.THIRD_PERSON_FRONT, 60, false);
        r.waitTicks(10);
        r.shot("opravy/" + name, "Sedenie spredu", "astral", null, null);
        view(r, CameraType.THIRD_PERSON_BACK, 70, false);
        r.waitTicks(10);
        r.shot("opravy/" + name + "_zozadu", "Sedenie zozadu", "astral", null, null);
    }

    private static void fan(ReviewCapture r) {
        r.command("tp @a 0.5 -60 0.5 -90 6");
        view(r, CameraType.THIRD_PERSON_FRONT, 45, false);
        r.waitTicks(20);
        r.shot("opravy/vejar", "Vejár v pokoji", "world", null, null);
        r.client("bok", mc -> { mc.player.setYBodyRot(mc.player.getYRot() + 60); mc.player.yBodyRotO = mc.player.yBodyRot; });
        r.waitTicks(1);
        r.shot("opravy/vejar_bok", "Vejár z boku", "world", null, null);
        view(r, CameraType.FIRST_PERSON, 70, true);
        r.waitTicks(10);
        r.shot("opravy/oci", "Očami v pokoji", "world", null, null);
        r.client("štít", mc -> mc.options.keyUse.setDown(true));
        r.waitTicks(12);
        r.shot("opravy/oci_stit", "Očami za štítom", "world", null, null);
        view(r, CameraType.THIRD_PERSON_FRONT, 45, false);
        r.waitTicks(10);
        r.client("telo dopredu", mc -> mc.player.yBodyRot = mc.player.yBodyRotO = mc.player.yHeadRot = mc.player.getYRot());
        r.shot("opravy/stit", "Vejár ako štít", "world", null, null);
        r.client("pusti", mc -> mc.options.keyUse.setDown(false));
        r.waitTicks(10);
    }
}
