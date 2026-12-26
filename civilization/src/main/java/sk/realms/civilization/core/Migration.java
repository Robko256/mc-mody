package sk.realms.civilization.core;

/**
 * Príchod nových obyvateľov (regulovaná migrácia). Prisťahovalec príde najviac raz za deň, ak je príchod
 * otvorený, je voľná posteľ a v sklade je jedlo aspoň na {@code reserveDays} dní aj pre neho.
 */
public final class Migration {
    private Migration() {
    }

    public enum Status {
        ARRIVES, REGULATED, CLOSED, NO_TOWN_HALL, NO_FREE_BED, NO_WAREHOUSE, NOT_ENOUGH_FOOD, ALREADY_TODAY, POPULATION_CAP, KEPT_FOR_CHILDREN;

        public String translationKey() {
            return "realms_civilization.migration." + (this == CLOSED ? "closed_status" : name().toLowerCase());
        }
    }

    /** Ako nižšie, ale posledné postele {@code cradles} ostanú deťom, ktoré sa v osade narodia ({@link People#cradles}). */
    public static Status decide(Settlement s, int population, long foodNutrition, long day, int perCitizen, int reserveDays, int maxPopulation, int cradles) {
        Status st = decide(s, population, foodNutrition, day, perCitizen, reserveDays, maxPopulation);
        boolean open = st == Status.ARRIVES || st == Status.REGULATED || st == Status.ALREADY_TODAY;
        return open && Math.min(Housing.freeBeds(s, population), maxPopulation - population) <= cradles ? Status.KEPT_FOR_CHILDREN : st;
    }

    public static Status decide(Settlement s, int population, long foodNutrition, long day,
                                int perCitizen, int reserveDays, int maxPopulation) {
        if (!s.townHall()) return Status.NO_TOWN_HALL;
        if (s.migration() == MigrationMode.CLOSED) return Status.CLOSED;
        if (population >= maxPopulation) return Status.POPULATION_CAP;
        if (Housing.freeBeds(s, population) <= 0) return Status.NO_FREE_BED;
        if (s.warehouses().isEmpty()) return Status.NO_WAREHOUSE;
        if (foodNutrition < (long) (population + 1) * perCitizen * reserveDays) return Status.NOT_ENOUGH_FOOD;
        if (s.migration() == MigrationMode.REGULATED) return Status.REGULATED;
        if (s.lastArrivalDay() >= day) return Status.ALREADY_TODAY;
        return Status.ARRIVES;
    }

    /** Koľko ľudí príde naraz: malá osada jeden denne, väčšie mesto láka viac. */
    public static int arrivals(int population) { return 1 + Math.min(9, population / 25); }
}
