package sk.realms.economy.power;

/** Spoločný výsledok akcií míľnika 4; kľúč prekladu odmietnutia {@code realms_economy.power.refusal.<name>}. */
public final class Power {
    private Power() {
    }

    public enum Refusal {
        NONE, NOT_FOUND, NOT_OWNER, NOT_OPERATOR, WRONG_COMPANY, ALREADY, AMOUNT, FUNDS, COMPANY_FUNDS, NO_STORY, TOO_MANY, FEW_READERS,
        NO_SHARES, NO_ALLY, REFUSED, MAJORITY, NOT_LISTED, TOO_EARLY, NOT_ALLOWED, NO_SPACE, NO_LOT;

        public String translationKey() { return "realms_economy.power.refusal." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    public record Result(Refusal refusal, long amount) {
        public static Result ok(long amount) { return new Result(Refusal.NONE, amount); }
        public static Result no(Refusal r) { return new Result(r, 0); }
        public boolean ok() { return refusal == Refusal.NONE; }
    }

    static double clamp(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }

    static long ceil(long a, long b) { return (a + b - 1) / b; }
}
