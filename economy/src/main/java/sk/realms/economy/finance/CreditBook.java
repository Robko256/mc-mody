package sk.realms.economy.finance;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sk.realms.economy.core.Tuning;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.EconomicEvent;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.finance.Finance.Refusal;
import sk.realms.economy.finance.Finance.Result;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.npc.NpcFirm;

/**
 * Úvery hráčom a ich firmám a úverový register centrálnej banky (docs/economy/31). Známka A–E sa mení len podľa
 * splácania. Upomienky chodia po 1., 3. a 7. dni meškania, po 14 dňoch prepadne zástava a zvyšok banka vymáha.
 */
public final class CreditBook {
    public static final int START_GRADE = 2, WORST = 4;
    public static final long MIN_LOAN = 100;
    public static final int MAX_LOANS = 5;
    private static final int[] REMINDER_DAYS = {1, 3, 7};
    public static final int SEIZE_DAYS = 14;

    /** Záznam v registri. */
    public static final class Entry {
        public int grade = START_GRADE;
        public long cleanSince;
        public long worstDelay;
        public int thirds;
        public int defaults;
        public List<Lookup> lookups = new ArrayList<>();
    }

    public record Lookup(String who, long day) {
    }

    /** Upomienka, ktorú má svet doručiť (list na dvere a do inventára). */
    public record Letter(long loan, String owner, int level, long owed, String bank) {
    }

    public long nextId = 1;
    public List<Loan> loans = new ArrayList<>();
    public Map<String, Entry> entries = new LinkedHashMap<>();
    /** Zaplatené nahliadnutia: účet žiadateľa → dlžník → deň (platí 7 dní). */
    public Map<String, Map<String, Long>> checked = new LinkedHashMap<>();
    /** Banky hráčov, ktoré upomienky neposielajú automaticky. */
    public List<String> manualBanks = new ArrayList<>();
    public Map<String, Long> reminderFees = new LinkedHashMap<>();
    /** Posledná upomienka NPC firme: firma → deň. */
    public Map<String, Long> npcReminded = new LinkedHashMap<>();
    public List<Letter> letters = new ArrayList<>();
    /** Kde visí list s upomienkou: úver → {@code dim|x|y|z}. */
    public Map<Long, String> posted = new LinkedHashMap<>();
    /** Kreditné karty: účet → stupeň ({@link #GOLD}, {@link #PLATINUM}). Bežná karta tu záznam nemá. */
    public Map<String, Integer> cardTiers = new LinkedHashMap<>();

    /** Exekútor, ktorý predáva zástavu, si z nej berie odmenu (docs/economy/35). */
    public interface Bailiff {
        void sold(Ctx c, Loan l, String from, long got);
    }

    private transient Bailiff bailiff;

    public void setBailiff(Bailiff b) { bailiff = b; }

    /** Známka od audítora mení cenu úveru (v % bežnej ceny). */
    private transient java.util.function.ToIntFunction<String> audited;

    public void setAudited(java.util.function.ToIntFunction<String> f) { audited = f; }

    // ---------------------------------------------------------------- register

    public Entry entry(String account) { return entries.get(account); }

    public int grade(String account) {
        Entry e = entries.get(account);
        return e == null ? START_GRADE : e.grade;
    }

    /** Známka NPC firmy podľa jej skutočného stavu. */
    public static int grade(NpcFirm f) {
        if (f.distress() >= 2) return 4;
        if (f.distress() == 1) return 3;
        if (f.lossWeeks() > 0) return 2;
        return f.loan() > Math.max(1, f.lastWeekRevenue()) * 2 ? 1 : 0;
    }

    private transient Map<String, List<Loan>> sharePledges;
    private transient List<Loan> indexedList;
    private transient int indexedSize = -1;
    private transient long indexedNextId = -1;

    /**
     * Úvery účtu so zástavou akcií (aj splatené – volajúci si overí {@link Loan#open()}). Zoznam sa prepočíta len vtedy, keď úver
     * pribudne alebo ubudne; rebríček majetku sa naň pýta pre každého hráča a každú akciu.
     */
    public List<Loan> sharePledgesOf(String account) {
        if (sharePledges == null || indexedList != loans || indexedSize != loans.size() || indexedNextId != nextId) {
            sharePledges = new java.util.HashMap<>();
            for (Loan l : loans) if (l.collateral == Loan.SHARES) sharePledges.computeIfAbsent(l.borrower, k -> new ArrayList<>()).add(l);
            indexedList = loans;
            indexedSize = loans.size();
            indexedNextId = nextId;
        }
        return sharePledges.getOrDefault(account, List.of());
    }

    public List<Loan> of(String account) {
        List<Loan> out = new ArrayList<>();
        for (Loan l : loans) if (l.borrower.equals(account)) out.add(l);
        return out;
    }

    public Loan loan(long id) {
        for (Loan l : loans) if (l.id == id) return l;
        return null;
    }

    public long debt(String account) {
        long sum = 0;
        for (Loan l : loans) if (l.open() && l.borrower.equals(account)) sum += l.left + l.owedInterest;
        return sum;
    }

    public Result lookup(Ctx c, String viewer, String viewerName, String subject) {
        if (c.npc().firm(subject) == null && !entries.containsKey(subject)) return Result.no(Refusal.NOT_FOUND);
        if (seen(viewer, subject, c.day())) return Result.no(Refusal.ALREADY);
        if (!c.pay(TxType.FEE, viewer, c.cityTreasury(), c.rules().lookupFee(), "register")) return Result.no(Refusal.FUNDS);
        checked.computeIfAbsent(viewer, k -> new LinkedHashMap<>()).put(subject, c.day());
        Entry e = entries.get(subject);
        if (e != null) {
            e.lookups.addFirst(new Lookup(viewerName, c.day()));
            while (e.lookups.size() > 6) e.lookups.removeLast();
        }
        return Result.ok(c.rules().lookupFee());
    }

    public boolean seen(String viewer, String subject, long day) {
        Long d = checked.getOrDefault(viewer, Map.of()).get(subject);
        return d != null && day - d < 7;
    }

    // ---------------------------------------------------------------- kreditná karta

    public static final int DEBIT = 0, GOLD = 1, PLATINUM = 2;
    /** Dlh na karte sa spláca desatinou týždenne; úrok je o polovicu vyšší než pri bežnom úvere. */
    public static final int CARD_WEEKS = 10, CARD_RATE_PCT = 150;
    /** Poplatok za vydanie ako násobok bežnej karty. */
    public static final int[] CARD_FEE_TIMES = {1, 5, 20};

    public int cardTier(String account) { return cardTiers == null ? DEBIT : cardTiers.getOrDefault(account, DEBIT); }

    /** Rámec karty: zlatá pätina úveru nového klienta, platinová celý. */
    public static long cardLimit(Ctx c, int tier) {
        return tier == GOLD ? c.rules().unsecuredC() / 5 : tier == PLATINUM ? c.rules().unsecuredC() : 0;
    }

    /** Zlatú dostane každý okrem známky E, platinovú len známka A alebo B. */
    public Refusal cardAllowed(String account, int tier) {
        if (tier == DEBIT) return Refusal.NONE;
        int g = grade(account);
        if (g >= WORST) return Refusal.GRADE;
        if (tier == PLATINUM && g > 1) return Refusal.CARD_GRADE;
        return Refusal.NONE;
    }

    public void setCardTier(String account, int tier) {
        if (cardTiers == null) cardTiers = new LinkedHashMap<>();
        if (tier == DEBIT) cardTiers.remove(account); else cardTiers.put(account, tier);
    }

    /** Otvorený dlh na karte (aj z predošlej banky alebo po výmene karty za bežnú). */
    public Loan cardLoan(String account) {
        for (Loan l : loans) if (l.card && l.open() && l.borrower.equals(account)) return l;
        return null;
    }

    public long cardUsed(String account) {
        Loan l = cardLoan(account);
        return l == null ? 0 : l.left;
    }

    /** Koľko ešte možno čerpať. */
    public long cardRoom(Ctx c, String account) {
        return Math.max(0, cardLimit(c, cardTier(account)) - cardUsed(account));
    }

    /** Čerpanie z rámca karty: peniaze prídu na účet a dlh sa pripíše k jedinému úveru karty. */
    public Result cardDraw(Ctx c, String account, String owner, String bankId, long amount) {
        NpcBank bank = c.npc().bank(bankId);
        if (bank == null || !bank.active()) return Result.no(Refusal.NOT_FOUND);
        if (cardTier(account) == DEBIT) return Result.no(Refusal.NOT_ALLOWED);
        if (amount <= 0) return Result.no(Refusal.AMOUNT);
        if (grade(account) >= WORST) return Result.no(Refusal.GRADE);
        if (of(account).stream().anyMatch(l -> l.owed() > 0)) return Result.no(Refusal.PAY_FIRST);
        if (amount > cardRoom(c, account)) return Result.no(Refusal.LIMIT);
        if (amount > c.npc().loanRoom(c.ledger(), c.npcRules(), bank)) return Result.no(Refusal.BANK_ROOM);
        Loan l = cardLoan(account);
        if (l != null && (!l.bank.equals(bankId) || l.status != Loan.ACTIVE)) return Result.no(Refusal.PAY_FIRST);
        c.ledger().openCreditAccount(bank.creditAccountId(), "", "bank." + bank.id() + ".credit", c.day());
        if (!c.pay(TxType.LOAN, bank.creditAccountId(), account, amount, "card")) return Result.no(Refusal.BANK_ROOM);
        if (l == null) {
            l = new Loan();
            l.id = nextId++;
            l.borrower = account;
            l.owner = owner;
            l.bank = bankId;
            l.card = true;
            l.weeks = CARD_WEEKS;
            l.day = c.day();
            l.nextDue = c.day() + 7;
            loans.add(l);
            Entry e = entries.computeIfAbsent(account, k -> new Entry());
            if (e.cleanSince == 0) e.cleanSince = c.day();
        }
        l.left += amount;
        l.principal = l.left;
        l.rateBps = rate(bank, account) <= 0 ? rate(bank, account) : Math.max(1, rate(bank, account) * CARD_RATE_PCT / 100);
        return Result.ok(amount);
    }

    /** Splátka dlhu na karte ({@code amount} 0 = všetko). */
    public Result cardRepay(Ctx c, String account, long amount) {
        Loan l = cardLoan(account);
        return l == null ? Result.no(Refusal.NOT_FOUND) : repay(c, l.id, account, amount);
    }

    // ---------------------------------------------------------------- nový úver

    /** Hráč a všetky jeho firmy: pre banku sú jeden dlžník, inak by si každou novou firmou vzal nový úver bez zástavy. */
    private static List<String> group(Ctx c, String account) {
        String owner = account.startsWith("player:") ? account.substring(7) : "";
        if (account.startsWith(Company.ACCOUNT_PREFIX)) {
            owner = c.companies().company(account.substring(Company.ACCOUNT_PREFIX.length()))
                    .filter(co -> co.ownerKind() == OwnerKind.PLAYER).map(Company::owner).orElse("");
        }
        if (owner.isEmpty()) return List.of(account);
        List<String> out = new ArrayList<>(List.of("player:" + owner));
        for (Company co : c.companies().ownedBy(OwnerKind.PLAYER, owner)) out.add(co.accountId());
        return out;
    }

    /** Známka, na ktorú pozerá banka pri úvere bez zástavy: najhoršia zo známok hráča a jeho firiem, ktoré už v registri sú. */
    private int groupGrade(Ctx c, String account) {
        int worst = grade(account);
        for (String a : group(c, account)) if (entries.containsKey(a)) worst = Math.max(worst, grade(a));
        return worst;
    }

    /** Koľko dá banka bez zástavy: podľa známky, firme najviac dva týždne jej tržieb; mínus úvery, ktoré už hráč a jeho firmy majú. */
    public long freeLimit(Ctx c, String account) {
        long limit = c.rules().unsecured(groupGrade(c, account));
        long used = 0;
        List<String> group = group(c, account);
        for (Loan l : loans) if (l.open() && l.collateral == Loan.NONE && group.contains(l.borrower)) used += l.left;
        limit -= used;
        if (account.startsWith(Company.ACCOUNT_PREFIX)) {
            var report = c.companies().lastReport(account.substring(Company.ACCOUNT_PREFIX.length())).orElse(null);
            limit = report == null ? 0 : Math.min(limit, report.revenue() * 2);
        }
        return Math.max(0, limit);
    }

    /** Hodnota zástavy pre banku: tovar podľa výkupnej ceny, akcie najviac 50 % hodnoty podľa výsledkov firmy. */
    public long collateralValue(Ctx c, int kind, String id, long units) {
        if (units <= 0) return 0;
        if (kind == Loan.GOODS) return c.economy().market().bid(id, c.marketRules()) * units / 100 * c.rules().collateralPct() / 100;
        if (kind == Loan.SHARES) {
            Listing l = c.invest().listings.get(id);
            return l == null || l.halted ? 0 : l.value * units / 100 / 2;
        }
        return 0;
    }

    public int rate(NpcBank bank, String account) {
        // Zadarmo alebo záporne požičiava len banka hráča; prirážka za známku sa vtedy neráta.
        if (bank.loanRateBps() <= 0) return bank.loanRateBps();
        int rate = Math.max(1, bank.loanRateBps() * FinanceRules.RATE_PCT[grade(account)] / 100);
        rate = Math.max(1, rate * (10_000 - Math.min(10_000, Tuning.get("loan.cheap", 0))) / 10_000);
        if (audited != null) rate = Math.max(1, rate * audited.applyAsInt(account) / 100);
        return sk.realms.economy.api.Prestige.tradeAccount(account) ? Math.max(1, rate * sk.realms.economy.api.Prestige.LOAN_RATE_PCT / 100) : rate;
    }

    public Result take(Ctx c, String account, String owner, String bankId, long amount, int weeks, int kind, String pledge, long units) {
        NpcBank bank = c.npc().bank(bankId);
        if (bank == null || !bank.active()) return Result.no(Refusal.NOT_FOUND);
        if (Tuning.get("loan.stop", 0) != 0) return Result.no(Refusal.BANK_ROOM);
        if (amount < MIN_LOAN || weeks < 1 || weeks > 26) return Result.no(Refusal.AMOUNT);
        if (grade(account) >= WORST) return Result.no(Refusal.GRADE);
        if (of(account).stream().filter(Loan::open).count() >= MAX_LOANS) return Result.no(Refusal.TOO_MANY);
        if (of(account).stream().anyMatch(l -> l.owed() > 0)) return Result.no(Refusal.PAY_FIRST);
        if (kind == Loan.GOODS && c.economy().market().warehouseOf(owner, pledge) < units) return Result.no(Refusal.NO_GOODS);
        if (kind == Loan.SHARES) {
            Listing l = c.invest().listings.get(pledge);
            if (l == null || c.invest().shares(c.investCtx(), l, account) < units) return Result.no(Refusal.NO_SHARES);
        }
        long limit = kind == Loan.NONE ? freeLimit(c, account) : collateralValue(c, kind, pledge, units);
        if (amount > limit) return Result.no(Refusal.LIMIT);
        if (bank.isPlayer() && amount > bank.products().autoApproveMax()) return Result.no(Refusal.AUTO_LIMIT);
        if (amount > c.npc().loanRoom(c.ledger(), c.npcRules(), bank)) return Result.no(Refusal.BANK_ROOM);
        Loan l = new Loan();
        l.id = nextId++;
        l.borrower = account;
        l.owner = owner;
        l.bank = bankId;
        l.principal = l.left = amount;
        l.weeks = weeks;
        l.rateBps = rate(bank, account);
        l.day = c.day();
        l.nextDue = c.day() + 7;
        l.collateral = kind;
        l.pledge = kind == Loan.NONE ? "" : pledge;
        l.pledgeUnits = kind == Loan.NONE ? 0 : units;
        c.ledger().openCreditAccount(bank.creditAccountId(), "", "bank." + bank.id() + ".credit", c.day());
        if (!c.pay(TxType.LOAN, bank.creditAccountId(), account, amount, "loan " + l.id)) return Result.no(Refusal.BANK_ROOM);
        if (kind == Loan.GOODS) c.economy().market().takeFromWarehouse(owner, pledge, units);
        if (kind == Loan.SHARES) {
            c.ledger().openAccount(l.pledgeAccount(), AccountKind.BANK, owner, "pledge", c.day());
            c.invest().transfer(c.investCtx(), pledge, account, l.pledgeAccount(), units);
        }
        loans.add(l);
        Entry e = entries.computeIfAbsent(account, k -> new Entry());
        if (e.cleanSince == 0) e.cleanSince = c.day();
        return Result.ok(amount);
    }

    /** Splatí {@code amount} (0 = všetko): najprv dlžné, potom istinu vopred. */
    public Result repay(Ctx c, long loanId, String account, long amount) {
        Loan l = loan(loanId);
        if (l == null || !l.open() || !l.borrower.equals(account)) return Result.no(Refusal.NOT_FOUND);
        long total = l.left + l.owedInterest;
        long pay = amount <= 0 ? total : Math.min(amount, total);
        if (c.ledger().balance(account) < pay) return Result.no(Refusal.FUNDS);
        settle(c, l, pay, account);
        return Result.ok(pay);
    }

    /** Rozdelí platbu na úrok (výnos banky) a istinu (zanikne na úverovom účte). */
    private void settle(Ctx c, Loan l, long pay, String from) {
        NpcBank bank = c.npc().bank(l.bank);
        long interest = Math.min(pay, l.owedInterest);
        if (interest > 0 && c.pay(TxType.INTEREST, from, bank.accountId(), interest, "loan " + l.id)) {
            l.owedInterest -= interest;
            bank.addInterestEarned(interest);
        }
        long principal = Math.min(pay - interest, l.left);
        if (principal > 0 && c.pay(TxType.LOAN_REPAYMENT, from, l.status == Loan.RECOVERY ? bank.accountId() : bank.creditAccountId(), principal, "loan " + l.id)) {
            l.left -= principal;
            l.owedPrincipal = Math.max(0, Math.min(l.left, l.owedPrincipal - principal));
        }
        if (l.owed() == 0 && l.lateSince >= 0) {
            l.lateSince = -1;
            l.reminders = 0;
            Entry e = entries.computeIfAbsent(l.borrower, k -> new Entry());
            e.cleanSince = c.day();
        }
        if (l.left == 0 && l.owedInterest == 0) close(c, l);
    }

    private void close(Ctx c, Loan l) {
        l.status = Loan.PAID;
        l.doneDay = c.day();
        release(c, l);
    }

    /** Vráti zástavu dlžníkovi (aj dividendy, ktoré medzitým prišli na zastavené akcie). */
    private void release(Ctx c, Loan l) {
        if (l.collateral == Loan.GOODS) c.economy().market().addToWarehouse(l.owner, l.pledge, l.pledgeUnits);
        if (l.collateral == Loan.SHARES) {
            c.invest().transfer(c.investCtx(), l.pledge, l.pledgeAccount(), l.borrower, l.pledgeUnits);
            c.pay(TxType.TRANSFER, l.pledgeAccount(), l.borrower, c.ledger().balance(l.pledgeAccount()), "pledge " + l.id);
        }
        l.pledgeUnits = 0;
    }

    // ---------------------------------------------------------------- upomienky

    public long reminderFee(Ctx c, String bankId) { return reminderFees.getOrDefault(bankId, c.rules().reminderFee()); }

    /** Vlastník banky pošle ďalšiu upomienku skôr, než by ju poslal automat (najviac jedna za deň). */
    public Result remind(Ctx c, NpcBank bank, String subject) {
        NpcFirm f = c.npc().firm(subject);
        if (f != null) {
            if (!f.bankId().equals(bank.id()) || f.loan() <= 0 || f.distress() == 0) return Result.no(Refusal.NOT_FOUND);
            if (c.day() - npcReminded.getOrDefault(subject, -10L) < 3) return Result.no(Refusal.TOO_EARLY);
            npcReminded.put(subject, c.day());
            return Result.ok(c.npc().collectLoan(c.ledger(), f, bank.products().weeklyInstallment(f.loan()), c.day()));
        }
        Loan l = parse(subject);
        if (l == null || !l.bank.equals(bank.id()) || l.owed() == 0 || l.status != Loan.ACTIVE) return Result.no(Refusal.NOT_FOUND);
        if (l.reminders >= 3 || l.lateDays(c.day()) < l.reminders) return Result.no(Refusal.TOO_EARLY);
        send(c, l);
        return Result.ok(l.owed());
    }

    /** Banka odpustí, čo je po splatnosti: úrok zanikne, istina sa presunie na koniec. */
    public Result forgive(Ctx c, NpcBank bank, String subject) {
        Loan l = parse(subject);
        if (l == null || !l.bank.equals(bank.id()) || l.owed() == 0) return Result.no(Refusal.NOT_FOUND);
        long amount = l.owed();
        l.owedInterest = l.owedPrincipal = 0;
        l.lateSince = -1;
        l.reminders = 0;
        if (l.left == 0) close(c, l);
        return Result.ok(amount);
    }

    /** Operátor odpustí časť dlhu a banke ju nahradí ({@code from}); splatený úver sa uzavrie. */
    public long writeOff(Ctx c, String from, int bps) {
        long all = 0;
        for (Loan l : List.copyOf(loans)) {
            NpcBank b = c.npc().bank(l.bank);
            long part = l.left * Math.min(10_000, bps) / 10_000;
            if (l.status != Loan.ACTIVE || b == null || part <= 0 || !c.pay(TxType.OPERATOR, from, b.creditAccountId(), part, "forgive " + l.id)) continue;
            all += part;
            l.left -= part;
            l.owedPrincipal = Math.min(l.left, l.owedPrincipal * (10_000 - Math.min(10_000, bps)) / 10_000);
            l.owedInterest = l.owedInterest * (10_000 - Math.min(10_000, bps)) / 10_000;
            if (l.owed() == 0) {
                l.lateSince = -1;
                l.reminders = 0;
            }
            if (l.left <= 0 && l.owed() == 0) close(c, l);
        }
        return all;
    }

    private Loan parse(String id) {
        try {
            return loan(Long.parseLong(id));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void send(Ctx c, Loan l) {
        l.reminders++;
        if (l.reminders == 3) {
            Entry e = entries.computeIfAbsent(l.borrower, k -> new Entry());
            e.thirds++;
            e.grade = Math.min(WORST, e.grade + 1);
            e.cleanSince = c.day();
            l.owedInterest += reminderFee(c, l.bank);
        }
        letters.add(new Letter(l.id, l.owner, l.reminders, l.owed(), l.bank));
    }

    // ---------------------------------------------------------------- denná dávka

    void onNewDay(Ctx c) {
        for (Loan l : loans) {
            if (!l.open()) continue;
            adopt(c, l);
            if (l.status == Loan.RECOVERY) {
                long pay = Math.min(l.left, c.ledger().balance(l.borrower) / 4);
                if (pay > 0) settle(c, l, pay, l.borrower);
                continue;
            }
            if (c.day() >= l.nextDue) {
                l.nextDue += 7;
                l.owedInterest += l.interest();
                NpcBank lender = l.bonus() > 0 ? c.npc().bank(l.bank) : null;
                if (lender != null) {
                    long gift = Math.min(l.bonus(), Math.max(0, c.ledger().balance(lender.accountId())));
                    if (gift > 0 && c.pay(TxType.INTEREST, lender.accountId(), l.borrower, gift, "loan " + l.id)) lender.addInterestEarned(-gift);
                }
                l.owedPrincipal = Math.min(l.left, l.owedPrincipal + Finance.ceil(l.principal, l.weeks));
            }
            if (l.owed() == 0) continue;
            long pay = Math.min(l.owed(), c.ledger().balance(l.borrower));
            if (pay > 0) settle(c, l, pay, l.borrower);
            if (!l.open() || l.owed() == 0) continue;
            if (l.lateSince < 0) l.lateSince = c.day();
            long late = l.lateDays(c.day());
            Entry e = entries.computeIfAbsent(l.borrower, k -> new Entry());
            e.worstDelay = Math.max(e.worstDelay, late);
            e.cleanSince = c.day();
            if (!manualBanks.contains(l.bank) && l.reminders < 3 && late >= REMINDER_DAYS[l.reminders]) send(c, l);
            if (late >= SEIZE_DAYS) seize(c, l, e);
        }
        Map<String, List<Loan>> byBorrower = new java.util.HashMap<>();
        for (Loan l : loans) byBorrower.computeIfAbsent(l.borrower, k -> new ArrayList<>()).add(l);
        for (Map.Entry<String, Entry> x : entries.entrySet()) {
            Entry e = x.getValue();
            boolean open = byBorrower.getOrDefault(x.getKey(), List.of()).stream().anyMatch(l -> l.status == Loan.RECOVERY);
            if (!open && e.grade > 0 && c.day() - e.cleanSince >= c.rules().cleanDays()) {
                e.grade--;
                e.cleanSince = c.day();
            }
        }
        entries.entrySet().removeIf(x -> {
            List<Loan> all = byBorrower.getOrDefault(x.getKey(), List.of());
            return all.stream().noneMatch(Loan::open)
                    && all.stream().mapToLong(l -> l.doneDay).max().orElse(0) + c.rules().forgetDays() <= c.day();
        });
        loans.removeIf(l -> !l.open() && l.doneDay + c.rules().forgetDays() <= c.day());
        checked.values().forEach(m -> m.values().removeIf(d -> c.day() - d >= 7));
        checked.values().removeIf(Map::isEmpty);
    }

    /** Keď banka skrachovala alebo ju majiteľ zatvoril, úver patrí tej, ktorá ju prevzala (jej účet už má celú knihu úverov). */
    private void adopt(Ctx c, Loan l) {
        NpcBank b = c.npc().bank(l.bank);
        if (b != null && b.active()) return;
        String failed = l.bank;
        List<EconomicEvent> found = c.events().recent(1, e -> (e.type().equals("npc_bank_failed") || e.type().equals("npc_bank_closed")) && failed.equals(e.data().get("bank")));
        l.bank = found.isEmpty() ? sk.realms.economy.core.CommercialBank.CITY_BANK : found.getFirst().data().get("heir");
    }

    /** Dlžník prestane splácať a banka siahne na zástavu hneď (rozhodol operátor). */
    public void forceDefault(Ctx c, Loan l) {
        if (l.status == Loan.ACTIVE) seize(c, l, entries.computeIfAbsent(l.borrower, k -> new Entry()));
    }

    /** Po 14 dňoch: banka predá zástavu, siahne na účet a zvyšok odpíše; dlžník ho ďalej dlhuje. */
    private void seize(Ctx c, Loan l, Entry e) {
        NpcBank bank = c.npc().bank(l.bank);
        e.defaults++;
        e.grade = WORST;
        long got = 0;
        if (l.collateral == Loan.GOODS && l.pledgeUnits > 0) {
            CityMarket m = c.economy().market();
            String holder = "bank:" + l.bank;
            m.addToWarehouse(holder, l.pledge, l.pledgeUnits);
            long left = l.pledgeUnits;
            while (left > 0) {
                var r = m.sellNow(c.economy().marketCtx(c.marketRules(), c.day(), c.time()), holder, bank.accountId(), l.pledge, Math.min(left, CityMarket.MAX_UNITS), 0);
                if (r.units() <= 0) break;
                got += r.amount();
                left -= r.units();
            }
        } else if (l.collateral == Loan.SHARES && l.pledgeUnits > 0) {
            var r = c.invest().sell(c.investCtx(), l.pledgeAccount(), l.pledge, l.pledgeUnits);
            if (!r.ok()) c.invest().transfer(c.investCtx(), l.pledge, l.pledgeAccount(), bank.accountId(), l.pledgeUnits);
            long money = c.ledger().balance(l.pledgeAccount());
            if (money > 0 && c.pay(TxType.TRANSFER, l.pledgeAccount(), bank.accountId(), money, "pledge " + l.id)) got += money;
        }
        if (bailiff != null && got > 0) {
            long before = c.ledger().balance(bank.accountId());
            bailiff.sold(c, l, bank.accountId(), got);
            got -= before - c.ledger().balance(bank.accountId());
        }
        l.pledgeUnits = 0;
        l.status = Loan.RECOVERY;
        long recovered = Math.min(got, l.left);
        // Celá istina zmizne z úverov banky: čo nepokryla zástava, je jej strata (vymožené potom ide na jej účet).
        long book = Math.min(l.left, Math.max(0, c.ledger().balance(bank.accountId())));
        c.pay(TxType.LOAN_REPAYMENT, bank.accountId(), bank.creditAccountId(), book, "write-off " + l.id);
        l.left -= recovered;
        l.owedPrincipal = l.left;
        // Prebytok z predaja zástavy patrí dlžníkovi.
        if (got > recovered) c.pay(TxType.TRANSFER, bank.accountId(), l.borrower, got - recovered, "surplus " + l.id);
        c.companies().company(l.borrower.startsWith(Company.ACCOUNT_PREFIX) ? l.borrower.substring(Company.ACCOUNT_PREFIX.length()) : "")
                .filter(co -> co.form() == LegalForm.SOLE_TRADER && co.ownerKind() == OwnerKind.PLAYER)
                .ifPresent(co -> l.borrower = "player:" + co.owner()); // živnostník ručí celým majetkom
        sharePledges = null; // dlžník sa mohol zmeniť
        if (!l.borrower.isEmpty()) {
            Entry owner = entries.computeIfAbsent(l.borrower, k -> new Entry());
            owner.grade = WORST;
            owner.cleanSince = c.day();
        }
        if (l.left == 0) {
            l.owedInterest = 0;
            l.status = Loan.PAID;
            l.doneDay = c.day();
        }
        c.publicEvent("loan_default", l.borrower, l.principal, Map.of("name", c.ledger().account(l.borrower).name(), "bank", l.bank));
    }
}
