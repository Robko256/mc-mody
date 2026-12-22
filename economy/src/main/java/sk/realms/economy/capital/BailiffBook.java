package sk.realms.economy.capital;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sk.realms.economy.capital.Capital.Refusal;
import sk.realms.economy.capital.Capital.Result;
import sk.realms.economy.capital.LenderBook.Applicant;
import sk.realms.economy.capital.LenderBook.Quick;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.CreditBook;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.finance.Loan;
import sk.realms.economy.npc.NpcBank;

/**
 * Exekútor (docs/economy/35): zapečatí len to, čo dlžník sám založil, dá mu 3 dni a potom zástavu predá. Hráčovi nikdy nesiahne na
 * inventár ani na blok. Veci, ktoré si nezoberie žiadna firma hráča, rieši mestský exekútor.
 */
public final class BailiffBook {
    public static final int ORDERED = 0, SEALED = 1, AUCTION = 2, SOLD = 3, SETTLED = 4;
    public static final int AUCTION_DAYS = 3;

    public static final class Case {
        public long id;
        /** {@code loan:<id>} pôžička nebankovky, {@code bank:<id>} úver banky hráčovi, {@code city:<číslo>} mestská vec. */
        public String source = "";
        public String creditor = "";
        public String creditorWord = "";
        public Applicant who = new Applicant();
        public long debt;
        /** Firma exekútora; prázdne = mestský exekútor. */
        public String company = "";
        public int status = ORDERED;
        public long day;
        /** Deň, od ktorého sa dá zástava predať. */
        public long sale;
        public long got;
        public long fee;
        public long doneDay = -1;
    }

    /** Kde na dverách visí pečať: {@code úver → dim|x|y|z}. */
    public Map<Long, String> doors = new LinkedHashMap<>();
    public long nextId = 1;
    public List<Case> cases = new ArrayList<>();

    public Case get(long id) { return Capital.find(cases, x -> x.id == id); }

    public List<Case> of(String company) { return cases.stream().filter(x -> x.company.equals(company)).toList(); }

    /** Komu vec pripadne: vlastnej firme veriteľa, inak ktorejkoľvek firme hráča, inak mestu. */
    private static String assign(Ctx c, String creditor) {
        String owner = creditor.startsWith(Company.ACCOUNT_PREFIX) ? c.companies().company(creditor.substring(Company.ACCOUNT_PREFIX.length())).map(Company::owner).orElse("") : "";
        List<Company> all = c.companies().all().stream().filter(x -> x.active() && x.type() == CompanyType.BAILIFF && x.ownerKind() == OwnerKind.PLAYER
                && c.companies().hasLicense(x.id(), CompanyType.BAILIFF.requiredLicense())).toList();
        for (Company x : all) if (x.owner().equals(owner)) return x.id();
        return all.isEmpty() ? "" : all.get(c.random().nextInt(all.size())).id();
    }

    Case open(Ctx c, CapitalRules r, String source, String creditor, Applicant who, long debt) {
        Case x = new Case();
        x.id = nextId++;
        x.source = source;
        x.creditor = creditor;
        x.creditorWord = word(c, creditor);
        x.who = who;
        x.debt = debt;
        x.company = assign(c, creditor);
        x.day = c.day();
        cases.add(x);
        // Mestský exekútor pečatí hneď, firma hráča musí vec prijať.
        if (x.company.isEmpty()) seal(c, r, x);
        return x;
    }

    private static String word(Ctx c, String account) {
        if (account.startsWith("bank:")) {
            NpcBank b = c.npc().bank(account.substring(5));
            if (b != null) return sk.realms.economy.power.Words.bank(b);
        }
        if (account.startsWith(Company.ACCOUNT_PREFIX)) return sk.realms.economy.power.Words.company(c, account.substring(Company.ACCOUNT_PREFIX.length()));
        return sk.realms.economy.power.Words.key(account.startsWith("fund:") ? "capital.fund.equity" : "capital.city");
    }

    private static void seal(Ctx c, CapitalRules r, Case x) {
        x.status = SEALED;
        x.sale = c.day() + r.sealDays();
    }

    private Case mine(Ctx c, String owner, long id, int status) {
        Case x = get(id);
        return x == null || x.status != status || Capital.company(c, x.company, owner, CompanyType.BAILIFF) == null ? null : x;
    }

    public Result accept(Ctx c, CapitalRules r, String owner, long id) {
        Case x = mine(c, owner, id, ORDERED);
        if (x == null) return Result.no(Refusal.NOT_FOUND);
        seal(c, r, x);
        return Result.ok(r.sealDays());
    }

    /** Predaj hneď na trhovisku, alebo dražba o tri dni s neistou cenou. */
    public Result sell(Ctx c, CapitalRules r, CapitalState s, String owner, long id, boolean auction) {
        Case x = mine(c, owner, id, SEALED);
        if (x == null) return Result.no(Refusal.NOT_FOUND);
        if (c.day() < x.sale) return Result.no(Refusal.TOO_EARLY);
        if (auction) {
            x.status = AUCTION;
            x.sale = c.day() + AUCTION_DAYS;
            return Result.ok(AUCTION_DAYS);
        }
        return Result.ok(auctioned(c, r, s, x, 0.72 + c.random().nextDouble() * 0.12));
    }

    /** Predá zástavu za časť jej ceny: veriteľ dostane dlh, exekútor odmenu, zvyšok patrí dlžníkovi. */
    private long auctioned(Ctx c, CapitalRules r, CapitalState s, Case x, double part) {
        String to = x.company.isEmpty() ? c.cityTreasury() : Company.accountId(x.company);
        long got = 0;
        Applicant a = x.who;
        if (!a.player.isEmpty() && a.units > 0) {
            // Tovar hráča sa predáva na trhovisku za skutočnú cenu.
            CityMarket m = c.economy().market();
            String holder = "bailiff:" + x.id;
            m.addToWarehouse(holder, a.good, a.units);
            while (a.units > 0) {
                var sale = m.sellNow(c.economy().marketCtx(c.marketRules(), c.day(), c.time()), holder, to, a.good, Math.min(a.units, CityMarket.MAX_UNITS), 0);
                if (sale.units() <= 0) break;
                got += sale.amount();
                a.units -= sale.units();
            }
            long rest = m.warehouseOf(holder, a.good);
            if (rest > 0) m.takeFromWarehouse(holder, a.good, rest);
            // Nepredaný tovar sa vráti dlžníkovi.
            if (rest > 0) m.addToWarehouse(a.player, a.good, rest);
            a.units = 0;
        } else {
            got = Capital.collect(c, Capital.EVERYONE, to, Math.round(a.pledgeValue * part), TxType.PLEDGE_SALE, "case " + x.id);
        }
        x.fee = got * r.bailiffBps() / 10_000;
        long creditor = Math.min(x.debt, got - x.fee), rest = got - x.fee - creditor;
        String debtor = a.player.isEmpty() ? LenderBook.household(c, a.person) : "player:" + a.player;
        String owed = c.ledger().hasAccount(x.creditor) ? x.creditor : c.cityTreasury();
        if (!owed.equals(to)) c.pay(TxType.LOAN_REPAYMENT, to, owed, creditor, "case " + x.id);
        c.pay(TxType.PLEDGE_SALE, to, debtor, rest, "case " + x.id);
        x.got = got;
        x.status = SOLD;
        x.doneDay = c.day();
        Quick l = x.source.startsWith("loan:") ? s.lender.loan(Long.parseLong(x.source.substring(5))) : null;
        if (l != null && l.status == LenderBook.SEALED) {
            l.got += creditor;
            l.left -= Math.min(l.left, creditor);
            LenderBook.done(c, l, l.left == 0 ? LenderBook.PAID : LenderBook.LOST);
        }
        return x.fee;
    }

    void onNewDay(Ctx c, CapitalRules r, CapitalState s) {
        for (Case x : List.copyOf(cases)) {
            if (x.status >= SOLD) continue;
            if (!x.company.isEmpty() && !Capital.active(c, x.company)) x.company = "";
            Quick l = x.source.startsWith("loan:") ? s.lender.loan(Long.parseLong(x.source.substring(5))) : null;
            if (l != null && l.status == LenderBook.PAID) {
                x.status = SETTLED;
                x.doneDay = c.day();
                continue;
            }
            switch (x.status) {
                case ORDERED -> {
                    // Kto vec dva dni neprijme, príde o ňu v prospech mestského exekútora.
                    if (x.company.isEmpty() || c.day() - x.day >= 2) {
                        x.company = "";
                        seal(c, r, x);
                    }
                }
                case SEALED -> {
                    if (c.day() < x.sale) {
                        // Pečať na dverách niekoho presvedčí, aby peniaze predsa zohnal.
                        if (x.who.player.isEmpty() && c.random().nextInt(100) < 9) settle(c, s, x, l);
                    } else if (x.company.isEmpty()) auctioned(c, r, s, x, 0.75 + c.random().nextDouble() * 0.2);
                    else if (c.day() >= x.sale + 7) auctioned(c, r, s, x, 0.7);
                }
                case AUCTION -> { if (c.day() >= x.sale) auctioned(c, r, s, x, 0.6 + c.random().nextDouble() * 0.6); }
                default -> {
                }
            }
        }
        cases.removeIf(x -> x.status >= SOLD && x.doneDay + 28 < c.day());
        // Mestské banky dávajú prácu exekútorom hráčov.
        for (Company b : c.companies().all()) {
            if (!b.active() || b.type() != CompanyType.BAILIFF || b.ownerKind() != OwnerKind.PLAYER || c.random().nextInt(6) != 0) continue;
            if (of(b.id()).stream().filter(x -> x.status < SOLD).count() >= 4) continue;
            List<NpcBank> banks = c.npc().banks().stream().filter(x -> x.active() && !x.isPlayer()).toList();
            if (banks.isEmpty()) continue;
            Applicant a = new LenderBook().create(c.random(), c.day());
            if (a.pledge == 0) continue;
            NpcBank bank = banks.get(c.random().nextInt(banks.size()));
            Case x = open(c, r, "city:" + nextId, bank.accountId(), a, Capital.round(a.amount * 0.9, 50));
            x.company = b.id();
            x.status = ORDERED;
        }
    }

    private static void settle(Ctx c, CapitalState s, Case x, Quick l) {
        String from = LenderBook.household(c, x.who.person);
        long pay = Math.min(x.debt, Capital.balance(c, from));
        if (pay < x.debt || !c.pay(TxType.LOAN_REPAYMENT, from, c.ledger().hasAccount(x.creditor) ? x.creditor : c.cityTreasury(), pay, "case " + x.id)) return;
        if (l != null) {
            l.got += pay;
            l.left = 0;
            LenderBook.done(c, l, LenderBook.PAID);
        }
        x.status = SETTLED;
        x.doneDay = c.day();
    }

    // ---------------------------------------------------------------- úvery bánk hráčom

    /** Úvery so zástavou, ktorým o pár dní prepadne zástava: na dverách dlžníka visí pečať. */
    public static boolean sealed(CapitalRules r, Loan l, long day) {
        return l.status == Loan.ACTIVE && l.collateral != Loan.NONE && l.lateSince >= 0 && l.lateDays(day) >= CreditBook.SEIZE_DAYS - r.sealDays();
    }

    /** Odmena exekútora z predaja zástavy banky: firme hráča alebo mestu. */
    void bankSale(Ctx c, CapitalRules r, Loan l, String from, long got) {
        String company = assign(c, "");
        c.pay(TxType.BAILIFF_FEE, from, company.isEmpty() ? c.cityTreasury() : Company.accountId(company), Math.min(got * r.bailiffBps() / 10_000, Capital.balance(c, from)), "loan " + l.id);
    }
}
