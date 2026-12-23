package sk.realms.governance.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Nastavenia servera. Čísla sú návrh na testovanie, nie schválený balans (docs/governance/04). */
public final class GovernanceConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.IntValue RADIUS, FOUNDING, PER_HOUSEHOLD;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Štát").push("state");
        RADIUS = b.comment("Polomer územia okolo štátneho stola v blokoch (128 = štvorec 257 × 257). Platí pre nové štáty.").defineInRange("territory_radius", 128, 16, 2048);
        FOUNDING = b.comment("Zakladný vklad v €. Prejde z účtu zakladateľa do pokladnice štátu, nestratí sa.").defineInRange("founding_deposit", 1_000, 0, 10_000_000);
        PER_HOUSEHOLD = b.comment("Koľko obyvateľov sa ráta na jednu domácnosť mesta z Economy, kým obyvateľov nedodá Civilization.").defineInRange("people_per_household", 3, 1, 10);
        b.pop();
        SPEC = b.build();
    }

    private GovernanceConfig() {
    }

    private static int get(ModConfigSpec.IntValue v) { return SPEC.isLoaded() ? v.get() : v.getDefault(); }

    public static int radius() { return get(RADIUS); }
    public static int foundingDeposit() { return get(FOUNDING); }
    public static int peoplePerHousehold() { return get(PER_HOUSEHOLD); }
}
