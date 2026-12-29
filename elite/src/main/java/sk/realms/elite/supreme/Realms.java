package sk.realms.elite.supreme;

import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.core.Deed;
import sk.realms.elite.core.Supreme;

/** Údaje štátov pre {@link Omens}; napĺňa ich compat/StateOmens, len keď je v hre Governance. */
public interface Realms {
    static void set(@Nullable Realms r) { Holder.live = r; }

    static @Nullable Realms get() { return Holder.live; }

    final class Holder {
        private static @Nullable Realms live;

        private Holder() {
        }
    }

    List<Supreme.Target> targets(MinecraftServer server, UUID founder, Deed d);

    long value(MinecraftServer server, UUID founder, Deed d, String target);

    /** Otvorené vojny celého sveta. */
    long wars(MinecraftServer server);
}
