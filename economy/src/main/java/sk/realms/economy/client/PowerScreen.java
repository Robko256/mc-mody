package sk.realms.economy.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.menu.PowerMenu;
import sk.realms.economy.net.PowerRequest;
import sk.realms.economy.net.PowerSnapshot.View;
import sk.realms.economy.world.PowerText;

/** Okná vydavateľstva, novín, ponuky magnáta, šachového stola a cisárskej pečate; podtrieda dodá záložky a obsah. */
public abstract class PowerScreen extends LedgerScreen<PowerMenu> {
    protected PowerScreen(PowerMenu menu, Inventory inventory, Component title, String prefix) { super(menu, inventory, title, prefix); }

    public static PowerScreen create(PowerMenu menu, Inventory inventory, Component title) {
        return switch (menu.kind()) {
            case PRESS -> new PressScreen(menu, inventory, title);
            case READ -> new PaperScreen(menu, inventory, title);
            case OFFER -> new OfferScreen(menu, inventory, title);
            case CHESS -> new ChessScreen(menu, inventory, title);
            case SEAL -> new MightScreen(menu, inventory, title);
        };
    }

    protected abstract void draw(GuiGraphicsExtractor g, int tab, View v);

    protected abstract void widgets(int tab, View v);

    protected View view() { return menu.view(); }

    @Override protected boolean loaded() { return view() != null; }
    @Override protected long balance() { return view().balance; }
    @Override protected void widgets(int tab) { widgets(tab, view()); }
    @Override protected void drawLoaded(GuiGraphicsExtractor g, int tab) { draw(g, tab, view()); }

    @Override
    protected Status message() {
        View v = view();
        return v.message.isEmpty() ? null : new Status(Component.translatable(v.message, money(v.messageAmount)), v.messageOk);
    }

    protected void send(int action, String id, int a, int b, long amount) {
        ClientPacketDistributor.sendToServer(new PowerRequest(menu.containerId, action, id, a, b, amount));
        typed = "";
    }

    /** Slovo zo servera v jazyku hráča. */
    protected static String word(String w) { return PowerText.word(w).getString(); }

    protected static Component lit(String s) { return Component.literal(s); }

    protected static Component power(String key, Object... args) { return Component.translatable("realms_economy." + key, args); }

    /** Dvojriadkový záznam na pravej strane, nedá sa vybrať. */
    protected void info(GuiGraphicsExtractor g, int y, String a, String b, String ra, int color) {
        Ui.bold(g, font, lit(a), RX0, y, PW - Ui.width(font, ra, Ui.BOLD) - 5, Ui.INK);
        Ui.boldRight(g, font, ra, RX1, y, color);
        Ui.text(g, font, b, RX0, y + 11, PW, Ui.INK_SOFT);
    }

    protected static String change(long bps) { return (bps > 0 ? "+" : bps < 0 ? "−" : "") + whole(Math.abs(bps)); }

    /** Podiely, dôvera a zmeny sú v celých percentách; desatiny majú len úroky. */
    protected static String whole(long bps) { return percent(Math.round(bps / 100.0) * 100); }

    /** Kľúč povahy magnáta v správnom rode; {@code account} je účet alebo len meno magnáta. */
    protected static String natureKey(String account, String nature) {
        return "nature." + nature + (java.util.Set.of("zlata", "hedviga", "rozalia").contains(account.substring(account.indexOf(':') + 1)) ? "_f" : "");
    }

    protected static int firstOther(java.util.List<sk.realms.economy.power.StandingBook.Rank> l, String me) {
        for (int i = 0; i < l.size(); i++) if (!l.get(i).account.equals(me)) return i;
        return 0;
    }

    protected static int color(long v) { return v > 0 ? Ui.GREEN : v < 0 ? Ui.RED : Ui.INK_SOFT; }
}
