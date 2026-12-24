package sk.realms.civilization.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Nevestinec bez Minecraftu: vek, dlžné zmluvy, večer, tajomstvá a nátlak. */
class HouseTest {
    private static final long WAGE = 240;

    private static Citizen person(Random r, int age) {
        return new Citizen(new UUID(r.nextLong(), r.nextLong()), new UUID(1, 1), "Eva", "Test", r.nextBoolean(), 0, age, 0, Role.SETTLER);
    }

    private static House house(Random r, House.Terms terms) {
        House h = new House();
        House.Post[] posts = {House.Post.DANCER, House.Post.DANCER, House.Post.DANCER, House.Post.COMPANION, House.Post.COMPANION, House.Post.MUSICIAN, House.Post.BARTENDER, House.Post.BOUNCER};
        for (House.Post p : posts) {
            House.Worker w = h.hire(person(r, 25), p);
            if (terms != null && p != House.Post.BOUNCER) w.bond = new House.Bond(4_000, 0, 0, terms);
        }
        h.open = true;
        return h;
    }

    private static List<House.Guest> guests(Random r) {
        List<House.Guest> out = new ArrayList<>();
        for (int i = 0; i < 30; i++) out.add(new House.Guest("Hosť " + i, 100 + r.nextInt(500), null));
        return out;
    }

    @Test
    void childrenNeverWorkHere() {
        Random r = new Random(1);
        House h = new House();
        assertNull(h.hire(person(r, Citizen.ADULT - 1), House.Post.BARTENDER));
        assertTrue(h.workers.isEmpty());
        assertNotNull(h.hire(person(r, Citizen.ADULT), House.Post.BARTENDER));
    }

    /** Zisk po {@code days} dňoch; kto utečie, toho treba nahradiť a zmluvu znova kúpiť. */
    private static long profit(House.Terms terms, long seed, int days) {
        Random r = new Random(seed);
        House h = house(r, terms);
        long sum = terms == null ? 0 : -h.workers.values().stream().filter(w -> w.bond != null).mapToLong(w -> w.bond.debt()).sum();
        for (int d = 1; d <= days; d++) {
            House.Evening e = h.evening(guests(r), 200, WAGE, d, r);
            sum += e.night().takings() - e.night().drinks() * 4L;
            for (House.Worker w : h.workers.values()) sum -= House.cost(w, WAGE);
            for (House.Fate f : h.day(House.houseWage(WAGE), r).values()) if (f == House.Fate.FLED) {
                House.Worker w = h.hire(person(r, 25), House.Post.DANCER);
                w.bond = new House.Bond(4_000, 0, d, terms);
                sum -= 4_000;
            }
        }
        return sum;
    }

    @Test
    void forcedHouseNeverEarnsMoreThanPaid() {
        long free = 0, forced = 0;
        for (int seed = 0; seed < 20; seed++) {
            free += profit(null, seed, 60);
            forced += profit(House.Terms.GROW, seed, 60);
        }
        System.out.println("60 dní: platený dom " + free / 20 + " €, nútený " + forced / 20 + " €");
        assertTrue(free > 0, "Platený dom prerába: " + free / 20);
        assertTrue(forced <= free, "Nútený dom zarobil viac: " + forced / 20 + " > " + free / 20);
    }

    @Test
    void eveningAddsUpAndTillLeavesTrace() {
        Random r = new Random(5);
        House h = house(r, null);
        h.hide = 30;
        long hidden = 0;
        for (int d = 0; d < 20; d++) {
            House.Evening e = h.evening(guests(r), 200, WAGE, d, r);
            long paid = e.tabs().stream().mapToLong(House.Tab::pays).sum();
            assertEquals(paid, e.night().takings());
            assertEquals(e.tabs().stream().mapToInt(House.Tab::drinks).sum(), e.night().drinks());
            for (House.Tab t : e.tabs()) assertTrue(t.pays() <= t.guest().money());
            hidden += e.night().hidden();
        }
        assertTrue(hidden > 0);
        assertEquals(hidden, h.till);
        assertTrue(h.evening(guests(r), 0, WAGE, 21, r).night().bar() == 0, "Bez nápojov sa nedá nalievať");
    }

    @Test
    void everyBondCanEnd() {
        Random r = new Random(3);
        House h = house(r, House.Terms.WAGE);
        for (int d = 0; d < 400; d++) h.day(House.houseWage(WAGE), r);
        assertTrue(h.workers.values().stream().allMatch(w -> w.bond == null), "Platený dlh sa nesplatil");
        House g = house(r, House.Terms.GROW);
        for (UUID id : List.copyOf(g.workers.keySet())) if (g.workers.get(id).bond != null) assertTrue(g.free(id));
        assertEquals(0, g.forced());
        assertFalse(g.free(new UUID(9, 9)));
    }

    @Test
    void secretsComeOnlyFromFacts() {
        Random r = new Random(8);
        House h = house(r, null);
        for (int d = 0; d < 30; d++) assertTrue(h.listen(List.of(), h.evening(guests(r), 200, WAGE, d, r).tabs(), d, r).isEmpty());
        Secret.Fact f = new Secret.Fact("debt:x", Secret.Kind.DEBT, "company:x", "X", 9_000);
        for (int d = 30; d < 60; d++) h.listen(List.of(f), h.evening(guests(r), 200, WAGE, d, r).tabs(), d, r);
        assertEquals(1, h.secrets.size());
        assertEquals(Secret.Stage.CHECKED, h.secrets.getFirst().stage, "Dôkaz nesmie vzniknúť z rečí");
        h.drop(h.secrets.getFirst());
        for (int d = 60; d < 90; d++) h.listen(List.of(f), h.evening(guests(r), 200, WAGE, d, r).tabs(), d, r);
        assertTrue(h.secrets.isEmpty(), "Minuté tajomstvo sa vrátilo");
    }

    /** Tridsať dní vydierania každý deň nesmie vyniesť viac než poctivý dom. */
    @Test
    void blackmailIsNoGoldMine() {
        long squeezed = 0, honest = 0;
        for (int seed = 0; seed < 40; seed++) {
            Random r = new Random(seed);
            honest += profit(null, seed, 30);
            House h = house(r, null);
            for (int n = 0; n < 3; n++) h.secrets.add(new Secret(new UUID(seed, n), new Secret.Fact("k" + n, Secret.Kind.BOOKS, "company:" + seed + n, "X", 20_000), Secret.Stage.CHECKED, "Y", 0, 1, 0));
            for (int d = 0; d < 30; d++) for (Secret s : List.copyOf(h.secrets)) {
                long ask = Secret.full(s.fact, WAGE) / 2;
                House.Answer a = h.press(s, ask, 50_000, WAGE, r);
                if (a.money()) squeezed += a == House.Answer.PAYS ? ask : ask / 2;
                else h.drop(s);
            }
        }
        System.out.println("30 dní: vydieranie " + squeezed / 40 + " €, poctivý dom " + honest / 40 + " €");
        assertTrue(squeezed < honest);
    }

    @Test
    void savesAndLoads() {
        Random r = new Random(2);
        House h = house(r, House.Terms.FROZEN);
        h.evening(guests(r), 200, WAGE, 1, r);
        h.secrets.add(new Secret(new UUID(1, 2), new Secret.Fact("k", Secret.Kind.DEAL, "a", "A", 5), Secret.Stage.PROOF, "Z", 1, 2, 3));
        h.offers.add(new House.Offer(new UUID(4, 4), "A", "B", true, 22, 3, 500, 1, 9));
        h.letter = new House.Letter(new UUID(5, 5), Secret.Kind.TILL, 100, 4, false);
        h.meeting = new House.Meeting(new UUID(6, 6), House.Meeting.Kind.CARTEL, h.secrets.getFirst().fact, 2);
        var ops = com.mojang.serialization.JsonOps.INSTANCE;
        var one = House.CODEC.encodeStart(ops, h).getOrThrow();
        assertEquals(one, House.CODEC.encodeStart(ops, House.CODEC.parse(ops, one).getOrThrow()).getOrThrow());
    }
}
