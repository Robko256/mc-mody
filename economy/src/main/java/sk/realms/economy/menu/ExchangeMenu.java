package sk.realms.economy.menu;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import sk.realms.economy.content.ExchangeContent;
import sk.realms.economy.net.ExchangeRequest;
import sk.realms.economy.net.ExchangeSnapshot;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.InvestService;

/** Menu burzy: pri kurzovej tabuli, alebo na diaľku z maklérskej knihy. Bez slotov; akcie prichádzajú ako {@link ExchangeRequest} a vykoná ich server. */
public class ExchangeMenu extends AbstractContainerMenu {
    private final ContainerLevelAccess access;
    private final boolean remote;
    /** Spoločnosť, ktorej fondy okno ukazuje; {@code null} = obyčajná burza. */
    private String company;
    private ExchangeSnapshot.View view;
    private EconomyService.Outcome lastOutcome;
    private long sentDay = -1;

    public ExchangeMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL);
    }

    public ExchangeMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
        this(ExchangeContent.EXCHANGE_MENU.get(), containerId, access, false);
    }

    private ExchangeMenu(MenuType<ExchangeMenu> type, int containerId, ContainerLevelAccess access, boolean remote) {
        super(type, containerId);
        this.access = access;
        this.remote = remote;
    }

    /** Okno z maklérskej knihy. */
    public static ExchangeMenu remote(int containerId, Inventory inventory) {
        return new ExchangeMenu(ExchangeContent.BROKER_MENU.get(), containerId, ContainerLevelAccess.NULL, true);
    }

    /** Fondy vlastnej investičnej spoločnosti: otvoria sa odkiaľkoľvek. */
    public static ExchangeMenu desk(int containerId, Inventory inventory, String company) {
        ExchangeMenu m = new ExchangeMenu(ExchangeContent.FUND_DESK_MENU.get(), containerId, ContainerLevelAccess.NULL, false);
        m.company = company;
        return m;
    }

    public static void openDesk(ServerPlayer sp, String company) {
        sp.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inventory, p) -> desk(id, inventory, company), net.minecraft.network.chat.Component.translatable("realms_economy.trade.investment_company")));
        if (sp.containerMenu instanceof ExchangeMenu menu) menu.sendSnapshot(sp);
    }

    public boolean isRemote() { return remote; }

    public ExchangeSnapshot.View view() { return view; }
    public void setView(ExchangeSnapshot.View view) { this.view = view; }
    public EconomyService.Outcome lastOutcome() { return lastOutcome; }

    public void handle(ServerPlayer sp, ExchangeRequest r) {
        if (!stillValid(sp)) return;
        draft = r.action() == ExchangeRequest.PREVIEW && !remote ? r : null;
        lastOutcome = draft != null ? null : InvestService.handle(sp, r, remote);
        sendSnapshot(sp);
    }

    private ExchangeRequest draft;

    public void sendSnapshot(ServerPlayer sp) {
        sentDay = InvestService.lastDay(sp.level().getServer());
        if (sp.connection == null || !sp.connection.hasChannel(ExchangeSnapshot.TYPE)) return;
        ExchangeSnapshot.View v = InvestService.view(sp, lastOutcome, remote);
        if (company != null) v.focus = company;
        if (draft != null) InvestService.preview(sp, v, draft);
        PacketDistributor.sendToPlayer(sp, new ExchangeSnapshot(containerId, v));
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
        if (company != null || remote) return true;
        return stillValid(access, player, ExchangeContent.EXCHANGE.get());
    }
}
