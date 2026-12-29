package sk.realms.civilization.world;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.civilization.api.CivilizationApi;
import sk.realms.economy.guide.Guide;
import sk.realms.economy.world.RivalService;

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
                Guide.tip("lives"),
                Guide.tip("rumors"),
                Guide.tip("returns"),
                Guide.tip("secrets"),
                Guide.tip("leisure"),
                Guide.tip("birds"))));
        Guide.add(new Guide.Chapter("realms_civilization.town", List.of(
                Guide.step("rival", (p) -> FirstTown.street(server(p)) == null || seen(p)).at(CivGuide::rival),
                Guide.step("open", (p) -> FirstTown.street(server(p)) == null || RivalService.shopOf(server(p), p.getUUID().toString()) != null).at(CivGuide::shop),
                Guide.step("price", (p) -> FirstTown.street(server(p)) == null || RivalService.priced(server(p), p.getUUID().toString())).at(CivGuide::shop),
                Guide.step("beat", (p) -> FirstTown.street(server(p)) == null || RivalService.beaten(server(p), p.getUUID().toString())).at(CivGuide::shop),
                Guide.tip("build"))));
        // Tajný príbeh (docs/civilization/41): vidí ho len ten, koho sa týka, a až keď sa začne.
        Guide.add(new Guide.Chapter(TaleService.CHAPTER, List.of(
                Guide.step("table", told(sk.realms.civilization.core.Tale.Stage.FED)).at(p -> TaleService.guide(server(p), "plate")),
                Guide.step("look", (p) -> told(sk.realms.civilization.core.Tale.Stage.KEY).test(p) || TaleService.of(server(p)).ready()).at(p -> TaleService.guide(server(p), "clue")),
                Guide.step("ask", told(sk.realms.civilization.core.Tale.Stage.KEY)).at(p -> TaleService.guide(server(p), "etela")),
                Guide.step("room", told(sk.realms.civilization.core.Tale.Stage.TRUTH)).at(p -> TaleService.guide(server(p), "drawing")),
                Guide.step("choose", told(sk.realms.civilization.core.Tale.Stage.RETURNED)).at(p -> TaleService.guide(server(p), "etela")),
                Guide.step("quiet", p -> told(sk.realms.civilization.core.Tale.Stage.RETURNED).test(p) && !TaleService.silent()))).after(told(sk.realms.civilization.core.Tale.Stage.INVITED)));
        Guide.secret(TaleService.CHAPTER);
        sk.realms.economy.world.HubService.add(new sk.realms.economy.world.HubService.Entry("realms_civilization.hub", mine(s -> true), CivilizationService::openChronicle));
        sk.realms.economy.world.HubService.notes((p, notes) -> CivilizationService.state(p.level().getServer()).ownedBy(p.getUUID()).ifPresent(s ->
                notes.put("realms_civilization.hub#realms_civilization.tab.citizens", "realms_civilization.hub.note.people|" + s.citizens().size())));
    }

    private static Predicate<ServerPlayer> told(sk.realms.civilization.core.Tale.Stage at) {
        return p -> {
            var t = TaleService.of(server(p));
            return t != null && TaleService.hero(server(p), p.getUUID()) && t.stage != sk.realms.civilization.core.Tale.Stage.LOST && t.stage.compareTo(at) >= 0;
        };
    }

    private static net.minecraft.server.MinecraftServer server(ServerPlayer p) { return p.level().getServer(); }

    private static net.minecraft.core.BlockPos rival(ServerPlayer p) {
        String company = RivalService.rivalOf(server(p), p.getUUID().toString());
        return company == null || p.level().dimension() != net.minecraft.world.level.Level.OVERWORLD ? null : RivalService.door(server(p), company);
    }

    /** Podnik hráča; kým žiadny nemá, voľná budova presne oproti konkurentovi. */
    private static net.minecraft.core.BlockPos shop(ServerPlayer p) {
        if (p.level().dimension() != net.minecraft.world.level.Level.OVERWORLD) return null;
        String mine = RivalService.shopOf(server(p), p.getUUID().toString());
        var door = mine == null ? null : RivalService.door(server(p), mine);
        return door != null ? door : mine == null ? FirstTown.vacant(server(p)) : null;
    }

    /** Hráč už pri konkurentovej tabuli stál; pamätá si to on, nie svet. */
    private static boolean seen(ServerPlayer p) {
        String key = "realms_rival_seen";
        var kept = p.getPersistentData().getCompoundOrEmpty(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        if (kept.contains(key)) return true;
        var at = rival(p);
        if (at == null || !at.closerToCenterThan(p.position(), 6)) return false;
        kept.putBoolean(key, true);
        p.getPersistentData().put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG, kept);
        return true;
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
