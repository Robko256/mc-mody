package sk.realms.elite.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Osem mocí kolesa, spiace mory, kukly a videné podoby ako záznamy (docs/elite/08). Čistá logika bez Minecraftu. Pierok má Argos vo
 * vejári, koľko chce; z každého druhu amoka žije jeden.
 */
public final class Flock {
    /**
     * Moci v poradí kolesa: prvé štyri páv (vpravo), ďalšie štyri mora (vľavo). Každá má základnú a hlbšiu podobu (krátke stlačenie a
     * podržanie): {@code rest} a {@code deep} je ich čakanie v sekundách, {@code reach} dosah v blokoch.
     */
    public enum Might {
        GENESIS(10, 30, 24, "pierko", "vendetta"), HOLLOW(15, 3, 6, "vytrhnutie", "relic"), ARGUS(0, 0, 64, "oci", "possession"), METAMORPHOSIS(1, 1, 48, "dvojnik", "nameless"),
        NOCTURNE(3, 3, 24, "noc", "whisper"), ECLIPSE(30, 90, 32, "kukla", "requiem"), MOTHFALL(5, 5, 0, "krdel", "curtain"), AKUMA(5, 120, 0, "akuma", "ultrakuma");

        public final int rest, deep, reach;
        /** Obrázok moci (textures/gui/moc) a kľúč jej hlbšej podoby. */
        public final String icon, second;

        Might(int rest, int deep, int reach, String icon, String second) {
            this.rest = rest;
            this.deep = deep;
            this.reach = reach;
            this.icon = icon;
            this.second = second;
        }

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
        public String key(boolean deep) { return deep ? second : key(); }
        public int rest(boolean deeper) { return deeper ? deep : rest; }
        public boolean peacock() { return ordinal() < 4; }
        public static Might of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    /** Človek, v ktorom spí mora: nevie o tom, Argos cez neho vidí a počuje. */
    public static final class Sleeper {
        public String person = "", name = "";

        public static Sleeper of(String person, String name) {
            Sleeper s = new Sleeper();
            s.person = person;
            s.name = name;
            return s;
        }
    }

    /** Čo Argos videl a na čo sa vie zmeniť: druh bytosti, jej podoba (SNBT) a meno, prázdne pri tvoroch. */
    public static final class Sight {
        public String type = "", data = "", name = "", person = "";

        /** Ten istý človek alebo ten istý druh tvora sa pamätá len raz. */
        public boolean same(Sight o) { return type.equals(o.type) && person.equals(o.person); }
    }

    public static final int SIGHTS = 12, SLEEPERS = 24;

    /** Človek v kukle; {@code servant} = číslo jeho Dvojníka, 0 = je tam len väznený. */
    public static final class Cell {
        public int id, servant, hits;
        public String person = "", name = "", level = "";
        public double x, y, z;
    }

    public List<Cell> cells = new ArrayList<>();
    public int nextCell = 1;
    public int selected;
    /** Sekundy do ďalšieho použitia základnej a hlbšej podoby. */
    public int[] rest = new int[Might.values().length], deep = new int[Might.values().length];
    public List<Sleeper> sleepers = new ArrayList<>();
    /** Tvor, ktorého telo má Argos práve na sebe; keď ho zloží, tvor je zase vo svete. */
    public String worn = "";
    public List<Sight> seen = new ArrayList<>();
    /** Cit vytiahnutý z človeka, ktorý čaká na vec: 1 + poradie emócie, 0 = nič. */
    public int pulled;
    /** Kroky sprievodcu. */
    public boolean used, slashed, warded, deeper, snapped, wheeled, doomed, direct;

    public Flock sane() {
        int n = Might.values().length;
        if (rest == null || rest.length != n) rest = new int[n];
        if (deep == null || deep.length != n) deep = new int[n];
        if (sleepers == null) sleepers = new ArrayList<>();
        if (seen == null) seen = new ArrayList<>();
        if (cells == null) cells = new ArrayList<>();
        selected = Math.floorMod(selected, n);
        return this;
    }

    public boolean ready(Might m, boolean deeper) { return (deeper ? deep : rest)[m.ordinal()] <= 0; }

    public void spend(Might m, boolean deeper) { (deeper ? deep : rest)[m.ordinal()] = m.rest(deeper); }

    /** Uplynula sekunda. */
    public void second() {
        for (int[] r : new int[][] {rest, deep}) for (int i = 0; i < r.length; i++) if (r[i] > 0) r[i]--;
    }

    public Sleeper sleeper(String person) {
        for (Sleeper s : sleepers) if (s.person.equals(person)) return s;
        return null;
    }

    /** Uloží more do človeka; {@code false} = už v ňom spí. */
    public boolean plant(String person, String name) {
        if (sleeper(person) != null || sleepers.size() >= SLEEPERS) return false;
        Sleeper s = new Sleeper();
        s.person = person;
        s.name = name;
        return sleepers.add(s);
    }

    /** Naposledy videné je prvé. */
    public void see(Sight s) {
        seen.removeIf(s::same);
        seen.addFirst(s);
        while (seen.size() > SIGHTS) seen.removeLast();
    }
}
