package sk.realms.religion.compat;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import sk.realms.governance.api.GovernanceApi;

/** Štát, na ktorého území stojí kostol, a jeho otvorené hlasovania. Trieda sa načíta, len keď je Governance v hre. */
public final class StateLink {
    public record State(UUID id, String name, UUID head, List<Motion> motions, long election, List<Runner> runners) { }

    public record Runner(int party, String name) { }

    public record Motion(int id, String kind, int yes, int needed, String law) { }

    private StateLink() {
    }

    public static State at(MinecraftServer server, BlockPos pos) {
        var s = GovernanceApi.stateAt(server, pos).orElse(null);
        return s == null ? null : new State(s.id(), s.name(), s.head(), GovernanceApi.openMotions(server, s.id()).stream().map(m -> new Motion(m.id(), m.kind(), m.yes(), m.needed(), m.law())).toList(),
                GovernanceApi.electionDay(server, s.id()), GovernanceApi.runners(server, s.id()).stream().map(r -> new Runner(r.party(), r.name())).toList());
    }

    public static boolean endorse(MinecraftServer server, UUID state, int party) { return GovernanceApi.endorse(server, state, party); }

    /** Účet štátnej pokladnice, alebo {@code null}, keď štát zanikol. */
    public static String account(MinecraftServer server, String state) { return GovernanceApi.state(server, UUID.fromString(state)).map(GovernanceApi.StateInfo::account).orElse(null); }

    public static boolean sway(MinecraftServer server, UUID state, int motion, boolean yes) { return GovernanceApi.sway(server, state, motion, yes); }
}
