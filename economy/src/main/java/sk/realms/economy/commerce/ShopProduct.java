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
            food("bread", 10), food("pumpkin_pie", 13), food("cookie", 3), food("cake", 31), food("apple", 3), food("baked_potato", 4),
            food("cooked_beef", 18), food("cooked_porkchop", 16), food("cooked_chicken", 13), food("cooked_mutton", 14), food("cooked_cod", 10),
            food("cooked_salmon", 13), food("mushroom_stew", 11), food("beetroot_soup", 10), food("rabbit_stew", 19), food("honey_bottle", 10),
            craft("candle", 2), craft("book", 4), craft("lantern", 6), craft("glass_bottle", 1), craft("flower_pot", 2), craft("bucket", 13),
            craft("shears", 10), craft("white_wool", 2), craft("white_carpet", 2), craft("white_bed", 13), craft("painting", 7), craft("chest", 3),
            craft("leather_boots", 15), craft("leather_chestplate", 30), craft("iron_pickaxe", 15), craft("iron_axe", 15), craft("iron_hoe", 10),
            craft("iron_shovel", 7), craft("clock", 52));

    private static ShopProduct food(String id, int unit) { return new ShopProduct("minecraft:" + id, Sector.FOOD, unit); }

    private static ShopProduct craft(String id, int unit) { return new ShopProduct("minecraft:" + id, Sector.CRAFTS, unit); }

    /** Koľko kusov si človek berie naraz: drobnosti si nikto nechodí kupovať po jednej. */
    public int pack() { return Math.max(1, Math.min(6, 9 / unit)); }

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
