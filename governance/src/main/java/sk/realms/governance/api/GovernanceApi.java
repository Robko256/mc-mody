package sk.realms.governance.api;

import java.util.Optional;
import java.util.UUID;
import java.util.function.ToIntBiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;
import sk.realms.governance.core.Constitution;
import sk.realms.governance.core.State;
import sk.realms.governance.world.GovService;

/** Verejné rozhranie Governance pre ostatné mody. Iné mody nečítajú uložené dáta priamo. Volať len na serveri. */
public final class GovernanceApi {
    private static @Nullable ToIntBiFunction<MinecraftServer, StateInfo> population;

    private GovernanceApi() {
    }

    /** {@code account} je účet štátnej pokladnice v účtovnej knihe Economy. */
    public record StateInfo(UUID id, String name, UUID head, BlockPos seat, int radius, String account, Constitution constitution) {
    }

    /** Štát, na ktorého území leží blok (len Svet). */
    public static Optional<StateInfo> stateAt(MinecraftServer server, BlockPos pos) {
        return Optional.ofNullable(GovService.realm(server).at(pos.getX(), pos.getZ())).map(GovernanceApi::info);
    }

    public static Optional<StateInfo> state(MinecraftServer server, UUID id) { return Optional.ofNullable(GovService.realm(server).byId(id)).map(GovernanceApi::info); }

    /** Civilization tadiaľto dodá skutočný počet obyvateľov územia; bez nej sa ráta z domácností mesta Economy. */
    public static void setPopulationSource(@Nullable ToIntBiFunction<MinecraftServer, StateInfo> source) { population = source; }

    public static @Nullable ToIntBiFunction<MinecraftServer, StateInfo> populationSource() { return population; }

    public static StateInfo info(State s) { return new StateInfo(s.id, s.name, s.head, new BlockPos(s.x, s.y, s.z), s.radius, s.account(), s.constitution.copy()); }
}
