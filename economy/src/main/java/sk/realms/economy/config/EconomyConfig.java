package sk.realms.economy.config;

import java.util.LinkedHashMap;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;
import sk.realms.economy.core.BankRules;
import sk.realms.economy.core.BuybackRule;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.MarketRules;
import sk.realms.economy.core.RateRules;
import sk.realms.economy.core.Tuning;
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
    public static final ModConfigSpec.IntValue INFLATION_TARGET_BPS;
    public static final ModConfigSpec.IntValue RATE_STEP_BPS;
    public static final ModConfigSpec.IntValue RATE_MIN_BPS;
    public static final ModConfigSpec.IntValue RATE_MAX_BPS;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> MARKET_GOODS;
    public static final ModConfigSpec.IntValue MARKET_SPREAD_BPS;
    public static final ModConfigSpec.IntValue MARKET_ELASTICITY;
    public static final ModConfigSpec.IntValue MARKET_MIN_FACTOR;
    public static final ModConfigSpec.IntValue MARKET_MAX_FACTOR;
    public static final ModConfigSpec.IntValue MARKET_MAX_STOCK;
    public static final ModConfigSpec.IntValue MARKET_FEE_BPS;
    public static final ModConfigSpec.IntValue MARKET_ORDER_DAYS;
    public static final ModConfigSpec.IntValue MARKET_MAX_ORDERS;
    public static final ModConfigSpec.IntValue MARKET_NPC_SUPPLY;
    public static final ModConfigSpec.IntValue MARKET_REVERSION;
    public static final ModConfigSpec.LongValue CITY_BUDGET;
    public static final ModConfigSpec.LongValue CITY_DEBT_LIMIT;
    public static final ModConfigSpec.LongValue CO_MIN_SOLE;
    public static final ModConfigSpec.LongValue CO_MIN_SINGLE_LLC;
    public static final ModConfigSpec.LongValue CO_MIN_LLC;
    public static final ModConfigSpec.LongValue CO_MIN_JSC;
    public static final ModConfigSpec.LongValue CO_MIN_LIGHT;
    public static final ModConfigSpec.LongValue CO_MIN_FULL;
    private static final ModConfigSpec.LongValue CO_MIN_INSURER;
    private static final ModConfigSpec.IntValue CO_SCALE_BANK, CO_SCALE_INSURER, CO_SCALE_INVEST, CO_SCALE_LICENSE;
    private static final ModConfigSpec.LongValue CO_INSURER_FEE;
    public static final ModConfigSpec.LongValue CO_REGISTRY_FEE;
    public static final ModConfigSpec.LongValue CO_LIGHT_FEE;
    public static final ModConfigSpec.LongValue CO_FULL_FEE;
    public static final ModConfigSpec.LongValue CO_MIN_INVEST;
    public static final ModConfigSpec.LongValue CO_INVEST_FEE;
    public static final ModConfigSpec.IntValue CO_UNPAID_DAYS;
    public static final ModConfigSpec.IntValue CO_NAME_RESERVE;
    public static final ModConfigSpec.BooleanValue CO_BANKS;
    public static final ModConfigSpec.IntValue CO_PRICES_VERSION;
    public static final ModConfigSpec.LongValue CO_ACCOUNTANT;
    /** Verzia cenníka firiem: 2 = reálne eurá (21.12.2026). Starší config sa pri načítaní prepíše na nové predvolené sumy. */
    public static final int COMPANY_PRICES_VERSION = 3;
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
        RateRules rr = RateRules.DEFAULTS;
        INFLATION_TARGET_BPS = b.comment("Cieľová zmena cien košíka mestského trhu za obdobie v bázických bodoch (20 = 0,2 % za 7 dní).")
                .defineInRange("inflation_target_bps", rr.targetBps(), -1_000, 1_000);
        RATE_STEP_BPS = b.comment("Najväčšia zmena sadzby naraz (bázické body).").defineInRange("rate_step_bps", rr.stepBps(), 0, 1_000);
        RATE_MIN_BPS = b.comment("Najnižšia sadzba CB.").defineInRange("rate_min_bps", rr.minBps(), 0, 10_000);
        RATE_MAX_BPS = b.comment("Najvyššia sadzba CB.").defineInRange("rate_max_bps", rr.maxBps(), 0, 10_000);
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

        MarketRules m = MarketRules.DEFAULTS;
        b.comment("Mestský trh a trhovisko. Ceny tovarov v stotinách eura, len celé eurá (600 = 6 €).").push("market");
        MARKET_GOODS = b.comment("Tovary: id;FOOD|BUILDING|CRAFT;základná cena;cieľová zásoba;spotreba za deň")
                .defineListAllowEmpty("goods", MarketGood.defaultConfig(), () -> "minecraft:wheat;FOOD;150;640;64", o -> o instanceof String);
        MARKET_SPREAD_BPS = b.comment("Prirážka/zrážka mesta k strednej cene (1000 = 10 %).").defineInRange("spread_bps", m.spreadBps(), 0, 5_000);
        MARKET_ELASTICITY = b.comment("Citlivosť ceny na zásobu v % (70 = cena ~ (cieľ/zásoba)^0,7).").defineInRange("elasticity_pct", m.elasticityPct(), 0, 300);
        MARKET_MIN_FACTOR = b.comment("Najnižšia cena v % základnej.").defineInRange("min_factor_pct", m.minFactorPct(), 1, 100);
        MARKET_MAX_FACTOR = b.comment("Najvyššia cena v % základnej.").defineInRange("max_factor_pct", m.maxFactorPct(), 100, 2_000);
        MARKET_MAX_STOCK = b.comment("Nad túto zásobu (v % cieľovej) mesto nevykupuje.").defineInRange("max_stock_pct", m.maxStockPct(), 100, 2_000);
        MARKET_FEE_BPS = b.comment("Poplatok trhoviska z obchodu medzi účastníkmi, platí predávajúci (100 = 1 %).").defineInRange("fee_bps", m.feeBps(), 0, 2_000);
        MARKET_ORDER_DAYS = b.comment("Po koľkých dňoch vyprší nevybavená objednávka.").defineInRange("order_days", m.orderDays(), 1, 28);
        MARKET_MAX_ORDERS = b.comment("Max. otvorených objednávok jedného hráča.").defineInRange("max_orders", m.maxOrders(), 1, 50);
        MARKET_NPC_SUPPLY = b.comment("Dodávka okolitých NPC výrobcov za deň v % spotreby.").defineInRange("npc_supply_pct", m.npcSupplyPct(), 0, 200);
        MARKET_REVERSION = b.comment("Návrat zásoby k cieľu za deň v % rozdielu.").defineInRange("reversion_pct", m.reversionPct(), 0, 100);
        CITY_BUDGET = b.comment("Rozpočet mesta; prebytok nad ním spláca dlh u CB.").defineInRange("city_budget", m.cityBudget(), 0, 100_000_000L);
        CITY_DEBT_LIMIT = b.comment("Najväčší dlh mesta u CB na výkup tovaru.").defineInRange("city_debt_limit", m.cityDebtLimit(), 0, 100_000_000L);
        CompanyRules c = CompanyRules.DEFAULTS;
        b.comment("Register firiem: imanie, poplatky mestu, mzdy. Sumy v celých eurách (cenník 21.12.2026). Výsledok firmy za period_days.").push("companies");
        CO_MIN_SOLE = b.comment("Minimálne imanie živnosti.").defineInRange("min_capital_sole_trader", c.minCapitalSoleTrader(), 0, 100_000_000L);
        CO_MIN_SINGLE_LLC = b.comment("Minimálne imanie jednoosobovej s.r.o.").defineInRange("min_capital_single_llc", c.minCapitalSingleLlc(), 0, 100_000_000L);
        CO_MIN_LLC = b.comment("Minimálne imanie s.r.o.").defineInRange("min_capital_llc", c.minCapitalLlc(), 0, 100_000_000L);
        CO_MIN_JSC = b.comment("Minimálne imanie a.s.").defineInRange("min_capital_joint_stock", c.minCapitalJointStock(), 0, 100_000_000L);
        CO_MIN_LIGHT = b.comment("Minimálne imanie firmy s ľahkou licenciou.").defineInRange("min_capital_light_license", c.minCapitalLight(), 0, 100_000_000L);
        CO_MIN_FULL = b.comment("Minimálne imanie firmy s plnou licenciou (banka).").defineInRange("min_capital_full_license", c.minCapitalFull(), 0, 1_000_000_000L);
        CO_SCALE_BANK = b.comment("Imanie banky ako podiel z úspor domácností mesta (100 = 1 %; 0 = pevná suma min_capital_full).").defineInRange("bank_capital_city_bps", 3_500, 0, 10_000);
        CO_SCALE_INSURER = b.comment("Imanie poisťovne ako podiel z úspor domácností mesta (0 = pevná suma).").defineInRange("insurer_capital_city_bps", 1_200, 0, 10_000);
        CO_SCALE_INVEST = b.comment("Imanie investičnej spoločnosti ako podiel z úspor domácností mesta (0 = pevná suma).").defineInRange("investment_capital_city_bps", 600, 0, 10_000);
        CO_SCALE_LICENSE = b.comment("Licencia finančnej firmy ako podiel z jej imania (100 = 1 %).").defineInRange("license_capital_bps", 1_000, 0, 10_000);
        CO_MIN_INSURER = b.comment("Minimálne imanie poisťovne.").defineInRange("min_capital_insurer", c.minCapitalInsurer(), 0, 1_000_000_000L);
        CO_INSURER_FEE = b.comment("Licencia poisťovne.").defineInRange("insurer_license_fee", c.insurerLicenseFee(), 0, 10_000_000L);
        CO_REGISTRY_FEE = b.comment("Poplatok mestu za zápis do registra.").defineInRange("registry_fee", c.registryFee(), 0, 1_000_000L);
        CO_LIGHT_FEE = b.comment("Poplatok za ľahkú licenciu.").defineInRange("light_license_fee", c.lightLicenseFee(), 0, 1_000_000L);
        CO_FULL_FEE = b.comment("Poplatok za plnú licenciu.").defineInRange("full_license_fee", c.fullLicenseFee(), 0, 10_000_000L);
        CO_MIN_INVEST = b.comment("Minimálne imanie investičnej spoločnosti.").defineInRange("min_capital_investment", c.minCapitalInvestment(), 0, 1_000_000_000L);
        CO_INVEST_FEE = b.comment("Poplatok za licenciu investičnej spoločnosti.").defineInRange("investment_license_fee", c.investmentLicenseFee(), 0, 10_000_000L);
        CO_UNPAID_DAYS = b.comment("Po koľkých nevyplatených výplatách (mzdy sa vyplácajú raz za period_days) NPC pracovníci odídu.").defineInRange("unpaid_paydays_to_quit", c.unpaidPaydaysToQuit(), 1, 30);
        CO_NAME_RESERVE = b.comment("Koľko dní ostane meno zatvorenej firmy obsadené.").defineInRange("name_reserve_days", c.nameReserveDays(), 0, 365);
        CO_BANKS = b.comment("Dá sa založiť banka? (Zapne míľnik Banka hráča.)").define("banks_enabled", c.banksEnabled());
        CO_ACCOUNTANT = b.comment("Denná mzda plateného účtovníka firmy v eurách (denné upozornenia na stratu, výplaty a dlh).").defineInRange("accountant_wage", 120L, 1L, 100_000L);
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
            BuybackRule raw = SPEC.isLoaded()
                    ? new BuybackRule(d.material(), v.base().get(), v.floor().get(), v.limit().get(), v.decay().get())
                    : d;
            // Výkupná cena sleduje mzdy mesta, inak by prvé peniaze nového hráča stratili hodnotu oproti všetkému ostatnému.
            int level = sk.realms.economy.core.PriceLevel.bps();
            out.put(e.getKey(), new BuybackRule(raw.material(), sk.realms.economy.core.PriceLevel.scale(raw.basePrice(), level),
                    sk.realms.economy.core.PriceLevel.scale(raw.floorPrice(), level), raw.weeklyLimit(), raw.decayBasisPoints()));
        }
        return out;
    }

    public static BankRules bankRules() { return bankRulesRaw().scaled(sk.realms.economy.core.PriceLevel.bps()); }

    private static BankRules bankRulesRaw() {
        if (!SPEC.isLoaded()) return BankRules.DEFAULTS;
        return new BankRules(CARD_FEE.get(), TERMINAL_FEE.get(), PAYMENT_FEE_BPS.get(), ATM_DAILY_LIMIT.get(), INSTANT_LIMIT.get(),
                VAULT_TARGET.get(), ORDER_DELAY_DAYS.get());
    }

    public static MarketRules marketRules() { return marketRulesRaw().scaled(sk.realms.economy.core.PriceLevel.bps()); }

    private static MarketRules marketRulesRaw() {
        if (!SPEC.isLoaded()) return Tuning.market(MarketRules.DEFAULTS);
        MarketRules d = MarketRules.DEFAULTS;
        return Tuning.market(new MarketRules(MarketGood.parseAll(MARKET_GOODS.get()), MARKET_SPREAD_BPS.get(), MARKET_ELASTICITY.get(), MARKET_MIN_FACTOR.get(),
                MARKET_MAX_FACTOR.get(), MARKET_MAX_STOCK.get(), MARKET_FEE_BPS.get(), MARKET_ORDER_DAYS.get(), MARKET_MAX_ORDERS.get(),
                MARKET_NPC_SUPPLY.get(), MARKET_REVERSION.get(), CITY_BUDGET.get(), CITY_DEBT_LIMIT.get(), d.historyDays()));
    }

    public static RateRules rateRules() {
        if (!SPEC.isLoaded()) return RateRules.DEFAULTS;
        return new RateRules(INFLATION_TARGET_BPS.get(), RATE_STEP_BPS.get(), RATE_MIN_BPS.get(), RATE_MAX_BPS.get());
    }

    /** Pravidlá firiem pre mesto, ktorého domácnosti majú úspory {@code cityMoney} eur (imanie finančných firiem rastie s mestom). */
    public static CompanyRules companyRules(long cityMoney) {
        if (!SPEC.isLoaded()) return companyRules().forCity(cityMoney, 3_500, 1_200, 600, 1_000);
        return companyRules().forCity(cityMoney, CO_SCALE_BANK.get(), CO_SCALE_INSURER.get(), CO_SCALE_INVEST.get(), CO_SCALE_LICENSE.get());
    }

    public static CompanyRules companyRules() { return companyRulesRaw().scaled(sk.realms.economy.core.PriceLevel.bps()); }

    private static CompanyRules companyRulesRaw() {
        if (!SPEC.isLoaded()) return CompanyRules.DEFAULTS;
        return new CompanyRules(CO_MIN_SOLE.get(), CO_MIN_SINGLE_LLC.get(), CO_MIN_LLC.get(), CO_MIN_JSC.get(), CO_MIN_LIGHT.get(),
                CO_MIN_FULL.get(), Tuning.get("city.registry", CO_REGISTRY_FEE.get()), CO_LIGHT_FEE.get(), CO_FULL_FEE.get(),
                CO_MIN_INVEST.get(), CO_INVEST_FEE.get(), CO_UNPAID_DAYS.get(),
                CO_NAME_RESERVE.get(), PERIOD_DAYS.get(), CO_BANKS.get(), CO_MIN_INSURER.get(), CO_INSURER_FEE.get());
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
        // Verzia 3: míľnik Banka hráča zapína zakladanie bánk aj v starších svetoch.
        CO_BANKS.set(d.banksEnabled());
        CO_PRICES_VERSION.set(COMPANY_PRICES_VERSION);
        SPEC.save();
        sk.realms.economy.RealmsEconomy.LOGGER.info("REALMS Economy: cenník firiem prevedený na eurá (verzia {}).", COMPANY_PRICES_VERSION);
    }
}
