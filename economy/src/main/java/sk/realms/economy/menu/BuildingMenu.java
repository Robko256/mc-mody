package sk.realms.economy.menu;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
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
    /** Čo okno spravuje: budova podniku, trezorové dvere alebo sejf. */
    public interface Target {
        boolean valid(ServerPlayer p);
        BuildingSnapshot.View view(MinecraftServer server);
        void handle(ServerPlayer p, BuildingRequest r);
    }

    private @Nullable Target target;
    private BuildingSnapshot.View view;

    public BuildingMenu(int id) { super(BuildingContent.BUILDING_MENU.get(), id); }

    public static void open(ServerPlayer p, VenueData.Site site) {
        if (!VenueAccess.manages(p, site)) return;
        open(p, Component.translatable("container.realms_economy.building"), new Target() {
            @Override public boolean valid(ServerPlayer x) { return site.done() && VenueAccess.manages(x, site); }
            @Override public BuildingSnapshot.View view(MinecraftServer server) { return VenueAccess.view(server, site); }
            @Override public void handle(ServerPlayer x, BuildingRequest r) { VenueAccess.handle(x, site, r); }
        });
    }

    public static void open(ServerPlayer p, Component title, Target target) {
        p.openMenu(new SimpleMenuProvider((id, inv, x) -> {
            BuildingMenu m = new BuildingMenu(id);
            m.target = target;
            return m;
        }, title));
        if (p.containerMenu instanceof BuildingMenu m) m.send(p);
    }

    public BuildingSnapshot.View view() { return view; }
    public void setView(BuildingSnapshot.View view) { this.view = view; }

    public void handle(ServerPlayer p, BuildingRequest r) {
        if (!stillValid(p)) return;
        target.handle(p, r);
        send(p);
    }

    private void send(ServerPlayer p) {
        view = target.view(p.level().getServer());
        if (p.connection != null && p.connection.hasChannel(BuildingSnapshot.TYPE)) PacketDistributor.sendToPlayer(p, new BuildingSnapshot(containerId, view));
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return !(player instanceof ServerPlayer p) || target != null && target.valid(p); }
}
