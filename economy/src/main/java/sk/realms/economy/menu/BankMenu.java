package sk.realms.economy.menu;

import java.util.ArrayList;
import java.util.List;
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
import sk.realms.economy.content.CardColor;
import sk.realms.economy.content.CardData;
import sk.realms.economy.content.BanknoteItem;
import sk.realms.economy.content.EconomyContent;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.BankRules;
import sk.realms.economy.core.CommercialBank;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Transaction;
import sk.realms.economy.net.AmountRequest;
import sk.realms.economy.net.BankSnapshot;
import sk.realms.economy.world.BankService;
import sk.realms.economy.world.EconomyService;

/**
 * Menu prepážky (pobočky) a bankomatu Mestskej banky. Jeden slot na mince (vklad) a tlačidlá. Všetky akcie
 * vykonáva server v {@link #clickMenuButton}; klient len zobrazuje {@link BankSnapshot}.
 */
public class BankMenu extends AbstractContainerMenu implements HideableInventory {
    public enum Mode { BRANCH, ATM }

    public static final int BUTTON_DEPOSIT = 0;
    /** Tlačidlá výberu: ID 1–4. */
    public static final long[] BRANCH_AMOUNTS = {10, 50, 100, 500};
    public static final long[] ATM_AMOUNTS = {10, 20, 50, 100};
    public static final int BUTTON_CARD = 5;
    public static final int BUTTON_TERMINAL = 6;
    /** Ohlásenie pevnej sumy {@link #ORDER_AMOUNT} (staré tlačidlo; v GUI sa ohlasuje napísaná suma). */
    public static final int BUTTON_ORDER = 7;
    public static final int BUTTON_COLLECT = 8;
    public static final int BUTTON_CANCEL = 9;
    /** Okno úverov tejto banky (docs/economy/31). */
    public static final int BUTTON_LOANS = 10;
    /** Výber farby karty: ID 20 + poradie farby ({@link CardColor}). Platnú kartu prefarbí hneď a zadarmo. */
    public static final int BUTTON_COLOR = 20;
    /** Ohlásený výber v pobočke (ilustračná suma). */
    public static final long ORDER_AMOUNT = 1_000;

    /** Slot na mince v záložke Vklad (jednotný rámec UI, okno 320 bodov). */
    public static final int INPUT_X = 16;
    public static final int INPUT_Y = 72;
    /** Inventár na pravej strane knihy (zhodné s {@code Ui.INVENTORY_X/Y}). */
    public static final int INVENTORY_X = 217;
    public static final int INVENTORY_Y = 118;

    private final Mode mode;
    private final ContainerLevelAccess access;
    private final Player player;
    private final SimpleContainer input = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            BankMenu.this.slotsChanged(this);
        }
    };
    private BankSnapshot snapshot;
    /** Len na klientovi: slot na mince je skrytý mimo záložky Vklad. */
    private boolean coinSlotHidden;
    /** Len na klientovi: inventár hráča je skrytý v záložkách bez predmetov (na prepážke vždy). */
    private boolean inventoryShown = true;
    private EconomyService.Outcome lastOutcome;
    /** Farba karty vybraná na prepážke (predvolene farba karty, ktorú hráč nesie). */
    private CardColor color;

    /** Klientsky konštruktor. */
    public BankMenu(Mode mode, int containerId, Inventory inventory) {
        this(mode, containerId, inventory, ContainerLevelAccess.NULL);
    }

    public BankMenu(Mode mode, int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(mode == Mode.ATM ? EconomyContent.ATM_MENU.get() : EconomyContent.BANK_MENU.get(), containerId);
        this.mode = mode;
        this.access = access;
        this.player = inventory.player;
        addSlot(new Slot(input, 0, INPUT_X, INPUT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return mode == Mode.ATM && stack.getItem() instanceof BanknoteItem;
            }

            @Override
            public boolean isActive() {
                return mode == Mode.ATM && !coinSlotHidden;
            }
        });
        // Ako addStandardInventorySlots (najprv 3 rady, potom rýchly pás), ale so skrývaním podľa záložky.
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new PlayerSlot(inventory, col + row * 9 + 9, INVENTORY_X + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) addSlot(new PlayerSlot(inventory, col, INVENTORY_X + col * 18, INVENTORY_Y + 58));
    }

    private final class PlayerSlot extends Slot {
        PlayerSlot(Inventory inventory, int index, int x, int y) {
            super(inventory, index, x, y);
        }

        @Override
        public boolean isActive() {
            return inventoryShown;
        }
    }

    @Override
    public void setInventoryShown(boolean shown) {
        this.inventoryShown = shown;
    }

    public Mode mode() { return mode; }

    /** Banka, ktorej sieti patrí tento blok (Mestská banka alebo banka hráča). Len na serveri. */
    private String networkBank = sk.realms.economy.core.CommercialBank.CITY_BANK;

    public void setNetworkBank(String bankId) { networkBank = bankId == null || bankId.isEmpty() ? sk.realms.economy.core.CommercialBank.CITY_BANK : bankId; }

    public String networkBank() { return networkBank; }

    /** Prepážka otvorená z podnikateľského zápisníka: všetko okrem hotovosti. */
    private boolean away;

    public void setAway() { away = true; }

    /** Služby banky dostane len jej klient (karta funguje len vo vlastnej sieti banky). */
    private boolean clientHere(ServerPlayer sp) {
        String home = EconomyService.state(sp.level().getServer()).homeBankId(sp.getUUID().toString());
        if (home.equals(networkBank)) return true;
        lastOutcome = new EconomyService.Outcome(false, "realms_economy.msg.other_bank", 0, 0);
        broadcastChanges();
        sendSnapshot(sp);
        return false;
    }

    /** Farba vybraná na obrazovke, ktorá na karte ešte nie je (prechod medzi bežnou a kreditnou kartou). */
    private CardColor picked;

    private CardColor shown() { return picked != null ? picked : color(); }

    private CardColor color() {
        if (color == null) {
            CardData card = player instanceof ServerPlayer sp ? BankService.findCard(sp) : null;
            color = card == null ? CardColor.GREEN : CardColor.byId(card.color());
        }
        return color;
    }

    public long[] amounts() { return mode == Mode.ATM ? ATM_AMOUNTS : BRANCH_AMOUNTS; }

    public BankSnapshot snapshot() { return snapshot; }

    public void applySnapshot(BankSnapshot snapshot) { this.snapshot = snapshot; }

    public void setCoinSlotHidden(boolean hidden) { this.coinSlotHidden = hidden; }

    @Override
    public boolean clickMenuButton(Player clicker, int buttonId) {
        if (!(clicker instanceof ServerPlayer sp) || !stillValid(clicker)) return false;
        if (!clientHere(sp)) return true;
        long[] amounts = amounts();
        // Hotovosť (vklad a výber) je len v bankomate; prepážka poskytuje služby banky (zadanie zakladateľa 21.12.).
        if (mode == Mode.ATM && buttonId == BUTTON_DEPOSIT) {
            lastOutcome = BankService.depositAtAtm(sp, input.getItem(0));
            input.setChanged();
        } else if (mode == Mode.ATM && buttonId >= 1 && buttonId <= amounts.length) {
            lastOutcome = BankService.withdrawAtAtm(sp, amounts[buttonId - 1]);
        } else if (mode == Mode.BRANCH && buttonId >= BUTTON_COLOR && buttonId < BUTTON_COLOR + CardColor.values().length) {
            CardColor c = CardColor.byIndex(buttonId - BUTTON_COLOR);
            // Farbu zmení banka hneď a zadarmo; prechod medzi bežnou a kreditnou kartou hráč len vyberie a potvrdí tlačidlom.
            if (BankService.recolorCard(sp, c)) {
                color = c;
                picked = null;
                lastOutcome = new EconomyService.Outcome(true, "realms_economy.msg.card_recolored", 0, 0);
            } else {
                picked = c;
                lastOutcome = null;
            }
        } else if (mode == Mode.BRANCH && buttonId == BUTTON_CARD) {
            lastOutcome = BankService.issueCard(sp, shown());
            if (lastOutcome.ok()) {
                color = null;
                picked = null;
            }
        } else if (mode == Mode.BRANCH && buttonId == BUTTON_TERMINAL) {
            lastOutcome = BankService.issueTerminal(sp);
        } else if (mode == Mode.BRANCH && buttonId == BUTTON_ORDER) {
            lastOutcome = BankService.orderCash(sp, ORDER_AMOUNT);
        } else if (mode == Mode.BRANCH && buttonId == BUTTON_COLLECT) {
            lastOutcome = away ? sk.realms.economy.world.HubService.AT_BLOCK : BankService.collectOrders(sp);
        } else if (mode == Mode.BRANCH && buttonId == BUTTON_CANCEL) {
            lastOutcome = BankService.cancelLatestOrder(sp);
        } else if (mode == Mode.BRANCH && buttonId == BUTTON_LOANS) {
            if (away) FinanceMenu.openAway(sp, FinanceMenu.Kind.LOANS, networkBank);
            else access.execute((level, pos) -> FinanceMenu.open(sp, FinanceMenu.Kind.LOANS, level, pos, null, networkBank));
            return true;
        } else {
            return false;
        }
        broadcastChanges();
        sendSnapshot(sp);
        return true;
    }

    /**
     * Akcia s napísanou sumou (výber, vklad z inventára, ohlásenie). Rovnaké pravidlá ako tlačidlá: limity bankomatu,
     * okamžitý limit pobočky, karta, zostatok – všetko overí {@link BankService} a kniha.
     */
    public boolean typedAction(ServerPlayer sp, int action, long amount) {
        if (!stillValid(sp) || amount <= 0) return false;
        if (!clientHere(sp)) return true;
        boolean atm = mode == Mode.ATM;
        switch (action) {
            case AmountRequest.WITHDRAW -> {
                if (!atm) return false;
                lastOutcome = BankService.withdrawAtAtm(sp, amount);
            }
            case AmountRequest.DEPOSIT -> {
                if (!atm) return false;
                lastOutcome = BankService.depositFromInventory(sp, amount, true);
            }
            case AmountRequest.ORDER -> {
                if (atm) return false;
                lastOutcome = BankService.orderCash(sp, amount);
            }
            case AmountRequest.CREDIT_DRAW -> {
                if (atm) return false;
                lastOutcome = BankService.drawCredit(sp, amount);
            }
            case AmountRequest.CREDIT_REPAY -> {
                if (atm) return false;
                lastOutcome = BankService.repayCredit(sp, amount);
            }
            default -> {
                return false;
            }
        }
        broadcastChanges();
        sendSnapshot(sp);
        return true;
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (player instanceof ServerPlayer sp && sp.containerMenu == this) sendSnapshot(sp);
    }

    public void sendSnapshot(ServerPlayer sp) {
        if (sp.connection == null || !sp.connection.hasChannel(BankSnapshot.TYPE)) return;
        PacketDistributor.sendToPlayer(sp, buildSnapshot(sp));
    }

    public BankSnapshot buildSnapshot(ServerPlayer sp) {
        EconomyState state = EconomyService.state(sp.level().getServer());
        CommercialBank bank = state.bank(networkBank) == null ? state.cityBank() : state.bank(networkBank);
        BankRules rules = BankService.rules(sp.level().getServer(), bank.id());
        Account account = EconomyService.account(sp);
        long day = EconomyService.day(sp.level().getServer());
        String owner = sp.getUUID().toString();

        CardData card = BankService.findCard(sp);
        int cardState;
        if (card == null) cardState = bank.activeCard(owner) > 0 ? BankSnapshot.CARD_MISSING : BankSnapshot.CARD_NONE;
        else cardState = bank.cardValid(owner, card.number()) ? BankSnapshot.CARD_OK : BankSnapshot.CARD_INVALID;
        long atmLeft = card != null && cardState == BankSnapshot.CARD_OK ? bank.atmRemaining(rules, card.number()) : 0;

        ItemStack stack = input.getItem(0);
        long inputAmount = stack.getItem() instanceof BanknoteItem ? EconomyService.cashValue(stack) : 0;

        List<BankSnapshot.Order> orders = new ArrayList<>();
        for (CommercialBank.CashOrder o : bank.ordersOf(owner)) orders.add(new BankSnapshot.Order(o.id(), o.amount(), o.readyDay()));
        List<BankSnapshot.Line> lines = new ArrayList<>();
        for (Transaction tx : state.ledger().statement(account.id(), EconomyConfig.bankStatementLines())) {
            lines.add(new BankSnapshot.Line(tx.gameDay(), tx.type().ordinal(), state.ledger().net(tx, account.id())));
        }
        EconomyService.Outcome o = lastOutcome;
        CardColor sel = mode == Mode.BRANCH ? shown() : CardColor.GREEN;
        var server = sp.level().getServer();
        var credit = sk.realms.economy.world.FinanceService.state(server).credit;
        var fc = sk.realms.economy.world.FinanceService.ctx(server);
        int selTier = BankService.tier(sel);
        sk.realms.economy.finance.Loan debt = credit.cardLoan(account.id());
        sk.realms.economy.npc.NpcBank nb = fc.npc().bank(bank.id());
        int rate = nb == null ? 0 : Math.max(1, credit.rate(nb, account.id()) * sk.realms.economy.finance.CreditBook.CARD_RATE_PCT / 100);
        return new BankSnapshot(containerId, mode.ordinal(), day, account.balance(), cardState, card == null ? "" : card.displayNumber(),
                atmLeft, rules.atmDailyLimit(), rules.instantLimit(), BankService.cardFee(sp, sel), rules.terminalFee(), inputAmount,
                sel.ordinal(), rules.paymentFeeBps(),
                credit.cardTier(account.id()), sk.realms.economy.finance.CreditBook.cardLimit(fc, selTier), debt == null ? 0 : debt.left,
                debt == null ? 0 : debt.owed() > 0 ? debt.owed() : debt.installment(), debt == null ? 0 : debt.nextDue, rate / 10,
                credit.cardAllowed(account.id(), selTier) == sk.realms.economy.finance.Finance.Refusal.NONE, orders, lines,
                o == null ? "" : o.messageKey(), o == null ? 0 : o.amount(), o != null && o.ok());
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
            } else if (stack.getItem() instanceof BanknoteItem) {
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
        return access.evaluate((level, pos) -> level.getBlockState(pos).getBlock() instanceof sk.realms.economy.content.BankMachineBlock b
                && b.mode() == mode && clicker.isWithinBlockInteractionRange(pos, 4.0), true);
    }

    @Override
    public void removed(Player clicker) {
        super.removed(clicker);
        access.execute((level, pos) -> clearContainer(clicker, input));
    }
}
