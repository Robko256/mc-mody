package sk.realms.economy.commerce;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.npc.Sector;

/**
 * Čo ktorý podnik predáva (docs/economy/59). Okrem predmetov sveta sú tu aj veci a služby, ktoré predmetom nie sú (izba, liečenie,
 * pivo): majú id {@code realms:…}, na pult sa len pripravia a obrazovka im požičia ikonu.
 */
public final class Wares {
    private static final String OWN = "realms:";
    private static final Map<String, ShopProduct> EXTRA = new LinkedHashMap<>();
    private static final Map<String, String> ICONS = new LinkedHashMap<>();

    static {
        item("carrot", Sector.FOOD, 3);
        item("egg", Sector.FOOD, 3);
        item("milk_bucket", Sector.FOOD, 9);
        item("cod", Sector.FOOD, 7);
        item("salmon", Sector.FOOD, 9);
        item("dried_kelp", Sector.FOOD, 2);
        item("oak_log", Sector.CRAFTS, 2);
        item("oak_planks", Sector.CRAFTS, 1);
        item("charcoal", Sector.CRAFTS, 1);
        item("barrel", Sector.CRAFTS, 4);
        item("campfire", Sector.CRAFTS, 4);
        item("coal", Sector.CRAFTS, 2);
        item("copper_ingot", Sector.CRAFTS, 4);
        item("iron_ingot", Sector.CRAFTS, 7);
        item("gold_ingot", Sector.CRAFTS, 25);
        item("stone_bricks", Sector.CRAFTS, 1);
        item("leather_leggings", Sector.CRAFTS, 24);
        own("beer", Sector.FOOD, 6, "honey_bottle");
        own("wine", Sector.FOOD, 14, "potion");
        own("cider", Sector.FOOD, 8, "honey_bottle");
        own("mead", Sector.FOOD, 11, "experience_bottle");
        own("room", Sector.HOUSING, 60, "white_bed");
        own("room_view", Sector.HOUSING, 110, "light_blue_bed");
        own("suite", Sector.HOUSING, 220, "red_bed");
        own("breakfast", Sector.FOOD, 14, "bread");
        own("checkup", Sector.CRAFTS, 10, "spyglass");
        own("medicine", Sector.CRAFTS, 16, "potion");
        own("surgery", Sector.CRAFTS, 60, "shears");
        own("patrol", Sector.CRAFTS, 14, "lantern");
        own("shop_guard", Sector.CRAFTS, 26, "shield");
        own("escort", Sector.CRAFTS, 48, "iron_sword");
        own("repair", Sector.HOUSING, 50, "ladder");
        own("extension", Sector.HOUSING, 160, "bricks");
        own("garden", Sector.HOUSING, 90, "poppy");
        own("flat", Sector.HOUSING, 80, "oak_door");
        own("town_house", Sector.HOUSING, 200, "iron_door");
        own("workshop_rent", Sector.CRAFTS, 45, "anvil");
        own("crate", Sector.CRAFTS, 6, "chest");
        own("cart_load", Sector.CRAFTS, 30, "chest_minecart");
        own("letter", Sector.CRAFTS, 2, "paper");
    }

    private Wares() {
    }

    private static void item(String id, Sector s, int unit) { EXTRA.put("minecraft:" + id, new ShopProduct("minecraft:" + id, s, unit)); }

    private static void own(String id, Sector s, int unit, String icon) {
        EXTRA.put(OWN + id, new ShopProduct(OWN + id, s, unit));
        ICONS.put(OWN + id, "minecraft:" + icon);
    }

    /** Vec bez predmetu (služba, nápoj): nedá sa vziať do ruky. */
    public static boolean intangible(String id) { return id.startsWith(OWN); }

    /** Predmet, ktorého obrázok vec ukazuje; predmety sveta ukazujú seba. */
    public static String icon(String id) { return ICONS.getOrDefault(id, id); }

    /** Kľúč názvu veci bez predmetu. */
    public static String nameKey(String id) { return "realms_economy.ware." + id.substring(OWN.length()); }

    static ShopProduct extra(String id) { return EXTRA.get(id); }

    private static List<String> ids(String... all) { return java.util.Arrays.stream(all).map(x -> x.startsWith(OWN) ? x : "minecraft:" + x).toList(); }

    private static final Map<CompanyType, List<String>> SOLD = new java.util.EnumMap<>(CompanyType.class);

    static {
        SOLD.put(CompanyType.FARM, ids("carrot", "apple", "egg", "milk_bucket", "baked_potato", "honey_bottle"));
        SOLD.put(CompanyType.FISHERY, ids("cooked_cod", "cooked_salmon", "cod", "dried_kelp", "salmon"));
        SOLD.put(CompanyType.FORESTRY, ids("oak_log", "charcoal", "barrel", "campfire", "oak_planks", "chest"));
        SOLD.put(CompanyType.MINING, ids("coal", "copper_ingot", "iron_ingot", "stone_bricks", "gold_ingot"));
        SOLD.put(CompanyType.BAKERY, ids("bread", "pumpkin_pie", "cookie", "cake"));
        SOLD.put(CompanyType.BREWERY, ids(OWN + "beer", OWN + "cider", OWN + "mead", OWN + "wine"));
        SOLD.put(CompanyType.TAILOR, ids("white_wool", "leather_boots", "white_carpet", "leather_chestplate", "leather_leggings", "white_bed"));
        SOLD.put(CompanyType.WORKSHOP, ids("iron_shovel", "bucket", "iron_pickaxe", "lantern", "iron_axe", "shears", "iron_hoe"));
        SOLD.put(CompanyType.SHOP, ids("bread", "candle", "apple", "lantern", "cooked_chicken", "book", "bucket", "glass_bottle", "chest", "flower_pot"));
        SOLD.put(CompanyType.DEPARTMENT_STORE, ids("cake", "leather_boots", "painting", "clock", "white_bed", "lantern", "cooked_beef", "book", "leather_chestplate", "honey_bottle"));
        SOLD.put(CompanyType.TRANSPORT, ids(OWN + "crate", OWN + "cart_load", OWN + "letter"));
        SOLD.put(CompanyType.TAVERN, ids(OWN + "beer", "mushroom_stew", OWN + "cider", "cooked_porkchop", OWN + "wine"));
        SOLD.put(CompanyType.RESTAURANT, ids("rabbit_stew", "cooked_beef", "beetroot_soup", "cooked_salmon", "cake", "cooked_mutton", OWN + "wine"));
        SOLD.put(CompanyType.HOTEL, ids(OWN + "room", OWN + "room_view", OWN + "breakfast", OWN + "suite"));
        SOLD.put(CompanyType.CLINIC, ids(OWN + "checkup", OWN + "medicine", OWN + "surgery"));
        SOLD.put(CompanyType.SECURITY, ids(OWN + "patrol", OWN + "shop_guard", OWN + "escort"));
        SOLD.put(CompanyType.CONSTRUCTION, ids(OWN + "repair", OWN + "garden", OWN + "extension"));
        SOLD.put(CompanyType.DEVELOPER, ids(OWN + "flat", OWN + "town_house", OWN + "workshop_rent"));
    }

    /** Čo podnik ponúka, v poradí, v akom sa to dáva na pult; prázdne = nepredáva ľuďom pri pulte. */
    public static List<String> of(CompanyType type) { return SOLD.getOrDefault(type, List.of()); }
}
