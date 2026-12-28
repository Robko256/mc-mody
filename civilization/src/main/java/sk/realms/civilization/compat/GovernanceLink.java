package sk.realms.civilization.compat;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import sk.realms.civilization.api.CivilizationApi;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.governance.api.GovernanceApi;

/**
 * Prepojenie s Governance: osady na území štátu mu dajú obyvateľov, spokojnosť a daň zo miezd, vysoká daň zasa mrzí ľudí
 * v osade. Trieda sa načíta, len keď je Governance v hre.
 */
public final class GovernanceLink {
    /** Daň do tejto výšky ľudia berú ako samozrejmosť; za každé ďalšie tri percentá klesne spokojnosť o bod. */
    private static final int FAIR = 10;

    private GovernanceLink() {
    }

    public static void init() {
        GovernanceApi.setPopulationSource((server, state) -> people(server, state).size());
        GovernanceApi.setMoodSource((server, state) -> (int) people(server, state).stream().mapToInt(c -> c.mood).average().orElse(-1));
        CivilizationApi.setTaxes((server, s, account, wages, collected) -> GovernanceApi.stateAt(server, s.center()).map(x -> {
            int rate = GovernanceApi.incomeTax(server, x.id());
            return new CivilizationApi.Tax(x.name(), rate, GovernanceApi.townTax(server, x.id(), account, wages, collected));
        }).orElse(null));
        CivilizationApi.setMood(CivilizationApi.MoodFrom.LAW, (server, person) -> {
            Optional<GovernanceApi.StateInfo> x = CivilizationApi.settlement(server, person.settlement()).flatMap(s -> GovernanceApi.stateAt(server, s.center()));
            return x.map(i -> GovernanceApi.care(server, i.id()) - Math.max(0, (GovernanceApi.incomeTax(server, i.id()) - FAIR) / 3)).orElse(0);
        });
        // Štát posiela sídlam s účtom ich diel rozpočtu a sídlo si ho zapíše do príjmov.
        GovernanceApi.setTownSource((server, state) -> {
            var civ = CivilizationService.state(server);
            List<GovernanceApi.Town> out = new ArrayList<>();
            for (Settlement s : civ.settlements()) {
                if (!s.budget().open || GovernanceApi.stateAt(server, s.center()).filter(x -> x.id().equals(state.id())).isEmpty()) continue;
                out.add(new GovernanceApi.Town(sk.realms.civilization.core.Purses.treasury(s), civ.citizensOf(s).size()));
            }
            return out;
        });
        CivilizationApi.setPolitics((server, s, person) -> GovernanceApi.stateAt(server, s.center()).filter(x -> GovernanceApi.seat(server, x.id(), person)).map(GovernanceApi.StateInfo::name).orElse(null));
        CivilizationApi.setGrants(GovernanceApi::takeGrant);
        // Vklad pri založení štátu smie zaplatiť pokladnica hráčovej osady (najbohatšej, ak ich má viac).
        GovernanceApi.setPurse((server, player) -> {
            var ledger = sk.realms.economy.world.EconomyService.state(server).ledger();
            String best = null;
            for (Settlement s : CivilizationService.state(server).settlements()) {
                if (!s.budget().open || !player.equals(s.owner())) continue;
                String account = sk.realms.civilization.core.Purses.treasury(s);
                if (ledger.hasAccount(account) && (best == null || ledger.balance(account) > ledger.balance(best))) best = account;
            }
            return best;
        });
    }

    private static List<Citizen> people(MinecraftServer server, GovernanceApi.StateInfo state) {
        var civ = CivilizationService.state(server);
        List<Citizen> out = new ArrayList<>();
        for (Settlement s : civ.settlements()) if (GovernanceApi.stateAt(server, s.center()).filter(x -> x.id().equals(state.id())).isPresent()) out.addAll(civ.citizensOf(s));
        return out;
    }
}
