package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.core.TxType;
import sk.realms.economy.menu.CounterMenu;
import sk.realms.economy.net.CounterSnapshot;

/**
 * Pokladňa centrálnej banky v knihe REALMS: vľavo zostatok a výpis, vpravo výkup (priehradka, ceny CB) a inventár.
 * Všetky čísla prichádzajú zo servera ({@link CounterSnapshot}); klient nič nepočíta.
 */
public class CounterScreen extends FramedScreen<CounterMenu> {
    private UiButton actionButton;

    public CounterScreen(CounterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, true);
    }

    @Override
    protected Skin skin() {
        return Skin.BANK;
    }

    @Override
    protected List<Component> tabs() {
        return List.of();
    }

    @Override
    protected boolean showsInventory(int tab) {
        return true;
    }

    @Override
    protected void initTab(int tab) {
        actionButton = button(Ui.RX0, 48, Ui.RX1 - Ui.RX0, 16, Component.translatable("realms_economy.counter.action"),
                UiButton.Kind.PRIMARY, () -> click(CounterMenu.BUTTON_INPUT));
        button(Ui.RX0, Ui.ACTION_Y, Ui.RX1 - Ui.RX0, Ui.ACTION_H, Component.translatable("realms_economy.counter.city"),
                UiButton.Kind.SECONDARY, CityScreen::request);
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
        actionButton.active = kind == CounterSnapshot.INPUT_SELL;
        actionButton.setMessage(Component.translatable(switch (kind) {
            case CounterSnapshot.INPUT_SELL, CounterSnapshot.INPUT_LIMIT -> "realms_economy.counter.sell";
            default -> "realms_economy.counter.action";
        }));
    }

    @Override
    protected Component subtitle() {
        return Component.translatable("realms_economy.counter.subtitle");
    }

    @Override
    protected Component heading() {
        return Component.translatable("realms_economy.counter.heading");
    }

    @Override
    protected List<Chip> chips() {
        CounterSnapshot s = menu.snapshot();
        if (s == null) return List.of();
        return List.of(new Chip(Component.translatable("realms_economy.counter.day_rate", s.day(), percent(s.rateBps())), Ui.HEADER_TEXT));
    }

    @Override
    protected Status status() {
        CounterSnapshot s = menu.snapshot();
        if (s == null) return new Status(Component.translatable("realms_economy.counter.loading"), true);
        if (!s.messageKey().isEmpty()) {
            return new Status(Component.translatable(s.messageKey(), money(s.messageAmount()), s.messageUnits()), s.messageOk());
        }
        return null;
    }

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        CounterSnapshot s = menu.snapshot();
        if (s == null) return;
        List<CounterSnapshot.Rate> rates = s.rates();
        for (int i = 0; i < rates.size() && i < 3; i++) {
            var item = BuiltInRegistries.ITEM.getValue(Identifier.parse(rates.get(i).item()));
            g.item(new ItemStack(item), Ui.RX0 + i * 59, 77);
        }
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        CounterSnapshot s = menu.snapshot();
        if (s == null) return;
        int lw = Ui.PAGE_W;
        int rw = Ui.RX1 - Ui.RX0;
        // Ľavá strana: zostatok a výpis z účtu.
        Ui.label(g, font, Component.translatable("realms_economy.counter.balance"), Ui.LX0, Ui.TOP, lw, Ui.INK_SOFT);
        Ui.big(g, font, money(s.balance()), Ui.LX0, Ui.TOP + 10, lw, Ui.INK);
        Ui.label(g, font, Component.translatable("realms_economy.counter.statement"), Ui.LX0, 87, lw, Ui.INK_SOFT);
        Ui.rule(g, Ui.LX0, Ui.LX1, 99);
        if (s.statement().isEmpty()) Ui.text(g, font, Component.translatable("realms_economy.counter.statement_empty"), Ui.LX0, 104, lw, Ui.INK_SOFT);
        int y = 104;
        for (int i = 0; i < s.statement().size() && i < 8; i++) {
            CounterSnapshot.Line line = s.statement().get(i);
            TxType type = TxType.values()[Math.floorMod(line.type(), TxType.values().length)];
            String amount = (line.net() > 0 ? "+" : "") + money(line.net());
            Ui.text(g, font, Component.translatable("realms_economy.counter.statement_day", line.day()), Ui.LX0, y, 30, Ui.INK_SOFT);
            Ui.text(g, font, Component.translatable(type.translationKey()), Ui.LX0 + 32, y, lw - 32 - Ui.width(font, amount) - 6, Ui.INK);
            Ui.textRight(g, font, amount, Ui.LX1, y, line.net() >= 0 ? Ui.GREEN : Ui.RED);
            y += Ui.LINE;
        }
        Ui.wrap(g, font, Component.translatable("realms_economy.counter.cash_line"), Ui.LX0, 200, lw, Ui.INK_SOFT, 2);

        // Pravá strana: priehradka a výkup CB.
        Component info = switch (s.inputKind()) {
            case CounterSnapshot.INPUT_COINS -> Component.translatable("realms_economy.counter.input_coins", money(s.inputAmount()));
            case CounterSnapshot.INPUT_SELL -> Component.translatable("realms_economy.counter.input_sell", s.inputUnits(), money(s.inputAmount()));
            case CounterSnapshot.INPUT_LIMIT -> Component.translatable("realms_economy.counter.input_limit");
            case CounterSnapshot.INPUT_REFUSED -> Component.translatable("realms_economy.counter.input_refused");
            default -> Component.translatable("realms_economy.counter.input_hint");
        };
        Ui.wrap(g, font, info, Ui.RX0 + 24, Ui.RTOP + 2, rw - 24, s.inputKind() >= CounterSnapshot.INPUT_LIMIT ? Ui.RED : Ui.INK, 2);
        Ui.label(g, font, Component.translatable("realms_economy.counter.buyback_title"), Ui.RX0, 66, rw, Ui.INK_SOFT);
        List<CounterSnapshot.Rate> rates = s.rates();
        for (int i = 0; i < rates.size() && i < 3; i++) {
            CounterSnapshot.Rate r = rates.get(i);
            Component line = r.remaining() > 0
                    ? Component.translatable("realms_economy.counter.rate", money(r.nextPrice()), r.remaining())
                    : Component.translatable("realms_economy.counter.rate_limit");
            Ui.text(g, font, line, Ui.RX0 + i * 59, 94, 56, r.remaining() > 0 ? Ui.INK : Ui.RED);
        }
        Ui.label(g, font, Component.translatable("realms_economy.ui.atm.inventory"), Ui.RX0, INVENTORY_TOP, rw, Ui.INK_SOFT);
    }

    /** 1234567 → „1 234 567 €“ (bežná medzera, vanilla font). */
    public static String money(long amount) {
        String digits = Long.toString(Math.abs(amount));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) sb.append(' ');
            sb.append(digits.charAt(i));
        }
        return I18n.get("realms_economy.currency", (amount < 0 ? "-" : "") + sb);
    }

    /** Týždenný úrok banky prepočítaný na herný rok (týždne v roku z nastavenia burzy). */
    static String yearly(int weeklyBps) {
        return percent(weeklyBps * sk.realms.economy.config.BurzaConfig.rules().weeks());
    }

    /** Celé percentá bez desatín („20 %“), inak dve desatinné miesta. */
    static String percent(int bps) {
        String sign = bps < 0 ? "−" : "";
        int v = Math.abs(bps);
        if (v % 100 == 0) return sign + v / 100 + " %";
        return sign + I18n.get("realms_economy.percent", v / 100, String.format("%02d", v % 100));
    }
}
