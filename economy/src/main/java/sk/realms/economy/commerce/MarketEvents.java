package sk.realms.economy.commerce;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.EventJournal;
import sk.realms.economy.core.EventVisibility;

/**
 * Náhodné udalosti na trhu mesta: menia zásobu, nie cenu; cenu z nej urobí trh. Deň vopred visí na nástenke náznak, ktorý
 * nehovorí ani silu, ani dĺžku.
 */
public final class MarketEvents {
    /**
     * Druh udalosti. Texty {@code realms_economy.board.news.market_<hint|start|end>.<key>}.
     */
    public enum Kind {
        DROUGHT(-1, 25, 15, 100, "wheat", "carrot", "potato"),
        MILL_FIRE(-1, 40, 0, 100, "bread"),
        SAWMILL_FIRE(-1, 35, 20, 100, "oak_log"),
        MINE_COLLAPSE(-1, 30, 15, 100, "iron_ingot", "coal"),
        SHEEP_PLAGUE(-1, 30, 10, 100, "white_wool", "leather"),
        BUILDING_BOOM(-1, 10, 90, 260, "bricks", "glass", "cobblestone"),
        CITY_FEAST(-1, 5, 100, 220, "bread", "potato", "carrot"),
        RICH_HARVEST(1, 45, 190, 100, "wheat", "carrot", "potato"),
        NEW_VEIN(1, 50, 210, 100, "iron_ingot", "coal"),
        MERCHANT_SHIP(1, 60, 130, 100, "leather", "white_wool", "emerald");

        /** −1 = tovaru ubudne, 1 = pribudne. */
        public final int sign;
        /** O koľko % cieľovej zásoby sa zásoba zmení v prvý deň. */
        final int shockPct;
        /** Dodávka a spotreba počas udalosti v % bežnej. */
        final int supplyPct;
        final int demandPct;
        public final List<String> goods;

        Kind(int sign, int shockPct, int supplyPct, int demandPct, String... goods) {
            this.sign = sign;
            this.shockPct = shockPct;
            this.supplyPct = supplyPct;
            this.demandPct = demandPct;
            this.goods = java.util.Arrays.stream(goods).map(g -> "minecraft:" + g).toList();
        }

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** Udalosť od dňa {@code start} do {@code end} vrátane; {@code force} = sila v % (70 až 130). */
    public record Event(Kind kind, long start, long end, int force) {
        public boolean on(long day) { return day >= start && day <= end; }
    }

    public List<Event> events = new ArrayList<>();
    public static final int MAX_AT_ONCE = 2;

    /** Zmena zásobovania pre dávku trhu. */
    public CityMarket.Supply supply() {
        return (good, day) -> {
            double supply = 1, demand = 1, shock = 0;
            for (Event e : events) {
                if (!e.on(day) || !e.kind.goods.contains(good)) continue;
                double f = e.force / 100.0;
                supply *= Math.max(0, 1 + (e.kind.supplyPct / 100.0 - 1) * f);
                demand *= Math.max(0, 1 + (e.kind.demandPct / 100.0 - 1) * f);
                if (e.start == day) shock += e.kind.sign * e.kind.shockPct / 100.0 * f;
            }
            return new CityMarket.Change(supply, demand, shock);
        };
    }

    void onNewDay(EventJournal journal, Random rnd, long day, int chanceBps) {
        for (Event e : events) {
            if (e.start == day) say(journal, day, "market_start", e.kind);
            if (e.end + 1 == day) say(journal, day, "market_end", e.kind);
        }
        events.removeIf(e -> e.end < day);
        if (events.size() >= MAX_AT_ONCE || rnd.nextInt(10_000) >= chanceBps) return;
        Kind kind = Kind.values()[rnd.nextInt(Kind.values().length)];
        // Dve udalosti s tým istým tovarom naraz by sa rušili alebo násobili.
        for (Event e : events) if (!java.util.Collections.disjoint(e.kind.goods, kind.goods)) return;
        plan(journal, kind, day, 3 + rnd.nextInt(6), 70 + rnd.nextInt(61));
    }

    /** Naplánuje udalosť na zajtra a dá na nástenku náznak. */
    public void plan(EventJournal journal, Kind kind, long day, int days, int force) {
        events.add(new Event(kind, day + 1, day + days, force));
        say(journal, day, "market_hint", kind);
    }

    private static void say(EventJournal journal, long day, String type, Kind kind) {
        journal.record(day, type, EventVisibility.PUBLIC, "", kind.sign, Map.of("kind", kind.key()));
    }
}
