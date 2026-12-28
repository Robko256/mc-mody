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
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.CasinoBlock;
import sk.realms.economy.content.LiftBlock;

/**
 * Kade sa dá budovou prejsť: z miesta pred vchodom sa po skutočných tvaroch blokov rozleje cesta ku všetkým pultom.
 * Ráta sa raz za čas pre celú budovu, návštevníci potom len idú po hotovej ceste.
 */
public final class VenueWalk {
    /** Miesto, kde sa klient zastaví, a kam sa pri tom díva. */
    public record Spot(BlockPos cell, Vec3 look, boolean clerk, @Nullable BlockPos game, @Nullable BlockPos seat) {
        Spot(BlockPos cell, Vec3 look, boolean clerk) { this(cell, look, clerk, null, null); }
    }

    private static final int MAX_CELLS = 9_000, UP = 14;

    private final ServerLevel level;
    private final boolean doors, whole;
    private final BoundingBox area;
    private final Map<BlockPos, BlockPos> from = new HashMap<>();
    private final Map<BlockPos, Double> height = new HashMap<>();
    public final List<Spot> spots = new ArrayList<>();

    public VenueWalk(ServerLevel level, VenueData.Site s) { this(level, s, false, true); }

    /** {@code whole}: celá budova s výťahmi a rebríkmi (kontrola stavieb); {@code doors}: dvere sa dajú otvoriť. */
    public VenueWalk(ServerLevel level, VenueData.Site s, boolean whole, boolean doors) {
        this.level = level;
        this.doors = doors;
        this.whole = whole;
        VenuePlan plan = VenuePlan.get(s.venue);
        BoundingBox lot = s.lot();
        area = new BoundingBox(lot.minX() - 4, s.origin.getY() + Math.min(-2, plan.info.low()), lot.minZ() - 4, lot.maxX() + 4, whole ? lot.maxY() + 2 : Math.min(lot.maxY(), s.origin.getY() + UP), lot.maxZ() + 4);
        BlockPos start = start(s);
        if (start == null) return;
        ArrayDeque<BlockPos> todo = new ArrayDeque<>(List.of(start));
        from.put(start, start);
        while (!todo.isEmpty() && (whole || from.size() < MAX_CELLS)) {
            BlockPos c = todo.poll();
            double y = c.getY() + height.get(c);
            if (whole) for (BlockPos n : vertical(c)) if (!from.containsKey(n) && !Double.isNaN(stand(n))) {
                from.put(n, c);
                todo.add(n);
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (int dy = 1; dy >= -1; dy--) {
                    BlockPos n = c.relative(d).above(dy);
                    if (from.containsKey(n) || !area.isInside(n)) continue;
                    double h = stand(n);
                    if (Double.isNaN(h)) continue;
                    double rise = n.getY() + h - y;
                    if (Math.abs(rise) > 1.01 || Math.abs(rise) > .63 && !stepped(rise > 0 ? n : c)) continue;
                    if (whole && !blockers(c, y, n, n.getY() + h).isEmpty()) continue;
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
            if (plan.state[i].getBlock() instanceof CasinoBlock b && b.piece.guests() && b.part(plan.state[i]) == b.piece.core()) {
                players(s, plan.pos[i], plan.state[i], b.piece);
                continue;
            }
            if (!BuiltInRegistries.BLOCK.getKey(plan.state[i].getBlock()).getPath().equals("player_bank_atm")) continue;
            nearest(Vec3.atBottomCenterOf(s.origin.offset(plan.pos[i].rotate(VenuePlan.turn(s.facing)))), null, .5, 1.6, false);
        }
    }

    /** Miesta hráčov pred stolom alebo automatom; na stoličke sa nestojí. */
    private void players(VenueData.Site s, BlockPos core, BlockState planned, CasinoBlock.Piece piece) {
        Direction front = VenuePlan.turn(s.facing).rotate(planned.getValue(CasinoBlock.FACING));
        BlockPos at = s.origin.offset(core.rotate(VenuePlan.turn(s.facing)));
        if (piece == CasinoBlock.Piece.WHEEL) {
            for (Direction d : Direction.Plane.HORIZONTAL) for (int i = -3; i <= 3; i += 2) {
                BlockPos q = at.relative(d, 4).relative(d.getClockWise(), i);
                if (from.containsKey(q)) spots.add(new Spot(q, Vec3.atBottomCenterOf(at), false, at, null));
            }
            return;
        }
        int half = piece.w / 2, far = piece.d - (piece.d - 1) / 2;
        for (int i = -half; i <= half; i++) {
            BlockPos q = at.relative(front, far).relative(front.getCounterClockWise(), i);
            Vec3 look = Vec3.atBottomCenterOf(q.relative(front.getOpposite()));
            if (level.getBlockState(q).getBlock() instanceof CasinoBlock b) {
                // Na stoličke pred hrou sa sedí; príde sa k nej odzadu alebo zboku.
                if (b.piece != CasinoBlock.Piece.STOOL) continue;
                for (Direction d : List.of(front, front.getClockWise(), front.getCounterClockWise())) if (from.containsKey(q.relative(d)) && !(level.getBlockState(q.relative(d)).getBlock() instanceof CasinoBlock)) {
                    spots.add(new Spot(q.relative(d), look, false, at, q));
                    break;
                }
            } else if (from.containsKey(q)) spots.add(new Spot(q, look, false, at, null));
        }
    }

    /** Susedné poschodia výťahu a miesta, kam sa dá vyliezť po rebríku. */
    private List<BlockPos> vertical(BlockPos c) {
        List<BlockPos> out = new ArrayList<>();
        for (boolean up : new boolean[] {true, false}) {
            BlockPos to = level.getBlockState(c.below()).getBlock() instanceof LiftBlock ? LiftBlock.next(level, c.below(), up) : null;
            if (to != null) out.add(to.above());
        }
        List<BlockPos> feet = new ArrayList<>(List.of(c, c.below()));
        for (Direction d : Direction.Plane.HORIZONTAL) feet.addAll(List.of(c.relative(d), c.relative(d).below()));
        for (BlockPos f : feet) {
            if (!level.getBlockState(f).is(BlockTags.CLIMBABLE)) continue;
            BlockPos lo = f, hi = f;
            while (level.getBlockState(lo.below()).is(BlockTags.CLIMBABLE)) lo = lo.below();
            while (level.getBlockState(hi.above()).is(BlockTags.CLIMBABLE)) hi = hi.above();
            for (BlockPos q : BlockPos.betweenClosed(lo, hi.above())) {
                out.add(q.immutable());
                for (Direction d : Direction.Plane.HORIZONTAL) out.add(q.relative(d));
            }
        }
        return out;
    }

    /** Dá sa sem dôjsť z ulice? */
    public boolean reaches(BlockPos c) { return from.containsKey(c); }

    /** Dá sa tu stáť? */
    public boolean standable(BlockPos c) { return !Double.isNaN(stand(c)); }

    /** Čo treba vybrať, aby sa dalo dôjsť do miestnosti: najlacnejšia cesta, na ktorej prekážajú bloky (kontrola stavieb). */
    public List<BlockPos> obstacles(java.util.Set<BlockPos> room) {
        record Node(BlockPos c, double cost) {}
        Map<BlockPos, Double> cost = new HashMap<>();
        Map<BlockPos, BlockPos> back = new HashMap<>();
        Map<BlockPos, List<BlockPos>> blocks = new HashMap<>();
        java.util.PriorityQueue<Node> todo = new java.util.PriorityQueue<>(java.util.Comparator.comparingDouble(Node::cost));
        for (BlockPos c : from.keySet()) {
            cost.put(c, 0.0);
            todo.add(new Node(c, 0));
        }
        while (!todo.isEmpty()) {
            Node at = todo.poll();
            BlockPos c = at.c;
            if (at.cost > cost.get(c)) continue;
            if (room.contains(c)) {
                List<BlockPos> out = new ArrayList<>();
                for (BlockPos q = c; q != null; q = back.get(q)) for (BlockPos b : blocks.getOrDefault(q, List.of())) if (!out.contains(b)) out.add(b);
                return out;
            }
            double y = c.getY() + floor(c);
            for (Direction d : Direction.Plane.HORIZONTAL) for (int dy = 1; dy >= -1; dy--) {
                BlockPos n = c.relative(d).above(dy);
                if (!area.isInside(n) || Double.isNaN(floor(n))) continue;
                double rise = n.getY() + floor(n) - y;
                if (Math.abs(rise) > 1.01 || Math.abs(rise) > .63 && !stepped(rise > 0 ? n : c)) continue;
                List<BlockPos> hit = new ArrayList<>();
                double price = at.cost + .01;
                for (BlockPos q : blockers(c, y, n, n.getY() + floor(n))) {
                    hit.add(q);
                    price += BuiltInRegistries.BLOCK.getKey(level.getBlockState(q).getBlock()).getPath().startsWith("biz_") ? 1 : 4;
                }
                for (BlockPos q : BlockPos.betweenClosed(n, n.above(2))) {
                    if (hit.contains(q) || q.equals(n) && floor(n) > 0) continue;
                    AABB body = new AABB(n.getX() + .2, n.getY() + floor(n) + .05, n.getZ() + .2, n.getX() + .8, n.getY() + floor(n) + 1.85, n.getZ() + .8);
                    if (shape(q).toAabbs().stream().noneMatch(b -> b.move(q).intersects(body))) continue;
                    hit.add(q.immutable());
                    price += BuiltInRegistries.BLOCK.getKey(level.getBlockState(q).getBlock()).getPath().startsWith("biz_") ? 1 : 4;
                }
                if (price >= cost.getOrDefault(n, 1e9)) continue;
                cost.put(n, price);
                back.put(n, c);
                blocks.put(n, hit);
                todo.add(new Node(n, price));
            }
        }
        return List.of();
    }

    /**
     * Čo zavadzia hráčovi (0,6 × 1,8) medzi dvoma bunkami, keď si vyberie najvoľnejšiu stopu. Po schode vystúpi v dvoch krokoch po pol bloku,
     * zboku naň vyskočí.
     */
    private List<BlockPos> blockers(BlockPos c, double y, BlockPos n, double yn) {
        BlockPos lo = yn >= y ? c : n, hi = yn >= y ? n : c;
        double low = Math.min(y, yn), high = Math.max(y, yn);
        int dx = hi.getX() - lo.getX(), dz = hi.getZ() - lo.getZ();
        List<BlockPos> best = null;
        for (boolean jump : high - low > .63 ? new boolean[] {false, true} : new boolean[] {true}) {
            for (double side : new double[] {0, -.1, .1, -.2, .2}) {
                List<BlockPos> out = new ArrayList<>();
                for (double t : jump ? new double[] {.5} : new double[] {.5, .72}) {
                    double x = lo.getX() + .5 + dx * t + dz * side, z = lo.getZ() + .5 + dz * t + dx * side, feet = jump || t > .6 ? high : low + .5;
                    AABB body = new AABB(x - .28, feet + .05, z - .28, x + .28, feet + 1.8, z + .28);
                    for (BlockPos q : BlockPos.betweenClosed(BlockPos.containing(body.minX, body.minY, body.minZ), BlockPos.containing(body.maxX, body.maxY, body.maxZ))) {
                        if (!out.contains(q) && shape(q).toAabbs().stream().anyMatch(b -> b.move(q).intersects(body))) out.add(q.immutable());
                    }
                }
                if (out.isEmpty()) return out;
                if (best == null || out.size() < best.size()) best = out;
            }
        }
        return best;
    }

    /** Výška podlahy v bunke bez ohľadu na to, čo je nad ňou. */
    private double floor(BlockPos c) {
        VoxelShape own = shape(c);
        double h = own.isEmpty() ? Double.NEGATIVE_INFINITY : top(own, .5, .5);
        if (h > 0 && h <= .9) return h;
        return ground(c);
    }

    /** Podlaha z bunky pod nohami; chodník z hliny je o šestnástinu nižší než celý blok. */
    private double ground(BlockPos c) {
        double t = top(shape(c.below()), .5, .5) - 1;
        return Math.abs(t) < .07 ? t : Double.NaN;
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

    /** Cesta z miesta na miesto: späť po spoločnej ceste od vchodu, kým sa nerozídu. */
    public List<Vec3> between(BlockPos a, BlockPos b) {
        List<Vec3> x = path(a), y = path(b);
        int same = 0;
        while (same < x.size() && same < y.size() && x.get(same).equals(y.get(same))) same++;
        List<Vec3> out = new ArrayList<>(x.subList(Math.max(0, same - 1), x.size()).reversed());
        out.addAll(y.subList(same, y.size()));
        return out;
    }

    private VoxelShape shape(BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (s.getBlock() instanceof DoorBlock d) return doors && d.type().canOpenByHand() ? net.minecraft.world.phys.shapes.Shapes.empty() : net.minecraft.world.phys.shapes.Shapes.block();
        // Posuvné dvere sa otvoria samy, zavreté sú len pre kontrolu „má budova dvere“.
        if (s.getBlock() instanceof sk.realms.economy.content.SlidingDoorBlock) return doors ? net.minecraft.world.phys.shapes.Shapes.empty() : net.minecraft.world.phys.shapes.Shapes.block();
        // Bránku v pulte si hráč otvorí rukou; zákazníci za pult nechodia.
        if (whole && s.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock) return doors ? net.minecraft.world.phys.shapes.Shapes.empty() : net.minecraft.world.phys.shapes.Shapes.block();
        // Bránu do ALL IN otvorí až Dare; kontrola stavby ju berie ako dvere.
        if (whole && doors && s.getBlock() instanceof CasinoBlock b && b.piece == CasinoBlock.Piece.GATE) return net.minecraft.world.phys.shapes.Shapes.empty();
        return s.getCollisionShape(level, p);
    }

    /** Najvyšší bod v okolí zvislice: na hranici dvoch polovíc schodu platí tá vyššia, nech je schod natočený hocikam. */
    private static double top(VoxelShape s, double x, double z) {
        double out = Double.NEGATIVE_INFINITY;
        for (double dx = -.01; dx < .02; dx += .02) for (double dz = -.01; dz < .02; dz += .02) out = Math.max(out, s.max(Direction.Axis.Y, z + dz, x + dx));
        return out;
    }

    /** Výška chodidiel v bunke, alebo NaN, keď sa v nej stáť nedá. */
    private double stand(BlockPos c) {
        Double known = height.get(c);
        if (known != null) return known;
        VoxelShape own = shape(c);
        double h = own.isEmpty() ? Double.NEGATIVE_INFINITY : top(own, .5, .5);
        if (h == Double.NEGATIVE_INFINITY) h = ground(c);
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
