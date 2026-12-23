package sk.realms.civilization.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Nastavenia servera ({@code serverconfig/realms_civilization-server.toml}). Čísla sú návrh na testovanie,
 * nie schválený balans (docs/civilization/12-milnik-c1-osada.md).
 */
public final class CivilizationConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue TERRITORY_RADIUS;
    public static final ModConfigSpec.IntValue NUTRITION_PER_DAY;
    public static final ModConfigSpec.IntValue FOOD_RESERVE_DAYS;
    public static final ModConfigSpec.IntValue LOW_FOOD_DAYS;
    public static final ModConfigSpec.IntValue MAX_POPULATION;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Osada").push("settlement");
        TERRITORY_RADIUS = b.comment("Polomer územia okolo radnice v blokoch (48 = štvorec 97 × 97).")
                .defineInRange("territory_radius", 48, 8, 256);
        MAX_POPULATION = b.comment("Technická poistka počtu obyvateľov jednej osady (nie herný limit).")
                .defineInRange("max_population", 200, 2, 2000);
        b.pop();
        b.comment("Jedlo a príchod obyvateľov").push("population");
        NUTRITION_PER_DAY = b.comment("Výživa, ktorú zje jeden obyvateľ za herný deň (chlieb = 5, pečené hovädzie = 8).")
                .defineInRange("nutrition_per_day", 6, 1, 40);
        FOOD_RESERVE_DAYS = b.comment("Nový obyvateľ príde, len ak jedlo v sklade vystačí na toľko dní aj s ním.")
                .defineInRange("food_reserve_days", 2, 0, 30);
        LOW_FOOD_DAYS = b.comment("Upozornenie „málo jedla“, ak zásoba vystačí na menej dní.")
                .defineInRange("low_food_days", 2, 1, 30);
        b.pop();
        SPEC = b.build();
    }

    private CivilizationConfig() {
    }

    private static int get(ModConfigSpec.IntValue v) {
        return SPEC.isLoaded() ? v.get() : v.getDefault();
    }

    public static int territoryRadius() { return get(TERRITORY_RADIUS); }
    public static int nutritionPerDay() { return get(NUTRITION_PER_DAY); }
    public static int foodReserveDays() { return get(FOOD_RESERVE_DAYS); }
    public static int lowFoodDays() { return get(LOW_FOOD_DAYS); }
    public static int maxPopulation() { return get(MAX_POPULATION); }
}
