package sk.realms.civilization.build;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.build.Blueprint.Kind;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.world.CivilizationService;

/**
 * Návrh celej štvrte: hráč označí obdĺžnik a účel, osada navrhne ulice a domy popri nich podľa terénu. Kým ho hráč
 * neschváli, nič sa nestavia; po schválení vznikne v poradí obyčajný zoznam stavieb a ciest.
 */
public final class DistrictService {
    public static final int MIN = 20, MAX = 112, MAX_LOTS = 24;
    /** Ulica (tri políčka a okraje na lampy), medzera medzi domami a najviac úplných kontrol miesta v jednom návrhu. */
    private static final int STREET = 7, GAP = 2, CHECKS = 220;

    public enum Purpose {
        HOMES, WORK, MIXED;

        public String translationKey() { return "realms_civilization.district." + name().toLowerCase(Locale.ROOT); }

        public static @Nullable Purpose of(String name) {
            for (Purpose p : values()) if (p.name().equals(name)) return p;
            return null;
        }
    }

    public record Lot(UUID id, Blueprint plan, BlockPos origin, Direction facing) {
        public BoundingBox box() { return plan.box(origin, facing); }
    }

    /** Os ulice od kraja po kraj. */
    public record Street(int x0, int z0, int x1, int z1) {
    }

    public record Draft(UUID id, Purpose purpose, int x0, int z0, int x1, int z1, List<Lot> lots, List<Street> streets) {
    }

    private static final List<Kind> WORKPLACES = List.of(Kind.FARM, Kind.FORESTER, Kind.KITCHEN, Kind.SAWMILL, Kind.MASONRY, Kind.MINE, Kind.SMITHY, Kind.BAKERY, Kind.WAREHOUSE, Kind.MARKET,
            Kind.GUARDHOUSE, Kind.BREWERY, Kind.TAVERN, Kind.INFIRMARY, Kind.SCHOOL, Kind.TREASURY, Kind.CHURCH, Kind.OFFICE, Kind.ACADEMY, Kind.BATHS, Kind.ARENA, Kind.BUILDER);

    private DistrictService() {
    }

    /** Navrhne štvrť do {@code s.draft}. Vráti dôvod odmietnutia, alebo prázdny text. */
    public static String propose(ServerLevel level, Settlement s, Purpose purpose, int ax, int az, int bx, int bz) {
        int x0 = Math.min(ax, bx), x1 = Math.max(ax, bx), z0 = Math.min(az, bz), z1 = Math.max(az, bz);
        int w = x1 - x0 + 1, d = z1 - z0 + 1;
        if (w < MIN || d < MIN) return "realms_civilization.district.small";
        if (w > MAX || d > MAX) return "realms_civilization.district.big";
        if (!s.contains(new BlockPos(x0, 0, z0)) || !s.contains(new BlockPos(x1, 0, z1))) return "realms_civilization.land.outside";
        if (!level.hasChunksAt(x0, z0, x1, z1)) return "realms_civilization.road.far";
        Draft best = null;
        // Ulice pozdĺž aj naprieč: vyberie sa smer, do ktorého sa zmestí viac.
        for (boolean alongX : w >= d ? new boolean[]{true, false} : new boolean[]{false, true}) {
            Draft draft = new Plan(level, s, purpose, x0, z0, x1, z1, alongX).draw();
            if (best == null || draft.lots.size() > best.lots.size()) best = draft;
        }
        if (best.lots.isEmpty()) return "realms_civilization.district.no_room";
        s.draft = best;
        return "";
    }

    private static final class Plan {
        final ServerLevel level;
        final Settlement s;
        final Purpose purpose;
        final int x0, z0, x1, z1, length, width;
        final boolean alongX;
        final List<Lot> lots = new ArrayList<>();
        final List<Street> streets = new ArrayList<>();
        final LongPredicate known;
        final CivilizationState state;
        int checks = CHECKS / 2, homes;
        /** Koľko domov už stojí: podoby pokračujú tam, kde osada skončila. */
        private int built;

        Plan(ServerLevel level, Settlement s, Purpose purpose, int x0, int z0, int x1, int z1, boolean alongX) {
            this.level = level;
            this.s = s;
            this.purpose = purpose;
            this.x0 = x0;
            this.z0 = z0;
            this.x1 = x1;
            this.z1 = z1;
            this.alongX = alongX;
            length = alongX ? x1 - x0 + 1 : z1 - z0 + 1;
            width = alongX ? z1 - z0 + 1 : x1 - x0 + 1;
            known = RoadService.known(s);
            state = CivilizationService.state(level.getServer());
        }

        Draft draw() {
            Deque<Kind> work = new ArrayDeque<>();
            Set<Kind> have = EnumSet.noneOf(Kind.class);
            for (Site x : state.sitesOf(s.id())) if (x.kind() != null) {
                have.add(x.kind());
                if (x.kind().home()) built++;
            }
            if (purpose != Purpose.HOMES) for (Kind k : WORKPLACES) if (!have.contains(k) && plan(k) != null) work.add(k);
            // Budova, ktorá by sa s ulicou do šírky nezmestila, sa vynechá.
            work.removeIf(k -> plan(k).depth() + STREET > width);
            int v = 0;
            // Dvojrady domov s ulicou v strede; ďalší začína tam, kde sa skončila najhlbšia budova predošlého.
            while (lots.size() < MAX_LOTS && checks > 0) {
                int row = 0;
                if (purpose == Purpose.WORK) for (Kind k : work.stream().limit(3).toList()) row = Math.max(row, plan(k).depth());
                else for (Kind k : List.of(Kind.HOUSE, Kind.LARGE_HOUSE)) if (plan(k).depth() + STREET <= width - v) row = Math.max(row, plan(k).depth());
                if (row == 0) break;
                if (v + row + STREET > width) row = width - v - STREET;
                if (row < 5) break;
                v = street(v + row, work) + GAP;
            }
            return result();
        }

        private Draft result() { return new Draft(UUID.randomUUID(), purpose, x0, z0, x1, z1, List.copyOf(lots), List.copyOf(streets)); }

        private Blueprint plan(Kind k) { return Blueprint.of(s.focus(), k); }

        /** Ulica, ktorej okraj je na {@code v}, s domami po oboch stranách. Vráti, kam siahajú. */
        private int street(int v, Deque<Kind> work) {
            int before = lots.size(), end = Math.max(fill(v - 1, true, work), fill(v + STREET, false, work)), deep = v + STREET;
            if (lots.size() == before) return deep;
            int mid = v + STREET / 2, a = 1, b = Math.min(length - 2, end);
            streets.add(alongX ? new Street(x0 + a, z0 + mid, x0 + b, z0 + mid) : new Street(x0 + mid, z0 + a, x0 + mid, z0 + b));
            for (Lot l : lots.subList(before, lots.size())) deep = Math.max(deep, (alongX ? l.box().maxZ() - z0 : l.box().maxX() - x0) + 1);
            return deep;
        }

        /** Rad domov s priečelím na {@code front}. Vráti koniec radu. */
        private int fill(int front, boolean below, Deque<Kind> work) {
            Direction facing = alongX ? below ? Direction.SOUTH : Direction.NORTH : below ? Direction.EAST : Direction.WEST;
            int u = 0, last = 0;
            while (u < length - 6 && lots.size() < MAX_LOTS && checks > 0) {
                List<Kind> order = new ArrayList<>();
                boolean home = purpose == Purpose.HOMES || purpose == Purpose.MIXED && (lots.size() % 2 == 0 || work.isEmpty());
                if (!home) work.stream().limit(4).forEach(order::add);
                if (purpose != Purpose.WORK) order.addAll(homes % 4 == 3 ? List.of(Kind.LARGE_HOUSE, Kind.HOUSE) : List.of(Kind.HOUSE, Kind.LARGE_HOUSE));
                if (order.isEmpty()) return last;
                Lot lot = null;
                for (Kind k : order) {
                    Blueprint p = k.home() ? Blueprint.of(s.focus(), k, built + homes) : plan(k);
                    if (u + p.width() > length || p.depth() > (below ? front + 1 : width - front)) continue;
                    lot = place(p, u + p.width() / 2, front, facing);
                    if (lot == null) continue;
                    if (k.home()) homes++;
                    else work.remove(k);
                    break;
                }
                if (lot == null) {
                    u += 3;
                    continue;
                }
                lots.add(lot);
                last = u + lot.plan.width() - 1;
                u += lot.plan.width() + GAP;
            }
            return last;
        }

        private @Nullable Lot place(Blueprint p, int u, int v, Direction facing) {
            BlockPos pin = new BlockPos(alongX ? x0 + u : x0 + v, 0, alongX ? z0 + v : z0 + u);
            BoundingBox flat = p.box(p.origin(pin, facing), facing);
            if (flat.minX() < x0 || flat.maxX() > x1 || flat.minZ() < z0 || flat.maxZ() > z1) return null;
            for (Street t : streets) if (flat.intersects(t.x0 - 2, t.z0 - 2, t.x1 + 2, t.z1 + 2)) return null;
            for (Lot o : lots) if (o.box().intersects(flat.minX() - 1, flat.minZ() - 1, flat.maxX() + 1, flat.maxZ() + 1)) return null;
            Integer y = height(level, flat);
            if (y == null) return null;
            checks--;
            BlockPos origin = p.origin(pin.atY(y), facing);
            return BuildSite.problem(level, state, s, p, origin, facing, known).isEmpty() ? new Lot(UUID.randomUUID(), p, origin, facing) : null;
        }
    }

    /** Výška, v akej má budova na tomto mieste stáť (prvý blok nad zemou), alebo {@code null}, ak je tu príliš strmo. */
    static @Nullable Integer height(ServerLevel level, BoundingBox b) {
        int[] h = new int[25];
        for (int i = 0; i < 5; i++) for (int j = 0; j < 5; j++) {
            h[i * 5 + j] = WallService.ground(level, b.minX() + (b.maxX() - b.minX()) * i / 4, b.minZ() + (b.maxZ() - b.minZ()) * j / 4);
        }
        Arrays.sort(h);
        return h[24] - h[0] > BuildSite.MAX_CUT + BuildSite.MAX_FILL || h[24] - h[12] >= BuildSite.MAX_CUT || h[12] - h[0] > BuildSite.MAX_FILL ? null : h[12] + 1;
    }

    /** Hráč návrh schválil: zadajú sa stavby a ulice. Vráti počet zadaných stavieb. */
    public static int approve(ServerLevel level, Settlement s) {
        Draft d = s.draft;
        if (d == null) return 0;
        s.draft = null;
        int n = 0;
        for (Lot lot : d.lots) if (BuildSite.order(level, s, lot.plan, lot.origin, lot.facing).isEmpty()) n++;
        if (n == 0) return 0;
        if (s.roadStyle() != sk.realms.civilization.core.RoadStyle.OFF) for (Street t : d.streets) RoadService.draw(level, s, t.x0, t.z0, t.x1, t.z1);
        return n;
    }

    /** Vyhodí z návrhu jednu stavbu. */
    public static void drop(Settlement s, UUID lot) {
        Draft d = s.draft;
        if (d == null) return;
        List<Lot> left = d.lots.stream().filter(l -> !l.id.equals(lot)).toList();
        s.draft = left.isEmpty() ? null : new Draft(d.id, d.purpose, d.x0, d.z0, d.x1, d.z1, left, d.streets);
    }

    /** Miesto pre jednu budovu čo najbližšie k radnici (pre správcu stavieb). */
    public static @Nullable Lot spot(ServerLevel level, Settlement s, Blueprint plan) {
        CivilizationState state = CivilizationService.state(level.getServer());
        LongPredicate known = RoadService.known(s);
        List<BoundingBox> taken = state.sitesOf(s.id()).stream().map(Site::box).filter(java.util.Objects::nonNull).toList();
        Set<Long> roads = new java.util.HashSet<>();
        for (var r : s.roads()) for (var t : r.tiles) roads.add(RoadService.flat(t.pos()));
        BlockPos hall = s.hall();
        int tries = 60;
        for (int ring = 12; ring <= 2 * s.radius(); ring += 5) for (int k = 0; k < ring; k += 5) for (int side = 0; side < 4; side++) for (int sign : k == 0 ? new int[]{1} : new int[]{1, -1}) {
            Direction out = Direction.from2DDataValue(side);
            BlockPos pin = hall.relative(out, ring).relative(out.getClockWise(), k * sign);
            Direction facing = out.getOpposite();
            BoundingBox b = plan.box(plan.origin(pin.atY(0), facing), facing);
            if (!s.contains(new BlockPos(b.minX(), 0, b.minZ())) || !s.contains(new BlockPos(b.maxX(), 0, b.maxZ())) || !level.hasChunksAt(b.minX(), b.minZ(), b.maxX(), b.maxZ())) continue;
            if (taken.stream().anyMatch(o -> o.intersects(b.minX() - 4, b.minZ() - 4, b.maxX() + 4, b.maxZ() + 4))) continue;
            boolean road = false;
            for (int x = b.minX(); x <= b.maxX() && !road; x++) for (int z = b.minZ(); z <= b.maxZ() && !road; z++) road = roads.contains(BlockPos.asLong(x, 0, z));
            Integer y = road ? null : height(level, b);
            if (y == null) continue;
            BlockPos origin = plan.origin(pin.atY(y), facing);
            if (BuildSite.problem(level, state, s, plan, origin, facing, known).isEmpty()) return new Lot(UUID.randomUUID(), plan, origin, facing);
            if (--tries == 0) return null;
        }
        return null;
    }
}
