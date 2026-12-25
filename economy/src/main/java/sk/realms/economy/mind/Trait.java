package sk.realms.economy.mind;

import java.util.Locale;

/** Povaha človeka v %. Prirodzene je daná jeho ID, takže sa neukladá; uloží sa len zmenená (bytosti Esencie). */
public enum Trait {
    /** Odvaha, ctižiadosť, čestnosť, láskavosť, tvrdohlavosť, vznetlivosť, bystrosť. */
    COURAGE, AMBITION, HONESTY, KINDNESS, STUBBORN, TEMPER, WIT;

    public String key() { return "realms_economy.mind.trait." + name().toLowerCase(Locale.ROOT); }
}
