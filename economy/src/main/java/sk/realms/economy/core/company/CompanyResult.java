package sk.realms.economy.core.company;

import sk.realms.economy.core.TxResult;

/**
 * Výsledok operácie registra firiem. Pri odmietnutí sa nezmenilo nič (ani v knihe, ani v registri).
 *
 * @param company firma po operácii (pri odmietnutí {@code null})
 * @param tx      transakcia v knihe, ak nejaká vznikla (inak {@code null})
 */
public record CompanyResult(Company company, TxResult tx, CompanyRefusal refusal) {
    public static CompanyResult ok(Company company, TxResult tx) {
        return new CompanyResult(company, tx, CompanyRefusal.NONE);
    }

    public static CompanyResult refused(CompanyRefusal refusal) {
        return new CompanyResult(null, null, refusal);
    }

    public boolean ok() {
        return refusal == CompanyRefusal.NONE;
    }
}
