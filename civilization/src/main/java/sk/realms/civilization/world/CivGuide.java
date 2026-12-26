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
                Guide.step("stock", (p) -> mine(s -> !s.stock().lines().isEmpty()).test(p) || built("house").test(p)).at(CivGuide::hall),
                Guide.step("house", built("house")).at(CivGuide::hall).opens(CivilizationService::openChronicle),
                Guide.step("food", built("farm").or(built("kitchen")).or(built("forester"))).at(CivGuide::hall).opens(CivilizationService::openChronicle),
                Guide.step("people", mine(s -> s.citizens().size() >= 8)).opens(CivilizationService::openChronicle),
                Guide.tip("money"),
                Guide.tip("rooms"),
                Guide.tip("street"),
                Guide.tip("witness"),
                Guide.tip("wanted"),
                Guide.tip("leisure"),
                Guide.tip("birds"))));
        sk.realms.economy.world.HubService.add(new sk.realms.economy.world.HubService.Entry("realms_civilization.hub", mine(s -> true), CivilizationService::openChronicle));
        sk.realms.economy.world.HubService.notes((p, notes) -> CivilizationService.state(p.level().getServer()).ownedBy(p.getUUID()).ifPresent(s ->
                notes.put("realms_civilization.hub#realms_civilization.tab.citizens", "realms_civilization.hub.note.people|" + s.citizens().size())));
    }

    /** Radnica hlavného sídla hráča, ak je v tom istom svete. */
    private static net.minecraft.core.BlockPos hall(ServerPlayer p) {
        if (p.level().dimension() != net.minecraft.world.level.Level.OVERWORLD) return null;
        return CivilizationService.state(p.level().getServer()).ownedBy(p.getUUID()).map(s -> s.hall()).orElse(null);
    }

    private static Predicate<ServerPlayer> mine(Predicate<sk.realms.civilization.core.Settlement> test) {
        return p -> CivilizationService.state(p.level().getServer()).realm(p.getUUID()).stream().anyMatch(test);
    }

    private static Predicate<ServerPlayer> built(String kind) {
        return p -> CivilizationApi.settlements(p.level().getServer()).stream()
                .anyMatch(s -> p.getUUID().equals(s.owner()) && !CivilizationApi.buildings(p.level().getServer(), s.id(), kind).isEmpty());
    }
}
