package sk.realms.economy.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Tovar mestského trhu. Ceny sú v stotinách zlatého (100 = 1 zl.), aby sa dali presne počítať ceny za kus aj pri
 * lacnom tovare; do účtovnej knihy ide vždy celá suma v zlatých.
 *
 * @param id               ID predmetu (napr. {@code minecraft:wheat})
 * @param category         skupina spotreby obyvateľov
 * @param basePrice        základná cena kusu (stotiny zl.) pri zásobe na cieľovej úrovni
 * @param targetStock      zásoba, ktorú mesto chce mať (pri nej je cena základná)
 * @param dailyConsumption spotreba obyvateľov za herný deň (kusy)
 */
public record MarketGood(String id, Category category, long basePrice, long targetStock, long dailyConsumption) {
    /** Skupina spotreby (docs/economy/05: jedlo, stavby, výroba). Kľúč prekladu {@code realms_economy.market.category.<name>}. */
    public enum Category { FOOD, BUILDING, CRAFT }

    public MarketGood {
        if (basePrice <= 0 || targetStock <= 0 || dailyConsumption < 0) throw new IllegalArgumentException("Neplatný tovar " + id);
    }

    /** Ilustračný katalóg Fázy 1 (12 tovarov, reálne eurá: pšenica 2 €, chlieb 6 €, robotník 80 € za deň). Čísla sa ladia v configu. */
    public static final List<MarketGood> DEFAULTS = List.of(
            new MarketGood("minecraft:wheat", Category.FOOD, 200, 640, 64),
            new MarketGood("minecraft:bread", Category.FOOD, 600, 320, 32),
            new MarketGood("minecraft:carrot", Category.FOOD, 200, 480, 48),
            new MarketGood("minecraft:potato", Category.FOOD, 200, 480, 48),
            new MarketGood("minecraft:oak_log", Category.BUILDING, 400, 512, 48),
            new MarketGood("minecraft:cobblestone", Category.BUILDING, 100, 1280, 128),
            new MarketGood("minecraft:bricks", Category.BUILDING, 800, 256, 16),
            new MarketGood("minecraft:glass", Category.BUILDING, 300, 256, 16),
            new MarketGood("minecraft:iron_ingot", Category.CRAFT, 1200, 192, 12),
            new MarketGood("minecraft:coal", Category.CRAFT, 300, 384, 32),
            new MarketGood("minecraft:white_wool", Category.CRAFT, 500, 192, 12),
            new MarketGood("minecraft:leather", Category.CRAFT, 1000, 128, 8),
            new MarketGood("minecraft:emerald", Category.CRAFT, 5000, 64, 2));

    /** Zápis do configu: {@code id;KATEGÓRIA;základná cena v stotinách;cieľová zásoba;spotreba za deň}. */
    public String toConfig() {
        return id + ";" + category + ";" + basePrice + ";" + targetStock + ";" + dailyConsumption;
    }

    public static MarketGood parse(String line) {
        String[] p = line.trim().split(";");
        if (p.length != 5) throw new IllegalArgumentException("Tovar musí mať 5 častí: " + line);
        return new MarketGood(p[0].trim(), Category.valueOf(p[1].trim()), Long.parseLong(p[2].trim()),
                Long.parseLong(p[3].trim()), Long.parseLong(p[4].trim()));
    }

    /** Načíta katalóg z configu; chybné riadky preskočí, prázdny výsledok = predvolený katalóg. */
    public static List<MarketGood> parseAll(List<? extends String> lines) {
        List<MarketGood> out = new ArrayList<>();
        for (String line : lines) {
            try {
                MarketGood g = parse(line);
                if (out.stream().noneMatch(o -> o.id().equals(g.id()))) out.add(g);
            } catch (RuntimeException ignored) {
                // Chybný riadok configu sa ignoruje (zapíše ho log pri načítaní configu).
            }
        }
        return out.isEmpty() ? DEFAULTS : List.copyOf(out);
    }

    public static List<String> defaultConfig() {
        return DEFAULTS.stream().map(MarketGood::toConfig).toList();
    }
}
