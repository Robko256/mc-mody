package sk.realms.economy.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.content.PaymentTerminalBlockEntity;
import sk.realms.economy.menu.TerminalMenu;
import sk.realms.economy.net.AmountRequest;
import sk.realms.economy.net.TerminalSnapshot;

/**
 * Obrazovka platobného terminálu. Majiteľ nastavuje cenu, zákazník vidí príjemcu, cenu a zaplatí kartou.
 */
public class TerminalScreen extends AbstractContainerScreen<TerminalMenu> {
    private static final Identifier BACKGROUND = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "textures/gui/payment_terminal.png");
    private static final int W = 196;
    private static final int H = 132;
    private static final int INK = 0xFF3A2614;
    private static final int INK_SOFT = 0xFF6B5034;
    private static final int GREEN = 0xFF2E6B2E;
    private static final int RED = 0xFF8B2020;
    private static final int ACCENT = 0xFF2F5A3A;

    private final Button[] stepButtons = new Button[TerminalMenu.STEPS.length];
    private Button resetButton;
    private Button setPriceButton;
    private EditBox priceBox;
    private Button payButton;

    public TerminalScreen(TerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, W, H);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
    }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < stepButtons.length; i++) {
            final int id = i;
            long step = TerminalMenu.STEPS[i];
            stepButtons[i] = addRenderableWidget(Button.builder(Component.literal((step > 0 ? "+" : "") + step), b -> click(id))
                    .bounds(leftPos + 8 + i * 30, topPos + 74, 28, 14).build());
        }
        // Majiteľ môže cenu aj napísať.
        String old = priceBox == null ? "" : priceBox.getValue();
        priceBox = addRenderableWidget(AmountInput.create(font, leftPos + 9, topPos + 93, 56, 12));
        priceBox.setValue(old);
        priceBox.setResponder(v -> refreshButtons());
        setPriceButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.terminal.set_price"), b -> setTyped())
                .bounds(leftPos + 69, topPos + 92, 58, 14).build());
        resetButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.terminal.reset"), b -> click(TerminalMenu.BUTTON_RESET))
                .bounds(leftPos + 130, topPos + 92, 58, 14).build());
        payButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.terminal.pay"), b -> click(TerminalMenu.BUTTON_PAY))
                .bounds(leftPos + 8, topPos + 74, 180, 20).build());
        refreshButtons();
    }

    /** Pre scenár screenshotov: napíše cenu do políčka. */
    public void setTypedPrice(String value) {
        priceBox.setValue(value);
        priceBox.setFocused(true);
        refreshButtons();
    }

    /** Rovnaké ako stlačenie „Nastaviť“. */
    public void setTyped() {
        AmountInput.send(menu.containerId, AmountRequest.PRICE, AmountInput.value(priceBox));
        priceBox.setValue("");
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
        refreshButtons();
    }

    private void refreshButtons() {
        TerminalSnapshot s = menu.snapshot();
        if (payButton == null) return;
        boolean owner = s != null && s.owner();
        for (Button b : stepButtons) b.visible = owner;
        resetButton.visible = owner;
        priceBox.visible = owner;
        setPriceButton.visible = owner;
        long typed = AmountInput.value(priceBox);
        setPriceButton.active = owner && typed > 0 && typed <= PaymentTerminalBlockEntity.MAX_PRICE;
        payButton.visible = s != null && !owner;
        payButton.active = s != null && !owner && s.registered() && !s.paid() && s.cardOk() && s.price() > 0 && s.balance() >= s.price();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0.0F, 0.0F, W, H, 256, 256);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym) {
        graphics.text(font, title, titleLabelX, titleLabelY, INK, false);
        TerminalSnapshot s = menu.snapshot();
        if (s == null) {
            graphics.text(font, Component.translatable("realms_economy.counter.loading"), 12, 30, INK_SOFT, false);
            return;
        }
        text(graphics, Component.translatable("realms_economy.terminal.recipient", s.ownerName(), s.terminalId()), 12, 20, 172, INK_SOFT);
        graphics.text(font, Component.translatable("realms_economy.terminal.price"), 12, 34, INK_SOFT, false);
        graphics.text(font, Component.literal(CounterScreen.money(s.price())), 12, 46, INK, false);
        text(graphics, Component.translatable("realms_economy.terminal.fee", CounterScreen.percent(s.feeBps()), CounterScreen.money(s.fee())),
                12, 58, 160, INK_SOFT);
        if (!s.registered()) {
            text(graphics, Component.translatable("realms_economy.reject.terminal_invalid"), 8, 99, 180, RED);
        } else if (s.owner()) {
            if (s.messageKey().isEmpty()) text(graphics, Component.translatable("realms_economy.terminal.owner_hint"), 8, 114, 180, INK_SOFT);
        } else {
            Component card = s.cardOk()
                    ? Component.translatable("realms_economy.terminal.balance", CounterScreen.money(s.balance()))
                    : Component.translatable("realms_economy.terminal.no_card");
            text(graphics, card, 8, 99, 180, s.cardOk() ? ACCENT : RED);
        }
        if (!s.messageKey().isEmpty()) {
            text(graphics, Component.translatable(s.messageKey(), CounterScreen.money(s.messageAmount())), 8, 114, 180, s.messageOk() ? GREEN : RED);
        }
    }

    private void text(GuiGraphicsExtractor graphics, Component text, int x, int y, int maxWidth, int color) {
        String s = text.getString();
        if (font.width(s) > maxWidth) s = font.plainSubstrByWidth(s, maxWidth - font.width("…")) + "…";
        graphics.text(font, s, x, y, color, false);
    }
}
