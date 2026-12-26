package sk.realms.economy.power;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import sk.realms.economy.commerce.MarketEvents;
import sk.realms.economy.core.Tuning;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.finance.Loan;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.invest.Shock;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.power.Numbers.Num;
import sk.realms.economy.power.Power.Refusal;
import sk.realms.economy.power.Power.Result;

/**
 * Cisárska pečať operátora: prepísané čísla, naplánovaný vývoj, udalosti a denník zásahov. Kto smie zasahovať, overuje server
 * pri každej akcii; táto trieda už len vykonáva. Denník sa z hry nedá zmazať.
 */
public final class SealBook {
    /** Čo sa s číslom stane potom. */
    public static final int RELEASE = 0, HOLD = 1, LOCK = 2;
    /** Ako sa číslo dostane k cieľu. */
    public static final int STRAIGHT = 0, WAVE = 1, JUMP = 2;
    public static final int[] DAYS = {3, 7, 14, 28};
    public static final int CHANCE = 80;
    public static final int KEEP_LOG = 400;

    public enum Fate { BID_WIN, BID_LOSE, MOVE, CRASH, DEFAULT, REPAY, BANKRUPT }

    public enum Event { DROUGHT, FIRE, PANIC, BOOM, FEAST, VEIN }

    /** Prepísané číslo, ktoré sa drží alebo postupne vracia. */
    public static final class Pin {
        public long value;
        public int mode;
        /** Posledný deň držania; pri zamknutí {@link Long#MAX_VALUE}. */
        public long until;
        public long original;
    }

    /** Zápis v denníku. {@code unit} podľa {@link Numbers.Unit}; pri udalosti {@code word} = názov, {@code strength} 1 až 3. */
    public static final class Entry {
        public long id;
        public long day;
        public String who = "";
        /** Číslo, na ktoré sa dá zápis vrátiť; prázdne = udalosť alebo osud. */
        public String number = "";
        public String word = "";
        public String subject = "";
        public int unit;
        public long before;
        public long after;
        public int strength;
        public int mode;
        public long until;
        public boolean undone;
    }

    /** Naplánovaný vývoj čísla alebo daný výsledok. */
    public static final class Plan {
        public long id;
        public long entry;
        public String number = "";
        public long start;
        public int days;
        public long from;
        public long target;
        public int path;
        public boolean sure = true;
        /** Deň, od ktorého rozhoduje trh, lebo plán so šancou nevyšiel; −1 = vyjde. */
        public long breaks = -1;
        public boolean told;
        public boolean tell;
        public Fate fate;
        public String subject = "";
    }

    /** Násobok základnej ceny tovaru, o ktorý ju operátor posunul (vracia sa k 1). */
    public Map<String, Double> prices = new LinkedHashMap<>();
    /** Základná cena z configu v čase prvého zásahu (stotiny eura). */
    public Map<String, Long> bases = new LinkedHashMap<>();
    /** Hodnoty z configu, ktoré prepísal. */
    public Map<String, Long> values = new LinkedHashMap<>();
    /** Dopyt po tovare v bázických bodoch bežného dňa. */
    public Map<String, Long> demands = new LinkedHashMap<>();
    public Map<String, Pin> pins = new LinkedHashMap<>();
    public List<Plan> plans = new ArrayList<>();
    public List<Entry> log = new ArrayList<>();
    public long nextId = 1;
    /** Udalosti, o ktorých noviny nemajú písať ({@code druh@prvý deň}). */
    public List<String> muted = new ArrayList<>();

    /** Účinky bežiacich mocí ({@link MightBook#live}); platia popri prepísaných číslach. */
    transient Map<String, Long> live = Map.of();

    public double demand(String good) { return demands.getOrDefault(good, 10_000L) / 10_000.0; }

    void release(String good) {
        prices.remove(good);
        bases.remove(good);
    }

    void tune() {
        if (live == null || live.isEmpty()) {
            Tuning.set(values, prices);
            return;
        }
        Map<String, Long> all = new HashMap<>(values);
        all.putAll(live);
        Tuning.set(all, prices);
    }

    /** Držané ceny platia aj počas dňa: keď ich obchody posunú, vrátia sa. */
    void apply(Finance.Ctx c, PowerState all) {
        tune();
        if (pins.isEmpty()) return;
        for (var e : pins.entrySet()) if (e.getKey().startsWith("price|") && e.getValue().until >= c.day() && e.getValue().mode != RELEASE) Numbers.write(c, all, e.getKey(), e.getValue().value);
        tune();
    }

    // ---------------------------------------------------------------- čísla

    public Result set(Finance.Ctx c, PowerState all, String who, String id, long value, int mode, int days) {
        Num n = Numbers.find(c, all, id);
        if (n == null) return Result.no(Refusal.NOT_FOUND);
        if (value < n.min() || value > n.max() || mode < RELEASE || mode > LOCK || mode == HOLD && (days < 1 || days > 999)) return Result.no(Refusal.AMOUNT);
        // Nové rozhodnutie operátora ruší starý plán toho istého čísla.
        plans.removeIf(p -> p.number.equals(id));
        Entry e = entry(c.day(), who, id, n);
        e.before = n.value();
        e.mode = mode;
        write(c, all, id, value);
        e.after = value;
        long original = pins.containsKey(id) ? pins.get(id).original : n.value();
        pins.remove(id);
        if (mode != RELEASE || Numbers.returns(id)) {
            Pin p = new Pin();
            p.value = value;
            p.mode = mode;
            p.original = original;
            p.until = mode == LOCK ? Long.MAX_VALUE : mode == HOLD ? c.day() + days : c.day();
            pins.put(id, p);
        }
        e.until = mode == LOCK ? -1 : mode == HOLD ? c.day() + days : c.day();
        return Result.ok(value);
    }

    private void write(Finance.Ctx c, PowerState all, String id, long value) {
        Numbers.write(c, all, id, value);
        tune();
    }

    private Entry entry(long day, String who, String number, Num n) {
        Entry e = new Entry();
        e.id = nextId++;
        e.day = day;
        e.who = who;
        e.number = number;
        if (n != null) {
            e.word = n.key();
            e.subject = n.subject();
            e.unit = n.unit().ordinal();
        }
        log.add(e);
        while (log.size() > KEEP_LOG) log.removeFirst();
        return e;
    }

    /** Vráti číslo na hodnotu pred zásahom. Zápis ostáva, len dostane značku a pribudne nový. */
    public Result undo(Finance.Ctx c, PowerState all, String who, long id) {
        for (Entry e : log) {
            if (e.id != id) continue;
            if (e.undone) return Result.no(Refusal.ALREADY);
            boolean plan = plans.removeIf(p -> p.entry == e.id);
            if (e.number.isEmpty()) {
                if (!plan) return Result.no(Refusal.NOT_ALLOWED);
                e.undone = true;
                return Result.ok(0);
            }
            Num n = Numbers.find(c, all, e.number);
            if (n == null) return Result.no(Refusal.NOT_FOUND);
            pins.remove(e.number);
            Entry back = entry(c.day(), who, e.number, n);
            back.before = n.value();
            back.after = e.before;
            back.undone = true;
            write(c, all, e.number, e.before);
            Numbers.forget(this, e.number, e.before, n);
            tune();
            e.undone = true;
            return Result.ok(e.before);
        }
        return Result.no(Refusal.NOT_FOUND);
    }

    // ---------------------------------------------------------------- vývoj

    public Result plan(Finance.Ctx c, PowerState all, String who, String id, long target, int days, int path, boolean sure, boolean tell) {
        Num n = Numbers.find(c, all, id);
        if (n == null) return Result.no(Refusal.NOT_FOUND);
        if (target < n.min() || target > n.max() || days < 1 || days > 28 || path < STRAIGHT || path > JUMP) return Result.no(Refusal.AMOUNT);
        plans.removeIf(p -> p.number.equals(id));
        pins.remove(id);
        Entry e = entry(c.day(), who, id, n);
        e.before = n.value();
        e.after = target;
        e.mode = -1;
        e.until = c.day() + days;
        Plan p = new Plan();
        p.id = nextId++;
        p.entry = e.id;
        p.number = id;
        p.start = c.day();
        p.days = days;
        p.from = n.value();
        p.target = target;
        p.path = path;
        p.sure = sure;
        p.tell = tell;
        if (!sure && c.random().nextInt(100) >= CHANCE) p.breaks = c.day() + 1 + c.random().nextInt(days);
        plans.add(p);
        return Result.ok(target);
    }

    /** Daný výsledok namiesto čísla: ako dopadne prevzatie, čo spraví magnát, kto skrachuje, kto splatí. */
    public Result fate(Finance.Ctx c, PowerState all, String who, Fate fate, String subject, int days, boolean tell) {
        if (days < 0 || days > 28) return Result.no(Refusal.AMOUNT);
        String name = fateName(c, all, fate, subject);
        if (name.isEmpty()) return Result.no(Refusal.NOT_FOUND);
        plans.removeIf(p -> p.fate != null && p.subject.equals(subject));
        Entry e = entry(c.day(), who, "", null);
        e.word = "power.fate." + fate.name().toLowerCase(java.util.Locale.ROOT);
        e.subject = name;
        e.mode = -1;
        e.until = c.day() + days;
        Plan p = new Plan();
        p.id = nextId++;
        p.entry = e.id;
        p.fate = fate;
        p.subject = subject;
        p.start = c.day();
        p.days = days;
        p.tell = tell;
        plans.add(p);
        if (fate == Fate.BID_WIN || fate == Fate.BID_LOSE) all.magnates.bids.get(subject).forced = fate == Fate.BID_WIN ? 1 : -1;
        return Result.ok(days);
    }

    /** Koho sa osud týka, ako slovo; prázdne = už neexistuje. */
    public static String fateName(Finance.Ctx c, PowerState all, Fate fate, String subject) {
        switch (fate) {
            case BID_WIN, BID_LOSE -> {
                Listing l = all.magnates.bids.containsKey(subject) ? c.invest().listings.get(subject) : null;
                return l == null ? "" : Words.listing(c, l);
            }
            case MOVE, BANKRUPT -> {
                String[] s = subject.split("\\|");
                MagnateBook.Magnate m = all.magnates.get(s[0]);
                if (m == null || !m.active) return "";
                if (fate == Fate.MOVE) try {
                    MagnateBook.Move.valueOf(s.length > 1 ? s[1] : "");
                } catch (IllegalArgumentException e) {
                    return "";
                }
                return m.word();
            }
            case CRASH -> {
                NpcFirm f = c.npc().firm(subject);
                return f == null || !f.active() ? "" : Words.firm(f);
            }
            case DEFAULT, REPAY -> {
                Loan l = loan(all, subject);
                return l == null || l.status != Loan.ACTIVE ? "" : Words.account(c, all.magnates, l.borrower);
            }
        }
        return "";
    }

    private static Loan loan(PowerState all, String id) {
        try {
            return all.finance().credit.loan(Long.parseLong(id));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Kde má byť číslo v daný deň. Rovnaký výpočet kreslí graf na obrazovke. */
    public static long at(long from, long target, int days, int path, int day, long seed) {
        if (day >= days) return target;
        if (day <= 0 || path == JUMP) return from;
        double t = day / (double) days, v = from + (target - from) * t;
        if (path == WAVE) {
            double swing = Math.max(Math.abs(target - from) * 0.12, Math.max(Math.abs(from), Math.abs(target)) * 0.02);
            v += swing * Math.sin(day * 1.9 + seed % 7) * (0.6 + 0.4 * new Random(seed * 31 + day).nextDouble());
        }
        return Math.max(0, Math.round(v));
    }

    // ---------------------------------------------------------------- denná dávka

    void onNewDay(Finance.Ctx c, PowerRules r, PowerState all) {
        for (var it = pins.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            Pin p = e.getValue();
            Num n = Numbers.find(c, all, e.getKey());
            if (n == null) {
                it.remove();
                continue;
            }
            if (p.mode == LOCK || p.mode == HOLD && p.until >= c.day()) {
                Numbers.write(c, all, e.getKey(), p.value);
                continue;
            }
            // Pustené číslo sa vracia o 20 % rozdielu za deň, nie skokom.
            if (!Numbers.returns(e.getKey()) || Numbers.ease(this, e.getKey(), p)) it.remove();
        }
        for (Plan p : List.copyOf(plans)) {
            if (p.fate != null) fate(c, r, all, p);
            else step(c, all, p);
        }
        tune();
        muted.removeIf(m -> Long.parseLong(m.substring(m.indexOf('@') + 1)) < c.day() - 14);
    }

    private void step(Finance.Ctx c, PowerState all, Plan p) {
        Num n = Numbers.find(c, all, p.number);
        int day = (int) (c.day() - p.start);
        if (n == null || p.breaks >= 0 && c.day() >= p.breaks) {
            plans.remove(p);
            return;
        }
        long v = Math.max(n.min(), Math.min(n.max(), at(p.from, p.target, p.days, p.path, day, p.id)));
        long was = n.value();
        Numbers.write(c, all, p.number, v);
        tune();
        boolean moved = Math.abs(v - p.from) * 25 >= Math.max(1, p.from);
        if (p.tell && !p.told && moved) {
            p.told = true;
            boolean up = p.target > p.from;
            all.press.add(c.day(), "fate_" + n.topic() + (up ? "_up" : "_down"), n.topic().equals("goods") ? "market" : n.topic().equals("city") || n.topic().equals("people") ? "city" : "exchange",
                    3, target(p.number), 0, n.subject().isEmpty() ? Words.key(n.key()) : n.subject(), Words.whole(p.from == 0 ? 10_000 : Math.abs(v - p.from) * 10_000 / p.from));
        }
        if (day >= p.days) {
            plans.remove(p);
            if (Numbers.returns(p.number)) {
                Pin x = new Pin();
                x.value = p.target;
                x.mode = RELEASE;
                x.original = p.from;
                x.until = c.day();
                pins.put(p.number, x);
            }
        }
    }

    private static String target(String number) {
        String[] s = number.split("\\|", 2);
        return switch (s[0]) {
            case "price", "stock", "demand" -> "good:" + s[1];
            case "share", "cash", "workers", "firmprice" -> "firm:" + s[1];
            case "trust", "deposit", "reserves" -> "bank:" + s[1];
            default -> "";
        };
    }

    private void fate(Finance.Ctx c, PowerRules r, PowerState all, Plan p) {
        if (fateName(c, all, p.fate, p.subject).isEmpty()) {
            plans.remove(p);
            return;
        }
        if (p.fate == Fate.BID_WIN || p.fate == Fate.BID_LOSE || c.day() < p.start + p.days) return;
        plans.remove(p);
        switch (p.fate) {
            case MOVE -> {
                String[] s = p.subject.split("\\|");
                all.magnates.plan(all.magnates.get(s[0]), c.day(), 2 + c.random().nextInt(8), MagnateBook.Move.valueOf(s[1]), true);
            }
            case BANKRUPT -> all.magnates.bankrupt(c, all, all.magnates.get(p.subject));
            case CRASH -> c.npc().crash(c.ledger(), c.events(), c.economy().centralBank(), c.npcRules(), c.npc().firm(p.subject), c.day());
            case DEFAULT -> all.finance().credit.forceDefault(c, loan(all, p.subject));
            case REPAY -> {
                Loan l = loan(all, p.subject);
                long owed = l.left + l.owedInterest;
                PowerState.operatorMoney(c, l.borrower, Math.max(0, owed - c.ledger().balance(l.borrower)));
                all.finance().credit.repay(c, l.id, l.borrower, owed);
            }
            default -> {
            }
        }
    }

    // ---------------------------------------------------------------- udalosti

    /** Sila v % bežnej udalosti. */
    public static int force(int strength) { return strength <= 1 ? 60 : strength == 2 ? 100 : 130; }

    /**
     * Spustí udalosť. Trh ju pocíti zajtra ráno rovnakou cestou ako náhodnú; panika začne hneď.
     *
     * @param mine UUID operátora, ktorého banky panika obíde; prázdne = zasiahne všetky
     * @param tell či o nej noviny napíšu
     */
    public Result event(Finance.Ctx c, PowerState all, String who, Event kind, int strength, String mine, boolean tell) {
        if (strength < 1 || strength > 3) return Result.no(Refusal.AMOUNT);
        int days = 2 + strength * 2;
        switch (kind) {
            case DROUGHT -> market(c, all, MarketEvents.Kind.DROUGHT, days, strength, tell);
            case FIRE -> market(c, all, c.random().nextBoolean() ? MarketEvents.Kind.MILL_FIRE : MarketEvents.Kind.SAWMILL_FIRE, days, strength, tell);
            case FEAST -> market(c, all, MarketEvents.Kind.CITY_FEAST, days, strength, tell);
            case VEIN -> market(c, all, MarketEvents.Kind.NEW_VEIN, days, strength, tell);
            case BOOM -> {
                market(c, all, MarketEvents.Kind.BUILDING_BOOM, days, strength, tell);
                c.invest().shocks.add(new Shock(-1, c.day(), c.day() + 1, c.day() + days * 2L, 12 * force(strength), 0));
            }
            case PANIC -> {
                NpcBank weak = null;
                for (NpcBank b : c.npc().banks()) {
                    if (!b.active() || !mine.isEmpty() && b.isPlayer() && b.owner().equals(mine)) continue;
                    c.npc().setReputation(b, b.reputation() - 10 * strength);
                    if (weak == null || b.reputation() < weak.reputation()) weak = b;
                }
                if (weak == null) return Result.no(Refusal.NOT_FOUND);
                c.npc().startPanic(weak, 1 + strength);
                if (tell) all.press.add(c.day(), "bank_panic", "exchange", strength, "bank:" + weak.id(), -1, Words.bank(weak));
            }
        }
        Entry e = entry(c.day(), who, "", null);
        e.word = "power.event." + kind.name().toLowerCase(java.util.Locale.ROOT);
        e.strength = strength;
        return Result.ok(strength);
    }

    private void market(Finance.Ctx c, PowerState all, MarketEvents.Kind kind, int days, int strength, boolean tell) {
        // Rovnaká udalosť naraz dvakrát by sa násobila; nová nahradí starú.
        all.events().events.removeIf(e -> e.kind() == kind);
        all.events().plan(c.events(), kind, c.day(), days, force(strength));
        if (!tell) muted.add(kind.key() + "@" + (c.day() + 1));
    }

    boolean silent(MarketEvents.Kind kind, long start) { return muted.contains(kind.key() + "@" + start); }

    // ---------------------------------------------------------------- skryté informácie

    /** Čo hráči nevidia: skutočná hodnota firiem, udalosti a ťahy, ktoré ešte len prídu, a kto hrá nečisto. */
    public static List<PressBook.Row> secrets(Finance.Ctx c, PowerState all) {
        List<PressBook.Row> out = new ArrayList<>();
        for (MarketEvents.Event e : all.marketEvents()) out.add(new PressBook.Row(Words.key("market_event." + e.kind().key()), "d:" + e.start() + "|" + e.end(), PressBook.FLAT));
        for (Shock s : c.invest().shocks) if (s.end() >= c.day()) {
            out.add(new PressBook.Row(Words.key(s.sector() < 0 ? "power.info.whole_market" : "npc.sector." + sk.realms.economy.npc.Sector.values()[s.sector()].key()), "d:" + s.start() + "|" + s.end(), s.effectBps()));
        }
        for (MagnateBook.Planned p : all.magnates.planned) {
            MagnateBook.Magnate m = all.magnates.get(p.magnate);
            if (m != null) out.add(new PressBook.Row(m.word(), "h:" + p.move.name().toLowerCase(java.util.Locale.ROOT) + "|" + p.hour, PressBook.FLAT));
        }
        for (MagnateBook.Bid b : all.magnates.bids.values()) {
            Listing l = c.invest().listings.get(b.listing);
            if (l != null) out.add(new PressBook.Row(Words.key("power.info.tendered"), Words.whole(b.tendered * 10), PressBook.FLAT));
        }
        List<Listing> firms = new ArrayList<>(c.invest().listings.values());
        firms.sort(java.util.Comparator.comparingDouble((Listing l) -> -Math.abs(l.value / (double) Math.max(1, l.price) - 1)));
        for (Listing l : firms) out.add(new PressBook.Row(Words.listing(c, l), Words.money(Math.round(l.value / 100.0)), l.price <= 0 ? 0 : (l.value - l.price) * 10_000 / l.price));
        Map<String, Integer> suspects = new HashMap<>();
        all.finance().holding.groups.forEach((h, g) -> g.daughters.forEach((d, x) -> {
            if (x.suspicion > 0) suspects.put(d, x.suspicion);
        }));
        suspects.forEach((d, s) -> out.add(new PressBook.Row(Words.company(c, d), Words.whole(s * 100L), PressBook.FLAT)));
        return out;
    }
}
