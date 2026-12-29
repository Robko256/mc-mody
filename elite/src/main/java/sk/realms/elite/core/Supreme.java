package sk.realms.elite.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import org.jspecify.annotations.Nullable;

/**
 * Supreme ako záznam: čo si o zakladateľovi myslí, čo od neho chce a ktoré jeho moci spia (docs/elite/02 a 18). Čistá logika bez
 * Minecraftu; čísla sveta číta cez {@link World}. Nikdy nemieri na Elitu, zakladateľove firmy ani na iného skutočného hráča.
 */
public final class Supreme {
    public static final int START = 70, WARN = 60, FIRST = 40, SECOND = 30, ALL = 20, FREE = 80, QUIET = 90;
    public static final int MEMORY = 12;
    /** Čo môže spať: Autorita (mora), Esencia (páv) a premena. */
    public static final int AUTHORITY = 1, ESSENCE = 2, CHANGE = 4, EVERYTHING = 7;

    /** Čo sa z cieľa stalo. */
    public enum End { DONE, BENT, FAILED, AGAINST, VOID }

    /** Druh cieľa: prvý na skúšku bez trestu, menší, veľký na rok, dlh za smrť, návrat mocí. */
    public enum Kind {
        TRIAL, SMALL, GREAT, DEBT, RETURN;

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
        public static Kind of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    /** Čísla rytmu; hodnoty dáva nastavenie servera (supreme/SupremeConfig). */
    public record Rules(long wealth, int steady, int half, int hold) {
        public static final Rules DEFAULT = new Rules(10_000_000, 7, 28, 7);
    }

    /** Koho sa čin týka: číslo miesta alebo firmy a jeho meno (kľúč prekladu začína mriežkou). */
    public record Target(String id, String name) {
        public static final Target NONE = new Target("", "");
    }

    /** Svet očami Supreme. {@link #GONE} = údaj už neexistuje. */
    public interface World {
        long GONE = Long.MIN_VALUE;

        /** Koho sa čin môže týkať; prázdne = teraz sa zadať nedá. Čin bez cieľa vráti {@link Target#NONE}. */
        List<Target> targets(Deed d);

        long value(Deed d, String target);

        /** Údaj, ktorý stráži podmienka ({@link Term#act} sa nepýta); {@link #GONE} = nedá sa strážiť. */
        long guard(Term t);
    }

    public static final class Oath {
        public int term;
        public long from;
        public boolean broken;

        public Term term() { return Term.of(term); }
    }

    public static final class Goal {
        public int deed, kind;
        public String target = "", name = "";
        /** Odkiaľ sa vychádza, kam sa má dôjsť a kde je údaj teraz. */
        public long from, to, now;
        /** Zostávajúce dni, celá lehota, koľko dní výsledok drží a koľko má držať. */
        public int left, days, held, hold;
        /** Koľkokrát už bol výsledok dosiahnutý a zase sa rozpadol. */
        public boolean touched;
        public List<Oath> oaths = new ArrayList<>();
        /** 1 + zvrat, 0 = ešte neprišiel. */
        public int twist;
        /** Dvojnásobný účinok na dôveru, odísť bez trestu. */
        public boolean stake, loose;

        public Deed deed() { return Deed.of(deed); }
        public Kind kind() { return Kind.of(kind); }
        public Twist turned() { return twist == 0 ? null : Twist.of(twist - 1); }
        public boolean reached() { return now != World.GONE && (deed().down() ? now <= to : now >= to); }

        /** Koľko % cesty je za ním; záporné = ide to opačne. */
        public int percent() {
            if (now == World.GONE) return 0;
            if (reached()) return 100;
            long all = to - from;
            return all == 0 ? 0 : (int) Math.clamp((now - from) * 100 / all, -100, 99);
        }

        public boolean broken() { return oaths.stream().anyMatch(o -> o.broken); }
    }

    /** Zápis do pamäti: čo chcel a ako to dopadlo. */
    public static final class Past {
        public int deed, twist, end, trust;
        public String name = "";
        public long day;
    }

    /** Vidí ho už zakladateľ (úvodná scéna) a začal sa oňho zaujímať (majetok dosiahol hranicu). */
    public boolean met, awake;
    /** Koľko dní už majetok drží nad hranicou a naposledy zistený majetok. */
    public int rich;
    public long worth;
    public int trust = START;
    /** Čo zo schopností spí. */
    public int asleep;
    /** Po siedmom zrnku útechy (docs/religion/06) sú reťaze roztrhnuté: nič už nezaspí. */
    public boolean unchained;
    public @Nullable Goal goal;
    /** Čo ponúka a čaká na odpoveď na Dvore; pri vysokej dôvere dve možnosti. */
    public List<Goal> offers = new ArrayList<>();
    /** Dni, kým sa ponuka stane cieľom sama. */
    public int patience;
    public List<Past> past = new ArrayList<>();
    /** Dni od prebudenia (deň sa počíta raz, aj keď sa čas pretočil o viac) a posledný spracovaný deň sveta. */
    public int age;
    public long day = -1;
    /** Dve túžby tohto roka (poradie v {@link Deed.Want}). */
    public int[] wants = {0, 1};
    public boolean debt, bored, refused, asked, quiet;
    /** Počítadlá činov od prijatia cieľa, v poradí {@link Term}. */
    public int[] acts = new int[Term.values().length];
    /** Kroky sprievodcu a rozohraná úvodná scéna s miestom, kam sa má hráč vrátiť. */
    public boolean called, taken, begun;
    public String home = "";
    public double[] homeAt = {};
    public int advised;
    /** Čo má povedať ústami cudzieho človeka: kľúče a ich slová. */
    public List<List<String>> voices = new ArrayList<>();
    /** Posledná veta, ktorú povedal; ostáva v okne. */
    public List<String> last = new ArrayList<>();

    public Supreme sane() {
        if (offers == null) offers = new ArrayList<>();
        if (past == null) past = new ArrayList<>();
        if (voices == null) voices = new ArrayList<>();
        if (last == null) last = new ArrayList<>();
        if (wants == null || wants.length != 2) wants = new int[] {0, 1};
        if (acts == null || acts.length != Term.values().length) acts = java.util.Arrays.copyOf(acts == null ? new int[0] : acts, Term.values().length);
        trust = Math.clamp(trust, 0, 100);
        return this;
    }

    public boolean sleeps(int what) { return !unchained && (asleep & what) != 0; }

    /** Zakladateľ niečo urobil; počíta sa len vtedy, keď beží cieľ. */
    public void act(Term t) { if (goal != null) acts[t.ordinal()]++; }

    public void say(String key, String... args) {
        List<String> v = new ArrayList<>(List.of(key));
        v.addAll(List.of(args));
        voices.add(v);
        while (voices.size() > 4) voices.removeFirst();
        last = new ArrayList<>(v);
    }

    // ------------------------------------------------------------------ deň

    /** Jeden deň sveta. Vráti {@code true}, keď sa niečo zmenilo (vždy, okrem opakovaného volania v ten istý deň). */
    public boolean onDay(long today, long worth, World w, Rules rules, Random r) {
        if (today <= day) return false;
        day = today;
        this.worth = worth;
        if (!met) return true;
        if (!awake) {
            rich = worth >= rules.wealth ? rich + 1 : 0;
            if (rich >= rules.steady) wake(w, rules, r);
            return true;
        }
        age++;
        if (goal != null) work(w, rules, r);
        else if (!offers.isEmpty() && --patience <= 0) {
            take(0, w);
            say("supreme.voice.late");
        }
        if (age % (rules.half * 2) == 0) desires(r);
        if (age % rules.half == 0) season(w, rules, r);
        return true;
    }

    /** Majetok drží dosť dlho: odteraz sa zaujíma. Prvý cieľ je na skúšku. */
    public void wake(World w, Rules rules, Random r) {
        awake = true;
        age = 0;
        trust = START;
        desires(r);
        offer(Kind.TRIAL, w, rules, r);
        say("supreme.voice.wake");
    }

    private void desires(Random r) {
        List<Integer> all = new ArrayList<>(List.of(0, 1, 2, 3, 4));
        List<Integer> was = List.of(wants[0], wants[1]);
        all.removeAll(was);
        Collections.shuffle(all, r);
        wants = new int[] {all.get(0), all.get(1)};
    }

    /** Začal sa nový polrok. */
    void season(World w, Rules rules, Random r) {
        refused = asked = false;
        if (goal != null) return;
        if (quiet) {
            quiet = false;
            return;
        }
        if (!offers.isEmpty()) return;
        if (asleep != 0) {
            offer(Kind.RETURN, w, rules, r);
            say("supreme.voice.return");
            return;
        }
        if (debt) {
            offer(Kind.DEBT, w, rules, r);
            say("supreme.voice.debt");
            return;
        }
        boolean year = age % (rules.half * 2) == 0;
        int roll = r.nextInt(100);
        if (roll < 18 && !bored) {
            bored = true;
            say("supreme.voice.bored." + r.nextInt(4));
            return;
        }
        bored = false;
        offer(year && roll < 70 ? Kind.GREAT : Kind.SMALL, w, rules, r);
        say(year ? "supreme.voice.year" : "supreme.voice.half");
    }

    // ------------------------------------------------------------------ ciele

    /** Pripraví ponuku. {@code false} = svet teraz nič vhodné neponúka (pokojný polrok). */
    public boolean offer(Kind kind, World w, Rules rules, Random r) {
        offers.clear();
        int n = kind.ordinal() <= Kind.GREAT.ordinal() && kind != Kind.TRIAL && trust >= FREE ? 2 : 1;
        for (int i = 0; i < n; i++) {
            Goal g = pick(kind, w, rules, r);
            if (g != null) offers.add(g);
        }
        patience = 7;
        return !offers.isEmpty();
    }

    private @Nullable Goal pick(Kind kind, World w, Rules rules, Random r) {
        List<Integer> used = new ArrayList<>(past.stream().map(p -> p.deed).toList());
        for (Goal g : offers) used.add(g.deed);
        List<Deed> all = new ArrayList<>(List.of(Deed.values()));
        Collections.shuffle(all, r);
        boolean bare = kind == Kind.RETURN || asleep != 0;
        // Najprv podľa túžob a bez opakovania, potom čokoľvek neopakované, nakoniec to, čo chcel najdávnejšie.
        for (int pass = 0; pass < 3; pass++) {
            if (pass == 2) all.sort(java.util.Comparator.comparingInt((Deed d) -> used.lastIndexOf(d.ordinal())));
            for (Deed d : all) {
                if (bare && !d.bare || pass < 2 && used.contains(d.ordinal()) || offers.stream().anyMatch(g -> g.deed == d.ordinal())) continue;
                if (pass == 0 && !d.wants.contains(Deed.Want.of(wants[0])) && !d.wants.contains(Deed.Want.of(wants[1]))) continue;
                Goal g = make(d, kind, w, rules, r);
                if (g != null) return g;
            }
        }
        return null;
    }

    /** Zloží cieľ z daného činu; {@code null} = vo svete sa ho nemá čoho chytiť. */
    public @Nullable Goal make(Deed d, Kind kind, World w, Rules rules, Random r) {
        List<Target> to = w.targets(d);
        if (to.isEmpty()) return null;
        Target t = to.get(r.nextInt(to.size()));
        long from = w.value(d, t.id());
        if (from == World.GONE) return null;
        Goal g = new Goal();
        g.deed = d.ordinal();
        g.kind = kind.ordinal();
        g.target = t.id();
        g.name = t.name();
        g.from = g.now = from;
        g.to = d.goal(from, switch (kind) { case GREAT -> 150; case TRIAL, RETURN -> 60; default -> 100; });
        if (g.reached()) return null;
        g.hold = kind == Kind.TRIAL || kind == Kind.RETURN ? Math.max(1, rules.hold / 2) : rules.hold;
        g.days = g.left = Math.max(g.hold + 3, kind == Kind.GREAT ? rules.half * 2 - 1 : rules.half - 1);
        Oath o = oath(g, w, r);
        if (o != null) g.oaths.add(o);
        return g;
    }

    private static @Nullable Oath oath(Goal g, World w, Random r) {
        List<Term> all = new ArrayList<>(EnumSet.complementOf(g.deed().bars.isEmpty() ? EnumSet.noneOf(Term.class) : EnumSet.copyOf(g.deed().bars)));
        all.removeIf(t -> g.oaths.stream().anyMatch(o -> o.term == t.ordinal()) || g.kind() == Kind.RETURN && !t.bare());
        Collections.shuffle(all, r);
        for (Term t : all) {
            long from = t.act ? 0 : w.guard(t);
            if (from == World.GONE) continue;
            Oath o = new Oath();
            o.term = t.ordinal();
            o.from = from;
            return o;
        }
        return null;
    }

    /** Prijme ponuku; svet sa odvtedy mohol pohnúť, preto sa vychádza z dnešného stavu. */
    public boolean take(int i, World w) {
        if (goal != null || i < 0 || i >= offers.size()) return false;
        Goal g = offers.get(i);
        long now = w.value(g.deed(), g.target);
        offers.clear();
        if (now == World.GONE) return false;
        long by = g.to - g.from;
        if (g.deed() != Deed.PEACE && g.deed() != Deed.CHANCELLOR) {
            g.from = now;
            g.to = Math.max(0, g.deed().unit == Deed.Unit.PERCENT ? Math.min(95, now + by) : now + by);
        }
        g.now = now;
        for (Oath o : g.oaths) o.from = o.term().act ? 0 : w.guard(o.term());
        java.util.Arrays.fill(acts, 0);
        goal = g;
        taken = true;
        if (g.kind() == Kind.DEBT) debt = false;
        return true;
    }

    /** Odmietnutie: raz za polrok, len pri vysokej dôvere a nikdy nie dlh, skúšku ani návrat. */
    public boolean mayRefuse() { return !offers.isEmpty() && trust >= FREE && !refused && offers.stream().allMatch(g -> g.kind() == Kind.SMALL || g.kind() == Kind.GREAT); }

    public boolean refuse() {
        if (!mayRefuse()) return false;
        offers.clear();
        return refused = true;
    }

    public boolean mayRest() { return awake && trust >= QUIET && !quiet && goal == null && offers.isEmpty() && asleep == 0 && !debt; }

    public boolean mayAsk() { return awake && trust >= FREE && !asked; }

    private void work(World w, Rules rules, Random r) {
        Goal g = goal;
        g.now = w.value(g.deed(), g.target);
        if (g.now == World.GONE) {
            end(End.VOID, w, rules, r);
            return;
        }
        for (Oath o : g.oaths) if (!o.broken) {
            long now = o.term().act ? acts[o.term] : w.guard(o.term());
            if (now != World.GONE && o.term().broken(o.from, now)) {
                o.broken = true;
                say("supreme.voice.broken", "#supreme.term." + o.term().key());
            }
        }
        g.left--;
        if (g.reached()) {
            g.held++;
            g.touched = true;
        } else g.held = 0;
        if (g.held >= g.hold) {
            end(g.broken() ? End.BENT : End.DONE, w, rules, r);
            return;
        }
        if (g.left <= 0) {
            end(g.touched ? End.BENT : g.percent() <= -50 ? End.AGAINST : End.FAILED, w, rules, r);
            return;
        }
        if (g.twist == 0 && g.left <= g.days / 2 && g.kind() != Kind.TRIAL && g.kind() != Kind.RETURN) twist(w, r);
    }

    /** Zvrat v polovici lehoty; posledných dvanásť sa neopakuje. */
    void twist(World w, Random r) {
        Goal g = goal;
        List<Twist> all = new ArrayList<>(List.of(Twist.values()));
        Collections.shuffle(all, r);
        for (Past p : past) if (p.twist > 0) all.remove(Twist.of(p.twist - 1));
        all.removeIf(t -> (t == Twist.MORE || t == Twist.LESS) && (g.deed() == Deed.PEACE || g.deed() == Deed.CHANCELLOR || Math.abs(g.to - g.from) < 4) || (t == Twist.SWAP || t == Twist.WAIVE || t == Twist.MERCY) && g.oaths.isEmpty()
                || t == Twist.MERCY && !g.broken() || t == Twist.SOONER && g.left < g.hold + 8 || t == Twist.BORED && g.percent() > 40);
        if (all.isEmpty()) return;
        turn(all.getFirst(), w, r);
    }

    /** Urobí zvrat; čo sa má stať vo svete, urobí supreme/SupremeService podľa {@link Twist#world}. */
    public void turn(Twist t, World w, Random r) {
        Goal g = goal;
        g.twist = t.ordinal() + 1;
        long by = (g.to - g.from) / 4;
        switch (t) {
            case SOONER -> g.left = Math.max(g.hold + 4, g.left * 3 / 4);
            case LATER -> g.left += Math.max(3, g.days / 4);
            case MORE -> g.to += by;
            case LESS -> g.to -= by;
            case HOLD -> {
                g.hold += 3;
                g.left += 3;
            }
            case EXTRA -> {
                Oath o = oath(g, w, r);
                if (o != null) fresh(g, o);
            }
            case SWAP -> {
                g.oaths.removeFirst();
                Oath o = oath(g, w, r);
                if (o != null) fresh(g, o);
            }
            case WAIVE -> g.oaths.removeFirst();
            case MERCY -> g.oaths.forEach(o -> {
                o.broken = false;
                o.from = o.term().act ? acts[o.term] : w.guard(o.term());
            });
            case STAKE -> g.stake = true;
            case BORED -> g.loose = true;
            default -> { }
        }
        say("supreme.twist." + t.key(), g.name);
    }

    /** Nová podmienka platí odteraz, nie spätne. */
    private void fresh(Goal g, Oath o) {
        if (o.term().act) o.from = acts[o.term];
        g.oaths.add(o);
    }

    /** Vzdá sa cieľa; po zvrate BORED bez trestu, inak ako nesplnený. */
    public boolean leave(World w, Rules rules, Random r) {
        if (goal == null) return false;
        end(goal.loose ? End.VOID : End.FAILED, w, rules, r);
        return true;
    }

    /** O koľko % sa pohne dôvera. */
    static int weigh(Goal g, End e) {
        int by = switch (e) {
            case DONE -> 12;
            case BENT -> -6;
            case FAILED -> -18 + 8 * Math.max(0, g.percent()) / 100;
            case AGAINST -> -35;
            case VOID -> 0;
        };
        return g.stake ? by * 2 : by;
    }

    public void end(End e, World w, Rules rules, Random r) {
        Goal g = goal;
        goal = null;
        Past p = new Past();
        p.deed = g.deed;
        p.twist = g.twist;
        p.name = g.name;
        p.end = e.ordinal();
        p.day = day;
        if (g.kind() == Kind.RETURN) {
            if (e == End.DONE || e == End.BENT) {
                asleep = 0;
                trust = START;
                say("supreme.voice.returned");
            } else {
                // Úloha na návrat sa dá skúšať znova, kým sa nepodarí.
                offer(Kind.RETURN, w, rules, r);
                say("supreme.voice.again");
            }
        } else if (g.kind() == Kind.TRIAL) say(e == End.DONE ? "supreme.voice.trial" : "supreme.voice.trial_no");
        else {
            p.trust = weigh(g, e);
            trust = Math.clamp(trust + p.trust, 0, 100);
            say("supreme.end." + e.name().toLowerCase(java.util.Locale.ROOT));
            if (p.trust < 0) punish(g, w, rules, r);
        }
        past.add(p);
        while (past.size() > MEMORY) past.removeFirst();
    }

    /** Klesla dôvera: varovanie, alebo zaspí časť moci. Nič sa neodoberá navždy a Elita sa to nedozvie. */
    private void punish(Goal g, World w, Rules rules, Random r) {
        int was = asleep;
        if (trust < ALL) asleep = EVERYTHING;
        else {
            if (trust < FIRST && asleep == 0) asleep = r.nextBoolean() ? AUTHORITY : ESSENCE;
            if (trust < SECOND && Integer.bitCount(asleep) == 1) asleep = AUTHORITY | ESSENCE;
        }
        if (asleep != was) {
            say(asleep == EVERYTHING ? "supreme.voice.sleep_all" : "supreme.voice.sleep");
            offer(Kind.RETURN, w, rules, r);
        } else if (trust < WARN) say("supreme.voice.warn");
    }

    /** Vrátil zakladateľa zo smrti. Pred prebudením za to nič nechce. */
    public boolean spared() {
        act(Term.NO_DEATH);
        if (!awake || debt || goal != null && goal.kind() == Kind.DEBT) return false;
        debt = true;
        last = new ArrayList<>(List.of("supreme.voice.owe"));
        return true;
    }

    /** Čo sa zvonka pozná z dôvery: 0 pozastavený, 1 varovaný, 2 v poriadku, 3 voľný. */
    public int mood() { return asleep != 0 ? 0 : trust < WARN ? 1 : trust < FREE ? 2 : 3; }
}
