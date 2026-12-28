package sk.realms.civilization.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Pravidlá svedkov, pokút a mlčania (docs/civilization/38). Čistý výpočet bez sveta; čísla sú na jednom mieste. */
public final class Law {
    public enum Crime {
        /** Vrecková krádež, bitka, zabitie. {@code fine} = koľko denných miezd mesta stojí pokuta, {@code noise} = na koľko blokov ju počuť. */
        POCKET(2, 6), ASSAULT(4, 16), MURDER(20, 24);

        public final int fine, noise;

        Crime(int fine, int noise) {
            this.fine = fine;
            this.noise = noise;
        }

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** Koľko svedok vie: nič, počul, videl kabát, videl tvár. */
    public enum Sight {
        NONE(0), HEARD(3), COAT(2), FACE(1);

        /** Značka nad hlavou ({@code Person.mark}). */
        public final int mark;

        Sight(int mark) { this.mark = mark; }

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final int FACE_RANGE = 14, COAT_RANGE = 24, REPORTERS = 3;
    /** Svedok sa najprv spamätá, potom beží; najneskôr po tomto čase to stráž vie. */
    public static final int GASP_TICKS = 40, LEAST_TICKS = 160, REPORT_TICKS = 600;
    /** Po koľkých dňoch sa na zločin zabudne. */
    public static final int FORGET_DAYS = 7;

    private Law() {
    }

    /**
     * @param clear medzi svedkom a vinníkom nie je prekážka
     * @param looks kosínus uhla medzi pohľadom svedka a vinníkom (1 = pozerá rovno naňho)
     * @param shown kosínus uhla medzi pohľadom vinníka a svedkom (1 = vinník je k svedkovi tvárou)
     */
    public static Sight sight(Crime crime, double distance, boolean clear, double looks, double shown, boolean covered, boolean dark) {
        if (clear && looks > -.1) {
            int half = dark ? 2 : 1;
            if (!covered && distance <= FACE_RANGE / (double) half && shown > -.4) return Sight.FACE;
            if (distance <= COAT_RANGE / (double) half) return Sight.COAT;
        }
        return distance <= crime.noise ? Sight.HEARD : Sight.NONE;
    }

    /** Šanca v %, že si okradnutý niečo všimne: bystrosť a to, či stojíš pred ním. */
    public static int notice(int wit, boolean behind) { return Math.clamp(10 + wit / 2 + (behind ? 0 : 40), 10, 95); }

    /** Čo sa dá naraz vytiahnuť: štvrtina úspor človeka, najviac dvojnásobok dennej mzdy. */
    public static long loot(long purse, long wage) { return purse <= 0 ? 0 : Math.min(purse, Math.min(Math.max(1, purse / 4), wage * 2)); }

    public static long fine(Crime c, long stolen, long wage) { return stolen + c.fine * Math.max(1, wage); }

    /** Vrátiť ukradnuté a odškodniť: lacnejšie než pokuta. */
    public static long amends(Crime c, long stolen, long wage) { return stolen + Math.max(1, c.fine * wage / 4); }

    public static long bribe(long fine) { return Math.max(1, fine / 2); }

    /** Vezme peniaze za mlčanie? Poctivý nie, ibaže hráčovi verí alebo sa ho bojí. */
    public static boolean bribed(int honesty, int trust, int fear) { return honesty - trust / 4 - fear / 5 < 55; }

    /** Zľakne sa? Zbraň v ruke pomáha. */
    public static boolean scared(int courage, int fear, boolean armed) { return courage - fear / 3 - (armed ? 15 : 0) < 45; }

    /** Pokuta po úteku: o štvrtinu viac, najviac trojnásobok pôvodnej. */
    public static long raise(long fine, long base) { return Math.min(base * 3, fine + Math.max(1, base / 4)); }

    // ------------------------------------------------------------------ prípady

    /** Prípad, o ktorom stráž vie. Len to, čo svedkovia naozaj videli, sa dá použiť proti hráčovi. */
    public static final class Case {
        public String id = "", settlement = "", victim = "", victimName = "";
        /** Kto to bol: ID, za ktoré ho ľudia považovali (Prízrak má cudziu tvár). Stráž ho pozná len pri {@link Sight#FACE}. */
        public String who = "", name = "";
        /** Kabát: ID predmetu na hrudi a farba, prázdne = bežný odev. */
        public String coat = "";
        public Crime crime = Crime.POCKET;
        public Sight sight = Sight.COAT;
        public long day, stolen, fine, base;
        /** Do tohto dňa ho stráž nechá na pokoji (niečo už zaplatil). */
        public long free = -1;
        /** Kde visí plagát. */
        public Long poster;

        /** Spozná stráž tohto človeka? */
        public boolean fits(String guise, String wears, boolean covered) {
            boolean same = who.equals(guise);
            if (sight == Sight.FACE && same && !covered) return true;
            // Kabát, aký nosí každý, sám o sebe nikoho neusvedčí.
            return coat.equals(wears) && (same && sight == Sight.COAT || !coat.isEmpty());
        }
    }

    /** Uložené prípady a kto bol dnes okradnutý. */
    public static final class Book {
        public List<Case> cases = new ArrayList<>();
        public Map<String, Long> robbed = new HashMap<>();
        public long day = -1;
    }
}
