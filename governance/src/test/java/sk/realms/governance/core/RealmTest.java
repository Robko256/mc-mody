package sk.realms.governance.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RealmTest {
    private static final UUID ME = new UUID(1, 2);

    private static State state(Realm r, Form form, int people) {
        return r.found(ME, "Test", "Lipová", Constitution.of(form), new Flag(), 0, 64, 0, 128, people, 0);
    }

    @Test
    void seatsAreOddAndCapped() {
        assertEquals(1, Seats.forPopulation(0));
        assertEquals(1, Seats.forPopulation(59));
        assertEquals(3, Seats.forPopulation(60));
        assertEquals(29, Seats.forPopulation(600));
        assertEquals(149, Seats.forPopulation(3_000));
        assertEquals(149, Seats.forPopulation(1_000_000));
        for (int p = 0; p < 20_000; p += 7) assertEquals(1, Seats.forPopulation(p) % 2);
    }

    @Test
    void everyFormGivesValidConstitution() {
        for (Form f : Form.values()) {
            Constitution c = Constitution.of(f);
            assertTrue(c.copy().clean().same(c), f + " odporuje vlastným pravidlám");
            for (Power p : Power.values()) assertNotNull(f.holder(p));
        }
    }

    @Test
    void foundingRules() {
        Realm r = new Realm();
        State s = state(r, Form.CONSTITUTIONAL_MONARCHY, 180);
        assertEquals(9, s.council.size());
        assertNotNull(s.judge);
        assertEquals(2, s.judges.size());
        UUID other = new UUID(3, 4);
        assertEquals(Realm.Refusal.HAS_STATE, r.check(ME, "Iný", 5_000, 0, 128));
        assertEquals(Realm.Refusal.NAME_TAKEN, r.check(other, " lipová ", 5_000, 0, 128));
        assertEquals(Realm.Refusal.NAME, r.check(other, "x", 5_000, 0, 128));
        assertEquals(Realm.Refusal.OVERLAP, r.check(other, "Iný", 192, 0, 128));
        assertEquals(Realm.Refusal.NONE, r.check(other, "Iný", 257, 0, 128));
        assertEquals(s, r.at(127, -128));
        assertEquals(null, r.at(129, 0));
    }

    @Test
    void sandboxFounderIsBound() {
        Realm r = new Realm();
        State s = state(r, Form.CONSTITUTIONAL_MONARCHY, 180);
        s.constitution.regime = Regime.SANDBOX;
        Constitution d = s.constitution.copy();
        d.model = Model.COMMUNISM;
        assertEquals(Realm.Refusal.NONE, r.amend(s, ME, d, 1));
        Motion m = s.motions.getLast();
        assertEquals(Realm.Refusal.PENDING, r.amend(s, ME, d, 1));
        assertEquals(Realm.Refusal.NOT_SOVEREIGN, r.force(s, ME, m.id, 1));
        r.newDay(s, 180, 1);
        assertEquals(Motion.Status.OPEN, m.status, "Návrh sa nesmie rozhodnúť v deň podania");
        r.newDay(s, 180, 2);
        assertTrue(m.status == Motion.Status.PASSED || m.status == Motion.Status.REJECTED);
        assertEquals(m.status == Motion.Status.PASSED, s.constitution.model == Model.COMMUNISM);
        assertEquals(9, m.total);
        assertEquals(100 * m.yes >= 60 * m.total, m.status == Motion.Status.PASSED);
    }

    @Test
    void emptyOfficesFallBackToHead() {
        Realm r = new Realm();
        State s = state(r, Form.MERITOCRACY, 0);
        assertNull(s.chancellor);
        assertEquals(Holder.HEAD, Realm.decider(s, Power.LAWS));
        assertEquals(Realm.Refusal.NONE, r.appoint(s, ME, Motion.Kind.CHANCELLOR, 0, 0));
        assertNotNull(s.chancellor);
        assertEquals(Holder.GOVERNMENT, Realm.decider(s, Power.LAWS));
        assertEquals(2, s.chancellors.size());
    }

    @Test
    void councilAndCandidatesRenew() {
        Realm r = new Realm();
        State s = state(r, Form.ARISTOCRACY, 100);
        assertEquals(5, s.council.size());
        r.newDay(s, 300, 27);
        assertEquals(5, s.council.size(), "Počet kresiel sa mení len pri obnove");
        r.newDay(s, 300, 28);
        assertEquals(15, s.council.size());
        assertEquals(28, s.councilSince);
        assertEquals(3, s.judges.size());
    }

    @Test
    void estimateIsStableAndExplained() {
        Realm r = new Realm();
        int explained = 0;
        int[] passed = new int[3];
        for (int i = 0; i < 90; i++) {
            State s = r.found(new UUID(i * 0x9E3779B97F4A7C15L, i), new UUID(9, i), "T", "Štát " + i, Constitution.of(Form.PARLIAMENTARY_REPUBLIC), new Flag(), i * 1_000, 64, 0, 128, 420, 0);
            Constitution d = s.constitution.copy();
            // 0 = hlava štátu si berie všetko, 1 = mierna zmena hospodárstva, 2 = moc dostanú občania.
            if (i % 3 == 0) for (Power p : Power.values()) d.powers.put(p, Holder.HEAD);
            if (i % 3 == 1) d.model = Model.MERCANTILISM;
            if (i % 3 == 2) for (Power p : new Power[]{Power.BUDGET, Power.APPOINT}) d.powers.put(p, Holder.PEOPLE);
            r.amend(s, s.head, d, 0);
            Motion m = s.motions.getLast();
            assertEquals(Realm.estimate(s, m), Realm.estimate(s, m));
            r.newDay(s, 420, 1);
            if (!m.why.isEmpty() || !m.whyNot.isEmpty()) explained++;
            if (m.status == Motion.Status.PASSED) passed[i % 3]++;
        }
        String all = java.util.Arrays.toString(passed);
        System.out.println("prijaté návrhy z 30: " + all);
        assertEquals(90, explained);
        assertTrue(passed[0] <= 2 && passed[1] > 1 && passed[1] < 29, "Prijaté návrhy z 30: " + all);
    }

    @Test
    void survivesJson() {
        Realm r = new Realm();
        State s = state(r, Form.CHURCH_STATE, 700);
        r.appoint(s, ME, Motion.Kind.JUDGE, 1, 0);
        Gson gson = new Gson();
        String json = gson.toJson(r);
        Realm back = gson.fromJson(json, Realm.class);
        assertEquals(json, gson.toJson(back));
        assertTrue(back.states.getFirst().constitution.same(s.constitution));
    }

    @Test
    void flagCodeRoundTripAndBadInput() {
        for (Flag.Layout l : Flag.Layout.values()) for (Flag.Emblem e : Flag.Emblem.values()) {
            Flag f = Flag.of(l, 1, 2, 3, e, 4);
            assertEquals(f.code(), Flag.parse(f.code()).code());
            for (int x = 0; x < Flag.W; x++) for (int y = 0; y < Flag.H; y++) f.pixel(x, y);
        }
        assertNull(Flag.parse("-"));
        assertNull(Flag.parse("1,2,x,4,5,6"));
        assertFalse(Flag.parse("99,-1,50,-3,7,2").code().contains("-"));
    }
}
