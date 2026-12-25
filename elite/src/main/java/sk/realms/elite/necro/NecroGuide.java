package sk.realms.elite.necro;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.economy.guide.Guide;
import sk.realms.economy.world.HubService;

/** Kapitola sprievodcu a položka hlavného menu; vidí ich len Nekromant. */
public final class NecroGuide {
    private NecroGuide() {
    }

    private static Predicate<ServerPlayer> mine(Predicate<Necro> test) {
        return p -> NecroService.is(p) && test.test(NecroService.necro(p.level().getServer()));
    }

    public static void register() {
        Guide.add(new Guide.Chapter("realms_elite.necro.guide", List.of(
                Guide.step("soul", mine(n -> n.taken > 0)),
                Guide.step("raise", mine(n -> n.raised > 0)),
                Guide.step("command", mine(n -> n.commanded)),
                Guide.tip("gear"),
                Guide.tip("limit"),
                Guide.tip("scythe"))).after(NecroService::is));
        Guide.secret("realms_elite.necro.guide");
        HubService.secret("realms_elite.necro.hub");
        HubService.add(new HubService.Entry("realms_elite.necro.hub", NecroService::is, NecroMenu::open));
    }
}
