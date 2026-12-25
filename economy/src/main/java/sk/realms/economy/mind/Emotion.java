package sk.realms.economy.mind;

import java.util.Locale;

/** Emócie ľudí (docs/elite/01, kapitola 6). {@code half} = za koľko herných dní prirodzená emócia zoslabne na polovicu. */
public enum Emotion {
    ANGER(5, false), FEAR(6, false), SADNESS(12, false), FRUSTRATION(7, false), ENVY(14, false), AMBITION(28, true),
    CONTENT(6, true), TRUST(40, true), LOYALTY(56, true), REVENGE(42, false), INJUSTICE(21, false), AFFECTION(40, true);

    public final int half;
    /** Človeku je s ňou dobre. */
    public final boolean good;

    Emotion(int half, boolean good) {
        this.half = half;
        this.good = good;
    }

    /** Po čom taký človek túži. */
    public String wish() { return "realms_economy.mind.wish." + name().toLowerCase(Locale.ROOT); }

    public String key() { return "realms_economy.mind.emotion." + name().toLowerCase(Locale.ROOT); }
}
