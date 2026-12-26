package sk.realms.economy.world;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/**
 * Stavebník z iného modu (štát), ktorý nie je firma. Na pláne a v zázname stavby je zapísaný ako {@code druh:id}, napríklad {@code state:<uuid>};
 * druh je zároveň typ stavieb, ktoré smie stavať ({@link VenuePlan#of}). Platí zo svojho účtu v tej istej účtovnej knihe.
 */
public interface VenueSponsor {
    Map<String, VenueSponsor> ALL = new HashMap<>();

    /** Smie hráč za stavebníka objednať a spravovať budovu? */
    boolean may(ServerPlayer p, String id);

    /** Účet, z ktorého sa stavba zaplatí; {@code null} = stavebník už neexistuje. */
    @Nullable String account(MinecraftServer server, String id);

    /** Prečo stavebník nesmie stavať práve tu; {@code null} = môže. */
    default @Nullable Component problem(ServerLevel level, String id, BoundingBox lot) { return null; }

    /** Stavba práve stojí. */
    default void built(ServerLevel level, String id, VenueData.Site site) {
    }

    /** Stavebník zapísaný ako {@code druh:id}; pri firme {@code null}. */
    static @Nullable VenueSponsor of(String builder) {
        int i = builder.indexOf(':');
        return i < 0 ? null : ALL.get(builder.substring(0, i));
    }

    static String id(String builder) { return builder.substring(builder.indexOf(':') + 1); }

    static String kind(String builder) { return builder.substring(0, builder.indexOf(':')); }
}
