package sk.realms.elite.dimen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Dimenzionista ako dátový záznam: kto ním je, jeho sieť brán, kotvy vo svete a kto bol v ktorom svete. Čistá logika bez Minecraftu. */
public final class Dimen {
    /** Sila siete: súkromná brána berie 1, brána pre všetkých o 1 viac a brána do iného sveta o ďalšiu 1. */
    public static final int STRENGTH = 10;
    /** Každí dvaja strážcovia brán z jeho kultu pridajú sieti 1, najviac toľkoto. */
    public static final int GUARDS = 5;
    public static final int NAME = 24;
    /** Kotva zakáže premiestňovanie v okruhu toľkých blokov. */
    public static final int ANCHOR = 16;
    public static final long MAX_TOLL = 1_000_000;
    /** Brána zo skladania priestoru nemá záznam v sieti; čísla má záporné. */
    public static final String OVERWORLD = "minecraft:overworld";

    public enum Refusal { NONE, ALREADY, TAKEN, EMPTY, NOT_YOURS, COOLDOWN, NO_ROOM, STRENGTH, ANCHOR, NO_TARGET, BUSY, CLOSE, NOT_ELITE }

    /** Vlastné moci v poradí kolesa. Čísla: čakanie a trvanie v sekundách, dosah v blokoch (docs/magic/elite/dimensionist-1.md). */
    public enum Power {
        BLINK(5, 0, 24), DISTANCE(25, 6, 12), FOLD(20, 30, 64), CUT(8, 0, 10), CRUSH(30, 0, 20), DIRECT(12, 5, 20), CAGE(60, 10, 20), GATE(3, 0, 5);

        public final int wait, lasts, reach;

        Power(int wait, int lasts, int reach) {
            this.wait = wait;
            this.lasts = lasts;
            this.reach = reach;
        }

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

        public static Power of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    public enum Access {
        PRIVATE, ELITE, PUBLIC;

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

        public static Access of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    /** Jeden koniec brány: svet, blok a strana, kam z nej vychádza ({@code side} = Direction.get2DDataValue). */
    public static final class End {
        public String world = OVERWORLD;
        public int x, y, z, side;
        /** Obraz vo vnútri druhej brány: 0 krajina, 1 more, 2 podzemie, 3 Nether, 4 End, 5 iný svet. */
        public int scene;

        public End() {
        }

        public End(String world, int x, int y, int z, int side, int scene) {
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.side = side;
            this.scene = scene;
        }

        public boolean at(String w, int bx, int by, int bz) { return world.equals(w) && x == bx && y == by && z == bz; }
    }

    public static final class Gate {
        public int id;
        public String name = "";
        public End a = new End();
        /** Druhý koniec; {@code null} = brána ešte čaká, kam povedie. */
        public @Nullable End b;
        public Access access = Access.PRIVATE;
        public boolean open = true;
        /** Zavrel ju zakladateľ; Dimenzionista ju sám neotvorí. */
        public boolean sealed;
        public long toll, uses, earned;

        public boolean across() { return b != null && !a.world.equals(b.world); }

        public int cost() { return 1 + (access == Access.PUBLIC ? 1 : 0) + (across() ? 1 : 0); }

        public @Nullable End end(int side) { return side == 0 ? a : b; }

        public boolean works() { return open && !sealed && b != null; }
    }

    private String holder = "";
    private int next = 1;
    public Power selected = Power.BLINK;
    public List<Gate> gates = new ArrayList<>();
    /** Kotvy: {@code svet|x|y|z}. */
    public Set<String> anchors = new HashSet<>();
    /** Hráč → svety, kde už bol. */
    public Map<String, Set<String>> visited = new HashMap<>();
    /** Ktoré moci už použil (bity) a či bránou niekto prešiel; kroky sprievodcu. */
    public int used;
    public long passed;
    /** Koľko prisažných strážcov brán mu dal kult; nastavuje ho Religion. */
    public int guards;

    public Dimen sane() {
        if (holder == null) holder = "";
        if (selected == null) selected = Power.BLINK;
        if (gates == null) gates = new ArrayList<>();
        gates.removeIf(g -> g == null || g.a == null);
        for (Gate g : gates) {
            if (g.access == null) g.access = Access.PRIVATE;
            if (g.name == null) g.name = "";
            next = Math.max(next, g.id + 1);
        }
        if (anchors == null) anchors = new HashSet<>();
        if (visited == null) visited = new HashMap<>();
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

    public Refusal dismiss() {
        if (holder.isEmpty()) return Refusal.EMPTY;
        holder = "";
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ sieť

    /** Koľko sieť unesie. Keď strážcov ubudne, brány ostanú stáť, len sa nedá pridať ďalšia. */
    public int strength() { return STRENGTH + Math.clamp(guards / 2, 0, GUARDS); }

    public int load() { return gates.stream().mapToInt(Gate::cost).sum(); }

    public @Nullable Gate gate(int id) {
        for (Gate g : gates) if (g.id == id) return g;
        return null;
    }

    /** Brána, ktorá ešte nemá druhý koniec. */
    public @Nullable Gate pending() {
        for (Gate g : gates) if (g.b == null) return g;
        return null;
    }

    /** Postaví koniec brány: prvý založí novú, druhý ju spojí. Vráti bránu alebo {@code null}, keď sila siete nestačí. */
    public @Nullable Gate build(End e) {
        Gate g = pending();
        if (g == null) {
            if (load() + 1 > strength()) return null;
            g = new Gate();
            g.id = next++;
            g.a = e;
            gates.add(g);
            return g;
        }
        if (load() + (g.a.world.equals(e.world) ? 0 : 1) > strength()) return null;
        g.b = e;
        return g;
    }

    public Refusal access(int id, Access to) {
        Gate g = gate(id);
        if (g == null) return Refusal.EMPTY;
        int more = (to == Access.PUBLIC ? 1 : 0) - (g.access == Access.PUBLIC ? 1 : 0);
        if (more > 0 && load() + more > strength()) return Refusal.STRENGTH;
        g.access = to;
        return Refusal.NONE;
    }

    public Refusal toll(int id, long toll) {
        Gate g = gate(id);
        if (g == null) return Refusal.EMPTY;
        g.toll = Math.max(0, Math.min(MAX_TOLL, toll));
        return Refusal.NONE;
    }

    public Refusal rename(int id, String name) {
        Gate g = gate(id);
        if (g == null) return Refusal.EMPTY;
        String n = name.strip().replaceAll("[\\p{Cntrl}§]", "");
        g.name = n.length() > NAME ? n.substring(0, NAME) : n;
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ kotvy a svety

    public static String spot(String world, int x, int y, int z) { return world + "|" + x + "|" + y + "|" + z; }

    /** Leží miesto v okruhu niektorej kotvy? */
    public boolean anchored(String world, double x, double y, double z) {
        for (String s : anchors) {
            String[] p = s.split("\\|");
            if (p.length != 4 || !p[0].equals(world)) continue;
            double dx = Integer.parseInt(p[1]) + 0.5 - x, dy = Integer.parseInt(p[2]) + 0.5 - y, dz = Integer.parseInt(p[3]) + 0.5 - z;
            if (dx * dx + dy * dy + dz * dz <= ANCHOR * ANCHOR) return true;
        }
        return false;
    }

    public boolean visit(UUID who, String world) { return visited.computeIfAbsent(who.toString(), k -> new HashSet<>()).add(world); }

    public boolean knows(UUID who, String world) { return world.equals(OVERWORLD) || visited.getOrDefault(who.toString(), Set.of()).contains(world); }
}
