package sk.realms.civilization.world;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.civilization.api.CivilizationApi;
import sk.realms.economy.guide.Guide;

/** Kapitola sprievodcu: od radnice po mesto. Kroky sa poznajú zo stavu osady. */
public final class CivGuide {
    private CivGuide() {
    }

    public static void register() {
        Guide.add(new Guide.Chapter("realms_civilization.guide", List.of(
                Guide.step("hall", mine(s -> true)),
                Guide.step("stock", (p) -> mine(s -> !s.stock().lines().isEmpty()).test(p) || built("house").test(p)),
                Guide.step("house", built("house")),
                Guide.step("food", built("farm").or(built("kitchen")).or(built("forester"))),
                Guide.step("people", mine(s -> s.citizens().size() >= 8)),
                Guide.tip("money"))));
    }

    private static Predicate<ServerPlayer> mine(Predicate<sk.realms.civilization.core.Settlement> test) {
        return p -> CivilizationService.state(p.level().getServer()).realm(p.getUUID()).stream().anyMatch(test);
    }

    private static Predicate<ServerPlayer> built(String kind) {
        return p -> CivilizationApi.settlements(p.level().getServer()).stream()
                .anyMatch(s -> p.getUUID().equals(s.owner()) && !CivilizationApi.buildings(p.level().getServer(), s.id(), kind).isEmpty());
    }
}
