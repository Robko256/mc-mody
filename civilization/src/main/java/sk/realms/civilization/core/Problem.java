package sk.realms.civilization.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Konkrétny problém osady s dôvodom a riešením (zobrazí radnica). Hráč má vidieť, prečo niečo nejde, nie hádať.
 */
public enum Problem {
    NO_TOWN_HALL, NO_WAREHOUSE, HOMELESS, HUNGRY, NO_FOOD, LOW_FOOD, WAREHOUSE_FULL, NO_BUILDER, NO_MATERIAL, LEAVING, IDLE_WORK, GLOOMY, SICK, UNPAID, SHABBY, NO_GUARDS;

    public String translationKey() {
        return "realms_civilization.problem." + name().toLowerCase();
    }

    public record Entry(Problem problem, int value) {
    }

    public static List<Entry> collect(Settlement s, int homeless, int hungry, long foodDaysTenths, int freeSlots, int lowFoodDays) {
        List<Entry> out = new ArrayList<>();
        if (!s.townHall()) out.add(new Entry(NO_TOWN_HALL, 0));
        if (s.warehouses().isEmpty()) out.add(new Entry(NO_WAREHOUSE, 0));
        if (homeless > 0) out.add(new Entry(HOMELESS, homeless));
        if (hungry > 0) out.add(new Entry(HUNGRY, hungry));
        else if (!s.warehouses().isEmpty() && foodDaysTenths == 0) out.add(new Entry(NO_FOOD, 0));
        else if (!s.warehouses().isEmpty() && foodDaysTenths > 0 && foodDaysTenths < lowFoodDays * 10L) out.add(new Entry(LOW_FOOD, (int) (foodDaysTenths / 10)));
        if (!s.warehouses().isEmpty() && freeSlots == 0) out.add(new Entry(WAREHOUSE_FULL, 0));
        return out;
    }
}
