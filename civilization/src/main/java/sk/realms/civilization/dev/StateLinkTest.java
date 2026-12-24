package sk.realms.civilization.dev;

import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import sk.realms.civilization.api.CivilizationApi;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.core.Budget;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Mood;
import sk.realms.civilization.core.Purses;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.InstitutionService;
import sk.realms.civilization.world.MoneyService;
import sk.realms.economy.core.AccountKind;
import sk.realms.governance.api.GovernanceApi;
import sk.realms.governance.core.Constitution;
import sk.realms.governance.core.Flag;
import sk.realms.governance.core.Form;
import sk.realms.governance.core.State;
import sk.realms.governance.core.Tax;
import sk.realms.governance.world.GovService;

/** Osada na území štátu: obyvatelia, nálada, daň zo miezd a vplyv úradu. Všetko v jednom tiku, štát po sebe upratá. */
final class StateLinkTest {
    private StateLinkTest() {
    }

    static void run(GameTestHelper h) {
        MinecraftServer server = DenGameTests.server(h);
        UUID owner = UUID.randomUUID();
        Settlement s = HookGameTests.town(h, owner, 6), out = HookGameTests.town(h, owner, 3);
        var realm = GovService.realm(server);
        long day = CivilizationService.day(server) + 1;
        State state = realm.found(owner, "Skúšobný", "Prístavná republika", Constitution.of(Form.values()[0]), new Flag(), s.center().getX(), s.center().getY(), s.center().getZ(), 200, 0, day);
        h.assertTrue(state != null, "Štát nevznikol");
        try {
            DenGameTests.ledger(h).openAccount(state.account(), AccountKind.CITY, owner.toString(), state.name, day);
            state.taxes.put(Tax.INCOME, 25);
            GovernanceApi.StateInfo info = GovernanceApi.info(state);
            for (Citizen c : WorkGameTests.state(h).citizensOf(s)) c.mood = 70;
            h.assertTrue(GovernanceApi.populationSource().applyAsInt(server, info) == 6 && GovernanceApi.moodSource().applyAsInt(server, info) == 70, "Štát nepozná osadu");
            MoneyService.open(server, s);
            DenGameTests.fund(h, Purses.treasury(s), 5_000);
            s.budget().day(day).sums.clear();
            s.budget().book(day, Budget.Flow.WAGES, 1_000);
            int rate = GovernanceApi.incomeTax(server, state.id);
            long before = DenGameTests.ledger(h).balance(state.account()), town = DenGameTests.ledger(h).balance(Purses.treasury(s));
            InstitutionService.daily(h.getLevel(), s, day);
            long paid = DenGameTests.ledger(h).balance(state.account()) - before;
            h.assertTrue(rate > 0 && paid == 1_000L * rate / 100 * 60 / 100 && town - DenGameTests.ledger(h).balance(Purses.treasury(s)) == paid, "Daň bez úradu: " + paid + " pri sadzbe " + rate);
            Citizen c = WorkGameTests.state(h).citizensOf(s).getFirst();
            h.assertTrue(rate <= 12 || c.extra.stream().anyMatch(m -> m.reason() == Mood.Reason.LAW && m.value() < 0), "Vysoká daň nikoho nemrzí");
            HookGameTests.staffed(h, s, Blueprint.Kind.OFFICE, 2);
            before += paid;
            InstitutionService.daily(h.getLevel(), s, day);
            h.assertTrue(DenGameTests.ledger(h).balance(state.account()) - before == 1_000L * rate / 100, "Úrad nevybral celú daň");
            h.assertTrue(state.fiscal.getLast().in[Tax.INCOME.ordinal()] == paid + 1_000L * rate / 100, "Rozpočet štátu daň nevidí");
            h.assertTrue(CivilizationApi.taxes().collect(server, CivilizationApi.info(out), Purses.treasury(out), 1_000, 100) == null, "Osada mimo štátu platí dane");
        } finally {
            realm.states.remove(state);
        }
        CivilizationService.removeSettlement(h.getLevel(), s);
        CivilizationService.removeSettlement(h.getLevel(), out);
        h.succeed();
    }
}
