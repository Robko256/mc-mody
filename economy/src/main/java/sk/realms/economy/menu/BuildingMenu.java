package sk.realms.economy.menu;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.BuildingContent;
import sk.realms.economy.net.BuildingRequest;
import sk.realms.economy.net.BuildingSnapshot;
import sk.realms.economy.world.VenueAccess;
import sk.realms.economy.world.VenueData;

/** Správa budovy: prevádzka, kto smie dnu a záznam. Otvára sa pri stole šéfa alebo zo zápisníka. */
public class BuildingMenu extends AbstractContainerMenu {
    private VenueData.@Nullable Site site;
    private BuildingSnapshot.View view;

    public BuildingMenu(int id) { super(BuildingContent.BUILDING_MENU.get(), id); }

    public static void open(ServerPlayer p, VenueData.Site site) {
        if (!VenueAccess.manages(p, site)) return;
        p.openMenu(new SimpleMenuProvider((id, inv, x) -> {
            BuildingMenu m = new BuildingMenu(id);
            m.site = site;
            return m;
        }, Component.translatable("container.realms_economy.building")));
        if (p.containerMenu instanceof BuildingMenu m) m.send(p);
    }

    public BuildingSnapshot.View view() { return view; }
    public void setView(BuildingSnapshot.View view) { this.view = view; }

    public void handle(ServerPlayer p, BuildingRequest r) {
        if (!stillValid(p)) return;
        VenueAccess.handle(p, site, r);
        send(p);
    }

    private void send(ServerPlayer p) {
        view = VenueAccess.view(p.level().getServer(), site);
        if (p.connection != null && p.connection.hasChannel(BuildingSnapshot.TYPE)) PacketDistributor.sendToPlayer(p, new BuildingSnapshot(containerId, view));
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return !(player instanceof ServerPlayer p) || site != null && site.done() && VenueAccess.manages(p, site); }
}
