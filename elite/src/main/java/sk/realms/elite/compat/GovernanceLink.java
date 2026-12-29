package sk.realms.elite.compat;

import net.minecraft.server.MinecraftServer;
import sk.realms.elite.world.Influence;
import sk.realms.governance.api.GovernanceApi;

import java.util.List;

/** Most do Governance: otvorené návrhy štátu a zásah do hlasovania. Načíta sa len vtedy, keď Governance v hre je. */
public final class GovernanceLink implements Influence.Chamber {
    private GovernanceLink() {
    }

    public static void init() {
        Influence.chamber = new GovernanceLink();
        sk.realms.elite.supreme.Realms.set(new StateOmens());
    }

    @Override
    public List<Influence.Motion> open(MinecraftServer server, String state) {
        return GovernanceApi.stateNamed(server, state).map(s -> GovernanceApi.openMotions(server, s.id()).stream()
                .map(m -> new Influence.Motion(m.id(), m.kind(), m.yes(), m.needed(), m.sway())).toList()).orElse(List.of());
    }

    @Override
    public boolean sway(MinecraftServer server, String state, int motion, boolean yes) {
        return GovernanceApi.stateNamed(server, state).filter(s -> GovernanceApi.sway(server, s.id(), motion, yes)).isPresent();
    }

    @Override
    public int tax(MinecraftServer server, String state) { return GovernanceApi.stateNamed(server, state).map(s -> GovernanceApi.incomeTax(server, s.id())).orElse(0); }
}
