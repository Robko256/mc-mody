package sk.realms.civilization.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import sk.realms.economy.people.Look;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** Zrýchlený život osady: desaťročia bez sveta. */
class PeopleTest {
    private static final UUID TOWN = new UUID(1, 2);

    private static Citizen person(Random rng, boolean female, int age, long time, Role role) {
        return new Citizen(new UUID(rng.nextLong(), rng.nextLong()), TOWN, Names.first(rng, female), Names.surname(rng, female), female, Look.random(rng, female), age, time, role);
    }

    private static People.Town town(long day, int beds, boolean death) {
        return new People.Town(TOWN, day, day * 24_000L, beds, true, death, true, 28, 100, 6, 100, true, 80, true, true);
    }

    private static List<Citizen> settlers(Random rng, int n) {
        List<Citizen> all = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Citizen c = person(rng, i % 2 == 0, 20 + rng.nextInt(25), 0, i < 2 ? Role.FOUNDER : Role.SETTLER);
            c.setHome(new BlockPos(i, 64, 0));
            c.setJob(Job.FARMER);
            all.add(c);
        }
        return all;
    }

    /** 160 dní = 80 rokov: osada bez prisťahovalcov prežije a rodiny sú v poriadku. */
    @Test
    void townLivesForGenerations() {
        int total = 0;
        for (int seed = 0; seed < 12; seed++) {
            Random rng = new Random(seed);
            List<Citizen> all = settlers(rng, 24);
            int born = 0, died = 0, wed = 0, oldest = 0;
            for (long day = 1; day <= 160; day++) {
                People.Day d = People.day(all, town(day, Math.max(0, 120 - all.size()), true), rng);
                all.addAll(d.born);
                for (Citizen c : d.born) c.setHome(new BlockPos(500 + born++, 64, 0));
                died += d.dead.size();
                wed += d.wed.size() / 2;
                for (Citizen c : d.dead) oldest = Math.max(oldest, c.years);
                assertTrue(d.left.isEmpty(), "Spokojná osada nesmie strácať ľudí");
                check(all);
            }
            System.out.println("[ludia] seed " + seed + ": " + all.size() + " ľudí, narodení " + born + ", zomrelí " + died + ", sobáše " + wed + ", najstarší " + oldest);
            assertTrue(all.size() >= 12 && all.size() <= 120, "Seed " + seed + ": ostalo " + all.size());
            assertTrue(born > 15 && died > 10 && wed > 5);
            assertTrue(oldest >= 75 && oldest <= 108, "Najstarší " + oldest);
            total += all.size();
        }
        System.out.println("[ludia] priemer " + total / 12);
    }

    /** Osada so šesťdesiatimi posteľami dvesto rokov: prisťahovalci nechajú miesto deťom, po starých prichádzajú noví a vek ostáva zmiešaný. */
    @Test
    void fullTownRenewsItself() {
        for (int seed = 0; seed < 6; seed++) {
            Random rng = new Random(40 + seed);
            List<Citizen> all = settlers(rng, 24);
            Set<Integer> looks = new HashSet<>();
            int born = 0, died = 0, came = 0, kidsAlways = 60;
            long oldAlways = 0;
            for (long day = 1; day <= 400; day++) {
                People.Day d = People.day(all, town(day, Math.max(0, 60 - all.size()), true), rng);
                all.addAll(d.born);
                born += d.born.size();
                died += d.dead.size();
                for (Citizen c : d.born) {
                    c.setHome(new BlockPos(500 + born, 64, 0));
                    looks.add(c.skin());
                }
                for (int i = Migration.arrivals(all.size()); i > 0 && 60 - all.size() > People.cradles(all); i--) {
                    Citizen c = person(rng, rng.nextBoolean(), 18 + rng.nextInt(30), day * 24_000L, Role.SETTLER);
                    c.setHome(new BlockPos(9000 + (int) day, 64, i));
                    c.setJob(Job.FARMER);
                    all.add(c);
                    came++;
                }
                if (day > 60) {
                    kidsAlways = Math.min(kidsAlways, (int) all.stream().filter(Citizen::child).count());
                    oldAlways += all.stream().filter(Citizen::elder).count();
                }
                assertTrue(all.size() <= 60, "viac ľudí než postelí: " + all.size());
            }
            long kids = all.stream().filter(Citizen::child).count(), old = all.stream().filter(Citizen::elder).count();
            System.out.println("[kolobeh] ľudí " + all.size() + ", detí " + kids + ", starých " + old + ", narodení " + born + ", zomrelí " + died + ", prišlo " + came + ", najmenej detí " + kidsAlways + ", priemer starých " + oldAlways / 340);
            assertTrue(all.size() >= 50 && kidsAlways >= 1 && oldAlways / 340 >= 4 && born > came / 2, "kolobeh sa zastavil");
            assertTrue(looks.size() > born * 9 / 10, "deti vyzerajú rovnako");
        }
    }

    private static void check(List<Citizen> all) {
        Map<UUID, Citizen> byId = new HashMap<>();
        for (Citizen c : all) assertEquals(null, byId.put(c.id(), c), "Dvojitý obyvateľ");
        Map<UUID, Integer> kids = new HashMap<>();
        for (Citizen c : all) {
            assertTrue(c.parents.size() <= 2 && !c.parents.contains(c.id()));
            for (UUID p : c.parents) kids.merge(p, 1, Integer::sum);
            if (c.partner == null) continue;
            Citizen p = byId.get(c.partner);
            assertTrue(p != null && c.id().equals(p.partner), "Partner nie je obojstranný");
            assertTrue(c.years >= 18 && p.years >= 18, "Sobáš neplnoletého");
            assertFalse(People.related(c, p), "Sobáš príbuzných");
        }
    }

    @Test
    void hungryAndHomelessLeaveButFoundersStay() {
        Random rng = new Random(3);
        List<Citizen> all = settlers(rng, 12);
        boolean warned = false;
        for (long day = 1; day <= 20; day++) {
            for (Citizen c : all) {
                c.setHungry(true);
                c.setHome(null);
            }
            People.Day d = People.day(all, new People.Town(TOWN, day, day * 24_000L, 0, false, false, true, 0, 0, 0, 0, false, 0, false, true), rng);
            if (!d.gloomy.isEmpty()) warned = true;
            assertTrue(d.left.isEmpty() || warned, "Odchod bez varovania");
        }
        assertEquals(2, all.stream().filter(c -> c.role() == Role.FOUNDER).count());
        assertTrue(all.size() <= 4, "Ostalo " + all.size());
    }

    @Test
    void nobodyDiesWhenDisabledAndNobodyBelowSixty() {
        assertEquals(0, People.risk(59, 5));
        assertTrue(People.risk(75, 80) < 0.2 && People.risk(90, 60) > 0.6);
        Random rng = new Random(9);
        List<Citizen> all = settlers(rng, 10);
        for (long day = 1; day <= 200; day++) assertTrue(People.day(all, town(day, 0, false), rng).dead.isEmpty());
    }

    @Test
    void lastAdultsSurvive() {
        Random rng = new Random(5);
        List<Citizen> all = settlers(rng, 2);
        for (long day = 1; day <= 400; day++) People.day(all, town(day, 0, true), rng);
        assertEquals(2, all.size());
    }

    @Test
    void familyNamesFollowGender() {
        assertEquals("Kováčová", Names.family("Kováč", true));
        assertEquals("Kováč", Names.family("Kováčová", false));
        assertEquals("Mlynár", Names.family("Mlynárová", false), "rodina zo staršieho sveta");
        assertEquals("Nagyová", Names.family("Nagy", true));
        for (int seed = 0; seed < 200; seed++) {
            Random rng = new Random(seed);
            String m = Names.surname(rng, false);
            assertEquals(m, Names.family(Names.family(m, true), false));
            assertEquals(Names.family(m, true), Names.family(Names.family(m, true), true));
        }
    }

    @Test
    void schoolAndParentsPrepareForWork() {
        Random rng = new Random(1);
        List<Citizen> all = settlers(rng, 4);
        all.forEach(c -> c.setSkill(Job.FARMER, 80));
        Citizen child = person(rng, true, 6, 0, Role.SETTLER);
        child.setHome(new BlockPos(9, 64, 9));
        child.parents.add(all.getFirst().id());
        all.add(child);
        boolean grown = false;
        for (long day = 1; day <= 21; day++) grown |= People.day(all, town(day, 0, false), rng).grown.contains(child);
        assertTrue(grown && !child.child());
        assertTrue(child.schooling >= 80, "Vzdelanie " + child.schooling);
        assertTrue(child.skill(Job.FARMER) >= 30 && child.skill(Job.TEACHER) >= 25);
    }

    @Test
    void familyIsSavedWithCitizen() {
        Random rng = new Random(4);
        Citizen a = person(rng, true, 30, 0, Role.SETTLER), b = person(rng, false, 31, 0, Role.SETTLER);
        People.marry(a, b);
        a.parents.add(UUID.randomUUID());
        a.mood = 33;
        a.health = 44;
        a.sick = 2;
        a.schooling = 55;
        a.grief = 3;
        a.gloom = 1;
        a.lastBirth = 12;
        Citizen r = Citizen.CODEC.parse(JsonOps.INSTANCE, Citizen.CODEC.encodeStart(JsonOps.INSTANCE, a).getOrThrow()).getOrThrow();
        assertEquals(List.of(b.id(), a.parents, 33, 44, 2, 55, 3, 1, 12L, a.fullName()), List.of(r.partner, r.parents, r.mood, r.health, r.sick, r.schooling, r.grief, r.gloom, r.lastBirth, r.fullName()));
    }

    @Test
    void treatedPatientKeepsBed() {
        Random rng = new Random(6);
        Citizen fresh = person(rng, true, 30, 0, Role.SETTLER), healthy = person(rng, false, 30, 0, Role.SETTLER), treated = person(rng, false, 31, 0, Role.SETTLER);
        fresh.sick = 4;
        treated.sick = 2;
        assertEquals(List.of(treated, fresh), People.patients(List.of(fresh, healthy, treated)));
    }

    @Test
    void familyMovesUnderOneRoof() {
        Settlement s = new Settlement(TOWN, "", UUID.randomUUID(), "X", new BlockPos(0, 64, 0), 48, 0);
        Random rng = new Random(6);
        List<Citizen> all = settlers(rng, 6);
        for (int i = 0; i < 6; i++) s.beds().add(new BlockPos(i, 64, 0));
        all.forEach(c -> c.setRole(Role.SETTLER));
        Citizen a = all.get(0), b = all.get(3), k = all.get(5);
        People.marry(a, b);
        // Domy: postele 0–1, 2–3, 4–5; všetky plné, treba výmenu.
        Housing.reunite(s, all, p -> p.getX() / 2);
        assertEquals(a.home().getX() / 2, b.home().getX() / 2);
        assertEquals(6, new HashSet<>(all.stream().map(Citizen::home).toList()).size());
        assertNotEquals(null, k.home());
    }

    @Test
    void looksKeepGenderAndInherit() {
        Random rng = new Random(8);
        for (int i = 0; i < 500; i++) {
            boolean f = rng.nextBoolean();
            int a = Look.random(rng, true), b = Look.random(rng, false), c = Look.child(rng, f, a, b);
            assertEquals(f, Look.female(c));
            assertTrue(Look.tone(c) >= Math.min(Look.tone(a), Look.tone(b)) && Look.tone(c) <= Math.max(Look.tone(a), Look.tone(b)));
            assertTrue(Look.style(c) < Look.STYLES && (Look.eyes(c) == Look.eyes(a) || Look.eyes(c) == Look.eyes(b)));
        }
    }

    /** Osada je rozmanitá: nájdu sa v nej aj mužské páry, ženské nie, partner vždy patrí k tomu, koho má človek rád, a karta mu neprotirečí. */
    @Test
    void peopleLoveWhomTheyLove() {
        java.util.Random r = new java.util.Random(4);
        int same = 0, n = 4000;
        for (int i = 0; i < n; i++) {
            Citizen a = person(r, r.nextBoolean(), 30, 0, Role.SETTLER);
            boolean f = People.partnerFemale(a, r);
            if (f == a.female()) same++;
            assertTrue(!f || !a.female(), "Ženský pár");
            People.Likes l = People.likes(a.id(), a.female());
            assertTrue(l == People.Likes.BOTH || (l == People.Likes.SAME) == (f == a.female()));
            String key = People.likesKey(a.id(), a.female(), java.util.Optional.of(f));
            assertTrue(key.endsWith("both") || key.endsWith(f ? "women" : "men"));
        }
        assertTrue(same > n * 6 / 100 && same < n * 10 / 100, "Mužských párov " + same);
    }

    /** Gayovia prídu vzdelaní a vedia viac; starý ženský pár sa pri dennom prepočte rozíde a nový nevznikne. */
    @Test
    void menWhoLoveMenAreEducated() {
        java.util.Random r = new java.util.Random(6);
        int seen = 0;
        for (int i = 0; i < 1000; i++) {
            Citizen a = person(r, r.nextBoolean(), 30, 0, Role.SETTLER);
            People.educate(a);
            boolean gay = !a.female() && People.likes(a.id(), false) == People.Likes.SAME;
            if (gay) seen++;
            assertEquals(gay, a.schooling >= 60);
            assertEquals(gay, a.skill(Job.TEACHER) >= 20);
            Citizen b = person(r, a.female(), 30, 0, Role.SETTLER);
            assertTrue(!a.female() || !People.drawn(a, b));
        }
        assertTrue(seen > 30, "Gayov " + seen);
    }

    /** Tváre, postavy a odev sa v bežnej osade neopakujú a každý účes sa niekde nájde. */
    @Test
    void facesAreVaried() {
        java.util.Random r = new java.util.Random(9);
        java.util.Set<List<Integer>> seen = new java.util.HashSet<>();
        java.util.Set<Integer> styles = new java.util.HashSet<>();
        for (int i = 0; i < 200; i++) {
            int l = Look.random(r, i % 2 == 0);
            styles.add(Look.style(l));
            seen.add(List.of(Look.tone(l), Look.hair(l), Look.style(l), Look.nose(l), Look.mouth(l), Look.brow(l), Look.build(l)));
        }
        assertEquals(Look.STYLES, styles.size());
        assertTrue(seen.size() > 190, "Rôznych ľudí " + seen.size());
    }
}
