package sk.realms.elite.menu;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.core.Order;
import sk.realms.elite.net.EliteNetwork;
import sk.realms.elite.net.EliteView;
import sk.realms.elite.world.EliteService;

/** Súkromné okno zakladateľa bez slotov: podoba, palica a sedem pozícií Elity. */
public class EliteMenu extends AbstractContainerMenu {
    private @Nullable EliteView view;
    private String message = "";

    public EliteMenu(int containerId) { super(EliteContent.MENU.get(), containerId); }

    public static void open(ServerPlayer sp) {
        if (!EliteService.founder(sp)) return;
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new EliteMenu(id), Component.translatable("container.realms_elite.founder")));
        if (sp.containerMenu instanceof EliteMenu m) m.send(sp);
    }

    public @Nullable EliteView view() { return view; }

    public void setView(EliteView view) { this.view = view; }

    public void handle(ServerPlayer sp, EliteNetwork.Action action, int number) {
        if (!EliteService.founder(sp)) return;
        message = "";
        switch (action) {
            case CHANGE -> {
                // Premenu je vidno vo svete, nie v okne.
                if (EliteService.change(sp) == Order.Refusal.NONE) {
                    sp.closeContainer();
                    return;
                }
            }
            case LOOK -> EliteService.look(sp, number);
            case CANE -> EliteService.cane(sp);
            case RELEASE -> {
                if (EliteService.release(sp) == null) message = "realms_elite.cane.empty";
            }
        }
        send(sp);
    }

    public void send(ServerPlayer sp) {
        if (sp.connection == null || !sp.connection.hasChannel(EliteNetwork.Snapshot.TYPE)) return;
        PacketDistributor.sendToPlayer(sp, new EliteNetwork.Snapshot(containerId, EliteNetwork.GSON.toJson(view(sp, message))));
    }

    public static EliteView view(ServerPlayer sp, String message) {
        MinecraftServer server = sp.level().getServer();
        Order o = EliteService.order(server);
        EliteView v = new EliteView();
        v.founder = o.isFounder(sp.getUUID());
        v.capacity = Order.CANE;
        v.message = message;
        if (!v.founder) return v;
        Order.Member m = o.member(sp.getUUID());
        v.magic = m.magic;
        v.look = m.look;
        v.changed = m.changed;
        v.changing = EliteService.changing(sp);
        v.cane.addAll(m.cane);
        for (String seat : o.seats) {
            ServerPlayer who = seat.isEmpty() ? null : server.getPlayerList().getPlayer(java.util.UUID.fromString(seat));
            v.seats.add(seat.isEmpty() ? "" : who == null ? "?" : who.getGameProfile().name());
        }
        return v;
    }


    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return true; }
}
