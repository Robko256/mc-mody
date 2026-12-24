package sk.realms.economy.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Kade sa dá budovou prejsť: z miesta pred vchodom sa po skutočných tvaroch blokov rozleje cesta ku všetkým pultom.
 * Ráta sa raz za čas pre celú budovu, návštevníci potom len idú po hotovej ceste.
 */
public final class VenueWalk {
    /** Miesto, kde sa klient zastaví, a kam sa pri tom díva. */
    public record Spot(BlockPos cell, Vec3 look, boolean clerk) {
    }

    private static final int MAX_CELLS = 9_000, UP = 14;

    private final ServerLevel level;
    private final BoundingBox area;
    private final Map<BlockPos, BlockPos> from = new HashMap<>();
    private final Map<BlockPos, Double> height = new HashMap<>();
    public final List<Spot> spots = new ArrayList<>();

    public VenueWalk(ServerLevel level, VenueData.Site s) {
        this.level = level;
        VenuePlan plan = VenuePlan.get(s.venue);
        BoundingBox lot = s.lot();
        area = new BoundingBox(lot.minX() - 4, s.origin.getY() - 2, lot.minZ() - 4, lot.maxX() + 4, Math.min(lot.maxY(), s.origin.getY() + UP), lot.maxZ() + 4);
        BlockPos start = start(s);
        if (start == null) return;
        ArrayDeque<BlockPos> todo = new ArrayDeque<>(List.of(start));
        from.put(start, start);
        while (!todo.isEmpty() && from.size() < MAX_CELLS) {
            BlockPos c = todo.poll();
            double y = c.getY() + height.get(c);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (int dy = 1; dy >= -1; dy--) {
                    BlockPos n = c.relative(d).above(dy);
                    if (from.containsKey(n) || !area.isInside(n)) continue;
                    double h = stand(n);
                    if (Double.isNaN(h)) continue;
                    double rise = n.getY() + h - y;
                    if (Math.abs(rise) > 1.01 || Math.abs(rise) > .63 && !stepped(rise > 0 ? n : c)) continue;
                    from.put(n, c);
                    todo.add(n);
                    break;
                }
            }
        }
        for (VenuePlan.Clerk c : plan.clerks) {
            double yaw = Math.toRadians(c.yaw() + s.facing.toYRot());
            Vec3 at = VenuePlan.point(s.origin, s.facing, c.at());
            nearest(at, new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), 1, 4.5, true);
        }
        for (int i = 0; i < plan.pos.length; i++) {
            if (!BuiltInRegistries.BLOCK.getKey(plan.state[i].getBlock()).getPath().equals("player_bank_atm")) continue;
            nearest(Vec3.atBottomCenterOf(s.origin.offset(plan.pos[i].rotate(VenuePlan.turn(s.facing)))), null, .5, 1.6, false);
        }
    }

    private BlockPos start(VenueData.Site s) {
        int z = VenuePlan.info(s.venue).z1() + 2;
        for (int i = 0; i < 9; i++) {
            BlockPos c = s.origin.offset(new BlockPos((i + 1) / 2 * (i % 2 == 0 ? 1 : -1), 0, z).rotate(VenuePlan.turn(s.facing)));
            for (int dy : new int[] {0, 1, -1}) if (!Double.isNaN(stand(c.above(dy)))) return c.above(dy);
        }
        return null;
    }

    /** Najbližšia dostupná bunka pred zamestnancom (alebo pri automate). */
    private void nearest(Vec3 at, Vec3 ahead, double min, double max, boolean clerk) {
        BlockPos best = null;
        double bestD = max;
        BlockPos c = BlockPos.containing(at);
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-5, -1, -5), c.offset(5, 1, 5))) {
            if (!from.containsKey(q)) continue;
            Vec3 v = Vec3.atBottomCenterOf(q).subtract(at).multiply(1, 0, 1);
            double d = v.length();
            if (d < min || d >= bestD || ahead != null && v.dot(ahead) / d < .6) continue;
            best = q.immutable();
            bestD = d;
        }
        if (best != null) spots.add(new Spot(best, at, clerk));
    }

    /** Cesta spredu na miesto, po stredoch buniek. */
    public List<Vec3> path(BlockPos to) {
        List<Vec3> out = new ArrayList<>();
        for (BlockPos c = to; ; c = from.get(c)) {
            out.addFirst(new Vec3(c.getX() + .5, c.getY() + height.get(c), c.getZ() + .5));
            if (from.get(c).equals(c)) return out;
        }
    }

    public int size() { return from.size(); }

    private VoxelShape shape(BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.getBlock() instanceof DoorBlock d && d.type().canOpenByHand() ? net.minecraft.world.phys.shapes.Shapes.empty() : s.getCollisionShape(level, p);
    }

    private static double top(VoxelShape s, double x, double z) { return s.max(Direction.Axis.Y, z, x); }

    /** Výška chodidiel v bunke, alebo NaN, keď sa v nej stáť nedá. */
    private double stand(BlockPos c) {
        Double known = height.get(c);
        if (known != null) return known;
        VoxelShape own = shape(c);
        double h = own.isEmpty() ? Double.NEGATIVE_INFINITY : top(own, .5, .5);
        if (h == Double.NEGATIVE_INFINITY) h = Math.abs(top(shape(c.below()), .5, .5) - 1) < .02 ? 0 : Double.NaN;
        if (!(h <= .9) || !free(new AABB(c.getX() + .25, c.getY() + h + .05, c.getZ() + .25, c.getX() + .75, c.getY() + h + 1.85, c.getZ() + .75))) h = Double.NaN;
        height.put(c.immutable(), h);
        return h;
    }

    private boolean free(AABB body) {
        for (BlockPos q : BlockPos.betweenClosed(BlockPos.containing(body.minX, body.minY, body.minZ), BlockPos.containing(body.maxX, body.maxY, body.maxZ))) {
            for (AABB b : shape(q).toAabbs()) if (b.move(q).intersects(body)) return false;
        }
        return true;
    }

    /** Pod vyššou bunkou je schod, nie stôl ani pult. */
    private boolean stepped(BlockPos upper) {
        VoxelShape s = shape(upper.below());
        for (Direction d : Direction.Plane.HORIZONTAL) {
            double t = s.isEmpty() ? 0 : top(s, .5 + d.getStepX() * .4, .5 + d.getStepZ() * .4);
            if (t > 0 && t < .63) return true;
        }
        return false;
    }
}
