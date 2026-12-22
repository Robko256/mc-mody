package sk.realms.economy.menu;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import sk.realms.economy.content.ExchangeContent;
import sk.realms.economy.net.ExchangeRequest;
import sk.realms.economy.net.ExchangeSnapshot;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.InvestService;

/** Menu burzy (blok „Burza“). Bez slotov; akcie prichádzajú ako {@link ExchangeRequest} a vykoná ich server. */
public class ExchangeMenu extends AbstractContainerMenu {
    private final ContainerLevelAccess access;
    private ExchangeSnapshot.View view;
    private EconomyService.Outcome lastOutcome;
    private long sentDay = -1;

    public ExchangeMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL);
    }

    public ExchangeMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(ExchangeContent.EXCHANGE_MENU.get(), containerId);
        this.access = access;
    }

    public ExchangeSnapshot.View view() { return view; }
    public void setView(ExchangeSnapshot.View view) { this.view = view; }
    public EconomyService.Outcome lastOutcome() { return lastOutcome; }

    public void handle(ServerPlayer sp, ExchangeRequest r) {
        if (!stillValid(sp)) return;
        lastOutcome = InvestService.handle(sp, r);
        sendSnapshot(sp);
    }

    public void sendSnapshot(ServerPlayer sp) {
        sentDay = InvestService.lastDay(sp.level().getServer());
        if (sp.connection == null || !sp.connection.hasChannel(ExchangeSnapshot.TYPE)) return;
        PacketDistributor.sendToPlayer(sp, new ExchangeSnapshot(containerId, InvestService.view(sp, lastOutcome)));
    }

    /** Nový deň pri otvorenom okne: pošli nové ceny (kontrola je len porovnanie čísla). */
    public void refreshIfNewDay(ServerPlayer sp) {
        if (sentDay != InvestService.lastDay(sp.level().getServer())) sendSnapshot(sp);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ExchangeContent.EXCHANGE.get());
    }
}
