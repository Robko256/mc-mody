package sk.realms.elite.reign;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Folk;
import sk.realms.elite.astral.BroodEntity;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.core.Reign.Servant;

/** Veci, ktoré po moci zakladateľa ostanú vo svete: kvety Vábnika, koruna na hlave a kukla s človekom. Pravdu má záznam, toto sú len telá. */
final class Props {
    private static final Map<String, BroodEntity> BODIES = new HashMap<>();

    private Props() {
    }

    static void reset() { BODIES.clear(); }

    static void clear(int servant) {
        BODIES.entrySet().removeIf(e -> {
            if (!e.getKey().startsWith(servant + "/")) return false;
            e.getValue().discard();
            return true;
        });
    }

    private static @Nullable BroodEntity body(ServerLevel level, String key, int kind, double x, double y, double z, String person) {
        BroodEntity b = BODIES.get(key);
        if (b != null && !b.isRemoved() && b.level() == level) return b;
        BlockPos at = BlockPos.containing(x, y, z);
        if (!level.isPositionEntityTicking(at)) return null;
        b = EliteContent.BROOD.get().create(level, EntitySpawnReason.TRIGGERED);
        if (b == null) return null;
        b.show(kind, 0);
        b.person = person;
        b.snapTo(x, y, z, Math.floorMod(key.hashCode(), 360), 0);
        level.addFreshEntity(b);
        BODIES.put(key, b);
        return b;
    }

    static void flower(ServerLevel level, int servant, String person, String name, BlockPos at) {
        BroodEntity b = body(level, servant + "/" + person, BroodEntity.FLOWER, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, person);
        if (b == null || b.getCustomName() != null) return;
        b.servant = servant;
        b.setCustomName(Component.translatable("realms_elite.senti.flower", Folk.name(name)));
    }

    /** Kvety, ktorých ľudí už nikto nedrží, zmiznú. */
    static void tidy(Servant s) {
        BODIES.entrySet().removeIf(e -> {
            if (!e.getKey().startsWith(s.id + "/") || s.held.contains(e.getValue().person)) return false;
            e.getValue().discard();
            return true;
        });
    }

    static void crown(MinecraftServer server, Servant s, UUID who) {
        ServerPlayer p = server.getPlayerList().getPlayer(who);
        Folk.Where w = p != null ? null : Folk.where(server, who);
        var head = p != null ? p : w == null ? null : w.body();
        tidy(s);
        if (head == null || !(head.level() instanceof ServerLevel level)) return;
        BroodEntity b = body(level, s.id + "/crown", BroodEntity.CROWN, head.getX(), head.getY() + head.getBbHeight(), head.getZ(), who.toString());
        if (b != null && b.getVehicle() != head) b.startRiding(head, true, false);
    }

    static @Nullable BroodEntity cell(ServerLevel level, int id, double x, double y, double z, String person, String name) {
        BroodEntity b = body(level, "cell/" + id, BroodEntity.CELL, x, y, z, person);
        if (b != null && b.getCustomName() == null) {
            b.nest = id;
            b.setCustomName(Component.translatable("realms_elite.senti.cell", Folk.name(name)));
        }
        return b;
    }

    static void uncell(int id) {
        BroodEntity b = BODIES.remove("cell/" + id);
        if (b != null) b.discard();
    }
}
