package sk.realms.elite.home;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Čo sa v dome hýbe. O otvorení rozhoduje server, hráč vidí plynulý pohyb ({@link #shift}). */
public final class MotorEntity extends BlockEntity {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    /** Najvyššia šachta výťahu a jeho najväčšia rýchlosť v blokoch za tik. */
    private static final int SHAFT = 64;
    private static final double SPEED = 0.34, PUSH = 0.02;

    /** Otvorené natrvalo, kým to niekto nezruší kliknutím (okno, brána). */
    private boolean hold;
    private boolean ready;
    /** Výťah: výška podlahy kabíny a cieľ ako posun od spodného podlažia. */
    private double lift;
    private int goal;
    private double speed;
    private boolean moving;
    private @Nullable UUID car;
    /** Len u hráča: ako ďaleko je krídlo otvorené, 0 až 1. */
    private float shift = -1, before = -1;

    public MotorEntity(BlockPos at, BlockState s) { super(HomeContent.MOTOR.get(), at, s); }

    public MotorBlock.Kind kind() { return ((MotorBlock) getBlockState().getBlock()).kind; }

    // ------------------------------------------------------------------ tvar

    private static int time(MotorBlock.Kind k) { return k == MotorBlock.Kind.WINDOW ? 50 : k == MotorBlock.Kind.GATE ? 28 : 12; }

    /** Miesta, ktoré pohyblivá časť zakrýva, bez samotného pohonu. */
    static List<BlockPos> cells(BlockPos at, BlockState s, MotorBlock.Kind k) {
        List<BlockPos> out = new ArrayList<>();
        Direction side = s.getValue(MotorBlock.FACING).getClockWise();
        switch (k) {
            case GATE -> { for (int i = -3; i <= 3; i++) for (int j = 0; j < 6; j++) out.add(at.relative(side, i).above(j)); }
            case LIFT_DOOR -> { for (int i = -1; i <= 1; i++) for (int j = 0; j < 3; j++) out.add(at.relative(side, i).above(j)); }
            case WINDOW -> { for (int i = -7; i <= 7; i++) for (int j = -7; j <= 7; j++) if (i * i + j * j <= 7.4 * 7.4) out.add(at.relative(side, i).above(j)); }
            case LIFT -> { }
        }
        out.remove(at);
        return out;
    }

    private static void fill(ServerLevel level, List<BlockPos> cells, Direction.Axis axis, boolean open) {
        BlockState seal = HomeContent.SEAL.get().defaultBlockState().setValue(SealBlock.AXIS, axis).setValue(SealBlock.OPEN, open);
        for (BlockPos p : cells) {
            BlockState now = level.getBlockState(p);
            if (now != seal && (now.isAir() || now.is(HomeContent.SEAL.get()))) level.setBlock(p, seal, FLAGS);
        }
    }

    static void removed(ServerLevel level, BlockPos pos, BlockState s, MotorBlock.Kind k) {
        List<BlockPos> cells = new ArrayList<>(cells(pos, s, k));
        if (k == MotorBlock.Kind.LIFT) for (int y = 1; y < SHAFT; y++) cells.addAll(plate(pos.above(y)));
        for (BlockPos p : cells) if (level.getBlockState(p).is(HomeContent.SEAL.get())) level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
    }

    // ------------------------------------------------------------------ chod na serveri

    void serverTick(ServerLevel level, BlockState s) {
        if (!ready && sk.realms.elite.astral.ManorService.building(level, worldPosition)) return;
        MotorBlock.Kind k = kind();
        if (k == MotorBlock.Kind.LIFT) {
            ready = true;
            lift(level);
            return;
        }
        if (ready && (level.getGameTime() + worldPosition.asLong()) % 4 != 0) return;
        boolean open = s.getValue(MotorBlock.OPEN), want = want(level, s, k);
        Direction.Axis axis = s.getValue(MotorBlock.FACING).getClockWise().getAxis();
        List<BlockPos> cells = cells(worldPosition, s, k);
        if (!ready) {
            ready = true;
            fill(level, cells, axis, open);
        }
        if (open == want) return;
        // Nikoho neprivrie: zavrie sa, až keď v otvore nikto nestojí.
        if (!want) {
            AABB box = new AABB(worldPosition);
            for (BlockPos p : cells) box = box.minmax(new AABB(p));
            if (!level.getEntitiesOfClass(LivingEntity.class, box).isEmpty()) return;
        }
        level.setBlock(worldPosition, s.setValue(MotorBlock.OPEN, want), FLAGS);
        fill(level, cells, axis, want);
        SoundEvent sound = k == MotorBlock.Kind.GATE ? want ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE : k == MotorBlock.Kind.WINDOW ? SoundEvents.AMETHYST_BLOCK_RESONATE : SoundEvents.PISTON_EXTEND;
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, k == MotorBlock.Kind.LIFT_DOOR ? 0.3F : 1.2F, k == MotorBlock.Kind.LIFT_DOOR ? 1.6F : 0.7F);
        if (k == MotorBlock.Kind.WINDOW && want) HomeService.moths(level, worldPosition, s.getValue(MotorBlock.FACING));
    }

    private boolean want(ServerLevel level, BlockState s, MotorBlock.Kind k) {
        Vec3 at = Vec3.atBottomCenterOf(worldPosition);
        if (k == MotorBlock.Kind.WINDOW) return hold;
        if (k == MotorBlock.Kind.GATE) {
            if (hold) return true;
            for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.distanceToSqr(at) < 8 * 8 && HomeService.welcome(p)) return true;
            return false;
        }
        MotorEntity lift = shaft(level, worldPosition, s);
        if (lift != null && (lift.moving || lift.worldPosition.getY() + (int) Math.round(lift.lift) != worldPosition.getY())) return false;
        for (ServerPlayer p : level.players()) if (!p.isSpectator() && Math.abs(p.getY() - at.y) < 3 && p.distanceToSqr(at) < 3.6 * 3.6) return true;
        return false;
    }

    /** Klik na krídlo, okno alebo dvere výťahu. */
    static void touch(ServerPlayer sp, BlockPos pos) {
        MotorEntity m = near(sp.level(), pos, 9, null);
        if (m == null) return;
        if (m.kind() == MotorBlock.Kind.LIFT_DOOR || m.kind() == MotorBlock.Kind.LIFT) {
            call(sp, pos);
            return;
        }
        if (!HomeService.welcome(sp)) {
            sp.sendOverlayMessage(Component.translatable("realms_elite.home.closed"));
            return;
        }
        m.toggle();
        if (m.kind() == MotorBlock.Kind.GATE) sp.sendOverlayMessage(Component.translatable("realms_elite.home.gate." + (m.hold ? "open" : "auto")));
    }

    boolean toggle() {
        hold = !hold;
        setChanged();
        return hold;
    }

    public boolean held() { return hold; }

    /** Najbližší pohon daného druhu ({@code null} = ktorýkoľvek) v načítanom okolí. */
    static @Nullable MotorEntity near(ServerLevel level, BlockPos pos, int range, MotorBlock.@Nullable Kind kind) {
        MotorEntity best = null;
        for (int cx = pos.getX() - range >> 4; cx <= pos.getX() + range >> 4; cx++) for (int cz = pos.getZ() - range >> 4; cz <= pos.getZ() + range >> 4; cz++) {
            if (!level.hasChunk(cx, cz)) continue;
            for (BlockEntity e : level.getChunk(cx, cz).getBlockEntities().values()) {
                if (!(e instanceof MotorEntity m) || kind != null && m.kind() != kind || kind == null && m.kind() == MotorBlock.Kind.LIFT) continue;
                double d = m.worldPosition.distSqr(pos);
                if (d <= range * range && (best == null || d < best.worldPosition.distSqr(pos))) best = m;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ výťah

    /** Výťah za dverami: stred šachty je dva bloky za nimi, v jej najnižšom podlaží. */
    private static @Nullable MotorEntity shaft(ServerLevel level, BlockPos door, BlockState s) {
        BlockPos mid = door.relative(s.getValue(MotorBlock.FACING).getOpposite(), 2);
        for (int y = 0; y < SHAFT; y++) if (level.getBlockEntity(mid.below(y)) instanceof MotorEntity m && m.kind() == MotorBlock.Kind.LIFT) return m;
        return null;
    }

    /** Zastávka: posun od spodného podlažia a číslo mena podlažia. */
    record Stop(int up, int floor) { }

    List<Stop> stops() {
        List<Stop> out = new ArrayList<>();
        if (level == null) return out;
        BlockPos door = worldPosition.relative(getBlockState().getValue(MotorBlock.FACING), 2);
        for (int y = 0; y < SHAFT; y++) {
            BlockState s = level.getBlockState(door.above(y));
            if (s.is(HomeContent.LIFT_DOOR.get())) out.add(new Stop(y, s.getValue(MotorBlock.FLOOR)));
        }
        return out;
    }

    /** Tlačidlo pri dverách privolá kabínu, v kabíne ponúkne podlažia. */
    static void call(ServerPlayer sp, BlockPos pos) {
        ServerLevel level = sp.level();
        MotorEntity door = near(level, pos, 5, MotorBlock.Kind.LIFT_DOOR);
        MotorEntity m = door == null ? null : shaft(level, door.worldPosition, door.getBlockState());
        if (m == null) return;
        int up = door.worldPosition.getY() - m.worldPosition.getY();
        if (m.moving) sp.sendOverlayMessage(Component.translatable("realms_elite.home.lift.busy"));
        else if (Math.round(m.lift) == up) LiftMenu.open(sp, m);
        else {
            m.go(up);
            sp.sendOverlayMessage(Component.translatable("realms_elite.home.lift.coming"));
        }
    }

    public int floors() { return stops().size(); }

    public int at() { return (int) Math.round(lift); }

    public boolean moving() { return moving; }

    public void go(int up) {
        if (moving || up == at() || stops().stream().noneMatch(s -> s.up == up)) return;
        goal = up;
        moving = true;
        speed = 0;
        setChanged();
    }

    private static List<BlockPos> plate(BlockPos mid) {
        List<BlockPos> out = new ArrayList<>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) out.add(mid.offset(x, 0, z));
        return out;
    }

    private void plate(ServerLevel level, boolean on) {
        if (at() == 0) return;
        List<BlockPos> cells = plate(worldPosition.above(at() - 1));
        if (on) fill(level, cells, Direction.Axis.Y, false);
        else for (BlockPos p : cells) if (level.getBlockState(p).is(HomeContent.SEAL.get())) level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
    }

    private Vec3 floor() { return Vec3.atBottomCenterOf(worldPosition).add(0, lift, 0); }

    private void lift(ServerLevel level) {
        LiftCar c = car != null && level.getEntity(car) instanceof LiftCar x ? x : null;
        if (c == null || c.isRemoved()) {
            // Kabína sa neukladá; vznikne, keď je pri dome niekto, kto ju uvidí.
            if (level.getNearestPlayer(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), 80, false) == null) return;
            c = HomeContent.CAR.get().create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
            if (c == null) return;
            c.motor = worldPosition;
            c.snapTo(floor().x, floor().y, floor().z, getBlockState().getValue(MotorBlock.FACING).toYRot(), 0);
            level.addFreshEntity(c);
            car = c.getUUID();
            if (!moving) plate(level, true);
        }
        if (!moving) return;
        if (speed == 0) {
            // Odchod: dvere už musia byť zavreté, cestujúci sa pevne postavia.
            BlockPos door = worldPosition.relative(getBlockState().getValue(MotorBlock.FACING), 2).above(at());
            if (level.getBlockState(door).is(HomeContent.LIFT_DOOR.get()) && level.getBlockState(door).getValue(MotorBlock.OPEN)) return;
            c.running = true;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, c.getBoundingBox().deflate(0.05), e -> !e.isSpectator() && !e.isPassenger())) e.startRiding(c, true, true);
            plate(level, false);
            level.playSound(null, c, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.4F, 0.6F);
        }
        double left = Math.abs(goal - lift);
        // Plynulý rozbeh a dobeh.
        speed = Math.min(Math.min(SPEED, speed + PUSH), Math.max(0.03, Math.sqrt(2 * PUSH * left)));
        lift = left <= speed ? goal : lift + Math.signum(goal - lift) * speed;
        c.setPos(floor());
        if (lift != goal) return;
        moving = false;
        speed = 0;
        plate(level, true);
        c.running = false;
        for (Entity e : List.copyOf(c.getPassengers())) {
            Vec3 at = e.position();
            e.stopRiding();
            e.teleportTo(at.x, floor().y, at.z);
        }
        level.playSound(null, c, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.7F, 1.2F);
        setChanged();
    }

    // ------------------------------------------------------------------ pohľad hráča

    void glide(BlockState s) {
        float to = s.getValue(MotorBlock.OPEN) ? 1 : 0, step = 1F / time(kind());
        if (shift < 0) shift = to;
        before = shift;
        shift = shift < to ? Math.min(to, shift + step) : Math.max(to, shift - step);
    }

    public float shift(float partial) { return shift < 0 ? getBlockState().getValue(MotorBlock.OPEN) ? 1 : 0 : before + (shift - before) * partial; }

    // ------------------------------------------------------------------ uloženie

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putBoolean("hold", hold);
        // Rozbehnutá jazda sa po načítaní berie ako skončená v cieli.
        out.putInt("lift", moving ? goal : at());
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        hold = in.getBooleanOr("hold", false);
        lift = in.getIntOr("lift", 0);
    }
}
