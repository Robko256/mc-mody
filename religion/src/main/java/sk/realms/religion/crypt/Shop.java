package sk.realms.religion.crypt;

import java.util.Iterator;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.Cult.Refusal;
import sk.realms.religion.core.Cult.Site;
import sk.realms.religion.core.CultData;

/** Krycí obchod kultu v meste: kde smie stáť, jeho stavba a kto v ňom slúži. */
public final class Shop {
    /** Tak ďaleko od krypty, aby jedno miesto neprezradilo druhé. */
    public static final int FAR = 40;
    private static final int PER_TICK = 6;
    private static @Nullable Iterator<Map.Entry<BlockPos, BlockState>> work;

    private Shop() {
    }

    public static void reset() { work = null; }

    public static Refusal found(ServerLevel level, BlockPos ground, Direction look) {
        CultData d = CultData.get(level.getServer());
        Cult c = d.cult();
        if (c.level < 3 || c.city != null || c.site == null) return Refusal.ALREADY;
        String world = level.dimension().identifier().toString();
        if (world.equals(c.site.world) && ground.closerThan(new BlockPos(c.site.x, ground.getY(), c.site.z), FAR)) return Refusal.NEAR;
        int turn = Crypt.turn(look);
        if (ground.getY() - 3 <= level.getMinY() || ground.getY() + 12 >= level.getMaxY() || !Crypt.surface(level, ground, turn, ShopPlan.HALF + 1, ShopPlan.BACK + 1, 10)) return Refusal.PLACE;
        Site s = new Site();
        s.world = world;
        s.x = ground.getX();
        s.y = ground.getY();
        s.z = ground.getZ();
        s.turn = turn;
        c.city = s;
        d.setDirty();
        return Refusal.NONE;
    }

    /** Svet obchodu, ak je jeho miesto načítané. */
    public static @Nullable ServerLevel level(MinecraftServer server, @Nullable Site s) {
        ServerLevel level = s == null ? null : Crypt.level(server, s);
        return level == null || !level.isLoaded(Crypt.pos(s, BlockPos.ZERO)) || !level.isLoaded(Crypt.pos(s, new BlockPos(ShopPlan.HALF + 1, 0, ShopPlan.BACK + 1))) || !level.isLoaded(Crypt.pos(s, new BlockPos(-ShopPlan.HALF - 1, 0, ShopPlan.BACK + 1))) ? null : level;
    }

    public static void tick(MinecraftServer server) {
        Site s = CultData.get(server).cult().city;
        if (s == null || s.built > 0) return;
        ServerLevel level = level(server, s);
        if (level == null) return;
        if (work == null) work = ShopPlan.of().entrySet().iterator();
        for (int i = 0; i < PER_TICK && work.hasNext(); ) if (Crypt.put(level, s, work.next())) i++;
        if (!work.hasNext()) done(server, level, s);
    }

    /** Postaví celý obchod naraz (testy a snímky). */
    public static void finish(MinecraftServer server) {
        Site s = CultData.get(server).cult().city;
        ServerLevel level = level(server, s);
        if (level == null || s.built > 0) return;
        for (var e : ShopPlan.of().entrySet()) Crypt.put(level, s, e);
        done(server, level, s);
    }

    private static void done(MinecraftServer server, ServerLevel level, Site s) {
        reset();
        s.built = 1;
        Cult c = CultData.get(server).cult();
        c.report(c.day, "shop");
        CultData.get(server).setDirty();
        level.playSound(null, Crypt.pos(s, new BlockPos(0, 1, 0)), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2, .8F);
    }

    /** Biskup, posledný fanatik ako strážca a posledný veriaci ako predavač nie sú v krypte, ale v meste. */
    public static boolean serves(Cult c, Cult.Member m) { return stand(c, m) != null; }

    public static CryptPlan.@Nullable Stand stand(Cult c, Cult.Member m) {
        if (c.city == null || c.city.built < 1) return null;
        return switch (m.rank) {
            case BISHOP -> ShopPlan.BISHOP;
            case FANATIC -> last(c, m) && c.count(m.rank) > 2 ? ShopPlan.GUARD : null;
            case BELIEVER -> last(c, m) && c.count(m.rank) > 1 ? ShopPlan.SELLER : null;
            default -> null;
        };
    }

    private static boolean last(Cult c, Cult.Member m) { return c.members.reversed().stream().filter(x -> x.rank == m.rank).findFirst().orElse(null) == m; }

    public static boolean back(Site s, ServerLevel level, Vec3 at) {
        if (s.built < 1 || !level.dimension().identifier().toString().equals(s.world)) return false;
        Vec3 v = Crypt.local(s, at);
        return ShopPlan.back(v.x, v.y, v.z);
    }
}
