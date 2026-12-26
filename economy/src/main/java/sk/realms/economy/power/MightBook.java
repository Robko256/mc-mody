package sk.realms.economy.power;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import sk.realms.economy.capital.CapitalRules;
import sk.realms.economy.commerce.MarketEvents;
import sk.realms.economy.commerce.ShopBook;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.invest.Shock;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.power.Power.Refusal;
import sk.realms.economy.power.Power.Result;

/**
 * Použité moci: čo operátor spustil, ako dlho to platí a čo treba vrátiť. Čísla píše cez {@link SealBook}, peniaze cez účtovnú knihu a
 * trvalé účinky (zavretý podnik, zákaz predaja) sú len kľúče v {@link sk.realms.economy.core.Tuning}, ktoré zmiznú spolu so zásahom.
 * Kto smie moc použiť, overuje server; veci zo sveta (stavba, vôľa človeka) robí {@code world/MightService}.
 */
public final class MightBook {
    public static final int KEEP = 200;
    /** Koľko dní platí natrvalo spustená udalosť trhu. */
    private static final long EVER = 1_000_000;

    /** Jeden použitý zásah; je to zároveň zápis v denníku. */
    public static final class Act {
        public long id;
        public long day;
        public String who = "";
        public Might might;
        public String target = "";
        /** Koho sa týka, ako slovo ({@link Words}); prázdne = celého mesta. */
        public String word = "";
        public long amount;
        /** Posledný deň účinku; {@link Long#MAX_VALUE} = natrvalo. */
        public long until;
        public boolean undone, over;
        /** Čo treba vrátiť: zápisy pečate, kľúče účinku, poslané peniaze a pridané domácnosti. */
        public List<Long> entries = new ArrayList<>();
        public Map<String, Long> keys = new LinkedHashMap<>();
        public Map<String, Long> paid = new LinkedHashMap<>();
        public int homes;
        public String event = "";
        public long shock;

        public boolean runs(long day) { return !undone && !over && until >= day; }

        public boolean forever() { return until == Long.MAX_VALUE; }
    }

    public List<Act> log = new ArrayList<>();
    public long nextId = 1;
    /** Zásahy, ktoré dnes skončili a svet po nich ešte musí niečo upratať. */
    public transient List<Act> ended;

    /** Účinky, ktoré dnes platia; novší zásah prebije starší. */
    Map<String, Long> live(long day) {
        Map<String, Long> out = new HashMap<>();
        for (Act a : log) if (a.runs(day)) out.putAll(a.keys);
        return out;
    }

    /** Beží moc práve teraz? */
    public boolean runs(Might m, long day) { return log.stream().anyMatch(a -> a.might == m && a.runs(day)); }

    // ---------------------------------------------------------------- spustenie

    /**
     * @param target koho sa moc týka podľa {@link Might.Aim}; {@code word} jeho meno
     * @param amount sila v jednotke moci (percentá v bázických bodoch)
     * @param time   0 raz, 1 tri dni, 2 sedem dní, 3 natrvalo
     */
    public Result run(Finance.Ctx c, PowerState all, String who, Might m, String target, String word, long amount, int time, boolean tell) {
        if (time < 0 || time >= Might.TIMES || amount < 0 || amount > Might.MAX || m.strong() && !m.is(Might.Flag.EXACT) && amount == 0) return Result.no(Refusal.AMOUNT);
        Act a = open(c, who, m, target, word, amount, time);
        long seen = all.seal.nextId;
        Refusal no = act(c, all, a, time);
        if (no != Refusal.NONE) {
            nextId--;
            return Result.no(no);
        }
        for (SealBook.Entry e : all.seal.log) if (e.id >= seen && !e.undone) a.entries.add(e.id);
        close(c, all, a, tell);
        return Result.ok(amount);
    }

    /** Zásah, ktorý vykonal svet (stavba, vôľa človeka): tu sa len zapíše a ohlási. */
    public Act record(Finance.Ctx c, PowerState all, String who, Might m, String target, String word, long amount, int time, boolean tell) {
        Act a = open(c, who, m, target, word, amount, time);
        close(c, all, a, tell);
        return a;
    }

    private Act open(Finance.Ctx c, String who, Might m, String target, String word, long amount, int time) {
        Act a = new Act();
        a.id = nextId++;
        a.day = c.day();
        a.who = who;
        a.might = m;
        a.target = target;
        a.word = word;
        a.amount = amount;
        int days = m.lasting() ? Might.days(time) : 1;
        a.until = days == 0 ? Long.MAX_VALUE : c.day() + days;
        return a;
    }

    private void close(Finance.Ctx c, PowerState all, Act a, boolean tell) {
        log.add(a);
        while (log.size() > KEEP) {
            Act old = log.stream().filter(x -> !x.runs(c.day())).findFirst().orElse(null);
            if (old == null) break;
            log.remove(old);
        }
        refresh(c, all);
        if (tell && !a.might.is(Might.Flag.QUIET)) news(c, all, a, "might_" + a.might.key(), 3);
    }

    public void refresh(Finance.Ctx c, PowerState all) {
        all.seal.live = live(c.day());
        all.seal.tune();
    }

    private static void news(Finance.Ctx c, PowerState all, Act a, String type, int strength) {
        String section = switch (a.might.group()) { case 2, 6 -> "market"; case 3, 4 -> "exchange"; default -> "city"; };
        all.press.add(c.day(), type, section, strength, "", 0, a.word.isEmpty() ? Words.key("might.whole_city") : a.word, amount(a.might, a.amount));
    }

    public static String amount(Might m, long v) {
        return switch (m.unit) {
            case NONE, WORD -> "";
            case EURO -> Words.money(v);
            case PERCENT -> Words.percent(v);
            default -> Words.text(Long.toString(v));
        };
    }

    // ---------------------------------------------------------------- účinky

    /** Presné číslo {@code number} na hodnotu {@code v}: raz sa pustí, inak drží. */
    private static boolean set(Finance.Ctx c, PowerState all, Act a, String number, long v, int time) {
        Numbers.Num n = Numbers.find(c, all, number);
        if (n == null) return false;
        int days = Might.days(time);
        return all.seal.set(c, all, a.who, number, Math.max(n.min(), Math.min(n.max(), v)), time == 0 ? SealBook.RELEASE : days == 0 ? SealBook.LOCK : SealBook.HOLD, Math.max(1, days)).ok();
    }

    /** Zmena o percentá z dnešnej hodnoty. */
    private static boolean shift(Finance.Ctx c, PowerState all, Act a, String number, long bps, int time) {
        Numbers.Num n = Numbers.find(c, all, number);
        return n != null && set(c, all, a, number, Math.round(n.value() * (10_000 + bps) / 10_000.0), time);
    }

    private static Refusal done(boolean ok) { return ok ? Refusal.NONE : Refusal.NOT_FOUND; }

    private static boolean pay(Finance.Ctx c, Act a, String account, long delta) {
        if (!c.ledger().hasAccount(account)) return false;
        long before = c.ledger().balance(account);
        PowerState.operatorMoney(c, account, delta);
        long moved = c.ledger().balance(account) - before;
        if (moved != 0) a.paid.merge(account, moved, Long::sum);
        return true;
    }

    /** Firma z cieľa {@code c|id} (register) alebo {@code f|id} (mestská). */
    public static NpcFirm firm(Finance.Ctx c, String target) {
        NpcFirm f = target.startsWith("f|") ? c.npc().firm(target.substring(2)) : null;
        return f == null || !f.active() ? null : f;
    }

    public static Company company(Finance.Ctx c, String target) {
        return target.startsWith("c|") ? c.companies().company(target.substring(2)).filter(Company::active).orElse(null) : null;
    }

    private Refusal act(Finance.Ctx c, PowerState all, Act a, int time) {
        String t = a.target, id = t.contains("|") ? t.substring(t.indexOf('|') + 1) : t;
        long v = a.amount;
        NpcFirm f = firm(c, t);
        Company co = company(c, t);
        ShopBook.Shop shop = co == null ? null : all.shops().shops.get(co.id());
        if (a.might.group() == 0 && f == null && co == null) return Refusal.NOT_FOUND;
        switch (a.might) {
            case CROWD -> a.keys.put("crowd|" + id, v);
            case SHUT -> a.keys.put("closed|" + id, 1L);
            case GIFT -> { return done(pay(c, a, f == null ? co.accountId() : f.accountId(), v)); }
            case FAME, SMEAR -> {
                long d = a.might == Might.FAME ? v : -v;
                if (shop == null && f == null) return Refusal.NOT_ALLOWED;
                String number = (f == null ? "name|" : "firmname|") + id;
                Numbers.Num n = Numbers.find(c, all, number);
                return done(n != null && set(c, all, a, number, n.value() + d, time));
            }
            case REPRICE -> {
                if (f != null) return done(shift(c, all, a, "firmprice|" + id, v - 10_000, time));
                if (shop == null || shop.lines.isEmpty()) return Refusal.NOT_ALLOWED;
                for (ShopBook.Line l : shop.lines) shift(c, all, a, "shopprice|" + id + "|" + l.item, v - 10_000, time);
            }
            case CRASH -> {
                if (f != null) c.npc().crash(c.ledger(), c.events(), c.economy().centralBank(), c.npcRules(), f, c.day());
                else {
                    if (shop != null) shop.lines.clear();
                    if (!c.companies().close(id, Ledger.playerAccountId(java.util.UUID.fromString(co.owner())), c.day(), c.time()).ok()) return Refusal.NOT_ALLOWED;
                }
            }
            case RICH -> { return done(pay(c, a, t, v)); }
            case POOR -> { return done(pay(c, a, t, -v)); }
            case REPAY, DEFAULT -> { return all.seal.fate(c, all, a.who, a.might == Might.REPAY ? SealBook.Fate.REPAY : SealBook.Fate.DEFAULT, t, 0, false).refusal(); }

            case PRICE -> { return done(set(c, all, a, "price|" + t, v, time)); }
            case STOCK_UP, SHIP -> {
                Numbers.Num n = Numbers.find(c, all, "stock|" + t);
                return done(n != null && set(c, all, a, n.id(), n.value() + (a.might == Might.SHIP ? v : Math.max(1, n.value() * v / 10_000)), time));
            }
            case STOCK_DOWN -> { return done(shift(c, all, a, "stock|" + t, -Math.min(10_000, v), time)); }
            case WANTED -> { return done(set(c, all, a, "demand|" + t, 10_000 + v, time)); }
            case UNWANTED -> { return done(set(c, all, a, "demand|" + t, 10_000 - Math.min(10_000, v), time)); }
            case BAN -> {
                if (c.marketRules().good(t) == null) return Refusal.NOT_FOUND;
                a.keys.put("ban|" + t, 1L);
            }
            case FEE -> { return done(set(c, all, a, "fee|", v, time)); }

            case RATE -> { return done(set(c, all, a, "cbrate|", v, time)); }
            case PRINT -> print(c, a, v);
            case RUN -> {
                NpcBank b = bank(c, t);
                if (b == null) return Refusal.NOT_FOUND;
                a.keys.put("run|" + t, Math.min(10_000, v));
                c.npc().startPanic(b, Math.max(1, Might.days(time)));
            }
            case SAVE -> {
                NpcBank b = bank(c, t);
                if (b == null) return Refusal.NOT_FOUND;
                pay(c, a, b.accountId(), v);
                set(c, all, a, "trust|" + t, Math.max(9_000, b.reputation() * 100L), time);
                c.npc().calm(b);
                // Záchrana ukončí aj nápor, ktorý na banku beží.
                for (Act x : log) if (x.might == Might.RUN && x.target.equals(t) && x.runs(c.day())) x.over = true;
            }
            case TRUST -> { return done(set(c, all, a, "trust|" + t, Math.min(10_000, v), time)); }
            case FORGIVE -> {
                int part = (int) Math.min(10_000, v);
                all.finance().credit.writeOff(c, Ledger.ISSUANCE, part);
                c.npc().forgive(c.ledger(), Ledger.ISSUANCE, part, c.day());
            }
            case NO_LOANS -> a.keys.put("loan.stop", 1L);
            case CHEAP_LOANS -> a.keys.put("loan.cheap", Math.min(10_000, v));

            case SOAR -> { return done(shift(c, all, a, "share|" + t, v, time)); }
            case SINK -> { return done(shift(c, all, a, "share|" + t, -Math.min(9_900, v), time)); }
            case PANIC, GOLD_RUSH -> {
                long d = a.might == Might.PANIC ? -Math.min(9_900, v) : v;
                boolean any = false;
                for (Listing l : c.invest().listings.values()) if (!l.halted) any |= shift(c, all, a, "share|" + l.id, d, time);
                if (!any) return Refusal.NOT_LISTED;
                shock(c, a, d);
            }
            case HALT -> a.keys.put("exchange.halt", 1L);
            case DIVIDEND -> {
                Listing l = c.invest().listings.get(t);
                if (l == null || l.halted) return Refusal.NOT_LISTED;
                for (Account x : List.copyOf(c.ledger().accounts())) {
                    if (x.kind() != AccountKind.PLAYER && x.kind() != AccountKind.HOUSEHOLD && x.kind() != AccountKind.COMPANY) continue;
                    long n = c.invest().shares(c.investCtx(), l, x.id());
                    if (n > 0) pay(c, a, x.id(), n * v);
                }
                l.mood = Math.min(0.5, l.mood + 0.05);
            }
            case RUMOUR -> {
                if (!shift(c, all, a, "share|" + t, v, time)) return Refusal.NOT_LISTED;
            }
            case TRUE_PRICE -> {
                Listing l = c.invest().listings.get(t);
                if (l == null || l.halted || !set(c, all, a, "share|" + t, Math.max(1, Math.round(l.value / 100.0)), time)) return Refusal.NOT_LISTED;
                l.trend = l.growth = 0;
            }

            case TREASURY -> { return done(set(c, all, a, "treasury|", v, time)); }
            case WAGES -> { return done(set(c, all, a, "basewage|", v, time)); }
            case TAX -> a.keys.put("city.tax", v);
            case SCHOOL -> { return done(set(c, all, a, "school|", v, time)); }
            case SETTLERS -> a.homes = c.npc().settle((int) Math.min(5_000, v));
            case CARTS -> a.keys.put("trade.fast", v);
            case TRADE -> a.keys.put("trade|" + t, v);

            case FEAST -> event(c, all, a, MarketEvents.Kind.CITY_FEAST);
            case HARVEST -> event(c, all, a, MarketEvents.Kind.RICH_HARVEST);
            case DROUGHT -> event(c, all, a, MarketEvents.Kind.DROUGHT);
            case VEIN -> event(c, all, a, MarketEvents.Kind.NEW_VEIN);
            case FIRE -> {
                if (shop == null) return Refusal.NOT_ALLOWED;
                for (ShopBook.Line l : shop.lines) if (l.stock > 0) set(c, all, a, "shopstock|" + id + "|" + l.item, l.stock - Math.max(1, l.stock * Math.min(10_000, v) / 10_000), 0);
                a.keys.put("closed|" + id, 1L);
            }
            case SICKNESS -> a.keys.put("city.sick", Math.min(10_000, v));
            case BOOM -> {
                a.keys.put("city.slump", -v);
                shock(c, a, v);
            }
            case CRISIS -> {
                a.keys.put("city.slump", Math.min(10_000, v));
                shock(c, a, -Math.min(9_000, v));
            }

            case BID_WIN, BID_LOSE -> { return all.seal.fate(c, all, a.who, a.might == Might.BID_WIN ? SealBook.Fate.BID_WIN : SealBook.Fate.BID_LOSE, t, 0, false).refusal(); }
            case ATTACK -> {
                MagnateBook.Move move = v <= 1 ? MagnateBook.Move.WAR : v == 2 ? MagnateBook.Move.RIVAL : MagnateBook.Move.BID;
                return all.seal.fate(c, all, a.who, SealBook.Fate.MOVE, t + "|" + move, 0, false).refusal();
            }
            case FALL -> { return all.seal.fate(c, all, a.who, SealBook.Fate.BANKRUPT, t, 0, false).refusal(); }
            case INSPECT -> {
                if (co == null || all.capital() == null) return Refusal.NOT_FOUND;
                a.amount = all.capital().audits.inspect(c, all.capital(), id);
                all.capital().traces.burst(c, rules(), all.capital(), id, co.owner(), 0);
            }
            case FRAUD -> {
                if (co == null || all.capital() == null) return Refusal.NOT_FOUND;
                all.capital().traces.burst(c, rules(), all.capital(), id, co.owner(), v);
            }
            case HEADLINE -> {
                if (t.isBlank()) return Refusal.AMOUNT;
                all.press.add(c.day(), "might_headline", "city", (int) Math.min(3, v), "", 0, Words.text(t.strip()));
            }
            case SEE_ALL -> a.keys.put("see.all", 1L);
            default -> { return Refusal.NOT_ALLOWED; }
        }
        return Refusal.NONE;
    }

    private static CapitalRules rules() { return sk.realms.economy.config.CapitalConfig.rules(); }

    private static NpcBank bank(Finance.Ctx c, String id) {
        NpcBank b = c.npc().bank(id);
        return b == null || !b.active() ? null : b;
    }

    /** Nové peniaze dostane každá domácnosť rovnako. */
    private static void print(Finance.Ctx c, Act a, long v) {
        long homes = c.npc().groups().stream().mapToLong(HouseholdGroup::households).sum();
        for (HouseholdGroup g : c.npc().groups()) if (homes > 0) pay(c, a, g.accountId(), v * g.households() / homes);
    }

    private static void shock(Finance.Ctx c, Act a, long bps) {
        a.shock = Math.max(-9_000, Math.min(20_000, bps));
        c.invest().shocks.add(new Shock(-1, c.day(), c.day() + 1, a.forever() ? c.day() + EVER : a.until, (int) a.shock, 0));
    }

    private static void event(Finance.Ctx c, PowerState all, Act a, MarketEvents.Kind kind) {
        all.events().events.removeIf(e -> e.kind() == kind);
        all.events().plan(c.events(), kind, c.day(), a.forever() ? (int) EVER : (int) (a.until - c.day()), (int) Math.min(100_000, a.amount / 100));
        // O tejto udalosti píše vlastná správa moci, alebo nikto.
        all.seal.muted.add(kind.key() + "@" + (c.day() + 1));
        a.event = kind.name();
    }

    // ---------------------------------------------------------------- denná dávka

    void onNewDay(Finance.Ctx c, PowerState all) {
        ended = new ArrayList<>();
        tax(c);
        for (Act a : List.copyOf(log)) {
            if (a.undone || a.over) continue;
            if (a.until > c.day()) {
                // Peniaze s trvaním chodia každý deň znova.
                if (Set.of(Might.GIFT, Might.RICH, Might.POOR, Might.PRINT).contains(a.might)) repeat(c, a);
                if (a.might == Might.SHIP) all.seal.set(c, all, a.who, "stock|" + a.target, c.economy().market().stockOf(a.target) + a.amount, SealBook.RELEASE, 1);
                continue;
            }
            a.over = true;
            ended.add(a);
            back(c, all, a);
            if (a.might == Might.RUMOUR) news(c, all, a, "might_rumour_end", 2);
        }
        refresh(c, all);
    }

    private void repeat(Finance.Ctx c, Act a) {
        switch (a.might) {
            case PRINT -> print(c, a, a.amount);
            case GIFT -> {
                NpcFirm f = firm(c, a.target);
                Company co = company(c, a.target);
                if (f != null || co != null) pay(c, a, f == null ? co.accountId() : f.accountId(), a.amount);
            }
            default -> pay(c, a, a.target, a.might == Might.RICH ? a.amount : -a.amount);
        }
    }

    /** Držané čísla, ktoré sa samy nevracajú, idú po skončení späť na hodnotu pred zásahom. */
    private void back(Finance.Ctx c, PowerState all, Act a) {
        if (a.might.is(Might.Flag.ONCE) || a.until - a.day <= 1 && a.might != Might.RUMOUR || a.might == Might.SHIP || a.might == Might.SAVE) return;
        for (SealBook.Entry e : all.seal.log) {
            if (!a.entries.contains(e.id) || e.undone || Numbers.returns(e.number) || newer(all, e)) continue;
            Numbers.Num n = Numbers.find(c, all, e.number);
            // Po falošnej správe padne akcia pod cenu, z ktorej vyletela.
            if (n != null) Numbers.write(c, all, e.number, Math.max(n.min(), a.might == Might.RUMOUR ? Math.round(e.before * 0.85) : e.before));
        }
    }

    private static boolean newer(PowerState all, SealBook.Entry e) { return all.seal.log.stream().anyMatch(x -> x.id > e.id && x.number.equals(e.number) && !x.undone); }

    /** Daň z tržieb: z včerajška každého podniku ide diel do pokladnice mesta. */
    private static void tax(Finance.Ctx c) {
        int bps = Math.min(10_000, sk.realms.economy.core.Tuning.get("city.tax", 0));
        if (bps <= 0) return;
        for (NpcFirm f : c.npc().activeFirms()) collect(c, f.accountId(), f.soldToday() * f.priceCenti() / 100 / 100 * bps / 10_000);
        for (Company co : c.companies().all()) {
            if (!co.active() || c.npc().firms().stream().anyMatch(f -> f.companyId().equals(co.id()))) continue;
            var now = c.companies().currentPeriod(co.id(), c.day());
            if (now != null) collect(c, co.accountId(), now.revenue() / Math.max(1, now.toDay() - now.fromDay()) * bps / 10_000);
        }
    }

    private static void collect(Finance.Ctx c, String account, long due) {
        long part = Math.min(due, Math.max(0, c.ledger().balance(account)));
        if (part > 0) c.pay(TxType.FINE, account, c.cityTreasury(), part, "tax");
    }

    // ---------------------------------------------------------------- vrátenie

    public Act find(long id) { return log.stream().filter(a -> a.id == id).findFirst().orElse(null); }

    /** Vráti zásah: účinok skončí hneď, čísla a peniaze idú späť (peniaze najviac toľko, koľko ešte na účte je). */
    public Result undo(Finance.Ctx c, PowerState all, String who, long id) {
        Act a = find(id);
        if (a == null) return Result.no(Refusal.NOT_FOUND);
        if (a.undone) return Result.no(Refusal.ALREADY);
        if (a.might.is(Might.Flag.FINAL)) return Result.no(Refusal.NOT_ALLOWED);
        a.undone = true;
        List<Long> entries = new ArrayList<>(a.entries);
        java.util.Collections.reverse(entries);
        for (long e : entries) {
            // Číslo, ktoré medzitým drží novší zásah, ostáva jemu.
            SealBook.Entry x = all.seal.log.stream().filter(y -> y.id == e).findFirst().orElse(null);
            if (x != null && !x.undone && newer(all, x)) x.undone = true;
            else all.seal.undo(c, all, who, e);
        }
        a.paid.forEach((account, sum) -> PowerState.operatorMoney(c, account, -sum));
        if (a.homes != 0) c.npc().settle(-a.homes);
        if (!a.event.isEmpty()) all.events().events.removeIf(e -> e.kind().name().equals(a.event) && e.start() == a.day + 1);
        if (a.shock != 0) c.invest().shocks.removeIf(s -> s.sector() < 0 && s.start() == a.day + 1 && s.effectBps() == a.shock);
        if (a.might == Might.RUN) {
            NpcBank b = bank(c, a.target);
            if (b != null) c.npc().calm(b);
        }
        refresh(c, all);
        return Result.ok(0);
    }
}
