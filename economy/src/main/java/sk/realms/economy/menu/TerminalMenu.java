package sk.realms.economy.menu;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.content.CardData;
import sk.realms.economy.content.EconomyContent;
import sk.realms.economy.content.PaymentTerminalBlockEntity;
import sk.realms.economy.content.TerminalData;
import sk.realms.economy.core.CommercialBank;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.net.TerminalSnapshot;
import sk.realms.economy.world.BankService;
import sk.realms.economy.world.EconomyService;

/**
 * Menu platobného terminálu. Majiteľ mení cenu (tlačidlá 0–6), zákazník platí kartou (tlačidlo 7).
 * Zákazník zaplatí len cenu, ktorú mu server naposledy ukázal; dvojklik sa zapíše raz.
 */
public class TerminalMenu extends AbstractContainerMenu {
    public static final long[] STEPS = {-100, -10, -1, 1, 10, 100};
    public static final int BUTTON_RESET = 6;
    public static final int BUTTON_PAY = 7;

    private final ContainerLevelAccess access;
    private final Player player;
    private TerminalSnapshot snapshot;
    private EconomyService.Outcome lastOutcome;
    /** Cena, ktorú server naposledy poslal tomuto zákazníkovi. */
    private long quotedPrice = -1;
    /** Jedna platba na jedno otvorenie terminálu – dvojklik ani opakované odoslanie nezaplatí dvakrát. */
    private boolean paid;
    /** Jedinečné ID tohto otvorenia (časť ID požiadavky v knihe). */
    private final String session = java.util.UUID.randomUUID().toString();

    public TerminalMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL);
    }

    public TerminalMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(EconomyContent.TERMINAL_MENU.get(), containerId);
        this.access = access;
        this.player = inventory.player;
    }

    public TerminalSnapshot snapshot() { return snapshot; }

    public void applySnapshot(TerminalSnapshot snapshot) { this.snapshot = snapshot; }

    public @Nullable PaymentTerminalBlockEntity terminal() {
        return access.evaluate((level, pos) -> level.getBlockEntity(pos) instanceof PaymentTerminalBlockEntity be ? be : null).orElse(null);
    }

    private boolean isOwner(Player p, PaymentTerminalBlockEntity be) {
        TerminalData data = be.data();
        return data != null && data.owner().equals(p.getUUID().toString());
    }

    @Override
    public boolean clickMenuButton(Player clicker, int buttonId) {
        if (!(clicker instanceof ServerPlayer sp) || !stillValid(clicker)) return false;
        PaymentTerminalBlockEntity be = terminal();
        if (be == null) return false;
        if (buttonId >= 0 && buttonId < STEPS.length && isOwner(sp, be)) {
            be.setPrice(be.price() + STEPS[buttonId]);
            lastOutcome = null;
        } else if (buttonId == BUTTON_RESET && isOwner(sp, be)) {
            be.setPrice(0);
            lastOutcome = null;
        } else if (buttonId == BUTTON_PAY && !isOwner(sp, be)) {
            if (paid) return true;
            BlockPos pos = be.getBlockPos();
            // ID požiadavky (okno + terminál + hráč): aj opakovaný paket sa v knihe zapíše raz.
            String request = "pay:" + sp.getUUID() + ":" + pos.asLong() + ":" + session;
            lastOutcome = BankService.pay(sp, be, quotedPrice, request);
            paid = lastOutcome.ok();
        } else {
            return false;
        }
        sendSnapshot(sp);
        return true;
    }

    /** Vlastník napísal cenu do políčka. Cudzí hráč cenu meniť nesmie. */
    public boolean typedPrice(ServerPlayer sp, long price) {
        if (!stillValid(sp)) return false;
        PaymentTerminalBlockEntity be = terminal();
        if (be == null || !isOwner(sp, be)) return false;
        be.setPrice(price);
        lastOutcome = null;
        sendSnapshot(sp);
        return true;
    }

    /** Server pošle zákazníkovi aktuálnu cenu; jedine túto cenu potom zákazník môže zaplatiť. */
    public void sendSnapshot(ServerPlayer sp) {
        TerminalSnapshot s = buildSnapshot(sp);
        if (sp.connection == null || !sp.connection.hasChannel(TerminalSnapshot.TYPE)) return;
        PacketDistributor.sendToPlayer(sp, s);
    }

    public TerminalSnapshot buildSnapshot(ServerPlayer sp) {
        PaymentTerminalBlockEntity be = terminal();
        EconomyState state = EconomyService.state(sp.level().getServer());
        CommercialBank bank = state.cityBank();
        TerminalData data = be == null ? null : be.data();
        long price = be == null ? 0 : be.price();
        quotedPrice = price;
        boolean owner = be != null && isOwner(sp, be);
        boolean registered = data != null && data.owner().equals(bank.terminalOwner(data.id()));
        CardData card = BankService.findCard(sp);
        boolean cardOk = card != null && bank.cardValid(sp.getUUID().toString(), card.number());
        long balance = EconomyService.account(sp).balance();
        EconomyService.Outcome o = lastOutcome;
        return new TerminalSnapshot(containerId, owner, registered, paid, data == null ? "" : data.ownerName(), data == null ? 0 : data.id(),
                price, EconomyConfig.bankRules().paymentFee(price), EconomyConfig.bankRules().paymentFeeBps(), cardOk, balance,
                o == null ? "" : o.messageKey(), o == null ? 0 : o.amount(), o != null && o.ok());
    }

    @Override
    public ItemStack quickMoveStack(Player clicker, int slotIndex) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player clicker) {
        return stillValid(access, clicker, EconomyContent.PAYMENT_TERMINAL.get());
    }
}
