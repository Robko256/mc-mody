package sk.realms.economy.menu;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.content.EconomyContent;
import sk.realms.economy.core.CentralBank;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.MarketRules;
import sk.realms.economy.net.BoardSnapshot;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.InvestService;
import sk.realms.economy.world.MarketService;

/** Menu mestskej nástenky: len čítanie verejných údajov (cenník, sadzba CB). Prepínanie záložiek a výber tovaru je na klientovi. */
public class BoardMenu extends AbstractContainerMenu {
    private final ContainerLevelAccess access;
    private BoardSnapshot snapshot;

    public BoardMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL);
    }

    public BoardMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(EconomyContent.BOARD_MENU.get(), containerId);
        this.access = access;
    }

    public BoardSnapshot snapshot() { return snapshot; }

    public void applySnapshot(BoardSnapshot snapshot) { this.snapshot = snapshot; }

    public void sendSnapshot(ServerPlayer sp) {
        BoardSnapshot s = buildSnapshot(sp);
        if (sp.connection == null || !sp.connection.hasChannel(BoardSnapshot.TYPE)) return;
        PacketDistributor.sendToPlayer(sp, s);
    }

    public BoardSnapshot buildSnapshot(ServerPlayer sp) {
        EconomyState state = EconomyService.state(sp.level().getServer());
        CityMarket market = state.market();
        MarketRules rules = MarketService.rules();
        List<List<Long>> history = new ArrayList<>();
        for (MarketGood g : rules.goods()) {
            List<Long> mids = new ArrayList<>();
            for (CityMarket.DayStat st : market.history(g.id())) mids.add(st.mid());
            mids.add(market.mid(g.id(), rules));
            history.add(mids);
        }
        List<Long> basket = new ArrayList<>();
        int days = market.history(rules.goods().getFirst().id()).size();
        for (int back = days - 1; back >= 0; back--) basket.add(market.basketIndexBps(back));
        CentralBank cb = state.centralBank();
        List<BoardSnapshot.Rate> rates = new ArrayList<>();
        for (CentralBank.RateRecord r : cb.rateHistory()) rates.add(new BoardSnapshot.Rate(r.day(), r.rateBps(), r.inflationBps()));
        int previous = rates.size() >= 2 ? rates.get(rates.size() - 2).rateBps() : EconomyConfig.baseRateBps();
        long rateDay = rates.isEmpty() ? 0 : rates.getLast().day();
        long inflation = rates.isEmpty() ? market.inflationBps(EconomyConfig.periodDays()) : rates.getLast().inflationBps();
        List<BoardSnapshot.News> news = new ArrayList<>();
        for (var e : InvestService.news(state, EconomyService.day(sp.level().getServer()), 8)) {
            boolean sector = e.type().equals("exchange_hint");
            news.add(new BoardSnapshot.News(e.gameDay(), e.type(), e.data().getOrDefault(sector ? "sector" : "name", e.data().getOrDefault("city", e.data().getOrDefault("kind", ""))), e.amount(),
                    Integer.parseInt(e.data().getOrDefault("text", "0"))));
        }
        return new BoardSnapshot(containerId, Math.max(EconomyService.day(sp.level().getServer()), state.lastProcessedDay()), MarketMenu.goodRows(market, rules, ""), history,
                cb.baseRateBps(), rates.isEmpty() ? cb.baseRateBps() : previous, rateDay, inflation, EconomyConfig.rateRules().targetBps(),
                EconomyConfig.periodDays(), basket, rates, news);
    }

    @Override
    public ItemStack quickMoveStack(Player clicker, int slotIndex) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player clicker) {
        return stillValid(access, clicker, EconomyContent.NOTICE_BOARD.get());
    }
}
