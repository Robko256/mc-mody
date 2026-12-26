package sk.realms.economy.invest;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.npc.NpcEconomy;
import sk.realms.economy.npc.NpcRules;

/** Nový svet od dňa 0: akcia sa otvorí až s prvým skutočným výkazom a potom nerastie sama od seba. */
class FirstPriceTest {
    @Test
    void sharesOpenNearTheirValue() {
        EconomyState state = EconomyState.fresh(300);
        NpcEconomy npc = NpcEconomy.create(NpcRules.defaults());
        npc.setRegistry(state.companies());
        InvestMarket market = new InvestMarket();
        npc.setDemandShock(s -> market.demandBps(s, 0));
        state.companies().setListed(market.listings::containsKey);
        Map<String, Long> first = new HashMap<>();
        for (long day = 0; day <= 60; day++) {
            if (day > 0) state.advanceTo(day, 7);
            npc.onNewDay(state.ledger(), state.events(), state.centralBank(), NpcRules.defaults(), day);
            market.onNewDay(new InvestMarket.Ctx(state.ledger(), state.events(), state.companies(), npc, InvestRules.DEFAULTS, state.centralBank().baseRateBps(), 0, day));
            for (Listing l : market.listings.values()) if (!l.halted) first.putIfAbsent(l.id, l.price);
        }
        assertFalse(first.isEmpty());
        double sum = 0;
        for (Listing l : market.listings.values()) if (!l.halted)
            sum += l.price / (double) first.get(l.id);

        double growth = sum / market.listings.values().stream().filter(l -> !l.halted).count();
        assertTrue(growth > 0.6 && growth < 1.5, "Burza za 60 dní: " + growth);
    }
}
