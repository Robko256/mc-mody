package sk.realms.governance.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.governance.core.FiscalTest.World;

/** Krízy, prevraty, tajná služba, podsvetie a rody: pokojný štát je pokojný, zlý sa búri a z krízy sa dá dostať. */
class UnrestTest {
    private static final java.util.UUID ME = FiscalTest.ME, EVA = FiscalTest.OTHER;

    private static World world(Form form, Regime regime) {
        World w = new World(form, s -> { });
        w.s.constitution.regime = regime;
        w.s.constitution.initiative = false;
        for (var id : List.of(ME, EVA)) w.ledger.transfer(TxType.OPERATOR, Ledger.ISSUANCE, "player:" + id, 400_000, "", null, w.day, 0);
        w.ledger.transfer(TxType.OPERATOR, Ledger.ISSUANCE, w.s.account(), 200_000, "", null, w.day, 0);
        Citizen eva = w.s.citizens.computeIfAbsent(EVA, k -> new Citizen());
        eva.name = "Eva";
        eva.since = 0;
        return w;
    }

    @Test
    void calmStateHasNoCrisisAndAngryStateDoes() {
        for (boolean angry : new boolean[]{false, true}) {
            World w = world(Form.CONSTITUTIONAL_MONARCHY, Regime.SOVEREIGN);
            int top = 0, days = 0;
            StringBuilder seen = new StringBuilder();
            for (int i = 0; i < 112; i++) {
                if (angry) for (Tax t : Tax.values()) w.s.taxes.put(t, 50);
                if (angry) for (Spend x : Spend.values()) w.s.budget.put(x, 0);
                w.run(1);
                top = Math.max(top, w.s.unrest);
                if (Unrest.open(w.s) != null) days++;
                assertEquals(0, w.ledger.checksum());
            }
            w.s.crises.forEach(c -> seen.append(c.kind).append('/').append(c.status).append(' '));
            System.out.println("KRIZA zlý štát " + angry + ": nálada " + w.s.mood + ", najvyššie napätie " + top + ", dni krízy " + days + ", " + seen + w.s.unrestWhy + ", podsvetie " + w.s.gangs.stream().map(g -> g.strength).toList());
            assertEquals(angry, !w.s.crises.isEmpty());
        }
    }

    @Test
    void acceptedDemandEndsTheStrike() {
        World w = world(Form.DICTATORSHIP, Regime.SOVEREIGN);
        w.s.taxes.put(Tax.INCOME, 40);
        w.s.moodWhy.put("taxes", -30);
        w.s.unrest = 60;
        Crisis c = Unrest.begin(w.s, new Random(1), w.day, w.realm.news(w.s));
        assertEquals(Crisis.Kind.STRIKE, c.kind);
        assertEquals(30, c.option);
        assertTrue(Unrest.stopped(w.s) > 15);
        assertEquals(Realm.Refusal.NOT_HEAD, w.realm.accept(w.s, EVA, w.day));
        assertEquals(Realm.Refusal.NONE, w.realm.accept(w.s, ME, w.day));
        assertEquals(30, w.s.tax(Tax.INCOME));
        assertEquals(Crisis.Status.SETTLED, c.status);
        assertEquals(0, Unrest.stopped(w.s));
        assertEquals(Realm.Refusal.NOT_FOUND, w.realm.accept(w.s, ME, w.day));
    }

    @Test
    void moneyCalmsPeopleAndStaysInTheCity() {
        World w = world(Form.DICTATORSHIP, Regime.SOVEREIGN);
        w.s.unrest = 60;
        Crisis c = Unrest.begin(w.s, new Random(1), w.day, w.realm.news(w.s));
        int was = c.strength;
        long had = w.ledger.balance(w.s.account()), cost = Unrest.payCost(w.s, c);
        assertEquals(Realm.Refusal.NONE, w.realm.appease(w.s, ME, w.env()));
        assertEquals(had - cost, w.ledger.balance(w.s.account()));
        assertEquals(was - 35, c.strength);
        assertEquals(Realm.Refusal.TOO_SOON, w.realm.appease(w.s, ME, w.env()));
        assertEquals(0, w.ledger.checksum());
    }

    /** V sandboxe prevrat vymení vládcu, v suverénnom režime zakladateľ ostane. */
    @Test
    void playerCoupChangesTheRulerOnlyInTheSandbox() {
        for (Regime regime : Regime.values()) {
            World w = world(Form.ABSOLUTE_MONARCHY, regime);
            w.s.mood = 5;
            w.s.unrest = 80;
            w.s.houses.forEach(h -> h.loyalty = 10);
            assertEquals(Realm.Refusal.SAME, w.realm.rally(w.s, ME, 1_000, w.env()));
            assertEquals(Realm.Refusal.NOT_FOUND, w.realm.launch(w.s, EVA, w.day));
            for (int i = 0; i < 4; i++) assertEquals(Realm.Refusal.NONE, w.realm.rally(w.s, EVA, 30_000, w.env()));
            assertTrue(w.s.plots.getFirst().support > Unrest.defence(w.s) + 10, w.s.plots.getFirst().support + " proti " + Unrest.defence(w.s));
            assertEquals(Realm.Refusal.NONE, w.realm.launch(w.s, EVA, w.day));
            w.run(1);
            assertEquals(Crisis.Status.WON, w.s.crises.getLast().status);
            assertEquals(regime == Regime.SANDBOX, w.s.isHead(EVA));
            assertEquals(regime == Regime.SOVEREIGN, w.s.isHead(ME));
            assertEquals(regime == Regime.SANDBOX ? Form.DICTATORSHIP : Form.ABSOLUTE_MONARCHY, w.s.constitution.form);
            assertEquals(0, w.ledger.checksum());
        }
    }

    @Test
    void revoltBringsARepublicAndTheFounderCanReturn() {
        World w = world(Form.ABSOLUTE_MONARCHY, Regime.SANDBOX);
        w.s.unrest = 95;
        Crisis c = Unrest.begin(w.s, new Random(1), w.day, w.realm.news(w.s));
        assertEquals(Crisis.Kind.REVOLT, c.kind);
        for (int i = 0; i < 8 && c.open(); i++) {
            c.strength = 80;
            w.run(1);
        }
        assertEquals(Crisis.Status.WON, c.status);
        assertFalse(w.s.isHead(ME));
        assertNotNull(w.s.headPerson);
        assertEquals(Form.PARLIAMENTARY_REPUBLIC, w.s.constitution.form);
        assertFalse(w.s.council.isEmpty());
        w.run(10);
        assertFalse(w.s.elections.isEmpty());
        assertEquals(Realm.Refusal.NONE, w.realm.rally(w.s, ME, 20_000, w.env()));
        assertTrue(w.s.plots.stream().anyMatch(p -> p.leaderId.equals(ME.toString())));
    }

    @Test
    void agencyGrowsWithMoneyAndFindsThePlot() {
        World w = world(Form.DICTATORSHIP, Regime.SOVEREIGN);
        assertEquals(Realm.Refusal.NOT_FOUND, w.realm.mission(w.s, ME, Agency.Mission.PLOTS, "", w.env()));
        assertEquals(Realm.Refusal.NONE, w.realm.agency(w.s, ME, 8, w.env()));
        assertEquals(Realm.Refusal.NONE, w.realm.mission(w.s, ME, Agency.Mission.PLOTS, "", w.env()));
        assertEquals(Realm.Refusal.PENDING, w.realm.mission(w.s, ME, Agency.Mission.GANGS, "", w.env()));
        int level = w.s.agency.level;
        w.run(5);
        assertTrue(w.s.agency.level > level);
        assertNull(w.s.agency.mission);
        assertFalse(w.s.agency.reports.isEmpty());
        assertEquals(Realm.Refusal.NONE, w.realm.rally(w.s, EVA, 2_000, w.env()));
        Agents.finish(w.realm, w.s, w.s.agency, Agency.Mission.PLOTS, true, w.day, new Random(1));
        Plot p = w.s.plots.stream().filter(x -> x.leaderId.equals(EVA.toString())).findFirst().orElseThrow();
        assertTrue(p.known);
        assertEquals(Realm.Refusal.NOT_HEAD, w.realm.arrest(w.s, EVA, p.id, w.day));
        assertEquals(Realm.Refusal.NONE, w.realm.arrest(w.s, ME, p.id, w.day));
        assertTrue(w.s.citizens.get(EVA).officeBan > w.day);
        assertEquals(0, w.ledger.checksum());
    }

    @Test
    void agencyAbroadChangesNations() {
        World w = world(Form.DICTATORSHIP, Regime.SOVEREIGN);
        w.s.agency.on = true;
        w.s.agency.byId = ME.toString();
        w.s.agency.target = "high";
        String ruler = w.realm.nation("high").ruler.name;
        var before = Diplomacy.wants(w.realm, w.s, w.realm.nation("high"), Treaty.Kind.PACT); int wants = Diplomacy.sum(before);
        Agents.finish(w.realm, w.s, w.s.agency, Agency.Mission.SPY, true, w.day, new Random(1));
        assertTrue(Diplomacy.sum(Diplomacy.wants(w.realm, w.s, w.realm.nation("high"), Treaty.Kind.PACT)) > wants, before + " " + Diplomacy.wants(w.realm, w.s, w.realm.nation("high"), Treaty.Kind.PACT));
        Agents.finish(w.realm, w.s, w.s.agency, Agency.Mission.TURN, true, w.day, new Random(1));
        assertFalse(w.realm.nation("high").ruler.name.equals(ruler));
        Agents.finish(w.realm, w.s, w.s.agency, Agency.Mission.TURN, false, w.day, new Random(1));
        assertTrue(Diplomacy.relation(w.realm, Diplomacy.key(w.s), "high").grudge >= 35);
    }

    @Test
    void patronEarnsUntilTheRaid() {
        World w = world(Form.DICTATORSHIP, Regime.SOVEREIGN);
        Gang g = w.s.gangs.getFirst();
        g.strength = 50;
        assertEquals(Realm.Refusal.NONE, w.realm.patron(w.s, EVA, g.id, w.env()));
        assertEquals(Realm.Refusal.FULL, w.realm.patron(w.s, ME, g.id, w.env()));
        long had = w.ledger.balance("player:" + EVA);
        w.run(8);
        assertTrue(g.taken > 0, "Skupina nič nevzala");
        System.out.println("KRIZA podsvetie vzalo za týždeň " + g.taken + " pri sile " + g.strength + ", podiel hráča " + (w.ledger.balance("player:" + EVA) - had));
        Deal d = w.s.deals.stream().filter(x -> x.kind == Deal.Kind.GANG).findFirst().orElseThrow();
        assertTrue(d.gain > Mob.patronCost(g) / 2);
        Realm.Refusal out = Realm.Refusal.FAILED;
        for (int i = 0; i < 20 && out != Realm.Refusal.NONE; i++) {
            out = w.realm.raid(w.s, ME, g.id, w.env());
            if (out != Realm.Refusal.NONE) w.run(3);
        }
        assertEquals(Realm.Refusal.NONE, out);
        w.run(2);
        assertEquals("", g.patron);
        assertEquals(0, w.ledger.checksum());
    }

    @Test
    void housesLiveMarryAndRule() {
        World w = world(Form.ABSOLUTE_MONARCHY, Regime.SANDBOX);
        House h = w.s.houses.getFirst();
        int was = h.loyalty;
        h.prestige = 70;
        assertEquals(Realm.Refusal.NOT_HEAD, w.realm.title(w.s, EVA, h.id, true, w.day));
        assertEquals(Realm.Refusal.NONE, w.realm.title(w.s, ME, h.id, true, w.day));
        assertEquals(Realm.Refusal.TOO_SOON, w.realm.title(w.s, ME, h.id, true, w.day));
        assertTrue(h.loyalty > was && h.title == House.Title.KNIGHT);
        assertEquals(Realm.Refusal.NONE, w.realm.foundHouse(w.s, ME, "Horskí", w.env()));
        House own = w.s.houseOf(ME);
        assertEquals(Realm.Refusal.NONE, w.realm.feast(w.s, ME, 20_000, w.env()));
        assertTrue(own.prestige > 50);
        assertEquals(Realm.Refusal.NONE, w.realm.wed(w.s, ME, h.id, w.day));
        assertEquals(Realm.Refusal.NOT_YET, w.realm.handOver(w.s, ME, w.day));
        // Roky ubehnú: rody majú deti, starí odchádzajú a štát funguje ďalej.
        for (int i = 0; i < 30 * House.YEAR; i++) Nobles.day(w.s, new Random(i), w.day + i + 1, new java.util.ArrayList<>());
        assertEquals(6, w.s.houses.size());
        assertTrue(w.s.houses.stream().allMatch(x -> x.age < 95 && !x.leader.name.isEmpty()));
        assertFalse(own.heirs.isEmpty());
        if (own.heir() == null) own.heirs.getFirst().age = 20;
        assertEquals(Realm.Refusal.NONE, w.realm.handOver(w.s, ME, w.day));
        assertFalse(w.s.isHead(ME));
        assertEquals(Realm.Refusal.NONE, w.realm.handOver(w.s, ME, w.day));
        assertTrue(w.s.isHead(ME));
        assertEquals(0, w.ledger.checksum());
    }
}
