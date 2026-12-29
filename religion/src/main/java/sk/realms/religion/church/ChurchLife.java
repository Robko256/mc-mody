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
import sk.realms.economy.world.EconomyService;
import sk.realms.religion.content.Cleric;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.core.Church;
import sk.realms.religion.core.ChurchData;

/**
 * Telá duchovných cez deň pri pulte kostola: biskup a seminarista v každom meste, pápež a kardináli v najväčšom. Len pri hráčovi,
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
        ChurchService.Parish seat = all.stream().max(java.util.Comparator.comparingInt(ChurchService.Parish::people)).orElse(null);
        long day = EconomyService.day(server);
        for (ChurchService.Parish p : all) {
            BlockPos desk = p.desk();
            if (desk == null || level.isDarkOutside() || !level.isLoaded(desk) || level.players().stream().noneMatch(x -> x.blockPosition().closerThan(desk, SEEN))) continue;
            String town = p.town().toString();
            stand(level, desk, p.town(), Cleric.BISHOP, church.find(Church.Rank.BISHOP, town), day, now);
            if (p.priest() == null) stand(level, desk, p.town(), Cleric.PRIEST, Church.body("priest:" + town), 41, now);
            stand(level, desk, p.town(), Cleric.SEMINARIAN, church.find(Church.Rank.SEMINARIAN, town), day, now);
            var state = ChurchService.state(server, p);
            // Arcibiskup sídli v prvom meste svojho štátu, pápež a kardináli v najväčšom meste.
            if (state != null && all.stream().filter(x -> { var s = ChurchService.state(server, x); return s != null && s.id().equals(state.id()); }).findFirst().orElse(null) == p)
                stand(level, desk, p.town(), Cleric.ARCHBISHOP, church.find(Church.Rank.ARCHBISHOP, state.id().toString()), day, now);
            if (p != seat) continue;
            stand(level, desk, p.town(), Cleric.POPE, church.pope(), day, now);
            // Počas konkláve sa v pápežovom kostole zídu všetci kardináli, inak je tam jeden.
            var cardinals = church.of(Church.Rank.CARDINAL);
            for (int i = 0; i < (church.conclave == null ? Math.min(1, cardinals.size()) : cardinals.size()); i++) stand(level, desk, p.town(), Cleric.CARDINAL, cardinals.get(i), day, now);
        }
        BODIES.entrySet().removeIf(e -> {
            if (now.contains(e.getKey()) && !e.getValue().isRemoved()) return false;
            e.getValue().discard();
            return true;
        });
    }

    private static void stand(ServerLevel level, BlockPos desk, UUID town, int rank, Church.@Nullable Clergy c, long day, Set<String> now) {
        if (c == null) return;
        // Seminarista je obyvateľ mesta; jeho telo v kostole má vlastné ID, aby sa nebilo s ním.
        stand(level, desk, town, rank, Church.body(c.id), c.age(day), now);
    }

    private static void stand(ServerLevel level, BlockPos desk, UUID town, int rank, UUID id, int age, Set<String> now) {
        String key = rank + ":" + id;
        if (BODIES.containsKey(key) && !BODIES.get(key).isRemoved()) {
            now.add(key);
            return;
        }
        Set<BlockPos> taken = new HashSet<>();
        for (Cleric c : BODIES.values()) taken.add(c.blockPosition());
        BlockPos at = spot(level, desk, taken);
        Cleric body = at == null ? null : CultContent.CLERIC.get().create(level, EntitySpawnReason.EVENT);
        if (body == null) return;
        body.setUUID(id);
        body.town = town;
        body.rank(rank);
        body.years(age);
        body.snapTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
        if (!level.addFreshEntity(body)) return;
        BODIES.put(key, body);
        now.add(key);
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
