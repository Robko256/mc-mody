package sk.realms.elite.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.elite.astral.MeetingMenu;

/** Spojenie v Astráli: vľavo všetko, čo človek cíti, vpravo zvolená emócia a čo s ňou zakladateľ spraví. */
public class MeetingScreen extends FramedScreen<MeetingMenu> {
    private static final Skin S = Skin.ELITE;
    private static final int PW = Ui.PAGE_W, ROW = 14, GOOD = 0xFFFF5CC0, BAD = 0xFFB57BFF;
    private int pick = Emotion.LOYALTY.ordinal();
    private MeetingMenu.View shown;

    public MeetingScreen(MeetingMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.meeting." + key, args); }

    private void send(MeetingMenu.Action action, int number) { ClientPacketDistributor.sendToServer(new MeetingMenu.Request(menu.containerId, action.ordinal(), number)); }

    @Override
    protected Skin skin() { return S; }

    @Override
    protected List<Component> tabs() { return List.of(); }

    @Override
    protected Component heading() { return menu.view() == null ? title : Folk.name(menu.view().name); }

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
        MeetingMenu.View v = menu.view();
        if (v == null || v.levels.isEmpty()) return;
        button(Ui.RX0, 156, PW, 16, tr("release"), UiButton.Kind.SECONDARY, () -> send(MeetingMenu.Action.RELEASE, 0)).active = v.held.contains(true);
        button(Ui.RX0, 178, PW, 16, tr("end"), UiButton.Kind.SECONDARY, () -> send(MeetingMenu.Action.END, 0));
        primary(PW, tr("impose"), () -> send(MeetingMenu.Action.IMPOSE, pick)).active = !v.held.get(pick);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int x = (int) event.x() - leftPos, y = (int) event.y() - topPos - Ui.TOP;
        if (menu.view() != null && x >= Ui.LX0 && x <= Ui.LX1 && y >= 0 && y / ROW < Emotion.values().length) {
            pick(y / ROW);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** Zvolí emóciu (klik v zozname, aj pre snímanie). */
    public void pick(int emotion) {
        pick = emotion;
        rebuildWidgets();
    }

    @Override
    protected Status status() {
        MeetingMenu.View v = menu.view();
        return v == null || v.message.isEmpty() ? null : new Status(Component.translatable(v.message), true);
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        MeetingMenu.View v = menu.view();
        if (v == null || v.levels.isEmpty()) return;
        int over = mouseX() - leftPos >= Ui.LX0 && mouseX() - leftPos <= Ui.LX1 ? Math.floorDiv(mouseY() - topPos - Ui.TOP, ROW) : -1;
        for (Emotion e : Emotion.values()) {
            int i = e.ordinal(), y = Ui.TOP + i * ROW, color = e.good ? GOOD : BAD, level = v.levels.get(i);
            S.card(g, Ui.LX0, y, Ui.LX1, y + ROW - 2, i == pick || i == over);
            if (v.held.get(i)) Skin.diamond(g, Ui.LX0 + 7, y + 6, 2, color, 0xFFFFFFFF);
            Ui.text(g, font, Component.translatable(e.key()), Ui.LX0 + 14, y + 2, 74, i == pick ? 0xFFFFFFFF : S.ink());
            g.fill(Ui.LX0 + 90, y + 4, Ui.LX0 + 142, y + 8, Ui.OUTLINE);
            g.fill(Ui.LX0 + 90, y + 4, Ui.LX0 + 90 + 52 * level / 100, y + 8, color);
            Ui.textRight(g, font, level + " %", Ui.LX1 - 5, y + 2, level > 0 ? S.ink() : S.inkOff());
        }
        Emotion e = Emotion.values()[pick];
        if (!v.role.isEmpty()) Ui.text(g, font, Component.translatable(v.role).append(v.place.isEmpty() ? "" : " · " + v.place), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
        Ui.title(g, font, Component.translatable(e.key()), Ui.RX0, Ui.RTOP + 16, PW, e.good ? GOOD : BAD);
        Ui.wrap(g, font, tr("effect." + e.name().toLowerCase(java.util.Locale.ROOT)), Ui.RX0, Ui.RTOP + 34, PW, S.ink(), 4);
        Ui.wrap(g, font, tr("how", MeetingMenu.LEVEL, MeetingMenu.DAYS), Ui.RX0, Ui.RTOP + 82, PW, S.inkSoft(), 3);
        Ui.text(g, font, tr("left", Math.max(1, (v.left + 59) / 60)), Ui.RX0, Ui.RTOP + 118, PW, S.inkSoft());
    }
}
