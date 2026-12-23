package sk.realms.economy.core.company;

import sk.realms.economy.core.TxType;

/**
 * Kategória pohybu na účte firmy pre výsledok hospodárenia. Register triedi pohyby sám podľa typu transakcie, po nohách
 * (aj pri viacnohých transakciách cez zúčtovací účet),
 * takže iné časti (trh, NPC, banka hráča) len posielajú peniaze na účet firmy a nemusia nič hlásiť.
 */
public enum CompanyFlow {
    /** Tržby: každý príjem, ktorý nie je vklad vlastníka ani úver. */
    REVENUE,
    /** Mzdy zamestnancov. */
    WAGES,
    /** Ostatné náklady: suroviny, nájom, poplatky, register, licencia. */
    COSTS,
    /** Vklad vlastníka (imanie) alebo výber zisku vlastníkom / dividenda – nie je zisk ani strata. */
    OWNER,
    /** Prijatý úver a splátka istiny, obchod s akciami a jednorazový vstup na burzu, stavba budovy – nie je zisk ani strata (úrok je náklad). */
    FINANCING;

    /** Zaradí pohyb na účte firmy. {@code incoming} = peniaze prišli na účet firmy. */
    public static CompanyFlow classify(TxType type, boolean incoming) {
        return switch (type) {
            case COMPANY_CAPITAL, COMPANY_WITHDRAWAL, DIVIDEND, OPERATOR -> OWNER;
            case SHARE_TRADE, LISTING_FEE, CB_LOAN, CB_LOAN_REPAYMENT, LOAN, LOAN_REPAYMENT, INTERBANK, BOND_ISSUE, BOND_REPAY, CONSTRUCTION, OWN_FUND -> FINANCING;
            case WAGE -> incoming ? REVENUE : WAGES;
            default -> incoming ? REVENUE : COSTS;
        };
    }

    /** Ovplyvňuje pohyb zisk? */
    public boolean affectsProfit() {
        return this == REVENUE || this == WAGES || this == COSTS;
    }
}
