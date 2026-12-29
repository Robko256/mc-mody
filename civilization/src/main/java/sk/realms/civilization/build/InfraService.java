package sk.realms.civilization.build;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.content.StreetPostBlock;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Fitting;
import sk.realms.civilization.core.Fitting.Kind;
import sk.realms.civilization.core.Focus;
import sk.realms.civilization.core.Infra;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.core.Road;
import sk.realms.civilization.core.RoadStyle;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.world.CivSavedData;
import sk.realms.civilization.world.CivilizationService;

/**
 * Infraštruktúra okolo ciest: lampy, hlavné ulice, námestie, zeleň, smerovníky a zábradlia. Rozvrhne sa vždy, keď sa zmení sieť
 * ciest, a stavia ju tá istá čata po cestách. Každý kus sa stavia raz, potom patrí hráčovi.
 */
public final class InfraService {
    /** Od koľkých budov, ktoré ulicou chodia k radnici, je hlavná. */
    private static final int MAIN_FROM = 3;
    private static final int LAMP_GAP = 10, MAIN_LAMP_GAP = 8, SIGN_GAP = 9, BENCH_GAP = 13, TREE_GAP = 9;
    private static final int LIT_TICKS = 100;
    /** Vlajočky nad hlavnou ulicou: stĺpiky sú tesne za krajnicou, šnúra je vysoko nad hlavami. */
    private static final int GARLAND_GAP = 12, GARLAND_SPAN = 6, GARLAND_HIGH = 4;

    private InfraService() {
    }

    // ------------------------------------------------------------------ z čoho je kus

    /** Bloky, podľa ktorých sa pozná vybavenie ulice pri zakladaní stavby. */
    public static boolean furniture(BlockState s) {
        return s.is(CivContent.STREET_LAMP.get()) || s.is(CivContent.STREET_POST.get()) || s.is(CivContent.PATH_LAMP.get()) || s.is(CivContent.PATH_POST.get())
                || s.is(CivContent.STREET_BENCH.get()) || s.is(CivContent.STREET_PLANTER.get()) || s.is(CivContent.town("pedestal")) || s.is(CivContent.town("garland")) || s.is(CivContent.SIGNPOST.get()) || s.is(Blocks.SPRUCE_WALL_SIGN);
    }

    private static BlockState post(boolean paved, boolean base) {
        return (paved ? CivContent.STREET_POST : CivContent.PATH_POST).get().defaultBlockState().setValue(StreetPostBlock.BASE, base);
    }

    static Block wall(Focus f) {
        return f == Focus.CAPITAL ? Blocks.STONE_BRICK_WALL : f == Focus.TRADE ? sk.realms.civilization.content.Masonry.get("korun_stone_wall")
                : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse("realms_economy:city_" + f.key() + "_ashlar_wall"));
    }

    /** Všetky bloky kusu v poradí kladenia. */
    static Map<BlockPos, BlockState> parts(Settlement s, Fitting f) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        BlockPos p = f.pos;
        BlockState stone = (s.focus() == Focus.CAPITAL ? RoadService.stone(s.focus())[0] : CivContent.town("marble")).defaultBlockState(), water = Blocks.WATER.defaultBlockState(), fence = Blocks.SPRUCE_FENCE.defaultBlockState();
        switch (f.kind) {
            case LAMP -> {
                int h = f.paved ? 3 : 2;
                for (int y = 0; y < h; y++) out.put(p.above(y), post(f.paved, y == 0));
                out.put(p.above(h), (f.paved ? CivContent.STREET_LAMP : CivContent.PATH_LAMP).get().defaultBlockState());
            }
            case RAIL -> {
                out.put(p, Blocks.SPRUCE_PLANKS.defaultBlockState());
                out.put(p.above(), fence);
                if (f.dir == Direction.UP) out.put(p.above(2), Blocks.LANTERN.defaultBlockState());
            }
            case SIGN -> {
                out.put(p, post(f.paved, true));
                out.put(p.above(), post(f.paved, false));
                out.put(p.above(2), CivContent.SIGNPOST.get().defaultBlockState());
                for (Direction d : Direction.Plane.HORIZONTAL) out.put(p.above(2).relative(d), Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, d));
            }
            case BENCH -> {
                BlockState b = CivContent.STREET_BENCH.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, f.dir);
                out.put(p, b);
                out.put(p.relative(f.dir.getClockWise()), b);
            }
            case PLANTER -> out.put(p, (f.paved && s.focus() != Focus.CAPITAL ? CivContent.town("pedestal") : CivContent.STREET_PLANTER.get()).defaultBlockState());
            case GARLAND -> {
                for (int y = 0; y <= GARLAND_HIGH; y++) for (int k = 0; k <= GARLAND_SPAN; k += GARLAND_SPAN) out.put(p.relative(f.dir, k).above(y), post(f.paved, y == 0));
                BlockState flags = CivContent.town("garland").defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, f.dir.getClockWise());
                for (int k = 1; k < GARLAND_SPAN; k++) out.put(p.relative(f.dir, k).above(GARLAND_HIGH), flags);
            }
            case TREE -> {
                boolean light = s.focus() == Focus.HARBOR || s.focus() == Focus.UNIVERSITY;
                BlockState log = (light ? Blocks.BIRCH_LOG : Blocks.OAK_LOG).defaultBlockState();
                BlockState leaf = (light ? Blocks.BIRCH_LEAVES : s.focus() == Focus.CAPITAL || s.focus() == Focus.FINANCE ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.OAK_LEAVES).defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
                for (int y = 0; y < 4; y++) out.put(p.above(y), log);
                for (int y = 2; y <= 4; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                    if (y != 3 && x != 0 && z != 0) continue;
                    out.putIfAbsent(p.offset(x, y, z), leaf);
                }
            }
            case FOUNTAIN -> {
                for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (Math.max(Math.abs(x), Math.abs(z)) == 2 && Math.abs(x) + Math.abs(z) < 4) out.put(p.offset(x, 0, z), stone);
                out.put(p, stone);
                out.put(p.above(), wall(s.focus()).defaultBlockState());
                out.put(p.above(2), CivContent.STREET_LAMP.get().defaultBlockState());
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (x != 0 || z != 0) out.put(p.offset(x, 0, z), water);
            }
            case WELL -> {
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (x != 0 || z != 0) out.put(p.offset(x, 0, z), stone);
                out.put(p, water);
                Direction side = f.dir.getClockWise();
                for (int k = -1; k <= 1; k += 2) for (int y = 1; y <= 2; y++) out.put(p.relative(side, k).above(y), fence);
                for (int k = -1; k <= 1; k++) out.put(p.relative(side, k).above(3), Blocks.SPRUCE_SLAB.defaultBlockState());
                out.put(p.above(2), Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ rozvrhnutie

    /** Rozvrh jednej osady: čo je už obsadené a kde sú vchody. */
    private static final class Plan {
        final RoadService.Town t;
        final Settlement s;
        final boolean paved;
        final Set<Long> used = new HashSet<>();
        final List<BlockPos> gates = new ArrayList<>();
        final Map<Long, Site> doors = new HashMap<>();
        final Map<Long, Long> parent = new HashMap<>();
        final Set<Long> main = new HashSet<>();

        Plan(ServerLevel level, Settlement s) {
            this.s = s;
            t = new RoadService.Town(level, s);
            paved = s.roadStyle() == RoadStyle.PAVED;
            for (Fitting f : s.fittings()) use(f);
            CivilizationState state = CivilizationService.state(level.getServer());
            for (Site x : state.sitesOf(s.id())) {
                if (!x.done()) continue;
                BlockPos g = RoadService.gate(t, x);
                if (g == null) continue;
                gates.add(g);
                doors.put(RoadService.flat(g), x);
            }
            if (RoadService.hall(state, s) == null) gates.add(s.hall());
            // Strom najkratších ciest k radnici a koľko budov cez ktoré miesto chodí.
            ArrayDeque<Long> todo = new ArrayDeque<>();
            for (long g : RoadService.hallGoals(t, RoadService.hall(state, s))) if (t.lines.contains(g)) {
                parent.put(g, g);
                todo.add(g);
            }
            while (!todo.isEmpty()) {
                long c = todo.poll();
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    long n = step(c, d);
                    if (t.lines.contains(n) && parent.putIfAbsent(n, c) == null) todo.add(n);
                }
            }
            if (!s.has(Infra.MAIN)) return;
            Map<Long, Integer> traffic = new HashMap<>();
            for (long door : doors.keySet()) {
                if (!parent.containsKey(door)) continue;
                for (long c = door; ; c = parent.get(c)) {
                    if (traffic.merge(c, 1, Integer::sum) >= MAIN_FROM) main.add(c);
                    if (parent.get(c) == c) break;
                }
            }
        }

        static long step(long c, Direction d) { return BlockPos.asLong(BlockPos.getX(c) + d.getStepX(), 0, BlockPos.getZ(c) + d.getStepZ()); }

        void use(Fitting f) { parts(s, f).keySet().forEach(p -> used.add(RoadService.flat(p))); }

        void add(Kind kind, BlockPos pos, Direction dir) {
            Fitting f = new Fitting(kind, pos, dir, paved);
            s.fittings().add(f);
            use(f);
        }

        /** Je kus daleko od ostatných toho istého druhu? */
        boolean apart(Kind kind, BlockPos p, int gap) {
            for (Fitting f : s.fittings()) if (f.kind == kind && f.far(p) < gap * gap) return false;
            return true;
        }

        /** Prvý voľný blok nad zemou vedľa cesty, alebo {@code null}, ak tam kus nemá miesto. */
        @Nullable BlockPos spot(BlockPos q, int height, boolean onSquare) {
            long c = RoadService.flat(q);
            if (used.contains(c) || !onSquare && (t.lines.contains(c) || t.flats.contains(c)) || t.closed(q.getX(), q.getZ())) return null;
            for (BlockPos g : gates) if (Math.max(Math.abs(g.getX() - q.getX()), Math.abs(g.getZ() - q.getZ())) < 2) return null;
            BlockPos g = t.near(q.getX(), q.getY(), q.getZ(), 1);
            if (g == null || t.at(g) != RoadService.Ground.LAND) return null;
            for (int y = 1; y <= height; y++) if (!RoadService.passable(t.level.getBlockState(g.above(y)))) return null;
            return g.above();
        }

        boolean bridge(BlockPos p) {
            BlockState b = t.level.getBlockState(p);
            return b.is(Blocks.SPRUCE_PLANKS) || b.getFluidState().is(FluidTags.WATER);
        }
    }

    /** Doplní, čo v uliciach chýba. Hotové kusy nechá, nepostavené rozvrhne nanovo. */
    static void plan(ServerLevel level, Settlement s) {
        s.replan = false;
        if (s.roadStyle() == RoadStyle.OFF) return;
        s.fittings().removeIf(f -> !f.done && f.kind.group != Infra.SQUARE);
        Plan p = new Plan(level, s);
        if (s.has(Infra.SQUARE) && square(level, p)) p = new Plan(level, s);
        boolean wider = false;
        for (Road r : s.roads()) {
            if (r.site.equals(Road.SQUARE)) continue;
            // Prerábaná cesta by nové políčka preskočila: rozšíri sa, až keď bude hotová.
            if (r.relay) s.replan = true;
            else wider |= RoadService.widen(p.t, r, p.main);
        }
        if (wider) {
            // Lampa či lavička pri starom okraji ulice ustúpi krajnici.
            Set<Long> flats = p.t.flats;
            clear(level, s, f -> f.kind != Kind.RAIL && f.kind != Kind.FOUNTAIN && f.kind != Kind.WELL && !inSquare(s, f.pos) && flats.contains(RoadService.flat(f.pos)));
            p = new Plan(level, s);
        }
        rails(p);
        if (s.has(Infra.SIGNS)) signs(p);
        if (p.paved && s.has(Infra.MAIN)) garlands(p);
        if (s.has(Infra.LAMPS)) lamps(p);
        if (s.has(Infra.GREEN)) green(p);
        for (Fitting f : s.fittings()) if (f.kind == Kind.SIGN && f.done) write(p, f);
        if (p.t.unloaded) s.replan = true;
        CivSavedData.get(level.getServer()).setDirty();
    }

    /** Voda hneď vedľa lávky dostane dosku so zábradlím, každé šieste je s lampášom. */
    private static void rails(Plan p) {
        for (Road r : p.s.roads()) for (Road.Tile t : r.tiles) {
            if (t.form() != Road.BRIDGE) continue;
            for (int k = 0; k < 8; k++) {
                Direction d = Direction.from2DDataValue(k % 4);
                BlockPos q = k < 4 ? t.pos().relative(d) : t.pos().relative(d).relative(d.getClockWise());
                if (p.t.flats.contains(RoadService.flat(q)) || p.used.contains(RoadService.flat(q)) || p.t.closed(q.getX(), q.getZ()) || p.t.at(q) != RoadService.Ground.WATER) continue;
                p.add(Kind.RAIL, q, Math.floorMod(q.getX() + q.getZ(), 6) == 0 ? Direction.UP : d);
            }
        }
    }

    /** Šnúry vlajočiek naprieč hlavnou ulicou, kde sa oba stĺpiky zmestia na rovinu. */
    private static void garlands(Plan p) {
        for (Road r : p.s.roads()) for (int i = 2; i < r.line.size() - 2; i++) {
            BlockPos c = r.line.get(i);
            if (!p.main.contains(RoadService.flat(c)) || p.bridge(c) || !p.apart(Kind.GARLAND, c, GARLAND_GAP)) continue;
            Direction along = along(r, i), side = along.getClockWise();
            if (RoadService.toward(r.line.get(i - 1), c) != along) continue;
            BlockPos a = p.spot(c.relative(side, -GARLAND_SPAN / 2), GARLAND_HIGH + 1, false), b = a == null ? null : p.spot(c.relative(side, GARLAND_SPAN / 2), GARLAND_HIGH + 1, false);
            if (b == null || a.getY() != b.getY() || a.getY() != c.getY() + 1) continue;
            boolean free = true;
            for (int k = 1; k < GARLAND_SPAN; k++) free &= RoadService.passable(p.t.level.getBlockState(a.relative(side, k).above(GARLAND_HIGH)));
            if (free) p.add(Kind.GARLAND, a, side);
        }
    }

    /** Striedavo po oboch stranách ulice tak, aby medzi lampami nebola tma. */
    private static void lamps(Plan p) {
        if (squareRoad(p.s) instanceof Road sq) {
            int[] b = bounds(sq);
            for (int x : new int[]{b[0] + 1, b[2] - 1}) for (int z : new int[]{b[1] + 1, b[3] - 1}) {
                BlockPos q = p.spot(new BlockPos(x, sq.tiles.getFirst().pos().getY(), z), 5, true);
                if (q != null && p.apart(Kind.LAMP, q, 5)) p.add(Kind.LAMP, q, Direction.NORTH);
            }
        }
        int side = 0;
        for (Road r : p.s.roads()) for (int i = 0; i < r.line.size(); i++) {
            BlockPos c = r.line.get(i);
            boolean main = p.main.contains(RoadService.flat(c));
            if (p.bridge(c) || !p.apart(Kind.LAMP, c, main ? MAIN_LAMP_GAP : LAMP_GAP)) continue;
            Direction along = along(r, i);
            BlockPos q = beside(p, c, along, main, side, 5);
            if (q == null) continue;
            p.add(Kind.LAMP, q, Direction.NORTH);
            side++;
        }
    }

    private static Direction along(Road r, int i) {
        return i + 1 < r.line.size() ? RoadService.toward(r.line.get(i), r.line.get(i + 1)) : i > 0 ? RoadService.toward(r.line.get(i - 1), r.line.get(i)) : Direction.NORTH;
    }

    private static @Nullable BlockPos beside(Plan p, BlockPos c, Direction along, boolean main, int side, int height) {
        for (int k = 0; k < 2; k++) {
            Direction d = (side + k) % 2 == 0 ? along.getClockWise() : along.getCounterClockWise();
            for (int far = main ? 3 : 2; far <= 4; far++) {
                BlockPos q = p.spot(c.relative(d, far), height, false);
                if (q != null) return q;
            }
        }
        return null;
    }

    private static void green(Plan p) {
        int side = 1;
        for (Road r : p.s.roads()) for (int i = 3; i < r.line.size() - 1; i++) {
            BlockPos c = r.line.get(i);
            if (p.bridge(c)) continue;
            boolean main = p.main.contains(RoadService.flat(c));
            Direction along = along(r, i), d = side % 2 == 0 ? along.getClockWise() : along.getCounterClockWise(), back = d.getOpposite();
            int near = main ? 3 : 2;
            if (p.apart(Kind.BENCH, c, BENCH_GAP) && p.apart(Kind.LAMP, c, 4)) {
                BlockPos a = p.spot(c.relative(d, near), 2, false), b = a == null ? null : p.spot(c.relative(d, near).relative(back.getClockWise()), 2, false);
                if (b != null && b.getY() == a.getY()) {
                    p.add(Kind.BENCH, a, back);
                    BlockPos pot = p.spot(c.relative(d, near).relative(back.getCounterClockWise()), 1, false);
                    if (pot != null) p.add(Kind.PLANTER, pot, back);
                    side++;
                    continue;
                }
            }
            if (p.apart(Kind.TREE, c, TREE_GAP) && p.apart(Kind.LAMP, c, 5) && p.apart(Kind.BENCH, c, 5)) {
                BlockPos at = p.spot(c.relative(d, near + 1), 5, false);
                if (at != null && open(p, at)) {
                    p.add(Kind.TREE, at, d);
                    side++;
                }
            }
        }
        if (squareRoad(p.s) instanceof Road sq) for (Fitting f : List.copyOf(p.s.fittings())) {
            if (f.kind != Kind.FOUNTAIN && f.kind != Kind.WELL || !p.apart(Kind.BENCH, f.pos, 5)) continue;
            int far = f.kind == Kind.FOUNTAIN ? 4 : 3;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos a = p.spot(f.pos.relative(d, far).below(), 2, true), b = p.spot(f.pos.relative(d, far).below().relative(d.getOpposite().getClockWise()), 2, true);
                if (a != null && b != null && inSquare(p.s, a) && inSquare(p.s, b)) p.add(Kind.BENCH, a, d.getOpposite());
            }
        }
    }

    /** Strom potrebuje voľno na celú korunu. */
    private static boolean open(Plan p, BlockPos at) {
        for (BlockPos q : parts(p.s, new Fitting(Kind.TREE, at, Direction.NORTH, false)).keySet()) {
            if (p.t.closed(q.getX(), q.getZ()) || !RoadService.passable(p.t.level.getBlockState(q))) return false;
        }
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (p.used.contains(RoadService.flat(at.offset(x, 0, z)))) return false;
        return true;
    }

    // ------------------------------------------------------------------ námestie

    public static @Nullable Road squareRoad(Settlement s) {
        for (Road r : s.roads()) if (r.site.equals(Road.SQUARE) && !r.tiles.isEmpty()) return r;
        return null;
    }

    private static int[] bounds(Road r) {
        int[] b = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (Road.Tile t : r.tiles) {
            b[0] = Math.min(b[0], t.pos().getX());
            b[1] = Math.min(b[1], t.pos().getZ());
            b[2] = Math.max(b[2], t.pos().getX());
            b[3] = Math.max(b[3], t.pos().getZ());
        }
        return b;
    }

    private static boolean inSquare(Settlement s, BlockPos p) {
        if (!(squareRoad(s) instanceof Road r)) return false;
        int[] b = bounds(r);
        return p.getX() >= b[0] && p.getX() <= b[2] && p.getZ() >= b[1] && p.getZ() <= b[3];
    }

    /** Najväčšie námestie, ktoré sa pred radnicu zmestí na rovinu. Vráti, či vzniklo nové. */
    private static boolean square(ServerLevel level, Plan p) {
        Site hall = RoadService.hall(CivilizationService.state(level.getServer()), p.s);
        if (hall == null || squareRoad(p.s) != null) return false;
        BlockPos g = RoadService.gate(p.t, hall);
        if (g == null) return false;
        Direction out = hall.facing(), side = out.getClockWise();
        for (int size = 13; size >= 9; size -= 2) {
            int half = size / 2;
            List<Road.Tile> tiles = new ArrayList<>();
            boolean ok = true;
            for (int a = 0; a < size && ok; a++) for (int b = -half; b <= half && ok; b++) {
                BlockPos q = g.relative(out, a).relative(side, b), at = p.t.closed(q.getX(), q.getZ()) ? null : p.t.near(q.getX(), q.getY(), q.getZ(), 1);
                // Lampa či strom starej ulice nevadí, námestie ich nahradí.
                boolean mine = p.used.contains(RoadService.flat(q)) && !p.t.closed(q.getX(), q.getZ());
                ok = mine || at != null && p.t.at(at) == RoadService.Ground.LAND;
                tiles.add(new Road.Tile(q, a == size - 1 || Math.abs(b) == half ? Road.KERB : Road.FLAT));
            }
            if (!ok) continue;
            BlockPos m = g.relative(out, half);
            clear(level, p.s, f -> Math.abs(f.pos.getX() - m.getX()) <= half + 1 && Math.abs(f.pos.getZ() - m.getZ()) <= half + 1);
            // Cesty, ktoré tadiaľ viedli, sa končia na okraji námestia; ich dlažba sa stane jeho dlažbou.
            BlockPos a = g.relative(side, half), b = g.relative(out, size - 1).relative(side, -half);
            for (Road r : p.s.roads()) r.cut(Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), Math.max(a.getZ(), b.getZ()));
            p.s.roads().removeIf(r -> r.line.isEmpty() && r.tiles.isEmpty());
            p.s.roads().add(new Road(UUID.randomUUID(), Road.SQUARE, List.of(), tiles));
            Kind kind = size == 13 ? Kind.FOUNTAIN : Kind.WELL;
            p.s.fittings().add(new Fitting(kind, m.above(), out, p.paved));
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ smerovníky

    private static List<Direction> branches(Plan p, long c) {
        List<Direction> out = new ArrayList<>();
        for (Direction d : Direction.Plane.HORIZONTAL) if (p.t.lines.contains(Plan.step(c, d))) out.add(d);
        return out;
    }

    private static void signs(Plan p) {
        for (Road r : p.s.roads()) for (BlockPos c : r.line) {
            if (p.bridge(c) || branches(p, RoadService.flat(c)).size() < 3 || !p.apart(Kind.SIGN, c, SIGN_GAP)) continue;
            int far = p.main.contains(RoadService.flat(c)) ? 3 : 2;
            corner:
            for (int k = far; k <= far + 1; k++) for (int x = -k; x <= k; x += 2 * k) for (int z = -k; z <= k; z += 2 * k) {
                BlockPos q = p.spot(c.offset(x, 0, z), 4, false);
                if (q == null || !p.apart(Kind.LAMP, q, 2)) continue;
                boolean free = true;
                for (Direction d : Direction.Plane.HORIZONTAL) free &= !p.used.contains(RoadService.flat(q.relative(d))) && RoadService.passable(p.t.level.getBlockState(q.above(2).relative(d)));
                if (!free) continue;
                p.add(Kind.SIGN, q, Direction.NORTH);
                break corner;
            }
        }
    }

    /** Budova, ku ktorej sa ulicou dôjde najskôr. */
    private static @Nullable Site nearest(Plan p, long from, Direction d) {
        Set<Long> seen = new HashSet<>(Set.of(from));
        ArrayDeque<Long> todo = new ArrayDeque<>(List.of(Plan.step(from, d)));
        while (!todo.isEmpty()) {
            long c = todo.poll();
            if (!seen.add(c)) continue;
            if (p.doors.get(c) instanceof Site x) return x;
            for (Direction n : Direction.Plane.HORIZONTAL) if (p.t.lines.contains(Plan.step(c, n))) todo.add(Plan.step(c, n));
        }
        return null;
    }

    /** Popíše tabuľky: čo je rovno, vľavo a vpravo z pohľadu toho, kto na tabuľku pozerá. */
    private static void write(Plan p, Fitting f) {
        long at = Long.MIN_VALUE;
        int best = Integer.MAX_VALUE;
        for (Road r : p.s.roads()) for (BlockPos c : r.line) if (f.far(c) < best && branches(p, RoadService.flat(c)).size() >= 3) {
            best = f.far(c);
            at = RoadService.flat(c);
        }
        if (best > 50) return;
        Map<Direction, List<Component>> names = new EnumMap<>(Direction.class);
        for (Direction b : branches(p, at)) {
            List<Component> to = new ArrayList<>();
            Site x = nearest(p, at, b);
            if (x != null) to.add(Component.translatable(x.kind().translationKey()));
            boolean home = p.parent.getOrDefault(at, at) == Plan.step(at, b);
            if (home && (x == null || x.kind() != Blueprint.Kind.TOWN_HALL)) to.addFirst(Component.translatable(Blueprint.Kind.TOWN_HALL.translationKey()));
            names.put(b, to);
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (!(p.t.level.getBlockEntity(f.pos.above(2).relative(d)) instanceof SignBlockEntity sign) || !sign.getBlockState().is(Blocks.SPRUCE_WALL_SIGN)) continue;
            Direction look = d.getOpposite();
            SignText text = new SignText().setColor(net.minecraft.world.item.DyeColor.WHITE);
            int line = 0;
            for (Direction b : new Direction[]{look, look.getCounterClockWise(), look.getClockWise()}) {
                String arrow = b == look ? "↑ " : b == look.getClockWise() ? "→ " : "← ";
                for (Component n : names.getOrDefault(b, List.of())) if (line < SignText.LINES) text = text.setMessage(line++, Component.literal(arrow).append(n));
            }
            // Čo si hráč na tabuľku napísal sám, ostáva.
            if (sign.isWaxed() || java.util.Arrays.stream(sign.getFrontText().getMessages(false)).allMatch(c -> c.getString().isEmpty())) {
                sign.setWaxed(true);
                sign.setText(text, true);
            }
        }
    }

    // ------------------------------------------------------------------ práca

    static @Nullable BlockPos work(Settlement s) {
        for (Fitting f : s.fittings()) if (f.pending() && !f.waiting) return f.pos;
        return null;
    }

    /** Postaví najviac {@code count} kusov. */
    static int advance(ServerLevel level, Settlement s, int count) {
        int built = 0;
        boolean signs = false;
        for (Fitting f : s.fittings()) {
            if (built >= count) break;
            if (!f.pending() || f.waiting || !level.hasChunksAt(f.pos.offset(-2, 0, -2), f.pos.offset(2, 0, 2))) continue;
            if (build(level, s, f)) {
                built++;
                signs |= f.kind == Kind.SIGN;
            }
        }
        if (signs) {
            Plan p = new Plan(level, s);
            for (Fitting f : s.fittings()) if (f.kind == Kind.SIGN && f.done) write(p, f);
        }
        return built;
    }

    private static boolean build(ServerLevel level, Settlement s, Fitting f) {
        Map<BlockPos, BlockState> old = f.swap ? parts(s, f) : Map.of();
        if (f.swap && !old.entrySet().stream().allMatch(e -> level.getBlockState(e.getKey()).is(e.getValue().getBlock()))) {
            // Hráč si kus prerobil: ostáva, aký je.
            f.swap = false;
            return false;
        }
        Fitting want = f.swap ? new Fitting(f.kind, f.pos, f.dir, !f.paved) : f;
        Map<BlockPos, BlockState> parts = parts(s, want);
        for (BlockPos p : parts.keySet()) {
            BlockState now = level.getBlockState(p);
            boolean ok = f.kind == Kind.RAIL && p.equals(f.pos) ? now.getFluidState().is(FluidTags.WATER) && now.canBeReplaced() : old.containsKey(p) || RoadService.passable(now);
            if (ok) continue;
            // Miesto medzitým niekto zastaval.
            f.swap = false;
            f.done = true;
            return false;
        }
        Map<Material, Integer> bill = new EnumMap<>(Material.class);
        parts.values().forEach(b -> bill.merge(Cost.of(b).material(), Cost.of(b).units(), Integer::sum));
        old.values().forEach(b -> bill.merge(Cost.of(b).material(), -Cost.of(b).units(), Integer::sum));
        for (var e : bill.entrySet()) if (e.getValue() > 0 && s.stock().units(e.getKey()) < e.getValue()) {
            f.waiting = true;
            return false;
        }
        long day = CivilizationService.day(level.getServer());
        bill.forEach((m, n) -> {
            if (n > 0) s.stock().takeUnits(m, n, day);
            else if (n < 0) s.stock().giveUnits(m, -n, day);
        });
        List<BlockPos> gone = new ArrayList<>(old.keySet());
        java.util.Collections.reverse(gone);
        for (BlockPos p : gone) level.setBlock(p, Blocks.AIR.defaultBlockState(), RoadService.LAY);
        parts.forEach((p, b) -> level.setBlock(p, Block.updateFromNeighbourShapes(b, level, p), RoadService.LAY));
        BlockState first = parts.values().iterator().next();
        level.playSound(null, f.pos, first.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.8F, first.getSoundType().getPitch() * 0.8F);
        f.paved = want.paved;
        f.done = true;
        f.swap = false;
        return true;
    }

    /** Rozoberie kus: čo z neho ostalo, vráti sa do skladu. */
    private static void lift(ServerLevel level, Settlement s, Fitting f) {
        if (!f.done) return;
        Map<BlockPos, BlockState> parts = parts(s, f);
        List<BlockPos> order = new ArrayList<>(parts.keySet());
        java.util.Collections.reverse(order);
        long day = CivilizationService.day(level.getServer());
        for (BlockPos p : order) {
            BlockState now = level.getBlockState(p);
            // Kvetináč a kameň fontány môžu byť zo starších osád ešte v pôvodnom vyhotovení.
            boolean old = f.kind == Kind.PLANTER && now.is(CivContent.STREET_PLANTER.get()) || (f.kind == Kind.FOUNTAIN || f.kind == Kind.WELL) && RoadService.surface(now);
            if (!level.isLoaded(p) || !old && !now.is(parts.get(p).getBlock())) continue;
            Cost c = Cost.of(now);
            if (!c.free()) s.stock().giveUnits(c.material(), c.units(), day);
            level.setBlock(p, (f.kind == Kind.RAIL && p.equals(f.pos) ? Blocks.WATER : Blocks.AIR).defaultBlockState(), RoadService.LAY);
        }
    }

    private static boolean clear(ServerLevel level, Settlement s, java.util.function.Predicate<Fitting> which) {
        List<Fitting> gone = s.fittings().stream().filter(which).toList();
        gone.forEach(f -> lift(level, s, f));
        return s.fittings().removeAll(gone);
    }

    // ------------------------------------------------------------------ zmeny siete

    /** Miesto pre stavbu alebo pozemok. Vráti, či tam niečo stálo. */
    static boolean cut(ServerLevel level, Settlement s, int x0, int z0, int x1, int z1) {
        return clear(level, s, f -> parts(s, f).keySet().stream().anyMatch(p -> p.getX() >= x0 && p.getX() <= x1 && p.getZ() >= z0 && p.getZ() <= z1));
    }

    /** Po zrušení cesty zmizne aj vybavenie, ktoré už pri žiadnej ceste nestojí. */
    static void removed(ServerLevel level, Settlement s, Road road) {
        if (road.site.equals(Road.SQUARE)) {
            s.setInfra(s.infra() & ~Infra.SQUARE.bit());
            int[] b = bounds(road);
            if (!road.tiles.isEmpty()) clear(level, s, f -> f.pos.getX() >= b[0] && f.pos.getX() <= b[2] && f.pos.getZ() >= b[1] && f.pos.getZ() <= b[3]);
        }
        clear(level, s, f -> !inSquare(s, f.pos) && s.roads().stream().noneMatch(r -> f.kind == Kind.RAIL
                ? r.tiles.stream().anyMatch(t -> t.form() == Road.BRIDGE && f.far(t.pos()) <= 2) : r.line.stream().anyMatch(p -> f.far(p) <= 36)));
        s.replan = true;
        // Cesty sa končili na okraji námestia: znova ich dotiahnuť k radnici.
        if (road.site.equals(Road.SQUARE)) RoadService.connectAll(level, s);
    }

    /** Lampy a smerovníky dostanú vyhotovenie k novému povrchu ciest. */
    static void restyle(Settlement s) {
        boolean paved = s.roadStyle() == RoadStyle.PAVED;
        for (Fitting f : s.fittings()) if (f.done && (f.kind == Kind.LAMP || f.kind == Kind.SIGN || f.kind == Kind.PLANTER)) f.swap = f.paved != paved;
        s.replan = true;
    }

    /** Zapne alebo vypne časť infraštruktúry; vypnutá sa rozoberie. */
    public static String toggle(ServerLevel level, Settlement s, Infra part) {
        if (!s.has(part)) {
            s.setInfra(s.infra() | part.bit());
            s.replan = true;
            return "";
        }
        for (Fitting f : s.fittings()) if (f.kind.group == part && !level.isLoaded(f.pos)) return "realms_civilization.road.far";
        if (part == Infra.SQUARE && squareRoad(s) instanceof Road r) {
            String problem = RoadService.remove(level, s, r.id);
            if (!problem.isEmpty()) return problem;
        }
        if (part == Infra.MAIN) for (Road r : s.roads()) {
            if (r.site.equals(Road.SQUARE)) continue;
            for (Road.Tile t : r.tiles) if (t.edge() && !level.isLoaded(t.pos())) return "realms_civilization.road.far";
        }
        s.setInfra(s.infra() & ~part.bit());
        clear(level, s, f -> f.kind.group == part);
        if (part == Infra.MAIN) for (Road r : s.roads()) if (!r.site.equals(Road.SQUARE)) for (Road.Tile t : r.drop(Road.Tile::edge)) RoadService.lift(level, s, t);
        s.replan = true;
        return "";
    }

    // ------------------------------------------------------------------ prehľad

    /** Koľko percent z časti infraštruktúry stojí; −1 = nič nie je rozvrhnuté. */
    public static int percent(Settlement s, Infra part) {
        int all = 0, done = 0;
        for (Fitting f : s.fittings()) if (f.kind.group == part) {
            all++;
            if (f.done) done++;
        }
        for (Road r : s.roads()) {
            boolean square = r.site.equals(Road.SQUARE);
            if (part != Infra.MAIN && part != Infra.SQUARE || square != (part == Infra.SQUARE)) continue;
            for (int i = 0; i < r.tiles.size(); i++) if (square || r.tiles.get(i).edge()) {
                all++;
                if (i < r.done) done++;
            }
        }
        return all == 0 ? -1 : done * 100 / all;
    }

    /** Koľko percent dĺžky ciest je v noci osvetlených (aj hráčovými svetlami). Meria sa skutočné svetlo, najviac raz za 5 sekúnd. */
    public static int lit(ServerLevel level, Settlement s) {
        long now = level.getGameTime();
        if (s.litAt != 0 && now - s.litAt < LIT_TICKS && now >= s.litAt) return s.lit;
        int all = 0, lit = 0;
        for (Road r : s.roads()) for (BlockPos p : r.line) {
            if (!level.isLoaded(p)) continue;
            all++;
            if (level.getBrightness(LightLayer.BLOCK, p.above()) > 0) lit++;
        }
        s.litAt = now;
        return s.lit = all == 0 ? 0 : lit * 100 / all;
    }
}
