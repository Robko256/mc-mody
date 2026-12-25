package sk.realms.elite.dimen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Telo jedného konca brány. Pravdu má záznam v {@link Dimen}; tu je len číslo a to, čo treba nakresliť. */
public class GateBlockEntity extends BlockEntity {
    /** Číslo brány (záporné = skladanie priestoru) a koniec 0 alebo 1. */
    int gate, end;
    private String name = "";
    private long toll;
    /** Obraz druhej strany alebo −1, kým brána nikam nevedie. */
    private int scene = -1;
    private boolean open;
    /** Klient: kedy sa telo objavilo, aby sa brána otvorila plynulo. */
    public long born = -1;

    public GateBlockEntity(BlockPos pos, BlockState state) { super(DimenContent.GATE_BE.get(), pos, state); }

    public String name() { return name; }
    public long toll() { return toll; }
    public int scene() { return scene; }
    public boolean open() { return open; }

    void bind(int gate, int end) {
        this.gate = gate;
        this.end = end;
        setChanged();
    }

    void show(String name, long toll, int scene, boolean open) {
        if (this.name.equals(name) && this.toll == toll && this.scene == scene && this.open == open) return;
        this.name = name;
        this.toll = toll;
        this.scene = scene;
        this.open = open;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        gate = in.getIntOr("gate", 0);
        end = in.getIntOr("end", 0);
        name = in.getStringOr("name", "");
        toll = in.getLongOr("toll", 0);
        scene = in.getIntOr("scene", -1);
        open = in.getBooleanOr("open", false);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("gate", gate);
        out.putInt("end", end);
        out.putString("name", name);
        out.putLong("toll", toll);
        out.putInt("scene", scene);
        out.putBoolean("open", open);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveCustomOnly(registries); }
}
