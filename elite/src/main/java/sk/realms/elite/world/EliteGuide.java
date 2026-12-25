package sk.realms.elite.world;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.economy.guide.Guide;
import sk.realms.economy.world.HubService;
import sk.realms.elite.core.Order;
import sk.realms.elite.menu.EliteMenu;

/** Kapitola sprievodcu a položka hlavného menu. Vidí ich len zakladateľ, pre ostatných Elita neexistuje. */
public final class EliteGuide {
    private EliteGuide() {
    }

    private static Predicate<ServerPlayer> mine(Predicate<Order.Member> test) {
        return p -> {
            Order.Member m = EliteService.member(p);
            return EliteService.founder(p) && m != null && test.test(m);
        };
    }

    public static void register() {
        Guide.add(new Guide.Chapter("realms_elite.guide", List.of(
                Guide.step("insect", mine(m -> m.changed > 0)),
                Guide.step("cane", mine(m -> m.carried)),
                Guide.step("change", mine(m -> m.transformed)).opens(EliteMenu::open),
                Guide.tip("look"),
                Guide.step("astral", mine(m -> m.astral)).opens(EliteMenu::open),
                Guide.step("meet", mine(m -> m.met)),
                Guide.step("brood", mine(m -> m.raised)),
                Guide.step("manor", p -> EliteService.founder(p) && EliteService.order(p.level().getServer()).manor != null).opens(EliteMenu::open),
                Guide.step("world", mine(m -> m.swayed > 0)).opens(EliteMenu::open),
                Guide.step("press", mine(m -> m.inked)).opens(EliteMenu::open),
                Guide.tip("name"),
                Guide.tip("secret"))).after(EliteService::founder));
        Guide.secret("realms_elite.guide");
        HubService.secret("realms_elite.hub");
        HubService.add(new HubService.Entry("realms_elite.hub", EliteService::founder, EliteMenu::open));
    }
}
