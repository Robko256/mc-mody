package sk.realms.economy.capital;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sk.realms.economy.capital.Capital.Refusal;
import sk.realms.economy.capital.Capital.Result;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.Temperament;
import sk.realms.economy.power.Words;

/**
 * Tri fondy pre veľkých investorov (docs/economy/35). Vklady sú na účte fondu, oddelené od spoločnosti. Hodnota podielu sa ráta z peňazí
 * a z toho, čo fond za svoj majetok zaplatil. Dnešnú cenu majetku nikto nepozná, kým ho fond nepredá.
 */
public final class FundBook {
    public enum Kind {
        EQUITY, HEDGE, INFRA;

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final int[] MANAGE = {100, 200, 300}, PERF = {1_000, 2_000, 3_000};
    /** Technický strop poplatkov fondu (100 %). Bežné sú {@link #MANAGE} a {@link #PERF}; drahý fond investori obchádzajú. */
    public static final int FEE_HARD = 10_000;
    public static final int WINDOW = 7;
    /** Poplatok za výber mimo okna (hedge) a z rozostavaného projektu. */
    public static final int HEDGE_FEE = 1_000, INFRA_FEE = 1_500;
    public static final long MAX_ASSETS = 1_500_000;

    public static final class Holder {
        public long units;
        /** Vložené a už vrátené eurá. */
        public long paid;
        public long back;
    }

    /** Zápis v histórii fondu; {@code args} sú slová. */
    public record Note(long day, String key, List<String> args) {
    }

    public static final class BigFund {
        public String id = "";
        public String company = "";
        public Kind kind = Kind.EQUITY;
        /** Koľký fond tohto druhu spoločnosť otvorila (Obnova I, II, …). */
        public int no = 1;
        public long opened;
        public long ends = -1;
        public boolean closed;
        public int manageBps = 200;
        public int perfBps = 2_000;
        public Map<String, Holder> holders = new LinkedHashMap<>();
        public long units;
        /** Najvyššia dosiahnutá hodnota tisíc podielov: podiel z výnosu sa platí len nad ňou. */
        public long top;
        public List<Note> log = new ArrayList<>();
        /** Private equity: koľko % peňazí požičia firmám, ktoré banka odmietla. */
        public int creditPct;
        /** Hedge: najviac z fondu na jeden obchod (%). */
        public int tradePct = 25;
        /** Čo fondu vynieslo za posledné uzavreté obchody (kvôli dôvere klientov). */
        public List<Long> results = new ArrayList<>();
        /** Mýto, ktoré čaká na týždennú výplatu; nedá sa minúť na stavbu. */
        public long pending;

        public String account() { return "fund:big:" + id; }

        public void note(long day, String key, String... args) {
            log.addFirst(new Note(day, key, List.of(args)));
            while (log.size() > 30) log.removeLast();
        }

        public long paid() { return holders.values().stream().mapToLong(h -> h.paid).sum(); }
    }

    public long nextId = 1;
    public List<BigFund> funds = new ArrayList<>();
    /** Dôvera klientov v spoločnosť (bázické body), podľa toho, ako skončili jej fondy. */
    public Map<String, Integer> trust = new LinkedHashMap<>();

    public BigFund get(String id) { return Capital.find(funds, f -> f.id.equals(id)); }

    /** Posledný fond tohto druhu; aj skončený, kým spoločnosť neotvorí ďalší. */
    public BigFund of(String company, Kind kind) {
        for (int i = funds.size() - 1; i >= 0; i--) if (funds.get(i).company.equals(company) && funds.get(i).kind == kind) return funds.get(i);
        return null;
    }

    /** Spoločnosť majiteľa s výsadným menom má dôveru nad spodnou hranicou. */
    public int trust(String company) { return sk.realms.economy.api.Prestige.trust(trust.getOrDefault(company, 5_000), company); }

    void trust(String company, int change) { trust.put(company, sk.realms.economy.api.Prestige.trust(Math.max(500, Math.min(10_000, trust(company) + change)), company)); }

    public static long minimum(CapitalRules r, Kind k) { return switch (k) { case EQUITY -> r.equityMin(); case HEDGE -> r.hedgeMin(); case INFRA -> r.infraMin(); }; }

    public Result open(Ctx c, CapitalRules r, String owner, String company, Kind kind, int manageBps, int perfBps) {
        if (Capital.company(c, company, owner, CompanyType.INVESTMENT_COMPANY) == null) return Result.no(Refusal.WRONG_COMPANY);
        BigFund last = of(company, kind);
        if (last != null && !last.closed) return Result.no(Refusal.ALREADY);
        BigFund f = new BigFund();
        f.id = kind.key() + nextId++;
        f.company = company;
        f.kind = kind;
        f.no = last == null ? 1 : last.no + 1;
        f.opened = c.day();
        if (kind == Kind.EQUITY) f.ends = c.day() + r.equityDays();
        f.manageBps = Math.max(0, Math.min(FEE_HARD, manageBps));
        f.perfBps = Math.max(0, Math.min(FEE_HARD, perfBps));
        c.ledger().openAccount(f.account(), AccountKind.BANK, "", "capital.fund." + kind.key(), c.day());
        funds.add(f);
        c.publicEvent("fund_opened", Company.accountId(company), 0, Map.of("name", c.companies().company(company).map(Company::name).orElse(""), "type", kind.name()));
        return Result.ok(0);
    }

    // ---------------------------------------------------------------- hodnota

    public static long cash(Ctx c, BigFund f) { return Math.max(0, Capital.balance(c, f.account()) - f.pending); }

    /** Peniaze a to, čo fond za majetok zaplatil. */
    public long book(Ctx c, CapitalState s, BigFund f) {
        return cash(c, f) + switch (f.kind) {
            case EQUITY -> s.equity.cost(f) + s.lender.lent(f.account());
            case HEDGE -> s.hedge.cost(f);
            case INFRA -> s.infra.cost(f);
        };
    }

    public long value(Ctx c, CapitalState s, BigFund f, Holder h) { return h == null || f.units <= 0 ? 0 : (long) ((double) book(c, s, f) * h.units / f.units); }

    /** Prijíma fond ešte vklady? */
    public static boolean accepts(CapitalRules r, CapitalState s, BigFund f, long day) {
        if (f.closed) return false;
        return switch (f.kind) { case EQUITY -> day < f.opened + r.raiseDays(); case HEDGE -> true; case INFRA -> s.infra.raising(f) != null; };
    }

    public Result invest(Ctx c, CapitalRules r, CapitalState s, String account, String fundId, long amount) {
        BigFund f = get(fundId);
        if (f == null) return Result.no(Refusal.NOT_FOUND);
        if (!accepts(r, s, f, c.day())) return Result.no(f.kind == Kind.INFRA ? Refusal.LATER : Refusal.CLOSED);
        if (amount < minimum(r, f.kind) && !(f.kind == Kind.INFRA && amount > 0 && amount == s.infra.missing(c, f))) return Result.no(Refusal.AMOUNT);
        if (Capital.balance(c, account) < amount) return Result.no(Refusal.FUNDS);
        return Result.ok(put(c, s, f, account, amount));
    }

    /** Vloží peniaze a vydá podiely; do rozostavaného projektu nepustí viac, než mu chýba. */
    private long put(Ctx c, CapitalState s, BigFund f, String account, long amount) {
        if (f.kind == Kind.INFRA) amount = Math.min(amount, s.infra.missing(c, f));
        if (amount <= 0) return 0;
        long book = book(c, s, f);
        if (!c.pay(TxType.FUND_INVEST, account, f.account(), amount, f.id)) return 0;
        long units = f.units <= 0 || book <= 0 ? amount * 100 : Math.max(1, (long) ((double) amount * f.units / book));
        Holder h = f.holders.computeIfAbsent(account, k -> new Holder());
        h.units += units;
        h.paid += amount;
        f.units += units;
        if (f.top == 0) f.top = perThousand(c, s, f);
        return amount;
    }

    long perThousand(Ctx c, CapitalState s, BigFund f) { return f.units <= 0 ? 0 : (long) ((double) book(c, s, f) * 100_000 / f.units); }

    /** Poplatok, ktorý by klient dnes zaplatil za výber (bázické body). */
    public static int exitFee(CapitalRules r, BigFund f, long day) {
        return switch (f.kind) { case EQUITY -> r.earlyFeeBps(); case HEDGE -> day % WINDOW == 0 ? 0 : HEDGE_FEE; case INFRA -> INFRA_FEE; };
    }

    /** Vyberie celý podiel; platí sa len z peňazí, ktoré fond práve nemá viazané. */
    public Result redeem(Ctx c, CapitalRules r, CapitalState s, String account, String fundId) {
        BigFund f = get(fundId);
        Holder h = f == null ? null : f.holders.get(account);
        if (h == null || f.closed) return Result.no(Refusal.NOT_FOUND);
        long value = value(c, s, f, h);
        if (value <= 0) return Result.no(Refusal.AMOUNT);
        if (cash(c, f) < value) return Result.no(Refusal.FUND_FUNDS);
        long fee = value * exitFee(r, f, c.day()) / 10_000;
        c.pay(TxType.FUND_REDEEM, f.account(), account, value - fee, f.id);
        c.pay(TxType.FUND_FEE, f.account(), manager(c, f), fee, f.id);
        f.units -= h.units;
        f.holders.remove(account);
        return Result.ok(value - fee);
    }

    /** Poplatky idú spoločnosti, a keď už nejestvuje, mestu. */
    static String manager(Ctx c, BigFund f) { return Capital.active(c, f.company) ? Company.accountId(f.company) : c.cityTreasury(); }

    /** Podiel spoločnosti z výnosu nad najvyššou hodnotou, akú fond kedy mal. */
    void performance(Ctx c, CapitalState s, BigFund f) {
        long now = perThousand(c, s, f);
        if (now <= f.top || f.units <= 0) return;
        long gain = (long) ((double) (now - f.top) * f.units / 100_000);
        long fee = Math.min(cash(c, f), gain * f.perfBps / 10_000);
        if (fee > 0) c.pay(TxType.FUND_FEE, f.account(), manager(c, f), fee, f.id);
        f.top = Math.max(f.top, perThousand(c, s, f));
    }

    /** Rozdelí sumu z účtu fondu medzi podielnikov podľa podielu. */
    static long distribute(Ctx c, BigFund f, long amount) {
        long left = Math.min(amount, Capital.balance(c, f.account())), all = left, paid = 0;
        long units = f.units;
        for (Map.Entry<String, Holder> e : f.holders.entrySet()) {
            Holder h = e.getValue();
            long part = units <= 0 ? 0 : (long) ((double) left * h.units / units);
            left -= part;
            units -= h.units;
            if (part > 0 && c.pay(TxType.FUND_REDEEM, f.account(), e.getKey(), part, f.id)) {
                h.back += part;
                paid += part;
            }
        }
        return Math.min(paid, all);
    }

    // ---------------------------------------------------------------- denná dávka

    void onNewDay(Ctx c, CapitalRules r, CapitalState s) {
        for (BigFund f : funds) {
            if (f.closed) {
                // Peniaze, ktoré dorazia po rozpustení (vymožený úver), patria podielnikom.
                long late = Capital.balance(c, f.account());
                if (late > 0) distribute(c, f, late);
                continue;
            }
            if (!Capital.active(c, f.company) && f.kind != Kind.INFRA && f.ends != c.day()) f.ends = c.day(); // zrušená spoločnosť: fond sa rozpustí
            if (accepts(r, s, f, c.day())) clients(c, r, s, f);
            if (c.day() % 7 == 0) {
                long fee = Math.min(cash(c, f), book(c, s, f) * f.manageBps / 10_000 / 4);
                // Rozostavaný projekt poplatok neplatí, aby zbierka nešla dozadu.
                if (fee > 0 && f.kind != Kind.INFRA) c.pay(TxType.FUND_FEE, f.account(), manager(c, f), fee, f.id);
            }
            if (f.ends >= 0 && c.day() >= f.ends) finish(c, s, f);
        }
        while (funds.size() > 60 && funds.getFirst().closed) funds.removeFirst();
    }

    /** Domácnosti vkladajú podľa dôvery v spoločnosť a povahy; do private equity aj strední a chudobní. */
    private void clients(Ctx c, CapitalRules r, CapitalState s, BigFund f) {
        long room = f.kind == Kind.INFRA ? s.infra.missing(c, f) : sk.realms.economy.core.PriceLevel.live(MAX_ASSETS) - book(c, s, f);
        for (HouseholdGroup g : c.npc().groups()) {
            if (f.kind != Kind.EQUITY && g.householdClass() != HouseholdClass.RICH) continue;
            if (room <= 0) return;
            double mood = trust(f.company) / 5_000.0 * (g.temperament() == Temperament.GREEDY ? 1.6 : g.temperament() == Temperament.CAUTIOUS ? 0.5 : 1);
            long want = Math.min(room, (long) (Capital.balance(c, g.accountId()) * 0.012 * mood * r.npcBps() / 10_000));
            // Domácnosť vkladá spoločne za viac rodín, minimum fondu preto platí na celý jej podiel.
            if (want < Math.min(300, minimum(r, f.kind))) continue;
            room -= put(c, s, f, g.accountId(), want / 10 * 10);
        }
        // V okne hedge fondu odchádzajú sklamaní klienti.
        if (f.kind == Kind.HEDGE && c.day() % WINDOW == 0 && f.results.size() >= 3 && f.results.stream().limit(3).allMatch(x -> x < 0) && !sk.realms.economy.api.Prestige.financeFirm(f.company)) {
            for (String a : List.copyOf(f.holders.keySet())) if (a.startsWith("household:") && c.random().nextInt(3) == 0) redeem(c, r, s, a, f.id);
        }
    }

    /** Koniec fondu: všetko sa predá a peniaze sa rozdelia. */
    private void finish(Ctx c, CapitalState s, BigFund f) {
        s.equity.sellAll(c, s, f);
        s.hedge.dissolve(c, f);
        s.lender.sellOff(c, f.account());
        long paid = f.paid();
        performance(c, s, f);
        long out = distribute(c, f, Capital.balance(c, f.account()));
        f.closed = true;
        f.note(c.day(), "ended", Words.money(paid), Words.money(out));
        if (paid > 0) trust(f.company, (int) Capital.clamp((out - paid) * 10_000.0 / paid, -3_000, 2_000));
        Capital.news(c, out >= paid ? "fund_gain" : "fund_loss", "exchange", 2, out >= paid ? 1 : -1,
                Words.text(c.companies().company(f.company).map(Company::name).orElse("?")), Words.whole(paid == 0 ? 0 : Math.abs(out - paid) * 10_000 / paid));
    }
}
