package sk.realms.economy.npc;

import java.util.List;

/**
 * Produkty banky hráča z konfigurátora (12, bod 1). Sumy v celých eurách, sadzby v bázických bodoch za 7 herných dní
 * (100 bps = 1 %). Hra nevynucuje „správne“ hodnoty, len rozumné hranice, aby sa nedali zadať nezmysly.
 *
 * @param currentFee        poplatok za vedenie bežného účtu za 7 dní a domácnosť (aj hráča)
 * @param savingsRateBps    úrok sporiaceho účtu za 7 dní
 * @param savingsMin        minimálny vklad na sporiaci účet (domácnosť s menšími úsporami úrok nedostane)
 * @param earlyWithdrawalBps sankcia za predčasný výber zo sporiaceho účtu (z vybranej sumy pri odchode do inej banky)
 * @param loanRateBps       úrok z úveru za 7 dní
 * @param loanTermWeeks     dĺžka úveru v týždňoch (určuje najmenšiu týždennú splátku)
 * @param autoApproveMax    najväčší úver, ktorý schváli automat; väčší čaká na vlastníka
 * @param maxInstallmentBps najväčšia týždenná splátka (istina + úrok) ako časť týždenných tržieb firmy
 */
public record BankProducts(long currentFee, int savingsRateBps, long savingsMin, int earlyWithdrawalBps, int loanRateBps,
                           int loanTermWeeks, long autoApproveMax, int maxInstallmentBps) {

    public static final long MAX_FEE = 3_000;
    public static final int MAX_RATE_BPS = 500;
    public static final long MAX_SAVINGS_MIN = 1_000_000;
    public static final int MAX_EARLY_BPS = 2_000;
    public static final int MAX_TERM_WEEKS = 52;
    public static final long MAX_AUTO = 10_000_000;

    /** Šablóny pre neskúseného hráča (aj za cenu, že prerobí). */
    public enum Template {
        /** Lacná banka pre všetkých: bez poplatku, nízky úrok, drahší úver, prísny automat. */
        CHEAP(new BankProducts(0, 5, 0, 0, 125, 8, 60_000, 3_000)),
        /** Vyvážená: malý poplatok, úrok ako Mestská banka, bežný úver. */
        BALANCED(new BankProducts(30, 12, 1_500, 200, 110, 12, 150_000, 4_000)),
        /** Pre bohatých: vyšší poplatok, vyšší úrok od veľkého vkladu, lacný a veľký úver. */
        PREMIUM(new BankProducts(75, 30, 60_000, 500, 95, 26, 600_000, 5_000));

        private final BankProducts products;

        Template(BankProducts products) {
            this.products = products;
        }

        public BankProducts products() { return products; }

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final BankProducts DEFAULTS = Template.BALANCED.products();

    /** Hodnoty orezané na povolené hranice. */
    public BankProducts clamped() {
        return new BankProducts(clamp(currentFee, 0, MAX_FEE), (int) clamp(savingsRateBps, 0, MAX_RATE_BPS),
                clamp(savingsMin, 0, MAX_SAVINGS_MIN), (int) clamp(earlyWithdrawalBps, 0, MAX_EARLY_BPS),
                (int) clamp(loanRateBps, 1, MAX_RATE_BPS), (int) clamp(loanTermWeeks, 1, MAX_TERM_WEEKS),
                clamp(autoApproveMax, 0, MAX_AUTO), (int) clamp(maxInstallmentBps, 500, 10_000));
    }

    /** Ktoré pole (0–7) a hodnota; pre sieťový paket konfigurátora. */
    public BankProducts with(int field, long value) {
        BankProducts next = switch (field) {
            case 0 -> new BankProducts(value, savingsRateBps, savingsMin, earlyWithdrawalBps, loanRateBps, loanTermWeeks, autoApproveMax, maxInstallmentBps);
            case 1 -> new BankProducts(currentFee, (int) value, savingsMin, earlyWithdrawalBps, loanRateBps, loanTermWeeks, autoApproveMax, maxInstallmentBps);
            case 2 -> new BankProducts(currentFee, savingsRateBps, value, earlyWithdrawalBps, loanRateBps, loanTermWeeks, autoApproveMax, maxInstallmentBps);
            case 3 -> new BankProducts(currentFee, savingsRateBps, savingsMin, (int) value, loanRateBps, loanTermWeeks, autoApproveMax, maxInstallmentBps);
            case 4 -> new BankProducts(currentFee, savingsRateBps, savingsMin, earlyWithdrawalBps, (int) value, loanTermWeeks, autoApproveMax, maxInstallmentBps);
            case 5 -> new BankProducts(currentFee, savingsRateBps, savingsMin, earlyWithdrawalBps, loanRateBps, (int) value, autoApproveMax, maxInstallmentBps);
            case 6 -> new BankProducts(currentFee, savingsRateBps, savingsMin, earlyWithdrawalBps, loanRateBps, loanTermWeeks, value, maxInstallmentBps);
            case 7 -> new BankProducts(currentFee, savingsRateBps, savingsMin, earlyWithdrawalBps, loanRateBps, loanTermWeeks, autoApproveMax, (int) value);
            default -> this;
        };
        return next.clamped();
    }

    public long field(int field) {
        return switch (field) {
            case 0 -> currentFee;
            case 1 -> savingsRateBps;
            case 2 -> savingsMin;
            case 3 -> earlyWithdrawalBps;
            case 4 -> loanRateBps;
            case 5 -> loanTermWeeks;
            case 6 -> autoApproveMax;
            case 7 -> maxInstallmentBps;
            default -> 0;
        };
    }

    public static final int FIELDS = 8;

    public List<Long> toList() {
        return List.of(currentFee, (long) savingsRateBps, savingsMin, (long) earlyWithdrawalBps, (long) loanRateBps,
                (long) loanTermWeeks, autoApproveMax, (long) maxInstallmentBps);
    }

    public static BankProducts fromList(List<Long> v) {
        if (v == null || v.size() < FIELDS) return DEFAULTS;
        return new BankProducts(v.get(0), v.get(1).intValue(), v.get(2), v.get(3).intValue(), v.get(4).intValue(),
                v.get(5).intValue(), v.get(6), v.get(7).intValue()).clamped();
    }

    /** Týždenná splátka úveru (istina podľa dĺžky + úrok), v celých eurách nahor. */
    public long weeklyInstallment(long amount) {
        long principal = (amount + loanTermWeeks - 1) / Math.max(1, loanTermWeeks);
        long interest = (amount * loanRateBps + 9_999) / 10_000;
        return principal + interest;
    }

    private static long clamp(long v, long min, long max) {
        return Math.max(min, Math.min(max, v));
    }
}
