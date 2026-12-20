package sk.realms.economy.core;

/** Typ transakcie. Kľúč prekladu: {@code realms_economy.tx.<name lowercase>}. */
public enum TxType {
    /** Výber hotovosti: účet → hotovosť v obehu, hráč dostane mince. */
    CASH_WITHDRAWAL,
    /** Vklad hotovosti: mince zaniknú, hotovosť v obehu → účet. */
    CASH_DEPOSIT,
    /** Výkup vzácnej suroviny centrálnou bankou: nové peniaze. */
    BUYBACK,
    /** Úver centrálnej banky banke: nové peniaze. */
    CB_LOAN,
    /** Splátka istiny úveru centrálnej banke: peniaze zanikajú. */
    CB_LOAN_REPAYMENT,
    /** Úrok centrálnej banke: ide do pokladnice sveta. */
    CB_INTEREST,
    /** Prevod medzi účtami (platby, terminály, mzdy – ďalšie míľniky). */
    TRANSFER,
    /** Poplatok (terminál, cudzí bankomat – ďalšie míľniky). */
    FEE;

    public String translationKey() {
        return "realms_economy.tx." + name().toLowerCase(java.util.Locale.ROOT);
    }
}
