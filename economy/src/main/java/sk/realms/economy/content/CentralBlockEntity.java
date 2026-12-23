package sk.realms.economy.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import sk.realms.economy.world.EconomyService;

/** Živý prvok budovy CB: kotúč trezora, hodiny s odbíjaním, tabuľa so sadzbou a nápisy prepážok. */
public class CentralBlockEntity extends BlockEntity {
    /** Ako dlho sa kotúč odvaľuje a ako dlho ostane otvorený, keď pri ňom nikto nie je (tiky). */
    public static final int MOVE = 50, STAY = 200;

    private boolean open;
    private int timer;
    private int rate;
    /** Len klient: poloha kotúča 0–{@link #MOVE} v tomto a predošlom tiku; −1 = ešte neznáma. */
    private int step = -1, last;

    public CentralBlockEntity(BlockPos pos, BlockState state) { super(CentralBankContent.BLOCK_ENTITY.get(), pos, state); }

    public boolean open() { return open; }

    public int rate() { return rate; }

    /** Otvorenie kotúča 0–1 pre kreslenie. */
    public float opened(float partial) { return step < 0 ? (open ? 1 : 0) : (last + (step - last) * partial) / MOVE; }

    public void tick(CentralBlock.Role role) {
        if (level instanceof ServerLevel sl) {
            switch (role) {
                case DOOR -> door(sl);
                case CLOCK -> bell(sl);
                case RATE -> {
                    if (sl.getGameTime() % 40 == 0) setRate(EconomyService.state(sl.getServer()).centralBank().baseRateBps());
                }
                default -> {
                }
            }
        } else {
            last = step < 0 ? (open ? MOVE : 0) : step;
            step = Math.max(0, Math.min(MOVE, last + (open ? 1 : -1)));
        }
    }

    private void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private void setRate(int bps) {
        if (rate == bps) return;
        rate = bps;
        sync();
    }

    // ---------------------------------------------------------------- hodiny

    /** Odbíja len jeden zo štyroch ciferníkov: o 6, 12, 18 a 24 toľko úderov, koľko ukazujú hodiny (deň má 24 000 tikov, 0 = 6:00). */
    private void bell(ServerLevel sl) {
        if (((CentralBlock) getBlockState().getBlock()).anchor(getBlockState()).face() != 's') return;
        int t = (int) Math.floorMod(sl.getOverworldClockTime(), 6_000L);
        if (t % 30 != 0) return;
        int hour = (int) Math.floorMod(sl.getOverworldClockTime() / 6_000 * 6 + 6, 12L);
        if (t / 30 < (hour == 0 ? 12 : hour)) sl.playSound(null, worldPosition, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 4F, 0.6F);
    }

    // ---------------------------------------------------------------- trezor

    /** Klik na dvere: otvorí alebo zatvorí. Počas pohybu nerobí nič. */
    public void toggle() {
        if (level instanceof ServerLevel sl && timer <= 0) move(sl, !open);
    }

    private void move(ServerLevel sl, boolean to) {
        if (!to && someone(sl, .1)) return;
        open = to;
        timer = MOVE;
        if (!to) passable(sl, false);
        sl.playSound(null, worldPosition, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1F, to ? .5F : .6F);
        sl.playSound(null, worldPosition, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, .7F, .5F);
        sync();
    }

    private void door(ServerLevel sl) {
        if (timer > -STAY && --timer == 0) {
            if (open) passable(sl, true);
            else sl.playSound(null, worldPosition, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1F, .5F);
            setChanged();
        }
        if (open && timer < 0 && sl.getGameTime() % 10 == 0) {
            if (someone(sl, 3)) timer = -1;
            else if (timer <= -STAY) move(sl, false);
        }
    }

    /** Je niekto v otvore alebo tesne pri ňom? */
    private boolean someone(ServerLevel sl, double around) {
        return !sl.getEntitiesOfClass(LivingEntity.class, new AABB(worldPosition).inflate(2, 0, 0).expandTowards(0, -4, 0).inflate(around),
                e -> around < 1 || e instanceof Player p && !p.isSpectator()).isEmpty();
    }

    private void passable(ServerLevel sl, boolean to) {
        for (BlockPos q : BlockPos.betweenClosed(worldPosition.offset(-2, -4, 0), worldPosition.offset(2, 0, 0))) {
            BlockState s = sl.getBlockState(q);
            if (s.hasProperty(CentralBlock.OPEN) && s.getBlock() instanceof CentralBlock) {
                sl.setBlock(q, s.setValue(CentralBlock.OPEN, to), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    // ---------------------------------------------------------------- uloženie

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        open = input.getBooleanOr("open", false);
        timer = input.getIntOr("timer", 0);
        rate = input.getIntOr("rate", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean("open", open);
        output.putInt("timer", timer);
        output.putInt("rate", rate);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveCustomOnly(registries); }
}
