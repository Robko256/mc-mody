package sk.realms.religion.core;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import sk.realms.religion.core.Church.Clergy;
import sk.realms.religion.core.Church.Rank;

/**
 * Škandály duchovných a noviny cirkvi Posol Úsvitu (docs/religion/06). Len pravidlá nad {@link Church}; „náhoda“ je odtlačok
 * mesta a dňa, preto sa dá otestovať.
 */
public final class Gazette {
    /** Koľko škandálov si cirkev pamätá, koľko správ má číslo a za koľko dní dominikáni odhalia vymyslený škandál. */
    public static final int KEPT = 8, LINES = 5, UNMASK = 2;
    private static final List<String> PRINTED = List.of("exorcism", "house", "feast", "jubilee", "synod", "excommunication", "closed");
    /** Sumy v cenách pri základnej mzde 240 €. */
    public static final long PRINTER = 5_000;

    public enum Kind {
        FAMILY, COUPLE, WEDDING, MONEY;

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** Ako cirkev odpovie: rozhoduje povaha pápeža. */
    public enum Reply {
        NONE, HUSH, CONFESS, PUNISH;

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final class Scandal {
        public Kind kind = Kind.MONEY;
        public String town = "", who = "", name = "";
        public long day, answered;
        public boolean open, invented;
        public Reply reply = Reply.NONE;
    }

    /** Správa v novinách: kľúč textu a meno, o ktorom je. */
    public static final class Line {
        public String key = "", arg = "";
    }

    private Gazette() {
    }

    private static int roll(String what, int bound) {
        return (int) Math.floorMod(UUID.nameUUIDFromBytes(what.getBytes(StandardCharsets.UTF_8)).getMostSignificantBits(), (long) bound);
    }

    private static Scandal add(Church church, Kind kind, Clergy c, long day) {
        Scandal s = new Scandal();
        s.kind = kind;
        s.town = c.see;
        s.who = c.id;
        s.name = c.name;
        s.day = day;
        church.scandals.add(s);
        while (church.scandals.size() > KEPT) church.scandals.removeFirst();
        return s;
    }

    /** Raz za týždeň: v tretine týždňov sa niekomu z farárov či biskupov stane niečo, čo nechce ukázať. */
    public static Scandal brew(Church church, long day) {
        List<Clergy> who = church.clergy.stream().filter(c -> c.rank == Rank.BISHOP && church.scandals.stream().noneMatch(s -> s.who.equals(c.id))).toList();
        if (day % Church.WEEK != 0 || who.isEmpty() || roll("brew:" + church.born + ":" + day, 3) != 0) return null;
        Clergy c = who.get(roll("who:" + church.born + ":" + day, who.size()));
        Kind k = Kind.values()[roll("kind:" + c.id + ":" + day, Kind.values().length)];
        return allowed(church, k) ? null : add(church, k, c, day);
    }

    /** Čo synoda povolila, to už škandálom nie je. */
    private static boolean allowed(Church church, Kind k) {
        return church.marriage && k == Kind.FAMILY || church.weddings && (k == Kind.WEDDING || k == Kind.COUPLE);
    }

    /** Vymyslený škandál na biskupa mesta; vyjde hneď. */
    public static Scandal invent(Church church, String town, long day) {
        Clergy c = church.find(Rank.BISHOP, town);
        if (c == null || church.scandals.stream().anyMatch(s -> s.who.equals(c.id))) return null;
        List<Kind> kinds = java.util.Arrays.stream(Kind.values()).filter(k -> !allowed(church, k)).toList();
        Scandal s = add(church, kinds.get(roll("invent:" + c.id + ":" + day, kinds.size())), c, day);
        s.invented = true;
        publish(church, s, day);
        return s;
    }

    /** Škandál sa dostane medzi ľudí a cirkev hneď odpovie. */
    public static void publish(Church church, Scandal s, long day) {
        if (s.open) return;
        s.open = true;
        s.answered = day;
        s.reply = switch (church.program()) {
            case MERCY -> Reply.CONFESS;
            case JUSTICE -> Reply.PUNISH;
            case ZEAL -> Reply.HUSH;
        };
        church.reputation = Math.max(0, church.reputation - (s.reply == Reply.PUNISH ? 15 : s.reply == Reply.CONFESS ? 10 : 20));
        // Potrestaný biskup odíde; vymysleného pravda ochráni až po odhalení.
        if (s.reply == Reply.PUNISH) {
            Clergy c = church.person(s.who);
            if (c != null) church.die(c, day);
        }
    }

    /** Raz za deň: povesť sa pomaly vracia a dominikáni odhalia vymyslené. Vráti práve odhalené. */
    public static List<Scandal> day(Church church, long day) {
        if (day % Church.WEEK == 0) church.reputation = Math.min(100, church.reputation + 3);
        if (church.house(Church.Order.DOMINICAN) == null) return List.of();
        List<Scandal> found = church.scandals.stream().filter(s -> s.invented && s.open && day - s.answered >= UNMASK).toList();
        for (Scandal s : found) {
            church.scandals.remove(s);
            church.reputation = Math.min(100, church.reputation + 20);
            church.suspicion = Math.min(100, church.suspicion + 10);
            line(church.unmasked, "unmasked", s.name);
        }
        return found;
    }

    private static void line(List<Line> to, String key, String arg) {
        Line l = new Line();
        l.key = key;
        l.arg = arg;
        to.add(l);
    }

    /**
     * Nedeľné číslo: odhalenia, škandály, obrady týždňa a varovanie, keď pápež tuší meno. Zakladateľ môže kúpiť tlačiara
     * (číslo nevyjde) alebo mu podstrčiť správu (cirkev sa zosmiešni). Vráti, či číslo varuje pred kultom.
     */
    public static boolean issue(Church church, long day) {
        if (day % Church.WEEK != 0) return false;
        church.issue.clear();
        church.issued = day;
        if (church.bought) {
            church.bought = false;
            return false;
        }
        church.issue.addAll(church.unmasked);
        church.unmasked.clear();
        for (Scandal s : church.scandals) if (s.open && day - s.answered <= Church.WEEK && s.reply != Reply.HUSH) line(church.issue, s.reply.key(), s.name);
        if (church.planted) {
            church.planted = false;
            church.reputation = Math.max(0, church.reputation - 10);
            line(church.issue, "planted", "");
        }
        for (Church.Rite r : church.rites) if (day - r.day <= Church.WEEK && PRINTED.contains(r.kind)) line(church.issue, r.kind, r.kind.equals("excommunication") ? r.who : r.kind.equals("synod") ? "" : r.town);
        boolean warns = church.suspicion >= 60;
        if (warns) line(church.issue, "warning", "");
        line(church.issue, "mass", "");
        while (church.issue.size() > LINES) church.issue.removeLast();
        return warns;
    }

    public static List<Scandal> visible(Church church, boolean ears) {
        List<Scandal> out = new ArrayList<>(church.scandals.stream().filter(s -> s.open || ears).toList());
        java.util.Collections.reverse(out);
        return out;
    }
}
