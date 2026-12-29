package sk.realms.civilization.core;

import sk.realms.economy.people.Look;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Život ľudí v osade raz za herný deň (pol roka): zdravie, spokojnosť, páry, deti, škola, staroba a smrť. Čistý výpočet nad
 * záznamami bez sveta, aby sa dal zrýchlene overiť na desaťročiach. Pohlavie páru, pleť ani vzhľad na nič nemajú vplyv.
 */
public final class People {
    public static final int DAYS_PER_YEAR = sk.realms.economy.people.Life.DAYS_PER_YEAR, MAX_CHILDREN = 4, GLOOM_DAYS = 5, GRIEF_DAYS = 8;
    /** Pod touto spokojnosťou začína človek uvažovať o odchode. */
    public static final int GLOOMY = 25;

    private People() {
    }

    /** Čo osada ľuďom dnes ponúka. {@code beds} voľné postele, {@code wage} mzda v % mesta, {@code care} miesta u liečiteľa, {@code pupils} miesta v škole. */
    public record Town(UUID id, long day, long time, int beds, boolean food, boolean death, boolean open, int pupils, int teaching, int care, int cure, boolean cemetery, int lit, boolean square, boolean wantsSchool, int wage) {
        /** Osada bez peňazí. */
        public Town(UUID id, long day, long time, int beds, boolean food, boolean death, boolean open, int pupils, int teaching, int care, int cure, boolean cemetery, int lit, boolean square, boolean wantsSchool) {
            this(id, day, time, beds, food, death, open, pupils, teaching, care, cure, cemetery, lit, square, wantsSchool, 0);
        }
    }

    /** Čo sa dnes stalo; pridať a odobrať záznamy musí volajúci. */
    public static final class Day {
        public final List<LifeEvent> events = new ArrayList<>();
        public final List<Citizen> born = new ArrayList<>(), dead = new ArrayList<>(), left = new ArrayList<>(), grown = new ArrayList<>();
        /** Páry, ktoré mali dnes svadbu. */
        public final List<Citizen> wed = new ArrayList<>();
        /** Kto dnes povedal, že chce odísť. */
        public final List<Citizen> gloomy = new ArrayList<>();
    }

    public static Day day(List<Citizen> all, Town t, Random rng) {
        Day out = new Day();
        Map<UUID, Citizen> byId = new HashMap<>();
        for (Citizen c : all) {
            byId.put(c.id(), c);
            c.grow(t.time);
            if (c.years == Citizen.ADULT && c.age(t.time - 24_000L) < Citizen.ADULT && !c.parents.isEmpty()) {
                comeOfAge(c, byId, all);
                out.grown.add(c);
                out.events.add(new LifeEvent(t.day, LifeEvent.Kind.ADULT, c.fullName(), "", c.years));
            }
        }
        for (Citizen c : all) {
            Citizen p = c.partner == null ? null : byId.get(c.partner);
            // Ženské páry v hre nie sú (zakladateľ 26. 12.); pár zo starého sveta sa rozíde, deti ostávajú obom.
            if (p == null || c.female() && p.female()) c.partner = null;
        }
        Map<UUID, Integer> children = new HashMap<>();
        for (Citizen c : all) for (UUID p : c.parents) children.merge(p, 1, Integer::sum);
        school(all, t);
        health(all, t, rng);
        for (Citizen c : all) {
            c.why = reasons(c, byId, t);
            int target = 50;
            for (Mood m : c.why) target += m.value();
            target = Math.max(0, Math.min(100, target));
            int step = target - c.mood;
            c.mood += Integer.signum(step) * Math.min(Math.abs(step), Math.max(3, Math.abs(step) / 3));
            if (c.grief > 0) c.grief--;
            c.gloom = c.mood < GLOOMY ? c.gloom + 1 : 0;
        }
        if (t.death) die(all, byId, t, rng, out);
        couples(all, t, rng, out);
        births(all, byId, children, t, rng, out);
        leave(all, byId, t, out);
        return out;
    }

    /** Dospelý si z domu odnesie základ remesla rodiča a zo školy všeobecnú zručnosť. */
    private static void comeOfAge(Citizen c, Map<UUID, Citizen> byId, List<Citizen> all) {
        for (UUID id : c.parents) {
            Citizen p = byId.get(id);
            if (p == null) for (Citizen o : all) if (o.id().equals(id)) p = o;
            if (p != null && p.job().workplace()) c.setSkill(p.job(), Math.max(c.skill(p.job()), p.skill(p.job()) / 4));
        }
        c.schooling = Math.max(c.schooling, learned(c));
        graduate(c);
    }

    private static void graduate(Citizen c) {
        for (Job j : Job.values()) if (j.workplace()) c.setSkill(j, c.skill(j) + c.schooling * (j == Job.TEACHER || j == Job.HEALER ? 35 : 20) / 100);
    }

    /** Vzdelanie, ktoré má dospelý aj bez miestnej školy: gayovia sú v tomto svete najvzdelanejší (zakladateľ 26. 12.), 60 až 95 %. */
    static int learned(Citizen c) {
        return !c.child() && !c.female() && likes(c.id(), false) == Likes.SAME ? 60 + Math.floorMod(c.id().hashCode(), 36) : 0;
    }

    /** Dospelý prisťahovalec si prinesie vzdelanie a z neho zručnosť; odtiaľ má lepšiu prácu, mzdu aj postavenie. */
    public static void educate(Citizen c) {
        if (c.schooling > 0 || learned(c) == 0) return;
        c.schooling = learned(c);
        graduate(c);
    }

    private static void school(List<Citizen> all, Town t) {
        int room = t.pupils;
        for (Citizen c : all) if (c.pupil() && c.sick == 0 && room-- > 0) c.schooling = Math.min(100, c.schooling + Math.max(1, 5 * t.teaching / 100));
    }

    /** Chorí v poradí na lôžka: kto sa už lieči, má prednosť pred tým, kto ochorel dnes. */
    public static List<Citizen> patients(List<Citizen> all) {
        return all.stream().filter(c -> c.sick > 0).sorted(Comparator.comparingInt(c -> c.sick)).toList();
    }

    private static void health(List<Citizen> all, Town t, Random rng) {
        Set<Citizen> treated = Collections.newSetFromMap(new IdentityHashMap<>());
        patients(all).stream().limit(Math.max(0, t.care)).forEach(treated::add);
        for (Citizen c : all) {
            int target = 65 + (c.hungry() ? -40 : 15) + (c.home() == null ? -15 : 10) + (t.care > 0 ? 10 : 0) + (c.bathed ? 10 : 0) - Math.max(0, c.bodyAge() - 55);
            target = Math.max(5, Math.min(100, target));
            c.health += Integer.signum(target - c.health) * Math.min(4, Math.abs(target - c.health));
            if (c.sick > 0) {
                // Liečiteľ skráti chorobu na polovicu, dobrý ešte viac.
                boolean cured = treated.contains(c);
                c.sick = Math.max(0, c.sick - (cured ? t.cure >= 100 ? 3 : 2 : 1));
                if (!cured) c.health = Math.max(5, c.health - 4);
            } else if (rng.nextInt(10_000) < (c.bodyAge() >= 60 || c.years < 6 ? 220 : 120) * (160 - c.health) / 100 * (c.bathed ? 70 : 100) / 100) {
                c.sick = 4;
            }
        }
    }

    private static List<Mood> reasons(Citizen c, Map<UUID, Citizen> byId, Town t) {
        List<Mood> why = new ArrayList<>();
        why.add(c.hungry() ? new Mood(Mood.Reason.HUNGRY, -35) : new Mood(Mood.Reason.FED, 12));
        why.add(c.home() == null ? new Mood(Mood.Reason.HOMELESS, -25) : new Mood(Mood.Reason.HOME, 10));
        Citizen p = c.partner == null ? null : byId.get(c.partner);
        if (p != null) why.add(new Mood(Mood.Reason.LOVE, 8));
        if (p != null && c.homeSite != null && p.homeSite != null && !c.homeSite.equals(p.homeSite)) why.add(new Mood(Mood.Reason.FAMILY_APART, -8));
        if (c.child()) {
            if (c.pupil() && t.wantsSchool) why.add(t.pupils > 0 ? new Mood(Mood.Reason.SCHOOL, 6) : new Mood(Mood.Reason.NO_SCHOOL, -6));
            else why.add(new Mood(Mood.Reason.PLAY, 8));
        } else if (c.job() != Job.NONE) why.add(new Mood(Mood.Reason.WORK, 6));
        else if (c.elder()) why.add(new Mood(Mood.Reason.REST, 6));
        else why.add(new Mood(Mood.Reason.NO_WORK, -8));
        if (c.sick > 0) why.add(new Mood(Mood.Reason.SICK, -12));
        else if (c.health < 40) why.add(new Mood(Mood.Reason.FRAIL, -6));
        if (c.habit.detox > 0) why.add(new Mood(Mood.Reason.DETOX, -4));
        else if (c.habit.level >= Habits.OPEN) why.add(new Mood(Mood.Reason.HABIT, -c.habit.level / 5));
        if (c.streets) why.add(new Mood(Mood.Reason.STREETS, -6));
        if (c.cheer()) why.add(new Mood(Mood.Reason.TAVERN, 6));
        if (t.lit >= 60) why.add(new Mood(Mood.Reason.LIGHT, 4));
        if (t.square) why.add(new Mood(Mood.Reason.SQUARE, 4));
        if (c.paid >= 100) why.add(new Mood(Mood.Reason.PAID, Math.max(1, Math.min(8, t.wage / 8))));
        else if (c.paid >= 0) why.add(new Mood(Mood.Reason.UNPAID, -12));
        if (c.poor) why.add(new Mood(Mood.Reason.POOR, -8));
        if (c.treated) why.add(new Mood(Mood.Reason.TREAT, 5));
        if (c.shabby) why.add(new Mood(Mood.Reason.SHABBY, -8));
        if (c.safe != 0) why.add(c.safe > 0 ? new Mood(Mood.Reason.SAFE, 5) : new Mood(Mood.Reason.UNSAFE, -5));
        if (c.blessed) why.add(new Mood(Mood.Reason.CHURCH, 5));
        if (c.attended) why.add(new Mood(Mood.Reason.OFFICE, 3));
        if (c.bathed) why.add(new Mood(Mood.Reason.BATHS, 5));
        if (c.amused) why.add(new Mood(Mood.Reason.GAMES, 6));
        why.addAll(c.extra);
        if (c.ownHome) why.add(new Mood(Mood.Reason.OWN_HOME, 6));
        if (c.grief > 0) {
            why.add(new Mood(Mood.Reason.GRIEF, -20));
            if (!t.cemetery) why.add(new Mood(Mood.Reason.NO_CEMETERY, -8));
        }
        return why;
    }

    /** Ročná pravdepodobnosť úmrtia (0 až 1): do 60 rokov nulové, okolo 75 rokov citeľné, po 90 takmer isté. */
    static double risk(int years, int health) {
        if (years < 60) return 0;
        return 0.02 * Math.pow(2, (years - 60) / 6.0) * (170 - health) / 100;
    }

    private static void die(List<Citizen> all, Map<UUID, Citizen> byId, Town t, Random rng, Day out) {
        long adults = all.stream().filter(c -> !c.child()).count();
        for (Citizen c : all) {
            if (rng.nextDouble() >= risk(c.bodyAge(), c.health) / DAYS_PER_YEAR) continue;
            // Osada nikdy nevymrie len vekom: poslední dospelí ostávajú, kým neprídu ďalší.
            if (adults <= (c.role() == Role.FOUNDER ? 6 : 2)) continue;
            adults--;
            out.dead.add(c);
            Citizen p = c.partner == null ? null : byId.get(c.partner);
            if (p != null) p.partner = null;
            for (Citizen o : all) if (o == p || o.parents.contains(c.id()) || c.parents.contains(o.id())) o.grief = GRIEF_DAYS;
            out.events.add(new LifeEvent(t.day, LifeEvent.Kind.DEATH, c.fullName(), "", c.years));
        }
        all.removeAll(out.dead);
        for (Citizen c : out.dead) byId.remove(c.id());
    }

    /** Koho človek priťahuje: väčšinu opačné pohlavie, časť mužov muži alebo obe. Je dané človekom, nie nastavením. */
    static boolean drawn(Citizen a, Citizen b) {
        return switch (likes(a.id(), a.female())) {
            case OTHER -> a.female() != b.female();
            case SAME -> a.female() == b.female();
            case BOTH -> true;
        };
    }

    public enum Likes { OTHER, SAME, BOTH }

    public static Likes likes(UUID id, boolean female) {
        if (female) return Likes.OTHER;
        int k = Math.floorMod(id.getLeastSignificantBits() ^ id.getMostSignificantBits(), 100);
        return k < 80 ? Likes.OTHER : k < 92 ? Likes.SAME : Likes.BOTH;
    }

    /** Pohlavie partnera, s ktorým človek do osady príde. */
    public static boolean partnerFemale(Citizen a, Random rng) {
        Likes l = likes(a.id(), a.female());
        return l == Likes.BOTH ? rng.nextBoolean() : (l == Likes.SAME) == a.female();
    }

    /**
     * Čo o človeku ukázať: kľúč textu „ženy“, „muži“ alebo „ženy aj muži“. Kto má partnera, s tým sa to nikdy nebije.
     */
    public static String likesKey(UUID id, boolean female, java.util.Optional<Boolean> partner) {
        Likes l = likes(id, female);
        boolean women = l == Likes.BOTH || (l == Likes.SAME) == female, men = l == Likes.BOTH || (l == Likes.SAME) != female;
        if (partner.isPresent()) {
            women |= partner.get();
            men |= !partner.get();
        }
        return "realms_civilization.likes." + (women && men ? "both" : women ? "women" : "men");
    }

    static boolean related(Citizen a, Citizen b) {
        if (a.parents.contains(b.id()) || b.parents.contains(a.id())) return true;
        for (UUID p : a.parents) if (b.parents.contains(p)) return true;
        return false;
    }

    static boolean single(Citizen c) { return c.partner == null && c.years >= 18 && c.years < 70 && c.grief == 0; }

    private static void couples(List<Citizen> all, Town t, Random rng, Day out) {
        List<Citizen> free = new ArrayList<>(all.stream().filter(People::single).toList());
        java.util.Collections.shuffle(free, rng);
        for (Citizen a : free) {
            if (a.partner != null || rng.nextInt(100) >= 14) continue;
            for (Citizen b : free) {
                if (b == a || b.partner != null || Math.abs(a.years - b.years) > 12 || !drawn(a, b) || !drawn(b, a) || related(a, b)) continue;
                marry(a, b);
                out.wed.add(a);
                out.wed.add(b);
                out.events.add(new LifeEvent(t.day, LifeEvent.Kind.WEDDING, a.fullName(), b.fullName(), 0));
                break;
            }
        }
    }

    /** Pár dostane spoločné priezvisko (v tvare podľa pohlavia každého z nich). */
    public static void marry(Citizen a, Citizen b) {
        a.partner = b.id();
        b.partner = a.id();
        Citizen name = a.female() && !b.female() ? b : a, other = name == a ? b : a;
        other.setLastName(Names.family(name.lastName(), other.female()));
    }

    /**
     * Koľko postelí má osada nechať deťom: aby bol v každom väčšom meste aspoň každý šiesty dieťa a po starých mal kto prísť. Nula, keď niet páru,
     * ktorý by dieťa mohol mať, a v malej osade, ktorá najprv potrebuje pracovníkov.
     */
    public static int cradles(List<Citizen> all) {
        if (all.size() < 12) return 0;
        Set<UUID> men = new java.util.HashSet<>();
        for (Citizen c : all) if (!c.female() && c.partner != null) men.add(c.partner);
        long mothers = all.stream().filter(c -> c.female() && c.years >= 18 && c.years <= 43 && men.contains(c.id())).count();
        long kids = all.stream().filter(Citizen::child).count();
        return (int) Math.clamp(all.size() / 6 - kids, 0, mothers * 2);
    }

    private static void births(List<Citizen> all, Map<UUID, Citizen> byId, Map<UUID, Integer> children, Town t, Random rng, Day out) {
        // Sirota nájde najprv nový domov v osade.
        List<Citizen> pairs = all.stream().filter(c -> c.partner != null && byId.containsKey(c.partner) && c.id().compareTo(c.partner) < 0).toList();
        for (Citizen c : all) {
            if (!c.child() || c.parents.stream().anyMatch(byId::containsKey)) continue;
            Citizen a = pairs.stream().filter(p -> p.years < 60).min(java.util.Comparator
                    .<Citizen>comparingInt(p -> c.godparents.contains(p.id()) || c.godparents.contains(p.partner) ? 0 : 1)
                    .thenComparingInt(p -> children.getOrDefault(p.id(), 0))).orElse(null);
            if (a == null) continue;
            children.merge(a.id(), 1, Integer::sum);
            adopt(c, a, byId.get(a.partner));
            out.events.add(new LifeEvent(t.day, LifeEvent.Kind.ADOPTION, c.fullName(), a.fullName(), 0));
        }
        // Miesto po tom, kto dnes zomrel, dostane najprv dieťa z osady, až potom prisťahovalec.
        int beds = t.beds + (int) out.dead.stream().filter(c -> c.home() != null).count();
        if (!t.food) return;
        for (Citizen a : pairs) {
            if (beds <= 0) return;
            Citizen b = byId.get(a.partner);
            if (b == null || a.hungry() || b.hungry() || a.mood < 40 || b.mood < 40 || Math.max(children.getOrDefault(a.id(), 0), children.getOrDefault(b.id(), 0)) >= MAX_CHILDREN) continue;
            if (t.day - Math.max(a.lastBirth, b.lastBirth) < 3) continue;
            Citizen mother = a.female() ? a : b;
            if (a.female() != b.female()) {
                if (mother.years < 18 || mother.years > 43 || rng.nextInt(100) >= 11) continue;
                Citizen c = child(t, rng, a, b, 0);
                out.born.add(c);
                out.events.add(new LifeEvent(t.day, LifeEvent.Kind.BIRTH, c.fullName(), a.fullName(), 0));
            } else {
                // Pár rovnakého pohlavia prijme dieťa, ktoré prišlo do osady bez rodičov.
                if (!t.open || Math.max(a.years, b.years) > 55 || rng.nextInt(100) >= 6) continue;
                Citizen c = child(t, rng, null, null, 2 + rng.nextInt(8));
                adopt(c, a, b);
                out.born.add(c);
                out.events.add(new LifeEvent(t.day, LifeEvent.Kind.ADOPTION, c.fullName(), a.fullName(), 0));
            }
            a.lastBirth = b.lastBirth = t.day;
            beds--;
        }
    }

    private static Citizen child(Town t, Random rng, Citizen a, Citizen b, int years) {
        boolean female = rng.nextBoolean();
        int look = a == null ? Look.random(rng, female) : Look.child(rng, female, a.skin(), b.skin());
        Citizen c = new Citizen(new UUID(rng.nextLong(), rng.nextLong()), t.id, Names.first(rng, female), a == null ? Names.surname(rng, female) : Names.family(a.lastName(), female), female, look, years, t.time, Role.SETTLER);
        if (a != null) {
            c.parents.add(a.id());
            c.parents.add(b.id());
        }
        return c;
    }

    private static void adopt(Citizen c, Citizen a, Citizen b) {
        c.parents.clear();
        c.parents.add(a.id());
        if (b != null) c.parents.add(b.id());
        c.setLastName(Names.family(a.lastName(), c.female()));
    }

    /** Kto je dlho veľmi nespokojný, odíde aj s rodinou. Zakladatelia ostávajú. */
    private static void leave(List<Citizen> all, Map<UUID, Citizen> byId, Town t, Day out) {
        for (Citizen c : List.copyOf(all)) {
            if (c.child() || c.role() == Role.FOUNDER || c.gloom < 2 || out.left.contains(c)) continue;
            Citizen p = c.partner == null ? null : byId.get(c.partner);
            if (p != null && (p.role() == Role.FOUNDER || p.gloom == 0)) continue;
            if (c.gloom < GLOOM_DAYS) {
                out.gloomy.add(c);
                continue;
            }
            out.left.add(c);
            if (p != null) out.left.add(p);
            for (Citizen k : all) if (k.child() && k.parents.contains(c.id()) && !out.left.contains(k)) out.left.add(k);
            out.events.add(new LifeEvent(t.day, LifeEvent.Kind.LEFT, c.fullName(), "", 0));
        }
        all.removeAll(out.left);
    }
}
