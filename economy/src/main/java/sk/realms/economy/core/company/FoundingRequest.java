package sk.realms.economy.core.company;

/**
 * Žiadosť o založenie firmy (09: typ a forma → imanie z účtu → zápis do registra + licencia → účet v banke).
 *
 * @param fundingAccountId účet, z ktorého ide imanie a poplatky (hráč: jeho účet; NPC: účet NPC vlastníka)
 * @param capital          vkladané základné imanie (zl.)
 * @param requestId        ID požiadavky proti dvojkliku (rovnaké ID = jedna firma)
 */
public record FoundingRequest(String name, CompanyType type, LegalForm form, OwnerKind ownerKind, String owner,
                              String fundingAccountId, long capital, String cityId, String bankId, String requestId) {
}
