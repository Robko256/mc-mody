package sk.realms.economy.config;

import java.util.LinkedHashMap;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;
import sk.realms.economy.core.BuybackRule;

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

        b.comment("Výkup vzácnych surovín centrálnou bankou (vznik nových peňazí). Ceny v zlatých.").push("buyback");
        rule(b, "diamond", new BuybackRule("minecraft:diamond", 40, 10, 32, 300));
        rule(b, "emerald", new BuybackRule("minecraft:emerald", 25, 6, 32, 300));
        rule(b, "lapis", new BuybackRule("minecraft:lapis_lazuli", 2, 1, 128, 100));
        b.pop();

        b.comment("Evidencia").push("records");
        JOURNAL_LIMIT = b.comment("Koľko posledných transakcií uchovať v histórii.").defineInRange("journal_limit", 20_000, 100, 1_000_000);
        EVENT_LIMIT = b.comment("Koľko posledných ekonomických udalostí uchovať (pre nástenku a noviny).").defineInRange("event_limit", 2_000, 100, 100_000);
        STATEMENT_LINES = b.comment("Počet riadkov výpisu v pokladni.").defineInRange("statement_lines", 5, 1, 5);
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

    public static int periodDays() { return SPEC.isLoaded() ? PERIOD_DAYS.get() : 7; }
    public static int baseRateBps() { return SPEC.isLoaded() ? BASE_RATE_BPS.get() : 300; }
    public static int journalLimit() { return SPEC.isLoaded() ? JOURNAL_LIMIT.get() : 20_000; }
    public static int eventLimit() { return SPEC.isLoaded() ? EVENT_LIMIT.get() : 2_000; }
    public static int statementLines() { return SPEC.isLoaded() ? STATEMENT_LINES.get() : 5; }
}
