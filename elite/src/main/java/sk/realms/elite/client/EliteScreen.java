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
    public static final int TAB_LOOK = 0, TAB_CANE = 1, TAB_ORDER = 2, TAB_WORLD = 3, TAB_NAME = 4;
    /** Zvolené miesto na záložke Svet (odtlačok kľúča). */
    private int pick;
    private static final int PW = Ui.PAGE_W;
    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII"};
    private EliteView shown;

    public EliteScreen(EliteMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.screen." + key, args); }

    private void send(EliteNetwork.Action action, int number) { ClientPacketDistributor.sendToServer(EliteNetwork.Request.of(menu.containerId, action, number)); }

    @Override
    protected Skin skin() { return Skin.ELITE; }

    @Override
    protected List<Component> tabs() { return List.of(tr("tab.look"), tr("tab.cane"), tr("tab.order"), tr("tab.world"), tr("tab.name")); }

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
            case TAB_WORLD -> {
                EliteView.Place p = place(v);
                if (p == null) return;
                boolean free = p.kind < 0;
                int half = PW / 2 - 2;
                button(Ui.RX0, 106, half, 16, tr("world.calm"), UiButton.Kind.PRIMARY, () -> send(EliteNetwork.Action.CALM, p.id)).active = free && v.cane.contains(Order.BUTTERFLY);
                button(Ui.RX0 + half + 4, 106, half, 16, tr("world.fear"), UiButton.Kind.SECONDARY, () -> send(EliteNetwork.Action.FEAR, p.id)).active = free && v.cane.contains(Order.MOTH);
                for (int i = 0; i < p.votes.size() && i < 2; i++) {
                    EliteView.Vote t = p.votes.get(i);
                    int y = 152 + i * 34, number = p.id << 10 | t.id & 1023;
                    button(Ui.RX0, y, half, 14, tr("world.vote.yes"), UiButton.Kind.SECONDARY, () -> send(EliteNetwork.Action.VOTE_YES, number)).active = v.cane.contains(Order.MOTH);
                    button(Ui.RX0 + half + 4, y, half, 14, tr("world.vote.no"), UiButton.Kind.SECONDARY, () -> send(EliteNetwork.Action.VOTE_NO, number)).active = v.cane.contains(Order.MOTH);
                }
            }
            default -> { }
        }
    }

    private static final int ROWS = 7;

    private static Component named(EliteView.Place p) { return p.name.isEmpty() ? tr("world.unnamed") : Component.literal(p.name); }

    private int picked(EliteView v) {
        for (EliteView.Place p : v.places) if (p.id == pick) return pick;
        return v.places.isEmpty() ? 0 : v.places.getFirst().id;
    }

    private EliteView.Place place(EliteView v) {
        int id = picked(v);
        for (EliteView.Place p : v.places) if (p.id == id) return p;
        return null;
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        EliteView v = menu.view();
        if (tab() == TAB_WORLD && v != null) {
            int rx = (int) event.x() - leftPos, ry = (int) event.y() - topPos - (Ui.TOP + 12);
            if (rx >= Ui.LX0 && rx <= Ui.LX1 && ry >= 0 && ry / 20 < Math.min(ROWS, v.places.size()) && ry % 20 < 18) {
                pick = v.places.get(ry / 20).id;
                rebuildWidgets();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** Pre snímanie: zvolí prvé miesto daného druhu a stlačí zásah na zvolené miesto. */
    public void pick(String type) {
        EliteView v = menu.view();
        if (v == null) return;
        for (EliteView.Place p : v.places) if (p.type.equals(type)) {
            pick = p.id;
            rebuildWidgets();
            return;
        }
    }

    public void press(EliteNetwork.Action action) {
        EliteView v = menu.view();
        if (v != null && place(v) != null) send(action, place(v).id);
    }

    @Override
    protected Status status() {
        EliteView v = menu.view();
        return v == null || v.message.isEmpty() ? null : new Status(Component.translatable(v.message), v.ok);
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
            case TAB_WORLD -> world(g, v);
            case TAB_NAME -> name(g, v);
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

    private static final int CALM = 0xFFFF5CC0, DREAD = 0xFFB57BFF;

    private void meter(GuiGraphicsExtractor g, int x, int y, int w, int percent, int color) {
        g.fill(x, y, x + w, y + 4, 0xFF2A1A3C);
        g.fill(x, y, x + Math.max(0, Math.min(w, w * percent / 100)), y + 4, color);
    }

    /** Vľavo miesta sveta, vpravo zvolené miesto a čo s ním vie hmyz z palice urobiť. */
    private void world(GuiGraphicsExtractor g, EliteView v) {
        Ui.label(g, font, tr("world.places"), Ui.LX0, Ui.TOP, PW, S.inkSoft());
        if (v.places.isEmpty()) {
            Ui.wrap(g, font, tr("world.none"), Ui.LX0, Ui.TOP + 14, PW, S.inkSoft(), 4);
            return;
        }
        for (int i = 0; i < v.places.size() && i < ROWS; i++) {
            EliteView.Place p = v.places.get(i);
            int y = Ui.TOP + 12 + i * 20;
            boolean on = p.id == picked(v);
            S.card(g, Ui.LX0, y, Ui.LX1, y + 18, on);
            Skin.diamond(g, Ui.LX0 + 8, y + 9, 2, p.kind < 0 ? 0xFF4A3066 : p.kind == Order.MOTH ? DREAD : CALM, 0xFFFFFFFF);
            Ui.bold(g, font, named(p), Ui.LX0 + 16, y + 5, PW - 76, S.ink());
            Ui.textRight(g, font, tr("world.type." + p.type).getString() + " · " + p.people, Ui.LX1 - 5, y + 5, S.inkSoft());
        }
        EliteView.Place p = place(v);
        if (p == null) return;
        Ui.label(g, font, tr("world.type." + p.type), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
        if (Ui.width(font, named(p).getString()) > PW - 70) Ui.bold(g, font, named(p), Ui.RX0, Ui.RTOP + 14, PW, S.ink());
        else Ui.title(g, font, named(p), Ui.RX0, Ui.RTOP + 11, PW, S.ink());
        Ui.text(g, font, tr("world.people", p.people), Ui.RX0, Ui.RTOP + 28, PW, S.inkSoft());
        int y = Ui.RTOP + 42;
        Ui.text(g, font, tr("world.content"), Ui.RX0, y, 70, S.ink());
        meter(g, Ui.RX0 + 74, y + 2, 70, p.content, CALM);
        Ui.textRight(g, font, p.content + " %", Ui.RX1, y, S.ink());
        Ui.text(g, font, tr("world.dread"), Ui.RX0, y + 12, 70, S.ink());
        meter(g, Ui.RX0 + 74, y + 14, 70, p.fear, DREAD);
        Ui.textRight(g, font, p.fear + " %", Ui.RX1, y + 12, S.ink());
        Ui.text(g, font, p.kind < 0 ? tr("world.free") : tr(p.kind == Order.MOTH ? "world.held.fear" : "world.held.calm", p.days), Ui.RX0, 92, PW, p.kind < 0 ? S.inkSoft() : p.kind == Order.MOTH ? DREAD : CALM);
        if (p.votes.isEmpty()) {
            Ui.wrap(g, font, tr(p.type.equals("state") ? "world.no_votes" : "world.how." + p.type), Ui.RX0, 128, PW, S.inkSoft(), 5);
            return;
        }
        Ui.label(g, font, tr("world.votes"), Ui.RX0, 128, PW, S.inkSoft());
        for (int i = 0; i < p.votes.size() && i < 2; i++) {
            EliteView.Vote t = p.votes.get(i);
            int ty = 140 + i * 34;
            Ui.bold(g, font, tr("motion." + t.kind), Ui.RX0, ty, 86, S.ink());
            Ui.textRight(g, font, tr("world.vote.odds", t.yes, t.needed).getString(), Ui.RX1, ty, t.yes >= t.needed ? CALM : S.inkSoft());
            if (t.sway != 0) Skin.diamond(g, Ui.RX0 + 92, ty + 4, 2, DREAD, 0xFFFFFFFF);
        }
    }

    /** Výsadné meno: čo zakladateľovi vo svete peňazí nikto nevezme. */
    private void name(GuiGraphicsExtractor g, EliteView v) {
        Ui.label(g, font, tr("name.houses"), Ui.LX0, Ui.TOP, PW, S.inkSoft());
        if (v.firms.isEmpty()) Ui.wrap(g, font, tr("name.none"), Ui.LX0, Ui.TOP + 14, PW, S.inkSoft(), 5);
        for (int i = 0; i < v.firms.size() && i < 7; i++) {
            EliteView.Firm f = v.firms.get(i);
            int y = Ui.TOP + 12 + i * 20;
            S.card(g, Ui.LX0, y, Ui.LX1, y + 18, f.finance);
            Skin.diamond(g, Ui.LX0 + 8, y + 9, 2, f.finance ? CALM : 0xFF4A3066, 0xFFFFFFFF);
            String type = Component.translatable("realms_economy.company.type." + f.type).getString();
            Ui.bold(g, font, Component.literal(f.name), Ui.LX0 + 16, y + 5, PW - 28 - Ui.width(font, type), S.ink());
            Ui.textRight(g, font, type, Ui.LX1 - 5, y + 5, f.finance ? AKUMA : S.inkSoft());
        }
        Ui.label(g, font, tr("name.what"), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
        int y = Ui.RTOP + 12;
        for (int i = 0; i < 5; i++) {
            Skin.diamond(g, Ui.RX0 + 3, y + 4, 2, i < 3 ? CALM : 0xFF8A3FF0, 0xFFFFC0E6);
            y += Ui.wrap(g, font, tr("name.what." + i), Ui.RX0 + 10, y, PW - 10, S.ink(), 4) + 4;
        }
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
