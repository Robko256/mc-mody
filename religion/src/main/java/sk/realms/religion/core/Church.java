package sk.realms.religion.core;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Katolícka cirkev (docs/religion/06): pápež, kardinál, biskup v každom meste s kostolom, farár v každom kostole.
 * Len pravidlá, bez sveta a bez náhody. Cirkev je o politike: priazeň sa kupuje darmi, za priazeň biskup káže a zháňa hlasy,
 * farár spovedá a kult od 5. úrovne biskupov ovládne.
 */
public final class Church {
    /** Koľko dní platí dar ako priazeň, ako dlho vládne pápež a ako často biskup káže. */
    public static final int MEMORY = 28, REIGN = 224, WEEK = 7;
    /** Sumy v cenách pri základnej mzde 240 €. */
    public static final long SERMON = 1_000, VOTE = 3_000, RECOGNITION = 10_000, TAKE = 20_000, CONCLAVE = 30_000;
    public static final long[] GIFTS = {500, 2_000, 10_000};
    private static final int SINS = 60;

    /** Akého pápeža si kardináli zvolili: milosrdný rozdá všetky dary, bdelý počúva dvakrát toľko spovedí, mocný predá hlas za polovicu. */
    public enum Stance {
        MERCY, WATCH, POWER;

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

        public static Stance of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    public enum Answer { NONE, NO_MONEY, NO_FAVOUR, WAIT, NOT_CULT, LEVEL, HELD, ALREADY, NO_STATE, NOT_HEAD, NO_MOTION, NO_CHURCH }

    public static final class Gift {
        public String who = "";
        public long sum, day;
    }

    /** Biskupstvo jedného mesta. */
    public static final class Diocese {
        public String town = "";
        public List<Gift> gifts = new ArrayList<>();
        /** Ľudia, ktorých hriechy farár pozná, najnovší posledný. */
        public List<String> sins = new ArrayList<>();
        /** Biskupa drží kult. */
        public boolean held;
        public long preached = -100;
        public List<String> swayed = new ArrayList<>();
    }

    public List<Diocese> dioceses = new ArrayList<>();
    /** Hráči, ktorých pápež uznal za vládcu. */
    public List<String> recognised = new ArrayList<>();
    public int papacy;
    public long popeSince;
    public Stance stance = Stance.MERCY;
    public long day = Long.MIN_VALUE;

    public Church sane() {
        if (dioceses == null) dioceses = new ArrayList<>();
        if (recognised == null) recognised = new ArrayList<>();
        if (stance == null) stance = Stance.MERCY;
        for (Diocese d : dioceses) {
            if (d.gifts == null) d.gifts = new ArrayList<>();
            if (d.sins == null) d.sins = new ArrayList<>();
            if (d.swayed == null) d.swayed = new ArrayList<>();
        }
        return this;
    }

    public Diocese diocese(String town) {
        for (Diocese d : dioceses) if (d.town.equals(town)) return d;
        Diocese d = new Diocese();
        d.town = town;
        dioceses.add(d);
        return d;
    }

    /** Stále ID duchovného, z neho je aj jeho tvár: vždy muž. */
    public static UUID clergy(String office) {
        for (int i = 0; ; i++) {
            UUID id = UUID.nameUUIDFromBytes(("realms_religion:church:" + office + ":" + i).getBytes(StandardCharsets.UTF_8));
            if (!sk.realms.economy.people.Look.female(sk.realms.economy.people.Person.lookOf(id))) return id;
        }
    }

    // ------------------------------------------------------------------ priazeň

    public void donate(Diocese d, String who, long sum, long day) {
        Gift g = new Gift();
        g.who = who;
        g.sum = sum;
        g.day = day;
        d.gifts.add(g);
        d.gifts.removeIf(x -> day - x.day >= MEMORY);
    }

    public long favour(Diocese d, String who, long day) { return d.gifts.stream().filter(g -> g.who.equals(who) && day - g.day < MEMORY).mapToLong(g -> g.sum).sum(); }

    /** Minie priazeň, najstaršiu prvú; bez dostatku nič. */
    public boolean spend(Diocese d, String who, long cost, long day) {
        if (favour(d, who, day) < cost) return false;
        for (Gift g : d.gifts) {
            if (cost <= 0 || !g.who.equals(who) || day - g.day >= MEMORY) continue;
            long take = Math.min(cost, g.sum);
            g.sum -= take;
            cost -= take;
        }
        d.gifts.removeIf(g -> g.sum <= 0);
        return true;
    }

    public long voteCost(long vote) { return stance == Stance.POWER ? vote / 2 : vote; }

    // ------------------------------------------------------------------ spoveď a pápež

    /** Farár vyspovedá ďalších; {@code people} sú zoradení od najťažšieho svedomia. Vráti, koho si práve vypočul. */
    public List<String> confess(Diocese d, List<String> people) {
        d.sins.retainAll(people);
        List<String> heard = new ArrayList<>();
        for (String who : people) {
            if (heard.size() >= (stance == Stance.WATCH ? 2 : 1)) break;
            if (d.sins.contains(who)) continue;
            d.sins.add(who);
            heard.add(who);
        }
        while (d.sins.size() > SINS) d.sins.removeFirst();
        return heard;
    }

    public boolean reignOver(long day) { return day - popeSince >= REIGN; }

    public void conclave(Stance choice, long day) {
        papacy++;
        popeSince = day;
        stance = choice;
    }

    public boolean holdsAny() { return dioceses.stream().anyMatch(d -> d.held); }
}
