package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Návyk 0 až 100 % raz za deň. Dospelí si ho vytvoria len z tovaru, ktorý sa v osade naozaj predal; deti nikdy. Odvykačka trvá
 * presne tri denné dávky a návyk po nej je vždy nula.
 */
public final class Habits {
    public static final int DETOX_DAYS = 3, RISK_DAYS = 7, OPEN = 30, HARD = 60, LOST = 85;
    /** Po toľkých dňoch nad {@link #LOST} bez liečby hrozí smrť. */
    public static final int FATAL_DAYS = 12;

    /** Záznam obyvateľa alebo hráča. */
    public static final class Habit {
        public static final Codec<Habit> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("level", 0).forGetter(h -> h.level),
                Codec.STRING.xmap(Substance::valueOf, Substance::name).optionalFieldOf("what", Substance.MIST).forGetter(h -> h.what),
                Codec.INT.optionalFieldOf("detox", 0).forGetter(h -> h.detox),
                Codec.INT.optionalFieldOf("risk", 0).forGetter(h -> h.risk),
                Codec.INT.optionalFieldOf("lost", 0).forGetter(h -> h.lost),
                Codec.LONG.optionalFieldOf("brew", -1L).forGetter(h -> h.brew),
                Codec.LONG.optionalFieldOf("dose", -1L).forGetter(h -> h.dose),
                Codec.LONG.optionalFieldOf("crash", 0L).forGetter(h -> h.crash),
                Codec.INT.optionalFieldOf("hard", 0).forGetter(h -> h.hard),
                Codec.LONG.optionalFieldOf("seen", -1L).forGetter(h -> h.seen)).apply(i, (level, what, detox, risk, lost, brew, dose, crash, hard, seen) -> {
            Habit h = new Habit();
            h.level = level;
            h.what = what;
            h.detox = detox;
            h.risk = risk;
            h.lost = lost;
            h.brew = brew;
            h.dose = dose;
            h.crash = crash;
            h.hard = hard;
            h.seen = seen;
            return h;
        }));

        public int level;
        public Substance what = Substance.MIST;
        /** Koľko dní odvykačky ešte zostáva (0 = nelieči sa). */
        public int detox;
        /** Koľko dní po liečbe je vyššie riziko návratu. */
        public int risk;
        /** Koľko dní po sebe je návyk nad {@link #LOST}. */
        public int lost;
        /** Len hráč: deň posledného odvaru, poslednej dávky a prepočtu; čas sveta, kedy začne dojazd, a jeho dĺžka v %. */
        public long brew = -1, dose = -1, seen = -1, crash;
        public int hard;

        public boolean empty() { return level == 0 && detox == 0 && risk == 0 && crash == 0 && brew < 0; }

        /** Jedna dávka. */
        public void take(Substance s) {
            what = s;
            level = Math.min(100, level + s.hook());
            detox = 0;
        }

        /** Účinok sa opakovaním skracuje a dojazd predlžuje; v % bežnej dĺžky. */
        public int effect() { return 100 - level * 60 / 100; }
        public int crash(Substance.Grade g) { return (100 + level) * g.crash / 100; }

        public void cured() {
            level = 0;
            detox = 0;
            lost = 0;
            risk = RISK_DAYS;
        }

        /**
         * Hráč si prišiel po odvar. Tri dni po sebe, každý deň jeden: vynechaný deň alebo dávka medzitým začína odznova.
         * Vráti, koľko dní ešte zostáva; −1 = dnes už odvar dostal.
         */
        public int brew(long day) {
            if (brew == day && detox > 0) return -1;
            if (detox == 0 || brew != day - 1 || dose >= brew) detox = DETOX_DAYS;
            brew = day;
            if (--detox == 0) cured();
            return detox;
        }
    }

    /** Čo dnes osada ponúka. {@code beds} lôžka na odvykanie; {@code from} od koľkých % posiela osada na liečbu (101 = nikoho). */
    public record Town(int adults, Map<Substance, Integer> sold, int dilution, int beds, int from, boolean death, long price) {
    }

    public static final class Day {
        public final List<Citizen> hooked = new ArrayList<>(), admitted = new ArrayList<>(), cured = new ArrayList<>(), left = new ArrayList<>(), fired = new ArrayList<>(), dead = new ArrayList<>(), ill = new ArrayList<>();
        /** Kto koľko minul; peniaze zaplatí volajúci. */
        public final Map<Citizen, Long> spent = new LinkedHashMap<>();
        /** Koľko kusov jedla dnes závislí odniesli zo skladu. */
        public int stolen;
        public int waiting;
    }

    private Habits() {
    }

    public static Day day(List<Citizen> all, Town t, Random r) {
        Day out = new Day();
        // Najprv liečba: deň sa odpočíta každému, kto leží.
        for (Citizen c : all) {
            Habit h = c.habit;
            if (h.risk > 0) h.risk--;
            if (h.detox == 0) continue;
            boolean family = c.partner != null || !c.parents.isEmpty();
            if (h.detox == DETOX_DAYS && !family && c.mood < 40 && r.nextInt(100) < 20) {
                h.detox = 0;
                h.level = Math.max(1, h.level * 80 / 100);
                out.left.add(c);
            } else if (--h.detox == 0) {
                h.cured();
                out.cured.add(c);
            }
        }
        int pool = 0;
        for (int n : t.sold.values()) pool += n;
        Substance main = t.sold.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(Substance.MIST);
        List<Citizen> order = new ArrayList<>(all);
        // Kto má väčší návyk, zoženie si dávku skôr.
        order.sort(java.util.Comparator.comparingInt((Citizen c) -> -c.habit.level).thenComparing(Citizen::id));
        for (Citizen c : order) {
            Habit h = c.habit;
            if (!House.mayEnter(c) || h.detox > 0 || out.cured.contains(c)) continue;
            int want = h.level > 0 ? 40 + h.level * 3 / 5 : h.risk > 0 ? c.partner != null && c.job() != Job.NONE ? 4 : 14 : c.mood < 35 ? 6 : 2;
            if (pool > 0 && r.nextInt(100) < want) {
                pool--;
                boolean first = h.level == 0;
                h.take(main);
                out.spent.put(c, t.price * (h.level >= HARD ? 2 : 1));
                if (first) out.hooked.add(c);
                if (c.sick == 0 && r.nextInt(100) < t.dilution / 8) out.ill.add(c);
            } else if (h.level > 0) h.level = Math.max(0, h.level - (h.level > HARD ? 1 : 3));
            h.lost = h.level >= LOST ? h.lost + 1 : 0;
            if (h.level < LOST) continue;
            if (r.nextInt(100) < 50) out.stolen++;
            if (h.lost >= 3 && c.job().workplace()) out.fired.add(c);
            if (t.death && h.lost > FATAL_DAYS && c.role() != Role.FOUNDER && all.size() - out.dead.size() > 4 && r.nextInt(100) < 4) out.dead.add(c);
        }
        // Nakoniec voľné lôžka: najťažší prípad prvý. Kto nastúpi dnes, má pred sebou celé tri dni.
        int free = t.beds - (int) all.stream().filter(c -> c.habit.detox > 0).count();
        for (Citizen c : order) {
            if (c.habit.level < t.from || c.habit.level == 0 || c.habit.detox > 0 || out.dead.contains(c) || out.left.contains(c)) continue;
            if (free-- > 0) {
                c.habit.detox = DETOX_DAYS;
                out.admitted.add(c);
            } else out.waiting++;
        }
        return out;
    }

    /** Podiel závislých (od {@link #OPEN} %) medzi dospelými v %. */
    public static int share(List<Citizen> all) {
        int adults = 0, n = 0;
        for (Citizen c : all) if (!c.child()) {
            adults++;
            if (c.habit.level >= OPEN) n++;
        }
        return adults == 0 ? 0 : n * 100 / adults;
    }

    public static boolean lying(UUID id, List<Citizen> all) {
        for (Citizen c : all) if (c.id().equals(id)) return c.habit.detox > 0;
        return false;
    }
}
