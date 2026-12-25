package sk.realms.governance.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.core.PriceLevel;

/**
 * Politická mapa: územie po sektoroch, záber voľnej zeme a provincie (docs/governance/10). Vlastníctvo mení len založenie štátu, záber,
 * mier a odtrhnutie; obsadenie vo vojne je samostatný údaj.
 */
public final class Atlas {
    /** Koľko dní je medzi zábermi, koľko mesiacov trvá zmena miestodržiteľa a pod akou vernosťou sa provincia búri. */
    public static final int CLAIM_WAIT = 3, GOVERNOR_WAIT = 7, ANGRY = 25, SECEDE = 14, CORE = 4, PROVINCES = 12;
    private static final int CLAIM = 3_000, RENT = 600;
    /** Kde ležia cudzie krajiny voči prvému štátu a aký majú tvar (riadky od severu). */
    private static final int[] PORT = {9, 1}, HIGH = {-8, -5};
    private static final String[] PORT_SHAPE = {" ##  ", "#### ", "#####", " ####", "  ## "}, HIGH_SHAPE = {" ### ", "#####", "#####", "#### ", " ##  "};

    private Atlas() {
    }

    // ------------------------------------------------------------------ mapa

    public static @Nullable Sector at(Realm r, int x, int z) { return r.land.get(Sector.key(x, z)); }

    public static Terrain terrain(Realm r, int x, int z) { return r.terrain == null ? Terrain.PLAINS : r.terrain.apply(x, z); }

    public static List<Sector> of(Realm r, String who) { return r.land.values().stream().filter(s -> s.owner.equals(who)).sorted(Comparator.<Sector>comparingInt(s -> s.z).thenComparingInt(s -> s.x)).toList(); }

    /** Hlavné mesto krajiny ako sektor. */
    public static int[] capital(Realm r, String who) {
        State s = Diplomacy.state(r, who);
        if (s != null) return new int[]{Sector.of(s.x), Sector.of(s.z)};
        Nation n = r.nation(who);
        return n == null ? new int[2] : new int[]{n.x, n.z};
    }

    /** Sektory, ktorých stred leží v štvorci okolo stola; vždy aspoň ten, v ktorom stôl stojí. */
    static Set<Long> square(int x, int z, int radius) {
        Set<Long> out = new HashSet<>();
        for (int i = Sector.of(x - radius); i <= Sector.of(x + radius); i++) for (int k = Sector.of(z - radius); k <= Sector.of(z + radius); k++) {
            int cx = i * Sector.SIZE + Sector.SIZE / 2, cz = k * Sector.SIZE + Sector.SIZE / 2;
            if (Math.abs(cx - x) <= radius && Math.abs(cz - z) <= radius) out.add(Sector.key(i, k));
        }
        out.add(Sector.key(Sector.of(x), Sector.of(z)));
        return out;
    }

    private static Sector put(Realm r, int x, int z, String owner) {
        Sector s = new Sector();
        s.x = x;
        s.z = z;
        s.owner = owner;
        r.land.put(Sector.key(x, z), s);
        return s;
    }

    /** Dá územie štátom, ktoré ho na mape ešte nemajú, a vedľa prvého z nich položí cudzie krajiny. */
    static void ensure(Realm r) {
        for (State s : r.states) {
            if (s.landed) continue;
            s.landed = true;
            String me = Diplomacy.key(s);
            for (long k : square(s.x, s.z, s.radius)) if (!r.land.containsKey(k)) put(r, (int) (k >> 32), (int) k, me);
            heart(r, me);
        }
        if (r.states.isEmpty()) return;
        State first = r.states.getFirst();
        for (Nation n : r.nations) {
            if (n.landed) continue;
            boolean port = n.id.equals("port");
            int[] d = port ? PORT : HIGH;
            String[] shape = port ? PORT_SHAPE : HIGH_SHAPE;
            // Miesto môže byť zabraté iným štátom hráča; vtedy krajina leží ďalej tým istým smerom.
            for (int far = 0; far < 40 && !n.landed; far++) {
                int cx = Sector.of(first.x) + d[0] + Integer.signum(d[0]) * far, cz = Sector.of(first.z) + d[1];
                List<int[]> cells = new ArrayList<>();
                for (int i = 0; i < shape.length; i++) for (int k = 0; k < shape[i].length(); k++) if (shape[i].charAt(k) == '#') cells.add(new int[]{cx + k - 2, cz + i - 2});
                if (cells.stream().anyMatch(c -> r.land.containsKey(Sector.key(c[0], c[1])))) continue;
                n.landed = true;
                n.x = cx;
                n.z = cz;
                for (int[] c : cells) put(r, c[0], c[1], n.id);
                heart(r, n.id);
                Warfare.garrison(r, n);
            }
        }
    }

    /** Štyri sektory najbližšie k hlavnému mestu sú srdce krajiny. */
    private static void heart(Realm r, String who) {
        int[] c = capital(r, who);
        of(r, who).stream().sorted(Comparator.comparingInt(s -> (s.x - c[0]) * (s.x - c[0]) + (s.z - c[1]) * (s.z - c[1]))).limit(CORE).forEach(s -> s.core = true);
    }

    static List<Sector> around(Realm r, int x, int z) {
        List<Sector> out = new ArrayList<>();
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            Sector s = at(r, x + d[0], z + d[1]);
            if (s != null) out.add(s);
        }
        return out;
    }

    /** Majú krajiny spoločnú hranicu? */
    public static boolean touch(Realm r, String a, String b) { return r.land.values().stream().anyMatch(s -> s.owner.equals(a) && around(r, s.x, s.z).stream().anyMatch(o -> o.owner.equals(b))); }

    /** Najkratšia cesta po sektoroch, cez ktoré sa smie ísť; prázdna = nedá sa. */
    static List<int[]> path(int x, int z, int toX, int toZ, Predicate<int[]> open) {
        if (x == toX && z == toZ) return List.of();
        int reach = Math.max(Math.abs(toX - x), Math.abs(toZ - z)) + 12;
        Map<Long, int[]> back = new HashMap<>();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{x, z});
        back.put(Sector.key(x, z), new int[]{x, z});
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            if (at[0] == toX && at[1] == toZ) {
                List<int[]> out = new ArrayList<>();
                for (int[] p = at; p[0] != x || p[1] != z; p = back.get(Sector.key(p[0], p[1]))) out.addFirst(p);
                return out;
            }
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int[] next = {at[0] + d[0], at[1] + d[1]};
                if (Math.abs(next[0] - x) > reach || Math.abs(next[1] - z) > reach || back.containsKey(Sector.key(next[0], next[1])) || !open.test(next)) continue;
                back.put(Sector.key(next[0], next[1]), at);
                queue.add(next);
            }
        }
        return List.of();
    }

    // ------------------------------------------------------------------ záber voľnej zeme

    /** Cena ďalšieho sektora rastie s počtom záberov. */
    public static long claimCost(State s) { return PriceLevel.live(CLAIM + CLAIM * s.claims / 6); }

    static Realm.Refusal claim(Realm r, State s, UUID player, int x, int z, Fiscal.Env e) {
        if (!Unrest.rules(s, player)) return Realm.Refusal.NOT_HEAD;
        String me = Diplomacy.key(s);
        if (at(r, x, z) != null) return Realm.Refusal.TAKEN;
        if (around(r, x, z).stream().noneMatch(o -> o.owner.equals(me))) return Realm.Refusal.FAR;
        if (e.day() - s.claimed < CLAIM_WAIT) return Realm.Refusal.TOO_SOON;
        long cost = claimCost(s);
        // Vymeranie a cesty platí štát remeselným firmám, takže peniaze ostanú v meste.
        if (cost > e.balance(s.account()) || Fiscal.give(s, e, Fiscal.today(s, e.day()), Spend.WORKS, cost) <= 0) return Realm.Refusal.MONEY;
        put(r, x, z, me);
        s.claimed = e.day();
        s.claims++;
        s.record(e.day(), "claim", Long.toString(cost));
        return Realm.Refusal.NONE;
    }

    // ------------------------------------------------------------------ provincie

    public static int size(Realm r, State s, int province) { return (int) of(r, Diplomacy.key(s)).stream().filter(x -> x.province == province).count(); }

    private static @Nullable Sector own(Realm r, State s, int x, int z) {
        Sector at = at(r, x, z);
        return at == null || !at.owner.equals(Diplomacy.key(s)) ? null : at;
    }

    static Realm.Refusal create(Realm r, State s, UUID player, String name, int x, int z, long day) {
        if (!Unrest.rules(s, player)) return Realm.Refusal.NOT_HEAD;
        String clean = Text.clean(name, Province.MAX_NAME);
        if (clean.length() < 2) return Realm.Refusal.NAME;
        if (s.provinces.stream().anyMatch(p -> p.name.equalsIgnoreCase(clean))) return Realm.Refusal.NAME_TAKEN;
        Sector at = own(r, s, x, z);
        if (at == null) return Realm.Refusal.NOT_FOUND;
        if (at.core) return Realm.Refusal.CORE;
        if (s.provinces.size() >= PROVINCES) return Realm.Refusal.FULL;
        at.province = add(s, clean, "", day).id;
        s.record(day, "province", clean);
        tidy(r, s);
        return Realm.Refusal.NONE;
    }

    static Province add(State s, String name, String from, long day) {
        Province p = new Province();
        p.id = s.nextProvince++;
        p.name = name;
        p.from = from;
        p.since = day;
        p.governor = Person.cast(Person.random(new Random(day * 31 + p.id * 977L + s.id.hashCode()), day));
        p.governorSince = day;
        if (!from.isEmpty()) {
            p.resist = 45;
            p.loyalty = 30;
        }
        s.provinces.add(p);
        return p;
    }

    /** Provincia bez územia zanikne. */
    static void tidy(Realm r, State s) { s.provinces.removeIf(p -> size(r, s, p.id) == 0); }

    static Realm.Refusal assign(Realm r, State s, UUID player, int province, int x, int z) {
        if (!Unrest.rules(s, player)) return Realm.Refusal.NOT_HEAD;
        Sector at = own(r, s, x, z);
        if (at == null || province != 0 && s.province(province) == null) return Realm.Refusal.NOT_FOUND;
        if (at.core) return Realm.Refusal.CORE;
        if (at.province == province) return Realm.Refusal.SAME;
        Province was = s.province(at.province);
        // Dobytú zem možno pričleniť inam, až keď odpor poľaví.
        if (was != null && was.resist > 10) return Realm.Refusal.NOT_YET;
        at.province = province;
        tidy(r, s);
        return Realm.Refusal.NONE;
    }

    static Realm.Refusal rule(State s, UUID player, int province, Province.Rule rule, long day) {
        Province p = s.province(province);
        if (!Unrest.rules(s, player)) return Realm.Refusal.NOT_HEAD;
        if (p == null) return Realm.Refusal.NOT_FOUND;
        if (p.rule == rule) return Realm.Refusal.SAME;
        // Odobratú samosprávu ľudia nesú ťažko.
        if (rule.ordinal() < p.rule.ordinal()) p.loyalty = Math.max(0, p.loyalty - 15);
        p.rule = rule;
        s.record(day, "province." + rule.name().toLowerCase(java.util.Locale.ROOT), p.name);
        return Realm.Refusal.NONE;
    }

    static Realm.Refusal governor(State s, UUID player, int province, long day) {
        Province p = s.province(province);
        if (!Unrest.rules(s, player)) return Realm.Refusal.NOT_HEAD;
        if (p == null) return Realm.Refusal.NOT_FOUND;
        if (day - p.governorSince < GOVERNOR_WAIT) return Realm.Refusal.TOO_SOON;
        p.governor = Person.cast(Person.random(new Random(day * 131 + p.id * 977L + s.id.hashCode()), day));
        p.governorSince = day;
        s.record(day, "province.governor", p.name, p.governor.name);
        return Realm.Refusal.NONE;
    }

    /** Kam vernosť provincie smeruje a prečo. */
    public static Map<String, Integer> ties(Realm r, State s, Province p) {
        Map<String, Integer> m = new java.util.LinkedHashMap<>();
        m.put("start", 45);
        m.put("mood", (s.mood - 50) / 2);
        m.put("governor", (p.governor.skill - 40) / 4);
        if (p.rule.loyalty > 0) m.put("rule", p.rule.loyalty);
        int[] c = capital(r, Diplomacy.key(s));
        int far = of(r, Diplomacy.key(s)).stream().filter(x -> x.province == p.id).mapToInt(x -> x.distance(c[0], c[1])).min().orElse(0);
        if (far > 3) m.put("distance", -2 * Math.min(10, far - 3));
        if (p.resist > 0) m.put("resist", -p.resist);
        String me = Diplomacy.key(s);
        int guard = Warfare.army(r, me).stream().filter(k -> at(r, k.x, k.z) != null && at(r, k.x, k.z).owner.equals(me) && at(r, k.x, k.z).province == p.id).mapToInt(k -> k.men).sum();
        if (guard > 0) m.put("garrison", Math.min(20, 5 + guard / 2));
        return m;
    }

    static void day(Realm r, State s, Fiscal.@Nullable Env e, Random rnd, long day) {
        String me = Diplomacy.key(s);
        int all = Math.max(1, of(r, me).size());
        for (Province p : List.copyOf(s.provinces)) {
            int size = size(r, s, p.id), gap = Diplomacy.sum(ties(r, s, p)) - p.loyalty;
            if (size == 0) {
                s.provinces.remove(p);
                continue;
            }
            p.loyalty += gap == 0 ? 0 : Math.abs(gap) < 5 ? Integer.signum(gap) : gap / 5;
            if (day % 2 == 0) p.resist = Math.max(0, p.resist - 1);
            if (e != null && p.rule.keep > 0) Fiscal.give(s, e, Fiscal.today(s, day), Spend.SERVICES, Fiscal.daily(s) * size / all * p.rule.keep / 100);
            // Dobytá zem odvádza raz za týždeň rentu z peňazí krajiny, ktorej patrila.
            if (e != null && r.nation(p.from) != null && Math.floorMod(day - p.since, Realm.WEEK) == 0) {
                long rent = PriceLevel.live((long) RENT * size) * (100 - p.rule.keep) / 100;
                if (Diplomacy.pay(r, e, r.nation(p.from).account(), me, rent, "rent")) Fiscal.today(s, day).abroad += rent;
            }
            p.angry = p.loyalty < ANGRY ? p.angry + 1 : 0;
            if (p.angry == 1) r.news(s).add(new Realm.News("state_province", p.name, 0, false));
            if (p.angry >= SECEDE) secede(r, s, p, day);
        }
    }

    /** Provincia odíde: dobytá späť k pôvodnej krajine, ostatná je zasa voľná zem. */
    private static void secede(Realm r, State s, Province p, long day) {
        boolean back = r.nation(p.from) != null || Diplomacy.state(r, p.from) != null;
        for (Sector x : of(r, Diplomacy.key(s))) {
            if (x.province != p.id) continue;
            x.held = null;
            x.province = 0;
            if (back) x.owner = p.from;
            else r.land.remove(Sector.key(x.x, x.z));
        }
        s.provinces.remove(p);
        s.distrust = Math.min(30, s.distrust + 5);
        s.record(day, "secede", p.name);
        r.news(s).add(new Realm.News("state_secede", p.name, 0, false));
    }
}
