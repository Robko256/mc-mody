package sk.realms.economy.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import sk.realms.economy.core.Tuning;
import sk.realms.economy.invest.InvestRules;

/**
 * Nastavenia burzy a fondov (súbor {@code serverconfig/realms_economy-burza.toml} vo svete). Podmienky vstupu na
 * burzu bude neskôr určovať vláda (Governance); dovtedy ich drží tento súbor.
 */
public final class BurzaConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.IntValue SPREAD;
    private static final ModConfigSpec.IntValue EVENT_CHANCE;
    private static final ModConfigSpec.IntValue CRISIS_CHANCE;
    private static final ModConfigSpec.IntValue MARKET_HOLD;
    private static final ModConfigSpec.LongValue LISTING_FEE;
    private static final ModConfigSpec.LongValue LISTING_CAPITAL;
    private static final ModConfigSpec.IntValue LISTING_REPORTS;
    private static final ModConfigSpec.IntValue LISTING_PROFITABLE;
    private static final ModConfigSpec.IntValue LISTING_FLOAT;
    private static final ModConfigSpec.LongValue LISTED_WAGE;
    private static final ModConfigSpec.IntValue RATE_DAYS;
    private static final ModConfigSpec.IntValue CITY_BROKER;
    private static final ModConfigSpec.IntValue NPC_INVEST;
    private static final ModConfigSpec.IntValue YEARS_STABLE, YEARS_GROWTH, YEARS_SPECULATIVE, PROFIT_WEEKS, SWING, YEAR_MIN, YEAR_MAX, WORLD, PLAYER_WEEKS, START, GROWTH, RENT, REAL_SECTOR, SAVE;
    private static final ModConfigSpec.BooleanValue REINVEST;

    static {
        InvestRules d = InvestRules.DEFAULTS;
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Burza: ceny akcií sa prepočítajú raz za herný deň. Sadzby v bázických bodoch (100 = 1 %).").push("market");
        SPREAD = b.comment("Rozpätie burzy na každú stranu (nákup drahšie, predaj lacnejšie).").defineInRange("spread_bps", d.spreadBps(), 0, 1_000);
        EVENT_CHANCE = b.comment("Šanca udalosti v sektore za deň.").defineInRange("event_chance_bps", d.eventChanceBps(), 0, 10_000);
        CRISIS_CHANCE = b.comment("Šanca krízy alebo rozmachu celého trhu za deň.").defineInRange("crisis_chance_bps", d.crisisChanceBps(), 0, 10_000);
        MARKET_HOLD = b.comment("Podiel NPC firmy, ktorý sa pri zápise dá na burzu (nový svet).").defineInRange("market_hold_bps", d.marketHoldBps(), 0, 10_000);
        b.pop();
        b.comment("Ocenenie akcií mestských firiem. Výnos akcie za herný rok (cena + dividendy) ostáva v pásme year_min_pct až year_max_pct; výnimkou je firma v reštrukturalizácii a krach.").push("pricing");
        YEARS_STABLE = b.comment("Stabilná firma stojí toľko ročných ziskov akcionárov (16 = dividenda asi 5 % ročne).").defineInRange("years_stable", d.yearsStable(), 1, 200);
        YEARS_GROWTH = b.comment("To isté pre rastovú firmu.").defineInRange("years_growth", d.yearsGrowth(), 1, 200);
        YEARS_SPECULATIVE = b.comment("To isté pre špekulatívnu firmu.").defineInRange("years_speculative", d.yearsSpeculative(), 1, 200);
        PROFIT_WEEKS = b.comment("Z koľkých týždenných výkazov sa ráta, ako sa firme práve darí.").defineInRange("profit_weeks", d.profitWeeks(), 1, 52);
        SWING = b.comment("Ako silno kolíše nálada trhu v % (100 = bežne, 0 = vôbec).").defineInRange("swing_pct", d.swingPct(), 0, 300);
        YEAR_MIN = b.comment("Najhorší výnos akcie zdravej firmy za herný rok v %.").defineInRange("year_min_pct", d.yearMinPct(), -90, 0);
        YEAR_MAX = b.comment("Najlepší výnos akcie za herný rok v % (vrátane dividend).").defineInRange("year_max_pct", d.yearMaxPct(), 0, 500);
        WORLD = b.comment("Ročný rast zahraničných akcií v akciovom fonde (100 = 1 %).").defineInRange("world_drift_bps", d.worldDriftBps(), -2_000, 2_000);
        PLAYER_WEEKS = b.comment("Firma hráča na burze stojí toľko priemerných týždenných ziskov.").defineInRange("player_firm_weeks", d.playerFirmWeeks(), 1, 1_000);
        START = b.comment("Bežný zisk novej mestskej firmy sa odhadne na toľko % prvého výkazu.").defineInRange("start_pct", d.startPct(), 1, 100);
        GROWTH = b.comment("O koľko ročne rastie cena akcie zdravej mestskej firmy (100 = 1 %).").defineInRange("growth_bps", d.growthBps(), -2_000, 3_000);
        RENT = b.comment("Ročný výnos z nájmu v realitnom fonde nad sadzbu CB (100 = 1 %).").defineInRange("rent_bps", d.rentBps(), 0, 3_000);
        REAL_SECTOR = b.comment("Koľko % realitného fondu sleduje akcie stavebných firiem (zvyšok je nájom).").defineInRange("real_sector_pct", d.realSectorPct(), 0, 100);
        REINVEST = b.comment("Výnos fondu sa hráčovi predvolene pripisuje k vkladu (zložené úročenie); výplatu si zapne sám.").define("reinvest", d.reinvest());
        b.pop();
        b.comment("Podmienky vstupu hráčskej firmy na burzu (len a.s.).").push("listing");
        LISTING_FEE = b.comment("Poplatok mestu v eurách.").defineInRange("fee", d.listingFee(), 0L, 1_000_000_000L);
        LISTING_CAPITAL = b.comment("Najmenšie základné imanie v eurách.").defineInRange("min_capital", d.listingMinCapital(), 0L, 1_000_000_000L);
        LISTING_REPORTS = b.comment("Koľko posledných týždenných výkazov sa posudzuje.").defineInRange("reports", d.listingReports(), 0, 4);
        LISTING_PROFITABLE = b.comment("Koľko z nich musí byť ziskových.").defineInRange("profitable", d.listingProfitable(), 0, 4);
        LISTING_FLOAT = b.comment("Najmenší podiel akcií v predaji.").defineInRange("min_float_bps", d.listingMinFloatBps(), 10, 10_000);
        LISTED_WAGE = b.comment("Najvyššia denná mzda hráča vo firme na burze v eurách.").defineInRange("max_player_wage", d.listedMaxWage(), 1L, 1_000_000L);
        b.pop();
        b.comment("Fondy").push("funds");
        RATE_DAYS = b.comment("Dĺžka herného roka v dňoch (56 = 8 týždňov, asi 19 hodín hrania). Na toľkoto dní sa rátajú všetky ročné výnosy, poplatky za správu a ročné pásmo cien akcií.").defineInRange("rate_days", d.rateDays(), 1, 365);
        NPC_INVEST = b.comment("Ako veľmi domácnosti investujú cez fondy a maklérov (10 000 = bežne, 0 = vôbec).").defineInRange("npc_invest_bps", d.npcInvestBps(), 0, 15_000);
        SAVE = b.comment("Koľko z výplaty posielajú domácnosti bez školy do fondov (200 = 2 %); vzdelanejšie až dvojnásobok.").defineInRange("payroll_save_bps", d.saveBps(), 0, 2_000);
        b.pop();
        b.comment("Makléri").push("brokers");
        CITY_BROKER = b.comment("Poplatok Mestskej investičnej za pokyn z maklérskej knihy.").defineInRange("city_fee_bps", d.cityBrokerBps(), 0, 1_000);
        b.pop();
        SPEC = b.build();
    }

    private BurzaConfig() {
    }

    /** Pravidlá z configu (bez načítaného configu predvolené). */
    public static InvestRules rules() { return rulesRaw().scaled(sk.realms.economy.core.PriceLevel.bps()); }

    private static InvestRules rulesRaw() {
        if (!SPEC.isLoaded()) return InvestRules.DEFAULTS;
        return new InvestRules(SPREAD.get(), Tuning.get("exchange.event", EVENT_CHANCE.get()), Tuning.get("exchange.crisis", CRISIS_CHANCE.get()), MARKET_HOLD.get(), Tuning.get("exchange.fee", LISTING_FEE.get()),
                LISTING_CAPITAL.get(), LISTING_REPORTS.get(), LISTING_PROFITABLE.get(), LISTING_FLOAT.get(), RATE_DAYS.get(), CITY_BROKER.get(),
                Tuning.get("people.invest", NPC_INVEST.get()), LISTED_WAGE.get(),
                YEARS_STABLE.get(), YEARS_GROWTH.get(), YEARS_SPECULATIVE.get(), PROFIT_WEEKS.get(), SWING.get(), YEAR_MIN.get(), YEAR_MAX.get(), WORLD.get(),
                PLAYER_WEEKS.get(), START.get(), GROWTH.get(), RENT.get(), REAL_SECTOR.get(), REINVEST.get(), SAVE.get());
    }
}
