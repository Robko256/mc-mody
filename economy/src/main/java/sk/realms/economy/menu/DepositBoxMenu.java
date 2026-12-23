package sk.realms.economy.menu;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import sk.realms.economy.config.CentralConfig;
import sk.realms.economy.content.CentralBankContent;
import sk.realms.economy.world.CentralBankData;
import sk.realms.economy.world.CentralBankService;

/** Bezpečnostná schránka hráča v trezore CB: 27 miest, každý vidí len svoju. Prvé otvorenie sa raz zaplatí z účtu. */
public class DepositBoxMenu extends AbstractContainerMenu {
    public static final int RENT = 0;
    public static final int BOX_X = 21, BOX_Y = 74;
    /** Stav pre klienta: 0 = neprenajatá, 1 = prenajatá, 2 = na účte je málo peňazí. */
    public static final int FREE = 0, RENTED = 1, POOR = 2;

    private final ContainerLevelAccess access;
    /** Uložená schránka hráča; do zaplatenia dočasný prázdny priečinok. */
    private Container box;
    private final DataSlot state = addDataSlot(DataSlot.standalone());
    private final DataSlot fee = addDataSlot(DataSlot.standalone());

    public DepositBoxMenu(int id, Inventory inventory) { this(id, inventory, ContainerLevelAccess.NULL, new SimpleContainer(CentralBankData.BOX_SIZE)); }

    public DepositBoxMenu(int id, Inventory inventory, ContainerLevelAccess access, Container box) {
        super(CentralBankContent.BOX_MENU.get(), id);
        this.access = access;
        this.box = box;
        if (inventory.player instanceof ServerPlayer sp) {
            state.set(CentralBankData.get(sp.level().getServer()).rented(sp.getUUID()) ? RENTED : FREE);
            fee.set((int) CentralConfig.boxFee());
        }
        for (int i = 0; i < CentralBankData.BOX_SIZE; i++) {
            addSlot(new Slot(box, i, BOX_X + i % 9 * 18, BOX_Y + i / 9 * 18) {
                @Override public ItemStack getItem() { return DepositBoxMenu.this.box.getItem(index); }
                @Override public void set(ItemStack stack) {
                    DepositBoxMenu.this.box.setItem(index, stack);
                    setChanged();
                }
                @Override public void setChanged() { DepositBoxMenu.this.box.setChanged(); }
                @Override public ItemStack remove(int amount) { return DepositBoxMenu.this.box.removeItem(index, amount); }
                @Override public boolean mayPlace(ItemStack stack) { return rented() && stack.canFitInsideContainerItems(); }
                @Override public boolean mayPickup(Player player) { return rented(); }
                @Override public boolean isActive() { return rented(); }
            });
        }
        addStandardInventorySlots(inventory, CounterMenu.INVENTORY_X, CounterMenu.INVENTORY_Y);
    }

    /** Po zaplatení sa sloty prepoja na uloženú schránku. */
    public void connect(Container saved) { box = saved; }

    public boolean rented() { return state.get() == RENTED; }
    public int state() { return state.get(); }
    public int fee() { return fee.get(); }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (!(player instanceof ServerPlayer sp) || button != RENT || rented() || !stillValid(player)) return false;
        state.set(CentralBankService.rentBox(sp) ? RENTED : POOR);
        broadcastChanges();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!rented() || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), before = stack.copy();
        int n = CentralBankData.BOX_SIZE;
        if (index < n ? !moveItemStackTo(stack, n, n + 36, true) : !moveItemStackTo(stack, 0, n, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return before;
    }

    @Override
    public boolean stillValid(Player player) { return CentralBankService.near(access, player); }
}
