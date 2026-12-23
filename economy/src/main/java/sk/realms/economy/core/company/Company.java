package sk.realms.economy.core.company;

import java.util.Objects;

/**
 * Záznam firmy v registri mesta. Peniaze firmy nie sú tu, ale na účte {@link #accountId()} v jednej účtovnej knihe.
 * Firmy hráčov aj NPC firmy sú rovnaké záznamy; banka hráča bude firma typu {@link CompanyType#BANK} s plnou licenciou.
 *
 * <p>Meniť stav (názov, status, licenciu) smie len register firiem; ostatní ho len čítajú.</p>
 *
 * @param id          stabilné ID (UUID ako text); nemení sa ani pri premenovaní
 * @param name        meno firmy, jedinečné v meste (bez ohľadu na veľkosť písmen)
 * @param cityId      mesto, v ktorého registri je firma zapísaná (Fáza 1: jediné mesto {@code city})
 * @param bankId      banka, ktorá vedie účet firmy (Fáza 1: {@code city}; neskôr aj banka hráča)
 * @param capital     základné imanie vložené pri založení (zl.)
 * @param license     vydaná licencia ({@link LicenseKind#NONE}, ak typ žiadnu nepotrebuje)
 */
public record Company(String id, String name, CompanyType type, LegalForm form, OwnerKind ownerKind, String owner,
                      String cityId, String bankId, long capital, LicenseKind license, long foundedDay,
                      CompanyStatus status) {
    public static final String ACCOUNT_PREFIX = "company:";

    public Company {
        Objects.requireNonNull(id);
        Objects.requireNonNull(name);
        Objects.requireNonNull(type);
        Objects.requireNonNull(form);
        Objects.requireNonNull(ownerKind);
        owner = owner == null ? "" : owner;
        cityId = cityId == null || cityId.isEmpty() ? "city" : cityId;
        bankId = bankId == null || bankId.isEmpty() ? "city" : bankId;
        license = license == null ? LicenseKind.NONE : license;
        status = status == null ? CompanyStatus.ACTIVE : status;
    }

    /** Účet firmy v účtovnej knihe. */
    public static String accountId(String companyId) {
        return ACCOUNT_PREFIX + companyId;
    }

    public String accountId() {
        return accountId(id);
    }

    public boolean active() {
        return status == CompanyStatus.ACTIVE;
    }

    /** Smie firma vykonávať činnosť svojho typu? (Aktívna a s potrebnou licenciou.) */
    public boolean licensed() {
        return active() && license.ordinal() >= type.requiredLicense().ordinal();
    }

    public boolean ownedBy(OwnerKind kind, String ownerId) {
        return ownerKind == kind && owner.equals(ownerId);
    }

    public Company withStatus(CompanyStatus next) {
        return new Company(id, name, type, form, ownerKind, owner, cityId, bankId, capital, license, foundedDay, next);
    }

    public Company withForm(LegalForm next, long nextCapital) {
        return new Company(id, name, type, next, ownerKind, owner, cityId, bankId, nextCapital, license, foundedDay, status);
    }

    public Company withOwner(OwnerKind nextKind, String next) {
        return new Company(id, name, type, form, nextKind, next, cityId, bankId, capital, license, foundedDay, status);
    }

    public Company withLicense(LicenseKind next) {
        return new Company(id, name, type, form, ownerKind, owner, cityId, bankId, capital, next, foundedDay, status);
    }
}
