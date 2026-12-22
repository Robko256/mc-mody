package sk.realms.economy.commerce;

import java.util.ArrayList;
import java.util.List;
import sk.realms.economy.npc.Sector;

/**
 * Tovar, ktorý domácnosti kupujú v predajniach.
 *
 * @param item ID predmetu
 * @param sector potreba, ktorú kryje (jedlo alebo remeslá)
 * @param unit koľko dennej potreby pokryje jeden kus (stotiny jednotky); z toho vychádza bežná cena v meste
 */
public record ShopProduct(String item, Sector sector, int unit) {
    public static final List<ShopProduct> DEFAULTS = List.of(
            food("bread", 32), food("pumpkin_pie", 53), food("cookie", 11), food("cake", 130), food("apple", 11), food("baked_potato", 16),
            food("cooked_beef", 74), food("cooked_porkchop", 68), food("cooked_chicken", 53), food("cooked_mutton", 58), food("cooked_cod", 42),
            food("cooked_salmon", 53), food("mushroom_stew", 48), food("beetroot_soup", 42), food("rabbit_stew", 80), food("honey_bottle", 42),
            craft("candle", 8), craft("book", 20), craft("lantern", 28), craft("glass_bottle", 5), craft("flower_pot", 8), craft("bucket", 60),
            craft("shears", 45), craft("white_wool", 10), craft("white_carpet", 9), craft("white_bed", 60), craft("painting", 30), craft("chest", 14),
            craft("leather_boots", 70), craft("leather_chestplate", 140), craft("iron_pickaxe", 70), craft("iron_axe", 70), craft("iron_hoe", 48),
            craft("iron_shovel", 32), craft("clock", 240));

    private static ShopProduct food(String id, int unit) { return new ShopProduct("minecraft:" + id, Sector.FOOD, unit); }

    private static ShopProduct craft(String id, int unit) { return new ShopProduct("minecraft:" + id, Sector.CRAFTS, unit); }

    /** Zápis do configu: {@code id;SEKTOR;stotiny jednotky}. */
    public String toConfig() { return item + ";" + sector + ";" + unit; }

    /** Načíta zoznam z configu; chybné riadky preskočí, prázdny výsledok = predvolený zoznam. */
    public static List<ShopProduct> parseAll(List<? extends String> lines) {
        List<ShopProduct> out = new ArrayList<>();
        for (String line : lines) {
            try {
                String[] p = line.trim().split(";");
                ShopProduct x = new ShopProduct(p[0].trim(), Sector.valueOf(p[1].trim()), Integer.parseInt(p[2].trim()));
                if (x.unit > 0 && x.sector.consumer() && out.stream().noneMatch(o -> o.item.equals(x.item))) out.add(x);
            } catch (RuntimeException ignored) {
                // chybný riadok configu sa preskočí
            }
        }
        return out.isEmpty() ? DEFAULTS : List.copyOf(out);
    }
}
