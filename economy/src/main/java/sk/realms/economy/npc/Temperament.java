package sk.realms.economy.npc;

import java.util.Locale;

/**
 * Povaha skupiny domácností (docs/economy/16): opatrný šetrí a dbá na reputáciu banky, chamtivý ide za výnosom,
 * verný nemení banku, pohodlný chce najbližšiu pobočku a viac míňa.
 */
public enum Temperament {
    CAUTIOUS,
    GREEDY,
    LOYAL,
    COMFORT;

    public String key() { return name().toLowerCase(Locale.ROOT); }
}
