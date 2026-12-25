package sk.realms.economy.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Stav položeného terminálu: číslo v registri banky, majiteľ a nastavená cena. Peniaze tu nie sú –
 * platba je transakcia v účtovnej knihe. Pri rozbití sa údaje prenesú do predmetu (loot copy_components).
 */
public class PaymentTerminalBlockEntity extends BlockEntity {
    public static final long MAX_PRICE = 1_000_000_000L;

    private @Nullable TerminalData data;
    private long price;

    public PaymentTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(EconomyContent.PAYMENT_TERMINAL_BE.get(), pos, state);
    }

    public @Nullable TerminalData data() { return data; }

    public long price() { return price; }

    public void setPrice(long price) {
        this.price = Math.max(0, Math.min(MAX_PRICE, price));
        setChanged();
    }

    /** Len pre testy a review: priradí terminálu údaje bez položenia z predmetu. */
    public void setData(TerminalData data) {
        this.data = data;
        setChanged();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        data = input.read("terminal", TerminalData.CODEC).orElse(null);
        price = input.getLongOr("price", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (data != null) output.store("terminal", TerminalData.CODEC, data);
        output.putLong("price", price);
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        TerminalData fromItem = components.get(EconomyContent.TERMINAL_DATA.get());
        if (fromItem != null) data = fromItem;
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (data != null) components.set(EconomyContent.TERMINAL_DATA.get(), data);
    }
}
