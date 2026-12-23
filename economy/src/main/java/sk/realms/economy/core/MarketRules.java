package sk.realms.economy.core;

import java.util.List;

/**
 * Ilustračné pravidlá mestského trhu a trhoviska (config, sekcia {@code market}).
 *
 * @param goods             katalóg tovarov
 * @param spreadBps         prirážka/zrážka mesta k strednej cene (1000 = 10 %): mesto predáva drahšie a kupuje lacnejšie
 * @param elasticityPct     ako silno cena reaguje na zásobu (70 = cena ~ (cieľ/zásoba)^0,7)
 * @param minFactorPct      najnižšia cena v % základnej (pri veľkom prebytku)
 * @param maxFactorPct      najvyššia cena v % základnej (pri nedostatku)
 * @param maxStockPct       nad túto zásobu (v % cieľovej) mesto už nekupuje
 * @param feeBps            poplatok trhoviska z obchodu medzi hráčmi, platí predávajúci (100 = 1 %), ide do rozpočtu mesta
 * @param orderDays         po koľkých herných dňoch nevybavená objednávka vyprší (zábezpeka/tovar sa vráti)
 * @param maxOrders         max. otvorených objednávok jedného hráča
 * @param npcSupplyPct      dodávka okolitých NPC výrobcov za deň v % spotreby
 * @param reversionPct      ako rýchlo sa zásoba sama vracia k cieľu (% rozdielu za deň)
 * @param cityBudget        rozpočet mesta, ktorý si udržiava; prebytok nad ním spláca dlh u CB
 * @param cityDebtLimit     najväčší dlh mesta u CB (nad ním mesto prestane vykupovať)
 * @param historyDays       koľko dní histórie cien uchovať (graf na nástenke)
 */
public record MarketRules(List<MarketGood> goods, int spreadBps, int elasticityPct, int minFactorPct, int maxFactorPct,
                          int maxStockPct, int feeBps, int orderDays, int maxOrders, int npcSupplyPct, int reversionPct,
                          long cityBudget, long cityDebtLimit, int historyDays) {
    /** Rozpočet mesta na výkup a jeho dlhový strop pri inej cenovej hladine; ceny tovarov sa nemenia. */
    public MarketRules scaled(int bps) {
        if (bps == 10_000) return this;
        return new MarketRules(goods, spreadBps, elasticityPct, minFactorPct, maxFactorPct, maxStockPct, feeBps, orderDays, maxOrders, npcSupplyPct,
                reversionPct, PriceLevel.scale(cityBudget, bps), PriceLevel.scale(cityDebtLimit, bps), historyDays);
    }

    public static final MarketRules DEFAULTS = new MarketRules(MarketGood.DEFAULTS, 1000, 70, 30, 300, 300, 100, 7, 10, 80, 5,
            25_000, 250_000, 28);

    public MarketGood good(String id) {
        for (MarketGood g : goods) if (g.id().equals(id)) return g;
        return null;
    }

    public int indexOf(String id) {
        for (int i = 0; i < goods.size(); i++) if (goods.get(i).id().equals(id)) return i;
        return -1;
    }

    /** Poplatok trhoviska zo sumy (nadol). */
    public long fee(long amount) {
        return amount / 10_000 * feeBps + (amount % 10_000) * feeBps / 10_000;
    }
}
