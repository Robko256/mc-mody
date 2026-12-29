package sk.realms.elite.supreme;

import java.util.UUID;
import net.minecraft.server.MinecraftServer;

/** Čistý majetok zakladateľa. Jediné miesto, kde sa naň Elite pýta; počíta ho Economy. */
public final class Worth {
    private Worth() {
    }

    public static long of(MinecraftServer server, UUID who) { return sk.realms.economy.api.WealthApi.worth(server, who); }
}
