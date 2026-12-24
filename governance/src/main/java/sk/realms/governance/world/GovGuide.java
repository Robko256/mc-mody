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
                Guide.tip("tax"),
                Guide.tip("budget"),
                Guide.tip("vote"),
                Guide.tip("world"))));
    }

    private static Predicate<ServerPlayer> mine(Predicate<State> test) {
        return p -> GovService.realm(p.level().getServer()).states.stream().anyMatch(s -> p.getUUID().equals(s.head) && test.test(s));
    }
}
