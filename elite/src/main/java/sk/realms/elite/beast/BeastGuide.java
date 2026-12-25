package sk.realms.elite.beast;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.economy.guide.Guide;
import sk.realms.economy.world.HubService;
import sk.realms.elite.beast.Beastlord.Power;

/** Kapitola sprievodcu pre Vládcu svorky a jeho okno v hlavnom menu. Vidí ich len on. */
public final class BeastGuide {
    private BeastGuide() {
    }

    private static Predicate<ServerPlayer> mine(Predicate<Beastlord> test) { return p -> BeastService.is(p) && test.test(BeastService.record(p.level().getServer())); }

    private static Predicate<ServerPlayer> used(Power p) { return mine(b -> (b.used & 1 << p.ordinal()) != 0); }

    public static void register() {
        Guide.add(new Guide.Chapter("realms_elite.beast.guide", List.of(
                Guide.step("alpha", used(Power.ALPHA)),
                Guide.step("bond", mine(b -> b.joined > 0)),
                Guide.step("order", used(Power.ORDER)),
                Guide.step("gate", used(Power.GATE)),
                Guide.step("eyes", used(Power.EYES)),
                Guide.step("ride", mine(b -> b.rode)),
                Guide.step("aspect", used(Power.ASPECT)),
                Guide.tip("death"),
                Guide.tip("limits"))).after(BeastService::is));
        Guide.secret("realms_elite.beast.guide");
        HubService.secret("realms_elite.beast.hub");
        HubService.add(new HubService.Entry("realms_elite.beast.hub", BeastService::is, BeastMenu::open));
    }
}
