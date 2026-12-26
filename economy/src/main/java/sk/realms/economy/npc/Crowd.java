package sk.realms.economy.npc;

/**
 * Ľudia mesta, ktorí dnes chcú tovar jedného sektora: z toho sa počíta predaj naživo aj odhad pri zmene ceny.
 *
 * @param avg    bežná cena jednotky v meste (stotiny eura)
 * @param demand dopyt za celý deň podľa triedy domácností (stotiny jednotky)
 * @param rivals spoločná váha mestských firiem pri výbere podľa triedy ({@link Appeal#weight})
 */
public record Crowd(long avg, double[] demand, double[] rivals) {
    public static final Crowd NONE = new Crowd(0, new double[3], new double[3]);
}
