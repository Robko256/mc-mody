package sk.realms.economy.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Mestský trh a trhovisko (Fáza 1, míľnik 3; docs/economy/05 a 17, bod 2). Bez závislosti na Minecrafte.
 *
 * <ul>
 *   <li><b>Mesto</b> je vždy prítomná protistrana: predáva zo svojej zásoby (cena {@link #ask}) a vykupuje do nej
 *       ({@link #bid}). Cena sa mení podľa zásoby; zásobu denne míňajú obyvatelia (spotreba) a dopĺňajú okolití NPC výrobcovia.</li>
 *   <li><b>Trhovisko</b>: hráči (neskôr NPC firmy a domácnosti) zadávajú okamžité a limitné objednávky. Okamžitá objednávka
 *       sa spáruje s najlepšou ponukou (trhovisko alebo mesto, lepšia cena vyhráva); limitná čaká v knihe objednávok.
 *       Peniaze kúpnej objednávky sú zablokované na účte {@link #ESCROW}, tovar predajnej v objednávke.</li>
 *   <li><b>Sklad trhoviska</b>: kúpený tovar čaká v sklade (dátový záznam), odkiaľ sa vyzdvihne alebo znovu predá.</li>
 *   <li><b>História</b>: raz za herný deň sa zapíše stredná cena, objem a najväčší objem jedného obchodníka
 *       ({@link DayStat}) – pre cenník s grafom, košík inflácie CB a neskôr zmiešaný fond (docs/economy/22).</li>
 * </ul>
 *
 * <p>Ceny sú v stotinách eura za kus (vždy celé eurá); do knihy ide vždy celá suma v eurách (kúpa nahor, predaj nadol).
 * Mesto platí výkup zo svojho rozpočtu ({@link #TREASURY}); keď nestačí, požičia si od CB (nové peniaze, s limitom).
 * Volá sa len zo serverového vlákna.</p>
 *
 * <p><b>Rozhranie pre ďalšie moduly</b> (NPC domácnosti, firmy, fondy): {@link #ask}, {@link #bid}, {@link #mid},
 * {@link #quoteBuy}, {@link #quoteSell}, {@link #buyNow}, {@link #sellNow}, {@link #placeOrder}, {@link #cancel},
 * {@link #addToWarehouse}, {@link #takeFromWarehouse}, {@link #referencePrice}, {@link #history}, {@link #basketIndexBps}.
 * Účastník je dvojica {@code owner} (ľubovoľné stabilné ID, napr. UUID hráča alebo {@code npc:household:...})
 * a {@code account} (účet v knihe, z ktorého platí a na ktorý dostáva peniaze).</p>
 */
public final class CityMarket {
    /** Pokladnica mesta {@code city:<mesto>} (rovnaký účet používajú firmy – poplatky registra): výnos z predaja, poplatky trhoviska; platí výkup. */
    public static final String TREASURY = "city:city";
    /** Zablokované peniaze kúpnych objednávok na trhovisku. */
    public static final String ESCROW = "city:city:market_escrow";
    /** Najviac kusov v jednej objednávke (36 stackov). */
    public static final long MAX_UNITS = 36L * 64;
    /** Najvyššia cena za kus (stotiny eura). */
    public static final long MAX_PRICE = 100_000_000L;
    /** Jedno euro v stotinách; všetky ceny trhu sú jeho násobky. */
    public static final long EURO = 100;
    /** Najmenej dní histórie, ktoré sa uchovajú aj pri menšom nastavení (7-dňový priemer pre fondy). */
    private static final int MIN_HISTORY = 8;

    public enum Side { BUY, SELL }

    /** Prostredie jednej operácie (kniha, denník, CB, pravidlá, čas, trhovisko, pri ktorom účastník stojí). */
    public record Ctx(Ledger ledger, EventJournal events, CentralBank cb, MarketRules rules, long day, long time, Venue venue) {
        public Ctx(Ledger ledger, EventJournal events, CentralBank cb, MarketRules rules, long day, long time) {
            this(ledger, events, cb, rules, day, time, Venue.CITY);
        }

        public Ctx at(Venue v) { return new Ctx(ledger, events, cb, rules, day, time, v); }
    }

    /**
     * Trhovisko, kde sa predáva: účet, ktorému patrí poplatok z predaja, a jeho sadzba. Kniha objednávok je jedna pre celé
     * mesto; poplatok platí predávajúci tam, kde predaj zadal.
     */
    public record Venue(String account, int feeBps) {
        /** Mestské trhovisko: poplatok podľa pravidiel mesta do jeho pokladnice. */
        public static final Venue CITY = new Venue("", 0);

        public boolean city() { return account.isEmpty(); }

        long fee(MarketRules r, long amount) { return city() ? r.fee(amount) : amount * feeBps / 10_000; }

        /** Kto poplatok dostane; ak trhovisko medzitým zaniklo, mesto. */
        String payee(Ledger ledger) { return city() || !ledger.hasAccount(account) ? TREASURY : account; }
    }

    /** Objednávka na trhovisku. {@code settled} = koľko eur sa z nej už vyrovnalo (presné zaokrúhlenie po častiach). */
    public static final class Order {
        private final long id;
        private final String owner;
        private final String account;
        private final String good;
        private final Side side;
        private final long price;
        private final long qty;
        private final long day;
        private long filled;
        private long settled;
        /** Trhovisko, na ktorom objednávka vznikla; jemu patrí poplatok z predaja. */
        private final Venue venue;

        public Order(long id, String owner, String account, String good, Side side, long price, long qty, long day, long filled, long settled) {
            this(id, owner, account, good, side, price, qty, day, filled, settled, Venue.CITY);
        }

        public Order(long id, String owner, String account, String good, Side side, long price, long qty, long day, long filled, long settled, Venue venue) {
            this.venue = venue;
            this.id = id;
            this.owner = owner;
            this.account = account;
            this.good = good;
            this.side = side;
            this.price = price;
            this.qty = qty;
            this.day = day;
            this.filled = filled;
            this.settled = settled;
        }

        public Venue venue() { return venue; }
        public long id() { return id; }
        public String owner() { return owner; }
        public String account() { return account; }
        public String good() { return good; }
        public Side side() { return side; }
        /** Limitná cena za kus (stotiny eura). */
        public long price() { return price; }
        public long qty() { return qty; }
        public long day() { return day; }
        public long filled() { return filled; }
        public long settled() { return settled; }
        public long remaining() { return qty - filled; }

        /** Suma v eurách za ďalších {@code units} kusov: rozdiel kumulatívnych súm zaokrúhlených nahor (súčet sedí presne). */
        long costOf(long units) {
            return ceilDiv(Math.multiplyExact(filled + units, price), 100) - settled;
        }

        /** Koľko peňazí ešte leží v zábezpeke kúpnej objednávky. */
        public long escrowLeft() { return Math.max(0, escrowTotal() - settled); }

        /** Zábezpeka celej objednávky v eurách. */
        long escrowTotal() {
            return ceilDiv(Math.multiplyExact(qty, price), 100);
        }
    }

    /** Denný záznam tovaru: stredná cena mesta, objem obchodov a najväčší objem jedného obchodníka (ochrana fondov). */
    public record DayStat(long day, long mid, long volume, long topTrader) {
    }

    /** Výsledok operácie. Pri {@code reason != NONE} sa nič nezmenilo, okrem čiastočne vykonaných obchodov ({@code units > 0}). */
    public record Result(TxResult.Reject reason, long units, long amount, long rested, long orderId) {
        public boolean ok() { return reason == TxResult.Reject.NONE; }

        static Result fail(TxResult.Reject reason) { return new Result(reason, 0, 0, 0, 0); }
    }

    /** Ponuka bez zmeny stavu: koľko kusov a za koľko eur. */
    public record Quote(long units, long amount) {
    }

    /** Úroveň knihy objednávok (cena a súčet kusov). */
    public record Level(long price, long qty) {
    }

    private final Map<String, Long> stock = new LinkedHashMap<>();
    private final List<Order> orders = new ArrayList<>();
    private final Map<String, Map<String, Long>> warehouse = new LinkedHashMap<>();
    private final Map<String, ArrayDeque<DayStat>> history = new LinkedHashMap<>();
    private final Map<String, Long> volumeToday = new HashMap<>();
    private final Map<String, Map<String, Long>> traderToday = new HashMap<>();
    private long nextOrderId = 1;
    private Supply supply = Supply.USUAL;
    /** Najväčší obchodník uzavretého dňa podľa tovaru (len do ďalšej dávky, neukladá sa). */
    private final Map<String, String> topTrader = new HashMap<>();

    /** Zmena zásobovania jedného tovaru: násobok dodávky a spotreby a jednorazová zmena v podiele cieľovej zásoby. */
    public record Change(double supply, double demand, double shock) {
        public static final Change NONE = new Change(1, 1, 0);
    }

    /** Udalosti na trhu (míľnik 3) menia zásobu tovaru. */
    public interface Supply {
        Supply USUAL = (good, day) -> Change.NONE;

        Change at(String good, long day);
    }

    public void setSupply(Supply s) { supply = s == null ? Supply.USUAL : s; }

    public String topTrader(String good) { return topTrader.getOrDefault(good, ""); }

    /** Tovar dodaný mestu mimo trhu (dodávka vopred) alebo vydaný z jeho skladu; vráti, koľko sa naozaj presunulo. */
    public long moveCityStock(String good, long units) {
        long have = stockOf(good);
        long moved = units >= 0 ? units : -Math.min(have, -units);
        stock.put(good, have + moved);
        return moved;
    }

    // ---------------------------------------------------------------- stav a obnova

    /** Otvorí účty mesta a doplní zásobu nových tovarov z katalógu (pri novom svete alebo zmene configu). */
    public void ensure(Ledger ledger, MarketRules rules, long day) {
        ledger.openAccount(TREASURY, AccountKind.CITY, "", "city.treasury", day);
        ledger.openAccount(ESCROW, AccountKind.CITY, "", "city.market_escrow", day);
        for (MarketGood g : rules.goods()) stock.computeIfAbsent(g.id(), id -> equilibrium(g, rules));
        useCatalog(rules);
    }

    /** Zásoba, pri ktorej sa denná spotreba a dodávka NPC vyrovnajú (bez hráčov). */
    public static long equilibrium(MarketGood g, MarketRules r) {
        if (r.reversionPct() <= 0) return g.targetStock();
        long gap = g.dailyConsumption() * (100 - r.npcSupplyPct()) / r.reversionPct();
        return Math.max(g.targetStock() / 4, g.targetStock() - gap);
    }

    public void restore(Map<String, Long> savedStock, List<Order> savedOrders, Map<String, Map<String, Long>> savedWarehouse,
                        Map<String, List<DayStat>> savedHistory, Map<String, Long> savedVolume, Map<String, Map<String, Long>> savedTraders,
                        long nextId) {
        stock.clear();
        stock.putAll(savedStock);
        orders.clear();
        orders.addAll(savedOrders);
        warehouse.clear();
        savedWarehouse.forEach((k, v) -> warehouse.put(k, new LinkedHashMap<>(v)));
        history.clear();
        savedHistory.forEach((k, v) -> history.put(k, new ArrayDeque<>(v)));
        volumeToday.clear();
        volumeToday.putAll(savedVolume);
        traderToday.clear();
        savedTraders.forEach((k, v) -> traderToday.put(k, new HashMap<>(v)));
        long max = 0;
        for (Order o : orders) max = Math.max(max, o.id());
        nextOrderId = Math.max(nextId, max + 1);
    }

    public Map<String, Long> stock() { return stock; }
    public List<Order> orders() { return orders; }
    public Map<String, Map<String, Long>> warehouse() { return warehouse; }
    public Map<String, ArrayDeque<DayStat>> historyAll() { return history; }
    public Map<String, Long> volumeToday() { return volumeToday; }
    public Map<String, Map<String, Long>> traderToday() { return traderToday; }
    public long nextOrderId() { return nextOrderId; }

    public long stockOf(String good) { return stock.getOrDefault(good, 0L); }

    // ---------------------------------------------------------------- ceny mesta

    /** Stredná cena kusu pri zásobe {@code s} (stotiny eura). */
    public static long midAt(MarketGood g, long s, MarketRules r) {
        double ratio = g.targetStock() / (double) Math.max(1, s);
        double f = Math.pow(ratio, r.elasticityPct() / 100.0);
        f = Math.max(r.minFactorPct() / 100.0, Math.min(r.maxFactorPct() / 100.0, f));
        // Ceny sú vždy celé eurá (zakladateľ 21.12.: „nikde nemať centy“); vnútorne v stotinách kvôli kompatibilite.
        return Math.max(EURO, Math.round(g.basePrice() * f / EURO) * EURO);
    }

    /** Polovica rozpätia mesta v celých eurách (pri lacnom tovare môže byť 0 – mesto predáva aj kupuje za strednú cenu). */
    private static long halfSpread(long mid, MarketRules r) {
        return Math.round(mid / (double) EURO * r.spreadBps() / 10_000.0) * EURO;
    }

    /** Za koľko mesto predá kus pri zásobe {@code s} (celé eurá); 0 = mesto nemá čo predať. */
    public static long askAt(MarketGood g, long s, MarketRules r) {
        if (s <= 0) return 0;
        long mid = midAt(g, s, r);
        return mid + halfSpread(mid, r);
    }

    /** Za koľko mesto vykúpi kus pri zásobe {@code s} (celé eurá); 0 = mesto už nekupuje (sklad plný). */
    public static long bidAt(MarketGood g, long s, MarketRules r) {
        if (s >= g.targetStock() * r.maxStockPct() / 100) return 0;
        long mid = midAt(g, s, r);
        return Math.max(EURO, mid - halfSpread(mid, r));
    }

    /**
     * Koľko mesto zaplatí za kus, ktorý príde pri zásobe {@code s}: cena po obchode, nie pred ním. Nákup kusu zo zásoby
     * {@code s + 1} stojí {@code askAt(s + 1)}, takže nákup a hneď spätný predaj nikdy nezarobí, ani keď má lacný tovar nulové rozpätie.
     */
    static long payAt(MarketGood g, long s, MarketRules r) {
        long now = bidAt(g, s, r);
        if (now == 0) return 0;
        long midAfter = midAt(g, s + 1, r);
        return Math.min(now, Math.max(EURO, midAfter - halfSpread(midAfter, r)));
    }

    public long mid(String good, MarketRules r) {
        MarketGood g = r.good(good);
        return g == null ? 0 : midAt(g, stockOf(good), r);
    }

    public long ask(String good, MarketRules r) {
        MarketGood g = r.good(good);
        return g == null ? 0 : askAt(g, stockOf(good), r);
    }

    public long bid(String good, MarketRules r) {
        MarketGood g = r.good(good);
        return g == null ? 0 : bidAt(g, stockOf(good), r);
    }

    /** Úroveň zásoby mesta: 0 nedostatok, 1 málo, 2 dosť, 3 prebytok. */
    public int stockLevel(String good, MarketRules r) {
        MarketGood g = r.good(good);
        if (g == null) return 0;
        long pct = stockOf(good) * 100 / g.targetStock();
        return pct < 50 ? 0 : pct < 90 ? 1 : pct <= 150 ? 2 : 3;
    }

    // ---------------------------------------------------------------- kniha objednávok

    private Order bestOpposite(String good, Side takerSide, String excludeOwner) {
        Order best = null;
        for (Order o : orders) {
            if (!o.good.equals(good) || o.side == takerSide || o.owner.equals(excludeOwner)) continue;
            if (best == null
                    || (o.side == Side.SELL && o.price < best.price)
                    || (o.side == Side.BUY && o.price > best.price)) {
                best = o;
            }
        }
        return best;
    }

    /** Najlepšie úrovne knihy pre tovar: predajné od najlacnejšej, kúpne od najdrahšej. */
    public List<Level> depth(String good, Side side, int max) {
        Map<Long, Long> levels = new LinkedHashMap<>();
        orders.stream().filter(o -> o.good.equals(good) && o.side == side)
                .sorted(side == Side.SELL ? Comparator.comparingLong(Order::price) : Comparator.comparingLong(Order::price).reversed())
                .forEach(o -> levels.merge(o.price, o.remaining(), Long::sum));
        List<Level> out = new ArrayList<>();
        for (Map.Entry<Long, Long> e : levels.entrySet()) {
            if (out.size() >= max) break;
            out.add(new Level(e.getKey(), e.getValue()));
        }
        return out;
    }

    public List<Order> ordersOf(String owner) {
        return orders.stream().filter(o -> o.owner.equals(owner)).toList();
    }

    // ---------------------------------------------------------------- sklad trhoviska

    public long warehouseOf(String owner, String good) {
        Map<String, Long> m = warehouse.get(owner);
        return m == null ? 0 : m.getOrDefault(good, 0L);
    }

    public Map<String, Long> warehouseOf(String owner) {
        return warehouse.getOrDefault(owner, Map.of());
    }

    /** Uloží tovar do skladu (volajúci zničil predmety v tom istom kroku). */
    public void addToWarehouse(String owner, String good, long units) {
        if (units <= 0) return;
        warehouse.computeIfAbsent(owner, k -> new LinkedHashMap<>()).merge(good, units, Long::sum);
    }

    /** Vyberie najviac {@code units} kusov zo skladu; vráti, koľko sa vybralo (volajúci vydá predmety). */
    public long takeFromWarehouse(String owner, String good, long units) {
        Map<String, Long> m = warehouse.get(owner);
        if (m == null || units <= 0) return 0;
        long have = m.getOrDefault(good, 0L);
        long take = Math.min(have, units);
        if (take == have) m.remove(good); else m.put(good, have - take);
        if (m.isEmpty()) warehouse.remove(owner);
        return take;
    }

    // ---------------------------------------------------------------- ponuky bez zmeny stavu

    /** Koľko by stál nákup {@code units} kusov od mesta (bez trhoviska). */
    public Quote quoteBuy(String good, long units, MarketRules r) {
        MarketGood g = r.good(good);
        if (g == null || units <= 0) return new Quote(0, 0);
        long s = stockOf(good);
        long total = 0;
        long n = 0;
        while (n < units && s - n > 0) total += askAt(g, s - n++, r);
        return new Quote(n, ceilDiv(total, 100));
    }

    /** Koľko by mesto zaplatilo za {@code units} kusov (bez trhoviska, bez ohľadu na rozpočet mesta). */
    public Quote quoteSell(String good, long units, MarketRules r) {
        MarketGood g = r.good(good);
        if (g == null || units <= 0) return new Quote(0, 0);
        long s = stockOf(good);
        long total = 0;
        long n = 0;
        while (n < units) {
            long b = payAt(g, s + n, r);
            if (b == 0) break;
            total += b;
            n++;
        }
        return new Quote(n, total / 100);
    }

    // ---------------------------------------------------------------- obchody

    /**
     * Okamžitý nákup: spáruje sa s najlacnejšou ponukou (predajná objednávka iného účastníka alebo mesto), najviac za
     * {@code limit} za kus (stotiny; {@link Long#MAX_VALUE} = bez limitu). Tovar ide do skladu kupujúceho.
     */
    public Result buyNow(Ctx c, String owner, String account, String good, long units, long limit) {
        MarketGood g = c.rules().good(good);
        if (g == null || Tuning.get("ban|" + good, 0) != 0) return Result.fail(TxResult.Reject.NOT_ACCEPTED);
        if (units <= 0 || units > MAX_UNITS || limit <= 0) return Result.fail(TxResult.Reject.NON_POSITIVE_AMOUNT);
        if (!c.ledger().hasAccount(account)) return Result.fail(TxResult.Reject.UNKNOWN_ACCOUNT);
        long left = units;
        long spent = 0;
        boolean poor = false;
        while (left > 0) {
            Order best = bestOpposite(good, Side.BUY, owner);
            if (best != null && best.price > limit) best = null;
            long s = stockOf(good);
            long cityAsk = askAt(g, s, c.rules());
            boolean city = cityAsk > 0 && cityAsk <= limit;
            if (best != null && (!city || best.price <= cityAsk)) {
                long bal = c.ledger().balance(account);
                long maxCum = (bal + best.settled) * 100 / best.price;
                long f = Math.min(Math.min(left, best.remaining()), maxCum - best.filled);
                if (f <= 0) { poor = true; break; }
                long amount = best.costOf(f);
                long fee = best.venue.fee(c.rules(), amount);
                List<Leg> legs = new ArrayList<>();
                if (amount > 0) legs.add(new Leg(account, best.account, amount));
                if (fee > 0) legs.add(new Leg(best.account, best.venue.payee(c.ledger()), fee));
                if (!legs.isEmpty()) {
                    TxResult tx = c.ledger().post(TxType.MARKET_TRADE, legs, good + " x" + f, null, c.day(), c.time());
                    if (!tx.ok()) { poor = true; break; }
                }
                best.filled += f;
                best.settled += amount;
                addToWarehouse(owner, good, f);
                trade(good, owner, best.owner, f);
                sold(best.venue, amount, fee);
                if (best.remaining() == 0) orders.remove(best);
                left -= f;
                spent += amount;
            } else if (city) {
                long bal = c.ledger().balance(account);
                long total = 0;
                long n = 0;
                while (n < left && s - n > 0) {
                    long a = askAt(g, s - n, c.rules());
                    if (a > limit || (best != null && a > best.price)) break;
                    if (ceilDiv(total + a, 100) > bal) { poor = true; break; }
                    total += a;
                    n++;
                }
                if (n == 0) break;
                long amount = ceilDiv(total, 100);
                TxResult tx = c.ledger().transfer(TxType.MARKET_TRADE, account, TREASURY, amount, good + " x" + n, null, c.day(), c.time());
                if (!tx.ok()) { poor = true; break; }
                stock.put(good, s - n);
                addToWarehouse(owner, good, n);
                trade(good, owner, "city", n);
                left -= n;
                spent += amount;
                if (poor) break;
            } else {
                break;
            }
        }
        long bought = units - left;
        if (bought == 0) return Result.fail(poor ? TxResult.Reject.INSUFFICIENT_FUNDS : TxResult.Reject.NO_OFFER);
        return new Result(TxResult.Reject.NONE, bought, spent, 0, 0);
    }

    /**
     * Okamžitý predaj zo skladu predávajúceho: spáruje sa s najvyššou kúpnou ponukou (objednávka iného účastníka alebo
     * výkup mesta), najmenej za {@code limit} za kus (0 = bez limitu). Poplatok trhoviska platí predávajúci (len medzi účastníkmi).
     */
    public Result sellNow(Ctx c, String owner, String account, String good, long units, long limit) {
        MarketGood g = c.rules().good(good);
        if (g == null || Tuning.get("ban|" + good, 0) != 0) return Result.fail(TxResult.Reject.NOT_ACCEPTED);
        if (units <= 0 || units > MAX_UNITS || limit < 0) return Result.fail(TxResult.Reject.NON_POSITIVE_AMOUNT);
        if (!c.ledger().hasAccount(account)) return Result.fail(TxResult.Reject.UNKNOWN_ACCOUNT);
        if (warehouseOf(owner, good) < units) return Result.fail(TxResult.Reject.NO_GOODS);
        long left = units;
        long earned = 0;
        boolean cityBroke = false;
        while (left > 0) {
            Order best = bestOpposite(good, Side.SELL, owner);
            if (best != null && best.price < limit) best = null;
            long s = stockOf(good);
            long cityBid = payAt(g, s, c.rules());
            boolean city = cityBid > 0 && cityBid >= limit;
            if (best != null && (!city || best.price >= cityBid)) {
                long f = Math.min(left, best.remaining());
                long amount = best.costOf(f);
                long fee = c.venue().fee(c.rules(), amount);
                List<Leg> legs = new ArrayList<>();
                if (amount > 0) legs.add(new Leg(ESCROW, account, amount));
                if (fee > 0) legs.add(new Leg(account, c.venue().payee(c.ledger()), fee));
                if (!legs.isEmpty()) {
                    TxResult tx = c.ledger().post(TxType.MARKET_TRADE, legs, good + " x" + f, null, c.day(), c.time());
                    if (!tx.ok()) break;
                }
                best.filled += f;
                best.settled += amount;
                takeFromWarehouse(owner, good, f);
                addToWarehouse(best.owner, good, f);
                trade(good, owner, best.owner, f);
                sold(c.venue(), amount, fee);
                if (best.remaining() == 0) orders.remove(best);
                left -= f;
                earned += amount - fee;
            } else if (city) {
                long total = 0;
                long n = 0;
                while (n < left) {
                    long b = payAt(g, s + n, c.rules());
                    if (b == 0 || b < limit || (best != null && b < best.price)) break;
                    if (!cityCanPay(c, (total + b) / 100)) { cityBroke = true; break; }
                    total += b;
                    n++;
                }
                if (n == 0) break;
                long amount = total / 100;
                if (amount > 0) {
                    if (!cityFund(c, amount)) { cityBroke = true; break; }
                    TxResult tx = c.ledger().transfer(TxType.MARKET_TRADE, TREASURY, account, amount, good + " x" + n, null, c.day(), c.time());
                    if (!tx.ok()) { cityBroke = true; break; }
                }
                stock.put(good, s + n);
                takeFromWarehouse(owner, good, n);
                trade(good, owner, "city", n);
                left -= n;
                earned += amount;
                if (cityBroke) break;
            } else {
                break;
            }
        }
        long sold = units - left;
        if (sold == 0) return Result.fail(cityBroke ? TxResult.Reject.CITY_NO_FUNDS : TxResult.Reject.NO_OFFER);
        return new Result(TxResult.Reject.NONE, sold, earned, 0, 0);
    }

    /**
     * Limitná objednávka: najprv sa vykoná, čo sa dá hneď (za limitnú cenu alebo lepšiu), zvyšok čaká v knihe.
     * Kúpna zablokuje peniaze ({@link #ESCROW}), predajná tovar zo skladu.
     */
    public Result placeOrder(Ctx c, String owner, String account, String good, Side side, long units, long price) {
        MarketGood g = c.rules().good(good);
        if (g == null || Tuning.get("ban|" + good, 0) != 0) return Result.fail(TxResult.Reject.NOT_ACCEPTED);
        price = price / EURO * EURO; // cena objednávky v celých eurách
        if (units <= 0 || units > MAX_UNITS || price <= 0 || price > MAX_PRICE) return Result.fail(TxResult.Reject.NON_POSITIVE_AMOUNT);
        if (!c.ledger().hasAccount(account)) return Result.fail(TxResult.Reject.UNKNOWN_ACCOUNT);
        if (ordersOf(owner).size() >= c.rules().maxOrders()) return Result.fail(TxResult.Reject.ORDER_LIMIT);
        Result now;
        if (side == Side.BUY) {
            if (c.ledger().balance(account) < ceilDiv(units * price, 100)) return Result.fail(TxResult.Reject.INSUFFICIENT_FUNDS);
            now = buyNow(c, owner, account, good, units, price);
        } else {
            if (warehouseOf(owner, good) < units) return Result.fail(TxResult.Reject.NO_GOODS);
            now = sellNow(c, owner, account, good, units, price);
        }
        long done = now.ok() ? now.units() : 0;
        long amount = now.ok() ? now.amount() : 0;
        long rest = units - done;
        if (rest <= 0) return new Result(TxResult.Reject.NONE, done, amount, 0, 0);
        Order order = new Order(nextOrderId, owner, account, good, side, price, rest, c.day(), 0, 0, c.venue());
        if (side == Side.BUY) {
            TxResult tx = c.ledger().transfer(TxType.MARKET_ESCROW, account, ESCROW, order.escrowTotal(), good + " #" + order.id(), null, c.day(), c.time());
            if (!tx.ok()) return new Result(done > 0 ? TxResult.Reject.NONE : tx.reason(), done, amount, 0, 0);
        } else {
            takeFromWarehouse(owner, good, rest);
        }
        nextOrderId++;
        orders.add(order);
        return new Result(TxResult.Reject.NONE, done, amount, rest, order.id());
    }

    /** Zruší objednávku: kúpnej vráti nevyužitú zábezpeku, predajnej vráti tovar do skladu. */
    public Result cancel(Ctx c, String owner, long orderId) {
        Order order = null;
        for (Order o : orders) if (o.id == orderId && o.owner.equals(owner)) order = o;
        if (order == null) return Result.fail(TxResult.Reject.NO_ORDER);
        long refund = 0;
        if (order.side == Side.BUY) {
            refund = order.escrowTotal() - order.settled;
            if (refund > 0) {
                TxResult tx = c.ledger().transfer(TxType.MARKET_ESCROW, ESCROW, order.account, refund, order.good + " #" + order.id, null, c.day(), c.time());
                if (!tx.ok()) return Result.fail(tx.reason());
            }
        } else {
            addToWarehouse(order.owner, order.good, order.remaining());
        }
        orders.remove(order);
        return new Result(TxResult.Reject.NONE, order.remaining(), refund, 0, order.id);
    }

    /** Predaj hráčov cez súkromné trhovisko od poslednej dávky: účet → {suma predaja, poplatok}. */
    /** Inflácia pre fondy, očistená o vplyv jedného hráča; bez napojenia bežná inflácia trhu. */
    private java.util.function.@org.jspecify.annotations.Nullable IntToLongFunction fundInflation;

    public void setFundInflation(java.util.function.IntToLongFunction f) { fundInflation = f; }

    public long fundInflationBps(int days) { return fundInflation == null ? inflationBps(days) : fundInflation.applyAsLong(days); }

    private final Map<String, long[]> venueSales = new HashMap<>();

    private void sold(Venue v, long amount, long fee) {
        if (v.city()) return;
        long[] t = venueSales.computeIfAbsent(v.account(), k -> new long[2]);
        t[0] += amount;
        t[1] += fee;
    }

    /** Vyberie súčty predaja trhoviska (volá sa raz za deň). */
    public long[] drainVenueSales(String account) {
        long[] t = venueSales.remove(account);
        return t == null ? new long[2] : t;
    }

    private void trade(String good, String a, String b, long units) {
        volumeToday.merge(good, units, Long::sum);
        Map<String, Long> t = traderToday.computeIfAbsent(good, k -> new HashMap<>());
        t.merge(a, units, Long::sum);
        if (!b.equals("city")) t.merge(b, units, Long::sum);
    }

    // ---------------------------------------------------------------- rozpočet mesta

    private boolean cityCanPay(Ctx c, long amount) {
        long debt = c.cb().loans().getOrDefault(TREASURY, 0L);
        return c.ledger().balance(TREASURY) + Math.max(0, c.rules().cityDebtLimit() - debt) >= amount;
    }

    /** Keď rozpočet nestačí, mesto si požičia od CB (do limitu dlhu) – nové peniaze vznikajú len cez CB. */
    private boolean cityFund(Ctx c, long amount) {
        long treasury = c.ledger().balance(TREASURY);
        if (treasury >= amount) return true;
        long debt = c.cb().loans().getOrDefault(TREASURY, 0L);
        long room = c.rules().cityDebtLimit() - debt;
        long borrow = Math.min(room, Math.max(amount - treasury, c.rules().cityBudget() - treasury));
        if (borrow < amount - treasury) return false;
        return c.cb().issueLoan(c.ledger(), c.events(), TREASURY, borrow, c.day(), c.time(), null).ok();
    }

    public long cityDebt(CentralBank cb) {
        return cb.loans().getOrDefault(TREASURY, 0L);
    }

    // ---------------------------------------------------------------- denná dávka

    /**
     * Nový herný deň: zápis histórie, spotreba a dodávka NPC, vypršané objednávky, splátka dlhu mesta a raz za obdobie úrok.
     * Zapíše verejný denný cenník ({@code market_daily}) pre nástenku a noviny.
     */
    public void onNewDay(Ctx c, int periodDays) {
        MarketRules r = c.rules();
        Map<String, String> data = new LinkedHashMap<>();
        for (MarketGood g : r.goods()) {
            long s = stockOf(g.id());
            long mid = midAt(g, s, r);
            Map<String, Long> traders = traderToday.getOrDefault(g.id(), Map.of());
            long top = traders.values().stream().mapToLong(Long::longValue).max().orElse(0);
            ArrayDeque<DayStat> h = history.computeIfAbsent(g.id(), k -> new ArrayDeque<>());
            h.addLast(new DayStat(c.day(), mid, volumeToday.getOrDefault(g.id(), 0L), top));
            while (h.size() > Math.max(MIN_HISTORY, r.historyDays())) h.removeFirst();
            data.put("mid:" + g.id(), Long.toString(mid));
            topTrader.put(g.id(), traders.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(""));
            // Spotreba obyvateľov a dodávka okolitých NPC výrobcov (zásoba sa pomaly vracia k cieľu); udalosti menia oboje.
            Change x = supply.at(g.id(), c.day());
            long start = Math.max(0, s + Math.round(g.targetStock() * x.shock()));
            long after = Math.max(0, start - Math.round(g.dailyConsumption() * x.demand()));
            long delivered = g.dailyConsumption() * r.npcSupplyPct() / 100 + Math.max(0, (g.targetStock() - after) * r.reversionPct() / 100);
            stock.put(g.id(), after + Math.round(delivered * x.supply()));
        }
        volumeToday.clear();
        traderToday.clear();
        c.events().record(c.day(), "market_daily", EventVisibility.PUBLIC, "", basketIndexBps(0), data);

        // Vypršané objednávky (zábezpeka a tovar späť).
        for (Order o : List.copyOf(orders)) {
            if (c.day() - o.day >= r.orderDays()) {
                cancel(c, o.owner, o.id);
                c.events().record(c.day(), "market_order_expired", EventVisibility.PRIVATE, o.account, o.remaining(), Map.of("good", o.good));
            }
        }

        // Rozpočet mesta: prebytok nad rozpočtom spláca dlh u CB, raz za obdobie úrok podľa základnej sadzby.
        long debt = cityDebt(c.cb());
        if (debt > 0 && c.day() % Math.max(1, periodDays) == 0) {
            long interest = debt * c.cb().baseRateBps() * periodDays / (10_000L * 365);
            long pay = Math.min(interest, c.ledger().balance(TREASURY));
            if (pay > 0) c.ledger().transfer(TxType.CB_INTEREST, TREASURY, Ledger.TREASURY, pay, "city", null, c.day(), c.time());
        }
        long surplus = c.ledger().balance(TREASURY) - r.cityBudget();
        if (debt > 0 && surplus > 0) c.cb().repayLoan(c.ledger(), c.events(), TREASURY, Math.min(debt, surplus), 0, c.day(), c.time(), null);
    }

    // ---------------------------------------------------------------- história (cenník, CB, fondy)

    public List<DayStat> history(String good) {
        ArrayDeque<DayStat> h = history.get(good);
        return h == null ? List.of() : List.copyOf(h);
    }

    /**
     * Referenčná cena tovaru: priemer strednej ceny za posledných {@code days} dní (7 = kĺzavý priemer pre zmiešaný fond,
     * docs/economy/22). Bez histórie aktuálna stredná cena.
     */
    public long referencePrice(String good, int days, MarketRules r) {
        ArrayDeque<DayStat> h = history.get(good);
        if (h == null || h.isEmpty() || days <= 0) return mid(good, r);
        long sum = 0;
        int n = 0;
        Iterator<DayStat> it = h.descendingIterator();
        while (it.hasNext() && n < days) {
            sum += it.next().mid();
            n++;
        }
        return Math.round(sum / (double) n);
    }

    /** Zmena strednej ceny tovaru za {@code days} dní v bázických bodoch (oproti histórii). */
    public long changeBps(String good, int days, MarketRules r) {
        List<DayStat> h = history(good);
        if (h.isEmpty()) return 0;
        long now = mid(good, r);
        DayStat then = h.get(Math.max(0, h.size() - days));
        return then.mid() == 0 ? 0 : (now - then.mid()) * 10_000 / then.mid();
    }

    /**
     * Index košíka cien (10 000 = všetky tovary za základnú cenu): priemer pomerov strednej ceny k základnej, {@code back} dní
     * dozadu podľa histórie (0 = posledný denný záznam).
     */
    public long basketIndexBps(int back) {
        long sum = 0;
        int n = 0;
        for (Map.Entry<String, ArrayDeque<DayStat>> e : history.entrySet()) {
            List<DayStat> h = List.copyOf(e.getValue());
            if (h.size() <= back) continue;
            DayStat st = h.get(h.size() - 1 - back);
            Long base = basePrices.get(e.getKey());
            if (base == null || base <= 0) continue;
            sum += st.mid() * 10_000 / base;
            n++;
        }
        return n == 0 ? 10_000 : sum / n;
    }

    /** Inflácia košíka za {@code days} dní v bázických bodoch (0, kým nie je dosť histórie). */
    public long inflationBps(int days) {
        int size = history.values().stream().mapToInt(ArrayDeque::size).max().orElse(0);
        int back = Math.min(days, size - 1);
        if (back <= 0) return 0;
        long now = basketIndexBps(0);
        long then = basketIndexBps(back);
        return then == 0 ? 0 : (now - then) * 10_000 / then;
    }

    private final Map<String, Long> basePrices = new HashMap<>();

    /** Základné ceny pre košík (z katalógu; volá sa pri každom spracovaní dňa). */
    public void useCatalog(MarketRules r) {
        basePrices.clear();
        for (MarketGood g : r.goods()) basePrices.put(g.id(), g.basePrice());
    }

    // ---------------------------------------------------------------- kontrola

    /** Súčet zábezpek otvorených kúpnych objednávok – musí sa rovnať zostatku {@link #ESCROW}. */
    public long escrowOwed() {
        long sum = 0;
        for (Order o : orders) if (o.side == Side.BUY) sum += o.escrowTotal() - o.settled;
        return sum;
    }

    static long ceilDiv(long a, long b) {
        return Math.floorDiv(a + b - 1, b);
    }
}
