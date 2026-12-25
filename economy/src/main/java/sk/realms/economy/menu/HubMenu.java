package sk.realms.economy.menu;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import sk.realms.economy.content.HubContent;
import sk.realms.economy.net.HubSnapshot;
import sk.realms.economy.world.HubService;

/** Podnikateľský zápisník: rozcestník firiem a služieb, ktorý sa otvára klávesom kdekoľvek. Bez slotov. */
public class HubMenu extends AbstractContainerMenu {
    private HubSnapshot.View view;

    public HubMenu(int containerId) { super(HubContent.MENU.get(), containerId); }

    public static void open(ServerPlayer sp) {
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new HubMenu(id), Component.translatable("container.realms_economy.hub")));
        if (!(sp.containerMenu instanceof HubMenu menu) || sp.connection == null || !sp.connection.hasChannel(HubSnapshot.TYPE)) return;
        PacketDistributor.sendToPlayer(sp, new HubSnapshot(menu.containerId, HubService.view(sp)));
    }

    /** Pošle čerstvý prehľad do otvoreného zápisníka; ak nie je otvorený, otvorí ho. */
    public static void refresh(ServerPlayer sp) { refresh(sp, null); }

    /** {@code said} = ako dopadlo to, čo hráč práve urobil. */
    public static void refresh(ServerPlayer sp, sk.realms.economy.world.EconomyService.@org.jspecify.annotations.Nullable Outcome said) {
        if (!(sp.containerMenu instanceof HubMenu menu) || sp.connection == null || !sp.connection.hasChannel(HubSnapshot.TYPE)) {
            open(sp);
            return;
        }
        HubSnapshot.View v = HubService.view(sp);
        if (said != null) {
            v.message = said.messageKey();
            v.messageAmount = said.amount();
            v.messageOk = said.ok();
        }
        PacketDistributor.sendToPlayer(sp, new HubSnapshot(menu.containerId, v));
    }

    public HubSnapshot.View view() { return view; }
    public void setView(HubSnapshot.View view) { this.view = view; }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return true; }
}
