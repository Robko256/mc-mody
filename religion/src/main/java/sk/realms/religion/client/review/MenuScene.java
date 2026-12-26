package sk.realms.religion.client.review;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.economy.client.HubScreen;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.menu.HubMenu;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.GuideTrack;
import sk.realms.elite.world.EliteService;
import sk.realms.governance.core.Constitution;
import sk.realms.governance.core.Flag;
import sk.realms.governance.core.Form;
import sk.realms.governance.world.GovService;
import sk.realms.religion.world.CultService;

/** Hlavné menu so všetkými modmi naraz: hra s pásom hore, každá časť menu a okná otvorené z dlaždíc skutočným klikom (REVIEW_SCENE=menu). */
final class MenuScene {
    private final ReviewCapture c;

    MenuScene(ReviewCapture c) { this.c = c; }

    void script() {
        BlockPos hall = new BlockPos(300, -60, 300);
        c.command("gamemode creative @a", "tp @a 300.5 -60 306.5 180 5", "time set 5000");
        c.waitTicks(60);
        c.client("obraz", mc -> mc.options.hideGui = false);
        c.waitTicks(10);
        play("hra_prvy_krok", "Hra: jeden krok hore vľavo, peniaze vpravo");
        c.command("setblock 300 -60 300 realms_civilization:town_hall[facing=south]", "setblock 303 -60 300 realms_civilization:warehouse[facing=south]");
        c.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            var eco = EconomyService.state(srv);
            String account = EconomyService.account(p).id();
            long day = EconomyService.day(srv);
            eco.ledger().transfer(TxType.NPC_SEED, Ledger.ISSUANCE, account, 180_000, "review", null, day, 0);
            Object[][] firms = {{"Pekáreň U mlyna", CompanyType.BAKERY}, {"Dielňa Kováč", CompanyType.WORKSHOP}};
            for (Object[] f : firms) eco.companies().found(new FoundingRequest((String) f[0], (CompanyType) f[1], LegalForm.SINGLE_MEMBER_LLC, OwnerKind.PLAYER, p.getUUID().toString(), account, 30_000, "city", "city", "menu-" + f[0]), day, 0);
            Settlement s = CivilizationService.found(p, hall, 48);
            for (int skin = 0; skin < 6; skin++) CivilizationService.devAddCitizen(srv, s, skin * 2 % 11, Role.SETTLER);
            var realm = GovService.realm(srv);
            var state = realm.found(p.getUUID(), p.getGameProfile().name(), "Horné Kráľovstvo", Constitution.of(Form.CONSTITUTIONAL_MONARCHY), Flag.of(Flag.Layout.CHEVRON, 2, 0, 1, Flag.Emblem.CROWN, 4), 300, -60, 300, 48, 60, day);
            eco.ledger().openAccount(state.account(), AccountKind.CITY, p.getUUID().toString(), state.name, day);
            EliteService.appoint(p);
            ReviewCapture.check(CultService.found(p));
        });
        c.waitTicks(40);
        c.command("tp @a 291.5 -58 309.5 -140 12");
        play("hra", "Hra so všetkým: krok a peniaze");
        menu();
        c.guiMenu("questy", "Questy: ďalší krok, cesty a pripnuté stránky");
        for (String part : List.of(HubScreen.GUIDE, HubScreen.FIRMS, HubScreen.MONEY, "settlement", "state", "elite", "cult")) {
            hub(s -> s.open(part));
            c.guiMenu(part, "Časť " + part);
        }
        hub(s -> s.page(HubScreen.ADVICE));
        c.guiMenu("rady", "Rady");
        hub(s -> s.pickTrend(0, 0));
        c.guiMenu("trh", "Trh");
        for (String part : List.of(HubScreen.MONEY, HubScreen.FIRMS, "settlement", "elite")) {
            hub(s -> s.open(part));
            click(1, 1);
            c.waitTicks(10);
        }
        hub(s -> s.open(HubScreen.QUESTS));
        c.guiMenu("pripnute", "Pripnuté stránky dole");
        for (String part : List.of(HubScreen.MONEY, HubScreen.FIRMS, "settlement", "state", "elite", "cult")) {
            menu();
            hub(s -> s.open(part));
            c.waitTicks(4);
            click(1, 0);
            c.until("okno z menu", mc -> mc.screen != null && !(mc.screen instanceof HubScreen));
            c.waitTicks(20);
            c.guiMenu("okno_" + part, "Okno otvorené z časti " + part);
        }
        c.server(srv -> GuideTrack.hide(ReviewCapture.player(srv), true));
        c.client("zavrieť", mc -> mc.player.closeContainer());
        play("hra_bez_sprievodcu", "Sprievodca vypnutý, peniaze ostávajú");
    }

    private void play(String name, String title) {
        c.waitTicks(20);
        c.guiMenu(name, title);
    }

    /** Skutočný klik do stredu {@code i}-tej dlaždice; {@code button} 1 = pravé tlačidlo. */
    private void click(int i, int button) {
        c.client("klik", mc -> {
            double[] at = ((HubScreen) mc.screen).spot(i);
            mc.screen.mouseClicked(new MouseButtonEvent(at[0], at[1], new MouseButtonInfo(button, 0)), false);
        });
    }

    private void menu() {
        c.server(srv -> HubMenu.open(ReviewCapture.player(srv)));
        c.until("menu", mc -> mc.screen instanceof HubScreen s && s.getMenu().view() != null);
        c.waitTicks(10);
    }

    private void hub(Consumer<HubScreen> action) {
        c.client("menu", mc -> action.accept((HubScreen) mc.screen));
        c.waitTicks(6);
    }
}
