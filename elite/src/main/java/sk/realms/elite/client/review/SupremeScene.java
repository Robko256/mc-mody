package sk.realms.elite.client.review;

import java.util.Random;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.astral.AstralService;
import sk.realms.elite.core.Supreme;
import sk.realms.elite.supreme.Omens;
import sk.realms.elite.supreme.Prologue;
import sk.realms.elite.supreme.SupremeMenu;
import sk.realms.elite.supreme.SupremeService;
import sk.realms.elite.supreme.client.SupremeClient;
import sk.realms.elite.world.EliteService;

/** Supreme: úvodná scéna (uvod), Dvor pred hranicou majetku a po nej, okno a hlas cudzieho človeka (supreme). */
final class SupremeScene {
    private SupremeScene() {
    }

    private static void view(ReviewCapture r, CameraType type, boolean gui) {
        r.client("kamera", mc -> {
            mc.options.setCameraType(type);
            mc.options.fov().set(70);
            mc.options.hideGui = !gui;
        });
    }

    private static void far(ReviewCapture r) {
        r.client("dohľad", mc -> {
            mc.options.renderDistance().set(14);
            mc.options.broadcastOptions();
        });
        r.server(srv -> srv.getPlayerList().setViewDistance(14));
    }

    static void script(ReviewCapture r, String scene) {
        r.command("gamemode survival @a", "clear @a");
        far(r);
        view(r, CameraType.FIRST_PERSON, true);
        if (scene.equals("uvod")) {
            r.server(srv -> Prologue.start(ReviewCapture.player(srv)));
            r.until("scéna", mc -> SupremeClient.shot() == Prologue.DARK);
            r.command("tick rate 9");
            r.film("uvod", 1090);
            r.command("tick rate 20");
            return;
        }
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            EliteService.appoint(p);
            EliteService.member(p).magic = true;
            EliteService.restore(p);
            SupremeService.supreme(srv).met = true;
            EconomyService.state(srv).ledger().transfer(TxType.OPERATOR, Ledger.ISSUANCE, EconomyService.account(p).id(), 1_240_000, "", null, 0, 0);
            AstralService.go(p, srv.getLevel(AstralService.ASTRAL), SupremeService.STAR, 180);
        });
        r.until("Dvor", mc -> mc.level != null && mc.level.dimension() == AstralService.ASTRAL && mc.screen == null);
        r.waitTicks(200);
        r.client("pohľad", mc -> mc.player.setXRot(-18));
        r.waitTicks(10);
        r.shot("supreme/daleko", "Dvor: Supreme si ťa nevšíma", "supreme", null, null);
        r.server(srv -> SupremeMenu.open(ReviewCapture.player(srv)));
        r.until("okno", mc -> mc.screen != null);
        r.waitTicks(15);
        r.shot("supreme/okno_pokoj", "Okno pred hranicou majetku", "supreme", null, null);
        r.client("zavrieť", mc -> mc.player.closeContainer());
        r.server(srv -> SupremeService.call(ReviewCapture.player(srv)));
        r.waitTicks(75);
        r.shot("supreme/nevsima", "Mora k nemu nedoletí", "supreme", null, null);
        r.waitTicks(80);
        r.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            Supreme s = SupremeService.supreme(srv);
            s.wake(new Omens(srv, p.getUUID()), Supreme.Rules.DEFAULT, new Random(3));
            s.voices.clear();
            SupremeService.call(p);
        });
        r.film("zvolanie", 105);
        r.until("okno cieľa", mc -> mc.screen != null);
        r.waitTicks(15);
        r.shot("supreme/okno_ponuka", "Čo chce", "supreme", null, null);
        r.server(srv -> SupremeService.answer(ReviewCapture.player(srv), SupremeMenu.Action.TAKE, 0));
        r.client("zavrieť", mc -> mc.player.closeContainer());
        r.waitTicks(10);
        r.shot("supreme/pred_tebou", "Supreme na Dvore očami hráča", "supreme", null, null);
        view(r, CameraType.THIRD_PERSON_BACK, false);
        r.client("pohľad", mc -> mc.player.setXRot(-10));
        r.waitTicks(10);
        r.shot("supreme/dvor", "Supreme na Dvore", "supreme", null, null);
        view(r, CameraType.FIRST_PERSON, true);
        r.server(srv -> {
            Supreme s = SupremeService.supreme(srv);
            s.trust = 34;
            s.asleep = Supreme.AUTHORITY;
            s.goal.now = s.goal.from + (s.goal.to - s.goal.from) / 2;
            SupremeMenu.open(ReviewCapture.player(srv));
        });
        r.until("okno", mc -> mc.screen != null);
        r.waitTicks(15);
        r.shot("supreme/okno_ciel", "Rozbehnutý cieľ, Autorita spí", "supreme", null, null);
        r.client("zavrieť", mc -> mc.player.closeContainer());
        r.command("execute in realms_elite:astral run tp @a 0.5 124.5 -16 0 -8");
        r.waitTicks(60);
        r.shot("supreme/okno_mora", "Okno s morou: ľavé krídlo zhaslo", "supreme", null, null);
        // Cudzí človek vo svete.
        r.command("execute in minecraft:overworld run tp @a 400.5 -60 400.5 0 4", "execute in minecraft:overworld run summon minecraft:villager 400.5 -60 403.6 {Rotation:[180f,0f]}");
        r.until("svet", mc -> mc.level != null && mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD && mc.screen == null);
        r.waitTicks(60);
        r.server(srv -> SupremeService.supreme(srv).say("supreme.voice.half"));
        r.waitTicks(45);
        r.shot("supreme/cudzinec", "Hovorí ústami cudzieho človeka", "supreme", null, null);
    }
}
