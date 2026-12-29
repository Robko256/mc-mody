package sk.realms.religion.core;

import sk.realms.religion.core.Church.Order;

/**
 * Sedem zrniek útechy (docs/religion/06): relikvie, ktoré cirkev stráži a nevie, že patrili Supreme. Každé sa dá vziať, len keď
 * sa s cirkvou v tom mieste niečo stane. Len pravidlá, bez sveta.
 */
public enum Grain {
    COMFORT, MERCY, PEACE, TRUTH, COURAGE, WISDOM, HOPE;

    /** Priazeň u františkánov a úroveň kultu, od ktorej sa dá do archívu. */
    public static final long ALMS = 10_000;
    public static final int ARCHIVE = 3;

    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

    /**
     * Čo o zakladateľovi a meste práve platí. {@code atChurch} stojí pri kostole, {@code favoured} jeho dar tam dosahuje
     * {@link #ALMS} v cenách mesta, {@code level} je úroveň kultu.
     */
    public record Now(String town, boolean night, boolean atChurch, boolean favoured, int level, boolean recognised) { }

    public boolean has(Church c) { return c.grains.contains(ordinal()); }

    public boolean ready(Church c, Now n) {
        return switch (this) {
            case COMFORT -> n.night() && n.atChurch();
            case MERCY -> c.has(Order.FRANCISCAN, n.town()) && n.favoured();
            case PEACE -> c.has(Order.BENEDICTINE, n.town()) && c.retreats.stream().noneMatch(r -> r.town.equals(n.town())) && n.night() && n.atChurch();
            case TRUTH -> c.has(Order.DOMINICAN, n.town()) && n.level() >= ARCHIVE;
            case COURAGE -> c.exorcist(n.town()) != null && c.exorcist(n.town()).fallen;
            case WISDOM -> c.conclave != null;
            // Prsteň nakoniec: pápež ťa uznal, alebo je to ten, za ktorého si tlačil.
            case HOPE -> c.grains.size() == values().length - 1 && c.pope() != null && (n.recognised() || c.pope().id.equals(c.favoured));
        };
    }

    /** Vezme zrnko; {@code true} = práve je ich všetkých sedem. */
    public boolean take(Church c) {
        if (!has(c)) c.grains.add(ordinal());
        return c.grains.size() == values().length;
    }
}
