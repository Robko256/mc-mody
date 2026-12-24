package sk.realms.civilization.core;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Druh bytostí. Civilization pozná len človeka; ďalšie druhy zaregistruje mod World cez {@code CivilizationApi}.
 *
 * @param life   dĺžka života v % ľudskej (200 = starne po dospelosti polovičným tempom)
 * @param talent výkon v povolaní v % (chýbajúce = 100)
 */
public record Species(String id, int life, Map<Job, Integer> talents) {
    public static final Species HUMAN = new Species("", 100, Map.of());
    private static final Map<String, Species> ALL = new ConcurrentHashMap<>();

    public Species {
        life = Math.max(20, Math.min(1000, life));
        talents = Map.copyOf(talents);
    }

    public int talent(Job job) { return Math.max(25, Math.min(200, talents.getOrDefault(job, 100))); }

    public static void register(Species s) {
        if (s.id.isBlank()) throw new IllegalArgumentException("Druh bez názvu");
        ALL.put(s.id, s);
    }

    public static boolean known(String id) { return id.isEmpty() || ALL.containsKey(id); }

    /** Neznámy druh (odobratý mod) sa správa ako človek, jeho záznam ostáva. */
    public static Species of(String id) { return id.isEmpty() ? HUMAN : ALL.getOrDefault(id, HUMAN); }
}
