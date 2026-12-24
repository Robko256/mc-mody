package sk.realms.governance.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.Leg;

/**
 * Vzťahy medzi krajinami, zmluvy, clá, embargá a spolky. Hráčske štáty aj cudzie krajiny majú rovnaké pravidlá: ponuku dá jedna strana,
 * druhá o nej rozhodne podľa bodov, ktoré vidí aj hráč. Clo vyberá Economy pri zásielke, tu sa len určí sadzba.
 */
public final class Diplomacy {
    public static final int DUTY = 50, STEP = 5, NOTICE = 7;
    /** Pod týmto vzťahom krajina zavrie hranicu, nad druhým ju zasa otvorí; pod tretím vypovie zmluvy. */
    static final int CLOSE = 12, OPEN = 25, LEAVE = 25;
    private static final int KEEP = 28;
    /** Denný príjem cudzej krajiny na výpočet príspevku, pri základnej mzde 240 €. */
    private static final int INCOME = 600;

    private Diplomacy() {
    }

    // ------------------------------------------------------------------ krajiny

    public static String key(State s) { return s.id.toString(); }

    public static @Nullable State state(Realm r, String key) {
        for (State s : r.states) if (key(s).equals(key)) return s;
        return null;
    }

    /** Meno do záznamov a správ. */
    static String word(Realm r, String key) {
        State s = state(r, key);
        return s != null ? s.name : "@" + key;
    }

    static int order(State s) { return Math.min(95, 15 + 14 * s.constitution.headPowers()); }

    public static List<String> others(Realm r, State s) {
        List<String> out = new ArrayList<>();
        for (Nation n : r.nations) out.add(n.id);
        for (State x : r.states) if (x != s) out.add(key(x));
        return out;
    }

    public static Relation relation(Realm r, String a, String b) { return r.relations.computeIfAbsent(a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a, k -> new Relation()); }

    public static @Nullable Treaty active(Realm r, String a, String b, Treaty.Kind kind) {
        for (Treaty t : r.treaties) if (t.kind == kind && t.status == Treaty.Status.ACTIVE && t.between(a, b)) return t;
        return null;
    }

    public static @Nullable Treaty offered(Realm r, String a, String b, Treaty.Kind kind) {
        for (Treaty t : r.treaties) if (t.kind == kind && t.status == Treaty.Status.OFFERED && t.between(a, b)) return t;
        return null;
    }

    public static @Nullable League league(Realm r, String key) {
        for (League l : r.leagues) if (l.members.contains(key)) return l;
        return null;
    }

    static @Nullable League league(Realm r, int id) {
        for (League l : r.leagues) if (l.id == id) return l;
        return null;
    }

    private static boolean together(Realm r, String a, String b) {
        League l = league(r, a);
        return l != null && l.members.contains(b);
    }

    // ------------------------------------------------------------------ clo a hranica

    public static boolean free(Realm r, State s, Nation n) { return active(r, key(s), n.id, Treaty.Kind.TRADE) != null || together(r, key(s), n.id); }

    /** Clo v %: pri vývoze ho vyberá cudzia krajina (najmenej toľko, koľko my od nej), pri dovoze náš štát. */
    public static int duty(Realm r, State s, Nation n, boolean export) {
        if (free(r, s, n)) return 0;
        int ours = s.duty(n.id);
        return export ? Math.max(n.duty, ours) : ours;
    }

    public static boolean closed(Realm r, State s, String other) {
        Nation n = r.nation(other);
        State x = state(r, other);
        return Warfare.enemies(r, key(s), other) || s.embargo.contains(other) || n != null && n.embargo.contains(key(s)) || x != null && x.embargo.contains(key(s));
    }

    // ------------------------------------------------------------------ body

    /** Ako veľmi cudzia krajina zmluvu chce: súčet pomenovaných dôvodov, od 50 bodov súhlasí. */
    public static Map<String, Integer> wants(Realm r, State s, Nation n, Treaty.Kind kind) {
        String me = key(s);
        int ties = relation(r, me, n.id).value - 50;
        Map<String, Integer> m = new LinkedHashMap<>();
        switch (kind) {
            case PACT -> {
                m.put("start", 55);
                m.put("relation", ties);
            }
            case TRADE -> {
                m.put("start", 46);
                m.put("relation", ties);
                m.put("market", (n.market - 50) / 3);
                if (s.duty(n.id) > 0) m.put("duty", s.duty(n.id) / 4);
            }
            case ALLIANCE -> {
                m.put("start", 22);
                m.put("relation", ties * 6 / 5);
                if (active(r, me, n.id, Treaty.Kind.PACT) != null || active(r, me, n.id, Treaty.Kind.TRADE) != null) m.put("treaties", 8);
            }
        }
        if (closed(r, s, n.id)) m.put("embargo", -40);
        if (relation(r, me, n.id).intel > Math.max(0, r.lastDay)) m.put("intel", 12);
        return m;
    }

    /** Ako veľmi chce krajina do spolku, alebo súhlasí s jeho novým stupňom a príspevkom. */
    public static Map<String, Integer> wants(Realm r, State s, Nation n, int level, int fee) {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("start", 44 - 12 * level);
        m.put("relation", relation(r, key(s), n.id).value - 50);
        m.put(level == League.UNION ? "order" : "market", level == League.UNION ? 10 - Math.abs(n.order - order(s)) / 3 : (n.market - 50) / 4);
        if (active(r, key(s), n.id, Treaty.Kind.TRADE) != null) m.put("treaties", 8);
        if (fee > 0) m.put("fee", -2 * fee);
        return m;
    }

    public static int sum(Map<String, Integer> parts) { return Politics.clamp(parts.values().stream().mapToInt(Integer::intValue).sum(), 0, 100); }

    // ------------------------------------------------------------------ po rozhodnutí štátu

    /** Štát návrh schválil. */
    static void done(Realm r, State s, Motion m, long day, List<Realm.News> news) {
        String me = key(s), other = m.other;
        Relation rel = other.isEmpty() ? null : relation(r, me, other);
        switch (m.kind) {
            case TREATY -> {
                if (m.treaty == null) return;
                if (m.offer > 0) {
                    for (Treaty t : r.treaties) if (t.id == m.offer && t.status == Treaty.Status.OFFERED) sign(r, t, day);
                } else if (m.option == 1) {
                    if (active(r, me, other, m.treaty) == null && offered(r, me, other, m.treaty) == null) offer(r, me, other, m.treaty, day);
                    s.record(day, "treaty.offer." + low(m.treaty), word(r, other));
                } else {
                    Treaty t = active(r, me, other, m.treaty);
                    if (t == null) return;
                    // Výpoveď plynie týždeň; okamžité zrušenie je porušenie zmluvy.
                    if (m.option == 0) {
                        if (t.ends < 0) t.ends = day + NOTICE;
                        rel.grudge += 8;
                        s.record(day, "treaty.notice." + low(t.kind), word(r, other));
                    } else {
                        rel.grudge += 40;
                        rel.value = Math.max(0, rel.value - 25);
                        end(r, t, day);
                    }
                }
            }
            case DUTY -> {
                s.duties.put(other, m.option);
                s.record(day, "duty", word(r, other), Integer.toString(m.option));
            }
            case EMBARGO -> {
                if (m.option == 1) {
                    s.embargo.add(other);
                    rel.value = Math.max(0, rel.value - 15);
                } else s.embargo.remove(other);
                s.record(day, m.option == 1 ? "embargo" : "embargo.end", word(r, other));
                news.add(new Realm.News(m.option == 1 ? "state_embargo" : "state_embargo_end", word(r, other), 0, true));
            }
            case LEAGUE -> league(r, s, m, day, news);
            case WAR -> {
                if (m.aim != null && Warfare.barred(r, me, other, day) == Realm.Refusal.NONE) Warfare.start(r, me, other, m.aim, day);
            }
            default -> {
            }
        }
    }

    /** Štát odmietol; druhá strana si to zapamätá. */
    static void refused(Realm r, State s, Motion m, long day) {
        if (m.kind == Motion.Kind.TREATY && m.offer > 0) for (Treaty t : r.treaties) if (t.id == m.offer && t.status == Treaty.Status.OFFERED) refuse(r, t, day);
        if (m.kind == Motion.Kind.LEAGUE && m.option == Motion.JOIN) {
            League l = league(r, m.offer);
            if (l != null) l.invited.remove(key(s));
        }
    }

    private static String low(Enum<?> e) { return e.name().toLowerCase(java.util.Locale.ROOT); }

    static Treaty offer(Realm r, String by, String to, Treaty.Kind kind, long day) {
        Treaty t = new Treaty();
        t.id = r.nextTreaty++;
        t.kind = kind;
        t.by = by;
        t.to = to;
        t.day = day;
        r.treaties.add(t);
        State s = state(r, to);
        if (s != null) {
            Motion m = new Motion();
            m.kind = Motion.Kind.TREATY;
            m.treaty = kind;
            m.other = by;
            m.option = 1;
            m.offer = t.id;
            m.by = word(r, by);
            m.ties = relation(r, by, to).value;
            m.needed = Realm.APPOINT_NEEDS;
            r.submit(s, m, Realm.decider(s, Power.TREATIES), null, day);
        }
        return t;
    }

    private static void both(Realm r, Treaty t, long day, String record, String news) {
        for (String side : List.of(t.by, t.to)) {
            State s = state(r, side);
            if (s == null) continue;
            String other = word(r, t.other(side));
            s.record(day, record + low(t.kind), other);
            if (!news.isEmpty()) r.news(s).add(new Realm.News(news, other, 0, true));
        }
    }

    private static void sign(Realm r, Treaty t, long day) {
        t.status = Treaty.Status.ACTIVE;
        t.day = day;
        both(r, t, day, "treaty.", "state_treaty");
    }

    private static void refuse(Realm r, Treaty t, long day) {
        t.status = Treaty.Status.REFUSED;
        t.day = day;
        relation(r, t.by, t.to).grudge += 3;
        both(r, t, day, "treaty.refused.", "");
    }

    static void end(Realm r, Treaty t, long day) {
        t.status = Treaty.Status.ENDED;
        t.day = day;
        both(r, t, day, "treaty.end.", "state_treaty_end");
    }

    private static void league(Realm r, State s, Motion m, long day, List<Realm.News> news) {
        String me = key(s);
        League own = league(r, me);
        switch (m.option) {
            case Motion.FOUND -> {
                if (own != null) return;
                League l = new League();
                l.id = r.nextLeague++;
                l.name = m.text;
                l.members.add(me);
                l.since = day;
                r.leagues.add(l);
                s.record(day, "league", l.name);
                news.add(new Realm.News("state_league", l.name, 0, true));
            }
            case Motion.JOIN -> {
                League l = league(r, m.offer);
                if (l != null && own == null && l.invited.remove(me)) join(r, l, me, day);
            }
            case Motion.LEAVE -> {
                if (own != null) leave(r, own, me, day);
            }
            case Motion.INVITE -> {
                if (own == null || own.invited.contains(m.other) || league(r, m.other) != null) return;
                own.invited.add(m.other);
                State to = state(r, m.other);
                if (to == null) return;
                Motion ask = new Motion();
                ask.kind = Motion.Kind.LEAGUE;
                ask.option = Motion.JOIN;
                ask.offer = own.id;
                ask.other = me;
                ask.text = own.name;
                ask.by = s.name;
                ask.ties = relation(r, me, m.other).value;
                ask.needed = Realm.APPOINT_NEEDS;
                r.submit(to, ask, Realm.decider(to, Power.TREATIES), null, day);
            }
            default -> {
                // Nové pravidlá: hlasujú členovia, treba nadpolovičnú väčšinu všetkých.
                if (own == null || m.option < Motion.RULES) return;
                int level = (m.option - Motion.RULES) / 100, fee = (m.option - Motion.RULES) % 100;
                if (2 * votes(r, s, own, level, fee) <= own.members.size()) {
                    s.record(day, "league.no", own.name);
                    return;
                }
                own.level = level;
                own.fee = level >= League.BUDGET ? fee : 0;
                s.record(day, "league.rules." + level, own.name, Integer.toString(own.fee));
            }
        }
    }

    /** Koľko členov spolku podporí nové pravidlá, vrátane navrhovateľa. Štáty ostatných hráčov sa zdržia. */
    public static int votes(Realm r, State s, League l, int level, int fee) {
        int yes = 1;
        for (String x : l.members) {
            Nation n = r.nation(x);
            if (n != null && (level == l.level && fee == l.fee || sum(wants(r, s, n, level, fee)) >= 50)) yes++;
        }
        return yes;
    }

    private static void join(Realm r, League l, String who, long day) {
        l.members.add(who);
        for (String x : l.members) {
            State s = state(r, x);
            if (s == null) continue;
            s.record(day, "league.in", word(r, who), l.name);
            r.news(s).add(new Realm.News("state_league", l.name, 0, true));
        }
    }

    private static void leave(Realm r, League l, String who, long day) {
        for (String x : l.members) {
            State s = state(r, x);
            if (s != null) s.record(day, "league.out", word(r, who), l.name);
            if (!x.equals(who)) relation(r, x, who).grudge += 12;
        }
        l.members.remove(who);
    }

    /** Dar inej krajine z pokladnice; vďačnosť rastie pomaly a denne slabne. */
    static Realm.Refusal gift(Realm r, State s, UUID player, String other, long amount, Fiscal.Env e) {
        if (!player.equals(Realm.decidingPlayer(s, Realm.decider(s, Power.BUDGET)))) return Realm.Refusal.NOT_HEAD;
        if (!others(r, s).contains(other)) return Realm.Refusal.NOT_FOUND;
        if (amount < 1 || amount > e.balance(s.account())) return Realm.Refusal.AMOUNT;
        if (!pay(r, e, s.account(), other, amount, "gift")) return Realm.Refusal.MONEY;
        Relation rel = relation(r, key(s), other);
        rel.favour = Math.min(30, rel.favour + favour(amount));
        s.record(e.day(), "gift", word(r, other), Long.toString(amount));
        return Realm.Refusal.NONE;
    }

    /** O koľko bodov dar zlepší vzťah. */
    public static int favour(long amount) { return (int) Math.min(30, 2 * Math.sqrt(amount / (double) Math.max(1, PriceLevel.live(60)))); }

    static boolean pay(Realm r, Fiscal.Env e, String from, String to, long amount, String memo) {
        State s = state(r, to);
        String account = s != null ? s.account() : account(r, e, to);
        return amount > 0 && !account.equals(from) && e.ledger().hasAccount(account) && e.pay(TxType.STATE_TRANSFER, List.of(new Leg(from, account, amount)), memo);
    }

    /** Účet cudzieho mesta v Economy; smie ísť do mínusu, lebo sú to peniaze zvonka. */
    static String account(Realm r, Fiscal.Env e, String nation) {
        Nation n = r.nation(nation);
        if (n == null) return "";
        e.ledger().openCreditAccount(n.account(), "", "trade." + n.id, e.day());
        return n.account();
    }

    // ------------------------------------------------------------------ deň

    /** Denná dávka po štátoch: odpovede cudzích krajín, výpovede, vzťahy, embargá a peniaze spolkov. */
    static void day(Realm r, long day, @Nullable Function<State, Fiscal.Env> envs) {
        Random rnd = new Random(day * 6_151 + 17);
        for (Nation n : r.nations) if (day >= n.rulerUntil) n.crown(rnd, day);
        for (Treaty t : List.copyOf(r.treaties)) {
            Nation n = r.nation(t.to);
            State s = state(r, t.by);
            if (t.status == Treaty.Status.OFFERED && n != null && s != null && t.day < day) {
                if (sum(wants(r, s, n, t.kind)) >= 50) sign(r, t, day);
                else refuse(r, t, day);
            }
            if (t.status == Treaty.Status.ACTIVE && t.ends >= 0 && day >= t.ends) end(r, t, day);
        }
        r.treaties.removeIf(t -> (t.status == Treaty.Status.REFUSED || t.status == Treaty.Status.ENDED) && day - t.day > KEEP);
        for (League l : r.leagues) for (String x : List.copyOf(l.invited)) {
            Nation n = r.nation(x);
            State s = l.members.stream().map(k -> state(r, k)).filter(java.util.Objects::nonNull).findFirst().orElse(null);
            if (n == null || s == null) continue;
            l.invited.remove(x);
            if (sum(wants(r, s, n, l.level, l.fee)) >= 50 && league(r, x) == null) join(r, l, x, day);
            else s.record(day, "league.refused", word(r, x), l.name);
        }
        r.leagues.removeIf(l -> l.members.stream().noneMatch(k -> state(r, k) != null) || l.members.isEmpty());
        for (State s : r.states) {
            int mood = 0;
            for (String other : others(r, s)) {
                Nation n = r.nation(other);
                // Vzťah dvoch štátov hráčov sa počíta raz.
                if (n != null || key(s).compareTo(other) < 0) drift(r, s, other, n, state(r, other));
                if (active(r, key(s), other, Treaty.Kind.TRADE) != null) mood += 2;
                if (active(r, key(s), other, Treaty.Kind.ALLIANCE) != null) mood += 2;
                if (closed(r, s, other)) mood -= 4;
                if (n != null) {
                    mood -= duty(r, s, n, false) / 15;
                    initiative(r, s, n, day, rnd);
                    if (n.landed) Warfare.threaten(r, s, n, day, rnd);
                }
            }
            League l = league(r, key(s));
            if (l != null && l.members.size() > 1) mood += 2 + l.level;
            s.abroad = Politics.clamp(mood, -12, 8);
        }
        if (envs == null) return;
        for (League l : r.leagues) if (l.level >= League.BUDGET) funds(r, l, day, envs);
    }

    private static void drift(Realm r, State s, String other, @Nullable Nation n, @Nullable State x) {
        String me = key(s);
        Relation rel = relation(r, me, other);
        Map<String, Integer> why = new LinkedHashMap<>();
        int far = Math.abs(order(s) - (n != null ? n.order : order(x))) + Math.abs(s.constitution.model.market - (n != null ? n.market : x.constitution.model.market));
        why.put("likeness", 14 - far / 4);
        for (Treaty.Kind k : Treaty.Kind.values()) if (active(r, me, other, k) != null) why.merge("treaties", k.ties, Integer::sum);
        if (together(r, me, other)) why.put("league", 10 + 5 * league(r, me).level);
        if (n != null && !free(r, s, n) && s.duty(other) > n.duty) why.put("duty", (n.duty - s.duty(other)) / 2);
        if (Warfare.enemies(r, me, other)) why.put("war", -60);
        else if (closed(r, s, other)) why.put("embargo", -40);
        if (Atlas.touch(r, me, other)) why.put("border", -4);
        if (rel.favour > 0) why.put("favour", rel.favour);
        if (rel.grudge > 0) why.put("grudge", -Math.min(60, rel.grudge));
        if (s.scandal > 5) why.put("scandal", -Math.min(10, s.scandal / 3));
        int gap = Politics.clamp(50 + why.values().stream().mapToInt(Integer::intValue).sum(), 0, 100) - rel.value;
        rel.value += gap == 0 ? 0 : Math.abs(gap) < 8 ? Integer.signum(gap) : gap / 8;
        rel.why = why;
        rel.favour = Math.max(0, rel.favour - 1);
        rel.grudge = Math.max(0, Math.min(60, rel.grudge) - 1);
    }

    /** Čo robia cudzie krajiny samy: ponúknu obchod, vypovedia zmluvy, zavrú alebo otvoria hranicu, odídu zo spolku. */
    private static void initiative(Realm r, State s, Nation n, long day, Random rnd) {
        String me = key(s);
        Relation rel = relation(r, me, n.id);
        if (rel.value < CLOSE && n.embargo.add(me)) {
            s.record(day, "embargo.by", n.word());
            r.news(s).add(new Realm.News("state_embargo", n.word(), 0, true));
        } else if (rel.value > OPEN && !s.embargo.contains(n.id) && n.embargo.remove(me)) {
            s.record(day, "embargo.end", n.word());
            r.news(s).add(new Realm.News("state_embargo_end", n.word(), 0, true));
        }
        if (Math.floorMod(day + n.city * 3L, Realm.WEEK) != 0) return;
        if (rel.value < LEAVE) {
            for (Treaty t : r.treaties) if (t.status == Treaty.Status.ACTIVE && t.ends < 0 && t.between(me, n.id)) {
                t.ends = day + NOTICE;
                s.record(day, "treaty.leaves." + low(t.kind), n.word());
            }
            League l = league(r, me);
            if (l != null && l.members.contains(n.id)) leave(r, l, n.id, day);
            return;
        }
        if (free(r, s, n) || offered(r, me, n.id, Treaty.Kind.TRADE) != null || sum(wants(r, s, n, Treaty.Kind.TRADE)) < 52 || rnd.nextInt(3) != 0) return;
        // Odmietnutú ponuku krajina mesiac neopakuje.
        if (r.treaties.stream().anyMatch(t -> t.kind == Treaty.Kind.TRADE && t.between(me, n.id) && t.status != Treaty.Status.ACTIVE)) return;
        offer(r, n.id, me, Treaty.Kind.TRADE, day);
    }

    /** Príspevky podľa príjmu každý deň, raz za týždeň sa pokladnica rozdelí rovným dielom. */
    private static void funds(Realm r, League l, long day, Function<State, Fiscal.Env> envs) {
        State any = l.members.stream().map(k -> state(r, k)).filter(java.util.Objects::nonNull).findFirst().orElse(null);
        Fiscal.Env e = any == null ? null : envs.apply(any);
        if (e == null) return;
        e.ledger().openAccount(l.account(), AccountKind.CITY, "", l.name, day);
        for (String x : l.members) {
            State s = state(r, x);
            String from = s != null ? s.account() : account(r, e, x);
            long part = (s != null ? Math.min(Math.max(0, Fiscal.daily(s)), e.balance(from)) : PriceLevel.live(INCOME)) * l.fee / 100;
            if (part > 0 && e.pay(TxType.STATE_TRANSFER, List.of(new Leg(from, l.account(), part)), "league") && s != null) Fiscal.today(s, day).abroad -= part;
        }
        if (Math.floorMod(day - l.since, Realm.WEEK) != 0 || l.members.isEmpty()) return;
        long share = e.balance(l.account()) / l.members.size();
        for (String x : l.members) {
            State s = state(r, x);
            if (share > 0 && pay(r, e, l.account(), x, share, "league") && s != null) Fiscal.today(s, day).abroad += share;
        }
    }
}
