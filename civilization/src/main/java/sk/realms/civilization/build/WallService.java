package sk.realms.civilization.build;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Road;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Wall;
import sk.realms.civilization.world.CivilizationService;

/**
 * Hradby osady: múr s ochodzou na oblúkoch, veže v rohoch a pozdĺž múru, brány tam, kde obvod pretína cesta. Stavajú ich
 * voľní stavitelia blok po bloku zo skladu, rovnako ako cesty.
 */
public final class WallService {
    private static final int HEIGHT = 5, TOWER = 26, DEEP = 6;

    private WallService() {
    }

    // ------------------------------------------------------------------ zadanie

    /** Výška najvyššieho pevného bloku stĺpca pod zeleňou, stromami a vodou. */
    static int ground(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z);
        while (p.getY() > level.getMinY()) {
            BlockState s = level.getBlockState(p);
            if (!s.isAir() && s.getFluidState().isEmpty() && !s.canBeReplaced() && !s.is(BlockTags.LOGS) && !s.is(BlockTags.LEAVES) && !InfraService.furniture(s) && !s.getCollisionShape(level, p).isEmpty()) break;
            p.move(Direction.DOWN);
        }
        return p.getY();
    }

    /** Dôvod, prečo sa tu hradby nedajú postaviť, alebo prázdny text. */
    public static String problem(ServerLevel level, CivilizationState state, Settlement s, int x0, int z0, int x1, int z1) {
        if (s.admin().wall != null) return "realms_civilization.wall.exists";
        if (x1 - x0 + 1 < Wall.MIN || z1 - z0 + 1 < Wall.MIN) return "realms_civilization.wall.small";
        if (!s.contains(new BlockPos(x0 - Wall.BAND, 0, z0 - Wall.BAND)) || !s.contains(new BlockPos(x1 + Wall.BAND, 0, z1 + Wall.BAND))) return "realms_civilization.wall.outside";
        if (!level.hasChunksAt(x0 - 3, z0 - 3, x1 + 3, z1 + 3)) return "realms_civilization.road.far";
        for (Site x : state.sitesOf(s.id())) {
            var b = x.box();
            if (b != null && Wall.overlaps(x0, z0, x1, z1, b.minX(), b.minZ(), b.maxX(), b.maxZ())) return "realms_civilization.wall.building";
            for (var z : x.workplace().zones) if (Wall.overlaps(x0, z0, x1, z1, z.x0, z.z0, z.x1, z.z1)) return "realms_civilization.wall.field";
        }
        for (var p : s.budget().parcels) if (Wall.overlaps(x0, z0, x1, z1, p.x0, p.z0, p.x1, p.z1)) return "realms_civilization.place.parcel";
        if (Wall.covers(x0, z0, x1, z1, s.hall().getX(), s.hall().getZ())) return "realms_civilization.wall.building";
        for (Road r : s.roads()) if (r.site.equals(Road.SQUARE)) for (Road.Tile t : r.tiles) if (Wall.covers(x0, z0, x1, z1, t.pos().getX(), t.pos().getZ())) return "realms_civilization.wall.square";
        var known = RoadService.known(s);
        for (int i = 0; i < Wall.length(x0, z0, x1, z1); i++) {
            int[] p = Wall.at(x0, z0, x1, z1, i);
            int g = ground(level, p[0], p[1]);
            BlockPos at = new BlockPos(p[0], g, p[1]);
            if (!BuildSite.natural(level.getBlockState(at)) && !known.test(at.asLong())) return "realms_civilization.wall.occupied";
            if (level.getHeight(Heightmap.Types.WORLD_SURFACE, p[0], p[1]) - g > DEEP + 1 && !level.getFluidState(at.above()).isEmpty()) return "realms_civilization.wall.water";
        }
        return "";
    }

    public static String order(ServerLevel level, Settlement s, int ax, int az, int bx, int bz) {
        int x0 = Math.min(ax, bx), x1 = Math.max(ax, bx), z0 = Math.min(az, bz), z1 = Math.max(az, bz);
        String problem = problem(level, CivilizationService.state(level.getServer()), s, x0, z0, x1, z1);
        if (!problem.isEmpty()) return problem;
        int n = Wall.length(x0, z0, x1, z1);
        List<Integer> ground = new ArrayList<>();
        Map<Long, Integer> ring = new HashMap<>();
        for (int i = 0; i < n; i++) {
            int[] p = Wall.at(x0, z0, x1, z1, i);
            ground.add(ground(level, p[0], p[1]));
            ring.put(BlockPos.asLong(p[0], 0, p[1]), i);
        }
        s.admin().wall = new Wall(x0, z0, x1, z1, ground, gates(s, ring, x0, z0, x1, z1));
        s.admin().wall.roofs = s.focus() == sk.realms.civilization.core.Focus.TRADE;
        list(s, s.admin().wall);
        return "";
    }

    /** Brána je všade, kde cesta pretína obvod; strana bez cesty má bránu v strede. Pri rohu by nemala miesto, preto sa posunie. */
    private static List<Integer> gates(Settlement s, Map<Long, Integer> ring, int x0, int z0, int x1, int z1) {
        List<Integer> crossing = new ArrayList<>();
        for (Road r : s.roads()) for (BlockPos p : r.line) {
            Integer i = ring.get(BlockPos.asLong(p.getX(), 0, p.getZ()));
            if (i != null) crossing.add(i);
        }
        crossing.sort(null);
        List<Integer> corners = Wall.corners(x0, z0, x1, z1), out = new ArrayList<>();
        for (int k = 0; k < 4; k++) {
            int from = corners.get(k), len = k % 2 == 0 ? x1 - x0 : z1 - z0, last = -100;
            boolean any = false;
            for (int i : crossing) {
                if (i <= from || i >= from + len) continue;
                int g = Math.max(from + 6, Math.min(from + len - 6, i));
                if (g - last < 8) continue;
                out.add(g);
                last = g;
                any = true;
            }
            if (!any) out.add(from + len / 2);
        }
        return out;
    }

    // ------------------------------------------------------------------ tvar

    /** Bloky hradby v poradí práce. */
    public static List<Map.Entry<BlockPos, BlockState>> list(Settlement s, Wall w) {
        if (w.parts != null) return w.parts;
        Block[] stone = RoadService.stone(s.focus());
        BlockState main = stone[0].defaultBlockState(), foot = (s.focus() == sk.realms.civilization.core.Focus.TRADE ? stone[1] : Blocks.STONE_BRICKS).defaultBlockState(), rail = InfraService.wall(s.focus()).defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        LinkedHashMap<BlockPos, BlockState> m = new LinkedHashMap<>();
        int n = w.length();
        int[] top = new int[n];
        // Vrch múru ide po štvorblokových úsekoch, aby sa vo svahu lámal po schodoch.
        for (int i = 0; i < n; i++) {
            int h = Integer.MIN_VALUE;
            for (int j = i / 4 * 4 - 1; j <= i / 4 * 4 + 4; j++) h = Math.max(h, w.ground.get(Math.floorMod(j, n)));
            top[i] = h + HEIGHT;
        }
        for (int g : w.gates) {
            int h = Integer.MIN_VALUE;
            for (int j = g - 2; j <= g + 2; j++) h = Math.max(h, top[Math.floorMod(j, n)]);
            for (int j = g - 2; j <= g + 2; j++) top[Math.floorMod(j, n)] = h + 1;
        }
        List<Integer> towers = towers(w);
        for (int i = 0; i < n; i++) {
            int[] p = w.at(i);
            int g = w.ground.get(i), gate = 100;
            for (int k : w.gates) gate = Math.min(gate, Math.min(Math.floorMod(i - k, n), Math.floorMod(k - i, n)));
            BlockPos out = new BlockPos(p[0], 0, p[1]), in = out.offset(p[2], 0, p[3]);
            if (gate <= 1) {
                // Priechod vysoký tri bloky, nad ním vytiahnutá mreža a múr.
                for (int y = g + 1; y <= g + 3; y++) {
                    m.put(out.atY(y), air);
                    m.put(in.atY(y), air);
                }
                m.put(out.atY(g + 4), Blocks.IRON_BARS.defaultBlockState());
                for (int y = g + 4; y < top[i]; y++) m.put(in.atY(y), main);
                for (int y = g + 5; y <= top[i]; y++) m.put(out.atY(y), main);
            } else {
                for (int y = g + 1; y <= top[i]; y++) m.put(out.atY(y), y == g + 1 ? foot : main);
                boolean arch = (i % 3 == 0 || gate == 2) && !niche(towers, i, n);
                if (arch) for (int y = g - 1; y < top[i] - 1; y++) m.put(in.atY(y), y <= g + 1 ? foot : main);
                m.put(in.atY(top[i] - 1), main);
            }
            m.put(out.atY(top[i] + 1), i % 2 == 0 ? main : rail);
            if (gate == 2) {
                m.put(out.atY(top[i] + 1), main);
                m.put(out.atY(top[i] + 2), rail);
                m.put(out.atY(top[i] + 3), Blocks.LANTERN.defaultBlockState());
            } else if (gate > 3 && i % 12 == 6 && clear(towers, i, n)) {
                m.put(out.atY(top[i] + 1), main);
                m.put(out.atY(top[i] + 2), Blocks.LANTERN.defaultBlockState());
            }
        }
        for (int t : towers) {
            int peak = tower(m, w, t, top, main, foot, rail);
            if (w.roofs) cap(m, w.at(t), peak, rail);
        }
        return w.parts = Wall.list(m);
    }

    private static boolean clear(List<Integer> towers, int i, int n) {
        for (int t : towers) if (Math.min(Math.floorMod(t - i, n), Math.floorMod(i - t, n)) <= 3) return false;
        return true;
    }

    /** Výklenok hneď pri veži: v rohu sa ním chodí ku dverám. */
    private static boolean niche(List<Integer> towers, int i, int n) {
        for (int t : towers) if (Math.floorMod(t - i, n) == 3 || Math.floorMod(i - t, n) == 3) return true;
        return false;
    }

    private static List<Integer> towers(Wall w) {
        List<Integer> corners = Wall.corners(w.x0, w.z0, w.x1, w.z1), out = new ArrayList<>(corners);
        for (int k = 0; k < 4; k++) {
            int from = corners.get(k), len = k % 2 == 0 ? w.x1 - w.x0 : w.z1 - w.z0, count = Math.max(0, len / TOWER - 1);
            for (int j = 1; j <= count; j++) {
                int at = from + len * j / (count + 1);
                if (w.gates.stream().allMatch(g -> Math.abs(g - at) > 5)) out.add(at);
            }
        }
        return out;
    }

    private static int tower(Map<BlockPos, BlockState> m, Wall w, int t, int[] top, BlockState main, BlockState foot, BlockState rail) {
        int n = w.length();
        int[] c = w.at(t);
        int low = Integer.MAX_VALUE, walk = Integer.MIN_VALUE;
        for (int j = t - 2; j <= t + 2; j++) {
            low = Math.min(low, w.ground.get(Math.floorMod(j, n)));
            walk = Math.max(walk, top[Math.floorMod(j, n)]);
        }
        int g = w.ground.get(t), roof = walk + 4;
        BlockPos mid = new BlockPos(c[0], 0, c[1]);
        // Dnu z rohovej veže vedie aj druhý smer, dvere stačia jedny.
        Direction inward = Direction.getApproximateNearest(c[2], 0, c[3]);
        for (int y = low - 2; y <= roof + 2; y++) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            boolean shell = Math.max(Math.abs(dx), Math.abs(dz)) == 2, corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
            BlockPos at = mid.offset(dx, y, dz);
            if (y <= g) {
                if (shell) m.put(at, foot);
            } else if (y < roof) {
                boolean slit = shell && (dx == 0 || dz == 0) && (y == g + 3 || y == walk + 2);
                m.put(at, shell ? slit ? Blocks.IRON_BARS.defaultBlockState() : y == g + 1 ? foot : main : y == walk - 1 ? main : Blocks.AIR.defaultBlockState());
            } else if (y == roof) m.put(at, main);
            else if (shell && y == roof + 1) m.put(at, corner || dx == 0 || dz == 0 ? main : rail);
            else if (corner) m.put(at, rail);
        }
        m.put(mid.atY(roof + 1), Blocks.LANTERN.defaultBlockState());
        m.put(mid.atY(walk + 3), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        // V rohu stojí v osi veže múr, vchod je preto vedľa neho vo výklenku.
        BlockPos door = mid.relative(inward, 2);
        int[] left = w.at(t - 3), right = w.at(t + 3);
        if (left[2] != right[2]) door = inward.getStepX() == 0 ? door.east(left[2] + right[2]) : door.south(left[3] + right[3]);
        // Vchod z mesta, rebrík na ochodzu a východy na múr po oboch stranách.
        for (int y = g + 1; y <= g + 2; y++) m.put(door.atY(y), Blocks.AIR.defaultBlockState());
        Direction side = inward.getClockWise();
        BlockPos ladder = mid.relative(inward.getOpposite()).relative(side);
        for (int y = g + 1; y <= roof; y++) {
            // Rebrík ide až po stene, ktorá ho drží.
            m.remove(ladder.atY(y));
            m.put(ladder.atY(y), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, side.getOpposite()));
        }
        for (int e : new int[]{-2, 2}) {
            int[] p = w.at(t + e), q = w.at(t + (e < 0 ? -1 : 1));
            // Pri rohu sa ochodza láme: východ je vždy o jeden blok dnu od múru.
            BlockPos exit = new BlockPos(p[0] + q[2], 0, p[1] + q[3]);
            for (int y = walk; y <= walk + 1; y++) if (m.containsKey(exit.atY(y))) m.put(exit.atY(y), Blocks.AIR.defaultBlockState());
        }
        return roof;
    }

    /** Škridlová strecha veže na štyroch stĺpoch; strážnik pod ňou vidí na všetky strany. */
    private static void cap(Map<BlockPos, BlockState> m, int[] c, int roof, BlockState rail) {
        BlockPos mid = new BlockPos(c[0], 0, c[1]);
        for (int dx : new int[]{-2, 2}) for (int dz : new int[]{-2, 2}) for (int y = roof + 2; y <= roof + 3; y++) m.put(mid.offset(dx, y, dz), rail);
        BlockState slope = sk.realms.civilization.content.Masonry.get("korun_tile_slope").defaultBlockState(), tile = sk.realms.civilization.content.Masonry.get("korun_tile").defaultBlockState();
        for (int r = 3, y = roof + 4; r >= 0; r--, y++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) < r) continue;
            boolean corner = r > 0 && Math.abs(dx) == r && Math.abs(dz) == r;
            // Schod stúpa k stredu veže; na nároží je vonkajší roh.
            Direction up = corner ? dx < 0 ? dz < 0 ? Direction.EAST : Direction.NORTH : dz > 0 ? Direction.WEST : Direction.SOUTH
                    : dx == -r ? Direction.EAST : dx == r ? Direction.WEST : dz == -r ? Direction.SOUTH : Direction.NORTH;
            m.put(mid.offset(dx, y, dz), r == 0 ? tile : slope.setValue(net.minecraft.world.level.block.StairBlock.FACING, up)
                    .setValue(net.minecraft.world.level.block.StairBlock.SHAPE, corner ? net.minecraft.world.level.block.state.properties.StairsShape.OUTER_RIGHT : net.minecraft.world.level.block.state.properties.StairsShape.STRAIGHT));
        }
    }

    // ------------------------------------------------------------------ práca

    static BlockPos work(Settlement s) {
        Wall w = s.admin().wall;
        if (w == null || w.waiting) return null;
        List<Map.Entry<BlockPos, BlockState>> parts = list(s, w);
        if (w.razing) return w.done <= 0 ? null : parts.get(Math.min(parts.size(), w.done) - 1).getKey();
        return w.done >= parts.size() ? null : parts.get(w.done).getKey();
    }

    /** Spraví najviac {@code count} blokov. Vráti počet spravených. */
    static int advance(ServerLevel level, Settlement s, int count) {
        Wall w = s.admin().wall;
        if (w == null || w.waiting) return 0;
        List<Map.Entry<BlockPos, BlockState>> parts = list(s, w);
        long day = CivilizationService.day(level.getServer());
        int made = 0;
        if (w.razing) {
            while (made < count && w.done > 0) {
                Map.Entry<BlockPos, BlockState> e = parts.get(Math.min(parts.size(), w.done) - 1);
                if (!level.isLoaded(e.getKey())) return made;
                BlockState now = level.getBlockState(e.getKey());
                w.done--;
                if (e.getValue().isAir() || !now.is(e.getValue().getBlock())) continue;
                Cost c = Cost.of(e.getValue());
                if (!c.free()) s.stock().giveUnits(c.material(), c.units(), day);
                level.setBlock(e.getKey(), Blocks.AIR.defaultBlockState(), RoadService.LAY);
                made++;
            }
            if (w.done <= 0) s.admin().wall = null;
            return made;
        }
        while (made < count && w.done < parts.size()) {
            Map.Entry<BlockPos, BlockState> e = parts.get(w.done);
            BlockPos p = e.getKey();
            if (!level.isLoaded(p)) return made;
            BlockState now = level.getBlockState(p), want = e.getValue();
            boolean soft = now.canBeReplaced() || now.is(BlockTags.LEAVES) || now.is(BlockTags.LOGS) || now.is(BlockTags.FLOWERS) || now.getCollisionShape(level, p).isEmpty() && BuildSite.natural(now);
            // Svah ostane súčasťou múru; čo si tu hráč postavil sám, sa neprepíše.
            if (now == want || (want.isAir() ? now.isAir() || !soft && !dirt(now) : !soft) || level.isOutsideBuildHeight(p)) {
                w.done++;
                continue;
            }
            Cost c = Cost.of(want);
            if (!want.isAir() && !c.free() && !s.stock().takeUnits(c.material(), c.units(), day)) {
                w.waiting = true;
                return made;
            }
            level.setBlock(p, want.isAir() ? want : Block.updateFromNeighbourShapes(want, level, p), RoadService.LAY);
            level.playSound(null, p, want.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.7F, want.getSoundType().getPitch() * 0.8F);
            w.done++;
            made++;
        }
        return made;
    }

    private static boolean dirt(BlockState s) { return s.is(BlockTags.DIRT) || s.is(Blocks.GRASS_BLOCK) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Blocks.GRAVEL); }

    /** Stoja hotové hradby? */
    public static boolean standing(Settlement s) {
        Wall w = s.admin().wall;
        return w != null && !w.razing && w.done >= list(s, w).size();
    }

    public static void devRush(ServerLevel level, Settlement s) {
        if (s.admin().wall == null) return;
        s.admin().wall.waiting = false;
        advance(level, s, Integer.MAX_VALUE);
    }
}
