package sk.realms.economy.commerce;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.MarketRules;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.npc.Sector;
import sk.realms.economy.npc.ShopPort;
import sk.realms.economy.npc.Storefront;

/** Uložený stav míľnika 3 (JSON). Peniaze tu nie sú, tie drží účtovná kniha. */
public final class CommerceState {
    public long seed = 1;
    public long lastDay = -1;
    public ShopBook shops = new ShopBook();
    public PlaceBook places = new PlaceBook();
    public ForwardBook forwards = new ForwardBook();
    public DealBook deals = new DealBook();
    public MarketEvents events = new MarketEvents();
    public ShopLive live = new ShopLive();
    public DirectorBook directors = new DirectorBook();
    /** Posledná večerná karta každého hráča. */
    public Map<String, Evening.Card> evenings = new LinkedHashMap<>();
    public FairPrice fair = new FairPrice();

    /** Ako noviny a operátor menia dopyt po tovare (1 = bežný); dodá ho míľnik 4. */
    public transient java.util.function.BiFunction<String, Long, Double> demand;

    private transient long used = -2;

    private CityMarket.Supply supply() {
        CityMarket.Supply base = events.supply();
        if (demand == null) return base;
        return (good, day) -> {
            CityMarket.Change x = base.at(good, day);
            return new CityMarket.Change(x.supply(), x.demand() * demand.apply(good, day), x.shock());
        };
    }

    /** Napojí predajne, trhoviská a udalosti na NPC ekonomiku a trh (lacné, len odkazy). */
    public void wire(Supplier<Finance.Ctx> ctx, CommerceRules rules, sk.realms.economy.core.EconomyState economy, sk.realms.economy.npc.NpcEconomy npc) {
        economy.market().setSupply(supply());
        economy.market().setFundInflation(fair::inflationBps);
        economy.companies().setStocked(id -> shops.shops.containsKey(id) && shops.shops.get(id).stock() > 0);
        npc.setShops(port(ctx, rules));
    }

    public ShopPort port(Supplier<Finance.Ctx> ctx, CommerceRules rules) {
        return new ShopPort() {
            @Override public List<Storefront> open(Sector sector, long unitPrice) { return shops.shops.isEmpty() ? List.of() : shops.fronts(ctx.get(), rules, sector, unitPrice); }
            @Override public Live live() {
                // Len raz za dávku: pri dobiehaní viacerých dní patrí dnešok prvému z nich.
                if (used == live.day || live.upTo <= 0) return Live.NONE;
                used = live.day;
                return new Live(live.covered(), live.units, live.spent);
            }
            @Override public double nameOf(NpcFirm f) { return shops.npcNames.getOrDefault(f.id(), 0.5); }
            @Override public double nearBonus(NpcFirm f) { return places.nearBonus(f.id()); }
        };
    }

    /** Denná dávka po NPC ekonomike, burze a míľniku 2. */
    public void onNewDay(Finance.Ctx c, CommerceRules r) {
        shops.onNewDay(c, r);
        live.begin(c.day());
        places.onNewDay(c, r);
        directors.onNewDay(c, r, this);
        forwards.onNewDay(c, r);
        events.onNewDay(c.events(), c.random(), c.day(), r.eventBps());
        deals.onNewDay(c.day());
        lastDay = c.day();
    }

    /**
     * Cena tovaru očistená o vplyv jedného hráča. Čo jeden hráč zobchoduje nad stropom objemu dňa (obchody spolu so spotrebou
     * mesta), do ceny pre fondy sa nezapočíta. Skutočná cena trhu sa nemení.
     */
    public static final class FairPrice {
        /** Očistená cena podľa tovaru (stotiny eura) a posledných 8 hodnôt košíka v bázických bodoch. */
        public Map<String, Double> price = new LinkedHashMap<>();
        public List<Long> basket = new ArrayList<>();
        /** Dni, keď hráč prekročil strop (posledných 28), a kedy to CB naposledy zverejnila. */
        public Map<String, List<Long>> strikes = new LinkedHashMap<>();
        public Map<String, Long> published = new LinkedHashMap<>();
        /** Najväčší podiel hráča na obchode s jedným tovarom včera, v bázických bodoch. */
        public Map<String, Integer> share = new LinkedHashMap<>();
        public long lastDay = -1;
        static final int STRIKES = 3;

        public void onNewDay(CityMarket market, MarketRules rules, int capBps, long day, java.util.function.BiConsumer<String, Integer> publish) {
            lastDay = day;
            share.clear();
            double sum = 0;
            int n = 0;
            Map<String, Boolean> over = new HashMap<>();
            for (MarketGood g : rules.goods()) {
                List<CityMarket.DayStat> h = market.history(g.id());
                if (h.isEmpty()) continue;
                CityMarket.DayStat last = h.getLast();
                long volume = last.volume() + g.dailyConsumption();
                int part = volume == 0 ? 0 : (int) (last.topTrader() * 10_000 / volume);
                String who = market.topTrader(g.id());
                if (player(who) || who.startsWith("shop:")) {
                    share.merge(who, part, Math::max);
                    if (part > capBps && player(who)) over.put(who, true);
                } else {
                    part = 0;
                }
                double old = price.getOrDefault(g.id(), (double) last.mid());
                double step = last.mid() - old;
                // Do stropu sa zmena počíta celá, nad ním len povolená časť. Nečistý zvyšok sa dorovnáva pomaly.
                old += part <= capBps ? (Math.abs(step) < 1 ? step : stained(day) ? step / 7 : step) : step / 7 * capBps / part;
                price.put(g.id(), old);
                sum += old * 10_000 / g.basePrice();
                n++;
            }
            basket.add(n == 0 ? 10_000L : Math.round(sum / n));
            while (basket.size() > 8) basket.removeFirst();
            strikes.values().forEach(d -> d.removeIf(x -> x < day - 28));
            for (String who : over.keySet()) {
                List<Long> d = strikes.computeIfAbsent(who, k -> new ArrayList<>());
                d.add(day);
                if (d.size() >= STRIKES && day - published.getOrDefault(who, -100L) >= 28) {
                    published.put(who, day);
                    publish.accept(who, d.size());
                }
            }
            strikes.values().removeIf(List::isEmpty);
        }

        /** Prekročil niekto strop za posledných 7 dní? Vtedy sa rozdiel nedorovná skokom. */
        private boolean stained(long day) { return strikes.values().stream().anyMatch(d -> d.stream().anyMatch(x -> x >= day - 7)); }

        private static boolean player(String who) { return who.length() == 36 && who.charAt(8) == '-'; }

        public long inflationBps(int days) {
            int back = Math.min(days, basket.size() - 1);
            if (back <= 0) return 0;
            long then = basket.get(basket.size() - 1 - back);
            return then == 0 ? 0 : (basket.getLast() - then) * 10_000 / then;
        }
    }
}
