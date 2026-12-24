package sk.realms.civilization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Habits;
import sk.realms.civilization.core.House;
import sk.realms.civilization.core.Lab;
import sk.realms.civilization.core.Ring;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Substance;

/** Látky, návyk a gangy: pravidlá podľa docs/civilization/14 §11. */
class RingTest {
    private static Citizen person(int n, int age) { return new Citizen(new UUID(n, n), new UUID(0, 1), "A" + n, "B", n % 2 == 0, 0, age, 0, Role.SETTLER); }

    private static List<Citizen> town(int adults, int children) {
        List<Citizen> out = new ArrayList<>();
        for (int i = 0; i < adults; i++) out.add(person(i, 20 + i % 35));
        for (int i = 0; i < children; i++) out.add(person(10_000 + i, 3 + i % 14));
        return out;
    }

    private static <T> T saved(com.mojang.serialization.Codec<T> c, T v) { return c.parse(JsonOps.INSTANCE, c.encodeStart(JsonOps.INSTANCE, v).getOrThrow()).getOrThrow(); }

    /** Zo suroviny nevznikne viac kusov, než dovolí riedenie, ani keď sa svet uloží v každom kroku várky. */
    @Test
    void batchNeverMakesMoreThanDilutionAllows() {
        for (Substance what : Substance.values()) for (int dilution : new int[]{0, 50, 100}) for (int control = 0; control <= 100; control += 20) {
            Lab l = new Lab();
            l.what = what;
            l.level = 2;
            l.master = false;
            l.control = control;
            l.dilution = dilution;
            l.start(16, 77 + control);
            for (int i = 0; i < 400 && l.batch != null; i++) {
                l.work(137, 50);
                l = saved(Lab.CODEC, l);
            }
            assertEquals(null, l.batch);
            assertTrue(l.count() <= Lab.most(16, dilution), what + " " + dilution + " " + l.count());
            int now = l.count();
            l.work(100_000, 100);
            assertEquals(now, l.count(), "Bez várky nič nevznikne");
        }
    }

    /** Majster robí lepšiu kvalitu než učeň, stupeň dielne ju obmedzuje a zlé nastavenie várku zničí. */
    @Test
    void qualityComesFromSkillNotLuck() {
        for (Substance what : Substance.values()) {
            int[] master = new int[2], failed = new int[2];
            for (int k = 0; k < 2; k++) for (int n = 0; n < 60; n++) {
                Lab l = new Lab();
                l.what = what;
                l.level = 3;
                l.start(32, n * 991L);
                if (l.work(10_000_000, k == 0 ? 10 : 100) != Lab.Mishap.NONE) failed[k]++;
                for (Lab.Lot lot : l.stash) master[k] += lot.grade().ordinal();
            }
            assertTrue(master[1] > master[0], what + ": " + master[0] + " " + master[1]);
            assertEquals(0, failed[1], what + ": majster várku nepokazí");
            assertTrue(master[1] >= 100, what + ": majster väčšinou vyrobí majstrovskú " + master[1]);
        }
        Lab weak = new Lab();
        weak.what = Substance.MIST;
        weak.start(8, 5);
        weak.work(10_000_000, 100);
        assertTrue(weak.stash.getFirst().grade() != Substance.Grade.MASTER, "Prvý stupeň majstrovskú nedá");
        Map<Substance, Lab.Mishap> wrong = Map.of(Substance.MIST, Lab.Mishap.MOULD, Substance.SPARK, Lab.Mishap.BLAST, Substance.HONEY, Lab.Mishap.SWARM);
        wrong.forEach((what, bad) -> {
            Lab l = new Lab();
            l.what = what;
            l.master = false;
            l.control = what == Substance.MIST ? 0 : 100;
            l.start(8, 3);
            assertEquals(bad, l.work(10_000_000, 50));
            assertEquals(0, l.count());
        });
    }

    @Test
    void stashSplitsAndMergesWithoutLoss() {
        Lab l = new Lab();
        l.put(new Lab.Lot(Substance.MIST, Substance.Grade.ROUGH, 0, 0, 10));
        l.put(new Lab.Lot(Substance.MIST, Substance.Grade.MASTER, 0, 0, 5));
        l.put(new Lab.Lot(Substance.MIST, Substance.Grade.ROUGH, 0, 0, 3));
        assertEquals(2, l.stash.size());
        List<Lab.Lot> got = l.take(7);
        assertEquals(Substance.Grade.MASTER, got.getFirst().grade());
        assertEquals(7, got.stream().mapToInt(Lab.Lot::count).sum());
        assertEquals(11, l.count());
        assertEquals(11, l.take(100).stream().mapToInt(Lab.Lot::count).sum());
        assertEquals(0, l.count());
    }

    /** Odvykačka trvá presne tri denné dávky aj s uložením medzi nimi a návyk po nej je nula. */
    @Test
    void detoxTakesExactlyThreeDaysAndAlwaysCures() {
        for (int level : new int[]{10, 60, 100}) {
            Citizen c = person(1, 30);
            c.mood = 80;
            c.habit.level = level;
            Habits.Town t = new Habits.Town(1, Map.of(), 0, 1, 1, true, 10);
            Habits.day(new ArrayList<>(List.of(c)), t, new Random(1));
            assertEquals(3, c.habit.detox);
            assertFalse(c.worker());
            for (int d = 1; d <= 3; d++) {
                c = saved(Citizen.CODEC, c);
                assertTrue(c.habit.detox > 0);
                Habits.Day out = Habits.day(new ArrayList<>(List.of(c)), t, new Random(d));
                assertEquals(d == 3 ? 1 : 0, out.cured.size());
            }
            assertEquals(0, c.habit.level);
            assertEquals(0, c.habit.detox);
        }
    }

    /** Hráč: tri dni po sebe; vynechaný deň alebo dávka začína odznova, liečba však vždy vyjde. */
    @Test
    void playerBrewsThreeDaysInRow() {
        Habits.Habit h = new Habits.Habit();
        h.level = 100;
        assertEquals(2, h.brew(5));
        assertEquals(-1, h.brew(5));
        assertEquals(2, h.brew(7), "Vynechaný deň začína odznova");
        h.take(Substance.HONEY);
        h.dose = 7;
        assertEquals(2, h.brew(8), "Dávka začína odznova");
        assertEquals(1, h.brew(9));
        assertEquals(0, h.brew(10));
        assertEquals(0, h.level);
    }

    /** Deti si návyk nikdy nevytvoria a bez tovaru ho nemá nikto. */
    @Test
    void childrenNeverAndNothingFromNothing() {
        List<Citizen> all = town(60, 60);
        Random r = new Random(4);
        for (int d = 0; d < 40; d++) Habits.day(all, new Habits.Town(60, Map.of(), 0, 0, 101, false, 10), r);
        assertTrue(all.stream().allMatch(c -> c.habit.level == 0));
        for (int d = 0; d < 80; d++) Habits.day(all, new Habits.Town(60, Map.of(Substance.HONEY, 60), 100, 0, 101, false, 10), r);
        assertTrue(all.stream().anyMatch(c -> c.habit.level > 60));
        assertTrue(all.stream().filter(c -> !House.mayEnter(c)).allMatch(c -> c.habit.level == 0 && c.habit.detox == 0));
    }

    /** Vojna: neprekročí strop, nezasiahne dieťa ani zakladateľa a vždy skončí. */
    @Test
    void warKeepsCapAndSparesChildren() {
        for (int seed = 0; seed < 200; seed++) {
            int people = 30 + seed;
            List<Citizen> all = town(people / 2, people - people / 2);
            all.add(new Citizen(new UUID(7, 7), new UUID(0, 1), "Z", "Z", true, 0, 30, 0, Role.FOUNDER));
            Ring g = new Ring();
            g.districts[0].dealers = 2;
            g.anger(Ring.Rival.KOLAR, 100);
            Random r = new Random(seed);
            int dead = 0, days = 0;
            for (long day = 0; day < 60; day++) {
                g = saved(Ring.CODEC, g);
                Ring.Day d = g.day(day, all.subList(0, 4), all, people, true, r);
                for (Citizen c : d.dead) assertTrue(House.mayEnter(c) && c.role() != Role.FOUNDER);
                dead += d.dead.size();
                if (g.war != null) days++;
                if (d.ended != null) break;
            }
            assertEquals(null, g.war);
            assertTrue(dead <= Ring.War.cap(people), "Strop mŕtvych");
            assertTrue(days <= Ring.WAR_DAYS + 1);
            for (Ring.District d : g.districts) assertEquals(100, d.mine() + d.of(Ring.Rival.MAGDA) + d.of(Ring.Rival.KOLAR) + d.of(Ring.Rival.HAVRAN));
        }
    }

    @Test
    void influenceAlwaysSumsToHundred() {
        Ring g = new Ring();
        Random r = new Random(9);
        for (int i = 0; i < 2000; i++) {
            Ring.District d = g.districts[r.nextInt(4)];
            d.dealers = r.nextInt(4);
            if (r.nextInt(10) == 0) d.report(Ring.Rival.values()[r.nextInt(3)]);
            else g.sell(d, g.demand(d, r.nextInt(101)), r.nextInt(101));
            if (i % 5 == 0) g.day(i, List.of(), List.of(), 50, true, r);
            int sum = 0;
            for (int v : d.share) {
                assertTrue(v >= 0);
                sum += v;
            }
            assertEquals(100, sum);
        }
    }
}
