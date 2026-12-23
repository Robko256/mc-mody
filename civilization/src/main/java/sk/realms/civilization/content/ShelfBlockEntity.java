package sk.realms.civilization.content;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Regál skladu. Tovar v ňom je len obraz evidencie osady, blok sám nič nedrží. */
public class ShelfBlockEntity extends SyncedBlockEntity {
    public static final int PLACES = 8;
    private List<ItemStackTemplate> goods = List.of();

    public ShelfBlockEntity(BlockPos pos, BlockState state) {
        super(CivContent.SHELF_BE.get(), pos, state);
    }

    public List<ItemStackTemplate> goods() { return goods; }

    public void show(List<ItemStackTemplate> now) {
        if (now.equals(goods)) return;
        goods = List.copyOf(now);
        sync();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        goods = input.read("goods", ItemStackTemplate.CODEC.listOf()).orElse(List.of());
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("goods", ItemStackTemplate.CODEC.listOf(), goods);
    }
}
