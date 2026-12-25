package sk.realms.economy.capital;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import sk.realms.economy.capital.Capital.Refusal;
import sk.realms.economy.capital.Capital.Result;
import sk.realms.economy.capital.FundBook.BigFund;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.CreditBook;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.npc.HouseholdClass;

/**
 * Nebankovka (docs/economy/35): krátke pôžičky tým, ktorých banka odmietla, len z vlastných peňazí firmy. Hráč vidí zárobok, dlhy a
 * zástavu žiadateľa; či zaplatí, sa ukáže až pri splátkach.
 */
public final class LenderBook {
    public static final int DAYS = 14, WAIT = 7;
    public static final int[] RATES = {1_000, 2_000, 3_000};
    /** Technický strop úroku (1 000 %). Bežné sú {@link #RATES}; pri vyššom úroku dlžníci častejšie nesplatia ({@link #chance}). */
    public static final int RATE_HARD = 100_000;
    public static final int PEOPLE = 14;

    /** Koho hra ponúka: bežná suma, zárobok za deň a zástava (0 bez zástavy, inak druh veci). */
    private static final int[][] PERSON = {{2_400, 240, 1}, {4_500, 330, 2}, {1_800, 285, 0}, {3_600, 390, 3}, {1_200, 180, 0}, {6_000, 480, 4}, {2_700, 255, 5},
            {2_100, 225, 6}, {5_400, 420, 7}, {1_500, 210, 0}, {3_000, 270, 8}, {7_200, 510, 9}, {1_950, 240, 10}, {3_900, 360, 0}};

    public static final class Applicant {
        public long id;
        public int person;
        /** Hráč: jeho UUID a meno; zástava je tovar zo skladu trhoviska. */
        public String player = "";
        public String name = "";
        public long amount;
        public int grade = 4;
        public long earns;
        public long owes;
        public int pledge;
        public long pledgeValue;
        public String good = "";
        public long units;
        /** Žiadosť hráča patrí jednej firme, ostatní žiadatelia chodia do všetkých. */
        public String company = "";
        public long until;
        double nature;
    }

    public static final int ACTIVE = 0, LATE = 1, SEALED = 2, PAID = 3, LOST = 4;

    public static final class Quick {
        public long id;
        public String lender = "";
        public Applicant who = new Applicant();
        public long amount;
        public int rateBps;
        public long day;
        public long due;
        public long left;
        public long got;
        public int status = ACTIVE;
        public long until;
        public long doneDay = -1;
        double chance;
        boolean half;
    }

    public long nextId = 1;
    public List<Applicant> applicants = new ArrayList<>();
    public List<Quick> loans = new ArrayList<>();
    /** Úrok, ktorý si firma pýta (za 14 dní). */
    public Map<String, Integer> rates = new LinkedHashMap<>();

    public int rate(String company) { return rates.getOrDefault(company, RATES[1]); }

    public Quick loan(long id) { return Capital.find(loans, l -> l.id == id); }

    public long lent(String account) { return loans.stream().filter(l -> l.lender.equals(account) && l.status < PAID).mapToLong(l -> Math.min(l.left, l.amount)).sum(); }

    public List<Applicant> offers(String company) { return applicants.stream().filter(a -> a.company.isEmpty() || a.company.equals(company)).toList(); }

    public List<Quick> of(String account) { return loans.stream().filter(l -> l.lender.equals(account)).toList(); }

    static String household(Ctx c, int person) {
        List<sk.realms.economy.npc.HouseholdGroup> poor = c.npc().groupsOf(HouseholdClass.POOR);
        return poor.get(person % poor.size()).accountId();
    }

    private static String borrower(Ctx c, Applicant a) { return a.player.isEmpty() ? household(c, a.person) : "player:" + a.player; }

    // ---------------------------------------------------------------- žiadosti

    Applicant create(Random rnd, long day) {
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < PEOPLE; i++) {
            int p = i;
            if (applicants.stream().noneMatch(a -> a.player.isEmpty() && a.person == p) && loans.stream().noneMatch(l -> l.status < PAID && l.who.player.isEmpty() && l.who.person == p)) free.add(i);
        }
        if (free.isEmpty()) return null;
        Applicant a = new Applicant();
        a.id = nextId++;
        a.person = free.get(rnd.nextInt(free.size()));
        int[] p = PERSON[a.person];
        a.amount = Capital.round(sk.realms.economy.core.PriceLevel.live(p[0]) * (0.75 + rnd.nextDouble() * 0.6), 50);
        a.earns = Capital.round(sk.realms.economy.core.PriceLevel.live(p[1]) * (0.85 + rnd.nextDouble() * 0.3), 5);
        a.owes = rnd.nextInt(4) == 0 ? 0 : Capital.round(sk.realms.economy.core.PriceLevel.live(p[0]) * (0.2 + rnd.nextDouble() * 1.5), 50);
        a.pledge = p[2];
        a.pledgeValue = a.pledge == 0 ? 0 : Capital.round(a.amount * (0.7 + rnd.nextDouble() * 0.8), 50);
        a.grade = a.owes > a.earns * 8 ? 4 : 3;
        a.nature = 0.75 + rnd.nextDouble() * 0.5;
        a.until = day + 3 + rnd.nextInt(5);
        applicants.add(a);
        return a;
    }

    /** Hráč, ktorému banka nepožičia, si príde pre peniaze do cudzej nebankovky a založí tovar zo skladu. */
    public Result apply(Ctx c, String player, String name, String company, long amount, String good, long units) {
        Company co = c.companies().company(company).orElse(null);
        if (co == null || !co.active() || co.type() != CompanyType.MONEYLENDER || co.ownerKind() != OwnerKind.PLAYER) return Result.no(Refusal.NOT_FOUND);
        if (co.owner().equals(player)) return Result.no(Refusal.WRONG_COMPANY);
        if (amount < sk.realms.economy.core.PriceLevel.live(150) || amount > sk.realms.economy.core.PriceLevel.live(150_000)) return Result.no(Refusal.AMOUNT);
        if (units > 0 && c.economy().market().warehouseOf(player, good) < units) return Result.no(Refusal.NO_GOODS);
        if (applicants.stream().anyMatch(a -> a.player.equals(player)) || loans.stream().anyMatch(l -> l.status < PAID && l.who.player.equals(player))) return Result.no(Refusal.ALREADY);
        Applicant a = new Applicant();
        a.id = nextId++;
        a.player = player;
        a.name = name;
        a.company = company;
        a.amount = amount;
        a.grade = CreditBook.START_GRADE;
        a.good = units > 0 ? good : "";
        a.units = units;
        a.pledgeValue = units > 0 ? c.economy().market().bid(good, c.marketRules()) * units / 100 : 0;
        a.until = c.day() + 7;
        applicants.add(a);
        return Result.ok(amount);
    }

    /** Pravdepodobnosť, že dlžník zaplatí: čo mu za 14 dní ostane oproti tomu, čo má vrátiť. */
    static double chance(Applicant a, int rateBps) {
        double able = a.earns * DAYS * 0.8 * a.nature - a.owes * 0.35, need = a.amount * (1 + rateBps / 10_000.0);
        return Capital.clamp(able / need * 0.75, 0.05, 0.97);
    }

    public Result lend(Ctx c, CapitalState s, String owner, String company, long id) {
        Company co = Capital.company(c, company, owner, CompanyType.MONEYLENDER);
        if (co == null) return Result.no(Refusal.NOT_OWNER);
        if (!c.companies().hasLicense(company, CompanyType.MONEYLENDER.requiredLicense())) return Result.no(Refusal.WRONG_COMPANY);
        Applicant a = Capital.find(offers(company), x -> x.id == id);
        return a == null ? Result.no(Refusal.NOT_FOUND) : lend(c, co.accountId(), a, rate(company));
    }

    private Result lend(Ctx c, String lender, Applicant a, int rateBps) {
        if (Capital.balance(c, lender) < a.amount) return Result.no(Refusal.COMPANY_FUNDS);
        if (!a.player.isEmpty() && a.units > 0) {
            if (c.economy().market().warehouseOf(a.player, a.good) < a.units) return Result.no(Refusal.NO_GOODS);
        }
        if (!c.pay(TxType.LOAN, lender, borrower(c, a), a.amount, "quick " + a.id)) return Result.no(Refusal.COMPANY_FUNDS);
        if (!a.player.isEmpty() && a.units > 0) c.economy().market().takeFromWarehouse(a.player, a.good, a.units);
        Quick l = new Quick();
        l.id = nextId++;
        l.lender = lender;
        l.who = a;
        l.amount = a.amount;
        l.rateBps = rateBps;
        l.day = c.day();
        l.due = c.day() + DAYS;
        l.left = a.amount + a.amount * rateBps / 10_000;
        l.chance = a.player.isEmpty() ? chance(a, rateBps) : 1;
        loans.add(l);
        applicants.remove(a);
        return Result.ok(l.left - l.amount);
    }

    public Result setRate(Ctx c, String owner, String company, int rateBps) {
        if (Capital.company(c, company, owner, CompanyType.MONEYLENDER) == null) return Result.no(Refusal.NOT_OWNER);
        if (rateBps < 0 || rateBps > RATE_HARD) return Result.no(Refusal.AMOUNT);
        rates.put(company, rateBps);
        return Result.ok(rateBps);
    }

    // ---------------------------------------------------------------- splácanie

    /** Najprv úrok (výnos), potom istina. */
    private static long repay(Ctx c, Quick l, long amount) {
        String from = borrower(c, l.who);
        long pay = Math.min(Math.min(amount, l.left), Capital.balance(c, from));
        if (pay <= 0) return 0;
        long interest = Math.min(pay, Math.max(0, l.amount * l.rateBps / 10_000 - l.got));
        if (interest > 0) c.pay(TxType.INTEREST, from, l.lender, interest, "quick " + l.id);
        if (pay > interest) c.pay(TxType.LOAN_REPAYMENT, from, l.lender, pay - interest, "quick " + l.id);
        l.got += pay;
        l.left -= pay;
        if (l.left == 0) done(c, l, PAID);
        return pay;
    }

    static void done(Ctx c, Quick l, int status) {
        l.status = status;
        l.doneDay = c.day();
        Applicant a = l.who;
        if (status == PAID && !a.player.isEmpty() && a.units > 0) {
            c.economy().market().addToWarehouse(a.player, a.good, a.units);
            a.units = 0;
        }
    }

    /** Hráč zaplatí svoj dlh skôr alebo po zapečatení. */
    public Result pay(Ctx c, String player, long id) {
        Quick l = loan(id);
        if (l == null || l.status >= PAID || !l.who.player.equals(player)) return Result.no(Refusal.NOT_FOUND);
        long left = l.left;
        if (Capital.balance(c, "player:" + player) < left) return Result.no(Refusal.FUNDS);
        repay(c, l, left);
        return Result.ok(left);
    }

    /** Po splatnosti: počkať ešte 7 dní, alebo dať vec exekútorovi. */
    public Result handle(Ctx c, CapitalRules r, CapitalState s, String owner, long id, boolean bailiff) {
        Quick l = loan(id);
        if (l == null || l.status != LATE || !l.lender.startsWith(Company.ACCOUNT_PREFIX)
                || Capital.company(c, l.lender.substring(Company.ACCOUNT_PREFIX.length()), owner, CompanyType.MONEYLENDER) == null) return Result.no(Refusal.NOT_FOUND);
        if (!bailiff) {
            if (l.until > c.day()) return Result.no(Refusal.ALREADY);
            l.until = c.day() + WAIT;
            return Result.ok(WAIT);
        }
        if (l.who.pledgeValue <= 0) {
            done(c, l, LOST); // bez zástavy niet čo zapečatiť
            return Result.no(Refusal.NO_GOODS);
        }
        s.bailiffs.open(c, r, "loan:" + l.id, l.lender, l.who, l.left);
        l.status = SEALED;
        return Result.ok(r.sealDays());
    }

    void onNewDay(Ctx c, CapitalRules r, CapitalState s) {
        applicants.removeIf(a -> c.day() >= a.until || !a.company.isEmpty() && !Capital.active(c, a.company));
        long lenders = c.companies().all().stream().filter(x -> x.active() && x.type() == CompanyType.MONEYLENDER && x.ownerKind() == OwnerKind.PLAYER).count();
        long credit = s.funds.funds.stream().filter(f -> !f.closed && f.creditPct > 0).count();
        if (lenders + credit > 0) {
            long now = applicants.stream().filter(a -> a.player.isEmpty()).count();
            for (long i = now; i < 6; i++) if (i < 2 || c.random().nextInt(3) == 0) create(c.random(), c.day());
        }
        for (BigFund f : s.funds.funds) if (!f.closed && f.creditPct > 0 && c.day() + DAYS + 10 < f.ends) credit(c, s, f);
        for (Quick l : loans) {
            if (l.status == ACTIVE && l.who.player.isEmpty()) {
                if (!l.half && c.day() >= l.day + DAYS / 2) {
                    l.half = true;
                    // Prvú splátku väčšinou zaplatí aj ten, kto druhú už nezvládne.
                    if (c.random().nextDouble() < Math.min(0.95, l.chance + 0.25)) repay(c, l, l.left / 2);
                }
                if (l.status == ACTIVE && c.day() >= l.due) {
                    if (c.random().nextDouble() < l.chance) repay(c, l, l.left);
                    if (l.status == ACTIVE) l.status = LATE;
                }
            } else if (l.status == ACTIVE && c.day() >= l.due) {
                repay(c, l, l.left);
                if (l.status == ACTIVE) l.status = LATE;
            } else if (l.status == LATE) {
                boolean fund = !l.lender.startsWith(Company.ACCOUNT_PREFIX);
                if (l.until >= c.day() && l.until > 0) {
                    if (!l.who.player.isEmpty()) repay(c, l, l.left);
                    else if (c.random().nextInt(100) < 6) repay(c, l, l.left);
                } else if (fund || c.day() > l.due + 14) {
                    // Fond aj zabudnutú vec rieši exekútor sám.
                    if (l.who.pledgeValue <= 0) done(c, l, LOST);
                    else {
                        s.bailiffs.open(c, r, "loan:" + l.id, l.lender, l.who, l.left);
                        l.status = SEALED;
                    }
                }
            }
        }
        loans.removeIf(l -> l.status >= PAID && l.doneDay + 28 < c.day());
    }

    /** Časť private equity požičiava sama: správca vyberá len žiadateľov so zástavou a známkou D. */
    private void credit(Ctx c, CapitalState s, BigFund f) {
        long room = s.funds.book(c, s, f) * f.creditPct / 100 - lent(f.account());
        for (Applicant a : List.copyOf(applicants)) {
            if (!a.player.isEmpty() || a.grade > 3 || a.pledge == 0 || a.amount > room || a.amount > FundBook.cash(c, f)) continue;
            if (!lend(c, f.account(), a, RATES[1]).ok()) continue;
            room -= a.amount;
            return;
        }
    }

    /** Koniec fondu: neuzavreté pôžičky odkúpi mesto za 80 % istiny. */
    void sellOff(Ctx c, String account) {
        for (Quick l : loans) {
            if (!l.lender.equals(account) || l.status >= PAID) continue;
            long price = Math.min(l.left, l.amount) * 80 / 100;
            if (price > 0 && c.pay(TxType.LOAN_REPAYMENT, c.cityTreasury(), account, Math.min(price, Capital.balance(c, c.cityTreasury())), "quick " + l.id)) l.got += price;
            l.lender = c.cityTreasury();
        }
    }

    /** Cena tovaru v zástave hráča (stotiny eura za kus). */
    static long price(Ctx c, String good) {
        MarketGood g = c.marketRules().good(good);
        return g == null ? 0 : c.economy().market().bid(good, c.marketRules());
    }
}
