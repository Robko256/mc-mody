package sk.realms.economy.npc;

import java.util.List;

/**
 * Produkty banky hráča z konfigurátora (12, bod 1). Sumy v celých eurách, sadzby v bázických bodoch za 7 herných dní
 * (100 bps = 1 %). Hra nevynucuje „správne“ hodnoty; hranice sú len technické a následky zlej ceny nesie banka.
 *
 * @param currentFee        poplatok za vedenie bežného účtu za 7 dní a domácnosť (aj hráča)
 * @param savingsRateBps    úrok sporiaceho účtu za 7 dní
 * @param savingsMin        minimálny vklad na sporiaci účet (domácnosť s menšími úsporami úrok nedostane)
 * @param earlyWithdrawalBps sankcia za predčasný výber zo sporiaceho účtu (z vybranej sumy pri odchode do inej banky)
 * @param loanRateBps       úrok z úveru za 7 dní
 * @param loanTermWeeks     dĺžka úveru v týždňoch (určuje najmenšiu týždennú splátku)
 * @param autoApproveMax    najväčší úver, ktorý schváli automat; väčší čaká na vlastníka
 * @param maxInstallmentBps najväčšia týždenná splátka (istina + úrok) ako časť týždenných tržieb firmy
 * @param service           ceny služieb pri prepážke a bankomate (karta, terminál, platba kartou, denný limit bankomatu)
 */
public record BankProducts(long currentFee, int savingsRateBps, long savingsMin, int earlyWithdrawalBps, int loanRateBps,
                           int loanTermWeeks, long autoApproveMax, int maxInstallmentBps, Service service) {

    /**
     * Služby banky hráča. Hodnota {@link #CITY} znamená „ako v Mestskej banke“ (z nastavení sveta), kým ju vlastník neprepíše.
     *
     * @param cardFee       poplatok za vydanie alebo výmenu karty
     * @param terminalFee   cena platobného terminálu
     * @param paymentFeeBps poplatok z platby kartou, platí obchodník
     * @param atmLimit      koľko si klient denne vyberie z bankomatu
     */
    public record Service(long cardFee, long terminalFee, int paymentFeeBps, long atmLimit) {
        public static final long CITY = Integer.MIN_VALUE;
        public static final Service DEFAULT = new Service(CITY, CITY, (int) CITY, CITY);

        Service clamped() {
            return new Service(own(cardFee, 8), own(terminalFee, 9), (int) own(paymentFeeBps, 10), own(atmLimit, 11));
        }

        private static long own(long v, int field) { return v == CITY ? CITY : clamp(v, min(field), max(field)); }
    }

    public static final long MAX_TERMINAL = 100_000;
    public static final int MAX_PAYMENT_BPS = 1_000;
    public static final long MAX_ATM = 1_000_000;

    public BankProducts {
        if (service == null) service = Service.DEFAULT;
    }

    public BankProducts(long currentFee, int savingsRateBps, long savingsMin, int earlyWithdrawalBps, int loanRateBps,
                        int loanTermWeeks, long autoApproveMax, int maxInstallmentBps) {
        this(currentFee, savingsRateBps, savingsMin, earlyWithdrawalBps, loanRateBps, loanTermWeeks, autoApproveMax, maxInstallmentBps, Service.DEFAULT);
    }

    /**
     * Najmenšia a najväčšia hodnota poľa. Od 25. 12. sú to len technické hranice (docs/economy/51): hráč smie napísať aj
     * číslo, ktoré mu uškodí. Čo je ešte bežné, hovorí {@link #usual}; nad tým obrazovka varuje a následky nesie simulácia.
     */
    public static long min(int field) { return signed(field) ? -max(field) : field == 5 ? 1 : field == 7 ? 100 : 0; }

    /** Polia, ktoré smú byť záporné: banka vtedy klientovi platí namiesto toho, aby od neho brala (pri úroku sporenia naopak). */
    public static boolean signed(int field) { return field == 0 || field == 1 || field == 3 || field == 4 || field >= 8 && field <= 10; }

    public static long max(int field) {
        return switch (field) {
            case 1, 3, 4, 7, 10 -> HARD_BPS;
            case 5 -> HARD_WEEKS;
            default -> HARD_MONEY;
        };
    }

    /** Horná hranica bežných hodnôt (do 24. 12. tvrdý strop). Nad ňou klienti odchádzajú alebo banka prerába. */
    public static long usual(int field) {
        return switch (field) {
            case 0, 8 -> MAX_FEE;
            case 1, 4 -> MAX_RATE_BPS;
            case 2 -> MAX_SAVINGS_MIN;
            case 3 -> MAX_EARLY_BPS;
            case 5 -> MAX_TERM_WEEKS;
            case 6 -> MAX_AUTO;
            case 7 -> 10_000;
            case 9 -> MAX_TERMINAL;
            case 10 -> MAX_PAYMENT_BPS;
            default -> MAX_ATM;
        };
    }

    /** Čo hrozí nad bežnou hranicou: {@code true} = odídu klienti (cena je privysoká), {@code false} = banka prerobí (dáva priveľa). */
    public static boolean scaresClients(int field) { return field == 0 || field == 2 || field == 3 || field == 4 || field >= 8 && field <= 10; }

    public static final long HARD_MONEY = 1_000_000_000L;
    /** 10 000 % za týždeň; bráni len pretečeniu, nie zlému rozhodnutiu. */
    public static final int HARD_BPS = 1_000_000, HARD_WEEKS = 520;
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

    /** Hodnoty orezané na technické hranice (pretečenie), nie na „rozumné“. */
    public BankProducts clamped() {
        long[] v = new long[CORE];
        for (int i = 0; i < CORE; i++) v[i] = clamp(field(i), min(i), max(i));
        return new BankProducts(v[0], (int) v[1], v[2], (int) v[3], (int) v[4], (int) v[5], v[6], (int) v[7], service.clamped());
    }

    /** Šablóna mení len úroky a poplatky účtov; ceny služieb, ktoré si vlastník nastavil, ostávajú. */
    public BankProducts withService(Service s) {
        return new BankProducts(currentFee, savingsRateBps, savingsMin, earlyWithdrawalBps, loanRateBps, loanTermWeeks, autoApproveMax, maxInstallmentBps, s);
    }

    /** Ktoré pole (0–7) a hodnota; pre sieťový paket konfigurátora. */
    public BankProducts with(int field, long value) {
        if (field >= 8) {
            Service s = switch (field) {
                case 8 -> new Service(value, service.terminalFee, service.paymentFeeBps, service.atmLimit);
                case 9 -> new Service(service.cardFee, value, service.paymentFeeBps, service.atmLimit);
                case 10 -> new Service(service.cardFee, service.terminalFee, (int) value, service.atmLimit);
                case 11 -> new Service(service.cardFee, service.terminalFee, service.paymentFeeBps, value);
                default -> service;
            };
            return withService(s).clamped();
        }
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
        return next.withService(service).clamped();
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
            case 8 -> service.cardFee;
            case 9 -> service.terminalFee;
            case 10 -> service.paymentFeeBps;
            case 11 -> service.atmLimit;
            default -> 0;
        };
    }

    public static final int FIELDS = 12;
    private static final int CORE = 8;
    /** Značka na konci zoznamu: záporné ceny služieb sú naozaj záporné. Bez nej (svety do 25. 12.) znamená −1 „ako v Mestskej“. */
    private static final long SAVE = 2;

    public List<Long> toList() {
        return List.of(currentFee, (long) savingsRateBps, savingsMin, (long) earlyWithdrawalBps, (long) loanRateBps,
                (long) loanTermWeeks, autoApproveMax, (long) maxInstallmentBps, service.cardFee, service.terminalFee, (long) service.paymentFeeBps, service.atmLimit, SAVE);
    }

    public static BankProducts fromList(List<Long> v) {
        if (v == null || v.size() < CORE) return DEFAULTS;
        // Svet uložený pred cenami služieb má len osem čísel: služby ostanú ako v Mestskej banke.
        Service s = Service.DEFAULT;
        if (v.size() >= FIELDS) {
            long[] x = new long[4];
            for (int i = 0; i < 4; i++) x[i] = v.size() == FIELDS && v.get(CORE + i) < 0 ? Service.CITY : v.get(CORE + i);
            s = new Service(x[0], x[1], (int) x[2], x[3]);
        }
        return new BankProducts(v.get(0), v.get(1).intValue(), v.get(2), v.get(3).intValue(), v.get(4).intValue(),
                v.get(5).intValue(), v.get(6), v.get(7).intValue(), s).clamped();
    }

    /** Týždenná splátka úveru (istina podľa dĺžky + úrok), v celých eurách nahor. */
    public long weeklyInstallment(long amount) {
        long principal = (amount + loanTermWeeks - 1) / Math.max(1, loanTermWeeks);
        long interest = loanRateBps <= 0 ? amount * loanRateBps / 10_000 : (amount * loanRateBps + 9_999) / 10_000;
        return Math.max(0, principal + interest);
    }

    private static long clamp(long v, long min, long max) {
        return Math.max(min, Math.min(max, v));
    }
}
