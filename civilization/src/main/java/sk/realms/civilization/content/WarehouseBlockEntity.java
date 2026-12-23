package sk.realms.civilization.content;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Skladový pult: prístup k evidencii zásob osady. Tovar zo skladov míľnika C1 sa pri načítaní presunie do evidencie. */
public class WarehouseBlockEntity extends BlockEntity {
    private final NonNullList<ItemStack> old = NonNullList.withSize(54, ItemStack.EMPTY);

    public WarehouseBlockEntity(BlockPos pos, BlockState state) {
        super(CivContent.WAREHOUSE_BE.get(), pos, state);
    }

    /** Vydá obsah starého skladu; druhýkrát už nič. */
    public List<ItemStack> takeOld() {
        List<ItemStack> out = old.stream().filter(s -> !s.isEmpty()).map(ItemStack::copy).toList();
        if (!out.isEmpty()) {
            old.clear();
            setChanged();
        }
        return out;
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        old.clear();
        ContainerHelper.loadAllItems(input, old);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (old.stream().anyMatch(s -> !s.isEmpty())) ContainerHelper.saveAllItems(output, old);
    }
}
