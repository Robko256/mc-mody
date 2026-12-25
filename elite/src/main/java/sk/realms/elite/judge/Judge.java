package sk.realms.elite.judge;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Sudca ako dátový záznam: kto ním je, zapečatené prísahy, znaky porušenia a pravidlá tribunálu. Čistá logika bez Minecraftu.
 * Prísaha nikomu neberie vôľu; hra len zistí, čo sa naozaj stalo, a vykoná následok, na ktorom sa strany vopred dohodli.
 */
public final class Judge {
    /** Naraz živých prísah, najdlhšia prísaha (herný rok), zverencov naraz, odrazov za deň, dní so znakom a pravidiel tribunálu. */
    public static final int OATHS = 24, LONGEST = 56, WARDS = 3, ECHOES = 5, MARK_DAYS = 7, RULES = 4;
    /** Koľko skončených prísah ostane v archíve. */
    static final int ARCHIVE = 24;
    /** Polomer zakázaného miesta v blokoch a najväčšie množstvo v jednej dodávke. */
    public static final int BORDER = 16, MOST = 999;
    public static final long MONEY = 1_000_000;

    public enum Refusal {
        NONE, ALREADY, TAKEN, EMPTY, NOT_YOURS, COOLDOWN, TOMORROW, NO_TARGET, BUSY, FULL, UNKNOWN, SAME, NOT_PLAYER, NO_OFFICE, NO_ITEM, AMOUNT, NO_MONEY, BOUND, CHILD,
        REFUSED, WAITING, FAR, NOTHING, NO_BREACH, WARDS, DECLINED, GONE
    }

    /** Moci v poradí kolesa. Čísla: čakanie a trvanie v sekundách, dosah alebo polomer v blokoch; čakanie 0 = raz za {@link #days} herných dní. */
    public enum Power {
        OATH(2, 0, 16), MARK(10, 0, 16), WARD(0, 0, 16), DUEL(0, 300, 8), VOW(300, 60, 3), TRIBUNAL(0, 120, 12);

        public final int wait, lasts, reach;

        Power(int wait, int lasts, int reach) {
            this.wait = wait;
            this.lasts = lasts;
            this.reach = reach;
        }

        public boolean daily() { return wait == 0; }

        /** Po koľkých herných dňoch sa dá použiť znova. */
        public int days() { return this == TRIBUNAL ? 3 : 1; }

        public String key() { return name().toLowerCase(Locale.ROOT); }

        public static Power of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    /** Čo sa dá odprisahať: len to, čo hra vie sama overiť. {@link #WARD} a {@link #DUEL} vznikajú mocou, nie v okne. */
    public enum Kind {
        PEACE, DEBT, DELIVERY, BORDER, TAX, WARD, DUEL;

        public static final int WRITTEN = 5;

        public String key() { return name().toLowerCase(Locale.ROOT); }

        /** Zaväzuje obe strany rovnako. */
        public boolean mutual() { return this == PEACE || this == DUEL; }

        /** Sľub, ktorý sa musí do termínu splniť; ostatné sa len nesmú porušiť. */
        public boolean due() { return this == DEBT || this == DELIVERY; }

        public static Kind of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    public enum Penalty {
        MARK, WEAKNESS, STRIKE;

        public String key() { return name().toLowerCase(Locale.ROOT); }

        public static Penalty of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    public enum State { ACTIVE, KEPT, BROKEN, RELEASED }

    /** Pravidlá tribunálu; platia pre každého v kruhu vrátane Sudcu. */
    public enum Rule {
        FIRST, RUN, SHOOT, WEAKER, HIDE, CALM;

        public String key() { return name().toLowerCase(Locale.ROOT); }
    }

    /** Strana prísahy. {@code id} je vždy skutočný človek; {@code face} a {@code name} tvár, pod ktorou prisahal. */
    public static final class Party {
        public String id = "", name = "", face = "";
        public boolean player;

        public Party() {
        }

        public Party(String id, String name, String face, boolean player) {
            this.id = id;
            this.name = name;
            this.face = face;
            this.player = player;
        }
    }

    public static final class Oath {
        public int id;
        public Kind kind = Kind.PEACE;
        public State state = State.ACTIVE;
        /** {@code a} sľubuje, {@code b} je ten, komu sa sľubuje; pri vzájomnej prísahe platí pre oboch. */
        public Party a = new Party(), b = new Party();
        public Penalty penalty = Penalty.MARK;
        public long sealed, due, ended = -1;
        /** Dĺžka v dňoch, kým sa nezapečatí. */
        public int days = 3;
        /** Kaucia každej strany, ktorá sľubuje; peniaze sú v úschove od zapečatenia. */
        public long bail;
        /** Suma alebo počet kusov a koľko z toho je splnené. */
        public long goal, done;
        public String item = "";
        /** Posledný prevod v účtovnej knihe, ktorý je už v {@link #done} zarátaný. */
        public long tx;
        /** Zakázané miesto a či už strana z neho odišla (až potom sa vstup ráta). */
        public String level = "";
        public int x, y, z;
        public boolean left;
        /** Štát a daň v deň sľubu. */
        public String place = "";
        public int rate;
        /** Kto prísahu porušil (ID) a či mu už Sudca znak vypálil alebo odpustil. */
        public String breaker = "";
        public boolean judged;

        public boolean active() { return state == State.ACTIVE; }

        public boolean has(String who) { return a.id.equals(who) || b.id.equals(who); }

        /** Je tento človek viazaný (nie len ten, komu sa sľubuje)? */
        public boolean binds(String who) { return a.id.equals(who) || kind.mutual() && b.id.equals(who); }

        public @Nullable Party party(String who) { return a.id.equals(who) ? a : b.id.equals(who) ? b : null; }

        public Party other(String who) { return a.id.equals(who) ? b : a; }

        public long left(long today) { return Math.max(0, due - today); }

        public boolean fulfilled() { return kind.due() && done >= goal; }
    }

    private String holder = "";
    private int next = 1;
    public Power selected = Power.OATH;
    public List<Oath> oaths = new ArrayList<>();
    /** Znak porušenia: ID → deň, keď zmizne. */
    public Map<String, Long> marks = new HashMap<>();
    public Map<String, Long> days = new HashMap<>();
    /** Odrazené rany zverenca dnes: ID → {deň, počet}. */
    public Map<String, long[]> echoes = new HashMap<>();
    /** Následky, ktoré čakajú, kým sa hráč prihlási: ID → trest. */
    public Map<String, Penalty> pending = new HashMap<>();
    /** Vybrané pravidlá tribunálu (bity). */
    public int rules = 1 | 2 | 1 << Rule.CALM.ordinal();
    /** Ktoré moci už použil (bity) a či už zapečatil prísahu; kroky sprievodcu. */
    public int used;
    public boolean sealedOne;
    public long kept, broken;

    public Judge sane() {
        if (holder == null) holder = "";
        if (selected == null) selected = Power.OATH;
        if (oaths == null) oaths = new ArrayList<>();
        oaths.removeIf(o -> o == null || o.kind == null || o.state == null || o.a == null || o.b == null);
        for (Oath o : oaths) {
            if (o.penalty == null) o.penalty = Penalty.MARK;
            next = Math.max(next, o.id + 1);
        }
        if (marks == null) marks = new HashMap<>();
        if (days == null) days = new HashMap<>();
        if (echoes == null) echoes = new HashMap<>();
        if (pending == null) pending = new HashMap<>();
        return this;
    }

    public @Nullable UUID id() { return holder.isEmpty() ? null : UUID.fromString(holder); }

    public boolean is(UUID who) { return who.toString().equals(holder); }

    public Refusal appoint(UUID who) {
        if (is(who)) return Refusal.ALREADY;
        if (!holder.isEmpty()) return Refusal.TAKEN;
        holder = who.toString();
        return Refusal.NONE;
    }

    /** Pozícia sa uvoľní, ale zapečatené prísahy platia ďalej: prisahalo sa zákonu, nie osobe. */
    public Refusal dismiss() {
        if (holder.isEmpty()) return Refusal.EMPTY;
        holder = "";
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ prísahy

    public @Nullable Oath oath(int id) {
        for (Oath o : oaths) if (o.id == id) return o;
        return null;
    }

    public List<Oath> active() { return oaths.stream().filter(Oath::active).toList(); }

    public long wards() { return oaths.stream().filter(o -> o.active() && o.kind == Kind.WARD).count(); }

    /** Živá ochrana tohto človeka. */
    public @Nullable Oath ward(String who) {
        for (Oath o : oaths) if (o.active() && o.kind == Kind.WARD && o.a.id.equals(who)) return o;
        return null;
    }

    /** Čo je na texte prísahy zlé, kým ju niekto uvidí. */
    public Refusal check(Oath o) {
        if (o.a.id.isEmpty() || o.b.id.isEmpty()) return Refusal.NO_TARGET;
        if (o.a.id.equals(o.b.id)) return Refusal.SAME;
        if (o.days < 1 || o.days > LONGEST || o.bail < 0 || o.bail > MONEY) return Refusal.AMOUNT;
        // Peniaze má v hre na účte len hráč; človek z osady kauciu zložiť nevie.
        if (o.bail > 0 && !(o.a.player && o.b.player)) return Refusal.NOT_PLAYER;
        switch (o.kind) {
            case DEBT -> {
                if (!o.a.player || !o.b.player) return Refusal.NOT_PLAYER;
                if (o.goal < 1 || o.goal > MONEY) return Refusal.AMOUNT;
            }
            case DELIVERY -> {
                if (!o.a.player) return Refusal.NOT_PLAYER;
                if (o.item.isEmpty()) return Refusal.NO_ITEM;
                if (o.goal < 1 || o.goal > MOST) return Refusal.AMOUNT;
            }
            case BORDER -> {
                if (!o.a.player) return Refusal.NOT_PLAYER;
            }
            case TAX -> {
                if (o.place.isEmpty()) return Refusal.NO_OFFICE;
            }
            case WARD -> {
                if (wards() >= WARDS || ward(o.a.id) != null) return Refusal.WARDS;
            }
            default -> { }
        }
        // Tá istá dvojica nemá tú istú prísahu dvakrát.
        for (Oath x : oaths) if (x.active() && x.kind == o.kind && !o.kind.due() && x.has(o.a.id) && x.has(o.b.id) && (o.kind.mutual() || x.a.id.equals(o.a.id))) return Refusal.ALREADY;
        return active().size() >= OATHS ? Refusal.FULL : Refusal.NONE;
    }

    /** Obe strany súhlasili a kaucie sú zložené: od tohto dňa prísaha platí. */
    public void seal(Oath o, long today) {
        o.id = next++;
        o.state = State.ACTIVE;
        o.sealed = today;
        o.due = today + o.days;
        o.done = 0;
        oaths.add(o);
        sealedOne = true;
    }

    /** Prísaha sa skončila; {@code breaker} len pri porušení. Druhýkrát sa neskončí. */
    public boolean end(Oath o, State how, String breaker, long today) {
        if (!o.active() || how == State.ACTIVE) return false;
        o.state = how;
        o.ended = today;
        o.breaker = how == State.BROKEN ? breaker : "";
        if (how == State.KEPT) kept++;
        if (how == State.BROKEN) broken++;
        List<Oath> done = oaths.stream().filter(x -> !x.active()).sorted(java.util.Comparator.comparingLong((Oath x) -> x.ended).thenComparingInt(x -> x.id)).toList();
        for (int i = 0; i < done.size() - ARCHIVE; i++) oaths.remove(done.get(i));
        return true;
    }

    /** Čo s prísahou v deň termínu: nedodaný sľub je porušený, neporušený zákaz splnený; {@code null} = ešte beží. */
    public static @Nullable State verdict(Oath o, long today) {
        if (!o.active()) return null;
        if (o.fulfilled()) return State.KEPT;
        if (today < o.due) return null;
        return o.kind.due() ? State.BROKEN : State.KEPT;
    }

    // ------------------------------------------------------------------ znak a zverenci

    public void mark(String who, long today) { marks.merge(who, today + MARK_DAYS, Math::max); }

    public boolean marked(String who, long today) { return marks.getOrDefault(who, -1L) > today; }

    /** Posledné porušenie tohto človeka, ktoré Sudca ešte neriešil a nie je staršie ako týždeň. */
    public @Nullable Oath breach(String who, long today) {
        Oath last = null;
        for (Oath o : oaths) if (o.state == State.BROKEN && !o.judged && o.breaker.equals(who) && today - o.ended <= MARK_DAYS) last = o;
        return last;
    }

    /** Minie jeden odraz; {@code false} = na dnes už žiadny neostal. */
    public boolean echo(String who, long today) {
        long[] e = echoes.get(who);
        if (e == null || e[0] != today) echoes.put(who, e = new long[]{today, 0});
        if (e[1] >= ECHOES) return false;
        e[1]++;
        return true;
    }

    // ------------------------------------------------------------------ tribunál a čakanie

    public boolean rule(Rule r) { return (rules & 1 << r.ordinal()) != 0; }

    public Refusal toggle(Rule r) {
        if (!rule(r) && Integer.bitCount(rules) >= RULES) return Refusal.FULL;
        if (rule(r) && Integer.bitCount(rules) == 1) return Refusal.EMPTY;
        rules ^= 1 << r.ordinal();
        return Refusal.NONE;
    }

    /** Koľko herných dní ešte moc odpočíva; 0 = dá sa použiť. */
    public int rest(Power p, long day) { return p.daily() ? (int) Math.max(0, days.getOrDefault(p.name(), Long.MIN_VALUE / 2) + p.days() - day) : 0; }

    public void spend(Power p, long day) { if (p.daily()) days.put(p.name(), day); }
}
