package sk.realms.governance.world;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.economy.guide.Guide;
import sk.realms.governance.core.State;

/** Kapitola sprievodcu: od štátneho stola po voľby. */
public final class GovGuide {
    private GovGuide() {
    }

    public static void register() {
        Guide.add(new Guide.Chapter("realms_governance.guide", List.of(
                Guide.step("found", mine(s -> true)),
                Guide.tip("charter"),
                Guide.step("tax", mine(s -> s.taxes.values().stream().anyMatch(v -> v > 0))).at(GovGuide::desk).opens(GovGuide::finance),
                Guide.tip("budget"),
                Guide.step("seat", seated()).at(GovGuide::desk),
                Guide.tip("town"),
                Guide.tip("vote"),
                Guide.tip("canvass"),
                Guide.tip("world"))).after(p -> mine(s -> true).test(p) || sk.realms.economy.world.EconomyService.account(p).balance() >= 1000 || townPays(p)));
        sk.realms.economy.world.HubService.add(new sk.realms.economy.world.HubService.Entry("realms_governance.hub",
                p -> { var realm = GovService.realm(p.level().getServer()); return realm.ofHead(p.getUUID()) != null || realm.states.stream().anyMatch(s -> s.founder.equals(p.getUUID())); }, GovService::openSeal));
    }

    /** Vklad zaplatí pokladnica hráčovej osady. */
    private static boolean townPays(ServerPlayer p) {
        var purse = sk.realms.governance.api.GovernanceApi.purse();
        if (purse == null) return false;
        var server = p.level().getServer();
        String account = purse.account(server, p.getUUID());
        var ledger = sk.realms.economy.world.EconomyService.state(server).ledger();
        return account != null && ledger.hasAccount(account) && ledger.balance(account) >= sk.realms.governance.config.GovernanceConfig.foundingDeposit();
    }

    /** Štátny stôl štátu, ktorého je hráč hlavou. */
    private static net.minecraft.core.BlockPos desk(ServerPlayer p) {
        State s = GovService.realm(p.level().getServer()).ofHead(p.getUUID());
        return s == null || p.level().dimension() != net.minecraft.world.level.Level.OVERWORLD ? null : new net.minecraft.core.BlockPos(s.x, s.y, s.z);
    }

    private static void finance(ServerPlayer p) {
        State s = GovService.realm(p.level().getServer()).ofHead(p.getUUID());
        if (s != null) sk.realms.governance.menu.GovMenu.open(p, sk.realms.governance.menu.Place.SEAL, s.id, null, sk.realms.governance.menu.Window.FINANCE);
    }

    /** Štátny dom už stojí. */
    private static Predicate<ServerPlayer> seated() {
        return p -> {
            State s = GovService.realm(p.level().getServer()).ofHead(p.getUUID());
            return s != null && StateHouse.of(p.level().getServer(), s).stream().anyMatch(sk.realms.economy.world.VenueData.Site::done);
        };
    }

    private static Predicate<ServerPlayer> mine(Predicate<State> test) {
        return p -> GovService.realm(p.level().getServer()).states.stream().anyMatch(s -> p.getUUID().equals(s.head) && test.test(s));
    }
}
