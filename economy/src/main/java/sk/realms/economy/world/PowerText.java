package sk.realms.economy.world;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import sk.realms.economy.power.PressBook;

/** Slová zo stavu sveta ({@link sk.realms.economy.power.Words}) ako preložiteľný text; používa ho server aj obrazovky. */
public final class PowerText {
    private PowerText() {
    }

    public static MutableComponent word(String w) {
        if (w.length() < 2 || w.charAt(1) != ':') return Component.literal(w);
        String v = w.substring(2);
        return switch (w.charAt(0)) {
            case 'k' -> Component.translatable(v);
            case 'f' -> {
                int cut = v.indexOf('|');
                yield cut < 0 ? Component.translatable(v) : Component.translatable(v.substring(0, cut), cut + 1 == v.length() ? "" : Component.translatable("realms_economy.npc.founder." + v.substring(cut + 1)));
            }
            case 'i' -> new ItemStack(MarketService.item(v)).getHoverName().copy();
            case 'm' -> CompanyService.money(number(v)).copy();
            case 'p' -> percent(number(v));
            default -> Component.literal(v);
        };
    }

    public static MutableComponent percent(long bps) {
        return bps % 100 == 0 ? Component.literal(bps / 100 + " %") : Component.translatable("realms_economy.percent", bps / 100, String.format("%02d", Math.abs(bps % 100)));
    }

    private static long number(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Časť správy: {@code title}, {@code body} alebo {@code why}. */
    public static MutableComponent story(PressBook.Story s, String part) { return news(s.type, part, s.args); }

    public static MutableComponent news(String type, String part, java.util.List<String> args) {
        return Component.translatable("realms_economy.news." + type + "." + part, args.stream().map(PowerText::word).toArray());
    }

    /** Názov novín; mestské majú preložené meno. */
    public static MutableComponent paper(PressBook.Issue i) { return i.name.isEmpty() ? Component.translatable("realms_economy.press.city_paper") : Component.literal(i.name); }
}
