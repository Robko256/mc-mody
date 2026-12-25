package sk.realms.elite.dimen;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.economy.guide.Guide;
import sk.realms.economy.world.HubService;
import sk.realms.elite.dimen.Dimen.Power;

/** Kapitola sprievodcu a položka hlavného menu; vidí ich len Dimenzionista. */
public final class DimenGuide {
    private DimenGuide() {
    }

    private static Predicate<ServerPlayer> mine(Predicate<Dimen> test) { return p -> DimenService.is(p) && test.test(DimenService.dimen(p.level().getServer())); }

    private static boolean used(Dimen d, Power p) { return (d.used & 1 << p.ordinal()) != 0; }

    public static void register() {
        Guide.add(new Guide.Chapter("realms_elite.dimen.guide", List.of(
                Guide.step("blink", mine(d -> used(d, Power.BLINK))),
                Guide.step("wheel", mine(d -> (d.used & ~(1 << Power.BLINK.ordinal())) != 0)),
                Guide.step("gate", mine(d -> d.gates.stream().anyMatch(g -> g.b != null))).opens(DimenMenu::open),
                Guide.step("public", mine(d -> d.gates.stream().anyMatch(g -> g.access == Dimen.Access.PUBLIC))).opens(DimenMenu::open),
                Guide.tip("strength"),
                Guide.tip("anchor"))).after(DimenService::is));
        Guide.secret("realms_elite.dimen.guide");
        HubService.secret("realms_elite.dimen.hub");
        HubService.add(new HubService.Entry("realms_elite.dimen.hub", DimenService::is, DimenMenu::open));
    }
}
