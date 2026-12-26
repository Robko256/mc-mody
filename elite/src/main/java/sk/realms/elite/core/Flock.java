package sk.realms.elite.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Pávy a mory zakladateľa a osem mocí kolesa ako záznamy (docs/elite/08). Čistá logika bez Minecraftu. Pierko nie je predmet, ktorý by sa dal
 * zdvojiť: koľko ich vo vejári je, sa vždy vypočíta z počtu pávov a živých sentimonštier.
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

    /** Strop skleníka: toľko kukiel sa zmestí a toľko ich treba na Noc môr. */
    public static final int CEILING = 12;
    public static final int LARVAE = 4, SWARM = 12;
    /** Koľko citov musia sentimonštrá z ľudí nabrať na jedno vajce. */
    public static final int EGG = 10;

    /** Húsenica: raz za deň dorastie. Keď zje vec obete, vyjde z nej mora, ktorá ju nájde sama. */
    public static final class Larva {
        public long since = -1;
        public String person = "", name = "";
    }

    /** Kukla mory, ktorá pozná svoju obeť. */
    public static final class Seeker {
        public String person = "", name = "";
    }

    /** Človek v kukle; {@code servant} = číslo jeho Dvojníka, 0 = je tam len väznený. */
    public static final class Cell {
        public int id, servant, hits;
        public String person = "", name = "", level = "";
        public double x, y, z;
    }

    public boolean white;
    public int blue;
    /** Vytrhnuté pierka, každé na jedno sentimonštrum. */
    public int loose;
    /** Vajcia: deň, keď pribudli. */
    public List<Long> eggs = new ArrayList<>();
    /** City nabrané z ľudí od posledného vajca. */
    public double drawn;
    public int moths, cocoons;
    public List<Larva> larvae = new ArrayList<>();
    public List<Seeker> seekers = new ArrayList<>();
    public List<Cell> cells = new ArrayList<>();
    public int nextCell = 1;
    public long day = -1, hatched = -1;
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
    public boolean used, slashed, warded, fed, deeper, snapped, wheeled, doomed, direct;

    public Flock sane() {
        int n = Might.values().length;
        if (rest == null || rest.length != n) rest = new int[n];
        if (deep == null || deep.length != n) deep = new int[n];
        if (sleepers == null) sleepers = new ArrayList<>();
        if (seen == null) seen = new ArrayList<>();
        if (eggs == null) eggs = new ArrayList<>();
        if (larvae == null) larvae = new ArrayList<>();
        while (larvae.size() < LARVAE) larvae.add(new Larva());
        if (seekers == null) seekers = new ArrayList<>();
        if (cells == null) cells = new ArrayList<>();
        selected = Math.floorMod(selected, n);
        return this;
    }

    public int peacocks() { return (white ? 1 : 0) + blue; }

    /** Pierka vo vejári: každý páv dá jedno, kým z neho nežije sentimonštrum. */
    public int feathers(int living) { return Math.max(0, peacocks() - living) + loose; }

    /** Prvé vajce: zakladateľ doň vložil vlastný cit a vyliahol sa biely páv. */
    public boolean hatch(long day) {
        if (white) return false;
        white = true;
        hatched = day;
        return true;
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

    /** Vypustí more v nočnej polovici; {@code false} = je ich tam dosť. */
    public boolean settle() {
        if (moths >= SWARM) return false;
        moths++;
        return true;
    }

    /** Húsenica zje osobnú vec. */
    public boolean feed(int nest, String person, String name) {
        if (nest < 0 || nest >= larvae.size()) return false;
        Larva l = larvae.get(nest);
        if (l.since < 0 || !l.person.isEmpty()) return false;
        l.person = person;
        l.name = name;
        return fed = true;
    }

    /** Dobehne všetky dni, ktoré medzitým prešli; {@code true} = niečo sa zmenilo. */
    public boolean grow(long now) {
        if (day < 0) day = now;
        if (now <= day) return false;
        // Po dlhej prestávke stačí posledný mesiac, viac by sa aj tak nezmestilo.
        for (day = Math.max(day, now - 28); day < now; ) next(++day);
        return true;
    }

    private void next(long d) {
        for (var it = eggs.iterator(); it.hasNext(); ) if (d > it.next()) {
            it.remove();
            blue++;
        }
        // Prvé modré vajce znesie biely sám, ďalšie rastú z citov, ktoré sentimonštrá berú ľuďom.
        if (white && blue == 0 && eggs.isEmpty() && d > hatched) eggs.add(d);
        while (white && drawn >= EGG && eggs.size() < 3) {
            drawn -= EGG;
            eggs.add(d);
        }
        if (moths == 0) return;
        cocoons = Math.min(CEILING, cocoons + Math.max(1, moths / 2));
        moths = Math.min(SWARM, moths + 1);
        for (Larva l : larvae) {
            if (l.since >= 0 && d > l.since) {
                if (l.person.isEmpty()) {
                    // Bez veci obete čaká deň a potom je z nej obyčajná kukla.
                    if (d - l.since < 2) continue;
                    cocoons = Math.min(CEILING, cocoons + 1);
                } else {
                    Seeker s = new Seeker();
                    s.person = l.person;
                    s.name = l.name;
                    seekers.add(s);
                }
                l.person = l.name = "";
                l.since = d;
            } else if (l.since < 0) l.since = d;
        }
    }
}
