package sk.realms.economy.content;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Čo je ktorý kus stavebnej sady: stolička, regál, sejf, lampa… Zoznam {@code nabytok.txt} vyrába {@code tools/art/podniky/nabytok.py};
 * čo v ňom nie je, je ozdoba. Čo sa stane po kliknutí, rozhoduje {@link sk.realms.economy.world.FittingService}.
 */
public final class Fittings {
    public enum Kind { SEAT, SHELF, SAFE, BOXES, GOLD, DESK, WRITING, MEETING, TABLE, TELLER, PRICES, GLOBE, CLOCK, BELL, TELESCOPE, FIRE, BUCKETS, LAMP }

    private static final Map<String, Map<Integer, Kind>> ALL = load();

    private Fittings() {
    }

    public static @Nullable Kind of(BlockState s) { return s.getBlock() instanceof VenueBlock b ? b.kind(s) : null; }

    static Map<Integer, Kind> of(String block) { return ALL.getOrDefault(block, Map.of()); }

    private static Map<String, Map<Integer, Kind>> load() {
        Map<String, Map<Integer, Kind>> out = new HashMap<>();
        try (InputStream in = Fittings.class.getResourceAsStream("/data/realms_economy/podniky/nabytok.txt");
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null; ) {
                String[] p = line.split(" ");
                for (String part : p[2].split(",")) out.computeIfAbsent(p[0], k -> new HashMap<>()).put(Integer.parseInt(part), Kind.valueOf(p[1].toUpperCase(Locale.ROOT)));
            }
        } catch (IOException e) {
            throw new IllegalStateException("nabytok.txt", e);
        }
        return out;
    }
}
