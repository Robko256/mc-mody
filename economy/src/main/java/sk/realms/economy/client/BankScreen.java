package sk.realms.economy.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.core.TxType;
import sk.realms.economy.menu.BankMenu;
import sk.realms.economy.net.BankSnapshot;

/**
 * Obrazovka prepážky (pobočky) a bankomatu Mestskej banky: zostatok a karta, vklad mincí, výber, výpis a
 * v pobočke služby (karta, terminál, ohlásený výber). Čísla prichádzajú zo servera ({@link BankSnapshot}).
 */
public class BankScreen extends AbstractContainerScreen<BankMenu> {
    private static final Identifier BRANCH_BG = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "textures/gui/bank_counter.png");
    private static final Identifier ATM_BG = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "textures/gui/atm.png");
    private static final int W = 248;
    private static final int H = 246;
    private static final int INK = 0xFF3A2614;
    private static final int INK_SOFT = 0xFF6B5034;
    private static final int GREEN = 0xFF2E6B2E;
    private static final int RED = 0xFF8B2020;
    private static final int ACCENT = 0xFF2F5A3A;

    private Button depositButton;
    private final Button[] withdrawButtons = new Button[4];
    private Button cardButton;
    private Button terminalButton;
    private Button orderButton;
    private Button collectButton;
    private Button cancelButton;

    public BankScreen(BankMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, W, H);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
    }

    private boolean atm() {
        return menu.mode() == BankMenu.Mode.ATM;
    }

    @Override
    protected void init() {
        super.init();
        depositButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.deposit"), b -> click(BankMenu.BUTTON_DEPOSIT))
                .bounds(leftPos + 150, topPos + 16, 90, 20).build());
        long[] amounts = menu.amounts();
        for (int i = 0; i < withdrawButtons.length; i++) {
            final int id = i + 1;
            withdrawButtons[i] = addRenderableWidget(Button.builder(Component.literal(CounterScreen.money(amounts[i])), b -> click(id))
                    .bounds(leftPos + 8 + i * 59, topPos + 68, 56, 14).build());
        }
        if (!atm()) {
            // Päť tlačidiel pod sebou (11 px, krok 12) – všetky texty sa zmestia celé.
            cardButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.card_button"), b -> click(BankMenu.BUTTON_CARD))
                    .bounds(leftPos + 158, topPos + 98, 82, 11).build());
            terminalButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.terminal_button"), b -> click(BankMenu.BUTTON_TERMINAL))
                    .bounds(leftPos + 158, topPos + 110, 82, 11).build());
            orderButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.order_button"), b -> click(BankMenu.BUTTON_ORDER))
                    .bounds(leftPos + 158, topPos + 122, 82, 11).build());
            collectButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.collect_button"), b -> click(BankMenu.BUTTON_COLLECT))
                    .bounds(leftPos + 158, topPos + 134, 82, 11).build());
            cancelButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.cancel_button"), b -> click(BankMenu.BUTTON_CANCEL))
                    .bounds(leftPos + 158, topPos + 146, 82, 11).build());
        }
        refreshButtons();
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
        BankSnapshot s = menu.snapshot();
        if (depositButton == null) return;
        boolean cardOk = s != null && s.cardState() == BankSnapshot.CARD_OK;
        depositButton.active = s != null && s.inputAmount() > 0 && (!atm() || cardOk);
        long[] amounts = menu.amounts();
        for (int i = 0; i < withdrawButtons.length; i++) {
            boolean enough = s != null && s.balance() >= amounts[i];
            withdrawButtons[i].active = atm() ? enough && cardOk && s.atmRemaining() >= amounts[i] : enough;
        }
        if (!atm()) {
            cardButton.active = s != null && s.balance() >= s.cardFee();
            terminalButton.active = s != null && s.balance() >= s.terminalFee();
            orderButton.active = s != null && s.balance() >= BankMenu.ORDER_AMOUNT;
            boolean anyOrder = s != null && !s.orders().isEmpty();
            boolean ready = anyOrder && s.orders().stream().anyMatch(o -> o.readyDay() <= s.day());
            collectButton.active = ready;
            cancelButton.active = anyOrder;
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.blit(RenderPipelines.GUI_TEXTURED, atm() ? ATM_BG : BRANCH_BG, leftPos, topPos, 0.0F, 0.0F, W, H, 256, 256);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym) {
        graphics.text(font, title, titleLabelX, titleLabelY, INK, false);
        BankSnapshot s = menu.snapshot();
        if (s == null) {
            graphics.text(font, Component.translatable("realms_economy.counter.loading"), 12, 30, INK_SOFT, false);
            return;
        }
        // Karta zostatku
        graphics.text(font, Component.translatable("realms_economy.counter.balance"), 12, 19, INK_SOFT, false);
        graphics.text(font, Component.literal(CounterScreen.money(s.balance())), 12, 31, INK, false);
        Component card = switch (s.cardState()) {
            case BankSnapshot.CARD_OK -> Component.translatable("realms_economy.bank.card_ok", s.cardNumber());
            case BankSnapshot.CARD_MISSING -> Component.translatable("realms_economy.bank.card_missing");
            case BankSnapshot.CARD_INVALID -> Component.translatable("realms_economy.bank.card_invalid");
            default -> Component.translatable("realms_economy.bank.card_none");
        };
        text(graphics, card, 12, 44, 98, s.cardState() == BankSnapshot.CARD_OK ? GREEN : (atm() ? RED : INK_SOFT));

        // Vklad
        Component info = s.inputAmount() > 0
                ? Component.translatable("realms_economy.bank.input_coins", CounterScreen.money(s.inputAmount()))
                : Component.translatable("realms_economy.bank.input_hint");
        text(graphics, info, 128, 42, 112, INK_SOFT);

        // Výber
        if (atm()) {
            text(graphics, Component.translatable("realms_economy.bank.atm_withdraw", CounterScreen.money(s.atmRemaining()), CounterScreen.money(s.atmLimit())),
                    8, 58, 232, ACCENT);
        } else {
            text(graphics, Component.translatable("realms_economy.bank.branch_withdraw", CounterScreen.money(s.instantLimit())), 8, 58, 232, ACCENT);
        }

        // Výpis z účtu (ľavý stĺpec)
        graphics.text(font, Component.translatable("realms_economy.counter.statement"), 8, 88, ACCENT, false);
        if (s.statement().isEmpty()) {
            graphics.text(font, Component.translatable("realms_economy.counter.statement_empty"), 10, 100, INK_SOFT, false);
        }
        int y = 100;
        int shown = 0;
        for (BankSnapshot.Line line : s.statement()) {
            if (shown++ >= 4) break;
            TxType type = TxType.values()[Math.floorMod(line.type(), TxType.values().length)];
            graphics.text(font, Component.translatable("realms_economy.counter.statement_day", line.day()), 10, y, INK_SOFT, false);
            String amount = (line.net() > 0 ? "+" : "") + CounterScreen.money(line.net());
            text(graphics, Component.translatable(type.translationKey()), 34, y, 148 - font.width(amount) - 38, INK);
            graphics.text(font, amount, 148 - font.width(amount), y, line.net() >= 0 ? GREEN : RED, false);
            y += 10;
        }

        // Pravý stĺpec: služby pobočky alebo informácie bankomatu
        if (atm()) {
            graphics.text(font, Component.translatable("realms_economy.bank.atm_title"), 158, 88, ACCENT, false);
            for (int i = 0; i < 4; i++) {
                text(graphics, Component.translatable("realms_economy.bank.atm_hint." + i), 158, 100 + i * 11, 82, INK_SOFT);
            }
        } else {
            graphics.text(font, Component.translatable("realms_economy.bank.services"), 158, 88, ACCENT, false);
            if (!s.orders().isEmpty()) {
                BankSnapshot.Order o = s.orders().getFirst();
                Component order = o.readyDay() <= s.day()
                        ? Component.translatable("realms_economy.bank.order_ready", CounterScreen.money(o.amount()))
                        : Component.translatable("realms_economy.bank.order_waiting", CounterScreen.money(o.amount()), o.readyDay());
                text(graphics, order, 8, 141, 142, o.readyDay() <= s.day() ? GREEN : INK_SOFT);
            }
        }

        // Výsledok poslednej akcie
        if (!s.messageKey().isEmpty()) {
            text(graphics, Component.translatable(s.messageKey(), CounterScreen.money(s.messageAmount())), 8, 151, 142, s.messageOk() ? GREEN : RED);
        }
    }

    private void text(GuiGraphicsExtractor graphics, Component text, int x, int y, int maxWidth, int color) {
        String s = text.getString();
        if (font.width(s) > maxWidth) s = font.plainSubstrByWidth(s, maxWidth - font.width("…")) + "…";
        graphics.text(font, s, x, y, color, false);
    }
}
