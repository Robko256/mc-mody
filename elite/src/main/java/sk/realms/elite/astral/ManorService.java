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
import sk.realms.elite.home.HomeNetwork;
import sk.realms.elite.home.HomeService;
import sk.realms.elite.world.EliteSavedData;
import sk.realms.elite.world.EliteService;

/**
 * Dom zakladateľa vo svete ľudí (kreslí ho tools/art/elite/astral/home.py): postaví sa sám pred zakladateľom, priečelím k nemu.
 * Pôvodný terén sa pred stavbou odloží a pri zbúraní sa vráti. Cudzí hráč v dome nič neotvorí ani nerozbije.
 */
public final class ManorService {
    private static final int G = 100;

    /**
     * Pozemok v súradniciach plánu: stred domu [0, 0], bránka na +z, {@code ref} = výška, ktorá si sadne na terén.
     * Dom na kopci (1) nahradil prvý dom (0); ten v starých svetoch ostáva stáť a dá sa zbúrať.
     */
    private record Plot(String plan, int x, int z0, int z1, int ref, int low, int high, int slope) {
        private static final Plot[] ALL = {new Plot("manor", 25, -14, 30, G, G - 9, G + 45, 10), new Plot("dom", 44, -36, 64, G - 12, G - 21, G + 45, 18)};

        static Plot of(Order.Manor m) { return ALL[Math.clamp(m.plan, 0, 1)]; }
    }

    /** Podlaha tajnej komnaty v streche a krok pred portálom. */
    private static final int ATTIC = G + 15, GATE_X = -5;
    private static final Identifier SITE = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "manor_site");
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

    private static BlockPos at(Order.Manor m, int x, int y, int z) { return new BlockPos(x, y - Plot.of(m).ref, z).rotate(turn(m)).offset(m.x, m.y, m.z); }

    /** Základ siaha najviac po dno sveta. */
    private static int low(Level level, Order.Manor m) { return Math.max(Plot.of(m).low, level.getMinY() - m.y + Plot.of(m).ref); }

    private static boolean holds(Order.Manor m, Level level, BlockPos p) {
        if (!level.dimension().identifier().toString().equals(m.level)) return false;
        BlockPos in = p.subtract(new Vec3i(m.x, m.y, m.z)).rotate(turn(m) == Rotation.CLOCKWISE_90 ? Rotation.COUNTERCLOCKWISE_90 : turn(m) == Rotation.COUNTERCLOCKWISE_90 ? Rotation.CLOCKWISE_90 : turn(m));
        Plot q = Plot.of(m);
        return Math.abs(in.getX()) <= q.x && in.getZ() >= q.z0 && in.getZ() <= q.z1 && in.getY() >= q.low - q.ref && in.getY() <= q.high - q.ref;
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
        boolean hill = m.plan > 0;
        BlockPos p = hill ? at(m, GATE_X, ATTIC, 0) : at(m, 0, G + 15, 0);
        return new double[] {p.getX() + 0.5, p.getY(), p.getZ() + 0.5, turn(m).rotate(hill ? Direction.EAST : Direction.SOUTH).toYRot()};
    }

    /** Postaví dom pred zakladateľom, alebo ten, čo stojí, zbúra a vráti pôvodný terén. */
    public static Refusal toggle(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        if (!EliteService.founder(sp)) return Refusal.NOT_FOUNDER;
        Order.Manor m = EliteService.order(server).manor;
        return m == null ? build(sp) : m.layer >= 0 ? Refusal.BUSY : raze(server, m);
    }

    /** Kam by si dom sadol pred zakladateľom a či tam môže stáť. */
    private record Spot(Order.Manor manor, Refusal refusal) { }

    private static Spot spot(ServerPlayer sp) {
        ServerLevel level = sp.level();
        Order.Manor m = new Order.Manor();
        m.plan = 1;
        Plot q = Plot.of(m);
        Direction look = sp.getDirection();
        m.level = level.dimension().identifier().toString();
        for (Rotation r : Rotation.values()) if (r.rotate(Direction.SOUTH) == look.getOpposite()) m.turn = r.ordinal();
        BlockPos center = sp.blockPosition().relative(look, q.z1 + 3);
        m.x = center.getX();
        m.y = sp.getBlockY() - 1;
        m.z = center.getZ();
        if (AstralService.inside(sp) || level.dimensionType().hasCeiling()) return new Spot(m, Refusal.WORLD);
        int[] heights = new int[13 * 13];
        int n = 0;
        for (int i = 0; i < 13; i++) for (int k = 0; k < 13; k++) {
            BlockPos p = at(m, -q.x + i * 2 * q.x / 12, q.ref, q.z0 + k * (q.z1 - q.z0) / 12);
            if (!level.isLoaded(p)) return new Spot(m, Refusal.FAR);
            heights[n++] = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()) - 1;
        }
        Arrays.sort(heights);
        m.y = heights[n / 2];
        // Okraj krajných 5 % (strom, jama) o výške nerozhoduje.
        if (heights[n - 1 - n / 20] - heights[n / 20] > q.slope || m.y <= level.getMinY() || m.y + q.high - q.ref > level.getMaxY()) return new Spot(m, Refusal.STEEP);
        // Truhla, posteľ či register znamenajú, že tu už niekto niečo má.
        BlockPos a = at(m, -q.x, low(level, m), q.z0), b = at(m, q.x, q.high, q.z1);
        return new Spot(m, entities(level, BlockPos.min(a, b), BlockPos.max(a, b)).isEmpty() ? Refusal.NONE : Refusal.OCCUPIED);
    }

    private static Refusal build(ServerPlayer sp) {
        ServerLevel level = sp.level();
        MinecraftServer server = level.getServer();
        Spot spot = spot(sp);
        if (spot.refusal != Refusal.NONE) return spot.refusal;
        Order.Manor m = spot.manor;
        Plot q = Plot.of(m);
        BlockPos a = at(m, -q.x, low(level, m), q.z0), b = at(m, q.x, q.high, q.z1), min = BlockPos.min(a, b), max = BlockPos.max(a, b);
        StructureTemplateManager templates = server.getStructureManager();
        StructureTemplate site = templates.getOrCreate(SITE);
        site.fillFromWorld(level, min, max.subtract(min).offset(1, 1, 1), false, List.of());
        if (!templates.save(SITE)) return Refusal.FAILED;
        EliteService.order(server).manor = m;
        EliteSavedData.get(server).setDirty();
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ ukážka pred stavbou

    /** Zakladateľ si práve vyberá miesto: obrys domu ide pred ním, kým ho nepotvrdí alebo nezruší. */
    private static @Nullable UUID choosing;

    public static void preview(ServerPlayer sp) {
        if (EliteService.founder(sp) && EliteService.order(sp.level().getServer()).manor == null) choosing = sp.getUUID();
    }

    /** Odpoveď zakladateľa na ukážku. */
    public static void answer(ServerPlayer sp, boolean yes) {
        if (!sp.getUUID().equals(choosing)) return;
        Refusal r = yes ? build(sp) : Refusal.NONE;
        if (r != Refusal.NONE) return;
        choosing = null;
        HomeNetwork.show(sp, null);
        sp.sendOverlayMessage(Component.translatable("realms_elite.manor." + (yes ? "rising" : "cancelled")));
    }

    private static void choose(MinecraftServer server) {
        if (choosing == null || server.getTickCount() % 4 != 0) return;
        ServerPlayer sp = server.getPlayerList().getPlayer(choosing);
        if (sp == null || !EliteService.founder(sp) || EliteService.order(server).manor != null) {
            choosing = null;
            if (sp != null) HomeNetwork.show(sp, null);
            return;
        }
        Spot s = spot(sp);
        HomeNetwork.show(sp, new HomeNetwork.Ghost(true, s.manor.x, s.manor.y, s.manor.z, s.manor.turn, s.refusal == Refusal.NONE));
        if (server.getTickCount() % 20 == 0) sp.sendOverlayMessage(Component.translatable("realms_elite.manor." + (s.refusal == Refusal.NONE ? "choose" : s.refusal.name().toLowerCase(java.util.Locale.ROOT))));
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
        Plot q = Plot.of(m);
        BlockPos a = at(m, -q.x, low(level, m), q.z0), b = at(m, q.x, q.high, q.z1), min = BlockPos.min(a, b), max = BlockPos.max(a, b);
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

    // ------------------------------------------------------------------ život hotového domu

    static void reset() { choosing = null; }

    /** Kým sa stavia, brána, okno ani výťah nesmú do stavby siahať. */
    public static boolean building(ServerLevel level, BlockPos p) {
        Order.Manor m = EliteService.order(level.getServer()).manor;
        return m != null && m.layer >= 0 && holds(m, level, p);
    }

    /** Miesto v dome podľa plánu (pre skúšky a snímky). */
    public static @Nullable BlockPos spot(MinecraftServer server, int x, int y, int z) {
        Order.Manor m = EliteService.order(server).manor;
        return m == null ? null : at(m, x, y, z);
    }

    private static void live(ServerLevel level, Order.Manor m) {
        if (m.plan == 0) return;
        BlockPos attic = at(m, 0, ATTIC, 1);
        HomeService.tick(level, attic, new net.minecraft.world.phys.AABB(attic).inflate(14, 0, 14).expandTowards(0, 24, 0));
    }

    /** Jedna vrstva za tik: najprv kocky zdola nahor, potom sa ploty, sklá a schody napoja na susedov. */
    static void tick(MinecraftServer server) {
        choose(server);
        Order.Manor m = EliteService.order(server).manor;
        if (m == null) return;
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(m.level)));
        if (level == null) return;
        if (m.layer < 0) {
            live(level, m);
            return;
        }
        Plot q = Plot.of(m);
        for (int x = -q.x; x <= q.x; x += q.x) for (int z : new int[] {q.z0, 0, q.z1}) if (!level.isLoaded(at(m, x, G, z))) return;
        int layers = q.high - q.low + 1;
        boolean join = m.layer >= layers;
        int y = q.low + m.layer % layers;
        if (m.y + y - q.ref < level.getMinY()) {
            m.layer++;
            return;
        }
        AstralGenerator.Island plan = AstralGenerator.Island.get(q.plan);
        Rotation turn = turn(m);
        for (int cx = -q.x >> 4; cx <= q.x >> 4; cx++) for (int cz = q.z0 >> 4; cz <= q.z1 >> 4; cz++) {
            byte[] data = plan.chunk(cx, cz);
            for (int i = 0; i < 256; i++) {
                int x = cx * 16 + (i & 15), z = cz * 16 + (i >> 4);
                if (Math.abs(x) > q.x || z < q.z0 || z > q.z1) continue;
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
                if (s.isAir() && (y <= q.ref || m.plan > 0 && data != null && bare(plan, data, i))) continue;
                level.setBlock(p, s.isAir() ? Blocks.AIR.defaultBlockState() : s.rotate(level, p, turn), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        if (!join && m.layer % 4 == 0) level.playSound(null, at(m, 0, y, 12), net.minecraft.sounds.SoundEvents.DEEPSLATE_BRICKS_PLACE, SoundSource.BLOCKS, 2, 0.8F);
        if (++m.layer >= 2 * layers) m.layer = -1;
        EliteSavedData.get(server).setDirty();
    }

    /** Stĺpec, v ktorom plán nič nemá (roh pozemku mimo kopca): terén tam ostane, aký bol. */
    private static boolean bare(AstralGenerator.Island plan, byte[] data, int i) {
        for (int y = 0; y < plan.height(); y++) if ((data[2 * (y * 256 + i)] | data[2 * (y * 256 + i) + 1]) != 0) return false;
        return true;
    }
}
