package sk.realms.civilization.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Nastavenia servera ({@code serverconfig/realms_civilization-server.toml}). Čísla sú návrh na testovanie,
 * nie schválený balans (docs/civilization/12-milnik-c1-osada.md).
 */
public final class CivilizationConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue TERRITORY_RADIUS;
    public static final ModConfigSpec.IntValue MAX_TERRITORY;
    public static final ModConfigSpec.IntValue DECAY;
    public static final ModConfigSpec.IntValue NUTRITION_PER_DAY;
    public static final ModConfigSpec.IntValue FOOD_RESERVE_DAYS;
    public static final ModConfigSpec.IntValue LOW_FOOD_DAYS;
    public static final ModConfigSpec.IntValue MAX_POPULATION;
    public static final ModConfigSpec.IntValue TICKS_PER_BLOCK;
    public static final ModConfigSpec.IntValue CREW;
    public static final ModConfigSpec.IntValue ROAD_WIDTH;
    public static final ModConfigSpec.IntValue MAX_BODIES;
    public static final ModConfigSpec.IntValue BODY_RANGE;
    public static final ModConfigSpec.IntValue WORK_SPEED;
    public static final ModConfigSpec.IntValue GROWTH_SPEED;
    public static final ModConfigSpec.IntValue HUNGER_DAYS;
    public static final ModConfigSpec.BooleanValue DEATH;
    public static final ModConfigSpec.BooleanValue FIRST_TOWN;

    public static final ModConfigSpec.EnumValue<Underworld> UNDERWORLD;
    public static final ModConfigSpec.BooleanValue PRESS_PLAYERS;

    /** Koľko podsvetia je vo svete. */
    public enum Underworld { FULL, NO_SUBSTANCES, OFF }

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Osada").push("settlement");
        TERRITORY_RADIUS = b.comment("Polomer územia okolo radnice v blokoch (48 = štvorec 97 × 97).")
                .defineInRange("territory_radius", 48, 8, 256);
        MAX_TERRITORY = b.comment("Najväčší polomer, na ktorý sa dá územie rozšíriť.").defineInRange("max_territory", 128, 8, 256);
        MAX_POPULATION = b.comment("Technická poistka počtu obyvateľov jednej osady (nie herný limit).")
                .defineInRange("max_population", 1000, 2, 5000);
        FIRST_TOWN = b.comment("Nový svet začína s hotovým mestom, pekárňou hráča a konkurentom oproti nej. Vypnuté = prázdny svet (mesto potom postaví operátor príkazom /mesto).")
                .define("first_town", true);
        b.pop();
        b.comment("Jedlo a príchod obyvateľov").push("population");
        NUTRITION_PER_DAY = b.comment("Výživa, ktorú zje jeden obyvateľ za herný deň (chlieb = 5, pečené hovädzie = 8).")
                .defineInRange("nutrition_per_day", 6, 1, 40);
        FOOD_RESERVE_DAYS = b.comment("Nový obyvateľ príde, len ak jedlo v sklade vystačí na toľko dní aj s ním.")
                .defineInRange("food_reserve_days", 2, 0, 30);
        HUNGER_DAYS = b.comment("Po toľkých dňoch hladu obyvateľ z osady odíde (zakladatelia nikdy).")
                .defineInRange("hunger_days", 3, 1, 100);
        LOW_FOOD_DAYS = b.comment("Upozornenie „málo jedla“, ak zásoba vystačí na menej dní.")
                .defineInRange("low_food_days", 2, 1, 30);
        b.pop();
        b.comment("Stavby").push("building");
        TICKS_PER_BLOCK = b.comment("Koľko tickov robí jeden staviteľ na jednom bloku (10 = malý dom za jeden herný deň).")
                .defineInRange("ticks_per_block", 10, 1, 200);
        CREW = b.comment("Najviac staviteľov na jednej stavbe.").defineInRange("crew", 3, 1, 8);
        DECAY = b.comment("Rýchlosť chátrania budov v percentách (0 = nechátrajú).").defineInRange("decay", 100, 0, 1000);
        ROAD_WIDTH = b.comment("Šírka automatických ciest v blokoch.").defineInRange("road_width", 3, 1, 3);
        b.pop();
        b.comment("Ľudia a rodiny").push("people");
        DEATH = b.comment("Obyvatelia umierajú vekom (od 60 rokov). Vypnuté = zostarnú, ale nezomrú.").define("death", true);
        b.pop();
        b.comment("Práca a jedlo").push("work");
        WORK_SPEED = b.comment("Rýchlosť práce na statku, v lese, v kuchyni a pivovare v percentách.").defineInRange("work_speed", 100, 10, 1000);
        GROWTH_SPEED = b.comment("Rýchlosť rastu úrody a stromov na pozemkoch osady v percentách.").defineInRange("growth_speed", 100, 10, 1000);
        b.pop();
        b.comment("Podsvetie").push("underworld");
        UNDERWORLD = b.comment("FULL = plné, NO_SUBSTANCES = bez látok, OFF = vypnuté (kamenný palác sa nedá postaviť ani otvoriť).").defineEnum("mode", Underworld.FULL);
        PRESS_PLAYERS = b.comment("Smú sa vydierať aj hráči hernými faktami (nikdy nie čet ani inventár)?").define("press_players", true);
        b.pop();
        b.comment("Výkon").push("performance");
        MAX_BODIES = b.comment("Najviac postáv obyvateľov naraz vo svete. Ostatní žijú a pracujú ako záznamy.").defineInRange("max_bodies", 60, 2, 400);
        BODY_RANGE = b.comment("Do akej vzdialenosti od hráča (v blokoch) sa obyvatelia objavujú.").defineInRange("body_range", 64, 16, 160);
        b.pop();
        SPEC = b.build();
    }

    private CivilizationConfig() {
    }

    private static int get(ModConfigSpec.IntValue v) {
        return SPEC.isLoaded() ? v.get() : v.getDefault();
    }

    public static int maxTerritory() { return get(MAX_TERRITORY); }
    public static int decay() { return get(DECAY); }
    public static int territoryRadius() { return get(TERRITORY_RADIUS); }
    public static int nutritionPerDay() { return get(NUTRITION_PER_DAY); }
    public static int foodReserveDays() { return get(FOOD_RESERVE_DAYS); }
    public static int lowFoodDays() { return get(LOW_FOOD_DAYS); }
    public static int ticksPerBlock() { return get(TICKS_PER_BLOCK); }
    public static int crew() { return get(CREW); }
    public static int roadWidth() { return get(ROAD_WIDTH); }
    public static boolean firstTown() { return SPEC.isLoaded() ? FIRST_TOWN.get() : FIRST_TOWN.getDefault(); }
    public static boolean death() { return SPEC.isLoaded() ? DEATH.get() : DEATH.getDefault(); }
    public static boolean underworld() { return (SPEC.isLoaded() ? UNDERWORLD.get() : UNDERWORLD.getDefault()) != Underworld.OFF; }
    /** Sú vo svete látky a návyk? */
    public static boolean substances() { return (SPEC.isLoaded() ? UNDERWORLD.get() : UNDERWORLD.getDefault()) == Underworld.FULL; }
    public static boolean pressPlayers() { return SPEC.isLoaded() ? PRESS_PLAYERS.get() : PRESS_PLAYERS.getDefault(); }
    public static int hungerDays() { return get(HUNGER_DAYS); }
    public static int workSpeed() { return get(WORK_SPEED); }
    public static int growthSpeed() { return get(GROWTH_SPEED); }
    public static int maxBodies() { return get(MAX_BODIES); }
    public static int bodyRange() { return get(BODY_RANGE); }
    public static int maxPopulation() { return get(MAX_POPULATION); }
}
