package sk.realms.governance.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.core.PriceLevel;

/**
 * Vojsko a vojny (docs/governance/10). Oddiely sa hýbu po sektoroch raz za herný deň; bitka, obsadenie aj mier majú rovnaké pravidlá
 * pre štáty hráčov a pre cudzie krajiny. Obsadenie nemení vlastníka, ten sa mení až mierom.
 */
public final class Warfare {
    /** Prímerie po vojne, koľko dní pred vojnou krajina varuje a koľko oddielov môže krajina mať. */
    public static final int TRUCE = 28, WARNING = 7, CORPS = 12;
    /** Mestská stráž bráni srdce krajiny, aj keď v ňom nie je vojsko. */
    public static final int GUARD = 14;
    private static final int LOG = 12, KEEP = 8, HOSTILE = 10;

    private Warfare() {
    }

    // ------------------------------------------------------------------ vojsko

    public static List<Corps> army(Realm r, String who) { return r.armies.getOrDefault(who, List.of()); }

    public static int men(Realm r, String who) { return army(r, who).stream().mapToInt(c -> c.men).sum(); }

    public static int power(Realm r, String who) { return army(r, who).stream().mapToInt(Corps::power).sum(); }

    /** Koľko mužov smie štát mať podľa zákona o vojenskej službe. */
    public static int limit(State s) { return Math.max(10, s.population * Law.MEN[s.law(Law.SERVICE)] / 100); }

    public static long cost(Corps.Kind kind, int men) { return PriceLevel.live((long) kind.cost * men); }

    public static long wage(Corps.Kind kind) { return PriceLevel.live(kind.upkeep); }

    /** Vidí krajina cudzie vojsko? Vo vojne, ako spojenec, alebo cez správy tajnej služby. */
    public static boolean sees(Realm r, String who, String other, long day) { return friends(r, who, other) || enemies(r, who, other) || Diplomacy.relation(r, who, other).intel > day; }

    /** Denný plat vojska. */
    public static long upkeep(Realm r, String who) { return PriceLevel.live(army(r, who).stream().mapToLong(c -> (long) c.men * c.kind.upkeep).sum()); }

    private static Corps add(Realm r, String who, Corps.Kind kind, int men) {
        Corps c = new Corps();
        int[] at = Atlas.capital(r, who);
        c.id = r.nextCorps++;
        c.kind = kind;
        c.men = men;
        c.x = c.toX = at[0];
        c.z = c.toZ = at[1];
        r.armies.computeIfAbsent(who, k -> new ArrayList<>()).add(c);
        return c;
    }

    /** Vojsko cudzej krajiny pri vzniku mapy. */
    static void garrison(Realm r, Nation n) {
        for (Corps.Kind k : new Corps.Kind[]{Corps.Kind.INFANTRY, Corps.Kind.MILITIA, Corps.Kind.CAVALRY}) {
            Corps c = add(r, n.id, k, full(n, k));
            c.training = Math.min(k.drill, 40);
        }
    }

    /** Plný stav oddielu cudzej krajiny; pevná ruka má väčšie vojsko. */
    private static int full(Nation n, Corps.Kind k) {
        int base = switch (k) { case INFANTRY -> 14; case MILITIA -> 20; case CAVALRY -> 6; case SIEGE -> 3; };
        return Math.max(4, n.people * base * (60 + n.order) / 100_000);
    }

    static Realm.Refusal recruit(Realm r, State s, UUID player, Corps.Kind kind, int men, Fiscal.Env e) {
        if (!Unrest.rules(s, player)) return Realm.Refusal.NOT_HEAD;
        String me = Diplomacy.key(s);
        if (men < 1) return Realm.Refusal.AMOUNT;
        if (men(r, me) + men > limit(s)) return Realm.Refusal.MEN;
        int[] home = Atlas.capital(r, me);
        Sector at = Atlas.at(r, home[0], home[1]);
        if (at != null && at.held != null) return Realm.Refusal.TAKEN;
        // Nováčikovia doplnia oddiel, ktorý stojí doma; inak vznikne nový.
        Corps c = army(r, me).stream().filter(x -> x.kind == kind && x.x == home[0] && x.z == home[1] && !x.moving()).findFirst().orElse(null);
        if (c == null && army(r, me).size() >= CORPS) return Realm.Refusal.FULL;
        long cost = cost(kind, men);
        // Výzbroj vyrobia remeselné firmy mesta.
        if (cost > e.balance(s.account()) || Fiscal.give(s, e, Fiscal.today(s, e.day()), Spend.WORKS, cost) <= 0) return Realm.Refusal.MONEY;
        if (c == null) add(r, me, kind, men);
        else {
            c.training = (c.training * c.men + 10 * men) / (c.men + men);
            c.morale = (c.morale * c.men + 75 * men) / (c.men + men);
            c.men += men;
        }
        s.record(e.day(), "recruit", Integer.toString(men));
        return Realm.Refusal.NONE;
    }

    private static @Nullable Corps corps(Realm r, State s, int id) { return army(r, Diplomacy.key(s)).stream().filter(c -> c.id == id).findFirst().orElse(null); }

    static Realm.Refusal march(Realm r, State s, UUID player, int id, int x, int z) {
        Corps c = corps(r, s, id);
        if (!Unrest.rules(s, player)) return Realm.Refusal.NOT_HEAD;
        if (c == null) return Realm.Refusal.NOT_FOUND;
        if (Math.abs(x - c.x) > 64 || Math.abs(z - c.z) > 64) return Realm.Refusal.FAR;
        String me = Diplomacy.key(s);
        if (!open(r, me, x, z) || (c.x != x || c.z != z) && Atlas.path(c.x, c.z, x, z, p -> open(r, me, p[0], p[1])).isEmpty()) return Realm.Refusal.FAR;
        c.toX = x;
        c.toZ = z;
        return Realm.Refusal.NONE;
    }

    static Realm.Refusal disband(Realm r, State s, UUID player, int id, long day) {
        Corps c = corps(r, s, id);
        if (!Unrest.rules(s, player)) return Realm.Refusal.NOT_HEAD;
        if (c == null) return Realm.Refusal.NOT_FOUND;
        r.armies.get(Diplomacy.key(s)).remove(c);
        s.record(day, "disband", Integer.toString(c.men));
        return Realm.Refusal.NONE;
    }

    /** Cez cudziu zem sa smie len vo vojne alebo ako spojenec. */
    static boolean open(Realm r, String who, int x, int z) {
        Sector s = Atlas.at(r, x, z);
        if (s == null || s.owner.equals(who) || enemies(r, who, s.owner) || friends(r, who, s.owner)) return true;
        return s.held != null && enemies(r, who, s.held);
    }

    // ------------------------------------------------------------------ vojna

    public static @Nullable War war(Realm r, String a, String b) {
        for (War w : r.wars) if (w.open() && w.enemies(a).contains(b)) return w;
        return null;
    }

    public static boolean enemies(Realm r, String a, String b) { return war(r, a, b) != null; }

    public static List<War> wars(Realm r, String who) { return r.wars.stream().filter(w -> w.open() && w.of(who)).toList(); }

    static boolean friends(Realm r, String a, String b) {
        if (a.equals(b) || Diplomacy.active(r, a, b, Treaty.Kind.ALLIANCE) != null) return true;
        League l = Diplomacy.league(r, a);
        return l != null && l.level == League.UNION && l.members.contains(b) || wars(r, a).stream().anyMatch(w -> w.side(a).contains(b));
    }

    /** Prečo sa vojna vyhlásiť nedá. */
    public static Realm.Refusal barred(Realm r, String a, String b, long day) {
        if (a.equals(b) || r.nation(b) == null && Diplomacy.state(r, b) == null) return Realm.Refusal.NOT_FOUND;
        if (enemies(r, a, b) || wars(r, a).size() >= 2) return Realm.Refusal.AT_WAR;
        if (Diplomacy.active(r, a, b, Treaty.Kind.PACT) != null || friends(r, a, b)) return Realm.Refusal.PACT;
        return Diplomacy.relation(r, a, b).truce > day ? Realm.Refusal.TRUCE : Realm.Refusal.NONE;
    }

    static War start(Realm r, String a, String b, War.Aim aim, long day) {
        War w = new War();
        w.id = r.nextWar++;
        w.aim = aim;
        w.day = day;
        w.attackers.add(a);
        w.defenders.add(b);
        // Spojenectvo je spoločná obrana, preto sa pridajú len spojenci napadnutého.
        for (String x : all(r)) if (!w.of(x) && friends(r, b, x) && barred(r, a, x, day) == Realm.Refusal.NONE) w.defenders.add(x);
        r.wars.add(w);
        while (r.wars.size() > KEEP && !r.wars.getFirst().open()) r.wars.removeFirst();
        for (String x : w.attackers) for (String y : w.defenders) {
            Relation rel = Diplomacy.relation(r, x, y);
            rel.value = Math.max(0, rel.value - 35);
            rel.grudge = Math.min(60, rel.grudge + 25);
            rel.threat = 0;
            for (Treaty t : List.copyOf(r.treaties)) if (t.status == Treaty.Status.ACTIVE && t.between(x, y)) Diplomacy.end(r, t, day);
        }
        tell(r, w, day, "war", "state_war");
        return w;
    }

    static List<String> all(Realm r) {
        List<String> out = new ArrayList<>();
        for (Nation n : r.nations) if (n.landed) out.add(n.id);
        for (State s : r.states) out.add(Diplomacy.key(s));
        return out;
    }

    /** Záznam a správa všetkým štátom hráčov vo vojne; hovorí o vedúcej krajine druhej strany. */
    private static void tell(Realm r, War w, long day, String record, String news) {
        for (State s : r.states) {
            if (!w.of(Diplomacy.key(s))) continue;
            String foe = Diplomacy.word(r, w.enemies(Diplomacy.key(s)).getFirst());
            s.record(day, record, foe);
            if (!news.isEmpty()) r.news(s).add(new Realm.News(news, foe, 0, true));
        }
    }

    /** Stav vojny z pohľadu krajiny od −100 do 100: obsadené územie a bitky. */
    public static int score(Realm r, War w, String who) {
        boolean attack = w.attackers.contains(who);
        int out = share(r, w, w.defenders, w.attackers) - share(r, w, w.attackers, w.defenders) + w.battles;
        return Politics.clamp(attack ? out : -out, -100, 100);
    }

    /** Aká časť územia strany je obsadená, 0 až 80 bodov; počíta sa najhoršie zasiahnutá krajina. */
    private static int share(Realm r, War w, List<String> side, List<String> by) {
        int worst = 0;
        for (String x : side) {
            List<Sector> own = Atlas.of(r, x);
            if (!own.isEmpty()) worst = Math.max(worst, (int) (80 * own.stream().filter(s -> s.held != null && by.contains(s.held)).count() / own.size()));
        }
        return worst;
    }

    /** Je celá krajina obsadená? */
    static boolean beaten(Realm r, String who) {
        List<Sector> own = Atlas.of(r, who);
        return !own.isEmpty() && own.stream().allMatch(s -> s.held != null);
    }

    // ------------------------------------------------------------------ mier

    /** Náhrada, ktorú platí porazený, v €. */
    public static long tribute(Realm r, String payer) {
        Nation n = r.nation(payer);
        State s = Diplomacy.state(r, payer);
        return PriceLevel.live(100L * (n != null ? n.people : Math.max(200, s == null ? 0 : s.population)));
    }

    /** Koľko nepriateľských sektorov, ktoré sa dajú odobrať, krajina drží. */
    public static int gains(Realm r, War w, String who) { return (int) r.land.values().stream().filter(s -> !s.core && who.equals(s.held) && w.enemies(who).contains(s.owner)).count(); }

    /** Ako veľmi chce krajina mier podľa ponuky protivníka; od 50 bodov súhlasí. */
    public static Map<String, Integer> wants(Realm r, War w, String who, String by, War.Peace terms) {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("start", switch (terms) { case WHITE -> 40; case LAND -> 22; case TRIBUTE -> 18; case YIELD -> 60; });
        int score = score(r, w, who);
        m.put("war_score", -score * (terms == War.Peace.YIELD ? 1 : 3) / (terms == War.Peace.YIELD ? 2 : 4));
        m.put("weary", w.weary.getOrDefault(who, 0) / 2);
        int lost = gains(r, w, by);
        if (terms == War.Peace.LAND && lost > 0) m.put("land", -Math.min(30, 2 * lost));
        if (w.attackers.getFirst().equals(by) && terms == (w.aim == War.Aim.LAND ? War.Peace.LAND : w.aim == War.Aim.TRIBUTE ? War.Peace.TRIBUTE : null)) m.put("aim", 12);
        if (beaten(r, who)) m.put("beaten", 100);
        return m;
    }

    static Realm.Refusal offer(Realm r, State s, UUID player, int war, War.Peace terms, Fiscal.Env e) {
        if (!Unrest.rules(s, player)) return Realm.Refusal.NOT_HEAD;
        String me = Diplomacy.key(s);
        War w = open(r, war);
        if (w == null || !w.leads(me)) return Realm.Refusal.NOT_FOUND;
        if (w.offers.containsKey(me)) return Realm.Refusal.PENDING;
        if (terms == War.Peace.LAND && gains(r, w, me) == 0) return Realm.Refusal.NOT_YET;
        if (terms == War.Peace.YIELD && tribute(r, me) > e.balance(s.account())) return Realm.Refusal.MONEY;
        w.offers.put(me, new War.Offer(me, terms, e.day()));
        s.record(e.day(), "peace.offer." + low(terms), Diplomacy.word(r, w.enemies(me).getFirst()));
        return Realm.Refusal.NONE;
    }

    static Realm.Refusal answer(Realm r, State s, UUID player, int war, boolean yes, Fiscal.Env e) {
        if (!Unrest.rules(s, player)) return Realm.Refusal.NOT_HEAD;
        String me = Diplomacy.key(s);
        War w = open(r, war);
        if (w == null || !w.leads(me)) return Realm.Refusal.NOT_FOUND;
        War.Offer o = w.offers.get(w.enemies(me).getFirst());
        if (o == null) return Realm.Refusal.NOT_FOUND;
        if (yes) peace(r, w, o, e.day(), x -> e);
        else w.offers.remove(o.by());
        return Realm.Refusal.NONE;
    }

    private static @Nullable War open(Realm r, int id) {
        for (War w : r.wars) if (w.id == id && w.open()) return w;
        return null;
    }

    private static String low(Enum<?> e) { return e.name().toLowerCase(java.util.Locale.ROOT); }

    private static void peace(Realm r, War w, War.Offer o, long day, @Nullable Function<State, Fiscal.Env> envs) {
        String by = o.by(), other = w.enemies(by).getFirst();
        w.ended = day;
        w.result = o.peace();
        w.winner = o.peace() == War.Peace.WHITE ? "" : o.peace() == War.Peace.YIELD ? other : by;
        if (o.peace() == War.Peace.LAND) annex(r, w, by, day);
        if (o.peace() == War.Peace.TRIBUTE || o.peace() == War.Peace.YIELD) {
            String from = o.peace() == War.Peace.YIELD ? by : other, to = from.equals(by) ? other : by;
            State payer = Diplomacy.state(r, from), any = payer != null ? payer : Diplomacy.state(r, to);
            Fiscal.Env e = any == null || envs == null ? null : envs.apply(any);
            if (e != null) {
                long sum = payer == null ? tribute(r, from) : Math.min(tribute(r, from), e.balance(payer.account()));
                if (payer == null) Diplomacy.account(r, e, from);
                if (Diplomacy.pay(r, e, payer == null ? r.nation(from).account() : payer.account(), to, sum, "tribute")) {
                    for (String x : List.of(from, to)) {
                        State s = Diplomacy.state(r, x);
                        if (s == null) continue;
                        Fiscal.today(s, day).abroad += x.equals(to) ? sum : -sum;
                        s.record(day, x.equals(to) ? "tribute.in" : "tribute.out", Long.toString(sum));
                    }
                }
            }
        }
        // Čo neprešlo mierom, vráti sa vlastníkovi; vojská odídu z cudzej zeme domov.
        for (Sector s : r.land.values()) if (s.held != null && war(r, s.owner, s.held) == null) s.held = null;
        for (String x : all(r)) if (w.of(x)) for (Corps c : army(r, x)) {
            Sector at = Atlas.at(r, c.x, c.z);
            int[] home = Atlas.capital(r, x);
            if (at != null && !at.owner.equals(x) && !friends(r, x, at.owner)) {
                c.x = home[0];
                c.z = home[1];
            }
            c.toX = c.x;
            c.toZ = c.z;
        }
        for (String x : w.attackers) for (String y : w.defenders) {
            Diplomacy.relation(r, x, y).truce = day + TRUCE;
            Diplomacy.relation(r, x, y).value = Math.max(20, Diplomacy.relation(r, x, y).value);
        }
        tell(r, w, day, "peace." + low(o.peace()), "state_peace");
    }

    /** Dobyté sektory prejdú víťazovi ako nová provincia s nízkou vernosťou. */
    private static void annex(Realm r, War w, String by, long day) {
        State s = Diplomacy.state(r, by);
        Map<String, Province> made = new LinkedHashMap<>();
        for (Sector x : r.land.values()) {
            if (x.core || !by.equals(x.held) || !w.enemies(by).contains(x.owner)) continue;
            String from = x.owner;
            x.held = null;
            x.owner = by;
            x.province = s == null ? 0 : made.computeIfAbsent(from, k -> Atlas.add(s, Diplomacy.word(r, from), from, day)).id;
            State lost = Diplomacy.state(r, from);
            if (lost != null) Atlas.tidy(r, lost);
        }
    }

    // ------------------------------------------------------------------ deň

    static void day(Realm r, long day, @Nullable Function<State, Fiscal.Env> envs) {
        Random rnd = new Random(day * 8_191 + 5);
        for (State s : r.states) pay(r, s, envs == null ? null : envs.apply(s), day);
        for (Nation n : r.nations) if (n.landed) plan(r, n, rnd, day);
        List<String> order = new ArrayList<>(all(r));
        java.util.Collections.shuffle(order, rnd);
        for (String x : order) for (Corps c : List.copyOf(army(r, x))) {
            move(r, x, c, rnd, day);
            drill(r, x, c);
        }
        r.armies.values().forEach(a -> a.removeIf(c -> c.men < 3));
        for (War w : List.copyOf(r.wars)) if (w.open()) politics(r, w, rnd, day, envs);
        for (State s : r.states) feel(r, s);
    }

    /** Plat vojska dostanú rodiny strednej triedy; bez platu klesá morálka a muži utekajú. */
    private static void pay(Realm r, State s, Fiscal.@Nullable Env e, long day) {
        long due = upkeep(r, Diplomacy.key(s));
        if (due == 0) return;
        if (e != null && e.balance(s.account()) >= due && Fiscal.give(s, e, Fiscal.today(s, day), Spend.ORDER, due) > 0) return;
        for (Corps c : army(r, Diplomacy.key(s))) {
            c.morale = Math.max(5, c.morale - 12);
            if (c.morale < 35) c.men -= Math.max(1, c.men / 12);
        }
        s.record(day, "unpaid");
    }

    private static void drill(Realm r, String who, Corps c) {
        Sector at = Atlas.at(r, c.x, c.z);
        boolean home = at != null && at.owner.equals(who);
        if (home && !c.moving()) c.training = Math.min(Math.max(c.training, c.kind.drill), c.training + 3);
        int want = home ? 80 : 60;
        c.morale += Integer.signum(want - c.morale) * Math.min(3, Math.abs(want - c.morale));
    }

    private static void move(Realm r, String who, Corps c, Random rnd, long day) {
        for (int step = 0; step < c.kind.speed && c.moving() && c.men > 0; step++) {
            List<int[]> path = Atlas.path(c.x, c.z, c.toX, c.toZ, p -> open(r, who, p[0], p[1]));
            if (path.isEmpty()) {
                // Hranica sa medzitým zavrela.
                c.toX = c.x;
                c.toZ = c.z;
                return;
            }
            int x = path.getFirst()[0], z = path.getFirst()[1];
            Sector at = Atlas.at(r, x, z);
            List<String> foes = wars(r, who).stream().flatMap(w -> w.enemies(who).stream()).distinct().toList();
            String here = at == null ? "" : at.control();
            boolean guarded = at != null && at.core && at.held == null && foes.contains(at.owner);
            boolean army = foes.stream().anyMatch(f -> army(r, f).stream().anyMatch(o -> o.men > 0 && o.x == x && o.z == z));
            if ((army || guarded) && !battle(r, who, c, foes, x, z, guarded, rnd, day)) return;
            c.x = x;
            c.z = z;
            if (at == null || !foes.contains(here)) continue;
            // Obsadenie zaberie zvyšok dňa; vlastnú alebo spojeneckú zem vojsko oslobodí.
            boolean free = friends(r, who, at.owner);
            at.held = free ? null : who;
            return;
        }
    }

    /** Bitka o sektor. Vyhrá silnejšia strana po zarátaní terénu, opevnenia a náhody; porazený ustúpi k hlavnému mestu. */
    private static boolean battle(Realm r, String who, Corps c, List<String> foes, int x, int z, boolean fort, Random rnd, long day) {
        // K útoku sa pridajú všetky vlastné oddiely, ktoré stoja pri tom istom sektore alebo doň idú.
        List<Corps> mine = army(r, who).stream().filter(o -> o == c || o.men > 0 && o.toX == c.toX && o.toZ == c.toZ && Math.abs(o.x - x) + Math.abs(o.z - z) <= 1).toList();
        List<Corps> theirs = new ArrayList<>();
        String lead = foes.getFirst();
        for (String f : foes) for (Corps o : army(r, f)) if (o.men > 0 && o.x == x && o.z == z) {
            theirs.add(o);
            lead = f;
        }
        Sector at = Atlas.at(r, x, z);
        if (theirs.isEmpty() && at != null) lead = at.owner;
        double siege = mine.stream().filter(o -> o.kind == Corps.Kind.SIEGE).mapToInt(o -> o.men).sum();
        double attack = mine.stream().mapToInt(Corps::power).sum() * (85 + rnd.nextInt(31)) / 100.0;
        double defend = theirs.stream().mapToInt(Corps::power).sum() * (100 + Atlas.terrain(r, x, z).defence) / 100.0;
        // Hradby zosilnia obranu o polovicu; každý muž pri obliehacích strojoch ich berie o 5 %.
        if (fort) defend = (defend + GUARD) * (1 + .5 * Math.max(0, 1 - siege / 20)) - (theirs.isEmpty() ? siege / 2 : 0);
        double odds = attack / Math.max(1, attack + defend);
        boolean won = odds >= .5;
        int lostMine = losses(mine, won ? .28 * (1 - odds) * 2 : .22 + .3 * (.5 - odds)), lostTheirs = losses(theirs, won ? .22 + .3 * (odds - .5) : .28 * odds * 2);
        for (Corps o : mine) o.morale = Politics.clamp(o.morale + (won ? 6 : -14), 5, 100);
        for (Corps o : theirs) o.morale = Politics.clamp(o.morale + (won ? -14 : 6), 5, 100);
        String foe = lead;
        for (War w : wars(r, who)) {
            if (!w.enemies(who).contains(foe)) continue;
            int points = 3 + Math.min(7, (lostMine + lostTheirs) / 4);
            w.battles = Politics.clamp(w.battles + (w.attackers.contains(who) == won ? points : -points), -40, 40);
            w.log.add(new War.Battle(day, x, z, won ? who : foe, won ? foe : who, won ? lostMine : lostTheirs, won ? lostTheirs : lostMine));
            if (w.log.size() > LOG) w.log.removeFirst();
            w.weary.merge(who, 1 + lostMine / 3, Integer::sum);
            w.weary.merge(foe, 1 + lostTheirs / 3, Integer::sum);
        }
        for (String side : new String[]{who, foe}) {
            State s = Diplomacy.state(r, side);
            if (s != null) s.record(day, side.equals(who) == won ? "battle.won" : "battle.lost", Diplomacy.word(r, side.equals(who) ? foe : who));
        }
        if (won) for (Corps o : theirs) retreat(r, o, x, z);
        else for (Corps o : mine) {
            o.toX = o.x;
            o.toZ = o.z;
        }
        return won;
    }

    private static int losses(List<Corps> all, double share) {
        int sum = 0;
        for (Corps c : all) {
            int n = Math.min(c.men, (int) Math.round(c.men * Math.max(0, share)));
            c.men -= n;
            sum += n;
        }
        return sum;
    }

    private static void retreat(Realm r, Corps c, int x, int z) {
        String who = r.armies.entrySet().stream().filter(e -> e.getValue().contains(c)).map(Map.Entry::getKey).findFirst().orElse("");
        List<Sector> back = Atlas.around(r, x, z).stream().filter(s -> s.held == null && s.owner.equals(who)).toList();
        int[] home = Atlas.capital(r, who);
        Sector to = back.stream().min(Comparator.comparingInt(s -> s.distance(home[0], home[1]))).orElse(null);
        // Obkľúčený oddiel sa rozpadne.
        if (to == null) c.men = 0;
        else {
            c.x = c.toX = to.x;
            c.z = c.toZ = to.z;
        }
    }

    // ------------------------------------------------------------------ cudzie krajiny

    /** Cudzia krajina dopĺňa vojsko a vo vojne ho posiela: najprv oslobodí svoju zem, potom útočí, ak má prevahu. */
    private static void plan(Realm r, Nation n, Random rnd, long day) {
        boolean fighting = !wars(r, n.id).isEmpty();
        for (Corps.Kind k : new Corps.Kind[]{Corps.Kind.INFANTRY, Corps.Kind.MILITIA, Corps.Kind.CAVALRY}) {
            Corps c = army(r, n.id).stream().filter(x -> x.kind == k).findFirst().orElse(null);
            int full = full(n, k);
            Sector home = Atlas.at(r, n.x, n.z);
            if (c == null && home != null && home.held == null && rnd.nextInt(fighting ? 6 : 3) == 0) c = add(r, n.id, k, Math.max(4, full / 4));
            else if (c != null && c.men < full && c.x == n.x && c.z == n.z && home != null && home.held == null) c.men = Math.min(full, c.men + Math.max(1, full / (fighting ? 14 : 7)));
            if (c != null && !fighting) {
                c.toX = n.x;
                c.toZ = n.z;
            }
        }
        if (!fighting) return;
        War w = wars(r, n.id).getFirst();
        List<Corps> army = army(r, n.id);
        if (army.isEmpty()) return;
        Corps lead = army.stream().max(Comparator.comparingInt(Corps::power)).orElseThrow();
        List<Sector> lost = Atlas.of(r, n.id).stream().filter(s -> s.held != null).toList();
        int mine = power(r, n.id), theirs = w.enemies(n.id).stream().mapToInt(x -> power(r, x)).sum();
        Sector goal = lost.stream().min(Comparator.comparingInt(s -> s.distance(lead.x, lead.z))).orElse(null);
        // Útočí len na okraj krajiny; srdce nechá, kým nemá veľkú prevahu.
        if (goal == null && mine * 10 > theirs * 11) goal = r.land.values().stream().filter(s -> w.enemies(n.id).contains(s.owner) && s.held == null && (!s.core || mine > 2 * theirs + 3 * GUARD))
                .min(Comparator.<Sector>comparingInt(s -> s.distance(lead.x, lead.z)).thenComparingInt(s -> s.x * 31 + s.z)).orElse(null);
        for (Corps c : army) {
            boolean stay = goal == null || c.men < full(n, c.kind) / 3;
            c.toX = stay ? n.x : goal.x;
            c.toZ = stay ? n.z : goal.z;
        }
    }

    /** Krajina s veľmi zlým vzťahom najprv pohrozí, po týždni zaútočí; darom alebo zmluvou sa dá odvrátiť. */
    static void threaten(Realm r, State s, Nation n, long day, Random rnd) {
        String me = Diplomacy.key(s);
        Relation rel = Diplomacy.relation(r, me, n.id);
        if (rel.value >= HOSTILE + 8 || barred(r, n.id, me, day) != Realm.Refusal.NONE) {
            if (rel.threat > 0 && rel.value >= HOSTILE + 8) s.record(day, "war.calm", n.word());
            rel.threat = 0;
            return;
        }
        if (rel.threat > 0) {
            if (day - rel.threat >= WARNING) start(r, n.id, me, n.order >= 60 ? War.Aim.LAND : War.Aim.TRIBUTE, day);
            return;
        }
        if (rel.value >= HOSTILE || Math.floorMod(day, 7) != 3 || power(r, n.id) * 10 < power(r, me) * 8) return;
        rel.threat = day;
        s.record(day, "war.threat", n.word());
        r.news(s).add(new Realm.News("state_threat", n.word(), 0, true));
    }

    private static void politics(Realm r, War w, Random rnd, long day, @Nullable Function<State, Fiscal.Env> envs) {
        for (List<String> side : List.of(w.attackers, w.defenders)) for (String x : side) w.weary.merge(x, 1, (a, b) -> Math.min(100, a + b));
        String a = w.attackers.getFirst(), b = w.defenders.getFirst();
        for (String who : List.of(a, b)) {
            String foe = who.equals(a) ? b : a;
            Nation n = r.nation(who);
            War.Offer in = w.offers.get(foe);
            if (n != null && in != null && in.day() < day) {
                if (Diplomacy.sum(wants(r, w, who, foe, in.peace())) >= 50) {
                    peace(r, w, in, day, envs);
                    return;
                }
                w.offers.remove(foe);
                State s = Diplomacy.state(r, foe);
                if (s != null) s.record(day, "peace.refused", n.word());
            }
            if (beaten(r, who)) {
                // Úplne obsadená krajina kapituluje.
                peace(r, w, new War.Offer(foe, gains(r, w, foe) > 0 ? War.Peace.LAND : War.Peace.TRIBUTE, day), day, envs);
                return;
            }
            War.Offer mine = w.offers.get(who);
            if (mine != null && r.nation(foe) == null && day - mine.day() >= 7) w.offers.remove(who);
            if (n == null || mine != null || day - w.day < 5 || rnd.nextInt(4) != 0) continue;
            int score = score(r, w, who), weary = w.weary.getOrDefault(who, 0);
            War.Peace terms = score >= 25 && gains(r, w, who) > 0 ? War.Peace.LAND : score >= 20 ? War.Peace.TRIBUTE : score <= -45 ? War.Peace.YIELD : weary > 25 ? War.Peace.WHITE : null;
            if (terms == null) continue;
            War.Offer o = new War.Offer(who, terms, day);
            w.offers.put(who, o);
            State s = Diplomacy.state(r, foe);
            if (s == null) continue;
            s.record(day, "peace.offered." + low(terms), n.word());
            r.news(s).add(new Realm.News("state_offer", n.word(), 0, true));
        }
    }

    /** Vojna v náladách ľudí a vo výrobe: únava, obsadená zem a stav na fronte. */
    private static void feel(Realm r, State s) {
        String me = Diplomacy.key(s);
        int mood = 0;
        for (War w : wars(r, me)) mood += Politics.clamp((w.aim == War.Aim.HONOUR || w.defenders.contains(me) ? 0 : -5) - w.weary.getOrDefault(me, 0) / 5 + score(r, w, me) / 8, -25, 5);
        s.war = Politics.clamp(mood, -30, 8);
        List<Sector> own = Atlas.of(r, me);
        s.ruin = own.isEmpty() ? 0 : (int) (60 * own.stream().filter(x -> x.held != null).count() / own.size());
    }
}
