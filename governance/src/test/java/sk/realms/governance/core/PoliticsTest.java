package sk.realms.governance.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PoliticsTest {
    private static final UUID ME = new UUID(1, 2), OTHER = new UUID(3, 4);
    private static final Politics.Pulse FINE = new Politics.Pulse(92, 90);

    private static State state(Realm r, int n, Form form, Regime regime) {
        Constitution c = Constitution.of(form);
        c.regime = regime;
        return r.found(new UUID(n * 0x9E3779B97F4A7C15L, n), new UUID(1, n == 0 ? 2 : 100 + n), "Hráč" + n, "Štát " + n, c, new Flag(), n * 1_000, 64, 0, 128, 600, 0);
    }

    private static void run(Realm r, State s, int from, int to) { for (int d = from; d <= to; d++) r.newDay(s, 600, d, FINE); }

    private static Election.Line line(int party, int votes) { return new Election.Line(party, "S" + party, 0, votes, 0); }

    @Test
    void seatsAreProportional() {
        assertEquals(Map.of(1, 4, 2, 3, 3, 1), Politics.seats(List.of(line(1, 100), line(2, 80), line(3, 30), line(4, 20)), 230, 8, 0));
        assertEquals(Map.of(1, 2, 2, 1), Politics.seats(List.of(line(1, 60), line(2, 36), line(3, 4)), 100, 3, 5));
        assertNull(Politics.seats(List.of(line(1, 50), line(2, 50)), 100, 3, 0), "Remíza o posledné kreslo má viesť k druhému kolu");
        assertEquals(Map.of(1, 3), Politics.seats(List.of(line(1, 2), line(2, 0)), 100, 3, 10), "Hranica nesmie nechať radu prázdnu");
    }

    @Test
    void electorateFollowsConstitution() {
        Realm r = new Realm();
        State s = state(r, 0, Form.PARLIAMENTARY_REPUBLIC, Regime.SANDBOX);
        assertEquals(396, s.electorate);
        for (int d = 1; d <= 10; d++) r.newDay(s, d < 5 ? 600 : 1_000, d, FINE);
        assertEquals(396, s.electorate, "Prisťahovaní ešte nemajú 28 dní");
        s.constitution.wait = 0;
        r.newDay(s, 1_000, 11, FINE);
        assertEquals(660, s.electorate);
        s.constitution.suffrage = Suffrage.WEALTHY;
        s.constitution.age = 30;
        r.newDay(s, 1_000, 12, FINE);
        assertEquals(48, s.electorate);
        assertEquals(50, Politics.voters(s).size());
    }

    /** Celé volebné obdobie vo viacerých štátoch: každý má väčšinu alebo menšinovú vládu, zákony prechádzajú aj padajú. */
    @Test
    void wholeTermsWork() {
        Realm r = new Realm();
        int passed = 0, rejected = 0, majority = 0, changed = 0, elections = 0, low = 100, high = 0;
        for (int n = 1; n <= 30; n++) {
            State s = state(r, n, n % 2 == 0 ? Form.PARLIAMENTARY_REPUBLIC : Form.CONSTITUTIONAL_MONARCHY, Regime.SANDBOX);
            String first = s.elections.getLast().lines.getFirst().name();
            assertEquals(29, s.council.size());
            assertNotNull(s.chancellor);
            run(r, s, 1, 85);
            List<Election> all = s.elections.stream().filter(e -> !e.head && !e.open).toList();
            elections += all.size();
            Election last = all.getLast();
            assertEquals(29, last.lines.stream().mapToInt(Election.Line::seats).sum());
            assertEquals(29, s.council.size());
            assertEquals(last.electorate, last.lines.stream().mapToInt(Election.Line::votes).sum());
            if (!last.lines.getFirst().name().equals(first)) changed++;
            if (Politics.majority(s)) majority++;
            for (Motion m : s.motions) {
                if (m.kind != Motion.Kind.LAW) continue;
                if (m.status == Motion.Status.PASSED) passed++;
                if (m.status == Motion.Status.REJECTED) rejected++;
            }
            low = Math.min(low, s.mood);
            high = Math.max(high, s.mood);
        }
        String all = "voľby " + elections + ", zákony prešli " + passed + ", neprešli " + rejected + ", väčšina " + majority + "/30, iný víťaz " + changed + "/30, nálada " + low + " až " + high;
        System.out.println("tri obdobia: " + all);
        assertTrue(elections >= 110 && passed > 10 && rejected > 10 && majority > 15 && low > 20 && high < 95, all);
    }

    @Test
    void campaignAndBadTimesMoveVoters() {
        Realm r = new Realm();
        State s = state(r, 7, Form.PARLIAMENTARY_REPUBLIC, Regime.SANDBOX);
        Party p = s.parties.getLast();
        int before = Politics.poll(s, false).get(p.id);
        p.campaign = 500;
        int some = Politics.poll(s, false).get(p.id);
        p.campaign = 5_000;
        int lots = Politics.poll(s, false).get(p.id);
        System.out.println("kampaň 0/500/5000 €: " + before + "/" + some + "/" + lots + " %");
        assertTrue(before < some && some <= lots && lots < 70);
        p.campaign = 0;
        Party ruling = s.party(s.coalition.getFirst());
        int good = Politics.poll(s, false).get(ruling.id);
        s.mood = 10;
        assertTrue(Politics.poll(s, false).get(ruling.id) < good, "Zlá nálada nepoškodila vládu");
        for (int d = 1; d < 25; d++) r.newDay(s, 600, d, new Politics.Pulse(20, 40));
        assertTrue(s.mood < 40 && s.moodWhy.get("supply") < 0, "Bieda sa na nálade neprejavila: " + s.mood);
    }

    @Test
    void playerPartyLifecycle() {
        Realm r = new Realm();
        State s = state(r, 0, Form.PARLIAMENTARY_REPUBLIC, Regime.SANDBOX);
        assertEquals(Realm.Refusal.TOO_SOON, r.citizenship(s, OTHER, "Druhý", 1));
        assertEquals(Realm.Refusal.NOT_CITIZEN, r.foundParty(s, OTHER, "Cudzia", 1, 50, 50, 1));
        assertEquals(Realm.Refusal.NOT_CITIZEN, r.vote(s, OTHER, 1, false));
        for (int i = 0; i < 28; i++) r.resident(s, OTHER, "Druhý");
        assertEquals(Realm.Refusal.NONE, r.citizenship(s, OTHER, "Druhý", 28));
        assertEquals(Realm.Refusal.NAME_TAKEN, r.foundParty(s, ME, "ľudový zväz", 1, 50, 50, 1));
        assertEquals(Realm.Refusal.NONE, r.foundParty(s, ME, "Moja strana", 5, 48, 52, 1));
        Party mine = s.ledBy(ME);
        assertEquals(Realm.Refusal.NONE, r.joinParty(s, OTHER, mine.id, 1));
        assertEquals(Realm.Refusal.NONE, r.mayCampaign(s, ME, 9_000, 1));
        r.campaign(s, ME, 9_000);
        assertEquals(Realm.Refusal.CAMPAIGN_ON, r.program(s, ME, 10, 10, 25));
        run(r, s, 1, 29);
        assertTrue(s.seats(mine.id) > 5, "Strana v strede s kampaňou má dostať kreslá: " + s.seats(mine.id));
        assertEquals(0, mine.campaign);
        assertEquals(1, s.council.stream().filter(p -> ME.equals(p.player)).count());
        r.leaveParty(s, ME, 30);
        assertEquals(OTHER, mine.leader.player, "Stranu má prevziať jej druhý hráč");
        assertEquals(1, s.council.stream().filter(p -> OTHER.equals(p.player)).count());
        s.laws.put(Law.PARTIES, 1);
        assertEquals(Realm.Refusal.LAW_FORBIDS, r.foundParty(s, ME, "Ďalšia", 1, 50, 50, 31));
        s.laws.put(Law.CAMPAIGN, 1);
        assertEquals(Realm.Refusal.CAP, r.mayCampaign(s, OTHER, Law.CAP + 1, 31));
    }

    /** V sandboxe zakladateľ môže prehrať, ísť do opozície a vrátiť sa; v suverénnom režime ostáva. */
    @Test
    void founderCanLoseAndReturn() {
        int lost = 0, kept = 0;
        for (int n = 1; n <= 20; n++) {
            Realm r = new Realm();
            State s = state(r, n, Form.PRESIDENTIAL_REPUBLIC, Regime.SANDBOX);
            UUID me = s.founder;
            s.mood = 20;
            for (int d = 1; d <= 30; d++) r.newDay(s, 600, d, new Politics.Pulse(30, 40));
            if (s.isHead(me)) {
                kept++;
                continue;
            }
            lost++;
            assertNotNull(s.headPerson);
            assertNull(r.ofHead(me));
            assertEquals(Realm.Refusal.NOT_HEAD, r.rename(s, me, "Iný"));
            assertEquals(Realm.Refusal.HAS_STATE, r.check(me, "Druhý", 90_000, 0, 128));
            s.head = me;
            s.headPerson = null;
            assertTrue(s.isHead(me));
        }
        int stays = 0;
        for (int n = 1; n <= 20; n++) {
            Realm r = new Realm();
            State s = state(r, n, Form.PRESIDENTIAL_REPUBLIC, Regime.SANDBOX);
            UUID me = s.founder;
            assertEquals(Realm.Refusal.NONE, r.foundParty(s, me, "Moja", 5, 48, 52, 0));
            for (int d = 1; d <= 30; d++) {
                if (d == 22) r.campaign(s, me, 1_000);
                r.newDay(s, 600, d, FINE);
            }
            if (s.isHead(me)) stays++;
        }
        System.out.println("dobré časy s kampaňou: zakladateľ sa udržal " + stays + " z 20");
        assertTrue(stays > 10);
        System.out.println("zlé časy: zakladateľ prehral " + lost + ", udržal sa " + kept);
        assertTrue(lost > 10);
        Realm r = new Realm();
        State s = state(r, 0, Form.PRESIDENTIAL_REPUBLIC, Regime.SOVEREIGN);
        for (int d = 1; d <= 60; d++) r.newDay(s, 600, d, new Politics.Pulse(10, 10));
        assertTrue(s.isHead(ME));
    }

    @Test
    void lawsChangeRules() {
        Realm r = new Realm();
        State s = state(r, 0, Form.DICTATORSHIP, Regime.SOVEREIGN);
        assertEquals(2, s.law(Law.PRESS));
        assertEquals(Realm.Refusal.NONE, r.law(s, ME, Law.PRESS, 0, 1));
        assertEquals(0, s.law(Law.PRESS), "Diktátor mení zákon hneď");
        assertEquals(Realm.Refusal.SAME, r.law(s, ME, Law.PRESS, 0, 1));
        assertEquals(Realm.Refusal.NOT_FOUND, r.law(s, ME, Law.BALLOT, 2, 1));
        Citizen c = new Citizen();
        c.name = "Druhý";
        c.since = 0;
        s.citizens.put(OTHER, c);
        assertEquals(Realm.Refusal.LAW_FORBIDS, r.law(s, OTHER, Law.PRESS, 1, 1));
        s.laws.put(Law.PETITION, 0);
        assertEquals(Realm.Refusal.NONE, r.law(s, OTHER, Law.PRESS, 1, 1));
        Motion m = s.motions.getLast();
        assertEquals(Motion.Status.OPEN, m.status);
        assertEquals(Realm.Refusal.NOT_HEAD, r.line(s, OTHER, m.id, true, 1));
        assertEquals(Realm.Refusal.NONE, r.line(s, ME, m.id, false, 1));
        assertEquals(Motion.Status.REJECTED, m.status);
        assertEquals(0, s.law(Law.PRESS));
    }

    @Test
    void confidenceBringsEarlyElection() {
        int fell = 0;
        for (int n = 1; n <= 20; n++) {
            Realm r = new Realm();
            State s = state(r, n, Form.PARLIAMENTARY_REPUBLIC, Regime.SANDBOX);
            Party out = s.parties.stream().filter(p -> !s.coalition.contains(p.id) && s.seats(p.id) > 0).findFirst().orElse(null);
            if (out == null) continue;
            out.leader.player = OTHER;
            s.mood = 5;
            assertEquals(Realm.Refusal.NONE, r.confidence(s, OTHER, 1));
            r.newDay(s, 600, 2, new Politics.Pulse(10, 10));
            if (s.motions.getFirst().status != Motion.Status.PASSED) continue;
            fell++;
            assertNull(s.chancellor);
            assertEquals(9, s.electionDay);
            for (int d = 3; d <= 10; d++) r.newDay(s, 600, d, FINE);
            assertNotNull(s.chancellor, "Po predčasných voľbách nevznikla vláda");
            assertTrue(s.electionDay > 30);
        }
        System.out.println("nedôvera zhodila vládu " + fell + " z 20");
        assertTrue(fell > 3);
    }

    @Test
    void everyFormLivesTwoTerms() {
        int n = 0;
        for (Form f : Form.values()) for (Regime g : Regime.values()) {
            Realm r = new Realm();
            State s = state(r, ++n, f, g);
            run(r, s, 1, 60);
            assertEquals(s.constitution.council, !s.council.isEmpty(), f + " " + g);
            assertTrue(s.electionDay > 60, f + " " + g + " " + s.electionDay);
            assertFalse(s.headName.isEmpty());
            Gson gson = new Gson();
            String json = gson.toJson(r);
            Realm back = gson.fromJson(json, Realm.class);
            assertEquals(json, gson.toJson(back));
            run(back, back.states.getFirst(), 61, 95);
        }
    }

    /** Štát uložený v G1 nemá strany, zákony ani deň volieb. */
    @Test
    void oldSavesGetPolitics() {
        Realm r = new Realm();
        State s = state(r, 0, Form.PARLIAMENTARY_REPUBLIC, Regime.SANDBOX);
        s.parties.clear();
        s.laws.clear();
        s.elections.clear();
        s.coalition.clear();
        s.electionDay = 0;
        s.citizens.clear();
        s.council.forEach(p -> p.party = 0);
        run(r, s, 1, 29);
        assertEquals(5, s.parties.size());
        assertFalse(s.coalition.isEmpty());
        assertEquals(1, s.elections.stream().filter(e -> !e.head && !e.open).count());
    }

    /** Návrh, ktorý NPC podajú v ten istý deň, nesmie zakladateľovi zobrať možnosť presadiť svoj zamietnutý návrh. */
    @Test
    void laterUnrelatedMotionDoesNotBlockForce() {
        Realm r = new Realm();
        State s = state(r, 1, Form.PARLIAMENTARY_REPUBLIC, Regime.SOVEREIGN);
        assertEquals(Realm.Refusal.NONE, r.amend(s, s.founder, Constitution.of(Form.DICTATORSHIP), 1));
        Motion m = s.motions.getLast();
        m.status = Motion.Status.REJECTED;
        assertEquals(Realm.Refusal.NONE, r.law(s, s.founder, Law.BALLOT, 1, 2));
        assertTrue(s.forceable(m));
        Motion newer = new Motion();
        newer.id = 999;
        s.motions.add(newer);
        assertFalse(s.forceable(m), "Novší návrh ústavy nahrádza starší");
        s.motions.remove(newer);
        assertEquals(Realm.Refusal.NONE, r.force(s, s.founder, m.id, 2));
        assertEquals(Form.DICTATORSHIP, s.constitution.form);
    }

    /** GameTest gov_amend_vote stojí na tom, že rada sama seba nezruší. */
    @Test
    void councilNeverAbolishesItselfInFreshState() {
        int passed = 0;
        for (int n = 1; n <= 500; n++) {
            Realm r = new Realm();
            State s = state(r, n, Form.DICTATORSHIP, Regime.SOVEREIGN);
            r.amend(s, s.founder, Constitution.of(Form.PARLIAMENTARY_REPUBLIC), 1);
            r.amend(s, s.founder, Constitution.of(Form.DICTATORSHIP), 1);
            Motion m = s.motions.getLast();
            r.newDay(s, 0, 2);
            if (m.status != Motion.Status.REJECTED) passed++;
        }
        System.out.println("rada zrušila samu seba " + passed + " z 500");
        assertEquals(0, passed);
    }
}
