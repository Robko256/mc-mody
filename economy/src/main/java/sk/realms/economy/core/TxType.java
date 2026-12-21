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
    FEE,
    /** Platba kartou cez terminál: zákazník → obchodník (poplatok banke ide v tej istej transakcii). */
    CARD_PAYMENT,
    /** Ohlásený veľký výber: suma sa zablokuje na účte objednávok banky, mince sú pripravené na druhý deň. */
    CASH_ORDER,
    /** Zrušenie ohláseného výberu: zablokovaná suma sa vráti na účet. */
    CASH_ORDER_CANCEL,
    /** Počiatočný majetok NPC mesta (úspory domácností, kapitál firiem a bánk): raz pri prvom dni sveta. */
    NPC_SEED,
    /** Mzdy NPC firiem domácnostiam. */
    NPC_WAGES,
    /** Nákupy domácností u NPC firiem (jedlo, remeslá a služby, bývanie). */
    NPC_SALES,
    /** Nákup surovín medzi NPC firmami. */
    NPC_INPUTS,
    /** Dividenda NPC firmy vlastníkom (domácnostiam). */
    NPC_DIVIDEND,
    /** Úver banky NPC firme. */
    NPC_LOAN,
    /** Splátka istiny úveru NPC firmy banke. */
    NPC_LOAN_REPAYMENT,
    /** Úroky: z vkladov domácnostiam a z úverov firiem bankám. */
    NPC_INTEREST,
    /** Vklad zakladateľov do novej NPC firmy. */
    NPC_INVESTMENT,
    /** Krach NPC firmy: zvyšok peňazí ide veriteľskej banke. */
    NPC_BANKRUPTCY;

    public String translationKey() {
        return "realms_economy.tx." + name().toLowerCase(java.util.Locale.ROOT);
    }
}
