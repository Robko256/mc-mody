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

/** Appka centrálnej banky; otvorí ju hlavné menu aj stôl a tabuľa v starej budove. */
public class CentralBookMenu extends AbstractContainerMenu {
    private final ContainerLevelAccess access;
    private CentralSnapshot.@Nullable View view;

    public CentralBookMenu(int id, Inventory inventory) { this(id, ContainerLevelAccess.NULL); }

    public CentralBookMenu(int id, ContainerLevelAccess access) {
        super(CentralBankContent.BOOK_MENU.get(), id);
        this.access = access;
    }

    public CentralSnapshot.@Nullable View view() { return view; }

    public void setView(CentralSnapshot.View view) { this.view = view; }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return CentralBankService.near(access, player); }
}
