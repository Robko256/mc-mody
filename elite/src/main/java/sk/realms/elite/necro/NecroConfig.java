package sk.realms.elite.necro;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Stropy armád Elity (súbor {@code serverconfig/realms_elite-nekromant.toml}). Čísla potvrdí skúška na cieľovom stroji. */
public final class NecroConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.IntValue PERSONAL, SERVER, BUSY;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        PERSONAL = b.comment("Koľko bodov vojakov smie mať Nekromant naraz vo svete").defineInRange("personal_points", 24, 0, 60);
        SERVER = b.comment("Spoločný strop bodov pre armády všetkých členov Elity").defineInRange("server_points", 60, 0, 200);
        BUSY = b.comment("Od koľkých milisekúnd na tik sa nový vojak neprivolá, lebo server nestíha").defineInRange("busy_ms", 45, 10, 200);
        SPEC = b.build();
    }

    private NecroConfig() {
    }

    public static int personal() { return PERSONAL.get(); }
    public static int server() { return SERVER.get(); }
    public static int busy() { return BUSY.get(); }
}
