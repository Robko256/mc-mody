package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.core.TxType;
import sk.realms.economy.menu.CounterMenu;
import sk.realms.economy.net.CounterSnapshot;

/**
 * Obrazovka pokladne centrálnej banky: karta zostatku, vklad/výkup, výber hotovosti, výpis z účtu.
 * Všetky čísla prichádzajú zo servera ({@link CounterSnapshot}); klient nič nepočíta.
 */
public class CounterScreen extends AbstractContainerScreen<CounterMenu> {
    private static final Identifier BACKGROUND = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "textures/gui/central_bank_counter.png");
    private static final int W = 248;
    private static final int H = 246;
    private static final int INK = 0xFF3A2614;
    private static final int INK_SOFT = 0xFF6B5034;
    private static final int GREEN = 0xFF2E6B2E;
    private static final int RED = 0xFF8B2020;
    private static final int BRASS = 0xFF8A6420;

    private Button actionButton;
    private final Button[] withdrawButtons = new Button[CounterMenu.WITHDRAW_AMOUNTS.length];

    public CounterScreen(CounterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, W, H);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
    }

    @Override
    protected void init() {
        super.init();
        actionButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.counter.action"), b -> click(CounterMenu.BUTTON_INPUT))
                .bounds(leftPos + 150, topPos + 16, 90, 20).build());
        for (int i = 0; i < withdrawButtons.length; i++) {
            final int id = i + 1;
            withdrawButtons[i] = addRenderableWidget(Button.builder(
                            Component.translatable("realms_economy.counter.withdraw_amount", money(CounterMenu.WITHDRAW_AMOUNTS[i])), b -> click(id))
                    .bounds(leftPos + 158, topPos + 99 + i * 13, 82, 12).build());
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
        CounterSnapshot s = menu.snapshot();
        if (actionButton == null) return;
        int kind = s == null ? CounterSnapshot.INPUT_NONE : s.inputKind();
        actionButton.active = kind == CounterSnapshot.INPUT_COINS || kind == CounterSnapshot.INPUT_SELL;
        actionButton.setMessage(Component.translatable(switch (kind) {
            case CounterSnapshot.INPUT_COINS -> "realms_economy.counter.deposit";
            case CounterSnapshot.INPUT_SELL, CounterSnapshot.INPUT_LIMIT -> "realms_economy.counter.sell";
            default -> "realms_economy.counter.action";
        }));
        for (int i = 0; i < withdrawButtons.length; i++) {
            withdrawButtons[i].active = s != null && s.balance() >= CounterMenu.WITHDRAW_AMOUNTS[i];
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0.0F, 0.0F, W, H, 256, 256);
        CounterSnapshot s = menu.snapshot();
        if (s == null) return;
        List<CounterSnapshot.Rate> rates = s.rates();
        for (int i = 0; i < rates.size() && i < 3; i++) {
            var item = BuiltInRegistries.ITEM.getValue(Identifier.parse(rates.get(i).item()));
            graphics.item(new ItemStack(item), leftPos + 8 + i * 80, topPos + 68);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym) {
        graphics.text(font, title, titleLabelX, titleLabelY, INK, false);
        CounterSnapshot s = menu.snapshot();
        if (s == null) {
            graphics.text(font, Component.translatable("realms_economy.counter.loading"), 12, 30, INK_SOFT, false);
            return;
        }
        // Karta zostatku
        graphics.text(font, Component.translatable("realms_economy.counter.balance"), 12, 19, INK_SOFT, false);
        graphics.text(font, Component.literal(money(s.balance())), 12, 31, INK, false);
        graphics.text(font, Component.translatable("realms_economy.counter.day_rate", s.day(), percent(s.rateBps())), 12, 44, INK_SOFT, false);

        // Vstup
        Component info = switch (s.inputKind()) {
            case CounterSnapshot.INPUT_COINS -> Component.translatable("realms_economy.counter.input_coins", money(s.inputAmount()));
            case CounterSnapshot.INPUT_SELL -> Component.translatable("realms_economy.counter.input_sell", s.inputUnits(), money(s.inputAmount()));
            case CounterSnapshot.INPUT_LIMIT -> Component.translatable("realms_economy.counter.input_limit");
            case CounterSnapshot.INPUT_REFUSED -> Component.translatable("realms_economy.counter.input_refused");
            default -> Component.translatable("realms_economy.counter.input_hint");
        };
        text(graphics, info, 128, 42, 112, s.inputKind() >= CounterSnapshot.INPUT_LIMIT ? RED : INK_SOFT, false);

        // Výkupné ceny CB
        graphics.text(font, Component.translatable("realms_economy.counter.buyback_title"), 8, 58, BRASS, false);
        List<CounterSnapshot.Rate> rates = s.rates();
        for (int i = 0; i < rates.size() && i < 3; i++) {
            CounterSnapshot.Rate r = rates.get(i);
            Component line = r.remaining() > 0
                    ? Component.translatable("realms_economy.counter.rate", money(r.nextPrice()), r.remaining())
                    : Component.translatable("realms_economy.counter.rate_limit");
            text(graphics, line, 26 + i * 80, 72, 60, r.remaining() > 0 ? INK : RED, false);
        }

        // Výpis z účtu
        graphics.text(font, Component.translatable("realms_economy.counter.statement"), 8, 88, BRASS, false);
        if (s.statement().isEmpty()) {
            graphics.text(font, Component.translatable("realms_economy.counter.statement_empty"), 10, 100, INK_SOFT, false);
        }
        int y = 100;
        for (CounterSnapshot.Line line : s.statement()) {
            TxType type = TxType.values()[Math.floorMod(line.type(), TxType.values().length)];
            graphics.text(font, Component.translatable("realms_economy.counter.statement_day", line.day()), 10, y, INK_SOFT, false);
            graphics.text(font, Component.translatable(type.translationKey()), 34, y, INK, false);
            String amount = (line.net() > 0 ? "+" : "") + money(line.net());
            graphics.text(font, amount, 148 - font.width(amount), y, line.net() >= 0 ? GREEN : RED, false);
            y += 10;
        }

        // Výber
        graphics.text(font, Component.translatable("realms_economy.counter.withdraw"), 158, 88, BRASS, false);

        // Výsledok poslednej akcie (len ľavý stĺpec – vpravo sú tlačidlá výberu)
        if (!s.messageKey().isEmpty()) {
            text(graphics, Component.translatable(s.messageKey(), money(s.messageAmount()), s.messageUnits()), 8, 150, 142, s.messageOk() ? GREEN : RED, false);
        }
    }

    /** Text, ktorý sa nikdy nevykreslí mimo svojej oblasti: pri nedostatku miesta sa skráti s „…“. */
    private void text(GuiGraphicsExtractor graphics, Component text, int x, int y, int maxWidth, int color, boolean shadow) {
        String s = text.getString();
        if (font.width(s) > maxWidth) s = font.plainSubstrByWidth(s, maxWidth - font.width("…")) + "…";
        graphics.text(font, s, x, y, color, shadow);
    }

    /** 1234567 → „1 234 567 zl.“ / „1 234 567 fl.“ podľa jazyka (bežná medzera, vanilla font). */
    static String money(long amount) {
        String digits = Long.toString(Math.abs(amount));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) sb.append(' ');
            sb.append(digits.charAt(i));
        }
        return I18n.get("realms_economy.currency", (amount < 0 ? "-" : "") + sb);
    }

    static String percent(int bps) {
        return I18n.get("realms_economy.percent", bps / 100, String.format("%02d", bps % 100));
    }
}
