package sk.realms.elite.astral;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.core.Order;
import sk.realms.elite.world.EliteSavedData;
import sk.realms.elite.world.EliteService;

/**
 * Dom zakladateľa vo svete ľudí (kreslí ho tools/art/elite/astral/home.py): postaví sa sám pred zakladateľom, priečelím k nemu.
 * Pôvodný terén sa pred stavbou odloží a pri zbúraní sa vráti. Cudzí hráč v dome nič neotvorí ani nerozbije.
 */
public final class ManorService {
    /** Pozemok v súradniciach plánu: stred domu [0, G, 0], bránka na +z. */
    private static final int G = 100, X = 25, Z0 = -14, Z1 = 30, LOW = G - 9, HIGH = G + 45;
    private static final Identifier SITE = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "manor_site");
    /** Najväčší rozdiel výšok, ktorý základ domu vyrovná. */
    private static final int SLOPE = 10;

    public enum Refusal { NONE, NOT_FOUNDER, WORLD, FAR, STEEP, OCCUPIED, BUSY, FAILED }

    private ManorService() { }

    static void register(IEventBus bus) {
        bus.addListener(BreakBlockEvent.class, e -> {
            if (e.getPlayer() instanceof ServerPlayer sp && foreign(sp, e.getPos())) e.setCanceled(true);
        });
        bus.addListener(BlockEvent.EntityPlaceEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && foreign(sp, e.getPos())) e.setCanceled(true);
        });
        bus.addListener(PlayerInteractEvent.RightClickBlock.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer sp) || !foreign(sp, e.getPos())) return;
            e.setCanceled(true);
            sp.sendOverlayMessage(Component.translatable("realms_elite.manor.locked"));
        });
        bus.addListener(ExplosionEvent.Detonate.class, e -> {
            if (!(e.getLevel() instanceof ServerLevel level)) return;
            Order.Manor m = EliteService.order(level.getServer()).manor;
            if (m != null) e.getAffectedBlocks().removeIf(p -> holds(m, level, p));
        });
    }

    private static Rotation turn(Order.Manor m) { return Rotation.values()[Math.floorMod(m.turn, 4)]; }

    private static BlockPos at(Order.Manor m, int x, int y, int z) { return new BlockPos(x, y - G, z).rotate(turn(m)).offset(m.x, m.y, m.z); }

    /** Základ siaha najviac po dno sveta. */
    private static int low(Level level, Order.Manor m) { return Math.max(LOW, level.getMinY() - m.y + G); }

    private static boolean holds(Order.Manor m, Level level, BlockPos p) {
        if (!level.dimension().identifier().toString().equals(m.level)) return false;
        BlockPos in = p.subtract(new Vec3i(m.x, m.y, m.z)).rotate(turn(m) == Rotation.CLOCKWISE_90 ? Rotation.COUNTERCLOCKWISE_90 : turn(m) == Rotation.COUNTERCLOCKWISE_90 ? Rotation.CLOCKWISE_90 : turn(m));
        return Math.abs(in.getX()) <= X && in.getZ() >= Z0 && in.getZ() <= Z1 && in.getY() >= LOW - G && in.getY() <= HIGH - G;
    }

    /** Dom patrí len zakladateľovi; počas stavby naň nesiaha ani on. */
    private static boolean foreign(ServerPlayer sp, BlockPos p) {
        Order.Manor m = EliteService.order(sp.level().getServer()).manor;
        return m != null && (m.layer >= 0 || !EliteService.founder(sp)) && holds(m, sp.level(), p);
    }

    /** Kam sa vráti ten, kto prešiel bránou v podkroví: krok pred ňu, nie do nej. */
    static double @Nullable [] beforeGate(ServerPlayer sp) {
        Order.Manor m = EliteService.order(sp.level().getServer()).manor;
        if (m == null || m.layer >= 0 || !holds(m, sp.level(), sp.blockPosition())) return null;
        BlockPos p = at(m, 0, G + 15, 0);
        return new double[] {p.getX() + 0.5, p.getY(), p.getZ() + 0.5, turn(m).rotate(Direction.SOUTH).toYRot()};
    }

    /** Postaví dom pred zakladateľom, alebo ten, čo stojí, zbúra a vráti pôvodný terén. */
    public static Refusal toggle(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        if (!EliteService.founder(sp)) return Refusal.NOT_FOUNDER;
        Order.Manor m = EliteService.order(server).manor;
        return m == null ? build(sp) : m.layer >= 0 ? Refusal.BUSY : raze(server, m);
    }

    private static Refusal build(ServerPlayer sp) {
        ServerLevel level = sp.level();
        MinecraftServer server = level.getServer();
        if (AstralService.inside(sp) || level.dimensionType().hasCeiling()) return Refusal.WORLD;
        Direction look = sp.getDirection();
        Order.Manor m = new Order.Manor();
        m.level = level.dimension().identifier().toString();
        for (Rotation r : Rotation.values()) if (r.rotate(Direction.SOUTH) == look.getOpposite()) m.turn = r.ordinal();
        BlockPos center = sp.blockPosition().relative(look, Z1 + 3);
        m.x = center.getX();
        m.z = center.getZ();
        int[] heights = new int[13 * 12];
        int n = 0;
        for (int i = 0; i < 13; i++) for (int k = 0; k < 12; k++) {
            BlockPos p = at(m, -X + i * 50 / 12, G, Z0 + k * 44 / 11);
            if (!level.isLoaded(p)) return Refusal.FAR;
            heights[n++] = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()) - 1;
        }
        Arrays.sort(heights);
        // Okraj krajných 5 % (strom, jama) o výške nerozhoduje.
        if (heights[n - 1 - n / 20] - heights[n / 20] > SLOPE) return Refusal.STEEP;
        m.y = heights[n / 2];
        if (m.y <= level.getMinY() || m.y + HIGH - G > level.getMaxY()) return Refusal.STEEP;
        BlockPos a = at(m, -X, low(level, m), Z0), b = at(m, X, HIGH, Z1);
        BlockPos min = BlockPos.min(a, b), max = BlockPos.max(a, b);
        // Truhla, posteľ či register znamenajú, že tu už niekto niečo má.
        if (!entities(level, min, max).isEmpty()) return Refusal.OCCUPIED;
        StructureTemplateManager templates = server.getStructureManager();
        StructureTemplate site = templates.getOrCreate(SITE);
        site.fillFromWorld(level, min, max.subtract(min).offset(1, 1, 1), false, List.of());
        if (!templates.save(SITE)) return Refusal.FAILED;
        EliteService.order(server).manor = m;
        EliteSavedData.get(server).setDirty();
        return Refusal.NONE;
    }

    private static List<BlockEntity> entities(ServerLevel level, BlockPos min, BlockPos max) {
        List<BlockEntity> out = new ArrayList<>();
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++) for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++)
            for (var e : level.getChunk(cx, cz).getBlockEntities().entrySet()) {
                BlockPos p = e.getKey();
                if (p.getX() >= min.getX() && p.getX() <= max.getX() && p.getY() >= min.getY() && p.getY() <= max.getY() && p.getZ() >= min.getZ() && p.getZ() <= max.getZ()) out.add(e.getValue());
            }
        return out;
    }

    private static Refusal raze(MinecraftServer server, Order.Manor m) {
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(m.level)));
        StructureTemplate site = server.getStructureManager().get(SITE).orElse(null);
        if (level == null || site == null) return Refusal.FAILED;
        BlockPos a = at(m, -X, low(level, m), Z0), b = at(m, X, HIGH, Z1), min = BlockPos.min(a, b), max = BlockPos.max(a, b);
        if (!level.isLoaded(min) || !level.isLoaded(max) || !level.isLoaded(at(m, 0, G, 0))) return Refusal.FAR;
        // Čo si zakladateľ v dome odložil, vypadne na zem.
        for (BlockEntity e : entities(level, min, max)) if (e instanceof Container c) {
            Containers.dropContents(level, e.getBlockPos().atY(m.y + 1), c);
            c.clearContent();
        }
        site.placeInWorld(level, min, min, new StructurePlaceSettings().setKnownShape(true).setLiquidSettings(net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings.IGNORE_WATERLOGGING), level.getRandom(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        EliteService.order(server).manor = null;
        EliteSavedData.get(server).setDirty();
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ kovaná brána na ulicu a stará výplň portálu

    /** Bližšie než {@link #OPENS} sa brána zakladateľovi otvorí, ďalej než {@link #CLOSES} sa za ním zavrie. */
    private static final int OPENS = 7, CLOSES = 10, FRAMES = 3, STEP = 4;
    /** Kde stoja krídla: zatvorené, v polovici, otvorené; {@code x} od osi, {@code z}, výška. Pravé krídlo je zrkadlové. */
    private static final int[][][] LEAF = {{{3, Z1, 5}, {2, Z1, 5}, {1, Z1, 4}, {0, Z1, 4}}, {{3, Z1 - 1, 5}, {2, Z1 - 2, 5}, {1, Z1 - 3, 4}}, {{4, Z1 - 1, 5}, {4, Z1 - 2, 5}, {4, Z1 - 3, 4}}};
    /** Kde práve je; −1 = treba zistiť zo sveta. */
    private static int leaf = -1;
    private static boolean checked;

    static void reset() {
        leaf = -1;
        checked = false;
    }

    /** Je brána na ulicu otvorená? */
    public static boolean open() { return leaf == FRAMES - 1; }

    private static void street(MinecraftServer server, Order.Manor m) {
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(m.level)));
        if (level == null) return;
        if (!checked && level.isLoaded(at(m, 0, G + 15, -1))) {
            checked = true;
            // Domy postavené predtým, než sa výplň vedela otočiť.
            BlockState right = AstralContent.GATE.get().defaultBlockState().rotate(level, at(m, 0, G + 15, -1), turn(m));
            for (int x = -1; x <= 1; x++) for (int y = 0; y < 5; y++) {
                BlockPos p = at(m, x, G + 15 + y, -1);
                if (level.getBlockState(p).is(AstralContent.GATE) && level.getBlockState(p) != right) level.setBlock(p, right, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        if (server.getTickCount() % STEP != 0) return;
        BlockPos middle = at(m, 0, G + 1, Z1);
        if (!level.isLoaded(middle) || !level.isLoaded(at(m, 4, G + 1, Z1 - 3)) || !level.isLoaded(at(m, -4, G + 1, Z1 - 3))) return;
        if (leaf < 0) leaf = level.getBlockState(at(m, 4, G + 1, Z1 - 1)).is(Blocks.IRON_BARS) ? FRAMES - 1 : 0;
        UUID founder = EliteService.order(server).founder();
        ServerPlayer sp = founder == null ? null : server.getPlayerList().getPlayer(founder);
        double far = sp == null || sp.level() != level ? Double.MAX_VALUE : Math.sqrt(sp.blockPosition().distSqr(middle));
        int next = far <= OPENS ? Math.min(leaf + 1, FRAMES - 1) : far >= CLOSES ? Math.max(leaf - 1, 0) : leaf;
        if (next == leaf) return;
        if (next == 0 && !level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(middle).inflate(3.5, 2, 3.5)).isEmpty()) return;
        leaf(level, m, leaf, false);
        if (leaf == 0 || next == 0) level.playSound(null, middle, next == 0 ? net.minecraft.sounds.SoundEvents.IRON_DOOR_CLOSE : net.minecraft.sounds.SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1, 0.6F);
        leaf = next;
        leaf(level, m, leaf, true);
    }

    private static void leaf(ServerLevel level, Order.Manor m, int frame, boolean put) {
        List<BlockPos> cells = new ArrayList<>();
        for (int[] c : LEAF[frame]) for (int side = -1; side <= 1; side += 2) for (int y = 1; y <= c[2]; y++) {
            BlockPos p = at(m, side * c[0], G + y, c[1]);
            BlockState now = level.getBlockState(p);
            if (put ? !now.isAir() : !now.is(Blocks.IRON_BARS)) continue;
            level.setBlock(p, (put ? Blocks.IRON_BARS : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
            cells.add(p);
        }
        if (put) for (BlockPos p : cells) level.setBlock(p, Block.updateFromNeighbourShapes(level.getBlockState(p), level, p), Block.UPDATE_CLIENTS);
    }

    /** Jedna vrstva za tik: najprv kocky zdola nahor, potom sa ploty, sklá a schody napoja na susedov. */
    static void tick(MinecraftServer server) {
        Order.Manor m = EliteService.order(server).manor;
        if (m == null) return;
        if (m.layer < 0) {
            street(server, m);
            return;
        }
        reset();
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(m.level)));
        if (level == null || !level.isLoaded(at(m, -X, G, Z0)) || !level.isLoaded(at(m, X, G, Z1)) || !level.isLoaded(at(m, X, G, Z0)) || !level.isLoaded(at(m, -X, G, Z1))) return;
        int layers = HIGH - LOW + 1;
        boolean join = m.layer >= layers;
        int y = LOW + m.layer % layers;
        if (m.y + y - G < level.getMinY()) {
            m.layer++;
            return;
        }
        AstralGenerator.Island plan = AstralGenerator.Island.get("manor");
        Rotation turn = turn(m);
        for (int cx = -X >> 4; cx <= X >> 4; cx++) for (int cz = Z0 >> 4; cz <= Z1 >> 4; cz++) {
            byte[] data = plan.chunk(cx, cz);
            for (int i = 0; i < 256; i++) {
                int x = cx * 16 + (i & 15), z = cz * 16 + (i >> 4);
                if (Math.abs(x) > X || z < Z0 || z > Z1) continue;
                BlockPos p = at(m, x, y, z);
                if (join) {
                    BlockState s = level.getBlockState(p);
                    if (s.getBlock() instanceof WallBlock || s.getBlock() instanceof CrossCollisionBlock || s.getBlock() instanceof StairBlock)
                        level.setBlock(p, Block.updateFromNeighbourShapes(s, level, p), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    continue;
                }
                int n = 2 * ((y - plan.minY()) * 256 + i);
                BlockState s = plan.palette()[data == null ? 0 : (data[n] & 255) << 8 | data[n + 1] & 255];
                // Pod zemou prázdne miesto plánu terén nemení, nad zemou pozemok vyčistí.
                if (s.isAir() && y <= G) continue;
                level.setBlock(p, s.isAir() ? Blocks.AIR.defaultBlockState() : s.rotate(level, p, turn), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        if (!join && m.layer % 4 == 0) level.playSound(null, at(m, 0, y, 12), net.minecraft.sounds.SoundEvents.DEEPSLATE_BRICKS_PLACE, SoundSource.BLOCKS, 2, 0.8F);
        if (++m.layer >= 2 * layers) m.layer = -1;
        EliteSavedData.get(server).setDirty();
    }
}
