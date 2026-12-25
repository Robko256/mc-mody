package sk.realms.elite.phantom;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.economy.guide.Guide;
import sk.realms.economy.world.HubService;
import sk.realms.elite.phantom.Phantom.Power;

/** Kapitola sprievodcu a položka hlavného menu; vidí ich len Prízrak. */
public final class PhantomGuide {
    private PhantomGuide() {
    }

    private static Predicate<ServerPlayer> mine(Predicate<Phantom> test) { return p -> PhantomService.is(p) && test.test(PhantomService.phantom(p.level().getServer())); }

    private static Predicate<ServerPlayer> used(Power p) { return mine(d -> (d.used & 1 << p.ordinal()) != 0); }

    public static void register() {
        Guide.add(new Guide.Chapter("realms_elite.phantom.guide", List.of(
                Guide.step("face", used(Power.FACE)),
                Guide.step("speak", mine(d -> d.spoke)),
                Guide.step("steal", used(Power.STEAL)),
                Guide.step("decoys", used(Power.DECOYS)),
                Guide.step("wall", used(Power.WALL)),
                Guide.step("army", used(Power.ARMY)),
                Guide.tip("truth"),
                Guide.tip("undone"))).after(PhantomService::is));
        Guide.secret("realms_elite.phantom.guide");
        HubService.secret("realms_elite.phantom.hub");
        HubService.add(new HubService.Entry("realms_elite.phantom.hub", PhantomService::is, PhantomMenu::open));
    }
}
