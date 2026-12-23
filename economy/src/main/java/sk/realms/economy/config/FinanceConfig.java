package sk.realms.economy.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import sk.realms.economy.finance.FinanceRules;

/** Nastavenia poisťovne, holdingu, registra a obchodu (súbor {@code serverconfig/realms_economy-financie.toml}). Neskôr ich určí vláda. */
public final class FinanceConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.LongValue LOOKUP;
    private static final ModConfigSpec.IntValue CLEAN;
    private static final ModConfigSpec.IntValue FORGET;
    private static final ModConfigSpec.IntValue COLLATERAL;
    private static final ModConfigSpec.LongValue REMINDER;
    private static final ModConfigSpec.LongValue UNSECURED_A;
    private static final ModConfigSpec.LongValue UNSECURED_B;
    private static final ModConfigSpec.LongValue UNSECURED_C;
    private static final ModConfigSpec.IntValue AUDIT;
    private static final ModConfigSpec.IntValue FINE;
    private static final ModConfigSpec.IntValue FREIGHT;
    private static final ModConfigSpec.IntValue LOSS;
    private static final ModConfigSpec.IntValue CARGO;

    static {
        FinanceRules d = FinanceRules.DEFAULTS;
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Úverový register a úvery").push("credit");
        LOOKUP = b.comment("Poplatok mestu za nahliadnutie do cudzieho záznamu.").defineInRange("lookup_fee", d.lookupFee(), 0L, 1_000_000L);
        CLEAN = b.comment("Dní bez meškania na lepšiu známku.").defineInRange("clean_days", d.cleanDays(), 1, 365);
        FORGET = b.comment("Koľko dní po splatení posledného úveru záznam zmizne.").defineInRange("forget_days", d.forgetDays(), 1, 1_000);
        COLLATERAL = b.comment("Koľko % z výkupnej ceny tovaru banka požičia.").defineInRange("collateral_pct", d.collateralPct(), 0, 100);
        REMINDER = b.comment("Poplatok za tretiu upomienku (banka hráča si ho nastaví sama).").defineInRange("reminder_fee", d.reminderFee(), 0L, 100_000L);
        UNSECURED_A = b.comment("Najvyšší úver bez zástavy pre známku A. Platí spolu pre hráča a všetky jeho firmy.").defineInRange("unsecured_a", d.unsecuredA(), 0L, 10_000_000L);
        UNSECURED_B = b.comment("To isté pre známku B.").defineInRange("unsecured_b", d.unsecuredB(), 0L, 10_000_000L);
        UNSECURED_C = b.comment("To isté pre známku C (nový klient).").defineInRange("unsecured_c", d.unsecuredC(), 0L, 10_000_000L);
        b.pop();
        b.comment("Presuny peňazí v holdingu").push("holding");
        AUDIT = b.comment("Týždenná šanca kontroly = podozrenie krát toto číslo v %.").defineInRange("audit_factor_pct", d.auditFactorPct(), 0, 100);
        FINE = b.comment("Pokuta v % zo sumy, ktorú treba vrátiť.").defineInRange("fine_pct", d.finePct(), 0, 1_000);
        b.pop();
        b.comment("Obchod medzi mestami (bázické body, 100 = 1 %)").push("trade");
        FREIGHT = b.comment("Doprava z ceny nákladu.").defineInRange("freight_bps", d.freightBps(), 0, 5_000);
        LOSS = b.comment("Riziko straty zásielky.").defineInRange("loss_bps", d.lossBps(), 0, 10_000);
        CARGO = b.comment("Poistenie nákladu.").defineInRange("cargo_insurance_bps", d.cargoInsuranceBps(), 0, 5_000);
        b.pop();
        SPEC = b.build();
    }

    private FinanceConfig() {
    }

    public static FinanceRules rules() { return rulesRaw().scaled(sk.realms.economy.core.PriceLevel.bps()); }

    private static FinanceRules rulesRaw() {
        if (!SPEC.isLoaded()) return FinanceRules.DEFAULTS;
        return new FinanceRules(LOOKUP.get(), CLEAN.get(), FORGET.get(), COLLATERAL.get(), REMINDER.get(), AUDIT.get(), FINE.get(), FREIGHT.get(), LOSS.get(), CARGO.get(),
                UNSECURED_A.get(), UNSECURED_B.get(), UNSECURED_C.get());
    }
}
