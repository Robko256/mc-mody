package sk.realms.economy.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import sk.realms.economy.world.VaultService;

/** Pohyb krídla trezorových dverí: najprv sa pretočí koleso, potom sa krídlo odklopí. Samo sa zavrie, keď pri ňom nikto nie je. */
public class VaultEntity extends BlockEntity {
    /** Trvanie pohybu v tikoch a ako často sa stráži miestnosť. */
    public static final int MOVE = 36;
    private static final int WATCH = 10;

    private boolean open;
    private int timer;
    private int alone;
    /** Len klient: poloha 0–{@link #MOVE} v tomto a predošlom tiku; −1 = ešte neznáma. */
    private int step = -1, last;

    public VaultEntity(BlockPos pos, BlockState state) { super(BuildingContent.VAULT_BE.get(), pos, state); }

    public boolean open() { return open; }

    public boolean moving() { return timer > 0; }

    public float opened(float partial) { return step < 0 ? (open ? 1 : 0) : (last + (step - last) * partial) / MOVE; }

    void tick() {
        if (!(level instanceof ServerLevel sl)) {
            last = step < 0 ? (open ? MOVE : 0) : step;
            step = Math.max(0, Math.min(MOVE, last + (open ? 1 : -1)));
            return;
        }
        if (timer > 0 && --timer == 0) {
            if (open) passable(sl, true);
            else {
                sl.playSound(null, worldPosition, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1F, .5F);
                VaultService.closed(sl, worldPosition);
            }
            setChanged();
        }
        if ((sl.getGameTime() + worldPosition.asLong()) % WATCH != 0) return;
        VaultService.watch(sl, worldPosition);
        if (!open || timer > 0) return;
        alone = someone(sl, 1.5) ? 0 : alone + WATCH;
        if (alone >= VaultService.closeAfter(sl, worldPosition) * 20) move(false);
    }

    /** Otvorí alebo zatvorí; počas pohybu a s niekým v otvore nerobí nič. */
    public boolean move(boolean to) {
        if (!(level instanceof ServerLevel sl) || timer > 0 || open == to || !to && someone(sl, -.1)) return false;
        open = to;
        timer = MOVE;
        alone = 0;
        if (!to) passable(sl, false);
        sl.playSound(null, worldPosition, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, .6F, .6F);
        sl.playSound(null, worldPosition, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1F, .5F);
        setChanged();
        sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        return true;
    }

    private boolean someone(ServerLevel sl, double around) {
        return !sl.getEntitiesOfClass(LivingEntity.class, new AABB(worldPosition).expandTowards(0, 1.8, 0).inflate(around, 0, around)).isEmpty();
    }

    private void passable(ServerLevel sl, boolean to) {
        BlockState own = getBlockState();
        if (!(own.getBlock() instanceof VaultDoorBlock door)) return;
        for (int i = 0; i < door.parts(); i++) {
            BlockPos q = door.pos(worldPosition, own.getValue(VaultDoorBlock.FACING), i);
            BlockState s = sl.getBlockState(q);
            if (s.is(door)) sl.setBlock(q, s.setValue(VaultDoorBlock.OPEN, to), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        open = input.getBooleanOr("open", false);
        timer = input.getIntOr("timer", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean("open", open);
        output.putInt("timer", timer);
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveCustomOnly(registries); }
}
