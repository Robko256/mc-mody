package sk.realms.economy.content;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Tvary budovy centrálnej banky vygenerované z {@code tools/art/cb}: koľko tvarov má každý blok {@code cb_*},
 * ich kolízna mriežka 4 × 8 × 4 a kotvy živých prvkov (nápisy, ručičky hodín, kotúč trezora).
 */
public final class CentralParts {
    /** Kotva: smer, bod v bunke v pixeloch a rozmer nápisu. */
    public record Anchor(char face, float x, float y, float z, float width, float height) {
        /** Otočenie okolo zvislej osi, pri ktorom predok (+z) hľadí smerom kotvy. */
        public float yaw() { return switch (face) { case 'e' -> 90; case 'n' -> 180; case 'w' -> 270; default -> 0; }; }
    }

    /** Tvar: {@code grid} má bit {@code y * 16 + z * 4 + x} (4 px vodorovne, 2 px zvislo). */
    public record Part(BigInteger grid, @Nullable Anchor anchor) {
    }

    /** Blok → druh predmetu pre každý tvar (lev, stĺp, prepážka…); {@code null} = nie je časťou väčšieho kusu. */
    private static final Map<String, String[]> KINDS = new HashMap<>();
    private static final Map<String, List<Part>> PARTS = load();

    private CentralParts() {
    }

    public static Map<String, List<Part>> all() { return PARTS; }

    public static @Nullable String kind(String block, int part) {
        String[] k = KINDS.get(block);
        return k == null || part >= k.length ? null : k[part];
    }

    public static List<Part> of(String block) { return PARTS.get(block); }

    /** Riadky dátového súboru budovy priamo z JAR-u (nepatrí do dátových balíčkov, závisia od neho stavy blokov). */
    public static List<String> lines(String file) {
        try (InputStream in = CentralParts.class.getResourceAsStream("/data/realms_economy/central_bank/" + file);
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            return r.lines().toList();
        } catch (IOException e) {
            throw new IllegalStateException(file, e);
        }
    }

    private static Map<String, List<Part>> load() {
        Map<String, List<Part>> out = new LinkedHashMap<>();
        Map<String, Integer> count = new HashMap<>();
        for (String line : lines("parts.txt")) {
            String[] p = line.split(" ");
            if (p[0].equals("O")) {
                String[] kinds = KINDS.computeIfAbsent(p[2], b -> new String[count.get(b)]);
                for (int i = 3; i < p.length; i++) kinds[Integer.parseInt(p[i])] = p[1];
                continue;
            }
            if (p[0].equals("N")) {
                out.put(p[1], new ArrayList<>());
                count.put(p[1], Integer.parseInt(p[2]));
                continue;
            }
            Anchor a = p.length < 9 ? null : new Anchor(p[3].charAt(0), Float.parseFloat(p[4]), Float.parseFloat(p[5]), Float.parseFloat(p[6]),
                    Float.parseFloat(p[7]), Float.parseFloat(p[8]));
            List<Part> list = out.get(p[0]);
            if (list.size() != Integer.parseInt(p[1])) throw new IllegalStateException(line);
            list.add(new Part(new BigInteger(p[2], 16), a));
        }
        out.forEach((b, l) -> {
            if (l.size() != count.get(b)) throw new IllegalStateException(b + ": " + l.size());
        });
        return out;
    }
}
