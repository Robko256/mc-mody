package sk.realms.elite.phantom;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Falošná stena: vyplní otvor obrazom blokov, ktoré sú okolo neho. Skutočné bloky sa nemenia a každý ňou prejde. */
public class FalseWall extends Entity {
    /** Šírka je −3 až 3 od stredu, výška 0 až 4 od zeme; bunka je bit {@code y * 7 + (s + 3)}. */
    public static final int HALF = 3, HIGH = 5, WIDE = 7;
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(FalseWall.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> CELLS = SynchedEntityData.defineId(FalseWall.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> ALONG_X = SynchedEntityData.defineId(FalseWall.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<BlockState> BLOCK = SynchedEntityData.defineId(FalseWall.class, EntityDataSerializers.BLOCK_STATE);
    int until = Integer.MAX_VALUE;

    public FalseWall(EntityType<? extends FalseWall> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(OWNER, 0);
        builder.define(CELLS, 0L);
        builder.define(ALONG_X, true);
        builder.define(BLOCK, Blocks.STONE_BRICKS.defaultBlockState());
    }

    public int owner() { return entityData.get(OWNER); }

    public BlockState block() { return entityData.get(BLOCK); }

    /** Stena vedie pozdĺž osi x (inak pozdĺž z). */
    public boolean alongX() { return entityData.get(ALONG_X); }

    public boolean has(int side, int y) { return side >= -HALF && side <= HALF && y >= 0 && y < HIGH && (entityData.get(CELLS) >> y * WIDE + side + HALF & 1) == 1; }

    public BlockPos cell(int side, int y) { return cell(blockPosition(), alongX(), side, y); }

    private static BlockPos cell(BlockPos base, boolean alongX, int side, int y) { return alongX ? base.offset(side, y, 0) : base.offset(0, y, side); }

    private static boolean open(Level level, BlockPos p) { return level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getFluidState(p).isEmpty(); }

    /** Je na tomto mieste priechod: vľavo aj vpravo na dosah steny stojí pevný blok? */
    static boolean framed(Level level, BlockPos base, boolean alongX) {
        if (!open(level, base)) return false;
        for (int d = -1; d <= 1; d += 2) {
            int s = d;
            while (Math.abs(s) <= HALF && open(level, cell(base, alongX, s, 0))) s += d;
            if (open(level, cell(base, alongX, s, 0))) return false;
        }
        return true;
    }

    /** Vyplní otvor okolo miesta {@code base}. Vráti počet blokov, 0 = nie je čo zakryť. */
    int fill(ServerPlayer owner, BlockPos base, boolean alongX) {
        long cells = 0;
        int count = 0;
        Map<BlockState, Integer> around = new HashMap<>();
        var queue = new java.util.ArrayDeque<int[]>();
        queue.add(new int[]{0, 0});
        long seen = 1L << HALF;
        while (!queue.isEmpty()) {
            int[] c = queue.poll();
            if (!open(level(), cell(base, alongX, c[0], c[1]))) continue;
            cells |= 1L << c[1] * WIDE + c[0] + HALF;
            count++;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int s = c[0] + d[0], y = c[1] + d[1];
                BlockPos p = cell(base, alongX, s, y);
                BlockState b = level().getBlockState(p);
                // Podlaha sa neráta: stena má vyzerať ako múr vedľa nej, nie ako tráva.
                if (d[1] >= 0 && b.isSolidRender() && b.getRenderShape() == net.minecraft.world.level.block.RenderShape.MODEL && !b.hasBlockEntity()) around.merge(b, 1, Integer::sum);
                if (s < -HALF || s > HALF || y < 0 || y >= HIGH || (seen >> y * WIDE + s + HALF & 1) == 1) continue;
                seen |= 1L << y * WIDE + s + HALF;
                queue.add(new int[]{s, y});
            }
        }
        setPos(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
        entityData.set(OWNER, owner.getId());
        entityData.set(CELLS, cells);
        entityData.set(ALONG_X, alongX);
        around.entrySet().stream().max(Map.Entry.comparingByValue()).ifPresent(e -> entityData.set(BLOCK, e.getKey()));
        return count;
    }

    /** Stojí stena medzi týmito dvoma miestami? */
    public boolean between(Vec3 a, Vec3 b) {
        double pa = (alongX() ? a.z - getZ() : a.x - getX()), pb = (alongX() ? b.z - getZ() : b.x - getX());
        if (pa * pb >= 0) return false;
        Vec3 hit = a.lerp(b, pa / (pa - pb));
        return has((int) Math.floor((alongX() ? hit.x - getX() : hit.z - getZ()) + 0.5), (int) Math.floor(hit.y - getY()));
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (level.getServer().getTickCount() >= until || level.getEntity(owner()) == null) {
            fall();
            return;
        }
        if (tickCount % 4 != 0) return;
        // Kto stenou prejde, nechá za sebou masku: zvonka vidno, že niečo nesedí.
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(blockPosition()).inflate(alongX() ? HALF : 0, 0, alongX() ? 0 : HALF).expandTowards(0, HIGH - 1, 0), x -> x.getDeltaMovement().horizontalDistanceSqr() > 1e-4 || x instanceof ServerPlayer)) {
            if (tickCount % 24 == 0) PhantomNetwork.around(level, e.position(), PhantomNetwork.Fx.at(PhantomNetwork.Effect.WISP, e.position().add(0, 0.9, 0), 16));
        }
    }

    void fall() {
        if (isRemoved() || !(level() instanceof ServerLevel level)) return;
        for (int s = -HALF; s <= HALF; s += 2) for (int y = 0; y < HIGH; y += 2) if (has(s, y)) {
            Vec3 at = Vec3.atBottomCenterOf(cell(s, y));
            PhantomNetwork.around(level, at, PhantomNetwork.Fx.at(PhantomNetwork.Effect.WISP, at.add(0, 0.5, 0), 20));
        }
        Guile.whisper(level, position());
        discard();
    }

    static BlockPos ground(Level level, BlockPos p) {
        for (int i = 0; i < 4 && open(level, p.below()); i++) p = p.below();
        return p;
    }

    static boolean alongX(Direction looking) { return looking.getAxis() == Direction.Axis.Z; }

    @Override public boolean broadcastToPlayer(ServerPlayer player) { return PhantomService.deceived(player); }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }
    @Override protected void readAdditionalSaveData(ValueInput input) { }
    @Override protected void addAdditionalSaveData(ValueOutput output) { }
}
