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
    protected Skin skin() { return Skin.ELITE; }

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
                    button(Ui.LX0 + i * (PW / 2 + 2), 150, PW / 2 - 2, 16, tr("look.short." + i), i == v.look ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> send(EliteNetwork.Action.LOOK, at));
                }
                primary(PW, tr(v.magic ? "to_civil" : "to_magic"), () -> send(EliteNetwork.Action.CHANGE, 0)).active = !v.changing;
            }
            case TAB_CANE -> {
                button(Ui.LX0, 176, PW, 16, tr("cane.call"), UiButton.Kind.SECONDARY, () -> send(EliteNetwork.Action.CANE, 0));
                primary(PW, tr("cane.release"), () -> send(EliteNetwork.Action.RELEASE, 0)).active = !v.cane.isEmpty();
            }
            default -> { }
        }
    }

    private static final Skin S = Skin.ELITE;
    private static final int AKUMA = 0xFFB57BFF, AMOK = 0xFFFF5CC0;

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        EliteView v = menu.view();
        if (v == null) return;
        if (!v.founder) {
            Ui.wrap(g, font, tr("not_founder"), Ui.LX0, Ui.TOP, PW, S.inkSoft(), 4);
            return;
        }
        switch (tab) {
            case TAB_LOOK -> look(g, v);
            case TAB_CANE -> cane(g, v);
            default -> order(g, v);
        }
    }

    /** Postava v zvolenej magickej podobe, v 3D aj s doplnkami; otáča sa za myšou. */
    private void figure(GuiGraphicsExtractor g, int look, int x0, int y0, int x1, int y1) {
        if (minecraft == null || minecraft.player == null) return;
        // Podstavec: tmavé pole s fialovou žiarou zdola.
        S.card(g, x0, y0, x1, y1, false);
        for (int i = 0; i < 26; i++) g.fill(x0 + 1, y1 - 2 - i, x1 - 1, y1 - 1 - i, (0x34 - i * 2) << 24 | 0x8A3FF0);
        Skin.diamond(g, (x0 + x1) / 2, y1 - 5, 2, AMOK, 0xFFFFC0E6);
        Looks.preview = look;
        try {
            int ax = leftPos + x0, ay = topPos + y0, bx = leftPos + x1, by = topPos + y1;
            g.pose().pushMatrix();
            g.pose().translate(-leftPos, -topPos);
            net.minecraft.client.gui.screens.inventory.InventoryScreen.extractEntityInInventoryFollowsMouse(g, ax + 2, ay + 2, bx - 2, by - 8, 64, 0.0625F, mouseX(), mouseY(), minecraft.player);
            g.pose().popMatrix();
        } finally {
            Looks.preview = -1;
        }
    }

    private void look(GuiGraphicsExtractor g, EliteView v) {
        Ui.label(g, font, tr("look.now"), Ui.LX0, Ui.TOP, PW, S.inkSoft());
        Ui.title(g, font, tr(v.magic ? "form.magic" : "form.civil"), Ui.LX0, Ui.TOP + 11, PW, v.magic ? AKUMA : S.ink());
        Ui.wrap(g, font, tr(v.magic ? "form.magic.text" : "form.civil.text"), Ui.LX0, Ui.TOP + 30, PW, S.ink(), 5);
        Ui.label(g, font, tr("look.pick"), Ui.LX0, 138, PW, S.inkSoft());
        Ui.label(g, font, tr("look." + v.look), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
        figure(g, v.look, Ui.RX0, Ui.RTOP + 11, Ui.RX1, Ui.ACTION_Y - 5);
    }

    private void cane(GuiGraphicsExtractor g, EliteView v) {
        Ui.label(g, font, tr("cane.inside"), Ui.LX0, Ui.TOP, PW, S.inkSoft());
        Ui.title(g, font, tr("cane.count", v.cane.size(), v.capacity), Ui.LX0, Ui.TOP + 11, PW, S.ink());
        for (int i = 0; i < v.capacity; i++) {
            int y = Ui.TOP + 32 + i * 24;
            boolean has = i < v.cane.size(), moth = has && v.cane.get(i) == Order.MOTH;
            S.card(g, Ui.LX0, y, Ui.LX1, y + 21, has);
            if (has) {
                double flap = 0.75 + 0.25 * Math.sin(System.currentTimeMillis() % 100000L / 1000.0 * (moth ? 9 : 6) + i * 2);
                if (moth) Skin.insect(g, Ui.LX0 + 16, y + 11, 1, true, flap, 0xFF3A0F9C, 0xFF7A34EE, 0xFFC9A2FF);
                else Skin.insect(g, Ui.LX0 + 16, y + 11, 1, false, flap, 0xFF8A0A5A, 0xFFE60F8E, 0xFFFFA0DA);
            } else Skin.diamond(g, Ui.LX0 + 16, y + 10, 3, 0xFF3A2456, 0xFF4A3066);
            Ui.bold(g, font, has ? tr(moth ? "moth" : "butterfly") : tr("cane.free"), Ui.LX0 + 32, y + 6, PW - 38, has ? (moth ? AKUMA : AMOK) : S.inkOff());
        }
        Ui.label(g, font, tr("cane.how"), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
        int y = Ui.RTOP + 12;
        for (int i = 0; i < 4; i++) {
            Skin.diamond(g, Ui.RX0 + 3, y + 4, 2, 0xFF8A3FF0, 0xFFC9A2FF);
            y += Ui.wrap(g, font, tr("cane.how." + i), Ui.RX0 + 10, y, PW - 10, S.ink(), 4) + 5;
        }
        g.fill(Ui.RX0, y, Ui.RX1, y + 1, S.ruleColor());
        Ui.wrap(g, font, tr("cane.changed", v.changed), Ui.RX0, y + 6, PW, S.inkSoft(), 2);
    }

    private void order(GuiGraphicsExtractor g, EliteView v) {
        Ui.label(g, font, tr("order.seats"), Ui.LX0, Ui.TOP, PW, S.inkSoft());
        for (int i = 0; i < v.seats.size() && i < ROMAN.length; i++) {
            int y = Ui.TOP + 12 + i * 19;
            boolean taken = !v.seats.get(i).isEmpty();
            S.card(g, Ui.LX0, y, Ui.LX1, y + 16, taken);
            Ui.bold(g, font, Component.literal(ROMAN[i] + "."), Ui.LX0 + 7, y + 4, 22, taken ? AKUMA : S.inkOff());
            Ui.text(g, font, taken ? (i == 0 ? tr("order.founder", v.seats.get(i)) : Component.literal(v.seats.get(i))) : tr("order.free"), Ui.LX0 + 30, y + 4, PW - 35, taken ? S.ink() : S.inkOff());
        }
        Ui.label(g, font, tr("order.about"), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
        int y = Ui.RTOP + 12;
        for (int i = 0; i < 3; i++) y += Ui.wrap(g, font, tr("order.about." + i), Ui.RX0, y, PW, S.ink(), 5) + 5;
    }
}
