package sk.realms.economy.capital;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sk.realms.economy.capital.Capital.Refusal;
import sk.realms.economy.capital.Capital.Result;
import sk.realms.economy.capital.FundBook.BigFund;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.TxType;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.finance.TradeBook;
import sk.realms.economy.finance.TradeBook.City;
import sk.realms.economy.power.Words;

/**
 * Hedge fond: nákup v jednom cudzom meste a predaj v druhom (docs/economy/35). Predajnú cenu hráč pozná len zo správy, ktorá je niekoľko
 * dní stará; za koľko sa náklad naozaj predal, sa dozvie po príchode voza.
 */
public final class HedgeBook {
    public static final int ROAD_DAYS = 3, KEEP = 8;
    public static final int[] SHARES = {10, 25, 50};

    /** Správa o cene: nákup platí dnes, predajná cena pochádza z dňa správy. */
    public record Offer(String good, int from, int to, long buy, long sell, int age, long depth) {
    }

    public static final class Trip {
        public long id;
        public String fund = "";
        public String good = "";
        public long units;
        public int from;
        public int to;
        public long paid;
        /** Cena za kus podľa správy, na ktorú sa fond spoliehal. */
        public long hoped;
        public long departed;
        public long arrives;
        /** Čo ostalo po poplatkoch; −1 = na ceste. */
        public long got = -1;
        public long price;
    }

    public long nextId = 1;
    public List<Trip> trips = new ArrayList<>();
    /** Ceny posledných dní: {@code mesto:tovar} → najnovšia na konci. */
    public Map<String, List<Long>> past = new LinkedHashMap<>();
    /** Deň poslednej správy o tovare. */
    public Map<String, Long> news = new LinkedHashMap<>();

    long cost(BigFund f) { return trips.stream().filter(t -> t.got < 0 && t.fund.equals(f.id)).mapToLong(t -> t.paid).sum(); }

    public List<Trip> of(String fund) { return trips.stream().filter(t -> t.fund.equals(fund)).toList(); }

    /** Cena pred {@code age} dňami. */
    private long then(City city, String good, int age) {
        List<Long> h = past.getOrDefault(city.ordinal() + ":" + good, List.of());
        return h.isEmpty() ? 0 : h.get(Math.max(0, h.size() - 1 - age));
    }

    /** Príležitosti v poradí katalógu: smer určuje správa, ktorú fond má. */
    public List<Offer> offers(Ctx c, TradeBook trade) {
        List<Offer> out = new ArrayList<>();
        for (MarketGood g : c.marketRules().goods()) {
            Offer o = offer(c, trade, g);
            if (o != null) out.add(o);
        }
        return out;
    }

    private Offer offer(Ctx c, TradeBook trade, MarketGood g) {
        if (!news.containsKey(g.id())) return null;
        int age = (int) Math.min(KEEP - 1, Math.max(0, c.day() - news.get(g.id())));
        long port = then(City.PORT, g.id(), age), high = then(City.HIGH, g.id(), age);
        if (port <= 0 || high <= 0) return null;
        City from = port < high ? City.PORT : City.HIGH, to = from == City.PORT ? City.HIGH : City.PORT;
        long buy = trade.price(c, from, g.id()), sell = Math.max(port, high);
        if (buy >= sell) return null;
        return new Offer(g.id(), from.ordinal(), to.ordinal(), buy, sell, age, depth(g));
    }

    /** Koľko kusov mesto za týždeň kúpi, kým cena citeľne nepadne. */
    static long depth(MarketGood g) { return Capital.round(g.targetStock() * 1.3, 10); }

    /** Koľko kusov sa kúpi za daný podiel fondu. */
    public long units(Ctx c, CapitalState s, TradeBook trade, BigFund f, Offer o, int pct) {
        long budget = Math.min(FundBook.cash(c, f), s.funds.book(c, s, f) * pct / 100);
        long n = Math.min(2_304, budget / Math.max(1, o.buy));
        while (n > 0 && trade.quote(c, City.values()[o.from], o.good, n, false, false, false).goods() > budget) n = n * 97 / 100 - (n < 40 ? 1 : 0);
        return Math.max(0, n);
    }

    public Result send(Ctx c, CapitalState s, TradeBook trade, BigFund f, String good, int pct) {
        if (f.closed) return Result.no(Refusal.CLOSED);
        Offer o = Capital.find(offers(c, trade), x -> x.good.equals(good));
        if (o == null) return Result.no(Refusal.NOT_FOUND);
        if (of(f.id).stream().filter(t -> t.got < 0).count() >= 6) return Result.no(Refusal.TOO_MANY);
        long n = units(c, s, trade, f, o, Math.max(SHARES[0], Math.min(SHARES[2], pct)));
        if (n <= 0) return Result.no(Refusal.FUND_FUNDS);
        City from = City.values()[o.from];
        long paid = trade.quote(c, from, good, n, false, false, false).goods();
        c.ledger().openCreditAccount(from.account(), "", "trade." + from.name().toLowerCase(java.util.Locale.ROOT), c.day());
        if (!c.pay(TxType.FOREIGN_TRADE, f.account(), from.account(), paid, good + " x" + n)) return Result.no(Refusal.FUND_FUNDS);
        trade.push(c, from, good, n, false);
        Trip t = new Trip();
        t.id = nextId++;
        t.fund = f.id;
        t.good = good;
        t.units = n;
        t.from = o.from;
        t.to = o.to;
        t.paid = paid;
        t.hoped = o.sell;
        t.departed = c.day();
        t.arrives = c.day() + ROAD_DAYS;
        trips.add(t);
        f.tradePct = pct;
        return Result.ok(paid);
    }

    void onNewDay(Ctx c, CapitalRules r, CapitalState s, TradeBook trade) {
        for (City city : City.values()) {
            for (MarketGood g : c.marketRules().goods()) {
                List<Long> h = past.computeIfAbsent(city.ordinal() + ":" + g.id(), k -> new ArrayList<>());
                h.add(trade.price(c, city, g.id()));
                while (h.size() > KEEP) h.removeFirst();
            }
        }
        for (MarketGood g : c.marketRules().goods()) {
            long last = news.getOrDefault(g.id(), -1L);
            // Prvé správy nedorazia naraz, ďalšie chodia raz za pár dní.
            if (last < 0) news.put(g.id(), c.day() - c.random().nextInt(4));
            else if (c.day() - last >= 6 || c.random().nextInt(100) < 30) news.put(g.id(), c.day());
        }
        for (Trip t : trips) if (t.got < 0 && c.day() >= t.arrives) arrive(c, r, s, trade, t);
        trips.removeIf(t -> t.got >= 0 && t.arrives + 28 < c.day());
    }

    private void arrive(Ctx c, CapitalRules r, CapitalState s, TradeBook trade, Trip t) {
        City to = City.values()[t.to];
        BigFund f = s.funds.get(t.fund);
        long money = trade.quote(c, to, t.good, t.units, true, false, false).goods();
        c.ledger().openCreditAccount(to.account(), "", "trade." + to.name().toLowerCase(java.util.Locale.ROOT), c.day());
        t.got = 0;
        if (f == null || !c.pay(TxType.FOREIGN_TRADE, to.account(), f.account(), money, t.good + " x" + t.units)) return;
        long fee = Capital.ceil(money * r.tradeFeeBps(), 10_000), carrier = fee * 4 / 5;
        Capital.give(c, Capital.WORKERS, f.account(), carrier, TxType.FREIGHT, "trip " + t.id);
        c.pay(TxType.FEE, f.account(), "bank:" + sk.realms.economy.core.CommercialBank.CITY_BANK, fee - carrier, "trip " + t.id);
        trade.push(c, to, t.good, t.units, true);
        t.got = money - fee;
        t.price = Math.max(1, Math.round(money / (double) t.units));
        long result = t.got - t.paid;
        f.results.addFirst(result);
        while (f.results.size() > 12) f.results.removeLast();
        f.note(c.day(), result >= 0 ? "trade_gain" : "trade_loss", Words.item(t.good), Words.money(t.paid), Words.money(t.got));
        s.funds.trust(f.company, (int) Capital.clamp(result * 2_000.0 / Math.max(1, t.paid), -300, 200));
        s.funds.performance(c, s, f);
    }

    /** Spoločnosť zanikla: náklad na ceste sa predá za nákupnú cenu kupcom v prístave. */
    void dissolve(Ctx c, BigFund f) {
        for (Trip t : trips) {
            if (t.got >= 0 || !t.fund.equals(f.id)) continue;
            c.pay(TxType.FOREIGN_TRADE, City.values()[t.to].account(), f.account(), c.ledger().hasAccount(City.values()[t.to].account()) ? t.paid : 0, "trip " + t.id);
            t.got = t.paid;
        }
    }
}
