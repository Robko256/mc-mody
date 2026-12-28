package sk.realms.civilization.world;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Zone;
import sk.realms.civilization.core.ZoneUse;
import sk.realms.economy.content.Gesture;

/**
 * Čo človek pri práci práve robí (docs/civilization/40): roľník ide po riadku, okopáva, sadí, polieva a nosí úrodu, remeselník chodí
 * od skrine k stolu a k peci. Je to obraz práce; koľko sa vyrobí, počíta ďalej len {@link WorkService}. Beží len pri tele v načítanom svete.
 */
final class Chores {
    /**
     * Jeden úkon: kde stojí a na čo sa díva, čo drží cestou a čo pri práci, ako dlho a aký pohyb opakuje. {@code station} = pevné miesto
     * v budove, ktoré sa pri nedostupnosti vyradí.
     */
    record Task(BlockPos stand, BlockPos at, @Nullable Item carry, @Nullable Item tool, Gesture move, int ticks, @Nullable SoundEvent sound, float volume, boolean water, boolean station) {
    }

    private enum Spot { STORE, BENCH, HEAT }

    private record Station(BlockPos at, BlockPos stand, String block) {
    }

    /** Miesta v budove; znova sa hľadajú po čase, lebo hráč môže nábytok premiestniť. */
    private record Room(long until, Map<Spot, List<Station>> spots) {
    }

    private static final Map<UUID, Room> ROOMS = new HashMap<>();
    private static final int KEPT = 20 * 180;

    private Chores() {
    }

    static void reset() { ROOMS.clear(); }

    static boolean has(Blueprint.@Nullable Kind k) {
        return k != null && switch (k) {
            case ARENA, GUARDHOUSE, PALACE, HERBARY -> false;
            default -> k.job() != null;
        };
    }

    /** Ďalší úkon; {@code n} = koľký v poradí, {@code last} = predošlý. {@code null} = v budove nie je pri čom stáť. */
    static @Nullable Task next(ServerLevel level, Site x, CitizenEntity mob, int n, @Nullable Task last) {
        RandomSource r = mob.getRandom();
        int place = Math.max(0, indexOf(x, mob.citizenId()));
        if (x.kind() == Blueprint.Kind.FARM || x.kind() == Blueprint.Kind.FORESTER) {
            // Po deviatich úkonoch vonku zanesie, čo nazbieral, do budovy; každý inokedy, aby pole nikdy neostalo prázdne.
            int k = n + place * 3;
            if (k % 10 == 9) {
                Task home = room(level, x, r, Spot.STORE, x.kind() == Blueprint.Kind.FARM ? Items.WHEAT : Items.OAK_LOG);
                if (home != null) return home;
            }
            // Pole potrebuje viac rúk ako pastvina.
            List<Zone> zones = new ArrayList<>(x.workplace().zones);
            zones.removeIf(z -> z.use == ZoneUse.PASTURE && (place + k / 10) % 4 != 1 && x.workplace().zones.stream().anyMatch(o -> o.use.field()));
            if (!zones.isEmpty()) {
                Zone z = zones.get((place + k / 10) % zones.size());
                Task out = z.use == ZoneUse.PASTURE ? animal(level, z, r) : z.use.field() ? row(level, x, z, place, n, r) : tree(level, z, r);
                if (out != null) return out;
            }
        }
        Spot[] turn = {Spot.STORE, Spot.BENCH, Spot.HEAT, Spot.BENCH};
        for (int i = 0; i < turn.length; i++) {
            Task t = room(level, x, r, turn[(n + place + i) % turn.length], good(x.kind()));
            if (t != null && (last == null || !t.at.equals(last.at) || i == turn.length - 1)) return t;
        }
        return null;
    }

    private static int indexOf(Site x, UUID who) {
        for (int i = 0; i < x.workplace().staff.size(); i++) if (x.workplace().staff.get(i).id().equals(who)) return i;
        return 0;
    }

    // ------------------------------------------------------------------ vonku

    /** Pole: keď sa žne a sadí, stojí tam, kde sa naozaj robí; inak ide políčko po políčku svojím riadkom, okopáva a polieva. */
    private static @Nullable Task row(ServerLevel level, Site x, Zone z, int place, int n, RandomSource r) {
        if (z.soil == null || z.soil.isEmpty()) return null;
        boolean work = z.working && place == 0;
        int size = z.soil.size(), step = (int) (level.getGameTime() / 20 / 7 * 2);
        int i = work ? Math.min(z.cursor, size - 1) : Math.floorMod(place * size / Math.max(1, x.workplace().staff.size()) + step + r.nextInt(2), size);
        BlockPos soil = z.soil.get(i), at = soil.above();
        BlockState crop = level.getBlockState(at);
        if (!level.isLoaded(at)) return null;
        // Stojí vedľa rastliny, ktorej sa venuje, tvárou k nej.
        BlockPos stand = at;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p = at.relative(d);
            if (z.contains(p.getX(), p.getZ()) && level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) {
                stand = p;
                if (r.nextInt(3) == 0) break;
            }
        }
        boolean ripe = crop.getBlock() instanceof CropBlock c && c.isMaxAge(crop);
        if (ripe) return new Task(stand, at, Items.IRON_HOE, Items.IRON_HOE, Gesture.HOE, 70, SoundEvents.CROP_BREAK, .5F, false, false);
        return switch (z.working ? n % 2 : n % 4) {
            case 1 -> new Task(stand, at, z.use.product(), z.use.product(), Gesture.BEND, 60, SoundEvents.CROP_PLANTED, .5F, false, false);
            case 3 -> new Task(stand, at, Items.WATER_BUCKET, Items.WATER_BUCKET, Gesture.POUR, 46, SoundEvents.BUCKET_EMPTY, .25F, true, false);
            default -> new Task(stand, at, Items.IRON_HOE, Items.IRON_HOE, Gesture.HOE, 80, SoundEvents.HOE_TILL, .35F, false, false);
        };
    }

    /** Pastvina: dôjde k zvieraťu a nakŕmi ho. */
    private static @Nullable Task animal(ServerLevel level, Zone z, RandomSource r) {
        BlockPos c = z.center(0);
        int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ());
        List<Animal> all = level.getEntitiesOfClass(Animal.class, new AABB(z.x0, y - 6, z.z0, z.x1 + 1, y + 6, z.z1 + 1));
        if (all.isEmpty()) return null;
        Animal a = all.get(r.nextInt(all.size()));
        a.getNavigation().stop();
        BlockPos at = a.blockPosition();
        for (Direction d : Direction.Plane.HORIZONTAL) if (open(level, at.relative(d))) return new Task(at.relative(d), at, Items.WHEAT, Items.WHEAT, Gesture.BEND, 60, null, 0, false, false);
        return null;
    }

    /** Les: vzrastlý strom rúbe, k mladému sa zohne. */
    private static @Nullable Task tree(ServerLevel level, Zone z, RandomSource r) {
        for (int i = 0; i < 6 && !z.trees.isEmpty(); i++) {
            Zone.Tree t = z.trees.get(r.nextInt(z.trees.size()));
            if (!level.isLoaded(t.at)) return null;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos p = t.at.relative(d);
                if (!open(level, p)) continue;
                return t.shown == 2 ? new Task(p, t.at.above(), Items.IRON_AXE, Items.IRON_AXE, Gesture.HAMMER, 120, SoundEvents.WOOD_HIT, .6F, false, false)
                        : new Task(p, t.at, Items.WATER_BUCKET, Items.WATER_BUCKET, Gesture.POUR, 46, SoundEvents.BUCKET_EMPTY, .25F, true, false);
            }
        }
        return null;
    }

    private static boolean open(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty() && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP);
    }

    // ------------------------------------------------------------------ v budove

    /** Čo nosí medzi skriňou a stolom. */
    private static @Nullable Item good(Blueprint.Kind k) {
        return switch (k) {
            case KITCHEN -> Items.BEETROOT_SOUP;
            case BAKERY -> Items.BREAD;
            case SMITHY -> Items.IRON_INGOT;
            case SAWMILL -> Items.OAK_PLANKS;
            case MASONRY -> Items.STONE_BRICKS;
            case MINE -> Items.RAW_IRON;
            case SCHOOL, ACADEMY, CHURCH -> Items.BOOK;
            case OFFICE, BUILDER, TREASURY -> Items.PAPER;
            case INFIRMARY -> Items.HONEY_BOTTLE;
            case PORT -> Items.COD;
            case SHIPYARD -> Items.OAK_PLANKS;
            case MARKET, WAREHOUSE -> Items.BARREL;
            case BREWERY, TAVERN -> sk.realms.civilization.content.CivContent.BEER.get();
            case FARM -> Items.HAY_BLOCK;
            case FORESTER -> Items.OAK_LOG;
            default -> null;
        };
    }

    private static @Nullable Task room(ServerLevel level, Site x, RandomSource r, Spot kind, @Nullable Item carry) {
        List<Station> all = stations(level, x).get(kind);
        if (all == null || all.isEmpty()) return null;
        Station s = all.get(r.nextInt(all.size()));
        String b = s.block;
        if (kind == Spot.STORE) return new Task(s.stand, s.at, carry, carry, b.contains("shelf") ? Gesture.PULL : Gesture.BEND, 50, b.contains("shelf") ? SoundEvents.BOOK_PAGE_TURN : SoundEvents.BARREL_OPEN, .25F, false, true);
        if (kind == Spot.HEAT) return new Task(s.stand, s.at, carry, x.kind() == Blueprint.Kind.SMITHY ? Items.IRON_INGOT : Items.STICK, Gesture.STIR, 100, SoundEvents.CAMPFIRE_CRACKLE, .6F, false, true);
        if (b.contains("anvil") || b.contains("smithing") || x.kind() == Blueprint.Kind.SMITHY) return new Task(s.stand, s.at, Items.IRON_INGOT, Items.MACE, Gesture.HAMMER, 120, SoundEvents.ANVIL_PLACE, .12F, false, true);
        if (b.contains("mason") || b.contains("stonecutter") || x.kind() == Blueprint.Kind.MINE) return new Task(s.stand, s.at, carry, Items.IRON_PICKAXE, Gesture.HAMMER, 120, SoundEvents.STONE_HIT, .6F, false, true);
        if (b.startsWith("saw") || b.contains("ship_table") || b.contains("crafting") || x.kind() == Blueprint.Kind.SAWMILL || x.kind() == Blueprint.Kind.SHIPYARD || x.kind() == Blueprint.Kind.FORESTER)
            return new Task(s.stand, s.at, carry, Items.IRON_AXE, Gesture.HAMMER, 120, SoundEvents.WOOD_HIT, .6F, false, true);
        return switch (x.kind()) {
            case SCHOOL, CHURCH, ACADEMY -> new Task(s.stand, s.at, carry, Items.BOOK, Gesture.TALK, 140, null, 0, false, true);
            case MARKET, TAVERN -> new Task(s.stand, s.at, carry, null, r.nextBoolean() ? Gesture.WIPE : Gesture.TALK, 90, null, 0, false, true);
            case OFFICE, BUILDER, TREASURY, PORT -> new Task(s.stand, s.at, carry, Items.FEATHER, Gesture.WRITE, 120, SoundEvents.BOOK_PAGE_TURN, .3F, false, true);
            case KITCHEN, BAKERY, BREWERY, INFIRMARY -> new Task(s.stand, s.at, carry, null, Gesture.KNEAD, 100, null, 0, false, true);
            default -> new Task(s.stand, s.at, carry, null, Gesture.WIPE, 90, null, 0, false, true);
        };
    }

    /** Kam sa nedá dôjsť, tam už nikto z budovy nepôjde. */
    static void drop(Site x, Task t) {
        Room room = ROOMS.get(x.id());
        if (room != null) for (List<Station> l : room.spots.values()) l.removeIf(s -> s.at.equals(t.at));
    }

    private static @Nullable Spot kind(String b) {
        if (b.contains("wall_") || b.startsWith("town_") || b.startsWith("city_")) return null;
        for (String k : new String[] {"furnace", "smoker", "campfire", "forge", "oven", "stove", "vat", "cauldron"}) if (b.contains(k)) return Spot.HEAT;
        for (String k : new String[] {"barrel", "chest", "wardrobe", "granary", "cabinet", "bookshelf", "shelf", "crate"}) if (b.contains(k)) return Spot.STORE;
        for (String k : new String[] {"anvil", "table", "bench", "sawhorse", "stonecutter", "counter", "desk", "lectern", "altar", "stall", "tap", "composter", "ore_board"}) if (b.contains(k) && !b.contains("oak_bench") && !b.contains("street_bench")) return Spot.BENCH;
        return null;
    }

    private static final Map<net.minecraft.world.level.block.Block, Boolean> FURNITURE = new java.util.concurrent.ConcurrentHashMap<>();

    /** Kus, po ktorom sa nechodí. */
    static boolean furniture(BlockState b) { return FURNITURE.computeIfAbsent(b.getBlock(), k -> kind(BuiltInRegistries.BLOCK.getKey(k).getPath()) != null); }

    private static Map<Spot, List<Station>> stations(ServerLevel level, Site x) {
        long now = level.getGameTime();
        Room room = ROOMS.get(x.id());
        if (room != null && room.until > now) return room.spots;
        Map<Spot, List<Station>> out = new EnumMap<>(Spot.class);
        for (Spot s : Spot.values()) out.put(s, new ArrayList<>());
        var box = x.box();
        BlockPos desk = x.desk();
        if (box != null) for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (!level.isLoaded(p)) continue;
            BlockState b = level.getBlockState(p);
            if (b.isAir()) continue;
            // Len poschodie, na ktorom má človek pult; po rebríkoch sa pri práci nebehá.
            if (desk != null && Math.abs(p.getY() - desk.getY()) > 1) continue;
            String id = BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath();
            Spot s = kind(id);
            if (s == null) continue;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos to = p.relative(d);
                // Polica na stene: človek stojí pod ňou. Na pult, stôl ani na schodík pri stene sa pri práci nelezie.
                if (!open(level, to)) to = to.below();
                if (!box.isInside(to) || desk != null && to.getY() > desk.getY() || !open(level, to) || furniture(level.getBlockState(to.below()))) continue;
                out.get(s).add(new Station(p.immutable(), to, id));
                break;
            }
        }
        ROOMS.put(x.id(), new Room(now + KEPT, out));
        return out;
    }
}
