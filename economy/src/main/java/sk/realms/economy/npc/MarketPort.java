package sk.realms.economy.npc;

/**
 * Rozhranie medzi NPC domácnosťami a trhom v meste (míľnik „trh“, docs/economy/05). NPC ekonomika nesiaha na súbory
 * trhu; trh sa sem pripojí cez {@link NpcEconomy#setMarket(MarketPort)}.
 *
 * <p>Smer NPC → trh: denná spotreba obyvateľov po sektoroch (trh z nej robí cenu podľa „spotreby obyvateľov“).
 * Smer trh → NPC: cenový index sektora (udalosti, nedostatok tovaru), ktorým sa násobia ceny NPC firiem.</p>
 */
public interface MarketPort {
    /** Bez trhu: index 100 %, spotreba sa nikam nehlási. */
    MarketPort NONE = new MarketPort() {
        @Override public int priceIndexBps(String city, Sector sector, long day) { return 10_000; }
        @Override public void reportConsumption(String city, Sector sector, long units, long money, long day) { }
    };

    /** Cenový index sektora v bázických bodoch (10 000 = 100 %). Volá sa raz za herný deň. */
    int priceIndexBps(String city, Sector sector, long day);

    /**
     * Hlásenie dennej spotreby domácností.
     *
     * @param units spotrebované množstvo v stotinách jednotky
     * @param money zaplatené zlaté
     */
    void reportConsumption(String city, Sector sector, long units, long money, long day);
}
