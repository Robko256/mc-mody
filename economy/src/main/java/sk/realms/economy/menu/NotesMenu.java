package sk.realms.economy.menu;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.BanknoteItem;
import sk.realms.economy.content.CentralBankContent;
import sk.realms.economy.content.EconomyContent;
import sk.realms.economy.core.Denomination;
import sk.realms.economy.world.CentralBankService;

/**
 * Výmena bankoviek pri okienku CB: jedna bankovka za desať nižších alebo desať za jednu vyššiu. Hodnota hotovosti sa nemení,
 * preto sa účtovnej knihy netýka. Vymení sa len toľko, koľko sa zmestí do inventára.
 */
public class NotesMenu extends AbstractContainerMenu {
    public static final int SPLIT = 0, MERGE = 1;
    public static final int INPUT_X = 212, INPUT_Y = 26;

    private final ContainerLevelAccess access;
    private final Inventory inventory;
    private final SimpleContainer input = new SimpleContainer(1);

    public NotesMenu(int id, Inventory inventory) { this(id, inventory, ContainerLevelAccess.NULL); }

    public NotesMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        super(CentralBankContent.NOTES_MENU.get(), id);
        this.access = access;
        this.inventory = inventory;
        addSlot(new Slot(input, 0, INPUT_X, INPUT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) { return stack.getItem() instanceof BanknoteItem; }
        });
        addStandardInventorySlots(inventory, CounterMenu.INVENTORY_X, CounterMenu.INVENTORY_Y);
    }

    public ItemStack inputStack() { return input.getItem(0); }

    /** Bankovka po výmene; {@code null} = tadiaľ sa meniť nedá. */
    public static @Nullable Denomination result(ItemStack in, int button) {
        if (!(in.getItem() instanceof BanknoteItem note)) return null;
        Denomination[] all = Denomination.values();
        for (int i = 0; i < all.length; i++) {
            if (all[i].value() != note.value()) continue;
            int to = i + (button == SPLIT ? -1 : 1);
            return to < 0 || to >= all.length || button == MERGE && in.getCount() < 10 ? null : all[to];
        }
        return null;
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (player.level().isClientSide() || !stillValid(player) || button != SPLIT && button != MERGE) return false;
        ItemStack in = input.getItem(0);
        Denomination to = result(in, button);
        if (to == null) return false;
        Item item = EconomyContent.coin(to);
        int give = button == SPLIT ? 10 : 1, take = button == SPLIT ? 1 : 10;
        int times = Math.min(in.getCount() / take, room(item) / give);
        if (times <= 0) return false;
        in.shrink(times * take);
        input.setChanged();
        for (int left = times * give; left > 0; ) {
            ItemStack out = new ItemStack(item, Math.min(left, item.getDefaultMaxStackSize()));
            left -= out.getCount();
            inventory.placeItemBackInInventory(out);
        }
        broadcastChanges();
        return true;
    }

    private int room(Item item) {
        int free = 0;
        for (ItemStack s : inventory.getNonEquipmentItems()) {
            if (s.isEmpty()) free += item.getDefaultMaxStackSize();
            else if (ItemStack.isSameItemSameComponents(s, new ItemStack(item))) free += Math.max(0, s.getMaxStackSize() - s.getCount());
        }
        return free;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), before = stack.copy();
        if (index == 0 ? !moveItemStackTo(stack, 1, 37, true) : !moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return before;
    }

    @Override
    public boolean stillValid(Player player) { return CentralBankService.near(access, player); }

    @Override
    public void removed(Player player) {
        super.removed(player);
        access.execute((level, pos) -> clearContainer(player, input));
    }
}
