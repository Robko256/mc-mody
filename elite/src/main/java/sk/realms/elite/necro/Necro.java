package sk.realms.elite.necro;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Nekromant ako dátový záznam: duše, klietka Kosy, vojaci a rozkaz. Čistá logika bez Minecraftu (docs/magic/elite/necromancer-1.md).
 * Vojak je vždy záznam; telo vo svete je len jeho dočasná podoba. Preto sa armáda nedá zdvojiť ani po páde servera.
 */
public final class Necro {
    /** Koľko vzácnych duší unesie klietka Kosy. */
    public static final int CAGE = 3;
    /** Najviac záznamov vojakov (aktívni, záloha aj odpočívajúci) a obyčajných duší. */
    public static final int MAX_UNITS = 100, MAX_SOULS = 2000;
    /** Prebudenie padlého pred koncom odpočinku a výnos rozpustenia vzácnej duše. */
    public static final int WAKE_COST = 3, RARE_WORTH = 10;
    /** Za koľko tikov odpočinku v zálohe sa vylieči celé zdravie. */
    public static final int HEAL_TIME = 6000;
    public static final long DAY = 24000;
    public static final int COLORS = 2;

    /** Druhy vojakov a ich váha v bodoch. Poradie sa ukladá, nové druhy pridávaj na koniec. */
    public enum Kind {
        ZOMBIE(1), SKELETON(2), DROWNED(2), SKELETON_HORSE(2), PHANTOM(3), WITHER_SKELETON(4), OTHER(2);

        public final int points;

        Kind(int points) { this.points = points; }

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

        public static Kind of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    public enum State { RESERVE, ACTIVE, RESTING }

    /** Rozkaz celej armády. */
    public enum Command { FOLLOW, DEFEND, GUARD, FREE }

    public enum Refusal { NONE, NOT_NECROMANCER, NO_SOULS, FULL, PERSONAL_LIMIT, SERVER_LIMIT, RESTING, EMPTY, TAKEN, ALREADY, TOO_SOON, BUSY, AWAY }

    public static final class Unit {
        public int id, kind;
        /** Druh tela, keď vojak nie je z pôvodných nemŕtvych ({@link Kind#OTHER}). */
        public String type = "";
        public State state = State.RESERVE;
        /** Poradie tela: každé privolanie ho zvýši, takže staré telo z neuloženého kusa sveta už neplatí. */
        public int body;
        /** Čísla tiel, ktoré pri odvolaní neboli načítané; výzbroj odovzdajú, keď sa načítajú. */
        public List<Integer> away = new ArrayList<>();
        public long restUntil;
        /** Zdravie v percentách v čase {@link #since}. */
        public int health = 100;
        public long since;

        public Kind kind() { return Kind.of(kind); }
    }

    /** Vzácna duša v klietke: koho bola. */
    public static final class Rare {
        public String name = "";

        public Rare() {
        }

        public Rare(String name) { this.name = name; }
    }

    public String who = "";
    public int color;
    public int souls;
    /** Koľko duší a vojakov už získal a či už niekedy dal rozkaz (kroky sprievodcu). */
    public int taken, raised;
    public boolean commanded, armed;
    public List<Rare> cage = new ArrayList<>();
    public List<Unit> units = new ArrayList<>();
    public int nextId = 1;
    public Command command = Command.DEFEND;
    /** Platný výtlačok Kosy; staršie sa rozpadnú. */
    public int serial;
    public long calledAt = -DAY;

    /** Staré alebo poškodené uloženie doplní na platné hodnoty. */
    public Necro sane() {
        if (who == null) who = "";
        if (cage == null) cage = new ArrayList<>();
        if (units == null) units = new ArrayList<>();
        if (command == null) command = Command.DEFEND;
        units.removeIf(u -> u == null);
        cage.removeIf(r -> r == null);
        for (Unit u : units) {
            if (u.type == null) u.type = "";
            if (u.state == null) u.state = State.RESERVE;
            if (u.away == null) u.away = new ArrayList<>();
        }
        color = Math.floorMod(color, COLORS);
        souls = Math.clamp(souls, 0, MAX_SOULS);
        return this;
    }

    public UUID id() { return who.isEmpty() ? null : UUID.fromString(who); }

    public boolean is(UUID player) { return player.toString().equals(who); }

    // ------------------------------------------------------------------ pozícia

    public Refusal appoint(UUID player) {
        if (is(player)) return Refusal.ALREADY;
        if (!who.isEmpty()) return Refusal.TAKEN;
        who = player.toString();
        return Refusal.NONE;
    }

    /** Uvoľní pozíciu. Duše a vojaci patria Nekromantovi, nie osobe: ostanú pre nástupcu. */
    public Refusal dismiss() {
        if (who.isEmpty()) return Refusal.EMPTY;
        who = "";
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ duše

    public void take() {
        souls = Math.min(MAX_SOULS, souls + 1);
        taken++;
    }

    public Refusal cage(String name) {
        if (cage.size() >= CAGE) return Refusal.FULL;
        cage.add(new Rare(name));
        taken++;
        return Refusal.NONE;
    }

    /** Duše, ktoré mu priniesol jeho kult. */
    public void offer(int n) { souls = Math.clamp(souls + Math.max(0, n), 0, MAX_SOULS); }

    /** Rozpustí vzácnu dušu na obyčajné. */
    public Refusal dissolve(int index) {
        if (index < 0 || index >= cage.size()) return Refusal.EMPTY;
        cage.remove(index);
        souls = Math.min(MAX_SOULS, souls + RARE_WORTH);
        return Refusal.NONE;
    }

    private boolean pay(int cost) {
        if (souls < cost) return false;
        souls -= cost;
        return true;
    }

    // ------------------------------------------------------------------ armáda

    public Unit unit(int id) {
        for (Unit u : units) if (u.id == id) return u;
        return null;
    }

    public int activePoints() {
        int p = 0;
        for (Unit u : units) if (u.state == State.ACTIVE) p += u.kind().points;
        return p;
    }

    public int count(Kind kind, State state) {
        int n = 0;
        for (Unit u : units) if (u.kind == kind.ordinal() && u.state == state) n++;
        return n;
    }

    /** Zmestí sa druh do osobného aj spoločného stropu? {@code others} sú body armád ostatných členov Elity. */
    public Refusal room(Kind kind, int personal, int server, int others) {
        int p = activePoints() + kind.points;
        if (p > personal) return Refusal.PERSONAL_LIMIT;
        return p + others > server ? Refusal.SERVER_LIMIT : Refusal.NONE;
    }

    /** Z padlého spraví vojaka v zálohe: spotrebuje jeho vlastnú dušu, preto nič nestojí. Vráti null, ak nie je miesto v evidencii. */
    public Unit raise(Kind kind, long time) { return raise(kind, "", time); }

    public Unit raise(Kind kind, String type, long time) {
        if (units.size() >= MAX_UNITS) return null;
        Unit u = new Unit();
        u.id = nextId++;
        u.kind = kind.ordinal();
        u.type = type;
        u.since = time;
        units.add(u);
        raised++;
        return u;
    }

    /** Prvý vojak druhu, ktorý môže ísť von: najprv najzdravší. */
    public Unit ready(Kind kind, long time) {
        Unit best = null;
        for (Unit u : units)
            if (u.kind == kind.ordinal() && u.state == State.RESERVE && (best == null || healthNow(u, time) > healthNow(best, time))) best = u;
        return best;
    }

    /** Zdravie v zálohe rastie s časom, ktorý v nej vojak strávil. */
    public static int healthNow(Unit u, long time) {
        if (u.state == State.ACTIVE) return u.health;
        return (int) Math.clamp(u.health + Math.max(0, time - u.since) * 100 / HEAL_TIME, 1, 100);
    }

    /** Vojak dostane telo; vráti jeho poradie. */
    public int field(Unit u, long time) {
        u.health = healthNow(u, time);
        u.state = State.ACTIVE;
        u.since = time;
        return ++u.body;
    }

    /** Návrat do zálohy. {@code loaded} hovorí, či bolo telo načítané a výzbroj sa vrátila s ním. */
    public void recall(Unit u, int health, boolean loaded, long time) {
        if (u.state != State.ACTIVE) return;
        u.state = State.RESERVE;
        u.health = Math.clamp(health, 1, 100);
        u.since = time;
        if (!loaded) u.away.add(u.body);
    }

    /** Našlo sa staré telo. Hovorí, či je jeho výzbroj platná; druhý raz tú istú neprizná. */
    public boolean found(Unit u, int body) { return u.away.remove(Integer.valueOf(body)); }

    /** Padlý vojak odpočíva jeden herný deň. */
    public void fell(Unit u, long time) {
        u.state = State.RESTING;
        u.restUntil = time + DAY;
        u.health = 100;
        u.since = time;
    }

    /** Vráti odpočinutých do zálohy; hovorí, či sa niečo zmenilo. */
    public boolean rest(long time) {
        boolean changed = false;
        for (Unit u : units)
            if (u.state == State.RESTING && (time >= u.restUntil || u.restUntil - time > DAY)) {
                u.state = State.RESERVE;
                changed = true;
            }
        return changed;
    }

    /** Za duše prebudí padlého hneď. */
    public Refusal wake(Kind kind, long time) {
        for (Unit u : units)
            if (u.kind == kind.ordinal() && u.state == State.RESTING) {
                if (!pay(WAKE_COST)) return Refusal.NO_SOULS;
                u.state = State.RESERVE;
                u.since = time;
                return Refusal.NONE;
            }
        return Refusal.EMPTY;
    }

    // ------------------------------------------------------------------ Kosa

    /** Nový výtlačok Kosy. Stratená sa vráti najskôr herný deň po poslednom privolaní. */
    public Refusal call(long time, boolean first) {
        if (!first && time - calledAt < DAY && time >= calledAt) return Refusal.TOO_SOON;
        calledAt = time;
        serial++;
        return Refusal.NONE;
    }
}
