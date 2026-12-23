package sk.realms.economy.content;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Tvary stavebnej sady podnikov vygenerované z {@code tools/art/podniky/sada.py}: svetlo, zvuk, rola a kolízne mriežky blokov {@code biz_*}. */
public final class VenueParts {
    /** Blok sady; {@code grids} = kolízna mriežka 4 × 8 × 4 každého tvaru pri pohľade na juh. */
    public record Entry(String id, int light, String sound, String role, List<BigInteger> grids) {
    }

    private static final Map<String, Entry> ALL = load();

    private VenueParts() {
    }

    public static Map<String, Entry> all() { return ALL; }

    private static Map<String, Entry> load() {
        Map<String, Entry> out = new LinkedHashMap<>();
        Map<String, Integer> count = new LinkedHashMap<>();
        try (InputStream in = VenueParts.class.getResourceAsStream("/data/realms_economy/podniky/sada.txt");
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line; (line = r.readLine()) != null; ) {
                String[] p = line.split(" ");
                if (p[0].equals("N")) {
                    out.put(p[1], new Entry(p[1], Integer.parseInt(p[3]), p[4], p[5], new ArrayList<>()));
                    count.put(p[1], Integer.parseInt(p[2]));
                } else {
                    List<BigInteger> grids = out.get(p[0]).grids();
                    if (grids.size() != Integer.parseInt(p[1])) throw new IllegalStateException(line);
                    grids.add(new BigInteger(p[2], 16));
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("sada.txt", e);
        }
        out.forEach((id, e) -> {
            if (e.grids().size() != count.get(id)) throw new IllegalStateException(id + ": " + e.grids().size());
        });
        // Pri návrhu nových tvarov (snímky) berie modely z resource packu, preto má každý blok miesto navyše.
        for (String rule : System.getProperty("realms.venue.pad", "").split(",")) {
            String[] r = rule.split(":");
            if (r.length == 2) for (Entry e : out.values()) if (e.id().startsWith(r[0])) while (e.grids().size() < Integer.parseInt(r[1])) e.grids().add(BigInteger.ZERO);
        }
        return out;
    }

    /** Otočí mriežku o štvrť kruhu juh → západ (rovnako ako {@code y: 90} v stave bloku). */
    static BigInteger turn(BigInteger g) {
        BigInteger out = BigInteger.ZERO;
        for (int y = 0; y < 8; y++) for (int z = 0; z < 4; z++) for (int x = 0; x < 4; x++)
            if (g.testBit(y * 16 + z * 4 + x)) out = out.setBit(y * 16 + x * 4 + 3 - z);
        return out;
    }
}
