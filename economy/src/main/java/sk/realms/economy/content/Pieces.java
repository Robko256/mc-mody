package sk.realms.economy.content;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/** Predmet stavebnej sady zložený z viacerých buniek (stôl, regál, prepážka, luster): má jeden obrys a rozbije sa naraz. */
public final class Pieces {
    /** Dlhší súvislý rad (stena regálov) nie je jeden predmet: berie sa z neho len zvislý kus. */
    private static final int REACH = 12, MAX = 48;

    private Pieces() {
    }

    /** Všetky bunky predmetu vrátane zadanej. Steny a okná starých stavieb (úlomky {@code biz_own}) ostávajú po jednej. */
    public static Set<BlockPos> cells(BlockGetter level, BlockPos from, BlockState s) {
        if (!(s.getBlock() instanceof VenueBlock b)) return Set.of(from);
        String id = BuiltInRegistries.BLOCK.getKey(b).getPath();
        if (id.startsWith("biz_own") || id.equals("biz_window")) return Set.of(from);
        Fittings.Kind kind = b.kind(s);
        Predicate<BlockState> same = x -> x.is(b) && x.getValue(VenueBlock.FACING) == s.getValue(VenueBlock.FACING) && b.kind(x) == kind;
        Set<BlockPos> all = flood(level, from, same, Direction.values());
        return all.size() <= MAX ? all : flood(level, from, same, new Direction[]{Direction.UP, Direction.DOWN});
    }

    private static Set<BlockPos> flood(BlockGetter level, BlockPos from, Predicate<BlockState> same, Direction[] ways) {
        Set<BlockPos> out = new HashSet<>();
        ArrayDeque<BlockPos> todo = new ArrayDeque<>(List.of(from.immutable()));
        out.add(from.immutable());
        while (!todo.isEmpty() && out.size() <= MAX) {
            BlockPos q = todo.poll();
            for (Direction d : ways) {
                BlockPos n = q.relative(d);
                if (n.distManhattan(from) > REACH || out.contains(n) || !same.test(level.getBlockState(n))) continue;
                out.add(n);
                todo.add(n);
            }
        }
        return out;
    }
}
