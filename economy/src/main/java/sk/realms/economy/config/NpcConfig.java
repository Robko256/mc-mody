package sk.realms.economy.config;

import java.util.ArrayList;
import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;
import sk.realms.economy.core.Tuning;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.NpcRules;

/**
 * Nastavenia NPC ekonomiky (súbor {@code serverconfig/realms_economy-npc.toml} vo svete). Čísla sú ilustračné;
 * počty domácností a počiatočné úspory sa prejavia len v novom svete (mesto vzniká pri prvom dni).
 */
public final class NpcConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ENABLED;
    private static final ModConfigSpec.IntValue[] HOUSEHOLDS = new ModConfigSpec.IntValue[3];
    private static final ModConfigSpec.LongValue[] WAGE = new ModConfigSpec.LongValue[3];
    private static final ModConfigSpec.LongValue[] SEED = new ModConfigSpec.LongValue[3];
    private static final ModConfigSpec.IntValue HOUSEHOLDS_PER_FIRM;
    private static final ModConfigSpec.IntValue MAX_FIRMS_PER_SECTOR;
    private static final ModConfigSpec.IntValue CITY_DEPOSIT_RATE;
    private static final ModConfigSpec.IntValue MERCHANT_DEPOSIT_RATE;
    private static final ModConfigSpec.IntValue CITY_NETWORK;
    private static final ModConfigSpec.IntValue MERCHANT_NETWORK;
    private static final ModConfigSpec.IntValue SHAREHOLDER, CITY_SPEND, BANK_PAYOUT, RESERVE_WEEKS, HOUSING_INPUT;
    private static final ModConfigSpec.LongValue CITY_RESERVE;

    static {
        NpcRules d = NpcRules.defaults();
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("NPC ekonomika mesta: domácnosti, NPC banky a NPC firmy. Prepočet raz za herný deň.").push("npc");
        ENABLED = b.comment("Zapnúť NPC ekonomiku.").define("enabled", true);
        b.pop();
        b.comment("Domácnosti (12 skupín: 3 triedy × 4 povahy). Sumy v zlatých za herný deň.").push("households");
        for (HouseholdClass c : HouseholdClass.values()) {
            int i = c.ordinal();
            HOUSEHOLDS[i] = b.comment("Počet domácností triedy " + c.key() + " (nový svet).").defineInRange("count_" + c.key(), d.households[i], 0, 100_000);
            WAGE[i] = b.comment("Denná mzda pracujúceho triedy " + c.key() + ".").defineInRange("wage_" + c.key(), d.wage[i], 0, 100_000L);
            SEED[i] = b.comment("Počiatočné úspory domácnosti triedy " + c.key() + " (nový svet).").defineInRange("seed_" + c.key(), d.seedSavings[i], 0, 1_000_000L);
        }
        b.pop();
        b.comment("NPC firmy").push("firms");
        HOUSEHOLDS_PER_FIRM = b.comment("Mesto unesie jednu firmu na toľko domácností.").defineInRange("households_per_firm", d.householdsPerFirm, 1, 10_000);
        SHAREHOLDER = b.comment("Akú časť výplaty zo zisku dostanú akcionári ako dividendu (100 = 1 %); zvyšok sú podiely rodín zakladateľov a ľudí firmy.").defineInRange("shareholder_bps", d.shareholderBps, 1, 10_000);
        MAX_FIRMS_PER_SECTOR = b.comment("Najviac aktívnych firiem v jednom sektore.").defineInRange("max_firms_per_sector", d.maxFirmsPerSector, 1, 50);
        b.pop();
        b.comment("Kolobeh peňazí: aby sa peniaze nehromadili v pokladnici mesta a v bankách a domácnosti nechudobneli.").push("circulation");
        CITY_RESERVE = b.comment("Rezerva, ktorú si mesto drží, v eurách.").defineInRange("city_reserve", d.cityReserve, 0L, 100_000_000L);
        CITY_SPEND = b.comment("Akú časť prebytku nad rezervu mesto týždenne minie na služby pre domácnosti (100 = 1 %).").defineInRange("city_spend_bps", d.citySpendBps, 0, 10_000);
        BANK_PAYOUT = b.comment("Akú časť kapitálu nad rezervu mestská banka týždenne vyplatí vlastníkom (100 = 1 %).").defineInRange("bank_payout_bps", d.bankPayoutBps, 0, 10_000);
        RESERVE_WEEKS = b.comment("Rezerva domácnosti v týždenných mzdách; úspory nad ňu postupne míňa.").defineInRange("household_reserve_weeks", d.reserveWeeks, 0, 520);
        HOUSING_INPUT = b.comment("Koľko suroviny z baní potrebujú stavby a sklady na jednotku služby (100 = 1 %).").defineInRange("housing_input_bps", d.housingInputBps, 0, 10_000);
        b.pop();
        b.comment("NPC banky (úrok z vkladov v bázických bodoch za 7 dní; sieť = pobočky a bankomaty).").push("banks");
        CITY_DEPOSIT_RATE = b.defineInRange("city_deposit_rate_bps", d.banks.get(0).depositRateBps(), 0, 1_000);
        CITY_NETWORK = b.defineInRange("city_network", d.banks.get(0).network(), 0, 1_000);
        MERCHANT_DEPOSIT_RATE = b.defineInRange("merchant_deposit_rate_bps", d.banks.get(1).depositRateBps(), 0, 1_000);
        MERCHANT_NETWORK = b.defineInRange("merchant_network", d.banks.get(1).network(), 0, 1_000);
        b.pop();
        SPEC = b.build();
    }

    private NpcConfig() {
    }

    public static boolean enabled() { return !SPEC.isLoaded() || ENABLED.get(); }

    /** Pravidlá z configu (bez načítaného configu predvolené). */
    public static NpcRules rules() {
        NpcRules r = NpcRules.defaults();
        if (!SPEC.isLoaded()) return tuned(r);
        for (int i = 0; i < 3; i++) {
            r.households[i] = HOUSEHOLDS[i].get();
            r.wage[i] = WAGE[i].get();
            r.seedSavings[i] = SEED[i].get();
        }
        r.householdsPerFirm = HOUSEHOLDS_PER_FIRM.get();
        r.maxFirmsPerSector = MAX_FIRMS_PER_SECTOR.get();
        r.shareholderBps = SHAREHOLDER.get();
        r.cityReserve = CITY_RESERVE.get();
        r.citySpendBps = CITY_SPEND.get();
        r.bankPayoutBps = BANK_PAYOUT.get();
        r.reserveWeeks = RESERVE_WEEKS.get();
        r.housingInputBps = HOUSING_INPUT.get();
        List<NpcRules.BankDefaults> banks = new ArrayList<>(r.banks);
        NpcRules.BankDefaults city = banks.get(0);
        NpcRules.BankDefaults merchant = banks.get(1);
        banks.set(0, new NpcRules.BankDefaults(city.id(), CITY_DEPOSIT_RATE.get(), city.loanRateBps(), CITY_NETWORK.get(), city.reputation(), city.capital()));
        banks.set(1, new NpcRules.BankDefaults(merchant.id(), MERCHANT_DEPOSIT_RATE.get(), merchant.loanRateBps(), MERCHANT_NETWORK.get(), merchant.reputation(), merchant.capital()));
        r.banks = List.copyOf(banks);
        return tuned(r);
    }

    /** Mzdy, ktoré prepísal operátor. */
    private static NpcRules tuned(NpcRules r) {
        for (int i = 0; i < 3; i++) r.wage[i] = Tuning.get("people.wage." + i, r.wage[i]);
        return r;
    }
}
