package sk.realms.economy.menu;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.CentralBankContent;
import sk.realms.economy.net.CentralSnapshot;
import sk.realms.economy.world.CentralBankService;

/** Kniha centrálnej banky (stôl guvernéra, regály, písacie pulty, tabuľa so sadzbou). Len na čítanie. */
public class CentralBookMenu extends AbstractContainerMenu {
    public static final int RATE = 0, MONEY = 1, GUIDE = 2, ADVICE = 3;

    private final ContainerLevelAccess access;
    private @Nullable CentralSnapshot view;

    public CentralBookMenu(int id, Inventory inventory) { this(id, ContainerLevelAccess.NULL); }

    public CentralBookMenu(int id, ContainerLevelAccess access) {
        super(CentralBankContent.BOOK_MENU.get(), id);
        this.access = access;
    }

    public @Nullable CentralSnapshot view() { return view; }

    public void setView(CentralSnapshot view) { this.view = view; }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return CentralBankService.near(access, player); }
}
