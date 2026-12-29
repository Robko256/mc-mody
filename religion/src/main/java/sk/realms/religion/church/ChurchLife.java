package sk.realms.religion.church;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.pathfinder.PathComputationType;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.api.CivilizationApi;
import sk.realms.religion.content.Cleric;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.core.Church;
import sk.realms.religion.core.ChurchData;

/**
 * Telá duchovných cez deň pri pulte kostola: biskup v každom meste, kardinál a pápež v najstaršom. Len pri hráčovi,
 * nič nenačítava.
 */
public final class ChurchLife {
    private static final Map<String, Cleric> BODIES = new HashMap<>();
    private static final int SEEN = 64;

    private ChurchLife() {
    }

    public static void reset() { BODIES.clear(); }

    public static void second(MinecraftServer server) {
        ServerLevel level = server.overworld();
        Church church = ChurchData.get(server).church;
        Set<String> now = new HashSet<>();
        List<ChurchService.Parish> all = ChurchService.parishes(server);
        for (int i = 0; i < all.size(); i++) {
            ChurchService.Parish p = all.get(i);
            BlockPos desk = p.desk();
            if (desk == null || level.isDarkOutside() || !level.isLoaded(desk) || level.players().stream().noneMatch(x -> x.blockPosition().closerThan(desk, SEEN))) continue;
            stand(level, desk, p.town(), Cleric.BISHOP, "bishop:" + p.town(), now);
            if (p.priest() == null) stand(level, desk, p.town(), Cleric.PRIEST, "priest:" + p.town(), now);
            if (i != 0) continue;
            stand(level, desk, p.town(), Cleric.CARDINAL, "cardinal", now);
            stand(level, desk, p.town(), Cleric.POPE, "pope:" + church.papacy, now);
        }
        BODIES.entrySet().removeIf(e -> {
            if (now.contains(e.getKey()) && !e.getValue().isRemoved()) return false;
            e.getValue().discard();
            return true;
        });
    }

    private static void stand(ServerLevel level, BlockPos desk, UUID town, int rank, String office, Set<String> now) {
        if (BODIES.containsKey(office) && !BODIES.get(office).isRemoved()) {
            now.add(office);
            return;
        }
        Set<BlockPos> taken = new HashSet<>();
        for (Cleric c : BODIES.values()) taken.add(c.blockPosition());
        BlockPos at = spot(level, desk, taken);
        Cleric body = at == null ? null : CultContent.CLERIC.get().create(level, EntitySpawnReason.EVENT);
        if (body == null) return;
        body.setUUID(Church.clergy(office));
        body.town = town;
        body.rank(rank);
        body.snapTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
        if (!level.addFreshEntity(body)) return;
        BODIES.put(office, body);
        now.add(office);
    }

    /** Najbližšie voľné miesto na podlahe okolo pultu. */
    private static @Nullable BlockPos spot(ServerLevel level, BlockPos desk, Set<BlockPos> taken) {
        for (int r = 1; r <= 4; r++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
            for (int dy = 0; dy >= -1; dy--) {
                BlockPos p = desk.offset(dx, dy, dz);
                if (!taken.contains(p) && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), net.minecraft.core.Direction.UP)
                        && level.getBlockState(p).isPathfindable(PathComputationType.LAND) && level.getBlockState(p.above()).isPathfindable(PathComputationType.LAND)) return p;
            }
        }
        return null;
    }
}
