package sk.realms.governance.world;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.world.VenueData;
import sk.realms.economy.world.VenuePlan;
import sk.realms.economy.world.VenueSite;
import sk.realms.economy.world.VenueSponsor;
import sk.realms.governance.content.GovBlock;
import sk.realms.governance.core.Realm;
import sk.realms.governance.core.State;
import sk.realms.governance.menu.Place;

/** Štátny dom: sídlo štátu so všetkými štátnymi blokmi. Stavia ho systém budov z Economy, platí štátna pokladnica (docs/governance/12). */
public final class StateHouse implements VenueSponsor {
    public static final String KIND = "state", PLAN = "statnydom1";

    private StateHouse() {
    }

    public static void register() { VenueSponsor.ALL.put(KIND, new StateHouse()); }

    public static String builder(State s) { return KIND + ":" + s.id; }

    public static long cost() { return VenuePlan.info(PLAN).price(); }

    /** Štátne domy štátu, hotové aj rozostavané. */
    public static List<VenueData.Site> of(MinecraftServer server, State s) { return VenueData.get(server).of(builder(s)); }

    /** Hlava štátu dostane stavebný plán; miesto si vyberie obrysom ako pri budove firmy. */
    static Realm.Refusal plan(ServerPlayer p, State s) {
        if (!s.isHead(p.getUUID())) return Realm.Refusal.NOT_HEAD;
        if (!of(p.level().getServer(), s).isEmpty()) return Realm.Refusal.SEAT_STANDS;
        return VenueSite.givePlan(p, ALL.get(KIND), builder(s), s.name, PLAN).ok() ? Realm.Refusal.NONE : Realm.Refusal.TREASURY;
    }

    /** Hlava štátu dá dom zbúrať; peniaze sa nevracajú a potom sa dá postaviť inde. */
    static Realm.Refusal raze(ServerPlayer p, State s) {
        if (!s.isHead(p.getUUID())) return Realm.Refusal.NOT_HEAD;
        if (!VenueSite.raze(p, builder(s)).ok()) return Realm.Refusal.NOT_FOUND;
        s.record(GovService.day(p.level().getServer()), "seat_razed");
        return Realm.Refusal.NONE;
    }

    private static @Nullable State state(MinecraftServer server, String id) {
        try {
            return GovService.realm(server).byId(UUID.fromString(id));
        } catch (IllegalArgumentException bad) {
            return null;
        }
    }

    @Override
    public boolean may(ServerPlayer p, String id) {
        State s = state(p.level().getServer(), id);
        return s != null && s.isHead(p.getUUID());
    }

    @Override
    public @Nullable String account(MinecraftServer server, String id) {
        State s = state(server, id);
        return s == null ? null : s.account();
    }

    /** Celý pozemok musí ležať na území štátu; druhý plán v batohu druhý dom nepostaví. */
    @Override
    public @Nullable Component problem(ServerLevel level, String id, BoundingBox lot) {
        State s = state(level.getServer(), id);
        if (s != null && !of(level.getServer(), s).isEmpty()) return Component.translatable("realms_governance.refusal.seat_stands");
        Realm realm = GovService.realm(level.getServer());
        for (int x : new int[] {lot.minX(), lot.maxX()}) for (int z : new int[] {lot.minZ(), lot.maxZ()}) if (s == null || realm.at(x, z) != s) return Component.translatable("realms_governance.seat.outside");
        return null;
    }

    /** Hotový dom: súd sa presťahuje k svojmu stolcu, ak ešte vlastné sídlo nemá. */
    @Override
    public void built(ServerLevel level, String id, VenueData.Site site) {
        State s = state(level.getServer(), id);
        if (s == null) return;
        s.record(GovService.day(level.getServer()), "seat");
        if (s.courtX == null) {
            BoundingBox b = site.lot();
            for (BlockPos q : BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.minY() + 2, b.maxZ())) {
                if (!(level.getBlockState(q).getBlock() instanceof GovBlock g) || g.place() != Place.COURT) continue;
                s.courtX = q.getX();
                s.courtY = q.getY();
                s.courtZ = q.getZ();
                break;
            }
        }
        GovSavedData.get(level.getServer()).setDirty();
    }
}
