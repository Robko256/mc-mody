package sk.realms.civilization.menu;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.net.FolkSnapshot;
import sk.realms.civilization.world.FolkService;

/** Okno „Ľudia a ty“: kto si hráča pamätá, reči v meste a životy ľudí. Bez slotov, len na čítanie. */
public class FolkMenu extends AbstractContainerMenu {
    private FolkSnapshot.@Nullable View view;

    public FolkMenu(int containerId) { super(CivContent.FOLK_MENU.get(), containerId); }

    public static void open(ServerPlayer sp) {
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new FolkMenu(id), Component.translatable("container.realms_civilization.folk")));
        if (sp.containerMenu instanceof FolkMenu m && sp.connection != null && sp.connection.hasChannel(FolkSnapshot.TYPE)) PacketDistributor.sendToPlayer(sp, new FolkSnapshot(m.containerId, FolkService.view(sp)));
    }

    public FolkSnapshot.@Nullable View view() { return view; }
    public void setView(FolkSnapshot.View view) { this.view = view; }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return true; }
}
