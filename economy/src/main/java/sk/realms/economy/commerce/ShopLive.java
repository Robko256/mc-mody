package sk.realms.economy.commerce;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import sk.realms.economy.core.Tuning;
import sk.realms.economy.commerce.ShopBook.Line;
import sk.realms.economy.commerce.ShopBook.Shop;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.npc.Appeal;
import sk.realms.economy.npc.Crowd;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.Sector;

/**
 * Predaj naživo (docs/economy/60): ľudia prichádzajú k pultu cez deň po jednom, platia hneď zo svojich účtov a zmena ceny platí od
 * ďalšieho zákazníka. Čo si takto kúpili, denná dávka mesta im už nepredá; čas, ktorý sa preskočil (spánok, pretočenie), dopočíta ona.
 */
public final class ShopLive {
    /** Obchody žijú prvú polovicu dňa (svetlo), zvyšok je večer a noc. */
    public static final int OPEN_TICKS = 12_000;

    public enum Why { BOUGHT, PRICE, EMPTY, QUEUE }

    /** Jeden zákazník: čo chcel, koľko za to dal (za všetky kusy) a ako to dopadlo. */
    public record Visit(String company, int who, String item, long price, Why why) { }

    /** Deň, ktorý sa práve predáva, a po ktorý tik sú zákazníci vybavení. */
    public long day = -1;
    public int upTo;
    /** Čo si skupiny domácností dnes už kúpili (stotiny jednotky podľa sektora) a koľko minuli. */
    public Map<String, long[]> units = new HashMap<>();
    public Map<String, Long> spent = new HashMap<>();
    /** Dopyt mesta na dnešný deň; ráta sa raz denne. */
    private transient Map<Sector, Crowd> crowds = new HashMap<>();
    private transient long crowdDay = -1;

    /** Aká časť dňa je už predaná naživo. */
    public double covered() { return Math.min(1, upTo / (double) OPEN_TICKS); }

    public Crowd crowd(Finance.Ctx c, Sector s) {
        if (crowds == null || crowdDay != c.day()) {
            crowds = new HashMap<>();
            crowdDay = c.day();
        }
        return crowds.computeIfAbsent(s, k -> c.npc().crowd(c.ledger(), c.npcRules(), k, c.day() + 1));
    }

    /** Dnešný deň sa začal: nič sa ešte nepredalo. */
    void begin(long today) {
        day = today;
        upTo = 0;
        units = new HashMap<>();
        spent = new HashMap<>();
    }

    /** Zákazníci do tiku dňa {@code tick}. */
    public List<Visit> run(Finance.Ctx c, CommerceRules r, ShopBook book, long today, int tick, Random rnd) {
        if (day != today) begin(today);
        int to = Math.min(OPEN_TICKS, tick);
        if (to <= upTo) return List.of();
        double part = (to - upTo) / (double) OPEN_TICKS;
        upTo = to;
        List<Visit> out = new ArrayList<>();
        for (Sector s : Sector.values()) if (s.consumer()) sell(c, r, book, s, part, rnd, out);
        return out;
    }

    private record Offer(Shop shop, Line line, ShopProduct product, Appeal.Traits traits, double size) { }

    private void sell(Finance.Ctx c, CommerceRules r, ShopBook book, Sector s, double part, Random rnd, List<Visit> out) {
        List<Offer> offers = new ArrayList<>();
        Crowd crowd = null;
        for (Shop x : book.shops.values()) {
            if (!ShopBook.active(c, x)) continue;
            for (Line l : x.lines) {
                ShopProduct p = r.product(l.item);
                if (p == null || p.sector() != s || l.price <= 0 || Tuning.get("ban|" + l.item, 0) != 0) continue;
                if (crowd == null) crowd = crowd(c, s);
                if (crowd.avg() <= 0) return;
                l.usual = ShopBook.usualPrice(p, crowd.avg());
                offers.add(new Offer(x, l, p, ShopBook.traits(c.npcRules(), r, c.companies(), x), ShopBook.size(c, r, x, s)));
            }
        }
        if (offers.isEmpty()) return;
        for (HouseholdClass k : HouseholdClass.values()) {
            int i = k.ordinal();
            double[] w = new double[offers.size()];
            double all = crowd.rivals()[i];
            for (int n = 0; n < w.length; n++) {
                Offer o = offers.get(n);
                w[n] = Appeal.weight(k, o.traits, o.size, ratio(o, crowd));
                all += w[n];
            }
            for (int n = 0; n < w.length; n++) {
                Offer o = offers.get(n);
                double usual = Appeal.weight(k, o.traits, o.size, Math.min(1, ratio(o, crowd))), come = all - w[n] + usual;
                if (come <= 0) continue;
                double day = crowd.demand()[i] * part / o.product.unit() / o.product.pack(), visitors = day * usual / come * (10_000 + Tuning.get("crowd|" + o.shop.company, 0)) / 10_000;
                double buys = visitors <= 0 || all <= 0 ? 0 : Math.min(1, w[n] / all * come / usual);
                int people = (int) Math.floor(visitors + rnd.nextDouble());
                for (int v = 0; v < people; v++) out.add(visit(c, r, o, s, k, rnd.nextDouble() < buys, rnd));
            }
        }
    }

    private Visit visit(Finance.Ctx c, CommerceRules r, Offer o, Sector s, HouseholdClass k, boolean wants, Random rnd) {
        ShopBook.Today t = o.shop.now;
        int i = k.ordinal();
        t.visitors[i]++;
        Why why = Why.BOUGHT;
        HouseholdGroup payer = null;
        int pieces = Math.max(1, Math.min(o.product.pack(), o.line.stock));
        long total = pieces * o.line.price;
        if (!wants) why = Why.PRICE;
        else if (o.line.stock <= 0) why = Why.EMPTY;
        else if (t.served + pieces * o.product.unit() > ShopBook.serves(r, c.npcRules(), c.companies(), o.shop) * r.serveUnit()) why = Why.QUEUE;
        else if ((payer = c.npc().payer(c.ledger(), k, total, rnd)) == null) why = Why.PRICE;
        else if (!c.pay(TxType.NPC_SALES, payer.accountId(), Company.accountId(o.shop.company), total, "live " + o.line.item)) why = Why.PRICE;
        switch (why) {
            case PRICE -> t.leftPrice++;
            case EMPTY, QUEUE -> {
                o.line.nowMissed += o.product.pack();
                if (why == Why.EMPTY) t.leftStock++;
                else t.leftQueue++;
            }
            case BOUGHT -> {
                o.line.stock -= pieces;
                int bulk = Math.min(pieces, o.line.bulk);
                o.line.bulk -= bulk;
                o.line.nowBulk += bulk;
                o.line.nowSold += pieces;
                t.bought[i]++;
                t.items += pieces;
                t.revenue += total;
                t.served += pieces * o.product.unit();
                units.computeIfAbsent(payer.accountId(), x -> new long[Sector.values().length])[s.ordinal()] += (long) pieces * o.product.unit();
                spent.merge(payer.accountId(), total, Long::sum);
            }
        }
        return new Visit(o.shop.company, i, o.line.item, total, why);
    }

    private static double ratio(Offer o, Crowd crowd) { return o.line.price * 10_000.0 / (crowd.avg() * (double) o.product.unit()); }

    /** Odhad pre jeden tovar podniku; {@code null}, keď ho mesto nekupuje. */
    public Forecast forecast(Finance.Ctx c, CommerceRules r, Shop shop, Line l) {
        ShopProduct p = r.product(l.item);
        if (p == null) return null;
        Crowd crowd = crowd(c, p.sector());
        if (crowd.avg() <= 0) return null;
        long usual = ShopBook.usualPrice(p, crowd.avg());
        double can = ShopBook.serves(r, c.npcRules(), c.companies(), shop) * (double) r.serveUnit() / p.unit() / Math.max(1, shop.lines.size());
        double cost = usual * (r.wholesalePct() / 100.0 * shop.way.costPct / 100 + r.materialsBps().get(Math.min(shop.materials, r.materialsBps().size() - 1)) / 10_000.0);
        return Forecast.of(crowd, ShopBook.traits(c.npcRules(), r, c.companies(), shop), ShopBook.size(c, r, shop, p.sector()), p.unit(), p.pack(), usual, can, cost, r.rentBps() + (shop.terminal ? ShopBook.TERMINAL_BPS : 0));
    }
}
