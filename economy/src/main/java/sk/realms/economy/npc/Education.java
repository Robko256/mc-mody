package sk.realms.economy.npc;

import java.util.Locale;

/**
 * Vzdelanie domácnosti (docs/economy/40). Určuje, akú prácu človek zvládne; koľko zarobí, určí trh práce mesta.
 * Kľúč prekladu: {@code realms_economy.npc.edu.<name>}.
 */
public enum Education {
    NONE,
    TRAINED,
    MASTER,
    EXPERT;

    public String key() { return name().toLowerCase(Locale.ROOT); }

    /** Trieda, do ktorej domácnosť s týmto vzdelaním patrí v novom meste; ďalej ju určuje majetok a príjem. */
    public HouseholdClass startClass() {
        return switch (this) {
            case NONE -> HouseholdClass.POOR;
            case TRAINED, MASTER -> HouseholdClass.MIDDLE;
            case EXPERT -> HouseholdClass.RICH;
        };
    }
}
