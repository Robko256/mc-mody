package sk.realms.economy.capital;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sk.realms.economy.capital.Capital.Refusal;
import sk.realms.economy.capital.Capital.Result;
import sk.realms.economy.capital.FundBook.BigFund;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.CreditBook;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.invest.Fund;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.power.MagnateBook;
import sk.realms.economy.power.Words;

/** Dlhopisy firiem a mesta (docs/economy/35): pôžička priamo od ľudí. Úrok chodí raz za 7 dní, na konci sa vráti celá suma. */
public final class BondBook {
    public static final int[] DAYS = {28, 56, 112}, RATES = {400, 600, 800};
    public static final int PERIOD = 7, OFFER_DAYS = 7, GRACE = 3;
    public static final long MIN = 3_000, STEP = 100;
    public static final int RUNNING = 0, PAID = 1, DEFAULT = 2;
    /** Úrok za 28 dní, pri ktorom investori firme s danou známkou požičajú; posledný je bez známky. */
    /** Za koľko dní je {@code rateBps}; vypláca sa z neho pomerná časť každých {@link #PERIOD} dní. */
    public static final int RATE_DAYS = 28;
    static final int[] FAIR = {300, 450, 650, 1_000, 1_800, 800};

    public static final class Bond {
        public long id;
        /** Účet toho, kto si požičal, a jeho meno ako slovo. */
        public String issuer = "";
        public String word = "";
        public int grade = -1;
        public long asked;
        public long raised;
        public int rateBps;
        public int days;
        public long issued;
        public long due;
        public long nextInterest;
        /** Investor → koľko požičal a ešte nedostal späť. */
        public Map<String, Long> holders = new LinkedHashMap<>();
        public int status = RUNNING;
        public long lateSince = -1;
        /** Emisia cez investičnú spoločnosť: kto ju zariadil (prázdne = Mestská investičná), za akú províziu a koľko firma ešte neinvestovala. */
        public boolean arranged;
        public String arranger = "";
        public int feeBps;
        public long toSpend;

        public long left() { return holders.values().stream().mapToLong(Long::longValue).sum(); }
        public long interest() { return left() * rateBps * PERIOD / RATE_DAYS / 10_000; }
        /** Čo je ešte voľné pre ďalších investorov. */
        public long free(long day) { return status == RUNNING && lateSince < 0 && day < issued + OFFER_DAYS ? asked - raised : 0; }
    }

    /** Kto a koľko by požičal; tie isté čísla platia pri vydaní. */
    public record Survey(long households, long funds, String magnate, long magnateMoney, Map<String, Long> parts) {
        public long total() { return households + funds + magnateMoney; }
    }

    public long nextId = 1;
    public List<Bond> bonds = new ArrayList<>();

    public Bond get(long id) { return Capital.find(bonds, b -> b.id == id); }

    /** Koľko firma na dlhopisoch dlhuje. */
    public long debt(String account) { return bonds.stream().filter(b -> b.status != PAID && b.issuer.equals(account)).mapToLong(Bond::left).sum(); }

    /** Dlhopisy vydáva firma s vlastným imaním; živnostník nie. */
    public static boolean may(Company co) { return co.active() && co.form() != LegalForm.SOLE_TRADER; }

    /** Koľko firma unesie: peniaze na účte a štyri týždne tržieb. */
    static long cover(Ctx c, String account) {
        long money = Capital.balance(c, account);
        if (!account.startsWith(Company.ACCOUNT_PREFIX)) return Math.max(money, 180_000);
        String id = account.substring(Company.ACCOUNT_PREFIX.length());
        long revenue = c.companies().lastReport(id).map(r -> r.revenue()).orElse(0L);
        for (NpcFirm f : c.npc().firms()) if (f.accountId().equals(account)) revenue = f.lastWeekRevenue();
        return money + revenue * 4;
    }

    /** Chuť investorov: 0 nikto, 1 bežný záujem; rastie s úrokom nad obvyklý a klesá pri príliš veľkom dlhu. */
    double appetite(Ctx c, String issuer, int grade, long amount, int rateBps, int days) {
        double fair = FAIR[grade < 0 ? 5 : grade] + (days > 56 ? 100 : days < 56 ? -50 : 0);
        double rate = Capital.clamp(0.6 + (rateBps - fair) / 400, 0, 1.4);
        double size = Capital.clamp(cover(c, issuer) / (double) Math.max(1, amount + debt(issuer)), 0.1, 1);
        return rate * size;
    }

    public Survey survey(Ctx c, CapitalRules r, CapitalState s, String issuer, int grade, long amount, int rateBps, int days) {
        Map<String, Long> parts = new LinkedHashMap<>();
        double want = appetite(c, issuer, grade, amount, rateBps, days) * r.npcBps() / 10_000;
        long homes = 0, funds = 0, magnateMoney = 0;
        String magnate = "";
        for (var g : c.npc().groups()) {
            long x = down(Capital.balance(c, g.accountId()) * 0.05 * want);
            if (x <= 0) continue;
            parts.put(g.accountId(), x);
            homes += x;
        }
        for (Fund f : c.invest().funds.values()) {
            long x = down(Math.min(EmissionDesk.room(c, r, f), Capital.balance(c, f.accountId()) * 0.10 * want));
            if (x > 0) parts.put(f.accountId(), x);
            funds += x;
        }
        for (BigFund f : s.funds.funds) {
            if (f.closed || f.creditPct <= 0 || c.day() + days > f.ends) continue;
            long x = down(FundBook.cash(c, f) * f.creditPct / 100.0 * Math.min(1, want));
            if (x > 0) parts.put(f.account(), x);
            funds += x;
        }
        MagnateBook.Magnate best = null;
        if (s.magnates() != null) for (MagnateBook.Magnate m : s.magnates().active()) if (best == null || Capital.balance(c, m.account()) > Capital.balance(c, best.account())) best = m;
        if (best != null) {
            magnateMoney = down(Capital.balance(c, best.account()) * 0.15 * want);
            magnate = best.word();
            if (magnateMoney > 0) parts.put(best.account(), magnateMoney);
        }
        long total = homes + funds + magnateMoney;
        if (total <= amount) return new Survey(homes, funds, magnate, magnateMoney, parts);
        // Záujem je väčší než požičaná suma: každý dostane pomernú časť, zvyšok domácnosti.
        long h = 0, f = 0, m = 0;
        for (Map.Entry<String, Long> e : parts.entrySet()) {
            long x = down((double) e.getValue() * amount / total);
            e.setValue(x);
            if (e.getKey().startsWith("household:")) h += x;
            else if (e.getKey().startsWith("magnate:")) m += x;
            else f += x;
        }
        for (Map.Entry<String, Long> e : parts.entrySet()) {
            long rest = amount - h - f - m, room = Math.min(rest, Capital.balance(c, e.getKey()) - e.getValue());
            if (rest <= 0) break;
            if (!e.getKey().startsWith("household:") || room <= 0) continue;
            e.setValue(e.getValue() + room);
            h += room;
        }
        return new Survey(h, f, magnate, m, parts);
    }

    private static long down(double v) { return (long) (v / STEP) * STEP; }

    public Result issue(Ctx c, CapitalRules r, CapitalState s, String owner, String companyId, long amount, int rateBps, int days) {
        Company co = c.companies().company(companyId).orElse(null);
        if (co == null || !co.ownedBy(OwnerKind.PLAYER, owner)) return Result.no(Refusal.NOT_OWNER);
        if (!may(co)) return Result.no(Refusal.WRONG_COMPANY);
        if (amount < sk.realms.economy.core.PriceLevel.live(MIN) || java.util.Arrays.stream(DAYS).noneMatch(d -> d == days) || java.util.Arrays.stream(RATES).noneMatch(x -> x == rateBps)) return Result.no(Refusal.AMOUNT);
        if (bonds.stream().anyMatch(b -> b.issuer.equals(co.accountId()) && (b.status == DEFAULT || b.lateSince >= 0))) return Result.no(Refusal.LOCKED);
        if (bonds.stream().filter(b -> b.issuer.equals(co.accountId()) && b.status == RUNNING).count() >= 3) return Result.no(Refusal.TOO_MANY);
        return issue(c, r, s, co.accountId(), Words.text(co.name()), s.audits.grade(co.accountId(), c.day()), amount, rateBps, days, false);
    }

    /** Štátny dlhopis: štát nemá známku, investori hľadia na jeho pokladnicu, dlh a úrok. */
    public Result issueState(Ctx c, CapitalRules r, CapitalState s, String account, String word, long amount, int rateBps, int days) {
        if (amount < sk.realms.economy.core.PriceLevel.live(MIN) || java.util.Arrays.stream(DAYS).noneMatch(d -> d == days) || java.util.Arrays.stream(RATES).noneMatch(x -> x == rateBps)) return Result.no(Refusal.AMOUNT);
        if (bonds.stream().anyMatch(b -> b.issuer.equals(account) && (b.status == DEFAULT || b.lateSince >= 0))) return Result.no(Refusal.LOCKED);
        if (bonds.stream().filter(b -> b.issuer.equals(account) && b.status == RUNNING).count() >= 3) return Result.no(Refusal.TOO_MANY);
        return issue(c, r, s, account, Words.text(word), -1, amount, rateBps, days, false);
    }

    private Result issue(Ctx c, CapitalRules r, CapitalState s, String issuer, String word, int grade, long amount, int rateBps, int days, boolean keep) {
        Survey x = survey(c, r, s, issuer, grade, amount, rateBps, days);
        if (x.total() < Math.min(sk.realms.economy.core.PriceLevel.live(MIN), amount) && !keep) return Result.no(Refusal.NO_INTEREST);
        Bond b = new Bond();
        b.id = nextId++;
        b.issuer = issuer;
        b.word = word;
        b.grade = grade;
        b.asked = amount;
        b.rateBps = rateBps;
        b.days = days;
        b.issued = c.day();
        b.due = c.day() + days;
        b.nextInterest = c.day() + PERIOD;
        for (Map.Entry<String, Long> e : x.parts.entrySet()) lend(c, s, b, e.getKey(), e.getValue());
        bonds.add(b);
        Capital.news(c, "bond_issued", "exchange", 2, 0, word, Words.money(b.raised), Words.percent(rateBps));
        return Result.ok(b.raised);
    }

    boolean lend(Ctx c, CapitalState s, Bond b, String account, long amount) {
        if (amount <= 0 || !c.pay(TxType.BOND_ISSUE, account, b.issuer, amount, "bond " + b.id)) return false;
        b.holders.merge(account, amount, Long::sum);
        b.raised += amount;
        Fund f = fund(c, account);
        if (f != null) f.lent += amount;
        s.desk.commission(c, b, amount);
        return true;
    }

    /** Hráč si kúpi z voľnej časti. */
    public Result buy(Ctx c, CapitalState s, String account, long id, long amount) {
        Bond b = get(id);
        if (b == null) return Result.no(Refusal.NOT_FOUND);
        if (amount < STEP) return Result.no(Refusal.AMOUNT);
        if (amount > b.free(c.day())) return Result.no(Refusal.LIMIT);
        return lend(c, s, b, account, amount) ? Result.ok(amount) : Result.no(Refusal.FUNDS);
    }

    // ---------------------------------------------------------------- denná dávka

    void onNewDay(Ctx c, CapitalRules r, CapitalState s) {
        s.desk.renew(c, r, s, bonds.stream().filter(b -> b.arranged && b.status == RUNNING && c.day() >= b.due).toList());
        for (Bond b : bonds) {
            if (b.status == PAID) continue;
            if (b.status == DEFAULT) {
                recover(c, b);
                continue;
            }
            boolean end = c.day() >= b.due;
            if (!end && c.day() < b.nextInterest && b.lateSince < 0) continue;
            long interest = c.day() >= b.nextInterest ? b.interest() : 0, need = interest + (end ? b.left() : 0);
            if (Capital.balance(c, b.issuer) < need) {
                if (b.lateSince < 0) b.lateSince = c.day();
                else if (c.day() - b.lateSince >= GRACE) fail(c, s, b);
                continue;
            }
            b.lateSince = -1;
            if (interest > 0) payInterest(c, b, interest);
            if (!end) continue;
            pay(c, b, b.left(), TxType.BOND_REPAY);
            b.status = PAID;
            s.desk.finished(b, true);
        }
        bonds.removeIf(b -> b.status == PAID && b.due + 28 < c.day());
        s.desk.onNewDay(c, r, s);
    }

    void payInterest(Ctx c, Bond b, long interest) {
        pay(c, b, interest, TxType.INTEREST);
        NpcFirm f = b.arranged ? EmissionDesk.firm(c, b.issuer) : null;
        if (f != null) f.charge(interest);
        b.nextInterest += PERIOD;
    }

    /** Bežný fond podľa účtu; {@code null} = domácnosť, hráč, magnát alebo veľký fond. */
    static Fund fund(Ctx c, String account) {
        return account.startsWith("fund:") ? c.invest().funds.get(account.substring(5)) : null;
    }

    private static void pay(Ctx c, Bond b, long amount, TxType type) {
        long left = Math.min(amount, Capital.balance(c, b.issuer)), of = b.left();
        for (Map.Entry<String, Long> e : b.holders.entrySet()) {
            long mine = e.getValue(), part = of <= 0 ? 0 : (long) ((double) left * mine / of);
            left -= part;
            of -= mine;
            if (part <= 0 || !c.pay(type, b.issuer, e.getKey(), part, "bond " + b.id)) continue;
            if (type == TxType.BOND_REPAY) e.setValue(mine - part);
            received(c, b, e.getKey(), part, type == TxType.BOND_REPAY);
        }
        b.holders.values().removeIf(v -> v <= 0);
    }

    /** Fondu prišli peniaze: istina zníži požičané, úrok a to, čo sa vymohlo z odpísaného dlhopisu, je výnos podielnikov. */
    private static void received(Ctx c, Bond b, String account, long amount, boolean principal) {
        Fund f = fund(c, account);
        if (f == null) return;
        if (principal && b.status != DEFAULT) f.lent -= amount;
        else c.invest().accrue(f, amount);
    }

    /** Dlhopis sa neplatí: fondy odpíšu, čo im ešte chýba, a podielnici o to prídu hneď. */
    private static void writeOff(Ctx c, Bond b) {
        for (Map.Entry<String, Long> e : b.holders.entrySet()) {
            Fund f = fund(c, e.getKey());
            if (f == null) continue;
            f.lent -= e.getValue();
            c.invest().accrue(f, -e.getValue());
        }
    }

    // ---------------------------------------------------------------- NPC ekonomika

    /** Čo o dlhopisoch potrebuje vedieť NPC ekonomika. */
    sk.realms.economy.npc.BondPort port(java.util.function.Supplier<Ctx> ctx, CapitalState s) {
        return new sk.realms.economy.npc.BondPort() {
            @Override public Map<String, Long> debts() { return sum(b -> b.status == RUNNING ? b.left() : 0); }
            @Override public Map<String, Long> unspent() { return sum(b -> b.status == RUNNING ? b.toSpend : 0); }
            @Override public Map<String, Long> close(String account, long money) { return closing(ctx.get(), s, account, money); }
        };
    }

    private Map<String, Long> sum(java.util.function.ToLongFunction<Bond> value) {
        Map<String, Long> out = new java.util.HashMap<>();
        for (Bond b : bonds) {
            long v = value.applyAsLong(b);
            if (v > 0) out.merge(b.issuer, v, Long::sum);
        }
        return out;
    }

    private Map<String, Long> closing(Ctx c, CapitalState s, String account, long money) {
        Map<String, Long> out = new LinkedHashMap<>();
        long of = debt(account), left = Math.min(money, of);
        for (Bond b : bonds) {
            if (b.status == PAID || !b.issuer.equals(account)) continue;
            for (Map.Entry<String, Long> e : b.holders.entrySet()) {
                long mine = e.getValue(), part = of <= 0 ? 0 : (long) ((double) left * mine / of);
                left -= part;
                of -= mine;
                if (part <= 0) continue;
                out.merge(e.getKey(), part, Long::sum);
                e.setValue(mine - part);
                received(c, b, e.getKey(), part, true);
            }
            if (b.status == RUNNING) {
                writeOff(c, b);
                b.status = DEFAULT;
                s.desk.finished(b, false);
                Capital.news(c, "bond_default", "exchange", 3, -1, b.word, Words.money(b.left()));
            }
            b.due = Math.min(b.due, c.day());
        }
        return out;
    }

    /** Po troch dňoch bez peňazí: investori berú všetko, čo na účte je, a známka spadne. */
    private void fail(Ctx c, CapitalState s, Bond b) {
        writeOff(c, b);
        b.status = DEFAULT;
        s.desk.finished(b, false);
        s.audits.fall(c, b.issuer, b.word);
        if (b.issuer.startsWith(Company.ACCOUNT_PREFIX)) {
            CreditBook.Entry e = s.finance().credit.entries.computeIfAbsent(b.issuer, k -> new CreditBook.Entry());
            e.grade = CreditBook.WORST;
            e.defaults++;
            e.cleanSince = c.day();
        }
        pay(c, b, Math.min(b.left(), Capital.balance(c, b.issuer)), TxType.BOND_REPAY);
        Capital.news(c, "bond_default", "exchange", 3, -1, b.word, Words.money(b.left()));
        settle(c, b);
    }

    private void recover(Ctx c, Bond b) {
        pay(c, b, Math.min(b.left(), Capital.balance(c, b.issuer) / 2), TxType.BOND_REPAY);
        settle(c, b);
    }

    private static void settle(Ctx c, Bond b) {
        // Drobné, ktoré sa nedajú rozdeliť, a dlh zaniknutej firmy sa už nevymáhajú.
        if (b.left() < 10 || c.day() - b.due > 84) {
            b.status = PAID;
            b.due = c.day();
            b.holders.clear();
        }
    }
}
