package sk.realms.economy.commerce;

/** Spoločné typy predajne, trhoviska, dodávky vopred a zmluvného stola (Fáza 2, míľnik 3, docs/economy/33). */
public final class Commerce {
    private Commerce() {
    }

    /** Dôvod odmietnutia; kľúč prekladu {@code realms_economy.commerce.refusal.<name>}. */
    public enum Refusal {
        NONE, NOT_FOUND, NOT_OWNER, AMOUNT, FUNDS, COMPANY_FUNDS, NO_GOODS, NO_SPACE, NOT_SOLD_HERE, TOO_MANY, WRONG_COMPANY, HIGHEST,
        NOT_ALLOWED, ALREADY, OTHER_FUNDS, OTHER_GOODS, OTHER_SHARES, SOLE_TRADER, NOT_FOR_SALE, WAIT_SEAL, EMPTY, SEAT_TAKEN, OWN_OFFER,
        /** Služba alebo nápoj pre ľudí mesta, hráčovi sa do ruky dať nedá. */
        ONLY_PEOPLE;

        public String translationKey() { return "realms_economy.commerce.refusal." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    public record Result(Refusal refusal, long amount) {
        public static Result ok(long amount) { return new Result(Refusal.NONE, amount); }
        public static Result no(Refusal r) { return new Result(r, 0); }
        public boolean ok() { return refusal == Refusal.NONE; }
    }
}
