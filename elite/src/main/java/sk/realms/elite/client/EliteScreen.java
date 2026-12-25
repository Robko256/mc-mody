package sk.realms.elite.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.elite.core.Order;
import sk.realms.elite.menu.EliteMenu;
import sk.realms.elite.net.EliteNetwork;
import sk.realms.elite.net.EliteView;

/** Súkromné okno zakladateľa: Podoba (výber a premena), Palica (prenášaný hmyz) a Elita (sedem pozícií). */
public class EliteScreen extends FramedScreen<EliteMenu> {
    public static final int TAB_LOOK = 0, TAB_CANE = 1, TAB_ORDER = 2;
    private static final int PW = Ui.PAGE_W;
    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII"};
    private EliteView shown;

    public EliteScreen(EliteMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.screen." + key, args); }

    private void send(EliteNetwork.Action action, int number) { ClientPacketDistributor.sendToServer(EliteNetwork.Request.of(menu.containerId, action, number)); }

    @Override
    protected Skin skin() { return Skin.VELVET; }

    @Override
    protected List<Component> tabs() { return List.of(tr("tab.look"), tr("tab.cane"), tr("tab.order")); }

    /** Nové údaje zo servera prekreslia tlačidlá (zvolená podoba, plná palica). */
    @Override
    protected void containerTick() {
        super.containerTick();
        if (menu.view() != shown) {
            shown = menu.view();
            rebuildWidgets();
        }
    }

    @Override
    protected void initTab(int tab) {
        EliteView v = menu.view();
        if (v == null || !v.founder) return;
        switch (tab) {
            case TAB_LOOK -> {
                for (int i = 0; i < Order.LOOKS; i++) {
                    int at = i;
                    button(Ui.LX0 + i * (PW / 2 + 2), 150, PW / 2 - 2, 16, tr("look." + i), i == v.look ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> send(EliteNetwork.Action.LOOK, at));
                }
                primary(PW, tr(v.magic ? "to_civil" : "to_magic"), () -> send(EliteNetwork.Action.CHANGE, 0)).active = !v.changing;
            }
            case TAB_CANE -> {
                button(Ui.LX0, 150, PW, 16, tr("cane.call"), UiButton.Kind.SECONDARY, () -> send(EliteNetwork.Action.CANE, 0));
                primary(PW, tr("cane.release"), () -> send(EliteNetwork.Action.RELEASE, 0)).active = !v.cane.isEmpty();
            }
            default -> { }
        }
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        EliteView v = menu.view();
        if (v == null) return;
        if (!v.founder) {
            Ui.wrap(g, font, tr("not_founder"), Ui.LX0, Ui.TOP, PW, Ui.INK_SOFT, 4);
            return;
        }
        switch (tab) {
            case TAB_LOOK -> look(g, v);
            case TAB_CANE -> cane(g, v);
            default -> order(g, v);
        }
    }

    /** Predná strana postavy zo skinu: hlava, trup, ruky a nohy, každý bod skinu ako štvorec. */
    private void figure(GuiGraphicsExtractor g, int look, int x, int y, int px) {
        var skin = Looks.skin(look);
        part(g, skin, 8, 8, 8, 8, x + 4 * px, y, px);
        part(g, skin, 40, 8, 8, 8, x + 4 * px, y, px);
        part(g, skin, 20, 20, 8, 12, x + 4 * px, y + 8 * px, px);
        part(g, skin, 20, 36, 8, 12, x + 4 * px, y + 8 * px, px);
        part(g, skin, 44, 20, 4, 12, x, y + 8 * px, px);
        part(g, skin, 44, 36, 4, 12, x, y + 8 * px, px);
        part(g, skin, 36, 52, 4, 12, x + 12 * px, y + 8 * px, px);
        part(g, skin, 52, 52, 4, 12, x + 12 * px, y + 8 * px, px);
        part(g, skin, 4, 20, 4, 12, x + 4 * px, y + 20 * px, px);
        part(g, skin, 4, 36, 4, 12, x + 4 * px, y + 20 * px, px);
        part(g, skin, 20, 52, 4, 12, x + 8 * px, y + 20 * px, px);
        part(g, skin, 4, 52, 4, 12, x + 8 * px, y + 20 * px, px);
    }

    private static void part(GuiGraphicsExtractor g, net.minecraft.resources.Identifier skin, int u, int v, int w, int h, int x, int y, int px) {
        g.blit(skin, x, y, x + w * px, y + h * px, u / 64F, (u + w) / 64F, v / 64F, (v + h) / 64F);
    }

    private void look(GuiGraphicsExtractor g, EliteView v) {
        Ui.label(g, font, tr("look.now"), Ui.LX0, Ui.TOP, PW, Ui.INK_SOFT);
        Ui.title(g, font, tr(v.magic ? "form.magic" : "form.civil"), Ui.LX0, Ui.TOP + 11, PW, v.magic ? Ui.STAMP : Ui.INK);
        Ui.wrap(g, font, tr(v.magic ? "form.magic.text" : "form.civil.text"), Ui.LX0, Ui.TOP + 30, PW, Ui.INK, 5);
        Ui.label(g, font, tr("look.pick"), Ui.LX0, 138, PW, Ui.INK_SOFT);
        Ui.label(g, font, tr("look." + v.look), Ui.RX0, Ui.RTOP, PW, Ui.INK_SOFT);
        figure(g, v.look, Ui.RX0 + (PW - 16 * 5) / 2, Ui.RTOP + 12, 5);
    }

    private void cane(GuiGraphicsExtractor g, EliteView v) {
        Ui.label(g, font, tr("cane.inside"), Ui.LX0, Ui.TOP, PW, Ui.INK_SOFT);
        Ui.title(g, font, tr("cane.count", v.cane.size(), v.capacity), Ui.LX0, Ui.TOP + 11, PW, Ui.INK);
        for (int i = 0; i < v.capacity; i++) {
            int y = Ui.TOP + 34 + i * 18;
            Ui.card(g, Ui.LX0, y, Ui.LX1, y + 15);
            boolean has = i < v.cane.size();
            Ui.text(g, font, has ? tr(v.cane.get(i) == Order.MOTH ? "moth" : "butterfly") : tr("cane.free"), Ui.LX0 + 5, y + 4, PW - 10, has ? Ui.INK : Ui.INK_DISABLED);
        }
        Ui.label(g, font, tr("cane.how"), Ui.RX0, Ui.RTOP, PW, Ui.INK_SOFT);
        int y = Ui.RTOP + 12;
        for (int i = 0; i < 4; i++) y += Ui.wrap(g, font, tr("cane.how." + i), Ui.RX0, y, PW, Ui.INK, 4) + 5;
        Ui.rule(g, Ui.RX0, Ui.RX1, y);
        Ui.wrap(g, font, tr("cane.changed", v.changed), Ui.RX0, y + 6, PW, Ui.INK_SOFT, 2);
    }

    private void order(GuiGraphicsExtractor g, EliteView v) {
        Ui.label(g, font, tr("order.seats"), Ui.LX0, Ui.TOP, PW, Ui.INK_SOFT);
        for (int i = 0; i < v.seats.size() && i < ROMAN.length; i++) {
            int y = Ui.TOP + 12 + i * 19;
            Ui.card(g, Ui.LX0, y, Ui.LX1, y + 16);
            boolean taken = !v.seats.get(i).isEmpty();
            Ui.bold(g, font, Component.literal(ROMAN[i] + "."), Ui.LX0 + 5, y + 4, 22, taken ? Ui.STAMP : Ui.INK_DISABLED);
            Ui.text(g, font, taken ? (i == 0 ? tr("order.founder", v.seats.get(i)) : Component.literal(v.seats.get(i))) : tr("order.free"), Ui.LX0 + 28, y + 4, PW - 33, taken ? Ui.INK : Ui.INK_DISABLED);
        }
        Ui.label(g, font, tr("order.about"), Ui.RX0, Ui.RTOP, PW, Ui.INK_SOFT);
        int y = Ui.RTOP + 12;
        for (int i = 0; i < 3; i++) y += Ui.wrap(g, font, tr("order.about." + i), Ui.RX0, y, PW, Ui.INK, 5) + 5;
    }
}
