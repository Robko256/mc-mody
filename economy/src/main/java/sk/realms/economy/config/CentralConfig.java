package sk.realms.economy.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Nastavenia budovy centrálnej banky (súbor {@code serverconfig/realms_economy-centralna-banka.toml}). */
public final class CentralConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue BUILD;
    private static final ModConfigSpec.IntValue NEAR, FAR;
    private static final ModConfigSpec.LongValue BOX;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        BUILD = b.comment("Postaví svet budovu centrálnej banky sám?").define("auto_build", true);
        NEAR = b.comment("Najmenšia vzdialenosť stredu budovy od miesta zrodu v blokoch").defineInRange("min_distance", 64, 48, 1_000);
        FAR = b.comment("Kam až sa hľadá rovné miesto").defineInRange("max_distance", 320, 64, 2_000);
        BOX = b.comment("Jednorazový poplatok za bezpečnostnú schránku v eurách").defineInRange("deposit_box_fee", 50L, 0, 30_000L);
        SPEC = b.build();
    }

    private CentralConfig() {
    }

    public static boolean autoBuild() { return BUILD.get(); }
    public static int near() { return NEAR.get(); }
    public static int far() { return Math.max(NEAR.get(), FAR.get()); }
    public static long boxFee() { return sk.realms.economy.core.PriceLevel.of(BOX.get()); }
}
