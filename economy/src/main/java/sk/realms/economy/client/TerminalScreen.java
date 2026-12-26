package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.content.PaymentTerminalBlockEntity;
import sk.realms.economy.menu.TerminalMenu;
import sk.realms.economy.net.AmountRequest;
import sk.realms.economy.net.TerminalSnapshot;

/**
 * Platobný terminál v jednotnom rámci UI. Jedna úloha, preto bez záložiek:
 * majiteľ napíše cenu, zákazník vidí príjemcu a cenu a zaplatí kartou.
 */
public class TerminalScreen extends FramedScreen<TerminalMenu> {
    private UiButton primaryButton;
    private UiButton resetButton;
    private EditBox priceBox;
    private String priceText = "";
    private Boolean builtForOwner;

    public TerminalScreen(TerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, Component.translatable("realms_economy.ui.terminal_title"), false);
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("realms_economy." + key, args);
    }

    @Override
    protected Skin skin() {
        return Skin.TERMINAL;
    }

    @Override
    protected List<Component> tabs() {
        return List.of();
    }

    @Override
    protected void initTab(int tab) {
        TerminalSnapshot s = menu.snapshot();
        boolean owner = s != null && s.owner();
        builtForOwner = s == null ? null : owner;
        priceBox = null;
        resetButton = null;
        if (owner) {
            // Majiteľ cenu napíše (zakladateľ 21.12.: bez tlačidiel +/−).
            priceBox = addRenderableWidget(AmountInput.create(font, gx(Ui.RX0), gy(Ui.RTOP + 12), 90, 16));
            priceBox.setValue(priceText);
            priceBox.setResponder(v -> {
                priceText = v;
                refreshButtons();
            });
            primaryButton = primary(108, tr("ui.terminal.set_btn"), this::setTyped);
            resetButton = button(Ui.RX0 + 112, Ui.ACTION_Y, 64, Ui.ACTION_H, tr("terminal.reset"), UiButton.Kind.SECONDARY,
                    () -> click(TerminalMenu.BUTTON_RESET));
        } else {
            primaryButton = primary(Ui.RX1 - Ui.RX0, Component.empty(), () -> click(TerminalMenu.BUTTON_PAY));
        }
        refreshButtons();
    }

    /** Pre scenár screenshotov: napíše cenu do políčka. */
    public void setTypedPrice(String value) {
        priceText = value;
        if (priceBox != null) {
            priceBox.setValue(value);
            priceBox.setFocused(true);
            setFocused(priceBox);
        }
        refreshButtons();
    }

    /** Rovnaké ako stlačenie „Nastaviť cenu“. */
    public void setTyped() {
        if (priceBox == null) return;
        AmountInput.send(menu.containerId, AmountRequest.PRICE, AmountInput.value(priceBox));
        priceBox.setValue("");
        priceText = "";
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (priceBox != null && AmountInput.consumesKey(priceBox, event)) return true;
        return super.keyPressed(event);
    }

    private void click(int buttonId) {
        if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, buttonId);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        TerminalSnapshot s = menu.snapshot();
        // Rola (majiteľ/zákazník) príde zo servera až po otvorení – vtedy sa ovládanie postaví znova.
        if (s != null && (builtForOwner == null || builtForOwner != s.owner())) rebuildWidgets();
        refreshButtons();
    }

    private void refreshButtons() {
        TerminalSnapshot s = menu.snapshot();
        if (primaryButton == null) return;
        if (s == null) {
            primaryButton.active = false;
            return;
        }
        if (s.owner()) {
            long typed = AmountInput.value(priceBox);
            primaryButton.active = typed > 0 && typed <= PaymentTerminalBlockEntity.MAX_PRICE;
        } else {
            primaryButton.setMessage(tr("ui.terminal.pay_btn", s.price() > 0 ? CounterScreen.money(s.price()) : ""));
            primaryButton.active = s.registered() && !s.paid() && s.cardOk() && s.price() > 0 && s.balance() >= s.price();
        }
    }

    @Override
    protected List<Chip> chips() {
        TerminalSnapshot s = menu.snapshot();
        if (s == null || s.owner()) return List.of();
        return s.cardOk()
                ? List.of(new Chip(tr("ui.chip.account", CounterScreen.money(s.balance())), Ui.HEADER_TEXT))
                : List.of(new Chip(tr("bank.card_none"), Ui.RED_CHIP));
    }

    @Override
    protected Status status() {
        TerminalSnapshot s = menu.snapshot();
        if (s == null) return new Status(tr("counter.loading"), true);
        if (!s.messageKey().isEmpty()) {
            return new Status(Component.translatable(s.messageKey(), CounterScreen.money(s.messageAmount())), s.messageOk());
        }
        if (!s.registered()) return new Status(tr("reject.terminal_invalid"), false);
        if (s.owner()) return new Status(tr("terminal.owner_hint"), true);
        return s.cardOk() ? null : new Status(tr("terminal.no_card"), false);
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        TerminalSnapshot s = menu.snapshot();
        if (s == null) return;
        int lw = Ui.PAGE_W;
        int rw = Ui.RX1 - Ui.RX0;
        if (s.owner()) {
            Ui.label(g, font, tr("ui.terminal.owner_title"), Ui.LX0, Ui.TOP, lw, Ui.INK_SOFT);
            Ui.big(g, font, CounterScreen.money(s.price()), Ui.LX0, Ui.TOP + 10, lw, Ui.INK);
            Ui.wrap(g, font, tr("ui.terminal.fee_line", CounterScreen.percent(s.feeBps()), CounterScreen.money(s.fee())), Ui.LX0, Ui.TOP + 36, lw, Ui.INK_SOFT, 2);
            Ui.label(g, font, tr("bank.amount_field"), Ui.RX0, Ui.RTOP, rw, Ui.INK_SOFT);
        } else {
            Ui.label(g, font, tr("ui.terminal.recipient"), Ui.LX0, Ui.TOP, lw, Ui.INK_SOFT);
            Ui.bold(g, font, Component.literal(s.ownerName()), Ui.LX0, Ui.TOP + 11, lw, Ui.INK);
            if (s.terminalId() > 0) Ui.text(g, font, tr("ui.terminal.number", s.terminalId()), Ui.LX0, Ui.TOP + 23, lw, Ui.INK_SOFT);
            Ui.label(g, font, tr("ui.terminal.to"), Ui.RX0, Ui.RTOP, rw, Ui.INK_SOFT);
            Ui.big(g, font, CounterScreen.money(s.price()), Ui.RX0, Ui.RTOP + 10, rw, Ui.INK);
        }
    }
}
