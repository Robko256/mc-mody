package sk.realms.governance.core;

import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.core.TxType;
import sk.realms.economy.npc.HouseholdClass;

/** Rody: prestíž, tituly, sobáše, dedičia a výmena vládcu, keď rod vládne. */
public final class Nobles {
    public static final int START = 5, MAX = 9;

    private Nobles() {
    }

    static void ensure(State s, long day) {
        if (!s.houses.isEmpty()) return;
        Random r = new Random(s.id.getMostSignificantBits() * 13);
        List<Integer> roots = new java.util.ArrayList<>(java.util.stream.IntStream.range(0, Person.families()).boxed().toList());
        java.util.Collections.shuffle(roots, r);
        for (int i = 0; i < START; i++) {
            House h = new House();
            h.id = s.nextHouse++;
            h.root = roots.get(i);
            h.name = Person.family(h.root);
            h.leader = Person.ofHouse(r, h.root, day);
            h.age = 30 + r.nextInt(28);
            h.prestige = 65 - i * 9 + r.nextInt(7);
            h.loyalty = 40 + r.nextInt(25);
            int kids = 1 + r.nextInt(3);
            for (int k = 0; k < kids; k++) h.heirs.add(child(r, h, Math.max(1, h.age - 22 - k * 3)));
            s.houses.add(h);
        }
        // Prvý a druhý rod súperia o vplyv, tretí so štvrtým tiež.
        for (int i = 0; i + 1 < START; i += 2) {
            s.houses.get(i).rival = s.houses.get(i + 1).id;
            s.houses.get(i + 1).rival = s.houses.get(i).id;
        }
    }

    private static House.Heir child(Random r, House h, int age) {
        House.Heir x = new House.Heir();
        Person p = Person.ofHouse(r, h.root < 0 ? 0 : h.root, 0);
        x.female = p.female;
        x.name = h.root < 0 ? p.name.substring(0, p.name.indexOf(' ')) + ", " + h.name : p.name;
        x.age = age;
        return x;
    }

    // ------------------------------------------------------------------ rozhodnutia

    /** Hlava štátu udelí ďalší titul alebo ho odoberie. */
    static Realm.Refusal title(State s, UUID who, int id, boolean up, long day) {
        House h = s.house(id);
        if (!s.isHead(who)) return Realm.Refusal.NOT_HEAD;
        if (h == null) return Realm.Refusal.NOT_FOUND;
        if (up && s.law(Law.NOBILITY) == 0) return Realm.Refusal.LAW_FORBIDS;
        if (up && s.titled > 0 && day - s.titled < Realm.WEEK) return Realm.Refusal.TOO_SOON;
        int now = h.title.ordinal();
        if (up ? now == House.Title.values().length - 1 : now == 0) return Realm.Refusal.SAME;
        // Titul musí rodu pristať: vyšší vyžaduje väčšiu prestíž.
        if (up && h.prestige < needed(now + 1)) return Realm.Refusal.PRESTIGE;
        h.title = House.Title.values()[up ? now + 1 : now - 1];
        h.loyalty = Politics.clamp(h.loyalty + (up ? 18 : -30), 0, 100);
        h.prestige = Politics.clamp(h.prestige + (up ? 8 : -12), 0, 100);
        House rival = s.house(h.rival);
        if (rival != null) rival.loyalty = Politics.clamp(rival.loyalty + (up ? -10 : 5), 0, 100);
        if (up) s.titled = day;
        s.record(day, "title." + h.title.name().toLowerCase(java.util.Locale.ROOT), h.name);
        return Realm.Refusal.NONE;
    }

    public static int needed(int title) { return 15 + 15 * title; }

    public static long foundCost() { return PriceLevel.live(4_000); }

    static Realm.Refusal found(State s, UUID who, String name, Fiscal.Env e) {
        Citizen c = s.citizens.get(who);
        String t = Text.clean(name, House.MAX_NAME);
        if (c == null || !c.citizen()) return Realm.Refusal.NOT_CITIZEN;
        if (s.houseOf(who) != null) return Realm.Refusal.SAME;
        if (t.length() < 2) return Realm.Refusal.NAME;
        if (s.houses.stream().anyMatch(h -> h.name.equalsIgnoreCase(t))) return Realm.Refusal.NAME_TAKEN;
        if (s.houses.size() >= MAX) return Realm.Refusal.FULL;
        if (!pay(e, who, foundCost())) return Realm.Refusal.MONEY;
        House h = new House();
        h.id = s.nextHouse++;
        h.name = t;
        h.player = who.toString();
        h.leader = Person.of(who, c.name, e.day());
        h.age = 25;
        h.prestige = s.isHead(who) ? 45 : 20;
        h.loyalty = 60;
        s.houses.add(h);
        s.record(e.day(), "house", h.name, c.name);
        return Realm.Refusal.NONE;
    }

    /** Hostina: peniaze ľuďom, prestíž rodu. */
    static Realm.Refusal feast(State s, UUID who, long amount, Fiscal.Env e) {
        House h = s.houseOf(who);
        if (h == null) return Realm.Refusal.NOT_FOUND;
        if (amount < 1) return Realm.Refusal.AMOUNT;
        if (!pay(e, who, amount)) return Realm.Refusal.MONEY;
        h.prestige = Math.min(100, h.prestige + fame(amount));
        s.record(e.day(), "feast", h.name);
        return Realm.Refusal.NONE;
    }

    public static int fame(long amount) { return fame(amount, unit()); }

    public static long unit() { return Math.max(1, PriceLevel.live(50)); }

    public static int fame(long amount, long unit) { return (int) Math.min(25, Math.sqrt(amount / (double) unit)); }

    private static boolean pay(Fiscal.Env e, UUID who, long sum) {
        String from = "player:" + who;
        return e.balance(from) >= sum && e.pay(TxType.TRANSFER, List.of(new Leg(from, Unrest.home(e, HouseholdClass.MIDDLE), sum)), "house");
    }

    /** Vydá sa rod s hráčovým? Rozhoduje rozdiel prestíže a vernosť. */
    public static boolean willing(House own, House h) { return own.prestige + 20 >= h.prestige && h.loyalty >= 35; }

    static Realm.Refusal wed(State s, UUID who, int id, long day) {
        House own = s.houseOf(who), h = s.house(id);
        if (own == null || h == null || own == h) return Realm.Refusal.NOT_FOUND;
        if (own.bond != 0 || h.bond != 0) return Realm.Refusal.SAME;
        if (!willing(own, h)) return Realm.Refusal.UNWILLING;
        own.bond = h.id;
        h.bond = own.id;
        h.loyalty = Math.min(100, h.loyalty + 20);
        own.prestige = Math.min(100, own.prestige + h.prestige / 8);
        s.record(day, "wedding", own.name, h.name);
        return Realm.Refusal.NONE;
    }

    /** Vládca hráč odovzdá vládu dospelému dedičovi svojho rodu; ako hlava rodu si ju môže vziať späť. */
    static Realm.Refusal handOver(State s, UUID who, long day) {
        House own = s.houseOf(who);
        if (own == null) return Realm.Refusal.NOT_FOUND;
        if (s.reign == own.id && s.headPerson != null) {
            s.headPerson = null;
            s.head = who;
            s.headName = own.leader.name;
            s.record(day, "reclaimed", s.headName);
            return Realm.Refusal.NONE;
        }
        if (!s.isHead(who)) return Realm.Refusal.NOT_HEAD;
        House.Heir x = own.heir();
        if (x == null) return Realm.Refusal.NOT_YET;
        reign(s, own, x, day);
        return Realm.Refusal.NONE;
    }

    private static void reign(State s, House h, House.Heir x, long day) {
        Person p = Person.random(new Random(s.id.getLeastSignificantBits() + x.name.hashCode()), day);
        p.name = x.name;
        p.female = x.female;
        s.headPerson = p;
        s.headName = p.name;
        s.reign = h.id;
        s.record(day, "heir", x.name);
    }

    // ------------------------------------------------------------------ deň

    /** Na čele rodu je ďalší dedič; bez neho vzdialený príbuzný. */
    static void next(State s, House h, long day) {
        Random r = new Random(day * 31 + h.id);
        boolean ruled = s.headPerson != null && s.reign == h.id && s.headPerson.name.equals(h.leader.name);
        House.Heir x = h.heirs.isEmpty() ? null : h.heirs.stream().max(Comparator.comparingInt(k -> k.age)).orElseThrow();
        Person p = Person.ofHouse(r, Math.max(0, h.root), day);
        if (x != null) {
            h.heirs.remove(x);
            p.name = x.name;
            p.female = x.female;
            h.age = Math.max(House.ADULT, x.age);
        } else h.age = 25 + r.nextInt(20);
        h.leader = p;
        if (ruled) {
            s.headPerson = p;
            s.headName = p.name;
            s.record(day, "heir", p.name);
        }
    }

    static void day(State s, Random r, long day, List<Realm.News> news) {
        ensure(s, day);
        for (House h : s.houses) {
            House rival = s.house(h.rival);
            boolean kin = s.reign == h.id && s.headPerson != null || !h.player.isEmpty() && s.isHead(UUID.fromString(h.player));
            House ruling = s.houses.stream().filter(x -> !x.player.isEmpty() && s.isHead(UUID.fromString(x.player))).findFirst().orElse(s.headPerson == null ? null : s.house(s.reign));
            int want = kin ? 90 : 46 + 5 * h.title.ordinal() + (s.law(Law.NOBILITY) == 2 ? 10 : s.law(Law.NOBILITY) == 0 && h.prestige > 45 ? -10 : 0)
                    + (rival != null && rival.title.ordinal() > h.title.ordinal() ? -10 : 0) + (ruling != null && h.bond == ruling.id ? 25 : 0) + (s.mood - 50) / 4 - s.scandal / 3;
            h.loyalty = Politics.clamp(h.loyalty + Integer.signum(want - h.loyalty), 0, 100);
            // Prestíž bez činov pomaly bledne; titul ju drží.
            int hold = h.player.isEmpty() ? 28 + 10 * h.title.ordinal() : 15 + 12 * h.title.ordinal();
            if (h.prestige > hold && r.nextInt(6) == 0) h.prestige--;
            else if (h.prestige < hold && r.nextInt(4) == 0) h.prestige++;
        }
        if (Math.floorMod(day - s.founded, House.YEAR) != 0 || day == s.founded) return;
        for (House h : List.copyOf(s.houses)) {
            h.heirs.forEach(x -> x.age++);
            h.age++;
            if (h.heirs.size() < House.HEIRS && h.age < 55 && (h.player.isEmpty() || h.bond > 0) && r.nextInt(100) < 35) {
                House.Heir x = child(r, h, 0);
                h.heirs.add(x);
                s.record(day, "born", h.name, x.name);
            }
            if (!h.player.isEmpty() || r.nextInt(100) >= Math.max(0, h.age - 52) * 3) continue;
            s.record(day, "died", h.leader.name, h.name);
            h.prestige = Math.max(5, h.prestige - 5);
            next(s, h, day);
        }
    }
}
