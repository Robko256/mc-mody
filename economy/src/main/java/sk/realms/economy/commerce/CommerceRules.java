package sk.realms.economy.commerce;

import java.util.List;

/**
 * Čísla míľnika 3 (config {@code realms_economy-obchod.toml}); ladia sa v audite.
 *
 * @param products       tovar, ktorý domácnosti kupujú v predajniach
 * @param serveOwner     koľko zákazníkov denne obslúži majiteľ sám
 * @param serveWorker    koľko zákazníkov denne pridá jeden predavač
 * @param shopRent       nájom jednej predajne za deň (mestu)
 * @param materialsBps   príplatok za suroviny podľa úrovne (z bežnej ceny predaného kusu)
 * @param equipmentCost  cena ďalšej úrovne vybavenia
 * @param advertCost     reklama za deň podľa úrovne (mestu za plagáty a vyvolávača; neskôr vydavateľstvu)
 * @param placeRadius    do koľkých blokov od brány patria stánky súkromnému trhovisku
 * @param stallUpkeep    údržba a stráž jedného stánku za 7 dní
 * @param tenantTradeBps akú časť tržieb NPC nájomca urobí v stánku
 * @param eventBps       šanca novej udalosti na trhu za deň
 * @param forwardBps     záloha dodávky vopred z oboch strán
 * @param serveUnit      jeden obslúžený zákazník kúpi toľkoto dennej potreby (stotiny); drahší tovar tak zaberie viac kapacity
 * @param skillServePct  o koľko % viac ľudí obslúži majster než nevyučený predavač (0 = zručnosť na počet nevplýva)
 * @param rentBps        nájom predajne z tržby (bázické body; platí sa mestu, to ho vracia domácnostiam)
 * @param wholesalePct   veľkoobchod: mestskí výrobcovia dodajú tovar predajni za toľko % bežnej ceny v meste (0 = len z trhoviska)
 * @param influenceBps   najväčší podiel jedného hráča na obchode s tovarom, ktorý sa počíta do fondov
 */
public record CommerceRules(List<ShopProduct> products, int serveOwner, int serveWorker, long shopRent, List<Integer> materialsBps,
                            List<Long> equipmentCost, List<Long> advertCost, int placeRadius, long stallUpkeep, int tenantTradeBps,
                            int eventBps, int forwardBps, int influenceBps, int skillServePct, int serveUnit, int rentBps, int wholesalePct) {
    /** Nájom, vybavenie, reklama a údržba stánku pri inej cenovej hladine mesta. */
    public CommerceRules scaled(int bps) {
        if (bps == 10_000) return this;
        return new CommerceRules(products, serveOwner, serveWorker, sk.realms.economy.core.PriceLevel.scale(shopRent, bps), materialsBps,
                sk.realms.economy.core.PriceLevel.scale(equipmentCost, bps), sk.realms.economy.core.PriceLevel.scale(advertCost, bps), placeRadius,
                sk.realms.economy.core.PriceLevel.scale(stallUpkeep, bps), tenantTradeBps, eventBps, forwardBps, influenceBps, skillServePct, serveUnit,
                rentBps, wholesalePct);
    }

    public static final CommerceRules DEFAULTS = new CommerceRules(ShopProduct.DEFAULTS, 20, 25, 10, List.of(0, 600, 1_400),
            List.of(400L, 1_500L, 5_000L), List.of(0L, 20L, 60L, 150L), 24, 30, 1_500, 1_400, 1_000, 2_000, 150, 35, 1_000, 45);

    public ShopProduct product(String item) {
        for (ShopProduct p : products) if (p.item().equals(item)) return p;
        return Wares.extra(item);
    }
}
