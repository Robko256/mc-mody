package sk.realms.civilization.build;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.config.CivilizationConfig;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Focus;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Road;
import sk.realms.civilization.core.RoadStyle;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.world.CivSavedData;
import sk.realms.civilization.world.CivilizationService;

/**
 * Cesty osady. Po dokončení budovy sa od jej vchodu nájde najlacnejšia trasa po teréne k najbližšej ceste alebo k radnici a stavitelia
 * ju políčko po políčku položia. Položené políčko sa už neobnovuje, preto si ho hráč môže ľubovoľne prerobiť.
 */
public final class RoadService {
    /** Bez odovzdania zmeny susedom nič nevypadne. */
    static final int LAY = Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS;
    private static final int STEP = 10, KNOWN = 3, CLIMB = 14, TURN = 5, LEAVES = 20, NARROW = 4, WATER = 60;
    /** Každé koľké políčko krajnice hlavnej ulice je kanál. */
    private static final int DRAIN_EVERY = 9;
    private static final int RETRY_TICKS = 200;
    private static final Map<Focus, Block[]> STONE = new HashMap<>();

    private RoadService() {
    }

    // ------------------------------------------------------------------ povrch

    private static Block block(String id) {
        Block b = BuiltInRegistries.BLOCK.getValue(Identifier.parse(id));
        if (b == Blocks.AIR) throw new IllegalStateException("Chýba blok " + id);
        return b;
    }

    /** Dlažba ulíc: veľké svetlé platne (docs/civilization/34), Hlavné mesto má svoj kameň. */
    public static Block[] paving(Focus f) {
        if (f == Focus.CAPITAL) return stone(f);
        if (f == Focus.TRADE) return new Block[]{block("realms_civilization:korun_setts"), block("realms_civilization:korun_setts"), block("realms_civilization:korun_setts_stairs")};
        return new Block[]{block("realms_civilization:town_paving"), block("realms_civilization:town_paving"), block("realms_civilization:town_paving_stairs")};
    }

    /** Kameň mesta (hradby, fontána a staršia dlažba): dva bloky plochy a schody. */
    static Block[] stone(Focus f) {
        return STONE.computeIfAbsent(f, k -> k == Focus.CAPITAL ? new Block[]{Blocks.STONE_BRICKS, Blocks.SMOOTH_STONE, Blocks.STONE_BRICK_STAIRS}
                : k == Focus.TRADE ? new Block[]{block("realms_civilization:korun_stone"), block("realms_civilization:korun_rubble"), block("realms_civilization:korun_stone_stairs")}
                : new Block[]{block("realms_economy:city_" + k.key() + "_ashlar"), Blocks.STONE_BRICKS, block("realms_economy:city_" + k.key() + "_ashlar_stairs")});
    }

    /** Povrch, ktorý kladie čata (chodník, dlažba, lávka). */
    public static boolean surface(BlockState s) {
        if (s.is(Blocks.DIRT_PATH) || s.is(Blocks.GRAVEL) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.SPRUCE_PLANKS) || s.is(Blocks.POLISHED_ANDESITE) || s.is(CivContent.STREET_DRAIN.get())) return true;
        return paved(s);
    }

    /** Veľké platne chodníkov a námestia v Korunove; cesta medzi nimi je z mačacích hláv. */
    public static Block flags() { return block("realms_civilization:korun_flags"); }

    private static boolean paved(BlockState s) {
        String n = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        if (n.equals("korun_flags") || n.startsWith("city_trade_ashlar")) return true;
        for (Focus f : Focus.values()) {
            for (Block b : paving(f)) if (s.is(b)) return true;
            for (Block b : stone(f)) if (s.is(b)) return true;
        }
        return false;
    }

    private static BlockState want(Settlement s, Road.Tile t) {
        if (t.form() == Road.BRIDGE) return Blocks.SPRUCE_PLANKS.defaultBlockState();
        int r = Math.floorMod(t.pos().getX() * 7919 ^ t.pos().getZ() * 104729 ^ (t.pos().getX() * t.pos().getZ()) * 31, 100);
        if (s.roadStyle() != RoadStyle.PAVED) return (r < 72 ? Blocks.DIRT_PATH : r < 86 ? Blocks.COARSE_DIRT : Blocks.GRAVEL).defaultBlockState();
        Block[] p = paving(s.focus());
        if (t.stair() >= 0) return p[2].defaultBlockState().setValue(StairBlock.FACING, Direction.from2DDataValue(t.stair()));
        if (t.form() == Road.DRAIN) return CivContent.STREET_DRAIN.get().defaultBlockState();
        if (t.form() == Road.KERB) return Blocks.POLISHED_ANDESITE.defaultBlockState();
        return p[r < 74 ? 0 : 1].defaultBlockState();
    }

    // ------------------------------------------------------------------ terén

    enum Ground { LAND, WATER, BLOCKED }

    /** Čo smie byť nad cestou: vzduch a zeleň, ktorá sa pri práci odstráni. */
    static boolean passable(BlockState s) {
        return s.getFluidState().isEmpty() && (s.isAir() || s.canBeReplaced() || s.is(BlockTags.LEAVES) || s.is(BlockTags.FLOWERS) || s.is(Blocks.BROWN_MUSHROOM) || s.is(Blocks.RED_MUSHROOM));
    }

    private static Ground ground(Level level, BlockPos p, LongPredicate known) {
        BlockState s = level.getBlockState(p);
        if (!passable(level.getBlockState(p.above())) || !passable(level.getBlockState(p.above(2)))) return Ground.BLOCKED;
        if (s.getFluidState().is(FluidTags.WATER)) return s.getFluidState().isSource() && s.canBeReplaced() ? Ground.WATER : Ground.BLOCKED;
        if (!s.getFluidState().isEmpty() || s.canBeReplaced() || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.is(Blocks.FARMLAND) || s.getCollisionShape(level, p).isEmpty()) return Ground.BLOCKED;
        return BuildSite.natural(s) || known.test(p.asLong()) && surface(s) ? Ground.LAND : Ground.BLOCKED;
    }

    /** Všetko, čo hľadanie trasy potrebuje vedieť o osade. */
    static final class Town {
        final ServerLevel level;
        final Settlement s;
        final List<BoundingBox> boxes = new ArrayList<>();
        final List<sk.realms.civilization.core.Zone> zones = new ArrayList<>();
        final Set<Long> tiles = new HashSet<>(), flats = new HashSet<>(), lines = new HashSet<>();
        boolean unloaded;

        Town(ServerLevel level, Settlement s) {
            this.level = level;
            this.s = s;
            for (Site x : CivilizationService.state(level.getServer()).sitesOf(s.id())) {
                if (x.box() == null) continue;
                boxes.add(x.box());
                zones.addAll(x.workplace().zones);
            }
            for (Road r : s.roads()) {
                r.tiles.forEach(t -> {
                    tiles.add(t.pos().asLong());
                    flats.add(flat(t.pos()));
                });
                r.line.forEach(p -> lines.add(flat(p)));
                // Po námestí sa chodí krížom-krážom, okrem fontány.
                if (r.site.equals(Road.SQUARE)) r.tiles.forEach(t -> lines.add(flat(t.pos())));
            }
            for (var f : s.fittings()) if (f.kind.group == sk.realms.civilization.core.Infra.SQUARE) InfraService.parts(s, f).keySet().forEach(p -> lines.remove(flat(p)));
        }

        boolean closed(int x, int z) {
            if (!s.contains(new BlockPos(x, 0, z)) || x == s.hall().getX() && z == s.hall().getZ()) return true;
            for (BoundingBox b : boxes) if (x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ()) return true;
            for (var o : zones) if (o.overlaps(x, z, x, z)) return true;
            if (s.budget().parcelAt(x, z) != null) return true;
            var wall = s.admin().wall;
            if (wall != null && wall.covers(x, z) && !wall.passage(x, z)) return true;
            return false;
        }

        Ground at(BlockPos p) {
            if (!level.isLoaded(p)) {
                unloaded = true;
                return Ground.BLOCKED;
            }
            return ground(level, p, tiles::contains);
        }

        /** Povrch v stĺpci najbližšie k výške {@code y}, alebo {@code null}. */
        @Nullable BlockPos near(int x, int y, int z, int reach) {
            for (int d = 0; d <= reach; d++) {
                for (int q : d == 0 ? new int[]{0} : new int[]{d, -d}) {
                    BlockPos p = new BlockPos(x, y + q, z);
                    if (at(p) != Ground.BLOCKED) return p;
                }
            }
            return null;
        }
    }

    static long flat(BlockPos p) { return BlockPos.asLong(p.getX(), 0, p.getZ()); }

    // ------------------------------------------------------------------ trasa

    private static final class Node {
        final BlockPos pos;
        final @Nullable Node from;
        final @Nullable Direction dir;
        final int cost;

        Node(BlockPos pos, @Nullable Node from, @Nullable Direction dir, int cost) {
            this.pos = pos;
            this.from = from;
            this.dir = dir;
            this.cost = cost;
        }
    }

    /** Najlacnejšia trasa zo začiatku do niektorého cieľa (stĺpce s výškou 0). */
    private static @Nullable List<BlockPos> route(Town t, BlockPos start, Set<Long> goals) {
        PriorityQueue<Node> open = new PriorityQueue<>((a, b) -> Integer.compare(a.cost, b.cost));
        Set<Long> closed = new HashSet<>();
        open.add(new Node(start, null, null, 0));
        while (!open.isEmpty()) {
            Node n = open.poll();
            if (!closed.add(flat(n.pos))) continue;
            if (goals.contains(flat(n.pos))) {
                List<BlockPos> out = new ArrayList<>();
                for (Node q = n; q != null; q = q.from) out.add(q.pos);
                Collections.reverse(out);
                return out;
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                int x = n.pos.getX() + d.getStepX(), z = n.pos.getZ() + d.getStepZ();
                if (closed.contains(BlockPos.asLong(x, 0, z)) || t.closed(x, z)) continue;
                BlockPos p = t.near(x, n.pos.getY(), z, 1);
                if (p == null) continue;
                boolean known = t.lines.contains(flat(p));
                int cost = n.cost + (known ? KNOWN : STEP) + (p.getY() == n.pos.getY() ? 0 : CLIMB) + (n.dir == null || n.dir == d ? 0 : TURN);
                if (!known) {
                    if (t.level.getBlockState(p).getFluidState().is(FluidTags.WATER)) cost += WATER;
                    if (t.level.getBlockState(p.above()).is(BlockTags.LEAVES) || t.level.getBlockState(p.above(2)).is(BlockTags.LEAVES)) cost += LEAVES;
                    if (t.closed(x + d.getClockWise().getStepX(), z + d.getClockWise().getStepZ()) || t.closed(x - d.getClockWise().getStepX(), z - d.getClockWise().getStepZ())) cost += NARROW;
                }
                open.add(new Node(p, n, d, cost));
            }
        }
        return null;
    }

    /** Políčka cesty: os a krajnice zarovnané na jej výšku. */
    private static List<Road.Tile> tiles(Town t, List<BlockPos> line) {
        Map<Long, Road.Tile> out = new LinkedHashMap<>();
        Map<Long, Integer> axis = new HashMap<>();
        for (int i = 0; i < line.size(); i++) axis.put(flat(line.get(i)), i);
        int width = CivilizationConfig.roadWidth();
        for (int i = 0; i < line.size(); i++) {
            BlockPos p = line.get(i);
            Direction in = i > 0 ? toward(line.get(i - 1), p) : null, go = i + 1 < line.size() ? toward(p, line.get(i + 1)) : null;
            int form = t.level.getBlockState(p).getFluidState().is(FluidTags.WATER) ? Road.BRIDGE : Road.FLAT;
            if (form == Road.FLAT && in != null && line.get(i - 1).getY() < p.getY()) form = in.get2DDataValue();
            else if (form == Road.FLAT && go != null && line.get(i + 1).getY() < p.getY()) form = go.getOpposite().get2DDataValue();
            if (!t.tiles.contains(p.asLong())) out.putIfAbsent(flat(p), new Road.Tile(p, form));
            if (width == 1) continue;
            Set<BlockPos> sides = new java.util.LinkedHashSet<>();
            for (Direction d : new Direction[]{in, go}) {
                if (d == null) continue;
                sides.add(p.relative(d.getClockWise()));
                if (width > 2) sides.add(p.relative(d.getCounterClockWise()));
            }
            if (in != null && go != null && in != go && width > 2) sides.add(p.relative(in).relative(go.getOpposite()));
            for (BlockPos q : sides) {
                if (axis.containsKey(flat(q)) || out.containsKey(flat(q)) || t.closed(q.getX(), q.getZ())) continue;
                BlockPos g = t.near(q.getX(), q.getY(), q.getZ(), 1);
                if (g == null || t.tiles.contains(g.asLong()) || t.tiles.contains(q.asLong())) continue;
                boolean water = t.at(g) == Ground.WATER;
                if (water && g.getY() != q.getY()) continue;
                out.put(flat(q), new Road.Tile(q, water ? Road.BRIDGE : form == Road.BRIDGE ? Road.FLAT : form));
            }
        }
        return new ArrayList<>(out.values());
    }

    static Direction toward(BlockPos a, BlockPos b) {
        return Direction.getApproximateNearest(b.getX() - a.getX(), 0, b.getZ() - a.getZ());
    }

    /** Rozšíri cestu o krajnicu tam, kde je hlavnou ulicou. Vráti, či pribudli políčka. */
    static boolean widen(Town t, Road r, Set<Long> main) {
        List<BlockPos> line = r.line;
        int before = r.tiles.size();
        for (int i = 0; i < line.size(); i++) {
            BlockPos p = line.get(i);
            if (!main.contains(flat(p)) || t.level.getBlockState(p).is(Blocks.SPRUCE_PLANKS) || t.level.getBlockState(p).getFluidState().is(FluidTags.WATER)) continue;
            Direction in = i > 0 ? toward(line.get(i - 1), p) : null, go = i + 1 < line.size() ? toward(p, line.get(i + 1)) : null;
            int form = Road.FLAT;
            for (Road.Tile x : r.tiles) if (x.pos().equals(p)) form = x.form();
            if (form == Road.BRIDGE) continue;
            Set<BlockPos> sides = new java.util.LinkedHashSet<>();
            if (in != null && go != null && in != go) {
                for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (Math.max(Math.abs(x), Math.abs(z)) == 2) sides.add(p.offset(x, 0, z));
            } else for (Direction d : new Direction[]{in, go}) {
                if (d == null) continue;
                sides.add(p.relative(d.getClockWise(), 2));
                sides.add(p.relative(d.getCounterClockWise(), 2));
            }
            for (BlockPos q : sides) {
                if (t.flats.contains(flat(q)) || t.lines.contains(flat(q)) || t.closed(q.getX(), q.getZ())) continue;
                BlockPos g = t.near(q.getX(), q.getY(), q.getZ(), 1);
                if (g == null || t.at(g) != Ground.LAND) continue;
                t.flats.add(flat(q));
                t.tiles.add(q.asLong());
                r.tiles.add(new Road.Tile(q, form >= 0 ? Road.EDGE_STAIR + form : i % DRAIN_EVERY == DRAIN_EVERY / 2 ? Road.DRAIN : Road.KERB));
            }
        }
        return r.tiles.size() != before;
    }

    // ------------------------------------------------------------------ zadanie

    /** Prvé políčko pred pozemkom budovy v smere od vchodu. */
    static @Nullable BlockPos gate(Town t, Site site) {
        Blueprint plan = Blueprint.get(site.plan());
        if (plan == null) return null;
        BlockPos p = plan.entrance(site.origin(), site.facing()).atY(site.origin().getY() - 1);
        BoundingBox b = site.box();
        while (p.getX() >= b.minX() && p.getX() <= b.maxX() && p.getZ() >= b.minZ() && p.getZ() <= b.maxZ()) p = p.relative(site.facing());
        return t.closed(p.getX(), p.getZ()) ? null : t.near(p.getX(), p.getY(), p.getZ(), BuildSite.MAX_CUT);
    }

    static @Nullable Site hall(CivilizationState state, Settlement s) {
        for (Site x : state.sitesOf(s.id())) if (x.done() && x.kind() == Blueprint.Kind.TOWN_HALL) return x;
        return null;
    }

    /** Miesta pri radnici, ku ktorým majú viesť cesty. */
    static Set<Long> hallGoals(Town t, @Nullable Site hall) {
        Set<Long> out = new HashSet<>();
        if (hall != null) {
            BlockPos g = gate(t, hall);
            if (g != null) out.add(flat(g));
            return out;
        }
        for (Direction d : Direction.Plane.HORIZONTAL) out.add(flat(t.s.hall().relative(d, 2)));
        return out;
    }

    /** Časť siete ciest spojená s radnicou. */
    private static Set<Long> linked(Town t, Set<Long> seeds) {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<Long> todo = new ArrayDeque<>(seeds);
        while (!todo.isEmpty()) {
            long c = todo.poll();
            if (!seen.add(c)) continue;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                long n = BlockPos.asLong(BlockPos.getX(c) + d.getStepX(), 0, BlockPos.getZ(c) + d.getStepZ());
                if (t.lines.contains(n) && !seen.contains(n)) todo.add(n);
            }
        }
        return seen;
    }

    /** Spojí budovu s radnicou, ak ešte spojená nie je. */
    public static void connect(ServerLevel level, Settlement s, Site site) {
        if (s.roadStyle() == RoadStyle.OFF || !site.done()) return;
        CivilizationState state = CivilizationService.state(level.getServer());
        Town t = new Town(level, s);
        Site hall = hall(state, s);
        BlockPos start = gate(t, site);
        List<BlockPos> line = null;
        if (start != null) {
            Set<Long> goals = site == hall ? new HashSet<>(t.lines) : linked(t, hallGoals(t, hall));
            // Prvá budova v osade s radnicou je radnica sama: niet kam ísť.
            if (goals.isEmpty() && site == hall || goals.contains(flat(start))) {
                s.unlinked().remove(site.id());
                s.replan = true;
                return;
            }
            line = route(t, start, goals);
        }
        s.unlinked().remove(site.id());
        if (line != null) {
            add(s, site.id(), t, line);
        } else if (t.unloaded) {
            s.unlinked().add(site.id());
        } else {
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(s.owner());
            if (owner != null) owner.sendSystemMessage(Component.translatable("realms_civilization.road.no_way", Component.translatable(site.kind().translationKey())));
        }
        CivSavedData.get(level.getServer()).setDirty();
    }

    private static void add(Settlement s, UUID site, Town t, List<BlockPos> line) {
        s.replan = true;
        s.roads().add(new Road(UUID.randomUUID(), site, line, tiles(t, line)));
    }

    /** Hráč nakreslil cestu na mape. Vráti dôvod odmietnutia, alebo prázdny text. */
    public static String draw(ServerLevel level, Settlement s, int x0, int z0, int x1, int z1) {
        Town t = new Town(level, s);
        if (t.closed(x0, z0) || t.closed(x1, z1)) return "realms_civilization.road.bad_end";
        if (!level.isLoaded(new BlockPos(x0, 64, z0)) || !level.isLoaded(new BlockPos(x1, 64, z1))) return "realms_civilization.road.far";
        BlockPos start = t.near(x0, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0) - 1, z0, 2);
        List<BlockPos> line = start == null ? null : route(t, start, Set.of(BlockPos.asLong(x1, 0, z1)));
        if (line == null) return t.unloaded ? "realms_civilization.road.far" : "realms_civilization.road.blocked";
        List<Road.Tile> tiles = tiles(t, line);
        if (tiles.isEmpty()) return "realms_civilization.road.exists";
        s.roads().add(new Road(UUID.randomUUID(), Road.DRAWN, line, tiles));
        s.replan = true;
        return "";
    }

    /** Prepojí všetky hotové budovy, ktoré k radnici ešte cestu nemajú. */
    public static void connectAll(ServerLevel level, Settlement s) {
        for (Site x : CivilizationService.state(level.getServer()).sitesOf(s.id())) if (x.done()) connect(level, s, x);
    }

    /** Nový povrch ciest. Hotové cesty sa prerobia, ale len tam, kde ich hráč nezmenil. */
    public static void restyle(Settlement s, RoadStyle style) {
        RoadStyle old = s.roadStyle();
        s.setRoadStyle(style);
        if (style == RoadStyle.OFF || style == old) return;
        for (Road r : s.roads()) {
            // Rozostavaná cesta sa položí od začiatku, inak by na nej ostal kus v starom povrchu.
            if (r.finished()) r.relay = true;
            r.done = 0;
        }
        InfraService.restyle(s);
    }

    /** Zruší cestu: na jej mieste je zase tráva a dlažba sa vráti do skladu. */
    public static String remove(ServerLevel level, Settlement s, UUID id) {
        for (Road r : s.roads()) {
            if (!r.id.equals(id)) continue;
            for (Road.Tile t : r.tiles) if (!level.isLoaded(t.pos())) return "realms_civilization.road.far";
            for (int i = 0; i < r.tiles.size(); i++) if (i < r.done || r.relay) lift(level, s, r.tiles.get(i));
            s.roads().remove(r);
            InfraService.removed(level, s, r);
            return "";
        }
        return "realms_civilization.road.blocked";
    }

    static void lift(ServerLevel level, Settlement s, Road.Tile t) {
        BlockState now = level.getBlockState(t.pos());
        if (!surface(now)) return;
        Cost c = Cost.of(now);
        if (!c.free()) s.stock().giveUnits(c.material(), c.units(), CivilizationService.day(level.getServer()));
        level.setBlock(t.pos(), (t.form() == Road.BRIDGE ? Blocks.WATER : Blocks.GRASS_BLOCK).defaultBlockState(), LAY);
    }

    /** Miesto pre novú stavbu alebo pozemok: cesty v obdĺžniku zmiznú a odrezané budovy sa prepoja okolo. */
    public static void cut(ServerLevel level, Settlement s, int x0, int z0, int x1, int z1) {
        boolean any = false;
        for (Road r : s.roads()) {
            int before = r.line.size() + r.tiles.size();
            for (Road.Tile t : r.cut(x0, z0, x1, z1)) if (level.isLoaded(t.pos())) lift(level, s, t);
            any |= r.line.size() + r.tiles.size() != before;
        }
        s.replan |= InfraService.cut(level, s, x0, z0, x1, z1) | any;
        if (!any) return;
        s.roads().removeIf(r -> r.line.isEmpty() && r.tiles.isEmpty());
        Set<UUID> owners = new HashSet<>();
        for (Road r : s.roads()) owners.add(r.site);
        for (Site x : CivilizationService.state(level.getServer()).sitesOf(s.id())) if (x.done() && owners.contains(x.id())) connect(level, s, x);
    }

    /** Leží na mieste políčko cesty alebo vybavenie ulice (nie hráčova stavba)? */
    public static LongPredicate known(Settlement s) {
        Set<Long> tiles = new HashSet<>();
        for (Road r : s.roads()) for (Road.Tile t : r.tiles) tiles.add(t.pos().asLong());
        for (var f : s.fittings()) if (f.done) InfraService.parts(s, f).keySet().forEach(p -> tiles.add(p.asLong()));
        return tiles::contains;
    }

    // ------------------------------------------------------------------ práca

    public static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        CivilizationState state = CivilizationService.state(server);
        boolean retry = server.getTickCount() % RETRY_TICKS == 0;
        boolean step = server.getTickCount() % Math.max(1, CivilizationConfig.ticksPerBlock() / 2) == 0;
        boolean plan = server.getTickCount() % 20 == 0;
        if (!retry && !plan && (!step || level.isDarkOutside())) return;
        for (Settlement s : state.settlements()) {
            if (retry) s.roads().forEach(r -> r.waiting = false);
            if (retry) s.fittings().forEach(f -> f.waiting = false);
            if (retry && s.admin().wall != null) s.admin().wall.waiting = false;
            if (plan && s.replan) InfraService.plan(level, s);
            if (retry) for (UUID id : List.copyOf(s.unlinked())) {
                Site x = state.site(id);
                if (x == null) s.unlinked().remove(id);
                else connect(level, s, x);
            }
            if (!step || level.isDarkOutside() || work(s) == null) continue;
            if (state.citizensOf(s).stream().noneMatch(c -> c.job() == Job.BUILDER)) continue;
            if (advance(level, s, 1) > 0 || InfraService.advance(level, s, 1) > 0 || WallService.advance(level, s, 1) > 0) CivSavedData.get(server).setDirty();
        }
    }

    /** Políčko, na ktorom sa práve robí (kam chodia voľní stavitelia), alebo {@code null}. */
    public static @Nullable BlockPos work(Settlement s) {
        for (Road r : s.roads()) if (!r.finished() && !r.waiting) return r.tiles.get(r.done).pos();
        BlockPos street = InfraService.work(s);
        return street != null ? street : WallService.work(s);
    }

    /** Položí najviac {@code count} políčok. Vráti počet položených. */
    private static int advance(ServerLevel level, Settlement s, int count) {
        int laid = 0;
        for (Road r : s.roads()) {
            while (!r.finished() && !r.waiting && laid < count) {
                Road.Tile t = r.tiles.get(r.done);
                if (!level.isLoaded(t.pos())) break;
                Boolean ok = lay(level, s, r, t);
                if (ok == null) {
                    r.waiting = true;
                    break;
                }
                r.done++;
                if (ok) laid++;
            }
            if (r.finished()) r.relay = false;
        }
        return laid;
    }

    /** Položí jedno políčko. Vráti {@code false}, ak ho netreba alebo nesmie zmeniť, a {@code null}, ak chýba surovina. */
    private static @Nullable Boolean lay(ServerLevel level, Settlement s, Road r, Road.Tile t) {
        BlockPos p = t.pos();
        BlockState now = level.getBlockState(p), want = want(s, t);
        boolean mine = surface(now);
        if (r.relay && !mine || now == want) return false;
        if (!mine && !now.canBeReplaced() && (!BuildSite.natural(now) || now.is(BlockTags.LOGS))) return false;
        for (int y = 1; y <= 2; y++) {
            BlockState over = level.getBlockState(p.above(y));
            if (!passable(over) && !InfraService.furniture(over) && (r.relay || !BuildSite.natural(over) || over.is(BlockTags.LOGS) || !over.getFluidState().isEmpty())) return false;
        }
        if (t.form() == Road.BRIDGE && !mine && !now.getFluidState().is(FluidTags.WATER)) return false;
        Cost c = Cost.of(want), back = mine ? Cost.of(now) : Cost.FREE;
        long day = CivilizationService.day(level.getServer());
        if (!c.free() && !s.stock().takeUnits(c.material(), c.units(), day)) return null;
        if (!back.free()) s.stock().giveUnits(back.material(), back.units(), day);
        for (int y = 2; y >= 1; y--) if (!level.getBlockState(p.above(y)).isAir() && !InfraService.furniture(level.getBlockState(p.above(y)))) level.setBlock(p.above(y), Blocks.AIR.defaultBlockState(), LAY);
        if (level.getBlockState(p.above(3)).is(BlockTags.LEAVES)) level.setBlock(p.above(3), Blocks.AIR.defaultBlockState(), LAY);
        if (t.form() != Road.BRIDGE && level.getBlockState(p.below()).canBeReplaced()) level.setBlock(p.below(), Blocks.DIRT.defaultBlockState(), LAY);
        level.setBlock(p, want, LAY);
        level.playSound(null, p, want.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.7F, want.getSoundType().getPitch() * 0.8F);
        return true;
    }

    /** Len testy a snímky: dokončí hneď všetky cesty, na ktoré je materiál. */
    public static void devRush(ServerLevel level, Settlement s) {
        s.roads().forEach(r -> r.waiting = false);
        s.fittings().forEach(f -> f.waiting = false);
        // Rozšírenie prerábanej cesty počká na druhé kolo.
        for (int i = 0; i < 3; i++) {
            if (s.replan) InfraService.plan(level, s);
            advance(level, s, Integer.MAX_VALUE);
        }
        InfraService.advance(level, s, Integer.MAX_VALUE);
    }
}
