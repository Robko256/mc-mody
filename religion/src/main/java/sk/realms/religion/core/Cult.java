package sk.realms.religion.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;

/**
 * Kult jedného boha (docs/religion/04 a 05): pápež, členovia, pripravovaní ľudia, príkazy a peniaze. Len pravidlá, bez sveta.
 * Nikde nie je náhoda: každý čas, cena aj výsledok sa dá povedať vopred.
 */
public final class Cult {
    public static final int LEVELS = 2;
    /** Po koľkých dňoch bez dotácie kult začne tíchnuť, a ako často potom. */
    public static final int GRACE = 28, WEEK = 7;
    public static final int FULL = 100, FLOOR = 50, FADE = 10;
    /** Koľko dní sa použitý človek nedá znova pripraviť. */
    public static final int REST = 28;
    public static final int REPORTS = 12;
    private static final int[] PEOPLE = {0, 1, 7}, SUBJECTS = {0, 1, 2}, TASKS = {0, 1, 2};
    /** Dotácia na postup a na udržanie; v cenách pri základnej mzde 240 €. */
    private static final long[] GRANT = {0, 500, 5_000}, UPKEEP = {0, 500, 1_000};
    private static final int[] SHARE = {0, 0, 5};
    public static final long ORDER = 500;

    public enum Rank { POPE, PRIEST, FANATIC, BELIEVER }

    /** Čo smie pápež bez opýtania: nič; sám vyberá ľudí; sám vyberá ľudí a raz za týždeň si aj zaplatí jeden príkaz. */
    public enum Freedom { ASKS, SMALL, FREE }

    /** Príkazy pápežovi a koľko dní trvajú pri plnom vplyve. */
    public enum Task {
        FAVOUR(4), CALM(2), RAGE(2), SECRET(3);

        public final int days;

        Task(int days) { this.days = days; }

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

        public static Task of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    public enum Refusal { NONE, NOT_YOURS, NO_POPE, HAS_POPE, NOBODY, TAKEN, FULL, NO_MONEY, NO_CRYPT, BUILDING, NO_DEED, FEW, MAX, NOT_READY, TIRED, COME, ALREADY, PLACE, DAY, EARLY, NO_PAPER }

    public static class Human {
        public String id = "", name = "";

        public UUID uuid() { return UUID.fromString(id); }
    }

    public static final class Member extends Human {
        public Rank rank = Rank.BELIEVER;
        public long since;
        /** Bez peňazí stíchol; dotácia ho vráti. */
        public boolean silent;
    }

    public static final class Subject extends Human {
        public Emotion emotion = Emotion.ANGER;
        /** Pripravenosť 0 až 100 a koľko dní celá príprava trvá. */
        public double ready;
        public int days = 1;
        public long since;
        /** Čo ho zlomilo (kľúč spomienky), prázdne = taká je jeho povaha. */
        public String cause = "";
        /** Sila emócie, ktorú si pri prevzatí odnesie; po dozretí ďalej rastie. */
        public int power = 60;

        public boolean ripe() { return ready >= 100; }
    }

    /** Pripravený človek, ktorého si boh vzal. */
    public static final class Chosen extends Human {
        public Emotion emotion = Emotion.ANGER;
        public int power;
        public long since;
    }

    public static final class Order {
        public int id;
        public Task task = Task.FAVOUR;
        public String target = "", name = "";
        /** Dni, ktoré ešte zostávajú. */
        public double left;
    }

    /** Riadok správy pápeža: kľúč prekladu a jeho slová. */
    public static final class Report {
        public long day;
        public String key = "";
        public List<String> args = new ArrayList<>();
    }

    /** Miesto krypty. {@code turn} = štvrťotáčky, {@code built} = hotová úroveň. */
    public static final class Site {
        public String world = "";
        public int x, y, z, turn, built;
    }

    public String god = "";
    public int level;
    public int influence = FULL;
    public long founded, granted, day = -1, faded, rite = -100, spree = -100, reported;
    public Freedom freedom = Freedom.ASKS;
    public List<Member> members = new ArrayList<>();
    public List<Subject> subjects = new ArrayList<>();
    public List<Chosen> chosen = new ArrayList<>();
    public List<Order> orders = new ArrayList<>();
    public List<Report> reports = new ArrayList<>();
    public Map<String, Long> used = new LinkedHashMap<>();
    public @Nullable Site site;
    public int nextOrder = 1;
    /** Čo už kult dokázal: prevzatí ľudia a vyslaní do sveta. */
    public int taken, sent, done;
    public long given;
    /** Posledné číslo novín s pocitom: ktorý, dokedy a koľko % ľudí ho číta. */
    public @Nullable Emotion ink;
    public long inkUntil;
    public int inkReach;

    /** Po načítaní zo súboru doplní, čo staršia verzia nemala. */
    public Cult sane() {
        if (members == null) members = new ArrayList<>();
        if (subjects == null) subjects = new ArrayList<>();
        if (chosen == null) chosen = new ArrayList<>();
        if (orders == null) orders = new ArrayList<>();
        if (reports == null) reports = new ArrayList<>();
        if (used == null) used = new LinkedHashMap<>();
        if (freedom == null) freedom = Freedom.ASKS;
        members.removeIf(m -> m.rank == null);
        subjects.removeIf(s -> s.emotion == null);
        chosen.removeIf(s -> s.emotion == null);
        orders.removeIf(o -> o.task == null);
        return this;
    }

    // ------------------------------------------------------------------ ľudia

    public static int people(int level) { return PEOPLE[Math.clamp(level, 0, LEVELS)]; }

    public int slots() { return SUBJECTS[level]; }

    public int hands() { return TASKS[level]; }

    public @Nullable Member pope() { return members.stream().filter(m -> m.rank == Rank.POPE).findFirst().orElse(null); }

    public @Nullable Member member(String id) { return find(members, id); }

    public @Nullable Subject subject(String id) { return find(subjects, id); }

    public @Nullable Chosen chosen(String id) { return find(chosen, id); }

    private static <T extends Human> @Nullable T find(List<T> list, String id) {
        for (T h : list) if (h.id.equals(id)) return h;
        return null;
    }

    /** Patrí už kultu v akejkoľvek úlohe. */
    public boolean has(String id) { return member(id) != null || subject(id) != null || chosen(id) != null; }

    public boolean rested(String id, long day) { return day - used.getOrDefault(id, -1000L) >= REST; }

    /** Založí kult: boh si vybral pápeža. */
    public Refusal found(String god, String id, String name, long day) {
        if (pope() != null) return Refusal.HAS_POPE;
        if (has(id) && member(id) == null) return Refusal.TAKEN;
        this.god = god;
        members.removeIf(m -> m.id.equals(id));
        members.addFirst(member(id, name, Rank.POPE, day));
        if (level == 0) {
            level = 1;
            founded = granted = faded = reported = day;
            this.day = day;
        }
        report(day, "founded", name);
        return Refusal.NONE;
    }

    private static Member member(String id, String name, Rank rank, long day) {
        Member m = new Member();
        m.id = id;
        m.name = name;
        m.rank = rank;
        m.since = day;
        return m;
    }

    /** Koho kult ešte potrebuje na svojej úrovni, najvyššia hodnosť prvá; {@code null} = nikoho. */
    public @Nullable Rank vacancy() {
        if (level < 2 || pope() == null || members.size() >= people(level)) return null;
        if (count(Rank.PRIEST) < 1) return Rank.PRIEST;
        return count(Rank.FANATIC) < 2 ? Rank.FANATIC : Rank.BELIEVER;
    }

    public int count(Rank r) { return (int) members.stream().filter(m -> m.rank == r).count(); }

    private int speaking(Rank r) { return (int) members.stream().filter(m -> m.rank == r && !m.silent).count(); }

    public Refusal join(String id, String name, long day) {
        Rank r = vacancy();
        if (r == null) return Refusal.FULL;
        if (has(id)) return Refusal.TAKEN;
        members.add(member(id, name, r, day));
        members.sort(Comparator.comparing(m -> m.rank));
        report(day, "joined." + r.name().toLowerCase(java.util.Locale.ROOT), name);
        return Refusal.NONE;
    }

    /** Povýši člena; vymení si miesto s tým, kto je o stupeň vyššie. Pápeža sa to netýka. */
    public Refusal promote(String id) {
        Member m = member(id);
        if (m == null) return Refusal.NOBODY;
        if (m.rank.ordinal() <= Rank.PRIEST.ordinal()) return Refusal.MAX;
        Rank up = Rank.values()[m.rank.ordinal() - 1];
        Member old = members.stream().filter(x -> x.rank == up).reduce((a, b) -> b).orElse(null);
        if (old != null) old.rank = m.rank;
        m.rank = up;
        members.sort(Comparator.comparing(x -> x.rank));
        return Refusal.NONE;
    }

    public Refusal expel(String id) {
        Member m = member(id);
        if (m == null) return Refusal.NOBODY;
        if (m.rank == Rank.POPE) return Refusal.MAX;
        members.remove(m);
        return Refusal.NONE;
    }

    /** Človek zomrel alebo odišiel navždy. Vráti nástupcu, ak odišiel pápež a kult má koho dosadiť. */
    public @Nullable Member lost(String id, long day) {
        subjects.removeIf(s -> s.id.equals(id));
        chosen.removeIf(s -> s.id.equals(id));
        orders.removeIf(o -> o.target.equals(id));
        used.remove(id);
        Member m = member(id);
        if (m == null) return null;
        members.remove(m);
        report(day, m.rank == Rank.POPE ? "pope_lost" : "lost", m.name);
        if (m.rank != Rank.POPE || members.isEmpty()) return null;
        Member heir = members.getFirst();
        heir.rank = Rank.POPE;
        heir.silent = false;
        report(day, "heir", heir.name);
        return heir;
    }

    // ------------------------------------------------------------------ peniaze a úrovne

    /** Cena postupu: pevná suma alebo podiel z majetku, vyššia z dvoch. {@code scale} prepočíta sumu na cenovú hladinu. */
    public static long price(int level, long wealth, java.util.function.LongUnaryOperator scale) { return Math.max(scale.applyAsLong(GRANT[level]), Math.max(0, wealth) * SHARE[level] / 100); }

    public long upkeep(java.util.function.LongUnaryOperator scale) { return scale.applyAsLong(UPKEEP[level]); }

    /** Čo chýba na ďalšiu úroveň okrem peňazí. */
    public Refusal ready() {
        if (pope() == null) return Refusal.NO_POPE;
        if (level >= LEVELS) return Refusal.MAX;
        if (site == null || site.built < level) return site == null ? Refusal.NO_CRYPT : Refusal.BUILDING;
        if (members.size() < people(level)) return Refusal.FEW;
        return taken < 1 ? Refusal.NO_DEED : Refusal.NONE;
    }

    /** Prijme nenávratnú dotáciu: obnoví vplyv a hlasy, prípadne zdvihne úroveň. */
    public void grant(long amount, boolean up, long day) {
        given += amount;
        granted = faded = day;
        influence = FULL;
        members.forEach(m -> m.silent = false);
        if (up) level = Math.min(LEVELS, level + 1);
        report(day, up ? "level" : "granted", up ? Integer.toString(level) : Long.toString(amount));
    }

    /** Za koľko dní začne kult bez dotácie tíchnuť; záporné = už tíchne. */
    public long quiet(long day) { return granted + GRACE - day; }

    // ------------------------------------------------------------------ príprava ľudí

    /**
     * Koľko dní potrvá príprava. Čím silnejšia skutočná emócia, tým kratšie; tvrdohlavého treba presviedčať dlhšie, kňaz prácu
     * zrýchli o 30 %, slabší vplyv ju spomalí.
     */
    public int prepare(int emotion, int stubborn) {
        double d = (100 - emotion) / 9.0 * (.7 + stubborn / 200.0);
        if (speaking(Rank.PRIEST) > 0) d *= .7;
        return Math.clamp((int) Math.round(d * FULL / influence), 2, 21);
    }

    public Refusal take(String id, String name, Emotion emotion, int level, String cause, int stubborn, long day) {
        if (pope() == null) return Refusal.NO_POPE;
        if (site == null || site.built < 1) return site == null ? Refusal.NO_CRYPT : Refusal.BUILDING;
        if (has(id)) return Refusal.TAKEN;
        if (!rested(id, day)) return Refusal.TIRED;
        if (subjects.size() >= slots()) return Refusal.FULL;
        Subject s = new Subject();
        s.id = id;
        s.name = name;
        s.emotion = emotion;
        s.cause = cause;
        s.since = day;
        s.days = prepare(level, stubborn);
        s.power = Math.max(60, level);
        subjects.add(s);
        return Refusal.NONE;
    }

    /** Boh si vezme pripraveného človeka. */
    public Refusal claim(String id, long day) {
        Subject s = subject(id);
        if (s == null) return Refusal.NOBODY;
        if (!s.ripe()) return Refusal.NOT_READY;
        subjects.remove(s);
        Chosen c = new Chosen();
        c.id = s.id;
        c.name = s.name;
        c.emotion = s.emotion;
        c.power = s.power;
        c.since = day;
        chosen.add(c);
        taken++;
        return Refusal.NONE;
    }

    /** Vyvolený splnil, na čo bol pripravený, alebo ho boh pustil. */
    public @Nullable Chosen release(String id, boolean sent, long day) {
        Chosen c = chosen(id);
        if (c == null) return null;
        chosen.remove(c);
        used.put(id, day);
        if (sent) this.sent++;
        return c;
    }

    public Refusal drop(String id, long day) {
        Subject s = subject(id);
        if (s == null) return Refusal.NOBODY;
        subjects.remove(s);
        return Refusal.NONE;
    }

    /** Vyšlo číslo novín s pocitom; kto sa pripravuje na ten istý, dozrieva rýchlejšie. */
    public void printed(Emotion e, int days, int reach, long day) {
        ink = e;
        inkUntil = day + days;
        inkReach = Math.clamp(reach, 0, 100);
    }

    /** O koľko % rýchlejšie dnes dozrieva táto emócia vďaka novinám. */
    public int press(Emotion e, long day) { return ink == e && day < inkUntil ? inkReach : 0; }

    // ------------------------------------------------------------------ príkazy

    public static long orderPrice(java.util.function.LongUnaryOperator scale) { return scale.applyAsLong(ORDER); }

    public int length(Task t) { return Math.max(1, (int) Math.ceil(t.days * (level > 1 ? .75 : 1) * FULL / influence)); }

    public Refusal mayOrder(String target) {
        if (pope() == null) return Refusal.NO_POPE;
        if (orders.size() >= hands()) return Refusal.FULL;
        if (orders.stream().anyMatch(o -> o.target.equals(target))) return Refusal.ALREADY;
        return has(target) ? Refusal.TAKEN : Refusal.NONE;
    }

    public Order order(Task t, String target, String name, long amount) {
        Order o = new Order();
        o.id = nextOrder++;
        o.task = t;
        o.target = target;
        o.name = name;
        o.left = length(t);
        orders.add(o);
        given += amount;
        return o;
    }

    // ------------------------------------------------------------------ deň

    /** Čo sa za deň stalo a má sa prejaviť vo svete. */
    public static final class Dawn {
        public List<Order> finished = new ArrayList<>();
        public List<Subject> ripe = new ArrayList<>();
        public boolean faded, week;
    }

    public Dawn dawn(long day) {
        Dawn d = new Dawn();
        this.day = day;
        if (level == 0) return d;
        for (Subject s : subjects) {
            if (pope() == null) break;
            if (s.ripe()) s.power = Math.min(100, s.power + 2);
            else {
                s.ready = Math.min(100, s.ready + 100.0 / s.days * (1 + press(s.emotion, day) / 100.0));
                if (s.ready > 99.5) s.ready = 100;
                if (s.ripe()) {
                    d.ripe.add(s);
                    report(day, "ripe", s.name);
                }
            }
        }
        for (Order o : List.copyOf(orders)) {
            if (pope() == null || --o.left > 0) continue;
            orders.remove(o);
            done++;
            d.finished.add(o);
        }
        // Bez dotácie kult nikdy neskrachuje, len každý týždeň stíchne jeden človek a vplyv klesne.
        if (day - granted >= GRACE && day - Math.max(faded, granted + GRACE - WEEK) >= WEEK) {
            faded = day;
            influence = Math.max(FLOOR, influence - FADE);
            for (int i = members.size() - 1; i > 0; i--) if (!members.get(i).silent) {
                members.get(i).silent = true;
                break;
            }
            d.faded = true;
            report(day, "faded", Integer.toString(influence));
        }
        if (day - reported >= WEEK) {
            reported = day;
            d.week = true;
        }
        used.values().removeIf(t -> day - t >= REST);
        return d;
    }

    /** Obrad raz za sedem dní: všetci, čo sa pripravujú, sa posunú. */
    public Refusal rite(long day) {
        if (pope() == null) return Refusal.NO_POPE;
        if (day - rite < WEEK) return Refusal.EARLY;
        rite = day;
        for (Subject s : subjects) {
            s.ready = Math.min(100, s.ready + 15);
            s.power = Math.min(100, s.power + 5);
        }
        report(day, "rite", Integer.toString(members.size()));
        return Refusal.NONE;
    }

    public void report(long day, String key, String... args) {
        Report r = new Report();
        r.day = day;
        r.key = key;
        r.args = new ArrayList<>(List.of(args));
        reports.addFirst(r);
        while (reports.size() > REPORTS) reports.removeLast();
    }
}
