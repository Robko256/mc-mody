package sk.realms.economy.config;

import java.util.ArrayList;
import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;
import sk.realms.economy.npc.Education;
import sk.realms.economy.npc.NpcRules;

/**
 * Nastavenia NPC ekonomiky (súbor {@code serverconfig/realms_economy-npc.toml} vo svete). Čísla sú ilustračné;
 * počty domácností a počiatočné úspory sa prejavia len v novom svete (mesto vzniká pri prvom dni).
 */
public final class NpcConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ENABLED;
    private static final ModConfigSpec.IntValue[] HOUSEHOLDS = new ModConfigSpec.IntValue[4];
    private static final ModConfigSpec.IntValue[] WAGE_LEVEL = new ModConfigSpec.IntValue[4];
    private static final ModConfigSpec.LongValue[] SEED = new ModConfigSpec.LongValue[4];
    private static final ModConfigSpec.LongValue BASE_WAGE, REFERENCE_WAGE;
    private static final ModConfigSpec.IntValue FRICTIONAL, FIRM_CREDIT, HOUSEHOLD_LOAN, HOUSEHOLD_LOAN_STEP, HOUSEHOLD_LOAN_TARGET, NATURAL_UNEMPLOYMENT, WAGE_SENSITIVITY, WAGE_MAX_STEP, WAGE_PRICE_PASS, BENEFIT, SCHOOL, UNIVERSITY,
            EDUCATION_SPEED, CLASS_MIDDLE, CLASS_RICH;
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
        b.comment("Domácnosti (16 skupín: 4 stupne vzdelania × 4 povahy). Triedu (chudobní, stredná, bohatí) určuje majetok a príjem.").push("households");
        for (Education c : Education.values()) {
            int i = c.ordinal();
            HOUSEHOLDS[i] = b.comment("Počet domácností so vzdelaním " + c.key() + " (nový svet).").defineInRange("count_" + c.key(), d.households[i], 0, 100_000);
            WAGE_LEVEL[i] = b.comment("Mzda za prácu stupňa " + c.key() + " ako násobok základnej mzdy (10 000 = 100 %).").defineInRange("wage_level_bps_" + c.key(), d.wageLevelBps[i], 1, 1_000_000);
            SEED[i] = b.comment("Počiatočné úspory domácnosti so vzdelaním " + c.key() + " (nový svet).").defineInRange("seed_" + c.key(), d.seedSavings[i], 0, 10_000_000L);
        }
        CLASS_MIDDLE = b.comment("Stredná trieda: týždenný príjem plus osmina úspor aspoň toľko týždenných základných miezd (10 000 = 1).").defineInRange("class_middle_bps", d.classMiddleBps, 1, 10_000_000);
        CLASS_RICH = b.comment("Bohatí: to isté, vyššia hranica.").defineInRange("class_rich_bps", d.classRichBps, 1, 10_000_000);
        b.pop();
        b.comment("Trh práce mesta: mzda = základná mzda × stupeň × odvetvie; základná mzda sa hýbe raz za 7 dní.").push("labor");
        BASE_WAGE = b.comment("Základná denná mzda nového mesta v eurách (človek bez vzdelania).").defineInRange("base_wage", d.baseWage, 1L, 1_000_000L);
        REFERENCE_WAGE = b.comment("Základná mzda, ku ktorej sú napísané pevné sumy v nastaveniach (zápis firmy, licencie, imania, nájmy). Pri inej mzde mesta sa sumy prepočítajú v rovnakom pomere.").defineInRange("reference_wage", d.referenceWage, 1L, 1_000_000L);
        NATURAL_UNEMPLOYMENT = b.comment("Nezamestnanosť, pri ktorej sa mzda nehýbe (100 = 1 %).").defineInRange("natural_unemployment_bps", d.naturalUnemploymentBps, 0, 10_000);
        FRICTIONAL = b.comment("Podiel ľudí, ktorí sú vždy medzi dvoma miestami; firmy mesta ich neobsadia, hráč ich najať môže (100 = 1 %).").defineInRange("frictional_bps", d.frictionalBps, 0, 5_000);
        HOUSEHOLD_LOAN = b.comment("Akú časť počiatočných úspor domácností tvoria peniaze z úverov bánk (100 = 1 %). Z úrokov žijú banky.").defineInRange("household_loan_bps", d.householdLoanBps, 0, 10_000);
        FIRM_CREDIT = b.comment("Prevádzkový úver zdravej firmy NPC v dňoch miezd (0 = len núdzové úvery).").defineInRange("firm_credit_days", d.firmCreditDays, 0, 30);
        HOUSEHOLD_LOAN_STEP = b.comment("Ako rýchlo sa úver domácností týždenne dorovnáva k cieľu a sťahuje za bankou (100 = 1 %).").defineInRange("household_loan_step_bps", d.householdLoanStepBps, 0, 10_000);
        HOUSEHOLD_LOAN_TARGET = b.comment("Kam až úvery domácností narastú oproti počiatočným (10 000 = ostanú rovnaké, 16 000 = o 60 % viac).").defineInRange("household_loan_target_bps", d.householdLoanTargetBps, 10_000, 50_000);
        WAGE_SENSITIVITY = b.comment("Zmena mzdy za 7 dní za každý percentuálny bod rozdielu nezamestnanosti (100 = 1 %).").defineInRange("wage_sensitivity_bps", d.wageSensitivityBps, 0, 1_000);
        WAGE_MAX_STEP = b.comment("Najväčšia zmena mzdy za 7 dní z trhu práce (100 = 1 %).").defineInRange("wage_max_step_bps", d.wageMaxStepBps, 0, 2_000);
        WAGE_PRICE_PASS = b.comment("Akú časť zmeny cien mzdy dobehnú o týždeň neskôr (100 = 1 %).").defineInRange("wage_price_pass_bps", d.wagePricePassBps, 0, 10_000);
        BENEFIT = b.comment("Podpora mesta pre človeka bez práce ako podiel základnej mzdy (100 = 1 %).").defineInRange("benefit_bps", d.benefitBps, 0, 10_000);
        SCHOOL = b.comment("Škola nového mesta (0–100): koľko ľudí sa vyučí a stane majstrami.").defineInRange("school", d.school, 0, 100);
        UNIVERSITY = b.comment("Univerzita nového mesta (0–100): koľko odborníkov a ako veľmi ľudia investujú.").defineInRange("university", d.university, 0, 100);
        EDUCATION_SPEED = b.comment("Ako rýchlo sa vzdelanie blíži k tomu, čo škola dovolí (100 = 1 % rozdielu za 7 dní).").defineInRange("education_speed_bps", d.educationSpeedBps, 0, 10_000);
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
        for (int i = 0; i < 4; i++) {
            r.households[i] = HOUSEHOLDS[i].get();
            r.wageLevelBps[i] = WAGE_LEVEL[i].get();
            r.seedSavings[i] = SEED[i].get();
        }
        r.baseWage = BASE_WAGE.get();
        r.referenceWage = REFERENCE_WAGE.get();
        r.naturalUnemploymentBps = NATURAL_UNEMPLOYMENT.get();
        r.frictionalBps = FRICTIONAL.get();
        r.householdLoanBps = HOUSEHOLD_LOAN.get();
        r.householdLoanStepBps = HOUSEHOLD_LOAN_STEP.get();
        r.firmCreditDays = FIRM_CREDIT.get();
        r.householdLoanTargetBps = HOUSEHOLD_LOAN_TARGET.get();
        r.wageSensitivityBps = WAGE_SENSITIVITY.get();
        r.wageMaxStepBps = WAGE_MAX_STEP.get();
        r.wagePricePassBps = WAGE_PRICE_PASS.get();
        r.benefitBps = BENEFIT.get();
        r.school = SCHOOL.get();
        r.university = UNIVERSITY.get();
        r.educationSpeedBps = EDUCATION_SPEED.get();
        r.classMiddleBps = CLASS_MIDDLE.get();
        r.classRichBps = CLASS_RICH.get();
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

    private static NpcRules tuned(NpcRules r) {
        return r;
    }
}
