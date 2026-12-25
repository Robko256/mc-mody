package sk.realms.elite.beast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Vládca svorky ako dátový záznam: kto ním je, jeho podoba, svorka a územie. Čistá logika bez Minecraftu. */
public final class Beastlord {
    /** Bodov naraz vo svete a tvorov spolu (aj doma). */
    public static final int LIMIT = 24, PACK = 16;
    /** Polomer hranice divočiny v blokoch, jej trvanie v tikoch a odstup od domov ľudí. */
    public static final int BORDER = 32, BORDER_LASTS = 24000, TOWN = 48;
    /** Pod koľko % zdravia zviera uteká k Vládcovi a už neútočí. */
    public static final int WEAK = 25;
    /** O koľko je Alfa väčší než človek. */
    public static final double ALPHA_SIZE = 0.35;

    public enum Refusal { NONE, ALREADY, TAKEN, EMPTY, COOLDOWN, NO_TARGET, NOT_WILD, OWNED, PEOPLE, LIMIT, PACK, FAR, NEVER, NO_ONE, NO_BEAST, NO_TRAIL, TOWN, HOME, MOUNTED, UNKNOWN }

    /** Moci v poradí kolesa; čakanie a trvanie v sekundách, dosah v blokoch (docs/magic/elite/beastlord-1.md). */
    public enum Power {
        ALPHA(10, 0, 24), BOND(0, 0, 12), ORDER(0, 0, 40), EYES(90, 60, 64), TRAIL(120, 60, 12), ASPECT(300, 180, 0), BORDER(30, 0, 0), GATE(30, 8, 0);

        public final int wait, lasts, reach;

        Power(int wait, int lasts, int reach) {
            this.wait = wait;
            this.lasts = lasts;
            this.reach = reach;
        }

        public String key() { return name().toLowerCase(Locale.ROOT); }

        public static Power of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    public enum Command {
        FOLLOW, GUARD, FREE;

        public String key() { return name().toLowerCase(Locale.ROOT); }

        public static Command of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    /** Sila požičaná od zvieraťa; bez neho vo svorke sa nedá vziať. */
    public enum Aspect {
        WINGS, STONE, DEEP, EMBER;

        public String key() { return name().toLowerCase(Locale.ROOT); }

        public static Aspect of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    public enum State { FIELD, HOME }

    /** Jeden člen svorky. Celé zviera je uložené len vtedy, keď je doma ({@code saved}); vo svete je pravdou jeho telo. */
    public static final class Friend {
        public int id, points, body, health = 100;
        public String type = "", name = "", saved = "", world = "";
        public State state = State.FIELD;
        public int x, y, z;
        /** Deň, keď sa pridal, a koľko nepriateľov premohol. */
        public long since;
        public int wins;
    }

    /** Územie, ktoré zver bráni. */
    public static final class Border {
        public String world = "";
        public int x, y, z;
        public long until;
        public List<String> guests = new ArrayList<>();

        public boolean holds(String world, double x, double y, double z, long now) {
            double dx = x - this.x - 0.5, dy = y - this.y, dz = z - this.z - 0.5;
            return now < until && this.world.equals(world) && dx * dx + dy * dy + dz * dz <= BORDER * BORDER;
        }
    }

    private String holder = "";
    public boolean alpha;
    public Power selected = Power.ALPHA;
    public Command command = Command.FOLLOW;
    public Aspect aspect = Aspect.WINGS;
    public List<Friend> pack = new ArrayList<>();
    public @Nullable Border border;
    private int next = 1;
    /** Ktoré moci už použil (bity), či jazdil, koľko tvorov sa pridalo a koľko padlo. */
    public int used;
    public boolean rode;
    public int joined, lost;

    public Beastlord sane() {
        if (holder == null) holder = "";
        if (selected == null) selected = Power.ALPHA;
        if (command == null) command = Command.FOLLOW;
        if (aspect == null) aspect = Aspect.WINGS;
        if (pack == null) pack = new ArrayList<>();
        pack.removeIf(f -> f == null || f.state == null || f.type == null);
        if (border != null && border.guests == null) border.guests = new ArrayList<>();
        for (Friend f : pack) next = Math.max(next, f.id + 1);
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

    /** Svorka ostáva: čaká doma na toho, kto pozíciu prevezme. */
    public Refusal dismiss() {
        if (holder.isEmpty()) return Refusal.EMPTY;
        holder = "";
        alpha = false;
        border = null;
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ svorka

    public int points() { return pack.stream().filter(f -> f.state == State.FIELD).mapToInt(f -> f.points).sum(); }

    public int count(State s) { return (int) pack.stream().filter(f -> f.state == s).count(); }

    public @Nullable Friend friend(int id) {
        for (Friend f : pack) if (f.id == id) return f;
        return null;
    }

    public boolean has(String type) { return pack.stream().anyMatch(f -> f.type.equals(type)); }

    /** Či sa tvor za toľko bodov ešte zmestí. */
    public Refusal room(int points) { return pack.size() >= PACK ? Refusal.PACK : points() + points > LIMIT ? Refusal.LIMIT : Refusal.NONE; }

    public Friend join(String type, String name, int points, long day) {
        Friend f = new Friend();
        f.id = next++;
        f.type = type;
        f.name = name;
        f.points = points;
        f.body = 1;
        f.since = day;
        pack.add(f);
        joined++;
        return f;
    }

    public void home(Friend f, String saved, int health) {
        f.state = State.HOME;
        f.saved = saved;
        f.health = Math.clamp(health, 1, 100);
    }

    /** Dostane nové telo; staré, keby sa niekde našlo, už neplatí. */
    public Refusal call(Friend f) {
        if (f.state != State.HOME) return Refusal.ALREADY;
        if (points() + f.points > LIMIT) return Refusal.LIMIT;
        f.state = State.FIELD;
        f.body++;
        return Refusal.NONE;
    }

    public void leave(Friend f, boolean fell) {
        pack.remove(f);
        if (fell) lost++;
    }

    /** Či je toto telo pravé. */
    public boolean valid(int friend, int body) {
        Friend f = friend(friend);
        return f != null && f.state == State.FIELD && f.body == body;
    }

    /** Podoba: 0 = Lovec, 1 = Alfa, 2 a ďalej Alfa s aspektom. */
    public int form(@Nullable Aspect worn) { return worn != null ? 2 + worn.ordinal() : alpha ? 1 : 0; }
}
