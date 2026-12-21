package sk.realms.economy.config;

import java.util.LinkedHashMap;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;
import sk.realms.economy.core.BankRules;
import sk.realms.economy.core.BuybackRule;
import sk.realms.economy.core.company.CompanyRules;

/**
 * Nastavenia servera (súbor {@code serverconfig/realms_economy-server.toml} vo svete).
 * Všetky ekonomické čísla sú ilustračné – ladia sa až po prototype (docs/economy/10, bod 7).
 */
public final class EconomyConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.IntValue PERIOD_DAYS;
    public static final ModConfigSpec.IntValue BASE_RATE_BPS;
    public static final ModConfigSpec.IntValue JOURNAL_LIMIT;
    public static final ModConfigSpec.IntValue EVENT_LIMIT;
    public static final ModConfigSpec.IntValue STATEMENT_LINES;
    public static final ModConfigSpec.IntValue BANK_STATEMENT_LINES;
    public static final ModConfigSpec.LongValue CARD_FEE;
    public static final ModConfigSpec.LongValue TERMINAL_FEE;
    public static final ModConfigSpec.IntValue PAYMENT_FEE_BPS;
    public static final ModConfigSpec.LongValue ATM_DAILY_LIMIT;
    public static final ModConfigSpec.LongValue INSTANT_LIMIT;
    public static final ModConfigSpec.LongValue VAULT_TARGET;
    public static final ModConfigSpec.IntValue ORDER_DELAY_DAYS;
    public static final ModConfigSpec.LongValue CO_MIN_SOLE;
    public static final ModConfigSpec.LongValue CO_MIN_SINGLE_LLC;
    public static final ModConfigSpec.LongValue CO_MIN_LLC;
    public static final ModConfigSpec.LongValue CO_MIN_JSC;
    public static final ModConfigSpec.LongValue CO_MIN_LIGHT;
    public static final ModConfigSpec.LongValue CO_MIN_FULL;
    public static final ModConfigSpec.LongValue CO_REGISTRY_FEE;
    public static final ModConfigSpec.LongValue CO_LIGHT_FEE;
    public static final ModConfigSpec.LongValue CO_FULL_FEE;
    public static final ModConfigSpec.IntValue CO_UNPAID_DAYS;
    public static final ModConfigSpec.IntValue CO_NAME_RESERVE;
    public static final ModConfigSpec.BooleanValue CO_BANKS;
    public static final ModConfigSpec.IntValue CO_PRICES_VERSION;
    /** Verzia cenníka firiem: 2 = reálne eurá (21.12.2026). Starší config sa pri načítaní prepíše na nové predvolené sumy. */
    public static final int COMPANY_PRICES_VERSION = 2;
    private static final Map<String, RuleValues> BUYBACK = new LinkedHashMap<>();

    private record RuleValues(ModConfigSpec.LongValue base, ModConfigSpec.LongValue floor,
                              ModConfigSpec.IntValue limit, ModConfigSpec.IntValue decay, BuybackRule defaults) {
    }

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Čas a centrálna banka").push("central_bank");
        PERIOD_DAYS = b.comment("Dĺžka zúčtovacieho obdobia v herných dňoch (max. 7). Limit výkupu a oznámenie sadzby.")
                .defineInRange("period_days", 7, 1, 7);
        BASE_RATE_BPS = b.comment("Počiatočná základná sadzba CB v bázických bodoch (300 = 3 %).")
                .defineInRange("base_rate_bps", 300, 0, 10_000);
        b.pop();

        b.comment("Výkup vzácnych surovín centrálnou bankou (vznik nových peňazí). Ceny v €.").push("buyback");
        rule(b, "diamond", BuybackRule.DIAMOND);
        rule(b, "emerald", BuybackRule.EMERALD);
        b.pop();

        BankRules d = BankRules.DEFAULTS;
        b.comment("Mestská banka (NPC): pobočka, bankomat, karty a terminály. Sumy v €.").push("city_bank");
        CARD_FEE = b.comment("Poplatok za vydanie karty.").defineInRange("card_fee", d.cardFee(), 0, 1_000_000L);
        TERMINAL_FEE = b.comment("Poplatok za vydanie platobného terminálu.").defineInRange("terminal_fee", d.terminalFee(), 0, 1_000_000L);
        PAYMENT_FEE_BPS = b.comment("Poplatok banky z platby terminálom v bázických bodoch (100 = 1 %), platí obchodník.")
                .defineInRange("payment_fee_bps", d.paymentFeeBps(), 0, 5_000);
        ATM_DAILY_LIMIT = b.comment("Max. výber z bankomatov na jednu kartu za herný deň.").defineInRange("atm_daily_limit", d.atmDailyLimit(), 1, 1_000_000L);
        INSTANT_LIMIT = b.comment("Najväčší výber v pobočke bez ohlásenia; väčší sa ohlási a mince sú pripravené neskôr.")
                .defineInRange("instant_limit", d.instantLimit(), 1, 1_000_000L);
        VAULT_TARGET = b.comment("Zásoba mincí v trezore, ktorú si banka každý deň doobjedná od CB.").defineInRange("vault_target", d.vaultTarget(), 0, 100_000_000L);
        ORDER_DELAY_DAYS = b.comment("Za koľko herných dní sú ohlásené mince pripravené.").defineInRange("order_delay_days", d.orderDelayDays(), 1, 7);
        b.pop();

        CompanyRules c = CompanyRules.DEFAULTS;
        b.comment("Register firiem: imanie, poplatky mestu, mzdy. Sumy v celých eurách (cenník 21.12.2026). Výsledok firmy za period_days.").push("companies");
        CO_MIN_SOLE = b.comment("Minimálne imanie živnosti.").defineInRange("min_capital_sole_trader", c.minCapitalSoleTrader(), 0, 100_000_000L);
        CO_MIN_SINGLE_LLC = b.comment("Minimálne imanie jednoosobovej s.r.o.").defineInRange("min_capital_single_llc", c.minCapitalSingleLlc(), 0, 100_000_000L);
        CO_MIN_LLC = b.comment("Minimálne imanie s.r.o.").defineInRange("min_capital_llc", c.minCapitalLlc(), 0, 100_000_000L);
        CO_MIN_JSC = b.comment("Minimálne imanie a.s.").defineInRange("min_capital_joint_stock", c.minCapitalJointStock(), 0, 100_000_000L);
        CO_MIN_LIGHT = b.comment("Minimálne imanie firmy s ľahkou licenciou.").defineInRange("min_capital_light_license", c.minCapitalLight(), 0, 100_000_000L);
        CO_MIN_FULL = b.comment("Minimálne imanie firmy s plnou licenciou (banka).").defineInRange("min_capital_full_license", c.minCapitalFull(), 0, 1_000_000_000L);
        CO_REGISTRY_FEE = b.comment("Poplatok mestu za zápis do registra.").defineInRange("registry_fee", c.registryFee(), 0, 1_000_000L);
        CO_LIGHT_FEE = b.comment("Poplatok za ľahkú licenciu.").defineInRange("light_license_fee", c.lightLicenseFee(), 0, 1_000_000L);
        CO_FULL_FEE = b.comment("Poplatok za plnú licenciu.").defineInRange("full_license_fee", c.fullLicenseFee(), 0, 10_000_000L);
        CO_UNPAID_DAYS = b.comment("Po koľkých nevyplatených výplatách (mzdy sa vyplácajú raz za period_days) NPC pracovníci odídu.").defineInRange("unpaid_paydays_to_quit", c.unpaidPaydaysToQuit(), 1, 30);
        CO_NAME_RESERVE = b.comment("Koľko dní ostane meno zatvorenej firmy obsadené.").defineInRange("name_reserve_days", c.nameReserveDays(), 0, 365);
        CO_BANKS = b.comment("Dá sa založiť banka? (Zapne míľnik Banka hráča.)").define("banks_enabled", c.banksEnabled());
        CO_PRICES_VERSION = b.comment("Verzia cenníka (nemeniť). Nižšia hodnota = pri štarte sa sumy imania a poplatkov nastavia na aktuálny cenník.")
                .defineInRange("prices_version", 0, 0, 1_000);
        b.pop();

        b.comment("Evidencia").push("records");
        JOURNAL_LIMIT = b.comment("Koľko posledných transakcií uchovať v histórii.").defineInRange("journal_limit", 20_000, 100, 1_000_000);
        EVENT_LIMIT = b.comment("Koľko posledných ekonomických udalostí uchovať (pre nástenku a noviny).").defineInRange("event_limit", 2_000, 100, 100_000);
        STATEMENT_LINES = b.comment("Počet riadkov výpisu v pokladni.").defineInRange("statement_lines", 5, 1, 5);
        BANK_STATEMENT_LINES = b.comment("Koľko posledných pohybov ukáže výpis v Mestskej banke (posúva sa kolieskom).")
                .defineInRange("bank_statement_lines", 50, 5, 100);
        b.pop();
        SPEC = b.build();
    }

    private static void rule(ModConfigSpec.Builder b, String key, BuybackRule d) {
        b.push(key);
        RuleValues v = new RuleValues(
                b.comment("Cena prvého kusu v 7-dňovom období.").defineInRange("base_price", d.basePrice(), 0, 1_000_000L),
                b.comment("Najnižšia cena kusu (cenové dno).").defineInRange("floor_price", d.floorPrice(), 0, 1_000_000L),
                b.comment("Max. kusov od jedného hráča za obdobie (0 = výkup vypnutý).").defineInRange("period_limit", d.weeklyLimit(), 0, 100_000),
                b.comment("Pokles ceny za každý ďalší kus v bázických bodoch (100 = 1 %).").defineInRange("decay_bps", d.decayBasisPoints(), 0, 10_000),
                d);
        BUYBACK.put(d.material(), v);
        b.pop();
    }

    private EconomyConfig() {
    }

    /** Aktuálne pravidlá výkupu; mimo načítaného configu (JUnit) predvolené hodnoty. */
    public static Map<String, BuybackRule> buybackRules() {
        Map<String, BuybackRule> out = new LinkedHashMap<>();
        for (Map.Entry<String, RuleValues> e : BUYBACK.entrySet()) {
            RuleValues v = e.getValue();
            BuybackRule d = v.defaults();
            out.put(e.getKey(), SPEC.isLoaded()
                    ? new BuybackRule(d.material(), v.base().get(), v.floor().get(), v.limit().get(), v.decay().get())
                    : d);
        }
        return out;
    }

    public static BankRules bankRules() {
        if (!SPEC.isLoaded()) return BankRules.DEFAULTS;
        return new BankRules(CARD_FEE.get(), TERMINAL_FEE.get(), PAYMENT_FEE_BPS.get(), ATM_DAILY_LIMIT.get(), INSTANT_LIMIT.get(),
                VAULT_TARGET.get(), ORDER_DELAY_DAYS.get());
    }

    public static CompanyRules companyRules() {
        if (!SPEC.isLoaded()) return CompanyRules.DEFAULTS;
        return new CompanyRules(CO_MIN_SOLE.get(), CO_MIN_SINGLE_LLC.get(), CO_MIN_LLC.get(), CO_MIN_JSC.get(), CO_MIN_LIGHT.get(),
                CO_MIN_FULL.get(), CO_REGISTRY_FEE.get(), CO_LIGHT_FEE.get(), CO_FULL_FEE.get(), CO_UNPAID_DAYS.get(),
                CO_NAME_RESERVE.get(), PERIOD_DAYS.get(), CO_BANKS.get());
    }

    public static int periodDays() { return SPEC.isLoaded() ? PERIOD_DAYS.get() : 7; }
    public static int baseRateBps() { return SPEC.isLoaded() ? BASE_RATE_BPS.get() : 300; }
    public static int journalLimit() { return SPEC.isLoaded() ? JOURNAL_LIMIT.get() : 20_000; }
    public static int eventLimit() { return SPEC.isLoaded() ? EVENT_LIMIT.get() : 2_000; }
    public static int statementLines() { return SPEC.isLoaded() ? STATEMENT_LINES.get() : 5; }

    public static int bankStatementLines() { return SPEC.isLoaded() ? BANK_STATEMENT_LINES.get() : 50; }

    /** Pri načítaní configu: starý cenník (zlaté) prepíše na aktuálne predvolené sumy v eurách, raz. */
    public static void onLoad(net.neoforged.fml.event.config.ModConfigEvent event) {
        if (event.getConfig().getSpec() != SPEC || CO_PRICES_VERSION.get() >= COMPANY_PRICES_VERSION) return;
        CompanyRules d = CompanyRules.DEFAULTS;
        CO_MIN_SOLE.set(d.minCapitalSoleTrader());
        CO_MIN_SINGLE_LLC.set(d.minCapitalSingleLlc());
        CO_MIN_LLC.set(d.minCapitalLlc());
        CO_MIN_JSC.set(d.minCapitalJointStock());
        CO_MIN_LIGHT.set(d.minCapitalLight());
        CO_MIN_FULL.set(d.minCapitalFull());
        CO_REGISTRY_FEE.set(d.registryFee());
        CO_LIGHT_FEE.set(d.lightLicenseFee());
        CO_FULL_FEE.set(d.fullLicenseFee());
        CO_PRICES_VERSION.set(COMPANY_PRICES_VERSION);
        SPEC.save();
        sk.realms.economy.RealmsEconomy.LOGGER.info("REALMS Economy: cenník firiem prevedený na eurá (verzia {}).", COMPANY_PRICES_VERSION);
    }
}
