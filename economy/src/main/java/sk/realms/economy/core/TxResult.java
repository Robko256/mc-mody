package sk.realms.economy.core;

/** Výsledok pokusu o transakciu. Pri {@link Status#REJECTED} sa nič nezmenilo. */
public record TxResult(Status status, Transaction tx, Reject reason) {
    public enum Status { OK, DUPLICATE, REJECTED }

    /** Dôvod odmietnutia. Kľúč prekladu: {@code realms_economy.reject.<name lowercase>}. */
    public enum Reject {
        NONE,
        EMPTY,
        UNKNOWN_ACCOUNT,
        NON_POSITIVE_AMOUNT,
        SAME_ACCOUNT,
        INSUFFICIENT_FUNDS,
        OVERFLOW,
        /** Vklad mincí nad hotovosť v obehu: mince nevydala centrálna banka (podozrenie na duplikát). */
        CASH_NOT_ISSUED,
        LIMIT_REACHED,
        NOT_ACCEPTED,
        LOAN_EXCEEDS_OUTSTANDING;

        public String translationKey() {
            return "realms_economy.reject." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static TxResult ok(Transaction tx) { return new TxResult(Status.OK, tx, Reject.NONE); }
    public static TxResult duplicate(Transaction tx) { return new TxResult(Status.DUPLICATE, tx, Reject.NONE); }
    public static TxResult rejected(Reject reason) { return new TxResult(Status.REJECTED, null, reason); }

    public boolean ok() { return status == Status.OK; }
}
