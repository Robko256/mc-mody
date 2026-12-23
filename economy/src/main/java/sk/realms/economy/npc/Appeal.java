package sk.realms.economy.npc;

/**
 * Prečo si zákazník vyberie práve túto firmu (docs/economy/32, „Ako si zákazníci vyberajú“). Rovnaký vzorec pre NPC firmy aj
 * predajne hráčov: kvalita, dobré meno, tovar na sklade, blízkosť, reklama a cena. Každá trieda domácností ich váži inak;
 * výsledkom sú podiely na trhu, nie víťaz berie všetko.
 */
public final class Appeal {
    /** Vlastnosti firmy v rozsahu 0 až 1 ({@link #TRAITS} v tomto poradí). */
    public record Traits(double quality, double name, double stock, double near, double advert) {
        public Traits {
            quality = clamp(quality);
            name = clamp(name);
            stock = clamp(stock);
            near = clamp(near);
            advert = clamp(advert);
        }

        public double[] values() { return new double[]{quality, name, stock, near, advert}; }
    }

    public static final int TRAITS = 5;
    /** Vlastnosť 0,5 je „bežná firma“; k nej sa vzťahuje hodnota za peniaze. */
    private static final double USUAL = 0.5;
    /** Váhy vlastností podľa triedy (riadok = chudobní, stredná trieda, bohatí; súčet 1). */
    private static final double[][] WEIGHT = {
            {0.25, 0.20, 0.25, 0.25, 0.05},
            {0.35, 0.25, 0.20, 0.10, 0.10},
            {0.40, 0.35, 0.10, 0.05, 0.10}};
    /** Ako veľmi trieda hľadí na cenu a ako veľmi na to, čo za ňu dostane. */
    private static final double[] PRICE = {2.6, 1.8, 0.8};
    private static final double[] VALUE = {1.0, 1.7, 2.4};
    /** Koľkonásobok bežnej ceny trieda znesie u bežnej firmy; lepšia firma ho posúva vyššie. */
    private static final double[] LIMIT = {1.3, 1.7, 2.3};

    private Appeal() {
    }

    static double clamp(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }

    /** Celková hodnota firmy pre triedu (0 až 1), bez ceny. */
    public static double value(HouseholdClass c, Traits t) {
        double[] w = WEIGHT[c.ordinal()];
        double[] v = t.values();
        double sum = 0;
        for (int i = 0; i < TRAITS; i++) sum += w[i] * v[i];
        return sum;
    }

    /** Najvyšší pomer k bežnej cene, pri ktorom táto trieda ešte nakúpi. */
    public static double limit(HouseholdClass c, Traits t) { return LIMIT[c.ordinal()] * (0.4 + 1.2 * value(c, t)); }

    /**
     * Váha firmy pri výbere triedy.
     *
     * @param size  veľkosť v pracovníkoch (odmocnina, aby veľký nevyhral všetko)
     * @param ratio cena firmy ku bežnej cene v meste (1 = rovnaká)
     */
    public static double weight(HouseholdClass c, Traits t, double size, double ratio) {
        double r = Math.max(0.2, ratio);
        double max = limit(c, t);
        // Do polovice cesty medzi bežnou cenou a hranicou cena neodrádza, potom záujem klesá a na hranici sa stráca.
        double patience = r <= 1 ? 1 : Math.max(0, Math.min(1, 2 * (max - r) / Math.max(0.05, max - 1)));
        return Math.sqrt(Math.max(0, size)) * Math.pow(1 / r, PRICE[c.ordinal()])
                * Math.pow(Math.max(0.05, value(c, t)) / USUAL, VALUE[c.ordinal()]) * patience;
    }
}
