package sk.realms.economy.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Nastavenia centrálnej banky (súbor {@code serverconfig/realms_economy-centralna-banka.toml}). */
public final class CentralConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.LongValue BOX;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        BOX = b.comment("Jednorazový poplatok za bezpečnostnú schránku v eurách").defineInRange("deposit_box_fee", 50L, 0, 30_000L);
        SPEC = b.build();
    }

    private CentralConfig() {
    }

    public static long boxFee() { return sk.realms.economy.core.PriceLevel.of(BOX.get()); }
}
