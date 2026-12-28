package sk.realms.economy.mind;

import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Veta človeka poslaná ako text: „kľúč|doplnok|doplnok“. Doplnok je meno, alebo s mriežkou na začiatku kľúč prekladu. Vety s viacerými
 * podobami majú za základom poradové číslo; koľko ich je, vie {@link #COUNT} (kontroluje test).
 */
public final class Say {
    /** Koľko podôb má ktorá veta v Economy. */
    public static final Map<String, Integer> COUNT = Map.of("hello.stranger", 8, "hello.known", 8, "hello.friend", 10, "hello.hostile", 10, "hello.afraid", 10, "refuse", 10, "more", 40);

    private Say() {
    }

    public static MutableComponent text(String packed) {
        String[] p = packed.split("\\|");
        Object[] args = new Object[p.length - 1];
        for (int i = 1; i < p.length; i++) args[i - 1] = Folk.name(p[i]);
        return Component.translatable(p[0], args);
    }

    /** Jedna z podôb vety; ten istý {@code salt} dá tú istú. */
    public static String one(String base, long salt) { return "realms_economy.mind.say." + base + "." + pick(COUNT.get(base), salt); }

    public static int pick(int count, long salt) { return (int) Math.floorMod((salt ^ salt >>> 29) * 0x9E3779B97F4A7C15L >>> 20, (long) count); }
}
