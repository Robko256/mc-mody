package sk.realms.civilization.core;

import java.util.Locale;

/** Jeden dôvod spokojnosti obyvateľa: {@code value} body, záporné znamenajú nespokojnosť. */
public record Mood(Reason reason, int value) {
    public enum Reason {
        FED, HUNGRY, HOME, HOMELESS, LOVE, FAMILY_APART, WORK, NO_WORK, SCHOOL, NO_SCHOOL, PLAY, REST, SICK, FRAIL, TAVERN, LIGHT, SQUARE, GRIEF, NO_CEMETERY, PAID, UNPAID, POOR, TREAT, OWN_HOME, SHABBY, SAFE, UNSAFE, HABIT, DETOX, STREETS, CHURCH, OFFICE, BATHS, GAMES,
        /** Dôvody, ktoré dodávajú ďalšie mody cez CivilizationApi: viera, mágia, zákony štátu, svet. */ FAITH, MAGIC, LAW, WORLD,
        /** Emócie človeka z {@code economy.mind}. */ HEART;

        public String translationKey() { return "realms_civilization.mood." + name().toLowerCase(Locale.ROOT); }
    }
}
