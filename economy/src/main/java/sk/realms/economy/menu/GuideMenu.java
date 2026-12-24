package sk.realms.economy.menu;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.GuideContent;
import sk.realms.economy.net.GuideSnapshot;

/** Sprievodca REALMS: otvára sa z knihy alebo príkazom, kdekoľvek. Len na čítanie. */
public class GuideMenu extends AbstractContainerMenu {
    private @Nullable GuideSnapshot view;

    public GuideMenu(int id, Inventory inventory) { super(GuideContent.MENU.get(), id); }

    public @Nullable GuideSnapshot view() { return view; }

    public void setView(GuideSnapshot view) { this.view = view; }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return true; }
}
