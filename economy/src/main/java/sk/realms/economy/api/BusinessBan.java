package sk.realms.economy.api;

import java.util.UUID;
import java.util.function.BiPredicate;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;

/** Zákaz podnikania od súdu štátu (dodá ho Governance). Hráč so zákazom nezaloží novú firmu; jeho firmy bežia ďalej. */
public final class BusinessBan {
    private static @Nullable BiPredicate<MinecraftServer, UUID> source;

    private BusinessBan() {
    }

    public static void setSource(@Nullable BiPredicate<MinecraftServer, UUID> banned) { source = banned; }

    public static boolean banned(MinecraftServer server, UUID player) { return source != null && source.test(server, player); }
}
