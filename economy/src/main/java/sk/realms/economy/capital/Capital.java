package sk.realms.economy.capital;

import java.util.List;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.HouseholdGroup;

/** Spoločné typy a prevody míľnika 5 (docs/economy/35): veľké fondy, dlhopisy, nebankovka, exekútor a audítor. */
public final class Capital {
    private Capital() {
    }

    /** Dôvod odmietnutia; kľúč prekladu {@code realms_economy.capital.refusal.<name>}. */
    public enum Refusal {
        NONE, NOT_FOUND, NOT_OWNER, WRONG_COMPANY, ALREADY, AMOUNT, FUNDS, COMPANY_FUNDS, FUND_FUNDS, CLOSED, LOCKED, WAIT_REPORT, TOO_MANY,
        NO_GOODS, NOT_PROFITABLE, BUSY, NO_INTEREST, LIMIT, LATER, TOO_EARLY, FEW_PEOPLE;

        public String translationKey() { return "realms_economy.capital.refusal." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    public record Result(Refusal refusal, long amount) {
        public static Result ok(long amount) { return new Result(Refusal.NONE, amount); }
        public static Result no(Refusal r) { return new Result(r, 0); }
        public boolean ok() { return refusal == Refusal.NONE; }
    }

    public static final HouseholdClass[] RICH = {HouseholdClass.RICH}, WEALTHY = {HouseholdClass.MIDDLE, HouseholdClass.RICH},
            WORKERS = {HouseholdClass.POOR, HouseholdClass.MIDDLE}, EVERYONE = HouseholdClass.values();

    static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }

    static long ceil(long a, long b) { return (a + b - 1) / b; }

    /** Suma zaokrúhlená na „pekné“ číslo, aby sa dala čítať. */
    static long round(double v, long step) { return Math.max(step, Math.round(v / step) * step); }

    static long balance(Finance.Ctx c, String account) { return c.ledger().hasAccount(account) ? Math.max(0, c.ledger().balance(account)) : 0; }

    static long money(Finance.Ctx c, HouseholdClass[] classes) {
        long sum = 0;
        for (HouseholdClass k : classes) for (HouseholdGroup g : c.npc().groupsOf(k)) sum += balance(c, g.accountId());
        return sum;
    }

    /** Domácnosti zaplatia spolu {@code amount} podľa toho, koľko majú; vráti, koľko naozaj zaplatili. */
    static long collect(Finance.Ctx c, HouseholdClass[] classes, String to, long amount, TxType type, String memo) {
        long all = money(c, classes), paid = 0;
        if (all <= 0 || amount <= 0) return 0;
        long want = Math.min(amount, all);
        for (HouseholdClass k : classes) {
            for (HouseholdGroup g : c.npc().groupsOf(k)) {
                long part = Math.min(want - paid, share(balance(c, g.accountId()), want, all));
                if (part > 0 && c.pay(type, g.accountId(), to, part, memo)) paid += part;
            }
        }
        return paid;
    }

    /** Zaokrúhlené nahor, preto posledný platiteľ len doplatí zvyšok. */
    private static long share(long have, long want, long all) { return Math.min(have, (long) Math.ceil((double) have * want / all)); }

    /** Rozdelí {@code amount} medzi domácnosti podľa ich počtu. */
    static long give(Finance.Ctx c, HouseholdClass[] classes, String from, long amount, TxType type, String memo) {
        long homes = 0, paid = 0;
        for (HouseholdClass k : classes) for (HouseholdGroup g : c.npc().groupsOf(k)) homes += g.households();
        long want = Math.min(amount, Math.max(0, c.ledger().balance(from)));
        if (homes == 0 || want <= 0) return 0;
        for (HouseholdClass k : classes) {
            for (HouseholdGroup g : c.npc().groupsOf(k)) {
                long part = Math.min(want - paid, ceil(want * g.households(), homes));
                if (part > 0 && c.pay(type, from, g.accountId(), part, memo)) paid += part;
            }
        }
        return paid;
    }

    /** Činná firma hráča daného typu, alebo {@code null}. */
    static Company company(Finance.Ctx c, String id, String owner, CompanyType type) {
        Company co = c.companies().company(id).orElse(null);
        return co != null && co.active() && co.type() == type && co.ownedBy(OwnerKind.PLAYER, owner) ? co : null;
    }

    static boolean active(Finance.Ctx c, String companyId) { return c.companies().company(companyId).filter(Company::active).isPresent(); }

    /** Udalosť, z ktorej noviny urobia správu; slová podľa {@link sk.realms.economy.power.Words}. */
    static void news(Finance.Ctx c, String type, String topic, int strength, int tone, String... words) {
        java.util.Map<String, String> d = new java.util.LinkedHashMap<>();
        d.put("topic", topic);
        d.put("strength", Integer.toString(strength));
        d.put("tone", Integer.toString(tone));
        for (int i = 0; i < words.length; i++) d.put("a" + i, words[i]);
        c.publicEvent("power_" + type, "", 0, d);
    }

    static <X> X find(List<X> all, java.util.function.Predicate<X> p) {
        for (X x : all) if (p.test(x)) return x;
        return null;
    }
}
