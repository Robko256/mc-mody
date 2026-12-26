package sk.realms.economy.api;

import org.jspecify.annotations.Nullable;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.OwnerKind;

import java.util.Optional;
import java.util.function.Function;

/**
 * Výsadné meno majiteľa firmy. Economy nevie, kto ho má a prečo: iný mod dodá {@link Source} a Economy podľa neho drží
 * spodnú hranicu dôvery jeho finančných domov. Peniaze z ničoho nevznikajú, mení sa len to, komu ľudia veria; zlé úvery
 * a prečerpaný kapitál stoja majiteľa rovnako ako každého. Bez zdroja sa nedeje nič.
 */
public final class Prestige {
    /** Povesť banky neklesne pod túto hodnotu (bežné banky samy rastú len po 80). */
    public static final int BANK_FLOOR = 90;
    /** Dôvera v investičnú spoločnosť a jej fondy v bázických bodoch (bežný začiatok 5 000). */
    public static final int TRUST_FLOOR_BPS = 9_000;
    /** Záujem o poistky v % bežného záujmu. */
    public static final int INSURER_PCT = 150;
    /** Úrok z úveru pre firmu so zvýhodnením v % bežného úroku. */
    public static final int LOAN_RATE_PCT = 80;
    /** Dôvera v noviny s výsadným menom neklesne pod túto hodnotu (bežné končia tam, kam siaha ich redakcia). */
    public static final double PRESS_TRUST = 0.95;
    /** Podiel čitateľov, ktorý si také noviny vezmú; o zvyšok sa delia všetky ostatné. */
    public static final double PRESS_SHARE = 0.85;
    /** Koľko inzerátov sa do nich zmestí (bežne {@code PressBook.AD_SLOTS}). */
    public static final int PRESS_ADS = 6;
    /** Do akého násobku ceny mestských novín čitatelia neodchádzajú. */
    public static final int PRESS_PRICE = 3;

    public interface Source {
        /** Finančný sektor (banka, poisťovňa, investičná spoločnosť a fondy): {@code owner} je UUID hráča ako text. */
        boolean finance(String owner);

        /** Ostatné firmy: lacnejší úver. */
        boolean trade(String owner);

        /** Vydavateľstvo: noviny, ktoré mesto číta ako prvé. */
        default boolean press(String owner) { return finance(owner); }

        /** Meno, pod ktorým také noviny vychádzajú; prázdne = meno firmy. */
        default String pressName() { return ""; }
    }

    private static volatile @Nullable Source source;
    private static volatile @Nullable Function<String, Optional<Company>> companies;

    private Prestige() {
    }

    public static void setSource(@Nullable Source s) { source = s; }

    /** Economy sem dá register firiem načítaného sveta. */
    public static void bind(@Nullable Function<String, Optional<Company>> lookup) { companies = lookup; }

    /** Je tu mod, ktorý vie, kto je zakladateľ? */
    public static boolean known() { return source != null; }

    public static boolean finance(@Nullable String owner) {
        Source s = source;
        return s != null && owner != null && !owner.isEmpty() && s.finance(owner);
    }

    public static boolean trade(@Nullable String owner) {
        Source s = source;
        return s != null && owner != null && !owner.isEmpty() && (s.trade(owner) || s.finance(owner));
    }

    public static boolean press(@Nullable String owner) {
        Source s = source;
        return s != null && owner != null && !owner.isEmpty() && s.press(owner);
    }

    /** Meno novín firmy: výsadné noviny majú vlastné, ostatné sa volajú ako vydavateľstvo. */
    public static String pressName(Company co) {
        Source s = source;
        String own = s != null && co.ownerKind() == OwnerKind.PLAYER && press(co.owner()) ? s.pressName() : "";
        return own.isEmpty() ? co.name() : own;
    }

    private static @Nullable String ownerOf(@Nullable String companyId) {
        Function<String, Optional<Company>> f = companies;
        if (source == null || f == null || companyId == null || companyId.isEmpty()) return null;
        Company co = f.apply(companyId).orElse(null);
        return co == null || co.ownerKind() != OwnerKind.PLAYER ? null : co.owner();
    }

    /** Finančný dom (podľa ID firmy), ktorého majiteľ má výsadné meno. */
    public static boolean financeFirm(@Nullable String companyId) { return finance(ownerOf(companyId)); }

    /** Účet firmy ({@code company:…}), ktorej majiteľ má lacnejší úver. */
    public static boolean tradeAccount(@Nullable String account) {
        return account != null && account.startsWith("company:") && trade(ownerOf(account.substring("company:".length())));
    }

    public static int bankReputation(int reputation, @Nullable String owner) { return finance(owner) ? Math.max(BANK_FLOOR, reputation) : reputation; }

    public static int trust(int bps, @Nullable String companyId) { return financeFirm(companyId) ? Math.max(TRUST_FLOOR_BPS, bps) : bps; }
}
