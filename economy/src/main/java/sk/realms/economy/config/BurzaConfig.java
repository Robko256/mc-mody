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

    static {
        InvestRules d = InvestRules.DEFAULTS;
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Burza: ceny akcií sa prepočítajú raz za herný deň. Sadzby v bázických bodoch (100 = 1 %).").push("market");
        SPREAD = b.comment("Rozpätie burzy na každú stranu (nákup drahšie, predaj lacnejšie).").defineInRange("spread_bps", d.spreadBps(), 0, 1_000);
        EVENT_CHANCE = b.comment("Šanca udalosti v sektore za deň.").defineInRange("event_chance_bps", d.eventChanceBps(), 0, 10_000);
        CRISIS_CHANCE = b.comment("Šanca krízy alebo rozmachu celého trhu za deň.").defineInRange("crisis_chance_bps", d.crisisChanceBps(), 0, 10_000);
        MARKET_HOLD = b.comment("Podiel NPC firmy, ktorý sa pri zápise dá na burzu (nový svet).").defineInRange("market_hold_bps", d.marketHoldBps(), 0, 10_000);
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
        RATE_DAYS = b.comment("Sadzba centrálnej banky (a prirážky dlhopisov a nájmov) je výnos fondu za toľkoto herných dní. Viac dní = nižšie výnosy.").defineInRange("rate_days", d.rateDays(), 1, 365);
        NPC_INVEST = b.comment("Ako veľmi domácnosti investujú cez fondy a maklérov (10 000 = bežne, 0 = vôbec).").defineInRange("npc_invest_bps", d.npcInvestBps(), 0, 15_000);
        b.pop();
        b.comment("Makléri").push("brokers");
        CITY_BROKER = b.comment("Poplatok Mestskej investičnej za pokyn z maklérskej knihy.").defineInRange("city_fee_bps", d.cityBrokerBps(), 0, 1_000);
        b.pop();
        SPEC = b.build();
    }

    private BurzaConfig() {
    }

    /** Pravidlá z configu (bez načítaného configu predvolené). */
    public static InvestRules rules() {
        if (!SPEC.isLoaded()) return InvestRules.DEFAULTS;
        return new InvestRules(SPREAD.get(), Tuning.get("exchange.event", EVENT_CHANCE.get()), Tuning.get("exchange.crisis", CRISIS_CHANCE.get()), MARKET_HOLD.get(), Tuning.get("exchange.fee", LISTING_FEE.get()),
                LISTING_CAPITAL.get(), LISTING_REPORTS.get(), LISTING_PROFITABLE.get(), LISTING_FLOAT.get(), RATE_DAYS.get(), CITY_BROKER.get(),
                Tuning.get("people.invest", NPC_INVEST.get()), LISTED_WAGE.get());
    }
}
