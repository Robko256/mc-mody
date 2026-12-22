package sk.realms.economy.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Hodnoty z configu, ktoré operátor prepísal cisárskou pečaťou (docs/economy/34). Drží ich uložený stav sveta; sem sa na serveri
 * len premietnu, aby ich každá časť Economy čítala rovnako. Bez zásahu je mapa prázdna.
 */
public final class Tuning {
    private static volatile Map<String, Long> values = Map.of();
    /** Koľkonásobok základnej ceny má tovar ({@code minecraft:bread → 1,5}). */
    private static volatile Map<String, Double> prices = Map.of();

    private Tuning() {
    }

    public static void set(Map<String, Long> tuned, Map<String, Double> priceFactors) {
        values = tuned.isEmpty() ? Map.of() : Map.copyOf(tuned);
        prices = priceFactors.isEmpty() ? Map.of() : Map.copyOf(priceFactors);
    }

    public static void clear() { set(Map.of(), Map.of()); }

    public static long get(String key, long normal) { return values.getOrDefault(key, normal); }

    public static int get(String key, int normal) { return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, get(key, (long) normal))); }

    public static MarketRules market(MarketRules r) {
        if (values.isEmpty() && prices.isEmpty()) return r;
        List<MarketGood> goods = r.goods();
        if (!prices.isEmpty()) {
            goods = new ArrayList<>();
            for (MarketGood g : r.goods()) {
                double f = prices.getOrDefault(g.id(), 1.0);
                goods.add(f == 1.0 ? g : new MarketGood(g.id(), g.category(), Math.max(1, Math.round(g.basePrice() * f)), g.targetStock(), g.dailyConsumption()));
            }
        }
        return new MarketRules(List.copyOf(goods), r.spreadBps(), r.elasticityPct(), r.minFactorPct(), r.maxFactorPct(), r.maxStockPct(),
                get("market.fee", r.feeBps()), r.orderDays(), r.maxOrders(), r.npcSupplyPct(), r.reversionPct(), r.cityBudget(), r.cityDebtLimit(), r.historyDays());
    }
}
