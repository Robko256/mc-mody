package sk.realms.economy.commerce;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import sk.realms.economy.commerce.ShopBook.Line;
import sk.realms.economy.commerce.ShopBook.Shop;
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyReport;
import sk.realms.economy.core.company.Employment;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.npc.Appeal;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.npc.Sector;
import sk.realms.economy.npc.ShopPort;

/**
 * Radca podniku (docs/economy/53): zo skutočných čísel firmy povie, čo urobiť, aby bola v zisku, porazila konkurenciu a rástla.
 * Len číta, nič nemení. Rady nevedú k zlacňovaniu: vyššia cena sa obhajuje kvalitou, menom a reklamou.
 */
public final class Advisor {
    /** Na koľko dní miezd má mať firma rezervu a koľko dní zisku po sebe sa počíta za stabilitu. */
    public static final int RESERVE_DAYS = 14, STEADY_DAYS = 7;
    public static final int MAX_TIPS = 6;
    /** Najviac pultov, ktoré ešte pridávajú na blízkosti ({@link ShopBook#near}). */
    private static final int MAX_PLACES = 4;

    public enum Stage { PROFIT, STEADY, RIVALS, GROW }

    /** Kam sa po rade ide; obrazovka z toho urobí tlačidlo. */
    public enum Go { NONE, SHOP, COMPANY }

    /**
     * @param key  veta pod {@code realms_economy.advice.}; dôvod má príponu {@code .why}
     * @param args doplnky vety: {@code i:} predmet, {@code f:}/{@code t:}/{@code k:} slovo podľa {@code Words}, inak hotové číslo
     * @param gain odhad, o koľko € denne sa zlepší zisk; 0 = nedá sa poctivo odhadnúť
     */
    public record Tip(String key, List<String> args, long gain, Go go) { }

    /** Podmienka stupňa: {@code now} z {@code goal} (dni, eurá alebo percentá podľa kľúča). */
    public record Goal(String key, long now, long goal) {
        public boolean done() { return now >= goal; }
    }

    /** Posledný deň: tržby, tovar a suroviny, mzdy, prevádzka; {@code profits} po dňoch, najstarší prvý. */
    public record Report(Stage stage, List<Goal> goals, List<Tip> tips, List<Long> profits, long revenue, long goods, long wages, long running,
                         int name, int rivals, long balance, String rival) {
        public long profit() { return profits.isEmpty() ? 0 : profits.getLast(); }
    }

    private Advisor() {
    }

    public static Report of(Finance.Ctx c, CommerceRules r, ShopPort port, Company co, Shop s) {
        long balance = c.ledger().balance(co.accountId()), wages = 0;
        for (Employment e : c.companies().employees(co.id())) wages += e.dailyCost();
        boolean shop = s != null && !s.places.isEmpty();
        List<Long> profits = shop ? List.copyOf(s.profits) : days(c, co);
        double[] mine = shop ? ShopBook.traits(c.npcRules(), r, c.companies(), s).values() : new double[Appeal.TRAITS];
        double[] others = shop ? ShopBook.others(c.npc().activeFirms(), ShopBook.sectors(co.type()), port) : new double[Appeal.TRAITS];
        NpcFirm rival = shop ? rival(c, co, port) : null;

        List<Tip> tips = new ArrayList<>();
        money(tips, balance, wages, profits);
        if (shop) shop(c, r, co, s, balance, mine, others, rival, tips);
        List<Goal> goals = new ArrayList<>();
        Stage stage = stage(shop, s, balance, wages, profits, mine, others, goals);
        grow(c, r, s, shop, stage, balance, wages, tips);
        // Naliehavé (bez odhadu) sú v poradí, v akom vznikli; ostatné podľa prínosu.
        List<Tip> urgent = tips.stream().filter(t -> URGENT.contains(t.key())).toList();
        List<Tip> rest = tips.stream().filter(t -> !URGENT.contains(t.key())).sorted(Comparator.comparingLong((Tip t) -> -t.gain())).toList();
        List<Tip> all = new ArrayList<>(urgent);
        all.addAll(rest);
        if (all.size() > MAX_TIPS) all = all.subList(0, MAX_TIPS);
        String who = rival == null ? "" : sk.realms.economy.power.Words.firm(rival);
        if (shop) return new Report(stage, goals, List.copyOf(all), profits, s.revenue, s.materialsCost + s.refillCost, s.wages, s.running, pct(s.name), pct(others[1]), balance, who);
        CompanyReport now = c.companies().currentPeriod(co.id(), c.day());
        return new Report(stage, goals, List.copyOf(all), profits, now == null ? 0 : now.revenue(), 0, now == null ? 0 : now.wages(), now == null ? 0 : now.costs(), -1, -1, balance, who);
    }

    private static final java.util.Set<String> URGENT = java.util.Set.of("debt", "wages", "empty", "loss");

    private static String eur(long v) { return "m:" + v; }

    private static int pct(double v) { return (int) Math.round(v * 100); }

    private static Tip tip(String key, long gain, Go go, Object... args) {
        return new Tip(key, java.util.Arrays.stream(args).map(String::valueOf).toList(), Math.max(0, gain), go);
    }

    private static List<Long> days(Finance.Ctx c, Company co) {
        CompanyReport last = c.companies().lastReport(co.id()).orElse(null), now = c.companies().currentPeriod(co.id(), c.day());
        List<Long> out = new ArrayList<>();
        if (last != null) out.addAll(last.dailyProfit());
        if (now != null) out.addAll(now.dailyProfit());
        return out;
    }

    /** Koľko posledných dní po sebe bolo v zisku. */
    static int streak(List<Long> profits) {
        int n = 0;
        for (int i = profits.size() - 1; i >= 0 && profits.get(i) > 0; i--) n++;
        return n;
    }

    // ---------------------------------------------------------------- peniaze firmy

    private static void money(List<Tip> tips, long balance, long wages, List<Long> profits) {
        if (balance < 0) tips.add(tip("debt", 0, Go.COMPANY, eur(-balance)));
        else if (wages > 0 && balance < 3 * wages) tips.add(tip("wages", 0, Go.COMPANY, eur(7 * wages - balance), balance / wages));
        int n = Math.min(3, profits.size());
        long sum = 0;
        for (int i = profits.size() - n; i < profits.size(); i++) sum += profits.get(i);
        if (n == 3 && sum < 0 && wages > 0) tips.add(tip("loss", 0, Go.COMPANY, eur(-sum)));
    }

    // ---------------------------------------------------------------- predajňa

    private static void shop(Finance.Ctx c, CommerceRules r, Company co, Shop s, long balance, double[] mine, double[] others, NpcFirm rival, List<Tip> tips) {
        // Vypredaný pult s číslami zo včerajška dostane presnú radu nižšie; toto je pult, na ktorom nič nebolo.
        if (s.lines.stream().allMatch(l -> l.stock <= 0 && l.refill <= 0 && l.missed <= 0)) {
            // Prázdny pult vysvetľuje aj stratu, preto je prvý a namiesto nej.
            tips.removeIf(t -> t.key().equals("loss"));
            tips.add(tip("empty", 0, Go.SHOP));
            rival(mine, others, rival, tips);
            return;
        }
        int sold = 0;
        long staffMissed = 0, staffGain = 0;
        for (Line l : s.lines) {
            sold += l.sold;
            if (l.missed <= 0) continue;
            int want = Math.min(ShopBook.MAX_STOCK, (l.sold + l.missed) * 11 / 10 + 1);
            long gain = l.missed * margin(r, s, l, l.price);
            // Pult bol plný, a predsa odišli: nestíhajú predavači, nie sklad.
            if (l.refill >= l.sold + l.missed) {
                staffMissed += l.missed;
                staffGain += gain;
            } else if (c.marketRules().good(l.item) != null) tips.add(tip("stock", gain, Go.SHOP, "i:" + l.item, want, l.missed));
            else tips.add(tip("supply", gain, Go.SHOP, "i:" + l.item, l.missed));
        }
        if (staffMissed > 0) {
            long wage = c.companies().marketWage(0), gain = Math.min(staffGain, staffGain * r.serveWorker() * r.serveUnit() / Math.max(1, staffMissed * 100)) - wage;
            if (gain > 0) tips.add(tip("staff", gain, Go.COMPANY, staffMissed));
        }
        double quality = mine[0], allowed = Math.max(0, quality - 0.4);
        Line best = null;
        long bestPrice = 0, bestGain = 0;
        boolean over = false;
        for (Line l : s.lines) {
            if (l.sold <= 0 || l.usual <= 0) continue;
            if (l.price > l.usual * (1 + allowed) + 0.5) over = true;
            // Zdražiť len po hranicu, ktorú kvalita unesie bez straty mena.
            for (long p = l.price + 1; p <= Math.floor(l.usual * (1 + allowed)); p += Math.max(1, l.usual / 20)) {
                long gain = change(r, c, co, s, l, p);
                if (gain > bestGain) {
                    bestGain = gain;
                    best = l;
                    bestPrice = p;
                }
            }
        }
        if (best != null) tips.add(tip("raise", bestGain, Go.SHOP, "i:" + best.item, eur(best.price), eur(bestPrice), pct(quality)));
        // Drahšie, než kvalita unesie: neradí zľavu, ale kvalitu, ktorá cenu obháji.
        if (over) tips.add(tip("defend", 0, Go.SHOP, pct(quality)));

        if (s.materials < r.materialsBps().size() - 1 && sold > 0 && (over || quality < 0.85)) {
            Appeal.Traits better = with(mine, 0, quality + 0.4 * 0.65 / Math.max(1, r.materialsBps().size() - 1));
            long cost = 0;
            for (Line l : s.lines) cost += Math.round(l.sold * l.usual * (r.materialsBps().get(s.materials + 1) - r.materialsBps().get(s.materials)) / 10_000.0);
            tips.add(tip("materials", traitGain(r, s, mine, better) - cost, Go.SHOP, pct(quality), eur(cost)));
        }
        if (s.equipment < r.equipmentCost().size()) {
            long cost = r.equipmentCost().get(s.equipment);
            if (balance > cost * 2) tips.add(tip("equipment", traitGain(r, s, mine, with(mine, 0, quality + 0.25 * 0.7 / r.equipmentCost().size())), Go.SHOP, eur(cost)));
        }
        double skill = ShopBook.skill(c.npcRules(), c.companies(), co.id());
        if (skill < 0.65 && ShopBook.workers(c.companies(), co.id()) > 0) tips.add(tip("skill", 0, Go.COMPANY, eur(c.companies().marketWage(1))));
        // Reklama až keď je čo ponúknuť, inak privedie ľudí k prázdnemu pultu.
        if (s.leftStock == 0 && s.advert < r.advertCost().size() - 1) {
            long cost = r.advertCost().get(s.advert + 1) - r.advertCost().get(s.advert);
            double target = (s.advert + 1) / (double) (r.advertCost().size() - 1);
            long gain = traitGain(r, s, mine, with(mine, 4, 0.15 + 0.85 * Math.max(s.reach, target))) - cost;
            if (gain > 0) tips.add(tip("advert", gain, Go.SHOP, eur(cost)));
        }
        if (s.leftStock == 0 && s.posterUntil <= c.day() && s.reach < 0.75) {
            long gain = traitGain(r, s, mine, with(mine, 4, mine[4] + 0.85 * ShopBook.POSTER_REACH));
            if (gain > 0) tips.add(tip("poster", gain, Go.NONE, pct(ShopBook.POSTER_REACH), ShopBook.POSTER_DAYS));
        }
        rival(mine, others, rival, tips);
    }

    private static void rival(double[] mine, double[] others, NpcFirm rival, List<Tip> tips) {
        if (rival == null) return;
        // V čom najviac zaostáva; inak čím už vedie.
        int weak = -1, strong = 0;
        for (int i = 0; i < Appeal.TRAITS; i++) {
            if (others[i] - mine[i] > 0.05 && (weak < 0 || others[i] - mine[i] > others[weak] - mine[weak])) weak = i;
            if (mine[i] - others[i] > mine[strong] - others[strong]) strong = i;
        }
        if (weak >= 0) tips.add(tip("behind." + weak, 0, Go.SHOP, sk.realms.economy.power.Words.firm(rival), pct(mine[weak]), pct(others[weak])));
        else tips.add(tip("ahead." + strong, 0, Go.SHOP, sk.realms.economy.power.Words.firm(rival), pct(mine[strong]), pct(others[strong])));
    }

    /** Čo ostane z jedného kusa pri cene {@code price}: tovar za veľkoobchodnú cenu, suroviny a nájom z tržby. */
    static long margin(CommerceRules r, Shop s, Line l, long price) {
        double cost = (l.usual * r.wholesalePct() + 99) / 100 + l.usual * r.materialsBps().get(Math.min(s.materials, r.materialsBps().size() - 1)) / 10_000.0
                + price * r.rentBps() / 10_000.0;
        return Math.round(price - cost);
    }

    private static Appeal.Traits with(double[] v, int i, double to) {
        double[] t = v.clone();
        t[i] = Math.max(t[i], Math.min(1, to));
        return new Appeal.Traits(t[0], t[1], t[2], t[3], t[4]);
    }

    private static Appeal.Traits traits(double[] v) { return with(v, 0, 0); }

    /** O koľko sa zmení denný zisk, keď tovar zmení cenu; rovnaký vzorec výberu, akým nakupujú domácnosti. */
    private static long change(CommerceRules r, Finance.Ctx c, Company co, Shop s, Line l, long price) {
        Appeal.Traits t = ShopBook.traits(c.npcRules(), r, c.companies(), s);
        double factor = factor(s, t, l.price / (double) l.usual, t, price / (double) l.usual);
        return Math.round(served(l, factor) * margin(r, s, l, price) - l.sold * margin(r, s, l, l.price));
    }

    /**
     * Koľko kusov sa predá, keď sa záujem zmení {@code factor}-krát. Viac, ako je na pulte, sa nepredá: kto nestíha, stratu
     * zákazníkov nepocíti hneď, ale ani noví mu bez tovaru nepomôžu.
     */
    private static double served(Line l, double factor) {
        int most = l.missed > 0 ? l.sold : l.sold + Math.max(0, Math.max(l.stock, l.refill - l.sold));
        return Math.min(most, (l.sold + l.missed) * factor);
    }

    /** Čo spravia iné ceny: {cena, zmena denného zisku, zmena počtu kupujúcich}; bez včerajšieho predaja prázdne. */
    public static List<long[]> priceCurve(Finance.Ctx c, CommerceRules r, Company co, Shop s, Line l) {
        List<long[]> out = new ArrayList<>();
        if (l.sold <= 0 || l.usual <= 0) return out;
        Appeal.Traits t = ShopBook.traits(c.npcRules(), r, c.companies(), s);
        long top = Math.max(l.price, l.usual) * 2, step = Math.max(1, top / 24);
        for (long p = 1; p <= top; p += step) out.add(new long[]{p, change(r, c, co, s, l, p), people(s, l, factor(s, t, l.price / (double) l.usual, t, p / (double) l.usual))});
        return out;
    }

    /** Čo spraví iné dobré meno predajne (0 až 100 %). */
    public static List<long[]> nameCurve(Finance.Ctx c, CommerceRules r, Shop s) {
        List<long[]> out = new ArrayList<>();
        double[] mine = ShopBook.traits(c.npcRules(), r, c.companies(), s).values();
        if (s.lines.stream().noneMatch(l -> l.sold > 0)) return out;
        for (int i = 0; i <= 20; i++) {
            double[] v = mine.clone();
            v[1] = i / 20.0;
            Appeal.Traits t = new Appeal.Traits(v[0], v[1], v[2], v[3], v[4]);
            long buyers = 0;
            for (Line l : s.lines) if (l.sold > 0 && l.usual > 0) buyers += people(s, l, factor(s, traits(mine), l.price / (double) l.usual, t, l.price / (double) l.usual));
            out.add(new long[]{i * 500, traitGain(r, s, mine, t), buyers});
        }
        return out;
    }

    private static long people(Shop s, Line l, double factor) {
        int bought = s.bought[0] + s.bought[1] + s.bought[2], sold = Math.max(1, s.lines.stream().mapToInt(x -> x.sold).sum());
        return Math.round(bought * (served(l, factor) - l.sold) / sold);
    }

    private static long traitGain(CommerceRules r, Shop s, double[] mine, Appeal.Traits better) {
        double sum = 0;
        for (Line l : s.lines) {
            if (l.sold <= 0 || l.usual <= 0) continue;
            double ratio = l.price / (double) l.usual;
            sum += (served(l, factor(s, traits(mine), ratio, better, ratio)) - l.sold) * margin(r, s, l, l.price);
        }
        return Math.round(sum);
    }

    /** Pomer záujmu po zmene ku dnešnému, vážený tým, kto v predajni naozaj nakupuje. */
    private static double factor(Shop s, Appeal.Traits before, double ratio, Appeal.Traits after, double next) {
        double sum = 0;
        int n = 0;
        for (HouseholdClass k : HouseholdClass.values()) {
            int b = s.bought[k.ordinal()];
            double w = Appeal.weight(k, before, 1, ratio);
            if (b == 0 || w <= 0) continue;
            sum += b * Appeal.weight(k, after, 1, next) / w;
            n += b;
        }
        return n == 0 ? 1 : sum / n;
    }

    /** Najsilnejší mestský súper v tom istom odbore podľa mena. */
    private static NpcFirm rival(Finance.Ctx c, Company co, ShopPort port) {
        List<Sector> sectors = ShopBook.sectors(co.type());
        NpcFirm best = null;
        for (NpcFirm f : c.npc().activeFirms()) if (sectors.contains(f.sector()) && (best == null || port.traits(f).name() > port.traits(best).name())) best = f;
        return best;
    }

    // ---------------------------------------------------------------- cesta: zisk, stabilita, konkurencia, expanzia

    private static Stage stage(boolean shop, Shop s, long balance, long wages, List<Long> profits, double[] mine, double[] others, List<Goal> goals) {
        goals.add(new Goal("profit_days", Math.min(3, streak(profits)), 3));
        if (!done(goals)) return Stage.PROFIT;
        goals.clear();
        goals.add(new Goal("steady_days", Math.min(STEADY_DAYS, streak(profits)), STEADY_DAYS));
        if (wages > 0) goals.add(new Goal("reserve_days", Math.min(RESERVE_DAYS, Math.max(0, balance / wages)), RESERVE_DAYS));
        if (!done(goals)) return Stage.STEADY;
        if (!shop) return Stage.GROW;
        goals.clear();
        goals.add(new Goal("name", pct(mine[1]), pct(others[1]) + 5));
        goals.add(new Goal("quality", pct(mine[0]), pct(others[0]) + 5));
        if (!done(goals)) return Stage.RIVALS;
        goals.clear();
        goals.add(new Goal("places", s.places.size(), MAX_PLACES));
        return Stage.GROW;
    }

    private static boolean done(List<Goal> goals) { return goals.stream().allMatch(Goal::done); }

    private static void grow(Finance.Ctx c, CommerceRules r, Shop s, boolean shop, Stage stage, long balance, long wages, List<Tip> tips) {
        if (stage == Stage.PROFIT || stage == Stage.STEADY) return;
        long spare = balance - RESERVE_DAYS * wages;
        if (shop && s.places.size() < MAX_PLACES && s.leftStock == 0 && spare > 20 * r.shopRent()) {
            double[] mine = ShopBook.traits(c.npcRules(), r, c.companies(), s).values();
            tips.add(tip("place", traitGain(r, s, mine, with(mine, 3, mine[3] + 0.18)) - r.shopRent(), Go.SHOP, s.places.size() + 1, eur(r.shopRent())));
        }
        if (stage == Stage.GROW && spare > PriceLevel.of(3_000)) tips.add(tip("second", 0, Go.COMPANY, eur(spare)));
    }
}
