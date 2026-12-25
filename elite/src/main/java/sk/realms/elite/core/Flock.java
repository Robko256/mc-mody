package sk.realms.elite.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Pávy a mory zakladateľa a osem mocí kolesa ako záznamy (docs/elite/08). Čistá logika bez Minecraftu. Pierko nie je predmet, ktorý by sa dal
 * zdvojiť: koľko ich vo vejári je, sa vždy vypočíta z počtu pávov a živých sentimonštier.
 */
public final class Flock {
    /** Moci v poradí kolesa: prvé štyri páv (vpravo), ďalšie štyri mora (vľavo). Čakanie a trvanie v sekundách, dosah v blokoch. */
    public enum Might {
        PIERKO(30, 0, 0, 24), VYTRHNUTIE(60, 0, 0, 3), OCI(90, 0, 8, 20), DVOJNIK(0, 3, 0, 8),
        NOC(0, 7, 0, 96), KUKLA(60, 0, 8, 20), KRDEL(25, 0, 0, 24), AKUMA(20, 0, 0, 48);

        /** {@code days} = čakanie v herných dňoch namiesto sekúnd. */
        public final int rest, days, lasts, reach;

        Might(int rest, int days, int lasts, int reach) {
            this.rest = rest;
            this.days = days;
            this.lasts = lasts;
            this.reach = reach;
        }

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
        public boolean peacock() { return ordinal() < 4; }
        public static Might of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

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
    /** Sekundy do ďalšieho použitia a deň, od ktorého sa dá moc s dennou prestávkou znova použiť. */
    public int[] rest = new int[Might.values().length];
    public long[] free = new long[Might.values().length];
    /** Kto akumu odmietol; z kukly vyjde premenený. */
    public List<String> refused = new ArrayList<>();
    /** Kroky sprievodcu. */
    public boolean used, slashed, warded, fed;

    public Flock sane() {
        int n = Might.values().length;
        if (rest == null || rest.length != n) rest = new int[n];
        if (free == null || free.length != n) free = new long[n];
        if (eggs == null) eggs = new ArrayList<>();
        if (larvae == null) larvae = new ArrayList<>();
        while (larvae.size() < LARVAE) larvae.add(new Larva());
        if (seekers == null) seekers = new ArrayList<>();
        if (cells == null) cells = new ArrayList<>();
        if (refused == null) refused = new ArrayList<>();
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

    /** Prestávka moci v tikoch; denné moci čakajú na začiatok dňa. */
    public boolean ready(Might m, long day) { return m.days > 0 ? day >= free[m.ordinal()] : rest[m.ordinal()] <= 0; }

    public void spend(Might m, long day) {
        if (m.days > 0) free[m.ordinal()] = day + m.days;
        else rest[m.ordinal()] = m.rest;
    }

    /** Uplynula sekunda. */
    public void second() { for (int i = 0; i < rest.length; i++) if (rest[i] > 0) rest[i]--; }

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
