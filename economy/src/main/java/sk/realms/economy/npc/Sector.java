package sk.realms.economy.npc;

import java.util.Locale;

/**
 * Odvetvie NPC firmy. Rovnaké 4 sektory ako burza (docs/economy/22), aby burza a fondy neskôr čítali skutočné
 * výsledky firiem. Domácnosti kupujú jedlo, remeselné výrobky a služby a bývanie; baníctvo predáva suroviny remeslám.
 */
public enum Sector {
    FOOD(true),
    MINING(false),
    CRAFTS(true),
    HOUSING(true);

    private final boolean consumer;

    Sector(boolean consumer) { this.consumer = consumer; }

    /** Kupujú od tohto sektora domácnosti? */
    public boolean consumer() { return consumer; }

    public String key() { return name().toLowerCase(Locale.ROOT); }
}
