package sk.realms.economy.capital;

import java.util.ArrayList;
import java.util.List;
import sk.realms.economy.capital.Capital.Refusal;
import sk.realms.economy.capital.Capital.Result;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.power.Words;

/**
 * Stopy po podvodoch (docs/02-podvody-a-odhalenie.md). Stopy sa len sčítavajú a s vekom silnejú, preto šanca na odhalenie rastie k istote.
 * Zakryť sa dajú na čas a za peniaze, ale pribudne ďalšia. Kedy to príde, hráč nevidí.
 */
public final class TraceBook {
    public enum Kind {
        BOOKS, BRIBE, HIDE;

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final class Trace {
        public String company = "";
        public String player = "";
        public Kind kind = Kind.BOOKS;
        public int weight;
        /** Výhoda, ktorú podvod priniesol; z nej sa ráta trest. */
        public long gain;
        public long day;
        /** Do kedy je zakrytá. */
        public long hidden = -1;
    }

    public List<Trace> traces = new ArrayList<>();
    /** Komu už niekto začal klásť otázky (firma). */
    public List<String> warned = new ArrayList<>();

    void add(Ctx c, String company, String player, Kind kind, int weight, long gain) {
        Trace t = new Trace();
        t.company = company;
        t.player = player;
        t.kind = kind;
        t.weight = weight;
        t.gain = gain;
        t.day = c.day();
        traces.add(t);
    }

    public List<Trace> of(String company) { return traces.stream().filter(t -> t.company.equals(company)).toList(); }

    public long gain(String company) { return of(company).stream().mapToLong(t -> t.gain).sum(); }

    /** Body stôp: každá za dva týždne zosilnie o pôvodnú váhu. */
    double weight(String company, long day) {
        double sum = 0;
        for (Trace t : of(company)) sum += t.weight * (1 + (day - t.day) / 14.0) * (t.hidden >= day ? 0.4 : 1);
        return sum;
    }

    /** Priznanie: majiteľ vráti získané a zaplatí 50 % navyše, meno mu ostane. */
    public long confessCost(String company) { return gain(company) * 150 / 100; }

    public Result confess(Ctx c, CapitalState s, String owner, String company) {
        if (of(company).isEmpty() || c.companies().company(company).filter(x -> x.owner().equals(owner)).isEmpty()) return Result.no(Refusal.NOT_FOUND);
        long cost = confessCost(company);
        if (!c.pay(TxType.FINE, Company.accountId(company), c.cityTreasury(), cost, "confession")) return Result.no(Refusal.COMPANY_FUNDS);
        clear(company);
        AuditBook.Opinion o = s.audits.opinions.get(Company.accountId(company));
        if (o != null) o.grade = Math.min(4, o.grade + 1);
        return Result.ok(cost);
    }

    public long hideCost(String company) { return Capital.round(gain(company) * 0.2, 50); }

    /** Zakrytie stlmí stopy na 14 dní, ale samo je nová stopa. */
    public Result hide(Ctx c, String owner, String company) {
        if (of(company).isEmpty() || c.companies().company(company).filter(x -> x.owner().equals(owner)).isEmpty()) return Result.no(Refusal.NOT_FOUND);
        if (of(company).stream().allMatch(t -> t.hidden >= c.day())) return Result.no(Refusal.ALREADY);
        long cost = hideCost(company);
        if (Capital.balance(c, Company.accountId(company)) < cost) return Result.no(Refusal.COMPANY_FUNDS);
        Capital.give(c, Capital.WEALTHY, Company.accountId(company), cost, TxType.BRIBE, "cover");
        add(c, company, owner, Kind.HIDE, 12, cost);
        for (Trace t : of(company)) t.hidden = c.day() + 14;
        return Result.ok(cost);
    }

    private void clear(String company) {
        traces.removeIf(t -> t.company.equals(company));
        warned.remove(company);
    }

    void onNewDay(Ctx c, CapitalRules r, CapitalState s) {
        for (String company : traces.stream().map(t -> t.company).distinct().toList()) {
            double w = weight(company, c.day());
            if (w >= 45 && !warned.contains(company)) warned.add(company);
            if (c.random().nextInt(10_000) < Math.min(9_500, w * r.traceBps())) expose(c, r, s, company);
        }
    }

    /** Operátor podvod pustí von hneď; {@code gain} = koľko mal podvod vyniesť, ak firma žiadny nemá. */
    public void burst(Ctx c, CapitalRules r, CapitalState s, String company, String player, long gain) {
        if (gain > 0) add(c, company, player, Kind.BOOKS, 50, gain);
        if (!of(company).isEmpty()) expose(c, r, s, company);
    }

    /** Odhalenie: pokuta z firmy, a čo nemá, od majiteľa; známka E a správa v novinách. */
    void expose(Ctx c, CapitalRules r, CapitalState s, String company) {
        Company co = c.companies().company(company).orElse(null);
        Trace first = of(company).getFirst();
        long age = c.day() - first.day, fine = gain(company) * (100 + r.finePct()) / 100 + gain(company) * age / 28 / 2;
        String account = Company.accountId(company), person = "player:" + first.player;
        long a = Math.min(fine, Capital.balance(c, account));
        if (a > 0) c.pay(TxType.FINE, account, c.cityTreasury(), a, "fraud");
        long b = Math.min(fine - a, Capital.balance(c, person));
        if (b > 0) c.pay(TxType.FINE, person, c.cityTreasury(), b, "fraud");
        String name = Words.text(co == null ? "?" : co.name());
        s.audits.fall(c, account, name);
        s.audits.names.put(company, 500);
        s.found.add(new CapitalState.Found(first.player, company, first.kind.key(), a + b, age, c.day()));
        Capital.news(c, "fraud_found", "exchange", 3, -1, name, Words.key("capital.trace." + first.kind.key()), Words.money(a + b), Words.text(Long.toString(age)));
        clear(company);
    }
}
