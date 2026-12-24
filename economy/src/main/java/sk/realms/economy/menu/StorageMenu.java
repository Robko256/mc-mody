package sk.realms.economy.menu;

import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import sk.realms.economy.content.BuildingContent;

/** Regál, sejf alebo schránka v budove: 27 miest vľavo, inventár vpravo. */
public class StorageMenu extends AbstractContainerMenu {
    public static final int SIZE = 27, BOX_X = 21, BOX_Y = 74;
    private final Predicate<Player> valid;

    public StorageMenu(int id, Inventory inventory) { this(id, inventory, new SimpleContainer(SIZE), p -> true); }

    public StorageMenu(int id, Inventory inventory, Container box, Predicate<Player> valid) {
        super(BuildingContent.STORAGE_MENU.get(), id);
        this.valid = valid;
        for (int i = 0; i < SIZE; i++) {
            addSlot(new Slot(box, i, BOX_X + i % 9 * 18, BOX_Y + i / 9 * 18) {
                @Override public boolean mayPlace(ItemStack stack) { return stack.canFitInsideContainerItems(); }
            });
        }
        addStandardInventorySlots(inventory, CounterMenu.INVENTORY_X, CounterMenu.INVENTORY_Y);
    }

    public static void open(ServerPlayer p, Component title, Container box, Predicate<Player> valid) {
        p.openMenu(new SimpleMenuProvider((id, inv, x) -> new StorageMenu(id, inv, box, valid), title));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), before = stack.copy();
        if (index < SIZE ? !moveItemStackTo(stack, SIZE, SIZE + 36, true) : !moveItemStackTo(stack, 0, SIZE, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return before;
    }

    @Override public boolean stillValid(Player player) { return valid.test(player); }
}
