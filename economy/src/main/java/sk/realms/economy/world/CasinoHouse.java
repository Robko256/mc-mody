package sk.realms.economy.world;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.casino.CasinoState;
import sk.realms.economy.core.Ledger;

/** Chrám Fortúny: stavia ho systém budov, platí zakladateľ zo svojho účtu (docs/economy/59). Vo svete je najviac jeden. */
public final class CasinoHouse implements VenueSponsor {
    public static final String KIND = "casino", PLAN = "kasino1", BUILDER = KIND + ":house";

    private CasinoHouse() {
    }

    public static void register() { ALL.put(KIND, new CasinoHouse()); }

    public static VenueData.@Nullable Site site(MinecraftServer server) {
        var all = VenueData.get(server).of(BUILDER);
        return all.isEmpty() ? null : all.getLast();
    }

    /** Dá zakladateľovi stavebný plán; miesto si vyberie obrysom ako pri budove firmy. */
    static EconomyService.Outcome plan(ServerPlayer p) {
        if (!CasinoService.founder(p)) return CasinoService.no(sk.realms.economy.casino.CasinoBook.No.NOT_FOUNDER);
        if (site(p.level().getServer()) != null) return new EconomyService.Outcome(false, "realms_economy.casino.no.standing", 0, 0);
        CasinoState s = CasinoService.state(p.level().getServer());
        s.founder = p.getUUID().toString();
        CasinoService.dirty(p.level().getServer());
        return VenueSite.givePlan(p, ALL.get(KIND), BUILDER, Component.translatable("realms_economy.casino.name").getString(), PLAN);
    }

    @Override public boolean may(ServerPlayer p, String id) { return CasinoService.founder(p); }

    @Override
    public @Nullable String account(MinecraftServer server, String id) {
        String who = CasinoService.state(server).founder;
        return who.isEmpty() ? null : Ledger.playerAccountId(java.util.UUID.fromString(who));
    }

    @Override
    public @Nullable Component problem(ServerLevel level, String id, BoundingBox lot) {
        return site(level.getServer()) == null ? null : Component.translatable("realms_economy.casino.no.standing");
    }

    /** Hotový chrám otvorí kasíno (stavba dokončená alebo postavená naraz pri kontrole). */
    public static void finish(ServerLevel level, VenueData.Site site) { ALL.get(KIND).built(level, BUILDER, site); }

    @Override
    public void built(ServerLevel level, String id, VenueData.Site site) {
        site.access.hours = VenueData.Access.ALWAYS;
        CasinoService.founded(level.getServer());
        BlockPos.betweenClosedStream(site.lot()).forEach(q -> CasinoService.gate(level, q, level.getBlockState(q)));
    }
}
