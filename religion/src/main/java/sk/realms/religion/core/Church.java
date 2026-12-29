package sk.realms.religion.core;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Katolícka cirkev (docs/religion/06): seminarista, farár, biskup, arcibiskup, dvanásť kardinálov a pápež s darom Úsvitu.
 * Len pravidlá, bez sveta; „náhoda“ je odtlačok mena a dňa, preto sa dá otestovať. Cirkev sa nedá kúpiť: v konkláve pomáha
 * len nátlak na kardinála.
 */
public final class Church {
    /** Koľko dní platí dar ako priazeň, ako často biskup káže a koľko dní má herný rok. */
    public static final int MEMORY = 28, WEEK = 7, YEAR = 56;
    public static final int CARDINALS = 12, VOTING_AGE = 80, ROUNDS = 3;
    /** Sumy v cenách pri základnej mzde 240 €. */
    public static final long SERMON = 1_000, VOTE = 3_000, RECOGNITION = 10_000;
    public static final long[] GIFTS = {500, 2_000, 10_000};
    private static final int SINS = 60;

    /** Akým chce byť pápež: milosrdný rozdá všetky dary, spravodlivý počúva viac spovedí, bojovný vidí ostrejšie. */
    public enum Program {
        MERCY, JUSTICE, ZEAL;

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

        public static Program of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    /** Mená, z ktorých si pápež vyberá podľa programu. */
    private static final String[][] NAMES = {{"Klement", "Pius", "Ján"}, {"Lev", "Gregor", "Benedikt"}, {"Urban", "Inocent", "Július"}};

    public enum Rank {
        SEMINARIAN, PRIEST, BISHOP, ARCHBISHOP, CARDINAL, POPE;

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public enum Answer { NONE, NO_MONEY, NO_FAVOUR, WAIT, NOT_CULT, LEVEL, ALREADY, NO_STATE, NOT_HEAD, NO_MOTION, NO_CHURCH, NO_CONCLAVE, NOTHING, CURSED, NOT_RECOGNISED, NOT_YET, NO_GOODS, NOT_READY }

    /** Jeden duchovný. {@code see} je mesto (seminarista, farár, biskup) alebo štát (arcibiskup). */
    public static final class Clergy {
        public String id = "", name = "", see = "";
        public Rank rank = Rank.SEMINARIAN;
        public Program program = Program.MERCY;
        /** Vek v deň {@link #since}. */
        public int years, courage;
        public long since;

        public int age(long day) { return years + (int) (Math.max(0, day - since) / YEAR); }
    }

    public static final class Gift {
        public String who = "";
        public long sum, day;
    }

    /** Farnosť jedného mesta. */
    public static final class Diocese {
        public String town = "";
        public List<Gift> gifts = new ArrayList<>();
        /** Ľudia, ktorých farár vyspovedal, najnovší posledný. Spovedné tajomstvo nikto neuvidí. */
        public List<String> sins = new ArrayList<>();
        public long preached = -100;
        public List<String> swayed = new ArrayList<>();
    }

    /** Voľba pápeža: prebieha deň po smrti, v troch kolách. */
    public static final class Conclave {
        public long day;
        /** Koľko kôl už prebehlo. */
        public int round;
        /** Volič → komu dal hlas v poslednom kole. */
        public Map<String, String> votes = new HashMap<>();
        /** Volič → koho musí voliť, lebo naňho niekto zatlačil. */
        public Map<String, String> pressed = new HashMap<>();
        /** V ktorom kole sa naposledy tlačilo. */
        public int pushed = -1;
    }

    /** Štyri rehole; každá má v jednom meste svoj dom. */
    public enum Order {
        BENEDICTINE, FRANCISCAN, DOMINICAN, JESUIT;

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final class House {
        public Order order = Order.BENEDICTINE;
        public String town = "";
        public long since;
    }

    /** Človek schovaný v kláštore do dňa {@code until}. */
    public static final class Retreat {
        public String who = "", town = "";
        public long until;
    }

    /** Exorcista: najviac jeden na mesto, menuje ho biskup. */
    public static final class Exorcist {
        public String town = "", id = "", name = "";
        /** Pochybnosť 0 až 100; od {@link #BROKEN} ho ovládne Argos. */
        public int doubt;
        /** Druhy akumov, ktoré už videl. */
        public List<String> seen = new ArrayList<>();
        public boolean fallen;
        public long fallenDay;
        /** Nad kým sa práve modlí (0 = nad nikým) a koľko sekúnd. */
        public int target, seconds;
    }

    /** Dni medzi založením rehoľných domov, miesta v kláštore a dni v ňom. */
    public static final int FOUNDING = 2, CELLS = 3, STAY = 7;
    /** Sekundy modlitby, známy druh ide dvakrát rýchlejšie; od akej pochybnosti sa dá zlomiť a koľko trvá, kým pošlú nového. */
    public static final int PRAYER = 60, KNOWN = 30, BROKEN = 60, REPLACE = 28;

    /** Čo povolila synoda: svadby rozvedených a párov rovnakého pohlavia, manželstvo duchovných. */
    public boolean weddings, marriage, endowed;
    /** Zrnká, ktoré zakladateľ už má, a kandidát, za ktorého tlačil v konkláve. */
    public List<Integer> grains = new ArrayList<>();
    public String favoured = "";
    /** Štáty so zmluvou o školách a daniach a hráči, ktorých pápež vylúčil. */
    public List<String> concordats = new ArrayList<>(), excommunicated = new ArrayList<>();
    /** Voľby, v ktorých už biskup niekoho odporučil. */
    public List<String> endorsed = new ArrayList<>();
    /** Posledný týždeň: príjmy a výdavky pokladnice; koľko týždňov po sebe nestačila. */
    public long income, spent;
    public int broke;
    /** Deň posledného slávenia a sviatok, na ktorý sa práve vykupuje: koľko kusov už kúpili. */
    public long celebrated = Long.MIN_VALUE, stocked = Long.MIN_VALUE;
    public int[] stock = new int[3];
    public List<House> houses = new ArrayList<>();
    public List<Retreat> retreats = new ArrayList<>();
    public List<Exorcist> exorcists = new ArrayList<>();
    public long founded = Long.MIN_VALUE;
    /** Povesť cirkvi 0 až 100; od nej závisí, koľko ľudí príde na omšu. */
    public int reputation = 80;
    public List<Gazette.Scandal> scandals = new ArrayList<>();
    /** Posledné číslo Posla Úsvitu a odhalenia, ktoré čakajú na ďalšie. */
    public List<Gazette.Line> issue = new ArrayList<>(), unmasked = new ArrayList<>();
    public long issued;
    /** Zakladateľ kúpil tlačiara, resp. mu podstrčil správu. */
    public boolean bought, planted;

    /** Štyria pomocníci pápeža: štyria najsmelší kardináli. */
    public enum Office {
        SECRETARY, PREFECT, ALMONER, CHAMBERLAIN;

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public Clergy officer(Office o) {
        List<Clergy> brave = of(Rank.CARDINAL).stream().sorted(Comparator.<Clergy>comparingInt(c -> -c.courage).thenComparing(c -> c.id)).toList();
        return o.ordinal() < brave.size() ? brave.get(o.ordinal()) : null;
    }

    /** Záznam o obrade, najnovší posledný. */
    public static final class Rite {
        public String kind = "", town = "", who = "";
        public long day;
    }

    public List<Rite> rites = new ArrayList<>();
    /** Obyvateľ → deň, keď bol naposledy na omši. */
    public Map<String, Long> attended = new HashMap<>();
    /** Mesto → deň poslednej omše. */
    public Map<String, Long> massed = new HashMap<>();
    public List<Diocese> dioceses = new ArrayList<>();
    public List<Clergy> clergy = new ArrayList<>();
    /** Hráči, ktorých pápež uznal za vládcu. */
    public List<String> recognised = new ArrayList<>();
    public Conclave conclave;
    /** Koľký pápež v poradí a koľkokrát sa ktoré meno použilo. */
    public int papacy;
    public Map<String, Integer> used = new HashMap<>();
    /** Meno vládnuceho pápeža aj s číslom; prázdne počas konkláve. */
    public String popeName = "";
    /** Ako blízko je pápež k menu tvora, ktorý seje hnev (0 až 100). */
    public int suspicion;
    public long day = Long.MIN_VALUE, born;

    public Church sane() {
        if (rites == null) rites = new ArrayList<>();
        if (attended == null) attended = new HashMap<>();
        if (massed == null) massed = new HashMap<>();
        if (dioceses == null) dioceses = new ArrayList<>();
        if (clergy == null) clergy = new ArrayList<>();
        if (recognised == null) recognised = new ArrayList<>();
        if (used == null) used = new HashMap<>();
        if (popeName == null) popeName = "";
        clergy.removeIf(c -> c.rank == null || c.program == null);
        if (concordats == null) concordats = new ArrayList<>();
        if (grains == null) grains = new ArrayList<>();
        if (favoured == null) favoured = "";
        if (excommunicated == null) excommunicated = new ArrayList<>();
        if (endorsed == null) endorsed = new ArrayList<>();
        if (stock == null || stock.length != 3) stock = new int[3];
        if (houses == null) houses = new ArrayList<>();
        if (retreats == null) retreats = new ArrayList<>();
        if (exorcists == null) exorcists = new ArrayList<>();
        houses.removeIf(x -> x.order == null);
        if (scandals == null) scandals = new ArrayList<>();
        if (issue == null) issue = new ArrayList<>();
        if (unmasked == null) unmasked = new ArrayList<>();
        scandals.removeIf(x -> x.kind == null || x.reply == null);
        for (Exorcist e : exorcists) if (e.seen == null) e.seen = new ArrayList<>();
        for (Diocese d : dioceses) {
            if (d.gifts == null) d.gifts = new ArrayList<>();
            if (d.sins == null) d.sins = new ArrayList<>();
            if (d.swayed == null) d.swayed = new ArrayList<>();
        }
        if (conclave != null) {
            if (conclave.votes == null) conclave.votes = new HashMap<>();
            if (conclave.pressed == null) conclave.pressed = new HashMap<>();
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
    public static UUID body(String office) {
        for (int i = 0; ; i++) {
            UUID id = UUID.nameUUIDFromBytes(("realms_religion:church:" + office + ":" + i).getBytes(StandardCharsets.UTF_8));
            if (!sk.realms.economy.people.Look.female(sk.realms.economy.people.Person.lookOf(id))) return id;
        }
    }

    private static int roll(String what, int bound) {
        return (int) Math.floorMod(UUID.nameUUIDFromBytes(what.getBytes(StandardCharsets.UTF_8)).getMostSignificantBits(), (long) bound);
    }

    // ------------------------------------------------------------------ ľudia cirkvi

    public List<Clergy> of(Rank rank) { return clergy.stream().filter(c -> c.rank == rank).toList(); }

    public Clergy find(Rank rank, String see) { return clergy.stream().filter(c -> c.rank == rank && c.see.equals(see)).findFirst().orElse(null); }

    public Clergy person(String id) { return clergy.stream().filter(c -> c.id.equals(id)).findFirst().orElse(null); }

    public Clergy pope() { return clergy.stream().filter(c -> c.rank == Rank.POPE).findFirst().orElse(null); }

    /** Kto povolá nového seminaristu: skutočný obyvateľ, alebo {@code null}, keď sa nikto nenájde. */
    public interface Calling {
        Recruit next(String town);
    }

    public record Recruit(String id, String name, int years) { }

    /** Meno pre duchovného, ktorý prišiel odinakiaľ. */
    public interface Names {
        String of(UUID id);
    }

    private Clergy newcomer(String office, Rank rank, String see, long day, Names names) {
        UUID id = body(office);
        Clergy c = new Clergy();
        c.id = id.toString();
        c.name = names.of(id);
        c.see = see;
        c.rank = rank;
        c.program = Program.of(roll(office + "p", 3));
        c.courage = 10 + roll(office + "c", 90);
        c.years = switch (rank) {
            case SEMINARIAN -> 20;
            case PRIEST -> 30;
            case BISHOP -> 45;
            case ARCHBISHOP -> 52;
            default -> 55;
        } + roll(office + "a", 14);
        c.since = day;
        clergy.add(c);
        return c;
    }

    /** Najstarší spomedzi tých o stupeň nižšie postúpi; keď nikto nie je, príde nový odinakiaľ. */
    private void fill(Rank rank, String see, long day, Names names, boolean promote) {
        Rank below = Rank.values()[rank.ordinal() - 1];
        Clergy up = promote ? clergy.stream().filter(c -> c.rank == below).max(Comparator.<Clergy>comparingInt(c -> c.age(day)).thenComparing(c -> c.id)).orElse(null) : null;
        if (up == null) newcomer(rank.key() + ":" + see + ":" + born + ":" + day + ":" + clergy.size(), rank, see, day, names);
        else {
            up.rank = rank;
            up.see = see;
        }
    }

    /**
     * Doplní prázdne miesta: kardináli, arcibiskup v každom štáte, biskup v každom meste, seminarista v každom meste.
     * Pri vzniku cirkvi prídu všetci hotoví, neskôr sa postupuje zdola.
     */
    public void staff(List<String> towns, List<String> states, long day, Names names, Calling calling) {
        boolean first = clergy.isEmpty();
        if (first) born = day;
        // Zaniknuté mesto či štát: jeho ľudia sa stratia z cirkvi.
        clergy.removeIf(c -> (c.rank == Rank.BISHOP || c.rank == Rank.SEMINARIAN) && !towns.contains(c.see) || c.rank == Rank.ARCHBISHOP && !states.contains(c.see));
        if (towns.isEmpty()) return;
        if (pope() == null && conclave == null && first) {
            Clergy p = newcomer("pope:0", Rank.POPE, "", day, names);
            crown(p, day);
        }
        while (of(Rank.CARDINAL).size() < CARDINALS) {
            if (!first && of(Rank.ARCHBISHOP).isEmpty() && of(Rank.BISHOP).isEmpty()) break;
            Rank from = of(Rank.ARCHBISHOP).isEmpty() ? Rank.BISHOP : Rank.ARCHBISHOP;
            Clergy up = first ? null : of(from).stream().max(Comparator.<Clergy>comparingInt(c -> c.age(day)).thenComparing(c -> c.id)).orElse(null);
            if (up == null) newcomer("cardinal:" + born + ":" + day + ":" + clergy.size(), Rank.CARDINAL, "", day, names);
            else {
                up.rank = Rank.CARDINAL;
                up.see = "";
            }
        }
        for (String state : states) if (find(Rank.ARCHBISHOP, state) == null) fill(Rank.ARCHBISHOP, state, day, names, !first);
        for (String town : towns) if (find(Rank.BISHOP, town) == null) fill(Rank.BISHOP, town, day, names, false);
        for (String town : towns) if (find(Rank.SEMINARIAN, town) == null) {
            Recruit r = calling.next(town);
            if (r == null || person(r.id()) != null) continue;
            Clergy c = new Clergy();
            c.id = r.id();
            c.name = r.name();
            c.see = town;
            c.program = Program.of(roll(r.id() + "p", 3));
            c.courage = 10 + roll(r.id() + "c", 90);
            c.years = r.years();
            c.since = day;
            clergy.add(c);
        }
    }

    /** Raz za týždeň: starí duchovní zomierajú. Vráti, koho práve pochovali. */
    public List<Clergy> mortality(long day) {
        if (day % WEEK != 0) return List.of();
        List<Clergy> dead = clergy.stream().filter(c -> c.age(day) > 72 && roll(c.id + ":" + day, 100) < c.age(day) - 72).toList();
        dead.forEach(c -> die(c, day));
        return dead;
    }

    /** Smrť alebo odstúpenie; po pápežovi sa zvolá konkláve na ďalší deň. */
    public void die(Clergy c, long day) {
        clergy.remove(c);
        if (c.rank == Rank.POPE) {
            popeName = "";
            conclave = new Conclave();
            conclave.day = day + 1;
        }
    }

    private void crown(Clergy p, long day) {
        papacy++;
        p.rank = Rank.POPE;
        p.see = "";
        String[] list = NAMES[p.program.ordinal()];
        String name = list[roll(p.id + "n", list.length)];
        int n = used.merge(name, 1, Integer::sum);
        popeName = name + (n == 1 ? "" : " " + roman(n));
    }

    private static String roman(int n) {
        String[] r = {"I.", "II.", "III.", "IV.", "V.", "VI.", "VII.", "VIII.", "IX.", "X."};
        return n <= r.length ? r[n - 1] : n + ".";
    }

    public Program program() {
        Clergy p = pope();
        return p == null ? Program.MERCY : p.program;
    }

    // ------------------------------------------------------------------ konkláve

    /** Voliči: kardináli mladší než 80 rokov. */
    public List<Clergy> electors(long day) { return of(Rank.CARDINAL).stream().filter(c -> c.age(day) < VOTING_AGE).toList(); }

    public int needed(long day) {
        int n = electors(day).size();
        return conclave != null && conclave.round >= ROUNDS - 1 ? n / 2 + 1 : (2 * n + 2) / 3;
    }

    public Map<String, Integer> tally() {
        Map<String, Integer> out = new HashMap<>();
        if (conclave != null) for (String who : conclave.votes.values()) out.merge(who, 1, Integer::sum);
        return out;
    }

    private Comparator<Clergy> strongest(Map<String, Integer> last, long day) {
        return Comparator.<Clergy>comparingInt(c -> -last.getOrDefault(c.id, 0)).thenComparingInt(c -> -c.age(day)).thenComparing(c -> c.id);
    }

    /** Jedno kolo. Vráti nového pápeža, alebo {@code null} (čierny dym). */
    public Clergy round(long day) {
        if (conclave == null) return null;
        List<Clergy> electors = electors(day);
        if (electors.isEmpty()) return null;
        Map<String, Integer> last = tally();
        List<Clergy> candidates = conclave.round >= ROUNDS - 1 ? electors.stream().sorted(strongest(last, day)).limit(2).toList() : electors;
        conclave.votes.clear();
        for (Clergy e : electors) {
            String forced = conclave.pressed.get(e.id);
            Clergy pick = forced == null ? null : candidates.stream().filter(c -> c.id.equals(forced)).findFirst().orElse(null);
            // Volí rovnaký program a toho, kto už mal hlasy; inak podľa vlastnej sympatie.
            if (pick == null) pick = candidates.stream().max(Comparator.<Clergy>comparingInt(c -> (c.program == e.program ? 40 : 0) + 15 * last.getOrDefault(c.id, 0) + roll(e.id + c.id, 30))
                    .thenComparing(c -> c.id)).orElseThrow();
            conclave.votes.put(e.id, pick.id);
        }
        conclave.round++;
        Map<String, Integer> now = tally();
        Clergy best = candidates.stream().min(strongest(now, day)).orElseThrow();
        int n = electors.size();
        // V poslednom kole rozhodne väčšina, pri rovnosti starší.
        if (conclave.round < ROUNDS && now.getOrDefault(best.id, 0) < (2 * n + 2) / 3) return null;
        conclave = null;
        crown(best, day);
        return best;
    }

    /** Nátlak na najbojazlivejšieho voliča, aby volil {@code candidate}. Raz medzi kolami. */
    public Answer push(String candidate, long day) {
        if (conclave == null) return Answer.NO_CONCLAVE;
        if (conclave.pushed == conclave.round) return Answer.WAIT;
        Clergy target = person(candidate);
        if (target == null || target.rank != Rank.CARDINAL) return Answer.NO_CONCLAVE;
        Clergy weak = electors(day).stream().filter(e -> !candidate.equals(conclave.pressed.get(e.id)) && !candidate.equals(conclave.votes.get(e.id)))
                .min(Comparator.<Clergy>comparingInt(e -> e.courage).thenComparing(e -> e.id)).orElse(null);
        if (weak == null) return Answer.ALREADY;
        conclave.pressed.put(weak.id, candidate);
        favoured = candidate;
        conclave.pushed = conclave.round;
        return Answer.NONE;
    }

    // ------------------------------------------------------------------ dar Úsvitu

    /** Sila daru: čím viac veriacich, tým ostrejšie pápež vidí. */
    public int gift(int believers) { return pope() == null ? 0 : Math.min(100, 20 + believers / 2 + (program() == Program.ZEAL ? 20 : 0)); }

    /** Týždenné videnie; {@code true} = pápež práve vyslovil meno. */
    public boolean vision(int believers) {
        int g = gift(believers);
        if (g == 0) return false;
        suspicion += Math.max(1, g / 10) + (officer(Office.PREFECT) == null ? 0 : 2);
        if (suspicion < 100) return false;
        suspicion = 60;
        return true;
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

    // ------------------------------------------------------------------ obrady

    public void record(String kind, String town, String who, long day) {
        Rite r = new Rite();
        r.kind = kind;
        r.town = town;
        r.who = who;
        r.day = day;
        rites.add(r);
        while (rites.size() > 40) rites.removeFirst();
    }

    /** Kto bol na omši za posledný týždeň, toho je ťažšie ovládnuť. */
    public boolean faithful(String who, long day) {
        Long last = attended.get(who);
        return last != null && day - last <= WEEK;
    }

    /** Nedeľa mesta: siedmy deň, raz. */
    public boolean massDue(String town, long day) { return day % WEEK == 0 && !Long.valueOf(day).equals(massed.get(town)); }

    // ------------------------------------------------------------------ spoveď

    /** Farár vyspovedá ďalších; {@code people} sú zoradení od najťažšieho svedomia. Vráti, koho si práve vypočul. */
    public List<String> confess(Diocese d, List<String> people) {
        d.sins.retainAll(people);
        List<String> heard = new ArrayList<>();
        for (String who : people) {
            if (heard.size() >= (program() == Program.JUSTICE ? 2 : 1)) break;
            if (d.sins.contains(who)) continue;
            d.sins.add(who);
            heard.add(who);
        }
        while (d.sins.size() > SINS) d.sins.removeFirst();
        return heard;
    }

    // ------------------------------------------------------------------ rehole

    /** Ďalší rehoľný dom v meste, kde ich je najmenej; {@code null} = ešte nie je čas alebo už stoja všetky štyri. */
    public House establish(List<String> towns, long day) {
        houses.removeIf(x -> !towns.contains(x.town));
        if (towns.isEmpty() || houses.size() >= Order.values().length || founded != Long.MIN_VALUE && day - founded < FOUNDING) return null;
        House out = new House();
        for (Order o : Order.values()) if (house(o) == null) {
            out.order = o;
            break;
        }
        out.town = towns.stream().min(Comparator.<String>comparingLong(t -> houses.stream().filter(x -> x.town.equals(t)).count()).thenComparingInt(towns::indexOf)).orElseThrow();
        out.since = day;
        founded = day;
        houses.add(out);
        return out;
    }

    public House house(Order o) { return houses.stream().filter(x -> x.order == o).findFirst().orElse(null); }

    public boolean has(Order o, String town) {
        House h = house(o);
        return h != null && h.town.equals(town);
    }

    public Retreat retreat(String who) { return retreats.stream().filter(r -> r.who.equals(who)).findFirst().orElse(null); }

    /** Prijme človeka do kláštora, ak je v meste benediktínsky dom a voľná cela. */
    public boolean take(String town, String who, long day) {
        if (!has(Order.BENEDICTINE, town) || retreat(who) != null || retreats.stream().filter(r -> r.town.equals(town)).count() >= CELLS) return false;
        Retreat r = new Retreat();
        r.who = who;
        r.town = town;
        r.until = day + STAY;
        retreats.add(r);
        return true;
    }

    /** Prepustí tých, komu vypršal pobyt. */
    public List<Retreat> release(long day) {
        List<Retreat> out = retreats.stream().filter(r -> day >= r.until || !has(Order.BENEDICTINE, r.town)).toList();
        retreats.removeAll(out);
        return out;
    }

    // ------------------------------------------------------------------ exorcista

    public Exorcist exorcist(String town) { return exorcists.stream().filter(e -> e.town.equals(town)).findFirst().orElse(null); }

    /** Exorcista mesta; keď žiadneho nemá a biskup áno, vymenuje ho. Po padlom sa na nového čaká. */
    public Exorcist appoint(String town, long day, Names names) {
        Exorcist e = exorcist(town);
        if (e != null && e.fallen && day - e.fallenDay >= REPLACE) {
            exorcists.remove(e);
            e = null;
        }
        if (e != null || find(Rank.BISHOP, town) == null) return e;
        UUID id = body("exorcist:" + town + ":" + day);
        e = new Exorcist();
        e.town = town;
        e.id = id.toString();
        e.name = names.of(id);
        exorcists.add(e);
        return e;
    }

    public static int prayer(Exorcist e, String kind) { return e.seen.contains(kind) ? KNOWN : PRAYER; }

    /** Sekunda modlitby; {@code true} = akuma je zlomený a jeho druh si exorcista pamätá. */
    public boolean pray(Exorcist e, int target, String kind) {
        if (e.target != target) {
            e.target = target;
            e.seconds = 0;
        }
        if (++e.seconds < prayer(e, kind)) return false;
        e.target = 0;
        e.seconds = 0;
        learn(e, kind);
        return true;
    }

    public void learn(Exorcist e, String kind) { if (!e.seen.contains(kind)) e.seen.add(kind); }

    /** Udrel ho alebo vystrašil: modlitba ide od začiatku a pochybnosť rastie. */
    public void interrupt(Exorcist e) {
        e.seconds = 0;
        e.doubt = Math.min(100, e.doubt + 20);
    }

    public boolean turn(Exorcist e, long day) {
        if (e.fallen || e.doubt < BROKEN) return false;
        e.fallen = true;
        e.fallenDay = day;
        e.target = 0;
        e.seconds = 0;
        return true;
    }

    /** Raz za deň sa pochybnosť trochu vytratí. */
    public void rest() { for (Exorcist e : exorcists) if (!e.fallen) e.doubt = Math.max(0, e.doubt - 5); }
}
