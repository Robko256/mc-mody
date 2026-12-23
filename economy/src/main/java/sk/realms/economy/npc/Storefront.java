package sk.realms.economy.npc;

/** Jeden tovar v predajni hráča na jeden deň: ponuka pre NPC domácnosti a po dávke výsledok po triedach. */
public final class Storefront {
    /** Spoločná kapacita predavačov jednej firmy: koľko dennej potreby (stotiny jednotky) dnes ešte stihnú predať. */
    public static final class Till {
        public int left;

        public Till(int left) { this.left = left; }
    }

    public final String account;
    public final Appeal.Traits traits;
    /** Koľko dennej potreby pokryje jeden kus (stotiny jednotky). */
    public final int unit;
    /** Cena kusu v celých eurách. */
    public final long price;
    public final int stock;
    public final Till till;
    /** Veľkosť predajne v pracovníkoch mestskej firmy. */
    public final double size;

    /** Výsledok podľa triedy: prišli (kúpili by za bežnú cenu), chceli za túto cenu, kúpili. */
    public final int[] visitors = new int[3];
    public final int[] wanted = new int[3];
    public final int[] bought = new int[3];

    public Storefront(String account, Appeal.Traits traits, int unit, long price, int stock, Till till, double size) {
        this.account = account;
        this.traits = traits;
        this.unit = Math.max(1, unit);
        this.price = Math.max(1, price);
        this.stock = Math.max(0, stock);
        this.till = till;
        this.size = size;
    }

    public int sold() { return bought[0] + bought[1] + bought[2]; }
}
