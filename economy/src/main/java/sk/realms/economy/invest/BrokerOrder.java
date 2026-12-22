package sk.realms.economy.invest;

/**
 * Pokyn maklérovi z maklérskej knihy: vykoná sa pri najbližšom novom dni za novú cenu. Peniaze sa vopred neblokujú;
 * ak pri vykonaní chýbajú, pokyn prepadne a dôvod ostane v zozname.
 */
public final class BrokerOrder {
    public long id;
    public String account = "";
    public String listing = "";
    /** Názov firmy v čase pokynu (kľúč prekladu pri NPC firme). */
    public String name = "";
    public boolean npc;
    public boolean buy;
    public long shares;
    /** Investičná spoločnosť, ktorá pokyn vykoná; prázdne = Mestská investičná. */
    public String broker = "";
    public long day;
    /** Deň vykonania alebo odmietnutia, −1 = čaká. */
    public long doneDay = -1;
    public InvestMarket.Refusal refusal = InvestMarket.Refusal.NONE;
    /** Zaplatené alebo prijaté peniaze spolu s poplatkom. */
    public long amount;
    public long fee;

    public boolean pending() { return doneDay < 0; }
}
