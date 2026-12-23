package sk.realms.economy.api;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyReport;
import sk.realms.economy.core.company.CompanyResult;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.Employment;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.LicenseKind;
import sk.realms.economy.core.company.OwnerKind;

/**
 * Rozhranie registra firiem (míľnik Firmy, docs/economy/24). Stavajú na ňom NPC firmy, trh (predaj firmou),
 * banka hráča (firma typu {@link CompanyType#BANK} s plnou licenciou) a neskôr burza a holding.
 *
 * <p>Pravidlá:</p>
 * <ul>
 *   <li>Peniaze firmy sú len zostatok účtu {@link Company#accountId()} v jednej účtovnej knihe. Kto chce firme
 *       zaplatiť alebo od nej niečo kúpiť, urobí obyčajný prevod v knihe; register ho sám zaradí do výsledku
 *       (tržby / mzdy / náklady / vlastník / financovanie, pozri {@code CompanyFlow}).</li>
 *   <li>Všetky metódy sa volajú len zo serverového vlákna; {@code day}/{@code time} je herný deň a čas.</li>
 *   <li>Mzdy platí register raz za herný deň v dennej dávke, výsledok uzatvára raz za obdobie (predvolene 7 dní).
 *       Pri vypnutej hre sa nedeje nič.</li>
 *   <li>Odmietnutá operácia nemení nič.</li>
 * </ul>
 */
public interface CompanyApi {

    /** Trh práce mesta oznámi bežné denné mzdy podľa stupňa a počet voľných ľudí, ktorí daný stupeň zvládnu. */
    default void setLabor(long[] wages, int[] free) { }

    /** Miesta, ktoré majú firmy hráčov obsadené NPC ľuďmi, podľa stupňa. */
    default int[] npcJobs() { return new int[4]; }

    /** Založí firmu: overí meno, formu a imanie, prevedie imanie a poplatky, zapíše do registra, vydá licenciu. */
    CompanyResult found(FoundingRequest request, long day, long time);

    /**
     * Zapíše NPC firmu (16) bez poplatkov a bez minima imania; licencia sa vydá podľa typu. Počiatočný majetok
     * jej NPC ekonomika pošle sama ({@code COMPANY_CAPITAL}). Meno musí byť v meste voľné.
     */
    CompanyResult registerNpc(String name, CompanyType type, LegalForm form, String owner, String cityId, long day);

    Optional<Company> company(String companyId);

    /** Verejný register mesta (meno, typ, forma, licencia, stav – nie zostatky). */
    Collection<Company> register(String cityId);

    List<Company> ownedBy(OwnerKind ownerKind, String owner);

    /** Je meno v meste voľné? (Bez ohľadu na veľkosť písmen a medzery na okrajoch.) */
    boolean nameAvailable(String cityId, String name);

    /** Má firma aktívnu licenciu aspoň daného druhu? (Pre banku hráča: {@link LicenseKind#FULL}.) */
    boolean hasLicense(String companyId, LicenseKind license);

    /** Vklad vlastníka na účet firmy (zvýšenie kapitálu, záchrana pred krachom). */
    CompanyResult deposit(String companyId, String fromAccountId, long amount, String requestId, long day, long time);

    /** Výber zisku vlastníkom z účtu firmy na jeho účet. */
    CompanyResult withdraw(String companyId, String toAccountId, long amount, String requestId, long day, long time);

    /** Prijme zamestnanca alebo zmení jeho mzdu/počet (rovnaké {@code employeeId} = úprava záznamu). */
    CompanyResult employ(String companyId, Employment employment, long day);

    CompanyResult dismiss(String companyId, String employeeId, long day);

    List<Employment> employees(String companyId);

    /** Rozpracované obdobie (od posledného uzavretia po dnešok). */
    CompanyReport currentPeriod(String companyId, long day);

    /** Posledný uzavretý výsledok (karta „Výsledok firmy“), ak už nejaké obdobie prebehlo. */
    Optional<CompanyReport> lastReport(String companyId);

    /** Zatvorí firmu: prepustí zamestnancov a zostatok vráti vlastníkovi na {@code toAccountId}. */
    CompanyResult close(String companyId, String toAccountId, long day, long time);
}
