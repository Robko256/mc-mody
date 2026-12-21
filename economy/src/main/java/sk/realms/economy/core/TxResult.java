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
        LOAN_EXCEEDS_OUTSTANDING,
        /** Karta chýba, patrí inému hráčovi alebo ju banka zneplatnila (vydaná nová). */
        CARD_INVALID,
        /** Trezor banky nemá dosť mincí – treba výber ohlásiť (mince prídu na druhý deň). */
        VAULT_SHORT,
        /** Denný limit výberu z bankomatu na kartu je vyčerpaný. */
        ATM_LIMIT,
        /** Suma je nad hranicou okamžitého výberu – treba ju ohlásiť v pobočke. */
        ORDER_REQUIRED,
        /** Cena na termináli sa zmenila, kým sa zákazník rozhodoval – platba sa nevykonala. */
        PRICE_CHANGED,
        /** Terminál nie je registrovaný v banke alebo je jeho cena 0. */
        TERMINAL_INVALID,
        /** Objednané mince ešte nedorazili. */
        NOT_READY,
        /** Objednávka neexistuje alebo patrí inému klientovi. */
        NO_ORDER,
        /** Hráč nemá v inventári mince na zadaný vklad. */
        NOT_ENOUGH_COINS,
        /** Na trhu nikto nepredáva/nekupuje za zadanú cenu. */
        NO_OFFER,
        /** Predávajúci nemá tovar (v sklade ani v inventári). */
        NO_GOODS,
        /** Príliš veľa otvorených objednávok. */
        ORDER_LIMIT,
        /** Mesto nemá peniaze na výkup (vyčerpaný rozpočet aj limit dlhu u CB). */
        CITY_NO_FUNDS;

        public String translationKey() {
            return "realms_economy.reject." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static TxResult ok(Transaction tx) { return new TxResult(Status.OK, tx, Reject.NONE); }
    public static TxResult duplicate(Transaction tx) { return new TxResult(Status.DUPLICATE, tx, Reject.NONE); }
    public static TxResult rejected(Reject reason) { return new TxResult(Status.REJECTED, null, reason); }

    public boolean ok() { return status == Status.OK; }
}
