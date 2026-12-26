package sk.realms.economy.commerce;

import sk.realms.economy.npc.Appeal;
import sk.realms.economy.npc.Crowd;
import sk.realms.economy.npc.HouseholdClass;

/**
 * Odhad jedného tovaru na jeden deň pri ľubovoľnej cene. Rovnaký vzorec, akým ľudia naozaj nakupujú ({@link ShopLive}); okno
 * podniku ho dostane celý, takže odhad sa mení hneď pri písaní ceny.
 */
public final class Forecast {
    public double[] demand = new double[3];
    public double[] rivals = new double[3];
    /** Vlastnosti podniku v poradí {@link Appeal.Traits}. */
    public double[] traits = new double[Appeal.TRAITS];
    public double size;
    public long avg;
    public int unit = 1;
    /** Koľko kusov si jeden človek berie naraz. */
    public int pack = 1;
    /** Bežná cena kusu v meste. */
    public long usual;
    /** Koľko kusov denne stihnú predať ľudia za pultom. */
    public double can;
    /** Náklad na kus v eurách bez nájmu a nájom z tržby v bázických bodoch. */
    public double cost;
    public int rentBps;

    public static Forecast of(Crowd crowd, Appeal.Traits t, double size, int unit, int pack, long usual, double can, double cost, int rentBps) {
        Forecast f = new Forecast();
        f.demand = crowd.demand();
        f.rivals = crowd.rivals();
        f.traits = t.values();
        f.size = size;
        f.avg = crowd.avg();
        f.unit = Math.max(1, unit);
        f.pack = Math.max(1, pack);
        f.usual = usual;
        f.can = can;
        f.cost = cost;
        f.rentBps = rentBps;
        return f;
    }

    /** Koľko kusov by sa za túto cenu kúpilo a koľko by ich ostalo ležať, lebo sú drahé. */
    public double[] people(long price) {
        double buy = 0, come = 0;
        if (avg <= 0) return new double[2];
        Appeal.Traits t = new Appeal.Traits(traits[0], traits[1], traits[2], traits[3], traits[4]);
        double ratio = price * 10_000.0 / (avg * (double) unit);
        for (HouseholdClass c : HouseholdClass.values()) {
            int k = c.ordinal();
            double w = Appeal.weight(c, t, size, ratio), usually = Appeal.weight(c, t, size, Math.min(1, ratio));
            if (rivals[k] + w > 0) buy += demand[k] * w / (rivals[k] + w) / unit;
            if (rivals[k] + usually > 0) come += demand[k] * usually / (rivals[k] + usually) / unit;
        }
        return new double[]{buy, Math.max(0, come - buy)};
    }

    /** Koľko ľudí s nákupom odíde. */
    public double buyers(long price) { return sold(price) / pack; }

    public double sold(long price) { return Math.min(can, people(price)[0]); }

    /** Zisk z tohto tovaru za deň, bez miezd a reklamy. */
    public long profit(long price) { return Math.round(sold(price) * (price * (1 - rentBps / 10_000.0) - cost)); }

    /** Cena s najvyšším odhadom zisku. */
    public long best() {
        long best = Math.max(1, usual), top = Math.max(4, usual * 3), step = Math.max(1, usual / 40);
        for (long p = step; p <= top; p += step) if (profit(p) > profit(best)) best = p;
        return best;
    }
}
