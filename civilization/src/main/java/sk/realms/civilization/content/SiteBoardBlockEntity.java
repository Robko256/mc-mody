package sk.realms.civilization.content;

import com.mojang.serialization.Codec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Čo je napísané na tabuli stavby: názov, hotové %, stav a chýbajúci materiál. */
public class SiteBoardBlockEntity extends SyncedBlockEntity {
    private String name = "";
    private int percent;
    private String status = "";
    /** Dvojice {@code surovina × 100 000 + kusy}. */
    private List<Integer> missing = List.of();

    public SiteBoardBlockEntity(BlockPos pos, BlockState state) {
        super(CivContent.SITE_BOARD_BE.get(), pos, state);
    }

    public String name() { return name; }
    public int percent() { return percent; }
    public String status() { return status; }
    public List<int[]> missing() { return missing.stream().map(v -> new int[]{v / 100_000, v % 100_000}).toList(); }

    public void show(String name, int percent, String status, List<int[]> lack) {
        List<Integer> packed = lack.stream().map(l -> l[0] * 100_000 + Math.min(99_999, l[1])).toList();
        if (name.equals(this.name) && percent == this.percent && status.equals(this.status) && packed.equals(missing)) return;
        this.name = name;
        this.percent = percent;
        this.status = status;
        this.missing = packed;
        sync();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        name = input.getStringOr("name", "");
        percent = input.getIntOr("percent", 0);
        status = input.getStringOr("status", "");
        missing = input.read("missing", Codec.INT.listOf()).orElse(List.of());
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("name", name);
        output.putInt("percent", percent);
        output.putString("status", status);
        output.store("missing", Codec.INT.listOf(), missing);
    }
}
