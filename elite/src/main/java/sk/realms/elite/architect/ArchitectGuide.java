package sk.realms.elite.architect;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.economy.guide.Guide;
import sk.realms.economy.world.HubService;
import sk.realms.elite.architect.Architect.Power;

/** Kapitola sprievodcu pre Architekta mysle a jeho okno v hlavnom menu. Vidí ich len on. */
public final class ArchitectGuide {
    private ArchitectGuide() {
    }

    private static Predicate<ServerPlayer> mine(Predicate<Architect> test) { return p -> ArchitectService.is(p) && test.test(ArchitectService.architect(p.level().getServer())); }

    private static Predicate<ServerPlayer> used(Power p) { return mine(a -> (a.used & 1 << p.ordinal()) != 0); }

    public static void register() {
        Guide.add(new Guide.Chapter("realms_elite.architect.guide", List.of(
                Guide.step("head", used(Power.HEAD)),
                Guide.step("change", mine(a -> a.changed)),
                Guide.step("dream", used(Power.DREAM)),
                Guide.step("order", used(Power.ORDER)),
                Guide.step("strike", used(Power.STRIKE)),
                Guide.tip("resist"),
                Guide.tip("limits"))).after(ArchitectService::is));
        Guide.secret("realms_elite.architect.guide");
        HubService.secret("realms_elite.architect.hub");
        HubService.add(new HubService.Entry("realms_elite.architect.hub", ArchitectService::is, ArchitectMenu::open));
    }
}
