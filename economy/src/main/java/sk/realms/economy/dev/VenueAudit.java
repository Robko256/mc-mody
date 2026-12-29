package sk.realms.economy.dev;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import sk.realms.economy.content.Fittings;
import sk.realms.economy.world.VenueData;
import sk.realms.economy.world.VenuePlan;
import sk.realms.economy.world.VenueWalk;

/** Kontrola postavenej budovy podniku po skutočných tvaroch blokov: kam sa dá dôjsť, čo je tmavé, čo visí vo vzduchu a či má dvere. */
public final class VenueAudit {
    /** Miesta v súradniciach plánu; {@code views} = kde stojí kamera na každom poschodí, {@code closed} = najväčší nedostupný priestor. */
    public record Report(String id, List<String> clerks, List<String> rooms, List<BlockPos> dark, List<String> floating, boolean open, List<String> furniture, List<BlockPos> views, int closed) {
        /** Budova sa nedá používať: nedostupný zamestnanec, zavreté celé poschodie, chýbajúce dvere alebo niečo visí vo vzduchu (kúty a veže pod 40 miest nevadia). */
        public boolean broken() { return !clerks.isEmpty() || closed >= 40 || !floating.isEmpty() || open; }

        @Override
        public String toString() {
            return id + "\n  nedostupní zamestnanci: " + clerks + "\n  nedostupné miestnosti: " + rooms + "\n  tma: " + dark.size() + " " + dark.stream().limit(12).map(VenueAudit::at).toList()
                    + "\n  visí: " + floating + "\n  bez dverí: " + open + "\n  nedostupné zariadenie: " + furniture;
        }
    }

    private VenueAudit() {
    }

    static String at(BlockPos p) { return p.getX() + "," + p.getY() + "," + p.getZ(); }

    /** Budova musí hľadieť na juh, aby miesta v správe boli súradnice plánu. */
    public static Report run(ServerLevel level, VenueData.Site s) {
        VenuePlan plan = VenuePlan.get(s.venue);
        VenueWalk walk = new VenueWalk(level, s, true, true), shut = new VenueWalk(level, s, true, false);
        BoundingBox lot = s.lot();
        Set<BlockPos> inside = new HashSet<>();
        for (BlockPos q : BlockPos.betweenClosed(lot.minX(), s.origin.getY(), lot.minZ(), lot.maxX(), lot.maxY(), lot.maxZ())) if (indoor(level, lot, q) && walk.standable(q)) inside.add(q.immutable());

        List<String> clerks = new ArrayList<>();
        for (VenuePlan.Clerk c : plan.clerks) {
            Vec3 at = VenuePlan.point(s.origin, s.facing, c.at());
            BlockPos b = BlockPos.containing(at);
            boolean near = false;
            for (BlockPos q : BlockPos.betweenClosed(b.offset(-3, -1, -3), b.offset(3, 1, 3))) near |= walk.reaches(q);
            if (!near) clerks.add(at(b.subtract(s.origin)));
        }

        List<String> rooms = new ArrayList<>();
        int big = 0;
        Set<BlockPos> todo = new HashSet<>(inside);
        todo.removeIf(q -> walk.reaches(q) || !level.getBlockState(q).getCollisionShape(level, q).isEmpty() || Fittings.of(level.getBlockState(q.below())) != null);
        while (!todo.isEmpty()) {
            Set<BlockPos> room = flood(todo, todo.iterator().next(), 1);
            // Prázdna povala bez okna, svetla a zariadenia nie je miestnosť, len priestor pod strechou.
            if (room.stream().noneMatch(q -> used(level, q))) continue;
            big = Math.max(big, room.size());
            if (room.size() >= 6) rooms.add(at(room.iterator().next().subtract(s.origin)) + " (" + room.size() + ") prekáža: " + walk.obstacles(room).stream()
                    .map(q -> at(q.subtract(s.origin)) + " " + BuiltInRegistries.BLOCK.getKey(level.getBlockState(q).getBlock()).getPath()).toList());
        }
        List<BlockPos> dark = inside.stream().filter(q -> walk.reaches(q) && level.getBrightness(LightLayer.BLOCK, q) == 0).map(q -> q.subtract(s.origin)).sorted().toList();

        Set<BlockPos> blocks = new HashSet<>();
        for (BlockPos p : plan.pos) if (!level.getBlockState(s.origin.offset(p)).isAir() && !level.getBlockState(s.origin.offset(p)).is(net.minecraft.world.level.block.Blocks.LIGHT)) blocks.add(p);
        List<String> floating = new ArrayList<>();
        while (!blocks.isEmpty()) {
            Set<BlockPos> part = flood(blocks, blocks.iterator().next(), 2);
            if (part.stream().noneMatch(p -> p.getY() <= 0)) floating.add(at(part.iterator().next()) + " (" + part.size() + ")");
        }

        List<String> furniture = new ArrayList<>();
        for (BlockPos p : plan.pos) {
            BlockPos w = s.origin.offset(p);
            BlockState b = level.getBlockState(w);
            Fittings.Kind kind = Fittings.of(b);
            String name = BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath();
            boolean part = plan.info.parts().containsKey(name);
            if (!part && (kind == null || kind == Fittings.Kind.LAMP || kind == Fittings.Kind.FIRE)) continue;
            boolean near = false;
            for (BlockPos q : BlockPos.betweenClosed(w.offset(-3, -3, -3), w.offset(3, 1, 3))) near |= walk.reaches(q);
            if (!near) furniture.add((part ? name : kind) + " " + at(p));
        }

        TreeMap<Integer, List<BlockPos>> floors = new TreeMap<>();
        for (BlockPos q : inside) if (walk.reaches(q)) floors.computeIfAbsent(q.getY(), k -> new ArrayList<>()).add(q);
        List<BlockPos> views = new ArrayList<>();
        int last = Integer.MIN_VALUE;
        for (var e : floors.entrySet()) {
            if (e.getValue().size() < 12 || e.getKey() - last < 3) continue;
            last = e.getKey();
            views.add(best(level, e.getValue()).subtract(s.origin));
        }
        double low = plan.clerks.stream().mapToDouble(c -> c.at().y).min().orElse(1) + s.origin.getY() - .01;
        boolean open = inside.stream().filter(q -> q.getY() >= low && shut.reaches(q)).count() > 25;
        return new Report(s.venue, clerks, rooms, dark, floating, open, furniture, views, big);
    }

    /** Stojí pri tomto mieste okno, dvere, svetlo alebo zariadenie? */
    private static boolean used(ServerLevel level, BlockPos c) {
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-1, 0, -1), c.offset(1, 2, 1))) {
            BlockState b = level.getBlockState(q);
            String name = BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath();
            if (Fittings.of(b) != null || b.getLightEmission(level, q) > 0 || List.of("glass", "door", "casement", "town_window", "korun_window", "korun_shopfront", "glazing", "chair", "table", "bed", "barrel", "chest").stream().anyMatch(name::contains) && !name.contains("trapdoor")) return true;
        }
        return false;
    }

    /** Vnútri = strecha nad hlavou a steny aspoň na troch stranách. */
    private static boolean indoor(ServerLevel level, BoundingBox lot, BlockPos q) {
        // Strecha z blokov, nie zo svetla: to sa po stavbe dopočíta až neskôr a výsledok by závisel od rýchlosti stroja. Sklo je obloha.
        boolean roof = false;
        for (BlockPos.MutableBlockPos p = q.above().mutable(); !roof && p.getY() <= lot.maxY(); p.move(Direction.UP)) {
            BlockState b = level.getBlockState(p);
            roof = !b.propagatesSkylightDown() || b.useShapeForLightOcclusion();
        }
        if (!roof) return false;
        int walls = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos.MutableBlockPos p = q.above().mutable();
            while (lot.isInside(p) && level.getBlockState(p).isAir()) p.move(d);
            if (lot.isInside(p)) walls++;
        }
        return walls >= 4;
    }

    /** Vyberie z {@code from} súvislý celok (dosah 1 = kroky so schodom, 2 = dotyk hranou či rohom). */
    private static Set<BlockPos> flood(Set<BlockPos> from, BlockPos first, int reach) {
        Set<BlockPos> out = new HashSet<>(Set.of(first));
        ArrayDeque<BlockPos> q = new ArrayDeque<>(List.of(first));
        from.remove(first);
        while (!q.isEmpty()) {
            BlockPos c = q.poll();
            for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                if (reach == 1 && x != 0 && z != 0) continue;
                BlockPos n = c.offset(x, y, z);
                if (!from.remove(n)) continue;
                out.add(n);
                q.add(n);
            }
        }
        return out;
    }

    /** Bunka, z ktorej je na poschodí najďalej vidieť v jednom smere (kamera sa potom pozrie tam). */
    private static BlockPos best(ServerLevel level, List<BlockPos> cells) {
        BlockPos best = cells.getFirst();
        double top = -1;
        for (BlockPos c : cells) {
            double sum = 0;
            for (float yaw = 0; yaw < 360; yaw += 30) sum = Math.max(sum, seen(level, c, yaw - 30) + 1.5 * seen(level, c, yaw) + seen(level, c, yaw + 30));
            if (sum > top) {
                top = sum;
                best = c;
            }
        }
        return best;
    }

    /** Smer, ktorým je z bunky najviac vidieť. */
    public static float yaw(ServerLevel level, BlockPos c) {
        float best = 0;
        double top = -1;
        for (float yaw = 0; yaw < 360; yaw += 15) {
            double v = seen(level, c, yaw - 30) + 1.5 * seen(level, c, yaw) + seen(level, c, yaw + 30);
            if (v > top) {
                top = v;
                best = yaw;
            }
        }
        return best;
    }

    private static double seen(ServerLevel level, BlockPos c, float yaw) {
        Vec3 d = Vec3.directionFromRotation(0, yaw), p = Vec3.atCenterOf(c).add(0, 1, 0);
        for (int i = 1; i <= 40; i++) {
            BlockPos q = BlockPos.containing(p.add(d.scale(i * .5)));
            if (!level.getBlockState(q).isAir() || level.canSeeSky(q)) return i * .5;
        }
        return 20;
    }
}
