package sk.realms.civilization.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.core.Fate.Arc;
import sk.realms.civilization.core.Fate.Goal;
import sk.realms.civilization.core.Fate.Hidden;
import sk.realms.civilization.core.Fate.Path;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Happening;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Rumor;
import sk.realms.economy.mind.Trait;

/**
 * Vlastné životy obyvateľov raz za herný deň, aj bez hráča: každý dospelý má cieľ a robí preň, požičiava si, zaľúbi sa, rozíde,
 * pohádá aj zmieri, odíde a vráti sa. Peniaze idú len z vrecka do vrecka ({@link Purses#hand}). Čistý výpočet nad záznamami, bez sveta.
 */
public final class Lives {
    /** Koľko návratov za hráčom beží v osade naraz, a koľko dní cieľ vydrží, kým ho človek vzdá. */
    public static final int ARCS = 5, PATIENCE = 45;
    /** Od akej sily hnevu či vďaky sa človek kvôli hráčovi zmení. */
    public static final int GRUDGE = 40, GRATITUDE = 42;
    /** Od akej osady sa oplatí odísť a koľkí smú byť preč. */
    private static final int LEAVERS_FROM = 8;

    private Lives() {
    }

    /** Čo má urobiť svet: odchod, návrat, úder, dar. */
    public enum Act { LEAVE, RETURN, STRIKE, THEFT, SPLIT }

    public record Deed(Citizen who, Fate fate, Act act, @Nullable Citizen other, long sum) {
    }

    /** Deň jednej osady. {@code bank} {@code null} = osada bez peňazí; {@code player} = je toto ID hráč? */
    public static final class Day {
        final Settlement s;
        final List<Citizen> all;
        final Function<UUID, Mind> minds;
        final Predicate<String> player;
        final long wage, day;
        final Random r;
        final Fate.Book book;
        final Map<String, Citizen> byId = new HashMap<>();
        public final List<Deed> deeds = new ArrayList<>();
        public final List<LifeEvent> events = new ArrayList<>();
        public final List<Citizen> wed = new ArrayList<>();

        public Day(Settlement s, List<Citizen> all, Function<UUID, Mind> minds, Predicate<String> player, long wage, long day, Random r, Fate.Book book) {
            this.s = s;
            this.all = all;
            this.minds = minds;
            this.player = player;
            this.wage = Math.max(1, wage);
            this.day = day;
            this.r = r;
            this.book = book;
            for (Citizen c : all) byId.put(c.id().toString(), c);
        }

        /** Koľko návratov beží a koľko ľudí je preč; spočíta sa raz za dávku a pri zmene znova. */
        private int arcs = -1, away = -1;

        int arcs() {
            if (arcs < 0) arcs = (int) book.fates.values().stream().filter(x -> x.arc != null && x.arc.live()).count();
            return arcs;
        }

        int away() {
            if (away < 0) away = (int) all.stream().filter(o -> o.away).count();
            return away;
        }

        Mind mind(Citizen c) { return minds.apply(c.id()); }

        int trait(Citizen c, Trait t) { return mind(c).trait(c.id(), t); }

        void happen(Citizen c, Happening h, @Nullable Citizen o) { mind(c).happen(c.id(), h, o == null ? "" : o.id().toString(), o == null ? "" : o.fullName(), day); }

        void event(LifeEvent.Kind k, Citizen c, String other) { events.add(new LifeEvent(day, k, c.fullName(), other, 0)); }

        /** Prejde z vrecka do vrecka; {@code false} = nemá toľko. */
        boolean hand(Citizen from, Citizen to, long sum) { return s.budget().open && Purses.hand(from, to, sum); }
    }

    // ------------------------------------------------------------------ deň

    public static void run(Day d) {
        List<Citizen> town = new ArrayList<>();
        for (Citizen c : d.all) {
            if (c.child() || c.bound) continue;
            Fate f = d.book.fates.get(c.id().toString());
            if (f == null) {
                d.book.fates.put(c.id().toString(), f = new Fate());
                f.hidden = secret(d, c);
                f.deed = d.day + d.r.nextInt(6);
            }
            if (f.back > 0) {
                if (d.day >= f.back) home(d, c, f);
                else {
                    c.away = true;
                    continue;
                }
            }
            if (!c.away && !c.laid()) town.add(c);
        }
        friends(d, town);
        for (Citizen c : town) {
            Fate f = d.book.of(c.id());
            debt(d, c, f);
            arc(d, c, f);
            if (f.back > 0) continue;
            split(d, c, f);
            hidden(d, c, f, town);
            if (f.goal != null && d.day - f.since > PATIENCE) {
                f.tell(d.day, "gaveup", "");
                f.goal = null;
            }
            if (f.goal == null) choose(d, c, f, town);
            pursue(d, c, f, town);
        }
        Set<String> alive = new HashSet<>();
        for (Citizen c : d.all) alive.add(c.id().toString());
        for (Citizen c : town) {
            Fate f = d.book.of(c.id());
            if (!f.friend.isEmpty() && !alive.contains(f.friend)) f.friend = "";
        }
    }

    /** Tretina dospelých niečo skrýva; čo, určí povaha. */
    static Hidden secret(Day d, Citizen c) {
        int honest = d.trait(c, Trait.HONESTY), roll = Math.floorMod(c.id().getLeastSignificantBits() >>> 7, 100);
        if (roll < 12 + Math.max(0, 50 - honest)) return honest < 42 ? roll % 2 == 0 ? Hidden.THIEF : Hidden.SMUGGLER : c.partner != null && roll % 3 == 0 ? Hidden.AFFAIR : roll % 3 == 1 ? Hidden.GAMBLER : Hidden.POET;
        return Hidden.NONE;
    }

    /** Každý má v osade najviac jedného najbližšieho priateľa a priateľstvo platí obom; najsilnejšie puto má prednosť. */
    private static void friends(Day d, List<Citizen> town) {
        record Pair(Citizen a, Citizen b, int bond) {
        }
        List<Pair> pairs = new ArrayList<>();
        for (Citizen a : town) for (var e : d.mind(a).ties.entrySet()) {
            Citizen b = d.byId.get(e.getKey());
            if (b == null || b == a || b.child() || b.away || a.id().equals(b.partner)) continue;
            int bond = e.getValue().affection + d.mind(b).tie(a.id().toString()).affection;
            if (e.getValue().affection >= 8 && bond >= 20) pairs.add(new Pair(a, b, bond));
        }
        pairs.sort(Comparator.comparingInt((Pair p) -> -p.bond).thenComparing(p -> p.a.id()));
        Map<Citizen, Citizen> now = new HashMap<>();
        for (Pair p : pairs) if (!now.containsKey(p.a) && !now.containsKey(p.b)) {
            now.put(p.a, p.b);
            now.put(p.b, p.a);
        }
        for (Citizen c : town) {
            Fate f = d.book.of(c.id());
            Citizen o = now.get(c);
            String next = o == null ? "" : o.id().toString();
            if (o != null && !next.equals(f.friend) && f.steps.stream().noneMatch(s -> s.key.equals("friend") && s.who.equals(o.fullName()))) f.tell(d.day, "friend", o.fullName());
            f.friend = next;
        }
    }

    // ------------------------------------------------------------------ dlhy

    private static void debt(Day d, Citizen c, Fate f) {
        if (f.debt == null) return;
        Citizen to = d.byId.get(f.debt.to);
        if (to == null) {                                   // veriteľ už nežije alebo odišiel
            f.debt = null;
            return;
        }
        long keep = d.wage / 4, part = Math.min(f.debt.sum, Math.min(d.wage / 2 + 1, c.purse() - keep));
        if (part > 0 && d.hand(c, to, part)) f.debt.sum -= part;
        if (f.debt.sum <= 0) {
            f.tell(d.day, "paid", to.fullName());
            d.mind(c).bond(f.debt.to, to.fullName(), 6, 4, d.day);
            d.mind(to).bond(c.id().toString(), c.fullName(), 10, 4, d.day);
            f.debt = null;
        } else if (d.day == f.debt.due) {
            d.happen(to, Happening.UNPAID_DEBT, c);
            d.mind(to).learn(Rumor.Topic.DEBT, c.id().toString(), c.fullName(), d.day);
            f.tell(d.day, "default", to.fullName());
            Fate t = d.book.of(to.id());
            if (t != null) t.tell(d.day, "unpaid", c.fullName());
        }
    }

    /** Požičia si od priateľa alebo rodiny; {@code false} = nemá od koho. */
    private static boolean borrow(Day d, Citizen c, Fate f, long sum) {
        if (f.debt != null || sum <= 0) return false;
        Citizen best = null;
        for (var e : d.mind(c).ties.entrySet()) {
            Citizen o = d.byId.get(e.getKey());
            if (o == null || o == c || o.child() || o.away || o.purse() < sum * 2 || d.mind(o).tie(c.id().toString()).affection < 6) continue;
            if (best == null || o.purse() > best.purse()) best = o;
        }
        if (best == null || !d.hand(best, c, sum)) return false;
        f.debt = new Fate.Debt();
        f.debt.to = best.id().toString();
        f.debt.who = best.fullName();
        f.debt.sum = sum;
        f.debt.due = d.day + 14;
        f.tell(d.day, "loan", best.fullName());
        return true;
    }

    // ------------------------------------------------------------------ ciele

    private static void choose(Day d, Citizen c, Fate f, List<Citizen> town) {
        Mind m = d.mind(c);
        Goal best = null;
        double most = 0;
        for (Goal g : Goal.values()) {
            double w = switch (g) {
                case HOME -> c.ownHome || !d.s.budget().open || c.home() == null ? 0 : 26;
                case LOVE -> People.single(c) ? 30 + d.trait(c, Trait.KINDNESS) / 4.0 : 0;
                case CRAFT -> c.job().workplace() && c.skill(c.job()) < 90 ? 14 + d.trait(c, Trait.WIT) / 3.0 : 0;
                case WEALTH -> d.s.budget().open ? d.trait(c, Trait.AMBITION) / 2.0 : 0;
                case FRIENDS -> f.friend.isEmpty() ? 34 : 0;
                case PEACE -> foe(d, c) == null ? 0 : d.trait(c, Trait.KINDNESS) * .7;
                case REVENGE -> foe(d, c) == null ? 0 : (100 - d.trait(c, Trait.KINDNESS)) * .7;
                case ESCAPE -> leaves(d, c, town) ? c.mood < 35 ? 45 : d.trait(c, Trait.COURAGE) / 3.0 : 0;
                case OFFICE -> d.trait(c, Trait.AMBITION) >= 65 && c.years >= 25 ? 30 : 0;
            };
            // Čo práve skončilo, hneď znova nezačne.
            if (w > 0 && !f.steps.isEmpty() && f.steps.getLast().key.endsWith(g.name().toLowerCase(java.util.Locale.ROOT))) w /= 4;
            w *= .5 + d.r.nextDouble();
            if (w > most) {
                most = w;
                best = g;
            }
        }
        if (best == null) return;
        Citizen with = switch (best) {
            case LOVE -> sweetheart(d, c, town);
            case PEACE, REVENGE -> foe(d, c);
            case FRIENDS -> town.size() < 2 ? null : like(d, c, town);
            default -> null;
        };
        if (with == null && (best == Goal.LOVE || best == Goal.FRIENDS)) best = Goal.CRAFT;
        f.aim(best, with == null ? "" : with.id().toString(), with == null ? "" : with.fullName(), d.day);
        m.feel(Emotion.AMBITION, best == Goal.OFFICE ? 40 : 10, "", "", "", d.day);
    }

    private static boolean leaves(Day d, Citizen c, List<Citizen> town) {
        return town.size() >= LEAVERS_FROM && c.role() != Role.FOUNDER && c.job() != Job.HOST && c.job() != Job.STEWARD && c.grief == 0
                && d.away() < Math.max(1, town.size() / 12);
    }

    /** S kým je najviac pohádaný; {@code null} = s nikým. */
    static @Nullable Citizen foe(Day d, Citizen c) {
        Citizen worst = null;
        int least = -8;
        for (var e : d.mind(c).ties.entrySet()) {
            Citizen o = d.byId.get(e.getKey());
            int v = e.getValue().trust / 2 + e.getValue().affection;
            if (o != null && o != c && !o.child() && !o.away && v < least) {
                least = v;
                worst = o;
            }
        }
        return worst;
    }

    private static @Nullable Citizen sweetheart(Day d, Citizen c, List<Citizen> town) {
        Citizen best = null;
        double most = -1e9;
        for (Citizen o : town) {
            if (o == c || !People.single(o) || Math.abs(o.years - c.years) > 12 || !People.drawn(c, o) || !People.drawn(o, c) || People.related(c, o)) continue;
            double v = d.mind(c).tie(o.id().toString()).affection + d.r.nextInt(30) - Math.abs(o.years - c.years);
            if (v > most) {
                most = v;
                best = o;
            }
        }
        return best;
    }

    private static Citizen like(Day d, Citizen c, List<Citizen> town) {
        Citizen best = null;
        double most = -1e9;
        for (int i = 0; i < 6; i++) {
            Citizen o = town.get(d.r.nextInt(town.size()));
            if (o == c || o.id().equals(c.partner)) continue;
            double v = d.mind(c).tie(o.id().toString()).affection + (c.work() != null && c.work().equals(o.work()) ? 15 : 0) - Math.abs(d.trait(c, Trait.WIT) - d.trait(o, Trait.WIT)) / 4.0;
            if (v > most) {
                most = v;
                best = o;
            }
        }
        return best;
    }

    private static void done(Day d, Citizen c, Fate f) {
        f.tell(d.day, "dream." + f.goal.name().toLowerCase(java.util.Locale.ROOT), f.name);
        d.happen(c, Happening.DREAM, null);
        f.goal = null;
    }

    private static void pursue(Day d, Citizen c, Fate f, List<Citizen> town) {
        if (f.goal == null) return;
        Citizen with = f.with.isEmpty() ? null : d.byId.get(f.with);
        if (!f.with.isEmpty() && (with == null || with.away)) {
            f.goal = null;
            return;
        }
        String me = c.id().toString();
        switch (f.goal) {
            case HOME -> {
                long price = Math.max(1, d.s.budget().homePrice(d.wage, 2));
                job(d, c, town);
                f.progress = (int) Math.min(99, c.purse() * 100 / price);
                if (f.progress >= 70 && f.progress < 99) borrow(d, c, f, price - c.purse());
                if (c.ownHome) done(d, c, f);
            }
            case WEALTH -> {
                long want = d.wage * 25;
                job(d, c, town);
                if (d.day - f.since == 3) borrow(d, c, f, d.wage * 2);
                f.progress = (int) Math.min(100, c.purse() * 100 / want);
                if (f.progress >= 100) {
                    for (Citizen o : near(d, c, town)) d.mind(o).learn(Rumor.Topic.RICH, me, c.fullName(), d.day);
                    done(d, c, f);
                }
            }
            case CRAFT -> {
                if (!c.job().workplace()) {
                    f.goal = null;
                    return;
                }
                if (d.day % 2 == 0) c.practice();
                f.progress = Math.min(100, c.skill(c.job()) * 100 / 90);
                if (f.progress >= 100) {
                    d.event(LifeEvent.Kind.MASTER, c, "");
                    done(d, c, f);
                }
            }
            case FRIENDS -> {
                int more = 2 + d.trait(c, Trait.KINDNESS) / 25;
                d.mind(c).bond(f.with, f.name, more, more, d.day);
                d.mind(with).bond(me, c.fullName(), more, more, d.day);
                f.progress = Math.clamp(d.mind(c).tie(f.with).affection * 100L / 30, 0, 100);
                if (f.progress >= 100) done(d, c, f);
            }
            case LOVE -> love(d, c, f, with);
            case PEACE -> {
                f.progress = Math.min(100, f.progress + 8 + d.trait(c, Trait.KINDNESS) / 8);
                if (f.progress < 100) return;
                if (d.trait(with, Trait.STUBBORN) > 75 && d.r.nextBoolean()) {
                    f.tell(d.day, "refused_peace", f.name);
                    f.goal = null;
                    return;
                }
                d.happen(c, Happening.RECONCILED, with);
                d.happen(with, Happening.RECONCILED, c);
                Fate w = d.book.of(with.id());
                if (w != null) w.tell(d.day, "dream.peace", c.fullName());
                done(d, c, f);
            }
            case REVENGE -> {
                f.progress = Math.min(100, f.progress + 6 + d.trait(c, Trait.TEMPER) / 8);
                if (f.progress < 100) return;
                // Pomsta suseda: pustí do sveta výmysel, alebo ho okradne.
                if (d.trait(c, Trait.HONESTY) < 35 && steal(d, c, f, with)) f.tell(d.day, "stole", f.name);
                else for (Citizen o : near(d, c, town)) if (o != with) {
                    d.mind(o).learn(d.r.nextBoolean() ? Rumor.Topic.CRUEL : Rumor.Topic.CRIME, f.with, f.name, d.day);
                    d.mind(o).bond(f.with, f.name, -8, -4, d.day);
                }
                done(d, c, f);
            }
            case OFFICE -> {
                d.mind(c).feel(Emotion.AMBITION, 20, "", "", "", d.day);
                f.progress = c.job() == Job.STEWARD || d.mind(c).level(Emotion.LOYALTY, d.day) > 60 ? 100 : Math.min(95, f.progress + 3);
                if (c.job() == Job.STEWARD) done(d, c, f);
            }
            case ESCAPE -> {
                f.progress = Math.min(100, f.progress + 15 + (c.mood < 35 ? 15 : 0));
                if (f.progress >= 100) {
                    if (leaves(d, c, town)) go(d, c, f, 8 + d.r.nextInt(10));
                    f.goal = null;
                }
            }
        }
    }

    private static List<Citizen> near(Day d, Citizen c, List<Citizen> town) {
        List<Citizen> out = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Citizen o = town.get(d.r.nextInt(town.size()));
            if (o != c && !out.contains(o)) out.add(o);
        }
        return out;
    }

    /** Práca navyše u bohatšieho suseda. */
    private static void job(Day d, Citizen c, List<Citizen> town) {
        Citizen o = town.get(d.r.nextInt(town.size()));
        if (o != c && o.purse() > c.purse() * 2 && o.purse() > d.wage * 3) d.hand(o, c, Math.max(1, d.wage / 5));
    }

    private static void love(Day d, Citizen c, Fate f, Citizen with) {
        if (c.partner != null || with.partner != null || !People.single(with)) {
            // Niekto bol rýchlejší.
            if (c.partner == null) {
                d.happen(c, Happening.HEARTBREAK, with);
                f.tell(d.day, "late", f.name);
            }
            f.goal = null;
            return;
        }
        String me = c.id().toString();
        int spark = 3 + d.trait(c, Trait.KINDNESS) / 25 - Math.abs(d.trait(c, Trait.TEMPER) - d.trait(with, Trait.TEMPER)) / 30 + d.r.nextInt(4);
        d.mind(c).bond(f.with, f.name, 2, 5, d.day);
        d.mind(with).bond(me, c.fullName(), 2, spark, d.day);
        f.progress = Math.min(100, f.progress + 9 + d.trait(c, Trait.COURAGE) / 12);
        if (f.progress < 100) return;
        if (d.mind(with).tie(me).affection >= 22) {
            People.marry(c, with);
            d.wed.add(c);
            d.wed.add(with);
            d.event(LifeEvent.Kind.WEDDING, c, with.fullName());
            Fate w = d.book.of(with.id());
            if (w != null) {
                w.tell(d.day, "dream.love", c.fullName());
                if (w.goal == Goal.LOVE) w.goal = null;
            }
            done(d, c, f);
        } else {
            d.happen(c, Happening.HEARTBREAK, with);
            f.tell(d.day, "refused", f.name);
            f.goal = null;
        }
    }

    /** Pár, v ktorom sa už obaja nemajú radi, sa rozíde. */
    private static void split(Day d, Citizen c, Fate f) {
        Citizen p = c.partner == null ? null : d.byId.get(c.partner.toString());
        if (p == null || p.away || c.id().compareTo(p.id()) > 0) return;
        Mind.Tie a = d.mind(c).tie(p.id().toString()), b = d.mind(p).tie(c.id().toString());
        if (a.affection > -12 && b.affection > -12 || a.affection + b.affection > -20) return;
        part(d, c, p);
    }

    /** Rozídu sa: smútok, reči a niekedy odchod. */
    public static void part(Day d, Citizen c, Citizen p) {
        c.partner = null;
        p.partner = null;
        d.happen(c, Happening.HEARTBREAK, p);
        d.happen(p, Happening.HEARTBREAK, c);
        for (Citizen x : List.of(c, p)) {
            Fate f = d.book.of(x.id());
            if (f != null) f.tell(d.day, "split", (x == c ? p : c).fullName());
        }
        d.event(LifeEvent.Kind.SPLIT, c, p.fullName());
        d.deeds.add(new Deed(c, d.book.of(c.id()), Act.SPLIT, p, 0));
    }

    // ------------------------------------------------------------------ odchod a návrat

    private static void go(Day d, Citizen c, Fate f, int days) {
        f.back = d.day + days;
        c.away = true;
        d.away = -1;
        f.tell(d.day, "left", "");
        d.event(LifeEvent.Kind.WENT, c, "");
        d.deeds.add(new Deed(c, f, Act.LEAVE, null, 0));
    }

    private static void home(Day d, Citizen c, Fate f) {
        boolean stayed = f.back == 1;
        f.back = 0;
        c.away = false;
        Mind m = d.mind(c);
        d.happen(c, Happening.JOURNEY, null);
        m.setTrait(Trait.COURAGE, Math.min(95, d.trait(c, Trait.COURAGE) + 12));
        c.mood = Math.max(c.mood, 60);
        c.gloom = 0;
        if (!stayed) d.event(LifeEvent.Kind.BACK, c, "");
        if (f.arc != null && f.arc.stage == 1) {
            f.arc.stage = 2;
            f.arc.next = d.day + 1;
            f.garb = f.arc.path.garb();
            f.tell(d.day, "path." + f.arc.path.key(), f.arc.who);
        } else {
            f.garb = "";
            f.tell(d.day, "returned", "");
        }
        for (Citizen o : d.all) if (!o.child() && o != c && d.r.nextInt(6) == 0) d.mind(o).learn(Rumor.Topic.BACK, c.id().toString(), c.fullName(), d.day);
        d.deeds.add(new Deed(c, f, Act.RETURN, null, 0));
    }

    // ------------------------------------------------------------------ návrat za hráčom

    /** Pamätá si ešte, prečo sa vracia? Vymazaná spomienka (Architekt) alebo zmierenie príbeh ukončia. */
    static boolean holds(Mind m, Arc a, long day) {
        boolean memory = a.cause.isEmpty() || m.memories.stream().anyMatch(x -> x.key.equals(a.cause) && x.about.equals(a.about));
        if (!memory) return false;
        return a.foe ? m.tie(a.about).trust < 0 : m.tie(a.about).trust > 0;
    }

    private static void arc(Day d, Citizen c, Fate f) {
        Mind m = d.mind(c);
        Arc a = f.arc;
        if (a == null || !a.live()) {
            if (c.role() == Role.GUEST || d.arcs() >= ARCS) return;
            for (Mind.Feeling x : m.felt(d.day)) {
                boolean foe = (x.emotion == Emotion.REVENGE || x.emotion == Emotion.INJUSTICE) && x.at(d.day) >= GRUDGE, friend = x.emotion == Emotion.LOYALTY && x.at(d.day) >= GRATITUDE;
                if (!foe && !friend || x.about.isEmpty() || x.cause.isEmpty() || !d.player.test(x.about)) continue;
                // Za to isté sa nevracia dvakrát.
                if (a != null && a.about.equals(x.about) && a.cause.equals(x.cause) && a.foe == foe) continue;
                if (foe != m.tie(x.about).trust < 0) continue;
                start(d, c, f, foe, x.about, x.who, x.cause, false);
                return;
            }
            return;
        }
        if (!holds(m, a, d.day)) {
            a.stage = 3;
            f.garb = "";
            f.tell(d.day, a.foe ? "let_go" : "settled", a.who);
            return;
        }
        if (d.day < a.next) return;
        if (a.stage == 0) {
            a.stage = 1;
            // Zakladateľ osadu neopustí, zmení sa doma.
            if (c.role() == Role.FOUNDER || c.job() == Job.HOST) {
                f.back = 1;
                home(d, c, f);
            } else go(d, c, f, 6 + d.r.nextInt(6));
        } else if (a.stage == 2) {
            a.next = d.day + 5;
            // Bez odpovede po čase prestane sám; dovtedy sa ozve každých päť dní.
            if (++a.strikes > 6) {
                a.stage = 3;
                f.garb = "";
                f.tell(d.day, "tired", a.who);
            } else d.deeds.add(new Deed(c, f, Act.STRIKE, null, 0));
        }
    }

    static void start(Day d, Citizen c, Fate f, boolean foe, String about, String who, String cause, boolean heir) {
        Arc a = new Arc();
        a.foe = foe;
        a.about = about;
        a.who = who;
        a.cause = cause;
        a.heir = heir;
        a.next = d.day + 2 + d.r.nextInt(3);
        a.path = foe ? path(d, c) : Path.PATRON;
        f.arc = a;
        d.arcs = -1;
        f.goal = null;
        if (foe && !heir) {
            f.garb = "beggar";
            f.tell(d.day, "fall", who);
        } else f.tell(d.day, foe ? "vow" : "grateful", who);
    }

    /** Čím sa stane: rozhodne najsilnejšia črta. */
    static Path path(Day d, Citizen c) {
        int[] v = {d.trait(c, Trait.AMBITION), (d.trait(c, Trait.COURAGE) + d.trait(c, Trait.TEMPER)) / 2 + 4, d.trait(c, Trait.WIT), (d.trait(c, Trait.AMBITION) + d.trait(c, Trait.WIT)) / 2, 85 - d.trait(c, Trait.HONESTY)};
        int best = 0;
        for (int i = 0; i < v.length; i++) {
            v[i] += d.r.nextInt(16);
            if (v[i] > v[best]) best = i;
        }
        return Path.values()[best];
    }

    /** Smrť: silný hnev alebo vďaka voči hráčovi prejde na dospelé dieťa, ak ju ešte samo necíti. Vráti dedičov. */
    public static List<Citizen> inherit(Day d, Citizen dead, Mind old) {
        List<Citizen> out = new ArrayList<>();
        Fate gone = d.book.of(dead.id());
        for (Mind.Feeling x : old.felt(d.day)) {
            boolean foe = x.emotion == Emotion.REVENGE;
            if (!foe && x.emotion != Emotion.LOYALTY || x.at(d.day) < 25 || x.cause.isEmpty() || !d.player.test(x.about)) continue;
            for (Citizen k : d.all) {
                if (!k.parents.contains(dead.id()) || k.child() || out.contains(k)) continue;
                Mind m = d.mind(k);
                m.feel(x.emotion, Math.max(45, x.at(d.day) * .8), x.about, x.who, x.cause, d.day);
                m.bond(x.about, x.who, old.tie(x.about).trust / 2, old.tie(x.about).affection / 2, d.day);
                m.remember(x.cause, x.who, x.about, foe ? -50 : 50, d.day);
                Fate f = d.book.fates.computeIfAbsent(k.id().toString(), i -> new Fate());
                f.tell(d.day, foe ? "heir_grudge" : "heir_thanks", dead.fullName());
                if (gone != null && gone.arc != null && gone.arc.live() && gone.arc.about.equals(x.about) && (f.arc == null || !f.arc.live())) {
                    start(d, k, f, foe, x.about, x.who, x.cause, true);
                    f.arc.company = gone.arc.company;
                    gone.arc.stage = 3;
                }
                out.add(k);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ tajomstvá

    /** Ide tejto noci niekam potajomky? Každú tretiu noc, kým sa tajomstvo nevyrieši; členovia kultu všetci v tú istú. */
    public static boolean prowls(Fate f, UUID id, long day) { return f.hidden != Hidden.NONE && f.hidden != Hidden.ACOLYTE && !f.exposed && f.back == 0 && Math.floorMod((f.hidden == Hidden.CULTIST ? 0 : id.hashCode()) + day, 3L) == 0; }

    private static void hidden(Day d, Citizen c, Fate f, List<Citizen> town) {
        if (f.hidden == Hidden.NONE || f.exposed || d.day < f.deed) return;
        f.deed = d.day + 5 + d.r.nextInt(4);
        switch (f.hidden) {
            case THIEF -> {
                Citizen victim = null;
                for (Citizen o : near(d, c, town)) if (!o.id().equals(c.partner) && (victim == null || o.purse() > victim.purse())) victim = o;
                if (victim != null) steal(d, c, f, victim);
            }
            case SMUGGLER -> {
                Citizen o = town.get(d.r.nextInt(town.size()));
                if (o != c) d.hand(o, c, Math.min(d.wage / 4, o.purse() / 10));
            }
            case GAMBLER -> {
                Citizen o = town.get(d.r.nextInt(town.size()));
                if (o == c) return;
                boolean won = d.r.nextInt(100) < 40;
                long bet = Math.min(d.wage, (won ? o : c).purse() / 4);
                if (bet > 0) d.hand(won ? o : c, won ? c : o, bet);
                d.happen(c, won ? Happening.CASINO_WON : Happening.CASINO_LOST, null);
                if (!won && c.purse() < d.wage / 2) borrow(d, c, f, d.wage);
            }
            case AFFAIR -> {
                if (c.partner == null) {
                    f.hidden = Hidden.NONE;
                    return;
                }
                d.mind(c).bond(c.partner.toString(), "", 0, -2, d.day);
            }
            default -> d.mind(c).feel(Emotion.CONTENT, 12, "", "", "", d.day);
        }
    }

    /** Potichu vezme desatinu úspor, najviac dennú mzdu. Okradnutý nevie kto; občas zlodeja niekto z osady vidí. */
    private static boolean steal(Day d, Citizen c, Fate f, Citizen victim) {
        long sum = Math.min(d.wage, victim.purse() / 10);
        if (sum <= 0 || !d.hand(victim, c, sum)) return false;
        d.happen(victim, Happening.ROBBED, null);
        if (d.r.nextInt(100) < 25) {
            Citizen eye = d.all.get(d.r.nextInt(d.all.size()));
            if (eye != c && !eye.child() && !eye.away) d.mind(eye).learn(Rumor.Topic.SECRET, c.id().toString(), c.fullName(), d.day);
        }
        d.deeds.add(new Deed(c, f, Act.THEFT, victim, sum));
        return true;
    }
}
