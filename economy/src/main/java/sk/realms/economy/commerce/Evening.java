package sk.realms.economy.commerce;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import sk.realms.economy.commerce.ShopBook.Line;
import sk.realms.economy.commerce.ShopBook.Shop;
import sk.realms.economy.commerce.ShopBook.Today;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.Employment;
import sk.realms.economy.finance.Finance;

/**
 * Večerná karta (docs/economy/60): čo deň nechal, jedna vec, ktorú sa na ňom dá naučiť, a tri pokusy na zajtra. Čísla sú z dnešného
 * predaja, odhady z toho istého vzorca, akým ľudia nakupujú ({@link Forecast}). Len číta; zvolený pokus vykoná {@link #act}.
 */
public final class Evening {
    public enum Kind { STOCK, STAFF, PRICE, ADD, MATERIALS, EQUIPMENT, ADVERT, TERMINAL }

    public static final int IDEAS = 3;

    /** Dnešok jedného podniku. {@code item} = čo sa predávalo najviac, {@code cost} = čo stál jeden kus. */
    public record Day(String company, String name, String type, long revenue, long goods, long wages, long running, int items, String item, int sold,
                      long price, long cost, int came, int leftPrice, int leftStock, int leftQueue, int spoiled) {
        public long profit() { return revenue - goods - wages - running; }
    }

    /** Pokus na zajtra. {@code value} = nová cena, počet kusov alebo cena vybavenia; {@code gain} = odhad zisku navyše za deň. */
    public record Idea(Kind kind, String company, String name, String item, long value, long gain, int people) { }

    /** @param args doplnky vety podľa {@code PowerText}: {@code i:} tovar, {@code m:} peniaze, inak číslo */
    public record Lesson(String key, List<String> args) { }

    /** @param tried čo majiteľ skúsil včera, {@code null} = nič; {@code change} = o koľko je dnešok lepší než deň pred pokusom */
    public record Card(long day, List<Day> days, Lesson lesson, List<Idea> ideas, Idea tried, long change) {
        public long profit() { return days.stream().mapToLong(Day::profit).sum(); }
    }

    private Evening() {
    }

    public static Card of(Finance.Ctx c, CommerceRules r, ShopLive live, List<Shop> shops, Set<String> seen) {
        List<Day> days = new ArrayList<>();
        List<Idea> ideas = new ArrayList<>();
        Idea tried = null;
        long change = 0;
        for (Shop s : shops) {
            Company co = c.companies().company(s.company).orElse(null);
            if (co == null || !ShopBook.active(c, s) || s.lines.isEmpty()) continue;
            Day d = day(c, r, co, s);
            days.add(d);
            ideas(c, r, live, co, s, ideas);
            if (s.tried != null && s.triedDay < c.day()) {
                tried = s.tried;
                change = d.profit() - s.triedProfit;
            }
        }
        if (days.isEmpty()) return null;
        days.sort(Comparator.comparingLong(d -> -Math.abs(d.revenue)));
        ideas.sort(Comparator.comparingLong(i -> -i.gain));
        List<Idea> best = new ArrayList<>();
        // Tri rôzne veci, nie trikrát to isté pre iný tovar.
        long worth = Math.max(5, days.stream().mapToLong(Day::revenue).sum() / 50);
        for (Idea i : ideas) if (best.size() < IDEAS && i.gain >= worth && best.stream().noneMatch(b -> b.kind == i.kind && b.company.equals(i.company))) best.add(i);
        return new Card(c.day(), days, lesson(days, seen), best, tried, change);
    }

    private static Day day(Finance.Ctx c, CommerceRules r, Company co, Shop s) {
        Today t = s.now;
        long goods = t.spoiledCost, wages = 0, revenue = t.revenue + s.playerRevenue;
        Line top = s.lines.getFirst();
        for (Line l : s.lines) {
            goods += l.nowBulk * ShopBook.unitCost(r, s, l) + ShopBook.material(r, s, l, l.nowSold);
            if (l.nowSold * l.price > top.nowSold * top.price) top = l;
        }
        for (Employment e : c.companies().employees(s.company)) wages += e.dailyCost();
        long running = r.shopRent() * s.places.size() + revenue * (r.rentBps() + (s.terminal ? ShopBook.TERMINAL_BPS : 0)) / 10_000
                + r.advertCost().get(Math.min(s.advert, r.advertCost().size() - 1));
        long cost = ShopBook.unitCost(r, s, top) + ShopBook.material(r, s, top, 1);
        return new Day(s.company, co.name(), co.type().name(), revenue, goods, wages, running, t.items + s.playerItems, top.item, top.nowSold, top.price, cost,
                t.visitors[0] + t.visitors[1] + t.visitors[2], t.leftPrice, t.leftStock, t.leftQueue, t.spoiled);
    }

    /** Nápady z celého včerajška, od najlepšieho; pre riaditeľa, ktorý pracuje až ráno po uzávierke. */
    static List<Idea> yesterday(Finance.Ctx c, CommerceRules r, ShopLive live, Company co, Shop s) {
        Today now = s.now, was = new Today();
        was.leftQueue = s.leftQueue;
        was.leftStock = s.leftStock - s.leftQueue;
        s.now = was;
        for (Line l : s.lines) {
            l.nowSold = l.sold;
            l.nowMissed = l.missed;
        }
        List<Idea> out = new ArrayList<>();
        ideas(c, r, live, co, s, out);
        s.now = now;
        for (Line l : s.lines) l.nowSold = l.nowMissed = 0;
        out.sort(Comparator.comparingLong(i -> -i.gain));
        return out;
    }

    // ---------------------------------------------------------------- čo skúsiť zajtra

    private static void ideas(Finance.Ctx c, CommerceRules r, ShopLive live, Company co, Shop s, List<Idea> out) {
        Today t = s.now;
        Line dear = null, short_ = null;
        long dearGain = 0;
        double sellAll = 0;
        List<Forecast> all = new ArrayList<>();
        for (Line l : s.lines) {
            Forecast f = live.forecast(c, r, s, l);
            if (f == null) continue;
            all.add(f);
            sellAll += Math.max(0, f.people(l.price)[0] - f.can) * margin(f, l.price);
            long best = f.best(), gain = f.profit(best) - f.profit(l.price);
            // Hra neradí zlacňovať; keď je drahšie, než by mal byť, vie to hráč zo svojho okna.
            if (best > l.price && gain > dearGain) {
                dear = l;
                dearGain = gain;
            }
            if (l.nowMissed > 0 && t.leftStock > 0 && (short_ == null || l.nowMissed * l.price > short_.nowMissed * short_.price)) short_ = l;
        }
        if (all.size() != s.lines.size()) return;
        if (short_ != null) {
            // Viac, než ľudia za pultom stihnú vydať, nemá zmysel chystať.
            Forecast f = live.forecast(c, r, s, short_);
            int want = (int) Math.min(Math.min(ShopBook.MAX_STOCK, f.can * s.lines.size()), (short_.nowSold + short_.nowMissed) * 11 / 10.0 + 1), more = want - short_.nowSold;
            if (want > short_.refill && more > 0) out.add(new Idea(Kind.STOCK, s.company, co.name(), short_.item, want, more * (short_.price - ShopBook.unitCost(r, s, short_)), Math.max(1, more / f.pack)));
        }
        if (dear != null) out.add(new Idea(Kind.PRICE, s.company, co.name(), dear.item, live.forecast(c, r, s, dear).best(), dearGain, 0));
        long wage = c.companies().marketWage(0);
        int queue = t.leftQueue;
        long staff = Math.round(Math.min(sellAll, queue * avgMargin(all, s) + sellAll / 4)) - wage;
        if (queue > 0) out.add(new Idea(Kind.STAFF, s.company, co.name(), "", wage, Math.max(1, staff), queue));
        if (!s.terminal && queue > 0) out.add(new Idea(Kind.TERMINAL, s.company, co.name(), "", 0, Math.round(queue * avgMargin(all, s) / 2), queue / 2));
        if (s.lines.size() < ShopBook.MAX_PRODUCTS) {
            Idea best = null;
            for (String item : Wares.of(co.type())) {
                ShopProduct p = r.product(item);
                if (p == null || s.line(item) != null) continue;
                Line probe = new Line();
                probe.item = item;
                Forecast f = live.forecast(c, r, s, probe);
                if (f == null) continue;
                f.can = f.can * s.lines.size() / (s.lines.size() + 1);
                long gain = f.profit(f.usual) / 2;
                if (gain > 0 && (best == null || gain > best.gain)) best = new Idea(Kind.ADD, s.company, co.name(), item, f.usual, gain, (int) Math.round(f.buyers(f.usual)));
            }
            if (best != null) out.add(best);
        }
        if (s.materials < r.materialsBps().size() - 1) {
            double extra = (r.materialsBps().get(s.materials + 1) - r.materialsBps().get(s.materials)) / 10_000.0;
            long gain = 0;
            for (int i = 0; i < all.size(); i++) gain += with(all.get(i), 0, 0.4 * 0.65 / (r.materialsBps().size() - 1), extra * all.get(i).usual).profit(s.lines.get(i).price) - all.get(i).profit(s.lines.get(i).price);
            out.add(new Idea(Kind.MATERIALS, s.company, co.name(), "", s.materials + 1, gain, 0));
        }
        if (s.equipment < r.equipmentCost().size() && c.ledger().balance(co.accountId()) >= r.equipmentCost().get(s.equipment)) {
            long gain = 0;
            for (int i = 0; i < all.size(); i++) gain += with(all.get(i), 0, 0.25 * 0.7 / r.equipmentCost().size(), 0).profit(s.lines.get(i).price) - all.get(i).profit(s.lines.get(i).price);
            out.add(new Idea(Kind.EQUIPMENT, s.company, co.name(), "", r.equipmentCost().get(s.equipment), gain, 0));
        }
        if (s.advert < r.advertCost().size() - 1 && t.leftStock == 0 && t.leftQueue == 0) {
            long cost = r.advertCost().get(s.advert + 1) - r.advertCost().get(s.advert), gain = -cost;
            for (int i = 0; i < all.size(); i++) gain += with(all.get(i), 4, 0.85 / (r.advertCost().size() - 1), 0).profit(s.lines.get(i).price) - all.get(i).profit(s.lines.get(i).price);
            out.add(new Idea(Kind.ADVERT, s.company, co.name(), "", r.advertCost().get(s.advert + 1), gain, 0));
        }
    }

    private static double margin(Forecast f, long price) { return Math.max(0, price * (1 - f.rentBps / 10_000.0) - f.cost); }

    private static double avgMargin(List<Forecast> all, Shop s) {
        double sum = 0;
        for (int i = 0; i < all.size(); i++) sum += margin(all.get(i), s.lines.get(i).price);
        return all.isEmpty() ? 0 : sum / all.size();
    }

    /** Ten istý odhad s lepšou vlastnosťou a drahším kusom. */
    private static Forecast with(Forecast f, int trait, double add, double cost) {
        Forecast g = new Forecast();
        g.demand = f.demand;
        g.rivals = f.rivals;
        g.traits = f.traits.clone();
        g.traits[trait] = Math.min(1, g.traits[trait] + add);
        g.size = f.size;
        g.avg = f.avg;
        g.unit = f.unit;
        g.pack = f.pack;
        g.usual = f.usual;
        g.can = f.can;
        g.cost = f.cost + cost;
        g.rentBps = f.rentBps;
        return g;
    }

    /** Zariadi zvolený pokus; mzdy a terminál rieši volajúci. */
    public static Commerce.Result act(Finance.Ctx c, CommerceRules r, ShopBook book, ShopLive live, Shop s, Idea i) {
        return switch (i.kind) {
            case STOCK -> book.daily(c, r, s, i.item, i.value);
            case PRICE -> book.price(s, i.item, i.value);
            case ADD -> book.offer(c, r, s, i.item, live);
            case MATERIALS -> book.materials(r, s, (int) i.value);
            case EQUIPMENT -> book.upgrade(c, r, s);
            case ADVERT -> book.advert(r, s, s.advert + 1);
            case STAFF, TERMINAL -> Commerce.Result.no(Commerce.Refusal.NOT_ALLOWED);
        };
    }

    // ---------------------------------------------------------------- čo sa deň naučil

    private static Lesson lesson(List<Day> days, Set<String> seen) {
        List<Lesson> fit = new ArrayList<>();
        for (Day d : days) lessons(d, fit);
        if (days.size() > 1) {
            Day best = days.stream().max(Comparator.comparingLong(Day::profit)).orElseThrow(), worst = days.stream().min(Comparator.comparingLong(Day::profit)).orElseThrow();
            if (best.profit() > 0 && worst.profit() < 0) fit.add(new Lesson("spread", List.of(best.name, "m:" + best.profit(), worst.name, "m:" + -worst.profit())));
        }
        for (Lesson l : fit) if (!seen.contains(l.key)) return l;
        return fit.getFirst();
    }

    private static void lessons(Day d, List<Lesson> out) {
        long made = d.price - d.cost, fixed = d.wages + d.running;
        if (d.spoiled > 0) out.add(new Lesson("risk", List.of(String.valueOf(d.spoiled))));
        if (d.sold > 0 && made <= 0) out.add(new Lesson("below", List.of("i:" + d.item, "m:" + d.price, "m:" + d.cost)));
        if (d.sold > 0 && made > 0) out.add(new Lesson("margin", List.of("i:" + d.item, "m:" + d.price, "m:" + d.cost, "m:" + made)));
        if (d.leftStock > 2) out.add(new Lesson("stock", List.of(String.valueOf(d.leftStock), "m:" + d.leftStock * Math.max(0, made))));
        if (d.leftQueue > 2) out.add(new Lesson("queue", List.of(String.valueOf(d.leftQueue))));
        if (d.leftPrice > 2 && d.leftPrice > d.items / 5) out.add(new Lesson("price", List.of(String.valueOf(d.leftPrice), String.valueOf(d.came))));
        if (d.wages > 0 && made > 0) out.add(new Lesson("fixed", List.of("m:" + fixed, String.valueOf((fixed + made - 1) / made), "i:" + d.item)));
        if (d.revenue > 0 && d.profit() > 0 && d.profit() < d.revenue / 2) out.add(new Lesson("turnover", List.of("m:" + d.revenue, "m:" + d.profit())));
        if (d.profit() < 0) out.add(new Lesson("loss", List.of("m:" + -d.profit(), "m:" + d.wages)));
        out.add(new Lesson("value", List.of()));
        out.add(new Lesson("name", List.of()));
        out.add(new Lesson("reserve", List.of("m:" + 7 * Math.max(10, fixed))));
    }
}
