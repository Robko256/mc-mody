package sk.realms.civilization.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Čo je na plagáte: tvár a meno (len keď ich svedok videl), kabát, pokuta a zločin. */
public class WantedPosterBlockEntity extends SyncedBlockEntity {
    private String who = "", name = "", coat = "";
    private long fine;
    private int crime;

    public WantedPosterBlockEntity(BlockPos pos, BlockState state) { super(CivContent.WANTED_POSTER_BE.get(), pos, state); }

    public String who() { return who; }
    public String name() { return name; }
    public String coat() { return coat; }
    public long fine() { return fine; }
    public int crime() { return crime; }

    public void show(String who, String name, String coat, long fine, int crime) {
        this.who = who;
        this.name = name;
        this.coat = coat;
        this.fine = fine;
        this.crime = crime;
        sync();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        who = input.getStringOr("who", "");
        name = input.getStringOr("name", "");
        coat = input.getStringOr("coat", "");
        fine = input.getLongOr("fine", 0);
        crime = input.getIntOr("crime", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("who", who);
        output.putString("name", name);
        output.putString("coat", coat);
        output.putLong("fine", fine);
        output.putInt("crime", crime);
    }
}
