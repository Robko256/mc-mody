package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.CapitalMenu;
import sk.realms.economy.net.CapitalRequest;
import sk.realms.economy.net.CapitalSnapshot.View;
import sk.realms.economy.world.PowerText;

/** Okná veľkých fondov a úradného stola (nebankovka, exekútor, audítor, služba); podtrieda dodá záložky a obsah. */
public abstract class CapitalScreen extends LedgerScreen<CapitalMenu> {
    protected CapitalScreen(CapitalMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "capital." + menu.kind().key()); }

    public static CapitalScreen create(CapitalMenu menu, Inventory inventory, Component title) {
        return switch (menu.kind()) {
            case EQUITY -> new EquityScreen(menu, inventory, title);
            case HEDGE -> new HedgeScreen(menu, inventory, title);
            case INFRA -> new InfraScreen(menu, inventory, title);
            case LENDER -> new LenderScreen(menu, inventory, title);
            case BAILIFF -> new BailiffScreen(menu, inventory, title);
            case AUDIT -> new AuditScreen(menu, inventory, title);
            case SERVICE -> new ServiceScreen(menu, inventory, title);
        };
    }

    protected abstract void draw(GuiGraphicsExtractor g, int tab, View v);

    protected abstract void widgets(int tab, View v);

    protected View view() { return menu.view(); }

    @Override protected Skin skin() { return Skin.BANK; }
    @Override protected boolean loaded() { return view() != null; }
    @Override protected long balance() { return view().balance; }
    @Override protected void widgets(int tab) { widgets(tab, view()); }
    @Override protected void drawLoaded(GuiGraphicsExtractor g, int tab) { draw(g, tab, view()); }
    @Override protected Component subtitle() { return view() == null || view().name.isEmpty() ? super.subtitle() : lit(view().name); }

    @Override
    protected Status message() {
        View v = view();
        return v.message.isEmpty() ? null : new Status(Component.translatable(v.message, money(v.messageAmount), v.messageAmount), v.messageOk);
    }

    protected void send(int action, String id, int a, int b, long amount) {
        ClientPacketDistributor.sendToServer(new CapitalRequest(menu.containerId, action, id, a, b, amount));
        typed = "";
    }

    protected static Component lit(String s) { return Component.literal(s); }

    /** Text spoločný pre viac okien míľnika 5. */
    protected static Component cap(String key, Object... args) { return Component.translatable("realms_economy.capital." + key, args); }

    protected static String word(String w) { return PowerText.word(w).getString(); }

    /** Celé percentá; desatiny majú len úroky. */
    protected static String whole(double fraction) { return percent(Math.round(fraction * 100) * 100); }

    protected static String change(double fraction) { return (fraction > 0.004 ? "+" : fraction < -0.004 ? "−" : "") + whole(Math.abs(fraction)); }

    /** Riadok malých prepínačov z konceptu (tri po 56 bodov). */
    protected void choices(int x, int y, List<String> names, int on, java.util.function.IntConsumer pick) {
        int n = names.size(), step = n == 3 ? 60 : (PW + 4) / n, w = n == 3 ? 56 : step - 4;
        for (int i = 0; i < n; i++) {
            int at = i;
            button(x + i * step, y, w, 16, lit(names.get(i)), i == on ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> pick.accept(at));
        }
    }

    /** Tri prepínače a pole na vlastné percento v jednom riadku. */
    protected void choicesOwn(int x, int y, List<String> names, int on, java.util.function.IntConsumer pick, java.util.function.LongConsumer own) {
        for (int i = 0; i < names.size(); i++) {
            int at = i;
            button(x + i * 40, y, 37, 16, lit(names.get(i)), i == on ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> pick.accept(at));
        }
        ownPercent(x + names.size() * 40, y, own);
    }

    protected void more(GuiGraphicsExtractor g, String text, int right, int y, Runnable action) {
        int w = Ui.width(font, text);
        row(g, right - w - 2, y - 1, w + 4, 12, false, action);
        Ui.textRight(g, font, text, right, y, Ui.STAMP);
    }

    protected int wrap(GuiGraphicsExtractor g, Component c, int x, int y, int color, int lines) { return Ui.wrap(g, font, c, x, y, PW, color, lines); }
}
