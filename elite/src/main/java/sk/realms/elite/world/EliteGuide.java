package sk.realms.elite.world;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.economy.guide.Guide;
import sk.realms.economy.world.HubService;
import sk.realms.elite.core.Order;
import sk.realms.elite.menu.EliteMenu;
import sk.realms.elite.reign.ReignMenu;
import sk.realms.elite.supreme.SupremeMenu;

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

    private static Predicate<ServerPlayer> reign(Predicate<sk.realms.elite.core.Reign> test) { return p -> EliteService.founder(p) && test.test(sk.realms.elite.reign.ReignService.reign(p.level().getServer())); }

    private static Predicate<ServerPlayer> supreme(Predicate<sk.realms.elite.core.Supreme> test) { return p -> EliteService.founder(p) && test.test(sk.realms.elite.supreme.SupremeService.supreme(p.level().getServer())); }

    public static void register() {
        Guide.add(new Guide.Chapter("realms_elite.guide", List.of(
                Guide.step("change", mine(m -> m.transformed)).opens(EliteMenu::open),
                Guide.step("insect", mine(m -> m.changed > 0)),
                Guide.step("cane", mine(m -> m.carried)),
                Guide.tip("look"),
                Guide.step("astral", mine(m -> m.astral)).opens(EliteMenu::open),
                Guide.step("meet", mine(m -> m.met)),
                Guide.step("glide", reign(r -> r.glided)),
                Guide.step("offer", reign(r -> r.offered)).opens(ReignMenu::open),
                Guide.step("order", reign(r -> r.ordered)).opens(ReignMenu::open),
                Guide.step("drive", reign(r -> r.driven)).opens(ReignMenu::open),
                Guide.step("might", reign(r -> r.flock.used)),
                Guide.step("fly", reign(r -> r.flown)),
                Guide.step("fan", reign(r -> r.flock.warded)),
                Guide.step("senti", reign(r -> r.created)),
                Guide.step("snap", reign(r -> r.flock.snapped)),
                Guide.step("doom", reign(r -> r.flock.doomed)),
                Guide.step("direct", reign(r -> r.flock.direct)),
                Guide.step("wheel", reign(r -> r.flock.wheeled)),
                Guide.step("step", reign(r -> r.stepped)),
                Guide.step("project", reign(r -> r.projected)).opens(ReignMenu::open),
                Guide.tip("supreme_quiet"),
                Guide.step("supreme_call", supreme(s -> s.called)),
                Guide.step("supreme_goal", supreme(s -> s.taken)).opens(SupremeMenu::open),
                Guide.tip("medicine"),
                Guide.tip("peacock"),
                Guide.tip("anchor"),
                Guide.tip("ruins"),
                Guide.step("manor", p -> EliteService.founder(p) && EliteService.order(p.level().getServer()).manor != null).opens(EliteMenu::open),
                Guide.step("world", mine(m -> m.swayed > 0)).opens(EliteMenu::open),
                Guide.step("press", mine(m -> m.inked)).opens(EliteMenu::open),
                Guide.tip("seekers"),
                Guide.tip("name"),
                Guide.tip("secret"))).after(EliteService::founder));
        Guide.secret("realms_elite.guide");
        HubService.secret("realms_elite.hub");
        HubService.secret("realms_elite.hub.reign");
        HubService.add(new HubService.Entry("realms_elite.hub.reign", EliteService::acting, ReignMenu::open));
        HubService.secret("realms_elite.supreme.hub");
        HubService.add(new HubService.Entry("realms_elite.supreme.hub", SupremeMenu::known, SupremeMenu::open));
        HubService.add(new HubService.Entry("realms_elite.hub", EliteService::founder, EliteMenu::open));
        HubService.notes((p, notes) -> {
            if (!EliteService.founder(p)) return;
            var r = sk.realms.elite.reign.ReignService.reign(p.level().getServer());
            notes.put("realms_elite.hub#realms_elite.screen.tab.cane", "realms_elite.hub.note.moths|" + EliteService.member(p).cane.size());
            notes.put("realms_elite.hub.reign#realms_elite.reign.tab.servants", "realms_elite.hub.note.agents|" + r.servants.stream().filter(s -> s.akuma > 0).count());
            notes.put("realms_elite.hub.reign#realms_elite.reign.tab.senti", "realms_elite.hub.note.agents|" + r.servants.stream().filter(s -> s.senti > 0).count());
        });
    }
}
