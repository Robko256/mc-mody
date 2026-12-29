package sk.realms.elite.supreme;

import net.neoforged.neoforge.common.ModConfigSpec;
import sk.realms.elite.core.Supreme;

/** Rytmus Supreme na jednom mieste (súbor {@code serverconfig/realms_elite-supreme.toml}). */
public final class SupremeConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.LongValue WEALTH;
    private static final ModConfigSpec.IntValue STEADY, HALF, HOLD;
    private static final ModConfigSpec.BooleanValue PROLOGUE;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        PROLOGUE = b.comment("Nový svet sa začne scénou, v ktorej sa prvý hráč stane Argosom").define("prologue", true);
        WEALTH = b.comment("Od akého čistého majetku v € si Supreme zakladateľa začne všímať").defineInRange("wealth", 10_000_000L, 0L, Long.MAX_VALUE / 4);
        STEADY = b.comment("Koľko dní po sebe musí majetok na tej hranici vydržať").defineInRange("steady_days", 7, 1, 56);
        HALF = b.comment("Herný polrok v dňoch: v tomto odstupe Supreme niečo chce").defineInRange("half_year_days", 28, 7, 365);
        HOLD = b.comment("Koľko dní musí výsledok cieľa vydržať").defineInRange("hold_days", 7, 1, 28);
        SPEC = b.build();
    }

    private SupremeConfig() {
    }

    public static Supreme.Rules rules() { return SPEC.isLoaded() ? new Supreme.Rules(WEALTH.get(), STEADY.get(), HALF.get(), HOLD.get()) : Supreme.Rules.DEFAULT; }

    public static boolean prologue() { return SPEC.isLoaded() && PROLOGUE.get(); }
}
