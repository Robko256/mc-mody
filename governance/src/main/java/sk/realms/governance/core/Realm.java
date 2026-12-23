package sk.realms.governance.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Všetky štáty na serveri a pravidlá, podľa ktorých sa menia. Bez Minecraftu, aby sa dali testovať samostatne. */
public final class Realm {
    /** Rada sa obnovuje raz za 28 herných dní; uchádzači o úrady sa menia raz za 7. */
    public static final int TERM = 28, WEEK = 7, CANDIDATES = 3, MOTIONS = 40;
    /** Zmena ústavy potrebuje 60 % hlasov, menovanie nadpolovičnú väčšinu. */
    public static final int AMEND_NEEDS = 60, APPOINT_NEEDS = 51;

    public enum Refusal {
        NONE, NAME, NAME_TAKEN, HAS_STATE, OVERLAP, MONEY, NOT_HEAD, NOT_FOUND, SAME, PENDING, NOT_SOVEREIGN
    }

    public int schema = 1;
    public long lastDay = -1;
    public List<State> states = new ArrayList<>();

    public @Nullable State byId(@Nullable UUID id) {
        for (State s : states) if (s.id.equals(id)) return s;
        return null;
    }

    public @Nullable State ofHead(UUID player) {
        for (State s : states) if (s.head.equals(player)) return s;
        return null;
    }

    public @Nullable State at(int x, int z) {
        for (State s : states) if (s.contains(x, z)) return s;
        return null;
    }

    private boolean taken(String name, @Nullable State except) {
        return states.stream().anyMatch(s -> s != except && s.name.equalsIgnoreCase(name));
    }

    // ------------------------------------------------------------------ založenie

    /** Dá sa tu štát založiť? Peniaze overí volajúci. */
    public Refusal check(UUID player, String name, int x, int z, int radius) {
        if (Text.clean(name, State.MAX_NAME).length() < 2) return Refusal.NAME;
        if (taken(Text.clean(name, State.MAX_NAME), null)) return Refusal.NAME_TAKEN;
        if (ofHead(player) != null || states.stream().anyMatch(s -> s.founder.equals(player))) return Refusal.HAS_STATE;
        if (states.stream().anyMatch(s -> s.overlaps(x, z, radius))) return Refusal.OVERLAP;
        return Refusal.NONE;
    }

    public State found(UUID player, String playerName, String name, Constitution constitution, Flag flag, int x, int y, int z, int radius, int population, long day) {
        return found(UUID.randomUUID(), player, playerName, name, constitution, flag, x, y, z, radius, population, day);
    }

    /** Povahy ľudí v štáte závisia od {@code id}; testy ho zadávajú, aby mali vždy rovnaký výsledok. */
    State found(UUID id, UUID player, String playerName, String name, Constitution constitution, Flag flag, int x, int y, int z, int radius, int population, long day) {
        State s = new State();
        s.id = id;
        s.name = Text.clean(name, State.MAX_NAME);
        s.founder = s.head = player;
        s.founderName = s.headName = playerName;
        s.founded = day;
        s.x = x;
        s.y = y;
        s.z = z;
        s.radius = radius;
        s.flag = flag.clean();
        s.population = population;
        s.constitution = constitution.copy().clean();
        s.constitution.version = 1;
        s.constitution.since = day;
        Random r = new Random(s.id.getMostSignificantBits());
        candidates(s, r, day);
        // Súd je povinný od prvého dňa: prvým sudcom je najpoctivejší z uchádzačov.
        s.judge = s.judges.stream().max(java.util.Comparator.comparingInt(p -> p.honesty)).orElseThrow();
        s.judges.remove(s.judge);
        s.judge.since = day;
        renewCouncil(s, r, day);
        s.record(day, "founded", s.name, playerName);
        s.record(day, "judge", s.judge.name);
        states.add(s);
        return s;
    }

    private static void candidates(State s, Random r, long day) {
        s.chancellors = new ArrayList<>();
        s.judges = new ArrayList<>();
        for (int i = 0; i < CANDIDATES; i++) {
            s.chancellors.add(Person.random(r, day));
            s.judges.add(Person.random(r, day));
        }
        s.candidatesSince = day;
    }

    private static void renewCouncil(State s, Random r, long day) {
        s.council.clear();
        s.councilSince = day;
        if (!s.constitution.council) return;
        int seats = Seats.forPopulation(s.population);
        for (int i = 0; i < seats; i++) s.council.add(Person.random(r, day));
    }

    // ------------------------------------------------------------------ hlava štátu

    public Refusal rename(State s, UUID player, String name) {
        if (!s.head.equals(player)) return Refusal.NOT_HEAD;
        String t = Text.clean(name, State.MAX_NAME);
        if (t.length() < 2) return Refusal.NAME;
        if (t.equals(s.name)) return Refusal.SAME;
        if (taken(t, s)) return Refusal.NAME_TAKEN;
        s.name = t;
        return Refusal.NONE;
    }

    public Refusal setFlag(State s, UUID player, Flag flag, long day) {
        if (!s.head.equals(player)) return Refusal.NOT_HEAD;
        if (flag.clean().code().equals(s.flag.code())) return Refusal.SAME;
        s.flag = flag;
        s.record(day, "flag");
        return Refusal.NONE;
    }

    /** Kto teraz naozaj rozhodne: úrad bez človeka alebo prázdna rada nerozhodujú, zastúpi ich hlava štátu. */
    public static Holder decider(State s, Power p) {
        Holder h = s.constitution.holder(p);
        return Voting.voters(s, h).isEmpty() ? Holder.HEAD : h;
    }

    /** Návrh zmeny ústavy. Ak rozhoduje hlava štátu, platí hneď; inak sa hlasuje na začiatku ďalšieho dňa. */
    public Refusal amend(State s, UUID player, Constitution draft, long day) {
        if (!s.head.equals(player)) return Refusal.NOT_HEAD;
        Constitution clean = draft.copy().clean();
        if (clean.same(s.constitution)) return Refusal.SAME;
        if (s.open(Motion.Kind.AMEND) != null) return Refusal.PENDING;
        Motion m = new Motion();
        m.kind = Motion.Kind.AMEND;
        m.draft = clean;
        m.needed = AMEND_NEEDS;
        submit(s, m, decider(s, Power.AMEND), day);
        return Refusal.NONE;
    }

    /** Menovanie kancelára alebo sudcu z uchádzačov. */
    public Refusal appoint(State s, UUID player, Motion.Kind office, int candidate, long day) {
        if (!s.head.equals(player)) return Refusal.NOT_HEAD;
        List<Person> pool = office == Motion.Kind.JUDGE ? s.judges : s.chancellors;
        if (office == Motion.Kind.AMEND || candidate < 0 || candidate >= pool.size()) return Refusal.NOT_FOUND;
        if (s.open(office) != null) return Refusal.PENDING;
        Motion m = new Motion();
        m.kind = office;
        m.person = pool.get(candidate);
        m.needed = APPOINT_NEEDS;
        // Kancelár nerozhoduje o svojom nástupcovi; toho vyberie rada, alebo hlava štátu.
        Holder h = decider(s, Power.APPOINT);
        if (office == Motion.Kind.CHANCELLOR && h == Holder.GOVERNMENT) h = s.council.isEmpty() ? Holder.HEAD : Holder.COUNCIL;
        submit(s, m, h, day);
        return Refusal.NONE;
    }

    private void submit(State s, Motion m, Holder holder, long day) {
        m.id = s.nextMotion++;
        m.day = day;
        m.holder = holder;
        s.motions.add(m);
        if (s.motions.size() > MOTIONS) s.motions.removeFirst();
        if (holder == Holder.HEAD) finish(s, m, Motion.Status.PASSED, day);
        else s.record(day, "motion." + m.kind.name().toLowerCase(java.util.Locale.ROOT), m.person == null ? "" : m.person.name);
    }

    public Refusal withdraw(State s, UUID player, int motion) {
        Motion m = s.motion(motion);
        if (!s.head.equals(player)) return Refusal.NOT_HEAD;
        if (m == null || m.status != Motion.Status.OPEN) return Refusal.NOT_FOUND;
        m.status = Motion.Status.WITHDRAWN;
        return Refusal.NONE;
    }

    /** Suverénny režim: zakladateľ presadí čakajúci alebo práve zamietnutý návrh. V kronike to ostane. */
    public Refusal force(State s, UUID player, int motion, long day) {
        Motion m = s.motion(motion);
        if (!s.founder.equals(player)) return Refusal.NOT_HEAD;
        if (s.constitution.regime != Regime.SOVEREIGN) return Refusal.NOT_SOVEREIGN;
        if (m == null || m.status != Motion.Status.OPEN && !(m.status == Motion.Status.REJECTED && m == s.motions.getLast())) return Refusal.NOT_FOUND;
        finish(s, m, Motion.Status.FORCED, day);
        return Refusal.NONE;
    }

    private void finish(State s, Motion m, Motion.Status status, long day) {
        m.status = status;
        m.decided = day;
        String how = status == Motion.Status.FORCED ? "forced" : m.holder.name().toLowerCase(java.util.Locale.ROOT);
        if (status == Motion.Status.REJECTED) {
            s.record(day, "rejected", Integer.toString(m.percent()));
            return;
        }
        if (m.kind == Motion.Kind.AMEND && m.draft != null) {
            boolean council = s.constitution.council;
            s.past.add(s.constitution);
            Constitution next = m.draft.copy();
            next.version = s.constitution.version + 1;
            next.since = day;
            s.constitution = next;
            if (council != next.council) renewCouncil(s, new Random(s.id.getLeastSignificantBits() + day), day);
            s.record(day, "amended." + how, Integer.toString(next.version));
        } else if (m.person != null) {
            boolean judge = m.kind == Motion.Kind.JUDGE;
            (judge ? s.judges : s.chancellors).removeIf(p -> p.name.equals(m.person.name));
            m.person.since = day;
            if (judge) s.judge = m.person;
            else s.chancellor = m.person;
            s.record(day, judge ? "judge" : "chancellor", m.person.name);
        }
    }

    /** Odhad hlasovania bez nálady dňa. */
    public static Voting.Tally estimate(State s, Motion m) {
        return Voting.count(s, m, Voting.voters(s, m.holder), m.holder == Holder.COUNCIL, false);
    }

    // ------------------------------------------------------------------ deň

    /** Denná dávka jedného štátu: rozhodne návrhy podané v predošlých dňoch, obnoví radu a uchádzačov. */
    public void newDay(State s, int population, long day) {
        s.population = population;
        Random r = new Random(s.id.getMostSignificantBits() ^ day * 7919);
        for (Motion m : List.copyOf(s.motions)) {
            if (m.status != Motion.Status.OPEN || m.day >= day) continue;
            List<Person> voters = Voting.voters(s, m.holder);
            if (voters.isEmpty()) {
                finish(s, m, Motion.Status.PASSED, day);
                continue;
            }
            Voting.Tally t = Voting.count(s, m, voters, m.holder == Holder.COUNCIL, true);
            m.yes = t.yes();
            m.total = t.total();
            m.why = t.why();
            m.whyNot = t.whyNot();
            finish(s, m, 100L * t.yes() >= (long) m.needed * t.total() ? Motion.Status.PASSED : Motion.Status.REJECTED, day);
        }
        if (day - s.councilSince >= TERM) {
            renewCouncil(s, r, day);
            if (s.constitution.council) s.record(day, "council", Integer.toString(s.council.size()));
        }
        if (day - s.candidatesSince >= WEEK) candidates(s, r, day);
    }
}
