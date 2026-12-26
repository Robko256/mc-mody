package sk.realms.elite.reign;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.shapes.VoxelShape;
import sk.realms.economy.world.VaultService;
import sk.realms.elite.core.Reign.Servant;

/**
 * Skaza a obnova: čo v meste zničí moc Elity, sa zapamätá aj s obsahom a po odvolaní ničiteľa sa dá vrátiť. Zapamätaný blok
 * nevypadne ako predmet (inak by po obnove bol dvakrát). Každá moc, ktorá búra, ide cez {@link #smash}, nikdy cez destroyBlock.
 */
public final class Ruins {
    /** Bez susedov, predmetov a následkov: záznam obchodu, radnice či bankomatu ostáva a po obnove zase platí. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS | Block.UPDATE_SKIP_ON_PLACE;
    /** Obnova trvá asi pol minúty, veľká najviac toľkoto blokov za tik. */
    private static final int FAST = 48;

    private Ruins() {
    }

    // ------------------------------------------------------------------ skaza

    /** Zničí blok a všetko, čo na ňom držalo (fakľa, druhá polovica dverí, piesok), a zapamätá si to. */
    public static void smash(ServerLevel level, BlockPos at, Servant by, Entity breaker) {
        RuinsData data = RuinsData.get(level.getServer());
        Map<BlockPos, RuinsData.Entry> log = data.levels.computeIfAbsent(ReignService.id(level), k -> new LinkedHashMap<>());
        Deque<BlockPos> todo = new ArrayDeque<>(List.of(at.immutable()));
        while (!todo.isEmpty()) {
            BlockPos p = todo.poll();
            BlockState st = level.getBlockState(p);
            if (st.isAir() || st.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) continue;
            // Na tom istom mieste už raz niečo stálo: pôvodný blok má prednosť, novší padne ako predmet.
            if (log.containsKey(p) || data.size() >= RuinsData.LIMIT) {
                level.destroyBlock(p, true, breaker);
                continue;
            }
            BlockEntity be = level.getBlockEntity(p);
            log.put(p, new RuinsData.Entry(st, be == null ? null : be.saveWithFullMetadata(level.registryAccess()), by.id, false));
            // Žiadne omrvinky: celý blok zmizne v papuli, alebo ho náraz odhodí.
            boolean eaten = breaker != null && !by.is(sk.realms.elite.core.Senti.BEHEMOTH);
            net.minecraft.world.phys.Vec3 mid = net.minecraft.world.phys.Vec3.atCenterOf(p), from = breaker == null ? mid : breaker.getEyePosition();
            Arcana.block(level, p, st, eaten ? from.subtract(mid) : mid.subtract(from).multiply(1, 0, 1).normalize(), eaten);
            if (level.getRandom().nextInt(3) == 0) level.playSound(null, p, st.getSoundType(level, p, breaker).getBreakSound(), SoundSource.BLOCKS, 1, 0.8F);
            level.setBlock(p, st.getFluidState().createLegacyBlock(), QUIET);
            for (Direction d : Direction.values()) {
                BlockPos q = p.relative(d);
                BlockState now = level.getBlockState(q);
                if (now.isAir() || VaultService.shielded(level, q)) continue;
                BlockState then = Block.updateFromNeighbourShapes(now, level, q);
                if (then.isAir() || !now.canSurvive(level, q) || d == Direction.UP && now.getBlock() instanceof FallingBlock) todo.add(q);
                else if (then != now) level.setBlock(q, then, QUIET);
            }
        }
        data.setDirty();
    }

    // ------------------------------------------------------------------ obnova

    /** Ničiteľ ešte búra: kým má údel alebo beží, obnova by nemala zmysel. */
    private static boolean busy(MinecraftServer server, int servant) {
        Servant s = ReignService.reign(server).servant(servant);
        return s != null && !s.halted && (s.purpose || Sentis.moves(s) && !s.monster().rooted());
    }

    /** Koľko blokov sa dá práve teraz vrátiť. */
    public static int waiting(MinecraftServer server) { return count(server, false); }

    /** Koľko blokov sa práve vracia alebo čaká, kým tam niekto príde. */
    public static int mending(MinecraftServer server) { return count(server, true); }

    private static int count(MinecraftServer server, boolean mending) {
        int n = 0;
        Map<Integer, Boolean> busy = new java.util.HashMap<>();
        for (var all : RuinsData.get(server).levels.values()) for (var e : all.values())
            if (e.mending == mending && (mending || !busy.computeIfAbsent(e.by, id -> busy(server, id)))) n++;
        return n;
    }

    /** Spustí obnovu všetkého, čoho ničiteľ je už odvolaný alebo stojí; vráti počet blokov. */
    public static int restore(MinecraftServer server) {
        RuinsData data = RuinsData.get(server);
        Map<Integer, Boolean> busy = new java.util.HashMap<>();
        int n = 0;
        for (var all : data.levels.values()) for (var e : all.values()) if (!e.mending && !busy.computeIfAbsent(e.by, id -> busy(server, id))) {
            e.mending = true;
            n++;
        }
        if (n > 0) data.setDirty();
        return n;
    }

    /** Nič sa neskladá ani nečaká na spojenie so susedmi. */
    public static boolean settled(MinecraftServer server) { return RuinsData.get(server).placed.values().stream().allMatch(List::isEmpty); }

    /** Každý tik. Nenačítané miesta počkajú, okolie sa kvôli obnove nenačítava. */
    static void tick(MinecraftServer server) {
        RuinsData data = RuinsData.get(server);
        if (data.levels.isEmpty()) return;
        for (String key : List.copyOf(data.levels.keySet())) {
            ServerLevel level = ReignService.level(server, key);
            if (level != null) mend(level, data, key);
        }
    }

    private static void mend(ServerLevel level, RuinsData data, String key) {
        Map<BlockPos, RuinsData.Entry> log = data.levels.get(key);
        List<BlockPos> queue = data.queue.computeIfAbsent(key, k -> new ArrayList<>()), placed = data.placed.computeIfAbsent(key, k -> new ArrayList<>());
        int now = level.getServer().getTickCount();
        if (queue.isEmpty()) {
            if (now % 20 != 0) return;
            join(level, placed);
            log.forEach((p, e) -> {
                if (e.mending && level.isLoaded(p)) queue.add(p);
            });
            if (queue.isEmpty()) {
                if (log.isEmpty()) data.levels.remove(key);
                return;
            }
            // Odspodu nahor; berie sa z konca zoznamu.
            queue.sort(Comparator.comparingInt((BlockPos p) -> p.getY()).thenComparing(p -> p).reversed());
        }
        int n = Math.clamp(queue.size() / 200 + 1, 2, FAST);
        BlockPos last = null;
        while (n-- > 0 && !queue.isEmpty()) {
            BlockPos p = queue.removeLast();
            RuinsData.Entry e = log.get(p);
            if (e == null || !level.isLoaded(p) || !put(level, p, e)) continue;
            log.remove(p);
            placed.add(p);
            last = p;
            if (n % 3 == 0) Arcana.burst(level, Act.PERO, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 1, 0.35);
        }
        if (last == null) return;
        data.setDirty();
        if (now % 4 == 0) level.playSound(null, last, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.4F, 0.8F + level.getRandom().nextFloat() * 0.5F);
    }

    /** Vráti blok na miesto; {@code false} = stojí tam niekto živý, skúsi sa neskôr. */
    private static boolean put(ServerLevel level, BlockPos p, RuinsData.Entry e) {
        BlockState now = level.getBlockState(p);
        if (now.getBlock() == e.state.getBlock()) {
            // Medzitým to niekto postavil znova; starý obsah nesmie prepadnúť.
            spill(level, p, e);
            return true;
        }
        VoxelShape shape = e.state.getCollisionShape(level, p);
        if (!shape.isEmpty() && !level.getEntitiesOfClass(LivingEntity.class, shape.bounds().move(p), x -> x.isAlive() && !x.isSpectator()).isEmpty()) return false;
        if (!now.canBeReplaced()) {
            boolean dear = e.nbt != null || BuiltInRegistries.BLOCK.getKey(e.state.getBlock()).getNamespace().startsWith("realms_");
            if (!dear) {
                // Stavbu hráča neprepíše, pôvodný blok mu dá ako predmet.
                Block.dropResources(e.state, level, p, null);
                return true;
            }
            level.destroyBlock(p, true);
        }
        level.setBlock(p, e.state, QUIET);
        BlockEntity be = e.nbt == null ? null : level.getBlockEntity(p);
        if (be != null) {
            be.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), e.nbt));
            be.setChanged();
            level.sendBlockUpdated(p, e.state, e.state, Block.UPDATE_CLIENTS);
        }
        return true;
    }

    private static void spill(ServerLevel level, BlockPos p, RuinsData.Entry e) {
        if (e.nbt != null && BlockEntity.loadStatic(p, e.state, e.nbt, level.registryAccess()) instanceof Container c) Containers.dropContents(level, p, c);
    }

    /** Keď už stojí všetko, spoja sa ploty, sklá a truhlice a ozve sa červený kameň a voda. */
    private static void join(ServerLevel level, List<BlockPos> placed) {
        if (placed.isEmpty()) return;
        Set<BlockPos> all = new HashSet<>(placed);
        for (BlockPos p : placed) for (Direction d : Direction.values()) all.add(p.relative(d));
        for (BlockPos p : all) {
            if (!level.isLoaded(p)) continue;
            BlockState now = level.getBlockState(p);
            if (now.isAir()) continue;
            BlockState then = Block.updateFromNeighbourShapes(now, level, p);
            Block.updateOrDestroy(now, then, level, p, Block.UPDATE_CLIENTS);
        }
        for (BlockPos p : placed) if (level.isLoaded(p)) level.updateNeighborsAt(p, level.getBlockState(p).getBlock());
        BlockPos mid = placed.get(placed.size() / 2);
        level.playSound(null, mid, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2, 1.3F);
        placed.clear();
    }
}
