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
    public static final int LEVELS = 5;
    /** Po koľkých dňoch bez dotácie kult začne tíchnuť, a ako často potom. */
    public static final int GRACE = 28, WEEK = 7;
    public static final int FULL = 100, FLOOR = 50, FADE = 10;
    /** Koľko dní sa použitý človek nedá znova pripraviť. */
    public static final int REST = 28;
    public static final int REPORTS = 12;
    private static final int[] PEOPLE = {0, 2, 7, 20, 24, 28}, SUBJECTS = {0, 1, 2, 4, 5, 6}, TASKS = {0, 1, 2, 3, 4, 5};
    /** Koľko ľudí si boh musel vziať, kým kult na túto úroveň povýši. */
    private static final int[] DEEDS = {0, 0, 1, 3, 6, 10};
    /** Dotácia na postup a na udržanie; v cenách pri základnej mzde 240 €. */
    private static final long[] GRANT = {0, 500, 5_000, 20_000, 60_000, 150_000}, UPKEEP = {0, 500, 1_000, 2_000, 4_000, 8_000};
    private static final int[] SHARE = {0, 0, 5, 8, 12, 16};
    public static final long ORDER = 500;
    /** Zrodenie pápeža, teda 1. úroveň kultu; pevná suma bez podielu z majetku. */
    public static final long FOUNDING = 2_000;

    /** Pápež nie je človek: zrodil sa z podstaty svojho boha, preto má stále ID, nestarne a nezomiera. */
    public static String popeId(int seat) { return UUID.nameUUIDFromBytes(("realms_religion:pope:" + seat).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString(); }

    public static String popeName(int seat) { return "#realms_religion.pope." + seat; }

    public enum Rank { POPE, ARCHCARDINAL, CARDINAL, BISHOP, PRIEST, FANATIC, BELIEVER }

    /**
     * Moc v štáte, ktorú kultu drží kardinál, vždy len jedna: peniaze zväčšia týždenný dar o polovicu, politika skráti na polovicu
     * príkazy na vplyvných, zákon odloží tíchnutie kultu o dva týždne a noviny zdvojnásobia, čo EliNews pridajú príprave.
     */
    public enum Power {
        MONEY, POLITICS, LAW, PRESS;

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** Od akého vplyvu je človek mocný a koľko ľudí okolo cieľa zasiahne príkaz, ktorý vedie arcikardinál. */
    public static final int MIGHTY = 50, WIDE = 12;
    private static final int SHELTER = 14;

    /** Čo smie pápež bez opýtania: nič; sám vyberá ľudí; sám vyberá ľudí a raz za týždeň si aj zaplatí jeden príkaz. */
    public enum Freedom { ASKS, SMALL, FREE }

    /** Príkazy pápežovi a koľko dní trvajú pri plnom vplyve. */
    public enum Task {
        FAVOUR(4), CALM(2), RAGE(2), SECRET(3), FUNERAL(3), PEACE(3), PART(3), SCANDAL(3);

        public final int days;

        Task(int days) { this.days = days; }

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

        public static Task of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    public enum Refusal { NONE, NOT_YOURS, NO_POPE, HAS_POPE, NOBODY, TAKEN, FULL, NO_MONEY, NO_CRYPT, BUILDING, NO_DEED, FEW, MAX, NOT_READY, TIRED, HANDS, COME, ALREADY, PLACE, DAY, EARLY, NO_PAPER, WEAK, GATHERED, NEAR, NO_CARDINAL, WAIT,
        /** Len kult zakladateľa: treba kňaza alebo biskupa, moc už niekto drží, nie je zrelá kukla, kukly sú plné, kult je mladý, ďalšie proroctvo ešte nie, magnáta nie. */
        LOW, HELD, NO_COCOON, COCOONS, YOUNG, OMEN, MIGHTY, NO_CHURCH }

    public static class Human {
        public String id = "", name = "";

        public UUID uuid() { return UUID.fromString(id); }
    }

    public static final class Member extends Human {
        public Rank rank = Rank.BELIEVER;
        public long since;
        /** Bez peňazí stíchol; dotácia ho vráti. */
        public boolean silent;
        /** Len kult zakladateľa: stupeň 1 až 5 a od ktorého dňa ho lieči cirkev (−1 = nelieči). */
        public int depth;
        public long healed = -1;
        /** Kardinál so symbiontom: jeho moc, od ktorého dňa ju má a koľký je to život symbionta. */
        public @Nullable Power power;
        public long fused;
        public int lives;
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
        /** Koho pápež poslal; prázdne = práca stojí, lebo ju nemá kto robiť. */
        public String doer = "", doerName = "";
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
        public int x, y, z, turn, built, plan;
    }

    /** Vek znaku na dome a koľko ich môže byť naraz. */
    public static final int MARK_DAYS = 3, MARKS = 3;

    /** Znak mory nakreslený pred dverami človeka, ktorého si pápež vyhliadol. */
    public static final class Mark {
        public String world = "", person = "";
        public int x, y, z;
        public long day;
    }

    /** Koľko dní horí sviečka vyvoleného na stene siene a koľko ich tam je miesta. */
    public static final int BURN = 28, CANDLES = 6;

    /** Sviečka človeka, ktorého si boh vzal. Nehorí navždy. */
    public static final class Candle extends Human {
        public Emotion emotion = Emotion.ANGER;
        public long since;
    }

    /** Pozícia boha v Elite ({@link God#seat}). */
    public int seat;
    public String god = "";
    public int level;
    public int influence = FULL;
    public String favoured = "";
    public long founded, granted, day = -1, faded, rite = -100, spree = -100, reported, marched = -100, marked = -100, gifted = -100, gathered = -100, powered = -100;
    /** Ktorú moc drží kardinál. */
    public @Nullable Power power;
    /** Svetlá v krypte zhasli, lebo je v nej cudzí. */
    public boolean dark;
    /** Komu už pápež prezradil tajomstvo, najstarší prvý. */
    public List<String> confessed = new ArrayList<>();
    /** Pápež sa zrodí, keď jeho boh prvýkrát vojde do krypty. {@code heard} = koľko splnených príkazov už bohu povedal. */
    public boolean born;
    public int heard;
    public Freedom freedom = Freedom.ASKS;
    public List<Member> members = new ArrayList<>();
    public List<Subject> subjects = new ArrayList<>();
    public List<Chosen> chosen = new ArrayList<>();
    public List<Order> orders = new ArrayList<>();
    public List<Report> reports = new ArrayList<>();
    public List<Mark> marks = new ArrayList<>();
    public List<Candle> candles = new ArrayList<>();
    public Map<String, Long> used = new LinkedHashMap<>();
    public @Nullable Site site;
    /** Krycí obchod v meste, v ktorom sedí biskup. */
    public @Nullable Site city;
    public int nextOrder = 1;
    /** Čo už kult dokázal: prevzatí ľudia a vyslaní do sveta. */
    public int taken, sent, done;
    public long given;
    /** Posledné číslo novín s pocitom: ktorý, dokedy a koľko % ľudí ho číta. */
    public @Nullable Emotion ink;
    public long inkUntil;
    public int inkReach;

    /** Kto Nekromantovi zasvätil dušu alebo prisahal Sudcovi a ešte žije: ID a meno. Platí, aj keď ho boh pustil. */
    public Map<String, String> pledged = new LinkedHashMap<>();
    /** Koľko duší kult dokopy priniesol Nekromantovi alebo koľko zmierení Sudcovi. */
    public int souls;

    /** Vnútorný poriadok má len kult zakladateľa, ostatné kulty rastú po starom. */
    private @Nullable Inner inner;

    public @Nullable Inner inner() {
        if (kind() != God.FOUNDER) return null;
        if (inner == null) inner = new Inner();
        return inner;
    }

    private boolean founders() { return kind() == God.FOUNDER; }

    /** Arcikardinála stvoril zakladateľ sám, preto má stále ID ako pápež. */
    public static String archId() { return UUID.nameUUIDFromBytes("realms_religion:arch:0".getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString(); }

    public static final String ARCH = "#realms_religion.arch.0";

    /** Pápež a u zakladateľa aj arcikardinál nie sú ľudia. */
    public boolean made(Member m) { return m.rank == Rank.POPE || founders() && m.rank == Rank.ARCHCARDINAL; }

    /**
     * Doplní starším svetom, čo kult zakladateľa predtým nemal: stvoreného arcikardinála, stupne ľudí a symbiontov v kardináloch.
     * Doterajší arcikardinál z ľudí ostane kardinálom.
     */
    public void settle(long day) {
        Inner in = inner();
        if (in == null || pope() == null) return;
        if (in.weekly < 0) in.weekly = day;
        for (Member m : members) {
            if (m.rank == Rank.ARCHCARDINAL && !m.id.equals(archId())) m.rank = Rank.CARDINAL;
            if (m.rank == Rank.CARDINAL && m.power == null) {
                m.power = power != null && cardinal(power) == null ? power : java.util.Arrays.stream(Power.values()).filter(p -> cardinal(p) == null).findFirst().orElse(Power.MONEY);
                m.lives = 1;
                m.silent = false;
            }
            if (m.depth < 1) m.depth = Inner.floor(m.rank);
        }
        if (member(archId()) == null) members.add(member(archId(), ARCH, Rank.ARCHCARDINAL, day));
        sort();
    }

    void sort() { members.sort(Comparator.comparing(m -> m.rank)); }

    /** Kto drží túto moc; {@code null} = nikto. */
    public @Nullable Member cardinal(Power p) { return members.stream().filter(m -> m.rank == Rank.CARDINAL && m.power == p).findFirst().orElse(null); }

    /** Koľko ľudí má plný kult. */
    public int most() { return founders() ? 2 + quota(Rank.BISHOP) + Inner.seats(level) + quota(Rank.PRIEST) + quota(Rank.FANATIC) + BELIEVERS[level] : people(level); }

    private static final int[] BELIEVERS = {0, 1, 3, 12, 12, 13};

    public static Cult of(God g) {
        Cult c = new Cult();
        c.seat = g.seat;
        return c;
    }

    public God kind() { return God.of(seat); }

    /** Po načítaní zo súboru doplní, čo staršia verzia nemala. */
    public Cult sane() {
        if (members == null) members = new ArrayList<>();
        if (subjects == null) subjects = new ArrayList<>();
        if (chosen == null) chosen = new ArrayList<>();
        if (orders == null) orders = new ArrayList<>();
        if (reports == null) reports = new ArrayList<>();
        if (marks == null) marks = new ArrayList<>();
        if (confessed == null) confessed = new ArrayList<>();
        if (candles == null) candles = new ArrayList<>();
        if (pledged == null) pledged = new LinkedHashMap<>();
        if (used == null) used = new LinkedHashMap<>();
        if (freedom == null) freedom = Freedom.ASKS;
        if (inner != null) inner.sane();
        members.removeIf(m -> m.rank == null);
        subjects.removeIf(s -> s.emotion == null);
        chosen.removeIf(s -> s.emotion == null);
        orders.removeIf(o -> o.task == null);
        candles.removeIf(x -> x.emotion == null);
        return this;
    }

    // ------------------------------------------------------------------ ľudia

    public static int people(int level) { return PEOPLE[Math.clamp(level, 0, LEVELS)]; }

    public int slots() { return SUBJECTS[level]; }

    /** Tretí príkaz naraz vedie biskup, a ten na to potrebuje svoje miesto v meste. */
    public int hands() { return level > 2 && !seated() ? TASKS[2] : TASKS[level]; }

    /** Sedí biskup v meste? */
    public boolean seated() { return city != null && city.built > 0 && speaking(Rank.BISHOP) > 0; }

    /** Koľko ľudí tej hodnosti kult na svojej úrovni má; veriacich je toľko, koľko zostane. */
    private int quota(Rank r) {
        return switch (r) {
            case POPE -> 1;
            case ARCHCARDINAL -> level > 4 ? 1 : 0;
            case CARDINAL -> level > 3 ? 1 : 0;
            case BISHOP -> level > 2 ? 1 : 0;
            case PRIEST -> level < 2 ? 0 : Math.min(3, level - 1);
            case FANATIC -> level < 2 ? 0 : 2 * (level - 1);
            case BELIEVER -> people(level);
        };
    }

    public @Nullable Member pope() { return members.stream().filter(m -> m.rank == Rank.POPE).findFirst().orElse(null); }

    public @Nullable Member member(String id) { return find(members, id); }

    public @Nullable Subject subject(String id) { return find(subjects, id); }

    public @Nullable Chosen chosen(String id) { return find(chosen, id); }

    private static <T extends Human> @Nullable T find(List<T> list, String id) {
        for (T h : list) if (h.id.equals(id)) return h;
        return null;
    }

    /** Patrí už kultu v akejkoľvek úlohe. */
    public boolean has(String id) { return member(id) != null || subject(id) != null || chosen(id) != null || inner() != null && inner().trial != null && inner().trial.id.equals(id); }

    public boolean rested(String id, long day) { return day - used.getOrDefault(id, -1000L) >= REST; }

    /** Založí kult: z podstaty boha vznikne pápež. */
    public Refusal found(String god, long day) {
        if (pope() != null) return Refusal.HAS_POPE;
        this.god = god;
        members.addFirst(member(popeId(seat), popeName(seat), Rank.POPE, day));
        if (level == 0) {
            level = 1;
            founded = granted = faded = reported = gifted = day;
            this.day = day;
        }
        settle(day);
        report(day, "founded", popeName(seat));
        return Refusal.NONE;
    }

    private static Member member(String id, String name, Rank rank, long day) {
        Member m = new Member();
        m.id = id;
        m.name = name;
        m.rank = rank;
        m.since = day;
        m.depth = Inner.floor(rank);
        return m;
    }

    /** Koho kult ešte potrebuje na svojej úrovni, najvyššia hodnosť prvá; {@code null} = nikoho. */
    public @Nullable Rank vacancy() {
        if (level < 1 || pope() == null) return null;
        // Biskupa a kardinálov si kult zakladateľa sám nedoplní, tých určuje len boh.
        if (founders()) return count(Rank.PRIEST) < quota(Rank.PRIEST) ? Rank.PRIEST : count(Rank.FANATIC) < quota(Rank.FANATIC) ? Rank.FANATIC : count(Rank.BELIEVER) < BELIEVERS[level] ? Rank.BELIEVER : null;
        if (members.size() >= people(level)) return null;
        // Kto stojí nad kňazom, nikdy nepríde zvonka: povýši sa zdola, preto jeho voľné miesto znamená, že treba kňaza.
        int have = 0, want = 0;
        for (Rank r : LADDER) {
            have += count(r);
            want += quota(r);
        }
        if (have < want) return Rank.PRIEST;
        return count(Rank.FANATIC) < quota(Rank.FANATIC) ? Rank.FANATIC : Rank.BELIEVER;
    }

    /** Hodnosti od arcikardinála po kňaza; vyššie miesto vždy obsadí najbližší nižší. */
    private static final List<Rank> LADDER = List.of(Rank.ARCHCARDINAL, Rank.CARDINAL, Rank.BISHOP, Rank.PRIEST);

    /** Voľné vyššie miesto dostane ten, kto je najbližšie pod ním a slúži najdlhšie. */
    private void rise(long day) {
        if (founders()) return;
        for (Rank up : LADDER) {
            if (up == Rank.PRIEST || count(up) >= quota(up)) continue;
            Member m = members.stream().filter(x -> !x.silent && x.rank.compareTo(up) > 0 && x.rank.compareTo(Rank.PRIEST) <= 0)
                    .min(Comparator.comparing((Member x) -> x.rank).thenComparingLong(x -> x.since)).orElse(null);
            if (m == null) return;
            m.rank = up;
            members.sort(Comparator.comparing(x -> x.rank));
            report(day, "joined." + up.name().toLowerCase(java.util.Locale.ROOT), m.name);
        }
    }

    // ------------------------------------------------------------------ kardinál a arcikardinál

    /** Drží kardinál práve túto moc? */
    public boolean holds(Power p) {
        if (!founders()) return power == p && speaking(Rank.CARDINAL) > 0;
        Member m = cardinal(p);
        return m != null && day >= m.fused;
    }

    /** Kardinál presunie svoju sieť do inej moci; raz za sedem dní. */
    public Refusal wield(Power p, long day) {
        if (founders() || speaking(Rank.CARDINAL) == 0) return Refusal.NO_CARDINAL;
        if (power == p) return Refusal.ALREADY;
        if (day - powered < WEEK) return Refusal.WAIT;
        power = p;
        powered = day;
        report(day, "power." + p.key());
        return Refusal.NONE;
    }

    /** Koľko ľudí okolo cieľa zasiahne každý príkaz. */
    public int wide() { return level > 4 && speaking(Rank.ARCHCARDINAL) > 0 ? WIDE : 0; }

    private int grace() { return holds(Power.LAW) ? GRACE + SHELTER : GRACE; }

    public int count(Rank r) { return (int) members.stream().filter(m -> m.rank == r).count(); }

    private int speaking(Rank r) { return (int) members.stream().filter(m -> m.rank == r && !m.silent).count(); }

    public Refusal join(String id, String name, long day) {
        Rank r = vacancy();
        if (r == null) return Refusal.FULL;
        if (has(id)) return Refusal.TAKEN;
        members.add(member(id, name, r, day));
        members.sort(Comparator.comparing(m -> m.rank));
        report(day, "joined." + r.name().toLowerCase(java.util.Locale.ROOT), name);
        rise(day);
        return Refusal.NONE;
    }

    /** Povýši člena; vymení si miesto s tým, kto je o stupeň vyššie. Pápeža sa to netýka. */
    public Refusal promote(String id) {
        Member m = member(id);
        if (m == null) return Refusal.NOBODY;
        Rank up = m.rank == Rank.POPE ? Rank.POPE : Rank.values()[m.rank.ordinal() - 1];
        if (up == Rank.POPE || quota(up) == 0 || founders() && up.compareTo(Rank.BISHOP) < 0) return Refusal.MAX;
        Member old = members.stream().filter(x -> x.rank == up).reduce((a, b) -> b).orElse(null);
        if (old != null) old.rank = m.rank;
        m.rank = up;
        m.depth = Math.max(m.depth, Inner.floor(up));
        members.sort(Comparator.comparing(x -> x.rank));
        return Refusal.NONE;
    }

    public Refusal expel(String id) {
        Member m = member(id);
        if (m == null) return Refusal.NOBODY;
        if (made(m) || founders() && m.rank == Rank.CARDINAL) return Refusal.MAX;
        members.remove(m);
        rise(day);
        assign();
        return Refusal.NONE;
    }

    /** Je teraz vonku na príkaz pápeža? */
    public boolean busy(String id) { return orders.stream().anyMatch(o -> o.doer.equals(id)); }

    /** Koho pápež pošle: najprv fanatikov a veriacich, potom od kňaza nahor, lebo vyšší majú svoju prácu. */
    public @Nullable Member hand() {
        Member picked = favoured.isEmpty() ? null : member(favoured);
        if (picked != null && !made(picked) && !picked.silent && !busy(picked.id)) return picked;
        return members.stream().filter(m -> !made(m) && !m.silent && !busy(m.id)).min(Comparator.comparingInt(m -> m.rank.compareTo(Rank.PRIEST) > 0 ? m.rank.ordinal() : 100 - m.rank.ordinal())).orElse(null);
    }

    /** Koho boh poveril: keď je voľný, ďalší príkaz dostane on. Druhé poverenie toho istého ho zruší. */
    public Refusal favour(String id) {
        Member m = member(id);
        if (m == null || made(m) || m.silent) return Refusal.NOBODY;
        favoured = id.equals(favoured) ? "" : id;
        return Refusal.NONE;
    }

    /** Príkazy, ktorým chýba človek, dostane ďalší voľný; ak nikto nie je, práca počká. */
    private void assign() {
        for (Order o : orders) {
            Member m = member(o.doer);
            if (m != null && !m.silent && !made(m)) continue;
            o.doer = o.doerName = "";
            Member next = hand();
            if (next == null) continue;
            o.doer = next.id;
            o.doerName = next.name;
        }
    }

    /** Človek zomrel alebo odišiel navždy. Pápeža sa to netýka. */
    public void lost(String id, long day) {
        subjects.removeIf(s -> s.id.equals(id));
        chosen.removeIf(s -> s.id.equals(id));
        orders.removeIf(o -> o.target.equals(id));
        used.remove(id);
        Member m = member(id);
        if (m == null || made(m)) return;
        members.remove(m);
        report(day, "lost", m.name);
        rise(day);
        assign();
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
        if (founders() ? vacancy() != null : members.size() < people(level)) return Refusal.FEW;
        return taken < deeds(level + 1) ? Refusal.NO_DEED : Refusal.NONE;
    }

    public static int deeds(int level) { return DEEDS[Math.clamp(level, 0, LEVELS)]; }

    /** Prijme nenávratnú dotáciu: obnoví vplyv a hlasy, prípadne zdvihne úroveň. */
    public void grant(long amount, boolean up, long day) {
        given += amount;
        granted = faded = day;
        influence = FULL;
        members.forEach(m -> m.silent = false);
        if (up) level = Math.min(LEVELS, level + 1);
        report(day, up ? "level" : "granted", up ? Integer.toString(level) : Long.toString(amount));
        rise(day);
    }

    /** Leží na oltári dar? Raz za týždeň ho prinesú ľudia pod pápežom; nevyzdvihnutý čaká a druhý k nemu nepribudne. */
    public boolean gift(long day) { return born && day - gifted >= WEEK && members.stream().anyMatch(m -> !made(m) && !m.silent); }

    /**
     * Výška daru: štyri týždenné dary zdravého kultu zaplatia práve jednu dotáciu na udržanie. Slabší vplyv a stíchnutí ľudia
     * ho zmenšia, postup na vyššiu úroveň ide vždy z vrecka boha.
     */
    public long giftSum(java.util.function.LongUnaryOperator scale) {
        long all = members.stream().filter(m -> !made(m)).count(), loud = members.stream().filter(m -> !made(m) && !m.silent).count();
        return all == 0 ? 0 : Math.round((holds(Power.MONEY) ? 1.5 : 1) * upkeep(scale) * WEEK / (double) GRACE * influence / FULL * loud / all);
    }

    /** Smie sa vybrať mimoriadna zbierka? Raz za sedem dní a len kým má kult z čoho uberať. */
    public Refusal mayGather(long day) {
        if (pope() == null) return Refusal.NO_POPE;
        if (site == null || site.built < 1) return site == null ? Refusal.NO_CRYPT : Refusal.BUILDING;
        if (members.stream().noneMatch(m -> !made(m) && !m.silent)) return Refusal.FEW;
        if (day - gathered < WEEK) return Refusal.GATHERED;
        return influence - FADE < FLOOR ? Refusal.WEAK : Refusal.NONE;
    }

    /** Zbierka stojí 10 % vplyvu; bežný týždenný dar nechá tak, ako je. */
    public void gather(long day) {
        gathered = day;
        influence = Math.max(FLOOR, influence - FADE);
    }

    /** Koho tajomstvo pápež povie teraz: prvého, koho ešte nepovedal; keď povedal všetkých, začne od najstaršieho. */
    public @Nullable String confess(List<String> people) {
        String who = people.stream().filter(p -> !confessed.contains(p)).findFirst().orElseGet(() -> confessed.stream().filter(people::contains).findFirst().orElse(null));
        if (who == null) return null;
        learn(who);
        return who;
    }

    /** Uloží tajomstvo človeka do archívu; najnovšie je posledné. */
    public void learn(String who) {
        confessed.remove(who);
        confessed.add(who);
        while (confessed.size() > 200) confessed.removeFirst();
    }

    /** Pozná archív tajomstvo tohto človeka? Archív má kult od 3. úrovne. */
    public boolean knows(String who) { return level > 2 && confessed.contains(who); }

    /** Za koľko dní začne kult bez dotácie tíchnuť; záporné = už tíchne. */
    public long quiet(long day) { return granted + grace() - day; }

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
        Candle light = new Candle();
        light.id = s.id;
        light.name = s.name;
        light.emotion = s.emotion;
        light.since = day;
        candles.removeIf(x -> x.id.equals(s.id));
        candles.addFirst(light);
        while (candles.size() > CANDLES) candles.removeLast();
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ duše (kult Nekromanta)

    /** Koľko duší prinesie jeden pohreb a koľko najviac jeden vyslaný. */
    public static final int FUNERAL = 8, FLOCK = 10;

    /** Zasvätenie: človek žije ďalej, boh hneď dostane 6 až 10 duší z jeho strachu a po smrti jeho vlastnú. */
    public int pledge(String id, String name, int power) {
        pledged.put(id, name);
        return reap(Math.clamp(power / 10, 6, 10));
    }

    /** Pohreb, ktorý vystrojil kult; arcikardinál ich vystrojí v celom okolí ({@code near} ľudí). */
    public int funeral(int near) { return reap(FUNERAL + near); }

    /** Vyslaný utešuje ľudí okolo seba: za každých štyroch jedna duša. */
    public int console(int near) { return reap(Math.min(FLOCK, near / 4)); }

    /** Prisažný svedok Sudcu alebo strážca brány Dimenzionistu či herec Prízraka: žije ďalej a slúži, kým žije. */
    public void swear(String id, String name) { pledged.put(id, name); }

    public int reap(int n) {
        souls += n;
        return n;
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
    public int press(Emotion e, long day) { return ink == e && day < inkUntil ? holds(Power.PRESS) ? Math.min(100, 2 * inkReach) : inkReach : 0; }

    // ------------------------------------------------------------------ príkazy

    public static long orderPrice(java.util.function.LongUnaryOperator scale) { return scale.applyAsLong(ORDER); }

    public int length(Task t) { return Math.max(1, (int) Math.ceil(t.days * (level > 1 ? .75 : 1) * FULL / influence)); }

    /** Na koho kult niečo vie, toho zlomí za polovicu času. */
    public int length(Task t, String target) { return knows(target) ? Math.max(1, Math.ceilDiv(length(t), 2)) : length(t); }

    /** {@code mighty} = vplyvný človek; na toho má páky politika kardinála. */
    public int length(Task t, String target, boolean mighty) { return mighty && holds(Power.POLITICS) ? Math.max(1, Math.ceilDiv(length(t, target), 2)) : length(t, target); }

    public Refusal mayOrder(String target) {
        if (pope() == null) return Refusal.NO_POPE;
        if (orders.size() >= hands()) return Refusal.FULL;
        if (orders.stream().anyMatch(o -> o.target.equals(target))) return Refusal.ALREADY;
        if (has(target)) return Refusal.TAKEN;
        return hand() == null ? Refusal.HANDS : Refusal.NONE;
    }

    public Order order(Task t, String target, String name, long amount) { return order(t, target, name, amount, false); }

    public Order order(Task t, String target, String name, long amount, boolean mighty) {
        Order o = new Order();
        o.id = nextOrder++;
        o.task = t;
        o.target = target;
        o.name = name;
        o.left = length(t, target, mighty);
        orders.add(o);
        assign();
        given += amount;
        return o;
    }

    // ------------------------------------------------------------------ deň

    /** Čo sa za deň stalo a má sa prejaviť vo svete. */
    public static final class Dawn {
        public List<Order> finished = new ArrayList<>();
        public List<Subject> ripe = new ArrayList<>();
        public boolean faded, week;
        /** Čo sa stalo vo vnútornom poriadku kultu zakladateľa. */
        public Inner.Night night = new Inner.Night();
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
        assign();
        for (Order o : List.copyOf(orders)) {
            if (o.doer.isEmpty() || --o.left > 0) continue;
            orders.remove(o);
            done++;
            d.finished.add(o);
        }
        // Bez dotácie kult nikdy neskrachuje, len každý týždeň stíchne jeden človek a vplyv klesne.
        if (day - granted >= grace() && day - Math.max(faded, granted + grace() - WEEK) >= WEEK) {
            faded = day;
            influence = Math.max(FLOOR, influence - FADE);
            for (int i = members.size() - 1; i > 0; i--) if (!members.get(i).silent && !(founders() && Inner.sworn(members.get(i)))) {
                members.get(i).silent = true;
                break;
            }
            d.faded = true;
            report(day, "faded", Integer.toString(influence));
        }
        Inner in = inner();
        if (in != null && pope() != null) in.dawn(this, day, d.night);
        if (day - reported >= WEEK) {
            reported = day;
            d.week = true;
        }
        candles.removeIf(x -> day - x.since >= BURN);
        used.values().removeIf(t -> day - t >= REST);
        return d;
    }

    /** Obrad raz za sedem dní: všetci, čo sa pripravujú, sa posunú. */
    public Refusal rite(long day) { return rite(day, null); }

    /** {@code mood} = pocit, ktorým obrad na týždeň naladí mesto; len u zakladateľa. */
    public Refusal rite(long day, @Nullable Emotion mood) {
        if (pope() == null) return Refusal.NO_POPE;
        if (day - rite < WEEK) return Refusal.EARLY;
        rite = day;
        for (Subject s : subjects) {
            s.ready = Math.min(100, s.ready + 15);
            s.power = Math.min(100, s.power + 5);
        }
        Inner in = inner();
        if (in != null) in.rite(this, mood, day);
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
