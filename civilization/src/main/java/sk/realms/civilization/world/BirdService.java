package sk.realms.civilization.world;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.world.BirdEntity.Kind;

/** Holuby na námestí a husi pri statku: cez deň, keď je hráč blízko, v noci a v daždi odletia. Nič sa neukladá. */
public final class BirdService {
    private static final int RANGE = 48, SPREAD = 9, GEESE = 3, MORNING = 500, DUSK = 12_000;

    private BirdService() {
    }

    /** Raz za sekundu pri každej osade; najviac jeden nový vták, aby kŕdeľ prilietal postupne. */
    static void second(ServerLevel level, Settlement s, List<Site> sites) {
        int people = s.citizens().size();
        if (s.hall() != null) flock(level, Kind.PIGEON, s.hall(), people < 4 ? 0 : Math.min(7, 2 + people / 4), day(level));
        for (Site site : sites) if (site.done() && site.plan().endsWith("farm")) flock(level, Kind.GOOSE, site.origin(), GEESE, day(level));
    }

    private static boolean day(ServerLevel level) {
        int clock = WorkService.clock(level);
        return clock >= MORNING && clock < DUSK && !level.isRaining();
    }

    public static List<BirdEntity> around(ServerLevel level, Kind kind, BlockPos home) {
        return level.getEntitiesOfClass(BirdEntity.class, new AABB(home).inflate(24), b -> b.kind() == kind && b.home.equals(home));
    }

    /** Doplní alebo rozoženie kŕdeľ pri jednom mieste. */
    public static void flock(ServerLevel level, Kind kind, BlockPos home, int wanted, boolean day) {
        if (!level.isLoaded(home) || !live(level, home)) return;
        boolean seen = level.getNearestPlayer(home.getX(), home.getY(), home.getZ(), RANGE, false) != null;
        List<BirdEntity> now = around(level, kind, home);
        if (!seen) {
            now.forEach(BirdEntity::discard);
            return;
        }
        if (!day) {
            now.forEach(b -> b.leave(b.position()));
            return;
        }
        if (now.size() >= wanted || level.getRandom().nextInt(3) != 0) return;
        BlockPos at = ground(level, home, level.getRandom());
        if (at == null || !live(level, at) || level.getNearestPlayer(at.getX(), at.getY(), at.getZ(), 5, false) != null) return;
        BirdEntity b = CivContent.BIRD.get().create(level, EntitySpawnReason.EVENT);
        if (b == null) return;
        b.settle(kind, level.getRandom().nextInt(kind.skins.length), home, at);
        level.addFreshEntity(b);
    }

    /** Kým sa okolie ešte načítava, vtáky v ňom nevidno a kŕdeľ by sa doplnil dvakrát. */
    public static boolean live(ServerLevel level, BlockPos at) {
        return level.isPositionEntityTicking(at);
    }

    /** Voľné miesto pod holým nebom približne v rovine domova (nie strecha). */
    static @Nullable BlockPos ground(ServerLevel level, BlockPos home, RandomSource random) {
        for (int i = 0; i < 6; i++) {
            BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, home.offset(random.nextInt(2 * SPREAD + 1) - SPREAD, 0, random.nextInt(2 * SPREAD + 1) - SPREAD));
            if (level.isLoaded(at) && Math.abs(at.getY() - home.getY()) <= 1 && level.getFluidState(at.below()).isEmpty() && level.getBlockState(at.below()).isFaceSturdy(level, at.below(), net.minecraft.core.Direction.UP)) return at;
        }
        return null;
    }
}
