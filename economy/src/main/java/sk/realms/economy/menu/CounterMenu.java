package sk.realms.economy.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.content.CoinItem;
import sk.realms.economy.content.EconomyContent;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.BuybackRule;
import sk.realms.economy.core.CentralBank;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Transaction;
import sk.realms.economy.net.CounterSnapshot;
import sk.realms.economy.world.EconomyService;

/**
 * Menu pokladne centrálnej banky. Jeden vstupný slot (mince na vklad alebo suroviny na výkup) a tlačidlá.
 * Všetky akcie vykonáva server v {@link #clickMenuButton}; klient len zobrazuje {@link CounterSnapshot}.
 */
public class CounterMenu extends AbstractContainerMenu {
    public static final int BUTTON_INPUT = 0;
    /** Tlačidlá výberu: ID 1–4 = 1, 10, 100, 1000 zl. */
    public static final long[] WITHDRAW_AMOUNTS = {1, 10, 100, 1000};
    public static final int INPUT_X = 130;
    public static final int INPUT_Y = 18;
    public static final int INVENTORY_X = 44;
    public static final int INVENTORY_Y = 164;

    private final ContainerLevelAccess access;
    private final Player player;
    private final SimpleContainer input = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            CounterMenu.this.slotsChanged(this);
        }
    };
    private CounterSnapshot snapshot;
    private EconomyService.Outcome lastOutcome;

    /** Klientsky konštruktor. */
    public CounterMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL);
    }

    public CounterMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(EconomyContent.COUNTER_MENU.get(), containerId);
        this.access = access;
        this.player = inventory.player;
        addSlot(new Slot(input, 0, INPUT_X, INPUT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return accepts(stack);
            }
        });
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
    }

    public static boolean accepts(ItemStack stack) {
        return stack.getItem() instanceof CoinItem || EconomyConfig.buybackRules().containsKey(EconomyService.itemId(stack));
    }

    public ItemStack inputStack() {
        return input.getItem(0);
    }

    public CounterSnapshot snapshot() {
        return snapshot;
    }

    public void applySnapshot(CounterSnapshot snapshot) {
        this.snapshot = snapshot;
    }

    @Override
    public boolean clickMenuButton(Player clicker, int buttonId) {
        if (!(clicker instanceof ServerPlayer serverPlayer) || !stillValid(clicker)) return false;
        if (buttonId == BUTTON_INPUT) {
            ItemStack stack = input.getItem(0);
            lastOutcome = stack.getItem() instanceof CoinItem
                    ? EconomyService.depositCoins(serverPlayer, stack)
                    : EconomyService.sell(serverPlayer, stack);
            input.setChanged();
        } else if (buttonId >= 1 && buttonId <= WITHDRAW_AMOUNTS.length) {
            lastOutcome = EconomyService.withdraw(serverPlayer, WITHDRAW_AMOUNTS[buttonId - 1]);
        } else {
            return false;
        }
        broadcastChanges();
        sendSnapshot(serverPlayer);
        return true;
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (player instanceof ServerPlayer serverPlayer && serverPlayer.containerMenu == this) sendSnapshot(serverPlayer);
    }

    /** Pošle klientovi aktuálny stav účtu, výpis a ponuku CB. */
    public void sendSnapshot(ServerPlayer serverPlayer) {
        // Klient bez modu (alebo testovací hráč) kanál nemá – stav sa mu len neposiela, logika beží ďalej.
        if (serverPlayer.connection == null || !serverPlayer.connection.hasChannel(CounterSnapshot.TYPE)) return;
        PacketDistributor.sendToPlayer(serverPlayer, buildSnapshot(serverPlayer));
    }

    public CounterSnapshot buildSnapshot(ServerPlayer serverPlayer) {
        EconomyState state = EconomyService.state(serverPlayer.level().getServer());
        Account account = EconomyService.account(serverPlayer);
        long day = EconomyService.day(serverPlayer.level().getServer());

        int kind = CounterSnapshot.INPUT_NONE;
        long amount = 0;
        int units = 0;
        int remaining = 0;
        ItemStack stack = input.getItem(0);
        if (!stack.isEmpty()) {
            if (stack.getItem() instanceof CoinItem) {
                kind = CounterSnapshot.INPUT_COINS;
                amount = EconomyService.coinValue(stack);
            } else {
                BuybackRule rule = EconomyService.ruleFor(stack);
                if (rule == null || rule.weeklyLimit() == 0) {
                    kind = CounterSnapshot.INPUT_REFUSED;
                } else {
                    CentralBank.Quote quote = EconomyService.quote(serverPlayer, rule, stack.getCount());
                    kind = quote.accepted() > 0 ? CounterSnapshot.INPUT_SELL : CounterSnapshot.INPUT_LIMIT;
                    amount = quote.total();
                    units = quote.accepted();
                    remaining = quote.remaining();
                }
            }
        }

        List<CounterSnapshot.Line> lines = new ArrayList<>();
        for (Transaction tx : state.ledger().statement(account.id(), EconomyConfig.statementLines())) {
            lines.add(new CounterSnapshot.Line(tx.gameDay(), tx.type().ordinal(), tx.netFor(account.id())));
        }
        List<CounterSnapshot.Rate> rates = new ArrayList<>();
        for (Map.Entry<String, BuybackRule> e : EconomyConfig.buybackRules().entrySet()) {
            CentralBank.Quote q = EconomyService.quote(serverPlayer, e.getValue(), 0);
            rates.add(new CounterSnapshot.Rate(e.getKey(), q.nextUnitPrice(), q.remaining(), e.getValue().weeklyLimit()));
        }
        EconomyService.Outcome o = lastOutcome;
        return new CounterSnapshot(containerId, day, account.balance(), state.centralBank().baseRateBps(),
                kind, amount, units, remaining, lines, rates,
                o == null ? "" : o.messageKey(), o == null ? 0 : o.amount(), o == null ? 0 : o.units(), o != null && o.ok());
    }

    @Override
    public ItemStack quickMoveStack(Player clicker, int slotIndex) {
        ItemStack moved = ItemStack.EMPTY;
        Slot slot = slots.get(slotIndex);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            moved = stack.copy();
            if (slotIndex == 0) {
                if (!moveItemStackTo(stack, 1, 37, true)) return ItemStack.EMPTY;
            } else if (accepts(stack)) {
                if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
            } else if (slotIndex < 28) {
                if (!moveItemStackTo(stack, 28, 37, false)) return ItemStack.EMPTY;
            } else if (!moveItemStackTo(stack, 1, 28, false)) {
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
        return stillValid(access, clicker, EconomyContent.CENTRAL_BANK_COUNTER.get());
    }

    @Override
    public void removed(Player clicker) {
        super.removed(clicker);
        access.execute((level, pos) -> clearContainer(clicker, input));
    }
}
