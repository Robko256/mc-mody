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

/** Pohyb troch krídel posuvných dverí: otvoria sa pred každým, kto príde bližšie, a po chvíli bez ľudí sa zavrú. */
public class SlidingDoorEntity extends BlockEntity {
    /** Trvanie pohybu, ako často dvere hľadajú ľudí a ako dlho ostanú otvorené bez nich (v tikoch). */
    public static final int MOVE = 12;
    private static final int WATCH = 4, WAIT = 20;
    private static final double NEAR = 2.6;

    private boolean open;
    private int timer;
    private int alone;
    /** Len klient: poloha 0–{@link #MOVE} v tomto a predošlom tiku; −1 = ešte neznáma. */
    private int step = -1, last;

    public SlidingDoorEntity(BlockPos pos, BlockState state) { super(BuildingContent.SLIDING_BE.get(), pos, state); }

    public boolean open() { return open; }

    public float opened(float partial) { return step < 0 ? (open ? 1 : 0) : (last + (step - last) * partial) / MOVE; }

    void tick() {
        if (!(level instanceof ServerLevel sl)) {
            last = step < 0 ? (open ? MOVE : 0) : step;
            step = Math.max(0, Math.min(MOVE, last + (open ? 1 : -1)));
            return;
        }
        if (timer > 0 && --timer == 0 && !open) passable(sl, false);
        if ((sl.getGameTime() + worldPosition.asLong()) % WATCH != 0) return;
        if (someone(sl)) {
            alone = 0;
            move(true);
        } else if (open && (alone += WATCH) >= WAIT) move(false);
    }

    /** Otvorí hneď, aj uprostred zatvárania; zatvorí, len keď pri dverách nikto nie je. */
    public boolean move(boolean to) {
        if (!(level instanceof ServerLevel sl) || open == to || !to && someone(sl)) return false;
        open = to;
        timer = MOVE;
        alone = 0;
        // Prejsť sa dá od prvej chvíle: kto beží, do krídla nenarazí.
        if (to) passable(sl, true);
        sl.playSound(null, worldPosition, to ? SoundEvents.BAMBOO_WOOD_DOOR_OPEN : SoundEvents.BAMBOO_WOOD_DOOR_CLOSE, SoundSource.BLOCKS, .5F, .7F);
        setChanged();
        sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        return true;
    }

    /** Dvere sa otvoria ľuďom (hráčom aj obyvateľom), nie zvieratám a príšerám; kto stojí rovno v nich, toho neprivrú. */
    private boolean someone(ServerLevel sl) {
        AABB at = new AABB(worldPosition).expandTowards(0, 1.8, 0);
        boolean x = getBlockState().getValue(SlidingDoorBlock.FACING).getAxis() == net.minecraft.core.Direction.Axis.Z;
        AABB gap = at.inflate(x ? 1 : -.1, 0, x ? -.1 : 1);
        return !sl.getEntitiesOfClass(LivingEntity.class, at.inflate(NEAR, 0, NEAR), e -> !e.isSpectator() && (person(e) || e.getBoundingBox().intersects(gap))).isEmpty();
    }

    private boolean person(LivingEntity e) {
        if (e instanceof net.minecraft.server.level.ServerPlayer p) return sk.realms.economy.world.VenueAccess.opensFor(p, worldPosition);
        // Úradník za pultom nikam nejde, dvere by držal otvorené celý deň.
        return !(e instanceof StaffPerson || e instanceof net.minecraft.world.entity.monster.Enemy || e instanceof net.minecraft.world.entity.animal.Animal || e instanceof net.minecraft.world.entity.decoration.ArmorStand);
    }

    private void passable(ServerLevel sl, boolean to) {
        BlockState own = getBlockState();
        if (!(own.getBlock() instanceof SlidingDoorBlock door)) return;
        for (int i = 0; i < door.parts(); i++) {
            BlockPos q = door.pos(worldPosition, own.getValue(SlidingDoorBlock.FACING), i);
            BlockState s = sl.getBlockState(q);
            if (s.is(door)) sl.setBlock(q, s.setValue(SlidingDoorBlock.OPEN, to), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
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
