package sk.realms.economy.core;

/**
 * Pravidlo výkupu jednej suroviny centrálnou bankou (schválené: diamanty, smaragdy, lacnejšie lapis;
 * limit za 7 herných dní; s každým ďalším kusom klesá cena). Čísla sú ilustračné a konfigurovateľné.
 *
 * @param material     ID predmetu, napr. {@code minecraft:diamond}
 * @param basePrice    cena prvého kusu v období (zl.)
 * @param floorPrice   najnižšia cena kusu (zl.) – zároveň cenové dno na trhu
 * @param weeklyLimit  max. kusov od jedného predajcu za 7 herných dní
 * @param decayBasisPoints pokles ceny za každý ďalší kus v bázických bodoch (100 = 1 %)
 */
public record BuybackRule(String material, long basePrice, long floorPrice, int weeklyLimit, int decayBasisPoints) {
    /** Predvolené (ilustračné) pravidlá – zdroj pre serverový config aj pre ukážky v Review Studiu. */
    public static final BuybackRule DIAMOND = new BuybackRule("minecraft:diamond", 40, 10, 32, 300);
    public static final BuybackRule EMERALD = new BuybackRule("minecraft:emerald", 25, 6, 32, 300);
    public static final BuybackRule LAPIS = new BuybackRule("minecraft:lapis_lazuli", 2, 1, 128, 100);

    public BuybackRule {
        if (basePrice < 0 || floorPrice < 0 || weeklyLimit < 0 || decayBasisPoints < 0 || decayBasisPoints > 10_000) {
            throw new IllegalArgumentException("Neplatné pravidlo výkupu: " + material);
        }
        floorPrice = Math.min(floorPrice, basePrice);
    }

    /** Cena kusu s poradím {@code index} (0 = prvý kus v období). */
    public long priceOfUnit(int index) {
        double factor = Math.pow(1.0 - decayBasisPoints / 10_000.0, index);
        return Math.max(floorPrice, Math.round(basePrice * factor));
    }

    /** Spolu za {@code units} kusov, keď už bolo v období predaných {@code alreadySold}. */
    public long priceOf(int alreadySold, int units) {
        long total = 0;
        for (int i = 0; i < units; i++) total = Math.addExact(total, priceOfUnit(alreadySold + i));
        return total;
    }
}
