package sk.realms.economy.menu;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import sk.realms.economy.content.EconomyContent;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.MarketRules;
import sk.realms.economy.net.MarketRequest;
import sk.realms.economy.net.MarketSnapshot;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.MarketService;

/**
 * Menu trhoviska (trhový stánok). Nemá vlastné sloty – tovar sa berie z inventára alebo skladu trhoviska a kúpený
 * čaká v sklade. Výber tovaru, vyzdvihnutie a zrušenie objednávky sú tlačidlá menu; obchody s napísaným množstvom
 * a cenou prichádzajú cez {@link MarketRequest}. Všetko overuje server.
 */
public class MarketMenu extends AbstractContainerMenu {
    public static final int BUTTON_COLLECT = 1;
    /** Otvorí dodávky vopred. */
    public static final int BUTTON_FORWARD = 2;
    /** Výber tovaru: 100 + poradie v katalógu. */
    public static final int BUTTON_SELECT = 100;
    /** Zrušenie objednávky: 200 + poradie v zozname „moje objednávky“ (ako ho naposledy poslal server). */
    public static final int BUTTON_CANCEL = 200;

    public static final int INVENTORY_X = 217;
    public static final int INVENTORY_Y = 118;

    private final ContainerLevelAccess access;
    private final Player player;
    private MarketSnapshot snapshot;
    private EconomyService.Outcome lastOutcome;
    private int selected;
    /** ID objednávok v poradí, v akom ich videl klient (zrušenie podľa poradia). */
    private List<Long> shownOrders = List.of();

    public MarketMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL);
    }

    public MarketMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(EconomyContent.MARKET_MENU.get(), containerId);
        this.access = access;
        this.player = inventory.player;
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
    }

    /** Miesto stánku; prázdne = okno bez bloku. */
    public String where() { return access.evaluate(sk.realms.economy.world.CommerceService::key).orElse(""); }

    public MarketSnapshot snapshot() { return snapshot; }

    public void applySnapshot(MarketSnapshot snapshot) { this.snapshot = snapshot; }

    public int selected() { return selected; }

    @Override
    public boolean clickMenuButton(Player clicker, int buttonId) {
        if (!(clicker instanceof ServerPlayer sp) || !stillValid(clicker)) return false;
        int goods = MarketService.rules().goods().size();
        if (buttonId == BUTTON_FORWARD) {
            access.execute((level, pos) -> CommerceMenu.open(sp, CommerceMenu.Kind.FORWARD, level, pos));
            return true;
        }
        if (buttonId >= BUTTON_SELECT && buttonId < BUTTON_SELECT + goods) {
            selected = buttonId - BUTTON_SELECT;
            lastOutcome = null;
        } else if (buttonId == BUTTON_COLLECT) {
            lastOutcome = MarketService.collect(sp, selected);
        } else if (buttonId >= BUTTON_CANCEL && buttonId < BUTTON_CANCEL + shownOrders.size()) {
            lastOutcome = MarketService.cancel(sp, shownOrders.get(buttonId - BUTTON_CANCEL));
        } else {
            return false;
        }
        done(sp);
        return true;
    }

    /** Obchod s napísaným množstvom a cenou (cena 0 = okamžite bez limitu). */
    public boolean request(ServerPlayer sp, MarketRequest r) {
        if (!stillValid(sp) || !r.valid()) return false;
        lastOutcome = switch (r.action()) {
            case MarketRequest.BUY -> MarketService.buy(sp, selected, r.units(), r.price());
            case MarketRequest.SELL -> MarketService.sell(sp, selected, r.units(), r.price());
            case MarketRequest.ORDER_BUY -> MarketService.order(sp, selected, CityMarket.Side.BUY, r.units(), r.price());
            case MarketRequest.ORDER_SELL -> MarketService.order(sp, selected, CityMarket.Side.SELL, r.units(), r.price());
            default -> null;
        };
        done(sp);
        return true;
    }

    /** Pre testy: posledný výsledok akcie. */
    public EconomyService.Outcome lastOutcome() { return lastOutcome; }

    private void done(ServerPlayer sp) {
        MarketService.markDirty(sp);
        broadcastChanges();
        sendSnapshot(sp);
    }

    public void sendSnapshot(ServerPlayer sp) {
        MarketSnapshot s = buildSnapshot(sp);
        if (sp.connection == null || !sp.connection.hasChannel(MarketSnapshot.TYPE)) return;
        PacketDistributor.sendToPlayer(sp, s);
    }

    public MarketSnapshot buildSnapshot(ServerPlayer sp) {
        EconomyState state = EconomyService.state(sp.level().getServer());
        CityMarket market = state.market();
        MarketRules rules = MarketService.rules();
        String owner = sp.getUUID().toString();
        List<MarketSnapshot.Good> goods = goodRows(market, rules, owner);
        selected = Math.max(0, Math.min(goods.size() - 1, selected));
        String good = rules.goods().get(selected).id();
        List<MarketSnapshot.Level> sellers = new ArrayList<>();
        for (CityMarket.Level l : market.depth(good, CityMarket.Side.SELL, 3)) sellers.add(new MarketSnapshot.Level(l.price(), l.qty()));
        List<MarketSnapshot.Level> buyers = new ArrayList<>();
        for (CityMarket.Level l : market.depth(good, CityMarket.Side.BUY, 3)) buyers.add(new MarketSnapshot.Level(l.price(), l.qty()));
        List<MarketSnapshot.MyOrder> mine = new ArrayList<>();
        List<Long> ids = new ArrayList<>();
        for (CityMarket.Order o : market.ordersOf(owner)) {
            mine.add(new MarketSnapshot.MyOrder(o.id(), rules.indexOf(o.good()), o.side() == CityMarket.Side.BUY ? 0 : 1, o.price(), o.remaining(), o.day()));
            ids.add(o.id());
        }
        shownOrders = ids;
        EconomyService.Outcome o = lastOutcome;
        return new MarketSnapshot(containerId, EconomyService.day(sp.level().getServer()), EconomyService.account(sp).balance(), selected,
                MarketService.ctx(sp).venue().city() ? rules.feeBps() : MarketService.ctx(sp).venue().feeBps(), goods, sellers, buyers, mine, rules.maxOrders(),
                o == null ? "" : o.messageKey(), o == null ? 0 : o.amount(), o == null ? 0 : o.units(), o != null && o.ok());
    }

    /** Riadky cenníka (spoločné s nástenkou). {@code owner} = čí sklad ukázať (prázdne = nikoho). */
    public static List<MarketSnapshot.Good> goodRows(CityMarket market, MarketRules rules, String owner) {
        List<MarketSnapshot.Good> goods = new ArrayList<>();
        for (MarketGood g : rules.goods()) {
            goods.add(new MarketSnapshot.Good(g.id(), market.ask(g.id(), rules), market.bid(g.id(), rules), market.mid(g.id(), rules),
                    market.stockLevel(g.id(), rules), market.changeBps(g.id(), 7, rules), owner.isEmpty() ? 0 : market.warehouseOf(owner, g.id())));
        }
        return goods;
    }

    @Override
    public ItemStack quickMoveStack(Player clicker, int slotIndex) {
        ItemStack moved = ItemStack.EMPTY;
        Slot slot = slots.get(slotIndex);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            moved = stack.copy();
            if (slotIndex < 27) {
                if (!moveItemStackTo(stack, 27, 36, false)) return ItemStack.EMPTY;
            } else if (!moveItemStackTo(stack, 0, 27, false)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
            if (stack.getCount() == moved.getCount()) return ItemStack.EMPTY;
            slot.onTake(clicker, stack);
        }
        return moved;
    }

    @Override
    public boolean stillValid(Player clicker) {
        return stillValid(access, clicker, EconomyContent.MARKET_STALL.get());
    }
}
