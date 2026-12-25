package sk.realms.religion.world;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.api.CityApi;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.content.Townsman;
import sk.realms.religion.core.Cult;
import sk.realms.religion.crypt.Crypt;
import sk.realms.religion.crypt.Shop;

/**
 * Deň kultu v meste: veriaci a fanatici chodia medzi budovami ako ostatní obyvatelia, večer sa vrátia do krypty.
 * Keď je boh v krypte, sú pri ňom a v meste nie sú. Len pri hráčovi, nič nenačítava.
 */
public final class TownLife {
    /** Ako blízko musí byť hráč k miestu v meste, koľko ľudí tam naraz chodí a ako ďaleko od neho zájdu. */
    private static final int SEEN = 48, MOST = 8, ROAM = 12, LOST = 30;
    /** Bližšie pri krypte mesto nie je, aby ju nikto neprezradil. */
    private static final int HIDE = 30;
    private static final Map<Integer, TownLife> LIVES = new HashMap<>();
    private final Map<String, Townsman> bodies = new HashMap<>();
    private @Nullable BlockPos town;

    /** Vlastnú inštanciu si berú len testy, aby im do nej nezasahoval beh servera. */
    public TownLife() {
    }

    static void reset() { LIVES.clear(); }

    private void clear() {
        bodies.values().forEach(Townsman::discard);
        bodies.clear();
    }

    /** Raz za sekundu. */
    public static void tick(MinecraftServer server, Cult c) {
        ServerLevel level = server.overworld();
        List<BlockPos> places = new java.util.ArrayList<>(CityApi.places(server));
        if (c.city != null && c.city.built > 0 && c.city.world.equals(level.dimension().identifier().toString())) places.add(Crypt.pos(c.city, BlockPos.ZERO));
        LIVES.computeIfAbsent(c.seat, x -> new TownLife()).second(server, c, places, level.isDarkOutside());
    }

    public void second(MinecraftServer server, Cult c, List<BlockPos> places, boolean night) {
        ServerLevel level = server.overworld();
        ServerPlayer god = CultService.god(server, c);
        boolean summoned = god != null && c.site != null && Crypt.inside(c.site, (ServerLevel) god.level(), god.position());
        BlockPos at = night || summoned || c.site == null ? null : nearest(level, c, places);
        if (at == null || !at.equals(town)) clear();
        town = at;
        if (at == null) return;
        Set<String> now = new HashSet<>();
        for (Cult.Member m : c.members) {
            if (now.size() >= MOST) break;
            if (m.rank != Cult.Rank.BELIEVER && m.rank != Cult.Rank.FANATIC || m.silent || c.busy(m.id) || Shop.serves(c, m)) continue;
            Townsman b = bodies.get(m.id);
            if (b != null && (b.isRemoved() || !b.blockPosition().closerThan(at, LOST))) {
                b.discard();
                bodies.remove(m.id);
                b = null;
            }
            if (b == null && (b = arrive(level, at, m)) == null) continue;
            now.add(m.id);
            if (b.getNavigation().isDone() && level.getRandom().nextInt(5) == 0) {
                BlockPos to = spot(level, at);
                if (to != null) b.getNavigation().moveTo(to.getX() + .5, to.getY(), to.getZ() + .5, .5);
            }
        }
        bodies.entrySet().removeIf(e -> {
            if (now.contains(e.getKey())) return false;
            e.getValue().discard();
            return true;
        });
    }

    /** Miesto v meste pri niektorom hráčovi, mimo okolia krypty. */
    private @Nullable BlockPos nearest(ServerLevel level, Cult c, List<BlockPos> places) {
        BlockPos best = null;
        double near = SEEN * SEEN;
        for (ServerPlayer p : level.players()) for (BlockPos at : places) {
            double dx = at.getX() - c.site.x, dz = at.getZ() - c.site.z;
            if (c.site.world.equals(level.dimension().identifier().toString()) && dx * dx + dz * dz < HIDE * HIDE) continue;
            double d = p.blockPosition().distSqr(at);
            // Kde už ľudia sú, tam ostanú, kým je hráč nablízku.
            if (at.equals(town) && d < SEEN * SEEN) return at;
            if (d < near) {
                near = d;
                best = at;
            }
        }
        return best;
    }

    private @Nullable Townsman arrive(ServerLevel level, BlockPos at, Cult.Member m) {
        BlockPos to = spot(level, at);
        Townsman b = to == null ? null : CultContent.TOWNSMAN.get().create(level, EntitySpawnReason.EVENT);
        if (b == null) return null;
        // Tvár je daná menom: ten istý človek vyzerá vždy rovnako.
        b.setUUID(UUID.nameUUIDFromBytes(("realms_religion:town" + m.id).getBytes(StandardCharsets.UTF_8)));
        b.person = m.uuid();
        b.snapTo(to.getX() + .5, to.getY(), to.getZ() + .5, level.getRandom().nextInt(360), 0);
        if (!level.addFreshEntity(b)) return null;
        bodies.put(m.id, b);
        return b;
    }

    /** Voľné miesto na zemi v okolí; nie voda, nie strecha vysoko nad mestom. */
    private static @Nullable BlockPos spot(ServerLevel level, BlockPos at) {
        for (int i = 0; i < 16; i++) {
            int x = at.getX() + level.getRandom().nextInt(2 * ROAM + 1) - ROAM, z = at.getZ() + level.getRandom().nextInt(2 * ROAM + 1) - ROAM;
            if (!level.isLoaded(new BlockPos(x, at.getY(), z))) continue;
            BlockPos p = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (Math.abs(p.getY() - at.getY()) <= 4 && level.getBlockState(p.below()).getFluidState().isEmpty() && level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir()) return p;
        }
        return null;
    }
}
