package sk.realms.economy.core.company;

import java.util.Locale;

/**
 * Právna forma firmy (09). Typ firmy a forma sú nezávislé: pekáreň môže byť živnosť aj akciovka.
 * Kľúč prekladu: {@code realms_economy.company.form.<name lowercase>}.
 */
public enum LegalForm {
    /** Živnosť: jedna osoba, ručí celým majetkom (účet firmy je oddelený len pre prehľad). */
    SOLE_TRADER,
    /** Jednoosobová s.r.o. */
    SINGLE_MEMBER_LLC,
    /** s.r.o. (viac spoločníkov – podiely až s burzou a holdingom). */
    LLC,
    /** Akciová spoločnosť (banka, poisťovňa, holding len a.s.). */
    JOINT_STOCK;

    /** Ručí vlastník len vkladom? (Živnosť nie.) */
    public boolean limitedLiability() {
        return this != SOLE_TRADER;
    }

    public String translationKey() {
        return "realms_economy.company.form." + name().toLowerCase(Locale.ROOT);
    }

    /** Krátky názov do tabuliek: {@code realms_economy.company.form_short.<name lowercase>}. */
    public String shortKey() {
        return "realms_economy.company.form_short." + name().toLowerCase(Locale.ROOT);
    }
}
